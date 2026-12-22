<template>
  <view v-if="visible" class="cd-mask" @touchmove.stop.prevent>
    <view class="cd-backdrop" @tap="$emit('close')"></view>
    <view class="cd-sheet">
      <!-- 顶栏：分类图标 + 名称 + 关闭 -->
      <view class="cd-head">
        <view class="cd-head-left">
          <view class="cd-icon-box" :style="{ background: iconBg }">
            <AppIcon :name="iconName" :color="iconColor" :size="30" raw-color />
          </view>
          <view class="cd-title-copy">
            <text class="cd-title">{{ title }}明细</text>
            <text class="cd-sub">{{ bookName }} · {{ periodSubLabel }}</text>
          </view>
        </view>
        <view class="cd-close" @tap="$emit('close')">
          <text>✕</text>
        </view>
      </view>

      <!-- 周期切换胶囊 + 汇总金额 -->
      <view class="cd-summary-bar">
        <view class="cd-period-tabs">
          <view
            v-for="opt in periodOptions"
            :key="opt.key"
            class="cd-period-tab"
            :class="{ active: activePeriod === opt.key }"
            @tap="switchPeriod(opt.key)"
          >
            <text>{{ opt.label }}</text>
          </view>
        </view>
        <view class="cd-total-wrap">
          <text class="cd-total-count">{{ totalCount }} 笔</text>
          <text class="cd-total-amt" :class="{ income: isIncome }">
            {{ formatMaskedMoney(displayTotalAmount, privacyHidden, isIncome ? "+¥" : "¥") }}
          </text>
        </view>
      </view>

      <!-- 流水列表 -->
      <scroll-view
        class="cd-scroll"
        scroll-y
        :lower-threshold="60"
        @scrolltolower="loadMore"
      >
        <view v-if="loading && !entries.length" class="cd-state">
          <text class="cd-state-txt">正在加载明细…</text>
        </view>

        <view v-else-if="!entries.length" class="cd-state">
          <view class="cd-empty-ic" :style="{ background: iconBg }">
            <AppIcon :name="iconName" :color="iconColor" :size="40" raw-color />
          </view>
          <text class="cd-empty-title">{{ periodSubLabel }}暂无「{{ title }}」记录</text>
          <text class="cd-empty-sub">点下方按钮即可 2 秒快速记一笔</text>
        </view>

        <view v-else class="cd-list">
          <view v-for="item in entries" :key="item.id" class="cd-row">
            <view class="cd-row-main">
              <view class="cd-row-top">
                <text class="cd-row-title">{{ item.title || item.categoryName || title }}</text>
                <text
                  v-if="item.categoryName && item.title && item.title !== item.categoryName"
                  class="cd-row-cat"
                >{{ item.categoryName }}</text>
                <text v-if="item.excludeFromSummary" class="cd-row-exclude">不计收支</text>
                <text v-else-if="item.excludeFromBudget" class="cd-row-exclude">不计预算</text>
              </view>
              <text class="cd-row-meta">{{ buildMetaText(item) }}</text>
            </view>
            <text
              class="cd-row-amt"
              :class="{ income: item.type === 'INCOME', 'is-excluded': item.excludeFromSummary }"
            >
              {{ formatMaskedMoney(item.amount, privacyHidden, item.type === "INCOME" ? "+¥" : "-¥") }}
            </text>
          </view>

          <view class="cd-foot-tip" @tap="hasMore && loadMore()">
            <text v-if="loading">加载更多中…</text>
            <text v-else-if="hasMore">点击或上拉加载更多</text>
            <text v-else>已显示全部 {{ totalCount }} 笔记录</text>
          </view>
        </view>
      </scroll-view>

      <!-- 底部原地快记 CTA -->
      <view class="cd-footer">
        <view class="cd-quick-btn" @tap="$emit('quick-add')">
          <AppIcon name="plus" :color="accentText" :size="26" :stroke-width="2.6" raw-color />
          <text class="cd-quick-txt">记一笔「{{ title }}」</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { formatMaskedMoney } from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  bookId: { type: [Number, String], default: null },
  bookName: { type: String, default: "个人账本" },
  isSharedBook: { type: Boolean, default: false },
  categoryKey: { type: String, default: "" },
  entryType: { type: String, default: "EXPENSE" },
  period: { type: String, default: "month" }, // "month" | "year" | "total"
  year: { type: Number, default: () => new Date().getFullYear() },
  month: { type: Number, default: () => new Date().getMonth() + 1 },
  title: { type: String, default: "分类" },
  iconName: { type: String, default: "tag" },
  iconColor: { type: String, default: "#ff5c93" },
  iconBg: { type: String, default: "#fff0f6" },
  accentText: { type: String, default: "#ffffff" },
  privacyHidden: { type: Boolean, default: false },
});

