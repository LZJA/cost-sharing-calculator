<template>
  <view v-if="visible" class="cp-mask" :class="{ 'is-live': livePreview }" @touchmove.stop.prevent>
    <view class="cp-backdrop" @tap="$emit('close')"></view>
    <view class="cp-sheet">
      <view class="cp-head">
        <view>
          <text class="cp-title">全局背景色</text>
          <text class="cp-sub">{{
            livePreview
              ? "拖动色盘时上方首页实时预览 · 装扮满意后可点「存为主题」收藏"
              : "全站 5 个页面统一生效 · 自动适配浅色/暗夜文字"
          }}</text>
        </view>
        <view class="cp-close" @tap="$emit('close')">
          <AppIcon name="x" color="#7a93aa" :size="28" />
        </view>
      </view>

      <scroll-view class="cp-scroll" scroll-y>
        <view class="cp-body">
          <!-- 实时效果预览条（透视模式下由上方真实首页画布承担预览） -->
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
              <text>页面背景纯色</text>
            </view>
            <view
              class="cp-seg-btn"
              :class="{ active: colorTarget === 'accent' }"
              @tap="switchTarget('accent')"
            >
              <view class="cp-seg-dot" :style="{ background: draft.accentColor }"></view>
              <text>按钮 / 强调色</text>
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
              >顶部柔光渐变</text>
            </view>
          </view>

          <!-- 2D HSV 色盘 -->
          <view class="cp-picker-section">
            <view
              id="cp-sv-plane"
              class="cp-sv-plane"
              :style="{ background: hueBgCss }"
              @touchstart.stop.prevent="onPlaneTouchStart"
              @touchmove.stop.prevent="onPlaneTouchMove"
              @tap.stop="onPlaneTap"
            >
              <view class="cp-sv-white"></view>
              <view class="cp-sv-black"></view>
              <view
                class="cp-sv-knob"
                :style="{
                  left: `${Math.round(hsv.s * 100)}%`,
                  top: `${Math.round((1 - hsv.v) * 100)}%`,
                  background: activeHex,
                }"
              ></view>
            </view>

            <!-- 色相条 -->
            <view class="cp-hue-wrap">
              <view class="cp-hue-bar-bg"></view>
              <slider
                class="cp-hue-slider"
                :value="hsv.h"
                :min="0"
                :max="360"
                :block-size="22"
                activeColor="transparent"
                backgroundColor="transparent"
                @changing="onHueChange"
                @change="onHueChange"
              />
            </view>

            <!-- Hex 手输 -->
            <view class="cp-hex-row">
              <view class="cp-hex-swatch" :style="{ background: activeHex }"></view>
              <input
                v-model="hexInput"
                class="cp-hex-input"
                maxlength="7"
                placeholder="#FFEAF2"
                @blur="applyHexInput"
                @confirm="applyHexInput"
              />
              <view class="cp-hex-apply" @tap="applyHexInput">
                <text>应用色值</text>
              </view>
            </view>
          </view>

          <!-- 常用治愈/动漫/暗夜色卡 -->
          <view class="cp-swatches-block">
            <text class="cp-label">{{ colorTarget === "bg" ? "常用治愈系 / 动漫配套底色" : "常用高亮强调色" }}</text>
            <view class="cp-swatches">
              <view
                v-for="item in currentQuickSwatches"
                :key="item.hex"
                class="cp-swatch-item"
                :class="{ active: activeHex === item.hex }"
                @tap="pickQuickHex(item.hex)"
              >
                <view class="cp-swatch-dot" :style="{ background: item.hex }"></view>
                <text class="cp-swatch-name">{{ item.name }}</text>
              </view>
            </view>
          </view>
        </view>
      </scroll-view>

      <view class="cp-footer">
        <button class="cp-btn secondary" @tap="$emit('close')">取消</button>
        <button class="cp-btn primary" :loading="saving" :disabled="saving" @tap="handleConfirm">
          应用全局背景色
        </button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, getCurrentInstance, nextTick, ref, watch } from "vue";
import {
  buildCustomThemeDefinition,
  hexToHsv,
  hsvToHex,
  normalizeCustomTheme,
  normalizeHexColor,
} from "@/utils/theme.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";

const props = defineProps({
  visible: { type: Boolean, default: false },
  initialCustom: { type: Object, default: () => ({}) },
  fallbackAccent: { type: String, default: "#FF4D8D" },
  saving: { type: Boolean, default: false },
  livePreview: { type: Boolean, default: false },
});

const emit = defineEmits(["close", "confirm", "preview"]);

