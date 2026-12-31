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
    desc: "本月支出/收入/结余/账单数，支持多账本/多周期滑动切换",
    defaultSpan: "span-12",
    icon: "wallet",
    tag: "核心",
  },
  {
    type: "budget",
    name: "圆环月度预算",
    desc: "直观圆环占比 + 日均消费，支持自选单本或多账本滑动",
    defaultSpan: "span-12x2",
    icon: "target",
    tag: "圆环",
  },
  {
    type: "period",
    name: "周期收支卡",
    desc: "年 / 月 / 周 / 日自由勾选，1项固定、多项可左右滑动",
    defaultSpan: "span-3",
    icon: "calendar",
    tag: "年月日",
  },
  {
    type: "category",
    name: "单分类收支卡",
    desc: "任选餐饮/交通/工资/理财等分类，轻点周期标可原地切月/年/总",
    defaultSpan: "span-3",
    icon: "tag",
    tag: "单分类",
  },
  {
    type: "countdown",
    name: "纪念日 / 倒计时",
    desc: "相恋天数、距过年/生日、记账打卡，支持叠放多条滑动",
    defaultSpan: "span-4",
    icon: "clock",
    tag: "倒计时",
  },
  {
    type: "wallet",
    name: "攒钱荷包卡",
    desc: "单荷包或勾选多个荷包左右滑动，直达存钱与进度条",
    defaultSpan: "span-6",
    icon: "wallet-purse",
    tag: "多实例",
  },
  {
    type: "wish",
    name: "心愿单进度卡",
    desc: "随进度左清右遮点亮背景图，支持半透明灰蒙层/磨砂去雾与多心愿滑动",
    defaultSpan: "span-12",
    icon: "sparkles",
    tag: "心愿点亮",
  },
  {
    type: "calculator",
    name: "分账计算器",
    desc: "直达常用分账方案，看最新账单与待结状态，多方案可滑动",
    defaultSpan: "span-6",
    icon: "calculator",
    tag: "分账直达",
  },
  {
    type: "recent",
    name: "近期账单列表",
    desc: "展示最近 2～5 笔收支，支持全部/支出/仅本人滑动切换",
    defaultSpan: "span-12x2",
    icon: "list",
    tag: "高频",
  },
  {
    type: "poster",
    name: "贴纸 / 画报卡",
    desc: "单图画报或添加 2～5 张变身手账相册，每页独立图文配色",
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

export const MAX_CARD_STICKERS = 3;

const DEFAULT_STICKER_CORNERS = [
  { x: 12, y: 14 }, // 左上
  { x: 12, y: 88 }, // 左下
  { x: 88, y: 88 }, // 右下
  { x: 88, y: 14 }, // 右上
  { x: 50, y: 50 }, // 居中
];

/**
 * 规范化单张卡片上的多贴纸叠加列表（最多 3 张，每张独立控制位置/大小/圆角/透明度）
 */
export function normalizeCardStickers(rawList) {
  if (!Array.isArray(rawList)) return [];
  const out = [];
  for (let i = 0; i < rawList.length && out.length < MAX_CARD_STICKERS; i++) {
    const item = rawList[i];
    if (!item || typeof item !== "object") continue;
    const url = typeof item.url === "string" ? item.url.trim().slice(0, 500) : "";
    if (!url) continue;
    const fallbackCorner = DEFAULT_STICKER_CORNERS[out.length % DEFAULT_STICKER_CORNERS.length];
    out.push({
      id: String(item.id || `st_${i + 1}_${Date.now().toString(36).slice(-4)}`).slice(0, 40),
      url,
      x: clampNum(item.x, 0, 100, fallbackCorner.x),
      y: clampNum(item.y, 0, 100, fallbackCorner.y),
      scale: clampNum(item.scale, 20, 96, 48),
      radius: [0, 20, 999].includes(Number(item.radius))
        ? Number(item.radius)
        : clampNum(item.radius, 0, 999, 0),
      opacity: clampNum(item.opacity, 15, 100, 100),
    });
  }
  return out;
}

/**
 * 为新添加的叠加贴纸挑选一个尚未被占用的角落，避免连续贴图直接叠在一起
 */
export function pickNextStickerAnchor(existingStickers = []) {
  const list = Array.isArray(existingStickers) ? existingStickers : [];
  for (const pt of DEFAULT_STICKER_CORNERS) {
    const occupied = list.some(
      (s) => Math.abs(Number(s?.x ?? 0) - pt.x) <= 18 && Math.abs(Number(s?.y ?? 0) - pt.y) <= 18
    );
    if (!occupied) return { ...pt };
  }
  return { ...DEFAULT_STICKER_CORNERS[list.length % DEFAULT_STICKER_CORNERS.length] };
}

function makeUid(prefix = "c") {
  return `${prefix}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 6)}`;
}

export function getSpanMeta(spanKey) {
  return GRID_SPANS.find((s) => s.key === spanKey) || GRID_SPANS[2];
}

/**
 * 估算各格数卡片在真机首页网格（702rpx 宽，12 列，行高 176rpx，间距 18rpx）上的真实宽高比，
 * 用于切换布局时为已有背景图匹配最贴合比例的新卡片并判断是否重置焦点/缩放。
 */
export function getSpanAspectRatio(spanKey) {
  const meta = getSpanMeta(spanKey);
  const w = (702 - 18 * (12 / meta.cols - 1)) * (meta.cols / 12);
  const h = meta.rows * 176 + (meta.rows - 1) * 18;
  return Number((w / Math.max(1, h)).toFixed(3));
}

function adaptVisualFieldsForSpan(donor, targetCard) {
  if (!donor) return targetCard;
  const oldRatio = getSpanAspectRatio(donor.span);
  const newRatio = getSpanAspectRatio(targetCard.span);
  const ratioShift = Math.abs(Math.log(Math.max(0.1, newRatio) / Math.max(0.1, oldRatio)));
  const isSmallTarget = targetCard.span === "span-3" || targetCard.span === "span-4";
  const isSticker = donor.bgFit === "sticker";

  const next = { ...targetCard };
  // 继承颜色与文字可读性外观
  if (donor.bgColor) next.bgColor = donor.bgColor;
  if (donor.bgOpacity != null) next.bgOpacity = donor.bgOpacity;
  if (donor.textColor) next.textColor = donor.textColor;
  if (donor.textBgMode) next.textBgMode = donor.textBgMode;
  if (donor.textBgColor) next.textBgColor = donor.textBgColor;
  if (donor.textBgOpacity != null) next.textBgOpacity = donor.textBgOpacity;

  // 继承背景图并根据新卡片比例智能适配焦点、缩放与贴纸尺寸
  if (donor.bgImage) {
    next.bgImage = donor.bgImage;
    next.bgFit = donor.bgFit || "cover";
    next.bgImageOpacity = donor.bgImageOpacity ?? 100;
    next.bgRadius = donor.bgRadius ?? 20;

    if (isSticker) {
      const rawScale = Number(donor.bgScale ?? 52);
      next.bgScale = isSmallTarget
        ? Math.max(36, Math.min(62, Math.round(rawScale)))
        : Math.max(42, Math.min(76, Math.round(rawScale)));
      next.bgPosX = donor.bgPosX ?? 88;
      next.bgPosY = donor.bgPosY ?? 88;
      next.bgMask = donor.bgMask ?? 0;
    } else if (ratioShift > 0.35) {
      // 宽高比变化较大（如横条变竖卡或大卡变小方卡）：自动居中并归位缩放，避免原焦点裁偏
      next.bgScale = 100;
      next.bgPosX = 50;
      next.bgPosY = 50;
      next.bgMask = targetCard.type === "poster" ? 0 : Math.max(8, Number(donor.bgMask ?? 12));
    } else {
      next.bgScale = donor.bgScale ?? 100;
      next.bgPosX = donor.bgPosX ?? 50;
      next.bgPosY = donor.bgPosY ?? 50;
      next.bgMask = donor.bgMask ?? 10;
    }
  }

  // 同步承接多张叠加贴纸，并按新卡尺寸安全适配贴纸比例
  if (Array.isArray(donor.stickers) && donor.stickers.length) {
    next.stickers = normalizeCardStickers(donor.stickers).map((st) => ({
      ...st,
      scale: isSmallTarget
        ? Math.max(32, Math.min(58, Math.round(st.scale)))
        : Math.max(36, Math.min(76, Math.round(st.scale))),
    }));
  }

  // 同类型卡片同时保留子页独立样式
  if (donor.type === targetCard.type && donor.slideStyles && Object.keys(donor.slideStyles).length) {
    const adaptedSlides = {};
    for (const [k, st] of Object.entries(donor.slideStyles)) {
      if (!st || typeof st !== "object") continue;
      if (st.bgImage && st.bgFit !== "sticker" && ratioShift > 0.35) {
        adaptedSlides[k] = { ...st, bgScale: 100, bgPosX: 50, bgPosY: 50 };
      } else {
        adaptedSlides[k] = { ...st };
      }
    }
    next.slideStyles = adaptedSlides;
  }

  return normalizeCard(next);
}

/**
 * 切换布局模板时保留原布局已配置的背景图与配色，并按新卡片类型与宽高比自动智能适配：
 * 1) 优先按同类型 + 同分类/周期精确承接；
 * 2) 其次按同类型卡片承接；
 * 3) 剩余未分配的带图旧卡按新卡片宽高比最接近原则匹配，避免辛苦配好的背景图丢失；
 * 4) 若新卡片仍无背景图，则尽量沿用原布局统一卡片底色/字色风格。
 */
export function applyLayoutPreservingVisuals(prevCards = [], nextCards = []) {
  const donors = Array.isArray(prevCards) ? prevCards.filter(Boolean) : [];
  const targets = Array.isArray(nextCards) ? nextCards.filter(Boolean) : [];
  if (!donors.length || !targets.length) return targets;

  const usedDonorIdx = new Set();
  const result = new Array(targets.length).fill(null);

  const hasVisual = (c) =>
    Boolean(
      c?.bgImage ||
        (Array.isArray(c?.stickers) && c.stickers.length > 0) ||
        c?.bgColor ||
        c?.textColor ||
        (c?.slideStyles && Object.keys(c.slideStyles).length > 0)
    );

  // 第 1 轮：同类型 + 同细项（categoryKey / period）优先匹配有图的旧卡，再匹配有配色的旧卡
  for (let i = 0; i < targets.length; i++) {
    const t = targets[i];
    let bestIdx = -1;
    let bestScore = -1;
    for (let j = 0; j < donors.length; j++) {
      if (usedDonorIdx.has(j)) continue;
      const d = donors[j];
      if (!hasVisual(d) || d.type !== t.type) continue;
      let score = d.bgImage ? 100 : 20;
      if (t.type === "category" && d.cfg?.categoryKey && d.cfg.categoryKey === t.cfg?.categoryKey) {
        score += 50;
      } else if (t.type === "period" && d.cfg?.period && d.cfg.period === t.cfg?.period) {
        score += 40;
      }
      // 比例越相近得分越高
      const diff = Math.abs(Math.log(getSpanAspectRatio(t.span) / getSpanAspectRatio(d.span)));
      score -= diff * 10;
      if (score > bestScore) {
        bestScore = score;
        bestIdx = j;
      }
    }
    if (bestIdx >= 0) {
      usedDonorIdx.add(bestIdx);
      result[i] = adaptVisualFieldsForSpan(donors[bestIdx], t);
    }
  }

  // 第 2 轮：把剩余仍带背景图的旧卡按最接近宽高比分配给尚未匹配到图片的新卡
  const remainingImaged = [];
  for (let j = 0; j < donors.length; j++) {
    if (!usedDonorIdx.has(j) && donors[j]?.bgImage) {
      remainingImaged.push(j);
    }
  }
  for (const donorIdx of remainingImaged) {
    const d = donors[donorIdx];
    const donorRatio = getSpanAspectRatio(d.span);
    let bestTargetIdx = -1;
    let bestDiff = Infinity;
    for (let i = 0; i < targets.length; i++) {
      if (result[i]?.bgImage) continue;
      const diff = Math.abs(Math.log(getSpanAspectRatio(targets[i].span) / donorRatio));
      // 画报卡优先承接剩余美图
      const bonus = targets[i].type === "poster" ? -0.25 : 0;
      if (diff + bonus < bestDiff) {
        bestDiff = diff + bonus;
        bestTargetIdx = i;
      }
    }
    if (bestTargetIdx >= 0) {
      usedDonorIdx.add(donorIdx);
      result[bestTargetIdx] = adaptVisualFieldsForSpan(d, result[bestTargetIdx] || targets[bestTargetIdx]);
    }
  }

  // 第 3 轮：未匹配到的新卡补齐原卡，若旧布局有统一配色则沿用底色/字色风格
  const fallbackColorDonor = donors.find((d) => d.bgColor || d.textColor) || null;
  for (let i = 0; i < targets.length; i++) {
    if (!result[i]) {
      const base = targets[i];
      if (fallbackColorDonor && !base.bgColor && !base.textColor) {
        result[i] = normalizeCard({
          ...base,
          bgColor: fallbackColorDonor.bgColor || "",
          bgOpacity: fallbackColorDonor.bgOpacity ?? base.bgOpacity,
          textColor: fallbackColorDonor.textColor || "",
        });
      } else {
        result[i] = base;
      }
    }
  }
  return result;
}

export const SLIDE_STYLE_FIELDS = [
  "bgColor",
  "bgOpacity",
  "bgImage",
  "bgFit",
  "bgPosX",
  "bgPosY",
  "bgScale",
  "bgImageOpacity",
  "bgRadius",
  "bgMask",
  "stickers",
  "textColor",
  "fontScale",
  "textAlign",
  "textVAlign",
  "textBgMode",
  "textBgColor",
  "textBgOpacity",
];

export const SLIDE_STYLE_FIELD_SET = new Set(SLIDE_STYLE_FIELDS);

export function defaultCfgForType(type) {
  switch (type) {
    case "summary":
      return { fields: ["expense", "income", "balance", "count"], summarySlides: [] };
    case "budget":
      return { scope: "book", bookFilter: "all", budgetSlides: [], showDailyHint: true };
    case "period":
      return { period: "year", periods: ["year"], displayMode: "both" }; // period: "year"|"month"|"week"|"day", displayMode: "both"|"expense"|"income"
    case "category":
      return { categoryKey: "cat_food", categoryName: "餐饮美食", entryType: "EXPENSE", period: "month" };
    case "countdown":
      return { label: "距离春节", targetDate: "2027-02-06", mode: "countdown", items: [] };
    case "wallet":
      return { walletId: "ALL", walletIds: [], showProgress: true };
    case "wish":
      return { wishId: "AUTO", wishIds: [], maskStyle: "gray", showAmount: true };
    case "calculator":
      return { calculatorIds: [] };
    case "recent":
      return { limit: 3, filter: "all", filters: [] }; // "all" | "expense" | "mine"
    case "poster":
      return { overlayMode: "slogan", slogan: "今年攒下 3 万！", slides: [] }; // "pure" | "slogan" | "date" | "streak"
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
    stickers: normalizeCardStickers(overrides.stickers),
    textColor: overrides.textColor ?? "",
    fontScale: overrides.fontScale || "md",
    textAlign: overrides.textAlign || (safeType === "countdown" ? "center" : "left"),
    textVAlign: overrides.textVAlign || (safeType === "poster" ? "bottom" : (safeType === "countdown" ? "middle" : "")),
    textBgMode: overrides.textBgMode ?? (safeType === "poster" ? "pill" : "none"),
    textBgColor: overrides.textBgColor ?? "",
    textBgOpacity: overrides.textBgOpacity ?? 84,
    slideStyles: overrides.slideStyles && typeof overrides.slideStyles === "object" ? overrides.slideStyles : {},
    cfg: { ...baseCfg, ...(overrides.cfg || {}) },
  });
}

