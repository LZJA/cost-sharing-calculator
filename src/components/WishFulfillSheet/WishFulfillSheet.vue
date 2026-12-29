<template>
  <view v-if="visible && wish" class="wfs-mask" @touchmove.stop.prevent>
    <view class="wfs-backdrop" @tap="handleClose"></view>
    <view class="wfs-sheet">
      <view class="wfs-header">
        <text class="wfs-title">去圆梦 · {{ wish.title }}</text>
        <text class="wfs-close" @tap="handleClose">✕</text>
      </view>

      <scroll-view class="wfs-scroll" scroll-y>
        <view class="wfs-body">
          <!-- 心愿专款摘要 -->
          <view class="wfs-summary">
            <view class="wfs-sum-col">
              <text class="wfs-sum-label">心愿目标</text>
              <text class="wfs-sum-val">¥{{ formatMoney(wish.targetAmount || 0) }}</text>
            </view>
            <view class="wfs-sum-divider"></view>
            <view class="wfs-sum-col">
              <text class="wfs-sum-label">当前心愿专款</text>
              <text class="wfs-sum-val accent">¥{{ formatMoney(wishBalanceNum) }}</text>
            </view>
            <template v-if="Number(wish.wishSpentAmount || 0) > 0">
              <view class="wfs-sum-divider"></view>
              <view class="wfs-sum-col">
                <text class="wfs-sum-label">此前已花</text>
                <text class="wfs-sum-val">¥{{ formatMoney(wish.wishSpentAmount) }}</text>
              </view>
            </template>
          </view>

          <!-- 模式切换 -->
          <view class="wfs-mode-tabs">
            <view
              class="wfs-mode-tab"
              :class="{ active: form.mode === 'EXPENSE' }"
              @tap="form.mode = 'EXPENSE'"
            >消费圆梦</view>
            <view
              class="wfs-mode-tab"
              :class="{ active: form.mode === 'RELEASE_ONLY' }"
              @tap="form.mode = 'RELEASE_ONLY'"
            >仅标记已圆梦</view>
          </view>

          <!-- 模式 1：消费圆梦 -->
          <template v-if="form.mode === 'EXPENSE'">
            <view class="wfs-field">
              <view class="wfs-label-row">
                <text class="wfs-label">本次实际花费（元）</text>
                <text
                  v-if="wishBalanceNum > 0"
                  class="wfs-quick-pill"
                  @tap="form.actualAmount = wishBalanceNum.toFixed(2)"
                >填入全部专款</text>
              </view>
              <view class="wfs-amt-box">
                <text class="wfs-amt-prefix">¥</text>
                <input v-model="form.actualAmount" type="digit" :cursor-spacing="24" class="wfs-amt-input" placeholder="0.00" />
              </view>
              <text v-if="remainderHintText" class="wfs-hint" :class="{ warn: isOverflowWarn }">
                {{ remainderHintText }}
              </text>
            </view>

            <template v-if="actualAmountNum > 0">
              <!-- 同步记入账本支出开关 -->
              <view class="wfs-switch-card">
                <view class="wfs-switch-copy">
                  <text class="wfs-switch-title">同步记入账本支出</text>
                  <text class="wfs-switch-sub">开启后将在记账簿生成一笔关联此荷包与心愿的消费记录</text>
                </view>
                <AppSwitch
                  :checked="form.recordLedgerEntry"
                  color="#ff6b9d"
                  @change="(e) => (form.recordLedgerEntry = Boolean(e.detail.value))"
                />
              </view>

              <!-- 记账分类选择 -->
              <view v-if="form.recordLedgerEntry && expenseCategories.length" class="wfs-field">
                <text class="wfs-label">记账支出分类</text>
                <view class="wfs-chips">
                  <view
                    v-for="cat in expenseCategories"
                    :key="cat.key"
                    class="wfs-chip"
                    :class="{ active: form.categoryKey === cat.key }"
                    @tap="form.categoryKey = cat.key"
                  >
                    <text>{{ cat.name }}</text>
                  </view>
                </view>
              </view>

              <!-- 荷包分类（可选，默认带入心愿关联分类） -->
              <view v-if="walletCategories.length" class="wfs-field">
                <text class="wfs-label">归属荷包分类（可选）</text>
                <view class="wfs-chips">
                  <view
                    class="wfs-chip"
                    :class="{ active: form.walletCategoryId == null }"
                    @tap="form.walletCategoryId = null"
                  >不归类</view>
                  <view
                    v-for="c in walletCategories"
                    :key="c.id"
                    class="wfs-chip"
                    :class="{ active: String(form.walletCategoryId) === String(c.id) }"
                    @tap="form.walletCategoryId = c.id"
                  >
                    <text>{{ c.name }}</text>
                  </view>
                </view>
              </view>

              <view class="wfs-row-2">
                <view class="wfs-field half">
                  <text class="wfs-label">消费日期</text>
                  <picker mode="date" :value="form.txDate" @change="(e) => (form.txDate = e.detail.value)">
                    <view class="wfs-picker">{{ form.txDate }}</view>
                  </picker>
                </view>
                <view class="wfs-field half">
                  <text class="wfs-label">标题（可选）</text>
                  <input v-model="form.title" :cursor-spacing="24" class="wfs-input" :placeholder="`圆梦 · ${wish.title}`" />
                </view>
              </view>

              <view class="wfs-field">
                <text class="wfs-label">备注（可选）</text>
                <input v-model="form.note" :cursor-spacing="24" class="wfs-input" placeholder="记录圆梦时刻" />
              </view>
            </template>
          </template>

          <!-- 模式 2：仅标记已圆梦 -->
          <view v-else class="wfs-release-box">
            <text class="wfs-release-title">仅标记圆梦并释放未用专款</text>
            <text class="wfs-release-sub">
              不会新扣荷包余额，直接将「{{ wish.title }}」收入已点亮收藏；
              <template v-if="wishBalanceNum > 0">
                心愿内剩余的 ¥{{ formatMoney(wishBalanceNum) }} 专款将自动退回荷包自由余额，可用于其他心愿或日常支出。
              </template>
              <template v-else>
                该心愿专款已全部消费完毕，确认后立即归档收藏。
              </template>
            </text>
          </view>
        </view>
      </scroll-view>

      <view class="wfs-footer">
        <view class="wfs-btn-cancel" @tap="handleClose">取消</view>
        <view
          class="wfs-btn-confirm"
          :class="{ disabled: submitting }"
          @tap="handleSubmit"
        >{{ submitting ? "处理中…" : (form.mode === "RELEASE_ONLY" ? "确认收尾圆梦" : "确认圆梦") }}</view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import dayjs from "dayjs";
