<template>
  <view v-if="visible" class="cp-mask" :class="{ 'is-live': livePreview }" @touchmove.stop.prevent>
    <view class="cp-backdrop" @tap="handleCancel"></view>
    <view class="cp-sheet" :class="{ compact: isCompactHeight }">
      <!-- 顶部可拖拽 / 轻点切换高度握柄 -->
      <view
        class="cp-grab-zone"
        @touchstart.stop="onGrabTouchStart"
        @touchend.stop="onGrabTouchEnd"
        @tap.stop="toggleSheetHeight"
      >
        <view class="cp-grab-bar"></view>
        <text class="cp-grab-tip">{{ isCompactHeight ? "上拉展开更多" : "下拉收窄看首页" }}</text>
      </view>

      <!-- L3 独立自由取色专页（禁止滚动，WXS 60fps 零卡顿，彻底杜绝滑页误触变色） -->
      <template v-if="inCustomPicker">
        <view class="cp-head">
          <view class="cp-back-btn" @tap="cancelCustomPicker">
            <text>‹ 取消</text>
          </view>
          <text class="cp-subpage-title">{{ colorTarget === "bg" ? "自由调背景色" : "自由调强调色" }}</text>
          <view class="cp-apply-btn" @tap="applyCustomPicker">
            <text>确定</text>
          </view>
        </view>

        <view class="cp-picker-stage">
          <HsvColorPad
            ref="hsvPadRef"
            :model-value="activeHex"
            :fallback-hex="colorTarget === 'bg' ? '#FFEAF2' : '#FF4D8D'"
            :title="colorTarget === 'bg' ? '拖动取色点实时看首页' : '拖动微调按钮与强调色'"
            :compact="true"
            :standalone="true"
            :show-reset="false"
            :show-close="false"
            @changing="onCustomPadChanging"
            @change="onCustomPadChange"
          />
          <text class="cp-picker-hint">点上方色值标签可手输 HEX · 取消会恢复原色</text>
        </view>
      </template>

      <!-- L1 默认精选色卡页（无色盘阻断，畅快滑动 0 误触） -->
      <template v-else>
        <view class="cp-head">
          <view class="cp-head-copy">
            <text class="cp-title">全局背景色</text>
            <text class="cp-sub">
              {{ livePreview ? "轻点色卡实时看上方首页 · 满意后点底部应用" : "全站 5 个页面统一生效 · 自动适配浅色/暗夜文字" }}
            </text>
          </view>
          <view class="cp-close" @tap="handleCancel">
            <AppIcon name="x" color="#7a93aa" :size="28" />
          </view>
        </view>

        <scroll-view class="cp-scroll" scroll-y>
          <view class="cp-body">
            <!-- 非透视场景（主题中心）的实时小预览 -->
            <view v-if="!livePreview" class="cp-preview" :style="previewBoxStyle">
              <view class="cp-prev-card" :style="{ background: previewTheme.cardBg, borderColor: previewTheme.cardBorder }">
                <view>
                  <text class="cp-prev-kicker" :style="{ color: previewTheme.textMuted }">当前调色预览</text>
                  <text class="cp-prev-amt" :style="{ color: previewTheme.textMain }">¥1,286.00</text>
                </view>
                <view class="cp-prev-pill" :style="{ background: previewTheme.accent, color: previewTheme.accentText }">
                  <text>{{ previewTheme.isDark ? "暗夜模式" : "浅色模式" }}</text>
                </view>
              </view>
            </view>

            <!-- 调色部位切换 -->
            <view class="cp-seg-2">
              <view
                class="cp-seg-btn"
                :class="{ active: colorTarget === 'bg' }"
                @tap="switchTarget('bg')"
              >
                <view class="cp-seg-dot" :style="{ background: draft.bgColor }"></view>
                <text>页面背景色</text>
              </view>
              <view
                class="cp-seg-btn"
                :class="{ active: colorTarget === 'accent' }"
                @tap="switchTarget('accent')"
              >
                <view class="cp-seg-dot" :style="{ background: draft.accentColor }"></view>
                <text>按钮强调色</text>
              </view>
            </view>

            <!-- 背景质感（仅在背景色模式展示） -->
            <view v-if="colorTarget === 'bg'" class="cp-row-inline">
              <text class="cp-label">背景质感</text>
              <view class="cp-mini-tabs">
                <text
                  class="cp-mini-tab"
                  :class="{ active: draft.bgMode === 'solid' }"
                  @tap="draft.bgMode = 'solid'"
                >纯色平铺</text>
                <text
                  class="cp-mini-tab"
                  :class="{ active: draft.bgMode === 'soft-gradient' }"
                  @tap="draft.bgMode = 'soft-gradient'"
                >柔光渐变</text>
              </view>
            </view>

            <!-- 大圆点精选色卡（无色盘阻断，自由滑动 0 误触） -->
            <view class="cp-swatches-block">
              <view class="cp-sec-head">
                <text class="cp-label">{{ colorTarget === "bg" ? "精选治愈 / 暗夜底色" : "精选高亮强调色" }}</text>
                <text class="cp-hex-now">{{ activeHex }}</text>
              </view>
              <view class="cp-swatches">
                <view
                  v-for="item in currentQuickSwatches"
                  :key="item.hex"
                  class="cp-swatch-item"
                  :class="{ active: activeHex === item.hex }"
                  @tap="pickQuickHex(item.hex)"
                >
                  <view class="cp-swatch-dot" :style="{ background: item.hex }">
                    <view v-if="activeHex === item.hex" class="cp-swatch-check">✓</view>
                  </view>
                  <text class="cp-swatch-name">{{ item.name }}</text>
                </view>
              </view>
            </view>

            <!-- 钻取入口：L3 独立自由取色器（避免直接铺在滚动区引起误触与卡顿） -->
            <view class="cp-custom-entry" @tap="openCustomPicker">
              <view class="cp-custom-entry-left">
                <view class="cp-rainbow-badge">
                  <AppIcon name="palette" color="#ffffff" :size="26" raw-color />
                </view>
                <view class="cp-custom-entry-copy">
                  <text class="cp-custom-entry-title">自由取色器</text>
                  <text class="cp-custom-entry-sub">精确微调任意色相、明暗或输入 HEX</text>
                </view>
              </view>
              <text class="cp-custom-entry-arrow">›</text>
            </view>
          </view>
        </scroll-view>

        <view class="cp-footer">
          <button class="cp-btn secondary" @tap="handleCancel">取消</button>
          <button class="cp-btn primary" :loading="saving" :disabled="saving" @tap="handleConfirm">
            应用全局背景色
          </button>
        </view>
      </template>
    </view>
  </view>
