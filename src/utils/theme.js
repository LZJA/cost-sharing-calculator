import { computed, ref } from 'vue'

export const THEME_STORAGE_KEY = 'app_theme_key_v1'
export const CUSTOM_THEME_STORAGE_KEY = 'app_custom_theme_v1'
export const SAVED_CUSTOM_THEMES_STORAGE_KEY = 'app_saved_custom_themes_v2'
export const DEFAULT_THEME_KEY = 'mint-sakura'
export const CUSTOM_THEME_KEY = 'custom'

export const MAX_SAVED_CUSTOM_THEMES = 30

export const DEFAULT_CUSTOM_THEME = {
  bgColor: '#FFEAF2',
  bgMode: 'soft-gradient', // "solid" | "soft-gradient"
  accentColor: '#FF4D8D',
  bgImage: '',
  bgMask: 15,
  activeSavedId: '',
  activeSavedName: ''
}

export function normalizeHexColor(raw, fallback = '#FFEAF2') {
  const s = String(raw || '').trim()
  const hex = s.startsWith('#') ? s.slice(1) : s
  if (/^[0-9a-fA-F]{6}$/.test(hex)) return `#${hex.toUpperCase()}`
  if (/^[0-9a-fA-F]{3}$/.test(hex)) {
    return `#${hex[0]}${hex[0]}${hex[1]}${hex[1]}${hex[2]}${hex[2]}`.toUpperCase()
  }
  return fallback
}

export function hexToRgb(hex) {
  const norm = normalizeHexColor(hex, '#FFEAF2').slice(1)
  return {
    r: parseInt(norm.slice(0, 2), 16),
    g: parseInt(norm.slice(2, 4), 16),
    b: parseInt(norm.slice(4, 6), 16)
  }
}

export function isDarkColor(hex) {
  const { r, g, b } = hexToRgb(hex)
  return 0.299 * r + 0.587 * g + 0.114 * b < 138
}

export function hsvToHex(h, s, v) {
  const hh = (((Number(h) || 0) % 360) + 360) % 360
  const ss = Math.max(0, Math.min(1, Number(s) || 0))
  const vv = Math.max(0, Math.min(1, Number(v) || 0))
  const c = vv * ss
  const x = c * (1 - Math.abs(((hh / 60) % 2) - 1))
  const m = vv - c
  let r = 0,
    g = 0,
    b = 0
  if (hh < 60) {
    r = c
    g = x
  } else if (hh < 120) {
    r = x
    g = c
  } else if (hh < 180) {
    g = c
    b = x
  } else if (hh < 240) {
    g = x
    b = c
  } else if (hh < 300) {
    r = x
    b = c
  } else {
    r = c
    b = x
  }
  const to2 = (n) =>
    Math.round((n + m) * 255)
      .toString(16)
      .padStart(2, '0')
  return `#${to2(r)}${to2(g)}${to2(b)}`.toUpperCase()
}

export function hexToHsv(hex) {
  const rgb = hexToRgb(hex)
  const r = rgb.r / 255
  const g = rgb.g / 255
  const b = rgb.b / 255
  const max = Math.max(r, g, b)
  const min = Math.min(r, g, b)
  const d = max - min
  let h = 0
  if (d !== 0) {
    if (max === r) h = 60 * (((g - b) / d) % 6)
    else if (max === g) h = 60 * ((b - r) / d + 2)
    else h = 60 * ((r - g) / d + 4)
  }
  if (h < 0) h += 360
  return { h: Math.round(h), s: max === 0 ? 0 : d / max, v: max }
}

function mixHex(hexA, hexB, weightB = 0.5) {
  const a = hexToRgb(hexA)
  const b = hexToRgb(hexB)
  const w = Math.max(0, Math.min(1, weightB))
  const mix = (x, y) =>
    Math.round(x * (1 - w) + y * w)
      .toString(16)
      .padStart(2, '0')
  return `#${mix(a.r, b.r)}${mix(a.g, b.g)}${mix(a.b, b.b)}`.toUpperCase()
}

export function extractCoverImageFromHomeLayout(layoutInput) {
  let obj = layoutInput
  if (typeof layoutInput === 'string') {
    try {
      obj = JSON.parse(layoutInput)
    } catch (_) {
      obj = null
    }
  }
  const cards = Array.isArray(obj?.cards) ? obj.cards : []
  const firstSlideImg = (c) => {
    if (c?.bgImage) return String(c.bgImage).trim().slice(0, 500)
    const styles = c?.slideStyles && typeof c.slideStyles === 'object' ? Object.values(c.slideStyles) : []
    const found = styles.find((s) => s?.bgImage)?.bgImage
    return found ? String(found).trim().slice(0, 500) : ''
  }
  for (const c of cards) {
    if (c?.type === 'poster') {
      const img = firstSlideImg(c)
      if (img) return img
    }
  }
  for (const c of cards) {
    const img = firstSlideImg(c)
    if (img) return img
  }
  return ''
}

export function normalizeSavedCustomTheme(raw, idx = 0) {
  if (!raw || typeof raw !== 'object') return null
  const rawId = String(raw.id || raw.themeUid || '')
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9-]/g, '')
    .slice(0, 36)
  const id = rawId || `ut-${Date.now().toString(36)}-${idx}`
  const rawName = String(raw.name || '')
    .trim()
    .slice(0, 16)
  const name = rawName || `我的主题 ${idx + 1}`
  const category =
    String(raw.category || 'custom')
      .trim()
      .toLowerCase()
      .replace(/[^a-z0-9_-]/g, '')
      .slice(0, 24) || 'custom'
  const bgColor = normalizeHexColor(raw.bgColor, DEFAULT_CUSTOM_THEME.bgColor)
  const accentColor = normalizeHexColor(raw.accentColor, DEFAULT_CUSTOM_THEME.accentColor)
  const bgMode = raw.bgMode === 'solid' ? 'solid' : 'soft-gradient'
  const bgImage = typeof raw.bgImage === 'string' ? raw.bgImage.trim().slice(0, 500) : ''
  const bgMask = Math.max(0, Math.min(80, Math.round(Number(raw.bgMask ?? DEFAULT_CUSTOM_THEME.bgMask) || 0)))
  let homeLayoutJson = ''
  if (typeof raw.homeLayoutJson === 'string' && raw.homeLayoutJson.trim()) {
    homeLayoutJson = raw.homeLayoutJson.trim()
  } else if (raw.homeLayout && typeof raw.homeLayout === 'object') {
    try {
      homeLayoutJson = JSON.stringify(raw.homeLayout)
    } catch (_) {}
  }
  const includeHomeLayout = Boolean(raw.includeHomeLayout && homeLayoutJson)
  let categorySkinJson = ''
  if (typeof raw.categorySkinJson === 'string' && raw.categorySkinJson.trim()) {
    categorySkinJson = raw.categorySkinJson.trim()
  } else if (raw.categorySkin && typeof raw.categorySkin === 'object') {
    try {
      categorySkinJson = JSON.stringify(raw.categorySkin)
    } catch (_) {}
  }
  const includeCategorySkin = Boolean(raw.includeCategorySkin && categorySkinJson)
  const coverImage =
    typeof raw.coverImage === 'string' && raw.coverImage.trim()
      ? raw.coverImage.trim().slice(0, 500)
      : includeHomeLayout
        ? extractCoverImageFromHomeLayout(homeLayoutJson)
        : bgImage
  const updatedAt = Number(raw.updatedAt) > 0 ? Math.round(Number(raw.updatedAt)) : Date.now()
  return {
    id,
    name,
    category,
    bgColor,
    bgMode,
    accentColor,
    bgImage,
    bgMask,
    includeHomeLayout,
    homeLayoutJson: includeHomeLayout ? homeLayoutJson : '',
    includeCategorySkin,
    categorySkinJson: includeCategorySkin ? categorySkinJson : '',
    coverImage,
    updatedAt
  }
}

export function normalizeCustomTheme(raw) {
  let obj = raw
  if (typeof raw === 'string') {
    try {
      obj = JSON.parse(raw)
    } catch (_) {
      obj = null
    }
  }
  if (!obj || typeof obj !== 'object') return { ...DEFAULT_CUSTOM_THEME }
  const bgColor = normalizeHexColor(obj.bgColor, DEFAULT_CUSTOM_THEME.bgColor)
  const accentColor = normalizeHexColor(obj.accentColor, DEFAULT_CUSTOM_THEME.accentColor)
  const bgMode = obj.bgMode === 'solid' ? 'solid' : 'soft-gradient'
  const bgImage = typeof obj.bgImage === 'string' ? obj.bgImage.trim().slice(0, 500) : ''
  const bgMask = Math.max(0, Math.min(80, Math.round(Number(obj.bgMask ?? DEFAULT_CUSTOM_THEME.bgMask) || 0)))
  const activeSavedId =
    typeof obj.activeSavedId === 'string'
      ? obj.activeSavedId
          .trim()
          .toLowerCase()
          .replace(/[^a-z0-9-]/g, '')
          .slice(0, 36)
      : ''
  const activeSavedName = typeof obj.activeSavedName === 'string' ? obj.activeSavedName.trim().slice(0, 16) : ''
  return { bgColor, bgMode, accentColor, bgImage, bgMask, activeSavedId, activeSavedName }
}

