<template>
  <page-meta :page-style="isDragLocked ? 'overflow: hidden;' : ''" />
  <view class="cat-page" :class="[themeClass, { 'is-drag-locked': isDragLocked }]" :style="themeStyle">
    <!-- 顶部状态栏 + 胶囊对齐导航栏（参考图风格：左返回圆钮 · 中央支出/收入玻璃胶囊 · 右侧排序钮） -->
    <view class="top-header-wrap" :style="{ paddingTop: statusBarHeight + 'px' }">
      <view class="top-nav-row" :style="{ height: navHeight + 'px', paddingRight: rightInset + 'px' }">
        <view class="nav-circle-btn" @tap="goBack">
          <AppIcon name="chevron-left" :color="theme.textMain" :size="30" />
        </view>

        <view v-if="activeTab !== 'skin'" class="type-seg-pill">
          <view
            class="type-seg-item"
            :class="{ active: activeType === 'EXPENSE' }"
            @tap="switchType('EXPENSE')"
          >
            <text>支出</text>
          </view>
          <view
            class="type-seg-item"
            :class="{ active: activeType === 'INCOME' }"
            @tap="switchType('INCOME')"
          >
            <text>收入</text>
          </view>
        </view>
        <view v-else class="nav-title-center">
          <text class="nav-title-txt">类目皮肤</text>
        </view>

        <view
          v-if="activeTab === 'book'"
          class="nav-sort-btn"
          :class="{ active: sortMode }"
          @tap="toggleSortMode"
        >
          <text>{{ sortMode ? (savingSort ? '保存中' : '完成') : '排序' }}</text>
        </view>
        <view v-else class="nav-sort-placeholder"></view>
      </view>

      <!-- 当前账本切换与协作提示条 -->
      <view v-if="activeTab !== 'skin' && books.length > 0" class="book-context-bar">
        <scroll-view
          id="cat-book-scroll"
          class="book-chips-scroll"
          scroll-x
          scroll-with-animation
          :scroll-left="bookScrollLeft"
          :show-scrollbar="false"
          @scroll="onBookChipScroll"
        >
          <view class="book-chips-row">
            <view
              v-for="b in books"
              :key="b.id"
              :id="'cat-book-chip-' + b.id"
              class="book-chip"
              :class="{ active: Number(b.id) === Number(activeBookId) }"
              @tap="switchBook(b)"
            >
              <text class="book-chip-dot" :class="{ shared: !b.personal }"></text>
              <text class="book-chip-name">{{ b.name }}</text>
              <text v-if="!b.personal" class="book-chip-tag">共享·全员可改</text>
            </view>
          </view>
        </scroll-view>
      </view>

      <!-- 排序模式提示条 -->
      <view v-if="activeTab === 'book' && sortMode" class="sort-tip-bar">
        <text class="sort-tip-txt">按住大类右侧手柄拖动调整大类顺序；展开后按住二级类目拖动排序，点「完成」保存</text>
      </view>
    </view>

    <!-- 主内容滚动区 -->
    <scroll-view
      id="cat-main-scroll"
      class="cat-scroll"
      :scroll-y="dragActive ? true : !isDragHandleTouching"
      :scroll-top="catScrollTop"
      :scroll-with-animation="catScrollAnimated"
      :show-scrollbar="false"
      @scroll="onCatScroll"
    >
      <view class="cat-scroll-inner">
        <!-- ==================== Tab 1：账本分类（手风琴大类 + 6 列清晰网格） ==================== -->
        <template v-if="activeTab === 'book'">
          <view v-if="loading" class="loading-box">
            <text class="loading-txt">正在加载类目配置…</text>
          </view>

          <view v-else class="group-list">
            <view
              v-for="(grp, gIdx) in activeGroups"
              :key="grp.key"
              class="group-card cat-group-item"
              :class="{
                expanded: isGroupExpanded(grp.key),
                'is-dragging': dragKind === 'group' && dragFromIndex === gIdx,
                'is-drop-target': dragKind === 'group' && dragFromIndex !== -1 && dragOverIndex === gIdx && dragFromIndex !== gIdx
              }"
            >
              <!-- 一级大类头部 -->
              <view class="group-header" @tap="toggleGroupExpand(grp.key)">
                <view class="group-header-left">
                  <view class="group-arrow" :class="{ open: isGroupExpanded(grp.key) }">
                    <AppIcon name="chevron-right" :color="theme.textSub" :size="30" :stroke-width="2.4" />
                  </view>
                  <CategoryIcon
                    :category-key="grp.key"
                    :icon-name="grp.iconName || ''"
                    :color="grp.color || ''"
                    :bg-color="grp.bgColor || ''"
                    :icon-url="grp.iconUrl || ''"
                    :size="64"
                    :icon-size="32"
                    radius="50%"
                  />
                  <view class="group-title-wrap">
                    <text class="group-name">{{ grp.name }}</text>
                    <text v-if="grp.custom" class="mini-origin-tag custom">自建</text>
                    <text v-else-if="grp.overridden" class="mini-origin-tag edited">已改</text>
                  </view>
                </view>

                <view class="group-header-right" @tap.stop>
                  <template v-if="sortMode">
                    <view
                      class="group-drag-handle"
                      :class="{ active: dragKind === 'group' && dragFromIndex === gIdx }"
                      @touchstart.stop="onGroupDragTouchStart(gIdx, grp, $event)"
                      @touchmove.stop.prevent="onDragTouchMove($event)"
                      @touchend.stop="onDragTouchEnd"
                      @touchcancel.stop="onDragTouchEnd"
                    >
                      <AppIcon name="grip" :color="dragKind === 'group' && dragFromIndex === gIdx ? (theme.accentText || '#ffffff') : theme.accentSolid" :size="30" raw-color />
                    </view>
                  </template>
                  <template v-else>
                    <text class="group-count">{{ childrenOfGroup(grp.key).length }}</text>
                    <view class="group-more-btn" @tap="openGroupMenu(grp)">
                      <text class="group-more-dots">⋮</text>
                    </view>
                  </template>
                </view>
              </view>

              <!-- 展开后的 6 列子类网格（不截断、紧凑美观；排序态支持全格拖拽换位） -->
              <view v-if="isGroupExpanded(grp.key)" class="sub-grid-wrap">
                <view class="sub-grid-6">
                  <view
                    v-for="(sub, sIdx) in childrenOfGroup(grp.key)"
                    :key="sub.key"
                    class="sub-cell"
                    :class="[
                      'sub-drag-g-' + gIdx,
                      {
                        'is-sortable': sortMode,
                        'is-dragging': dragKind === 'sub' && dragSubGroupKey === grp.key && dragFromIndex === sIdx,
                        'is-drop-target': dragKind === 'sub' && dragSubGroupKey === grp.key && dragFromIndex !== -1 && dragOverIndex === sIdx && dragFromIndex !== sIdx
                      }
                    ]"
                    @tap="onSubItemTap(sub, grp)"
                  >
                    <view class="sub-ic-wrap">
                      <CategoryIcon
                        :category-key="sub.key"
                        :parent-key="grp.key"
                        :icon-name="sub.iconName || ''"
                        :color="sub.color || ''"
                        :bg-color="sub.bgColor || ''"
                        :icon-url="sub.iconUrl || ''"
                        :size="74"
                        :icon-size="36"
                        radius="50%"
                      />
                      <view v-if="sortMode" class="sub-drag-badge">
                        <AppIcon name="grip" :color="theme.accentSolid" :size="18" raw-color />
                      </view>
                      <view v-else-if="sub.custom" class="sub-dot-custom"></view>
                    </view>
                    <text class="sub-name">{{ sub.name }}</text>
                    <view
                      v-if="sortMode"
                      class="sub-sort-touch-overlay"
                      @touchstart.stop="onSubDragTouchStart(grp.key, gIdx, sIdx, sub, $event)"
                      @touchmove.stop.prevent="onDragTouchMove($event)"
                      @touchend.stop="onDragTouchEnd"
                      @touchcancel.stop="onDragTouchEnd"
                    ></view>
                  </view>

                  <!-- 末尾「+ 添加」按钮 -->
                  <view v-if="!sortMode" class="sub-cell add-cell" @tap="openCreateSheet('CATEGORY', grp.key)">
                    <view class="sub-add-circle">
                      <text class="sub-add-plus">+</text>
                    </view>
                    <text class="sub-name add-label">添加</text>
                  </view>
                </view>
              </view>
            </view>
          </view>
        </template>

        <!-- ==================== Tab 2：类目皮肤（关联官方主题 & 我的主题 & 单类目 DIY） ==================== -->
        <template v-else-if="activeTab === 'skin'">
          <!-- 当前生效皮肤总览与实时预览 -->
          <view class="skin-hero-card">
            <view class="skin-hero-top">
              <view>
                <view class="skin-hero-title-row">
                  <text class="skin-hero-title">{{ categorySkin.name || '默认彩绘' }}</text>
                  <text class="skin-hero-badge">{{ hasThemeDedicatedIcons(categorySkin) ? '主题图标库' : '默认彩绘库' }}</text>
                </view>
                <text class="skin-hero-sub">切换主题或类目皮肤仅更换图标外观，绝不重置你的类目名称、增删与排序</text>
              </view>
              <view class="skin-go-theme-btn" @tap="goThemeStore">
                <text>外观主题 ›</text>
              </view>
            </view>

            <view class="skin-preview-grid-6">
              <view
                v-for="sample in skinPreviewSamples"
                :key="sample.key"
                class="skin-preview-cell"
                @tap="openSkinOverrideSheet(sample)"
              >
                <CategoryIcon
                  :category-key="sample.key"
                  :icon-name="sample.iconName"
                  :color="sample.color"
                  :bg-color="sample.bgColor"
                  :icon-url="sample.iconUrl"
                  :size="76"
                  :icon-size="38"
                  radius="50%"
                />
                <text class="skin-preview-label">{{ sample.name }}</text>
              </view>
            </view>

            <view class="skin-hero-foot">
              <text class="skin-diy-hint">轻点上方任意图标可为当前皮肤单独上传专属贴纸图（保存「我的主题」时自动带走）</text>
              <text
                v-if="customIconOverrideCount > 0"
                class="skin-clear-diy"
                @tap="clearAllCustomSkinIcons"
              >清空 {{ customIconOverrideCount }} 项单图</text>
            </view>
          </view>

          <!-- 1. 默认彩绘类目图库风格（全套 144 枚彩绘图标 + 底框自由选） -->
          <view class="skin-section">
            <view class="skin-sec-head">
              <text class="skin-sec-title">默认彩绘类目图库</text>
              <text class="skin-sec-sub">统一彩绘手绘图标 · 自由切换清爽无框 / 柔彩圆底</text>
            </view>
            <view class="skin-preset-list">
              <view
                v-for="p in CATEGORY_SKIN_PRESETS"
                :key="p.key"
                class="skin-card"
                :class="{ active: isPresetSkinActive(p.key) }"
                @tap="applyPresetSkin(p)"
              >
                <view class="skin-card-icons">
                  <CategoryIcon
                    v-for="k in ['cat_food', 'cat_beauty', 'cat_shopping']"
                    :key="k"
                    :category-key="k"
                    :skin-override="buildPreviewPresetSkin(p)"
                    :size="54"
                    :icon-size="28"
                    radius="50%"
                  />
                </view>
                <view class="skin-card-copy">
                  <text class="skin-card-name">{{ p.name }}</text>
                  <text class="skin-card-desc">{{ p.tagline }}</text>
                </view>
                <view class="skin-card-action">
                  <text v-if="isPresetSkinActive(p.key)" class="skin-using-pill">使用中</text>
                  <text v-else class="skin-use-pill">应用</text>
                </view>
              </view>
            </view>
          </view>

          <!-- 2. 我的主题配套类目皮肤 -->
          <view v-if="savedCustomThemes.length > 0" class="skin-section">
            <view class="skin-sec-head">
              <text class="skin-sec-title">我的主题类目皮肤</text>
              <text class="skin-sec-sub">挑好皮肤后，在首页装扮「存为主题」即可更新</text>
            </view>
            <view class="skin-preset-list">
              <view
                v-for="st in savedCustomThemes"
                :key="st.savedId || st.key"
                class="skin-card"
                :class="{ active: isMyThemeSkinActive(st) }"
                @tap="applyMyThemeSkin(st)"
              >
                <view class="skin-card-icons">
                  <CategoryIcon
                    v-for="k in ['cat_food', 'cat_life', 'cat_leisure']"
                    :key="k"
                    :category-key="k"
                    :skin-override="buildCategorySkinForCustomTheme(st)"
                    :size="54"
                    :icon-size="28"
                    radius="50%"
                  />
                </view>
                <view class="skin-card-copy">
                  <text class="skin-card-name">{{ st.name }}</text>
                  <text class="skin-card-desc">{{ myThemeSkinSummary(st) }}</text>
                </view>
                <view class="skin-card-action">
                  <text v-if="isMyThemeSkinActive(st)" class="skin-using-pill">使用中</text>
                  <text v-else class="skin-use-pill">套用</text>
                </view>
              </view>
            </view>
          </view>

          <!-- 3. 主题市场官方主题配套皮肤 -->
          <view v-if="officialPacks.length > 0" class="skin-section">
            <view class="skin-sec-head">
              <text class="skin-sec-title">主题市场配套皮肤</text>
              <text class="skin-sec-sub">已解锁主题的皮肤可自由混搭</text>
            </view>
            <view class="skin-preset-list">
              <view
                v-for="pack in officialPacks"
                :key="pack.key"
                class="skin-card"
                :class="{ active: isOfficialPackSkinActive(pack), locked: !isPackUnlocked(pack) }"
                @tap="applyOfficialPackSkin(pack)"
              >
                <view class="skin-card-icons">
                  <CategoryIcon
                    v-for="k in ['cat_food', 'cat_travel', 'cat_shopping']"
                    :key="k"
                    :category-key="k"
                    :skin-override="buildCategorySkinForOfficialPack(pack)"
                    :size="54"
                    :icon-size="28"
                    radius="50%"
                  />
                </view>
                <view class="skin-card-copy">
                  <view class="skin-card-title-row">
                    <text class="skin-card-name">{{ pack.name }}</text>
                    <text v-if="!isPackUnlocked(pack)" class="skin-lock-tag">需解锁</text>
                  </view>
                  <text class="skin-card-desc">{{ pack.category || '精品主题' }} · {{ pack.badge || '配套皮肤' }}</text>
                </view>
                <view class="skin-card-action">
                  <text v-if="isOfficialPackSkinActive(pack)" class="skin-using-pill">使用中</text>
                  <text v-else-if="!isPackUnlocked(pack)" class="skin-lock-pill">去解锁</text>
                  <text v-else class="skin-use-pill">套用</text>
                </view>
              </view>
            </view>
          </view>

          <!-- 4. 为任意类目单独定制贴纸图 -->
          <view class="skin-section">
            <view class="skin-sec-head">
              <text class="skin-sec-title">单类目专属图标 DIY</text>
              <text class="skin-sec-sub">给常用大类上传个性图片（相册/贴纸）</text>
            </view>
            <view class="skin-diy-grid-6">
              <view
                v-for="grp in allVisibleGroupsFlat"
                :key="grp.key"
                class="sub-cell"
                @tap="openSkinOverrideSheet(grp)"
              >
                <view class="sub-ic-wrap">
                  <CategoryIcon
                    :category-key="grp.key"
                    :icon-name="grp.iconName || ''"
                    :color="grp.color || ''"
                    :bg-color="grp.bgColor || ''"
                    :icon-url="grp.iconUrl || ''"
                    :size="72"
                    :icon-size="34"
                    radius="50%"
                  />
                  <view v-if="categorySkin.customIcons?.[grp.key]" class="sub-dot-diy">图</view>
                </view>
                <text class="sub-name">{{ grp.name }}</text>
              </view>
            </view>
          </view>
        </template>

        <!-- ==================== Tab 3：系统分类（内置目录与一键恢复） ==================== -->
        <template v-else>
          <view class="sys-intro-card">
            <text class="sys-intro-title">系统内置分类管理</text>
            <text class="sys-intro-desc">这里列出全部系统内置大类与子类。已删除（隐藏）或改名的内置类目，随时可一键恢复系统默认，历史账单不受影响。</text>
          </view>

          <view class="group-list">
            <view
              v-for="grp in systemGroups"
              :key="grp.key"
              class="group-card"
              :class="{ 'is-hidden-card': grp.hidden }"
            >
              <view class="group-header" @tap="toggleSysExpand(grp.key)">
                <view class="group-header-left">
                  <view class="group-arrow" :class="{ open: isSysExpanded(grp.key) }">
                    <AppIcon name="chevron-right" :color="theme.textSub" :size="30" :stroke-width="2.4" />
                  </view>
                  <CategoryIcon
                    :category-key="grp.key"
                    :icon-name="grp.iconName || ''"
                    :color="grp.color || ''"
                    :bg-color="grp.bgColor || ''"
                    :icon-url="grp.iconUrl || ''"
                    :size="60"
                    :icon-size="30"
                    radius="50%"
                  />
                  <view class="group-title-wrap">
                    <text class="group-name">{{ grp.name }}</text>
                    <text v-if="grp.hidden" class="status-pill hidden">已隐藏</text>
                    <text v-else-if="grp.overridden" class="status-pill edited">已修改</text>
                    <text v-else class="status-pill active">使用中</text>
                  </view>
                </view>
                <view class="group-header-right" @tap.stop>
                  <view
                    v-if="grp.hidden || grp.overridden"
                    class="restore-pill"
                    @tap="handleRestore(grp)"
                  >
                    <text>{{ grp.hidden ? '重新启用' : '恢复默认' }}</text>
                  </view>
                  <text v-else class="group-count">{{ systemChildrenOf(grp.key).length }}</text>
                </view>
              </view>

              <view v-if="isSysExpanded(grp.key)" class="sys-sub-list">
                <view
                  v-for="sub in systemChildrenOf(grp.key)"
                  :key="sub.key"
                  class="sys-sub-row"
                  :class="{ hidden: sub.hidden }"
                >
                  <view class="sys-sub-left">
                    <CategoryIcon
                      :category-key="sub.key"
                      :parent-key="grp.key"
                      :icon-name="sub.iconName || ''"
                      :color="sub.color || ''"
                      :bg-color="sub.bgColor || ''"
                      :icon-url="sub.iconUrl || ''"
                      :size="54"
                      :icon-size="26"
                      radius="50%"
                    />
                    <text class="sys-sub-name">{{ sub.name }}</text>
                    <text v-if="sub.hidden" class="status-pill hidden">已隐藏</text>
                    <text v-else-if="sub.overridden" class="status-pill edited">已修改</text>
                  </view>
                  <view class="sys-sub-right">
                    <view
                      v-if="sub.hidden || sub.overridden"
                      class="restore-pill small"
                      @tap="handleRestore(sub)"
                    >
                      <text>{{ sub.hidden ? '恢复' : '重置' }}</text>
                    </view>
                    <text v-else class="sys-sub-ok">默认</text>
                  </view>
                </view>
              </view>
            </view>
          </view>
        </template>

        <view class="bottom-safe-spacer"></view>
      </view>
    </scroll-view>

    <!-- 拖拽排序全屏手势捕获层 + 悬浮幽灵胶囊（同首页手柄拖拽方案） -->
    <view
      v-if="dragActive"
      class="drag-capture-layer"
      @touchmove.stop.prevent="onDragTouchMove"
      @touchend.stop="onDragTouchEnd"
      @touchcancel.stop="onDragTouchEnd"
    ></view>
    <view
      v-if="dragActive"
      class="cat-drag-ghost"
      :style="{ transform: `translate3d(${dragGhostX}px, ${dragGhostY}px, 0)` }"
    >
      <AppIcon name="grip" :color="theme.accentText || '#ffffff'" :size="24" raw-color />
      <text class="cat-drag-ghost-txt">{{ dragGhostLabel }}</text>
    </view>

    <!-- 底部悬浮毛玻璃导航栏 + 右下角圆形 + 按钮（精准对齐参考图） -->
    <view class="floating-dock-wrap">
      <view class="floating-tab-pill">
        <view
          class="dock-tab"
          :class="{ active: activeTab === 'book' }"
          @tap="switchTab('book')"
        >
          <AppIcon name="grid" :color="activeTab === 'book' ? theme.accentSolid : theme.textSub" :size="32" />
          <text class="dock-tab-txt">账本分类</text>
        </view>
        <view
          class="dock-tab"
          :class="{ active: activeTab === 'skin' }"
          @tap="switchTab('skin')"
        >
          <AppIcon name="sparkles" :color="activeTab === 'skin' ? theme.accentSolid : theme.textSub" :size="32" />
          <text class="dock-tab-txt">类目皮肤</text>
        </view>
        <view
          class="dock-tab"
          :class="{ active: activeTab === 'system' }"
          @tap="switchTab('system')"
        >
          <AppIcon name="layers" :color="activeTab === 'system' ? theme.accentSolid : theme.textSub" :size="32" />
          <text class="dock-tab-txt">系统分类</text>
        </view>
      </view>

      <view class="floating-add-fab" @tap="openCreateSheet('GROUP')">
        <AppIcon name="plus" :color="theme.accentText || '#ffffff'" :size="40" :stroke-width="2.6" raw-color />
      </view>
    </view>

    <!-- ==================== 弹窗 1：新建 / 编辑分类弹窗（覆盖内置 & 自定义，大类 & 子类） ==================== -->
    <view v-if="editorVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="closeEditor"></view>
      <view class="modal-sheet editor-sheet">
        <view class="sheet-header">
          <view>
            <text class="sheet-title">{{ editorTitle }}</text>
            <text class="sheet-sub">{{ editorSubtitle }}</text>
          </view>
          <view class="sheet-close" @tap="closeEditor">✕</view>
        </view>

        <scroll-view class="sheet-scroll editor-sheet-scroll" scroll-y :show-scrollbar="false">
          <view class="sheet-inner editor-sheet-inner">
            <!-- 仅从底部 + 号新建时，显示一级大类 / 二级子类切换；在某大类下直接点「+ 添加」则锁定为该大类子类 -->
            <view v-if="editorMode === 'create' && !editorParentLocked" class="level-seg-pill">
              <view
                class="level-seg-tab"
                :class="{ active: editorForm.level === 'GROUP' }"
                @tap="switchEditorLevel('GROUP')"
              >
                <text class="level-seg-txt">一级大类</text>
              </view>
              <view
                class="level-seg-tab"
                :class="{ active: editorForm.level === 'CATEGORY' }"
                @tap="switchEditorLevel('CATEGORY')"
              >
                <text class="level-seg-txt">二级子类</text>
              </view>
            </view>

            <!-- 核心区块：左侧图标位（直达图标库弹窗） + 右侧名称输入 & 图标库/相册按钮 -->
            <view class="editor-hero-card">
              <view
                class="editor-icon-picker-box"
                :class="{ picked: editorForm.hasPickedIcon || editorMode === 'edit' }"
                @tap="openIconLibraryForEditor"
              >
                <CategoryIcon
                  v-if="editorForm.hasPickedIcon || editorMode === 'edit'"
                  :category-key="editorForm.key || editorForm.iconName || 'cat_other_expense'"
                  :parent-key="editorForm.level === 'CATEGORY' ? editorForm.parentKey : ''"
                  :icon-name="editorForm.iconName"
                  :icon-url="editorForm.iconUrl"
                  :type="activeType"
                  :skin-override="editorPreviewSkin"
                  :size="84"
                  radius="20rpx"
                />
                <view v-else class="editor-icon-placeholder">
                  <AppIcon name="grid" :color="theme.accentSolid" :size="36" />
                </view>
                <view class="editor-icon-badge">
                  <text>{{ editorForm.hasPickedIcon || editorMode === 'edit' ? '换图标' : '选图标' }}</text>
                </view>
              </view>

              <view class="editor-name-box">
                <view class="editor-field-head">
                  <text class="field-label compact">分类名称</text>
                  <text class="field-counter">{{ (editorForm.name || '').length }}/12</text>
                </view>
                <view class="field-input-wrap">
                  <input
                    v-model="editorForm.name"
                    maxlength="12"
                    class="field-input-inner"
                    placeholder="输入名称，或先点左侧选图标"
                    @input="onEditorNameManualInput"
                  />
                  <view v-if="editorForm.name" class="field-input-clear" @tap="clearEditorName">
                    <text>✕</text>
                  </view>
                </view>
                <view class="editor-icon-quick-actions">
                  <view class="album-action-pill primary" @tap="openIconLibraryForEditor">
                    <AppIcon name="grid" :color="theme.accentSolid" :size="22" />
                    <text>图标库选图</text>
                  </view>
                  <view class="album-action-pill" @tap="pickEditorIconImage">
                    <AppIcon name="image" :color="theme.textMain" :size="22" />
                    <text>{{ uploadingIcon ? '上传中…' : '相册自定义' }}</text>
                  </view>
                  <view
                    v-if="editorForm.iconUrl && !isDefaultLibraryIconUrl(editorForm.iconUrl)"
                    class="album-action-pill danger"
                    @tap="clearEditorIconUrl"
                  >
                    <text>恢复默认图</text>
                  </view>
                </view>
              </view>
            </view>

            <!-- 所属一级大类：仅底部 + 号新建二级子类 或 编辑二级子类时展示；在具体大类下点添加时已确定归属无需再选 -->
            <view v-if="editorForm.level === 'CATEGORY' && !editorParentLocked" class="editor-block">
              <view class="editor-block-head">
                <text class="field-label compact">所属一级大类</text>
                <view
                  v-if="activeGroups.length > 4"
                  class="editor-block-action"
                  @tap="editorParentsExpanded = !editorParentsExpanded"
                >
                  <text>{{ editorParentsExpanded ? '收起' : `展开全部 (${activeGroups.length})` }}</text>
                </view>
              </view>

              <view v-if="editorParentsExpanded" class="parent-chip-list">
                <view
                  v-for="g in activeGroups"
                  :key="g.key"
                  class="parent-chip"
                  :class="{ active: editorForm.parentKey === g.key }"
                  @tap="selectEditorParent(g.key)"
                >
                  <CategoryIcon
                    :category-key="g.key"
                    :icon-name="g.iconName || ''"
                    :icon-url="g.iconUrl || ''"
                    :size="32"
                    radius="50%"
                  />
                  <text>{{ g.name }}</text>
                </view>
              </view>

              <scroll-view
                v-else
                id="editor-parent-scroll"
                class="parent-chip-scroll"
                scroll-x
                scroll-with-animation
                :scroll-left="editorParentScrollLeft"
                :show-scrollbar="false"
                @scroll="onEditorParentScroll"
              >
                <view class="parent-chip-row">
                  <view
                    v-for="g in activeGroups"
                    :key="g.key"
                    :id="'editor-parent-chip-' + g.key"
                    class="parent-chip nowrap"
                    :class="{ active: editorForm.parentKey === g.key }"
                    @tap="selectEditorParent(g.key)"
                  >
                    <CategoryIcon
                      :category-key="g.key"
                      :icon-name="g.iconName || ''"
                      :icon-url="g.iconUrl || ''"
                      :size="32"
                      radius="50%"
                    />
                    <text>{{ g.name }}</text>
                  </view>
                </view>
              </scroll-view>
            </view>
          </view>
        </scroll-view>

        <view class="sheet-footer">
          <view
            v-if="editorMode === 'edit' && !isFallbackKey(editorForm.key)"
            class="footer-btn danger"
            @tap="confirmDeleteFromEditor"
          >
            <text>{{ editorForm.custom ? '删除' : '隐藏删除' }}</text>
          </view>
          <view
            v-if="editorMode === 'edit' && !editorForm.custom && editorForm.overridden"
            class="footer-btn ghost"
            @tap="restoreFromEditor"
          >
            <text>恢复默认</text>
          </view>
          <view
            class="footer-btn primary"
            :class="{ soft: !String(editorForm.name || '').trim() && !savingEditor }"
            @tap="submitEditor"
          >
            <text>{{ savingEditor ? '保存中…' : '保存' }}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- ==================== 弹窗 2：单类目皮肤贴图 DIY 弹窗 ==================== -->
    <view v-if="skinOverrideTarget" class="modal-mask">
      <view class="modal-backdrop" @tap="skinOverrideTarget = null"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <view>
            <text class="sheet-title">定制「{{ skinOverrideTarget.name }}」皮肤图标</text>
            <text class="sheet-sub">仅影响当前皮肤视觉，保存「我的主题」时自动打包</text>
          </view>
          <view class="sheet-close" @tap="skinOverrideTarget = null">✕</view>
        </view>

        <view class="skin-diy-body">
          <view class="skin-diy-current">
            <CategoryIcon
              :category-key="skinOverrideTarget.key"
              :icon-name="skinOverrideTarget.iconName || ''"
              :color="skinOverrideTarget.color || ''"
              :bg-color="skinOverrideTarget.bgColor || ''"
              :icon-url="skinOverrideTarget.iconUrl || ''"
              :size="112"
              :icon-size="54"
              radius="50%"
            />
            <view class="skin-diy-actions">
              <view class="diy-action-btn primary" @tap="openIconLibraryForSkinDiy">
                <text>从类目图片库 / 主题库挑选</text>
              </view>
              <view class="diy-action-btn ghost" @tap="uploadCustomSkinIconForTarget">
                <text>{{ uploadingSkinIcon ? '上传中…' : '从相册上传贴纸图' }}</text>
              </view>
              <view
                v-if="categorySkin.customIcons?.[skinOverrideTarget.key]"
                class="diy-action-btn ghost"
                @tap="clearCustomSkinIconForTarget"
              >
                <text>恢复皮肤默认图标</text>
              </view>
            </view>
          </view>

          <template v-if="availableStickerPalette.length > 0">
            <text class="field-label">或点选已解锁主题贴纸</text>
            <view class="sticker-palette-grid">
              <view
                v-for="st in availableStickerPalette"
                :key="st.id + st.url"
                class="sticker-palette-cell"
                :class="{ active: categorySkin.customIcons?.[skinOverrideTarget.key] === st.url }"
                @tap="pickStickerForTarget(st.url)"
              >
                <image class="sticker-palette-img" :src="st.url" mode="aspectFill" webp />
              </view>
            </view>
          </template>
        </view>
      </view>
    </view>

    <!-- ==================== 弹窗 3：通用类目图片库选择器（默认彩绘库 + 主题库 + 相册） ==================== -->
    <CategoryIconLibrarySheet
      :visible="iconLibraryVisible"
      :selected-icon-id="iconLibraryTarget === 'editor' ? editorForm.iconName : (skinOverrideTarget?.iconName || skinOverrideTarget?.key || '')"
      :selected-icon-url="iconLibraryTarget === 'editor' ? editorForm.iconUrl : (categorySkin.customIcons?.[skinOverrideTarget?.key] || '')"
      :initial-section="iconLibraryTarget === 'editor' ? editorLibrarySectionKey : ''"
      :official-packs="officialPacks"
      @close="iconLibraryVisible = false"
      @select="onSelectFromIconLibrary"
    />
  </view>
