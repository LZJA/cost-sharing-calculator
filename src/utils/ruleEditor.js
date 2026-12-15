/** 仅用于规则编辑、说明和示例。正式金额仍由后端试算和保存接口计算。 */
export const DAY_BASIS = "days/totalDays";
export const DAY_PER_MEMBER = "days/totalDays/memberCount";
export const MEMBER_DAYS_BASIS = "memberDays";
export const FIXED_AMOUNT_BASIS = "fixed";

export function allocationRows(step) {
  return (step.type === "transfer" ? step.to : step.shares) || [];
}

export function allocationMode(step) {
  const rows = allocationRows(step);
  const samePositiveWeight = rows.length && Number(rows[0].weight ?? 1) > 0 && rows.every((row) => !row.basis && Number(row.weight ?? 1) === Number(rows[0].weight ?? 1));
  const partial = step.type === "share" && step.partial;
  if (!partial && rows.length && rows.every((row) => row.basis === MEMBER_DAYS_BASIS)) return "memberDays";
  if (partial && rows.length && rows.every((row) => row.basis === FIXED_AMOUNT_BASIS)) return "fixed";
  if (step.allocationMode === "equal" && !partial && samePositiveWeight) return "equal";
  if (step.allocationMode === "ratio" && !partial && !rows.some((row) => row.basis)) return "ratio";
  if (step.allocationMode === "percent" && partial && !rows.some((row) => row.basis)) return "percent";
  if (rows.some((row) => row.basis)) return partial && rows.every((row) => [DAY_BASIS, DAY_PER_MEMBER].includes(row.basis)) ? "days" : "custom";
  if (partial) return "percent";
  return samePositiveWeight ? "equal" : "ratio";
}

export function percentText(value) {
  return value == null ? "" : String(Number((Number(value) * 100).toFixed(6)));
}

export function parsePercentage(text) {
  const raw = String(text).trim();
  if (!/^(?:\d+(?:\.\d*)?|\.\d+)$/.test(raw)) return null;
  const [whole, fraction = ""] = raw.split(".");
  const padded = whole.padStart(3, "0");
  const digits = padded + fraction;
  const point = padded.length - 2;
  return Number(`${digits.slice(0, point)}.${digits.slice(point)}`);
}

export function setAllocationMode(step, mode, members) {
  const current = allocationRows(step);
  const rows = current.length ? current : members.map((member) => ({ member: member.key, weight: 1 }));
  step.allocationMode = mode;
  if (step.type === "transfer") {
    step.to = rows.map((row) => ({ member: row.member, weight: mode === "equal" ? 1 : row.weight ?? 1 }));
    return;
  }
  step.partial = mode === "percent" || mode === "days" || mode === "fixed";
  if (mode === "days") {
    const first = rows[0];
    step.shares = [{ member: first?.member || members[0]?.key || "", weight: 1, basis: DAY_PER_MEMBER }];
  } else if (mode === "memberDays") {
    step.shares = (members.length ? members : rows).map((item) => ({
      member: item.key || item.member,
      weight: 1,
      basis: MEMBER_DAYS_BASIS,
    }));
  } else if (mode === "fixed") {
    const first = rows[0];
    step.shares = [{ member: first?.member || members[0]?.key || "", weight: 100, basis: FIXED_AMOUNT_BASIS }];
  } else if (mode === "percent") {
    // 用整数百分位分配 100%，避免三等分时出现 99.99% 或 100.01%。
    const weights = rows.map((row) => Math.max(0, Number(row.weight) || 0));
    const sum = weights.reduce((total, weight) => total + weight, 0);
    const units = weights.map((weight) => Math.floor((sum ? weight / sum : 1 / rows.length) * 10000));
    let left = 10000 - units.reduce((total, value) => total + value, 0);
    const order = rows.map((_, i) => i).sort((a, b) => {
      const fraction = (i) => (sum ? weights[i] / sum : 1 / rows.length) * 10000 - units[i];
      return fraction(b) - fraction(a);
    });
    for (let i = 0; i < left; i++) units[order[i % order.length]]++;
    step.shares = rows.map((row, i) => ({ member: row.member, weight: units[i] / 10000, basis: "" }));
  } else {
    step.shares = rows.map((row) => ({ member: row.member, weight: mode === "equal" ? 1 : row.weight ?? 1, basis: "" }));
  }
}

export function sampleFraction(step, row, memberCount) {
  if (row?.basis === FIXED_AMOUNT_BASIS) return 0;
  const effective = (item) => {
    let weight = Math.max(0, Number(item.weight) || 0);
    if (item.basis === DAY_BASIS) weight *= 0.5;
    if (item.basis === DAY_PER_MEMBER) weight *= 0.5 / Math.max(1, memberCount);
    return weight;
  };
  if (step.type !== "transfer" && step.partial) return effective(row);
  const sum = allocationRows(step).reduce((total, item) => total + effective(item), 0);
  return sum ? effective(row) / sum : 0;
}

