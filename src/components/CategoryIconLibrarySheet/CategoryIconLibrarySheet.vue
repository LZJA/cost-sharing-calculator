<template>
  <view v-if="visible" class="lib-mask">
    <view class="lib-backdrop" @tap="handleClose"></view>
    <view class="lib-sheet">
      <!-- 顶部搜索栏 + 右侧自定义按钮（精准对齐参考图） -->
      <view class="lib-top-bar">
        <view class="lib-search-box">
          <AppIcon name="search" :color="theme.textMuted" :size="30" />
          <input
            v-model="searchKeyword"
            class="lib-search-input"
            placeholder="如：餐饮、早餐等"
            placeholder-class="lib-search-ph"
            confirm-type="search"
          />
          <view v-if="searchKeyword" class="lib-search-clear" @tap="searchKeyword = ''">
            <text>✕</text>
          </view>
        </view>
        <view class="lib-custom-btn" @tap="openCustomMenu">
          <AppIcon name="edit" :color="theme.textMain" :size="28" />
          <text class="lib-custom-txt">{{ uploading ? '上传中' : '自定义' }}</text>
        </view>
      </view>

      <!-- 模式 A：主题收藏图标选择视图 -->
      <view v-if="themeCollectionMode" class="lib-collection-wrap">
        <view class="lib-collection-head">
          <view class="lib-back-pill" @tap="themeCollectionMode = false">
            <AppIcon name="chevron-left" :color="theme.textMain" :size="26" />
            <text>返回类目库</text>
          </view>
          <text class="lib-collection-title">主题专属图标库</text>
        </view>

        <scroll-view class="lib-collection-scroll" scroll-y :show-scrollbar="false">
          <view v-if="!themeCollectionGroups.length" class="lib-empty-box">
            <text class="lib-empty-title">暂无已解锁的主题专属图标</text>
            <text class="lib-empty-sub">可在外观主题商店解锁带有专属类目图标的精品主题，或直接从相册上传图片</text>
            <view class="lib-empty-btn" @tap="triggerAlbumUpload">
              <text>从相册上传图片</text>
            </view>
          </view>

          <view v-else class="lib-collection-list">
            <view v-for="grp in themeCollectionGroups" :key="grp.key" class="lib-theme-group">
              <view class="lib-theme-group-head">
                <text class="lib-theme-group-name">{{ grp.name }}</text>
                <text class="lib-theme-group-cnt">{{ grp.items.length }} 张</text>
              </view>
              <view class="lib-grid-5">
                <view
                  v-for="item in grp.items"
                  :key="item.url"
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
            </view>
          </view>
        </scroll-view>
      </view>

      <!-- 模式 B：关键词实时搜索结果 -->
      <view v-else-if="trimmedKeyword" class="lib-search-result-wrap">
        <scroll-view class="lib-search-scroll" scroll-y :show-scrollbar="false">
          <view v-if="!searchResults.length" class="lib-empty-box">
            <text class="lib-empty-title">未找到「{{ trimmedKeyword }}」相关图标</text>
            <text class="lib-empty-sub">试试更短的关键词，或直接从相册上传自定义图片</text>
            <view class="lib-empty-btn" @tap="triggerAlbumUpload">
              <text>从相册上传图片</text>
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

      <!-- 模式 C：左侧分组栏 + 右侧 5 列彩绘图标网格 -->
      <view v-else class="lib-split-body">
        <scroll-view class="lib-sidebar" scroll-y :show-scrollbar="false">
          <view
            v-for="sec in sidebarSections"
            :key="sec.key"
            class="lib-side-tab"
            :class="{ active: activeSectionKey === sec.key }"
            @tap="activeSectionKey = sec.key"
          >
            <text class="lib-side-txt">{{ sec.label }}</text>
          </view>
        </scroll-view>

        <scroll-view class="lib-grid-scroll" scroll-y :show-scrollbar="false">
          <view v-if="activeSectionKey === '__current_theme__'" class="lib-theme-banner">
            <text class="lib-theme-banner-txt">{{ currentThemeBannerText }}</text>
          </view>
          <view class="lib-grid-5">
            <view
              v-for="item in activeSectionItems"
              :key="item.url + item.id"
              class="lib-icon-cell"
              :class="{ active: isSelected(item) }"
              @tap="selectIcon(item, item.isThemeIcon ? 'theme' : 'library')"
            >
              <view class="lib-icon-img-wrap">
                <image class="lib-icon-img" :src="item.url" mode="aspectFit" lazy-load webp />
              </view>
              <text class="lib-icon-label">{{ item.label }}</text>
            </view>
          </view>
        </scroll-view>
      </view>
    </view>

    <!-- 二级底部弹窗：「自定义」-> 相册 / 主题收藏（对齐参考图 IMG_3653） -->
    <view v-if="customSheetVisible" class="custom-sub-mask">
      <view class="custom-sub-backdrop" @tap="customSheetVisible = false"></view>
      <view class="custom-sub-sheet">
        <text class="custom-sub-title">选择图片</text>
        <view class="custom-sub-btn" @tap="triggerAlbumUpload">
          <AppIcon name="image" :color="theme.accentSolid" :size="36" />
          <text class="custom-sub-btn-txt">相册</text>
        </view>
        <view class="custom-sub-btn" @tap="openThemeCollection">
          <AppIcon name="sparkles" :color="theme.accentSolid" :size="36" />
          <text class="custom-sub-btn-txt">主题图标库</text>
          <text v-if="themeCollectionTotalCount > 0" class="custom-sub-badge">{{ themeCollectionTotalCount }}张</text>
        </view>
        <view class="custom-sub-cancel" @tap="customSheetVisible = false">
          <text>取消</text>
        </view>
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
  searchDefaultLibraryIcons
} from '@/utils/categoryIconLibrary.js'
import { useCategorySkin } from '@/utils/categorySkin.js'
import { getAllOfficialThemePacks } from '@/utils/officialThemes.js'
import { isOfficialPackUnlocked, useThemeEntitlements } from '@/utils/referral.js'
import { useAppTheme } from '@/utils/theme.js'
import { uploadImageWithCompress } from '@/utils/uploadImage.js'

