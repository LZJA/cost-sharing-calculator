<template>
  <view v-if="visible" class="modal-mask">
    <view class="modal-backdrop" @tap="$emit('close')"></view>
    <view class="modal-sheet tall-sheet">
      <view class="sheet-header">
        <view>
          <view class="sheet-title-row">
            <AppIcon name="calculator" color="#ff6b9d" :size="34" />
            <text class="sheet-title">月度结算</text>
          </view>
          <text class="sheet-sub">{{ year }}年{{ month }}月 · {{ book?.name || "共享账本" }}</text>
        </view>
        <text class="sheet-close" @tap="$emit('close')">✕</text>
      </view>

      <view class="settle-mode-tabs">
        <view class="settle-mode-tab" :class="{ active: settlementTab === 'aa' }" @tap="settlementTab = 'aa'">
          {{ aaSettlement?.hasSplitShares ? "按实际承担结算" : "极简 AA 清算" }}
        </view>
        <view class="settle-mode-tab" :class="{ active: settlementTab === 'calculator' }" @tap="settlementTab = 'calculator'">
          按计算器分账
        </view>
      </view>

      <view class="sheet-body-wrap">
        <scroll-view class="sheet-body-scroll" scroll-y>
          <view class="sheet-body-inner">
            <!-- Tab 1: 极简 AA 清算 -->
            <template v-if="settlementTab === 'aa'">
              <view v-if="aaSettlement" class="aa-summary-card">
                <view class="aa-kpi-row">
                  <view class="aa-kpi">
                    <text class="aa-kpi-label">本月总支出</text>
                    <text class="aa-kpi-val">¥{{ formatMoney(aaSettlement.totalExpense) }}</text>
                  </view>
                  <view class="aa-kpi">
                    <text class="aa-kpi-label">{{ aaSettlement.hasSplitShares ? "需转账合计" : "人均应付" }}</text>
                    <text class="aa-kpi-val accent">¥{{ formatMoney(aaSettlement.hasSplitShares ? transferTotal : aaSettlement.perPersonAmount) }}</text>
                  </view>
                </view>
                <text v-if="aaSettlement.hasSplitShares" class="aa-member-sub">按已分账的实际份额算差额，未分账支出暂由垫付人承担。</text>
                <view v-if="aaSettlement.settled" class="aa-settled-badge">
                  <AppIcon name="check-circle" color="#16a34a" :size="24" />
                  <text>已结清 · {{ aaSettlement.settledByName || "成员" }}于 {{ aaSettlement.settledAt || "本月" }}确认</text>
                </view>
              </view>

              <text class="section-label">成员垫付明细</text>
              <view v-if="aaSettlement?.memberBalances?.length" class="aa-list">
                <view v-for="m in aaSettlement.memberBalances" :key="m.accountId" class="aa-member-row">
                  <view class="aa-member-left">
                    <text class="aa-member-name">{{ m.displayName }}</text>
                    <text class="aa-member-sub">已垫付 ¥{{ formatMoney(m.paid) }} · 应付 ¥{{ formatMoney(m.shouldPay) }}</text>
                  </view>
                  <text class="aa-member-net" :class="Number(m.netBalance) >= 0 ? 'pos' : 'neg'">
                    {{ Number(m.netBalance) >= 0 ? `应收 +¥${formatMoney(m.netBalance)}` : `应付 ¥${formatMoney(Math.abs(m.netBalance))}` }}
                  </text>
                </view>
              </view>

              <text class="section-label">极简转账方案（最少转账次数）</text>
              <view v-if="!aaSettlement?.transfers?.length" class="aa-balanced-tip">
                <AppIcon name="check-circle" color="#16a34a" :size="30" />
                <text>收支已平衡，本月无需转账</text>
              </view>
              <view v-else class="aa-transfer-list">
                <view v-for="(tr, idx) in aaSettlement.transfers" :key="idx" class="aa-transfer-card">
                  <view class="aa-transfer-names">
                    <text class="aa-from">{{ tr.fromName }}</text>
                    <AppIcon name="arrow-right" color="#ff6b9d" :size="24" />
                    <text class="aa-to">{{ tr.toName }}</text>
                  </view>
                  <text class="aa-transfer-amt">¥{{ formatMoney(tr.amount) }}</text>
                </view>
              </view>
            </template>

            <!-- Tab 2: 按计算器分账 -->
            <template v-else>
              <text class="section-label">结算范围</text>
              <view class="settle-scope-tabs">
                <view
                  class="settle-scope-tab"
                  :class="{ active: settlementOnlyUnlinked }"
                  @tap="settlementOnlyUnlinked = true"
                >
                  <text class="scope-title">仅未分账支出</text>
                  <text class="scope-sub">{{ previewUnlinked.unlinkedCount }}笔 · ¥{{ formatMoney(previewUnlinked.totalAmount) }}</text>
                </view>
                <view
                  class="settle-scope-tab"
                  :class="{ active: !settlementOnlyUnlinked }"
                  @tap="settlementOnlyUnlinked = false"
                >
                  <text class="scope-title">本月全部支出</text>
                  <text class="scope-sub">{{ previewAll.totalExpenseCount }}笔 · ¥{{ formatMoney(previewAll.totalAmount) }}</text>
                </view>
              </view>
              <view class="settle-pick-entries-row" @tap="$emit('enter-select')">
                <view class="settle-pick-left">
                  <AppIcon name="list" color="#4e8587" :size="26" />
                  <text class="settle-pick-text">只分其中几笔？返回列表手动勾选明细</text>
                </view>
                <text class="settle-pick-go">去勾选 ›</text>
              </view>

              <text class="section-label">目标分账计算器</text>
              <view v-if="!sortedCalculators.length" class="empty-calc-tip">
                <text>还没有可用的分账计算器，可以先去新建一个</text>
              </view>
              <view
                v-for="calc in sortedCalculators"
                :key="calc.id"
                class="calc-option"
                :class="{ 'is-picked': String(settlementCalcId) === String(calc.id) }"
                @tap="settlementCalcId = calc.id"
              >
                <text class="calc-avatar">{{ calc.avatar || "📒" }}</text>
                <view class="calc-info">
                  <view class="book-opt-top">
                    <text class="calc-name">{{ calc.name }}</text>
                    <text v-if="isDefaultCalculator(calc.id)" class="default-calc-badge">账本默认</text>
                  </view>
                  <text class="calc-desc">{{ calc.description || "自动填入金额并试算成员分摊" }}</text>
                </view>
                <text class="calc-go">{{ String(settlementCalcId) === String(calc.id) ? "✓" : "选择" }}</text>
              </view>

              <view class="calc-option ai-create" @tap="$emit('create-ai')">
                <view class="calc-icon-circle ai">
                  <AppIcon name="sparkles" color="#ff6b9d" :size="36" />
                </view>
                <view class="calc-info">
                  <text class="calc-name">口述快捷新建分账计算器</text>
                  <text class="calc-desc">说一句话快速填入人员与分摊比例</text>
                </view>
                <text class="calc-go">新建 ›</text>
              </view>
            </template>
          </view>
        </scroll-view>
      </view>

      <view v-if="settlementTab === 'aa'" class="sheet-footer">
        <button class="sheet-btn secondary" :disabled="!aaSettlement" @tap="$emit('export-poster')">
          生成对账长图
        </button>
        <button
          class="sheet-btn primary"
          :loading="markingSettlement"
          :disabled="!aaSettlement || markingSettlement"
          @tap="toggleMarkAaSettled"
        >
          {{ aaSettlement?.settled ? "撤销结清状态" : "标记本月已结清" }}
        </button>
      </view>
      <view v-else class="sheet-footer">
        <button class="sheet-btn secondary" @tap="$emit('close')">取消</button>
        <button
          class="sheet-btn primary"
          :disabled="!activeSettlement.entries.length || !settlementCalcId"
          @tap="confirmSplit"
        >
          带入 ¥{{ formatMoney(activeSettlement.totalAmount) }} 去分账 →
        </button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { formatMoney, selectMonthlySettlementEntries, sortCalculatorsForBook } from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  book: { type: Object, default: null },
  year: { type: Number, required: true },
  month: { type: Number, required: true },
  aaSettlement: { type: Object, default: null },
  monthEntries: { type: Array, default: () => [] },
  calculators: { type: Array, default: () => [] },
});