export function normalizeSavedThemeList(rawList) {
  let arr = rawList
  if (typeof rawList === 'string') {
    try {
      arr = JSON.parse(rawList)
    } catch (_) {
      arr = null
    }
  }
  if (!Array.isArray(arr)) return []
  const seen = new Set()
  return arr
    .map((item, idx) => normalizeSavedCustomTheme(item, idx))
    .filter((item) => {
      if (!item || seen.has(item.id)) return false
      seen.add(item.id)
      return true
    })
    .slice(0, MAX_SAVED_CUSTOM_THEMES)
}

export function buildCustomThemeDefinition(rawCustom) {
  const isItemEntry = Boolean(rawCustom && typeof rawCustom === 'object' && (rawCustom.id || rawCustom.themeUid))
  const c = normalizeCustomTheme(rawCustom)
  const entry = isItemEntry ? normalizeSavedCustomTheme(rawCustom, 0) : null
  const savedId = entry?.id || c.activeSavedId || ''
  const displayName = entry?.name || c.activeSavedName || (typeof rawCustom?.name === 'string' && rawCustom.name.trim()) || '自定义纯色'
  const dark = isDarkColor(c.bgColor)
  const accentRgb = hexToRgb(c.accentColor)
  const accentDark = isDarkColor(c.accentColor)
  const accentLighter = mixHex(c.accentColor, '#FFFFFF', 0.22)
  const bgBottom = dark ? mixHex(c.bgColor, '#0B1020', 0.35) : mixHex(c.bgColor, '#FFFFFF', 0.55)
  const bgCss = c.bgMode === 'solid' ? c.bgColor : `linear-gradient(180deg, ${c.bgColor} 0%, ${bgBottom} 100%)`

  return {
    key: isItemEntry ? entry.id : CUSTOM_THEME_KEY,
    savedId,
    isCustomSaved: Boolean(isItemEntry),
    includeHomeLayout: Boolean(entry?.includeHomeLayout),
    homeLayoutJson: entry?.homeLayoutJson || '',
    includeCategorySkin: Boolean(entry?.includeCategorySkin),
    categorySkinJson: entry?.categorySkinJson || '',
    coverImage: entry?.coverImage || '',
    category: entry?.category || 'custom',
    name: displayName,
    tagline: entry?.includeHomeLayout ? `${c.bgColor} · 含首页装扮与贴图` : `${c.bgColor} · ${c.bgMode === 'solid' ? '纯色平铺' : '柔光渐变'}`,
    group: dark ? 'dark' : 'light',
    isDark: dark,
    bg: bgCss,
    cardBg: dark ? 'rgba(26, 34, 54, 0.86)' : 'rgba(255, 255, 255, 0.92)',
    cardSolid: dark ? '#1a2236' : '#ffffff',
    cardBorder: dark ? 'rgba(255, 255, 255, 0.14)' : 'rgba(255, 255, 255, 0.88)',
    cardShadow: dark ? '0 10rpx 30rpx rgba(0, 0, 0, 0.32)' : '0 8rpx 26rpx rgba(15, 23, 42, 0.08)',
    surfaceSoft: dark ? 'rgba(255, 255, 255, 0.08)' : mixHex(c.bgColor, '#FFFFFF', 0.72),
    surfaceInput: dark ? 'rgba(255, 255, 255, 0.09)' : '#f7f9fc',
    inputBorder: dark ? 'rgba(255, 255, 255, 0.16)' : mixHex(c.bgColor, '#CBD5E1', 0.45),
    textMain: dark ? '#f1f5f9' : '#2f3e4e',
    textSub: dark ? '#cbd5e1' : '#5a6b7d',
    textMuted: dark ? '#94a3b8' : '#7d8da0',
    divider: dark ? 'rgba(255, 255, 255, 0.12)' : 'rgba(15, 23, 42, 0.09)',
    accent: `linear-gradient(135deg, ${c.accentColor} 0%, ${accentLighter} 100%)`,
    accentSolid: c.accentColor,
    accentText: accentDark ? '#ffffff' : '#1f2937',
    badgeBg: `rgba(${accentRgb.r}, ${accentRgb.g}, ${accentRgb.b}, ${dark ? 0.22 : 0.12})`,
    badgeText: dark ? accentLighter : c.accentColor,
    pillBg: `rgba(${accentRgb.r}, ${accentRgb.g}, ${accentRgb.b}, ${dark ? 0.16 : 0.09})`,
    incColor: dark ? '#4ade80' : '#16a34a',
    navFront: dark ? '#ffffff' : '#000000',
    navBg: c.bgColor,
    tabBg: dark ? mixHex(c.bgColor, '#090d1a', 0.5) : '#ffffff',
    tabColor: dark ? '#7c8ba1' : '#8a9db2',
    tabSelected: c.accentColor,
    tabBorder: dark ? 'black' : 'white',
    swatches: [c.bgColor, bgBottom, c.accentColor],
    custom: entry || c
  }
}

export function buildSavedThemeList(rawList) {
  return normalizeSavedThemeList(rawList).map((item) => buildCustomThemeDefinition(item))
}

/**
 * 全站 21 套高辨识度主题（12 套浅色意境 + 9 套暗夜玻璃）
 * 纯 CSS 变量驱动，零额外图片体积，所有 hex 严格满足微信 setNavigationBarColor / setTabBarStyle 规范。
 */
