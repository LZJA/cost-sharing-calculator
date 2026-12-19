<template>
  <view class="container" :class="themeClass" :style="themeStyle">
    <!-- 头部 -->
    <view class="header-wrap">
      <CustomHeader title="统计分析" />
    </view>

    <!-- 计算器横向胶囊切换（单行不折行，点击自动滚动居中） -->
    <scroll-view
      v-if="calculators.length"
      class="type-tabs-scroll"
      scroll-x
      scroll-with-animation
      :scroll-left="calcTabScrollLeft"
      :show-scrollbar="false"
      @scroll="onCalcTabScroll"
    >
      <view class="type-tabs">
        <view
          v-for="(calculator, idx) in calculators"
          :key="calculator.id"
          :id="'calc-tab-' + idx"
          class="tab"
          :class="{ active: calculatorId === calculator.id }"
          @tap="switchCalculator(calculator.id, idx)"
        >
          <text v-if="calculator.avatar && calculator.avatar !== '📒'" class="tab-emoji">{{ calculator.avatar }}</text>
          <AppIcon
            v-else
            name="calculator"
            :color="calculatorId === calculator.id ? '#ff6b9d' : '#5a7c9a'"
            :size="26"
          />
          <text class="tab-name">{{ calculator.name }}</text>
        </view>
      </view>
    </scroll-view>

    <!-- 日期区间筛选条 -->
    <view class="filter-panel" @tap="openDatePicker">
      <view class="filter-content">
        <view class="filter-left">
          <AppIcon name="calendar" color="#ff6b9d" :size="28" />
          <text class="filter-text">{{ dateRangeText }}</text>
        </view>
        <view class="filter-right">
          <text class="filter-hint">切换区间</text>
          <text class="iconfont icon-a-icon-down filter-arrow"></text>
        </view>
      </view>
    </view>

    <!-- 加载状态 -->
    <view v-if="loading" class="loading-container">
      <text class="loading-text">加载中...</text>
    </view>

    <!-- 空状态 -->
    <view v-else-if="!loading && !hasData" class="empty-state">
      <view class="empty-icon-circle">
        <AppIcon name="chart-bar" color="#ff6b9d" :size="56" />
      </view>
      <text class="empty-text">暂无统计数据</text>
      <text class="empty-hint">请先在对应分账计算器中保存账单记录</text>
    </view>

    <!-- 统计内容（自然页面滚动，告别双滚动条与裁切） -->
    <view v-else class="content">
      <!-- 核心指标总览卡（高对比白卡 + 同比徽章 + 3 列子指标） -->
      <view class="overview-card">
        <view class="overview-top">
          <view class="overview-main">
            <text class="overview-label">区间总支出</text>
            <text class="overview-total">¥{{ formatAmount(metrics.totalExpense) }}</text>
          </view>
          <view
            class="yoy-badge"
            :class="{
              up: comparison.yearOverYear > 0,
              down: comparison.yearOverYear < 0,
              neutral: comparison.yearOverYear === 0,
            }"
          >
            <text class="yoy-label">同比去年</text>
            <text class="yoy-val">
              {{
                comparison.yearOverYear > 0
                  ? `▲ ${Math.abs(comparison.yearOverYear)}%`
                  : comparison.yearOverYear < 0
                    ? `▼ ${Math.abs(comparison.yearOverYear)}%`
                    : "持平 0%"
              }}
            </text>
          </view>
        </view>

        <view class="overview-grid">
          <view class="overview-cell">
            <text class="cell-label">月均支出</text>
            <text class="cell-val">¥{{ formatAmount(metrics.avgMonthly) }}</text>
            <text class="cell-sub">按有账月份统计</text>
          </view>
          <view class="overview-cell divider">
            <view class="cell-label-row">
              <AppIcon name="trending-up" color="#ff6b9d" :size="22" />
              <text class="cell-label">最高月份</text>
            </view>
            <text class="cell-val rose">¥{{ formatAmount(metrics.maxMonth.amount) }}</text>
            <text class="cell-sub">{{ metrics.maxMonth.month || "-" }}</text>
          </view>
          <view class="overview-cell divider">
            <view class="cell-label-row">
              <AppIcon name="trending-down" color="#1f9d6b" :size="22" />
              <text class="cell-label">最低月份</text>
            </view>
            <text class="cell-val teal">¥{{ formatAmount(metrics.minMonth.amount) }}</text>
            <text class="cell-sub">{{ metrics.minMonth.month || "-" }}</text>
          </view>
        </view>
      </view>

      <!-- 分摊费用统计 -->
      <view class="split-container">
        <view class="section-title-row">
          <AppIcon name="coins" color="#ff6b9d" :size="28" />
          <text class="section-title">分摊费用统计</text>
        </view>
        <view class="split-list">
          <view
            v-for="(item, index) in splitStatistics"
            :key="index"
            class="split-item"
          >
            <view class="split-info">
              <text class="split-name">{{ item.name }}</text>
              <view class="split-val-group">
                <text class="split-amount">¥{{ formatAmount(item.amount) }}</text>
                <text class="pct-pill pink">{{ item.percentage }}%</text>
              </view>
            </view>
            <view class="split-progress">
              <view
                class="split-progress-bar"
                :style="{ width: Math.min(100, Number(item.percentage || 0)) + '%' }"
              ></view>
            </view>
          </view>
        </view>
      </view>

      <!-- 费用类型占比 -->
      <view class="distribution-container">
        <view class="section-title-row">
          <AppIcon name="pie-chart" color="#4e8587" :size="28" />
          <text class="section-title">费用类型占比</text>
        </view>
        <view class="distribution-list">
          <view
            v-for="(item, index) in costDistribution"
            :key="index"
            class="distribution-item"
          >
            <view class="distribution-info">
              <view class="dist-name-row">
                <view class="dist-dot" :style="{ backgroundColor: item.color || '#ff6b9d' }"></view>
                <text class="distribution-name">{{ item.name }}</text>
              </view>
              <view class="split-val-group">
                <text class="distribution-amount">¥{{ formatAmount(item.value) }}</text>
                <text class="pct-pill">{{ item.percentage }}%</text>
              </view>
            </view>
            <view class="distribution-progress">
              <view
                class="distribution-progress-bar"
                :style="{
                  width: Math.min(100, Number(item.percentage || 0)) + '%',
                  backgroundColor: item.color,
                }"
              ></view>
            </view>
          </view>
        </view>
      </view>

      <!-- 图表区域 -->
      <view class="chart-card-shell">
        <view class="chart-tabs">
          <view
            v-for="(tab, index) in chartTabs"
            :key="index"
            class="chart-tab"
            :class="{ active: activeChartTab === index }"
            @tap="switchChartTab(index)"
          >
            {{ tab.name }}
          </view>
        </view>

        <view class="chart-container">
          <!-- 单画布常驻实例：切换趋势/对比/占比/组合时仅更新 option，不再销毁重建原生 Canvas -->
          <view class="chart-wrapper">
            <ECharts
              class="stats-echarts-host"
              canvas-id="statsMainChart"
              :option="activeChartOption"
              :height="300"
            />
          </view>
        </view>
      </view>
    </view>

    <!-- 底部分享按钮（居中对称全宽胶囊） -->
    <view class="bottom-share-bar">
      <view class="share-cta-btn" @click="showShareMenu">
        <AppIcon name="image" color="#ffffff" :size="30" />
        <text class="share-btn-text">生成统计报告</text>
      </view>
    </view>

    <!-- 统计报告分享弹窗 -->
    <ShareReportPoster
      ref="sharePosterRef"
      :data="reportData"
      @close="sharePosterVisible = false"
    />

    <!-- 日期区间筛选底部抽屉（快捷预设 + 一体化年月双选 + 跨度预览） -->
    <view
      v-if="showDatePickerModal"
      class="modal-overlay"
    >
      <view class="modal-backdrop" @tap="closeDatePicker"></view>
      <view class="date-sheet">
        <view class="sheet-header">
          <view>
            <text class="modal-title">选择统计区间</text>
            <text class="sheet-sub">{{ draftRangeSummary }}</text>
          </view>
          <view class="modal-close" @tap="closeDatePicker">
            <text>✕</text>
          </view>
        </view>

        <view class="sheet-body">
          <!-- 快捷区间置顶，高频一键选 -->
          <view class="sheet-section">
            <text class="section-caption">快捷区间</text>
            <view class="quick-grid">
              <view
                v-for="preset in quickPresets"
                :key="preset.key"
                class="quick-chip"
                :class="{ active: activeQuickKey === preset.key }"
                @tap="applyQuickPreset(preset.key)"
              >
                {{ preset.label }}
              </view>
            </view>
          </view>

          <!-- 自定义起止年月（一体化原生年月滚轮） -->
          <view class="sheet-section">
            <text class="section-caption">自定义起止月份</text>
            <view class="range-pickers">
              <picker
                class="range-picker-col"
                mode="date"
                fields="month"
                :value="draftStartMonthValue"
                :start="pickerMinMonth"
                :end="pickerMaxMonth"
                @change="onDraftStartChange"
              >
                <view class="range-box">
                  <text class="range-box-label">开始月份</text>
                  <view class="range-box-val-row">
                    <text class="range-box-val">{{ formatDraftMonth(draftRange.startYear, draftRange.startMonth) }}</text>
                    <text class="iconfont icon-a-icon-down range-caret"></text>
                  </view>
                </view>
              </picker>

              <view class="range-arrow-sep">
                <text class="range-sep-text">至</text>
              </view>

              <picker
                class="range-picker-col"
                mode="date"
                fields="month"
                :value="draftEndMonthValue"
                :start="pickerMinMonth"
                :end="pickerMaxMonth"
                @change="onDraftEndChange"
              >
                <view class="range-box">
                  <text class="range-box-label">结束月份</text>
                  <view class="range-box-val-row">
                    <text class="range-box-val">{{ formatDraftMonth(draftRange.endYear, draftRange.endMonth) }}</text>
                    <text class="iconfont icon-a-icon-down range-caret"></text>
                  </view>
                </view>
              </picker>
            </view>
          </view>
        </view>

        <view class="sheet-footer">
          <button class="btn btn-secondary" @tap="closeDatePicker">取消</button>
          <button class="btn btn-primary" @tap="applyDateFilter">应用筛选</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref, computed, nextTick, onMounted, getCurrentInstance } from "vue";
