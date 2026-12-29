package com.costsharing.calculator.reminder;

import com.costsharing.calculator.auth.Account;
import com.costsharing.calculator.auth.AccountRepository;
import com.costsharing.calculator.auth.CurrentAccount;
import com.costsharing.calculator.ledger.LedgerBook;
import com.costsharing.calculator.ledger.LedgerBookMember;
import com.costsharing.calculator.ledger.LedgerBookMemberRepository;
import com.costsharing.calculator.ledger.LedgerBookRepository;
import com.costsharing.calculator.ledger.LedgerEntryRepository;
import com.costsharing.calculator.ledger.LedgerSupport;
import com.costsharing.calculator.ledger.UserLedgerCheckinRepository;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 微信一次性订阅消息提醒服务：
 * 1. 每日晚间记账提醒（当天已记账自动跳过、不浪费订阅次数）
 * 2. 共享账本同伴入账动态提醒（30 分钟冷却防刷屏、事务提交后异步发送）
 */
@Slf4j
@Service
public class ReminderService {

    public static final String DEFAULT_DAILY_TEMPLATE_ID = "CvUvTT4ecdTn-vAZBYq-Y16NoxGlmdqeHrpr9fmg7Us";
    public static final String DEFAULT_PARTNER_TEMPLATE_ID = "1I4jZoiqd5arV8BkgsoM4URgmFb47hg3tqXfY37wzJA";
    private static final String TARGET_LEDGER_PAGE = "pages/ledger/index";
    private static final int MAX_QUOTA = 500;
    private static final DateTimeFormatter WECHAT_TIME_FMT = DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH:mm");

    private final UserReminderPreferenceRepository prefRepository;
    private final AccountRepository accountRepository;
    private final LedgerEntryRepository entryRepository;
    private final UserLedgerCheckinRepository checkinRepository;
    private final LedgerBookRepository bookRepository;
    private final LedgerBookMemberRepository memberRepository;
    private final WechatSubscribeClient subscribeClient;

    private final String dailyTemplateId;
    private final String partnerTemplateId;
    private final int partnerCooldownMinutes;

