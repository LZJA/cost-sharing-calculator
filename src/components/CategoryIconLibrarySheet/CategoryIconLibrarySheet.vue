<template>
  <view v-if="visible" class="lib-mask">
    <view class="lib-backdrop" @tap="handleClose"></view>
    <view class="lib-sheet">
      <!-- 顶部全宽搜索栏 -->
      <view class="lib-top-bar">
        <view class="lib-search-box">
          <AppIcon name="search" :color="theme.textMuted" :size="30" />
          <input
            v-model="searchKeyword"
            class="lib-search-input"
            :placeholder="searchPlaceholder"
            placeholder-class="lib-search-ph"
            confirm-type="search"
          />
          <view v-if="searchKeyword" class="lib-search-clear" @tap="searchKeyword = ''">
            <text>✕</text>
          </view>
        </view>
      </view>

      <!-- 非「主题库」分组的搜索：仅检索当前启用主题 + 144 枚默认彩绘库，避免多套未启用主题造成重复噪音 -->
      <view v-if="trimmedKeyword && activeSectionKey !== '__theme_library__'" class="lib-search-result-wrap">
        <scroll-view class="lib-search-scroll" scroll-y :show-scrollbar="false">
          <view v-if="!searchResults.length" class="lib-empty-box">
            <text class="lib-empty-title">未找到「{{ trimmedKeyword }}」相关图标</text>
            <text class="lib-empty-sub">试试更短的关键词，或直接从相册上传自定义图片</text>
            <view class="lib-empty-btn" @tap="triggerAlbumUpload">
              <text>{{ uploading ? '上传中…' : '从相册上传图片' }}</text>
            </view>
          </view>
          <view v-else class="lib-grid-5 search-grid">
            <view
              v-for="item in searchResults"
              :key="item.url + item.id"
              class="lib-icon-cell"
              :class="{ active: isSelected(item) }"
              @tap="selectIcon(item, item.isThemeIcon ? 'theme' : 'library')"
            >
              <view class="lib-icon-img-wrap">
                <image class="lib-icon-img" :src="item.url" mode="aspectFit" lazy-load webp />
                <text v-if="item.isThemeIcon" class="lib-theme-dot">主题</text>
              </view>
              <text class="lib-icon-label">{{ item.label }}</text>
            </view>
          </view>
        </scroll-view>
      </view>

      <!-- 主体：左侧单一「主题库」+ 类目导航，右侧 5 列图标网格 -->
      <view v-else class="lib-split-body">
        <scroll-view
          class="lib-sidebar"
          scroll-y
          :scroll-into-view="sidebarScrollIntoView"
          scroll-with-animation
          :show-scrollbar="false"
        >
          <view
            v-for="sec in sidebarSections"
            :key="sec.key"
            :id="'lib-side-' + sec.key"
            class="lib-side-tab"
            :class="{
              active: activeSectionKey === sec.key,
              'is-theme-tab': sec.key === '__theme_library__'
            }"
            @tap="handleSidebarTap(sec.key)"
          >
            <text class="lib-side-txt">{{ sec.label }}</text>
          </view>
        </scroll-view>

        <scroll-view class="lib-grid-scroll" scroll-y :show-scrollbar="false">
          <!-- 左侧选中「主题库」：一次只看 1 套主题，或用紧凑 5 图风格卡切换，杜绝整墙平铺噪音 -->
          <template v-if="activeSectionKey === '__theme_library__'">
            <!-- 态 1：已选定单套主题，清爽展示该套图标 -->
            <template v-if="activeThemeGroup">
              <view class="lib-theme-bar">
                <view class="lib-theme-bar-left">
                  <text class="lib-theme-bar-name">{{ activeThemeGroup.shortName }}</text>
                  <text v-if="activeThemeGroup.isActive" class="lib-theme-using-tag">使用中</text>
                </view>
                <view
                  v-if="themeCollectionGroups.length > 1"
                  class="lib-theme-switch-btn"
                  @tap="openThemePickerList"
                >
                  <text>换一套 ({{ themeCollectionGroups.length }}) ›</text>
                </view>
              </view>

              <view v-if="trimmedKeyword && !activeThemeGroupItems.length" class="lib-empty-box">
                <text class="lib-empty-title">「{{ activeThemeGroup.shortName }}」中未找到「{{ trimmedKeyword }}」</text>
                <text class="lib-empty-sub">可去默认彩绘库搜索，或换一套主题看看</text>
                <view class="lib-empty-actions">
                  <view class="lib-empty-btn" @tap="activeSectionKey = 'default'">
                    <text>搜默认彩绘库</text>
                  </view>
                  <view
                    v-if="themeCollectionGroups.length > 1"
                    class="lib-empty-btn ghost"
                    @tap="openThemePickerList"
                  >
                    <text>换其他主题</text>
                  </view>
                </view>
              </view>

              <view v-else class="lib-grid-5">
                <view
                  v-for="item in activeThemeGroupItems"
                  :key="item.url + item.id"
                  class="lib-icon-cell"
                  :class="{ active: isSelected(item) }"
                  @tap="selectIcon(item, 'theme')"
                >
                  <view class="lib-icon-img-wrap">
                    <image class="lib-icon-img" :src="item.url" mode="aspectFit" lazy-load webp />
                  </view>
                  <text class="lib-icon-label">{{ item.label }}</text>
                </view>
              </view>
            </template>

            <!-- 态 2：紧凑风格卡列表（每套仅预览 5 枚代表图标，点击进入该套） -->
            <template v-else>
              <view class="lib-theme-list-head">
                <text class="lib-theme-list-title">已解锁主题风格（{{ themeCollectionGroups.length }}）</text>
                <text class="lib-theme-list-sub">点卡片查看该套全部图标</text>
              </view>

              <view v-if="trimmedKeyword && !filteredThemeCards.length" class="lib-empty-box">
                <text class="lib-empty-title">已解锁主题中未找到「{{ trimmedKeyword }}」</text>
                <text class="lib-empty-sub">试试换个关键词，或直接去默认彩绘库搜索</text>
                <view class="lib-empty-btn" @tap="activeSectionKey = 'default'">
                  <text>去默认彩绘库搜「{{ trimmedKeyword }}」</text>
                </view>
              </view>

              <view v-else class="lib-theme-card-list">
                <view
                  v-for="card in filteredThemeCards"
                  :key="card.key"
                  class="lib-theme-card"
                  :class="{ 'is-current': card.isActive }"
                  @tap="enterThemeGroup(card.key)"
                >
                  <view class="lib-theme-card-head">
                    <view class="lib-theme-card-title-row">
                      <text class="lib-theme-card-name">{{ card.shortName }}</text>
                      <text v-if="card.isActive" class="lib-theme-using-tag">使用中</text>
                    </view>
                    <text class="lib-theme-card-meta">
                      {{ card.searchMatched ? `命中 ${card.previewItems.length} 枚 ›` : `${card.totalCount} 枚 ›` }}
                    </text>
                  </view>
                  <view class="lib-theme-card-previews">
                    <view
                      v-for="item in card.previewItems"
                      :key="item.url + item.id"
                      class="lib-theme-preview-cell"
                      @tap.stop="card.searchMatched ? selectIcon(item, 'theme') : enterThemeGroup(card.key)"
                    >
                      <image class="lib-theme-preview-img" :src="item.url" mode="aspectFit" lazy-load webp />
                      <text v-if="card.searchMatched" class="lib-theme-preview-label">{{ item.label }}</text>
                    </view>
                  </view>
                </view>
              </view>
            </template>
          </template>

          <!-- 左侧选中普通类目分组：当前主题命中的专属图标带「主题」角标自然排在前排，无缝融合默认彩绘图标 -->
          <template v-else>
            <view class="lib-grid-5">
              <view
                v-for="item in mergedSectionItems"
                :key="(item.isThemeIcon ? 'th-' : 'df-') + item.url + item.id"
                class="lib-icon-cell"
                :class="{ active: isSelected(item) }"
                @tap="selectIcon(item, item.isThemeIcon ? 'theme' : 'library')"
              >
                <view class="lib-icon-img-wrap">
                  <image class="lib-icon-img" :src="item.url" mode="aspectFit" lazy-load webp />
                  <text v-if="item.isThemeIcon" class="lib-theme-dot">主题</text>
                </view>
                <text class="lib-icon-label">{{ item.label }}</text>
              </view>
            </view>
          </template>
        </scroll-view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import AppIcon from '@/components/AppIcon/AppIcon.vue'