/**
 * 原地切换卡片类型：保留当前卡片在网格中的位置（uid）、格数尺寸、背景图/裁切与配色排版，
 * 仅按目标类型智能初始化业务配置 cfg 并清空旧类型的子页独立样式，避免“删卡重做丢图”。
 */
export function convertCardType(card, targetType, context = {}) {
  if (!card || !VALID_CARD_TYPES.has(targetType) || card.type === targetType) {
    return card;
  }
  const baseCfg = defaultCfgForType(targetType);
  let nextCfg = { ...baseCfg };

  if (targetType === "wallet") {
    const wallets = Array.isArray(context.wallets) ? context.wallets.filter((w) => w && !w.archived) : [];
    if (wallets.length) {
      const firstId = String(wallets[0].id);
      nextCfg = { ...nextCfg, walletId: firstId, walletIds: [firstId] };
    }
  } else if (targetType === "wish") {
    nextCfg = { ...nextCfg, wishId: "AUTO", wishIds: [], maskStyle: "gray", showAmount: true };
  } else if (targetType === "calculator") {
    const calcs = Array.isArray(context.calculators) ? context.calculators.filter((c) => c && !c.archived) : [];
    if (calcs.length) {
      nextCfg = { ...nextCfg, calculatorIds: [String(calcs[0].id)] };
    }
  } else if (targetType === "category") {
    const cats = Array.isArray(context.categories) ? context.categories : [];
    const food = cats.find((c) => c?.categoryKey === "cat_food" || c?.categoryKey === "dining");
    const firstExp = food || cats.find((c) => (c?.type || c?.entryType) !== "INCOME");
    if (firstExp) {
      nextCfg = {
        ...nextCfg,
        categoryKey: firstExp.categoryKey || firstExp.key || "cat_food",
        categoryName: firstExp.categoryName || firstExp.name || "餐饮",
        entryType: "EXPENSE",
        period: "month",
      };
    }
  } else if (targetType === "poster" && card.bgImage) {
    nextCfg = { ...nextCfg, overlayMode: "slogan" };
  }

  return createCardInstance(targetType, {
    uid: card.uid,
    span: card.span,
    bgColor: card.bgColor,
    bgOpacity: card.bgOpacity,
    bgImage: card.bgImage,
    bgFit: card.bgFit,
    bgPosX: card.bgPosX,
    bgPosY: card.bgPosY,
    bgScale: card.bgScale,
    bgImageOpacity: card.bgImageOpacity,
    bgMask: card.bgMask,
    bgRadius: card.bgRadius,
    stickers: normalizeCardStickers(card.stickers),
    textColor: card.textColor,
    fontScale: card.fontScale,
    textAlign: card.textAlign,
    textVAlign: card.textVAlign,
    textBgMode: card.textBgMode,
    textBgColor: card.textBgColor,
    textBgOpacity: card.textBgOpacity,
    slideStyles: {},
    cfg: nextCfg,
  });
}

function normalizeTextBgModeValue(val, fallback = "none") {
  if (val === "frosted") return "card";
  if (val === "none" || val === "pill" || val === "card") return val;
  return fallback;
}

function normalizeSingleSlideStyle(raw) {
  if (!raw || typeof raw !== "object") return null;
  const out = {};
  if (raw.bgColor !== undefined) out.bgColor = raw.bgColor ? normalizeHexColor(raw.bgColor, "") : "";
  if (raw.bgOpacity !== undefined) out.bgOpacity = clampNum(raw.bgOpacity, 20, 100, 94);
  if (raw.bgImage !== undefined) out.bgImage = typeof raw.bgImage === "string" ? raw.bgImage.trim().slice(0, 500) : "";
  if (raw.bgFit !== undefined) out.bgFit = raw.bgFit === "sticker" || String(raw.bgFit).startsWith("sticker") ? "sticker" : "cover";
  if (raw.bgPosX !== undefined) out.bgPosX = clampNum(raw.bgPosX, 0, 100, 50);
  if (raw.bgPosY !== undefined) out.bgPosY = clampNum(raw.bgPosY, 0, 100, 50);
  if (raw.bgScale !== undefined) {
    const isSt = out.bgFit === "sticker" || raw.bgFit === "sticker";
    out.bgScale = isSt ? clampNum(raw.bgScale, 20, 96, 52) : clampNum(raw.bgScale, 100, 220, 100);
  }
  if (raw.bgImageOpacity !== undefined) out.bgImageOpacity = clampNum(raw.bgImageOpacity, 15, 100, 100);
  if (raw.bgRadius !== undefined) out.bgRadius = [0, 20, 999].includes(Number(raw.bgRadius)) ? Number(raw.bgRadius) : clampNum(raw.bgRadius, 0, 999, 20);
  if (raw.bgMask !== undefined) out.bgMask = clampNum(raw.bgMask, 0, 75, 10);
  if (raw.stickers !== undefined) out.stickers = normalizeCardStickers(raw.stickers);
  if (raw.textColor !== undefined) out.textColor = raw.textColor ? normalizeHexColor(raw.textColor, "") : "";
  if (raw.fontScale !== undefined && ["sm", "md", "lg", "xl"].includes(raw.fontScale)) out.fontScale = raw.fontScale;
  if (raw.textAlign !== undefined && ["left", "center", "right"].includes(raw.textAlign)) out.textAlign = raw.textAlign;
  if (raw.textVAlign !== undefined && ["", "top", "middle", "bottom"].includes(raw.textVAlign)) out.textVAlign = raw.textVAlign;
  if (raw.textBgMode !== undefined) {
    const mode = normalizeTextBgModeValue(raw.textBgMode, "");
    if (mode) out.textBgMode = mode;
  }
  if (raw.textBgColor !== undefined) out.textBgColor = raw.textBgColor ? normalizeHexColor(raw.textBgColor, "") : "";
  if (raw.textBgOpacity !== undefined) out.textBgOpacity = clampNum(raw.textBgOpacity, 0, 100, 84);
  return Object.keys(out).length ? out : null;
}