import { onShow } from "@dcloudio/uni-app";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import { useAppTheme } from "@/utils/theme.js";

const { themeClass, themeStyle, syncChrome } = useAppTheme();
onShow(() => { syncChrome(false); });
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import ECharts from "./components/ECharts.vue";
import ShareReportPoster from "./components/ShareReportPoster.vue";
import {
  buildLineChartOption,
  buildBarChartOption,
  buildPieChartOption,
  buildComboChartOption,
} from "./utils/chartOptions.js";

import {
  fetchStatisticsData,
  processBillData,
  calculateCoreMetrics,
  calculateComparison,
  calculateSplitStatistics,
  calculateCostDistribution,
  getDefaultDateFilter,
  formatDateRangeText,
  findBillByMonth,
  generateLineChartData,
  generateBarChartData,
  generatePieChartData,
  generateComboChartData,
  formatAmount,
} from "./utils/statisticsHelper.js";
import api from "@/api/costSharingApi.js";
import dayjs from "dayjs";

// 获取 URL 参数
const instance = getCurrentInstance();
// 当前统计的计算器
const calculators = ref([]);
const calculatorId = ref(null);

// 加载状态
const loading = ref(false);
const hasData = ref(false);

// 筛选参数
const filterParams = ref({
  startYear: null,
  startMonth: null,
  endYear: null,
  endMonth: null,
});

