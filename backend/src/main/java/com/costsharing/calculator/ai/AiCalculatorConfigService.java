package com.costsharing.calculator.ai;

import com.costsharing.calculator.formula.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;

/**
 * AI 口述生成分账计算器配置方案（DeepSeek 生成 + CalculatorConfigValidator 强校验 + 失败自动自纠 + 100元试算示意）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiCalculatorConfigService {

    private final AiGateway aiGateway;
    private final ObjectMapper objectMapper;

    public AiDtos.CalculatorGenerateResponse generateFromVoice(
            byte[] audioBytes, String mimeType, AiDtos.CalculatorGenerateRequest context) {
        String transcript = aiGateway.transcribeAudio(audioBytes, mimeType);
        AiDtos.CalculatorGenerateRequest request = context != null ? context : new AiDtos.CalculatorGenerateRequest();
        request.setPrompt(transcript);
        return generate(request);
    }

    public AiDtos.CalculatorGenerateResponse generate(AiDtos.CalculatorGenerateRequest request) {
        if (request == null || request.getPrompt() == null || request.getPrompt().isBlank()) {
            throw new IllegalArgumentException("请口述或输入您想要的分账方案");
        }
        String promptText = request.getPrompt().trim();
        String systemPrompt = buildSystemPrompt();
        String userPrompt = buildUserPrompt(request);

        String rawJson = aiGateway.chatJson(systemPrompt, userPrompt, 0.15, 2200);
        ParsedProposal proposal = parseProposal(rawJson);
        normalizeConfig(proposal.config());

        try {
            CalculatorConfigValidator.validate(proposal.config());
        } catch (IllegalArgumentException firstError) {
            log.warn("AI 首次生成的分账配置未通过校验，尝试自动修复: {}", firstError.getMessage());
            String repairPrompt = """
                    你刚才生成的分账配置没有通过后端规则校验！
                    校验错误：%s

                    用户原始需求：%s
                    你刚才生成的 JSON：
                    %s

                    请严格修正该 JSON，确保完全满足所有校验条件（每个费用项且仅被分摊一次、部分分摊必须有后续 remainder 步骤分完、份额非负、成员与费用 key 唯一且有效），只输出修正后的完整 JSON 对象。
                    """.formatted(firstError.getMessage(), promptText, rawJson);
            String repairedJson = aiGateway.chatJson(systemPrompt, repairPrompt, 0.1, 2200);
            proposal = parseProposal(repairedJson);
            normalizeConfig(proposal.config());
            CalculatorConfigValidator.validate(proposal.config());
        }

        AiDtos.SamplePreview preview = buildSamplePreview(proposal.config());
        return new AiDtos.CalculatorGenerateResponse(
                promptText,
                proposal.name(),
                proposal.description(),
                proposal.avatar(),
                proposal.config(),
                proposal.explanation(),
                preview
        );
    }

    private String buildSystemPrompt() {
        return """
                你是「分账计算器」的专业配置生成引擎。请把用户口述的分账想法，转换为后端 FormulaEngine 可直接执行的 CalculatorConfig JSON。

                # 核心 Schema 规范
                输出必须是一个 JSON 对象：
                {
                  "name": "计算器名称（2-16字，如：合租水电分账）",
                  "description": "一句话说明（不超过30字）",
                  "avatar": "单个合适的 emoji（如 🏠 / 🍲 / ✈️ / 📒）",
                  "explanation": "用2-4句通俗中文解释这套方案怎么分摊，让用户一眼看懂",
                  "config": {
                    "fees": [
                      { "key": "water", "name": "水费", "emoji": "💧" }
                    ],
                    "members": [
                      { "key": "m1", "name": "张三", "emoji": "👤" },
                      { "key": "m2", "name": "李四", "emoji": "🌸" }
                    ],
                    "useStayDays": false,
                    "useMemberDays": false,
                    "dayLabels": { "total": "周期总天数", "counted": "入住天数" },
                    "rules": [
                      {
                        "name": "默认分账",
                        "steps": [ ... ]
                      }
                    ]
                  }
                }

                # 严格校验规则（必须 100% 遵守！）
                1. members 至少 2 人；key 用英文/数字/下划线（如 m1, m2, zhangsan），不能重复。
                2. fees 至少 1 项；key 只能匹配 [a-zA-Z0-9_-]+，绝对不能叫 "total"，key 和 name 都不能重复。如果用户没提具体费用名，默认设 1 项：{ "key": "expense", "name": "费用", "emoji": "💰" }。
                3. rules 至少 1 套；如果用户说了多种情形（如“平时均摊、特殊情况某人帮付一半”），可生成多套 rule，name 不能重复。
                4. 每条 rule 的 steps 由两种步骤组成：
                   - type="share"（分配一笔费用）：
                     * sources: 费用来源数组（单选时同时填 source 与 sources；多选合并分摊时 source 设 null，sources 填多个费用 key）。
                       - 分配全部费用：sources=["total"], source="total"
                       - 分配单项费用：sources=["water"], source="water"
                       - 多项合并同分法：sources=["water","gas"], source=null
                       - 承接前面 partial=true 的余款：
                         * 如果前面单选 "total"，余款写 "remainder:total"
                         * 如果前面单选 "water"，余款写 "remainder:water"
                         * 如果前面多选（如 ["water","gas"]），余款按排序拼接 "remainder:group:3:gas5:water"（规则：每个元素写成 `<长度>:<元素>` 排序后拼接，加上 `remainder:group:` 前缀）。为避免出错，能用 "total" 或单项 partial 就优先用单项或 "total"。
                     * partial: boolean。
                       - false：这一步全部分完（allocationMode 为 "equal"、"ratio" 或 "memberDays"）。
                         * 当所有成员按各自入住天数加权分摊时：config.useMemberDays 设为 true，partial=false，allocationMode="memberDays"，每个 share 设 basis="memberDays"、weight=1。
                       - true：这一步只先取走一部分（allocationMode 为 "percent"、"days" 或 "fixed"），剩余费用必须在后续步骤用 "remainder:..." 全部分完！
                         * 当 partial=true 且为百分比时，weight 填小数（如 30% 填 0.3），且所有 shares 的 weight 之和 <= 1。
                         * 当 partial=true 且为固定金额优先承担/抵扣时（如“A 先固定出 200 元车位费，剩下再均摊”），allocationMode="fixed"，每个 share 设 basis="fixed"、weight 填人民币金额（如 200）。
                         * 当 partial=true 且按单人天数折算时，config.useStayDays 必须为 true，且提供非空 dayLabels（total 和 counted）：
                           - basis="days/totalDays/memberCount" 表示：费用 × 参与天数 ÷ 周期总天数 ÷ 总人数（合租单人按入住天数均摊最常用！）
                           - basis="days/totalDays" 表示：费用 × 参与天数 ÷ 周期总天数
                           - weight 默认填 1。
                     * shares: [{ "member": "m1", "weight": 1, "basis": "" }]（普通分摊 basis 填 "" 或省略）。
                   - type="transfer"（替某人分担一部分已分配金额）：
                     * allocationMode: "equal" 或 "ratio"
                     * from: 被分担人的 member key
                     * ratio: 0 到 1 之间的小数（如替对方承担一半填 0.5）
                     * to: [{ "member": "m1", "weight": 1 }]（承担这部分的其他人）
                5. 覆盖守恒：每条 rule 必须把所有 fees 恰好分配完一次，不能漏分、不能重复分同一费用、不能留下未分配的 remainder！

                # 示例 1（合租按入住天数先扣一人，余款平分）
                fees=[water,electric,gas], members=[m1(房主),m2(小谢),m3(大头)], useStayDays=true, dayLabels={total:"月份总天数",counted:"房主入住天数"}
                steps:
                - { "type":"share","allocationMode":"days","source":"total","sources":["total"],"partial":true,"shares":[{"member":"m1","weight":1,"basis":"days/totalDays/memberCount"}] }
                - { "type":"share","allocationMode":"equal","source":"remainder:total","sources":["remainder:total"],"partial":false,"shares":[{"member":"m2","weight":1},{"member":"m3","weight":1}] }

                # 示例 2（不同费用不同分法 + 替他人分担一半）
                steps:
                - { "type":"share","allocationMode":"equal","source":"water","sources":["water"],"partial":false,"shares":[{"member":"m1","weight":1},{"member":"m2","weight":1},{"member":"m3","weight":1},{"member":"m4","weight":1}] }
                - { "type":"share","allocationMode":"ratio","source":"electric","sources":["electric"],"partial":false,"shares":[{"member":"m1","weight":1},{"member":"m2","weight":1},{"member":"m3","weight":2},{"member":"m4","weight":2}] }
                - { "type":"transfer","allocationMode":"equal","from":"m4","ratio":0.5,"to":[{"member":"m1","weight":1},{"member":"m2","weight":1}] }

                只输出 JSON 对象，不要 Markdown 代码块，不要任何多余文字。
                """;
    }

    private String buildUserPrompt(AiDtos.CalculatorGenerateRequest request) {
        StringBuilder sb = new StringBuilder();
        sb.append("用户口述需求：").append(request.getPrompt().trim()).append("\n");
        if (request.getCurrentConfig() != null && request.getCurrentConfig().getMembers() != null
                && !request.getCurrentConfig().getMembers().isEmpty()) {
            try {
                sb.append("\n当前编辑器已有配置（如果用户是在此基础上调整，请保留未提及的成员/费用，只按要求修改）：\n");
                sb.append("当前名称：").append(Optional.ofNullable(request.getCurrentName()).orElse("")).append("\n");
                sb.append("当前配置 JSON：").append(objectMapper.writeValueAsString(request.getCurrentConfig())).append("\n");
            } catch (Exception ignored) {
            }
        }
        return sb.toString();
    }

    private record ParsedProposal(String name, String description, String avatar, CalculatorConfig config, String explanation) {}

    private ParsedProposal parseProposal(String rawJson) {
        try {
            JsonNode root = objectMapper.readTree(AiLedgerParserService.extractJsonObject(rawJson));
            JsonNode configNode = root.path("config");
            if (configNode.isMissingNode() || configNode.isNull()) {
                throw new IllegalArgumentException("AI 返回缺少 config 配置");
            }
            CalculatorConfig config = objectMapper.treeToValue(configNode, CalculatorConfig.class);
            String name = nonBlank(root.path("name").asText(""), "AI 分账计算器");
            String description = root.path("description").asText("AI 生成的自定义分账方案").trim();
            String avatar = nonBlank(root.path("avatar").asText(""), "🤖");
            String explanation = nonBlank(root.path("explanation").asText(""), "已根据你的描述生成分账方案，可先核对试算结果后再保存。");
            return new ParsedProposal(
                    truncate(name, 100),
                    truncate(description, 200),
                    truncate(avatar, 10),
                    config,
                    truncate(explanation, 500)
            );
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("解析 AI 分账配置失败: {}", rawJson, e);
            throw new IllegalArgumentException("AI 暂时未能解析这份分账规则，请补充参与人员和分法再试");
        }
    }

    private void normalizeConfig(CalculatorConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("配置不能为空");
        }
        if (config.getUseStayDays() == null) {
            config.setUseStayDays(false);
        }
        if (config.getUseMemberDays() == null) {
            config.setUseMemberDays(false);
        }
        if (config.getFees() != null) {
            int idx = 1;
            for (FeeConfig fee : config.getFees()) {
                if (fee.getKey() == null || !fee.getKey().matches("[a-zA-Z0-9_-]+") || "total".equals(fee.getKey())) {
                    fee.setKey("fee_" + idx);
                }
                if (fee.getEmoji() == null || fee.getEmoji().isBlank()) {
                    fee.setEmoji("💰");
                }
                idx++;
            }
        }
        if (config.getMembers() != null) {
            int idx = 1;
            for (MemberConfig member : config.getMembers()) {
                if (member.getKey() == null || member.getKey().isBlank()) {
                    member.setKey("m" + idx);
                }
                if (member.getEmoji() == null || member.getEmoji().isBlank()) {
                    member.setEmoji("👤");
                }
                idx++;
            }
        }
        boolean anyUsesDays = false;
        boolean anyUsesMemberDays = false;
        if (config.getRules() != null) {
            for (RuleConfig rule : config.getRules()) {
                if (rule.getSteps() == null) continue;
                for (StepConfig step : rule.getSteps()) {
                    if ("share".equals(step.getType())) {
                        if (step.getPartial() == null) {
                            step.setPartial(false);
                        }
                        if ((step.getSources() == null || step.getSources().isEmpty())
                                && step.getSource() != null && !step.getSource().isBlank()) {
                            step.setSources(List.of(step.getSource()));
                        } else if (step.getSources() != null && step.getSources().size() == 1) {
                            step.setSource(step.getSources().get(0));
                        } else if (step.getSources() != null && step.getSources().size() > 1) {
                            step.setSource(null);
                        }
                        if (step.getShares() != null) {
                            for (ShareConfig share : step.getShares()) {
                                if (CalculatorConfigValidator.usesStayDays(share.getBasis())) {
                                    anyUsesDays = true;
                                }
                                if (CalculatorConfigValidator.usesMemberDays(share.getBasis())) {
                                    anyUsesMemberDays = true;
                                }
                                if (share.getBasis() != null && share.getBasis().isBlank()) {
                                    share.setBasis(null);
                                }
                            }
                        }
                    }
                }
            }
        }
        if (anyUsesDays) {
            config.setUseStayDays(true);
        }
        if (anyUsesMemberDays) {
            config.setUseMemberDays(true);
        }
        if (Boolean.TRUE.equals(config.getUseStayDays())) {
            Map<String, String> labels = new LinkedHashMap<>();
            Map<String, String> existing = config.getDayLabels();
            labels.put("total", existing != null && existing.get("total") != null && !existing.get("total").isBlank()
                    ? existing.get("total").trim() : "周期总天数");
            labels.put("counted", existing != null && existing.get("counted") != null && !existing.get("counted").isBlank()
                    ? existing.get("counted").trim() : "参与天数");
            config.setDayLabels(labels);
        }
    }

    private AiDtos.SamplePreview buildSamplePreview(CalculatorConfig config) {
        try {
            RuleConfig firstRule = config.getRules().get(0);
            List<FeeConfig> fees = FeeCatalog.definitions(config);
            Map<String, BigDecimal> sampleFees = new LinkedHashMap<>();
            BigDecimal each = new BigDecimal("100.00");
            for (FeeConfig fee : fees) {
                sampleFees.put(fee.getKey(), each);
            }
            Integer totalDays = (Boolean.TRUE.equals(config.getUseStayDays()) || Boolean.TRUE.equals(config.getUseMemberDays())) ? 30 : null;
            Integer ownerDays = Boolean.TRUE.equals(config.getUseStayDays()) ? 15 : null;
            Map<String, Integer> sampleMemberDays = null;
            if (Boolean.TRUE.equals(config.getUseMemberDays()) && config.getMembers() != null) {
                sampleMemberDays = new LinkedHashMap<>();
                int[] presets = {30, 20, 10, 15, 25};
                for (int i = 0; i < config.getMembers().size(); i++) {
                    sampleMemberDays.put(config.getMembers().get(i).getKey(), presets[i % presets.length]);
                }
            }
            List<ShareResult> shares = FormulaEngine.calculate(
                    config, firstRule.getName(),
                    new BillInput(null, null, null, totalDays, ownerDays, sampleFees, sampleMemberDays));
            BigDecimal total = each.multiply(BigDecimal.valueOf(fees.size()));
            String daysHint = Boolean.TRUE.equals(config.getUseMemberDays())
                    ? "（按示例入住天数折算）"
                    : (ownerDays != null ? "（周期30天、参与15天）" : "");
            String assumption = fees.size() == 1
                    ? "假设费用 100 元" + daysHint
                    : "假设每项费用各 100 元，共 " + total.stripTrailingZeros().toPlainString() + " 元" + daysHint;
            return new AiDtos.SamplePreview(firstRule.getName(), total, assumption, shares);
        } catch (Exception e) {
            log.warn("生成 AI 方案示例试算失败: {}", e.getMessage());
            return null;
        }
    }

    private String nonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private String truncate(String text, int max) {
        if (text == null) return "";
        String trimmed = text.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }
}
