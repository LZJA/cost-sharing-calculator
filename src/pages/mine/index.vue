<template>
  <page-meta :page-style="(booksSheetVisible || avatarSheetVisible || renameVisible || Boolean(pendingUnlockPack)) ? 'overflow: hidden;' : ''" />
  <view class="container" :class="themeClass" :style="themeStyle">
    <view class="status-bar" :style="{ height: statusBarHeight + 'px' }"></view>
    <view class="top-spacer" :style="{ height: topSpacerHeight + 'px' }"></view>

    <!-- 开放留白杂志风 · 个人头部（无外框、无隐私开关、无 ID/应用名） -->
    <view class="profile-hero">
      <view class="avatar-ring" @tap="openAvatarSheet">
        <AppAvatar
          :src="account?.avatar"
          :name="account?.displayName || '我'"
          :size="140"
          radius="999rpx"
          :bg="theme.accent"
          :color="theme.accentText"
          :font-size="56"
          fallback="我"
        />
        <view class="avatar-edit-dot">
          <AppIcon name="edit" color="#334155" :size="20" raw-color />
        </view>
      </view>

      <view class="name-row" @tap="openRenameModal">
        <text class="hero-name">{{ account?.displayName || '微信用户' }}</text>
        <view class="name-edit-ic">
          <AppIcon name="edit" :color="theme.textMuted" :size="22" />
        </view>
      </view>

      <view v-if="isDefaultWechatName" class="sync-nickname-pill" @tap="openRenameModal">
        <text>点此一键同步微信昵称 ›</text>
      </view>

      <text class="hero-stats">{{ statsLineText }}</text>
    </view>

    <!-- 外观主题 · 轻盈同色系封面卡 -->
    <view class="theme-hero-card" :style="themeHeroCardStyle" @tap="openThemeCenter">
      <view class="th-glow" :style="{ background: themeHeroGlow }"></view>

      <view class="th-top">
        <view class="th-pill">
          <text>外观主题</text>
        </view>
        <view class="th-all">
          <text>全部 {{ totalThemeCount }} 套</text>
          <AppIcon name="chevron-right" :color="theme.accentSolid" :size="22" />
        </view>
      </view>

      <text class="th-title">{{ theme.name }} · {{ themeModeLabel }}</text>
      <text class="th-sub"
        >{{ officialThemes.length }} 套风格整套 · {{ APP_THEMES.length }} 套预设皮肤{{
          savedCustomThemes.length ? ` · ${savedCustomThemes.length} 套个性定制` : ''
        }}</text
      >

      <scroll-view
        class="th-swatch-scroll"
        scroll-x
        scroll-with-animation
        :scroll-left="themeScrollLeft"
        :show-scrollbar="false"
        @scroll="onThemeScroll"
        @tap.stop
      >
        <view class="th-swatches-row">
          <view
            v-for="(item, idx) in quickThemes"
            :key="item.key"
            :id="'th-sw-' + idx"
            class="th-swatch"
            :class="{
              active: isQuickThemeActive(item),
              official: item.isOfficialPack
            }"
            :style="{ background: item.bg }"
            @tap.stop="handleQuickSelectTheme(item, idx)"
          >
            <image v-if="item.isOfficialPack && item.posterThumb" class="th-swatch-poster" :src="item.posterThumb" mode="aspectFill" lazy-load webp />
            <view v-if="item.isOfficialPack" class="th-swatch-badge">
              <text>精品</text>
            </view>
            <view v-else class="th-swatch-bar" :style="{ background: item.cardBg }"></view>
            <view v-if="isQuickThemeActive(item)" class="th-swatch-check" :style="{ background: theme.accentSolid }">
              <AppIcon name="check" :color="theme.accentText || '#ffffff'" :size="15" raw-color />
            </view>
          </view>

          <!-- 末尾轻引导：直达完整主题商店探索更多精品主题 -->
          <view class="th-swatch th-swatch-more" @tap.stop="openThemeCenter">
            <AppIcon name="sparkles" :color="theme.accentSolid" :size="24" raw-color />
            <text class="th-swatch-more-txt">
              {{ lockedOfficialCount > 0 ? `+${lockedOfficialCount} 精品 ›` : '更多主题 ›' }}
            </text>
          </view>
        </view>
      </scroll-view>
    </view>

    <!-- 2×2 轻瓷砖网格（仅展示现有功能，后续扩展自动顺延成 3×2） -->
    <view class="tile-grid">
      <view class="menu-tile" @tap="openHomeDressUp">
        <view class="tile-top">
          <view class="tile-ic" :style="tileIconStyle('violet')">
            <AppIcon name="grid" :color="theme.isDark ? '#c4b5fd' : '#7c3aed'" :size="36" raw-color />
          </view>
          <AppIcon name="chevron-right" :color="theme.textMuted" :size="26" />
        </view>
        <text class="tile-title">首页装扮</text>
        <text class="tile-sub">布局与背景贴图</text>
      </view>

      <view v-if="canManageCompanions" class="menu-tile" @tap="openBooksSheet">
        <view class="tile-top">
          <view class="tile-ic" :style="tileIconStyle('sky')">
            <AppIcon name="book" :color="theme.isDark ? '#7dd3fc' : '#0284c7'" :size="36" raw-color />
          </view>
          <AppIcon name="chevron-right" :color="theme.textMuted" :size="26" />
        </view>
        <text class="tile-title">账本与同伴</text>
        <text class="tile-sub">{{ booksSummaryText }}</text>
      </view>

      <view class="menu-tile" @tap="openCurrentWallets">
        <view class="tile-top">
          <view class="tile-ic" :style="tileIconStyle('amber')">
            <AppIcon name="wallet-purse" :color="theme.isDark ? '#fcd34d' : '#d97706'" :size="36" :stroke-width="1.9" raw-color />
          </view>
          <AppIcon name="chevron-right" :color="theme.textMuted" :size="26" />
        </view>
        <text class="tile-title">攒钱荷包</text>
        <text class="tile-sub">{{ walletSummaryText }}</text>
      </view>

      <view class="menu-tile" @tap="openCategoryManager">
        <view class="tile-top">
          <view class="tile-ic" :style="tileIconStyle('rose')">
            <AppIcon name="tag" :color="theme.isDark ? '#fda4af' : '#e11d48'" :size="36" raw-color />
          </view>
          <AppIcon name="chevron-right" :color="theme.textMuted" :size="26" />
        </view>
        <text class="tile-title">分类管理</text>
        <text class="tile-sub">类目配置与类目皮肤</text>
      </view>

      <view class="menu-tile" @tap="openBillHistory">
        <view class="tile-top">
          <view class="tile-ic" :style="tileIconStyle('emerald')">
            <AppIcon name="receipt" :color="theme.isDark ? '#6ee7b7' : '#059669'" :size="36" raw-color />
          </view>
          <AppIcon name="chevron-right" :color="theme.textMuted" :size="26" />
        </view>
        <text class="tile-title">历史分账</text>
        <text class="tile-sub">{{ calcSummaryText }}</text>
      </view>
    </view>

    <!-- 账本与同伴管理抽屉 -->
    <view v-if="booksSheetVisible && canManageCompanions" class="modal-mask ledger-sheet-root">
      <view class="modal-backdrop" @tap="booksSheetVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <view>
            <text class="sheet-title">我的账本与同伴</text>
            <text class="sheet-sub">点击账本切换记账，共享账本可管理封面与同伴</text>
          </view>
          <view class="sheet-close-ic" @tap="booksSheetVisible = false">
            <AppIcon name="x" :color="theme.textMuted" :size="28" />
          </view>
        </view>
        <scroll-view scroll-y class="books-sheet-scroll">
          <view v-if="books.length" class="books-sheet-list">
            <view
              v-for="b in books"
              :key="b.id"
              class="book-mini-row"
              :class="{ active: currentBook && String(currentBook.id) === String(b.id) }"
              @tap="switchAndOpenLedger(b)"
            >
              <view class="bm-left">
                <BookAvatar :book="b" :size="64" :icon-size="30" radius="20rpx" />
                <view class="bm-copy">
                  <view class="bm-title-row">
                    <text class="bm-name">{{ b.name }}</text>
                    <text v-if="currentBook && String(currentBook.id) === String(b.id)" class="bm-cur">当前</text>
                  </view>
                  <text class="bm-meta">
                    {{ b.personal ? '个人私密账本' : `${b.memberCount}人共记 · ${b.currentRole === 'OWNER' ? '我创建的' : '受邀加入'}` }}
                  </text>
                </view>
              </view>
              <view v-if="!b.personal" class="bm-manage" @tap.stop="openBookManage(b.id)">
                <text>管理</text>
                <AppIcon name="chevron-right" :color="theme.badgeText" :size="20" />
              </view>
            </view>
          </view>
          <view v-else class="books-empty">
            <text>暂无账本，前往记账簿创建一个吧</text>
          </view>
        </scroll-view>
      </view>
    </view>

    <!-- 更换头像弹窗 -->
    <view v-if="avatarSheetVisible" class="modal-mask ledger-sheet-root">
      <view class="modal-backdrop" @tap="avatarSheetVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <view>
            <text class="sheet-title">设置个人头像</text>
            <text class="sheet-sub">将自动同步到共享账本、统计排行与同伴列表</text>
          </view>
          <view class="sheet-close-ic" @tap="avatarSheetVisible = false">
            <AppIcon name="x" :color="theme.textMuted" :size="28" />
          </view>
        </view>
        <view class="sheet-body-inner avatar-sheet-body">
          <AppAvatar
            :src="account?.avatar"
            :name="account?.displayName || '我'"
            :size="128"
            radius="999rpx"
            :bg="theme.accent"
            :color="theme.accentText"
            :font-size="52"
            fallback="我"
          />
          <view class="avatar-actions">
            <button class="sheet-btn primary avatar-action-btn" open-type="chooseAvatar" :disabled="uploadingAvatar" @chooseavatar="onWechatChooseAvatar">
              使用微信头像
            </button>
            <button class="sheet-btn secondary avatar-action-btn" :disabled="uploadingAvatar" @tap="pickAlbumAvatar">从相册选图并裁剪</button>
            <button v-if="account?.avatar" class="avatar-clear-btn" :disabled="uploadingAvatar" @tap="clearUserAvatar">恢复默认首字头像</button>
          </view>
        </view>
      </view>
    </view>

    <!-- 修改称呼弹窗 -->
    <view v-if="renameVisible" class="modal-mask ledger-sheet-root">
      <view class="modal-backdrop" @tap="renameVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <view>
            <text class="sheet-title">修改给同伴看的名字</text>
            <text class="sheet-sub">用于共享账本与分账展示 · 点击输入框可一键填入微信昵称</text>
          </view>
          <view class="sheet-close-ic" @tap="renameVisible = false">
            <AppIcon name="x" :color="theme.textMuted" :size="28" />
          </view>
        </view>
        <form @submit="submitRename">
          <view class="sheet-body-inner">
            <input
              v-model="renameDraft"
              name="nickname"
              type="nickname"
              class="form-row-input"
              maxlength="40"
              placeholder="点此一键填入微信昵称，或手动输入"
              focus
              @blur="onRenameNicknameSync"
              @change="onRenameNicknameSync"
            />
          </view>
          <view class="sheet-footer">
            <button class="sheet-btn secondary" @tap="renameVisible = false">取消</button>
            <button class="sheet-btn primary" form-type="submit" :loading="savingName" :disabled="savingName">保存名字</button>
          </view>
        </form>
      </view>
    </view>

    <!-- 点击未解锁精品主题时的实景小窗预览与用券解锁/送同款引导 -->
    <view v-if="pendingUnlockPack" class="modal-mask ledger-sheet-root">
      <view class="modal-backdrop" @tap.stop="pendingUnlockPack = null" @touchmove.stop.prevent></view>
      <view class="modal-sheet mine-unlock-sheet" @tap.stop>
        <ThemeHomePreview :pack-key="pendingUnlockPack.key" :category-label="pendingUnlockPack.category" lock-badge="🔒 1张券永久解锁" :height="500" />
        <text class="mine-unlock-title">{{ pendingUnlockPack.name }}</text>
        <text class="mine-unlock-sub">{{ pendingUnlockPack.tagline }} · 含整套首页卡片布局与贴图</text>
        <view class="mine-unlock-actions">
          <button
            v-if="entitlements.tickets > 0"
            class="sheet-btn primary mine-unlock-btn"
            :loading="unlockingPack"
            :disabled="unlockingPack"
            @tap="confirmUnlockMinePack"
          >
            使用 1 张兑换券永久解锁并换上（余 {{ entitlements.tickets }} 张）
          </button>
          <button
            v-if="canManageCompanions"
            class="sheet-btn mine-unlock-btn"
            :class="entitlements.tickets > 0 ? 'secondary' : 'primary'"
            open-type="share"
            :data-pack-key="pendingUnlockPack.key"
          >
            送好友同款装扮 · 双方各得 1 张券
          </button>
          <view class="mine-unlock-cancel" @tap="pendingUnlockPack = null">
            <text>先看看别的</text>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { onShareAppMessage, onShareTimeline, onShow } from '@dcloudio/uni-app'
