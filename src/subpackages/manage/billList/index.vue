<template>
  <view class="container" :class="themeClass" :style="themeStyle">
    <!-- 头部 -->
    <view class="header-wrap">
      <CustomHeader :title="pageTitle" />
    </view>

    <!-- 分账计算器横向切换栏（从「我的 → 历史分账」进入或拥有多个计算器时自动展示，点击自动居中） -->
    <scroll-view
      v-if="calculators.length > 0"
      class="calc-tabs-scroll"
      scroll-x
      scroll-with-animation
      :scroll-left="calcTabScrollLeft"
      :show-scrollbar="false"
      @scroll="onCalcTabScroll"
    >
      <view class="calc-tabs-row">
        <view
          v-for="calc in calculators"
          :key="calc.id"
          :id="'bill-calc-tab-' + calc.id"
          class="calc-tab-chip"
          :class="{ active: String(calculatorId) === String(calc.id) }"
          @tap="switchCalculator(calc)"
        >
          <text v-if="calc.avatar && calc.avatar !== '📒'" class="calc-tab-emoji">{{ calc.avatar }}</text>
          <AppIcon
            v-else
            name="calculator"
            :color="String(calculatorId) === String(calc.id) ? '#ffffff' : '#5a7c9a'"
            :size="24"
          />
          <text class="calc-tab-name">{{ calc.name }}</text>
          <text v-if="calc.billCount > 0" class="calc-tab-cnt">{{ calc.billCount }}</text>
        </view>
      </view>
    </scroll-view>

    <!-- 顶部筛选与统计控制区 -->
    <view class="filter-panel">
      <view class="preset-bar">
        <scroll-view
          class="preset-scroll"
          scroll-x
          scroll-with-animation
          :scroll-left="presetScrollLeft"
          :show-scrollbar="false"
          @scroll="onPresetScroll"
        >
          <view class="preset-row">
            <view
              v-for="item in quickPresets"
              :key="item.key"
              :id="'preset-chip-' + item.key"
              class="preset-chip"
              :class="{ active: activePreset === item.key }"
              @tap="applyQuickPreset(item.key)"
            >
              <text>{{ item.label }}</text>
            </view>
            <view
              id="preset-chip-custom"
              class="preset-chip custom-chip"
              :class="{ active: activePreset === 'custom' }"
              @tap="openDatePicker"
            >
              <AppIcon
                name="calendar"
                :color="activePreset === 'custom' ? '#ffffff' : '#5a7c9a'"
                :size="22"
              />
              <text>{{ activePreset === "custom" ? shortCustomRangeText : "自定义" }}</text>
            </view>
            <view
              id="preset-chip-unsettled"
              class="preset-chip unsettled-chip"
              :class="{ active: unsettledOnly }"
              @tap="toggleUnsettledOnly"
            >
              <text>仅看待收</text>
            </view>
          </view>
        </scroll-view>

        <view class="stats-pill" @tap="navigateToStatistics">
          <AppIcon name="chart-bar" color="#ffffff" :size="24" />
          <text class="stats-pill-text">统计</text>
        </view>
      </view>

      <!-- 当前筛选范围 + 实时汇总条 -->
      <view class="summary-strip">
        <view class="summary-range" @tap="openDatePicker">
          <AppIcon name="calendar" color="#5a7c9a" :size="24" />
          <text class="summary-range-text">{{ dateRangeText }}</text>
          <text class="summary-caret">▾</text>
        </view>
        <view class="summary-metrics">
          <text class="summary-count">共 {{ totalElements }} 笔</text>
          <text v-if="billList.length" class="summary-dot">·</text>
          <text v-if="billList.length" class="summary-sum">
            {{ billList.length < totalElements ? "已载 " : "合计 " }}¥{{ formatMoney(loadedTotalAmount) }}
          </text>
          <text v-if="activePreset !== 'all'" class="summary-reset" @tap="resetFilter">重置</text>
        </view>
      </view>
    </view>

    <!-- 账单列表 -->
    <scroll-view
      class="bill-list"
      scroll-y
      @scrolltolower="loadMore"
      :lower-threshold="60"
    >
      <view class="bill-list-inner">
        <uni-swipe-action>
          <uni-swipe-action-item
            v-for="bill in billList"
            :key="bill.id"
            :right-options="bill.canDelete ? swipeOptions : []"
            @click="handleSwipeClick($event, bill)"
          >
            <view class="bill-card" @tap="viewBillDetail(bill)">
              <view class="bill-header">
                <view class="bill-title-wrap">
                  <text class="bill-date">{{ formatDate(bill.year, bill.month) }}</text>
                  <text v-if="bill.ruleName" class="bill-rule-tag">{{ bill.ruleName }}</text>
                  <text v-if="bill.syncedBookIds?.length" class="bill-synced-tag">已同步</text>
                  <text
                    v-if="bill.transfers?.length"
                    class="bill-settle-tag"
                    :class="{ settled: !bill.unsettled }"
                  >{{ bill.unsettled ? `待收 ${billUnpaidCount(bill)} 笔` : "已结清" }}</text>
                </view>
                <view class="bill-total-wrap">
                  <text class="bill-total">¥{{ formatMoney(bill.totalAmount) }}</text>
                  <text class="bill-detail-arrow">详情 ›</text>
                </view>
              </view>

              <text v-if="bill.note" class="bill-note-preview">备注：{{ bill.note }}</text>

              <view class="bill-details">
                <view v-for="fee in getBillFees(bill)" :key="fee.key" class="detail-item">
                  <view class="detail-left">
                    <view class="detail-icon-badge">
                      <text class="detail-icon">{{ fee.emoji || "💰" }}</text>
                    </view>
                    <text class="detail-label">{{ fee.name }}</text>
                  </view>
                  <text class="detail-value">¥{{ formatMoney(fee.amount) }}</text>
                </view>
              </view>

              <view v-if="billShares(bill).length" class="bill-shares-strip">
                <view
                  v-for="(share, sIdx) in billShares(bill)"
                  :key="share.key || share.name || sIdx"
                  class="share-mini-pill"
                >
                  <text class="share-mini-name">{{ share.name }}</text>
                  <text class="share-mini-amt">¥{{ formatMoney(share.amount) }}</text>
                </view>
              </view>
            </view>
          </uni-swipe-action-item>
        </uni-swipe-action>

        <!-- 加载提示 -->
        <view v-if="loading" class="loading-tip">
          <text>正在加载账单…</text>
        </view>

        <!-- 空状态 -->
        <view v-if="!loading && billList.length === 0" class="empty-state">
          <view class="empty-icon-circle">
            <AppIcon name="file-text" color="#ff6b9d" :size="52" />
          </view>
          <template v-if="calculatorsLoaded && calculators.length === 0 && !calculatorId">
            <text class="empty-title">还没有分账计算器</text>
            <text class="empty-sub">创建分账计算器并保存账单后，可在此查看历史分账与收款进度</text>
            <view class="empty-action-btn" @tap="goCreateCalculator">
              去分账计算器
            </view>
          </template>
          <template v-else>
            <text class="empty-title">{{ loadError || "该时间范围内暂无账单" }}</text>
            <text v-if="!loadError && activePreset !== 'all'" class="empty-sub">可以切换其他时间范围或查看全部历史账单</text>
            <view v-if="!loadError && activePreset !== 'all'" class="empty-action-btn" @tap="resetFilter">
              查看全部账单
            </view>
          </template>
        </view>

        <!-- 没有更多数据 -->
        <view v-if="!loading && billList.length > 0 && !hasMore" class="no-more">
          <text>已展示全部 {{ totalElements }} 笔账单 · 左滑或点卡片可查看与管理</text>
        </view>
      </view>
    </scroll-view>

    <!-- 自定义日期区间底部抽屉 -->
    <view v-if="showDatePickerModal" class="sheet-mask">
      <view class="sheet-backdrop" @tap="closeDatePicker"></view>
      <view class="sheet-panel">
        <view class="sheet-header">
          <view>
            <text class="sheet-title">自定义日期区间</text>
            <text class="sheet-sub">支持按年份快选，或精确指定起止月份</text>
          </view>
          <view class="sheet-close" @tap="closeDatePicker">✕</view>
        </view>

        <view class="sheet-body">
          <text class="sheet-section-label">按年份快速选择</text>
          <view class="year-chip-row">
            <view
              v-for="y in quickYearOptions"
              :key="y"
              class="year-chip"
              :class="{ active: isDraftFullYear(y) }"
              @tap="selectDraftYear(y)"
            >
              {{ y }}全年
            </view>
          </view>

          <text class="sheet-section-label">精确起止月份</text>
          <view class="range-cards">
            <picker
              mode="date"
              fields="month"
              :value="draftStartMonthStr"
              @change="onDraftStartChange"
            >
              <view class="range-card">
                <text class="range-card-label">开始月份</text>
                <view class="range-card-val-row">
                  <text class="range-card-val">{{ draftStartLabel }}</text>
                  <text class="range-card-caret">▾</text>
                </view>
              </view>
            </picker>

            <text class="range-sep">至</text>

            <picker
              mode="date"
              fields="month"
              :value="draftEndMonthStr"
              @change="onDraftEndChange"
            >
              <view class="range-card">
                <text class="range-card-label">结束月份</text>
                <view class="range-card-val-row">
                  <text class="range-card-val">{{ draftEndLabel }}</text>
                  <text class="range-card-caret">▾</text>
                </view>
              </view>
            </picker>
          </view>

          <text v-if="draftRangeInvalid" class="range-error-tip">
            开始月份不能晚于结束月份，请重新调整
          </text>
        </view>

        <view class="sheet-footer">
          <button class="sheet-btn secondary" @tap="clearDateRangeAndApply">查看全部</button>
          <button
            class="sheet-btn primary"
            :disabled="draftRangeInvalid"
            @tap="applyDraftFilter"
          >应用筛选</button>
        </view>
      </view>
    </view>

    <!-- 账单详情底部抽屉 -->
    <view v-if="detailBill" class="sheet-mask">
      <view class="sheet-backdrop" @tap="closeDetailModal"></view>
      <view class="sheet-panel detail-sheet">
        <view class="sheet-header">
          <view>
            <view class="detail-head-row">
              <text class="sheet-title">{{ formatDate(detailBill.year, detailBill.month) }} 账单详情</text>
              <text v-if="detailBill.ruleName" class="bill-rule-tag">{{ detailBill.ruleName }}</text>
            </view>
            <text class="sheet-sub">
              总费用 ¥{{ formatMoney(detailBill.totalAmount) }}
              {{ detailBill.totalDays ? ` · 本月${detailBill.totalDays}天 / 居住${detailBill.ownerDays || 0}天` : "" }}
            </text>
          </view>
          <view class="sheet-close" @tap="closeDetailModal">✕</view>
        </view>

        <scroll-view class="detail-scroll" scroll-y>
          <view class="detail-scroll-inner">
            <view v-if="detailBill.note" class="detail-note-box">
              <text class="detail-note-label">备注：</text>
              <text class="detail-note-text">{{ detailBill.note }}</text>
            </view>

            <text class="sheet-section-label">费用明细</text>
            <view class="detail-box">
              <view v-for="fee in getBillFees(detailBill)" :key="fee.key" class="detail-modal-row">
                <view class="detail-left">
                  <text class="detail-icon">{{ fee.emoji || "💰" }}</text>
                  <text class="detail-label">{{ fee.name }}</text>
                </view>
                <text class="detail-value">¥{{ formatMoney(fee.amount) }}</text>
              </view>
            </view>

            <text v-if="billShares(detailBill).length" class="sheet-section-label">成员分摊明细（点击可展开构成）</text>
            <view v-if="billShares(detailBill).length" class="detail-box">
              <view
                v-for="(share, idx) in billShares(detailBill)"
                :key="share.key || share.name || idx"
                class="detail-share-block"
                @tap="toggleDetailShare(share, idx)"
              >
                <view class="detail-share-row">
                  <view class="detail-share-left">
                    <view class="detail-share-avatar">
                      <text v-if="share.emoji">{{ share.emoji }}</text>
                      <text v-else>{{ share.name ? [...share.name][0] : "友" }}</text>
                    </view>
                    <view>
                      <view class="detail-share-name-row">
                        <text class="detail-share-name">{{ share.name }}</text>
                        <text v-if="share.details?.length" class="detail-share-toggle">
                          {{ isDetailShareExpanded(share, idx) ? "收起 ▲" : "明细 ▾" }}
                        </text>
                      </view>
                      <text class="detail-share-pct">占总费用 {{ sharePercent(detailBill, share.amount) }}%</text>
                    </view>
                  </view>
                  <text class="detail-share-amt">¥{{ formatMoney(share.amount) }}</text>
                </view>
                <view
                  v-if="share.details?.length && isDetailShareExpanded(share, idx)"
                  class="detail-breakdown-box"
                >
                  <view
                    v-for="(d, dIdx) in share.details"
                    :key="dIdx"
                    class="detail-breakdown-line"
                  >
                    <text class="detail-breakdown-label">
                      {{ d.label }}{{ d.note ? `（${d.note}）` : "" }}
                    </text>
                    <text class="detail-breakdown-amt" :class="{ negative: Number(d.amount || 0) < 0 }">
                      {{ Number(d.amount || 0) < 0 ? `-¥${Math.abs(Number(d.amount)).toFixed(2)}` : `¥${formatMoney(d.amount)}` }}
                    </text>
                  </view>
                </view>
              </view>
            </view>

            <view v-if="detailBill.transfers?.length" class="detail-transfers-section">
              <view class="detail-transfers-head">
                <text class="sheet-section-label no-mb">转账与收款状态</text>
                <text
                  v-if="detailBill.unsettled"
                  class="detail-mark-all-btn"
                  @tap="markAllDetailTransfersPaid"
                >一键全员已收</text>
              </view>
              <view class="detail-box">
                <view
                  v-for="t in detailBill.transfers"
                  :key="t.id"
                  class="detail-transfer-row"
                  :class="{ paid: t.paid }"
                >
                  <view class="detail-transfer-left">
                    <text class="detail-transfer-names">{{ t.fromName }} → {{ t.toName }}</text>
                    <text class="detail-transfer-amt">¥{{ formatMoney(t.amount) }}</text>
                  </view>
                  <view
                    class="detail-transfer-pill"
                    :class="{ paid: t.paid }"
                    @tap="toggleDetailTransferPaid(t)"
                  >{{ t.paid ? "✓ 已收" : "标记已收" }}</view>
                </view>
              </view>
            </view>

            <view class="detail-quick-actions">
              <view v-if="detailBill.canEdit" class="detail-quick-pill" @tap="editDetailBill">
                <AppIcon name="edit" color="#4b6884" :size="24" />
                <text>编辑账单</text>
              </view>
              <view
                class="detail-quick-pill sync"
                :class="{ synced: detailBill.syncedBookIds?.length }"
                @tap="openDetailSyncSheet"
              >
                <AppIcon name="wallet" :color="detailBill.syncedBookIds?.length ? '#15803d' : '#d64580'" :size="24" />
                <text>{{ detailBill.syncedBookIds?.length ? `已同步(${detailBill.syncedBookIds.length}) · 再同步` : "同步到记账簿" }}</text>
              </view>
              <view class="detail-quick-pill" @tap="copyDetailBillText">
                <AppIcon name="file-text" color="#4b6884" :size="24" />
                <text>复制文案</text>
              </view>
            </view>
          </view>
        </scroll-view>

        <view class="sheet-footer">
          <button
            v-if="detailBill.canDelete"
            class="sheet-btn danger"
            @tap="confirmDeleteBill(detailBill)"
          >删除账单</button>
          <button class="sheet-btn primary" @tap="openDetailPoster">生成分享海报</button>
        </view>
      </view>
    </view>

    <SplitSyncLedgerSheet
      :visible="syncSheetVisible"
      :bill="syncTargetBill"
      :calculator-id="calculatorId"
      :calculator-name="calculatorDisplayName"
      :synced-book-ids="syncTargetBill?.syncedBookIds || []"
      @close="syncSheetVisible = false"
      @synced="handleBillSynced"
    />

    <SharePoster ref="sharePosterRef" :data="posterData" />
  </view>
