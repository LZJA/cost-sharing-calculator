import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { ref, computed, watch, nextTick } from "vue";
import dayjs from "dayjs";

const configHelpers = await import(`data:text/javascript;base64,${Buffer.from(
  readFileSync(new URL("../src/utils/formula.js", import.meta.url), "utf8")
).toString("base64")}`);

const ruleHelpers = await import(`data:text/javascript;base64,${Buffer.from(
  readFileSync(new URL("../src/subpackages/manage/utils/ruleEditor.js", import.meta.url), "utf8")
).toString("base64")}`);
const navigationHelpers = await import(`data:text/javascript;base64,${Buffer.from(
  readFileSync(new URL("../src/utils/navigation.js", import.meta.url), "utf8")
).toString("base64")}`);
const { resolveThemePosterPalette } = await import("../src/utils/theme.js");

// 在无小程序运行时的环境执行真实页面脚本，替换网络和平台边界。
function setup(file, bindings, exposed) {
  const source = readFileSync(new URL(`../${file}`, import.meta.url), "utf8")
    .match(/<script setup>([\s\S]*?)<\/script>/)[1]
    .replace(/^import\s[\s\S]*?from\s+["'][^"']+["'];?\s*/gm, "");
  const dependencies = {
    ref, computed, watch, nextTick, dayjs, ...configHelpers, ...ruleHelpers,
    onMounted() {}, onShow() {}, onLoad() {}, getCurrentInstance: () => null,
    defineExpose() {}, defineEmits: () => () => {},
    useAppTheme: () => ({
      theme: ref({ key: "mint-sakura", name: "薄荷樱花", isDark: false, accentSolid: "#ff6b9d" }),
      themeKey: ref("mint-sakura"),
      isDarkTheme: ref(false),
      themeClass: ref("theme-root theme-light"),
      themeStyle: ref({}),
      syncChrome() {},
      selectTheme: async () => ({}),
    }),
    useRealWeChatUser: () => ({
      isRealWeChatUser: ref(true),
      canCreateSharedBook: ref(true),
      canManageCompanions: ref(true),
      refreshClientEnv() {},
    }),
    useScrollCenter: () => ({ scrollLeft: ref(0), onScroll() {}, centerById() {} }),
    resolveThemePosterPalette,
    console: { error() {} }, ...bindings,
  };
  return new Function(...Object.keys(dependencies), `${source}\nreturn {${exposed}};`)(...Object.values(dependencies));
}

function calculator(api) {
  const page = setup("src/subpackages/manage/calculator/index.vue", { api, uni: { showToast() {} } },
    "calculator, form, calculateBill, saveBill, saving, hasSaved, shares, showResult, posterData, errorMessage, calculating");
  page.calculator.value = { id: 1, config: { fees: [{ key: "rent", name: "房租", emoji: "🏠" }], members: [], rules: [{ name: "默认分账" }] } };
  page.form.value.fees.rent = "2.01";
  return page;
}

function editor(exposed, uni = {}) {
  return setup("src/subpackages/manage/calculator/edit.vue", { uni: { showToast() {}, pageScrollTo() {},
    showModal: ({ success }) => success({ confirm: true }), ...uni } }, exposed);
}

function groupedEditor(exposed) {
  const page = editor(`form, ${exposed}`);
  page.form.value.name = "多项费用";
  page.form.value.config.members.forEach((member, i) => { member.name = `成员${i + 1}`; });
  page.form.value.config.fees = [
    { key: "water", name: "水费" }, { key: "electric", name: "电费" },
    { key: "gas", name: "燃气费" }, { key: "parking", name: "车位费" },
  ];
  return page;
}

test("水费分完后可以多选电费和车位费，未选的燃气费继续单独安排", () => {
  const page = groupedEditor("addStep, toggleFeeSource, stepSources, selectedFeesText, validate");
  const rule = page.form.value.config.rules[0];
  rule.steps[0].source = "water";
  page.addStep(rule);
  assert.deepEqual(rule.steps[1].sources, ["electric", "gas", "parking"]);
  assert.ok(page.stepSources(rule, 1).every((option) => option.value !== "water"));
  page.toggleFeeSource(rule, 1, "gas");
  assert.deepEqual(rule.steps[1].sources, ["electric", "parking"]);
  assert.equal(rule.steps[1].source, null);
  assert.match(page.selectedFeesText(rule, 1), /电费 \+ 车位费/);
  assert.match(page.validate(), /燃气费.*还没有分配/);
  page.addStep(rule);
  assert.equal(rule.steps[2].source, "gas");
  assert.equal(page.validate(), "");
});

test("多选部分分摊同步关联余款，清空后重新选也不会留下错误引用", () => {
  const page = groupedEditor("toggleFeeSource, selectAllSources, validSourceSelection, validate");
  const rule = page.form.value.config.rules[0];
  const first = rule.steps[0];
  ruleHelpers.setFeeSources(first, ["electric", "gas"]);
  first.partial = true;
  first.shares = [{ member: page.form.value.config.members[0].key, weight: 0.5 }];
  const oldKey = ruleHelpers.sourceGroupKey(first.sources);
  rule.steps.push({ type: "share", source: `remainder:${oldKey}`, partial: false,
    shares: [{ member: page.form.value.config.members[1].key, weight: 1 }] });
  page.toggleFeeSource(rule, 0, "parking");
  const newKey = ruleHelpers.sourceGroupKey(first.sources);
  assert.equal(rule.steps[1].source, `remainder:${newKey}`);
  assert.equal(rule.steps[1].shares[0].weight, 1);
  [...first.sources].forEach((source) => page.toggleFeeSource(rule, 0, source));
  assert.equal(page.validSourceSelection(rule, 0), false);
  page.selectAllSources(rule, 0);
  assert.equal(rule.steps[1].source, `remainder:${ruleHelpers.sourceGroupKey(first.sources)}`);
  assert.equal(page.validate(), "");
});

