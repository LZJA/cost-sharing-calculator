package com.costsharing.calculator.ledger;

import java.util.ArrayList;
import java.util.Comparator;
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
            boolean custom,
            boolean hidden,
            boolean overridden,
            int sortOrder,
            String iconUrl
    ) {
        public ParentGroup(String key, String name, String emoji, String type, String iconName, String color, String bgColor) {
            this(null, key, name, emoji, type, iconName, color, bgColor, false, false, false, 0, null);
        }

        public ParentGroup(
                Long id, String key, String name, String emoji, String type,
                String iconName, String color, String bgColor, boolean custom) {
            this(id, key, name, emoji, type, iconName, color, bgColor, custom, false, false, 0, null);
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
    public static final String DEFAULT_EXPENSE_CATEGORY_KEY = "other_expense";
    public static final String DEFAULT_INCOME_CATEGORY_KEY = "other_income";
    public static final String CUSTOM_GROUP_KEY_PREFIX = "cat_custom_";
    public static final String CUSTOM_GROUP_PARENT_SENTINEL = "__GROUP__";
    public static final String ORIGIN_CUSTOM = "CUSTOM";
    public static final String ORIGIN_BUILTIN_OVERRIDE = "BUILTIN_OVERRIDE";

    public static final List<ParentGroup> EXPENSE_GROUPS = List.of(
            new ParentGroup("cat_food", "餐饮美食", "🍜", TYPE_EXPENSE, "utensils", "#ea580c", "#fff3e8"),
            new ParentGroup("cat_travel", "交通出行", "🚇", TYPE_EXPENSE, "subway", "#2563eb", "#edf4ff"),
            new ParentGroup("cat_life", "日用百货", "🛒", TYPE_EXPENSE, "grocery", "#0d9488", "#e8faf7"),
            new ParentGroup("cat_housing", "住房缴费", "🏠", TYPE_EXPENSE, "home", "#0891b2", "#eaf9fb"),
            new ParentGroup("cat_shopping", "服饰美容", "🛍️", TYPE_EXPENSE, "shopping-bag", "#db2777", "#fdf2f8"),
            new ParentGroup("cat_leisure", "休闲运动", "🎮", TYPE_EXPENSE, "gamepad", "#7c3aed", "#f3efff"),
            new ParentGroup("cat_medical", "医疗健康", "💊", TYPE_EXPENSE, "heart-pulse", "#dc2626", "#fff1f2"),
            new ParentGroup("cat_education", "文化教育", "📚", TYPE_EXPENSE, "book-open", "#4f46e5", "#eef2ff"),
            new ParentGroup("cat_social", "人情社交", "🎁", TYPE_EXPENSE, "gift", "#e11d48", "#fff0f4"),
            new ParentGroup("cat_pet", "母婴宠物", "🐾", TYPE_EXPENSE, "paw-print", "#9333ea", "#faf5ff"),
            new ParentGroup("cat_finance", "金融保险", "🏦", TYPE_EXPENSE, "landmark", "#0284c7", "#ecf7fe"),
            new ParentGroup(DEFAULT_EXPENSE_GROUP_KEY, "其他支出", "📝", TYPE_EXPENSE, "file-text", "#64748b", "#f1f5f9")
    );

    public static final List<ParentGroup> INCOME_GROUPS = List.of(
            new ParentGroup("cat_work_income", "职业收入", "💼", TYPE_INCOME, "briefcase", "#059669", "#ecfdf5"),
            new ParentGroup("cat_asset_income", "理财投资", "📈", TYPE_INCOME, "trending-up", "#0284c7", "#f0f9ff"),
            new ParentGroup("cat_social_income", "人情退款", "🧧", TYPE_INCOME, "red_packet", "#dc2626", "#fef1f1"),
            new ParentGroup(DEFAULT_INCOME_GROUP_KEY, "其他收入", "💰", TYPE_INCOME, "coins", "#d97706", "#fffbeb")
    );

    public static final List<Category> EXPENSE_CATEGORIES = List.of(
            // 餐饮美食
            new Category("dining", "正餐外卖", "🍜", TYPE_EXPENSE, "cat_food", "餐饮美食"),
            new Category("breakfast", "早餐宵夜", "🥟", TYPE_EXPENSE, "cat_food", "餐饮美食"),
            new Category("drink", "奶茶咖啡", "☕", TYPE_EXPENSE, "cat_food", "餐饮美食"),
            new Category("snack", "零食甜品", "🍰", TYPE_EXPENSE, "cat_food", "餐饮美食"),
            new Category("fresh_produce", "买菜生鲜", "🥬", TYPE_EXPENSE, "cat_food", "餐饮美食"),
            // 交通出行
            new Category("subway", "地铁公交", "🚇", TYPE_EXPENSE, "cat_travel", "交通出行"),
            new Category("transport", "打车出行", "🚕", TYPE_EXPENSE, "cat_travel", "交通出行"),
            new Category("bike_commute", "共享单车", "🚲", TYPE_EXPENSE, "cat_travel", "交通出行"),
            new Category("fuel_parking", "加油", "⛽", TYPE_EXPENSE, "cat_travel", "交通出行"),
            new Category("train_flight", "火车机票", "🚄", TYPE_EXPENSE, "cat_travel", "交通出行"),
            // 日用百货
            new Category("daily_goods", "日用消耗", "🧴", TYPE_EXPENSE, "cat_life", "日用百货"),
            new Category("supermarket", "超市便利", "🛒", TYPE_EXPENSE, "cat_life", "日用百货"),
            new Category("home_furnish", "家居百货", "🛋️", TYPE_EXPENSE, "cat_life", "日用百货"),
            new Category("express_service", "快递服务", "📦", TYPE_EXPENSE, "cat_life", "日用百货"),
            // 住房缴费
            new Category("housing", "房租物业", "🏠", TYPE_EXPENSE, "cat_housing", "住房缴费"),
            new Category("utilities", "水电燃气", "⚡", TYPE_EXPENSE, "cat_housing", "住房缴费"),
            new Category("communication", "话费宽带", "📶", TYPE_EXPENSE, "cat_housing", "住房缴费"),
            // 服饰美容
            new Category("shopping", "服饰鞋包", "👕", TYPE_EXPENSE, "cat_shopping", "服饰美容"),
            new Category("beauty", "护肤美妆", "💄", TYPE_EXPENSE, "cat_shopping", "服饰美容"),
            // 休闲运动
            new Category("entertainment", "电影玩乐", "🎬", TYPE_EXPENSE, "cat_leisure", "休闲运动"),
            new Category("fitness", "运动健身", "🏋️", TYPE_EXPENSE, "cat_leisure", "休闲运动"),
            new Category("game_recharge", "游戏充值", "🎮", TYPE_EXPENSE, "cat_leisure", "休闲运动"),
            new Category("subscription", "会员订阅", "👑", TYPE_EXPENSE, "cat_leisure", "休闲运动"),
            // 医疗健康
            new Category("medical", "看病买药", "💊", TYPE_EXPENSE, "cat_medical", "医疗健康"),
            new Category("checkup", "体检保健", "🩺", TYPE_EXPENSE, "cat_medical", "医疗健康"),
            // 文化教育
            new Category("education", "书籍课程", "🎓", TYPE_EXPENSE, "cat_education", "文化教育"),
            new Category("stationery", "文具办公", "✏️", TYPE_EXPENSE, "cat_education", "文化教育"),
            // 人情社交
            new Category("social", "请客送礼", "🎁", TYPE_EXPENSE, "cat_social", "人情社交"),
            new Category("red_packet_out", "红包份子", "🧧", TYPE_EXPENSE, "cat_social", "人情社交"),
            new Category("family_care", "孝敬家人", "❤️", TYPE_EXPENSE, "cat_social", "人情社交"),
            // 母婴宠物
            new Category("pet", "宠物开销", "🐾", TYPE_EXPENSE, "cat_pet", "母婴宠物"),
            new Category("baby", "母婴亲子", "🍼", TYPE_EXPENSE, "cat_pet", "母婴宠物"),
            // 金融保险
            new Category("loan_repay", "房贷车贷", "🏦", TYPE_EXPENSE, "cat_finance", "金融保险"),
            new Category("insurance", "商业保险", "🛡️", TYPE_EXPENSE, "cat_finance", "金融保险"),
            // 其他支出
            new Category("other_expense", "其他支出", "📝", TYPE_EXPENSE, DEFAULT_EXPENSE_GROUP_KEY, "其他支出")
    );

    public static final List<Category> INCOME_CATEGORIES = List.of(
            new Category("salary", "工资薪金", "💼", TYPE_INCOME, "cat_work_income", "职业收入"),
            new Category("bonus", "奖金绩效", "🎁", TYPE_INCOME, "cat_work_income", "职业收入"),
            new Category("side_income", "副业兼职", "💡", TYPE_INCOME, "cat_work_income", "职业收入"),
            new Category("reimburse", "报销补贴", "💸", TYPE_INCOME, "cat_work_income", "职业收入"),
            new Category("investment", "理财基金", "📈", TYPE_INCOME, "cat_asset_income", "理财投资"),
            new Category("interest", "利息分红", "🏦", TYPE_INCOME, "cat_asset_income", "理财投资"),
            new Category("secondhand", "闲置变现", "📦", TYPE_INCOME, "cat_asset_income", "理财投资"),
            new Category("red_packet", "红包转账", "🧧", TYPE_INCOME, "cat_social_income", "人情退款"),
            new Category("refund", "退款返现", "↩️", TYPE_INCOME, "cat_social_income", "人情退款"),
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

    public static boolean isBuiltinOverride(LedgerCustomCategory custom) {
        if (custom == null) return false;
        if (ORIGIN_BUILTIN_OVERRIDE.equalsIgnoreCase(custom.getOrigin())) return true;
        String key = custom.getCategoryKey();
        if (key == null || key.isBlank()) return false;
        return findSystemGroupAny(key) != null || findSystemCategoryAny(key) != null;
    }

    public static boolean isHidden(LedgerCustomCategory custom) {
        return custom != null && Boolean.TRUE.equals(custom.getHidden());
    }

    public static boolean isFallbackGroupKey(String key) {
        if (key == null || key.isBlank()) return false;
        String k = key.trim().toLowerCase();
        return DEFAULT_EXPENSE_GROUP_KEY.equals(k) || DEFAULT_INCOME_GROUP_KEY.equals(k);
    }

    public static boolean isFallbackCategoryKey(String key) {
        if (key == null || key.isBlank()) return false;
        String k = key.trim().toLowerCase();
        return DEFAULT_EXPENSE_CATEGORY_KEY.equals(k) || DEFAULT_INCOME_CATEGORY_KEY.equals(k);
    }

    public static ParentGroup findSystemGroup(String type, String key) {
        if (key == null || key.isBlank()) return null;
        String k = key.trim().toLowerCase();
        for (ParentGroup g : groupsForType(normalizeType(type))) {
            if (g.key().equalsIgnoreCase(k)) return g;
        }
        return null;
    }

    public static ParentGroup findSystemGroupAny(String key) {
        if (key == null || key.isBlank()) return null;
        ParentGroup exp = findSystemGroup(TYPE_EXPENSE, key);
        if (exp != null) return exp;
        return findSystemGroup(TYPE_INCOME, key);
    }

    public static Category findSystemCategoryAny(String key) {
        if (key == null || key.isBlank()) return null;
        Category exp = findSystemCategory(TYPE_EXPENSE, key);
        if (exp != null) return exp;
        return findSystemCategory(TYPE_INCOME, key);
    }

    public static boolean isCustomGroup(LedgerCustomCategory custom) {
        if (custom == null) return false;
        if (CUSTOM_GROUP_PARENT_SENTINEL.equals(custom.getParentKey())) return true;
        String key = custom.getCategoryKey();
        if (key != null && key.trim().toLowerCase().startsWith(CUSTOM_GROUP_KEY_PREFIX)) return true;
        return key != null && findSystemGroupAny(key) != null;
    }

    public static List<ParentGroup> groupsForType(String type) {
        return TYPE_INCOME.equals(normalizeType(type)) ? INCOME_GROUPS : EXPENSE_GROUPS;
    }

    public static List<ParentGroup> groupsForType(String type, List<LedgerCustomCategory> customCategories) {
        return groupsForType(type, customCategories, false);
    }

    public static List<ParentGroup> groupsForType(
            String type, List<LedgerCustomCategory> customCategories, boolean includeHidden) {
        String normalizedType = normalizeType(type);
        List<ParentGroup> builtIn = groupsForType(normalizedType);
        Map<String, LedgerCustomCategory> overridesByKey = new LinkedHashMap<>();
        List<LedgerCustomCategory> customGroupRows = new ArrayList<>();

        if (customCategories != null) {
            for (LedgerCustomCategory c : customCategories) {
                if (c == null || !isCustomGroup(c)) continue;
                if (!normalizedType.equals(normalizeType(c.getType()))) continue;
                String k = c.getCategoryKey() == null ? "" : c.getCategoryKey().trim().toLowerCase();
                if (k.isEmpty()) continue;
                if (findSystemGroup(normalizedType, k) != null) {
                    overridesByKey.put(k, c);
                } else {
                    customGroupRows.add(c);
                }
            }
        }

        List<ParentGroup> merged = new ArrayList<>(builtIn.size() + customGroupRows.size());
        int fallbackDefaultOrder = (builtIn.size() + customGroupRows.size() + 10) * 10;

        for (int i = 0; i < builtIn.size(); i++) {
            ParentGroup g = builtIn.get(i);
            LedgerCustomCategory ov = overridesByKey.get(g.key().toLowerCase());
            boolean fallback = isFallbackGroupKey(g.key());
            int defaultOrder = fallback ? fallbackDefaultOrder : (i + 1) * 10;
            boolean hidden = !fallback && isHidden(ov);
            if (!includeHidden && hidden) continue;
            if (ov == null) {
                merged.add(new ParentGroup(
                        null, g.key(), g.name(), g.emoji(), g.type(),
                        g.iconName(), g.color(), g.bgColor(),
                        false, false, false, defaultOrder, null));
            } else {
                int order = (ov.getSortOrder() != null && ov.getSortOrder() > 0) ? ov.getSortOrder() : defaultOrder;
                merged.add(new ParentGroup(
                        ov.getId(),
                        g.key(),
                        ov.getName() != null && !ov.getName().isBlank() ? ov.getName() : g.name(),
                        g.emoji(),
                        g.type(),
                        ov.getIconName() != null && !ov.getIconName().isBlank() ? ov.getIconName() : g.iconName(),
                        ov.getColor() != null && !ov.getColor().isBlank() ? ov.getColor() : g.color(),
                        ov.getBgColor() != null && !ov.getBgColor().isBlank() ? ov.getBgColor() : g.bgColor(),
                        false,
                        hidden,
                        true,
                        order,
                        ov.getIconUrl()));
            }
        }

        int customIdx = 0;
        for (LedgerCustomCategory c : customGroupRows) {
            boolean hidden = isHidden(c);
            if (!includeHidden && hidden) continue;
            int defaultOrder = builtIn.size() * 10 + (++customIdx);
            int order = (c.getSortOrder() != null && c.getSortOrder() > 0) ? c.getSortOrder() : defaultOrder;
            merged.add(new ParentGroup(
                    c.getId(),
                    c.getCategoryKey(),
                    c.getName(),
                    "🏷️",
                    normalizedType,
                    c.getIconName() != null && !c.getIconName().isBlank() ? c.getIconName() : "tag",
                    c.getColor() != null && !c.getColor().isBlank() ? c.getColor() : "#ff6b9d",
                    c.getBgColor() != null && !c.getBgColor().isBlank() ? c.getBgColor() : "#fff0f6",
                    true,
                    hidden,
                    false,
                    order,
                    c.getIconUrl()));
        }

        merged.sort(Comparator.comparingInt(ParentGroup::sortOrder));
        return merged;
    }

    public static ParentGroup findParentGroup(String type, String groupKey) {
        return findParentGroup(type, groupKey, List.of());
    }

    public static ParentGroup findParentGroup(String type, String groupKey, List<LedgerCustomCategory> customCategories) {
        List<ParentGroup> pool = groupsForType(type, customCategories, true);
        if (groupKey != null && !groupKey.isBlank()) {
            String key = groupKey.trim().toLowerCase();
            for (ParentGroup g : pool) {
                if (g.key().equalsIgnoreCase(key)) return g;
            }
        }
        String fallbackKey = TYPE_INCOME.equals(normalizeType(type)) ? DEFAULT_INCOME_GROUP_KEY : DEFAULT_EXPENSE_GROUP_KEY;
        for (ParentGroup g : pool) {
            if (g.key().equalsIgnoreCase(fallbackKey)) return g;
        }
        return pool.get(pool.size() - 1);
    }

    public static ParentGroup findParentGroupAny(String groupKey) {
        return findParentGroupAny(groupKey, List.of());
    }

    public static ParentGroup findParentGroupAny(String groupKey, List<LedgerCustomCategory> customCategories) {
        if (groupKey == null || groupKey.isBlank()) return null;
        String key = groupKey.trim().toLowerCase();
        for (ParentGroup g : groupsForType(TYPE_EXPENSE, customCategories, true)) {
            if (g.key().equalsIgnoreCase(key)) return g;
        }
        for (ParentGroup g : groupsForType(TYPE_INCOME, customCategories, true)) {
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
        List<ParentGroup> allGroups = groupsForType(normalizedType, customCategories, true);
        Map<String, LedgerCustomCategory> subOverrides = new LinkedHashMap<>();
        List<Category> customPool = new ArrayList<>();
        if (customCategories != null) {
            for (LedgerCustomCategory c : customCategories) {
                if (c == null || isCustomGroup(c)) continue;
                if (!normalizedType.equals(normalizeType(c.getType()))) continue;
                String k = c.getCategoryKey() == null ? "" : c.getCategoryKey().trim().toLowerCase();
                if (k.isEmpty()) continue;
                if (findSystemCategory(normalizedType, k) != null) {
                    subOverrides.put(k, c);
                } else {
                    ParentGroup parent = findParentGroup(normalizedType, c.getParentKey(), customCategories);
                    customPool.add(new Category(c.getCategoryKey(), c.getName(), "🏷️", normalizedType, parent.key(), parent.name()));
                }
            }
        }
        List<Category> rawSystemPool = TYPE_INCOME.equals(normalizedType) ? INCOME_CATEGORIES : EXPENSE_CATEGORIES;
        List<Category> systemPool = new ArrayList<>(rawSystemPool.size());
        for (Category c : rawSystemPool) {
            LedgerCustomCategory ov = subOverrides.get(c.key().toLowerCase());
            if (ov != null) {
                ParentGroup parent = findParentGroup(
                        normalizedType,
                        ov.getParentKey() != null && !ov.getParentKey().isBlank() ? ov.getParentKey() : c.parentKey(),
                        customCategories);
                String resolvedName = ov.getName() != null && !ov.getName().isBlank() ? ov.getName() : c.name();
                systemPool.add(new Category(c.key(), resolvedName, c.emoji(), c.type(), parent.key(), parent.name()));
            } else {
                ParentGroup parent = findParentGroup(normalizedType, c.parentKey(), customCategories);
                systemPool.add(new Category(c.key(), c.name(), c.emoji(), c.type(), parent.key(), parent.name()));
            }
        }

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
                if (name.contains("地铁") || name.contains("公交")) {
                    return findSystemExpense("subway");
                }
                if (name.contains("单车") || name.contains("骑行")) {
                    return findSystemExpense("bike_commute");
                }
                if (name.contains("加油") || name.contains("油费")) {
                    return findSystemExpense("fuel_parking");
                }
                if (name.contains("高铁") || name.contains("火车") || name.contains("机票")) {
                    return findSystemExpense("train_flight");
                }
                if (name.contains("水电") || name.contains("水费") || name.contains("电费") || name.contains("燃气")) {
                    return findSystemExpense("utilities");
                }
                if (name.contains("超市") || name.contains("便利店")) {
                    return findSystemExpense("supermarket");
                }
                if (name.contains("日用") || name.contains("日化") || name.contains("生活")) {
                    return findSystemExpense("daily_goods");
                }
                if (name.contains("美妆") || name.contains("护肤") || name.contains("理发") || name.contains("美发")) {
                    return findSystemExpense("beauty");
                }
                if (name.contains("健身") || name.contains("球馆") || name.contains("运动")) {
                    return findSystemExpense("fitness");
                }
                if (name.contains("房贷") || name.contains("车贷") || name.contains("分期")) {
                    return findSystemExpense("loan_repay");
                }
                if (name.contains("保险")) {
                    return findSystemExpense("insurance");
                }
                if (name.contains("母婴") || name.contains("宝宝") || name.contains("奶粉")) {
                    return findSystemExpense("baby");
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
        Map<String, LedgerCustomCategory> subOverrides = new LinkedHashMap<>();
        if (customCategories != null) {
            for (LedgerCustomCategory c : customCategories) {
                if (c != null && !isCustomGroup(c) && type.equals(normalizeType(c.getType())) && c.getCategoryKey() != null) {
                    if (findSystemCategory(type, c.getCategoryKey()) != null) {
                        subOverrides.put(c.getCategoryKey().trim().toLowerCase(), c);
                    }
                }
            }
        }
        for (Category c : systemCats) {
            LedgerCustomCategory ov = subOverrides.get(c.key().toLowerCase());
            if (isHidden(ov)) continue;
            String pKey = (ov != null && ov.getParentKey() != null && !ov.getParentKey().isBlank())
                    ? normalizeParentKey(type, ov.getParentKey(), customCategories)
                    : c.parentKey();
            String label = (ov != null && ov.getName() != null && !ov.getName().isBlank()) ? ov.getName() : c.name();
            if (byGroup.containsKey(pKey)) {
                byGroup.get(pKey).add(c.key() + "(" + label + ")");
            }
        }
        if (customCategories != null) {
            for (LedgerCustomCategory c : customCategories) {
                if (c == null || isCustomGroup(c) || isHidden(c)) continue;
                if (findSystemCategory(type, c.getCategoryKey()) != null) continue;
                if (type.equals(normalizeType(c.getType()))) {
                    String pKey = normalizeParentKey(type, c.getParentKey(), customCategories);
                    if (byGroup.containsKey(pKey)) {
                        byGroup.get(pKey).add(c.getCategoryKey() + "(" + c.getName() + ")");
                    }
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