import api from '@/api/costSharingApi.js'
import AppAvatar from '@/components/AppAvatar/AppAvatar.vue'
import AppIcon from '@/components/AppIcon/AppIcon.vue'
import BookAvatar from '@/components/BookAvatar/BookAvatar.vue'
import ThemeHomePreview from '@/components/ThemeHomePreview/ThemeHomePreview.vue'
import { navigationLayout } from '@/utils/navigation.js'
import { useRealWeChatUser } from '@/utils/clientEnv.js'
import { buildInviteSharePath, useThemeEntitlements } from '@/utils/referral.js'
import { useScrollCenter } from '@/utils/scrollCenter.js'
import { setStoredHomeLayout } from '@/utils/homeLayout.js'
import { buildOfficialThemeBundle, isOfficialThemeKey, useOfficialThemeCatalog } from '@/utils/officialThemes.js'
import { chooseCardBackground, deleteFromCloud, uploadImageWithCompress } from '@/utils/uploadImage.js'
import { resolveActiveLedgerBook, setActiveLedgerBookId } from '@/utils/ledger.js'
import { APP_THEMES, hexToRgb, hydrateThemeFromAccount, useAppTheme } from '@/utils/theme.js'
import {
  buildCategorySkinForBuiltInTheme,
  buildCategorySkinForCustomTheme,
  buildCategorySkinForOfficialPack,
  hydrateCategorySkinFromAccount,
  serializeCategorySkin,
  setActiveCategorySkin
} from '@/utils/categorySkin.js'

