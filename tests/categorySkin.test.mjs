import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'

import {
  buildThemeLibraryItems,
  CATEGORY_LIBRARY_SECTIONS,
  DEFAULT_CATEGORY_LIBRARY_ITEMS,
  DEFAULT_CATEGORY_LIBRARY_MAP,
  defaultLibraryIconUrl,
  extractDefaultLibraryIconId,
  isDefaultLibraryIconUrl,
  resolveDefaultLibraryIconId,
  searchDefaultLibraryIcons
} from '../src/utils/categoryIconLibrary.js'
import {
  buildCategorySkinForBuiltInTheme,
  buildCategorySkinForCustomTheme,
  buildCategorySkinForOfficialPack,
  CATEGORY_SKIN_PRESETS,
  normalizeCategorySkin,
  resolveCategorySkinVisual
} from '../src/utils/categorySkin.js'
import { getCategoryVisual } from '../src/utils/icons.js'

test('默认彩绘类目图片库完整覆盖 144 枚图标、全部左侧分组、关键词搜索与旧版矢量图标兼容映射', () => {
  assert.equal(DEFAULT_CATEGORY_LIBRARY_ITEMS.length, 144)
  assert.ok(CATEGORY_LIBRARY_SECTIONS.length >= 16)

  // 所有分组引用的 ID 均存在于 144 枚字典中
  for (const sec of CATEGORY_LIBRARY_SECTIONS) {
    assert.ok(sec.ids.length > 0, `分组 ${sec.key} 不能为空`)
    for (const id of sec.ids) {
      assert.ok(DEFAULT_CATEGORY_LIBRARY_MAP[id], `分组 ${sec.key} 引用了不存在的图标 ID: ${id}`)
    }
  }

  // URL 识别与反解
  const breakfastUrl = defaultLibraryIconUrl('breakfast')
  assert.equal(isDefaultLibraryIconUrl(breakfastUrl), true)
  assert.equal(extractDefaultLibraryIconId(breakfastUrl), 'breakfast')
  assert.equal(isDefaultLibraryIconUrl('https://image.higheq.top/cost-sharing/category-icons/custom.jpg'), false)

  // 关键词搜索命中
  const searchFood = searchDefaultLibraryIcons('早餐')
  assert.ok(searchFood.some((i) => i.id === 'breakfast'))
  const searchPet = searchDefaultLibraryIcons('猫')
  assert.ok(searchPet.some((i) => i.id === 'pet') && searchPet.some((i) => i.id === 'pet_food'))

  // 旧版自定义分类矢量 iconName 自动平滑映射到对应默认彩绘图标
  assert.equal(resolveDefaultLibraryIconId({ key: 'custom_abc', iconName: 'paw-print' }), 'pet')
  assert.equal(resolveDefaultLibraryIconId({ key: 'custom_xyz', iconName: 'utensils' }), 'dining')
  assert.equal(resolveDefaultLibraryIconId({ key: 'unknown_inc', type: 'INCOME' }), 'cat_other_income')
})

