<template>
  <view class="container">
    <CustomHeader :title="calculator.name || '分账计算'" />

    <view v-if="calculator.id" class="calculator-toolbar">
      <text
        class="access-pill"
        :class="calculator.currentRole === 'OWNER' ? 'owner' : 'shared'"
      >{{ calculator.currentRole === 'OWNER' ? '我创建的' : '同伴共享' }}</text>
      <view class="toolbar-actions">
        <view class="toolbar-pill" @tap="viewCompanions">
          <AppIcon name="users" color="#4b6884" :size="24" />
          <text>同伴</text>
        </view>
        <view class="toolbar-pill bills-pill" @tap="viewBillList">
          <AppIcon name="file-text" color="#2f7a78" :size="24" />
          <text>历史账单</text>
          <text class="iconfont icon-a-icon-right pill-arrow"></text>
        </view>
      </view>
    </view>

    <view class="form-container">
      <view v-if="ledgerBanner" class="ledger-banner">
        <view class="ledger-banner-row">
          <AppIcon name="sparkles" color="#d64580" :size="26" />
          <text class="ledger-banner-title">{{ ledgerBanner }}</text>
        </view>
        <view v-if="ledgerAllocations.length && feeDefinitions.length > 1" class="ledger-alloc-list">
          <picker
            v-for="(item, idx) in ledgerAllocations"
            :key="`${item.entryId || idx}-${idx}`"
            mode="selector"
            :range="feeOptionNames"
            :value="feeOptionIndex(item.feeKey)"
            @change="onAllocationFeeChange(idx, $event)"
          >
            <view class="ledger-alloc-chip" :class="{ fallback: !item.matched }">
              <text class="alloc-src">{{ item.title }} ¥{{ Number(item.amount || 0).toFixed(2) }}</text>
              <text class="alloc-arrow">→</text>
              <text class="alloc-dst">{{ item.feeName }}</text>
              <text class="iconfont icon-a-icon-down alloc-caret"></text>
            </view>
          </picker>
        </view>
        <text v-if="ledgerMappingHint" class="ledger-banner-sub">{{ ledgerMappingHint }}</text>
      </view>

      <!-- 三步流程轻提示 -->
      <view class="bill-steps-bar">
        <view class="step-pill active">
          <text class="step-dot">1</text>
          <text>填金额</text>
        </view>
        <text class="step-sep">›</text>
        <view class="step-pill" :class="{ active: showResult }">
          <text class="step-dot">2</text>
          <text>看试算</text>
        </view>
        <text class="step-sep">›</text>
        <view class="step-pill" :class="{ active: hasSaved }">
          <text class="step-dot">3</text>
          <text>确认保存</text>
        </view>
      </view>

      <!-- 账单周期（年月并排双列） -->
      <view class="section-head">
        <text class="section-label">账单周期</text>
      </view>
      <view class="period-grid">
        <picker mode="selector" :range="yearOptions" :value="yearIndex" @change="onYearChange">
          <view class="picker-card">
            <text class="picker-caption">年份</text>
            <view class="picker-val-row">
              <text class="picker-label">{{ form.year ? `${form.year}年` : "请选择" }}</text>
              <text class="iconfont icon-a-icon-down picker-arrow"></text>
            </view>
          </view>
        </picker>
        <picker mode="selector" :range="monthOptions" :value="monthIndex" @change="onMonthChange">
          <view class="picker-card">
            <text class="picker-caption">月份</text>
            <view class="picker-val-row">
              <text class="picker-label">{{ form.month ? `${form.month}月` : "请选择" }}</text>
              <text class="iconfont icon-a-icon-down picker-arrow"></text>
            </view>
          </view>
        </picker>
      </view>

      <!-- 天数比例输入区 -->
      <view v-if="config.useStayDays" class="days-card">
        <view class="days-card-head">
          <view class="days-card-head-left">
            <AppIcon name="calendar" color="#2f7a78" :size="24" />
            <text class="days-card-title">天数比例参数</text>
          </view>
          <text
            class="days-auto-tag"
            :class="{ resettable: Number(form.totalDays) !== selectedMonthDays }"
            @tap="syncTotalDaysForPeriod"
          >{{ Number(form.totalDays) === selectedMonthDays ? `${form.month}月共 ${selectedMonthDays} 天` : `恢复 ${selectedMonthDays} 天` }}</text>
        </view>
        <view class="days-grid">
          <view class="day-field">
            <text class="day-label">{{ dayLabels.total }}</text>
            <view class="day-input-box">
              <input v-model.number="form.totalDays" type="number" class="day-input" :placeholder="String(selectedMonthDays)" />
              <text class="day-unit">天</text>
            </view>
          </view>
          <view class="day-field">
            <text class="day-label">{{ dayLabels.counted }}</text>
            <view class="day-input-box">
              <input v-model.number="form.ownerDays" type="number" class="day-input" placeholder="0" />
              <text class="day-unit">天</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 费用项输入区 -->
      <view class="section-head">
        <text class="section-label">费用明细</text>
        <text class="section-total">已填合计 ¥{{ enteredFeeTotal.toFixed(2) }}</text>
      </view>
      <view class="fee-list">
        <view
          v-for="fee in feeDefinitions"
          :key="fee.key"
          class="fee-row"
          :class="{ prefilled: isPrefilledFee(fee.key) }"
        >
          <view class="fee-left">
            <view class="fee-icon-badge">
              <text v-if="fee.emoji" class="fee-logo">{{ fee.emoji }}</text>
              <AppIcon v-else name="coins" color="#5a7c9a" :size="28" />
            </view>
            <view class="fee-name-col">
              <text class="fee-name">{{ fee.name }}</text>
              <text v-if="isPrefilledFee(fee.key)" class="fee-prefill-tag">已带入</text>
            </view>
          </view>
          <view class="fee-input-box">
            <text class="currency-prefix">¥</text>
            <input
              v-model="form.fees[fee.key]"
              type="digit"
              class="fee-input"
              placeholder="0.00"
              placeholder-class="fee-placeholder"
            />
          </view>
        </view>
      </view>

      <!-- 分配方案切换 -->
      <view v-if="config.rules.length > 1" class="rule-section">
        <view class="section-head">
          <text class="section-label">分配方案</text>
        </view>
        <view class="rule-chips">
          <view
            v-for="(name, idx) in ruleNames"
            :key="idx"
            class="rule-chip"
            :class="{ active: ruleIndex === idx }"
            @tap="ruleIndex = idx"
          >
            {{ name }}
          </view>
        </view>
      </view>

      <view class="button-group">
        <button
          class="btn btn-primary"
          :loading="calculating"
          :disabled="calculating || saving || !calculator.id || (showResult && hasSaved)"
          @tap="calculateBill"
        >
          {{ showResult && hasSaved ? '修改金额后可重新试算' : '查看分摊结果' }}
        </button>
      </view>

      <text v-if="errorMessage" class="error">{{ errorMessage }}</text>

      <!-- 现代票据式分摊结果卡片 -->
      <view v-if="showResult" class="result">
        <view class="result-top">
          <view class="result-header">
            <view class="result-title-row">
              <AppIcon name="coins" color="#ff6b9d" :size="32" />
              <text class="result-title">费用分摊结果</text>
            </view>
            <text class="save-badge" :class="{ saved: hasSaved }">
              {{ hasSaved ? '✓ 已保存' : '试算预览 · 未保存' }}
            </text>
          </view>
          <view class="result-total-block">
            <text class="result-total-label">{{ form.year }}年{{ form.month }}月 总费用</text>
            <text class="result-total-val">¥{{ totalAmount.toFixed(2) }}</text>
          </view>
        </view>

        <view class="share-cards">
          <view v-for="share in shares" :key="share.key" class="share-row">
            <view class="share-left">
              <view class="share-avatar">
                <text v-if="share.emoji">{{ share.emoji }}</text>
                <text v-else>{{ share.name ? [...share.name][0] : '友' }}</text>
              </view>
              <view class="share-info">
                <text class="share-name">{{ share.name }}</text>
                <text class="share-pct">占总费用 {{ sharePercent(share.amount) }}%</text>
              </view>
            </view>
            <text class="share-amount">¥{{ share.amount.toFixed(2) }}</text>
          </view>
        </view>

        <view class="result-actions">
          <button
            class="btn btn-primary"
            :loading="saving"
            :disabled="saving || hasSaved"
            @tap="saveBill"
          >
            {{ hasSaved ? '✓ 已保存至账单列表' : '确认保存账单' }}
          </button>
          <view
            v-if="hasSaved"
            class="sync-ledger-button"
            :class="{ synced: Boolean(syncedBookName) }"
            @tap="openSyncModal"
          >
            <AppIcon name="wallet" :color="syncedBookName ? '#168659' : '#d64580'" :size="28" />
            <text>{{ syncedBookName ? `已同步到「${syncedBookName}」 · 再同步其他账本` : '同步实际支出到记账簿' }}</text>
          </view>
          <view class="poster-button" @tap="generatePoster">
            <AppIcon name="image" color="#4b6884" :size="28" />
            <text>生成分享海报</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 分账结果回写记账簿弹窗 -->
    <view v-if="syncModalVisible" class="sync-modal-mask">
      <view class="sync-modal-backdrop" @tap="closeSyncModal"></view>
      <view class="sync-modal-sheet">
        <view class="sync-sheet-head">
          <view>
            <view class="sync-sheet-title-row">
              <AppIcon name="wallet" color="#ff6b9d" :size="32" />
              <text class="sync-sheet-title">同步实际支出到记账簿</text>
            </view>
            <text class="sync-sheet-sub">
              {{ syncSourceEntryIds.length ? '核对成员归属后写入实际承担，并可自动替换原垫付记录' : '将本次分账结果按成员实际承担写入所选账本' }}
            </text>
          </view>
          <text class="sync-sheet-close" @tap="closeSyncModal">✕</text>
        </view>

        <view class="sync-sheet-body-wrap">
          <scroll-view class="sync-sheet-scroll" scroll-y>
            <view class="sync-sheet-inner">
              <!-- 1. 选择目标账本 -->
              <text class="sync-section-label">选择要写入的记账本</text>
              <view v-if="syncLoading" class="sync-loading-hint">正在加载账本与成员…</view>
              <scroll-view v-else class="sync-book-scroll" scroll-x :show-scrollbar="false">
                <view class="sync-book-row">
                  <view
                    v-for="book in syncBooks"
                    :key="book.id"
                    class="sync-book-chip"
                    :class="{ active: String(syncBookId) === String(book.id) }"
                    @tap="selectSyncBook(book)"
                  >
                    <text class="sync-book-name">{{ book.name }}</text>
                    <text class="sync-book-badge">
                      {{ book.personal !== false ? '个人' : `共享·${book.memberCount || (book.members?.length || 2)}人` }}
                    </text>
                  </view>
                </view>
              </scroll-view>

              <!-- 2. 分账成员 -> 账本成员映射 -->
              <view class="sync-section-head">
                <text class="sync-section-label no-mb">分账成员对应到账本成员</text>
                <text class="sync-section-tip">外部人员选「不计入」</text>
              </view>
              <view class="sync-map-list">
                <view
                  v-for="share in syncPositiveShares"
                  :key="share.key"
                  class="sync-map-card"
                  :class="{ mapped: syncMemberMapping[share.key] != null }"
                >
                  <view class="sync-map-top">
                    <view class="sync-map-member">
                      <text class="sync-map-name">{{ share.name }}</text>
                      <text class="sync-map-amt">¥{{ Number(share.amount || 0).toFixed(2) }}</text>
                    </view>
                    <text class="sync-map-arrow">→</text>
                    <text class="sync-map-target" :class="{ muted: syncMemberMapping[share.key] == null }">
                      {{ mappedBookMemberLabel(syncMemberMapping[share.key]) }}
                    </text>
                  </view>
                  <view class="sync-target-chips">
                    <view
                      class="sync-target-chip"
                      :class="{ active: syncMemberMapping[share.key] == null }"
                      @tap="setShareMemberTarget(share.key, null)"
                    >不计入</view>
                    <view
                      v-for="m in activeSyncBookMembers"
                      :key="m.accountId"
                      class="sync-target-chip member"
                      :class="{ active: String(syncMemberMapping[share.key]) === String(m.accountId) }"
                      @tap="setShareMemberTarget(share.key, m.accountId)"
                    >
                      {{ isSyncCurrentUser(m.accountId) ? `${m.displayName}(我)` : m.displayName }}
                    </view>
                  </view>
                </view>
              </view>

              <view class="sync-preview-bar" :class="{ empty: !syncAggregatedPreview.length }">
                <text v-if="syncAggregatedPreview.length" class="sync-preview-text">
                  将写入 {{ syncAggregatedPreview.length }} 条支出：{{ syncPreviewText }}（共 ¥{{ syncPreviewTotal }}）
                </text>
                <text v-else class="sync-preview-text">请至少为一位分账成员选择对应的账本成员</text>
              </view>

              <!-- 3. 归类与描述 -->
              <text class="sync-section-label">账单分类与描述</text>
              <view class="sync-field-box">
                <text class="sync-field-label">事项标题</text>
                <input
                  v-model="syncForm.title"
                  maxlength="50"
                  class="sync-field-input"
                  placeholder="例如：12月水电燃分账、聚餐分账"
                />
              </view>

              <view class="sync-field-box">
                <view class="sync-cat-head" @tap="syncCatPickerOpen = !syncCatPickerOpen">
                  <view>
                    <text class="sync-field-label no-mb">支出分类</text>
                    <text class="sync-cat-selected">{{ syncCategoryBreadcrumb }}</text>
                  </view>
                  <text class="sync-cat-toggle">{{ syncCatPickerOpen ? '收起 ▲' : '更换分类 ›' }}</text>
                </view>
                <view v-if="syncCatPickerOpen" class="sync-cat-picker">
                  <view class="sync-parent-chips">
                    <view
                      v-for="grp in syncCategoryTree"
                      :key="grp.key"
                      class="sync-parent-chip"
                      :class="{ active: syncParentKey === grp.key }"
                      @tap="selectSyncGroup(grp)"
                    >
                      <text>{{ grp.name }}</text>
                    </view>
                  </view>
                  <view v-if="syncActiveGroup" class="sync-sub-chips">
                    <template v-if="syncActiveGroup.children?.length">
                      <view
                        v-for="sub in syncActiveGroup.children"
                        :key="sub.key"
                        class="sync-sub-chip"
                        :class="{ active: syncForm.categoryKey === sub.key }"
                        @tap="selectSyncCategory(sub)"
                      >{{ sub.name }}</view>
                    </template>
                    <view
                      v-else
                      class="sync-sub-chip"
                      :class="{ active: syncForm.categoryKey === syncActiveGroup.key }"
                      @tap="selectSyncCategory({ key: syncActiveGroup.key, name: syncActiveGroup.name, parentKey: syncActiveGroup.key })"
                    >{{ syncActiveGroup.name }}（直接记入）</view>
                  </view>
                </view>
              </view>

              <view class="sync-field-row">
                <view class="sync-field-box half">
                  <text class="sync-field-label">入账日期</text>
                  <picker mode="date" :value="syncForm.entryDate" @change="(e) => (syncForm.entryDate = e.detail.value)">
                    <view class="sync-date-val">{{ syncForm.entryDate }} ›</view>
                  </picker>
                </view>
                <view class="sync-field-box half">
                  <text class="sync-field-label">支付方式</text>
                  <picker
                    mode="selector"
                    :range="syncPaymentMethods"
                    :value="Math.max(0, syncPaymentMethods.indexOf(syncForm.paymentMethod))"
                    @change="(e) => (syncForm.paymentMethod = syncPaymentMethods[e.detail.value] || '微信支付')"
                  >
                    <view class="sync-date-val">{{ syncForm.paymentMethod }} ›</view>
                  </picker>
                </view>
              </view>

              <!-- 4. 替换原垫付记录开关（有来源记账记录时显示） -->
              <view v-if="syncSourceEntryIds.length" class="sync-replace-card">
                <view class="sync-replace-copy">
                  <text class="sync-replace-title">
                    替换原垫付记录（{{ syncSourceEntryIds.length }} 笔 · ¥{{ syncSourceTotal.toFixed(2) }}）
                  </text>
                  <text class="sync-replace-desc">
                    {{ syncBookMatchesSource
                      ? '开启后自动冲销原垫付流水，避免总支出与预算重复统计；原分账明细仍可点击查看'
                      : '当前已切换为其他账本，如需同时删除来源账本原垫付记录可手动开启' }}
                  </text>
                </view>
                <switch
                  :checked="syncForm.replaceSource"
                  color="#ff6b9d"
                  @change="(e) => (syncForm.replaceSource = e.detail.value)"
                />
              </view>
            </view>
          </scroll-view>
        </view>

        <view class="sync-sheet-footer">
          <button class="sync-btn secondary" @tap="closeSyncModal">暂不同步</button>
          <button
            class="sync-btn primary"
            :loading="syncSubmitting"
            :disabled="syncSubmitting || syncLoading || !syncAggregatedPreview.length"
            @tap="submitSyncToLedger"
          >确认同步到账本</button>
        </view>
      </view>
    </view>

    <SharePoster ref="sharePosterRef" :data="posterData" />
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import dayjs from "dayjs";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import SharePoster from "@/components/SharePoster/SharePoster.vue";
import api from "@/api/costSharingApi.js";
import { getFeeDefinitions, getFeeAmounts, getBillFees, getDayLabels } from "@/utils/formula.js";
import {
  aggregateSplitAllocations,
  buildCategoryTree,
  buildInitialSplitMemberMapping,
  buildSplitPrefill,
  buildSplitSyncTitle,
  consumePendingSplitTransfer,
  DEFAULT_EXPENSE_CATEGORIES,
  DEFAULT_EXPENSE_GROUPS,
  DEFAULT_PAYMENT_METHODS,
  inferSplitSyncCategory,
  loadLastSyncBookId,
  loadSplitSyncMemory,
  resolveActiveLedgerBook,
  resolveCategoryParentKey,
  saveSplitSyncMemory,
  summarizeFeeAllocations,
} from "@/utils/ledger.js";

