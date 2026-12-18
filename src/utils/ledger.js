import { getFeeDefinitions } from "./formula.js";

export const DEFAULT_EXPENSE_GROUPS = [
  { key: "cat_food", name: "餐饮美食", emoji: "🍜", type: "EXPENSE", iconName: "utensils", color: "#ea580c", bgColor: "#fff3e8" },
  { key: "cat_travel", name: "交通出行", emoji: "🚇", type: "EXPENSE", iconName: "subway", color: "#2563eb", bgColor: "#edf4ff" },
  { key: "cat_life", name: "日用百货", emoji: "🛒", type: "EXPENSE", iconName: "grocery", color: "#0d9488", bgColor: "#e8faf7" },
  { key: "cat_housing", name: "住房缴费", emoji: "🏠", type: "EXPENSE", iconName: "home", color: "#0891b2", bgColor: "#eaf9fb" },
  { key: "cat_shopping", name: "服饰美容", emoji: "🛍️", type: "EXPENSE", iconName: "shopping-bag", color: "#db2777", bgColor: "#fdf2f8" },
  { key: "cat_leisure", name: "休闲运动", emoji: "🎮", type: "EXPENSE", iconName: "gamepad", color: "#7c3aed", bgColor: "#f3efff" },
  { key: "cat_medical", name: "医疗健康", emoji: "💊", type: "EXPENSE", iconName: "heart-pulse", color: "#dc2626", bgColor: "#fff1f2" },
  { key: "cat_education", name: "文化教育", emoji: "📚", type: "EXPENSE", iconName: "book-open", color: "#4f46e5", bgColor: "#eef2ff" },
  { key: "cat_social", name: "人情社交", emoji: "🎁", type: "EXPENSE", iconName: "gift", color: "#e11d48", bgColor: "#fff0f4" },
  { key: "cat_pet", name: "母婴宠物", emoji: "🐾", type: "EXPENSE", iconName: "paw-print", color: "#9333ea", bgColor: "#faf5ff" },
  { key: "cat_finance", name: "金融保险", emoji: "🏦", type: "EXPENSE", iconName: "landmark", color: "#0284c7", bgColor: "#ecf7fe" },
  { key: "cat_other_expense", name: "其他支出", emoji: "📝", type: "EXPENSE", iconName: "file-text", color: "#64748b", bgColor: "#f1f5f9" },
];

export const DEFAULT_INCOME_GROUPS = [
  { key: "cat_work_income", name: "职业收入", emoji: "💼", type: "INCOME", iconName: "briefcase", color: "#059669", bgColor: "#ecfdf5" },
  { key: "cat_asset_income", name: "理财投资", emoji: "📈", type: "INCOME", iconName: "trending-up", color: "#0284c7", bgColor: "#f0f9ff" },
  { key: "cat_social_income", name: "人情退款", emoji: "🧧", type: "INCOME", iconName: "red_packet", color: "#dc2626", bgColor: "#fef1f1" },
  { key: "cat_other_income", name: "其他收入", emoji: "💰", type: "INCOME", iconName: "coins", color: "#d97706", bgColor: "#fffbeb" },
];