const transferTotal = computed(() =>
  (props.aaSettlement?.transfers || []).reduce((sum, transfer) => sum + Number(transfer.amount), 0)
);

const emit = defineEmits(["close", "updated-aa", "export-poster", "enter-select", "confirm-split", "create-ai"]);

const settlementTab = ref("aa");
const markingSettlement = ref(false);
const settlementOnlyUnlinked = ref(true);
const settlementCalcId = ref(null);

const sortedCalculators = computed(() =>
  sortCalculatorsForBook(props.calculators, props.book?.defaultCalculatorId)
);

const isDefaultCalculator = (calcId) =>
  props.book?.defaultCalculatorId != null && String(props.book.defaultCalculatorId) === String(calcId);

const previewUnlinked = computed(() => selectMonthlySettlementEntries(props.monthEntries, true));
const previewAll = computed(() => selectMonthlySettlementEntries(props.monthEntries, false));
const activeSettlement = computed(() =>
  settlementOnlyUnlinked.value ? previewUnlinked.value : previewAll.value
);

watch(
  () => props.visible,
  (val) => {
    if (!val) return;
    settlementTab.value = "aa";
    settlementOnlyUnlinked.value = previewUnlinked.value.unlinkedCount > 0;
    const defaultId = props.book?.defaultCalculatorId;
    const matchedDefault = defaultId != null
      ? (props.calculators || []).find((c) => String(c.id) === String(defaultId))
      : null;
    settlementCalcId.value = matchedDefault?.id || sortedCalculators.value[0]?.id || null;
  },
  { immediate: true }
);

