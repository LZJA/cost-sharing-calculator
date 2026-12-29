<template>
  <view v-if="visible && hasTarget" class="wds-mask" @touchmove.stop.prevent>
    <view class="wds-backdrop" @tap="handleClose"></view>
    <view class="wds-sheet">
      <view class="wds-header">
        <text class="wds-title">
          {{ isWishMode ? `为「${wish.title}」攒一笔` : `存入「${wallet?.name || "攒钱荷包"}」` }}
        </text>
        <text class="wds-close" @tap="handleClose">✕</text>
      </view>

      <scroll-view class="wds-scroll" scroll-y>
        <view class="wds-body">
          <!-- 心愿模式顶部摘要 -->
          <view v-if="isWishMode" class="wds-summary">
            <text class="wds-wallet">所属荷包：{{ wish.walletName || "攒钱荷包" }}</text>
            <text class="wds-remain">距点亮还差 ¥{{ formatMoney(wish.remainingAmount || 0) }}</text>
          </view>

          <view class="wds-source-tabs">
            <view
              class="wds-source-tab"
              :class="{ active: form.sourceType === 'MONTHLY_SURPLUS' }"
              @tap="switchDepositSource('MONTHLY_SURPLUS')"
            >从某月结余转入</view>
            <view
              class="wds-source-tab"
              :class="{ active: form.sourceType === 'DIRECT' }"
              @tap="switchDepositSource('DIRECT')"
            >直接存入</view>
          </view>

          <!-- 本人结余限额透明面板（与荷包详情页一致） -->
          <view v-if="form.sourceType === 'MONTHLY_SURPLUS'" class="wds-surplus-box">
            <view class="wds-surplus-head">
              <text class="wds-surplus-title">结余所属月份</text>
              <view class="wds-month-nav">
                <view class="wds-m-arrow" @tap="shiftSurplusMonth(-1)">‹</view>
                <picker mode="date" fields="month" :value="surplusPickerValue" @change="onSurplusMonthPick">
                  <text class="wds-m-pill">{{ form.sourceYear }}年{{ form.sourceMonth }}月 ▾</text>
                </picker>
                <view class="wds-m-arrow" @tap="shiftSurplusMonth(1)">›</view>
              </view>
            </view>

            <view v-if="surplusLoading" class="wds-surplus-sub">正在计算本人当月剩余可转结余…</view>
            <template v-else-if="surplusInfo">
              <view class="wds-surplus-main">
                <view>
                  <text class="wds-surplus-sub">本人该月剩余可转结余</text>
                  <text class="wds-surplus-val" :class="{ zero: Number(surplusInfo.availableSurplus || 0) <= 0 }">
                    ¥{{ formatMoney(surplusInfo.availableSurplus || 0) }}
                  </text>
                </view>
                <view
                  v-if="Number(surplusInfo.availableSurplus || 0) > 0"
                  class="wds-fill-btn"
                  @tap="fillSurplusAmount"
                >{{ isWishMode ? "一键填入" : "全部转入" }}</view>
              </view>
              <text v-if="surplusInfo.myIncome != null" class="wds-surplus-detail">
                本人收入 ¥{{ formatMoney(surplusInfo.myIncome) }} − 日常支出 ¥{{ formatMoney(surplusInfo.myNonWalletExpense) }} − 已转入各荷包 ¥{{ formatMoney(surplusInfo.alreadyTransferred) }}
              </text>
              <text v-if="Number(surplusInfo.availableSurplus || 0) <= 0" class="wds-surplus-zero">
                该月本人无剩余可转结余（可切换其他月份，或切上方「直接存入」）
              </text>
            </template>
          </view>
          <view v-else class="wds-direct-tip">
            <text>直接存入不受当月记账收入/结余限制，也不会计入账本日常支出。</text>
          </view>

          <view class="wds-field">
            <view class="wds-label-row">
              <text class="wds-label">存入金额（元）</text>
              <text
                v-if="activeWishRemaining > 0"
                class="wds-quick-pill"
                @tap="fillRemainingAmount"
              >补满点亮</text>
            </view>
            <view class="wds-amt-box">
              <text class="wds-amt-prefix">¥</text>
              <input v-model="form.amount" type="digit" :cursor-spacing="24" class="wds-amt-input" placeholder="0.00" />
            </view>
            <text v-if="overLimitText" class="wds-error">{{ overLimitText }}</text>
            <text v-else-if="wishOverflowTip" class="wds-sub-tip">{{ wishOverflowTip }}</text>
          </view>

          <!-- 荷包模式：日期 + 标题同行；心愿模式：日期单独一行 -->
          <view v-if="!isWishMode" class="wds-row-2">
            <view class="wds-field half">
              <text class="wds-label">存入日期</text>
              <picker mode="date" :value="form.txDate" @change="(e) => (form.txDate = e.detail.value)">
                <view class="wds-picker">{{ form.txDate }}</view>
              </picker>
            </view>
            <view class="wds-field half">
              <text class="wds-label">标题（可选）</text>
              <input v-model="form.title" :cursor-spacing="24" class="wds-input" placeholder="如：12月旅游基金" />
            </view>
          </view>
          <view v-else class="wds-field">
            <text class="wds-label">存入日期</text>
            <picker mode="date" :value="form.txDate" @change="(e) => (form.txDate = e.detail.value)">
              <view class="wds-picker">{{ form.txDate }}</view>
            </picker>
          </view>

          <!-- 荷包模式：可选计入心愿单 -->
          <view v-if="!isWishMode && selectableWishes.length" class="wds-field">
            <text class="wds-label">计入心愿单（可选）</text>
            <view class="wds-wish-chips">
              <view
                class="wds-wish-chip"
                :class="{ active: form.wishId == null }"
                @tap="form.wishId = null"
              >不计入心愿单</view>
              <view
                v-for="w in selectableWishes"
                :key="w.id"
                class="wds-wish-chip"
                :class="{ active: String(form.wishId) === String(w.id) }"
                @tap="form.wishId = w.id"
              >
                <text>{{ w.title }} · 差¥{{ formatMoney(w.remainingAmount || 0) }}</text>
              </view>
            </view>
            <text class="wds-sub-tip">金额会全额加入荷包总余额；选中某心愿后专款将锁定在该心愿内，攒满 100% 即可去圆梦</text>
          </view>

          <view class="wds-field">
            <text class="wds-label">备注（可选）</text>
            <input
              v-model="form.note"
              :cursor-spacing="24"
              class="wds-input"
              :placeholder="isWishMode ? '记录这一笔小确幸' : '记录存入说明'"
            />
          </view>
        </view>
      </scroll-view>

      <view class="wds-footer">
        <view class="wds-btn-cancel" @tap="handleClose">取消</view>
        <view
          class="wds-btn-confirm"
          :class="{ disabled: submitting || Boolean(overLimitText) }"
          @tap="handleSubmit"
        >{{ submitting ? "存入中…" : "确认存入" }}</view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import dayjs from "dayjs";