export function selectedFeeSources(step) {
  return Array.isArray(step.sources) ? step.sources : step.source ? [step.source] : [];
}

export function sourceGroupKey(sources) {
  if (!sources.length) return null;
  if (sources.length === 1) return sources[0].replace(/^remainder:/, "");
  return `group:${[...sources].sort().map((source) => `${source.length}:${source}`).join("")}`;
}

export function setFeeSources(step, sources) {
  step.sources = [...new Set(sources)];
  // 单选保留旧字段；多选时置空，避免旧服务端忽略 sources 后误算为某一项费用。
  step.source = step.sources.length === 1 ? step.sources[0] : null;
}

export function expandedFeeSources(step, fees) {
  return selectedFeeSources(step).flatMap((source) => source === "total" ? fees.map((fee) => fee.key) : [source]);
}

export function stepSourceOptions(rule, index, fees) {
  const claimed = new Set();
  const remaining = new Map();
  const definitions = new Map(fees.map((fee) => [fee.key, fee]));
  rule.steps.slice(0, index).forEach((step, i) => {
    if (step.type !== "share") return;
    const sources = selectedFeeSources(step);
    const keys = sources.flatMap((source) => source.startsWith("remainder:")
      ? remaining.get(source.slice("remainder:".length))?.feeKeys || []
      : source === "total" ? fees.map((fee) => fee.key) : [source]);
    const allZero = sources.length > 0 && sources.every((source) => source.startsWith("remainder:")
      && remaining.get(source.slice("remainder:".length))?.optional);
    sources.forEach((source) => {
      if (source.startsWith("remainder:")) remaining.delete(source.slice("remainder:".length));
      else (source === "total" ? fees.map((fee) => fee.key) : [source]).forEach((key) => claimed.add(key));
    });
    const origin = sourceGroupKey(sources);
    if (step.partial && origin) {
      const feeKeys = [...new Set(keys)];
      const names = feeKeys.map((key) => definitions.get(key)?.name || "已删除费用").join(" + ");
      const fixedFull = allocationRows(step).every((row) => !row.basis) && Math.abs(allocationRows(step).reduce((sum, row) => sum + Number(row.weight || 0), 0) - 1) < 1e-9;
      remaining.set(origin, { value: `remainder:${origin}`, label: `第 ${i + 1} 步剩余费用（${names}）`, feeKeys, optional: allZero || fixedFull });
    }
  });
  return [
    ...fees.filter((fee) => !claimed.has(fee.key)).map((fee) => ({ value: fee.key, label: fee.name || "未命名费用", emoji: fee.emoji, optional: false })),
    ...remaining.values(),
  ];
}

export function nextFeeSource(rule, fees) {
  return stepSourceOptions(rule, rule.steps.length, fees).find((source) => !source.optional)?.value || null;
}

export const CALCULATOR_AVATARS = ["📒", "🏠", "💧", "🍲", "✈️", "🚗", "💑", "🎉", "🛒", "⚡"];
export const MEMBER_EMOJIS = ["👤", "🍐", "🕊️", "🌸", "🐻", "🐱", "🦊", "🐼", "🍀", "⭐"];
export const FEE_EMOJIS = ["💰", "💧", "⚡", "🔥", "🏠", "🌐", "🍲", "🍺", "🚗", "🏨", "🛒", "🎫"];

export const QUICK_FEE_PRESETS = [
  { name: "水费", emoji: "💧" },
  { name: "电费", emoji: "⚡" },
  { name: "燃气费", emoji: "🔥" },
  { name: "房租", emoji: "🏠" },
  { name: "网费", emoji: "🌐" },
  { name: "餐费", emoji: "🍲" },
  { name: "酒水", emoji: "🍺" },
  { name: "油费", emoji: "🚗" },
  { name: "住宿费", emoji: "🏨" },
  { name: "日用品", emoji: "🛒" },
];