function normalizeSlideStylesMap(rawMap) {
  if (!rawMap || typeof rawMap !== "object" || Array.isArray(rawMap)) return {};
  const entries = Object.entries(rawMap).slice(0, 12);
  const res = {};
  for (const [k, v] of entries) {
    const key = String(k || "").trim().slice(0, 48);
    if (!key) continue;
    const norm = normalizeSingleSlideStyle(v);
    if (norm) res[key] = norm;
  }
  return res;
}

/**
 * 解析卡片当前页（slideKey）生效的完整样式对象：页级独立样式覆盖卡片默认样式，未覆写字段无缝继承卡片默认值。
 */
export function resolveEffectiveSlideCard(card, slideKey = "") {
  if (!card) return null;
  const key = String(slideKey || "");
  const override = key && card.slideStyles && typeof card.slideStyles === "object"
    ? card.slideStyles[key]
    : null;
  if (!override || typeof override !== "object") return card;
  return { ...card, ...override };
}

/**
 * 向卡片或某张子页写入样式补丁：
 * - 单页卡片直接写卡级字段（保持结构最简）；
 * - 多页卡片且指定 slideKey 时，仅将样式字段写入 card.slideStyles[slideKey]，实现每页独立底色/文字色/背景图。
 */
export function patchCardSlideStyle(card, slideKey = "", patch = {}, slideCount = 1) {
  if (!card || !patch || typeof patch !== "object") return card;
  const key = String(slideKey || "");
  if (slideCount <= 1 || !key) {
    const next = { ...card, ...patch };
    if (key && next.slideStyles?.[key]) {
      const nextMap = { ...next.slideStyles };
      const cleaned = { ...nextMap[key] };
      for (const field of Object.keys(patch)) {
        if (SLIDE_STYLE_FIELD_SET.has(field)) delete cleaned[field];
      }
      if (Object.keys(cleaned).length) nextMap[key] = cleaned;
      else delete nextMap[key];
      next.slideStyles = nextMap;
    }
    return next;
  }

  const cardPatch = {};
  const slidePatch = {};
  for (const [k, v] of Object.entries(patch)) {
    if (SLIDE_STYLE_FIELD_SET.has(k)) slidePatch[k] = v;
    else cardPatch[k] = v;
  }
  const nextSlideStyles = { ...(card.slideStyles || {}) };
  if (Object.keys(slidePatch).length) {
    nextSlideStyles[key] = { ...(nextSlideStyles[key] || {}), ...slidePatch };
  }
  return { ...card, ...cardPatch, slideStyles: nextSlideStyles };
}

/**
 * 收集整个首页布局中所有被引用到的图片地址（含悬浮钮、卡片默认背景图与每张子页独立背景图）
 */
export function collectLayoutImageUrls(layoutObj) {
  const urls = new Set();
  if (!layoutObj || typeof layoutObj !== "object") return [];
  if (layoutObj.fabImage) urls.add(String(layoutObj.fabImage).trim());
  const cards = Array.isArray(layoutObj.cards) ? layoutObj.cards : [];
  for (const c of cards) {
    if (c?.bgImage) urls.add(String(c.bgImage).trim());
    if (Array.isArray(c?.stickers)) {
      for (const st of c.stickers) {
        if (st?.url) urls.add(String(st.url).trim());
      }
    }
    if (c?.slideStyles && typeof c.slideStyles === "object") {
      for (const s of Object.values(c.slideStyles)) {
        if (s?.bgImage) urls.add(String(s.bgImage).trim());
        if (Array.isArray(s?.stickers)) {
          for (const st of s.stickers) {
            if (st?.url) urls.add(String(st.url).trim());
          }
        }
      }
    }
  }
  return Array.from(urls).filter(Boolean);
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
  const textBgMode = normalizeTextBgModeValue(
    raw.textBgMode,
    type === "poster" ? "pill" : "none"
  );
  const textBgColor = raw.textBgColor ? normalizeHexColor(raw.textBgColor, "") : "";
  const textBgOpacity = clampNum(raw.textBgOpacity, 0, 100, 84);

  const baseCfg = defaultCfgForType(type);
  const cfg = raw.cfg && typeof raw.cfg === "object" ? { ...baseCfg, ...raw.cfg } : baseCfg;
  const slideStyles = normalizeSlideStylesMap(raw.slideStyles);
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
    stickers: normalizeCardStickers(raw.stickers),
    textColor,
    fontScale,
    textAlign,
    textVAlign,
    textBgMode,
    textBgColor,
    textBgOpacity,
    slideStyles,
    cfg,
  };
}

/**
 * 计算卡片背景图（铺满缩放平移 / 自由贴纸位置大小圆角）的硬件加速样式。
 * 铺满模式下即使平移焦点也数学保证永不露边。
 */
const STICKER_SPAN_BASE_RPX = {
  "span-3": 138,
  "span-4": 152,
  "span-6": 152,
  "span-6x2": 316,
  "span-12": 152,
  "span-12x2": 320,
};

/**
 * 计算单张叠加贴纸（stickers 数组项）的硬件加速样式，严格保持 1:1 正方形不拉伸变形
 */
export function computeStickerItemStyle(sticker = {}, spanKey = "span-6") {
  const posX = Math.max(0, Math.min(100, Number(sticker?.x ?? 12)));
  const posY = Math.max(0, Math.min(100, Number(sticker?.y ?? 14)));
  const sizePct = Math.max(20, Math.min(96, Number(sticker?.scale ?? 48)));
  const rad = Number(sticker?.radius ?? 0);
  const opacity = Math.max(0.15, Math.min(1, Number(sticker?.opacity ?? 100) / 100));
  const borderRadius = rad >= 500 ? "9999rpx" : `${Math.max(0, rad)}rpx`;
  const baseSideRpx = STICKER_SPAN_BASE_RPX[spanKey] || 152;
  const boxRpx = Math.max(36, Math.round((baseSideRpx * sizePct) / 100));
  return {
    style: {
      left: `${posX}%`,
      top: `${posY}%`,
      width: `${boxRpx}rpx`,
      height: `${boxRpx}rpx`,
      transform: `translate(-${posX}%, -${posY}%)`,
      borderRadius,
      opacity: String(opacity),
    },
    isCircle: rad >= 500,
  };
}

