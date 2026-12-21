import { normalizeHexColor } from "./theme.js";

export const HOME_LAYOUT_STORAGE_KEY = "app_home_layout_v1";
export const PENDING_LEDGER_ACTION_KEY = "app_pending_ledger_action_v1";

export const GRID_SPANS = [
  { key: "span-3", label: "1/4 小方卡", desc: "一行排 4 个", cols: 3, rows: 1, cropWidth: 320, cropHeight: 320 },
  { key: "span-4", label: "1/3 中方卡", desc: "一行排 3 个", cols: 4, rows: 1, cropWidth: 360, cropHeight: 320 },
  { key: "span-6", label: "半宽横卡", desc: "一行排 2 个", cols: 6, rows: 1, cropWidth: 500, cropHeight: 300 },
  { key: "span-6x2", label: "半宽大画报", desc: "左 2×2 配右 4 卡", cols: 6, rows: 2, cropWidth: 480, cropHeight: 520 },
  { key: "span-12", label: "整行横卡", desc: "顶部/装饰横条", cols: 12, rows: 1, cropWidth: 720, cropHeight: 240 },
  { key: "span-12x2", label: "整行大卡", desc: "圆环预算/流水", cols: 12, rows: 2, cropWidth: 720, cropHeight: 420 },
];

export const VALID_SPAN_KEYS = new Set(GRID_SPANS.map((s) => s.key));

export const CARD_TYPE_CATALOG = [
  {
    type: "summary",
    name: "收支核心卡",
    desc: "本月支出/收入/结余/账单数，卡内字段可勾选",
    defaultSpan: "span-12",
    icon: "wallet",
    tag: "核心",
  },
  {
    type: "budget",
    name: "圆环月度预算",
    desc: "直观圆环占比 + 日均消费，共享账本支持整本/个人双轨",
    defaultSpan: "span-12x2",
    icon: "target",
    tag: "圆环",
  },
  {
    type: "period",
    name: "周期收支卡",
    desc: "本年 / 本月 / 本周 +收入 / -支出对比",
    defaultSpan: "span-3",
    icon: "calendar",
    tag: "年度/周度",
  },
  {
    type: "category",
    name: "单分类收支卡",
    desc: "任选餐饮/交通/工资/理财等分类，看月/年/累计金额",
    defaultSpan: "span-3",
    icon: "tag",
    tag: "单分类",
  },
  {
    type: "countdown",
    name: "纪念日 / 倒计时",
    desc: "相恋天数、距过年/生日剩几天、记账打卡天数",
    defaultSpan: "span-4",
    icon: "clock",
    tag: "倒计时",
  },
  {
    type: "wallet",
    name: "攒钱荷包卡",
    desc: "全部荷包汇总或指定单个荷包，可放多个荷包卡",
    defaultSpan: "span-6",
    icon: "piggy-bank",
    tag: "多实例",
  },
  {
    type: "recent",
    name: "近期账单列表",
    desc: "展示最近 2～5 笔收支，一键直达完整记账簿",
    defaultSpan: "span-12x2",
    icon: "list",
    tag: "高频",
  },
  {
    type: "poster",
    name: "贴纸 / 画报卡",
    desc: "放角色美图、纯图装饰或存钱小目标标语",
    defaultSpan: "span-6x2",
    icon: "image",
    tag: "装扮灵魂",
  },
];

export const VALID_CARD_TYPES = new Set(CARD_TYPE_CATALOG.map((c) => c.type));

export const QUICK_CARD_BG_COLORS = [
  "", // 跟随主题默认
  "#FFFFFF",
  "#FFE4EF",
  "#FFC4D9",
  "#FFF6CC",
  "#FFFDF5",
  "#E6F7F2",
  "#E8F3FF",
  "#F3ECFF",
  "#1E293B",
];

export const QUICK_CARD_TEXT_COLORS = [
  "", // 自动适配
  "#3F2E22",
  "#4A1D34",
  "#1E3A5F",
  "#FFFFFF",
  "#D6336C",
  "#EA580C",
  "#0F766E",
];

export const QUICK_TEXT_BG_COLORS = [
  "", // 自动柔白/柔黑
  "#FFFFFF",
  "#0F172A",
  "#FFE4EF",
  "#FFF6CC",
  "#E6F7F2",
  "#E8F3FF",
  "#F3ECFF",
  "#FFEDD5",
];

export const FONT_SCALE_OPTIONS = [
  { key: "sm", label: "小号", factor: 0.85 },
  { key: "md", label: "标准", factor: 1 },
  { key: "lg", label: "大号", factor: 1.18 },
  { key: "xl", label: "特大", factor: 1.38 },
];

export const TEXT_POSITION_GRID = [
  { key: "top-left", v: "top", h: "left", label: "左上" },
  { key: "top-center", v: "top", h: "center", label: "正上" },
  { key: "top-right", v: "top", h: "right", label: "右上" },
  { key: "middle-left", v: "middle", h: "left", label: "左中" },
  { key: "middle-center", v: "middle", h: "center", label: "正中" },
  { key: "middle-right", v: "middle", h: "right", label: "右中" },
  { key: "bottom-left", v: "bottom", h: "left", label: "左下" },
  { key: "bottom-center", v: "bottom", h: "center", label: "正下" },
  { key: "bottom-right", v: "bottom", h: "right", label: "右下" },
];

export const STICKER_RADIUS_OPTIONS = [
  { key: 0, label: "直角" },
  { key: 20, label: "圆角" },
  { key: 999, label: "圆形" },
];

function makeUid(prefix = "c") {
  return `${prefix}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 6)}`;
}

