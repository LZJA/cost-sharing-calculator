import { getFeeDefinitions } from "./formula.js";

export const DEFAULT_EXPENSE_GROUPS = [
  { key: "cat_food", name: "餐饮", emoji: "🍜", type: "EXPENSE", iconName: "utensils", color: "#ea580c", bgColor: "#fff3e8" },
  { key: "cat_beauty", name: "美妆", emoji: "💄", type: "EXPENSE", iconName: "beauty", color: "#ec4899", bgColor: "#fdf2f8" },
  { key: "cat_life", name: "日常", emoji: "🏠", type: "EXPENSE", iconName: "home", color: "#0d9488", bgColor: "#e8faf7" },
  { key: "cat_shopping", name: "购物", emoji: "🛍️", type: "EXPENSE", iconName: "shopping-bag", color: "#db2777", bgColor: "#fdf0f7" },
  { key: "cat_travel", name: "交通", emoji: "🚇", type: "EXPENSE", iconName: "subway", color: "#2563eb", bgColor: "#edf4ff" },
  { key: "cat_leisure", name: "娱乐", emoji: "🎮", type: "EXPENSE", iconName: "gamepad", color: "#7c3aed", bgColor: "#f3efff" },
  { key: "cat_social", name: "社交", emoji: "🤝", type: "EXPENSE", iconName: "users", color: "#e11d48", bgColor: "#fff0f4" },
  { key: "cat_trip", name: "旅游", emoji: "✈️", type: "EXPENSE", iconName: "travel", color: "#0ea5e9", bgColor: "#eef8ff" },
  { key: "cat_medical", name: "医疗", emoji: "💊", type: "EXPENSE", iconName: "heart-pulse", color: "#dc2626", bgColor: "#fff1f2" },
  { key: "cat_education", name: "学习", emoji: "📚", type: "EXPENSE", iconName: "book-open", color: "#4f46e5", bgColor: "#eef2ff" },
  { key: "cat_other_expense", name: "其他", emoji: "📝", type: "EXPENSE", iconName: "grid", color: "#64748b", bgColor: "#f1f5f9" },
];

export const DEFAULT_INCOME_GROUPS = [
  { key: "cat_work_income", name: "工作收入", emoji: "💼", type: "INCOME", iconName: "briefcase", color: "#059669", bgColor: "#ecfdf5" },
  { key: "cat_asset_income", name: "理财投资", emoji: "📈", type: "INCOME", iconName: "trending-up", color: "#0284c7", bgColor: "#f0f9ff" },
  { key: "cat_social_income", name: "人情退款", emoji: "🧧", type: "INCOME", iconName: "red_packet", color: "#dc2626", bgColor: "#fef1f1" },
  { key: "cat_other_income", name: "其他", emoji: "💰", type: "INCOME", iconName: "grid", color: "#d97706", bgColor: "#fffbeb" },
];

