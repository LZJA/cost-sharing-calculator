package com.costsharing.calculator.ledger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 成熟记账簿二级分类目录（一级大类 -> 二级细分类目，涵盖支出 + 收入），
 * 兼顾日常细分记账、按大类月/年统计下钻、自定义二级分类归属及老数据 100% 兼容。
 */
public final class LedgerCategoryCatalog {

    public record ParentGroup(
            Long id,
            String key,
            String name,
            String emoji,
            String type,
            String iconName,
            String color,
            String bgColor,
            boolean custom
    ) {
        public ParentGroup(String key, String name, String emoji, String type, String iconName, String color, String bgColor) {
            this(null, key, name, emoji, type, iconName, color, bgColor, false);
        }
    }

    public record Category(
            String key,
            String name,
            String emoji,
            String type,
            String parentKey,
            String parentName
    ) {
        public Category(String key, String name, String emoji, String type) {
            this(key, name, emoji, type,
                    TYPE_INCOME.equals(type) ? DEFAULT_INCOME_GROUP_KEY : DEFAULT_EXPENSE_GROUP_KEY,
                    TYPE_INCOME.equals(type) ? "其他收入" : "其他支出");
        }
    }

    public static final String TYPE_EXPENSE = "EXPENSE";
    public static final String TYPE_INCOME = "INCOME";

    public static final String DEFAULT_EXPENSE_GROUP_KEY = "cat_other_expense";
    public static final String DEFAULT_INCOME_GROUP_KEY = "cat_other_income";
    public static final String CUSTOM_GROUP_KEY_PREFIX = "cat_custom_";
    public static final String CUSTOM_GROUP_PARENT_SENTINEL = "__GROUP__";

    public static final List<ParentGroup> EXPENSE_GROUPS = List.of(
            new ParentGroup("cat_food", "餐饮", "🍜", TYPE_EXPENSE, "utensils", "#ea580c", "#fff3e8"),
            new ParentGroup("cat_life", "居家生活", "🏠", TYPE_EXPENSE, "home", "#0d9488", "#e8faf7"),
            new ParentGroup("cat_travel", "出行旅游", "🚇", TYPE_EXPENSE, "car", "#2563eb", "#edf4ff"),
            new ParentGroup("cat_shopping", "购物消费", "🛍️", TYPE_EXPENSE, "shopping-bag", "#ec4899", "#fdf2f8"),
            new ParentGroup("cat_leisure", "休闲社交", "🎮", TYPE_EXPENSE, "gamepad", "#7c3aed", "#f3efff"),
            new ParentGroup("cat_medical", "医疗健康", "💊", TYPE_EXPENSE, "heart-pulse", "#ef4444", "#fff1f2"),
            new ParentGroup("cat_education", "学习成长", "📚", TYPE_EXPENSE, "book-open", "#4f46e5", "#eef2ff"),
            new ParentGroup("cat_pet", "宠物", "🐾", TYPE_EXPENSE, "paw-print", "#a855f7", "#faf5ff"),
            new ParentGroup(DEFAULT_EXPENSE_GROUP_KEY, "其他支出", "📝", TYPE_EXPENSE, "file-text", "#64748b", "#f1f5f9")
    );

    public static final List<ParentGroup> INCOME_GROUPS = List.of(
            new ParentGroup("cat_work_income", "工作收入", "💼", TYPE_INCOME, "briefcase", "#059669", "#ecfdf5"),
            new ParentGroup("cat_asset_income", "理财回款", "📈", TYPE_INCOME, "trending-up", "#0284c7", "#f0f9ff"),
            new ParentGroup(DEFAULT_INCOME_GROUP_KEY, "其他收入", "💰", TYPE_INCOME, "coins", "#d97706", "#fffbeb")
    );

