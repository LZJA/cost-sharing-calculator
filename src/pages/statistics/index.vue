<template>
  <view class="container">
    <view class="status-bar" :style="{ height: statusBarHeight + 'px' }"></view>

    <view class="header">
      <text class="header-title">统计分析</text>
      <view class="mode-switch">
        <view class="mode-tab" :class="{ active: activeDomain === 'ledger' }" @tap="activeDomain = 'ledger'">
          <AppIcon name="wallet" :color="activeDomain === 'ledger' ? '#ff6b9d' : '#5a7c9a'" :size="28" />
          <text>记账簿</text>
        </view>
        <view class="mode-tab" :class="{ active: activeDomain === 'split' }" @tap="switchToSplitDomain">
          <AppIcon name="calculator" :color="activeDomain === 'split' ? '#ff6b9d' : '#5a7c9a'" :size="28" />
          <text>分账账单</text>
        </view>
      </view>
    </view>

    <!-- 记账簿统计视图 -->
    <template v-if="activeDomain === 'ledger'">
      <!-- 按月 / 按年切换 + 时间选择 -->
      <view class="period-bar">
        <view class="granularity-tabs">
          <view class="gran-tab" :class="{ active: periodType === 'MONTH' }" @tap="setPeriodType('MONTH')">按月</view>
          <view class="gran-tab" :class="{ active: periodType === 'YEAR' }" @tap="setPeriodType('YEAR')">按年</view>
        </view>
        <view class="period-nav">
          <view class="nav-arrow" @tap="shiftPeriod(-1)">‹</view>
          <text class="period-label">{{ periodType === "MONTH" ? `${year}年${month}月` : `${year}年` }}</text>
          <view class="nav-arrow" @tap="shiftPeriod(1)">›</view>
        </view>
      </view>

      <!-- 核心指标卡 -->
      <view class="kpi-grid">
        <view class="kpi-card primary">
          <text class="kpi-label">{{ periodType === "MONTH" ? "本月总支出" : "本年总支出" }}</text>
          <text class="kpi-val">¥{{ formatMoney(stats.totalExpense) }}</text>
          <text class="kpi-sub" :class="{ up: stats.expenseChangePercent > 0, down: stats.expenseChangePercent < 0 }">
            较上期 {{ stats.expenseChangePercent > 0 ? "▲" : stats.expenseChangePercent < 0 ? "▼" : "─" }}
            {{ Math.abs(stats.expenseChangePercent || 0) }}%
          </text>
        </view>
        <view class="kpi-card">
          <text class="kpi-label">总收入</text>
          <text class="kpi-val income">¥{{ formatMoney(stats.totalIncome) }}</text>
          <text class="kpi-sub">结余 ¥{{ formatMoney(stats.balance) }}</text>
        </view>
        <view class="kpi-card">
          <text class="kpi-label">{{ periodType === "MONTH" ? "日均支出" : "月均支出" }}</text>
          <text class="kpi-val">¥{{ formatMoney(stats.avgExpense) }}</text>
          <text class="kpi-sub">共 {{ stats.entryCount }} 笔</text>
        </view>
      </view>

      <!-- AI 消费洞察卡片 -->
      <view class="section-card ai-insight-card">
        <view class="card-head">
          <view class="card-title-row">
            <AppIcon name="sparkles" color="#ff6b9d" :size="30" />
            <text class="card-title">AI 消费简评</text>
          </view>
          <button class="ai-btn" :loading="insightLoading" :disabled="insightLoading" @tap="generateAiInsight">
            {{ insight ? "重新分析" : "生成简评" }}
          </button>
        </view>
        <view v-if="insight" class="insight-body">
          <text class="insight-headline">{{ insight.headline }}</text>
          <view v-for="(item, idx) in insight.highlights" :key="'h' + idx" class="insight-item">
            <text class="dot">•</text>
            <text>{{ item }}</text>
          </view>
          <view v-if="insight.suggestions?.length" class="insight-tips">
            <view class="tips-title-row">
              <AppIcon name="lightbulb" color="#d64580" :size="26" />
              <text class="tips-title">优化建议</text>
            </view>
            <text v-for="(tip, idx) in insight.suggestions" :key="'s' + idx" class="tip-line">
              {{ idx + 1 }}. {{ tip }}
            </text>
          </view>
        </view>
        <text v-else class="insight-placeholder">
          点击「生成简评」，由 AI 分析你的消费结构并给出实用省钱建议。
        </text>
        <text class="ai-card-disclaimer">内容由AI生成，仅供参考</text>
      </view>

      <!-- 趋势柱状图（超轻量无依赖可视化） -->
      <view class="section-card">
        <view class="card-head">
          <view class="card-title-row">
            <AppIcon name="chart-bar" color="#5a7c9a" :size="30" />
            <text class="card-title">{{ periodType === "MONTH" ? "每日支出趋势" : "月度支出趋势" }}</text>
          </view>
          <text v-if="selectedTrendPoint" class="trend-focus">
            {{ selectedTrendPoint.label }}：支 ¥{{ formatMoney(selectedTrendPoint.expense) }}
          </text>
        </view>
        <view v-if="!hasExpenseData" class="empty-inline">本期暂无支出数据</view>
        <scroll-view v-else class="bar-scroll" scroll-x>
          <view class="bar-chart">
            <view
              v-for="(point, idx) in stats.trend"
              :key="point.label"
              class="bar-col"
              :class="{ active: selectedTrendIdx === idx }"
              @tap="selectedTrendIdx = idx"
            >
              <text v-if="point.expense > 0" class="bar-val">{{ formatCompactMoney(point.expense) }}</text>
              <view class="bar-track">
                <view class="bar-fill" :style="{ height: barHeightPercent(point.expense) + '%' }"></view>
              </view>
              <text class="bar-label">{{ point.label.replace("日", "") }}</text>
            </view>
          </view>
        </scroll-view>
      </view>

      <!-- 分类占比排行 -->
      <view class="section-card">
        <view class="card-head">
          <view class="card-title-row">
            <AppIcon name="pie-chart" color="#5a7c9a" :size="30" />
            <text class="card-title">分类占比排行</text>
          </view>
          <view class="mini-switch">
            <text class="mini-btn" :class="{ active: rankType === 'EXPENSE' }" @tap="rankType = 'EXPENSE'">支出</text>
            <text class="mini-btn" :class="{ active: rankType === 'INCOME' }" @tap="rankType = 'INCOME'">收入</text>
          </view>
        </view>
        <view v-if="!activeCategories.length" class="empty-inline">暂无分类统计数据</view>
        <view v-else class="rank-list">
          <view v-for="(cat, idx) in activeCategories" :key="cat.categoryKey" class="rank-item">
            <view class="rank-emoji" :style="{ background: catVisual(cat.categoryKey).bg }">
              <AppIcon :name="catVisual(cat.categoryKey).icon" :color="catVisual(cat.categoryKey).color" :size="34" />
            </view>
            <view class="rank-main">
              <view class="rank-top">
                <text class="rank-name">{{ cat.categoryName }} <text class="rank-count">({{ cat.count }}笔)</text></text>
                <text class="rank-amount">¥{{ formatMoney(cat.amount) }} · {{ cat.percentage }}%</text>
              </view>
              <view class="rank-track">
                <view
                  class="rank-bar"
                  :style="{ width: Math.max(4, cat.percentage) + '%', background: barColor(idx) }"
                ></view>
              </view>
            </view>
          </view>
        </view>
      </view>

      <!-- 本期大额支出 Top 5 -->
      <view v-if="stats.topExpenses?.length" class="section-card">
        <view class="card-head">
          <view class="card-title-row">
            <AppIcon name="flame" color="#ff6b9d" :size="30" />
            <text class="card-title">单笔支出排行</text>
          </view>
          <text class="card-hint">可一键去分账</text>
        </view>
        <view v-for="(entry, idx) in stats.topExpenses" :key="entry.id" class="top-row">
          <text class="top-index">{{ idx + 1 }}</text>
          <view class="top-icon-badge" :style="{ background: catVisual(entry.categoryKey).bg }">
            <AppIcon :name="catVisual(entry.categoryKey).icon" :color="catVisual(entry.categoryKey).color" :size="30" />
          </view>
          <view class="top-info">
            <text class="top-title">{{ entry.title }}</text>
            <text class="top-date">{{ entry.entryDate }} · {{ entry.categoryName }}</text>
          </view>
          <text class="top-amount">¥{{ formatMoney(entry.amount) }}</text>
          <text class="top-split" @tap="openSplitPicker(entry)">分账</text>
        </view>
      </view>
    </template>

    <!-- 分账账单统计入口 -->
    <template v-else>
      <view class="section-card split-entry-card">
        <view class="split-hero-badge">
          <AppIcon name="chart-bar" color="#ff6b9d" :size="56" />
        </view>
        <text class="split-hero-title">分账计算器深度图表统计</text>
        <text class="split-hero-desc">查看各分账计算器的月度趋势折线图、费用构成饼图、成员分摊占比及生成分享报表海报。</text>
        <button class="split-open-btn" @tap="openFullSplitStatistics">进入分账统计报表 →</button>
      </view>

      <view v-if="calculators.length" class="section-card">
        <text class="card-title">我的分账计算器</text>
        <view v-for="calc in calculators" :key="calc.id" class="calc-link-row" @tap="openFullSplitStatistics">
          <text class="calc-icon">{{ calc.avatar || "📒" }}</text>
          <view class="calc-copy">
            <text class="calc-name">{{ calc.name }}</text>
            <text class="calc-desc">{{ calc.description || "查看历史账单与趋势图表" }}</text>
          </view>
          <text class="calc-arrow">查看 ›</text>
        </view>
      </view>
    </template>

    <!-- 微信 AI 合规声明 -->
    <view class="ai-disclaimer-footer">
      <text class="ai-disclaimer-text">AI 消费简评等内容由AI生成，仅供参考</text>
    </view>

    <!-- 分账计算器选择弹窗 -->
    <view v-if="splitModalVisible" class="modal-mask" @tap="splitModalVisible = false">
      <view class="modal-sheet" @tap.stop>
        <view class="sheet-header">
          <text class="sheet-title">选择分账计算器</text>
          <text class="sheet-close" @tap="splitModalVisible = false">✕</text>
        </view>
        <scroll-view class="sheet-body" scroll-y>
          <view class="sheet-body-inner">
          <view v-for="calc in calculators" :key="calc.id" class="calc-link-row" @tap="goSplit(calc)">
            <text class="calc-icon">{{ calc.avatar || "📒" }}</text>
            <view class="calc-copy">
              <text class="calc-name">{{ calc.name }}</text>
              <text class="calc-desc">{{ calc.description || "点击带入金额去分账" }}</text>
            </view>
            <text class="calc-arrow">分账 ›</text>
          </view>
          </view>
        </scroll-view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, onMounted, ref } from "vue";
