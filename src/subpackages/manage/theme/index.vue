<template>
  <page-meta page-style="overflow-x: hidden;" />
  <view class="container" :class="themeClass" :style="themeStyle">
    <CustomHeader title="外观主题" />

    <!-- 当前生效主题总览条 -->
    <view class="current-banner">
      <view class="cb-left">
        <view class="cb-preview-dot" :style="{ background: theme.bg }">
          <image v-if="activeOfficialPreview?.posterThumb" class="cb-preview-img" :src="activeOfficialPreview.posterThumb" mode="aspectFill" webp />
          <view class="cb-inner-dot" :style="{ background: theme.accentSolid }"></view>
        </view>
        <view class="cb-copy">
          <view class="cb-title-row">
            <text class="cb-title">{{ theme.name }}</text>
            <text class="cb-mode-tag">{{ currentThemeBadge }}</text>
          </view>
          <text class="cb-sub">{{
            activeOfficialPreview ? `${activeOfficialPreview.tagline} · 已同步首页整套装扮` : `${theme.tagline} · 已开启云端与本地双缓存`
          }}</text>
        </view>
      </view>
      <view class="cb-actions">
        <view class="cb-go-home" @tap="goCategorySkin">
          <text>类目皮肤 ›</text>
        </view>
        <view v-if="activeOfficialPreview" class="cb-go-home" @tap="goHomePreview">
          <text>看首页 ›</text>
        </view>
      </view>
    </view>

    <!-- 装扮权益与邀新送券条（白名单免限用户同样常驻「送好友装扮券」入口；仅真实微信用户可见） -->
    <view v-if="isRealUser" class="entitlement-bar">
      <view class="ent-left" @tap="openReferralModal">
        <view class="ent-title-row">
          <text v-if="entitlements.unlimited" class="ent-vip-tag">✨ 专属免限</text>
          <text v-else class="ent-ticket-txt">🎟 装扮券 {{ entitlements.tickets }} 张</text>
          <text class="ent-dot">·</text>
          <text class="ent-slot-txt">我的主题位置 {{ savedCustomThemes.length }}/{{ entitlements.maxSlots }}</text>
        </view>
        <text class="ent-sub">
          {{
            entitlements.unlimited
              ? `全站主题畅享 · 已邀 ${entitlements.invitedCount} 位新好友 ›`
              : entitlements.invitedCount > 0
                ? `已邀 ${entitlements.invitedCount} 位新好友（点击看记录）›`
                : '送好友 1 张装扮券，对方首登你得 1 券 + 1 套我的主题位置'
          }}
        </text>
      </view>
      <button class="ent-share-btn" open-type="share" data-share-scene="theme">
        {{ entitlements.unlimited ? '送好友装扮券' : '邀好友领券' }}
      </button>
    </view>

    <!-- DIY 个性化主题入口卡（跳首页实时装扮，满意后一键存为主题） -->
    <view class="custom-theme-card" :class="{ active: themeKey === 'custom' }" @tap="goHomeDressUp">
      <view class="ct-left">
        <view class="ct-swatch-box" :style="{ background: customPreview.bg }">
          <view class="ct-swatch-accent" :style="{ background: customPreview.accentSolid }"></view>
        </view>
        <view class="ct-copy">
          <view class="ct-title-row">
            <text class="ct-title">DIY 我的个性化主题</text>
            <text class="ct-using">已存 {{ savedCustomThemes.length }}/{{ entitlements.maxSlots }}</text>
          </view>
          <text class="ct-sub">
            {{
              entitlements.unlimited || !isRealUser
                ? `去首页自由调色、换贴图与排布局，可存 ${entitlements.maxSlots} 套`
                : `免费可存 ${entitlements.freeSlots} 套，邀新好友每次加 1 套我的主题位置（封顶 ${entitlements.capSlots} 套）`
            }}
          </text>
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
      <view v-if="sectionMode === 'mine'" class="section-quota-wrap">
        <text class="section-quota-pill" :class="{ full: savedCustomThemes.length >= entitlements.maxSlots }">
          {{ savedCustomThemes.length }} / {{ entitlements.maxSlots }} 套
        </text>
        <button
          v-if="isRealUser && !entitlements.unlimited && entitlements.maxSlots < entitlements.capSlots"
          class="section-expand-btn"
          open-type="share"
          data-share-scene="theme"
        >
          +1 主题位置
        </button>
      </view>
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
      <text class="ce-title">{{ maintenanceMode ? '精品装扮装修升级中' : '该类目暂未上架装扮' }}</text>
      <text class="ce-sub">{{ maintenanceMode ? maintenanceMessage : '可以先去「纯净皮肤」挑选配色，或去首页 DIY 专属装扮' }}</text>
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
      <text class="ce-sub">去首页搭配喜欢的布局、背景图与配色，点顶部「存为主题」即可收藏在这里（当前有 {{ entitlements.maxSlots }} 套我的主题位置）</text>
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
          <image class="tile-official-poster" :src="item.posterThumb" mode="aspectFill" lazy-load webp />
          <view class="tile-official-scrim"></view>
          <view class="tile-top-row tile-official-top">
            <view class="tile-official-cat" :style="{ background: item.cardBg, color: item.textMain }">
              <text>{{ item.category }}</text>
            </view>
            <view v-if="isThemeItemActive(item)" class="tile-using-tag" :style="{ background: item.accent, color: item.accentText }">使用中</view>
            <view v-else-if="!checkPackUnlocked(item)" class="tile-lock-tag">🔒 1券解锁</view>
            <view v-else class="tile-custom-tag" :style="{ background: item.accent, color: item.accentText }">{{
              item.unlockMode === 'FREE' ? '免费' : entitlements.unlimited ? item.badge || '免限' : '已解锁'
            }}</view>
          </view>
          <button v-if="isRealUser" class="tile-gift-btn" open-type="share" :data-pack-key="item.key" @tap.stop>送同款</button>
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
            <view v-if="isThemeItemActive(item)" class="tile-using-tag" :style="{ background: item.accent, color: item.accentText }">使用中</view>
            <view v-else-if="item.isCustomSaved" class="tile-custom-tag" :style="{ background: item.cardBg, color: item.accentSolid }">{{
              item.includeHomeLayout ? '整套' : '个性'
            }}</view>
          </view>

          <view
            class="tile-mini-card"
            :style="{
              background: item.cardBg,
              borderColor: item.cardBorder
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
            <view v-for="(c, idx) in item.swatches" :key="idx" class="tile-sw" :style="{ background: c }"></view>
          </view>
        </view>
      </view>
    </view>

    <!-- 精品主题解锁 / 送同款弹层（内置可滚动迷你首页实景预览，强化想拥有的冲动） -->
    <view v-if="pendingUnlockPack" class="skin-modal-mask">
      <view class="skin-modal-backdrop" @tap="pendingUnlockPack = null" @touchmove.stop.prevent></view>
      <view class="skin-modal unlock-modal" @tap.stop>
        <ThemeHomePreview :pack-key="pendingUnlockPack.key" :category-label="pendingUnlockPack.category" lock-badge="🔒 1张券永久解锁" :height="520" />
        <text class="um-name">{{ pendingUnlockPack.name }}</text>
        <text class="um-tagline">{{ pendingUnlockPack.tagline }} · 含专属首页卡片排布与灵动贴图</text>

        <view class="sm-actions">
          <button
            v-if="entitlements.tickets > 0"
            class="sm-btn primary um-native-btn"
            :loading="unlockingPack"
            :disabled="unlockingPack"
            @tap="confirmUnlockAndApplyPack"
          >
            <text class="sm-btn-title">使用 1 张兑换券永久解锁并换上</text>
            <text class="sm-btn-desc">当前可用 {{ entitlements.tickets }} 张装扮券，解锁后永久拥有</text>
          </button>
          <button
            v-if="isRealUser"
            class="sm-btn um-native-btn"
            :class="entitlements.tickets > 0 ? 'secondary' : 'primary'"
            open-type="share"
            :data-pack-key="pendingUnlockPack.key"
          >
            <text class="sm-btn-title">送好友同款装扮 · 双方各得 1 张券</text>
            <text class="sm-btn-desc">好友作为新用户进入即可领券，同时你获赠 1 张装扮券 + 1 套我的主题位置</text>
          </button>
          <view class="sm-cancel" @tap="pendingUnlockPack = null">
            <text>先看看别的</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 我的邀请记录轻弹层 -->
    <view v-if="referralListVisible && isRealUser" class="skin-modal-mask" @tap="referralListVisible = false" @touchmove.stop.prevent>
      <view class="skin-modal ref-modal" @tap.stop>
        <view class="ref-head">
          <view>
            <text class="sm-title">我的邀请记录</text>
            <text class="sm-sub">
              {{
                entitlements.unlimited
                  ? `已邀请 ${entitlements.invitedCount} 位新好友体验，好友均已获赠 1 张精品装扮券`
                  : `已邀 ${entitlements.invitedCount} 位新好友 · 累计已增加 +${entitlements.extraSlots} 套我的主题位置`
              }}
            </text>
          </view>
        </view>
        <scroll-view v-if="referralRecords.length" class="ref-list" scroll-y>
          <view v-for="(rec, rIdx) in referralRecords" :key="rIdx" class="ref-row">
            <view class="ref-row-left">
              <text class="ref-name">{{ rec.inviteeName || '新好友' }}</text>
              <text class="ref-meta">{{ formatReferralScene(rec.scene) }} · {{ formatReferralTime(rec.createdAt) }}</text>
            </view>
            <text class="ref-reward">{{ entitlements.unlimited ? '好友已领 1 券' : `+${rec.ticketsGranted}券 +${rec.slotsGranted}位置` }}</text>
          </view>
        </scroll-view>
        <view v-else class="ref-empty">
          <text>还没有邀请记录，把喜欢的主题送给好友体验吧 ✨</text>
        </view>
        <view class="sm-actions">
          <button class="sm-btn primary um-native-btn" open-type="share" data-share-scene="theme">
            <text class="sm-btn-title">{{ entitlements.unlimited ? '送好友 1 张精品装扮券' : '邀新好友体验 · 双方各得 1 券' }}</text>
          </button>
          <view class="sm-cancel" @tap="referralListVisible = false">
            <text>关闭</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 从带背景图的装扮切换至纯净皮肤时的确认弹层（布局排布不动，仅确认是否保留背景图） -->
    <view v-if="pendingSkinTarget" class="skin-modal-mask" @tap="pendingSkinTarget = null" @touchmove.stop.prevent>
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
import { computed, ref, watch } from 'vue'
import { onShareAppMessage, onShareTimeline, onShow } from '@dcloudio/uni-app'
import { trackEvent } from '@/utils/analytics.js'
import api from '@/api/costSharingApi.js'
import AppIcon from '@/components/AppIcon/AppIcon.vue'
import CustomHeader from '@/components/CustomHeader/CustomHeader.vue'
import ThemeHomePreview from '@/components/ThemeHomePreview/ThemeHomePreview.vue'
import { useScrollCenter } from '@/utils/scrollCenter.js'
import { getStoredHomeLayout, hasHomeLayoutBackgroundImages, setStoredHomeLayout, stripHomeLayoutBackgrounds } from '@/utils/homeLayout.js'
import { buildOfficialThemeBundle, isOfficialThemeKey, useOfficialThemeCatalog } from '@/utils/officialThemes.js'
import {
  buildCategorySkinForBuiltInTheme,
  buildCategorySkinForCustomTheme,
  buildCategorySkinForOfficialPack,
  serializeCategorySkin,
  setActiveCategorySkin
} from '@/utils/categorySkin.js'
import { buildInviteSharePath, consumeNewInviteArrivalDelta, useThemeEntitlements } from '@/utils/referral.js'
import { useRealWeChatUser } from '@/utils/clientEnv.js'
import { APP_THEMES, buildCustomThemeDefinition, useAppTheme } from '@/utils/theme.js'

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
  deleteSavedCustomTheme
} = useAppTheme()

