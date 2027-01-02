import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";

import {
  NO_SPEND_REASON_OPTIONS,
  getNoSpendDateEligibility,
  getNoSpendReasonLabel,
  resolveThemeCheckinPersona,
} from "../src/utils/noSpendCheckin.js";
import { buildCalendarGrid, computeLedgerStreak } from "../src/utils/ledger.js";
import { normalizeOverviewResponse } from "../src/utils/homeLayout.js";

test("无消费补卡日期窗口严格限定为今天及近 3 天", () => {
  const today = "2026-12-27";
  assert.equal(getNoSpendDateEligibility("2026-12-27", today).eligible, true);
  assert.equal(getNoSpendDateEligibility("2026-12-27", today).isToday, true);
  assert.equal(getNoSpendDateEligibility("2026-12-26", today).eligible, true);
  assert.equal(getNoSpendDateEligibility("2026-12-25", today).eligible, true);
  assert.equal(getNoSpendDateEligibility("2026-12-24", today).eligible, true);
  assert.equal(getNoSpendDateEligibility("2026-12-23", today).eligible, false);
  assert.equal(getNoSpendDateEligibility("2026-12-28", today).eligible, false);
});

test("主题人物鼓励体系按主题自动匹配专属人设与里程碑语料", () => {
  const puppy = resolveThemeCheckinPersona({
    themeKey: "official-line-puppy",
    fabImageUrl: "https://image.higheq.top/cost-sharing/official-themes/line-puppy/fab.png",
    themeName: "线条小狗",
    streakDays: 7,
    monthNoSpendDays: 2,
  });
  assert.match(puppy.personaName, /线条小狗/);
  assert.match(puppy.quotes[0], /连续坚持 7 天/);
  assert.equal(puppy.avatarUrl, "https://image.higheq.top/cost-sharing/official-themes/line-puppy/fab.png");

  const maruko = resolveThemeCheckinPersona({
    themeKey: "official-maruko-sakura",
    themeName: "樱桃小丸子",
    isMakeup: true,
  });
  assert.match(maruko.personaName, /樱桃小丸子/);
  assert.match(maruko.quotes[0], /补打无消费卡成功/);

  const fallback = resolveThemeCheckinPersona({ themeKey: "mint-sakura" });
  assert.ok(fallback.quotes.length >= 3);
  assert.equal(NO_SPEND_REASON_OPTIONS.length, 4);
  assert.equal(getNoSpendReasonLabel("home"), "🏠 宅家充电");
});

test("日历网格与连续记账天数正确融合无消费打卡日", () => {
  const summaries = [
    { date: "2026-12-25", expense: 20, income: 0, count: 1 },
    { date: "2026-12-26", expense: 35, income: 0, count: 2 },
  ];
  const checkins = [
    { date: "2026-12-24", day: 24, reasonTag: "cook" },
    { date: "2026-12-27", day: 27, reasonTag: "home" },
  ];

  const cells = buildCalendarGrid(2026, 12, summaries, "2026-12-27", checkins);
  const c24 = cells.find((c) => !c.empty && c.date === "2026-12-24");
  const c27 = cells.find((c) => !c.empty && c.date === "2026-12-27");
  const c26 = cells.find((c) => !c.empty && c.date === "2026-12-26");
  assert.equal(c24.isNoSpend, true);
  assert.equal(c24.noSpendReasonTag, "cook");
  assert.equal(c27.isNoSpend, true);
  assert.equal(c26.isNoSpend, false);

  const streak = computeLedgerStreak(summaries, "2026-12-27", checkins);
  assert.equal(streak.recordedToday, true);
  assert.equal(streak.streakDays, 4);
});

test("normalizeOverviewResponse 保留无消费打卡与连续天数状态字段", () => {
  const ov = normalizeOverviewResponse({
    ledgerDaysCount: 54,
    streakDays: 12,
    todayNoSpendCheckedIn: true,
    todayNoSpendReasonTag: "restraint",
    monthNoSpendDays: 4,
  });
  assert.equal(ov.ledgerDaysCount, 54);
  assert.equal(ov.streakDays, 12);
  assert.equal(ov.todayNoSpendCheckedIn, true);
  assert.equal(ov.todayNoSpendReasonTag, "restraint");
  assert.equal(ov.monthNoSpendDays, 4);
});

test("首页只在坚持记账卡片内露出入口，记账页与统计页集成完整", () => {
  const overviewSrc = fs.readFileSync(path.resolve("src/pages/overview/index.vue"), "utf8");
  const ledgerSrc = fs.readFileSync(path.resolve("src/pages/ledger/index.vue"), "utf8");
  const statsSrc = fs.readFileSync(path.resolve("src/pages/statistics/index.vue"), "utf8");

  assert.match(overviewSrc, /NoSpendCheckinModal/);
  assert.match(overviewSrc, /cd-nospend-pill/);
  assert.match(overviewSrc, /isStreakCountdownSlide/);
  assert.match(overviewSrc, /mode === 'streak'/);
  assert.match(ledgerSrc, /nospend-today-card/);
  assert.match(ledgerSrc, /cal-nospend/);
  assert.match(ledgerSrc, /补打无消费/);
  assert.match(statsSrc, /nospend-stat-strip/);
  assert.match(statsSrc, /stats\.noSpendDays/);
  assert.match(ledgerSrc, /api\.ledger\.checkinNoSpend\(\{\s*date:\s*targetDate,\s*bookId\s*\}\)/);
  assert.match(ledgerSrc, /api\.ledger\.cancelNoSpendCheckin\(date \|\| (?:todayISO(?:\.value)?|currentToday),\s*bookId\)/);
  assert.match(overviewSrc, /api\.ledger\.checkinNoSpend\(\{\s*date:\s*todayStr,\s*bookId\s*\}\)/);
  assert.match(overviewSrc, /api\.ledger\.cancelNoSpendCheckin\(date,\s*bookId\)/);
});