import {
  buildThemeLibraryItems,
  CATEGORY_LIBRARY_SECTIONS,
  getLibraryItemsForSection,
  normalizeLibraryIconId,
  searchDefaultLibraryIcons
} from '@/utils/categoryIconLibrary.js'
import { useCategorySkin } from '@/utils/categorySkin.js'
import { getAllOfficialThemePacks } from '@/utils/officialThemes.js'
import { isOfficialPackUnlocked, useThemeEntitlements } from '@/utils/referral.js'
import { useAppTheme } from '@/utils/theme.js'
import { uploadImageWithCompress } from '@/utils/uploadImage.js'

const PREVIEW_PREFERRED_IDS = ['dining', 'drink', 'subway', 'movie', 'red_packet_out', 'breakfast', 'snacks', 'shopping', 'pet', 'salary']

const props = defineProps({
  visible: { type: Boolean, default: false },
  selectedIconId: { type: String, default: '' },
  selectedIconUrl: { type: String, default: '' },
  initialSection: { type: String, default: '' },
  officialPacks: { type: Array, default: () => [] }
})

const emit = defineEmits(['close', 'select'])

const { theme } = useAppTheme()
const { categorySkin } = useCategorySkin()
const { entitlements } = useThemeEntitlements()

const searchKeyword = ref('')
const activeSectionKey = ref('default')
const selectedThemeGroupKey = ref('')
const uploading = ref(false)

