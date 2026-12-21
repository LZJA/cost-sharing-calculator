<template>
  <view class="container" :class="themeClass" :style="themeStyle">
    <CustomHeader title="外观主题" />

    <!-- 当前生效主题总览条 -->
    <view class="current-banner">
      <view class="cb-left">
        <view class="cb-preview-dot" :style="{ background: theme.bg }">
          <view class="cb-inner-dot" :style="{ background: theme.accentSolid }"></view>
        </view>
        <view class="cb-copy">
          <view class="cb-title-row">
            <text class="cb-title">{{ theme.name }}</text>
            <text class="cb-mode-tag">{{ currentThemeBadge }}</text>
          </view>
          <text class="cb-sub">{{ theme.tagline }} · 已开启云端与本地双缓存</text>
        </view>
      </view>
    </view>

    <!-- DIY 个性化主题入口卡（跳首页实时装扮，满意后一键存为主题） -->
    <view
      class="custom-theme-card"
      :class="{ active: themeKey === 'custom' }"
      @tap="goHomeDressUp"
    >
      <view class="ct-left">
        <view class="ct-swatch-box" :style="{ background: customPreview.bg }">
          <view class="ct-swatch-accent" :style="{ background: customPreview.accentSolid }"></view>
        </view>
        <view class="ct-copy">
          <view class="ct-title-row">
            <text class="ct-title">DIY 我的个性化主题</text>
            <text v-if="savedCustomThemes.length" class="ct-using">已存 {{ savedCustomThemes.length }} 套</text>
          </view>
          <text class="ct-sub">去首页自由调色、换贴图与排布局，满意后一键存为主题</text>
        </view>
      </view>
      <view class="ct-action">
        <text>去装扮 ›</text>
      </view>
    </view>

    <!-- 横向可滑动分组筛选 Tab 栏（点击平滑自动居中） -->
    <scroll-view
      class="filter-bar-scroll"
      scroll-x
      scroll-with-animation
      :scroll-left="filterScrollLeft"
      :show-scrollbar="false"
      @scroll="onFilterScroll"
    >
      <view class="filter-bar">
        <view
          v-for="tab in filterTabs"
          :key="tab.value"
          :id="'theme-filter-' + tab.value"
          class="filter-tab"
          :class="{ active: filterGroup === tab.value }"
          @tap="selectFilterGroup(tab.value)"
        >
          <text>{{ tab.label }}</text>
        </view>
      </view>
    </scroll-view>

    <!-- 我的个性化主题空态引导 -->
    <view v-if="filterGroup === 'custom' && !filteredThemes.length" class="custom-empty-card">
      <view class="ce-ic">
        <AppIcon name="palette" :color="theme.accentSolid" :size="44" />
      </view>
      <text class="ce-title">还没有保存的个性化主题</text>
      <text class="ce-sub">去首页搭配喜欢的布局、背景图与配色，点顶部「存为主题」即可收藏在这里</text>
      <view class="ce-btn" @tap="goHomeDressUp">
        <AppIcon name="sparkles" :color="theme.accentText" :size="24" raw-color />
        <text>去首页装扮第一套主题</text>
      </view>
    </view>

    <!-- 2 列可视化皮肤网格 -->
    <view v-else class="theme-grid">
      <view
        v-for="item in filteredThemes"
        :key="item.key"
        class="theme-tile"
        :class="{ active: isThemeItemActive(item) }"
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
              v-if="isThemeItemActive(item)"
              class="tile-using-tag"
              :style="{ background: item.accent, color: item.accentText }"
            >使用中</view>
            <view
              v-else-if="item.isCustomSaved"
              class="tile-custom-tag"
              :style="{ background: item.cardBg, color: item.accentSolid }"
            >{{ item.includeHomeLayout ? "整套" : "个性" }}</view>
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

        <!-- 底部名称与色卡 / 个性化编辑删除操作 -->
        <view class="tile-meta">
          <view class="tile-meta-left">
            <text class="tile-name">{{ item.name }}</text>
            <text class="tile-tag">{{ item.tagline }}</text>
          </view>
          <view v-if="item.isCustomSaved" class="tile-actions" @tap.stop>
            <view class="tile-act-btn" @tap.stop="editCustomThemeOnHome(item)">
              <AppIcon name="edit" :color="theme.textSub" :size="22" />
            </view>
            <view class="tile-act-btn danger" @tap.stop="confirmDeleteCustomTheme(item)">
              <AppIcon name="trash" color="#ef4444" :size="22" raw-color />
            </view>
          </view>
          <view v-else class="tile-swatches">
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
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import { useScrollCenter } from "@/utils/scrollCenter.js";
import { setStoredHomeLayout } from "@/utils/homeLayout.js";
import {
  APP_THEMES,
  buildCustomThemeDefinition,
  useAppTheme,
} from "@/utils/theme.js";