export const APP_THEMES = [
  // ==================== 浅色意境系列（12 套） ====================
  {
    key: 'mint-sakura',
    name: '薄荷樱花',
    tagline: '经典默认 · 甜美治愈',
    group: 'light',
    isDark: false,
    bg: 'linear-gradient(135deg, #a8edea 0%, #fed6e3 50%, #ffecd2 100%)',
    cardBg: 'rgba(255, 255, 255, 0.92)',
    cardSolid: '#ffffff',
    cardBorder: 'rgba(255, 255, 255, 0.9)',
    cardShadow: '0 10rpx 30rpx rgba(90, 124, 154, 0.1)',
    surfaceSoft: '#f5f9fc',
    surfaceInput: '#f7fafd',
    inputBorder: '#e2ebf2',
    textMain: '#2f4860',
    textSub: '#5a7c9a',
    textMuted: '#7a93aa',
    divider: 'rgba(90, 124, 154, 0.14)',
    accent: 'linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%)',
    accentSolid: '#ff6b9d',
    accentText: '#ffffff',
    badgeBg: '#fff0f6',
    badgeText: '#d64580',
    pillBg: '#fff5f9',
    incColor: '#16a34a',
    navFront: '#000000',
    navBg: '#a8edea',
    tabBg: '#ffffff',
    tabColor: '#8a9db2',
    tabSelected: '#ff6b9d',
    tabBorder: 'white',
    swatches: ['#a8edea', '#fed6e3', '#ff6b9d']
  },
  {
    key: 'wood-tea',
    name: '原木茶室',
    tagline: '木系 · 胡桃暖木',
    group: 'light',
    isDark: false,
    bg: 'radial-gradient(circle at 90% 8%, rgba(217, 155, 92, 0.42) 0%, transparent 48%), linear-gradient(145deg, #c69c72 0%, #dfc2a1 45%, #efe0cc 100%)',
    cardBg: 'rgba(255, 251, 245, 0.93)',
    cardSolid: '#fffbf5',
    cardBorder: 'rgba(168, 120, 74, 0.24)',
    cardShadow: '0 10rpx 28rpx rgba(92, 58, 33, 0.14)',
    surfaceSoft: '#f8efe4',
    surfaceInput: '#faf4ec',
    inputBorder: '#e5d4c0',
    textMain: '#432818',
    textSub: '#6f4e37',
    textMuted: '#8b684d',
    divider: 'rgba(139, 104, 77, 0.18)',
    accent: 'linear-gradient(135deg, #9c5a2d 0%, #c87d4b 100%)',
    accentSolid: '#9c5a2d',
    accentText: '#ffffff',
    badgeBg: '#f6e7d8',
    badgeText: '#8c4a1f',
    pillBg: '#f8efe4',
    incColor: '#3f7d4c',
    navFront: '#000000',
    navBg: '#c69c72',
    tabBg: '#fffbf5',
    tabColor: '#9c826c',
    tabSelected: '#9c5a2d',
    tabBorder: 'white',
    swatches: ['#9c5a2d', '#c69c72', '#efe0cc']
  },
  {
    key: 'ocean-tide',
    name: '蔚蓝潮汐',
    tagline: '海系 · 冰爽浪涌',
    group: 'light',
    isDark: false,
    bg: 'radial-gradient(circle at 18% 8%, rgba(56, 189, 248, 0.42) 0%, transparent 46%), linear-gradient(145deg, #0284c7 0%, #38bdf8 46%, #bae6fd 100%)',
    cardBg: 'rgba(255, 255, 255, 0.92)',
    cardSolid: '#ffffff',
    cardBorder: 'rgba(255, 255, 255, 0.78)',
    cardShadow: '0 10rpx 28rpx rgba(3, 105, 161, 0.16)',
    surfaceSoft: '#f0f9ff',
    surfaceInput: '#f4faff',
    inputBorder: '#cbe5f7',
    textMain: '#0c4a6e',
    textSub: '#2d6a8e',
    textMuted: '#4c7b96',
    divider: 'rgba(2, 132, 199, 0.15)',
    accent: 'linear-gradient(135deg, #0284c7 0%, #0ea5e9 100%)',
    accentSolid: '#0284c7',
    accentText: '#ffffff',
    badgeBg: '#e0f2fe',
    badgeText: '#0369a1',
    pillBg: '#f0f9ff',
    incColor: '#0f9d76',
    navFront: '#000000',
    navBg: '#38bdf8',
    tabBg: '#ffffff',
    tabColor: '#7ea1b8',
    tabSelected: '#0284c7',
    tabBorder: 'white',
    swatches: ['#0284c7', '#38bdf8', '#bae6fd']
  },
  {
    key: 'forest-pine',
    name: '秘境松林',
    tagline: '森系 · 苔藓冷杉',
    group: 'light',
    isDark: false,
    bg: 'radial-gradient(circle at 86% 10%, rgba(217, 249, 157, 0.4) 0%, transparent 45%), linear-gradient(145deg, #2d6a4f 0%, #52b788 48%, #c7ead5 100%)',
    cardBg: 'rgba(252, 255, 252, 0.93)',
    cardSolid: '#fcfffc',
    cardBorder: 'rgba(255, 255, 255, 0.72)',
    cardShadow: '0 10rpx 28rpx rgba(27, 67, 50, 0.16)',
    surfaceSoft: '#edf9f0',
    surfaceInput: '#f2fbf4',
    inputBorder: '#cce8d5',
    textMain: '#1b4332',
    textSub: '#34634e',
    textMuted: '#4d7c65',
    divider: 'rgba(45, 106, 79, 0.16)',
    accent: 'linear-gradient(135deg, #2d6a4f 0%, #40916c 100%)',
    accentSolid: '#2d6a4f',
    accentText: '#ffffff',
    badgeBg: '#d8f3dc',
    badgeText: '#1b4332',
    pillBg: '#edf9f0',
    incColor: '#15803d',
    navFront: '#000000',
    navBg: '#52b788',
    tabBg: '#fcfffc',
    tabColor: '#7ea18e',
    tabSelected: '#2d6a4f',
    tabBorder: 'white',
    swatches: ['#2d6a4f', '#52b788', '#c7ead5']
  },
  {
    key: 'summer-sun',
    name: '盛夏烈阳',
    tagline: '太阳热烈 · 炙热橘金',
    group: 'light',
    isDark: false,
    bg: 'radial-gradient(circle at 86% 10%, rgba(255, 241, 118, 0.76) 0%, transparent 40%), linear-gradient(145deg, #ff5e3a 0%, #ff8c42 46%, #ffd166 100%)',
    cardBg: 'rgba(255, 253, 250, 0.93)',
    cardSolid: '#fffdfa',
    cardBorder: 'rgba(255, 255, 255, 0.8)',
    cardShadow: '0 10rpx 28rpx rgba(194, 65, 12, 0.18)',
    surfaceSoft: '#fff7ed',
    surfaceInput: '#fff9f2',
    inputBorder: '#fed7aa',
    textMain: '#7c2d12',
    textSub: '#9a3412',
    textMuted: '#b45309',
    divider: 'rgba(234, 88, 12, 0.16)',
    accent: 'linear-gradient(135deg, #f95738 0%, #ff9234 100%)',
    accentSolid: '#ea580c',
    accentText: '#ffffff',
    badgeBg: '#ffedd5',
    badgeText: '#c2410c',
    pillBg: '#fff7ed',
    incColor: '#15803d',
    navFront: '#000000',
    navBg: '#ff8c42',
    tabBg: '#fffdfa',
    tabColor: '#b8896c',
    tabSelected: '#ea580c',
    tabBorder: 'white',
    swatches: ['#ff5e3a', '#ff8c42', '#ffd166']
  },
  {
    key: 'sunflower-field',
    name: '梵高花田',
    tagline: '向日葵 · 明黄橄榄',
    group: 'light',
    isDark: false,
    bg: 'radial-gradient(circle at 16% 12%, rgba(254, 240, 138, 0.85) 0%, transparent 45%), linear-gradient(145deg, #f5b700 0%, #ffd95a 50%, #e9f2c8 100%)',
    cardBg: 'rgba(255, 254, 247, 0.94)',
    cardSolid: '#fffef7',
    cardBorder: 'rgba(255, 255, 255, 0.84)',
    cardShadow: '0 10rpx 26rpx rgba(133, 77, 14, 0.14)',
    surfaceSoft: '#fefce8',
    surfaceInput: '#fefdf2',
    inputBorder: '#f3e39b',
    textMain: '#5c3409',
    textSub: '#7c5522',
    textMuted: '#8a6d3b',
    divider: 'rgba(161, 98, 7, 0.16)',
    accent: 'linear-gradient(135deg, #d97706 0%, #eab308 100%)',
    accentSolid: '#ca8a04',
    accentText: '#ffffff',
    badgeBg: '#ecfccb',
    badgeText: '#4d7c0f',
    pillBg: '#fefce8',
    incColor: '#4d7c0f',
    navFront: '#000000',
    navBg: '#ffd95a',
    tabBg: '#fffef7',
    tabColor: '#a8925d',
    tabSelected: '#ca8a04',
    tabBorder: 'white',
    swatches: ['#f5b700', '#ffd95a', '#65a30d']
  },
  {
    key: 'sunset-coast',
    name: '橘海晚霞',
    tagline: '暮色海岸 · 紫霞熔金',
    group: 'light',
    isDark: false,
    bg: 'radial-gradient(circle at 80% 82%, rgba(253, 186, 116, 0.72) 0%, transparent 48%), linear-gradient(145deg, #7c5295 0%, #e07a9a 48%, #fcb69f 100%)',
    cardBg: 'rgba(255, 250, 252, 0.92)',
    cardSolid: '#fffafc',
    cardBorder: 'rgba(255, 255, 255, 0.78)',
    cardShadow: '0 10rpx 28rpx rgba(107, 45, 92, 0.18)',
    surfaceSoft: '#fff1f5',
    surfaceInput: '#fff5f8',
    inputBorder: '#f3d4e2',
    textMain: '#4a2040',
    textSub: '#733c63',
    textMuted: '#8e5a7c',
    divider: 'rgba(190, 75, 130, 0.16)',
    accent: 'linear-gradient(135deg, #c05689 0%, #f08a7c 100%)',
    accentSolid: '#c05689',
    accentText: '#ffffff',
    badgeBg: '#fce7f3',
    badgeText: '#9d174d',
    pillBg: '#fff1f5',
    incColor: '#15803d',
    navFront: '#000000',
    navBg: '#e07a9a',
    tabBg: '#fffafc',
    tabColor: '#a37b94',
    tabSelected: '#c05689',
    tabBorder: 'white',
    swatches: ['#7c5295', '#e07a9a', '#fcb69f']
  },
  {
    key: 'kyoto-maple',
    name: '京都红叶',
    tagline: '秋枫系 · 绯红暖茶',
    group: 'light',
    isDark: false,
    bg: 'radial-gradient(circle at 14% 12%, rgba(252, 165, 165, 0.46) 0%, transparent 45%), linear-gradient(145deg, #b83b3b 0%, #df7a57 48%, #f4dcc4 100%)',
    cardBg: 'rgba(255, 251, 247, 0.94)',
    cardSolid: '#fffbf7',
    cardBorder: 'rgba(255, 255, 255, 0.78)',
    cardShadow: '0 10rpx 28rpx rgba(127, 29, 29, 0.16)',
    surfaceSoft: '#fff4f2',
    surfaceInput: '#fff7f5',
    inputBorder: '#f0d3cd',
    textMain: '#5c1d1d',
    textSub: '#803d33',
    textMuted: '#9a5b4a',
    divider: 'rgba(185, 59, 59, 0.16)',
    accent: 'linear-gradient(135deg, #b83b3b 0%, #e06d53 100%)',
    accentSolid: '#b83b3b',
    accentText: '#ffffff',
    badgeBg: '#fee2e2',
    badgeText: '#991b1b',
    pillBg: '#fff4f2',
    incColor: '#2f7d4b',
    navFront: '#000000',
    navBg: '#df7a57',
    tabBg: '#fffbf7',
    tabColor: '#a67d75',
    tabSelected: '#b83b3b',
    tabBorder: 'white',
    swatches: ['#b83b3b', '#df7a57', '#f4dcc4']
  },
  {
    key: 'alpine-snow',
    name: '雪山初霁',
    tagline: '冰川白 · 清冷纯净',
    group: 'light',
    isDark: false,
    bg: 'radial-gradient(circle at 82% 10%, rgba(147, 197, 253, 0.42) 0%, transparent 48%), linear-gradient(150deg, #cfe0f5 0%, #eaf2fb 52%, #f8fbff 100%)',
    cardBg: 'rgba(255, 255, 255, 0.94)',
    cardSolid: '#ffffff',
    cardBorder: 'rgba(191, 219, 254, 0.75)',
    cardShadow: '0 10rpx 26rpx rgba(37, 99, 235, 0.09)',
    surfaceSoft: '#f1f6fd',
    surfaceInput: '#f5f9ff',
    inputBorder: '#d5e4f8',
    textMain: '#1e293b',
    textSub: '#475569',
    textMuted: '#64748b',
    divider: 'rgba(59, 130, 246, 0.14)',
    accent: 'linear-gradient(135deg, #2563eb 0%, #60a5fa 100%)',
    accentSolid: '#2563eb',
    accentText: '#ffffff',
    badgeBg: '#dbeafe',
    badgeText: '#1d4ed8',
    pillBg: '#f1f6fd',
    incColor: '#15803d',
    navFront: '#000000',
    navBg: '#cfe0f5',
    tabBg: '#ffffff',
    tabColor: '#8ca0b8',
    tabSelected: '#2563eb',
    tabBorder: 'white',
    swatches: ['#2563eb', '#93c5fd', '#eaf2fb']
  },
  {
    key: 'provence-lavender',
    name: '普罗旺斯',
    tagline: '薰衣草田 · 法式紫海',
    group: 'light',
    isDark: false,
    bg: 'radial-gradient(circle at 88% 10%, rgba(254, 240, 138, 0.58) 0%, transparent 42%), linear-gradient(145deg, #a78bfa 0%, #d8c8ff 48%, #f9f0ff 100%)',
    cardBg: 'rgba(255, 253, 255, 0.93)',
    cardSolid: '#fffdff',
    cardBorder: 'rgba(255, 255, 255, 0.84)',
    cardShadow: '0 10rpx 28rpx rgba(109, 40, 217, 0.14)',
    surfaceSoft: '#f7f3ff',
    surfaceInput: '#faf7ff',
    inputBorder: '#e2d5fc',
    textMain: '#3b1d6c',
    textSub: '#5f4391',
    textMuted: '#7c65a6',
    divider: 'rgba(124, 58, 237, 0.16)',
    accent: 'linear-gradient(135deg, #7c3aed 0%, #a78bfa 100%)',
    accentSolid: '#7c3aed',
    accentText: '#ffffff',
    badgeBg: '#f3e8ff',
    badgeText: '#6d28d9',
    pillBg: '#f7f3ff',
    incColor: '#15803d',
    navFront: '#000000',
    navBg: '#d8c8ff',
    tabBg: '#fffdff',
    tabColor: '#9884b8',
    tabSelected: '#7c3aed',
    tabBorder: 'white',
    swatches: ['#7c3aed', '#a78bfa', '#fef08a']
  },
  {
    key: 'ink-porcelain',
    name: '青花瓷韵',
    tagline: '水墨江南 · 靛蓝朱砂',
    group: 'light',
    isDark: false,
    bg: 'radial-gradient(circle at 86% 12%, rgba(200, 75, 49, 0.16) 0%, transparent 38%), linear-gradient(150deg, #b8cce0 0%, #dce6f0 48%, #f6f3eb 100%)',
    cardBg: 'rgba(253, 251, 246, 0.94)',
    cardSolid: '#fdfbf6',
    cardBorder: 'rgba(43, 91, 132, 0.18)',
    cardShadow: '0 10rpx 26rpx rgba(30, 58, 95, 0.13)',
    surfaceSoft: '#f2f5f8',
    surfaceInput: '#f7f6f1',
    inputBorder: '#d5dee8',
    textMain: '#1e3a5f',
    textSub: '#416180',
    textMuted: '#607d98',
    divider: 'rgba(43, 91, 132, 0.16)',
    accent: 'linear-gradient(135deg, #2b5b84 0%, #4b7ea8 100%)',
    accentSolid: '#2b5b84',
    accentText: '#ffffff',
    badgeBg: '#fdebe8',
    badgeText: '#c84b31',
    pillBg: '#f2f5f8',
    incColor: '#2f7d4b',
    navFront: '#000000',
    navBg: '#b8cce0',
    tabBg: '#fdfbf6',
    tabColor: '#7e93a8',
    tabSelected: '#2b5b84',
    tabBorder: 'white',
    swatches: ['#2b5b84', '#f6f3eb', '#c84b31']
  },
  {
    key: 'monet-lily',
    name: '莫奈睡莲',
    tagline: '印象水彩 · 湖青莲粉',
    group: 'light',
    isDark: false,
    bg: 'radial-gradient(circle at 86% 18%, rgba(249, 168, 212, 0.44) 0%, transparent 46%), linear-gradient(145deg, #8ecae6 0%, #cde7db 50%, #f8dce6 100%)',
    cardBg: 'rgba(255, 254, 252, 0.93)',
    cardSolid: '#fffefc',
    cardBorder: 'rgba(255, 255, 255, 0.84)',
    cardShadow: '0 10rpx 26rpx rgba(74, 144, 138, 0.13)',
    surfaceSoft: '#eff8f6',
    surfaceInput: '#f4faf8',
    inputBorder: '#cfe6e2',
    textMain: '#254c4e',
    textSub: '#466f71',
    textMuted: '#658b8c',
    divider: 'rgba(74, 144, 138, 0.16)',
    accent: 'linear-gradient(135deg, #3d8b85 0%, #76b6ac 100%)',
    accentSolid: '#3d8b85',
    accentText: '#ffffff',
    badgeBg: '#fce7f3',
    badgeText: '#be185d',
    pillBg: '#eff8f6',
    incColor: '#1f9d6b',
    navFront: '#000000',
    navBg: '#8ecae6',
    tabBg: '#fffefc',
    tabColor: '#7ea19f',
    tabSelected: '#3d8b85',
    tabBorder: 'white',
    swatches: ['#3d8b85', '#8ecae6', '#f472b6']
  },

  // ==================== 暗夜玻璃系列（9 套） ====================
  {
    key: 'cosmic-nebula',
    name: '浩瀚星云',
    tagline: '宇宙深邃 · 深空星尘',
    group: 'dark',
    isDark: true,
    bg: 'radial-gradient(circle at 82% 14%, rgba(168, 85, 247, 0.4) 0%, transparent 46%), radial-gradient(circle at 18% 82%, rgba(56, 189, 248, 0.3) 0%, transparent 46%), linear-gradient(145deg, #090d1f 0%, #151c3b 52%, #24194a 100%)',
    cardBg: 'rgba(22, 29, 58, 0.82)',
    cardSolid: '#161d3a',
    cardBorder: 'rgba(167, 139, 250, 0.28)',
    cardShadow: '0 12rpx 32rpx rgba(5, 8, 22, 0.55)',
    surfaceSoft: 'rgba(255, 255, 255, 0.08)',
    surfaceInput: 'rgba(255, 255, 255, 0.09)',
    inputBorder: 'rgba(167, 139, 250, 0.32)',
    textMain: '#f8fafc',
    textSub: '#cbd5e1',
    textMuted: '#94a3b8',
    divider: 'rgba(167, 139, 250, 0.22)',
    accent: 'linear-gradient(135deg, #6366f1 0%, #a855f7 100%)',
    accentSolid: '#a78bfa',
    accentText: '#ffffff',
    badgeBg: 'rgba(167, 139, 250, 0.22)',
    badgeText: '#ddd6fe',
    pillBg: 'rgba(255, 255, 255, 0.08)',
    incColor: '#4ade80',
    navFront: '#ffffff',
    navBg: '#090d1f',
    tabBg: '#111730',
    tabColor: '#8b98b8',
    tabSelected: '#a78bfa',
    tabBorder: 'black',
    swatches: ['#090d1f', '#6366f1', '#a855f7']
  },
  {
    key: 'arctic-glacier',
    name: '极光冰川',
    tagline: '北极夜 · 冰蓝幻彩',
    group: 'dark',
    isDark: true,
    bg: 'radial-gradient(ellipse at 25% 14%, rgba(45, 212, 191, 0.42) 0%, transparent 52%), radial-gradient(ellipse at 85% 45%, rgba(129, 140, 248, 0.34) 0%, transparent 50%), linear-gradient(155deg, #071b26 0%, #0f2d3c 50%, #162447 100%)',
    cardBg: 'rgba(12, 34, 48, 0.82)',
    cardSolid: '#0c2230',
    cardBorder: 'rgba(94, 234, 212, 0.28)',
    cardShadow: '0 12rpx 32rpx rgba(4, 15, 24, 0.55)',
    surfaceSoft: 'rgba(255, 255, 255, 0.08)',
    surfaceInput: 'rgba(255, 255, 255, 0.09)',
    inputBorder: 'rgba(94, 234, 212, 0.3)',
    textMain: '#f0fdfa',
    textSub: '#ccece8',
    textMuted: '#8ec4be',
    divider: 'rgba(94, 234, 212, 0.2)',
    accent: 'linear-gradient(135deg, #14b8a6 0%, #38bdf8 100%)',
    accentSolid: '#2dd4bf',
    accentText: '#042f2e',
    badgeBg: 'rgba(45, 212, 191, 0.2)',
    badgeText: '#99f6e4',
    pillBg: 'rgba(255, 255, 255, 0.08)',
    incColor: '#5eead4',
    navFront: '#ffffff',
    navBg: '#071b26',
    tabBg: '#0a1f2b',
    tabColor: '#7ea8a6',
    tabSelected: '#2dd4bf',
    tabBorder: 'black',
    swatches: ['#071b26', '#14b8a6', '#818cf8']
  },
  {
    key: 'polar-aurora',
    name: '极地极光',
    tagline: '绿幕星河 · 翡绿紫带',
    group: 'dark',
    isDark: true,
    bg: 'radial-gradient(ellipse 95% 42% at 22% 6%, rgba(52, 211, 153, 0.48) 0%, transparent 62%), radial-gradient(ellipse 80% 40% at 84% 14%, rgba(168, 85, 247, 0.44) 0%, transparent 58%), linear-gradient(160deg, #040b14 0%, #071923 48%, #10142e 100%)',
    cardBg: 'rgba(9, 23, 35, 0.82)',
    cardSolid: '#091723',
    cardBorder: 'rgba(52, 211, 153, 0.32)',
    cardShadow: '0 12rpx 32rpx rgba(2, 8, 18, 0.6)',
    surfaceSoft: 'rgba(255, 255, 255, 0.07)',
    surfaceInput: 'rgba(255, 255, 255, 0.09)',
    inputBorder: 'rgba(52, 211, 153, 0.34)',
    textMain: '#ecfdf5',
    textSub: '#c6e9de',
    textMuted: '#86b9ae',
    divider: 'rgba(52, 211, 153, 0.22)',
    accent: 'linear-gradient(135deg, #10b981 0%, #06b6d4 52%, #8b5cf6 100%)',
    accentSolid: '#34d399',
    accentText: '#ffffff',
    badgeBg: 'rgba(52, 211, 153, 0.22)',
    badgeText: '#a7f3d0',
    pillBg: 'rgba(255, 255, 255, 0.07)',
    incColor: '#4ade80',
    navFront: '#ffffff',
    navBg: '#040b14',
    tabBg: '#07131e',
    tabColor: '#7ba39b',
    tabSelected: '#34d399',
    tabBorder: 'black',
    swatches: ['#040b14', '#34d399', '#a855f7']
  },
  {
    key: 'obsidian-gold',
    name: '暗夜黑金',
    tagline: '鎏金黑卡 · 曜石流金',
    group: 'dark',
    isDark: true,
    bg: 'radial-gradient(circle at 86% 12%, rgba(245, 194, 91, 0.32) 0%, transparent 46%), linear-gradient(145deg, #0d0c0a 0%, #1b1712 52%, #292116 100%)',
    cardBg: 'rgba(26, 22, 17, 0.86)',
    cardSolid: '#1a1611',
    cardBorder: 'rgba(245, 194, 91, 0.3)',
    cardShadow: '0 12rpx 32rpx rgba(0, 0, 0, 0.6)',
    surfaceSoft: 'rgba(255, 255, 255, 0.06)',
    surfaceInput: 'rgba(255, 255, 255, 0.08)',
    inputBorder: 'rgba(245, 194, 91, 0.32)',
    textMain: '#fdf8ee',
    textSub: '#e2d1b3',
    textMuted: '#b8a27e',
    divider: 'rgba(245, 194, 91, 0.22)',
    accent: 'linear-gradient(135deg, #c99432 0%, #f3cd74 100%)',
    accentSolid: '#e5b857',
    accentText: '#23190b',
    badgeBg: 'rgba(245, 194, 91, 0.2)',
    badgeText: '#fce3a6',
    pillBg: 'rgba(255, 255, 255, 0.06)',
    incColor: '#4ade80',
    navFront: '#ffffff',
    navBg: '#0d0c0a',
    tabBg: '#14110d',
    tabColor: '#9c8b70',
    tabSelected: '#e5b857',
    tabBorder: 'black',
    swatches: ['#0d0c0a', '#c99432', '#f3cd74']
  },
  {
    key: 'volcanic-ember',
    name: '绯夜熔岩',
    tagline: '暗夜酒红 · 炽热微光',
    group: 'dark',
    isDark: true,
    bg: 'radial-gradient(circle at 84% 14%, rgba(244, 63, 94, 0.38) 0%, transparent 46%), linear-gradient(145deg, #12080d 0%, #240f19 52%, #361322 100%)',
    cardBg: 'rgba(34, 15, 24, 0.85)',
    cardSolid: '#220f18',
    cardBorder: 'rgba(251, 113, 133, 0.3)',
    cardShadow: '0 12rpx 32rpx rgba(10, 3, 6, 0.6)',
    surfaceSoft: 'rgba(255, 255, 255, 0.07)',
    surfaceInput: 'rgba(255, 255, 255, 0.09)',
    inputBorder: 'rgba(251, 113, 133, 0.32)',
    textMain: '#fff1f2',
    textSub: '#f2cbd2',
    textMuted: '#cf96a1',
    divider: 'rgba(251, 113, 133, 0.22)',
    accent: 'linear-gradient(135deg, #e11d48 0%, #fb7185 100%)',
    accentSolid: '#fb7185',
    accentText: '#ffffff',
    badgeBg: 'rgba(244, 63, 94, 0.24)',
    badgeText: '#fecdd3',
    pillBg: 'rgba(255, 255, 255, 0.07)',
    incColor: '#4ade80',
    navFront: '#ffffff',
    navBg: '#12080d',
    tabBg: '#1a0b12',
    tabColor: '#a87a84',
    tabSelected: '#fb7185',
    tabBorder: 'black',
    swatches: ['#12080d', '#e11d48', '#fb7185']
  },
  {
    key: 'midnight-pine',
    name: '午夜松林',
    tagline: '暗夜苔藓 · 萤火微光',
    group: 'dark',
    isDark: true,
    bg: 'radial-gradient(circle at 84% 12%, rgba(74, 222, 128, 0.26) 0%, transparent 48%), linear-gradient(145deg, #06130e 0%, #0e241b 52%, #183629 100%)',
    cardBg: 'rgba(12, 30, 22, 0.85)',
    cardSolid: '#0c1e16',
    cardBorder: 'rgba(134, 239, 172, 0.26)',
    cardShadow: '0 12rpx 32rpx rgba(3, 12, 8, 0.6)',
    surfaceSoft: 'rgba(255, 255, 255, 0.06)',
    surfaceInput: 'rgba(255, 255, 255, 0.08)',
    inputBorder: 'rgba(134, 239, 172, 0.3)',
    textMain: '#ecfdf5',
    textSub: '#c1e2d1',
    textMuted: '#86b39d',
    divider: 'rgba(134, 239, 172, 0.2)',
    accent: 'linear-gradient(135deg, #22c55e 0%, #84cc16 100%)',
    accentSolid: '#4ade80',
    accentText: '#052e16',
    badgeBg: 'rgba(134, 239, 172, 0.2)',
    badgeText: '#bbf7d0',
    pillBg: 'rgba(255, 255, 255, 0.06)',
    incColor: '#4ade80',
    navFront: '#ffffff',
    navBg: '#06130e',
    tabBg: '#091a13',
    tabColor: '#759c89',
    tabSelected: '#4ade80',
    tabBorder: 'black',
    swatches: ['#06130e', '#22c55e', '#bef264']
  },
  {
    key: 'cyber-neon',
    name: '赛博霓虹',
    tagline: '暗夜电光 · 粉青未来',
    group: 'dark',
    isDark: true,
    bg: 'radial-gradient(circle at 86% 12%, rgba(244, 63, 142, 0.42) 0%, transparent 46%), radial-gradient(circle at 14% 86%, rgba(6, 182, 212, 0.36) 0%, transparent 48%), linear-gradient(145deg, #0b091c 0%, #171033 50%, #0d2138 100%)',
    cardBg: 'rgba(18, 16, 40, 0.84)',
    cardSolid: '#121028',
    cardBorder: 'rgba(244, 63, 142, 0.34)',
    cardShadow: '0 12rpx 32rpx rgba(8, 5, 24, 0.62)',
    surfaceSoft: 'rgba(255, 255, 255, 0.07)',
    surfaceInput: 'rgba(255, 255, 255, 0.09)',
    inputBorder: 'rgba(34, 211, 238, 0.34)',
    textMain: '#fdf4ff',
    textSub: '#d6d3ff',
    textMuted: '#9ea6e8',
    divider: 'rgba(34, 211, 238, 0.24)',
    accent: 'linear-gradient(135deg, #f43f8e 0%, #06b6d4 100%)',
    accentSolid: '#f43f8e',
    accentText: '#ffffff',
    badgeBg: 'rgba(244, 63, 94, 0.24)',
    badgeText: '#fbcfe8',
    pillBg: 'rgba(255, 255, 255, 0.07)',
    incColor: '#22d3ee',
    navFront: '#ffffff',
    navBg: '#0b091c',
    tabBg: '#100d24',
    tabColor: '#8a88b5',
    tabSelected: '#f43f8e',
    tabBorder: 'black',
    swatches: ['#0b091c', '#f43f8e', '#22d3ee']
  },
  {
    key: 'moonlit-slate',
    name: '月光石窟',
    tagline: '极简暗灰 · 石墨护眼',
    group: 'dark',
    isDark: true,
    bg: 'radial-gradient(circle at 82% 10%, rgba(203, 213, 225, 0.18) 0%, transparent 45%), linear-gradient(145deg, #0f131a 0%, #1c2330 54%, #283244 100%)',
    cardBg: 'rgba(26, 33, 46, 0.88)',
    cardSolid: '#1a212e',
    cardBorder: 'rgba(148, 163, 184, 0.26)',
    cardShadow: '0 12rpx 32rpx rgba(5, 8, 15, 0.55)',
    surfaceSoft: 'rgba(255, 255, 255, 0.06)',
    surfaceInput: 'rgba(255, 255, 255, 0.08)',
    inputBorder: 'rgba(148, 163, 184, 0.3)',
    textMain: '#f8fafc',
    textSub: '#cbd5e1',
    textMuted: '#94a3b8',
    divider: 'rgba(148, 163, 184, 0.22)',
    accent: 'linear-gradient(135deg, #64748b 0%, #94a3b8 100%)',
    accentSolid: '#94a3b8',
    accentText: '#0f172a',
    badgeBg: 'rgba(148, 163, 184, 0.22)',
    badgeText: '#e2e8f0',
    pillBg: 'rgba(255, 255, 255, 0.06)',
    incColor: '#4ade80',
    navFront: '#ffffff',
    navBg: '#0f131a',
    tabBg: '#141a24',
    tabColor: '#7c8ba1',
    tabSelected: '#e2e8f0',
    tabBorder: 'black',
    swatches: ['#0f131a', '#64748b', '#e2e8f0']
  },
  {
    key: 'abyss-whale',
    name: '深海鲸落',
    tagline: '幽蓝暗渊 · 荧光海浪',
    group: 'dark',
    isDark: true,
    bg: 'radial-gradient(circle at 20% 10%, rgba(56, 189, 248, 0.34) 0%, transparent 48%), linear-gradient(155deg, #040c1d 0%, #091d3a 52%, #0d3258 100%)',
    cardBg: 'rgba(10, 26, 52, 0.85)',
    cardSolid: '#0a1a34',
    cardBorder: 'rgba(56, 189, 248, 0.3)',
    cardShadow: '0 12rpx 32rpx rgba(3, 10, 26, 0.6)',
    surfaceSoft: 'rgba(255, 255, 255, 0.06)',
    surfaceInput: 'rgba(255, 255, 255, 0.08)',
    inputBorder: 'rgba(56, 189, 248, 0.32)',
    textMain: '#f0f9ff',
    textSub: '#c5dff5',
    textMuted: '#7ea8cc',
    divider: 'rgba(56, 189, 248, 0.22)',
    accent: 'linear-gradient(135deg, #0284c7 0%, #38bdf8 100%)',
    accentSolid: '#38bdf8',
    accentText: '#04162b',
    badgeBg: 'rgba(56, 189, 248, 0.22)',
    badgeText: '#bae6fd',
    pillBg: 'rgba(255, 255, 255, 0.06)',
    incColor: '#4ade80',
    navFront: '#ffffff',
    navBg: '#040c1d',
    tabBg: '#07142b',
    tabColor: '#6d91b5',
    tabSelected: '#38bdf8',
    tabBorder: 'black',
    swatches: ['#040c1d', '#0284c7', '#38bdf8']
  }
]

