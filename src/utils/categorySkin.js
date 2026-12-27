import { computed, ref } from 'vue'
import {
  extractDefaultLibraryIconId,
  isDefaultLibraryIconUrl,
  normalizeLibraryIconId,
  resolveDefaultLibraryIconId,
  resolveDefaultLibraryIconUrl
} from './categoryIconLibrary.js'
import { getCategoryVisual, ICON_PATHS } from './icons.js'
import { buildOptimizedImageUrl, isGifImageUrl } from './imageOptimize.js'
import { hexToRgb, isDarkColor, normalizeHexColor } from './theme.js'

export const CATEGORY_SKIN_STORAGE_KEY = 'app_category_skin_v1'

export const CATEGORY_SKIN_PRESETS = [
  {
    key: 'preset-default-illustrated',
    name: '默认彩绘',
    tagline: '全套彩绘手绘类目图片库 · 清爽无框高辨识度',
    renderMode: 'image',
    presetKey: 'preset-default-illustrated',
    previewBg: '#FFFFFF',
    previewAccent: '#FF6B9D'
  },
  {
    key: 'preset-macaron',
    name: '柔彩圆底',
    tagline: '彩绘类目图库 + 柔和马卡龙圆底 · 分类一眼区分',
    renderMode: 'image',
    presetKey: 'preset-macaron',
    previewBg: '#FFF3F7',
    previewAccent: '#FF6B9D'
  },
  {
    key: 'preset-theme-tint',
    name: '主题柔底',
    tagline: '彩绘类目图库 + 自动吸取当前主题主色圆底',
    renderMode: 'image',
    presetKey: 'preset-theme-tint',
    previewBg: '#EEF7E8',
    previewAccent: '#78B356'
  },
  {
    key: 'preset-journal-outline',
    name: '手账圆贴',
    tagline: '彩绘类目图库 + 奶白描边手账圆章 · 治愈手账风',
    renderMode: 'image',
    presetKey: 'preset-journal-outline',
    previewBg: '#FFFDF6',
    previewAccent: '#3B2F2F'
  },
  {
    key: 'preset-glass-glow',
    name: '柔光玻璃',
    tagline: '彩绘类目图库 + 轻透磨砂圆章 · 浅色暗夜皆适配',
    renderMode: 'image',
    presetKey: 'preset-glass-glow',
    previewBg: '#EDF4FF',
    previewAccent: '#4F7BF5'
  }
]

export const DEFAULT_CATEGORY_SKIN = {
  skinKey: 'preset-default-illustrated',
  name: '默认彩绘',
  sourceThemeKey: '',
  renderMode: 'image', // 全面切为默认彩绘图片库 / 主题图片库
  presetKey: 'preset-default-illustrated',
  subMode: 'sticker',
  accentColor: '',
  isDark: false,
  badgeStyle: {
    bg: '',
    border: '',
    radius: 999
  },
  groupIcons: {},
  itemIcons: {},
  semanticIcons: {},
  customIcons: {},
  palette: []
}

function safeUniGet(key) {
  try {
    if (typeof uni !== 'undefined' && typeof uni.getStorageSync === 'function') {
      return uni.getStorageSync(key)
    }
  } catch (_) {}
  return null
}

function safeUniSet(key, val) {
  try {
    if (typeof uni !== 'undefined' && typeof uni.setStorageSync === 'function') {
      uni.setStorageSync(key, val)
    }
  } catch (_) {}
}

function sanitizeStringMap(raw, maxEntries = 120, maxValLen = 500) {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return {}
  const out = {}
  let count = 0
  for (const [k, v] of Object.entries(raw)) {
    if (count >= maxEntries) break
    const key = String(k || '').trim().toLowerCase().slice(0, 48)
    const val = typeof v === 'string' ? v.trim().slice(0, maxValLen) : ''
    if (!key || !val) continue
    out[key] = val
    count++
  }
  return out
}

function sanitizePalette(raw) {
  if (!Array.isArray(raw)) return []
  return raw
    .slice(0, 32)
    .map((item, idx) => {
      if (!item || typeof item !== 'object') return null
      const url = typeof item.url === 'string' ? item.url.trim().slice(0, 500) : ''
      if (!url) return null
      return {
        id: String(item.id || `p_${idx + 1}`).slice(0, 32),
        label: String(item.label || `贴纸 ${idx + 1}`).trim().slice(0, 16),
        url
      }
    })
    .filter(Boolean)
}

