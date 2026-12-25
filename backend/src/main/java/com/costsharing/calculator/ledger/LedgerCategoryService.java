package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.AccessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 记账簿分类目录与全量类目管理服务（一级大类 + 二级细分类目，支持内置与自定义增删改、排序及恢复）。
 */
@Service
@RequiredArgsConstructor
public class LedgerCategoryService {

    private static final int MAX_CUSTOM_CATEGORIES_PER_BOOK = 60;

    private final LedgerBookService bookService;
    private final LedgerCustomCategoryRepository customCategoryRepository;

    public Map<String, Object> categories() {
        return categories(null, false);
    }

    @Transactional
    public Map<String, Object> categories(Long bookId) {
        return categories(bookId, false);
    }

    @Transactional
    public Map<String, Object> categories(Long bookId, boolean includeHidden) {
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(access.book().getId());

        List<LedgerCategoryCatalog.ParentGroup> expenseGroups =
                LedgerCategoryCatalog.groupsForType(LedgerCategoryCatalog.TYPE_EXPENSE, customs, includeHidden);
        List<LedgerCategoryCatalog.ParentGroup> incomeGroups =
                LedgerCategoryCatalog.groupsForType(LedgerCategoryCatalog.TYPE_INCOME, customs, includeHidden);

        List<LedgerDtos.CategoryItem> expense = buildCategoryItems(
                LedgerCategoryCatalog.TYPE_EXPENSE, customs, expenseGroups, includeHidden);
        List<LedgerDtos.CategoryItem> income = buildCategoryItems(
                LedgerCategoryCatalog.TYPE_INCOME, customs, incomeGroups, includeHidden);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("bookId", access.book().getId());
        result.put("bookName", access.book().getName());
        result.put("personal", access.book().isPersonal());
        result.put("expense", expense);
        result.put("income", income);
        result.put("expenseGroups", expenseGroups);
        result.put("incomeGroups", incomeGroups);
        result.put("paymentMethods", LedgerCategoryCatalog.PAYMENT_METHODS);
        return result;
    }

