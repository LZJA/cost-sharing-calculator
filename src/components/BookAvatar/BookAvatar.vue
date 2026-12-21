<template>
  <view class="book-avatar" :style="boxStyle">
    <image
      v-if="resolvedUrl && !loadFailed"
      class="book-avatar-img"
      :src="resolvedUrl"
      mode="aspectFill"
      lazy-load
      webp
      :style="{ borderRadius: radius }"
      @error="onImageError"
    />
    <AppIcon
      v-else
      :name="visual.icon"
      :color="effectiveIconColor"
      :size="effectiveIconSize"
    />
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { getBookVisual } from "@/utils/icons.js";
import { resolveBadgeBg, useAppTheme } from "@/utils/theme.js";
import { resolveCloudImageUrl } from "@/utils/uploadImage.js";

const props = defineProps({
  book: { type: Object, default: null },
  avatar: { type: String, default: "" },
  icon: { type: String, default: "" },
  personal: { type: Boolean, default: false },
  size: { type: [Number, String], default: 56 },
  iconSize: { type: [Number, String], default: 0 },
  radius: { type: String, default: "16rpx" },
  iconColor: { type: String, default: "" },
  bgOverride: { type: String, default: "" },
});

const resolvedUrl = ref("");
const loadFailed = ref(false);
let resolveSeq = 0;

const rawAvatar = computed(() => String(props.avatar || props.book?.avatar || "").trim());

watch(
  rawAvatar,
  async (raw) => {
    const seq = ++resolveSeq;
    loadFailed.value = false;
    if (!raw) {
      resolvedUrl.value = "";
      return;
    }
    const url = await resolveCloudImageUrl(raw, { slot: "avatar" });
    if (seq === resolveSeq) {
      resolvedUrl.value = url || "";
    }
  },
  { immediate: true }
);

const visual = computed(() => {
  const ic = props.icon || props.book?.icon;
  const isPersonal = props.book ? props.book.personal !== false : props.personal;
  return getBookVisual(ic, isPersonal);
});

const effectiveIconSize = computed(() =>
  Number(props.iconSize) > 0 ? Number(props.iconSize) : Math.max(20, Math.round(Number(props.size || 56) * 0.54))
);

const effectiveIconColor = computed(() => props.iconColor || visual.value.color);

const { isDarkTheme } = useAppTheme();

const boxStyle = computed(() => {
  const s = `${props.size}rpx`;
  const hasPhoto = Boolean(resolvedUrl.value && !loadFailed.value);
  return {
    width: s,
    height: s,
    borderRadius: props.radius,
    background: hasPhoto
      ? "transparent"
      : (props.bgOverride || resolveBadgeBg(visual.value.color, visual.value.bg, isDarkTheme.value)),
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
.book-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  flex-shrink: 0;
}

.book-avatar-img {
  width: 100%;
  height: 100%;
  display: block;
}
</style>
