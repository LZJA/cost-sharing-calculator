package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.CurrentAccount;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 记账簿预算设置与共享账本月度结算服务。
 */
@Service
@RequiredArgsConstructor
public class LedgerBudgetService {

    private final LedgerEntryRepository repository;
    private final LedgerBookService bookService;
    private final LedgerBudgetRepository budgetRepository;
    private final LedgerCustomCategoryRepository customCategoryRepository;
    private final LedgerSettlementRepository settlementRepository;
    private final LedgerWalletService walletService;
    private final LedgerSupport support;
    private final ObjectMapper objectMapper;

    @Transactional
    public LedgerDtos.BudgetSummary saveBudgets(LedgerDtos.SaveBudgetRequest request) {
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(request.getBookId());
        Long bookId = access.book().getId();

        Optional<LedgerBudget> totalOpt = budgetRepository.findByBookIdAndCategoryKey(bookId, LedgerBudget.TOTAL_KEY);
        if (request.getMonthlyBudget() == null || request.getMonthlyBudget().signum() <= 0) {
            totalOpt.ifPresent(budgetRepository::delete);
        } else {
            LedgerBudget total = totalOpt.orElseGet(() -> {
                LedgerBudget b = new LedgerBudget();
                b.setBookId(bookId);
                b.setCategoryKey(LedgerBudget.TOTAL_KEY);
                return b;
            });
            total.setAmount(LedgerSupport.scale(request.getMonthlyBudget()));
            budgetRepository.save(total);
        }

        if (request.getCategoryBudgets() != null) {
            List<LedgerBudget> existingCats = budgetRepository.findByBookIdOrderByIdAsc(bookId).stream()
                    .filter(b -> !LedgerBudget.TOTAL_KEY.equals(b.getCategoryKey()))
                    .toList();
            Map<String, LedgerBudget> existingByKey = existingCats.stream()
                    .collect(Collectors.toMap(LedgerBudget::getCategoryKey, b -> b, (a, b) -> a));

            Set<String> keepKeys = new HashSet<>();
            for (LedgerDtos.CategoryBudgetInput input : request.getCategoryBudgets()) {
                if (input == null || input.getCategoryKey() == null || input.getCategoryKey().isBlank()) continue;
                String catKey = input.getCategoryKey().trim();
                if (LedgerBudget.TOTAL_KEY.equals(catKey)) continue;
                if (input.getAmount() == null || input.getAmount().signum() <= 0) continue;
                keepKeys.add(catKey);
                LedgerBudget b = existingByKey.getOrDefault(catKey, new LedgerBudget());
                b.setBookId(bookId);
                b.setCategoryKey(catKey);
                b.setAmount(LedgerSupport.scale(input.getAmount()));
                budgetRepository.save(b);
            }
            for (LedgerBudget old : existingCats) {
                if (!keepKeys.contains(old.getCategoryKey())) {
                    budgetRepository.delete(old);
                }
            }
        }

        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        List<LedgerEntry> currentMonthEntries = repository
                .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(bookId, today.getYear(), today.getMonthValue());
        return buildBudgetSummary(bookId, today.getYear(), today.getMonthValue(), currentMonthEntries);
    }

    @Transactional
    public LedgerDtos.BudgetSummary getBudgetSummary(Long bookId, Integer year, Integer month) {
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int y = year != null ? year : today.getYear();
        int m = month != null ? month : today.getMonthValue();
        LedgerSupport.validateYearMonth(y, m);
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        List<LedgerEntry> entries = repository
                .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(access.book().getId(), y, m);
        return buildBudgetSummary(access.book().getId(), y, m, entries);
    }