import { onShow } from "@dcloudio/uni-app";
import dayjs from "dayjs";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { getCategoryVisual } from "@/utils/icons.js";
import { buildSplitPrefill, formatCompactMoney, formatMoney, savePendingSplitTransfer } from "@/utils/ledger.js";

const statusBarHeight = ref(20);
const activeDomain = ref("ledger");
const periodType = ref("MONTH");
const year = ref(dayjs().year());
const month = ref(dayjs().month() + 1);
const rankType = ref("EXPENSE");
const selectedTrendIdx = ref(-1);

const stats = ref({
  periodType: "MONTH",
  totalExpense: 0,
  totalIncome: 0,
  balance: 0,
  avgExpense: 0,
  entryCount: 0,
  previousExpense: 0,
  expenseChangePercent: 0,
  expenseCategories: [],
  incomeCategories: [],
  trend: [],
  topExpenses: [],
});

const insight = ref(null);
const insightLoading = ref(false);
const calculators = ref([]);
const splitModalVisible = ref(false);
const targetEntry = ref(null);

const palette = ["#ff6b9d", "#5b9bd5", "#4cc9a0", "#f6ad55", "#9f7aea", "#f56565", "#38b2ac"];
const barColor = (idx) => palette[idx % palette.length];
const catVisual = (key) => getCategoryVisual(key);