</template>

<script setup>
import { computed, nextTick, ref, watch } from "vue";
import {
  buildCustomThemeDefinition,
  normalizeCustomTheme,
  normalizeHexColor,
} from "@/utils/theme.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import HsvColorPad from "@/components/HsvColorPad/HsvColorPad.vue";

const props = defineProps({
  visible: { type: Boolean, default: false },
  initialCustom: { type: Object, default: () => ({}) },
  fallbackAccent: { type: String, default: "#FF4D8D" },
  saving: { type: Boolean, default: false },
  livePreview: { type: Boolean, default: false },
});

const emit = defineEmits(["close", "confirm", "preview"]);

const colorTarget = ref("bg"); // "bg" | "accent"
const draft = ref(normalizeCustomTheme(props.initialCustom));
const inCustomPicker = ref(false);
const isCompactHeight = ref(false);
const hsvPadRef = ref(null);
let customPickerBackupHex = "";
let hydratingDraft = false;
let grabStartY = 0;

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

const activeHex = computed(() =>
  colorTarget.value === "bg" ? draft.value.bgColor : draft.value.accentColor
);

const currentQuickSwatches = computed(() =>
  colorTarget.value === "bg" ? BG_SWATCHES : ACCENT_SWATCHES
);

const previewTheme = computed(() => buildCustomThemeDefinition(draft.value));
const previewBoxStyle = computed(() => ({
  background: previewTheme.value.bg,
}));

watch(
  () => props.visible,
  (val) => {
    if (!val) return;
    hydratingDraft = true;
    const base = normalizeCustomTheme(props.initialCustom);
    if (!props.initialCustom?.accentColor && props.fallbackAccent) {
      base.accentColor = normalizeHexColor(props.fallbackAccent, base.accentColor);
    }
    draft.value = base;
    colorTarget.value = "bg";
    inCustomPicker.value = false;
    isCompactHeight.value = Boolean(props.livePreview);
    nextTick(() => {
      hydratingDraft = false;
    });
  },
  { immediate: true }
);

