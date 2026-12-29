import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'

import {
  HOME_STYLE_SUITES,
  HOME_TEMPLATES,
  MAX_CARD_STICKERS,
  aggregateBudgetItems,
  applyLayoutPreservingVisuals,
  applyStyleToAllCards,
  buildBudgetSlides,
  buildCardSlides,
  buildDefaultHomeLayout,
  buildTemplateCards,
  collectLayoutImageUrls,
  computeCardImageStyles,
  computeCountdownDisplay,
  computeStickerItemStyle,
  computeTextBackdropStyle,
  consumePendingLedgerAction,
  convertCardType,
  createCardInstance,
  hasHomeLayoutBackgroundImages,
  nextSpanKey,
  normalizeCard,
  normalizeCardStickers,
  normalizeHomeLayout,
  normalizeOverviewResponse,
  patchCardSlideStyle,
  pickNextStickerAnchor,
  reorderCards,
  resolveBudgetSlideMetrics,
  resolveEffectiveSlideCard,
  resolveOverviewMemberScope,
  setPendingLedgerAction,
  shouldBleedPillFabImage,
  stripHomeLayoutBackgrounds
} from '../src/utils/homeLayout.js'
import {
  normalizeWishMaskStyle
} from '../src/utils/ledger.js'
import {
  _resetAnalyticsForTest,
  flushAnalytics,
  trackAppOpen,
  trackEvent
} from '../src/utils/analytics.js'
import api from '../src/api/costSharingApi.js'
import {
  OFFICIAL_THEME_CATEGORIES,
  OFFICIAL_THEME_PACKS,
  buildOfficialThemeBundle,
  getOfficialThemeCategories,
  hydrateOfficialThemeCatalog,
  isOfficialThemeKey,
  listOfficialImageAssets,
  listOfficialThemePreviews,
  resetOfficialThemeCatalogToDefaults,
  resolveQuickMenuIcons,
  syncOfficialThemeCatalog,
  useOfficialThemeCatalog
} from '../src/utils/officialThemes.js'
import { buildOptimizedImageUrl, computeTarget2xDimensions, getHomeCardImageSlot, isGifImageUrl, registerOssImageHosts } from '../src/utils/imageOptimize.js'
import {
  MAX_GIF_UPLOAD_BYTES,
  deleteFromCloud,
  isGifFormatPath,
  isManagedImageUrl,
  resolveCloudImageUrl,
  resolveCloudImageUrlsBatch,
  uploadImageWithCompress,
  uploadToCloud
} from '../src/utils/uploadImage.js'
import { extractPaletteFromPixels } from '../src/utils/colorExtract.js'
import { getDressPaletteIconUri, getSvgIconDataUri } from '../src/utils/icons.js'
import {
  CUSTOM_THEME_KEY,
  buildCustomThemeDefinition,
  buildSavedThemeList,
  hexToHsv,
  hsvToHex,
  hydrateThemeFromAccount,
  isDarkColor,
  isImageReferencedBySavedThemes,
  resetThemeSessionState,
  resolveNearestTabIconSlug,
  useAppTheme
} from '../src/utils/theme.js'
import {
  buildInviteSharePath,
  captureReferralFromQuery,
  clearPendingReferral,
  consumeNewInviteArrivalDelta,
  consumeReferralWelcome,
  getPendingReferral,
  hydrateThemeEntitlements,
  isOfficialPackUnlocked,
  resetThemeEntitlementsState,
  saveReferralWelcome,
  setCachedAccountId
} from '../src/utils/referral.js'

test('DIY 首页 12 列布局引擎：模板、多实例创建、拖拽重排与容错规范化', () => {
  const def = buildDefaultHomeLayout()
  assert.equal(def.fabStyle, 'circle')
  assert.ok(def.cards.length >= 6)

  // 10 套纯布局预设模板均可正确构建，且不强制写死卡片颜色（不改变当前主题色系）
  assert.equal(HOME_TEMPLATES.length, 10)
  for (const tpl of HOME_TEMPLATES) {
    const cards = buildTemplateCards(tpl.key)
    assert.ok(cards.length >= 5)
    assert.ok(cards.every((c) => c.uid && c.type && c.span && c.bgColor === '' && c.textColor === ''))
  }

  // 多实例创建
  const c1 = createCardInstance('wallet', { cfg: { walletId: '101' } })
  const c2 = createCardInstance('wallet', { cfg: { walletId: '202' } })
  assert.notEqual(c1.uid, c2.uid)
  assert.equal(c1.cfg.walletId, '101')
  assert.equal(c2.cfg.walletId, '202')

  // 拖拽重排
  const moved = reorderCards(['a', 'b', 'c', 'd'], 0, 2)
  assert.deepEqual(moved, ['b', 'c', 'a', 'd'])
  assert.deepEqual(reorderCards(['a', 'b'], 0, 99), ['a', 'b'])

  // 非法输入自动回退并过滤非法卡片
  const fallback = normalizeHomeLayout('not-valid-json')
  assert.ok(fallback.cards.length >= 6)

  const cleaned = normalizeHomeLayout({
    fabStyle: 'pill',
    fabIcon: 'mic',
    cards: [
      { uid: 'x1', type: 'summary', span: 'span-12', bgColor: '#ffe4ef', bgMask: 999 },
      { uid: 'bad', type: 'unknown-type', span: 'span-12' }
    ]
  })
  assert.equal(cleaned.fabStyle, 'pill')
  assert.equal(cleaned.fabIcon, 'mic')
  assert.equal(cleaned.cards.length, 1)
  assert.equal(cleaned.cards[0].bgColor, '#FFE4EF')
  assert.equal(cleaned.cards[0].bgMask, 75)
})

test('倒计时 / 纪念日 / 打卡天数卡片计算与跨 Tab 记账动作传递', () => {
  const now = new Date(2026, 5, 10) // 2026-06-10

  const cd = computeCountdownDisplay({ mode: 'countdown', label: '距离暑假', targetDate: '2026-06-20' }, 12, now)
  assert.equal(cd.headline, '剩10天')
  assert.equal(cd.days, 10)

  const cu = computeCountdownDisplay({ mode: 'countup', label: '相恋', targetDate: '2026-06-01' }, 12, now)
  assert.equal(cu.headline, '10天')

  const annual = computeCountdownDisplay({ mode: 'annual', label: '生日', targetDate: '2020-06-01' }, 12, now)
  assert.equal(annual.headline, '剩356天')

  const streak = computeCountdownDisplay({ mode: 'streak', label: '坚持记账' }, 42, now)
  assert.equal(streak.headline, '42天')

  const store = new Map()
  const prevUni = globalThis.uni
  globalThis.uni = {
    getStorageSync: (k) => store.get(k),
    setStorageSync: (k, v) => store.set(k, v),
    removeStorageSync: (k) => store.delete(k)
  }
  try {
    setPendingLedgerAction('manual')
    assert.equal(consumePendingLedgerAction(), 'manual')
    assert.equal(consumePendingLedgerAction(), null)
  } finally {
    globalThis.uni = prevUni
  }
})

