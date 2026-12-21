<template>
  <view v-if="visible" class="qp-mask" @touchmove.stop.prevent>
    <view class="qp-backdrop" @tap="$emit('close')"></view>
    <view class="qp-sheet">
      <view class="qp-head">
        <view class="qp-title-wrap">
          <view class="qp-icon-box" :style="{ background: iconBg }">
            <AppIcon :name="iconName" :color="iconColor" :size="30" />
          </view>
          <view class="qp-title-copy">
            <text class="qp-title">{{ title }}</text>
            <text class="qp-sub">{{ subtitle }}</text>
          </view>
        </view>
        <text class="qp-amount" :class="{ income: isIncome }">
          {{ isIncome ? "+¥" : "¥" }}{{ amountText || "0" }}
        </text>
      </view>

      <!-- 快捷金额胶囊 -->
      <view class="qp-presets">
        <view
          v-for="preset in presetAmounts"
          :key="preset"
          class="qp-preset"
          @tap="pickPreset(preset)"
        >
          <text>+{{ preset }}</text>
        </view>
        <input
          v-model="noteText"
          class="qp-note-input"
          maxlength="24"
          :placeholder="mode === 'wallet' ? '存钱备注（可选）' : '一句话备注（可选）'"
        />
      </view>

      <!-- 2 秒数字键盘 -->
      <view class="qp-pad">
        <view class="qp-key" @tap="pressKey('1')"><text>1</text></view>
        <view class="qp-key" @tap="pressKey('2')"><text>2</text></view>
        <view class="qp-key" @tap="pressKey('3')"><text>3</text></view>
        <view class="qp-key fn" @tap="pressKey('back')">
          <AppIcon name="backspace" color="#5a7c9a" :size="36" />
        </view>

        <view class="qp-key" @tap="pressKey('4')"><text>4</text></view>
        <view class="qp-key" @tap="pressKey('5')"><text>5</text></view>
        <view class="qp-key" @tap="pressKey('6')"><text>6</text></view>
        <view class="qp-key fn" @tap="$emit('close')"><text class="qp-cancel-txt">取消</text></view>

        <view class="qp-key" @tap="pressKey('7')"><text>7</text></view>
        <view class="qp-key" @tap="pressKey('8')"><text>8</text></view>
        <view class="qp-key" @tap="pressKey('9')"><text>9</text></view>
        <view
          class="qp-key submit"
          :class="{ disabled: submitting || !validAmount }"
          @tap="handleSubmit"
        >
          <text>{{ submitting ? "保存中" : submitLabel }}</text>
        </view>

        <view class="qp-key zero" @tap="pressKey('0')"><text>0</text></view>
        <view class="qp-key" @tap="pressKey('.')"><text>.</text></view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";

const props = defineProps({
  visible: { type: Boolean, default: false },
  mode: { type: String, default: "category" }, // "category" | "wallet"
  title: { type: String, default: "快捷记账" },
  subtitle: { type: String, default: "2秒原地入账" },
  iconName: { type: String, default: "tag" },
  iconColor: { type: String, default: "#ff5c93" },
  iconBg: { type: String, default: "#fff0f6" },
  isIncome: { type: Boolean, default: false },
  submitting: { type: Boolean, default: false },
});

const emit = defineEmits(["close", "submit"]);

const amountText = ref("");
const noteText = ref("");

watch(
  () => props.visible,
  (val) => {
    if (val) {
      amountText.value = "";
      noteText.value = "";
    }
  }
);

const presetAmounts = computed(() =>
  props.mode === "wallet" ? [100, 200, 500] : [15, 30, 50]
);

const submitLabel = computed(() => (props.mode === "wallet" ? "存入" : "入账"));

const validAmount = computed(() => {
  const n = Number(amountText.value);
  return Number.isFinite(n) && n > 0;
});

const pressKey = (k) => {
  if (props.submitting) return;
  if (k === "back") {
    amountText.value = amountText.value.slice(0, -1);
    return;
  }
  if (k === ".") {
    if (amountText.value.includes(".")) return;
    amountText.value = amountText.value ? `${amountText.value}.` : "0.";
    return;
  }
  const parts = amountText.value.split(".");
  if (parts.length === 2 && parts[1].length >= 2) return;
  if (amountText.value.length >= 9) return;
  if (amountText.value === "0") {
    amountText.value = k;
  } else {
    amountText.value += k;
  }
};

const pickPreset = (val) => {
  if (props.submitting) return;
  const cur = Number(amountText.value || 0);
  const next = Number.isFinite(cur) && cur > 0 ? Number((cur + val).toFixed(2)) : val;
  amountText.value = String(next);
};

const handleSubmit = () => {
  if (props.submitting) return;
  const num = Number(amountText.value);
  if (!Number.isFinite(num) || num <= 0) {
    uni.showToast({ title: "请输入大于 0 的金额", icon: "none" });
    return;
  }
  emit("submit", {
    amount: Number(num.toFixed(2)),
    note: noteText.value.trim(),
  });
};
</script>

<style lang="scss" scoped>
.qp-mask {
  position: fixed;
  inset: 0;
  z-index: 1250;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.qp-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.34);
}
.qp-sheet {
  position: relative;
  z-index: 2;
  background: var(--theme-card-solid, #ffffff);
  border-radius: 36rpx 36rpx 0 0;
  padding: 24rpx 24rpx 20rpx;
  box-shadow: 0 -12rpx 36rpx rgba(15, 23, 42, 0.16);
}
.qp-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  margin-bottom: 18rpx;
}
.qp-title-wrap {
  display: flex;
  align-items: center;
  gap: 14rpx;
  min-width: 0;
}
.qp-icon-box {
  width: 68rpx;
  height: 68rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.qp-title-copy {
  min-width: 0;
}
.qp-title {
  display: block;
  font-size: 30rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.qp-sub {
  display: block;
  margin-top: 2rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #8a9db2);
}
.qp-amount {
  font-size: 46rpx;
  font-weight: 900;
  color: var(--theme-accent-solid, #ff5c93);
  letter-spacing: -1rpx;
  flex-shrink: 0;
}
.qp-amount.income {
  color: #16a34a;
}

.qp-presets {
  display: flex;
  align-items: center;
  gap: 10rpx;
  margin-bottom: 18rpx;
}
.qp-preset {
  flex-shrink: 0;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d6336c);
  font-size: 22rpx;
  font-weight: 800;
}
.qp-note-input {
  flex: 1;
  min-width: 0;
  height: 62rpx;
  padding: 0 18rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f5f8fb);
  font-size: 23rpx;
  color: var(--theme-text-main, #2f4860);
}

.qp-pad {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12rpx;
}
.qp-key {
  height: 86rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f4f7fb);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 34rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.qp-key.fn {
  background: var(--theme-pill-bg, #eef2f6);
  font-size: 28rpx;
}
.qp-cancel-txt {
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.qp-key.zero {
  grid-column: span 2;
}
.qp-key.submit {
  grid-row: span 2;
  height: auto;
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
  font-size: 28rpx;
  font-weight: 800;
}
.qp-key.submit.disabled {
  opacity: 0.48;
}
</style>