function pickThemePreviewIcons(items, max = 5) {
  if (!Array.isArray(items) || !items.length) return []
  const picked = []
  const used = new Set()
  for (const id of PREVIEW_PREFERRED_IDS) {
    if (picked.length >= max) break
    const hit = items.find((i) => i.id === id && !used.has(i.url))
    if (hit) {
      used.add(hit.url)
      picked.push(hit)
    }
  }
  for (const item of items) {
    if (picked.length >= max) break
    if (used.has(item.url)) continue
    used.add(item.url)
    picked.push(item)
  }
  return picked
}

const currentThemeIcons = computed(() =>
  buildThemeLibraryItems(categorySkin.value, categorySkin.value?.name || '当前主题')
)

const themeCollectionGroups = computed(() => {
  const groups = []
  const seenGroupKeys = new Set()

  if (currentThemeIcons.value.length > 0) {
    const cleanName = String(categorySkin.value?.name || '当前主题').replace(/·图标库$/, '')
    groups.push({
      key: '__active__',
      shortName: cleanName,
      isActive: true,
      items: currentThemeIcons.value,
      previewItems: pickThemePreviewIcons(currentThemeIcons.value, 5)
    })
    if (categorySkin.value?.sourceThemeKey) {
      seenGroupKeys.add(categorySkin.value.sourceThemeKey)
    }
  }

  const packs = props.officialPacks?.length ? props.officialPacks : getAllOfficialThemePacks()
  for (const pack of packs) {
    if (!pack || seenGroupKeys.has(pack.key)) continue
    if (!isOfficialPackUnlocked(pack.key, entitlements.value)) continue
    const items = buildThemeLibraryItems(pack, pack.name)
    if (!items.length) continue
    seenGroupKeys.add(pack.key)
    groups.push({
      key: pack.key,
      shortName: pack.name,
      isActive: false,
      items,
      previewItems: pickThemePreviewIcons(items, 5)
    })
  }
  return groups
})

const sidebarSections = computed(() => {
  const list = []
  if (themeCollectionGroups.value.length > 0) {
    list.push({ key: '__theme_library__', label: '主题库' })
  }
  for (const sec of CATEGORY_LIBRARY_SECTIONS) {
    list.push({ key: sec.key, label: sec.label })
  }
  return list
})

const activeThemeGroup = computed(() => {
  if (!selectedThemeGroupKey.value) return null
  return themeCollectionGroups.value.find((g) => g.key === selectedThemeGroupKey.value) || null
})

const trimmedKeyword = computed(() => String(searchKeyword.value || '').trim())

const searchPlaceholder = computed(() => {
  if (activeSectionKey.value !== '__theme_library__') {
    return '搜图标，如：餐饮、早餐、奶茶'
  }
  if (activeThemeGroup.value) {
    return `在「${activeThemeGroup.value.shortName}」中搜图标`
  }
  return '搜主题名或图标（如：圣诞、奶茶）'
})