export function computeCardImageStyles(card = {}) {
  const fit = card?.bgFit === "sticker" || String(card?.bgFit || "").startsWith("sticker") ? "sticker" : "cover";
  const opacity = Math.max(0.15, Math.min(1, Number(card?.bgImageOpacity ?? 100) / 100));
  const posX = Math.max(0, Math.min(100, Number(card?.bgPosX ?? (fit === "sticker" ? 86 : 50))));
  const posY = Math.max(0, Math.min(100, Number(card?.bgPosY ?? (fit === "sticker" ? 86 : 50))));

  if (fit === "sticker") {
    const sizePct = Math.max(20, Math.min(96, Number(card?.bgScale ?? 52)));
    const rad = Number(card?.bgRadius ?? 20);
    const borderRadius = rad >= 500 ? "9999rpx" : `${Math.max(0, rad)}rpx`;
    // 按卡片实际短边算出严格 1:1 正方形 rpx，避免宽卡中百分比拉伸导致贴纸偏到中间或正圆变椭圆
    const baseSideRpx = STICKER_SPAN_BASE_RPX[card?.span] || 152;
    const boxRpx = Math.max(36, Math.round((baseSideRpx * sizePct) / 100));
    return {
      mode: "sticker",
      style: {
        left: `${posX}%`,
        top: `${posY}%`,
        width: `${boxRpx}rpx`,
        height: `${boxRpx}rpx`,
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
  const style = {
    opacity: String(opacity),
  };
  if (tx !== 0 || ty !== 0 || scaleStr !== 1) {
    style.transform = `translate(${tx}%, ${ty}%) scale(${scaleStr})`;
  }
  return {
    mode: "cover",
    style,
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
  const mode = normalizeTextBgModeValue(
    card?.textBgMode,
    card?.type === "poster" ? "pill" : "none"
  );
  if (mode === "none") return {};
  const rawPct = Math.max(0, Math.min(100, Number(card?.textBgOpacity ?? 84)));
  const ratio = rawPct / 100;
  const baseHex = card?.textBgColor || (isDarkTheme ? "#0F172A" : "#FFFFFF");
  if (mode === "pill") {
    const pillBlurPx = Number((ratio * 4).toFixed(1));
    const pillBlur = pillBlurPx > 0.2 ? `blur(${pillBlurPx}px)` : "none";
    return {
      background: hexToRgba(baseHex, ratio),
      borderRadius: "999rpx",
      padding: "10rpx 20rpx",
      backdropFilter: pillBlur,
      WebkitBackdropFilter: pillBlur,
    };
  }
  // 柔光毛玻璃：底色透明度与高斯模糊度同步随滑块线性缩放，低透明度时清透不糊图
  const frostedAlpha = Number((ratio * 0.52).toFixed(2));
  const blurPx = Number((ratio * 6).toFixed(1));
  const blurVal = blurPx > 0.2 ? `blur(${blurPx}px)` : "none";
  const borderAlpha = Number((ratio * 0.36).toFixed(2));
  return {
    background: hexToRgba(baseHex, frostedAlpha),
    borderRadius: "20rpx",
    padding: "12rpx 16rpx",
    backdropFilter: blurVal,
    WebkitBackdropFilter: blurVal,
    border: borderAlpha > 0.03 ? `1rpx solid rgba(255, 255, 255, ${borderAlpha})` : "none",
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
  const ds = raw.daySummary || {};
  const budgetBase = normalizeBudgetBucket(raw.budget);
  const budget = budgetBase
    ? {
        ...budgetBase,
        personalBudget: normalizeBudgetBucket(raw.budget?.personalBudget),
      }
    : null;
  const rawBookBudgets = Array.isArray(raw.bookBudgets) ? raw.bookBudgets : [];
  let bookBudgets = rawBookBudgets
    .filter((item) => item && typeof item === "object")
    .map((item) => {
      const bBase = normalizeBudgetBucket(item.budget);
      const bms = item.monthSummary || null;
      return {
        bookId: item.bookId ?? null,
        bookName: String(item.bookName || (item.personal ? "个人账本" : "共享账本")),
        personal: Boolean(item.personal),
        memberCount: Number(item.memberCount || (item.personal ? 1 : 2)),
        budget: bBase
          ? {
              ...bBase,
              personalBudget: normalizeBudgetBucket(item.budget?.personalBudget),
            }
          : null,
        monthSummary: bms
          ? {
              expense: Number(bms.expense ?? 0) || 0,
              income: Number(bms.income ?? 0) || 0,
              balance: Number(bms.balance ?? 0) || 0,
              entryCount: Number(bms.entryCount ?? 0) || 0,
              avgDailyExpense: Number(bms.avgDailyExpense ?? 0) || 0,
            }
          : null,
      };
    });
  if (!bookBudgets.length && (raw.bookId != null || budget)) {
    bookBudgets = [
      {
        bookId: raw.bookId ?? null,
        bookName: String(raw.bookName || (raw.personal !== false ? "个人账本" : "共享账本")),
        personal: raw.personal !== false,
        memberCount: Number(raw.memberCount || (raw.personal !== false ? 1 : 2)),
        budget,
        monthSummary: {
          expense: Number(ms.expense ?? raw.monthExpense ?? 0) || 0,
          income: Number(ms.income ?? raw.monthIncome ?? 0) || 0,
          balance: Number(ms.balance ?? raw.monthBalance ?? 0) || 0,
          entryCount: Number(ms.entryCount ?? raw.monthEntryCount ?? 0) || 0,
          avgDailyExpense: Number(ms.avgDailyExpense ?? raw.monthAvgDailyExpense ?? 0) || 0,
        },
      },
    ];
  }
  const normalizeCatList = (arr) =>
    (Array.isArray(arr) ? arr : [])
      .filter((c) => c && typeof c === "object")
      .map((c) => ({
        ...c,
        dayAmount: Number(c.dayAmount ?? 0) || 0,
        weekAmount: Number(c.weekAmount ?? 0) || 0,
        monthAmount: Number(c.monthAmount ?? 0) || 0,
        yearAmount: Number(c.yearAmount ?? 0) || 0,
        totalAmount: Number(c.totalAmount ?? 0) || 0,
      }));
  const categories = normalizeCatList(
    Array.isArray(raw.categoryAmounts)
      ? raw.categoryAmounts
      : (Array.isArray(raw.categories) ? raw.categories : [])
  );
  const rawMembers = Array.isArray(raw.memberBreakdowns) ? raw.memberBreakdowns : [];
  const memberBreakdowns = rawMembers
    .filter((m) => m && typeof m === "object" && m.accountId != null)
    .map((m) => {
      const mms = m.monthSummary || {};
      const mys = m.yearSummary || {};
      const mws = m.weekSummary || {};
      const mds = m.daySummary || {};
      const mCats = normalizeCatList(m.categoryAmounts ?? m.categories);
      return {
        accountId: m.accountId,
        displayName: String(m.displayName || "成员").trim() || "成员",
        currentUser: Boolean(m.currentUser),
        monthExpense: Number(mms.expense ?? m.monthExpense ?? 0) || 0,
        monthIncome: Number(mms.income ?? m.monthIncome ?? 0) || 0,
        monthBalance: Number(mms.balance ?? (Number(mms.income ?? 0) - Number(mms.expense ?? 0))) || 0,
        monthEntryCount: Number(mms.entryCount ?? m.monthEntryCount ?? 0) || 0,
        monthAvgDailyExpense: Number(mms.avgDailyExpense ?? m.monthAvgDailyExpense ?? 0) || 0,
        yearExpense: Number(mys.expense ?? m.yearExpense ?? 0) || 0,
        yearIncome: Number(mys.income ?? m.yearIncome ?? 0) || 0,
        yearBalance: Number(mys.balance ?? (Number(mys.income ?? 0) - Number(mys.expense ?? 0))) || 0,
        yearEntryCount: Number(mys.entryCount ?? m.yearEntryCount ?? 0) || 0,
        yearAvgDailyExpense: Number(mys.avgDailyExpense ?? m.yearAvgDailyExpense ?? 0) || 0,
        weekExpense: Number(mws.expense ?? m.weekExpense ?? 0) || 0,
        weekIncome: Number(mws.income ?? m.weekIncome ?? 0) || 0,
        weekBalance: Number(mws.balance ?? (Number(mws.income ?? 0) - Number(mws.expense ?? 0))) || 0,
        weekEntryCount: Number(mws.entryCount ?? m.weekEntryCount ?? 0) || 0,
        weekAvgDailyExpense: Number(mws.avgDailyExpense ?? m.weekAvgDailyExpense ?? 0) || 0,
        dayExpense: Number(mds.expense ?? m.dayExpense ?? 0) || 0,
        dayIncome: Number(mds.income ?? m.dayIncome ?? 0) || 0,
        dayBalance: Number(mds.balance ?? (Number(mds.income ?? 0) - Number(mds.expense ?? 0))) || 0,
        dayEntryCount: Number(mds.entryCount ?? m.dayEntryCount ?? 0) || 0,
        categories: mCats,
        categoryAmounts: mCats,
      };
    });
  const wallets = Array.isArray(raw.wallets) ? raw.wallets : [];
  const calculators = Array.isArray(raw.calculators) ? raw.calculators : [];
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
    yearBalance: Number(ys.balance ?? (Number(ys.income ?? 0) - Number(ys.expense ?? 0))) || 0,
    yearEntryCount: Number(ys.entryCount ?? 0) || 0,
    yearAvgDailyExpense: Number(ys.avgDailyExpense ?? 0) || 0,
    weekExpense: Number(ws.expense ?? raw.weekExpense ?? 0) || 0,
    weekIncome: Number(ws.income ?? raw.weekIncome ?? 0) || 0,
    weekBalance: Number(ws.balance ?? (Number(ws.income ?? 0) - Number(ws.expense ?? 0))) || 0,
    weekEntryCount: Number(ws.entryCount ?? 0) || 0,
    weekAvgDailyExpense: Number(ws.avgDailyExpense ?? 0) || 0,
    dayExpense: Number(ds.expense ?? raw.dayExpense ?? 0) || 0,
    dayIncome: Number(ds.income ?? raw.dayIncome ?? 0) || 0,
    dayBalance: Number(ds.balance ?? (Number(ds.income ?? 0) - Number(ds.expense ?? 0))) || 0,
    dayEntryCount: Number(ds.entryCount ?? 0) || 0,
    ledgerEntryCount: Number(raw.ledgerEntryCount ?? 0) || 0,
    ledgerDaysCount: Number(raw.ledgerDaysCount ?? 0) || 0,
    streakDays: Number(raw.streakDays ?? 0) || 0,
    todayNoSpendCheckedIn: Boolean(raw.todayNoSpendCheckedIn),
    todayNoSpendReasonTag: String(raw.todayNoSpendReasonTag || ""),
    monthNoSpendDays: Number(raw.monthNoSpendDays ?? 0) || 0,
    walletTotalBalance: Number(raw.walletTotalBalance ?? 0) || 0,
    budget,
    bookBudgets,
    categories,
    categoryAmounts: categories,
    memberBreakdowns,
    wallets,
    calculators,
    recentEntries,
    quickTemplates,
  };
}

/**
 * 解析卡片的成员统计视角（仅共享账本生效；若目标成员不在当前账本内则优雅回退整本数据）。
 * memberId 支持 "" / "all"（全部成员）、"mine"（只看当前登录人）、"<accountId>"（指定成员）。
 */
export function resolveOverviewMemberScope(overview = null, rawMemberId = "") {
  const ov = overview || {};
  const id = String(rawMemberId ?? "").trim();
  const list = Array.isArray(ov.memberBreakdowns) ? ov.memberBreakdowns : [];
  if (!id || id === "all" || ov.personal === true || !list.length) {
    return {
      scoped: false,
      memberId: "",
      accountId: null,
      displayName: "",
      shortName: "",
      isMine: false,
      source: ov,
    };
  }
  const matched = id === "mine"
    ? list.find((m) => m.currentUser)
    : list.find((m) => String(m.accountId) === id);
  if (!matched) {
    return {
      scoped: false,
      memberId: "",
      accountId: null,
      displayName: "",
      shortName: "",
      isMine: false,
      source: ov,
    };
  }
  const displayName = String(matched.displayName || "成员").trim() || "成员";
  const shortName = matched.currentUser ? "我" : (displayName.length > 4 ? displayName.slice(0, 4) : displayName);
  return {
    scoped: true,
    memberId: matched.currentUser ? "mine" : String(matched.accountId),
    accountId: matched.accountId,
    displayName,
    shortName,
    isMine: Boolean(matched.currentUser),
    source: matched,
  };
}

function roundMoney2(n) {
  return Math.round((Number(n) || 0) * 100) / 100;
}

function roundPercent1(n) {
  return Math.round((Number(n) || 0) * 10) / 10;
}

function resolveMonthRemainingDays(year, month, nowInput = null) {
  const now = nowInput instanceof Date ? nowInput : new Date();
  const y = Number(year) || now.getFullYear();
  const m = Number(month) || (now.getMonth() + 1);
  const daysInMonth = new Date(y, m, 0).getDate() || 30;
  const curY = now.getFullYear();
  const curM = now.getMonth() + 1;
  if (y === curY && m === curM) {
    return Math.max(1, daysInMonth - now.getDate() + 1);
  }
  if (y > curY || (y === curY && m > curM)) {
    return daysInMonth;
  }
  return 1;
}

function resolveBudgetStatus(limit, pct) {
  if (!(limit > 0)) return "NONE";
  if (pct > 100) return "EXCEEDED";
  if (pct >= 80) return "WARNING";
  return "NORMAL";
}

/**
 * 汇总多本账本的月度预算（同时输出「整本合计」与「我的实担合计」双维度）
 */
export function aggregateBudgetItems(items = [], year = null, month = null, nowInput = null) {
  const list = Array.isArray(items) ? items : [];
  const remainingDays = resolveMonthRemainingDays(year, month, nowInput);

  let bookLimit = 0;
  let bookUsed = 0;
  let bookAvgDaily = 0;
  let bookConfiguredCount = 0;

  let myLimit = 0;
  let myUsed = 0;
  let myAvgDaily = 0;
  let myConfiguredCount = 0;

  for (const item of list) {
    const b = item?.budget;
    if (!b) continue;
    const lim = Math.max(0, Number(b.monthlyBudget || 0));
    const used = Math.max(0, Number(b.used ?? b.usedAmount ?? 0));
    const avg = Math.max(0, Number(b.avgDailyUsed || 0));
    if (lim > 0) {
      bookLimit += lim;
      bookConfiguredCount++;
    }
    bookUsed += used;
    bookAvgDaily += avg;

    if (item.personal) {
      if (lim > 0) {
        myLimit += lim;
        myConfiguredCount++;
      }
      myUsed += used;
      myAvgDaily += avg;
    } else {
      const pb = b.personalBudget;
      const pLim = Math.max(0, Number(pb?.monthlyBudget || 0));
      const pUsed = Math.max(0, Number(pb?.used ?? pb?.usedAmount ?? 0));
      const pAvg = Math.max(0, Number(pb?.avgDailyUsed || 0));
      if (pLim > 0) {
        myLimit += pLim;
        myConfiguredCount++;
      }
      myUsed += pUsed;
      myAvgDaily += pAvg;
    }
  }

  bookLimit = roundMoney2(bookLimit);
  bookUsed = roundMoney2(bookUsed);
  bookAvgDaily = roundMoney2(bookAvgDaily);
  const bookRemaining = bookLimit > 0 ? roundMoney2(bookLimit - bookUsed) : 0;
  const bookPct = bookLimit > 0 ? roundPercent1((bookUsed * 100) / bookLimit) : 0;
  const bookDaily = bookRemaining > 0 ? roundMoney2(bookRemaining / remainingDays) : 0;

  myLimit = roundMoney2(myLimit);
  myUsed = roundMoney2(myUsed);
  myAvgDaily = roundMoney2(myAvgDaily);
  const myRemaining = myLimit > 0 ? roundMoney2(myLimit - myUsed) : 0;
  const myPct = myLimit > 0 ? roundPercent1((myUsed * 100) / myLimit) : 0;
  const myDaily = myRemaining > 0 ? roundMoney2(myRemaining / remainingDays) : 0;

  return {
    monthlyBudget: bookLimit,
    used: bookUsed,
    usedAmount: bookUsed,
    remaining: bookRemaining,
    remainingAmount: bookRemaining,
    usedPercent: bookPct,
    dailyAvailable: bookDaily,
    dailyRemaining: bookDaily,
    avgDailyUsed: bookAvgDaily,
    status: resolveBudgetStatus(bookLimit, bookPct),
    bookCount: list.length,
    configuredCount: bookConfiguredCount,
    personalBudget: {
      monthlyBudget: myLimit,
      used: myUsed,
      usedAmount: myUsed,
      remaining: myRemaining,
      remainingAmount: myRemaining,
      usedPercent: myPct,
      dailyAvailable: myDaily,
      dailyRemaining: myDaily,
      avgDailyUsed: myAvgDaily,
      status: resolveBudgetStatus(myLimit, myPct),
      configuredCount: myConfiguredCount,
    },
  };
}

/**
 * 根据预算卡配置（所有账本 / 仅个人账本 / 共享账本 / 指定账本）构建可左右滑动的预算卡片页列表
 */
export function buildBudgetSlides(overview = null, cardCfg = {}, nowInput = null) {
  const rawItems = Array.isArray(overview?.bookBudgets) && overview.bookBudgets.length
    ? overview.bookBudgets
    : (overview && (overview.bookId != null || overview.budget)
        ? [
            {
              bookId: overview.bookId ?? null,
              bookName: overview.bookName || (overview.personal !== false ? "个人账本" : "共享账本"),
              personal: overview.personal !== false,
              memberCount: Number(overview.memberCount || (overview.personal !== false ? 1 : 2)),
              budget: overview.budget || null,
            },
          ]
        : []);

  const toBookSlide = (item) => {
    const isPersonal = Boolean(item.personal);
    const name = String(item.bookName || (isPersonal ? "个人账本" : "共享账本"));
    return {
      key: `book:${item.bookId ?? "default"}`,
      kind: "book",
      bookId: item.bookId ?? null,
      bookName: name,
      personal: isPersonal,
      memberCount: Number(item.memberCount || (isPersonal ? 1 : 2)),
      badgeText: isPersonal ? name : `${name} · 共享账本`,
      shortTitle: name,
      typeLabel: isPersonal ? "个人" : "共享",
      canToggleScope: !isPersonal,
      budget: item.budget || null,
    };
  };

  const filter = String(cardCfg?.bookFilter || "all");
  if (!rawItems.length) return [];

  // 若用户显式勾选了具体的预算页列表（如 ["book:1", "book:2"] 或 ["book:1"]），严格按勾选数量与顺序生成
  const explicitSlides = Array.isArray(cardCfg?.budgetSlides)
    ? cardCfg.budgetSlides.map((s) => String(s || "").trim()).filter(Boolean)
    : [];
  if (explicitSlides.length) {
    const out = [];
    const seen = new Set();
    for (const key of explicitSlides) {
      if (seen.has(key)) continue;
      seen.add(key);
      if (key === "all") {
        const allBudget = aggregateBudgetItems(rawItems, overview?.year, overview?.month, nowInput);
        out.push({
          key: "all",
          kind: "all",
          bookId: null,
          bookName: "所有账本",
          personal: false,
          memberCount: rawItems.length,
          badgeText: `所有账本 · 共${rawItems.length}本`,
          shortTitle: `所有账本(${rawItems.length}本)`,
          typeLabel: "全部汇总",
          canToggleScope: true,
          budget: allBudget,
        });
      } else if (key.startsWith("book:")) {
        const idStr = key.slice(5);
        const found = rawItems.find((i) => String(i.bookId) === idStr);
        if (found) out.push(toBookSlide(found));
      }
    }
    if (out.length) return out;
  }

  if (filter === "personal") {
    const found = rawItems.find((i) => i.personal) || rawItems[0];
    return found ? [toBookSlide(found)] : [];
  }

  if (filter === "shared") {
    const sharedItems = rawItems.filter((i) => !i.personal);
    if (!sharedItems.length) {
      return [
        {
          key: "empty:shared",
          kind: "empty_shared",
          bookId: null,
          bookName: "共享账本",
          personal: false,
          memberCount: 0,
          badgeText: "共享账本 · 暂未加入",
          shortTitle: "暂无共享账本",
          typeLabel: "共享",
          canToggleScope: false,
          budget: null,
        },
      ];
    }
    if (sharedItems.length === 1) {
      return [toBookSlide(sharedItems[0])];
    }
    const agg = aggregateBudgetItems(sharedItems, overview?.year, overview?.month, nowInput);
    return [
      {
        key: "shared_all",
        kind: "all_shared",
        bookId: null,
        bookName: "全部共享账本",
        personal: false,
        memberCount: sharedItems.length,
        badgeText: `全部共享账本 · 共${sharedItems.length}本`,
        shortTitle: `全部共享(${sharedItems.length}本)`,
        typeLabel: "共享汇总",
        canToggleScope: true,
        budget: agg,
      },
      ...sharedItems.map(toBookSlide),
    ];
  }

  if (filter.startsWith("book:")) {
    const targetId = filter.slice(5);
    const found = rawItems.find((i) => String(i.bookId) === targetId)
      || rawItems.find((i) => String(i.bookId) === String(overview?.bookId))
      || rawItems[0];
    return found ? [toBookSlide(found)] : [];
  }

  // 默认 "all"：单账本直接显示单本；多账本展示「所有账本汇总 + 各单本」，支持左右滑动切换
  if (rawItems.length <= 1) {
    return rawItems.map(toBookSlide);
  }
  const allBudget = aggregateBudgetItems(rawItems, overview?.year, overview?.month, nowInput);
  return [
    {
      key: "all",
      kind: "all",
      bookId: null,
      bookName: "所有账本",
      personal: false,
      memberCount: rawItems.length,
      badgeText: `所有账本 · 共${rawItems.length}本`,
      shortTitle: `所有账本(${rawItems.length}本)`,
      typeLabel: "全部汇总",
      canToggleScope: true,
      budget: allBudget,
    },
    ...rawItems.map(toBookSlide),
  ];
}

/**
 * 解析单页预算滑块的展示指标
 */
export function resolveBudgetSlideMetrics(slide = null, preferredScope = "book") {
  const effectiveScope = slide?.canToggleScope && preferredScope === "mine" ? "mine" : "book";
  const b = slide?.budget;
  if (!b) {
    return {
      configured: false,
      limit: 0,
      used: 0,
      remaining: 0,
      usedPercent: 0,
      exceeded: false,
      avgDailyUsed: 0,
      dailyRemaining: 0,
      status: "UNSET",
      effectiveScope,
    };
  }
  const bucket = effectiveScope === "mine" ? b.personalBudget : b;
  const limit = Number(bucket?.monthlyBudget || 0);
  const used = Number(bucket?.used ?? bucket?.usedAmount ?? 0);
  const remaining = Number(bucket?.remaining ?? bucket?.remainingAmount ?? (limit - used));
  return {
    configured: limit > 0,
    limit,
    used,
    remaining,
    usedPercent: Number(bucket?.usedPercent || 0),
    exceeded: bucket?.status === "EXCEEDED" || (limit > 0 && remaining < 0),
    avgDailyUsed: Number(bucket?.avgDailyUsed || 0),
    dailyRemaining: Number(bucket?.dailyAvailable ?? bucket?.dailyRemaining ?? 0),
    status: bucket?.status || (limit > 0 ? "NORMAL" : "UNSET"),
    effectiveScope,
  };
}

const PERIOD_META_MAP = {
  year: { key: "year", label: "本年", short: "年" },
  month: { key: "month", label: "本月", short: "月" },
  week: { key: "week", label: "本周", short: "周" },
  day: { key: "day", label: "今日", short: "日" },
};

export const PERIOD_DISPLAY_MODE_OPTIONS = [
  { key: "both", label: "收支都看" },
  { key: "expense", label: "仅看支出" },
  { key: "income", label: "仅看收入" },
];

export function normalizePeriodDisplayMode(raw) {
  const val = String(raw || "").trim().toLowerCase();
  if (val === "expense" || val === "income") return val;
  return "both";
}

const RECENT_FILTER_LABEL_MAP = {
  all: "全部收支",
  expense: "仅看支出",
  mine: "仅本人",
};

/**
 * 统一多页叠放滑块解析器：适用于全部 9 种首页卡片。
 * 规则：返回数组长度 <= 1 时为静态单卡（不支持滑动）；>= 2 时自动开启手指左右滑动切换，每页拥有唯一 key 支持独立样式与背景图。
 */
export function buildCardSlides(card = null, overview = null, nowInput = null) {
  if (!card || !card.type) return [];
  const cfg = card.cfg || {};
  const ov = overview || {};

  // ① 圆环月度预算卡
  if (card.type === "budget") {
    return buildBudgetSlides(ov, cfg, nowInput);
  }

  // ② 周期收支卡（年 / 月 / 周 / 日自由组合，支持收支都看 / 仅支出 / 仅收入，共享账本支持按单成员查看）
  if (card.type === "period") {
    const memberScope = resolveOverviewMemberScope(ov, cfg.memberId);
    const src = memberScope.source;
    const displayMode = normalizePeriodDisplayMode(cfg.displayMode);
    const modeSuffix = displayMode === "expense" ? "支出" : displayMode === "income" ? "收入" : "";
    const rawList = Array.isArray(cfg.periods) && cfg.periods.length
      ? cfg.periods
      : [cfg.period || "year"];
    const seen = new Set();
    const valid = [];
    for (const p of rawList) {
      if (PERIOD_META_MAP[p] && !seen.has(p)) {
        seen.add(p);
        valid.push(p);
      }
    }
    const keys = valid.length ? valid : ["year"];
    return keys.map((p) => {
      const meta = PERIOD_META_MAP[p];
      let income = 0;
      let expense = 0;
      if (p === "day") {
        income = Number(src.dayIncome || 0);
        expense = Number(src.dayExpense || 0);
      } else if (p === "week") {
        income = Number(src.weekIncome || 0);
        expense = Number(src.weekExpense || 0);
      } else if (p === "month") {
        income = Number(src.monthIncome || 0);
        expense = Number(src.monthExpense || 0);
      } else {
        income = Number(src.yearIncome || 0);
        expense = Number(src.yearExpense || 0);
      }
      return {
        key: `period:${p}`,
        period: p,
        label: modeSuffix ? `${meta.label}${modeSuffix}` : meta.label,
        shortTitle: meta.label,
        memberName: memberScope.scoped ? memberScope.shortName : "",
        displayMode,
        showIncome: displayMode !== "expense",
        showExpense: displayMode !== "income",
        income,
        expense,
      };
    });
  }

  // ③ 收支核心卡（支持按账本或多周期叠放滑动，共享账本支持按单成员查看）
  if (card.type === "summary") {
    const memberScope = resolveOverviewMemberScope(ov, cfg.memberId);
    const src = memberScope.source;
    const memberSuffix = memberScope.scoped ? ` · ${memberScope.shortName}` : "";
    const rawKeys = Array.isArray(cfg.summarySlides) && cfg.summarySlides.length
      ? cfg.summarySlides
      : ["current"];
    const booksList = Array.isArray(ov.bookBudgets) ? ov.bookBudgets : [];
    const curMonth = Number(ov.month || (new Date().getMonth() + 1));
    const seen = new Set();
    const slides = [];
    for (const rawKey of rawKeys) {
      const k = String(rawKey || "").trim();
      if (!k || seen.has(k)) continue;
      seen.add(k);
      if (k === "current") {
        slides.push({
          key: "current",
          shortTitle: `${curMonth}月`,
          badgeText: `${ov.bookName || (ov.personal !== false ? "个人账本" : "共享账本")}${memberSuffix}`,
          kickerPrefix: `${curMonth}月${memberSuffix}`,
          memberName: memberScope.scoped ? memberScope.shortName : "",
          expense: Number(src.monthExpense || 0),
          income: Number(src.monthIncome || 0),
          balance: Number(src.monthBalance || 0),
          count: Number(src.monthEntryCount || 0),
          avgDaily: Number(src.monthAvgDailyExpense || 0),
        });
      } else if (k === "all") {
        const exp = roundMoney2(booksList.reduce((acc, b) => acc + Number(b.monthSummary?.expense || 0), 0));
        const inc = roundMoney2(booksList.reduce((acc, b) => acc + Number(b.monthSummary?.income || 0), 0));
        const cnt = booksList.reduce((acc, b) => acc + Number(b.monthSummary?.entryCount || 0), 0);
        const avg = roundMoney2(booksList.reduce((acc, b) => acc + Number(b.monthSummary?.avgDailyExpense || 0), 0));
        slides.push({
          key: "all",
          shortTitle: "所有账本",
          badgeText: `所有账本 · 共${Math.max(1, booksList.length)}本`,
          kickerPrefix: `${curMonth}月 · 全部账本`,
          expense: booksList.length ? exp : Number(ov.monthExpense || 0),
          income: booksList.length ? inc : Number(ov.monthIncome || 0),
          balance: booksList.length ? roundMoney2(inc - exp) : Number(ov.monthBalance || 0),
          count: booksList.length ? cnt : Number(ov.monthEntryCount || 0),
          avgDaily: booksList.length ? avg : Number(ov.monthAvgDailyExpense || 0),
        });
      } else if (k.startsWith("book:")) {
        const idStr = k.slice(5);
        const found = booksList.find((b) => String(b.bookId) === idStr);
        if (found) {
          const isCurBook = ov.bookId != null && String(found.bookId) === String(ov.bookId);
          const useMember = isCurBook && memberScope.scoped;
          const ms = found.monthSummary || {};
          slides.push({
            key: k,
            bookId: found.bookId,
            shortTitle: found.bookName,
            badgeText: useMember
              ? `${found.bookName}${memberSuffix}`
              : (found.personal ? found.bookName : `${found.bookName} · 共享`),
            kickerPrefix: useMember ? `${curMonth}月 · ${found.bookName}${memberSuffix}` : `${curMonth}月 · ${found.bookName}`,
            memberName: useMember ? memberScope.shortName : "",
            expense: useMember ? Number(src.monthExpense || 0) : Number(ms.expense || 0),
            income: useMember ? Number(src.monthIncome || 0) : Number(ms.income || 0),
            balance: useMember
              ? Number(src.monthBalance || 0)
              : Number(ms.balance ?? (Number(ms.income || 0) - Number(ms.expense || 0))),
            count: useMember ? Number(src.monthEntryCount || 0) : Number(ms.entryCount || 0),
            avgDaily: useMember ? Number(src.monthAvgDailyExpense || 0) : Number(ms.avgDailyExpense || 0),
          });
        }
      } else if (k === "period:year" || k === "period:week" || k === "period:day") {
        const p = k.slice(7);
        const meta = PERIOD_META_MAP[p];
        const expense = p === "year" ? Number(src.yearExpense || 0) : (p === "week" ? Number(src.weekExpense || 0) : Number(src.dayExpense || 0));
        const income = p === "year" ? Number(src.yearIncome || 0) : (p === "week" ? Number(src.weekIncome || 0) : Number(src.dayIncome || 0));
        const balance = p === "year" ? Number(src.yearBalance ?? (income - expense)) : (p === "week" ? Number(src.weekBalance ?? (income - expense)) : Number(src.dayBalance ?? (income - expense)));
        const count = p === "year" ? Number(src.yearEntryCount || 0) : (p === "week" ? Number(src.weekEntryCount || 0) : Number(src.dayEntryCount || 0));
        const avgDaily = p === "year" ? Number(src.yearAvgDailyExpense || 0) : (p === "week" ? Number(src.weekAvgDailyExpense || 0) : expense);
        slides.push({
          key: k,
          shortTitle: meta.label,
          badgeText: `${ov.bookName || "当前账本"} · ${meta.label}${memberSuffix}`,
          kickerPrefix: `${meta.label}${memberSuffix}`,
          memberName: memberScope.scoped ? memberScope.shortName : "",
          expense,
          income,
          balance,
          count,
          avgDaily,
        });
      }
    }
    if (slides.length) return slides;
    return [
      {
        key: "current",
        shortTitle: `${curMonth}月`,
        badgeText: `${ov.bookName || "当前账本"}${memberSuffix}`,
        kickerPrefix: `${curMonth}月${memberSuffix}`,
        memberName: memberScope.scoped ? memberScope.shortName : "",
        expense: Number(src.monthExpense || 0),
        income: Number(src.monthIncome || 0),
        balance: Number(src.monthBalance || 0),
        count: Number(src.monthEntryCount || 0),
        avgDaily: Number(src.monthAvgDailyExpense || 0),
      },
    ];
  }

  // ④ 攒钱荷包卡（自由勾选全部汇总或单个/多个荷包）
  if (card.type === "wallet") {
    const wallets = Array.isArray(ov.wallets) ? ov.wallets : [];
    const rawIds = Array.isArray(cfg.walletIds) && cfg.walletIds.length
      ? cfg.walletIds.map((x) => String(x))
      : [String(cfg.walletId || "ALL")];
    const seen = new Set();
    const slides = [];
    for (const idStr of rawIds) {
      if (!idStr || seen.has(idStr)) continue;
      seen.add(idStr);
      if (idStr === "ALL") {
        const total = wallets.length
          ? wallets.reduce((acc, w) => acc + Number(w.balance || 0), 0)
          : Number(ov.walletTotalBalance || 0);
        slides.push({
          key: "wallet:ALL",
          walletId: null,
          title: "攒钱荷包",
          shortTitle: "全部荷包",
          sub: wallets.length ? `${wallets.length}个荷包` : "待创建",
          balance: total,
          hasTarget: false,
          pct: 0,
        });
      } else {
        const found = wallets.find((w) => String(w.id) === idStr);
        if (found) {
          const target = Number(found.targetAmount || 0);
          const bal = Number(found.balance || 0);
          const pct = target > 0 ? Math.max(0, Math.min(100, Math.round((bal / target) * 100))) : 0;
          slides.push({
            key: `wallet:${found.id}`,
            walletId: found.id,
            title: found.name || "荷包",
            shortTitle: found.name || "荷包",
            sub: target > 0 ? `${pct}%` : "",
            balance: bal,
            hasTarget: target > 0,
            pct,
          });
        }
      }
    }
    if (slides.length) return slides;
    const total = wallets.length
      ? wallets.reduce((acc, w) => acc + Number(w.balance || 0), 0)
      : Number(ov.walletTotalBalance || 0);
    return [
      {
        key: "wallet:ALL",
        walletId: null,
        title: "攒钱荷包",
        shortTitle: "全部荷包",
        sub: wallets.length ? `${wallets.length}个荷包` : "待创建",
        balance: total,
        hasTarget: false,
        pct: 0,
      },
    ];
  }

  // ④-b 心愿单进度卡（自动展示进行中心愿，或勾选指定 1 个 / 多个心愿左右滑动）
  if (card.type === "wish") {
    const allWishes = Array.isArray(ov.wishes) ? ov.wishes.filter(Boolean) : [];
    const selectedIds = Array.isArray(cfg.wishIds)
      ? cfg.wishIds.map((id) => String(id)).filter((id) => id && id !== "AUTO" && id !== "ALL")
      : [];
    const singleId = String(cfg.wishId || "AUTO").trim();
    let picked = [];
    if (selectedIds.length) {
      const seen = new Set();
      for (const idStr of selectedIds) {
        if (seen.has(idStr)) continue;
        seen.add(idStr);
        const found = allWishes.find((w) => String(w.id) === idStr);
        if (found) picked.push(found);
      }
    } else if (singleId && singleId !== "AUTO" && singleId !== "ALL") {
      const found = allWishes.find((w) => String(w.id) === singleId);
      if (found) picked.push(found);
    }
    if (!picked.length) {
      const inProgress = allWishes.filter((w) => !w.achieved);
      picked = (inProgress.length ? inProgress : allWishes).slice(0, 6);
    }
    if (!picked.length) {
      return [
        {
          key: "wish:empty",
          empty: true,
          id: null,
          walletId: null,
          walletName: "",
          title: "许下一个心愿",
          shortTitle: "心愿单",
          note: "点此前往心愿墙创建",
          background: "",
          savedAmount: 0,
          targetAmount: 0,
          remainingAmount: 0,
          progressPercent: 0,
          status: "LOCKED",
          ready: false,
          lit: false,
          achieved: false,
          wishBalance: 0,
          wishSpentAmount: 0,
          categoryId: null,
          categoryName: "",
          depositCount: 0,
        },
      ];
    }
    return picked.map((w) => {
      const achieved = Boolean(w.achieved);
      const rawPct = Number(w.progressPercent || 0);
      const ready = !achieved && (w.status === "READY" || Boolean(w.lit) || (Number.isFinite(rawPct) && rawPct >= 100));
      const pct = achieved || ready
        ? 100
        : (Number.isFinite(rawPct) ? Math.max(0, Math.min(100, Math.round(rawPct))) : 0);
      return {
        key: `wish:${w.id}`,
        empty: false,
        id: w.id,
        walletId: w.walletId ?? null,
        walletName: w.walletName || "",
        title: w.title || "我的心愿",
        shortTitle: w.title || "我的心愿",
        note: w.note || "",
        background: w.background || "",
        savedAmount: Number(w.savedAmount || 0),
        targetAmount: Number(w.targetAmount || 0),
        remainingAmount: Number(w.remainingAmount || 0),
        progressPercent: pct,
        status: w.status || (achieved ? "ACHIEVED" : ready ? "READY" : pct > 0 ? "IN_PROGRESS" : "LOCKED"),
        ready,
        lit: Boolean(w.lit || achieved || ready),
        achieved,
        wishBalance: w.wishBalance != null ? Number(w.wishBalance) : (achieved ? 0 : Number(w.savedAmount || 0)),
        wishSpentAmount: Number(w.wishSpentAmount || 0),
        categoryId: w.categoryId ?? null,
        categoryName: w.categoryName || "",
        depositCount: Number(w.depositCount || 0),
      };
    });
  }

  // ⑤ 近期账单列表（支持 全部 / 仅支出 / 仅本人 多视角滑动）
  if (card.type === "recent") {
    const rawFilters = Array.isArray(cfg.filters) && cfg.filters.length
      ? cfg.filters
      : [cfg.filter || "all"];
    const seen = new Set();
    const keys = [];
    for (const f of rawFilters) {
      if (RECENT_FILTER_LABEL_MAP[f] && !seen.has(f)) {
        seen.add(f);
        keys.push(f);
      }
    }
    const finalKeys = keys.length ? keys : ["all"];
    return finalKeys.map((f) => ({
      key: `recent:${f}`,
      filter: f,
      label: RECENT_FILTER_LABEL_MAP[f],
      shortTitle: RECENT_FILTER_LABEL_MAP[f],
    }));
  }

  // ⑥ 纪念日 / 倒计时（1～5 条自由叠放，支持周/月/年/春节循环）
  if (card.type === "countdown") {
    const rawItems = Array.isArray(cfg.items) && cfg.items.length
      ? cfg.items.slice(0, 5)
      : [{
          id: "main",
          mode: cfg.mode || "countdown",
          repeat: cfg.repeat || "",
          repeatWeekday: cfg.repeatWeekday,
          repeatDay: cfg.repeatDay,
          label: cfg.label || "距离春节",
          targetDate: cfg.targetDate || "2027-02-06",
        }];
    return rawItems.map((item, idx) => {
      const id = String(item?.id || `cd_${idx}`);
      const disp = computeCountdownDisplay(item || {}, ov.ledgerDaysCount || 0, nowInput);
      return {
        key: `cd:${id}`,
        id,
        mode: item?.mode || "countdown",
        repeat: disp.repeat || "none",
        repeatWeekday: item?.repeatWeekday ?? null,
        repeatDay: item?.repeatDay ?? null,
        label: item?.label || disp.sub,
        targetDate: item?.targetDate || "",
        nextDate: disp.nextDate || "",
        cycleLabel: disp.cycleLabel || "",
        shortTitle: disp.sub,
        headline: disp.headline,
        sub: disp.sub,
        days: disp.days,
      };
    });
  }

  // ⑦ 贴纸 / 画报卡（1～5 页变身迷你手账相册）
  if (card.type === "poster") {
    const rawSlides = Array.isArray(cfg.slides) && cfg.slides.length
      ? cfg.slides.slice(0, 5)
      : [{ id: "main", overlayMode: cfg.overlayMode || "slogan", slogan: cfg.slogan || "好好生活，慢慢攒钱", subSlogan: cfg.subSlogan || "" }];
    return rawSlides.map((sl, idx) => {
      const id = String(sl?.id || `p_${idx}`);
      const overlayMode = sl?.overlayMode || "slogan";
      return {
        key: `poster:${id}`,
        id,
        overlayMode,
        slogan: String(sl?.slogan ?? ""),
        subSlogan: String(sl?.subSlogan ?? ""),
        shortTitle: String(sl?.slogan || "").trim().slice(0, 6) || `画报${idx + 1}`,
      };
    });
  }

  // ⑧ 分账计算器卡片（自由勾选 1 个或多个分账方案，空选时自动列出常用方案）
  if (card.type === "calculator") {
    const allCalcs = Array.isArray(ov.calculators) ? ov.calculators : [];
    const selectedIds = Array.isArray(cfg.calculatorIds)
      ? cfg.calculatorIds.map((id) => String(id)).filter(Boolean)
      : [];
    let picked = [];
    if (selectedIds.length) {
      const seen = new Set();
      for (const idStr of selectedIds) {
        if (seen.has(idStr)) continue;
        seen.add(idStr);
        const found = allCalcs.find((c) => String(c.id) === idStr);
        if (found) picked.push(found);
      }
    } else {
      picked = allCalcs.slice(0, 5);
    }
    if (!picked.length) {
      return [
        {
          key: "calc:empty",
          empty: true,
          id: null,
          name: "分账计算器",
          shortTitle: "分账计算",
          avatar: "🧮",
          memberCount: 0,
          feeCount: 0,
          billCount: 0,
          unsettledCount: 0,
          latestBillPeriod: "",
          latestBillTotal: null,
          latestBillUnsettled: false,
        },
      ];
    }
    return picked.map((c) => ({
      key: `calc:${c.id}`,
      empty: false,
      id: c.id,
      name: c.name || "分账方案",
      shortTitle: c.name || "分账方案",
      avatar: c.avatar || "🧮",
      memberCount: Number(c.memberCount || 0),
      feeCount: Number(c.feeCount || 0),
      billCount: Number(c.billCount || 0),
      unsettledCount: Number(c.unsettledCount || 0),
      latestBillPeriod: c.latestBillPeriod || "",
      latestBillTotal: c.latestBillTotal != null ? Number(c.latestBillTotal) : null,
      latestBillUnsettled: Boolean(c.latestBillUnsettled),
    }));
  }

  // ⑨ 单分类收支卡（不横滑，轻点周期标切换）
  return [{ key: "main", shortTitle: cfg.categoryName || "分类" }];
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

/**
 * 判断首页布局是否包含背景图（卡片背景图、子页独立背景图或自定义悬浮按钮图片）
 */
export function hasHomeLayoutBackgroundImages(layout) {
  if (!layout || typeof layout !== "object") return false;
  if (typeof layout.fabImage === "string" && layout.fabImage.trim()) return true;
  const cards = Array.isArray(layout.cards) ? layout.cards : [];
  for (const card of cards) {
    if (!card || typeof card !== "object") continue;
    if (typeof card.bgImage === "string" && card.bgImage.trim()) return true;
    if (Array.isArray(card.stickers) && card.stickers.some((st) => st?.url)) return true;
    const styles = card.slideStyles;
    if (styles && typeof styles === "object") {
      for (const st of Object.values(styles)) {
        if (st && typeof st.bgImage === "string" && st.bgImage.trim()) return true;
        if (st && Array.isArray(st.stickers) && st.stickers.some((x) => x?.url)) return true;
      }
    }
  }
  return false;
}

/**
 * 切回纯净皮肤时清除背景图及精品主题写死的卡片配色，100% 保留原有首页卡片数量、顺序、尺寸与功能配置
 */
export function stripHomeLayoutBackgrounds(layout) {
  const normalized = normalizeHomeLayout(layout);
  const nextCards = (normalized.cards || []).map((card) => {
    const nextSlideStyles = {};
    if (card.slideStyles && typeof card.slideStyles === "object") {
      for (const [k, st] of Object.entries(card.slideStyles)) {
        if (!st || typeof st !== "object") continue;
        const cleaned = { ...st };
        delete cleaned.bgImage;
        delete cleaned.stickers;
        delete cleaned.bgColor;
        delete cleaned.textColor;
        delete cleaned.textBgColor;
        if (Object.keys(cleaned).length) {
          nextSlideStyles[k] = cleaned;
        }
      }
    }
    return {
      ...card,
      bgImage: "",
      stickers: [],
      bgColor: "",
      textColor: "",
      textBgColor: "",
      slideStyles: nextSlideStyles,
    };
  });
  return {
    ...normalized,
    fabImage: "",
    cards: nextCards,
  };
}

export function buildDefaultHomeLayout() {
  return {
    version: 1,
    fabStyle: "circle", // "circle" | "pill" | "hidden"
    fabIcon: "edit", // "edit" | "plus" | "mic"
    fabImage: "", // 自定义卡通小图按钮（OSS / cloud://）
    fabImageFit: "circle", // "circle" 圆形头像 | "sticker" 透明贴纸原形
    cards: buildTemplateCards("daily-warm"),
  };
}

/**
 * 判断双键药丸背景图是否需要出血放大（130%）以裁掉圆形挂件自带的透明留白与白色描边环。
 * - 官方主题的 fab.png / fab_anim.gif 均为四周带 ~10% 透明边距与圆形描边的挂件图；
 * - 用户在「极简圆钮」下上传的透明贴纸（fabImageFit === 'sticker'）切到药丸模式时同理；
 * - 用户在「双键药丸」下新上传的横幅照片（fabImageFit === 'circle' 且非官方 fab 挂件）保持 100% 铺满。
 */
export function shouldBleedPillFabImage(fabImage = "", fabImageFit = "") {
  const raw = String(fabImage || "").trim();
  if (!raw) return false;
  if (fabImageFit === "sticker") return true;
  return /\/official-themes\/[^/]+\/fab[^/?#]*\.(png|gif|webp)(?:[?#]|$)/i.test(raw);
}

export function normalizeHomeLayout(raw) {
  let obj = raw;
  if (typeof raw === "string") {
    try { obj = JSON.parse(raw); } catch (_) { obj = null; }
  }
  if (!obj || typeof obj !== "object") return buildDefaultHomeLayout();
  const fabStyle = ["circle", "pill", "hidden"].includes(obj.fabStyle) ? obj.fabStyle : "circle";
  const fabIcon = ["edit", "plus", "mic"].includes(obj.fabIcon) ? obj.fabIcon : "edit";
  const fabImage = typeof obj.fabImage === "string" ? obj.fabImage.trim().slice(0, 500) : "";
  const fabImageFit = obj.fabImageFit === "sticker" ? "sticker" : "circle";
  const rawCards = Array.isArray(obj.cards) ? obj.cards : [];
  const cards = rawCards.map(normalizeCard).filter(Boolean).slice(0, 24);
  return {
    version: 1,
    fabStyle,
    fabIcon,
    fabImage,
    fabImageFit,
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

export const COUNTDOWN_REPEAT_OPTIONS = [
  { key: "none", label: "不循环" },
  { key: "weekly", label: "每周" },
  { key: "monthly", label: "每月" },
  { key: "yearly", label: "每年" },
  { key: "yearly_cny", label: "每年春节" },
];

export const COUNTDOWN_WEEKDAY_OPTIONS = [
  { key: 1, short: "一", label: "周一" },
  { key: 2, short: "二", label: "周二" },
  { key: 3, short: "三", label: "周三" },
  { key: 4, short: "四", label: "周四" },
  { key: 5, short: "五", label: "周五" },
  { key: 6, short: "六", label: "周六" },
  { key: 7, short: "日", label: "周日" },
];

export const COUNTDOWN_MONTHLY_QUICK_DAYS = [1, 5, 10, 15, 20, 25, 31];

export const COUNTDOWN_QUICK_PRESETS = [
  { key: "payday", icon: "💰", title: "发薪日", label: "发薪日", mode: "countdown", repeat: "monthly", repeatDay: 15 },
  { key: "cny", icon: "🧧", title: "过年", label: "距离过年", mode: "countdown", repeat: "yearly_cny" },
  { key: "anniv", icon: "🎂", title: "纪念日", label: "纪念日", mode: "countdown", repeat: "yearly", targetDate: "2026-05-20" },
  { key: "weekend", icon: "🎈", title: "周末", label: "距离周末", mode: "countdown", repeat: "weekly", repeatWeekday: 6 },
];

// 2024–2040 农历正月初一（春节）公历表，保证「每年春节」倒计时自动滚动不失效
const LUNAR_CNY_DATES = [
  "2024-02-10", "2025-01-29", "2026-02-17", "2027-02-06", "2028-01-26",
  "2029-02-13", "2030-02-03", "2031-01-23", "2032-02-11", "2033-01-31",
  "2034-02-19", "2035-02-08", "2036-01-28", "2037-02-15", "2038-02-04",
  "2039-01-24", "2040-02-12",
];

function formatUtcIso(utcMs) {
  const d = new Date(utcMs);
  const y = d.getUTCFullYear();
  const m = String(d.getUTCMonth() + 1).padStart(2, "0");
  const day = String(d.getUTCDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

function clampedMonthDateUtc(year, month1To12, day) {
  const maxDay = new Date(Date.UTC(year, month1To12, 0)).getUTCDate();
  const safeDay = Math.max(1, Math.min(maxDay, Number(day) || 1));
  return Date.UTC(year, month1To12 - 1, safeDay);
}

function parseIsoYmd(raw) {
  const parts = String(raw || "").split("-").map((n) => Number(n));
  if (parts.length !== 3 || parts.some((n) => !Number.isFinite(n))) return null;
  const [y, m, d] = parts;
  if (y < 1900 || y > 2200 || m < 1 || m > 12 || d < 1 || d > 31) return null;
  return { y, m, d };
}

/**
 * 归一化纪念日/倒计时条目的主模式与循环周期（兼容旧版 annual / anniversary / ledger_days）。
 */
export function resolveCountdownModeAndRepeat(cfg = {}) {
  const rawMode = String(cfg?.mode || "countdown").trim();
  const rawRepeat = String(cfg?.repeat || "").trim();

  if (rawMode === "streak" || rawMode === "ledger_days") {
    return { baseMode: "streak", repeat: "none" };
  }
  if (rawMode === "countup" || rawMode === "anniversary") {
    return { baseMode: "countup", repeat: "none" };
  }
  if (rawMode === "weekly" || rawRepeat === "weekly") {
    return { baseMode: "countdown", repeat: "weekly" };
  }
  if (rawMode === "monthly" || rawRepeat === "monthly") {
    return { baseMode: "countdown", repeat: "monthly" };
  }
  if (rawMode === "yearly_cny" || rawRepeat === "yearly_cny") {
    return { baseMode: "countdown", repeat: "yearly_cny" };
  }
  if (rawMode === "annual" || rawMode === "yearly" || rawRepeat === "yearly") {
    return { baseMode: "countdown", repeat: "yearly" };
  }
  return { baseMode: "countdown", repeat: "none" };
}

/**
 * 计算纪念日/倒计时/打卡天数卡片文案（支持不循环、每周、每月、每年公历及每年春节循环）
 */
export function computeCountdownDisplay(cfg = {}, ledgerDaysCount = 0, nowInput = null) {
  const { baseMode, repeat } = resolveCountdownModeAndRepeat(cfg);
  const label = String(cfg.label || "").trim() || (baseMode === "streak" ? "坚持记账" : "重要日子");
  if (baseMode === "streak") {
    const days = Math.max(0, Number(ledgerDaysCount || 0));
    return { headline: `${days}天`, sub: label, days, repeat: "none", nextDate: "", cycleLabel: "" };
  }

  const now = nowInput instanceof Date ? nowInput : new Date();
  const nowYear = now.getFullYear();
  const nowMonth = now.getMonth() + 1;
  const nowDay = now.getDate();
  const todayUtc = Date.UTC(nowYear, nowMonth - 1, nowDay);
  const DAY_MS = 86400000;
  const parsed = parseIsoYmd(cfg.targetDate);

  // 每周循环（1=周一 .. 7=周日）
  if (baseMode === "countdown" && repeat === "weekly") {
    let targetWeekday = Number(cfg.repeatWeekday);
    if (!Number.isFinite(targetWeekday) || targetWeekday < 1 || targetWeekday > 7) {
      if (parsed) {
        const d = new Date(Date.UTC(parsed.y, parsed.m - 1, parsed.d)).getUTCDay();
        targetWeekday = d === 0 ? 7 : d;
      } else {
        targetWeekday = 5;
      }
    }
    const todayWeekday = now.getDay() === 0 ? 7 : now.getDay();
    const diff = (targetWeekday - todayWeekday + 7) % 7;
    const nextUtc = todayUtc + diff * DAY_MS;
    const wdMeta = COUNTDOWN_WEEKDAY_OPTIONS.find((w) => w.key === targetWeekday);
    return {
      headline: diff === 0 ? "就是今天" : `剩${diff}天`,
      sub: label,
      days: diff,
      repeat: "weekly",
      nextDate: formatUtcIso(nextUtc),
      cycleLabel: `每${wdMeta ? wdMeta.label : "周"}循环`,
    };
  }

  // 每月循环（1~31 日；小月/2月自动贴合当月最后一天）
  if (baseMode === "countdown" && repeat === "monthly") {
    let targetDay = Number(cfg.repeatDay);
    if (!Number.isFinite(targetDay) || targetDay < 1 || targetDay > 31) {
      targetDay = parsed ? parsed.d : 15;
    }
    targetDay = Math.max(1, Math.min(31, Math.round(targetDay)));
    let nextUtc = clampedMonthDateUtc(nowYear, nowMonth, targetDay);
    if (nextUtc < todayUtc) {
      const nextY = nowMonth === 12 ? nowYear + 1 : nowYear;
      const nextM = nowMonth === 12 ? 1 : nowMonth + 1;
      nextUtc = clampedMonthDateUtc(nextY, nextM, targetDay);
    }
    const diff = Math.max(0, Math.round((nextUtc - todayUtc) / DAY_MS));
    return {
      headline: diff === 0 ? "就是今天" : `剩${diff}天`,
      sub: label,
      days: diff,
      repeat: "monthly",
      nextDate: formatUtcIso(nextUtc),
      cycleLabel: targetDay === 31 ? "每月底循环" : `每月${targetDay}日循环`,
    };
  }

  // 每年春节循环（农历正月初一自动滚动）
  if (baseMode === "countdown" && repeat === "yearly_cny") {
    let nextUtc = null;
    for (const iso of LUNAR_CNY_DATES) {
      const p = parseIsoYmd(iso);
      if (!p) continue;
      const u = Date.UTC(p.y, p.m - 1, p.d);
      if (u >= todayUtc) {
        nextUtc = u;
        break;
      }
    }
    if (nextUtc == null) {
      nextUtc = Date.UTC(nowYear + 1, 1, 1);
    }
    const diff = Math.max(0, Math.round((nextUtc - todayUtc) / DAY_MS));
    return {
      headline: diff === 0 ? "就是今天" : `剩${diff}天`,
      sub: label,
      days: diff,
      repeat: "yearly_cny",
      nextDate: formatUtcIso(nextUtc),
      cycleLabel: "每年春节循环",
    };
  }

  if (!parsed) {
    return { headline: "设日期", sub: label, days: 0, repeat, nextDate: "", cycleLabel: "" };
  }
  const { y: ty, m: tm, d: td } = parsed;

  if (baseMode === "countup") {
    const targetUtc = Date.UTC(ty, tm - 1, td);
    const diff = Math.max(0, Math.floor((todayUtc - targetUtc) / DAY_MS) + 1);
    return {
      headline: `${diff}天`,
      sub: label,
      days: diff,
      repeat: "none",
      nextDate: "",
      cycleLabel: `起始日 · ${cfg.targetDate}`,
    };
  }

  // 每年公历循环（生日/纪念日）
  if (repeat === "yearly") {
    let nextUtc = clampedMonthDateUtc(nowYear, tm, td);
    if (nextUtc < todayUtc) {
      nextUtc = clampedMonthDateUtc(nowYear + 1, tm, td);
    }
    const diff = Math.max(0, Math.round((nextUtc - todayUtc) / DAY_MS));
    return {
      headline: diff === 0 ? "就是今天" : `剩${diff}天`,
      sub: label,
      days: diff,
      repeat: "yearly",
      nextDate: formatUtcIso(nextUtc),
      cycleLabel: `每年${tm}月${td}日循环`,
    };
  }

  // 单次倒计时
  const targetUtc = Date.UTC(ty, tm - 1, td);
  const diff = Math.round((targetUtc - todayUtc) / DAY_MS);
  if (diff === 0) {
    return { headline: "就是今天", sub: label, days: 0, repeat: "none", nextDate: cfg.targetDate, cycleLabel: "" };
  }
  if (diff > 0) {
    return { headline: `剩${diff}天`, sub: label, days: diff, repeat: "none", nextDate: cfg.targetDate, cycleLabel: "" };
  }
  return {
    headline: `已过${Math.abs(diff)}天`,
    sub: label,
    days: Math.abs(diff),
    repeat: "none",
    nextDate: cfg.targetDate,
    cycleLabel: "",
  };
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