const toggleMarkAaSettled = async () => {
  if (!props.aaSettlement || !props.book || markingSettlement.value) return;
  markingSettlement.value = true;
  try {
    const nextSettled = !props.aaSettlement.settled;
    const updated = await api.ledger.markSettlement({
      bookId: props.book.id,
      year: props.year,
      month: props.month,
      settled: nextSettled,
    });
    emit("updated-aa", updated);
    uni.showToast({ title: nextSettled ? "已标记本月结清" : "已恢复为待结清", icon: "success" });
  } catch (_) {
  } finally {
    markingSettlement.value = false;
  }
};

const confirmSplit = () => {
  const targetCalc = (props.calculators || []).find((c) => String(c.id) === String(settlementCalcId.value));
  if (!targetCalc || !activeSettlement.value.entries.length) return;
  emit("confirm-split", { calc: targetCalc, entries: activeSettlement.value.entries });
};
</script>

<style lang="scss" scoped>
@import "./sheet-base.scss";

.settle-mode-tabs {
  display: flex;
  margin: 0 28rpx 14rpx;
  padding: 6rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  flex-shrink: 0;
}
.settle-mode-tab {
  flex: 1;
  text-align: center;
  padding: 12rpx 0;
  border-radius: 14rpx;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.settle-mode-tab.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-accent-solid, #ff6b9d);
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.12);
}
.aa-summary-card {
  padding: 20rpx 22rpx;
  border-radius: 22rpx;
  background: var(--theme-pill-bg, linear-gradient(135deg, #fff5f9 0%, #f3f9fc 100%));
  border: 1rpx solid var(--theme-divider, #f4dce6);
  margin-bottom: 20rpx;
}
.aa-kpi-row {
  display: flex;
  justify-content: space-between;
  gap: 16rpx;
}
.aa-kpi {
  flex: 1;
}
.aa-kpi-label {
  display: block;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a8da0);
}
.aa-kpi-val {
  display: block;
  margin-top: 6rpx;
  font-size: 36rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2c3e50);
}
.aa-kpi-val.accent {
  color: var(--theme-accent-solid, #ff6b9d);
}
.aa-settled-badge {
  margin-top: 14rpx;
  padding: 10rpx 14rpx;
  border-radius: 14rpx;
  background: rgba(16, 185, 129, 0.14);
  color: var(--theme-inc-color, #15803d);
  font-size: 22rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.aa-list {
  background: var(--theme-surface-soft, #f8fbfd);
  border-radius: 20rpx;
  padding: 8rpx 18rpx;
  margin-bottom: 20rpx;
}
.aa-member-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16rpx 0;
  border-bottom: 1rpx solid var(--theme-divider, #edf2f7);
}
.aa-member-row:last-child {
  border-bottom: none;
}
.aa-member-left {
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.aa-member-name {
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2c3e50);
}
.aa-member-sub {
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a8da0);
}
.aa-member-net {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #334e68);
}
.aa-member-net.pos {
  color: var(--theme-inc-color, #16a34a);
}
.aa-member-net.neg {
  color: #ef4444;
}
.aa-balanced-tip {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  padding: 28rpx 20rpx;
  border-radius: 20rpx;
  background: rgba(16, 185, 129, 0.14);
  color: var(--theme-inc-color, #15803d);
  font-size: 26rpx;
  font-weight: 700;
}
.aa-transfer-list {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}
.aa-transfer-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20rpx 22rpx;
  border-radius: 20rpx;
  background: var(--theme-badge-bg, #fff2f7);
  border: 1rpx solid var(--theme-divider, #ffd1e2);
}
.aa-transfer-names {
  display: flex;
  align-items: center;
  gap: 10rpx;
  font-size: 27rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2c3e50);
}
.aa-transfer-amt {
  font-size: 30rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #d64580);
}
.settle-scope-tabs {
  display: flex;
  gap: 14rpx;
  margin-bottom: 22rpx;
}
.settle-scope-tab {
  flex: 1;
  padding: 18rpx 16rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f8fb);
  border: 2rpx solid var(--theme-input-border, #e4edf5);
}
.settle-scope-tab.active {
  background: var(--theme-badge-bg, #fff2f7);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.scope-title {
  display: block;
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
}
.scope-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.settle-pick-entries-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-top: -6rpx;
  margin-bottom: 22rpx;
  padding: 16rpx 20rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f2f8f8);
  border: 1rpx solid var(--theme-divider, #d4e8e7);
}
.settle-pick-left {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex: 1;
  min-width: 0;
}
.settle-pick-text {
  font-size: 23rpx;
  color: var(--theme-text-sub, #3f6f73);
  font-weight: 600;
}
.settle-pick-go {
  font-size: 23rpx;
  color: var(--theme-accent-solid, #3a7577);
  font-weight: 700;
  flex-shrink: 0;
}
</style>
