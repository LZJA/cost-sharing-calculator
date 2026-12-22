<template>
  <view class="container" :class="themeClass" :style="themeStyle">
    <CustomHeader title="外观主题" />

    <!-- 当前生效主题总览条 -->
    <view class="current-banner">
      <view class="cb-left">
        <view class="cb-preview-dot" :style="{ background: theme.bg }">
          <image
            v-if="activeOfficialPreview?.posterThumb"
            class="cb-preview-img"
            :src="activeOfficialPreview.posterThumb"
            mode="aspectFill"
            webp
          />
          <view class="cb-inner-dot" :style="{ background: theme.accentSolid }"></view>
        </view>
        <view class="cb-copy">
          <view class="cb-title-row">
            <text class="cb-title">{{ theme.name }}</text>
            <text class="cb-mode-tag">{{ currentThemeBadge }}</text>
          </view>
          <text class="cb-sub">{{ activeOfficialPreview ? `${activeOfficialPreview.tagline} · 已同步首页整套装扮` : `${theme.tagline} · 已开启云端与本地双缓存` }}</text>
        </view>
      </view>
      <view v-if="activeOfficialPreview" class="cb-go-home" @tap="goHomePreview">
        <text>看首页 ›</text>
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
            <text class="ct-using">已存 {{ savedCustomThemes.length }}/{{ MAX_SAVED_CUSTOM_THEMES }}</text>
          </view>
          <text class="ct-sub">去首页自由调色、换贴图与排布局，最多可存 {{ MAX_SAVED_CUSTOM_THEMES }} 套</text>
        </view>
      </view>
      <view class="ct-action">
        <text>去装扮 ›</text>
      </view>
    </view>

    <!-- 主题商店装修升级提示（提审期间通过后端开关控制，预设皮肤与 DIY 不受影响） -->
    <view v-if="maintenanceMode && sectionMode === 'official'" class="maintenance-banner">
      <AppIcon name="sparkles" :color="theme.accentSolid" :size="28" />
      <text class="mb-text">{{ maintenanceMessage }}</text>
    </view>

    <!-- 顶层一级分类：清晰区分「精品装扮（含布局贴图）」「纯净皮肤（仅换配色）」「我的主题」 -->
    <view class="section-seg">
      <view
        v-for="sec in sectionTabs"
        :key="sec.value"
        class="section-seg-item"
        :class="{ active: sectionMode === sec.value }"
        @tap="selectSectionMode(sec.value)"
      >
        <text class="section-seg-label">{{ sec.label }}</text>
        <text v-if="sec.count > 0" class="section-seg-cnt">{{ sec.count }}</text>
      </view>
    </view>

    <!-- 当前一级分区的一句话行为提示（明确是否改动首页布局 + 配额提示） -->
    <view class="section-hint-bar">
      <text class="section-hint-txt">{{ currentSectionHint }}</text>
      <text v-if="sectionMode === 'mine'" class="section-quota-pill" :class="{ full: savedCustomThemes.length >= MAX_SAVED_CUSTOM_THEMES }">
        {{ savedCustomThemes.length }} / {{ MAX_SAVED_CUSTOM_THEMES }} 套
      </text>
    </view>

    <!-- 二级横向类目胶囊（精品装扮由后端动态类目驱动；纯净皮肤分浅色意境/暗夜玻璃） -->
    <scroll-view
      v-if="subFilterTabs.length > 0"
      class="filter-bar-scroll"
      scroll-x
      scroll-with-animation
      :scroll-left="filterScrollLeft"
      :show-scrollbar="false"
      @scroll="onFilterScroll"
    >
      <view class="filter-bar">
        <view
          v-for="tab in subFilterTabs"
          :key="tab.value"
          :id="'theme-filter-' + tab.value"
          class="filter-tab"
          :class="{ active: activeSubFilter === tab.value }"
          @tap="selectSubFilter(tab.value)"
        >
          <text>{{ tab.label }}</text>
        </view>
      </view>
    </scroll-view>

    <!-- 精品装扮空态（如后端维护模式或该类目暂未上架） -->
    <view v-if="sectionMode === 'official' && !filteredThemes.length" class="custom-empty-card">
      <view class="ce-ic">
        <AppIcon name="sparkles" :color="theme.accentSolid" :size="44" />
      </view>
      <text class="ce-title">{{ maintenanceMode ? "精品装扮装修升级中" : "该类目暂未上架装扮" }}</text>
      <text class="ce-sub">{{ maintenanceMode ? maintenanceMessage : "可以先去「纯净皮肤」挑选配色，或去首页 DIY 专属装扮" }}</text>
      <view class="ce-btn" @tap="selectSectionMode('skin')">
        <text>看看纯净皮肤 ›</text>
      </view>
    </view>

    <!-- 我的主题空态引导 -->
    <view v-else-if="sectionMode === 'mine' && !filteredThemes.length" class="custom-empty-card">
      <view class="ce-ic">
        <AppIcon name="palette" :color="theme.accentSolid" :size="44" />
      </view>
      <text class="ce-title">还没有保存的个性化主题</text>
      <text class="ce-sub">去首页搭配喜欢的布局、背景图与配色，点顶部「存为主题」即可收藏在这里（最多保存 {{ MAX_SAVED_CUSTOM_THEMES }} 套）</text>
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
        :class="{ active: isThemeItemActive(item), official: item.isOfficialPack }"
        @tap="onPickTheme(item)"
      >
        <!-- 官方原创精品主题：真实画报封面 + 专属卡通浮钮缩略图 + 一键整套标识 -->
        <view v-if="item.isOfficialPack" class="tile-official-stage" :style="{ background: item.bg }">
          <image
            class="tile-official-poster"
            :src="item.posterThumb"
            mode="aspectFill"
            lazy-load
            webp
          />
          <view class="tile-official-scrim"></view>
          <view class="tile-top-row tile-official-top">
            <view class="tile-official-cat" :style="{ background: item.cardBg, color: item.textMain }">
              <text>{{ item.category }}</text>
            </view>
            <view
              v-if="isThemeItemActive(item)"
              class="tile-using-tag"
              :style="{ background: item.accent, color: item.accentText }"
            >使用中</view>
            <view
              v-else
              class="tile-custom-tag"
              :style="{ background: item.accent, color: item.accentText }"
            >{{ item.badge || "整套" }}</view>
          </view>
          <view class="tile-official-fab" :style="{ background: item.cardSolid }">
            <image class="tile-official-fab-img" :src="item.fabThumb" mode="aspectFit" lazy-load webp />
          </view>
        </view>

        <!-- 预设/自定义纯色：真实迷你手机界面预览 -->
        <view v-else class="tile-stage" :style="{ background: item.bg }">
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

    <!-- 从带背景图的装扮切换至纯净皮肤时的确认弹层（布局排布不动，仅确认是否保留背景图） -->
    <view
      v-if="pendingSkinTarget"
      class="skin-modal-mask"
      @tap="pendingSkinTarget = null"
      @touchmove.stop.prevent
    >
      <view class="skin-modal" @tap.stop>
        <view class="sm-head">
          <view class="sm-swatch" :style="{ background: pendingSkinTarget.bg }">
            <view class="sm-swatch-dot" :style="{ background: pendingSkinTarget.accentSolid }"></view>
          </view>
          <view class="sm-copy">
            <text class="sm-title">切换为「{{ pendingSkinTarget.name }}」</text>
            <text class="sm-sub">首页卡片布局与排布保持不变，是否保留当前卡片的背景贴图？</text>
          </view>
        </view>
        <view class="sm-actions">
          <view class="sm-btn primary" @tap="confirmSwitchPureSkin(false)">
            <text class="sm-btn-title">清除背景图并切换（推荐）</text>
            <text class="sm-btn-desc">保留当前卡片排布，清除背景贴图以呈现纯净皮肤质感</text>
          </view>
          <view class="sm-btn secondary" @tap="confirmSwitchPureSkin(true)">
            <text class="sm-btn-title">保留背景图并切换</text>
            <text class="sm-btn-desc">保留当前卡片背景贴图与排布，仅切换全局皮肤配色</text>
          </view>
          <view class="sm-cancel" @tap="pendingSkinTarget = null">
            <text>取消</text>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import { onShow } from "@dcloudio/uni-app";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import { useScrollCenter } from "@/utils/scrollCenter.js";
