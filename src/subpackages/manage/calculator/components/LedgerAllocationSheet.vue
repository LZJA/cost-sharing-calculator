<template>
  <view v-if="visible" class="alloc-modal-mask">
    <view class="alloc-modal-backdrop" @tap="handleClose"></view>
    <view class="alloc-modal-sheet">
      <!-- 顶部标题栏 -->
      <view class="alloc-sheet-head">
        <view class="alloc-head-main">
          <view class="alloc-title-row">
            <AppIcon name="sparkles" color="#ff6b9d" :size="32" />
            <text class="alloc-sheet-title">费用归类明细复核</text>
          </view>
          <text class="alloc-sheet-sub">
            已归入分账 {{ summary.includedCount }} 笔共 ¥{{ summary.includedAmount.toFixed(2) }}
            <template v-if="summary.unassignedGroup.count > 0">
              · 待确认 {{ summary.unassignedGroup.count }} 笔（¥{{ summary.unassignedGroup.amount.toFixed(2) }}）
            </template>
            <template v-if="summary.excludedGroup.count > 0">
              · 本次不分 {{ summary.excludedGroup.count }} 笔
            </template>
          </text>
        </view>
        <text class="alloc-sheet-close" @tap="handleClose">✕</text>
      </view>

      <scroll-view
        class="alloc-tabs-scroll"
        scroll-x
        :scroll-left="tabScrollLeft"
        :scroll-with-animation="animateTabs"
        :show-scrollbar="false"
      >
        <view class="alloc-tabs-row">
          <view
            v-for="tab in tabs"
            :key="tab.feeKey"
            class="alloc-tab-chip"
            :class="{
              active: activeTab === tab.feeKey,
              warn: tab.feeKey === UNASSIGNED_FEE_KEY,
              muted: tab.feeKey === EXCLUDED_FEE_KEY,
            }"
            @tap="switchTab(tab.feeKey)"
          >
            <text v-if="tab.emoji" class="tab-icon">{{ tab.emoji }}</text>
            <text class="tab-name">{{ tab.feeName }}</text>
            <text class="tab-count">{{ tab.count }}</text>
          </view>
        </view>
      </scroll-view>

      <!-- 待确认快捷一键归类条 -->
      <view v-if="unassignedIndices.length > 0 && (activeTab === UNASSIGNED_FEE_KEY || activeTab === 'ALL')" class="unassigned-quick-bar">
        <view class="unassigned-quick-top">
          <text class="unassigned-quick-title">
            ⚠️ {{ unassignedIndices.length }} 笔待确认未计入分账，可一键归入：
          </text>
        </view>
        <scroll-view class="unassigned-quick-scroll" scroll-x :show-scrollbar="false">
          <view class="unassigned-quick-chips">
            <view
              v-for="fee in feeDefinitions"
              :key="fee.key"
              class="quick-assign-chip"
              @tap="assignAllUnassignedTo(fee.key)"
            >
              <text>{{ fee.emoji ? `${fee.emoji} ` : "" }}{{ fee.name }}</text>
            </view>
            <view class="quick-assign-chip skip" @tap="assignAllUnassignedTo(EXCLUDED_FEE_KEY)">
              <text>本次暂不分</text>
            </view>
          </view>
        </scroll-view>
      </view>

      <!-- 搜索与批量修改工具栏 -->
      <view class="alloc-tools-bar">
        <view class="alloc-search-box">
          <AppIcon name="search" color="#94a3b8" :size="24" />
          <input
            v-model="keyword"
            class="alloc-search-input"
            placeholder="搜事项、分类或垫付人（如：超市）"
            confirm-type="search"
          />
          <text v-if="keyword" class="alloc-search-clear" @tap="keyword = ''">✕</text>
        </view>
        <view
          class="alloc-batch-toggle"
          :class="{ active: batchMode }"
          @tap="toggleBatchMode"
        >
          <text>{{ batchMode ? "退出批量" : "批量改归属" }}</text>
        </view>
      </view>

      <!-- 批量模式下的全选筛选结果栏 -->
      <view v-if="batchMode && filteredRows.length > 0" class="batch-select-strip">
        <view class="batch-select-left" @tap="toggleSelectAllFiltered">
          <view class="alloc-checkbox" :class="{ on: isAllFilteredSelected }">
            {{ isAllFilteredSelected ? "✓" : "" }}
          </view>
          <text class="batch-select-label">
            {{ isAllFilteredSelected ? "取消全选" : `全选当前列表 (${filteredRows.length}笔)` }}
          </text>
        </view>
        <text class="batch-selected-stat">
          已选 {{ selectedIndices.length }} 笔 · ¥{{ selectedTotalAmount.toFixed(2) }}
        </text>
      </view>

      <!-- 当前分类小计条 -->
      <view v-else-if="filteredRows.length > 0" class="current-filter-summary">
        <text class="filter-sum-left">当前显示 {{ filteredRows.length }} 笔</text>
        <text class="filter-sum-right">小计 ¥{{ filteredSubtotal.toFixed(2) }}</text>
      </view>

      <!-- 明细列表（分批懒加载，几百条也丝滑） -->
      <view class="alloc-list-wrap">
        <scroll-view class="alloc-list-scroll" scroll-y @scrolltolower="loadMoreRows">
          <view v-if="!filteredRows.length" class="alloc-empty-box">
            <text class="alloc-empty-text">当前筛选下没有账单记录</text>
          </view>
          <view v-else class="alloc-rows-inner">
            <view
              v-for="row in visibleRows"
              :key="`${row.item.entryId || row.index}-${row.index}`"
              class="alloc-entry-row"
              :class="{
                unassigned: row.item.feeKey === UNASSIGNED_FEE_KEY,
                excluded: row.item.feeKey === EXCLUDED_FEE_KEY,
                checked: batchMode && isRowSelected(row.index),
              }"
              @tap="batchMode ? toggleRowSelection(row.index) : null"
            >
              <view
                v-if="batchMode"
                class="alloc-checkbox"
                :class="{ on: isRowSelected(row.index) }"
              >
                {{ isRowSelected(row.index) ? "✓" : "" }}
              </view>

              <view class="alloc-entry-info">
                <text class="alloc-entry-title">{{ row.item.title }}</text>
                <view class="alloc-entry-meta">
                  <text v-if="row.item.entryDate" class="meta-tag">{{ formatShortDate(row.item.entryDate) }}</text>
                  <text v-if="row.item.categoryName" class="meta-tag">{{ row.item.categoryName }}</text>
                  <text v-if="row.item.recorderName" class="meta-tag payer">{{ row.item.recorderName }}垫付</text>
                </view>
              </view>

              <view class="alloc-entry-right" @tap.stop>
                <text
                  class="alloc-entry-amt"
                  :class="{ muted: row.item.feeKey === EXCLUDED_FEE_KEY }"
                >¥{{ Number(row.item.amount || 0).toFixed(2) }}</text>

                <picker
                  mode="selector"
                  :range="pickerOptionLabels"
                  :value="pickerValueForFeeKey(row.item.feeKey)"
                  @change="onSinglePickerChange(row.index, $event)"
                >
                  <view
                    class="alloc-target-pill"
                    :class="{
                      warn: row.item.feeKey === UNASSIGNED_FEE_KEY,
                      muted: row.item.feeKey === EXCLUDED_FEE_KEY,
                    }"
                  >
                    <text>{{ badgeLabelForFeeKey(row.item.feeKey) }}</text>
                    <text class="iconfont icon-a-icon-down pill-caret"></text>
                  </view>
                </picker>
              </view>
            </view>

            <view v-if="visibleRows.length < filteredRows.length" class="alloc-more-hint" @tap="loadMoreRows">
              <text>继续下滑或点击加载更多（已显示 {{ visibleRows.length }}/{{ filteredRows.length }} 笔）</text>
            </view>
          </view>
        </scroll-view>
      </view>

      <!-- 底部操作栏：批量修改归属 或 完成复核 -->
      <view v-if="batchMode" class="alloc-sheet-footer batch-footer">
        <picker
          mode="selector"
          :range="pickerOptionLabels"
          :value="0"
          :disabled="!selectedIndices.length"
          @change="onBatchPickerChange"
        >
          <button class="alloc-btn primary full" :disabled="!selectedIndices.length">
            {{ selectedIndices.length ? `将已选 ${selectedIndices.length} 笔改归到…` : "请先勾选要调整的账单" }}
          </button>
        </picker>
      </view>
      <view v-else class="alloc-sheet-footer">
        <button class="alloc-btn primary full" @tap="handleClose">
          完成复核（已归入 ¥{{ summary.includedAmount.toFixed(2) }}）
        </button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, getCurrentInstance, nextTick, ref, watch } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import {
  EXCLUDED_FEE_KEY,
  groupFeeAllocations,
  UNASSIGNED_FEE_KEY,
} from "@/utils/ledger.js";