    public static final List<Category> EXPENSE_CATEGORIES = List.of(
            // 餐饮大类
            new Category("dining", "正餐外卖", "🍜", TYPE_EXPENSE, "cat_food", "餐饮"),
            new Category("fresh_produce", "瓜果蔬菜", "🥬", TYPE_EXPENSE, "cat_food", "餐饮"),
            new Category("drink", "奶茶零食", "☕", TYPE_EXPENSE, "cat_food", "餐饮"),
            // 居家生活大类
            new Category("daily_goods", "生活用品", "🧴", TYPE_EXPENSE, "cat_life", "居家生活"),
            new Category("housing", "居家水电", "🏠", TYPE_EXPENSE, "cat_life", "居家生活"),
            new Category("communication", "通讯网费", "📱", TYPE_EXPENSE, "cat_life", "居家生活"),
            // 出行旅游大类
            new Category("transport", "交通出行", "🚇", TYPE_EXPENSE, "cat_travel", "出行旅游"),
            new Category("travel", "旅行出游", "✈️", TYPE_EXPENSE, "cat_travel", "出行旅游"),
            // 购物消费大类
            new Category("shopping", "购物服饰", "🛍️", TYPE_EXPENSE, "cat_shopping", "购物消费"),
            new Category("digital", "数码家电", "💻", TYPE_EXPENSE, "cat_shopping", "购物消费"),
            // 休闲社交大类
            new Category("entertainment", "休闲娱乐", "🎮", TYPE_EXPENSE, "cat_leisure", "休闲社交"),
            new Category("social", "人情往来", "🧧", TYPE_EXPENSE, "cat_leisure", "休闲社交"),
            // 医疗 / 学习 / 宠物 / 其他
            new Category("medical", "医疗健康", "💊", TYPE_EXPENSE, "cat_medical", "医疗健康"),
            new Category("education", "学习成长", "📚", TYPE_EXPENSE, "cat_education", "学习成长"),
            new Category("pet", "宠物", "🐾", TYPE_EXPENSE, "cat_pet", "宠物"),
            new Category("other_expense", "其他支出", "📝", TYPE_EXPENSE, DEFAULT_EXPENSE_GROUP_KEY, "其他支出")
    );

    public static final List<Category> INCOME_CATEGORIES = List.of(
            new Category("salary", "工资", "💼", TYPE_INCOME, "cat_work_income", "工作收入"),
            new Category("bonus", "奖金", "🎁", TYPE_INCOME, "cat_work_income", "工作收入"),
            new Category("side_income", "副业兼职", "💡", TYPE_INCOME, "cat_work_income", "工作收入"),
            new Category("investment", "理财收益", "📈", TYPE_INCOME, "cat_asset_income", "理财回款"),
            new Category("reimburse", "报销回款", "💸", TYPE_INCOME, "cat_asset_income", "理财回款"),
            new Category("red_packet", "红包转账", "🧧", TYPE_INCOME, DEFAULT_INCOME_GROUP_KEY, "其他收入"),
            new Category("other_income", "其他收入", "💰", TYPE_INCOME, DEFAULT_INCOME_GROUP_KEY, "其他收入")
    );

    public static final List<String> PAYMENT_METHODS = List.of("微信支付", "支付宝", "银行卡", "现金", "其他");

    private LedgerCategoryCatalog() {}

    public static Map<String, Object> catalogPayload() {
        return Map.of(
                "expense", EXPENSE_CATEGORIES,
                "income", INCOME_CATEGORIES,
                "expenseGroups", EXPENSE_GROUPS,
                "incomeGroups", INCOME_GROUPS,
                "paymentMethods", PAYMENT_METHODS
        );
    }

    public static String normalizeType(String rawType) {
        if (rawType != null && TYPE_INCOME.equalsIgnoreCase(rawType.trim())) {
            return TYPE_INCOME;
        }
        return TYPE_EXPENSE;
    }

    public static boolean isCustomGroup(LedgerCustomCategory custom) {
        if (custom == null) return false;
        if (CUSTOM_GROUP_PARENT_SENTINEL.equals(custom.getParentKey())) return true;
        String key = custom.getCategoryKey();
        return key != null && key.trim().toLowerCase().startsWith(CUSTOM_GROUP_KEY_PREFIX);
    }