const THEME_MAP = new Map(APP_THEMES.map((t) => [t.key, t]))

export function getStoredCustomTheme() {
  try {
    if (typeof uni !== 'undefined' && typeof uni.getStorageSync === 'function') {
      const saved = uni.getStorageSync(CUSTOM_THEME_STORAGE_KEY)
      if (saved) return normalizeCustomTheme(saved)
    }
  } catch (_) {}
  return { ...DEFAULT_CUSTOM_THEME }
}

export function setStoredCustomTheme(raw) {
  const normalized = normalizeCustomTheme(raw)
  try {
    if (typeof uni !== 'undefined' && typeof uni.setStorageSync === 'function') {
      uni.setStorageSync(CUSTOM_THEME_STORAGE_KEY, JSON.stringify(normalized))
    }
  } catch (_) {}
  return normalized
}

export function getStoredSavedCustomThemes() {
  try {
    if (typeof uni !== 'undefined' && typeof uni.getStorageSync === 'function') {
      const saved = uni.getStorageSync(SAVED_CUSTOM_THEMES_STORAGE_KEY)
      if (saved) return normalizeSavedThemeList(saved)
    }
  } catch (_) {}
  return []
}

export function setStoredSavedCustomThemes(list) {
  const normalized = normalizeSavedThemeList(list)
  try {
    if (typeof uni !== 'undefined' && typeof uni.setStorageSync === 'function') {
      uni.setStorageSync(SAVED_CUSTOM_THEMES_STORAGE_KEY, JSON.stringify(normalized))
    }
  } catch (_) {}
  return normalized
}