export function getSpanMeta(spanKey) {
  return GRID_SPANS.find((s) => s.key === spanKey) || GRID_SPANS[2];
}

export function defaultCfgForType(type) {
  switch (type) {
    case "summary":
      return { fields: ["expense", "income", "balance", "count"] };
    case "budget":
      return { scope: "book", showDailyHint: true };
    case "period":
      return { period: "year" }; // "week" | "month" | "year"
    case "category":
      return { categoryKey: "cat_food", categoryName: "餐饮美食", entryType: "EXPENSE", period: "month" };
    case "countdown":
      return { label: "距离春节", targetDate: "2027-02-06", mode: "countdown" }; // "countdown" | "countup" | "annual" | "streak"
    case "wallet":
      return { walletId: "ALL", showProgress: true };
    case "recent":
      return { limit: 3, filter: "all" }; // "all" | "expense" | "mine"
    case "poster":
      return { overlayMode: "slogan", slogan: "今年攒下 3 万！" }; // "pure" | "slogan" | "date" | "streak"
    default:
      return {};
  }
}

export function createCardInstance(type, overrides = {}) {
  const safeType = VALID_CARD_TYPES.has(type) ? type : "poster";
  const catalogItem = CARD_TYPE_CATALOG.find((c) => c.type === safeType);
  const baseCfg = defaultCfgForType(safeType);
  return normalizeCard({
    uid: overrides.uid || makeUid(safeType.slice(0, 3)),
    type: safeType,
    span: overrides.span || catalogItem?.defaultSpan || "span-6",
    bgColor: overrides.bgColor ?? "",
    bgOpacity: overrides.bgOpacity ?? 94,
    bgImage: overrides.bgImage ?? "",
    bgFit: overrides.bgFit || "cover", // "cover" | "sticker"
    bgPosX: overrides.bgPosX,
    bgPosY: overrides.bgPosY,
    bgScale: overrides.bgScale,
    bgImageOpacity: overrides.bgImageOpacity ?? 100,
    bgRadius: overrides.bgRadius ?? 20,
    bgMask: overrides.bgMask ?? 10,
    textColor: overrides.textColor ?? "",
    fontScale: overrides.fontScale || "md",
    textAlign: overrides.textAlign || (safeType === "countdown" ? "center" : "left"),
    textVAlign: overrides.textVAlign || (safeType === "poster" ? "bottom" : (safeType === "countdown" ? "middle" : "")),
    textBgMode: overrides.textBgMode ?? (safeType === "poster" ? "pill" : "none"),
    textBgColor: overrides.textBgColor ?? "",
    textBgOpacity: overrides.textBgOpacity ?? 84,
    cfg: { ...baseCfg, ...(overrides.cfg || {}) },
  });
}

function clampNum(val, min, max, fallback) {
  const n = Number(val);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, Math.round(n)));
}

export function normalizeCard(raw) {
  if (!raw || typeof raw !== "object") return null;
  const type = VALID_CARD_TYPES.has(raw.type) ? raw.type : null;
  if (!type) return null;
  const span = VALID_SPAN_KEYS.has(raw.span)
    ? raw.span
    : (CARD_TYPE_CATALOG.find((c) => c.type === type)?.defaultSpan || "span-6");

  // 兼容旧版 3 种固定贴纸枚举，无缝迁移到自由贴纸模式（可调位置/大小/圆角/透明度）
  let bgFit = "cover";
  let legacyPosX = 50;
  let legacyPosY = 50;
  let legacyScale = 100;
  if (raw.bgFit === "sticker") {
    bgFit = "sticker";
    legacyPosX = 86;
    legacyPosY = 86;
    legacyScale = 52;
  } else if (raw.bgFit === "sticker-right") {
    bgFit = "sticker";
    legacyPosX = 96;
    legacyPosY = 86;
    legacyScale = 52;
  } else if (raw.bgFit === "sticker-br") {
    bgFit = "sticker";
    legacyPosX = 96;
    legacyPosY = 96;
    legacyScale = 36;
  } else if (raw.bgFit === "sticker-center") {
    bgFit = "sticker";
    legacyPosX = 50;
    legacyPosY = 50;
    legacyScale = 68;
  }

  const bgPosX = clampNum(raw.bgPosX, 0, 100, legacyPosX);
  const bgPosY = clampNum(raw.bgPosY, 0, 100, legacyPosY);
  const bgScale = bgFit === "sticker"
    ? clampNum(raw.bgScale, 20, 96, legacyScale)
    : clampNum(raw.bgScale, 100, 220, legacyScale);
  const bgImageOpacity = clampNum(raw.bgImageOpacity, 15, 100, 100);
  const bgRadius = [0, 20, 999].includes(Number(raw.bgRadius))
    ? Number(raw.bgRadius)
    : clampNum(raw.bgRadius, 0, 999, 20);

  const bgColor = raw.bgColor ? normalizeHexColor(raw.bgColor, "") : "";
  const textColor = raw.textColor ? normalizeHexColor(raw.textColor, "") : "";
  const bgOpacity = clampNum(raw.bgOpacity, 20, 100, 94);
  const bgMask = clampNum(raw.bgMask, 0, 75, 10);
  const bgImage = typeof raw.bgImage === "string" ? raw.bgImage.trim().slice(0, 500) : "";

  const fontScale = ["sm", "md", "lg", "xl"].includes(raw.fontScale) ? raw.fontScale : "md";
  const textAlign = ["left", "center", "right"].includes(raw.textAlign)
    ? raw.textAlign
    : (type === "countdown" ? "center" : "left");
  const textVAlign = ["", "top", "middle", "bottom"].includes(raw.textVAlign)
    ? raw.textVAlign
    : (type === "poster" ? "bottom" : (type === "countdown" ? "middle" : ""));
  const textBgMode = ["none", "pill", "card"].includes(raw.textBgMode)
    ? raw.textBgMode
    : (type === "poster" ? "pill" : "none");
  const textBgColor = raw.textBgColor ? normalizeHexColor(raw.textBgColor, "") : "";
  const textBgOpacity = clampNum(raw.textBgOpacity, 15, 100, 84);

  const baseCfg = defaultCfgForType(type);
  const cfg = raw.cfg && typeof raw.cfg === "object" ? { ...baseCfg, ...raw.cfg } : baseCfg;
  return {
    uid: String(raw.uid || makeUid(type.slice(0, 3))).slice(0, 40),
    type,
    span,
    bgColor,
    bgOpacity,
    bgImage,
    bgFit,
    bgPosX,
    bgPosY,
    bgScale,
    bgImageOpacity,
    bgRadius,
    bgMask,
    textColor,
    fontScale,
    textAlign,
    textVAlign,
    textBgMode,
    textBgColor,
    textBgOpacity,
    cfg,
  };
}

