import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import path from 'node:path'

import {
  buildCategorySkinForBuiltInTheme,
  buildCategorySkinForCustomTheme,
  buildCategorySkinForOfficialPack,
  CATEGORY_SKIN_PRESETS,
  normalizeCategorySkin,
  resolveCategorySkinVisual
} from '../src/utils/categorySkin.js'
import { CUSTOM_CATEGORY_ICON_GROUPS, getCategoryVisual, ICON_PATHS } from '../src/utils/icons.js'

test('类目皮肤 4 级解析：单类目 DIY 图 > 贴纸皮肤精确子类 > 大类/语义图 > 矢量风格兜底', () => {
  const imageSkin = normalizeCategorySkin({
    skinKey: 'official-skin-sponge',
    name: '海星方方·皮肤',
    renderMode: 'image',
    subMode: 'sticker',
    groupIcons: {
      cat_food: 'https://image.higheq.top/cost-sharing/official-themes/undersea-buddy-cp/cat_food.png'
    },
    itemIcons: {
      drink: 'https://image.higheq.top/cost-sharing/official-themes/undersea-buddy-cp/drink.png'
    },
    customIcons: {
      dining: 'https://image.higheq.top/cost-sharing/category-icons/my-ramen.png'
    }
  })

  // 1. 用户单类目 DIY 最高优先
  const v1 = resolveCategorySkinVisual({ key: 'dining', parentKey: 'cat_food' }, imageSkin, { isDark: false, accentSolid: '#FF6B9D' })
  assert.equal(v1.mode, 'image')
  assert.match(v1.imageUrl, /my-ramen\.png/)

  // 2. 皮肤精确子类命中
  const v2 = resolveCategorySkinVisual({ key: 'drink', parentKey: 'cat_food' }, imageSkin, { isDark: false, accentSolid: '#FF6B9D' })
  assert.equal(v2.mode, 'image')
  assert.match(v2.imageUrl, /drink\.png/)

  // 3. subMode=sticker 下子类继承所属大类贴纸
  const v3 = resolveCategorySkinVisual({ key: 'snack', parentKey: 'cat_food' }, imageSkin, { isDark: false, accentSolid: '#FF6B9D' })
  assert.equal(v3.mode, 'image')
  assert.match(v3.imageUrl, /cat_food\.png/)

  // 4. 未命中贴纸时平滑回退矢量风格，且不被共享账本历史 item.iconUrl 污染个人主题
  const v4 = resolveCategorySkinVisual(
    { key: 'medical', parentKey: 'cat_medical', iconUrl: 'https://image.higheq.top/shared-other-user.png' },
    imageSkin,
    { isDark: true, accentSolid: '#38BDF8' }
  )
  assert.equal(v4.mode, 'vector')
  assert.ok(v4.icon)
})

test('5 套 0 图矢量预设与官方/我的主题皮肤自动推导可用', () => {
  assert.equal(CATEGORY_SKIN_PRESETS.length, 5)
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
  assert.equal(officialSkin.presetKey, 'preset-theme-tint')
  assert.equal(officialSkin.palette.length, 1)

  const mySkin = buildCategorySkinForCustomTheme({
    id: 'ut-123',
    name: '我的春日主题',
    bgColor: '#F2F7EE',
    accentColor: '#78B356',
    includeCategorySkin: true,
    categorySkinJson: JSON.stringify({ skinKey: 'preset-journal-outline', presetKey: 'preset-journal-outline', name: '手账描边' })
  })
  assert.equal(mySkin.presetKey, 'preset-journal-outline')

  const builtInSkin = buildCategorySkinForBuiltInTheme({ key: 'polar-aurora', name: '极光暗夜', isDark: true, accentSolid: '#38BDF8' })
  assert.equal(builtInSkin.presetKey, 'preset-glass-glow')

  // buildSavedThemeList 包装格式（savedId + custom）也能准确读取皮肤与主色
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
  const vis = getCategoryVisual('cat_housing', [
    { key: 'cat_housing', iconName: 'heart', color: '#db2777', bgColor: '#fdf2f8', overridden: true }
  ])
  assert.equal(vis.icon, 'heart')
  assert.equal(vis.color, '#db2777')
  assert.equal(vis.bg, '#fdf2f8')
})

test('独立分类管理页已注册 6 列不截断网格、清晰箭头、大类与二级类目手柄拖拽排序、完整矢量图标选择器与个人皮肤隔离', () => {
  const pagesJson = fs.readFileSync(path.resolve('src/pages.json'), 'utf8')
  assert.match(pagesJson, /"path":\s*"category\/index"/)
  const pageSrc = fs.readFileSync(path.resolve('src/subpackages/manage/category/index.vue'), 'utf8')
  assert.match(pageSrc, /grid-template-columns:\s*repeat\(6,\s*minmax\(0,\s*1fr\)\)/)
  assert.match(pageSrc, /height:\s*100vh;/)
  assert.match(pageSrc, /name="chevron-right"/)
  assert.match(pageSrc, /onGroupDragTouchStart/)
  assert.match(pageSrc, /onSubDragTouchStart/)
  assert.match(pageSrc, /class="cat-drag-ghost"/)
  assert.match(pageSrc, /const ALL_ICON_OPTIONS =/)
  assert.doesNotMatch(pageSrc, /CUSTOM_CATEGORY_ICON_OPTIONS/)
  assert.match(pageSrc, /savePersonalCustomIcon/)
  assert.match(pageSrc, /centerActiveBookChip/)
  assert.match(pageSrc, /id="cat-book-scroll"/)
  assert.match(pageSrc, /账本分类/)
  assert.match(pageSrc, /类目皮肤/)
  assert.match(pageSrc, /系统分类/)
  assert.match(pageSrc, /myThemeSkinSummary/)

  const allItems = CUSTOM_CATEGORY_ICON_GROUPS.flatMap((g) => g.items || [])
  assert.ok(allItems.length >= 50)
  for (const item of allItems) {
    assert.ok(item.name && item.label, `图标项缺少 name/label: ${JSON.stringify(item)}`)
    assert.ok(ICON_PATHS[item.name], `ICON_PATHS 缺少图标: ${item.name}`)
  }
})
