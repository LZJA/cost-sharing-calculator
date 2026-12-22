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
        Long currentUserId = CurrentAccount.id();

        String scope = request.getScope() == null ? "BOOK" : request.getScope().trim().toUpperCase(Locale.ROOT);
        boolean saveBook = !"PERSONAL".equals(scope);
        boolean savePersonal = "PERSONAL".equals(scope) || "BOTH".equals(scope)
                || request.getPersonalMonthlyBudget() != null;

        if (saveBook) {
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
                        .filter(b -> !LedgerBudget.TOTAL_KEY.equals(b.getCategoryKey())
                                && !LedgerBudget.isUserTotalKey(b.getCategoryKey()))
                        .toList();
                Map<String, LedgerBudget> existingByKey = existingCats.stream()
                        .collect(Collectors.toMap(LedgerBudget::getCategoryKey, b -> b, (a, b) -> a));

                Set<String> keepKeys = new HashSet<>();
                for (LedgerDtos.CategoryBudgetInput input : request.getCategoryBudgets()) {
                    if (input == null || input.getCategoryKey() == null || input.getCategoryKey().isBlank()) continue;
                    String catKey = input.getCategoryKey().trim();
                    if (LedgerBudget.TOTAL_KEY.equals(catKey) || LedgerBudget.isUserTotalKey(catKey)) continue;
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
        }

        if (savePersonal && currentUserId != null) {
            String userKey = LedgerBudget.userTotalKey(currentUserId);
            Optional<LedgerBudget> personalOpt = budgetRepository.findByBookIdAndCategoryKey(bookId, userKey);
            if (request.getPersonalMonthlyBudget() == null || request.getPersonalMonthlyBudget().signum() <= 0) {
                personalOpt.ifPresent(budgetRepository::delete);
            } else {
                LedgerBudget personal = personalOpt.orElseGet(() -> {
                    LedgerBudget b = new LedgerBudget();
                    b.setBookId(bookId);
                    b.setCategoryKey(userKey);
                    return b;
                });
                personal.setAmount(LedgerSupport.scale(request.getPersonalMonthlyBudget()));
                budgetRepository.save(personal);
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
        Long currentUserId = null;
        try {
            currentUserId = CurrentAccount.id();
        } catch (Exception ignored) {}
        String myUserBudgetKey = currentUserId != null ? LedgerBudget.userTotalKey(currentUserId) : null;

        BigDecimal totalUsed = BigDecimal.ZERO;
        BigDecimal personalUsed = BigDecimal.ZERO;
        BigDecimal walletExcludedExpense = BigDecimal.ZERO;

        BigDecimal monthlyBudget = null;
        BigDecimal personalMonthlyBudget = null;
        List<LedgerBudget> catBudgets = new ArrayList<>();
        for (LedgerBudget b : budgets) {
            if (LedgerBudget.TOTAL_KEY.equals(b.getCategoryKey())) {
                monthlyBudget = LedgerSupport.scale(b.getAmount());
            } else if (LedgerBudget.isUserTotalKey(b.getCategoryKey())) {
                if (myUserBudgetKey != null && myUserBudgetKey.equals(b.getCategoryKey())
                        && b.getAmount() != null && b.getAmount().signum() > 0) {
                    personalMonthlyBudget = LedgerSupport.scale(b.getAmount());
                }
            } else if (b.getAmount() != null && b.getAmount().signum() > 0) {
                catBudgets.add(b);
            }
        }

        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(bookId);
        Map<String, BigDecimal> usedByCat = new HashMap<>();
        Map<String, BigDecimal> usedByGroup = new HashMap<>();
        for (LedgerEntry e : monthEntries) {
            if (LedgerCategoryCatalog.TYPE_EXPENSE.equals(e.getType())) {
                if (e.isExcludedFromSummary()) {
                    continue;
                }
                BigDecimal eff = e.effectiveBookAmount();
                if (e.isWalletFunded() && excludedWalletIds.contains(e.getWalletId())) {
                    walletExcludedExpense = walletExcludedExpense.add(eff);
                    continue;
                }
                if (e.isExcludedFromBudget()) {
                    continue;
                }
                totalUsed = totalUsed.add(eff);
                if (currentUserId != null) {
                    personalUsed = personalUsed.add(resolveMemberExpenseAmount(e, currentUserId));
                }
                usedByCat.merge(e.getCategoryKey(), eff, BigDecimal::add);
                LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.resolveParentGroup(
                        LedgerCategoryCatalog.TYPE_EXPENSE, e.getCategoryKey(), e.getCategoryName(), customs);
                usedByGroup.merge(parent.key(), eff, BigDecimal::add);
            }
        }
        totalUsed = LedgerSupport.scale(totalUsed);
        personalUsed = LedgerSupport.scale(personalUsed);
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

        YearMonth ym = YearMonth.of(year, month);
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int remainingDays;
        int elapsedDays;
        if (today.getYear() == year && today.getMonthValue() == month) {
            remainingDays = Math.max(1, ym.lengthOfMonth() - today.getDayOfMonth() + 1);
            elapsedDays = Math.max(1, today.getDayOfMonth());
        } else if (YearMonth.from(today).isBefore(ym)) {
            remainingDays = ym.lengthOfMonth();
            elapsedDays = 1;
        } else {
            remainingDays = 1;
            elapsedDays = ym.lengthOfMonth();
        }

        BigDecimal avgDailyUsed = totalUsed.divide(BigDecimal.valueOf(elapsedDays), 2, RoundingMode.HALF_UP);
        BigDecimal personalAvgDailyUsed = personalUsed.divide(BigDecimal.valueOf(elapsedDays), 2, RoundingMode.HALF_UP);

        LedgerDtos.PersonalBudgetProgress personalProgress;
        if (personalMonthlyBudget == null || personalMonthlyBudget.signum() <= 0) {
            personalProgress = new LedgerDtos.PersonalBudgetProgress(
                    null, personalUsed, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    0.0, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), personalAvgDailyUsed, "NONE");
        } else {
            BigDecimal pRem = LedgerSupport.scale(personalMonthlyBudget.subtract(personalUsed));
            double pPct = personalUsed.multiply(BigDecimal.valueOf(100))
                    .divide(personalMonthlyBudget, 1, RoundingMode.HALF_UP).doubleValue();
            BigDecimal pDaily = pRem.signum() > 0
                    ? pRem.divide(BigDecimal.valueOf(remainingDays), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            personalProgress = new LedgerDtos.PersonalBudgetProgress(
                    personalMonthlyBudget, personalUsed, pRem, pPct, pDaily, personalAvgDailyUsed, budgetStatus(pPct));
        }

        if (monthlyBudget == null || monthlyBudget.signum() <= 0) {
            return new LedgerDtos.BudgetSummary(
                    null, totalUsed, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    0.0, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), "NONE",
                    catProgress, walletExcludedExpense, avgDailyUsed, personalProgress);
        }

        BigDecimal remaining = LedgerSupport.scale(monthlyBudget.subtract(totalUsed));
        double usedPercent = totalUsed.multiply(BigDecimal.valueOf(100))
                .divide(monthlyBudget, 1, RoundingMode.HALF_UP).doubleValue();
        BigDecimal dailyAvailable = remaining.signum() > 0
                ? remaining.divide(BigDecimal.valueOf(remainingDays), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        return new LedgerDtos.BudgetSummary(
                monthlyBudget, totalUsed, remaining, usedPercent, dailyAvailable,
                budgetStatus(usedPercent), catProgress, walletExcludedExpense, avgDailyUsed, personalProgress);
    }

    private BigDecimal resolveMemberExpenseAmount(LedgerEntry entry, Long accountId) {
        if (entry == null || accountId == null) return BigDecimal.ZERO;
        if (entry.hasSplitShares()) {
            BigDecimal sum = BigDecimal.ZERO;
            for (LedgerEntryShare share : entry.getSplitShares()) {
                if (share != null && Objects.equals(share.getAccountId(), accountId)
                        && share.getAmount() != null && share.getAmount().signum() > 0) {
                    sum = sum.add(share.getAmount());
                }
            }
            return sum;
        }
        return Objects.equals(entry.getAccountId(), accountId) ? entry.effectiveBookAmount() : BigDecimal.ZERO;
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
        // 共享荷包支取及标记「不计入收支」的流水，不计入成员个人垫付 AA 平账。
        List<LedgerEntry> entries = allEntries.stream()
                .filter(e -> !e.isWalletFunded() && !e.isExcludedFromSummary())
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