export function normalizeCategorySkin(raw) {
  let obj = raw
  if (typeof raw === 'string') {
    const trimmed = raw.trim()
    if (!trimmed) {
      return {
        ...DEFAULT_CATEGORY_SKIN,
        badgeStyle: { ...DEFAULT_CATEGORY_SKIN.badgeStyle },
        groupIcons: {},
        itemIcons: {},
        semanticIcons: {},
        customIcons: {},
        palette: []
      }
    }
    try {
      obj = JSON.parse(trimmed)
    } catch (_) {
      obj = null
    }
  }
  if (!obj || typeof obj !== 'object' || Array.isArray(obj)) {
    return {
      ...DEFAULT_CATEGORY_SKIN,
      badgeStyle: { ...DEFAULT_CATEGORY_SKIN.badgeStyle },
      groupIcons: {},
      itemIcons: {},
      semanticIcons: {},
      customIcons: {},
      palette: []
    }
  }

  const presetKeys = new Set(CATEGORY_SKIN_PRESETS.map((p) => p.key))
  const rawPreset = String(obj.presetKey || obj.skinKey || '').trim()
  // 历史 preset-minimal-flat 平滑升级为默认彩绘无框风
  const mappedPreset = rawPreset === 'preset-minimal-flat' ? 'preset-default-illustrated' : rawPreset
  const presetKey = presetKeys.has(mappedPreset) ? mappedPreset : 'preset-default-illustrated'

  const groupIcons = sanitizeStringMap(obj.groupIcons, 32)
  const itemIcons = sanitizeStringMap(obj.itemIcons, 160)
  const semanticIcons = sanitizeStringMap(obj.semanticIcons, 64)
  const customIcons = sanitizeStringMap(obj.customIcons, 160)

  // 兼容旧版官方主题皮肤：历史 sub_train_flight.png 画面实为飞机，拆分「飞机(flight)+火车(train_flight)」后自动迁移至 flight，避免「火车」显示为飞机
  if (itemIcons.train_flight && /\/sub_train_flight\.png(\?|$)/i.test(itemIcons.train_flight)) {
    if (!itemIcons.flight) itemIcons.flight = itemIcons.train_flight
    delete itemIcons.train_flight
  }

  const renderMode = 'image'
  const subMode = obj.subMode === 'vector' ? 'vector' : 'sticker'
  const skinKey = String(obj.skinKey || presetKey).trim().slice(0, 64) || presetKey
  const presetMeta = CATEGORY_SKIN_PRESETS.find((p) => p.key === presetKey)
  const name = String(obj.name || presetMeta?.name || '默认彩绘').trim().slice(0, 32)
  const sourceThemeKey = String(obj.sourceThemeKey || '').trim().toLowerCase().slice(0, 64)
  const accentColor = obj.accentColor ? normalizeHexColor(obj.accentColor, '') : ''
  const isDark = Boolean(obj.isDark)

  const rawBadge = obj.badgeStyle && typeof obj.badgeStyle === 'object' ? obj.badgeStyle : {}
  const badgeStyle = {
    bg: typeof rawBadge.bg === 'string' ? rawBadge.bg.trim().slice(0, 48) : '',
    border: typeof rawBadge.border === 'string' ? rawBadge.border.trim().slice(0, 64) : '',
    radius: Number.isFinite(Number(rawBadge.radius))
      ? Math.max(0, Math.min(999, Math.round(Number(rawBadge.radius))))
      : 999
  }

  return {
    skinKey,
    name,
    sourceThemeKey,
    renderMode,
    presetKey,
    subMode,
    accentColor,
    isDark,
    badgeStyle,
    groupIcons,
    itemIcons,
    semanticIcons,
    customIcons,
    palette: sanitizePalette(obj.palette)
  }
}

export function serializeCategorySkin(skin) {
  const norm = normalizeCategorySkin(skin)
  return JSON.stringify(norm)
}