test("费用组的余款再次合并后，修改上游选择会同步更新整条余款链", () => {
  const page = groupedEditor("toggleFeeSource, validate");
  const members = page.form.value.config.members;
  const a = { type: "share", partial: true, sources: ["electric", "gas"], shares: [{ member: members[0].key, weight: 0.5 }] };
  const b = { type: "share", partial: true, sources: [`remainder:${ruleHelpers.sourceGroupKey(a.sources)}`, "parking"], shares: [{ member: members[1].key, weight: 0.5 }] };
  const c = { type: "share", partial: false, source: `remainder:${ruleHelpers.sourceGroupKey(b.sources)}`, shares: [{ member: members[1].key, weight: 1 }] };
  const rule = page.form.value.config.rules[0];
  rule.steps = [a, b, c];
  page.toggleFeeSource(rule, 0, "water");
  assert.equal(rule.steps[1].sources[0], `remainder:${ruleHelpers.sourceGroupKey(rule.steps[0].sources)}`);
  assert.equal(rule.steps[2].source, `remainder:${ruleHelpers.sourceGroupKey(rule.steps[1].sources)}`);
  assert.equal(page.validate(), "");
  assert.equal(ruleHelpers.sourceGroupKey(["electric", "gas"]), "group:8:electric3:gas");
  assert.equal(ruleHelpers.sourceGroupKey(["gas", "electric"]), "group:8:electric3:gas");
});

test("创建向导先检查基本信息和人员，返回修改不丢失费用", () => {
  const page = editor("form, wizardStep, goWizardStep");
  page.goWizardStep(2);
  assert.equal(page.wizardStep.value, 0);
  page.form.value.name = "共同开支";
  page.goWizardStep(1);
  assert.equal(page.wizardStep.value, 1);
  page.goWizardStep(2);
  assert.equal(page.wizardStep.value, 1);
  page.form.value.config.members.forEach((member, i) => { member.name = `成员${i}`; });
  page.form.value.config.fees[0].name = "网费";
  page.goWizardStep(2);
  assert.equal(page.wizardStep.value, 2);
  page.goWizardStep(1);
  assert.equal(page.form.value.config.fees[0].name, "网费");
});

test("公共导航读取实际胶囊位置，不同屏宽下右侧按钮均位于胶囊左边", () => {
  for (const [width, left, status, top] of [[320, 222, 20, 24], [375, 278, 20, 26], [430, 330, 44, 54]]) {
    const capsule = { left, top, height: 32 };
    const header = setup("src/components/CustomHeader/CustomHeader.vue", {
      ...navigationHelpers,
      defineProps: () => ({ title: "测试标题", showGlass: false }),
      onMounted: (callback) => callback(),
      uni: { getWindowInfo: () => ({ windowWidth: width, statusBarHeight: status }), getMenuButtonBoundingClientRect: () => capsule },
    }, "rightInset, statusBarHeight, navHeight");
    assert.ok(width - header.rightInset.value <= left - 8);
    assert.equal(header.statusBarHeight.value, status);
    assert.ok(header.navHeight.value >= 44);
  }
  assert.equal(navigationHelpers.navigationLayout({ windowWidth: 375, statusBarHeight: 20 }, null, true).rightInset, 104);
  assert.equal(navigationHelpers.navigationLayout({ windowWidth: 375, statusBarHeight: 20 }, null, false).rightInset, 0);
});

test("份数与百分比都有明确单位，百分比输入保持精度和输入中的小数点", () => {
  const page = editor("form, choosePreset, allocationMode, personExample, setPercentage, percentageValue, changeScope, stepError");
  const rule = page.form.value.config.rules[0];
  page.choosePreset(rule, "ratio");
  const step = rule.steps[0];
  step.shares[1].weight = 2;
  assert.equal(page.allocationMode(step), "ratio");
  assert.match(page.personExample(step, step.shares[0]), /1 份 \/ 共 3 份/);
  assert.match(page.personExample(step, step.shares[0]), /33.33 元/);
  page.changeScope(step, true);
  page.setPercentage(step.shares[0], "weight", "33.34");
  assert.equal(step.shares[0].weight, 0.3334);
  page.setPercentage(step.shares[0], "weight", "12.");
  assert.equal(page.percentageValue(step.shares[0], "weight"), "12.");
  page.setPercentage(step.shares[0], "weight", "100");
  page.setPercentage(step.shares[1], "weight", "50");
  assert.match(page.stepError(step), /不能超过 100%/);
  page.setPercentage(step.shares[0], "weight", "");
  assert.match(page.stepError(step), /填写有效/);
});