export const DEFAULT_EXPENSE_CATEGORIES = [
  // 餐饮美食
  { key: "dining", name: "正餐外卖", emoji: "🍜", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮美食" },
  { key: "breakfast", name: "早餐宵夜", emoji: "🥟", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮美食" },
  { key: "drink", name: "奶茶咖啡", emoji: "☕", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮美食" },
  { key: "snack", name: "零食甜品", emoji: "🍰", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮美食" },
  { key: "fresh_produce", name: "买菜生鲜", emoji: "🥬", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮美食" },
  // 交通出行
  { key: "subway", name: "地铁公交", emoji: "🚇", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通出行" },
  { key: "transport", name: "打车出行", emoji: "🚕", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通出行" },
  { key: "bike_commute", name: "共享单车", emoji: "🚲", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通出行" },
  { key: "fuel_parking", name: "加油", emoji: "⛽", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通出行" },
  { key: "train_flight", name: "火车机票", emoji: "🚄", type: "EXPENSE", parentKey: "cat_travel", parentName: "交通出行" },
  // 日用百货
  { key: "daily_goods", name: "日用消耗", emoji: "🧴", type: "EXPENSE", parentKey: "cat_life", parentName: "日用百货" },
  { key: "supermarket", name: "超市便利", emoji: "🛒", type: "EXPENSE", parentKey: "cat_life", parentName: "日用百货" },
  { key: "home_furnish", name: "家居百货", emoji: "🛋️", type: "EXPENSE", parentKey: "cat_life", parentName: "日用百货" },
  { key: "express_service", name: "快递服务", emoji: "📦", type: "EXPENSE", parentKey: "cat_life", parentName: "日用百货" },
  // 住房缴费
  { key: "housing", name: "房租物业", emoji: "🏠", type: "EXPENSE", parentKey: "cat_housing", parentName: "住房缴费" },
  { key: "utilities", name: "水电燃气", emoji: "⚡", type: "EXPENSE", parentKey: "cat_housing", parentName: "住房缴费" },
  { key: "communication", name: "话费宽带", emoji: "📶", type: "EXPENSE", parentKey: "cat_housing", parentName: "住房缴费" },
  // 服饰美容
  { key: "shopping", name: "服饰鞋包", emoji: "👕", type: "EXPENSE", parentKey: "cat_shopping", parentName: "服饰美容" },
  { key: "beauty", name: "护肤美妆", emoji: "💄", type: "EXPENSE", parentKey: "cat_shopping", parentName: "服饰美容" },
  // 休闲运动
  { key: "entertainment", name: "电影玩乐", emoji: "🎬", type: "EXPENSE", parentKey: "cat_leisure", parentName: "休闲运动" },
  { key: "fitness", name: "运动健身", emoji: "🏋️", type: "EXPENSE", parentKey: "cat_leisure", parentName: "休闲运动" },
  { key: "game_recharge", name: "游戏充值", emoji: "🎮", type: "EXPENSE", parentKey: "cat_leisure", parentName: "休闲运动" },
  { key: "subscription", name: "会员订阅", emoji: "👑", type: "EXPENSE", parentKey: "cat_leisure", parentName: "休闲运动" },
  // 医疗健康
  { key: "medical", name: "看病买药", emoji: "💊", type: "EXPENSE", parentKey: "cat_medical", parentName: "医疗健康" },
  { key: "checkup", name: "体检保健", emoji: "🩺", type: "EXPENSE", parentKey: "cat_medical", parentName: "医疗健康" },
  // 文化教育
  { key: "education", name: "书籍课程", emoji: "🎓", type: "EXPENSE", parentKey: "cat_education", parentName: "文化教育" },
  { key: "stationery", name: "文具办公", emoji: "✏️", type: "EXPENSE", parentKey: "cat_education", parentName: "文化教育" },
  // 人情社交
  { key: "social", name: "请客送礼", emoji: "🎁", type: "EXPENSE", parentKey: "cat_social", parentName: "人情社交" },
  { key: "red_packet_out", name: "红包份子", emoji: "🧧", type: "EXPENSE", parentKey: "cat_social", parentName: "人情社交" },
  { key: "family_care", name: "孝敬家人", emoji: "❤️", type: "EXPENSE", parentKey: "cat_social", parentName: "人情社交" },
  // 母婴宠物
  { key: "pet", name: "宠物开销", emoji: "🐾", type: "EXPENSE", parentKey: "cat_pet", parentName: "母婴宠物" },
  { key: "baby", name: "母婴亲子", emoji: "🍼", type: "EXPENSE", parentKey: "cat_pet", parentName: "母婴宠物" },
  // 金融保险
  { key: "loan_repay", name: "房贷车贷", emoji: "🏦", type: "EXPENSE", parentKey: "cat_finance", parentName: "金融保险" },
  { key: "insurance", name: "商业保险", emoji: "🛡️", type: "EXPENSE", parentKey: "cat_finance", parentName: "金融保险" },
  // 其他支出
  { key: "other_expense", name: "其他支出", emoji: "📝", type: "EXPENSE", parentKey: "cat_other_expense", parentName: "其他支出" },
];

export const DEFAULT_INCOME_CATEGORIES = [
  { key: "salary", name: "工资薪金", emoji: "💼", type: "INCOME", parentKey: "cat_work_income", parentName: "职业收入" },
  { key: "bonus", name: "奖金绩效", emoji: "🎁", type: "INCOME", parentKey: "cat_work_income", parentName: "职业收入" },
  { key: "side_income", name: "副业兼职", emoji: "💡", type: "INCOME", parentKey: "cat_work_income", parentName: "职业收入" },
  { key: "reimburse", name: "报销补贴", emoji: "💸", type: "INCOME", parentKey: "cat_work_income", parentName: "职业收入" },
  { key: "investment", name: "理财基金", emoji: "📈", type: "INCOME", parentKey: "cat_asset_income", parentName: "理财投资" },
  { key: "interest", name: "利息分红", emoji: "🏦", type: "INCOME", parentKey: "cat_asset_income", parentName: "理财投资" },
  { key: "secondhand", name: "闲置变现", emoji: "📦", type: "INCOME", parentKey: "cat_asset_income", parentName: "理财投资" },
  { key: "red_packet", name: "红包转账", emoji: "🧧", type: "INCOME", parentKey: "cat_social_income", parentName: "人情退款" },
  { key: "refund", name: "退款返现", emoji: "↩️", type: "INCOME", parentKey: "cat_social_income", parentName: "人情退款" },
  { key: "other_income", name: "其他收入", emoji: "💰", type: "INCOME", parentKey: "cat_other_income", parentName: "其他收入" },
];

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

  // 1. 优先查服务端/自定义列表中有合法 parentKey 的项（避免旧后端无 parentKey 字段时遮蔽本地内置映射）
  const dynamicList = Array.isArray(categories) ? categories : [];
  const dynamicHit = dynamicList.find(
    (c) => c && String(c.key || "").toLowerCase() === key && c.parentKey && validGroupKeys.has(c.parentKey)
  );
  if (dynamicHit) {
    return dynamicHit.parentKey;
  }

  // 2. 回退查内置标准分类的默认归属大类
  const defaultCats = isIncome ? DEFAULT_INCOME_CATEGORIES : DEFAULT_EXPENSE_CATEGORIES;
  const defaultHit = defaultCats.find((c) => c && String(c.key || "").toLowerCase() === key);
  if (defaultHit?.parentKey && validGroupKeys.has(defaultHit.parentKey)) {
    return defaultHit.parentKey;
  }

  if (key === "grocery") return "cat_life";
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
  for (const cat of items) {
    if (!cat || !cat.key) continue;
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
  // 自定义一级大类即使暂未添加子类也要展示，方便立即记账或继续新增子类
  return Array.from(map.values()).filter((g) => g.children.length > 0 || Boolean(g.custom));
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
  return `${year}-${pad2(month)}-${pad2(day)}`;
}

/**
 * 构建周一至周日的月历网格，并挂载每日支出/收入汇总。
 */
export function buildCalendarGrid(year, month, dailySummaries = [], todayISO = "") {
  const summaryMap = new Map();
  for (const item of dailySummaries || []) {
    summaryMap.set(item.date, item);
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
    cells.push({
      empty: false,
      key: date,
      date,
      day,
      isToday: date === todayISO,
      expense: Number(summary?.expense || 0),
      income: Number(summary?.income || 0),
      count: Number(summary?.count || 0),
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
    const amount = resolveDisplayEntryAmount(entry);
    if (entry.type === "INCOME") group.income += amount;
    else group.expense += amount;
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
  const unlinked = expenses.filter((e) => !e.linkedBillId && !e.splitSynced && !e.splitShares?.length);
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
 * 纯本地确定性规则引擎：基于账单统计数据生成「账单小结」（零大模型调用，实时计算、数字精准）。
 * 输出包含状态徽章、一句话总评、特征标签、深度数据发现与可执行建议。
 */
export function buildLedgerSummary(stats = {}, nowInput = new Date()) {
  const periodType = stats?.periodType === "YEAR" ? "YEAR" : "MONTH";
  const now = nowInput instanceof Date ? nowInput : new Date(nowInput);
  const year = Number(stats?.year) || now.getFullYear();
  const month = Number(stats?.month) || (now.getMonth() + 1);
  const periodLabel = periodType === "MONTH" ? `${month}月` : `${year}年`;
  const prevLabel = periodType === "MONTH" ? "上月" : "上年";

  const totalExpense = Number(stats?.totalExpense || 0);
  const totalIncome = Number(stats?.totalIncome || 0);
  const balance = Number(stats?.balance ?? (totalIncome - totalExpense));
  const avgExpense = Number(stats?.avgExpense || 0);
  const entryCount = Number(stats?.entryCount || 0);
  const previousExpense = Number(stats?.previousExpense || 0);
  const changePct = Number(stats?.expenseChangePercent || 0);
  const isPersonal = stats?.personal !== false;
  const selectedMemberId = stats?.selectedMemberId ?? null;
  const selectedMemberName = String(stats?.selectedMemberName || "").trim();
  const subjectPrefix = selectedMemberName ? `${selectedMemberName}` : "";

  const expenseCategories = Array.isArray(stats?.expenseCategories) ? stats.expenseCategories : [];
  const memberStats = Array.isArray(stats?.memberStats) ? stats.memberStats : [];
  const trend = Array.isArray(stats?.trend) ? stats.trend : [];
  const topExpenses = Array.isArray(stats?.topExpenses) ? stats.topExpenses : [];
  const budget = !selectedMemberName && stats?.budget && Number(stats.budget.monthlyBudget) > 0 ? stats.budget : null;

  // 1. 空状态
  if (entryCount === 0 || (totalExpense <= 0 && totalIncome <= 0)) {
    return {
      isEmpty: true,
      badge: { text: "待记账", tone: "neutral" },
      headline: selectedMemberName ? `${selectedMemberName}在${periodLabel}还没有记账记录` : `${periodLabel}还没有记账记录`,
      tags: [],
      highlights: [
        {
          label: selectedMemberName ? "筛选提示" : "快速开始",
          text: selectedMemberName
            ? `当前仅查看「${selectedMemberName}」的${periodLabel}统计，可点击上方「全部成员」查看整本账本汇总。`
            : "在记账簿按住底部麦克风说一句「买菜38，打车15」，即可自动拆分明细并生成统计小结。",
          tone: "blue",
        },
      ],
      tips: [
        selectedMemberName
          ? "切换到其他成员或「全部成员」即可对比整本共享账本的消费分布。"
          : "坚持每日记录，月底可自动汇总分类占比、零消费天数与成员对账差额。",
      ],
    };
  }

  // 2. 只有收入、无支出
  if (totalExpense <= 0 && totalIncome > 0) {
    return {
      isEmpty: false,
      badge: { text: "只进不出", tone: "good" },
      headline: `${subjectPrefix}${periodLabel}净入账 ¥${formatMoney(totalIncome)}，暂无支出记录`,
      tags: [
        { label: `共 ${entryCount} 笔收入`, tone: "good" },
        { label: "零支出", tone: "good" },
      ],
      highlights: [
        {
          label: "结余状态",
          text: `本期累计收入 ¥${formatMoney(totalIncome)}，尚未产生任何花销。`,
          tone: "teal",
        },
      ],
      tips: ["日常消费记入后，这里会自动为你拆解支出重心、消费节奏与预算余量。"],
    };
  }

  // 3. 基础衍生指标计算
  const totalDaysInMonth = periodType === "MONTH" ? new Date(year, month, 0).getDate() : 365;
  const isCurrentMonth =
    periodType === "MONTH" && now.getFullYear() === year && now.getMonth() + 1 === month;
  const elapsedDays = isCurrentMonth ? Math.max(1, Math.min(totalDaysInMonth, now.getDate())) : totalDaysInMonth;
  const remainingDays = Math.max(0, totalDaysInMonth - elapsedDays);
  const monthProgressPct = periodType === "MONTH" ? Math.round((elapsedDays / totalDaysInMonth) * 100) : 100;

  const expenseTxCount = expenseCategories.reduce((sum, c) => sum + Number(c.count || 0), 0);
  const avgPerTx = expenseTxCount > 0 ? totalExpense / expenseTxCount : 0;
  const topCat = expenseCategories[0] || null;
  const secondCat = expenseCategories[1] || null;
  const top2Share = Number(topCat?.percentage || 0) + Number(secondCat?.percentage || 0);

  // 最高频分类（按笔数）
  const mostFreqCat = expenseCategories.length
    ? [...expenseCategories].sort((a, b) => Number(b.count || 0) - Number(a.count || 0))[0]
    : null;

  // 趋势分析：活跃天数/月数、零消费天数、峰值与最低点
  const observedTrend =
    periodType === "MONTH" && isCurrentMonth ? trend.slice(0, elapsedDays) : trend;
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

  // 月末支出预测（当月进行中且已过至少 3 天）
  const projectedMonthExpense =
    isCurrentMonth && elapsedDays >= 3 && remainingDays > 0
      ? Number((avgExpense * totalDaysInMonth).toFixed(2))
      : null;

  // 储蓄率（有收入时）
  const savingsRate = totalIncome > 0 ? Math.round(((totalIncome - totalExpense) / totalIncome) * 100) : null;

  // 共享账本 AA 差额分析（仅全员视图展示；单人筛选时聚焦个人消费画像）
  const aa = !isPersonal && !selectedMemberName && memberStats.length >= 2 ? computeAaSettlement(memberStats) : null;
  const activeMemberStat = selectedMemberName
    ? memberStats.find((m) => selectedMemberId != null && String(m.accountId) === String(selectedMemberId))
      || memberStats.find((m) => m.displayName === selectedMemberName)
    : null;

  // 4. 状态徽章与一句话总评（优先级：预算超支/节奏 > 环比大涨/节流 > 储蓄率 > 平稳）
  let badge = { text: "消费平稳", tone: "neutral" };
  let headline = `${subjectPrefix}${periodLabel}共支出 ¥${formatMoney(totalExpense)}，${topCat ? `「${topCat.categoryName}」为头号开销` : `累计 ${entryCount} 笔`}`;

  const budgetUsedPct = budget ? Number(budget.usedPercent || 0) : 0;
  const budgetGapPct = budget ? budgetUsedPct - monthProgressPct : 0;

  if (periodType === "MONTH" && budget) {
    if (budget.status === "EXCEEDED") {
      badge = { text: "预算超支", tone: "danger" };
      headline = `${periodLabel}已超预算 ¥${formatMoney(Math.abs(Number(budget.remaining || 0)))}（已用 ${budgetUsedPct}%），建议收紧非必要开销`;
    } else if (isCurrentMonth && budgetGapPct >= 15 && elapsedDays >= 3) {
      badge = { text: "节奏偏快", tone: "warn" };
      headline = `本月进度 ${monthProgressPct}%，预算已用 ${budgetUsedPct}%${
        projectedMonthExpense && projectedMonthExpense > Number(budget.monthlyBudget)
          ? `，按当前日均预计月末超支 ¥${formatMoney(projectedMonthExpense - Number(budget.monthlyBudget))}`
          : "，后半月需放缓花销"
      }`;
    } else if (budget.status === "WARNING") {
      badge = { text: "接近上限", tone: "warn" };
      headline = `月度预算已用 ${budgetUsedPct}%，还剩 ¥${formatMoney(budget.remaining)}（日均可用 ¥${formatMoney(budget.dailyAvailable)}）`;
    } else {
      badge = { text: "预算健康", tone: "good" };
      headline = `预算控制稳健（已用 ${budgetUsedPct}%），剩余 ¥${formatMoney(budget.remaining)}${
        remainingDays > 0 ? `，日均可用 ¥${formatMoney(budget.dailyAvailable)}` : ""
      }`;
    }
  } else if (previousExpense > 0 && changePct >= 25) {
    badge = { text: "开支走高", tone: "warn" };
    headline = `较${prevLabel}多花 ¥${formatMoney(totalExpense - previousExpense)}（+${changePct}%）${
      topCat ? `，主要拉升来自「${topCat.categoryName}」` : ""
    }`;
  } else if (previousExpense > 0 && changePct <= -15) {
    badge = { text: "节流有效", tone: "good" };
    headline = `较${prevLabel}少花 ¥${formatMoney(previousExpense - totalExpense)}（省下 ${Math.abs(changePct)}%），消费节奏控制得很好`;
  } else if (savingsRate !== null) {
    if (savingsRate >= 30) {
      badge = { text: "结余充裕", tone: "good" };
      headline = `${periodLabel}结余率 ${savingsRate}%（净结余 ¥${formatMoney(balance)}），收支结构健康`;
    } else if (balance < 0) {
      badge = { text: "收不抵支", tone: "danger" };
      headline = `${periodLabel}支出高于收入 ¥${formatMoney(Math.abs(balance))}，建议留意主要大额开销`;
    } else {
      badge = { text: "收支有余", tone: "neutral" };
      headline = `${periodLabel}净结余 ¥${formatMoney(balance)}（结余率 ${savingsRate}%），日均支出 ¥${formatMoney(avgExpense)}`;
    }
  }

  // 5. 精炼特征标签（最多 4 个）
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
  if (expenseCategories.length >= 2) {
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
  } else if (aa && aa.transfers.length > 0) {
    tags.push({ label: `待结差额 ¥${formatMoney(aa.transfers[0].amount)}`, tone: "warn" });
  }

  // 6. 深度数据发现（highlights：3~4 条高信息量结论）
  const highlights = [];

  // 发现 A：消费重心 vs 高频分类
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

  // 发现 B：大额单笔剔除后的「真实日常水平」 OR 消费节奏峰值
  const biggestEntry = topExpenses[0] || null;
  const biggestRatio = biggestEntry && totalExpense > 0
    ? (Number(biggestEntry.amount || 0) / totalExpense) * 100
    : 0;

  if (biggestEntry && expenseTxCount >= 2 && biggestRatio >= 30) {
    const routineExpense = Math.max(0, totalExpense - Number(biggestEntry.amount || 0));
    const routineDaily = periodType === "MONTH" ? routineExpense / Math.max(1, elapsedDays) : routineExpense / 12;
    highlights.push({
      label: "大额拉升",
      text: `单笔「${biggestEntry.title}」¥${formatMoney(biggestEntry.amount)} 占了 ${biggestRatio.toFixed(1)}% 支出；剔除后日常开支为 ¥${formatMoney(routineExpense)}（${periodType === "MONTH" ? "日均" : "月均"} ¥${formatMoney(routineDaily)}）。`,
      tone: "amber",
    });
  } else if (peakPoint) {
    const peakPct = totalExpense > 0 ? ((Number(peakPoint.expense || 0) / totalExpense) * 100).toFixed(1) : "0.0";
    if (periodType === "MONTH") {
      highlights.push({
        label: "消费节奏",
        text: `已过 ${observedTrend.length} 天中有 ${activePoints.length} 天消费、${zeroExpenseDays} 天零消费；${peakPoint.label}花费最高达 ¥${formatMoney(peakPoint.expense)}（占 ${peakPct}%）。`,
        tone: "blue",
      });
    } else {
      highlights.push({
        label: "年度波动",
        text: `全年有 ${activePoints.length} 个月产生支出，${peakPoint.label}最高（¥${formatMoney(peakPoint.expense)}）${
          lowPoint && lowPoint.label !== peakPoint.label
            ? `，${lowPoint.label}最省（¥${formatMoney(lowPoint.expense)}）`
            : ""
        }。`,
        tone: "blue",
      });
    }
  }

  // 发现 C：共享账本成员垫付对账 OR 月末预测 / 分类预算预警
  if (aa && aa.participantCount >= 2) {
    const topPayer = [...aa.memberBalances].sort((a, b) => b.paid - a.paid)[0];
    if (aa.transfers.length > 0) {
      const firstT = aa.transfers[0];
      highlights.push({
        label: "共享对账",
        text: `${topPayer.displayName} 垫付最多（¥${formatMoney(topPayer.paid)}），按${aa.hasSplitShares ? "实际承担份额" : "AA"}结算，${
          aa.transfers.length === 1
            ? `由 ${firstT.fromName} 转给 ${firstT.toName} ¥${formatMoney(firstT.amount)} 即可结清。`
            : `共需 ${aa.transfers.length} 笔转账即可结清。`
        }`,
        tone: "teal",
      });
    } else {
      highlights.push({
        label: "共享对账",
        text: aa.hasSplitShares ? "各成员垫付与实担一致，无需补差。" : `成员人均 ¥${formatMoney(aa.perPersonAmount)}，当前无需补差。`,
        tone: "teal",
      });
    }
  } else {
    const alertCats = (budget?.categoryProgress || []).filter(
      (c) => c.status === "EXCEEDED" || c.status === "WARNING"
    );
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
        text: `按当前日均 ¥${formatMoney(avgExpense)} 推算，本月预计总支出约 ¥${formatMoney(projectedMonthExpense)}${
          previousExpense > 0
            ? `（上月实际 ¥${formatMoney(previousExpense)}）`
            : ""
        }。`,
        tone: "teal",
      });
    } else if (previousExpense > 0) {
      const diff = totalExpense - previousExpense;
      highlights.push({
        label: "环比变化",
        text: `相比${prevLabel}（¥${formatMoney(previousExpense)}）${
          diff > 0 ? `增加 ¥${formatMoney(diff)}（+${changePct}%）` : diff < 0 ? `减少 ¥${formatMoney(Math.abs(diff))}（${changePct}%）` : "基本持平"
        }。`,
        tone: diff > 0 ? "amber" : "teal",
      });
    }
  }

  // 7. 针对性可执行建议（1~2 条，务实克制）
  const tips = [];

  if (periodType === "MONTH" && !budget && !selectedMemberName) {
    const baseRef = projectedMonthExpense || totalExpense;
    const suggested = Math.max(500, Math.ceil(baseRef / 100) * 100);
    tips.push(`当前未设月度预算，可参考近期水平先定 ¥${suggested}，消耗达 80% 时会自动提醒。`);
  } else if (periodType === "MONTH" && budget) {
    if (budget.status === "EXCEEDED") {
      tips.push(
        `本月已超预算 ¥${formatMoney(Math.abs(Number(budget.remaining || 0)))}，建议优先复盘「${topCat?.categoryName || "头号分类"}」等可弹性调整的支出。`
      );
    } else if (remainingDays > 0 && (budgetGapPct >= 10 || budget.status === "WARNING")) {
      tips.push(`本月还剩 ${remainingDays} 天，将日均花销控制在 ¥${formatMoney(budget.dailyAvailable)} 以内即可稳稳达标。`);
    }
  }

  // 识别高频小额拿铁因子（笔数 >= 5，笔均 <= 45，合计 >= 60）
  const latteCat = expenseCategories.find((c) => {
    const cnt = Number(c.count || 0);
    const amt = Number(c.amount || 0);
    return cnt >= 5 && amt >= 60 && amt / cnt <= 45;
  });
  if (latteCat && tips.length < 2) {
    const saveEst = Math.round(Number(latteCat.amount) * 0.3);
    tips.push(
      `「${latteCat.categoryName}」高频累计 ${latteCat.count} 笔共 ¥${formatMoney(latteCat.amount)}，适当减少三分之一频次每月可多留约 ¥${saveEst}。`
    );
  } else if (aa && aa.transfers.length > 0 && tips.length < 2) {
    tips.push(`月底点击上方「一键月度结算」或记账簿「月度结算」，即可直接生成转账对账单长图发给同伴。`);
  } else if (topCat && Number(topCat.percentage || 0) >= 45 && expenseCategories.length >= 2 && tips.length < 2) {
    tips.push(`「${topCat.categoryName}」占比达 ${topCat.percentage}%，点击下方分类行可下钻逐笔复盘。`);
  }

  if (!tips.length) {
    tips.push("当前消费节奏平稳，坚持每日语音速记，月底可点右上角「月报图」或「Excel」一键留档。");
  }

  return {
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
 * 基于月度 dailySummaries 计算截至 referenceDateISO 的连续记账天数。
 * 若今日尚未记账但昨日已记，也保留截至昨日的连续天数，避免当天还没记就归零打击积极性。
 */
export function computeLedgerStreak(dailySummaries = [], referenceDateISO = "") {
  if (!referenceDateISO || !Array.isArray(dailySummaries) || !dailySummaries.length) {
    return { streakDays: 0, recordedToday: false };
  }
  const activeDates = new Set();
  for (const item of dailySummaries) {
    if (!item?.date) continue;
    const count = Number(item.count || 0);
    const total = Number(item.expense || 0) + Number(item.income || 0);
    if (count > 0 || total > 0) {
      activeDates.add(String(item.date));
    }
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