const PAGE_STEP = 40;

const props = defineProps({
  visible: { type: Boolean, default: false },
  allocations: { type: Array, default: () => [] },
  feeDefinitions: { type: Array, default: () => [] },
  initialFeeKey: { type: String, default: "ALL" },
});

const emit = defineEmits(["close", "change-single", "change-batch"]);

const activeTab = ref("ALL");
const keyword = ref("");
const batchMode = ref(false);
const selectedIndices = ref([]);
const visibleLimit = ref(PAGE_STEP);

const summary = computed(() => groupFeeAllocations(props.allocations, props.feeDefinitions));

const tabs = computed(() => {
  const { totalCount, unassignedGroup, feeGroups, excludedGroup } = summary.value;
  const items = [{ feeKey: "ALL", feeName: "全部", count: totalCount }];
  if (unassignedGroup.count || activeTab.value === UNASSIGNED_FEE_KEY) {
    items.push({ ...unassignedGroup, feeName: "待确认" });
  }
  items.push(...feeGroups);
  if (excludedGroup.count || activeTab.value === EXCLUDED_FEE_KEY) items.push(excludedGroup);
  return items;
});

const instance = getCurrentInstance();
const tabScrollLeft = ref(0);
const animateTabs = ref(false);
let centerRequest = 0;