</template>

<script setup>
import { ref, computed, onMounted, nextTick, getCurrentInstance } from "vue";
import { onShow } from "@dcloudio/uni-app";
import api from "@/api/costSharingApi.js";
import { getBillFees, buildBillShareText } from "@/utils/formula.js";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import SharePoster from "../components/SharePoster/SharePoster.vue";
import SplitSyncLedgerSheet from "../components/SplitSyncLedgerSheet/SplitSyncLedgerSheet.vue";
import { useAppTheme } from "@/utils/theme.js";
import { useScrollCenter } from "@/utils/scrollCenter.js";

const { themeClass, themeStyle, syncChrome } = useAppTheme();
const {
  scrollLeft: calcTabScrollLeft,
  onScroll: onCalcTabScroll,
  centerById: centerCalcTab,
} = useScrollCenter(".calc-tabs-scroll");

const swipeOptions = ref([
  {
    text: "删除",
    style: {
      backgroundColor: "#ff6b9d",
      color: "#fff",
      fontSize: "26rpx",
      padding: "0 30rpx",
    },
  },
]);

const quickPresets = [
  { key: "all", label: "全部" },
  { key: "thisYear", label: "今年" },
  { key: "last3", label: "近3月" },
  { key: "last6", label: "近6月" },
  { key: "last12", label: "近1年" },
];

