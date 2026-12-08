package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.AccessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 记账簿分类目录与自定义分类管理服务（一级大类 + 二级细分类目）。
 */
@Service
@RequiredArgsConstructor
public class LedgerCategoryService {

    private final LedgerBookService bookService;
    private final LedgerCustomCategoryRepository customCategoryRepository;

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
            entity.setIconName(LedgerSupport.safeText(request.getIconName(), "tag", 32));
            entity.setColor(LedgerSupport.safeHexColor(request.getColor(), "#ff6b9d"));
            entity.setBgColor(LedgerSupport.safeHexColor(request.getBgColor(), "#fff0f6"));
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
        entity.setIconName(LedgerSupport.safeText(request.getIconName(), "tag", 32));
        entity.setColor(LedgerSupport.safeHexColor(request.getColor(), "#ff6b9d"));
        entity.setBgColor(LedgerSupport.safeHexColor(request.getBgColor(), "#fff0f6"));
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
}