    public static List<ParentGroup> groupsForType(String type) {
        return TYPE_INCOME.equals(normalizeType(type)) ? INCOME_GROUPS : EXPENSE_GROUPS;
    }

    public static List<ParentGroup> groupsForType(String type, List<LedgerCustomCategory> customCategories) {
        String normalizedType = normalizeType(type);
        List<ParentGroup> builtIn = groupsForType(normalizedType);
        if (customCategories == null || customCategories.isEmpty()) {
            return builtIn;
        }
        List<ParentGroup> customGroups = customCategories.stream()
                .filter(LedgerCategoryCatalog::isCustomGroup)
                .filter(c -> normalizedType.equals(normalizeType(c.getType())))
                .map(c -> new ParentGroup(
                        c.getId(),
                        c.getCategoryKey(),
                        c.getName(),
                        "🏷️",
                        normalizedType,
                        c.getIconName() != null && !c.getIconName().isBlank() ? c.getIconName() : "tag",
                        c.getColor() != null && !c.getColor().isBlank() ? c.getColor() : "#ff6b9d",
                        c.getBgColor() != null && !c.getBgColor().isBlank() ? c.getBgColor() : "#fff0f6",
                        true
                ))
                .toList();
        if (customGroups.isEmpty()) {
            return builtIn;
        }
        // 将自定义一级大类插在「其他支出/其他收入」之前，保证「其他」始终排在末尾
        List<ParentGroup> merged = new ArrayList<>(builtIn.size() + customGroups.size());
        for (int i = 0; i < builtIn.size() - 1; i++) {
            merged.add(builtIn.get(i));
        }
        merged.addAll(customGroups);
        merged.add(builtIn.get(builtIn.size() - 1));
        return merged;
    }

    public static ParentGroup findParentGroup(String type, String groupKey) {
        return findParentGroup(type, groupKey, List.of());
    }

    public static ParentGroup findParentGroup(String type, String groupKey, List<LedgerCustomCategory> customCategories) {
        List<ParentGroup> pool = groupsForType(type, customCategories);
        if (groupKey != null && !groupKey.isBlank()) {
            String key = groupKey.trim().toLowerCase();
            for (ParentGroup g : pool) {
                if (g.key().equalsIgnoreCase(key)) return g;
            }
        }
        return pool.get(pool.size() - 1);
    }

    public static ParentGroup findParentGroupAny(String groupKey) {
        return findParentGroupAny(groupKey, List.of());
    }

    public static ParentGroup findParentGroupAny(String groupKey, List<LedgerCustomCategory> customCategories) {
        if (groupKey == null || groupKey.isBlank()) return null;
        String key = groupKey.trim().toLowerCase();
        for (ParentGroup g : groupsForType(TYPE_EXPENSE, customCategories)) {
            if (g.key().equalsIgnoreCase(key)) return g;
        }
        for (ParentGroup g : groupsForType(TYPE_INCOME, customCategories)) {
            if (g.key().equalsIgnoreCase(key)) return g;
        }
        return null;
    }

    public static boolean isParentGroupKey(String key) {
        return isParentGroupKey(key, List.of());
    }

    public static boolean isParentGroupKey(String key, List<LedgerCustomCategory> customCategories) {
        return findParentGroupAny(key, customCategories) != null;
    }

    public static String normalizeParentKey(String type, String rawParentKey) {
        return normalizeParentKey(type, rawParentKey, List.of());
    }

    public static String normalizeParentKey(String type, String rawParentKey, List<LedgerCustomCategory> customCategories) {
        return findParentGroup(type, rawParentKey, customCategories).key();
    }