const calculators = ref([]);
const calculatorsLoaded = ref(false);
const calculatorId = ref("");
const calculatorDisplayName = ref("");
const loadError = ref("");
const pageTitle = ref("历史分账");
const expandedDetailShares = ref({});
const syncSheetVisible = ref(false);
const syncTargetBill = ref(null);
const unsettledOnly = ref(false);
const enteredWithSpecificCalc = ref(false);

const billUnpaidCount = (bill) =>
  (Array.isArray(bill?.transfers) ? bill.transfers : []).filter((t) => !t.paid).length;

const toggleUnsettledOnly = () => {
  unsettledOnly.value = !unsettledOnly.value;
  scrollPresetToCenter("unsettled");
  reloadFromFirstPage();
};

const goCreateCalculator = () => {
  uni.navigateTo({
    url: "/pages/home/home",
    fail: () => uni.switchTab({ url: "/pages/overview/index" }),
  });
};

const switchCalculator = (calc) => {
  if (!calc || String(calc.id) === String(calculatorId.value)) {
    if (calc?.id != null) centerCalcTab(`bill-calc-tab-${calc.id}`);
    return;
  }
  calculatorId.value = String(calc.id);
  calculatorDisplayName.value = calc.name || "";
  pageTitle.value = enteredWithSpecificCalc.value && calc.name ? `${calc.name}账单` : "历史分账";
  centerCalcTab(`bill-calc-tab-${calc.id}`);
  reloadFromFirstPage();
};

const loadCalculatorsAndInit = async (preferredId = "") => {
  try {
    const list = (await api.calculator.getAll()) || [];
    const activeOnes = list.filter((c) => !c.archived);
    let visible = activeOnes.length ? [...activeOnes] : [...list];
    if (preferredId) {
      const matchedInAll = list.find((c) => String(c.id) === String(preferredId));
      if (matchedInAll && !visible.some((c) => String(c.id) === String(preferredId))) {
        visible.unshift(matchedInAll);
      }
    }
    calculators.value = visible;
    calculatorsLoaded.value = true;

    let target = preferredId
      ? visible.find((c) => String(c.id) === String(preferredId))
      : null;
    if (!target && visible.length) {
      target = visible.find((c) => Number(c.billCount || 0) > 0) || visible[0];
    }
    if (target) {
      calculatorId.value = String(target.id);
      calculatorDisplayName.value = target.name || calculatorDisplayName.value;
      pageTitle.value = enteredWithSpecificCalc.value && target.name ? `${target.name}账单` : "历史分账";
      centerCalcTab(`bill-calc-tab-${target.id}`);
      reloadFromFirstPage();
    } else if (preferredId) {
      calculatorId.value = String(preferredId);
      reloadFromFirstPage();
    }
  } catch (e) {
    calculatorsLoaded.value = true;
    if (preferredId) {
      calculatorId.value = String(preferredId);
      reloadFromFirstPage();
    } else {
      loadError.value = e?.message || "加载分账计算器失败";
    }
  }
};

