package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.CurrentAccount;
import com.costsharing.calculator.entity.Calculator;
import com.costsharing.calculator.repository.BillRepository;
import com.costsharing.calculator.repository.CalculatorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/**
 * 首页 DIY 积木总览一次聚合服务：单次请求返回本月/本年/本周收支、分类月/年/总汇总、
 * 双维度月度预算、攒钱荷包、近期流水与快捷模板。
 */
@Service
@RequiredArgsConstructor
public class LedgerOverviewService {

    private final LedgerEntryRepository entryRepository;
    private final LedgerBookService bookService;
    private final LedgerBudgetService budgetService;
    private final LedgerWalletService walletService;
    private final LedgerTemplateService templateService;
    private final LedgerCustomCategoryRepository customCategoryRepository;
    private final LedgerCheckinService checkinService;
    private final CalculatorRepository calculatorRepository;
    private final BillRepository billRepository;

    @Transactional(readOnly = true)
    public LedgerDtos.OverviewResponse getOverview(Long bookId, Integer year, Integer month) {
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int targetYear = year != null ? year : today.getYear();
        int targetMonth = month != null ? month : today.getMonthValue();
        LedgerSupport.validateYearMonth(targetYear, targetMonth);

        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        Long resolvedBookId = book.getId();
        Long currentUserId = CurrentAccount.id();

        List<LedgerEntry> allBookEntries = entryRepository.findByBookIdOrderByEntryDateDescIdDesc(resolvedBookId);
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(resolvedBookId);

        LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);

        List<LedgerEntry> monthEntries = new ArrayList<>();
        BigDecimal monthExp = BigDecimal.ZERO, monthInc = BigDecimal.ZERO;
        BigDecimal yearExp = BigDecimal.ZERO, yearInc = BigDecimal.ZERO;
        BigDecimal weekExp = BigDecimal.ZERO, weekInc = BigDecimal.ZERO;
        BigDecimal dayExp = BigDecimal.ZERO, dayInc = BigDecimal.ZERO;
        int monthCount = 0, yearCount = 0, weekCount = 0, dayCount = 0;

        // 分类聚合：同时聚合子分类 key 与一级大类 parentKey，方便卡片直接选大类（如「餐饮美食」）或具体子类
        Map<String, CategoryBucket> bucketMap = new LinkedHashMap<>();
        seedKnownCategories(bucketMap, customs);

        // 共享账本按成员聚合：零额外查库，顺带产出每人的日/周/月/年收支与分类统计
        List<LedgerBookMember> bookMembers = book.isPersonal()
                ? List.of()
                : bookService.findBookMembers(resolvedBookId);
        int memberCount = book.isPersonal() ? 1 : Math.max(1, bookMembers.size());
        Map<Long, MemberAccumulator> memberAccumulators = new LinkedHashMap<>();
        if (!book.isPersonal()) {
            // 当前用户排第一，其余成员按加入顺序排列
            if (currentUserId != null) {
                for (LedgerBookMember m : bookMembers) {
                    if (Objects.equals(m.getAccountId(), currentUserId)) {
                        memberAccumulators.putIfAbsent(m.getAccountId(), new MemberAccumulator(m.getAccountId(), customs));
                    }
                }
            }
            for (LedgerBookMember m : bookMembers) {
                if (m.getAccountId() != null) {
                    memberAccumulators.putIfAbsent(m.getAccountId(), new MemberAccumulator(m.getAccountId(), customs));
                }
            }
        }

