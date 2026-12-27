package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.CurrentAccount;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/**
 * 每日「无消费打卡」领域服务：
 * - 允许今天及近 3 天内无支出的空日打卡（或更新原因标签）
 * - 将无消费打卡日与记账流水日合并计算累计天数与跨月连续坚持天数
 * - 当同一日期新增 EXPENSE 支出流水时自动消解无消费标记，避免数据矛盾
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerCheckinService {

    public static final int MAX_MAKEUP_DAYS = 3;

    private static final Set<String> ALLOWED_REASON_TAGS = Set.of(
            "home", "cook", "restraint", "treat", "other"
    );

    private final UserLedgerCheckinRepository checkinRepository;
    private final LedgerEntryRepository entryRepository;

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

    @Transactional(readOnly = true)
    public StreakSnapshot computeSnapshot(Long accountId, int year, int month) {
        if (accountId == null) {
            return StreakSnapshot.empty();
        }
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        Set<LocalDate> activeDates = new HashSet<>();
        List<LocalDate> entryDates = entryRepository.findDistinctEntryDatesByAccountId(accountId);
        if (entryDates != null) {
            activeDates.addAll(entryDates);
        }
        List<LocalDate> checkinDates = checkinRepository.findDistinctCheckinDatesByAccountId(accountId);
        Set<LocalDate> checkinDateSet = new HashSet<>();
        if (checkinDates != null) {
            activeDates.addAll(checkinDates);
            checkinDateSet.addAll(checkinDates);
        }

        long totalDays = activeDates.size();
        boolean recordedToday = activeDates.contains(today);
        LocalDate cursor = recordedToday ? today : today.minusDays(1);
        int streakDays = 0;
        while (activeDates.contains(cursor)) {
            streakDays++;
            cursor = cursor.minusDays(1);
        }

        boolean todayNoSpendCheckedIn = checkinDateSet.contains(today);
        String todayReasonTag = null;
        if (todayNoSpendCheckedIn) {
            todayReasonTag = checkinRepository.findByAccountIdAndCheckinDate(accountId, today)
                    .map(UserLedgerCheckin::getReasonTag)
                    .orElse(null);
        }

        YearMonth ym = YearMonth.of(year, month);
        int monthNoSpendDays = 0;
        for (LocalDate d : checkinDateSet) {
            if (d != null && d.getYear() == ym.getYear() && d.getMonthValue() == ym.getMonthValue()) {
                monthNoSpendDays++;
            }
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
    public List<LedgerDtos.NoSpendCheckinItem> listMonthCheckins(Long accountId, int year, int month) {
        if (accountId == null) {
            return List.of();
        }
        YearMonth ym = YearMonth.of(year, month);
        return checkinRepository
                .findByAccountIdAndCheckinDateBetweenOrderByCheckinDateAsc(accountId, ym.atDay(1), ym.atEndOfMonth())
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
    public int countCheckinsInMonth(Long accountId, int year, int month) {
        if (accountId == null) return 0;
        YearMonth ym = YearMonth.of(year, month);
        return (int) checkinRepository.countByAccountIdAndCheckinDateBetween(accountId, ym.atDay(1), ym.atEndOfMonth());
    }

    @Transactional(readOnly = true)
    public int countCheckinsInYear(Long accountId, int year) {
        if (accountId == null) return 0;
        return (int) checkinRepository.countByAccountIdAndCheckinDateBetween(
                accountId, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    @Transactional
    public LedgerDtos.NoSpendCheckinResponse checkinNoSpend(LedgerDtos.NoSpendCheckinRequest request) {
        Long accountId = CurrentAccount.id();
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        LocalDate targetDate = (request != null && request.getDate() != null) ? request.getDate() : today;

        if (targetDate.isAfter(today)) {
            throw new IllegalArgumentException("不能提前为未来日期打卡哦");
        }
        LocalDate earliestAllowed = today.minusDays(MAX_MAKEUP_DAYS);
        if (targetDate.isBefore(earliestAllowed)) {
            throw new IllegalArgumentException("仅支持今天及近 " + MAX_MAKEUP_DAYS + " 天内的空白日补打无消费卡");
        }

        boolean hasExpense = entryRepository.existsByAccountIdAndEntryDateAndType(
                accountId, targetDate, LedgerCategoryCatalog.TYPE_EXPENSE);
        if (hasExpense) {
            throw new IllegalArgumentException(
                    targetDate.equals(today)
                            ? "今天已有支出记录，已计入坚持记账天数啦"
                            : "该日期已有支出记录，无需再打无消费卡"
            );
        }

        String normalizedTag = normalizeReasonTag(request != null ? request.getReasonTag() : null);
        String normalizedNote = LedgerSupport.trimToMax(
                request != null && request.getNote() != null ? request.getNote().trim() : null, 100);

        Optional<UserLedgerCheckin> existingOpt = checkinRepository.findByAccountIdAndCheckinDate(accountId, targetDate);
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
            entity.setCheckinDate(targetDate);
            entity.setCheckinType(UserLedgerCheckin.TYPE_NO_SPEND);
            entity.setReasonTag(normalizedTag);
            entity.setNote(normalizedNote);
            newlyCreated = true;
        }
        UserLedgerCheckin saved = checkinRepository.save(entity);

        StreakSnapshot snapshot = computeSnapshot(accountId, targetDate.getYear(), targetDate.getMonthValue());
        log.info("无消费打卡成功: accountId={}, date={}, newlyCreated={}, streakDays={}",
                accountId, targetDate, newlyCreated, snapshot.streakDays());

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
    public LedgerDtos.NoSpendCheckinResponse cancelNoSpend(LocalDate date) {
        Long accountId = CurrentAccount.id();
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        LocalDate targetDate = date != null ? date : today;

        checkinRepository.deleteByAccountIdAndCheckinDate(accountId, targetDate);
        StreakSnapshot snapshot = computeSnapshot(accountId, targetDate.getYear(), targetDate.getMonthValue());
        log.info("撤销无消费打卡: accountId={}, date={}, streakDays={}",
                accountId, targetDate, snapshot.streakDays());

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
     * 当用户新增或修改为 EXPENSE 支出流水时，自动消解同日期的无消费打卡记录，避免数据矛盾。
     * 收入（INCOME）流水不会消解无消费打卡。
     */
    @Transactional
    public Set<LocalDate> clearIfExpenseRecorded(Long accountId, Collection<LedgerEntry> entries) {
        if (accountId == null || entries == null || entries.isEmpty()) {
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
        List<UserLedgerCheckin> conflicts = checkinRepository.findByAccountIdAndCheckinDateIn(accountId, expenseDates);
        if (conflicts.isEmpty()) {
            return Set.of();
        }
        Set<LocalDate> clearedDates = new LinkedHashSet<>();
        for (UserLedgerCheckin c : conflicts) {
            clearedDates.add(c.getCheckinDate());
        }
        checkinRepository.deleteAll(conflicts);
        log.info("新增支出自动消解无消费打卡: accountId={}, clearedDates={}", accountId, clearedDates);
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
