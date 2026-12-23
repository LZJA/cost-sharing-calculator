<template>
  <view class="dgb-wrap">
    <!-- L3 自由取色器（直接内嵌在抽屉中，拖动即实时生效，无“取消/应用”底部按钮） -->
    <template v-if="inCustomPicker">
      <HsvColorPad
        ref="hsvPadRef"
        :model-value="activeHex"
        :fallback-hex="colorTarget === 'bg' ? '#FFEAF2' : '#FF4D8D'"
        :title="colorTarget === 'bg' ? '拖动实时调页面背景色' : '拖动实时调按钮强调色'"
        :compact="true"
        :standalone="true"
        :show-reset="false"
        :show-close="false"
        @changing="onPadChanging"
        @change="onPadChange"
      />
      <text class="dgb-hint">拖动即实时生效，点上方色值可手输 HEX · 满意后点顶部「完成」保存</text>
    </template>

    <!-- L2 精选色卡（即点即生效，无底部应用按钮，底部常驻 4 Tab） -->
    <template v-else>
      <view class="dgb-seg-2">
        <view
          class="dgb-seg-btn"
          :class="{ active: colorTarget === 'bg' }"
          @tap="colorTarget = 'bg'"
        >
          <view class="dgb-seg-dot" :style="{ background: currentCustom.bgColor }"></view>
          <text>页面背景色</text>
        </view>
        <view
          class="dgb-seg-btn"
          :class="{ active: colorTarget === 'accent' }"
          @tap="colorTarget = 'accent'"
        >
          <view class="dgb-seg-dot" :style="{ background: currentCustom.accentColor }"></view>
          <text>按钮强调色</text>
        </view>
      </view>

      <view v-if="colorTarget === 'bg'" class="dgb-row-inline">
        <text class="dgb-label">背景质感</text>
        <view class="dgb-mini-tabs">
          <text
            class="dgb-mini-tab"
            :class="{ active: currentCustom.bgMode === 'solid' }"
            @tap="commitPatch({ bgMode: 'solid' })"
          >纯色平铺</text>
          <text
            class="dgb-mini-tab"
            :class="{ active: currentCustom.bgMode !== 'solid' }"
            @tap="commitPatch({ bgMode: 'soft-gradient' })"
          >柔光渐变</text>
        </view>
      </view>

      <view class="dgb-swatches-box">
        <view class="dgb-sec-head">
          <text class="dgb-label">{{ colorTarget === "bg" ? "精选治愈 / 暗夜底色" : "精选高亮强调色" }}</text>
          <text class="dgb-hex-now">{{ activeHex }}</text>
        </view>
        <view class="dgb-swatches">
          <view
            v-for="item in currentSwatches"
            :key="item.hex"
            class="dgb-swatch-item"
            :class="{ active: activeHex === item.hex }"
            @tap="pickQuickHex(item.hex)"
          >
            <view class="dgb-swatch-dot" :style="{ background: item.hex }">
              <text v-if="activeHex === item.hex" class="dgb-swatch-check">✓</text>
            </view>
            <text class="dgb-swatch-name">{{ item.name }}</text>
          </view>
        </view>
      </view>

      <view class="dgb-custom-entry" @tap="$emit('enter-custom', colorTarget)">
        <view class="dgb-custom-left">
          <view class="dgb-rainbow-badge">
            <AppIcon name="palette" color="#ffffff" :size="26" raw-color />
          </view>
          <view class="dgb-custom-copy">
            <text class="dgb-custom-title">自由取色器</text>
            <text class="dgb-custom-sub">精确微调任意色相、明暗或输入 HEX</text>
          </view>
        </view>
        <text class="dgb-custom-arrow">›</text>
      </view>
    </template>
  </view>
</template>

<script setup>
import { computed, nextTick, ref, watch } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import HsvColorPad from "@/components/HsvColorPad/HsvColorPad.vue";
import { normalizeCustomTheme, normalizeHexColor } from "@/utils/theme.js";

const props = defineProps({
  initialCustom: { type: Object, default: () => ({}) },
  fallbackAccent: { type: String, default: "#FF4D8D" },
  inCustomPicker: { type: Boolean, default: false },
});

const emit = defineEmits(["live-theme", "commit-theme", "enter-custom", "content-resize"]);

const colorTarget = ref("bg"); // "bg" | "accent"
watch(colorTarget, () => emit("content-resize"));
const hsvPadRef = ref(null);

const BG_SWATCHES = [
  { name: "甜粉猫", hex: "#FFEAF2" },
  { name: "奶油黄", hex: "#FFF6CC" },
  { name: "暖杏奶", hex: "#F5E6D3" },
  { name: "薄荷冰", hex: "#E5F6F3" },
  { name: "晴空蓝", hex: "#E8F4FF" },
  { name: "芋泥紫", hex: "#F3ECFF" },
  { name: "纯白纸", hex: "#F7F8FA" },
  { name: "极夜蓝", hex: "#141B2D" },
  { name: "墨玉黑", hex: "#181C20" },
  { name: "松木暗", hex: "#1B2622" },
];