const { categories: officialCategories, previews: officialThemes, maintenanceMode, maintenanceMessage, syncOfficialThemeCatalog } = useOfficialThemeCatalog()

const { entitlements, checkPackUnlocked, syncThemeEntitlements, hydrateThemeEntitlements } = useThemeEntitlements()
const { isRealUser, refreshClientEnv } = useRealWeChatUser()

const pendingUnlockPack = ref(null)
const unlockingPack = ref(false)
const referralListVisible = ref(false)
const referralRecords = ref([])

const { scrollLeft: filterScrollLeft, onScroll: onFilterScroll, centerById: centerFilterTab } = useScrollCenter('.filter-bar-scroll')

const customPreview = computed(() => buildCustomThemeDefinition(customTheme.value))

const activeOfficialPreview = computed(() => {
  if (themeKey.value !== 'custom' || !isOfficialThemeKey(activeSavedThemeId.value)) return null
  return officialThemes.value.find((o) => o.key === activeSavedThemeId.value) || null
})

const currentThemeBadge = computed(() => {
  if (activeOfficialPreview.value) return activeOfficialPreview.value.category || '风格主题'
  if (themeKey.value === 'custom') {
    return activeSavedThemeId.value ? '我的个性' : '自由调色'
  }
  return theme.value.isDark ? '暗夜玻璃' : '浅色意境'
})