import api from "@/api/costSharingApi.js";
import { formatMoney } from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  wish: { type: Object, default: null },
  wallet: { type: Object, default: null },
  wishes: { type: Array, default: () => [] },
  bookId: { type: [Number, String], default: null },
});

const emit = defineEmits(["close", "submitted"]);

const submitting = ref(false);
const surplusLoading = ref(false);
const surplusInfo = ref(null);
const form = ref({
  sourceType: "DIRECT",
  sourceYear: dayjs().year(),
  sourceMonth: dayjs().month() + 1,
  amount: "",
  txDate: dayjs().format("YYYY-MM-DD"),
  title: "",
  note: "",
  wishId: null,
});

const isWishMode = computed(() => Boolean(props.wish?.id && props.wish?.walletId));
const targetWalletId = computed(() => (isWishMode.value ? props.wish.walletId : props.wallet?.id ?? null));
const hasTarget = computed(() => Boolean(targetWalletId.value));

const selectableWishes = computed(() => {
  if (isWishMode.value || !targetWalletId.value) return [];
  return (props.wishes || []).filter(
    (w) =>
      w &&
      !w.achieved &&
      Number(w.remainingAmount || 0) > 0 &&
      String(w.walletId) === String(targetWalletId.value)
  );
});

const activeWishObj = computed(() => {
  if (isWishMode.value) return props.wish;
  if (form.value.wishId == null) return null;
  return selectableWishes.value.find((w) => String(w.id) === String(form.value.wishId)) || null;
});

