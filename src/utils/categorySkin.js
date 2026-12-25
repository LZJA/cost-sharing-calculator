import { computed, ref } from 'vue'
import { getCategoryVisual, ICON_PATHS } from './icons.js'
import { buildOptimizedImageUrl, isGifImageUrl } from './imageOptimize.js'
import { hexToRgb, isDarkColor, normalizeHexColor } from './theme.js'

export const CATEGORY_SKIN_STORAGE_KEY = 'app_category_skin_v1'

export const CATEGORY_SKIN_PRESETS = [
  {
    key: 'preset-macaron',
    name: '马卡龙柔底',
    tagline: '柔和马卡龙粉彩圆底 · 分类色彩一眼区分',
    renderMode: 'vector',
    presetKey: 'preset-macaron',
    previewBg: '#FFF3F7',
    previewAccent: '#FF6B9D'
  },
  {
    key: 'preset-theme-tint',
    name: '主题同色系',
    tagline: '自动吸取当前主题主色 · 全站视觉高度统一',
    renderMode: 'vector',
    presetKey: 'preset-theme-tint',
    previewBg: '#EEF7E8',
    previewAccent: '#78B356'
  },
  {
    key: 'preset-journal-outline',
    name: '手账描边',
    tagline: '奶白圆贴 + 深色手绘勾边 · 治愈手账风',
    renderMode: 'vector',
    presetKey: 'preset-journal-outline',
    previewBg: '#FFFDF6',
    previewAccent: '#3B2F2F'
  },
  {
    key: 'preset-glass-glow',
    name: '柔光玻璃',
    tagline: '轻透磨砂圆章 + 柔光边框 · 浅色暗夜皆适配',
    renderMode: 'vector',
    presetKey: 'preset-glass-glow',
    previewBg: '#EDF4FF',
    previewAccent: '#4F7BF5'
  },
  {
    key: 'preset-minimal-flat',
    name: '极简纯净',
    tagline: '低饱和纯净灰白底 · 专注记账零干扰',
    renderMode: 'vector',
    presetKey: 'preset-minimal-flat',
    previewBg: '#F3F4F6',
    previewAccent: '#334155'
  }
]