const {
  theme,
  themeKey,
  savedCustomThemes,
  activeSavedThemeId,
  themeClass,
  themeStyle,
  syncChrome,
  selectTheme,
  saveCustomTheme,
  syncSavedCustomThemes,
  applySavedCustomTheme
} = useAppTheme()

const { previews: officialThemes, syncOfficialThemeCatalog } = useOfficialThemeCatalog()
const { entitlements, checkPackUnlocked, syncThemeEntitlements, hydrateThemeEntitlements } = useThemeEntitlements()
const { canManageCompanions, refreshClientEnv } = useRealWeChatUser()

const pendingUnlockPack = ref(null)
const unlockingPack = ref(false)

const { scrollLeft: themeScrollLeft, onScroll: onThemeScroll, centerById: centerThemeSwatchById } = useScrollCenter('.th-swatch-scroll')

const statusBarHeight = ref(20)
const navHeight = ref(44)

const account = ref(null)
const books = ref([])
const calculators = ref([])
const walletCount = ref(0)

const booksSheetVisible = ref(false)
const renameVisible = ref(false)
const renameDraft = ref('')
const savingName = ref(false)
const avatarSheetVisible = ref(false)
const uploadingAvatar = ref(false)

const topSpacerHeight = computed(() => Math.max(24, Math.round(navHeight.value * 0.65)))

