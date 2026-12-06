package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.AccessException;
import com.costsharing.calculator.auth.CurrentAccount;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerService {

    public static final ZoneId CHINA_ZONE = ZoneId.of("Asia/Shanghai");

    private final LedgerEntryRepository repository;
    private final LedgerBookService bookService;

    public Map<String, Object> categories() {
        return LedgerCategoryCatalog.catalogPayload();
    }

    @Transactional
    public List<LedgerEntry> createBatch(List<LedgerDtos.EntryRequest> requests) {
        return createBatch(null, requests);
    }

    @Transactional
    public List<LedgerEntry> createBatch(Long bookId, List<LedgerDtos.EntryRequest> requests) {
        if (requests == null || requests.isEmpty()) {
            throw new IllegalArgumentException("请至少提供一条记账记录");
        }
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        Long accountId = CurrentAccount.id();
        List<LedgerEntry> entries = new ArrayList<>();
        for (LedgerDtos.EntryRequest req : requests) {
            LedgerEntry entry = new LedgerEntry();
            entry.setBookId(access.book().getId());
            entry.setAccountId(accountId);
            applyRequest(entry, req);
            entries.add(entry);
        }
        List<LedgerEntry> saved = repository.saveAll(entries);
        enrichEntries(saved, access, accountId);
        log.info("记账簿批量入账成功: bookId={}, accountId={}, count={}", access.book().getId(), accountId, saved.size());
        return saved;
    }

    @Transactional
    public LedgerEntry update(Long id, LedgerDtos.EntryRequest request) {
        LedgerEntry entry = repository.findById(id)
                .orElseThrow(() -> new AccessException(404, "记账记录不存在或无权访问"));
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = resolveEntryAccess(entry, accountId);
        if (!access.isOwner() && !Objects.equals(entry.getAccountId(), accountId)) {
            throw new AccessException(403, "仅记账人本人或账本创建者可修改此记录");
        }
        applyRequest(entry, request);
        LedgerEntry saved = repository.save(entry);
        enrichEntries(List.of(saved), access, accountId);
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        LedgerEntry entry = repository.findById(id)
                .orElseThrow(() -> new AccessException(404, "记账记录不存在或无权访问"));
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = resolveEntryAccess(entry, accountId);
        if (!access.isOwner() && !Objects.equals(entry.getAccountId(), accountId)) {
            throw new AccessException(403, "仅记账人本人或账本创建者可删除此记录");
        }
        repository.delete(entry);
    }

    @Transactional
    public List<LedgerEntry> linkSplitBill(LedgerDtos.LinkBillRequest request) {
        Long accountId = CurrentAccount.id();
        List<LedgerEntry> found = repository.findAllById(request.getEntryIds());
        List<LedgerEntry> accessible = new ArrayList<>();
        Map<Long, LedgerBookService.AccessibleBook> accessCache = new HashMap<>();

        for (LedgerEntry entry : found) {
            try {
                LedgerBookService.AccessibleBook access = entry.getBookId() != null
                        ? accessCache.computeIfAbsent(entry.getBookId(), bookService::resolveAccessibleBook)
                        : resolveEntryAccess(entry, accountId);
                entry.setLinkedBillId(request.getBillId());
                entry.setLinkedCalculatorId(request.getCalculatorId());
                entry.setLinkedCalculatorName(trimToMax(request.getCalculatorName(), 100));
                accessible.add(entry);
                accessCache.putIfAbsent(access.book().getId(), access);
            } catch (AccessException ignored) {
                // 跳过无权访问的记录
            }
        }
        if (accessible.isEmpty()) {
            throw new AccessException(404, "未找到可关联的记账记录");
        }
        List<LedgerEntry> saved = repository.saveAll(accessible);
        Map<Long, String> names = bookService.resolveAccountNames(
                saved.stream().map(LedgerEntry::getAccountId).collect(Collectors.toSet()));
        for (LedgerEntry entry : saved) {
            LedgerBookService.AccessibleBook access = accessCache.get(entry.getBookId());
            entry.setRecorderName(names.getOrDefault(entry.getAccountId(), "微信用户"));
            entry.setCanEdit((access != null && access.isOwner()) || Objects.equals(entry.getAccountId(), accountId));
        }
        return saved;
    }

    @Transactional
    public LedgerDtos.MonthLedgerResponse getMonthLedger(
            Integer year, Integer month, LocalDate date, String type, String categoryKey, String keyword) {
        return getMonthLedger(null, year, month, date, type, categoryKey, keyword, null);
    }

    @Transactional
    public LedgerDtos.MonthLedgerResponse getMonthLedger(
            Long bookId, Integer year, Integer month, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId) {
        LocalDate today = LocalDate.now(CHINA_ZONE);
        int targetYear = year != null ? year : (date != null ? date.getYear() : today.getYear());
        int targetMonth = month != null ? month : (date != null ? date.getMonthValue() : today.getMonthValue());
        validateYearMonth(targetYear, targetMonth);

        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();

        List<LedgerEntry> allMonthEntries = repository
                .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, targetMonth);

        List<LedgerDtos.MemberStat> memberStats = buildMemberStats(book, allMonthEntries);

        List<LedgerEntry> scopedEntries = memberId == null
                ? allMonthEntries
                : allMonthEntries.stream()
                .filter(e -> Objects.equals(e.getAccountId(), memberId))
                .toList();

        BigDecimal totalExpense = BigDecimal.ZERO;
        BigDecimal totalIncome = BigDecimal.ZERO;
        Map<LocalDate, BigDecimal[]> dailyMap = new TreeMap<>();

        for (LedgerEntry entry : scopedEntries) {
            BigDecimal[] bucket = dailyMap.computeIfAbsent(
                    entry.getEntryDate(),
                    k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO}
            );
            if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                totalIncome = totalIncome.add(entry.getAmount());
                bucket[1] = bucket[1].add(entry.getAmount());
            } else {
                totalExpense = totalExpense.add(entry.getAmount());
                bucket[0] = bucket[0].add(entry.getAmount());
            }
            bucket[2] = bucket[2].add(BigDecimal.ONE);
        }

        List<LedgerDtos.DailySummary> dailySummaries = dailyMap.entrySet().stream()
                .map(e -> new LedgerDtos.DailySummary(
                        e.getKey().toString(),
                        e.getKey().getDayOfMonth(),
                        scale(e.getValue()[0]),
                        scale(e.getValue()[1]),
                        e.getValue()[2].intValue()
                ))
                .toList();

        List<LedgerEntry> filtered = scopedEntries.stream()
                .filter(e -> date == null || date.equals(e.getEntryDate()))
                .filter(e -> type == null || type.isBlank() || type.equalsIgnoreCase(e.getType()))
                .filter(e -> categoryKey == null || categoryKey.isBlank() || categoryKey.equalsIgnoreCase(e.getCategoryKey()))
                .filter(e -> matchesKeyword(e, keyword))
                .toList();

        enrichEntries(filtered, access, accountId);

        String defaultCalcName = bookService.resolveCalculatorName(book.getDefaultCalculatorId());
        Long defaultCalcId = defaultCalcName != null ? book.getDefaultCalculatorId() : null;

        return new LedgerDtos.MonthLedgerResponse(
                book.getId(),
                book.getName(),
                book.isPersonal(),
                access.currentRole(),
                defaultCalcId,
                defaultCalcName,
                targetYear,
                targetMonth,
                scale(totalExpense),
                scale(totalIncome),
                scale(totalIncome.subtract(totalExpense)),
                scopedEntries.size(),
                dailySummaries,
                memberStats,
                filtered
        );
    }

    @Transactional
    public LedgerDtos.StatisticsResponse getStatistics(Integer year, Integer month) {
        return getStatistics(null, year, month);
    }

    @Transactional
    public LedgerDtos.StatisticsResponse getStatistics(Long bookId, Integer year, Integer month) {
        LocalDate today = LocalDate.now(CHINA_ZONE);
        int targetYear = year != null ? year : today.getYear();
        if (targetYear < 2000 || targetYear > 2100) {
            throw new IllegalArgumentException("年份无效");
        }
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();

        if (month != null) {
            validateYearMonth(targetYear, month);
            List<LedgerEntry> entries = repository
                    .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, month);
            YearMonth prev = YearMonth.of(targetYear, month).minusMonths(1);
            List<LedgerEntry> prevEntries = repository
                    .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), prev.getYear(), prev.getMonthValue());
            return buildMonthlyStatistics(access, accountId, targetYear, month, entries, prevEntries);
        }

        List<LedgerEntry> entries = repository
                .findByBookIdAndYearOrderByEntryDateDescIdDesc(book.getId(), targetYear);
        List<LedgerEntry> prevEntries = repository
                .findByBookIdAndYearOrderByEntryDateDescIdDesc(book.getId(), targetYear - 1);
        return buildYearlyStatistics(access, accountId, targetYear, entries, prevEntries);
    }

    private LedgerDtos.StatisticsResponse buildMonthlyStatistics(
            LedgerBookService.AccessibleBook access, Long accountId,
            int year, int month, List<LedgerEntry> entries, List<LedgerEntry> prevEntries) {
        LedgerBook book = access.book();
        BigDecimal totalExpense = sumByType(entries, LedgerCategoryCatalog.TYPE_EXPENSE);
        BigDecimal totalIncome = sumByType(entries, LedgerCategoryCatalog.TYPE_INCOME);
        BigDecimal prevExpense = sumByType(prevEntries, LedgerCategoryCatalog.TYPE_EXPENSE);

        YearMonth ym = YearMonth.of(year, month);
        LocalDate today = LocalDate.now(CHINA_ZONE);
        int elapsedDays = (today.getYear() == year && today.getMonthValue() == month)
                ? Math.max(1, today.getDayOfMonth())
                : ym.lengthOfMonth();
        BigDecimal avgExpense = totalExpense.divide(BigDecimal.valueOf(elapsedDays), 2, RoundingMode.HALF_UP);

        Map<Integer, BigDecimal[]> byDay = new HashMap<>();
        for (LedgerEntry entry : entries) {
            int day = entry.getEntryDate().getDayOfMonth();
            BigDecimal[] bucket = byDay.computeIfAbsent(day, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                bucket[1] = bucket[1].add(entry.getAmount());
            } else {
                bucket[0] = bucket[0].add(entry.getAmount());
            }
            bucket[2] = bucket[2].add(BigDecimal.ONE);
        }

        List<LedgerDtos.TrendPoint> trend = new ArrayList<>();
        for (int day = 1; day <= ym.lengthOfMonth(); day++) {
            BigDecimal[] bucket = byDay.get(day);
            trend.add(new LedgerDtos.TrendPoint(
                    day + "日",
                    bucket == null ? scale(BigDecimal.ZERO) : scale(bucket[0]),
                    bucket == null ? scale(BigDecimal.ZERO) : scale(bucket[1]),
                    bucket == null ? 0 : bucket[2].intValue()
            ));
        }

        List<LedgerEntry> top = topExpenses(entries);
        enrichEntries(top, access, accountId);

        String defaultCalcName = bookService.resolveCalculatorName(book.getDefaultCalculatorId());
        Long defaultCalcId = defaultCalcName != null ? book.getDefaultCalculatorId() : null;

        return new LedgerDtos.StatisticsResponse(
                book.getId(),
                book.getName(),
                book.isPersonal(),
                defaultCalcId,
                defaultCalcName,
                "MONTH",
                year,
                month,
                scale(totalExpense),
                scale(totalIncome),
                scale(totalIncome.subtract(totalExpense)),
                avgExpense,
                entries.size(),
                scale(prevExpense),
                changePercent(totalExpense, prevExpense),
                buildCategoryStats(entries, LedgerCategoryCatalog.TYPE_EXPENSE, totalExpense),
                buildCategoryStats(entries, LedgerCategoryCatalog.TYPE_INCOME, totalIncome),
                buildMemberStats(book, entries),
                trend,
                top
        );
    }

    private LedgerDtos.StatisticsResponse buildYearlyStatistics(
            LedgerBookService.AccessibleBook access, Long accountId,
            int year, List<LedgerEntry> entries, List<LedgerEntry> prevEntries) {
        LedgerBook book = access.book();
        BigDecimal totalExpense = sumByType(entries, LedgerCategoryCatalog.TYPE_EXPENSE);
        BigDecimal totalIncome = sumByType(entries, LedgerCategoryCatalog.TYPE_INCOME);
        BigDecimal prevExpense = sumByType(prevEntries, LedgerCategoryCatalog.TYPE_EXPENSE);

        LocalDate today = LocalDate.now(CHINA_ZONE);
        int elapsedMonths = today.getYear() == year ? Math.max(1, today.getMonthValue()) : 12;
        BigDecimal avgExpense = totalExpense.divide(BigDecimal.valueOf(elapsedMonths), 2, RoundingMode.HALF_UP);

        Map<Integer, BigDecimal[]> byMonth = new HashMap<>();
        for (LedgerEntry entry : entries) {
            BigDecimal[] bucket = byMonth.computeIfAbsent(entry.getMonth(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                bucket[1] = bucket[1].add(entry.getAmount());
            } else {
                bucket[0] = bucket[0].add(entry.getAmount());
            }
            bucket[2] = bucket[2].add(BigDecimal.ONE);
        }

        List<LedgerDtos.TrendPoint> trend = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            BigDecimal[] bucket = byMonth.get(m);
            trend.add(new LedgerDtos.TrendPoint(
                    m + "月",
                    bucket == null ? scale(BigDecimal.ZERO) : scale(bucket[0]),
                    bucket == null ? scale(BigDecimal.ZERO) : scale(bucket[1]),
                    bucket == null ? 0 : bucket[2].intValue()
            ));
        }

        List<LedgerEntry> top = topExpenses(entries);
        enrichEntries(top, access, accountId);

        String defaultCalcName = bookService.resolveCalculatorName(book.getDefaultCalculatorId());
        Long defaultCalcId = defaultCalcName != null ? book.getDefaultCalculatorId() : null;

        return new LedgerDtos.StatisticsResponse(
                book.getId(),
                book.getName(),
                book.isPersonal(),
                defaultCalcId,
                defaultCalcName,
                "YEAR",
                year,
                null,
                scale(totalExpense),
                scale(totalIncome),
                scale(totalIncome.subtract(totalExpense)),
                avgExpense,
                entries.size(),
                scale(prevExpense),
                changePercent(totalExpense, prevExpense),
                buildCategoryStats(entries, LedgerCategoryCatalog.TYPE_EXPENSE, totalExpense),
                buildCategoryStats(entries, LedgerCategoryCatalog.TYPE_INCOME, totalIncome),
                buildMemberStats(book, entries),
                trend,
                top
        );
    }

    private List<LedgerDtos.MemberStat> buildMemberStats(LedgerBook book, List<LedgerEntry> entries) {
        List<LedgerBookMember> activeMembers = bookService.findBookMembers(book.getId());
        Map<Long, String> roleMap = new LinkedHashMap<>();
        roleMap.put(book.getOwnerId(), LedgerBookMember.ROLE_OWNER);
        for (LedgerBookMember m : activeMembers) {
            roleMap.put(m.getAccountId(), Objects.equals(book.getOwnerId(), m.getAccountId())
                    ? LedgerBookMember.ROLE_OWNER : LedgerBookMember.ROLE_MEMBER);
        }

        Map<Long, BigDecimal[]> statsByAccount = new LinkedHashMap<>();
        for (Long accId : roleMap.keySet()) {
            statsByAccount.put(accId, new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
        }

        BigDecimal totalExpense = BigDecimal.ZERO;
        for (LedgerEntry entry : entries) {
            Long accId = entry.getAccountId();
            roleMap.putIfAbsent(accId, "FORMER");
            BigDecimal[] bucket = statsByAccount.computeIfAbsent(
                    accId, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                bucket[1] = bucket[1].add(entry.getAmount());
            } else {
                bucket[0] = bucket[0].add(entry.getAmount());
                totalExpense = totalExpense.add(entry.getAmount());
            }
            bucket[2] = bucket[2].add(BigDecimal.ONE);
        }

        Map<Long, String> names = bookService.resolveAccountNames(statsByAccount.keySet());
        BigDecimal finalTotalExpense = totalExpense;

        return statsByAccount.entrySet().stream()
                .map(e -> {
                    Long accId = e.getKey();
                    BigDecimal expense = scale(e.getValue()[0]);
                    BigDecimal income = scale(e.getValue()[1]);
                    int count = e.getValue()[2].intValue();
                    double pct = finalTotalExpense.signum() > 0
                            ? expense.multiply(BigDecimal.valueOf(100))
                            .divide(finalTotalExpense, 1, RoundingMode.HALF_UP)
                            .doubleValue()
                            : 0.0;
                    return new LedgerDtos.MemberStat(
                            accId,
                            names.getOrDefault(accId, "微信用户"),
                            roleMap.getOrDefault(accId, "MEMBER"),
                            expense,
                            income,
                            count,
                            pct
                    );
                })
                .sorted(Comparator
                        .comparing(LedgerDtos.MemberStat::expense).reversed()
                        .thenComparing(m -> !LedgerBookMember.ROLE_OWNER.equals(m.role())))
                .toList();
    }

    private LedgerBookService.AccessibleBook resolveEntryAccess(LedgerEntry entry, Long currentAccountId) {
        if (entry.getBookId() == null) {
            if (!Objects.equals(entry.getAccountId(), currentAccountId)) {
                throw new AccessException(404, "记账记录不存在或无权访问");
            }
            LedgerBook personal = bookService.ensurePersonalBook(currentAccountId);
            entry.setBookId(personal.getId());
            return new LedgerBookService.AccessibleBook(personal, LedgerBookMember.ROLE_OWNER);
        }
        return bookService.resolveAccessibleBook(entry.getBookId());
    }

    private void enrichEntries(List<LedgerEntry> entries, LedgerBookService.AccessibleBook access, Long currentAccountId) {
        if (entries == null || entries.isEmpty()) return;
        Set<Long> accountIds = entries.stream().map(LedgerEntry::getAccountId).collect(Collectors.toSet());
        Map<Long, String> names = bookService.resolveAccountNames(accountIds);
        for (LedgerEntry entry : entries) {
            entry.setRecorderName(names.getOrDefault(entry.getAccountId(), "微信用户"));
            entry.setCanEdit(access.isOwner() || Objects.equals(entry.getAccountId(), currentAccountId));
        }
    }

    private List<LedgerDtos.CategoryStat> buildCategoryStats(List<LedgerEntry> entries, String type, BigDecimal total) {
        Map<String, List<LedgerEntry>> grouped = entries.stream()
                .filter(e -> type.equals(e.getType()))
                .collect(Collectors.groupingBy(LedgerEntry::getCategoryKey));

        return grouped.entrySet().stream()
                .map(e -> {
                    LedgerEntry sample = e.getValue().get(0);
                    BigDecimal sum = e.getValue().stream()
                            .map(LedgerEntry::getAmount)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    double pct = total.signum() > 0
                            ? sum.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP).doubleValue()
                            : 0.0;
                    return new LedgerDtos.CategoryStat(
                            sample.getCategoryKey(),
                            sample.getCategoryName(),
                            sample.getCategoryEmoji(),
                            scale(sum),
                            e.getValue().size(),
                            pct
                    );
                })
                .sorted(Comparator.comparing(LedgerDtos.CategoryStat::amount).reversed())
                .toList();
    }

    private List<LedgerEntry> topExpenses(List<LedgerEntry> entries) {
        return entries.stream()
                .filter(e -> LedgerCategoryCatalog.TYPE_EXPENSE.equals(e.getType()))
                .sorted(Comparator.comparing(LedgerEntry::getAmount).reversed())
                .limit(5)
                .toList();
    }

    private BigDecimal sumByType(List<LedgerEntry> entries, String type) {
        return entries.stream()
                .filter(e -> type.equals(e.getType()))
                .map(LedgerEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private double changePercent(BigDecimal current, BigDecimal previous) {
        if (previous == null || previous.signum() == 0) {
            return current.signum() > 0 ? 100.0 : 0.0;
        }
        return current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous, 1, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private void applyRequest(LedgerEntry entry, LedgerDtos.EntryRequest request) {
        if (request == null || request.getAmount() == null || request.getAmount().signum() <= 0) {
            throw new IllegalArgumentException("金额必须大于 0");
        }
        String type = LedgerCategoryCatalog.normalizeType(request.getType());
        LedgerCategoryCatalog.Category category = LedgerCategoryCatalog.resolve(
                type, request.getCategoryKey(), request.getCategoryName());
        LocalDate date = request.getEntryDate() != null ? request.getEntryDate() : LocalDate.now(CHINA_ZONE);

        entry.setType(type);
        entry.setAmount(scale(request.getAmount()));
        entry.setCategoryKey(category.key());
        entry.setCategoryName(category.name());
        entry.setCategoryEmoji(request.getCategoryEmoji() != null && !request.getCategoryEmoji().isBlank()
                ? trimToMax(request.getCategoryEmoji(), 16)
                : category.emoji());
        String title = request.getTitle() != null && !request.getTitle().isBlank()
                ? request.getTitle().trim()
                : category.name();
        entry.setTitle(trimToMax(title, 100));
        entry.setNote(trimToMax(request.getNote(), 300));
        entry.setEntryDate(date);
        entry.setYear(date.getYear());
        entry.setMonth(date.getMonthValue());
        entry.setPaymentMethod(LedgerCategoryCatalog.normalizePaymentMethod(request.getPaymentMethod()));
        entry.setSourceType(normalizeSourceType(request.getSourceType()));
        entry.setRawInput(trimToMax(request.getRawInput(), 500));
    }

    private String normalizeSourceType(String raw) {
        if (raw == null) return "MANUAL";
        String upper = raw.trim().toUpperCase();
        return switch (upper) {
            case "VOICE", "TEXT", "MANUAL" -> upper;
            default -> "MANUAL";
        };
    }

    private boolean matchesKeyword(LedgerEntry entry, String keyword) {
        if (keyword == null || keyword.isBlank()) return true;
        String needle = keyword.trim().toLowerCase();
        return containsIgnoreCase(entry.getTitle(), needle)
                || containsIgnoreCase(entry.getNote(), needle)
                || containsIgnoreCase(entry.getCategoryName(), needle)
                || containsIgnoreCase(entry.getPaymentMethod(), needle);
    }

    private boolean containsIgnoreCase(String value, String needle) {
        return value != null && value.toLowerCase().contains(needle);
    }

    private void validateYearMonth(int year, int month) {
        if (year < 2000 || year > 2100 || month < 1 || month > 12) {
            throw new IllegalArgumentException("年月参数无效");
        }
    }

    private BigDecimal scale(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private String trimToMax(String text, int max) {
        if (text == null) return null;
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }
}