const activeCustomThemeRef = ref(getStoredCustomTheme())
const savedCustomThemesRef = ref(getStoredSavedCustomThemes())

/**
 * 检查某张图片（OSS URL 或 cloud:// ID）是否仍被任意1套已保存的个性化主题引用，
 * 避免在首页换图/删卡时误删旧主题里的背景图导致切回时图片裂开。
 */
export function isImageReferencedBySavedThemes(imageUrl) {
  const target = String(imageUrl || '')
    .trim()
    .split('?')[0]
  if (!target) return false
  const list = savedCustomThemesRef.value || []
  for (const item of list) {
    if (!item) continue
    if (String(item.bgImage || '').split('?')[0] === target) return true
    if (String(item.coverImage || '').split('?')[0] === target) return true
    if (item.homeLayoutJson && item.homeLayoutJson.includes(target)) return true
  }
  return false
}

export function getThemeByKey(key) {
  const k = String(key || '')
    .trim()
    .toLowerCase()
  if (k === CUSTOM_THEME_KEY) {
    return buildCustomThemeDefinition(activeCustomThemeRef.value)
  }
  return THEME_MAP.get(k) || THEME_MAP.get(DEFAULT_THEME_KEY)
}

export function getStoredThemeKey() {
  try {
    if (typeof uni !== 'undefined' && typeof uni.getStorageSync === 'function') {
      const saved = String(uni.getStorageSync(THEME_STORAGE_KEY) || '')
        .trim()
        .toLowerCase()
      if (saved === CUSTOM_THEME_KEY || THEME_MAP.has(saved)) return saved
    }
  } catch (_) {}
  return DEFAULT_THEME_KEY
}

