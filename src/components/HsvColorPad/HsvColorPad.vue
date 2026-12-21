<template>
  <view class="hcp-wrap" @tap.stop>
    <view v-if="title || showReset" class="hcp-head">
      <view class="hcp-head-left">
        <view class="hcp-preview-dot" :style="{ background: activeHex }"></view>
        <text class="hcp-title">{{ title || "自定义色盘" }}</text>
        <text class="hcp-hex-tag">{{ activeHex }}</text>
      </view>
      <view class="hcp-head-actions">
        <text v-if="showReset" class="hcp-reset" @tap="handleReset">恢复默认</text>
        <text class="hcp-done" @tap="$emit('close')">收起</text>
      </view>
    </view>

    <!-- 2D 饱和度/明度色盘 -->
    <view
      class="hcp-sv-plane"
      :class="{ compact }"
      :style="{ background: hueBgCss }"
      @touchstart.stop.prevent="onPlaneTouchStart"
      @touchmove.stop.prevent="onPlaneTouchMove"
      @touchend.stop="onPlaneTouchEnd"
      @touchcancel.stop="onPlaneTouchEnd"
      @tap.stop="onPlaneTap"
    >
      <view class="hcp-sv-white"></view>
      <view class="hcp-sv-black"></view>
      <view
        class="hcp-sv-knob"
        :style="{
          left: `${Math.round(hsv.s * 100)}%`,
          top: `${Math.round((1 - hsv.v) * 100)}%`,
          background: activeHex,
        }"
      ></view>
    </view>

    <!-- 彩虹色相滑条 -->
    <view class="hcp-hue-wrap">
      <view class="hcp-hue-bar-bg"></view>
      <slider
        class="hcp-hue-slider"
        :value="hsv.h"
        :min="0"
        :max="360"
        :block-size="20"
        activeColor="transparent"
        backgroundColor="transparent"
        @changing="onHueChanging"
        @change="onHueChange"
      />
    </view>

    <!-- HEX 精确色值手输 -->
    <view class="hcp-hex-row">
      <input
        v-model="hexInput"
        class="hcp-hex-input"
        maxlength="7"
        placeholder="#FF5C93"
        @blur="applyHexInput"
        @confirm="applyHexInput"
      />
      <view class="hcp-hex-apply" @tap="applyHexInput">
        <text>应用色值</text>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, getCurrentInstance, ref, watch } from "vue";
import { hexToHsv, hsvToHex, normalizeHexColor } from "@/utils/theme.js";

const props = defineProps({
  modelValue: { type: String, default: "" },
  fallbackHex: { type: String, default: "#FF5C93" },
  title: { type: String, default: "" },
  compact: { type: Boolean, default: true },
  showReset: { type: Boolean, default: true },
});

const emit = defineEmits(["update:modelValue", "changing", "change", "close"]);

const instance = getCurrentInstance();
const activeHex = ref(normalizeHexColor(props.modelValue || props.fallbackHex, "#FF5C93"));
const hsv = ref(hexToHsv(activeHex.value));
const hexInput = ref(activeHex.value);
let cachedRect = null;
let planeDragged = false;

const hueBgCss = computed(() => hsvToHex(hsv.value.h, 1, 1));

watch(
  () => props.modelValue,
  (val) => {
    const target = normalizeHexColor(val || props.fallbackHex, "#FF5C93");
    if (target === activeHex.value) return;
    activeHex.value = target;
    hsv.value = hexToHsv(target);
    hexInput.value = target;
  }
);

const commitColor = (hex, isFinal = false) => {
  const norm = normalizeHexColor(hex, activeHex.value);
  activeHex.value = norm;
  hexInput.value = norm;
  emit("update:modelValue", norm);
  emit("changing", norm);
  if (isFinal) emit("change", norm);
};

const measurePlane = () =>
  new Promise((resolve) => {
    try {
      const q = uni.createSelectorQuery();
      if (instance?.proxy) q.in(instance.proxy);
      q.select(".hcp-sv-plane")
        .boundingClientRect((rect) => {
          if (rect && rect.width > 0 && rect.height > 0) cachedRect = rect;
          resolve(cachedRect);
        })
        .exec();
    } catch (_) {
      resolve(cachedRect);
    }
  });

const applyTouchPoint = (touch, rect, isFinal = false) => {
  if (!touch || !rect || !rect.width || !rect.height) return;
  const x = (touch.clientX ?? touch.pageX ?? touch.x ?? 0) - rect.left;
  const y = (touch.clientY ?? touch.pageY ?? touch.y ?? 0) - rect.top;
  const s = Math.max(0, Math.min(1, x / rect.width));
  const v = Math.max(0, Math.min(1, 1 - y / rect.height));
  hsv.value = { ...hsv.value, s, v };
  commitColor(hsvToHex(hsv.value.h, s, v), isFinal);
};

