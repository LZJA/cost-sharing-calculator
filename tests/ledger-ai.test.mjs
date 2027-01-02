import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { ref, computed, watch, nextTick } from "vue";
import dayjs from "dayjs";
import {
  DEFAULT_EXPENSE_CATEGORIES,
  aggregateSplitAllocations,
  buildCalendarGrid,
  buildCategoryGroupStatsFallback,
  buildCategoryTree,
  buildInitialSplitMemberMapping,
  buildLedgerSummary,
  buildSplitPrefill,
  buildSplitSyncTitle,
  budgetStatusColor,
  computeAaSettlement,
  groupEntriesByDate,
  formatCompactMoney,
  formatDateISO,
  formatExpenseComparison,
  getLocalTodayISO,
  inferSplitSyncCategory,
  resolveActiveLedgerBook,
  resolveCategoryParentKey,
  resolveDayRollover,
  resolveStatsPeriodPhase,
  selectMonthlySettlementEntries,
  sortCalculatorsForBook,
  summarizeFeeAllocations,
  groupFeeAllocations,
  inferCalculatorPaidAmounts,
  buildPerFeeMemberAllocations,
  saveFeeMatchMemory,
  loadFeeMatchMemory,
  UNASSIGNED_FEE_KEY,
  EXCLUDED_FEE_KEY,
  LEDGER_BOOK_ICONS,
  EMPTY_STATE_QUICK_SAMPLES,
  SHARED_BOOK_SCENE_TEMPLATES,
  computeLedgerStreak,
  buildSaveFeedbackMessage,
  recordLedgerSaveMilestone,
  isNudgeDismissed,
  dismissNudge,
  formatMaskedMoney,
  isSummaryPrivacyHidden,
  setSummaryPrivacyHidden,
  isWalletPrivacyHidden,
  setWalletPrivacyHidden,
} from "../src/utils/ledger.js";
import {
  CUSTOM_CATEGORY_ICON_GROUPS,
  CUSTOM_CATEGORY_ICON_OPTIONS,
  WALLET_COLOR_THEMES,
  WALLET_ICON_OPTIONS,
  getWalletVisual,
  getBudgetRingSvgUri,
  getSvgIconDataUri,
  getCategoryVisual,
  getBookVisual,
} from "../src/utils/icons.js";
import { VOICE_MAX_SECONDS, VOICE_WARNING_SECONDS } from "../src/utils/voiceRecorder.js";
import { sanitizeAnalyticsProps } from "../src/utils/analytics.js";