test("天数常用方案自动分余款，更换计费人和增减成员保持其余人的份数", () => {
  const page = editor("form, choosePreset, rulePreset, changeDayPerson, addMember, removeMember");
  const rule = page.form.value.config.rules[0];
  page.addMember();
  assert.equal(rule.steps[0].shares.length, 3);
  page.choosePreset(rule, "days");
  assert.equal(page.rulePreset(rule), "days");
  assert.equal(rule.steps.length, 2);
  assert.equal(rule.steps[0].shares[0].basis, ruleHelpers.DAY_PER_MEMBER);
  assert.equal(rule.steps[1].source, "remainder:total");
  rule.steps[1].shares[1].weight = 3;
  const secondKey = page.form.value.config.members[1].key;
  const thirdKey = page.form.value.config.members[2].key;
  page.changeDayPerson(rule, secondKey);
  assert.equal(rule.steps[0].shares[0].member, secondKey);
  assert.equal(rule.steps[1].shares.find((row) => row.member === thirdKey).weight, 3);
  assert.ok(rule.steps[1].shares.every((row) => row.member !== secondKey));
  page.addMember();
  assert.equal(rule.steps[1].shares.length, 3);
  page.removeMember(1);
  assert.equal(rule.steps[0].shares.length, 1);
  assert.ok(page.form.value.config.members.some((member) => member.key === rule.steps[0].shares[0].member));
});

test("复杂方案切换常用分法可以取消，查看旧规则不会改写金额配置", () => {
  const page = editor("form, choosePreset, rulePreset", { showModal: ({ success }) => success({ confirm: false }) });
  const rule = page.form.value.config.rules[0];
  rule.steps[0].shares[1].weight = 2;
  const before = JSON.stringify(rule);
  assert.equal(page.rulePreset(rule), "ratio");
  page.choosePreset(rule, "equal");
  assert.equal(JSON.stringify(rule), before);
  page.choosePreset(rule, "custom");
  assert.equal(page.rulePreset(rule), "custom");
  assert.equal(rule.steps[0].source, page.form.value.config.fees[0].key);
  assert.equal(rule.steps[0].shares[1].weight, 2);
});

test("三等分转成百分比恰好合计 100%，分担比例直接填写 50 而非 0.5", () => {
  const members = ["a", "b", "c"].map((key) => ({ key }));
  const step = { type: "share", partial: false, shares: members.map((member) => ({ member: member.key, weight: 1 })) };
  ruleHelpers.setAllocationMode(step, "percent", members);
  assert.deepEqual(step.shares.map((row) => row.weight), [0.3334, 0.3333, 0.3333]);
  const page = editor("form, changeStepType, setPercentage, personExample, stepError");
  const transfer = page.form.value.config.rules[0].steps[0];
  page.changeStepType(transfer, 1);
  page.setPercentage(transfer, "ratio", "50");
  assert.equal(transfer.ratio, 0.5);
  assert.match(page.personExample(transfer, transfer.to[0]), /50.00 元/);
  assert.equal(page.stepError(transfer), "");
});

test("费用来源按前面的步骤过滤，保存前指出漏分和重复分配", () => {
  const page = editor("form, choosePreset, stepSources, validate, setPercentage");
  page.form.value.name = "测试计算器";
  page.form.value.config.members.forEach((member, i) => { member.name = `成员${i}`; });
  const rule = page.form.value.config.rules[0];
  page.choosePreset(rule, "custom");
  const first = rule.steps[0];
  rule.steps.push(JSON.parse(JSON.stringify(first)));
  assert.deepEqual(page.stepSources(rule, 1), []);
  assert.match(page.validate(), /不可再次分配/);
  rule.steps.pop();
  rule.steps[0].partial = true;
  rule.steps[0].allocationMode = "percent";
  page.setPercentage(first.shares[0], "weight", "25");
  page.setPercentage(first.shares[1], "weight", "25");
  assert.match(page.validate(), /还没有分配/);
  page.setPercentage(first.shares[0], "weight", "50");
  page.setPercentage(first.shares[1], "weight", "50");
  assert.equal(page.validate(), "");
});

test("旧李子和鸽子规则按原数据识别，打开编辑器不改写比例或转移系数", () => {
  const page = editor("form, rulePreset, allocationMode, personExample");
  const members = ["owner", "sister", "datou"].map((key) => ({ key, name: key }));
  page.form.value.config.members = members;
  const dayRule = { name: "默认分账", steps: [
    { type: "share", source: "total", partial: true, shares: [{ member: "owner", weight: 1, basis: ruleHelpers.DAY_PER_MEMBER }] },
    { type: "share", source: "remainder:total", partial: false, shares: [{ member: "sister", weight: 2 }, { member: "datou", weight: 1 }] },
  ] };
  const before = JSON.stringify(dayRule);
  assert.equal(page.rulePreset(dayRule), "days");
  assert.equal(page.allocationMode(dayRule.steps[1]), "ratio");
  assert.match(page.personExample(dayRule.steps[0], dayRule.steps[0].shares[0]), /16.67 元/);
  assert.equal(JSON.stringify(dayRule), before);
  const special = { name: "特殊分账", steps: [
    { type: "share", source: "water", shares: [{ member: "owner", weight: 1 }, { member: "sister", weight: 1 }] },
    { type: "transfer", from: "owner", ratio: 0.5, to: [{ member: "sister", weight: 1 }, { member: "datou", weight: 1 }] },
  ] };
  const specialBefore = JSON.stringify(special);
  assert.equal(page.rulePreset(special), "custom");
  assert.equal(page.allocationMode(special.steps[1]), "equal");
  assert.match(page.personExample(special.steps[1], special.steps[1].to[0]), /25.00 元/);
  assert.equal(JSON.stringify(special), specialBefore);
});

