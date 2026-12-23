<template>
  <view class="hcp-wrap" :class="{ standalone }" @tap.stop>
    <view v-if="title || showReset" class="hcp-head">
      <view class="hcp-head-left">
        <view class="hcp-preview-dot" :style="{ background: activeHex }"></view>
        <text class="hcp-title">{{ title || "自由取色" }}</text>
        <view class="hcp-hex-tag" @tap="hexEditorOpen = !hexEditorOpen">
          <text>{{ activeHex }}</text>
        </view>
      </view>
      <view class="hcp-head-actions">
        <text v-if="showReset" class="hcp-reset" @tap="handleReset">恢复默认</text>
        <text v-if="showClose" class="hcp-done" @tap="$emit('close')">完成</text>
      </view>
    </view>

    <!-- 2D 饱和度/明度色盘（微信小程序使用 WXS 渲染层 60fps 跟手，彻底消除取色点拖尾卡顿） -->
    <!-- #ifdef MP-WEIXIN -->
    <view
      class="hcp-sv-plane"
      :class="{ compact }"
      :style="{ background: hueBgCss }"
      :data-padid="padId"
      :rectprop="planeRectProp"
      :change:rectprop="hsvDrag.parseRectProp"
      @touchstart.stop.prevent="hsvDrag.onTouchStart"
      @touchmove.stop.prevent="hsvDrag.onTouchMove"
      @touchend.stop.prevent="hsvDrag.onTouchEnd"
      @touchcancel.stop.prevent="hsvDrag.onTouchEnd"
    >
      <view class="hcp-sv-white"></view>
      <view class="hcp-sv-black"></view>
      <view
        class="hcp-sv-knob"
        :style="{
          left: `${Math.round(hsv.s * 1000) / 10}%`,
          top: `${Math.round((1 - hsv.v) * 1000) / 10}%`,
          background: activeHex,
        }"
      ></view>
    </view>
    <!-- #endif -->

    <!-- #ifndef MP-WEIXIN -->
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
          left: `${Math.round(hsv.s * 1000) / 10}%`,
          top: `${Math.round((1 - hsv.v) * 1000) / 10}%`,
          background: activeHex,
        }"
      ></view>
    </view>
    <!-- #endif -->

    <!-- 彩虹色相滑条（80ms 节流推送预览，顺滑不掉帧） -->
    <view class="hcp-hue-wrap">
      <view class="hcp-hue-bar-bg"></view>
      <slider
        class="hcp-hue-slider"
        :value="Math.round(hsv.h)"
        :min="0"
        :max="360"
        :block-size="24"
        activeColor="transparent"
        backgroundColor="transparent"
        @changing="onHueChanging"
        @change="onHueChange"
      />
    </view>

    <!-- HEX 精确色值手输（默认折叠，点顶部色值标签按需展开，减少噪音） -->
    <view v-if="hexEditorOpen || alwaysShowHex" class="hcp-hex-row">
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

<!-- #ifdef MP-WEIXIN -->
<script module="hsvDrag" lang="wxs" src="./hsvDrag.wxs"></script>
<!-- #endif -->

<script setup>
import { computed, getCurrentInstance, nextTick, onMounted, ref, watch } from "vue";
import { hexToHsv, hsvToHex, normalizeHexColor } from "@/utils/theme.js";

const props = defineProps({
  modelValue: { type: String, default: "" },
  fallbackHex: { type: String, default: "#FF5C93" },
  title: { type: String, default: "" },
  compact: { type: Boolean, default: true },
  standalone: { type: Boolean, default: false },
  showReset: { type: Boolean, default: true },
  showClose: { type: Boolean, default: true },
  alwaysShowHex: { type: Boolean, default: false },
});

const emit = defineEmits(["update:modelValue", "changing", "change", "close"]);

const instance = getCurrentInstance();
const padId = `hcp_${Math.random().toString(36).slice(2, 8)}`;
const activeHex = ref(normalizeHexColor(props.modelValue || props.fallbackHex, "#FF5C93"));
const hsv = ref(hexToHsv(activeHex.value));
const hexInput = ref(activeHex.value);
const hexEditorOpen = ref(false);
const planeRectProp = ref("");

let cachedRect = null;
let planeDragged = false;
let lastEmitTs = 0;

const hueBgCss = computed(() => hsvToHex(hsv.value.h, 1, 1));

watch(
  () => props.modelValue,
  (val) => {
    if (planeDragged) return;
    const target = normalizeHexColor(val || props.fallbackHex, "#FF5C93");
    if (target === activeHex.value) return;
    activeHex.value = target;
    hsv.value = hexToHsv(target);
    hexInput.value = target;
  }
);