const calculator = ref({});
const config = computed(() => calculator.value.config || { fees: [], members: [], rules: [], useStayDays: false });
const feeDefinitions = computed(() => getFeeDefinitions(config.value));
const dayLabels = computed(() => getDayLabels(config.value));

const getDaysInMonth = (year, month) => {
  const y = Number(year);
  const m = Number(month);
  if (!Number.isInteger(y) || !Number.isInteger(m) || m < 1 || m > 12) return 30;
  return new Date(y, m, 0).getDate();
};

const currentYear = dayjs().year();
const initialMonth = dayjs().month() + 1;
const yearOptions = Array.from({ length: Math.min(10, currentYear - 2020 + 1) }, (_, i) => `${currentYear - i}年`);
const monthOptions = Array.from({ length: 12 }, (_, i) => `${i + 1}月`);
const yearIndex = ref(0);
const monthIndex = ref(initialMonth - 1);
const ruleIndex = ref(0);

const form = ref({
  year: currentYear,
  month: initialMonth,
  totalDays: getDaysInMonth(currentYear, initialMonth),
  ownerDays: 0,
  fees: {},
});

const selectedMonthDays = computed(() => getDaysInMonth(form.value.year, form.value.month));
const syncTotalDaysForPeriod = () => {
  const days = getDaysInMonth(form.value.year, form.value.month);
  form.value.totalDays = days;
  const ownerDays = Number(form.value.ownerDays);
  if (Number.isFinite(ownerDays) && ownerDays > days) {
    form.value.ownerDays = days;
  }
};