// 顶部计算器横向 tab 自动居中滚动
const calcTabScrollLeft = ref(0);
let calcTabCurrentScrollLeft = 0;
const onCalcTabScroll = (e) => {
  calcTabCurrentScrollLeft = Number(e?.detail?.scrollLeft || 0);
};
const centerCalcTab = (idx) => {
  if (idx == null || idx < 0) return;
  nextTick(() => {
    try {
      const query = uni.createSelectorQuery().in(instance?.proxy);
      query.select(".type-tabs-scroll").boundingClientRect();
      query.select(`#calc-tab-${idx}`).boundingClientRect();
      query.exec((res) => {
        const containerRect = res?.[0];
        const itemRect = res?.[1];
        if (!containerRect || !itemRect) return;
        const target = Math.max(
          0,
          Math.round(
            calcTabCurrentScrollLeft
              + itemRect.left
              - containerRect.left
              - (containerRect.width - itemRect.width) / 2,
          ),
        );
        calcTabScrollLeft.value = target === calcTabScrollLeft.value ? target + 0.1 : target;
      });
    } catch (_) {}
  });
};

// 日期选择器（底部抽屉 + 草稿态隔离 + 快捷预设高亮）
const showDatePickerModal = ref(false);
const draftRange = ref({
  startYear: dayjs().year(),
  startMonth: 1,
  endYear: dayjs().year(),
  endMonth: dayjs().month() + 1,
});
const pickerMinMonth = computed(() => `${dayjs().year() - 9}-01`);
const pickerMaxMonth = computed(() => `${dayjs().year() + 1}-12`);

