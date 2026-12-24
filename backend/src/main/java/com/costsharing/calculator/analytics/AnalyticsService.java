package com.costsharing.calculator.analytics;

import com.costsharing.calculator.auth.Account;
import com.costsharing.calculator.auth.AccountRepository;
import com.costsharing.calculator.entity.Bill;
import com.costsharing.calculator.entity.Calculator;
import com.costsharing.calculator.ledger.*;
import com.costsharing.calculator.repository.BillRepository;
import com.costsharing.calculator.repository.CalculatorRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private static final ZoneId BIZ_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public static final Set<String> ALLOWED_EVENTS = Set.of(
            "app_open",
            "page_view",
            "empty_sample_click",
            "input_mode_switch",
            "voice_start",
            "voice_fail",
            "parse_result",
            "manual_modal_open",
            "entry_saved",
            "quick_template_used",
            "budget_saved",
            "ledger_filter_used",
            "export_triggered",
            "calculator_saved",
            "split_sync_saved",
            "book_created",
            "invite_action",
            "subscribe_action",
            "theme_applied"
    );

    private static final Set<String> FORBIDDEN_PROP_KEYS = Set.of(
            "text", "rawinput", "note", "title", "transcript", "openid", "token", "password", "secret"
    );

    private static final Map<String, String> EVENT_LABELS = Map.ofEntries(
            Map.entry("app_open", "打开小程序"),
            Map.entry("page_view", "浏览页面"),
            Map.entry("empty_sample_click", "点击空态体验示例"),
            Map.entry("input_mode_switch", "切换语音/打字"),
            Map.entry("voice_start", "按住开始录音"),
            Map.entry("voice_fail", "录音异常/拒权"),
            Map.entry("parse_result", "速记解析结果"),
            Map.entry("manual_modal_open", "打开手动记账"),
            Map.entry("entry_saved", "保存记账流水"),
            Map.entry("quick_template_used", "使用快捷/固定模板"),
            Map.entry("budget_saved", "设置月度预算"),
            Map.entry("ledger_filter_used", "使用查账筛选"),
            Map.entry("export_triggered", "导出报表/长图"),
            Map.entry("calculator_saved", "保存分账账单"),
            Map.entry("split_sync_saved", "分账回写记账本"),
            Map.entry("book_created", "新建共享账本"),
            Map.entry("invite_action", "邀请同伴动作"),
            Map.entry("subscribe_action", "订阅提醒授权"),
            Map.entry("theme_applied", "切换主题装扮")
    );

    private final AnalyticsEventRepository eventRepo;
    private final AnalyticsExcludedAccountRepository excludedRepo;
    private final AccountRepository accountRepo;
    private final LedgerEntryRepository entryRepo;
    private final LedgerBookRepository bookRepo;
    private final LedgerBookMemberRepository memberRepo;
    private final CalculatorRepository calculatorRepo;
    private final BillRepository billRepo;
    private final ObjectMapper objectMapper;

    @Value("${analytics.test-account-ids:1,7}")
    private String configuredTestAccountIds;

    @Value("${analytics.retention-days:180}")
    private int retentionDays;

    @Scheduled(cron = "0 30 3 * * *", zone = "Asia/Shanghai")
    @Transactional
    public int purgeExpiredEvents() {
        int keepDays = Math.max(30, retentionDays);
        LocalDateTime cutoff = LocalDateTime.now(BIZ_ZONE).minusDays(keepDays);
        int deleted = eventRepo.deleteOlderThan(cutoff);
        if (deleted > 0) {
            log.info("[Analytics] Purged {} expired analytics events older than {} days (cutoff={})", deleted, keepDays, cutoff);
        }
        return deleted;
    }

    public int ingest(Account account, AnalyticsDtos.IngestRequest request) {
        if (account == null || request == null || request.events() == null || request.events().isEmpty()) {
            return 0;
        }
        List<AnalyticsEvent> batch = new ArrayList<>();
        int limit = Math.min(request.events().size(), 50);
        for (int i = 0; i < limit; i++) {
            AnalyticsDtos.EventItem item = request.events().get(i);
            if (item == null || item.eventName() == null) continue;
            String name = item.eventName().trim();
            if (!ALLOWED_EVENTS.contains(name)) continue;

            AnalyticsEvent ev = new AnalyticsEvent();
            ev.setAccountId(account.getId());
            ev.setEventName(name);
            ev.setSessionId(trimTo(item.sessionId(), 64));
            ev.setPage(trimTo(item.page(), 64));
            ev.setBookId(item.bookId());
            ev.setClientVersion(trimTo(item.clientVersion(), 32));
            ev.setPropsJson(serializeSanitizedProps(item.props()));
            batch.add(ev);
        }
        if (batch.isEmpty()) return 0;
        eventRepo.saveAll(batch);
        return batch.size();
    }

    public void excludeAccount(Long accountId, String reason) {
        if (accountId == null) return;
        excludedRepo.save(new AnalyticsExcludedAccount(accountId, reason));
    }

    public void unexcludeAccount(Long accountId) {
        if (accountId == null) return;
        if (excludedRepo.existsById(accountId)) {
            excludedRepo.deleteById(accountId);
        }
    }

    public AnalyticsDtos.DashboardResponse buildDashboard(int rawDays, boolean excludeTestAccounts) {
        boolean allTime = (rawDays == 0);
        int days = allTime ? 0 : Math.max(1, Math.min(rawDays < 0 ? 14 : rawDays, 90));
        boolean todayMode = (days == 1);
        int chartDays = allTime ? 30 : days;
        Set<Long> testAccountSet = parseTestAccountIds();
        Set<Long> manualExcludedSet = excludedRepo.findAll().stream()
                .map(AnalyticsExcludedAccount::getAccountId)
                .collect(Collectors.toSet());
        LocalDate today = LocalDate.now(BIZ_ZONE);
        LocalDate rangeStart = allTime ? LocalDate.of(2020, 1, 1) : today.minusDays(days - 1L);
        LocalDate chartStart = today.minusDays(chartDays - 1L);
        LocalDate d7Start = today.minusDays(6);
        LocalDateTime rangeStartDt = rangeStart.atStartOfDay();

        List<Account> allAccounts = accountRepo.findAll();
        List<LedgerEntry> allEntries = entryRepo.findAll();
        List<LedgerBook> allBooks = bookRepo.findAll();
        List<LedgerBookMember> allMembers = memberRepo.findAll();
        List<Calculator> allCalculators = calculatorRepo.findAll();
        List<Bill> allBills = billRepo.findAll();
        List<AnalyticsEvent> rangeEvents = eventRepo.findByCreatedAtGreaterThanEqualOrderByCreatedAtAsc(rangeStartDt);

        // 识别审核机器人 / 体验沙箱爬虫：
        // 规则 1：仅在 trial/develop 环境出现过（从未在 release 正式版出现）且无真实记账/分账数据
        // 规则 2：无任何业务数据且与其他零数据账号在 3 秒内并发建号（典型微信自动审核并发爬虫）
        Map<Long, Set<String>> envByAccount = new HashMap<>();
        for (Object[] pair : eventRepo.findDistinctAccountClientVersions()) {
            if (pair == null || pair.length < 2 || pair[0] == null || pair[1] == null) continue;
            Long aid = ((Number) pair[0]).longValue();
            String env = String.valueOf(pair[1]).trim().toLowerCase();
            if (!env.isEmpty()) {
                envByAccount.computeIfAbsent(aid, k -> new HashSet<>()).add(env);
            }
        }
        Set<Long> accountsWithRealData = new HashSet<>();
        for (LedgerEntry e : allEntries) {
            if (e.getAccountId() != null) accountsWithRealData.add(e.getAccountId());
        }
        for (Bill b : allBills) {
            if (b.getCreatedBy() != null) accountsWithRealData.add(b.getCreatedBy());
        }
        for (Calculator c : allCalculators) {
            if (c.getOwnerId() != null) accountsWithRealData.add(c.getOwnerId());
        }
        Map<Long, LocalDateTime> earliestBookAt = new HashMap<>();
        for (LedgerBook b : allBooks) {
            if (b.getOwnerId() == null) continue;
            if (!b.isPersonal()) accountsWithRealData.add(b.getOwnerId());
            if (b.getCreatedAt() != null) {
                earliestBookAt.merge(b.getOwnerId(), b.getCreatedAt(), (a, c) -> a.isBefore(c) ? a : c);
            }
        }

        Map<Long, String> botReasonMap = new LinkedHashMap<>();
        for (Account a : allAccounts) {
            Long aid = a.getId();
            if (testAccountSet.contains(aid)) continue;
            if (manualExcludedSet.contains(aid)) {
                botReasonMap.put(aid, "MANUAL_BOT");
                continue;
            }
            Set<String> envs = envByAccount.getOrDefault(aid, Set.of());
            boolean onlySandboxEnv = !envs.isEmpty() && !envs.contains("release")
                    && (envs.contains("trial") || envs.contains("develop"));
            if (onlySandboxEnv && !accountsWithRealData.contains(aid)) {
                botReasonMap.put(aid, "TRIAL_BOT");
            }
        }
        // 规则 2：零数据账号 3 秒内并发创建聚类
        List<Map.Entry<Long, LocalDateTime>> zeroDataTimestamps = earliestBookAt.entrySet().stream()
                .filter(en -> !testAccountSet.contains(en.getKey())
                        && !accountsWithRealData.contains(en.getKey())
                        && !envByAccount.getOrDefault(en.getKey(), Set.of()).contains("release"))
                .sorted(Map.Entry.comparingByValue())
                .toList();
        for (int i = 0; i < zeroDataTimestamps.size(); i++) {
            LocalDateTime ti = zeroDataTimestamps.get(i).getValue();
            boolean burst = false;
            if (i > 0 && Math.abs(java.time.Duration.between(zeroDataTimestamps.get(i - 1).getValue(), ti).toMillis()) <= 3000) {
                burst = true;
            }
            if (!burst && i + 1 < zeroDataTimestamps.size()
                    && Math.abs(java.time.Duration.between(ti, zeroDataTimestamps.get(i + 1).getValue()).toMillis()) <= 3000) {
                burst = true;
            }
            if (burst) {
                botReasonMap.putIfAbsent(zeroDataTimestamps.get(i).getKey(), "BURST_BOT");
            }
        }

        Set<Long> allExcludedSet = new HashSet<>(testAccountSet);
        allExcludedSet.addAll(botReasonMap.keySet());

        Map<Long, Account> accountMap = new LinkedHashMap<>();
        for (Account a : allAccounts) {
            if (excludeTestAccounts && allExcludedSet.contains(a.getId())) continue;
            accountMap.put(a.getId(), a);
        }
        Set<Long> validAccountIds = accountMap.keySet();

        // 计算每位用户的首访时间、最近活跃时间、活跃日期集合、业务统计
        Map<Long, LocalDateTime> firstSeenMap = new HashMap<>();
        Map<Long, LocalDateTime> lastActiveMap = new HashMap<>();
        Map<Long, Set<LocalDate>> activeDatesMap = new HashMap<>();
        Map<Long, Integer> entryCountMap = new HashMap<>();
        Map<Long, Integer> voiceCountMap = new HashMap<>();
        Map<Long, Integer> textCountMap = new HashMap<>();
        Map<Long, Integer> manualCountMap = new HashMap<>();
        Map<Long, Integer> calcCountMap = new HashMap<>();
        Map<Long, Integer> billCountMap = new HashMap<>();
        Map<Long, Set<Long>> sharedBookMap = new HashMap<>();
        Map<Long, Integer> rangeOpensMap = new HashMap<>();
        Map<Long, Map<String, Integer>> userFeatureCounts = new HashMap<>();

        // 每日聚合容器 & 今日 24 小时分时段容器
        Map<LocalDate, Set<Long>> dailyDau = new LinkedHashMap<>();
        Map<LocalDate, Integer> dailyOpens = new LinkedHashMap<>();
        Map<LocalDate, Integer> dailyEntries = new LinkedHashMap<>();
        Map<LocalDate, Set<Long>> dailyNewUsers = new LinkedHashMap<>();
        for (int i = 0; i < chartDays; i++) {
            LocalDate d = chartStart.plusDays(i);
            dailyDau.put(d, new HashSet<>());
            dailyOpens.put(d, 0);
            dailyEntries.put(d, 0);
            dailyNewUsers.put(d, new HashSet<>());
        }
        Map<Integer, Set<Long>> hourlyDau = new LinkedHashMap<>();
        Map<Integer, Integer> hourlyOpens = new LinkedHashMap<>();
        Map<Integer, Integer> hourlyEntries = new LinkedHashMap<>();
        Map<Integer, Set<Long>> hourlyNewUsers = new LinkedHashMap<>();
        for (int h = 0; h < 24; h++) {
            hourlyDau.put(h, new HashSet<>());
            hourlyOpens.put(h, 0);
            hourlyEntries.put(h, 0);
            hourlyNewUsers.put(h, new HashSet<>());
        }

        // 1. 账本与共享成员数据（用于估算注册/首访时间及共享用户数）
        Map<Long, LedgerBook> bookMap = new HashMap<>();
        Map<Long, Set<Long>> rangeSharedBookMap = new HashMap<>();
        for (LedgerBook b : allBooks) {
            bookMap.put(b.getId(), b);
            if (!validAccountIds.contains(b.getOwnerId())) continue;
            recordFirstAndLast(firstSeenMap, lastActiveMap, activeDatesMap, b.getOwnerId(), b.getCreatedAt());
            if (!b.isPersonal()) {
                sharedBookMap.computeIfAbsent(b.getOwnerId(), k -> new HashSet<>()).add(b.getId());
                if (inRange(b.getCreatedAt(), rangeStart, today, allTime)) {
                    rangeSharedBookMap.computeIfAbsent(b.getOwnerId(), k -> new HashSet<>()).add(b.getId());
                }
            }
        }
        for (LedgerBookMember m : allMembers) {
            if (!validAccountIds.contains(m.getAccountId())) continue;
            LedgerBook b = bookMap.get(m.getBookId());
            LocalDateTime joinedDt = m.getJoinedAt() != null
                    ? LocalDateTime.ofInstant(m.getJoinedAt(), BIZ_ZONE)
                    : null;
            recordFirstAndLast(firstSeenMap, lastActiveMap, activeDatesMap, m.getAccountId(), joinedDt);
            if (b != null && !b.isPersonal()) {
                sharedBookMap.computeIfAbsent(m.getAccountId(), k -> new HashSet<>()).add(b.getId());
                if (inRange(joinedDt, rangeStart, today, allTime)) {
                    rangeSharedBookMap.computeIfAbsent(m.getAccountId(), k -> new HashSet<>()).add(b.getId());
                }
            }
        }

        // 2. 记账流水数据（覆盖历史真实数据 + 严格按所选时间区间聚合）
        long totalEntries = 0;
        int todayEntries = 0;
        long rangeEntries = 0;
        long rangeVoice = 0;
        long rangeText = 0;
        long rangeManual = 0;
        Map<Long, Integer> rangeEntryCountMap = new HashMap<>();
        Map<Long, Integer> rangeVoiceCountMap = new HashMap<>();
        Map<Long, Integer> rangeTextCountMap = new HashMap<>();
        Map<Long, Integer> rangeManualCountMap = new HashMap<>();
        for (LedgerEntry e : allEntries) {
            Long uid = e.getAccountId();
            if (!validAccountIds.contains(uid)) continue;
            totalEntries++;
            entryCountMap.merge(uid, 1, Integer::sum);
            String src = e.getSourceType() == null ? "MANUAL" : e.getSourceType().trim().toUpperCase();
            if ("VOICE".equals(src)) {
                voiceCountMap.merge(uid, 1, Integer::sum);
            } else if ("TEXT".equals(src)) {
                textCountMap.merge(uid, 1, Integer::sum);
            } else {
                manualCountMap.merge(uid, 1, Integer::sum);
            }
            LocalDateTime created = e.getCreatedAt();
            recordFirstAndLast(firstSeenMap, lastActiveMap, activeDatesMap, uid, created);
            if (inRange(created, rangeStart, today, allTime)) {
                rangeEntries++;
                rangeEntryCountMap.merge(uid, 1, Integer::sum);
                if ("VOICE".equals(src)) {
                    rangeVoice++;
                    rangeVoiceCountMap.merge(uid, 1, Integer::sum);
                    incUserFeature(userFeatureCounts, uid, "语音速记");
                } else if ("TEXT".equals(src)) {
                    rangeText++;
                    rangeTextCountMap.merge(uid, 1, Integer::sum);
                    incUserFeature(userFeatureCounts, uid, "文字速记");
                } else {
                    rangeManual++;
                    rangeManualCountMap.merge(uid, 1, Integer::sum);
                    incUserFeature(userFeatureCounts, uid, "手动记账");
                }
                LedgerBook eb = e.getBookId() != null ? bookMap.get(e.getBookId()) : null;
                if (eb != null && !eb.isPersonal()) {
                    rangeSharedBookMap.computeIfAbsent(uid, k -> new HashSet<>()).add(eb.getId());
                }
            }
            if (created != null) {
                LocalDate d = created.toLocalDate();
                if (d.equals(today)) {
                    todayEntries++;
                    int hr = created.getHour();
                    hourlyDau.get(hr).add(uid);
                    hourlyEntries.merge(hr, 1, Integer::sum);
                }
                if (dailyDau.containsKey(d)) {
                    dailyDau.get(d).add(uid);
                    dailyEntries.merge(d, 1, Integer::sum);
                }
            }
        }

        // 3. 分账计算器与分账账单
        Map<Long, Integer> rangeCalcCountMap = new HashMap<>();
        Map<Long, Integer> rangeBillCountMap = new HashMap<>();
        for (Calculator c : allCalculators) {
            Long uid = c.getOwnerId();
            if (!validAccountIds.contains(uid)) continue;
            calcCountMap.merge(uid, 1, Integer::sum);
            recordFirstAndLast(firstSeenMap, lastActiveMap, activeDatesMap, uid, c.getCreatedAt());
            if (inRange(c.getCreatedAt(), rangeStart, today, allTime)) {
                rangeCalcCountMap.merge(uid, 1, Integer::sum);
                incUserFeature(userFeatureCounts, uid, "分账计算");
            }
            if (c.getCreatedAt() != null) {
                LocalDate d = c.getCreatedAt().toLocalDate();
                if (dailyDau.containsKey(d)) {
                    dailyDau.get(d).add(uid);
                }
                if (d.equals(today)) {
                    hourlyDau.get(c.getCreatedAt().getHour()).add(uid);
                }
            }
        }
        for (Bill b : allBills) {
            Long uid = b.getCreatedBy();
            if (!validAccountIds.contains(uid)) continue;
            billCountMap.merge(uid, 1, Integer::sum);
            recordFirstAndLast(firstSeenMap, lastActiveMap, activeDatesMap, uid, b.getCreatedAt());
            if (inRange(b.getCreatedAt(), rangeStart, today, allTime)) {
                rangeBillCountMap.merge(uid, 1, Integer::sum);
                incUserFeature(userFeatureCounts, uid, "分账计算");
            }
            if (b.getCreatedAt() != null) {
                LocalDate d = b.getCreatedAt().toLocalDate();
                if (dailyDau.containsKey(d)) {
                    dailyDau.get(d).add(uid);
                }
                if (d.equals(today)) {
                    hourlyDau.get(b.getCreatedAt().getHour()).add(uid);
                }
            }
        }

        // 4. 埋点事件分析（活跃打开频次、漏斗、麦克风拒权、解析成功率与耗时、功能热力）
        Set<Long> funnelVisited = new HashSet<>();
        Set<Long> funnelAttempted = new HashSet<>();
        Set<Long> funnelParsedOk = new HashSet<>();
        Set<Long> funnelSavedFirst = new HashSet<>();
        Set<Long> funnelSavedTwoPlus = new HashSet<>();

        int voiceStartCount = 0;
        int voiceMicDeniedCount = 0;
        int parseSuccessCount = 0;
        int parseFailCount = 0;
        long parseDurationSum = 0;
        int parseDurationSamples = 0;

        Map<String, Set<Long>> featureUsers = new LinkedHashMap<>();
        Map<String, Long> featureCounts = new LinkedHashMap<>();
        initFeatureBuckets(featureUsers, featureCounts);

        // 将所选时间区间内的业务记录计入功能热力和漏斗兜底
        for (Long uid : validAccountIds) {
            int ec = rangeEntryCountMap.getOrDefault(uid, 0);
            int vc = rangeVoiceCountMap.getOrDefault(uid, 0);
            int tc = rangeTextCountMap.getOrDefault(uid, 0);
            int mc = rangeManualCountMap.getOrDefault(uid, 0);
            if (ec >= 1) {
                funnelVisited.add(uid);
                funnelAttempted.add(uid);
                funnelParsedOk.add(uid);
                funnelSavedFirst.add(uid);
            }
            if (ec >= 2) {
                funnelSavedTwoPlus.add(uid);
            }
            if (vc > 0) {
                addFeature(featureUsers, featureCounts, "voice", uid, vc);
            }
            if (tc > 0) {
                addFeature(featureUsers, featureCounts, "text", uid, tc);
            }
            if (mc > 0) {
                addFeature(featureUsers, featureCounts, "manual", uid, mc);
            }
            int rb = rangeBillCountMap.getOrDefault(uid, 0);
            int rc = rangeCalcCountMap.getOrDefault(uid, 0);
            if (rb > 0 || rc > 0) {
                addFeature(featureUsers, featureCounts, "calculator", uid, Math.max(1, rb + rc));
            }
            if (!rangeSharedBookMap.getOrDefault(uid, Set.of()).isEmpty()) {
                addFeature(featureUsers, featureCounts, "shared_book", uid, rangeSharedBookMap.get(uid).size());
            }
        }

        for (AnalyticsEvent ev : rangeEvents) {
            Long uid = ev.getAccountId();
            if (!validAccountIds.contains(uid)) continue;
            LocalDateTime ts = ev.getCreatedAt();
            recordFirstAndLast(firstSeenMap, lastActiveMap, activeDatesMap, uid, ts);
            LocalDate d = ts != null ? ts.toLocalDate() : today;
            if (dailyDau.containsKey(d)) {
                dailyDau.get(d).add(uid);
            }
            if (ts != null && d.equals(today)) {
                hourlyDau.get(ts.getHour()).add(uid);
            }
            funnelVisited.add(uid);

            Map<String, Object> props = parseProps(ev.getPropsJson());
            String name = ev.getEventName();
            switch (name) {
                case "app_open" -> {
                    rangeOpensMap.merge(uid, 1, Integer::sum);
                    if (dailyOpens.containsKey(d)) {
                        dailyOpens.merge(d, 1, Integer::sum);
                    }
                    if (ts != null && d.equals(today)) {
                        hourlyOpens.merge(ts.getHour(), 1, Integer::sum);
                    }
                }
                case "empty_sample_click" -> {
                    funnelAttempted.add(uid);
                    addFeature(featureUsers, featureCounts, "empty_sample", uid, 1);
                }
                case "voice_start" -> {
                    funnelAttempted.add(uid);
                    voiceStartCount++;
                }
                case "voice_fail" -> {
                    funnelAttempted.add(uid);
                    if ("mic_denied".equalsIgnoreCase(String.valueOf(props.get("reason")))) {
                        voiceMicDeniedCount++;
                    }
                }
                case "manual_modal_open" -> {
                    funnelAttempted.add(uid);
                }
                case "parse_result" -> {
                    funnelAttempted.add(uid);
                    boolean ok = Boolean.TRUE.equals(props.get("ok"));
                    if (ok) {
                        parseSuccessCount++;
                        funnelParsedOk.add(uid);
                    } else {
                        parseFailCount++;
                    }
                    Object dur = props.get("durationMs");
                    if (dur instanceof Number n && n.longValue() > 0 && n.longValue() < 120_000) {
                        parseDurationSum += n.longValue();
                        parseDurationSamples++;
                    }
                }
                case "entry_saved" -> {
                    funnelAttempted.add(uid);
                    funnelParsedOk.add(uid);
                    funnelSavedFirst.add(uid);
                }
                case "quick_template_used" -> {
                    addFeature(featureUsers, featureCounts, "quick_template", uid, 1);
                    incUserFeature(userFeatureCounts, uid, "一点即记");
                }
                case "budget_saved" -> {
                    addFeature(featureUsers, featureCounts, "budget", uid, 1);
                    incUserFeature(userFeatureCounts, uid, "月度预算");
                }
                case "ledger_filter_used" -> {
                    addFeature(featureUsers, featureCounts, "filter", uid, 1);
                }
                case "export_triggered" -> {
                    addFeature(featureUsers, featureCounts, "export", uid, 1);
                    incUserFeature(userFeatureCounts, uid, "导出报表");
                }
                case "split_sync_saved" -> {
                    addFeature(featureUsers, featureCounts, "split_sync", uid, 1);
                    incUserFeature(userFeatureCounts, uid, "分账回写");
                }
                case "invite_action" -> {
                    addFeature(featureUsers, featureCounts, "invite", uid, 1);
                }
                case "theme_applied" -> {
                    addFeature(featureUsers, featureCounts, "theme_dress", uid, 1);
                    incUserFeature(userFeatureCounts, uid, "主题装扮");
                }
                default -> {}
            }
        }

        // 统计所选区间内的活跃用户与新增用户
        Set<Long> rangeActiveUsersSet = new HashSet<>();
        Set<Long> rangeNewUsersSet = new HashSet<>();
        for (Long uid : validAccountIds) {
            Set<LocalDate> dates = activeDatesMap.getOrDefault(uid, Set.of());
            for (LocalDate d : dates) {
                if (dailyDau.containsKey(d)) {
                    dailyDau.get(d).add(uid);
                }
            }
            boolean activeInRange = allTime
                    || dates.stream().anyMatch(d -> !d.isBefore(rangeStart) && !d.isAfter(today));
            if (activeInRange) {
                rangeActiveUsersSet.add(uid);
                funnelVisited.add(uid);
            }
            LocalDateTime firstDt = firstSeenMap.get(uid);
            if (firstDt != null) {
                LocalDate firstDay = firstDt.toLocalDate();
                if (inRange(firstDt, rangeStart, today, allTime)) {
                    rangeNewUsersSet.add(uid);
                    funnelVisited.add(uid);
                }
                if (dailyNewUsers.containsKey(firstDay)) {
                    dailyNewUsers.get(firstDay).add(uid);
                }
                if (dailyDau.containsKey(firstDay)) {
                    dailyDau.get(firstDay).add(uid);
                }
                if (firstDay.equals(today)) {
                    hourlyNewUsers.get(firstDt.getHour()).add(uid);
                    hourlyDau.get(firstDt.getHour()).add(uid);
                }
            }
        }

        // 计算今日活跃、7日活跃、次日留存、7日留存（所选区间 >=7 天时按区间内新客队列计算留存，今日或全量按全量队列）
        int todayActiveUsers = dailyDau.getOrDefault(today, Set.of()).size();
        int todayNewUsers = dailyNewUsers.getOrDefault(today, Set.of()).size();
        Set<Long> wauSet = new HashSet<>();
        for (Map.Entry<Long, Set<LocalDate>> entry : activeDatesMap.entrySet()) {
            for (LocalDate d : entry.getValue()) {
                if (!d.isBefore(d7Start) && !d.isAfter(today)) {
                    wauSet.add(entry.getKey());
                    break;
                }
            }
        }

        int d1Cohort = 0;
        int d1Retained = 0;
        int d7Cohort = 0;
        int d7Retained = 0;
        for (Long uid : validAccountIds) {
            LocalDateTime first = firstSeenMap.get(uid);
            if (first == null) continue;
            LocalDate firstDay = first.toLocalDate();
            if (!allTime && !todayMode && firstDay.isBefore(rangeStart)) {
                continue;
            }
            Set<LocalDate> dates = activeDatesMap.getOrDefault(uid, Set.of());
            if (!firstDay.isAfter(today.minusDays(1))) {
                d1Cohort++;
                if (dates.stream().anyMatch(d -> d.isAfter(firstDay))) {
                    d1Retained++;
                }
            }
            if (!firstDay.isAfter(today.minusDays(6))) {
                d7Cohort++;
                LocalDate winStart = firstDay.plusDays(1);
                LocalDate winEnd = firstDay.plusDays(7);
                if (dates.stream().anyMatch(d -> !d.isBefore(winStart) && !d.isAfter(winEnd))) {
                    d7Retained++;
                }
            }
        }

        int totalUsers = validAccountIds.size();
        int activatedUsers = (int) validAccountIds.stream().filter(id -> entryCountMap.getOrDefault(id, 0) > 0).count();
        int sharedBookUsers = (int) validAccountIds.stream().filter(id -> !sharedBookMap.getOrDefault(id, Set.of()).isEmpty()).count();
        int rangeActivatedUsers = (int) validAccountIds.stream().filter(id -> rangeEntryCountMap.getOrDefault(id, 0) > 0).count();
        int rangeSharedBookUsers = (int) validAccountIds.stream().filter(id -> !rangeSharedBookMap.getOrDefault(id, Set.of()).isEmpty()).count();
        int topUsers = allTime ? Math.max(funnelVisited.size(), totalUsers) : funnelVisited.size();

        AnalyticsDtos.KpiSummary kpi = new AnalyticsDtos.KpiSummary(
                totalUsers,
                todayNewUsers,
                todayActiveUsers,
                wauSet.size(),
                todayEntries,
                totalEntries,
                activatedUsers,
                pct(activatedUsers, Math.max(1, totalUsers)),
                pct(d1Retained, d1Cohort),
                pct(d7Retained, d7Cohort),
                sharedBookUsers,
                allTime ? totalUsers : rangeActiveUsersSet.size(),
                allTime ? totalUsers : rangeNewUsersSet.size(),
                rangeEntries,
                rangeActivatedUsers,
                pct(rangeActivatedUsers, Math.max(1, topUsers)),
                rangeSharedBookUsers
        );

        // 趋势图数组（days==1 时输出今日 00时~23时 分时段曲线；allTime 输出近 30 天趋势）
        List<AnalyticsDtos.DailyTrendPoint> dailyTrend = new ArrayList<>(todayMode ? 24 : chartDays);
        if (todayMode) {
            for (int h = 0; h < 24; h++) {
                int dau = hourlyDau.getOrDefault(h, Set.of()).size();
                int opens = hourlyOpens.getOrDefault(h, 0);
                int ents = hourlyEntries.getOrDefault(h, 0);
                int news = hourlyNewUsers.getOrDefault(h, Set.of()).size();
                double avgOpens = dau > 0 && opens > 0 ? round1((double) opens / dau) : (dau > 0 ? 1.0 : 0.0);
                dailyTrend.add(new AnalyticsDtos.DailyTrendPoint(
                        String.format("%02d时", h), dau, opens, avgOpens, ents, news
                ));
            }
        } else {
            for (int i = 0; i < chartDays; i++) {
                LocalDate d = chartStart.plusDays(i);
                int dau = dailyDau.getOrDefault(d, Set.of()).size();
                int opens = dailyOpens.getOrDefault(d, 0);
                int ents = dailyEntries.getOrDefault(d, 0);
                int news = dailyNewUsers.getOrDefault(d, Set.of()).size();
                double avgOpens = dau > 0 && opens > 0 ? round1((double) opens / dau) : (dau > 0 ? 1.0 : 0.0);
                dailyTrend.add(new AnalyticsDtos.DailyTrendPoint(
                        d.format(DATE_FMT), dau, opens, avgOpens, ents, news
                ));
            }
        }

        // 漏斗（严格按所选时间区间）
        List<AnalyticsDtos.FunnelStep> steps = List.of(
                buildStep("visited", allTime ? "累计进入小程序" : "区间活跃/进入用户", topUsers, topUsers, topUsers),
                buildStep("attempted", "尝试记账(语音/打字/手记)", funnelAttempted.size(), topUsers, topUsers),
                buildStep("parsed", "识别/填写就绪", funnelParsedOk.size(), topUsers, funnelAttempted.size()),
                buildStep("saved_1", allTime ? "成功记入第 1 笔" : "区间成功记账(≥1 笔)", funnelSavedFirst.size(), topUsers, funnelParsedOk.size()),
                buildStep("saved_2", allTime ? "深度复购(≥2 笔)" : "区间连续记账(≥2 笔)", funnelSavedTwoPlus.size(), topUsers, funnelSavedFirst.size())
        );
        int avgParseMs = parseDurationSamples > 0 ? (int) (parseDurationSum / parseDurationSamples) : 0;
        AnalyticsDtos.FunnelSummary funnel = new AnalyticsDtos.FunnelSummary(
                steps, voiceStartCount, voiceMicDeniedCount, parseSuccessCount, parseFailCount, avgParseMs
        );

        // 功能使用热力（严格按所选时间区间）
        Map<String, String> featureLabels = featureLabelMap();
        List<AnalyticsDtos.FeatureUsageItem> featureUsage = featureLabels.entrySet().stream()
                .map(en -> new AnalyticsDtos.FeatureUsageItem(
                        en.getKey(),
                        en.getValue(),
                        featureUsers.getOrDefault(en.getKey(), Set.of()).size(),
                        featureCounts.getOrDefault(en.getKey(), 0L)
                ))
                .sorted(Comparator.comparingInt(AnalyticsDtos.FeatureUsageItem::users).reversed()
                        .thenComparingLong(AnalyticsDtos.FeatureUsageItem::count).reversed())
                .toList();

        // 记账来源占比（严格按所选时间区间）
        long srcTotal = rangeVoice + rangeText + rangeManual;
        List<AnalyticsDtos.SourceBreakdownItem> sourceBreakdown = List.of(
                new AnalyticsDtos.SourceBreakdownItem("VOICE", "语音速记", rangeVoice, pct(rangeVoice, srcTotal)),
                new AnalyticsDtos.SourceBreakdownItem("TEXT", "文字速记", rangeText, pct(rangeText, srcTotal)),
                new AnalyticsDtos.SourceBreakdownItem("MANUAL", "手动/模板", rangeManual, pct(rangeManual, srcTotal))
        );

        // 活跃用户明细表（严格按所选时间区间筛选并展示区间记账与打开数）
        List<AnalyticsDtos.ActiveUserRow> activeUsers = new ArrayList<>();
        for (Account acc : accountMap.values()) {
            Long uid = acc.getId();
            Set<LocalDate> dates = activeDatesMap.getOrDefault(uid, Set.of());
            if (!allTime && !rangeActiveUsersSet.contains(uid) && !rangeNewUsersSet.contains(uid)) {
                continue;
            }
            int activeDays7d = (int) dates.stream().filter(d -> !d.isBefore(d7Start) && !d.isAfter(today)).count();
            int activeDaysRange = allTime
                    ? dates.size()
                    : (int) dates.stream().filter(d -> !d.isBefore(rangeStart) && !d.isAfter(today)).count();
            int opensRange = rangeOpensMap.getOrDefault(uid, 0);
            double avgDailyOpens = activeDaysRange > 0 && opensRange > 0
                    ? round1((double) opensRange / activeDaysRange)
                    : (activeDaysRange > 0 ? 1.0 : 0.0);
            LocalDateTime first = firstSeenMap.get(uid);
            LocalDateTime last = lastActiveMap.get(uid);
            boolean isSelfTest = testAccountSet.contains(uid);
            boolean isBot = botReasonMap.containsKey(uid);
            String reason = isSelfTest ? "SELF_TEST" : botReasonMap.getOrDefault(uid, "");
            activeUsers.add(new AnalyticsDtos.ActiveUserRow(
                    uid,
                    acc.getDisplayName() != null ? acc.getDisplayName() : "微信用户",
                    first != null ? first.format(DT_FMT) : "-",
                    last != null ? last.format(DT_FMT) : "-",
                    activeDays7d,
                    opensRange,
                    avgDailyOpens,
                    rangeEntryCountMap.getOrDefault(uid, 0),
                    rangeVoiceCountMap.getOrDefault(uid, 0),
                    rangeTextCountMap.getOrDefault(uid, 0),
                    rangeManualCountMap.getOrDefault(uid, 0),
                    allTime ? calcCountMap.getOrDefault(uid, 0) : rangeCalcCountMap.getOrDefault(uid, 0),
                    allTime ? billCountMap.getOrDefault(uid, 0) : rangeBillCountMap.getOrDefault(uid, 0),
                    allTime ? sharedBookMap.getOrDefault(uid, Set.of()).size() : rangeSharedBookMap.getOrDefault(uid, Set.of()).size(),
                    pickTopFeature(userFeatureCounts.get(uid)),
                    isSelfTest,
                    isBot,
                    manualExcludedSet.contains(uid),
                    reason
            ));
        }
        activeUsers.sort(Comparator
                .comparingInt(AnalyticsDtos.ActiveUserRow::entryCount).reversed()
                .thenComparingInt(AnalyticsDtos.ActiveUserRow::activeDays7d).reversed()
                .thenComparing(AnalyticsDtos.ActiveUserRow::lastActiveAt, Comparator.reverseOrder())
                .thenComparingLong(AnalyticsDtos.ActiveUserRow::accountId).reversed());

        int excludedSelfPresent = (int) allAccounts.stream().filter(a -> testAccountSet.contains(a.getId())).count();
        return new AnalyticsDtos.DashboardResponse(
                days,
                excludeTestAccounts,
                new ArrayList<>(testAccountSet),
                botReasonMap.size(),
                excludedSelfPresent + botReasonMap.size(),
                LocalDateTime.now(BIZ_ZONE).format(DT_FMT),
                kpi,
                dailyTrend,
                funnel,
                featureUsage,
                sourceBreakdown,
                activeUsers
        );
    }

    public AnalyticsDtos.UserTimelineResponse buildUserTimeline(Long accountId, int rawLimit) {
        int limit = Math.max(10, Math.min(rawLimit <= 0 ? 80 : rawLimit, 150));
        Account account = accountRepo.findById(accountId).orElse(null);
        String displayName = account != null && account.getDisplayName() != null ? account.getDisplayName() : "未知用户";

        List<LedgerEntry> userEntries = entryRepo.findAll().stream()
                .filter(e -> Objects.equals(e.getAccountId(), accountId))
                .sorted(Comparator.comparing(LedgerEntry::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        int calcCount = (int) calculatorRepo.findAll().stream().filter(c -> Objects.equals(c.getOwnerId(), accountId)).count();
        int billCount = (int) billRepo.findAll().stream().filter(b -> Objects.equals(b.getCreatedBy(), accountId)).count();
        Set<Long> sharedBookIds = new HashSet<>();
        Map<Long, LedgerBook> bookMap = new HashMap<>();
        for (LedgerBook b : bookRepo.findAll()) {
            bookMap.put(b.getId(), b);
            if (!b.isPersonal() && Objects.equals(b.getOwnerId(), accountId)) sharedBookIds.add(b.getId());
        }
        for (LedgerBookMember m : memberRepo.findAll()) {
            if (Objects.equals(m.getAccountId(), accountId)) {
                LedgerBook b = bookMap.get(m.getBookId());
                if (b != null && !b.isPersonal()) sharedBookIds.add(b.getId());
            }
        }

        List<TimelineSortRow> merged = new ArrayList<>();
        List<AnalyticsEvent> events = eventRepo.findTop120ByAccountIdOrderByCreatedAtDesc(accountId);
        for (AnalyticsEvent ev : events) {
            merged.add(new TimelineSortRow(
                    ev.getCreatedAt(),
                    new AnalyticsDtos.TimelineEventItem(
                            ev.getCreatedAt() != null ? ev.getCreatedAt().format(DT_FMT) : "-",
                            "EVENT",
                            ev.getEventName(),
                            EVENT_LABELS.getOrDefault(ev.getEventName(), ev.getEventName()),
                            formatPropsSummary(ev.getPropsJson()),
                            ev.getPage() != null ? ev.getPage() : ""
                    )
            ));
        }
        int entryPreviewLimit = Math.min(userEntries.size(), 40);
        for (int i = 0; i < entryPreviewLimit; i++) {
            LedgerEntry e = userEntries.get(i);
            String typeLabel = "INCOME".equalsIgnoreCase(e.getType()) ? "收入" : "支出";
            String srcLabel = "VOICE".equalsIgnoreCase(e.getSourceType()) ? "语音"
                    : ("TEXT".equalsIgnoreCase(e.getSourceType()) ? "文字速记" : "手动");
            String detail = String.format("%s · %s · ¥%s（%s）",
                    typeLabel,
                    e.getCategoryName() != null ? e.getCategoryName() : "其他",
                    e.getAmount() != null ? e.getAmount().setScale(2, RoundingMode.HALF_UP) : "0.00",
                    srcLabel);
            merged.add(new TimelineSortRow(
                    e.getCreatedAt(),
                    new AnalyticsDtos.TimelineEventItem(
                            e.getCreatedAt() != null ? e.getCreatedAt().format(DT_FMT) : "-",
                            "LEDGER",
                            "ledger_entry",
                            "入库记账记录",
                            detail,
                            "ledger"
                    )
            ));
        }

        merged.sort(Comparator.comparing(TimelineSortRow::ts, Comparator.nullsLast(Comparator.reverseOrder())));
        List<AnalyticsDtos.TimelineEventItem> timeline = merged.stream().limit(limit).map(TimelineSortRow::item).toList();

        return new AnalyticsDtos.UserTimelineResponse(
                accountId,
                displayName,
                userEntries.size(),
                calcCount,
                billCount,
                sharedBookIds.size(),
                timeline
        );
    }

    private record TimelineSortRow(LocalDateTime ts, AnalyticsDtos.TimelineEventItem item) {}

    private Set<Long> parseTestAccountIds() {
        Set<Long> result = new LinkedHashSet<>();
        if (configuredTestAccountIds == null || configuredTestAccountIds.isBlank()) return result;
        for (String part : configuredTestAccountIds.split(",")) {
            try {
                long id = Long.parseLong(part.trim());
                if (id > 0) result.add(id);
            } catch (NumberFormatException ignored) {}
        }
        return result;
    }

    private static boolean inRange(LocalDateTime dt, LocalDate rangeStart, LocalDate today, boolean allTime) {
        if (allTime) return true;
        if (dt == null) return false;
        LocalDate d = dt.toLocalDate();
        return !d.isBefore(rangeStart) && !d.isAfter(today);
    }

    private void recordFirstAndLast(
            Map<Long, LocalDateTime> firstMap,
            Map<Long, LocalDateTime> lastMap,
            Map<Long, Set<LocalDate>> activeDates,
            Long accountId,
            LocalDateTime ts) {
        if (accountId == null || ts == null) return;
        firstMap.merge(accountId, ts, (a, b) -> a.isBefore(b) ? a : b);
        lastMap.merge(accountId, ts, (a, b) -> a.isAfter(b) ? a : b);
        activeDates.computeIfAbsent(accountId, k -> new HashSet<>()).add(ts.toLocalDate());
    }

    private void incUserFeature(Map<Long, Map<String, Integer>> map, Long uid, String label) {
        map.computeIfAbsent(uid, k -> new HashMap<>()).merge(label, 1, Integer::sum);
    }

    private String pickTopFeature(Map<String, Integer> counts) {
        if (counts == null || counts.isEmpty()) return "仅浏览";
        return counts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("仅浏览");
    }

    private Map<String, String> featureLabelMap() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("voice", "语音速记");
        m.put("text", "文字速记");
        m.put("manual", "手动记账");
        m.put("quick_template", "一点即记/固定账单");
        m.put("shared_book", "多人共享账本");
        m.put("calculator", "分账计算器");
        m.put("split_sync", "分账回写记账本");
        m.put("budget", "月度预算");
        m.put("filter", "日历/搜索筛选");
        m.put("export", "导出Excel/长图");
        m.put("empty_sample", "空态体验示例");
        m.put("invite", "邀请同伴裂变");
        m.put("theme_dress", "主题装扮");
        return m;
    }

    private void initFeatureBuckets(Map<String, Set<Long>> users, Map<String, Long> counts) {
        for (String key : featureLabelMap().keySet()) {
            users.put(key, new HashSet<>());
            counts.put(key, 0L);
        }
    }

    private void addFeature(Map<String, Set<Long>> users, Map<String, Long> counts, String key, Long uid, long delta) {
        users.computeIfAbsent(key, k -> new HashSet<>()).add(uid);
        counts.merge(key, delta, Long::sum);
    }

    private AnalyticsDtos.FunnelStep buildStep(String key, String label, int users, int top, int prev) {
        return new AnalyticsDtos.FunnelStep(key, label, users, pct(users, top), pct(users, prev));
    }

    private double pct(long num, long den) {
        if (den <= 0) return 0.0;
        return BigDecimal.valueOf((double) num * 100.0 / den).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private double round1(double v) {
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private String trimTo(String s, int maxLen) {
        if (s == null) return null;
        String trimmed = s.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen);
    }

    private String serializeSanitizedProps(Map<String, Object> rawProps) {
        if (rawProps == null || rawProps.isEmpty()) return null;
        Map<String, Object> clean = new LinkedHashMap<>();
        int count = 0;
        for (Map.Entry<String, Object> entry : rawProps.entrySet()) {
            if (count >= 12) break;
            String k = entry.getKey();
            if (k == null || k.isBlank() || k.length() > 32) continue;
            if (FORBIDDEN_PROP_KEYS.contains(k.toLowerCase())) continue;
            Object v = entry.getValue();
            if (v == null) continue;
            if (v instanceof String str) {
                clean.put(k, str.length() > 64 ? str.substring(0, 64) : str);
            } else if (v instanceof Number || v instanceof Boolean) {
                clean.put(k, v);
            }
            count++;
        }
        if (clean.isEmpty()) return null;
        try {
            String json = objectMapper.writeValueAsString(clean);
            return json.length() > 800 ? json.substring(0, 800) : json;
        } catch (Exception e) {
            return null;
        }
    }

    private Map<String, Object> parseProps(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    private String formatPropsSummary(String json) {
        Map<String, Object> map = parseProps(json);
        if (map.isEmpty()) return "";
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, Object> e : map.entrySet()) {
            parts.add(e.getKey() + "=" + e.getValue());
        }
        return String.join(", ", parts);
    }
}