const activeWishRemaining = computed(() => Number(activeWishObj.value?.remainingAmount || 0));

const wishOverflowTip = computed(() => {
  if (!activeWishObj.value) return "";
  const rem = activeWishRemaining.value;
  const amt = Number(form.value.amount || 0);
  if (rem <= 0 || !Number.isFinite(amt) || amt <= rem + 0.0001) return "";
  return `超出心愿差额的 ¥${formatMoney(amt - rem)} 将自动存入荷包自由余额`;
});

const pad2 = (n) => String(Number(n) || 0).padStart(2, "0");

const surplusPickerValue = computed(
  () => `${form.value.sourceYear}-${pad2(form.value.sourceMonth)}`
);

const overLimitText = computed(() => {
  if (form.value.sourceType !== "MONTHLY_SURPLUS" || !surplusInfo.value) return "";
  const amt = Number(form.value.amount || 0);
  if (!Number.isFinite(amt) || amt <= 0) return "";
  const avail = Number(surplusInfo.value.availableSurplus || 0);
  if (amt > avail + 0.0001) {
    return `超出本人 ${form.value.sourceYear}年${form.value.sourceMonth}月剩余可转结余（最高 ¥${formatMoney(avail)}）`;
  }
  return "";
});

const fetchSurplus = async () => {
  if (props.bookId == null || props.bookId === "") return;
  surplusLoading.value = true;
  try {
    surplusInfo.value = await api.ledger.walletSurplus({
      bookId: Number(props.bookId),
      year: form.value.sourceYear,
      month: form.value.sourceMonth,
    });
  } catch (_) {
    surplusInfo.value = null;
  } finally {
    surplusLoading.value = false;
  }
};

watch(
  () => [props.visible, props.wish?.id, props.wallet?.id],
  async ([vis]) => {
    if (!vis) return;
    const now = dayjs();
    const defaultSource = isWishMode.value ? "DIRECT" : "MONTHLY_SURPLUS";
    form.value = {
      sourceType: defaultSource,
      sourceYear: now.year(),
      sourceMonth: now.month() + 1,
      amount: "",
      txDate: now.format("YYYY-MM-DD"),
      title: "",
      note: "",
      wishId: isWishMode.value ? props.wish.id : null,
    };
    surplusInfo.value = null;
    if (defaultSource === "MONTHLY_SURPLUS") {
      await fetchSurplus();
    }
  }
);

const switchDepositSource = async (src) => {
  form.value.sourceType = src;
  if (src === "MONTHLY_SURPLUS") {
    await fetchSurplus();
  }
};

const shiftSurplusMonth = async (delta) => {
  const next = dayjs(`${form.value.sourceYear}-${pad2(form.value.sourceMonth)}-01`).add(delta, "month");
  form.value.sourceYear = next.year();
  form.value.sourceMonth = next.month() + 1;
  await fetchSurplus();
};

const onSurplusMonthPick = async (e) => {
  const raw = String(e?.detail?.value || "");
  const parts = raw.split("-").map(Number);
  if (parts.length >= 2 && Number.isFinite(parts[0]) && Number.isFinite(parts[1])) {
    form.value.sourceYear = parts[0];
    form.value.sourceMonth = parts[1];
    await fetchSurplus();
  }
};