        for (LedgerEntry e : allBookEntries) {
            LocalDate d = e.getEntryDate();
            if (d == null) continue;
            boolean isExpense = LedgerCategoryCatalog.TYPE_EXPENSE.equals(e.getType());
            BigDecimal amt = e.effectiveBookAmount();
            boolean inMonth = d.getYear() == targetYear && d.getMonthValue() == targetMonth;
            boolean inYear = d.getYear() == targetYear;
            boolean inWeek = !d.isBefore(weekStart) && !d.isAfter(weekEnd);
            boolean inDay = d.equals(today);

            if (inMonth) {
                monthEntries.add(e);
            }
            if (e.isExcludedFromSummary()) {
                continue;
            }
            if (inMonth) {
                monthCount++;
                if (isExpense) monthExp = monthExp.add(amt);
                else monthInc = monthInc.add(amt);
            }
            if (inYear) {
                yearCount++;
                if (isExpense) yearExp = yearExp.add(amt);
                else yearInc = yearInc.add(amt);
            }
            if (inWeek) {
                weekCount++;
                if (isExpense) weekExp = weekExp.add(amt);
                else weekInc = weekInc.add(amt);
            }
            if (inDay) {
                dayCount++;
                if (isExpense) dayExp = dayExp.add(amt);
                else dayInc = dayInc.add(amt);
            }

            String type = isExpense ? LedgerCategoryCatalog.TYPE_EXPENSE : LedgerCategoryCatalog.TYPE_INCOME;
            LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.resolveParentGroup(
                    type, e.getCategoryKey(), e.getCategoryName(), customs);

            // 累加到一级大类
            CategoryBucket parentBucket = bucketMap.computeIfAbsent(
                    type + ":" + parent.key(),
                    k -> new CategoryBucket(parent.key(), parent.name(), parent.key(), type));
            parentBucket.add(amt, inDay, inWeek, inMonth, inYear);

            // 若子分类 key 不同于大类 key，也单独累计子分类
            String subKey = e.getCategoryKey();
            String subName = null;
            if (subKey != null && !subKey.isBlank() && !subKey.equals(parent.key())) {
                final String resolvedSubName = (e.getCategoryName() != null && !e.getCategoryName().isBlank())
                        ? e.getCategoryName()
                        : LedgerCategoryCatalog.resolve(type, subKey, "", customs).name();
                subName = resolvedSubName;
                CategoryBucket subBucket = bucketMap.computeIfAbsent(
                        type + ":" + subKey,
                        k -> new CategoryBucket(subKey, resolvedSubName, parent.key(), type));
                subBucket.add(amt, inDay, inWeek, inMonth, inYear);
            }

            // 共享账本同步累加到对应成员
            if (!book.isPersonal() && e.getAccountId() != null) {
                MemberAccumulator ma = memberAccumulators.computeIfAbsent(
                        e.getAccountId(),
                        accId -> new MemberAccumulator(accId, customs));
                ma.addEntry(isExpense, amt, inDay, inWeek, inMonth, inYear, type, parent, subKey, subName);
            }
        }

        YearMonth ym = YearMonth.of(targetYear, targetMonth);
        int elapsedMonthDays = (today.getYear() == targetYear && today.getMonthValue() == targetMonth)
                ? Math.max(1, today.getDayOfMonth())
                : ym.lengthOfMonth();
        int elapsedYearDays = (today.getYear() == targetYear) ? Math.max(1, today.getDayOfYear()) : 365;
        int elapsedWeekDays = Math.max(1, today.getDayOfWeek().getValue());

        LedgerDtos.PeriodTotals monthSummary = buildPeriodTotals(monthExp, monthInc, monthCount, elapsedMonthDays);
        LedgerDtos.PeriodTotals yearSummary = buildPeriodTotals(yearExp, yearInc, yearCount, elapsedYearDays);
        LedgerDtos.PeriodTotals weekSummary = buildPeriodTotals(weekExp, weekInc, weekCount, elapsedWeekDays);
        LedgerDtos.PeriodTotals daySummary = buildPeriodTotals(dayExp, dayInc, dayCount, 1);

        LedgerDtos.BudgetSummary budgetSummary = budgetService.buildBudgetSummary(
                resolvedBookId, targetYear, targetMonth, monthEntries);

        LedgerDtos.WalletListResponse walletList = walletService.listWallets(resolvedBookId, false);
        LedgerDtos.TemplatesResponse templatesRes = templateService.listTemplates(resolvedBookId, targetYear, targetMonth);

        // 近期流水：个人账本取前 8 条；共享账本兼顾整本前 8 条与每位成员各最多 5 条（总计上限 24 条），
        // 确保首页近期流水卡按任一成员筛选时都能看到该成员最近几笔记录。
        List<LedgerEntry> recentSlice = selectRecentEntries(allBookEntries, book.isPersonal());
        Set<Long> accIds = new HashSet<>(memberAccumulators.keySet());
        for (LedgerEntry e : recentSlice) {
            if (e.getAccountId() != null) accIds.add(e.getAccountId());
        }
        Map<Long, String> names = accIds.isEmpty() ? Map.of() : bookService.resolveAccountNames(accIds);
        List<LedgerDtos.OverviewRecentEntry> recentEntries = new ArrayList<>();
        for (LedgerEntry e : recentSlice) {
            recentEntries.add(new LedgerDtos.OverviewRecentEntry(
                    e.getId(),
                    e.getType(),
                    LedgerSupport.scale(e.effectiveBookAmount()),
                    e.getTitle(),
                    e.getCategoryKey(),
                    e.getCategoryName(),
                    e.getEntryDate(),
                    e.getPaymentMethod(),
                    e.getAccountId(),
                    names.getOrDefault(e.getAccountId(), "成员"),
                    e.isExcludedFromBudget(),
                    e.isExcludedFromSummary()
            ));
        }