const props = defineProps({
  visible: { type: Boolean, default: false },
  selectedIconId: { type: String, default: '' },
  selectedIconUrl: { type: String, default: '' },
  officialPacks: { type: Array, default: () => [] }
})

const emit = defineEmits(['close', 'select'])

const { theme } = useAppTheme()
const { categorySkin } = useCategorySkin()
const { entitlements } = useThemeEntitlements()

const searchKeyword = ref('')
const activeSectionKey = ref('default')
const customSheetVisible = ref(false)
const themeCollectionMode = ref(false)
const uploading = ref(false)

const currentThemeIcons = computed(() =>
  buildThemeLibraryItems(categorySkin.value, categorySkin.value?.name || '当前主题')
)

const currentThemeBannerText = computed(() => {
  const name = categorySkin.value?.name || '当前主题'
  return `${name} · 专属个性图标（${currentThemeIcons.value.length} 枚）`
})

const sidebarSections = computed(() => {
  const list = []
  if (currentThemeIcons.value.length > 0) {
    list.push({ key: '__current_theme__', label: '当前主题' })
  }
  for (const sec of CATEGORY_LIBRARY_SECTIONS) {
    list.push({ key: sec.key, label: sec.label })
  }
  return list
})

const activeSectionItems = computed(() => {
  if (activeSectionKey.value === '__current_theme__') {
    return currentThemeIcons.value
  }
  return getLibraryItemsForSection(activeSectionKey.value)
})

const trimmedKeyword = computed(() => String(searchKeyword.value || '').trim())

const searchResults = computed(() => {
  const q = trimmedKeyword.value.toLowerCase()
  if (!q) return []
  const themeMatches = currentThemeIcons.value.filter(
    (item) =>
      item.label.toLowerCase().includes(q) ||
      item.id.includes(q) ||
      (item.keywords && item.keywords.toLowerCase().includes(q))
  )
  const defaultMatches = searchDefaultLibraryIcons(q)
  return [...themeMatches, ...defaultMatches]
})

const themeCollectionGroups = computed(() => {
  const groups = []
  const seenGroupKeys = new Set()

  if (currentThemeIcons.value.length > 0) {
    groups.push({
      key: '__active__',
      name: `${categorySkin.value?.name || '当前主题'}（使用中）`,
      items: currentThemeIcons.value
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
      name: pack.name,
      items
    })
  }
  return groups
})