const fillSurplusAmount = () => {
  const avail = Number(surplusInfo.value?.availableSurplus || 0);
  if (isWishMode.value) {
    const rem = Number(props.wish?.remainingAmount || 0);
    const val = rem > 0 ? Math.min(avail, rem) : avail;
    if (val > 0) form.value.amount = val.toFixed(2);
    return;
  }
  if (avail > 0) form.value.amount = avail.toFixed(2);
};

const fillRemainingAmount = () => {
  const rem = activeWishRemaining.value;
  if (rem > 0) form.value.amount = rem.toFixed(2);
};

const handleClose = () => {
  if (submitting.value) return;
  emit("close");
};

const handleSubmit = async () => {
  if (submitting.value || overLimitText.value || !targetWalletId.value) return;
  const amt = Number(form.value.amount);
  if (!Number.isFinite(amt) || amt <= 0) {
    uni.showToast({ title: "请输入大于 0 的存入金额", icon: "none" });
    return;
  }
  const chosenWish = activeWishObj.value;
  const chosenWalletId = targetWalletId.value;
  submitting.value = true;
  try {
    const payload = {
      amount: Number(amt.toFixed(2)),
      sourceType: form.value.sourceType,
      txDate: form.value.txDate || dayjs().format("YYYY-MM-DD"),
      note: (form.value.note || "").trim(),
      wishId: chosenWish?.id ?? null,
    };
    const cleanTitle = (form.value.title || "").trim();
    if (cleanTitle) payload.title = cleanTitle;
    if (form.value.sourceType === "MONTHLY_SURPLUS") {
      payload.sourceYear = form.value.sourceYear;
      payload.sourceMonth = form.value.sourceMonth;
    }
    await api.ledger.depositWallet(chosenWalletId, payload);
    emit("close");
    emit("submitted", {
      mode: isWishMode.value ? "wish" : "wallet",
      walletId: chosenWalletId,
      wish: chosenWish,
      amount: payload.amount,
    });
  } catch (_) {
  } finally {
    submitting.value = false;
  }
};
</script>