import {
  getStoredHomeLayout,
  hasHomeLayoutBackgroundImages,
  setStoredHomeLayout,
  stripHomeLayoutBackgrounds,
} from "@/utils/homeLayout.js";
import {
  buildOfficialThemeBundle,
  isOfficialThemeKey,
  useOfficialThemeCatalog,
} from "@/utils/officialThemes.js";
import {
  APP_THEMES,
  MAX_SAVED_CUSTOM_THEMES,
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
  saveCustomTheme,
  syncSavedCustomThemes,
  applySavedCustomTheme,
  deleteSavedCustomTheme,
} = useAppTheme();

const {
  categories: officialCategories,
  previews: officialThemes,
  maintenanceMode,
  maintenanceMessage,
  syncOfficialThemeCatalog,
} = useOfficialThemeCatalog();

const {
  scrollLeft: filterScrollLeft,
  onScroll: onFilterScroll,
  centerById: centerFilterTab,
} = useScrollCenter(".filter-bar-scroll");

const customPreview = computed(() => buildCustomThemeDefinition(customTheme.value));

const activeOfficialPreview = computed(() => {
  if (themeKey.value !== "custom" || !isOfficialThemeKey(activeSavedThemeId.value)) return null;
  return officialThemes.value.find((o) => o.key === activeSavedThemeId.value) || null;
});