</template>

<script setup>
import { computed, getCurrentInstance, nextTick, onUnmounted, ref } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import api from '@/api/costSharingApi.js'
import AppIcon from '@/components/AppIcon/AppIcon.vue'
import CategoryIcon from '@/components/CategoryIcon/CategoryIcon.vue'
import CategoryIconLibrarySheet from '@/components/CategoryIconLibrarySheet/CategoryIconLibrarySheet.vue'
import { trackEvent } from '@/utils/analytics.js'
import { isDefaultLibraryIconUrl } from '@/utils/categoryIconLibrary.js'
import {
  buildCategorySkinForCustomTheme,
  buildCategorySkinForOfficialPack,
  CATEGORY_SKIN_PRESETS,
  hasThemeDedicatedIcons,
  hydrateCategorySkinFromAccount,
  normalizeCategorySkin,
  serializeCategorySkin,
  setActiveCategorySkin,
  useCategorySkin
} from '@/utils/categorySkin.js'
import { CUSTOM_CATEGORY_ICON_GROUPS, getCategoryVisual } from '@/utils/icons.js'
import { getAllOfficialThemePacks, syncOfficialThemeCatalog } from '@/utils/officialThemes.js'
import {
  isOfficialPackUnlocked,
  syncThemeEntitlements,
  useThemeEntitlements
} from '@/utils/referral.js'
import { useAppTheme } from '@/utils/theme.js'
import { uploadImageWithCompress } from '@/utils/uploadImage.js'