export function hasThemeDedicatedIcons(skin) {
  if (!skin || typeof skin !== 'object') return false
  return (
    Object.keys(skin.groupIcons || {}).length > 0 ||
    Object.keys(skin.itemIcons || {}).length > 0
  )
}

function rgbaOf(hex, alpha) {
  const { r, g, b } = hexToRgb(normalizeHexColor(hex, '#FF6B9D'))
  return `rgba(${r}, ${g}, ${b}, ${alpha})`
}

/**
 * 为任意官方主题包推导配套类目皮肤：
 * - 若官方主题配置了专属 categorySkin 图片库，优先使用该主题的个性图片类目库；
 * - 否则自动使用默认彩绘类目图片库并按主题风格套用柔彩/玻璃/手账底框，不再回退黑白矢量图标。
 */
export function buildCategorySkinForOfficialPack(pack) {
  if (!pack || typeof pack !== 'object') {
    return normalizeCategorySkin(DEFAULT_CATEGORY_SKIN)
  }
  const hasExplicitSkin =
    pack.categorySkin &&
    typeof pack.categorySkin === 'object' &&
    Object.keys(pack.categorySkin).length > 0

  const paletteFromPack = []
  if (pack.stickers && typeof pack.stickers === 'object') {
    let idx = 0
    for (const [k, url] of Object.entries(pack.stickers)) {
      if (typeof url === 'string' && url.trim()) {
        paletteFromPack.push({ id: `st_${k}`, label: `主题贴纸${++idx}`, url: url.trim() })
      }
    }
  }
  if (pack.fabUrl && typeof pack.fabUrl === 'string' && pack.fabUrl.trim()) {
    paletteFromPack.push({ id: 'st_fab', label: '主挂件', url: pack.fabUrl.trim() })
  }

  if (hasExplicitSkin) {
    return normalizeCategorySkin({
      ...pack.categorySkin,
      renderMode: 'image',
      sourceThemeKey: pack.categorySkin.sourceThemeKey || pack.key || '',
      accentColor: pack.categorySkin.accentColor || pack.accentColor || '',
      isDark: pack.categorySkin.isDark ?? Boolean(pack.isDark),
      name: pack.categorySkin.name || `${pack.name || '官方主题'}·图标库`,
      palette:
        Array.isArray(pack.categorySkin.palette) && pack.categorySkin.palette.length
          ? pack.categorySkin.palette
          : paletteFromPack
    })
  }

  let presetKey = 'preset-default-illustrated'
  if (pack.isDark || pack.categoryKey === 'cool') {
    presetKey = 'preset-glass-glow'
  } else if (pack.categoryKey === 'cartoon') {
    presetKey = 'preset-journal-outline'
  } else if (pack.categoryKey === 'sweet') {
    presetKey = 'preset-macaron'
  }

  return normalizeCategorySkin({
    skinKey: `official-skin-${pack.slug || pack.key || 'default'}`,
    name: `${pack.name || '官方主题'}·皮肤`,
    sourceThemeKey: pack.key || '',
    renderMode: 'image',
    presetKey,
    subMode: 'sticker',
    accentColor: pack.accentColor || '',
    isDark: Boolean(pack.isDark),
    palette: paletteFromPack
  })
}

/**
 * 为预设纯色主题（如 mint-sakura / polar-aurora）推导配套类目皮肤
 */
export function buildCategorySkinForBuiltInTheme(themeDef) {
  if (!themeDef || typeof themeDef !== 'object') {
    return normalizeCategorySkin(DEFAULT_CATEGORY_SKIN)
  }
  const presetKey = themeDef.isDark ? 'preset-glass-glow' : 'preset-default-illustrated'
  return normalizeCategorySkin({
    skinKey: `builtin-skin-${themeDef.key || 'default'}`,
    name: `${themeDef.name || '默认'}·彩绘`,
    sourceThemeKey: '',
    renderMode: 'image',
    presetKey,
    subMode: 'sticker',
    accentColor: themeDef.accentSolid || '#FF6B9D',
    isDark: Boolean(themeDef.isDark)
  })
}

/**
 * 为「我的主题」提取或推导配套类目皮肤
 */
