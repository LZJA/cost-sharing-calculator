import test from "node:test";
import assert from "node:assert/strict";

import {
  buildCardSlides,
  computeCountdownDisplay,
  resolveCountdownModeAndRepeat,
} from "../src/utils/homeLayout.js";

test("每周循环倒计时正确计算本周、当天与跨周天数", () => {
  // 2026-12-27 是周日 (ISO weekday = 7)
  const sun = new Date(2026, 11, 27);
  const sameDay = computeCountdownDisplay({ mode: "countdown", repeat: "weekly", repeatWeekday: 7, label: "周日休息" }, 0, sun);
  assert.equal(sameDay.headline, "就是今天");
  assert.equal(sameDay.days, 0);
  assert.equal(sameDay.nextDate, "2026-12-27");
  assert.equal(sameDay.cycleLabel, "每周日循环");

  const nextFri = computeCountdownDisplay({ mode: "countdown", repeat: "weekly", repeatWeekday: 5, label: "距离周五" }, 0, sun);
  assert.equal(nextFri.headline, "剩5天");
  assert.equal(nextFri.days, 5);
  assert.equal(nextFri.nextDate, "2027-01-01");
  assert.equal(nextFri.cycleLabel, "每周五循环");
});

test("每月循环倒计时支持发薪日跨月/跨年滚动与小月月底自动贴合", () => {
  // 12月27日看每月15日发薪日 -> 跨年到 2027-01-15 (剩19天)
  const dec27 = new Date(2026, 11, 27);
  const payday = computeCountdownDisplay({ mode: "countdown", repeat: "monthly", repeatDay: 15, label: "发薪日" }, 0, dec27);
  assert.equal(payday.headline, "剩19天");
  assert.equal(payday.nextDate, "2027-01-15");
  assert.equal(payday.cycleLabel, "每月15日循环");

  // 当天刚好是发薪日
  const jan15 = new Date(2027, 0, 15);
  const todayPay = computeCountdownDisplay({ mode: "countdown", repeat: "monthly", repeatDay: 15, label: "发薪日" }, 0, jan15);
  assert.equal(todayPay.headline, "就是今天");
  assert.equal(todayPay.days, 0);

  // 设每月31号，在2026年2月10日看 -> 自动贴合 2026-02-28（非闰年），不会溢出到3月
  const feb10 = new Date(2026, 1, 10);
  const monthEnd = computeCountdownDisplay({ mode: "countdown", repeat: "monthly", repeatDay: 31, label: "房租结算" }, 0, feb10);
  assert.equal(monthEnd.headline, "剩18天");
  assert.equal(monthEnd.nextDate, "2026-02-28");
  assert.equal(monthEnd.cycleLabel, "每月底循环");

  // 闰年2月2028 -> 自动贴合 2028-02-29
  const leapFeb10 = new Date(2028, 1, 10);
  const leapEnd = computeCountdownDisplay({ mode: "countdown", repeat: "monthly", repeatDay: 31, label: "房租结算" }, 0, leapFeb10);
  assert.equal(leapEnd.headline, "剩19天");
  assert.equal(leapEnd.nextDate, "2028-02-29");
});

test("每年公历循环与每年农历春节循环自动滚动到下一年", () => {
  const dec27 = new Date(2026, 11, 27);
  // 2027年春节是 2027-02-06（12月27日到2月6日 = 4+31+6 = 41天）
  const cny = computeCountdownDisplay({ mode: "countdown", repeat: "yearly_cny", label: "距离过年" }, 0, dec27);
  assert.equal(cny.headline, "剩41天");
  assert.equal(cny.nextDate, "2027-02-06");
  assert.equal(cny.cycleLabel, "每年春节循环");

  // 2027-02-06 当天 -> 就是今天；次日 2027-02-07 -> 自动滚到 2028-01-26
  const onCny = computeCountdownDisplay({ mode: "countdown", repeat: "yearly_cny", label: "距离过年" }, 0, new Date(2027, 1, 6));
  assert.equal(onCny.headline, "就是今天");
  const afterCny = computeCountdownDisplay({ mode: "countdown", repeat: "yearly_cny", label: "距离过年" }, 0, new Date(2027, 1, 7));
  assert.equal(afterCny.nextDate, "2028-01-26");
  assert.equal(afterCny.days, 353);

  // 每年公历循环（兼容旧 mode: 'annual'）与2月29日非闰年安全处理
  const yearly = computeCountdownDisplay({ mode: "countdown", repeat: "yearly", targetDate: "2024-02-29", label: "闰日纪念" }, 0, new Date(2026, 1, 1));
  assert.equal(yearly.nextDate, "2026-02-28");
  assert.equal(yearly.headline, "剩27天");
  assert.equal(resolveCountdownModeAndRepeat({ mode: "annual" }).repeat, "yearly");
  assert.equal(resolveCountdownModeAndRepeat({ mode: "anniversary" }).baseMode, "countup");
});

test("buildCardSlides 完整透传循环周期与下次目标日", () => {
  const card = {
    type: "countdown",
    cfg: {
      items: [
        { id: "cd_pay", mode: "countdown", repeat: "monthly", repeatDay: 10, label: "发薪日" },
        { id: "cd_cny", mode: "countdown", repeat: "yearly_cny", label: "过年" },
      ],
    },
  };
  const slides = buildCardSlides(card, { ledgerDaysCount: 20 }, new Date(2026, 11, 27));
  assert.equal(slides.length, 2);
  assert.equal(slides[0].repeat, "monthly");
  assert.equal(slides[0].nextDate, "2027-01-10");
  assert.equal(slides[0].cycleLabel, "每月10日循环");
  assert.equal(slides[1].repeat, "yearly_cny");
  assert.equal(slides[1].nextDate, "2027-02-06");
});
