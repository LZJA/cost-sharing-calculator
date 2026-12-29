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
import java.time.LocalDateTime;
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
    private static final int MAX_CATEGORIES_PER_WALLET = 30;
    private static final int MAX_WISHES_PER_WALLET = 20;
    private static final Set<String> ALLOWED_COLORS = Set.of("pink", "teal", "amber", "blue", "purple");

    private final LedgerWalletRepository walletRepository;
    private final LedgerWalletTransactionRepository txRepository;
    private final LedgerWalletCategoryRepository categoryRepository;
    private final LedgerWalletWishRepository wishRepository;
    private final LedgerEntryRepository entryRepository;
    private final LedgerCustomCategoryRepository customCategoryRepository;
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

        Map<Long, List<LedgerWalletTransaction>> txsByWallet = loadTxsByWallet(wallets);
        Map<Long, List<LedgerWalletCategory>> categoriesByWallet = loadCategoriesByWallet(wallets);
        Map<Long, List<LedgerWalletWish>> wishesByWallet = loadWishesByWallet(wallets);
        BigDecimal totalBalance = BigDecimal.ZERO;
        int activeCount = 0;
        List<LedgerDtos.WalletSummary> views = new ArrayList<>();
        for (LedgerWallet w : wallets) {
            if (!w.isArchived()) {
                totalBalance = totalBalance.add(LedgerSupport.scale(w.getBalance()));
                activeCount++;
            }
            List<LedgerWalletTransaction> wTxs = txsByWallet.getOrDefault(w.getId(), List.of());
            BigDecimal[] totals = computeTotals(wTxs);
            List<LedgerWalletCategory> cats = categoriesByWallet.getOrDefault(w.getId(), List.of());
            List<LedgerWalletWish> wishes = wishesByWallet.getOrDefault(w.getId(), List.of());
            views.add(toSummary(w, totals[0], totals[1], cats, wishes, wTxs));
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
        List<LedgerWalletTransaction> wTxs = txRepository.findByWalletIdOrderByTxDateDescIdDesc(saved.getId());
        BigDecimal[] totals = computeTotals(wTxs);
        return toSummary(
                saved,
                totals[0],
                totals[1],
                categoryRepository.findByWalletIdOrderBySortOrderAscIdAsc(saved.getId()),
                wishRepository.findByWalletIdOrderByAchievedAscSortOrderAscIdAsc(saved.getId()),
                wTxs
        );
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
        wishRepository.deleteByWalletId(wallet.getId());
        categoryRepository.deleteByWalletId(wallet.getId());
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

        LedgerWalletCategory walletCategory = resolveWalletCategory(wallet.getId(), req.getWalletCategoryId());
        LedgerWalletWish targetWish = resolveActiveWishForDeposit(wallet.getId(), req.getWishId());
        BigDecimal effectiveWishAmt = null;
        if (targetWish != null) {
            List<LedgerWalletTransaction> existingTxs = txRepository.findByWalletIdOrderByTxDateDescIdDesc(wallet.getId());
            WishAccounting acc = computeWishAccounting(targetWish, existingTxs);
            BigDecimal remainingNeeded = LedgerSupport.scale(targetWish.getTargetAmount()).subtract(acc.funded());
            if (remainingNeeded.signum() <= 0) {
                throw new IllegalArgumentException(
                        "心愿「" + targetWish.getTitle() + "」已攒满 100%，请直接去圆梦或存入荷包自由余额");
            }
            // 超额存入自动精准填满心愿，多出部分自动进入荷包自由余额
            effectiveWishAmt = LedgerSupport.scale(amount.min(remainingNeeded));
        }

        String defaultTitle = LedgerWalletTransaction.SOURCE_MONTHLY_SURPLUS.equals(sourceType)
                ? sourceYear + "年" + sourceMonth + "月结余转入"
                : (targetWish != null ? "攒入「" + targetWish.getTitle() + "」" : "存入" + wallet.getName());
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
        tx.setWalletCategoryId(walletCategory != null ? walletCategory.getId() : null);
        tx.setWalletCategoryName(walletCategory != null ? walletCategory.getName() : null);
        tx.setWishId(targetWish != null ? targetWish.getId() : null);
        tx.setWishTitle(targetWish != null ? targetWish.getTitle() : null);
        tx.setWishAmount(effectiveWishAmt);
        tx.setTitle(title);
        tx.setNote(LedgerSupport.trimToMax(req.getNote(), 300));
        txRepository.save(tx);

        recomputeWalletBalanceAndSnapshots(wallet);
        log.info("荷包存入成功: walletId={}, accountId={}, sourceType={}, amount={}, wishId={}, wishAmount={}, newBalance={}",
                wallet.getId(), accountId, sourceType, amount,
                targetWish != null ? targetWish.getId() : null, effectiveWishAmt, wallet.getBalance());
        return getWalletDetail(wallet.getId(), txDate.getYear(), txDate.getMonthValue(), "MONTH", null, null, null);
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

        LedgerWalletCategory walletCategory = resolveWalletCategory(wallet.getId(), req.getWalletCategoryId());

        OutflowWishPlan plan = planOutflowWishAttribution(
                wallet,
                amount,
                req.getWishId(),
                req.getWishEffect(),
                Boolean.TRUE.equals(req.getAllowBorrowFromWishes()),
                null
        );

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
        tx.setWalletCategoryId(walletCategory != null ? walletCategory.getId() : null);
        tx.setWalletCategoryName(walletCategory != null ? walletCategory.getName() : null);
        tx.setWishId(plan.wishId());
        tx.setWishTitle(plan.wishTitle());
        tx.setWishAmount(plan.wishAmount());
        tx.setWishEffect(plan.wishEffect());
        tx.setTitle(title);
        tx.setNote(LedgerSupport.trimToMax(req.getNote(), 300));
        txRepository.save(tx);

        applyOverflowBorrowReductions(plan.extraBorrowReductions());
        recomputeWalletBalanceAndSnapshots(wallet);
        return getWalletDetail(wallet.getId(), txDate.getYear(), txDate.getMonthValue(), "MONTH", null, null, null);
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
            if (tx.getWishId() != null) {
                LedgerWalletWish linkedWish = wishRepository.findByIdAndWalletId(tx.getWishId(), wallet.getId()).orElse(null);
                if (linkedWish != null && !linkedWish.isAchieved()) {
                    List<LedgerWalletTransaction> remainingTxs = txRepository.findByWalletIdOrderByTxDateDescIdDesc(wallet.getId())
                            .stream().filter(t -> !Objects.equals(t.getId(), tx.getId())).toList();
                    WishAccounting afterAcc = computeWishAccounting(linkedWish, remainingTxs);
                    if (afterAcc.spentFromEnvelope().signum() > 0
                            && afterAcc.rawFunded().compareTo(afterAcc.spentFromEnvelope()) < 0) {
                        throw new IllegalArgumentException(
                                "心愿「" + linkedWish.getTitle() + "」已有 ¥" + afterAcc.spentFromEnvelope().toPlainString()
                                        + " 专款被消费，删除此存入会导致心愿专款为负");
                    }
                }
            }
        }
        int y = tx.getYear();
        int m = tx.getMonth();
        Long linkedWishId = tx.isInflow() ? tx.getWishId() : null;
        txRepository.delete(tx);
        txRepository.flush();
        recomputeWalletBalanceAndSnapshots(wallet);
        if (linkedWishId != null) {
            wishRepository.findByIdAndWalletId(linkedWishId, wallet.getId()).ifPresent(w -> {
                List<LedgerWalletTransaction> afterTxs = txRepository.findByWalletIdOrderByTxDateDescIdDesc(wallet.getId());
                WishAccounting afterAcc = computeWishAccounting(w, afterTxs);
                if (afterAcc.rawFunded().signum() < 0) {
                    BigDecimal fixedAlloc = LedgerSupport.scale(
                            (w.getAllocatedAmount() != null ? w.getAllocatedAmount() : BigDecimal.ZERO)
                                    .subtract(afterAcc.rawFunded()));
                    w.setAllocatedAmount(fixedAlloc);
                    wishRepository.save(w);
                }
            });
        }
        return getWalletDetail(wallet.getId(), y, m, "MONTH", null, null, null);
    }

    // ==================== 荷包自定义分类 CRUD 与流水归类 ====================

    @Transactional
    public LedgerDtos.WalletCategoryBrief createWalletCategory(Long walletId, LedgerDtos.WalletCategoryRequest req) {
        Long accountId = CurrentAccount.id();
        LedgerWallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        bookService.resolveAccessibleBook(wallet.getBookId());

        List<LedgerWalletCategory> existing = categoryRepository.findByWalletIdOrderBySortOrderAscIdAsc(wallet.getId());
        if (existing.size() >= MAX_CATEGORIES_PER_WALLET) {
            throw new IllegalArgumentException("单个荷包最多创建 " + MAX_CATEGORIES_PER_WALLET + " 个分类");
        }
        String name = req.getName() == null ? "" : req.getName().trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("请填写分类名称");
        }
        String finalName = LedgerSupport.trimToMax(name, 40);
        boolean dup = existing.stream().anyMatch(c -> c.getName().equalsIgnoreCase(finalName));
        if (dup) {
            throw new IllegalArgumentException("当前荷包已存在同名分类「" + finalName + "」");
        }

        LedgerWalletCategory cat = new LedgerWalletCategory();
        cat.setWalletId(wallet.getId());
        cat.setBookId(wallet.getBookId());
        cat.setName(finalName);
        cat.setIcon(normalizeCategoryIcon(req.getIcon()));
        cat.setColor(normalizeColor(req.getColor() != null ? req.getColor() : wallet.getColor()));
        cat.setSortOrder(existing.size());
        cat.setCreatedBy(accountId);

        LedgerWalletCategory saved = categoryRepository.save(cat);
        return toCategoryBrief(saved);
    }

    @Transactional
    public LedgerDtos.WalletCategoryBrief updateWalletCategory(
            Long walletId, Long categoryId, LedgerDtos.WalletCategoryRequest req) {
        LedgerWallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        bookService.resolveAccessibleBook(wallet.getBookId());

        LedgerWalletCategory cat = categoryRepository.findByIdAndWalletId(categoryId, wallet.getId())
                .orElseThrow(() -> new AccessException(404, "荷包分类不存在"));

        String name = req.getName() == null ? "" : req.getName().trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("分类名称不能为空");
        }
        String finalName = LedgerSupport.trimToMax(name, 40);
        boolean dup = categoryRepository.findByWalletIdOrderBySortOrderAscIdAsc(wallet.getId()).stream()
                .anyMatch(c -> !Objects.equals(c.getId(), cat.getId()) && c.getName().equalsIgnoreCase(finalName));
        if (dup) {
            throw new IllegalArgumentException("当前荷包已存在同名分类「" + finalName + "」");
        }

        boolean nameChanged = !Objects.equals(cat.getName(), finalName);
        cat.setName(finalName);
        if (req.getIcon() != null) {
            cat.setIcon(normalizeCategoryIcon(req.getIcon()));
        }
        if (req.getColor() != null) {
            cat.setColor(normalizeColor(req.getColor()));
        }
        LedgerWalletCategory saved = categoryRepository.save(cat);

        if (nameChanged) {
            List<LedgerWalletTransaction> affectedTxs = txRepository.findByWalletIdAndWalletCategoryId(wallet.getId(), saved.getId());
            if (!affectedTxs.isEmpty()) {
                for (LedgerWalletTransaction tx : affectedTxs) {
                    tx.setWalletCategoryName(saved.getName());
                }
                txRepository.saveAll(affectedTxs);
            }
            List<LedgerEntry> affectedEntries = entryRepository.findByWalletIdAndWalletCategoryId(wallet.getId(), saved.getId());
            if (!affectedEntries.isEmpty()) {
                for (LedgerEntry entry : affectedEntries) {
                    entry.setWalletCategoryName(saved.getName());
                }
                entryRepository.saveAll(affectedEntries);
            }
        }
        return toCategoryBrief(saved);
    }

    @Transactional
    public void deleteWalletCategory(Long walletId, Long categoryId) {
        LedgerWallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        bookService.resolveAccessibleBook(wallet.getBookId());

        LedgerWalletCategory cat = categoryRepository.findByIdAndWalletId(categoryId, wallet.getId())
                .orElseThrow(() -> new AccessException(404, "荷包分类不存在"));

        List<LedgerWalletTransaction> affectedTxs = txRepository.findByWalletIdAndWalletCategoryId(wallet.getId(), cat.getId());
        if (!affectedTxs.isEmpty()) {
            for (LedgerWalletTransaction tx : affectedTxs) {
                tx.setWalletCategoryId(null);
                tx.setWalletCategoryName(null);
            }
            txRepository.saveAll(affectedTxs);
        }
        List<LedgerEntry> affectedEntries = entryRepository.findByWalletIdAndWalletCategoryId(wallet.getId(), cat.getId());
        if (!affectedEntries.isEmpty()) {
            for (LedgerEntry entry : affectedEntries) {
                entry.setWalletCategoryId(null);
                entry.setWalletCategoryName(null);
            }
            entryRepository.saveAll(affectedEntries);
        }
        List<LedgerWalletWish> linkedWishes = wishRepository.findByWalletIdAndCategoryId(wallet.getId(), cat.getId());
        if (!linkedWishes.isEmpty()) {
            for (LedgerWalletWish w : linkedWishes) {
                w.setCategoryId(null);
            }
            wishRepository.saveAll(linkedWishes);
        }
        categoryRepository.delete(cat);
    }

    @Transactional
    public LedgerDtos.WalletTransactionView updateTransactionCategory(
            Long walletId, Long txId, LedgerDtos.UpdateWalletTxCategoryRequest req) {
        Long accountId = CurrentAccount.id();
        LedgerWallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(wallet.getBookId());

        LedgerWalletTransaction tx = txRepository.findById(txId)
                .orElseThrow(() -> new AccessException(404, "荷包明细记录不存在"));
        if (!Objects.equals(tx.getWalletId(), walletId)) {
            throw new AccessException(404, "荷包明细记录不存在");
        }

        LedgerWalletCategory cat = resolveWalletCategory(wallet.getId(), req != null ? req.getWalletCategoryId() : null);
        tx.setWalletCategoryId(cat != null ? cat.getId() : null);
        tx.setWalletCategoryName(cat != null ? cat.getName() : null);
        LedgerWalletTransaction saved = txRepository.save(tx);

        if (saved.getLinkedEntryId() != null) {
            entryRepository.findById(saved.getLinkedEntryId()).ifPresent(entry -> {
                if (Objects.equals(entry.getWalletId(), wallet.getId())) {
                    entry.setWalletCategoryId(saved.getWalletCategoryId());
                    entry.setWalletCategoryName(saved.getWalletCategoryName());
                    entryRepository.save(entry);
                }
            });
        }

        Map<Long, String> names = bookService.resolveAccountNames(Set.of(saved.getAccountId()));
        return new LedgerDtos.WalletTransactionView(
                saved.getId(),
                saved.getWalletId(),
                saved.getAccountId(),
                names.getOrDefault(saved.getAccountId(), "微信用户"),
                saved.getTxType(),
                saved.getSourceType(),
                LedgerSupport.scale(saved.getAmount()),
                LedgerSupport.scale(saved.getBalanceAfter()),
                saved.getTxDate(),
                saved.getSourceYear(),
                saved.getSourceMonth(),
                saved.getLinkedEntryId(),
                saved.getTitle(),
                saved.getNote(),
                !LedgerWalletTransaction.TX_ENTRY_EXPENSE.equals(saved.getTxType())
                        && (access.isOwner() || Objects.equals(saved.getAccountId(), accountId)),
                saved.getWalletCategoryId(),
                saved.getWalletCategoryName(),
                saved.getWishId(),
                saved.getWishTitle(),
                saved.getWishAmount() != null ? LedgerSupport.scale(saved.getWishAmount()) : null,
                saved.getWishEffect()
        );
    }

    // ==================== 荷包攒钱心愿单（进度点亮墙） CRUD ====================

    @Transactional
    public LedgerDtos.WalletWishView createWalletWish(Long walletId, LedgerDtos.CreateWalletWishRequest req) {
        Long accountId = CurrentAccount.id();
        LedgerWallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        bookService.resolveAccessibleBook(wallet.getBookId());

        List<LedgerWalletWish> existing = wishRepository.findByWalletIdOrderByAchievedAscSortOrderAscIdAsc(wallet.getId());
        if (existing.size() >= MAX_WISHES_PER_WALLET) {
            throw new IllegalArgumentException("单个荷包最多设置 " + MAX_WISHES_PER_WALLET + " 个攒钱心愿");
        }
        String title = req.getTitle() == null ? "" : req.getTitle().trim();
        if (title.isEmpty()) {
            throw new IllegalArgumentException("请填写心愿名称");
        }
        BigDecimal target = LedgerSupport.scale(req.getTargetAmount());
        if (target.signum() <= 0) {
            throw new IllegalArgumentException("心愿目标金额必须大于 0");
        }
        LedgerWalletCategory linkedCat = resolveWalletCategory(wallet.getId(), req.getCategoryId());
        int nextSortOrder = existing.stream()
                .filter(w -> !w.isAchieved())
                .mapToInt(LedgerWalletWish::getSortOrder)
                .max()
                .orElse(-1) + 1;

        LedgerWalletWish wish = new LedgerWalletWish();
        wish.setWalletId(wallet.getId());
        wish.setBookId(wallet.getBookId());
        wish.setTitle(LedgerSupport.trimToMax(title, 60));
        wish.setIcon(normalizeWishIcon(req.getIcon()));
        wish.setBackground(normalizeBackground(req.getBackground()));
        wish.setTargetAmount(target);
        wish.setNote(LedgerSupport.trimToMax(req.getNote(), 200));
        wish.setCategoryId(linkedCat != null ? linkedCat.getId() : null);
        wish.setAchieved(false);
        wish.setSortOrder(nextSortOrder);
        wish.setCreatedBy(accountId);

        LedgerWalletWish saved = wishRepository.save(wish);
        List<LedgerDtos.WalletWishView> views = computeWishViews(wallet);
        return views.stream()
                .filter(v -> Objects.equals(v.id(), saved.getId()))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public LedgerDtos.WalletWishView updateWalletWish(Long walletId, Long wishId, LedgerDtos.UpdateWalletWishRequest req) {
        LedgerWallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        bookService.resolveAccessibleBook(wallet.getBookId());

        LedgerWalletWish wish = wishRepository.findByIdAndWalletId(wishId, wallet.getId())
                .orElseThrow(() -> new AccessException(404, "攒钱心愿不存在"));

        if (req.getTitle() != null) {
            String title = req.getTitle().trim();
            if (title.isEmpty()) {
                throw new IllegalArgumentException("心愿名称不能为空");
            }
            String nextTitle = LedgerSupport.trimToMax(title, 60);
            if (!Objects.equals(nextTitle, wish.getTitle())) {
                wish.setTitle(nextTitle);
                List<LedgerWalletTransaction> wishTxs = txRepository.findByWalletIdAndWishId(wallet.getId(), wish.getId());
                if (!wishTxs.isEmpty()) {
                    for (LedgerWalletTransaction tx : wishTxs) {
                        tx.setWishTitle(nextTitle);
                    }
                    txRepository.saveAll(wishTxs);
                }
                List<LedgerEntry> wishEntries = entryRepository.findByWalletIdAndWalletWishId(wallet.getId(), wish.getId());
                if (!wishEntries.isEmpty()) {
                    for (LedgerEntry entry : wishEntries) {
                        entry.setWalletWishTitle(nextTitle);
                    }
                    entryRepository.saveAll(wishEntries);
                }
            }
        }
        if (req.getIcon() != null) {
            wish.setIcon(normalizeWishIcon(req.getIcon()));
        }
        if (Boolean.TRUE.equals(req.getClearBackground())) {
            wish.setBackground(null);
        } else if (req.getBackground() != null) {
            wish.setBackground(normalizeBackground(req.getBackground()));
        }
        if (req.getTargetAmount() != null) {
            BigDecimal target = LedgerSupport.scale(req.getTargetAmount());
            if (target.signum() <= 0) {
                throw new IllegalArgumentException("心愿目标金额必须大于 0");
            }
            wish.setTargetAmount(target);
        }
        if (req.getNote() != null) {
            String trimmed = req.getNote().trim();
            wish.setNote(trimmed.isEmpty() ? null : LedgerSupport.trimToMax(trimmed, 200));
        }
        if (Boolean.TRUE.equals(req.getClearCategory())) {
            wish.setCategoryId(null);
        } else if (req.getCategoryId() != null) {
            LedgerWalletCategory linkedCat = resolveWalletCategory(wallet.getId(), req.getCategoryId());
            wish.setCategoryId(linkedCat != null ? linkedCat.getId() : null);
        }
        if (req.getAchieved() != null && req.getAchieved() != wish.isAchieved()) {
            if (!req.getAchieved()) {
                List<LedgerWalletTransaction> allTxs = txRepository.findByWalletIdOrderByTxDateDescIdDesc(wallet.getId());
                List<LedgerWalletWish> allWishes = wishRepository.findByWalletIdOrderByAchievedAscSortOrderAscIdAsc(wallet.getId());
                BigDecimal freeBal = computeFreeBalance(wallet, allWishes, allTxs);
                WishAccounting acc = computeWishAccounting(wish, allTxs);
                if (acc.wishBalance().compareTo(freeBal) > 0) {
                    throw new IllegalArgumentException(
                            "荷包当前自由余额（¥" + freeBal.toPlainString()
                                    + "）不足以重新锁定该心愿专款（需 ¥" + acc.wishBalance().toPlainString() + "）");
                }
            }
            wish.setAchieved(req.getAchieved());
            wish.setAchievedAt(req.getAchieved() ? LocalDateTime.now(LedgerSupport.CHINA_ZONE) : null);
        }
        if (Boolean.TRUE.equals(req.getPinTop())) {
            int minSort = wishRepository.findByWalletIdOrderByAchievedAscSortOrderAscIdAsc(wallet.getId()).stream()
                    .filter(w -> !w.isAchieved() && !Objects.equals(w.getId(), wish.getId()))
                    .mapToInt(LedgerWalletWish::getSortOrder)
                    .min()
                    .orElse(0);
            wish.setSortOrder(minSort - 1);
        }

        LedgerWalletWish saved = wishRepository.save(wish);
        List<LedgerDtos.WalletWishView> views = computeWishViews(wallet);
        return views.stream()
                .filter(v -> Objects.equals(v.id(), saved.getId()))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public LedgerDtos.WalletWishView allocateWishFromBalance(
            Long walletId, Long wishId, LedgerDtos.AllocateWalletWishRequest req) {
        LedgerWallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        bookService.resolveAccessibleBook(wallet.getBookId());
        if (wallet.isArchived()) {
            throw new IllegalArgumentException("该荷包已归档，请先恢复后再操作");
        }
        LedgerWalletWish wish = wishRepository.findByIdAndWalletId(wishId, wallet.getId())
                .orElseThrow(() -> new AccessException(404, "攒钱心愿不存在"));
        if (wish.isAchieved()) {
            throw new IllegalArgumentException("该心愿已圆梦收藏，无需继续划拨");
        }
        BigDecimal amount = LedgerSupport.scale(req.getAmount());
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("划拨金额必须大于 0");
        }

        List<LedgerWalletTransaction> allTxs = txRepository.findByWalletIdOrderByTxDateDescIdDesc(wallet.getId());
        List<LedgerWalletWish> allWishes = wishRepository.findByWalletIdOrderByAchievedAscSortOrderAscIdAsc(wallet.getId());
        BigDecimal unallocated = computeFreeBalance(wallet, allWishes, allTxs);
        if (amount.compareTo(unallocated) > 0) {
            throw new IllegalArgumentException("超出当前荷包可划拨自由余额（可用 ¥" + unallocated.toPlainString() + "）");
        }
        WishAccounting acc = computeWishAccounting(wish, allTxs);
        BigDecimal remainingNeeded = LedgerSupport.scale(wish.getTargetAmount()).subtract(acc.funded());
        if (remainingNeeded.signum() <= 0) {
            throw new IllegalArgumentException("该心愿已攒满 100%，请直接去圆梦");
        }
        if (amount.compareTo(remainingNeeded) > 0) {
            throw new IllegalArgumentException("该心愿距攒满仅差 ¥" + remainingNeeded.toPlainString() + "，请勿超额划入");
        }

        BigDecimal prevAlloc = wish.getAllocatedAmount() != null ? LedgerSupport.scale(wish.getAllocatedAmount()) : BigDecimal.ZERO;
        wish.setAllocatedAmount(LedgerSupport.scale(prevAlloc.add(amount)));
        wishRepository.save(wish);

        List<LedgerDtos.WalletWishView> views = computeWishViews(wallet);
        return views.stream()
                .filter(v -> Objects.equals(v.id(), wish.getId()))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public LedgerDtos.WalletWishView deallocateWishToBalance(
            Long walletId, Long wishId, LedgerDtos.DeallocateWalletWishRequest req) {
        LedgerWallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        bookService.resolveAccessibleBook(wallet.getBookId());
        if (wallet.isArchived()) {
            throw new IllegalArgumentException("该荷包已归档，请先恢复后再操作");
        }
        LedgerWalletWish wish = wishRepository.findByIdAndWalletId(wishId, wallet.getId())
                .orElseThrow(() -> new AccessException(404, "攒钱心愿不存在"));
        if (wish.isAchieved()) {
            throw new IllegalArgumentException("该心愿已圆梦收藏，无锁定专款可退回");
        }
        BigDecimal amount = LedgerSupport.scale(req.getAmount());
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("退回金额必须大于 0");
        }
        List<LedgerWalletTransaction> allTxs = txRepository.findByWalletIdOrderByTxDateDescIdDesc(wallet.getId());
        WishAccounting acc = computeWishAccounting(wish, allTxs);
        if (amount.compareTo(acc.wishBalance()) > 0) {
            throw new IllegalArgumentException("超出该心愿当前可退回专款（可退回 ¥" + acc.wishBalance().toPlainString() + "）");
        }

        BigDecimal prevAlloc = wish.getAllocatedAmount() != null ? LedgerSupport.scale(wish.getAllocatedAmount()) : BigDecimal.ZERO;
        wish.setAllocatedAmount(LedgerSupport.scale(prevAlloc.subtract(amount)));
        wishRepository.save(wish);

        List<LedgerDtos.WalletWishView> views = computeWishViews(wallet);
        return views.stream()
                .filter(v -> Objects.equals(v.id(), wish.getId()))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public LedgerDtos.WalletWishView fulfillWalletWish(
            Long walletId, Long wishId, LedgerDtos.FulfillWalletWishRequest req) {
        Long accountId = CurrentAccount.id();
        LedgerWallet wallet = walletRepository.findByIdForUpdate(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        bookService.resolveAccessibleBook(wallet.getBookId());
        if (wallet.isArchived()) {
            throw new IllegalArgumentException("该荷包已归档，请先恢复后再操作");
        }
        LedgerWalletWish wish = wishRepository.findByIdAndWalletId(wishId, wallet.getId())
                .orElseThrow(() -> new AccessException(404, "攒钱心愿不存在"));
        if (wish.isAchieved()) {
            throw new IllegalArgumentException("该心愿已完成圆梦");
        }

        String mode = req != null && req.getMode() != null ? req.getMode().trim().toUpperCase() : "EXPENSE";
        BigDecimal actualAmount = (req != null && req.getActualAmount() != null)
                ? LedgerSupport.scale(req.getActualAmount())
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        if ("EXPENSE".equals(mode) && actualAmount.signum() > 0) {
            BigDecimal currentBalance = LedgerSupport.scale(wallet.getBalance());
            if (actualAmount.compareTo(currentBalance) > 0) {
                throw new IllegalArgumentException(
                        "荷包余额不足（当前总余额 ¥" + currentBalance.toPlainString()
                                + "，本次圆梦花费 ¥" + actualAmount.toPlainString() + "）");
            }
            LocalDate txDate = (req.getTxDate() != null) ? req.getTxDate() : LocalDate.now(LedgerSupport.CHINA_ZONE);
            Long resolvedCatId = Boolean.TRUE.equals(req.getClearWalletCategory())
                    ? null
                    : (req.getWalletCategoryId() != null ? req.getWalletCategoryId() : wish.getCategoryId());
            LedgerWalletCategory walletCategory = resolveWalletCategory(wallet.getId(), resolvedCatId);

            OutflowWishPlan plan = planOutflowWishAttribution(
                    wallet,
                    actualAmount,
                    wish.getId(),
                    LedgerWalletTransaction.WISH_EFFECT_SPEND,
                    Boolean.TRUE.equals(req.getAllowBorrowFromWishes()),
                    null
            );

            String title = (req.getTitle() != null && !req.getTitle().trim().isEmpty())
                    ? LedgerSupport.trimToMax(req.getTitle().trim(), 100)
                    : LedgerSupport.trimToMax("圆梦 · " + wish.getTitle(), 100);
            BigDecimal leftover = plan.wishBalanceBefore().subtract(plan.wishAmount());
            String autoNote = leftover.signum() > 0
                    ? "心愿圆梦消费，结余 ¥" + LedgerSupport.scale(leftover).toPlainString() + " 已退回荷包自由余额"
                    : "心愿圆梦消费";
            String finalNote = (req.getNote() != null && !req.getNote().trim().isEmpty())
                    ? LedgerSupport.trimToMax(req.getNote().trim(), 300)
                    : autoNote;

            boolean recordLedger = req.getRecordLedgerEntry() == null || Boolean.TRUE.equals(req.getRecordLedgerEntry());
            if (recordLedger) {
                List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(wallet.getBookId());
                LedgerCategoryCatalog.Category cat = LedgerCategoryCatalog.resolve(
                        LedgerCategoryCatalog.TYPE_EXPENSE, req.getCategoryKey(), null, customs);
                LedgerEntry entry = new LedgerEntry();
                entry.setBookId(wallet.getBookId());
                entry.setAccountId(accountId);
                entry.setType(LedgerCategoryCatalog.TYPE_EXPENSE);
                entry.setAmount(actualAmount);
                entry.setCategoryKey(cat.key());
                entry.setCategoryName(cat.name());
                entry.setCategoryEmoji(cat.emoji());
                entry.setTitle(title);
                entry.setNote(finalNote);
                entry.setEntryDate(txDate);
                entry.setYear(txDate.getYear());
                entry.setMonth(txDate.getMonthValue());
                entry.setPaymentMethod("荷包圆梦");
                entry.setSourceType("MANUAL");
                entry.setWalletId(wallet.getId());
                entry.setWalletName(wallet.getName());
                entry.setWalletCategoryId(walletCategory != null ? walletCategory.getId() : null);
                entry.setWalletCategoryName(walletCategory != null ? walletCategory.getName() : null);
                entry.setWalletWishId(wish.getId());
                entry.setWalletWishTitle(wish.getTitle());
                entry.setWalletWishEffect(LedgerWalletTransaction.WISH_EFFECT_SPEND);
                entry.setExcludeFromBudget(wallet.isExcludeFromBudget());
                entry.setExcludeFromSummary(false);
                LedgerEntry savedEntry = entryRepository.save(entry);

                LedgerWalletTransaction tx = new LedgerWalletTransaction();
                tx.setWalletId(wallet.getId());
                tx.setBookId(wallet.getBookId());
                tx.setAccountId(accountId);
                tx.setTxType(LedgerWalletTransaction.TX_ENTRY_EXPENSE);
                tx.setSourceType(LedgerWalletTransaction.SOURCE_WISH_FULFILL);
                tx.setAmount(actualAmount);
                tx.setTxDate(txDate);
                tx.setYear(txDate.getYear());
                tx.setMonth(txDate.getMonthValue());
                tx.setLinkedEntryId(savedEntry.getId());
                tx.setWalletCategoryId(walletCategory != null ? walletCategory.getId() : null);
                tx.setWalletCategoryName(walletCategory != null ? walletCategory.getName() : null);
                tx.setWishId(wish.getId());
                tx.setWishTitle(wish.getTitle());
                tx.setWishAmount(plan.wishAmount());
                tx.setWishEffect(LedgerWalletTransaction.WISH_EFFECT_SPEND);
                tx.setTitle(title);
                tx.setNote(finalNote);
                txRepository.save(tx);
            } else {
                LedgerWalletTransaction tx = new LedgerWalletTransaction();
                tx.setWalletId(wallet.getId());
                tx.setBookId(wallet.getBookId());
                tx.setAccountId(accountId);
                tx.setTxType(LedgerWalletTransaction.TX_MANUAL_OUT);
                tx.setSourceType(LedgerWalletTransaction.SOURCE_WISH_FULFILL);
                tx.setAmount(actualAmount);
                tx.setTxDate(txDate);
                tx.setYear(txDate.getYear());
                tx.setMonth(txDate.getMonthValue());
                tx.setWalletCategoryId(walletCategory != null ? walletCategory.getId() : null);
                tx.setWalletCategoryName(walletCategory != null ? walletCategory.getName() : null);
                tx.setWishId(wish.getId());
                tx.setWishTitle(wish.getTitle());
                tx.setWishAmount(plan.wishAmount());
                tx.setWishEffect(LedgerWalletTransaction.WISH_EFFECT_SPEND);
                tx.setTitle(title);
                tx.setNote(finalNote);
                txRepository.save(tx);
            }

            applyOverflowBorrowReductions(plan.extraBorrowReductions());
            recomputeWalletBalanceAndSnapshots(wallet);
        }

        wish.setAchieved(true);
        wish.setAchievedAt(LocalDateTime.now(LedgerSupport.CHINA_ZONE));
        wishRepository.save(wish);

        List<LedgerDtos.WalletWishView> views = computeWishViews(wallet);
        return views.stream()
                .filter(v -> Objects.equals(v.id(), wish.getId()))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public void deleteWalletWish(Long walletId, Long wishId) {
        LedgerWallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new AccessException(404, "攒钱荷包不存在或无权访问"));
        bookService.resolveAccessibleBook(wallet.getBookId());

        LedgerWalletWish wish = wishRepository.findByIdAndWalletId(wishId, wallet.getId())
                .orElseThrow(() -> new AccessException(404, "攒钱心愿不存在"));
        List<LedgerWalletTransaction> linkedTxs = txRepository.findByWalletIdAndWishId(wallet.getId(), wish.getId());
        if (!linkedTxs.isEmpty()) {
            for (LedgerWalletTransaction tx : linkedTxs) {
                tx.setWishId(null);
                tx.setWishTitle(null);
                tx.setWishAmount(null);
                tx.setWishEffect(null);
            }
            txRepository.saveAll(linkedTxs);
        }
        List<LedgerEntry> linkedEntries = entryRepository.findByWalletIdAndWalletWishId(wallet.getId(), wish.getId());
        if (!linkedEntries.isEmpty()) {
            for (LedgerEntry entry : linkedEntries) {
                entry.setWalletWishId(null);
                entry.setWalletWishTitle(null);
                entry.setWalletWishEffect(null);
            }
            entryRepository.saveAll(linkedEntries);
        }
        wishRepository.delete(wish);
    }

    @Transactional
    public LedgerDtos.BookWishesResponse listBookWishes(Long bookId, Long walletId) {
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();

        List<LedgerWallet> allWallets = walletRepository.findByBookIdOrderByArchivedAscSortOrderAscIdAsc(book.getId());
        if (walletId != null && allWallets.stream().noneMatch(w -> Objects.equals(w.getId(), walletId))) {
            throw new AccessException(404, "指定荷包不存在或不属于当前账本");
        }

        Map<Long, BigDecimal[]> totalsByWallet = aggregateTotalsByWallet(allWallets);
        Map<Long, List<LedgerWalletCategory>> categoriesByWallet = loadCategoriesByWallet(allWallets);
        Map<Long, List<LedgerWalletWish>> wishesByWallet = loadWishesByWallet(allWallets);

        List<Long> walletIds = allWallets.stream().map(LedgerWallet::getId).toList();
        Map<Long, List<LedgerWalletTransaction>> txsByWallet = new HashMap<>();
        if (!walletIds.isEmpty()) {
            for (LedgerWalletTransaction tx : txRepository.findByWalletIdIn(walletIds)) {
                txsByWallet.computeIfAbsent(tx.getWalletId(), k -> new ArrayList<>()).add(tx);
            }
        }

        List<LedgerDtos.WalletSummary> walletSummaries = new ArrayList<>();
        List<LedgerDtos.WalletWishView> inProgress = new ArrayList<>();
        List<Map.Entry<LocalDateTime, LedgerDtos.WalletWishView>> collectedWithTime = new ArrayList<>();

        for (LedgerWallet w : allWallets) {
            List<LedgerWalletCategory> cats = categoriesByWallet.getOrDefault(w.getId(), List.of());
            List<LedgerWalletWish> wWishes = wishesByWallet.getOrDefault(w.getId(), List.of());
            List<LedgerWalletTransaction> wTxs = txsByWallet.getOrDefault(w.getId(), List.of());
            if (!w.isArchived() || !wWishes.isEmpty()) {
                BigDecimal[] totals = totalsByWallet.getOrDefault(w.getId(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                walletSummaries.add(toSummary(w, totals[0], totals[1], cats, wWishes, wTxs));
            }
            if (walletId != null && !Objects.equals(w.getId(), walletId)) {
                continue;
            }
            if (wWishes.isEmpty()) continue;

            Map<Long, LedgerWalletCategory> catMap = cats.stream()
                    .collect(Collectors.toMap(LedgerWalletCategory::getId, c -> c, (a, b) -> a));
            Map<Long, BigDecimal> catSpent = new HashMap<>();
            for (LedgerWalletTransaction tx : wTxs) {
                if (!tx.isInflow() && tx.getWalletCategoryId() != null) {
                    catSpent.merge(tx.getWalletCategoryId(), LedgerSupport.scale(tx.getAmount()), BigDecimal::add);
                }
            }
            Map<Long, LocalDateTime> achievedAtMap = new HashMap<>();
            for (LedgerWalletWish ww : wWishes) {
                if (ww.getAchievedAt() != null) achievedAtMap.put(ww.getId(), ww.getAchievedAt());
            }

            List<LedgerDtos.WalletWishView> views = buildWishViews(w, wWishes, catMap, catSpent, wTxs);
            for (LedgerDtos.WalletWishView view : views) {
                if (view.achieved()) {
                    collectedWithTime.add(Map.entry(
                            achievedAtMap.getOrDefault(view.id(), LocalDateTime.MIN),
                            view
                    ));
                } else {
                    inProgress.add(view);
                }
            }
        }

        collectedWithTime.sort((a, b) -> {
            int cmp = b.getKey().compareTo(a.getKey());
            if (cmp != 0) return cmp;
            return Long.compare(b.getValue().id(), a.getValue().id());
        });
        List<LedgerDtos.WalletWishView> collected = collectedWithTime.stream().map(Map.Entry::getValue).toList();

        return new LedgerDtos.BookWishesResponse(
                book.getId(),
                book.getName(),
                walletSummaries,
                inProgress,
                collected,
                inProgress.size() + collected.size(),
                inProgress.size(),
                collected.size()
        );
    }

    @Transactional
    public LedgerDtos.WalletDetailResponse getWalletDetail(
            Long walletId, Integer year, Integer month, String scope, Long memberId, String txType) {
        return getWalletDetail(walletId, year, month, scope, memberId, txType, null);
    }

    @Transactional
    public LedgerDtos.WalletDetailResponse getWalletDetail(
            Long walletId, Integer year, Integer month, String scope, Long memberId, String txType, Long walletCategoryId) {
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
        List<LedgerWalletCategory> walletCategories = categoryRepository.findByWalletIdOrderBySortOrderAscIdAsc(wallet.getId());
        List<LedgerWalletWish> walletWishes = wishRepository.findByWalletIdOrderByAchievedAscSortOrderAscIdAsc(wallet.getId());

        Map<Long, LedgerWalletCategory> categoryById = walletCategories.stream()
                .collect(Collectors.toMap(LedgerWalletCategory::getId, c -> c, (a, b) -> a, LinkedHashMap::new));

        BigDecimal totalDeposited = BigDecimal.ZERO;
        BigDecimal totalWithdrawn = BigDecimal.ZERO;
        // 分类累计维度统计（跨所有月份，方便直接看「海南旅行」「深圳旅行」整次花了多少钱）
        Map<Long, BigDecimal[]> catAllTimeBuckets = new LinkedHashMap<>();
        for (LedgerWalletCategory c : walletCategories) {
            catAllTimeBuckets.put(c.getId(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
        }
        BigDecimal uncategorizedSpent = BigDecimal.ZERO;

        for (LedgerWalletTransaction tx : allTxs) {
            BigDecimal amt = LedgerSupport.scale(tx.getAmount());
            if (tx.isInflow()) {
                totalDeposited = totalDeposited.add(amt);
                if (tx.getWalletCategoryId() != null && catAllTimeBuckets.containsKey(tx.getWalletCategoryId())) {
                    BigDecimal[] cb = catAllTimeBuckets.get(tx.getWalletCategoryId());
                    cb[1] = cb[1].add(amt);
                    cb[2] = cb[2].add(BigDecimal.ONE);
                }
            } else {
                totalWithdrawn = totalWithdrawn.add(amt);
                if (tx.getWalletCategoryId() != null && catAllTimeBuckets.containsKey(tx.getWalletCategoryId())) {
                    BigDecimal[] cb = catAllTimeBuckets.get(tx.getWalletCategoryId());
                    cb[0] = cb[0].add(amt);
                    cb[2] = cb[2].add(BigDecimal.ONE);
                } else {
                    uncategorizedSpent = uncategorizedSpent.add(amt);
                }
            }
        }

        List<LedgerWalletTransaction> periodTxs = "ALL".equals(normalizedScope)
                ? allTxs
                : allTxs.stream()
                .filter(tx -> Objects.equals(tx.getYear(), targetYear) && Objects.equals(tx.getMonth(), targetMonth))
                .toList();

        BigDecimal periodDeposited = BigDecimal.ZERO;
        BigDecimal periodWithdrawn = BigDecimal.ZERO;
        Map<Long, BigDecimal> catPeriodSpent = new HashMap<>();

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
                if (tx.getWalletCategoryId() != null) {
                    catPeriodSpent.merge(tx.getWalletCategoryId(), amt, BigDecimal::add);
                }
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

        BigDecimal totalSpentDenom = LedgerSupport.scale(totalWithdrawn);
        Map<Long, BigDecimal> catSpentMap = new HashMap<>();
        List<LedgerDtos.WalletCategoryStat> categoryStats = new ArrayList<>();
        for (LedgerWalletCategory c : walletCategories) {
            BigDecimal[] cb = catAllTimeBuckets.getOrDefault(c.getId(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            BigDecimal spent = LedgerSupport.scale(cb[0]);
            BigDecimal periodSpent = LedgerSupport.scale(catPeriodSpent.getOrDefault(c.getId(), BigDecimal.ZERO));
            BigDecimal deposited = LedgerSupport.scale(cb[1]);
            int txCount = cb[2].intValue();
            double pct = totalSpentDenom.signum() > 0
                    ? spent.multiply(BigDecimal.valueOf(100)).divide(totalSpentDenom, 1, RoundingMode.HALF_UP).doubleValue()
                    : 0.0;
            catSpentMap.put(c.getId(), spent);
            categoryStats.add(new LedgerDtos.WalletCategoryStat(
                    c.getId(),
                    c.getName(),
                    c.getIcon(),
                    c.getColor(),
                    spent,
                    periodSpent,
                    deposited,
                    txCount,
                    pct
            ));
        }

        List<LedgerDtos.WalletWishView> wishViews = buildWishViews(wallet, walletWishes, categoryById, catSpentMap, allTxs);
        int litWishCount = (int) wishViews.stream().filter(LedgerDtos.WalletWishView::lit).count();
        int achievedWishCount = (int) wishViews.stream().filter(LedgerDtos.WalletWishView::achieved).count();
        BigDecimal unallocatedBalance = computeFreeBalance(wallet, walletWishes, allTxs);

        Map<Long, String> wishTitleById = walletWishes.stream()
                .collect(Collectors.toMap(LedgerWalletWish::getId, LedgerWalletWish::getTitle, (a, b) -> a));

        String normalizedTxType = txType == null ? "" : txType.trim().toUpperCase();
        List<LedgerDtos.WalletTransactionView> txViews = periodTxs.stream()
                .filter(tx -> memberId == null || Objects.equals(tx.getAccountId(), memberId))
                .filter(tx -> normalizedTxType.isEmpty() || normalizedTxType.equals(tx.getTxType()))
                .filter(tx -> {
                    if (walletCategoryId == null) return true;
                    if (walletCategoryId == 0L) return tx.getWalletCategoryId() == null;
                    return Objects.equals(tx.getWalletCategoryId(), walletCategoryId);
                })
                .map(tx -> {
                    LedgerWalletCategory liveCat = tx.getWalletCategoryId() != null
                            ? categoryById.get(tx.getWalletCategoryId())
                            : null;
                    String catName = liveCat != null ? liveCat.getName() : tx.getWalletCategoryName();
                    String wishTitle = tx.getWishId() != null
                            ? wishTitleById.getOrDefault(tx.getWishId(), tx.getWishTitle())
                            : tx.getWishTitle();
                    return new LedgerDtos.WalletTransactionView(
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
                                    && (access.isOwner() || Objects.equals(tx.getAccountId(), accountId)),
                            tx.getWalletCategoryId(),
                            catName,
                            tx.getWishId(),
                            wishTitle,
                            tx.getWishAmount() != null ? LedgerSupport.scale(tx.getWishAmount()) : null,
                            tx.getWishEffect()
                    );
                })
                .toList();

        return new LedgerDtos.WalletDetailResponse(
                toSummary(wallet, totalDeposited, totalWithdrawn, walletCategories, walletWishes, allTxs),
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
                txViews,
                categoryStats,
                LedgerSupport.scale(uncategorizedSpent),
                wishViews,
                litWishCount,
                achievedWishCount,
                unallocatedBalance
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
        syncWalletForNewEntry(savedEntry, requestedWalletId, null, null, null, null, null, operatorAccountId);
    }

    @Transactional
    public void syncWalletForNewEntry(
            LedgerEntry savedEntry, Long requestedWalletId, Long requestedWalletCategoryId, Long operatorAccountId) {
        syncWalletForNewEntry(savedEntry, requestedWalletId, requestedWalletCategoryId, null, null, null, null, operatorAccountId);
    }

    @Transactional
    public void syncWalletForNewEntry(
            LedgerEntry savedEntry,
            Long requestedWalletId,
            Long requestedWalletCategoryId,
            Long requestedWalletWishId,
            String requestedWalletWishEffect,
            Boolean allowBorrowFromWishes,
            Boolean fulfillWish,
            Long operatorAccountId) {
        if (savedEntry == null || requestedWalletId == null) return;
        if (LedgerCategoryCatalog.TYPE_INCOME.equals(savedEntry.getType())) {
            clearEntryWalletFields(savedEntry);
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
        LedgerWalletCategory walletCategory = resolveWalletCategory(wallet.getId(), requestedWalletCategoryId);
        OutflowWishPlan plan = planOutflowWishAttribution(
                wallet,
                amt,
                requestedWalletWishId,
                requestedWalletWishEffect,
                Boolean.TRUE.equals(allowBorrowFromWishes),
                null
        );

        LedgerWalletTransaction tx = new LedgerWalletTransaction();
        tx.setWalletId(wallet.getId());
        tx.setBookId(savedEntry.getBookId());
        tx.setAccountId(operatorAccountId != null ? operatorAccountId : savedEntry.getAccountId());
        tx.setTxType(LedgerWalletTransaction.TX_ENTRY_EXPENSE);
        tx.setSourceType(Boolean.TRUE.equals(fulfillWish) && plan.wishId() != null
                && LedgerWalletTransaction.WISH_EFFECT_SPEND.equals(plan.wishEffect())
                ? LedgerWalletTransaction.SOURCE_WISH_FULFILL
                : LedgerWalletTransaction.SOURCE_LEDGER_ENTRY);
        tx.setAmount(amt);
        tx.setTxDate(savedEntry.getEntryDate());
        tx.setYear(savedEntry.getYear());
        tx.setMonth(savedEntry.getMonth());
        tx.setLinkedEntryId(savedEntry.getId());
        tx.setWalletCategoryId(walletCategory != null ? walletCategory.getId() : null);
        tx.setWalletCategoryName(walletCategory != null ? walletCategory.getName() : null);
        tx.setWishId(plan.wishId());
        tx.setWishTitle(plan.wishTitle());
        tx.setWishAmount(plan.wishAmount());
        tx.setWishEffect(plan.wishEffect());
        tx.setTitle(LedgerSupport.trimToMax(savedEntry.getTitle(), 100));
        tx.setNote(LedgerSupport.trimToMax(savedEntry.getNote(), 300));
        txRepository.save(tx);

        applyOverflowBorrowReductions(plan.extraBorrowReductions());
        recomputeWalletBalanceAndSnapshots(wallet);

        if (Boolean.TRUE.equals(fulfillWish) && plan.wishId() != null
                && LedgerWalletTransaction.WISH_EFFECT_SPEND.equals(plan.wishEffect())) {
            wishRepository.findByIdAndWalletId(plan.wishId(), wallet.getId()).ifPresent(w -> {
                if (!w.isAchieved()) {
                    w.setAchieved(true);
                    w.setAchievedAt(LocalDateTime.now(LedgerSupport.CHINA_ZONE));
                    wishRepository.save(w);
                }
            });
        }

        savedEntry.setWalletId(wallet.getId());
        savedEntry.setWalletName(wallet.getName());
        savedEntry.setWalletCategoryId(walletCategory != null ? walletCategory.getId() : null);
        savedEntry.setWalletCategoryName(walletCategory != null ? walletCategory.getName() : null);
        savedEntry.setWalletWishId(plan.wishId());
        savedEntry.setWalletWishTitle(plan.wishTitle());
        savedEntry.setWalletWishEffect(plan.wishEffect());
    }

    /**
     * 编辑记账流水后同步调整荷包扣款（支持改金额、改日期/标题、改荷包分类、改心愿归属/挪用、切换荷包、取消荷包支取退回余额）。
     */
    public void syncWalletForUpdatedEntry(LedgerEntry entry, Long oldWalletId, Long requestedWalletId, Long operatorAccountId) {
        syncWalletForUpdatedEntry(entry, oldWalletId, requestedWalletId, null, null, null, null, null, operatorAccountId);
    }

    @Transactional
    public void syncWalletForUpdatedEntry(
            LedgerEntry entry, Long oldWalletId, Long requestedWalletId, Long requestedWalletCategoryId, Long operatorAccountId) {
        syncWalletForUpdatedEntry(entry, oldWalletId, requestedWalletId, requestedWalletCategoryId, null, null, null, null, operatorAccountId);
    }

    @Transactional
    public void syncWalletForUpdatedEntry(
            LedgerEntry entry,
            Long oldWalletId,
            Long requestedWalletId,
            Long requestedWalletCategoryId,
            Long requestedWalletWishId,
            String requestedWalletWishEffect,
            Boolean allowBorrowFromWishes,
            Boolean fulfillWish,
            Long operatorAccountId) {
        Long newWalletId = LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType()) ? null : requestedWalletId;
        if (oldWalletId == null && newWalletId == null) {
            clearEntryWalletFields(entry);
            return;
        }
        if (oldWalletId != null && newWalletId == null) {
            unlinkEntryWallet(entry);
            return;
        }
        if (oldWalletId == null) {
            syncWalletForNewEntry(entry, newWalletId, requestedWalletCategoryId,
                    requestedWalletWishId, requestedWalletWishEffect, allowBorrowFromWishes, fulfillWish, operatorAccountId);
            return;
        }
        if (Objects.equals(oldWalletId, newWalletId)) {
            LedgerWallet wallet = walletRepository.findByIdForUpdate(oldWalletId)
                    .orElseThrow(() -> new IllegalArgumentException("原关联攒钱荷包不存在"));
            Optional<LedgerWalletTransaction> existingOpt = txRepository.findByLinkedEntryId(entry.getId());
            if (existingOpt.isEmpty()) {
                syncWalletForNewEntry(entry, newWalletId, requestedWalletCategoryId,
                        requestedWalletWishId, requestedWalletWishEffect, allowBorrowFromWishes, fulfillWish, operatorAccountId);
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
            LedgerWalletCategory walletCategory = resolveWalletCategory(wallet.getId(), requestedWalletCategoryId);
            OutflowWishPlan plan = planOutflowWishAttribution(
                    wallet,
                    newAmt,
                    requestedWalletWishId,
                    requestedWalletWishEffect,
                    Boolean.TRUE.equals(allowBorrowFromWishes),
                    tx.getId()
            );

            tx.setAmount(newAmt);
            tx.setTxDate(entry.getEntryDate());
            tx.setYear(entry.getYear());
            tx.setMonth(entry.getMonth());
            tx.setWalletCategoryId(walletCategory != null ? walletCategory.getId() : null);
            tx.setWalletCategoryName(walletCategory != null ? walletCategory.getName() : null);
            tx.setWishId(plan.wishId());
            tx.setWishTitle(plan.wishTitle());
            tx.setWishAmount(plan.wishAmount());
            tx.setWishEffect(plan.wishEffect());
            tx.setTitle(LedgerSupport.trimToMax(entry.getTitle(), 100));
            tx.setNote(LedgerSupport.trimToMax(entry.getNote(), 300));
            txRepository.save(tx);

            applyOverflowBorrowReductions(plan.extraBorrowReductions());
            recomputeWalletBalanceAndSnapshots(wallet);

            if (Boolean.TRUE.equals(fulfillWish) && plan.wishId() != null
                    && LedgerWalletTransaction.WISH_EFFECT_SPEND.equals(plan.wishEffect())) {
                wishRepository.findByIdAndWalletId(plan.wishId(), wallet.getId()).ifPresent(w -> {
                    if (!w.isAchieved()) {
                        w.setAchieved(true);
                        w.setAchievedAt(LocalDateTime.now(LedgerSupport.CHINA_ZONE));
                        wishRepository.save(w);
                    }
                });
            }

            entry.setWalletId(wallet.getId());
            entry.setWalletName(wallet.getName());
            entry.setWalletCategoryId(walletCategory != null ? walletCategory.getId() : null);
            entry.setWalletCategoryName(walletCategory != null ? walletCategory.getName() : null);
            entry.setWalletWishId(plan.wishId());
            entry.setWalletWishTitle(plan.wishTitle());
            entry.setWalletWishEffect(plan.wishEffect());
            return;
        }

        // 切换荷包：按荷包 ID 升序加锁，避免双向切换死锁
        Long first = Math.min(oldWalletId, newWalletId);
        Long second = Math.max(oldWalletId, newWalletId);
        walletRepository.findByIdForUpdate(first);
        walletRepository.findByIdForUpdate(second);

        unlinkEntryWallet(entry);
        txRepository.flush();
        syncWalletForNewEntry(entry, newWalletId, requestedWalletCategoryId,
                requestedWalletWishId, requestedWalletWishEffect, allowBorrowFromWishes, fulfillWish, operatorAccountId);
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
                clearEntryWalletFields(e);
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
            clearEntryWalletFields(e);
        }
    }

    private void clearEntryWalletFields(LedgerEntry entry) {
        entry.setWalletId(null);
        entry.setWalletName(null);
        entry.setWalletCategoryId(null);
        entry.setWalletCategoryName(null);
        entry.setWalletWishId(null);
        entry.setWalletWishTitle(null);
        entry.setWalletWishEffect(null);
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

    private record WishAccounting(
            BigDecimal deposited,
            BigDecimal borrowed,
            BigDecimal spentFromEnvelope,
            BigDecimal actualSpent,
            int depositCount,
            int spendCount,
            BigDecimal rawFunded,
            BigDecimal funded,
            BigDecimal wishBalance
    ) {}

    private record OutflowWishPlan(
            Long wishId,
            String wishTitle,
            BigDecimal wishAmount,
            String wishEffect,
            BigDecimal wishBalanceBefore,
            Map<Long, BigDecimal> extraBorrowReductions
    ) {}

    private Map<Long, List<LedgerWalletTransaction>> loadTxsByWallet(List<LedgerWallet> wallets) {
        if (wallets == null || wallets.isEmpty()) return Map.of();
        List<Long> ids = wallets.stream().map(LedgerWallet::getId).toList();
        Map<Long, List<LedgerWalletTransaction>> map = new HashMap<>();
        for (LedgerWalletTransaction tx : txRepository.findByWalletIdIn(ids)) {
            map.computeIfAbsent(tx.getWalletId(), k -> new ArrayList<>()).add(tx);
        }
        return map;
    }

    private BigDecimal[] computeTotals(List<LedgerWalletTransaction> txs) {
        BigDecimal deposited = BigDecimal.ZERO;
        BigDecimal withdrawn = BigDecimal.ZERO;
        if (txs != null) {
            for (LedgerWalletTransaction tx : txs) {
                BigDecimal amt = LedgerSupport.scale(tx.getAmount());
                if (tx.isInflow()) {
                    deposited = deposited.add(amt);
                } else {
                    withdrawn = withdrawn.add(amt);
                }
            }
        }
        return new BigDecimal[]{LedgerSupport.scale(deposited), LedgerSupport.scale(withdrawn)};
    }

    private BigDecimal effectiveWishAmount(LedgerWalletTransaction tx) {
        if (tx == null) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return tx.getWishAmount() != null
                ? LedgerSupport.scale(tx.getWishAmount())
                : LedgerSupport.scale(tx.getAmount());
    }

    private WishAccounting computeWishAccounting(LedgerWalletWish wish, List<LedgerWalletTransaction> txs) {
        BigDecimal deposited = BigDecimal.ZERO;
        BigDecimal borrowed = BigDecimal.ZERO;
        BigDecimal spentFromEnvelope = BigDecimal.ZERO;
        BigDecimal actualSpent = BigDecimal.ZERO;
        int depositCount = 0;
        int spendCount = 0;
        if (txs != null) {
            for (LedgerWalletTransaction tx : txs) {
                if (!Objects.equals(tx.getWishId(), wish.getId())) continue;
                BigDecimal eff = effectiveWishAmount(tx);
                if (tx.isInflow()) {
                    deposited = deposited.add(eff);
                    depositCount++;
                } else if (LedgerWalletTransaction.WISH_EFFECT_BORROW.equalsIgnoreCase(tx.getWishEffect())) {
                    borrowed = borrowed.add(eff);
                } else {
                    spentFromEnvelope = spentFromEnvelope.add(eff);
                    actualSpent = actualSpent.add(LedgerSupport.scale(tx.getAmount()));
                    spendCount++;
                }
            }
        }
        BigDecimal alloc = wish.getAllocatedAmount() != null
                ? LedgerSupport.scale(wish.getAllocatedAmount())
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal rawFunded = LedgerSupport.scale(alloc.add(deposited).subtract(borrowed));
        BigDecimal funded = rawFunded.signum() > 0 ? rawFunded : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal rawBal = funded.subtract(spentFromEnvelope);
        BigDecimal wishBalance = rawBal.signum() > 0 ? LedgerSupport.scale(rawBal) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        return new WishAccounting(
                LedgerSupport.scale(deposited),
                LedgerSupport.scale(borrowed),
                LedgerSupport.scale(spentFromEnvelope),
                LedgerSupport.scale(actualSpent),
                depositCount,
                spendCount,
                rawFunded,
                funded,
                wishBalance
        );
    }

    private BigDecimal computeLockedWishBalance(List<LedgerWalletWish> wishes, List<LedgerWalletTransaction> txs) {
        if (wishes == null || wishes.isEmpty()) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal locked = BigDecimal.ZERO;
        for (LedgerWalletWish w : wishes) {
            if (!w.isAchieved()) {
                locked = locked.add(computeWishAccounting(w, txs).wishBalance());
            }
        }
        return LedgerSupport.scale(locked);
    }

    private BigDecimal computeFreeBalance(
            LedgerWallet wallet, List<LedgerWalletWish> wishes, List<LedgerWalletTransaction> txs) {
        return computeFreeBalanceForAmount(LedgerSupport.scale(wallet.getBalance()), wishes, txs);
    }

    private BigDecimal computeFreeBalanceForAmount(
            BigDecimal balance, List<LedgerWalletWish> wishes, List<LedgerWalletTransaction> txs) {
        BigDecimal bal = LedgerSupport.scale(balance);
        if (bal.signum() <= 0) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal locked = computeLockedWishBalance(wishes, txs);
        BigDecimal free = bal.subtract(locked);
        return free.signum() > 0 ? LedgerSupport.scale(free) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private OutflowWishPlan planOutflowWishAttribution(
            LedgerWallet wallet,
            BigDecimal amount,
            Long requestedWishId,
            String requestedWishEffect,
            boolean allowBorrowFromWishes,
            Long excludeTxId) {
        BigDecimal outflow = LedgerSupport.scale(amount);
        List<LedgerWalletTransaction> allTxs = txRepository.findByWalletIdOrderByTxDateDescIdDesc(wallet.getId());
        LedgerWalletTransaction excludedTx = null;
        List<LedgerWalletTransaction> filteredTxs;
        if (excludeTxId != null) {
            filteredTxs = new ArrayList<>(allTxs.size());
            for (LedgerWalletTransaction t : allTxs) {
                if (Objects.equals(t.getId(), excludeTxId)) {
                    excludedTx = t;
                } else {
                    filteredTxs.add(t);
                }
            }
        } else {
            filteredTxs = allTxs;
        }

        BigDecimal balanceBefore;
        if (excludedTx != null) {
            BigDecimal[] totalsBefore = computeTotals(filteredTxs);
            balanceBefore = LedgerSupport.scale(totalsBefore[0].subtract(totalsBefore[1]));
        } else {
            balanceBefore = LedgerSupport.scale(wallet.getBalance());
        }
        if (outflow.compareTo(balanceBefore) > 0) {
            throw new IllegalArgumentException(
                    "荷包「" + wallet.getName() + "」余额不足（当前可用 ¥" + balanceBefore.toPlainString()
                            + "，本次支出 ¥" + outflow.toPlainString() + "）");
        }

        List<LedgerWalletWish> allWishes = wishRepository.findByWalletIdOrderByAchievedAscSortOrderAscIdAsc(wallet.getId());
        Map<Long, LedgerWalletWish> wishById = allWishes.stream()
                .collect(Collectors.toMap(LedgerWalletWish::getId, w -> w, (a, b) -> a));
        Map<Long, WishAccounting> accByWishId = new LinkedHashMap<>();
        BigDecimal lockedBefore = BigDecimal.ZERO;
        List<LedgerWalletWish> activeWishes = new ArrayList<>();
        for (LedgerWalletWish w : allWishes) {
            WishAccounting acc = computeWishAccounting(w, filteredTxs);
            accByWishId.put(w.getId(), acc);
            if (!w.isAchieved()) {
                activeWishes.add(w);
                lockedBefore = lockedBefore.add(acc.wishBalance());
            }
        }
        lockedBefore = LedgerSupport.scale(lockedBefore);
        BigDecimal freeBefore = balanceBefore.subtract(lockedBefore);
        if (freeBefore.signum() < 0) {
            freeBefore = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        } else {
            freeBefore = LedgerSupport.scale(freeBefore);
        }

        boolean explicitBorrow = LedgerWalletTransaction.WISH_EFFECT_BORROW.equalsIgnoreCase(requestedWishEffect);

        // 场景 1：明确指定为某心愿买单（SPEND，扣心愿专款，不回退心愿攒钱进度）
        if (requestedWishId != null && !explicitBorrow) {
            LedgerWalletWish target = wishById.get(requestedWishId);
            if (target == null) {
                throw new IllegalArgumentException("所选心愿单不存在或不属于当前荷包");
            }
            if (target.isAchieved()) {
                boolean keepingSameAchievedWishOnEdit = excludedTx != null
                        && Objects.equals(excludedTx.getWishId(), target.getId())
                        && !LedgerWalletTransaction.WISH_EFFECT_BORROW.equalsIgnoreCase(excludedTx.getWishEffect());
                if (!keepingSameAchievedWishOnEdit) {
                    throw new IllegalArgumentException("心愿「" + target.getTitle() + "」已圆梦归档，请从荷包自由余额支付");
                }
                if (outflow.compareTo(freeBefore) > 0 && !allowBorrowFromWishes) {
                    BigDecimal shortfall = LedgerSupport.scale(outflow.subtract(freeBefore));
                    throw new IllegalArgumentException(
                            "荷包「" + wallet.getName() + "」自由余额不足（可用 ¥" + freeBefore.toPlainString()
                                    + "，尚缺 ¥" + shortfall.toPlainString() + "），需确认是否从其他心愿临时挪用");
                }
                Map<Long, BigDecimal> extras = outflow.compareTo(freeBefore) > 0
                        ? allocateExtraBorrow(activeWishes, accByWishId, null, LedgerSupport.scale(outflow.subtract(freeBefore)))
                        : Map.of();
                return new OutflowWishPlan(
                        target.getId(),
                        target.getTitle(),
                        outflow,
                        LedgerWalletTransaction.WISH_EFFECT_SPEND,
                        BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                        extras
                );
            }

            WishAccounting targetAcc = accByWishId.get(target.getId());
            BigDecimal wishBalBefore = targetAcc.wishBalance();
            BigDecimal fromWish = LedgerSupport.scale(outflow.min(wishBalBefore));
            BigDecimal overflow = LedgerSupport.scale(outflow.subtract(fromWish));
            Map<Long, BigDecimal> extras = Map.of();
            if (overflow.compareTo(freeBefore) > 0) {
                BigDecimal shortfall = LedgerSupport.scale(overflow.subtract(freeBefore));
                if (!allowBorrowFromWishes) {
                    throw new IllegalArgumentException(
                            "超出心愿「" + target.getTitle() + "」专款（¥" + wishBalBefore.toPlainString()
                                    + "）与荷包自由余额（¥" + freeBefore.toPlainString()
                                    + "）合计，尚缺 ¥" + shortfall.toPlainString() + "，需确认是否从其他心愿临时挪用");
                }
                extras = allocateExtraBorrow(activeWishes, accByWishId, target.getId(), shortfall);
            }
            return new OutflowWishPlan(
                    target.getId(),
                    target.getTitle(),
                    fromWish,
                    LedgerWalletTransaction.WISH_EFFECT_SPEND,
                    wishBalBefore,
                    extras
            );
        }

        // 场景 2：从荷包自由余额支出（自由余额足够则直接扣自由余额，不动心愿专款；不足时走 A1 应急挪用）
        if (outflow.compareTo(freeBefore) <= 0) {
            return new OutflowWishPlan(null, null, null, null, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), Map.of());
        }

        BigDecimal shortfall = LedgerSupport.scale(outflow.subtract(freeBefore));
        if (!allowBorrowFromWishes) {
            throw new IllegalArgumentException(
                    "荷包「" + wallet.getName() + "」自由余额不足（自由余额 ¥" + freeBefore.toPlainString()
                            + "，其余 ¥" + lockedBefore.toPlainString()
                            + " 已锁定在心愿专款中，本次需补差 ¥" + shortfall.toPlainString()
                            + "），请确认是否临时挪用心愿专款");
        }

        List<LedgerWalletWish> borrowOrder = buildBorrowOrder(activeWishes, accByWishId, requestedWishId);
        if (borrowOrder.isEmpty()) {
            throw new IllegalArgumentException("当前没有可临时挪用的心愿专款");
        }

        LedgerWalletWish primary = borrowOrder.get(0);
        BigDecimal primaryBal = accByWishId.get(primary.getId()).wishBalance();
        BigDecimal primaryBorrow = LedgerSupport.scale(shortfall.min(primaryBal));
        BigDecimal rem = LedgerSupport.scale(shortfall.subtract(primaryBorrow));
        Map<Long, BigDecimal> extras = new LinkedHashMap<>();
        for (int i = 1; i < borrowOrder.size() && rem.signum() > 0; i++) {
            LedgerWalletWish w = borrowOrder.get(i);
            BigDecimal bal = accByWishId.get(w.getId()).wishBalance();
            BigDecimal take = LedgerSupport.scale(rem.min(bal));
            if (take.signum() > 0) {
                extras.put(w.getId(), take);
                rem = LedgerSupport.scale(rem.subtract(take));
            }
        }
        return new OutflowWishPlan(
                primary.getId(),
                primary.getTitle(),
                primaryBorrow,
                LedgerWalletTransaction.WISH_EFFECT_BORROW,
                primaryBal,
                extras
        );
    }

    private List<LedgerWalletWish> buildBorrowOrder(
            List<LedgerWalletWish> activeWishes,
            Map<Long, WishAccounting> accByWishId,
            Long preferredWishId) {
        List<LedgerWalletWish> candidates = new ArrayList<>();
        LedgerWalletWish preferred = null;
        for (LedgerWalletWish w : activeWishes) {
            WishAccounting acc = accByWishId.get(w.getId());
            if (acc == null || acc.wishBalance().signum() <= 0) continue;
            if (preferredWishId != null && Objects.equals(w.getId(), preferredWishId)) {
                preferred = w;
            } else {
                candidates.add(w);
            }
        }
        // 默认优先挪用排序靠后（优先级较低）的心愿
        Collections.reverse(candidates);
        List<LedgerWalletWish> ordered = new ArrayList<>(candidates.size() + 1);
        if (preferred != null) {
            ordered.add(preferred);
        }
        ordered.addAll(candidates);
        return ordered;
    }

    private Map<Long, BigDecimal> allocateExtraBorrow(
            List<LedgerWalletWish> activeWishes,
            Map<Long, WishAccounting> accByWishId,
            Long excludeWishId,
            BigDecimal shortfall) {
        BigDecimal rem = LedgerSupport.scale(shortfall);
        List<LedgerWalletWish> candidates = activeWishes.stream()
                .filter(w -> excludeWishId == null || !Objects.equals(w.getId(), excludeWishId))
                .filter(w -> accByWishId.get(w.getId()) != null && accByWishId.get(w.getId()).wishBalance().signum() > 0)
                .collect(Collectors.toCollection(ArrayList::new));
        Collections.reverse(candidates);
        Map<Long, BigDecimal> extras = new LinkedHashMap<>();
        for (LedgerWalletWish w : candidates) {
            if (rem.signum() <= 0) break;
            BigDecimal take = LedgerSupport.scale(rem.min(accByWishId.get(w.getId()).wishBalance()));
            if (take.signum() > 0) {
                extras.put(w.getId(), take);
                rem = LedgerSupport.scale(rem.subtract(take));
            }
        }
        if (rem.signum() > 0) {
            throw new IllegalArgumentException("其他心愿专款合计仍不足以补足差额（尚缺 ¥" + rem.toPlainString() + "）");
        }
        return extras;
    }

    private void applyOverflowBorrowReductions(Map<Long, BigDecimal> extraBorrowReductions) {
        if (extraBorrowReductions == null || extraBorrowReductions.isEmpty()) return;
        for (Map.Entry<Long, BigDecimal> e : extraBorrowReductions.entrySet()) {
            BigDecimal delta = LedgerSupport.scale(e.getValue());
            if (delta.signum() <= 0) continue;
            wishRepository.findById(e.getKey()).ifPresent(w -> {
                BigDecimal prev = w.getAllocatedAmount() != null ? LedgerSupport.scale(w.getAllocatedAmount()) : BigDecimal.ZERO;
                w.setAllocatedAmount(LedgerSupport.scale(prev.subtract(delta)));
                wishRepository.save(w);
            });
        }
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
        return toSummary(w, totalDeposited, totalWithdrawn, List.of(), List.of(), List.of());
    }

    private LedgerDtos.WalletSummary toSummary(
            LedgerWallet w,
            BigDecimal totalDeposited,
            BigDecimal totalWithdrawn,
            List<LedgerWalletCategory> categories,
            List<LedgerWalletWish> wishes,
            List<LedgerWalletTransaction> walletTxs) {
        BigDecimal balance = LedgerSupport.scale(w.getBalance());
        BigDecimal target = w.getTargetAmount() != null ? LedgerSupport.scale(w.getTargetAmount()) : null;
        double progress = 0.0;
        if (target != null && target.signum() > 0) {
            progress = balance.multiply(BigDecimal.valueOf(100))
                    .divide(target, 1, RoundingMode.HALF_UP)
                    .doubleValue();
            progress = Math.max(0.0, Math.min(100.0, progress));
        }
        List<LedgerDtos.WalletCategoryBrief> catBriefs = categories == null
                ? List.of()
                : categories.stream().map(this::toCategoryBrief).toList();
        int totalWishCount = wishes == null ? 0 : wishes.size();
        int litWishCount = 0;
        BigDecimal lockedWishBalance = BigDecimal.ZERO;
        List<LedgerDtos.WalletWishBrief> activeWishBriefs = new ArrayList<>();
        if (wishes != null) {
            for (LedgerWalletWish wish : wishes) {
                WishAccounting acc = computeWishAccounting(wish, walletTxs);
                BigDecimal wTarget = LedgerSupport.scale(wish.getTargetAmount());
                if (wish.isAchieved()) {
                    litWishCount++;
                } else {
                    lockedWishBalance = lockedWishBalance.add(acc.wishBalance());
                    boolean isReady = wTarget.signum() > 0 && acc.funded().compareTo(wTarget) >= 0;
                    if (isReady) {
                        litWishCount++;
                    }
                    String status = isReady ? "READY" : (acc.funded().signum() > 0 ? "IN_PROGRESS" : "LOCKED");
                    activeWishBriefs.add(new LedgerDtos.WalletWishBrief(
                            wish.getId(),
                            wish.getTitle(),
                            wish.getIcon(),
                            wTarget,
                            LedgerSupport.scale(acc.funded().min(wTarget)),
                            acc.wishBalance(),
                            acc.actualSpent(),
                            status,
                            wish.getCategoryId()
                    ));
                }
            }
        }
        lockedWishBalance = LedgerSupport.scale(lockedWishBalance);
        BigDecimal freeBalance = balance.subtract(lockedWishBalance);
        if (freeBalance.signum() < 0) {
            freeBalance = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        } else {
            freeBalance = LedgerSupport.scale(freeBalance);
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
                progress,
                catBriefs,
                litWishCount,
                totalWishCount,
                freeBalance,
                lockedWishBalance,
                activeWishBriefs
        );
    }

    private LedgerWalletCategory resolveWalletCategory(Long walletId, Long categoryId) {
        if (categoryId == null) return null;
        return categoryRepository.findByIdAndWalletId(categoryId, walletId)
                .orElseThrow(() -> new IllegalArgumentException("所选荷包分类不存在或不属于当前荷包"));
    }

    private LedgerDtos.WalletCategoryBrief toCategoryBrief(LedgerWalletCategory c) {
        return new LedgerDtos.WalletCategoryBrief(c.getId(), c.getName(), c.getIcon(), c.getColor());
    }

    private Map<Long, List<LedgerWalletCategory>> loadCategoriesByWallet(List<LedgerWallet> wallets) {
        if (wallets == null || wallets.isEmpty()) return Map.of();
        List<Long> ids = wallets.stream().map(LedgerWallet::getId).toList();
        Map<Long, List<LedgerWalletCategory>> map = new HashMap<>();
        for (LedgerWalletCategory c : categoryRepository.findByWalletIdInOrderBySortOrderAscIdAsc(ids)) {
            map.computeIfAbsent(c.getWalletId(), k -> new ArrayList<>()).add(c);
        }
        return map;
    }

    private Map<Long, List<LedgerWalletWish>> loadWishesByWallet(List<LedgerWallet> wallets) {
        if (wallets == null || wallets.isEmpty()) return Map.of();
        List<Long> ids = wallets.stream().map(LedgerWallet::getId).toList();
        Map<Long, List<LedgerWalletWish>> map = new HashMap<>();
        for (LedgerWalletWish wish : wishRepository.findByWalletIdInOrderByAchievedAscSortOrderAscIdAsc(ids)) {
            map.computeIfAbsent(wish.getWalletId(), k -> new ArrayList<>()).add(wish);
        }
        return map;
    }

    private LedgerWalletWish resolveActiveWishForDeposit(Long walletId, Long wishId) {
        if (wishId == null) return null;
        LedgerWalletWish wish = wishRepository.findByIdAndWalletId(wishId, walletId)
                .orElseThrow(() -> new IllegalArgumentException("所选心愿单不存在或不属于当前荷包"));
        if (wish.isAchieved()) {
            throw new IllegalArgumentException("心愿「" + wish.getTitle() + "」已点亮收藏，请选择其他进行中心愿或不计入心愿单");
        }
        return wish;
    }

    private List<LedgerDtos.WalletWishView> computeWishViews(LedgerWallet wallet) {
        List<LedgerWalletCategory> cats = categoryRepository.findByWalletIdOrderBySortOrderAscIdAsc(wallet.getId());
        Map<Long, LedgerWalletCategory> catMap = cats.stream()
                .collect(Collectors.toMap(LedgerWalletCategory::getId, c -> c, (a, b) -> a));
        List<LedgerWalletTransaction> allTxs = txRepository.findByWalletIdOrderByTxDateDescIdDesc(wallet.getId());
        Map<Long, BigDecimal> catSpent = new HashMap<>();
        for (LedgerWalletTransaction tx : allTxs) {
            if (!tx.isInflow() && tx.getWalletCategoryId() != null) {
                catSpent.merge(tx.getWalletCategoryId(), LedgerSupport.scale(tx.getAmount()), BigDecimal::add);
            }
        }
        List<LedgerWalletWish> wishes = wishRepository.findByWalletIdOrderByAchievedAscSortOrderAscIdAsc(wallet.getId());
        return buildWishViews(wallet, wishes, catMap, catSpent, allTxs);
    }

    /**
     * 信封专款守恒心愿模型（方案 A + A1）：
     * - 荷包总余额 = 自由余额 + sum(未圆梦心愿的专款余额 wishBalance)；
     * - 已攒金额 funded = max(0, allocatedAmount + 存入专款 - A1应急挪用)，达到 100% 进入 READY（待圆梦）并继续锁定专款；
     * - 为该心愿买单（SPEND）扣减 wishBalance 和荷包总余额，但绝不回退 funded 与进度；
     * - 主动退回自由余额或 A1 应急挪用（BORROW）会减少 funded 与 wishBalance，进度真实回退；
     * - 显式「去圆梦」后进入 ACHIEVED，未花完的结余自动归回荷包自由余额。
     */
    private List<LedgerDtos.WalletWishView> buildWishViews(
            LedgerWallet wallet,
            List<LedgerWalletWish> wishes,
            Map<Long, LedgerWalletCategory> categoryById,
            Map<Long, BigDecimal> categorySpentById,
            List<LedgerWalletTransaction> walletTxs) {
        if (wishes == null || wishes.isEmpty()) return List.of();

        List<LedgerWalletWish> activeWishes = wishes.stream().filter(w -> !w.isAchieved()).toList();
        List<LedgerWalletWish> achievedWishes = wishes.stream().filter(LedgerWalletWish::isAchieved).toList();
        List<LedgerDtos.WalletWishView> result = new ArrayList<>(wishes.size());

        for (LedgerWalletWish w : activeWishes) {
            BigDecimal target = LedgerSupport.scale(w.getTargetAmount());
            BigDecimal alloc = w.getAllocatedAmount() != null
                    ? LedgerSupport.scale(w.getAllocatedAmount())
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            WishAccounting acc = computeWishAccounting(w, walletTxs);
            BigDecimal saved = acc.funded().min(target);
            BigDecimal remaining = target.subtract(saved);
            if (remaining.signum() < 0) remaining = BigDecimal.ZERO;

            double pct;
            String status;
            boolean lit;
            if (target.signum() > 0 && acc.funded().compareTo(target) >= 0) {
                pct = 100.0;
                status = "READY";
                lit = true;
            } else if (acc.funded().signum() > 0 && target.signum() > 0) {
                double raw = acc.funded().multiply(BigDecimal.valueOf(100))
                        .divide(target, 1, RoundingMode.HALF_UP)
                        .doubleValue();
                pct = Math.max(0.1, Math.min(99.9, raw));
                status = "IN_PROGRESS";
                lit = false;
            } else {
                pct = 0.0;
                status = "LOCKED";
                lit = false;
            }

            LedgerWalletCategory linkedCat = w.getCategoryId() != null ? categoryById.get(w.getCategoryId()) : null;
            BigDecimal catSpent = w.getCategoryId() != null
                    ? LedgerSupport.scale(categorySpentById.getOrDefault(w.getCategoryId(), BigDecimal.ZERO))
                    : null;
            result.add(new LedgerDtos.WalletWishView(
                    w.getId(),
                    w.getWalletId(),
                    wallet.getName(),
                    w.getTitle(),
                    w.getIcon(),
                    w.getBackground(),
                    target,
                    LedgerSupport.scale(saved),
                    LedgerSupport.scale(remaining),
                    alloc,
                    acc.depositCount(),
                    pct,
                    status,
                    lit,
                    false,
                    null,
                    w.getNote(),
                    linkedCat != null ? linkedCat.getId() : w.getCategoryId(),
                    linkedCat != null ? linkedCat.getName() : null,
                    catSpent,
                    w.getSortOrder(),
                    acc.actualSpent(),
                    acc.wishBalance(),
                    acc.spendCount()
            ));
        }

        for (LedgerWalletWish w : achievedWishes) {
            BigDecimal target = LedgerSupport.scale(w.getTargetAmount());
            BigDecimal alloc = w.getAllocatedAmount() != null
                    ? LedgerSupport.scale(w.getAllocatedAmount())
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            WishAccounting acc = computeWishAccounting(w, walletTxs);
            BigDecimal displaySaved = acc.funded().compareTo(target) > 0 ? acc.funded() : target;
            LedgerWalletCategory linkedCat = w.getCategoryId() != null ? categoryById.get(w.getCategoryId()) : null;
            BigDecimal catSpent = w.getCategoryId() != null
                    ? LedgerSupport.scale(categorySpentById.getOrDefault(w.getCategoryId(), BigDecimal.ZERO))
                    : null;
            String achievedDate = w.getAchievedAt() != null ? w.getAchievedAt().toLocalDate().toString() : null;
            result.add(new LedgerDtos.WalletWishView(
                    w.getId(),
                    w.getWalletId(),
                    wallet.getName(),
                    w.getTitle(),
                    w.getIcon(),
                    w.getBackground(),
                    target,
                    LedgerSupport.scale(displaySaved),
                    LedgerSupport.scale(BigDecimal.ZERO),
                    alloc,
                    acc.depositCount(),
                    100.0,
                    "ACHIEVED",
                    true,
                    true,
                    achievedDate,
                    w.getNote(),
                    linkedCat != null ? linkedCat.getId() : w.getCategoryId(),
                    linkedCat != null ? linkedCat.getName() : null,
                    catSpent,
                    w.getSortOrder(),
                    acc.actualSpent(),
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    acc.spendCount()
            ));
        }
        return result;
    }

    private String normalizeCategoryIcon(String icon) {
        if (icon == null || icon.trim().isEmpty()) return "tag";
        return LedgerSupport.trimToMax(icon.trim(), 32);
    }

    private String normalizeWishIcon(String icon) {
        if (icon == null || icon.trim().isEmpty()) return "sparkles";
        return LedgerSupport.trimToMax(icon.trim(), 32);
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