watch(
  draft,
  (val) => {
    if (props.visible && props.livePreview && !hydratingDraft) {
      emit("preview", { ...val });
    }
  },
  { deep: true }
);

const switchTarget = (t) => {
  colorTarget.value = t;
};

const writeActiveHex = (hex) => {
  const norm = normalizeHexColor(hex, activeHex.value);
  if (colorTarget.value === "bg") {
    draft.value = { ...draft.value, bgColor: norm };
  } else {
    draft.value = { ...draft.value, accentColor: norm };
  }
};

const pickQuickHex = (hex) => {
  writeActiveHex(hex);
};

const openCustomPicker = () => {
  customPickerBackupHex = activeHex.value;
  inCustomPicker.value = true;
  if (props.livePreview) isCompactHeight.value = true;
  nextTick(() => {
    hsvPadRef.value?.refreshRect?.();
    setTimeout(() => hsvPadRef.value?.refreshRect?.(), 220);
  });
};

const cancelCustomPicker = () => {
  if (customPickerBackupHex) {
    writeActiveHex(customPickerBackupHex);
  }
  inCustomPicker.value = false;
};

const applyCustomPicker = () => {
  inCustomPicker.value = false;
};

const onCustomPadChanging = (hex) => {
  if (hex) writeActiveHex(hex);
};

const onCustomPadChange = (hex) => {
  if (hex) writeActiveHex(hex);
};

const toggleSheetHeight = () => {
  isCompactHeight.value = !isCompactHeight.value;
  if (inCustomPicker.value) {
    nextTick(() => setTimeout(() => hsvPadRef.value?.refreshRect?.(), 180));
  }
};

const onGrabTouchStart = (e) => {
  grabStartY = Number(e?.touches?.[0]?.clientY || 0);
};

const onGrabTouchEnd = (e) => {
  const endY = Number(e?.changedTouches?.[0]?.clientY || 0);
  const dy = endY - grabStartY;
  if (dy > 32) {
    isCompactHeight.value = true;
  } else if (dy < -32) {
    isCompactHeight.value = false;
  }
};

const handleCancel = () => {
  inCustomPicker.value = false;
  emit("close");
};

const handleConfirm = () => {
  emit("confirm", {
    bgColor: draft.value.bgColor,
    bgMode: draft.value.bgMode,
    accentColor: draft.value.accentColor,
    bgImage: draft.value.bgImage,
    bgMask: draft.value.bgMask,
  });
};
</script>