test('类目图片解析引擎：个人单类目 DIY > 外部相册图 > 当前主题个性图标库 > 默认彩绘类目图片库（彻底去矢量）', () => {
  const themeSkin = normalizeCategorySkin({
    skinKey: 'official-skin-sponge',
    name: '海星方方·图标库',
    renderMode: 'image',
    subMode: 'sticker',
    groupIcons: {
      cat_food: 'https://image.higheq.top/cost-sharing/official-themes/undersea-buddy-cp/cat-icons/cat_food.png'
    },
    itemIcons: {
      drink: 'https://image.higheq.top/cost-sharing/official-themes/undersea-buddy-cp/cat-icons/drink.png'
    },
    customIcons: {
      dining: 'https://image.higheq.top/cost-sharing/category-icons/my-ramen.png'
    }
  })

  // 1. 用户个人单类目 DIY 最高优先
  const v1 = resolveCategorySkinVisual({ key: 'dining', parentKey: 'cat_food' }, themeSkin, { isDark: false, accentSolid: '#FF6B9D' })
  assert.equal(v1.mode, 'image')
  assert.equal(v1.source, 'personal-diy')
  assert.match(v1.imageUrl, /my-ramen\.png/)

  // 2. 外部相册自定义图片直接展示且保持 aspectFill
  const vAlbum = resolveCategorySkinVisual(
    { key: 'custom_coffee', parentKey: 'cat_food', iconUrl: 'https://image.higheq.top/cost-sharing/category-icons/my-photo.jpg' },
    themeSkin,
    { isDark: false, accentSolid: '#FF6B9D' }
  )
  assert.equal(vAlbum.mode, 'image')
  assert.equal(vAlbum.source, 'category-custom-image')
  assert.equal(vAlbum.fit, 'aspectFill')
  assert.match(vAlbum.imageUrl, /my-photo\.jpg/)

  // 3. 当前主题专属个性图片库精确命中
  const v2 = resolveCategorySkinVisual({ key: 'drink', parentKey: 'cat_food' }, themeSkin, { isDark: false, accentSolid: '#FF6B9D' })
  assert.equal(v2.mode, 'image')
  assert.equal(v2.source, 'theme-library')
  assert.match(v2.imageUrl, /drink\.png/)

  // 4. 用户显式选了非主题默认彩绘图标（iconUrl 为默认库图）时，必须尊重用户选择，不再被当前主题强行覆盖
  const vExplicitDefault = resolveCategorySkinVisual(
    { key: 'snack', parentKey: 'cat_food', iconName: 'snack', iconUrl: defaultLibraryIconUrl('snack') },
    normalizeCategorySkin({
      ...themeSkin,
      itemIcons: { ...themeSkin.itemIcons, snack: 'https://image.higheq.top/cost-sharing/official-themes/undersea-buddy-cp/cat-icons/sub_snack.png' }
    }),
    { isDark: false, accentSolid: '#FF6B9D' }
  )
  assert.equal(vExplicitDefault.mode, 'image')
  assert.equal(vExplicitDefault.source, 'default-library-selected')
  assert.match(vExplicitDefault.imageUrl, /category-library\/default\/snack\.png/)

  // 4b. 用户自建类目未固定 iconUrl（仅设语义 iconName），当前主题有同款图标时自动适配当前主题个性图标
  const vThemeMatch = resolveCategorySkinVisual(
    { key: 'custom_boba', parentKey: 'cat_food', iconName: 'drink', iconUrl: '' },
    themeSkin,
    { isDark: false, accentSolid: '#FF6B9D' }
  )
  assert.equal(vThemeMatch.mode, 'image')
  assert.equal(vThemeMatch.source, 'theme-library')
  assert.match(vThemeMatch.imageUrl, /undersea-buddy-cp\/cat-icons\/drink\.png/)

  // 5. 当前主题未覆盖的二级分类，自动平滑回退至默认彩绘类目图片库（不再退回黑白矢量）
  const vFallback = resolveCategorySkinVisual(
    { key: 'lipstick', parentKey: 'cat_beauty' },
    themeSkin,
    { isDark: true, accentSolid: '#38BDF8' }
  )
  assert.equal(vFallback.mode, 'image')
  assert.equal(vFallback.source, 'default-library')
  assert.match(vFallback.imageUrl, /category-library\/default\/lipstick\.png/)

  // 6. 提取主题专属图标库供类目选择器展示，且自动折叠重复大类/同名图标
  const themeLibItems = buildThemeLibraryItems(themeSkin, '海星方方')
  assert.equal(themeLibItems.length, 2)
  assert.ok(themeLibItems.every((i) => i.isThemeIcon))

  const dedupedThemeItems = buildThemeLibraryItems({
    name: '海绵清风物语',
    groupIcons: {
      cat_food: 'https://image.higheq.top/t/cat_food.png',
      cat_travel: 'https://image.higheq.top/t/cat_travel.png',
      cat_other_expense: 'https://image.higheq.top/t/cat_other_expense.png',
      cat_social_income: 'https://image.higheq.top/t/cat_social_income.png'
    },
    itemIcons: {
      dining: 'https://image.higheq.top/t/sub_dining.png',
      other_expense: 'https://image.higheq.top/t/sub_other_expense.png',
      red_packet_out: 'https://image.higheq.top/t/sub_red_packet_out.png',
      red_packet: 'https://image.higheq.top/t/sub_red_packet.png'
    },
    palette: [
      { id: 'cat_food', label: '餐饮美食', url: 'https://image.higheq.top/t/cat_food.png?v=2' },
      { id: 'sem_parking', label: '停车费', url: 'https://image.higheq.top/t/sub_sem_parking.png' }
    ]
  })
  const dedupedIds = dedupedThemeItems.map((i) => i.id)
  const dedupedLabels = dedupedThemeItems.map((i) => i.label)
  assert.equal(new Set(dedupedLabels).size, dedupedLabels.length, '主题图标库不应出现重复中文标签')
  assert.ok(dedupedIds.includes('dining') && !dedupedIds.includes('cat_food'), '已有 dining 时折叠同款面碗 cat_food')
  assert.ok(dedupedIds.includes('cat_travel'), '风格不同的 cat_travel 保留')
  assert.ok(dedupedIds.includes('parking'), 'palette 中的 sem_parking 正常保留为停车')
  assert.ok(dedupedIds.includes('red_packet_out') && !dedupedIds.includes('red_packet'), '折叠重复红包')

  // 7. 旧版官方主题皮肤里的 sub_train_flight.png（飞机画面）自动迁移到 flight，火车(train_flight)正确显示高铁火车图
  const migratedSkin = normalizeCategorySkin({
    skinKey: 'official-skin-breeze-sponge',
    renderMode: 'image',
    itemIcons: {
      train_flight: 'https://image.higheq.top/cost-sharing/official-themes/breeze-sponge/cat-icons/sub_train_flight.png'
    }
  })
  assert.equal(migratedSkin.itemIcons.train_flight, undefined)
  assert.match(migratedSkin.itemIcons.flight, /sub_train_flight\.png/)
  const trainVis = resolveCategorySkinVisual({ key: 'train_flight', parentKey: 'cat_travel' }, migratedSkin, { isDark: false, accentSolid: '#26A9B8' })
  assert.match(trainVis.imageUrl, /category-library\/default\/train_flight\.png/)
  const flightVis = resolveCategorySkinVisual({ key: 'flight', parentKey: 'cat_travel' }, migratedSkin, { isDark: false, accentSolid: '#26A9B8' })
  assert.match(flightVis.imageUrl, /sub_train_flight\.png/)
})

