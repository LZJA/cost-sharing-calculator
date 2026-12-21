package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.CurrentAccount;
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
        int monthCount = 0, yearCount = 0, weekCount = 0;

        // 分类聚合：同时聚合子分类 key 与一级大类 parentKey，方便卡片直接选大类（如「餐饮美食」）或具体子类
        Map<String, CategoryBucket> bucketMap = new LinkedHashMap<>();
        seedKnownCategories(bucketMap, customs);

        for (LedgerEntry e : allBookEntries) {
            LocalDate d = e.getEntryDate();
            if (d == null) continue;
            boolean isExpense = LedgerCategoryCatalog.TYPE_EXPENSE.equals(e.getType());
            BigDecimal amt = e.effectiveBookAmount();
            boolean inMonth = d.getYear() == targetYear && d.getMonthValue() == targetMonth;
            boolean inYear = d.getYear() == targetYear;
            boolean inWeek = !d.isBefore(weekStart) && !d.isAfter(weekEnd);

            if (inMonth) {
                monthEntries.add(e);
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

            String type = isExpense ? LedgerCategoryCatalog.TYPE_EXPENSE : LedgerCategoryCatalog.TYPE_INCOME;
            LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.resolveParentGroup(
                    type, e.getCategoryKey(), e.getCategoryName(), customs);

            // 累加到一级大类
            CategoryBucket parentBucket = bucketMap.computeIfAbsent(
                    type + ":" + parent.key(),
                    k -> new CategoryBucket(parent.key(), parent.name(), parent.key(), type));
            parentBucket.add(amt, inMonth, inYear);

            // 若子分类 key 不同于大类 key，也单独累计子分类
            String subKey = e.getCategoryKey();
            if (subKey != null && !subKey.isBlank() && !subKey.equals(parent.key())) {
                String subName = (e.getCategoryName() != null && !e.getCategoryName().isBlank())
                        ? e.getCategoryName()
                        : LedgerCategoryCatalog.resolve(type, subKey, "", customs).name();
                CategoryBucket subBucket = bucketMap.computeIfAbsent(
                        type + ":" + subKey,
                        k -> new CategoryBucket(subKey, subName, parent.key(), type));
                subBucket.add(amt, inMonth, inYear);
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

        LedgerDtos.BudgetSummary budgetSummary = budgetService.buildBudgetSummary(
                resolvedBookId, targetYear, targetMonth, monthEntries);

        LedgerDtos.WalletListResponse walletList = walletService.listWallets(resolvedBookId, false);
        LedgerDtos.TemplatesResponse templatesRes = templateService.listTemplates(resolvedBookId, targetYear, targetMonth);

        // 近期流水（最多 8 条）
        List<LedgerEntry> recentSlice = allBookEntries.size() > 8
                ? allBookEntries.subList(0, 8)
                : allBookEntries;
        Set<Long> accIds = new HashSet<>();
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
                    names.getOrDefault(e.getAccountId(), "成员")
            ));
        }

        List<LedgerDtos.OverviewCategoryAmount> categoryAmounts = bucketMap.values().stream()
                .map(b -> new LedgerDtos.OverviewCategoryAmount(
                        b.categoryKey,
                        b.categoryName,
                        b.parentKey,
                        b.type,
                        LedgerSupport.scale(b.monthAmt),
                        LedgerSupport.scale(b.yearAmt),
                        LedgerSupport.scale(b.totalAmt)
                ))
                .toList();

        int memberCount = book.isPersonal() ? 1 : Math.max(1, bookService.findBookMembers(resolvedBookId).size());
        long userEntries = currentUserId != null ? entryRepository.countByAccountId(currentUserId) : 0L;
        long userDays = (currentUserId != null && userEntries > 0)
                ? entryRepository.countDistinctEntryDateByAccountId(currentUserId)
                : 0L;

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
                budgetSummary,
                categoryAmounts,
                walletList.wallets(),
                walletList.totalBalance(),
                recentEntries,
                templatesRes.templates(),
                userEntries,
                userDays
        );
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
        BigDecimal monthAmt = BigDecimal.ZERO;
        BigDecimal yearAmt = BigDecimal.ZERO;
        BigDecimal totalAmt = BigDecimal.ZERO;

        CategoryBucket(String categoryKey, String categoryName, String parentKey, String type) {
            this.categoryKey = categoryKey;
            this.categoryName = categoryName;
            this.parentKey = parentKey;
            this.type = type;
        }

        void add(BigDecimal amount, boolean inMonth, boolean inYear) {
            totalAmt = totalAmt.add(amount);
            if (inYear) yearAmt = yearAmt.add(amount);
            if (inMonth) monthAmt = monthAmt.add(amount);
        }
    }
}
