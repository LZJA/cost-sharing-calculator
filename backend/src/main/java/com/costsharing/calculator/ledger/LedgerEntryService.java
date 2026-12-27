package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.AccessException;
import com.costsharing.calculator.auth.CurrentAccount;
import com.costsharing.calculator.reminder.SharedLedgerEntriesCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 记账簿流水 CRUD、分账回写、月度账单列表（支持分页）与跨月/年度下钻分页查询服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerEntryService {

    private static final int MAX_MONTH_PAGE_SIZE = 200;
    private static final int MAX_DRILLDOWN_PAGE_SIZE = 100;

    private final LedgerEntryRepository repository;
    private final LedgerBookService bookService;
    private final LedgerCustomCategoryRepository customCategoryRepository;
    private final LedgerBudgetService budgetService;
    private final LedgerTemplateService templateService;
    private final LedgerWalletService walletService;
    private final LedgerCheckinService checkinService;
    private final LedgerSupport support;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 查询当前用户在目标账本中可编辑的候选流水（优先当前查看月份，按界面展示顺序倒序），供 AI 语音/文字改账定位目标记录。
     */
    @Transactional
    public List<LedgerEntry> findEditableEntriesForAi(Long bookId, Integer year, Integer month, Long targetEntryId) {
        Long accountId = CurrentAccount.id();
        if (targetEntryId != null) {
            LedgerEntry single = repository.findById(targetEntryId)
                    .orElseThrow(() -> new AccessException(404, "记账记录不存在或无权访问"));
            LedgerBookService.AccessibleBook access = support.resolveEntryAccess(single, accountId);
            if (!access.isOwner() && !Objects.equals(single.getAccountId(), accountId)) {
                throw new AccessException(403, "仅记账人本人或账本创建者可修改此记录");
            }
            support.enrichEntries(List.of(single), access, accountId);
            return List.of(single);
        }

        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int targetYear = year != null ? year : today.getYear();
        int targetMonth = month != null ? month : today.getMonthValue();

        LinkedHashMap<Long, LedgerEntry> merged = new LinkedHashMap<>();
        if (targetYear >= 2000 && targetYear <= 2100 && targetMonth >= 1 && targetMonth <= 12) {
            for (LedgerEntry e : repository.findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, targetMonth)) {
                if (access.isOwner() || Objects.equals(e.getAccountId(), accountId)) {
                    merged.putIfAbsent(e.getId(), e);
                }
            }
        }
        if (merged.size() < 25) {
            for (LedgerEntry e : repository.findTop30ByBookIdOrderByEntryDateDescIdDesc(book.getId())) {
                if (access.isOwner() || Objects.equals(e.getAccountId(), accountId)) {
                    merged.putIfAbsent(e.getId(), e);
                }
                if (merged.size() >= 30) break;
            }
        }
        List<LedgerEntry> result = new ArrayList<>(merged.values());
        if (result.size() > 35) {
            result = result.subList(0, 35);
        }
        support.enrichEntries(result, access, accountId);
        return result;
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
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(access.book().getId());
        List<LedgerEntry> entries = new ArrayList<>();
        for (LedgerDtos.EntryRequest req : requests) {
            LedgerEntry entry = new LedgerEntry();
            entry.setBookId(access.book().getId());
            entry.setAccountId(accountId);
            applyRequest(entry, req, customs);
            entries.add(entry);
        }
        walletService.validateWalletsForBatchCreate(access.book().getId(), entries, requests);
        List<LedgerEntry> saved = repository.saveAll(entries);
        boolean anyWalletLinked = false;
        for (int i = 0; i < saved.size(); i++) {
            LedgerEntry entry = saved.get(i);
            LedgerDtos.EntryRequest req = requests.get(i);
            if (req.getWalletId() != null && !LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                walletService.syncWalletForNewEntry(
                        entry,
                        req.getWalletId(),
                        req.getWalletCategoryId(),
                        req.getWalletWishId(),
                        req.getWalletWishEffect(),
                        req.getAllowBorrowFromWishes(),
                        req.getFulfillWish(),
                        accountId
                );
                anyWalletLinked = true;
            }
        }
        if (anyWalletLinked) {
            saved = repository.saveAll(saved);
        }
        Set<LocalDate> clearedNoSpendDates = checkinService.clearIfExpenseRecorded(access.book().getId(), saved);
        if (!clearedNoSpendDates.isEmpty()) {
            for (LedgerEntry entry : saved) {
                if (entry.getEntryDate() != null && clearedNoSpendDates.contains(entry.getEntryDate())) {
                    entry.setClearedNoSpendCheckin(true);
                }
            }
        }
        support.enrichEntries(saved, access, accountId, customs);
        publishSharedEntriesEventIfNeeded(access.book(), accountId, saved);
        log.info("记账簿批量入账成功: bookId={}, accountId={}, count={}", access.book().getId(), accountId, saved.size());
        return saved;
    }

    @Transactional
    public LedgerEntry update(Long id, LedgerDtos.EntryRequest request) {
        LedgerEntry entry = repository.findById(id)
                .orElseThrow(() -> new AccessException(404, "记账记录不存在或无权访问"));
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = support.resolveEntryAccess(entry, accountId);
        if (!access.isOwner() && !Objects.equals(entry.getAccountId(), accountId)) {
            throw new AccessException(403, "仅记账人本人或账本创建者可修改此记录");
        }
        BigDecimal oldAmount = entry.getAmount();
        Long oldWalletId = entry.getWalletId();
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(access.book().getId());
        applyRequest(entry, request, customs);
        if (entry.hasSplitShares() && oldAmount != null && oldAmount.signum() > 0
                && entry.getAmount() != null && oldAmount.compareTo(entry.getAmount()) != 0) {
            rescaleEntrySplitShares(entry, oldAmount, entry.getAmount());
        }
        walletService.syncWalletForUpdatedEntry(
                entry,
                oldWalletId,
                request.getWalletId(),
                request.getWalletCategoryId(),
                request.getWalletWishId(),
                request.getWalletWishEffect(),
                request.getAllowBorrowFromWishes(),
                request.getFulfillWish(),
                accountId
        );
        LedgerEntry saved = repository.save(entry);
        Set<LocalDate> clearedNoSpendDates = checkinService.clearIfExpenseRecorded(access.book().getId(), List.of(saved));
        if (!clearedNoSpendDates.isEmpty()) {
            saved.setClearedNoSpendCheckin(true);
        }
        support.enrichEntries(List.of(saved), access, accountId, customs);
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        LedgerEntry entry = repository.findById(id)
                .orElseThrow(() -> new AccessException(404, "记账记录不存在或无权访问"));
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = support.resolveEntryAccess(entry, accountId);
        if (!access.isOwner() && !Objects.equals(entry.getAccountId(), accountId)) {
            throw new AccessException(403, "仅记账人本人或账本创建者可删除此记录");
        }
        if (entry.getWalletId() != null) {
            walletService.unlinkEntryWallet(entry);
        }
        repository.delete(entry);
    }

    @Transactional
    public LedgerDtos.BatchDeleteResponse batchDelete(LedgerDtos.BatchDeleteRequest request) {
        if (request == null || request.getEntryIds() == null || request.getEntryIds().isEmpty()) {
            throw new IllegalArgumentException("请选择要删除的记账记录");
        }
        List<Long> uniqueIds = request.getEntryIds().stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (uniqueIds.isEmpty()) {
            throw new IllegalArgumentException("请选择要删除的记账记录");
        }
        Long accountId = CurrentAccount.id();
        List<LedgerEntry> found = repository.findAllById(uniqueIds);
        if (found.isEmpty()) {
            throw new AccessException(404, "未找到可删除的记账记录");
        }
        List<LedgerEntry> deletable = new ArrayList<>();
        int skippedNoPermission = 0;
        Map<Long, LedgerBookService.AccessibleBook> accessCache = new HashMap<>();

        for (LedgerEntry entry : found) {
            try {
                LedgerBookService.AccessibleBook access = entry.getBookId() != null
                        ? accessCache.computeIfAbsent(entry.getBookId(), bookService::resolveAccessibleBook)
                        : support.resolveEntryAccess(entry, accountId);
                if (access.isOwner() || Objects.equals(entry.getAccountId(), accountId)) {
                    deletable.add(entry);
                } else {
                    skippedNoPermission++;
                }
            } catch (AccessException ignored) {
                skippedNoPermission++;
            }
        }
        if (deletable.isEmpty()) {
            throw new AccessException(403, "所选记录均为同伴录入，仅记账人本人或账本创建者可删除");
        }
        walletService.unlinkEntryWallets(deletable);
        repository.deleteAll(deletable);
        log.info("记账簿批量删除成功: accountId={}, deleted={}, skipped={}",
                accountId, deletable.size(), skippedNoPermission);
        return new LedgerDtos.BatchDeleteResponse(deletable.size(), skippedNoPermission);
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
                        : support.resolveEntryAccess(entry, accountId);
                // 仅保存试算不能覆盖已有分摊，实际确认回写时再整体更新。
                if (entry.hasSplitShares() || Boolean.TRUE.equals(entry.getSplitSynced())) continue;
                entry.setLinkedBillId(request.getBillId());
                entry.setLinkedCalculatorId(request.getCalculatorId());
                entry.setLinkedCalculatorName(LedgerSupport.trimToMax(request.getCalculatorName(), 100));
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

    /**
     * 将分账计算结果按成员映射回写到指定记账本，保留原垫付流水，
     * 兼容个人账本与多人共享账本、任意费用类型，并按账本+分账单幂等防重。
     */
    @Transactional
    public LedgerDtos.ApplySplitResultResponse applySplitResult(LedgerDtos.ApplySplitResultRequest request) {
        Long currentAccountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(request.getBookId());
        LedgerBook book = access.book();

        // 1. 校验所有目标记账成员均属于当前目标账本
        Set<Long> allowedMembers = new LinkedHashSet<>();
        allowedMembers.add(book.getOwnerId());
        if (!book.isPersonal()) {
            for (LedgerBookMember member : bookService.findBookMembers(book.getId())) {
                allowedMembers.add(member.getAccountId());
            }
        }

        // 2. 按目标 accountId 聚合（支持多位分账成员合并计入同一账本成员）
        Map<Long, BigDecimal> amountByAccount = new LinkedHashMap<>();
        Map<Long, LinkedHashSet<String>> sourceNamesByAccount = new LinkedHashMap<>();
        for (LedgerDtos.SplitAllocationItem item : request.getAllocations()) {
            Long targetAccId = item.getAccountId();
            if (!allowedMembers.contains(targetAccId)) {
                throw new AccessException(403, "所选账本成员不存在或已退出该账本");
            }
            if (item.getAmount() == null || item.getAmount().signum() <= 0) {
                throw new IllegalArgumentException("分摊金额必须大于 0");
            }
            amountByAccount.merge(targetAccId, LedgerSupport.scale(item.getAmount()), BigDecimal::add);
            LinkedHashSet<String> nameSet = sourceNamesByAccount.computeIfAbsent(targetAccId, k -> new LinkedHashSet<>());
            if (item.getSourceMemberNames() != null && !item.getSourceMemberNames().isBlank()) {
                for (String part : item.getSourceMemberNames().split("[、,，]")) {
                    String trimmed = part.trim();
                    if (!trimmed.isEmpty()) nameSet.add(trimmed);
                }
            }
        }
        if (amountByAccount.isEmpty()) {
            throw new IllegalArgumentException("请至少将一位分账成员对应到账本成员");
        }

        // 3. 校验关联的来源垫付记录归属与访问权限（原位分摊不物理删除原记录，账本任意成员均可发起月度分账回写）
        List<LedgerEntry> inBookSources = new ArrayList<>();
        List<LedgerEntry> crossBookSources = new ArrayList<>();
        BigDecimal sourceTotal = BigDecimal.ZERO;
        if (request.getReplaceSourceEntryIds() != null && !request.getReplaceSourceEntryIds().isEmpty()) {
            LinkedHashSet<Long> orderedIds = new LinkedHashSet<>(request.getReplaceSourceEntryIds());
            Map<Long, LedgerEntry> foundMap = repository.findAllById(orderedIds).stream()
                    .collect(Collectors.toMap(LedgerEntry::getId, e -> e));
            Long sourceBookId = null;
            for (Long srcId : orderedIds) {
                LedgerEntry src = foundMap.get(srcId);
                if (src == null || !LedgerCategoryCatalog.TYPE_EXPENSE.equals(src.getType())) {
                    throw new IllegalArgumentException("所选支出已变更，请刷新记账簿后重新分账");
                }
                // 同一批只允许一个来源账本，只需核验一次访问权限。
                if (sourceBookId == null || src.getBookId() == null) {
                    support.resolveEntryAccess(src, currentAccountId);
                }
                if (sourceBookId != null && !sourceBookId.equals(src.getBookId())) {
                    throw new IllegalArgumentException("请选择同一账本的支出进行分账");
                }
                sourceBookId = src.getBookId();
                if (Objects.equals(src.getBookId(), book.getId())) {
                    inBookSources.add(src);
                } else {
                    crossBookSources.add(src);
                }
                if (src.getAmount() != null) {
                    sourceTotal = sourceTotal.add(src.getAmount());
                }
            }
        }

        // 4. 防重复同步校验：仅当目标账本已存在该 billId 且已完成分账回写（splitSynced = true）时拒绝重复写入
        if (request.getBillId() != null) {
            List<LedgerEntry> existingLinked = repository.findByBookIdAndLinkedBillId(book.getId(), request.getBillId());
            boolean alreadySynced = existingLinked.stream().anyMatch(e ->
                    Boolean.TRUE.equals(e.getSplitSynced())
                            || (e.getSplitSynced() == null && e.getNote() != null && e.getNote().contains("回写")));
            if (alreadySynced) {
                throw new IllegalArgumentException("该分账账单已同步到「" + book.getName() + "」，请勿重复写入");
            }
            // 若用户是从「历史账单」事后补同步（前端未持有当时勾选的 sourceEntryIds，但流水已通过 linkBill 预关联），自动找回并原位挂载
            if (inBookSources.isEmpty() && crossBookSources.isEmpty() && !existingLinked.isEmpty()) {
                for (LedgerEntry preLinked : existingLinked) {
                    if (LedgerCategoryCatalog.TYPE_EXPENSE.equals(preLinked.getType())) {
                        inBookSources.add(preLinked);
                        if (preLinked.getAmount() != null) {
                            sourceTotal = sourceTotal.add(preLinked.getAmount());
                        }
                    }
                }
            }
        }

        // 5. 解析目标分类、日期、标题与支付方式
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(book.getId());
        LedgerCategoryCatalog.Category category = LedgerCategoryCatalog.resolve(
                LedgerCategoryCatalog.TYPE_EXPENSE,
                request.getCategoryKey(),
                request.getCategoryName(),
                customs
        );
        LocalDate entryDate = request.getEntryDate() != null ? request.getEntryDate() : LocalDate.now(LedgerSupport.CHINA_ZONE);
        String paymentMethod = LedgerCategoryCatalog.normalizePaymentMethod(request.getPaymentMethod());
        String title = LedgerSupport.trimToMax(request.getTitle() == null ? "" : request.getTitle().trim(), 100);
        if (title == null || title.isEmpty()) {
            title = category.name() + "分账";
        }
        String calcName = LedgerSupport.trimToMax(request.getCalculatorName(), 100);
        String customNote = request.getNote() == null ? "" : request.getNote().trim();
        BigDecimal totalRef = request.getBillTotalAmount() != null && request.getBillTotalAmount().signum() > 0
                ? LedgerSupport.scale(request.getBillTotalAmount())
                : (sourceTotal.signum() > 0 ? LedgerSupport.scale(sourceTotal) : null);

        Map<Long, String> memberNames = bookService.resolveAccountNames(amountByAccount.keySet());

        // 6A. 同账本原位分摊挂载：100%保留原始消费流水、日期、分类与垫付人，仅挂载每笔的成员实际承担份额
        if (!inBookSources.isEmpty()) {
            Map<Long, List<LedgerEntryShare>> sharesByEntry = distributeInPlaceShares(
                    inBookSources,
                    amountByAccount,
                    memberNames,
                    request.getEntryFeeKeys(),
                    request.getFeeMemberAmounts()
            );
            Map<Long, String> feeNamesByEntry = request.getEntryFeeNames() != null ? request.getEntryFeeNames() : Map.of();
            for (LedgerEntry src : inBookSources) {
                src.setSplitShares(sharesByEntry.getOrDefault(src.getId(), List.of()));
                src.setSplitSynced(true);
                src.setLinkedBillId(request.getBillId());
                src.setLinkedCalculatorId(request.getCalculatorId());
                src.setLinkedCalculatorName(calcName);
                src.setSplitFeeName(LedgerSupport.trimToMax(feeNamesByEntry.get(src.getId()), 60));
            }
            List<LedgerEntry> savedUpdated = repository.saveAll(inBookSources);
            support.enrichEntries(savedUpdated, access, currentAccountId, customs);
            log.info("分账结果原位回写记账本成功: bookId={}, billId={}, inPlaceCount={}",
                    book.getId(), request.getBillId(), savedUpdated.size());
            return new LedgerDtos.ApplySplitResultResponse(
                    book.getId(), book.getName(), savedUpdated.size(), List.of(), savedUpdated.size(), savedUpdated);
        }

        // 6B. 跨账本保留明细同步（例如从共享账本算完分账后，将本人实担份额按原消费日期与类目逐笔同步到个人账本）
        if (!crossBookSources.isEmpty() && Boolean.TRUE.equals(request.getPreserveDetailsInTarget())) {
            Map<Long, List<LedgerEntryShare>> sharesByEntry = distributeInPlaceShares(
                    crossBookSources,
                    amountByAccount,
                    memberNames,
                    request.getEntryFeeKeys(),
                    request.getFeeMemberAmounts()
            );
            Set<Long> rootOrigins = crossBookSources.stream()
                    .map(e -> e.getOriginEntryId() != null ? e.getOriginEntryId() : e.getId())
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Map<Long, LedgerEntry> existingByOrigin = new HashMap<>();
            if (!rootOrigins.isEmpty()) {
                for (LedgerEntry ex : repository.findByBookIdAndOriginEntryIdIn(book.getId(), rootOrigins)) {
                    if (ex.getOriginEntryId() != null) {
                        existingByOrigin.putIfAbsent(ex.getOriginEntryId(), ex);
                    }
                }
            }
            Map<Long, String> srcPayerNames = bookService.resolveAccountNames(
                    crossBookSources.stream().map(LedgerEntry::getAccountId).filter(Objects::nonNull).collect(Collectors.toSet()));

            List<LedgerEntry> detailCreatedOrUpdated = new ArrayList<>();
            for (LedgerEntry src : crossBookSources) {
                List<LedgerEntryShare> shares = sharesByEntry.getOrDefault(src.getId(), List.of());
                BigDecimal targetTotalForEntry = shares.stream()
                        .map(LedgerEntryShare::getAmount)
                        .filter(a -> a != null && a.signum() > 0)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (targetTotalForEntry.signum() <= 0) continue;

                Long primaryAccount = shares.size() == 1 ? shares.get(0).getAccountId() : amountByAccount.keySet().iterator().next();
                Long rootOriginId = src.getOriginEntryId() != null ? src.getOriginEntryId() : src.getId();
                LedgerCategoryCatalog.Category resolvedCat = LedgerCategoryCatalog.resolve(
                        LedgerCategoryCatalog.TYPE_EXPENSE, src.getCategoryKey(), src.getCategoryName(), customs);

                LedgerEntry targetEntry = existingByOrigin.get(rootOriginId);
                if (targetEntry == null) {
                    targetEntry = new LedgerEntry();
                    targetEntry.setBookId(book.getId());
                    targetEntry.setOriginEntryId(rootOriginId);
                }
                targetEntry.setAccountId(primaryAccount);
                targetEntry.setType(LedgerCategoryCatalog.TYPE_EXPENSE);
                targetEntry.setAmount(book.isPersonal() ? LedgerSupport.scale(targetTotalForEntry) : LedgerSupport.scale(src.getAmount()));
                if (!book.isPersonal()) {
                    targetEntry.setSplitShares(shares);
                }
                targetEntry.setCategoryKey(resolvedCat.key());
                targetEntry.setCategoryName(resolvedCat.name());
                targetEntry.setCategoryEmoji(resolvedCat.emoji());
                targetEntry.setTitle(src.getTitle());
                targetEntry.setEntryDate(src.getEntryDate());
                targetEntry.setYear(src.getYear());
                targetEntry.setMonth(src.getMonth());
                targetEntry.setPaymentMethod(src.getPaymentMethod());
                targetEntry.setSourceType(src.getSourceType());
                targetEntry.setLinkedBillId(request.getBillId());
                targetEntry.setLinkedCalculatorId(request.getCalculatorId());
                targetEntry.setLinkedCalculatorName(calcName);
                targetEntry.setSplitSynced(true);

                String payerLabel = srcPayerNames.getOrDefault(src.getAccountId(), "成员");
                List<String> noteParts = new ArrayList<>();
                if (src.getNote() != null && !src.getNote().isBlank()) noteParts.add(src.getNote().trim());
                noteParts.add((calcName != null && !calcName.isEmpty() ? "分账「" + calcName + "」实担" : "分账实担")
                        + "（原账 ¥" + LedgerSupport.scale(src.getAmount()) + " · " + payerLabel + "垫付）");
                targetEntry.setNote(LedgerSupport.trimToMax(String.join(" · ", noteParts), 300));
                detailCreatedOrUpdated.add(targetEntry);
            }
            List<LedgerEntry> savedDetails = repository.saveAll(detailCreatedOrUpdated);
            support.enrichEntries(savedDetails, access, currentAccountId, customs);
            publishSharedEntriesEventIfNeeded(book, currentAccountId, savedDetails);
            log.info("分账结果跨账本按明细同步成功: bookId={}, billId={}, detailCount={}",
                    book.getId(), request.getBillId(), savedDetails.size());
            return new LedgerDtos.ApplySplitResultResponse(
                    book.getId(), book.getName(), 0, savedDetails, 0, List.of());
        }

        // 6C. 无来源流水的纯计算器直写（或未开启明细复制的跨账本汇总写入）
        List<LedgerEntry> created = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> alloc : amountByAccount.entrySet()) {
            Long targetAccId = alloc.getKey();
            BigDecimal shareAmt = LedgerSupport.scale(alloc.getValue());
            LedgerEntry entry = new LedgerEntry();
            entry.setBookId(book.getId());
            entry.setAccountId(targetAccId);
            entry.setType(LedgerCategoryCatalog.TYPE_EXPENSE);
            entry.setAmount(shareAmt);
            entry.setCategoryKey(category.key());
            entry.setCategoryName(category.name());
            entry.setCategoryEmoji(category.emoji());
            entry.setTitle(title);
            entry.setEntryDate(entryDate);
            entry.setYear(entryDate.getYear());
            entry.setMonth(entryDate.getMonthValue());
            entry.setPaymentMethod(paymentMethod);
            entry.setSourceType("MANUAL");
            entry.setLinkedBillId(request.getBillId());
            entry.setLinkedCalculatorId(request.getCalculatorId());
            entry.setLinkedCalculatorName(calcName);
            entry.setSplitSynced(true);

            List<String> noteParts = new ArrayList<>();
            if (!customNote.isEmpty()) noteParts.add(customNote);
            if (calcName != null && !calcName.isEmpty()) {
                noteParts.add("分账「" + calcName + "」回写");
            } else {
                noteParts.add("分账回写");
            }
            if (totalRef != null) {
                noteParts.add("总账 ¥" + totalRef);
            }
            LinkedHashSet<String> srcNames = sourceNamesByAccount.get(targetAccId);
            if (srcNames != null && !srcNames.isEmpty()) {
                noteParts.add("对应：" + String.join("、", srcNames));
            }
            entry.setNote(LedgerSupport.trimToMax(String.join(" · ", noteParts), 300));
            created.add(entry);
        }

        List<LedgerEntry> saved = repository.saveAll(created);
        support.enrichEntries(saved, access, currentAccountId, customs);
        publishSharedEntriesEventIfNeeded(book, currentAccountId, saved);
        log.info("分账结果汇总写入记账本成功: bookId={}, billId={}, created={}",
                book.getId(), request.getBillId(), saved.size());
        return new LedgerDtos.ApplySplitResultResponse(book.getId(), book.getName(), 0, saved, 0, List.of());
    }

    /**
     * 将账本成员的总应承担金额精确到分（0.01 元）地拆解挂载到每一条原始消费流水上。
     * 同时满足：
     * 1) 每条流水的成员份额之和 == 该条流水在本次分账中的账本内有效金额；
     * 2) 每位成员在所有流水上的份额之和 == 该成员在分账单中的总应承担金额（零尾差漂移）；
     * 3) 若传入了按费用项的成员承担明细（如酒水仅喝酒成员承担、房租按收入比例分摊），优先按各费用项的专属比例分配。
     */
    private Map<Long, List<LedgerEntryShare>> distributeInPlaceShares(
            List<LedgerEntry> sourceEntries,
            Map<Long, BigDecimal> amountByAccount,
            Map<Long, String> memberNames,
            Map<Long, String> entryFeeKeys,
            Map<String, Map<Long, BigDecimal>> feeMemberAmounts) {
        List<Long> members = new ArrayList<>(amountByAccount.keySet());
        long[] totals = members.stream().mapToLong(id -> toCents(amountByAccount.get(id))).toArray();
        Map<Long, List<LedgerEntryShare>> result = new LinkedHashMap<>();
        Map<String, List<LedgerEntry>> groups = new LinkedHashMap<>();
        List<LedgerEntry> pooled = new ArrayList<>();
        for (LedgerEntry entry : sourceEntries) {
            String key = entryFeeKeys == null ? null : entryFeeKeys.get(entry.getId());
            if (key == null || feeMemberAmounts == null || feeMemberAmounts.get(key) == null) {
                pooled.add(entry);
            } else {
                groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(entry);
            }
        }

        // 优先锁定每项费用的各成员金额。余下的总额规则/合并规则只分配给未单列的流水。
        long[] residual = totals.clone();
        for (var group : groups.entrySet()) {
            Map<Long, BigDecimal> fee = feeMemberAmounts.get(group.getKey());
            long[] amounts = members.stream().mapToLong(id -> Math.max(0, toCents(fee.get(id)))).toArray();
            for (int m = 0; m < members.size(); m++) residual[m] -= amounts[m];
            distributeGroup(group.getValue(), members, memberNames, amounts, result);
        }
        // 有额外调账步骤时，单项结果可能已与最终实担不一致，以最终金额为准。
        if (Arrays.stream(residual).anyMatch(v -> v < 0)
                || (pooled.isEmpty() && Arrays.stream(residual).anyMatch(v -> v != 0))) {
            distributeGroup(sourceEntries, members, memberNames, totals, result);
        } else if (!pooled.isEmpty()) {
            distributeGroup(pooled, members, memberNames, residual, result);
        }
        return result;
    }

    private static void distributeGroup(List<LedgerEntry> entries, List<Long> members,
            Map<Long, String> names, long[] amounts, Map<Long, List<LedgerEntryShare>> result) {
        long[] remaining = amounts.clone();
        long[] weights = entries.stream().mapToLong(e -> toCents(e.getAmount())).toArray();
        long[] rowTotals = allocateCents(Arrays.stream(amounts).sum(), weights);
        for (int i = 0; i < entries.size(); i++) {
            // 按剩余应担分配，避免数百笔连续舍入后把尾差全堆到最后一笔。
            long[] row = allocateCents(rowTotals[i], remaining);
            List<LedgerEntryShare> shares = new ArrayList<>();
            for (int m = 0; m < members.size(); m++) {
                if (row[m] <= 0) continue;
                remaining[m] -= row[m];
                Long id = members.get(m);
                shares.add(new LedgerEntryShare(id, names.getOrDefault(id, "成员"), BigDecimal.valueOf(row[m], 2)));
            }
            result.put(entries.get(i).getId(), shares);
        }
    }

    private static long[] allocateCents(long totalCents, long[] weights) {
        int n = weights.length;
        long[] res = new long[n];
        if (totalCents <= 0L || n == 0) return res;
        long sumW = 0L;
        for (long w : weights) {
            if (w > 0L) sumW += w;
        }
        if (sumW <= 0L) {
            res[0] = totalCents;
            return res;
        }
        BigDecimal totalBD = BigDecimal.valueOf(totalCents);
        BigDecimal sumBD = BigDecimal.valueOf(sumW);
        BigDecimal[] remainders = new BigDecimal[n];
        long distributed = 0L;
        for (int i = 0; i < n; i++) {
            long w = Math.max(0L, weights[i]);
            if (w == 0L) {
                remainders[i] = BigDecimal.valueOf(-1);
                continue;
            }
            BigDecimal[] qr = totalBD.multiply(BigDecimal.valueOf(w)).divideAndRemainder(sumBD);
            res[i] = qr[0].longValue();
            remainders[i] = qr[1];
            distributed += res[i];
        }
        int leftover = (int) (totalCents - distributed);
        if (leftover > 0) {
            List<Integer> order = IntStream.range(0, n)
                    .boxed()
                    .sorted(Comparator.<Integer, BigDecimal>comparing(i -> remainders[i]).reversed()
                            .thenComparingInt(i -> i))
                    .toList();
            for (int k = 0; k < leftover && k < order.size(); k++) {
                int idx = order.get(k);
                if (weights[idx] > 0L) {
                    res[idx] += 1L;
                }
            }
        }
        return res;
    }

    private static void rescaleEntrySplitShares(LedgerEntry entry, BigDecimal oldAmount, BigDecimal newAmount) {
        List<LedgerEntryShare> shares = entry.getSplitShares();
        if (shares == null || shares.isEmpty()) return;
        long oldEntryCents = toCents(oldAmount);
        long newEntryCents = toCents(newAmount);
        if (oldEntryCents <= 0L || newEntryCents <= 0L) return;
        long oldShareSum = shares.stream().mapToLong(s -> Math.max(0L, toCents(s.getAmount()))).sum();
        if (oldShareSum <= 0L) return;
        long targetShareSum = Math.round((double) oldShareSum * newEntryCents / oldEntryCents);
        long[] weights = shares.stream().mapToLong(s -> Math.max(0L, toCents(s.getAmount()))).toArray();
        long[] nextCents = allocateCents(targetShareSum, weights);
        for (int i = 0; i < shares.size(); i++) {
            shares.get(i).setAmount(BigDecimal.valueOf(nextCents[i], 2));
        }
    }

    private static long toCents(BigDecimal val) {
        if (val == null) return 0L;
        return val.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValue();
    }

    private void publishSharedEntriesEventIfNeeded(LedgerBook book, Long actorAccountId, List<LedgerEntry> saved) {
        if (book == null || book.isPersonal() || saved == null || saved.isEmpty()) {
            return;
        }
        BigDecimal total = saved.stream()
                .map(LedgerEntry::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        String actorName = CurrentAccount.account() != null
                ? CurrentAccount.account().getDisplayName()
                : saved.get(0).getRecorderName();
        String firstTitle = saved.get(0).getTitle();
        eventPublisher.publishEvent(new SharedLedgerEntriesCreatedEvent(
                book.getId(),
                book.getName(),
                actorAccountId,
                actorName,
                saved.size(),
                total,
                firstTitle,
                LocalDateTime.now(LedgerSupport.CHINA_ZONE)
        ));
    }

    @Transactional
    public LedgerDtos.MonthLedgerResponse getMonthLedger(
            Integer year, Integer month, LocalDate date, String type, String categoryKey, String keyword) {
        return getMonthLedger(null, year, month, date, type, categoryKey, keyword, null, null, null);
    }

    @Transactional
    public LedgerDtos.MonthLedgerResponse getMonthLedger(
            Long bookId, Integer year, Integer month, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId) {
        return getMonthLedger(bookId, year, month, date, type, categoryKey, keyword, memberId, null, null);
    }

    @Transactional
    public LedgerDtos.MonthLedgerResponse getMonthLedger(
            Long bookId, Integer year, Integer month, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId,
            Integer page, Integer pageSize) {
        return getMonthLedger(bookId, year, month, date, type, categoryKey, keyword, memberId, page, pageSize, LedgerSupport.VIEW_BORNE);
    }

    @Transactional
    public LedgerDtos.MonthLedgerResponse getMonthLedger(
            Long bookId, Integer year, Integer month, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId,
            Integer page, Integer pageSize, String memberView) {
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int targetYear = year != null ? year : (date != null ? date.getYear() : today.getYear());
        int targetMonth = month != null ? month : (date != null ? date.getMonthValue() : today.getMonthValue());
        LedgerSupport.validateYearMonth(targetYear, targetMonth);

        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        Long effectiveMemberId = book.isPersonal() ? null : memberId;
        String normalizedView = LedgerSupport.normalizeMemberView(memberView);

        List<LedgerEntry> allMonthEntries = repository
                .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, targetMonth);

        List<LedgerDtos.MemberStat> memberStats = support.buildMemberStats(book, allMonthEntries);

        List<LedgerEntry> scopedEntries = LedgerSupport.scopeEntriesForMember(allMonthEntries, effectiveMemberId, normalizedView);

        BigDecimal totalExpense = BigDecimal.ZERO;
        BigDecimal totalIncome = BigDecimal.ZERO;
        Map<LocalDate, BigDecimal[]> dailyMap = new TreeMap<>();

        for (LedgerEntry entry : scopedEntries) {
            BigDecimal[] bucket = dailyMap.computeIfAbsent(
                    entry.getEntryDate(),
                    k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO}
            );
            bucket[2] = bucket[2].add(BigDecimal.ONE);
            if (entry.isExcludedFromSummary()) {
                continue;
            }
            BigDecimal viewAmt = LedgerSupport.resolveEntryAmountForView(entry, effectiveMemberId, normalizedView);
            if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                totalIncome = totalIncome.add(viewAmt);
                bucket[1] = bucket[1].add(viewAmt);
            } else {
                totalExpense = totalExpense.add(viewAmt);
                bucket[0] = bucket[0].add(viewAmt);
            }
        }

        List<LedgerDtos.DailySummary> dailySummaries = dailyMap.entrySet().stream()
                .map(e -> new LedgerDtos.DailySummary(
                        e.getKey().toString(),
                        e.getKey().getDayOfMonth(),
                        LedgerSupport.scale(e.getValue()[0]),
                        LedgerSupport.scale(e.getValue()[1]),
                        e.getValue()[2].intValue()
                ))
                .toList();

        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(book.getId());
        List<LedgerEntry> filtered = LedgerSupport.filterEntries(scopedEntries, date, type, categoryKey, keyword, customs);
        LedgerSupport.PageSlice<LedgerEntry> slice = LedgerSupport.paginate(filtered, page, pageSize, MAX_MONTH_PAGE_SIZE);

        support.enrichEntries(slice.items(), access, accountId, customs, effectiveMemberId, normalizedView);

        String defaultCalcName = bookService.resolveCalculatorName(book.getDefaultCalculatorId());
        Long defaultCalcId = defaultCalcName != null ? book.getDefaultCalculatorId() : null;
        LedgerDtos.BudgetSummary budget = budgetService.buildBudgetSummary(book.getId(), targetYear, targetMonth, allMonthEntries);
        int pendingRecurring = templateService.countPendingRecurring(book.getId(), accountId, targetYear, targetMonth);

        List<LedgerDtos.NoSpendCheckinItem> noSpendCheckins = checkinService.listMonthCheckins(accountId, book.getId(), targetYear, targetMonth);
        LedgerCheckinService.StreakSnapshot streakSnapshot = checkinService.computeSnapshot(accountId, book.getId(), targetYear, targetMonth);

        return new LedgerDtos.MonthLedgerResponse(
                book.getId(),
                book.getName(),
                book.isPersonal(),
                access.currentRole(),
                defaultCalcId,
                defaultCalcName,
                targetYear,
                targetMonth,
                LedgerSupport.scale(totalExpense),
                LedgerSupport.scale(totalIncome),
                LedgerSupport.scale(totalIncome.subtract(totalExpense)),
                scopedEntries.size(),
                dailySummaries,
                memberStats,
                slice.items(),
                budget,
                pendingRecurring,
                slice.total(),
                slice.page(),
                slice.pageSize(),
                slice.hasMore(),
                noSpendCheckins,
                streakSnapshot.streakDays(),
                streakSnapshot.ledgerDaysCount(),
                streakSnapshot.todayNoSpendCheckedIn()
        );
    }

    /**
     * 统计下钻专用分页接口：支持单月（month != null）与全年（month == null）一次请求分页拉取，
     * 避免年度下钻在前端并发 12 次月度接口造成卡顿与流量浪费。
     */
    @Transactional
    public LedgerDtos.DrilldownResponse getDrilldownEntries(
            Long bookId, Integer year, Integer month, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId,
            Integer page, Integer pageSize) {
        return getDrilldownEntries(bookId, year, month, date, type, categoryKey, keyword, memberId, page, pageSize, LedgerSupport.VIEW_BORNE);
    }

    @Transactional
    public LedgerDtos.DrilldownResponse getDrilldownEntries(
            Long bookId, Integer year, Integer month, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId,
            Integer page, Integer pageSize, String memberView) {
        return getDrilldownEntries(bookId, year, month, false, date, type, categoryKey, keyword, memberId, page, pageSize, memberView);
    }

    @Transactional
    public LedgerDtos.DrilldownResponse getDrilldownEntries(
            Long bookId, Integer year, Integer month, Boolean allTime, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId,
            Integer page, Integer pageSize, String memberView) {
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int targetYear = year != null ? year : (date != null ? date.getYear() : today.getYear());
        if (targetYear < 2000 || targetYear > 2100) {
            throw new IllegalArgumentException("年份无效");
        }
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        Long effectiveMemberId = book.isPersonal() ? null : memberId;
        String normalizedView = LedgerSupport.normalizeMemberView(memberView);

        List<LedgerEntry> rawEntries;
        if (Boolean.TRUE.equals(allTime)) {
            rawEntries = repository.findByBookIdOrderByEntryDateDescIdDesc(book.getId());
        } else if (month != null) {
            LedgerSupport.validateYearMonth(targetYear, month);
            rawEntries = repository.findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, month);
        } else {
            rawEntries = repository.findByBookIdAndYearOrderByEntryDateDescIdDesc(book.getId(), targetYear);
        }

        List<LedgerEntry> memberScoped = LedgerSupport.scopeEntriesForMember(rawEntries, effectiveMemberId, normalizedView);

        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(book.getId());
        List<LedgerEntry> filtered = LedgerSupport.filterEntries(memberScoped, date, type, categoryKey, keyword, customs);

        BigDecimal totalExpense = LedgerSupport.scale(
                LedgerSupport.sumByType(filtered, LedgerCategoryCatalog.TYPE_EXPENSE, effectiveMemberId, normalizedView));
        BigDecimal totalIncome = LedgerSupport.scale(
                LedgerSupport.sumByType(filtered, LedgerCategoryCatalog.TYPE_INCOME, effectiveMemberId, normalizedView));

        int requestedPage = page != null ? page : 1;
        int requestedPageSize = pageSize != null ? pageSize : 30;
        LedgerSupport.PageSlice<LedgerEntry> slice = LedgerSupport.paginate(
                filtered, requestedPage, requestedPageSize, MAX_DRILLDOWN_PAGE_SIZE);
        support.enrichEntries(slice.items(), access, accountId, customs, effectiveMemberId, normalizedView);

        return new LedgerDtos.DrilldownResponse(
                book.getId(),
                targetYear,
                month,
                slice.total(),
                totalExpense,
                totalIncome,
                slice.page(),
                slice.pageSize(),
                slice.hasMore(),
                slice.items()
        );
    }

    private void applyRequest(LedgerEntry entry, LedgerDtos.EntryRequest request, List<LedgerCustomCategory> customs) {
        if (request == null || request.getAmount() == null || request.getAmount().signum() <= 0) {
            throw new IllegalArgumentException("金额必须大于 0");
        }
        String type = LedgerCategoryCatalog.normalizeType(request.getType());
        LedgerCategoryCatalog.Category category = LedgerCategoryCatalog.resolve(
                type, request.getCategoryKey(), request.getCategoryName(), customs);
        LocalDate date = request.getEntryDate() != null ? request.getEntryDate() : LocalDate.now(LedgerSupport.CHINA_ZONE);

        entry.setType(type);
        entry.setAmount(LedgerSupport.scale(request.getAmount()));
        entry.setCategoryKey(category.key());
        entry.setCategoryName(category.name());
        entry.setCategoryEmoji(request.getCategoryEmoji() != null && !request.getCategoryEmoji().isBlank()
                ? LedgerSupport.trimToMax(request.getCategoryEmoji(), 16)
                : category.emoji());
        String title = request.getTitle() != null && !request.getTitle().isBlank()
                ? request.getTitle().trim()
                : category.name();
        entry.setTitle(LedgerSupport.trimToMax(title, 100));
        entry.setNote(LedgerSupport.trimToMax(request.getNote(), 300));
        entry.setEntryDate(date);
        entry.setYear(date.getYear());
        entry.setMonth(date.getMonthValue());
        entry.setPaymentMethod(LedgerCategoryCatalog.normalizePaymentMethod(request.getPaymentMethod()));
        entry.setSourceType(LedgerSupport.normalizeSourceType(request.getSourceType()));
        entry.setRawInput(LedgerSupport.trimToMax(request.getRawInput(), 500));
        boolean exclSummary = Boolean.TRUE.equals(request.getExcludeFromSummary());
        boolean exclBudget = !LedgerCategoryCatalog.TYPE_INCOME.equals(type)
                && (exclSummary || Boolean.TRUE.equals(request.getExcludeFromBudget()));
        entry.setExcludeFromSummary(exclSummary);
        entry.setExcludeFromBudget(exclBudget);
    }
}