const currentBook = computed(() => resolveActiveLedgerBook(books.value))
const activeCalcCount = computed(() => (calculators.value || []).filter((c) => !c?.archived).length)

const statsLineText = computed(() => {
  if (!account.value?.id) return '同步记账数据中…'
  const entries = Number(account.value.ledgerEntryCount || 0)
  if (account.value.ledgerDaysCount != null) {
    return `坚持 ${Number(account.value.ledgerDaysCount || 0)} 天 · 累计 ${entries} 笔`
  }
  return `已累计记账 ${entries} 笔`
})

const themeModeLabel = computed(() => {
  if (themeKey.value === 'custom') {
    const official = officialThemes.value.find((o) => o.key === activeSavedThemeId.value)
    if (official) return official.category || '风格主题'
    return activeSavedThemeId.value ? '我的个性' : '自由调色'
  }
  return theme.value?.isDark ? '暗夜玻璃' : '意境皮肤'
})

const themeHeroCardStyle = computed(() => {
  const { r, g, b } = hexToRgb(theme.value?.accentSolid || '#ff6b9d')
  if (theme.value?.isDark) {
    return {
      background: `linear-gradient(145deg, rgba(${r}, ${g}, ${b}, 0.16) 0%, var(--theme-card-bg, rgba(22, 30, 50, 0.84)) 62%)`
    }
  }
  return {
    background: `linear-gradient(145deg, rgba(255, 255, 255, 0.94) 0%, rgba(255, 255, 255, 0.84) 55%, rgba(${r}, ${g}, ${b}, 0.11) 100%)`
  }
})

const themeHeroGlow = computed(() => {
  const { r, g, b } = hexToRgb(theme.value?.accentSolid || '#ff6b9d')
  const alpha = theme.value?.isDark ? 0.22 : 0.14
  return `radial-gradient(circle, rgba(${r}, ${g}, ${b}, ${alpha}) 0%, rgba(${r}, ${g}, ${b}, 0) 70%)`
})

const totalThemeCount = computed(() => officialThemes.value.length + APP_THEMES.length + savedCustomThemes.value.length)

const unlockedOfficialThemes = computed(() => (officialThemes.value || []).filter((item) => checkPackUnlocked(item)))
const lockedOfficialCount = computed(() => Math.max(0, (officialThemes.value || []).length - unlockedOfficialThemes.value.length))

const quickThemes = computed(() => {
  const saved = savedCustomThemes.value || []
  const availableOfficial = unlockedOfficialThemes.value
  if (themeKey.value === 'custom' && !activeSavedThemeId.value && theme.value) {
    return [theme.value, ...availableOfficial, ...saved, ...APP_THEMES]
  }
  return [...availableOfficial, ...saved, ...APP_THEMES]
})

const isQuickThemeActive = (item) => {
  if (!item) return false
  if (item.isOfficialPack) {
    return themeKey.value === 'custom' && activeSavedThemeId.value === item.key
  }
  if (item.isCustomSaved) {
    return themeKey.value === 'custom' && activeSavedThemeId.value === item.savedId
  }
  return item.key === themeKey.value
}

const centerActiveThemeSwatch = () => {
  const idx = quickThemes.value.findIndex((t) => isQuickThemeActive(t))
  if (idx >= 0) centerThemeSwatchById(`th-sw-${idx}`)
}

const booksSummaryText = computed(() => {
  const count = books.value.length
  if (!count) return '个人与共享账本'
  const curName = currentBook.value?.name || books.value[0]?.name || '个人账本'
  return count > 1 ? `${curName}等 ${count} 本` : `${curName} · 1 本`
})