const activeThemeGroupItems = computed(() => {
  if (!activeThemeGroup.value) return []
  const q = trimmedKeyword.value.toLowerCase()
  if (!q) return activeThemeGroup.value.items
  return activeThemeGroup.value.items.filter(
    (item) =>
      String(item.label || '').toLowerCase().includes(q) ||
      String(item.id || '').toLowerCase().includes(q) ||
      String(item.keywords || '').toLowerCase().includes(q)
  )
})

const filteredThemeCards = computed(() => {
  const q = trimmedKeyword.value.toLowerCase()
  if (!q) {
    return themeCollectionGroups.value.map((grp) => ({
      key: grp.key,
      shortName: grp.shortName,
      isActive: grp.isActive,
      totalCount: grp.items.length,
      previewItems: grp.previewItems,
      searchMatched: false
    }))
  }
  const out = []
  for (const grp of themeCollectionGroups.value) {
    const nameHit = String(grp.shortName || '').toLowerCase().includes(q)
    const matchedItems = grp.items.filter(
      (item) =>
        String(item.label || '').toLowerCase().includes(q) ||
        String(item.id || '').toLowerCase().includes(q) ||
        String(item.keywords || '').toLowerCase().includes(q)
    )
    if (!nameHit && !matchedItems.length) continue
    out.push({
      key: grp.key,
      shortName: grp.shortName,
      isActive: grp.isActive,
      totalCount: grp.items.length,
      previewItems: matchedItems.length > 0 ? matchedItems.slice(0, 5) : grp.previewItems,
      searchMatched: !nameHit && matchedItems.length > 0
    })
  }
  return out
})

const activeSectionItems = computed(() => {
  if (activeSectionKey.value === '__theme_library__') return []
  return getLibraryItemsForSection(activeSectionKey.value)
})

const activeSectionLabel = computed(() => {
  const sec = sidebarSections.value.find((s) => s.key === activeSectionKey.value)
  return sec?.label || '默认'
})

const activeSectionThemeMatches = computed(() => {
  if (activeSectionKey.value === '__theme_library__' || !currentThemeIcons.value.length) {
    return []
  }
  const sec = CATEGORY_LIBRARY_SECTIONS.find((s) => s.key === activeSectionKey.value)
  if (!sec || !Array.isArray(sec.ids)) return []
  const allowedIds = new Set(sec.ids)
  return currentThemeIcons.value.filter((item) => allowedIds.has(item.id))
})

const mergedSectionItems = computed(() => {
  if (!activeSectionThemeMatches.value.length) return activeSectionItems.value
  return [...activeSectionThemeMatches.value, ...activeSectionItems.value]
})

const sidebarScrollIntoView = computed(() => {
  const idx = sidebarSections.value.findIndex((s) => s.key === activeSectionKey.value)
  if (idx >= 8) return 'lib-side-' + activeSectionKey.value
  return idx === 0 && sidebarSections.value[0] ? 'lib-side-' + sidebarSections.value[0].key : ''
})

// 仅搜索「当前启用主题」+「默认 144 枚彩绘库」，避免几十套未启用主题把搜索结果刷爆
const searchResults = computed(() => {
  const q = trimmedKeyword.value.toLowerCase()
  if (!q) return []
  const themeMatches = currentThemeIcons.value.filter(
    (item) =>
      String(item.label || '').toLowerCase().includes(q) ||
      String(item.id || '').toLowerCase().includes(q) ||
      String(item.keywords || '').toLowerCase().includes(q)
  )
  const defaultMatches = searchDefaultLibraryIcons(q)
  return [...themeMatches, ...defaultMatches]
})

function resolveDefaultThemeGroupKey() {
  if (currentThemeIcons.value.length > 0) return '__active__'
  if (themeCollectionGroups.value.length === 1) return themeCollectionGroups.value[0].key
  return ''
}

function handleSidebarTap(key) {
  activeSectionKey.value = key
  if (key === '__theme_library__' && !activeThemeGroup.value) {
    selectedThemeGroupKey.value = resolveDefaultThemeGroupKey()
  }
}

function openThemePickerList() {
  selectedThemeGroupKey.value = ''
}

function enterThemeGroup(key) {
  selectedThemeGroupKey.value = key
  searchKeyword.value = ''
}

function jumpToCurrentThemeTab() {
  activeSectionKey.value = '__theme_library__'
  selectedThemeGroupKey.value = resolveDefaultThemeGroupKey()
}

