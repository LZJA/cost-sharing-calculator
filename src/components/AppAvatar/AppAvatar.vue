<template>
  <view class="app-avatar" :style="boxStyle">
    <image
      v-if="hasPhoto"
      class="app-avatar-img"
      :src="resolvedUrl"
      mode="aspectFill"
      lazy-load
      webp
      :style="{ borderRadius: radius }"
      @error="onImageError"
    />
    <text v-else class="app-avatar-char" :style="charStyle">{{ initialChar }}</text>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import { resolveCloudImageUrl } from "@/utils/uploadImage.js";

const props = defineProps({
  src: { type: String, default: "" },
  name: { type: String, default: "" },
  size: { type: [Number, String], default: 64 },
  radius: { type: String, default: "50%" },
  bg: { type: String, default: "" },
  color: { type: String, default: "" },
  fontSize: { type: [Number, String], default: 0 },
  fallback: { type: String, default: "友" },
});

const resolvedUrl = ref("");
const loadFailed = ref(false);
let resolveSeq = 0;

watch(
  () => props.src,
  async (raw) => {
    const seq = ++resolveSeq;
    loadFailed.value = false;
    const trimmed = String(raw || "").trim();
    if (!trimmed) {
      resolvedUrl.value = "";
      return;
    }
    const url = await resolveCloudImageUrl(trimmed, { slot: "avatar" });
    if (seq === resolveSeq) {
      resolvedUrl.value = url || "";
    }
  },
  { immediate: true }
);

const initialChar = computed(() => {
  const n = String(props.name || "").trim();
  if (!n) return props.fallback || "友";
  return [...n][0] || props.fallback || "友";
});

const hasPhoto = computed(() => Boolean(resolvedUrl.value && !loadFailed.value));

const boxStyle = computed(() => {
  const s = `${props.size}rpx`;
  const style = {
    width: s,
    height: s,
    borderRadius: props.radius,
    background: hasPhoto.value ? "transparent" : (props.bg || "var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%))"),
  };
  if (props.color) style.color = props.color;
  else style.color = "var(--theme-accent-text, #ffffff)";
  return style;
});

const charStyle = computed(() => {
  const fs = Number(props.fontSize) > 0
    ? Number(props.fontSize)
    : Math.max(18, Math.round(Number(props.size || 64) * 0.44));
  return {
    fontSize: `${fs}rpx`,
  };
});

const onImageError = () => {
  loadFailed.value = true;
};
</script>

<style>
:host {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  line-height: 0;
  font-size: 0;
  vertical-align: middle;
}
</style>

<style lang="scss" scoped>
.app-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  flex-shrink: 0;
  color: #ffffff;
}

.app-avatar-img {
  width: 100%;
  height: 100%;
  display: block;
}

.app-avatar-char {
  font-weight: 800;
  line-height: 1;
}
</style>
