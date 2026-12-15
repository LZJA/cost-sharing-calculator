package com.costsharing.calculator.ai;

import com.costsharing.calculator.entity.Calculator;
import com.costsharing.calculator.formula.*;
import com.costsharing.calculator.service.CalculatorService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 分账计算页「语音/口述快填账单」解析服务。
 * 临时音频流仅在内存中转写为文字，不写入任何对象存储。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiBillFillService {

    private final AiGateway aiGateway;
    private final CalculatorService calculatorService;
    private final ObjectMapper objectMapper;

    public AiDtos.BillFillParseResponse parseVoice(
            byte[] audioBytes, String mimeType, Long calculatorId, Integer referenceYear, Integer referenceMonth) {
        String transcript = aiGateway.transcribeAudio(audioBytes, mimeType);
        return parseText(calculatorId, transcript, referenceYear, referenceMonth);
    }

    public AiDtos.BillFillParseResponse parseText(
            Long calculatorId, String text, Integer referenceYear, Integer referenceMonth) {
        if (calculatorId == null) {
            throw new IllegalArgumentException("缺少计算器 ID");
        }
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("请说出或输入账单金额信息");
        }
        Calculator calculator = calculatorService.getById(calculatorId);
        CalculatorConfig config = calculator.getConfig();
        List<FeeConfig> feeDefs = FeeCatalog.definitions(config);
        List<MemberConfig> members = config.getMembers() == null ? List.of() : config.getMembers();
        List<RuleConfig> rules = config.getRules() == null ? List.of() : config.getRules();

        String cleanText = text.trim();
        String systemPrompt = buildSystemPrompt(calculator, feeDefs, members, rules, referenceYear, referenceMonth);
        String rawJson = aiGateway.chatJson(systemPrompt, "用户口述：" + cleanText, 0.1, 800);

        return normalizeResponse(cleanText, rawJson, feeDefs, members, rules, config);
    }

    private String buildSystemPrompt(Calculator calculator,
                                     List<FeeConfig> feeDefs,
                                     List<MemberConfig> members,
                                     List<RuleConfig> rules,
                                     Integer refYear,
                                     Integer refMonth) {
        String feesDesc = feeDefs.stream()
                .map(f -> f.getKey() + "(" + f.getName() + ")")
                .collect(Collectors.joining(", "));
        String membersDesc = members.stream()
                .map(m -> m.getKey() + "(" + m.getName() + ")")
                .collect(Collectors.joining(", "));
        String rulesDesc = rules.stream()
                .map(RuleConfig::getName)
                .collect(Collectors.joining(", "));

        return """
                你是「分账计算器」的账单金额快填解析助手。根据用户口述，把提到的各项费用金额、月份、入住天数、垫付人、规则方案和备注提取为标准 JSON。

                当前计算器：%s
                可用费用项（key(名称)）：%s
                参与成员（key(名字)）：%s
                可用方案：%s
                是否启用单人入住天数：%s
                是否启用每人独立入住天数：%s
                当前参考账期：%s年%s月

                输出严格 JSON 对象（未提及的字段一律填 null，绝对不要编造用户没说过的金额或天数）：
                {
                  "year": 整数或null,
                  "month": 1-12整数或null,
                  "fees": { "费用key": 非负两位小数数字 },
                  "days": 整数或null（仅当启用单人入住天数且用户提到了参与/入住天数时填写）,
                  "memberDays": { "成员key": 整数天数 }（仅当启用每人独立入住天数且用户提到了成员天数时填写）,
                  "ruleName": "匹配的方案名或null",
                  "payers": { "*": "成员key" } 或 { "费用key": "成员key" } 或 null（仅当用户明确说了“谁垫付/谁先付”时填写）,
                  "note": "简短备注或null",
                  "summary": "一句话总结已识别填入的项（如：已填入水费85元、电费240元，参与18天）"
                }

                规则：
                1. fees 中只放用户明确提到金额的费用 key，支持口语同义词匹配（如“水”->水费，“电”->电费，“煤气/天然气”->燃气费）。如果计算器只有 1 项费用且用户只报了一个总金额，就填入该唯一费用 key。
                2. payers 只有在用户明确说出“我垫付/张三先付/电费李四付”时才填；如果用户说“我垫付”且无法确定对应哪位成员，payers 设为 null。
                3. 只输出 JSON，不要 Markdown 代码块，不要解释文字。
                """.formatted(
                calculator.getName(),
                feesDesc,
                membersDesc,
                rulesDesc,
                Boolean.TRUE.equals(calculator.getConfig().getUseStayDays()),
                Boolean.TRUE.equals(calculator.getConfig().getUseMemberDays()),
                refYear != null ? refYear : "",
                refMonth != null ? refMonth : ""
        );
    }

    private AiDtos.BillFillParseResponse normalizeResponse(String transcript,
                                                           String rawJson,
                                                           List<FeeConfig> feeDefs,
                                                           List<MemberConfig> members,
                                                           List<RuleConfig> rules,
                                                           CalculatorConfig config) {
        try {
            JsonNode root = objectMapper.readTree(AiLedgerParserService.extractJsonObject(rawJson));

            Integer year = root.path("year").isInt() ? root.path("year").asInt() : null;
            if (year != null && (year < 2020 || year > 2100)) year = null;
            Integer month = root.path("month").isInt() ? root.path("month").asInt() : null;
            if (month != null && (month < 1 || month > 12)) month = null;

            Set<String> validFeeKeys = feeDefs.stream().map(FeeConfig::getKey).collect(Collectors.toSet());
            Map<String, String> feeNames = feeDefs.stream().collect(Collectors.toMap(FeeConfig::getKey, FeeConfig::getName, (a, b) -> a));
            Map<String, BigDecimal> fees = new LinkedHashMap<>();
            JsonNode feesNode = root.path("fees");
            if (feesNode.isObject()) {
                feesNode.fields().forEachRemaining(entry -> {
                    if (!validFeeKeys.contains(entry.getKey()) || entry.getValue().isNull()) return;
                    BigDecimal val = parseMoney(entry.getValue());
                    if (val != null && val.signum() >= 0) {
                        fees.put(entry.getKey(), val);
                    }
                });
            }

            Integer days = null;
            if (Boolean.TRUE.equals(config.getUseStayDays()) && root.path("days").isInt()) {
                int d = root.path("days").asInt();
                if (d >= 0 && d <= 31) days = d;
            }

            Set<String> validMemberKeys = members.stream().map(MemberConfig::getKey).collect(Collectors.toSet());
            Map<String, Integer> memberDays = new LinkedHashMap<>();
            if (Boolean.TRUE.equals(config.getUseMemberDays()) && root.path("memberDays").isObject()) {
                root.path("memberDays").fields().forEachRemaining(entry -> {
                    if (!validMemberKeys.contains(entry.getKey()) || !entry.getValue().isInt()) return;
                    int d = entry.getValue().asInt();
                    if (d >= 0 && d <= 31) memberDays.put(entry.getKey(), d);
                });
            }

            String ruleName = null;
            if (root.path("ruleName").isTextual()) {
                String candidate = root.path("ruleName").asText().trim();
                for (RuleConfig r : rules) {
                    if (r.getName().equals(candidate)) {
                        ruleName = r.getName();
                        break;
                    }
                }
            }

            Map<String, String> payers = new LinkedHashMap<>();
            JsonNode payersNode = root.path("payers");
            if (payersNode.isObject()) {
                payersNode.fields().forEachRemaining(entry -> {
                    String k = entry.getKey();
                    String v = entry.getValue().asText("").trim();
                    if (("*".equals(k) || validFeeKeys.contains(k)) && validMemberKeys.contains(v)) {
                        payers.put(k, v);
                    }
                });
            }

            String note = root.path("note").isTextual() ? root.path("note").asText().trim() : null;
            if (note != null && note.isEmpty()) note = null;
            if (note != null && note.length() > 300) note = note.substring(0, 300);

            String summary = root.path("summary").isTextual() ? root.path("summary").asText().trim() : "";
            if (summary.isEmpty()) {
                List<String> parts = new ArrayList<>();
                fees.forEach((k, v) -> parts.add(feeNames.getOrDefault(k, k) + " ¥" + v.toPlainString()));
                if (days != null) parts.add("参与 " + days + " 天");
                if (!memberDays.isEmpty()) parts.add("已填 " + memberDays.size() + " 位成员天数");
                summary = parts.isEmpty() ? "未识别到明确的费用金额，请再说一次" : "已快填：" + String.join("、", parts);
            }

            return new AiDtos.BillFillParseResponse(
                    transcript,
                    year,
                    month,
                    fees,
                    days,
                    memberDays.isEmpty() ? null : memberDays,
                    ruleName,
                    payers.isEmpty() ? null : payers,
                    note,
                    summary
            );
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("解析账单快填失败: {}", rawJson, e);
            throw new IllegalArgumentException("暂时未能理解金额信息，请换个说法重试");
        }
    }

    private BigDecimal parseMoney(JsonNode node) {
        try {
            if (node.isNumber()) {
                return node.decimalValue().setScale(2, RoundingMode.HALF_UP);
            }
            if (node.isTextual()) {
                String cleaned = node.asText().replaceAll("[^0-9.]", "");
                if (!cleaned.isEmpty()) {
                    return new BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP);
                }
            }
        } catch (Exception ignored) {}
        return null;
    }
}
