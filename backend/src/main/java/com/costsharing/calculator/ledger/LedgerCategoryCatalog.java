package com.costsharing.calculator.ledger;

import java.util.List;
import java.util.Map;

/**
 * 成熟记账簿标准分类目录（支出 + 收入），兼顾日常高频场景与合租/聚餐分账联动。
 */
public final class LedgerCategoryCatalog {

    public record Category(String key, String name, String emoji, String type) {}

    public static final String TYPE_EXPENSE = "EXPENSE";
    public static final String TYPE_INCOME = "INCOME";

    public static final List<Category> EXPENSE_CATEGORIES = List.of(
            new Category("dining", "餐饮", "🍜", TYPE_EXPENSE),
            new Category("drink", "奶茶零食", "☕", TYPE_EXPENSE),
            new Category("fresh_produce", "瓜果蔬菜", "🥬", TYPE_EXPENSE),
            new Category("daily_goods", "生活用品", "🧴", TYPE_EXPENSE),
            new Category("transport", "交通出行", "🚇", TYPE_EXPENSE),
            new Category("housing", "居家水电", "🏠", TYPE_EXPENSE),
            new Category("shopping", "购物服饰", "🛍️", TYPE_EXPENSE),
            new Category("entertainment", "休闲娱乐", "🎮", TYPE_EXPENSE),
            new Category("communication", "通讯网费", "📱", TYPE_EXPENSE),
            new Category("medical", "医疗健康", "💊", TYPE_EXPENSE),
            new Category("travel", "旅行出游", "✈️", TYPE_EXPENSE),
            new Category("social", "人情往来", "🧧", TYPE_EXPENSE),
            new Category("education", "学习成长", "📚", TYPE_EXPENSE),
            new Category("pet", "宠物", "🐾", TYPE_EXPENSE),
            new Category("other_expense", "其他支出", "📝", TYPE_EXPENSE)
    );

    public static final List<Category> INCOME_CATEGORIES = List.of(
            new Category("salary", "工资", "💼", TYPE_INCOME),
            new Category("bonus", "奖金", "🎁", TYPE_INCOME),
            new Category("reimburse", "报销回款", "💸", TYPE_INCOME),
            new Category("side_income", "副业兼职", "💡", TYPE_INCOME),
            new Category("investment", "理财收益", "📈", TYPE_INCOME),
            new Category("red_packet", "红包转账", "🧧", TYPE_INCOME),
            new Category("other_income", "其他收入", "💰", TYPE_INCOME)
    );

    public static final List<String> PAYMENT_METHODS = List.of("微信支付", "支付宝", "银行卡", "现金", "其他");

    private LedgerCategoryCatalog() {}

    public static Map<String, Object> catalogPayload() {
        return Map.of(
                "expense", EXPENSE_CATEGORIES,
                "income", INCOME_CATEGORIES,
                "paymentMethods", PAYMENT_METHODS
        );
    }

    public static String normalizeType(String rawType) {
        if (rawType != null && TYPE_INCOME.equalsIgnoreCase(rawType.trim())) {
            return TYPE_INCOME;
        }
        return TYPE_EXPENSE;
    }

    public static Category resolve(String type, String categoryKey, String categoryName) {
        return resolve(type, categoryKey, categoryName, List.of());
    }

    public static Category resolve(
            String type, String categoryKey, String categoryName, List<LedgerCustomCategory> customCategories) {
        String normalizedType = normalizeType(type);
        List<Category> customPool = customCategories == null ? List.of() : customCategories.stream()
                .filter(c -> normalizedType.equals(normalizeType(c.getType())))
                .map(c -> new Category(c.getCategoryKey(), c.getName(), "🏷️", normalizedType))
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
            if (TYPE_EXPENSE.equals(normalizedType)) {
                if (name.contains("菜") || name.contains("果") || name.contains("生鲜")) {
                    return findSystemExpense("fresh_produce");
                }
                if (name.contains("日用") || name.contains("日化") || name.contains("生活")) {
                    return findSystemExpense("daily_goods");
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
        sb.append("支出分类(EXPENSE)：");
        for (Category c : EXPENSE_CATEGORIES) {
            sb.append(c.key()).append("(").append(c.name()).append("), ");
        }
        if (customCategories != null) {
            for (LedgerCustomCategory c : customCategories) {
                if (TYPE_EXPENSE.equals(normalizeType(c.getType()))) {
                    sb.append(c.getCategoryKey()).append("(").append(c.getName()).append("), ");
                }
            }
        }
        sb.append("\n收入分类(INCOME)：");
        for (Category c : INCOME_CATEGORIES) {
            sb.append(c.key()).append("(").append(c.name()).append("), ");
        }
        if (customCategories != null) {
            for (LedgerCustomCategory c : customCategories) {
                if (TYPE_INCOME.equals(normalizeType(c.getType()))) {
                    sb.append(c.getCategoryKey()).append("(").append(c.getName()).append("), ");
                }
            }
        }
        return sb.toString();
    }
}