    private final ExecutorService asyncExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "wechat-subscribe-dispatcher");
        t.setDaemon(true);
        return t;
    });

    public ReminderService(
            UserReminderPreferenceRepository prefRepository,
            AccountRepository accountRepository,
            LedgerEntryRepository entryRepository,
            UserLedgerCheckinRepository checkinRepository,
            LedgerBookRepository bookRepository,
            LedgerBookMemberRepository memberRepository,
            WechatSubscribeClient subscribeClient,
            @Value("${wechat.subscribe.daily-template-id:" + DEFAULT_DAILY_TEMPLATE_ID + "}") String dailyTemplateId,
            @Value("${wechat.subscribe.partner-template-id:" + DEFAULT_PARTNER_TEMPLATE_ID + "}") String partnerTemplateId,
            @Value("${wechat.subscribe.partner-cooldown-minutes:30}") int partnerCooldownMinutes
    ) {
        this.prefRepository = prefRepository;
        this.accountRepository = accountRepository;
        this.entryRepository = entryRepository;
        this.checkinRepository = checkinRepository;
        this.bookRepository = bookRepository;
        this.memberRepository = memberRepository;
        this.subscribeClient = subscribeClient;
        this.dailyTemplateId = dailyTemplateId == null ? "" : dailyTemplateId.trim();
        this.partnerTemplateId = partnerTemplateId == null ? "" : partnerTemplateId.trim();
        this.partnerCooldownMinutes = Math.max(1, Math.min(partnerCooldownMinutes, 240));
    }

    @PreDestroy
    public void shutdown() {
        asyncExecutor.shutdown();
    }

    @Transactional(readOnly = true)
    public ReminderDtos.PreferenceResponse getPreferences() {
        Long accountId = CurrentAccount.id();
        UserReminderPreference pref = prefRepository.findByAccountId(accountId)
                .orElseGet(() -> defaultPreference(accountId));
        return toResponse(pref);
    }

    @Transactional
    public ReminderDtos.PreferenceResponse updatePreferences(ReminderDtos.UpdatePreferenceRequest request) {
        Long accountId = CurrentAccount.id();
        UserReminderPreference pref = prefRepository.findByAccountId(accountId)
                .orElseGet(() -> defaultPreference(accountId));

        if (request != null) {
            if (request.getDailyReminderEnabled() != null) {
                pref.setDailyReminderEnabled(request.getDailyReminderEnabled());
            }
            if (request.getDailyRemindHour() != null) {
                int hour = request.getDailyRemindHour();
                if (hour < 6 || hour > 23) {
                    throw new IllegalArgumentException("提醒小时需在 6 到 23 点之间");
                }
                pref.setDailyRemindHour(hour);
            }
            if (request.getDailyRemindMinute() != null) {
                int minute = request.getDailyRemindMinute();
                if (minute < 0 || minute > 59) {
                    throw new IllegalArgumentException("提醒分钟需在 0 到 59 之间");
                }
                pref.setDailyRemindMinute(minute);
            }
            if (request.getPartnerNotifyEnabled() != null) {
                pref.setPartnerNotifyEnabled(request.getPartnerNotifyEnabled());
            }
        }
        UserReminderPreference saved = prefRepository.save(pref);
        return toResponse(saved);
    }

    @Transactional
    public ReminderDtos.PreferenceResponse reportSubscribeResults(ReminderDtos.SubscribeReportRequest request) {
        Long accountId = CurrentAccount.id();
        UserReminderPreference pref = prefRepository.findByAccountId(accountId)
                .orElseGet(() -> defaultPreference(accountId));

        Map<String, String> results = request == null || request.getResults() == null
                ? Collections.emptyMap() : request.getResults();

        if (!dailyTemplateId.isBlank() && "accept".equalsIgnoreCase(results.get(dailyTemplateId))) {
            pref.setDailyQuota(Math.min(MAX_QUOTA, pref.getDailyQuota() + 1));
            pref.setDailyReminderEnabled(true);
            pref.setLastErrorCode(null);
            pref.setLastErrorMsg(null);
        }
        if (!partnerTemplateId.isBlank() && "accept".equalsIgnoreCase(results.get(partnerTemplateId))) {
            pref.setPartnerQuota(Math.min(MAX_QUOTA, pref.getPartnerQuota() + 1));
            pref.setPartnerNotifyEnabled(true);
            pref.setLastErrorCode(null);
            pref.setLastErrorMsg(null);
        }

        UserReminderPreference saved = prefRepository.save(pref);
        log.info("记录微信订阅授权: accountId={}, dailyQuota={}, partnerQuota={}",
                accountId, saved.getDailyQuota(), saved.getPartnerQuota());
        return toResponse(saved);
    }

    /**
     * 共享账本入账事务提交后，异步通知同账本其他已订阅同伴。
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSharedLedgerEntriesCreated(SharedLedgerEntriesCreatedEvent event) {
        if (event == null || partnerTemplateId.isBlank()) {
            return;
        }
        asyncExecutor.submit(() -> {
            try {
                dispatchPartnerNotifications(event, LocalDateTime.now(LedgerSupport.CHINA_ZONE));
            } catch (Exception e) {
                log.warn("异步发送共享账本同伴提醒异常: bookId={}, err={}", event.bookId(), e.getMessage());
            }
        });
    }

    /**
     * 执行共享账本同伴入账提醒（独立公开方法便于单元测试）。
     */
    @Transactional
    public int dispatchPartnerNotifications(SharedLedgerEntriesCreatedEvent event, LocalDateTime now) {
        if (event == null || event.bookId() == null || partnerTemplateId.isBlank() || !subscribeClient.isConfigured()) {
            return 0;
        }
        Optional<LedgerBook> bookOpt = bookRepository.findById(event.bookId());
        if (bookOpt.isEmpty() || bookOpt.get().isPersonal()) {
            return 0;
        }
        LedgerBook book = bookOpt.get();

        Set<Long> peerIds = new LinkedHashSet<>();
        if (book.getOwnerId() != null) {
            peerIds.add(book.getOwnerId());
        }
        for (LedgerBookMember member : memberRepository.findByBookIdOrderByJoinedAtAscIdAsc(book.getId())) {
            if (member.getAccountId() != null) {
                peerIds.add(member.getAccountId());
            }
        }
        peerIds.remove(event.actorAccountId());
        if (peerIds.isEmpty()) {
            return 0;
        }

        List<UserReminderPreference> targets = prefRepository
                .findByAccountIdInAndPartnerNotifyEnabledTrueAndPartnerQuotaGreaterThan(peerIds, 0);
        if (targets.isEmpty()) {
            return 0;
        }

        Map<Long, Account> accountsById = accountRepository.findAllById(
                targets.stream().map(UserReminderPreference::getAccountId).toList()
        ).stream().collect(Collectors.toMap(Account::getId, Function.identity(), (a, b) -> a));

        Map<String, String> fields = buildPartnerPayload(event, now);
        int sentCount = 0;

        for (UserReminderPreference pref : targets) {
            if (pref.getLastPartnerSentAt() != null
                    && pref.getLastPartnerSentAt().plusMinutes(partnerCooldownMinutes).isAfter(now)) {
                continue;
            }
            Account account = accountsById.get(pref.getAccountId());
            if (account == null || account.getOpenid() == null || account.getOpenid().isBlank()) {
                continue;
            }
            WechatSubscribeClient.SendResult result = subscribeClient.sendSubscribeMessage(
                    account.getOpenid(), partnerTemplateId, TARGET_LEDGER_PAGE, fields);
            if (result.success()) {
                pref.setPartnerQuota(Math.max(0, pref.getPartnerQuota() - 1));
                pref.setLastPartnerSentAt(now);
                pref.setLastErrorCode(null);
                pref.setLastErrorMsg(null);
                sentCount++;
            } else {
                if (result.isQuotaExhaustedOrRefused()) {
                    pref.setPartnerQuota(0);
                }
                pref.setLastErrorCode(result.errCode());
                pref.setLastErrorMsg(trimError(result.errMsg()));
                log.warn("发送共享账本同伴提醒失败: targetAccountId={}, bookId={}, code={}, msg={}",
                        pref.getAccountId(), event.bookId(), result.errCode(), result.errMsg());
            }
            prefRepository.save(pref);
        }
        return sentCount;
    }

    /**
     * 每 5 分钟巡检到期应发送的每日晚间记账提醒。
     */
    @Scheduled(cron = "0 */5 * * * *", zone = "Asia/Shanghai")
    public void runDailyReminderJob() {
        try {
            int sent = dispatchDueDailyReminders(ZonedDateTime.now(LedgerSupport.CHINA_ZONE));
            if (sent > 0) {
                log.info("本轮每日记账提醒已发送 {} 条", sent);
            }
        } catch (Exception e) {
            log.warn("每日记账提醒定时任务异常: {}", e.getMessage());
        }
    }

    /**
     * 执行到期每日记账提醒（独立公开方法便于单元测试）。
     */
    @Transactional
    public int dispatchDueDailyReminders(ZonedDateTime now) {
        if (dailyTemplateId.isBlank() || !subscribeClient.isConfigured()) {
            return 0;
        }
        LocalDate today = now.toLocalDate();
        LocalTime currentTime = now.toLocalTime();
        LocalDateTime todayStart = today.atStartOfDay();

        // 防止凌晨窗口误发
        if (currentTime.isBefore(LocalTime.of(6, 0))) {
            return 0;
        }

        List<UserReminderPreference> candidates = prefRepository
                .findByDailyReminderEnabledTrueAndDailyQuotaGreaterThan(0);
        if (candidates.isEmpty()) {
            return 0;
        }

        List<Long> candidateAccountIds = candidates.stream()
                .map(UserReminderPreference::getAccountId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<Long, Account> accountsById = accountRepository.findAllById(candidateAccountIds)
                .stream().collect(Collectors.toMap(Account::getId, Function.identity(), (a, b) -> a));

        // 批量查出今日已有记账或无消费打卡的账号，避免在候选人循环内逐人 3 次查库（N+1）
        Set<Long> recordedTodayAccountIds = new HashSet<>();
        if (!candidateAccountIds.isEmpty()) {
            recordedTodayAccountIds.addAll(
                    entryRepository.findDistinctAccountIdsByEntryDateAndAccountIdIn(today, candidateAccountIds));
            recordedTodayAccountIds.addAll(
                    entryRepository.findDistinctAccountIdsByCreatedAtGreaterThanEqualAndAccountIdIn(todayStart, candidateAccountIds));
            recordedTodayAccountIds.addAll(
                    checkinRepository.findDistinctAccountIdsByCheckinDateAndAccountIdIn(today, candidateAccountIds));
        }

        int sentCount = 0;
        for (UserReminderPreference pref : candidates) {
            if (today.equals(pref.getLastDailySentDate())) {
                continue;
            }
            LocalTime scheduled = LocalTime.of(
                    Math.max(6, Math.min(23, pref.getDailyRemindHour())),
                    Math.max(0, Math.min(59, pref.getDailyRemindMinute()))
            );
            if (currentTime.isBefore(scheduled)) {
                continue;
            }
            // 今天已有记账行为（按入账日期、创建时间或无消费打卡判断），静默跳过不打扰且保留额度
            if (recordedTodayAccountIds.contains(pref.getAccountId())) {
                continue;
            }

            Account account = accountsById.get(pref.getAccountId());
            if (account == null || account.getOpenid() == null || account.getOpenid().isBlank()) {
                continue;
            }

            Map<String, String> fields = buildDailyPayload(now.toLocalDateTime());
            WechatSubscribeClient.SendResult result = subscribeClient.sendSubscribeMessage(
                    account.getOpenid(), dailyTemplateId, TARGET_LEDGER_PAGE, fields);
            if (result.success()) {
                pref.setDailyQuota(Math.max(0, pref.getDailyQuota() - 1));
                pref.setLastDailySentDate(today);
                pref.setLastErrorCode(null);
                pref.setLastErrorMsg(null);
                sentCount++;
            } else {
                if (result.isQuotaExhaustedOrRefused()) {
                    pref.setDailyQuota(0);
                } else if (result.errCode() >= 40000 && result.errCode() < 50000) {
                    // 客户端参数或模板类错误当天不再高频重试
                    pref.setLastDailySentDate(today);
                }
                pref.setLastErrorCode(result.errCode());
                pref.setLastErrorMsg(trimError(result.errMsg()));
                log.warn("发送每日记账提醒失败: accountId={}, code={}, msg={}",
                        pref.getAccountId(), result.errCode(), result.errMsg());
            }
            prefRepository.save(pref);
        }
        return sentCount;
    }

    static Map<String, String> buildDailyPayload(LocalDateTime now) {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("thing3", sanitizeThing("今天还没记账哦", "今天记得记账哦"));
        data.put("thing4", sanitizeThing("说一句就能记，花10秒补一笔吧", "别忘了记下今天的开销哦"));
        data.put("time1", formatTime(now));
        return data;
    }

    static Map<String, String> buildPartnerPayload(SharedLedgerEntriesCreatedEvent event, LocalDateTime now) {
        String bookName = event.bookName() == null || event.bookName().isBlank() ? "共享账本" : event.bookName().trim();
        String actor = event.actorName() == null || event.actorName().isBlank() ? "同伴" : event.actorName().trim();
        int count = Math.max(1, event.entryCount());
        String remark;
        if (count == 1 && event.firstEntryTitle() != null && !event.firstEntryTitle().isBlank()) {
            remark = actor + "记了1笔：" + event.firstEntryTitle().trim();
        } else {
            remark = actor + "刚记了" + count + "笔，点开核对明细";
        }
        LocalDateTime time = event.occurredAt() != null ? event.occurredAt() : now;

        Map<String, String> data = new LinkedHashMap<>();
        data.put("thing10", sanitizeThing(bookName + "·新入账", "共享账本新动态"));
        data.put("amount3", formatAmount(event.totalAmount()));
        data.put("thing5", sanitizeThing(remark, "同伴记了新账，点开查看"));
        data.put("time1", formatTime(time));
        return data;
    }

    /**
     * 微信 thing 类型严格限制 1-20 个字符，且不建议使用换行/Emoji/控制字符。
     */
    static String sanitizeThing(String raw, String fallback) {
        String cleaned = cleanWechatText(raw);
        if (cleaned.isEmpty()) {
            cleaned = cleanWechatText(fallback);
        }
        if (cleaned.isEmpty()) {
            return "账单提醒";
        }
        if (cleaned.length() <= 20) {
            return cleaned;
        }
        return cleaned.substring(0, 19) + "…";
    }

    /**
     * 微信 amount 类型：最多 10 位数字 + 可选两位小数 + 结尾“元”（如 1000元 / 28.50元）。
     */
    static String formatAmount(BigDecimal amount) {
        BigDecimal safe = amount == null ? BigDecimal.ZERO : amount.abs();
        BigDecimal scaled = safe.setScale(2, RoundingMode.HALF_UP);
        String plain = scaled.stripTrailingZeros().scale() <= 0
                ? scaled.setScale(0, RoundingMode.HALF_UP).toPlainString()
                : scaled.toPlainString();
        return plain + "元";
    }

    static String formatTime(LocalDateTime dt) {
        LocalDateTime safe = dt == null ? LocalDateTime.now(LedgerSupport.CHINA_ZONE) : dt;
        return safe.format(WECHAT_TIME_FMT);
    }

    private static String cleanWechatText(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < raw.length(); ) {
            int cp = raw.codePointAt(i);
            int charCount = Character.charCount(cp);
            // 跳过补充平面 Emoji、控制字符与换行
            if (charCount == 1 && !Character.isISOControl(cp) && cp != '\r' && cp != '\n' && cp != '\t') {
                sb.append((char) cp);
            }
            i += charCount;
        }
        return sb.toString().replaceAll("\\s+", " ").trim();
    }

    private static String trimError(String msg) {
        if (msg == null) return null;
        return msg.length() <= 200 ? msg : msg.substring(0, 200);
    }

    private UserReminderPreference defaultPreference(Long accountId) {
        UserReminderPreference pref = new UserReminderPreference();
        pref.setAccountId(accountId);
        pref.setDailyReminderEnabled(false);
        pref.setDailyRemindHour(21);
        pref.setDailyRemindMinute(0);
        pref.setDailyQuota(0);
        pref.setPartnerNotifyEnabled(false);
        pref.setPartnerQuota(0);
        return pref;
    }

    private ReminderDtos.PreferenceResponse toResponse(UserReminderPreference pref) {
        boolean enabled = subscribeClient.isConfigured()
                && (!dailyTemplateId.isBlank() || !partnerTemplateId.isBlank());
        return new ReminderDtos.PreferenceResponse(
                enabled,
                dailyTemplateId,
                partnerTemplateId,
                pref.isDailyReminderEnabled(),
                pref.getDailyRemindHour(),
                pref.getDailyRemindMinute(),
                pref.getDailyQuota(),
                pref.isPartnerNotifyEnabled(),
                pref.getPartnerQuota(),
                partnerCooldownMinutes
        );
    }
}