watch(
  () => props.visible,
  (val) => {
    if (!val) return
    searchKeyword.value = ''
    selectedThemeGroupKey.value = resolveDefaultThemeGroupKey()
    const wanted = String(props.initialSection || '').trim()
    const validKeys = new Set(sidebarSections.value.map((s) => s.key))
    if (wanted && validKeys.has(wanted)) {
      activeSectionKey.value = wanted
    } else {
      activeSectionKey.value = currentThemeIcons.value.length > 0 ? '__theme_library__' : 'default'
    }
  }
)

const normalizeIconUrlKey = (u) => String(u || '').trim().split('?')[0].toLowerCase()
const currentThemeIconIdSet = computed(() => new Set(currentThemeIcons.value.map((i) => i.id)))

function isSelected(item) {
  if (!item) return false
  const targetUrlKey = normalizeIconUrlKey(props.selectedIconUrl)
  if (targetUrlKey) {
    return normalizeIconUrlKey(item.url) === targetUrlKey
  }
  const rawId = String(props.selectedIconId || '').trim().toLowerCase()
  const targetId = normalizeLibraryIconId(rawId) || rawId
  if (!targetId || item.id !== targetId) return false
  // 未指定具体 URL 时与实际展示保持一致：当前主题含该图标则只高亮「主题」项，否则只高亮默认彩绘项，避免双选
  if (currentThemeIconIdSet.value.has(targetId)) {
    return Boolean(item.isThemeIcon)
  }
  return !item.isThemeIcon
}

function handleClose() {
  emit('close')
}

function selectIcon(item, mode = 'library') {
  emit('select', {
    mode,
    iconId: item.id,
    iconUrl: item.url,
    label: item.label
  })
  emit('close')
}

function triggerAlbumUpload() {
  if (uploading.value) return
  uni.chooseImage({
    count: 1,
    sizeType: ['compressed'],
    sourceType: ['album', 'camera'],
    success: async (res) => {
      const path = res?.tempFilePaths?.[0]
      if (!path) return
      uploading.value = true
      try {
        const uploaded = await uploadImageWithCompress(path, {
          folder: 'category-icons',
          maxWidth: 240,
          maxHeight: 240,
          quality: 86,
          needCompress: true
        })
        const url = typeof uploaded === 'string' ? uploaded : (uploaded?.fileID || uploaded?.url || '')
        if (url) {
          emit('select', {
            mode: 'album',
            iconId: props.selectedIconId || 'cat_other_expense',
            iconUrl: url,
            label: ''
          })
          emit('close')
        }
      } catch (e) {
        uni.showToast({ title: e?.message || '图片上传失败', icon: 'none' })
      } finally {
        uploading.value = false
      }
    }
  })
}
</script>