const walletSummaryText = computed(() => {
  if (walletCount.value > 0) return `${walletCount.value} 个目标荷包`
  return '创建专属存钱目标'
})

const calcSummaryText = computed(() => {
  if (activeCalcCount.value > 0) return `${activeCalcCount.value} 个分账记录`
  return 'AA 账单与收款记录'
})

const TILE_PALETTES = {
  violet: { lightBg: '#f3eefe', darkBg: 'rgba(139, 92, 246, 0.22)' },
  sky: { lightBg: '#e8f4fe', darkBg: 'rgba(56, 189, 248, 0.2)' },
  amber: { lightBg: '#fef5df', darkBg: 'rgba(245, 158, 11, 0.2)' },
  rose: { lightBg: '#fff0f4', darkBg: 'rgba(244, 63, 94, 0.22)' },
  emerald: { lightBg: '#e6f8ef', darkBg: 'rgba(16, 185, 129, 0.2)' }
}

const tileIconStyle = (tone) => {
  const p = TILE_PALETTES[tone] || TILE_PALETTES.violet
  return { background: theme.value?.isDark ? p.darkBg : p.lightBg }
}

const refreshData = async () => {
  try {
    const [me, bookList, calcList] = await Promise.all([
      api.auth.me().catch(() => null),
      api.ledger.books().catch(() => []),
      api.calculator.getAll().catch(() => []),
      syncSavedCustomThemes(() => api.customThemes.listSilent())
    ])
    if (me) {
      account.value = me
      hydrateThemeFromAccount(me)
      hydrateCategorySkinFromAccount(me)
      centerActiveThemeSwatch()
    }
    books.value = Array.isArray(bookList) ? bookList : []
    calculators.value = Array.isArray(calcList) ? calcList : []
    const active = resolveActiveLedgerBook(books.value)
    if (active?.id) {
      const wRes = await api.ledger.wallets({ bookId: active.id, includeArchived: false }).catch(() => null)
      walletCount.value = Array.isArray(wRes?.wallets) ? wRes.wallets.length : 0
    } else {
      walletCount.value = 0
    }
  } catch (_) {}
}

const applyOfficialPackBundle = async (item) => {
  const bundle = buildOfficialThemeBundle(item.key)
  if (!bundle) return
  await saveCustomTheme(bundle.customTheme, (jsonStr, activate) => api.auth.updateCustomTheme(jsonStr, activate), { includeTabBar: true, activate: true })
  const normalizedLayout = setStoredHomeLayout(bundle.homeLayout)
  api.auth.updateHomeLayout(JSON.stringify(normalizedLayout)).catch(() => {})
  const packSkin = setActiveCategorySkin(buildCategorySkinForOfficialPack(bundle.pack))
  api.auth.updateCategorySkin(serializeCategorySkin(packSkin)).catch(() => {})
  uni.showToast({ title: `已换上整套「${item.name}」✨`, icon: 'none' })
}

const confirmUnlockMinePack = async () => {
  const target = pendingUnlockPack.value
  if (!target || unlockingPack.value) return
  unlockingPack.value = true
  try {
    const nextEnt = await api.themeEntitlements.unlock(target.key)
    hydrateThemeEntitlements(nextEnt, { persist: true })
    pendingUnlockPack.value = null
    await applyOfficialPackBundle(target)
  } catch (_) {
  } finally {
    unlockingPack.value = false
  }
}