/**
 * 计算卡片背景图（铺满缩放平移 / 自由贴纸位置大小圆角）的硬件加速样式。
 * 铺满模式下即使平移焦点也数学保证永不露边。
 */
export function computeCardImageStyles(card = {}) {
  const fit = card?.bgFit === "sticker" || String(card?.bgFit || "").startsWith("sticker") ? "sticker" : "cover";
  const opacity = Math.max(0.15, Math.min(1, Number(card?.bgImageOpacity ?? 100) / 100));
  const posX = Math.max(0, Math.min(100, Number(card?.bgPosX ?? (fit === "sticker" ? 86 : 50))));
  const posY = Math.max(0, Math.min(100, Number(card?.bgPosY ?? (fit === "sticker" ? 86 : 50))));

  if (fit === "sticker") {
    const sizePct = Math.max(20, Math.min(96, Number(card?.bgScale ?? 52)));
    const rad = Number(card?.bgRadius ?? 20);
    const borderRadius = rad >= 500 ? "9999rpx" : `${Math.max(0, rad)}rpx`;
    return {
      mode: "sticker",
      style: {
        left: `${posX}%`,
        top: `${posY}%`,
        width: `${sizePct}%`,
        height: `${sizePct}%`,
        transform: `translate(-${posX}%, -${posY}%)`,
        borderRadius,
        opacity: String(opacity),
      },
      isCircle: rad >= 500,
    };
  }

  const rawScale = Math.max(1, Math.min(2.2, Number(card?.bgScale ?? 100) / 100));
  const offsetIntensity = Math.max(Math.abs(posX - 50), Math.abs(posY - 50)) / 50;
  // 若用户调整了 X/Y 焦点而缩放为 100%，自动补足微小安全余量，确保绝对不露出白边
  const effectiveScale = offsetIntensity > 0.01 ? Math.max(rawScale, 1 + offsetIntensity * 0.28) : rawScale;
  const maxShiftPct = (effectiveScale - 1) * 50;
  const tx = Number((((50 - posX) / 50) * maxShiftPct).toFixed(2));
  const ty = Number((((50 - posY) / 50) * maxShiftPct).toFixed(2));
  const scaleStr = Number(effectiveScale.toFixed(3));
  return {
    mode: "cover",
    style: {
      transform: `translate(${tx}%, ${ty}%) scale(${scaleStr})`,
      opacity: String(opacity),
    },
    isCircle: false,
  };
}

function hexToRgba(hex, alpha) {
  const clean = normalizeHexColor(hex, "#FFFFFF").replace("#", "");
  const r = parseInt(clean.slice(0, 2), 16);
  const g = parseInt(clean.slice(2, 4), 16);
  const b = parseInt(clean.slice(4, 6), 16);
  return `rgba(${r}, ${g}, ${b}, ${Number(alpha.toFixed(2))})`;
}

/**
 * 计算卡片文字底板样式（支持无底板 / 磨砂胶囊 / 圆角色块 + 自定义色 + 透明度）
 */
export function computeTextBackdropStyle(card = {}, isDarkTheme = false) {
  const mode = card?.textBgMode || (card?.type === "poster" ? "pill" : "none");
  if (mode === "none") return {};
  const alpha = Math.max(0.15, Math.min(1, Number(card?.textBgOpacity ?? 84) / 100));
  const baseHex = card?.textBgColor || (isDarkTheme ? "#0F172A" : "#FFFFFF");
  return {
    background: hexToRgba(baseHex, alpha),
    borderRadius: mode === "pill" ? "999rpx" : "20rpx",
    padding: mode === "pill" ? "10rpx 20rpx" : "12rpx 16rpx",
  };
}

export function getFontScaleFactor(fontScale = "md") {
  const found = FONT_SCALE_OPTIONS.find((x) => x.key === fontScale);
  return found ? found.factor : 1;
}