test("新计算器默认使用通用费用和天数字段，旧费用仅作兼容", () => {
  const config = configHelpers.emptyCalculatorConfig();
  assert.deepEqual(config.fees.map((fee) => fee.name), ["费用"]);
  assert.deepEqual(config.dayLabels, { total: "周期总天数", counted: "参与天数" });
  assert.equal(configHelpers.getFeeSources(config).length, 4);
  assert.deepEqual(configHelpers.getBillFees({ waterBill: 1, electricBill: 2, gasBill: 3 }).map((fee) => fee.amount), [1, 2, 3]);
});

test("费用改名同步更新规则选项，已引用的费用不能误删", () => {
  const toasts = [];
  const page = setup("src/subpackages/manage/calculator/edit.vue", { uni: { showToast: (toast) => toasts.push(toast) } },
    "form, addFee, removeFee, feeSources");
  const first = page.form.value.config.fees[0];
  first.name = "房租";
  page.addFee();
  const second = page.form.value.config.fees[1];
  second.name = "网费";
  page.form.value.config.rules[0].steps[0].source = first.key;
  assert.equal(page.feeSources.value.find((source) => source.value === first.key).label, "房租");
  page.removeFee(0);
  assert.equal(page.form.value.config.fees.length, 2);
  assert.equal(toasts.length, 1);
  page.removeFee(1);
  assert.equal(page.form.value.config.fees.length, 1);
});

test("场景模板一键套用可直接通过校验，快捷费用替换默认占位并支持百分比均分、补足剩余与份数步进", () => {
  const page = editor(
    "form, applySceneTemplate, activeRuleStatus, validate, addQuickFee, stepShareWeight, changeScope, equalizeStepPercent, fillRowRemainingPercent, stepPercentTotal, addRuleAndFocus, activeRuleIndex"
  );

  // 套用「合租水电」模板（含天数比例和余款步），应直接通过完整校验
  page.applySceneTemplate("roommate");
  assert.equal(page.form.value.name, "合租水电");
  assert.equal(page.form.value.config.fees.length, 3);
  assert.equal(page.form.value.config.useStayDays, true);
  assert.equal(page.activeRuleStatus.value.complete, true);
  assert.equal(page.validate(), "");

  // 切换到「聚餐 AA」并测试快捷费用追加、份数步进与百分比均分/补足
  page.applySceneTemplate("dining");
  page.addQuickFee({ name: "油费", emoji: "🚗" });
  assert.ok(page.form.value.config.fees.some((f) => f.name === "油费"));
  const beforeLen = page.form.value.config.fees.length;
  page.addQuickFee({ name: "油费", emoji: "🚗" });
  assert.equal(page.form.value.config.fees.length, beforeLen);

  const step = page.form.value.config.rules[0].steps[0];
  page.stepShareWeight(step.shares[0], 2);
  assert.equal(step.shares[0].weight, 3);
  page.stepShareWeight(step.shares[0], -10);
  assert.equal(step.shares[0].weight, 0);

  page.changeScope(step, true);
  page.equalizeStepPercent(step);
  assert.equal(page.stepPercentTotal(step), 100);
  step.shares[0].weight = 0.25;
  step.shares[1].weight = 0.35;
  page.fillRowRemainingPercent(step, step.shares[2]);
  assert.equal(step.shares[2].weight, 0.4);
  assert.equal(page.stepPercentTotal(step), 100);

  // 多套方案 Tab 新增并自动切换激活索引
  page.addRuleAndFocus();
  assert.equal(page.form.value.config.rules.length, 2);
  assert.equal(page.activeRuleIndex.value, 1);
  assert.equal(page.validate(), "");
});

test("费用统计和图表按自定义费用生成，兼容改名、删项及旧账", () => {
  const source = readFileSync(new URL("../src/subpackages/statistics/utils/statisticsHelper.js", import.meta.url), "utf8")
    .replace(/^import\s[\s\S]*?from\s+["'][^"']+["'];?\s*/gm, "").replace(/^export /gm, "");
  const stats = new Function("dayjs", "api", "getBillFees", `${source}\nreturn {processBillData, calculateCostDistribution, generateLineChartData, generateBarChartData};`)
    (dayjs, {}, configHelpers.getBillFees);
  const bills = [
    { year: 2026, month: 1, totalAmount: 30, fees: [{ key: "rent", name: "房租", amount: 10 }, { key: "net", name: "网费", amount: 20 }] },
    { year: 2026, month: 2, totalAmount: 15, fees: [{ key: "rent", name: "租金", amount: 15 }] },
  ];
  const processed = stats.processBillData(bills);
  assert.deepEqual(processed.feeSeries.map((fee) => fee.data), [[10, 15], [20, 0]]);
  assert.deepEqual(stats.generateLineChartData(processed).series.map((series) => series.name), ["总费用", "租金", "网费"]);
  assert.equal(stats.generateBarChartData(processed).series.length, 2);
  assert.deepEqual(stats.calculateCostDistribution(bills).map((fee) => fee.value), [25, 20]);
  assert.equal(stats.calculateCostDistribution([{ waterBill: 1, electricBill: 2, gasBill: 3 }]).length, 3);
  assert.deepEqual(stats.generateLineChartData(stats.processBillData([])).series[0].data, []);
});