const activeCategories = computed(() =>
  rankType.value === "INCOME" ? stats.value.incomeCategories || [] : stats.value.expenseCategories || []
);

const maxTrendExpense = computed(() => {
  const values = (stats.value.trend || []).map((p) => Number(p.expense || 0));
  return Math.max(0, ...values);
});

const hasExpenseData = computed(() => maxTrendExpense.value > 0);

const selectedTrendPoint = computed(() => {
  if (selectedTrendIdx.value < 0) return null;
  return (stats.value.trend || [])[selectedTrendIdx.value] || null;
});

const barHeightPercent = (amount) => {
  const max = maxTrendExpense.value;
  if (!max || !amount) return 0;
  return Math.max(6, Math.round((Number(amount) / max) * 100));
};

const loadStatistics = async () => {
  try {
    const params = { year: year.value };
    if (periodType.value === "MONTH") params.month = month.value;
    const data = await api.ledger.statistics(params);
    stats.value = data || stats.value;
    selectedTrendIdx.value = -1;
  } catch (_) {}
};

const setPeriodType = (next) => {
  if (periodType.value === next) return;
  periodType.value = next;
  insight.value = null;
  loadStatistics();
};

const shiftPeriod = (delta) => {
  if (periodType.value === "MONTH") {
    const target = dayjs(`${year.value}-${String(month.value).padStart(2, "0")}-01`).add(delta, "month");
    year.value = target.year();
    month.value = target.month() + 1;
  } else {
    year.value += delta;
  }
  insight.value = null;
  loadStatistics();
};

