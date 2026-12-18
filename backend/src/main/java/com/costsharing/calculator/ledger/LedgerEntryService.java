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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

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
        List<LedgerEntry> saved = repository.saveAll(entries);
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
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(access.book().getId());
        applyRequest(entry, request, customs);
        LedgerEntry saved = repository.save(entry);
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
     * 将分账计算结果按成员映射原子回写到指定记账本（可选冲销/替换原垫付流水），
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

        // 3. 校验待替换的原垫付记录归属与权限
        List<LedgerEntry> toDelete = new ArrayList<>();
        Set<Long> toDeleteIds = new HashSet<>();
        Set<Long> replacedPayerIds = new HashSet<>();
        BigDecimal replacedTotal = BigDecimal.ZERO;
        if (request.getReplaceSourceEntryIds() != null && !request.getReplaceSourceEntryIds().isEmpty()) {
            List<LedgerEntry> candidates = repository.findAllById(request.getReplaceSourceEntryIds());
            for (LedgerEntry src : candidates) {
                LedgerBookService.AccessibleBook srcAccess = support.resolveEntryAccess(src, currentAccountId);
                if (!srcAccess.isOwner() && !Objects.equals(src.getAccountId(), currentAccountId)) {
                    throw new AccessException(403, "仅记账人本人或账本创建者可替换原垫付记录");
                }
                toDelete.add(src);
                toDeleteIds.add(src.getId());
                replacedPayerIds.add(src.getAccountId());
                if (src.getAmount() != null) {
                    replacedTotal = replacedTotal.add(src.getAmount());
                }
            }
        }

        // 4. 防重复同步校验：仅当关联了已保存分账单时，若目标账本已存在该 billId 的其他已同步记录则拒绝重复写入
        if (request.getBillId() != null) {
            List<LedgerEntry> existingLinked = repository.findByBookIdAndLinkedBillId(book.getId(), request.getBillId());
            boolean alreadySynced = existingLinked.stream().anyMatch(e -> !toDeleteIds.contains(e.getId()));
            if (alreadySynced) {
                throw new IllegalArgumentException("该分账账单已同步到「" + book.getName() + "」，请勿重复写入");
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
                : (replacedTotal.signum() > 0 ? LedgerSupport.scale(replacedTotal) : null);

        // 6. 原子删除原垫付记录并写入各成员实际承担支出
        if (!toDelete.isEmpty()) {
            repository.deleteAll(toDelete);
            repository.flush();
        }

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
            if (!toDelete.isEmpty() && replacedPayerIds.contains(targetAccId)) {
                noteParts.add("已替换原垫付");
            }
            entry.setNote(LedgerSupport.trimToMax(String.join(" · ", noteParts), 300));
            created.add(entry);
        }

        List<LedgerEntry> saved = repository.saveAll(created);
        support.enrichEntries(saved, access, currentAccountId, customs);
        publishSharedEntriesEventIfNeeded(book, currentAccountId, saved);
        log.info("分账结果回写记账本成功: bookId={}, billId={}, replaced={}, created={}",
                book.getId(), request.getBillId(), toDelete.size(), saved.size());
        return new LedgerDtos.ApplySplitResultResponse(book.getId(), book.getName(), toDelete.size(), saved);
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
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int targetYear = year != null ? year : (date != null ? date.getYear() : today.getYear());
        int targetMonth = month != null ? month : (date != null ? date.getMonthValue() : today.getMonthValue());
        LedgerSupport.validateYearMonth(targetYear, targetMonth);

        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();

        List<LedgerEntry> allMonthEntries = repository
                .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, targetMonth);

        List<LedgerDtos.MemberStat> memberStats = support.buildMemberStats(book, allMonthEntries);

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
                        LedgerSupport.scale(e.getValue()[0]),
                        LedgerSupport.scale(e.getValue()[1]),
                        e.getValue()[2].intValue()
                ))
                .toList();

        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(book.getId());
        List<LedgerEntry> filtered = LedgerSupport.filterEntries(scopedEntries, date, type, categoryKey, keyword, customs);
        LedgerSupport.PageSlice<LedgerEntry> slice = LedgerSupport.paginate(filtered, page, pageSize, MAX_MONTH_PAGE_SIZE);

        support.enrichEntries(slice.items(), access, accountId, customs);

        String defaultCalcName = bookService.resolveCalculatorName(book.getDefaultCalculatorId());
        Long defaultCalcId = defaultCalcName != null ? book.getDefaultCalculatorId() : null;
        LedgerDtos.BudgetSummary budget = budgetService.buildBudgetSummary(book.getId(), targetYear, targetMonth, allMonthEntries);
        int pendingRecurring = templateService.countPendingRecurring(book.getId(), accountId, targetYear, targetMonth);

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
                slice.hasMore()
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
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int targetYear = year != null ? year : (date != null ? date.getYear() : today.getYear());
        if (targetYear < 2000 || targetYear > 2100) {
            throw new IllegalArgumentException("年份无效");
        }
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        Long effectiveMemberId = book.isPersonal() ? null : memberId;

        List<LedgerEntry> rawEntries;
        if (month != null) {
            LedgerSupport.validateYearMonth(targetYear, month);
            rawEntries = repository.findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, month);
        } else {
            rawEntries = repository.findByBookIdAndYearOrderByEntryDateDescIdDesc(book.getId(), targetYear);
        }

        List<LedgerEntry> memberScoped = effectiveMemberId == null
                ? rawEntries
                : rawEntries.stream().filter(e -> Objects.equals(e.getAccountId(), effectiveMemberId)).toList();

        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(book.getId());
        List<LedgerEntry> filtered = LedgerSupport.filterEntries(memberScoped, date, type, categoryKey, keyword, customs);

        BigDecimal totalExpense = LedgerSupport.scale(LedgerSupport.sumByType(filtered, LedgerCategoryCatalog.TYPE_EXPENSE));
        BigDecimal totalIncome = LedgerSupport.scale(LedgerSupport.sumByType(filtered, LedgerCategoryCatalog.TYPE_INCOME));

        int requestedPage = page != null ? page : 1;
        int requestedPageSize = pageSize != null ? pageSize : 30;
        LedgerSupport.PageSlice<LedgerEntry> slice = LedgerSupport.paginate(
                filtered, requestedPage, requestedPageSize, MAX_DRILLDOWN_PAGE_SIZE);
        support.enrichEntries(slice.items(), access, accountId, customs);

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
    }
}