export function setStoredThemeKey(key) {
  const resolved = getThemeByKey(key).key
  try {
    if (typeof uni !== 'undefined' && typeof uni.setStorageSync === 'function') {
      uni.setStorageSync(THEME_STORAGE_KEY, resolved)
    }
  } catch (_) {}
  return resolved
}

export function buildThemeCssVars(themeInput) {
  const t = typeof themeInput === 'string' ? getThemeByKey(themeInput) : themeInput || getThemeByKey(DEFAULT_THEME_KEY)
  return {
    background: t.bg,
    '--theme-bg': t.bg,
    '--theme-card-bg': t.cardBg,
    '--theme-card-solid': t.cardSolid,
    '--theme-card-border': t.cardBorder,
    '--theme-card-shadow': t.cardShadow,
    '--theme-surface-soft': t.surfaceSoft,
    '--theme-input-bg': t.surfaceInput,
    '--theme-input-border': t.inputBorder,
    '--theme-text-main': t.textMain,
    '--theme-text-sub': t.textSub,
    '--theme-text-muted': t.textMuted,
    '--theme-divider': t.divider,
    '--theme-accent': t.accent,
    '--theme-accent-solid': t.accentSolid,
    '--theme-accent-text': t.accentText,
    '--theme-badge-bg': t.badgeBg,
    '--theme-badge-text': t.badgeText,
    '--theme-pill-bg': t.pillBg,
    '--theme-inc-color': t.incColor,
    '--theme-nav-text': t.isDark ? '#f8fafc' : t.textMain
  }
}

const LEGACY_ACCENT_ICON_COLORS = new Set(['#ff6b9d', '#d64580', '#ff7eb3', '#ff9ab8', '#e04877'])

const LEGACY_NEUTRAL_ICON_COLORS = new Set(['#5a7c9a', '#4b6884', '#7c95aa', '#8a9cb0', '#64748b', '#7a93aa', '#3a7577', '#4e8587', '#2f7a78'])

const TAB_ICON_KEYS = ['home', 'ledger', 'split', 'stats', 'mine']