const { theme, themeClass, themeStyle, savedCustomThemes, syncSavedCustomThemes, syncChrome } = useAppTheme()
const { categorySkin } = useCategorySkin()
const { entitlements } = useThemeEntitlements()
const instance = getCurrentInstance()

const COLOR_PALETTE = [
  { color: '#ff6b9d', bg: '#fff0f6' },
  { color: '#ea580c', bg: '#fff3e8' },
  { color: '#d97706', bg: '#fffbeb' },
  { color: '#059669', bg: '#ecfdf5' },
  { color: '#0d9488', bg: '#e8faf7' },
  { color: '#0891b2', bg: '#eaf9fb' },
  { color: '#2563eb', bg: '#edf4ff' },
  { color: '#4f46e5', bg: '#eef2ff' },
  { color: '#7c3aed', bg: '#f3efff' },
  { color: '#db2777', bg: '#fdf2f8' },
  { color: '#dc2626', bg: '#fff1f2' },
  { color: '#64748b', bg: '#f1f5f9' }
]

const statusBarHeight = ref(20)
const navHeight = ref(44)
const rightInset = ref(12)

const activeTab = ref('book') // 'book' | 'skin' | 'system'
const activeType = ref('EXPENSE') // 'EXPENSE' | 'INCOME'
const activeBookId = ref(null)
const books = ref([])
const loading = ref(false)
const bookScrollLeft = ref(0)
let lastBookScrollLeftPx = 0

// 全量含隐藏的类目数据（由 includeHidden=true 拉取，一次请求同时驱动「账本分类」和「系统分类」）
const rawExpenseGroups = ref([])
const rawIncomeGroups = ref([])
const rawExpenseItems = ref([])
const rawIncomeItems = ref([])

const expandedGroupKeys = ref(new Set())
const expandedSysKeys = ref(new Set())

// 排序态与手柄拖拽状态（一级大类 + 二级类目统一复用首页顺滑拖拽机制）
const sortMode = ref(false)
const savingSort = ref(false)
const dirtyGroupOrder = ref(false)
const dirtySubGroupKeys = ref(new Set())

const isDragHandleTouching = ref(false)
const dragKind = ref('') // '' | 'group' | 'sub'
const dragSubGroupKey = ref('')
const dragFromIndex = ref(-1)
const dragOverIndex = ref(-1)
const dragGhostLabel = ref('')
const dragGhostX = ref(0)
const dragGhostY = ref(0)
const catScrollTop = ref(0)
const catScrollAnimated = ref(false)

const dragActive = computed(() => dragFromIndex.value !== -1 && Boolean(dragKind.value))
const isDragLocked = computed(() => isDragHandleTouching.value || dragActive.value)

let windowHeightPx = 760
let lastScrollTopPx = 0
let lastScrollHeightPx = 0
let scrollViewportHeightPx = 0
let cachedDragRects = []
let dragSessionToken = 0
let pendingHandleDrag = null
let pendingHandleTimer = null
let dragAutoScrollTimer = null
let dragAutoScrollStepPx = 0
let dragPointerX = 0
let dragPointerY = 0
let lastDragMoveAt = 0
const DRAG_MOVE_THROTTLE_MS = 16
const DRAG_EDGE_SCROLL_INTERVAL_MS = 24

// 官方主题包（用于皮肤页）
const officialPacks = ref(getAllOfficialThemePacks())

// 新建/编辑弹窗状态
const editorVisible = ref(false)
const editorMode = ref('create') // 'create' | 'edit'
const editorParentLocked = ref(false) // 从某个大类内部点「+ 添加」进入时，锁定二级子类与所属大类
const savingEditor = ref(false)
const uploadingIcon = ref(false)
const iconGroupFilter = ref('all')
const editorParentsExpanded = ref(false)
const editorParentScrollLeft = ref(0)
let lastEditorParentScrollLeftPx = 0
const editorNameAutoFilled = ref(false)
const iconLibraryVisible = ref(false)
const iconLibraryTarget = ref('editor') // 'editor' | 'skinDiy'
const editorForm = ref({
  key: '',
  level: 'CATEGORY',
  name: '',
  parentKey: 'cat_food',
  iconName: 'cat_other_expense',
  color: '#ff6b9d',
  bgColor: '#fff0f6',
  iconUrl: '',
  clearIconUrl: false,
  hasPickedIcon: false,
  custom: true,
  overridden: false
})

// 单类目皮肤贴图 DIY 弹窗
const skinOverrideTarget = ref(null)
const uploadingSkinIcon = ref(false)

function initNavMetrics() {
  try {
    const sys = uni.getSystemInfoSync()
    statusBarHeight.value = sys.statusBarHeight || 20
    windowHeightPx = sys.windowHeight || 760
    const screenW = sys.windowWidth || 375
    if (typeof uni.getMenuButtonBoundingClientRect === 'function') {
      const mb = uni.getMenuButtonBoundingClientRect()
      if (mb && mb.height) {
        navHeight.value = Math.max(40, (mb.top - statusBarHeight.value) * 2 + mb.height)
        rightInset.value = Math.max(12, screenW - mb.left + 8)
      }
    }
  } catch (_) {}
}

const activeGroups = computed(() => {
  const list = activeType.value === 'INCOME' ? rawIncomeGroups.value : rawExpenseGroups.value
  return list.filter((g) => !g.hidden)
})

const activeItems = computed(() => {
  const list = activeType.value === 'INCOME' ? rawIncomeItems.value : rawExpenseItems.value
  const visibleGroupSet = new Set(activeGroups.value.map((g) => g.key))
  return list.filter((i) => !i.hidden && visibleGroupSet.has(i.parentKey))
})

const systemGroups = computed(() => {
  const list = activeType.value === 'INCOME' ? rawIncomeGroups.value : rawExpenseGroups.value
  return list.filter((g) => !g.custom)
})

const systemItems = computed(() => {
  const list = activeType.value === 'INCOME' ? rawIncomeItems.value : rawExpenseItems.value
  return list.filter((i) => !i.custom)
})

const allVisibleGroupsFlat = computed(() => [
  ...rawExpenseGroups.value.filter((g) => !g.hidden),
  ...rawIncomeGroups.value.filter((g) => !g.hidden)
])

const skinPreviewSamples = computed(() => {
  const preferredKeys = ['cat_food', 'cat_beauty', 'cat_life', 'cat_shopping', 'cat_travel', 'cat_work_income']
  const pool = allVisibleGroupsFlat.value
  const picked = []
  for (const k of preferredKeys) {
    const found = pool.find((g) => g.key === k)
    if (found) picked.push(found)
  }
  if (picked.length < 6) {
    for (const g of pool) {
      if (picked.length >= 6) break
      if (!picked.some((p) => p.key === g.key)) picked.push(g)
    }
  }
  return picked
})

const customIconOverrideCount = computed(() => {
  const m = categorySkin.value?.customIcons
  return m && typeof m === 'object' ? Object.keys(m).length : 0
})

const availableStickerPalette = computed(() => {
  const out = []
  const seen = new Set()
  const pushUrl = (id, label, url) => {
    if (!url || seen.has(url)) return
    seen.add(url)
    out.push({ id, label, url })
  }
  for (const item of categorySkin.value?.palette || []) {
    pushUrl(item.id, item.label, item.url)
  }
  for (const pack of officialPacks.value) {
    if (!isPackUnlocked(pack)) continue
    if (pack.fabUrl) pushUrl(`fab_${pack.slug}`, pack.name, pack.fabUrl)
    if (pack.stickers && typeof pack.stickers === 'object') {
      for (const [k, url] of Object.entries(pack.stickers)) {
        pushUrl(`st_${pack.slug}_${k}`, pack.name, url)
      }
    }
  }
  return out.slice(0, 24)
})

const ALL_ICON_OPTIONS = CUSTOM_CATEGORY_ICON_GROUPS.flatMap((g) => (Array.isArray(g.items) ? g.items : []))

const filteredIconOptions = computed(() => {
  if (iconGroupFilter.value === 'all') return ALL_ICON_OPTIONS
  const grp = CUSTOM_CATEGORY_ICON_GROUPS.find((g) => g.key === iconGroupFilter.value)
  return grp && Array.isArray(grp.items) ? grp.items : ALL_ICON_OPTIONS
})