const resultBill = ref(null);
const shares = computed(() => resultBill.value?.shares || []);
const calculating = ref(false);
const saving = ref(false);
const hasSaved = ref(false);
const previewRequest = ref(null);
const showResult = ref(false);
const errorMessage = ref("");
const sharePosterRef = ref(null);
const ledgerBanner = ref("");
const ledgerMappingHint = ref("");
const ledgerAllocations = ref([]);
const prefilledFeeKeys = ref({});
const linkedLedgerEntryIds = ref([]);
const syncSourceEntryIds = ref([]);
const syncSourceEntries = ref([]);
const syncSourceBookId = ref(null);
const syncedBookName = ref("");

// 分账结果回写记账簿状态
const syncModalVisible = ref(false);
const syncLoading = ref(false);
const syncSubmitting = ref(false);
const syncCatPickerOpen = ref(false);
const syncBooks = ref([]);
const syncBookId = ref(null);
const syncCurrentAccountId = ref(null);
const syncCategories = ref([]);
const syncGroups = ref([]);
const syncParentKey = ref("cat_other_expense");
const syncPaymentMethods = ref(["微信支付", "支付宝", "银行卡", "现金", "其他"]);
const syncMemberMapping = ref({});
const syncForm = ref({
  title: "",
  categoryKey: "other_expense",
  categoryName: "其他支出",
  entryDate: dayjs().format("YYYY-MM-DD"),
  paymentMethod: "微信支付",
  replaceSource: true,
});
const feeOptionNames = computed(() => feeDefinitions.value.map((f) => f.name || "未命名费用"));
const feeOptionIndex = (feeKey) => {
  const idx = feeDefinitions.value.findIndex((f) => f.key === feeKey);
  return idx >= 0 ? idx : 0;
};
const isPrefilledFee = (feeKey) => Boolean(prefilledFeeKeys.value[feeKey] && Number(form.value.fees?.[feeKey] || 0) > 0);
const refreshPrefilledMarkers = (feeMap) => {
  const next = {};
  Object.entries(feeMap || {}).forEach(([k, v]) => {
    if (Number(v || 0) > 0) next[k] = true;
  });
  prefilledFeeKeys.value = next;
};
const onAllocationFeeChange = (idx, event) => {
  const targetFee = feeDefinitions.value[Number(event?.detail?.value)];
  if (!targetFee || !ledgerAllocations.value[idx]) return;
  const nextAllocations = ledgerAllocations.value.map((item, i) => (
    i === idx
      ? { ...item, feeKey: targetFee.key, feeName: targetFee.name, matched: true }
      : item
  ));
  ledgerAllocations.value = nextAllocations;
  if (typeof summarizeFeeAllocations === "function") {
    const nextFees = summarizeFeeAllocations(nextAllocations, feeDefinitions.value);
    form.value.fees = { ...form.value.fees, ...nextFees };
    refreshPrefilledMarkers(nextFees);
  }
  ledgerMappingHint.value = "点击上方标签可调整账单归属，金额也可在下方输入框微调";
};

