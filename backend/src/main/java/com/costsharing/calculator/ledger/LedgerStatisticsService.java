package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.CurrentAccount;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 记账簿统计分析（月度/年度报表、一二级分类占比、趋势）与账单导出（CSV / Excel）服务。
 */
@Service
@RequiredArgsConstructor
public class LedgerStatisticsService {

    private final LedgerEntryRepository repository;
    private final LedgerBookService bookService;
    private final LedgerCustomCategoryRepository customCategoryRepository;
    private final LedgerBudgetService budgetService;
    private final LedgerCheckinService checkinService;
    private final LedgerSupport support;

    @Transactional
    public LedgerDtos.StatisticsResponse getStatistics(Integer year, Integer month) {
        return getStatistics(null, year, month, null);
    }

    @Transactional
    public LedgerDtos.StatisticsResponse getStatistics(Long bookId, Integer year, Integer month) {
        return getStatistics(bookId, year, month, null);
    }

    @Transactional
    public LedgerDtos.StatisticsResponse getStatistics(Long bookId, Integer year, Integer month, Long memberId) {
        return getStatistics(bookId, year, month, memberId, LedgerSupport.VIEW_BORNE);
    }

    @Transactional
    public LedgerDtos.StatisticsResponse getStatistics(
            Long bookId, Integer year, Integer month, Long memberId, String memberView) {
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int targetYear = year != null ? year : today.getYear();
        if (targetYear < 2000 || targetYear > 2100) {
            throw new IllegalArgumentException("年份无效");
        }
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        Long effectiveMemberId = book.isPersonal() ? null : memberId;
        String normalizedView = LedgerSupport.normalizeMemberView(memberView);

        if (month != null) {
            LedgerSupport.validateYearMonth(targetYear, month);
            List<LedgerEntry> allEntries = repository
                    .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, month);
            YearMonth prev = YearMonth.of(targetYear, month).minusMonths(1);
            List<LedgerEntry> allPrevEntries = repository
                    .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), prev.getYear(), prev.getMonthValue());
            return buildMonthlyStatistics(
                    access, accountId, targetYear, month, allEntries, allPrevEntries, effectiveMemberId, normalizedView);
        }

        List<LedgerEntry> allEntries = repository
                .findByBookIdAndYearOrderByEntryDateDescIdDesc(book.getId(), targetYear);
        List<LedgerEntry> allPrevEntries = repository
                .findByBookIdAndYearOrderByEntryDateDescIdDesc(book.getId(), targetYear - 1);
        return buildYearlyStatistics(
                access, accountId, targetYear, allEntries, allPrevEntries, effectiveMemberId, normalizedView);
    }

    @Transactional
    public LedgerDtos.ExportCsvResponse exportCsv(Long bookId, Integer year, Integer month) {
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int targetYear = year != null ? year : today.getYear();
        if (targetYear < 2000 || targetYear > 2100) {
            throw new IllegalArgumentException("年份无效");
        }
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        List<LedgerEntry> entries;
        String periodTag;
        if (month != null) {
            LedgerSupport.validateYearMonth(targetYear, month);
            entries = repository.findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, month);
            periodTag = targetYear + "-" + String.format("%02d", month);
        } else {
            entries = repository.findByBookIdAndYearOrderByEntryDateDescIdDesc(book.getId(), targetYear);
            periodTag = String.valueOf(targetYear);
        }
        support.enrichEntries(entries, access, CurrentAccount.id());

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("日期,类型,分类,事项,金额(元),支付方式,记账人,录入方式,分账状态,统计状态,备注\n");
        for (LedgerEntry e : entries) {
            BigDecimal effectiveAmt = LedgerCategoryCatalog.TYPE_INCOME.equals(e.getType())
                    ? LedgerSupport.scale(e.getAmount())
                    : e.effectiveBookAmount();
            String statStatus = e.isExcludedFromSummary()
                    ? "不计入收支"
                    : (e.isExcludedFromBudget() ? "不计入预算" : "正常");
            sb.append(LedgerSupport.csvCell(e.getEntryDate() != null ? e.getEntryDate().toString() : "")).append(',')
                    .append(LedgerSupport.csvCell(LedgerCategoryCatalog.TYPE_INCOME.equals(e.getType()) ? "收入" : "支出")).append(',')
                    .append(LedgerSupport.csvCell(e.getCategoryName())).append(',')
                    .append(LedgerSupport.csvCell(e.getTitle())).append(',')
                    .append(LedgerSupport.csvCell((LedgerCategoryCatalog.TYPE_INCOME.equals(e.getType()) ? "+" : "-") + effectiveAmt)).append(',')
                    .append(LedgerSupport.csvCell(e.getPaymentMethod())).append(',')
                    .append(LedgerSupport.csvCell(e.getRecorderName())).append(',')
                    .append(LedgerSupport.csvCell(LedgerSupport.formatSourceLabel(e.getSourceType()))).append(',')
                    .append(LedgerSupport.csvCell(formatSplitStatusForExport(e))).append(',')
                    .append(LedgerSupport.csvCell(statStatus)).append(',')
                    .append(LedgerSupport.csvCell(e.getNote())).append('\n');
        }
        String safeName = (book.getName() == null ? "ledger" : book.getName())
                .replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        String filename = safeName + "_" + periodTag + ".csv";
        return new LedgerDtos.ExportCsvResponse(filename, entries.size(), sb.toString());
    }

    @Transactional
    public LedgerDtos.ExportExcelResponse exportExcel(Long bookId, Integer year, Integer month) {
        return exportExcel(bookId, year, month, null);
    }

    @Transactional
    public LedgerDtos.ExportExcelResponse exportExcel(Long bookId, Integer year, Integer month, Long memberId) {
        return exportExcel(bookId, year, month, memberId, LedgerSupport.VIEW_BORNE);
    }

    @Transactional
    public LedgerDtos.ExportExcelResponse exportExcel(
            Long bookId, Integer year, Integer month, Long memberId, String memberView) {
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int targetYear = year != null ? year : today.getYear();
        if (targetYear < 2000 || targetYear > 2100) {
            throw new IllegalArgumentException("年份无效");
        }
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        List<LedgerEntry> allEntries;
        String periodTag;
        String periodLabel;
        if (month != null) {
            LedgerSupport.validateYearMonth(targetYear, month);
            allEntries = repository.findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, month);
            periodTag = targetYear + "-" + String.format("%02d", month);
            periodLabel = targetYear + "年" + month + "月";
        } else {
            allEntries = repository.findByBookIdAndYearOrderByEntryDateDescIdDesc(book.getId(), targetYear);
            periodTag = String.valueOf(targetYear);
            periodLabel = targetYear + "年全年";
        }

        Long effectiveMemberId = book.isPersonal() ? null : memberId;
        String normalizedView = LedgerSupport.normalizeMemberView(memberView);
        List<LedgerEntry> entries = LedgerSupport.scopeEntriesForMember(allEntries, effectiveMemberId, normalizedView);
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(book.getId());
        support.enrichEntries(entries, access, CurrentAccount.id(), customs, effectiveMemberId, normalizedView);

        List<LedgerEntry> statEntries = entries.stream().filter(e -> !e.isExcludedFromSummary()).toList();
        BigDecimal totalExpense = LedgerSupport.sumByType(
                statEntries, LedgerCategoryCatalog.TYPE_EXPENSE, effectiveMemberId, normalizedView);
        List<LedgerDtos.CategoryStat> expenseCats = buildCategoryStats(
                statEntries, LedgerCategoryCatalog.TYPE_EXPENSE, totalExpense, customs, effectiveMemberId, normalizedView);
        List<LedgerDtos.MemberStat> memberStats = support.buildMemberStats(book, allEntries);

        String memberName = effectiveMemberId == null ? null
                : bookService.resolveAccountNames(Set.of(effectiveMemberId)).getOrDefault(effectiveMemberId, "成员");
        String displayBookName = memberName != null ? book.getName() + "（" + memberName + "）" : book.getName();

        byte[] xlsxBytes = LedgerExcelBuilder.build(
                displayBookName, periodLabel, entries, expenseCats, memberStats, book.isPersonal() || effectiveMemberId != null);
        String safeName = (book.getName() == null ? "ledger" : book.getName())
                .replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        String safeMember = memberName == null ? "" : "_" + memberName.replaceAll("[\\\\/:*?\"<>|\\s]+", "_");
        String filename = safeName + safeMember + "_" + periodTag + ".xlsx";
        return new LedgerDtos.ExportExcelResponse(
                filename,
                entries.size(),
                Base64.getEncoder().encodeToString(xlsxBytes)
        );
    }

    private LedgerDtos.StatisticsResponse buildMonthlyStatistics(
            LedgerBookService.AccessibleBook access, Long accountId,
            int year, int month, List<LedgerEntry> allEntries, List<LedgerEntry> allPrevEntries,
            Long memberId, String memberView) {
        LedgerBook book = access.book();
        List<LedgerDtos.MemberStat> memberStats = support.buildMemberStats(book, allEntries);
        String selectedMemberName = support.resolveSelectedMemberName(memberId, memberStats);

        List<LedgerEntry> entries = LedgerSupport.scopeEntriesForMember(allEntries, memberId, memberView).stream()
                .filter(e -> !e.isExcludedFromSummary())
                .toList();
        List<LedgerEntry> prevEntries = LedgerSupport.scopeEntriesForMember(allPrevEntries, memberId, memberView).stream()
                .filter(e -> !e.isExcludedFromSummary())
                .toList();

        BigDecimal totalExpense = LedgerSupport.sumByType(entries, LedgerCategoryCatalog.TYPE_EXPENSE, memberId, memberView);
        BigDecimal totalIncome = LedgerSupport.sumByType(entries, LedgerCategoryCatalog.TYPE_INCOME, memberId, memberView);
        BigDecimal prevExpense = LedgerSupport.sumByType(prevEntries, LedgerCategoryCatalog.TYPE_EXPENSE, memberId, memberView);

        YearMonth ym = YearMonth.of(year, month);
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        YearMonth currentYm = YearMonth.from(today);
        boolean isCurrentMonth = ym.equals(currentYm);
        boolean isFutureMonth = ym.isAfter(currentYm);
        int elapsedDays = isCurrentMonth
                ? Math.max(1, today.getDayOfMonth())
                : ym.lengthOfMonth();
        BigDecimal avgExpense = totalExpense.divide(BigDecimal.valueOf(elapsedDays), 2, RoundingMode.HALF_UP);

        BigDecimal prevSamePeriodExpense;
        double samePeriodChangePercent;
        boolean samePeriodCompared;
        if (isCurrentMonth) {
            int cutoffDay = today.getDayOfMonth();
            List<LedgerEntry> prevSamePeriodEntries = prevEntries.stream()
                    .filter(e -> e.getEntryDate() != null && e.getEntryDate().getDayOfMonth() <= cutoffDay)
                    .toList();
            prevSamePeriodExpense = LedgerSupport.sumByType(
                    prevSamePeriodEntries, LedgerCategoryCatalog.TYPE_EXPENSE, memberId, memberView);
            samePeriodChangePercent = LedgerSupport.changePercent(totalExpense, prevSamePeriodExpense);
            samePeriodCompared = true;
        } else if (isFutureMonth) {
            prevSamePeriodExpense = BigDecimal.ZERO;
            samePeriodChangePercent = 0.0;
            samePeriodCompared = false;
        } else {
            prevSamePeriodExpense = prevExpense;
            samePeriodChangePercent = LedgerSupport.changePercent(totalExpense, prevExpense);
            samePeriodCompared = false;
        }

        Map<Integer, BigDecimal[]> byDay = new HashMap<>();
        for (LedgerEntry entry : entries) {
            int day = entry.getEntryDate().getDayOfMonth();
            BigDecimal viewAmt = LedgerSupport.resolveEntryAmountForView(entry, memberId, memberView);
            BigDecimal[] bucket = byDay.computeIfAbsent(day, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                bucket[1] = bucket[1].add(viewAmt);
            } else {
                bucket[0] = bucket[0].add(viewAmt);
            }
            bucket[2] = bucket[2].add(BigDecimal.ONE);
        }

        List<LedgerDtos.TrendPoint> trend = new ArrayList<>();
        for (int day = 1; day <= ym.lengthOfMonth(); day++) {
            BigDecimal[] bucket = byDay.get(day);
            trend.add(new LedgerDtos.TrendPoint(
                    day + "日",
                    bucket == null ? LedgerSupport.scale(BigDecimal.ZERO) : LedgerSupport.scale(bucket[0]),
                    bucket == null ? LedgerSupport.scale(BigDecimal.ZERO) : LedgerSupport.scale(bucket[1]),
                    bucket == null ? 0 : bucket[2].intValue()
            ));
        }

        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(book.getId());
        List<LedgerEntry> top = topExpenses(entries, memberId, memberView);
        support.enrichEntries(top, access, accountId, customs, memberId, memberView);

        String defaultCalcName = bookService.resolveCalculatorName(book.getDefaultCalculatorId());
        Long defaultCalcId = defaultCalcName != null ? book.getDefaultCalculatorId() : null;
        LedgerDtos.BudgetSummary budget = memberId == null
                ? budgetService.buildBudgetSummary(book.getId(), year, month, allEntries)
                : null;

        Long checkinAccountId = memberId != null ? memberId : accountId;
        int noSpendDays = checkinService.countCheckinsInMonth(checkinAccountId, book.getId(), year, month);

        return new LedgerDtos.StatisticsResponse(
                book.getId(),
                book.getName(),
                book.isPersonal(),
                defaultCalcId,
                defaultCalcName,
                "MONTH",
                year,
                month,
                LedgerSupport.scale(totalExpense),
                LedgerSupport.scale(totalIncome),
                LedgerSupport.scale(totalIncome.subtract(totalExpense)),
                avgExpense,
                entries.size(),
                LedgerSupport.scale(prevExpense),
                LedgerSupport.changePercent(totalExpense, prevExpense),
                buildCategoryStats(entries, LedgerCategoryCatalog.TYPE_EXPENSE, totalExpense, customs, memberId, memberView),
                buildCategoryStats(entries, LedgerCategoryCatalog.TYPE_INCOME, totalIncome, customs, memberId, memberView),
                buildCategoryGroupStats(entries, LedgerCategoryCatalog.TYPE_EXPENSE, totalExpense, customs, memberId, memberView),
                buildCategoryGroupStats(entries, LedgerCategoryCatalog.TYPE_INCOME, totalIncome, customs, memberId, memberView),
                memberStats,
                trend,
                top,
                budget,
                memberId,
                selectedMemberName,
                LedgerSupport.scale(prevSamePeriodExpense),
                samePeriodChangePercent,
                samePeriodCompared,
                noSpendDays
        );
    }

    private LedgerDtos.StatisticsResponse buildYearlyStatistics(
            LedgerBookService.AccessibleBook access, Long accountId,
            int year, List<LedgerEntry> allEntries, List<LedgerEntry> allPrevEntries,
            Long memberId, String memberView) {
        LedgerBook book = access.book();
        List<LedgerDtos.MemberStat> memberStats = support.buildMemberStats(book, allEntries);
        String selectedMemberName = support.resolveSelectedMemberName(memberId, memberStats);

        List<LedgerEntry> entries = LedgerSupport.scopeEntriesForMember(allEntries, memberId, memberView).stream()
                .filter(e -> !e.isExcludedFromSummary())
                .toList();
        List<LedgerEntry> prevEntries = LedgerSupport.scopeEntriesForMember(allPrevEntries, memberId, memberView).stream()
                .filter(e -> !e.isExcludedFromSummary())
                .toList();

        BigDecimal totalExpense = LedgerSupport.sumByType(entries, LedgerCategoryCatalog.TYPE_EXPENSE, memberId, memberView);
        BigDecimal totalIncome = LedgerSupport.sumByType(entries, LedgerCategoryCatalog.TYPE_INCOME, memberId, memberView);
        BigDecimal prevExpense = LedgerSupport.sumByType(prevEntries, LedgerCategoryCatalog.TYPE_EXPENSE, memberId, memberView);

        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        boolean isCurrentYear = year == today.getYear();
        boolean isFutureYear = year > today.getYear();
        int elapsedMonths = isCurrentYear ? Math.max(1, today.getMonthValue()) : 12;
        BigDecimal avgExpense = totalExpense.divide(BigDecimal.valueOf(elapsedMonths), 2, RoundingMode.HALF_UP);

        BigDecimal prevSamePeriodExpense;
        double samePeriodChangePercent;
        boolean samePeriodCompared;
        if (isCurrentYear) {
            LocalDate prevCutoff = today.minusYears(1);
            List<LedgerEntry> prevSamePeriodEntries = prevEntries.stream()
                    .filter(e -> e.getEntryDate() != null && !e.getEntryDate().isAfter(prevCutoff))
                    .toList();
            prevSamePeriodExpense = LedgerSupport.sumByType(
                    prevSamePeriodEntries, LedgerCategoryCatalog.TYPE_EXPENSE, memberId, memberView);
            samePeriodChangePercent = LedgerSupport.changePercent(totalExpense, prevSamePeriodExpense);
            samePeriodCompared = true;
        } else if (isFutureYear) {
            prevSamePeriodExpense = BigDecimal.ZERO;
            samePeriodChangePercent = 0.0;
            samePeriodCompared = false;
        } else {
            prevSamePeriodExpense = prevExpense;
            samePeriodChangePercent = LedgerSupport.changePercent(totalExpense, prevExpense);
            samePeriodCompared = false;
        }

        Map<Integer, BigDecimal[]> byMonth = new HashMap<>();
        for (LedgerEntry entry : entries) {
            BigDecimal viewAmt = LedgerSupport.resolveEntryAmountForView(entry, memberId, memberView);
            BigDecimal[] bucket = byMonth.computeIfAbsent(entry.getMonth(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                bucket[1] = bucket[1].add(viewAmt);
            } else {
                bucket[0] = bucket[0].add(viewAmt);
            }
            bucket[2] = bucket[2].add(BigDecimal.ONE);
        }

        List<LedgerDtos.TrendPoint> trend = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            BigDecimal[] bucket = byMonth.get(m);
            trend.add(new LedgerDtos.TrendPoint(
                    m + "月",
                    bucket == null ? LedgerSupport.scale(BigDecimal.ZERO) : LedgerSupport.scale(bucket[0]),
                    bucket == null ? LedgerSupport.scale(BigDecimal.ZERO) : LedgerSupport.scale(bucket[1]),
                    bucket == null ? 0 : bucket[2].intValue()
            ));
        }

        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(book.getId());
        List<LedgerEntry> top = topExpenses(entries, memberId, memberView);
        support.enrichEntries(top, access, accountId, customs, memberId, memberView);

        String defaultCalcName = bookService.resolveCalculatorName(book.getDefaultCalculatorId());
        Long defaultCalcId = defaultCalcName != null ? book.getDefaultCalculatorId() : null;

        Long checkinAccountId = memberId != null ? memberId : accountId;
        int noSpendDays = checkinService.countCheckinsInYear(checkinAccountId, book.getId(), year);

        return new LedgerDtos.StatisticsResponse(
                book.getId(),
                book.getName(),
                book.isPersonal(),
                defaultCalcId,
                defaultCalcName,
                "YEAR",
                year,
                null,
                LedgerSupport.scale(totalExpense),
                LedgerSupport.scale(totalIncome),
                LedgerSupport.scale(totalIncome.subtract(totalExpense)),
                avgExpense,
                entries.size(),
                LedgerSupport.scale(prevExpense),
                LedgerSupport.changePercent(totalExpense, prevExpense),
                buildCategoryStats(entries, LedgerCategoryCatalog.TYPE_EXPENSE, totalExpense, customs, memberId, memberView),
                buildCategoryStats(entries, LedgerCategoryCatalog.TYPE_INCOME, totalIncome, customs, memberId, memberView),
                buildCategoryGroupStats(entries, LedgerCategoryCatalog.TYPE_EXPENSE, totalExpense, customs, memberId, memberView),
                buildCategoryGroupStats(entries, LedgerCategoryCatalog.TYPE_INCOME, totalIncome, customs, memberId, memberView),
                memberStats,
                trend,
                top,
                null,
                memberId,
                selectedMemberName,
                LedgerSupport.scale(prevSamePeriodExpense),
                samePeriodChangePercent,
                samePeriodCompared,
                noSpendDays
        );
    }

    private List<LedgerDtos.CategoryStat> buildCategoryStats(
            List<LedgerEntry> entries, String type, BigDecimal total, List<LedgerCustomCategory> customs,
            Long memberId, String memberView) {
        Map<String, List<LedgerEntry>> grouped = entries.stream()
                .filter(e -> type.equals(e.getType()))
                .collect(Collectors.groupingBy(LedgerEntry::getCategoryKey));

        return grouped.entrySet().stream()
                .map(e -> {
                    LedgerEntry sample = e.getValue().get(0);
                    BigDecimal sum = e.getValue().stream()
                            .map(item -> LedgerSupport.resolveEntryAmountForView(item, memberId, memberView))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    double pct = total.signum() > 0
                            ? sum.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP).doubleValue()
                            : 0.0;
                    LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.resolveParentGroup(
                            type, sample.getCategoryKey(), sample.getCategoryName(), customs);
                    LedgerCategoryCatalog.Category sys = LedgerCategoryCatalog.findSystemCategory(type, sample.getCategoryKey());
                    String displayName = sys != null ? sys.name() : sample.getCategoryName();
                    return new LedgerDtos.CategoryStat(
                            sample.getCategoryKey(),
                            displayName,
                            sample.getCategoryEmoji(),
                            LedgerSupport.scale(sum),
                            e.getValue().size(),
                            pct,
                            parent.key(),
                            parent.name(),
                            0.0
                    );
                })
                .filter(stat -> stat.amount().signum() > 0)
                .sorted(Comparator.comparing(LedgerDtos.CategoryStat::amount).reversed())
                .toList();
    }

    private List<LedgerDtos.CategoryGroupStat> buildCategoryGroupStats(
            List<LedgerEntry> entries, String type, BigDecimal total, List<LedgerCustomCategory> customs,
            Long memberId, String memberView) {
        Map<String, List<LedgerEntry>> byGroup = new LinkedHashMap<>();
        Map<String, LedgerCategoryCatalog.ParentGroup> groupMeta = new HashMap<>();

        for (LedgerEntry entry : entries) {
            if (!type.equals(entry.getType())) continue;
            if (LedgerSupport.resolveEntryAmountForView(entry, memberId, memberView).signum() <= 0) continue;
            LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.resolveParentGroup(
                    type, entry.getCategoryKey(), entry.getCategoryName(), customs);
            groupMeta.putIfAbsent(parent.key(), parent);
            byGroup.computeIfAbsent(parent.key(), k -> new ArrayList<>()).add(entry);
        }

        return byGroup.entrySet().stream()
                .map(groupEntry -> {
                    LedgerCategoryCatalog.ParentGroup parent = groupMeta.get(groupEntry.getKey());
                    List<LedgerEntry> groupItems = groupEntry.getValue();
                    BigDecimal groupSum = groupItems.stream()
                            .map(item -> LedgerSupport.resolveEntryAmountForView(item, memberId, memberView))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    double groupPctOfTotal = total.signum() > 0
                            ? groupSum.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP).doubleValue()
                            : 0.0;

                    Map<String, List<LedgerEntry>> byChild = groupItems.stream()
                            .collect(Collectors.groupingBy(LedgerEntry::getCategoryKey));
                    List<LedgerDtos.CategoryStat> children = byChild.entrySet().stream()
                            .map(childEntry -> {
                                LedgerEntry sample = childEntry.getValue().get(0);
                                BigDecimal childSum = childEntry.getValue().stream()
                                        .map(item -> LedgerSupport.resolveEntryAmountForView(item, memberId, memberView))
                                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                                double childPctOfTotal = total.signum() > 0
                                        ? childSum.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP).doubleValue()
                                        : 0.0;
                                double childPctOfGroup = groupSum.signum() > 0
                                        ? childSum.multiply(BigDecimal.valueOf(100)).divide(groupSum, 1, RoundingMode.HALF_UP).doubleValue()
                                        : 0.0;
                                LedgerCategoryCatalog.Category sys = LedgerCategoryCatalog.findSystemCategory(type, sample.getCategoryKey());
                                String displayName = sys != null ? sys.name() : sample.getCategoryName();
                                return new LedgerDtos.CategoryStat(
                                        sample.getCategoryKey(),
                                        displayName,
                                        sample.getCategoryEmoji(),
                                        LedgerSupport.scale(childSum),
                                        childEntry.getValue().size(),
                                        childPctOfTotal,
                                        parent.key(),
                                        parent.name(),
                                        childPctOfGroup
                                );
                            })
                            .filter(stat -> stat.amount().signum() > 0)
                            .sorted(Comparator.comparing(LedgerDtos.CategoryStat::amount).reversed())
                            .toList();

                    return new LedgerDtos.CategoryGroupStat(
                            parent.key(),
                            parent.name(),
                            parent.emoji(),
                            parent.iconName(),
                            parent.color(),
                            parent.bgColor(),
                            LedgerSupport.scale(groupSum),
                            groupItems.size(),
                            groupPctOfTotal,
                            children
                    );
                })
                .filter(grp -> grp.amount().signum() > 0)
                .sorted(Comparator.comparing(LedgerDtos.CategoryGroupStat::amount).reversed())
                .toList();
    }

    private List<LedgerEntry> topExpenses(List<LedgerEntry> entries, Long memberId, String memberView) {
        return entries.stream()
                .filter(e -> LedgerCategoryCatalog.TYPE_EXPENSE.equals(e.getType()))
                .filter(e -> LedgerSupport.resolveEntryAmountForView(e, memberId, memberView).signum() > 0)
                .sorted(Comparator.comparing((LedgerEntry e) ->
                        LedgerSupport.resolveEntryAmountForView(e, memberId, memberView)).reversed())
                .limit(10)
                .toList();
    }

    private String formatSplitStatusForExport(LedgerEntry e) {
        if (e.getLinkedBillId() == null && !e.hasSplitShares()) {
            return "未分账";
        }
        String base = "已分账" + (e.getLinkedCalculatorName() != null ? "(" + e.getLinkedCalculatorName() + ")" : "");
        if (e.hasSplitShares()) {
            String detail = e.getSplitShares().stream()
                    .filter(s -> s != null && s.getAmount() != null && s.getAmount().signum() > 0)
                    .map(s -> (s.getDisplayName() != null ? s.getDisplayName() : "成员") + "¥" + LedgerSupport.scale(s.getAmount()))
                    .collect(Collectors.joining("/"));
            if (!detail.isEmpty()) {
                return base + " " + detail;
            }
        }
        return base;
    }
}