const onPlaneTouchStart = async (e) => {
  planeDragged = true;
  const rect = await measurePlane();
  applyTouchPoint(e?.touches?.[0], rect, false);
};

const onPlaneTouchMove = (e) => {
  if (!cachedRect) return;
  applyTouchPoint(e?.touches?.[0], cachedRect, false);
};

const onPlaneTouchEnd = () => {
  if (!planeDragged) return;
  planeDragged = false;
  emit("change", activeHex.value);
};

const onPlaneTap = async (e) => {
  const rect = await measurePlane();
  const detail = e?.detail || {};
  applyTouchPoint({ clientX: detail.x, clientY: detail.y }, rect, true);
};

const onHueChanging = (e) => {
  const h = Number(e?.detail?.value ?? 0);
  hsv.value = { ...hsv.value, h };
  commitColor(hsvToHex(h, hsv.value.s, hsv.value.v), false);
};

const onHueChange = (e) => {
  const h = Number(e?.detail?.value ?? 0);
  hsv.value = { ...hsv.value, h };
  commitColor(hsvToHex(h, hsv.value.s, hsv.value.v), true);
};

const applyHexInput = () => {
  const raw = String(hexInput.value || "").trim();
  const cleaned = raw.startsWith("#") ? raw : `#${raw}`;
  if (!/^#[0-9a-fA-F]{3}([0-9a-fA-F]{3})?$/.test(cleaned)) {
    hexInput.value = activeHex.value;
    uni.showToast({ title: "请输入合法的 6 位色值，如 #FFEAF2", icon: "none" });
    return;
  }
  const norm = normalizeHexColor(cleaned, activeHex.value);
  hsv.value = hexToHsv(norm);
  commitColor(norm, true);
};

const handleReset = () => {
  emit("update:modelValue", "");
  emit("changing", "");
  emit("change", "");
};
</script>

<style lang="scss" scoped>
.hcp-wrap {
  margin-top: 12rpx;
  padding: 14rpx 16rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f8fb);
  border: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
}
.hcp-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
  margin-bottom: 10rpx;
}
.hcp-head-left {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
}
.hcp-preview-dot {
  width: 26rpx;
  height: 26rpx;
  border-radius: 50%;
  border: 2rpx solid rgba(15, 23, 42, 0.16);
  flex-shrink: 0;
}
.hcp-title {
  font-size: 21rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.hcp-hex-tag {
  font-size: 19rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
}
.hcp-head-actions {
  display: inline-flex;
  align-items: center;
  gap: 14rpx;
  flex-shrink: 0;
}
.hcp-reset {
  font-size: 20rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.hcp-done {
  font-size: 20rpx;
  font-weight: 800;
  color: var(--theme-badge-text, #d6336c);
}

.hcp-sv-plane {
  position: relative;
  width: 100%;
  height: 210rpx;
  border-radius: 16rpx;
  overflow: hidden;
  border: 1rpx solid rgba(15, 23, 42, 0.1);
}
.hcp-sv-plane.compact {
  height: 168rpx;
}
.hcp-sv-white {
  position: absolute;
  inset: 0;
  background: linear-gradient(90deg, #ffffff 0%, rgba(255, 255, 255, 0) 100%);
  pointer-events: none;
}
.hcp-sv-black {
  position: absolute;
  inset: 0;
  background: linear-gradient(0deg, #000000 0%, rgba(0, 0, 0, 0) 100%);
  pointer-events: none;
}
.hcp-sv-knob {
  position: absolute;
  width: 30rpx;
  height: 30rpx;
  border-radius: 50%;
  border: 4rpx solid #ffffff;
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.35);
  transform: translate(-50%, -50%);
  pointer-events: none;
}

.hcp-hue-wrap {
  position: relative;
  height: 48rpx;
  margin-top: 8rpx;
  display: flex;
  align-items: center;
}
.hcp-hue-bar-bg {
  position: absolute;
  left: 0;
  right: 0;
  height: 16rpx;
  border-radius: 999rpx;
  background: linear-gradient(
    90deg,
    #ff0000 0%,
    #ffff00 17%,
    #00ff00 33%,
    #00ffff 50%,
    #0000ff 67%,
    #ff00ff 83%,
    #ff0000 100%
  );
  pointer-events: none;
}
.hcp-hue-slider {
  width: 100%;
  margin: 0;
  z-index: 2;
}

.hcp-hex-row {
  margin-top: 8rpx;
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.hcp-hex-input {
  flex: 1;
  height: 54rpx;
  padding: 0 16rpx;
  border-radius: 12rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.1));
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.hcp-hex-apply {
  height: 54rpx;
  padding: 0 18rpx;
  border-radius: 12rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d6336c);
  font-size: 21rpx;
  font-weight: 800;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
</style>