const ruleNames = computed(() => config.value.rules.map((rule) => rule.name));
const totalAmount = computed(() => Number(resultBill.value?.totalAmount || 0));
const enteredFeeTotal = computed(() =>
  feeDefinitions.value.reduce((sum, fee) => {
    const val = Number(form.value.fees?.[fee.key]);
    return sum + (Number.isFinite(val) && val > 0 ? val : 0);
  }, 0),
);
const sharePercent = (amount) => {
  if (!totalAmount.value) return "0.0";
  return ((Number(amount || 0) / totalAmount.value) * 100).toFixed(1);
};

watch(
  [() => form.value.year, () => form.value.month],
  () => {
    syncTotalDaysForPeriod();
  },
  { flush: "sync" },
);

let inputVersion = 0;
watch([form, ruleIndex], () => {
  inputVersion += 1;
  showResult.value = false;
  hasSaved.value = false;
  syncedBookName.value = "";
  previewRequest.value = null;
}, { deep: true, flush: "sync" });

const onYearChange = (event) => {
  yearIndex.value = Number(event.detail.value);
  form.value.year = currentYear - yearIndex.value;
};
const onMonthChange = (event) => {
  monthIndex.value = Number(event.detail.value);
  form.value.month = monthIndex.value + 1;
};
const onRuleChange = (event) => {
  ruleIndex.value = Number(event.detail.value);
};

const viewCompanions = () => uni.navigateTo({ url: `/subpackages/manage/companions/index?id=${calculator.value.id}` });

const viewBillList = () => {
  uni.navigateTo({
    url: `/subpackages/manage/billList/index?calculatorId=${calculator.value.id}&name=${encodeURIComponent(calculator.value.name || "")}`,
  });
};

const calculateBill = async () => {
  if (calculating.value || saving.value || !calculator.value.id) return;
  if (showResult.value && hasSaved.value) return;
  calculating.value = true;
  errorMessage.value = "";
  showResult.value = false;
  const ruleName = config.value.rules[ruleIndex.value]?.name;
  const version = inputVersion;
  try {
    const request = {
      calculatorId: calculator.value.id,
      year: form.value.year,
      month: form.value.month,
      fees: getFeeAmounts(config.value, form.value.fees),
      totalDays: config.value.useStayDays ? form.value.totalDays : null,
      days: config.value.useStayDays ? form.value.ownerDays : null,
      ruleName,
    };
    const results = await api.bill.preview({ ...request, config: config.value });
    if (version === inputVersion) {
      previewRequest.value = request;
      resultBill.value = {
        ...request,
        fees: feeDefinitions.value.map((fee) => ({ ...fee, amount: request.fees[fee.key] })),
        shares: results,
        totalAmount: Number(results.reduce((sum, share) => sum + share.amount, 0).toFixed(2)),
      };
      hasSaved.value = false;
      showResult.value = true;
    }
  } catch (error) {
    if (version === inputVersion) errorMessage.value = error.message || "计算失败，请重试";
  } finally {
    calculating.value = false;
  }
};

const saveBill = async () => {
  if (saving.value || hasSaved.value || !showResult.value || !previewRequest.value) return;
  saving.value = true;
  errorMessage.value = "";
  const version = inputVersion;
  try {
    const bill = await api.bill.save(previewRequest.value);
    if (linkedLedgerEntryIds.value.length && api.ledger?.linkBill) {
      const entryIds = [...linkedLedgerEntryIds.value];
      linkedLedgerEntryIds.value = [];
      api.ledger.linkBill({
        entryIds,
        billId: bill.id,
        calculatorId: calculator.value.id,
        calculatorName: calculator.value.name || "",
      }).catch((err) => console.error("关联记账簿失败", err));
    }
    if (version === inputVersion) {
      resultBill.value = bill;
      hasSaved.value = true;
      syncedBookName.value = "";
      // 若本次是从记账簿带着原垫付流水跳转而来，保存后直接弹出「同步实际支出到记账簿」确认卡
      if (syncSourceEntryIds.value.length && api.ledger?.books && api.ledger?.applySplitResult) {
        openSyncModal();
      }
    } else {
      uni.showToast({ title: "上一笔账单已保存，可在列表查看", icon: "none" });
    }
  } catch (error) {
    errorMessage.value = error.message || "保存失败，请重试";
  } finally {
    saving.value = false;
  }
};

const syncPositiveShares = computed(() =>
  (shares.value || []).filter((s) => Number(s?.amount || 0) > 0)
);

const activeSyncBook = computed(() =>
  syncBooks.value.find((b) => String(b.id) === String(syncBookId.value)) || syncBooks.value[0] || null
);

const activeSyncBookMembers = computed(() => {
  const book = activeSyncBook.value;
  if (!book) return [];
  if (Array.isArray(book.members) && book.members.length) {
    return book.members;
  }
  if (book.ownerId != null) {
    return [{ accountId: book.ownerId, displayName: book.ownerName || "我", role: "OWNER" }];
  }
  if (syncCurrentAccountId.value != null) {
    return [{ accountId: syncCurrentAccountId.value, displayName: "我", role: "OWNER" }];
  }
  return [];
});

const syncBookMatchesSource = computed(() =>
  syncSourceBookId.value != null && syncBookId.value != null && String(syncSourceBookId.value) === String(syncBookId.value)
);

const syncSourceTotal = computed(() =>
  (syncSourceEntries.value || []).reduce((sum, e) => sum + Number(e?.amount || 0), 0)
);

const syncCategoryTree = computed(() => {
  if (typeof buildCategoryTree !== "function") return [];
  const cats = syncCategories.value.length
    ? syncCategories.value
    : (typeof DEFAULT_EXPENSE_CATEGORIES !== "undefined" ? DEFAULT_EXPENSE_CATEGORIES : []);
  const groups = syncGroups.value.length
    ? syncGroups.value
    : (typeof DEFAULT_EXPENSE_GROUPS !== "undefined" ? DEFAULT_EXPENSE_GROUPS : []);
  return buildCategoryTree("EXPENSE", cats, groups);
});

const syncActiveGroup = computed(() => {
  const tree = syncCategoryTree.value;
  return tree.find((g) => g.key === syncParentKey.value) || tree[0] || null;
});

const syncCategoryBreadcrumb = computed(() => {
  const gName = syncActiveGroup.value?.name || "";
  const cName = syncForm.value.categoryName || "";
  if (gName && cName && gName !== cName) return `${gName} · ${cName}`;
  return cName || gName || "其他支出";
});

const syncAggregatedPreview = computed(() => {
  if (typeof aggregateSplitAllocations !== "function") return [];
  return aggregateSplitAllocations(syncPositiveShares.value, syncMemberMapping.value);
});

const syncPreviewText = computed(() =>
  syncAggregatedPreview.value
    .map((item) => {
      const m = activeSyncBookMembers.value.find((mb) => String(mb.accountId) === String(item.accountId));
      const label = m?.displayName || "成员";
      return `${label} ¥${Number(item.amount || 0).toFixed(2)}`;
    })
    .join("、")
);

const syncPreviewTotal = computed(() =>
  syncAggregatedPreview.value.reduce((sum, item) => sum + Number(item.amount || 0), 0).toFixed(2)
);

const isSyncCurrentUser = (accountId) =>
  syncCurrentAccountId.value != null && String(syncCurrentAccountId.value) === String(accountId);

const mappedBookMemberLabel = (accountId) => {
  if (accountId == null) return "不计入账本";
  const hit = activeSyncBookMembers.value.find((m) => String(m.accountId) === String(accountId));
  if (!hit) return "不计入账本";
  return isSyncCurrentUser(hit.accountId) ? `${hit.displayName}(我)` : hit.displayName;
};

const setShareMemberTarget = (shareKey, accountId) => {
  syncMemberMapping.value = {
    ...syncMemberMapping.value,
    [shareKey]: accountId,
  };
};