const currentThemeBadge = computed(() => {
  if (activeOfficialPreview.value) return activeOfficialPreview.value.category || "风格主题";
  if (themeKey.value === "custom") {
    return activeSavedThemeId.value ? "我的个性" : "自由调色";
  }
  return theme.value.isDark ? "暗夜玻璃" : "浅色意境";
});

const goHomePreview = () => {
  uni.switchTab({ url: "/pages/overview/index" });
};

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

const sectionMode = ref("official");
const officialCategoryFilter = ref("all");
const skinSubFilter = ref("all");
const userPickedSection = ref(false);
const pendingSkinTarget = ref(null);
const lightCount = APP_THEMES.filter((t) => !t.isDark).length;
const darkCount = APP_THEMES.filter((t) => t.isDark).length;

const styleCategoryKeys = computed(() => new Set(officialCategories.value.map((c) => c.key)));

watch(styleCategoryKeys, (keys) => {
  if (officialCategoryFilter.value !== "all" && !keys.has(officialCategoryFilter.value)) {
    officialCategoryFilter.value = "all";
  }
});

watch(maintenanceMode, (inMaintenance) => {
  if (inMaintenance && !userPickedSection.value && sectionMode.value === "official") {
    sectionMode.value = "skin";
  }
});

const resolveInitialSection = () => {
  if (userPickedSection.value) return;
  if (maintenanceMode.value || !officialThemes.value.length) {
    sectionMode.value = themeKey.value === "custom" && activeSavedThemeId.value && !isOfficialThemeKey(activeSavedThemeId.value)
      ? "mine"
      : "skin";
    return;
  }
  if (activeOfficialPreview.value) {
    sectionMode.value = "official";
  } else if (themeKey.value === "custom" && activeSavedThemeId.value) {
    sectionMode.value = "mine";
  } else if (themeKey.value !== "custom") {
    sectionMode.value = "skin";
  } else {
    sectionMode.value = "official";
  }
};

const sectionTabs = computed(() => [
  { value: "official", label: "精品装扮", count: officialThemes.value.length },
  { value: "skin", label: "纯净皮肤", count: APP_THEMES.length },
  { value: "mine", label: "我的主题", count: savedCustomThemes.value.length },
]);

const currentSectionHint = computed(() => {
  if (sectionMode.value === "official") {
    return "含专属首页卡片排布与贴图，点选一键换整套";
  }
  if (sectionMode.value === "skin") {
    return "仅切换全站配色与卡片质感，保留你的首页布局排布";
  }
  return `最多可保存 ${MAX_SAVED_CUSTOM_THEMES} 套个性主题，删除旧主题可释放名额`;
});

const subFilterTabs = computed(() => {
  if (sectionMode.value === "official") {
    if (!officialThemes.value.length) return [];
    return [
      { value: "all", label: `全部 ${officialThemes.value.length}` },
      ...officialCategories.value.map((cat) => {
        const count = officialThemes.value.filter((o) => o.categoryKey === cat.key).length;
        return {
          value: cat.key,
          label: count > 0 ? `${cat.label} ${count}` : cat.label,
        };
      }),
    ];
  }
  if (sectionMode.value === "skin") {
    return [
      { value: "all", label: `全部 ${APP_THEMES.length}` },
      { value: "light", label: `浅色意境 ${lightCount}` },
      { value: "dark", label: `暗夜玻璃 ${darkCount}` },
    ];
  }
  return [];
});

const activeSubFilter = computed(() =>
  sectionMode.value === "official" ? officialCategoryFilter.value : skinSubFilter.value
);