const instance = getCurrentInstance();
const colorTarget = ref("bg"); // "bg" | "accent"
const draft = ref(normalizeCustomTheme(props.initialCustom));
const hsv = ref({ h: 340, s: 0.08, v: 1 });
const hexInput = ref(draft.value.bgColor);
let cachedRect = null;
let hydratingDraft = false;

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

const hueBgCss = computed(() => hsvToHex(hsv.value.h, 1, 1));
const previewTheme = computed(() => buildCustomThemeDefinition(draft.value));
const previewBoxStyle = computed(() => ({
  background: previewTheme.value.bg,
}));

const syncPickerFromActiveHex = () => {
  const hex = activeHex.value;
  hsv.value = hexToHsv(hex);
  hexInput.value = hex;
};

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
    cachedRect = null;
    syncPickerFromActiveHex();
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
  syncPickerFromActiveHex();
};

const writeActiveHex = (hex) => {
  const norm = normalizeHexColor(hex, activeHex.value);
  if (colorTarget.value === "bg") {
    draft.value = { ...draft.value, bgColor: norm };
  } else {
    draft.value = { ...draft.value, accentColor: norm };
  }
  hexInput.value = norm;
};

const measurePlane = () =>
  new Promise((resolve) => {
    try {
      const q = uni.createSelectorQuery();
      if (instance?.proxy) q.in(instance.proxy);
      q.select("#cp-sv-plane")
        .boundingClientRect((rect) => {
          if (rect && rect.width > 0 && rect.height > 0) cachedRect = rect;
          resolve(cachedRect);
        })
        .exec();
    } catch (_) {
      resolve(cachedRect);
    }
  });

const applyTouchPoint = (touch, rect) => {
  if (!touch || !rect || !rect.width || !rect.height) return;
  const x = (touch.clientX ?? touch.pageX ?? touch.x ?? 0) - rect.left;
  const y = (touch.clientY ?? touch.pageY ?? touch.y ?? 0) - rect.top;
  const s = Math.max(0, Math.min(1, x / rect.width));
  const v = Math.max(0, Math.min(1, 1 - y / rect.height));
  hsv.value = { ...hsv.value, s, v };
  writeActiveHex(hsvToHex(hsv.value.h, s, v));
};

const onPlaneTouchStart = async (e) => {
  const rect = await measurePlane();
  applyTouchPoint(e?.touches?.[0], rect);
};

const onPlaneTouchMove = (e) => {
  if (!cachedRect) return;
  applyTouchPoint(e?.touches?.[0], cachedRect);
};

const onPlaneTap = async (e) => {
  const rect = await measurePlane();
  const detail = e?.detail || {};
  applyTouchPoint({ clientX: detail.x, clientY: detail.y }, rect);
};

const onHueChange = (e) => {
  const h = Number(e?.detail?.value ?? 0);
  hsv.value = { ...hsv.value, h };
  writeActiveHex(hsvToHex(h, hsv.value.s, hsv.value.v));
};

const pickQuickHex = (hex) => {
  writeActiveHex(hex);
  hsv.value = hexToHsv(hex);
};