const emit = defineEmits(["close", "quick-add"]);

const periodOptions = [
  { key: "month", label: "本月" },
  { key: "year", label: "本年" },
  { key: "total", label: "全部" },
];

const activePeriod = ref("month");
const entries = ref([]);
const totalCount = ref(0);
const totalExpense = ref(0);
const totalIncome = ref(0);
const page = ref(1);
const hasMore = ref(false);
const loading = ref(false);
let requestSeq = 0;

const isIncome = computed(() => props.entryType === "INCOME");

const displayTotalAmount = computed(() =>
  isIncome.value ? Number(totalIncome.value || 0) : Number(totalExpense.value || 0)
);

const periodSubLabel = computed(() => {
  if (activePeriod.value === "year") return `${props.year}年`;
  if (activePeriod.value === "total") return "全部时间";
  return `${props.year}年${props.month}月`;
});

const buildMetaText = (item) => {
  const parts = [];
  const rawDate = String(item?.entryDate || "");
  if (rawDate) {
    parts.push(activePeriod.value === "month" ? rawDate.slice(5) : rawDate);
  }
  if (props.isSharedBook && item?.recorderName) {
    parts.push(item.recorderName);
  }
  if (item?.paymentMethod) {
    parts.push(item.paymentMethod);
  }
  if (item?.note) {
    parts.push(item.note);
  }
  return parts.join(" · ");
};

const fetchPage = async (targetPage, append = false) => {
  if (!props.categoryKey) return;
  const seq = ++requestSeq;
  loading.value = true;
  try {
    const query = {
      type: isIncome.value ? "INCOME" : "EXPENSE",
      categoryKey: props.categoryKey,
      page: targetPage,
      pageSize: 30,
    };
    if (props.bookId != null && props.bookId !== "") query.bookId = props.bookId;
    if (activePeriod.value === "total") {
      query.allTime = true;
    } else if (activePeriod.value === "year") {
      query.year = props.year;
    } else {
      query.year = props.year;
      query.month = props.month;
    }
    const res = await api.ledger.drilldown(query);
    if (seq !== requestSeq) return;
    const rows = Array.isArray(res?.entries) ? res.entries : [];
    entries.value = append ? [...entries.value, ...rows] : rows;
    totalCount.value = Number(res?.totalCount ?? entries.value.length);
    totalExpense.value = Number(res?.totalExpense || 0);
    totalIncome.value = Number(res?.totalIncome || 0);
    page.value = targetPage;
    hasMore.value = Boolean(res?.hasMore);
  } catch (_) {
    if (seq === requestSeq && !append) {
      entries.value = [];
      totalCount.value = 0;
      totalExpense.value = 0;
      totalIncome.value = 0;
      hasMore.value = false;
    }
  } finally {
    if (seq === requestSeq) {
      loading.value = false;
    }
  }
};

const switchPeriod = (p) => {
  if (activePeriod.value === p) return;
  activePeriod.value = p;
  entries.value = [];
  totalCount.value = 0;
  totalExpense.value = 0;
  totalIncome.value = 0;
  hasMore.value = false;
  fetchPage(1, false);
};

const loadMore = () => {
  if (loading.value || !hasMore.value) return;
  fetchPage(page.value + 1, true);
};

watch(
  () => [props.visible, props.categoryKey, props.entryType, props.period, props.bookId],
  ([vis]) => {
    if (!vis) return;
    activePeriod.value = ["month", "year", "total"].includes(props.period) ? props.period : "month";
    entries.value = [];
    totalCount.value = 0;
    totalExpense.value = 0;
    totalIncome.value = 0;
    hasMore.value = false;
    fetchPage(1, false);
  },
  { immediate: true }
);
</script>