const handleQuickSelectTheme = async (item, idx) => {
  if (!item) return
  if (typeof idx === 'number') centerThemeSwatchById(`th-sw-${idx}`)
  if (item.isOfficialPack) {
    if (!checkPackUnlocked(item)) {
      pendingUnlockPack.value = item
      return
    }
    await applyOfficialPackBundle(item)
    return
  }
  if (item.isCustomSaved && item.savedId) {
    const res = await applySavedCustomTheme(
      item.savedId,
      (uid, applyLayout, applyCategorySkin) => api.customThemes.activate(uid, applyLayout, applyCategorySkin),
      {
        includeTabBar: true,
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
      uni.showToast({
        title: res.homeLayoutJson ? `已切换整套「${res.applied.name}」` : `已切换「${res.applied.name}」`,
        icon: 'none'
      })
    }
    return
  }
  if (item.key === 'custom') {
    openThemeCenter()
    return
  }
  const applied = await selectTheme(item.key, (k) => api.auth.updateTheme(k), { includeTabBar: true })
  const skin = setActiveCategorySkin(buildCategorySkinForBuiltInTheme(applied))
  api.auth.updateCategorySkin(serializeCategorySkin(skin)).catch(() => {})
  uni.showToast({ title: `已切换「${applied.name}」`, icon: 'none' })
}

const openAvatarSheet = () => {
  avatarSheetVisible.value = true
}

const uploadAndSaveUserAvatar = async (tempFilePath) => {
  if (!tempFilePath || uploadingAvatar.value) return
  uploadingAvatar.value = true
  try {
    const oldAvatar = account.value?.avatar || ''
    const { fileID } = await uploadImageWithCompress(tempFilePath, {
      folder: 'user-avatars',
      slot: 'avatar',
      quality: 78,
      needCompress: true
    })
    account.value = await api.auth.updateAvatar(fileID)
    avatarSheetVisible.value = false
    if (oldAvatar && oldAvatar !== fileID) {
      deleteFromCloud(oldAvatar).catch(() => {})
    }
    uni.showToast({ title: '头像已更新', icon: 'success' })
  } catch (err) {
    console.error('更新个人头像失败', err)
    uni.showToast({ title: err?.message || '更新头像失败，请重试', icon: 'none' })
  } finally {
    uploadingAvatar.value = false
  }
}

const onWechatChooseAvatar = (e) => {
  const url = e?.detail?.avatarUrl
  if (!url) return
  uploadAndSaveUserAvatar(url)
}

const pickAlbumAvatar = () => {
  avatarSheetVisible.value = false
  chooseCardBackground({
    cardType: 'user-avatar',
    cropWidth: 400,
    cropHeight: 400,
    onDirectSelected: (tempPath) => uploadAndSaveUserAvatar(tempPath)
  })
}

const setCardBackground = async (tempFilePath, cardType = '') => {
  if (!tempFilePath) return
  if (cardType === 'user-avatar') {
    await uploadAndSaveUserAvatar(tempFilePath)
  }
}

const clearUserAvatar = async () => {
  if (uploadingAvatar.value) return
  uploadingAvatar.value = true
  try {
    const oldAvatar = account.value?.avatar || ''
    account.value = await api.auth.updateAvatar('')
    avatarSheetVisible.value = false
    if (oldAvatar) {
      deleteFromCloud(oldAvatar).catch(() => {})
    }
    uni.showToast({ title: '已恢复默认头像', icon: 'success' })
  } catch (err) {
    uni.showToast({ title: err?.message || '操作失败', icon: 'none' })
  } finally {
    uploadingAvatar.value = false
  }
}

defineExpose({ setCardBackground })

const isDefaultWechatName = computed(() => {
  if (!account.value) return false
  const name = (account.value.displayName || '').trim()
  return !name || name === '微信用户'
})

const openRenameModal = () => {
  const current = (account.value?.displayName || '').trim()
  renameDraft.value = current === '微信用户' ? '' : current
  renameVisible.value = true
}

const onRenameNicknameSync = (e) => {
  const value = e?.detail?.value
  if (typeof value === 'string' && value !== renameDraft.value) {
    renameDraft.value = value
  }
}

const submitRename = async (e) => {
  if (savingName.value) return
  const formValue = e?.detail?.value?.nickname
  if (typeof formValue === 'string') {
    renameDraft.value = formValue
  }
  const trimmed = renameDraft.value.trim()
  if (!trimmed) {
    uni.showToast({ title: '请填写名字', icon: 'none' })
    return
  }
  savingName.value = true
  try {
    account.value = await api.auth.rename(trimmed)
    renameVisible.value = false
    uni.showToast({ title: '已保存', icon: 'success' })
  } catch (_) {
  } finally {
    savingName.value = false
  }
}

const openThemeCenter = () => uni.navigateTo({ url: '/subpackages/manage/theme/index' })
const openCategoryManager = () => {
  const b = currentBook.value
  const query = b?.id ? `?bookId=${b.id}` : ''
  uni.navigateTo({ url: `/subpackages/manage/category/index${query}` })
}

const openBillHistory = () => uni.navigateTo({ url: '/subpackages/manage/billList/index' })

const openHomeDressUp = () => {
  try {
    uni.setStorageSync('overview_pending_dress_v1', '1')
  } catch (_) {}
  uni.switchTab({ url: '/pages/overview/index' })
}

const openBooksSheet = () => {
  refreshClientEnv()
  if (!canManageCompanions.value) return
  booksSheetVisible.value = true
}

const openCurrentWallets = async () => {
  const b = currentBook.value
  if (!b?.id) {
    uni.switchTab({ url: '/pages/ledger/index' })
    return
  }
  try {
    const res = await api.ledger.wallets({ bookId: b.id, includeArchived: false })
    const first = res?.wallets?.[0]
    if (first?.id) {
      uni.navigateTo({ url: `/subpackages/manage/wallet/detail?id=${first.id}&bookId=${b.id}` })
    } else {
      uni.navigateTo({ url: `/subpackages/manage/wallet/detail?mode=create&bookId=${b.id}` })
    }
  } catch (_) {
    uni.navigateTo({ url: `/subpackages/manage/wallet/detail?mode=create&bookId=${b.id}` })
  }
}

const switchAndOpenLedger = (b) => {
  if (!b?.id) return
  booksSheetVisible.value = false
  setActiveLedgerBookId(b.id)
  uni.switchTab({ url: '/pages/ledger/index' })
}

const openBookManage = (bookId) => {
  refreshClientEnv()
  booksSheetVisible.value = false
  if (!canManageCompanions.value || !bookId) return
  uni.navigateTo({ url: `/subpackages/manage/ledgerMembers/index?bookId=${bookId}` })
}

onMounted(() => {
  const applyLayout = (info) => {
    let capsule
    const hasSystemMenu = typeof wx !== 'undefined'
    try {
      if (typeof uni.getMenuButtonBoundingClientRect === 'function') capsule = uni.getMenuButtonBoundingClientRect()
      else if (hasSystemMenu && typeof wx.getMenuButtonBoundingClientRect === 'function') capsule = wx.getMenuButtonBoundingClientRect()
    } catch (_) {}
    const layout = navigationLayout(info, capsule, hasSystemMenu)
    statusBarHeight.value = layout.statusBarHeight
    navHeight.value = layout.navHeight
  }
  try {
    if (typeof uni.getWindowInfo === 'function') applyLayout(uni.getWindowInfo())
    else uni.getSystemInfo({ success: applyLayout })
  } catch (_) {}
})

onShow(() => {
  refreshClientEnv()
  syncChrome(true)
  centerActiveThemeSwatch()
  refreshData()
  syncOfficialThemeCatalog(() => api.officialThemes.catalog())
  syncThemeEntitlements(() => api.themeEntitlements.getSilent(), { force: true })
})

onShareAppMessage((event) => {
  const ds = event?.target?.dataset || {}
  const packKey = ds.packKey || pendingUnlockPack.value?.key || ''
  const matchedPack = packKey ? officialThemes.value.find((p) => p.key === packKey) : null
  if (matchedPack) {
    return {
      title: `送你一套「${matchedPack.name}」记账首页，点开领同款 ✨`,
      path: buildInviteSharePath('/pages/overview/index', { scene: 'theme', packKey: matchedPack.key }),
      imageUrl: matchedPack.posterThumb || ''
    }
  }
  return {
    title: '小脑瓜共享记账分账 · 送你一张精品装扮券 ✨',
    path: buildInviteSharePath('/pages/overview/index', { scene: 'share' })
  }
})

onShareTimeline(() => ({
  title: '小脑瓜共享记账分账 · 语音记账与多人分账',
  query: ''
}))
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  padding: 0 28rpx calc(56rpx + env(safe-area-inset-bottom));
  box-sizing: border-box;
}
.status-bar,
.top-spacer {
  width: 100%;
}