const quickPresets = [
  { key: "3m", label: "近3个月" },
  { key: "6m", label: "近6个月" },
  { key: "12m", label: "近12个月" },
  { key: "thisYear", label: "今年全年" },
  { key: "lastYear", label: "去年全年" },
];

const computePresetRange = (key) => {
  const now = dayjs();
  const y = now.year();
  const m = now.month() + 1;
  if (key === "3m") {
    const start = now.subtract(2, "month");
    return { startYear: start.year(), startMonth: start.month() + 1, endYear: y, endMonth: m };
  }
  if (key === "6m") {
    const start = now.subtract(5, "month");
    return { startYear: start.year(), startMonth: start.month() + 1, endYear: y, endMonth: m };
  }
  if (key === "12m") {
    const start = now.subtract(11, "month");
    return { startYear: start.year(), startMonth: start.month() + 1, endYear: y, endMonth: m };
  }
  if (key === "thisYear") {
    return { startYear: y, startMonth: 1, endYear: y, endMonth: 12 };
  }
  if (key === "lastYear") {
    return { startYear: y - 1, startMonth: 1, endYear: y - 1, endMonth: 12 };
  }
  return null;
};

const activeQuickKey = computed(() => {
  const cur = draftRange.value;
  for (const preset of quickPresets) {
    const r = computePresetRange(preset.key);
    if (
      r
      && r.startYear === cur.startYear
      && r.startMonth === cur.startMonth
      && r.endYear === cur.endYear
      && r.endMonth === cur.endMonth
    ) {
      return preset.key;
    }
  }
  return "";
});

const pad2 = (n) => String(n || 1).padStart(2, "0");
const formatDraftMonth = (y, m) => (y && m ? `${y}年${pad2(m)}月` : "请选择");
const draftStartMonthValue = computed(
  () => `${draftRange.value.startYear || dayjs().year()}-${pad2(draftRange.value.startMonth)}`,
);
const draftEndMonthValue = computed(
  () => `${draftRange.value.endYear || dayjs().year()}-${pad2(draftRange.value.endMonth)}`,
);
const draftRangeSummary = computed(() => {
  const { startYear, startMonth, endYear, endMonth } = draftRange.value;
  if (!startYear || !startMonth || !endYear || !endMonth) return "请选择统计时间范围";
  const months = (endYear - startYear) * 12 + (endMonth - startMonth) + 1;
  return `已选 ${Math.max(1, months)} 个月 · ${startYear}年${startMonth}月 至 ${endYear}年${endMonth}月`;
});

// 统计数据
const metrics = ref({
  totalExpense: 0,
  avgMonthly: 0,
  maxMonth: { month: "-", amount: 0 },
  minMonth: { month: "-", amount: 0 },
});

const comparison = ref({
  yearOverYear: 0,
});

const splitStatistics = ref([]);
const costDistribution = ref([]);

// 图表相关
const chartTabs = [
  { name: "趋势", value: "line" },
  { name: "对比", value: "bar" },
  { name: "占比", value: "pie" },
  { name: "组合", value: "combo" },
];
const activeChartTab = ref(0);

// 图表数据
const lineChartData = ref({});
const barChartData = ref({});
const pieChartData = ref({});
const comboChartData = ref({});

const activeChartOption = computed(() => {
  if (activeChartTab.value === 1) return buildBarChartOption(barChartData.value);
  if (activeChartTab.value === 2) return buildPieChartOption(pieChartData.value);
  if (activeChartTab.value === 3) return buildComboChartOption(comboChartData.value);
  return buildLineChartOption(lineChartData.value);
});

// 分享
const sharePosterVisible = ref(false);
const reportData = ref({});
const sharePosterRef = ref(null);

// 日期区间文本
const dateRangeText = computed(() => formatDateRangeText(filterParams.value));