const goHomePreview = () => {
  uni.switchTab({ url: '/pages/overview/index' })
}

const goCategorySkin = () => {
  uni.navigateTo({ url: '/subpackages/manage/category/index?tab=skin' })
}

const goHomeDressUp = () => {
  try {
    uni.removeStorageSync('overview_pending_edit_theme_v1')
    uni.setStorageSync('overview_pending_dress_v1', '1')
  } catch (_) {}
  uni.switchTab({ url: '/pages/overview/index' })
}

const editCustomThemeOnHome = async (item) => {
  if (!item?.savedId) return
  const res = await applySavedCustomTheme(item.savedId, (uid, applyLayout) => api.customThemes.activate(uid, applyLayout), {
    includeTabBar: false,
    applyLayout: true
  })
  if (res?.homeLayoutJson) {
    try {
      setStoredHomeLayout(JSON.parse(res.homeLayoutJson))
    } catch (_) {}
  }
  try {
    uni.setStorageSync('overview_pending_edit_theme_v1', JSON.stringify({ id: item.savedId, name: item.name || '我的主题' }))
    uni.setStorageSync('overview_pending_dress_v1', '1')
  } catch (_) {}
  uni.switchTab({ url: '/pages/overview/index' })
}

const confirmDeleteCustomTheme = (item) => {
  if (!item?.savedId) return
  uni.showModal({
    title: '删除个性化主题',
    content: `确认删除「${item.name}」吗？删除后无法恢复。`,
    confirmColor: '#ef4444',
    success: async (res) => {
      if (!res.confirm) return
      await deleteSavedCustomTheme(item.savedId, (uid) => api.customThemes.remove(uid), { includeTabBar: false })
      uni.showToast({ title: '已删除', icon: 'none' })
    }
  })
}