test("先看分摊结果不会记账，确认保存后使用服务端账单且不能重复保存", async () => {
  const saved = { month: 11, fees: [{ key: "rent", name: "房租", emoji: "🏠", amount: 2.01 }], totalAmount: 2.01,
    shares: [{ key: "a", amount: 1.01 }, { key: "b", amount: 1 }] };
  let writes = 0;
  const page = calculator({ bill: {
    preview: async (payload) => {
      assert.deepEqual(payload.fees, { rent: 2.01 });
      assert.equal("waterBill" in payload, false);
      return saved.shares;
    },
    save: async (payload) => { writes++; assert.deepEqual(payload.fees, { rent: 2.01 }); return saved; },
  } });
  await page.saveBill();
  assert.equal(writes, 0);
  await page.calculateBill();
  assert.equal(writes, 0);
  assert.equal(page.hasSaved.value, false);
  assert.deepEqual(page.shares.value, saved.shares);
  assert.deepEqual(page.posterData.value.shares.map((share) => share.amount), ["1.01", "1.00"]);
  await page.saveBill();
  assert.equal(page.hasSaved.value, true);
  assert.equal(writes, 1);
  await page.saveBill();
  assert.equal(writes, 1);
  page.form.value.fees.rent = "9";
  assert.equal(page.showResult.value, false);
  assert.equal(page.hasSaved.value, false);
  assert.equal(page.posterData.value.fees[0].amount, 2.01);
});

test("计算中重复点击只请求一次，修改输入后不展示旧结果", async () => {
  let complete;
  let calls = 0;
  const page = calculator({ bill: { preview: () => {
    calls++;
    return new Promise((resolve) => { complete = resolve; });
  }, save: async () => assert.fail("仅计算不能保存") } });
  const pending = page.calculateBill();
  await page.calculateBill();
  assert.equal(calls, 1);
  page.form.value.fees.rent = "3";
  complete([{ key: "a", amount: 2.01 }]);
  await pending;
  assert.equal(page.showResult.value, false);
  assert.equal(page.calculating.value, false);
});

test("计算失败不展示结果，保存失败则保留预览供重试", async () => {
  const page = calculator({ bill: { preview: async () => { throw new Error("网络失败"); } } });
  await page.calculateBill();
  assert.equal(page.showResult.value, false);
  assert.equal(page.errorMessage.value, "网络失败");
  assert.equal(page.calculating.value, false);
  const preview = calculator({ bill: { preview: async () => [{ key: "a", amount: 2.01 }], save: async () => { throw new Error("保存失败"); } } });
  await preview.calculateBill();
  await preview.saveBill();
  assert.equal(preview.showResult.value, true);
  assert.equal(preview.hasSaved.value, false);
  assert.equal(preview.saving.value, false);
  assert.equal(preview.errorMessage.value, "保存失败");
});

test("按天数分账时，月份总天数按选中年月自动计算并随切换和记账带入联动", async () => {
  const now = dayjs();
  const currentYear = now.year();
  const expectedCurrentMonthDays = new Date(currentYear, now.month() + 1, 0).getDate();
  let lastPayload = null;
  let onLoadCb = null;
  const page = setup("src/subpackages/manage/calculator/index.vue", {
    api: {
      calculator: {
        async getById() {
          return {
            id: 7,
            name: "合租水电",
            config: {
              useStayDays: true,
              fees: [{ key: "water", name: "水费", emoji: "💧" }],
              members: [],
              rules: [{ name: "按天数分账" }],
            },
          };
        },
      },
      bill: {
        preview: async (payload) => {
          lastPayload = payload;
          return [{ key: "a", amount: 100 }];
        },
        save: async () => ({}),
      },
    },
    consumePendingSplitTransfer: (id) => (String(id) === "7"
      ? { calculatorId: 7, year: 2024, month: 2, fees: { water: "120" }, entryIds: [] }
      : null),
    onLoad: (cb) => { onLoadCb = cb; },
    uni: { showToast() {} },
  }, "calculator, form, selectedMonthDays, onYearChange, onMonthChange, syncTotalDaysForPeriod, calculateBill, showResult");

  // 初始打开即带出当月总天数
  assert.equal(page.form.value.totalDays, expectedCurrentMonthDays);
  assert.equal(page.selectedMonthDays.value, expectedCurrentMonthDays);

  // 从记账簿带入 2024年2月（闰年），自动带出 29 天
  onLoadCb({ id: "7", fromLedger: "1" });
  await new Promise((r) => setTimeout(r, 20));
  assert.equal(page.form.value.year, 2024);
  assert.equal(page.form.value.month, 2);
  assert.equal(page.form.value.totalDays, 29);

  // 试算请求应带上自动计算的 totalDays
  page.form.value.ownerDays = 29;
  await page.calculateBill();
  assert.equal(lastPayload.totalDays, 29);
  assert.equal(page.showResult.value, true);

  // 切换年份到 2025年（平年 2月），自动更新为 28 天，并自动截断超出的居住天数且作废旧预览
  const year2025Idx = currentYear - 2025;
  if (year2025Idx >= 0) {
    page.onYearChange({ detail: { value: year2025Idx } });
    assert.equal(page.form.value.year, 2025);
    assert.equal(page.form.value.totalDays, 28);
    assert.equal(page.form.value.ownerDays, 28);
    assert.equal(page.showResult.value, false);
  }

  // 切换月份到 4月（30天）和 12月（31天）
  page.onMonthChange({ detail: { value: 3 } });
  assert.equal(page.form.value.month, 4);
  assert.equal(page.form.value.totalDays, 30);

  page.onMonthChange({ detail: { value: 11 } });
  assert.equal(page.form.value.month, 12);
  assert.equal(page.form.value.totalDays, 31);

  // 允许手动覆盖，点恢复可一键回到当月天数
  page.form.value.totalDays = 20;
  assert.equal(page.form.value.totalDays, 20);
  page.syncTotalDaysForPeriod();
  assert.equal(page.form.value.totalDays, 31);
});