const themeCollectionTotalCount = computed(() =>
  themeCollectionGroups.value.reduce((sum, g) => sum + g.items.length, 0)
)

watch(
  () => props.visible,
  (val) => {
    if (!val) return
    searchKeyword.value = ''
    customSheetVisible.value = false
    themeCollectionMode.value = false
    activeSectionKey.value = currentThemeIcons.value.length > 0 ? '__current_theme__' : 'default'
  }
)

function isSelected(item) {
  if (!item) return false
  if (props.selectedIconUrl && item.url === props.selectedIconUrl) return true
  if (!props.selectedIconUrl && props.selectedIconId && item.id === props.selectedIconId) return true
  return false
}

function handleClose() {
  customSheetVisible.value = false
  emit('close')
}

function openCustomMenu() {
  if (uploading.value) return
  customSheetVisible.value = true
}

function openThemeCollection() {
  customSheetVisible.value = false
  themeCollectionMode.value = true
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
  customSheetVisible.value = false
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
  z-index: 1200;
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
.lib-custom-btn {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 14rpx 16rpx;
  border-radius: 18rpx;
  flex-shrink: 0;
}
.lib-custom-btn:active {
  background: var(--theme-surface-soft, #f1f5f9);
}
.lib-custom-txt {
  font-size: 26rpx;
  font-weight: 600;
  color: var(--theme-text-main, #1e293b);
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
.lib-theme-banner {
  margin-bottom: 14rpx;
  padding: 10rpx 16rpx;
  border-radius: 14rpx;
  background: var(--theme-badge-bg, #fff1f6);
}
.lib-theme-banner-txt {
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-badge-text, #d64580);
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

.lib-search-result-wrap,
.lib-collection-wrap {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}
.lib-search-scroll,
.lib-collection-scroll {
  flex: 1;
  height: 100%;
}
.lib-collection-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14rpx 24rpx;
  border-bottom: 1rpx solid var(--theme-input-border, rgba(15, 23, 42, 0.06));
}
.lib-back-pill {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  font-size: 25rpx;
  font-weight: 600;
  color: var(--theme-text-main, #1e293b);
}
.lib-collection-title {
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
}
.lib-collection-list {
  padding: 16rpx 18rpx 36rpx;
  display: flex;
  flex-direction: column;
  gap: 24rpx;
}
.lib-theme-group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12rpx;
  padding: 0 6rpx;
}
.lib-theme-group-name {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
}
.lib-theme-group-cnt {
  font-size: 21rpx;
  color: var(--theme-text-muted, #94a3b8);
}

.lib-empty-box {
  padding: 88rpx 48rpx;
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
.lib-empty-btn {
  margin-top: 12rpx;
  padding: 16rpx 36rpx;
  border-radius: 999rpx;
  background: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 25rpx;
  font-weight: 700;
}

.custom-sub-mask {
  position: fixed;
  inset: 0;
  z-index: 1300;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.custom-sub-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.36);
}
.custom-sub-sheet {
  position: relative;
  z-index: 2;
  background: var(--theme-surface-soft, #f7f8fa);
  border-radius: 34rpx 34rpx 0 0;
  padding: 28rpx 28rpx calc(24rpx + env(safe-area-inset-bottom));
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}
.custom-sub-title {
  font-size: 28rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
  margin-bottom: 4rpx;
}
.custom-sub-btn {
  height: 98rpx;
  border-radius: 22rpx;
  background: var(--theme-card-solid, #ffffff);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14rpx;
}
.custom-sub-btn:active {
  opacity: 0.85;
}
.custom-sub-btn-txt {
  font-size: 29rpx;
  font-weight: 600;
  color: var(--theme-text-main, #1e293b);
}
.custom-sub-badge {
  font-size: 20rpx;
  font-weight: 700;
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
}
.custom-sub-cancel {
  margin-top: 4rpx;
  height: 88rpx;
  border-radius: 22rpx;
  background: var(--theme-card-solid, #ffffff);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28rpx;
  color: var(--theme-text-sub, #64748b);
  font-weight: 600;
}
</style>