const generateAiInsight = async () => {
  if (insightLoading.value) return;
  insightLoading.value = true;
  try {
    const payload = { year: year.value };
    if (periodType.value === "MONTH") payload.month = month.value;
    insight.value = await api.ai.ledgerInsight(payload);
  } catch (_) {
  } finally {
    insightLoading.value = false;
  }
};

const loadCalculators = async () => {
  try {
    calculators.value = (await api.calculator.getAll()) || [];
  } catch (_) {}
};

const switchToSplitDomain = () => {
  activeDomain.value = "split";
  loadCalculators();
};

const openFullSplitStatistics = () => {
  uni.navigateTo({ url: "/subpackages/statistics/index" });
};

const openSplitPicker = async (entry) => {
  targetEntry.value = entry;
  await loadCalculators();
  if (!calculators.value.length) {
    uni.showToast({ title: "请先创建一个分账计算器", icon: "none" });
    return;
  }
  splitModalVisible.value = true;
};

const goSplit = (calc) => {
  if (!targetEntry.value) return;
  savePendingSplitTransfer(buildSplitPrefill([targetEntry.value], calc));
  splitModalVisible.value = false;
  uni.navigateTo({ url: `/pages/calculator/index?id=${calc.id}&fromLedger=1` });
};

onMounted(() => {
  uni.getSystemInfo({
    success: (res) => { statusBarHeight.value = res.statusBarHeight || 20; },
    fail: () => { statusBarHeight.value = 20; },
  });
});