const sectionMode = ref('official')
const officialCategoryFilter = ref('all')
const skinSubFilter = ref('all')
const userPickedSection = ref(false)
const pendingSkinTarget = ref(null)
const lightCount = APP_THEMES.filter((t) => !t.isDark).length
const darkCount = APP_THEMES.filter((t) => t.isDark).length

const styleCategoryKeys = computed(() => new Set(officialCategories.value.map((c) => c.key)))

watch(styleCategoryKeys, (keys) => {
  if (officialCategoryFilter.value !== 'all' && !keys.has(officialCategoryFilter.value)) {
    officialCategoryFilter.value = 'all'
  }
})

watch(maintenanceMode, (inMaintenance) => {
  if (inMaintenance && !userPickedSection.value && sectionMode.value === 'official') {
    sectionMode.value = 'skin'
  }
})

const resolveInitialSection = () => {
  if (userPickedSection.value) return
  if (maintenanceMode.value || !officialThemes.value.length) {
    sectionMode.value = themeKey.value === 'custom' && activeSavedThemeId.value && !isOfficialThemeKey(activeSavedThemeId.value) ? 'mine' : 'skin'
    return
  }
  if (activeOfficialPreview.value) {
    sectionMode.value = 'official'
  } else if (themeKey.value === 'custom' && activeSavedThemeId.value) {
    sectionMode.value = 'mine'
  } else if (themeKey.value !== 'custom') {
    sectionMode.value = 'skin'
  } else {
    sectionMode.value = 'official'
  }
}