test("确认保存的并发点击只写一次，返回时不覆盖后来修改的金额", async () => {
  let complete;
  let writes = 0;
  const page = calculator({ bill: {
    preview: async () => [{ key: "a", amount: 2.01 }],
    save: () => { writes++; return new Promise((resolve) => { complete = resolve; }); },
  } });
  await page.calculateBill();
  const pending = page.saveBill();
  await page.saveBill();
  assert.equal(writes, 1);
  page.form.value.fees.rent = "3";
  complete({ totalAmount: 2.01, shares: [{ key: "a", amount: 2.01 }] });
  await pending;
  assert.equal(page.form.value.fees.rent, "3");
  assert.equal(page.showResult.value, false);
  assert.equal(page.saving.value, false);
});

test("试算调用后端且不保存账单，按天数比例分摊时不能关闭天数输入", async () => {
  let payload;
  const toasts = [];
  const page = setup("src/subpackages/manage/calculator/edit.vue", {
    api: { bill: { preview: async (request) => { payload = request; return [{ key: "a", amount: 50 }]; } } },
    uni: { showToast: (toast) => toasts.push(toast) },
  }, "form, preview, runPreview, previewResult, onStayDaysChange");
  page.form.value.config.useStayDays = true;
  page.form.value.config.rules[0].steps[0].shares[0].basis = "days/totalDays/memberCount";
  const feeKey = page.form.value.config.fees[0].key;
  page.preview.value.fees[feeKey] = 300;
  await page.runPreview();
  assert.equal(payload.fees[feeKey], 300);
  assert.equal(payload.days, 15);
  assert.equal(payload.config, page.form.value.config);
  assert.equal(page.previewResult.value[0].amount, 50);
  page.onStayDaysChange({ detail: { value: false } });
  await new Promise((resolve) => setTimeout(resolve, 1));
  assert.equal(page.form.value.config.useStayDays, true);
  assert.equal(page.form.value.config.rules[0].steps[0].shares[0].basis, "days/totalDays/memberCount");
  assert.equal(toasts.length, 1);
});

test("修改试算输入后，不展示旧请求返回的结果", async () => {
  let complete;
  const page = setup("src/subpackages/manage/calculator/edit.vue", {
    api: { bill: { preview: () => new Promise((resolve) => { complete = resolve; }) } },
  }, "preview, runPreview, previewResult");
  const pending = page.runPreview();
  page.preview.value.fees.changed = 123;
  complete([{ key: "a", amount: 50 }]);
  await pending;
  assert.deepEqual(page.previewResult.value, []);
});

test("裁剪回传字符串 ID 能保存背景，先保存新背景再删除旧文件", async () => {
  const calls = [];
  const page = setup("src/pages/home/home.vue", {
    uni: { showLoading() {}, hideLoading: () => calls.push("hide"), showToast() {} },
    uploadImageWithCompress: async () => ({ fileID: "cloud://new" }),
    deleteFromCloud: async () => calls.push("delete"),
    api: { calculator: { update: async (id, data) => {
      assert.equal(id, 1);
      assert.equal(data.background, "cloud://new");
      calls.push("save");
    } } },
  }, "calculators, setCardBackground");
  page.calculators.value = [{ id: 1, background: "cloud://old" }];
  await page.setCardBackground("temp.jpg", "1");
  assert.deepEqual(calls, ["save", "delete", "hide"]);
  assert.equal(page.calculators.value[0].background, "cloud://new");
});

test("背景保存失败保留旧图并结束加载", async () => {
  let hidden = false;
  const page = setup("src/pages/home/home.vue", {
    uni: { showLoading() {}, hideLoading: () => { hidden = true; }, showToast() {} },
    uploadImageWithCompress: async () => ({ fileID: "cloud://new" }),
    deleteFromCloud: async () => assert.fail("不应删除旧图"),
    api: { calculator: { update: async () => { throw new Error("保存失败"); } } },
  }, "calculators, setCardBackground");
  page.calculators.value = [{ id: 1, background: "cloud://old" }];
  await page.setCardBackground("temp.jpg", "1");
  assert.equal(hidden, true);
  assert.equal(page.calculators.value[0].background, "cloud://old");
});

for (const count of [8, 20]) {
  for (const report of [false, true]) {
    test(`${count} 人的${report ? "统计" : "账单"}海报完整绘制`, async () => {
      const rows = [];
      const context = new Proxy({}, { get: (_, name) => {
        if (name === "createLinearGradient") return () => ({ addColorStop() {} });
        if (name === "fillText") return (text, x, y) => rows.push({ text, y });
        return () => {};
      } });
      const shares = Array.from({ length: count }, (_, i) => ({ name: `member${i}`, amount: 1 }));
      const data = { month: 11, totalAmount: count, shares, splitStatistics: shares,
        fees: Array.from({ length: 12 }, (_, i) => ({ key: `f${i}`, name: `费用${i}`, amount: 1 })),
        costDistribution: [{ name: "水费", value: 1 }, { name: "电费", value: 1 }, { name: "燃气费", value: 1 }],
        comparison: { yearOverYear: 1 }, metrics: { totalExpense: count, avgMonthly: count,
          maxMonth: { month: "11月", amount: count }, minMonth: { month: "11月", amount: count } } };
      const page = setup(report ? "src/subpackages/statistics/components/ShareReportPoster.vue" :
        "src/subpackages/manage/components/SharePoster/SharePoster.vue", {
        defineProps: () => ({ data }), uni: { createCanvasContext: () => context },
      }, "show, canvasHeight");
      await page.show();
      const people = rows.filter((row) => row.text.includes("member"));
      assert.equal(people.length, count);
      if (!report) assert.equal(rows.filter((row) => row.text.includes("费用") && row.text !== "费用分摊结果" && !row.text.includes("总费用")).length, 12);
      assert.ok(people.every((row) => row.y < page.canvasHeight.value - 50));
      assert.ok(rows.every((row) => row.y < page.canvasHeight.value));
    });
  }
}

