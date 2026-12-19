<template>
  <view class="container" :class="themeClass" :style="themeStyle">
    <CustomHeader title="外观主题" />

    <!-- 当前生效主题总览条 -->
    <view class="current-banner">
      <view class="cb-left">
        <view class="cb-preview-dot" :style="{ background: theme.bg }">
          <view class="cb-inner-dot" :style="{ background: theme.accentSolid }"></view>
        </view>
        <view>
          <view class="cb-title-row">
            <text class="cb-title">{{ theme.name }}</text>
            <text class="cb-mode-tag">{{ theme.isDark ? "暗夜玻璃" : "浅色意境" }}</text>
          </view>
          <text class="cb-sub">{{ theme.tagline }} · 已开启云端与本地双缓存</text>
        </view>
      </view>
    </view>

    <!-- 昼夜分组筛选 -->
    <view class="filter-bar">
      <view
        v-for="tab in filterTabs"
        :key="tab.value"
        class="filter-tab"
        :class="{ active: filterGroup === tab.value }"
        @tap="filterGroup = tab.value"
      >
        <text>{{ tab.label }}</text>
      </view>
    </view>

    <!-- 2 列可视化皮肤网格 -->
    <view class="theme-grid">
      <view
        v-for="item in filteredThemes"
        :key="item.key"
        class="theme-tile"
        :class="{ active: item.key === themeKey }"
        @tap="onPickTheme(item)"
      >
        <!-- 真实迷你手机界面预览 -->
        <view class="tile-stage" :style="{ background: item.bg }">
          <view class="tile-top-row">
            <view class="tile-pill" :style="{ background: item.cardBg, color: item.textMain }">
              <view class="tile-dot" :style="{ background: item.accentSolid }"></view>
              <text>两人小家</text>
            </view>
            <view
              v-if="item.key === themeKey"
              class="tile-using-tag"
              :style="{ background: item.accent, color: item.accentText }"
            >使用中</view>
          </view>

          <view
            class="tile-mini-card"
            :style="{
              background: item.cardBg,
              borderColor: item.cardBorder,
            }"
          >
            <text class="tile-mini-label" :style="{ color: item.textMuted }">本月支出</text>
            <text class="tile-mini-amt" :style="{ color: item.textMain }">¥2,684</text>
            <view class="tile-mini-track" :style="{ background: item.isDark ? 'rgba(255,255,255,0.14)' : '#e8eef4' }">
              <view class="tile-mini-fill" :style="{ background: item.accent }"></view>
            </view>
          </view>

          <view class="tile-bottom-row">
            <view class="tile-mini-chip" :style="{ background: item.cardBg, color: item.textMain }">
              <text>旅游基金</text>
            </view>
            <view class="tile-mini-cta" :style="{ background: item.accent, color: item.accentText }">
              <text>记一笔</text>
            </view>
          </view>
        </view>

        <!-- 底部名称与色卡 -->
        <view class="tile-meta">
          <view class="tile-meta-left">
            <text class="tile-name">{{ item.name }}</text>
            <text class="tile-tag">{{ item.tagline }}</text>
          </view>
          <view class="tile-swatches">
            <view
              v-for="(c, idx) in item.swatches"
              :key="idx"
              class="tile-sw"
              :style="{ background: c }"
            ></view>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref } from "vue";
import { onShow } from "@dcloudio/uni-app";
import api from "@/api/costSharingApi.js";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import { APP_THEMES, useAppTheme } from "@/utils/theme.js";

const { theme, themeKey, themeClass, themeStyle, syncChrome, selectTheme } = useAppTheme();

const filterGroup = ref("all");
const lightCount = APP_THEMES.filter((t) => !t.isDark).length;
const darkCount = APP_THEMES.filter((t) => t.isDark).length;

const filterTabs = [
  { value: "all", label: `全部 ${APP_THEMES.length}` },
  { value: "light", label: `浅色意境 ${lightCount}` },
  { value: "dark", label: `暗夜玻璃 ${darkCount}` },
];

const filteredThemes = computed(() => {
  if (filterGroup.value === "light") return APP_THEMES.filter((t) => !t.isDark);
  if (filterGroup.value === "dark") return APP_THEMES.filter((t) => t.isDark);
  return APP_THEMES;
});

