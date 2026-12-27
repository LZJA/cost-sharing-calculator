package com.costsharing.calculator.ai;

import com.costsharing.calculator.ledger.LedgerCategoryCatalog;
import com.costsharing.calculator.ledger.LedgerCustomCategory;
import com.costsharing.calculator.ledger.LedgerDtos;
import com.costsharing.calculator.ledger.LedgerEntry;
import com.costsharing.calculator.ledger.LedgerService;
import com.costsharing.calculator.ledger.LedgerWallet;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
        return parseVoice(audioBytes, mimeType, referenceDate, null, null, null, null);
    }

    public AiDtos.LedgerParseResponse parseVoice(
            byte[] audioBytes, String mimeType, LocalDate referenceDate, Long bookId) {
        return parseVoice(audioBytes, mimeType, referenceDate, bookId, null, null, null);
    }

    public AiDtos.LedgerParseResponse parseVoice(
            byte[] audioBytes, String mimeType, LocalDate referenceDate, Long bookId,
            Integer year, Integer month, Long targetEntryId) {
        String transcript = aiGateway.transcribeAudio(audioBytes, mimeType);
        return parseText(transcript, referenceDate, "VOICE", bookId, year, month, targetEntryId);
    }

    public AiDtos.LedgerParseResponse parseText(String text, LocalDate referenceDate, String sourceType) {
        return parseText(text, referenceDate, sourceType, null, null, null, null);
    }

    public AiDtos.LedgerParseResponse parseText(
            String text, LocalDate referenceDate, String sourceType, Long bookId) {
        return parseText(text, referenceDate, sourceType, bookId, null, null, null);
    }

    public AiDtos.LedgerParseResponse parseText(
            String text, LocalDate referenceDate, String sourceType, Long bookId,
            Integer year, Integer month, Long targetEntryId) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("请先说话或输入要记账的内容");
        }
        LocalDate baseDate = referenceDate != null ? referenceDate : LocalDate.now(LedgerService.CHINA_ZONE);
        String safeSource = normalizeSource(sourceType);
        List<LedgerCustomCategory> customCategories = ledgerService.findCustomCategoriesForBook(bookId);
        List<LedgerEntry> editableCandidates = ledgerService.findEditableEntriesForAi(bookId, year, month, targetEntryId);
        List<LedgerWallet> activeWallets = ledgerService.findActiveWalletsForBook(bookId);

        String systemPrompt = buildLedgerSystemPrompt(baseDate, customCategories, editableCandidates, activeWallets, targetEntryId);
        String userPrompt = "用户原话：" + text.trim();
        String rawJson = aiGateway.chatJson(systemPrompt, userPrompt, 0.1, 1800);

        return parseLedgerResponse(rawJson, text.trim(), baseDate, safeSource, customCategories, editableCandidates, activeWallets, targetEntryId);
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

    private String buildLedgerSystemPrompt(
            LocalDate baseDate,
            List<LedgerCustomCategory> customCategories,
            List<LedgerEntry> editableCandidates,
            List<LedgerWallet> activeWallets,
            Long targetEntryId) {
        StringBuilder walletBlock = new StringBuilder();
        if (activeWallets != null && !activeWallets.isEmpty()) {
            walletBlock.append("\n当前账本可用的攒钱荷包（仅当用户明确说从某荷包/基金/钱包支取、支付或扣款时填写 walletId；未提及则 walletId 为 null）：\n");
            for (LedgerWallet w : activeWallets) {
                walletBlock.append("- [walletId=").append(w.getId()).append("] ")
                        .append(w.getName()).append("（当前余额 ¥").append(w.getBalance()).append("）\n");
            }
        }
        StringBuilder existingBlock = new StringBuilder();
        if (editableCandidates != null && !editableCandidates.isEmpty()) {
            existingBlock.append("\n当前账本可修改的已有记录（按页面展示顺序从上到下编号 #1 为第一条，#2 为第二条…）：\n");
            for (int i = 0; i < editableCandidates.size(); i++) {
                LedgerEntry e = editableCandidates.get(i);
                existingBlock.append("#").append(i + 1)
                        .append(" [id=").append(e.getId()).append("] ")
                        .append(e.getEntryDate()).append(" | ")
                        .append(LedgerCategoryCatalog.TYPE_INCOME.equals(e.getType()) ? "收入" : "支出").append(" | ")
                        .append(e.getCategoryName()).append("(").append(e.getCategoryKey()).append(") | ")
                        .append(e.getTitle()).append(" | ¥").append(e.getAmount())
                        .append(" | ").append(e.getPaymentMethod());
                if (e.getNote() != null && !e.getNote().isBlank()) {
                    existingBlock.append(" | 备注:").append(e.getNote());
                }
                existingBlock.append("\n");
            }
        } else {
            existingBlock.append("\n当前账本暂无已有记录。\n");
        }

        String modeDirective = targetEntryId != null
                ? "当前用户正在编辑指定记录 id=" + targetEntryId + "，请务必输出 action=\"UPDATE\"，且 updates 中仅修改该条记录的指定字段。"
                : """
                  意图判断（CREATE 新增记账 vs UPDATE 修改已有账单）：
                  - 当用户表达“修改/改一下/改成/写错了/记错了/把第一条/第二条/刚才那笔/某月某日某笔的日期、金额、分类、标签、标题、支付方式或备注改成…”时，必须输出 action="UPDATE"，并从上方已有记录中精准匹配对应的 entryId（例如“第一条”对应 #1）。
                  - 当用户描述新的消费或收入时，输出 action="CREATE"，并在 entries 中返回新增草稿。
                  """;

        return """
                你是成熟中文记账 App（类似一木记账/钱迹）的 AI 记账与改账引擎。
                任务：根据用户的口语或文字，判断是「新增记账(CREATE)」还是「修改已有记录(UPDATE)」，输出严格 JSON。

                当前参考日期：%s（%s）。请将“今天、昨天、前天、大前天、上周X、X月X号”等相对时间准确换算为 YYYY-MM-DD；新增未提及日期时默认使用 %s。

                允许的分类如下（必须严格从下列 categoryKey 中选择）：
                %s
                %s
                %s
                %s
                各支出二级分类精准判定标准（务必按实际商品/事项归类到具体的二级 categoryKey，严禁笼统乱分）：
                - 【餐饮美食】dining（正餐外卖）：午晚餐、堂食、外卖、面条、米粉、火锅、烧烤、快餐等**正餐饮品外的主餐**。
                - 【餐饮美食】breakfast（早餐宵夜）：早餐、包子油条豆浆、夜宵烧烤小龙虾。
                - 【餐饮美食】drink（奶茶咖啡）：奶茶、咖啡、果汁、可乐/饮料、酸奶等**饮品**。
                - 【餐饮美食】snack（零食甜品）：蛋糕、甜品、面包糕点、冰淇淋、薯片/坚果/糖果等**休闲零食**（新鲜水果归 fresh_produce）。
                - 【餐饮美食】fresh_produce（买菜生鲜）：蔬菜、新鲜水果（苹果/草莓/西瓜/车厘子等）、买菜、肉蛋禽鱼虾、米面粮油调味品等**生鲜食材**。
                - 【交通出行】subway（地铁公交）：地铁、公交车、乘车码、交通卡充值。
                - 【交通出行】transport（打车出行）：打车、网约车、滴滴、出租车、代驾。
                - 【交通出行】bike_commute（共享单车）：美团/哈啰/青桔共享单车、电单车骑行卡。
                - 【交通出行】fuel_parking（加油）：加油、油费、汽车充电。
                - 【交通出行】train_flight（火车机票）：高铁、动车、火车票、机票、长途大巴。
                - 【日用百货】daily_goods（日用消耗）：抽纸/卷纸/湿巾、洗衣液/洗洁精、洗发水/沐浴露/牙膏牙刷、垃圾袋等**居家日化耗材**。
                - 【日用百货】supermarket（超市便利）：超市综合采购、711/罗森/全家等便利店购物。
                - 【日用百货】home_furnish（家居百货）：家具、家纺床品、收纳盒、锅碗厨具、雨伞、五金家居维修。
                - 【日用百货】express_service（快递服务）：寄快递、干洗洗衣、家政保洁、开锁配钥匙。
                - 【住房缴费】housing（房租物业）：房租、物业费、暖气费、车位月租。
                - 【住房缴费】utilities（水电燃气）：水费、电费、燃气费/天然气/煤气费。
                - 【住房缴费】communication（话费宽带）：充话费、手机月租、流量包、宽带网费。
                - 【服饰美容】shopping（服饰鞋包）：衣服、裤子、鞋袜、包包、首饰配饰。
                - 【服饰美容】beauty（护肤美妆）：护肤品、面膜、彩妆口红、理发美发、美甲美容。
                - 【休闲运动】entertainment（电影玩乐）：电影票、KTV、剧本杀、密室、演唱会/展览门票。
                - 【休闲运动】fitness（运动健身）：健身房、羽毛球/篮球/游泳馆、瑜伽课、运动装备。
                - 【休闲运动】game_recharge（游戏充值）：手游/端游/主机游戏充值、买游戏、点券皮肤。
                - 【休闲运动】subscription（会员订阅）：视频/音乐/网盘/AI/软件会员与自动续费。
                - 【医疗健康】medical（看病买药）：医院挂号看病、药店买药、住院治疗。
                - 【医疗健康】checkup（体检保健）：体检、洗牙/牙科、保健品维生素、口罩/医疗器械。
                - 【文化教育】education（书籍课程）：买书、网课培训、考证/考试报名费、学费。
                - 【文化教育】stationery（文具办公）：文具、打印复印、办公用品。
                - 【人情社交】social（请客送礼）：请客吃饭、送礼物、伴手礼。
                - 【人情社交】red_packet_out（红包份子）：发微信红包、婚丧随礼、份子钱。
                - 【人情社交】family_care（孝敬家人）：给父母/长辈转账、给家用、赡养费。
                - 【母婴宠物】pet（宠物开销）：猫粮狗粮、猫砂、宠物洗澡/驱虫/看病/玩具。
                - 【母婴宠物】baby（母婴亲子）：奶粉、尿不湿、婴儿用品、儿童玩具/童装/早教。
                - 【金融保险】loan_repay（房贷车贷）：还房贷、车贷、信用卡分期/花呗白条利息。
                - 【金融保险】insurance（商业保险）：车险、医保、重疾险、意外险、百万医疗。
                - 若列表中有用户自定义分类，且消费商品或用户口述的标签名与该自定义分类吻合时，优先选用该自定义分类。

                支付方式可选：微信支付、支付宝、银行卡、现金、其他（新增未提及默认“微信支付”）。

                规则：
                1. CREATE 模式：一句话包含多笔不同类目消费（如“买苹果25，买抽纸18，喝奶茶16”），必须逐笔拆分并按实际商品分类（fresh_produce / daily_goods / drink）。纠偏口语数字（“两百八”=280）。收入填 type="INCOME"。
                   - 若用户提到“不计入预算 / 不算预算 / 排除预算”，该条设 excludeFromBudget=true；
                   - 若用户提到“不计入收支 / 不算收支 / 不算支出 / 不算收入 / 仅记录不统计”，该条设 excludeFromSummary=true（支出同时设 excludeFromBudget=true）。未提及则均为 false。
                2. UPDATE 模式：
                   - entryId 必须是上方已有记录列表里真实存在的数字 id。
                   - 用户只说改日期/金额/分类/标签/标题/支付方式/备注/不计入预算/不计入收支中的某几项时，只填需要修改的字段（未提及的字段不要乱改，保持 null 或省略）。
                   - 例如用户说“第一条坐地铁日期改成今天”，updates 返回该条的 entryId 和 entryDate="%s"；若说“把买可乐金额改成15，标签改成餐饮”，则返回 amount=15、categoryKey="dining"；若说“改为不计入预算”，返回 excludeFromBudget=true。

                只输出 JSON 对象，两种输出格式二选一：
                【格式A：新增记账】
                {
                  "action": "CREATE",
                  "summary": "已为你识别 2 笔支出，共 43.00 元",
                  "entries": [
                    {
                      "type": "EXPENSE",
                      "amount": 25.00,
                      "categoryKey": "fresh_produce",
                      "title": "买苹果",
                      "note": "水果店",
                      "entryDate": "%s",
                      "paymentMethod": "微信支付",
                      "walletId": null,
                      "excludeFromBudget": false,
                      "excludeFromSummary": false
                    }
                  ]
                }
                【格式B：修改已有记录】
                {
                  "action": "UPDATE",
                  "summary": "已识别 1 条修改：将「坐地铁」日期改为 %s",
                  "updates": [
                    {
                      "entryId": 108,
                      "entryDate": "%s",
                      "amount": null,
                      "categoryKey": null,
                      "categoryName": null,
                      "type": null,
                      "title": null,
                      "paymentMethod": null,
                      "note": null,
                      "excludeFromBudget": null,
                      "excludeFromSummary": null,
                      "reason": "将第1条「坐地铁」的日期改为 %s"
                    }
                  ]
                }
                """.formatted(
                baseDate,
                chineseDayOfWeek(baseDate),
                baseDate,
                LedgerCategoryCatalog.promptCategorySpec(customCategories),
                walletBlock,
                existingBlock,
                modeDirective,
                baseDate,
                baseDate,
                baseDate,
                baseDate,
                baseDate
        );
    }

    private AiDtos.LedgerParseResponse parseLedgerResponse(
            String rawJson, String transcript, LocalDate baseDate, String sourceType,
            List<LedgerCustomCategory> customCategories,
            List<LedgerEntry> editableCandidates,
            List<LedgerWallet> activeWallets,
            Long targetEntryId) {
        try {
            JsonNode root = objectMapper.readTree(extractJsonObject(rawJson));
            String action = root.path("action").asText("").trim().toUpperCase();
            JsonNode updatesNode = root.path("updates");
            JsonNode entriesNode = root.path("entries");

            boolean isUpdate = "UPDATE".equals(action)
                    || targetEntryId != null
                    || (updatesNode.isArray() && updatesNode.size() > 0 && (!entriesNode.isArray() || entriesNode.isEmpty()));

            if (isUpdate) {
                return parseUpdateResponse(root, updatesNode, transcript, baseDate, customCategories, editableCandidates, targetEntryId);
            }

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
                    String note = item.path("note").asText("").trim();
                    category = refineExpenseCategoryIfMisclassified(type, category, title, note, customCategories);
                    if (title.isEmpty()) {
                        title = category.name();
                    }
                    String payment = LedgerCategoryCatalog.normalizePaymentMethod(item.path("paymentMethod").asText(""));
                    LedgerWallet matchedWallet = resolveMatchedWallet(type, item, transcript, title, note, activeWallets);
                    boolean exclSummary = resolveExcludeFromSummary(item, entriesNode.size() == 1 ? transcript : "", title, note);
                    boolean exclBudget = !LedgerCategoryCatalog.TYPE_INCOME.equals(type)
                            && (exclSummary || resolveExcludeFromBudget(item, entriesNode.size() == 1 ? transcript : "", title, note));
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
                            truncate(transcript, 500),
                            matchedWallet != null ? matchedWallet.getId() : null,
                            matchedWallet != null ? matchedWallet.getName() : null,
                            exclBudget,
                            exclSummary
                    ));
                }
            }

            if (drafts.isEmpty()) {
                throw new IllegalArgumentException("没有识别到有效金额或要修改的账单，可以这样说：「买苹果25」或「第一条日期改成今天」");
            }

            String summary = root.path("summary").asText("").trim();
            if (summary.isEmpty()) {
                BigDecimal sum = drafts.stream().map(AiDtos.LedgerDraft::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
                summary = "已识别 " + drafts.size() + " 笔记录，合计 ¥" + sum.setScale(2, RoundingMode.HALF_UP);
            }
            return new AiDtos.LedgerParseResponse(transcript, drafts, summary, "CREATE", List.of());
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("解析速记结果失败: {}", rawJson, e);
            throw new RuntimeException("速记解析失败，请换一种说法重试");
        }
    }

    private AiDtos.LedgerParseResponse parseUpdateResponse(
            JsonNode root,
            JsonNode updatesNode,
            String transcript,
            LocalDate baseDate,
            List<LedgerCustomCategory> customCategories,
            List<LedgerEntry> editableCandidates,
            Long targetEntryId) {
        if (editableCandidates == null || editableCandidates.isEmpty()) {
            throw new IllegalArgumentException("当前账本还没有可修改的记录");
        }
        Map<Long, LedgerEntry> candidateById = new LinkedHashMap<>();
        for (LedgerEntry e : editableCandidates) {
            candidateById.put(e.getId(), e);
        }

        List<AiDtos.LedgerUpdateProposal> proposals = new ArrayList<>();
        if (updatesNode != null && updatesNode.isArray()) {
            for (JsonNode item : updatesNode) {
                Long id = item.path("entryId").isIntegralNumber()
                        ? item.path("entryId").asLong()
                        : (item.path("entryId").isTextual() ? parseLongOrNull(item.path("entryId").asText()) : null);
                if (id == null && targetEntryId != null) {
                    id = targetEntryId;
                }
                if (id == null || !candidateById.containsKey(id)) {
                    continue;
                }
                LedgerEntry original = candidateById.get(id);
                AiDtos.LedgerDraft before = toDraftSnapshot(original);

                String rawType = readOptionalText(item.path("type"));
                String nextType = rawType != null ? LedgerCategoryCatalog.normalizeType(rawType) : original.getType();

                BigDecimal parsedAmt = parsePositiveAmount(item.path("amount"));
                BigDecimal nextAmount = parsedAmt != null ? parsedAmt : original.getAmount().setScale(2, RoundingMode.HALF_UP);

                String rawDate = readOptionalText(item.path("entryDate"));
                LocalDate nextDate = rawDate != null ? parseDateOrDefault(rawDate, original.getEntryDate()) : original.getEntryDate();

                String rawTitle = readOptionalText(item.path("title"));
                String nextTitle = rawTitle != null ? truncate(rawTitle, 100) : original.getTitle();

                JsonNode noteNode = item.path("note");
                String nextNote = (!noteNode.isMissingNode() && !noteNode.isNull())
                        ? truncate(noteNode.asText("").trim(), 300)
                        : (original.getNote() == null ? "" : original.getNote());

                String rawPayment = readOptionalText(item.path("paymentMethod"));
                String nextPayment = rawPayment != null
                        ? LedgerCategoryCatalog.normalizePaymentMethod(rawPayment)
                        : original.getPaymentMethod();

                String rawCatKey = readOptionalText(item.path("categoryKey"));
                String rawCatName = readOptionalText(item.path("categoryName"));
                LedgerCategoryCatalog.Category nextCat;
                if (rawCatKey != null || rawCatName != null) {
                    nextCat = LedgerCategoryCatalog.resolve(nextType, rawCatKey, rawCatName, customCategories);
                } else if (!Objects.equals(nextType, original.getType())) {
                    nextCat = LedgerCategoryCatalog.resolve(nextType, "", "", customCategories);
                } else {
                    nextCat = new LedgerCategoryCatalog.Category(
                            original.getCategoryKey(), original.getCategoryName(), original.getCategoryEmoji(), original.getType());
                    if (rawTitle != null) {
                        nextCat = refineExpenseCategoryIfMisclassified(nextType, nextCat, nextTitle, nextNote, customCategories);
                    }
                }

                Boolean rawExclSummary = readOptionalBoolean(item.path("excludeFromSummary"));
                Boolean rawExclBudget = readOptionalBoolean(item.path("excludeFromBudget"));
                boolean nextExclSummary = rawExclSummary != null ? rawExclSummary : original.isExcludedFromSummary();
                boolean nextExclBudget = !LedgerCategoryCatalog.TYPE_INCOME.equals(nextType)
                        && (nextExclSummary || (rawExclBudget != null ? rawExclBudget : original.isExcludedFromBudget()));

                AiDtos.LedgerDraft after = new AiDtos.LedgerDraft(
                        nextType,
                        nextAmount,
                        nextCat.key(),
                        nextCat.name(),
                        nextCat.emoji(),
                        nextTitle,
                        nextNote,
                        nextDate.toString(),
                        nextPayment,
                        original.getSourceType(),
                        original.getRawInput(),
                        LedgerCategoryCatalog.TYPE_INCOME.equals(nextType) ? null : original.getWalletId(),
                        LedgerCategoryCatalog.TYPE_INCOME.equals(nextType) ? null : original.getWalletName(),
                        nextExclBudget,
                        nextExclSummary
                );

                List<String> changedFields = detectChangedFields(before, after);
                if (changedFields.isEmpty()) {
                    continue;
                }
                String reason = readOptionalText(item.path("reason"));
                if (reason == null) {
                    reason = "修改「" + before.title() + "」的" + String.join("、", changedFields.stream().map(this::fieldLabel).toList());
                }
                proposals.add(new AiDtos.LedgerUpdateProposal(original.getId(), before, after, changedFields, reason));
            }
        }

        if (proposals.isEmpty()) {
            throw new IllegalArgumentException("未识别出要修改的具体账单或变更项，可以这样说：「第一条坐地铁日期改成今天」或「把买可乐金额改成15块」");
        }

        String summary = readOptionalText(root.path("summary"));
        if (summary == null) {
            summary = "已为你识别 " + proposals.size() + " 条修改，请核对后确认更新";
        }
        return new AiDtos.LedgerParseResponse(transcript, List.of(), summary, "UPDATE", proposals);
    }

    private AiDtos.LedgerDraft toDraftSnapshot(LedgerEntry e) {
        return new AiDtos.LedgerDraft(
                e.getType(),
                e.getAmount().setScale(2, RoundingMode.HALF_UP),
                e.getCategoryKey(),
                e.getCategoryName(),
                e.getCategoryEmoji(),
                e.getTitle(),
                e.getNote() == null ? "" : e.getNote(),
                e.getEntryDate() != null ? e.getEntryDate().toString() : "",
                e.getPaymentMethod(),
                e.getSourceType(),
                e.getRawInput(),
                e.getWalletId(),
                e.getWalletName(),
                e.isExcludedFromBudget(),
                e.isExcludedFromSummary()
        );
    }

    private LedgerWallet resolveMatchedWallet(
            String type,
            JsonNode item,
            String transcript,
            String title,
            String note,
            List<LedgerWallet> activeWallets) {
        if (LedgerCategoryCatalog.TYPE_INCOME.equals(type) || activeWallets == null || activeWallets.isEmpty()) {
            return null;
        }
        Long parsedId = null;
        JsonNode walletIdNode = item.path("walletId");
        if (walletIdNode.isIntegralNumber()) {
            parsedId = Long.valueOf(walletIdNode.asLong());
        } else if (walletIdNode.isTextual()) {
            parsedId = parseLongOrNull(walletIdNode.asText());
        }
        if (parsedId != null) {
            for (LedgerWallet w : activeWallets) {
                if (Objects.equals(w.getId(), parsedId)) return w;
            }
        }
        String parsedName = readOptionalText(item.path("walletName"));
        if (parsedName != null) {
            for (LedgerWallet w : activeWallets) {
                if (w.getName().equalsIgnoreCase(parsedName) || w.getName().contains(parsedName) || parsedName.contains(w.getName())) {
                    return w;
                }
            }
        }
        // 兜底：若用户原话明确提到“从/用 + 荷包名”或包含精确荷包名，自动绑定荷包。
        String combined = ((transcript == null ? "" : transcript) + " " + (title == null ? "" : title) + " " + (note == null ? "" : note)).trim();
        if (combined.isEmpty()) return null;
        boolean mentionsWalletCue = combined.contains("荷包") || combined.contains("基金")
                || combined.contains("钱包") || combined.contains("支取") || combined.contains("从") || combined.contains("用");
        if (!mentionsWalletCue) return null;
        List<LedgerWallet> hits = new ArrayList<>();
        for (LedgerWallet w : activeWallets) {
            String name = w.getName() == null ? "" : w.getName().trim();
            if (name.length() >= 2 && combined.contains(name)) {
                hits.add(w);
            }
        }
        if (hits.size() == 1) {
            return hits.get(0);
        }
        return null;
    }

    private List<String> detectChangedFields(AiDtos.LedgerDraft before, AiDtos.LedgerDraft after) {
        List<String> changed = new ArrayList<>();
        if (!Objects.equals(before.entryDate(), after.entryDate())) changed.add("entryDate");
        if (before.amount().compareTo(after.amount()) != 0) changed.add("amount");
        if (!Objects.equals(before.categoryKey(), after.categoryKey())) changed.add("categoryKey");
        if (!Objects.equals(before.type(), after.type())) changed.add("type");
        if (!Objects.equals(before.title(), after.title())) changed.add("title");
        if (!Objects.equals(before.paymentMethod(), after.paymentMethod())) changed.add("paymentMethod");
        if (!Objects.equals(before.note() == null ? "" : before.note(), after.note() == null ? "" : after.note())) changed.add("note");
        if (before.excludeFromBudget() != after.excludeFromBudget()) changed.add("excludeFromBudget");
        if (before.excludeFromSummary() != after.excludeFromSummary()) changed.add("excludeFromSummary");
        return changed;
    }

    private String fieldLabel(String field) {
        return switch (field) {
            case "entryDate" -> "日期";
            case "amount" -> "金额";
            case "categoryKey" -> "分类标签";
            case "type" -> "收支类型";
            case "title" -> "事项名称";
            case "paymentMethod" -> "支付方式";
            case "note" -> "备注";
            case "excludeFromBudget" -> "预算计入状态";
            case "excludeFromSummary" -> "收支计入状态";
            default -> field;
        };
    }

    private Boolean readOptionalBoolean(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        if (node.isBoolean()) return node.asBoolean();
        String s = node.asText("").trim().toLowerCase();
        if ("true".equals(s) || "1".equals(s)) return Boolean.TRUE;
        if ("false".equals(s) || "0".equals(s)) return Boolean.FALSE;
        return null;
    }

    private boolean resolveExcludeFromSummary(JsonNode item, String transcript, String title, String note) {
        Boolean explicit = readOptionalBoolean(item.path("excludeFromSummary"));
        if (explicit != null) return explicit;
        String combined = ((transcript == null ? "" : transcript) + " " + (title == null ? "" : title) + " " + (note == null ? "" : note));
        return combined.contains("不计入收支") || combined.contains("不算收支")
                || combined.contains("不计收支") || combined.contains("不算支出")
                || combined.contains("不算收入") || combined.contains("不计入统计");
    }

    private boolean resolveExcludeFromBudget(JsonNode item, String transcript, String title, String note) {
        Boolean explicit = readOptionalBoolean(item.path("excludeFromBudget"));
        if (explicit != null) return explicit;
        String combined = ((transcript == null ? "" : transcript) + " " + (title == null ? "" : title) + " " + (note == null ? "" : note));
        return combined.contains("不计入预算") || combined.contains("不算预算")
                || combined.contains("不计预算") || combined.contains("排除预算");
    }

    private String readOptionalText(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        String text = node.asText("").trim();
        return text.isEmpty() ? null : text;
    }

    private Long parseLongOrNull(String raw) {
        try {
            return raw == null || raw.isBlank() ? null : Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return null;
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

    /**
     * 对明显误判的系统支出分类做二次精准纠偏（例如把抽纸/洗衣液误归成瓜果蔬菜或购物，或把买水果/买菜误归成零食/餐饮）。
     * 严格尊重用户自定义分类，且避开“牛肉面/水果茶/番茄炒蛋/火锅”等已做熟餐食或饮品。
     */
    static LedgerCategoryCatalog.Category refineExpenseCategoryIfMisclassified(
            String type,
            LedgerCategoryCatalog.Category resolved,
            String title,
            String note,
            List<LedgerCustomCategory> customCategories) {
        if (!LedgerCategoryCatalog.TYPE_EXPENSE.equals(type) || resolved == null) {
            return resolved;
        }
        // 已命中账本自定义分类时不覆盖
        if (resolved.key().startsWith("custom_")) {
            return resolved;
        }
        String text = ((title == null ? "" : title) + " " + (note == null ? "" : note)).trim();
        if (text.isEmpty()) {
            return resolved;
        }
        // 若商品文字明确命中了某个自定义支出分类名，优先归到自定义分类
        if (customCategories != null) {
            for (LedgerCustomCategory custom : customCategories) {
                if (LedgerCategoryCatalog.TYPE_EXPENSE.equals(LedgerCategoryCatalog.normalizeType(custom.getType()))
                        && custom.getName() != null && !custom.getName().isBlank()
                        && text.contains(custom.getName())) {
                    return new LedgerCategoryCatalog.Category(custom.getCategoryKey(), custom.getName(), "🏷️", type);
                }
            }
        }

        // 1. 明确属于生活用品（居家日化/消耗品）
        if (containsAny(text,
                "抽纸", "卷纸", "卫生纸", "纸巾", "湿巾", "洗脸巾", "厨房纸", "棉柔巾",
                "洗衣液", "洗衣粉", "洗衣凝珠", "洗洁精", "柔顺剂", "漂白水", "消毒液", "洁厕灵",
                "洗发水", "洗发露", "沐浴露", "护发素", "牙膏", "牙刷", "漱口水", "肥皂", "香皂", "洗手液",
                "垃圾袋", "保鲜膜", "保鲜袋", "衣架", "拖把", "扫把", "抹布", "百洁布", "粘毛器",
                "生活用品", "日用品", "日用商品", "卫生巾", "护垫", "剃须刀", "电池", "插线板", "收纳盒")) {
            return LedgerCategoryCatalog.findSystemExpense("daily_goods");
        }

        // 2. 明确属于瓜果蔬菜/生鲜食材（排除已做熟的餐食/奶茶水果茶）
        boolean looksCookedMealOrDrink = containsAny(text,
                "奶茶", "果茶", "果汁", "气泡水", "咖啡", "拿铁", "蛋糕", "派", "披萨", "汉堡", "三明治",
                "炒", "面", "粉", "粥", "饭", "火锅", "烧烤", "烤肉", "麻辣烫", "外卖", "食堂", "餐厅",
                "灌饼", "包子", "饺子", "馄饨", "沙拉", "快餐", "便当", "干锅", "焖锅");
        if (!looksCookedMealOrDrink && containsAny(text,
                "买菜", "菜市场", "瓜果", "蔬菜", "水果", "生鲜", "青菜", "白菜", "生菜", "菠菜", "油麦菜",
                "西红柿", "番茄", "黄瓜", "土豆", "茄子", "辣椒", "西兰花", "萝卜", "豆角", "葱姜蒜", "香菜",
                "苹果", "香蕉", "草莓", "西瓜", "哈密瓜", "橘子", "柑橘", "橙子", "柚子", "梨", "桃子", "水蜜桃",
                "葡萄", "提子", "车厘子", "樱桃", "蓝莓", "芒果", "榴莲", "火龙果", "猕猴桃", "荔枝", "龙眼", "山竹",
                "猪肉", "五花肉", "排骨", "牛肉", "羊肉", "鸡胸肉", "鸡蛋", "鸭蛋", "豆腐", "金针菇", "香菇",
                "活虾", "基围虾", "螃蟹", "大米", "面粉", "食用油", "酱油", "陈醋", "食盐")) {
            return LedgerCategoryCatalog.findSystemExpense("fresh_produce");
        }

        // 3. 明确属于通讯/宽带/水电燃气/物业房租/快递/宠物（精准落入细分二级类目）
        if (containsAny(text, "宽带费", "宽带", "网费")) {
            return LedgerCategoryCatalog.findSystemExpense("broadband");
        }
        if (containsAny(text, "话费", "充话费", "手机费", "流量包")) {
            return LedgerCategoryCatalog.findSystemExpense("communication");
        }
        if (containsAny(text, "电费") && !containsAny(text, "水费", "水电")) {
            return LedgerCategoryCatalog.findSystemExpense("electricity");
        }
        if (containsAny(text, "水费") && !containsAny(text, "电费", "水电")) {
            return LedgerCategoryCatalog.findSystemExpense("water_fee");
        }
        if (containsAny(text, "燃气费", "燃气", "煤气费", "天然气") && !containsAny(text, "水电")) {
            return LedgerCategoryCatalog.findSystemExpense("gas_fee");
        }
        if (containsAny(text, "物业费")) {
            return LedgerCategoryCatalog.findSystemExpense("property_fee");
        }
        if (containsAny(text, "房租", "租金")) {
            return LedgerCategoryCatalog.findSystemExpense("housing");
        }
        if (containsAny(text, "寄快递", "快递费", "顺丰", "闪送", "跑腿")) {
            return LedgerCategoryCatalog.findSystemExpense("express_service");
        }
        if (containsAny(text, "猫粮", "狗粮", "猫砂", "猫条", "宠物洗澡", "宠物驱虫", "宠物医院")) {
            return LedgerCategoryCatalog.findSystemExpense("pet");
        }

        return resolved;
    }

    private static boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }
}