export const CALCULATOR_TEMPLATES = [
  {
    id: "roommate",
    name: "合租水电",
    description: "水电燃气按入住天数或人数分摊",
    avatar: "🏠",
    badge: "最常用",
    members: [
      { name: "成员1", emoji: "🍐" },
      { name: "成员2", emoji: "🌸" },
      { name: "成员3", emoji: "🐻" },
    ],
    fees: [
      { name: "水费", emoji: "💧" },
      { name: "电费", emoji: "⚡" },
      { name: "燃气费", emoji: "🔥" },
    ],
    useStayDays: true,
    dayLabels: { total: "月份总天数", counted: "入住天数" },
    preset: "days",
  },
  {
    id: "dining",
    name: "聚餐 AA",
    description: "聚餐、火锅、下午茶按人数均摊",
    avatar: "🍲",
    badge: "极简",
    members: [
      { name: "我", emoji: "👤" },
      { name: "朋友A", emoji: "🐱" },
      { name: "朋友B", emoji: "🦊" },
    ],
    fees: [
      { name: "餐费", emoji: "🍲" },
      { name: "酒水", emoji: "🍺" },
    ],
    useStayDays: false,
    dayLabels: { total: "周期总天数", counted: "参与天数" },
    preset: "equal",
  },
  {
    id: "travel",
    name: "旅行出游",
    description: "自驾油费、住宿、门票统一结算",
    avatar: "✈️",
    badge: "多费用",
    members: [
      { name: "我", emoji: "👤" },
      { name: "同伴A", emoji: "🕊️" },
      { name: "同伴B", emoji: "🐼" },
    ],
    fees: [
      { name: "住宿费", emoji: "🏨" },
      { name: "油费过路", emoji: "🚗" },
      { name: "餐饮门票", emoji: "🎫" },
    ],
    useStayDays: false,
    dayLabels: { total: "出行总天数", counted: "同行天数" },
    preset: "equal",
  },
  {
    id: "couple",
    name: "两人小家",
    description: "日常开销按比例或均摊共同承担",
    avatar: "💑",
    badge: "按比例",
    members: [
      { name: "我", emoji: "🍀" },
      { name: "TA", emoji: "⭐" },
    ],
    fees: [
      { name: "买菜日用", emoji: "🛒" },
      { name: "水电物业", emoji: "🏠" },
      { name: "外出聚餐", emoji: "🍲" },
    ],
    useStayDays: false,
    dayLabels: { total: "周期总天数", counted: "参与天数" },
    preset: "ratio",
  },
];

/**
 * 基于预设场景模板生成一份完整的计算器表单草稿（含唯一成员/费用 key 与合法规则）。
 */
export function buildTemplateDraft(templateId, createMemberKeyFn, createFeeKeyFn) {
  const tpl = CALCULATOR_TEMPLATES.find((item) => item.id === templateId);
  if (!tpl) return null;
  const members = tpl.members.map((m) => ({
    key: createMemberKeyFn(),
    name: m.name,
    emoji: m.emoji,
  }));
  const fees = tpl.fees.map((f) => ({
    key: createFeeKeyFn(),
    name: f.name,
    emoji: f.emoji,
  }));
  let steps;
  if (tpl.preset === "days" && members.length >= 2) {
    steps = [
      {
        type: "share",
        source: "total",
        partial: true,
        allocationMode: "days",
        shares: [{ member: members[0].key, weight: 1, basis: DAY_PER_MEMBER }],
      },
      {
        type: "share",
        source: "remainder:total",
        partial: false,
        allocationMode: "equal",
        shares: members.slice(1).map((m) => ({ member: m.key, weight: 1, basis: "" })),
      },
    ];
  } else {
    steps = [
      {
        type: "share",
        source: "total",
        partial: false,
        allocationMode: tpl.preset === "ratio" ? "ratio" : "equal",
        shares: members.map((m) => ({ member: m.key, weight: 1, basis: "" })),
      },
    ];
  }
  return {
    name: tpl.name,
    description: tpl.description,
    avatar: tpl.avatar,
    config: {
      members,
      fees,
      useStayDays: tpl.useStayDays,
      dayLabels: { ...tpl.dayLabels },
      rules: [{ name: "默认分账", steps }],
    },
  };
}

/**
 * 按百分比模式将当前参与人平均分配为精确合计 100%。
 */
export function equalizePercentShares(step) {
  const rows = allocationRows(step);
  if (!rows.length) return [];
  const base = Math.floor(10000 / rows.length);
  const left = 10000 - base * rows.length;
  rows.forEach((row, index) => {
    row.weight = (base + (index < left ? 1 : 0)) / 10000;
  });
  return rows;
}

/**
 * 计算按百分比模式下除目标行外的剩余比例（0 ~ 1），一键补齐到 100%。
 */
export function fillRemainingPercent(step, targetRow) {
  const rows = allocationRows(step);
  const others = rows
    .filter((row) => row !== targetRow)
    .reduce((sum, row) => sum + Math.max(0, Number(row.weight) || 0), 0);
  const remaining = Math.max(0, Math.min(1, Number((1 - others).toFixed(6))));
  targetRow.weight = remaining;
  return remaining;
}

/**
 * 返回百分比模式当前已分配的百分数总和（例如 65 或 100）。
 */
export function stepAllocationPercentTotal(step) {
  const sum = allocationRows(step).reduce((total, row) => total + Math.max(0, Number(row.weight) || 0), 0);
  return Number((sum * 100).toFixed(2));
}

/**
 * 汇总一套方案中各项费用的分配完整度，便于在界面底部实时提示还差哪些费用未分完。
 */
export function ruleFeeAllocationStatus(rule, fees = []) {
  const options = stepSourceOptions(rule, (rule?.steps || []).length, fees);
  const pending = options.filter((opt) => !opt.optional);
  return {
    complete: pending.length === 0,
    pendingOptions: pending,
    pendingLabels: pending.map((opt) => opt.label),
  };
}