const centerActiveTab = async () => {
  const request = ++centerRequest;
  await nextTick();
  if (!props.visible || request !== centerRequest) return;
  const query = uni.createSelectorQuery().in(instance.proxy);
  query.select(".alloc-tabs-scroll").boundingClientRect();
  query.select(".alloc-tabs-row").boundingClientRect();
  query.select(".alloc-tab-chip.active").boundingClientRect();
  query.exec(([viewport, row, chip]) => {
    if (!props.visible || request !== centerRequest || !viewport || !row || !chip) return;
    // 用同一滚动内容内的相对位置，手动滑动和动画中再次点击都能定位。
    const target = Math.max(0, Math.round(chip.left - row.left + (chip.width - viewport.width) / 2));
    // 手动滑走后再点当前项时，也要触发 scroll-left 更新。
    tabScrollLeft.value = target === tabScrollLeft.value ? target + 0.1 : target;
  });
};

watch(tabs, () => {
  if (props.visible) centerActiveTab();
});

const unassignedIndices = computed(() => {
  const out = [];
  (props.allocations || []).forEach((item, idx) => {
    if (item?.feeKey === UNASSIGNED_FEE_KEY) out.push(idx);
  });
  return out;
});

const pickerOptions = computed(() => [
  ...(props.feeDefinitions || []).map((f) => ({
    key: f.key,
    label: `${f.emoji ? `${f.emoji} ` : ""}${f.name || "未命名费用"}`,
    shortLabel: f.name || "未命名",
  })),
  {
    key: EXCLUDED_FEE_KEY,
    label: "🚫 本次暂不分账（保留未分账状态）",
    shortLabel: "本次不分",
  },
]);

const pickerOptionLabels = computed(() => pickerOptions.value.map((o) => o.label));

const pickerValueForFeeKey = (feeKey) => {
  const idx = pickerOptions.value.findIndex((o) => o.key === feeKey);
  return idx >= 0 ? idx : 0;
};

const badgeLabelForFeeKey = (feeKey) => {
  if (feeKey === UNASSIGNED_FEE_KEY) return "待确认归类";
  if (feeKey === EXCLUDED_FEE_KEY) return "本次不分";
  const hit = (props.feeDefinitions || []).find((f) => f.key === feeKey);
  return hit ? `${hit.emoji ? `${hit.emoji} ` : ""}${hit.name}` : "待确认归类";
};

const formatShortDate = (dateStr) => {
  const s = String(dateStr || "");
  return s.length >= 10 ? s.slice(5, 10) : s;
};