test("buildBillShareText 生成完整微信群对账文案含构成明细、转账与备注", () => {
  const text = configHelpers.buildBillShareText({
    year: 2026,
    month: 12,
    ruleName: "默认分账",
    totalDays: 31,
    ownerDays: 15,
    totalAmount: 300,
    note: "含上月电费补差",
    fees: [
      { key: "water", name: "水费", emoji: "💧", amount: 60 },
      { key: "electric", name: "电费", emoji: "⚡", amount: 240 },
    ],
    shares: [
      {
        key: "a",
        name: "李子",
        amount: 100,
        details: [
          { label: "水费", amount: 20, note: "均摊" },
          { label: "电费", amount: 80, note: "按比例" },
        ],
      },
      { key: "b", name: "小谢", amount: 200 },
    ],
    transfers: [{ fromName: "小谢", toName: "李子", amount: 200, paid: false }],
  }, { calculatorName: "合租水电" });
  assert.match(text, /【合租水电 · 2026年12月分账明细】/);
  assert.match(text, /水费：¥60\.00/);
  assert.match(text, /李子：¥100\.00（水费¥20\.00 \+ 电费¥80\.00）/);
  assert.match(text, /小谢 → 李子：¥200\.00/);
  assert.match(text, /备注：含上月电费补差/);
});

test("试算预览未保存时可直接打开同步弹窗，且同月已有账单保存时弹窗提示", async () => {
  let modalPrompted = false;
  let modalConfirm = false;
  let savedCount = 0;
  let updatedPayload = null;
  const page = setup("src/subpackages/manage/calculator/index.vue", {
    uni: {
      showToast() {},
      showModal: ({ title, success }) => {
        modalPrompted = true;
        assert.match(title, /本月已有/);
        success({ confirm: modalConfirm });
      },
    },
    api: {
      bill: {
        preview: async () => [{ key: "a", name: "甲", amount: 100, details: [{ label: "房租", amount: 100, note: "均摊" }] }],
        getPage: async () => ({ totalElements: 1, content: [{ id: 88, totalAmount: 99 }] }),
        save: async (req) => { savedCount += 1; return { id: 99, ...req, shares: [{ key: "a", name: "甲", amount: 100 }], totalAmount: 100 }; },
        update: async (id, req) => { updatedPayload = { id, req }; return { id, ...req, shares: [{ key: "a", name: "甲", amount: 100 }], totalAmount: 100 }; },
      },
    },
  }, "calculator, form, calculateBill, saveBill, openSyncModal, syncModalVisible, ensureBillSavedForSync, editingBillId, hasSaved");

  page.calculator.value = { id: 1, name: "测试", config: { fees: [{ key: "rent", name: "房租", emoji: "🏠" }], members: [], rules: [{ name: "默认分账" }] } };
  page.form.value.fees.rent = "100";
  page.form.value.note = "12月房租";
  await page.calculateBill();

  // 未保存时就能打开同步弹窗
  page.openSyncModal();
  assert.equal(page.syncModalVisible.value, true);

  // 同月重复保存：用户点取消不落库
  modalConfirm = false;
  await page.saveBill();
  assert.equal(modalPrompted, true);
  assert.equal(savedCount, 0);

  // 用户点继续保存，通过 ensureBillSavedForSync 一步落库
  modalConfirm = true;
  const saved = await page.ensureBillSavedForSync();
  assert.equal(savedCount, 1);
  assert.equal(saved.id, 99);
  assert.equal(page.hasSaved.value, true);

  // 编辑模式调用 update 而非 save
  page.editingBillId.value = 88;
  page.form.value.note = "更正备注";
  await page.calculateBill();
  await page.saveBill();
  assert.equal(updatedPayload.id, 88);
  assert.equal(updatedPayload.req.note, "更正备注");
});

test("按需垫付试算：未选垫付人不生成转账，按项分别垫付自动抵消净额", () => {
  const shares = [
    { key: "a", name: "李子", amount: 100 },
    { key: "b", name: "小谢", amount: 100 },
    { key: "c", name: "大头", amount: 100 },
  ];
  const fees = [
    { key: "water", name: "水费", amount: 60 },
    { key: "electric", name: "电费", amount: 240 },
  ];
  assert.deepEqual(configHelpers.computeTransfersPreview(shares, fees, null), []);
  assert.deepEqual(configHelpers.computeTransfersPreview(shares, fees, {}), []);

  // 李子垫付电费 240（净收 +140），小谢垫付水费 60（净付 -40），大头未垫付（净付 -100）
  const transfers = configHelpers.computeTransfersPreview(shares, fees, { electric: "a", water: "b" });
  assert.equal(transfers.length, 2);
  assert.equal(transfers[0].fromKey, "c");
  assert.equal(transfers[0].toKey, "a");
  assert.equal(transfers[0].amount, 100);
  assert.equal(transfers[1].fromKey, "b");
  assert.equal(transfers[1].toKey, "a");
  assert.equal(transfers[1].amount, 40);
});