const selectSectionMode = (mode) => {
  userPickedSection.value = true;
  sectionMode.value = mode;
  const targetSub = mode === "official" ? officialCategoryFilter.value : skinSubFilter.value;
  if (mode !== "mine") {
    centerFilterTab(`theme-filter-${targetSub}`);
  }
};

const selectSubFilter = (val) => {
  if (sectionMode.value === "official") {
    officialCategoryFilter.value = val;
  } else if (sectionMode.value === "skin") {
    skinSubFilter.value = val;
  }
  centerFilterTab(`theme-filter-${val}`);
};

const filteredThemes = computed(() => {
  if (sectionMode.value === "official") {
    if (officialCategoryFilter.value === "all") return officialThemes.value;
    return officialThemes.value.filter((o) => o.categoryKey === officialCategoryFilter.value);
  }
  if (sectionMode.value === "mine") {
    return savedCustomThemes.value;
  }
  if (skinSubFilter.value === "light") return APP_THEMES.filter((t) => !t.isDark);
  if (skinSubFilter.value === "dark") return APP_THEMES.filter((t) => t.isDark);
  return APP_THEMES;
});

const isThemeItemActive = (item) => {
  if (!item) return false;
  if (item.isOfficialPack) {
    return themeKey.value === "custom" && activeSavedThemeId.value === item.key;
  }
  if (item.isCustomSaved) {
    return themeKey.value === "custom" && activeSavedThemeId.value === item.savedId;
  }
  return item.key === themeKey.value;
};

const applyPureSkinDirect = async (item, { clearBackgrounds = false } = {}) => {
  if (!item) return;
  if (clearBackgrounds) {
    const cleanedLayout = stripHomeLayoutBackgrounds(getStoredHomeLayout());
    setStoredHomeLayout(cleanedLayout);
    api.auth.updateHomeLayout(JSON.stringify(cleanedLayout)).catch(() => {});
  }
  await selectTheme(item.key, (k) => api.auth.updateTheme(k), { includeTabBar: false });
  uni.showToast({
    title: clearBackgrounds
      ? `已切换「${item.name}」并清除背景图`
      : `已切换「${item.name}」`,
    icon: "none",
  });
};

const confirmSwitchPureSkin = async (keepBackgrounds) => {
  const target = pendingSkinTarget.value;
  pendingSkinTarget.value = null;
  if (!target) return;
  await applyPureSkinDirect(target, { clearBackgrounds: !keepBackgrounds });
};

const onPickTheme = async (item) => {
  if (!item) return;
  const alreadyActive = isThemeItemActive(item);
  if (item.isOfficialPack) {
    const bundle = buildOfficialThemeBundle(item.key);
    if (!bundle) return;
    await saveCustomTheme(
      bundle.customTheme,
      (jsonStr, activate) => api.auth.updateCustomTheme(jsonStr, activate),
      { includeTabBar: false, activate: true }
    );
    const normalizedLayout = setStoredHomeLayout(bundle.homeLayout);
    api.auth.updateHomeLayout(JSON.stringify(normalizedLayout)).catch(() => {});
    uni.showToast({
      title: alreadyActive ? `已刷新「${item.name}」最新装扮 ✨` : `已换上整套「${item.name}」✨`,
      icon: "none",
    });
    return;
  }
  if (alreadyActive) return;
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
  // 切换至纯净皮肤：若当前首页布局带有背景图（如从精品装扮或带贴图布局切回），
  // 首页布局和排布不动，仅弹窗请用户确认是否保留背景图
  if (hasHomeLayoutBackgroundImages(getStoredHomeLayout())) {
    pendingSkinTarget.value = item;
    return;
  }
  await applyPureSkinDirect(item, { clearBackgrounds: false });
};

onShow(async () => {
  syncChrome(false);
  resolveInitialSection();
  if (sectionMode.value !== "mine") {
    centerFilterTab(`theme-filter-${activeSubFilter.value}`);
  }
  await Promise.all([
    syncSavedCustomThemes(() => api.customThemes.listSilent()),
    syncOfficialThemeCatalog(() => api.officialThemes.catalog()),
  ]);
  resolveInitialSection();
});
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  padding: 0 24rpx calc(60rpx + env(safe-area-inset-bottom));
  box-sizing: border-box;
}

.maintenance-banner {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-bottom: 18rpx;
  padding: 18rpx 24rpx;
  border-radius: 22rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.88));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.92));
  box-shadow: var(--theme-shadow, 0 8rpx 20rpx rgba(15, 23, 42, 0.05));
}

.mb-text {
  font-size: 24rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #475569);
  line-height: 1.45;
}