const {
  theme,
  themeKey,
  customTheme,
  savedCustomThemes,
  activeSavedThemeId,
  themeClass,
  themeStyle,
  syncChrome,
  selectTheme,
  syncSavedCustomThemes,
  applySavedCustomTheme,
  deleteSavedCustomTheme,
} = useAppTheme();

const {
  scrollLeft: filterScrollLeft,
  onScroll: onFilterScroll,
  centerById: centerFilterTab,
} = useScrollCenter(".filter-bar-scroll");

const customPreview = computed(() => buildCustomThemeDefinition(customTheme.value));

const currentThemeBadge = computed(() => {
  if (themeKey.value === "custom") {
    return activeSavedThemeId.value ? "我的个性" : "自由调色";
  }
  return theme.value.isDark ? "暗夜玻璃" : "浅色意境";
});

const goHomeDressUp = () => {
  try {
    uni.removeStorageSync("overview_pending_edit_theme_v1");
    uni.setStorageSync("overview_pending_dress_v1", "1");
  } catch (_) {}
  uni.switchTab({ url: "/pages/overview/index" });
};

const editCustomThemeOnHome = async (item) => {
  if (!item?.savedId) return;
  const res = await applySavedCustomTheme(
    item.savedId,
    (uid, applyLayout) => api.customThemes.activate(uid, applyLayout),
    { includeTabBar: false, applyLayout: true }
  );
  if (res?.homeLayoutJson) {
    try {
      setStoredHomeLayout(JSON.parse(res.homeLayoutJson));
    } catch (_) {}
  }
  try {
    uni.setStorageSync(
      "overview_pending_edit_theme_v1",
      JSON.stringify({ id: item.savedId, name: item.name || "我的主题" })
    );
    uni.setStorageSync("overview_pending_dress_v1", "1");
  } catch (_) {}
  uni.switchTab({ url: "/pages/overview/index" });
};

const confirmDeleteCustomTheme = (item) => {
  if (!item?.savedId) return;
  uni.showModal({
    title: "删除个性化主题",
    content: `确认删除「${item.name}」吗？删除后无法恢复。`,
    confirmColor: "#ef4444",
    success: async (res) => {
      if (!res.confirm) return;
      await deleteSavedCustomTheme(
        item.savedId,
        (uid) => api.customThemes.remove(uid),
        { includeTabBar: false }
      );
      uni.showToast({ title: "已删除", icon: "none" });
    },
  });
};

const filterGroup = ref("all");
const lightCount = APP_THEMES.filter((t) => !t.isDark).length;
const darkCount = APP_THEMES.filter((t) => t.isDark).length;

const filterTabs = computed(() => [
  { value: "all", label: `全部 ${APP_THEMES.length + savedCustomThemes.value.length}` },
  { value: "light", label: `浅色意境 ${lightCount}` },
  { value: "dark", label: `暗夜玻璃 ${darkCount}` },
  {
    value: "custom",
    label: savedCustomThemes.value.length
      ? `我的个性化主题 ${savedCustomThemes.value.length}`
      : "我的个性化主题",
  },
]);

const selectFilterGroup = (val) => {
  filterGroup.value = val;
  centerFilterTab(`theme-filter-${val}`);
};

const filteredThemes = computed(() => {
  if (filterGroup.value === "custom") return savedCustomThemes.value;
  if (filterGroup.value === "light") return APP_THEMES.filter((t) => !t.isDark);
  if (filterGroup.value === "dark") return APP_THEMES.filter((t) => t.isDark);
  return [...savedCustomThemes.value, ...APP_THEMES];
});