test('5 套默认彩绘类目图库预设与官方/我的主题皮肤自动推导可用', () => {
  assert.equal(CATEGORY_SKIN_PRESETS.length, 5)
  assert.ok(CATEGORY_SKIN_PRESETS.every((p) => p.renderMode === 'image'))

  const officialSkin = buildCategorySkinForOfficialPack({
    key: 'official-sunlit-meadow',
    slug: 'sunlit-meadow',
    name: '阳光郁金香田野',
    categoryKey: 'scenic',
    accentColor: '#78B356',
    isDark: false,
    fabUrl: 'https://image.higheq.top/cost-sharing/official-themes/sunlit-meadow/fab_v2.png'
  })
  assert.equal(officialSkin.sourceThemeKey, 'official-sunlit-meadow')
  assert.equal(officialSkin.renderMode, 'image')
  assert.equal(officialSkin.presetKey, 'preset-default-illustrated')
  assert.equal(officialSkin.palette.length, 1)

  const mySkin = buildCategorySkinForCustomTheme({
    id: 'ut-123',
    name: '我的春日主题',
    bgColor: '#F2F7EE',
    accentColor: '#78B356',
    includeCategorySkin: true,
    categorySkinJson: JSON.stringify({ skinKey: 'preset-journal-outline', presetKey: 'preset-journal-outline', name: '手账圆贴' })
  })
  assert.equal(mySkin.presetKey, 'preset-journal-outline')
  assert.equal(mySkin.renderMode, 'image')

  const builtInSkin = buildCategorySkinForBuiltInTheme({ key: 'polar-aurora', name: '极光暗夜', isDark: true, accentSolid: '#38BDF8' })
  assert.equal(builtInSkin.presetKey, 'preset-glass-glow')
  assert.equal(builtInSkin.renderMode, 'image')

  const wrappedSavedSkin = buildCategorySkinForCustomTheme({
    key: 'ut-wrap',
    savedId: 'ut-wrap',
    name: '历史保存主题',
    includeCategorySkin: false,
    custom: { id: 'ut-wrap', bgColor: '#1E293B', accentColor: '#38BDF8' }
  })
  assert.equal(wrappedSavedSkin.skinKey, 'my-skin-ut-wrap')
  assert.equal(wrappedSavedSkin.accentColor, '#38BDF8')
})

test('getCategoryVisual 优先尊重内置分类的自定义图标与配色覆写', () => {
  const vis = getCategoryVisual('cat_life', [
    { key: 'cat_life', iconName: 'heart', color: '#db2777', bgColor: '#fdf2f8', overridden: true }
  ])
  assert.equal(vis.icon, 'heart')
  assert.equal(vis.color, '#db2777')
  assert.equal(vis.bg, '#fdf2f8')
})