const selectSyncGroup = (group) => {
  if (!group) return;
  syncParentKey.value = group.key;
  const children = group.children || [];
  if (children.length) {
    if (!children.some((c) => c.key === syncForm.value.categoryKey)) {
      selectSyncCategory(children[0]);
    }
  } else {
    selectSyncCategory({ key: group.key, name: group.name, parentKey: group.key });
  }
};

const selectSyncCategory = (cat) => {
  if (!cat) return;
  syncForm.value.categoryKey = cat.key;
  syncForm.value.categoryName = cat.name;
  if (cat.parentKey) {
    syncParentKey.value = cat.parentKey;
  }
};

const applySyncContextForBook = async (book) => {
  if (!book) return;
  syncBookId.value = book.id;
  syncCatPickerOpen.value = false;

  let cats = typeof DEFAULT_EXPENSE_CATEGORIES !== "undefined" ? [...DEFAULT_EXPENSE_CATEGORIES] : [];
  let groups = typeof DEFAULT_EXPENSE_GROUPS !== "undefined" ? [...DEFAULT_EXPENSE_GROUPS] : [];
  try {
    const res = api.ledger?.categories ? await api.ledger.categories(book.id) : null;
    if (res?.expense?.length) cats = res.expense;
    if (res?.expenseGroups?.length) groups = res.expenseGroups;
    if (res?.paymentMethods?.length) syncPaymentMethods.value = res.paymentMethods;
  } catch (_) {}
  syncCategories.value = cats;
  syncGroups.value = groups;

  const memory = typeof loadSplitSyncMemory === "function"
    ? loadSplitSyncMemory(calculator.value?.id, book.id)
    : null;
  const activeFees = getBillFees(resultBill.value);

  syncMemberMapping.value = typeof buildInitialSplitMemberMapping === "function"
    ? buildInitialSplitMemberMapping({
        shares: syncPositiveShares.value,
        book,
        currentAccountId: syncCurrentAccountId.value,
        savedMapping: memory?.memberMapping || null,
      })
    : {};

  const inferredKey = typeof inferSplitSyncCategory === "function"
    ? inferSplitSyncCategory({
        sourceEntries: syncSourceEntries.value,
        fees: activeFees,
        calculatorName: calculator.value?.name || "",
        savedCategoryKey: memory?.categoryKey || "",
        availableCategories: cats,
      })
    : "other_expense";
  const matchedCat = cats.find((c) => c.key === inferredKey)
    || groups.find((g) => g.key === inferredKey)
    || cats[cats.length - 1];
  if (matchedCat) {
    syncForm.value.categoryKey = matchedCat.key;
    syncForm.value.categoryName = matchedCat.name;
    syncParentKey.value = typeof resolveCategoryParentKey === "function"
      ? resolveCategoryParentKey("EXPENSE", matchedCat.key, cats, groups)
      : "cat_other_expense";
  }

  // 若切换到了与原垫付不同的账本，默认关闭替换原垫付避免误删
  syncForm.value.replaceSource = syncSourceEntryIds.value.length > 0
    && (syncSourceBookId.value == null || String(syncSourceBookId.value) === String(book.id));
};

const selectSyncBook = async (book) => {
  if (!book || String(book.id) === String(syncBookId.value)) return;
  await applySyncContextForBook(book);
};

const openSyncModal = async () => {
  if (!hasSaved.value || !resultBill.value?.id) return;
  syncModalVisible.value = true;
  syncLoading.value = true;
  syncCatPickerOpen.value = false;

  const activeFees = getBillFees(resultBill.value);
  const srcDate = syncSourceEntries.value[0]?.entryDate;
  const fallbackDate = form.value.year === dayjs().year() && form.value.month === dayjs().month() + 1
    ? dayjs().format("YYYY-MM-DD")
    : `${form.value.year}-${String(form.value.month).padStart(2, "0")}-01`;
  syncForm.value.title = typeof buildSplitSyncTitle === "function"
    ? buildSplitSyncTitle({
        month: resultBill.value?.month || form.value.month,
        fees: activeFees,
        calculatorName: calculator.value?.name || "",
        sourceEntries: syncSourceEntries.value,
      })
    : `${form.value.month}月分账支出`;
  syncForm.value.entryDate = srcDate || fallbackDate;
  syncForm.value.paymentMethod = syncSourceEntries.value[0]?.paymentMethod
    || (typeof DEFAULT_PAYMENT_METHODS !== "undefined" ? DEFAULT_PAYMENT_METHODS[0] : "微信支付");

  try {
    const [booksList, me] = await Promise.all([
      api.ledger?.books ? api.ledger.books() : Promise.resolve([]),
      syncCurrentAccountId.value != null
        ? Promise.resolve({ id: syncCurrentAccountId.value })
        : (api.auth?.me ? api.auth.me().catch(() => null) : Promise.resolve(null)),
    ]);
    if (me?.id != null) syncCurrentAccountId.value = me.id;
    syncBooks.value = Array.isArray(booksList) ? booksList : [];

    const lastBookId = typeof loadLastSyncBookId === "function"
      ? loadLastSyncBookId(calculator.value?.id)
      : null;
    const preferredBookId = syncSourceBookId.value ?? lastBookId;
    const initialBook = typeof resolveActiveLedgerBook === "function"
      ? resolveActiveLedgerBook(syncBooks.value, preferredBookId)
      : syncBooks.value[0];
    if (initialBook) {
      await applySyncContextForBook(initialBook);
    }
  } catch (_) {
  } finally {
    syncLoading.value = false;
  }
};

const closeSyncModal = () => {
  syncModalVisible.value = false;
  syncCatPickerOpen.value = false;
};

const submitSyncToLedger = async () => {
  if (syncSubmitting.value || !activeSyncBook.value || !resultBill.value?.id) return;
  const allocations = syncAggregatedPreview.value;
  if (!allocations.length) {
    uni.showToast({ title: "请至少对应一位账本成员", icon: "none" });
    return;
  }
  const title = (syncForm.value.title || "").trim() || `${form.value.month}月分账支出`;
  const shouldReplace = Boolean(syncForm.value.replaceSource && syncSourceEntryIds.value.length);

  syncSubmitting.value = true;
  try {
    const res = await api.ledger.applySplitResult({
      bookId: activeSyncBook.value.id,
      billId: resultBill.value.id,
      calculatorId: calculator.value?.id || null,
      calculatorName: calculator.value?.name || "",
      title,
      categoryKey: syncForm.value.categoryKey,
      categoryName: syncForm.value.categoryName,
      entryDate: syncForm.value.entryDate,
      paymentMethod: syncForm.value.paymentMethod,
      billTotalAmount: Number(totalAmount.value.toFixed(2)),
      replaceSourceEntryIds: shouldReplace ? [...syncSourceEntryIds.value] : [],
      allocations,
    });
    if (typeof saveSplitSyncMemory === "function") {
      saveSplitSyncMemory(calculator.value?.id, activeSyncBook.value.id, {
        memberMapping: { ...syncMemberMapping.value },
        categoryKey: syncForm.value.categoryKey,
      });
    }
    if (shouldReplace) {
      syncSourceEntryIds.value = [];
      syncSourceEntries.value = [];
    }
    syncedBookName.value = res?.bookName || activeSyncBook.value.name || "记账本";
    syncModalVisible.value = false;
    const createdCount = res?.createdEntries?.length || allocations.length;
    const replacedHint = res?.replacedCount ? `，已替换原 ${res.replacedCount} 笔垫付` : "";
    uni.showToast({ title: `已写入 ${createdCount} 条支出${replacedHint}`, icon: "success", duration: 2400 });
  } catch (_) {
  } finally {
    syncSubmitting.value = false;
  }
};

