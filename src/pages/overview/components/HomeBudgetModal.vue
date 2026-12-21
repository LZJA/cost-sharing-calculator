<template>
  <view v-if="visible" class="bm-mask" @touchmove.stop.prevent>
    <view class="bm-backdrop" @tap="$emit('close')"></view>
    <view class="bm-sheet">
      <view class="bm-head">
        <view>
          <text class="bm-title">月度预算设置</text>
          <text class="bm-sub">
            {{ isPersonalBook ? "设置本月支出上限，随时掌控消费节奏" : "区分整本共同总预算与我的个人维度预算" }}
          </text>
        </view>
        <view class="bm-close" @tap="$emit('close')">
          <AppIcon name="x" color="#7a93aa" :size="28" />
        </view>
      </view>

      <view class="bm-body">
        <!-- 整本总预算 -->
        <view class="bm-card">
          <view class="bm-card-top">
            <text class="bm-card-title">{{ isPersonalBook ? "本月总预算（元）" : "账本总预算（全员共用）" }}</text>
            <text class="bm-card-hint">留空或 0 表示不限制</text>
          </view>
          <input
            v-model="bookAmount"
            type="digit"
            class="bm-input"
            placeholder="例如：5000"
          />
          <text v-if="!isPersonalBook" class="bm-card-desc">
            统计整个共享账本本月全部有效支出，所有成员均可查看进度。
          </text>
        </view>

        <!-- 共享账本下的个人维度预算 -->
        <view v-if="!isPersonalBook" class="bm-card personal">
          <view class="bm-card-top">
            <text class="bm-card-title">我的本账本预算（个人维度）</text>
            <text class="bm-card-hint">仅控制本人花费</text>
          </view>
          <input
            v-model="personalAmount"
            type="digit"
            class="bm-input"
            placeholder="例如：2500"
          />
          <text class="bm-card-desc">
            按你本人在该账本的实际承担支出计算（含分账实担，未分账按本人录入计），与其他成员互不影响。
          </text>
        </view>
      </view>

      <view class="bm-footer">
        <button class="bm-btn secondary" @tap="$emit('close')">取消</button>
        <button class="bm-btn primary" :loading="saving" :disabled="saving" @tap="submit">保存预算</button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref, watch } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";

const props = defineProps({
  visible: { type: Boolean, default: false },
  isPersonalBook: { type: Boolean, default: true },
  bookBudget: { type: [Number, String], default: null },
  personalBudget: { type: [Number, String], default: null },
  saving: { type: Boolean, default: false },
});

const emit = defineEmits(["close", "save"]);

const bookAmount = ref("");
const personalAmount = ref("");

watch(
  () => props.visible,
  (val) => {
    if (!val) return;
    bookAmount.value = props.bookBudget && Number(props.bookBudget) > 0 ? String(props.bookBudget) : "";
    personalAmount.value = props.personalBudget && Number(props.personalBudget) > 0 ? String(props.personalBudget) : "";
  },
  { immediate: true }
);

const parsePositive = (raw) => {
  const n = Number(String(raw || "").trim());
  if (!Number.isFinite(n) || n <= 0) return 0;
  return Math.round(n * 100) / 100;
};

const submit = () => {
  emit("save", {
    monthlyBudget: parsePositive(bookAmount.value),
    personalMonthlyBudget: parsePositive(personalAmount.value),
    scope: props.isPersonalBook ? "BOOK" : "BOTH",
  });
};
</script>

<style lang="scss" scoped>
.bm-mask {
  position: fixed;
  inset: 0;
  z-index: 1180;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.bm-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
}
.bm-sheet {
  position: relative;
  z-index: 2;
  background: var(--theme-card-solid, #ffffff);
  border-radius: 36rpx 36rpx 0 0;
  padding-bottom: 12rpx;
}
.bm-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  padding: 28rpx 28rpx 18rpx;
  border-bottom: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.bm-title {
  display: block;
  font-size: 32rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.bm-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.bm-close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f5f9fc);
  flex-shrink: 0;
}
.bm-body {
  padding: 24rpx 28rpx;
  display: flex;
  flex-direction: column;
  gap: 18rpx;
}
.bm-card {
  padding: 22rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f5f9fc);
}
.bm-card.personal {
  border: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.16));
}
.bm-card-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14rpx;
}
.bm-card-title {
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.bm-card-hint {
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.bm-input {
  height: 80rpx;
  padding: 0 22rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  color: var(--theme-text-main, #2f4860);
  font-size: 30rpx;
  font-weight: 700;
}
.bm-card-desc {
  display: block;
  margin-top: 12rpx;
  font-size: 21rpx;
  line-height: 1.5;
  color: var(--theme-text-muted, #7a93aa);
}
.bm-footer {
  display: grid;
  grid-template-columns: 1fr 1.6fr;
  gap: 16rpx;
  padding: 16rpx 28rpx 22rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.bm-btn {
  margin: 0;
  height: 82rpx;
  line-height: 82rpx;
  border-radius: 22rpx;
  font-size: 28rpx;
  font-weight: 700;
}
.bm-btn::after {
  border: none;
}
.bm-btn.secondary {
  background: var(--theme-surface-soft, #f5f9fc);
  color: var(--theme-text-sub, #5a7c9a);
}
.bm-btn.primary {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
</style>