        List<LedgerDtos.OverviewCategoryAmount> categoryAmounts = toCategoryAmountDtos(bucketMap);

        List<LedgerDtos.OverviewMemberBreakdown> memberBreakdowns = new ArrayList<>();
        if (!book.isPersonal()) {
            for (MemberAccumulator ma : memberAccumulators.values()) {
                memberBreakdowns.add(new LedgerDtos.OverviewMemberBreakdown(
                        ma.accountId,
                        names.getOrDefault(ma.accountId, "成员"),
                        Objects.equals(ma.accountId, currentUserId),
                        buildPeriodTotals(ma.monthExp, ma.monthInc, ma.monthCount, elapsedMonthDays),
                        buildPeriodTotals(ma.yearExp, ma.yearInc, ma.yearCount, elapsedYearDays),
                        buildPeriodTotals(ma.weekExp, ma.weekInc, ma.weekCount, elapsedWeekDays),
                        buildPeriodTotals(ma.dayExp, ma.dayInc, ma.dayCount, 1),
                        toCategoryAmountDtos(ma.bucketMap)
                ));
            }
        }

        long userEntries = currentUserId != null ? entryRepository.countByAccountId(currentUserId) : 0L;
        LedgerCheckinService.StreakSnapshot streakSnapshot = currentUserId != null
                ? checkinService.computeSnapshot(currentUserId, resolvedBookId, targetYear, targetMonth)
                : LedgerCheckinService.StreakSnapshot.empty();
        long userDays = streakSnapshot.ledgerDaysCount();

        List<LedgerDtos.OverviewBookBudget> bookBudgets = buildAccessibleBookBudgets(
                currentUserId, book, budgetSummary, monthSummary, memberCount, targetYear, targetMonth, elapsedMonthDays);
        List<LedgerDtos.OverviewCalculatorItem> calculators = buildAccessibleCalculators(currentUserId);