test("按单项展示上次金额参考并仅沿用点击的固定项，且首页正确分离活跃与已归档计算器", async () => {
  const calcPage = setup("src/subpackages/manage/calculator/index.vue", {
    uni: { showToast() {} },
    api: {
      bill: {
        getPage: async () => ({
          content: [{
            id: 5,
            year: 2026,
            month: 11,
            fees: [{ key: "rent", amount: 3000 }, { key: "water", amount: 55 }, { key: "electric", amount: 180 }],
          }],
        }),
      },
    },
  }, "calculator, form, loadLastBillReference, lastFeeAmount, applySingleLastFee, lastBillPeriodLabel");
  calcPage.calculator.value = {
    id: 1,
    config: {
      fees: [
        { key: "rent", name: "房租" },
        { key: "water", name: "水费" },
        { key: "electric", name: "电费" },
      ],
      members: [{ key: "a", name: "李子" }, { key: "b", name: "小谢" }],
      rules: [{ name: "默认分账" }],
    },
  };
  await calcPage.loadLastBillReference();
  assert.equal(calcPage.lastBillPeriodLabel.value, "11月");
  assert.equal(calcPage.lastFeeAmount("rent"), 3000);
  assert.equal(calcPage.lastFeeAmount("water"), 55);
  // 仅点击沿用房租，不动水费和电费这类动态费用
  calcPage.applySingleLastFee("rent");
  assert.equal(calcPage.form.value.fees.rent, "3000");
  assert.equal(calcPage.form.value.fees.water, undefined);
  assert.equal(calcPage.form.value.fees.electric, undefined);

  const homePage = setup("src/pages/home/home.vue", {
    uni: { showToast() {} },
    api: { calculator: {} },
  }, "calculators, activeCalculators, archivedCalculators");
  homePage.calculators.value = [
    { id: 1, name: "现租合租", archived: false, pinned: true },
    { id: 2, name: "旧房合租", archived: true, pinned: false },
  ];
  assert.equal(homePage.activeCalculators.value.length, 1);
  assert.equal(homePage.archivedCalculators.value.length, 1);
});

test("规则编辑器支持每人独立入住天数与先扣固定金额模式并通过校验", () => {
  const page = groupedEditor("choosePreset, changeMode, validate, stepError");
  const rule = page.form.value.config.rules[0];
  page.choosePreset(rule, "memberDays");
  assert.equal(page.form.value.config.useMemberDays, true);
  assert.equal(ruleHelpers.allocationMode(rule.steps[0]), "memberDays");
  assert.equal(page.validate(), "");

  // 切为自定义并配置“先固定扣 200 元，剩余均摊”
  page.choosePreset(rule, "custom");
  rule.steps = [{
    type: "share",
    source: "total",
    sources: ["total"],
    partial: false,
    shares: page.form.value.config.members.map((m) => ({ member: m.key, weight: 1, basis: "" })),
  }];
  page.changeMode(rule, 0, "fixed");
  assert.equal(rule.steps[0].partial, true);
  assert.equal(rule.steps[0].shares[0].basis, "fixed");
  assert.equal(rule.steps.length, 2);
  assert.equal(page.stepError(rule.steps[0]), "");
  assert.equal(page.validate(), "");
});

test("计算页每人入住天数默认满月随月份联动，且口述快填自动回填并触发试算", async () => {
  let lastPreviewReq = null;
  const page = setup("src/subpackages/manage/calculator/index.vue", {
    uni: { showToast() {} },
    api: {
      ai: {
        parseBill: async () => ({
          transcript: "2月水费60电费180，甲住28天乙住14天，甲垫付，备注测试",
          year: 2025,
          month: 2,
          fees: { water: 60, electric: 180 },
          memberDays: { a: 28, b: 14 },
          payers: { "*": "a" },
          note: "备注测试",
          summary: "已快填：水费 ¥60、电费 ¥180",
        }),
      },
      bill: {
        preview: async (req) => {
          lastPreviewReq = req;
          return [
            { key: "a", name: "甲", amount: 160 },
            { key: "b", name: "乙", amount: 80 },
          ];
        },
      },
    },
  }, "calculator, form, voiceTextDraft, submitTextFill, showResult, voiceFillBanner, singlePayerKey");

  page.calculator.value = {
    id: 10,
    name: "合租水电",
    config: {
      useMemberDays: true,
      fees: [{ key: "water", name: "水费" }, { key: "electric", name: "电费" }],
      members: [{ key: "a", name: "甲" }, { key: "b", name: "乙" }],
      rules: [{ name: "按人天" }],
    },
  };
  page.voiceTextDraft.value = "2月水费60电费180，甲住28天乙住14天，甲垫付";
  await page.submitTextFill();

  assert.equal(page.form.value.year, 2025);
  assert.equal(page.form.value.month, 2);
  assert.equal(page.form.value.fees.water, "60");
  assert.equal(page.form.value.fees.electric, "180");
  assert.deepEqual(lastPreviewReq.memberDays, { a: 28, b: 14 });
  assert.equal(page.singlePayerKey.value, "a");
  assert.equal(page.form.value.note, "备注测试");
  assert.equal(page.showResult.value, true);
  assert.match(page.voiceFillBanner.value, /已快填/);
});