    private List<LedgerDtos.CategoryItem> buildCategoryItems(
            String type,
            List<LedgerCustomCategory> customs,
            List<LedgerCategoryCatalog.ParentGroup> visibleGroups,
            boolean includeHidden) {
        List<LedgerCategoryCatalog.Category> builtInList = LedgerCategoryCatalog.TYPE_INCOME.equals(type)
                ? LedgerCategoryCatalog.INCOME_CATEGORIES
                : LedgerCategoryCatalog.EXPENSE_CATEGORIES;

        Map<String, LedgerCustomCategory> subOverrides = new LinkedHashMap<>();
        List<LedgerCustomCategory> customSubs = new ArrayList<>();
        for (LedgerCustomCategory c : customs) {
            if (c == null || LedgerCategoryCatalog.isCustomGroup(c)) continue;
            if (!type.equals(LedgerCategoryCatalog.normalizeType(c.getType()))) continue;
            String k = normalizeKey(c.getCategoryKey());
            if (k.isEmpty()) continue;
            if (LedgerCategoryCatalog.findSystemCategory(type, k) != null) {
                subOverrides.put(k, c);
            } else {
                customSubs.add(c);
            }
        }

        Set<String> visibleGroupKeys = new HashSet<>();
        for (LedgerCategoryCatalog.ParentGroup g : visibleGroups) {
            if (!g.hidden()) {
                visibleGroupKeys.add(g.key().toLowerCase());
            }
        }

        List<LedgerDtos.CategoryItem> items = new ArrayList<>(builtInList.size() + customSubs.size());
        for (int i = 0; i < builtInList.size(); i++) {
            LedgerCategoryCatalog.Category c = builtInList.get(i);
            LedgerCustomCategory ov = subOverrides.get(c.key().toLowerCase());
            boolean fallback = LedgerCategoryCatalog.isFallbackCategoryKey(c.key());
            int defaultOrder = (i + 1) * 10;
            String rawParentKey = (ov != null && ov.getParentKey() != null && !ov.getParentKey().isBlank())
                    ? ov.getParentKey()
                    : c.parentKey();
            LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.findParentGroup(type, rawParentKey, customs);
            boolean hidden = !fallback && (LedgerCategoryCatalog.isHidden(ov) || parent.hidden());
            if (!includeHidden && (hidden || !visibleGroupKeys.contains(parent.key().toLowerCase()))) {
                continue;
            }
            if (ov == null) {
                items.add(new LedgerDtos.CategoryItem(
                        null, c.key(), c.name(), c.emoji(), c.type(),
                        c.key(), null, null, false,
                        parent.key(), parent.name(), "CATEGORY",
                        hidden, false, defaultOrder, null));
            } else {
                int order = (ov.getSortOrder() != null && ov.getSortOrder() > 0) ? ov.getSortOrder() : defaultOrder;
                items.add(new LedgerDtos.CategoryItem(
                        ov.getId(),
                        c.key(),
                        ov.getName() != null && !ov.getName().isBlank() ? ov.getName() : c.name(),
                        c.emoji(),
                        c.type(),
                        ov.getIconName() != null && !ov.getIconName().isBlank() ? ov.getIconName() : c.key(),
                        ov.getColor(),
                        ov.getBgColor(),
                        false,
                        parent.key(),
                        parent.name(),
                        "CATEGORY",
                        hidden,
                        true,
                        order,
                        ov.getIconUrl()));
            }
        }

        int customIdx = 0;
        for (LedgerCustomCategory c : customSubs) {
            LedgerCategoryCatalog.ParentGroup parent = LedgerCategoryCatalog.findParentGroup(type, c.getParentKey(), customs);
            boolean hidden = LedgerCategoryCatalog.isHidden(c) || parent.hidden();
            if (!includeHidden && (hidden || !visibleGroupKeys.contains(parent.key().toLowerCase()))) {
                continue;
            }
            int defaultOrder = (builtInList.size() + (++customIdx)) * 10;
            int order = (c.getSortOrder() != null && c.getSortOrder() > 0) ? c.getSortOrder() : defaultOrder;
            items.add(new LedgerDtos.CategoryItem(
                    c.getId(),
                    c.getCategoryKey(),
                    c.getName(),
                    "🏷️",
                    type,
                    c.getIconName(),
                    c.getColor(),
                    c.getBgColor(),
                    true,
                    parent.key(),
                    parent.name(),
                    "CATEGORY",
                    hidden,
                    false,
                    order,
                    c.getIconUrl()));
        }

        items.sort(Comparator.comparingInt(LedgerDtos.CategoryItem::sortOrder));
        return items;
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
        long customCount = existing.stream().filter(c -> !LedgerCategoryCatalog.isBuiltinOverride(c)).count();
        if (customCount >= MAX_CUSTOM_CATEGORIES_PER_BOOK) {
            throw new IllegalArgumentException("每个账本最多创建 " + MAX_CUSTOM_CATEGORIES_PER_BOOK + " 个自定义分类（含一级大类与二级分类）");
        }

        if (isGroup) {
            boolean dup = LedgerCategoryCatalog.groupsForType(type, existing, false).stream()
                    .anyMatch(g -> name.equals(g.name()));
            if (dup) {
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
            entity.setOrigin(LedgerCategoryCatalog.ORIGIN_CUSTOM);
            entity.setHidden(false);
            entity.setIconUrl(normalizeOptionalUrl(request.getIconUrl()));
            entity.setSortOrder(request.getSortOrder() != null && request.getSortOrder() > 0 ? request.getSortOrder() : 0);
            entity = customCategoryRepository.save(entity);

            return new LedgerDtos.CategoryItem(
                    entity.getId(), entity.getCategoryKey(), entity.getName(), "🏷️",
                    entity.getType(), entity.getIconName(), entity.getColor(), entity.getBgColor(), true,
                    entity.getCategoryKey(), entity.getName(), "GROUP",
                    false, false, entity.getSortOrder() == null ? 0 : entity.getSortOrder(), entity.getIconUrl());
        }

        List<LedgerCategoryCatalog.ParentGroup> visibleGroups = LedgerCategoryCatalog.groupsForType(type, existing, false);
        List<LedgerDtos.CategoryItem> activeItems = buildCategoryItems(type, existing, visibleGroups, false);
        if (activeItems.stream().anyMatch(i -> name.equals(i.name()))) {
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
        entity.setOrigin(LedgerCategoryCatalog.ORIGIN_CUSTOM);
        entity.setHidden(false);
        entity.setIconUrl(normalizeOptionalUrl(request.getIconUrl()));
        entity.setSortOrder(request.getSortOrder() != null && request.getSortOrder() > 0 ? request.getSortOrder() : 0);
        entity = customCategoryRepository.save(entity);

        return new LedgerDtos.CategoryItem(
                entity.getId(), entity.getCategoryKey(), entity.getName(), "🏷️",
                entity.getType(), entity.getIconName(), entity.getColor(), entity.getBgColor(), true,
                parent.key(), parent.name(), "CATEGORY",
                false, false, entity.getSortOrder() == null ? 0 : entity.getSortOrder(), entity.getIconUrl());
    }

    /**
     * 统一编辑分类（同时支持内置大类、内置二级分类、自定义大类与自定义二级分类；共享账本所有成员均可修改）。
     */
    @Transactional
    public LedgerDtos.CategoryItem updateCategory(String rawCategoryKey, LedgerDtos.UpdateCategoryRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("缺少分类修改参数");
        }
        String key = normalizeKey(rawCategoryKey);
        if (key.isEmpty()) {
            throw new IllegalArgumentException("缺少分类标识");
        }
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(request.getBookId());
        Long bookId = access.book().getId();
        List<LedgerCustomCategory> existing = customCategoryRepository.findByBookIdOrderByIdAsc(bookId);

        LedgerCategoryCatalog.ParentGroup sysGroup = LedgerCategoryCatalog.findSystemGroupAny(key);
        LedgerCategoryCatalog.Category sysSub = sysGroup == null ? LedgerCategoryCatalog.findSystemCategoryAny(key) : null;
        LedgerCustomCategory row = existing.stream()
                .filter(c -> key.equalsIgnoreCase(c.getCategoryKey()))
                .findFirst()
                .orElse(null);

        if (sysGroup == null && sysSub == null && row == null) {
            throw new AccessException(404, "分类不存在");
        }

        boolean isGroup = sysGroup != null || (row != null && LedgerCategoryCatalog.isCustomGroup(row));
        String type = sysGroup != null
                ? sysGroup.type()
                : (sysSub != null ? sysSub.type() : LedgerCategoryCatalog.normalizeType(row.getType()));

        String nextName = request.getName() != null ? request.getName().trim() : null;
        if (nextName != null && nextName.isEmpty()) {
            throw new IllegalArgumentException("分类名称不能为空");
        }

        if (isGroup) {
            if (nextName != null) {
                boolean dup = LedgerCategoryCatalog.groupsForType(type, existing, false).stream()
                        .filter(g -> !g.key().equalsIgnoreCase(key))
                        .anyMatch(g -> nextName.equals(g.name()));
                if (dup) {
                    throw new IllegalArgumentException("该一级大类名称已存在");
                }
            }
            if (row == null) {
                row = new LedgerCustomCategory();
                row.setBookId(bookId);
                row.setType(type);
                row.setCategoryKey(sysGroup.key());
                row.setParentKey(LedgerCategoryCatalog.CUSTOM_GROUP_PARENT_SENTINEL);
                row.setOrigin(LedgerCategoryCatalog.ORIGIN_BUILTIN_OVERRIDE);
                row.setName(sysGroup.name());
                row.setIconName(sysGroup.iconName());
                row.setColor(sysGroup.color());
                row.setBgColor(sysGroup.bgColor());
                row.setHidden(false);
                row.setSortOrder(0);
            }
            if (nextName != null) row.setName(nextName);
            if (request.getIconName() != null && !request.getIconName().isBlank()) {
                row.setIconName(LedgerSupport.safeText(request.getIconName(), row.getIconName(), 32));
            }
            if (request.getColor() != null && !request.getColor().isBlank()) {
                row.setColor(LedgerSupport.safeHexColor(request.getColor(), row.getColor()));
            }
            if (request.getBgColor() != null && !request.getBgColor().isBlank()) {
                row.setBgColor(LedgerSupport.safeHexColor(request.getBgColor(), row.getBgColor()));
            }
            if (Boolean.TRUE.equals(request.getClearIconUrl())) {
                row.setIconUrl(null);
            } else if (request.getIconUrl() != null) {
                row.setIconUrl(normalizeOptionalUrl(request.getIconUrl()));
            }
            if (request.getSortOrder() != null && request.getSortOrder() >= 0) {
                row.setSortOrder(request.getSortOrder());
            }
            row.setHidden(false);
            row = customCategoryRepository.save(row);

            boolean isCustom = sysGroup == null;
            return new LedgerDtos.CategoryItem(
                    row.getId(), row.getCategoryKey(), row.getName(),
                    sysGroup != null ? sysGroup.emoji() : "🏷️",
                    type, row.getIconName(), row.getColor(), row.getBgColor(),
                    isCustom, row.getCategoryKey(), row.getName(), "GROUP",
                    false, !isCustom, row.getSortOrder() == null ? 0 : row.getSortOrder(), row.getIconUrl());
        }

        // 二级子类编辑
        if (nextName != null) {
            List<LedgerCategoryCatalog.ParentGroup> visibleGroups = LedgerCategoryCatalog.groupsForType(type, existing, false);
            boolean dup = buildCategoryItems(type, existing, visibleGroups, false).stream()
                    .filter(i -> !i.key().equalsIgnoreCase(key))
                    .anyMatch(i -> nextName.equals(i.name()));
            if (dup) {
                throw new IllegalArgumentException("该二级分类名称已存在");
            }
        }
        if (row == null) {
            row = new LedgerCustomCategory();
            row.setBookId(bookId);
            row.setType(type);
            row.setCategoryKey(sysSub.key());
            row.setParentKey(sysSub.parentKey());
            row.setOrigin(LedgerCategoryCatalog.ORIGIN_BUILTIN_OVERRIDE);
            row.setName(sysSub.name());
            row.setIconName(sysSub.key());
            LedgerCategoryCatalog.ParentGroup defaultParent = LedgerCategoryCatalog.findParentGroup(type, sysSub.parentKey(), existing);
            row.setColor(defaultParent.color());
            row.setBgColor(defaultParent.bgColor());
            row.setHidden(false);
            row.setSortOrder(0);
        }
        if (nextName != null) row.setName(nextName);
        if (request.getParentKey() != null && !request.getParentKey().isBlank()) {
            LedgerCategoryCatalog.ParentGroup newParent = LedgerCategoryCatalog.findParentGroup(type, request.getParentKey(), existing);
            row.setParentKey(newParent.key());
        }
        if (request.getIconName() != null && !request.getIconName().isBlank()) {
            row.setIconName(LedgerSupport.safeText(request.getIconName(), row.getIconName(), 32));
        }
        if (request.getColor() != null && !request.getColor().isBlank()) {
            row.setColor(LedgerSupport.safeHexColor(request.getColor(), row.getColor()));
        }
        if (request.getBgColor() != null && !request.getBgColor().isBlank()) {
            row.setBgColor(LedgerSupport.safeHexColor(request.getBgColor(), row.getBgColor()));
        }
        if (Boolean.TRUE.equals(request.getClearIconUrl())) {
            row.setIconUrl(null);
        } else if (request.getIconUrl() != null) {
            row.setIconUrl(normalizeOptionalUrl(request.getIconUrl()));
        }
        if (request.getSortOrder() != null && request.getSortOrder() >= 0) {
            row.setSortOrder(request.getSortOrder());
        }
        row.setHidden(false);
        row = customCategoryRepository.save(row);

        LedgerCategoryCatalog.ParentGroup resolvedParent = LedgerCategoryCatalog.findParentGroup(type, row.getParentKey(), existing);
        boolean isCustom = sysSub == null;
        return new LedgerDtos.CategoryItem(
                row.getId(), row.getCategoryKey(), row.getName(),
                sysSub != null ? sysSub.emoji() : "🏷️",
                type, row.getIconName(), row.getColor(), row.getBgColor(),
                isCustom, resolvedParent.key(), resolvedParent.name(), "CATEGORY",
                false, !isCustom, row.getSortOrder() == null ? 0 : row.getSortOrder(), row.getIconUrl());
    }

    /**
     * 统一删除分类（内置类目软删除 hidden=true 可随时恢复，自定义类目物理删除；兜底「其他」不可删除）。
     */
    @Transactional
    public void deleteCategory(String rawCategoryKey, Long bookId, String rawType, boolean migrateChildren) {
        String key = normalizeKey(rawCategoryKey);
        if (key.isEmpty()) {
            throw new IllegalArgumentException("缺少分类标识");
        }
        if (LedgerCategoryCatalog.isFallbackGroupKey(key) || LedgerCategoryCatalog.isFallbackCategoryKey(key)) {
            throw new IllegalArgumentException("兜底分类不可删除，可重命名或修改图标");
        }
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        Long resolvedBookId = access.book().getId();
        List<LedgerCustomCategory> existing = customCategoryRepository.findByBookIdOrderByIdAsc(resolvedBookId);

        LedgerCategoryCatalog.ParentGroup sysGroup = LedgerCategoryCatalog.findSystemGroupAny(key);
        LedgerCategoryCatalog.Category sysSub = sysGroup == null ? LedgerCategoryCatalog.findSystemCategoryAny(key) : null;
        LedgerCustomCategory row = existing.stream()
                .filter(c -> key.equalsIgnoreCase(c.getCategoryKey()))
                .findFirst()
                .orElse(null);

        if (sysGroup == null && sysSub == null && row == null) {
            throw new AccessException(404, "分类不存在");
        }

        boolean isGroup = sysGroup != null || (row != null && LedgerCategoryCatalog.isCustomGroup(row));
        String type = sysGroup != null
                ? sysGroup.type()
                : (sysSub != null ? sysSub.type() : LedgerCategoryCatalog.normalizeType(row.getType()));

        if (isGroup) {
            String fallbackParent = LedgerCategoryCatalog.TYPE_INCOME.equals(type)
                    ? LedgerCategoryCatalog.DEFAULT_INCOME_GROUP_KEY
                    : LedgerCategoryCatalog.DEFAULT_EXPENSE_GROUP_KEY;

            // 1. 处理该大类下的自定义子类
            List<LedgerCustomCategory> toSave = new ArrayList<>();
            List<LedgerCustomCategory> toDelete = new ArrayList<>();
            Map<String, LedgerCustomCategory> subOverrideMap = new HashMap<>();
            for (LedgerCustomCategory c : existing) {
                if (c == null || LedgerCategoryCatalog.isCustomGroup(c)) continue;
                if (!type.equals(LedgerCategoryCatalog.normalizeType(c.getType()))) continue;
                String ck = normalizeKey(c.getCategoryKey());
                if (LedgerCategoryCatalog.findSystemCategory(type, ck) != null) {
                    subOverrideMap.put(ck, c);
                } else if (key.equalsIgnoreCase(c.getParentKey())) {
                    if (migrateChildren) {
                        c.setParentKey(fallbackParent);
                        toSave.add(c);
                    } else {
                        toDelete.add(c);
                    }
                }
            }

            // 2. 处理该大类下的内置子类
            List<LedgerCategoryCatalog.Category> builtIns = LedgerCategoryCatalog.TYPE_INCOME.equals(type)
                    ? LedgerCategoryCatalog.INCOME_CATEGORIES
                    : LedgerCategoryCatalog.EXPENSE_CATEGORIES;
            for (LedgerCategoryCatalog.Category bc : builtIns) {
                LedgerCustomCategory ov = subOverrideMap.get(bc.key().toLowerCase());
                String effectiveParent = (ov != null && ov.getParentKey() != null && !ov.getParentKey().isBlank())
                        ? ov.getParentKey()
                        : bc.parentKey();
                if (!key.equalsIgnoreCase(effectiveParent)) continue;
                if (ov == null) {
                    ov = new LedgerCustomCategory();
                    ov.setBookId(resolvedBookId);
                    ov.setType(type);
                    ov.setCategoryKey(bc.key());
                    ov.setOrigin(LedgerCategoryCatalog.ORIGIN_BUILTIN_OVERRIDE);
                    ov.setName(bc.name());
                    ov.setIconName(bc.key());
                    LedgerCategoryCatalog.ParentGroup pg = LedgerCategoryCatalog.findParentGroup(type, bc.parentKey(), existing);
                    ov.setColor(pg.color());
                    ov.setBgColor(pg.bgColor());
                    ov.setSortOrder(0);
                }
                if (migrateChildren) {
                    ov.setParentKey(fallbackParent);
                    if (ov.getHidden() == null) ov.setHidden(false);
                } else {
                    ov.setParentKey(effectiveParent);
                    ov.setHidden(true);
                }
                toSave.add(ov);
            }

            if (!toSave.isEmpty()) customCategoryRepository.saveAll(toSave);
            if (!toDelete.isEmpty()) customCategoryRepository.deleteAll(toDelete);

            if (sysGroup != null) {
                if (row == null) {
                    row = new LedgerCustomCategory();
                    row.setBookId(resolvedBookId);
                    row.setType(type);
                    row.setCategoryKey(sysGroup.key());
                    row.setParentKey(LedgerCategoryCatalog.CUSTOM_GROUP_PARENT_SENTINEL);
                    row.setOrigin(LedgerCategoryCatalog.ORIGIN_BUILTIN_OVERRIDE);
                    row.setName(sysGroup.name());
                    row.setIconName(sysGroup.iconName());
                    row.setColor(sysGroup.color());
                    row.setBgColor(sysGroup.bgColor());
                    row.setSortOrder(0);
                }
                row.setHidden(true);
                customCategoryRepository.save(row);
            } else if (row != null) {
                customCategoryRepository.delete(row);
            }
            return;
        }

        // 二级子类删除
        if (sysSub != null) {
            if (row == null) {
                row = new LedgerCustomCategory();
                row.setBookId(resolvedBookId);
                row.setType(type);
                row.setCategoryKey(sysSub.key());
                row.setParentKey(sysSub.parentKey());
                row.setOrigin(LedgerCategoryCatalog.ORIGIN_BUILTIN_OVERRIDE);
                row.setName(sysSub.name());
                row.setIconName(sysSub.key());
                LedgerCategoryCatalog.ParentGroup pg = LedgerCategoryCatalog.findParentGroup(type, sysSub.parentKey(), existing);
                row.setColor(pg.color());
                row.setBgColor(pg.bgColor());
                row.setSortOrder(0);
            }
            row.setHidden(true);
            customCategoryRepository.save(row);
        } else if (row != null) {
            customCategoryRepository.delete(row);
        }
    }

    /**
     * 一键恢复内置分类（清除改名/隐藏/自定义覆写，回归系统默认；恢复大类时同步恢复其名下被隐藏的内置子类）。
     */
    @Transactional
    public void restoreCategory(String rawCategoryKey, Long bookId, String rawType) {
        String key = normalizeKey(rawCategoryKey);
        if (key.isEmpty()) {
            throw new IllegalArgumentException("缺少分类标识");
        }
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        Long resolvedBookId = access.book().getId();

        LedgerCategoryCatalog.ParentGroup sysGroup = LedgerCategoryCatalog.findSystemGroupAny(key);
        LedgerCategoryCatalog.Category sysSub = sysGroup == null ? LedgerCategoryCatalog.findSystemCategoryAny(key) : null;
        if (sysGroup == null && sysSub == null) {
            throw new IllegalArgumentException("仅内置分类支持恢复默认");
        }

        customCategoryRepository.findByBookIdAndCategoryKey(resolvedBookId, sysGroup != null ? sysGroup.key() : sysSub.key())
                .ifPresent(customCategoryRepository::delete);

        if (sysGroup != null) {
            List<LedgerCustomCategory> existing = customCategoryRepository.findByBookIdOrderByIdAsc(resolvedBookId);
            List<LedgerCustomCategory> childrenToRestore = new ArrayList<>();
            for (LedgerCustomCategory c : existing) {
                if (!LedgerCategoryCatalog.isCustomGroup(c)
                        && LedgerCategoryCatalog.isBuiltinOverride(c)
                        && LedgerCategoryCatalog.isHidden(c)
                        && sysGroup.key().equalsIgnoreCase(c.getParentKey())) {
                    c.setHidden(false);
                    childrenToRestore.add(c);
                }
            }
            if (!childrenToRestore.isEmpty()) {
                customCategoryRepository.saveAll(childrenToRestore);
            }
        } else if (sysSub != null) {
            // 若恢复一个内置子类，而它默认所属的内置大类正处于隐藏态，顺手取消该大类隐藏，避免恢复后不可见
            customCategoryRepository.findByBookIdAndCategoryKey(resolvedBookId, sysSub.parentKey())
                    .filter(LedgerCategoryCatalog::isHidden)
                    .ifPresent(parentOv -> {
                        parentOv.setHidden(false);
                        customCategoryRepository.save(parentOv);
                    });
        }
    }

    /**
     * 批量保存一级大类或指定大类下二级子类的展示顺序。
     */
    @Transactional
    public void reorderCategories(LedgerDtos.ReorderCategoriesRequest request) {
        if (request == null || request.getKeys() == null || request.getKeys().isEmpty()) {
            return;
        }
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(request.getBookId());
        Long bookId = access.book().getId();
        String type = LedgerCategoryCatalog.normalizeType(request.getType());
        boolean isGroup = !"CATEGORY".equalsIgnoreCase(request.getLevel());

        List<LedgerCustomCategory> existing = customCategoryRepository.findByBookIdOrderByIdAsc(bookId);
        Map<String, LedgerCustomCategory> byKey = new HashMap<>();
        for (LedgerCustomCategory c : existing) {
            if (c.getCategoryKey() != null) {
                byKey.put(c.getCategoryKey().trim().toLowerCase(), c);
            }
        }

        List<LedgerCustomCategory> toSave = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int order = 10;
        for (String rawKey : request.getKeys()) {
            String key = normalizeKey(rawKey);
            if (key.isEmpty() || !seen.add(key)) continue;

            LedgerCustomCategory row = byKey.get(key);
            if (row != null) {
                row.setSortOrder(order);
                toSave.add(row);
                order += 10;
                continue;
            }
            if (isGroup) {
                LedgerCategoryCatalog.ParentGroup sysGroup = LedgerCategoryCatalog.findSystemGroup(type, key);
                if (sysGroup != null) {
                    LedgerCustomCategory ov = new LedgerCustomCategory();
                    ov.setBookId(bookId);
                    ov.setType(type);
                    ov.setCategoryKey(sysGroup.key());
                    ov.setParentKey(LedgerCategoryCatalog.CUSTOM_GROUP_PARENT_SENTINEL);
                    ov.setOrigin(LedgerCategoryCatalog.ORIGIN_BUILTIN_OVERRIDE);
                    ov.setName(sysGroup.name());
                    ov.setIconName(sysGroup.iconName());
                    ov.setColor(sysGroup.color());
                    ov.setBgColor(sysGroup.bgColor());
                    ov.setHidden(false);
                    ov.setSortOrder(order);
                    toSave.add(ov);
                    order += 10;
                }
            } else {
                LedgerCategoryCatalog.Category sysSub = LedgerCategoryCatalog.findSystemCategory(type, key);
                if (sysSub != null) {
                    LedgerCategoryCatalog.ParentGroup pg = LedgerCategoryCatalog.findParentGroup(
                            type,
                            request.getParentKey() != null && !request.getParentKey().isBlank()
                                    ? request.getParentKey()
                                    : sysSub.parentKey(),
                            existing);
                    LedgerCustomCategory ov = new LedgerCustomCategory();
                    ov.setBookId(bookId);
                    ov.setType(type);
                    ov.setCategoryKey(sysSub.key());
                    ov.setParentKey(pg.key());
                    ov.setOrigin(LedgerCategoryCatalog.ORIGIN_BUILTIN_OVERRIDE);
                    ov.setName(sysSub.name());
                    ov.setIconName(sysSub.key());
                    ov.setColor(pg.color());
                    ov.setBgColor(pg.bgColor());
                    ov.setHidden(false);
                    ov.setSortOrder(order);
                    toSave.add(ov);
                    order += 10;
                }
            }
        }
        if (!toSave.isEmpty()) {
            customCategoryRepository.saveAll(toSave);
        }
    }

    @Transactional
    public void deleteCustomCategory(Long id) {
        LedgerCustomCategory entity = customCategoryRepository.findById(id)
                .orElseThrow(() -> new AccessException(404, "自定义分类不存在"));
        deleteCategory(entity.getCategoryKey(), entity.getBookId(), entity.getType(), true);
    }

    private static String normalizeKey(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase();
    }

    private static String normalizeOptionalUrl(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return null;
        if (trimmed.length() > 500) {
            throw new IllegalArgumentException("自定义图标地址过长");
        }
        if (!(trimmed.startsWith("https://") || trimmed.startsWith("http://") || trimmed.startsWith("cloud://"))) {
            throw new IllegalArgumentException("不支持的图标地址格式");
        }
        return trimmed;
    }
}
