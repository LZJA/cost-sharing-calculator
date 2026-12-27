package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.CurrentAccount;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/**
 * 每日「无消费打卡」领域服务（按账本隔离）：
 * - 每个账本独立判断当日支出与无消费打卡（个人账本与共享账本互不干扰）
 * - 允许今天及近 3 天内该账本无支出的空日打卡（或更新原因标签）
 * - 将个人跨账本记账流水日与无消费打卡日合并计算累计天数与跨月连续坚持天数
 * - 当同一账本同一日期新增 EXPENSE 支出流水时自动消解该账本的无消费标记，避免数据矛盾
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerCheckinService implements ApplicationRunner {

    public static final int MAX_MAKEUP_DAYS = 3;

    private static final Set<String> ALLOWED_REASON_TAGS = Set.of(
            "home", "cook", "restraint", "treat", "other"
    );

    private final UserLedgerCheckinRepository checkinRepository;
    private final LedgerEntryRepository entryRepository;
    private final LedgerBookService bookService;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    public record StreakSnapshot(
            long ledgerDaysCount,
            int streakDays,
            boolean recordedToday,
            boolean todayNoSpendCheckedIn,
            String todayNoSpendReasonTag,
            int monthNoSpendDays
    ) {
        public static StreakSnapshot empty() {
            return new StreakSnapshot(0L, 0, false, false, null, 0);
        }
    }

    /**
     * 启动时自动完成历史表结构与数据平滑迁移：
     * 1. 若生产 MySQL 仍存在旧版 (account_id, checkin_date) 唯一索引，自动移除以免跨账本同日打卡报唯一冲突；
     * 2. 将历史 book_id 为空的无消费记录自动归属到对应账号的默认个人账本。
     */
    @Override
    public void run(ApplicationArguments args) {
        try {
            Integer oldIdxCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.statistics " +
                            "WHERE table_schema = DATABASE() AND table_name = 'user_ledger_checkins' " +
                            "AND index_name = 'uk_user_ledger_checkin_account_date'",
                    Integer.class
            );
            if (oldIdxCount != null && oldIdxCount > 0) {
                jdbcTemplate.execute("ALTER TABLE user_ledger_checkins DROP INDEX uk_user_ledger_checkin_account_date");
                log.info("已移除旧版无消费打卡唯一索引 uk_user_ledger_checkin_account_date");
            }
        } catch (Exception e) {
            log.debug("跳过旧无消费索引迁移检查（非 MySQL 或已迁移）: {}", e.getMessage());
        }

        try {
            transactionTemplate.executeWithoutResult(status -> {
                List<Long> legacyAccountIds = checkinRepository.findDistinctAccountIdsWithNullBookId();
                for (Long accountId : legacyAccountIds) {
                    if (accountId == null) continue;
                    LedgerBook personal = bookService.ensurePersonalBook(accountId);
                    int updated = checkinRepository.assignBookIdForLegacyCheckins(accountId, personal.getId());
                    if (updated > 0) {
                        log.info("已将历史无消费打卡归入个人账本: accountId={}, bookId={}, count={}",
                                accountId, personal.getId(), updated);
                    }
                }
            });
        } catch (Exception e) {
            log.warn("迁移历史无消费打卡 book_id 失败: {}", e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public StreakSnapshot computeSnapshot(Long accountId, Long bookId, int year, int month) {
        if (accountId == null) {
            return StreakSnapshot.empty();
        }
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        Set<LocalDate> activeDates = new HashSet<>();
        List<LocalDate> entryDates = bookId != null
                ? entryRepository.findDistinctEntryDatesByBookId(bookId)
                : entryRepository.findDistinctEntryDatesByAccountId(accountId);
        if (entryDates != null) {
            activeDates.addAll(entryDates);
        }
        List<LocalDate> checkinDates = bookId != null
                ? checkinRepository.findDistinctCheckinDatesByAccountIdAndBookId(accountId, bookId)
                : checkinRepository.findDistinctCheckinDatesByAccountId(accountId);
        if (checkinDates != null) {
            activeDates.addAll(checkinDates);
        }

        long totalDays = activeDates.size();
        boolean recordedToday = activeDates.contains(today);
        LocalDate cursor = recordedToday ? today : today.minusDays(1);
        int streakDays = 0;
        while (activeDates.contains(cursor)) {
            streakDays++;
            cursor = cursor.minusDays(1);
        }

        boolean todayNoSpendCheckedIn = false;
        String todayReasonTag = null;
        int monthNoSpendDays = 0;
        if (bookId != null) {
            Optional<UserLedgerCheckin> todayOpt =
                    checkinRepository.findByAccountIdAndBookIdAndCheckinDate(accountId, bookId, today);
            if (todayOpt.isPresent()) {
                todayNoSpendCheckedIn = true;
                todayReasonTag = todayOpt.get().getReasonTag();
            }
            YearMonth ym = YearMonth.of(year, month);
            monthNoSpendDays = (int) checkinRepository.countByAccountIdAndBookIdAndCheckinDateBetween(
                    accountId, bookId, ym.atDay(1), ym.atEndOfMonth());
        }

        return new StreakSnapshot(
                totalDays,
                streakDays,
                recordedToday,
                todayNoSpendCheckedIn,
                todayReasonTag,
                monthNoSpendDays
        );
    }

    @Transactional(readOnly = true)
    public List<LedgerDtos.NoSpendCheckinItem> listMonthCheckins(Long accountId, Long bookId, int year, int month) {
        if (accountId == null || bookId == null) {
            return List.of();
        }
        YearMonth ym = YearMonth.of(year, month);
        return checkinRepository
                .findByAccountIdAndBookIdAndCheckinDateBetweenOrderByCheckinDateAsc(
                        accountId, bookId, ym.atDay(1), ym.atEndOfMonth())
                .stream()
                .map(c -> new LedgerDtos.NoSpendCheckinItem(
                        c.getCheckinDate().toString(),
                        c.getCheckinDate().getDayOfMonth(),
                        c.getReasonTag(),
                        c.getNote()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public int countCheckinsInMonth(Long accountId, Long bookId, int year, int month) {
        if (accountId == null || bookId == null) return 0;
        YearMonth ym = YearMonth.of(year, month);
        return (int) checkinRepository.countByAccountIdAndBookIdAndCheckinDateBetween(
                accountId, bookId, ym.atDay(1), ym.atEndOfMonth());
    }

    @Transactional(readOnly = true)
    public int countCheckinsInYear(Long accountId, Long bookId, int year) {
        if (accountId == null || bookId == null) return 0;
        return (int) checkinRepository.countByAccountIdAndBookIdAndCheckinDateBetween(
                accountId, bookId, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    @Transactional
    public LedgerDtos.NoSpendCheckinResponse checkinNoSpend(LedgerDtos.NoSpendCheckinRequest request) {
        Long accountId = CurrentAccount.id();
        Long requestedBookId = request != null ? request.getBookId() : null;
        LedgerBook book = bookService.resolveAccessibleBook(requestedBookId).book();
        Long bookId = book.getId();

        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        LocalDate targetDate = (request != null && request.getDate() != null) ? request.getDate() : today;

        if (targetDate.isAfter(today)) {
            throw new IllegalArgumentException("不能提前为未来日期打卡哦");
        }
        LocalDate earliestAllowed = today.minusDays(MAX_MAKEUP_DAYS);
        if (targetDate.isBefore(earliestAllowed)) {
            throw new IllegalArgumentException("仅支持今天及近 " + MAX_MAKEUP_DAYS + " 天内的空白日补打无消费卡");
        }

        boolean hasExpense = entryRepository.existsByBookIdAndEntryDateAndType(
                bookId, targetDate, LedgerCategoryCatalog.TYPE_EXPENSE);
        if (hasExpense) {
            throw new IllegalArgumentException(
                    targetDate.equals(today)
                            ? "当前账本今天已有支出记录，已计入坚持记账天数啦"
                            : "当前账本该日期已有支出记录，无需再打无消费卡"
            );
        }

        String normalizedTag = normalizeReasonTag(request != null ? request.getReasonTag() : null);
        String normalizedNote = LedgerSupport.trimToMax(
                request != null && request.getNote() != null ? request.getNote().trim() : null, 100);

        Optional<UserLedgerCheckin> existingOpt =
                checkinRepository.findByAccountIdAndBookIdAndCheckinDate(accountId, bookId, targetDate);
        boolean newlyCreated;
        UserLedgerCheckin entity;
        if (existingOpt.isPresent()) {
            entity = existingOpt.get();
            newlyCreated = false;
            if (request != null && request.getReasonTag() != null) {
                entity.setReasonTag(normalizedTag);
            }
            if (request != null && request.getNote() != null) {
                entity.setNote(normalizedNote);
            }
        } else {
            entity = new UserLedgerCheckin();
            entity.setAccountId(accountId);
            entity.setBookId(bookId);
            entity.setCheckinDate(targetDate);
            entity.setCheckinType(UserLedgerCheckin.TYPE_NO_SPEND);
            entity.setReasonTag(normalizedTag);
            entity.setNote(normalizedNote);
            newlyCreated = true;
        }
        UserLedgerCheckin saved = checkinRepository.save(entity);

        StreakSnapshot snapshot = computeSnapshot(accountId, bookId, targetDate.getYear(), targetDate.getMonthValue());
        log.info("无消费打卡成功: accountId={}, bookId={}, date={}, newlyCreated={}, streakDays={}",
                accountId, bookId, targetDate, newlyCreated, snapshot.streakDays());

        return new LedgerDtos.NoSpendCheckinResponse(
                saved.getCheckinDate().toString(),
                saved.getReasonTag(),
                saved.getNote(),
                newlyCreated,
                false,
                snapshot.ledgerDaysCount(),
                snapshot.streakDays(),
                snapshot.monthNoSpendDays(),
                snapshot.todayNoSpendCheckedIn()
        );
    }

    @Transactional
    public LedgerDtos.NoSpendCheckinResponse cancelNoSpend(Long bookId, LocalDate date) {
        Long accountId = CurrentAccount.id();
        Long resolvedBookId = bookService.resolveAccessibleBook(bookId).book().getId();
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        LocalDate targetDate = date != null ? date : today;

        checkinRepository.deleteByAccountIdAndBookIdAndCheckinDate(accountId, resolvedBookId, targetDate);
        StreakSnapshot snapshot = computeSnapshot(accountId, resolvedBookId, targetDate.getYear(), targetDate.getMonthValue());
        log.info("撤销无消费打卡: accountId={}, bookId={}, date={}, streakDays={}",
                accountId, resolvedBookId, targetDate, snapshot.streakDays());

        return new LedgerDtos.NoSpendCheckinResponse(
                targetDate.toString(),
                null,
                null,
                false,
                true,
                snapshot.ledgerDaysCount(),
                snapshot.streakDays(),
                snapshot.monthNoSpendDays(),
                snapshot.todayNoSpendCheckedIn()
        );
    }

    /**
     * 当某账本新增或修改为 EXPENSE 支出流水时，仅消解同一账本同一日期的无消费打卡记录，不影响用户其他账本。
     * 收入（INCOME）流水不会消解无消费打卡。
     */
    @Transactional
    public Set<LocalDate> clearIfExpenseRecorded(Long bookId, Collection<LedgerEntry> entries) {
        if (bookId == null || entries == null || entries.isEmpty()) {
            return Set.of();
        }
        Set<LocalDate> expenseDates = new LinkedHashSet<>();
        for (LedgerEntry entry : entries) {
            if (entry != null
                    && entry.getEntryDate() != null
                    && LedgerCategoryCatalog.TYPE_EXPENSE.equals(entry.getType())) {
                expenseDates.add(entry.getEntryDate());
            }
        }
        if (expenseDates.isEmpty()) {
            return Set.of();
        }
        List<UserLedgerCheckin> conflicts = checkinRepository.findByBookIdAndCheckinDateIn(bookId, expenseDates);
        if (conflicts.isEmpty()) {
            return Set.of();
        }
        Set<LocalDate> clearedDates = new LinkedHashSet<>();
        for (UserLedgerCheckin c : conflicts) {
            clearedDates.add(c.getCheckinDate());
        }
        checkinRepository.deleteAll(conflicts);
        log.info("新增支出自动消解同账本无消费打卡: bookId={}, clearedDates={}", bookId, clearedDates);
        return clearedDates;
    }

    private static String normalizeReasonTag(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        if (ALLOWED_REASON_TAGS.contains(trimmed)) {
            return trimmed;
        }
        return LedgerSupport.trimToMax(trimmed, 32);
    }
}