export function buildTemplateCards(templateKey = "daily-warm") {
  if (templateKey === "category-sweet") {
    return [
      createCardInstance("summary", {
        uid: "t2_sum",
        span: "span-12",
        cfg: { fields: ["expense", "income", "balance"] },
      }),
      createCardInstance("category", {
        uid: "t2_sal",
        span: "span-4",
        cfg: { categoryKey: "salary", categoryName: "工资", entryType: "INCOME", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t2_inv",
        span: "span-4",
        cfg: { categoryKey: "cat_asset_income", categoryName: "理财", entryType: "INCOME", period: "year" },
      }),
      createCardInstance("period", {
        uid: "t2_yr",
        span: "span-4",
        cfg: { period: "year" },
      }),
      createCardInstance("budget", {
        uid: "t2_bud",
        span: "span-12x2",
        cfg: { scope: "book", showDailyHint: true },
      }),
      createCardInstance("category", {
        uid: "t2_c1",
        span: "span-3",
        cfg: { categoryKey: "cat_food", categoryName: "餐饮", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t2_c2",
        span: "span-3",
        cfg: { categoryKey: "cat_travel", categoryName: "交通", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t2_c3",
        span: "span-3",
        cfg: { categoryKey: "cat_shopping", categoryName: "购物", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t2_c4",
        span: "span-3",
        cfg: { categoryKey: "cat_life", categoryName: "日常", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("recent", {
        uid: "t2_rec",
        span: "span-12x2",
        cfg: { limit: 3, filter: "all" },
      }),
    ];
  }

  if (templateKey === "poster-collage") {
    return [
      createCardInstance("summary", {
        uid: "t3_sum",
        span: "span-12",
        cfg: { fields: ["expense", "income"] },
      }),
      createCardInstance("poster", {
        uid: "t3_pos",
        span: "span-6x2",
        cfg: { overlayMode: "slogan", slogan: "2026 慢慢攒钱 ✨" },
      }),
      createCardInstance("category", {
        uid: "t3_c1",
        span: "span-3",
        cfg: { categoryKey: "cat_food", categoryName: "饮食", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t3_c2",
        span: "span-3",
        cfg: { categoryKey: "cat_life", categoryName: "生活", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t3_c3",
        span: "span-3",
        cfg: { categoryKey: "cat_shopping", categoryName: "购物", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t3_c4",
        span: "span-3",
        cfg: { categoryKey: "cat_travel", categoryName: "交通", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t3_c5",
        span: "span-3",
        cfg: { categoryKey: "cat_social", categoryName: "人情", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t3_c6",
        span: "span-3",
        cfg: { categoryKey: "cat_medical", categoryName: "医疗", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("countdown", {
        uid: "t3_cd1",
        span: "span-3",
        cfg: { label: "坚持记账", mode: "streak" },
      }),
      createCardInstance("countdown", {
        uid: "t3_cd2",
        span: "span-3",
        cfg: { label: "距离春节", targetDate: "2027-02-06", mode: "countdown" },
      }),
      createCardInstance("wallet", {
        uid: "t3_w1",
        span: "span-6",
        cfg: { walletId: "ALL", showProgress: true },
      }),
      createCardInstance("budget", {
        uid: "t3_bud",
        span: "span-12x2",
        cfg: { scope: "book", showDailyHint: true },
      }),
    ];
  }

  // 模板 4：双栏攒钱荷包风（大支出 + 双半宽荷包/目标 + 圆环预算 + 双倒计时 + 近期账单）
  if (templateKey === "wallet-focus") {
    return [
      createCardInstance("summary", {
        uid: "t4_sum",
        span: "span-12",
        cfg: { fields: ["expense", "income", "balance"] },
      }),
      createCardInstance("wallet", {
        uid: "t4_w1",
        span: "span-6",
        cfg: { walletId: "ALL", showProgress: true },
      }),
      createCardInstance("poster", {
        uid: "t4_pos",
        span: "span-6",
        cfg: { overlayMode: "slogan", slogan: "攒下今年小目标 🎯" },
      }),
      createCardInstance("budget", {
        uid: "t4_bud",
        span: "span-12x2",
        cfg: { scope: "book", showDailyHint: true },
      }),
      createCardInstance("countdown", {
        uid: "t4_cd1",
        span: "span-6",
        cfg: { label: "坚持记账", mode: "streak" },
      }),
      createCardInstance("countdown", {
        uid: "t4_cd2",
        span: "span-6",
        cfg: { label: "距离春节", targetDate: "2027-02-06", mode: "countdown" },
      }),
      createCardInstance("recent", {
        uid: "t4_rec",
        span: "span-12x2",
        cfg: { limit: 3, filter: "all" },
      }),
    ];
  }

  // 模板 5：右画报双核风（收支 + 左双叠卡 + 右 2x2 画报 + 圆环预算 + 近期流水）
  if (templateKey === "couple-duo") {
    return [
      createCardInstance("summary", {
        uid: "t5_sum",
        span: "span-12",
        cfg: { fields: ["expense", "income", "balance", "count"] },
      }),
      createCardInstance("countdown", {
        uid: "t5_cd",
        span: "span-6",
        cfg: { label: "坚持记账", mode: "streak" },
      }),
      createCardInstance("poster", {
        uid: "t5_pos",
        span: "span-6x2",
        cfg: { overlayMode: "slogan", slogan: "我们的小家 ✨" },
      }),
      createCardInstance("wallet", {
        uid: "t5_w1",
        span: "span-6",
        cfg: { walletId: "ALL", showProgress: true },
      }),
      createCardInstance("budget", {
        uid: "t5_bud",
        span: "span-12x2",
        cfg: { scope: "book", showDailyHint: true },
      }),
      createCardInstance("recent", {
        uid: "t5_rec",
        span: "span-12x2",
        cfg: { limit: 4, filter: "all" },
      }),
    ];
  }

  // 模板 6：极简大字 4 卡风（零杂乱：整行收支 + 圆环预算 + 本年/本周双半宽 + 近期流水）
  if (templateKey === "night-minimal") {
    return [
      createCardInstance("summary", {
        uid: "t6_sum",
        span: "span-12",
        cfg: { fields: ["expense", "income", "balance"] },
      }),
      createCardInstance("budget", {
        uid: "t6_bud",
        span: "span-12x2",
        cfg: { scope: "book", showDailyHint: true },
      }),
      createCardInstance("period", {
        uid: "t6_yr",
        span: "span-6",
        cfg: { period: "year" },
      }),
      createCardInstance("period", {
        uid: "t6_wk",
        span: "span-6",
        cfg: { period: "week" },
      }),
      createCardInstance("recent", {
        uid: "t6_rec",
        span: "span-12x2",
        cfg: { limit: 3, filter: "all" },
      }),
    ];
  }

  // 模板 7：双核半宽首行（首行左收支 + 右荷包，紧接 4 分类快记 + 预算 + 流水）
  if (templateKey === "split-hero") {
    return [
      createCardInstance("summary", {
        uid: "t7_sum",
        span: "span-6",
        cfg: { fields: ["expense", "income"] },
      }),
      createCardInstance("wallet", {
        uid: "t7_w1",
        span: "span-6",
        cfg: { walletId: "ALL", showProgress: true },
      }),
      createCardInstance("category", {
        uid: "t7_c1",
        span: "span-3",
        cfg: { categoryKey: "cat_food", categoryName: "饮食", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t7_c2",
        span: "span-3",
        cfg: { categoryKey: "cat_travel", categoryName: "交通", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t7_c3",
        span: "span-3",
        cfg: { categoryKey: "cat_shopping", categoryName: "购物", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t7_c4",
        span: "span-3",
        cfg: { categoryKey: "cat_leisure", categoryName: "休闲", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("budget", {
        uid: "t7_bud",
        span: "span-12x2",
        cfg: { scope: "book", showDailyHint: true },
      }),
      createCardInstance("recent", {
        uid: "t7_rec",
        span: "span-12x2",
        cfg: { limit: 3, filter: "all" },
      }),
    ];
  }

  // 模板 8：双画报手账风（收支 + 左右双 2x2 美图画报 + 三联打卡/倒计时/荷包 + 流水）
  if (templateKey === "journal-gallery") {
    return [
      createCardInstance("summary", {
        uid: "t8_sum",
        span: "span-12",
        cfg: { fields: ["expense", "income", "balance"] },
      }),
      createCardInstance("poster", {
        uid: "t8_p1",
        span: "span-6x2",
        cfg: { overlayMode: "slogan", slogan: "好好生活 🌿" },
      }),
      createCardInstance("poster", {
        uid: "t8_p2",
        span: "span-6x2",
        cfg: { overlayMode: "date" },
      }),
      createCardInstance("countdown", {
        uid: "t8_cd1",
        span: "span-4",
        cfg: { label: "坚持记账", mode: "streak" },
      }),
      createCardInstance("countdown", {
        uid: "t8_cd2",
        span: "span-4",
        cfg: { label: "距离春节", targetDate: "2027-02-06", mode: "countdown" },
      }),
      createCardInstance("wallet", {
        uid: "t8_w1",
        span: "span-4",
        cfg: { walletId: "ALL", showProgress: false },
      }),
      createCardInstance("recent", {
        uid: "t8_rec",
        span: "span-12x2",
        cfg: { limit: 3, filter: "all" },
      }),
    ];
  }

  // 模板 9：八宫格秒记墙（收支 + 8 个高频分类小卡原地快记 + 近期流水）
  if (templateKey === "grid-matrix") {
    return [
      createCardInstance("summary", {
        uid: "t9_sum",
        span: "span-12",
        cfg: { fields: ["expense", "income", "count"] },
      }),
      createCardInstance("category", {
        uid: "t9_c1",
        span: "span-3",
        cfg: { categoryKey: "cat_food", categoryName: "饮食", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t9_c2",
        span: "span-3",
        cfg: { categoryKey: "cat_travel", categoryName: "交通", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t9_c3",
        span: "span-3",
        cfg: { categoryKey: "cat_shopping", categoryName: "购物", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t9_c4",
        span: "span-3",
        cfg: { categoryKey: "cat_life", categoryName: "日用", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t9_c5",
        span: "span-3",
        cfg: { categoryKey: "cat_housing", categoryName: "住房", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t9_c6",
        span: "span-3",
        cfg: { categoryKey: "cat_leisure", categoryName: "休闲", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t9_c7",
        span: "span-3",
        cfg: { categoryKey: "cat_medical", categoryName: "医疗", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("category", {
        uid: "t9_c8",
        span: "span-3",
        cfg: { categoryKey: "cat_social", categoryName: "人情", entryType: "EXPENSE", period: "month" },
      }),
      createCardInstance("recent", {
        uid: "t9_rec",
        span: "span-12x2",
        cfg: { limit: 3, filter: "all" },
      }),
    ];
  }

  // 模板 10：账单流置顶（收支 + 近期 5 笔流水置顶 + 三联荷包/本月/打卡 + 圆环预算）
  if (templateKey === "flow-first") {
    return [
      createCardInstance("summary", {
        uid: "t10_sum",
        span: "span-12",
        cfg: { fields: ["expense", "income", "balance", "daily"] },
      }),
      createCardInstance("recent", {
        uid: "t10_rec",
        span: "span-12x2",
        cfg: { limit: 5, filter: "all" },
      }),
      createCardInstance("wallet", {
        uid: "t10_w1",
        span: "span-4",
        cfg: { walletId: "ALL", showProgress: false },
      }),
      createCardInstance("period", {
        uid: "t10_yr",
        span: "span-4",
        cfg: { period: "year" },
      }),
      createCardInstance("countdown", {
        uid: "t10_cd",
        span: "span-4",
        cfg: { label: "坚持记账", mode: "streak" },
      }),
      createCardInstance("budget", {
        uid: "t10_bud",
        span: "span-12x2",
        cfg: { scope: "book", showDailyHint: true },
      }),
    ];
  }

  // 默认模板：日常三联总览（整行支出 + 年/月/周三联 + 圆环预算 + 三联倒计时/荷包 + 近期流水）
  return [
    createCardInstance("summary", {
      uid: "d_sum",
      span: "span-12",
      cfg: { fields: ["expense", "income", "balance", "count"] },
    }),
    createCardInstance("period", {
      uid: "d_yr",
      span: "span-4",
      cfg: { period: "year" },
    }),
    createCardInstance("period", {
      uid: "d_mo",
      span: "span-4",
      cfg: { period: "month" },
    }),
    createCardInstance("period", {
      uid: "d_wk",
      span: "span-4",
      cfg: { period: "week" },
    }),
    createCardInstance("budget", {
      uid: "d_bud",
      span: "span-12x2",
      cfg: { scope: "book", showDailyHint: true },
    }),
    createCardInstance("countdown", {
      uid: "d_cd1",
      span: "span-4",
      cfg: { label: "坚持记账", mode: "streak" },
    }),
    createCardInstance("countdown", {
      uid: "d_cd2",
      span: "span-4",
      cfg: { label: "距离春节", targetDate: "2027-02-06", mode: "countdown" },
    }),
    createCardInstance("wallet", {
      uid: "d_w1",
      span: "span-4",
      cfg: { walletId: "ALL", showProgress: false },
    }),
    createCardInstance("recent", {
      uid: "d_rec",
      span: "span-12x2",
      cfg: { limit: 3, filter: "all" },
    }),
  ];
}

export const HOME_TEMPLATES = [
  { key: "poster-collage", name: "左画报拼图", desc: "左 2×2 画报 + 右 4 小分类快记" },
  { key: "couple-duo", name: "右画报双核", desc: "左双叠卡 + 右 2×2 画报 + 预算" },
  { key: "daily-warm", name: "三联总览板", desc: "收支 + 年月周三联 + 圆环预算" },
  { key: "category-sweet", name: "四格控支墙", desc: "3 联收入 + 预算 + 4 小分类快记" },
  { key: "wallet-focus", name: "双栏攒钱风", desc: "双半宽荷包目标 + 双倒计时" },
  { key: "split-hero", name: "双核半宽首", desc: "首行左收支右荷包 + 4 分类快记" },
  { key: "journal-gallery", name: "双画报手账", desc: "左右双 2×2 美图画报 + 三联小卡" },
  { key: "grid-matrix", name: "八宫格秒记", desc: "8 个高频分类小卡 + 近期流水" },
  { key: "flow-first", name: "流水置顶风", desc: "近期 5 笔账单置顶 + 三联指标" },
  { key: "night-minimal", name: "极简四卡风", desc: "大字留白 · 4 块大卡零杂乱" },
];

/**
 * 纯布局推荐（仅切换 12 列网格结构，不改动用户当前主题色系）
 * 每套均配有等高 3 行迷你线框缩略图，一眼看清结构差异
 */
export const HOME_STYLE_SUITES = [
  {
    key: "layout-left-poster",
    name: "左画报拼图",
    tag: "左画报 + 右4小卡",
    templateKey: "poster-collage",
    miniBlocks: [
      { cols: 12, rows: 1, tone: "card" },
      { cols: 6, rows: 2, tone: "accent" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
    ],
  },
  {
    key: "layout-right-poster",
    name: "右画报双核",
    tag: "左双叠 + 右画报",
    templateKey: "couple-duo",
    miniBlocks: [
      { cols: 12, rows: 1, tone: "card" },
      { cols: 6, rows: 1, tone: "card" },
      { cols: 6, rows: 2, tone: "accent" },
      { cols: 6, rows: 1, tone: "card" },
    ],
  },
  {
    key: "layout-daily-trio",
    name: "三联总览板",
    tag: "年月周三联 + 预算",
    templateKey: "daily-warm",
    miniBlocks: [
      { cols: 12, rows: 1, tone: "card" },
      { cols: 4, rows: 1, tone: "accent" },
      { cols: 4, rows: 1, tone: "card" },
      { cols: 4, rows: 1, tone: "card" },
      { cols: 12, rows: 1, tone: "card" },
    ],
  },
  {
    key: "layout-split-hero",
    name: "双核半宽首",
    tag: "首行双卡 + 4快记",
    templateKey: "split-hero",
    miniBlocks: [
      { cols: 6, rows: 1, tone: "accent" },
      { cols: 6, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 12, rows: 1, tone: "card" },
    ],
  },
  {
    key: "layout-dual-poster",
    name: "双画报手账",
    tag: "左右双2×2画报",
    templateKey: "journal-gallery",
    miniBlocks: [
      { cols: 12, rows: 1, tone: "card" },
      { cols: 6, rows: 2, tone: "accent" },
      { cols: 6, rows: 2, tone: "accent" },
    ],
  },
  {
    key: "layout-grid-matrix",
    name: "八宫格秒记",
    tag: "8分类一键快记",
    templateKey: "grid-matrix",
    miniBlocks: [
      { cols: 12, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "accent" },
      { cols: 3, rows: 1, tone: "accent" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
    ],
  },
  {
    key: "layout-wallet-duo",
    name: "双栏攒钱风",
    tag: "双荷包 + 双倒计时",
    templateKey: "wallet-focus",
    miniBlocks: [
      { cols: 12, rows: 1, tone: "card" },
      { cols: 6, rows: 1, tone: "accent" },
      { cols: 6, rows: 1, tone: "accent" },
      { cols: 6, rows: 1, tone: "card" },
      { cols: 6, rows: 1, tone: "card" },
    ],
  },
  {
    key: "layout-category-control",
    name: "四格控支墙",
    tag: "3联收入 + 4快记",
    templateKey: "category-sweet",
    miniBlocks: [
      { cols: 4, rows: 1, tone: "card" },
      { cols: 4, rows: 1, tone: "card" },
      { cols: 4, rows: 1, tone: "card" },
      { cols: 12, rows: 1, tone: "accent" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
      { cols: 3, rows: 1, tone: "card" },
    ],
  },
  {
    key: "layout-flow-first",
    name: "流水置顶风",
    tag: "近期账单置顶",
    templateKey: "flow-first",
    miniBlocks: [
      { cols: 12, rows: 1, tone: "card" },
      { cols: 12, rows: 1, tone: "accent" },
      { cols: 4, rows: 1, tone: "card" },
      { cols: 4, rows: 1, tone: "card" },
      { cols: 4, rows: 1, tone: "card" },
    ],
  },
  {
    key: "layout-minimal-four",
    name: "极简四卡风",
    tag: "大字留白 · 4大卡",
    templateKey: "night-minimal",
    miniBlocks: [
      { cols: 12, rows: 1, tone: "card" },
      { cols: 12, rows: 1, tone: "accent" },
      { cols: 6, rows: 1, tone: "card" },
      { cols: 6, rows: 1, tone: "card" },
    ],
  },
];

function normalizeBudgetBucket(raw) {
  if (!raw || typeof raw !== "object") return null;
  const monthlyBudget = Number(raw.monthlyBudget ?? 0) || 0;
  const used = Number(raw.used ?? raw.usedAmount ?? 0) || 0;
  const remaining = Number(raw.remaining ?? raw.remainingAmount ?? (monthlyBudget - used)) || 0;
  const dailyAvailable = Number(raw.dailyAvailable ?? raw.dailyRemaining ?? 0) || 0;
  const avgDailyUsed = Number(raw.avgDailyUsed ?? 0) || 0;
  const usedPercent = Number(raw.usedPercent ?? 0) || 0;
  return {
    ...raw,
    monthlyBudget,
    used,
    usedAmount: used,
    remaining,
    remainingAmount: remaining,
    dailyAvailable,
    dailyRemaining: dailyAvailable,
    avgDailyUsed,
    usedPercent,
    status: raw.status || (monthlyBudget > 0 ? "NORMAL" : "NONE"),
  };
}

/**
 * 规范化后端 GET /api/ledger/overview 返回的嵌套 DTO（monthSummary / yearSummary / weekSummary / categoryAmounts / budget），
 * 同时兼容历史平铺结构，避免字段名不一致导致首页金额全为 0.00。
 */
export function normalizeOverviewResponse(raw) {
  if (!raw || typeof raw !== "object") return null;
  const ms = raw.monthSummary || {};
  const ys = raw.yearSummary || {};
  const ws = raw.weekSummary || {};
  const budgetBase = normalizeBudgetBucket(raw.budget);
  const budget = budgetBase
    ? {
        ...budgetBase,
        personalBudget: normalizeBudgetBucket(raw.budget?.personalBudget),
      }
    : null;
  const categories = Array.isArray(raw.categoryAmounts)
    ? raw.categoryAmounts
    : (Array.isArray(raw.categories) ? raw.categories : []);
  const wallets = Array.isArray(raw.wallets) ? raw.wallets : [];
  const recentEntries = Array.isArray(raw.recentEntries) ? raw.recentEntries : [];
  const quickTemplates = Array.isArray(raw.quickTemplates) ? raw.quickTemplates : [];

  return {
    ...raw,
    monthExpense: Number(ms.expense ?? raw.monthExpense ?? 0) || 0,
    monthIncome: Number(ms.income ?? raw.monthIncome ?? 0) || 0,
    monthBalance: Number(ms.balance ?? raw.monthBalance ?? 0) || 0,
    monthEntryCount: Number(ms.entryCount ?? raw.monthEntryCount ?? 0) || 0,
    monthAvgDailyExpense: Number(ms.avgDailyExpense ?? raw.monthAvgDailyExpense ?? 0) || 0,
    yearExpense: Number(ys.expense ?? raw.yearExpense ?? 0) || 0,
    yearIncome: Number(ys.income ?? raw.yearIncome ?? 0) || 0,
    weekExpense: Number(ws.expense ?? raw.weekExpense ?? 0) || 0,
    weekIncome: Number(ws.income ?? raw.weekIncome ?? 0) || 0,
    ledgerEntryCount: Number(raw.ledgerEntryCount ?? 0) || 0,
    ledgerDaysCount: Number(raw.ledgerDaysCount ?? 0) || 0,
    walletTotalBalance: Number(raw.walletTotalBalance ?? 0) || 0,
    budget,
    categories,
    categoryAmounts: categories,
    wallets,
    recentEntries,
    quickTemplates,
  };
}

export function nextSpanKey(currentSpan) {
  const idx = GRID_SPANS.findIndex((s) => s.key === currentSpan);
  const next = GRID_SPANS[(idx + 1 + GRID_SPANS.length) % GRID_SPANS.length];
  return next.key;
}

export function applyStyleToAllCards(cards, sourceCard) {
  if (!Array.isArray(cards) || !sourceCard) return Array.isArray(cards) ? [...cards] : [];
  const bgColor = sourceCard.bgColor || "";
  const bgOpacity = Math.max(20, Math.min(100, Math.round(Number(sourceCard.bgOpacity ?? 94) || 94)));
  const textColor = sourceCard.textColor || "";
  return cards.map((card) => ({
    ...card,
    bgColor,
    bgOpacity,
    textColor,
  }));
}

export function buildDefaultHomeLayout() {
  return {
    version: 1,
    fabStyle: "circle", // "circle" | "pill" | "hidden"
    fabIcon: "edit", // "edit" | "plus" | "mic"
    cards: buildTemplateCards("daily-warm"),
  };
}

export function normalizeHomeLayout(raw) {
  let obj = raw;
  if (typeof raw === "string") {
    try { obj = JSON.parse(raw); } catch (_) { obj = null; }
  }
  if (!obj || typeof obj !== "object") return buildDefaultHomeLayout();
  const fabStyle = ["circle", "pill", "hidden"].includes(obj.fabStyle) ? obj.fabStyle : "circle";
  const fabIcon = ["edit", "plus", "mic"].includes(obj.fabIcon) ? obj.fabIcon : "edit";
  const rawCards = Array.isArray(obj.cards) ? obj.cards : [];
  const cards = rawCards.map(normalizeCard).filter(Boolean).slice(0, 24);
  return {
    version: 1,
    fabStyle,
    fabIcon,
    cards: cards.length ? cards : buildTemplateCards("daily-warm"),
  };
}

export function getStoredHomeLayout() {
  try {
    if (typeof uni !== "undefined" && typeof uni.getStorageSync === "function") {
      const saved = uni.getStorageSync(HOME_LAYOUT_STORAGE_KEY);
      if (saved) return normalizeHomeLayout(saved);
    }
  } catch (_) {}
  return buildDefaultHomeLayout();
}

export function setStoredHomeLayout(layout) {
  const normalized = normalizeHomeLayout(layout);
  try {
    if (typeof uni !== "undefined" && typeof uni.setStorageSync === "function") {
      uni.setStorageSync(HOME_LAYOUT_STORAGE_KEY, JSON.stringify(normalized));
    }
  } catch (_) {}
  return normalized;
}

export function reorderCards(cards, fromIdx, toIdx) {
  if (!Array.isArray(cards)) return [];
  if (fromIdx === toIdx || fromIdx < 0 || toIdx < 0 || fromIdx >= cards.length || toIdx >= cards.length) {
    return [...cards];
  }
  const next = [...cards];
  const [moved] = next.splice(fromIdx, 1);
  next.splice(toIdx, 0, moved);
  return next;
}

/**
 * 计算纪念日/倒计时/打卡天数卡片文案
 */
export function computeCountdownDisplay(cfg = {}, ledgerDaysCount = 0, nowInput = null) {
  const mode = cfg.mode || "countdown";
  const label = String(cfg.label || "").trim() || (mode === "streak" ? "坚持记账" : "重要日子");
  if (mode === "streak") {
    const days = Math.max(0, Number(ledgerDaysCount || 0));
    return { headline: `${days}天`, sub: label, days };
  }

  const now = nowInput instanceof Date ? nowInput : new Date();
  const todayUtc = Date.UTC(now.getFullYear(), now.getMonth(), now.getDate());
  const parts = String(cfg.targetDate || "").split("-").map((n) => Number(n));
  if (parts.length !== 3 || parts.some((n) => !Number.isFinite(n))) {
    return { headline: "设日期", sub: label, days: 0 };
  }
  const [ty, tm, td] = parts;
  const DAY_MS = 86400000;

  if (mode === "countup") {
    const targetUtc = Date.UTC(ty, tm - 1, td);
    const diff = Math.max(0, Math.floor((todayUtc - targetUtc) / DAY_MS) + 1);
    return { headline: `${diff}天`, sub: label, days: diff };
  }

  if (mode === "annual") {
    let nextUtc = Date.UTC(now.getFullYear(), tm - 1, td);
    if (nextUtc < todayUtc) {
      nextUtc = Date.UTC(now.getFullYear() + 1, tm - 1, td);
    }
    const diff = Math.max(0, Math.round((nextUtc - todayUtc) / DAY_MS));
    return { headline: diff === 0 ? "就是今天" : `剩${diff}天`, sub: label, days: diff };
  }

  // countdown
  const targetUtc = Date.UTC(ty, tm - 1, td);
  const diff = Math.round((targetUtc - todayUtc) / DAY_MS);
  if (diff === 0) return { headline: "就是今天", sub: label, days: 0 };
  if (diff > 0) return { headline: `剩${diff}天`, sub: label, days: diff };
  return { headline: `已过${Math.abs(diff)}天`, sub: label, days: Math.abs(diff) };
}

export function setPendingLedgerAction(action) {
  try {
    if (typeof uni !== "undefined" && typeof uni.setStorageSync === "function") {
      uni.setStorageSync(PENDING_LEDGER_ACTION_KEY, JSON.stringify({ action, ts: Date.now() }));
    }
  } catch (_) {}
}

export function consumePendingLedgerAction() {
  try {
    if (typeof uni !== "undefined" && typeof uni.getStorageSync === "function") {
      const raw = uni.getStorageSync(PENDING_LEDGER_ACTION_KEY);
      if (!raw) return null;
      uni.removeStorageSync(PENDING_LEDGER_ACTION_KEY);
      const parsed = typeof raw === "string" ? JSON.parse(raw) : raw;
      if (parsed?.action && Date.now() - Number(parsed.ts || 0) < 15000) {
        return parsed.action;
      }
    }
  } catch (_) {}
  return null;
}