const billList = ref([]);
const currentPage = ref(0);
const pageSize = ref(12);
const totalPages = ref(0);
const totalElements = ref(0);
const loading = ref(false);
const hasMore = ref(true);

const pageInstance = getCurrentInstance();

const activePreset = ref("last12");
const presetScrollLeft = ref(0);
let actualPresetScrollLeft = 0;

const onPresetScroll = (e) => {
  actualPresetScrollLeft = e?.detail?.scrollLeft || 0;
};

const scrollPresetToCenter = (key) => {
  if (!key) return;
  nextTick(() => {
    try {
      const query = uni.createSelectorQuery().in(pageInstance?.proxy);
      query.select(".preset-scroll").boundingClientRect();
      query.select(".preset-scroll").scrollOffset();
      query.select(`#preset-chip-${key}`).boundingClientRect();
      query.exec((res) => {
        const scrollRect = res?.[0];
        const scrollOffset = res?.[1];
        const itemRect = res?.[2];
        if (!scrollRect || !itemRect) return;
        const currentLeft = scrollOffset?.scrollLeft ?? actualPresetScrollLeft;
        const itemCenter = currentLeft + (itemRect.left - scrollRect.left) + itemRect.width / 2;
        const rawTarget = Math.max(0, Math.round(itemCenter - scrollRect.width / 2));
        const maxScroll =
          scrollOffset?.scrollWidth && scrollRect.width
            ? Math.max(0, Math.round(scrollOffset.scrollWidth - scrollRect.width))
            : null;
        const targetLeft = maxScroll !== null ? Math.min(rawTarget, maxScroll) : rawTarget;
        if (targetLeft === presetScrollLeft.value) {
          presetScrollLeft.value = Math.max(0, Math.round(currentLeft));
          nextTick(() => {
            presetScrollLeft.value = targetLeft;
          });
        } else {
          presetScrollLeft.value = targetLeft;
        }
      });
    } catch (_) {}
  });
};

const filterParams = ref({
  startYear: null,
  startMonth: null,
  endYear: null,
  endMonth: null,
});

// 自定义日期抽屉草稿（取消时不污染已生效筛选）
const showDatePickerModal = ref(false);
const draftFilter = ref({
  startYear: new Date().getFullYear(),
  startMonth: 1,
  endYear: new Date().getFullYear(),
  endMonth: new Date().getMonth() + 1,
});

// 账单详情与海报
const detailBill = ref(null);
const sharePosterRef = ref(null);
const posterTargetBill = ref(null);

const currentYear = new Date().getFullYear();
const quickYearOptions = computed(() => [currentYear, currentYear - 1, currentYear - 2]);

const pad2 = (n) => String(n).padStart(2, "0");

const formatDate = (year, month) => `${year}年${month}月`;
const formatMoney = (amount) => {
  const num = Number(amount || 0);
  return Number.isFinite(num) ? num.toFixed(2) : "0.00";
};

const billShares = (bill) => {
  if (!bill) return [];
  if (Array.isArray(bill.shares)) return bill.shares;
  return [];
};

const sharePercent = (bill, amount) => {
  const total = Number(bill?.totalAmount || 0);
  if (!total) return "0.0";
  return ((Number(amount || 0) / total) * 100).toFixed(1);
};

const loadedTotalAmount = computed(() =>
  billList.value.reduce((sum, b) => sum + Number(b?.totalAmount || 0), 0)
);

const dateRangeText = computed(() => {
  const { startYear, startMonth, endYear, endMonth } = filterParams.value;
  if (startYear && startMonth && endYear && endMonth) {
    if (startYear === endYear && startMonth === 1 && endMonth === 12) {
      return `${startYear}年全年`;
    }
    return `${startYear}年${startMonth}月 - ${endYear}年${endMonth}月`;
  }
  return "全部历史账单";
});

const shortCustomRangeText = computed(() => {
  const { startYear, startMonth, endYear, endMonth } = filterParams.value;
  if (startYear && startMonth && endYear && endMonth) {
    if (startYear === endYear) return `${startYear}.${startMonth}-${endMonth}`;
    return `${String(startYear).slice(2)}.${startMonth}-${String(endYear).slice(2)}.${endMonth}`;
  }
  return "自定义";
});

const draftStartMonthStr = computed(
  () => `${draftFilter.value.startYear}-${pad2(draftFilter.value.startMonth)}`
);
const draftEndMonthStr = computed(
  () => `${draftFilter.value.endYear}-${pad2(draftFilter.value.endMonth)}`
);
const draftStartLabel = computed(
  () => `${draftFilter.value.startYear}年${draftFilter.value.startMonth}月`
);
const draftEndLabel = computed(
  () => `${draftFilter.value.endYear}年${draftFilter.value.endMonth}月`
);

const draftRangeInvalid = computed(() => {
  const s = draftFilter.value.startYear * 100 + draftFilter.value.startMonth;
  const e = draftFilter.value.endYear * 100 + draftFilter.value.endMonth;
  return s > e;
});

const isDraftFullYear = (y) =>
  draftFilter.value.startYear === y &&
  draftFilter.value.startMonth === 1 &&
  draftFilter.value.endYear === y &&
  draftFilter.value.endMonth === 12;

const posterData = computed(() => {
  const bill = posterTargetBill.value;
  if (!bill) {
    return { year: "", month: "", calculatorName: "", ruleName: "", note: "", fees: [], shares: [], totalAmount: "0.00" };
  }
  return {
    year: bill.year,
    month: bill.month,
    calculatorName: calculatorDisplayName.value || pageTitle.value,
    ruleName: bill.ruleName || "",
    totalDays: bill.totalDays,
    ownerDays: bill.ownerDays,
    note: bill.note || "",
    fees: getBillFees(bill),
    shares: billShares(bill).map((share) => ({
      ...share,
      amount: formatMoney(share.amount),
    })),
    transfers: Array.isArray(bill.transfers) ? bill.transfers : [],
    totalAmount: formatMoney(bill.totalAmount),
  };
});