    public LedgerDtos.BudgetSummary buildBudgetSummary(Long bookId, int year, int month, List<LedgerEntry> monthEntries) {
        List<LedgerBudget> budgets = budgetRepository.findByBookIdOrderByIdAsc(bookId);
        Set<Long> excludedWalletIds = walletService.findBudgetExcludedWalletIds(bookId);
        BigDecimal totalUsed = BigDecimal.ZERO;
        BigDecimal walletExcludedExpense = BigDecimal.ZERO;

        BigDecimal monthlyBudget = null;
        List<LedgerBudget> catBudgets = new ArrayList<>();
        for (LedgerBudget b : budgets) {
            if (LedgerBudget.TOTAL_KEY.equals(b.getCategoryKey())) {
                monthlyBudget = LedgerSupport.scale(b.getAmount());
            } else if (b.getAmount() != null && b.getAmount().signum() > 0) {
                catBudgets.add(b);
            }
        }

        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(bookId);
        Map<String, BigDecimal> usedByCat = new HashMap<>();
        Map<String, BigDecimal> usedByGroup = new HashMap<>();
        for (LedgerEntry e : monthEntries) {
            if (LedgerCategoryCatalog.TYPE_EXPENSE.equals(e.getType())) {
                BigDecimal eff = e.effectiveBookAmount();
                if (e.isWalletFunded() && excludedWalletIds.contains(e.getWalletId())) {
                    walletExcludedExpense = walletExcludedExpense.add(eff);
                    continue;
                }
                totalUsed = totalUsed.add(eff);
                usedByCat.merge(e.getCategoryKey(), eff, BigDecimal::add);
                LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.resolveParentGroup(
                        LedgerCategoryCatalog.TYPE_EXPENSE, e.getCategoryKey(), e.getCategoryName(), customs);
                usedByGroup.merge(parent.key(), eff, BigDecimal::add);
            }
        }
        totalUsed = LedgerSupport.scale(totalUsed);
        walletExcludedExpense = LedgerSupport.scale(walletExcludedExpense);
        List<LedgerDtos.CategoryBudgetProgress> catProgress = new ArrayList<>();
        for (LedgerBudget cb : catBudgets) {
            BigDecimal bAmt = LedgerSupport.scale(cb.getAmount());
            boolean isGroupBudget = LedgerCategoryCatalog.isParentGroupKey(cb.getCategoryKey(), customs);
            BigDecimal used = LedgerSupport.scale(isGroupBudget
                    ? usedByGroup.getOrDefault(cb.getCategoryKey(), BigDecimal.ZERO)
                    : usedByCat.getOrDefault(cb.getCategoryKey(), BigDecimal.ZERO));
            BigDecimal rem = LedgerSupport.scale(bAmt.subtract(used));
            double pct = bAmt.signum() > 0
                    ? used.multiply(BigDecimal.valueOf(100)).divide(bAmt, 1, RoundingMode.HALF_UP).doubleValue()
                    : 0.0;
            String displayName;
            if (isGroupBudget) {
                displayName = LedgerCategoryCatalog.findParentGroup(
                        LedgerCategoryCatalog.TYPE_EXPENSE, cb.getCategoryKey(), customs).name();
            } else {
                LedgerCategoryCatalog.Category resolved = LedgerCategoryCatalog.resolve(
                        LedgerCategoryCatalog.TYPE_EXPENSE, cb.getCategoryKey(), "", customs);
                displayName = resolved.name();
            }
            catProgress.add(new LedgerDtos.CategoryBudgetProgress(
                    cb.getCategoryKey(), displayName, bAmt, used, rem, pct, budgetStatus(pct)));
        }

        if (monthlyBudget == null || monthlyBudget.signum() <= 0) {
            return new LedgerDtos.BudgetSummary(
                    null, LedgerSupport.scale(totalUsed), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    0.0, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), "NONE", catProgress, walletExcludedExpense);
        }

        BigDecimal remaining = LedgerSupport.scale(monthlyBudget.subtract(totalUsed));
        double usedPercent = totalUsed.multiply(BigDecimal.valueOf(100))
                .divide(monthlyBudget, 1, RoundingMode.HALF_UP).doubleValue();

        YearMonth ym = YearMonth.of(year, month);
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int remainingDays;
        if (today.getYear() == year && today.getMonthValue() == month) {
            remainingDays = Math.max(1, ym.lengthOfMonth() - today.getDayOfMonth() + 1);
        } else if (YearMonth.from(today).isBefore(ym)) {
            remainingDays = ym.lengthOfMonth();
        } else {
            remainingDays = 1;
        }
        BigDecimal dailyAvailable = remaining.signum() > 0
                ? remaining.divide(BigDecimal.valueOf(remainingDays), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        return new LedgerDtos.BudgetSummary(
                monthlyBudget, LedgerSupport.scale(totalUsed), remaining, usedPercent, dailyAvailable,
                budgetStatus(usedPercent), catProgress, walletExcludedExpense);
    }

    @Transactional
    public LedgerDtos.SettlementSummary getSettlement(Long bookId, Integer year, Integer month) {
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int targetYear = year != null ? year : today.getYear();
        int targetMonth = month != null ? month : today.getMonthValue();
        LedgerSupport.validateYearMonth(targetYear, targetMonth);

        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        List<LedgerEntry> allEntries = repository
                .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, targetMonth);
        // 共享荷包支取的消费由公用资金池支付，不计入成员个人垫付 AA 平账。
        List<LedgerEntry> entries = allEntries.stream()
                .filter(e -> !e.isWalletFunded())
                .toList();

