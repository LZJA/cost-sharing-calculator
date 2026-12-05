import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { ref, computed, watch, nextTick } from "vue";
import dayjs from "dayjs";
import {
  buildCalendarGrid,
  buildSplitPrefill,
  groupEntriesByDate,
  formatCompactMoney,
} from "../src/utils/ledger.js";
import { getSvgIconDataUri, getCategoryVisual } from "../src/utils/icons.js";

test("SVG 图标库生成合法 Base64 Data URI 并支持动态换色与分类主题映射", () => {
  const activeUri = getSvgIconDataUri("calendar", "#ff6b9d");
  assert.ok(activeUri.startsWith("data:image/svg+xml;base64,"));
  const decoded = Buffer.from(activeUri.split(",")[1], "base64").toString("utf8");
  assert.match(decoded, /<svg xmlns="http:\/\/www\.w3\.org\/2000\/svg" width="24" height="24" viewBox="0 0 24 24"/);
  assert.ok(decoded.includes('stroke="#ff6b9d"'));

  const dining = getCategoryVisual("dining");
  assert.equal(dining.icon, "dining");
  assert.match(dining.color, /^#[0-9a-f]{6}$/i);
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

test("记账流水按日期分组，正确计算每日支出与收入小计并标注今天", () => {
  const groups = groupEntriesByDate(
    [
      { id: 1, entryDate: "2026-12-05", type: "EXPENSE", amount: 28, title: "咖啡" },
      { id: 2, entryDate: "2026-12-05", type: "INCOME", amount: 500, title: "报销" },
      { id: 3, entryDate: "2026-12-04", type: "EXPENSE", amount: 99.5, title: "买菜" },
    ],
    "2026-12-05"
  );
  assert.equal(groups.length, 2);
  assert.match(groups[0].label, /今天/);
  assert.equal(groups[0].expense, 28);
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
    readFileSync(new URL("../src/utils/ruleEditor.js", import.meta.url), "utf8")
  ).toString("base64")}`);

  const script = readFileSync(new URL("../src/pages/calculator/edit.vue", import.meta.url), "utf8")
    .match(/<script setup>([\s\S]*?)<\/script>/)[1]
    .replace(/^import\s[\s\S]*?from\s+["'][^"']+["'];?\s*/gm, "");

  const deps = {
    ref, computed, watch, nextTick, dayjs,
    ...formulaHelpers, ...ruleHelpers,
    api: {},
    uni: { showToast() {}, pageScrollTo() {}, showModal() {} },
    onLoad() {}, onMounted() {}, onShow() {},
    createVoiceRecorder: () => null,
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