const editorTitle = computed(() => {
  if (editorMode.value === 'create') {
    if (editorParentLocked.value) {
      const pName = editorCurrentParentGroup.value?.name || ''
      return pName ? `新建「${pName}」子类` : '新建二级分类'
    }
    return editorForm.value.level === 'GROUP' ? '新建一级大类' : '新建二级分类'
  }
  return editorForm.value.level === 'GROUP' ? '编辑一级大类' : '编辑二级分类'
})

const editorSubtitle = computed(() => {
  if (editorMode.value === 'create') {
    if (editorParentLocked.value && editorCurrentParentGroup.value?.name) {
      return `自动归入「${editorCurrentParentGroup.value.name}」，点击左侧图标位进入图标库挑选`
    }
    return '保存后即刻生效于手动记账、首页卡片与 AI 语音速记'
  }
  return editorForm.value.custom
    ? '自定义分类支持随时改名、换图标或删除'
    : '内置分类支持自由改名、换图标/大类，随时可恢复系统默认'
})

function isHiddenFallbackLeaf(item) {
  if (!item) return false
  const k = String(item.key || '').toLowerCase()
  return (k === 'other_expense' || k === 'other_income') && !item.custom && !item.overridden
}

function childrenOfGroup(groupKey) {
  return activeItems.value.filter((i) => i.parentKey === groupKey && !isHiddenFallbackLeaf(i))
}

function systemChildrenOf(groupKey) {
  return systemItems.value.filter((i) => i.parentKey === groupKey && !isHiddenFallbackLeaf(i))
}

function isGroupExpanded(key) {
  return expandedGroupKeys.value.has(key)
}

function toggleGroupExpand(key) {
  const next = new Set(expandedGroupKeys.value)
  if (next.has(key)) next.delete(key)
  else next.add(key)
  expandedGroupKeys.value = next
}

function isSysExpanded(key) {
  return expandedSysKeys.value.has(key)
}

function toggleSysExpand(key) {
  const next = new Set(expandedSysKeys.value)
  if (next.has(key)) next.delete(key)
  else next.add(key)
  expandedSysKeys.value = next
}

function isFallbackKey(key) {
  return ['cat_other_expense', 'cat_other_income', 'other_expense', 'other_income'].includes(String(key || '').toLowerCase())
}

function isPackUnlocked(pack) {
  return isOfficialPackUnlocked(pack?.key, entitlements.value)
}

function goBack() {
  const pages = getCurrentPages()
  if (pages.length > 1) {
    uni.navigateBack()
  } else {
    uni.switchTab({ url: '/pages/overview/index' })
  }
}

function goThemeStore() {
  uni.navigateTo({ url: '/subpackages/manage/theme/index' })
}

function switchTab(tab) {
  resetDragState()
  if (sortMode.value && tab !== 'book') {
    savePendingReorder()
    sortMode.value = false
  }
  activeTab.value = tab
  if (tab !== 'skin' && activeBookId.value) {
    centerActiveBookChip(activeBookId.value)
  }
}

function onBookChipScroll(e) {
  const sl = Number(e?.detail?.scrollLeft)
  if (Number.isFinite(sl)) lastBookScrollLeftPx = Math.max(0, sl)
}

function centerActiveBookChip(targetBookId = activeBookId.value) {
  if (!targetBookId || !instance?.proxy) return
  nextTick(() => {
    setTimeout(() => {
      try {
        const query = uni.createSelectorQuery().in(instance.proxy)
        query.select('#cat-book-scroll').boundingClientRect()
        query.select('#cat-book-scroll').scrollOffset()
        query.select(`#cat-book-chip-${targetBookId}`).boundingClientRect()
        query.exec((res) => {
          const scrollRect = res?.[0]
          const scrollOffset = res?.[1]
          const chipRect = res?.[2]
          if (!scrollRect?.width || !chipRect?.width) return
          const curLeft = Number.isFinite(Number(scrollOffset?.scrollLeft))
            ? Number(scrollOffset.scrollLeft)
            : lastBookScrollLeftPx
          const chipCenterInContent = curLeft + (chipRect.left - scrollRect.left) + chipRect.width / 2
          const targetLeft = Math.max(0, Math.round(chipCenterInContent - scrollRect.width / 2))
          if (Math.abs(targetLeft - curLeft) < 2) return
          bookScrollLeft.value = curLeft
          nextTick(() => {
            bookScrollLeft.value = targetLeft
            lastBookScrollLeftPx = targetLeft
          })
        })
      } catch (_) {}
    }, 40)
  })
}

function switchType(type) {
  if (activeType.value === type) return
  resetDragState()
  if (sortMode.value) {
    savePendingReorder()
  }
  activeType.value = type
}

async function switchBook(book) {
  if (!book || Number(book.id) === Number(activeBookId.value)) {
    if (book?.id) centerActiveBookChip(book.id)
    return
  }
  resetDragState()
  activeBookId.value = book.id
  sortMode.value = false
  centerActiveBookChip(book.id)
  await loadCategories()
}

async function loadBooksAndCategories() {
  loading.value = true
  try {
    const [bookList, profile] = await Promise.all([
      api.ledger.books().catch(() => []),
      api.auth.me().catch(() => null)
    ])
    if (profile) {
      hydrateCategorySkinFromAccount(profile)
    }
    books.value = Array.isArray(bookList) ? bookList : []
    if (!activeBookId.value && books.value.length > 0) {
      const personal = books.value.find((b) => b.personal) || books.value[0]
      activeBookId.value = personal.id
    }
    centerActiveBookChip(activeBookId.value)
    await loadCategories()
  } finally {
    loading.value = false
  }
}

async function loadCategories() {
  try {
    const res = await api.ledger.categories(activeBookId.value, true)
    if (res?.bookId && !activeBookId.value) {
      activeBookId.value = res.bookId
    }
    rawExpenseGroups.value = Array.isArray(res?.expenseGroups) ? res.expenseGroups : []
    rawIncomeGroups.value = Array.isArray(res?.incomeGroups) ? res.incomeGroups : []
    rawExpenseItems.value = Array.isArray(res?.expense) ? res.expense : []
    rawIncomeItems.value = Array.isArray(res?.income) ? res.income : []
    // 首次进入默认展开第 1 个支出大类，让用户一眼看到 6 列子类网格
    if (expandedGroupKeys.value.size === 0 && rawExpenseGroups.value.length > 0) {
      const firstVisible = rawExpenseGroups.value.find((g) => !g.hidden)
      if (firstVisible) {
        expandedGroupKeys.value = new Set([firstVisible.key])
      }
    }
  } catch (e) {
    uni.showToast({ title: e?.message || '加载分类失败', icon: 'none' })
  }
}

async function loadSkinSources() {
  try {
    await Promise.all([
      syncOfficialThemeCatalog(() => api.officialThemes.catalog())
        .then(() => {
          officialPacks.value = getAllOfficialThemePacks()
        })
        .catch(() => {}),
      syncThemeEntitlements(() => api.themeEntitlements.getSilent()).catch(() => {}),
      syncSavedCustomThemes(() => api.customThemes.listSilent()).catch(() => {})
    ])
  } catch (_) {}
}

// ==================== 手柄拖拽排序逻辑（大类 + 二级类目） ====================
function triggerHaptic(type = 'light') {
  try {
    if (typeof uni.vibrateShort === 'function') uni.vibrateShort({ type })
  } catch (_) {}
}

function onCatScroll(e) {
  const st = Number(e?.detail?.scrollTop)
  const sh = Number(e?.detail?.scrollHeight)
  if (Number.isFinite(st)) lastScrollTopPx = Math.max(0, st)
  if (Number.isFinite(sh) && sh > 0) lastScrollHeightPx = sh
}

function stopDragAutoScroll() {
  if (dragAutoScrollTimer) {
    clearInterval(dragAutoScrollTimer)
    dragAutoScrollTimer = null
  }
  dragAutoScrollStepPx = 0
}

function clearPendingHandleDrag() {
  if (pendingHandleTimer) {
    clearTimeout(pendingHandleTimer)
    pendingHandleTimer = null
  }
  pendingHandleDrag = null
}

function resetDragState() {
  clearPendingHandleDrag()
  stopDragAutoScroll()
  dragSessionToken++
  isDragHandleTouching.value = false
  dragKind.value = ''
  dragSubGroupKey.value = ''
  dragFromIndex.value = -1
  dragOverIndex.value = -1
  dragGhostLabel.value = ''
  cachedDragRects = []
}

function measureDragItems(selector) {
  return new Promise((resolve) => {
    const query = instance?.proxy ? uni.createSelectorQuery().in(instance.proxy) : uni.createSelectorQuery()
    query.selectAll(selector).boundingClientRect()
    query.select('#cat-main-scroll').scrollOffset()
    query.select('#cat-main-scroll').boundingClientRect()
    query.exec((res) => {
      const rects = Array.isArray(res?.[0]) ? res[0] : []
      const scrollMeta = res?.[1]
      const scrollBox = res?.[2]
      if (scrollMeta) {
        if (Number.isFinite(Number(scrollMeta.scrollTop))) lastScrollTopPx = Math.max(0, Number(scrollMeta.scrollTop))
        if (Number.isFinite(Number(scrollMeta.scrollHeight)) && Number(scrollMeta.scrollHeight) > 0) {
          lastScrollHeightPx = Number(scrollMeta.scrollHeight)
        }
      }
      if (scrollBox && Number(scrollBox.height) > 0) {
        scrollViewportHeightPx = Number(scrollBox.height)
      }
      resolve(rects.map((r) => ({ left: r.left, right: r.right, top: r.top, bottom: r.bottom })))
    })
  })
}

function hitTestDragTarget(x, y) {
  if (!cachedDragRects.length) return
  let hitIdx = -1
  if (dragKind.value === 'group') {
    // 纵向列表：按中心 Y 就近匹配，拖动时即使滑到卡片间隙也能平滑切换落点
    for (let i = 0; i < cachedDragRects.length; i++) {
      const r = cachedDragRects[i]
      if (y >= r.top && y <= r.bottom) {
        hitIdx = i
        break
      }
    }
    if (hitIdx === -1) {
      let bestDist = Infinity
      for (let i = 0; i < cachedDragRects.length; i++) {
        const cy = (cachedDragRects[i].top + cachedDragRects[i].bottom) / 2
        const d = Math.abs(y - cy)
        if (d < bestDist) {
          bestDist = d
          hitIdx = i
        }
      }
    }
  } else {
    // 二级 6 列网格：先做精确命中，再在合理距离内做最近中心点回退（顺滑跨行/跨列）
    for (let i = 0; i < cachedDragRects.length; i++) {
      const r = cachedDragRects[i]
      if (x >= r.left && x <= r.right && y >= r.top && y <= r.bottom) {
        hitIdx = i
        break
      }
    }
    if (hitIdx === -1) {
      let bestDist = 56
      for (let i = 0; i < cachedDragRects.length; i++) {
        const r = cachedDragRects[i]
        const cx = (r.left + r.right) / 2
        const cy = (r.top + r.bottom) / 2
        const d = Math.hypot(x - cx, y - cy)
        if (d < bestDist) {
          bestDist = d
          hitIdx = i
        }
      }
    }
  }
  if (hitIdx !== -1 && hitIdx !== dragOverIndex.value) {
    dragOverIndex.value = hitIdx
    triggerHaptic('light')
  }
}

function updateDragEdgeAutoScroll(y) {
  if (!dragActive.value) {
    stopDragAutoScroll()
    return
  }
  const topZone = statusBarHeight.value + navHeight.value + 110
  const bottomLimit = windowHeightPx - 120
  let step = 0
  if (y < topZone) {
    const ratio = Math.min(1, Math.max(0, (topZone - y) / 96))
    step = -(5 + Math.round(ratio * 10))
  } else if (y > bottomLimit) {
    const ratio = Math.min(1, Math.max(0, (y - bottomLimit) / 96))
    step = 5 + Math.round(ratio * 10)
  }
  dragAutoScrollStepPx = step
  if (step === 0) {
    stopDragAutoScroll()
    return
  }
  if (!dragAutoScrollTimer) {
    catScrollAnimated.value = false
    dragAutoScrollTimer = setInterval(() => {
      if (!dragActive.value || !dragAutoScrollStepPx) {
        stopDragAutoScroll()
        return
      }
      const maxScroll = lastScrollHeightPx > scrollViewportHeightPx
        ? Math.max(0, lastScrollHeightPx - scrollViewportHeightPx)
        : Math.max(0, lastScrollTopPx + 400)
      const nextTop = Math.max(0, Math.min(maxScroll, Math.round(lastScrollTopPx + dragAutoScrollStepPx)))
      const actualDelta = nextTop - lastScrollTopPx
      if (Math.abs(actualDelta) < 1) return
      lastScrollTopPx = nextTop
      catScrollTop.value = nextTop
      for (let i = 0; i < cachedDragRects.length; i++) {
        cachedDragRects[i].top -= actualDelta
        cachedDragRects[i].bottom -= actualDelta
      }
      hitTestDragTarget(dragPointerX, dragPointerY)
    }, DRAG_EDGE_SCROLL_INTERVAL_MS)
  }
}

async function activateDrag(meta, touch) {
  const token = ++dragSessionToken
  isDragHandleTouching.value = true
  dragKind.value = meta.kind
  dragSubGroupKey.value = meta.groupKey || ''
  dragFromIndex.value = meta.idx
  dragOverIndex.value = meta.idx
  dragGhostLabel.value = meta.label || ''
  if (touch) {
    dragPointerX = touch.clientX
    dragPointerY = touch.clientY
    dragGhostX.value = Math.round(Math.max(12, touch.clientX - 64))
    dragGhostY.value = Math.round(Math.max(54, touch.clientY - 34))
  }
  triggerHaptic('medium')
  const selector = meta.kind === 'group' ? '.cat-group-item' : `.sub-drag-g-${meta.groupIdx}`
  const rects = await measureDragItems(selector)
  if (token !== dragSessionToken || dragFromIndex.value !== meta.idx || dragKind.value !== meta.kind) return
  cachedDragRects = rects
}