const AVAILABLE_TAB_ICON_SLUGS = [
  '0284c7',
  '2563eb',
  '2b5b84',
  '2d6a4f',
  '2dd4bf',
  '34d399',
  '38bdf8',
  '3d8b85',
  '4ade80',
  '6d91b5',
  '759c89',
  '7ba39b',
  '7c3aed',
  '7c8ba1',
  '7e93a8',
  '7ea18e',
  '7ea19f',
  '7ea1b8',
  '7ea8a6',
  '8a88b5',
  '8a9db2',
  '8b98b8',
  '8ca0b8',
  '9884b8',
  '9c5a2d',
  '9c826c',
  '9c8b70',
  'a37b94',
  'a67d75',
  'a78bfa',
  'a87a84',
  'a8925d',
  'b83b3b',
  'b8896c',
  'c05689',
  'ca8a04',
  'e2e8f0',
  'e5b857',
  'ea580c',
  'f43f8e',
  'fb7185',
  'ff6b9d'
]
const AVAILABLE_TAB_ICON_SET = new Set(AVAILABLE_TAB_ICON_SLUGS)

export function resolveNearestTabIconSlug(hexColor, fallback = 'ff6b9d') {
  const clean = normalizeHexColor(hexColor, `#${fallback}`).slice(1).toLowerCase()
  if (AVAILABLE_TAB_ICON_SET.has(clean)) return clean
  const target = hexToRgb(clean)
  let best = fallback
  let bestDist = Infinity
  for (const slug of AVAILABLE_TAB_ICON_SLUGS) {
    const c = hexToRgb(slug)
    const d = (target.r - c.r) ** 2 + (target.g - c.g) ** 2 + (target.b - c.b) ** 2
    if (d < bestDist) {
      bestDist = d
      best = slug
    }
  }
  return best
}

export function resolveThemeIconColor(rawColor, themeInput) {
  const normalized = String(rawColor || '')
    .trim()
    .toLowerCase()
  const t = typeof themeInput === 'string' ? getThemeByKey(themeInput) : themeInput || getThemeByKey(DEFAULT_THEME_KEY)
  if (LEGACY_ACCENT_ICON_COLORS.has(normalized)) {
    return t.accentSolid
  }
  if (LEGACY_NEUTRAL_ICON_COLORS.has(normalized)) {
    return t.isDark ? t.textSub : t.textSub
  }
  return rawColor || t.textSub
}