test('自由色盘自定义主题引擎：HSV 互转、浅深自动派生、Tab 图标近似映射与云端回填', () => {
  const hex = hsvToHex(340, 0.35, 1)
  assert.match(hex, /^#[0-9A-F]{6}$/)
  const back = hexToHsv(hex)
  assert.ok(Math.abs(back.h - 340) <= 3)

  assert.equal(isDarkColor('#FFEAF2'), false)
  assert.equal(isDarkColor('#1E1B4B'), true)

  const lightDef = buildCustomThemeDefinition({
    bgColor: '#FFEAF2',
    accentColor: '#FF4D8D',
    bgMode: 'soft'
  })
  assert.equal(lightDef.key, CUSTOM_THEME_KEY)
  assert.equal(lightDef.isDark, false)
  assert.equal(lightDef.navFront, '#000000')
  assert.ok(lightDef.bg.includes('linear-gradient'))

  const darkDef = buildCustomThemeDefinition({
    bgColor: '#14162B',
    accentColor: '#38BDF8',
    bgMode: 'solid'
  })
  assert.equal(darkDef.isDark, true)
  assert.equal(darkDef.navFront, '#ffffff')
  assert.equal(darkDef.bg, '#14162B')

  const slug = resolveNearestTabIconSlug('#FF4D8D')
  assert.match(slug, /^[0-9a-f]{6}$/)

  const store = new Map()
  const prevUni = globalThis.uni
  globalThis.uni = {
    getStorageSync: (k) => store.get(k),
    setStorageSync: (k, v) => store.set(k, v),
    setNavigationBarColor: () => {},
    setTabBarStyle: () => {},
    setTabBarItem: () => {}
  }
  try {
    resetThemeSessionState()
    const { themeKey, theme, customTheme } = useAppTheme()
    hydrateThemeFromAccount({
      themeKey: 'custom',
      customThemeJson: JSON.stringify({ bgColor: '#FFF5D6', accentColor: '#F97316', bgMode: 'solid' })
    })
    assert.equal(themeKey.value, 'custom')
    assert.equal(customTheme.value.bgColor, '#FFF5D6')
    assert.equal(theme.value.accentSolid, '#F97316')
    assert.equal(theme.value.isDark, false)
    resetThemeSessionState()
  } finally {
    globalThis.uni = prevUni
  }
})

test('沉浸装扮辅助：图片像素自动取色、套系滑卡、原地切格数与一键同步全部卡片配色', () => {
  // 1. 亮色粉色系图片像素采样 -> 自动派生柔和浅背景与饱满强调色
  const pinkPixels = new Uint8ClampedArray(40 * 4)
  for (let i = 0; i < 40; i++) {
    pinkPixels[i * 4] = 255
    pinkPixels[i * 4 + 1] = 110
    pinkPixels[i * 4 + 2] = 165
    pinkPixels[i * 4 + 3] = 255
  }
  const lightPal = extractPaletteFromPixels(pinkPixels)
  assert.ok(lightPal)
  assert.equal(lightPal.isDark, false)
  assert.match(lightPal.bgColor, /^#[0-9A-F]{6}$/)
  assert.match(lightPal.accentColor, /^#[0-9A-F]{6}$/)
  assert.match(lightPal.cardBg, /^#[0-9A-F]{6}$/)

  // 2. 暗色夜景图片像素采样 -> 自动派生深夜底色
  const darkPixels = new Uint8ClampedArray(40 * 4)
  for (let i = 0; i < 40; i++) {
    darkPixels[i * 4] = 18
    darkPixels[i * 4 + 1] = 30
    darkPixels[i * 4 + 2] = 68
    darkPixels[i * 4 + 3] = 255
  }
  const darkPal = extractPaletteFromPixels(darkPixels)
  assert.ok(darkPal)
  assert.equal(darkPal.isDark, true)

  // 3. 原地切格数循环与一键同步配色到全部卡片
  assert.equal(nextSpanKey('span-3'), 'span-4')
  assert.equal(nextSpanKey('span-12x2'), 'span-3')
  const cards = [
    createCardInstance('summary', { bgColor: '#FFFFFF', bgOpacity: 90, textColor: '' }),
    createCardInstance('poster', { bgColor: '#FFD6E7', bgOpacity: 85, textColor: '#4A1D34', bgImage: 'cloud://demo' })
  ]
  const synced = applyStyleToAllCards(cards, cards[1])
  assert.equal(synced[0].bgColor, '#FFD6E7')
  assert.equal(synced[0].bgOpacity, 85)
  assert.equal(synced[0].textColor, '#4A1D34')
  assert.equal(synced[1].bgImage, 'cloud://demo')

  // 4. 10 套纯布局推荐全部结构互异且含迷你网格、不含主题色覆盖，顶部彩绘调色盘图标为合法 Base64 SVG
  assert.equal(HOME_STYLE_SUITES.length, 10)
  assert.equal(new Set(HOME_STYLE_SUITES.map((s) => s.templateKey)).size, 10)
  assert.ok(
    HOME_STYLE_SUITES.every((s) => s.key && s.templateKey && !s.customTheme && Array.isArray(s.miniBlocks) && s.miniBlocks.length >= 3 && s.tag.length <= 12)
  )
  const uri = getDressPaletteIconUri('#FF5C93')
  assert.ok(uri.startsWith('data:image/svg+xml;base64,'))
  for (const iconName of ['grip', 'maximize', 'wand', 'layout', 'backspace', 'image', 'palette', 'grid', 'sliders']) {
    const iconUri = getSvgIconDataUri(iconName, '#7C3AED')
    assert.ok(iconUri.startsWith('data:image/svg+xml;base64,'), `icon ${iconName} should render valid base64 svg`)
  }
})

test('首页聚合数据规范化：兼容后端嵌套 OverviewResponse DTO 字段', () => {
  const normalized = normalizeOverviewResponse({
    bookId: 2,
    bookName: '温暖小窝',
    year: 2026,
    month: 12,
    monthSummary: { expense: 1674.29, income: 4500, balance: 2825.71, entryCount: 43, avgDailyExpense: 79.73 },
    yearSummary: { expense: 8514.93, income: 4500, balance: -4014.93, entryCount: 164, avgDailyExpense: 23.99 },
    weekSummary: { expense: 120, income: 0, balance: -120, entryCount: 3, avgDailyExpense: 17.14 },
    budget: {
      monthlyBudget: 3000,
      used: 1674.29,
      remaining: 1325.71,
      usedPercent: 55.8,
      dailyAvailable: 120.52,
      avgDailyUsed: 79.73,
      status: 'NORMAL',
      personalBudget: {
        monthlyBudget: 1500,
        used: 900,
        remaining: 600,
        usedPercent: 60,
        dailyAvailable: 54.55,
        avgDailyUsed: 42.86,
        status: 'NORMAL'
      }
    },
    categoryAmounts: [
      { categoryKey: 'cat_food', categoryName: '餐饮美食', parentKey: 'cat_food', type: 'EXPENSE', monthAmount: 520, yearAmount: 3100, totalAmount: 3100 }
    ],
    wallets: [{ id: 1, name: '日常攒钱', balance: 880 }],
    walletTotalBalance: 880,
    recentEntries: [
      { id: 163, type: 'EXPENSE', amount: 60, title: '场地费', categoryKey: 'fitness', categoryName: '运动健身', entryDate: '2026-12-09', accountId: 7 }
    ],
    ledgerEntryCount: 44,
    ledgerDaysCount: 6
  })

  assert.equal(normalized.monthExpense, 1674.29)
  assert.equal(normalized.monthIncome, 4500)
  assert.equal(normalized.monthBalance, 2825.71)
  assert.equal(normalized.monthEntryCount, 43)
  assert.equal(normalized.monthAvgDailyExpense, 79.73)
  assert.equal(normalized.yearExpense, 8514.93)
  assert.equal(normalized.weekExpense, 120)
  assert.equal(normalized.categories.length, 1)
  assert.equal(normalized.categories[0].monthAmount, 520)
  assert.equal(normalized.budget.used, 1674.29)
  assert.equal(normalized.budget.remaining, 1325.71)
  assert.equal(normalized.budget.dailyRemaining, 120.52)
  assert.equal(normalized.budget.personalBudget.used, 900)
  assert.equal(normalized.budget.personalBudget.dailyRemaining, 54.55)
})

test('卡片排版底板与背景图工坊计算：九宫格、字号、底板透明度、缩放平移不露边与旧贴纸兼容', () => {
  // 旧版 sticker-br 无缝迁移到自由贴纸
  const migrated = normalizeCard({ uid: 'm1', type: 'poster', span: 'span-6x2', bgFit: 'sticker-br' })
  assert.equal(migrated.bgFit, 'sticker')
  assert.equal(migrated.bgPosX, 96)
  assert.equal(migrated.bgPosY, 96)
  assert.equal(migrated.bgScale, 36)

  // 铺满模式调整焦点时自动补足安全缩放余量，绝不露边
  const coverStyle = computeCardImageStyles({ bgFit: 'cover', bgScale: 100, bgPosX: 0, bgPosY: 100, bgImageOpacity: 80 })
  assert.equal(coverStyle.mode, 'cover')
  assert.match(coverStyle.style.transform, /scale\(1\.28\)/)
  assert.equal(coverStyle.style.opacity, '0.8')

  // 自由贴纸圆形样式（按卡片短边计算严格 1:1 正方形 rpx，杜绝宽卡变形）
  const stickerStyle = computeCardImageStyles({ span: 'span-6', bgFit: 'sticker', bgScale: 60, bgPosX: 50, bgPosY: 50, bgRadius: 999, bgImageOpacity: 90 })
  assert.equal(stickerStyle.mode, 'sticker')
  assert.equal(stickerStyle.isCircle, true)
  assert.equal(stickerStyle.style.width, '91rpx')
  assert.equal(stickerStyle.style.height, '91rpx')
  assert.equal(stickerStyle.style.borderRadius, '9999rpx')

  // 文字底板：无底板 / 磨砂胶囊 / 圆角色块
  assert.deepEqual(computeTextBackdropStyle({ type: 'poster', textBgMode: 'none' }), {})
  const pillBg = computeTextBackdropStyle({ type: 'poster', textBgMode: 'pill', textBgColor: '#0F172A', textBgOpacity: 70 })
  assert.equal(pillBg.background, 'rgba(15, 23, 42, 0.7)')
  assert.equal(pillBg.borderRadius, '999rpx')
})

test('图片 2x 尺寸优化、阿里云 OSS x-oss-process 转 WebP 与多图并发批合并解析', async () => {
  // 1. 阿里云 OSS 链接自动拼接 2x 尺寸与 WebP 参数
  const ossUrl = 'https://my-bucket.oss-cn-hangzhou.aliyuncs.com/home/maple.jpg'
  const opt = buildOptimizedImageUrl(ossUrl, { slot: getHomeCardImageSlot('span-6x2') })
  assert.equal(
    opt,
    'https://my-bucket.oss-cn-hangzhou.aliyuncs.com/home/maple.jpg?x-oss-process=image/resize,m_fill,w_680,h_740,limit_1/auto-orient,1/format,webp/quality,q_82'
  )
  // 幂等不重复拼接
  assert.equal(buildOptimizedImageUrl(opt, { slot: 'avatar' }), opt)

  // 支持注册自定义 OSS CDN 域名
  registerOssImageHosts(['img.example.com'])
  const cdnOpt = buildOptimizedImageUrl('https://img.example.com/a.png?v=2', { slot: 'avatar' })
  assert.match(cdnOpt, /\?v=2&x-oss-process=image\/resize,m_fill,w_240,h_240,limit_1\/auto-orient,1\/format,webp\/quality,q_78$/)
  registerOssImageHosts([])

  // 非 OSS 的微信云存储签名链接保持原样，不破坏签名
  const tcbUrl = 'https://636c-prod.tcb.qcloud.la/a.jpg?sign=abc&t=123'
  assert.equal(buildOptimizedImageUrl(tcbUrl, { slot: 'avatar' }), tcbUrl)

  // 2. 上传端 2x 缩放计算（只缩不放）
  const shrunk = computeTarget2xDimensions(3000, 2000, 1080, 540)
  assert.equal(shrunk.needResize, true)
  assert.ok(shrunk.width <= 1080 && shrunk.height <= 540)
  const small = computeTarget2xDimensions(320, 320, 680, 740)
  assert.equal(small.needResize, false)

  // 3. 多图同帧并发解析合并为 1 次 wx.cloud.getTempFileURL 批量请求
  let rpcCount = 0
  const prevWx = globalThis.wx
  globalThis.wx = {
    cloud: {
      getTempFileURL: ({ fileList, success }) => {
        rpcCount += 1
        success({
          fileList: fileList.map((id) => ({
            fileID: id,
            tempFileURL: `https://bucket.oss-cn-hangzhou.aliyuncs.com/${id.slice(8)}`
          }))
        })
      }
    }
  }
  try {
    const [u1, u2, u3] = await Promise.all([
      resolveCloudImageUrl('cloud://env/card1.jpg', { slot: 'home-span-3' }),
      resolveCloudImageUrl('cloud://env/card2.jpg', { slot: 'home-span-6x2' }),
      resolveCloudImageUrl('cloud://env/card3.jpg', { slot: 'avatar' })
    ])
    assert.equal(rpcCount, 1)
    assert.match(u1, /w_360,h_360.*format,webp/)
    assert.match(u2, /w_680,h_740.*format,webp/)
    assert.match(u3, /w_240,h_240.*format,webp/)

    // 命中缓存不再发起网络请求
    const batch = await resolveCloudImageUrlsBatch(['cloud://env/card1.jpg', 'cloud://env/card2.jpg'])
    assert.equal(rpcCount, 1)
    assert.ok(batch['cloud://env/card1.jpg'].includes('format,webp'))
  } finally {
    globalThis.wx = prevWx
  }
})

test('我的个性化主题（独立子表方案 A）：打包首页布局与 OSS 背景图、引用保护、切换还原与按需同步', async () => {
  const storage = new Map()
  const prevUni = globalThis.uni
  globalThis.uni = {
    getStorageSync: (k) => storage.get(k) || '',
    setStorageSync: (k, v) => storage.set(k, v)
  }

  try {
    resetThemeSessionState()
    const {
      theme,
      themeKey,
      savedCustomThemes,
      activeSavedThemeId,
      syncSavedCustomThemes,
      upsertSavedCustomTheme,
      applySavedCustomTheme,
      deleteSavedCustomTheme,
      saveCustomTheme,
      selectTheme
    } = useAppTheme()

    const remoteTable = new Map()
    const mockUpsert = async (payload) => {
      const id = payload.id || `ut-srv-${remoteTable.size + 1}`
      const row = { ...payload, id, updatedAt: Date.now() }
      remoteTable.set(id, row)
      return { theme: row }
    }
    const mockActivate = async (uid, applyLayout) => ({ theme: remoteTable.get(uid), applyLayout })
    const mockDelete = async (uid) => {
      remoteTable.delete(uid)
    }

    const cardImg = 'https://my-bucket.oss-cn-hangzhou.aliyuncs.com/cost-sharing/home-card-backgrounds/7/1797-abcdef123456.jpg'
    const layoutJson = JSON.stringify({ version: 2, fabStyle: 'circle', cards: [{ uid: 'p1', type: 'poster', span: 'span-6x2', bgImage: cardImg }] })

    // 1. 新建保存第一套带首页布局与 OSS 背景图的浅色个性主题
    const r1 = await upsertSavedCustomTheme(
      {
        name: '蜜桃奶油',
        bgColor: '#FFEAF2',
        bgMode: 'soft-gradient',
        accentColor: '#FF4D8D',
        includeHomeLayout: true,
        homeLayoutJson: layoutJson
      },
      mockUpsert,
      { includeTabBar: false, activate: true }
    )
    assert.equal(themeKey.value, CUSTOM_THEME_KEY)
    assert.equal(theme.value.name, '蜜桃奶油')
    assert.equal(activeSavedThemeId.value, r1.saved.id)
    assert.equal(savedCustomThemes.value.length, 1)
    assert.equal(savedCustomThemes.value[0].includeHomeLayout, true)
    assert.equal(savedCustomThemes.value[0].coverImage, cardImg)
    // 引用保护：被已保存个性主题引用的 OSS 图不能被首页删卡误删
    assert.equal(isImageReferencedBySavedThemes(cardImg), true)
    assert.equal(isImageReferencedBySavedThemes(`${cardImg}?x-oss-process=image/format,webp`), true)
    assert.equal(isImageReferencedBySavedThemes('https://my-bucket.oss-cn-hangzhou.aliyuncs.com/cost-sharing/home-card-backgrounds/7/other.jpg'), false)
    // app_custom_theme_v1 保持极简，不含 savedThemes 数组
    assert.equal(storage.get('app_custom_theme_v1').includes('savedThemes'), false)

    // 2. 再保存第二套暗夜个性主题（留空名称自动命名）
    const r2 = await upsertSavedCustomTheme({ name: '', bgColor: '#141B2D', bgMode: 'solid', accentColor: '#38BDF8', includeHomeLayout: false }, mockUpsert, {
      includeTabBar: false,
      activate: true
    })
    assert.equal(savedCustomThemes.value.length, 2)
    assert.equal(r2.saved.name, '我的主题 2')
    assert.equal(theme.value.isDark, true)
    assert.equal(activeSavedThemeId.value, r2.saved.id)

    // 3. 切回第一套主题，应带回其打包的 homeLayoutJson，并可编辑更新名称
    const activated = await applySavedCustomTheme(r1.saved.id, mockActivate, { includeTabBar: false, applyLayout: true })
    assert.equal(activated.applied.name, '蜜桃奶油')
    assert.equal(activated.homeLayoutJson, layoutJson)
    assert.equal(activeSavedThemeId.value, r1.saved.id)

    await upsertSavedCustomTheme(
      {
        id: r1.saved.id,
        name: '樱花拿铁',
        bgColor: '#FFEAF2',
        bgMode: 'solid',
        accentColor: '#E11D48',
        includeHomeLayout: true,
        homeLayoutJson: layoutJson
      },
      mockUpsert,
      { includeTabBar: false, activate: true }
    )
    assert.equal(savedCustomThemes.value.length, 2)
    assert.equal(theme.value.name, '樱花拿铁')
    assert.equal(theme.value.accentSolid, '#E11D48')

    // 4. 切换到预设主题再调用旧 saveCustomTheme，不影响独立存储的个性主题列表
    await selectTheme('mint-sakura')
    assert.equal(activeSavedThemeId.value, '')
    await saveCustomTheme({ bgColor: '#E8F4FF', accentColor: '#2563EB' }, null, { includeTabBar: false })
    assert.equal(savedCustomThemes.value.length, 2)

    // 5. 删除一套个性主题
    await deleteSavedCustomTheme(r2.saved.id, mockDelete, { includeTabBar: false })
    assert.equal(savedCustomThemes.value.length, 1)
    assert.equal(savedCustomThemes.value[0].name, '樱花拿铁')

    // 6. 模拟冷启动按需拉取独立表列表
    storage.clear()
    resetThemeSessionState()
    assert.equal(savedCustomThemes.value.length, 0)
    await syncSavedCustomThemes(async () => Array.from(remoteTable.values()))
    assert.equal(savedCustomThemes.value.length, 1)
    assert.equal(savedCustomThemes.value[0].name, '樱花拿铁')
    assert.equal(isImageReferencedBySavedThemes(cardImg), true)
  } finally {
    globalThis.uni = prevUni
    resetThemeSessionState()
  }
})

test('阿里云 OSS 直传签名上传与双兼容清理：直传 OSS 返回公网 URL，删除按类型分流', async () => {
  const prevUni = globalThis.uni
  const prevWx = globalThis.wx
  const uploadedForms = []
  const deletedCloudIds = []
  const deletedOssUrls = []

  globalThis.uni = {
    showLoading() {},
    hideLoading() {},
    showToast() {},
    uploadFile: ({ url, filePath, name, formData, success }) => {
      uploadedForms.push({ url, filePath, name, formData })
      success({ statusCode: 200, data: '' })
    }
  }
  globalThis.wx = {
    cloud: {
      deleteFile: ({ fileList, success }) => {
        deletedCloudIds.push(...fileList)
        success({})
      }
    }
  }

  try {
    const res = await uploadToCloud('/tmp/maple.png', 'home-card-backgrounds', {
      policyFetcher: async ({ folder, fileName, contentType }) => {
        assert.equal(folder, 'home-card-backgrounds')
        assert.equal(fileName, 'img.png')
        assert.equal(contentType, 'image/png')
        return {
          host: 'https://my-bucket.oss-cn-hangzhou.aliyuncs.com',
          objectKey: 'cost-sharing/home-card-backgrounds/7/1797000000-abcdef123456.png',
          publicUrl: 'https://my-bucket.oss-cn-hangzhou.aliyuncs.com/cost-sharing/home-card-backgrounds/7/1797000000-abcdef123456.png',
          accessKeyId: 'test-ak',
          policy: 'base64-policy',
          signature: 'hmac-sig',
          successActionStatus: '200'
        }
      }
    })

    assert.equal(uploadedForms.length, 1)
    assert.equal(uploadedForms[0].url, 'https://my-bucket.oss-cn-hangzhou.aliyuncs.com')
    assert.equal(uploadedForms[0].formData.key, 'cost-sharing/home-card-backgrounds/7/1797000000-abcdef123456.png')
    assert.equal(uploadedForms[0].formData.signature, 'hmac-sig')
    assert.equal(res.fileID, 'https://my-bucket.oss-cn-hangzhou.aliyuncs.com/cost-sharing/home-card-backgrounds/7/1797000000-abcdef123456.png')

    assert.equal(isManagedImageUrl(res.fileID), true)
    assert.equal(isManagedImageUrl('cloud://prod-env/a.jpg'), true)
    assert.equal(isManagedImageUrl('https://third-party.example.com/photo.jpg'), false)

    // 删除阿里云 OSS 图片自动剥离 x-oss-process 查询参数
    await deleteFromCloud(`${res.fileID}?x-oss-process=image/format,webp`, {
      ossDeleter: async (u) => deletedOssUrls.push(u)
    })
    assert.deepEqual(deletedOssUrls, [res.fileID])

    // 历史 cloud:// 图片继续走 wx.cloud.deleteFile
    await deleteFromCloud('cloud://prod-env/old.jpg')
    assert.deepEqual(deletedCloudIds, ['cloud://prod-env/old.jpg'])

    // 悬浮记账钮自定义图片（圆形头像 / 透明贴纸）规范化
    const normFab = normalizeHomeLayout({
      fabStyle: 'circle',
      fabImage: res.fileID,
      fabImageFit: 'sticker',
      cards: [{ uid: 'c1', type: 'summary', span: 'span-12' }]
    })
    assert.equal(normFab.fabImage, res.fileID)
    assert.equal(normFab.fabImageFit, 'sticker')
  } finally {
    globalThis.uni = prevUni
    globalThis.wx = prevWx
  }
})

test('多账本可滑动预算卡：所有账本汇总、个人账本、共享账本与指定账本筛选', () => {
  const overview = normalizeOverviewResponse({
    bookId: 2,
    bookName: '温暖小窝',
    personal: false,
    memberCount: 2,
    year: 2026,
    month: 12,
    budget: {
      monthlyBudget: 5000,
      used: 2000,
      remaining: 3000,
      usedPercent: 40,
      dailyAvailable: 300,
      avgDailyUsed: 100,
      status: 'NORMAL',
      personalBudget: {
        monthlyBudget: 2500,
        used: 1200,
        remaining: 1300,
        usedPercent: 48,
        dailyAvailable: 130,
        avgDailyUsed: 60,
        status: 'NORMAL'
      }
    },
    bookBudgets: [
      {
        bookId: 1,
        bookName: '个人账本',
        personal: true,
        memberCount: 1,
        budget: {
          monthlyBudget: 3000,
          used: 1000,
          remaining: 2000,
          usedPercent: 33.3,
          dailyAvailable: 200,
          avgDailyUsed: 50,
          status: 'NORMAL',
          personalBudget: { monthlyBudget: 0, used: 1000, remaining: 0, usedPercent: 0, dailyAvailable: 0, avgDailyUsed: 50, status: 'NONE' }
        }
      },
      {
        bookId: 2,
        bookName: '温暖小窝',
        personal: false,
        memberCount: 2,
        budget: {
          monthlyBudget: 5000,
          used: 2000,
          remaining: 3000,
          usedPercent: 40,
          dailyAvailable: 300,
          avgDailyUsed: 100,
          status: 'NORMAL',
          personalBudget: {
            monthlyBudget: 2500,
            used: 1200,
            remaining: 1300,
            usedPercent: 48,
            dailyAvailable: 130,
            avgDailyUsed: 60,
            status: 'NORMAL'
          }
        }
      }
    ]
  })

  const fixedNow = new Date(2026, 11, 22) // 2026-12-22 -> 剩余 10 天

  // 1. 默认 "all"：返回 [所有账本汇总, 个人账本, 温暖小窝] 3 页可滑动
  const allSlides = buildBudgetSlides(overview, { bookFilter: 'all' }, fixedNow)
  assert.equal(allSlides.length, 3)
  assert.equal(allSlides[0].kind, 'all')
  assert.equal(allSlides[0].badgeText, '所有账本 · 共2本')
  assert.equal(allSlides[1].bookName, '个人账本')
  assert.equal(allSlides[1].canToggleScope, false)
  assert.equal(allSlides[2].bookName, '温暖小窝')
  assert.equal(allSlides[2].canToggleScope, true)

  // 汇总页：整本维度 = 3000+5000=8000，已消费 1000+2000=3000，剩余 5000，日均剩余 500
  const allBookMetrics = resolveBudgetSlideMetrics(allSlides[0], 'book')
  assert.equal(allBookMetrics.configured, true)
  assert.equal(allBookMetrics.limit, 8000)
  assert.equal(allBookMetrics.used, 3000)
  assert.equal(allBookMetrics.remaining, 5000)
  assert.equal(allBookMetrics.dailyRemaining, 500)

  // 汇总页：我的维度 = 个人账本 3000 + 共享我的 2500 = 5500，我已承担 1000+1200=2200，剩余 3300
  const allMineMetrics = resolveBudgetSlideMetrics(allSlides[0], 'mine')
  assert.equal(allMineMetrics.limit, 5500)
  assert.equal(allMineMetrics.used, 2200)
  assert.equal(allMineMetrics.remaining, 3300)
  assert.equal(allMineMetrics.usedPercent, 40)
  assert.equal(allMineMetrics.dailyRemaining, 330)

  // 2. 仅个人账本
  const personalSlides = buildBudgetSlides(overview, { bookFilter: 'personal' }, fixedNow)
  assert.equal(personalSlides.length, 1)
  assert.equal(personalSlides[0].bookId, 1)
  assert.equal(resolveBudgetSlideMetrics(personalSlides[0], 'mine').effectiveScope, 'book')

  // 3. 仅共享账本
  const sharedSlides = buildBudgetSlides(overview, { bookFilter: 'shared' }, fixedNow)
  assert.equal(sharedSlides.length, 1)
  assert.equal(sharedSlides[0].bookId, 2)
  assert.equal(sharedSlides[0].badgeText, '温暖小窝 · 共享账本')

  // 4. 指定某个账本
  const specificSlides = buildBudgetSlides(overview, { bookFilter: 'book:2' }, fixedNow)
  assert.equal(specificSlides.length, 1)
  assert.equal(specificSlides[0].bookId, 2)

  // 5. 单账本账号不生成冗余汇总页
  const singleOv = normalizeOverviewResponse({
    bookId: 1,
    bookName: '个人账本',
    personal: true,
    year: 2026,
    month: 12,
    budget: { monthlyBudget: 3000, used: 1000, remaining: 2000, usedPercent: 33.3, dailyAvailable: 200, avgDailyUsed: 50, status: 'NORMAL' }
  })
  const singleSlides = buildBudgetSlides(singleOv, { bookFilter: 'all' }, fixedNow)
  assert.equal(singleSlides.length, 1)
  assert.equal(singleSlides[0].bookId, 1)

  // 6. aggregateBudgetItems 空安全
  const emptyAgg = aggregateBudgetItems([], 2026, 12, fixedNow)
  assert.equal(emptyAgg.monthlyBudget, 0)
  assert.equal(emptyAgg.status, 'NONE')
})

test('统一多页叠放滑块与每页独立样式：年月日自由选、预算自选页数、荷包/计算器/画报相册与每页独立背景图', () => {
  const overview = normalizeOverviewResponse({
    bookId: 2,
    bookName: '温暖小窝',
    personal: false,
    year: 2026,
    month: 12,
    monthSummary: { expense: 2000, income: 6000, balance: 4000, entryCount: 18, avgDailyExpense: 100 },
    yearSummary: { expense: 24000, income: 80000, balance: 56000, entryCount: 210, avgDailyExpense: 68 },
    weekSummary: { expense: 420, income: 0, balance: -420, entryCount: 5, avgDailyExpense: 60 },
    daySummary: { expense: 88, income: 0, balance: -88, entryCount: 2, avgDailyExpense: 88 },
    bookBudgets: [
      {
        bookId: 1,
        bookName: '个人账本',
        personal: true,
        budget: { monthlyBudget: 3000, used: 900, remaining: 2100, usedPercent: 30, dailyAvailable: 210, avgDailyUsed: 45, status: 'NORMAL' },
        monthSummary: { expense: 900, income: 5000, balance: 4100, entryCount: 10, avgDailyExpense: 45 }
      },
      {
        bookId: 2,
        bookName: '温暖小窝',
        personal: false,
        budget: { monthlyBudget: 5000, used: 2000, remaining: 3000, usedPercent: 40, dailyAvailable: 300, avgDailyUsed: 100, status: 'NORMAL' },
        monthSummary: { expense: 2000, income: 6000, balance: 4000, entryCount: 18, avgDailyExpense: 100 }
      }
    ],
    wallets: [
      { id: 11, name: '旅行基金', balance: 3200, targetAmount: 10000 },
      { id: 12, name: '应急储蓄', balance: 8500, targetAmount: 20000 }
    ],
    calculators: [
      {
        id: 101,
        name: '两人生活分账',
        avatar: '🏠',
        memberCount: 2,
        feeCount: 4,
        billCount: 6,
        unsettledCount: 1,
        latestBillPeriod: '2026年12月',
        latestBillTotal: 2380,
        latestBillUnsettled: true
      },
      {
        id: 102,
        name: '水电燃气分摊',
        avatar: '⚡',
        memberCount: 2,
        feeCount: 3,
        billCount: 12,
        unsettledCount: 0,
        latestBillPeriod: '2026年11月',
        latestBillTotal: 420,
        latestBillUnsettled: false
      }
    ]
  })

  // 1. 周期卡：可仅选1项（年，不滑动），也可一张卡选「月+日」（2页滑动）
  const yearOnlyCard = createCardInstance('period', { cfg: { periods: ['year'] } })
  assert.equal(buildCardSlides(yearOnlyCard, overview).length, 1)

  const monthDayCard = createCardInstance('period', { cfg: { periods: ['month', 'day'] } })
  const mdSlides = buildCardSlides(monthDayCard, overview)
  assert.equal(mdSlides.length, 2)
  assert.equal(mdSlides[0].label, '本月')
  assert.equal(mdSlides[0].expense, 2000)
  assert.equal(mdSlides[1].label, '今日')
  assert.equal(mdSlides[1].expense, 88)

  // 2. 预算卡自由勾选页数：只选1本不滑动，加入温暖小窝后变2页滑动
  const budOne = createCardInstance('budget', { cfg: { budgetSlides: ['book:1'] } })
  assert.equal(buildCardSlides(budOne, overview).length, 1)
  const budTwo = createCardInstance('budget', { cfg: { budgetSlides: ['book:1', 'book:2'] } })
  const budTwoSlides = buildCardSlides(budTwo, overview)
  assert.equal(budTwoSlides.length, 2)
  assert.equal(budTwoSlides[0].bookName, '个人账本')
  assert.equal(budTwoSlides[1].bookName, '温暖小窝')

  // 3. 每页独立样式与背景图互不串扰
  let styledBud = patchCardSlideStyle(budTwo, 'book:1', { bgColor: '#E8F3FF', bgImage: 'https://image.higheq.top/p1.jpg' }, 2)
  styledBud = patchCardSlideStyle(styledBud, 'book:2', { bgColor: '#FFE4EF', bgImage: 'https://image.higheq.top/p2.jpg', textColor: '#4A1D34' }, 2)
  const normStyled = normalizeCard(styledBud)
  const eff1 = resolveEffectiveSlideCard(normStyled, 'book:1')
  const eff2 = resolveEffectiveSlideCard(normStyled, 'book:2')
  assert.equal(eff1.bgColor, '#E8F3FF')
  assert.equal(eff1.bgImage, 'https://image.higheq.top/p1.jpg')
  assert.equal(eff2.bgColor, '#FFE4EF')
  assert.equal(eff2.bgImage, 'https://image.higheq.top/p2.jpg')
  assert.equal(eff2.textColor, '#4A1D34')

  const imgs = collectLayoutImageUrls({ cards: [normStyled] })
  assert.ok(imgs.includes('https://image.higheq.top/p1.jpg'))
  assert.ok(imgs.includes('https://image.higheq.top/p2.jpg'))

  // 4. 分账计算器卡：默认展示全部常用方案（2页），或锁定单方案（1页不滑动）
  const calcAll = createCardInstance('calculator')
  assert.equal(buildCardSlides(calcAll, overview).length, 2)
  const calcSingle = createCardInstance('calculator', { cfg: { calculatorIds: ['101'] } })
  const calcSingleSlides = buildCardSlides(calcSingle, overview)
  assert.equal(calcSingleSlides.length, 1)
  assert.equal(calcSingleSlides[0].name, '两人生活分账')
  assert.equal(calcSingleSlides[0].unsettledCount, 1)

  // 5. 荷包/收支/近期账单/倒计时/画报相册多页
  const walMulti = createCardInstance('wallet', { cfg: { walletIds: ['11', '12'] } })
  assert.equal(buildCardSlides(walMulti, overview).length, 2)

  const sumMulti = createCardInstance('summary', { cfg: { summarySlides: ['all', 'book:1', 'book:2'] } })
  const sumSlides = buildCardSlides(sumMulti, overview)
  assert.equal(sumSlides.length, 3)
  assert.equal(sumSlides[0].expense, 2900)

  const posterAlbum = createCardInstance('poster', {
    cfg: {
      slides: [
        { id: 'p1', overlayMode: 'slogan', slogan: '去冰岛看极光' },
        { id: 'p2', overlayMode: 'slogan', slogan: '今年攒下 5 万' }
      ]
    }
  })
  assert.equal(buildCardSlides(posterAlbum, overview).length, 2)
})

test('GIF 动图支持：原样直传跳过缩放压缩、读取跳过 OSS 静态转码、超过 2MB 自动拦截', async () => {
  const gifUrl = 'https://image.higheq.top/cost-sharing/home-card-backgrounds/7/1797000000-abcdef123456.gif'
  assert.equal(isGifImageUrl(gifUrl), true)
  assert.equal(isGifFormatPath('/tmp/kitty.GIF'), true)
  assert.equal(buildOptimizedImageUrl(gifUrl, { slot: 'home-span-6' }), gifUrl)

  const prevUni = globalThis.uni
  let compressCalled = 0
  let uploadedCount = 0
  let currentMockSize = 1024 * 1024 // 1MB
  globalThis.uni = {
    showLoading: () => {},
    hideLoading: () => {},
    showToast: () => {},
    compressImage: () => {
      compressCalled++
    },
    getFileSystemManager: () => ({
      getFileInfo: ({ success }) => success({ size: currentMockSize })
    }),
    uploadFile: ({ success }) => {
      uploadedCount++
      success({ statusCode: 200 })
    }
  }
  try {
    const policyFetcher = async ({ fileName, contentType }) => {
      assert.equal(fileName, 'img.gif')
      assert.equal(contentType, 'image/gif')
      return {
        host: 'https://my-bucket.oss-cn-hangzhou.aliyuncs.com',
        objectKey: 'cost-sharing/home-card-backgrounds/7/1797000000-abcdef123456.gif',
        publicUrl: gifUrl,
        accessKeyId: 'ak',
        policy: 'pol',
        signature: 'sig',
        successActionStatus: '200'
      }
    }

    const res = await uploadImageWithCompress('/tmp/dance.gif', {
      folder: 'home-card-backgrounds',
      slot: 'home-span-6',
      needCompress: true,
      policyFetcher
    })
    assert.equal(res.fileID, gifUrl)
    assert.equal(compressCalled, 0)
    assert.equal(uploadedCount, 1)

    currentMockSize = MAX_GIF_UPLOAD_BYTES + 1024
    await assert.rejects(
      () =>
        uploadImageWithCompress('/tmp/huge.gif', {
          folder: 'home-card-backgrounds',
          slot: 'home-span-6',
          needCompress: true,
          policyFetcher
        }),
      (err) => err?.code === 'GIF_TOO_LARGE'
    )
    assert.equal(uploadedCount, 1)
  } finally {
    globalThis.uni = prevUni
  }
})

test('风格整套主题库：本地保留 4 套免费兜底主题，服务端下发 5 大分类 19 套原创主题、连景切图、快捷记账图标联动与删除保护', async () => {
  assert.equal(OFFICIAL_THEME_PACKS.length, 4)
  assert.deepEqual(
    OFFICIAL_THEME_CATEGORIES.map((c) => c.label),
    ['节日限定', '治愈风景风', '女生甜美风', '卡通 IP 风', '男生潮酷风']
  )
  // 本地 4 套兜底主题均可独立工作
  const fallbackPreviews = listOfficialThemePreviews()
  assert.equal(fallbackPreviews.length, 4)

  // 使用后端种子目录完整水合全部 19 套官方主题并逐项校验
  const seed = JSON.parse(fs.readFileSync(path.resolve('backend/src/main/resources/official-themes-seed.json'), 'utf8'))
  try {
    hydrateOfficialThemeCatalog(seed, { persist: false })
    const previews = listOfficialThemePreviews()
    assert.equal(previews.length, 19)

    for (const preview of previews) {
      assert.equal(preview.isOfficialPack, true)
      assert.equal(isOfficialThemeKey(preview.key), true)
      assert.ok(['festival', 'scenic', 'sweet', 'cartoon', 'cool'].includes(preview.categoryKey))
      assert.ok(preview.posterThumb.includes('x-oss-process='))
      assert.ok(preview.fabThumb.includes('x-oss-process='))

      const icons = resolveQuickMenuIcons(preview.key)
      assert.ok(icons && icons.voice && icons.text && icons.manual && icons.template)
      assert.ok(icons.voice.includes('x-oss-process='))

      const bundle = buildOfficialThemeBundle(preview.key)
      assert.ok(bundle)
      assert.equal(bundle.customTheme.activeSavedId, preview.key)
      assert.equal(bundle.customTheme.activeSavedName, preview.name)
      assert.ok(bundle.homeLayout.cards.length >= 5)
      assert.ok(bundle.homeLayout.fabImage.includes('/official-themes/'))
      assert.equal(bundle.homeLayout.fabImageFit, 'sticker')

      const summaryCard = bundle.homeLayout.cards.find((c) => c.type === 'summary')
      const budgetCard = bundle.homeLayout.cards.find((c) => c.type === 'budget')
      assert.equal(summaryCard?.bgFit, 'cover')
      assert.ok(summaryCard?.bgImage?.includes('/official-themes/'))
      assert.ok(budgetCard)

      if (
        preview.key === 'official-strawberry-bunny' ||
        preview.key === 'official-cheese-peach-cp' ||
        preview.key === 'official-xmas-jingle-hearth' ||
        preview.key === 'official-xmas-kawaii-party' ||
        preview.key === 'official-xmas-snow-cabin' ||
        preview.key === 'official-xmas-ginger-bear'
      ) {
        assert.ok(isGifImageUrl(summaryCard?.bgImage))
        assert.ok(isGifImageUrl(bundle.homeLayout.fabImage))
      }
      if (preview.key === 'official-cheese-peach-cp') {
        assert.ok(bundle.pack.posterUrl.endsWith('/cheese-peach-cp/poster_v2.jpg'))
        assert.ok(bundle.homeLayout.fabImage.endsWith('/cheese-peach-cp/fab_anim_v2.gif'))
        assert.ok(summaryCard?.bgImage?.endsWith('/cheese-peach-cp/bg_summary_v2.gif'))
      }
      if (preview.key === 'official-obsidian-cyber-cat') {
        assert.ok(bundle.pack.posterUrl.endsWith('/poster_v2.jpg'))
        assert.ok(bundle.homeLayout.fabImage.endsWith('/fab_v2.png'))
        assert.ok(summaryCard?.bgImage?.endsWith('/bg_summary_v2.jpg'))
      }
      if (preview.key === 'official-sunlit-meadow' || preview.key === 'official-whitewall-rose') {
        assert.ok(bundle.homeLayout.fabImage.endsWith('/fab_v2.png'))
      }
      if (preview.key === 'official-undersea-buddy-cp') {
        assert.ok(bundle.pack.posterUrl.endsWith('/undersea-buddy-cp/poster.jpg'))
        assert.ok(bundle.homeLayout.fabImage.endsWith('/undersea-buddy-cp/fab.png'))
        assert.ok(summaryCard?.bgImage?.endsWith('/undersea-buddy-cp/bg_summary.jpg'))
      }
      if (preview.key === 'official-line-puppy-diary') {
        assert.ok(bundle.pack.posterUrl.endsWith('/line-puppy-diary/poster.jpg'))
        assert.ok(bundle.homeLayout.fabImage.endsWith('/line-puppy-diary/fab.png'))
        assert.ok(summaryCard?.bgImage?.endsWith('/line-puppy-diary/bg_summary.jpg'))
      }
      if (preview.categoryKey === 'scenic') {
        assert.equal(budgetCard?.bgFit, 'cover')
        assert.ok(budgetCard?.bgImage?.includes('bg_budget.jpg'))
      }
    }

    // 内置主题素材库：按当前主题优先排序，同时包含各套主题的图文背景（含 GIF 动图）与贴纸
    const lib = listOfficialImageAssets('official-cheese-peach-cp')
    assert.ok(lib.backgrounds.length >= 20)
    assert.ok(lib.stickers.length >= 8)
    assert.equal(lib.backgrounds[0].themeKey, 'official-cheese-peach-cp')
    assert.equal(lib.backgrounds[0].isGif, true)
    // GIF 动图缩略图保持原样不加 OSS 静态 WebP 转换，避免丢帧
    assert.equal(lib.backgrounds[0].thumb.includes('x-oss-process='), false)

    // 即使按浮钮 URL 回溯也能匹配到主题快捷图标
    const fallbackIcons = resolveQuickMenuIcons('custom-copy-1', OFFICIAL_THEME_PACKS[0].fabUrl)
    assert.ok(fallbackIcons?.voice)
    assert.equal(resolveQuickMenuIcons('mint-sakura', ''), null)

    // 官方主题共享素材绝不允许被用户删卡/换图时调用 OSS 删除接口
    let deleted = 0
    await deleteFromCloud(OFFICIAL_THEME_PACKS[0].posterUrl, {
      ossDeleter: async () => {
        deleted++
      }
    })
    assert.equal(deleted, 0)
  } finally {
    resetOfficialThemeCatalogToDefaults()
  }
})

test('动态官方主题与类目热更新：远端新增类目与纯 JSON 主题免发版生效，维护模式清空官方素材', async () => {
  try {
    resetOfficialThemeCatalogToDefaults()
    const { categories, previews, maintenanceMode, maintenanceMessage } = useOfficialThemeCatalog()
    assert.equal(categories.value.length, 5)
    assert.equal(previews.value.length, 4)
    assert.equal(maintenanceMode.value, false)

    // 1. 模拟后端返回全新类目「复古胶片风」与新主题（纯 cards JSON + 自定义背景键名）
    const synced = await syncOfficialThemeCatalog(
      async () => ({
        version: 2026122201,
        maintenanceMode: false,
        maintenanceMessage: '',
        categories: [{ key: 'retro', label: '复古胶片风', sortOrder: 10, enabled: true }],
        packs: [
          {
            key: 'official-film-cafe',
            slug: 'film-cafe',
            name: '胶片秋日咖啡',
            categoryKey: 'retro',
            badge: '胶片实拍',
            tagline: '暖调秋日街角咖啡馆',
            isDark: false,
            bgColor: '#F8F3EC',
            bgMode: 'solid',
            accentColor: '#C86D3B',
            swatches: ['#F8F3EC', '#E8C5A5', '#C86D3B'],
            posterUrl: 'https://image.higheq.top/cost-sharing/official-themes/film-cafe/poster.jpg',
            fabUrl: 'https://image.higheq.top/cost-sharing/official-themes/film-cafe/fab.png',
            backgrounds: {
              summary: 'https://image.higheq.top/cost-sharing/official-themes/film-cafe/bg_summary.jpg',
              customFilm: 'https://image.higheq.top/cost-sharing/official-themes/film-cafe/custom_film.jpg'
            },
            quickMenuIcons: {
              voice: 'https://image.higheq.top/cost-sharing/official-themes/film-cafe/fab.png',
              text: 'https://image.higheq.top/cost-sharing/official-themes/film-cafe/poster.jpg',
              manual: 'https://image.higheq.top/cost-sharing/official-themes/film-cafe/poster.jpg',
              template: 'https://image.higheq.top/cost-sharing/official-themes/film-cafe/poster.jpg'
            },
            cards: [
              {
                uid: 'ofc_sum',
                type: 'summary',
                span: 'span-12',
                bgColor: '#F8F3EC',
                bgImage: 'https://image.higheq.top/cost-sharing/official-themes/film-cafe/bg_summary.jpg',
                bgFit: 'cover'
              }
            ],
            sortOrder: 10,
            enabled: true
          }
        ]
      }),
      { force: true }
    )
    assert.equal(synced, true)
    assert.equal(getOfficialThemeCategories().length, 1)
    assert.equal(categories.value[0].label, '复古胶片风')
    assert.equal(previews.value.length, 1)
    assert.equal(previews.value[0].category, '复古胶片风')
    assert.equal(isOfficialThemeKey('official-film-cafe'), true)

    const bundle = buildOfficialThemeBundle('official-film-cafe')
    assert.ok(bundle)
    assert.equal(bundle.homeLayout.cards.length, 1)
    assert.equal(bundle.homeLayout.cards[0].uid, 'ofc_sum')
    assert.ok(resolveQuickMenuIcons('official-film-cafe')?.voice.includes('film-cafe/fab.png'))

    // 自定义背景键名自动纳入装扮素材库
    const assets = listOfficialImageAssets('official-film-cafe')
    assert.ok(assets.backgrounds.some((b) => b.url.includes('custom_film.jpg')))

    // 2. 开启提审装修升级模式：清空全部官方类目与主题预览
    hydrateOfficialThemeCatalog(
      {
        version: 2026122202,
        maintenanceMode: true,
        maintenanceMessage: '主题库装修升级中，稍后开放',
        categories: [],
        packs: []
      },
      { persist: false }
    )
    assert.equal(maintenanceMode.value, true)
    assert.equal(maintenanceMessage.value, '主题库装修升级中，稍后开放')
    assert.equal(categories.value.length, 0)
    assert.equal(previews.value.length, 0)
  } finally {
    resetOfficialThemeCatalogToDefaults()
  }
})

test('精品装扮切回纯净皮肤：准确检测背景图，并在清除背景图时完整保留首页卡片排布与配置', () => {
  const def = buildDefaultHomeLayout()
  assert.equal(hasHomeLayoutBackgroundImages(def), false)

  const bundle = buildOfficialThemeBundle('official-ink-jiangnan')
  assert.ok(bundle)
  assert.equal(hasHomeLayoutBackgroundImages(bundle.homeLayout), true)

  // 给其中一张卡片额外增加子页独立背景图与字号设置
  const withSlideImg = {
    ...bundle.homeLayout,
    cards: bundle.homeLayout.cards.map((c, i) =>
      i === 0
        ? {
            ...c,
            slideStyles: {
              current: { bgImage: 'https://example.com/s0.jpg', bgColor: '#FFE4EF', fontScale: 'lg' }
            }
          }
        : c
    )
  }
  assert.equal(hasHomeLayoutBackgroundImages(withSlideImg), true)

  const stripped = stripHomeLayoutBackgrounds(withSlideImg)
  assert.equal(hasHomeLayoutBackgroundImages(stripped), false)
  // 卡片数量、uid、type、span 与 cfg 全部完整保留
  assert.equal(stripped.cards.length, withSlideImg.cards.length)
  for (let i = 0; i < withSlideImg.cards.length; i++) {
    assert.equal(stripped.cards[i].uid, withSlideImg.cards[i].uid)
    assert.equal(stripped.cards[i].type, withSlideImg.cards[i].type)
    assert.equal(stripped.cards[i].span, withSlideImg.cards[i].span)
    assert.deepEqual(stripped.cards[i].cfg, withSlideImg.cards[i].cfg)
    assert.equal(stripped.cards[i].bgImage, '')
    assert.equal(stripped.cards[i].bgColor, '')
    assert.equal(stripped.cards[i].textColor, '')
  }
  assert.equal(stripped.fabImage, '')
  // 非背景色/图的子页排版属性（如 fontScale）保留
  assert.equal(stripped.cards[0].slideStyles.current.fontScale, 'lg')
  assert.equal(stripped.cards[0].slideStyles.current.bgImage, undefined)
})

test('拉新邀请归因、同款分享链接拼装、白名单免限与精品装扮解锁判定', () => {
  const store = new Map()
  const prevUni = globalThis.uni
  globalThis.uni = {
    getStorageSync: (k) => (store.has(k) ? store.get(k) : ''),
    setStorageSync: (k, v) => store.set(k, v),
    removeStorageSync: (k) => store.delete(k)
  }
  try {
    resetThemeEntitlementsState()
    setCachedAccountId(88)

    // 1. 分享链接自动携带 inviter / scene / pack（白名单与普通用户均可正常送同款）
    const p1 = buildInviteSharePath('/pages/overview/index', { scene: 'theme', packKey: 'official-forest-pond-pups' })
    assert.equal(p1, '/pages/overview/index?inviter=88&scene=theme&pack=official-forest-pond-pups')
    const p2 = buildInviteSharePath('/pages/ledgerInvite/index?token=abc', { scene: 'book' })
    assert.equal(p2, '/pages/ledgerInvite/index?token=abc&inviter=88&scene=book')

    // 2. 启动参数捕获与读取
    const captured = captureReferralFromQuery({ inviter: '88', scene: 'theme', pack: 'official-forest-pond-pups' })
    assert.equal(captured.inviterId, 88)
    assert.equal(captured.scene, 'theme')
    assert.equal(captured.packKey, 'official-forest-pond-pups')
    assert.equal(getPendingReferral().inviterId, 88)
    clearPendingReferral()
    assert.equal(getPendingReferral(), null)

    // 3. 新用户欢迎赠礼弹层一次性消费
    saveReferralWelcome({ rewarded: true, inviterName: '李子', ticketsGranted: 1, packKey: 'official-forest-pond-pups' })
    const w1 = consumeReferralWelcome()
    assert.equal(w1.inviterName, '李子')
    assert.equal(w1.packKey, 'official-forest-pond-pups')
    assert.equal(consumeReferralWelcome(), null)

    // 4. 普通用户：FREE 免费、TICKET 锁定、已解锁列表放行
    const normalEnt = hydrateThemeEntitlements({
      unlimited: false,
      gateEnabled: true,
      freeSlots: 3,
      extraSlots: 0,
      maxSlots: 3,
      capSlots: 30,
      tickets: 0,
      invitedCount: 0,
      unlockedPackKeys: ['official-xmas-ginger-bear']
    })
    assert.equal(isOfficialPackUnlocked({ key: 'official-ink-jiangnan', unlockMode: 'FREE' }, normalEnt), true)
    assert.equal(isOfficialPackUnlocked({ key: 'official-forest-pond-pups', unlockMode: 'TICKET' }, normalEnt), false)
    assert.equal(isOfficialPackUnlocked({ key: 'official-xmas-ginger-bear', unlockMode: 'TICKET' }, normalEnt), true)

    // 5. 白名单用户：全站主题免限 + 30 槽位
    const vipEnt = hydrateThemeEntitlements({
      unlimited: true,
      gateEnabled: true,
      maxSlots: 30,
      invitedCount: 1,
      unlockedPackKeys: []
    })
    assert.equal(isOfficialPackUnlocked({ key: 'official-forest-pond-pups', unlockMode: 'TICKET' }, vipEnt), true)

    // 6. 邀请到账增量提示
    assert.equal(consumeNewInviteArrivalDelta({ invitedCount: 1 }), 0) // 首次写入基线不误报
    assert.equal(consumeNewInviteArrivalDelta({ invitedCount: 3 }), 2) // 新增 2 位好友
    assert.equal(consumeNewInviteArrivalDelta({ invitedCount: 3 }), 0) // 消费后归零
  } finally {
    resetThemeEntitlementsState()
    globalThis.uni = prevUni
  }
})

test('我的页面与首页装扮风格主题仅展示当前有权使用的主题并提供主题商店轻引导', () => {
  const mineSrc = fs.readFileSync(path.resolve('src/pages/mine/index.vue'), 'utf8')
  assert.match(mineSrc, /useThemeEntitlements/)
  assert.match(mineSrc, /syncThemeEntitlements\(\(\) => api\.themeEntitlements\.getSilent\(\), \{ force: true \}\)/)
  assert.match(
    mineSrc,
    /unlockedOfficialThemes\s*=\s*computed\(\(\)\s*=>\s*\(officialThemes\.value \|\| \[\]\)\.filter\(\(item\) => checkPackUnlocked\(item\)\)/s
  )
  assert.match(mineSrc, /th-swatch-more/)
  assert.match(mineSrc, /if \(item\.isOfficialPack\)\s*\{\s*if \(!checkPackUnlocked\(item\)\)\s*\{\s*pendingUnlockPack\.value = item;?\s*return;?\s*\}/s)
  assert.match(mineSrc, /<ThemeHomePreview/)
  assert.match(mineSrc, /api\.themeEntitlements\.unlock\(target\.key\)/)

  const dockSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeDressDock.vue'), 'utf8')
  assert.match(
    dockSrc,
    /availableOfficialPacks\s*=\s*computed\(\(\)\s*=>\s*\(officialPacks\.value \|\| \[\]\)\.filter\(\(pack\) => checkPackUnlocked\(pack\)\)/s
  )
  assert.match(dockSrc, /v-for="pack in availableOfficialPacks"/)
  assert.match(dockSrc, /@tap="\$emit\('open-theme-store'\)"/)
  assert.match(dockSrc, /dk-official-more/)

  const overviewSrc = fs.readFileSync(path.resolve('src/pages/overview/index.vue'), 'utf8')
  assert.match(overviewSrc, /@open-theme-store="openThemeStoreFromDock"/)
  assert.match(overviewSrc, /const openThemeStoreFromDock = \(\) => \{\s*uni\.navigateTo\(\{ url: ["']\/subpackages\/manage\/theme\/index["'] \}\);?/s)
})

test('首页装扮弹窗主题素材库仅列出免费与已解锁主题素材，不泄露未解锁主题素材', () => {
  const seed = JSON.parse(fs.readFileSync(path.resolve('backend/src/main/resources/official-themes-seed.json'), 'utf8'))
  hydrateOfficialThemeCatalog(seed, { persist: false })
  const normalEnt = hydrateThemeEntitlements({
    unlimited: false,
    gateEnabled: true,
    tickets: 0,
    unlockedPackKeys: ['official-xmas-ginger-bear']
  })
  try {
    const filtered = listOfficialImageAssets('', {
      isPackUnlocked: (pack) => isOfficialPackUnlocked(pack, normalEnt)
    })
    const allThemeKeys = new Set([...filtered.backgrounds.map((item) => item.themeKey), ...filtered.stickers.map((item) => item.themeKey)])
    // 免费主题与已解锁主题素材应在列
    assert.ok(allThemeKeys.has('official-ink-jiangnan'))
    assert.ok(allThemeKeys.has('official-xmas-ginger-bear'))
    // 未解锁的需券主题素材必须被过滤
    assert.equal(allThemeKeys.has('official-forest-pond-pups'), false)
    assert.equal(allThemeKeys.has('official-cheese-peach-cp'), false)

    // 确认 HomeDressDock 与 overview 首页均接入过滤与点击兜底校验
    const dockSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeDressDock.vue'), 'utf8')
    const overviewSrc = fs.readFileSync(path.resolve('src/pages/overview/index.vue'), 'utf8')
    assert.match(dockSrc, /listOfficialImageAssets\(props\.activeOfficialKey,\s*\{\s*isPackUnlocked:/s)
    assert.match(overviewSrc, /const ownerPack = getOfficialThemePackByKey\(asset\.themeKey\)/)
  } finally {
    resetThemeEntitlementsState()
    resetOfficialThemeCatalogToDefaults()
  }
})

test('双键药丸背景图铺满容器不露白底且官方圆形挂件自动出血裁边', () => {
  assert.equal(shouldBleedPillFabImage('', 'sticker'), false)
  assert.equal(shouldBleedPillFabImage('https://image.higheq.top/cost-sharing/official-themes/ink-jiangnan/fab.png', 'sticker'), true)
  assert.equal(
    shouldBleedPillFabImage('https://image.higheq.top/cost-sharing/official-themes/ink-jiangnan/fab.png?x-oss-process=image/resize,m_lfit,w_680', 'circle'),
    true
  )
  assert.equal(shouldBleedPillFabImage('https://image.higheq.top/cost-sharing/official-themes/xmas-snow-cabin/fab_snow.gif?v=2', 'circle'), true)
  assert.equal(shouldBleedPillFabImage('https://image.higheq.top/cost-sharing/home-card-backgrounds/1/custom_pill.jpg', 'sticker'), true)
  assert.equal(shouldBleedPillFabImage('https://image.higheq.top/cost-sharing/home-card-backgrounds/1/custom_pill.jpg', 'circle'), false)

  const sheetSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeAddCardSheet.vue'), 'utf8')
  assert.match(sheetSrc, /\.fcc-preview\.pill\s*\{[^}]*background:\s*transparent;[^}]*border:\s*none;/s)
  assert.match(sheetSrc, /\.fcc-img\.pill\.is-sticker-bleed\s*\{[^}]*width:\s*130%;[^}]*height:\s*130%;/s)

  const overviewSrc = fs.readFileSync(path.resolve('src/pages/overview/index.vue'), 'utf8')
  assert.match(overviewSrc, /\.fab-pill\.has-bg\s*\{[^}]*background:\s*transparent;[^}]*border:\s*none;/s)
  assert.match(overviewSrc, /\.fab-pill-bg\.is-sticker-bleed\s*\{[^}]*width:\s*130%;[^}]*height:\s*130%;/s)
  assert.match(overviewSrc, /:webp="!isGifImageUrl\(resolvedFabImage\)"/)
})

test('悬浮贴纸钮消除四角阴影且首页快捷记账改为原地弹窗', () => {
  const overviewSrc = fs.readFileSync(path.resolve('src/pages/overview/index.vue'), 'utf8')
  const previewSrc = fs.readFileSync(path.resolve('src/components/ThemeHomePreview/ThemeHomePreview.vue'), 'utf8')
  const quickAiSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeQuickAiSheet.vue'), 'utf8')

  // 1. 不再对 <image> 使用会导致 iOS 方形裁剪四角阴影的 filter: drop-shadow
  assert.doesNotMatch(overviewSrc, /filter:\s*drop-shadow\(/)
  assert.doesNotMatch(previewSrc, /filter:\s*drop-shadow\(/)
  assert.match(overviewSrc, /\.fab-circle\.is-sticker::before\s*\{[^}]*radial-gradient\(/s)

  // 2. 首页快捷记账 4 入口（语音 / AI 一句话 / 手动明细 / 快捷模板）全部原地弹窗入账
  assert.match(overviewSrc, /<HomeQuickAiSheet/)
  assert.match(overviewSrc, /<LedgerManualSheet/)
  assert.match(overviewSrc, /<LedgerAiDraftSheet/)
  assert.match(overviewSrc, /<LedgerTemplateSheet/)
  assert.match(overviewSrc, /if \(action === ['"]voice['"] \|\| action === ['"]text['"]\)\s*\{[^}]*quickAiModalVisible\.value = true/s)
  assert.match(overviewSrc, /if \(action === ['"]manual['"]\)\s*\{[^}]*quickManualModalVisible\.value = true/s)
  assert.match(overviewSrc, /if \(action === ['"]template['"]\)\s*\{[^}]*quickTemplateModalVisible\.value = true/s)
  assert.match(quickAiSrc, /@touchstart\.prevent="onVoiceTouchStart"/)
  assert.match(quickAiSrc, /handleSubmitText/)
  // 3. 快捷记账弹窗与首页入口文案不出现 "AI" 或 "智能解析" 字样，与记账页原有「打字速记」文案一致
  assert.doesNotMatch(quickAiSrc, /AI/)
  assert.doesNotMatch(quickAiSrc, /智能解析/)
  assert.doesNotMatch(overviewSrc, /AI 一句话/)
  assert.doesNotMatch(overviewSrc, /文字智能拆账/)
})

test('切换布局自动保留并按新卡片尺寸比例智能适配背景图', () => {
  const prevCards = [
    createCardInstance('summary', {
      uid: 'old_sum',
      span: 'span-12',
      bgImage: 'https://image.higheq.top/cost-sharing/demo/sum.jpg',
      bgFit: 'cover',
      bgPosX: 80,
      bgPosY: 20,
      bgScale: 145,
      bgColor: '#FFF6CC'
    }),
    createCardInstance('category', {
      uid: 'old_food',
      span: 'span-6',
      cfg: { categoryKey: 'cat_food', categoryName: '餐饮', entryType: 'EXPENSE', period: 'month' },
      bgImage: 'https://image.higheq.top/cost-sharing/demo/food.jpg',
      bgFit: 'cover',
      bgPosX: 64,
      bgPosY: 36,
      bgScale: 120
    }),
    createCardInstance('poster', {
      uid: 'old_poster',
      span: 'span-6x2',
      bgImage: 'https://image.higheq.top/cost-sharing/demo/poster.jpg',
      bgFit: 'sticker',
      bgScale: 84,
      bgPosX: 88,
      bgPosY: 88
    })
  ]

  // 新布局：summary 变为 span-3（比例剧变）、餐饮变为 span-12x2（比例接近 span-6）、新增一张小卡承接剩余贴纸图
  const nextTemplate = [
    createCardInstance('summary', { uid: 'new_sum', span: 'span-3' }),
    createCardInstance('category', {
      uid: 'new_food',
      span: 'span-12x2',
      cfg: { categoryKey: 'cat_food', categoryName: '餐饮', entryType: 'EXPENSE', period: 'month' }
    }),
    createCardInstance('wallet', { uid: 'new_wal', span: 'span-3' })
  ]

  const adapted = applyLayoutPreservingVisuals(prevCards, nextTemplate)
  assert.equal(adapted.length, 3)

  // 1. summary 从横条变小方卡（比例变化大）：保留原背景图，自动居中归位缩放防裁偏
  assert.equal(adapted[0].bgImage, 'https://image.higheq.top/cost-sharing/demo/sum.jpg')
  assert.equal(adapted[0].bgPosX, 50)
  assert.equal(adapted[0].bgPosY, 50)
  assert.equal(adapted[0].bgScale, 100)
  assert.equal(adapted[0].bgColor, '#FFF6CC')

  // 2. 餐饮卡从 span-6 变 span-12x2（比例非常接近）：保留原图且保留用户精调焦点与缩放
  assert.equal(adapted[1].bgImage, 'https://image.higheq.top/cost-sharing/demo/food.jpg')
  assert.equal(adapted[1].bgPosX, 64)
  assert.equal(adapted[1].bgPosY, 36)
  assert.equal(adapted[1].bgScale, 120)

  // 3. 新布局没有 poster，旧 poster 的贴纸图按比例承接到剩余小卡且自动缩放至小卡安全上限 <= 62%
  assert.equal(adapted[2].bgImage, 'https://image.higheq.top/cost-sharing/demo/poster.jpg')
  assert.equal(adapted[2].bgFit, 'sticker')
  assert.ok(adapted[2].bgScale <= 62 && adapted[2].bgScale >= 36)
})

test('首页装扮重构：可视化格数选卡、三档可拖抽屉防遮挡、多层级钻取与WXS无卡顿色盘', () => {
  const dockSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeDressDock.vue'), 'utf8')
  const overviewSrc = fs.readFileSync(path.resolve('src/pages/overview/index.vue'), 'utf8')
  const pickerSrc = fs.readFileSync(path.resolve('src/components/ColorPickerSheet/ColorPickerSheet.vue'), 'utf8')
  const hsvSrc = fs.readFileSync(path.resolve('src/components/HsvColorPad/HsvColorPad.vue'), 'utf8')
  const wxsSrc = fs.readFileSync(path.resolve('src/components/HsvColorPad/hsvDrag.wxs'), 'utf8')
  const editorSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeCardEditorSheet.vue'), 'utf8')

  // 1. 可视化格数直接选，首页右下角按钮也不再轮切
  assert.match(dockSrc, /dk-span-grid/)
  assert.match(dockSrc, /\$emit\('set-span'/)
  assert.match(overviewSrc, /@tap\.stop="openCardSizePicker\(card\)"/)
  assert.doesNotMatch(overviewSrc, /@tap\.stop="cycleCardSpan\(card\)"/)

  // 2. 三档可拖抽屉 + 自动滚动露出被遮挡卡片 + 动态底部留白
  assert.match(dockSrc, /dk-grab-zone/)
  assert.match(dockSrc, /emit\("height-change"/)
  assert.match(overviewSrc, /scrollCardIntoViewAboveDock/)
  assert.match(overviewSrc, /dockHeightPx \+ 180/)

  // 3. 多层级渐进式结构 + 精简重复内容弹窗
  assert.match(dockSrc, /subPage === 'image-fine'/)
  assert.match(dockSrc, /subPage === 'color-custom'/)
  assert.match(pickerSrc, /v-if="inCustomPicker"/)
  assert.doesNotMatch(editorSrc, /格数与外观/)

  // 4. WXS 渲染层跟手色盘 + 轻量 liveCardOverride 防每帧重建 layout.cards
  assert.match(hsvSrc, /hsvDrag\.wxs/)
  assert.match(wxsSrc, /ownerInstance\.selectComponent\("\.hcp-sv-knob"\)/)
  assert.match(overviewSrc, /const liveCardOverride = ref\(null\)/)
  assert.match(overviewSrc, /applyLayoutPreservingVisuals/)
})

test('原地换卡片类型保留原位置、尺寸与背景图，并自动初始化目标类型配置', () => {
  const walletCard = createCardInstance('wallet', {
    uid: 'wal_keep_1',
    span: 'span-4',
    bgImage: 'https://image.higheq.top/cost-sharing/official-themes/cream-cloud-sheep/card_3.jpg',
    bgFit: 'cover',
    bgPosX: 42,
    bgPosY: 60,
    bgScale: 115,
    bgColor: '#FFF6CC',
    textColor: '#4A3628',
    slideStyles: { 'wallet:1': { bgImage: 'https://image.higheq.top/cost-sharing/old.jpg' } },
    cfg: { walletId: '1', walletIds: ['1'] }
  })

  // 1. 荷包卡原地换成「单分类收支卡」：保留 uid、span、背景图/焦点/缩放/配色，清空旧 slideStyles
  const asCat = convertCardType(walletCard, 'category', {
    categories: [
      { categoryKey: 'cat_food', categoryName: '餐饮', type: 'EXPENSE' },
      { categoryKey: 'salary', categoryName: '工资', type: 'INCOME' }
    ]
  })
  assert.equal(asCat.uid, 'wal_keep_1')
  assert.equal(asCat.type, 'category')
  assert.equal(asCat.span, 'span-4')
  assert.equal(asCat.bgImage, walletCard.bgImage)
  assert.equal(asCat.bgPosX, 42)
  assert.equal(asCat.bgPosY, 60)
  assert.equal(asCat.bgScale, 115)
  assert.equal(asCat.bgColor, '#FFF6CC')
  assert.equal(asCat.textColor, '#4A3628')
  assert.deepEqual(asCat.slideStyles, {})
  assert.equal(asCat.cfg.categoryKey, 'cat_food')

  // 2. 再换回「攒钱荷包卡」：自动绑定首个可用荷包且背景图仍保留
  const backWallet = convertCardType(asCat, 'wallet', {
    wallets: [{ id: 9, name: '旅游基金', archived: false }]
  })
  assert.equal(backWallet.type, 'wallet')
  assert.equal(backWallet.uid, 'wal_keep_1')
  assert.equal(backWallet.bgImage, walletCard.bgImage)
  assert.equal(backWallet.cfg.walletId, '9')
  assert.deepEqual(backWallet.cfg.walletIds, ['9'])

  // 3. 装扮抽屉具备 L1 卡片总览、9 种卡 1 秒快控与 L2 换卡片类型网格
  const dockSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeDressDock.vue'), 'utf8')
  const overviewSrc = fs.readFileSync(path.resolve('src/pages/overview/index.vue'), 'utf8')
  assert.match(dockSrc, /activeTab === 'overview'/)
  assert.match(dockSrc, /换类型 ⇄/)
  assert.match(dockSrc, /activeTab === 'type'/)
  assert.match(dockSrc, /dk-type-grid/)
  assert.match(dockSrc, /toggleQuickWallet/)
  assert.match(overviewSrc, /@change-card-type="handleChangeCardType"/)
  assert.match(overviewSrc, /@patch-card-cfg="handlePatchSelectedCardCfg"/)
})

test('卡片支持叠加多张独立贴纸（最多3张）：智能避让角位、样式计算、URL全链路采集、换类型/换布局保留与UI回归', () => {
  // 1. 最多 3 张裁剪与字段安全边界规范化
  const normalized = normalizeCardStickers([
    { id: 's1', url: 'https://image.higheq.top/cost-sharing/st1.png', x: -10, y: 14, scale: 120, radius: 999, opacity: 5 },
    { id: '', url: '   ' },
    { id: 's2', url: 'https://image.higheq.top/cost-sharing/st2.png', x: 12, y: 88, scale: 48, radius: 20, opacity: 95 },
    { id: 's3', url: 'https://image.higheq.top/cost-sharing/st3.png', x: 88, y: 88, scale: 40, radius: 0, opacity: 100 },
    { id: 's4_overflow', url: 'https://image.higheq.top/cost-sharing/st4.png', x: 88, y: 14 }
  ])
  assert.equal(normalized.length, MAX_CARD_STICKERS)
  assert.equal(normalized[0].x, 0)
  assert.equal(normalized[0].scale, 96)
  assert.equal(normalized[0].radius, 999)
  assert.equal(normalized[0].opacity, 15)
  assert.equal(normalized[1].id, 's2')
  assert.equal(normalized[2].id, 's3')

  // 2. 智能避让角位：第 1 张左上 -> 第 2 张左下 -> 第 3 张右下
  const a1 = pickNextStickerAnchor([])
  assert.deepEqual(a1, { x: 12, y: 14 })
  const a2 = pickNextStickerAnchor([{ x: a1.x, y: a1.y }])
  assert.deepEqual(a2, { x: 12, y: 88 })
  const a3 = pickNextStickerAnchor([
    { x: a1.x, y: a1.y },
    { x: a2.x, y: a2.y }
  ])
  assert.deepEqual(a3, { x: 88, y: 88 })

  // 3. 独立贴纸定位样式：正方形 rpx 盒 + 圆形判定
  const metaCircle = computeStickerItemStyle(
    { id: 's1', url: 'https://image.higheq.top/st1.png', x: 12, y: 14, scale: 50, radius: 999, opacity: 80 },
    'span-12'
  )
  assert.equal(metaCircle.isCircle, true)
  assert.equal(metaCircle.style.left, '12%')
  assert.equal(metaCircle.style.top, '14%')
  assert.equal(metaCircle.style.width, metaCircle.style.height)
  assert.equal(metaCircle.style.borderRadius, '9999rpx')
  assert.equal(metaCircle.style.opacity, '0.8')

  // 4. 铺满底图 + 2 张独立贴纸共存：URL 收集、主题检测、清空、换类型与换布局全部保留并适配
  const multiCard = normalizeCard(
    createCardInstance('wallet', {
      uid: 'wal_multi_st',
      span: 'span-12x2',
      bgImage: 'https://image.higheq.top/cost-sharing/bg.jpg',
      stickers: [
        { id: 'st_lt', url: 'https://image.higheq.top/cost-sharing/cat_lt.png', x: 12, y: 14, scale: 80, radius: 0, opacity: 100 },
        { id: 'st_lb', url: 'https://image.higheq.top/cost-sharing/dog_lb.png', x: 12, y: 88, scale: 76, radius: 20, opacity: 92 }
      ]
    })
  )
  const layoutObj = normalizeHomeLayout({ cards: [multiCard] })
  const urls = collectLayoutImageUrls(layoutObj)
  assert.ok(urls.includes('https://image.higheq.top/cost-sharing/bg.jpg'))
  assert.ok(urls.includes('https://image.higheq.top/cost-sharing/cat_lt.png'))
  assert.ok(urls.includes('https://image.higheq.top/cost-sharing/dog_lb.png'))
  assert.equal(hasHomeLayoutBackgroundImages({ cards: [{ uid: 'only_st', type: 'summary', span: 'span-12', stickers: multiCard.stickers }] }), true)

  // 换类型保留全部贴纸
  const converted = convertCardType(multiCard, 'summary')
  assert.equal(converted.stickers.length, 2)
  assert.equal(converted.stickers[0].url, 'https://image.higheq.top/cost-sharing/cat_lt.png')
  assert.equal(converted.stickers[1].y, 88)

  // 切换布局时从大卡变小卡（span-3），自动保留 2 张贴纸并钳制缩放上限 <= 62%
  const adapted = applyLayoutPreservingVisuals([multiCard], [createCardInstance('wallet', { uid: 'new_small_wal', span: 'span-3' })])
  assert.equal(adapted[0].stickers.length, 2)
  assert.ok(adapted[0].stickers.every((s) => s.scale <= 62 && s.scale >= 30))

  // 仅保存配色时剥离所有背景图与贴纸
  const stripped = stripHomeLayoutBackgrounds(layoutObj)
  assert.equal(stripped.cards[0].bgImage, '')
  assert.deepEqual(stripped.cards[0].stickers, [])
  assert.equal(hasHomeLayoutBackgroundImages(stripped), false)

  // 5. 多页子卡独立贴纸支持
  const multiSlideCard = createCardInstance('budget', { uid: 'bud_s', cfg: { budgetSlides: ['book:1', 'book:2'] } })
  const patchedSlide = patchCardSlideStyle(
    multiSlideCard,
    'book:2',
    { stickers: [{ id: 'st_s2', url: 'https://image.higheq.top/cost-sharing/s2.png', x: 12, y: 14 }] },
    2
  )
  assert.equal(resolveEffectiveSlideCard(patchedSlide, 'book:1').stickers.length, 0)
  assert.equal(resolveEffectiveSlideCard(patchedSlide, 'book:2').stickers.length, 1)

  // 6. 页面、装扮抽屉与预览组件多贴纸回归
  const dockSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeDressDock.vue'), 'utf8')
  const overviewSrc = fs.readFileSync(path.resolve('src/pages/overview/index.vue'), 'utf8')
  const previewSrc = fs.readFileSync(path.resolve('src/components/ThemeHomePreview/ThemeHomePreview.vue'), 'utf8')
  assert.match(dockSrc, /imageLayerTab === 'stickers'/)
  assert.match(dockSrc, /subPage === 'sticker-fine'/)
  assert.match(dockSrc, /\$emit\('pick-sticker'/)
  assert.match(dockSrc, /\$emit\('add-sticker-asset'/)
  assert.match(overviewSrc, /resolvedCardStickers/)
  assert.match(overviewSrc, /__sticker__::/)
  assert.match(overviewSrc, /handleRemoveCardSticker/)
  assert.match(previewSrc, /computeStickerItemStyle/)
})

test('统一装扮抽屉：防滚动穿透、WXS 60fps上下拖拽，以及加卡片/全局背景/排版全收口且常驻底部4Tab', () => {
  const dockSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeDressDock.vue'), 'utf8')
  const wxsSrc = fs.readFileSync(path.resolve('src/pages/overview/components/dockDrag.wxs'), 'utf8')
  const addSrc = fs.readFileSync(path.resolve('src/pages/overview/components/DockAddPanel.vue'), 'utf8')
  const bgSrc = fs.readFileSync(path.resolve('src/pages/overview/components/DockGlobalBgPanel.vue'), 'utf8')
  const layoutSrc = fs.readFileSync(path.resolve('src/pages/overview/components/DockLayoutPanel.vue'), 'utf8')
  const overviewSrc = fs.readFileSync(path.resolve('src/pages/overview/index.vue'), 'utf8')

  // 1. 抽屉根节点拦截 touchmove + 滚动区关闭橡皮筋回弹防穿透
  assert.match(dockSrc, /@touchmove\.stop\.prevent="noop"/)
  assert.match(dockSrc, /:bounces="false"/)
  assert.match(dockSrc, /overscroll-behavior:\s*contain/)

  // 2. WXS 渲染层 60fps 纯 GPU translate3d 拖拽：不自动关闭、最大高度受限于 min(最大高度, 内容高度)、零 Vue style 覆盖、含震动确认
  assert.match(dockSrc, /dockDrag\.wxs/)
  assert.match(dockSrc, /<view class="dk-sheet">/)
  assert.match(dockSrc, /class="dk-bar-fixed"/)
  assert.match(dockSrc, /dk-content-measure/)
  assert.match(dockSrc, /uni\.createSelectorQuery\(\)\.in\(instance\.proxy\)/)
  assert.match(dockSrc, /measureContentHeight/)
  assert.match(dockSrc, /onDockDragStart/)
  assert.match(dockSrc, /onDockSnapCommit/)
  assert.match(dockSrc, /DEFAULT_TAB_HEIGHT/)
  assert.match(wxsSrc, /selectComponent\("\.dk-sheet"\)/)
  assert.match(wxsSrc, /translate3d\(/)
  assert.match(wxsSrc, /callMethod\("onDockDragStart"\)/)
  assert.match(wxsSrc, /callMethod\("onDockSnapCommit"/)
  assert.match(wxsSrc, /Math\.min\(st\.baseFull,\s*st\.contentH\)/)
  assert.doesNotMatch(wxsSrc, /level:\s*"close"/)
  assert.doesNotMatch(wxsSrc, /\bBoolean\s*\(/)
  assert.doesNotMatch(wxsSrc, /\bDate\./)

  // 2a. 严格模拟微信 WXS 沙盒（无 Boolean/Date 全局对象），实际执行 onPropChange / 拖拽 / 吸附全链路
  const wxsModule = { exports: {} }
  const runWxs = new Function('module', 'exports', 'getDate', 'Boolean', 'Date', wxsSrc)
  let mockNow = 1000
  runWxs(wxsModule, wxsModule.exports, () => ({ getTime: () => mockNow }), undefined, undefined)
  const dockWxs = wxsModule.exports
  const sheetStyles = []
  const handleStyles = []
  const calls = []
  const owner = {
    selectComponent: (sel) => {
      if (sel === '.dk-sheet') return { setStyle: (s) => sheetStyles.push(s) }
      if (sel === '.dk-handle') return { setStyle: (s) => handleStyles.push(s) }
      return null
    },
    callMethod: (name, payload) => calls.push({ name, payload })
  }
  // 首次点卡片（内容高 168px）：弹出到精简高度而非最大高度，且 opacity=1 可见
  dockWxs.onPropChange('mini:1:800:168', 'mid:0:800:0', owner)
  assert.equal(sheetStyles.at(-1).opacity, '1')
  assert.equal(sheetStyles.at(-1).transform, 'translate3d(0, 328px, 0)')

  // 切换到高内容面板（600px）并向上拖动：触发震动回调、跟手移动且上限锁在 0px（baseFull=496）
  dockWxs.onPropChange('mid:1:800:600', 'mini:1:800:168', owner)
  assert.equal(sheetStyles.at(-1).transform, 'translate3d(0, 160px, 0)')
  dockWxs.onTouchStart({ touches: [{ clientY: 500 }] }, owner)
  mockNow += 40
  dockWxs.onTouchMove({ touches: [{ clientY: 300 }] }, owner)
  assert.equal(calls.some((c) => c.name === 'onDockDragStart'), true)
  assert.equal(sheetStyles.at(-1).transform, 'translate3d(0, 0px, 0)')
  mockNow += 60
  dockWxs.onTouchEnd({ changedTouches: [{ clientY: 300 }], instance: { getDataset: () => ({ grab: '1' }) } }, owner)
  assert.equal(calls.at(-1).name, 'onDockSnapCommit')
  assert.equal(calls.at(-1).payload.level, 'full')

  // 2b. 首页卡片拖拽排序具备节流、目标格防抖、GPU translate3d 浮层与上下边缘自动滚屏，撤销不触发乱滚，精修滑块不踢出子页
  assert.match(overviewSrc, /DRAG_MOVE_THROTTLE_MS/)
  assert.match(overviewSrc, /DRAG_TARGET_DEBOUNCE_MS/)
  assert.match(overviewSrc, /updateDragEdgeAutoScroll/)
  assert.match(overviewSrc, /suppressAutoScrollUntil/)
  assert.match(overviewSrc, /translate3d\(\$\{dragGhostX\}px,\s*\$\{dragGhostY\}px,\s*0\)/)
  assert.match(dockSrc, /\(\)\s*=>\s*`\$\{props\.visible \? 1 : 0\}:\$\{props\.selectedCard \? 1 : 0\}`/)

  // 3. 加卡片/钮、全局背景、排版全部收口在同一个抽屉内，不再弹独立二级弹窗，底部 4 Tab 常驻
  assert.match(dockSrc, /<DockAddPanel/)
  assert.match(dockSrc, /<DockGlobalBgPanel/)
  assert.match(dockSrc, /<DockLayoutPanel/)
  assert.match(dockSrc, /toggleTab\('bg'\)/)
  assert.match(dockSrc, /toggleTab\('add'\)/)
  assert.match(dockSrc, /openLayoutTypoTab/)
  assert.doesNotMatch(dockSrc, /open-bg-picker/)
  assert.doesNotMatch(dockSrc, /open-add-sheet/)
  assert.doesNotMatch(dockSrc, /open-content-editor/)

  // 4. 全局背景与排版面板均无底部“应用/取消/保存”栏，统一顶部「完成」保存
  assert.doesNotMatch(bgSrc, /应用全局背景色/)
  assert.doesNotMatch(layoutSrc, /保存配置/)
  assert.match(addSrc, /悬浮记账钮/)
  assert.match(overviewSrc, /handleCommitInlineCustomTheme/)

  // 5. 抽屉滚动区不绑定 :scroll-top（避免点击按钮重绘跳回顶部），仅在切 Tab/子页/换卡时通过 ScrollViewContext 滚顶
  assert.doesNotMatch(dockSrc, /:scroll-top="panelScrollTop"/)
  assert.match(dockSrc, /resetPanelScrollToTop/)
  assert.match(dockSrc, /node\.scrollTo\(\{\s*top:\s*0,\s*animated:\s*false\s*\}\)/)

  // 6. 文字背景底板「柔光毛玻璃」使用合法 key "card" 且低透明度清透（底色透明度与 blur 同步缩放，可调至 0%）
  assert.match(layoutSrc, /\{\s*key:\s*"card",\s*label:\s*"柔光毛玻璃"\s*\}/)
  assert.equal(normalizeCard(createCardInstance('summary', { textBgMode: 'card', textBgOpacity: 10 })).textBgOpacity, 10)
  assert.equal(normalizeCard(createCardInstance('summary', { textBgMode: 'frosted' })).textBgMode, 'card')
  const frostedLow = computeTextBackdropStyle({ type: 'summary', textBgMode: 'card', textBgColor: '#FFFFFF', textBgOpacity: 10 })
  assert.equal(frostedLow.background, 'rgba(255, 255, 255, 0.05)')
  assert.equal(frostedLow.backdropFilter, 'blur(0.6px)')
  const frostedZero = computeTextBackdropStyle({ type: 'summary', textBgMode: 'card', textBgColor: '#FFFFFF', textBgOpacity: 0 })
  assert.equal(frostedZero.background, 'rgba(255, 255, 255, 0)')
  assert.equal(frostedZero.backdropFilter, 'none')
  const frostedMid = computeTextBackdropStyle({ type: 'summary', textBgMode: 'card', textBgColor: '#FFFFFF', textBgOpacity: 50 })
  assert.equal(frostedMid.borderRadius, '20rpx')
  assert.equal(frostedMid.background, 'rgba(255, 255, 255, 0.26)')
  assert.equal(frostedMid.backdropFilter, 'blur(3px)')

  // 7. 进入全局装扮默认打开首个「风格主题」Tab，且底栏提供全局↔单卡模式指示与「切回全局装扮」显式按钮
  assert.match(dockSrc, /activeTab\.value\s*=\s*"official"/)
  assert.match(dockSrc, /class="dk-mode-bar"/)
  assert.match(dockSrc, /轻点上方任意卡片可单独编辑/)
  assert.match(dockSrc, /切回全局装扮/)
  assert.match(dockSrc, /emit\("exit-card-mode"\)/)
  assert.match(overviewSrc, /@exit-card-mode="handleExitCardMode"/)
  assert.match(dockSrc, /\.dk-btn\.active\s*\{[\s\S]*background:\s*var\(--theme-accent/)
  assert.match(dockSrc, /\.dk-btn\.active \.dk-btn-txt\s*\{[\s\S]*color:\s*var\(--theme-accent-text/)
  // 8. 单卡底栏含「总览」首 Tab 并与全局底栏统一 92rpx 高度，多页卡使用抽屉内分段式子页切换条
  assert.match(dockSrc, /class="dk-bar cols-5"/)
  assert.match(dockSrc, /toggleTab\('overview'\)/)
  assert.match(dockSrc, /\.dk-btn\s*\{[\s\S]*height:\s*92rpx;/)
  assert.match(dockSrc, /class="dk-slide-bar"/)
  assert.match(dockSrc, /stepSlide\(-1\)/)

  // 9. 全 9 类卡片字号档位（sm/lg/xl）与预算/数据卡九宫格文字位置均置于样式表末尾且完整生效，预算圆环偏高态跟随主题色
  assert.match(overviewSrc, /`ta-\$\{effCardForSlide\(card, sl\)\.textAlign/)
  assert.match(overviewSrc, /`tv-\$\{effCardForSlide\(card, sl\)\.textVAlign/)
  assert.match(overviewSrc, /\.card-carousel-slide\.ta-right \.bud-main\s*\{[\s\S]*flex-direction:\s*row-reverse;/)
  assert.match(overviewSrc, /\.card-carousel-slide\.fs-lg \.bud-stat-num/)
  assert.match(overviewSrc, /\.card-carousel-slide\.fs-lg \.period-inc/)
  assert.match(overviewSrc, /\.card-carousel-slide\.fs-lg \.cd-hero-num/)
  assert.match(overviewSrc, /\.card-carousel-slide\.fs-lg \.wal-box\.compact \.wal-amt/)
  assert.match(overviewSrc, /\.card-carousel-slide\.fs-lg \.calc-amt/)
  assert.match(overviewSrc, /\.card-carousel-slide\.fs-lg \.rec-name/)
  assert.match(overviewSrc, /\.card-carousel-slide\.fs-sm \.cat-amt\s*\{[\s\S]*font-size:\s*20rpx;/)
  assert.doesNotMatch(overviewSrc, /card\?\.type !== 'budget'/)
  assert.match(layoutSrc, /当前预算卡含日均消费内容较满/)
  // 10. 编辑态长按卡片不再进入拖拽，仅左上角拖拽手柄可触发 startDragAt
  assert.doesNotMatch(overviewSrc, /const onCardLongPress[\s\S]{0,600}startDragAt/)
})

test('共享账本支持按成员筛选周期收支、收支核心与单分类卡片，且单分类支持日/周/月/年/总并平铺展示', () => {
  const ov = normalizeOverviewResponse({
    bookId: 2,
    bookName: '温暖小窝',
    personal: false,
    memberCount: 2,
    year: 2026,
    month: 12,
    monthSummary: { expense: 4458.88, income: 4.99, balance: -4453.89, entryCount: 20, avgDailyExpense: 193.86 },
    yearSummary: { expense: 10000, income: 500, balance: -9500, entryCount: 80, avgDailyExpense: 27.4 },
    weekSummary: { expense: 320, income: 0, balance: -320, entryCount: 6, avgDailyExpense: 106.67 },
    daySummary: { expense: 45, income: 0, balance: -45, entryCount: 2, avgDailyExpense: 45 },
    categoryAmounts: [
      {
        categoryKey: 'cat_food',
        categoryName: '餐饮美食',
        parentKey: 'cat_food',
        type: 'EXPENSE',
        dayAmount: 35,
        weekAmount: 180,
        monthAmount: 2384.36,
        yearAmount: 5000,
        totalAmount: 6000
      }
    ],
    memberBreakdowns: [
      {
        accountId: 1,
        displayName: '李子',
        currentUser: true,
        monthSummary: { expense: 2000, income: 4.99, balance: -1995.01, entryCount: 10, avgDailyExpense: 86.96 },
        yearSummary: { expense: 5000, income: 500, balance: -4500, entryCount: 40, avgDailyExpense: 13.7 },
        weekSummary: { expense: 120, income: 0, balance: -120, entryCount: 3, avgDailyExpense: 40 },
        daySummary: { expense: 15, income: 0, balance: -15, entryCount: 1, avgDailyExpense: 15 },
        categoryAmounts: [
          {
            categoryKey: 'cat_food',
            categoryName: '餐饮美食',
            parentKey: 'cat_food',
            type: 'EXPENSE',
            dayAmount: 15,
            weekAmount: 80,
            monthAmount: 1000,
            yearAmount: 2200,
            totalAmount: 2600
          }
        ]
      },
      {
        accountId: 7,
        displayName: '鸽子',
        currentUser: false,
        monthSummary: { expense: 2458.88, income: 0, balance: -2458.88, entryCount: 10, avgDailyExpense: 106.91 },
        yearSummary: { expense: 5000, income: 0, balance: -5000, entryCount: 40, avgDailyExpense: 13.7 },
        weekSummary: { expense: 200, income: 0, balance: -200, entryCount: 3, avgDailyExpense: 66.67 },
        daySummary: { expense: 30, income: 0, balance: -30, entryCount: 1, avgDailyExpense: 30 },
        categoryAmounts: [
          {
            categoryKey: 'cat_food',
            categoryName: '餐饮美食',
            parentKey: 'cat_food',
            type: 'EXPENSE',
            dayAmount: 20,
            weekAmount: 100,
            monthAmount: 1384.36,
            yearAmount: 2800,
            totalAmount: 3400
          }
        ]
      }
    ]
  })

  // 1. 成员解析：全部 / 我 / 指定同伴 / 不存在成员回退整本
  assert.equal(resolveOverviewMemberScope(ov, '').scoped, false)
  const mineScope = resolveOverviewMemberScope(ov, 'mine')
  assert.equal(mineScope.scoped, true)
  assert.equal(mineScope.shortName, '我')
  assert.equal(mineScope.source.dayExpense, 15)
  assert.equal(mineScope.source.categories[0].dayAmount, 15)

  const partnerScope = resolveOverviewMemberScope(ov, '7')
  assert.equal(partnerScope.scoped, true)
  assert.equal(partnerScope.shortName, '鸽子')
  assert.equal(partnerScope.source.monthExpense, 2458.88)
  assert.equal(partnerScope.source.categories[0].weekAmount, 100)

  assert.equal(resolveOverviewMemberScope(ov, '999').scoped, false)

  // 2. 周期收支卡绑定同伴后按同伴汇总
  const periodSlides = buildCardSlides({ type: 'period', cfg: { periods: ['day', 'month'], memberId: '7' } }, ov)
  assert.equal(periodSlides[0].expense, 30)
  assert.equal(periodSlides[0].memberName, '鸽子')
  assert.equal(periodSlides[1].expense, 2458.88)

  // 3. 收支核心卡绑定「我」后按当前用户汇总并带后缀
  const summarySlides = buildCardSlides({ type: 'summary', cfg: { summarySlides: ['current', 'period:day'], memberId: 'mine' } }, ov)
  assert.equal(summarySlides[0].expense, 2000)
  assert.equal(summarySlides[0].kickerPrefix, '12月 · 我')
  assert.equal(summarySlides[1].expense, 15)
  assert.equal(summarySlides[1].kickerPrefix, '今日 · 我')

  // 4. UI 校验：单分类含日/周维度且平铺展示，排版抽屉与编辑弹窗均支持统计成员
  const dockSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeDressDock.vue'), 'utf8')
  const layoutSrc = fs.readFileSync(path.resolve('src/pages/overview/components/DockLayoutPanel.vue'), 'utf8')
  const editorSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeCardEditorSheet.vue'), 'utf8')
  assert.match(dockSrc, /\{ key: "day", label: "日" \}/)
  assert.match(dockSrc, /\{ key: "week", label: "周" \}/)
  assert.match(dockSrc, /class="dk-quick-wrap"/)
  assert.match(layoutSrc, /\{ key: "day", label: "今日" \}/)
  assert.match(layoutSrc, /统计成员（共享账本）/)
  assert.match(editorSrc, /\{ key: "day", label: "今日 \(日\)" \}/)
  assert.match(editorSrc, /统计成员（共享账本）/)
})

test('首页装扮交互细节修复：贴纸新增按钮高度、拖拽锁滚动、窄荷包卡名称换行、邀新文案', () => {
  const dockSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeDressDock.vue'), 'utf8')
  const overviewSrc = fs.readFileSync(path.resolve('src/pages/overview/index.vue'), 'utf8')
  const themeSrc = fs.readFileSync(path.resolve('src/subpackages/manage/theme/index.vue'), 'utf8')
  const pagesJson = JSON.parse(fs.readFileSync(path.resolve('src/pages.json'), 'utf8'))

  // 1. 添加相册贴纸按钮在纵向 flex 容器内不可被 flex: 1 压扁
  assert.match(dockSrc, /class="dk-action-pill primary full"/)
  assert.match(dockSrc, /\.dk-action-pill\.full\s*\{[\s\S]*flex:\s*none;[\s\S]*min-height:\s*84rpx;/)

  // 2. 首页使用 disableScroll + 受控 scroll-view + 全屏拖拽捕获层 + ScrollViewContext 靠边自动滚屏
  const ovPageCfg = pagesJson.pages.find((p) => p.path === 'pages/overview/index')
  assert.equal(ovPageCfg?.style?.disableScroll, true)
  assert.match(overviewSrc, /:scroll-y="dragIndex !== -1 \? true : !isDragHandleTouching"/)
  assert.match(overviewSrc, /class="drag-capture-layer"/)
  assert.match(overviewSrc, /scrollOverviewToTopDirect/)
  assert.match(overviewSrc, /isDragHandleTouching\.value\s*=\s*true/)

  // 3. 1/4 窄荷包卡选中单个荷包时名称与「+存」分两行，避免名称只显示两字
  assert.match(overviewSrc, /:class="\{\s*'has-quick':\s*!editMode && Boolean\(walletCardInfo\(card, sl\)\.walletId\)\s*\}"/)
  assert.match(overviewSrc, /\.wal-box\.compact \.wal-top\.has-quick\s*\{[\s\S]*flex-direction:\s*column;/)

  // 4. 邀新主题位置文案统一：不再出现「多 1 套 / 多1套」
  assert.doesNotMatch(themeSrc, /多\s*1\s*套/)
  assert.doesNotMatch(overviewSrc, /多\s*1\s*套/)
  assert.match(themeSrc, /对方首登你得 1 券 \+ 1 套我的主题位置/)
  assert.match(themeSrc, /邀新好友每次加\s*(?:1|一)\s*套我的主题位置/)
})

test('首页心愿单进度卡：支持默认半透明灰蒙层、自动/指定多心愿滑动与空态兜底', () => {
  const card = createCardInstance('wish')
  assert.equal(card.type, 'wish')
  assert.equal(card.span, 'span-12')
  assert.equal(card.cfg.maskStyle, 'gray')
  assert.equal(card.cfg.showAmount, true)

  // 无心愿时返回空态引导页
  const emptySlides = buildCardSlides(card, { wishes: [] })
  assert.equal(emptySlides.length, 1)
  assert.equal(emptySlides[0].empty, true)

  const wishes = [
    { id: 101, walletId: 1, walletName: '旅行荷包', title: '云南旅行', savedAmount: 1800, targetAmount: 5000, progressPercent: 36, achieved: false, background: 'https://img.example/yn.jpg' },
    { id: 102, walletId: 1, walletName: '旅行荷包', title: '微单相机', savedAmount: 6000, targetAmount: 6000, progressPercent: 100, achieved: true },
    { id: 103, walletId: 2, walletName: '装备荷包', title: '公路车', savedAmount: 1200, targetAmount: 4000, progressPercent: 30, achieved: false },
  ]

  // 自动模式优先展示进行中心愿
  const autoSlides = buildCardSlides(card, { wishes })
  assert.deepEqual(autoSlides.map((s) => s.id), [101, 103])
  assert.equal(autoSlides[0].progressPercent, 36)
  assert.equal(autoSlides[0].background, 'https://img.example/yn.jpg')

  // 指定多个心愿支持按顺序多页滑动
  const pickedCard = createCardInstance('wish', { cfg: { wishIds: ['102', '101'], maskStyle: 'frost' } })
  const pickedSlides = buildCardSlides(pickedCard, { wishes })
  assert.deepEqual(pickedSlides.map((s) => s.id), [102, 101])
  assert.equal(pickedSlides[0].achieved, true)
  assert.equal(pickedSlides[0].progressPercent, 100)

  // 遮挡样式规范化
  assert.equal(normalizeWishMaskStyle('gray'), 'gray')
  assert.equal(normalizeWishMaskStyle('frost'), 'frost')
  assert.equal(normalizeWishMaskStyle('invalid', 'frost'), 'frost')
  assert.equal(normalizeWishMaskStyle('invalid', 'gray'), 'gray')

  // 荷包心愿单与首页心愿单均包含半透明灰蒙层（无 blur，清晰透底图）
  const wishesSrc = fs.readFileSync(path.resolve('src/subpackages/manage/wallet/wishes.vue'), 'utf8')
  const detailSrc = fs.readFileSync(path.resolve('src/subpackages/manage/wallet/detail.vue'), 'utf8')
  const overviewSrc = fs.readFileSync(path.resolve('src/pages/overview/index.vue'), 'utf8')
  assert.match(wishesSrc, /\.wish-frost-veil\.is-gray\s*\{[\s\S]*backdrop-filter:\s*none;/)
  assert.match(detailSrc, /\.wish-frost-veil\.is-gray\s*\{[\s\S]*backdrop-filter:\s*none;/)
  assert.match(overviewSrc, /\.hwish-veil\.is-gray\s*\{[\s\S]*backdrop-filter:\s*none;/)

  // 首页心愿单支持自定义字体颜色、九宫格文字位置、上下吸附恢复、半宽防截断与字号缩放
  assert.match(overviewSrc, /\.card-carousel-slide\.has-custom-text \.hwish-title/)
  assert.match(overviewSrc, /\.card-carousel-slide\.tv-default \.card-text-box/)
  assert.match(overviewSrc, /\.card-carousel-slide\.tv-top \.hwish-box/)
  assert.match(overviewSrc, /\.card-carousel-slide\.ta-center \.hwish-top/)
  assert.match(overviewSrc, /\.hwish-box\.half \.hwish-money[\s\S]*flex-direction:\s*column;/)
  assert.match(overviewSrc, /\.card-carousel-slide\.fs-xl \.hwish-title/)
  const layoutPanelSrc = fs.readFileSync(path.resolve('src/pages/overview/components/DockLayoutPanel.vue'), 'utf8')
  assert.match(layoutPanelSrc, /上下·左/)
})

test('埋点 page_view 单次会话内每页最多记录一次，切新会话后重置', async () => {
  const prevSend = api.analytics.sendEvents
  const postedBatches = []
  api.analytics.sendEvents = async (events) => {
    postedBatches.push(events)
  }
  try {
    _resetAnalyticsForTest()
    trackAppOpen(1001)
    trackEvent('page_view', { page: 'overview' })
    trackEvent('page_view', { page: 'overview' })
    trackEvent('page_view', { page: 'ledger' })
    trackEvent('page_view', { page: 'ledger' })
    trackEvent('page_view', { page: 'overview' })
    trackEvent('theme_applied', { page: 'overview', props: { source: 'official' } })
    await flushAnalytics()

    // 触发新会话并验证同一页可重新记一次
    trackAppOpen(1001)
    trackEvent('page_view', { page: 'overview' })
    trackEvent('page_view', { page: 'overview' })
    await flushAnalytics()

    const allEvents = postedBatches.flat()
    const pvOverview = allEvents.filter((e) => e.eventName === 'page_view' && e.page === 'overview')
    const pvLedger = allEvents.filter((e) => e.eventName === 'page_view' && e.page === 'ledger')
    const themeApplied = allEvents.filter((e) => e.eventName === 'theme_applied')
    // 两个会话各记一次 overview，第一会话记一次 ledger，另含 1 条 theme_applied
    assert.equal(pvOverview.length, 2)
    assert.equal(pvLedger.length, 1)
    assert.equal(themeApplied.length, 1)
  } finally {
    _resetAnalyticsForTest()
    api.analytics.sendEvents = prevSend
  }
})

test('首页账本切换复用 LedgerBookSheet（含封面解析），心愿单无荷包时展示创建荷包引导并支持返回刷新', () => {
  const overviewSrc = fs.readFileSync(path.resolve('src/pages/overview/index.vue'), 'utf8')
  const wishesSrc = fs.readFileSync(path.resolve('src/subpackages/manage/wallet/wishes.vue'), 'utf8')

  assert.match(overviewSrc, /import LedgerBookSheet from '\.\.\/ledger\/components\/LedgerBookSheet\.vue'/)
  assert.match(overviewSrc, /@tap="openBookPicker\(false\)"/)
  assert.match(overviewSrc, /bookModalCreateMode\.value = startCreate === true/)
  assert.match(overviewSrc, /<LedgerBookSheet[\s\S]*@cover="openBookCoverActions"/)
  assert.match(overviewSrc, /resolveCloudImageUrl\(storedBackground,\s*\{\s*slot:\s*'book-cover'\s*\}\)/)

  assert.match(wishesSrc, /const goCreateWallet = \(\) =>/)
  assert.match(wishesSrc, /\/subpackages\/manage\/wallet\/detail\?mode=create/)
  assert.match(wishesSrc, /先创建一个攒钱荷包吧/)
  assert.match(wishesSrc, /创建攒钱荷包/)
  assert.match(wishesSrc, /在荷包内许下心愿/)
  assert.match(wishesSrc, /onShow\(\(\) => \{[\s\S]*if \(hasLoadedOnce\)[\s\S]*loadWishes\(\)/)
})

test('周期收支卡支持自由选择显示「收支都看 / 仅看支出 / 仅看收入」，标题自动适配且三个装扮面板一致接入', () => {
  const ov = {
    dayIncome: 120,
    dayExpense: 45,
    weekIncome: 500,
    weekExpense: 260,
    monthIncome: 8800,
    monthExpense: 3200,
    yearIncome: 96000,
    yearExpense: 42000,
  }

  // 1. 默认（收支都看）保持向后兼容
  const defaultCard = createCardInstance('period', { cfg: { periods: ['month', 'year'] } })
  assert.equal(defaultCard.cfg.displayMode, 'both')
  const bothSlides = buildCardSlides(defaultCard, ov)
  assert.equal(bothSlides[0].label, '本月')
  assert.equal(bothSlides[0].displayMode, 'both')
  assert.equal(bothSlides[0].showIncome, true)
  assert.equal(bothSlides[0].showExpense, true)
  assert.equal(bothSlides[0].income, 8800)
  assert.equal(bothSlides[0].expense, 3200)

  // 2. 仅看支出
  const expCard = createCardInstance('period', { cfg: { periods: ['day', 'month'], displayMode: 'expense' } })
  const expSlides = buildCardSlides(expCard, ov)
  assert.equal(expSlides[0].label, '今日支出')
  assert.equal(expSlides[0].displayMode, 'expense')
  assert.equal(expSlides[0].showIncome, false)
  assert.equal(expSlides[0].showExpense, true)
  assert.equal(expSlides[1].label, '本月支出')

  // 3. 仅看收入
  const incCard = createCardInstance('period', { cfg: { periods: ['year'], displayMode: 'income' } })
  const incSlides = buildCardSlides(incCard, ov)
  assert.equal(incSlides[0].label, '本年收入')
  assert.equal(incSlides[0].displayMode, 'income')
  assert.equal(incSlides[0].showIncome, true)
  assert.equal(incSlides[0].showExpense, false)

  // 4. 非法值自动回退 both
  const fallbackSlides = buildCardSlides({ type: 'period', cfg: { periods: ['week'], displayMode: 'invalid' } }, ov)
  assert.equal(fallbackSlides[0].displayMode, 'both')
  assert.equal(fallbackSlides[0].label, '本周')

  // 5. 首页渲染与三个配置面板均完整接入
  const overviewSrc = fs.readFileSync(path.resolve('src/pages/overview/index.vue'), 'utf8')
  const dockSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeDressDock.vue'), 'utf8')
  const layoutSrc = fs.readFileSync(path.resolve('src/pages/overview/components/DockLayoutPanel.vue'), 'utf8')
  const editorSrc = fs.readFileSync(path.resolve('src/pages/overview/components/HomeCardEditorSheet.vue'), 'utf8')
  assert.match(overviewSrc, /periodDisplayMode\(card, sl\)/)
  assert.match(overviewSrc, /\.period-inc\.solo/)
  assert.match(dockSrc, /activeQuickPeriodDisplayMode/)
  assert.match(dockSrc, /仅看支出/)
  assert.match(dockSrc, /仅看收入/)
  assert.match(layoutSrc, /activePeriodDisplayMode/)
  assert.match(editorSrc, /activeDraftPeriodDisplayMode/)
})