test("SVG 图标库生成合法 Base64 Data URI 并支持动态换色与分类主题映射", () => {
  const activeUri = getSvgIconDataUri("calendar", "#ff6b9d");
  assert.ok(activeUri.startsWith("data:image/svg+xml;base64,"));
  const decoded = Buffer.from(activeUri.split(",")[1], "base64").toString("utf8");
  assert.match(decoded, /<svg xmlns="http:\/\/www\.w3\.org\/2000\/svg" width="24" height="24" viewBox="0 0 24 24"/);
  assert.ok(decoded.includes('stroke="#ff6b9d"'));

  // 预算圆环 SVG：继承主题双色渐变、透明内孔、警告/超支自动切换色板
  const normalRingUri = getBudgetRingSvgUri({
    percent: 64,
    status: "NORMAL",
    accentSolid: "#e5b857",
    accentGradient: "linear-gradient(135deg, #c69638 0%, #f0c96f 100%)",
    isDark: true,
  });
  assert.ok(normalRingUri.startsWith("data:image/svg+xml;base64,"));
  const decodedRing = Buffer.from(normalRingUri.split(",")[1], "base64").toString("utf8");
  assert.ok(decodedRing.includes("#c69638") && decodedRing.includes("#f0c96f"));
  assert.ok(decodedRing.includes('stroke-linecap="round"'));
  assert.ok(decodedRing.includes('url(#rg)'));

  const zeroRing = Buffer.from(
    getBudgetRingSvgUri({ percent: 0, status: "NORMAL", accentSolid: "#ff5c93" }).split(",")[1],
    "base64"
  ).toString("utf8");
  assert.ok(!zeroRing.includes("stroke-dasharray=\"0"));

  const exceededRing = Buffer.from(
    getBudgetRingSvgUri({ percent: 120, status: "EXCEEDED", accentSolid: "#10b981", isDark: true }).split(",")[1],
    "base64"
  ).toString("utf8");
  assert.ok(exceededRing.includes("#f43f5e"));

  // WARNING 偏高态（80%~100%）仍跟随各主题强调色（而非所有主题都硬编码为同一个金黄色）
  const warnPink = Buffer.from(
    getBudgetRingSvgUri({ percent: 88, status: "WARNING", accentSolid: "#ff6b9d", accentGradient: "linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%)" }).split(",")[1],
    "base64"
  ).toString("utf8");
  const warnBlue = Buffer.from(
    getBudgetRingSvgUri({ percent: 88, status: "WARNING", accentSolid: "#2563eb", accentGradient: "linear-gradient(135deg, #2563eb 0%, #60a5fa 100%)" }).split(",")[1],
    "base64"
  ).toString("utf8");
  assert.ok(warnPink.includes("#ff7eb3"));
  assert.ok(warnBlue.includes("#2563eb"));
  assert.notEqual(warnPink, warnBlue);

  const dining = getCategoryVisual("dining");
  assert.equal(dining.icon, "dining");
  assert.match(dining.color, /^#[0-9a-f]{6}$/i);

  // 校验新增的通用图标（地铁、公交、高铁、加油、停车、水电等）均能生成合法 SVG Data URI
  assert.ok(CUSTOM_CATEGORY_ICON_OPTIONS.length >= 50, "自定义图标池应包含至少 50 个常用图标");
  assert.ok(CUSTOM_CATEGORY_ICON_GROUPS.length >= 6);
  for (const iconName of ["subway", "bus", "train", "bike", "fuel", "parking", "droplet", "zap", "beauty", "baby", "landmark", "shield"]) {
    assert.ok(CUSTOM_CATEGORY_ICON_OPTIONS.includes(iconName), `缺少常用图标: ${iconName}`);
    const uri = getSvgIconDataUri(iconName, "#2563eb");
    assert.ok(uri.startsWith("data:image/svg+xml;base64,"));
  }
  assert.equal(getCategoryVisual("subway").icon, "subway");
  assert.equal(getCategoryVisual("cat_travel").icon, "subway");
  const produce = getCategoryVisual("fresh_produce");
  assert.equal(produce.icon, "fresh_produce");
  const daily = getCategoryVisual("daily_goods");
  assert.equal(daily.icon, "daily_goods");
  const fallback = getCategoryVisual("unknown_key");
  assert.equal(fallback.icon, "other_expense");
});

test("月历网格按周一到周日对齐，并正确挂载当日收支汇总与今日标记", () => {
  // 2026-12-01 是星期二，因此周一应补 1 个空格
  const cells = buildCalendarGrid(
    2026,
    12,
    [
      { date: "2026-12-01", day: 1, expense: 120.5, income: 0, count: 2 },
      { date: "2026-12-05", day: 5, expense: 280, income: 1000, count: 3 },
    ],
    "2026-12-05"
  );
  assert.equal(cells.length % 7, 0);
  assert.equal(cells[0].empty, true);
  assert.equal(cells[1].day, 1);
  assert.equal(cells[1].expense, 120.5);
  const dec5 = cells.find((c) => !c.empty && c.date === "2026-12-05");
  assert.equal(dec5.isToday, true);
  assert.equal(dec5.expense, 280);
  assert.equal(dec5.income, 1000);
  assert.equal(formatCompactMoney(12500), "1.3w");
  assert.equal(formatCompactMoney(35.5), "35.5");
});

test("记账流水按日期分组，正确计算每日支出与收入小计并标注今天，同时剔除不计入收支流水", () => {
  const groups = groupEntriesByDate(
    [
      { id: 1, entryDate: "2026-12-05", type: "EXPENSE", amount: 28, title: "咖啡" },
      { id: 2, entryDate: "2026-12-05", type: "INCOME", amount: 500, title: "报销" },
      { id: 4, entryDate: "2026-12-05", type: "EXPENSE", amount: 200, title: "帮朋友代买", excludeFromSummary: true, excludeFromBudget: true },
      { id: 5, entryDate: "2026-12-05", type: "EXPENSE", amount: 100, title: "买大件", excludeFromBudget: true },
      { id: 3, entryDate: "2026-12-04", type: "EXPENSE", amount: 99.5, title: "买菜" },
    ],
    "2026-12-05"
  );
  assert.equal(groups.length, 2);
  assert.match(groups[0].label, /今天/);
  assert.equal(groups[0].items.length, 4);
  assert.equal(groups[0].expense, 128);
  assert.equal(groups[0].income, 500);
  assert.equal(groups[1].expense, 99.5);
});

test("记账簿多笔消费去分账时，智能匹配水电燃气等对应费用项并汇总", () => {
  const calculator = {
    id: 7,
    name: "合租水电",
    config: {
      fees: [
        { key: "water", name: "水费", emoji: "💧" },
        { key: "electric", name: "电费", emoji: "⚡" },
        { key: "gas", name: "燃气费", emoji: "🔥" },
      ],
    },
  };
  const prefill = buildSplitPrefill(
    [
      { id: 11, title: "交12月水费", categoryName: "居家水电", amount: 65, entryDate: "2026-12-05" },
      { id: 12, title: "充值电费", categoryName: "居家水电", amount: 210.5, entryDate: "2026-12-04" },
      { id: 13, title: "天然气充值", categoryName: "居家水电", amount: 40, entryDate: "2026-12-04" },
    ],
    calculator
  );
  assert.equal(prefill.calculatorId, 7);
  assert.equal(prefill.year, 2026);
  assert.equal(prefill.month, 12);
  assert.equal(prefill.fees.water, "65.00");
  assert.equal(prefill.fees.electric, "210.50");
  assert.equal(prefill.fees.gas, "40.00");
  assert.deepEqual(prefill.entryIds, [11, 12, 13]);
  assert.equal(prefill.totalAmount, 315.5);
});

test("单费用项分账计算器接收多笔记账记录时直接合并总金额", () => {
  const calculator = {
    id: 8,
    name: "周末聚餐",
    config: { fees: [{ key: "expense", name: "总费用", emoji: "💰" }] },
  };
  const prefill = buildSplitPrefill(
    [
      { id: 21, title: "火锅", categoryName: "餐饮", amount: 280, entryDate: "2026-12-05" },
      { id: 22, title: "奶茶", categoryName: "奶茶零食", amount: 64, entryDate: "2026-12-05" },
    ],
    calculator
  );
  assert.equal(prefill.fees.expense, "344.00");
  assert.equal(prefill.totalAmount, 344);
});

test("音频上传接口携带鉴权 Token，并在 401 过期时自动重新登录后重试", async () => {
  const source = readFileSync(new URL("../src/api/costSharingApi.js", import.meta.url), "utf8")
    .replace(/export function /g, "function ")
    .replace("export default", "const api =");
  const storage = new Map([["cost-sharing-session-v1", "expired-token"]]);
  const uploads = [];
  let logins = 0;

  const uni = {
    getStorageSync: (k) => storage.get(k),
    setStorageSync: (k, v) => storage.set(k, v),
    removeStorageSync: (k) => storage.delete(k),
    showLoading() {},
    hideLoading() {},
    showToast() {},
    request(opts) {
      Promise.resolve().then(() =>
        opts.success({ statusCode: 200, data: { code: 200, data: { token: "fresh-token" } } })
      );
    },
    uploadFile(opts) {
      uploads.push(opts);
      Promise.resolve().then(() => {
        if (opts.header.Authorization === "Bearer expired-token") {
          opts.success({ statusCode: 401, data: JSON.stringify({ code: 401, message: "登录已过期" }) });
        } else {
          opts.success({
            statusCode: 200,
            data: JSON.stringify({ code: 200, data: { transcript: "吃面25", entries: [{ amount: 25 }] } }),
          });
        }
      });
    },
  };
  const wx = {
    getAccountInfoSync: () => ({ miniProgram: { envVersion: "release" } }),
    getDeviceInfo: () => ({ platform: "ios" }),
    login: ({ success }) => {
      logins++;
      Promise.resolve().then(() => success({ code: `wx-${logins}` }));
    },
  };
  const { api } = new Function("uni", "wx", "process", "console", `${source}; return { api };`)(
    uni,
    wx,
    { env: { NODE_ENV: "production" } },
    { error() {} }
  );

  const result = await api.ai.voiceParseLedger("/tmp/voice.mp3", "2026-12-05");
  assert.equal(logins, 1);
  assert.equal(uploads.length, 2);
  assert.equal(uploads[1].url, "https://cost.higheq.top/api/ai/ledger/voice-parse");
  assert.equal(uploads[1].header.Authorization, "Bearer fresh-token");
  assert.equal(result.transcript, "吃面25");
});

test("AI 生成的分账配置应用到编辑器后可直接通过表单校验并跳转到分配确认步骤", async () => {
  const formulaHelpers = await import(`data:text/javascript;base64,${Buffer.from(
    readFileSync(new URL("../src/utils/formula.js", import.meta.url), "utf8")
  ).toString("base64")}`);
  const ruleHelpers = await import(`data:text/javascript;base64,${Buffer.from(
    readFileSync(new URL("../src/subpackages/manage/utils/ruleEditor.js", import.meta.url), "utf8")
  ).toString("base64")}`);

  const script = readFileSync(new URL("../src/subpackages/manage/calculator/edit.vue", import.meta.url), "utf8")
    .match(/<script setup>([\s\S]*?)<\/script>/)[1]
    .replace(/^import\s[\s\S]*?from\s+["'][^"']+["'];?\s*/gm, "");

  const deps = {
    ref, computed, watch, nextTick, dayjs,
    ...formulaHelpers, ...ruleHelpers,
    api: {},
    uni: { showToast() {}, pageScrollTo() {}, showModal() {} },
    onLoad() {}, onMounted() {}, onShow() {},
    createVoiceRecorder: () => null,
    useAppTheme: () => ({ themeClass: ref("theme-root theme-light"), themeStyle: ref({}), syncChrome() {} }),
    useRealWeChatUser: () => ({ canManageCompanions: ref(true), canCreateSharedBook: ref(true), isRealUser: ref(true), refreshClientEnv() {} }),
    useScrollCenter: () => ({ scrollLeft: ref(0), onScroll() {}, centerById() {} }),
    console: { error() {} },
  };
  const page = new Function(
    ...Object.keys(deps),
    `${script}\nreturn { form, wizardStep, aiProposal, applyAiProposal, validate };`
  )(...Object.values(deps));

  page.aiProposal.value = {
    name: "AI 聚餐分账",
    description: "酒水按份数，餐费平摊",
    avatar: "🍲",
    explanation: "餐费均摊，酒水 1:2 分摊",
    config: {
      fees: [
        { key: "food", name: "餐费", emoji: "🍲" },
        { key: "drink", name: "酒水", emoji: "🍺" },
      ],
      members: [
        { key: "m1", name: "张三", emoji: "👤" },
        { key: "m2", name: "李四", emoji: "🌸" },
      ],
      useStayDays: false,
      rules: [
        {
          name: "默认分账",
          steps: [
            { type: "share", allocationMode: "equal", source: "food", sources: ["food"], partial: false, shares: [{ member: "m1", weight: 1 }, { member: "m2", weight: 1 }] },
            { type: "share", allocationMode: "ratio", source: "drink", sources: ["drink"], partial: false, shares: [{ member: "m1", weight: 1 }, { member: "m2", weight: 2 }] },
          ],
        },
      ],
    },
  };

  page.applyAiProposal();
  assert.equal(page.form.value.name, "AI 聚餐分账");
  assert.equal(page.wizardStep.value, 2);
  assert.equal(page.validate(), "");
});

test("多账本解析、默认计算器置顶与月度结算支出筛选", () => {
  const books = [
    { id: 1, name: "个人账本", personal: true },
    { id: 2, name: "两人小家", personal: false, defaultCalculatorId: 10 },
  ];
  assert.equal(resolveActiveLedgerBook(books, 2).id, 2);
  assert.equal(resolveActiveLedgerBook(books, 999).id, 1);

  const sorted = sortCalculatorsForBook([{ id: 3 }, { id: 10 }, { id: 5 }], 10);
  assert.deepEqual(sorted.map((c) => c.id), [10, 3, 5]);

  const monthEntries = [
    { id: 1, type: "EXPENSE", amount: 200, linkedBillId: null },
    { id: 2, type: "EXPENSE", amount: 150.5, linkedBillId: 88 },
    { id: 3, type: "INCOME", amount: 500, linkedBillId: null },
  ];
  const unlinked = selectMonthlySettlementEntries(monthEntries, true);
  assert.equal(unlinked.entries.length, 1);
  assert.equal(unlinked.totalAmount, 200);
  assert.equal(unlinked.unlinkedCount, 1);
  assert.equal(unlinked.totalExpenseCount, 2);

  const allExp = selectMonthlySettlementEntries(monthEntries, false);
  assert.equal(allExp.entries.length, 2);
  assert.equal(allExp.totalAmount, 350.5);
});

test("共享账本邀请页默认只预览，确认后设置称呼并写入激活账本，重复点击仅加入一次", async () => {
  let accepts = 0;
  let renamed = "";
  let activeBook = null;
  let switchedTab = "";
  const source = readFileSync(new URL("../src/pages/ledgerInvite/index.vue", import.meta.url), "utf8")
    .match(/<script setup>([\s\S]*?)<\/script>/)[1]
    .replace(/^import\s[\s\S]*?from\s+["'][^"']+["'];?\s*/gm, "");
  let loadFn;
  const deps = {
    ref,
    onLoad: (fn) => { loadFn = fn; },
    onShow() {},
    useAppTheme: () => ({ themeClass: ref("theme-root theme-light"), themeStyle: ref({}), syncChrome() {} }),
    useRealWeChatUser: () => ({ canManageCompanions: ref(true), canCreateSharedBook: ref(true), isRealUser: ref(true), refreshClientEnv() {} }),
    useScrollCenter: () => ({ scrollLeft: ref(0), onScroll() {}, centerById() {} }),
    setActiveLedgerBookId: (id) => { activeBook = id; },
    api: {
      ledger: {
        previewBookInvite: async () => ({
          bookId: 9,
          bookName: "两人小家",
          bookIcon: "💑",
          ownerName: "小李",
          memberCount: 1,
          alreadyJoined: false,
        }),
        acceptBookInvite: async () => {
          accepts++;
          return { bookId: 9, bookName: "两人小家" };
        },
      },
      auth: {
        me: async () => ({ displayName: "微信用户" }),
        rename: async (name) => { renamed = name; },
      },
    },
    uni: {
      showToast() {},
      switchTab: (opts) => { switchedTab = opts.url; },
    },
  };
  const page = new Function(
    ...Object.keys(deps),
    `${source}; return { accept, invitation, displayName, error };`
  )(...Object.values(deps));

  loadFn({ token: "shared-book-token" });
  await new Promise((r) => setImmediate(r));
  assert.equal(accepts, 0);
  assert.equal(page.invitation.value.bookName, "两人小家");
  // 默认微信用户会被清空，要求填写称呼后才提交
  assert.equal(page.displayName.value, "");
  await page.accept();
  assert.equal(accepts, 0);

  page.displayName.value = "小红";
  await Promise.all([page.accept(), page.accept()]);
  assert.equal(renamed, "小红");
  assert.equal(accepts, 1);
  assert.equal(activeBook, 9);
  await new Promise((r) => setTimeout(r, 400));
  assert.equal(switchedTab, "/pages/ledger/index");
});

test("共享账本成员页不会自动生成邀请，仅明确按钮分享携带令牌，撤销与失权后立即清理状态", async () => {
  let issued = 0;
  let revoked = false;
  let denied = false;
  const source = readFileSync(new URL("../src/subpackages/manage/ledgerMembers/index.vue", import.meta.url), "utf8")
    .match(/<script setup>([\s\S]*?)<\/script>/)[1]
    .replace(/^import\s[\s\S]*?from\s+["'][^"']+["'];?\s*/gm, "");
  let loadFn;
  let shareFn;
  const deps = {
    ref,
    computed,
    defineExpose() {},
    onLoad: (fn) => { loadFn = fn; },
    onShow() {},
    onShareAppMessage: (fn) => { shareFn = fn; },
    buildInviteSharePath: (p) => p,
    useAppTheme: () => ({ themeClass: ref("theme-root theme-light"), themeStyle: ref({}), syncChrome() {} }),
    useRealWeChatUser: () => ({ canManageCompanions: ref(true), canCreateSharedBook: ref(true), isRealUser: ref(true), refreshClientEnv() {} }),
    useScrollCenter: () => ({ scrollLeft: ref(0), onScroll() {}, centerById() {} }),
    getBookVisual,
    LEDGER_BOOK_ICONS,
    setActiveLedgerBookId() {},
    chooseCardBackground() {},
    deleteFromCloud: async () => {},
    resolveCloudImageUrl: async (url) => url || "",
    uploadImageWithCompress: async () => ({ fileID: "cloud://mock/book-backgrounds/a.jpg" }),
    api: {
      ledger: {
        bookMembers: async () => {
          if (denied) throw new Error("账本不存在或无权访问");
          return {
            book: { id: 9, name: "两人小家", icon: "💑", personal: false, defaultCalculatorId: null },
            members: [{ accountId: 1, displayName: "小李", role: "OWNER" }],
            invitations: issued && !revoked ? [{ id: 21, expiresAt: "2099-01-01T00:00:00Z" }] : [],
            currentRole: "OWNER",
          };
        },
        createBookInvite: async () => {
          issued++;
          return { id: 21, token: "ledger-secret-token", expiresAt: "2099-01-01T00:00:00Z" };
        },
        revokeBookInvite: async () => { revoked = true; },
      },
      calculator: { getAll: async () => [] },
    },
    uni: { showToast() {}, showModal() {}, switchTab() {} },
  };
  const page = new Function(
    ...Object.keys(deps),
    `${source}; return { createInvite, revokeInvite, refresh, book, members, currentRole, link };`
  )(...Object.values(deps));

  loadFn({ bookId: "9" });
  await new Promise((r) => setImmediate(r));
  assert.equal(issued, 0);
  assert.equal(shareFn({ from: "menu" }).path, "/pages/ledger/index");

  await Promise.all([page.createInvite(), page.createInvite()]);
  assert.equal(issued, 1);
  assert.equal(shareFn({ from: "menu" }).path, "/pages/ledger/index");
  assert.equal(shareFn({ from: "button" }).path, "/pages/ledgerInvite/index?token=ledger-secret-token");

  await page.revokeInvite(21);
  assert.equal(page.link.value, null);
  assert.equal(shareFn({ from: "button" }).path, "/pages/ledger/index");

  denied = true;
  await page.refresh();
  assert.equal(page.book.value, null);
  assert.equal(page.members.value.length, 0);
  assert.equal(page.currentRole.value, "");
});

test("极简 AA 清算、预算色值、自定义分类图标、账本图标与录音倒计时常量均正确工作", () => {
  const aa = computeAaSettlement([
    { accountId: 1, displayName: "小李", role: "OWNER", expense: 620 },
    { accountId: 2, displayName: "小红", role: "MEMBER", expense: 380 },
    { accountId: 3, displayName: "小王", role: "MEMBER", expense: 200 },
  ]);
  assert.equal(aa.totalExpense, 1200);
  assert.equal(aa.perPersonAmount, 400);
  assert.equal(aa.transfers.length, 2);
  assert.deepEqual(aa.transfers[0], {
    fromAccountId: 3,
    fromName: "小王",
    toAccountId: 1,
    toName: "小李",
    amount: 200,
  });
  assert.deepEqual(aa.transfers[1], {
    fromAccountId: 2,
    fromName: "小红",
    toAccountId: 1,
    toName: "小李",
    amount: 20,
  });

  assert.equal(budgetStatusColor("NORMAL"), "#ff6b9d");
  assert.equal(budgetStatusColor("WARNING"), "#d97706");
  assert.equal(budgetStatusColor("EXCEEDED"), "#dc2626");

  const customVis = getCategoryVisual("custom_abc123", [
    { key: "custom_abc123", iconName: "pet", color: "#9333ea", bgColor: "#f8f0ff" },
  ]);
  assert.equal(customVis.icon, "pet");
  assert.equal(customVis.color, "#9333ea");
  assert.equal(customVis.bg, "#f8f0ff");

  const personalBookVis = getBookVisual("📒", true);
  assert.equal(personalBookVis.icon, "book");
  assert.equal(VOICE_MAX_SECONDS, 60);
  assert.equal(VOICE_WARNING_SECONDS, 45);
});

test("纯规则账单小结严格区分起步隐藏、进行中同期管控与已完结复盘", () => {
  // 1. 空数据与未来月份：直接隐藏整张卡片
  const empty = buildLedgerSummary(
    { periodType: "MONTH", year: 2026, month: 12, entryCount: 0 },
    new Date("2026-12-19T12:00:00+08:00")
  );
  assert.equal(empty, null);

  const future = buildLedgerSummary(
    { periodType: "MONTH", year: 2027, month: 1, entryCount: 1, totalExpense: 100 },
    new Date("2026-12-19T12:00:00+08:00")
  );
  assert.equal(future, null);
  assert.equal(
    formatExpenseComparison(
      { periodType: "MONTH", year: 2027, month: 1, totalExpense: 0, previousExpense: 1000 },
      new Date("2026-12-19T12:00:00+08:00")
    ).text,
    "周期尚未开始"
  );

  // 2. 月初 2 号、刚记 2 笔且未触发预算预警：直接隐藏整张小结卡片（绝不拿 2 天和上月整月算“节流有效”）
  const earlyMonthHidden = buildLedgerSummary(
    {
      periodType: "MONTH",
      year: 2026,
      month: 12,
      personal: true,
      totalExpense: 52,
      totalIncome: 0,
      balance: -52,
      avgExpense: 26,
      entryCount: 2,
      previousExpense: 3000,
      expenseChangePercent: -98.3,
      previousSamePeriodExpense: 120,
      samePeriodChangePercent: -56.7,
      samePeriodCompared: true,
      expenseCategories: [{ categoryKey: "dining", categoryName: "餐饮", amount: 52, count: 2, percentage: 100 }],
      topExpenses: [{ id: 1, title: "午饭", amount: 30, categoryName: "餐饮", entryDate: "2026-12-02" }],
      trend: Array.from({ length: 31 }, (_, i) => ({ label: `${i + 1}日`, expense: i < 2 ? 26 : 0, income: 0, count: i < 2 ? 1 : 0 })),
    },
    new Date("2026-12-02T12:00:00+08:00")
  );
  assert.equal(earlyMonthHidden, null);

  // 月中第 8 天但样本仅 2 笔且无预算预警：同样隐藏
  const sparseMidMonth = buildLedgerSummary(
    {
      periodType: "MONTH",
      year: 2026,
      month: 12,
      personal: true,
      totalExpense: 88,
      totalIncome: 0,
      avgExpense: 11,
      entryCount: 2,
      previousExpense: 2000,
      expenseChangePercent: -95.6,
      expenseCategories: [{ categoryKey: "dining", categoryName: "餐饮", amount: 88, count: 2, percentage: 100 }],
    },
    new Date("2026-12-08T12:00:00+08:00")
  );
  assert.equal(sparseMidMonth, null);

  // 3. 例外：即便月初 2 号，只要触发预算已用 >= 50% / 预警 / 超支，仍然展示预算进度提醒
  const earlyMonthBudgetAlert = buildLedgerSummary(
    {
      periodType: "MONTH",
      year: 2026,
      month: 12,
      personal: true,
      totalExpense: 1500,
      totalIncome: 0,
      avgExpense: 750,
      entryCount: 1,
      previousExpense: 2000,
      previousSamePeriodExpense: 50,
      samePeriodChangePercent: 2900,
      samePeriodCompared: true,
      budget: {
        monthlyBudget: 2000,
        used: 1500,
        remaining: 500,
        usedPercent: 75,
        dailyAvailable: 16.67,
        status: "NORMAL",
        categoryProgress: [],
      },
      expenseCategories: [{ categoryKey: "rent", categoryName: "房租", amount: 1500, count: 1, percentage: 100 }],
      topExpenses: [{ id: 1, title: "房租", amount: 1500, categoryName: "房租", entryDate: "2026-12-02" }],
    },
    new Date("2026-12-02T12:00:00+08:00")
  );
  assert.ok(earlyMonthBudgetAlert);
  assert.equal(earlyMonthBudgetAlert.phase, "IN_PROGRESS");
  assert.equal(earlyMonthBudgetAlert.title, "12月消费进度");
  assert.equal(earlyMonthBudgetAlert.badge.text, "节奏偏快");
  assert.ok(!earlyMonthBudgetAlert.tags.some((t) => t.label.includes("较同期")));

  // 4. 当月进行中（12月10日，进度32%），预算已花70%，含大额羽绒服和高频奶茶：去噪月末推算 + 同期进度
  const personalMonth = buildLedgerSummary(
    {
      periodType: "MONTH",
      year: 2026,
      month: 12,
      personal: true,
      totalExpense: 1400,
      totalIncome: 5000,
      balance: 3600,
      avgExpense: 140,
      entryCount: 11,
      previousExpense: 3000,
      expenseChangePercent: -53.3,
      previousSamePeriodExpense: 900,
      samePeriodChangePercent: 55.6,
      samePeriodCompared: true,
      budget: {
        monthlyBudget: 2000,
        used: 1400,
        remaining: 600,
        usedPercent: 70,
        dailyAvailable: 28.57,
        status: "NORMAL",
        categoryProgress: [],
      },
      expenseCategories: [
        { categoryKey: "shopping", categoryName: "购物服饰", amount: 900, count: 1, percentage: 64.3 },
        { categoryKey: "drink", categoryName: "奶茶零食", amount: 240, count: 8, percentage: 17.1 },
        { categoryKey: "dining", categoryName: "餐饮", amount: 260, count: 2, percentage: 18.6 },
      ],
      topExpenses: [{ id: 1, title: "买羽绒服", amount: 900, categoryName: "购物服饰", entryDate: "2026-12-05" }],
      trend: Array.from({ length: 31 }, (_, i) => ({
        label: `${i + 1}日`,
        expense: i === 4 ? 900 : i < 5 ? 125 : 0,
        income: 0,
        count: i < 5 ? 2 : 0,
      })),
    },
    new Date("2026-12-10T12:00:00+08:00")
  );
  assert.equal(personalMonth.phase, "IN_PROGRESS");
  assert.equal(personalMonth.title, "12月消费进度");
  assert.equal(personalMonth.badge.text, "节奏偏快");
  assert.match(personalMonth.headline, /预算已用 70%/);
  // 剔除 900 羽绒服后，日常 500 / 10天 = 50/天，月末去噪推算 = 900 + 50*31 = 2450（而非 140*31=4340）
  assert.ok(personalMonth.highlights.some((h) => h.label === "月末推算" && h.text.includes("2450.00")));
  assert.ok(personalMonth.highlights.some((h) => h.label === "支出重心" && h.text.includes("奶茶零食")));
  assert.ok(personalMonth.highlights.some((h) => h.label === "大额拉升" && h.text.includes("买羽绒服")));
  assert.ok(personalMonth.tags.some((t) => t.label.includes("已过 10/31 天")));
  assert.ok(personalMonth.tags.some((t) => t.label.includes("较同期 +55.6%")));
  assert.ok(!personalMonth.tags.some((t) => t.label.includes("零消费")));
  assert.ok(personalMonth.tips.some((t) => t.includes("日均花销控制")));
  assert.ok(personalMonth.tips.some((t) => t.includes("奶茶零食")));

  // 5. 当月进行中无预算：对比上月同期（而不是拿 12 天 600 去和上月整月 3000 比说“省下 80%”）
  const inProgressSamePeriod = buildLedgerSummary(
    {
      periodType: "MONTH",
      year: 2026,
      month: 12,
      personal: true,
      totalExpense: 600,
      totalIncome: 0,
      balance: -600,
      avgExpense: 50,
      entryCount: 6,
      previousExpense: 3000,
      expenseChangePercent: -80,
      previousSamePeriodExpense: 400,
      samePeriodChangePercent: 50,
      samePeriodCompared: true,
      expenseCategories: [
        { categoryKey: "dining", categoryName: "餐饮", amount: 400, count: 4, percentage: 66.7 },
        { categoryKey: "transport", categoryName: "交通", amount: 200, count: 2, percentage: 33.3 },
      ],
      topExpenses: [{ id: 1, title: "聚餐", amount: 150, categoryName: "餐饮", entryDate: "2026-12-08" }],
      trend: Array.from({ length: 31 }, (_, i) => ({ label: `${i + 1}日`, expense: i < 6 ? 100 : 0, income: 0, count: i < 6 ? 1 : 0 })),
    },
    new Date("2026-12-12T12:00:00+08:00")
  );
  assert.equal(inProgressSamePeriod.badge.text, "进度偏快");
  assert.match(inProgressSamePeriod.headline, /较上月同期多花 ¥200\.00（\+50%）/);
  assert.ok(inProgressSamePeriod.highlights.some((h) => h.label === "同期对比" && h.text.includes("上月同期（1~12日）")));
  assert.ok(inProgressSamePeriod.highlights.some((h) => h.label === "月末推算"));
  assert.equal(
    formatExpenseComparison(
      {
        periodType: "MONTH",
        year: 2026,
        month: 12,
        totalExpense: 600,
        previousExpense: 3000,
        expenseChangePercent: -80,
        previousSamePeriodExpense: 400,
        samePeriodChangePercent: 50,
        samePeriodCompared: true,
      },
      new Date("2026-12-12T12:00:00+08:00")
    ).text,
    "较上月同期 ▲ 50%"
  );

  // 6. 已完结月份（11月）：完整复盘、整月环比、零消费天数；不强行输出垫付/AA补差
  const sharedMonth = buildLedgerSummary(
    {
      periodType: "MONTH",
      year: 2026,
      month: 11,
      personal: false,
      totalExpense: 1000,
      totalIncome: 0,
      balance: -1000,
      avgExpense: 33.33,
      entryCount: 6,
      previousExpense: 1300,
      expenseChangePercent: -23.1,
      expenseCategories: [
        { categoryKey: "dining", categoryName: "餐饮", amount: 600, count: 4, percentage: 60 },
        { categoryKey: "grocery", categoryName: "瓜果蔬菜", amount: 400, count: 2, percentage: 40 },
      ],
      memberStats: [
        { accountId: 1, displayName: "小李", role: "OWNER", expense: 700, income: 0, count: 4, expensePercentage: 70 },
        { accountId: 2, displayName: "小红", role: "MEMBER", expense: 300, income: 0, count: 2, expensePercentage: 30 },
      ],
      topExpenses: [{ id: 2, title: "聚餐", amount: 220, categoryName: "餐饮", entryDate: "2026-11-12" }],
      trend: Array.from({ length: 30 }, (_, i) => ({
        label: `${i + 1}日`,
        expense: i < 5 ? 200 : 0,
        income: 0,
        count: i < 5 ? 1 : 0,
      })),
    },
    new Date("2026-12-06T12:00:00+08:00")
  );
  assert.equal(sharedMonth.phase, "COMPLETED");
  assert.equal(sharedMonth.title, "11月账单复盘");
  assert.equal(sharedMonth.badge.text, "节流有效");
  assert.ok(sharedMonth.tags.some((t) => t.label.includes("零消费 25 天")));
  assert.ok(!sharedMonth.tags.some((t) => t.label.includes("待结差额")));
  assert.ok(!sharedMonth.highlights.some((h) => h.label === "共享对账" || h.label === "当前垫付"));
  assert.ok(sharedMonth.highlights.some((h) => h.label === "环比变化" && h.text.includes("减少 ¥300.00")));
  assert.equal(
    formatExpenseComparison(
      { periodType: "MONTH", year: 2026, month: 11, totalExpense: 1000, previousExpense: 1300, expenseChangePercent: -23.1 },
      new Date("2026-12-06T12:00:00+08:00")
    ).text,
    "较上月 ▼ 23.1%"
  );

  // 7. 已完结月份有预算且未超支：显示“预算达标”且不出现“日均可用 / 剩余天数”
  const completedBudgetMonth = buildLedgerSummary(
    {
      periodType: "MONTH",
      year: 2026,
      month: 11,
      personal: true,
      totalExpense: 1700,
      totalIncome: 0,
      avgExpense: 56.67,
      entryCount: 15,
      previousExpense: 2000,
      expenseChangePercent: -15,
      budget: {
        monthlyBudget: 2000,
        used: 1700,
        remaining: 300,
        usedPercent: 85,
        dailyAvailable: 300,
        status: "WARNING",
        categoryProgress: [],
      },
      expenseCategories: [{ categoryKey: "dining", categoryName: "餐饮", amount: 1700, count: 15, percentage: 100 }],
      trend: Array.from({ length: 30 }, (_, i) => ({ label: `${i + 1}日`, expense: i < 15 ? 113.33 : 0, income: 0, count: i < 15 ? 1 : 0 })),
    },
    new Date("2026-12-06T12:00:00+08:00")
  );
  assert.equal(completedBudgetMonth.badge.text, "预算达标");
  assert.match(completedBudgetMonth.headline, /守住预算/);
  assert.doesNotMatch(completedBudgetMonth.headline, /日均可用/);

  // 8. 共享账本按单人筛选（已完结月份）：展示该成员占账本比例，不展示全员 AA 转账建议或误提示未设预算
  const memberScoped = buildLedgerSummary(
    {
      periodType: "MONTH",
      year: 2026,
      month: 11,
      personal: false,
      selectedMemberId: 2,
      selectedMemberName: "小红",
      totalExpense: 300,
      totalIncome: 0,
      balance: -300,
      avgExpense: 10,
      entryCount: 2,
      previousExpense: 0,
      expenseChangePercent: 0,
      expenseCategories: [
        { categoryKey: "grocery", categoryName: "瓜果蔬菜", amount: 300, count: 2, percentage: 100 },
      ],
      memberStats: [
        { accountId: 1, displayName: "小李", role: "OWNER", expense: 700, income: 0, count: 4, expensePercentage: 70 },
        { accountId: 2, displayName: "小红", role: "MEMBER", expense: 300, income: 0, count: 2, expensePercentage: 30 },
      ],
      topExpenses: [{ id: 3, title: "买水果", amount: 180, categoryName: "瓜果蔬菜", entryDate: "2026-11-10" }],
      trend: Array.from({ length: 30 }, (_, i) => ({
        label: `${i + 1}日`,
        expense: i < 2 ? 150 : 0,
        income: 0,
        count: i < 2 ? 1 : 0,
      })),
    },
    new Date("2026-12-06T12:00:00+08:00")
  );
  assert.equal(memberScoped.title, "小红的11月账单复盘");
  assert.match(memberScoped.headline, /^小红11月共支出/);
  assert.ok(memberScoped.tags.some((t) => t.label === "占账本 30%"));
  assert.ok(!memberScoped.highlights.some((h) => h.label === "共享对账"));
  assert.ok(!memberScoped.tips.some((t) => t.includes("未设预算")));

  // 9. 年度视图：1月初样本少时隐藏；历史完整年度显示年度复盘
  assert.equal(
    buildLedgerSummary(
      { periodType: "YEAR", year: 2026, totalExpense: 200, entryCount: 2, expenseCategories: [{ categoryKey: "dining", categoryName: "餐饮", amount: 200, count: 2, percentage: 100 }] },
      new Date("2026-01-03T12:00:00+08:00")
    ),
    null
  );
  assert.equal(resolveStatsPeriodPhase({ periodType: "YEAR", year: 2025 }, new Date("2026-12-19T12:00:00+08:00")).phase, "COMPLETED");
});

test("二级分类树构建、自定义分类归属与大类统计聚合正确计算占比", () => {
  const customCats = [
    ...DEFAULT_EXPENSE_CATEGORIES,
    { key: "custom_night", name: "夜宵", type: "EXPENSE", parentKey: "cat_food", parentName: "餐饮", custom: true },
  ];
  assert.equal(resolveCategoryParentKey("EXPENSE", "fresh_produce", customCats), "cat_food");
  assert.equal(resolveCategoryParentKey("EXPENSE", "drink", customCats), "cat_food");
  assert.equal(resolveCategoryParentKey("EXPENSE", "custom_night", customCats), "cat_food");
  assert.equal(resolveCategoryParentKey("EXPENSE", "daily_goods", customCats), "cat_life");

  const tree = buildCategoryTree("EXPENSE", customCats);
  assert.equal(tree.length, 11);
  const foodGroup = tree.find((g) => g.key === "cat_food");
  assert.ok(foodGroup);
  assert.equal(foodGroup.name, "餐饮");
  assert.equal(foodGroup.children.length, 13);
  assert.ok(foodGroup.children.some((c) => c.key === "custom_night"));
  assert.ok(foodGroup.children.some((c) => c.key === "coffee"));
  const otherGroup = tree.find((g) => g.key === "cat_other_expense");
  assert.ok(otherGroup);
  assert.equal(otherGroup.children.length, 0);
  assert.equal(resolveCategoryParentKey("EXPENSE", "subway", customCats), "cat_travel");
  assert.equal(resolveCategoryParentKey("EXPENSE", "utilities", customCats), "cat_life");
  assert.equal(resolveCategoryParentKey("EXPENSE", "loan_repay", customCats), "cat_other_expense");

  const grouped = buildCategoryGroupStatsFallback(
    [
      { categoryKey: "dining", categoryName: "正餐外卖", amount: 200, count: 4, percentage: 40 },
      { categoryKey: "fresh_produce", categoryName: "瓜果蔬菜", amount: 100, count: 3, percentage: 20 },
      { categoryKey: "drink", categoryName: "奶茶零食", amount: 50, count: 2, percentage: 10 },
      { categoryKey: "custom_night", categoryName: "夜宵", amount: 50, count: 1, percentage: 10 },
      { categoryKey: "daily_goods", categoryName: "生活用品", amount: 100, count: 2, percentage: 20 },
    ],
    "EXPENSE",
    customCats,
  );
  assert.equal(grouped.length, 2);
  assert.equal(grouped[0].groupKey, "cat_food");
  assert.equal(grouped[0].amount, 400);
  assert.equal(grouped[0].count, 10);
  assert.equal(grouped[0].percentage, 80);
  assert.equal(grouped[0].children.length, 4);
  assert.equal(grouped[0].children[0].categoryKey, "dining");
  assert.equal(grouped[0].children[0].groupPercentage, 50);
  assert.equal(grouped[0].children[1].categoryKey, "fresh_produce");
  assert.equal(grouped[0].children[1].groupPercentage, 25);
  assert.equal(grouped[1].groupKey, "cat_life");
  assert.equal(grouped[1].percentage, 20);

  // 回归：旧版/未携带 parentKey 的扁平分类列表不能全部落入「其他支出」，必须正确映射到预设一级大类
  const legacyFlatFromServer = [
    { key: "dining", name: "餐饮", type: "EXPENSE" },
    { key: "drink", name: "奶茶零食", type: "EXPENSE" },
    { key: "fresh_produce", name: "瓜果蔬菜", type: "EXPENSE" },
    { key: "transport", name: "交通出行", type: "EXPENSE" },
    { key: "housing", name: "居家水电", type: "EXPENSE" },
    { key: "custom_yx", name: "夜宵", type: "EXPENSE", custom: true },
  ];
  const legacyTree = buildCategoryTree("EXPENSE", legacyFlatFromServer);
  assert.ok(legacyTree.length >= 4, "应正确拆分出多个预设一级大类，而不是只有其他支出");
  assert.deepEqual(
    legacyTree.find((g) => g.key === "cat_food")?.children.map((c) => c.key),
    ["dining", "drink", "fresh_produce"],
  );
  assert.equal(legacyTree.find((g) => g.key === "cat_travel")?.children[0]?.key, "transport");
  assert.equal(legacyTree.find((g) => g.key === "cat_life")?.children[0]?.key, "housing");

  // 支持自定义一级大类（即使暂未建子类也要展示）及其下挂载自定义二级子类
  const groupsWithCustom = [
    { key: "cat_food", name: "餐饮", type: "EXPENSE" },
    { key: "cat_custom_car", name: "养车", type: "EXPENSE", custom: true, iconName: "car", color: "#2563eb", bgColor: "#edf4ff" },
    { key: "cat_custom_empty", name: "育儿", type: "EXPENSE", custom: true },
    { key: "cat_other_expense", name: "其他支出", type: "EXPENSE" },
  ];
  const catsWithCustomGroup = [
    { key: "dining", name: "正餐外卖", type: "EXPENSE", parentKey: "cat_food" },
    { key: "custom_wash", name: "洗车", type: "EXPENSE", parentKey: "cat_custom_car", custom: true },
  ];
  const customTree = buildCategoryTree("EXPENSE", catsWithCustomGroup, groupsWithCustom);
  assert.equal(resolveCategoryParentKey("EXPENSE", "custom_wash", catsWithCustomGroup, groupsWithCustom), "cat_custom_car");
  assert.equal(customTree.find((g) => g.key === "cat_custom_car")?.children[0]?.key, "custom_wash");
  assert.ok(customTree.some((g) => g.key === "cat_custom_empty"), "新建但尚无子类的自定义一级大类必须可见");
});

test("水电燃气多笔勾选跳转分账时精准匹配各自输入框，不受备注和泛化分类名干扰", () => {
  const customKeyCalc = {
    id: 19,
    name: "合租水电燃",
    config: {
      fees: [
        { key: "f_w", name: "水费", emoji: "💧" },
        { key: "f_e", name: "电费", emoji: "⚡" },
        { key: "f_g", name: "燃费", emoji: "🔥" },
      ],
    },
  };

  const prefill = buildSplitPrefill(
    [
      { id: 101, title: "水", note: "12月水电燃气", categoryName: "居家水电", amount: 52.5, entryDate: "2026-12-06" },
      { id: 102, title: "交电", note: "12月水电燃气", categoryName: "居家水电", amount: 188, entryDate: "2026-12-06" },
      { id: 103, title: "天燃气", note: "12月水电燃气", categoryName: "居家水电", amount: 39.5, entryDate: "2026-12-06" },
      { id: 104, title: "12月缴费", note: "天然气补缴", categoryName: "居家水电", amount: 10.5, entryDate: "2026-12-06" },
    ],
    customKeyCalc
  );

  assert.equal(prefill.fees.f_w, "52.50");
  assert.equal(prefill.fees.f_e, "188.00");
  assert.equal(prefill.fees.f_g, "50.00");
  assert.equal(prefill.matchedCount, 4);
  assert.equal(prefill.unmatchedCount, 0);
  assert.equal(prefill.entries.length, 4);

  // 房租与宽带各自独立归位，不会串项
  const rentNetCalc = {
    id: 20,
    name: "房租宽带",
    config: {
      fees: [
        { key: "f_rent", name: "房租" },
        { key: "f_net", name: "宽带费" },
        { key: "f_prop", name: "物业费" },
      ],
    },
  };
  const rnPrefill = buildSplitPrefill(
    [
      { id: 201, title: "12月宽带", categoryName: "通讯网费", amount: 99, entryDate: "2026-12-01" },
      { id: 202, title: "小区物业", categoryName: "居家水电", amount: 150, entryDate: "2026-12-01" },
      { id: 203, title: "交房租", categoryName: "居家水电", amount: 3200, entryDate: "2026-12-01" },
    ],
    rentNetCalc
  );
  assert.equal(rnPrefill.fees.f_rent, "3200.00");
  assert.equal(rnPrefill.fees.f_net, "99.00");
  assert.equal(rnPrefill.fees.f_prop, "150.00");

  // 手动切换某笔归属后，各输入框金额即时重新汇总
  const adjusted = summarizeFeeAllocations(
    [
      { feeKey: "f_w", amount: 52.5 },
      { feeKey: "f_g", amount: 188 },
      { feeKey: "f_g", amount: 50 },
    ],
    customKeyCalc.config.fees
  );
  assert.equal(adjusted.f_w, "52.50");
  assert.equal(adjusted.f_e, "");
  assert.equal(adjusted.f_g, "238.00");
});

test("分账计算页接收记账簿跳转后按服务端最新费用项重算并将水电燃气填入对应输入框", async () => {
  const formulaHelpers = await import(`data:text/javascript;base64,${Buffer.from(
    readFileSync(new URL("../src/utils/formula.js", import.meta.url), "utf8")
  ).toString("base64")}`);
  const source = readFileSync(new URL("../src/subpackages/manage/calculator/index.vue", import.meta.url), "utf8")
    .match(/<script setup>([\s\S]*?)<\/script>/)[1]
    .replace(/^import\s[\s\S]*?from\s+["'][^"']+["'];?\s*/gm, "");

  const pendingPayload = {
    calculatorId: 9,
    year: 2026,
    month: 12,
    fees: { stale_key: "290.00" },
    entryIds: [31, 32, 33],
    entries: [
      { id: 31, title: "水费", categoryName: "居家水电", amount: 60, entryDate: "2026-12-06" },
      { id: 32, title: "电费", categoryName: "居家水电", amount: 185, entryDate: "2026-12-06" },
      { id: 33, title: "燃气", categoryName: "居家水电", amount: 45, entryDate: "2026-12-06" },
    ],
  };

  let onLoadCb = null;
  const api = {
    calculator: {
      async getById() {
        return {
          id: 9,
          name: "三人合租水电燃",
          config: {
            fees: [
              { key: "k_water", name: "水费", emoji: "💧" },
              { key: "k_electric", name: "电费", emoji: "⚡" },
              { key: "k_gas", name: "燃气费", emoji: "🔥" },
            ],
            members: [],
            rules: [{ name: "默认分账" }],
          },
        };
      },
    },
    bill: { preview: async () => [], save: async () => ({}) },
    ledger: { linkBill: async () => ({}) },
  };

  const deps = {
    ref,
    computed,
    watch,
    nextTick,
    dayjs,
    api,
    ...formulaHelpers,
    buildSplitPrefill,
    summarizeFeeAllocations,
    consumePendingSplitTransfer: (id) => (String(id) === "9" ? pendingPayload : null),
    onLoad: (cb) => { onLoadCb = cb; },
    onShow() {},
    useAppTheme: () => ({ themeClass: ref("theme-root theme-light"), themeStyle: ref({}), syncChrome() {} }),
    useRealWeChatUser: () => ({ canManageCompanions: ref(true), canCreateSharedBook: ref(true), isRealUser: ref(true), refreshClientEnv() {} }),
    useScrollCenter: () => ({ scrollLeft: ref(0), onScroll() {}, centerById() {} }),
    uni: { showToast() {}, navigateTo() {} },
    console: { error() {} },
  };

  const page = new Function(
    ...Object.keys(deps),
    `${source}\nreturn { form, ledgerAllocations, handleSingleAllocationChange, includedSourceEntryIds, isPrefilledFee };`
  )(...Object.values(deps));

  onLoadCb({ id: "9", fromLedger: "1" });
  await new Promise((r) => setTimeout(r, 20));

  assert.equal(page.form.value.fees.k_water, "60.00");
  assert.equal(page.form.value.fees.k_electric, "185.00");
  assert.equal(page.form.value.fees.k_gas, "45.00");
  assert.equal(page.isPrefilledFee("k_water"), true);
  assert.equal(page.isPrefilledFee("k_electric"), true);
  assert.equal(page.isPrefilledFee("k_gas"), true);

  // 模拟用户把第3笔（燃气 ¥45）改派到电费输入框
  page.handleSingleAllocationChange({ index: 2, feeKey: "k_electric" });
  assert.equal(page.form.value.fees.k_water, "60.00");
  assert.equal(page.form.value.fees.k_electric, "230.00");
  assert.equal(page.form.value.fees.k_gas, "");
  page.handleSingleAllocationChange({ index: 2, feeKey: EXCLUDED_FEE_KEY });
  assert.deepEqual(page.includedSourceEntryIds.value, [31, 32]);
  assert.equal(page.form.value.fees.k_electric, "185.00");
});

test("分账回写记账本：支持通用分类推断、标题生成、成员映射记忆与多对一汇总", () => {
  // 1. 分类推断：上次记忆 > 来源流水最大金额分类 > 费用关键词 > 兜底
  assert.equal(
    inferSplitSyncCategory({
      savedCategoryKey: "entertainment",
      sourceEntries: [{ categoryKey: "dining", amount: 300 }],
      fees: [{ name: "水费", amount: 100 }],
    }),
    "entertainment",
  );
  assert.equal(
    inferSplitSyncCategory({
      sourceEntries: [
        { categoryKey: "transport", amount: 40 },
        { categoryKey: "dining", amount: 320 },
      ],
    }),
    "dining",
  );
  assert.equal(
    inferSplitSyncCategory({
      fees: [{ name: "油费", amount: 300 }],
      calculatorName: "自驾拼车分账",
    }),
    "fuel_parking",
  );
  assert.equal(
    inferSplitSyncCategory({
      fees: [{ name: "景区门票", amount: 200 }],
      calculatorName: "周末露营分账",
    }),
    "entertainment",
  );
  assert.equal(
    inferSplitSyncCategory({
      fees: [{ name: "山姆拼单", amount: 120 }],
      calculatorName: "临时分摊",
    }),
    "shopping",
  );
  assert.equal(
    inferSplitSyncCategory({
      fees: [{ name: "未知杂项", amount: 120 }],
      calculatorName: "临时分摊",
    }),
    "other_expense",
  );

  // 2. 标题生成：水电燃简称 + 通用自定义费用标题
  assert.equal(
    buildSplitSyncTitle({
      month: 12,
      fees: [
        { name: "水费", amount: 100 },
        { name: "电费", amount: 220 },
        { name: "燃气费", amount: 80 },
      ],
    }),
    "12月水电燃分账",
  );
  assert.equal(
    buildSplitSyncTitle({ month: 12, fees: [{ name: "露营场地费", amount: 500 }] }),
    "12月露营场地费分账",
  );
  assert.equal(
    buildSplitSyncTitle({
      month: 12,
      fees: [{ name: "火锅", amount: 360 }, { name: "酒水", amount: 120 }],
    }),
    "12月火锅、酒水分账",
  );

  // 3. 成员映射（支持同名匹配、记忆恢复外部人员 null、以及多对一合并）
  const shares = [
    { key: "c", name: "小李", amount: 110 },
    { key: "d", name: "D室友", amount: 110 },
    { key: "e", name: "E室友", amount: 90 },
    { key: "f", name: "F室友", amount: 90 },
  ];
  const sharedBook = {
    id: 10,
    personal: false,
    members: [
      { accountId: 101, displayName: "小李", role: "OWNER" },
      { accountId: 102, displayName: "小红", role: "MEMBER" },
    ],
  };

  // 首次：同名自动命中「小李」，其余默认不计入
  const firstMap = buildInitialSplitMemberMapping({ shares, book: sharedBook, currentAccountId: 101 });
  assert.deepEqual(firstMap, { c: 101, d: null, e: null, f: null });

  // 二次：恢复上次记忆（C->101, D->102, E->null, F->101 多对一合并）
  const restored = buildInitialSplitMemberMapping({
    shares,
    book: sharedBook,
    currentAccountId: 101,
    savedMapping: { c: 101, d: 102, e: null, f: 101 },
  });
  assert.deepEqual(restored, { c: 101, d: 102, e: null, f: 101 });

  const aggregated = aggregateSplitAllocations(shares, restored);
  assert.deepEqual(aggregated, [
    { accountId: 101, amount: 200, sourceMemberNames: "小李、F室友" },
    { accountId: 102, amount: 110, sourceMemberNames: "D室友" },
  ]);
});

test("留存辅助函数：空态示例、共享场景模板、连续记账天数、保存正向反馈与第2笔轻引导", () => {
  assert.equal(EMPTY_STATE_QUICK_SAMPLES.length, 3);
  assert.equal(SHARED_BOOK_SCENE_TEMPLATES.length, 4);
  for (const s of EMPTY_STATE_QUICK_SAMPLES) {
    assert.ok(!/AI|人工智能|大模型/i.test(`${s.label}${s.text}${s.tag}`));
  }
  for (const t of SHARED_BOOK_SCENE_TEMPLATES) {
    assert.ok(LEDGER_BOOK_ICONS.includes(t.icon));
    assert.ok(!/AI|人工智能|大模型/i.test(`${t.name}${t.desc}`));
  }

  // 连续记账天数：含今日 3 天连续
  const streak1 = computeLedgerStreak(
    [
      { date: "2026-12-16", count: 1, expense: 30 },
      { date: "2026-12-17", count: 2, expense: 50 },
      { date: "2026-12-18", count: 1, expense: 20 },
    ],
    "2026-12-18",
  );
  assert.deepEqual(streak1, { streakDays: 3, recordedToday: true });

  // 今日未记但昨日连续 2 天，应保留 2 天连续记录
  const streak2 = computeLedgerStreak(
    [
      { date: "2026-12-14", count: 1, expense: 10 },
      { date: "2026-12-16", count: 1, expense: 30 },
      { date: "2026-12-17", count: 2, expense: 50 },
    ],
    "2026-12-18",
  );
  assert.deepEqual(streak2, { streakDays: 2, recordedToday: false });

  // 正向保存反馈文案
  assert.equal(
    buildSaveFeedbackMessage({ savedCount: 1, totalEntryCount: 1, streakDays: 1 }),
    "首笔记账完成",
  );
  assert.equal(
    buildSaveFeedbackMessage({
      savedCount: 2,
      totalEntryCount: 5,
      streakDays: 3,
      budget: { monthlyBudget: 3000, remaining: 1820, status: "NORMAL" },
    }),
    "已记入 2 笔 · 连续记账 3 天 · 预算还剩 ¥1820",
  );
  assert.equal(
    buildSaveFeedbackMessage({
      savedCount: 1,
      totalEntryCount: 8,
      streakDays: 0,
      budget: { monthlyBudget: 1000, remaining: -120, status: "EXCEEDED" },
    }),
    "已记 1 笔 · 预算已超 ¥120",
  );

  // 第 2 笔保存触发「添加到我的小程序」且只触发一次
  const storage = new Map();
  const prevUni = globalThis.uni;
  globalThis.uni = {
    getStorageSync: (k) => storage.get(k),
    setStorageSync: (k, v) => storage.set(k, v),
  };
  try {
    const m1 = recordLedgerSaveMilestone(1, 1);
    assert.equal(m1.shouldShowAddMyMpTip, false);
    const m2 = recordLedgerSaveMilestone(1, 2);
    assert.equal(m2.shouldShowAddMyMpTip, true);
    const m3 = recordLedgerSaveMilestone(1, 3);
    assert.equal(m3.shouldShowAddMyMpTip, false);

    assert.equal(isNudgeDismissed("budget_nudge"), false);
    dismissNudge("budget_nudge");
    assert.equal(isNudgeDismissed("budget_nudge"), true);
  } finally {
    globalThis.uni = prevUni;
  }

  // 埋点属性脱敏：剥离敏感明文字段，仅保留合法结构化属性
  assert.deepEqual(
    sanitizeAnalyticsProps({
      scene: 1001,
      channel: "TEXT",
      ok: true,
      durationMs: 650,
      note: "不应上报",
      rawInput: "买咖啡25",
      title: "隐私标题",
      openid: "secret",
    }),
    { scene: 1001, channel: "TEXT", ok: true, durationMs: 650 },
  );
});

test("微信一次性订阅辅助函数正确格式化时间、统计授权结果并同步触发弹窗", async () => {
  const {
    DEFAULT_DAILY_TEMPLATE_ID,
    DEFAULT_PARTNER_TEMPLATE_ID,
    formatRemindTime,
    normalizeSubscribeResults,
    countAcceptedTemplates,
    requestWechatSubscribe,
  } = await import("../src/utils/reminders.js");

  assert.equal(DEFAULT_DAILY_TEMPLATE_ID, "CvUvTT4ecdTn-vAZBYq-Y16NoxGlmdqeHrpr9fmg7Us");
  assert.equal(DEFAULT_PARTNER_TEMPLATE_ID, "1I4jZoiqd5arV8BkgsoM4URgmFb47hg3tqXfY37wzJA");
  assert.equal(formatRemindTime(21, 5), "21:05");
  assert.equal(formatRemindTime(8, 0), "08:00");

  const normalized = normalizeSubscribeResults(
    {
      errMsg: "requestSubscribeMessage:ok",
      [DEFAULT_DAILY_TEMPLATE_ID]: "accept",
      [DEFAULT_PARTNER_TEMPLATE_ID]: "reject",
    },
    [DEFAULT_DAILY_TEMPLATE_ID, DEFAULT_PARTNER_TEMPLATE_ID],
  );
  assert.deepEqual(normalized, {
    [DEFAULT_DAILY_TEMPLATE_ID]: "accept",
    [DEFAULT_PARTNER_TEMPLATE_ID]: "reject",
  });
  assert.equal(countAcceptedTemplates(normalized, [DEFAULT_DAILY_TEMPLATE_ID, DEFAULT_PARTNER_TEMPLATE_ID]), 1);

  const prevUni = globalThis.uni;
  let capturedIds = null;
  globalThis.uni = {
    requestSubscribeMessage: ({ tmplIds, success }) => {
      capturedIds = tmplIds;
      success({
        errMsg: "requestSubscribeMessage:ok",
        [DEFAULT_DAILY_TEMPLATE_ID]: "accept",
        [DEFAULT_PARTNER_TEMPLATE_ID]: "accept",
      });
    },
  };
  try {
    const res = await requestWechatSubscribe([DEFAULT_DAILY_TEMPLATE_ID, DEFAULT_PARTNER_TEMPLATE_ID]);
    assert.equal(res.ok, true);
    assert.deepEqual(capturedIds, [DEFAULT_DAILY_TEMPLATE_ID, DEFAULT_PARTNER_TEMPLATE_ID]);
    assert.equal(countAcceptedTemplates(res.results, capturedIds), 2);
  } finally {
    globalThis.uni = prevUni;
  }
});

test("百笔账单去分账时按费用类型智能归类汇总，未识别项进入待确认不污染首项，且支持归类记忆", () => {
  const coupleCalc = {
    id: 301,
    name: "同居生活费",
    config: {
      fees: [
        { key: "rent", name: "房租", emoji: "🏠" },
        { key: "utility", name: "水电", emoji: "⚡" },
        { key: "grocery", name: "买菜", emoji: "🥬" },
        { key: "dining", name: "餐费", emoji: "🍜" },
        { key: "taxi", name: "打车", emoji: "🚕" },
      ],
    },
  };

  // 构造 120 笔混合账单：1 笔房租 + 1 笔水电 + 50 笔买菜 + 40 笔餐费 + 25 笔打车 + 3 笔无法直接匹配的待确认项
  const entries = [
    { id: 1, title: "11月房租", categoryName: "房租物业", amount: 2400, entryDate: "2026-11-01", accountId: 2, recorderName: "阿辰" },
    { id: 2, title: "水电费", categoryName: "水电燃气", amount: 280, entryDate: "2026-11-02", accountId: 2, recorderName: "阿辰" },
  ];
  let nextId = 3;
  for (let i = 0; i < 50; i++) {
    entries.push({
      id: nextId++,
      title: `蔬菜生鲜${i + 1}`,
      categoryName: "买菜生鲜",
      amount: 22,
      entryDate: "2026-11-10",
      accountId: i % 2 === 0 ? 1 : 2,
      recorderName: i % 2 === 0 ? "小满" : "阿辰",
    });
  }
  for (let i = 0; i < 40; i++) {
    entries.push({
      id: nextId++,
      title: `周末火锅${i + 1}`,
      categoryName: "正餐外卖",
      amount: 32.5,
      entryDate: "2026-11-15",
      accountId: 1,
      recorderName: "小满",
    });
  }
  for (let i = 0; i < 25; i++) {
    entries.push({
      id: nextId++,
      title: `打车回家${i + 1}`,
      categoryName: "打车出行",
      amount: 20.8,
      entryDate: "2026-11-20",
      accountId: 2,
      recorderName: "阿辰",
    });
  }
  // 3 笔未识别杂项（不应被偷偷塞进“房租”）
  entries.push(
    { id: nextId++, title: "山姆收纳箱", categoryName: "家居百货", amount: 88, entryDate: "2026-11-21", accountId: 1, recorderName: "小满" },
    { id: nextId++, title: "感冒灵", categoryName: "看病买药", amount: 35, entryDate: "2026-11-22", accountId: 1, recorderName: "小满" },
    { id: nextId++, title: "绿植花盆", categoryName: "其他支出", amount: 47, entryDate: "2026-11-23", accountId: 2, recorderName: "阿辰" },
  );

  const prefill = buildSplitPrefill(entries, coupleCalc, { feeMemory: {} });
  assert.equal(prefill.allocations.length, 120);
  assert.equal(prefill.matchedCount, 117);
  assert.equal(prefill.unmatchedCount, 3);
  // 房租严格保持 2400，不被 3 笔未识别项（170 元）污染！
  assert.equal(prefill.fees.rent, "2400.00");
  assert.equal(prefill.fees.utility, "280.00");
  assert.equal(prefill.fees.grocery, "1100.00");
  assert.equal(prefill.fees.dining, "1300.00");
  assert.equal(prefill.fees.taxi, "520.00");
  assert.equal(prefill.assignedAmount, 5600);
  assert.equal(prefill.unassignedAmount, 170);

  const grouped = groupFeeAllocations(prefill.allocations, coupleCalc.config.fees);
  assert.equal(grouped.activeFeeGroups.length, 5);
  assert.equal(grouped.includedCount, 117);
  assert.equal(grouped.includedAmount, 5600);
  assert.equal(grouped.unassignedGroup.count, 3);
  assert.equal(grouped.unassignedGroup.amount, 170);

  // 用户手动将“山姆收纳箱”归入“买菜”并记住习惯，将另外 2 笔设为“本次不分”
  const storage = new Map();
  const prevUni = globalThis.uni;
  globalThis.uni = {
    getStorageSync: (k) => storage.get(k),
    setStorageSync: (k, v) => storage.set(k, v),
  };
  try {
    saveFeeMatchMemory(301, "山姆收纳箱", "grocery");
    const mem = loadFeeMatchMemory(301);
    assert.equal(mem["山姆收纳箱"], "grocery");

    // 下次同标题账单直接自动归入“买菜”
    const nextPrefill = buildSplitPrefill(
      [{ id: 999, title: "山姆收纳箱", categoryName: "家居百货", amount: 88, entryDate: "2026-12-01" }],
      coupleCalc,
    );
    assert.equal(nextPrefill.matchedCount, 1);
    assert.equal(nextPrefill.fees.grocery, "88.00");
  } finally {
    globalThis.uni = prevUni;
  }

  // 验证排除项与待确认项不会计入 summarizeFeeAllocations
  const updatedAlloc = prefill.allocations.map((a) =>
    a.feeKey === UNASSIGNED_FEE_KEY ? { ...a, feeKey: EXCLUDED_FEE_KEY, feeName: "本次不分" } : a
  );
  const resummarized = summarizeFeeAllocations(updatedAlloc, coupleCalc.config.fees);
  assert.equal(resummarized.rent, "2400.00");
  assert.equal(resummarized[EXCLUDED_FEE_KEY], undefined);
});

test("共享账本混合垫付自动识别每人已垫总额，并结合按收入比例分账直接算出净转账指引", async () => {
  const { computeTransfersPreview } = await import("../src/utils/formula.js");

  const calculatorMembers = [
    { key: "m_xm", name: "小满", emoji: "👧" },
    { key: "m_ac", name: "阿辰", emoji: "👦" },
  ];
  const allocations = [
    { entryId: 1, title: "房租", amount: 2400, feeKey: "rent", accountId: 102, recorderName: "阿辰" },
    { entryId: 2, title: "水电", amount: 280, feeKey: "utility", accountId: 102, recorderName: "阿辰" },
    { entryId: 3, title: "买菜批次A", amount: 1100, feeKey: "grocery", accountId: 101, recorderName: "小满" },
    { entryId: 4, title: "聚餐火锅", amount: 1300, feeKey: "dining", accountId: 101, recorderName: "小满" },
    { entryId: 5, title: "打车A", amount: 380, feeKey: "taxi", accountId: 101, recorderName: "小满" },
    { entryId: 6, title: "打车B", amount: 140, feeKey: "taxi", accountId: 102, recorderName: "阿辰" },
    // 待确认项不应计入已垫总额
    { entryId: 7, title: "待确认杂项", amount: 99, feeKey: UNASSIGNED_FEE_KEY, accountId: 101, recorderName: "小满" },
  ];

  const inferred = inferCalculatorPaidAmounts({
    allocations,
    calculatorMembers,
  });
  assert.equal(inferred.unmatchedEntryCount, 0);
  assert.equal(inferred.matchedEntryCount, 6);
  assert.equal(inferred.paidAmounts.m_xm, 2780);
  assert.equal(inferred.paidAmounts.m_ac, 2820);

  // 按 2:5 收入比例分账（总 5600：小满应担 1600，阿辰应担 4000）
  const shares = [
    {
      key: "m_xm",
      name: "小满",
      amount: 1600,
      details: [{ label: "餐费", sourceKey: "dining", amount: 371.43 }],
    },
    {
      key: "m_ac",
      name: "阿辰",
      amount: 4000,
      details: [{ label: "餐费", sourceKey: "dining", amount: 928.57 }],
    },
  ];
  const transfers = computeTransfersPreview(shares, [], null, inferred.paidAmounts);
  assert.equal(transfers.length, 1);
  assert.equal(transfers[0].fromName, "阿辰");
  assert.equal(transfers[0].toName, "小满");
  assert.equal(transfers[0].amount, 1180);

  // 提取各费用项的成员实担矩阵 + 验证日期分组与月度清算按分账后实担计算
  const feeAlloc = buildPerFeeMemberAllocations(
    shares,
    { m_xm: 101, m_ac: 102 },
    [{ key: "dining", name: "餐费" }],
  );
  assert.deepEqual(feeAlloc, { dining: { "101": 371.43, "102": 928.57 } });

  const dayGroups = groupEntriesByDate([
    { id: 10, title: "火锅", type: "EXPENSE", amount: 236, effectiveAmount: 67.43, entryDate: "2026-11-18" },
  ]);
  assert.equal(dayGroups[0].expense, 67.43);

  const settlement = computeAaSettlement([
    { accountId: 102, displayName: "阿辰", role: "MEMBER", expense: 4000, paidExpense: 2820 },
    { accountId: 101, displayName: "小满", role: "OWNER", expense: 1600, paidExpense: 2780 },
  ]);
  assert.equal(settlement.transfers.length, 1);
  assert.equal(settlement.transfers[0].fromName, "阿辰");
  assert.equal(settlement.transfers[0].toName, "小满");
  assert.equal(settlement.transfers[0].amount, 1180);
});

test("按比例分账已平账时不再五五开，未保存历史账单的实担记录也不会入选未分账列表", () => {
  const summary = computeAaSettlement([
    { accountId: 1, expense: 4000, paidExpense: 4000, hasSplitShares: true },
    { accountId: 2, expense: 1600, paidExpense: 1600, hasSplitShares: true },
  ]);
  assert.deepEqual(summary.transfers, []);
  const pending = selectMonthlySettlementEntries([
    { id: 1, type: "EXPENSE", amount: 900, splitSynced: true },
    { id: 2, type: "EXPENSE", amount: 120, splitShares: [{ accountId: 1, amount: 120 }] },
    { id: 3, type: "EXPENSE", amount: 37.5 },
  ]);
  assert.deepEqual(pending.entries.map(e => e.id), [3]);
  assert.equal(pending.totalAmount, 37.5);
});

test("个人回写保留免摊费用的零额映射，不把同伴单独承担的金额摊给自己", () => {
  const mapped = buildPerFeeMemberAllocations([
    { key: "a", details: [{ sourceKey: "food", amount: 65 }] },
    { key: "b", details: [{ sourceKey: "food", amount: 35 }, { sourceKey: "drink", amount: 50 }] },
  ], { a: 101, b: null }, [{ key: "food" }, { key: "drink" }]);
  assert.deepEqual(mapped, { food: { 101: 65 }, drink: {} });
});

test("攒钱荷包视觉图标、独立双隐私小眼睛持久化与月度结算自动排除荷包支取", () => {
  assert.ok(getSvgIconDataUri("eye", "#5a7c9a").startsWith("data:image/svg+xml;base64,"));
  assert.ok(getSvgIconDataUri("eye-off", "#d64580").startsWith("data:image/svg+xml;base64,"));
  assert.ok(getSvgIconDataUri("piggy-bank", "#d64580").startsWith("data:image/svg+xml;base64,"));
  assert.ok(getSvgIconDataUri("budget-pie", "#d64580").startsWith("data:image/svg+xml;base64,"));
  assert.ok(getSvgIconDataUri("wallet-purse", "#d64580").startsWith("data:image/svg+xml;base64,"));
  assert.ok(WALLET_ICON_OPTIONS.length >= 8);
  assert.equal(getWalletVisual("travel", "teal").color, WALLET_COLOR_THEMES.teal.color);
  assert.equal(getWalletVisual("piggy-bank", "teal").icon, "wallet-purse");
  assert.equal(getWalletVisual("unknown_icon", "unknown_color").icon, "wallet-purse");

  // 独立双隐私小眼睛互不影响
  const store = new Map();
  const prevUni = globalThis.uni;
  globalThis.uni = {
    getStorageSync: (k) => store.get(k),
    setStorageSync: (k, v) => store.set(k, v),
  };
  try {
    assert.equal(isSummaryPrivacyHidden(), false);
    assert.equal(isWalletPrivacyHidden(), false);
    setWalletPrivacyHidden(true);
    assert.equal(isWalletPrivacyHidden(), true);
    assert.equal(isSummaryPrivacyHidden(), false);
    assert.equal(formatMaskedMoney(3200, isWalletPrivacyHidden()), "****");
    assert.equal(formatMaskedMoney(1860.5, isSummaryPrivacyHidden()), "¥1860.50");
    setSummaryPrivacyHidden(true);
    assert.equal(formatMaskedMoney(1860.5, isSummaryPrivacyHidden(), "+¥"), "****");
  } finally {
    globalThis.uni = prevUni;
  }

  // 月度结算待分账列表自动跳过荷包支取的消费
  const pending = selectMonthlySettlementEntries([
    { id: 1, type: "EXPENSE", amount: 200, walletId: 9, walletName: "旅游基金" },
    { id: 2, type: "EXPENSE", amount: 68 },
  ]);
  assert.deepEqual(pending.entries.map((e) => e.id), [2]);
  assert.equal(pending.totalAmount, 68);
});

test("封面图工具支持云链接缓存解析与自定义裁剪尺寸透传", async () => {
  const { resolveCloudImageUrl, chooseCardBackground } = await import("../src/utils/uploadImage.js");
  let tempCalls = 0;
  let navigatedUrl = "";
  let directPath = "";
  const prevWx = globalThis.wx;
  const prevUni = globalThis.uni;
  globalThis.wx = {
    cloud: {
      getTempFileURL: ({ fileList, success }) => {
        tempCalls++;
        success({ fileList: [{ tempFileURL: `https://cdn.example.com/${fileList[0].slice(8)}` }] });
      },
    },
  };
  globalThis.uni = {
    chooseImage: ({ success }) => success({ tempFilePaths: ["/tmp/demo.jpg"] }),
    showModal: ({ success }) => success({ confirm: true }),
    navigateTo: ({ url }) => { navigatedUrl = url; },
    showToast() {},
  };
  try {
    assert.equal(await resolveCloudImageUrl("https://cdn.example.com/a.jpg"), "https://cdn.example.com/a.jpg");
    const u1 = await resolveCloudImageUrl("cloud://env/wallet-backgrounds/1.jpg");
    const u2 = await resolveCloudImageUrl("cloud://env/wallet-backgrounds/1.jpg");
    assert.equal(u1, u2);
    assert.equal(tempCalls, 1);

    chooseCardBackground({
      cardType: "book:9",
      cropWidth: 640,
      cropHeight: 260,
      onDirectSelected: (p) => { directPath = p; },
    });
    assert.ok(navigatedUrl.includes("/subpackages/manage/imageCrop/index"));
    assert.ok(navigatedUrl.includes("cardType=book%3A9"));
    assert.ok(navigatedUrl.includes("width=640"));
    assert.ok(navigatedUrl.includes("height=260"));
    assert.equal(directPath, "");

    globalThis.uni.showModal = ({ success }) => success({ confirm: false });
    chooseCardBackground({
      cardType: "wallet:3",
      onDirectSelected: (p) => { directPath = p; },
    });
    assert.equal(directPath, "/tmp/demo.jpg");
  } finally {
    globalThis.wx = prevWx;
    globalThis.uni = prevUni;
  }
});

test("全站 21 套主题引擎包含 12 浅色与 9 暗夜玻璃，支持本地持久化、云端回填与微信状态栏同步", async () => {
  const {
    APP_THEMES,
    DEFAULT_THEME_KEY,
    applyAppTheme,
    buildThemeCssVars,
    getStoredThemeKey,
    getThemeByKey,
    hydrateThemeFromAccount,
    resetThemeSessionState,
    resolveThemeIconColor,
    resolveThemePosterPalette,
    useAppTheme,
  } = await import("../src/utils/theme.js");

  resetThemeSessionState();
  assert.equal(APP_THEMES.length, 21);
  assert.equal(APP_THEMES.filter((t) => !t.isDark).length, 12);
  assert.equal(APP_THEMES.filter((t) => t.isDark).length, 9);
  for (const t of APP_THEMES) {
    assert.match(t.navBg, /^#[0-9a-f]{6}$/i);
    assert.match(t.tabBg, /^#[0-9a-f]{6}$/i);
    assert.match(t.tabColor, /^#[0-9a-f]{6}$/i);
    assert.match(t.tabSelected, /^#[0-9a-f]{6}$/i);
    assert.ok(t.navFront === "#000000" || t.navFront === "#ffffff");
  }

  const store = new Map();
  let lastNav = null;
  let lastTab = null;
  const tabItemUpdates = [];
  let syncedRemoteKey = "";
  const prevUni = globalThis.uni;
  globalThis.uni = {
    getStorageSync: (k) => store.get(k),
    setStorageSync: (k, v) => store.set(k, v),
    setNavigationBarColor: (opts) => { lastNav = opts; },
    setTabBarStyle: (opts) => { lastTab = opts; },
    setTabBarItem: (opts) => { tabItemUpdates.push(opts); },
  };
  try {
    assert.equal(getThemeByKey("non-existent").key, DEFAULT_THEME_KEY);
    const { themeKey, isDarkTheme, themeClass, selectTheme } = useAppTheme();

    // 首次登录从云端回填生效
    hydrateThemeFromAccount({ themeKey: "ink-porcelain" });
    assert.equal(themeKey.value, "ink-porcelain");
    assert.equal(isDarkTheme.value, false);
    assert.equal(lastNav.frontColor, "#000000");

    // 用户主动切换主题后，旧账号缓存再次 hydrate 不能回滚主题，并同步底部 5 个 Tab 激活图标
    tabItemUpdates.length = 0;
    await selectTheme("polar-aurora", async (k) => { syncedRemoteKey = k; }, { includeTabBar: true });
    assert.equal(themeKey.value, "polar-aurora");
    assert.equal(isDarkTheme.value, true);
    assert.equal(themeClass.value, "theme-root theme-dark");
    assert.equal(getStoredThemeKey(), "polar-aurora");
    assert.equal(syncedRemoteKey, "polar-aurora");
    assert.equal(lastNav.frontColor, "#ffffff");
    assert.equal(lastTab.borderStyle, "black");
    assert.equal(tabItemUpdates.length, 5);
    assert.equal(tabItemUpdates[0].selectedIconPath, "https://image.higheq.top/cost-sharing/tabbar/c/34d399_home.png");
    assert.equal(tabItemUpdates[1].selectedIconPath, "https://image.higheq.top/cost-sharing/tabbar/c/34d399_ledger.png");
    assert.equal(tabItemUpdates[4].iconPath, "https://image.higheq.top/cost-sharing/tabbar/c/7ba39b_mine.png");

    // 图标颜色自动映射主题强调色与暗夜浅灰
    assert.equal(resolveThemeIconColor("#ff6b9d", "summer-sun"), "#ea580c");
    assert.equal(resolveThemeIconColor("#5a7c9a", "cosmic-nebula"), "#cbd5e1");
    assert.equal(resolveThemeIconColor("#ffffff", "cosmic-nebula"), "#ffffff");

    hydrateThemeFromAccount({ themeKey: "mint-sakura" });
    assert.equal(themeKey.value, "polar-aurora");
    assert.equal(getStoredThemeKey(), "polar-aurora");

    const vars = buildThemeCssVars("obsidian-gold");
    assert.ok(vars.background.includes("#0d0c0a"));
    assert.ok(vars["--theme-bg"].includes("#0d0c0a"));
    assert.equal(vars["--theme-accent-solid"], "#e5b857");

    // 导出长图/分享海报色板严格跟随浅色与暗夜主题
    const darkPalette = resolveThemePosterPalette("obsidian-gold");
    assert.equal(darkPalette.isDark, true);
    assert.equal(darkPalette.bg0, "#0d0c0a");
    assert.equal(darkPalette.accent, "#e5b857");
    assert.equal(darkPalette.cardBg, "rgba(26, 22, 17, 0.86)");

    const lightPalette = resolveThemePosterPalette("ocean-tide");
    assert.equal(lightPalette.isDark, false);
    assert.equal(lightPalette.bg0, "#0284c7");
    assert.equal(lightPalette.accent, "#0284c7");

    applyAppTheme(DEFAULT_THEME_KEY, { persist: true, includeTabBar: false });
    resetThemeSessionState();
  } finally {
    globalThis.uni = prevUni;
  }
});

test("formatDateISO 同时支持 (year, month, day) 与 Date 实例，防止首页快捷记账生成非法日期", () => {
  assert.equal(formatDateISO(2026, 12, 23), "2026-12-23");
  assert.equal(formatDateISO(2026, 1, 5), "2026-01-05");
  assert.equal(formatDateISO(new Date(2026, 11, 23, 12, 39, 24)), "2026-12-23");
  assert.equal(formatDateISO(new Date(2026, 0, 5, 8, 0, 0)), "2026-01-05");
  assert.equal(formatDateISO(new Date("invalid")), "");
});

test("resolveDayRollover 正确处理小程序保活跨天与跨月，避免记账默认日期停在昨天或上个月", () => {
  assert.equal(getLocalTodayISO(new Date(2027, 0, 2, 10, 0, 0)), "2027-01-02");

  // 1. 同日不触发变更，保留用户已选日期筛选
  const sameDay = resolveDayRollover({
    previousTodayISO: "2027-01-02",
    currentYear: 2027,
    currentMonth: 1,
    selectedDate: "2027-01-01",
    nowInput: new Date(2027, 0, 2, 18, 30, 0),
  });
  assert.equal(sameDay.changedDay, false);
  assert.equal(sameDay.todayISO, "2027-01-02");
  assert.equal(sameDay.selectedDate, "2027-01-01");

  // 2. 跨天（1月1日 -> 1月2日）：刷新 todayISO 并清空昨日日期筛选
  const nextDay = resolveDayRollover({
    previousTodayISO: "2027-01-01",
    currentYear: 2027,
    currentMonth: 1,
    selectedDate: "2027-01-01",
    nowInput: new Date(2027, 0, 2, 9, 0, 0),
  });
  assert.equal(nextDay.changedDay, true);
  assert.equal(nextDay.todayISO, "2027-01-02");
  assert.equal(nextDay.year, 2027);
  assert.equal(nextDay.month, 1);
  assert.equal(nextDay.selectedDate, "");

  // 3. 跨月跨年（2026-12-31 -> 2027-01-02）：原本停留在旧当月时自动切到新月份
  const nextMonth = resolveDayRollover({
    previousTodayISO: "2026-12-31",
    currentYear: 2026,
    currentMonth: 12,
    selectedDate: "",
    nowInput: new Date(2027, 0, 2, 9, 0, 0),
  });
  assert.equal(nextMonth.changedDay, true);
  assert.equal(nextMonth.todayISO, "2027-01-02");
  assert.equal(nextMonth.year, 2027);
  assert.equal(nextMonth.month, 1);

  // 4. 用户主动停留在历史月份（2026-10）跨天后：更新 todayISO 但尊重历史月份视图
  const historyMonth = resolveDayRollover({
    previousTodayISO: "2027-01-01",
    currentYear: 2026,
    currentMonth: 10,
    selectedDate: "",
    nowInput: new Date(2027, 0, 2, 9, 0, 0),
  });
  assert.equal(historyMonth.changedDay, true);
  assert.equal(historyMonth.todayISO, "2027-01-02");
  assert.equal(historyMonth.year, 2026);
  assert.equal(historyMonth.month, 10);

  // 5. 核心记账/首页/荷包页面均改为响应式 todayISO，禁止写死静态常量
  const ledgerSrc = readFileSync(new URL("../src/pages/ledger/index.vue", import.meta.url), "utf8");
  const overviewSrc = readFileSync(new URL("../src/pages/overview/index.vue", import.meta.url), "utf8");
  const walletSrc = readFileSync(new URL("../src/subpackages/manage/wallet/detail.vue", import.meta.url), "utf8");
  assert.match(ledgerSrc, /const todayISO = ref\(getLocalTodayISO\(\)\)/);
  assert.match(overviewSrc, /const todayISO = ref\(formatDateISO\(new Date\(\)\)\)/);
  assert.match(walletSrc, /const todayISO = ref\(dayjs\(\)\.format\("YYYY-MM-DD"\)\)/);

  // 6. 记账簿原地编辑保存时保留已展开的 visibleEntryLimit，不截断回 40 条导致列表跳回月中
  assert.match(ledgerSrc, /const loadMonthData = async \(\{ resetLimit = false, ensureEntryId = null \} = \{\}\) =>/);
  assert.match(ledgerSrc, /loadMonthData\(\{ resetLimit: bookSwitched, ensureEntryId: isEdit \? editedId : null \}\)/);
});