/* 开放留白杂志风头部 */
.profile-hero {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 18rpx 16rpx 34rpx;
}
.avatar-ring {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 6rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.72);
  box-shadow: 0 14rpx 32rpx rgba(15, 23, 42, 0.12);
}
.avatar-edit-dot {
  position: absolute;
  right: 2rpx;
  bottom: 2rpx;
  width: 44rpx;
  height: 44rpx;
  border-radius: 50%;
  background: #ffffff;
  box-shadow: 0 4rpx 14rpx rgba(15, 23, 42, 0.16);
  display: flex;
  align-items: center;
  justify-content: center;
}
.name-row {
  margin-top: 22rpx;
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 4rpx 12rpx;
}
.hero-name {
  font-size: 38rpx;
  font-weight: 800;
  letter-spacing: 0.5rpx;
  color: var(--theme-text-main, #1e293b);
}
.name-edit-ic {
  display: inline-flex;
  align-items: center;
  opacity: 0.72;
}
.sync-nickname-pill {
  margin-top: 10rpx;
  padding: 8rpx 22rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 22rpx;
  font-weight: 700;
  letter-spacing: 0.4rpx;
}
.hero-stats {
  margin-top: 8rpx;
  font-size: 24rpx;
  font-weight: 500;
  color: var(--theme-text-muted, #64748b);
  letter-spacing: 0.4rpx;
}

/* 外观主题 · 轻盈同色系封面卡 */
.theme-hero-card {
  position: relative;
  overflow: hidden;
  border-radius: 34rpx;
  padding: 28rpx 26rpx 26rpx;
  margin-bottom: 22rpx;
  box-shadow: var(--theme-card-shadow, 0 12rpx 28rpx rgba(15, 23, 42, 0.06));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.92));
}
.th-glow {
  position: absolute;
  top: -84rpx;
  right: -56rpx;
  width: 260rpx;
  height: 260rpx;
  border-radius: 50%;
  pointer-events: none;
}
.th-top {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}
.th-pill {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  font-size: 21rpx;
  font-weight: 700;
  color: var(--theme-badge-text, #d64580);
}
.th-all {
  display: inline-flex;
  align-items: center;
  gap: 2rpx;
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #ff6b9d);
}
.th-title {
  position: relative;
  display: block;
  margin-top: 20rpx;
  font-size: 33rpx;
  font-weight: 800;
  color: var(--theme-text-main, #1e293b);
  letter-spacing: 0.4rpx;
}
.th-sub {
  position: relative;
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #64748b);
}
.th-swatch-scroll {
  position: relative;
  margin: 22rpx -26rpx 0;
  width: calc(100% + 52rpx);
  white-space: nowrap;
}
.th-swatches-row {
  display: inline-flex;
  align-items: center;
  gap: 14rpx;
  padding: 4rpx 26rpx 6rpx;
}
.th-swatch {
  position: relative;
  width: 152rpx;
  height: 78rpx;
  flex-shrink: 0;
  border-radius: 18rpx;
  border: 2rpx solid rgba(15, 23, 42, 0.08);
  overflow: hidden;
  box-shadow: 0 6rpx 14rpx rgba(15, 23, 42, 0.08);
  display: flex;
  align-items: flex-end;
  padding: 10rpx;
  box-sizing: border-box;
}
.th-swatch.active {
  border: 3rpx solid var(--theme-accent-solid, #ff6b9d);
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.14);
}
.th-swatch-poster {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}
.th-swatch-badge {
  position: relative;
  z-index: 2;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.52);
  color: #ffffff;
  font-size: 17rpx;
  font-weight: 800;
}
.th-swatch-badge.locked {
  background: rgba(15, 23, 42, 0.78);
  color: #fde68a;
}
.th-swatch-more {
  align-items: center;
  justify-content: center;
  gap: 6rpx;
  padding: 0 14rpx;
  border: 2rpx dashed var(--theme-accent-solid, #ff6b9d);
  background: var(--theme-badge-bg, #fff0f6);
  box-shadow: none;
}
.th-swatch-more-txt {
  font-size: 20rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff6b9d);
}
.th-swatch-bar {
  width: 64%;
  height: 12rpx;
  border-radius: 999rpx;
  opacity: 0.92;
}
.th-swatch-check {
  position: absolute;
  top: 7rpx;
  right: 7rpx;
  width: 26rpx;
  height: 26rpx;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 2rpx 6rpx rgba(15, 23, 42, 0.18);
}

/* 2×2 轻瓷砖网格 */
.tile-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20rpx;
}
.menu-tile {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.92));
  box-shadow: var(--theme-card-shadow, 0 12rpx 28rpx rgba(15, 23, 42, 0.06));
  border-radius: 32rpx;
  padding: 28rpx 24rpx 26rpx;
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
  transition: transform 0.14s ease;
}
.menu-tile:active {
  transform: scale(0.975);
}
.tile-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.tile-ic {
  width: 76rpx;
  height: 76rpx;
  border-radius: 22rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.tile-title {
  margin-top: 22rpx;
  font-size: 29rpx;
  font-weight: 800;
  color: var(--theme-text-main, #1e293b);
}
.tile-sub {
  margin-top: 6rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #64748b);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 弹窗与账本抽屉 */
.sheet-close-ic {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f1f5f9);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.books-sheet-scroll {
  max-height: 60vh;
}
.books-sheet-list {
  padding: 12rpx 28rpx 34rpx;
}
.books-empty {
  padding: 48rpx 28rpx 60rpx;
  text-align: center;
  font-size: 25rpx;
  color: var(--theme-text-muted, #64748b);
}
.book-mini-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
  padding: 18rpx 18rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
  margin-bottom: 14rpx;
}
.book-mini-row.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.bm-left {
  display: flex;
  align-items: center;
  gap: 16rpx;
  min-width: 0;
  flex: 1;
}
.bm-copy {
  flex: 1;
  min-width: 0;
}
.bm-title-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.bm-name {
  font-size: 27rpx;
  font-weight: 800;
  color: var(--theme-text-main, #1e293b);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.bm-cur {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 18rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.bm-meta {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #64748b);
}
.bm-manage {
  display: inline-flex;
  align-items: center;
  gap: 2rpx;
  padding: 10rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 22rpx;
  font-weight: 700;
  flex-shrink: 0;
}

.avatar-sheet-body {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 26rpx;
  padding: 20rpx 28rpx 34rpx;
}
.avatar-actions {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.avatar-action-btn {
  width: 100%;
  flex: none !important;
  margin: 0;
}
.avatar-clear-btn {
  width: 100%;
  height: 76rpx;
  line-height: 76rpx;
  border-radius: 22rpx;
  background: transparent;
  color: #ef4444;
  font-size: 25rpx;
  font-weight: 700;
  margin: 0;
  &::after {
    border: none;
  }
}

.mine-unlock-sheet {
  padding: 28rpx 28rpx calc(32rpx + env(safe-area-inset-bottom));
}
.mine-unlock-title {
  display: block;
  margin-top: 18rpx;
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #1e293b);
}
.mine-unlock-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 23rpx;
  line-height: 1.5;
  color: var(--theme-text-muted, #64748b);
}
.mine-unlock-actions {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  margin-top: 22rpx;
}
.mine-unlock-btn {
  width: 100%;
  flex: none !important;
  margin: 0;
}
.mine-unlock-cancel {
  padding: 12rpx 0 4rpx;
  text-align: center;
  font-size: 25rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #64748b);
}
</style>
