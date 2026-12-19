<template>
  <view
    class="app-switch-hit"
    :class="{ disabled }"
    @tap.stop="onToggle"
  >
    <view
      class="app-switch-track"
      :class="{ checked, dark: isDarkTheme }"
      :style="trackStyle"
    >
      <view class="app-switch-thumb" :class="{ checked, dark: isDarkTheme }" />
    </view>
  </view>
</template>

<script setup>
import { computed } from "vue";
import { resolveThemeIconColor, useAppTheme } from "@/utils/theme.js";

const props = defineProps({
  checked: { type: Boolean, default: false },
  color: { type: String, default: "" },
  rawColor: { type: Boolean, default: false },
  disabled: { type: Boolean, default: false },
});

const emit = defineEmits(["change", "update:checked"]);

const { theme, isDarkTheme } = useAppTheme();

const activeColor = computed(() => {
  if (props.color) {
    return props.rawColor ? props.color : resolveThemeIconColor(props.color, theme.value);
  }
  return theme.value.accentSolid || "#ff6b9d";
});

const trackStyle = computed(() => {
  if (!props.checked) return {};
  return {
    backgroundColor: activeColor.value,
  };
});

const onToggle = () => {
  if (props.disabled) return;
  const next = !props.checked;
  emit("update:checked", next);
  emit("change", { detail: { value: next } });
};
</script>

<style>
:host {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
</style>

<style lang="scss" scoped>
.app-switch-hit {
  display: inline-flex;
  align-items: center;
  justify-content: flex-end;
  padding: 6rpx 0 6rpx 12rpx;
  flex-shrink: 0;
}

.app-switch-hit.disabled {
  opacity: 0.45;
}

.app-switch-track {
  width: 76rpx;
  height: 44rpx;
  padding: 4rpx;
  border-radius: 999rpx;
  box-sizing: border-box;
  display: flex;
  align-items: center;
  background-color: rgba(148, 163, 184, 0.34);
  box-shadow: inset 0 0 0 1rpx rgba(148, 163, 184, 0.22);
  transition: background-color 0.22s ease, box-shadow 0.22s ease;
}

.app-switch-track.dark {
  background-color: rgba(255, 255, 255, 0.16);
  box-shadow: inset 0 0 0 1rpx rgba(255, 255, 255, 0.2);
}

.app-switch-track.checked {
  box-shadow: inset 0 0 0 1rpx rgba(255, 255, 255, 0.08);
}

.app-switch-thumb {
  width: 36rpx;
  height: 36rpx;
  border-radius: 50%;
  background: #ffffff;
  box-shadow: 0 2rpx 6rpx rgba(15, 23, 42, 0.22);
  transform: translateX(0);
  transition: transform 0.22s cubic-bezier(0.25, 0.8, 0.25, 1);
}

.app-switch-thumb.dark {
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.36);
}

.app-switch-thumb.checked {
  transform: translateX(32rpx);
}
</style>