<style lang="scss" scoped>
.cd-mask {
  position: fixed;
  inset: 0;
  z-index: 95;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.cd-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
}
.cd-sheet {
  position: relative;
  z-index: 1;
  background: var(--theme-card-solid, #ffffff);
  border-radius: 36rpx 36rpx 0 0;
  padding: 26rpx 26rpx calc(26rpx + env(safe-area-inset-bottom));
  box-shadow: 0 -14rpx 40rpx rgba(15, 23, 42, 0.16);
  display: flex;
  flex-direction: column;
  max-height: 76vh;
}
.cd-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  margin-bottom: 18rpx;
}
.cd-head-left {
  display: flex;
  align-items: center;
  gap: 16rpx;
  min-width: 0;
  flex: 1;
}
.cd-icon-box {
  width: 68rpx;
  height: 68rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.cd-title-copy {
  min-width: 0;
  flex: 1;
}
.cd-title {
  display: block;
  font-size: 31rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.cd-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.cd-close {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 26rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.cd-summary-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 14rpx 18rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f8fb);
  margin-bottom: 16rpx;
}
.cd-period-tabs {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 4rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.cd-period-tab {
  padding: 8rpx 20rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.cd-period-tab.active {
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
}
.cd-total-wrap {
  display: flex;
  align-items: baseline;
  gap: 10rpx;
  flex-shrink: 0;
}
.cd-total-count {
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
  font-weight: 600;
}
.cd-total-amt {
  font-size: 32rpx;
  font-weight: 900;
  color: var(--theme-accent-solid, #ff5c93);
  font-variant-numeric: tabular-nums;
}
.cd-total-amt.income {
  color: var(--theme-inc-color, #16a34a);
}
.cd-row-amt.is-excluded {
  opacity: 0.44;
  text-decoration: line-through;
}
.cd-row-exclude {
  flex-shrink: 0;
  font-size: 19rpx;
  font-weight: 600;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, rgba(148, 163, 184, 0.14));
  border: 1rpx solid var(--theme-divider, rgba(148, 163, 184, 0.24));
  color: var(--theme-text-sub, #5a7c9a);
  opacity: 0.85;
}

.cd-scroll {
  height: 46vh;
  max-height: 620rpx;
}
.cd-state {
  padding: 72rpx 24rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12rpx;
}
.cd-state-txt {
  font-size: 25rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.cd-empty-ic {
  width: 96rpx;
  height: 96rpx;
  border-radius: 28rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 6rpx;
}
.cd-empty-title {
  font-size: 27rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.cd-empty-sub {
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}

.cd-list {
  padding-bottom: 12rpx;
}
.cd-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 20rpx 6rpx;
  border-bottom: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.12));
}
.cd-row:last-of-type {
  border-bottom: none;
}
.cd-row-main {
  flex: 1;
  min-width: 0;
}
.cd-row-top {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.cd-row-title {
  font-size: 27rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.cd-row-cat {
  flex-shrink: 0;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  font-size: 19rpx;
  font-weight: 700;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
}
.cd-row-meta {
  display: block;
  margin-top: 6rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.cd-row-amt {
  flex-shrink: 0;
  font-size: 29rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  font-variant-numeric: tabular-nums;
}
.cd-row-amt.income {
  color: var(--theme-inc-color, #16a34a);
}
.cd-row-amt.is-excluded {
  opacity: 0.44;
  text-decoration: line-through;
}
.cd-row-exclude {
  flex-shrink: 0;
  font-size: 19rpx;
  font-weight: 600;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, rgba(148, 163, 184, 0.14));
  border: 1rpx solid var(--theme-divider, rgba(148, 163, 184, 0.24));
  color: var(--theme-text-sub, #5a7c9a);
  opacity: 0.85;
}
.cd-foot-tip {
  text-align: center;
  padding: 20rpx 0 8rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}

.cd-footer {
  padding-top: 16rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.12));
}
.cd-quick-btn {
  height: 84rpx;
  border-radius: 24rpx;
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  box-shadow: 0 8rpx 20rpx rgba(15, 23, 42, 0.14);
}
.cd-quick-txt {
  font-size: 27rpx;
  font-weight: 800;
  color: var(--theme-accent-text, #ffffff);
}
</style>