const buildRangeForPreset = (presetKey) => {
  const now = new Date();
  const ey = now.getFullYear();
  const em = now.getMonth() + 1;
  if (presetKey === "all") {
    return { startYear: null, startMonth: null, endYear: null, endMonth: null };
  }
  if (presetKey === "thisYear") {
    return { startYear: ey, startMonth: 1, endYear: ey, endMonth: 12 };
  }
  const offsetMonths = presetKey === "last3" ? 2 : presetKey === "last6" ? 5 : 11;
  const start = new Date(ey, now.getMonth() - offsetMonths, 1);
  return {
    startYear: start.getFullYear(),
    startMonth: start.getMonth() + 1,
    endYear: ey,
    endMonth: em,
  };
};

const reloadFromFirstPage = () => {
  currentPage.value = 0;
  billList.value = [];
  totalElements.value = 0;
  hasMore.value = true;
  loadBills();
};

const applyQuickPreset = (presetKey) => {
  scrollPresetToCenter(presetKey);
  if (activePreset.value === presetKey && !loading.value) return;
  activePreset.value = presetKey;
  filterParams.value = buildRangeForPreset(presetKey);
  reloadFromFirstPage();
};

const openDatePicker = () => {
  scrollPresetToCenter("custom");
  const now = new Date();
  const cur = filterParams.value;
  draftFilter.value = {
    startYear: cur.startYear || now.getFullYear(),
    startMonth: cur.startMonth || 1,
    endYear: cur.endYear || now.getFullYear(),
    endMonth: cur.endMonth || now.getMonth() + 1,
  };
  showDatePickerModal.value = true;
};

const closeDatePicker = () => {
  showDatePickerModal.value = false;
};

const selectDraftYear = (y) => {
  draftFilter.value = {
    startYear: y,
    startMonth: 1,
    endYear: y,
    endMonth: 12,
  };
};

const parseMonthValue = (val) => {
  const parts = String(val || "").split("-").map(Number);
  if (parts.length >= 2 && Number.isFinite(parts[0]) && Number.isFinite(parts[1])) {
    return { year: parts[0], month: parts[1] };
  }
  return null;
};

const onDraftStartChange = (e) => {
  const parsed = parseMonthValue(e?.detail?.value);
  if (!parsed) return;
  draftFilter.value = {
    ...draftFilter.value,
    startYear: parsed.year,
    startMonth: parsed.month,
  };
};

const onDraftEndChange = (e) => {
  const parsed = parseMonthValue(e?.detail?.value);
  if (!parsed) return;
  draftFilter.value = {
    ...draftFilter.value,
    endYear: parsed.year,
    endMonth: parsed.month,
  };
};

const applyDraftFilter = () => {
  if (draftRangeInvalid.value) {
    uni.showToast({ title: "开始月份不能晚于结束月份", icon: "none" });
    return;
  }
  filterParams.value = { ...draftFilter.value };
  activePreset.value =
    draftFilter.value.startYear === currentYear &&
    draftFilter.value.startMonth === 1 &&
    draftFilter.value.endYear === currentYear &&
    draftFilter.value.endMonth === 12
      ? "thisYear"
      : "custom";
  closeDatePicker();
  scrollPresetToCenter(activePreset.value);
  reloadFromFirstPage();
};

const clearDateRangeAndApply = () => {
  closeDatePicker();
  resetFilter();
};

const resetFilter = () => {
  activePreset.value = "all";
  filterParams.value = buildRangeForPreset("all");
  scrollPresetToCenter("all");
  reloadFromFirstPage();
};

const navigateToStatistics = () => {
  const query = calculatorId.value ? `?calculatorId=${calculatorId.value}` : "";
  uni.navigateTo({
    url: `/subpackages/statistics/index${query}`,
    fail: (err) => {
      console.error("导航失败", err);
      uni.showToast({ title: "页面跳转失败", icon: "none" });
    },
  });
};

const loadBills = async () => {
  if (!calculatorId.value || loading.value || !hasMore.value) return;

  loading.value = true;
  try {
    const query = {
      calculatorId: calculatorId.value,
      page: currentPage.value,
      size: pageSize.value,
      unsettledOnly: unsettledOnly.value ? true : undefined,
    };
    if (filterParams.value.startYear && filterParams.value.startMonth) {
      query.startYear = filterParams.value.startYear;
      query.startMonth = filterParams.value.startMonth;
    }
    if (filterParams.value.endYear && filterParams.value.endMonth) {
      query.endYear = filterParams.value.endYear;
      query.endMonth = filterParams.value.endMonth;
    }

    const result = await api.bill.getPage(query);
    loadError.value = "";
    const newBills = result?.content || [];
    billList.value = currentPage.value === 0 ? newBills : [...billList.value, ...newBills];
    totalPages.value = result?.totalPages || 0;
    totalElements.value = result?.totalElements ?? billList.value.length;
    hasMore.value = currentPage.value < totalPages.value - 1;
  } catch (error) {
    loadError.value = error.message || "加载失败，请稍后重试";
    if ([401, 403, 404].includes(error.status)) {
      billList.value = [];
      totalElements.value = 0;
      hasMore.value = false;
    }
    console.error("加载账单失败", error);
  } finally {
    loading.value = false;
  }
};

const loadMore = () => {
  if (hasMore.value && !loading.value) {
    currentPage.value++;
    loadBills();
  }
};

const confirmDeleteBill = (bill) => {
  if (!bill?.id) return;
  uni.showModal({
    title: "确认删除",
    content: `确定要删除 ${formatDate(bill.year, bill.month)} 的账单吗？`,
    confirmColor: "#ff6b9d",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.bill.delete(bill.id);
        uni.showToast({ title: "删除成功", icon: "success" });
        billList.value = billList.value.filter((b) => b.id !== bill.id);
        totalElements.value = Math.max(0, totalElements.value - 1);
        if (detailBill.value?.id === bill.id) {
          detailBill.value = null;
        }
      } catch (error) {
        console.error("删除账单失败", error);
        uni.showToast({ title: "删除失败", icon: "none" });
      }
    },
  });
};

const handleSwipeClick = (e, bill) => {
  if (e.index === 0) {
    confirmDeleteBill(bill);
  }
};

const viewBillDetail = (bill) => {
  if (!bill) return;
  expandedDetailShares.value = {};
  detailBill.value = bill;
};

const closeDetailModal = () => {
  detailBill.value = null;
};

const detailShareKey = (share, idx) => String(share?.key || share?.name || idx);
const isDetailShareExpanded = (share, idx) => Boolean(expandedDetailShares.value[detailShareKey(share, idx)]);
const toggleDetailShare = (share, idx) => {
  if (!share?.details?.length) return;
  const k = detailShareKey(share, idx);
  expandedDetailShares.value = {
    ...expandedDetailShares.value,
    [k]: !expandedDetailShares.value[k],
  };
};