export function buildCategorySkinForCustomTheme(savedTheme) {
  if (!savedTheme || typeof savedTheme !== 'object') {
    return normalizeCategorySkin(DEFAULT_CATEGORY_SKIN)
  }
  const raw = savedTheme.custom && typeof savedTheme.custom === 'object' ? savedTheme.custom : savedTheme
  const uid = savedTheme.savedId || savedTheme.id || raw.id || savedTheme.key || 'custom'
  const skinJson = savedTheme.categorySkinJson || raw.categorySkinJson || ''
  const includeSkin = Boolean((savedTheme.includeCategorySkin ?? raw.includeCategorySkin) && skinJson)
  if (includeSkin) {
    return normalizeCategorySkin(skinJson)
  }
  const bgColor = savedTheme.bgColor || raw.bgColor || savedTheme.navBg || '#FFEAF2'
  const accentColor = savedTheme.accentColor || raw.accentColor || savedTheme.accentSolid || '#FF4D8D'
  const dark = savedTheme.isDark ?? isDarkColor(bgColor)
  return normalizeCategorySkin({
    skinKey: `my-skin-${uid}`,
    name: `${savedTheme.name || '我的主题'}·彩绘`,
    sourceThemeKey: '',
    renderMode: 'image',
    presetKey: dark ? 'preset-glass-glow' : 'preset-default-illustrated',
    subMode: 'sticker',
    accentColor,
    isDark: Boolean(dark)
  })
}

function optimizeIconUrl(rawUrl) {
  const url = String(rawUrl || '').trim()
  if (!url) return ''
  if (isGifImageUrl(url)) return url
  // 默认类目库本身已是 160×160 轻量透明 PNG，不叠加有损参数破坏透明通道
  if (isDefaultLibraryIconUrl(url)) return url
  return buildOptimizedImageUrl(url, { width: 140, quality: 86 }) || url
}

function isTransparentIllustratedAsset(url) {
  const s = String(url || '').trim().toLowerCase()
  if (!s) return false
  if (isDefaultLibraryIconUrl(s)) return true
  if (s.includes('/cat-icons/') || s.includes('/official-themes/')) return true
  return s.split('?')[0].endsWith('.png')
}

function buildFrameStyle(presetKey, { baseColor, baseBg, themeAccent, dark, badgeStyle, isPhoto = false }) {
  if (isPhoto) {
    return {
      bg: badgeStyle.bg || (dark ? 'rgba(255,255,255,0.10)' : '#FFFFFF'),
      border: badgeStyle.border || `1rpx solid ${dark ? 'rgba(255,255,255,0.14)' : 'rgba(15,23,42,0.08)'}`,
      shadow: '',
      padding: 0,
      fit: 'aspectFill'
    }
  }
  if (badgeStyle.bg || badgeStyle.border) {
    return {
      bg: badgeStyle.bg || 'transparent',
      border: badgeStyle.border || 'none',
      shadow: '',
      padding: badgeStyle.bg && badgeStyle.bg !== 'transparent' ? 8 : 0,
      fit: 'aspectFit'
    }
  }
  if (presetKey === 'preset-theme-tint') {
    return {
      bg: rgbaOf(themeAccent, dark ? 0.24 : 0.12),
      border: `1rpx solid ${rgbaOf(themeAccent, dark ? 0.36 : 0.20)}`,
      shadow: '',
      padding: 10,
      fit: 'aspectFit'
    }
  }
  if (presetKey === 'preset-journal-outline') {
    const ink = dark ? '#CBD5E1' : '#334155'
    return {
      bg: dark ? 'rgba(30, 41, 59, 0.88)' : '#FFFDF8',
      border: `2rpx solid ${ink}`,
      shadow: dark ? '0 3rpx 0 rgba(15,23,42,0.45)' : '0 3rpx 0 rgba(51,65,85,0.14)',
      padding: 10,
      fit: 'aspectFit'
    }
  }
  if (presetKey === 'preset-glass-glow') {
    return {
      bg: dark ? 'rgba(255, 255, 255, 0.12)' : rgbaOf(baseColor, 0.10),
      border: `1.5rpx solid ${dark ? 'rgba(255,255,255,0.22)' : 'rgba(255,255,255,0.85)'}`,
      shadow: dark ? `0 4rpx 14rpx rgba(0,0,0,0.24)` : `0 4rpx 12rpx ${rgbaOf(baseColor, 0.12)}`,
      padding: 10,
      fit: 'aspectFit'
    }
  }
  if (presetKey === 'preset-macaron') {
    return {
      bg: dark ? rgbaOf(baseColor, 0.22) : baseBg,
      border: 'none',
      shadow: '',
      padding: 10,
      fit: 'aspectFit'
    }
  }
  // 默认 preset-default-illustrated：清爽透明无圆底，直接展示彩绘手绘图标（对齐参考图）
  return {
    bg: 'transparent',
    border: 'none',
    shadow: '',
    padding: 0,
    fit: 'aspectFit'
  }
}