// 加载数据
const loadData = async () => {
  loading.value = true;
  hasData.value = false;

  try {
    if (!calculatorId.value) return;
    const bills = await fetchStatisticsData(calculatorId.value, filterParams.value);

    if (bills.length === 0) {
      loading.value = false;
      return;
    }

    hasData.value = true;

    // 处理数据
    const processed = processBillData(bills);

    // 计算核心指标
    metrics.value = calculateCoreMetrics(processed.sortedBills);

    // 计算同比
    const currentMonth =
      processed.sortedBills[processed.sortedBills.length - 1];
    const lastYearMonth = findBillByMonth(
      processed.sortedBills,
      currentMonth.year - 1,
      currentMonth.month,
    );

    comparison.value = calculateComparison(
      currentMonth,
      null, // 不需要环比数据
      lastYearMonth,
    );

    // 计算分摊统计
    splitStatistics.value = calculateSplitStatistics(processed.sortedBills);

    // 计算费用分布
    costDistribution.value = calculateCostDistribution(processed.sortedBills);

    // 生成图表数据
    lineChartData.value = generateLineChartData(processed);
    barChartData.value = generateBarChartData(processed);
    pieChartData.value = generatePieChartData(costDistribution.value);
    comboChartData.value = generateComboChartData(
      processed,
      metrics.value.avgMonthly,
    );

    // 准备报告数据
    reportData.value = {
      title: calculators.value.find((item) => item.id === calculatorId.value)?.name || "统计报告",
      dateRange: dateRangeText.value,
      metrics: metrics.value,
      comparison: comparison.value,
      splitStatistics: splitStatistics.value,
      costDistribution: costDistribution.value,
      chartData: lineChartData.value,
    };
  } catch (error) {
    console.error("加载统计数据失败", error);
    uni.showToast({
      title: "加载失败",
      icon: "none",
    });
  } finally {
    loading.value = false;
  }
};

const switchCalculator = (id, idx) => {
  const targetIdx = typeof idx === "number"
    ? idx
    : calculators.value.findIndex((item) => item.id === id);
  centerCalcTab(targetIdx);
  if (calculatorId.value === id) return;
  calculatorId.value = id;
  loadData();
};

// 切换图表标签（单画布仅更新 option，无需重建）
const switchChartTab = (index) => {
  activeChartTab.value = index;
};

// 打开日期区间筛选抽屉
const openDatePicker = () => {
  draftRange.value = { ...filterParams.value };
  showDatePickerModal.value = true;
};

// 快捷预设点击
const applyQuickPreset = (key) => {
  const next = computePresetRange(key);
  if (next) draftRange.value = next;
};

const monthNum = (y, m) => Number(y) * 12 + Number(m);

// 起止年月变更（自动保持 start <= end）
const onDraftStartChange = (e) => {
  const [yStr, mStr] = String(e?.detail?.value || "").split("-");
  const y = Number(yStr);
  const m = Number(mStr);
  if (!y || !m) return;
  draftRange.value.startYear = y;
  draftRange.value.startMonth = m;
  if (monthNum(y, m) > monthNum(draftRange.value.endYear, draftRange.value.endMonth)) {
    draftRange.value.endYear = y;
    draftRange.value.endMonth = m;
  }
};

const onDraftEndChange = (e) => {
  const [yStr, mStr] = String(e?.detail?.value || "").split("-");
  const y = Number(yStr);
  const m = Number(mStr);
  if (!y || !m) return;
  draftRange.value.endYear = y;
  draftRange.value.endMonth = m;
  if (monthNum(y, m) < monthNum(draftRange.value.startYear, draftRange.value.startMonth)) {
    draftRange.value.startYear = y;
    draftRange.value.startMonth = m;
  }
};

const setLast12Months = () => {
  const range = computePresetRange("12m");
  if (range) {
    filterParams.value = { ...range };
    draftRange.value = { ...range };
  }
};

// 关闭日期选择器（取消不污染已生效筛选）
const closeDatePicker = () => {
  showDatePickerModal.value = false;
};

// 应用日期筛选
const applyDateFilter = () => {
  filterParams.value = { ...draftRange.value };
  closeDatePicker();
  loadData();
};

// 显示分享菜单
const showShareMenu = () => {
  if (sharePosterRef.value) {
    sharePosterRef.value.show();
  }
};