const isThemeItemActive = (item) => {
  if (!item) return false;
  if (item.isCustomSaved) {
    return themeKey.value === "custom" && activeSavedThemeId.value === item.savedId;
  }
  return item.key === themeKey.value;
};

const onPickTheme = async (item) => {
  if (!item || isThemeItemActive(item)) return;
  if (item.isCustomSaved && item.savedId) {
    const res = await applySavedCustomTheme(
      item.savedId,
      (uid, applyLayout) => api.customThemes.activate(uid, applyLayout),
      { includeTabBar: false, applyLayout: true }
    );
    if (res?.homeLayoutJson) {
      try {
        setStoredHomeLayout(JSON.parse(res.homeLayoutJson));
      } catch (_) {}
    }
    if (res?.applied) {
      uni.showToast({
        title: res.homeLayoutJson ? `已切换整套主题「${res.applied.name}」` : `已切换「${res.applied.name}」`,
        icon: "none",
      });
    }
    return;
  }
  await selectTheme(item.key, (k) => api.auth.updateTheme(k), { includeTabBar: false });
  uni.showToast({ title: `已切换「${item.name}」`, icon: "none" });
};

onShow(() => {
  syncChrome(false);
  centerFilterTab(`theme-filter-${filterGroup.value}`);
  syncSavedCustomThemes(() => api.customThemes.listSilent());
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
.custom-theme-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border: 2rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.9));
  box-shadow: var(--theme-card-shadow, 0 8rpx 24rpx rgba(90, 124, 154, 0.1));
  border-radius: 26rpx;
  padding: 20rpx 24rpx;
  margin-bottom: 18rpx;
}
.custom-theme-card.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.ct-left {
  display: flex;
  align-items: center;
  gap: 16rpx;
  min-width: 0;
  flex: 1;
}
.ct-swatch-box {
  width: 68rpx;
  height: 68rpx;
  border-radius: 20rpx;
  position: relative;
  flex-shrink: 0;
  border: 2rpx solid rgba(15, 23, 42, 0.12);
}
.ct-swatch-accent {
  position: absolute;
  right: 6rpx;
  bottom: 6rpx;
  width: 20rpx;
  height: 20rpx;
  border-radius: 50%;
  border: 2rpx solid #ffffff;
}
.ct-copy {
  min-width: 0;
}
.ct-title-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.ct-title {
  font-size: 28rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.ct-using {
  font-size: 20rpx;
  font-weight: 700;
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  flex-shrink: 0;
}
.ct-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.ct-action {
  flex-shrink: 0;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-pill-bg, #fff5f9);
  color: var(--theme-accent-solid, #ff6b9d);
  font-size: 23rpx;
  font-weight: 700;
}
.cb-left {
  display: flex;
  align-items: center;
  gap: 18rpx;
}
.cb-copy {
  min-width: 0;
  flex: 1;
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
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.cb-mode-tag {
  padding: 3rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 20rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.cb-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}

.filter-bar-scroll {
  width: calc(100% + 48rpx);
  margin: 0 -24rpx 18rpx;
  white-space: nowrap;
}
.filter-bar {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  padding: 2rpx 24rpx;
}
.filter-tab {
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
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

.custom-empty-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 56rpx 36rpx;
  border-radius: 28rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.9));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.85));
  box-shadow: var(--theme-card-shadow, 0 8rpx 22rpx rgba(90, 124, 154, 0.08));
}
.ce-ic {
  width: 96rpx;
  height: 96rpx;
  border-radius: 28rpx;
  background: var(--theme-badge-bg, #fff0f6);
  display: flex;
  align-items: center;
  justify-content: center;
}
.ce-title {
  margin-top: 22rpx;
  font-size: 29rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.ce-sub {
  margin-top: 8rpx;
  font-size: 23rpx;
  line-height: 1.5;
  color: var(--theme-text-muted, #7a93aa);
}
.ce-btn {
  margin-top: 28rpx;
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 16rpx 32rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 25rpx;
  font-weight: 700;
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
.tile-using-tag,
.tile-custom-tag {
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
.tile-actions {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  flex-shrink: 0;
}
.tile-act-btn {
  width: 44rpx;
  height: 44rpx;
  border-radius: 12rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  display: flex;
  align-items: center;
  justify-content: center;
}
.tile-act-btn.danger {
  background: rgba(239, 68, 68, 0.1);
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