const sectionTabs = computed(() => [
  { value: 'official', label: '精品装扮', count: officialThemes.value.length },
  { value: 'skin', label: '纯净皮肤', count: APP_THEMES.length },
  { value: 'mine', label: '我的主题', count: savedCustomThemes.value.length }
])

const currentSectionHint = computed(() => {
  if (sectionMode.value === 'official') {
    return entitlements.value.unlimited
      ? '含专属首页卡片排布与贴图 · 你已开启免限畅享，也可点「送同款」赠好友体验'
      : '含专属首页卡片排布与贴图 · 标有「免费」直接用，其余 1 张券永久解锁'
  }
  if (sectionMode.value === 'skin') {
    return '仅切换全站配色与卡片质感，保留你的首页布局排布'
  }
  if (entitlements.value.unlimited) {
    return `专属免限可存 ${entitlements.value.maxSlots} 套个性主题，删除旧主题可释放名额`
  }
  return `免费 ${entitlements.value.freeSlots} 套，每邀 1 位新好友加 1 套我的主题位置（封顶 ${entitlements.value.capSlots} 套）`
})

const subFilterTabs = computed(() => {
  if (sectionMode.value === 'official') {
    if (!officialThemes.value.length) return []
    return [
      { value: 'all', label: `全部 ${officialThemes.value.length}` },
      ...officialCategories.value.map((cat) => {
        const count = officialThemes.value.filter((o) => o.categoryKey === cat.key).length
        return {
          value: cat.key,
          label: count > 0 ? `${cat.label} ${count}` : cat.label
        }
      })
    ]
  }
  if (sectionMode.value === 'skin') {
    return [
      { value: 'all', label: `全部 ${APP_THEMES.length}` },
      { value: 'light', label: `浅色意境 ${lightCount}` },
      { value: 'dark', label: `暗夜玻璃 ${darkCount}` }
    ]
  }
  return []
})

const activeSubFilter = computed(() => (sectionMode.value === 'official' ? officialCategoryFilter.value : skinSubFilter.value))

const selectSectionMode = (mode) => {
  userPickedSection.value = true
  sectionMode.value = mode
  const targetSub = mode === 'official' ? officialCategoryFilter.value : skinSubFilter.value
  if (mode !== 'mine') {
    centerFilterTab(`theme-filter-${targetSub}`)
  }
}

const selectSubFilter = (val) => {
  if (sectionMode.value === 'official') {
    officialCategoryFilter.value = val
  } else if (sectionMode.value === 'skin') {
    skinSubFilter.value = val
  }
  centerFilterTab(`theme-filter-${val}`)
}

const filteredThemes = computed(() => {
  if (sectionMode.value === 'official') {
    if (officialCategoryFilter.value === 'all') return officialThemes.value
    return officialThemes.value.filter((o) => o.categoryKey === officialCategoryFilter.value)
  }
  if (sectionMode.value === 'mine') {
    return savedCustomThemes.value
  }
  if (skinSubFilter.value === 'light') return APP_THEMES.filter((t) => !t.isDark)
  if (skinSubFilter.value === 'dark') return APP_THEMES.filter((t) => t.isDark)
  return APP_THEMES
})

const isThemeItemActive = (item) => {
  if (!item) return false
  if (item.isOfficialPack) {
    return themeKey.value === 'custom' && activeSavedThemeId.value === item.key
  }
  if (item.isCustomSaved) {
    return themeKey.value === 'custom' && activeSavedThemeId.value === item.savedId
  }
  return item.key === themeKey.value
}