test('分类管理页与自定义分类弹窗已全面接入类目图片库选择器与外部相册上传', () => {
  const pagesJson = fs.readFileSync(path.resolve('src/pages.json'), 'utf8')
  assert.match(pagesJson, /"path":\s*"category\/index"/)
  const pageSrc = fs.readFileSync(path.resolve('src/subpackages/manage/category/index.vue'), 'utf8')
  assert.match(pageSrc, /CategoryIconLibrarySheet/)
  assert.match(pageSrc, /openIconLibraryForEditor/)
  assert.match(pageSrc, /openIconLibraryForSkinDiy/)
  assert.match(pageSrc, /editorParentLocked/)
  assert.match(pageSrc, /level-seg-pill/)
  assert.match(pageSrc, /centerEditorParentChip/)
  assert.doesNotMatch(pageSrc, /quick-icon-grid-5/)
  assert.doesNotMatch(pageSrc, /library-hint-card/)
  assert.match(pageSrc, /grid-template-columns:\s*repeat\(6,\s*minmax\(0,\s*1fr\)\)/)
  assert.match(pageSrc, /onGroupDragTouchStart/)
  assert.match(pageSrc, /onSubDragTouchStart/)
  assert.match(pageSrc, /账本分类/)
  assert.match(pageSrc, /类目皮肤/)
  assert.match(pageSrc, /系统分类/)

  const customSheetSrc = fs.readFileSync(path.resolve('src/pages/ledger/components/LedgerCustomCategorySheet.vue'), 'utf8')
  assert.match(customSheetSrc, /CategoryIconLibrarySheet/)
  assert.match(customSheetSrc, /pickAlbumImage/)
  assert.match(customSheetSrc, /类目图片库/)

  const libSheetSrc = fs.readFileSync(path.resolve('src/components/CategoryIconLibrarySheet/CategoryIconLibrarySheet.vue'), 'utf8')
  assert.match(libSheetSrc, /__theme_library__/)
  assert.match(libSheetSrc, /activeSectionThemeMatches/)
  assert.match(libSheetSrc, /mergedSectionItems/)
  assert.match(libSheetSrc, /currentThemeIconIdSet/)
  assert.match(libSheetSrc, /normalizeIconUrlKey/)
  assert.match(libSheetSrc, /filteredThemeCards/)
  assert.match(libSheetSrc, /openThemePickerList/)
  assert.doesNotMatch(libSheetSrc, /lib-theme-inline-box/)
  assert.doesNotMatch(libSheetSrc, /openCustomMenu/)
  assert.match(libSheetSrc, /主题库/)
  assert.match(libSheetSrc, /triggerAlbumUpload/)
})

test('首页近期账单与单分类卡传入类目清单，且自定义早餐/缺省 tag 类目不再错误兜底成四色方块', () => {
  // 1. 旧自定义类目（iconName 缺省为 tag）优先按中文名称命中默认图库，再按大类回退，不再直接退回 cat_other_expense
  assert.equal(
    resolveDefaultLibraryIconId({ key: 'custom_brk001', iconName: 'tag', parentKey: 'cat_food', name: '早餐' }),
    'breakfast'
  )
  assert.equal(
    resolveDefaultLibraryIconId({ key: 'custom_tea002', iconName: 'tag', parentKey: 'cat_food', name: '下午茶' }),
    'cat_food'
  )

  // 2. 即使首屏类目清单尚未返回，传 categoryName='早餐' 也不会闪成 cat_other_expense
  const visInstant = resolveCategorySkinVisual(
    { key: 'custom_brk001', name: '早餐', type: 'EXPENSE' },
    null,
    { isDark: false, accentSolid: '#FF6B9D' },
    []
  )
  assert.match(visInstant.imageUrl, /category-library\/default\/breakfast\.png/)

  // 3. 传入类目清单后，自定义类目绑定的 iconUrl 精确生效
  const customUrl = 'https://image.higheq.top/cost-sharing/category-icons/my-breakfast.png'
  const visWithCats = resolveCategorySkinVisual(
    { key: 'custom_brk001', name: '早餐', type: 'EXPENSE' },
    null,
    { isDark: false, accentSolid: '#FF6B9D' },
    [{ key: 'custom_brk001', name: '早餐', iconName: 'tag', parentKey: 'cat_food', iconUrl: customUrl }]
  )
  assert.equal(visWithCats.source, 'category-custom-image')
  assert.match(visWithCats.imageUrl, /my-breakfast\.png/)

  // 4. 首页 overview/index.vue 已并发加载类目清单并传给两处 CategoryIcon
  const overviewSrc = fs.readFileSync(path.resolve('src/pages/overview/index.vue'), 'utf8')
  assert.match(overviewSrc, /loadQuickLedgerCategories\(true\)/)
  assert.match(overviewSrc, /:categories="overviewAllCategories"/)
  assert.match(overviewSrc, /:category-name="entry\.categoryName \|\| ''"/)
})
