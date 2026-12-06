package com.costsharing.calculator.ai;

import com.costsharing.calculator.ledger.LedgerCategoryCatalog;
import com.costsharing.calculator.ledger.LedgerCustomCategory;
import com.costsharing.calculator.ledger.LedgerDtos;
import com.costsharing.calculator.ledger.LedgerService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AI 语音/自然语言记账解析与消费洞察服务（由 DeepSeek 驱动）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiLedgerParserService {

    private static final long INSIGHT_CACHE_TTL_MS = 6L * 60 * 60 * 1000;

    private record CachedInsight(AiDtos.LedgerInsightResponse response, long expiresAt) {}

    private final AiGateway aiGateway;
    private final LedgerService ledgerService;
    private final ObjectMapper objectMapper;
    private final Map<String, CachedInsight> insightCache = new ConcurrentHashMap<>();

    public AiDtos.LedgerParseResponse parseVoice(byte[] audioBytes, String mimeType, LocalDate referenceDate) {
        return parseVoice(audioBytes, mimeType, referenceDate, null);
    }

    public AiDtos.LedgerParseResponse parseVoice(
            byte[] audioBytes, String mimeType, LocalDate referenceDate, Long bookId) {
        String transcript = aiGateway.transcribeAudio(audioBytes, mimeType);
        return parseText(transcript, referenceDate, "VOICE", bookId);
    }

    public AiDtos.LedgerParseResponse parseText(String text, LocalDate referenceDate, String sourceType) {
        return parseText(text, referenceDate, sourceType, null);
    }

    public AiDtos.LedgerParseResponse parseText(
            String text, LocalDate referenceDate, String sourceType, Long bookId) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("请先说话或输入要记账的内容");
        }
        LocalDate baseDate = referenceDate != null ? referenceDate : LocalDate.now(LedgerService.CHINA_ZONE);
        String safeSource = normalizeSource(sourceType);
        List<LedgerCustomCategory> customCategories = ledgerService.findCustomCategoriesForBook(bookId);

        String systemPrompt = buildLedgerSystemPrompt(baseDate, customCategories);
        String userPrompt = "用户原话：" + text.trim();
        String rawJson = aiGateway.chatJson(systemPrompt, userPrompt, 0.1, 1500);

        return parseLedgerResponse(rawJson, text.trim(), baseDate, safeSource, customCategories);
    }

    public AiDtos.LedgerInsightResponse generateInsight(Integer year, Integer month) {
        return generateInsight(year, month, null, false, null);
    }

    public AiDtos.LedgerInsightResponse generateInsight(Integer year, Integer month, Long bookId) {
        return generateInsight(year, month, bookId, false, null);
    }

    public AiDtos.LedgerInsightResponse generateInsight(
            Integer year, Integer month, Long bookId, boolean forceRefresh, Runnable onBeforeAiCall) {
        LedgerDtos.StatisticsResponse stats = ledgerService.getStatistics(bookId, year, month);
        if (stats.entryCount() == 0) {
            return new AiDtos.LedgerInsightResponse(
                    "本期还没有记账记录",
                    List.of("快试试用语音或一句话记下今天的第一笔消费吧"),
                    List.of("每天睡前花 10 秒口述当天花销，月末就能自动生成消费趋势与省钱建议"),
                    false
            );
        }

        String budgetFingerprint = stats.budget() != null && stats.budget().monthlyBudget() != null
                ? stats.budget().monthlyBudget().toPlainString()
                : "none";
        String cacheKey = stats.bookId() + ":" + stats.periodType() + ":" + stats.year() + ":"
                + (stats.month() != null ? stats.month() : 0) + ":" + stats.entryCount() + ":"
                + stats.totalExpense().toPlainString() + ":" + stats.totalIncome().toPlainString()
                + ":" + budgetFingerprint;

        long now = System.currentTimeMillis();
        if (!forceRefresh) {
            CachedInsight hit = insightCache.get(cacheKey);
            if (hit != null && hit.expiresAt() > now) {
                AiDtos.LedgerInsightResponse r = hit.response();
                return new AiDtos.LedgerInsightResponse(r.headline(), r.highlights(), r.suggestions(), true);
            }
        }

        if (onBeforeAiCall != null) {
            onBeforeAiCall.run();
        }

        String periodLabel = stats.month() != null
                ? stats.year() + "年" + stats.month() + "月"
                : stats.year() + "年全年";
        StringBuilder summary = new StringBuilder();
        summary.append("账本：").append(stats.bookName())
                .append(stats.personal() ? "（个人账本）" : "（多人共享账本）").append("\n");
        summary.append("统计周期：").append(periodLabel).append("\n");
        summary.append("总支出：").append(stats.totalExpense()).append("元，总收入：").append(stats.totalIncome())
                .append("元，结余：").append(stats.balance()).append("元，笔数：").append(stats.entryCount()).append("\n");
        summary.append("上期总支出：").append(stats.previousExpense()).append("元，变化：")
                .append(stats.expenseChangePercent()).append("%\n");
        if (stats.budget() != null && stats.budget().monthlyBudget() != null
                && stats.budget().monthlyBudget().signum() > 0) {
            summary.append("本月预算：").append(stats.budget().monthlyBudget()).append("元，已用 ")
                    .append(stats.budget().usedPercent()).append("%，剩余 ")
                    .append(stats.budget().remaining()).append("元（状态：")
                    .append(stats.budget().status()).append("）\n");
        }
        if (!stats.personal() && stats.memberStats() != null && !stats.memberStats().isEmpty()) {
            summary.append("成员支出分布：");
            stats.memberStats().forEach(m ->
                    summary.append(m.displayName()).append(" 支出").append(m.expense()).append("元(")
                            .append(m.expensePercentage()).append("% / ").append(m.count()).append("笔)；"));
            summary.append("\n");
        }
        summary.append("支出分类前几项：");
        stats.expenseCategories().stream().limit(6).forEach(cat ->
                summary.append(cat.categoryName()).append(" ").append(cat.amount()).append("元(")
                        .append(cat.percentage()).append("% / ").append(cat.count()).append("笔)；"));
        summary.append("\n单笔最高支出：");
        stats.topExpenses().stream().limit(3).forEach(item ->
                summary.append(item.getTitle()).append(" ").append(item.getAmount()).append("元(")
                        .append(item.getEntryDate()).append(")；"));

        String systemPrompt = """
                你是一位接地气、实用克制的个人财务助手。根据用户的真实消费统计（含预算进度，如有），输出简短直观的消费简评。
                必须只输出一个 JSON 对象，格式严格为：
                {
                  "headline": "一句话总结本期消费特征（12-26字）",
                  "highlights": ["发现1（含具体分类或金额，20-45字）", "发现2", "发现3"],
                  "suggestions": ["可执行建议1（20-45字）", "可执行建议2"]
                }
                不要说教，不要编造未提供的数据。
                """;

        String rawJson = aiGateway.chatJson(systemPrompt, summary.toString(), 0.4, 800);
        AiDtos.LedgerInsightResponse parsed = parseInsightResponse(rawJson, periodLabel, stats);
        if (insightCache.size() > 512) {
            insightCache.entrySet().removeIf(e -> e.getValue().expiresAt() <= now);
        }
        insightCache.put(cacheKey, new CachedInsight(parsed, now + INSIGHT_CACHE_TTL_MS));
        return parsed;
    }

    private String buildLedgerSystemPrompt(LocalDate baseDate, List<LedgerCustomCategory> customCategories) {
        return """
                你是成熟中文记账 App（类似一木记账/钱迹）的 AI 记账解析引擎。
                任务：把用户的一段口语或文字，拆解成 1 条或多条结构化记账草稿。

                当前参考日期：%s（%s）。请将“今天、昨天、前天、大前天、上周X、X月X号”等相对时间准确换算为 YYYY-MM-DD；未提及日期时默认使用 %s。

                允许的分类如下（必须严格从下列 categoryKey 中选择）：
                %s

                支付方式可选：微信支付、支付宝、银行卡、现金、其他（未提及默认“微信支付”）。

                规则：
                1. 一句话可能包含多笔消费或收入（例如“早上豆浆8块，中午火锅280，打车35”），必须拆分为多条记录。
                2. 纠偏常见语音同音字和口语数字（如“两百八”=280，“三十五块五”=35.5，“一顿饭一百二”=120）。
                3. 如果提到收入（发工资、收到红包、报销到账、分账回款、转我钱等），type 填 "INCOME"，否则填 "EXPENSE"。
                4. title 简洁概括消费事项（2-14字，如“和同事吃火锅”“打车去机场”）；note 放补充细节（人物/地点/商家，可为空字符串）。
                5. amount 必须是大于 0 的数字（保留最多 2 位小数）。如果完全没有金额信息，entries 返回空数组并在 summary 说明原因。

                只输出 JSON 对象，格式严格如下：
                {
                  "summary": "一句简短确认语，如：已为你识别 2 笔支出，共 315.00 元",
                  "entries": [
                    {
                      "type": "EXPENSE",
                      "amount": 280.00,
                      "categoryKey": "dining",
                      "title": "和同事吃火锅",
                      "note": "公司附近",
                      "entryDate": "%s",
                      "paymentMethod": "微信支付"
                    }
                  ]
                }
                """.formatted(
                baseDate,
                chineseDayOfWeek(baseDate),
                baseDate,
                LedgerCategoryCatalog.promptCategorySpec(customCategories),
                baseDate
        );
    }

    private AiDtos.LedgerParseResponse parseLedgerResponse(
            String rawJson, String transcript, LocalDate baseDate, String sourceType,
            List<LedgerCustomCategory> customCategories) {
        try {
            JsonNode root = objectMapper.readTree(extractJsonObject(rawJson));
            JsonNode entriesNode = root.path("entries");
            List<AiDtos.LedgerDraft> drafts = new ArrayList<>();

            if (entriesNode.isArray()) {
                for (JsonNode item : entriesNode) {
                    BigDecimal amount = parsePositiveAmount(item.path("amount"));
                    if (amount == null) {
                        continue;
                    }
                    String type = LedgerCategoryCatalog.normalizeType(item.path("type").asText("EXPENSE"));
                    LedgerCategoryCatalog.Category category = LedgerCategoryCatalog.resolve(
                            type,
                            item.path("categoryKey").asText(""),
                            item.path("categoryName").asText(""),
                            customCategories
                    );
                    LocalDate entryDate = parseDateOrDefault(item.path("entryDate").asText(""), baseDate);
                    String title = item.path("title").asText("").trim();
                    if (title.isEmpty()) {
                        title = category.name();
                    }
                    String note = item.path("note").asText("").trim();
                    String payment = LedgerCategoryCatalog.normalizePaymentMethod(item.path("paymentMethod").asText(""));
                    drafts.add(new AiDtos.LedgerDraft(
                            type,
                            amount,
                            category.key(),
                            category.name(),
                            category.emoji(),
                            truncate(title, 100),
                            truncate(note, 300),
                            entryDate.toString(),
                            payment,
                            sourceType,
                            truncate(transcript, 500)
                    ));
                }
            }

            if (drafts.isEmpty()) {
                throw new IllegalArgumentException("没有识别到有效金额，可以这样说：「中午吃面花了25，打车18」");
            }

            String summary = root.path("summary").asText("").trim();
            if (summary.isEmpty()) {
                BigDecimal sum = drafts.stream().map(AiDtos.LedgerDraft::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
                summary = "已识别 " + drafts.size() + " 笔记录，合计 ¥" + sum.setScale(2, RoundingMode.HALF_UP);
            }
            return new AiDtos.LedgerParseResponse(transcript, drafts, summary);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("解析 AI 记账结果失败: {}", rawJson, e);
            throw new RuntimeException("AI 记账解析失败，请换一种说法重试");
        }
    }

    private AiDtos.LedgerInsightResponse parseInsightResponse(
            String rawJson, String periodLabel, LedgerDtos.StatisticsResponse stats) {
        try {
            JsonNode root = objectMapper.readTree(extractJsonObject(rawJson));
            String headline = root.path("headline").asText("").trim();
            List<String> highlights = readStringArray(root.path("highlights"));
            List<String> suggestions = readStringArray(root.path("suggestions"));
            if (headline.isEmpty()) {
                headline = periodLabel + "共支出 ¥" + stats.totalExpense() + "，记录 " + stats.entryCount() + " 笔";
            }
            if (highlights.isEmpty()) {
                highlights = List.of("本期总支出 ¥" + stats.totalExpense() + "，总收入 ¥" + stats.totalIncome());
            }
            if (suggestions.isEmpty()) {
                suggestions = List.of("可重点关注占比最高的支出分类，适当设置月度预算目标");
            }
            return new AiDtos.LedgerInsightResponse(headline, highlights, suggestions);
        } catch (Exception e) {
            log.warn("解析 AI 洞察 JSON 失败，回退基础洞察: {}", e.getMessage());
            return new AiDtos.LedgerInsightResponse(
                    periodLabel + "共支出 ¥" + stats.totalExpense(),
                    List.of("本期累计记账 " + stats.entryCount() + " 笔，结余 ¥" + stats.balance()),
                    List.of("持续保持每日语音记账，可结合分类排行控制高频小额支出")
            );
        }
    }

    static String extractJsonObject(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```(?:json)?\\s*", "").replaceFirst("\\s*```$", "").trim();
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1);
        }
        return trimmed;
    }

    private BigDecimal parsePositiveAmount(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) return null;
        try {
            BigDecimal value = node.isNumber()
                    ? node.decimalValue()
                    : new BigDecimal(node.asText("").replaceAll("[^0-9.]", ""));
            if (value.signum() <= 0) return null;
            return value.setScale(2, RoundingMode.HALF_UP);
        } catch (Exception e) {
            return null;
        }
    }

    private LocalDate parseDateOrDefault(String text, LocalDate fallback) {
        if (text == null || text.isBlank()) return fallback;
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            return fallback;
        }
    }

    private List<String> readStringArray(JsonNode node) {
        List<String> items = new ArrayList<>();
        if (node != null && node.isArray()) {
            for (JsonNode child : node) {
                String text = child.asText("").trim();
                if (!text.isEmpty()) items.add(text);
            }
        }
        return items;
    }

    private String normalizeSource(String raw) {
        if (raw == null) return "TEXT";
        return "VOICE".equalsIgnoreCase(raw.trim()) ? "VOICE" : "TEXT";
    }

    private String chineseDayOfWeek(LocalDate date) {
        return switch (date.getDayOfWeek()) {
            case MONDAY -> "星期一";
            case TUESDAY -> "星期二";
            case WEDNESDAY -> "星期三";
            case THURSDAY -> "星期四";
            case FRIDAY -> "星期五";
            case SATURDAY -> "星期六";
            case SUNDAY -> "星期日";
        };
    }

    private String truncate(String text, int max) {
        if (text == null || text.isEmpty()) return "";
        return text.length() <= max ? text : text.substring(0, max);
    }
}