const applyPureSkinDirect = async (item, { clearBackgrounds = false } = {}) => {
  if (!item) return
  if (clearBackgrounds) {
    const cleanedLayout = stripHomeLayoutBackgrounds(getStoredHomeLayout())
    setStoredHomeLayout(cleanedLayout)
    api.auth.updateHomeLayout(JSON.stringify(cleanedLayout)).catch(() => {})
  }
  await selectTheme(item.key, (k) => api.auth.updateTheme(k), { includeTabBar: false })
  const skin = setActiveCategorySkin(buildCategorySkinForBuiltInTheme(item))
  api.auth.updateCategorySkin(serializeCategorySkin(skin)).catch(() => {})
  trackEvent('theme_applied', { page: 'theme', props: { themeKey: item.key, themeType: 'pure' } })
  uni.showToast({
    title: clearBackgrounds ? `已切换「${item.name}」并清除背景图` : `已切换「${item.name}」`,
    icon: 'none'
  })
}

const confirmSwitchPureSkin = async (keepBackgrounds) => {
  const target = pendingSkinTarget.value
  pendingSkinTarget.value = null
  if (!target) return
  await applyPureSkinDirect(target, { clearBackgrounds: !keepBackgrounds })
}

const applyOfficialPackBundle = async (item, alreadyActive = false) => {
  const bundle = buildOfficialThemeBundle(item.key)
  if (!bundle) return
  await saveCustomTheme(bundle.customTheme, (jsonStr, activate) => api.auth.updateCustomTheme(jsonStr, activate), { includeTabBar: false, activate: true })
  const normalizedLayout = setStoredHomeLayout(bundle.homeLayout)
  api.auth.updateHomeLayout(JSON.stringify(normalizedLayout)).catch(() => {})
  const packSkin = setActiveCategorySkin(buildCategorySkinForOfficialPack(bundle.pack))
  api.auth.updateCategorySkin(serializeCategorySkin(packSkin)).catch(() => {})
  trackEvent('theme_applied', { page: 'theme', props: { themeKey: item.key, themeType: 'official' } })
  uni.showToast({
    title: alreadyActive ? `已刷新「${item.name}」最新装扮 ✨` : `已换上整套「${item.name}」✨`,
    icon: 'none'
  })
}

const confirmUnlockAndApplyPack = async () => {
  const target = pendingUnlockPack.value
  if (!target || unlockingPack.value) return
  unlockingPack.value = true
  try {
    const nextEnt = await api.themeEntitlements.unlock(target.key)
    hydrateThemeEntitlements(nextEnt, { persist: true })
    pendingUnlockPack.value = null
    await applyOfficialPackBundle(target, false)
  } catch (_) {
  } finally {
    unlockingPack.value = false
  }
}

const openReferralModal = async () => {
  refreshClientEnv()
  if (!isRealUser.value) return
  referralListVisible.value = true
  try {
    const list = await api.themeEntitlements.referrals()
    referralRecords.value = Array.isArray(list) ? list : []
  } catch (_) {
    referralRecords.value = []
  }
}

const formatReferralScene = (scene) => {
  if (scene === 'theme') return '通过同款装扮加入'
  if (scene === 'book') return '通过共享账本加入'
  if (scene === 'calculator') return '通过分账邀请加入'
  return '通过好友分享加入'
}

const formatReferralTime = (ts) => {
  if (!ts) return ''
  const d = new Date(Number(ts))
  if (Number.isNaN(d.getTime())) return ''
  return `${d.getMonth() + 1}/${d.getDate()}`
}