/**
 * 核心 4 级图片类目解析引擎（去矢量，默认全走彩绘图片库 / 主题个性图片库）：
 *
 * 1. 当前用户个人单类目锁定图片（skin.customIcons[key]，隔离共享账本同伴）
 * 2. 当前激活主题的个性图片类目库（skin.itemIcons[key] / skin.groupIcons[key] / 按选定类目库 ID 匹配主题同款）
 * 3. 类目自身绑定的图片（item.iconUrl：用户相册上传图 或 从类目库选定的图片）
 * 4. 默认彩绘类目图片库兜底（144 枚统一彩绘手绘透明 PNG，100% 覆盖内置与历史自建类目）
 */
export function resolveCategorySkinVisual(itemInput, skinInput = null, themeInput = null, allCategories = []) {
  const item = typeof itemInput === 'string' ? { key: itemInput } : (itemInput || {})
  const key = String(item.key || item.categoryKey || '').trim().toLowerCase()
  const parentKey = String(item.parentKey || '').trim().toLowerCase()
  const rawIconName = String(item.iconName || '').trim().toLowerCase()
  const rawItemIconUrl = String(item.iconUrl || '').trim()
  const skin = normalizeCategorySkin(skinInput || activeCategorySkinRef.value)

  // 从已加载类目清单中补全缺失的 iconName / iconUrl / parentKey
  let matchedCat = null
  if (key && Array.isArray(allCategories) && allCategories.length) {
    matchedCat = allCategories.find((c) => c && String(c.key || '').toLowerCase() === key) || null
  }
  const effectiveParentKey = parentKey || String(matchedCat?.parentKey || '').trim().toLowerCase()
  const effectiveIconName = rawIconName || String(matchedCat?.iconName || '').trim().toLowerCase()
  const effectiveItemIconUrl = rawItemIconUrl || String(matchedCat?.iconUrl || '').trim()
  const effectiveType = item.type || matchedCat?.type || ''

  const base = getCategoryVisual(key, allCategories)
  const fallbackVectorIcon = (effectiveIconName && ICON_PATHS[effectiveIconName]) ? effectiveIconName : base.icon
  const baseColor = item.color || matchedCat?.color || base.color || '#FF6B9D'
  const baseBg = item.bgColor || matchedCat?.bgColor || base.bg || '#FFF0F6'
  const themeAccent = skin.accentColor || themeInput?.accentSolid || '#FF6B9D'
  const dark = Boolean(themeInput?.isDark ?? skin.isDark)

  const makeImageResult = (rawUrl, source, forcePhoto = false) => {
    const isPhoto = forcePhoto || !isTransparentIllustratedAsset(rawUrl)
    const frame = buildFrameStyle(skin.presetKey, {
      baseColor,
      baseBg,
      themeAccent,
      dark,
      badgeStyle: skin.badgeStyle,
      isPhoto
    })
    return {
      mode: 'image',
      source,
      imageUrl: optimizeIconUrl(rawUrl),
      rawImageUrl: rawUrl,
      icon: fallbackVectorIcon,
      color: baseColor,
      bg: frame.bg,
      border: frame.border,
      shadow: frame.shadow,
      padding: frame.padding,
      fit: frame.fit
    }
  }

  // 1. 当前用户个人单类目锁定图片（最高优先级）
  const directCustomUrl = key ? skin.customIcons[key] || '' : ''
  if (directCustomUrl) {
    return makeImageResult(directCustomUrl, 'personal-diy')
  }

  // 判断 item.iconUrl 是用户上传的外部相册图/主题指定图，还是默认类目库图
  const itemLibIdFromUrl = extractDefaultLibraryIconId(effectiveItemIconUrl)
  const isUserAlbumPhoto = Boolean(effectiveItemIconUrl && !itemLibIdFromUrl)

  // 2. 若类目自身绑定了外部相册图（或显式选中的某套主题个性图），直接展示
  if (isUserAlbumPhoto) {
    return makeImageResult(effectiveItemIconUrl, 'category-custom-image')
  }

  // 3. 当前主题专属个性图片类目库（按类目 key → 选定类目库 ID → 语义槽位依次匹配）
  const libraryIdFromIconName = normalizeLibraryIconId(effectiveIconName)
  const semanticTargetId = itemLibIdFromUrl || libraryIdFromIconName
  let themeMatchedUrl = ''
  if (key && skin.itemIcons[key]) {
    themeMatchedUrl = skin.itemIcons[key]
  } else if (key && skin.groupIcons[key]) {
    themeMatchedUrl = skin.groupIcons[key]
  } else if (semanticTargetId && skin.itemIcons[semanticTargetId]) {
    themeMatchedUrl = skin.itemIcons[semanticTargetId]
  } else if (semanticTargetId && skin.groupIcons[semanticTargetId]) {
    themeMatchedUrl = skin.groupIcons[semanticTargetId]
  } else if (effectiveIconName && skin.semanticIcons[effectiveIconName]) {
    themeMatchedUrl = skin.semanticIcons[effectiveIconName]
  } else if (semanticTargetId && skin.semanticIcons[semanticTargetId]) {
    themeMatchedUrl = skin.semanticIcons[semanticTargetId]
  }
  if (themeMatchedUrl) {
    return makeImageResult(themeMatchedUrl, 'theme-library')
  }

  // 4. 类目显式指定的默认类目库图标 URL
  if (effectiveItemIconUrl && itemLibIdFromUrl) {
    return makeImageResult(effectiveItemIconUrl, 'default-library-selected')
  }

  // 5. 默认彩绘类目图片库（全量 144 枚彩绘图标兜底，彻底告别默认矢量图标）
  const defaultId = resolveDefaultLibraryIconId({
    key,
    iconName: effectiveIconName,
    parentKey: effectiveParentKey,
    type: effectiveType
  })
  const defaultUrl = resolveDefaultLibraryIconUrl({
    key: defaultId,
    iconName: effectiveIconName,
    parentKey: effectiveParentKey,
    type: effectiveType
  })
  return makeImageResult(defaultUrl, 'default-library')
}

