package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.CurrentAccount;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 跨账本批量复制导入 / 移动迁移服务（支持两层去重、自定义分类自动同步与已结清月份温和提示）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerTransferService {

    public static final String MODE_COPY = "COPY";
    public static final String MODE_MOVE = "MOVE";

    public static final String STATUS_READY = "READY";
    public static final String STATUS_EXACT_DUPLICATE = "EXACT_DUPLICATE";
    public static final String STATUS_SUSPECTED_DUPLICATE = "SUSPECTED_DUPLICATE";
    public static final String STATUS_BLOCKED = "BLOCKED";

    private static final int MAX_BATCH_SIZE = 200;
    private static final int MAX_CUSTOM_CATEGORIES_PER_BOOK = 40;

    private final LedgerEntryRepository entryRepository;
    private final LedgerBookService bookService;
    private final LedgerCustomCategoryRepository customCategoryRepository;
    private final LedgerSettlementRepository settlementRepository;
    private final LedgerWalletService walletService;

    private record AnalyzedItem(
            LedgerEntry entry,
            Long rootOriginId,
            BigDecimal transferAmount,
            boolean splitShareApplied,
            LedgerEntry existingToUpdate,
            String status,
            String reason,
            LedgerEntry matchedTarget
    ) {}

    private record ResolvedCategory(String key, String name, String emoji) {}

    @Transactional
    public LedgerDtos.TransferPreviewResponse preview(LedgerDtos.TransferEntriesRequest request) {
        String mode = normalizeMode(request.getMode());
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook sourceAccess = bookService.resolveAccessibleBook(request.getSourceBookId());
        LedgerBookService.AccessibleBook targetAccess = bookService.resolveAccessibleBook(request.getTargetBookId());
        LedgerBook sourceBook = sourceAccess.book();
        LedgerBook targetBook = targetAccess.book();
        validateDistinctBooks(sourceBook, targetBook);

        List<LedgerEntry> sourceEntries = loadSourceEntries(sourceBook, accountId, request.getEntryIds());
        List<LedgerCustomCategory> sourceCustoms = customCategoryRepository.findByBookIdOrderByIdAsc(sourceBook.getId());
        List<LedgerCustomCategory> targetCustoms = customCategoryRepository.findByBookIdOrderByIdAsc(targetBook.getId());

        List<AnalyzedItem> analyzed = analyzeEntries(sourceEntries, targetBook, accountId, mode, sourceCustoms, targetCustoms);

        int readyCount = 0;
        int exactDupCount = 0;
        int suspectedDupCount = 0;
        int blockedCount = 0;
        BigDecimal readyExpense = BigDecimal.ZERO;
        BigDecimal readyIncome = BigDecimal.ZERO;

        List<LedgerDtos.TransferPreviewItem> itemViews = new ArrayList<>();
        List<LedgerEntry> potentialTransferEntries = new ArrayList<>();

        for (AnalyzedItem item : analyzed) {
            LedgerEntry e = item.entry();
            BigDecimal itemAmt = item.transferAmount() != null ? item.transferAmount() : LedgerSupport.scale(e.getAmount());
            switch (item.status()) {
                case STATUS_READY -> {
                    readyCount++;
                    if (LedgerCategoryCatalog.TYPE_INCOME.equals(e.getType())) {
                        readyIncome = readyIncome.add(itemAmt);
                    } else {
                        readyExpense = readyExpense.add(itemAmt);
                    }
                    potentialTransferEntries.add(e);
                }
                case STATUS_EXACT_DUPLICATE -> exactDupCount++;
                case STATUS_SUSPECTED_DUPLICATE -> {
                    suspectedDupCount++;
                    potentialTransferEntries.add(e);
                }
                default -> blockedCount++;
            }
            itemViews.add(new LedgerDtos.TransferPreviewItem(
                    e.getId(),
                    e.getTitle(),
                    e.getCategoryKey(),
                    e.getCategoryName(),
                    e.getType(),
                    LedgerSupport.scale(itemAmt),
                    e.getEntryDate(),
                    item.status(),
                    item.reason(),
                    toMatchedEntry(item.matchedTarget())
            ));
        }

        List<String> syncCategoryNames = collectMissingCustomCategoryNames(potentialTransferEntries, sourceCustoms, targetCustoms);
        List<String> settledWarnings = new ArrayList<>(collectSettledMonthWarnings(sourceBook, targetBook, mode, potentialTransferEntries));
        if (MODE_MOVE.equals(mode) && potentialTransferEntries.stream().anyMatch(LedgerEntry::isWalletFunded)) {
            settledWarnings.add("所选记录含从原账本攒钱荷包支取的流水，移出后将自动解绑并退回原荷包余额");
        }

        return new LedgerDtos.TransferPreviewResponse(
                sourceBook.getId(),
                sourceBook.getName(),
                targetBook.getId(),
                targetBook.getName(),
                targetBook.isPersonal(),
                mode,
                sourceEntries.size(),
                readyCount,
                exactDupCount,
                suspectedDupCount,
                blockedCount,
                LedgerSupport.scale(readyExpense),
                LedgerSupport.scale(readyIncome),
                syncCategoryNames,
                settledWarnings,
                itemViews
        );
    }

    @Transactional
    public LedgerDtos.TransferExecuteResponse execute(LedgerDtos.TransferEntriesRequest request) {
        String mode = normalizeMode(request.getMode());
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook sourceAccess = bookService.resolveAccessibleBook(request.getSourceBookId());
        LedgerBookService.AccessibleBook targetAccess = bookService.resolveAccessibleBook(request.getTargetBookId());
        LedgerBook sourceBook = sourceAccess.book();
        LedgerBook targetBook = targetAccess.book();
        validateDistinctBooks(sourceBook, targetBook);

        // 按账本 ID 升序加锁，避免双向并发转入死锁
        Long firstLock = Math.min(sourceBook.getId(), targetBook.getId());
        Long secondLock = Math.max(sourceBook.getId(), targetBook.getId());
        bookService.lockBook(firstLock);
        bookService.lockBook(secondLock);

        List<LedgerEntry> sourceEntries = loadSourceEntries(sourceBook, accountId, request.getEntryIds());
        List<LedgerCustomCategory> sourceCustoms = customCategoryRepository.findByBookIdOrderByIdAsc(sourceBook.getId());
        List<LedgerCustomCategory> targetCustoms = new ArrayList<>(customCategoryRepository.findByBookIdOrderByIdAsc(targetBook.getId()));
        List<AnalyzedItem> analyzed = analyzeEntries(sourceEntries, targetBook, accountId, mode, sourceCustoms, targetCustoms);

        Set<Long> forceIds = request.getForceEntryIds() == null
                ? Set.of()
                : new HashSet<>(request.getForceEntryIds());
        boolean includeNote = request.getIncludeNote() == null || Boolean.TRUE.equals(request.getIncludeNote());

        int movedCount = 0;
        int copiedCount = 0;
        int skippedExactCount = 0;
        int skippedSuspectedCount = 0;
        int blockedCount = 0;
        int[] syncedCategoryCounter = new int[]{0};

        Map<String, LedgerCustomCategory> sourceCustomByKey = sourceCustoms.stream()
                .collect(Collectors.toMap(LedgerCustomCategory::getCategoryKey, Function.identity(), (a, b) -> a));
        Map<Long, String> payerNames = bookService.resolveAccountNames(
                sourceEntries.stream().map(LedgerEntry::getAccountId).filter(Objects::nonNull).collect(Collectors.toSet()));

        List<LedgerEntry> toSave = new ArrayList<>();

        for (AnalyzedItem item : analyzed) {
            LedgerEntry src = item.entry();
            if (STATUS_BLOCKED.equals(item.status())) {
                blockedCount++;
                continue;
            }
            if (STATUS_EXACT_DUPLICATE.equals(item.status())) {
                skippedExactCount++;
                continue;
            }
            if (STATUS_SUSPECTED_DUPLICATE.equals(item.status()) && !forceIds.contains(src.getId())) {
                skippedSuspectedCount++;
                continue;
            }

            ResolvedCategory targetCat = resolveOrSyncTargetCategory(
                    src, targetBook.getId(), sourceCustomByKey, targetCustoms, syncedCategoryCounter);
            Long rootOriginId = item.rootOriginId();
            BigDecimal finalAmt = item.transferAmount() != null
                    ? LedgerSupport.scale(item.transferAmount())
                    : LedgerSupport.scale(src.getAmount());

            if (MODE_MOVE.equals(mode)) {
                if (src.isWalletFunded()) {
                    walletService.unlinkEntryWallet(src);
                }
                src.setBookId(targetBook.getId());
                src.setOriginEntryId(rootOriginId);
                src.setCategoryKey(targetCat.key());
                src.setCategoryName(targetCat.name());
                src.setCategoryEmoji(targetCat.emoji());
                if (!includeNote) {
                    src.setNote(null);
                }
                if (!targetBook.isPersonal()) {
                    src.setRawInput(null);
                }
                toSave.add(src);
                movedCount++;
            } else {
                if (src.getOriginEntryId() == null) {
                    src.setOriginEntryId(rootOriginId);
                    toSave.add(src);
                }
                LedgerEntry copy = item.existingToUpdate() != null ? item.existingToUpdate() : new LedgerEntry();
                copy.setBookId(targetBook.getId());
                copy.setAccountId(accountId);
                copy.setType(src.getType());
                copy.setAmount(finalAmt);
                copy.setCategoryKey(targetCat.key());
                copy.setCategoryName(targetCat.name());
                copy.setCategoryEmoji(targetCat.emoji());
                copy.setTitle(src.getTitle());
                String resolvedNote = includeNote ? src.getNote() : null;
                if (item.splitShareApplied()) {
                    String payerLabel = payerNames.getOrDefault(src.getAccountId(), "成员");
                    String shareTag = "来自「" + sourceBook.getName() + "」分账实担（原账 ¥"
                            + LedgerSupport.scale(src.getAmount()) + " · " + payerLabel + "垫付）";
                    resolvedNote = (resolvedNote != null && !resolvedNote.isBlank())
                            ? LedgerSupport.trimToMax(resolvedNote.trim() + " · " + shareTag, 300)
                            : LedgerSupport.trimToMax(shareTag, 300);
                }
                copy.setNote(resolvedNote);
                copy.setEntryDate(src.getEntryDate());
                copy.setYear(src.getYear());
                copy.setMonth(src.getMonth());
                copy.setPaymentMethod(src.getPaymentMethod());
                copy.setSourceType(src.getSourceType());
                copy.setRawInput(targetBook.isPersonal() && Objects.equals(src.getAccountId(), accountId) ? src.getRawInput() : null);
                copy.setLinkedBillId(item.splitShareApplied() ? src.getLinkedBillId() : null);
                copy.setLinkedCalculatorId(item.splitShareApplied() ? src.getLinkedCalculatorId() : null);
                copy.setLinkedCalculatorName(item.splitShareApplied() ? src.getLinkedCalculatorName() : null);
                copy.setSplitSynced(item.splitShareApplied());
                copy.setWalletId(null);
                copy.setWalletName(null);
                copy.setExcludeFromSummary(src.isExcludedFromSummary());
                copy.setExcludeFromBudget(src.isExcludedFromBudget());
                copy.setOriginEntryId(rootOriginId);
                toSave.add(copy);
                copiedCount++;
            }
        }

        if (!toSave.isEmpty()) {
            entryRepository.saveAll(toSave);
        }

        int transferredCount = movedCount + copiedCount;
        log.info("跨账本批量转入完成: mode={}, sourceBookId={}, targetBookId={}, accountId={}, moved={}, copied={}, skipExact={}, skipSuspected={}, blocked={}, syncedCats={}",
                mode, sourceBook.getId(), targetBook.getId(), accountId,
                movedCount, copiedCount, skippedExactCount, skippedSuspectedCount, blockedCount, syncedCategoryCounter[0]);

        return new LedgerDtos.TransferExecuteResponse(
                sourceBook.getId(),
                targetBook.getId(),
                targetBook.getName(),
                mode,
                transferredCount,
                movedCount,
                copiedCount,
                skippedExactCount,
                skippedSuspectedCount,
                blockedCount,
                syncedCategoryCounter[0]
        );
    }

    private List<AnalyzedItem> analyzeEntries(
            List<LedgerEntry> sourceEntries,
            LedgerBook targetBook,
            Long accountId,
            String mode,
            List<LedgerCustomCategory> sourceCustoms,
            List<LedgerCustomCategory> targetCustoms) {
        if (sourceEntries.isEmpty()) {
            return List.of();
        }

        boolean copySplitShareToPersonal = MODE_COPY.equals(mode) && targetBook.isPersonal();

        Set<Long> candidateOrigins = new HashSet<>();
        Set<LocalDate> candidateDates = new HashSet<>();
        for (LedgerEntry e : sourceEntries) {
            boolean eligibleBySplit = copySplitShareToPersonal && e.hasSplitShares()
                    && e.shareAmountFor(accountId).signum() > 0;
            if (Objects.equals(e.getAccountId(), accountId) || eligibleBySplit) {
                candidateOrigins.add(e.getOriginEntryId() != null ? e.getOriginEntryId() : e.getId());
                if (e.getEntryDate() != null) {
                    candidateDates.add(e.getEntryDate());
                }
            }
        }

        Map<Long, LedgerEntry> targetByOrigin = new HashMap<>();
        if (!candidateOrigins.isEmpty()) {
            for (LedgerEntry existing : entryRepository.findByBookIdAndOriginEntryIdIn(targetBook.getId(), candidateOrigins)) {
                if (existing.getOriginEntryId() != null) {
                    targetByOrigin.putIfAbsent(existing.getOriginEntryId(), existing);
                }
            }
            // 兼容源记录首次未回填 originEntryId 的极端场景（目标账本直接存在 id == rootOriginId 的记录）
            for (LedgerEntry existing : entryRepository.findAllById(candidateOrigins)) {
                if (Objects.equals(existing.getBookId(), targetBook.getId())) {
                    targetByOrigin.putIfAbsent(existing.getId(), existing);
                }
            }
        }

        Map<LocalDate, List<LedgerEntry>> targetByDate = new HashMap<>();
        if (!candidateDates.isEmpty()) {
            for (LedgerEntry existing : entryRepository.findByBookIdAndAccountIdAndEntryDateIn(
                    targetBook.getId(), accountId, candidateDates)) {
                targetByDate.computeIfAbsent(existing.getEntryDate(), k -> new ArrayList<>()).add(existing);
            }
        }

        Set<Long> seenOriginsInBatch = new HashSet<>();
        List<AnalyzedItem> result = new ArrayList<>();

        for (LedgerEntry entry : sourceEntries) {
            Long rootOriginId = entry.getOriginEntryId() != null ? entry.getOriginEntryId() : entry.getId();
            BigDecimal baseAmt = LedgerSupport.scale(entry.getAmount());

            if (MODE_MOVE.equals(mode) && (entry.getLinkedBillId() != null || entry.hasSplitShares())) {
                result.add(new AnalyzedItem(entry, rootOriginId, baseAmt, false, null, STATUS_BLOCKED,
                        "已关联分账账单，不支持移出原账本；可切换为「复制到目标账本」", null));
                continue;
            }

            boolean useMySplitShare = copySplitShareToPersonal && entry.hasSplitShares();
            BigDecimal transferAmt = baseAmt;
            if (useMySplitShare) {
                BigDecimal myShare = entry.shareAmountFor(accountId);
                if (myShare.signum() <= 0) {
                    result.add(new AnalyzedItem(entry, rootOriginId, BigDecimal.ZERO.setScale(2), true, null, STATUS_BLOCKED,
                            "分账后本人无需承担此笔（实担 ¥0.00），已自动跳过", null));
                    continue;
                }
                transferAmt = myShare;
            } else if (!Objects.equals(entry.getAccountId(), accountId)) {
                String msg = targetBook.isPersonal() && MODE_COPY.equals(mode)
                        ? "该笔为同伴录入且尚未分账，分账回写后即可按本人实担转入"
                        : "仅支持转入本人录入的记录";
                result.add(new AnalyzedItem(entry, rootOriginId, baseAmt, false, null, STATUS_BLOCKED, msg, null));
                continue;
            }

            if (!seenOriginsInBatch.add(rootOriginId)) {
                result.add(new AnalyzedItem(entry, rootOriginId, transferAmt, useMySplitShare, null, STATUS_EXACT_DUPLICATE,
                        "本次勾选包含同源重复记录，已自动跳过", null));
                continue;
            }

            LedgerEntry exactHit = targetByOrigin.get(rootOriginId);
            if (exactHit != null) {
                // 若此前在分账前曾把全额垫付转入过个人账本，而现在已分账出了本人实担额（金额有变化），支持原位更新为实担额
                if (useMySplitShare && exactHit.getAmount() != null
                        && LedgerSupport.scale(exactHit.getAmount()).compareTo(transferAmt) != 0) {
                    result.add(new AnalyzedItem(entry, rootOriginId, transferAmt, true, exactHit, STATUS_READY, null, null));
                    continue;
                }
                result.add(new AnalyzedItem(entry, rootOriginId, transferAmt, useMySplitShare, null, STATUS_EXACT_DUPLICATE,
                        "目标账本已存在同一笔记录，已自动跳过", exactHit));
                continue;
            }

            LedgerEntry suspectedHit = findSuspectedDuplicate(entry, transferAmt, targetByDate.get(entry.getEntryDate()));
            if (suspectedHit != null) {
                result.add(new AnalyzedItem(entry, rootOriginId, transferAmt, useMySplitShare, null, STATUS_SUSPECTED_DUPLICATE,
                        "目标账本已有同日同金额相似记录，默认跳过，可勾选仍转入", suspectedHit));
                continue;
            }

            result.add(new AnalyzedItem(entry, rootOriginId, transferAmt, useMySplitShare, null, STATUS_READY, null, null));
        }
        return result;
    }

    private LedgerEntry findSuspectedDuplicate(LedgerEntry source, BigDecimal compareAmount, List<LedgerEntry> sameDayTargets) {
        if (sameDayTargets == null || sameDayTargets.isEmpty()) return null;
        BigDecimal targetAmt = compareAmount != null ? compareAmount : source.getAmount();
        for (LedgerEntry candidate : sameDayTargets) {
            if (!Objects.equals(source.getType(), candidate.getType())) continue;
            if (targetAmt == null || candidate.getAmount() == null) continue;
            if (targetAmt.compareTo(candidate.getAmount()) != 0) continue;

            boolean similarTitle = titlesSimilar(source.getTitle(), candidate.getTitle());
            boolean sameCat = Objects.equals(source.getCategoryKey(), candidate.getCategoryKey())
                    || (source.getCategoryName() != null && source.getCategoryName().equals(candidate.getCategoryName()));
            if (similarTitle || sameCat) {
                return candidate;
            }
        }
        return null;
    }

    private boolean titlesSimilar(String a, String b) {
        String na = normalizeTitle(a);
        String nb = normalizeTitle(b);
        if (na.isEmpty() || nb.isEmpty()) return false;
        if (na.equals(nb)) return true;
        return na.length() >= 2 && nb.length() >= 2 && (na.contains(nb) || nb.contains(na));
    }

    private String normalizeTitle(String raw) {
        if (raw == null) return "";
        return raw.trim().toLowerCase(Locale.ROOT).replaceAll("[\\s\\p{Punct}，。、：；！？（）()【】\\[\\]]+", "");
    }

    private List<String> collectMissingCustomCategoryNames(
            List<LedgerEntry> entries,
            List<LedgerCustomCategory> sourceCustoms,
            List<LedgerCustomCategory> targetCustoms) {
        if (entries.isEmpty()) return List.of();
        Map<String, LedgerCustomCategory> sourceCustomByKey = sourceCustoms.stream()
                .collect(Collectors.toMap(LedgerCustomCategory::getCategoryKey, Function.identity(), (a, b) -> a));

        LinkedHashSet<String> toSync = new LinkedHashSet<>();
        for (LedgerEntry e : entries) {
            String type = LedgerCategoryCatalog.normalizeType(e.getType());
            if (LedgerCategoryCatalog.findSystemCategory(type, e.getCategoryKey()) != null) {
                continue;
            }
            LedgerCustomCategory srcCustom = sourceCustomByKey.get(e.getCategoryKey());
            if (srcCustom == null) continue;

            boolean isGroup = LedgerCategoryCatalog.isCustomGroup(srcCustom);
            if (!isGroup && srcCustom.getParentKey() != null
                    && srcCustom.getParentKey().startsWith(LedgerCategoryCatalog.CUSTOM_GROUP_KEY_PREFIX)) {
                LedgerCustomCategory srcParent = sourceCustomByKey.get(srcCustom.getParentKey());
                if (srcParent != null && findTargetCustom(targetCustoms, type, srcParent.getName(), true) == null) {
                    toSync.add(srcParent.getName());
                }
            }
            if (findTargetCustom(targetCustoms, type, srcCustom.getName(), isGroup) == null) {
                toSync.add(srcCustom.getName());
            }
        }
        return new ArrayList<>(toSync);
    }

    private ResolvedCategory resolveOrSyncTargetCategory(
            LedgerEntry src,
            Long targetBookId,
            Map<String, LedgerCustomCategory> sourceCustomByKey,
            List<LedgerCustomCategory> targetCustoms,
            int[] syncedCategoryCounter) {
        String type = LedgerCategoryCatalog.normalizeType(src.getType());
        LedgerCategoryCatalog.Category builtIn = LedgerCategoryCatalog.findSystemCategory(type, src.getCategoryKey());
        if (builtIn != null) {
            return new ResolvedCategory(builtIn.key(), builtIn.name(), builtIn.emoji());
        }

        LedgerCustomCategory srcCustom = sourceCustomByKey.get(src.getCategoryKey());
        if (srcCustom != null) {
            boolean isGroup = LedgerCategoryCatalog.isCustomGroup(srcCustom);
            LedgerCustomCategory matched = findTargetCustom(targetCustoms, type, srcCustom.getName(), isGroup);
            if (matched != null) {
                return new ResolvedCategory(matched.getCategoryKey(), matched.getName(), "🏷️");
            }

            // 如果源自定义子类归属源账本的自定义一级大类，先自动在目标账本匹配或创建该一级大类
            String targetParentKey;
            if (isGroup) {
                targetParentKey = LedgerCategoryCatalog.CUSTOM_GROUP_PARENT_SENTINEL;
            } else if (srcCustom.getParentKey() != null
                    && srcCustom.getParentKey().startsWith(LedgerCategoryCatalog.CUSTOM_GROUP_KEY_PREFIX)) {
                LedgerCustomCategory srcParent = sourceCustomByKey.get(srcCustom.getParentKey());
                if (srcParent != null) {
                    LedgerCustomCategory targetParent = findTargetCustom(targetCustoms, type, srcParent.getName(), true);
                    if (targetParent == null && targetCustoms.size() < MAX_CUSTOM_CATEGORIES_PER_BOOK) {
                        targetParent = createCustomInTarget(targetBookId, type, srcParent, true,
                                LedgerCategoryCatalog.CUSTOM_GROUP_PARENT_SENTINEL, targetCustoms, syncedCategoryCounter);
                    }
                    targetParentKey = targetParent != null
                            ? targetParent.getCategoryKey()
                            : (LedgerCategoryCatalog.TYPE_INCOME.equals(type)
                                    ? LedgerCategoryCatalog.DEFAULT_INCOME_GROUP_KEY
                                    : LedgerCategoryCatalog.DEFAULT_EXPENSE_GROUP_KEY);
                } else {
                    targetParentKey = LedgerCategoryCatalog.TYPE_INCOME.equals(type)
                            ? LedgerCategoryCatalog.DEFAULT_INCOME_GROUP_KEY
                            : LedgerCategoryCatalog.DEFAULT_EXPENSE_GROUP_KEY;
                }
            } else {
                LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.findParentGroup(
                        type, srcCustom.getParentKey(), targetCustoms);
                targetParentKey = parent.key();
            }

            if (targetCustoms.size() < MAX_CUSTOM_CATEGORIES_PER_BOOK) {
                LedgerCustomCategory created = createCustomInTarget(
                        targetBookId, type, srcCustom, isGroup, targetParentKey, targetCustoms, syncedCategoryCounter);
                return new ResolvedCategory(created.getCategoryKey(), created.getName(), "🏷️");
            }
        }

        // 兜底：若目标账本已存在同名自定义分类，直接复用；否则按系统默认目录解析
        LedgerCustomCategory byName = findTargetCustom(targetCustoms, type, src.getCategoryName(), false);
        if (byName != null) {
            return new ResolvedCategory(byName.getCategoryKey(), byName.getName(), "🏷️");
        }
        LedgerCategoryCatalog.Category fallback = LedgerCategoryCatalog.resolve(
                type, src.getCategoryKey(), src.getCategoryName(), targetCustoms);
        return new ResolvedCategory(fallback.key(), fallback.name(), fallback.emoji());
    }

    private LedgerCustomCategory createCustomInTarget(
            Long targetBookId,
            String type,
            LedgerCustomCategory sourceTemplate,
            boolean isGroup,
            String targetParentKey,
            List<LedgerCustomCategory> targetCustoms,
            int[] syncedCategoryCounter) {
        LedgerCustomCategory entity = new LedgerCustomCategory();
        entity.setBookId(targetBookId);
        entity.setType(type);
        String prefix = isGroup ? LedgerCategoryCatalog.CUSTOM_GROUP_KEY_PREFIX : "custom_";
        entity.setCategoryKey(prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
        entity.setParentKey(targetParentKey);
        entity.setName(sourceTemplate.getName());
        entity.setIconName(LedgerSupport.safeText(sourceTemplate.getIconName(), "tag", 32));
        entity.setColor(LedgerSupport.safeHexColor(sourceTemplate.getColor(), "#ff6b9d"));
        entity.setBgColor(LedgerSupport.safeHexColor(sourceTemplate.getBgColor(), "#fff0f6"));
        entity = customCategoryRepository.save(entity);
        targetCustoms.add(entity);
        syncedCategoryCounter[0]++;
        return entity;
    }

    private LedgerCustomCategory findTargetCustom(
            List<LedgerCustomCategory> targetCustoms, String type, String name, boolean isGroup) {
        if (name == null || name.isBlank()) return null;
        for (LedgerCustomCategory c : targetCustoms) {
            if (LedgerCategoryCatalog.isCustomGroup(c) != isGroup) continue;
            if (!type.equals(LedgerCategoryCatalog.normalizeType(c.getType()))) continue;
            if (name.equals(c.getName())) return c;
        }
        return null;
    }

    private List<String> collectSettledMonthWarnings(
            LedgerBook sourceBook, LedgerBook targetBook, String mode, List<LedgerEntry> entries) {
        if (entries.isEmpty()) return List.of();
        TreeSet<String> yearMonths = new TreeSet<>();
        for (LedgerEntry e : entries) {
            if (e.getYear() != null && e.getMonth() != null) {
                yearMonths.add(LedgerSupport.formatYearMonth(e.getYear(), e.getMonth()));
            }
        }
        List<String> warnings = new ArrayList<>();
        for (String ym : yearMonths) {
            String[] parts = ym.split("-");
            int y = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);
            if (!targetBook.isPersonal()) {
                boolean targetSettled = settlementRepository.findByBookIdAndYearAndMonth(targetBook.getId(), y, m)
                        .map(LedgerSettlement::isSettled)
                        .orElse(false);
                if (targetSettled) {
                    warnings.add("目标账本「" + targetBook.getName() + "」" + y + "年" + m + "月已结清，转入将更新该月统计（可自主确认继续）");
                }
            }
            if (MODE_MOVE.equals(mode) && !sourceBook.isPersonal()) {
                boolean sourceSettled = settlementRepository.findByBookIdAndYearAndMonth(sourceBook.getId(), y, m)
                        .map(LedgerSettlement::isSettled)
                        .orElse(false);
                if (sourceSettled) {
                    warnings.add("原账本「" + sourceBook.getName() + "」" + y + "年" + m + "月已结清，移出将影响该月统计（可自主确认继续）");
                }
            }
        }
        return warnings;
    }

    private List<LedgerEntry> loadSourceEntries(LedgerBook sourceBook, Long accountId, List<Long> entryIds) {
        if (entryIds == null || entryIds.isEmpty()) {
            throw new IllegalArgumentException("请至少选择一条记账记录");
        }
        LinkedHashSet<Long> uniqueIds = new LinkedHashSet<>();
        for (Long id : entryIds) {
            if (id != null) uniqueIds.add(id);
            if (uniqueIds.size() >= MAX_BATCH_SIZE) break;
        }
        if (uniqueIds.isEmpty()) {
            throw new IllegalArgumentException("请至少选择一条记账记录");
        }

        Map<Long, LedgerEntry> found = entryRepository.findAllById(uniqueIds).stream()
                .collect(Collectors.toMap(LedgerEntry::getId, Function.identity()));

        List<LedgerEntry> ordered = new ArrayList<>();
        for (Long id : uniqueIds) {
            LedgerEntry e = found.get(id);
            if (e == null) continue;
            boolean belongsToSource = Objects.equals(e.getBookId(), sourceBook.getId())
                    || (e.getBookId() == null && sourceBook.isPersonal() && Objects.equals(e.getAccountId(), accountId));
            if (belongsToSource) {
                if (e.getBookId() == null) {
                    e.setBookId(sourceBook.getId());
                }
                ordered.add(e);
            }
        }
        if (ordered.isEmpty()) {
            throw new IllegalArgumentException("未找到可处理的记账记录");
        }
        return ordered;
    }

    private LedgerDtos.TransferMatchedEntry toMatchedEntry(LedgerEntry e) {
        if (e == null) return null;
        return new LedgerDtos.TransferMatchedEntry(
                e.getId(),
                e.getTitle(),
                e.getCategoryName(),
                LedgerSupport.scale(e.getAmount()),
                e.getEntryDate(),
                e.getType(),
                e.getPaymentMethod()
        );
    }

    private String normalizeMode(String raw) {
        if (raw != null && MODE_MOVE.equalsIgnoreCase(raw.trim())) {
            return MODE_MOVE;
        }
        return MODE_COPY;
    }

    private void validateDistinctBooks(LedgerBook sourceBook, LedgerBook targetBook) {
        if (Objects.equals(sourceBook.getId(), targetBook.getId())) {
            throw new IllegalArgumentException("目标账本不能与当前账本相同");
        }
    }
}