        return new LedgerDtos.OverviewResponse(
                resolvedBookId,
                book.getName(),
                book.isPersonal(),
                memberCount,
                access.currentRole(),
                targetYear,
                targetMonth,
                monthSummary,
                yearSummary,
                weekSummary,
                daySummary,
                budgetSummary,
                categoryAmounts,
                walletList.wallets(),
                walletList.totalBalance(),
                recentEntries,
                templatesRes.templates(),
                userEntries,
                userDays,
                bookBudgets,
                calculators,
                memberBreakdowns,
                streakSnapshot.streakDays(),
                streakSnapshot.todayNoSpendCheckedIn(),
                streakSnapshot.todayNoSpendReasonTag(),
                streakSnapshot.monthNoSpendDays()
        );
    }

    private List<LedgerDtos.OverviewCalculatorItem> buildAccessibleCalculators(Long currentUserId) {
        if (currentUserId == null) return List.of();
        List<Calculator> all = calculatorRepository.findAccessible(currentUserId).stream()
                .filter(c -> !Boolean.TRUE.equals(c.getArchived()))
                .sorted(Comparator
                        .comparing((Calculator c) -> Boolean.TRUE.equals(c.getPinned())).reversed()
                        .thenComparing(Calculator::getId, Comparator.reverseOrder()))
                .toList();
        if (all.isEmpty()) return List.of();

        List<Long> calcIds = all.stream().map(Calculator::getId).toList();
        Map<Long, long[]> countsMap = new HashMap<>();
        for (Object[] row : billRepository.summarizeCountsByCalculatorIds(calcIds)) {
            if (row == null || row.length < 3 || row[0] == null) continue;
            long cid = ((Number) row[0]).longValue();
            long total = row[1] != null ? ((Number) row[1]).longValue() : 0L;
            long unsettled = row[2] != null ? ((Number) row[2]).longValue() : 0L;
            countsMap.put(cid, new long[]{total, unsettled});
        }
        Map<Long, Object[]> latestMap = new HashMap<>();
        for (Object[] row : billRepository.findBillBriefsByCalculatorIds(calcIds)) {
            if (row == null || row.length < 5 || row[0] == null) continue;
            long cid = ((Number) row[0]).longValue();
            latestMap.putIfAbsent(cid, row);
        }

        List<LedgerDtos.OverviewCalculatorItem> items = new ArrayList<>(all.size());
        for (Calculator c : all) {
            long[] counts = countsMap.getOrDefault(c.getId(), new long[]{0L, 0L});
            Object[] latest = latestMap.get(c.getId());
            String latestPeriod = null;
            BigDecimal latestTotal = null;
            boolean latestUnsettled = false;
            if (latest != null) {
                Integer y = latest[1] != null ? ((Number) latest[1]).intValue() : null;
                Integer m = latest[2] != null ? ((Number) latest[2]).intValue() : null;
                if (y != null && m != null) {
                    latestPeriod = String.format("%d年%02d月", y, m);
                }
                if (latest[3] instanceof BigDecimal bd) {
                    latestTotal = LedgerSupport.scale(bd);
                } else if (latest[3] instanceof Number n) {
                    latestTotal = LedgerSupport.scale(BigDecimal.valueOf(n.doubleValue()));
                }
                latestUnsettled = Boolean.TRUE.equals(latest[4]);
            }
            int memberCount = (c.getConfig() != null && c.getConfig().getMembers() != null)
                    ? c.getConfig().getMembers().size() : 0;
            int feeCount = (c.getConfig() != null && c.getConfig().getFees() != null)
                    ? c.getConfig().getFees().size() : 0;
            items.add(new LedgerDtos.OverviewCalculatorItem(
                    c.getId(),
                    c.getName(),
                    c.getAvatar(),
                    memberCount,
                    feeCount,
                    counts[0],
                    counts[1],
                    latestPeriod,
                    latestTotal,
                    latestUnsettled,
                    Boolean.TRUE.equals(c.getPinned())
            ));
        }
        return items;
    }

    private List<LedgerDtos.OverviewBookBudget> buildAccessibleBookBudgets(
            Long currentUserId,
            LedgerBook resolvedBook,
            LedgerDtos.BudgetSummary resolvedBudget,
            LedgerDtos.PeriodTotals resolvedMonthSummary,
            int resolvedMemberCount,
            int targetYear,
            int targetMonth,
            int elapsedMonthDays) {
        Long resolvedBookId = resolvedBook.getId();
        List<LedgerBook> accessibleBooks = bookService.listAccessibleBookEntitiesReadOnly(currentUserId, resolvedBook);
        if (accessibleBooks.isEmpty()) {
            return List.of(new LedgerDtos.OverviewBookBudget(
                    resolvedBookId, resolvedBook.getName(), resolvedBook.isPersonal(), resolvedMemberCount,
                    resolvedBudget, resolvedMonthSummary));
        }

        List<Long> otherBookIds = new ArrayList<>();
        List<Long> otherSharedBookIds = new ArrayList<>();
        for (LedgerBook b : accessibleBooks) {
            if (!Objects.equals(b.getId(), resolvedBookId)) {
                otherBookIds.add(b.getId());
                if (!b.isPersonal()) {
                    otherSharedBookIds.add(b.getId());
                }
            }
        }

        Map<Long, List<LedgerEntry>> otherEntriesByBook = new HashMap<>();
        if (!otherBookIds.isEmpty()) {
            List<LedgerEntry> otherEntries = entryRepository
                    .findByBookIdInAndYearAndMonthOrderByEntryDateDescIdDesc(otherBookIds, targetYear, targetMonth);
            for (LedgerEntry e : otherEntries) {
                if (e.getBookId() != null) {
                    otherEntriesByBook.computeIfAbsent(e.getBookId(), k -> new ArrayList<>()).add(e);
                }
            }
        }
        Map<Long, Integer> sharedMemberCounts = otherSharedBookIds.isEmpty()
                ? Map.of()
                : bookService.countMembersByBookIds(otherSharedBookIds);

        List<LedgerDtos.OverviewBookBudget> result = new ArrayList<>(accessibleBooks.size());
        for (LedgerBook b : accessibleBooks) {
            if (Objects.equals(b.getId(), resolvedBookId)) {
                result.add(new LedgerDtos.OverviewBookBudget(
                        resolvedBookId, b.getName(), b.isPersonal(), resolvedMemberCount,
                        resolvedBudget, resolvedMonthSummary));
            } else {
                List<LedgerEntry> monthEntries = otherEntriesByBook.getOrDefault(b.getId(), List.of());
                LedgerDtos.BudgetSummary summary = budgetService.buildBudgetSummary(
                        b.getId(), targetYear, targetMonth, monthEntries);
                BigDecimal exp = BigDecimal.ZERO;
                BigDecimal inc = BigDecimal.ZERO;
                int counted = 0;
                for (LedgerEntry e : monthEntries) {
                    if (e.isExcludedFromSummary()) continue;
                    counted++;
                    BigDecimal amt = e.effectiveBookAmount();
                    if (LedgerCategoryCatalog.TYPE_EXPENSE.equals(e.getType())) exp = exp.add(amt);
                    else inc = inc.add(amt);
                }
                LedgerDtos.PeriodTotals bookMonthTotals = buildPeriodTotals(exp, inc, counted, elapsedMonthDays);
                int mc = b.isPersonal() ? 1 : Math.max(1, sharedMemberCounts.getOrDefault(b.getId(), 1));
                result.add(new LedgerDtos.OverviewBookBudget(
                        b.getId(), b.getName(), b.isPersonal(), mc, summary, bookMonthTotals));
            }
        }
        return result;
    }

    private void seedKnownCategories(Map<String, CategoryBucket> bucketMap, List<LedgerCustomCategory> customs) {
        for (LedgerCategoryCatalog.ParentGroup g : LedgerCategoryCatalog.EXPENSE_GROUPS) {
            bucketMap.put(
                    LedgerCategoryCatalog.TYPE_EXPENSE + ":" + g.key(),
                    new CategoryBucket(g.key(), g.name(), g.key(), LedgerCategoryCatalog.TYPE_EXPENSE));
        }
        for (LedgerCategoryCatalog.ParentGroup g : LedgerCategoryCatalog.INCOME_GROUPS) {
            bucketMap.put(
                    LedgerCategoryCatalog.TYPE_INCOME + ":" + g.key(),
                    new CategoryBucket(g.key(), g.name(), g.key(), LedgerCategoryCatalog.TYPE_INCOME));
        }
        for (LedgerCategoryCatalog.Category c : LedgerCategoryCatalog.INCOME_CATEGORIES) {
            bucketMap.putIfAbsent(
                    LedgerCategoryCatalog.TYPE_INCOME + ":" + c.key(),
                    new CategoryBucket(c.key(), c.name(), c.parentKey(), LedgerCategoryCatalog.TYPE_INCOME));
        }
        for (LedgerCustomCategory c : customs) {
            if (c.getCategoryKey() == null || c.getCategoryKey().isBlank()) continue;
            String type = LedgerCategoryCatalog.TYPE_INCOME.equalsIgnoreCase(c.getType())
                    ? LedgerCategoryCatalog.TYPE_INCOME
                    : LedgerCategoryCatalog.TYPE_EXPENSE;
            String parentKey = (c.getParentKey() != null && !c.getParentKey().isBlank())
                    ? c.getParentKey()
                    : c.getCategoryKey();
            bucketMap.putIfAbsent(
                    type + ":" + c.getCategoryKey(),
                    new CategoryBucket(c.getCategoryKey(), c.getName(), parentKey, type));
        }
    }

    private List<LedgerEntry> selectRecentEntries(List<LedgerEntry> allBookEntries, boolean personal) {
        if (allBookEntries == null || allBookEntries.isEmpty()) return List.of();
        if (personal) {
            return allBookEntries.size() > 8 ? allBookEntries.subList(0, 8) : allBookEntries;
        }
        // 共享账本：保留全本前 8 条 + 每位成员各自前 5 条，保持原始倒序，上限 24 条
        List<LedgerEntry> picked = new ArrayList<>();
        Map<Long, Integer> perMemberCount = new HashMap<>();
        int totalCap = 24;
        for (int i = 0; i < allBookEntries.size() && picked.size() < totalCap; i++) {
            LedgerEntry e = allBookEntries.get(i);
            Long accId = e.getAccountId();
            int memberSeen = accId != null ? perMemberCount.getOrDefault(accId, 0) : 0;
            if (i < 8 || (accId != null && memberSeen < 5)) {
                picked.add(e);
                if (accId != null) {
                    perMemberCount.put(accId, memberSeen + 1);
                }
            }
        }
        return picked;
    }

    private List<LedgerDtos.OverviewCategoryAmount> toCategoryAmountDtos(Map<String, CategoryBucket> bucketMap) {
        return bucketMap.values().stream()
                .map(b -> new LedgerDtos.OverviewCategoryAmount(
                        b.categoryKey,
                        b.categoryName,
                        b.parentKey,
                        b.type,
                        LedgerSupport.scale(b.dayAmt),
                        LedgerSupport.scale(b.weekAmt),
                        LedgerSupport.scale(b.monthAmt),
                        LedgerSupport.scale(b.yearAmt),
                        LedgerSupport.scale(b.totalAmt)
                ))
                .toList();
    }

    private LedgerDtos.PeriodTotals buildPeriodTotals(BigDecimal exp, BigDecimal inc, int count, int elapsedDays) {
        BigDecimal sExp = LedgerSupport.scale(exp);
        BigDecimal sInc = LedgerSupport.scale(inc);
        BigDecimal bal = LedgerSupport.scale(sInc.subtract(sExp));
        BigDecimal avg = sExp.divide(BigDecimal.valueOf(Math.max(1, elapsedDays)), 2, RoundingMode.HALF_UP);
        return new LedgerDtos.PeriodTotals(sExp, sInc, bal, count, avg);
    }

    private static final class CategoryBucket {
        final String categoryKey;
        final String categoryName;
        final String parentKey;
        final String type;
        BigDecimal dayAmt = BigDecimal.ZERO;
        BigDecimal weekAmt = BigDecimal.ZERO;
        BigDecimal monthAmt = BigDecimal.ZERO;
        BigDecimal yearAmt = BigDecimal.ZERO;
        BigDecimal totalAmt = BigDecimal.ZERO;

        CategoryBucket(String categoryKey, String categoryName, String parentKey, String type) {
            this.categoryKey = categoryKey;
            this.categoryName = categoryName;
            this.parentKey = parentKey;
            this.type = type;
        }

        void add(BigDecimal amount, boolean inDay, boolean inWeek, boolean inMonth, boolean inYear) {
            totalAmt = totalAmt.add(amount);
            if (inYear) yearAmt = yearAmt.add(amount);
            if (inMonth) monthAmt = monthAmt.add(amount);
            if (inWeek) weekAmt = weekAmt.add(amount);
            if (inDay) dayAmt = dayAmt.add(amount);
        }
    }

    private final class MemberAccumulator {
        final Long accountId;
        BigDecimal monthExp = BigDecimal.ZERO, monthInc = BigDecimal.ZERO;
        BigDecimal yearExp = BigDecimal.ZERO, yearInc = BigDecimal.ZERO;
        BigDecimal weekExp = BigDecimal.ZERO, weekInc = BigDecimal.ZERO;
        BigDecimal dayExp = BigDecimal.ZERO, dayInc = BigDecimal.ZERO;
        int monthCount = 0, yearCount = 0, weekCount = 0, dayCount = 0;
        final Map<String, CategoryBucket> bucketMap = new LinkedHashMap<>();

        MemberAccumulator(Long accountId, List<LedgerCustomCategory> customs) {
            this.accountId = accountId;
            seedKnownCategories(this.bucketMap, customs);
        }

        void addEntry(
                boolean isExpense,
                BigDecimal amt,
                boolean inDay,
                boolean inWeek,
                boolean inMonth,
                boolean inYear,
                String type,
                LedgerCategoryCatalog.ParentGroup parent,
                String subKey,
                String subName
        ) {
            if (inMonth) {
                monthCount++;
                if (isExpense) monthExp = monthExp.add(amt);
                else monthInc = monthInc.add(amt);
            }
            if (inYear) {
                yearCount++;
                if (isExpense) yearExp = yearExp.add(amt);
                else yearInc = yearInc.add(amt);
            }
            if (inWeek) {
                weekCount++;
                if (isExpense) weekExp = weekExp.add(amt);
                else weekInc = weekInc.add(amt);
            }
            if (inDay) {
                dayCount++;
                if (isExpense) dayExp = dayExp.add(amt);
                else dayInc = dayInc.add(amt);
            }
            CategoryBucket parentBucket = bucketMap.computeIfAbsent(
                    type + ":" + parent.key(),
                    k -> new CategoryBucket(parent.key(), parent.name(), parent.key(), type));
            parentBucket.add(amt, inDay, inWeek, inMonth, inYear);
            if (subKey != null && !subKey.isBlank() && !subKey.equals(parent.key()) && subName != null) {
                CategoryBucket subBucket = bucketMap.computeIfAbsent(
                        type + ":" + subKey,
                        k -> new CategoryBucket(subKey, subName, parent.key(), type));
                subBucket.add(amt, inDay, inWeek, inMonth, inYear);
            }
        }
    }
}
