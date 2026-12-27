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

  // 4. 用户自建类目选了类目库图标，但当前主题也有同款图标时，自动适配当前主题个性图标
  const vThemeMatch = resolveCategorySkinVisual(
    { key: 'custom_boba', parentKey: 'cat_food', iconName: 'drink', iconUrl: defaultLibraryIconUrl('drink') },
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

  // 6. 提取主题专属图标库供类目选择器展示
  const themeLibItems = buildThemeLibraryItems(themeSkin, '海星方方')
  assert.equal(themeLibItems.length, 2)
  assert.ok(themeLibItems.every((i) => i.isThemeIcon))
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
  assert.match(libSheetSrc, /__current_theme__/)
  assert.match(libSheetSrc, /主题图标库/)
  assert.match(libSheetSrc, /triggerAlbumUpload/)
})