<style lang="scss" scoped>
.wds-mask {
  position: fixed;
  inset: 0;
  z-index: 1200;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.wds-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.56);
}
.wds-sheet {
  position: relative;
  z-index: 1;
  background: var(--theme-card-solid, #ffffff);
  border-top: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 32rpx 32rpx 0 0;
  height: 82vh;
  max-height: 86vh;
  display: flex;
  flex-direction: column;
  padding-bottom: env(safe-area-inset-bottom);
}
.wds-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 26rpx 30rpx 18rpx;
  border-bottom: 1rpx solid var(--theme-divider, #eef2f6);
}
.wds-title {
  font-size: 31rpx;
  font-weight: 800;
  color: var(--theme-text-main, #334e68);
}
.wds-close {
  font-size: 32rpx;
  color: var(--theme-text-muted, #829ab1);
  padding: 6rpx 10rpx;
}
.wds-scroll {
  flex: 1;
  min-height: 0;
}
.wds-body {
  padding: 22rpx 28rpx 24rpx;
  display: flex;
  flex-direction: column;
  gap: 18rpx;
}
.wds-summary {
  padding: 16rpx 20rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f8fafc);
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 22rpx;
}
.wds-wallet {
  color: var(--theme-text-sub, #4b6884);
  font-weight: 700;
}
.wds-remain {
  color: var(--theme-accent-solid, #d64580);
  font-weight: 800;
}
.wds-source-tabs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8rpx;
  padding: 6rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
}
.wds-source-tab {
  padding: 14rpx 0;
  border-radius: 999rpx;
  text-align: center;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.wds-source-tab.active {
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  color: var(--theme-accent-text, #ffffff);
}
.wds-surplus-box {
  padding: 18rpx 20rpx;
  border-radius: 20rpx;
  background: rgba(16, 185, 129, 0.1);
  border: 1rpx solid rgba(16, 185, 129, 0.28);
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}
.wds-surplus-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}
.wds-surplus-title {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-inc-color, #16a34a);
}
.wds-month-nav {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
}
.wds-m-arrow {
  width: 44rpx;
  height: 44rpx;
  border-radius: 50%;
  background: rgba(16, 185, 129, 0.14);
  color: var(--theme-inc-color, #16a34a);
  font-size: 26rpx;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
}
.wds-m-pill {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.72);
  color: var(--theme-inc-color, #16a34a);
  font-size: 22rpx;
  font-weight: 800;
}
.wds-surplus-main {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}
.wds-surplus-sub {
  display: block;
  font-size: 21rpx;
  color: var(--theme-text-muted, #64748b);
}
.wds-surplus-val {
  display: block;
  margin-top: 4rpx;
  font-size: 36rpx;
  font-weight: 800;
  color: var(--theme-inc-color, #16a34a);
  font-variant-numeric: tabular-nums;
}
.wds-surplus-val.zero {
  color: var(--theme-text-muted, #94a3b8);
}
.wds-fill-btn {
  padding: 10rpx 22rpx;
  border-radius: 999rpx;
  background: var(--theme-inc-color, #16a34a);
  color: #ffffff;
  font-size: 22rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.wds-surplus-detail {
  font-size: 20rpx;
  color: var(--theme-text-sub, #4b6884);
  line-height: 1.5;
}
.wds-surplus-zero {
  font-size: 21rpx;
  color: #d97706;
  font-weight: 600;
  line-height: 1.45;
}
.wds-direct-tip {
  padding: 14rpx 18rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f8fafc);
  font-size: 22rpx;
  color: var(--theme-text-muted, #64748b);
  line-height: 1.5;
}
.wds-row-2 {
  display: flex;
  gap: 14rpx;
}
.wds-field {
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}
.wds-field.half {
  flex: 1;
  min-width: 0;
}
.wds-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.wds-label {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #4b6884);
}
.wds-quick-pill {
  padding: 4rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.14));
  color: var(--theme-badge-text, #d64580);
  font-size: 21rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.wds-amt-box {
  display: flex;
  align-items: center;
  gap: 10rpx;
  padding: 0 22rpx;
  height: 88rpx;
  border-radius: 20rpx;
  background: var(--theme-input-bg, #f5f9fc);
  border: 2rpx solid var(--theme-input-border, #e2ebf2);
}
.wds-amt-prefix {
  font-size: 34rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #d64580);
}
.wds-amt-input {
  flex: 1;
  font-size: 38rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  height: 88rpx;
}
.wds-input,
.wds-picker {
  height: 76rpx;
  line-height: 76rpx;
  padding: 0 20rpx;
  border-radius: 16rpx;
  background: var(--theme-input-bg, #f5f9fc);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  font-size: 26rpx;
  color: var(--theme-text-main, #334e68);
}
.wds-wish-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.wds-wish-chip {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  border: 1rpx solid var(--theme-input-border, rgba(90, 124, 154, 0.18));
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #4b6884);
}
.wds-wish-chip.active {
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
}
.wds-sub-tip {
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.45;
}
.wds-error {
  font-size: 22rpx;
  color: #ef4444;
  font-weight: 600;
}
.wds-footer {
  display: flex;
  gap: 16rpx;
  padding: 18rpx 28rpx 24rpx;
  border-top: 1rpx solid var(--theme-divider, #eef2f6);
}
.wds-btn-cancel {
  flex: 0.7;
  height: 84rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-sub, #4b6884);
  font-size: 27rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}
.wds-btn-confirm {
  flex: 1.3;
  height: 84rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 27rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: var(--theme-card-shadow, 0 8rpx 20rpx rgba(214, 90, 98, 0.28));
}
.wds-btn-confirm.disabled {
  opacity: 0.45;
  box-shadow: none;
}
</style>