import api from "@/api/costSharingApi.js";
import AppSwitch from "@/components/AppSwitch/AppSwitch.vue";
import { DEFAULT_EXPENSE_CATEGORIES, formatMoney } from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  wish: { type: Object, default: null },
  walletCategories: { type: Array, default: () => [] },
  freeBalance: { type: Number, default: 0 },
  bookId: { type: [Number, String], default: null },
});

const emit = defineEmits(["close", "fulfilled"]);

const submitting = ref(false);
const expenseCategories = ref(DEFAULT_EXPENSE_CATEGORIES.slice(0, 12));

const form = ref({
  mode: "EXPENSE",
  actualAmount: "",
  recordLedgerEntry: true,
  categoryKey: "shopping",
  walletCategoryId: null,
  txDate: dayjs().format("YYYY-MM-DD"),
  title: "",
  note: "",
});

const wishBalanceNum = computed(() => {
  if (!props.wish) return 0;
  if (props.wish.wishBalance != null) return Math.max(0, Number(props.wish.wishBalance || 0));
  return Math.max(0, Number(props.wish.savedAmount || 0));
});

const actualAmountNum = computed(() => {
  const n = Number(form.value.actualAmount || 0);
  return Number.isFinite(n) && n > 0 ? n : 0;
});

const isOverflowWarn = computed(() => {
  if (form.value.mode !== "EXPENSE" || actualAmountNum.value <= 0) return false;
  return actualAmountNum.value > wishBalanceNum.value + Number(props.freeBalance || 0) + 0.0001;
});