const onPickTheme = async (item) => {
  if (!item) return
  const alreadyActive = isThemeItemActive(item)
  if (item.isOfficialPack) {
    if (!checkPackUnlocked(item)) {
      pendingUnlockPack.value = item
      return
    }
    await applyOfficialPackBundle(item, alreadyActive)
    return
  }
  if (alreadyActive) return
  if (item.isCustomSaved && item.savedId) {
    const res = await applySavedCustomTheme(
      item.savedId,
      (uid, applyLayout, applyCategorySkin) => api.customThemes.activate(uid, applyLayout, applyCategorySkin),
      {
        includeTabBar: false,
        applyLayout: true,
        applyCategorySkin: true
      }
    )
    if (res?.homeLayoutJson) {
      try {
        setStoredHomeLayout(JSON.parse(res.homeLayoutJson))
      } catch (_) {}
    }
    if (res?.saved) {
      const nextSkin = setActiveCategorySkin(buildCategorySkinForCustomTheme(res.saved))
      if (!res.saved.includeCategorySkin) {
        api.auth.updateCategorySkin(serializeCategorySkin(nextSkin)).catch(() => {})
      }
    }
    if (res?.applied) {
      trackEvent('theme_applied', { page: 'theme', props: { themeKey: String(item.savedId), themeType: 'custom' } })
      uni.showToast({
        title: res.homeLayoutJson ? `已切换整套主题「${res.applied.name}」` : `已切换「${res.applied.name}」`,
        icon: 'none'
      })
    }
    return
  }
  // 切换至纯净皮肤：若当前首页布局带有背景图（如从精品装扮或带贴图布局切回），
  // 首页布局和排布不动，仅弹窗请用户确认是否保留背景图
  if (hasHomeLayoutBackgroundImages(getStoredHomeLayout())) {
    pendingSkinTarget.value = item
    return
  }
  await applyPureSkinDirect(item, { clearBackgrounds: false })
}

onShow(async () => {
  refreshClientEnv()
  syncChrome(false)
  resolveInitialSection()
  if (sectionMode.value !== 'mine') {
    centerFilterTab(`theme-filter-${activeSubFilter.value}`)
  }
  await Promise.all([
    syncSavedCustomThemes(() => api.customThemes.listSilent()),
    syncOfficialThemeCatalog(() => api.officialThemes.catalog()),
    syncThemeEntitlements(() => api.themeEntitlements.getSilent(), { force: true })
  ])
  trackEvent('page_view', { page: 'theme' })
  resolveInitialSection()
  const newInvites = consumeNewInviteArrivalDelta(entitlements.value)
  if (newInvites > 0 && isRealUser.value) {
    uni.showToast({
      title: entitlements.value.unlimited
        ? `🎉 ${newInvites} 位新好友已加入并领券！`
        : `🎉 ${newInvites} 位新好友已加入！+${newInvites} 张装扮券，多 ${newInvites} 套我的主题位置`,
      icon: 'none',
      duration: 2600
    })
  }
})

onShareAppMessage((event) => {
  const ds = event?.target?.dataset || {}
  const packKey = ds.packKey || pendingUnlockPack.value?.key || ''
  const matchedPack = packKey ? officialThemes.value.find((p) => p.key === packKey) : null
  trackEvent('invite_action', {
    page: 'theme',
    props: { step: 'share', target: 'theme', packKey: matchedPack?.key || '' }
  })
  if (matchedPack) {
    return {
      title: `送你一套「${matchedPack.name}」记账首页，点开领同款 ✨`,
      path: buildInviteSharePath('/pages/overview/index', { scene: 'theme', packKey: matchedPack.key }),
      imageUrl: matchedPack.posterThumb || ''
    }
  }
  return {
    title: '送你一张精品记账首页装扮券，点开领好看皮肤 ✨',
    path: buildInviteSharePath('/pages/overview/index', { scene: 'theme' }),
    imageUrl: officialThemes.value[0]?.posterThumb || ''
  }
})

onShareTimeline(() => ({
  title: '小脑瓜记账分账 · 把记账首页装扮成喜欢的模样 ✨'
}))
</script>