function beginPendingHandleDrag(meta, event) {
  if (!sortMode.value) return
  const touch = event?.touches?.[0] || event?.changedTouches?.[0]
  clearPendingHandleDrag()
  isDragHandleTouching.value = true
  pendingHandleDrag = {
    meta,
    startX: touch?.clientX || 0,
    startY: touch?.clientY || 0,
    touch,
    started: false
  }
  pendingHandleTimer = setTimeout(() => {
    if (pendingHandleDrag && !pendingHandleDrag.started) {
      pendingHandleDrag.started = true
      activateDrag(pendingHandleDrag.meta, pendingHandleDrag.touch)
    }
  }, 110)
}

function onGroupDragTouchStart(gIdx, grp, event) {
  beginPendingHandleDrag({ kind: 'group', idx: gIdx, label: grp?.name || '大类' }, event)
}

function onSubDragTouchStart(groupKey, groupIdx, sIdx, sub, event) {
  beginPendingHandleDrag({ kind: 'sub', groupKey, groupIdx, idx: sIdx, label: sub?.name || '子类' }, event)
}

function onDragTouchMove(event) {
  const touch = event?.touches?.[0]
  if (pendingHandleDrag && !pendingHandleDrag.started && touch) {
    const dx = Math.abs(touch.clientX - pendingHandleDrag.startX)
    const dy = Math.abs(touch.clientY - pendingHandleDrag.startY)
    pendingHandleDrag.touch = touch
    if (dx > 6 || dy > 6) {
      if (pendingHandleTimer) {
        clearTimeout(pendingHandleTimer)
        pendingHandleTimer = null
      }
      pendingHandleDrag.started = true
      activateDrag(pendingHandleDrag.meta, touch)
    }
  }
  if (!dragActive.value || !touch) return
  const now = Date.now()
  if (now - lastDragMoveAt < DRAG_MOVE_THROTTLE_MS) return
  lastDragMoveAt = now

  const x = touch.clientX
  const y = touch.clientY
  dragPointerX = x
  dragPointerY = y
  const nextX = Math.round(Math.max(12, x - 64))
  const nextY = Math.round(Math.max(54, y - 34))
  if (Math.abs(nextX - dragGhostX.value) >= 2 || Math.abs(nextY - dragGhostY.value) >= 2) {
    dragGhostX.value = nextX
    dragGhostY.value = nextY
  }
  updateDragEdgeAutoScroll(y)
  hitTestDragTarget(x, y)
}

function commitGroupReorder(fromIdx, toIdx) {
  const listRef = activeType.value === 'INCOME' ? rawIncomeGroups : rawExpenseGroups
  const visible = listRef.value.filter((g) => !g.hidden)
  if (fromIdx < 0 || toIdx < 0 || fromIdx >= visible.length || toIdx >= visible.length || fromIdx === toIdx) return
  const next = [...visible]
  const [moved] = next.splice(fromIdx, 1)
  next.splice(toIdx, 0, moved)
  const hiddenOnes = listRef.value.filter((g) => g.hidden)
  listRef.value = [...next, ...hiddenOnes]
  dirtyGroupOrder.value = true
}

function commitSubReorder(groupKey, fromIdx, toIdx) {
  const listRef = activeType.value === 'INCOME' ? rawIncomeItems : rawExpenseItems
  const siblings = listRef.value.filter((i) => !i.hidden && i.parentKey === groupKey)
  if (fromIdx < 0 || toIdx < 0 || fromIdx >= siblings.length || toIdx >= siblings.length || fromIdx === toIdx) return
  const next = [...siblings]
  const [moved] = next.splice(fromIdx, 1)
  next.splice(toIdx, 0, moved)
  const others = listRef.value.filter((i) => i.hidden || i.parentKey !== groupKey)
  listRef.value = [...others, ...next]
  const nextDirty = new Set(dirtySubGroupKeys.value)
  nextDirty.add(groupKey)
  dirtySubGroupKeys.value = nextDirty
}

function onDragTouchEnd() {
  const wasActive = dragActive.value
  const kind = dragKind.value
  const from = dragFromIndex.value
  const to = dragOverIndex.value
  const groupKey = dragSubGroupKey.value
  resetDragState()
  if (wasActive && from !== -1 && to !== -1 && from !== to) {
    if (kind === 'group') {
      commitGroupReorder(from, to)
    } else if (kind === 'sub' && groupKey) {
      commitSubReorder(groupKey, from, to)
    }
    triggerHaptic('light')
  }
}

async function toggleSortMode() {
  resetDragState()
  if (!sortMode.value) {
    sortMode.value = true
    dirtyGroupOrder.value = false
    dirtySubGroupKeys.value = new Set()
    return
  }
  await savePendingReorder()
  sortMode.value = false
}

async function savePendingReorder() {
  if (!dirtyGroupOrder.value && dirtySubGroupKeys.value.size === 0) return
  savingSort.value = true
  try {
    if (dirtyGroupOrder.value) {
      await api.ledger.reorderCategories({
        bookId: activeBookId.value,
        type: activeType.value,
        level: 'GROUP',
        keys: activeGroups.value.map((g) => g.key)
      })
    }
    for (const gk of dirtySubGroupKeys.value) {
      const keys = childrenOfGroup(gk).map((s) => s.key)
      if (keys.length) {
        await api.ledger.reorderCategories({
          bookId: activeBookId.value,
          type: activeType.value,
          level: 'CATEGORY',
          parentKey: gk,
          keys
        })
      }
    }
    dirtyGroupOrder.value = false
    dirtySubGroupKeys.value = new Set()
    uni.showToast({ title: '排序已保存', icon: 'success' })
    await loadCategories()
  } catch (e) {
    uni.showToast({ title: e?.message || '保存排序失败', icon: 'none' })
  } finally {
    savingSort.value = false
  }
}

// ==================== 大类 & 子类增删改 ====================
function openGroupMenu(grp) {
  const actions = ['编辑名称与图标', '在该大类下新建子类']
  const actionIds = ['edit', 'add_sub']
  if (!grp.custom && grp.overridden) {
    actions.push('恢复系统默认')
    actionIds.push('restore')
  }
  if (!isFallbackKey(grp.key)) {
    actions.push(grp.custom ? '删除该大类' : '删除（隐藏）该大类')
    actionIds.push('delete')
  }
  uni.showActionSheet({
    itemList: actions,
    success: ({ tapIndex }) => {
      const act = actionIds[tapIndex]
      if (act === 'edit') openEditSheet(grp, 'GROUP')
      else if (act === 'add_sub') openCreateSheet('CATEGORY', grp.key)
      else if (act === 'restore') handleRestore(grp)
      else if (act === 'delete') confirmDeleteGroup(grp)
    }
  })
}

function onSubItemTap(sub, grp) {
  if (sortMode.value) return
  openEditSheet(sub, 'CATEGORY', grp.key)
}

const PARENT_KEY_TO_LIBRARY_SECTION = {
  cat_food: 'food',
  cat_beauty: 'beauty',
  cat_life: 'life',
  cat_housing: 'home',
  cat_shopping: 'shopping',
  cat_travel: 'travel',
  cat_leisure: 'leisure',
  cat_social: 'social',
  cat_trip: 'trip',
  cat_medical: 'medical',
  cat_education: 'education',
  cat_pet: 'pet',
  cat_finance: 'income',
  cat_other_expense: 'other',
  cat_work_income: 'income',
  cat_asset_income: 'income',
  cat_social_income: 'income',
  cat_other_income: 'income'
}

function inferLibrarySectionForGroup(parentKey, groupName = '', type = 'EXPENSE') {
  if (String(type || '').toUpperCase() === 'INCOME') return 'income'
  const k = String(parentKey || '').trim().toLowerCase()
  if (PARENT_KEY_TO_LIBRARY_SECTION[k]) return PARENT_KEY_TO_LIBRARY_SECTION[k]
  const n = String(groupName || '')
  if (/餐饮|美食|吃|喝|饭/.test(n)) return 'food'
  if (/美妆|护肤|美容/.test(n)) return 'beauty'
  if (/交通|出行|通勤/.test(n)) return 'travel'
  if (/车|养车/.test(n)) return 'car'
  if (/日常|居家|日用|住房|水电/.test(n)) return 'life'
  if (/装修|家电|家具/.test(n)) return 'home'
  if (/购物|服饰|鞋|包/.test(n)) return 'shopping'
  if (/数码|电子|AI|电脑|手机/.test(n)) return 'digital'
  if (/娱乐|休闲|运动|游戏/.test(n)) return 'leisure'
  if (/旅|出差|酒店/.test(n)) return 'trip'
  if (/社交|人情|家人|恋爱/.test(n)) return 'social'
  if (/宠|猫|狗/.test(n)) return 'pet'
  if (/育儿|母婴|宝/.test(n)) return 'baby'
  if (/医|健康|药/.test(n)) return 'medical'
  if (/学|教育|书|课/.test(n)) return 'education'
  return 'default'
}

const editorCurrentParentGroup = computed(() =>
  activeGroups.value.find((g) => g.key === editorForm.value.parentKey) || null
)

const editorLibrarySectionKey = computed(() => {
  if (activeType.value === 'INCOME') return 'income'
  if (editorForm.value.level === 'GROUP') return 'default'
  return inferLibrarySectionForGroup(
    editorForm.value.parentKey,
    editorCurrentParentGroup.value?.name || '',
    activeType.value
  )
})

function onEditorNameManualInput() {
  editorNameAutoFilled.value = false
}

function clearEditorName() {
  editorForm.value.name = ''
  editorNameAutoFilled.value = false
}

function switchEditorLevel(level) {
  if (editorForm.value.level === level) return
  editorForm.value.level = level
  if (level === 'CATEGORY') {
    if (!editorForm.value.parentKey && activeGroups.value.length > 0) {
      editorForm.value.parentKey = activeGroups.value[0].key
    }
    centerEditorParentChip(editorForm.value.parentKey)
  }
}

function onEditorParentScroll(e) {
  const sl = Number(e?.detail?.scrollLeft)
  if (Number.isFinite(sl)) lastEditorParentScrollLeftPx = Math.max(0, sl)
}

function selectEditorParent(groupKey) {
  editorForm.value.parentKey = groupKey
  if (!editorParentsExpanded.value) {
    centerEditorParentChip(groupKey)
  }
}

function centerEditorParentChip(targetKey = editorForm.value.parentKey) {
  if (!targetKey || !instance?.proxy || editorParentsExpanded.value || editorParentLocked.value) return
  nextTick(() => {
    setTimeout(() => {
      try {
        const query = uni.createSelectorQuery().in(instance.proxy)
        query.select('#editor-parent-scroll').boundingClientRect()
        query.select('#editor-parent-scroll').scrollOffset()
        query.select(`#editor-parent-chip-${targetKey}`).boundingClientRect()
        query.exec((res) => {
          const scrollRect = res?.[0]
          const scrollOffset = res?.[1]
          const chipRect = res?.[2]
          if (!scrollRect?.width || !chipRect?.width) return
          const curLeft = Number.isFinite(Number(scrollOffset?.scrollLeft))
            ? Number(scrollOffset.scrollLeft)
            : lastEditorParentScrollLeftPx
          const chipCenterInContent = curLeft + (chipRect.left - scrollRect.left) + chipRect.width / 2
          const targetLeft = Math.max(0, Math.round(chipCenterInContent - scrollRect.width / 2))
          if (Math.abs(targetLeft - curLeft) < 2) return
          editorParentScrollLeft.value = curLeft
          nextTick(() => {
            editorParentScrollLeft.value = targetLeft
            lastEditorParentScrollLeftPx = targetLeft
          })
        })
      } catch (_) {}
    }, 50)
  })
}

function openCreateSheet(level = 'CATEGORY', presetParentKey = '') {
  editorMode.value = 'create'
  iconGroupFilter.value = 'all'
  editorParentLocked.value = Boolean(level === 'CATEGORY' && presetParentKey)
  editorParentsExpanded.value = false
  editorParentScrollLeft.value = 0
  lastEditorParentScrollLeftPx = 0
  editorNameAutoFilled.value = false
  const defaultParent = presetParentKey || activeGroups.value[0]?.key || (activeType.value === 'INCOME' ? 'cat_work_income' : 'cat_food')
  editorForm.value = {
    key: '',
    level,
    name: '',
    parentKey: defaultParent,
    iconName: activeType.value === 'INCOME' ? 'cat_other_income' : 'cat_other_expense',
    color: '#ff6b9d',
    bgColor: '#fff0f6',
    iconUrl: '',
    clearIconUrl: false,
    hasPickedIcon: false,
    custom: true,
    overridden: false
  }
  editorVisible.value = true
  if (level === 'CATEGORY' && !editorParentLocked.value) {
    centerEditorParentChip(defaultParent)
  }
}

function openEditSheet(item, level, fallbackParentKey = '') {
  editorMode.value = 'edit'
  iconGroupFilter.value = 'all'
  editorParentLocked.value = false
  editorParentsExpanded.value = false
  editorParentScrollLeft.value = 0
  lastEditorParentScrollLeftPx = 0
  editorNameAutoFilled.value = false
  const vis = getCategoryVisual(item.key, [...activeItems.value, ...activeGroups.value])
  const normalizedKey = String(item.key || '').trim().toLowerCase()
  const personalIconUrl = categorySkin.value?.customIcons?.[normalizedKey] || ''
  const resolvedParent = level === 'CATEGORY' ? (item.parentKey || fallbackParentKey || activeGroups.value[0]?.key || '') : ''
  editorForm.value = {
    key: item.key,
    level,
    name: item.name || '',
    parentKey: resolvedParent,
    iconName: item.iconName || vis.icon || 'cat_other_expense',
    color: item.color || vis.color || '#ff6b9d',
    bgColor: item.bgColor || vis.bg || '#fff0f6',
    iconUrl: item.iconUrl || personalIconUrl || '',
    clearIconUrl: false,
    hasPickedIcon: true,
    custom: Boolean(item.custom),
    overridden: Boolean(item.overridden)
  }
  editorVisible.value = true
  if (level === 'CATEGORY' && resolvedParent) {
    centerEditorParentChip(resolvedParent)
  }
}