const ACCENT_SWATCHES = [
  { name: "樱桃粉", hex: "#FF4D8D" },
  { name: "元气红", hex: "#EF4444" },
  { name: "焦糖橙", hex: "#EA8C3E" },
  { name: "薄荷青", hex: "#14B8A6" },
  { name: "晴海蓝", hex: "#2563EB" },
  { name: "星云紫", hex: "#7C3AED" },
  { name: "森林绿", hex: "#16A34A" },
  { name: "流金黄", hex: "#D97706" },
];

const currentCustom = computed(() => {
  const base = normalizeCustomTheme(props.initialCustom);
  if (!props.initialCustom?.accentColor && props.fallbackAccent) {
    base.accentColor = normalizeHexColor(props.fallbackAccent, base.accentColor);
  }
  return base;
});

const activeHex = computed(() =>
  colorTarget.value === "bg" ? currentCustom.value.bgColor : currentCustom.value.accentColor
);

const currentSwatches = computed(() =>
  colorTarget.value === "bg" ? BG_SWATCHES : ACCENT_SWATCHES
);

watch(
  () => props.inCustomPicker,
  (val) => {
    if (val) {
      nextTick(() => {
        hsvPadRef.value?.refreshRect?.();
        setTimeout(() => hsvPadRef.value?.refreshRect?.(), 240);
      });
    }
  }
);

const buildNext = (patch) => ({
  ...currentCustom.value,
  ...patch,
});

const commitPatch = (patch) => {
  emit("commit-theme", buildNext(patch));
};

const pickQuickHex = (hex) => {
  const patch = colorTarget.value === "bg" ? { bgColor: hex } : { accentColor: hex };
  commitPatch(patch);
};

const onPadChanging = (hex) => {
  const patch = colorTarget.value === "bg" ? { bgColor: hex } : { accentColor: hex };
  emit("live-theme", buildNext(patch));
};

const onPadChange = (hex) => {
  const patch = colorTarget.value === "bg" ? { bgColor: hex } : { accentColor: hex };
  emit("commit-theme", buildNext(patch));
};

defineExpose({
  getTargetLabel: () => (colorTarget.value === "bg" ? "自由调背景色" : "自由调强调色"),
});
</script>

<style lang="scss" scoped>
.dgb-wrap {
  display: flex;
  flex-direction: column;
  gap: 16rpx;
  padding-bottom: 10rpx;
}
.dgb-seg-2 {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 10rpx;
  padding: 6rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f3f7fb);
}
.dgb-seg-btn {
  height: 66rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.dgb-seg-btn.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-accent-solid, #ff5c93);
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.08);
}
.dgb-seg-dot {
  width: 26rpx;
  height: 26rpx;
  border-radius: 50%;
  border: 2rpx solid rgba(15, 23, 42, 0.16);
}
.dgb-row-inline {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12rpx 16rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f6f9fc);
}
.dgb-label {
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dgb-mini-tabs {
  display: inline-flex;
  gap: 6rpx;
  padding: 4rpx;
  border-radius: 14rpx;
  background: var(--theme-card-solid, #ffffff);
}
.dgb-mini-tab {
  padding: 8rpx 18rpx;
  border-radius: 10rpx;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
}
.dgb-mini-tab.active {
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
}
.dgb-swatches-box {
  padding: 14rpx 16rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f6f9fc);
}
.dgb-sec-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14rpx;
}
.dgb-hex-now {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
}
.dgb-swatches {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 14rpx 8rpx;
}
.dgb-swatch-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6rpx;
}
.dgb-swatch-dot {
  width: 66rpx;
  height: 66rpx;
  border-radius: 50%;
  border: 3rpx solid rgba(15, 23, 42, 0.12);
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
}
.dgb-swatch-item.active .dgb-swatch-dot {
  border: 4rpx solid var(--theme-accent-solid, #ff5c93);
  transform: scale(1.06);
}
.dgb-swatch-check {
  font-size: 26rpx;
  font-weight: 900;
  color: #ffffff;
  text-shadow: 0 1rpx 6rpx rgba(15, 23, 42, 0.55);
}
.dgb-swatch-name {
  font-size: 20rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #5a7c9a);
}
.dgb-custom-entry {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16rpx 18rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
}
.dgb-custom-left {
  display: flex;
  align-items: center;
  gap: 14rpx;
}
.dgb-rainbow-badge {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: conic-gradient(from 0deg, #ff4d8d, #f59e0b, #10b981, #3b82f6, #8b5cf6, #ff4d8d);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.dgb-custom-copy {
  display: flex;
  flex-direction: column;
  gap: 2rpx;
}
.dgb-custom-title {
  font-size: 25rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dgb-custom-sub {
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.dgb-custom-arrow {
  font-size: 34rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #8a9db2);
}
.dgb-hint {
  display: block;
  text-align: center;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}
</style>