<style lang="scss" scoped>
.container {
  width: 100%;
  max-width: 100vw;
  min-height: 100vh;
  padding: 0 24rpx calc(60rpx + env(safe-area-inset-bottom));
  box-sizing: border-box;
  overflow-x: hidden;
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
.cb-actions {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8rpx;
  flex-shrink: 0;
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
  flex: 1;
  min-width: 0;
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
  transition:
    background 0.18s ease,
    color 0.18s ease;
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
  width: 100%;
  margin: 0 0 18rpx;
  white-space: nowrap;
  box-sizing: border-box;
}
.filter-bar {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  padding: 2rpx 4rpx;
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

.entitlement-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
  padding: 18rpx 22rpx;
  margin-bottom: 16rpx;
  border-radius: 24rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.9));
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(90, 124, 154, 0.08));
}
.ent-left {
  flex: 1;
  min-width: 0;
}
.ent-title-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
  flex-wrap: wrap;
}
.ent-vip-tag {
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 20rpx;
  font-weight: 800;
}
.ent-ticket-txt {
  font-size: 25rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.ent-dot {
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.ent-slot-txt {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.ent-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.35;
}
.ent-share-btn {
  flex-shrink: 0;
  margin: 0;
  padding: 0 22rpx;
  height: 60rpx;
  line-height: 60rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 22rpx;
  font-weight: 800;
}
.ent-share-btn::after {
  border: none;
}

.section-quota-wrap {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  flex-shrink: 0;
}
.section-expand-btn {
  margin: 0;
  padding: 0 14rpx;
  height: 40rpx;
  line-height: 40rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 19rpx;
  font-weight: 800;
}
.section-expand-btn::after {
  border: none;
}

.tile-lock-tag {
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.72);
  color: #ffffff;
  font-size: 18rpx;
  font-weight: 800;
}
.tile-gift-btn {
  position: absolute;
  left: 12rpx;
  bottom: 12rpx;
  z-index: 3;
  margin: 0;
  padding: 0 16rpx;
  height: 42rpx;
  line-height: 42rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.58);
  color: #ffffff;
  font-size: 19rpx;
  font-weight: 700;
  backdrop-filter: blur(6px);
}
.tile-gift-btn::after {
  border: none;
}

.unlock-modal .um-hero {
  position: relative;
  height: 290rpx;
  border-radius: 24rpx;
  overflow: hidden;
  margin-bottom: 18rpx;
}
.um-poster {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}
.um-scrim {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.28) 0%, rgba(15, 23, 42, 0) 45%, rgba(15, 23, 42, 0.2) 100%);
}
.um-badges {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16rpx;
}
.um-cat {
  padding: 5rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.9);
  color: #1e293b;
  font-size: 20rpx;
  font-weight: 800;
}
.um-lock-pill {
  padding: 5rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.72);
  color: #ffffff;
  font-size: 20rpx;
  font-weight: 700;
}
.um-fab {
  position: absolute;
  right: 16rpx;
  bottom: 16rpx;
  z-index: 2;
  width: 76rpx;
  height: 76rpx;
  border-radius: 50%;
  padding: 8rpx;
  box-shadow: 0 8rpx 20rpx rgba(15, 23, 42, 0.24);
  display: flex;
  align-items: center;
  justify-content: center;
}
.um-fab-img {
  width: 100%;
  height: 100%;
}
.um-name {
  display: block;
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.um-tagline {
  display: block;
  margin: 6rpx 0 22rpx;
  font-size: 22rpx;
  line-height: 1.45;
  color: var(--theme-text-muted, #7a93aa);
}
.um-native-btn {
  width: 100%;
  margin: 0;
  text-align: left;
  line-height: 1.35;
}
.um-native-btn::after {
  border: none;
}

.ref-head {
  margin-bottom: 18rpx;
}
.ref-list {
  max-height: 420rpx;
  margin-bottom: 20rpx;
}
.ref-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
  padding: 18rpx 0;
  border-bottom: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.12));
}
.ref-row-left {
  flex: 1;
  min-width: 0;
}
.ref-name {
  display: block;
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.ref-meta {
  display: block;
  margin-top: 4rpx;
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.ref-reward {
  flex-shrink: 0;
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 20rpx;
  font-weight: 800;
}
.ref-empty {
  padding: 44rpx 12rpx;
  text-align: center;
  font-size: 23rpx;
  color: var(--theme-text-muted, #7a93aa);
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
.skin-modal-backdrop {
  position: absolute;
  inset: 0;
  z-index: 1;
}
.skin-modal {
  position: relative;
  z-index: 2;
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