// 页面加载
onMounted(async () => {
  // 获取页面参数
  const pages = getCurrentPages();
  const currentPage = pages[pages.length - 1];
  const options = currentPage.options || {};

  calculators.value = (await api.calculator.getAll()) || [];
  const requested = options.calculatorId ? Number(options.calculatorId) : null;
  calculatorId.value =
    calculators.value.find((item) => item.id === requested)?.id ||
    calculators.value[0]?.id ||
    null;

  const activeIdx = calculators.value.findIndex((item) => item.id === calculatorId.value);
  if (activeIdx > 0) centerCalcTab(activeIdx);

  // 设置默认为最近12个月
  setLast12Months();
  // 加载数据
  loadData();
});

defineExpose({
  formatAmount,
});
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  padding-bottom: calc(164rpx + env(safe-area-inset-bottom));
  box-sizing: border-box;
  background: var(--theme-bg);
}

.header-wrap {
  padding: 0 24rpx;
}

.type-tabs-scroll {
  width: 100%;
  white-space: nowrap;
  padding: 0 0 14rpx;
  box-sizing: border-box;
}
.type-tabs {
  display: inline-flex;
  align-items: center;
  gap: 14rpx;
  padding: 0 24rpx;
}
.tab {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
  height: 70rpx;
  padding: 0 24rpx;
  border-radius: 999rpx;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.72));
  border: 1.5rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.9));
  color: var(--theme-text-sub, #4b6884);
  font-size: 26rpx;
  font-weight: 600;
  white-space: nowrap;
  transition: all 0.2s ease;
}
.tab.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-accent-solid, #d64580);
  font-weight: 700;
  border-color: var(--theme-accent-solid, #ff6b9d);
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(255, 107, 157, 0.22));
}
.tab-emoji {
  font-size: 28rpx;
  line-height: 1;
}
.tab-name {
  white-space: nowrap;
}