    public static ParentGroup resolveParentGroup(
            String type, String categoryKey, String categoryName, List<LedgerCustomCategory> customCategories) {
        String normalizedType = normalizeType(type);
        if (categoryKey != null && !categoryKey.isBlank()) {
            String key = categoryKey.trim().toLowerCase();
            ParentGroup direct = findParentGroupAny(key, customCategories);
            if (direct != null && direct.type().equals(normalizedType)) {
                return direct;
            }
            if (customCategories != null) {
                for (LedgerCustomCategory custom : customCategories) {
                    if (!isCustomGroup(custom)
                            && custom.getCategoryKey() != null
                            && custom.getCategoryKey().equalsIgnoreCase(key)) {
                        return findParentGroup(normalizedType, custom.getParentKey(), customCategories);
                    }
                }
            }
        }
        Category resolved = resolve(normalizedType, categoryKey, categoryName, customCategories);
        return findParentGroup(normalizedType, resolved.parentKey(), customCategories);
    }

    public static Category resolve(String type, String categoryKey, String categoryName) {
        return resolve(type, categoryKey, categoryName, List.of());
    }

    public static Category resolve(
            String type, String categoryKey, String categoryName, List<LedgerCustomCategory> customCategories) {
        String normalizedType = normalizeType(type);
        List<ParentGroup> allGroups = groupsForType(normalizedType, customCategories);
        List<Category> customPool = customCategories == null ? List.of() : customCategories.stream()
                .filter(c -> !isCustomGroup(c))
                .filter(c -> normalizedType.equals(normalizeType(c.getType())))
                .map(c -> {
                    ParentGroup parent = findParentGroup(normalizedType, c.getParentKey(), customCategories);
                    return new Category(c.getCategoryKey(), c.getName(), "🏷️", normalizedType, parent.key(), parent.name());
                })
                .toList();
        List<Category> systemPool = TYPE_INCOME.equals(normalizedType) ? INCOME_CATEGORIES : EXPENSE_CATEGORIES;

        if (categoryKey != null && !categoryKey.isBlank()) {
            String key = categoryKey.trim().toLowerCase();
            // 兼容旧版「买菜日用(grocery)」标识，避免老版本或历史请求落入其他支出
            if ("grocery".equals(key)) {
                key = (categoryName != null && (categoryName.contains("菜") || categoryName.contains("果") || categoryName.contains("生鲜")))
                        ? "fresh_produce"
                        : "daily_goods";
            }
            // 若传入自定义一级大类 key，可直接按该大类入账；若为内置一级大类 key，则映射到该大类下默认首个二级类目
            ParentGroup directGroup = findParentGroupAny(key, customCategories);
            if (directGroup != null && directGroup.type().equals(normalizedType)) {
                if (directGroup.custom()) {
                    return new Category(directGroup.key(), directGroup.name(), directGroup.emoji(),
                            normalizedType, directGroup.key(), directGroup.name());
                }
                for (Category c : systemPool) {
                    if (c.parentKey().equals(directGroup.key())) return c;
                }
            }
            for (Category category : customPool) {
                if (category.key().equalsIgnoreCase(key)) {
                    return category;
                }
            }
            for (Category category : systemPool) {
                if (category.key().equals(key)) {
                    return category;
                }
            }
        }
        if (categoryName != null && !categoryName.isBlank()) {
            String name = categoryName.trim();
            for (Category category : customPool) {
                if (category.name().equals(name) || category.name().contains(name) || name.contains(category.name())) {
                    return category;
                }
            }
            for (Category category : systemPool) {
                if (category.name().equals(name) || category.name().contains(name) || name.contains(category.name())) {
                    return category;
                }
            }
            // 若传入一级大类名称（内置或自定义），优先回落到该大类下首个子类，自定义大类无子类则直接用大类本身
            for (ParentGroup group : allGroups) {
                if (group.name().equals(name) || name.contains(group.name())) {
                    for (Category c : customPool) {
                        if (c.parentKey().equalsIgnoreCase(group.key())) return c;
                    }
                    for (Category c : systemPool) {
                        if (c.parentKey().equalsIgnoreCase(group.key())) return c;
                    }
                    if (group.custom()) {
                        return new Category(group.key(), group.name(), group.emoji(),
                                normalizedType, group.key(), group.name());
                    }
                }
            }
            if (TYPE_EXPENSE.equals(normalizedType)) {
                if (name.contains("菜") || name.contains("果") || name.contains("生鲜")) {
                    return findSystemExpense("fresh_produce");
                }
                if (name.contains("日用") || name.contains("日化") || name.contains("生活")) {
                    return findSystemExpense("daily_goods");
                }
                if (name.contains("数码") || name.contains("家电") || name.contains("手机") || name.contains("电脑")) {
                    return findSystemExpense("digital");
                }
            }
        }
        return systemPool.get(systemPool.size() - 1);
    }