const remainderHintText = computed(() => {
  if (form.value.mode !== "EXPENSE") return "";
  const amt = actualAmountNum.value;
  const wb = wishBalanceNum.value;
  const free = Number(props.freeBalance || 0);
  if (amt <= 0) {
    return wb > 0
      ? `金额为 0 时仅标记圆梦，心愿专款 ¥${formatMoney(wb)} 将全额退回荷包自由余额`
      : "金额为 0 时直接标记该心愿已圆梦收藏";
  }
  if (amt < wb - 0.0001) {
    return `花完后剩余 ¥${formatMoney(wb - amt)} 将自动退回荷包自由余额`;
  }
  if (amt <= wb + 0.0001) {
    return "刚好用完该心愿全部专款";
  }
  const extra = amt - wb;
  if (extra <= free + 0.0001) {
    return `超出专款的 ¥${formatMoney(extra)} 将自动从荷包自由余额（¥${formatMoney(free)}）补足`;
  }
  return `超出专款与自由余额合计（共 ¥${formatMoney(wb + free)}），提交时需确认是否从其他心愿挪用`;
});

const loadExpenseCategories = async () => {
  try {
    const res = await api.ledger.categories(props.bookId ?? null);
    const list = Array.isArray(res?.expense) && res.expense.length ? res.expense : DEFAULT_EXPENSE_CATEGORIES;
    expenseCategories.value = list.slice(0, 16);
  } catch (_) {
    expenseCategories.value = DEFAULT_EXPENSE_CATEGORIES.slice(0, 16);
  }
};

watch(
  () => [props.visible, props.wish?.id],
  async ([vis]) => {
    if (!vis || !props.wish) return;
    await loadExpenseCategories();
    const wb = wishBalanceNum.value;
    const titleLower = String(props.wish.title || "");
    let defaultCat = expenseCategories.value[0]?.key || "shopping";
    if (/旅|游|机票|酒店|海|自驾/.test(titleLower) && expenseCategories.value.some((c) => c.key === "travel")) {
      defaultCat = "travel";
    } else if (expenseCategories.value.some((c) => c.key === "shopping")) {
      defaultCat = "shopping";
    }
    form.value = {
      mode: wb > 0 ? "EXPENSE" : "RELEASE_ONLY",
      actualAmount: wb > 0 ? wb.toFixed(2) : "",
      recordLedgerEntry: true,
      categoryKey: defaultCat,
      walletCategoryId: props.wish.categoryId ?? null,
      txDate: dayjs().format("YYYY-MM-DD"),
      title: "",
      note: "",
    };
  }
);

const handleClose = () => {
  if (submitting.value) return;
  emit("close");
};

const doFulfill = async (allowBorrow = false) => {
  if (!props.wish?.id || !props.wish?.walletId) return;
  submitting.value = true;
  try {
    const isRelease = form.value.mode === "RELEASE_ONLY" || actualAmountNum.value <= 0;
    const payload = isRelease
      ? { mode: "RELEASE_ONLY" }
      : {
          mode: "EXPENSE",
          actualAmount: Number(actualAmountNum.value.toFixed(2)),
          recordLedgerEntry: Boolean(form.value.recordLedgerEntry),
          categoryKey: form.value.categoryKey || "other",
          walletCategoryId: form.value.walletCategoryId ?? null,
          clearWalletCategory: form.value.walletCategoryId == null,
          allowBorrowFromWishes: Boolean(allowBorrow),
          txDate: form.value.txDate || dayjs().format("YYYY-MM-DD"),
          title: (form.value.title || "").trim() || null,
          note: (form.value.note || "").trim() || null,
        };
    const updated = await api.ledger.fulfillWalletWish(props.wish.walletId, props.wish.id, payload);
    emit("close");
    emit("fulfilled", updated);
  } catch (_) {
  } finally {
    submitting.value = false;
  }
};

const handleSubmit = async () => {
  if (submitting.value || !props.wish) return;
  if (form.value.mode === "EXPENSE" && isOverflowWarn.value) {
    const shortfall = actualAmountNum.value - (wishBalanceNum.value + Number(props.freeBalance || 0));
    uni.showModal({
      title: "超出专款与自由余额",
      content: `本次圆梦花费还差 ¥${formatMoney(shortfall)}，是否从该荷包其他进行中心愿临时挪用补足？（被挪用心愿进度会相应回退）`,
      confirmText: "确认挪用并圆梦",
      confirmColor: "#d97706",
      success: (res) => {
        if (res.confirm) doFulfill(true);
      },
    });
    return;
  }
  await doFulfill(false);
};
</script>