const filteredRows = computed(() => {
  const tab = activeTab.value;
  const kw = String(keyword.value || "").trim().toLowerCase();
  const rows = [];
  (props.allocations || []).forEach((item, index) => {
    if (!item) return;
    if (tab !== "ALL" && item.feeKey !== tab) return;
    if (kw) {
      const hay = `${item.title || ""} ${item.categoryName || ""} ${item.recorderName || ""} ${item.note || ""}`.toLowerCase();
      if (!hay.includes(kw)) return;
    }
    rows.push({ item, index });
  });
  return rows;
});

const visibleRows = computed(() => filteredRows.value.slice(0, visibleLimit.value));

const filteredSubtotal = computed(() =>
  filteredRows.value.reduce((sum, r) => sum + Number(r.item?.amount || 0), 0)
);

const selectedSet = computed(() => new Set(selectedIndices.value));
const isRowSelected = (idx) => selectedSet.value.has(idx);

const isAllFilteredSelected = computed(() =>
  filteredRows.value.length > 0 && filteredRows.value.every((r) => selectedSet.value.has(r.index))
);

const selectedTotalAmount = computed(() =>
  selectedIndices.value.reduce((sum, idx) => sum + Number(props.allocations?.[idx]?.amount || 0), 0)
);

watch(
  () => [props.visible, props.initialFeeKey],
  ([vis]) => {
    animateTabs.value = false;
    if (vis) {
      activeTab.value = props.initialFeeKey || "ALL";
      keyword.value = "";
      batchMode.value = false;
      selectedIndices.value = [];
      visibleLimit.value = PAGE_STEP;
      centerActiveTab();
    } else {
      centerRequest++;
      tabScrollLeft.value = 0;
    }
  },
  { immediate: true }
);

watch([activeTab, keyword], () => {
  visibleLimit.value = PAGE_STEP;
});

const switchTab = (tabKey) => {
  animateTabs.value = true;
  activeTab.value = tabKey;
  selectedIndices.value = [];
  centerActiveTab();
};

const loadMoreRows = () => {
  if (visibleLimit.value < filteredRows.value.length) {
    visibleLimit.value += PAGE_STEP;
  }
};

const toggleBatchMode = () => {
  batchMode.value = !batchMode.value;
  selectedIndices.value = [];
};

const toggleRowSelection = (idx) => {
  if (selectedSet.value.has(idx)) {
    selectedIndices.value = selectedIndices.value.filter((i) => i !== idx);
  } else {
    selectedIndices.value = [...selectedIndices.value, idx];
  }
};

const toggleSelectAllFiltered = () => {
  if (isAllFilteredSelected.value) {
    const filterSet = new Set(filteredRows.value.map((r) => r.index));
    selectedIndices.value = selectedIndices.value.filter((i) => !filterSet.has(i));
  } else {
    const merged = new Set([...selectedIndices.value, ...filteredRows.value.map((r) => r.index)]);
    selectedIndices.value = Array.from(merged);
  }
};

const onSinglePickerChange = (rowIndex, event) => {
  const opt = pickerOptions.value[Number(event?.detail?.value)];
  if (!opt) return;
  emit("change-single", { index: rowIndex, feeKey: opt.key });
};

const onBatchPickerChange = (event) => {
  const opt = pickerOptions.value[Number(event?.detail?.value)];
  if (!opt || !selectedIndices.value.length) return;
  emit("change-batch", { indices: [...selectedIndices.value], feeKey: opt.key });
  selectedIndices.value = [];
  batchMode.value = false;
};

const assignAllUnassignedTo = (feeKey) => {
  if (!unassignedIndices.value.length) return;
  emit("change-batch", { indices: [...unassignedIndices.value], feeKey });
  if (activeTab.value === UNASSIGNED_FEE_KEY) {
    switchTab("ALL");
  }
};

const handleClose = () => {
  emit("close");
};
</script>