function openIconLibraryForEditor() {
  iconLibraryTarget.value = 'editor'
  iconLibraryVisible.value = true
}

function openIconLibraryForSkinDiy() {
  iconLibraryTarget.value = 'skinDiy'
  iconLibraryVisible.value = true
}

async function onSelectFromIconLibrary(payload) {
  if (!payload) return
  if (iconLibraryTarget.value === 'skinDiy') {
    if (payload.iconUrl) {
      await pickStickerForTarget(payload.iconUrl)
    }
    return
  }
  if (payload.iconId) {
    editorForm.value.iconName = payload.iconId
  }
  if (payload.iconUrl) {
    editorForm.value.iconUrl = payload.iconUrl
    editorForm.value.clearIconUrl = false
  }
  editorForm.value.hasPickedIcon = true
  // 新建模式下若用户尚未手动输入名称（或仍是自动带入的），点选类目库图标后自动更新分类名
  const curName = String(editorForm.value.name || '').trim()
  if (editorMode.value === 'create' && (!curName || editorNameAutoFilled.value) && payload.label) {
    editorForm.value.name = String(payload.label).slice(0, 12)
    editorNameAutoFilled.value = true
  }
}

const editorPreviewSkin = computed(() => {
  const baseSkin = normalizeCategorySkin(categorySkin.value)
  const targetKey = String(editorForm.value.key || editorForm.value.iconName || 'cat_other_expense').trim().toLowerCase()
  const nextCustomIcons = { ...(baseSkin.customIcons || {}) }
  if (editorForm.value.iconUrl) {
    nextCustomIcons[targetKey] = editorForm.value.iconUrl
  } else {
    delete nextCustomIcons[targetKey]
  }
  return {
    ...baseSkin,
    customIcons: nextCustomIcons
  }
})

async function savePersonalCustomIcon(key, url) {
  const normalizedKey = String(key || '').trim().toLowerCase()
  if (!normalizedKey) return true
  const nextIcons = { ...(categorySkin.value?.customIcons || {}) }
  const cleanUrl = String(url || '').trim()
  if (cleanUrl) {
    nextIcons[normalizedKey] = cleanUrl
  } else {
    delete nextIcons[normalizedKey]
  }
  const next = normalizeCategorySkin({
    ...categorySkin.value,
    customIcons: nextIcons
  })
  return persistCategorySkin(next, '')
}

function closeEditor() {
  editorVisible.value = false
}

function pickEditorColor(c) {
  editorForm.value.color = c.color
  editorForm.value.bgColor = c.bg
}

function clearEditorIconUrl() {
  editorForm.value.iconUrl = ''
  editorForm.value.clearIconUrl = true
}

async function pickEditorIconImage() {
  if (uploadingIcon.value) return
  uni.chooseImage({
    count: 1,
    sizeType: ['compressed'],
    sourceType: ['album', 'camera'],
    success: async (res) => {
      const path = res?.tempFilePaths?.[0]
      if (!path) return
      uploadingIcon.value = true
      try {
        const uploaded = await uploadImageWithCompress(path, {
          folder: 'category-icons',
          maxWidth: 240,
          maxHeight: 240,
          quality: 84,
          needCompress: true
        })
        const url = typeof uploaded === 'string' ? uploaded : (uploaded?.fileID || uploaded?.url || '')
        if (url) {
          editorForm.value.iconUrl = url
          editorForm.value.clearIconUrl = false
          editorForm.value.hasPickedIcon = true
        }
      } catch (e) {
        uni.showToast({ title: e?.message || '图片上传失败', icon: 'none' })
      } finally {
        uploadingIcon.value = false
      }
    }
  })
}

async function submitEditor() {
  if (savingEditor.value) return
  const cleanName = String(editorForm.value.name || '').trim()
  if (!cleanName) {
    uni.showToast({ title: '请填写分类名称', icon: 'none' })
    return
  }
  savingEditor.value = true
  try {
    const nextUrl = editorForm.value.clearIconUrl ? '' : String(editorForm.value.iconUrl || '').trim()
    if (editorMode.value === 'create') {
      await api.ledger.createCustomCategory({
        bookId: activeBookId.value,
        type: activeType.value,
        level: editorForm.value.level,
        name: cleanName,
        parentKey: editorForm.value.level === 'CATEGORY' ? editorForm.value.parentKey : null,
        iconName: editorForm.value.iconName || 'cat_other_expense',
        color: editorForm.value.color,
        bgColor: editorForm.value.bgColor,
        iconUrl: nextUrl || null
      })
      uni.showToast({ title: '已新增分类', icon: 'success' })
    } else {
      await api.ledger.updateCategory(editorForm.value.key, {
        bookId: activeBookId.value,
        type: activeType.value,
        level: editorForm.value.level,
        name: cleanName,
        parentKey: editorForm.value.level === 'CATEGORY' ? editorForm.value.parentKey : null,
        iconName: editorForm.value.iconName || 'cat_other_expense',
        color: editorForm.value.color,
        bgColor: editorForm.value.bgColor,
        iconUrl: nextUrl || null,
        clearIconUrl: Boolean(editorForm.value.clearIconUrl)
      })
      const targetKey = String(editorForm.value.key || '').trim().toLowerCase()
      if (targetKey && categorySkin.value?.customIcons?.[targetKey] && editorForm.value.clearIconUrl) {
        await savePersonalCustomIcon(targetKey, '')
      }
      uni.showToast({ title: '已保存修改', icon: 'success' })
    }
    editorVisible.value = false
    await loadCategories()
  } catch (e) {
    uni.showToast({ title: e?.message || '保存失败', icon: 'none' })
  } finally {
    savingEditor.value = false
  }
}

function confirmDeleteGroup(grp) {
  const childCount = childrenOfGroup(grp.key).length
  if (childCount > 0) {
    uni.showActionSheet({
      alertText: `「${grp.name}」下有 ${childCount} 个子类，删除方式：`,
      itemList: ['保留子类并移入「其他」', '连同子类一起删除/隐藏'],
      success: async ({ tapIndex }) => {
        await executeDelete(grp.key, tapIndex === 0)
      }
    })
    return
  }
  uni.showModal({
    title: grp.custom ? `删除「${grp.name}」？` : `隐藏内置大类「${grp.name}」？`,
    content: grp.custom ? '历史账单不受影响。' : '历史账单不受影响，之后可在底部「系统分类」随时一键恢复。',
    confirmColor: '#e11d48',
    success: async ({ confirm }) => {
      if (confirm) await executeDelete(grp.key, true)
    }
  })
}

function confirmDeleteFromEditor() {
  const key = editorForm.value.key
  const name = editorForm.value.name
  const isCustom = editorForm.value.custom
  if (editorForm.value.level === 'GROUP') {
    const grp = activeGroups.value.find((g) => g.key === key)
    if (grp) {
      editorVisible.value = false
      confirmDeleteGroup(grp)
      return
    }
  }
  uni.showModal({
    title: isCustom ? `删除「${name}」？` : `隐藏内置分类「${name}」？`,
    content: isCustom ? '历史账单记录会完整保留。' : '历史账单完整保留，随时可在「系统分类」一键恢复。',
    confirmColor: '#e11d48',
    success: async ({ confirm }) => {
      if (!confirm) return
      editorVisible.value = false
      await executeDelete(key, true)
    }
  })
}

async function executeDelete(key, migrateChildren = true) {
  try {
    await api.ledger.deleteCategory(key, {
      bookId: activeBookId.value,
      type: activeType.value,
      migrateChildren
    })
    uni.showToast({ title: '已删除', icon: 'success' })
    await loadCategories()
  } catch (e) {
    uni.showToast({ title: e?.message || '删除失败', icon: 'none' })
  }
}

async function restoreFromEditor() {
  editorVisible.value = false
  await handleRestore({ key: editorForm.value.key, name: editorForm.value.name })
}

async function handleRestore(item) {
  try {
    await api.ledger.restoreCategory(item.key, {
      bookId: activeBookId.value,
      type: activeType.value
    })
    uni.showToast({ title: '已恢复系统默认', icon: 'success' })
    await loadCategories()
  } catch (e) {
    uni.showToast({ title: e?.message || '恢复失败', icon: 'none' })
  }
}

// ==================== 类目皮肤切换与 DIY ====================
function buildPreviewPresetSkin(preset) {
  return normalizeCategorySkin({
    skinKey: preset.key,
    name: preset.name,
    renderMode: 'image',
    presetKey: preset.presetKey,
    accentColor: theme.value?.accentSolid || preset.previewAccent,
    isDark: Boolean(theme.value?.isDark)
  })
}

function isPresetSkinActive(presetKey) {
  return categorySkin.value?.skinKey === presetKey
}

function isMyThemeSkinActive(st) {
  const derived = buildCategorySkinForCustomTheme(st)
  return categorySkin.value?.skinKey === derived.skinKey
}

function isOfficialPackSkinActive(pack) {
  const derived = buildCategorySkinForOfficialPack(pack)
  return categorySkin.value?.skinKey === derived.skinKey || categorySkin.value?.sourceThemeKey === pack.key
}

async function persistCategorySkin(nextSkin, toastMsg = '已切换类目皮肤') {
  const prev = categorySkin.value
  const applied = setActiveCategorySkin(nextSkin)
  try {
    await api.auth.updateCategorySkin(serializeCategorySkin(applied))
    if (toastMsg) uni.showToast({ title: toastMsg, icon: 'success' })
    return true
  } catch (e) {
    setActiveCategorySkin(prev)
    uni.showToast({ title: e?.message || '皮肤同步失败', icon: 'none' })
    return false
  }
}

async function applyPresetSkin(preset) {
  const existingCustom = categorySkin.value?.customIcons || {}
  const next = normalizeCategorySkin({
    skinKey: preset.key,
    name: preset.name,
    sourceThemeKey: '',
    renderMode: 'image',
    presetKey: preset.presetKey,
    subMode: 'sticker',
    accentColor: theme.value?.accentSolid || preset.previewAccent,
    isDark: Boolean(theme.value?.isDark),
    customIcons: existingCustom
  })
  await persistCategorySkin(next, `已切换「${preset.name}」`)
}

function myThemeSkinSummary(st) {
  const skin = buildCategorySkinForCustomTheme(st)
  const itemCount = Object.keys(skin.itemIcons || {}).length
  const groupCount = Object.keys(skin.groupIcons || {}).length
  if (itemCount > 0 || groupCount > 0) {
    return itemCount > 0
      ? `专属图库 · ${groupCount}大类+${itemCount}子类图`
      : `专属图库 · ${groupCount}大类图`
  }
  return `默认彩绘类目图库 · ${skin.name || '默认彩绘'}`
}

async function applyMyThemeSkin(st) {
  const next = buildCategorySkinForCustomTheme(st)
  await persistCategorySkin(next, `已套用「${st.name}」类目皮肤`)
}

async function applyOfficialPackSkin(pack) {
  if (!isPackUnlocked(pack)) {
    uni.showModal({
      title: `解锁「${pack.name}」皮肤`,
      content: '该主题需先在外观主题商店解锁，解锁后即可使用整套主题与配套类目皮肤。',
      confirmText: '去主题商店',
      success: ({ confirm }) => {
        if (confirm) goThemeStore()
      }
    })
    return
  }
  const next = buildCategorySkinForOfficialPack(pack)
  await persistCategorySkin(next, `已套用「${pack.name}」皮肤`)
}

function openSkinOverrideSheet(item) {
  skinOverrideTarget.value = item
}

async function pickStickerForTarget(url) {
  if (!skinOverrideTarget.value || !url) return
  const key = skinOverrideTarget.value.key
  const next = normalizeCategorySkin({
    ...categorySkin.value,
    customIcons: {
      ...(categorySkin.value?.customIcons || {}),
      [key]: url
    }
  })
  await persistCategorySkin(next, '已更新图标')
  skinOverrideTarget.value = null
}

async function uploadCustomSkinIconForTarget() {
  if (!skinOverrideTarget.value || uploadingSkinIcon.value) return
  const targetKey = skinOverrideTarget.value.key
  uni.chooseImage({
    count: 1,
    sizeType: ['compressed'],
    sourceType: ['album', 'camera'],
    success: async (res) => {
      const path = res?.tempFilePaths?.[0]
      if (!path) return
      uploadingSkinIcon.value = true
      try {
        const uploaded = await uploadImageWithCompress(path, {
          folder: 'category-icons',
          maxWidth: 240,
          maxHeight: 240,
          quality: 84,
          needCompress: true
        })
        const url = typeof uploaded === 'string' ? uploaded : (uploaded?.fileID || uploaded?.url || '')
        if (url) {
          const next = normalizeCategorySkin({
            ...categorySkin.value,
            customIcons: {
              ...(categorySkin.value?.customIcons || {}),
              [targetKey]: url
            }
          })
          await persistCategorySkin(next, '已设为专属贴图')
          skinOverrideTarget.value = null
        }
      } catch (e) {
        uni.showToast({ title: e?.message || '上传失败', icon: 'none' })
      } finally {
        uploadingSkinIcon.value = false
      }
    }
  })
}