    public static Category findSystemExpense(String key) {
        for (Category c : EXPENSE_CATEGORIES) {
            if (c.key().equals(key)) return c;
        }
        return EXPENSE_CATEGORIES.get(EXPENSE_CATEGORIES.size() - 1);
    }

    public static Category findSystemCategory(String type, String key) {
        if (key == null || key.isBlank()) return null;
        String k = key.trim().toLowerCase();
        List<Category> pool = TYPE_INCOME.equals(normalizeType(type)) ? INCOME_CATEGORIES : EXPENSE_CATEGORIES;
        for (Category c : pool) {
            if (c.key().equals(k)) return c;
        }
        return null;
    }

    public static String normalizePaymentMethod(String rawMethod) {
        if (rawMethod == null || rawMethod.isBlank()) {
            return "微信支付";
        }
        String trimmed = rawMethod.trim();
        if (trimmed.contains("微信")) return "微信支付";
        if (trimmed.contains("支付") || trimmed.contains("花呗")) return "支付宝";
        if (trimmed.contains("卡") || trimmed.contains("信用") || trimmed.contains("储蓄")) return "银行卡";
        if (trimmed.contains("现金")) return "现金";
        return PAYMENT_METHODS.contains(trimmed) ? trimmed : "其他";
    }

    public static String promptCategorySpec() {
        return promptCategorySpec(List.of());
    }

    public static String promptCategorySpec(List<LedgerCustomCategory> customCategories) {
        StringBuilder sb = new StringBuilder();
        sb.append("支出二级分类(EXPENSE，请输出具体的二级 categoryKey)：\n");
        appendGroupedSpec(sb, groupsForType(TYPE_EXPENSE, customCategories), EXPENSE_CATEGORIES, customCategories, TYPE_EXPENSE);
        sb.append("收入二级分类(INCOME，请输出具体的二级 categoryKey)：\n");
        appendGroupedSpec(sb, groupsForType(TYPE_INCOME, customCategories), INCOME_CATEGORIES, customCategories, TYPE_INCOME);
        return sb.toString();
    }

    private static void appendGroupedSpec(
            StringBuilder sb,
            List<ParentGroup> groups,
            List<Category> systemCats,
            List<LedgerCustomCategory> customCategories,
            String type) {
        Map<String, List<String>> byGroup = new LinkedHashMap<>();
        for (ParentGroup g : groups) {
            byGroup.put(g.key(), new ArrayList<>());
        }
        for (Category c : systemCats) {
            byGroup.computeIfAbsent(c.parentKey(), k -> new ArrayList<>())
                    .add(c.key() + "(" + c.name() + ")");
        }
        if (customCategories != null) {
            for (LedgerCustomCategory c : customCategories) {
                if (!isCustomGroup(c) && type.equals(normalizeType(c.getType()))) {
                    String pKey = normalizeParentKey(type, c.getParentKey(), customCategories);
                    byGroup.computeIfAbsent(pKey, k -> new ArrayList<>())
                            .add(c.getCategoryKey() + "(" + c.getName() + ")");
                }
            }
        }
        for (ParentGroup g : groups) {
            List<String> items = byGroup.get(g.key());
            if (items == null || items.isEmpty()) {
                if (g.custom()) {
                    sb.append("  - 【").append(g.name()).append("】：").append(g.key()).append("(").append(g.name()).append(")\n");
                }
                continue;
            }
            sb.append("  - 【").append(g.name()).append("】：").append(String.join(", ", items)).append("\n");
        }
    }
}