const onPickTheme = async (item) => {
  if (!item?.key || item.key === themeKey.value) return;
  await selectTheme(item.key, (k) => api.auth.updateTheme(k), { includeTabBar: false });
  uni.showToast({ title: `已切换「${item.name}」`, icon: "none" });
};

onShow(() => {
  syncChrome(false);
});
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  padding: 0 24rpx calc(60rpx + env(safe-area-inset-bottom));
  box-sizing: border-box;
}

.current-banner {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.9));
  box-shadow: var(--theme-card-shadow, 0 8rpx 24rpx rgba(90, 124, 154, 0.1));
  border-radius: 26rpx;
  padding: 22rpx 24rpx;
  margin-bottom: 18rpx;
}
.cb-left {
  display: flex;
  align-items: center;
  gap: 18rpx;
}
.cb-preview-dot {
  width: 78rpx;
  height: 78rpx;
  border-radius: 22rpx;
  position: relative;
  flex-shrink: 0;
  border: 2rpx solid rgba(255, 255, 255, 0.65);
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.16);
}
.cb-inner-dot {
  position: absolute;
  right: 8rpx;
  bottom: 8rpx;
  width: 20rpx;
  height: 20rpx;
  border-radius: 50%;
  border: 2rpx solid #ffffff;
}
.cb-title-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.cb-title {
  font-size: 31rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.cb-mode-tag {
  padding: 3rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 20rpx;
  font-weight: 700;
}
.cb-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}

.filter-bar {
  display: flex;
  gap: 12rpx;
  margin-bottom: 18rpx;
}
.filter-tab {
  padding: 12rpx 24rpx;
  border-radius: 999rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.82));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.7));
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.filter-tab.active {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #ffffff);
  border-color: transparent;
}

.theme-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18rpx;
}
.theme-tile {
  border-radius: 24rpx;
  overflow: hidden;
  background: var(--theme-card-solid, #ffffff);
  border: 3rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.85));
  box-shadow: var(--theme-card-shadow, 0 8rpx 22rpx rgba(90, 124, 154, 0.1));
  transition: transform 0.14s ease;
}
.theme-tile:active {
  transform: scale(0.98);
}
.theme-tile.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
  box-shadow: 0 10rpx 28rpx rgba(15, 23, 42, 0.2);
}

.tile-stage {
  padding: 16rpx 14rpx 14rpx;
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}
.tile-top-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8rpx;
}
.tile-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  font-size: 18rpx;
  font-weight: 700;
}
.tile-dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
}
.tile-using-tag {
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  font-size: 18rpx;
  font-weight: 800;
}
.tile-mini-card {
  border-radius: 16rpx;
  padding: 12rpx 14rpx;
  border: 1rpx solid transparent;
}
.tile-mini-label {
  display: block;
  font-size: 18rpx;
}
.tile-mini-amt {
  display: block;
  font-size: 28rpx;
  font-weight: 800;
  margin-top: 2rpx;
}
.tile-mini-track {
  margin-top: 8rpx;
  height: 8rpx;
  border-radius: 999rpx;
  overflow: hidden;
}
.tile-mini-fill {
  width: 64%;
  height: 100%;
  border-radius: 999rpx;
}
.tile-bottom-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8rpx;
}
.tile-mini-chip {
  flex: 1;
  padding: 7rpx 12rpx;
  border-radius: 12rpx;
  font-size: 18rpx;
  font-weight: 700;
}
.tile-mini-cta {
  padding: 7rpx 14rpx;
  border-radius: 999rpx;
  font-size: 18rpx;
  font-weight: 800;
}

.tile-meta {
  padding: 14rpx 14rpx 16rpx;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8rpx;
  background: var(--theme-card-solid, #ffffff);
}
.tile-meta-left {
  min-width: 0;
  flex: 1;
}
.tile-name {
  display: block;
  font-size: 25rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.tile-tag {
  display: block;
  margin-top: 3rpx;
  font-size: 19rpx;
  color: var(--theme-text-muted, #7a93aa);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.tile-swatches {
  display: inline-flex;
  align-items: center;
  gap: 5rpx;
  flex-shrink: 0;
}
.tile-sw {
  width: 18rpx;
  height: 18rpx;
  border-radius: 50%;
  border: 2rpx solid rgba(255, 255, 255, 0.9);
  box-shadow: 0 0 0 1rpx rgba(15, 23, 42, 0.14);
}
</style>