const posterData = computed(() => ({
  month: resultBill.value?.month,
  fees: getBillFees(resultBill.value),
  shares: shares.value.map((share) => ({
    ...share,
    amount: share.amount.toFixed(2),
  })),
  totalAmount: totalAmount.value.toFixed(2),
}));

const generatePoster = () => {
  sharePosterRef.value.show();
};

const requestedId = ref("");
const fromLedger = ref(false);
const ledgerPrefillApplied = ref(false);
const refreshing = ref(false);
const applyLedgerTransfer = () => {
  if (!fromLedger.value || ledgerPrefillApplied.value || typeof consumePendingSplitTransfer !== "function") return;
  const payload = consumePendingSplitTransfer(requestedId.value);
  if (!payload) return;
  ledgerPrefillApplied.value = true;

  // 基于当前最新加载的计算器配置重新执行一次精准映射，确保费用项 key 与输入框 100% 对齐
  const resolved = (Array.isArray(payload.entries) && payload.entries.length && typeof buildSplitPrefill === "function")
    ? buildSplitPrefill(payload.entries, calculator.value)
    : payload;

  const targetYear = resolved.year || payload.year;
  if (targetYear) {
    const yIdx = currentYear - Number(targetYear);
    if (yIdx >= 0 && yIdx < yearOptions.length) {
      yearIndex.value = yIdx;
      form.value.year = Number(targetYear);
    }
  }
  const targetMonth = resolved.month || payload.month;
  if (targetMonth && targetMonth >= 1 && targetMonth <= 12) {
    monthIndex.value = Number(targetMonth) - 1;
    form.value.month = Number(targetMonth);
  }

  const nextFees = {};
  feeDefinitions.value.forEach((f) => {
    nextFees[f.key] = "";
  });
  const sourceFees = resolved.fees || payload.fees;
  if (sourceFees && typeof sourceFees === "object") {
    Object.entries(sourceFees).forEach(([k, v]) => {
      nextFees[k] = v == null ? "" : String(v);
    });
  }
  form.value.fees = nextFees;
  refreshPrefilledMarkers(nextFees);

  ledgerAllocations.value = Array.isArray(resolved.allocations) ? resolved.allocations : [];
  linkedLedgerEntryIds.value = Array.isArray(resolved.entryIds) && resolved.entryIds.length
    ? resolved.entryIds
    : (Array.isArray(payload.entryIds) ? payload.entryIds : []);
  syncSourceEntryIds.value = [...linkedLedgerEntryIds.value];
  syncSourceEntries.value = Array.isArray(resolved.entries) && resolved.entries.length
    ? resolved.entries
    : (Array.isArray(payload.entries) ? payload.entries : []);
  syncSourceBookId.value = resolved.sourceBookId ?? payload.sourceBookId ?? syncSourceEntries.value[0]?.bookId ?? null;
  ledgerBanner.value = resolved.summary || payload.summary || "已从记账簿自动带入金额";
  if (ledgerAllocations.value.length && feeDefinitions.value.length > 1) {
    ledgerMappingHint.value = resolved.unmatchedCount > 0
      ? "部分账单暂归入默认费用项，点击上方标签可切换归属输入框"
      : "已自动对应填入各费用输入框，点击上方标签可调整归属";
  } else {
    ledgerMappingHint.value = resolved.matchedDetails?.length
      ? `自动匹配：${resolved.matchedDetails.join("；")}（可手动微调）`
      : "";
  }
};
const refreshCalculator = async () => {
  if (!requestedId.value || refreshing.value) return;
  refreshing.value = true;
  try {
    calculator.value = await api.calculator.getById(requestedId.value);
    applyLedgerTransfer();
  } catch (error) {
    calculator.value = {};
    resultBill.value = null;
    showResult.value = false;
    errorMessage.value = error.message;
    console.error("加载计算器失败", error);
  } finally { refreshing.value = false; }
};
onLoad((options) => {
  requestedId.value = options?.id || "";
  fromLedger.value = options?.fromLedger === "1";
  refreshCalculator();
});
onShow(() => { refreshCalculator(); });
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  padding: 0 24rpx 80rpx;
  box-sizing: border-box;
  background: linear-gradient(135deg, #a8edea 0%, #fed6e3 50%, #ffecd2 100%);
}

.calculator-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16rpx;
  margin-bottom: 20rpx;
  padding: 16rpx 20rpx;
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.86);
  box-shadow: 0 6rpx 18rpx rgba(90, 124, 154, 0.07);
}
.access-pill {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 700;
  line-height: 1.25;
}
.access-pill.owner {
  background: #eaf6f5;
  color: #2f7a78;
}
.access-pill.shared {
  background: #fff0f6;
  color: #d64580;
}
.toolbar-actions {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.toolbar-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  height: 58rpx;
  padding: 0 20rpx;
  border-radius: 999rpx;
  background: #f3f7fb;
  color: #4b6884;
  font-size: 24rpx;
  font-weight: 600;
}
.toolbar-pill.bills-pill {
  background: #e8f5f4;
  color: #2f7a78;
  font-weight: 700;
}
.pill-arrow {
  font-size: 24rpx;
  line-height: 1;
}

.form-container {
  background: rgba(255, 255, 255, 0.94);
  border-radius: 30rpx;
  padding: 28rpx 26rpx 32rpx;
  box-shadow: 0 12rpx 32rpx rgba(90, 124, 154, 0.1);
}

.ledger-banner {
  margin-bottom: 20rpx;
  padding: 18rpx 20rpx;
  border-radius: 20rpx;
  background: linear-gradient(135deg, #fff3f8 0%, #f0f9ff 100%);
  border: 1rpx solid rgba(255, 154, 184, 0.42);
}
.ledger-banner-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.ledger-banner-title {
  font-size: 25rpx;
  font-weight: 700;
  color: #d64580;
}
.ledger-banner-sub {
  display: block;
  margin-top: 8rpx;
  font-size: 21rpx;
  color: #5a7c9a;
  line-height: 1.45;
}
.ledger-alloc-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
  margin-top: 12rpx;
}
.ledger-alloc-chip {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.92);
  border: 1.5rpx solid rgba(255, 107, 157, 0.35);
  font-size: 21rpx;
  line-height: 1.3;
}
.ledger-alloc-chip.fallback {
  border-color: #f59e0b;
  background: #fffbeb;
}
.alloc-src {
  color: #334e68;
  font-weight: 600;
}
.alloc-arrow {
  color: #9cb0c2;
  font-weight: 700;
}
.alloc-dst {
  color: #d64580;
  font-weight: 700;
}
.ledger-alloc-chip.fallback .alloc-dst {
  color: #b45309;
}
.alloc-caret {
  font-size: 18rpx;
  color: #d64580;
}
.fee-row.prefilled {
  border-color: rgba(255, 107, 157, 0.45);
  background: #fff9fc;
}
.fee-name-col {
  display: flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
}
.fee-prefill-tag {
  flex-shrink: 0;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: #fff0f6;
  color: #d64580;
  font-size: 19rpx;
  font-weight: 700;
}

.bill-steps-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8rpx;
  padding: 14rpx 20rpx;
  margin-bottom: 24rpx;
  border-radius: 20rpx;
  background: #f6f9fc;
}
.step-pill {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  font-size: 22rpx;
  font-weight: 600;
  color: #8ba0b4;
}
.step-pill.active {
  color: #334e68;
  font-weight: 700;
}
.step-dot {
  width: 32rpx;
  height: 32rpx;
  line-height: 32rpx;
  text-align: center;
  border-radius: 50%;
  background: #e2ebf2;
  color: #6b849c;
  font-size: 20rpx;
  font-weight: 800;
}
.step-pill.active .step-dot {
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
  color: #ffffff;
}
.step-sep {
  color: #c2d1de;
  font-size: 26rpx;
}