const measurePlane = () =>
  new Promise((resolve) => {
    try {
      const q = uni.createSelectorQuery();
      if (instance?.proxy) q.in(instance.proxy);
      q.select(".hcp-sv-plane")
        .boundingClientRect((rect) => {
          if (rect && rect.width > 0 && rect.height > 0) {
            cachedRect = rect;
            planeRectProp.value = `${rect.left},${rect.top},${rect.width},${rect.height}`;
          }
          resolve(cachedRect);
        })
        .exec();
    } catch (_) {
      resolve(cachedRect);
    }
  });

onMounted(() => {
  nextTick(() => {
    measurePlane();
    setTimeout(measurePlane, 220);
  });
});

const commitColor = (hex, isFinal = false) => {
  const norm = normalizeHexColor(hex, activeHex.value);
  activeHex.value = norm;
  hexInput.value = norm;
  const now = Date.now();
  if (isFinal || now - lastEmitTs >= 68) {
    lastEmitTs = now;
    emit("update:modelValue", norm);
    emit("changing", norm);
  }
  if (isFinal) emit("change", norm);
};

// WXS 回调（微信小程序 60fps 渲染层拖拽）
const onWxsNeedMeasure = () => {
  measurePlane();
};

const onWxsColorMove = ({ s, v } = {}) => {
  if (typeof s !== "number" || typeof v !== "number") return;
  planeDragged = true;
  hsv.value = { ...hsv.value, s, v };
  commitColor(hsvToHex(hsv.value.h, s, v), false);
};

const onWxsColorEnd = ({ s, v } = {}) => {
  planeDragged = false;
  if (typeof s === "number" && typeof v === "number") {
    hsv.value = { ...hsv.value, s, v };
    commitColor(hsvToHex(hsv.value.h, s, v), true);
  } else {
    emit("change", activeHex.value);
  }
};

// 非微信端降级触摸处理（同样 68ms 节流）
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
  const rect = cachedRect || (await measurePlane());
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
  const rect = cachedRect || (await measurePlane());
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

defineExpose({
  refreshRect: measurePlane,
  onWxsNeedMeasure,
  onWxsColorMove,
  onWxsColorEnd,
});
</script>

<style lang="scss" scoped>
.hcp-wrap {
  margin-top: 12rpx;
  padding: 16rpx 18rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f5f8fb);
  border: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
}
.hcp-wrap.standalone {
  margin-top: 0;
  padding: 4rpx 6rpx 8rpx;
  background: transparent;
  border: none;
}
.hcp-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
  margin-bottom: 14rpx;
}
.hcp-head-left {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
}
.hcp-preview-dot {
  width: 34rpx;
  height: 34rpx;
  border-radius: 50%;
  border: 2rpx solid rgba(15, 23, 42, 0.14);
  flex-shrink: 0;
}
.hcp-title {
  font-size: 25rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.hcp-hex-tag {
  font-size: 21rpx;
  font-weight: 700;
  font-family: ui-monospace, Menlo, monospace;
  color: var(--theme-text-sub, #5a7c9a);
  background: var(--theme-card-solid, #ffffff);
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  border: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
}
.hcp-head-actions {
  display: inline-flex;
  align-items: center;
  gap: 14rpx;
  flex-shrink: 0;
}
.hcp-reset {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
}
.hcp-done {
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff5c93);
}
.hcp-sv-plane {
  position: relative;
  width: 100%;
  height: 280rpx;
  border-radius: 22rpx;
  overflow: hidden;
  box-shadow: inset 0 0 0 1rpx rgba(15, 23, 42, 0.1);
}
.hcp-sv-plane.compact {
  height: 220rpx;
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
  background: linear-gradient(180deg, rgba(0, 0, 0, 0) 0%, #000000 100%);
  pointer-events: none;
}
.hcp-sv-knob {
  position: absolute;
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
  border: 5rpx solid #ffffff;
  box-shadow: 0 4rpx 14rpx rgba(15, 23, 42, 0.42);
  transform: translate(-50%, -50%);
  pointer-events: none;
  box-sizing: border-box;
}
.hcp-hue-wrap {
  position: relative;
  height: 60rpx;
  margin-top: 16rpx;
  display: flex;
  align-items: center;
}
.hcp-hue-bar-bg {
  position: absolute;
  left: 0;
  right: 0;
  height: 24rpx;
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
  box-shadow: inset 0 0 0 1rpx rgba(15, 23, 42, 0.1);
}
.hcp-hue-slider {
  width: 100%;
  margin: 0;
  position: relative;
  z-index: 2;
}
.hcp-hex-row {
  margin-top: 14rpx;
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.hcp-hex-input {
  flex: 1;
  height: 64rpx;
  padding: 0 18rpx;
  border-radius: 14rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.12));
  font-size: 25rpx;
  font-weight: 700;
  font-family: ui-monospace, Menlo, monospace;
  color: var(--theme-text-main, #2f4860);
}
.hcp-hex-apply {
  padding: 0 22rpx;
  height: 64rpx;
  border-radius: 14rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-accent-solid, #ff5c93);
  font-size: 24rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
