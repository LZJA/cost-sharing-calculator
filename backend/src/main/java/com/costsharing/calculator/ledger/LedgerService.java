package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.AccessException;
import com.costsharing.calculator.auth.CurrentAccount;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class LedgerService {

    public static final ZoneId CHINA_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final LedgerEntryRepository repository;
    private final LedgerBookService bookService;
    private final LedgerBudgetRepository budgetRepository;
    private final LedgerCustomCategoryRepository customCategoryRepository;
    private final LedgerTemplateRepository templateRepository;
    private final LedgerSettlementRepository settlementRepository;
    private final ObjectMapper objectMapper;

    public Map<String, Object> categories() {
        return categories(null);
    }

    @Transactional
    public Map<String, Object> categories(Long bookId) {
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(access.book().getId());

        List<LedgerDtos.CategoryItem> expense = new ArrayList<>();
        for (LedgerCategoryCatalog.Category c : LedgerCategoryCatalog.EXPENSE_CATEGORIES) {
            expense.add(new LedgerDtos.CategoryItem(
                    null, c.key(), c.name(), c.emoji(), c.type(), c.key(), null, null, false, c.parentKey(), c.parentName()));
        }
        List<LedgerDtos.CategoryItem> income = new ArrayList<>();
        for (LedgerCategoryCatalog.Category c : LedgerCategoryCatalog.INCOME_CATEGORIES) {
            income.add(new LedgerDtos.CategoryItem(
                    null, c.key(), c.name(), c.emoji(), c.type(), c.key(), null, null, false, c.parentKey(), c.parentName()));
        }
        for (LedgerCustomCategory c : customs) {
            if (LedgerCategoryCatalog.isCustomGroup(c)) {
                continue;
            }
            String normalizedType = LedgerCategoryCatalog.normalizeType(c.getType());
            LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.findParentGroup(normalizedType, c.getParentKey(), customs);
            LedgerDtos.CategoryItem item = new LedgerDtos.CategoryItem(
                    c.getId(), c.getCategoryKey(), c.getName(), "🏷️",
                    normalizedType, c.getIconName(), c.getColor(), c.getBgColor(), true,
                    parent.key(), parent.name(), "CATEGORY");
            if (LedgerCategoryCatalog.TYPE_INCOME.equals(normalizedType)) {
                income.add(item);
            } else {
                expense.add(item);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("bookId", access.book().getId());
        result.put("expense", expense);
        result.put("income", income);
        result.put("expenseGroups", LedgerCategoryCatalog.groupsForType(LedgerCategoryCatalog.TYPE_EXPENSE, customs));
        result.put("incomeGroups", LedgerCategoryCatalog.groupsForType(LedgerCategoryCatalog.TYPE_INCOME, customs));
        result.put("paymentMethods", LedgerCategoryCatalog.PAYMENT_METHODS);
        return result;
    }

    @Transactional
    public List<LedgerCustomCategory> findCustomCategoriesForBook(Long bookId) {
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        return customCategoryRepository.findByBookIdOrderByIdAsc(access.book().getId());
    }

    /**
     * 查询当前用户在目标账本中可编辑的候选流水（优先当前查看月份，按界面展示顺序倒序），供 AI 语音/文字改账定位目标记录。
     */
    @Transactional
    public List<LedgerEntry> findEditableEntriesForAi(Long bookId, Integer year, Integer month, Long targetEntryId) {
        Long accountId = CurrentAccount.id();
        if (targetEntryId != null) {
            LedgerEntry single = repository.findById(targetEntryId)
                    .orElseThrow(() -> new AccessException(404, "记账记录不存在或无权访问"));
            LedgerBookService.AccessibleBook access = resolveEntryAccess(single, accountId);
            if (!access.isOwner() && !Objects.equals(single.getAccountId(), accountId)) {
                throw new AccessException(403, "仅记账人本人或账本创建者可修改此记录");
            }
            enrichEntries(List.of(single), access, accountId);
            return List.of(single);
        }

        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        LocalDate today = LocalDate.now(CHINA_ZONE);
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
        enrichEntries(result, access, accountId);
        return result;
    }

    @Transactional
    public LedgerDtos.CategoryItem createCustomCategory(LedgerDtos.CreateCustomCategoryRequest request) {
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(request.getBookId());
        Long bookId = access.book().getId();
        String type = LedgerCategoryCatalog.normalizeType(request.getType());
        String name = request.getName() == null ? "" : request.getName().trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("请填写分类名称");
        }
        boolean isGroup = "GROUP".equalsIgnoreCase(request.getLevel() == null ? "" : request.getLevel().trim());
        List<LedgerCustomCategory> existing = customCategoryRepository.findByBookIdOrderByIdAsc(bookId);
        if (existing.size() >= 40) {
            throw new IllegalArgumentException("每个账本最多创建 40 个自定义分类（含一级大类与二级分类）");
        }

        if (isGroup) {
            boolean builtInDup = LedgerCategoryCatalog.groupsForType(type).stream()
                    .anyMatch(g -> g.name().equals(name));
            boolean customDup = existing.stream()
                    .filter(LedgerCategoryCatalog::isCustomGroup)
                    .filter(c -> type.equals(LedgerCategoryCatalog.normalizeType(c.getType())))
                    .anyMatch(c -> name.equals(c.getName()));
            if (builtInDup || customDup) {
                throw new IllegalArgumentException("该一级大类名称已存在");
            }
            LedgerCustomCategory entity = new LedgerCustomCategory();
            entity.setBookId(bookId);
            entity.setType(type);
            entity.setCategoryKey(LedgerCategoryCatalog.CUSTOM_GROUP_KEY_PREFIX
                    + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
            entity.setParentKey(LedgerCategoryCatalog.CUSTOM_GROUP_PARENT_SENTINEL);
            entity.setName(name);
            entity.setIconName(safeText(request.getIconName(), "tag", 32));
            entity.setColor(safeHexColor(request.getColor(), "#ff6b9d"));
            entity.setBgColor(safeHexColor(request.getBgColor(), "#fff0f6"));
            entity = customCategoryRepository.save(entity);

            return new LedgerDtos.CategoryItem(
                    entity.getId(), entity.getCategoryKey(), entity.getName(), "🏷️",
                    entity.getType(), entity.getIconName(), entity.getColor(), entity.getBgColor(), true,
                    entity.getCategoryKey(), entity.getName(), "GROUP");
        }

        List<LedgerCategoryCatalog.Category> sysList = LedgerCategoryCatalog.TYPE_INCOME.equals(type)
                ? LedgerCategoryCatalog.INCOME_CATEGORIES : LedgerCategoryCatalog.EXPENSE_CATEGORIES;
        boolean customSubDup = existing.stream()
                .filter(c -> !LedgerCategoryCatalog.isCustomGroup(c))
                .filter(c -> type.equals(LedgerCategoryCatalog.normalizeType(c.getType())))
                .anyMatch(c -> name.equals(c.getName()));
        if (sysList.stream().anyMatch(c -> c.name().equals(name)) || customSubDup) {
            throw new IllegalArgumentException("该二级分类名称已存在");
        }

        LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.findParentGroup(type, request.getParentKey(), existing);
        LedgerCustomCategory entity = new LedgerCustomCategory();
        entity.setBookId(bookId);
        entity.setType(type);
        entity.setCategoryKey("custom_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10));
        entity.setParentKey(parent.key());
        entity.setName(name);
        entity.setIconName(safeText(request.getIconName(), "tag", 32));
        entity.setColor(safeHexColor(request.getColor(), "#ff6b9d"));
        entity.setBgColor(safeHexColor(request.getBgColor(), "#fff0f6"));
        entity = customCategoryRepository.save(entity);

        return new LedgerDtos.CategoryItem(
                entity.getId(), entity.getCategoryKey(), entity.getName(), "🏷️",
                entity.getType(), entity.getIconName(), entity.getColor(), entity.getBgColor(), true,
                parent.key(), parent.name(), "CATEGORY");
    }

    @Transactional
    public void deleteCustomCategory(Long id) {
        LedgerCustomCategory entity = customCategoryRepository.findById(id)
                .orElseThrow(() -> new AccessException(404, "自定义分类不存在"));
        bookService.resolveAccessibleBook(entity.getBookId());
        if (LedgerCategoryCatalog.isCustomGroup(entity)) {
            String fallbackParent = LedgerCategoryCatalog.TYPE_INCOME.equals(LedgerCategoryCatalog.normalizeType(entity.getType()))
                    ? LedgerCategoryCatalog.DEFAULT_INCOME_GROUP_KEY
                    : LedgerCategoryCatalog.DEFAULT_EXPENSE_GROUP_KEY;
            List<LedgerCustomCategory> allInBook = customCategoryRepository.findByBookIdOrderByIdAsc(entity.getBookId());
            List<LedgerCustomCategory> childrenToReassign = allInBook.stream()
                    .filter(c -> !LedgerCategoryCatalog.isCustomGroup(c))
                    .filter(c -> entity.getCategoryKey().equalsIgnoreCase(c.getParentKey()))
                    .toList();
            for (LedgerCustomCategory child : childrenToReassign) {
                child.setParentKey(fallbackParent);
            }
            if (!childrenToReassign.isEmpty()) {
                customCategoryRepository.saveAll(childrenToReassign);
            }
        }
        customCategoryRepository.delete(entity);
    }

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
            total.setAmount(scale(request.getMonthlyBudget()));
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
                b.setAmount(scale(input.getAmount()));
                budgetRepository.save(b);
            }
            for (LedgerBudget old : existingCats) {
                if (!keepKeys.contains(old.getCategoryKey())) {
                    budgetRepository.delete(old);
                }
            }
        }

        LocalDate today = LocalDate.now(CHINA_ZONE);
        List<LedgerEntry> currentMonthEntries = repository
                .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(bookId, today.getYear(), today.getMonthValue());
        return buildBudgetSummary(bookId, today.getYear(), today.getMonthValue(), currentMonthEntries);
    }

    @Transactional
    public LedgerDtos.BudgetSummary getBudgetSummary(Long bookId, Integer year, Integer month) {
        LocalDate today = LocalDate.now(CHINA_ZONE);
        int y = year != null ? year : today.getYear();
        int m = month != null ? month : today.getMonthValue();
        validateYearMonth(y, m);
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        List<LedgerEntry> entries = repository
                .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(access.book().getId(), y, m);
        return buildBudgetSummary(access.book().getId(), y, m, entries);
    }

    @Transactional
    public LedgerDtos.TemplatesResponse listTemplates(Long bookId, Integer year, Integer month) {
        LocalDate today = LocalDate.now(CHINA_ZONE);
        int y = year != null ? year : today.getYear();
        int m = month != null ? month : today.getMonthValue();
        validateYearMonth(y, m);
        String ym = formatYearMonth(y, m);
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        // 按「账本 + 个人」隔离：共享账本中每人仅维护和一键导入自己的快捷/固定模板，避免误导入与付款人错位
        List<LedgerTemplate> list = templateRepository
                .findByBookIdAndAccountIdOrderByRecurringDescIdDesc(access.book().getId(), accountId);

        int pending = 0;
        List<LedgerDtos.TemplateView> views = new ArrayList<>();
        for (LedgerTemplate t : list) {
            boolean applied = ym.equals(t.getLastAppliedMonth());
            if (t.isRecurring() && !applied) pending++;
            views.add(toTemplateView(t, ym));
        }
        return new LedgerDtos.TemplatesResponse(access.book().getId(), ym, pending, views);
    }

    @Transactional
    public LedgerDtos.TemplateView createTemplate(LedgerDtos.TemplateRequest request) {
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(request.getBookId());
        Long bookId = access.book().getId();
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(bookId);
        LedgerTemplate t = new LedgerTemplate();
        t.setBookId(bookId);
        t.setAccountId(CurrentAccount.id());
        applyTemplateRequest(t, request, customs);
        t = templateRepository.save(t);
        LocalDate today = LocalDate.now(CHINA_ZONE);
        return toTemplateView(t, formatYearMonth(today.getYear(), today.getMonthValue()));
    }

    @Transactional
    public LedgerDtos.TemplateView updateTemplate(Long id, LedgerDtos.TemplateRequest request) {
        LedgerTemplate t = templateRepository.findById(id)
                .orElseThrow(() -> new AccessException(404, "记账模板不存在"));
        bookService.resolveAccessibleBook(t.getBookId());
        if (!Objects.equals(t.getAccountId(), CurrentAccount.id())) {
            throw new AccessException(403, "仅模板创建人本人可修改此模板");
        }
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(t.getBookId());
        applyTemplateRequest(t, request, customs);
        t = templateRepository.save(t);
        LocalDate today = LocalDate.now(CHINA_ZONE);
        return toTemplateView(t, formatYearMonth(today.getYear(), today.getMonthValue()));
    }

    @Transactional
    public void deleteTemplate(Long id) {
        LedgerTemplate t = templateRepository.findById(id)
                .orElseThrow(() -> new AccessException(404, "记账模板不存在"));
        bookService.resolveAccessibleBook(t.getBookId());
        if (!Objects.equals(t.getAccountId(), CurrentAccount.id())) {
            throw new AccessException(403, "仅模板创建人本人可删除此模板");
        }
        templateRepository.delete(t);
    }

    @Transactional
    public List<LedgerEntry> applyTemplates(LedgerDtos.ApplyTemplatesRequest request) {
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(request.getBookId());
        Long bookId = access.book().getId();
        Long accountId = CurrentAccount.id();
        LocalDate baseDate = request.getEntryDate() != null ? request.getEntryDate() : LocalDate.now(CHINA_ZONE);
        YearMonth ym = YearMonth.of(baseDate.getYear(), baseDate.getMonthValue());
        String ymStr = formatYearMonth(ym.getYear(), ym.getMonthValue());

        List<LedgerTemplate> found = templateRepository.findAllById(request.getTemplateIds()).stream()
                .filter(t -> Objects.equals(t.getBookId(), bookId) && Objects.equals(t.getAccountId(), accountId))
                .toList();
        if (found.isEmpty()) {
            throw new AccessException(404, "未找到可用的记账模板");
        }

        List<LedgerEntry> created = new ArrayList<>();
        for (LedgerTemplate t : found) {
            LocalDate entryDate = baseDate;
            if (t.isRecurring() && t.getDayOfMonth() != null && t.getDayOfMonth() >= 1) {
                int day = Math.min(t.getDayOfMonth(), ym.lengthOfMonth());
                entryDate = LocalDate.of(ym.getYear(), ym.getMonthValue(), day);
            }
            LedgerEntry entry = new LedgerEntry();
            entry.setBookId(bookId);
            entry.setAccountId(accountId);
            entry.setType(t.getType());
            entry.setAmount(scale(t.getAmount()));
            entry.setCategoryKey(t.getCategoryKey());
            entry.setCategoryName(t.getCategoryName());
            entry.setCategoryEmoji(t.getCategoryEmoji());
            entry.setTitle(t.getTitle());
            entry.setNote(t.getNote());
            entry.setEntryDate(entryDate);
            entry.setYear(entryDate.getYear());
            entry.setMonth(entryDate.getMonthValue());
            entry.setPaymentMethod(t.getPaymentMethod());
            entry.setSourceType("MANUAL");
            created.add(entry);
            t.setLastAppliedMonth(ymStr);
        }

        templateRepository.saveAll(found);
        List<LedgerEntry> saved = repository.saveAll(created);
        enrichEntries(saved, access, accountId);
        return saved;
    }

    @Transactional
    public LedgerDtos.SettlementSummary getSettlement(Long bookId, Integer year, Integer month) {
        LocalDate today = LocalDate.now(CHINA_ZONE);
        int targetYear = year != null ? year : today.getYear();
        int targetMonth = month != null ? month : today.getMonthValue();
        validateYearMonth(targetYear, targetMonth);

        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        List<LedgerEntry> entries = repository
                .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, targetMonth);

        List<LedgerDtos.MemberStat> memberStats = buildMemberStats(book, entries);
        List<LedgerDtos.MemberStat> participants = memberStats.stream()
                .filter(m -> !"FORMER".equals(m.role()) || m.expense().signum() > 0)
                .toList();

        BigDecimal totalExpense = sumByType(entries, LedgerCategoryCatalog.TYPE_EXPENSE);
        int count = Math.max(1, participants.size());
        BigDecimal perPerson = totalExpense.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);

        List<LedgerDtos.SettlementMemberBalance> balances = new ArrayList<>();
        BigDecimal assignedShouldPay = BigDecimal.ZERO;
        for (int i = 0; i < participants.size(); i++) {
            LedgerDtos.MemberStat m = participants.get(i);
            BigDecimal shouldPay = (i == participants.size() - 1)
                    ? scale(totalExpense.subtract(assignedShouldPay))
                    : perPerson;
            assignedShouldPay = assignedShouldPay.add(shouldPay);
            BigDecimal net = scale(m.expense().subtract(shouldPay));
            balances.add(new LedgerDtos.SettlementMemberBalance(
                    m.accountId(), m.displayName(), m.role(), scale(m.expense()), shouldPay, net));
        }

        List<LedgerDtos.SettlementTransfer> transfers = simplifyDebts(balances);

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
            settledAt = record.getSettledAt().format(TIME_FMT);
        }

        return new LedgerDtos.SettlementSummary(
                book.getId(),
                book.getName(),
                targetYear,
                targetMonth,
                scale(totalExpense),
                participants.size(),
                perPerson,
                balances,
                transfers,
                settled,
                settledByName,
                settledAt
        );
    }

    @Transactional
    public LedgerDtos.SettlementSummary markSettlement(LedgerDtos.MarkSettlementRequest request) {
        validateYearMonth(request.getYear(), request.getMonth());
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
            entity.setSettledAt(LocalDateTime.now(CHINA_ZONE));
        } else {
            entity.setSettledBy(null);
            entity.setSettledAt(null);
        }
        settlementRepository.save(entity);
        return getSettlement(bookId, request.getYear(), request.getMonth());
    }

    @Transactional
    public LedgerDtos.ExportCsvResponse exportCsv(Long bookId, Integer year, Integer month) {
        LocalDate today = LocalDate.now(CHINA_ZONE);
        int targetYear = year != null ? year : today.getYear();
        if (targetYear < 2000 || targetYear > 2100) {
            throw new IllegalArgumentException("年份无效");
        }
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        List<LedgerEntry> entries;
        String periodTag;
        if (month != null) {
            validateYearMonth(targetYear, month);
            entries = repository.findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, month);
            periodTag = targetYear + "-" + String.format("%02d", month);
        } else {
            entries = repository.findByBookIdAndYearOrderByEntryDateDescIdDesc(book.getId(), targetYear);
            periodTag = String.valueOf(targetYear);
        }
        enrichEntries(entries, access, CurrentAccount.id());

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("日期,类型,分类,事项,金额(元),支付方式,记账人,录入方式,分账状态,备注\n");
        for (LedgerEntry e : entries) {
            sb.append(csvCell(e.getEntryDate() != null ? e.getEntryDate().toString() : "")).append(',')
                    .append(csvCell(LedgerCategoryCatalog.TYPE_INCOME.equals(e.getType()) ? "收入" : "支出")).append(',')
                    .append(csvCell(e.getCategoryName())).append(',')
                    .append(csvCell(e.getTitle())).append(',')
                    .append(csvCell((LedgerCategoryCatalog.TYPE_INCOME.equals(e.getType()) ? "+" : "-") + scale(e.getAmount()))).append(',')
                    .append(csvCell(e.getPaymentMethod())).append(',')
                    .append(csvCell(e.getRecorderName())).append(',')
                    .append(csvCell(formatSourceLabel(e.getSourceType()))).append(',')
                    .append(csvCell(e.getLinkedBillId() != null
                            ? ("已分账" + (e.getLinkedCalculatorName() != null ? "(" + e.getLinkedCalculatorName() + ")" : ""))
                            : "未分账")).append(',')
                    .append(csvCell(e.getNote())).append('\n');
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
        LocalDate today = LocalDate.now(CHINA_ZONE);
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
            validateYearMonth(targetYear, month);
            allEntries = repository.findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, month);
            periodTag = targetYear + "-" + String.format("%02d", month);
            periodLabel = targetYear + "年" + month + "月";
        } else {
            allEntries = repository.findByBookIdAndYearOrderByEntryDateDescIdDesc(book.getId(), targetYear);
            periodTag = String.valueOf(targetYear);
            periodLabel = targetYear + "年全年";
        }

        Long effectiveMemberId = book.isPersonal() ? null : memberId;
        List<LedgerEntry> entries = effectiveMemberId == null
                ? allEntries
                : allEntries.stream().filter(e -> Objects.equals(e.getAccountId(), effectiveMemberId)).toList();
        enrichEntries(entries, access, CurrentAccount.id());

        BigDecimal totalExpense = sumByType(entries, LedgerCategoryCatalog.TYPE_EXPENSE);
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(book.getId());
        List<LedgerDtos.CategoryStat> expenseCats = buildCategoryStats(entries, LedgerCategoryCatalog.TYPE_EXPENSE, totalExpense, customs);
        List<LedgerDtos.MemberStat> memberStats = buildMemberStats(book, entries);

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
        enrichEntries(saved, access, accountId);
        log.info("记账簿批量入账成功: bookId={}, accountId={}, count={}", access.book().getId(), accountId, saved.size());
        return saved;
    }

    @Transactional
    public LedgerEntry update(Long id, LedgerDtos.EntryRequest request) {
        LedgerEntry entry = repository.findById(id)
                .orElseThrow(() -> new AccessException(404, "记账记录不存在或无权访问"));
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = resolveEntryAccess(entry, accountId);
        if (!access.isOwner() && !Objects.equals(entry.getAccountId(), accountId)) {
            throw new AccessException(403, "仅记账人本人或账本创建者可修改此记录");
        }
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(access.book().getId());
        applyRequest(entry, request, customs);
        LedgerEntry saved = repository.save(entry);
        enrichEntries(List.of(saved), access, accountId);
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        LedgerEntry entry = repository.findById(id)
                .orElseThrow(() -> new AccessException(404, "记账记录不存在或无权访问"));
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = resolveEntryAccess(entry, accountId);
        if (!access.isOwner() && !Objects.equals(entry.getAccountId(), accountId)) {
            throw new AccessException(403, "仅记账人本人或账本创建者可删除此记录");
        }
        repository.delete(entry);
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
                        : resolveEntryAccess(entry, accountId);
                entry.setLinkedBillId(request.getBillId());
                entry.setLinkedCalculatorId(request.getCalculatorId());
                entry.setLinkedCalculatorName(trimToMax(request.getCalculatorName(), 100));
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
            amountByAccount.merge(targetAccId, scale(item.getAmount()), BigDecimal::add);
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
                LedgerBookService.AccessibleBook srcAccess = resolveEntryAccess(src, currentAccountId);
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

        // 4. 防重复同步校验：若目标账本已存在该 billId 的其他已同步记录，则拒绝重复写入
        List<LedgerEntry> existingLinked = repository.findByBookIdAndLinkedBillId(book.getId(), request.getBillId());
        boolean alreadySynced = existingLinked.stream().anyMatch(e -> !toDeleteIds.contains(e.getId()));
        if (alreadySynced) {
            throw new IllegalArgumentException("该分账账单已同步到「" + book.getName() + "」，请勿重复写入");
        }

        // 5. 解析目标分类、日期、标题与支付方式
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(book.getId());
        LedgerCategoryCatalog.Category category = LedgerCategoryCatalog.resolve(
                LedgerCategoryCatalog.TYPE_EXPENSE,
                request.getCategoryKey(),
                request.getCategoryName(),
                customs
        );
        LocalDate entryDate = request.getEntryDate() != null ? request.getEntryDate() : LocalDate.now(CHINA_ZONE);
        String paymentMethod = LedgerCategoryCatalog.normalizePaymentMethod(request.getPaymentMethod());
        String title = trimToMax(request.getTitle() == null ? "" : request.getTitle().trim(), 100);
        if (title == null || title.isEmpty()) {
            title = category.name() + "分账";
        }
        String calcName = trimToMax(request.getCalculatorName(), 100);
        String customNote = request.getNote() == null ? "" : request.getNote().trim();
        BigDecimal totalRef = request.getBillTotalAmount() != null && request.getBillTotalAmount().signum() > 0
                ? scale(request.getBillTotalAmount())
                : (replacedTotal.signum() > 0 ? scale(replacedTotal) : null);

        // 6. 原子删除原垫付记录并写入各成员实际承担支出
        if (!toDelete.isEmpty()) {
            repository.deleteAll(toDelete);
            repository.flush();
        }

        List<LedgerEntry> created = new ArrayList<>();
        for (Map.Entry<Long, BigDecimal> alloc : amountByAccount.entrySet()) {
            Long targetAccId = alloc.getKey();
            BigDecimal shareAmt = scale(alloc.getValue());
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
            entry.setNote(trimToMax(String.join(" · ", noteParts), 300));
            created.add(entry);
        }

        List<LedgerEntry> saved = repository.saveAll(created);
        enrichEntries(saved, access, currentAccountId, customs);
        log.info("分账结果回写记账本成功: bookId={}, billId={}, replaced={}, created={}",
                book.getId(), request.getBillId(), toDelete.size(), saved.size());
        return new LedgerDtos.ApplySplitResultResponse(book.getId(), book.getName(), toDelete.size(), saved);
    }

    @Transactional
    public LedgerDtos.MonthLedgerResponse getMonthLedger(
            Integer year, Integer month, LocalDate date, String type, String categoryKey, String keyword) {
        return getMonthLedger(null, year, month, date, type, categoryKey, keyword, null);
    }

    @Transactional
    public LedgerDtos.MonthLedgerResponse getMonthLedger(
            Long bookId, Integer year, Integer month, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId) {
        LocalDate today = LocalDate.now(CHINA_ZONE);
        int targetYear = year != null ? year : (date != null ? date.getYear() : today.getYear());
        int targetMonth = month != null ? month : (date != null ? date.getMonthValue() : today.getMonthValue());
        validateYearMonth(targetYear, targetMonth);

        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();

        List<LedgerEntry> allMonthEntries = repository
                .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, targetMonth);

        List<LedgerDtos.MemberStat> memberStats = buildMemberStats(book, allMonthEntries);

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
                        scale(e.getValue()[0]),
                        scale(e.getValue()[1]),
                        e.getValue()[2].intValue()
                ))
                .toList();

        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(book.getId());
        boolean filterByParentGroup = categoryKey != null && !categoryKey.isBlank()
                && LedgerCategoryCatalog.isParentGroupKey(categoryKey, customs);

        List<LedgerEntry> filtered = scopedEntries.stream()
                .filter(e -> date == null || date.equals(e.getEntryDate()))
                .filter(e -> type == null || type.isBlank() || type.equalsIgnoreCase(e.getType()))
                .filter(e -> {
                    if (categoryKey == null || categoryKey.isBlank()) return true;
                    if (filterByParentGroup) {
                        LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.resolveParentGroup(
                                e.getType(), e.getCategoryKey(), e.getCategoryName(), customs);
                        return categoryKey.equalsIgnoreCase(parent.key());
                    }
                    return categoryKey.equalsIgnoreCase(e.getCategoryKey());
                })
                .filter(e -> matchesKeyword(e, keyword, customs))
                .toList();

        enrichEntries(filtered, access, accountId, customs);

        String defaultCalcName = bookService.resolveCalculatorName(book.getDefaultCalculatorId());
        Long defaultCalcId = defaultCalcName != null ? book.getDefaultCalculatorId() : null;
        LedgerDtos.BudgetSummary budget = buildBudgetSummary(book.getId(), targetYear, targetMonth, allMonthEntries);
        int pendingRecurring = countPendingRecurring(book.getId(), accountId, targetYear, targetMonth);

        return new LedgerDtos.MonthLedgerResponse(
                book.getId(),
                book.getName(),
                book.isPersonal(),
                access.currentRole(),
                defaultCalcId,
                defaultCalcName,
                targetYear,
                targetMonth,
                scale(totalExpense),
                scale(totalIncome),
                scale(totalIncome.subtract(totalExpense)),
                scopedEntries.size(),
                dailySummaries,
                memberStats,
                filtered,
                budget,
                pendingRecurring
        );
    }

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
        LocalDate today = LocalDate.now(CHINA_ZONE);
        int targetYear = year != null ? year : today.getYear();
        if (targetYear < 2000 || targetYear > 2100) {
            throw new IllegalArgumentException("年份无效");
        }
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        LedgerBook book = access.book();
        Long effectiveMemberId = book.isPersonal() ? null : memberId;

        if (month != null) {
            validateYearMonth(targetYear, month);
            List<LedgerEntry> allEntries = repository
                    .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), targetYear, month);
            YearMonth prev = YearMonth.of(targetYear, month).minusMonths(1);
            List<LedgerEntry> allPrevEntries = repository
                    .findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(book.getId(), prev.getYear(), prev.getMonthValue());
            return buildMonthlyStatistics(access, accountId, targetYear, month, allEntries, allPrevEntries, effectiveMemberId);
        }

        List<LedgerEntry> allEntries = repository
                .findByBookIdAndYearOrderByEntryDateDescIdDesc(book.getId(), targetYear);
        List<LedgerEntry> allPrevEntries = repository
                .findByBookIdAndYearOrderByEntryDateDescIdDesc(book.getId(), targetYear - 1);
        return buildYearlyStatistics(access, accountId, targetYear, allEntries, allPrevEntries, effectiveMemberId);
    }

    private LedgerDtos.StatisticsResponse buildMonthlyStatistics(
            LedgerBookService.AccessibleBook access, Long accountId,
            int year, int month, List<LedgerEntry> allEntries, List<LedgerEntry> allPrevEntries, Long memberId) {
        LedgerBook book = access.book();
        List<LedgerDtos.MemberStat> memberStats = buildMemberStats(book, allEntries);
        String selectedMemberName = resolveSelectedMemberName(memberId, memberStats);

        List<LedgerEntry> entries = memberId == null
                ? allEntries
                : allEntries.stream().filter(e -> Objects.equals(e.getAccountId(), memberId)).toList();
        List<LedgerEntry> prevEntries = memberId == null
                ? allPrevEntries
                : allPrevEntries.stream().filter(e -> Objects.equals(e.getAccountId(), memberId)).toList();

        BigDecimal totalExpense = sumByType(entries, LedgerCategoryCatalog.TYPE_EXPENSE);
        BigDecimal totalIncome = sumByType(entries, LedgerCategoryCatalog.TYPE_INCOME);
        BigDecimal prevExpense = sumByType(prevEntries, LedgerCategoryCatalog.TYPE_EXPENSE);

        YearMonth ym = YearMonth.of(year, month);
        LocalDate today = LocalDate.now(CHINA_ZONE);
        int elapsedDays = (today.getYear() == year && today.getMonthValue() == month)
                ? Math.max(1, today.getDayOfMonth())
                : ym.lengthOfMonth();
        BigDecimal avgExpense = totalExpense.divide(BigDecimal.valueOf(elapsedDays), 2, RoundingMode.HALF_UP);

        Map<Integer, BigDecimal[]> byDay = new HashMap<>();
        for (LedgerEntry entry : entries) {
            int day = entry.getEntryDate().getDayOfMonth();
            BigDecimal[] bucket = byDay.computeIfAbsent(day, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                bucket[1] = bucket[1].add(entry.getAmount());
            } else {
                bucket[0] = bucket[0].add(entry.getAmount());
            }
            bucket[2] = bucket[2].add(BigDecimal.ONE);
        }

        List<LedgerDtos.TrendPoint> trend = new ArrayList<>();
        for (int day = 1; day <= ym.lengthOfMonth(); day++) {
            BigDecimal[] bucket = byDay.get(day);
            trend.add(new LedgerDtos.TrendPoint(
                    day + "日",
                    bucket == null ? scale(BigDecimal.ZERO) : scale(bucket[0]),
                    bucket == null ? scale(BigDecimal.ZERO) : scale(bucket[1]),
                    bucket == null ? 0 : bucket[2].intValue()
            ));
        }

        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(book.getId());
        List<LedgerEntry> top = topExpenses(entries);
        enrichEntries(top, access, accountId, customs);

        String defaultCalcName = bookService.resolveCalculatorName(book.getDefaultCalculatorId());
        Long defaultCalcId = defaultCalcName != null ? book.getDefaultCalculatorId() : null;
        LedgerDtos.BudgetSummary budget = memberId == null
                ? buildBudgetSummary(book.getId(), year, month, allEntries)
                : null;

        return new LedgerDtos.StatisticsResponse(
                book.getId(),
                book.getName(),
                book.isPersonal(),
                defaultCalcId,
                defaultCalcName,
                "MONTH",
                year,
                month,
                scale(totalExpense),
                scale(totalIncome),
                scale(totalIncome.subtract(totalExpense)),
                avgExpense,
                entries.size(),
                scale(prevExpense),
                changePercent(totalExpense, prevExpense),
                buildCategoryStats(entries, LedgerCategoryCatalog.TYPE_EXPENSE, totalExpense, customs),
                buildCategoryStats(entries, LedgerCategoryCatalog.TYPE_INCOME, totalIncome, customs),
                buildCategoryGroupStats(entries, LedgerCategoryCatalog.TYPE_EXPENSE, totalExpense, customs),
                buildCategoryGroupStats(entries, LedgerCategoryCatalog.TYPE_INCOME, totalIncome, customs),
                memberStats,
                trend,
                top,
                budget,
                memberId,
                selectedMemberName
        );
    }

    private LedgerDtos.StatisticsResponse buildYearlyStatistics(
            LedgerBookService.AccessibleBook access, Long accountId,
            int year, List<LedgerEntry> allEntries, List<LedgerEntry> allPrevEntries, Long memberId) {
        LedgerBook book = access.book();
        List<LedgerDtos.MemberStat> memberStats = buildMemberStats(book, allEntries);
        String selectedMemberName = resolveSelectedMemberName(memberId, memberStats);

        List<LedgerEntry> entries = memberId == null
                ? allEntries
                : allEntries.stream().filter(e -> Objects.equals(e.getAccountId(), memberId)).toList();
        List<LedgerEntry> prevEntries = memberId == null
                ? allPrevEntries
                : allPrevEntries.stream().filter(e -> Objects.equals(e.getAccountId(), memberId)).toList();

        BigDecimal totalExpense = sumByType(entries, LedgerCategoryCatalog.TYPE_EXPENSE);
        BigDecimal totalIncome = sumByType(entries, LedgerCategoryCatalog.TYPE_INCOME);
        BigDecimal prevExpense = sumByType(prevEntries, LedgerCategoryCatalog.TYPE_EXPENSE);

        LocalDate today = LocalDate.now(CHINA_ZONE);
        int elapsedMonths = today.getYear() == year ? Math.max(1, today.getMonthValue()) : 12;
        BigDecimal avgExpense = totalExpense.divide(BigDecimal.valueOf(elapsedMonths), 2, RoundingMode.HALF_UP);

        Map<Integer, BigDecimal[]> byMonth = new HashMap<>();
        for (LedgerEntry entry : entries) {
            BigDecimal[] bucket = byMonth.computeIfAbsent(entry.getMonth(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                bucket[1] = bucket[1].add(entry.getAmount());
            } else {
                bucket[0] = bucket[0].add(entry.getAmount());
            }
            bucket[2] = bucket[2].add(BigDecimal.ONE);
        }

        List<LedgerDtos.TrendPoint> trend = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            BigDecimal[] bucket = byMonth.get(m);
            trend.add(new LedgerDtos.TrendPoint(
                    m + "月",
                    bucket == null ? scale(BigDecimal.ZERO) : scale(bucket[0]),
                    bucket == null ? scale(BigDecimal.ZERO) : scale(bucket[1]),
                    bucket == null ? 0 : bucket[2].intValue()
            ));
        }

        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(book.getId());
        List<LedgerEntry> top = topExpenses(entries);
        enrichEntries(top, access, accountId, customs);

        String defaultCalcName = bookService.resolveCalculatorName(book.getDefaultCalculatorId());
        Long defaultCalcId = defaultCalcName != null ? book.getDefaultCalculatorId() : null;

        return new LedgerDtos.StatisticsResponse(
                book.getId(),
                book.getName(),
                book.isPersonal(),
                defaultCalcId,
                defaultCalcName,
                "YEAR",
                year,
                null,
                scale(totalExpense),
                scale(totalIncome),
                scale(totalIncome.subtract(totalExpense)),
                avgExpense,
                entries.size(),
                scale(prevExpense),
                changePercent(totalExpense, prevExpense),
                buildCategoryStats(entries, LedgerCategoryCatalog.TYPE_EXPENSE, totalExpense, customs),
                buildCategoryStats(entries, LedgerCategoryCatalog.TYPE_INCOME, totalIncome, customs),
                buildCategoryGroupStats(entries, LedgerCategoryCatalog.TYPE_EXPENSE, totalExpense, customs),
                buildCategoryGroupStats(entries, LedgerCategoryCatalog.TYPE_INCOME, totalIncome, customs),
                memberStats,
                trend,
                top,
                null,
                memberId,
                selectedMemberName
        );
    }

    private String resolveSelectedMemberName(Long memberId, List<LedgerDtos.MemberStat> memberStats) {
        if (memberId == null) return null;
        return memberStats.stream()
                .filter(m -> Objects.equals(m.accountId(), memberId))
                .map(LedgerDtos.MemberStat::displayName)
                .findFirst()
                .orElseGet(() -> bookService.resolveAccountNames(Set.of(memberId)).getOrDefault(memberId, "微信用户"));
    }

    private List<LedgerDtos.MemberStat> buildMemberStats(LedgerBook book, List<LedgerEntry> entries) {
        List<LedgerBookMember> activeMembers = bookService.findBookMembers(book.getId());
        Map<Long, String> roleMap = new LinkedHashMap<>();
        roleMap.put(book.getOwnerId(), LedgerBookMember.ROLE_OWNER);
        for (LedgerBookMember m : activeMembers) {
            roleMap.put(m.getAccountId(), Objects.equals(book.getOwnerId(), m.getAccountId())
                    ? LedgerBookMember.ROLE_OWNER : LedgerBookMember.ROLE_MEMBER);
        }

        Map<Long, BigDecimal[]> statsByAccount = new LinkedHashMap<>();
        for (Long accId : roleMap.keySet()) {
            statsByAccount.put(accId, new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
        }

        BigDecimal totalExpense = BigDecimal.ZERO;
        for (LedgerEntry entry : entries) {
            Long accId = entry.getAccountId();
            roleMap.putIfAbsent(accId, "FORMER");
            BigDecimal[] bucket = statsByAccount.computeIfAbsent(
                    accId, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            if (LedgerCategoryCatalog.TYPE_INCOME.equals(entry.getType())) {
                bucket[1] = bucket[1].add(entry.getAmount());
            } else {
                bucket[0] = bucket[0].add(entry.getAmount());
                totalExpense = totalExpense.add(entry.getAmount());
            }
            bucket[2] = bucket[2].add(BigDecimal.ONE);
        }

        Map<Long, String> names = bookService.resolveAccountNames(statsByAccount.keySet());
        BigDecimal finalTotalExpense = totalExpense;

        return statsByAccount.entrySet().stream()
                .map(e -> {
                    Long accId = e.getKey();
                    BigDecimal expense = scale(e.getValue()[0]);
                    BigDecimal income = scale(e.getValue()[1]);
                    int count = e.getValue()[2].intValue();
                    double pct = finalTotalExpense.signum() > 0
                            ? expense.multiply(BigDecimal.valueOf(100))
                            .divide(finalTotalExpense, 1, RoundingMode.HALF_UP)
                            .doubleValue()
                            : 0.0;
                    return new LedgerDtos.MemberStat(
                            accId,
                            names.getOrDefault(accId, "微信用户"),
                            roleMap.getOrDefault(accId, "MEMBER"),
                            expense,
                            income,
                            count,
                            pct
                    );
                })
                .sorted(Comparator
                        .comparing(LedgerDtos.MemberStat::expense).reversed()
                        .thenComparing(m -> !LedgerBookMember.ROLE_OWNER.equals(m.role())))
                .toList();
    }

    private LedgerBookService.AccessibleBook resolveEntryAccess(LedgerEntry entry, Long currentAccountId) {
        if (entry.getBookId() == null) {
            if (!Objects.equals(entry.getAccountId(), currentAccountId)) {
                throw new AccessException(404, "记账记录不存在或无权访问");
            }
            LedgerBook personal = bookService.ensurePersonalBook(currentAccountId);
            entry.setBookId(personal.getId());
            return new LedgerBookService.AccessibleBook(personal, LedgerBookMember.ROLE_OWNER);
        }
        return bookService.resolveAccessibleBook(entry.getBookId());
    }

    private void enrichEntries(List<LedgerEntry> entries, LedgerBookService.AccessibleBook access, Long currentAccountId) {
        if (entries == null || entries.isEmpty()) return;
        List<LedgerCustomCategory> customs = access != null && access.book() != null
                ? customCategoryRepository.findByBookIdOrderByIdAsc(access.book().getId())
                : List.of();
        enrichEntries(entries, access, currentAccountId, customs);
    }

    private void enrichEntries(
            List<LedgerEntry> entries,
            LedgerBookService.AccessibleBook access,
            Long currentAccountId,
            List<LedgerCustomCategory> customs) {
        if (entries == null || entries.isEmpty()) return;
        Set<Long> accountIds = entries.stream().map(LedgerEntry::getAccountId).collect(Collectors.toSet());
        Map<Long, String> names = bookService.resolveAccountNames(accountIds);
        for (LedgerEntry entry : entries) {
            entry.setRecorderName(names.getOrDefault(entry.getAccountId(), "微信用户"));
            entry.setCanEdit(access.isOwner() || Objects.equals(entry.getAccountId(), currentAccountId));
            LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.resolveParentGroup(
                    entry.getType(), entry.getCategoryKey(), entry.getCategoryName(), customs);
            entry.setParentCategoryKey(parent.key());
            entry.setParentCategoryName(parent.name());
        }
    }

    private List<LedgerDtos.CategoryStat> buildCategoryStats(
            List<LedgerEntry> entries, String type, BigDecimal total, List<LedgerCustomCategory> customs) {
        Map<String, List<LedgerEntry>> grouped = entries.stream()
                .filter(e -> type.equals(e.getType()))
                .collect(Collectors.groupingBy(LedgerEntry::getCategoryKey));

        return grouped.entrySet().stream()
                .map(e -> {
                    LedgerEntry sample = e.getValue().get(0);
                    BigDecimal sum = e.getValue().stream()
                            .map(LedgerEntry::getAmount)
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
                            scale(sum),
                            e.getValue().size(),
                            pct,
                            parent.key(),
                            parent.name(),
                            0.0
                    );
                })
                .sorted(Comparator.comparing(LedgerDtos.CategoryStat::amount).reversed())
                .toList();
    }

    private List<LedgerDtos.CategoryGroupStat> buildCategoryGroupStats(
            List<LedgerEntry> entries, String type, BigDecimal total, List<LedgerCustomCategory> customs) {
        Map<String, List<LedgerEntry>> byGroup = new LinkedHashMap<>();
        Map<String, LedgerCategoryCatalog.ParentGroup> groupMeta = new HashMap<>();

        for (LedgerEntry entry : entries) {
            if (!type.equals(entry.getType())) continue;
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
                            .map(LedgerEntry::getAmount)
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
                                        .map(LedgerEntry::getAmount)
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
                                        scale(childSum),
                                        childEntry.getValue().size(),
                                        childPctOfTotal,
                                        parent.key(),
                                        parent.name(),
                                        childPctOfGroup
                                );
                            })
                            .sorted(Comparator.comparing(LedgerDtos.CategoryStat::amount).reversed())
                            .toList();

                    return new LedgerDtos.CategoryGroupStat(
                            parent.key(),
                            parent.name(),
                            parent.emoji(),
                            parent.iconName(),
                            parent.color(),
                            parent.bgColor(),
                            scale(groupSum),
                            groupItems.size(),
                            groupPctOfTotal,
                            children
                    );
                })
                .sorted(Comparator.comparing(LedgerDtos.CategoryGroupStat::amount).reversed())
                .toList();
    }

    private List<LedgerEntry> topExpenses(List<LedgerEntry> entries) {
        return entries.stream()
                .filter(e -> LedgerCategoryCatalog.TYPE_EXPENSE.equals(e.getType()))
                .sorted(Comparator.comparing(LedgerEntry::getAmount).reversed())
                .limit(10)
                .toList();
    }

    private BigDecimal sumByType(List<LedgerEntry> entries, String type) {
        return entries.stream()
                .filter(e -> type.equals(e.getType()))
                .map(LedgerEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private double changePercent(BigDecimal current, BigDecimal previous) {
        if (previous == null || previous.signum() == 0) {
            return current.signum() > 0 ? 100.0 : 0.0;
        }
        return current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous, 1, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private void applyRequest(LedgerEntry entry, LedgerDtos.EntryRequest request, List<LedgerCustomCategory> customs) {
        if (request == null || request.getAmount() == null || request.getAmount().signum() <= 0) {
            throw new IllegalArgumentException("金额必须大于 0");
        }
        String type = LedgerCategoryCatalog.normalizeType(request.getType());
        LedgerCategoryCatalog.Category category = LedgerCategoryCatalog.resolve(
                type, request.getCategoryKey(), request.getCategoryName(), customs);
        LocalDate date = request.getEntryDate() != null ? request.getEntryDate() : LocalDate.now(CHINA_ZONE);

        entry.setType(type);
        entry.setAmount(scale(request.getAmount()));
        entry.setCategoryKey(category.key());
        entry.setCategoryName(category.name());
        entry.setCategoryEmoji(request.getCategoryEmoji() != null && !request.getCategoryEmoji().isBlank()
                ? trimToMax(request.getCategoryEmoji(), 16)
                : category.emoji());
        String title = request.getTitle() != null && !request.getTitle().isBlank()
                ? request.getTitle().trim()
                : category.name();
        entry.setTitle(trimToMax(title, 100));
        entry.setNote(trimToMax(request.getNote(), 300));
        entry.setEntryDate(date);
        entry.setYear(date.getYear());
        entry.setMonth(date.getMonthValue());
        entry.setPaymentMethod(LedgerCategoryCatalog.normalizePaymentMethod(request.getPaymentMethod()));
        entry.setSourceType(normalizeSourceType(request.getSourceType()));
        entry.setRawInput(trimToMax(request.getRawInput(), 500));
    }

    private LedgerDtos.BudgetSummary buildBudgetSummary(Long bookId, int year, int month, List<LedgerEntry> monthEntries) {
        List<LedgerBudget> budgets = budgetRepository.findByBookIdOrderByIdAsc(bookId);
        BigDecimal totalUsed = sumByType(monthEntries, LedgerCategoryCatalog.TYPE_EXPENSE);

        BigDecimal monthlyBudget = null;
        List<LedgerBudget> catBudgets = new ArrayList<>();
        for (LedgerBudget b : budgets) {
            if (LedgerBudget.TOTAL_KEY.equals(b.getCategoryKey())) {
                monthlyBudget = scale(b.getAmount());
            } else if (b.getAmount() != null && b.getAmount().signum() > 0) {
                catBudgets.add(b);
            }
        }

        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(bookId);
        Map<String, BigDecimal> usedByCat = new HashMap<>();
        Map<String, BigDecimal> usedByGroup = new HashMap<>();
        for (LedgerEntry e : monthEntries) {
            if (LedgerCategoryCatalog.TYPE_EXPENSE.equals(e.getType())) {
                usedByCat.merge(e.getCategoryKey(), e.getAmount(), BigDecimal::add);
                LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.resolveParentGroup(
                        LedgerCategoryCatalog.TYPE_EXPENSE, e.getCategoryKey(), e.getCategoryName(), customs);
                usedByGroup.merge(parent.key(), e.getAmount(), BigDecimal::add);
            }
        }
        List<LedgerDtos.CategoryBudgetProgress> catProgress = new ArrayList<>();
        for (LedgerBudget cb : catBudgets) {
            BigDecimal bAmt = scale(cb.getAmount());
            boolean isGroupBudget = LedgerCategoryCatalog.isParentGroupKey(cb.getCategoryKey(), customs);
            BigDecimal used = scale(isGroupBudget
                    ? usedByGroup.getOrDefault(cb.getCategoryKey(), BigDecimal.ZERO)
                    : usedByCat.getOrDefault(cb.getCategoryKey(), BigDecimal.ZERO));
            BigDecimal rem = scale(bAmt.subtract(used));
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
                    null, scale(totalUsed), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    0.0, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), "NONE", catProgress);
        }

        BigDecimal remaining = scale(monthlyBudget.subtract(totalUsed));
        double usedPercent = totalUsed.multiply(BigDecimal.valueOf(100))
                .divide(monthlyBudget, 1, RoundingMode.HALF_UP).doubleValue();

        YearMonth ym = YearMonth.of(year, month);
        LocalDate today = LocalDate.now(CHINA_ZONE);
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
                monthlyBudget, scale(totalUsed), remaining, usedPercent, dailyAvailable,
                budgetStatus(usedPercent), catProgress);
    }

    private String budgetStatus(double pct) {
        if (pct > 100.0) return "EXCEEDED";
        if (pct >= 80.0) return "WARNING";
        return "NORMAL";
    }

    private int countPendingRecurring(Long bookId, Long accountId, int year, int month) {
        String ym = formatYearMonth(year, month);
        List<LedgerTemplate> list = templateRepository.findByBookIdAndAccountIdOrderByRecurringDescIdDesc(bookId, accountId);
        int count = 0;
        for (LedgerTemplate t : list) {
            if (t.isRecurring() && !ym.equals(t.getLastAppliedMonth())) {
                count++;
            }
        }
        return count;
    }

    private void applyTemplateRequest(
            LedgerTemplate t, LedgerDtos.TemplateRequest req, List<LedgerCustomCategory> customs) {
        String name = req.getName() == null ? "" : req.getName().trim();
        if (name.isEmpty()) throw new IllegalArgumentException("请填写模板名称");
        if (req.getAmount() == null || req.getAmount().signum() <= 0) {
            throw new IllegalArgumentException("金额必须大于 0");
        }
        String type = LedgerCategoryCatalog.normalizeType(req.getType());
        LedgerCategoryCatalog.Category cat = LedgerCategoryCatalog.resolve(
                type, req.getCategoryKey(), req.getCategoryName(), customs);
        t.setName(trimToMax(name, 60));
        t.setType(type);
        t.setAmount(scale(req.getAmount()));
        t.setCategoryKey(cat.key());
        t.setCategoryName(cat.name());
        t.setCategoryEmoji(cat.emoji());
        String title = req.getTitle() != null && !req.getTitle().isBlank() ? req.getTitle().trim() : name;
        t.setTitle(trimToMax(title, 100));
        t.setNote(trimToMax(req.getNote(), 300));
        t.setPaymentMethod(LedgerCategoryCatalog.normalizePaymentMethod(req.getPaymentMethod()));
        t.setRecurring(req.isRecurring());
        if (req.isRecurring()) {
            int day = req.getDayOfMonth() == null ? 1 : Math.max(1, Math.min(31, req.getDayOfMonth()));
            t.setDayOfMonth(day);
        } else {
            t.setDayOfMonth(null);
        }
    }

    private LedgerDtos.TemplateView toTemplateView(LedgerTemplate t, String currentYm) {
        return new LedgerDtos.TemplateView(
                t.getId(), t.getBookId(), t.getName(), t.getType(), scale(t.getAmount()),
                t.getCategoryKey(), t.getCategoryName(), t.getTitle(), t.getNote(),
                t.getPaymentMethod(), t.isRecurring(), t.getDayOfMonth(),
                t.getLastAppliedMonth(), currentYm.equals(t.getLastAppliedMonth()));
    }

    static List<LedgerDtos.SettlementTransfer> simplifyDebts(List<LedgerDtos.SettlementMemberBalance> balances) {
        record Party(Long accountId, String name, BigDecimal[] remain) {}
        List<Party> debtors = new ArrayList<>();
        List<Party> creditors = new ArrayList<>();
        for (LedgerDtos.SettlementMemberBalance b : balances) {
            if (b.netBalance().signum() < 0) {
                debtors.add(new Party(b.accountId(), b.displayName(), new BigDecimal[]{b.netBalance().abs()}));
            } else if (b.netBalance().signum() > 0) {
                creditors.add(new Party(b.accountId(), b.displayName(), new BigDecimal[]{b.netBalance()}));
            }
        }
        debtors.sort((a, b) -> b.remain()[0].compareTo(a.remain()[0]));
        creditors.sort((a, b) -> b.remain()[0].compareTo(a.remain()[0]));

        List<LedgerDtos.SettlementTransfer> transfers = new ArrayList<>();
        int i = 0, j = 0;
        while (i < debtors.size() && j < creditors.size()) {
            Party d = debtors.get(i);
            Party c = creditors.get(j);
            BigDecimal amt = d.remain()[0].min(c.remain()[0]).setScale(2, RoundingMode.HALF_UP);
            if (amt.signum() > 0) {
                transfers.add(new LedgerDtos.SettlementTransfer(
                        d.accountId(), d.name(), c.accountId(), c.name(), amt));
            }
            d.remain()[0] = d.remain()[0].subtract(amt);
            c.remain()[0] = c.remain()[0].subtract(amt);
            if (d.remain()[0].compareTo(new BigDecimal("0.01")) < 0) i++;
            if (c.remain()[0].compareTo(new BigDecimal("0.01")) < 0) j++;
        }
        return transfers;
    }

    private String formatYearMonth(int year, int month) {
        return year + "-" + String.format("%02d", month);
    }

    private String safeText(String value, String fallback, int max) {
        if (value == null || value.isBlank()) return fallback;
        String trimmed = value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    private String safeHexColor(String value, String fallback) {
        if (value != null && value.trim().matches("^#[0-9a-fA-F]{6}$")) {
            return value.trim();
        }
        return fallback;
    }

    private String csvCell(String raw) {
        String s = raw == null ? "" : raw;
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private String formatSourceLabel(String sourceType) {
        if ("VOICE".equalsIgnoreCase(sourceType)) return "语音记账";
        if ("TEXT".equalsIgnoreCase(sourceType)) return "AI文字";
        return "手动记账";
    }

    private String normalizeSourceType(String raw) {
        if (raw == null) return "MANUAL";
        String upper = raw.trim().toUpperCase();
        return switch (upper) {
            case "VOICE", "TEXT", "MANUAL" -> upper;
            default -> "MANUAL";
        };
    }

    private boolean matchesKeyword(LedgerEntry entry, String keyword, List<LedgerCustomCategory> customs) {
        if (keyword == null || keyword.isBlank()) return true;
        String needle = keyword.trim().toLowerCase();
        LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.resolveParentGroup(
                entry.getType(), entry.getCategoryKey(), entry.getCategoryName(), customs);
        return containsIgnoreCase(entry.getTitle(), needle)
                || containsIgnoreCase(entry.getNote(), needle)
                || containsIgnoreCase(entry.getCategoryName(), needle)
                || containsIgnoreCase(parent.name(), needle)
                || containsIgnoreCase(entry.getPaymentMethod(), needle);
    }

    private boolean containsIgnoreCase(String value, String needle) {
        return value != null && value.toLowerCase().contains(needle);
    }

    private void validateYearMonth(int year, int month) {
        if (year < 2000 || year > 2100 || month < 1 || month > 12) {
            throw new IllegalArgumentException("年月参数无效");
        }
    }

    private BigDecimal scale(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private String trimToMax(String text, int max) {
        if (text == null) return null;
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }
}