const editDetailBill = () => {
  if (!detailBill.value?.id) return;
  const billId = detailBill.value.id;
  detailBill.value = null;
  uni.navigateTo({
    url: `/subpackages/manage/calculator/index?id=${calculatorId.value}&editBillId=${billId}`,
  });
};

const openDetailSyncSheet = () => {
  if (!detailBill.value) return;
  syncTargetBill.value = detailBill.value;
  syncSheetVisible.value = true;
};

const handleBillSynced = (payload) => {
  if (!syncTargetBill.value?.id || payload?.bookId == null) return;
  const billId = syncTargetBill.value.id;
  const nextIds = [...new Set([...(syncTargetBill.value.syncedBookIds || []), payload.bookId])];
  syncTargetBill.value = { ...syncTargetBill.value, syncedBookIds: nextIds };
  if (detailBill.value?.id === billId) {
    detailBill.value = { ...detailBill.value, syncedBookIds: nextIds };
  }
  billList.value = billList.value.map((b) => (b.id === billId ? { ...b, syncedBookIds: nextIds } : b));
};

const applyUpdatedBill = (updated) => {
  if (!updated?.id) return;
  if (detailBill.value?.id === updated.id) {
    detailBill.value = updated;
  }
  if (unsettledOnly.value && !updated.unsettled) {
    billList.value = billList.value.filter((b) => b.id !== updated.id);
    totalElements.value = Math.max(0, totalElements.value - 1);
  } else {
    billList.value = billList.value.map((b) => (b.id === updated.id ? updated : b));
  }
};

const toggleDetailTransferPaid = async (transfer) => {
  if (!detailBill.value?.id || !transfer?.id) return;
  try {
    const updated = await api.bill.updateTransferStatus(detailBill.value.id, {
      transferId: transfer.id,
      paid: !transfer.paid,
    });
    applyUpdatedBill(updated);
  } catch (_) {}
};

const markAllDetailTransfersPaid = async () => {
  if (!detailBill.value?.id) return;
  try {
    const updated = await api.bill.updateTransferStatus(detailBill.value.id, { markAllPaid: true });
    applyUpdatedBill(updated);
    uni.showToast({ title: "已全部标记结清", icon: "success" });
  } catch (_) {}
};

const copyDetailBillText = () => {
  if (!detailBill.value) return;
  const text = buildBillShareText(detailBill.value, { calculatorName: calculatorDisplayName.value || pageTitle.value });
  if (!text) return;
  uni.setClipboardData({
    data: text,
    success: () => {
      uni.showToast({ title: "对账文案已复制", icon: "success" });
    },
  });
};

const openDetailPoster = () => {
  if (!detailBill.value) return;
  posterTargetBill.value = detailBill.value;
  detailBill.value = null;
  setTimeout(() => {
    sharePosterRef.value?.show();
  }, 60);
};

onShow(() => {
  syncChrome(false);
  if (!calculatorsLoaded.value) return;
  if (!calculatorId.value || loading.value) return;
  reloadFromFirstPage();
});

onMounted(() => {
  const pages = getCurrentPages();
  const current = pages[pages.length - 1];
  const options = current?.options || {};

  const incomingId = options.calculatorId || options.id || "";
  enteredWithSpecificCalc.value = Boolean(incomingId);
  const calculatorName = options.name || "";
  let decodedName = calculatorName;
  try {
    decodedName = decodeURIComponent(calculatorName);
  } catch {}
  calculatorDisplayName.value = decodedName || "";
  pageTitle.value = decodedName ? `${decodedName}账单` : "历史分账";

  activePreset.value = "last12";
  filterParams.value = buildRangeForPreset("last12");
  loadCalculatorsAndInit(incomingId);
  setTimeout(() => {
    scrollPresetToCenter(activePreset.value);
  }, 80);
});
</script>

<style lang="scss" scoped>
.container {
  display: flex;
  flex-direction: column;
  height: 100vh;
  overflow: hidden;
  background: var(--theme-bg);
}

.header-wrap {
  flex-shrink: 0;
  padding: 0 24rpx;
}

/* 分账计算器横向切换栏 */
.calc-tabs-scroll {
  flex-shrink: 0;
  width: 100%;
  white-space: nowrap;
  padding: 4rpx 0 12rpx;
}
.calc-tabs-row {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  padding: 2rpx 24rpx;
}
.calc-tab-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  height: 62rpx;
  padding: 0 22rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.88));
  border: 1.5rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.06));
  color: var(--theme-text-sub, #4b6884);
  font-size: 25rpx;
  font-weight: 600;
  box-shadow: var(--theme-card-shadow, 0 4rpx 12rpx rgba(90, 124, 154, 0.08));
}
.calc-tab-chip.active {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff5c93 100%));
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
  font-weight: 700;
}
.calc-tab-emoji {
  font-size: 26rpx;
  line-height: 1;
}
.calc-tab-name {
  max-width: 240rpx;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.calc-tab-cnt {
  font-size: 20rpx;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.08);
  color: inherit;
}
.calc-tab-chip.active .calc-tab-cnt {
  background: rgba(255, 255, 255, 0.24);
}

/* 筛选与汇总控制区 */
.filter-panel {
  flex-shrink: 0;
  padding: 0 24rpx 14rpx;
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}

.preset-bar {
  display: flex;
  align-items: center;
  gap: 14rpx;
}

.preset-scroll {
  flex: 1;
  min-width: 0;
  white-space: nowrap;
}

.preset-row {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  padding: 2rpx 12rpx 2rpx 2rpx;
}

.preset-chip {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  height: 60rpx;
  padding: 0 22rpx;
  border-radius: 999rpx;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.78));
  border: 1.5rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.92));
  color: var(--theme-text-sub, #4b6884);
  font-size: 24rpx;
  font-weight: 600;
  box-shadow: var(--theme-card-shadow, 0 4rpx 12rpx rgba(90, 124, 154, 0.08));
  transition: all 0.16s ease;
}

.preset-chip.active {
  background: var(--theme-accent, linear-gradient(135deg, #5a7c9a 0%, #4b6884 100%));
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
  font-weight: 700;
  box-shadow: var(--theme-card-shadow, 0 6rpx 16rpx rgba(75, 104, 132, 0.24));
}

.preset-chip.custom-chip.active {
  background: var(--theme-accent, linear-gradient(135deg, #ff6b9d 0%, #ff9ab8 100%));
  box-shadow: var(--theme-card-shadow, 0 6rpx 16rpx rgba(255, 107, 157, 0.28));
}

.stats-pill {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6rpx;
  height: 60rpx;
  padding: 0 22rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff6b9d 0%, #ff9ab8 100%));
  box-shadow: var(--theme-card-shadow, 0 6rpx 16rpx rgba(255, 107, 157, 0.26));
}

.stats-pill:active {
  transform: scale(0.96);
}

.stats-pill-text {
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-accent-text, #ffffff);
}

.summary-strip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding: 14rpx 20rpx;
  border-radius: 20rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.72));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.88));
  box-shadow: var(--theme-card-shadow, 0 4rpx 14rpx rgba(90, 124, 154, 0.06));
}