const applyHexInput = () => {
  const raw = String(hexInput.value || "").trim();
  const cleaned = raw.startsWith("#") ? raw : `#${raw}`;
  if (!/^#[0-9a-fA-F]{3}([0-9a-fA-F]{3})?$/.test(cleaned)) {
    hexInput.value = activeHex.value;
    uni.showToast({ title: "请输入合法的 6 位色值，如 #FFEAF2", icon: "none" });
    return;
  }
  pickQuickHex(normalizeHexColor(cleaned, activeHex.value));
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
  background: rgba(15, 23, 42, 0.45);
}
.cp-mask.is-live .cp-backdrop {
  background: rgba(15, 23, 42, 0.08);
}
.cp-sheet {
  position: relative;
  z-index: 2;
  max-height: 86vh;
  display: flex;
  flex-direction: column;
  background: var(--theme-card-solid, #ffffff);
  border-radius: 36rpx 36rpx 0 0;
  overflow: hidden;
  padding-bottom: env(safe-area-inset-bottom);
  box-shadow: 0 -10rpx 36rpx rgba(15, 23, 42, 0.14);
}
.cp-mask.is-live .cp-sheet {
  max-height: 56vh;
  padding-bottom: 0;
}
.cp-mask.is-live .cp-scroll {
  max-height: 36vh;
}
.cp-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  padding: 30rpx 30rpx 18rpx;
  border-bottom: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.cp-title {
  display: block;
  font-size: 32rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.cp-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 22rpx;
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
.cp-scroll {
  flex: 1;
  min-height: 0;
  max-height: 62vh;
}
.cp-body {
  padding: 22rpx 28rpx 26rpx;
  display: flex;
  flex-direction: column;
  gap: 22rpx;
}
.cp-preview {
  padding: 20rpx;
  border-radius: 24rpx;
  border: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.cp-prev-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20rpx 22rpx;
  border-radius: 20rpx;
  border: 1rpx solid transparent;
}
.cp-prev-kicker {
  display: block;
  font-size: 21rpx;
}
.cp-prev-amt {
  display: block;
  margin-top: 4rpx;
  font-size: 34rpx;
  font-weight: 800;
}
.cp-prev-pill {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 700;
}
.cp-seg-2 {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14rpx;
}
.cp-seg-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  padding: 16rpx 12rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
  font-size: 25rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #5a7c9a);
}
.cp-seg-btn.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-text-main, #2f4860);
  background: var(--theme-pill-bg, #fff5f9);
}
.cp-seg-dot {
  width: 26rpx;
  height: 26rpx;
  border-radius: 50%;
  border: 2rpx solid rgba(15, 23, 42, 0.18);
}
.cp-row-inline {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.cp-label {
  display: block;
  font-size: 24rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #5a7c9a);
}
.cp-mini-tabs {
  display: flex;
  gap: 10rpx;
}
.cp-mini-tab {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 600;
  background: var(--theme-surface-soft, #f5f9fc);
  color: var(--theme-text-muted, #7a93aa);
}
.cp-mini-tab.active {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
.cp-picker-section {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
}
.cp-sv-plane {
  position: relative;
  width: 100%;
  height: 240rpx;
  border-radius: 22rpx;
  overflow: hidden;
  border: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.2));
}
.cp-sv-white {
  position: absolute;
  inset: 0;
  background: linear-gradient(to right, #ffffff, rgba(255, 255, 255, 0));
}
.cp-sv-black {
  position: absolute;
  inset: 0;
  background: linear-gradient(to top, #000000, rgba(0, 0, 0, 0));
}
.cp-sv-knob {
  position: absolute;
  width: 34rpx;
  height: 34rpx;
  border-radius: 50%;
  border: 5rpx solid #ffffff;
  box-shadow: 0 2rpx 10rpx rgba(0, 0, 0, 0.35);
  transform: translate(-50%, -50%);
  pointer-events: none;
}
.cp-hue-wrap {
  position: relative;
  height: 52rpx;
  display: flex;
  align-items: center;
}
.cp-hue-bar-bg {
  position: absolute;
  left: 8rpx;
  right: 8rpx;
  height: 22rpx;
  border-radius: 999rpx;
  background: linear-gradient(
    to right,
    #ff0000 0%,
    #ffff00 17%,
    #00ff00 33%,
    #00ffff 50%,
    #0000ff 67%,
    #ff00ff 83%,
    #ff0000 100%
  );
}
.cp-hue-slider {
  position: relative;
  z-index: 2;
  width: 100%;
  margin: 0;
}
.cp-hex-row {
  display: flex;
  align-items: center;
  gap: 14rpx;
}
.cp-hex-swatch {
  width: 64rpx;
  height: 64rpx;
  border-radius: 16rpx;
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.16));
  flex-shrink: 0;
}
.cp-hex-input {
  flex: 1;
  height: 68rpx;
  padding: 0 20rpx;
  border-radius: 16rpx;
  background: var(--theme-input-bg, #f7fafd);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  color: var(--theme-text-main, #2f4860);
  font-size: 26rpx;
  font-weight: 600;
}
.cp-hex-apply {
  padding: 0 22rpx;
  height: 68rpx;
  line-height: 68rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  color: var(--theme-text-main, #2f4860);
  font-size: 24rpx;
  font-weight: 600;
}
.cp-swatches-block {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.cp-swatches {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12rpx;
}
.cp-swatch-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8rpx;
  padding: 12rpx 6rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
}
.cp-swatch-item.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.cp-swatch-dot {
  width: 44rpx;
  height: 44rpx;
  border-radius: 50%;
  border: 2rpx solid rgba(15, 23, 42, 0.15);
}
.cp-swatch-name {
  font-size: 20rpx;
  color: var(--theme-text-sub, #5a7c9a);
}
.cp-footer {
  display: grid;
  grid-template-columns: 1fr 1.6fr;
  gap: 16rpx;
  padding: 18rpx 28rpx 22rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.cp-btn {
  margin: 0;
  height: 82rpx;
  line-height: 82rpx;
  border-radius: 22rpx;
  font-size: 28rpx;
  font-weight: 700;
}
.cp-btn::after {
  border: none;
}
.cp-btn.secondary {
  background: var(--theme-surface-soft, #f5f9fc);
  color: var(--theme-text-sub, #5a7c9a);
}
.cp-btn.primary {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
</style>