export function resolveBadgeBg(colorHex, lightBg, isDark = false) {
  if (!isDark) return lightBg || 'rgba(148, 163, 184, 0.14)'
  const hex = String(colorHex || '')
    .trim()
    .replace(/^#/, '')
  if (/^[0-9a-f]{6}$/i.test(hex)) {
    const r = parseInt(hex.slice(0, 2), 16)
    const g = parseInt(hex.slice(2, 4), 16)
    const b = parseInt(hex.slice(4, 6), 16)
    return `rgba(${r}, ${g}, ${b}, 0.2)`
  }
  return 'rgba(255, 255, 255, 0.12)'
}

/**
 * 为 Canvas 导出长图/分享海报提供与全站 21 套主题完全一致的色板（浅色意境 + 暗夜玻璃）。
 */
export function resolveThemePosterPalette(themeInput) {
  const t = typeof themeInput === 'string' ? getThemeByKey(themeInput) : themeInput || getThemeByKey(getStoredThemeKey())
  const isDark = Boolean(t.isDark)
  const hexes = String(t.bg || '').match(/#[0-9a-fA-F]{6}/g) || []
  const bg0 = hexes[0] || t.navBg || (isDark ? '#081222' : '#d4f1f4')
  const bg1 = hexes[1] || (isDark ? '#0f223d' : '#ffe5f1')
  const bg2 = hexes[2] || hexes[1] || (isDark ? '#081222' : '#fff1db')
  return {
    themeKey: t.key,
    isDark,
    bg0,
    bg1,
    bg2,
    cardBg: t.cardBg || (isDark ? 'rgba(15, 29, 52, 0.88)' : 'rgba(255, 255, 255, 0.94)'),
    cardBorder: t.cardBorder || (isDark ? 'rgba(148, 163, 184, 0.22)' : 'rgba(255, 255, 255, 0.9)'),
    cardShadow: isDark ? 'rgba(0, 0, 0, 0.36)' : 'rgba(47, 79, 111, 0.12)',
    divider: t.divider || (isDark ? 'rgba(255, 255, 255, 0.12)' : '#e8eef4'),
    textMain: t.textMain || (isDark ? '#f1f5f9' : '#2c3e50'),
    textSub: t.textSub || (isDark ? '#cbd5e1' : '#5a7c9a'),
    textMuted: t.textMuted || (isDark ? '#94a3b8' : '#7a8da0'),
    accent: t.accentSolid || '#ff6b9d',
    accentStrong: t.badgeText || t.accentSolid || '#d64580',
    accentPanelBg: isDark ? t.badgeBg || 'rgba(255, 255, 255, 0.08)' : t.pillBg || t.badgeBg || '#fff5f8',
    transferPanelBg: isDark ? 'rgba(45, 212, 191, 0.12)' : '#f0fdf9',
    transferTitle: isDark ? '#5eead4' : '#0f766e',
    transferAmount: isDark ? '#5eead4' : '#0f766e',
    incColor: t.incColor || (isDark ? '#4ade80' : '#16a34a'),
    negColor: isDark ? '#f87171' : '#e11d48',
    trackBg: isDark ? 'rgba(255, 255, 255, 0.12)' : '#f2edf3',
    watermark: isDark ? 'rgba(248, 250, 252, 0.52)' : 'rgba(47, 79, 111, 0.55)'
  }
}

export function syncThemeSystemChrome(themeInput, { includeTabBar = false } = {}) {
  const t = typeof themeInput === 'string' ? getThemeByKey(themeInput) : themeInput || getThemeByKey(DEFAULT_THEME_KEY)
  if (typeof uni === 'undefined') return
  try {
    if (typeof uni.setNavigationBarColor === 'function') {
      uni.setNavigationBarColor({
        frontColor: t.navFront,
        backgroundColor: t.navBg,
        animation: { duration: 180, timingFunc: 'easeIn' },
        fail() {}
      })
    }
    if (typeof uni.setBackgroundColor === 'function') {
      uni.setBackgroundColor({
        backgroundColor: t.navBg,
        backgroundColorTop: t.navBg,
        backgroundColorBottom: t.tabBg,
        fail() {}
      })
    }
  } catch (_) {}
  if (includeTabBar) {
    try {
      if (typeof uni.setTabBarStyle === 'function') {
        uni.setTabBarStyle({
          backgroundColor: t.tabBg,
          color: t.tabColor,
          selectedColor: t.tabSelected,
          borderStyle: t.tabBorder,
          fail() {}
        })
      }
      if (typeof uni.setTabBarItem === 'function') {
        const TAB_ICON_CDN_BASE = 'https://image.higheq.top/cost-sharing/tabbar/c'
        const selectedSlug = resolveNearestTabIconSlug(t.tabSelected || '#ff6b9d', 'ff6b9d')
        const inactiveSlug = resolveNearestTabIconSlug(t.tabColor || '#8a9db2', '8a9db2')
        TAB_ICON_KEYS.forEach((iconName, index) => {
          uni.setTabBarItem({
            index,
            iconPath: `${TAB_ICON_CDN_BASE}/${inactiveSlug}_${iconName}.png`,
            selectedIconPath: `${TAB_ICON_CDN_BASE}/${selectedSlug}_${iconName}.png`,
            fail() {}
          })
        })
      }
    } catch (_) {}
  }
}

const activeThemeKeyRef = ref(getStoredThemeKey())
let userMutatedInSession = false
let remoteHydratedInSession = false

export function resetThemeSessionState() {
  userMutatedInSession = false
  remoteHydratedInSession = false
  savedCustomThemesRef.value = getStoredSavedCustomThemes()
}

export function applyAppTheme(key, { persist = true, includeTabBar = false, fromUser = false } = {}) {
  const resolved = getThemeByKey(key)
  if (fromUser) userMutatedInSession = true
  activeThemeKeyRef.value = resolved.key
  if (persist) setStoredThemeKey(resolved.key)
  syncThemeSystemChrome(resolved, { includeTabBar })
  return resolved
}

export function applyCustomTheme(rawCustom, { persist = true, includeTabBar = false, activate = true, fromUser = false } = {}) {
  const normalized = normalizeCustomTheme(rawCustom)
  if (fromUser) userMutatedInSession = true
  activeCustomThemeRef.value = normalized
  if (persist) setStoredCustomTheme(normalized)
  if (activate) {
    activeThemeKeyRef.value = CUSTOM_THEME_KEY
    if (persist) setStoredThemeKey(CUSTOM_THEME_KEY)
  }
  const resolved = getThemeByKey(activeThemeKeyRef.value)
  syncThemeSystemChrome(resolved, { includeTabBar })
  return resolved
}

export function setSavedCustomThemesCache(rawList, { persist = true } = {}) {
  const normalized = normalizeSavedThemeList(rawList)
  savedCustomThemesRef.value = normalized
  if (persist) setStoredSavedCustomThemes(normalized)
  return normalized
}

export function hydrateThemeFromAccount(account) {
  if (userMutatedInSession || remoteHydratedInSession) {
    return getThemeByKey(activeThemeKeyRef.value)
  }
  remoteHydratedInSession = true
  if (account?.customThemeJson) {
    const normalized = normalizeCustomTheme(account.customThemeJson)
    activeCustomThemeRef.value = normalized
    setStoredCustomTheme(normalized)
  }
  const remoteKey = String(account?.themeKey || '')
    .trim()
    .toLowerCase()
  if (!remoteKey || (remoteKey !== CUSTOM_THEME_KEY && !THEME_MAP.has(remoteKey))) {
    return getThemeByKey(activeThemeKeyRef.value)
  }
  if (remoteKey !== activeThemeKeyRef.value || remoteKey === CUSTOM_THEME_KEY) {
    return applyAppTheme(remoteKey, { persist: true, includeTabBar: true, fromUser: false })
  }
  return getThemeByKey(remoteKey)
}

export function useAppTheme() {
  const theme = computed(() => getThemeByKey(activeThemeKeyRef.value))
  const themeKey = computed(() => theme.value.key)
  const customTheme = computed(() => activeCustomThemeRef.value)
  const savedCustomThemes = computed(() => buildSavedThemeList(savedCustomThemesRef.value))
  const activeSavedThemeId = computed(() => (themeKey.value === CUSTOM_THEME_KEY ? activeCustomThemeRef.value?.activeSavedId || '' : ''))
  const isDarkTheme = computed(() => Boolean(theme.value.isDark))
  const themeClass = computed(() => (theme.value.isDark ? 'theme-root theme-dark' : 'theme-root theme-light'))
  const themeStyle = computed(() => buildThemeCssVars(theme.value))

  const syncChrome = (includeTabBar = false) => {
    const latest = getStoredThemeKey()
    const latestCustom = getStoredCustomTheme()
    const latestSaved = getStoredSavedCustomThemes()
    if (JSON.stringify(latestCustom) !== JSON.stringify(activeCustomThemeRef.value)) {
      activeCustomThemeRef.value = latestCustom
    }
    if (JSON.stringify(latestSaved) !== JSON.stringify(savedCustomThemesRef.value)) {
      savedCustomThemesRef.value = latestSaved
    }
    if (latest !== activeThemeKeyRef.value) activeThemeKeyRef.value = latest
    syncThemeSystemChrome(theme.value, { includeTabBar })
  }

  const selectTheme = async (key, remoteUpdater = null, { includeTabBar = false } = {}) => {
    const applied = applyAppTheme(key, { persist: true, includeTabBar, fromUser: true })
    if (typeof remoteUpdater === 'function') {
      try {
        await remoteUpdater(applied.key)
      } catch (err) {
        console.warn('同步主题到云端失败（本地已生效）:', err?.message || err)
      }
    }
    return applied
  }

  const saveCustomTheme = async (nextCustom, remoteUpdater = null, { includeTabBar = true, activate = true } = {}) => {
    const applied = applyCustomTheme(nextCustom, { persist: true, includeTabBar, activate, fromUser: true })
    if (typeof remoteUpdater === 'function') {
      try {
        await remoteUpdater(JSON.stringify(activeCustomThemeRef.value), activate)
      } catch (err) {
        console.warn('同步自定义主题到云端失败（本地已生效）:', err?.message || err)
      }
    }
    return applied
  }

  const syncSavedCustomThemes = async (remoteListFetcher) => {
    if (typeof remoteListFetcher !== 'function') return savedCustomThemes.value
    try {
      const list = await remoteListFetcher()
      if (Array.isArray(list)) {
        setSavedCustomThemesCache(list, { persist: true })
      }
    } catch (err) {
      console.warn('拉取个性化主题列表失败（使用本地缓存）:', err?.message || err)
    }
    return savedCustomThemes.value
  }

  const upsertSavedCustomTheme = async (payload, remoteUpserter = null, { includeTabBar = true, activate = true } = {}) => {
    const list = [...(savedCustomThemesRef.value || [])]
    const reqId = String(payload?.id || '')
      .trim()
      .toLowerCase()
    const existingIdx = reqId ? list.findIndex((item) => item.id === reqId) : -1
    const defaultName = `我的主题 ${existingIdx >= 0 ? existingIdx + 1 : list.length + 1}`
    let entry = normalizeSavedCustomTheme(
      {
        ...payload,
        id: existingIdx >= 0 ? list[existingIdx].id : reqId || `ut-${Date.now().toString(36)}-${Math.floor(Math.random() * 999)}`,
        name: String(payload?.name || '').trim() || (existingIdx >= 0 ? list[existingIdx].name : defaultName),
        updatedAt: Date.now()
      },
      existingIdx >= 0 ? existingIdx : list.length
    )

    if (typeof remoteUpserter === 'function') {
      try {
        const res = await remoteUpserter({
          id: existingIdx >= 0 ? entry.id : reqId || '',
          name: entry.name,
          category: entry.category,
          bgColor: entry.bgColor,
          bgMode: entry.bgMode,
          accentColor: entry.accentColor,
          bgImage: entry.bgImage,
          bgMask: entry.bgMask,
          includeHomeLayout: entry.includeHomeLayout,
          homeLayoutJson: entry.includeHomeLayout ? entry.homeLayoutJson : null,
          includeCategorySkin: entry.includeCategorySkin,
          categorySkinJson: entry.includeCategorySkin ? entry.categorySkinJson : null,
          coverImage: entry.coverImage || null,
          activate
        })
        if (res?.theme) {
          entry = normalizeSavedCustomTheme(res.theme, 0) || entry
        }
      } catch (err) {
        console.warn('同步个性化主题到云端失败（本地已生效）:', err?.message || err)
      }
    }

    const updatedIdx = list.findIndex((item) => item.id === entry.id)
    if (updatedIdx >= 0) {
      list.splice(updatedIdx, 1, entry)
    } else {
      list.unshift(entry)
    }
    setSavedCustomThemesCache(list, { persist: true })

    const applied = activate
      ? applyCustomTheme(
          {
            bgColor: entry.bgColor,
            bgMode: entry.bgMode,
            accentColor: entry.accentColor,
            bgImage: entry.bgImage,
            bgMask: entry.bgMask,
            activeSavedId: entry.id,
            activeSavedName: entry.name
          },
          { persist: true, includeTabBar, activate: true, fromUser: true }
        )
      : theme.value
    return { applied, saved: entry }
  }

  const applySavedCustomTheme = async (savedId, remoteActivator = null, { includeTabBar = true, applyLayout = true, applyCategorySkin = true } = {}) => {
    const target = (savedCustomThemesRef.value || []).find((item) => item.id === savedId)
    if (!target) return null

    const applied = applyCustomTheme(
      {
        bgColor: target.bgColor,
        bgMode: target.bgMode,
        accentColor: target.accentColor,
        bgImage: target.bgImage,
        bgMask: target.bgMask,
        activeSavedId: target.id,
        activeSavedName: target.name
      },
      { persist: true, includeTabBar, activate: true, fromUser: true }
    )

    if (typeof remoteActivator === 'function') {
      try {
        await remoteActivator(target.id, applyLayout && Boolean(target.includeHomeLayout), applyCategorySkin && Boolean(target.includeCategorySkin))
      } catch (err) {
        console.warn('云端激活个性化主题失败（本地已生效）:', err?.message || err)
      }
    }

    return {
      applied,
      saved: target,
      homeLayoutJson: applyLayout && target.includeHomeLayout ? target.homeLayoutJson : '',
      categorySkinJson: applyCategorySkin && target.includeCategorySkin ? target.categorySkinJson : ''
    }
  }

  const deleteSavedCustomTheme = async (savedId, remoteDeleter = null, { includeTabBar = false } = {}) => {
    const nextList = (savedCustomThemesRef.value || []).filter((item) => item.id !== savedId)
    setSavedCustomThemesCache(nextList, { persist: true })

    const prev = normalizeCustomTheme(activeCustomThemeRef.value)
    if (prev.activeSavedId === savedId) {
      applyCustomTheme({ ...prev, activeSavedId: '', activeSavedName: '' }, { persist: true, includeTabBar, activate: false, fromUser: true })
    }

    if (typeof remoteDeleter === 'function') {
      try {
        await remoteDeleter(savedId)
      } catch (err) {
        console.warn('云端删除个性化主题失败（本地已删除）:', err?.message || err)
      }
    }
    return theme.value
  }

  return {
    theme,
    themeKey,
    customTheme,
    savedCustomThemes,
    activeSavedThemeId,
    isDarkTheme,
    themeClass,
    themeStyle,
    syncChrome,
    selectTheme,
    saveCustomTheme,
    syncSavedCustomThemes,
    upsertSavedCustomTheme,
    applySavedCustomTheme,
    deleteSavedCustomTheme
  }
}