        List<LedgerDtos.MemberStat> memberStats = support.buildMemberStats(book, entries);
        List<LedgerDtos.MemberStat> participants = memberStats.stream()
                .filter(m -> !"FORMER".equals(m.role()) || m.expense().signum() > 0 || m.paidExpense().signum() > 0)
                .toList();

        BigDecimal totalExpense = LedgerSupport.sumByType(entries, LedgerCategoryCatalog.TYPE_EXPENSE);
        int count = Math.max(1, participants.size());
        BigDecimal perPerson = totalExpense.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);

        // 有分账结果的月份，只抵消已分账的差额。未分账流水由垫付人暂担，避免跳过的费用又被平均分摊。
        boolean hasSplitShares = entries.stream().anyMatch(LedgerEntry::hasSplitShares);
        List<LedgerDtos.SettlementMemberBalance> balances = new ArrayList<>();
        long totalCents = totalExpense.movePointRight(2).longValueExact();
        for (int i = 0; i < participants.size(); i++) {
            LedgerDtos.MemberStat m = participants.get(i);
            BigDecimal shouldPay = hasSplitShares ? m.expense()
                    : BigDecimal.valueOf(totalCents / count + (i < totalCents % count ? 1 : 0), 2);
            BigDecimal paid = LedgerSupport.scale(m.paidExpense());
            BigDecimal net = LedgerSupport.scale(paid.subtract(shouldPay));
            balances.add(new LedgerDtos.SettlementMemberBalance(
                    m.accountId(), m.displayName(), m.role(), paid, shouldPay, net));
        }

        List<LedgerDtos.SettlementTransfer> transfers = LedgerSupport.simplifyDebts(balances);

        LedgerSettlement record = settlementRepository
                .findByBookIdAndYearAndMonth(book.getId(), targetYear, targetMonth)
                .orElse(null);
        boolean settled = record != null && record.isSettled();
        String settledByName = null;
        String settledAt = null;
        if (settled && record.getSettledBy() != null) {
            Map<Long, String> names = bookService.resolveAccountNames(Set.of(record.getSettledBy()));
            settledByName = names.getOrDefault(record.getSettledBy(), "成员");
        }
        if (settled && record.getSettledAt() != null) {
            settledAt = record.getSettledAt().format(LedgerSupport.TIME_FMT);
        }

        return new LedgerDtos.SettlementSummary(
                book.getId(),
                book.getName(),
                targetYear,
                targetMonth,
                LedgerSupport.scale(totalExpense),
                participants.size(),
                perPerson,
                hasSplitShares,
                balances,
                transfers,
                settled,
                settledByName,
                settledAt
        );
    }

    @Transactional
    public LedgerDtos.SettlementSummary markSettlement(LedgerDtos.MarkSettlementRequest request) {
        LedgerSupport.validateYearMonth(request.getYear(), request.getMonth());
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(request.getBookId());
        Long bookId = access.book().getId();
        LedgerDtos.SettlementSummary current = getSettlement(bookId, request.getYear(), request.getMonth());

        LedgerSettlement entity = settlementRepository
                .findByBookIdAndYearAndMonth(bookId, request.getYear(), request.getMonth())
                .orElseGet(() -> {
                    LedgerSettlement s = new LedgerSettlement();
                    s.setBookId(bookId);
                    s.setYear(request.getYear());
                    s.setMonth(request.getMonth());
                    return s;
                });
        entity.setTotalExpense(current.totalExpense());
        entity.setPerPersonAmount(current.perPersonAmount());
        try {
            entity.setTransfersJson(objectMapper.writeValueAsString(current.transfers()));
        } catch (Exception ignored) {
            entity.setTransfersJson("[]");
        }
        entity.setSettled(request.isSettled());
        if (request.isSettled()) {
            entity.setSettledBy(CurrentAccount.id());
            entity.setSettledAt(LocalDateTime.now(LedgerSupport.CHINA_ZONE));
        } else {
            entity.setSettledBy(null);
            entity.setSettledAt(null);
        }
        settlementRepository.save(entity);
        return getSettlement(bookId, request.getYear(), request.getMonth());
    }

    private String budgetStatus(double pct) {
        if (pct > 100.0) return "EXCEEDED";
        if (pct >= 80.0) return "WARNING";
        return "NORMAL";
    }
}