async function clearCustomSkinIconForTarget() {
  if (!skinOverrideTarget.value) return
  const nextIcons = { ...(categorySkin.value?.customIcons || {}) }
  delete nextIcons[skinOverrideTarget.value.key]
  const next = normalizeCategorySkin({
    ...categorySkin.value,
    customIcons: nextIcons
  })
  await persistCategorySkin(next, '已恢复默认图标')
  skinOverrideTarget.value = null
}

async function clearAllCustomSkinIcons() {
  uni.showModal({
    title: '清空单类目自定义贴图？',
    content: '将清除所有单类目上传的个性图片，恢复当前皮肤统一样式。',
    success: async ({ confirm }) => {
      if (!confirm) return
      const next = normalizeCategorySkin({
        ...categorySkin.value,
        customIcons: {}
      })
      await persistCategorySkin(next, '已清空单图覆盖')
    }
  })
}

onLoad((options) => {
  initNavMetrics()
  if (options?.bookId) activeBookId.value = Number(options.bookId) || null
  if (options?.type && ['EXPENSE', 'INCOME'].includes(String(options.type).toUpperCase())) {
    activeType.value = String(options.type).toUpperCase()
  }
  if (options?.tab && ['book', 'skin', 'system'].includes(String(options.tab))) {
    activeTab.value = String(options.tab)
  }
})

onShow(() => {
  syncChrome(false)
  trackEvent('page_view', { page: 'category' })
  loadBooksAndCategories()
  loadSkinSources()
})

onUnmounted(() => {
  resetDragState()
})
</script>

<style scoped lang="scss">
.cat-page {
  height: 100vh;
  overflow: hidden;
  background: var(--theme-bg, #f4f6f9);
  color: var(--theme-text-main, #1e293b);
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
}

.top-header-wrap {
  flex-shrink: 0;
  z-index: 20;
  background: var(--theme-bg, #f4f6f9);
  padding-bottom: 10rpx;
}

.top-nav-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-left: 24rpx;
  gap: 16rpx;
}

.nav-circle-btn {
  width: 68rpx;
  height: 68rpx;
  border-radius: 50%;
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.06));
  box-shadow: 0 4rpx 14rpx rgba(15, 23, 42, 0.06);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.type-seg-pill {
  display: flex;
  align-items: center;
  padding: 6rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.06));
  box-shadow: 0 4rpx 14rpx rgba(15, 23, 42, 0.06);
}

.type-seg-item {
  min-width: 112rpx;
  height: 54rpx;
  padding: 0 24rpx;
  border-radius: 999rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 27rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #64748b);
  transition: all 0.18s ease;
}

.type-seg-item.active {
  background: var(--theme-pill-bg, rgba(15, 23, 42, 0.07));
  color: var(--theme-text-main, #0f172a);
  font-weight: 700;
}

.nav-title-center {
  flex: 1;
  text-align: center;
}
.nav-title-txt {
  font-size: 32rpx;
  font-weight: 700;
  color: var(--theme-text-main, #0f172a);
}

.nav-sort-btn {
  height: 62rpx;
  padding: 0 24rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.06));
  box-shadow: 0 4rpx 14rpx rgba(15, 23, 42, 0.06);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 25rpx;
  font-weight: 600;
  color: var(--theme-text-main, #334155);
  flex-shrink: 0;
}

.nav-sort-btn.active {
  background: var(--theme-accent, #ff6b9d);
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
}

.nav-sort-placeholder {
  width: 68rpx;
  flex-shrink: 0;
}

.book-context-bar {
  padding: 10rpx 24rpx 4rpx;
}
.book-chips-scroll {
  width: 100%;
  white-space: nowrap;
}
.book-chips-row {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
}
.book-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.72));
  border: 1.5rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.08));
  font-size: 23rpx;
  font-weight: 500;
  color: var(--theme-text-sub, #64748b);
  opacity: 0.82;
  transition: all 0.18s ease;
}
.book-chip.active {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff5c93 100%));
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
  font-weight: 700;
  opacity: 1;
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.14);
}
.book-chip-dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  background: #22c55e;
  flex-shrink: 0;
}
.book-chip-dot.shared {
  background: var(--theme-accent-solid, #ff6b9d);
}
.book-chip.active .book-chip-dot,
.book-chip.active .book-chip-dot.shared {
  background: var(--theme-accent-text, #ffffff);
}
.book-chip-tag {
  font-size: 19rpx;
  color: var(--theme-accent-solid, #ff6b9d);
  opacity: 0.9;
}
.book-chip.active .book-chip-tag {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.22);
  color: var(--theme-accent-text, #ffffff);
  opacity: 1;
}

.sort-tip-bar {
  margin: 8rpx 24rpx 0;
  padding: 12rpx 18rpx;
  border-radius: 16rpx;
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.1));
}
.sort-tip-txt {
  font-size: 22rpx;
  color: var(--theme-badge-text, #d64580);
  line-height: 1.4;
}

.cat-scroll {
  flex: 1;
  height: 100%;
  min-height: 0;
  width: 100%;
  box-sizing: border-box;
}
.cat-scroll-inner {
  padding: 12rpx 24rpx 40rpx;
}

.loading-box {
  padding: 120rpx 0;
  text-align: center;
}
.loading-txt {
  font-size: 26rpx;
  color: var(--theme-text-muted, #94a3b8);
}

/* ==================== 一级大类手风琴卡片（对齐参考图） ==================== */
.group-list {
  display: flex;
  flex-direction: column;
  gap: 18rpx;
}

.cat-page.is-drag-locked .cat-scroll {
  touch-action: none;
}

.group-card {
  background: var(--theme-card-solid, #ffffff);
  border-radius: 28rpx;
  border: 1rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.04));
  box-shadow: var(--theme-card-shadow, 0 4rpx 18rpx rgba(15, 23, 42, 0.04));
  overflow: hidden;
  transition: transform 0.16s ease, opacity 0.16s ease, border-color 0.16s ease, box-shadow 0.16s ease;
}

.group-card.is-dragging {
  opacity: 0.42;
  border: 2rpx dashed var(--theme-accent-solid, #ff6b9d);
}

.group-card.is-drop-target {
  border: 2rpx solid var(--theme-accent-solid, #ff6b9d);
  box-shadow: 0 0 0 4rpx rgba(255, 107, 157, 0.14);
  transform: scale(0.99);
}

.group-card.is-hidden-card {
  opacity: 0.72;
}

.group-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 22rpx 24rpx;
}

.group-header-left {
  display: flex;
  align-items: center;
  gap: 16rpx;
  min-width: 0;
  flex: 1;
}

.group-arrow {
  width: 40rpx;
  height: 40rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.2s ease;
  flex-shrink: 0;
}
.group-arrow.open {
  transform: rotate(90deg);
}

.group-title-wrap {
  display: flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
}

.group-name {
  font-size: 30rpx;
  font-weight: 700;
  color: var(--theme-text-main, #0f172a);
}

.mini-origin-tag {
  font-size: 18rpx;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  font-weight: 600;
}
.mini-origin-tag.custom {
  background: rgba(255, 107, 157, 0.14);
  color: #db2777;
}
.mini-origin-tag.edited {
  background: rgba(245, 158, 11, 0.14);
  color: #b45309;
}

.group-header-right {
  display: flex;
  align-items: center;
  gap: 14rpx;
  flex-shrink: 0;
}

.group-count {
  font-size: 26rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #94a3b8);
}

.group-more-btn {
  width: 52rpx;
  height: 52rpx;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
}
.group-more-dots {
  font-size: 32rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #64748b);
  line-height: 1;
}

.group-drag-handle {
  width: 64rpx;
  height: 64rpx;
  border-radius: 20rpx;
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.12));
  border: 1rpx solid var(--theme-card-border, rgba(255, 107, 157, 0.2));
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.group-drag-handle.active {
  background: var(--theme-accent, #ff6b9d);
  border-color: transparent;
}

.drag-capture-layer {
  position: fixed;
  inset: 0;
  z-index: 1180;
  background: transparent;
}

.cat-drag-ghost {
  position: fixed;
  left: 0;
  top: 0;
  z-index: 1200;
  pointer-events: none;
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 14rpx 24rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 25rpx;
  font-weight: 800;
  box-shadow: 0 12rpx 28rpx rgba(15, 23, 42, 0.24);
  will-change: transform;
}
.cat-drag-ghost-txt {
  color: var(--theme-accent-text, #ffffff);
  font-size: 25rpx;
  font-weight: 800;
  white-space: nowrap;
}

/* ==================== 6 列清晰子类网格（零截断） ==================== */
.sub-grid-wrap {
  padding: 4rpx 18rpx 26rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.04));
}

.sub-grid-6 {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  column-gap: 6rpx;
  row-gap: 20rpx;
  padding-top: 18rpx;
}

.sub-cell {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8rpx;
  padding: 6rpx 2rpx;
  border-radius: 18rpx;
  border: 2rpx solid transparent;
  transition: transform 0.14s ease, opacity 0.14s ease, border-color 0.14s ease, background 0.14s ease;
}

.sub-cell.is-sortable {
  background: var(--theme-surface-soft, rgba(15, 23, 42, 0.025));
}

.sub-cell.is-dragging {
  opacity: 0.35;
  border-color: var(--theme-accent-solid, #ff6b9d);
  border-style: dashed;
}

.sub-cell.is-drop-target {
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.14));
  border-color: var(--theme-accent-solid, #ff6b9d);
  transform: scale(1.04);
}

.sub-drag-badge {
  position: absolute;
  top: -6rpx;
  right: -6rpx;
  width: 30rpx;
  height: 30rpx;
  border-radius: 50%;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.1));
  box-shadow: 0 2rpx 8rpx rgba(15, 23, 42, 0.12);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 2;
}

.sub-sort-touch-overlay {
  position: absolute;
  inset: 0;
  z-index: 4;
}

.sub-ic-wrap {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
}

.sub-dot-custom {
  position: absolute;
  top: 0;
  right: 0;
  width: 14rpx;
  height: 14rpx;
  border-radius: 50%;
  background: var(--theme-accent-solid, #ff6b9d);
  border: 2rpx solid var(--theme-card-solid, #ffffff);
}

.sub-dot-diy {
  position: absolute;
  bottom: -2rpx;
  right: -2rpx;
  padding: 0 6rpx;
  height: 24rpx;
  border-radius: 999rpx;
  background: var(--theme-accent-solid, #ff6b9d);
  color: #ffffff;
  font-size: 16rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}

.sub-name {
  font-size: 20rpx;
  line-height: 1.28;
  text-align: center;
  color: var(--theme-text-main, #334155);
  word-break: break-all;
  max-width: 100%;
}

.sub-sort-bar {
  display: flex;
  align-items: center;
  gap: 10rpx;
  margin-top: 2rpx;
}
.sub-sort-arrow {
  width: 34rpx;
  height: 30rpx;
  border-radius: 8rpx;
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-accent-solid, #ff6b9d);
  font-size: 24rpx;
  font-weight: 800;
  text-align: center;
  line-height: 28rpx;
  box-shadow: 0 2rpx 6rpx rgba(15, 23, 42, 0.08);
}
.sub-sort-arrow.disabled {
  opacity: 0.3;
}

.sub-add-circle {
  width: 74rpx;
  height: 74rpx;
  border-radius: 50%;
  border: 2rpx dashed var(--theme-text-muted, #cbd5e1);
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--theme-pill-bg, rgba(15, 23, 42, 0.02));
}
.sub-add-plus {
  font-size: 36rpx;
  font-weight: 500;
  color: var(--theme-text-muted, #94a3b8);
  line-height: 1;
}
.add-label {
  color: var(--theme-text-muted, #94a3b8);
}

/* ==================== Tab 2：类目皮肤 ==================== */
.skin-hero-card {
  background: var(--theme-card-solid, #ffffff);
  border-radius: 28rpx;
  padding: 26rpx;
  box-shadow: var(--theme-card-shadow, 0 6rpx 22rpx rgba(15, 23, 42, 0.05));
  margin-bottom: 24rpx;
}
.skin-hero-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16rpx;
}
.skin-hero-title-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.skin-hero-title {
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #0f172a);
}
.skin-hero-badge {
  font-size: 20rpx;
  font-weight: 600;
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.14));
  color: var(--theme-badge-text, #d64580);
}
.skin-hero-sub {
  display: block;
  margin-top: 8rpx;
  font-size: 22rpx;
  line-height: 1.45;
  color: var(--theme-text-sub, #64748b);
}
.skin-go-theme-btn {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-pill-bg, rgba(15, 23, 42, 0.05));
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-accent-solid, #ff6b9d);
  white-space: nowrap;
  flex-shrink: 0;
}

.skin-preview-grid-6 {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 8rpx;
  margin-top: 24rpx;
  padding: 18rpx 8rpx;
  border-radius: 20rpx;
  background: var(--theme-bg, #f8fafc);
}
.skin-preview-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8rpx;
}
.skin-preview-label {
  font-size: 19rpx;
  color: var(--theme-text-sub, #475569);
  text-align: center;
  word-break: break-all;
}
.skin-hero-foot {
  margin-top: 14rpx;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}
.skin-diy-hint {
  font-size: 20rpx;
  color: var(--theme-text-muted, #94a3b8);
  flex: 1;
}
.skin-clear-diy {
  font-size: 21rpx;
  font-weight: 600;
  color: #e11d48;
  white-space: nowrap;
}

.skin-section {
  margin-bottom: 26rpx;
}
.skin-sec-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin-bottom: 14rpx;
  padding: 0 4rpx;
}
.skin-sec-title {
  font-size: 28rpx;
  font-weight: 700;
  color: var(--theme-text-main, #0f172a);
}
.skin-sec-sub {
  font-size: 21rpx;
  color: var(--theme-text-muted, #94a3b8);
}

.skin-preset-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.skin-card {
  background: var(--theme-card-solid, #ffffff);
  border-radius: 24rpx;
  padding: 20rpx 22rpx;
  border: 2rpx solid transparent;
  box-shadow: var(--theme-card-shadow, 0 4rpx 14rpx rgba(15, 23, 42, 0.04));
  display: flex;
  align-items: center;
  gap: 16rpx;
}
.skin-card.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.skin-card.locked {
  opacity: 0.85;
}
.skin-card-icons {
  display: flex;
  align-items: center;
  gap: 8rpx;
  flex-shrink: 0;
}
.skin-card-copy {
  flex: 1;
  min-width: 0;
}
.skin-card-title-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.skin-card-name {
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #0f172a);
}
.skin-lock-tag {
  font-size: 18rpx;
  padding: 2rpx 8rpx;
  border-radius: 8rpx;
  background: rgba(245, 158, 11, 0.16);
  color: #b45309;
  font-weight: 600;
}
.skin-card-desc {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: var(--theme-text-sub, #64748b);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.skin-card-action {
  flex-shrink: 0;
}
.skin-using-pill {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 22rpx;
  font-weight: 700;
}
.skin-use-pill {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-pill-bg, rgba(15, 23, 42, 0.06));
  color: var(--theme-text-main, #334155);
  font-size: 22rpx;
  font-weight: 600;
}
.skin-lock-pill {
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(245, 158, 11, 0.14);
  color: #b45309;
  font-size: 21rpx;
  font-weight: 600;
}

.skin-diy-grid-6 {
  background: var(--theme-card-solid, #ffffff);
  border-radius: 24rpx;
  padding: 22rpx 14rpx;
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  column-gap: 6rpx;
  row-gap: 18rpx;
}

/* ==================== Tab 3：系统分类 ==================== */
.sys-intro-card {
  background: var(--theme-card-solid, #ffffff);
  border-radius: 24rpx;
  padding: 22rpx 24rpx;
  margin-bottom: 18rpx;
}
.sys-intro-title {
  display: block;
  font-size: 28rpx;
  font-weight: 700;
  color: var(--theme-text-main, #0f172a);
}
.sys-intro-desc {
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  line-height: 1.5;
  color: var(--theme-text-sub, #64748b);
}
.status-pill {
  font-size: 18rpx;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  font-weight: 600;
}
.status-pill.active {
  background: rgba(34, 197, 94, 0.12);
  color: #15803d;
}
.status-pill.edited {
  background: rgba(245, 158, 11, 0.15);
  color: #b45309;
}
.status-pill.hidden {
  background: rgba(225, 29, 72, 0.12);
  color: #e11d48;
}
.restore-pill {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.14));
  color: var(--theme-badge-text, #d64580);
  font-size: 22rpx;
  font-weight: 700;
}
.restore-pill.small {
  padding: 6rpx 16rpx;
  font-size: 21rpx;
}
.sys-sub-list {
  border-top: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.05));
  padding: 8rpx 22rpx 16rpx;
}
.sys-sub-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12rpx 0;
  border-bottom: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.04));
}
.sys-sub-row:last-child {
  border-bottom: none;
}
.sys-sub-row.hidden {
  opacity: 0.68;
}
.sys-sub-left {
  display: flex;
  align-items: center;
  gap: 14rpx;
}
.sys-sub-name {
  font-size: 26rpx;
  font-weight: 600;
  color: var(--theme-text-main, #1e293b);
}
.sys-sub-ok {
  font-size: 22rpx;
  color: var(--theme-text-muted, #94a3b8);
}

.bottom-safe-spacer {
  height: calc(160rpx + env(safe-area-inset-bottom));
}

/* ==================== 底部悬浮毛玻璃胶囊栏 + 圆形 + FAB（对齐参考图） ==================== */
.floating-dock-wrap {
  position: fixed;
  left: 28rpx;
  right: 28rpx;
  bottom: calc(28rpx + env(safe-area-inset-bottom));
  z-index: 30;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18rpx;
  pointer-events: none;
}

.floating-tab-pill {
  flex: 1;
  height: 108rpx;
  padding: 8rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.94));
  border: 1rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.06));
  box-shadow: 0 12rpx 32rpx rgba(15, 23, 42, 0.12);
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  align-items: center;
  pointer-events: auto;
}

.dock-tab {
  height: 92rpx;
  border-radius: 999rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4rpx;
}
.dock-tab.active {
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.12));
}
.dock-tab-txt {
  font-size: 20rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #64748b);
}
.dock-tab.active .dock-tab-txt {
  color: var(--theme-accent-solid, #ff6b9d);
  font-weight: 700;
}

.floating-add-fab {
  width: 108rpx;
  height: 108rpx;
  border-radius: 50%;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff5c93 100%));
  box-shadow: 0 12rpx 28rpx rgba(255, 92, 147, 0.32);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  pointer-events: auto;
}

/* ==================== 弹窗样式 ==================== */
.modal-mask {
  position: fixed;
  inset: 0;
  z-index: 80;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.modal-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
}
.modal-sheet {
  position: relative;
  z-index: 1;
  background: var(--theme-card-solid, #ffffff);
  border-radius: 36rpx 36rpx 0 0;
  padding-bottom: env(safe-area-inset-bottom);
  max-height: 84vh;
  display: flex;
  flex-direction: column;
}
.tall-sheet {
  height: 82vh;
  overflow: hidden;
}
.sheet-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  padding: 28rpx 30rpx 18rpx;
  border-bottom: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.06));
  flex-shrink: 0;
}
.sheet-title {
  display: block;
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #0f172a);
}
.sheet-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 22rpx;
  color: var(--theme-text-sub, #64748b);
}
.sheet-close {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: var(--theme-pill-bg, rgba(15, 23, 42, 0.06));
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26rpx;
  color: var(--theme-text-sub, #64748b);
}
.sheet-scroll {
  flex: 1;
  min-height: 0;
  width: 100%;
  box-sizing: border-box;
}
.sheet-inner {
  padding: 24rpx 28rpx 32rpx;
}

.editor-sheet {
  max-height: 86vh;
  overflow: hidden;
}
.editor-sheet-scroll {
  max-height: 66vh;
}
.editor-sheet-inner {
  padding: 20rpx 28rpx 20rpx;
}

.level-seg-pill {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8rpx;
  padding: 6rpx;
  border-radius: 999rpx;
  background: var(--theme-bg, #f1f5f9);
  margin-bottom: 20rpx;
}
.level-seg-tab {
  height: 68rpx;
  border-radius: 999rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.16s ease;
}
.level-seg-tab.active {
  background: var(--theme-card-solid, #ffffff);
  box-shadow: 0 4rpx 14rpx rgba(15, 23, 42, 0.08);
}
.level-seg-txt {
  font-size: 26rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #64748b);
}
.level-seg-tab.active .level-seg-txt {
  color: var(--theme-accent-solid, #ff6b9d);
  font-weight: 700;
}

.editor-hero-card {
  display: flex;
  align-items: center;
  gap: 20rpx;
  padding: 18rpx 20rpx;
  border-radius: 24rpx;
  background: var(--theme-bg, #f8fafc);
  border: 1rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.06));
  margin-bottom: 22rpx;
}
.editor-icon-picker-box {
  position: relative;
  width: 136rpx;
  height: 136rpx;
  border-radius: 24rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx dashed var(--theme-card-border, rgba(15, 23, 42, 0.16));
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.editor-icon-picker-box.picked {
  border-style: solid;
  border-color: var(--theme-accent-solid, #ff6b9d);
  box-shadow: 0 6rpx 16rpx rgba(255, 107, 157, 0.12);
}
.editor-icon-placeholder {
  width: 74rpx;
  height: 74rpx;
  border-radius: 50%;
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.1));
  display: flex;
  align-items: center;
  justify-content: center;
}
.editor-icon-badge {
  position: absolute;
  bottom: -10rpx;
  padding: 2rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 18rpx;
  font-weight: 700;
  line-height: 1.4;
}
.editor-field-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8rpx;
}
.field-label.compact {
  margin-bottom: 0;
}
.field-counter {
  font-size: 20rpx;
  color: var(--theme-text-muted, #94a3b8);
}
.field-input-wrap {
  display: flex;
  align-items: center;
  height: 74rpx;
  padding: 0 18rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.08));
}
.field-input-inner {
  flex: 1;
  min-width: 0;
  height: 100%;
  font-size: 28rpx;
  color: var(--theme-text-main, #0f172a);
}
.field-input-clear {
  width: 38rpx;
  height: 38rpx;
  border-radius: 50%;
  background: var(--theme-pill-bg, rgba(15, 23, 42, 0.08));
  color: var(--theme-text-sub, #64748b);
  font-size: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-left: 10rpx;
}
.editor-icon-quick-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
  margin-top: 12rpx;
}
.album-action-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1.5rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.12));
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-text-main, #334155);
}
.album-action-pill.primary {
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.12));
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #d64580);
}
.album-action-pill.danger {
  color: #e11d48;
  border-color: rgba(225, 29, 72, 0.25);
}