<style lang="scss" scoped>
.cp-mask {
  position: fixed;
  inset: 0;
  z-index: 1200;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.cp-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.42);
}
.cp-mask.is-live .cp-backdrop {
  background: rgba(15, 23, 42, 0.08);
}
.cp-sheet {
  position: relative;
  z-index: 2;
  max-height: 76vh;
  display: flex;
  flex-direction: column;
  background: var(--theme-card-solid, #ffffff);
  border-radius: 36rpx 36rpx 0 0;
  overflow: hidden;
  padding-bottom: calc(16rpx + env(safe-area-inset-bottom));
  box-shadow: 0 -14rpx 40rpx rgba(15, 23, 42, 0.18);
  transition: max-height 0.22s ease;
}
.cp-sheet.compact {
  max-height: 54vh;
}
.cp-grab-zone {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 14rpx 0 6rpx;
}
.cp-grab-bar {
  width: 72rpx;
  height: 8rpx;
  border-radius: 999rpx;
  background: var(--theme-divider, rgba(148, 163, 184, 0.45));
}
.cp-grab-tip {
  margin-top: 4rpx;
  font-size: 20rpx;
  color: var(--theme-text-muted, #8a9db2);
}
.cp-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16rpx;
  padding: 12rpx 28rpx 16rpx;
  border-bottom: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.cp-head-copy {
  flex: 1;
  min-width: 0;
}
.cp-title {
  display: block;
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.cp-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 23rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.cp-close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f5f9fc);
  flex-shrink: 0;
}
.cp-back-btn {
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.cp-subpage-title {
  font-size: 30rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.cp-apply-btn {
  padding: 10rpx 24rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 25rpx;
  font-weight: 800;
}
.cp-picker-stage {
  padding: 18rpx 28rpx 20rpx;
}
.cp-picker-hint {
  display: block;
  margin-top: 12rpx;
  text-align: center;
  font-size: 22rpx;
  color: var(--theme-text-muted, #8a9db2);
}
.cp-scroll {
  flex: 1;
  min-height: 0;
}
.cp-body {
  padding: 20rpx 28rpx 24rpx;
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}
.cp-preview {
  border-radius: 26rpx;
  padding: 22rpx;
  border: 1rpx solid rgba(15, 23, 42, 0.08);
}
.cp-prev-card {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20rpx 22rpx;
  border-radius: 20rpx;
  border: 1rpx solid transparent;
}
.cp-prev-kicker {
  display: block;
  font-size: 22rpx;
  font-weight: 600;
}
.cp-prev-amt {
  display: block;
  margin-top: 4rpx;
  font-size: 36rpx;
  font-weight: 800;
}
.cp-prev-pill {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  font-size: 23rpx;
  font-weight: 700;
}
.cp-seg-2 {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12rpx;
  padding: 6rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f3f7fb);
}
.cp-seg-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  height: 74rpx;
  border-radius: 18rpx;
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.cp-seg-btn.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-text-main, #2f4860);
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.08);
}
.cp-seg-dot {
  width: 26rpx;
  height: 26rpx;
  border-radius: 50%;
  border: 2rpx solid rgba(15, 23, 42, 0.14);
}
.cp-row-inline {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}
.cp-sec-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.cp-label {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.cp-hex-now {
  font-size: 22rpx;
  font-weight: 700;
  font-family: ui-monospace, Menlo, monospace;
  color: var(--theme-text-muted, #7a93aa);
}
.cp-mini-tabs {
  display: flex;
  gap: 10rpx;
}
.cp-mini-tab {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  font-size: 23rpx;
  font-weight: 700;
  background: var(--theme-surface-soft, #f3f7fb);
  color: var(--theme-text-sub, #5a7c9a);
}
.cp-mini-tab.active {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
.cp-swatches-block {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.cp-swatches {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 16rpx 10rpx;
}
.cp-swatch-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 6rpx;
  border-radius: 18rpx;
  border: 2rpx solid transparent;
}
.cp-swatch-item.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
  background: var(--theme-pill-bg, #fff5f9);
}
.cp-swatch-dot {
  width: 68rpx;
  height: 68rpx;
  border-radius: 50%;
  border: 2rpx solid rgba(15, 23, 42, 0.12);
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.1);
  display: flex;
  align-items: center;
  justify-content: center;
}
.cp-swatch-check {
  width: 30rpx;
  height: 30rpx;
  border-radius: 50%;
  background: rgba(15, 23, 42, 0.56);
  color: #ffffff;
  font-size: 20rpx;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
}
.cp-swatch-name {
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #5a7c9a);
}
.cp-custom-entry {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
  padding: 18rpx 22rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
}
.cp-custom-entry-left {
  display: flex;
  align-items: center;
  gap: 16rpx;
  min-width: 0;
}
.cp-rainbow-badge {
  width: 60rpx;
  height: 60rpx;
  border-radius: 50%;
  background: conic-gradient(from 0deg, #ff4d8d, #f59e0b, #10b981, #3b82f6, #8b5cf6, #ff4d8d);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.14);
}
.cp-custom-entry-copy {
  min-width: 0;
}
.cp-custom-entry-title {
  display: block;
  font-size: 26rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.cp-custom-entry-sub {
  display: block;
  margin-top: 2rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.cp-custom-entry-arrow {
  font-size: 36rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #8a9db2);
}
.cp-footer {
  display: flex;
  gap: 14rpx;
  padding: 16rpx 28rpx 8rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.12));
}
.cp-btn {
  flex: 1;
  height: 86rpx;
  line-height: 86rpx;
  border-radius: 999rpx;
  font-size: 28rpx;
  font-weight: 800;
  margin: 0;
  padding: 0;
}
.cp-btn::after {
  border: none;
}
.cp-btn.secondary {
  background: var(--theme-surface-soft, #f3f7fb);
  color: var(--theme-text-sub, #5a7c9a);
}
.cp-btn.primary {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
</style>