.current-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.9));
  box-shadow: var(--theme-card-shadow, 0 8rpx 24rpx rgba(90, 124, 154, 0.1));
  border-radius: 26rpx;
  padding: 22rpx 24rpx;
  margin-bottom: 18rpx;
}
.cb-preview-img {
  width: 100%;
  height: 100%;
  border-radius: 20rpx;
}
.cb-go-home {
  flex-shrink: 0;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-accent-solid, #ff6b9d);
  font-size: 22rpx;
  font-weight: 800;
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

.section-seg {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8rpx;
  padding: 8rpx;
  border-radius: 24rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.86));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.85));
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(90, 124, 154, 0.08));
  margin-bottom: 14rpx;
}
.section-seg-item {
  height: 68rpx;
  border-radius: 18rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6rpx;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  transition: background 0.18s ease, color 0.18s ease;
}
.section-seg-item.active {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #ffffff);
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.14);
}
.section-seg-cnt {
  font-size: 20rpx;
  font-weight: 800;
  opacity: 0.82;
}
.section-hint-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding: 0 6rpx 14rpx;
}
.section-hint-txt {
  font-size: 21rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.4;
}
.section-quota-pill {
  flex-shrink: 0;
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 20rpx;
  font-weight: 800;
}
.section-quota-pill.full {
  background: rgba(245, 158, 11, 0.18);
  color: #d97706;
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
.tile-official-stage {
  position: relative;
  height: 226rpx;
  overflow: hidden;
}
.tile-official-poster {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}
.tile-official-scrim {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.18) 0%, rgba(15, 23, 42, 0) 45%, rgba(15, 23, 42, 0.16) 100%);
}
.tile-official-top {
  position: relative;
  z-index: 2;
  padding: 14rpx 14rpx 0;
}
.tile-official-cat {
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  font-size: 18rpx;
  font-weight: 800;
}
.tile-official-fab {
  position: absolute;
  right: 12rpx;
  bottom: 12rpx;
  z-index: 2;
  width: 64rpx;
  height: 64rpx;
  border-radius: 50%;
  padding: 6rpx;
  box-sizing: border-box;
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.22);
  display: flex;
  align-items: center;
  justify-content: center;
}
.tile-official-fab-img {
  width: 100%;
  height: 100%;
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

/* 切回纯净皮肤的背景图保留确认弹层 */
.skin-modal-mask {
  position: fixed;
  inset: 0;
  z-index: 1200;
  background: rgba(15, 23, 42, 0.52);
  display: flex;
  align-items: flex-end;
  justify-content: center;
}
.skin-modal {
  width: 100%;
  border-radius: 32rpx 32rpx 0 0;
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-text-main, #2f4860);
  padding: 28rpx 28rpx calc(32rpx + env(safe-area-inset-bottom));
  box-sizing: border-box;
  box-shadow: 0 -12rpx 36rpx rgba(15, 23, 42, 0.22);
}
.sm-head {
  display: flex;
  align-items: center;
  gap: 18rpx;
  margin-bottom: 24rpx;
}
.sm-swatch {
  width: 72rpx;
  height: 72rpx;
  border-radius: 20rpx;
  position: relative;
  flex-shrink: 0;
  border: 2rpx solid rgba(255, 255, 255, 0.65);
  box-shadow: 0 6rpx 14rpx rgba(15, 23, 42, 0.16);
}
.sm-swatch-dot {
  position: absolute;
  right: 8rpx;
  bottom: 8rpx;
  width: 18rpx;
  height: 18rpx;
  border-radius: 50%;
  border: 2rpx solid #ffffff;
}
.sm-copy {
  flex: 1;
  min-width: 0;
}
.sm-title {
  display: block;
  font-size: 30rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.sm-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  line-height: 1.45;
  color: var(--theme-text-muted, #7a93aa);
}
.sm-actions {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.sm-btn {
  padding: 20rpx 22rpx;
  border-radius: 22rpx;
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.sm-btn.primary {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #ffffff);
}
.sm-btn.secondary {
  background: var(--theme-surface-soft, #f5f9fc);
  border: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.16));
  color: var(--theme-text-main, #2f4860);
}
.sm-btn-title {
  font-size: 26rpx;
  font-weight: 800;
}
.sm-btn-desc {
  font-size: 20rpx;
  opacity: 0.84;
  line-height: 1.4;
}
.sm-cancel {
  margin-top: 4rpx;
  padding: 18rpx 0 8rpx;
  text-align: center;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
}
</style>