.summary-range {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
}

.summary-range-text {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.summary-caret {
  font-size: 20rpx;
  color: var(--theme-text-muted, #7c95aa);
}

.summary-metrics {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  flex-shrink: 0;
}

.summary-count {
  font-size: 22rpx;
  color: var(--theme-text-sub, #6b8aa6);
  font-weight: 600;
}

.summary-dot {
  font-size: 22rpx;
  color: var(--theme-text-muted, #b0c4d6);
}

.summary-sum {
  font-size: 23rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #d64580);
  font-variant-numeric: tabular-nums;
}

.summary-reset {
  margin-left: 6rpx;
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, rgba(90, 124, 154, 0.1));
  color: var(--theme-text-sub, #4b6884);
  font-size: 20rpx;
  font-weight: 700;
}

/* 账单列表区 */
.bill-list {
  flex: 1;
  min-height: 0;
  width: 100%;
}

.bill-list-inner {
  padding: 6rpx 24rpx calc(36rpx + env(safe-area-inset-bottom));
  box-sizing: border-box;
}

.bill-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border-radius: 26rpx;
  padding: 26rpx 26rpx 22rpx;
  box-shadow: var(--theme-card-shadow, 0 8rpx 24rpx rgba(90, 124, 154, 0.09));
  margin-bottom: 20rpx;
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.95));
  transition: transform 0.14s ease;
}

.bill-card:active {
  transform: scale(0.985);
}

:deep(.uni-swipe_button) {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26rpx;
  margin-bottom: 20rpx;
  border-radius: 26rpx;
}

.bill-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12rpx;
  margin-bottom: 18rpx;
  padding-bottom: 18rpx;
  border-bottom: 1rpx solid var(--theme-divider, #eef3f8);
}

.bill-title-wrap {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex-wrap: wrap;
}

.bill-date {
  font-size: 31rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2c4359);
}

.bill-rule-tag {
  padding: 3rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #edf5fb);
  color: var(--theme-text-sub, #4b6884);
  font-size: 20rpx;
  font-weight: 700;
}

.bill-total-wrap {
  display: flex;
  align-items: baseline;
  gap: 10rpx;
  flex-shrink: 0;
}

.bill-total {
  font-size: 36rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #e64980);
  font-variant-numeric: tabular-nums;
}

.bill-detail-arrow {
  font-size: 21rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #8ca3b8);
}

.bill-details {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}

.detail-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
}

.detail-left {
  display: flex;
  align-items: center;
  gap: 12rpx;
  min-width: 0;
  flex: 1;
}