.section-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14rpx;
}
.section-label {
  font-size: 26rpx;
  font-weight: 800;
  color: #334e68;
}
.section-total {
  font-size: 23rpx;
  font-weight: 700;
  color: #d64580;
  background: #fff0f6;
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
}

.period-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14rpx;
  margin-bottom: 24rpx;
}
.picker-card {
  padding: 16rpx 20rpx;
  border-radius: 20rpx;
  background: #f7fafd;
  border: 1rpx solid #e4edf5;
}
.picker-caption {
  display: block;
  font-size: 21rpx;
  color: #7e96ac;
  margin-bottom: 6rpx;
}
.picker-val-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.picker-label {
  font-size: 30rpx;
  font-weight: 700;
  color: #243b53;
}
.picker-arrow {
  color: #8ba1af;
  font-size: 28rpx;
  line-height: 1;
}

.days-card {
  margin-bottom: 24rpx;
  padding: 20rpx;
  border-radius: 22rpx;
  background: #f2f9f8;
  border: 1rpx solid #d6ebe9;
}
.days-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-bottom: 14rpx;
}
.days-card-head-left {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.days-card-title {
  font-size: 24rpx;
  font-weight: 700;
  color: #2f7a78;
}
.days-auto-tag {
  font-size: 21rpx;
  font-weight: 600;
  color: #4f8583;
  background: rgba(255, 255, 255, 0.85);
  border: 1rpx solid #cde2e0;
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
}
.days-auto-tag.resettable {
  color: #d64580;
  background: #fff0f6;
  border-color: rgba(255, 107, 157, 0.35);
}
.days-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14rpx;
}
.day-label {
  display: block;
  font-size: 22rpx;
  color: #537b7a;
  font-weight: 600;
  margin-bottom: 8rpx;
}
.day-input-box {
  display: flex;
  align-items: center;
  height: 76rpx;
  padding: 0 18rpx;
  border-radius: 16rpx;
  background: #ffffff;
  border: 1rpx solid #cde2e0;
}
.day-input {
  flex: 1;
  min-width: 0;
  height: 76rpx;
  line-height: 76rpx;
  font-size: 30rpx;
  font-weight: 700;
  color: #243b53;
}
.day-unit {
  font-size: 23rpx;
  color: #7c9a99;
  margin-left: 6rpx;
}

.fee-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  margin-bottom: 24rpx;
}
.fee-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 14rpx 18rpx;
  border-radius: 22rpx;
  background: #f8fafc;
  border: 1rpx solid #e6eef5;
}
.fee-left {
  display: flex;
  align-items: center;
  gap: 14rpx;
  flex: 1;
  min-width: 0;
}
.fee-icon-badge {
  width: 60rpx;
  height: 60rpx;
  border-radius: 16rpx;
  background: #ffffff;
  border: 1rpx solid #e8f0f6;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.fee-logo {
  font-size: 30rpx;
  line-height: 1;
}
.fee-name {
  font-size: 28rpx;
  font-weight: 700;
  color: #334e68;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.fee-input-box {
  display: flex;
  align-items: center;
  width: 240rpx;
  height: 74rpx;
  padding: 0 18rpx;
  border-radius: 16rpx;
  background: #ffffff;
  border: 1rpx solid #dce7f0;
  flex-shrink: 0;
}
.currency-prefix {
  font-size: 28rpx;
  font-weight: 800;
  color: #ff6b9d;
  margin-right: 6rpx;
}
.fee-input {
  flex: 1;
  min-width: 0;
  height: 74rpx;
  line-height: 74rpx;
  font-size: 32rpx;
  font-weight: 800;
  color: #243b53;
  text-align: right;
}
.fee-placeholder {
  color: #b7c6d4;
  font-weight: 600;
}

.rule-section {
  margin-bottom: 24rpx;
}
.rule-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
}
.rule-chip {
  padding: 14rpx 24rpx;
  border-radius: 999rpx;
  background: #f3f7fb;
  border: 1.5rpx solid #e1eaf2;
  color: #55708a;
  font-size: 25rpx;
  font-weight: 600;
}
.rule-chip.active {
  background: #fff0f6;
  border-color: #ff6b9d;
  color: #d64580;
  font-weight: 700;
}

.button-group {
  display: flex;
  gap: 18rpx;
  margin-top: 12rpx;
}
.btn {
  flex: 1;
  height: 88rpx;
  line-height: 88rpx;
  border-radius: 999rpx;
  font-size: 30rpx;
  font-weight: 700;
  border: none;
  margin: 0;
  &::after {
    border: none;
  }
}
.btn-primary {
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
  color: #ffffff;
  box-shadow: 0 10rpx 24rpx rgba(255, 126, 179, 0.3);
}
.btn-primary[disabled] {
  opacity: 0.6;
  box-shadow: none;
}

.error {
  display: block;
  margin-top: 18rpx;
  padding: 16rpx 20rpx;
  border-radius: 16rpx;
  background: #fff1f2;
  color: #e11d48;
  font-size: 24rpx;
  font-weight: 600;
}

.result {
  margin-top: 32rpx;
  border-radius: 26rpx;
  overflow: hidden;
  background: #ffffff;
  border: 1.5rpx solid #ffd4e3;
  box-shadow: 0 12rpx 28rpx rgba(255, 107, 157, 0.12);
}
.result-top {
  padding: 24rpx 24rpx 22rpx;
  background: linear-gradient(135deg, #fff5f9 0%, #f2faff 100%);
  border-bottom: 1rpx dashed #f7bfd3;
}
.result-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-bottom: 16rpx;
}
.result-title-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.result-title {
  font-size: 30rpx;
  font-weight: 800;
  color: #243b53;
}
.save-badge {
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: #fef3c7;
  color: #b45309;
  font-size: 21rpx;
  font-weight: 700;
}
.save-badge.saved {
  background: #dcfce7;
  color: #15803d;
}
.result-total-block {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}
.result-total-label {
  font-size: 24rpx;
  color: #6b849c;
  font-weight: 600;
}
.result-total-val {
  font-size: 46rpx;
  font-weight: 900;
  color: #243b53;
  letter-spacing: -0.5rpx;
}

