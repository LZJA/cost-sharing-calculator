import { getFeeDefinitions } from "./formula.js";

export const DEFAULT_EXPENSE_CATEGORIES = [
  { key: "dining", name: "餐饮", emoji: "🍜", type: "EXPENSE" },
  { key: "drink", name: "奶茶零食", emoji: "☕", type: "EXPENSE" },
  { key: "fresh_produce", name: "瓜果蔬菜", emoji: "🥬", type: "EXPENSE" },
  { key: "daily_goods", name: "生活用品", emoji: "🧴", type: "EXPENSE" },
  { key: "transport", name: "交通出行", emoji: "🚇", type: "EXPENSE" },
  { key: "housing", name: "居家水电", emoji: "🏠", type: "EXPENSE" },
  { key: "shopping", name: "购物服饰", emoji: "🛍️", type: "EXPENSE" },
  { key: "entertainment", name: "休闲娱乐", emoji: "🎮", type: "EXPENSE" },
  { key: "communication", name: "通讯网费", emoji: "📱", type: "EXPENSE" },
  { key: "medical", name: "医疗健康", emoji: "💊", type: "EXPENSE" },
  { key: "travel", name: "旅行出游", emoji: "✈️", type: "EXPENSE" },
  { key: "social", name: "人情往来", emoji: "🧧", type: "EXPENSE" },
  { key: "education", name: "学习成长", emoji: "📚", type: "EXPENSE" },
  { key: "pet", name: "宠物", emoji: "🐾", type: "EXPENSE" },
  { key: "other_expense", name: "其他支出", emoji: "📝", type: "EXPENSE" },
];

export const DEFAULT_INCOME_CATEGORIES = [
  { key: "salary", name: "工资", emoji: "💼", type: "INCOME" },
  { key: "bonus", name: "奖金", emoji: "🎁", type: "INCOME" },
  { key: "reimburse", name: "报销回款", emoji: "💸", type: "INCOME" },
  { key: "side_income", name: "副业兼职", emoji: "💡", type: "INCOME" },
  { key: "investment", name: "理财收益", emoji: "📈", type: "INCOME" },
  { key: "red_packet", name: "红包转账", emoji: "🧧", type: "INCOME" },
  { key: "other_income", name: "其他收入", emoji: "💰", type: "INCOME" },
];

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

/**
 * 将流水按日期倒序分组，带中文星期与当日收支小计。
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
    const amount = Number(entry.amount || 0);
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

const FEE_KEYWORDS = [
  { match: ["水费", "自来水", "水"], target: ["水"] },
  { match: ["电费", "充电", "电"], target: ["电"] },
  { match: ["燃气", "煤气", "天然气", "气费"], target: ["燃气", "煤气", "气"] },
  { match: ["房租", "租金", "物业", "宽带", "网费"], target: ["房租", "租", "物业", "宽带", "网"] },
  { match: ["油费", "加油", "过路", "停车", "打车", "交通"], target: ["油", "过路", "车", "交通"] },
  { match: ["火锅", "聚餐", "吃饭", "餐饮", "饭", "外卖", "烧烤"], target: ["餐", "饭", "吃", "聚餐", "食"] },
  { match: ["酒店", "住宿", "民宿", "门票"], target: ["住", "酒店", "宿", "门票"] },
];

/**
 * 将选中的记账流水智能映射到目标分账计算器的费用项与年月。
 */
export function buildSplitPrefill(entries = [], calculator = {}) {
  const list = Array.isArray(entries) ? entries.filter((e) => Number(e?.amount || 0) > 0) : [];
  const feeDefs = getFeeDefinitions(calculator?.config || {});
  const fees = {};
  feeDefs.forEach((f) => { fees[f.key] = 0; });

  const matchedDetails = [];
  const findFeeInText = (text) => {
    const clean = String(text || "").trim().toLowerCase();
    if (!clean) return null;
    const direct = feeDefs.find((f) => {
      const fname = String(f.name || "").trim().toLowerCase();
      return fname && clean.includes(fname);
    });
    if (direct) return direct;
    for (const rule of FEE_KEYWORDS) {
      if (rule.match.some((kw) => clean.includes(kw))) {
        const candidate = feeDefs.find((f) => rule.target.some((t) => String(f.name || "").includes(t)));
        if (candidate) return candidate;
      }
    }
    return null;
  };

  for (const entry of list) {
    const amount = Number(entry.amount || 0);
    let targetFee = feeDefs.length === 1 ? feeDefs[0] : null;
    if (!targetFee && feeDefs.length > 1) {
      // 优先匹配标题和备注（更精确），未命中再按分类名称兜底
      targetFee = findFeeInText(`${entry.title || ""} ${entry.note || ""}`)
        || findFeeInText(entry.categoryName || "")
        || feeDefs[0];
    }
    if (targetFee) {
      fees[targetFee.key] = Number((fees[targetFee.key] + amount).toFixed(2));
      matchedDetails.push(`${entry.title || entry.categoryName} → ${targetFee.name}`);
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

  return {
    calculatorId: calculator.id,
    calculatorName: calculator.name || "",
    year,
    month,
    fees: formattedFees,
    totalAmount,
    entryIds: list.map((e) => e.id).filter(Boolean),
    summary: list.length === 1
      ? `来自记账簿「${latest.title || latest.categoryName}」¥${totalAmount.toFixed(2)}`
      : `来自记账簿 ${list.length} 笔消费，共 ¥${totalAmount.toFixed(2)}`,
    matchedDetails,
  };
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
  const unlinked = expenses.filter((e) => !e.linkedBillId);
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
 * 共享账本极简 AA 清算算法（最少转账次数贪心匹配），与后端 LedgerService.simplifyDebts 保持一致。
 */
export function computeAaSettlement(memberStats = []) {
  const participants = (Array.isArray(memberStats) ? memberStats : []).filter(
    (m) => m && (m.role !== "FORMER" || Number(m.expense || 0) > 0)
  );
  const totalExpense = Number(
    participants.reduce((sum, m) => sum + Number(m.expense || 0), 0).toFixed(2)
  );
  const count = Math.max(1, participants.length);
  const perPerson = Number((totalExpense / count).toFixed(2));

  let assigned = 0;
  const memberBalances = participants.map((m, idx) => {
    const paid = Number(Number(m.expense || 0).toFixed(2));
    const shouldPay = idx === participants.length - 1
      ? Number((totalExpense - assigned).toFixed(2))
      : perPerson;
    assigned = Number((assigned + shouldPay).toFixed(2));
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