<style lang="scss" scoped>
.lib-mask {
  position: fixed;
  inset: 0;
  z-index: var(--z-nested-picker, 1260);
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.lib-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
}
.lib-sheet {
  position: relative;
  z-index: 2;
  height: 76vh;
  background: var(--theme-card-solid, #ffffff);
  border-radius: 36rpx 36rpx 0 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  padding-bottom: env(safe-area-inset-bottom);
}
.lib-top-bar {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 24rpx 24rpx 18rpx;
  border-bottom: 1rpx solid var(--theme-input-border, rgba(15, 23, 42, 0.06));
  flex-shrink: 0;
}
.lib-search-box {
  flex: 1;
  height: 74rpx;
  background: var(--theme-surface-soft, #f3f5f8);
  border-radius: 20rpx;
  padding: 0 20rpx;
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.lib-search-input {
  flex: 1;
  height: 74rpx;
  font-size: 27rpx;
  color: var(--theme-text-main, #1e293b);
}
.lib-search-ph {
  color: var(--theme-text-muted, #94a3b8);
}
.lib-search-clear {
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
  background: rgba(148, 163, 184, 0.25);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20rpx;
  color: var(--theme-text-sub, #475569);
}

.lib-split-body {
  flex: 1;
  min-height: 0;
  display: flex;
}
.lib-sidebar {
  width: 152rpx;
  height: 100%;
  flex-shrink: 0;
  border-right: 1rpx solid var(--theme-input-border, rgba(15, 23, 42, 0.06));
  background: var(--theme-surface-soft, #f8fafc);
  padding: 12rpx 10rpx 24rpx;
  box-sizing: border-box;
}
.lib-side-tab {
  padding: 18rpx 8rpx;
  margin-bottom: 6rpx;
  border-radius: 14rpx;
  text-align: center;
  transition: background 0.15s ease;
}
.lib-side-tab.is-theme-tab {
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.1));
}
.lib-side-tab.is-theme-tab .lib-side-txt {
  color: var(--theme-accent-solid, #ff6b9d);
  font-weight: 700;
}
.lib-side-tab.active {
  background: var(--theme-accent-solid, #ff6b9d);
}
.lib-side-txt {
  font-size: 25rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #64748b);
}
.lib-side-tab.active .lib-side-txt {
  color: var(--theme-accent-text, #ffffff);
  font-weight: 700;
}

.lib-grid-scroll {
  flex: 1;
  height: 100%;
  padding: 16rpx 16rpx 36rpx;
  box-sizing: border-box;
}

/* 主题库 · 单套顶部栏 */
.lib-theme-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-bottom: 14rpx;
  padding: 12rpx 14rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f8fafc);
}
.lib-theme-bar-left {
  display: flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
  flex: 1;
}
.lib-theme-bar-name {
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.lib-theme-using-tag {
  flex-shrink: 0;
  font-size: 18rpx;
  font-weight: 700;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff1f6);
  color: var(--theme-badge-text, #d64580);
}
.lib-theme-switch-btn {
  flex-shrink: 0;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #ff6b9d);
  padding: 6rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #ffffff);
}

/* 主题库 · 紧凑风格卡列表（每套仅 5 枚预览） */
.lib-theme-list-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 2rpx 6rpx 14rpx;
}
.lib-theme-list-title {
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
}
.lib-theme-list-sub {
  font-size: 20rpx;
  color: var(--theme-text-muted, #94a3b8);
}
.lib-theme-card-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  padding-bottom: 24rpx;
}
.lib-theme-card {
  padding: 16rpx 16rpx 14rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 1rpx solid var(--theme-input-border, rgba(15, 23, 42, 0.06));
}
.lib-theme-card.is-current {
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.07));
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.lib-theme-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
  margin-bottom: 12rpx;
}
.lib-theme-card-title-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
  flex: 1;
}
.lib-theme-card-name {
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.lib-theme-card-meta {
  flex-shrink: 0;
  font-size: 21rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #94a3b8);
}
.lib-theme-card-previews {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 8rpx;
}
.lib-theme-preview-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4rpx;
}
.lib-theme-preview-img {
  width: 64rpx;
  height: 64rpx;
  display: block;
}
.lib-theme-preview-label {
  font-size: 19rpx;
  color: var(--theme-text-sub, #475569);
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.lib-grid-5 {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 14rpx 6rpx;
}
.search-grid {
  padding: 16rpx 18rpx 36rpx;
}
.lib-icon-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6rpx;
  padding: 10rpx 4rpx;
  border-radius: 18rpx;
  border: 2rpx solid transparent;
}
.lib-icon-cell.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.lib-icon-img-wrap {
  width: 78rpx;
  height: 78rpx;
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
}
.lib-icon-img {
  width: 74rpx;
  height: 74rpx;
  display: block;
}
.lib-theme-dot {
  position: absolute;
  top: -6rpx;
  right: -8rpx;
  font-size: 16rpx;
  padding: 1rpx 6rpx;
  border-radius: 999rpx;
  background: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-weight: 700;
}
.lib-icon-label {
  font-size: 21rpx;
  color: var(--theme-text-sub, #475569);
  text-align: center;
  line-height: 1.2;
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.lib-icon-cell.active .lib-icon-label {
  color: var(--theme-badge-text, #d64580);
  font-weight: 700;
}

.lib-search-result-wrap {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}
.lib-search-scroll {
  flex: 1;
  height: 100%;
}

.lib-empty-box {
  padding: 80rpx 36rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 14rpx;
}
.lib-empty-title {
  font-size: 28rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
}
.lib-empty-sub {
  font-size: 23rpx;
  color: var(--theme-text-muted, #94a3b8);
  line-height: 1.5;
}
.lib-empty-actions {
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-top: 10rpx;
}
.lib-empty-btn {
  margin-top: 8rpx;
  padding: 16rpx 32rpx;
  border-radius: 999rpx;
  background: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 24rpx;
  font-weight: 700;
}
.lib-empty-btn.ghost {
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-main, #1e293b);
}
</style>