onShow(() => {
  loadStatistics();
  if (activeDomain.value === "split") loadCalculators();
});
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  padding: 0 24rpx 60rpx;
  background: linear-gradient(135deg, #a8edea 0%, #fed6e3 50%, #ffecd2 100%);
}
.status-bar { width: 100%; }
.header {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
  padding: 20rpx 0 24rpx;
}
.header-title { font-size: 40rpx; font-weight: 800; color: #3c5873; }
.mode-switch {
  display: flex;
  background: rgba(255, 255, 255, 0.6);
  border-radius: 999rpx;
  padding: 6rpx;
}
.mode-tab {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  padding: 14rpx 0;
  border-radius: 999rpx;
  font-size: 28rpx;
  line-height: 1;
  font-weight: 600;
  color: #5a7c9a;
}
.mode-tab.active {
  background: #fff;
  color: #ff6b9d;
  box-shadow: 0 4rpx 14rpx rgba(90, 124, 154, 0.14);
}

.period-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20rpx;
}
.granularity-tabs {
  display: flex;
  background: rgba(255, 255, 255, 0.6);
  border-radius: 999rpx;
  padding: 4rpx;
}
.gran-tab {
  padding: 10rpx 24rpx;
  border-radius: 999rpx;
  font-size: 24rpx;
  color: #5a7c9a;
  font-weight: 600;
}
.gran-tab.active { background: #5a7c9a; color: #fff; }
.period-nav { display: flex; align-items: center; gap: 14rpx; }
.nav-arrow {
  width: 52rpx;
  height: 52rpx;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.7);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 34rpx;
  color: #5a7c9a;
  font-weight: 700;
}
.period-label { font-size: 30rpx; font-weight: 700; color: #3c5873; min-width: 150rpx; text-align: center; }

.kpi-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 16rpx; margin-bottom: 20rpx; }
.kpi-card {
  background: rgba(255, 255, 255, 0.85);
  border-radius: 24rpx;
  padding: 24rpx;
  box-shadow: 0 8rpx 22rpx rgba(90, 124, 154, 0.08);
}
.kpi-card.primary { grid-column: 1 / -1; background: linear-gradient(135deg, rgba(255, 255, 255, 0.94) 0%, rgba(255, 240, 246, 0.92) 100%); }
.kpi-label { display: block; font-size: 24rpx; color: #7a93aa; }
.kpi-val { display: block; margin-top: 8rpx; font-size: 40rpx; font-weight: 800; color: #334e68; }
.kpi-val.income { color: #1f9d6b; }
.kpi-sub { display: block; margin-top: 8rpx; font-size: 22rpx; color: #7a93aa; }
.kpi-sub.up { color: #e05279; font-weight: 600; }
.kpi-sub.down { color: #1f9d6b; font-weight: 600; }

.section-card {
  background: rgba(255, 255, 255, 0.86);
  border-radius: 26rpx;
  padding: 26rpx 24rpx;
  margin-bottom: 22rpx;
  box-shadow: 0 8rpx 24rpx rgba(90, 124, 154, 0.08);
}
.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 18rpx;
}
.card-title { font-size: 30rpx; font-weight: 800; color: #334e68; }
.card-hint { font-size: 22rpx; color: #7a93aa; }
.trend-focus { font-size: 22rpx; color: #ff6b9d; font-weight: 700; }

.ai-insight-card { border: 2rpx solid rgba(255, 154, 184, 0.35); }
.ai-btn {
  margin: 0;
  padding: 0 24rpx;
  height: 60rpx;
  line-height: 60rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
  color: #fff;
  font-size: 24rpx;
  font-weight: 700;
  border: none;
}
.ai-btn::after { border: none; }
.insight-placeholder { font-size: 25rpx; color: #7a93aa; line-height: 1.5; }
.insight-headline { display: block; font-size: 28rpx; font-weight: 700; color: #334e68; margin-bottom: 12rpx; }
.insight-item { display: flex; gap: 10rpx; font-size: 25rpx; color: #4b6884; line-height: 1.5; margin-bottom: 8rpx; }
.dot { color: #ff6b9d; font-weight: 800; }
.insight-tips {
  margin-top: 14rpx;
  padding: 16rpx 18rpx;
  border-radius: 16rpx;
  background: #fff7fa;
}
.tips-title { display: block; font-size: 24rpx; font-weight: 700; color: #d64580; margin-bottom: 8rpx; }
.tip-line { display: block; font-size: 24rpx; color: #5a7c9a; line-height: 1.5; margin-bottom: 4rpx; }

.empty-inline { text-align: center; padding: 36rpx 0; font-size: 25rpx; color: #829ab1; }
.bar-scroll { width: 100%; }
.bar-chart { display: flex; align-items: flex-end; gap: 14rpx; padding: 26rpx 6rpx 8rpx; min-width: 100%; }
.bar-col {
  min-width: 52rpx;
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
}
.bar-val { font-size: 18rpx; color: #7a93aa; margin-bottom: 6rpx; }
.bar-track {
  width: 24rpx;
  height: 180rpx;
  border-radius: 999rpx;
  background: #eef4f9;
  display: flex;
  align-items: flex-end;
  overflow: hidden;
}
.bar-fill {
  width: 100%;
  border-radius: 999rpx;
  background: linear-gradient(180deg, #ff7eb3 0%, #ffb3d9 100%);
}
.bar-col.active .bar-fill { background: linear-gradient(180deg, #e04877 0%, #ff6b9d 100%); }
.bar-label { margin-top: 8rpx; font-size: 20rpx; color: #7a93aa; }
.bar-col.active .bar-label { color: #ff5c8d; font-weight: 700; }

.mini-switch { display: flex; gap: 8rpx; }
.mini-btn {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  background: #eef4f9;
  color: #5a7c9a;
}
.mini-btn.active { background: #ff6b9d; color: #fff; font-weight: 700; }

.rank-list { display: flex; flex-direction: column; gap: 20rpx; }
.rank-item { display: flex; align-items: center; gap: 16rpx; }
.rank-emoji {
  width: 64rpx;
  height: 64rpx;
  border-radius: 18rpx;
  background: #f3f7fb;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 34rpx;
}
.rank-main { flex: 1; min-width: 0; }
.rank-top { display: flex; justify-content: space-between; align-items: baseline; margin-bottom: 8rpx; }
.rank-name { font-size: 26rpx; font-weight: 700; color: #334e68; }
.rank-count { font-weight: 400; font-size: 22rpx; color: #7a93aa; }
.rank-amount { font-size: 24rpx; font-weight: 700; color: #4b6884; }
.rank-track { height: 14rpx; border-radius: 999rpx; background: #edf3f8; overflow: hidden; }
.rank-bar { height: 100%; border-radius: 999rpx; }

.top-row {
  display: flex;
  align-items: center;
  gap: 14rpx;
  padding: 14rpx 0;
  border-bottom: 1rpx solid #f1f5f9;
}
.top-row:last-child { border-bottom: none; }
.top-index { width: 36rpx; text-align: center; font-size: 26rpx; font-weight: 800; color: #ff6b9d; }
.top-emoji { font-size: 36rpx; }
.top-info { flex: 1; min-width: 0; }
.top-title { display: block; font-size: 28rpx; font-weight: 600; color: #334e68; }
.top-date { display: block; font-size: 22rpx; color: #7a93aa; margin-top: 4rpx; }
.top-amount { font-size: 28rpx; font-weight: 800; color: #334e68; }
.top-split {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(255, 107, 157, 0.12);
  color: #ff6b9d;
  font-size: 22rpx;
  font-weight: 600;
}

.split-entry-card { text-align: center; padding: 48rpx 32rpx; }
.split-hero-emoji { display: block; font-size: 76rpx; margin-bottom: 14rpx; }
.split-hero-title { display: block; font-size: 34rpx; font-weight: 800; color: #334e68; }
.split-hero-desc { display: block; margin: 14rpx 0 28rpx; font-size: 25rpx; color: #64748b; line-height: 1.6; }
.split-open-btn {
  height: 86rpx;
  line-height: 86rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
  color: #fff;
  font-size: 30rpx;
  font-weight: 700;
  border: none;
}
.split-open-btn::after { border: none; }

.calc-link-row {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 20rpx 0;
  border-bottom: 1rpx solid #eef3f7;
}
.calc-link-row:last-child { border-bottom: none; }
.calc-icon { font-size: 42rpx; }
.calc-copy { flex: 1; min-width: 0; }
.calc-name { display: block; font-size: 28rpx; font-weight: 700; color: #334e68; }
.calc-desc { display: block; font-size: 22rpx; color: #7a93aa; margin-top: 4rpx; }
.calc-arrow { font-size: 24rpx; color: #ff6b9d; font-weight: 700; }

.modal-mask {
  position: fixed;
  inset: 0;
  z-index: 100;
  background: rgba(15, 23, 42, 0.45);
  display: flex;
  align-items: flex-end;
}
.modal-sheet {
  width: 100%;
  max-height: 70vh;
  background: #fff;
  border-radius: 32rpx 32rpx 0 0;
  display: flex;
  flex-direction: column;
}
.sheet-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 28rpx 32rpx 18rpx;
  border-bottom: 1rpx solid #eef2f6;
}
.sheet-title { font-size: 32rpx; font-weight: 800; color: #334e68; }
.sheet-close { font-size: 32rpx; color: #829ab1; padding: 6rpx 10rpx; }
.sheet-body { width: 100%; max-height: 55vh; box-sizing: border-box; }
.sheet-body-inner { padding: 16rpx 28rpx 40rpx; width: 100%; box-sizing: border-box; }
.card-title-row { display: flex; align-items: center; gap: 10rpx; line-height: 1; }
.tips-title-row { display: flex; align-items: center; gap: 8rpx; line-height: 1; margin-bottom: 8rpx; }
.tips-title-row .tips-title { margin-bottom: 0; }
.top-icon-badge {
  width: 56rpx;
  height: 56rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.split-hero-badge {
  width: 116rpx;
  height: 116rpx;
  margin: 0 auto 18rpx;
  border-radius: 32rpx;
  background: linear-gradient(135deg, #fff0f6 0%, #eef7ff 100%);
  display: flex;
  align-items: center;
  justify-content: center;
}
.ai-card-disclaimer {
  display: block;
  margin-top: 14rpx;
  font-size: 20rpx;
  color: #8a9db2;
  text-align: right;
}
.ai-disclaimer-footer {
  padding: 8rpx 16rpx 24rpx;
  text-align: center;
}
.ai-disclaimer-text {
  font-size: 22rpx;
  color: #7a93aa;
}
</style>