function readInitialCategorySkin() {
  const stored = safeUniGet(CATEGORY_SKIN_STORAGE_KEY)
  return normalizeCategorySkin(stored)
}

const activeCategorySkinRef = ref(readInitialCategorySkin())

export function getActiveCategorySkin() {
  return activeCategorySkinRef.value
}

export function setActiveCategorySkin(nextSkin, { persistLocal = true } = {}) {
  const norm = normalizeCategorySkin(nextSkin)
  activeCategorySkinRef.value = norm
  if (persistLocal) {
    safeUniSet(CATEGORY_SKIN_STORAGE_KEY, JSON.stringify(norm))
  }
  return norm
}

export function hydrateCategorySkinFromAccount(profile) {
  if (!profile || typeof profile !== 'object') return activeCategorySkinRef.value
  if (typeof profile.categorySkinJson === 'string' && profile.categorySkinJson.trim()) {
    return setActiveCategorySkin(profile.categorySkinJson, { persistLocal: true })
  }
  return activeCategorySkinRef.value
}

export function useCategorySkin() {
  return {
    categorySkin: computed(() => activeCategorySkinRef.value),
    presets: CATEGORY_SKIN_PRESETS,
    setActiveCategorySkin,
    resolveCategorySkinVisual: (item, themeInput, allCategories = []) =>
      resolveCategorySkinVisual(item, activeCategorySkinRef.value, themeInput, allCategories)
  }
}
