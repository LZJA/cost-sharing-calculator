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
import java.util.*;
import java.util.stream.Collectors;

/**
 * 记账本攒钱荷包领域服务（按账本隔离、悲观锁防并发超扣与个人月结余防重复超转）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerWalletService {

    private static final int MAX_ACTIVE_WALLETS_PER_BOOK = 20;
    private static final Set<String> ALLOWED_COLORS = Set.of("pink", "teal", "amber", "blue", "purple");

    private final LedgerWalletRepository walletRepository;
    private final LedgerWalletTransactionRepository txRepository;
    private final LedgerEntryRepository entryRepository;
    private final LedgerBookService bookService;

    @Transactional
    public List<LedgerWallet> findActiveWalletsForBook(Long bookId) {
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        return walletRepository.findByBookIdAndArchivedFalseOrderBySortOrderAscIdAsc(access.book().getId());
    }

    @Transactional
    public LedgerDtos.WalletListResponse listWallets(Long bookId, boolean includeArchived) {
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        List<LedgerWallet> wallets = includeArchived
                ? walletRepository.findByBookIdOrderByArchivedAscSortOrderAscIdAsc(book.getId())
                : walletRepository.findByBookIdAndArchivedFalseOrderBySortOrderAscIdAsc(book.getId());

        Map<Long, BigDecimal[]> totalsByWallet = aggregateTotalsByWallet(wallets);
        BigDecimal totalBalance = BigDecimal.ZERO;
        int activeCount = 0;
        List<LedgerDtos.WalletSummary> views = new ArrayList<>();
        for (LedgerWallet w : wallets) {
            if (!w.isArchived()) {
                totalBalance = totalBalance.add(LedgerSupport.scale(w.getBalance()));
                activeCount++;
            }
            BigDecimal[] totals = totalsByWallet.getOrDefault(w.getId(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            views.add(toSummary(w, totals[0], totals[1]));
        }

        return new LedgerDtos.WalletListResponse(
                book.getId(),
                book.getName(),
                book.isPersonal(),
                LedgerSupport.scale(totalBalance),
                activeCount,
                views
        );
    }

    @Transactional
    public LedgerDtos.WalletSurplusResponse getSurplusSummary(Long bookId, Integer year, Integer month) {
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int y = year != null ? year : today.getYear();
        int m = month != null ? month : today.getMonthValue();
        LedgerSupport.validateYearMonth(y, m);

        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        return computePersonalMonthSurplus(access.book(), accountId, y, m);
    }

    @Transactional
    public LedgerDtos.WalletSummary createWallet(LedgerDtos.CreateWalletRequest req) {
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(req.getBookId());
        LedgerBook book = access.book();

        List<LedgerWallet> existing = walletRepository.findByBookIdAndArchivedFalseOrderBySortOrderAscIdAsc(book.getId());
        if (existing.size() >= MAX_ACTIVE_WALLETS_PER_BOOK) {
            throw new IllegalArgumentException("单个账本最多创建 " + MAX_ACTIVE_WALLETS_PER_BOOK + " 个启用中的荷包");
        }

        String name = req.getName() == null ? "" : req.getName().trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("请填写荷包名称");
        }
        boolean dup = existing.stream().anyMatch(w -> w.getName().equalsIgnoreCase(name));
        if (dup) {
            throw new IllegalArgumentException("当前账本已存在同名荷包「" + name + "」");
        }

        LedgerWallet wallet = new LedgerWallet();
        wallet.setBookId(book.getId());
        wallet.setName(LedgerSupport.trimToMax(name, 60));
        wallet.setIcon(normalizeIcon(req.getIcon()));
        wallet.setColor(normalizeColor(req.getColor()));
        wallet.setBackground(normalizeBackground(req.getBackground()));
        wallet.setEnableBackground(req.getEnableBackground() == null || Boolean.TRUE.equals(req.getEnableBackground()));
        wallet.setBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        wallet.setTargetAmount(req.getTargetAmount() != null && req.getTargetAmount().signum() > 0
                ? LedgerSupport.scale(req.getTargetAmount()) : null);
        wallet.setMonthlyPlanAmount(req.getMonthlyPlanAmount() != null && req.getMonthlyPlanAmount().signum() > 0
                ? LedgerSupport.scale(req.getMonthlyPlanAmount()) : null);
        wallet.setExcludeFromBudget(req.getExcludeFromBudget() == null || Boolean.TRUE.equals(req.getExcludeFromBudget()));
        wallet.setArchived(false);
        wallet.setSortOrder(existing.size());
        wallet.setCreatedBy(accountId);

        LedgerWallet saved = walletRepository.save(wallet);
        log.info("创建攒钱荷包: bookId={}, walletId={}, name={}, by={}", book.getId(), saved.getId(), saved.getName(), accountId);
        return toSummary(saved, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    @Transactional
    public LedgerDtos.WalletSummary updateWallet(Long walletId, LedgerDtos.UpdateWalletRequest req) {
        LedgerWallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(wallet.getBookId());

        if (req.getArchived() != null && req.getArchived() != wallet.isArchived()) {
            if (!access.isOwner() && !Objects.equals(wallet.getCreatedBy(), CurrentAccount.id())) {
                throw new AccessException(403, "仅账本创建者或荷包创建人可归档或恢复荷包");
            }
            wallet.setArchived(req.getArchived());
        }

        if (req.getName() != null) {
            String name = req.getName().trim();
            if (name.isEmpty()) {
                throw new IllegalArgumentException("荷包名称不能为空");
            }
            String finalName = LedgerSupport.trimToMax(name, 60);
            boolean dup = walletRepository.findByBookIdAndArchivedFalseOrderBySortOrderAscIdAsc(wallet.getBookId())
                    .stream().anyMatch(w -> !Objects.equals(w.getId(), wallet.getId()) && w.getName().equalsIgnoreCase(finalName));
            if (dup) {
                throw new IllegalArgumentException("当前账本已存在同名荷包「" + finalName + "」");
            }
            wallet.setName(finalName);
        }
        if (req.getIcon() != null) {
            wallet.setIcon(normalizeIcon(req.getIcon()));
        }
        if (req.getColor() != null) {
            wallet.setColor(normalizeColor(req.getColor()));
        }
        if (Boolean.TRUE.equals(req.getClearBackground())) {
            wallet.setBackground(null);
        } else if (req.getBackground() != null) {
            wallet.setBackground(normalizeBackground(req.getBackground()));
        }
        if (req.getEnableBackground() != null) {
            wallet.setEnableBackground(req.getEnableBackground());
        }
        if (Boolean.TRUE.equals(req.getClearTargetAmount())) {
            wallet.setTargetAmount(null);
        } else if (req.getTargetAmount() != null) {
            if (req.getTargetAmount().signum() <= 0) {
                wallet.setTargetAmount(null);
            } else {
                wallet.setTargetAmount(LedgerSupport.scale(req.getTargetAmount()));
            }
        }
        if (Boolean.TRUE.equals(req.getClearMonthlyPlanAmount())) {
            wallet.setMonthlyPlanAmount(null);
        } else if (req.getMonthlyPlanAmount() != null) {
            if (req.getMonthlyPlanAmount().signum() <= 0) {
                wallet.setMonthlyPlanAmount(null);
            } else {
                wallet.setMonthlyPlanAmount(LedgerSupport.scale(req.getMonthlyPlanAmount()));
            }
        }
        if (req.getExcludeFromBudget() != null) {
            wallet.setExcludeFromBudget(req.getExcludeFromBudget());
        }

        LedgerWallet saved = walletRepository.save(wallet);
        BigDecimal[] totals = aggregateTotalsByWallet(List.of(saved))
                .getOrDefault(saved.getId(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
        return toSummary(saved, totals[0], totals[1]);
    }

    @Transactional
    public void deleteWallet(Long walletId) {
        LedgerWallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(wallet.getBookId());
        if (!access.isOwner() && !Objects.equals(wallet.getCreatedBy(), CurrentAccount.id())) {
            throw new AccessException(403, "仅账本创建者或荷包创建人可删除荷包");
        }
        if (wallet.getBalance() != null && wallet.getBalance().signum() > 0) {
            throw new IllegalArgumentException("荷包还有余额 ¥" + LedgerSupport.scale(wallet.getBalance()) + "，请先转出余额或选择归档");
        }
        long entryExpenseCount = txRepository.countByWalletIdAndTxType(wallet.getId(), LedgerWalletTransaction.TX_ENTRY_EXPENSE);
        if (entryExpenseCount > 0) {
            throw new IllegalArgumentException("该荷包已有关联的记账支取记录，为保留历史对账请使用「归档」功能");
        }
        txRepository.deleteByWalletId(wallet.getId());
        walletRepository.delete(wallet);
    }

    @Transactional
    public LedgerDtos.WalletDetailResponse deposit(Long walletId, LedgerDtos.WalletDepositRequest req) {
        Long accountId = CurrentAccount.id();
        LedgerWallet initial = walletRepository.findById(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(initial.getBookId());
        LedgerBook book = access.book();

        BigDecimal amount = LedgerSupport.scale(req.getAmount());
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("存入金额必须大于 0");
        }
        String sourceType = normalizeDepositSource(req.getSourceType());
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        LocalDate txDate = req.getTxDate() != null ? req.getTxDate() : today;
        Integer sourceYear = null;
        Integer sourceMonth = null;

        if (LedgerWalletTransaction.SOURCE_MONTHLY_SURPLUS.equals(sourceType)) {
            sourceYear = req.getSourceYear() != null ? req.getSourceYear() : txDate.getYear();
            sourceMonth = req.getSourceMonth() != null ? req.getSourceMonth() : txDate.getMonthValue();
            LedgerSupport.validateYearMonth(sourceYear, sourceMonth);
            // 统一锁序：先锁账本行，再锁荷包行，彻底杜绝并发重复超转本人月结余及死锁。
            bookService.lockBook(book.getId());
            LedgerDtos.WalletSurplusResponse surplus = computePersonalMonthSurplus(book, accountId, sourceYear, sourceMonth);
            if (amount.compareTo(surplus.availableSurplus()) > 0) {
                throw new IllegalArgumentException(
                        "超过本人 " + sourceYear + "年" + sourceMonth + "月剩余可转结余（当前可转 ¥"
                                + surplus.availableSurplus().toPlainString() + "）");
            }
        }

        LedgerWallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        if (wallet.isArchived()) {
            throw new IllegalArgumentException("该荷包已归档，请先恢复后再存入");
        }

        String defaultTitle = LedgerWalletTransaction.SOURCE_MONTHLY_SURPLUS.equals(sourceType)
                ? sourceYear + "年" + sourceMonth + "月结余转入"
                : "存入" + wallet.getName();
        String title = (req.getTitle() != null && !req.getTitle().trim().isEmpty())
                ? LedgerSupport.trimToMax(req.getTitle().trim(), 100)
                : LedgerSupport.trimToMax(defaultTitle, 100);

        LedgerWalletTransaction tx = new LedgerWalletTransaction();
        tx.setWalletId(wallet.getId());
        tx.setBookId(book.getId());
        tx.setAccountId(accountId);
        tx.setTxType(LedgerWalletTransaction.TX_DEPOSIT);
        tx.setSourceType(sourceType);
        tx.setAmount(amount);
        tx.setTxDate(txDate);
        tx.setYear(txDate.getYear());
        tx.setMonth(txDate.getMonthValue());
        tx.setSourceYear(sourceYear);
        tx.setSourceMonth(sourceMonth);
        tx.setTitle(title);
        tx.setNote(LedgerSupport.trimToMax(req.getNote(), 300));
        txRepository.save(tx);

        recomputeWalletBalanceAndSnapshots(wallet);
        log.info("荷包存入成功: walletId={}, accountId={}, sourceType={}, amount={}, newBalance={}",
                wallet.getId(), accountId, sourceType, amount, wallet.getBalance());
        return getWalletDetail(wallet.getId(), txDate.getYear(), txDate.getMonthValue(), "MONTH", null, null);
    }

    @Transactional
    public LedgerDtos.WalletDetailResponse withdrawManual(Long walletId, LedgerDtos.WalletWithdrawRequest req) {
        Long accountId = CurrentAccount.id();
        LedgerWallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        bookService.resolveAccessibleBook(wallet.getBookId());
        if (wallet.isArchived()) {
            throw new IllegalArgumentException("该荷包已归档，请先恢复后再操作");
        }
        BigDecimal amount = LedgerSupport.scale(req.getAmount());
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("转出金额必须大于 0");
        }
        BigDecimal currentBalance = LedgerSupport.scale(wallet.getBalance());
        if (amount.compareTo(currentBalance) > 0) {
            throw new IllegalArgumentException("荷包余额不足（当前可用 ¥" + currentBalance.toPlainString() + "）");
        }

        LocalDate txDate = req.getTxDate() != null ? req.getTxDate() : LocalDate.now(LedgerSupport.CHINA_ZONE);
        String title = (req.getTitle() != null && !req.getTitle().trim().isEmpty())
                ? LedgerSupport.trimToMax(req.getTitle().trim(), 100)
                : LedgerSupport.trimToMax("从" + wallet.getName() + "转出", 100);

        LedgerWalletTransaction tx = new LedgerWalletTransaction();
        tx.setWalletId(wallet.getId());
        tx.setBookId(wallet.getBookId());
        tx.setAccountId(accountId);
        tx.setTxType(LedgerWalletTransaction.TX_MANUAL_OUT);
        tx.setSourceType(LedgerWalletTransaction.SOURCE_MANUAL);
        tx.setAmount(amount);
        tx.setTxDate(txDate);
        tx.setYear(txDate.getYear());
        tx.setMonth(txDate.getMonthValue());
        tx.setTitle(title);
        tx.setNote(LedgerSupport.trimToMax(req.getNote(), 300));
        txRepository.save(tx);

        recomputeWalletBalanceAndSnapshots(wallet);
        return getWalletDetail(wallet.getId(), txDate.getYear(), txDate.getMonthValue(), "MONTH", null, null);
    }

    @Transactional
    public LedgerDtos.WalletDetailResponse deleteTransaction(Long walletId, Long txId) {
        Long accountId = CurrentAccount.id();
        LedgerWallet initial = walletRepository.findById(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(initial.getBookId());

        LedgerWalletTransaction tx = txRepository.findById(txId)
                .orElseThrow(() -> new AccessException(404, "荷包明细记录不存在"));
        if (!Objects.equals(tx.getWalletId(), walletId)) {
            throw new AccessException(404, "荷包明细记录不存在");
        }
        if (LedgerWalletTransaction.TX_ENTRY_EXPENSE.equals(tx.getTxType())) {
            throw new IllegalArgumentException("记账支取记录请前往记账簿编辑或删除对应流水，余额会自动退回");
        }
        if (!access.isOwner() && !Objects.equals(tx.getAccountId(), accountId)) {
            throw new AccessException(403, "仅操作人本人或账本创建者可删除该笔记录");
        }
        if (LedgerWalletTransaction.SOURCE_MONTHLY_SURPLUS.equals(tx.getSourceType())) {
            bookService.lockBook(initial.getBookId());
        }
        LedgerWallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));

        if (tx.isInflow()) {
            BigDecimal afterDelete = LedgerSupport.scale(wallet.getBalance()).subtract(LedgerSupport.scale(tx.getAmount()));
            if (afterDelete.signum() < 0) {
                throw new IllegalArgumentException("该笔存入资金已有部分支取，删除后余额将为负，请先处理相关支取记录");
            }
        }
        int y = tx.getYear();
        int m = tx.getMonth();
        txRepository.delete(tx);
        txRepository.flush();
        recomputeWalletBalanceAndSnapshots(wallet);
        return getWalletDetail(wallet.getId(), y, m, "MONTH", null, null);
    }

    @Transactional
    public LedgerDtos.WalletDetailResponse getWalletDetail(
            Long walletId, Integer year, Integer month, String scope, Long memberId, String txType) {
        Long accountId = CurrentAccount.id();
        LedgerWallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(wallet.getBookId());
        LedgerBook book = access.book();

        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int targetYear = year != null ? year : today.getYear();
        int targetMonth = month != null ? month : today.getMonthValue();
        LedgerSupport.validateYearMonth(targetYear, targetMonth);
        String normalizedScope = "ALL".equalsIgnoreCase(scope) ? "ALL" : "MONTH";

        List<LedgerWalletTransaction> allTxs = txRepository.findByWalletIdOrderByTxDateDescIdDesc(wallet.getId());
        BigDecimal totalDeposited = BigDecimal.ZERO;
        BigDecimal totalWithdrawn = BigDecimal.ZERO;
        for (LedgerWalletTransaction tx : allTxs) {
            BigDecimal amt = LedgerSupport.scale(tx.getAmount());
            if (tx.isInflow()) {
                totalDeposited = totalDeposited.add(amt);
            } else {
                totalWithdrawn = totalWithdrawn.add(amt);
            }
        }

        List<LedgerWalletTransaction> periodTxs = "ALL".equals(normalizedScope)
                ? allTxs
                : allTxs.stream()
                .filter(tx -> Objects.equals(tx.getYear(), targetYear) && Objects.equals(tx.getMonth(), targetMonth))
                .toList();

        BigDecimal periodDeposited = BigDecimal.ZERO;
        BigDecimal periodWithdrawn = BigDecimal.ZERO;

        // 统计周期内成员存入/支取情况（共享账本优先展示所有成员，方便看清当月谁存了多少钱）
        Map<Long, BigDecimal[]> memberBuckets = new LinkedHashMap<>();
        if (!book.isPersonal()) {
            memberBuckets.put(book.getOwnerId(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            for (LedgerBookMember m : bookService.findBookMembers(book.getId())) {
                memberBuckets.putIfAbsent(m.getAccountId(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            }
        }
        Set<Long> accountIds = new LinkedHashSet<>(memberBuckets.keySet());
        for (LedgerWalletTransaction tx : periodTxs) {
            BigDecimal amt = LedgerSupport.scale(tx.getAmount());
            accountIds.add(tx.getAccountId());
            BigDecimal[] b = memberBuckets.computeIfAbsent(tx.getAccountId(),
                    k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            if (tx.isInflow()) {
                periodDeposited = periodDeposited.add(amt);
                b[0] = b[0].add(amt);
                b[1] = b[1].add(BigDecimal.ONE);
            } else {
                periodWithdrawn = periodWithdrawn.add(amt);
                b[2] = b[2].add(amt);
            }
        }

        Map<Long, String> names = bookService.resolveAccountNames(accountIds);
        List<LedgerDtos.WalletMemberDepositStat> memberDeposits = memberBuckets.entrySet().stream()
                .map(e -> new LedgerDtos.WalletMemberDepositStat(
                        e.getKey(),
                        names.getOrDefault(e.getKey(), "微信用户"),
                        LedgerSupport.scale(e.getValue()[0]),
                        e.getValue()[1].intValue(),
                        LedgerSupport.scale(e.getValue()[2])
                ))
                .sorted(Comparator
                        .comparing(LedgerDtos.WalletMemberDepositStat::depositedAmount, Comparator.reverseOrder())
                        .thenComparing(LedgerDtos.WalletMemberDepositStat::withdrawnAmount, Comparator.reverseOrder()))
                .toList();

        String normalizedTxType = txType == null ? "" : txType.trim().toUpperCase();
        List<LedgerDtos.WalletTransactionView> txViews = periodTxs.stream()
                .filter(tx -> memberId == null || Objects.equals(tx.getAccountId(), memberId))
                .filter(tx -> normalizedTxType.isEmpty() || normalizedTxType.equals(tx.getTxType()))
                .map(tx -> new LedgerDtos.WalletTransactionView(
                        tx.getId(),
                        tx.getWalletId(),
                        tx.getAccountId(),
                        names.getOrDefault(tx.getAccountId(), "微信用户"),
                        tx.getTxType(),
                        tx.getSourceType(),
                        LedgerSupport.scale(tx.getAmount()),
                        LedgerSupport.scale(tx.getBalanceAfter()),
                        tx.getTxDate(),
                        tx.getSourceYear(),
                        tx.getSourceMonth(),
                        tx.getLinkedEntryId(),
                        tx.getTitle(),
                        tx.getNote(),
                        !LedgerWalletTransaction.TX_ENTRY_EXPENSE.equals(tx.getTxType())
                                && (access.isOwner() || Objects.equals(tx.getAccountId(), accountId))
                ))
                .toList();

        return new LedgerDtos.WalletDetailResponse(
                toSummary(wallet, totalDeposited, totalWithdrawn),
                book.getName(),
                book.isPersonal(),
                access.isOwner() || Objects.equals(wallet.getCreatedBy(), accountId),
                normalizedScope,
                targetYear,
                targetMonth,
                LedgerSupport.scale(periodDeposited),
                LedgerSupport.scale(periodWithdrawn),
                LedgerSupport.scale(periodDeposited.subtract(periodWithdrawn)),
                memberDeposits,
                txViews
        );
    }

    // ==================== 与记账流水的原子联动钩子 ====================

    /**
     * 批量记账入库前前置加锁校验：提前校验荷包归属、归档状态及整批累计余额是否充足，避免先落库再报错产生脏记录。
     */
    public void validateWalletsForBatchCreate(Long bookId, List<LedgerEntry> entries, List<LedgerDtos.EntryRequest> requests) {
        if (entries == null || requests == null || entries.isEmpty()) return;
        Map<Long, BigDecimal> requiredByWallet = new TreeMap<>();
        for (int i = 0; i < entries.size() && i < requests.size(); i++) {
            LedgerEntry entry = entries.get(i);
            LedgerDtos.EntryRequest req = requests.get(i);
            if (req.getWalletId() == null || LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                continue;
            }
            requiredByWallet.merge(req.getWalletId(), LedgerSupport.scale(entry.getAmount()), BigDecimal::add);
        }
        if (requiredByWallet.isEmpty()) return;
        for (Map.Entry<Long, BigDecimal> item : requiredByWallet.entrySet()) {
            LedgerWallet wallet = walletRepository.findByIdForUpdate(item.getKey())
                    .orElseThrow(() -> new IllegalArgumentException("所选攒钱荷包不存在"));
            if (!Objects.equals(wallet.getBookId(), bookId)) {
                throw new IllegalArgumentException("所选荷包不属于当前记账本");
            }
            if (wallet.isArchived()) {
                throw new IllegalArgumentException("荷包「" + wallet.getName() + "」已归档，无法支取");
            }
            BigDecimal avail = LedgerSupport.scale(wallet.getBalance());
            BigDecimal needed = LedgerSupport.scale(item.getValue());
            if (needed.compareTo(avail) > 0) {
                throw new IllegalArgumentException(
                        "荷包「" + wallet.getName() + "」余额不足（当前可用 ¥" + avail.toPlainString()
                                + "，本次支出 ¥" + needed.toPlainString() + "）");
            }
        }
    }

    /**
     * 新建记账流水后同步扣减指定荷包余额（必须在调用方事务内执行）。
     */
    public void syncWalletForNewEntry(LedgerEntry savedEntry, Long requestedWalletId, Long operatorAccountId) {
        if (savedEntry == null || requestedWalletId == null) return;
        if (LedgerCategoryCatalog.TYPE_INCOME.equals(savedEntry.getType())) {
            savedEntry.setWalletId(null);
            savedEntry.setWalletName(null);
            return;
        }
        LedgerWallet wallet = walletRepository.findByIdForUpdate(requestedWalletId)
                .orElseThrow(() -> new IllegalArgumentException("所选攒钱荷包不存在"));
        if (!Objects.equals(wallet.getBookId(), savedEntry.getBookId())) {
            throw new IllegalArgumentException("所选荷包不属于当前记账本");
        }
        if (wallet.isArchived()) {
            throw new IllegalArgumentException("荷包「" + wallet.getName() + "」已归档，无法支取");
        }
        BigDecimal amt = LedgerSupport.scale(savedEntry.getAmount());
        BigDecimal avail = LedgerSupport.scale(wallet.getBalance());
        if (amt.compareTo(avail) > 0) {
            throw new IllegalArgumentException(
                    "荷包「" + wallet.getName() + "」余额不足（当前可用 ¥" + avail.toPlainString()
                            + "，本次支出 ¥" + amt.toPlainString() + "）");
        }

        LedgerWalletTransaction tx = new LedgerWalletTransaction();
        tx.setWalletId(wallet.getId());
        tx.setBookId(savedEntry.getBookId());
        tx.setAccountId(operatorAccountId != null ? operatorAccountId : savedEntry.getAccountId());
        tx.setTxType(LedgerWalletTransaction.TX_ENTRY_EXPENSE);
        tx.setSourceType(LedgerWalletTransaction.SOURCE_LEDGER_ENTRY);
        tx.setAmount(amt);
        tx.setTxDate(savedEntry.getEntryDate());
        tx.setYear(savedEntry.getYear());
        tx.setMonth(savedEntry.getMonth());
        tx.setLinkedEntryId(savedEntry.getId());
        tx.setTitle(LedgerSupport.trimToMax(savedEntry.getTitle(), 100));
        tx.setNote(LedgerSupport.trimToMax(savedEntry.getNote(), 300));
        txRepository.save(tx);

        recomputeWalletBalanceAndSnapshots(wallet);
        savedEntry.setWalletId(wallet.getId());
        savedEntry.setWalletName(wallet.getName());
    }

    /**
     * 编辑记账流水后同步调整荷包扣款（支持改金额、改日期/标题、切换荷包、取消荷包支取退回余额）。
     */
    public void syncWalletForUpdatedEntry(LedgerEntry entry, Long oldWalletId, Long requestedWalletId, Long operatorAccountId) {
        Long newWalletId = LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType()) ? null : requestedWalletId;
        if (oldWalletId == null && newWalletId == null) {
            entry.setWalletId(null);
            entry.setWalletName(null);
            return;
        }
        if (oldWalletId != null && newWalletId == null) {
            unlinkEntryWallet(entry);
            return;
        }
        if (oldWalletId == null) {
            syncWalletForNewEntry(entry, newWalletId, operatorAccountId);
            return;
        }
        if (Objects.equals(oldWalletId, newWalletId)) {
            LedgerWallet wallet = walletRepository.findByIdForUpdate(oldWalletId)
                    .orElseThrow(() -> new IllegalArgumentException("原关联攒钱荷包不存在"));
            Optional<LedgerWalletTransaction> existingOpt = txRepository.findByLinkedEntryId(entry.getId());
            if (existingOpt.isEmpty()) {
                syncWalletForNewEntry(entry, newWalletId, operatorAccountId);
                return;
            }
            LedgerWalletTransaction tx = existingOpt.get();
            BigDecimal oldTxAmt = LedgerSupport.scale(tx.getAmount());
            BigDecimal newAmt = LedgerSupport.scale(entry.getAmount());
            BigDecimal delta = newAmt.subtract(oldTxAmt);
            BigDecimal avail = LedgerSupport.scale(wallet.getBalance());
            if (delta.signum() > 0 && delta.compareTo(avail) > 0) {
                throw new IllegalArgumentException(
                        "荷包「" + wallet.getName() + "」余额不足（当前可用 ¥" + avail.toPlainString()
                                + "，本次需追加扣款 ¥" + delta.toPlainString() + "）");
            }
            tx.setAmount(newAmt);
            tx.setTxDate(entry.getEntryDate());
            tx.setYear(entry.getYear());
            tx.setMonth(entry.getMonth());
            tx.setTitle(LedgerSupport.trimToMax(entry.getTitle(), 100));
            tx.setNote(LedgerSupport.trimToMax(entry.getNote(), 300));
            txRepository.save(tx);
            recomputeWalletBalanceAndSnapshots(wallet);
            entry.setWalletId(wallet.getId());
            entry.setWalletName(wallet.getName());
            return;
        }

        // 切换荷包：按荷包 ID 升序加锁，避免双向切换死锁
        Long first = Math.min(oldWalletId, newWalletId);
        Long second = Math.max(oldWalletId, newWalletId);
        walletRepository.findByIdForUpdate(first);
        walletRepository.findByIdForUpdate(second);

        unlinkEntryWallet(entry);
        txRepository.flush();
        syncWalletForNewEntry(entry, newWalletId, operatorAccountId);
    }

    /**
     * 解绑单条记账流水的荷包支取并自动退回荷包余额。
     */
    public void unlinkEntryWallet(LedgerEntry entry) {
        if (entry == null || entry.getId() == null) return;
        unlinkEntryWallets(List.of(entry));
    }

    /**
     * 批量解绑记账流水的荷包支取并原子退回对应荷包余额（按荷包 ID 升序加锁）。
     */
    public void unlinkEntryWallets(List<LedgerEntry> entries) {
        if (entries == null || entries.isEmpty()) return;
        List<Long> entryIds = entries.stream()
                .map(LedgerEntry::getId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (entryIds.isEmpty()) return;

        List<LedgerWalletTransaction> linkedTxs = txRepository.findByLinkedEntryIdIn(entryIds);
        if (linkedTxs.isEmpty()) {
            for (LedgerEntry e : entries) {
                e.setWalletId(null);
                e.setWalletName(null);
            }
            return;
        }

        List<Long> walletIds = linkedTxs.stream()
                .map(LedgerWalletTransaction::getWalletId)
                .distinct()
                .sorted()
                .toList();
        Map<Long, LedgerWallet> lockedWallets = new LinkedHashMap<>();
        for (Long wid : walletIds) {
            walletRepository.findByIdForUpdate(wid).ifPresent(w -> lockedWallets.put(wid, w));
        }

        txRepository.deleteAll(linkedTxs);
        txRepository.flush();

        for (LedgerWallet wallet : lockedWallets.values()) {
            recomputeWalletBalanceAndSnapshots(wallet);
        }
        for (LedgerEntry e : entries) {
            e.setWalletId(null);
            e.setWalletName(null);
        }
    }

    /**
     * 查询某账本下设置为「不占日常月度预算」的荷包 ID 集合。
     */
    public Set<Long> findBudgetExcludedWalletIds(Long bookId) {
        if (bookId == null) return Set.of();
        return walletRepository.findByBookIdOrderByArchivedAscSortOrderAscIdAsc(bookId).stream()
                .filter(LedgerWallet::isExcludeFromBudget)
                .map(LedgerWallet::getId)
                .collect(Collectors.toSet());
    }

    // ==================== 内部计算与校验辅助 ====================

    private LedgerDtos.WalletSurplusResponse computePersonalMonthSurplus(LedgerBook book, Long accountId, int year, int month) {
        List<LedgerEntry> monthEntries = entryRepository
                .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), year, month);

        BigDecimal myIncome = BigDecimal.ZERO;
        BigDecimal myNonWalletExpense = BigDecimal.ZERO;

        for (LedgerEntry entry : monthEntries) {
            if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                if (Objects.equals(entry.getAccountId(), accountId)) {
                    myIncome = myIncome.add(LedgerSupport.scale(entry.getAmount()));
                }
            } else {
                // 从荷包支取的消费花的是既往储蓄池，不扣减当月个人结余。
                if (entry.isWalletFunded()) {
                    continue;
                }
                BigDecimal share = book.isPersonal()
                        ? LedgerSupport.scale(entry.getAmount())
                        : entry.shareAmountFor(accountId);
                myNonWalletExpense = myNonWalletExpense.add(share);
            }
        }

        BigDecimal rawBalance = LedgerSupport.scale(myIncome.subtract(myNonWalletExpense));
        List<LedgerWalletTransaction> surplusDeposits = txRepository
                .findByBookIdAndAccountIdAndSourceTypeAndSourceYearAndSourceMonth(
                        book.getId(), accountId, LedgerWalletTransaction.SOURCE_MONTHLY_SURPLUS, year, month);
        BigDecimal alreadyTransferred = BigDecimal.ZERO;
        for (LedgerWalletTransaction tx : surplusDeposits) {
            alreadyTransferred = alreadyTransferred.add(LedgerSupport.scale(tx.getAmount()));
        }
        alreadyTransferred = LedgerSupport.scale(alreadyTransferred);

        BigDecimal available = rawBalance.subtract(alreadyTransferred);
        if (available.signum() < 0) {
            available = BigDecimal.ZERO;
        }
        return new LedgerDtos.WalletSurplusResponse(
                book.getId(),
                year,
                month,
                LedgerSupport.scale(myIncome),
                LedgerSupport.scale(myNonWalletExpense),
                rawBalance,
                alreadyTransferred,
                LedgerSupport.scale(available)
        );
    }

    private void recomputeWalletBalanceAndSnapshots(LedgerWallet wallet) {
        List<LedgerWalletTransaction> ordered = txRepository.findByWalletIdOrderByTxDateAscIdAsc(wallet.getId());
        BigDecimal running = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        List<LedgerWalletTransaction> dirty = new ArrayList<>();
        for (LedgerWalletTransaction tx : ordered) {
            BigDecimal amt = LedgerSupport.scale(tx.getAmount());
            running = tx.isInflow() ? running.add(amt) : running.subtract(amt);
            BigDecimal snap = LedgerSupport.scale(running);
            if (tx.getBalanceAfter() == null || tx.getBalanceAfter().compareTo(snap) != 0) {
                tx.setBalanceAfter(snap);
                dirty.add(tx);
            }
        }
        if (running.signum() < 0) {
            throw new IllegalArgumentException("荷包「" + wallet.getName() + "」余额不足，无法完成此操作");
        }
        if (!dirty.isEmpty()) {
            txRepository.saveAll(dirty);
        }
        wallet.setBalance(LedgerSupport.scale(running));
        walletRepository.save(wallet);
    }

    private Map<Long, BigDecimal[]> aggregateTotalsByWallet(List<LedgerWallet> wallets) {
        if (wallets == null || wallets.isEmpty()) return Map.of();
        List<Long> ids = wallets.stream().map(LedgerWallet::getId).toList();
        Map<Long, BigDecimal[]> map = new HashMap<>();
        for (LedgerWalletTransaction tx : txRepository.findByWalletIdIn(ids)) {
            BigDecimal[] pair = map.computeIfAbsent(tx.getWalletId(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            BigDecimal amt = LedgerSupport.scale(tx.getAmount());
            if (tx.isInflow()) {
                pair[0] = pair[0].add(amt);
            } else {
                pair[1] = pair[1].add(amt);
            }
        }
        return map;
    }

    private LedgerDtos.WalletSummary toSummary(LedgerWallet w, BigDecimal totalDeposited, BigDecimal totalWithdrawn) {
        BigDecimal balance = LedgerSupport.scale(w.getBalance());
        BigDecimal target = w.getTargetAmount() != null ? LedgerSupport.scale(w.getTargetAmount()) : null;
        double progress = 0.0;
        if (target != null && target.signum() > 0) {
            progress = balance.multiply(BigDecimal.valueOf(100))
                    .divide(target, 1, RoundingMode.HALF_UP)
                    .doubleValue();
            progress = Math.max(0.0, Math.min(100.0, progress));
        }
        return new LedgerDtos.WalletSummary(
                w.getId(),
                w.getBookId(),
                w.getName(),
                w.getIcon(),
                w.getColor(),
                w.getBackground(),
                w.isEnableBackground(),
                balance,
                target,
                w.getMonthlyPlanAmount() != null ? LedgerSupport.scale(w.getMonthlyPlanAmount()) : null,
                w.isExcludeFromBudget(),
                w.isArchived(),
                LedgerSupport.scale(totalDeposited),
                LedgerSupport.scale(totalWithdrawn),
                progress
        );
    }

    private String normalizeIcon(String icon) {
        if (icon == null || icon.trim().isEmpty()) return "wallet";
        return LedgerSupport.trimToMax(icon.trim(), 32);
    }

    private String normalizeColor(String color) {
        if (color == null || color.trim().isEmpty()) return "pink";
        String c = color.trim().toLowerCase();
        return ALLOWED_COLORS.contains(c) ? c : "pink";
    }

    private String normalizeBackground(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : LedgerSupport.trimToMax(trimmed, 500);
    }

    private String normalizeDepositSource(String sourceType) {
        if (sourceType == null || sourceType.isBlank()) {
            return LedgerWalletTransaction.SOURCE_MONTHLY_SURPLUS;
        }
        String normalized = sourceType.trim().toUpperCase();
        if (LedgerWalletTransaction.SOURCE_DIRECT.equals(normalized)) {
            return LedgerWalletTransaction.SOURCE_DIRECT;
        }
        return LedgerWalletTransaction.SOURCE_MONTHLY_SURPLUS;
    }
}