.editor-block {
  margin-bottom: 22rpx;
}
.editor-block:last-child {
  margin-bottom: 4rpx;
}
.editor-block-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12rpx;
}
.editor-block-action {
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #64748b);
  padding: 4rpx 8rpx;
}
.editor-block-action.primary {
  color: var(--theme-accent-solid, #ff6b9d);
  font-weight: 700;
}

.parent-chip-scroll {
  width: 100%;
  white-space: nowrap;
}
.parent-chip-row {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  padding: 2rpx 2rpx 6rpx;
}
.parent-chip.nowrap {
  flex-shrink: 0;
  white-space: nowrap;
}
.footer-btn.primary.soft {
  opacity: 0.65;
}
.editor-name-box {
  flex: 1;
  min-width: 0;
}
.field-label {
  display: block;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334155);
  margin-bottom: 10rpx;
}
.field-hint {
  display: block;
  font-size: 20rpx;
  color: var(--theme-text-muted, #94a3b8);
}
.field-input {
  height: 76rpx;
  padding: 0 22rpx;
  border-radius: 18rpx;
  background: var(--theme-bg, #f1f5f9);
  font-size: 28rpx;
  color: var(--theme-text-main, #0f172a);
}

.parent-chip-list {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
  margin-bottom: 24rpx;
}
.parent-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-bg, #f1f5f9);
  font-size: 23rpx;
  color: var(--theme-text-sub, #475569);
  border: 2rpx solid transparent;
}
.parent-chip.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.12));
  color: var(--theme-badge-text, #d64580);
  font-weight: 700;
}

.custom-img-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 18rpx 20rpx;
  border-radius: 20rpx;
  background: var(--theme-bg, #f8fafc);
  margin-bottom: 24rpx;
}
.custom-img-btns {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
}
.mini-ghost-btn {
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.1));
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-accent-solid, #ff6b9d);
}
.mini-ghost-btn.danger {
  color: #e11d48;
}

.icon-tab-scroll {
  width: 100%;
  white-space: nowrap;
  margin-bottom: 14rpx;
}
.icon-tab-row {
  display: inline-flex;
  gap: 10rpx;
}
.icon-tab {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-bg, #f1f5f9);
  font-size: 22rpx;
  color: var(--theme-text-sub, #64748b);
}
.icon-tab.active {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-weight: 700;
}

.icon-pick-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12rpx;
  margin-bottom: 24rpx;
}
.icon-pick-cell {
  padding: 14rpx 6rpx;
  border-radius: 18rpx;
  background: var(--theme-bg, #f8fafc);
  border: 2rpx solid transparent;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6rpx;
}
.icon-pick-cell.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.08));
}
.icon-pick-label {
  font-size: 19rpx;
  color: var(--theme-text-sub, #64748b);
}

.color-dots-row {
  display: flex;
  flex-wrap: wrap;
  gap: 18rpx;
  padding-bottom: 16rpx;
}
.color-dot {
  width: 52rpx;
  height: 52rpx;
  border-radius: 50%;
  border: 4rpx solid transparent;
}
.color-dot.active {
  border-color: var(--theme-text-main, #0f172a);
  transform: scale(1.1);
}

.sheet-footer {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 18rpx 28rpx 24rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.06));
  flex-shrink: 0;
}
.footer-btn {
  height: 82rpx;
  border-radius: 999rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28rpx;
  font-weight: 700;
  padding: 0 28rpx;
}
.footer-btn.primary {
  flex: 1;
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
.footer-btn.danger {
  background: rgba(225, 29, 72, 0.1);
  color: #e11d48;
}
.footer-btn.ghost {
  background: var(--theme-bg, #f1f5f9);
  color: var(--theme-text-main, #334155);
}

/* ==================== 单类目皮肤 DIY 弹窗 ==================== */
.skin-diy-body {
  padding: 24rpx 28rpx 36rpx;
}
.skin-diy-current {
  display: flex;
  align-items: center;
  gap: 24rpx;
  margin-bottom: 24rpx;
}
.skin-diy-actions {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}
.diy-action-btn {
  height: 74rpx;
  border-radius: 999rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 26rpx;
  font-weight: 700;
}
.diy-action-btn.primary {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
.diy-action-btn.ghost {
  background: var(--theme-bg, #f1f5f9);
  color: var(--theme-text-main, #334155);
}
.sticker-palette-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 14rpx;
}
.sticker-palette-cell {
  aspect-ratio: 1;
  border-radius: 20rpx;
  overflow: hidden;
  border: 3rpx solid transparent;
  background: var(--theme-bg, #f8fafc);
}
.sticker-palette-cell.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.sticker-palette-img {
  width: 100%;
  height: 100%;
}
</style>