export const DEFAULT_EXPENSE_CATEGORIES = [
  // 1. 餐饮（12）
  { key: "breakfast", name: "早餐", emoji: "🥟", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮" },
  { key: "fruit", name: "水果", emoji: "🍓", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮" },
  { key: "lunch", name: "午餐", emoji: "🍱", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮" },
  { key: "snack", name: "零食", emoji: "🍿", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮" },
  { key: "dinner", name: "晚餐", emoji: "🍽️", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮" },
  { key: "supper", name: "夜宵", emoji: "🍢", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮" },
  { key: "dining", name: "三餐", emoji: "🍜", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮" },
  { key: "beverage", name: "饮料", emoji: "🥤", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮" },
  { key: "drink", name: "奶茶", emoji: "🧋", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮" },
  { key: "coffee", name: "咖啡", emoji: "☕", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮" },
  { key: "dessert", name: "甜品", emoji: "🍰", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮" },
  { key: "fresh_produce", name: "买菜", emoji: "🥬", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮" },
  // 2. 美妆（10）
  { key: "face_cream", name: "面霜", emoji: "🧴", type: "EXPENSE", parentKey: "cat_beauty", parentName: "美妆" },
  { key: "lipstick", name: "口红", emoji: "💄", type: "EXPENSE", parentKey: "cat_beauty", parentName: "美妆" },
  { key: "cleanser", name: "洗面奶", emoji: "🫧", type: "EXPENSE", parentKey: "cat_beauty", parentName: "美妆" },
  { key: "foundation", name: "粉底", emoji: "🪞", type: "EXPENSE", parentKey: "cat_beauty", parentName: "美妆" },
  { key: "hair_acc", name: "头饰", emoji: "🎀", type: "EXPENSE", parentKey: "cat_beauty", parentName: "美妆" },
  { key: "eyeshadow", name: "眼影", emoji: "🎨", type: "EXPENSE", parentKey: "cat_beauty", parentName: "美妆" },
  { key: "beauty", name: "护肤品", emoji: "✨", type: "EXPENSE", parentKey: "cat_beauty", parentName: "美妆" },
  { key: "face_mask", name: "面膜", emoji: "🧖", type: "EXPENSE", parentKey: "cat_beauty", parentName: "美妆" },
  { key: "perfume", name: "香水", emoji: "🌸", type: "EXPENSE", parentKey: "cat_beauty", parentName: "美妆" },
  { key: "spa", name: "SPA", emoji: "💆", type: "EXPENSE", parentKey: "cat_beauty", parentName: "美妆" },
  // 3. 日常（10）
  { key: "daily_goods", name: "日用品", emoji: "🧻", type: "EXPENSE", parentKey: "cat_life", parentName: "日常" },
  { key: "home_furnish", name: "居家", emoji: "🛋️", type: "EXPENSE", parentKey: "cat_life", parentName: "日常" },
  { key: "communication", name: "通讯", emoji: "📱", type: "EXPENSE", parentKey: "cat_life", parentName: "日常" },
  { key: "electricity", name: "电费", emoji: "⚡", type: "EXPENSE", parentKey: "cat_life", parentName: "日常" },
  { key: "water_fee", name: "水费", emoji: "💧", type: "EXPENSE", parentKey: "cat_life", parentName: "日常" },
  { key: "broadband", name: "宽带", emoji: "📶", type: "EXPENSE", parentKey: "cat_life", parentName: "日常" },
  { key: "gas_fee", name: "燃气", emoji: "🔥", type: "EXPENSE", parentKey: "cat_life", parentName: "日常" },
  { key: "haircut", name: "理发", emoji: "💇", type: "EXPENSE", parentKey: "cat_life", parentName: "日常" },
  { key: "property_fee", name: "物业费", emoji: "🏢", type: "EXPENSE", parentKey: "cat_life", parentName: "日常" },
  { key: "housing", name: "房租", emoji: "🏠", type: "EXPENSE", parentKey: "cat_life", parentName: "日常" },
  // 4. 购物（6）
  { key: "shopping", name: "服饰", emoji: "👕", type: "EXPENSE", parentKey: "cat_shopping", parentName: "购物" },
  { key: "digital", name: "数码", emoji: "📷", type: "EXPENSE", parentKey: "cat_shopping", parentName: "购物" },
  { key: "express_service", name: "快递", emoji: "📦", type: "EXPENSE", parentKey: "cat_shopping", parentName: "购物" },
  { key: "online_shopping", name: "网购", emoji: "🛒", type: "EXPENSE", parentKey: "cat_shopping", parentName: "购物" },
  { key: "supermarket", name: "超市", emoji: "🏪", type: "EXPENSE", parentKey: "cat_shopping", parentName: "购物" },
  { key: "lottery", name: "彩票", emoji: "🎟️", type: "EXPENSE", parentKey: "cat_shopping", parentName: "购物" },
  // 5. 交通（12）
  { key: "flight", name: "飞机", emoji: "✈️", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通" },
  { key: "train_flight", name: "火车", emoji: "🚄", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通" },
  { key: "subway", name: "地铁", emoji: "🚇", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通" },
  { key: "bus", name: "公交", emoji: "🚌", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通" },
  { key: "transport", name: "出租车", emoji: "🚕", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通" },
  { key: "bike_commute", name: "共享单车", emoji: "🚲", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通" },
  { key: "parking", name: "停车", emoji: "🅿️", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通" },
  { key: "fuel_parking", name: "加油", emoji: "⛽", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通" },
  { key: "ev_charge", name: "充电", emoji: "🔋", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通" },
  { key: "car_wash", name: "洗车", emoji: "🚿", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通" },
  { key: "car_repair", name: "维修保养", emoji: "🔧", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通" },
  { key: "car_insurance", name: "汽车保险", emoji: "🛡️", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通" },
  // 6. 娱乐（9）
  { key: "game_recharge", name: "游戏", emoji: "🎮", type: "EXPENSE", parentKey: "cat_leisure", parentName: "娱乐" },
  { key: "ktv", name: "KTV", emoji: "🎤", type: "EXPENSE", parentKey: "cat_leisure", parentName: "娱乐" },
  { key: "fitness", name: "运动", emoji: "🏀", type: "EXPENSE", parentKey: "cat_leisure", parentName: "娱乐" },
  { key: "entertainment", name: "电影", emoji: "🎬", type: "EXPENSE", parentKey: "cat_leisure", parentName: "娱乐" },
  { key: "mahjong", name: "麻将", emoji: "🀄", type: "EXPENSE", parentKey: "cat_leisure", parentName: "娱乐" },
  { key: "amusement", name: "游乐场", emoji: "🎡", type: "EXPENSE", parentKey: "cat_leisure", parentName: "娱乐" },
  { key: "party", name: "聚会", emoji: "🥂", type: "EXPENSE", parentKey: "cat_leisure", parentName: "娱乐" },
  { key: "subscription", name: "付费会员", emoji: "👑", type: "EXPENSE", parentKey: "cat_leisure", parentName: "娱乐" },
  { key: "toy", name: "玩具", emoji: "🧸", type: "EXPENSE", parentKey: "cat_leisure", parentName: "娱乐" },
  // 7. 社交（6）
  { key: "social", name: "亲友", emoji: "🤝", type: "EXPENSE", parentKey: "cat_social", parentName: "社交" },
  { key: "pet", name: "宠物", emoji: "🐾", type: "EXPENSE", parentKey: "cat_social", parentName: "社交" },
  { key: "baby", name: "宝宝", emoji: "👶", type: "EXPENSE", parentKey: "cat_social", parentName: "社交" },
  { key: "family_care", name: "父母", emoji: "❤️", type: "EXPENSE", parentKey: "cat_social", parentName: "社交" },
  { key: "dating", name: "恋爱", emoji: "💑", type: "EXPENSE", parentKey: "cat_social", parentName: "社交" },
  { key: "red_packet_out", name: "红包", emoji: "🧧", type: "EXPENSE", parentKey: "cat_social", parentName: "社交" },
  // 8. 旅游（3）
  { key: "hotel", name: "酒店住宿", emoji: "🏨", type: "EXPENSE", parentKey: "cat_trip", parentName: "旅游" },
  { key: "ticket", name: "门票", emoji: "🎫", type: "EXPENSE", parentKey: "cat_trip", parentName: "旅游" },
  { key: "trip_gear", name: "旅行装备", emoji: "🧳", type: "EXPENSE", parentKey: "cat_trip", parentName: "旅游" },
  // 9. 医疗（6）
  { key: "medical", name: "门诊", emoji: "🏥", type: "EXPENSE", parentKey: "cat_medical", parentName: "医疗" },
  { key: "hospital", name: "住院", emoji: "🛏️", type: "EXPENSE", parentKey: "cat_medical", parentName: "医疗" },
  { key: "pharmacy", name: "药品", emoji: "💊", type: "EXPENSE", parentKey: "cat_medical", parentName: "医疗" },
  { key: "checkup", name: "体检", emoji: "🩺", type: "EXPENSE", parentKey: "cat_medical", parentName: "医疗" },
  { key: "supplement", name: "保健", emoji: "🌿", type: "EXPENSE", parentKey: "cat_medical", parentName: "医疗" },
  { key: "medical_insurance", name: "医保", emoji: "🛡️", type: "EXPENSE", parentKey: "cat_medical", parentName: "医疗" },
  // 10. 学习（5）
  { key: "training", name: "培训", emoji: "🧑‍🏫", type: "EXPENSE", parentKey: "cat_education", parentName: "学习" },
  { key: "tuition", name: "学费", emoji: "🎓", type: "EXPENSE", parentKey: "cat_education", parentName: "学习" },
  { key: "education", name: "书籍", emoji: "📚", type: "EXPENSE", parentKey: "cat_education", parentName: "学习" },
  { key: "stationery", name: "文具", emoji: "✏️", type: "EXPENSE", parentKey: "cat_education", parentName: "学习" },
  { key: "exam", name: "考试", emoji: "📝", type: "EXPENSE", parentKey: "cat_education", parentName: "学习" },
  // 11. 其他（系统兜底，界面留空）
  { key: "other_expense", name: "其他", emoji: "📝", type: "EXPENSE", parentKey: "cat_other_expense", parentName: "其他" },
];

export const DEFAULT_INCOME_CATEGORIES = [
  { key: "salary", name: "工资", emoji: "💼", type: "INCOME", parentKey: "cat_work_income", parentName: "工作收入" },
  { key: "bonus", name: "奖金", emoji: "🎁", type: "INCOME", parentKey: "cat_work_income", parentName: "工作收入" },
  { key: "allowance", name: "生活费", emoji: "🐷", type: "INCOME", parentKey: "cat_work_income", parentName: "工作收入" },
  { key: "side_income", name: "外快兼职", emoji: "💡", type: "INCOME", parentKey: "cat_work_income", parentName: "工作收入" },
  { key: "reimburse", name: "报销", emoji: "💸", type: "INCOME", parentKey: "cat_work_income", parentName: "工作收入" },
  { key: "investment", name: "理财", emoji: "📈", type: "INCOME", parentKey: "cat_asset_income", parentName: "理财投资" },
  { key: "interest", name: "投资收益", emoji: "📊", type: "INCOME", parentKey: "cat_asset_income", parentName: "理财投资" },
  { key: "red_packet", name: "礼金", emoji: "🧧", type: "INCOME", parentKey: "cat_social_income", parentName: "人情退款" },
  { key: "refund", name: "退款", emoji: "↩️", type: "INCOME", parentKey: "cat_social_income", parentName: "人情退款" },
  { key: "other_income", name: "其他", emoji: "💰", type: "INCOME", parentKey: "cat_other_income", parentName: "其他" },
];

const LEGACY_PARENT_ALIAS = {
  cat_housing: "cat_life",
  cat_pet: "cat_social",
  cat_finance: "cat_other_expense",
};

const LEGACY_CATEGORY_PARENT = {
  utilities: "cat_life",
  grocery: "cat_life",
  loan_repay: "cat_other_expense",
  insurance: "cat_other_expense",
  secondhand: "cat_asset_income",
};

export function resolveCategoryParentKey(type, categoryKey, categories = [], groups = null) {
  const isIncome = String(type || "").toUpperCase() === "INCOME";
  const fallback = isIncome ? "cat_other_income" : "cat_other_expense";
  const baseGroups = Array.isArray(groups) && groups.length
    ? groups
    : (isIncome ? DEFAULT_INCOME_GROUPS : DEFAULT_EXPENSE_GROUPS);
  const defaultGroups = isIncome ? DEFAULT_INCOME_GROUPS : DEFAULT_EXPENSE_GROUPS;
  const validGroupKeys = new Set([
    ...baseGroups.map((g) => g?.key).filter(Boolean),
    ...defaultGroups.map((g) => g?.key).filter(Boolean),
  ]);
  const key = String(categoryKey || "").trim().toLowerCase();
  if (!key) return fallback;
  if (validGroupKeys.has(key)) return key;
  if (LEGACY_PARENT_ALIAS[key] && validGroupKeys.has(LEGACY_PARENT_ALIAS[key])) {
    return LEGACY_PARENT_ALIAS[key];
  }

  // 1. 优先查服务端/自定义列表中有合法 parentKey 的项（避免旧后端无 parentKey 字段时遮蔽本地内置映射）
  const dynamicList = Array.isArray(categories) ? categories : [];
  const dynamicHit = dynamicList.find(
    (c) => c && String(c.key || "").toLowerCase() === key && c.parentKey && validGroupKeys.has(c.parentKey)
  );
  if (dynamicHit) {
    return dynamicHit.parentKey;
  }

  // 2. 回退查内置标准分类与历史兼容映射的默认归属大类
  const defaultCats = isIncome ? DEFAULT_INCOME_CATEGORIES : DEFAULT_EXPENSE_CATEGORIES;
  const defaultHit = defaultCats.find((c) => c && String(c.key || "").toLowerCase() === key);
  if (defaultHit?.parentKey && validGroupKeys.has(defaultHit.parentKey)) {
    return defaultHit.parentKey;
  }

  if (LEGACY_CATEGORY_PARENT[key] && validGroupKeys.has(LEGACY_CATEGORY_PARENT[key])) {
    return LEGACY_CATEGORY_PARENT[key];
  }
  return fallback;
}

export function buildCategoryTree(type, categories = [], groups = null) {
  const isIncome = String(type || "").toUpperCase() === "INCOME";
  const baseGroups = Array.isArray(groups) && groups.length
    ? groups
    : (isIncome ? DEFAULT_INCOME_GROUPS : DEFAULT_EXPENSE_GROUPS);
  const items = Array.isArray(categories) && categories.length
    ? categories
    : (isIncome ? DEFAULT_INCOME_CATEGORIES : DEFAULT_EXPENSE_CATEGORIES);
  const map = new Map();
  for (const g of baseGroups) {
    if (!g?.key) continue;
    map.set(g.key, { ...g, children: [] });
  }
  const fallbackKey = isIncome ? "cat_other_income" : "cat_other_expense";
  const fallbackLeafKey = isIncome ? "other_income" : "other_expense";
  for (const cat of items) {
    if (!cat || !cat.key) continue;
    const rawKey = String(cat.key).toLowerCase();
    // 「其他」大类默认留空给用户自行新增：隐藏系统内置兜底占位子项（用户若手动改名过则保留展示）
    if (rawKey === fallbackLeafKey && !cat.custom && !cat.overridden) {
      continue;
    }
    const pKey = cat.parentKey && map.has(cat.parentKey)
      ? cat.parentKey
      : resolveCategoryParentKey(type, cat.key, items, baseGroups);
    const parent = map.get(pKey) || map.get(fallbackKey);
    if (parent) {
      parent.children.push({
        ...cat,
        parentKey: parent.key,
        parentName: parent.name,
      });
    }
  }
  // 自定义大类与「其他」兜底大类即使暂未添加子类也要展示，方便直接记账或继续新增子类
  return Array.from(map.values()).filter(
    (g) => g.children.length > 0 || Boolean(g.custom) || g.key === fallbackKey
  );
}

export function buildCategoryGroupStatsFallback(leafStats = [], type = "EXPENSE", categories = [], groups = null) {
  if (!Array.isArray(leafStats) || !leafStats.length) return [];
  const isIncome = String(type || "").toUpperCase() === "INCOME";
  const baseGroups = Array.isArray(groups) && groups.length
    ? groups
    : (isIncome ? DEFAULT_INCOME_GROUPS : DEFAULT_EXPENSE_GROUPS);
  const groupMeta = new Map(baseGroups.map((g) => [g.key, g]));
  const totalAmount = leafStats.reduce((s, item) => s + Number(item?.amount || 0), 0);
  const buckets = new Map();

  for (const item of leafStats) {
    const pKey = item.parentKey && groupMeta.has(item.parentKey)
      ? item.parentKey
      : resolveCategoryParentKey(type, item.categoryKey, categories, baseGroups);
    const meta = groupMeta.get(pKey) || baseGroups[baseGroups.length - 1];
    if (!buckets.has(meta.key)) {
      buckets.set(meta.key, {
        groupKey: meta.key,
        groupName: meta.name,
        groupEmoji: meta.emoji || "📝",
        iconName: meta.iconName || meta.key,
        color: meta.color || "#64748b",
        bgColor: meta.bgColor || "#f1f5f9",
        amount: 0,
        count: 0,
        children: [],
      });
    }
    const bucket = buckets.get(meta.key);
    const amt = Number(item.amount || 0);
    bucket.amount += amt;
    bucket.count += Number(item.count || 0);
    bucket.children.push({ ...item, amount: amt, parentKey: meta.key, parentName: meta.name });
  }

  return Array.from(buckets.values())
    .map((bucket) => {
      const groupAmt = Number(bucket.amount.toFixed(2));
      const pct = totalAmount > 0 ? Number(((groupAmt / totalAmount) * 100).toFixed(1)) : 0;
      const children = bucket.children
        .map((c) => ({
          ...c,
          amount: Number(c.amount.toFixed(2)),
          groupPercentage: groupAmt > 0 ? Number(((c.amount / groupAmt) * 100).toFixed(1)) : 0,
        }))
        .sort((a, b) => b.amount - a.amount);
      return {
        ...bucket,
        amount: groupAmt,
        percentage: pct,
        children,
      };
    })
    .sort((a, b) => b.amount - a.amount);
}

export const DEFAULT_PAYMENT_METHODS = ["微信支付", "支付宝", "银行卡", "现金", "其他"];

export const LEDGER_BOOK_ICONS = ["💑", "🏠", "✈️", "🍲", "👨‍👩‍👧", "🎉", "💼", "📒"];

const SPLIT_TRANSFER_KEY = "ledger-to-split-transfer-v1";
const ACTIVE_BOOK_KEY = "ledger-active-book-v1";
const WEEKDAYS = ["周日", "周一", "周二", "周三", "周四", "周五", "周六"];

export function formatMoney(value) {
  const num = Number(value || 0);
  if (!Number.isFinite(num)) return "0.00";
  return num.toFixed(2);
}

export function formatCompactMoney(value) {
  const num = Number(value || 0);
  if (!Number.isFinite(num) || num === 0) return "";
  if (num >= 10000) return `${(num / 10000).toFixed(1)}w`;
  if (Number.isInteger(num)) return String(num);
  return num >= 100 ? String(Math.round(num)) : num.toFixed(1).replace(/\.0$/, "");
}

export function pad2(n) {
  return String(n).padStart(2, "0");
}

export function formatDateISO(year, month, day) {
  if (year instanceof Date) {
    if (Number.isNaN(year.getTime())) return "";
    return `${year.getFullYear()}-${pad2(year.getMonth() + 1)}-${pad2(year.getDate())}`;
  }
  return `${year}-${pad2(month)}-${pad2(day)}`;
}

export function getLocalTodayISO(nowInput = new Date()) {
  return formatDateISO(nowInput instanceof Date ? nowInput : new Date(nowInput));
}

/**
 * 跨零点 / 跨月日期同步决策（避免小程序保活过夜后默认日期停在昨天或上个月）：
 * - 若今日日期相对页面上次同步日发生变化：
 *   - 若页面原本停留在「旧的当月」，则自动平滑切到新月份；
 *   - 若页面之前筛选了旧日期且已跨天，自动清空避免误记到前一天；
 */
export function resolveDayRollover({
  previousTodayISO = "",
  currentYear = 0,
  currentMonth = 0,
  selectedDate = "",
  nowInput = new Date(),
} = {}) {
  const now = nowInput instanceof Date ? nowInput : new Date(nowInput);
  const nextTodayISO = formatDateISO(now);
  const nextYear = now.getFullYear();
  const nextMonth = now.getMonth() + 1;
  const changedDay = Boolean(previousTodayISO && previousTodayISO !== nextTodayISO);

  let nextViewingYear = currentYear || nextYear;
  let nextViewingMonth = currentMonth || nextMonth;
  let nextSelectedDate = selectedDate || "";

  if (changedDay) {
    const prevParts = String(previousTodayISO).split("-").map(Number);
    const wasOnPrevCurrentMonth =
      prevParts.length === 3 &&
      Number(currentYear) === prevParts[0] &&
      Number(currentMonth) === prevParts[1];
    if (wasOnPrevCurrentMonth) {
      nextViewingYear = nextYear;
      nextViewingMonth = nextMonth;
    }
    if (nextSelectedDate && nextSelectedDate !== nextTodayISO) {
      nextSelectedDate = "";
    }
  }

  return {
    todayISO: nextTodayISO,
    todayYear: nextYear,
    todayMonth: nextMonth,
    changedDay,
    year: nextViewingYear,
    month: nextViewingMonth,
    selectedDate: nextSelectedDate,
  };
}

/**
 * 构建周一至周日的月历网格，并挂载每日支出/收入汇总与无消费打卡标记。
 */
export function buildCalendarGrid(year, month, dailySummaries = [], todayISO = "", noSpendCheckins = []) {
  const summaryMap = new Map();
  for (const item of dailySummaries || []) {
    summaryMap.set(item.date, item);
  }
  const checkinMap = new Map();
  for (const item of noSpendCheckins || []) {
    if (item?.date) checkinMap.set(String(item.date), item);
  }
  const firstDay = new Date(year, month - 1, 1);
  const daysInMonth = new Date(year, month, 0).getDate();
  // 周一=0 .. 周日=6
  const leadingEmpty = (firstDay.getDay() + 6) % 7;
  const cells = [];

  for (let i = 0; i < leadingEmpty; i++) {
    cells.push({ empty: true, key: `empty-start-${i}` });
  }
  for (let day = 1; day <= daysInMonth; day++) {
    const date = formatDateISO(year, month, day);
    const summary = summaryMap.get(date);
    const checkin = checkinMap.get(date);
    cells.push({
      empty: false,
      key: date,
      date,
      day,
      isToday: date === todayISO,
      expense: Number(summary?.expense || 0),
      income: Number(summary?.income || 0),
      count: Number(summary?.count || 0),
      isNoSpend: Boolean(checkin),
      noSpendReasonTag: checkin?.reasonTag || "",
    });
  }
  const remainder = cells.length % 7;
  if (remainder !== 0) {
    for (let i = 0; i < 7 - remainder; i++) {
      cells.push({ empty: true, key: `empty-end-${i}` });
    }
  }
  return cells;
}

export function resolveDisplayEntryAmount(entry) {
  if (!entry) return 0;
  if (entry.type === "INCOME") return Number(entry.amount || 0);
  if (entry.effectiveAmount != null && Number.isFinite(Number(entry.effectiveAmount))) {
    return Number(entry.effectiveAmount);
  }
  return Number(entry.amount || 0);
}

/**
 * 将流水按日期倒序分组，带中文星期与当日收支小计（优先采用当前视角下的 effectiveAmount）。
 */
export function groupEntriesByDate(entries = [], todayISO = "") {
  const map = new Map();
  for (const entry of entries || []) {
    const date = entry.entryDate || "";
    if (!map.has(date)) {
      map.set(date, {
        date,
        label: formatGroupDateLabel(date, todayISO),
        expense: 0,
        income: 0,
        items: [],
      });
    }
    const group = map.get(date);
    if (!entry.excludeFromSummary) {
      const amount = resolveDisplayEntryAmount(entry);
      if (entry.type === "INCOME") group.income += amount;
      else group.expense += amount;
    }
    group.items.push(entry);
  }
  return Array.from(map.values()).map((g) => ({
    ...g,
    expense: Number(g.expense.toFixed(2)),
    income: Number(g.income.toFixed(2)),
  }));
}

function formatGroupDateLabel(dateStr, todayISO) {
  if (!dateStr) return "未定日期";
  const parts = dateStr.split("-").map(Number);
  if (parts.length !== 3 || parts.some(Number.isNaN)) return dateStr;
  const [y, m, d] = parts;
  const dt = new Date(y, m - 1, d);
  const week = WEEKDAYS[dt.getDay()] || "";
  const base = `${m}月${d}日 ${week}`;
  if (todayISO && dateStr === todayISO) return `${base} · 今天`;
  return base;
}

const FEE_BUCKETS = [
  {
    id: "water",
    keyHints: ["water"],
    strongMatch: ["水费", "自来水", "生活用水", "用水", "水表", "交水", "补水费", "公摊水"],
    weakMatch: ["水"],
    falsePositives: ["水果", "矿泉水", "饮用水", "纯净水", "苏打水", "气泡水", "洗发水", "爽肤水", "化妆水", "香水", "口水", "水杯", "水壶", "水饺", "酒水", "糖水", "茶水", "海水", "热水器", "水电"],
    target: ["水"],
  },
  {
    id: "electric",
    keyHints: ["electric", "electricity", "power"],
    strongMatch: ["电费", "用电", "电网", "供电", "电表", "交电", "买电", "峰电", "谷电", "公摊电", "度电"],
    weakMatch: ["电"],
    falsePositives: ["电影", "电脑", "手机", "电池", "充电宝", "家电", "电器", "电动", "电商", "电话", "电视", "电竞", "电饭煲", "吹风机", "水电"],
    target: ["电"],
  },
  {
    id: "gas",
    keyHints: ["gas"],
    strongMatch: ["燃气费", "燃气", "燃费", "天然气", "天燃气", "煤气费", "煤气", "液化气", "管道气", "暖气费", "暖气", "气费", "气表", "买气", "交气"],
    weakMatch: ["燃", "气"],
    falsePositives: ["气球", "空气", "天气", "脾气", "客气", "人气", "元气", "气泡", "充气", "燃油", "燃料"],
    target: ["燃气", "燃费", "天然气", "天燃气", "煤气", "暖气", "燃", "气"],
  },
  {
    id: "rent",
    keyHints: ["rent"],
    strongMatch: ["房租", "租金", "月租", "押金"],
    weakMatch: ["租"],
    falsePositives: ["出租车", "租车", "租借", "租衣"],
    target: ["房租", "租金", "租"],
  },
  {
    id: "property",
    keyHints: ["property", "management"],
    strongMatch: ["物业费", "物业", "管理费", "卫生费", "垃圾费"],
    weakMatch: [],
    falsePositives: [],
    target: ["物业", "管理费", "卫生"],
  },
  {
    id: "internet",
    keyHints: ["network", "internet", "broadband", "wifi"],
    strongMatch: ["宽带费", "宽带", "网费", "网络费", "wifi", "光猫"],
    weakMatch: [],
    falsePositives: [],
    target: ["宽带", "网费", "网络", "wifi", "网"],
  },
  {
    id: "parking",
    keyHints: ["parking"],
    strongMatch: ["停车费", "停车", "车位费", "车位"],
    weakMatch: [],
    falsePositives: [],
    target: ["停车", "车位"],
  },
  {
    id: "fuel",
    keyHints: ["fuel", "oil", "toll"],
    strongMatch: ["油费", "加油", "汽油", "柴油", "过路费", "过路", "高速费", "高速"],
    weakMatch: ["油"],
    falsePositives: ["食用油", "酱油", "花生油", "蚝油", "黄油", "奶油", "油条", "油麦菜"],
    target: ["油费", "油", "过路", "高速"],
  },
  {
    id: "transport",
    keyHints: ["transport", "traffic"],
    strongMatch: ["打车", "网约车", "滴滴", "地铁", "公交", "高铁", "火车票", "机票", "交通费", "交通", "车费"],
    weakMatch: [],
    falsePositives: [],
    target: ["交通", "打车", "车费", "出行", "车"],
  },
  {
    id: "drink",
    keyHints: ["drink", "alcohol"],
    strongMatch: ["酒水", "啤酒", "白酒", "红酒", "奶茶", "咖啡", "饮料", "饮品"],
    weakMatch: ["酒"],
    falsePositives: ["酒店", "料酒"],
    target: ["酒水", "酒", "饮", "奶"],
  },
  {
    id: "grocery",
    keyHints: ["grocery", "fresh_produce", "daily_goods"],
    strongMatch: ["买菜", "瓜果", "蔬菜", "生鲜", "菜市场", "超市", "生活用品", "日用"],
    weakMatch: [],
    falsePositives: [],
    target: ["买菜", "菜", "日用", "生活", "生鲜", "超市"],
  },
  {
    id: "dining",
    keyHints: ["dining", "food", "meal"],
    strongMatch: ["餐费", "聚餐", "火锅", "烧烤", "吃饭", "正餐", "外卖", "早餐", "午餐", "晚餐", "夜宵", "餐饮"],
    weakMatch: ["饭", "餐"],
    falsePositives: [],
    target: ["餐", "饭", "聚餐", "吃", "食"],
  },
  {
    id: "hotel",
    keyHints: ["hotel", "stay"],
    strongMatch: ["住宿费", "住宿", "酒店", "民宿", "房费", "宾馆"],
    weakMatch: [],
    falsePositives: [],
    target: ["住宿", "酒店", "民宿", "宿"],
  },
  {
    id: "ticket",
    keyHints: ["ticket"],
    strongMatch: ["门票", "景区", "景点", "电影票", "演出票"],
    weakMatch: [],
    falsePositives: [],
    target: ["门票", "票", "景", "娱乐"],
  },
];

const UTILITY_BUCKET_IDS = new Set(["water", "electric", "gas"]);
const FEE_SUFFIX_RE = /(费用|费|账单|缴费|充值|支出|消费)+$/g;

function stripFeeSuffix(text) {
  return String(text || "").trim().toLowerCase().replace(FEE_SUFFIX_RE, "").trim();
}

function maskPhrases(text, phrases = []) {
  let out = String(text || "");
  for (const phrase of phrases) {
    if (!phrase) continue;
    out = out.split(phrase).join(" ");
  }
  return out;
}

function getBucketMatches(text) {
  const clean = String(text || "").trim().toLowerCase();
  if (!clean) return [];
  const hits = [];
  for (const bucket of FEE_BUCKETS) {
    const strongKw = bucket.strongMatch.find((kw) => clean.includes(kw));
    if (strongKw) {
      hits.push({ bucket, strength: 70 + strongKw.length, strong: true });
      continue;
    }
    if (bucket.weakMatch.length) {
      const masked = maskPhrases(clean, bucket.falsePositives);
      const weakKw = bucket.weakMatch.find((kw) => masked.includes(kw));
      if (weakKw) {
        hits.push({ bucket, strength: 55, strong: false });
      }
    }
  }
  return hits;
}

function feeMatchesBucket(fee, bucket) {
  const fname = String(fee?.name || "").trim().toLowerCase();
  const fkey = String(fee?.key || "").trim().toLowerCase();
  if (fkey && bucket.keyHints.includes(fkey)) return true;
  if (!fname) return false;
  return bucket.target.some((t) => fname.includes(t));
}

function countFeeUtilityBuckets(fee) {
  let count = 0;
  for (const bucket of FEE_BUCKETS) {
    if (UTILITY_BUCKET_IDS.has(bucket.id) && feeMatchesBucket(fee, bucket)) {
      count += 1;
    }
  }
  return count;
}

function isMultiUtilityUmbrellaText(text) {
  const clean = String(text || "").trim().toLowerCase();
  if (!clean) return false;
  const hitCount = ["水", "电", "燃气", "煤气", "天然气", "燃"].reduce((acc, kw) => {
    if (kw === "燃") return acc;
    return acc + (clean.includes(kw) ? 1 : 0);
  }, 0);
  return hitCount >= 2;
}

function findBestFeeInText(text, feeDefs) {
  const clean = String(text || "").trim().toLowerCase();
  if (!clean || !feeDefs.length) return null;
  const cleanCore = stripFeeSuffix(clean);
  const bucketHits = getBucketMatches(clean);

  let bestFee = null;
  let bestScore = 0;

  for (const fee of feeDefs) {
    const fname = String(fee?.name || "").trim().toLowerCase();
    const fcore = stripFeeSuffix(fname);
    let score = 0;

    if (fname && (clean === fname || (cleanCore && fcore && cleanCore === fcore))) {
      score = Math.max(score, 100 + fname.length);
    }
    if (fname) {
      const targetText = fname.length === 1
        ? maskPhrases(
            clean,
            FEE_BUCKETS.filter((b) => b.weakMatch.includes(fname)).flatMap((b) => b.falsePositives)
          )
        : clean;
      if (targetText.includes(fname)) {
        score = Math.max(score, 90 + fname.length);
      }
    }
    if (fcore) {
      const targetText = fcore.length === 1
        ? maskPhrases(
            clean,
            FEE_BUCKETS.filter((b) => b.weakMatch.includes(fcore)).flatMap((b) => b.falsePositives)
          )
        : clean;
      if (targetText.includes(fcore)) {
        score = Math.max(score, 80 + fcore.length);
      }
    }

    let bucketScore = 0;
    let matchedBuckets = 0;
    for (const hit of bucketHits) {
      if (feeMatchesBucket(fee, hit.bucket)) {
        matchedBuckets += 1;
        bucketScore = Math.max(bucketScore, hit.strength);
      }
    }
    if (matchedBuckets > 0) {
      // 若文本命中多个水电燃概念（如“水电费”），优先匹配复合费用项；若只命中单一概念（如“电费”），优先专属单一项
      const utilityCount = countFeeUtilityBuckets(fee);
      const specificityBonus = matchedBuckets > 1
        ? matchedBuckets * 8
        : (utilityCount === 1 ? 6 : 0);
      score = Math.max(score, bucketScore + specificityBonus);
    }

    if (score > bestScore) {
      bestScore = score;
      bestFee = fee;
    }
  }

  return bestScore > 0 ? bestFee : null;
}

export const UNASSIGNED_FEE_KEY = "__UNASSIGNED__";
export const EXCLUDED_FEE_KEY = "__EXCLUDED__";
const SPLIT_FEE_MEMORY_KEY = "ledger-split-fee-memory-v1";

function normalizeFeeMemoryPhrase(text) {
  return String(text || "").trim().toLowerCase().replace(/\s+/g, " ").slice(0, 60);
}

export function loadFeeMatchMemory(calculatorId) {
  if (calculatorId == null) return {};
  try {
    const store = uni.getStorageSync(SPLIT_FEE_MEMORY_KEY);
    if (!store || typeof store !== "object") return {};
    const map = store[String(calculatorId)];
    return map && typeof map === "object" ? map : {};
  } catch (_) {
    return {};
  }
}

export function saveFeeMatchMemory(calculatorId, phrase, feeKey) {
  if (calculatorId == null || !feeKey || feeKey === UNASSIGNED_FEE_KEY || feeKey === EXCLUDED_FEE_KEY) return;
  const phrases = Array.isArray(phrase) ? phrase : [phrase];
  const norms = phrases.map(normalizeFeeMemoryPhrase).filter(Boolean);
  if (!norms.length) return;
  try {
    const raw = uni.getStorageSync(SPLIT_FEE_MEMORY_KEY);
    const store = raw && typeof raw === "object" ? raw : {};
    const calcKey = String(calculatorId);
    const prev = store[calcKey] && typeof store[calcKey] === "object" ? store[calcKey] : {};
    // 限制单计算器最多缓存 120 条习惯词条
    const next = new Map(Object.entries(prev));
    for (const norm of norms) {
      next.delete(norm);
      next.set(norm, feeKey);
    }
    const entries = [...next].slice(-120);
    store[calcKey] = Object.fromEntries(entries);
    uni.setStorageSync(SPLIT_FEE_MEMORY_KEY, store);
  } catch (_) {}
}

/**
 * 将选中的记账流水智能映射到目标分账计算器的费用项与年月。
 * 未能自动识别的流水归入 UNASSIGNED_FEE_KEY（待确认归类），不静默塞进第一个费用框，防止算错钱。
 */
export function buildSplitPrefill(entries = [], calculator = {}, options = {}) {
  const list = Array.isArray(entries) ? entries.filter((e) => Number(e?.amount || 0) > 0) : [];
  const feeDefs = getFeeDefinitions(calculator?.config || {});
  const feeByKey = new Map(feeDefs.map((f) => [f.key, f]));
  const fees = {};
  feeDefs.forEach((f) => { fees[f.key] = 0; });

  const memory = options.feeMemory && typeof options.feeMemory === "object"
    ? options.feeMemory
    : loadFeeMatchMemory(calculator?.id);

  const hasCombinedUtilityFee = feeDefs.some((f) => countFeeUtilityBuckets(f) >= 2);
  const matchedDetails = [];
  const allocations = [];
  let matchedCount = 0;
  let unmatchedCount = 0;
  let unassignedAmount = 0;

  for (const entry of list) {
    // 带入垫付原额，避免从成员视角再次分摊个人份额。
    const amount = Number(Number(entry.amount).toFixed(2));
    let targetFee = feeDefs.length === 1 ? feeDefs[0] : null;
    let matched = feeDefs.length === 1;

    if (!targetFee && feeDefs.length > 1) {
      const titleText = String(entry.title || "").trim();
      const noteText = String(entry.note || "").trim();
      const catText = String(entry.categoryName || "").trim();
      const parentCatText = String(entry.parentCategoryName || "").trim();
      const skipUmbrellaCat = isMultiUtilityUmbrellaText(catText) && !hasCombinedUtilityFee;

      // 0. 优先命中用户在该计算器手动调整过的历史记忆词条
      const memFeeKey = (titleText && memory[normalizeFeeMemoryPhrase(titleText)])
        || (catText && memory[normalizeFeeMemoryPhrase(catText)]);
      if (memFeeKey && feeByKey.has(memFeeKey)) {
        targetFee = feeByKey.get(memFeeKey);
      } else {
        // 1. 严格按优先级单独匹配：标题 > 具体分类名 > 备注 > 兜底分类名/大类名
        targetFee = findBestFeeInText(titleText, feeDefs)
          || (!skipUmbrellaCat ? findBestFeeInText(catText, feeDefs) : null)
          || findBestFeeInText(noteText, feeDefs)
          || (skipUmbrellaCat ? findBestFeeInText(catText, feeDefs) : null)
          || findBestFeeInText(parentCatText, feeDefs);
      }

      matched = Boolean(targetFee);
    }

    const label = entry.title || entry.categoryName || "记账消费";
    if (targetFee) {
      fees[targetFee.key] = Number((fees[targetFee.key] + amount).toFixed(2));
      matchedCount += 1;
      matchedDetails.push(`${label} → ${targetFee.name}`);
      allocations.push({
        entryId: entry.id ?? null,
        accountId: entry.accountId ?? null,
        recorderName: entry.recorderName || "",
        entryDate: entry.entryDate || "",
        note: entry.note || "",
        title: label,
        categoryKey: entry.categoryKey || "",
        categoryName: entry.categoryName || "",
        amount,
        feeKey: targetFee.key,
        feeName: targetFee.name,
        matched: true,
      });
    } else if (feeDefs.length > 0) {
      unmatchedCount += 1;
      unassignedAmount = Number((unassignedAmount + amount).toFixed(2));
      allocations.push({
        entryId: entry.id ?? null,
        accountId: entry.accountId ?? null,
        recorderName: entry.recorderName || "",
        entryDate: entry.entryDate || "",
        note: entry.note || "",
        title: label,
        categoryKey: entry.categoryKey || "",
        categoryName: entry.categoryName || "",
        amount,
        feeKey: UNASSIGNED_FEE_KEY,
        feeName: "待确认归类",
        matched: false,
      });
    }
  }

  const formattedFees = {};
  Object.entries(fees).forEach(([k, v]) => {
    formattedFees[k] = v > 0 ? v.toFixed(2) : "";
  });

  const latest = list[0];
  const dateParts = String(latest?.entryDate || "").split("-").map(Number);
  const year = dateParts.length === 3 && !Number.isNaN(dateParts[0]) ? dateParts[0] : latest?.year || new Date().getFullYear();
  const month = dateParts.length === 3 && !Number.isNaN(dateParts[1]) ? dateParts[1] : latest?.month || new Date().getMonth() + 1;
  const totalAmount = Number(list.reduce((sum, e) => sum + Number(e.amount || 0), 0).toFixed(2));
  const assignedAmount = Number((totalAmount - unassignedAmount).toFixed(2));

  return {
    calculatorId: calculator.id,
    calculatorName: calculator.name || "",
    sourceBookId: latest?.bookId ?? null,
    year,
    month,
    fees: formattedFees,
    totalAmount,
    assignedAmount,
    unassignedAmount,
    entryIds: list.map((e) => e.id).filter(Boolean),
    entries: list.map((e) => ({
      id: e.id ?? null,
      bookId: e.bookId ?? null,
      accountId: e.accountId ?? null,
      recorderName: e.recorderName || "",
      title: e.title || "",
      note: e.note || "",
      categoryKey: e.categoryKey || "",
      categoryName: e.categoryName || "",
      parentCategoryKey: e.parentCategoryKey || "",
      parentCategoryName: e.parentCategoryName || "",
      paymentMethod: e.paymentMethod || "",
      amount: Number(e.amount || 0),
      entryDate: e.entryDate || "",
      year: e.year,
      month: e.month,
    })),
    allocations,
    matchedCount,
    unmatchedCount,
    summary: list.length === 1
      ? `来自记账簿「${latest.title || latest.categoryName}」¥${totalAmount.toFixed(2)}`
      : `来自记账簿 ${list.length} 笔消费，共 ¥${totalAmount.toFixed(2)}`,
    matchedDetails,
  };
}

/**
 * 按当前分配列表重新汇总每个费用项输入框的金额（忽略「待确认归类」和「本次不分账」的条目）。
 */
export function summarizeFeeAllocations(allocations = [], feeDefs = []) {
  const defs = Array.isArray(feeDefs) ? feeDefs : [];
  const validKeys = new Set(defs.map((f) => f?.key).filter(Boolean));
  const totals = {};
  defs.forEach((f) => {
    if (f?.key) totals[f.key] = 0;
  });
  (Array.isArray(allocations) ? allocations : []).forEach((item) => {
    if (!item?.feeKey || item.feeKey === UNASSIGNED_FEE_KEY || item.feeKey === EXCLUDED_FEE_KEY) return;
    if (validKeys.size > 0 && !validKeys.has(item.feeKey)) return;
    if (!(item.feeKey in totals)) totals[item.feeKey] = 0;
    totals[item.feeKey] = Number((totals[item.feeKey] + Number(item.amount || 0)).toFixed(2));
  });
  const formatted = {};
  Object.entries(totals).forEach(([k, v]) => {
    formatted[k] = v > 0 ? v.toFixed(2) : "";
  });
  return formatted;
}

/**
 * 将逐笔归类流水聚合为首屏恒定高度的「费用类型汇总卡片」数据。
 */
export function groupFeeAllocations(allocations = [], feeDefs = []) {
  const defs = Array.isArray(feeDefs) ? feeDefs : [];
  const buckets = new Map();
  defs.forEach((f) => {
    if (!f?.key) return;
    buckets.set(f.key, {
      feeKey: f.key,
      feeName: f.name || "未命名费用",
      emoji: f.emoji || "💰",
      count: 0,
      amount: 0,
      isUnassigned: false,
      isExcluded: false,
    });
  });

  const unassigned = {
    feeKey: UNASSIGNED_FEE_KEY,
    feeName: "待确认归类",
    emoji: "⚠️",
    count: 0,
    amount: 0,
    isUnassigned: true,
    isExcluded: false,
  };
  const excluded = {
    feeKey: EXCLUDED_FEE_KEY,
    feeName: "本次不分",
    emoji: "🚫",
    count: 0,
    amount: 0,
    isUnassigned: false,
    isExcluded: true,
  };

  let includedCount = 0;
  let includedAmount = 0;
  let totalCount = 0;
  let totalAmount = 0;

  for (const item of Array.isArray(allocations) ? allocations : []) {
    if (!item) continue;
    const amt = Number(item.amount || 0);
    totalCount += 1;
    totalAmount = Number((totalAmount + amt).toFixed(2));

    if (item.feeKey === EXCLUDED_FEE_KEY) {
      excluded.count += 1;
      excluded.amount = Number((excluded.amount + amt).toFixed(2));
    } else if (item.feeKey === UNASSIGNED_FEE_KEY || !buckets.has(item.feeKey)) {
      unassigned.count += 1;
      unassigned.amount = Number((unassigned.amount + amt).toFixed(2));
    } else {
      const b = buckets.get(item.feeKey);
      b.count += 1;
      b.amount = Number((b.amount + amt).toFixed(2));
      includedCount += 1;
      includedAmount = Number((includedAmount + amt).toFixed(2));
    }
  }

  const feeGroups = Array.from(buckets.values());
  return {
    feeGroups,
    activeFeeGroups: feeGroups.filter((g) => g.count > 0),
    unassignedGroup: unassigned,
    excludedGroup: excluded,
    includedCount,
    includedAmount,
    totalCount,
    totalAmount,
  };
}

/**
 * 根据带入分账的记账流水付款人，自动汇总每位计算器成员已先行垫付的金额（免手动逐项选垫付人）。
 */
export function inferCalculatorPaidAmounts({
  allocations = [],
  calculatorMembers = [],
  bookMembers = [],
  savedMemberMapping = null,
  currentAccountId = null,
  currentUserName = "",
} = {}) {
  const members = Array.isArray(calculatorMembers) ? calculatorMembers.filter((m) => m?.key) : [];
  if (!members.length) {
    return { paidAmounts: {}, summaryItems: [], matchedEntryCount: 0, unmatchedEntryCount: 0, totalPaid: 0 };
  }

  // 构建 accountId -> calcMemberKey 反向索引（来自历史分账回写记忆）
  const accountToCalcKey = new Map();
  if (savedMemberMapping && typeof savedMemberMapping === "object") {
    for (const m of members) {
      const mappedAcc = savedMemberMapping[m.key] ?? savedMemberMapping[m.name];
      if (mappedAcc != null && mappedAcc !== "") {
        // 若多对一映射则不唯一，不强行反向绑定
        const accStr = String(mappedAcc);
        if (accountToCalcKey.has(accStr)) {
          accountToCalcKey.set(accStr, null);
        } else {
          accountToCalcKey.set(accStr, m.key);
        }
      }
    }
  }

  const bookNameByAcc = new Map();
  for (const bm of Array.isArray(bookMembers) ? bookMembers : []) {
    if (bm?.accountId != null && bm?.displayName) {
      bookNameByAcc.set(String(bm.accountId), String(bm.displayName).trim());
    }
  }

  const matchMemberByName = (rawName, accId) => {
    if (accId != null && accountToCalcKey.get(String(accId))) {
      return accountToCalcKey.get(String(accId));
    }
    const candidates = [];
    if (rawName) candidates.push(String(rawName).trim());
    if (accId != null && bookNameByAcc.has(String(accId))) {
      candidates.push(bookNameByAcc.get(String(accId)));
    }
    if (accId != null && currentAccountId != null && String(accId) === String(currentAccountId)) {
      if (currentUserName) candidates.push(String(currentUserName).trim());
      candidates.push("我");
    }

    for (const cand of candidates) {
      const clean = cand.replace(/\(我\)|（我）/g, "").trim().toLowerCase();
      if (!clean) continue;
      const exact = members.find((m) => String(m.name || "").trim().toLowerCase() === clean);
      if (exact) return exact.key;
      const fuzzy = members.filter((m) => {
        const mn = String(m.name || "").trim().toLowerCase();
        return mn.length >= 2 && clean.length >= 2 && (mn.includes(clean) || clean.includes(mn));
      });
      if (fuzzy.length === 1) return fuzzy[0].key;
    }
    return null;
  };

  const totalsByKey = new Map(members.map((m) => [m.key, { amount: 0, count: 0 }]));
  let matchedEntryCount = 0;
  let unmatchedEntryCount = 0;
  let totalPaid = 0;

  for (const item of Array.isArray(allocations) ? allocations : []) {
    if (!item || item.feeKey === UNASSIGNED_FEE_KEY || item.feeKey === EXCLUDED_FEE_KEY) continue;
    const amt = Number(item.amount || 0);
    if (!Number.isFinite(amt) || amt <= 0) continue;

    const memberKey = matchMemberByName(item.recorderName, item.accountId);
    if (memberKey && totalsByKey.has(memberKey)) {
      const bucket = totalsByKey.get(memberKey);
      bucket.amount = Number((bucket.amount + amt).toFixed(2));
      bucket.count += 1;
      matchedEntryCount += 1;
      totalPaid = Number((totalPaid + amt).toFixed(2));
    } else {
      unmatchedEntryCount += 1;
    }
  }

  const paidAmounts = {};
  const summaryItems = [];
  for (const m of members) {
    const bucket = totalsByKey.get(m.key);
    if (bucket && bucket.amount > 0) {
      paidAmounts[m.key] = bucket.amount;
      summaryItems.push({
        memberKey: m.key,
        name: m.name || m.key,
        emoji: m.emoji || "",
        amount: bucket.amount,
        count: bucket.count,
      });
    }
  }

  return {
    paidAmounts,
    summaryItems,
    matchedEntryCount,
    unmatchedEntryCount,
    totalPaid,
  };
}

/**
 * 从分账结果 shares[].details 中提取「各费用项 -> 各账本成员」的实际承担金额矩阵，
 * 供后端原位回写时支持“不同费用项不同分摊比例”（例如酒水只算喝酒的人、房租按收入比）。
 */
export function buildPerFeeMemberAllocations(shares = [], memberMapping = {}, feeDefs = []) {
  const validFeeKeys = new Set((Array.isArray(feeDefs) ? feeDefs : []).map((f) => f?.key).filter(Boolean));
  if (!validFeeKeys.size) return {};

  const out = {};
  for (const share of Array.isArray(shares) ? shares : []) {
    const shareKey = String(share?.key || share?.name || "");
    const targetAccId = memberMapping?.[shareKey];
    const details = Array.isArray(share?.details) ? share.details : [];
    for (const d of details) {
      const srcKey = String(d?.sourceKey || "").trim();
      if (!srcKey || !validFeeKeys.has(srcKey)) continue;
      const amt = Number(d?.amount || 0);
      if (!Number.isFinite(amt) || amt <= 0) continue;
      if (!out[srcKey]) out[srcKey] = {};
      // 该项由未映射成员独自承担时保留空映射，个人同步不能将它重新按总额摊入。
      if (targetAccId == null || targetAccId === "") continue;
      const accStr = String(targetAccId);
      out[srcKey][accStr] = Number(((out[srcKey][accStr] || 0) + amt).toFixed(2));
    }
  }
  return out;
}

export function savePendingSplitTransfer(payload) {
  try { uni.setStorageSync(SPLIT_TRANSFER_KEY, payload); } catch (_) {}
}

export function consumePendingSplitTransfer(calculatorId) {
  try {
    const payload = uni.getStorageSync(SPLIT_TRANSFER_KEY);
    if (!payload) return null;
    if (calculatorId && String(payload.calculatorId) !== String(calculatorId)) return null;
    uni.removeStorageSync(SPLIT_TRANSFER_KEY);
    return payload;
  } catch (_) {
    return null;
  }
}

const SPLIT_SYNC_MEMORY_KEY = "ledger-split-sync-memory-v1";

function readSplitSyncStore() {
  try {
    const raw = uni.getStorageSync(SPLIT_SYNC_MEMORY_KEY);
    return raw && typeof raw === "object" ? raw : {};
  } catch (_) {
    return {};
  }
}

export function loadSplitSyncMemory(calculatorId, bookId) {
  if (calculatorId == null || bookId == null) return null;
  const store = readSplitSyncStore();
  return store[`${calculatorId}:${bookId}`] || null;
}

export function saveSplitSyncMemory(calculatorId, bookId, data = {}) {
  if (calculatorId == null || bookId == null) return;
  try {
    const store = readSplitSyncStore();
    store[`${calculatorId}:${bookId}`] = {
      memberMapping: data.memberMapping || {},
      categoryKey: data.categoryKey || "",
      updatedAt: Date.now(),
    };
    store[`lastBook:${calculatorId}`] = bookId;
    uni.setStorageSync(SPLIT_SYNC_MEMORY_KEY, store);
  } catch (_) {}
}

export function loadLastSyncBookId(calculatorId) {
  if (calculatorId == null) return null;
  const store = readSplitSyncStore();
  return store[`lastBook:${calculatorId}`] ?? null;
}

const SPLIT_CATEGORY_KEYWORD_RULES = [
  { key: "housing", keywords: ["水费", "电费", "燃气", "煤气", "水电", "房租", "租金", "物业", "取暖", "暖气"] },
  { key: "communication", keywords: ["宽带", "网费", "话费", "流量", "通讯"] },
  { key: "dining", keywords: ["餐", "饭", "火锅", "烧烤", "聚餐", "外卖", "烤肉", "自助"] },
  { key: "drink", keywords: ["奶茶", "咖啡", "酒水", "啤酒", "饮料", "零食"] },
  { key: "fresh_produce", keywords: ["买菜", "瓜果", "蔬菜", "水果", "生鲜"] },
  { key: "daily_goods", keywords: ["日用", "生活用品", "超市", "纸巾", "清洁"] },
  { key: "fuel_parking", keywords: ["油费", "加油"] },
  { key: "transport", keywords: ["过路", "高速", "停车", "车位", "打车", "滴滴", "地铁", "公交", "高铁", "车费", "交通"] },
  { key: "shopping", keywords: ["购物", "服饰", "衣服", "团购", "拼单"] },
  { key: "entertainment", keywords: ["娱乐", "电影", "ktv", "桌游", "剧本杀", "演出", "演唱会", "门票", "露营"] },
  { key: "medical", keywords: ["医疗", "医院", "看病", "药", "体检"] },
  { key: "pet", keywords: ["宠物", "猫", "狗"] },
];

/**
 * 智能推断分账回写到记账本时的默认支出分类：
 * 1) 优先沿用「该计算器 <-> 该账本」上次记忆的分类；
 * 2) 其次取来源记账流水中金额占比最大的分类；
 * 3) 再按本次费用项与计算器名称关键词自动归类；
 * 4) 兜底为 other_expense。
 */
export function inferSplitSyncCategory({
  sourceEntries = [],
  fees = [],
  calculatorName = "",
  savedCategoryKey = "",
  availableCategories = DEFAULT_EXPENSE_CATEGORIES,
} = {}) {
  const pool = Array.isArray(availableCategories) && availableCategories.length
    ? availableCategories
    : DEFAULT_EXPENSE_CATEGORIES;
  const hasKey = (k) => Boolean(k && pool.some((c) => c && c.key === k));

  if (hasKey(savedCategoryKey)) {
    return savedCategoryKey;
  }

  const entries = Array.isArray(sourceEntries) ? sourceEntries : [];
  if (entries.length) {
    const amountByCat = new Map();
    for (const e of entries) {
      if (!e?.categoryKey) continue;
      amountByCat.set(e.categoryKey, (amountByCat.get(e.categoryKey) || 0) + Number(e.amount || 0));
    }
    let bestKey = "";
    let bestAmt = -1;
    for (const [k, amt] of amountByCat.entries()) {
      if (hasKey(k) && amt > bestAmt) {
        bestAmt = amt;
        bestKey = k;
      }
    }
    if (bestKey) return bestKey;
  }

  const activeFeeNames = (Array.isArray(fees) ? fees : [])
    .filter((f) => Number(f?.amount || 0) > 0 && f?.name)
    .map((f) => String(f.name).trim());
  const corpus = [...activeFeeNames, String(calculatorName || "").trim()].join(" ").toLowerCase();
  if (corpus) {
    for (const rule of SPLIT_CATEGORY_KEYWORD_RULES) {
      if (rule.keywords.some((kw) => corpus.includes(kw)) && hasKey(rule.key)) {
        return rule.key;
      }
    }
  }

  return hasKey("other_expense") ? "other_expense" : (pool[0]?.key || "other_expense");
}

/**
 * 根据本次分账参与的费用项与年月，生成简洁通用的回写账单标题。
 */
export function buildSplitSyncTitle({
  month,
  fees = [],
  calculatorName = "",
  sourceEntries = [],
} = {}) {
  const mPrefix = month ? `${month}月` : "";
  const activeFees = (Array.isArray(fees) ? fees : [])
    .filter((f) => Number(f?.amount || 0) > 0 && String(f?.name || "").trim())
    .map((f) => String(f.name).trim());

  const genericNames = new Set(["费用", "总费用", "费用金额", "金额", "待分摊费用", "消费", "支出"]);
  const meaningful = activeFees.filter((n) => !genericNames.has(n));

  if (meaningful.length >= 2) {
    const hasWater = meaningful.some((n) => n.includes("水"));
    const hasElec = meaningful.some((n) => n.includes("电"));
    const hasGas = meaningful.some((n) => n.includes("燃") || n.includes("气"));
    const allUtility = meaningful.every((n) => n.includes("水") || n.includes("电") || n.includes("燃") || n.includes("气"));
    if (allUtility) {
      const short = `${hasWater ? "水" : ""}${hasElec ? "电" : ""}${hasGas ? "燃" : ""}`;
      if (short.length >= 2) return `${mPrefix}${short}分账`;
    }
    if (meaningful.length === 2) {
      return `${mPrefix}${meaningful[0]}、${meaningful[1]}分账`;
    }
    return `${mPrefix}${meaningful[0]}等${meaningful.length}项分账`;
  }

  if (meaningful.length === 1) {
    const single = meaningful[0];
    return single.endsWith("分账") ? `${mPrefix}${single}` : `${mPrefix}${single}分账`;
  }

  const entries = Array.isArray(sourceEntries) ? sourceEntries : [];
  if (entries.length === 1 && entries[0]?.title) {
    return `${entries[0].title}分账`;
  }

  const calc = String(calculatorName || "").trim();
  if (calc) {
    return calc.includes("分账") ? `${mPrefix}${calc}` : `${mPrefix}${calc}分账`;
  }
  return `${mPrefix}分账支出`;
}

/**
 * 构建分账成员 -> 账本成员的默认映射表（支持记忆恢复与同名自动匹配）。
 * 返回：{ [shareKey]: accountId | null }
 */
export function buildInitialSplitMemberMapping({
  shares = [],
  book = null,
  currentAccountId = null,
  savedMapping = null,
} = {}) {
  const mapping = {};
  const members = Array.isArray(book?.members) && book.members.length
    ? book.members
    : (book?.ownerId != null
      ? [{ accountId: book.ownerId, displayName: book.ownerName || "我", role: "OWNER" }]
      : (currentAccountId != null ? [{ accountId: currentAccountId, displayName: "我", role: "OWNER" }] : []));
  const validIds = new Set(members.map((m) => String(m.accountId)));
  const saved = savedMapping && typeof savedMapping === "object" ? savedMapping : null;

  for (const share of Array.isArray(shares) ? shares : []) {
    const key = String(share?.key || share?.name || "");
    if (!key) continue;

    // 1. 优先恢复上次保存的映射（包括显式记为 null 的「外部人员不计入」）
    if (saved && (Object.prototype.hasOwnProperty.call(saved, key) || Object.prototype.hasOwnProperty.call(saved, share?.name))) {
      const remembered = Object.prototype.hasOwnProperty.call(saved, key) ? saved[key] : saved[share.name];
      if (remembered == null || remembered === "") {
        mapping[key] = null;
        continue;
      }
      if (validIds.has(String(remembered))) {
        const hit = members.find((m) => String(m.accountId) === String(remembered));
        mapping[key] = hit ? hit.accountId : remembered;
        continue;
      }
    }

    // 2. 自动按名字匹配（精确匹配优先，其次双向包含）
    const shareName = String(share?.name || "").trim().toLowerCase();
    if (shareName) {
      const exact = members.find((m) => String(m.displayName || "").trim().toLowerCase() === shareName);
      if (exact) {
        mapping[key] = exact.accountId;
        continue;
      }
      const fuzzyMatches = members.filter((m) => {
        const mn = String(m.displayName || "").trim().toLowerCase();
        return mn.length >= 2 && shareName.length >= 2 && (mn.includes(shareName) || shareName.includes(mn));
      });
      if (fuzzyMatches.length === 1) {
        mapping[key] = fuzzyMatches[0].accountId;
        continue;
      }
    }

    mapping[key] = null;
  }

  return mapping;
}

/**
 * 将映射后的分账结果按目标账本成员聚合成回写明细（支持多对一合并，忽略未映射的外部人员）。
 */
export function aggregateSplitAllocations(shares = [], memberMapping = {}) {
  const byAccount = new Map();
  for (const share of Array.isArray(shares) ? shares : []) {
    const key = String(share?.key || share?.name || "");
    if (!key) continue;
    const targetAccId = memberMapping?.[key];
    if (targetAccId == null || targetAccId === "") continue;
    const amt = Number(share?.amount || 0);
    if (!Number.isFinite(amt) || amt <= 0) continue;

    const mapKey = String(targetAccId);
    if (!byAccount.has(mapKey)) {
      byAccount.set(mapKey, {
        accountId: targetAccId,
        amount: 0,
        names: [],
      });
    }
    const bucket = byAccount.get(mapKey);
    bucket.amount = Number((bucket.amount + amt).toFixed(2));
    if (share?.name && !bucket.names.includes(share.name)) {
      bucket.names.push(share.name);
    }
  }
  return Array.from(byAccount.values()).map((item) => ({
    accountId: item.accountId,
    amount: item.amount,
    sourceMemberNames: item.names.join("、"),
  }));
}

export function getActiveLedgerBookId() {
  try {
    const raw = uni.getStorageSync(ACTIVE_BOOK_KEY);
    if (raw === null || raw === undefined || raw === "") return null;
    const id = Number(raw);
    return Number.isFinite(id) && id > 0 ? id : null;
  } catch (_) {
    return null;
  }
}

export function setActiveLedgerBookId(bookId) {
  try {
    if (bookId === null || bookId === undefined || bookId === "") {
      uni.removeStorageSync(ACTIVE_BOOK_KEY);
    } else {
      uni.setStorageSync(ACTIVE_BOOK_KEY, Number(bookId));
    }
  } catch (_) {}
}

/**
 * 从账本列表中解析当前应选中的账本：优先显式指定或本地缓存，否则回落到默认个人账本。
 */
export function resolveActiveLedgerBook(books = [], preferredId = null) {
  const list = Array.isArray(books) ? books : [];
  if (!list.length) return null;
  const targetId = preferredId != null ? preferredId : getActiveLedgerBookId();
  if (targetId != null) {
    const matched = list.find((b) => String(b.id) === String(targetId));
    if (matched) return matched;
  }
  return list.find((b) => b.personal) || list[0];
}

/**
 * 筛选某月可用于一键结算的支出记录（支持仅未分账或全部支出）。
 */
export function selectMonthlySettlementEntries(entries = [], onlyUnlinked = true) {
  const expenses = (Array.isArray(entries) ? entries : []).filter(
    (e) => e && e.type === "EXPENSE" && Number(e.amount || 0) > 0
  );
  const unlinked = expenses.filter((e) => !e.linkedBillId && !e.splitSynced && !e.splitShares?.length && !e.walletId);
  const picked = onlyUnlinked ? unlinked : expenses;
  const totalAmount = Number(picked.reduce((sum, e) => sum + Number(e.amount || 0), 0).toFixed(2));
  return {
    entries: picked,
    totalAmount,
    unlinkedCount: unlinked.length,
    totalExpenseCount: expenses.length,
  };
}

/**
 * 若账本已关联默认分账计算器，将其置顶展示。
 */
export function sortCalculatorsForBook(calculators = [], defaultCalculatorId = null) {
  const list = Array.isArray(calculators) ? [...calculators] : [];
  if (defaultCalculatorId == null) return list;
  const target = String(defaultCalculatorId);
  return list.sort((a, b) => {
    const aMatch = String(a?.id) === target ? 0 : 1;
    const bMatch = String(b?.id) === target ? 0 : 1;
    return aMatch - bMatch;
  });
}

/**
 * 共享账本清算算法（最少转账次数贪心匹配），支持已按计算器原位分账后的实担额与先行垫付对比。
 */
export function computeAaSettlement(memberStats = []) {
  const participants = (Array.isArray(memberStats) ? memberStats : []).filter(
    (m) => m && (m.role !== "FORMER" || Number(m.expense || 0) > 0 || Number(m.paidExpense || 0) > 0)
  );
  const totalExpense = Number(
    participants.reduce((sum, m) => sum + Number(m.expense || 0), 0).toFixed(2)
  );
  const count = Math.max(1, participants.length);
  const perPerson = Number((totalExpense / count).toFixed(2));

  // 已按比例结清时，垫付与实担可能完全相等，不能再次平均分摊。
  const hasCustomBorneSplit = participants.some(
    (m) => m.hasSplitShares || (m.paidExpense != null && Math.abs(Number(m.paidExpense) - Number(m.expense || 0)) >= 0.01)
  );

  const totalCents = Math.round(totalExpense * 100);
  const memberBalances = participants.map((m, idx) => {
    const paid = Number(Number(m.paidExpense != null ? m.paidExpense : (m.expense || 0)).toFixed(2));
    const shouldPay = hasCustomBorneSplit
      ? Number(Number(m.expense || 0).toFixed(2))
      : (Math.floor(totalCents / count) + (idx < totalCents % count ? 1 : 0)) / 100;
    const netBalance = Number((paid - shouldPay).toFixed(2));
    return {
      accountId: m.accountId,
      displayName: m.displayName || "成员",
      role: m.role || "MEMBER",
      paid,
      shouldPay,
      netBalance,
    };
  });

  const debtors = memberBalances
    .filter((b) => b.netBalance < -0.005)
    .map((b) => ({ ...b, remain: Math.abs(b.netBalance) }))
    .sort((a, b) => b.remain - a.remain);
  const creditors = memberBalances
    .filter((b) => b.netBalance > 0.005)
    .map((b) => ({ ...b, remain: b.netBalance }))
    .sort((a, b) => b.remain - a.remain);

  const transfers = [];
  let i = 0;
  let j = 0;
  while (i < debtors.length && j < creditors.length) {
    const d = debtors[i];
    const c = creditors[j];
    const amt = Number(Math.min(d.remain, c.remain).toFixed(2));
    if (amt > 0) {
      transfers.push({
        fromAccountId: d.accountId,
        fromName: d.displayName,
        toAccountId: c.accountId,
        toName: c.displayName,
        amount: amt,
      });
    }
    d.remain = Number((d.remain - amt).toFixed(2));
    c.remain = Number((c.remain - amt).toFixed(2));
    if (d.remain < 0.01) i++;
    if (c.remain < 0.01) j++;
  }

  return {
    totalExpense,
    participantCount: participants.length,
    perPersonAmount: perPerson,
    hasSplitShares: hasCustomBorneSplit,
    memberBalances,
    transfers,
  };
}

export function budgetStatusColor(status) {
  if (status === "EXCEEDED") return "#dc2626";
  if (status === "WARNING") return "#d97706";
  return "#ff6b9d";
}

/**
 * 微信小程序导出 CSV 文件：优先写入本地临时文件并通过 wx.shareFileMessage 转发给好友/文件传输助手，
 * 若宿主不支持则降级复制到剪贴板。
 */
export function exportCsvFileOrCopy(filename, csvContent) {
  return new Promise((resolve) => {
    const safeName = String(filename || "ledger.csv").replace(/[\\/:*?"<>|]+/g, "_");
    const content = String(csvContent || "");
    const fallbackCopy = (hint = "已复制 CSV 内容到剪贴板，可粘贴保存为 .csv") => {
      if (typeof uni !== "undefined" && typeof uni.setClipboardData === "function") {
        uni.setClipboardData({
          data: content,
          success: () => {
            uni.showToast({ title: hint, icon: "none", duration: 2600 });
            resolve({ mode: "clipboard" });
          },
          fail: () => resolve({ mode: "failed" }),
        });
      } else {
        resolve({ mode: "unsupported" });
      }
    };

    try {
      if (typeof wx !== "undefined" && wx.getFileSystemManager && wx.env?.USER_DATA_PATH) {
        const fs = wx.getFileSystemManager();
        const filePath = `${wx.env.USER_DATA_PATH}/${safeName}`;
        fs.writeFile({
          filePath,
          data: content,
          encoding: "utf8",
          success: () => {
            if (typeof wx.shareFileMessage === "function") {
              wx.shareFileMessage({
                filePath,
                fileName: safeName,
                success: () => resolve({ mode: "shareFile", filePath }),
                fail: () => fallbackCopy("已取消转发，CSV 内容已复制到剪贴板"),
              });
            } else {
              fallbackCopy();
            }
          },
          fail: () => fallbackCopy(),
        });
        return;
      }
    } catch (_) {}
    fallbackCopy();
  });
}

/**
 * 微信小程序导出原生 Excel (.xlsx) 文件：
 * 将后端返回的 Base64 二进制内容写入本地 .xlsx 文件，优先调用 wx.openDocument 直接在微信内打开预览（右上角可直接转发给好友、保存或用 Excel/WPS 打开），
 * 若不支持则降级调用 wx.shareFileMessage 转发。
 */
export function exportExcelFile(filename, base64Content) {
  return new Promise((resolve) => {
    const safeName = String(filename || "ledger.xlsx").replace(/[\\/:*?"<>|]+/g, "_");
    const b64 = String(base64Content || "");
    if (!b64) {
      uni.showToast({ title: "Excel 文件内容为空", icon: "none" });
      resolve({ mode: "empty" });
      return;
    }

    const shareFallback = (filePath) => {
      if (typeof wx !== "undefined" && typeof wx.shareFileMessage === "function") {
        wx.shareFileMessage({
          filePath,
          fileName: safeName,
          success: () => resolve({ mode: "shareFile", filePath }),
          fail: () => {
            uni.showToast({ title: "已取消转发", icon: "none" });
            resolve({ mode: "cancelled", filePath });
          },
        });
      } else {
        uni.showToast({ title: "当前环境不支持打开 Excel 文件", icon: "none" });
        resolve({ mode: "unsupported" });
      }
    };

    try {
      if (typeof wx !== "undefined" && wx.getFileSystemManager && wx.env?.USER_DATA_PATH) {
        const fs = wx.getFileSystemManager();
        const filePath = `${wx.env.USER_DATA_PATH}/${safeName}`;
        fs.writeFile({
          filePath,
          data: b64,
          encoding: "base64",
          success: () => {
            if (typeof wx.openDocument === "function") {
              wx.openDocument({
                filePath,
                fileType: "xlsx",
                showMenu: true,
                success: () => resolve({ mode: "openDocument", filePath }),
                fail: () => shareFallback(filePath),
              });
            } else {
              shareFallback(filePath);
            }
          },
          fail: () => {
            uni.showToast({ title: "写入 Excel 文件失败，请重试", icon: "none" });
            resolve({ mode: "failed" });
          },
        });
        return;
      }
    } catch (_) {}
    uni.showToast({ title: "请在微信小程序中导出 Excel", icon: "none" });
    resolve({ mode: "unsupported" });
  });
}

/**
 * 解析统计周期的时间阶段：FUTURE（未来）、IN_PROGRESS（进行中）、COMPLETED（已完结）。
 */
export function resolveStatsPeriodPhase(stats = {}, nowInput = new Date()) {
  const periodType = stats?.periodType === "YEAR" ? "YEAR" : "MONTH";
  const now = nowInput instanceof Date ? nowInput : new Date(nowInput);
  const nowYear = now.getFullYear();
  const nowMonth = now.getMonth() + 1;
  const nowDay = now.getDate();
  const year = Number(stats?.year) || nowYear;
  const month = Number(stats?.month) || nowMonth;

  if (periodType === "YEAR") {
    const isFuture = year > nowYear;
    const isCurrent = year === nowYear;
    const isCompleted = year < nowYear;
    const elapsedMonths = isCurrent ? Math.max(1, Math.min(12, nowMonth)) : (isFuture ? 0 : 12);
    const remainingMonths = isCurrent ? Math.max(0, 12 - elapsedMonths) : 0;
    return {
      periodType,
      year,
      month: null,
      nowYear,
      nowMonth,
      nowDay,
      phase: isFuture ? "FUTURE" : (isCurrent ? "IN_PROGRESS" : "COMPLETED"),
      isFuture,
      isCurrent,
      isCompleted,
      totalDaysInMonth: 365,
      elapsedDays: 0,
      remainingDays: 0,
      elapsedMonths,
      remainingMonths,
      periodProgressPct: isCurrent ? Math.round((elapsedMonths / 12) * 100) : (isCompleted ? 100 : 0),
    };
  }

  const isFuture = year > nowYear || (year === nowYear && month > nowMonth);
  const isCurrent = year === nowYear && month === nowMonth;
  const isCompleted = !isFuture && !isCurrent;
  const totalDaysInMonth = new Date(year, month, 0).getDate();
  const elapsedDays = isCurrent
    ? Math.max(1, Math.min(totalDaysInMonth, nowDay))
    : (isFuture ? 0 : totalDaysInMonth);
  const remainingDays = isCurrent ? Math.max(0, totalDaysInMonth - elapsedDays) : 0;
  return {
    periodType,
    year,
    month,
    nowYear,
    nowMonth,
    nowDay,
    phase: isFuture ? "FUTURE" : (isCurrent ? "IN_PROGRESS" : "COMPLETED"),
    isFuture,
    isCurrent,
    isCompleted,
    totalDaysInMonth,
    elapsedDays,
    remainingDays,
    elapsedMonths: 0,
    remainingMonths: 0,
    periodProgressPct: isCurrent ? Math.round((elapsedDays / totalDaysInMonth) * 100) : (isCompleted ? 100 : 0),
  };
}

/**
 * 生成顶部 KPI 卡片的「较上期 / 较上月同期」对比文案，避免当月进行中拿几天和上月整月错比。
 */
export function formatExpenseComparison(stats = {}, nowInput = new Date()) {
  const ctx = resolveStatsPeriodPhase(stats, nowInput);
  const totalExpense = Number(stats?.totalExpense || 0);
  const previousExpense = Number(stats?.previousExpense || 0);
  const fullChangePct = Number(stats?.expenseChangePercent || 0);
  const prevUnit = ctx.periodType === "MONTH" ? "上月" : "上年";

  if (ctx.isFuture) {
    return { text: "周期尚未开始", tone: "" };
  }

  if (ctx.isCurrent) {
    const hasSamePeriodField =
      stats?.samePeriodCompared === true || stats?.previousSamePeriodExpense !== undefined;
    if (hasSamePeriodField) {
      const prevSame = Number(stats?.previousSamePeriodExpense || 0);
      const samePct = Number(stats?.samePeriodChangePercent || 0);
      if (prevSame > 0) {
        const arrow = samePct > 0 ? "▲" : samePct < 0 ? "▼" : "─";
        return {
          text: `较${prevUnit}同期 ${arrow} ${Math.abs(samePct)}%`,
          tone: samePct > 0 ? "up" : samePct < 0 ? "down" : "",
        };
      }
      if (previousExpense > 0) {
        return { text: `${prevUnit}同期无支出`, tone: "" };
      }
      return { text: `${prevUnit}暂无记录`, tone: "" };
    }
    return { text: ctx.periodType === "MONTH" ? `本月已过 ${ctx.elapsedDays} 天` : `今年已过 ${ctx.elapsedMonths} 个月`, tone: "" };
  }

  if (previousExpense > 0) {
    const arrow = fullChangePct > 0 ? "▲" : fullChangePct < 0 ? "▼" : "─";
    return {
      text: `较${prevUnit} ${arrow} ${Math.abs(fullChangePct)}%`,
      tone: fullChangePct > 0 ? "up" : fullChangePct < 0 ? "down" : "",
    };
  }
  if (totalExpense > 0) {
    return { text: `${prevUnit}无支出`, tone: "" };
  }
  return { text: `较${prevUnit} ─ 0%`, tone: "" };
}

/**
 * 纯本地确定性规则引擎：按「进行中进度管控」与「已完结账单复盘」两套规则生成账单小结。
 * - 未来周期、空数据、月初/年初样本不足且无预算预警时直接返回 null（前端隐藏整张卡片）。
 * - 进行中周期：以预算节奏、上月/上年同期对比、去噪月末推算为核心，绝不拿几天去和上月整月算节流。
 * - 已完结周期：以整期环比/同比、预算达成、结构复盘、拿铁因子与共享最终结算为核心。
 */
export function buildLedgerSummary(stats = {}, nowInput = new Date()) {
  const ctx = resolveStatsPeriodPhase(stats, nowInput);
  const {
    periodType,
    year,
    month,
    nowDay,
    phase,
    isFuture,
    isCurrent,
    isCompleted,
    totalDaysInMonth,
    elapsedDays,
    remainingDays,
    elapsedMonths,
    periodProgressPct,
  } = ctx;

  // 1. 未来周期直接隐藏
  if (isFuture) {
    return null;
  }

  const periodLabel = periodType === "MONTH" ? `${month}月` : `${year}年`;
  const prevLabel = periodType === "MONTH" ? "上月" : "上年";
  const prevSamePeriodLabel = periodType === "MONTH" ? "上月同期" : "上年同期";
  const prevFullLabel = periodType === "MONTH" ? "上月整月" : "上年全年";

  const totalExpense = Number(stats?.totalExpense || 0);
  const totalIncome = Number(stats?.totalIncome || 0);
  const balance = Number(stats?.balance ?? (totalIncome - totalExpense));
  const avgExpense = Number(stats?.avgExpense || 0);
  const entryCount = Number(stats?.entryCount || 0);
  const previousExpense = Number(stats?.previousExpense || 0);
  const changePct = Number(stats?.expenseChangePercent || 0);
  const prevSamePeriodExpense = Number(stats?.previousSamePeriodExpense || 0);
  const samePeriodChangePct = Number(stats?.samePeriodChangePercent || 0);
  const hasSamePeriodBase =
    isCurrent &&
    (stats?.samePeriodCompared === true || stats?.previousSamePeriodExpense !== undefined) &&
    prevSamePeriodExpense > 0;

  const isPersonal = stats?.personal !== false;
  const selectedMemberId = stats?.selectedMemberId ?? null;
  const selectedMemberName = String(stats?.selectedMemberName || "").trim();
  const subjectPrefix = selectedMemberName ? `${selectedMemberName}` : "";
  const titlePrefix = selectedMemberName ? `${selectedMemberName}的` : "";
  const title = isCurrent
    ? `${titlePrefix}${periodType === "MONTH" ? `${month}月消费进度` : `${year}年消费进度`}`
    : `${titlePrefix}${periodType === "MONTH" ? `${month}月账单复盘` : `${year}年度账单复盘`}`;

  const expenseCategories = Array.isArray(stats?.expenseCategories) ? stats.expenseCategories : [];
  const memberStats = Array.isArray(stats?.memberStats) ? stats.memberStats : [];
  const trend = Array.isArray(stats?.trend) ? stats.trend : [];
  const topExpenses = Array.isArray(stats?.topExpenses) ? stats.topExpenses : [];
  const budget = !selectedMemberName && stats?.budget && Number(stats.budget.monthlyBudget) > 0 ? stats.budget : null;

  // 2. 空数据直接隐藏（页面趋势图与分类榜已有明确空态提示）
  if (entryCount === 0 || (totalExpense <= 0 && totalIncome <= 0)) {
    return null;
  }

  const expenseTxCount = expenseCategories.reduce((sum, c) => sum + Number(c.count || 0), 0);
  const budgetUsedPct = budget ? Number(budget.usedPercent || 0) : 0;
  const budgetGapPct = budget ? budgetUsedPct - periodProgressPct : 0;
  const hasBudgetAlert = Boolean(
    periodType === "MONTH" &&
    budget &&
    (budget.status === "EXCEEDED" || budget.status === "WARNING" || budgetUsedPct >= 50)
  );

  // 3. 当月/当年起步观察期（样本不足且未触发预算预警）直接隐藏整张小结卡片
  if (isCurrent && !hasBudgetAlert) {
    if (periodType === "MONTH") {
      if (elapsedDays <= 5 || (elapsedDays <= 10 && expenseTxCount < 3 && totalIncome <= 0)) {
        return null;
      }
      if (elapsedDays <= 10 && totalExpense > 0 && expenseTxCount < 3) {
        return null;
      }
    } else if (elapsedMonths <= 1 && (nowDay <= 10 || expenseTxCount < 5)) {
      return null;
    }
  }

  // 4. 只有收入、无支出
  if (totalExpense <= 0 && totalIncome > 0) {
    return {
      phase,
      title,
      isEmpty: false,
      badge: { text: "只进不出", tone: "good" },
      headline: `${subjectPrefix}${periodLabel}净入账 ¥${formatMoney(totalIncome)}，${isCurrent ? "目前暂无支出记录" : "整期无支出记录"}`,
      tags: [
        { label: `共 ${entryCount} 笔收入`, tone: "good" },
        { label: "零支出", tone: "good" },
      ],
      highlights: [
        {
          label: "结余状态",
          text: `${isCurrent ? "截至目前" : "本期"}累计收入 ¥${formatMoney(totalIncome)}，尚未产生任何花销。`,
          tone: "teal",
        },
      ],
      tips: [
        isCurrent
          ? "日常消费记入后，这里会自动为你追踪支出重心、消费节奏与预算余量。"
          : `点击右上角「月报图」或「Excel」，可一键保存${periodLabel}账单留档。`,
      ],
    };
  }

  // 5. 基础衍生指标计算
  const avgPerTx = expenseTxCount > 0 ? totalExpense / expenseTxCount : 0;
  const topCat = expenseCategories[0] || null;
  const secondCat = expenseCategories[1] || null;
  const top2Share = Number(topCat?.percentage || 0) + Number(secondCat?.percentage || 0);

  const mostFreqCat = expenseCategories.length
    ? [...expenseCategories].sort((a, b) => Number(b.count || 0) - Number(a.count || 0))[0]
    : null;

  const observedTrend =
    periodType === "MONTH" && isCurrent
      ? trend.slice(0, elapsedDays)
      : (periodType === "YEAR" && isCurrent ? trend.slice(0, elapsedMonths) : trend);
  const activePoints = observedTrend.filter((p) => Number(p?.expense || 0) > 0);
  const zeroExpenseDays =
    periodType === "MONTH" ? Math.max(0, observedTrend.length - activePoints.length) : 0;
  const peakPoint = activePoints.length
    ? [...activePoints].sort((a, b) => Number(b.expense || 0) - Number(a.expense || 0))[0]
    : null;
  const lowPoint =
    periodType === "YEAR" && activePoints.length >= 2
      ? [...activePoints].sort((a, b) => Number(a.expense || 0) - Number(b.expense || 0))[0]
      : null;

  const biggestEntry = topExpenses[0] || null;
  const biggestAmount = Number(biggestEntry?.amount || 0);
  const biggestRatio = biggestEntry && totalExpense > 0 ? (biggestAmount / totalExpense) * 100 : 0;

  // 储蓄率（有收入时）
  const savingsRate = totalIncome > 0 ? Math.round(((totalIncome - totalExpense) / totalIncome) * 100) : null;

  const activeMemberStat = selectedMemberName
    ? memberStats.find((m) => selectedMemberId != null && String(m.accountId) === String(selectedMemberId))
      || memberStats.find((m) => m.displayName === selectedMemberName)
    : null;

  const alertCats = (budget?.categoryProgress || []).filter(
    (c) => c.status === "EXCEEDED" || c.status === "WARNING"
  );

  // 高频小额拿铁因子（笔数 >= 5，笔均 <= 45，合计 >= 60）
  const latteCat = expenseCategories.find((c) => {
    const cnt = Number(c.count || 0);
    const amt = Number(c.amount || 0);
    return cnt >= 5 && amt >= 60 && amt / cnt <= 45;
  });

  // =========================================================================
  // 分支 A：当月 / 当年进行中（过程管控：预算节奏 + 同期对比 + 去噪月末推算）
  // =========================================================================
  if (isCurrent) {
    // 月末支出推算（仅满 7 天且本月未结束时计算；若单笔 >= 35% 且笔数 >= 3，大额不乘天数以防房租等偶发项拉爆预测）
    const hasOutlierForProjection = Boolean(biggestEntry && expenseTxCount >= 3 && biggestRatio >= 35);
    let projectedMonthExpense = null;
    if (periodType === "MONTH" && elapsedDays >= 7 && remainingDays > 0) {
      if (hasOutlierForProjection) {
        const routineExpense = Math.max(0, totalExpense - biggestAmount);
        const routineDaily = routineExpense / elapsedDays;
        projectedMonthExpense = Number((biggestAmount + routineDaily * totalDaysInMonth).toFixed(2));
      } else {
        projectedMonthExpense = Number((avgExpense * totalDaysInMonth).toFixed(2));
      }
    }

    const exceededPrevFull = previousExpense > 0 && totalExpense > previousExpense;
    const canShowSamePeriodComparison =
      hasSamePeriodBase && (periodType === "MONTH" ? elapsedDays >= 6 : elapsedMonths >= 2);
    const prevSamePeriodDetail =
      periodType === "MONTH" ? `上月同期（1~${elapsedDays}日）` : "上年同期（截至去年今日）";

    // A1. 状态徽章与一句话总评
    let badge = { text: "进度平稳", tone: "neutral" };
    let headline = `${subjectPrefix}${periodLabel}已过 ${
      periodType === "MONTH" ? `${elapsedDays} 天` : `${elapsedMonths} 个月`
    }，累计支出 ¥${formatMoney(totalExpense)}${topCat ? `，「${topCat.categoryName}」居首` : ""}`;

    if (periodType === "MONTH" && budget) {
      if (budget.status === "EXCEEDED") {
        badge = { text: "预算超支", tone: "danger" };
        headline = `${periodLabel}已超预算 ¥${formatMoney(Math.abs(Number(budget.remaining || 0)))}（已用 ${budgetUsedPct}%）${
          remainingDays > 0 ? `，剩余 ${remainingDays} 天建议收紧非必要开销` : "，建议复盘非必要开销"
        }`;
      } else if ((budgetGapPct >= 15 && elapsedDays >= 3) || (elapsedDays <= 5 && budgetUsedPct >= 50)) {
        badge = { text: "节奏偏快", tone: "warn" };
        headline = `本月进度 ${periodProgressPct}%，预算已用 ${budgetUsedPct}%${
          projectedMonthExpense && projectedMonthExpense > Number(budget.monthlyBudget)
            ? `，按当前节奏预计月末超支 ¥${formatMoney(projectedMonthExpense - Number(budget.monthlyBudget))}`
            : (remainingDays > 0
              ? `，剩余 ${remainingDays} 天日均可用 ¥${formatMoney(budget.dailyAvailable)}`
              : "，临近月底注意控制花销")
        }`;
      } else if (budget.status === "WARNING") {
        badge = { text: "接近上限", tone: "warn" };
        headline = `月度预算已用 ${budgetUsedPct}%，还剩 ¥${formatMoney(budget.remaining)}${
          remainingDays > 0 ? `（剩 ${remainingDays} 天，日均可用 ¥${formatMoney(budget.dailyAvailable)}）` : ""
        }`;
      } else {
        badge = { text: "预算健康", tone: "good" };
        headline = `本月已过 ${periodProgressPct}%，预算已用 ${budgetUsedPct}%，剩余 ¥${formatMoney(budget.remaining)}${
          remainingDays > 0 ? `（日均可用 ¥${formatMoney(budget.dailyAvailable)}）` : ""
        }`;
      }
    } else if (exceededPrevFull) {
      badge = { text: "开支走高", tone: "warn" };
      headline = `${subjectPrefix}${periodLabel}才过 ${
        periodType === "MONTH" ? `${elapsedDays} 天` : `${elapsedMonths} 个月`
      }，支出已超${prevFullLabel}（¥${formatMoney(previousExpense)}）${
        topCat ? `，「${topCat.categoryName}」占比最高` : ""
      }`;
    } else if (canShowSamePeriodComparison) {
      if (samePeriodChangePct >= 25) {
        badge = { text: "进度偏快", tone: "warn" };
        headline = `${subjectPrefix}较${prevSamePeriodLabel}多花 ¥${formatMoney(totalExpense - prevSamePeriodExpense)}（+${samePeriodChangePct}%）${
          topCat ? `，主要拉升来自「${topCat.categoryName}」` : ""
        }`;
      } else if (samePeriodChangePct <= -15) {
        badge = { text: "节奏更省", tone: "good" };
        headline = `${subjectPrefix}较${prevSamePeriodLabel}少花 ¥${formatMoney(prevSamePeriodExpense - totalExpense)}（-${Math.abs(samePeriodChangePct)}%），当前花销更克制`;
      } else {
        badge = { text: "进度平稳", tone: "neutral" };
        headline = `${subjectPrefix}${periodLabel}累计支出 ¥${formatMoney(totalExpense)}，与${prevSamePeriodLabel}（¥${formatMoney(prevSamePeriodExpense)}）基本持平`;
      }
    } else if (savingsRate !== null && balance < 0) {
      badge = { text: "暂超收入", tone: "warn" };
      headline = `${subjectPrefix}${periodLabel}当前支出高于已记收入 ¥${formatMoney(Math.abs(balance))}，可留意大额开销`;
    }

    // A2. 特征标签（最多 4 个）
    const tags = [];
    if (periodType === "MONTH") {
      tags.push({
        label: remainingDays > 0 ? `已过 ${elapsedDays}/${totalDaysInMonth} 天` : "本月最后 1 天",
        tone: "neutral",
      });
    } else {
      tags.push({ label: `已过 ${elapsedMonths}/12 月`, tone: "neutral" });
    }
    if (selectedMemberName && activeMemberStat && Number(activeMemberStat.expensePercentage || 0) > 0) {
      tags.push({ label: `占账本 ${activeMemberStat.expensePercentage}%`, tone: "neutral" });
    }
    if (avgPerTx > 0) {
      tags.push({ label: `笔均 ¥${formatMoney(avgPerTx)}`, tone: "neutral" });
    }
    if (canShowSamePeriodComparison) {
      tags.push({
        label: `较同期 ${samePeriodChangePct > 0 ? "+" : ""}${samePeriodChangePct}%`,
        tone: samePeriodChangePct >= 25 ? "warn" : samePeriodChangePct <= -15 ? "good" : "neutral",
      });
    } else if (savingsRate !== null && savingsRate >= 0) {
      tags.push({ label: `当前结余率 ${savingsRate}%`, tone: savingsRate >= 25 ? "good" : "neutral" });
    }

    // A3. 过程发现（最多 3 条）
    const highlights = [];
    if (topCat) {
      if (mostFreqCat && mostFreqCat.categoryKey !== topCat.categoryKey && Number(mostFreqCat.count || 0) >= 3) {
        const freqAvg = Number(mostFreqCat.amount || 0) / Number(mostFreqCat.count || 1);
        highlights.push({
          label: "支出重心",
          text: `「${topCat.categoryName}」目前花得最多（¥${formatMoney(topCat.amount)}，占 ${topCat.percentage}%）；「${mostFreqCat.categoryName}」最频繁（${mostFreqCat.count} 笔，笔均 ¥${formatMoney(freqAvg)}）。`,
          tone: "pink",
        });
      } else if (secondCat) {
        highlights.push({
          label: "支出重心",
          text: `「${topCat.categoryName}」以 ¥${formatMoney(topCat.amount)}（${topCat.percentage}%）居首，与「${secondCat.categoryName}」合计占当前支出的 ${top2Share.toFixed(1)}%。`,
          tone: "pink",
        });
      } else {
        highlights.push({
          label: "支出重心",
          text: `目前支出集中在「${topCat.categoryName}」，共 ${topCat.count} 笔合计 ¥${formatMoney(topCat.amount)}。`,
          tone: "pink",
        });
      }
    }

    let hasSamePeriodHighlight = false;
    if (biggestEntry && expenseTxCount >= 3 && biggestRatio >= 35) {
      const routineExpense = Math.max(0, totalExpense - biggestAmount);
      const routineAvg = periodType === "MONTH"
        ? routineExpense / Math.max(1, elapsedDays)
        : routineExpense / Math.max(1, elapsedMonths);
      highlights.push({
        label: "大额拉升",
        text: `单笔「${biggestEntry.title}」¥${formatMoney(biggestAmount)} 占了 ${biggestRatio.toFixed(1)}% 支出；剔除后日常开支为 ¥${formatMoney(routineExpense)}（${periodType === "MONTH" ? "日均" : "月均"} ¥${formatMoney(routineAvg)}）。`,
        tone: "amber",
      });
    } else if (canShowSamePeriodComparison) {
      const diff = totalExpense - prevSamePeriodExpense;
      hasSamePeriodHighlight = true;
      highlights.push({
        label: "同期对比",
        text: `截至目前支出 ¥${formatMoney(totalExpense)}，${prevSamePeriodDetail}为 ¥${formatMoney(prevSamePeriodExpense)}，${
          diff > 0.005
            ? `多花 ¥${formatMoney(diff)}（+${samePeriodChangePct}%）`
            : diff < -0.005
              ? `少花 ¥${formatMoney(Math.abs(diff))}（-${Math.abs(samePeriodChangePct)}%）`
              : "基本持平"
        }。`,
        tone: diff > 0.005 ? "amber" : "teal",
      });
    } else if (peakPoint && activePoints.length >= 2) {
      const peakPct = totalExpense > 0 ? ((Number(peakPoint.expense || 0) / totalExpense) * 100).toFixed(1) : "0.0";
      highlights.push({
        label: periodType === "MONTH" ? "近期峰值" : "年度波动",
        text: periodType === "MONTH"
          ? `本月至今已有 ${activePoints.length} 天产生支出，其中 ${peakPoint.label} 花费最高达 ¥${formatMoney(peakPoint.expense)}（占 ${peakPct}%）。`
          : `今年以来有 ${activePoints.length} 个月产生支出，${peakPoint.label} 最高（¥${formatMoney(peakPoint.expense)}）${
            lowPoint && lowPoint.label !== peakPoint.label ? `，${lowPoint.label} 最省（¥${formatMoney(lowPoint.expense)}）` : ""
          }。`,
        tone: "blue",
      });
    }

    if (alertCats.length > 0) {
      const summaryText = alertCats
        .slice(0, 2)
        .map((c) => `「${c.categoryName}」已用 ${c.usedPercent}%`)
        .join("、");
      highlights.push({
        label: "分类预警",
        text: `分类预算提示：${summaryText}，可点击下方分类行查看具体流水。`,
        tone: "amber",
      });
    } else if (projectedMonthExpense !== null) {
      highlights.push({
        label: "月末推算",
        text: `${
          hasOutlierForProjection
            ? `剔除大额「${biggestEntry.title}」后按日常日均外推，本月预计总支出约 ¥${formatMoney(projectedMonthExpense)}`
            : `按当前日均 ¥${formatMoney(avgExpense)} 推算，本月预计总支出约 ¥${formatMoney(projectedMonthExpense)}`
        }${previousExpense > 0 ? `（上月实际 ¥${formatMoney(previousExpense)}）` : ""}。`,
        tone: "teal",
      });
    } else if (canShowSamePeriodComparison && !hasSamePeriodHighlight) {
      const diff = totalExpense - prevSamePeriodExpense;
      highlights.push({
        label: "同期对比",
        text: `截至目前支出 ¥${formatMoney(totalExpense)}，${prevSamePeriodDetail}为 ¥${formatMoney(prevSamePeriodExpense)}，${
          diff > 0.005
            ? `多花 ¥${formatMoney(diff)}（+${samePeriodChangePct}%）`
            : diff < -0.005
              ? `少花 ¥${formatMoney(Math.abs(diff))}（-${Math.abs(samePeriodChangePct)}%）`
              : "基本持平"
        }。`,
        tone: diff > 0.005 ? "amber" : "teal",
      });
    }

    // A4. 面向剩余天数的可执行建议（1~2 条）
    const tips = [];
    if (periodType === "MONTH" && budget) {
      if (budget.status === "EXCEEDED") {
        tips.push(
          `本月已超预算 ¥${formatMoney(Math.abs(Number(budget.remaining || 0)))}，${
            remainingDays > 0 ? `剩余 ${remainingDays} 天` : ""
          }建议优先收紧「${topCat?.categoryName || "头号分类"}」等可弹性调整的支出。`
        );
      } else if (remainingDays > 0 && (budgetGapPct >= 10 || budget.status === "WARNING" || (elapsedDays <= 5 && budgetUsedPct >= 50))) {
        tips.push(`本月还剩 ${remainingDays} 天，将日均花销控制在 ¥${formatMoney(budget.dailyAvailable)} 以内即可稳稳达标。`);
      }
    } else if (periodType === "MONTH" && !budget && !selectedMemberName && elapsedDays >= 7) {
      const baseRef = projectedMonthExpense || previousExpense || totalExpense;
      const suggested = Math.max(500, Math.ceil(baseRef / 100) * 100);
      tips.push(`当前未设月度预算，可参考近期水平先定 ¥${suggested}，消耗达 80% 时会自动提醒。`);
    }

    if (latteCat && tips.length < 2) {
      const saveEst = Math.round(Number(latteCat.amount) * 0.3);
      tips.push(
        `「${latteCat.categoryName}」本月已高频累计 ${latteCat.count} 笔共 ¥${formatMoney(latteCat.amount)}，后半程适当放缓频次可多留约 ¥${saveEst}。`
      );
    } else if (topCat && Number(topCat.percentage || 0) >= 45 && expenseCategories.length >= 2 && tips.length < 2) {
      tips.push(`「${topCat.categoryName}」当前占比达 ${topCat.percentage}%，点击下方分类行可下钻逐笔查看。`);
    }

    if (!tips.length) {
      tips.push(
        periodType === "MONTH"
          ? (remainingDays > 0
            ? `本月还剩 ${remainingDays} 天，继续保持随手记账，月底会自动生成完整月度复盘。`
            : "本月即将收官，点击右上角「月报图」或「Excel」即可一键留档。")
          : "继续保持记账习惯，年底会自动生成完整年度账单复盘。"
      );
    }

    return {
      phase,
      title,
      isEmpty: false,
      badge,
      headline,
      tags: tags.slice(0, 4),
      highlights: highlights.slice(0, 3),
      tips: tips.slice(0, 2),
    };
  }

  // =========================================================================
  // 分支 B：已完结月份 / 年份（完整复盘：整期环比/同比 + 预算达成 + 结算留档）
  // =========================================================================
  let badge = { text: "消费平稳", tone: "neutral" };
  let headline = `${subjectPrefix}${periodLabel}共支出 ¥${formatMoney(totalExpense)}，${
    topCat ? `「${topCat.categoryName}」为头号开销` : `累计 ${entryCount} 笔`
  }`;

  if (periodType === "MONTH" && budget) {
    if (budget.status === "EXCEEDED") {
      badge = { text: "预算超支", tone: "danger" };
      headline = `${periodLabel}超出预算 ¥${formatMoney(Math.abs(Number(budget.remaining || 0)))}（已用 ${budgetUsedPct}%），建议复盘非必要开销`;
    } else {
      badge = { text: "预算达标", tone: "good" };
      headline = `${periodLabel}守住预算（已用 ${budgetUsedPct}%），结余预算 ¥${formatMoney(budget.remaining)}${
        previousExpense > 0 && changePct <= -10 ? `，且较上月省下 ${Math.abs(changePct)}%` : ""
      }`;
    }
  } else if (previousExpense > 0 && changePct >= 25) {
    badge = { text: "开支走高", tone: "warn" };
    headline = `${subjectPrefix}${periodLabel}较${prevLabel}多花 ¥${formatMoney(totalExpense - previousExpense)}（+${changePct}%）${
      topCat ? `，主要拉升来自「${topCat.categoryName}」` : ""
    }`;
  } else if (previousExpense > 0 && changePct <= -15) {
    badge = { text: "节流有效", tone: "good" };
    headline = `${subjectPrefix}${periodLabel}较${prevLabel}少花 ¥${formatMoney(previousExpense - totalExpense)}（省下 ${Math.abs(changePct)}%），消费控制得很好`;
  } else if (savingsRate !== null) {
    if (savingsRate >= 30) {
      badge = { text: "结余充裕", tone: "good" };
      headline = `${subjectPrefix}${periodLabel}结余率 ${savingsRate}%（净结余 ¥${formatMoney(balance)}），收支结构健康`;
    } else if (balance < 0) {
      badge = { text: "收不抵支", tone: "danger" };
      headline = `${subjectPrefix}${periodLabel}支出高于收入 ¥${formatMoney(Math.abs(balance))}，建议复盘主要大额开销`;
    } else {
      badge = { text: "收支有余", tone: "neutral" };
      headline = `${subjectPrefix}${periodLabel}净结余 ¥${formatMoney(balance)}（结余率 ${savingsRate}%），${
        periodType === "MONTH" ? "日均" : "月均"
      }支出 ¥${formatMoney(avgExpense)}`;
    }
  }

  // B2. 特征标签（最多 4 个）
  const tags = [];
  if (selectedMemberName && activeMemberStat && Number(activeMemberStat.expensePercentage || 0) > 0) {
    tags.push({ label: `占账本 ${activeMemberStat.expensePercentage}%`, tone: "neutral" });
  }
  if (avgPerTx > 0) {
    tags.push({ label: `笔均 ¥${formatMoney(avgPerTx)}`, tone: "neutral" });
  }
  if (periodType === "MONTH" && observedTrend.length >= 2) {
    tags.push({
      label: `零消费 ${zeroExpenseDays} 天`,
      tone: zeroExpenseDays >= Math.ceil(observedTrend.length * 0.4) ? "good" : "neutral",
    });
  }
  if (expenseCategories.length >= 2 && expenseTxCount >= 3) {
    tags.push({
      label: top2Share >= 70 ? "开销较集中" : "分布较均衡",
      tone: top2Share >= 70 ? "warn" : "neutral",
    });
  }
  if (savingsRate !== null) {
    tags.push({
      label: savingsRate >= 0 ? `结余率 ${savingsRate}%` : "收不抵支",
      tone: savingsRate >= 25 ? "good" : savingsRate < 0 ? "danger" : "neutral",
    });
  }

  // B3. 复盘发现（最多 3 条）
  const highlights = [];
  if (topCat) {
    if (mostFreqCat && mostFreqCat.categoryKey !== topCat.categoryKey && Number(mostFreqCat.count || 0) >= 3) {
      const freqAvg = Number(mostFreqCat.amount || 0) / Number(mostFreqCat.count || 1);
      highlights.push({
        label: "支出重心",
        text: `「${topCat.categoryName}」花得最多（¥${formatMoney(topCat.amount)}，占 ${topCat.percentage}%）；「${mostFreqCat.categoryName}」最频繁（${mostFreqCat.count} 笔，笔均 ¥${formatMoney(freqAvg)}）。`,
        tone: "pink",
      });
    } else if (secondCat) {
      highlights.push({
        label: "支出重心",
        text: `「${topCat.categoryName}」以 ¥${formatMoney(topCat.amount)}（${topCat.percentage}%）居首，与「${secondCat.categoryName}」合计占总支出的 ${top2Share.toFixed(1)}%。`,
        tone: "pink",
      });
    } else {
      highlights.push({
        label: "支出重心",
        text: `本期支出集中在「${topCat.categoryName}」，共 ${topCat.count} 笔合计 ¥${formatMoney(topCat.amount)}。`,
        tone: "pink",
      });
    }
  }

  if (biggestEntry && expenseTxCount >= 3 && biggestRatio >= 30) {
    const routineExpense = Math.max(0, totalExpense - biggestAmount);
    const routineAvg = periodType === "MONTH" ? routineExpense / totalDaysInMonth : routineExpense / 12;
    highlights.push({
      label: "大额拉升",
      text: `单笔「${biggestEntry.title}」¥${formatMoney(biggestAmount)} 占了 ${biggestRatio.toFixed(1)}% 支出；剔除后日常开支为 ¥${formatMoney(routineExpense)}（${periodType === "MONTH" ? "日均" : "月均"} ¥${formatMoney(routineAvg)}）。`,
      tone: "amber",
    });
  } else if (peakPoint) {
    const peakPct = totalExpense > 0 ? ((Number(peakPoint.expense || 0) / totalExpense) * 100).toFixed(1) : "0.0";
    if (periodType === "MONTH") {
      highlights.push({
        label: "消费节奏",
        text: `全月 ${totalDaysInMonth} 天中有 ${activePoints.length} 天消费、${zeroExpenseDays} 天零消费；${peakPoint.label}花费最高达 ¥${formatMoney(peakPoint.expense)}（占 ${peakPct}%）。`,
        tone: "blue",
      });
    } else {
      highlights.push({
        label: "年度波动",
        text: `全年有 ${activePoints.length} 个月产生支出，${peakPoint.label}最高（¥${formatMoney(peakPoint.expense)}）${
          lowPoint && lowPoint.label !== peakPoint.label ? `，${lowPoint.label}最省（¥${formatMoney(lowPoint.expense)}）` : ""
        }。`,
        tone: "blue",
      });
    }
  }

  if (previousExpense > 0) {
    const diff = totalExpense - previousExpense;
    highlights.push({
      label: periodType === "MONTH" ? "环比变化" : "同比变化",
      text: `相比${prevLabel}（¥${formatMoney(previousExpense)}）${
        diff > 0.005
          ? `增加 ¥${formatMoney(diff)}（+${changePct}%）`
          : diff < -0.005
            ? `减少 ¥${formatMoney(Math.abs(diff))}（${changePct}%）`
            : "基本持平"
      }。`,
      tone: diff > 0.005 ? "amber" : "teal",
    });
  } else {
    const exceededCats = (budget?.categoryProgress || []).filter((c) => c.status === "EXCEEDED");
    if (exceededCats.length > 0) {
      const summaryText = exceededCats
        .slice(0, 2)
        .map((c) => `「${c.categoryName}」占预算 ${c.usedPercent}%`)
        .join("、");
      highlights.push({
        label: "超支分类",
        text: `以下分类超出月度预算：${summaryText}，可点击下方分类行逐笔复盘。`,
        tone: "amber",
      });
    }
  }

  // B4. 复盘与下期建议（1~2 条）
  const tips = [];
  if (periodType === "MONTH" && budget && budget.status === "EXCEEDED") {
    tips.push(
      `${periodLabel}超支 ¥${formatMoney(Math.abs(Number(budget.remaining || 0)))}，后续可重点复盘「${topCat?.categoryName || "头号分类"}」或结合实际调优月度预算。`
    );
  } else if (periodType === "MONTH" && !budget && !selectedMemberName) {
    const suggested = Math.max(500, Math.ceil(totalExpense / 100) * 100);
    tips.push(`该月未设预算，可参考实际花销设一个 ¥${suggested} 的月度预算，帮助后续把控节奏。`);
  }

  if (latteCat && tips.length < 2) {
    const saveEst = Math.round(Number(latteCat.amount) * 0.3);
    tips.push(
      `「${latteCat.categoryName}」全期高频累计 ${latteCat.count} 笔共 ¥${formatMoney(latteCat.amount)}，后续适当减少频次每月可多留约 ¥${saveEst}。`
    );
  } else if (topCat && Number(topCat.percentage || 0) >= 45 && expenseCategories.length >= 2 && tips.length < 2) {
    tips.push(`「${topCat.categoryName}」占比达 ${topCat.percentage}%，点击下方分类行可下钻逐笔复盘。`);
  }

  if (!tips.length) {
    tips.push(`点击右上角「月报图」或「Excel」，可一键保存${periodLabel}账单留档。`);
  }

  return {
    phase,
    title,
    isEmpty: false,
    badge,
    headline,
    tags: tags.slice(0, 4),
    highlights: highlights.slice(0, 3),
    tips: tips.slice(0, 2),
  };
}

// =========================================================================
// 留存与激活辅助常量与纯函数（空状态体验示例、共享账本场景模板、连续记账与轻引导）
// =========================================================================

export const EMPTY_STATE_QUICK_SAMPLES = [
  { label: "午饭28，咖啡15", text: "午饭28，咖啡15", tag: "一句拆两笔" },
  { label: "打车去机场65", text: "打车去机场65", tag: "自动归类" },
  { label: "买菜32，水果24", text: "买菜32，水果24", tag: "生鲜速记" },
];

export const SHARED_BOOK_SCENE_TEMPLATES = [
  { key: "couple", name: "情侣日常", icon: "💑", desc: "吃饭约会与日常共记" },
  { key: "roommate", name: "合租水电", icon: "🏠", desc: "水电燃气与室友均摊" },
  { key: "trip", name: "结伴旅行", icon: "✈️", desc: "交通住宿与旅途 AA" },
  { key: "family", name: "家庭开支", icon: "👨‍👩‍👧", desc: "买菜家用与月度预算" },
];

const SAVE_MILESTONE_STORAGE_KEY = "ledger-save-milestone-v1";
const DISMISSED_NUDGES_STORAGE_KEY = "ledger-dismissed-nudges-v1";

function shiftIsoDate(isoDate, deltaDays) {
  const parts = String(isoDate || "").split("-").map(Number);
  if (parts.length !== 3 || !parts[0] || !parts[1] || !parts[2]) return "";
  const dt = new Date(parts[0], parts[1] - 1, parts[2] + deltaDays);
  const y = dt.getFullYear();
  const m = String(dt.getMonth() + 1).padStart(2, "0");
  const d = String(dt.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

/**
 * 基于月度 dailySummaries（以及可选的 noSpendCheckins）计算截至 referenceDateISO 的连续记账天数。
 * 若今日尚未记账但昨日已记，也保留截至昨日的连续天数，避免当天还没记就归零打击积极性。
 */
export function computeLedgerStreak(dailySummaries = [], referenceDateISO = "", noSpendCheckins = []) {
  if (!referenceDateISO) {
    return { streakDays: 0, recordedToday: false };
  }
  const activeDates = new Set();
  for (const item of dailySummaries || []) {
    if (!item?.date) continue;
    const count = Number(item.count || 0);
    const total = Number(item.expense || 0) + Number(item.income || 0);
    if (count > 0 || total > 0) {
      activeDates.add(String(item.date));
    }
  }
  for (const item of noSpendCheckins || []) {
    if (item?.date) activeDates.add(String(item.date));
  }
  if (!activeDates.size) {
    return { streakDays: 0, recordedToday: false };
  }
  const recordedToday = activeDates.has(referenceDateISO);
  let cursor = recordedToday ? referenceDateISO : shiftIsoDate(referenceDateISO, -1);
  let streakDays = 0;
  while (cursor && activeDates.has(cursor) && streakDays < 31) {
    streakDays += 1;
    cursor = shiftIsoDate(cursor, -1);
  }
  return { streakDays, recordedToday };
}

/**
 * 生成带正向情绪价值的保存反馈文案（连续记账天数 + 本月预算剩余进度）。
 */
export function buildSaveFeedbackMessage({
  savedCount = 1,
  totalEntryCount = 0,
  streakDays = 0,
  budget = null,
} = {}) {
  const count = Math.max(1, Number(savedCount || 1));
  const parts = [count > 1 ? `已记入 ${count} 笔` : (totalEntryCount === 1 ? "首笔记账完成" : "已记 1 笔")];
  if (Number(streakDays) >= 2) {
    parts.push(`连续记账 ${streakDays} 天`);
  }
  const hasBudget = budget && Number(budget.monthlyBudget || 0) > 0;
  if (hasBudget) {
    const remaining = Number(budget.remaining || 0);
    if (budget.status === "EXCEEDED" || remaining < 0) {
      parts.push(`预算已超 ¥${Math.abs(remaining).toFixed(0)}`);
    } else {
      parts.push(`预算还剩 ¥${remaining.toFixed(0)}`);
    }
  }
  return parts.join(" · ");
}

function readMilestoneState() {
  try {
    if (typeof uni === "undefined" || typeof uni.getStorageSync !== "function") {
      return { totalSaved: 0, addMpTipShown: false };
    }
    const raw = uni.getStorageSync(SAVE_MILESTONE_STORAGE_KEY);
    if (raw && typeof raw === "object") {
      return {
        totalSaved: Number(raw.totalSaved || 0),
        addMpTipShown: Boolean(raw.addMpTipShown),
      };
    }
  } catch (_) {}
  return { totalSaved: 0, addMpTipShown: false };
}

function writeMilestoneState(state) {
  try {
    if (typeof uni !== "undefined" && typeof uni.setStorageSync === "function") {
      uni.setStorageSync(SAVE_MILESTONE_STORAGE_KEY, state);
    }
  } catch (_) {}
}

/**
 * 记录一次成功记账保存，累计满 2 笔且未提示过时，触发「添加到我的小程序」轻气泡引导。
 */
export function recordLedgerSaveMilestone(addedCount = 1, existingMonthCount = 0) {
  const prev = readMilestoneState();
  const nextTotal = Math.max(
    prev.totalSaved + Math.max(1, Number(addedCount || 1)),
    Number(existingMonthCount || 0)
  );
  const shouldShowAddMyMpTip = !prev.addMpTipShown && nextTotal >= 2;
  const next = {
    totalSaved: nextTotal,
    addMpTipShown: prev.addMpTipShown || shouldShowAddMyMpTip,
  };
  writeMilestoneState(next);
  return { totalSaved: nextTotal, shouldShowAddMyMpTip };
}

export function isNudgeDismissed(key) {
  if (!key) return false;
  try {
    if (typeof uni === "undefined" || typeof uni.getStorageSync !== "function") return false;
    const raw = uni.getStorageSync(DISMISSED_NUDGES_STORAGE_KEY);
    return Boolean(raw && typeof raw === "object" && raw[key]);
  } catch (_) {
    return false;
  }
}

export function dismissNudge(key) {
  if (!key) return;
  try {
    if (typeof uni === "undefined" || typeof uni.getStorageSync !== "function") return;
    const prev = uni.getStorageSync(DISMISSED_NUDGES_STORAGE_KEY);
    const next = prev && typeof prev === "object" ? { ...prev, [key]: true } : { [key]: true };
    uni.setStorageSync(DISMISSED_NUDGES_STORAGE_KEY, next);
  } catch (_) {}
}

const SUMMARY_PRIVACY_STORAGE_KEY = "ledger_privacy_summary_hidden_v1";
const WALLET_PRIVACY_STORAGE_KEY = "ledger_privacy_wallet_hidden_v1";
const WISH_MASK_STYLE_STORAGE_KEY = "wallet_wish_mask_style_v1";

export const WISH_MASK_STYLE_OPTIONS = [
  { key: "gray", label: "半透明灰蒙层" },
  { key: "frost", label: "磨砂去雾" },
];

export function normalizeWishMaskStyle(style, fallback = "gray") {
  const val = String(style || "").trim().toLowerCase();
  if (val === "gray" || val === "frost") return val;
  return fallback === "frost" ? "frost" : "gray";
}

export function getWishMaskStyle(fallback = "frost") {
  try {
    if (typeof uni === "undefined" || typeof uni.getStorageSync !== "function") {
      return normalizeWishMaskStyle(fallback, fallback);
    }
    const raw = uni.getStorageSync(WISH_MASK_STYLE_STORAGE_KEY);
    if (raw === "gray" || raw === "frost") return raw;
  } catch (_) {}
  return normalizeWishMaskStyle(fallback, fallback);
}

export function setWishMaskStyle(style) {
  const normalized = normalizeWishMaskStyle(style, "gray");
  try {
    if (typeof uni !== "undefined" && typeof uni.setStorageSync === "function") {
      uni.setStorageSync(WISH_MASK_STYLE_STORAGE_KEY, normalized);
    }
  } catch (_) {}
  return normalized;
}

function readBoolStorage(key) {
  try {
    if (typeof uni === "undefined" || typeof uni.getStorageSync !== "function") return false;
    return Boolean(uni.getStorageSync(key));
  } catch (_) {
    return false;
  }
}

function writeBoolStorage(key, value) {
  try {
    if (typeof uni === "undefined" || typeof uni.setStorageSync !== "function") return;
    uni.setStorageSync(key, Boolean(value));
  } catch (_) {}
}

export function isSummaryPrivacyHidden() {
  return readBoolStorage(SUMMARY_PRIVACY_STORAGE_KEY);
}

export function setSummaryPrivacyHidden(hidden) {
  writeBoolStorage(SUMMARY_PRIVACY_STORAGE_KEY, hidden);
  return Boolean(hidden);
}

export function isWalletPrivacyHidden() {
  return readBoolStorage(WALLET_PRIVACY_STORAGE_KEY);
}

export function setWalletPrivacyHidden(hidden) {
  writeBoolStorage(WALLET_PRIVACY_STORAGE_KEY, hidden);
  return Boolean(hidden);
}

export function formatMaskedMoney(amount, hidden, prefix = "¥", compact = false) {
  if (hidden) return "****";
  const formatted = compact ? (formatCompactMoney(amount) || formatMoney(amount)) : formatMoney(amount);
  return `${prefix}${formatted}`;
}