.share-cards {
  padding: 18rpx 22rpx 8rpx;
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}
.share-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
  padding: 18rpx 20rpx;
  border-radius: 18rpx;
  background: #f8fafc;
}
.share-left {
  display: flex;
  align-items: center;
  gap: 14rpx;
  min-width: 0;
}
.share-avatar {
  width: 60rpx;
  height: 60rpx;
  border-radius: 50%;
  background: linear-gradient(135deg, #ffe4ef 0%, #e4f4f8 100%);
  color: #334e68;
  font-size: 26rpx;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.share-info {
  min-width: 0;
}
.share-name {
  display: block;
  font-size: 28rpx;
  font-weight: 700;
  color: #243b53;
}
.share-pct {
  display: block;
  margin-top: 2rpx;
  font-size: 21rpx;
  color: #7e96ac;
}
.share-amount {
  font-size: 34rpx;
  font-weight: 900;
  color: #e64980;
  flex-shrink: 0;
}

.result-actions {
  padding: 18rpx 22rpx 24rpx;
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.poster-button {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  height: 80rpx;
  border-radius: 999rpx;
  background: #f3f7fb;
  border: 1rpx solid #dbe6f0;
  color: #4b6884;
  font-size: 27rpx;
  font-weight: 700;
}

.sync-ledger-button {
  height: 84rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #fff2f7 0%, #fff7fb 100%);
  border: 2rpx solid #ffc2d9;
  color: #d64580;
  font-size: 27rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  padding: 0 24rpx;
}
.sync-ledger-button.synced {
  background: #edfbf4;
  border-color: #a7e8c9;
  color: #168659;
}

.sync-modal-mask {
  position: fixed;
  inset: 0;
  z-index: 200;
  display: flex;
  align-items: flex-end;
}
.sync-modal-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.48);
}
.sync-modal-sheet {
  position: relative;
  z-index: 1;
  width: 100%;
  height: 82vh;
  background: #ffffff;
  border-radius: 34rpx 34rpx 0 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.sync-sheet-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  padding: 28rpx 30rpx 18rpx;
  border-bottom: 1rpx solid #eef2f6;
  flex-shrink: 0;
}
.sync-sheet-title-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.sync-sheet-title {
  font-size: 32rpx;
  font-weight: 800;
  color: #2c3e50;
}
.sync-sheet-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  color: #7a8da0;
  line-height: 1.45;
}
.sync-sheet-close {
  font-size: 32rpx;
  color: #829ab1;
  padding: 4rpx 10rpx;
}
.sync-sheet-body-wrap {
  position: relative;
  flex: 1;
  min-height: 0;
}
.sync-sheet-scroll {
  position: absolute;
  inset: 0;
}
.sync-sheet-inner {
  padding: 20rpx 28rpx 36rpx;
  box-sizing: border-box;
}
.sync-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12rpx;
}
.sync-section-label {
  display: block;
  font-size: 25rpx;
  font-weight: 800;
  color: #334e68;
  margin-bottom: 12rpx;
}
.sync-section-label.no-mb {
  margin-bottom: 0;
}
.sync-section-tip {
  font-size: 21rpx;
  color: #7c95aa;
}
.sync-loading-hint {
  padding: 20rpx 0;
  font-size: 24rpx;
  color: #7c95aa;
  text-align: center;
}
.sync-book-scroll {
  width: 100%;
  white-space: nowrap;
  margin-bottom: 24rpx;
}
.sync-book-row {
  display: inline-flex;
  gap: 12rpx;
  padding: 2rpx;
}
.sync-book-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 12rpx 20rpx;
  border-radius: 999rpx;
  background: #f4f7fb;
  border: 2rpx solid #e3ecf4;
  color: #334e68;
}
.sync-book-chip.active {
  background: #fff0f6;
  border-color: #ff6b9d;
  color: #d64580;
}
.sync-book-name {
  font-size: 25rpx;
  font-weight: 700;
}
.sync-book-badge {
  font-size: 19rpx;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: rgba(78, 133, 135, 0.12);
  color: #3a7577;
  font-weight: 600;
}
.sync-book-chip.active .sync-book-badge {
  background: rgba(255, 107, 157, 0.16);
  color: #d64580;
}
.sync-map-list {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
  margin-bottom: 16rpx;
}
.sync-map-card {
  padding: 16rpx 18rpx;
  border-radius: 20rpx;
  background: #f8fafc;
  border: 1.5rpx solid #e6eef5;
}
.sync-map-card.mapped {
  background: #fff9fb;
  border-color: #ffd5e4;
}
.sync-map-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
  margin-bottom: 12rpx;
}
.sync-map-member {
  display: flex;
  align-items: baseline;
  gap: 10rpx;
}
.sync-map-name {
  font-size: 27rpx;
  font-weight: 800;
  color: #2c3e50;
}
.sync-map-amt {
  font-size: 26rpx;
  font-weight: 800;
  color: #d64580;
}
.sync-map-arrow {
  font-size: 24rpx;
  color: #9fb3c8;
}
.sync-map-target {
  font-size: 23rpx;
  font-weight: 700;
  color: #2f7d76;
}
.sync-map-target.muted {
  color: #829ab1;
  font-weight: 500;
}
.sync-target-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.sync-target-chip {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: #ffffff;
  border: 1.5rpx solid #dce6f0;
  font-size: 23rpx;
  font-weight: 600;
  color: #5a7c9a;
}
.sync-target-chip.active {
  background: #64748b;
  border-color: #64748b;
  color: #ffffff;
}
.sync-target-chip.member.active {
  background: #4e8587;
  border-color: #4e8587;
  color: #ffffff;
}
.sync-preview-bar {
  padding: 14rpx 18rpx;
  border-radius: 16rpx;
  background: #eef9f6;
  border: 1rpx solid #c8ebe2;
  margin-bottom: 22rpx;
}
.sync-preview-bar.empty {
  background: #fff6e6;
  border-color: #fde3b4;
}
.sync-preview-text {
  font-size: 22rpx;
  font-weight: 600;
  color: #2c5f5d;
  line-height: 1.5;
}
.sync-preview-bar.empty .sync-preview-text {
  color: #b45309;
}
.sync-field-box {
  padding: 16rpx 18rpx;
  border-radius: 18rpx;
  background: #f7fafd;
  border: 1rpx solid #e6eef5;
  margin-bottom: 14rpx;
}
.sync-field-row {
  display: flex;
  gap: 14rpx;
}
.sync-field-box.half {
  flex: 1;
}
.sync-field-label {
  display: block;
  font-size: 21rpx;
  font-weight: 600;
  color: #7c95aa;
  margin-bottom: 8rpx;
}
.sync-field-label.no-mb {
  margin-bottom: 4rpx;
}
.sync-field-input {
  width: 100%;
  font-size: 27rpx;
  font-weight: 700;
  color: #2c3e50;
}
.sync-date-val {
  font-size: 26rpx;
  font-weight: 700;
  color: #2c3e50;
}
.sync-cat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.sync-cat-selected {
  font-size: 26rpx;
  font-weight: 700;
  color: #2c3e50;
}
.sync-cat-toggle {
  font-size: 23rpx;
  font-weight: 700;
  color: #d64580;
}
.sync-cat-picker {
  margin-top: 14rpx;
  padding-top: 14rpx;
  border-top: 1rpx dashed #dce7f0;
}
.sync-parent-chips,
.sync-sub-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.sync-parent-chips {
  margin-bottom: 12rpx;
}
.sync-parent-chip {
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: #eef4fa;
  color: #4b6884;
  font-size: 22rpx;
  font-weight: 600;
}
.sync-parent-chip.active {
  background: #5a7c9a;
  color: #ffffff;
}
.sync-sub-chip {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: #ffffff;
  border: 1.5rpx solid #dce7f0;
  color: #334e68;
  font-size: 23rpx;
  font-weight: 600;
}
.sync-sub-chip.active {
  background: #fff0f6;
  border-color: #ff6b9d;
  color: #d64580;
}
.sync-replace-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 18rpx;
  border-radius: 20rpx;
  background: #fff7fa;
  border: 1.5rpx solid #ffd8e6;
  margin-top: 6rpx;
}
.sync-replace-copy {
  flex: 1;
}
.sync-replace-title {
  display: block;
  font-size: 25rpx;
  font-weight: 700;
  color: #334e68;
}
.sync-replace-desc {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: #7c95aa;
  line-height: 1.45;
}
.sync-sheet-footer {
  display: flex;
  gap: 16rpx;
  padding: 18rpx 28rpx calc(26rpx + env(safe-area-inset-bottom));
  border-top: 1rpx solid #eef2f6;
  background: #ffffff;
  flex-shrink: 0;
}
.sync-btn {
  flex: 1;
  height: 84rpx;
  line-height: 84rpx;
  border-radius: 999rpx;
  font-size: 28rpx;
  font-weight: 700;
  border: none;
  margin: 0;
}
.sync-btn::after {
  border: none;
}
.sync-btn.secondary {
  flex: 0.7;
  background: #eef4f9;
  color: #5a7c9a;
}
.sync-btn.primary {
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
  color: #ffffff;
}
.sync-btn[disabled] {
  opacity: 0.5;
}
</style>