<style lang="scss" scoped>
.wfs-mask {
  position: fixed;
  inset: 0;
  z-index: 1250;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.wfs-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.56);
}
.wfs-sheet {
  position: relative;
  z-index: 1;
  background: var(--theme-card-solid, #ffffff);
  border-top: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 32rpx 32rpx 0 0;
  max-height: 86vh;
  display: flex;
  flex-direction: column;
  padding-bottom: env(safe-area-inset-bottom);
}
.wfs-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 26rpx 30rpx 18rpx;
  border-bottom: 1rpx solid var(--theme-divider, #eef2f6);
}
.wfs-title {
  font-size: 31rpx;
  font-weight: 800;
  color: var(--theme-text-main, #334e68);
}
.wfs-close {
  font-size: 32rpx;
  color: var(--theme-text-muted, #829ab1);
  padding: 6rpx 10rpx;
}
.wfs-scroll {
  flex: 1;
  min-height: 0;
  max-height: 68vh;
}
.wfs-body {
  padding: 22rpx 28rpx 26rpx;
  display: flex;
  flex-direction: column;
  gap: 18rpx;
}
.wfs-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18rpx 22rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 1rpx solid var(--theme-divider, #e2e8f0);
}
.wfs-sum-col {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4rpx;
}
.wfs-sum-divider {
  width: 1rpx;
  height: 40rpx;
  background: var(--theme-divider, #cbd5e1);
}
.wfs-sum-label {
  font-size: 21rpx;
  color: var(--theme-text-muted, #64748b);
}
.wfs-sum-val {
  font-size: 28rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  font-variant-numeric: tabular-nums;
}
.wfs-sum-val.accent {
  color: var(--theme-accent-solid, #d64580);
}
.wfs-mode-tabs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8rpx;
  padding: 6rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
}
.wfs-mode-tab {
  padding: 14rpx 0;
  border-radius: 999rpx;
  text-align: center;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.wfs-mode-tab.active {
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  color: var(--theme-accent-text, #ffffff);
}
.wfs-field {
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}
.wfs-field.half {
  flex: 1;
  min-width: 0;
}
.wfs-row-2 {
  display: flex;
  gap: 14rpx;
}
.wfs-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.wfs-label {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #4b6884);
}
.wfs-quick-pill {
  font-size: 21rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #d64580);
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, rgba(214, 69, 128, 0.1));
}
.wfs-amt-box {
  display: flex;
  align-items: center;
  gap: 8rpx;
  padding: 16rpx 20rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 1rpx solid var(--theme-input-border, #e2e8f0);
}
.wfs-amt-prefix {
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #d64580);
}
.wfs-amt-input {
  flex: 1;
  font-size: 36rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.wfs-hint {
  font-size: 21rpx;
  color: var(--theme-inc-color, #16a34a);
  line-height: 1.45;
}
.wfs-hint.warn {
  color: #d97706;
}
.wfs-switch-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 16rpx 20rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 1rpx solid var(--theme-divider, #e2e8f0);
}
.wfs-switch-copy {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.wfs-switch-title {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.wfs-switch-sub {
  font-size: 21rpx;
  color: var(--theme-text-muted, #64748b);
  line-height: 1.4;
}
.wfs-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.wfs-chip {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  border: 1rpx solid var(--theme-input-border, transparent);
  font-size: 23rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #4b6884);
}
.wfs-chip.active {
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  color: var(--theme-accent-text, #ffffff);
  border-color: transparent;
}
.wfs-input,
.wfs-picker {
  height: 76rpx;
  line-height: 76rpx;
  padding: 0 20rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 1rpx solid var(--theme-input-border, #e2e8f0);
  font-size: 25rpx;
  color: var(--theme-text-main, #2f4860);
  box-sizing: border-box;
}
.wfs-release-box {
  padding: 22rpx 24rpx;
  border-radius: 20rpx;
  background: rgba(245, 158, 11, 0.1);
  border: 1rpx solid rgba(245, 158, 11, 0.3);
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}
.wfs-release-title {
  font-size: 26rpx;
  font-weight: 800;
  color: #b45309;
}
.wfs-release-sub {
  font-size: 23rpx;
  color: var(--theme-text-sub, #4b6884);
  line-height: 1.55;
}
.wfs-footer {
  display: flex;
  gap: 16rpx;
  padding: 18rpx 28rpx 22rpx;
  border-top: 1rpx solid var(--theme-divider, #eef2f6);
}
.wfs-btn-cancel {
  flex: 0.9;
  height: 82rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 27rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}
.wfs-btn-confirm {
  flex: 1.6;
  height: 82rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 27rpx;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
}
.wfs-btn-confirm.disabled {
  opacity: 0.55;
}
</style>