export const DEFAULT_CATEGORY_SKIN = {
  skinKey: 'preset-macaron',
  name: '马卡龙柔底',
  sourceThemeKey: '',
  renderMode: 'vector', // 'vector' | 'image'
  presetKey: 'preset-macaron',
  subMode: 'vector', // 'vector' | 'sticker'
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

function sanitizeStringMap(raw, maxEntries = 80, maxValLen = 500) {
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
    .slice(0, 24)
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
    if (!trimmed) return { ...DEFAULT_CATEGORY_SKIN, badgeStyle: { ...DEFAULT_CATEGORY_SKIN.badgeStyle }, groupIcons: {}, itemIcons: {}, semanticIcons: {}, customIcons: {}, palette: [] }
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
  const presetKey = presetKeys.has(rawPreset) ? rawPreset : 'preset-macaron'
  const renderMode = obj.renderMode === 'image' ? 'image' : 'vector'
  const subMode = obj.subMode === 'sticker' ? 'sticker' : 'vector'
  const skinKey = String(obj.skinKey || presetKey).trim().slice(0, 64) || presetKey
  const presetMeta = CATEGORY_SKIN_PRESETS.find((p) => p.key === presetKey)
  const name = String(obj.name || presetMeta?.name || '马卡龙柔底').trim().slice(0, 32)
  const sourceThemeKey = String(obj.sourceThemeKey || '').trim().toLowerCase().slice(0, 64)
  const accentColor = obj.accentColor ? normalizeHexColor(obj.accentColor, '') : ''
  const isDark = Boolean(obj.isDark)

  const rawBadge = obj.badgeStyle && typeof obj.badgeStyle === 'object' ? obj.badgeStyle : {}
  const badgeStyle = {
    bg: typeof rawBadge.bg === 'string' ? rawBadge.bg.trim().slice(0, 48) : '',
    border: typeof rawBadge.border === 'string' ? rawBadge.border.trim().slice(0, 64) : '',
    radius: Number.isFinite(Number(rawBadge.radius)) ? Math.max(0, Math.min(999, Math.round(Number(rawBadge.radius)))) : 999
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
    groupIcons: sanitizeStringMap(obj.groupIcons, 32),
    itemIcons: sanitizeStringMap(obj.itemIcons, 80),
    semanticIcons: sanitizeStringMap(obj.semanticIcons, 48),
    customIcons: sanitizeStringMap(obj.customIcons, 80),
    palette: sanitizePalette(obj.palette)
  }
}

export function serializeCategorySkin(skin) {
  const norm = normalizeCategorySkin(skin)
  return JSON.stringify(norm)
}

function rgbaOf(hex, alpha) {
  const { r, g, b } = hexToRgb(normalizeHexColor(hex, '#FF6B9D'))
  return `rgba(${r}, ${g}, ${b}, ${alpha})`
}

function hashIndex(str, mod) {
  if (!mod || mod <= 0) return 0
  let h = 2166136261
  const s = String(str || '')
  for (let i = 0; i < s.length; i++) {
    h ^= s.charCodeAt(i)
    h = Math.imul(h, 16777619)
  }
  return (h >>> 0) % mod
}

/**
 * 为任意官方主题包推导配套类目皮肤：
 * - 若官方主题配置了 categorySkin（含贴纸图集或定制风格），优先使用；
 * - 否则按主题色系与类别自动推导 0 图高颜值主题配套皮肤，保证全站 25+ 主题都有专属类目皮肤。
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
    const merged = normalizeCategorySkin({
      ...pack.categorySkin,
      sourceThemeKey: pack.categorySkin.sourceThemeKey || pack.key || '',
      accentColor: pack.categorySkin.accentColor || pack.accentColor || '',
      isDark: pack.categorySkin.isDark ?? Boolean(pack.isDark),
      name: pack.categorySkin.name || `${pack.name || '官方主题'}·皮肤`,
      palette: Array.isArray(pack.categorySkin.palette) && pack.categorySkin.palette.length
        ? pack.categorySkin.palette
        : paletteFromPack
    })
    return merged
  }

  // 根据官方主题类目自动挑选最契合的 0 图矢量风格
  let presetKey = 'preset-theme-tint'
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
    renderMode: 'vector',
    presetKey,
    subMode: 'vector',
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
  const presetKey = themeDef.isDark ? 'preset-glass-glow' : 'preset-macaron'
  return normalizeCategorySkin({
    skinKey: `builtin-skin-${themeDef.key || 'default'}`,
    name: `${themeDef.name || '默认'}·皮肤`,
    sourceThemeKey: '',
    renderMode: 'vector',
    presetKey,
    subMode: 'vector',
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
    name: `${savedTheme.name || '我的主题'}·皮肤`,
    sourceThemeKey: '',
    renderMode: 'vector',
    presetKey: dark ? 'preset-glass-glow' : 'preset-theme-tint',
    subMode: 'vector',
    accentColor,
    isDark: Boolean(dark)
  })
}

function optimizeIconUrl(rawUrl) {
  const url = String(rawUrl || '').trim()
  if (!url) return ''
  if (isGifImageUrl(url)) return url
  return buildOptimizedImageUrl(url, { width: 120, quality: 84 }) || url
}

/**
 * 核心 4 级解析引擎：计算任意类目在当前皮肤与主题下的渲染结果
 *
 * 优先级：
 * 1. 当前用户个人皮肤的单类目 DIY 图（skin.customIcons[key]，仅对当前账号生效，不污染共享账本同伴）
 * 2. 当前皮肤精确子类图（skin.itemIcons[key]）
 * 3. 当前皮肤大类图 / 语义槽位图（groupIcons[key] / semanticIcons[iconName] / subMode==='sticker' 下的大类或贴纸池）
 * 4. 矢量风格兜底（按 presetKey + 当前主题强调色渲染）
 */
export function resolveCategorySkinVisual(itemInput, skinInput = null, themeInput = null, allCategories = []) {
  const item = typeof itemInput === 'string' ? { key: itemInput } : (itemInput || {})
  const key = String(item.key || item.categoryKey || '').trim().toLowerCase()
  const parentKey = String(item.parentKey || '').trim().toLowerCase()
  const skin = normalizeCategorySkin(skinInput || activeCategorySkinRef.value)

  // 基础类目语义视觉（含内置覆写 & 自定义配色图标）
  const base = getCategoryVisual(key, allCategories)
  const resolvedIconName = (item.iconName && ICON_PATHS[item.iconName]) ? item.iconName : base.icon
  const baseColor = item.color || base.color || '#FF6B9D'
  const baseBg = item.bgColor || base.bg || '#FFF0F6'

  const themeAccent = skin.accentColor || themeInput?.accentSolid || '#FF6B9D'
  const dark = Boolean(themeInput?.isDark ?? skin.isDark)

  // 计算不同风格下的容器与图标配色
  const makeVectorStyle = () => {
    const preset = skin.presetKey || 'preset-macaron'
    if (preset === 'preset-theme-tint') {
      return {
        mode: 'vector',
        imageUrl: '',
        icon: resolvedIconName,
        color: dark ? '#F8FAFC' : themeAccent,
        bg: skin.badgeStyle.bg || rgbaOf(themeAccent, dark ? 0.24 : 0.13),
        border: skin.badgeStyle.border || `1rpx solid ${rgbaOf(themeAccent, dark ? 0.36 : 0.22)}`,
        shadow: ''
      }
    }
    if (preset === 'preset-journal-outline') {
      const ink = dark ? '#E2E8F0' : '#334155'
      return {
        mode: 'vector',
        imageUrl: '',
        icon: resolvedIconName,
        color: dark ? '#F8FAFC' : baseColor,
        bg: skin.badgeStyle.bg || (dark ? 'rgba(30, 41, 59, 0.88)' : '#FFFDF8'),
        border: skin.badgeStyle.border || `2.5rpx solid ${ink}`,
        shadow: dark ? '0 3rpx 0 rgba(15,23,42,0.5)' : '0 3rpx 0 rgba(51,65,85,0.16)'
      }
    }
    if (preset === 'preset-glass-glow') {
      return {
        mode: 'vector',
        imageUrl: '',
        icon: resolvedIconName,
        color: dark ? '#F8FAFC' : baseColor,
        bg: skin.badgeStyle.bg || (dark ? rgbaOf(baseColor, 0.26) : rgbaOf(baseColor, 0.14)),
        border: skin.badgeStyle.border || `1.5rpx solid ${dark ? 'rgba(255,255,255,0.22)' : 'rgba(255,255,255,0.85)'}`,
        shadow: dark ? `0 4rpx 14rpx ${rgbaOf(baseColor, 0.28)}` : `0 4rpx 12rpx ${rgbaOf(baseColor, 0.14)}`
      }
    }
    if (preset === 'preset-minimal-flat') {
      return {
        mode: 'vector',
        imageUrl: '',
        icon: resolvedIconName,
        color: dark ? '#E2E8F0' : '#334155',
        bg: skin.badgeStyle.bg || (dark ? 'rgba(255,255,255,0.10)' : '#F1F5F9'),
        border: skin.badgeStyle.border || 'none',
        shadow: ''
      }
    }
    // 默认 preset-macaron
    return {
      mode: 'vector',
      imageUrl: '',
      icon: resolvedIconName,
      color: dark ? '#F8FAFC' : baseColor,
      bg: skin.badgeStyle.bg || (dark ? rgbaOf(baseColor, 0.24) : baseBg),
      border: skin.badgeStyle.border || 'none',
      shadow: ''
    }
  }

  // 1. 单类目锁定图片（仅读当前用户个人皮肤 skin.customIcons，彻底隔离共享账本同伴的主题配色）
  const directCustomUrl = skin.customIcons[key] || ''
  if (directCustomUrl) {
    return {
      mode: 'image',
      imageUrl: optimizeIconUrl(directCustomUrl),
      rawImageUrl: directCustomUrl,
      icon: resolvedIconName,
      color: baseColor,
      bg: skin.badgeStyle.bg || (dark ? 'rgba(255,255,255,0.10)' : '#FFFFFF'),
      border: skin.badgeStyle.border || `1rpx solid ${dark ? 'rgba(255,255,255,0.14)' : 'rgba(15,23,42,0.06)'}`,
      shadow: ''
    }
  }

  // 2 & 3. 贴纸皮肤图片解析
  if (skin.renderMode === 'image') {
    let matchedUrl = ''
    if (skin.itemIcons[key]) {
      matchedUrl = skin.itemIcons[key]
    } else if (skin.groupIcons[key]) {
      matchedUrl = skin.groupIcons[key]
    } else if (skin.semanticIcons[resolvedIconName]) {
      matchedUrl = skin.semanticIcons[resolvedIconName]
    } else if (skin.subMode === 'sticker') {
      if (parentKey && skin.groupIcons[parentKey]) {
        matchedUrl = skin.groupIcons[parentKey]
      } else if (skin.palette.length > 0) {
        matchedUrl = skin.palette[hashIndex(key || resolvedIconName, skin.palette.length)].url
      }
    }
    if (matchedUrl) {
      return {
        mode: 'image',
        imageUrl: optimizeIconUrl(matchedUrl),
        rawImageUrl: matchedUrl,
        icon: resolvedIconName,
        color: baseColor,
        bg: skin.badgeStyle.bg || (dark ? 'rgba(255,255,255,0.10)' : '#FFFFFF'),
        border: skin.badgeStyle.border || `1rpx solid ${dark ? 'rgba(255,255,255,0.14)' : 'rgba(15,23,42,0.06)'}`,
        shadow: ''
      }
    }
  }

  // 4. 矢量风格兜底
  return makeVectorStyle()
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