.detail-icon-badge {
  width: 44rpx;
  height: 44rpx;
  border-radius: 14rpx;
  background: var(--theme-surface-soft, #f4f8fc);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.detail-icon {
  font-size: 24rpx;
  line-height: 1;
}

.detail-label {
  font-size: 26rpx;
  color: var(--theme-text-sub, #526e88);
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.detail-value {
  flex-shrink: 0;
  font-size: 27rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
  font-variant-numeric: tabular-nums;
}

.bill-shares-strip {
  margin-top: 18rpx;
  padding-top: 14rpx;
  border-top: 1rpx dashed var(--theme-divider, #e6eef5);
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}

.share-mini-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 5rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff5f9);
  border: 1rpx solid var(--theme-card-border, #ffe0ec);
}

.share-mini-name {
  font-size: 21rpx;
  color: var(--theme-text-sub, #5a7c9a);
  font-weight: 600;
}

.share-mini-amt {
  font-size: 21rpx;
  color: var(--theme-badge-text, #d64580);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.loading-tip,
.no-more {
  text-align: center;
  padding: 26rpx 0 18rpx;
  color: var(--theme-text-muted, #6b8aa6);
  font-size: 23rpx;
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 110rpx 36rpx;
  text-align: center;
}

.empty-icon-circle {
  width: 112rpx;
  height: 112rpx;
  margin-bottom: 22rpx;
  border-radius: 32rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.85));
  border: 1rpx solid var(--theme-card-border, transparent);
  box-shadow: var(--theme-card-shadow, 0 8rpx 22rpx rgba(90, 124, 154, 0.08));
  display: flex;
  align-items: center;
  justify-content: center;
}

.empty-title {
  font-size: 29rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
}

.empty-sub {
  margin-top: 10rpx;
  font-size: 23rpx;
  color: var(--theme-text-muted, #7c95aa);
}

.empty-action-btn {
  margin-top: 28rpx;
  padding: 14rpx 36rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff6b9d 0%, #ff9ab8 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 25rpx;
  font-weight: 700;
  box-shadow: var(--theme-card-shadow, 0 6rpx 16rpx rgba(255, 107, 157, 0.25));
}

/* 通用底部抽屉 */
.sheet-mask {
  position: fixed;
  inset: 0;
  z-index: 1000;
  display: flex;
  align-items: flex-end;
}

.sheet-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.56);
}

.sheet-panel {
  position: relative;
  z-index: 1;
  width: 100%;
  background: var(--theme-card-solid, #ffffff);
  border-top: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 34rpx 34rpx 0 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  max-height: 82vh;
}

.sheet-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  padding: 28rpx 30rpx 20rpx;
  border-bottom: 1rpx solid var(--theme-divider, #eef2f6);
  flex-shrink: 0;
}

.detail-head-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex-wrap: wrap;
}

.sheet-title {
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2c4359);
}

.sheet-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7c95aa);
}

.sheet-close {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f3f6fa);
  color: var(--theme-text-sub, #6b8aa6);
  font-size: 28rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.sheet-body {
  padding: 24rpx 28rpx 20rpx;
}

.sheet-section-label {
  display: block;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #4b6884);
  margin-bottom: 14rpx;
}

.year-chip-row {
  display: flex;
  gap: 12rpx;
  margin-bottom: 26rpx;
}

.year-chip {
  flex: 1;
  height: 68rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f4f7fb);
  border: 2rpx solid var(--theme-input-border, #e3ecf4);
  color: var(--theme-text-sub, #4b6884);
  font-size: 25rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}

.year-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #d64580);
}

.range-cards {
  display: flex;
  align-items: center;
  gap: 16rpx;
}

.range-cards picker {
  flex: 1;
}

.range-card {
  padding: 18rpx 20rpx;
  border-radius: 20rpx;
  background: var(--theme-input-bg, #f7fafd);
  border: 2rpx solid var(--theme-input-border, #e3ecf4);
}

.range-card-label {
  display: block;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7c95aa);
  margin-bottom: 6rpx;
}

.range-card-val-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.range-card-val {
  font-size: 28rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2c4359);
  font-variant-numeric: tabular-nums;
}

.range-card-caret {
  font-size: 22rpx;
  color: var(--theme-text-muted, #7c95aa);
}

.range-sep {
  font-size: 24rpx;
  color: var(--theme-text-muted, #7c95aa);
  font-weight: 600;
  flex-shrink: 0;
}

.range-error-tip {
  display: block;
  margin-top: 14rpx;
  font-size: 22rpx;
  color: #ef4444;
  font-weight: 600;
}

/* 详情弹窗内部 */
.detail-scroll {
  max-height: 54vh;
}

.detail-scroll-inner {
  padding: 22rpx 28rpx 16rpx;
  box-sizing: border-box;
}

.detail-box {
  background: var(--theme-surface-soft, #f7fafd);
  border: 1rpx solid var(--theme-input-border, #e8f0f7);
  border-radius: 22rpx;
  padding: 8rpx 20rpx;
  margin-bottom: 22rpx;
}

.detail-modal-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16rpx 0;
  border-bottom: 1rpx solid var(--theme-divider, #edf3f8);
}

.detail-modal-row:last-child {
  border-bottom: none;
}

.detail-share-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16rpx 0;
  border-bottom: 1rpx solid var(--theme-divider, #edf3f8);
}

.detail-share-row:last-child {
  border-bottom: none;
}

.detail-share-left {
  display: flex;
  align-items: center;
  gap: 14rpx;
}

.detail-share-avatar {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 26rpx;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
}

.detail-share-name {
  display: block;
  font-size: 27rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2c4359);
}

.detail-share-pct {
  display: block;
  margin-top: 2rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7c95aa);
}

.detail-share-amt {
  font-size: 30rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #e64980);
  font-variant-numeric: tabular-nums;
}

.sheet-footer {
  display: flex;
  gap: 16rpx;
  padding: 18rpx 28rpx calc(26rpx + env(safe-area-inset-bottom));
  border-top: 1rpx solid var(--theme-divider, #eef2f6);
  background: var(--theme-card-solid, #ffffff);
  flex-shrink: 0;
}

.sheet-btn {
  flex: 1;
  height: 84rpx;
  line-height: 84rpx;
  border-radius: 999rpx;
  font-size: 28rpx;
  font-weight: 700;
  border: none;
  margin: 0;
}

.sheet-btn::after {
  border: none;
}

.sheet-btn.secondary {
  flex: 0.72;
  background: var(--theme-surface-soft, #eef4f9);
  color: var(--theme-text-sub, #5a7c9a);
}

.sheet-btn.danger {
  flex: 0.72;
  background: rgba(239, 68, 68, 0.14);
  color: #ef4444;
}

.sheet-btn.primary {
  background: var(--theme-accent, linear-gradient(135deg, #ff6b9d 0%, #ff9ab8 100%));
  color: var(--theme-accent-text, #ffffff);
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(255, 107, 157, 0.26));
}

.sheet-btn[disabled] {
  opacity: 0.45;
}

.bill-synced-tag {
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: rgba(16, 185, 129, 0.14);
  color: var(--theme-inc-color, #15803d);
  font-size: 20rpx;
  font-weight: 700;
}

.bill-note-preview {
  display: block;
  margin-bottom: 12rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #64748b);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.detail-note-box {
  padding: 14rpx 18rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 1rpx solid var(--theme-input-border, #e2e8f0);
  margin-bottom: 18rpx;
  font-size: 23rpx;
  line-height: 1.5;
}
.detail-note-label {
  font-weight: 700;
  color: var(--theme-text-sub, #475569);
}
.detail-note-text {
  color: var(--theme-text-main, #334155);
}

.detail-share-block {
  border-bottom: 1rpx solid var(--theme-divider, #f1f5f9);
}
.detail-share-block:last-child {
  border-bottom: none;
}
.detail-share-name-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.detail-share-toggle {
  font-size: 19rpx;
  color: var(--theme-badge-text, #d64580);
  background: var(--theme-badge-bg, #fff0f6);
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  font-weight: 600;
}
.detail-breakdown-box {
  padding: 4rpx 0 14rpx 76rpx;
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}
.detail-breakdown-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 22rpx;
}
.detail-breakdown-label {
  color: var(--theme-text-muted, #64748b);
}
.detail-breakdown-amt {
  font-weight: 700;
  color: var(--theme-text-main, #334155);
}
.detail-breakdown-amt.negative {
  color: var(--theme-inc-color, #16a34a);
}

.detail-quick-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
  margin-top: 20rpx;
}
.detail-quick-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 12rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-main, #334155);
  font-size: 23rpx;
  font-weight: 700;
}
.detail-quick-pill.sync {
  background: var(--theme-badge-bg, #fff1f5);
  color: var(--theme-badge-text, #d64580);
}
.detail-quick-pill.sync.synced {
  background: rgba(16, 185, 129, 0.14);
  color: var(--theme-inc-color, #15803d);
}

.unsettled-chip.active {
  background: linear-gradient(135deg, #f59e0b 0%, #fbbf24 100%) !important;
  color: #ffffff !important;
}

.bill-settle-tag {
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: rgba(245, 158, 11, 0.16);
  color: #d97706;
  font-size: 20rpx;
  font-weight: 700;
}
.bill-settle-tag.settled {
  background: rgba(14, 165, 233, 0.16);
  color: #0284c7;
}

.detail-transfers-section {
  margin-top: 20rpx;
}
.detail-transfers-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10rpx;
}
.sheet-section-label.no-mb {
  margin-bottom: 0;
}
.detail-mark-all-btn {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-inc-color, #0f766e);
  text-decoration: underline;
}
.detail-transfer-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding: 16rpx 0;
  border-bottom: 1rpx solid var(--theme-divider, #f1f5f9);
}
.detail-transfer-row:last-child {
  border-bottom: none;
}
.detail-transfer-row.paid {
  opacity: 0.72;
}
.detail-transfer-left {
  display: flex;
  align-items: baseline;
  gap: 12rpx;
}
.detail-transfer-names {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
}
.detail-transfer-amt {
  font-size: 27rpx;
  font-weight: 800;
  color: var(--theme-inc-color, #0f766e);
}
.detail-transfer-pill {
  padding: 8rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 22rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.detail-transfer-pill.paid {
  background: rgba(16, 185, 129, 0.16);
  color: var(--theme-inc-color, #15803d);
}
</style>