.filter-panel {
  padding: 4rpx 24rpx 20rpx;
}
.filter-content {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 20rpx 24rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 22rpx;
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(90, 124, 154, 0.07));
}
.filter-left {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.filter-text {
  font-size: 27rpx;
  color: var(--theme-text-main, #243b53);
  font-weight: 700;
}
.filter-right {
  display: flex;
  align-items: center;
  gap: 4rpx;
}
.filter-hint {
  font-size: 22rpx;
  color: var(--theme-text-muted, #7c95aa);
  font-weight: 600;
}
.filter-arrow {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32rpx;
  height: 32rpx;
  font-size: 28rpx;
  line-height: 1;
  color: var(--theme-text-muted, #7c95aa);
}

.loading-container,
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  margin: 0 24rpx;
  padding: 96rpx 36rpx;
  border-radius: 28rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.9));
  border: 1rpx solid var(--theme-card-border, transparent);
  box-shadow: var(--theme-card-shadow, 0 10rpx 28rpx rgba(90, 124, 154, 0.08));
  gap: 14rpx;
}
.loading-text,
.empty-text {
  font-size: 29rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
}
.empty-hint {
  font-size: 24rpx;
  color: var(--theme-text-muted, #7c95aa);
}
.empty-icon-circle {
  width: 108rpx;
  height: 108rpx;
  margin-bottom: 8rpx;
  border-radius: 50%;
  background: var(--theme-badge-bg, #fff0f6);
  display: flex;
  align-items: center;
  justify-content: center;
}

.content {
  padding: 0 24rpx 24rpx;
  box-sizing: border-box;
}

/* 核心指标总览卡 */
.overview-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.95));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 28rpx;
  padding: 28rpx 26rpx 24rpx;
  margin-bottom: 20rpx;
  box-shadow: var(--theme-card-shadow, 0 12rpx 30rpx rgba(90, 124, 154, 0.09));
}
.overview-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16rpx;
  padding-bottom: 22rpx;
  border-bottom: 1rpx solid var(--theme-divider, #eef3f7);
}
.overview-main {
  flex: 1;
  min-width: 0;
}
.overview-label {
  display: block;
  font-size: 23rpx;
  color: var(--theme-text-muted, #7a93aa);
  font-weight: 600;
  margin-bottom: 8rpx;
}
.overview-total {
  display: block;
  font-size: 48rpx;
  font-weight: 900;
  color: var(--theme-text-main, #243b53);
  line-height: 1.1;
  letter-spacing: -0.5rpx;
}
.yoy-badge {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4rpx;
  padding: 10rpx 18rpx;
  border-radius: 18rpx;
}
.yoy-badge.up {
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
}
.yoy-badge.down {
  background: rgba(16, 185, 129, 0.14);
  color: var(--theme-inc-color, #168659);
}
.yoy-badge.neutral {
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-muted, #64748b);
}
.yoy-label {
  font-size: 20rpx;
  opacity: 0.8;
  font-weight: 600;
}
.yoy-val {
  font-size: 24rpx;
  font-weight: 800;
}

.overview-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  padding-top: 20rpx;
}
.overview-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6rpx;
  padding: 0 8rpx;
}
.overview-cell.divider {
  border-left: 1rpx solid var(--theme-divider, #eef3f7);
}
.cell-label-row {
  display: flex;
  align-items: center;
  gap: 4rpx;
}
.cell-label {
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
  font-weight: 600;
}
.cell-val {
  font-size: 28rpx;
  font-weight: 800;
  color: var(--theme-text-main, #243b53);
}
.cell-val.rose {
  color: var(--theme-accent-solid, #d64580);
}
.cell-val.teal {
  color: var(--theme-inc-color, #1f9d6b);
}
.cell-sub {
  font-size: 20rpx;
  color: var(--theme-text-muted, #8fa4b8);
}

.split-container,
.distribution-container {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.94));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 28rpx;
  padding: 26rpx 26rpx 28rpx;
  margin-bottom: 20rpx;
  box-shadow: var(--theme-card-shadow, 0 10rpx 28rpx rgba(90, 124, 154, 0.08));
}
.section-title-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
  margin-bottom: 22rpx;
}
.section-title {
  font-size: 29rpx;
  font-weight: 800;
  color: var(--theme-text-main, #243b53);
}

.split-list,
.distribution-list {
  display: flex;
  flex-direction: column;
  gap: 22rpx;
}
.split-item,
.distribution-item {
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}
.split-info,
.distribution-info {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12rpx;
}
.dist-name-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
}
.dist-dot {
  width: 14rpx;
  height: 14rpx;
  border-radius: 50%;
  flex-shrink: 0;
}
.split-name,
.distribution-name {
  font-size: 27rpx;
  color: var(--theme-text-main, #334e68);
  font-weight: 700;
}
.split-val-group {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
}
.split-amount,
.distribution-amount {
  font-size: 28rpx;
  color: var(--theme-text-main, #243b53);
  font-weight: 800;
}
.pct-pill {
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 20rpx;
  font-weight: 700;
}
.pct-pill.pink {
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
}

.split-progress,
.distribution-progress {
  height: 14rpx;
  background: var(--theme-surface-soft, #eef3f7);
  border-radius: 999rpx;
  overflow: hidden;
}
.split-progress-bar {
  height: 100%;
  background: var(--theme-accent, linear-gradient(90deg, #ff7eb3 0%, #ff9a9e 100%));
  border-radius: 999rpx;
  transition: width 0.4s ease;
}
.distribution-progress-bar {
  height: 100%;
  border-radius: 999rpx;
  transition: width 0.4s ease;
}

.chart-card-shell {
  margin-bottom: 20rpx;
}
.chart-tabs {
  display: flex;
  gap: 8rpx;
  padding: 8rpx;
  margin-bottom: 16rpx;
  border-radius: 22rpx;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.72));
  border: 1rpx solid var(--theme-card-border, transparent);
}
.chart-tab {
  flex: 1;
  padding: 16rpx 8rpx;
  text-align: center;
  border-radius: 16rpx;
  font-size: 25rpx;
  color: var(--theme-text-sub, #5a7c9a);
  font-weight: 600;
  transition: all 0.2s ease;
}
.chart-tab.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-accent-solid, #d64580);
  font-weight: 700;
  box-shadow: var(--theme-card-shadow, 0 4rpx 12rpx rgba(90, 124, 154, 0.1));
}
.chart-container {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.95));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 28rpx;
  padding: 24rpx;
  box-shadow: var(--theme-card-shadow, 0 10rpx 28rpx rgba(90, 124, 154, 0.08));
}
.chart-wrapper {
  display: block;
  width: 100%;
  min-height: 600rpx;
}
.stats-echarts-host {
  display: block;
  width: 100%;
}

/* 日期区间筛选底部抽屉 */
.modal-overlay {
  position: fixed;
  inset: 0;
  z-index: 1000;
  display: flex;
  align-items: flex-end;
  justify-content: center;
}
.modal-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.56);
}
.date-sheet {
  position: relative;
  z-index: 1;
  width: 100%;
  background: var(--theme-card-solid, #ffffff);
  border-top: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 32rpx 32rpx 0 0;
  overflow: hidden;
  box-shadow: 0 -16rpx 48rpx rgba(15, 23, 42, 0.24);
}
.sheet-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  padding: 28rpx 32rpx 22rpx;
  border-bottom: 1rpx solid var(--theme-divider, #eef3f7);
}
.modal-title {
  display: block;
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #243b53);
}
.sheet-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 23rpx;
  color: var(--theme-text-muted, #7c95aa);
  font-weight: 500;
}
.modal-close {
  width: 54rpx;
  height: 54rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f3f6fa);
  color: var(--theme-text-sub, #64748b);
  font-size: 28rpx;
  flex-shrink: 0;
}
.sheet-body {
  padding: 26rpx 32rpx 16rpx;
}
.sheet-section {
  margin-bottom: 28rpx;
}
.sheet-section:last-child {
  margin-bottom: 10rpx;
}
.section-caption {
  display: block;
  margin-bottom: 14rpx;
  color: var(--theme-text-sub, #4b6884);
  font-weight: 700;
  font-size: 25rpx;
}
.quick-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
}
.quick-chip {
  padding: 14rpx 24rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f4f7fb);
  border: 1.5rpx solid var(--theme-input-border, #e3ecf4);
  color: var(--theme-text-sub, #4b6884);
  font-size: 24rpx;
  font-weight: 600;
  transition: all 0.15s ease;
}
.quick-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #d64580);
  font-weight: 700;
}
.quick-chip:active {
  transform: scale(0.97);
}

.range-pickers {
  display: flex;
  align-items: center;
  gap: 14rpx;
}
.range-picker-col {
  flex: 1;
  min-width: 0;
}
.range-box {
  padding: 18rpx 20rpx;
  border-radius: 20rpx;
  background: var(--theme-input-bg, #f7fafd);
  border: 1.5rpx solid var(--theme-input-border, #e1ebf3);
}
.range-box-label {
  display: block;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7c95aa);
  font-weight: 600;
  margin-bottom: 8rpx;
}
.range-box-val-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8rpx;
}
.range-box-val {
  font-size: 28rpx;
  font-weight: 800;
  color: var(--theme-text-main, #243b53);
  white-space: nowrap;
}
.range-caret {
  font-size: 26rpx;
  color: var(--theme-text-muted, #8ba1af);
  line-height: 1;
}
.range-arrow-sep {
  flex-shrink: 0;
  width: 44rpx;
  height: 44rpx;
  border-radius: 50%;
  background: var(--theme-badge-bg, #fff0f6);
  display: flex;
  align-items: center;
  justify-content: center;
}
.range-sep-text {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-badge-text, #d64580);
}

.sheet-footer {
  padding: 20rpx 32rpx calc(24rpx + env(safe-area-inset-bottom));
  border-top: 1rpx solid var(--theme-divider, #eef3f7);
  display: flex;
  gap: 16rpx;
}
.btn {
  flex: 1;
  height: 84rpx;
  border-radius: 999rpx;
  font-size: 28rpx;
  font-weight: 700;
  border: none;
  display: flex;
  align-items: center;
  justify-content: center;
  &::after {
    border: none;
  }
}
.btn-primary {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #fff);
  box-shadow: var(--theme-card-shadow, 0 8rpx 20rpx rgba(255, 126, 179, 0.28));
}
.btn-secondary {
  background: var(--theme-surface-soft, #edf3f8);
  color: var(--theme-text-sub, #5a7c9a);
}

/* 底部分享按钮（对称居中全宽胶囊） */
.bottom-share-bar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 18rpx 28rpx calc(18rpx + env(safe-area-inset-bottom));
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.94));
  backdrop-filter: blur(12px);
  border-top: 1rpx solid var(--theme-card-border, rgba(90, 124, 154, 0.12));
  box-shadow: var(--theme-card-shadow, 0 -8rpx 24rpx rgba(90, 124, 154, 0.08));
  z-index: 20;
  box-sizing: border-box;
}
.share-cta-btn {
  width: 100%;
  height: 88rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  box-shadow: var(--theme-card-shadow, 0 10rpx 24rpx rgba(255, 126, 179, 0.3));
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  transition: transform 0.12s ease;
}
.share-cta-btn:active {
  transform: scale(0.98);
}
.share-btn-text {
  color: var(--theme-accent-text, #ffffff);
  font-size: 30rpx;
  font-weight: 700;
}
</style>