<style lang="scss" scoped>
.alloc-modal-mask {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 130;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.alloc-modal-backdrop {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(15, 23, 42, 0.48);
}
.alloc-modal-sheet {
  position: relative;
  z-index: 2;
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-text-main, #1e293b);
  border-radius: 36rpx 36rpx 0 0;
  max-height: 86vh;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  padding-bottom: env(safe-area-inset-bottom);
}
.alloc-sheet-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16rpx;
  padding: 26rpx 28rpx 18rpx;
  border-bottom: 1rpx solid var(--theme-divider, #f1f5f9);
}
.alloc-head-main {
  flex: 1;
  min-width: 0;
}
.alloc-title-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.alloc-sheet-title {
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #1e293b);
}
.alloc-sheet-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #64748b);
  line-height: 1.4;
}
.alloc-sheet-close {
  width: 54rpx;
  height: 54rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-muted, #64748b);
  font-size: 26rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.alloc-tabs-scroll {
  flex: none;
  width: 100%;
  white-space: nowrap;
  border-bottom: 1rpx solid var(--theme-divider, #edf2f7);
  -webkit-mask-image: linear-gradient(to right, transparent, #000 42rpx, #000 calc(100% - 42rpx), transparent);
}
.alloc-tabs-row {
  display: inline-flex;
  flex-wrap: nowrap;
  align-items: center;
  gap: 14rpx;
  // 两端预留半屏，首尾分类也能滚到正中。
  padding: 16rpx 50vw 18rpx;
  vertical-align: top;
}
.alloc-tab-chip {
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 214rpx;
  box-sizing: border-box;
  gap: 9rpx;
  white-space: nowrap;
  padding: 0 18rpx;
  height: 64rpx;
  border-radius: 32rpx;
  background: var(--theme-surface-soft, #f2f5f9);
  font-size: 25rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #475569);
}
.tab-name {
  max-width: 44vw;
  white-space: nowrap;
  text-overflow: ellipsis;
  overflow: hidden;
}
.tab-count {
  font-size: 22rpx;
  line-height: 34rpx;
  padding: 0 9rpx;
  border-radius: 18rpx;
  background: var(--theme-divider, #e4eaf2);
  color: var(--theme-text-sub, #52647a);
}
.alloc-tab-chip.warn {
  background: rgba(245, 158, 11, 0.16);
  color: #d97706;
}
.alloc-tab-chip.muted {
  color: var(--theme-text-muted, #64748b);
}
.alloc-tab-chip.active {
  color: var(--theme-accent-text, #fff);
  background: var(--theme-accent, linear-gradient(110deg, #ff6099, #fa5182));
}
.alloc-tab-chip.active .tab-count {
  background: rgba(255, 255, 255, 0.24);
  color: var(--theme-accent-text, #fff);
}
.unassigned-quick-bar {
  padding: 14rpx 24rpx;
  background: rgba(245, 158, 11, 0.12);
  border-bottom: 1rpx solid rgba(245, 158, 11, 0.3);
}
.unassigned-quick-title {
  font-size: 22rpx;
  font-weight: 700;
  color: #d97706;
}
.unassigned-quick-scroll {
  width: 100%;
  white-space: nowrap;
  margin-top: 10rpx;
}
.unassigned-quick-chips {
  display: inline-flex;
  gap: 12rpx;
}
.quick-assign-chip {
  flex: none;
  white-space: nowrap;
  display: inline-flex;
  align-items: center;
  padding: 8rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid #f59e0b;
  font-size: 22rpx;
  font-weight: 700;
  color: #d97706;
}
.quick-assign-chip.skip {
  border-color: var(--theme-input-border, #cbd5e1);
  color: var(--theme-text-muted, #64748b);
}
.alloc-tools-bar {
  display: flex;
  align-items: center;
  gap: 14rpx;
  padding: 16rpx 24rpx 12rpx;
}
.alloc-search-box {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 10rpx;
  padding: 12rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-input-bg, #f1f5f9);
  border: 1rpx solid var(--theme-input-border, transparent);
}
.alloc-search-input {
  flex: 1;
  font-size: 24rpx;
  color: var(--theme-text-main, #1e293b);
}
.alloc-search-clear {
  font-size: 22rpx;
  color: var(--theme-text-muted, #94a3b8);
  padding: 0 6rpx;
}
.alloc-batch-toggle {
  padding: 12rpx 22rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 1rpx solid var(--theme-input-border, #cbd5e1);
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #475569);
  flex-shrink: 0;
}
.alloc-batch-toggle.active {
  background: var(--theme-badge-bg, #fff1f5);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #d64580);
}
.batch-select-strip,
.current-filter-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8rpx 28rpx 12rpx;
  border-bottom: 1rpx solid var(--theme-divider, #f1f5f9);
}
.batch-select-left {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.batch-select-label {
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334155);
}
.batch-selected-stat {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #d64580);
}
.filter-sum-left,
.filter-sum-right {
  font-size: 22rpx;
  color: var(--theme-text-muted, #64748b);
  font-weight: 600;
}
.alloc-checkbox {
  width: 36rpx;
  height: 36rpx;
  border-radius: 10rpx;
  border: 2rpx solid var(--theme-input-border, #cbd5e1);
  background: var(--theme-input-bg, #ffffff);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22rpx;
  font-weight: 800;
  color: var(--theme-accent-text, #ffffff);
  flex-shrink: 0;
}
.alloc-checkbox.on {
  background: var(--theme-accent-solid, #ff6b9d);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.alloc-list-wrap {
  position: relative;
  flex: 0 1 52vh;
  min-height: 0;
  overflow: hidden;
}
.alloc-list-scroll {
  position: absolute;
  width: 100%;
  height: 100%;
}
.alloc-rows-inner {
  padding: 12rpx 24rpx 24rpx;
}
.alloc-empty-box {
  padding: 72rpx 24rpx;
  text-align: center;
}
.alloc-empty-text {
  font-size: 25rpx;
  color: var(--theme-text-muted, #94a3b8);
}
.alloc-entry-row {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 18rpx 20rpx;
  margin-bottom: 12rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 1rpx solid var(--theme-divider, #edf2f7);
}
.alloc-entry-row.unassigned {
  background: rgba(245, 158, 11, 0.1);
  border-color: rgba(245, 158, 11, 0.36);
}
.alloc-entry-row.excluded {
  opacity: 0.65;
  background: var(--theme-surface-soft, #f8fafc);
}
.alloc-entry-row.checked {
  background: var(--theme-pill-bg, #fff5f8);
  border-color: var(--theme-accent-solid, #fbcfe8);
}
.alloc-entry-info {
  flex: 1;
  min-width: 0;
}
.alloc-entry-title {
  display: block;
  font-size: 27rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.alloc-entry-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8rpx;
  margin-top: 6rpx;
}
.meta-tag {
  font-size: 20rpx;
  color: var(--theme-text-muted, #64748b);
  background: var(--theme-divider, #eef2f6);
  padding: 2rpx 10rpx;
  border-radius: 8rpx;
}
.meta-tag.payer {
  color: var(--theme-inc-color, #0f766e);
  background: rgba(16, 185, 129, 0.14);
}
.alloc-entry-right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8rpx;
  flex-shrink: 0;
}
.alloc-entry-amt {
  font-size: 27rpx;
  font-weight: 800;
  color: var(--theme-text-main, #1e293b);
}
.alloc-entry-amt.muted {
  text-decoration: line-through;
  color: var(--theme-text-muted, #94a3b8);
}
.alloc-target-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff1f5);
  border: 1rpx solid var(--theme-accent-solid, #fecdd3);
  font-size: 21rpx;
  font-weight: 700;
  color: var(--theme-badge-text, #d64580);
}
.alloc-target-pill.warn {
  background: rgba(245, 158, 11, 0.16);
  border-color: #f59e0b;
  color: #d97706;
}
.alloc-target-pill.muted {
  background: var(--theme-surface-soft, #f1f5f9);
  border-color: var(--theme-input-border, #cbd5e1);
  color: var(--theme-text-muted, #64748b);
}
.pill-caret {
  font-size: 18rpx;
}
.alloc-more-hint {
  padding: 20rpx;
  text-align: center;
  font-size: 22rpx;
  color: var(--theme-text-muted, #64748b);
}
.alloc-sheet-footer {
  padding: 18rpx 28rpx 24rpx;
  border-top: 1rpx solid var(--theme-divider, #f1f5f9);
  background: var(--theme-card-solid, #ffffff);
}
.alloc-btn {
  height: 84rpx;
  line-height: 84rpx;
  border-radius: 999rpx;
  font-size: 28rpx;
  font-weight: 700;
}
.alloc-btn.primary {
  background: var(--theme-accent, linear-gradient(135deg, #ff6b9d 0%, #ff8e72 100%));
  color: var(--theme-accent-text, #ffffff);
}
.alloc-btn.primary[disabled] {
  opacity: 0.45;
}
</style>
