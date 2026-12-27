<template>
  <view
    v-if="visible"
    class="dk-root"
    :class="['snap-' + snapLevel, { 'is-sheet-closed': !activeTab || !sheetReady }]"
    @touchmove.stop.prevent="noop"
  >
    <!-- 上层纯 GPU translate3d 滑动抽屉：零 Vue 动态 style/class，transform 与显隐完全交由 WXS 独享控制，彻底杜绝 setData 清空 transform 导致跳满屏 -->
    <view class="dk-sheet">
      <!-- 顶部真·60fps WXS 可上下拖拽握柄（触发拖拽瞬间震动反馈，跟手位移，绝不关闭） -->
      <view
        class="dk-grab-zone"
        :data-grab="'1'"
        :dragprop="dragPropStr"
        :change:dragprop="dockDrag.onPropChange"
        @touchstart="dockDrag.onTouchStart"
        @touchmove.stop.prevent="dockDrag.onTouchMove"
        @touchend="dockDrag.onTouchEnd"
        @touchcancel="dockDrag.onTouchEnd"
      >
        <view class="dk-handle"></view>
        <text v-if="activeTab" class="dk-grab-hint">{{ snapHintText }}</text>
      </view>

      <!-- 多层级渐进式统一内容抽屉（全功能收口，无二级弹窗） -->
      <view v-if="activeTab" class="dk-panel" :class="'snap-' + snapLevel">
      <!-- 顶部固定标题栏（同样接入 WXS 60fps 跟手拖拽，内部按钮轻点不受影响） -->
      <view
        class="dk-drag-header"
        :data-grab="'0'"
        @touchstart="dockDrag.onTouchStart"
        @touchmove.stop.prevent="dockDrag.onTouchMove"
        @touchend="dockDrag.onTouchEnd"
        @touchcancel="dockDrag.onTouchEnd"
      >
        <!-- 画布态头部 -->
        <view v-if="!selectedCard && activeTab === 'official'" class="dk-panel-head">
          <text class="dk-panel-title">可用风格主题</text>
          <view class="dk-panel-head-right">
            <view class="dk-store-link" @tap="$emit('open-theme-store')">
              <text>{{ lockedOfficialCount > 0 ? `主题商店 +${lockedOfficialCount}套 ›` : "主题商店 ›" }}</text>
            </view>
            <text class="dk-panel-close" @tap="closePanel">收起</text>
          </view>
        </view>

        <view v-else-if="!selectedCard && activeTab === 'suites'" class="dk-panel-head">
          <view class="dk-head-copy">
            <text class="dk-panel-title">布局推荐</text>
            <text class="dk-panel-sub">保留原背景图并自动适配尺寸</text>
          </view>
          <text class="dk-panel-close" @tap="closePanel">收起</text>
        </view>

        <view v-else-if="!selectedCard && activeTab === 'bg' && subPage === 'global-color-custom'" class="dk-panel-head">
          <view class="dk-back-pill" @tap="exitSubPage">
            <text>‹ 返回色卡</text>
          </view>
          <text class="dk-panel-title">{{ globalColorTitle }}</text>
          <text class="dk-panel-close" @tap="closePanel">收起</text>
        </view>

        <view v-else-if="!selectedCard && activeTab === 'bg'" class="dk-panel-head">
          <view class="dk-head-copy">
            <text class="dk-panel-title">全局背景色</text>
            <text class="dk-panel-sub">轻点即刻生效 · 统一在顶部点「完成」保存</text>
          </view>
          <text class="dk-panel-close" @tap="closePanel">收起</text>
        </view>

        <view v-else-if="!selectedCard && activeTab === 'add'" class="dk-panel-head">
          <view class="dk-head-copy">
            <text class="dk-panel-title">添加卡片 & 记账钮</text>
            <text class="dk-panel-sub">同类卡片可加多张 · 实时生效</text>
          </view>
          <text class="dk-panel-close" @tap="closePanel">收起</text>
        </view>

        <!-- 单卡态头部 -->
        <view v-else-if="selectedCard && activeTab === 'overview'" class="dk-ov-head">
          <view class="dk-ov-identity">
            <view class="dk-ov-ic">
              <AppIcon :name="cardTypeMeta.icon" :color="accentColor" :size="28" raw-color />
            </view>
            <text class="dk-ov-name">{{ cardLabel }}</text>
            <view class="dk-swap-type-btn" @tap="openTypePicker">
              <text>换类型 ⇄</text>
            </view>
          </view>
          <view class="dk-ov-tools">
            <view class="dk-ov-tool-btn" @tap="$emit('duplicate-card', rawCardObj)">
              <AppIcon name="copy" :color="iconMuted" :size="24" raw-color />
            </view>
            <view class="dk-ov-tool-btn danger" @tap="$emit('delete-card', rawCardObj)">
              <AppIcon name="trash" color="#ef4444" :size="24" raw-color />
            </view>
            <text class="dk-panel-close" @tap="closePanel">收起</text>
          </view>
        </view>

        <view v-else-if="selectedCard && activeTab === 'type'" class="dk-panel-head">
          <view class="dk-back-pill" @tap="backToOverview">
            <text>‹ 返回总览</text>
          </view>
          <view class="dk-head-copy center">
            <text class="dk-panel-title">切换卡片类型</text>
            <text class="dk-panel-sub">保留原位置、尺寸与背景图</text>
          </view>
          <text class="dk-panel-close" @tap="closePanel">收起</text>
        </view>

        <view v-else-if="selectedCard && activeTab === 'image' && subPage === 'sticker-fine' && activeSticker" class="dk-panel-head">
          <view class="dk-back-pill" @tap="exitSubPage">
            <text>‹ 返回贴纸</text>
          </view>
          <text class="dk-panel-title">精修贴纸 {{ activeStickerIndex + 1 }}</text>
          <text class="dk-panel-close" @tap="closePanel">收起</text>
        </view>

        <view v-else-if="selectedCard && activeTab === 'image' && subPage === 'image-fine'" class="dk-panel-head">
          <view class="dk-back-pill" @tap="exitSubPage">
            <text>‹ 返回换图</text>
          </view>
          <text class="dk-panel-title">画面精修</text>
          <text class="dk-panel-close" @tap="closePanel">收起</text>
        </view>

        <view v-else-if="selectedCard && activeTab === 'image'" class="dk-panel-head">
          <text class="dk-panel-title">换图 · {{ cardLabel }}</text>
          <text class="dk-panel-close" @tap="closePanel">收起</text>
        </view>

        <view v-else-if="selectedCard && activeTab === 'color' && subPage === 'color-custom'" class="dk-panel-head">
          <view class="dk-back-pill" @tap="exitSubPage">
            <text>‹ 返回配色</text>
          </view>
          <text class="dk-panel-title">{{ colorRole === "bg" ? "自由调卡底色" : "自由调卡字色" }}</text>
          <text class="dk-panel-close" @tap="closePanel">收起</text>
        </view>

        <view v-else-if="selectedCard && activeTab === 'color'" class="dk-panel-head">
          <text class="dk-panel-title">配色 · {{ cardLabel }}</text>
          <view class="dk-panel-head-right">
            <view class="dk-sync-all-btn" @tap="$emit('sync-style-all', selectedCard)">
              <AppIcon name="wand" :color="accentColor" :size="22" raw-color />
              <text>同步全部</text>
            </view>
            <text class="dk-panel-close" @tap="closePanel">收起</text>
          </view>
        </view>

        <view v-else-if="selectedCard && activeTab === 'size'" class="dk-panel-head">
          <text class="dk-panel-title">尺寸 · {{ cardLabel }}</text>
          <text class="dk-panel-close" @tap="closePanel">收起</text>
        </view>

        <view v-else-if="selectedCard && activeTab === 'layout'" class="dk-panel-head">
          <text class="dk-panel-title">排版 · {{ cardLabel }}</text>
          <text class="dk-panel-close" @tap="closePanel">收起</text>
        </view>
      </view>

      <!-- 多页卡片分段式子页切换条（位于抽屉内容上方，不占用底栏高度；每页支持独立背景与配色） -->
      <view v-if="showSlideBar" class="dk-slide-bar">
        <view
          class="dk-slide-step"
          :class="{ disabled: activeSlideIndex <= 0 }"
          @tap="stepSlide(-1)"
        >
          <text>‹</text>
        </view>
        <view v-if="selectedSlides.length <= 3" class="dk-slide-seg">
          <view
            v-for="(sl, sIdx) in selectedSlides"
            :key="sl.key"
            class="dk-slide-pill"
            :class="{ active: sIdx === activeSlideIndex }"
            @tap="$emit('select-slide', sIdx)"
          >
            <text class="dk-slide-pill-txt">{{ sl.shortTitle || sl.bookName || sl.label || `第${sIdx + 1}页` }}</text>
          </view>
        </view>
        <scroll-view v-else class="dk-slide-scroll" scroll-x enhanced :bounces="false" :show-scrollbar="false">
          <view class="dk-slide-row">
            <view
              v-for="(sl, sIdx) in selectedSlides"
              :key="sl.key"
              class="dk-slide-pill scroll-item"
              :class="{ active: sIdx === activeSlideIndex }"
              @tap="$emit('select-slide', sIdx)"
            >
              <text class="dk-slide-pill-txt">{{ sIdx + 1 }}. {{ sl.shortTitle || sl.bookName || sl.label || "页" }}</text>
            </view>
          </view>
        </scroll-view>
        <view
          class="dk-slide-step"
          :class="{ disabled: activeSlideIndex >= selectedSlides.length - 1 }"
          @tap="stepSlide(1)"
        >
          <text>›</text>
        </view>
      </view>

      <!-- 恒定最大高度视口（不改 height、零布局重排，露出高度完全由外层 .dk-sheet GPU translate3d 驱动） -->
      <view class="dk-panel-viewport" :style="{ height: baseFullHeightPx + 'px' }">
        <!-- 独立自由取色舞台（禁止竖向滚动，确保 2D 色盘拖拽零冲突） -->
        <view v-if="isStaticColorStage" class="dk-panel-static">
          <view class="dk-content-measure">
            <DockGlobalBgPanel
              v-if="!selectedCard && activeTab === 'bg' && subPage === 'global-color-custom'"
              ref="globalBgPanelRef"
              :initial-custom="initialCustomTheme"
              :fallback-accent="accentColor"
              :in-custom-picker="true"
              @live-theme="(d) => $emit('live-custom-theme', d)"
              @commit-theme="(d) => $emit('commit-custom-theme', d)"
              @content-resize="measureContentHeight"
            />
            <view v-else-if="selectedCard && activeTab === 'color' && subPage === 'color-custom'" class="dk-custom-color-stage">
              <HsvColorPad
                ref="cardHsvPadRef"
                :model-value="colorRole === 'bg' ? (selectedCard.bgColor || '') : (selectedCard.textColor || '')"
                :fallback-hex="colorRole === 'bg' ? accentColor : '#2F4860'"
                :title="colorRole === 'bg' ? '拖动实时生效卡片底色' : '拖动实时生效卡片字色'"
                :compact="true"
                :standalone="true"
                :show-reset="true"
                :show-close="false"
                @changing="onCardCustomColorChanging"
                @change="onCardCustomColorChange"
              />
            </view>
          </view>
        </view>

        <!-- 统一竖向滚动内容区（关闭 iOS 橡皮筋弹性，杜绝穿透后面首页；不绑定 :scroll-top 避免点击按钮触发组件重绘时被重置回顶部） -->
        <scroll-view
          v-else
          class="dk-panel-scroll"
          scroll-y
          enhanced
          :bounces="false"
          :fast-deceleration="true"
          :show-scrollbar="false"
        >
          <view class="dk-content-measure">
          <!-- ==================== 画布态（未选中卡片） ==================== -->

          <!-- 画布态 ⓪：可用风格整套主题 -->
          <template v-if="!selectedCard && activeTab === 'official'">
            <scroll-view class="dk-suite-scroll" scroll-x enhanced :bounces="false" :show-scrollbar="false">
              <view class="dk-suite-row">
                <view
                  v-for="pack in availableOfficialPacks"
                  :key="pack.key"
                  class="dk-official-card"
                  :class="{ active: activeOfficialKey === pack.key }"
                  @tap="$emit('apply-official-pack', pack)"
                >
                  <view class="dk-official-cover" :style="{ background: pack.bg }">
                    <image class="dk-official-poster" :src="pack.posterThumb" mode="aspectFill" lazy-load webp />
                    <view class="dk-official-fab" :style="{ background: pack.cardSolid }">
                      <image class="dk-official-fab-img" :src="pack.fabThumb" mode="aspectFit" lazy-load webp />
                    </view>
                    <view class="dk-official-cat">
                      <text>{{ pack.category }}</text>
                    </view>
                  </view>
                  <text class="dk-suite-name">{{ pack.name }}</text>
                  <text class="dk-suite-tag">{{ pack.badge }}</text>
                </view>

                <view class="dk-official-card dk-official-more" @tap="$emit('open-theme-store')">
                  <view class="dk-official-more-box">
                    <AppIcon name="sparkles" :color="accentColor" :size="38" raw-color />
                    <text class="dk-official-more-title">去主题商店</text>
                    <text class="dk-official-more-sub">
                      {{ lockedOfficialCount > 0 ? `还有 ${lockedOfficialCount} 套精品 ›` : "查看全部主题 ›" }}
                    </text>
                  </view>
                </view>
              </view>
            </scroll-view>
          </template>

          <!-- 画布态 ①：纯个性布局推荐 -->
          <template v-else-if="!selectedCard && activeTab === 'suites'">
            <scroll-view
              class="dk-suite-scroll"
              scroll-x
              enhanced
              :bounces="false"
              :scroll-left="suiteScrollLeft"
              scroll-with-animation
              :show-scrollbar="false"
              @scroll="onSuiteScroll"
            >
              <view class="dk-suite-row">
                <view
                  v-for="(s, idx) in HOME_STYLE_SUITES"
                  :key="s.key"
                  :id="'dk-suite-' + idx"
                  class="dk-suite-card"
                  :class="{ active: activeSuiteKey === s.key }"
                  @tap="handleSelectSuite(s, idx)"
                >
                  <view class="dk-mini-grid">
                    <view
                      v-for="(blk, bIdx) in s.miniBlocks || []"
                      :key="bIdx"
                      class="dk-mb"
                      :class="blk.tone === 'accent' ? 'tone-accent' : 'tone-card'"
                      :style="{
                        gridColumn: `span ${blk.cols}`,
                        gridRow: `span ${blk.rows}`,
                        height: blk.rows > 1 ? '44rpx' : '20rpx',
                      }"
                    ></view>
                  </view>
                  <text class="dk-suite-name">{{ s.name }}</text>
                  <text class="dk-suite-tag">{{ s.tag }}</text>
                </view>
              </view>
            </scroll-view>
          </template>

          <!-- 画布态 ②：全局背景色（抽屉内嵌，即点即生效，无底部应用栏） -->
          <template v-else-if="!selectedCard && activeTab === 'bg'">
            <DockGlobalBgPanel
              ref="globalBgPanelRef"
              :initial-custom="initialCustomTheme"
              :fallback-accent="accentColor"
              :in-custom-picker="false"
              @live-theme="(d) => $emit('live-custom-theme', d)"
              @commit-theme="(d) => $emit('commit-custom-theme', d)"
              @enter-custom="openGlobalCustomColor"
              @content-resize="measureContentHeight"
            />
          </template>

          <!-- 画布态 ③：添加卡片 & 悬浮记账钮（抽屉内嵌，常驻底部 4 Tab） -->
          <template v-else-if="!selectedCard && activeTab === 'add'">
            <DockAddPanel
              :accent-color="accentColor"
              :fab-style="fabStyle"
              :fab-icon="fabIcon"
              :fab-image="fabImage"
              :fab-image-fit="fabImageFit"
              @add-card="(t) => $emit('add-card', t)"
              @change-fab-style="(s) => $emit('change-fab-style', s)"
              @change-fab-icon="(ic) => $emit('change-fab-icon', ic)"
              @pick-fab-image="$emit('pick-fab-image')"
              @clear-fab-image="$emit('clear-fab-image')"
              @change-fab-image-fit="(f) => $emit('change-fab-image-fit', f)"
              @content-resize="measureContentHeight"
            />
          </template>

          <!-- ==================== 单卡态（选中某张卡片） ==================== -->

          <!-- L1 卡片总览：本卡专属 1 秒快控 -->
          <template v-else-if="selectedCard && activeTab === 'overview'">
            <view class="dk-quick-box">
              <!-- ① 攒钱荷包：直接勾选 1 个或多个荷包 -->
              <template v-if="rawCardObj.type === 'wallet'">
                <view class="dk-quick-head">
                  <text class="dk-quick-lbl">选择展示荷包（多选可左右滑动）</text>
                  <text class="dk-quick-more" @tap="openLayoutContentTab">更多设置 ›</text>
                </view>
            <scroll-view v-if="activeWalletList.length" class="dk-quick-scroll" scroll-x :show-scrollbar="false">
              <view class="dk-quick-row">
                <view
                  class="dk-q-chip"
                  :class="{ active: selectedWalletIds.includes('ALL') }"
                  @tap="toggleQuickWallet('ALL')"
                >
                  <text>{{ selectedWalletIds.includes("ALL") ? "✓ " : "+ " }}全部荷包汇总</text>
                </view>
                <view
                  v-for="w in activeWalletList"
                  :key="w.id"
                  class="dk-q-chip"
                  :class="{ active: selectedWalletIds.includes(String(w.id)) }"
                  @tap="toggleQuickWallet(String(w.id))"
                >
                  <text>{{ selectedWalletIds.includes(String(w.id)) ? "✓ " : "+ " }}{{ w.name }}</text>
                </view>
              </view>
            </scroll-view>
            <text v-else class="dk-quick-empty">还没有荷包，可去「我的 → 攒钱荷包」新建，或点上方「换类型 ⇄」换成其他卡</text>
          </template>

          <!-- ①-b 心愿单进度：切换遮挡样式 + 勾选展示心愿 -->
          <template v-else-if="rawCardObj.type === 'wish'">
            <view class="dk-quick-head">
              <text class="dk-quick-lbl">遮挡样式</text>
              <view class="dk-mini-seg">
                <text
                  class="dk-mini-seg-item"
                  :class="{ active: (rawCardObj.cfg?.maskStyle || 'gray') === 'gray' }"
                  @tap="patchQuickCfg({ maskStyle: 'gray' })"
                >半透明灰蒙层</text>
                <text
                  class="dk-mini-seg-item"
                  :class="{ active: rawCardObj.cfg?.maskStyle === 'frost' }"
                  @tap="patchQuickCfg({ maskStyle: 'frost' })"
                >磨砂去雾</text>
              </view>
            </view>
            <view v-if="activeWishList.length" class="dk-quick-wrap">
              <view
                class="dk-q-chip compact"
                :class="{ active: !selectedWishIds.length }"
                @tap="patchQuickCfg({ wishId: 'AUTO', wishIds: [] })"
              >
                <text>{{ !selectedWishIds.length ? "✓ " : "" }}自动进行中</text>
              </view>
              <view
                v-for="w in activeWishList"
                :key="w.id"
                class="dk-q-chip compact"
                :class="{ active: selectedWishIds.includes(String(w.id)) }"
                @tap="toggleQuickWish(String(w.id))"
              >
                <text>{{ selectedWishIds.includes(String(w.id)) ? "✓ " : "+ " }}{{ w.title }}</text>
              </view>
            </view>
            <text v-else class="dk-quick-empty">还没有心愿，轻点首页心愿卡或去「攒钱荷包 → 心愿墙」新建一个吧</text>
          </template>

          <!-- ② 单分类收支：支出/收入 + 常用分类 + 周期切换 -->
          <template v-else-if="rawCardObj.type === 'category'">
            <view class="dk-quick-head">
              <view class="dk-mini-seg">
                <text
                  class="dk-mini-seg-item"
                  :class="{ active: rawCardObj.cfg?.entryType !== 'INCOME' }"
                  @tap="switchQuickCatEntryType('EXPENSE')"
                >支出</text>
                <text
                  class="dk-mini-seg-item"
                  :class="{ active: rawCardObj.cfg?.entryType === 'INCOME' }"
                  @tap="switchQuickCatEntryType('INCOME')"
                >收入</text>
              </view>
              <view class="dk-mini-seg">
                <text
                  v-for="cp in CAT_PERIOD_QUICK"
                  :key="cp.key"
                  class="dk-mini-seg-item"
                  :class="{ active: normalizedQuickCatPeriod === cp.key }"
                  @tap="patchQuickCfg({ period: cp.key })"
                >{{ cp.label }}</text>
              </view>
            </view>
            <view class="dk-quick-wrap">
              <view
                v-for="cat in quickCategoryOptions"
                :key="cat.categoryKey"
                class="dk-q-chip compact"
                :class="{ active: rawCardObj.cfg?.categoryKey === cat.categoryKey }"
                @tap="patchQuickCfg({ categoryKey: cat.categoryKey, categoryName: cat.categoryName })"
              >
                <text>{{ cat.categoryName }}</text>
              </view>
            </view>
            <template v-if="quickMemberOptions.length > 1">
              <view class="dk-quick-head dk-member-head">
                <text class="dk-quick-lbl">统计成员</text>
              </view>
              <view class="dk-quick-wrap">
                <view
                  v-for="m in quickMemberOptions"
                  :key="m.key || 'all'"
                  class="dk-q-chip compact"
                  :class="{ active: activeQuickMemberId === m.key }"
                  @tap="patchQuickCfg({ memberId: m.key })"
                >
                  <text>{{ m.label }}</text>
                </view>
              </view>
            </template>
          </template>

          <!-- ③ 周期收支：今日 / 本周 / 本月 / 今年 多选 + 收支展示筛选 + 共享账本按成员查看 -->
          <template v-else-if="rawCardObj.type === 'period'">
            <view class="dk-quick-head">
              <text class="dk-quick-lbl">统计维度（多选可左右滑动）</text>
              <text class="dk-quick-more" @tap="openLayoutContentTab">更多设置 ›</text>
            </view>
            <view class="dk-quick-grid-4">
              <view
                v-for="p in PERIOD_QUICK_OPTIONS"
                :key="p.key"
                class="dk-q-chip center"
                :class="{ active: activeQuickPeriods.includes(p.key) }"
                @tap="toggleQuickPeriod(p.key)"
              >
                <text>{{ activeQuickPeriods.includes(p.key) ? "✓ " : "" }}{{ p.label }}</text>
              </view>
            </view>
            <view class="dk-quick-head dk-member-head">
              <text class="dk-quick-lbl">显示内容</text>
            </view>
            <view class="dk-quick-grid-3">
              <view
                v-for="dm in PERIOD_DISPLAY_MODE_OPTIONS"
                :key="dm.key"
                class="dk-q-chip center"
                :class="{ active: activeQuickPeriodDisplayMode === dm.key }"
                @tap="patchQuickCfg({ displayMode: dm.key })"
              >
                <text>{{ dm.label }}</text>
              </view>
            </view>
            <template v-if="quickMemberOptions.length > 1">
              <view class="dk-quick-head dk-member-head">
                <text class="dk-quick-lbl">统计成员</text>
              </view>
              <view class="dk-quick-wrap">
                <view
                  v-for="m in quickMemberOptions"
                  :key="m.key || 'all'"
                  class="dk-q-chip compact"
                  :class="{ active: activeQuickMemberId === m.key }"
                  @tap="patchQuickCfg({ memberId: m.key })"
                >
                  <text>{{ m.label }}</text>
                </view>
              </view>
            </template>
          </template>

          <!-- ④ 圆环预算：所有账本 / 个人 / 共享 快捷范围 -->
          <template v-else-if="rawCardObj.type === 'budget'">
            <view class="dk-quick-head">
              <text class="dk-quick-lbl">预算统计范围</text>
              <text class="dk-quick-more" @tap="openLayoutContentTab">自选账本 ›</text>
            </view>
            <view class="dk-quick-grid-3">
              <view
                v-for="bp in visibleBudgetQuickPresets"
                :key="bp.key"
                class="dk-q-chip center"
                :class="{ active: !hasExplicitBudgetSlides && (rawCardObj.cfg?.bookFilter || 'all') === bp.key }"
                @tap="patchQuickCfg({ bookFilter: bp.key, budgetSlides: [] })"
              >
                <text>{{ bp.label }}</text>
              </view>
            </view>
          </template>

          <!-- ⑤ 收支核心卡：展示指标 1 秒勾选 + 共享账本按成员查看 -->
          <template v-else-if="rawCardObj.type === 'summary'">
            <view class="dk-quick-head">
              <text class="dk-quick-lbl">卡片展示指标</text>
              <text class="dk-quick-more" @tap="openLayoutContentTab">多账本页 ›</text>
            </view>
            <view class="dk-quick-grid-4">
              <view
                v-for="sf in SUMMARY_QUICK_FIELDS"
                :key="sf.key"
                class="dk-q-chip center"
                :class="{ active: activeQuickSummaryFields.includes(sf.key) }"
                @tap="toggleQuickSummaryField(sf.key)"
              >
                <text>{{ activeQuickSummaryFields.includes(sf.key) ? "✓ " : "" }}{{ sf.label }}</text>
              </view>
            </view>
            <template v-if="quickMemberOptions.length > 1">
              <view class="dk-quick-head dk-member-head">
                <text class="dk-quick-lbl">统计成员</text>
              </view>
              <view class="dk-quick-wrap">
                <view
                  v-for="m in quickMemberOptions"
                  :key="m.key || 'all'"
                  class="dk-q-chip compact"
                  :class="{ active: activeQuickMemberId === m.key }"
                  @tap="patchQuickCfg({ memberId: m.key })"
                >
                  <text>{{ m.label }}</text>
                </view>
              </view>
            </template>
          </template>

          <!-- ⑥ 纪念日 / 倒计时：快速切子条 + 新增管理 -->
          <template v-else-if="rawCardObj.type === 'countdown'">
            <view class="dk-quick-head">
              <text class="dk-quick-lbl">倒计时 / 打卡条目</text>
              <text class="dk-quick-more" @tap="openLayoutContentTab">编辑日期与新增 ›</text>
            </view>
            <scroll-view class="dk-quick-scroll" scroll-x :show-scrollbar="false">
              <view class="dk-quick-row">
                <view
                  v-for="(sl, sIdx) in selectedSlides"
                  :key="sl.key || sIdx"
                  class="dk-q-chip"
                  :class="{ active: sIdx === activeSlideIndex }"
                  @tap="$emit('select-slide', sIdx)"
                >
                  <text>{{ sl.shortTitle || sl.label || `条目 ${sIdx + 1}` }}</text>
                </view>
                <view class="dk-q-chip accent-dashed" @tap="openLayoutContentTab">
                  <text>+ 编辑 / 新增</text>
                </view>
              </view>
            </scroll-view>
          </template>

          <!-- ⑦ 分账计算器：直接勾选计算器 -->
          <template v-else-if="rawCardObj.type === 'calculator'">
            <view class="dk-quick-head">
              <text class="dk-quick-lbl">绑定分账方案（多选可滑动）</text>
              <text class="dk-quick-more" @tap="openLayoutContentTab">更多设置 ›</text>
            </view>
            <scroll-view v-if="activeCalcList.length" class="dk-quick-scroll" scroll-x :show-scrollbar="false">
              <view class="dk-quick-row">
                <view
                  v-for="c in activeCalcList"
                  :key="c.id"
                  class="dk-q-chip"
                  :class="{ active: selectedCalcIds.includes(String(c.id)) }"
                  @tap="toggleQuickCalc(String(c.id))"
                >
                  <text>{{ selectedCalcIds.includes(String(c.id)) ? "✓ " : "+ " }}{{ c.name }}</text>
                </view>
              </view>
            </scroll-view>
            <text v-else class="dk-quick-empty">暂无分账计算器，可点上方「换类型 ⇄」换为其他卡片</text>
          </template>

          <!-- ⑧ 近期账单：条数 + 筛选一键切 -->
          <template v-else-if="rawCardObj.type === 'recent'">
            <view class="dk-quick-head">
              <text class="dk-quick-lbl">近期账单展示</text>
              <view class="dk-mini-seg">
                <text
                  v-for="lim in [2, 3, 5]"
                  :key="lim"
                  class="dk-mini-seg-item"
                  :class="{ active: Number(rawCardObj.cfg?.limit || 3) === lim }"
                  @tap="patchQuickCfg({ limit: lim })"
                >{{ lim }}笔</text>
              </view>
            </view>
            <view class="dk-quick-grid-3">
              <view
                v-for="rf in RECENT_QUICK_FILTERS"
                :key="rf.key"
                class="dk-q-chip center"
                :class="{ active: (rawCardObj.cfg?.filter || 'all') === rf.key }"
                @tap="patchQuickCfg({ filter: rf.key, filters: [rf.key] })"
              >
                <text>{{ rf.label }}</text>
              </view>
            </view>
            <template v-if="quickMemberOptions.length > 1">
              <view class="dk-quick-head dk-member-head">
                <text class="dk-quick-lbl">指定成员</text>
              </view>
              <view class="dk-quick-wrap">
                <view
                  v-for="m in quickMemberOptions"
                  :key="m.key || 'all'"
                  class="dk-q-chip compact"
                  :class="{ active: activeQuickMemberId === m.key }"
                  @tap="patchQuickCfg({ memberId: m.key })"
                >
                  <text>{{ m.label }}</text>
                </view>
              </view>
            </template>
          </template>

          <!-- ⑨ 贴纸 / 画报卡：纯图 / 标语快速切 + 编辑标语 -->
          <template v-else-if="rawCardObj.type === 'poster'">
            <view class="dk-quick-head">
              <text class="dk-quick-lbl">画报展示模式</text>
              <text class="dk-quick-more" @tap="openLayoutContentTab">编辑标语/多页 ›</text>
            </view>
            <view class="dk-quick-grid-3">
              <view
                v-for="pm in POSTER_QUICK_MODES"
                :key="pm.key"
                class="dk-q-chip center"
                :class="{ active: (rawCardObj.cfg?.overlayMode || 'slogan') === pm.key }"
                @tap="patchQuickCfg({ overlayMode: pm.key })"
              >
                <text>{{ pm.label }}</text>
              </view>
            </view>
          </template>
        </view>
      </template>

      <!-- L2 原地切换卡片类型（保留当前位置、尺寸、背景图与配色！） -->
      <template v-else-if="selectedCard && activeTab === 'type'">
        <view class="dk-type-grid">
          <view
            v-for="item in CARD_TYPE_CATALOG"
            :key="item.type"
            class="dk-type-card"
            :class="{ active: rawCardObj.type === item.type }"
            @tap="handlePickCardType(item.type)"
          >
            <view class="dk-type-ic">
              <AppIcon
                :name="item.icon"
                :color="rawCardObj.type === item.type ? accentColor : iconMuted"
                :size="32"
                raw-color
              />
            </view>
            <text class="dk-type-name">{{ item.name }}</text>
            <text class="dk-type-tag">{{ rawCardObj.type === item.type ? "当前" : item.tag }}</text>
          </view>
        </view>
      </template>

      <!-- L2 换图（支持「背景底图」与「叠加贴纸 最多3张」双层装扮 → L3 独立精修专页） -->
      <template v-else-if="selectedCard && activeTab === 'image'">
        <!-- L3 独立贴纸精修专页 -->
        <template v-if="subPage === 'sticker-fine' && activeSticker">
          <view class="dk-fine-tabs">
            <view
              v-for="ft in STICKER_FINE_TABS"
              :key="ft.key"
              class="dk-fine-tab"
              :class="{ active: stickerFineTab === ft.key }"
              @tap="stickerFineTab = ft.key"
            >
              <text>{{ ft.label }}</text>
            </view>
          </view>

          <view class="dk-fine-body">
            <template v-if="stickerFineTab === 'frame'">
              <view class="dk-chip-row">
                <view
                  v-for="r in STICKER_RADIUS_OPTIONS"
                  :key="r.key"
                  class="dk-pill-chip"
                  :class="{ active: Number(activeSticker.radius ?? 0) === r.key }"
                  @tap="patchActiveSticker({ radius: r.key })"
                >
                  <text>{{ r.label }}</text>
                </view>
              </view>
              <view class="dk-slider-box">
                <view class="dk-slider-head">
                  <text class="dk-slider-name">贴纸大小</text>
                  <text class="dk-slider-val">{{ Math.round(Number(activeSticker.scale ?? 48)) }}%</text>
                </view>
                <slider
                  class="dk-slider"
                  :value="Math.round(Number(activeSticker.scale ?? 48))"
                  :min="22"
                  :max="96"
                  :block-size="24"
                  :activeColor="accentColor"
                  @changing="(e) => livePatchActiveSticker({ scale: Number(e.detail.value) })"
                  @change="(e) => patchActiveSticker({ scale: Number(e.detail.value) })"
                />
              </view>
            </template>

            <template v-else-if="stickerFineTab === 'pos'">
              <view class="dk-chip-row">
                <view
                  v-for="a in MULTI_STICKER_ANCHORS"
                  :key="a.key"
                  class="dk-pill-chip"
                  :class="{ active: isActiveStickerAnchor(a) }"
                  @tap="patchActiveSticker({ x: a.x, y: a.y })"
                >
                  <text>{{ a.label }}</text>
                </view>
              </view>
              <view class="dk-slider-box">
                <view class="dk-slider-head">
                  <text class="dk-slider-name">左右位置</text>
                  <text class="dk-slider-val">{{ Math.round(Number(activeSticker.x ?? 12)) }}%</text>
                </view>
                <slider
                  class="dk-slider"
                  :value="Math.round(Number(activeSticker.x ?? 12))"
                  :min="0"
                  :max="100"
                  :block-size="24"
                  :activeColor="accentColor"
                  @changing="(e) => livePatchActiveSticker({ x: Number(e.detail.value) })"
                  @change="(e) => patchActiveSticker({ x: Number(e.detail.value) })"
                />
              </view>
              <view class="dk-slider-box">
                <view class="dk-slider-head">
                  <text class="dk-slider-name">上下位置</text>
                  <text class="dk-slider-val">{{ Math.round(Number(activeSticker.y ?? 14)) }}%</text>
                </view>
                <slider
                  class="dk-slider"
                  :value="Math.round(Number(activeSticker.y ?? 14))"
                  :min="0"
                  :max="100"
                  :block-size="24"
                  :activeColor="accentColor"
                  @changing="(e) => livePatchActiveSticker({ y: Number(e.detail.value) })"
                  @change="(e) => patchActiveSticker({ y: Number(e.detail.value) })"
                />
              </view>
            </template>

            <template v-else>
              <view class="dk-slider-box">
                <view class="dk-slider-head">
                  <text class="dk-slider-name">贴纸不透明度</text>
                  <text class="dk-slider-val">{{ Math.round(Number(activeSticker.opacity ?? 100)) }}%</text>
                </view>
                <slider
                  class="dk-slider"
                  :value="Math.round(Number(activeSticker.opacity ?? 100))"
                  :min="20"
                  :max="100"
                  :block-size="24"
                  :activeColor="accentColor"
                  @changing="(e) => livePatchActiveSticker({ opacity: Number(e.detail.value) })"
                  @change="(e) => patchActiveSticker({ opacity: Number(e.detail.value) })"
                />
              </view>
            </template>
          </view>
        </template>

        <!-- L3 独立画面精修专页 -->
        <template v-else-if="subPage === 'image-fine'">
          <view class="dk-fine-tabs">
            <view
              v-for="ft in imageFineTabs"
              :key="ft.key"
              class="dk-fine-tab"
              :class="{ active: imageFineTab === ft.key }"
              @tap="imageFineTab = ft.key"
            >
              <text>{{ ft.label }}</text>
            </view>
          </view>

          <view class="dk-fine-body">
            <template v-if="!isStickerMode">
              <template v-if="imageFineTab === 'frame'">
                <view class="dk-chip-row">
                  <view
                    v-for="a in COVER_ANCHORS"
                    :key="a.key"
                    class="dk-pill-chip"
                    :class="{ active: isAnchorActive(a) }"
                    @tap="applyAnchor(a)"
                  >
                    <text>{{ a.label }}</text>
                  </view>
                </view>
                <view class="dk-slider-box">
                  <view class="dk-slider-head">
                    <text class="dk-slider-name">画面缩放</text>
                    <text class="dk-slider-val">{{ Math.round(Number(selectedCard.bgScale ?? 100)) }}%</text>
                  </view>
                  <slider
                    class="dk-slider"
                    :value="Math.round(Number(selectedCard.bgScale ?? 100))"
                    :min="100"
                    :max="200"
                    :block-size="24"
                    :activeColor="accentColor"
                    @changing="(e) => $emit('live-patch-card', { bgScale: Number(e.detail.value) })"
                    @change="(e) => $emit('patch-card', { bgScale: Number(e.detail.value) })"
                  />
                </view>
              </template>

              <template v-else-if="imageFineTab === 'pos'">
                <view class="dk-slider-box">
                  <view class="dk-slider-head">
                    <text class="dk-slider-name">水平焦点</text>
                    <text class="dk-slider-val">{{ Math.round(Number(selectedCard.bgPosX ?? 50)) }}%</text>
                  </view>
                  <slider
                    class="dk-slider"
                    :value="Math.round(Number(selectedCard.bgPosX ?? 50))"
                    :min="0"
                    :max="100"
                    :block-size="24"
                    :activeColor="accentColor"
                    @changing="(e) => $emit('live-patch-card', { bgPosX: Number(e.detail.value) })"
                    @change="(e) => $emit('patch-card', { bgPosX: Number(e.detail.value) })"
                  />
                </view>
                <view class="dk-slider-box">
                  <view class="dk-slider-head">
                    <text class="dk-slider-name">垂直焦点</text>
                    <text class="dk-slider-val">{{ Math.round(Number(selectedCard.bgPosY ?? 50)) }}%</text>
                  </view>
                  <slider
                    class="dk-slider"
                    :value="Math.round(Number(selectedCard.bgPosY ?? 50))"
                    :min="0"
                    :max="100"
                    :block-size="24"
                    :activeColor="accentColor"
                    @changing="(e) => $emit('live-patch-card', { bgPosY: Number(e.detail.value) })"
                    @change="(e) => $emit('patch-card', { bgPosY: Number(e.detail.value) })"
                  />
                </view>
              </template>

              <template v-else>
                <view class="dk-slider-box">
                  <view class="dk-slider-head">
                    <text class="dk-slider-name">图片不透明度</text>
                    <text class="dk-slider-val">{{ Math.round(Number(selectedCard.bgImageOpacity ?? 100)) }}%</text>
                  </view>
                  <slider
                    class="dk-slider"
                    :value="Math.round(Number(selectedCard.bgImageOpacity ?? 100))"
                    :min="20"
                    :max="100"
                    :block-size="24"
                    :activeColor="accentColor"
                    @changing="(e) => $emit('live-patch-card', { bgImageOpacity: Number(e.detail.value) })"
                    @change="(e) => $emit('patch-card', { bgImageOpacity: Number(e.detail.value) })"
                  />
                </view>
                <view class="dk-slider-box">
                  <view class="dk-slider-head">
                    <text class="dk-slider-name">文字清晰遮罩</text>
                    <text class="dk-slider-val">{{ Math.round(Number(selectedCard.bgMask ?? 10)) }}%</text>
                  </view>
                  <slider
                    class="dk-slider"
                    :value="Math.round(Number(selectedCard.bgMask ?? 10))"
                    :min="0"
                    :max="75"
                    :block-size="24"
                    :activeColor="accentColor"
                    @changing="(e) => $emit('live-patch-card', { bgMask: Number(e.detail.value) })"
                    @change="(e) => $emit('patch-card', { bgMask: Number(e.detail.value) })"
                  />
                </view>
              </template>
            </template>

            <template v-else>
              <template v-if="imageFineTab === 'frame'">
                <view class="dk-chip-row">
                  <view
                    v-for="r in STICKER_RADIUS_OPTIONS"
                    :key="r.key"
                    class="dk-pill-chip"
                    :class="{ active: Number(selectedCard.bgRadius ?? 20) === r.key }"
                    @tap="$emit('patch-card', { bgRadius: r.key })"
                  >
                    <text>{{ r.label }}</text>
                  </view>
                </view>
                <view class="dk-slider-box">
                  <view class="dk-slider-head">
                    <text class="dk-slider-name">贴纸大小</text>
                    <text class="dk-slider-val">{{ Math.round(Number(selectedCard.bgScale ?? 52)) }}%</text>
                  </view>
                  <slider
                    class="dk-slider"
                    :value="Math.round(Number(selectedCard.bgScale ?? 52))"
                    :min="22"
                    :max="96"
                    :block-size="24"
                    :activeColor="accentColor"
                    @changing="(e) => $emit('live-patch-card', { bgScale: Number(e.detail.value) })"
                    @change="(e) => $emit('patch-card', { bgScale: Number(e.detail.value) })"
                  />
                </view>
              </template>

              <template v-else-if="imageFineTab === 'pos'">
                <view class="dk-chip-row">
                  <view
                    v-for="a in STICKER_ANCHORS"
                    :key="a.key"
                    class="dk-pill-chip"
                    :class="{ active: isAnchorActive(a) }"
                    @tap="applyAnchor(a)"
                  >
                    <text>{{ a.label }}</text>
                  </view>
                </view>
                <view class="dk-slider-box">
                  <view class="dk-slider-head">
                    <text class="dk-slider-name">左右位置</text>
                    <text class="dk-slider-val">{{ Math.round(Number(selectedCard.bgPosX ?? 86)) }}%</text>
                  </view>
                  <slider
                    class="dk-slider"
                    :value="Math.round(Number(selectedCard.bgPosX ?? 86))"
                    :min="0"
                    :max="100"
                    :block-size="24"
                    :activeColor="accentColor"
                    @changing="(e) => $emit('live-patch-card', { bgPosX: Number(e.detail.value) })"
                    @change="(e) => $emit('patch-card', { bgPosX: Number(e.detail.value) })"
                  />
                </view>
                <view class="dk-slider-box">
                  <view class="dk-slider-head">
                    <text class="dk-slider-name">上下位置</text>
                    <text class="dk-slider-val">{{ Math.round(Number(selectedCard.bgPosY ?? 86)) }}%</text>
                  </view>
                  <slider
                    class="dk-slider"
                    :value="Math.round(Number(selectedCard.bgPosY ?? 86))"
                    :min="0"
                    :max="100"
                    :block-size="24"
                    :activeColor="accentColor"
                    @changing="(e) => $emit('live-patch-card', { bgPosY: Number(e.detail.value) })"
                    @change="(e) => $emit('patch-card', { bgPosY: Number(e.detail.value) })"
                  />
                </view>
              </template>

              <template v-else>
                <view class="dk-slider-box">
                  <view class="dk-slider-head">
                    <text class="dk-slider-name">贴纸不透明度</text>
                    <text class="dk-slider-val">{{ Math.round(Number(selectedCard.bgImageOpacity ?? 100)) }}%</text>
                  </view>
                  <slider
                    class="dk-slider"
                    :value="Math.round(Number(selectedCard.bgImageOpacity ?? 100))"
                    :min="20"
                    :max="100"
                    :block-size="24"
                    :activeColor="accentColor"
                    @changing="(e) => $emit('live-patch-card', { bgImageOpacity: Number(e.detail.value) })"
                    @change="(e) => $emit('patch-card', { bgImageOpacity: Number(e.detail.value) })"
                  />
                </view>
              </template>
            </template>
          </view>
        </template>

        <!-- L2 换图主界面 -->
        <template v-else>
          <!-- 双层图层切换：背景底图（铺满/单图） vs 叠加贴纸（最多 3 张独立角位） -->
          <view class="dk-mode-seg dk-layer-seg">
            <view
              class="dk-mode-opt"
              :class="{ active: imageLayerTab === 'bg' }"
              @tap.stop="imageLayerTab = 'bg'"
            >
              <text>背景底图{{ selectedCard.bgImage ? " · 已设" : "" }}</text>
            </view>
            <view
              class="dk-mode-opt"
              :class="{ active: imageLayerTab === 'stickers' }"
              @tap.stop="imageLayerTab = 'stickers'"
            >
              <text>叠加贴纸 ({{ currentStickers.length }}/{{ MAX_CARD_STICKERS }})</text>
            </view>
          </view>

          <view>
            <!-- 叠加贴纸层（最多 3 张独立定位，支持相册上传 + 主题贴纸快选） -->
            <view v-if="imageLayerTab === 'stickers'" class="dk-panel-stack">
              <view class="dk-sticker-bar">
                <scroll-view v-if="currentStickers.length" class="dk-sticker-chips-scroll" scroll-x :show-scrollbar="false">
                  <view class="dk-sticker-chips-row">
                    <view
                      v-for="(st, idx) in currentStickers"
                      :key="st.id"
                      class="dk-st-chip"
                      :class="{ active: activeSticker && activeSticker.id === st.id }"
                      @tap.stop="activeStickerId = st.id"
                    >
                      <image
                        class="dk-st-thumb"
                        :src="stickerThumbUrl(st.url)"
                        mode="aspectFit"
                        :webp="!isGifUrl(st.url)"
                      />
                      <view class="dk-st-meta">
                        <text class="dk-st-name">贴纸 {{ idx + 1 }}</text>
                        <text class="dk-st-pos">{{ stickerCornerTag(st) }}</text>
                      </view>
                      <view class="dk-st-del" @tap.stop="handleRemoveSticker(st.id)">
                        <text>×</text>
                      </view>
                    </view>

                    <view
                      v-if="currentStickers.length < MAX_CARD_STICKERS"
                      class="dk-st-add-chip"
                      @tap.stop="$emit('pick-sticker', selectedCard)"
                    >
                      <AppIcon name="plus" :color="accentColor" :size="26" :stroke-width="2.4" raw-color />
                      <text>相册贴纸</text>
                    </view>
                  </view>
                </scroll-view>

                <view
                  v-else
                  class="dk-action-pill primary full"
                  @tap.stop="$emit('pick-sticker', selectedCard)"
                >
                  <AppIcon name="plus" :color="accentText" :size="26" :stroke-width="2.4" raw-color />
                  <text>添加相册贴纸（可叠加 {{ MAX_CARD_STICKERS }} 张，含 GIF）</text>
                </view>
              </view>

              <!-- 当前选中贴纸：5 角位 1 秒直点 + 钻入 L3 精修 -->
              <template v-if="activeSticker">
                <view class="dk-st-anchor-box">
                  <view class="dk-st-anchor-head">
                    <text class="dk-st-anchor-title">贴纸 {{ activeStickerIndex + 1 }} 停靠角位</text>
                    <text class="dk-st-anchor-tip">可与背景底图同时叠加</text>
                  </view>
                  <view class="dk-st-anchor-grid">
                    <view
                      v-for="a in MULTI_STICKER_ANCHORS"
                      :key="a.key"
                      class="dk-mood-chip"
                      :class="{ active: isActiveStickerAnchor(a) }"
                      @tap.stop="patchActiveSticker({ x: a.x, y: a.y })"
                    >
                      <text>{{ a.label }}</text>
                    </view>
                  </view>
                </view>

                <view class="dk-drill-row" @tap="openStickerFinePage">
                  <view class="dk-drill-left">
                    <AppIcon name="sliders" :color="accentColor" :size="26" raw-color />
                    <text class="dk-drill-title">精细调整贴纸 {{ activeStickerIndex + 1 }}</text>
                    <text class="dk-drill-sub">大小 · 位置 · 形状 · 透明</text>
                  </view>
                  <text class="dk-drill-arrow">›</text>
                </view>
              </template>

              <!-- 主题贴纸库快选（点击直接叠加一张） -->
              <view class="dk-lib-box">
                <view class="dk-lib-head">
                  <text class="dk-lib-title">点一下叠加主题贴纸</text>
                  <text class="dk-lib-sub">{{ currentStickers.length }}/{{ MAX_CARD_STICKERS }} 张</text>
                </view>
                <scroll-view class="dk-lib-scroll" scroll-x :show-scrollbar="false">
                  <view class="dk-lib-row">
                    <view
                      v-for="item in officialAssetLib.stickers"
                      :key="'add-' + item.id"
                      class="dk-lib-item is-sticker"
                      :class="{ disabled: currentStickers.length >= MAX_CARD_STICKERS }"
                      @tap.stop="$emit('add-sticker-asset', item)"
                    >
                      <view class="dk-lib-thumb-wrap is-sticker">
                        <image
                          class="dk-lib-thumb"
                          :src="item.thumb"
                          mode="aspectFit"
                          :webp="!item.isGif"
                          lazy-load
                        />
                        <view class="dk-lib-plus">
                          <text>+</text>
                        </view>
                      </view>
                      <text class="dk-lib-name">{{ item.label }}</text>
                    </view>

                    <view
                      v-if="lockedOfficialCount > 0"
                      class="dk-lib-item dk-lib-more"
                      @tap.stop="$emit('open-theme-store')"
                    >
                      <view class="dk-lib-more-box">
                        <AppIcon name="sparkles" :color="accentColor" :size="28" raw-color />
                        <text class="dk-lib-more-txt">解锁更多</text>
                      </view>
                      <text class="dk-lib-name">+{{ lockedOfficialCount }}套主题 ›</text>
                    </view>
                  </view>
                </scroll-view>
              </view>
            </view>

            <!-- 背景底图层（原有铺满底图/素材库/风格预设体验） -->
            <view v-else class="dk-panel-stack">
              <view v-if="extractedPalette" class="dk-extract-card">
                <view class="dk-extract-top">
                  <view class="dk-extract-title-row">
                    <AppIcon name="sparkles" :color="accentColor" :size="24" raw-color />
                    <text class="dk-extract-title">已提取图片配色</text>
                  </view>
                  <view class="dk-extract-btn" @tap="$emit('apply-extracted-all', extractedPalette)">
                    <text>一键配全屏</text>
                  </view>
                </view>
                <view class="dk-extract-swatches">
                  <view
                    class="dk-ex-dot"
                    :style="{ background: extractedPalette.bgColor, color: extractedPalette.isDark ? '#fff' : '#334155' }"
                    @tap="$emit('apply-extracted-part', { part: 'bg', palette: extractedPalette })"
                  >
                    <text>页背景</text>
                  </view>
                  <view
                    class="dk-ex-dot"
                    :style="{ background: extractedPalette.accentColor, color: '#fff' }"
                    @tap="$emit('apply-extracted-part', { part: 'accent', palette: extractedPalette })"
                  >
                    <text>强调色</text>
                  </view>
                  <view
                    class="dk-ex-dot"
                    :style="{ background: extractedPalette.cardBg, color: extractedPalette.isDark ? '#fff' : '#334155' }"
                    @tap="$emit('apply-extracted-part', { part: 'card', palette: extractedPalette })"
                  >
                    <text>卡底色</text>
                  </view>
                  <view
                    class="dk-ex-dot"
                    :style="{ background: extractedPalette.softCardBg, color: extractedPalette.isDark ? '#fff' : '#334155' }"
                    @tap="$emit('apply-extracted-part', { part: 'softCard', palette: extractedPalette })"
                  >
                    <text>高亮卡</text>
                  </view>
                </view>
              </view>

              <view class="dk-img-actions">
                <view class="dk-action-pill primary" @tap="$emit('pick-image', selectedCard)">
                  <AppIcon name="image" :color="accentText" :size="26" raw-color />
                  <text>{{ selectedCard.bgImage ? "换相册图（含GIF）" : "选相册图（含GIF）" }}</text>
                </view>
                <view
                  v-if="selectedCard.bgImage"
                  class="dk-action-pill danger"
                  @tap="$emit('clear-image', selectedCard)"
                >
                  <text>清除图</text>
                </view>
              </view>

              <view class="dk-lib-box">
                <view class="dk-lib-head">
                  <text class="dk-lib-title">主题素材库</text>
                  <view class="dk-lib-tabs">
                    <view
                      class="dk-lib-tab"
                      :class="{ active: assetLibTab === 'bg' }"
                      @tap.stop="assetLibTab = 'bg'"
                    >
                      <text>图文背景</text>
                    </view>
                    <view
                      class="dk-lib-tab"
                      :class="{ active: assetLibTab === 'sticker' }"
                      @tap.stop="assetLibTab = 'sticker'"
                    >
                      <text>卡通贴纸</text>
                    </view>
                  </view>
                </view>
                <scroll-view class="dk-lib-scroll" scroll-x :show-scrollbar="false">
                  <view class="dk-lib-row">
                    <view
                      v-for="item in activeLibItems"
                      :key="item.id"
                      class="dk-lib-item"
                      :class="{
                        'is-sticker': assetLibTab === 'sticker',
                        active: (selectedCard.bgImage || '') === item.url,
                      }"
                      @tap.stop="$emit('apply-theme-asset', item)"
                    >
                      <view class="dk-lib-thumb-wrap" :class="{ 'is-sticker': assetLibTab === 'sticker' }">
                        <image
                          class="dk-lib-thumb"
                          :src="item.thumb"
                          :mode="assetLibTab === 'sticker' ? 'aspectFit' : 'aspectFill'"
                          :webp="!item.isGif"
                          lazy-load
                        />
                        <view v-if="item.tag" class="dk-lib-badge" :class="{ gif: item.isGif }">
                          <text>{{ item.tag }}</text>
                        </view>
                      </view>
                      <text class="dk-lib-name">{{ item.label }}</text>
                    </view>

                    <view
                      v-if="lockedOfficialCount > 0"
                      class="dk-lib-item dk-lib-more"
                      @tap.stop="$emit('open-theme-store')"
                    >
                      <view class="dk-lib-more-box">
                        <AppIcon name="sparkles" :color="accentColor" :size="28" raw-color />
                        <text class="dk-lib-more-txt">解锁更多</text>
                      </view>
                      <text class="dk-lib-name">+{{ lockedOfficialCount }}套主题 ›</text>
                    </view>
                  </view>
                </scroll-view>
              </view>

              <template v-if="selectedCard.bgImage">
                <view class="dk-mode-seg">
                  <view
                    class="dk-mode-opt"
                    :class="{ active: !isStickerMode }"
                    @tap.stop="switchImageMode('cover')"
                  >
                    <text>铺满背景</text>
                  </view>
                  <view
                    class="dk-mode-opt"
                    :class="{ active: isStickerMode }"
                    @tap.stop="switchImageMode('sticker')"
                  >
                    <text>自由贴纸</text>
                  </view>
                </view>

                <view v-if="!isStickerMode" class="dk-mood-row">
                  <view
                    v-for="m in COVER_MOOD_PRESETS"
                    :key="m.key"
                    class="dk-mood-chip"
                    :class="{ active: isCoverMoodActive(m) }"
                    @tap.stop="applyCoverMood(m)"
                  >
                    <text>{{ m.label }}</text>
                  </view>
                </view>

                <view class="dk-drill-row" @tap="openImageFinePage">
                  <view class="dk-drill-left">
                    <AppIcon name="sliders" :color="accentColor" :size="26" raw-color />
                    <text class="dk-drill-title">精细调整画面</text>
                    <text class="dk-drill-sub">{{ isStickerMode ? "大小 · 位置 · 形状" : "缩放 · 焦点 · 遮罩" }}</text>
                  </view>
                  <text class="dk-drill-arrow">›</text>
                </view>
              </template>
            </view>
          </view>
        </template>
      </template>

      <!-- L2 配色（L2 精选大色点 → L3 独立无卡顿自由取色专页） -->
      <template v-else-if="selectedCard && activeTab === 'color'">
        <view class="dk-mode-seg">
          <view class="dk-mode-opt" :class="{ active: colorRole === 'bg' }" @tap="colorRole = 'bg'">
            <text>卡片底色</text>
          </view>
          <view class="dk-mode-opt" :class="{ active: colorRole === 'text' }" @tap="colorRole = 'text'">
            <text>卡片文字</text>
          </view>
        </view>

        <scroll-view
          class="dk-color-scroll"
          scroll-x
          enhanced
          :bounces="false"
          scroll-with-animation
          :scroll-left="colorRole === 'bg' ? bgColorScrollLeft : textColorScrollLeft"
          :show-scrollbar="false"
          @scroll="(e) => (colorRole === 'bg' ? onBgColorScroll(e) : onTextColorScroll(e))"
        >
          <view class="dk-swatch-row">
            <view
              class="dk-swatch rainbow"
              :class="{ active: colorRole === 'bg' ? isCustomCardBg : isCustomCardText }"
              @tap.stop="openCardCustomColor"
            >
              <view
                v-if="colorRole === 'bg' ? isCustomCardBg : isCustomCardText"
                class="dk-rainbow-inner"
                :style="{ background: colorRole === 'bg' ? selectedCard.bgColor : selectedCard.textColor }"
              ></view>
              <AppIcon v-else name="palette" color="#ffffff" :size="28" raw-color />
            </view>
            <view
              v-for="(hex, idx) in (colorRole === 'bg' ? QUICK_CARD_BG_COLORS : QUICK_CARD_TEXT_COLORS)"
              :key="hex || ('auto-' + colorRole)"
              :id="(colorRole === 'bg' ? 'dk-bg-sw-' : 'dk-tx-sw-') + idx"
              class="dk-swatch"
              :class="{
                active: ((colorRole === 'bg' ? selectedCard.bgColor : selectedCard.textColor) || '') === hex,
                auto: !hex,
              }"
              :style="hex ? { background: hex } : {}"
              @tap.stop="pickPresetCardColor(colorRole === 'bg' ? 'bgColor' : 'textColor', hex, idx)"
            >
              <text v-if="!hex" class="dk-auto-txt">{{ colorRole === "bg" ? "默认" : "自动" }}</text>
            </view>
          </view>
        </scroll-view>

        <view v-if="colorRole === 'bg'" class="dk-slider-box compact-top">
          <view class="dk-slider-head">
            <text class="dk-slider-name">底色不透明度</text>
            <text class="dk-slider-val">{{ Math.round(Number(selectedCard.bgOpacity ?? 94)) }}%</text>
          </view>
          <slider
            class="dk-slider"
            :value="Math.round(Number(selectedCard.bgOpacity ?? 94))"
            :min="20"
            :max="100"
            :block-size="24"
            :activeColor="accentColor"
            @changing="(e) => $emit('live-patch-card', { bgOpacity: Number(e.detail.value) })"
            @change="(e) => $emit('patch-card', { bgOpacity: Number(e.detail.value) })"
          />
        </view>
      </template>

      <!-- L2 可视化格数尺寸直接选 -->
      <template v-else-if="selectedCard && activeTab === 'size'">
        <view class="dk-span-grid">
          <view
            v-for="sp in GRID_SPANS"
            :key="sp.key"
            class="dk-span-card"
            :class="{ active: selectedCard.span === sp.key }"
            @tap="$emit('set-span', { card: selectedCard, span: sp.key })"
          >
            <view class="dk-span-preview">
              <view
                class="dk-span-block"
                :style="{
                  width: `${Math.round((sp.cols / 12) * 100)}%`,
                  height: sp.rows > 1 ? '44rpx' : '22rpx',
                }"
              ></view>
            </view>
            <text class="dk-span-name">{{ sp.label }}</text>
            <text class="dk-span-desc">{{ sp.desc }}</text>
          </view>
        </view>
      </template>

      <!-- L2 排版与卡片内容（直接复用可拖拽抽屉，即改即生效，无底部保存/取消） -->
      <template v-else-if="selectedCard && activeTab === 'layout'">
        <DockLayoutPanel
          :selected-card="selectedCard"
          :raw-card="rawCardObj"
          :slides="selectedSlides"
          :active-slide-index="activeSlideIndex"
          :initial-sub-tab="layoutSubTab"
          :wallets="wallets"
          :wishes="wishes"
          :categories="categories"
          :calculators="calculators"
          :books="books"
          :members="members"
          :is-personal-book="isPersonalBook"
          :accent-color="accentColor"
          @patch-card="(p) => $emit('patch-card', p)"
          @live-patch-card="(p) => $emit('live-patch-card', p)"
          @patch-card-cfg="(p) => $emit('patch-card-cfg', p)"
          @select-slide="(idx) => $emit('select-slide', idx)"
          @pick-image="(c) => $emit('pick-image', c)"
          @content-resize="measureContentHeight"
        />
      </template>
          </view>
          <!-- 底部补偿尾撑：抽屉下移露出精简/标准高度时，依然能平滑滚到底部最后一项 -->
          <view class="dk-scroll-tail" :style="{ height: currentHiddenOffsetPx + 'px' }"></view>
        </scroll-view>
      </view>
    </view>

      <!-- 底部占位，精确对齐下方固定 4 Tab 栏高度 -->
      <view class="dk-bar-placeholder" :style="{ height: dockBarHeightPx + 'px' }"></view>
    </view>

    <!-- 底层固定 4 Tab 栏（永远钉死在屏幕底部，拖拽上层抽屉时纹丝不动） -->
    <view class="dk-bar-fixed" :class="{ 'has-open-sheet': Boolean(activeTab) }">
    <!-- 全局装扮 ↔ 单卡编辑 模式指示与一键切换条（抽屉展开或收起时均常驻可见） -->
    <view class="dk-mode-bar">
      <template v-if="selectedCard">
        <view class="dk-mode-switch-btn" @tap="switchToGlobalMode">
          <text>‹ 切回全局装扮</text>
        </view>
        <view class="dk-mode-pill is-card">
          <view class="dk-mode-dot"></view>
          <text class="dk-mode-pill-txt">单卡 · {{ cardLabel }}</text>
        </view>
      </template>
      <template v-else>
        <view class="dk-mode-pill is-global">
          <view class="dk-mode-dot"></view>
          <text class="dk-mode-pill-txt">全局装扮</text>
        </view>
        <text class="dk-mode-hint">轻点上方任意卡片可单独编辑</text>
      </template>
    </view>

    <!-- 底部主 Dock 栏：全局 4 Tab 与单卡 5 Tab（含总览）保持完全一致的高度、图标尺寸与激活态视觉 -->
    <view v-if="selectedCard" class="dk-bar cols-5">
      <view
        class="dk-btn"
        :class="{ active: activeTab === 'overview' || activeTab === 'type' }"
        @tap="toggleTab('overview')"
      >
        <view class="dk-btn-ic">
          <AppIcon
            :name="cardTypeMeta.icon"
            :color="activeTab === 'overview' || activeTab === 'type' ? accentText : iconMuted"
            :size="34"
            raw-color
          />
        </view>
        <text class="dk-btn-txt">总览</text>
      </view>
      <view
        class="dk-btn"
        :class="{ active: activeTab === 'image' }"
        @tap="toggleTab('image')"
      >
        <view class="dk-btn-ic">
          <AppIcon name="image" :color="activeTab === 'image' ? accentText : iconMuted" :size="34" raw-color />
          <view v-if="hasCardImageOrSticker && activeTab !== 'image'" class="dk-btn-dot"></view>
        </view>
        <text class="dk-btn-txt">换图</text>
      </view>
      <view
        class="dk-btn"
        :class="{ active: activeTab === 'color' }"
        @tap="toggleTab('color')"
      >
        <view class="dk-btn-ic">
          <view
            v-if="selectedCard.bgColor"
            class="dk-btn-color-dot"
            :style="{ background: selectedCard.bgColor }"
          ></view>
          <AppIcon v-else name="palette" :color="activeTab === 'color' ? accentText : iconMuted" :size="34" raw-color />
        </view>
        <text class="dk-btn-txt">配色</text>
      </view>
      <view
        class="dk-btn"
        :class="{ active: activeTab === 'size' }"
        @tap="toggleTab('size')"
      >
        <view class="dk-btn-ic">
          <AppIcon name="grid" :color="activeTab === 'size' ? accentText : iconMuted" :size="34" raw-color />
        </view>
        <text class="dk-btn-txt">尺寸</text>
      </view>
      <view
        class="dk-btn"
        :class="{ active: activeTab === 'layout' }"
        @tap="openLayoutTypoTab"
      >
        <view class="dk-btn-ic">
          <AppIcon name="sliders" :color="activeTab === 'layout' ? accentText : iconMuted" :size="34" raw-color />
        </view>
        <text class="dk-btn-txt">排版</text>
      </view>
    </view>

    <view v-else class="dk-bar cols-4">
      <view
        class="dk-btn"
        :class="{ active: activeTab === 'official' }"
        @tap="toggleTab('official')"
      >
        <view class="dk-btn-ic">
          <AppIcon name="sparkles" :color="activeTab === 'official' ? accentText : iconMuted" :size="34" raw-color />
        </view>
        <text class="dk-btn-txt">风格主题</text>
      </view>
      <view
        class="dk-btn"
        :class="{ active: activeTab === 'suites' }"
        @tap="toggleTab('suites')"
      >
        <view class="dk-btn-ic">
          <AppIcon name="layout" :color="activeTab === 'suites' ? accentText : iconMuted" :size="34" raw-color />
        </view>
        <text class="dk-btn-txt">布局推荐</text>
      </view>
      <view
        class="dk-btn"
        :class="{ active: activeTab === 'bg' }"
        @tap="toggleTab('bg')"
      >
        <view class="dk-btn-ic">
          <AppIcon name="palette" :color="activeTab === 'bg' ? accentText : iconMuted" :size="34" raw-color />
        </view>
        <text class="dk-btn-txt">全局背景</text>
      </view>
      <view
        class="dk-btn"
        :class="{ active: activeTab === 'add' }"
        @tap="toggleTab('add')"
      >
        <view class="dk-btn-ic">
          <AppIcon name="plus" :color="activeTab === 'add' ? accentText : iconMuted" :size="34" :stroke-width="2.3" raw-color />
        </view>
        <text class="dk-btn-txt">加卡片/钮</text>
      </view>
    </view>
    </view>
  </view>
</template>

<!-- #ifdef MP-WEIXIN -->
<script module="dockDrag" lang="wxs" src="./dockDrag.wxs"></script>
<!-- #endif -->

<script setup>
import { computed, getCurrentInstance, nextTick, ref, watch } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { useRealWeChatUser } from "@/utils/clientEnv.js";
import HsvColorPad from "@/components/HsvColorPad/HsvColorPad.vue";
import DockAddPanel from "./DockAddPanel.vue";
import DockGlobalBgPanel from "./DockGlobalBgPanel.vue";
import DockLayoutPanel from "./DockLayoutPanel.vue";
import { useScrollCenter } from "@/utils/scrollCenter.js";
import {
  CARD_TYPE_CATALOG,
  GRID_SPANS,
  HOME_STYLE_SUITES,
  MAX_CARD_STICKERS,
  QUICK_CARD_BG_COLORS,
  QUICK_CARD_TEXT_COLORS,
  STICKER_RADIUS_OPTIONS,
  getSpanMeta,
} from "@/utils/homeLayout.js";
import { buildOptimizedImageUrl, isGifImageUrl } from "@/utils/imageOptimize.js";
import { listOfficialImageAssets, useOfficialThemeCatalog } from "@/utils/officialThemes.js";
import { useThemeEntitlements } from "@/utils/referral.js";

const { previews: officialPacks } = useOfficialThemeCatalog();
const { checkPackUnlocked } = useThemeEntitlements();

const availableOfficialPacks = computed(() =>
  (officialPacks.value || []).filter((pack) => checkPackUnlocked(pack))
);
const lockedOfficialCount = computed(() =>
  Math.max(0, (officialPacks.value || []).length - availableOfficialPacks.value.length)
);

const instance = getCurrentInstance();

const props = defineProps({
  visible: { type: Boolean, default: false },
  selectedCard: { type: Object, default: null },
  rawSelectedCard: { type: Object, default: null },
  selectedSlides: { type: Array, default: () => [] },
  activeSlideIndex: { type: Number, default: 0 },
  activeSuiteKey: { type: String, default: "" },
  activeOfficialKey: { type: String, default: "" },
  extractedPalette: { type: Object, default: null },
  imageUrlMap: { type: Object, default: () => ({}) },
  initialCustomTheme: { type: Object, default: () => ({}) },
  fabStyle: { type: String, default: "circle" },
  fabIcon: { type: String, default: "edit" },
  fabImage: { type: String, default: "" },
  fabImageFit: { type: String, default: "circle" },
  wallets: { type: Array, default: () => [] },
  wishes: { type: Array, default: () => [] },
  categories: { type: Array, default: () => [] },
  calculators: { type: Array, default: () => [] },
  books: { type: Array, default: () => [] },
  members: { type: Array, default: () => [] },
  isPersonalBook: { type: Boolean, default: true },
  accentColor: { type: String, default: "#ff5c93" },
  accentText: { type: String, default: "#ffffff" },
  iconMuted: { type: String, default: "#5a7c9a" },
});

const emit = defineEmits([
  "apply-suite",
  "apply-official-pack",
  "open-theme-store",
  "apply-theme-asset",
  "live-custom-theme",
  "commit-custom-theme",
  "add-card",
  "change-fab-style",
  "change-fab-icon",
  "pick-fab-image",
  "clear-fab-image",
  "change-fab-image-fit",
  "pick-image",
  "clear-image",
  "pick-sticker",
  "add-sticker-asset",
  "remove-sticker",
  "patch-card",
  "patch-card-cfg",
  "change-card-type",
  "duplicate-card",
  "delete-card",
  "live-patch-card",
  "cancel-live-patch",
  "select-slide",
  "sync-style-all",
  "set-span",
  "apply-extracted-all",
  "apply-extracted-part",
  "exit-card-mode",
  "height-change",
]);

const COVER_MOOD_PRESETS = [
  { key: "vivid", label: "原图鲜明", opacity: 100, mask: 0 },
  { key: "soft", label: "柔光图文", opacity: 94, mask: 14 },
  { key: "watermark", label: "淡雅水印", opacity: 48, mask: 12 },
  { key: "contrast", label: "护眼对比", opacity: 90, mask: 38 },
];

const COVER_ANCHORS = [
  { key: "top", label: "偏上", x: 50, y: 18 },
  { key: "center", label: "居中", x: 50, y: 50 },
  { key: "bottom", label: "偏下", x: 50, y: 82 },
  { key: "left", label: "偏左", x: 18, y: 50 },
  { key: "right", label: "偏右", x: 82, y: 50 },
];

const STICKER_ANCHORS = [
  { key: "rb", label: "右下", x: 88, y: 88 },
  { key: "rt", label: "右上", x: 88, y: 14 },
  { key: "lb", label: "左下", x: 12, y: 88 },
  { key: "lt", label: "左上", x: 12, y: 14 },
  { key: "ct", label: "居中", x: 50, y: 50 },
];

const MULTI_STICKER_ANCHORS = [
  { key: "lt", label: "左上", x: 12, y: 14 },
  { key: "lb", label: "左下", x: 12, y: 88 },
  { key: "rt", label: "右上", x: 88, y: 14 },
  { key: "rb", label: "右下", x: 88, y: 88 },
  { key: "ct", label: "居中", x: 50, y: 50 },
];

const STICKER_FINE_TABS = [
  { key: "frame", label: "形状与大小" },
  { key: "pos", label: "位置停靠" },
  { key: "tone", label: "透明度" },
];

const CAT_PERIOD_QUICK = [
  { key: "day", label: "日" },
  { key: "week", label: "周" },
  { key: "month", label: "月" },
  { key: "year", label: "年" },
  { key: "total", label: "总" },
];

const normalizedQuickCatPeriod = computed(() => {
  const p = String(rawCardObj.value?.cfg?.period || "month");
  return p === "all" ? "total" : p;
});

const quickMemberOptions = computed(() => {
  if (props.isPersonalBook) return [];
  const list = Array.isArray(props.members) ? props.members : [];
  if (!list.length) return [];
  const opts = [{ key: "", label: "全部成员" }];
  for (const m of list) {
    if (m?.accountId == null) continue;
    const name = String(m.displayName || "成员").trim() || "成员";
    opts.push({
      key: m.currentUser ? "mine" : String(m.accountId),
      label: m.currentUser ? `${name}(我)` : name,
    });
  }
  return opts;
});

const activeQuickMemberId = computed(() => {
  const raw = String(rawCardObj.value?.cfg?.memberId ?? "").trim();
  if (!raw || raw === "all") return "";
  const list = Array.isArray(props.members) ? props.members : [];
  const cur = list.find((m) => m?.currentUser);
  if (cur && String(cur.accountId) === raw) return "mine";
  return raw;
});

const PERIOD_QUICK_OPTIONS = [
  { key: "day", label: "今日" },
  { key: "week", label: "本周" },
  { key: "month", label: "本月" },
  { key: "year", label: "今年" },
];

const PERIOD_DISPLAY_MODE_OPTIONS = [
  { key: "both", label: "收支都看" },
  { key: "expense", label: "仅看支出" },
  { key: "income", label: "仅看收入" },
];

const BUDGET_QUICK_PRESETS = [
  { key: "all", label: "所有账本" },
  { key: "personal", label: "个人账本" },
  { key: "shared", label: "共享账本" },
];
const { isRealUser } = useRealWeChatUser();
const visibleBudgetQuickPresets = computed(() =>
  isRealUser.value ? BUDGET_QUICK_PRESETS : BUDGET_QUICK_PRESETS.filter((o) => o.key !== "shared")
);

const SUMMARY_QUICK_FIELDS = [
  { key: "expense", label: "支出" },
  { key: "income", label: "收入" },
  { key: "balance", label: "结余" },
  { key: "count", label: "笔数" },
];

const RECENT_QUICK_FILTERS = [
  { key: "all", label: "全部" },
  { key: "expense", label: "仅支出" },
  { key: "mine", label: "仅本人" },
];

const POSTER_QUICK_MODES = [
  { key: "pure", label: "纯图画报" },
  { key: "slogan", label: "带标语" },
  { key: "date", label: "今日日期" },
];

const FALLBACK_EXPENSE_CATS = [
  { categoryKey: "cat_food", categoryName: "餐饮" },
  { categoryKey: "cat_travel", categoryName: "交通" },
  { categoryKey: "cat_shopping", categoryName: "购物" },
  { categoryKey: "cat_life", categoryName: "日常" },
  { categoryKey: "cat_play", categoryName: "娱乐" },
  { categoryKey: "cat_medical", categoryName: "医疗" },
];

const FALLBACK_INCOME_CATS = [
  { categoryKey: "salary", categoryName: "工资" },
  { categoryKey: "bonus", categoryName: "奖金" },
  { categoryKey: "cat_asset_income", categoryName: "理财" },
  { categoryKey: "refund", categoryName: "退款" },
];

const SNAP_ORDER = ["mini", "mid", "full"];

const activeTab = ref(""); // "" | "official" | "suites" | "bg" | "add" | "overview" | "type" | "image" | "color" | "size" | "layout"
const subPage = ref(""); // "" | "image-fine" | "sticker-fine" | "color-custom" | "global-color-custom"
const snapLevel = ref("mid"); // "mini" | "mid" | "full"
const layoutSubTab = ref("typo"); // "typo" | "content"
const globalColorTarget = ref("bg"); // "bg" | "accent"
const imageLayerTab = ref("bg"); // "bg" | "stickers"
const assetLibTab = ref("bg"); // "bg" | "sticker"
const imageFineTab = ref("frame"); // "frame" | "pos" | "tone"
const stickerFineTab = ref("frame"); // "frame" | "pos" | "tone"
const activeStickerId = ref("");
const colorRole = ref("bg"); // "bg" | "text"
const cardHsvPadRef = ref(null);
const globalBgPanelRef = ref(null);

const windowHeightPx = ref(780);
const contentHeightPx = ref(0);
const sheetReady = ref(false);
const dockBarHeightPx = ref(88);
try {
  const info = uni.getWindowInfo ? uni.getWindowInfo() : uni.getSystemInfoSync?.();
  if (info?.windowHeight > 400) windowHeightPx.value = Math.round(info.windowHeight);
} catch (_) {}

const baseFullHeightPx = computed(() => Math.max(380, Math.round((windowHeightPx.value || 780) * 0.62)));

const heightStops = computed(() => {
  const h = windowHeightPx.value || 780;
  const baseMini = Math.max(150, Math.round(h * 0.24));
  const baseMid = Math.max(276, Math.round(h * 0.42));
  const baseFull = baseFullHeightPx.value;
  const cH = contentHeightPx.value;
  const capMax = cH > 20 ? Math.min(baseFull, cH) : baseFull;
  return {
    mini: Math.min(baseMini, capMax),
    mid: Math.min(baseMid, capMax),
    full: capMax,
  };
});

const snapHeightPx = computed(() => {
  const s = heightStops.value;
  if (snapLevel.value === "mini") return s.mini;
  if (snapLevel.value === "full") return s.full;
  return s.mid;
});

const currentHiddenOffsetPx = computed(() =>
  Math.max(0, baseFullHeightPx.value - snapHeightPx.value)
);

const DEFAULT_TAB_HEIGHT = {
  overview: 168,
  official: 170,
  suites: 170,
  size: 204,
  color: 230,
  bg: 330,
  image: 360,
  layout: 360,
  type: 340,
  add: 420,
};

const estimatedTabHeight = (tab) => DEFAULT_TAB_HEIGHT[tab] || 220;

const dragPropStr = computed(() => {
  const effectiveContentH = contentHeightPx.value > 20
    ? contentHeightPx.value
    : (activeTab.value ? estimatedTabHeight(activeTab.value) : 0);
  return `${snapLevel.value}:${activeTab.value && sheetReady.value ? 1 : 0}:${windowHeightPx.value}:${effectiveContentH}`;
});

const isStaticColorStage = computed(
  () => subPage.value === "color-custom" || subPage.value === "global-color-custom"
);

const globalColorTitle = computed(() =>
  globalColorTarget.value === "accent" ? "自由调按钮强调色" : "自由调页面背景色"
);

const noop = () => {};

let grabStartY = 0;
let cardCustomColorBackup = "";
let cardCustomColorDraft = "";

const rawCardObj = computed(() => props.rawSelectedCard || props.selectedCard || {});

const cardTypeMeta = computed(() =>
  CARD_TYPE_CATALOG.find((x) => x.type === rawCardObj.value?.type) || CARD_TYPE_CATALOG[0]
);

const snapHintText = computed(() => {
  if (snapLevel.value === "mini") return "精简预览 · 上滑展开";
  if (snapLevel.value === "full") return "展开态 · 下滑看首页";
  return "上下拖握柄调高度";
});

const imageFineTabs = computed(() =>
  isStickerMode.value
    ? [
        { key: "frame", label: "形状与大小" },
        { key: "pos", label: "位置停靠" },
        { key: "tone", label: "透明度" },
      ]
    : [
        { key: "frame", label: "构图与缩放" },
        { key: "pos", label: "画面焦点" },
        { key: "tone", label: "透明与遮罩" },
      ]
);

const officialAssetLib = computed(() =>
  listOfficialImageAssets(props.activeOfficialKey, {
    isPackUnlocked: (pack) => checkPackUnlocked(pack),
  })
);
const activeLibItems = computed(() =>
  assetLibTab.value === "sticker"
    ? officialAssetLib.value.stickers
    : officialAssetLib.value.backgrounds
);

// ===== 9 种卡片 L1 1秒快控计算与处理 =====
const activeWalletList = computed(() =>
  (props.wallets || []).filter((w) => w && !w.archived)
);
const selectedWalletIds = computed(() => {
  const list = rawCardObj.value?.cfg?.walletIds;
  if (Array.isArray(list) && list.length) return list.map(String);
  return [String(rawCardObj.value?.cfg?.walletId || "ALL")];
});

const activeWishList = computed(() =>
  (props.wishes || []).filter(Boolean)
);
const selectedWishIds = computed(() => {
  const list = rawCardObj.value?.cfg?.wishIds;
  if (Array.isArray(list) && list.length) {
    return list.map(String).filter((x) => x && x !== "AUTO" && x !== "ALL");
  }
  const single = String(rawCardObj.value?.cfg?.wishId || "AUTO").trim();
  if (single && single !== "AUTO" && single !== "ALL") return [single];
  return [];
});
const toggleQuickWish = (idStr) => {
  const cur = [...selectedWishIds.value];
  const idx = cur.indexOf(idStr);
  if (idx >= 0) cur.splice(idx, 1);
  else cur.push(idStr);
  patchQuickCfg({
    wishId: cur.length ? cur[0] : "AUTO",
    wishIds: cur,
  });
};

const activeCalcList = computed(() =>
  (props.calculators || []).filter((c) => c && !c.archived)
);
const selectedCalcIds = computed(() => {
  const list = rawCardObj.value?.cfg?.calculatorIds;
  if (Array.isArray(list) && list.length) return list.map(String);
  return activeCalcList.value.length ? [String(activeCalcList.value[0].id)] : [];
});

const quickCategoryOptions = computed(() => {
  const isIncome = rawCardObj.value?.cfg?.entryType === "INCOME";
  const fromOverview = (props.categories || []).filter((c) => {
    const t = c?.type || c?.entryType || "EXPENSE";
    return isIncome ? t === "INCOME" : t !== "INCOME";
  });
  const base = fromOverview.length
    ? fromOverview.map((c) => ({
        categoryKey: c.categoryKey || c.key,
        categoryName: c.categoryName || c.name,
      }))
    : (isIncome ? FALLBACK_INCOME_CATS : FALLBACK_EXPENSE_CATS);
  const seen = new Set();
  return base.filter((x) => {
    if (!x.categoryKey || seen.has(x.categoryKey)) return false;
    seen.add(x.categoryKey);
    return true;
  });
});

const activeQuickPeriods = computed(() => {
  const list = rawCardObj.value?.cfg?.periods;
  if (Array.isArray(list) && list.length) return list;
  return [rawCardObj.value?.cfg?.period || "year"];
});

const activeQuickPeriodDisplayMode = computed(() => {
  const mode = rawCardObj.value?.cfg?.displayMode;
  return mode === "expense" || mode === "income" ? mode : "both";
});

const activeQuickSummaryFields = computed(() => {
  const list = rawCardObj.value?.cfg?.fields;
  if (Array.isArray(list) && list.length) return list;
  return ["expense", "income", "balance"];
});

const hasExplicitBudgetSlides = computed(
  () => Array.isArray(rawCardObj.value?.cfg?.budgetSlides) && rawCardObj.value.cfg.budgetSlides.length > 0
);

const patchQuickCfg = (cfgPatch) => {
  emit("patch-card-cfg", cfgPatch);
};

const toggleQuickWallet = (idStr) => {
  if (idStr === "ALL") {
    patchQuickCfg({ walletId: "ALL", walletIds: [] });
    return;
  }
  const cur = selectedWalletIds.value.filter((x) => x !== "ALL");
  const idx = cur.indexOf(idStr);
  if (idx >= 0) {
    if (cur.length <= 1) return;
    cur.splice(idx, 1);
  } else {
    cur.push(idStr);
  }
  patchQuickCfg({ walletId: cur[0] || "ALL", walletIds: cur });
};

const toggleQuickCalc = (idStr) => {
  const cur = [...selectedCalcIds.value];
  const idx = cur.indexOf(idStr);
  if (idx >= 0) {
    if (cur.length <= 1) return;
    cur.splice(idx, 1);
  } else {
    cur.push(idStr);
  }
  patchQuickCfg({ calculatorIds: cur });
};

const switchQuickCatEntryType = (nextType) => {
  const isInc = nextType === "INCOME";
  const first = (isInc ? FALLBACK_INCOME_CATS : FALLBACK_EXPENSE_CATS)[0];
  patchQuickCfg({
    entryType: nextType,
    categoryKey: first.categoryKey,
    categoryName: first.categoryName,
  });
};

const toggleQuickPeriod = (key) => {
  const cur = [...activeQuickPeriods.value];
  const idx = cur.indexOf(key);
  if (idx >= 0) {
    if (cur.length <= 1) return;
    cur.splice(idx, 1);
  } else {
    cur.push(key);
  }
  patchQuickCfg({ periods: cur, period: cur[0] });
};

const toggleQuickSummaryField = (key) => {
  const cur = [...activeQuickSummaryFields.value];
  const idx = cur.indexOf(key);
  if (idx >= 0) {
    if (cur.length <= 1) return;
    cur.splice(idx, 1);
  } else {
    cur.push(key);
  }
  patchQuickCfg({ fields: cur });
};

const {
  scrollLeft: suiteScrollLeft,
  onScroll: onSuiteScroll,
  centerById: centerSuiteById,
} = useScrollCenter(".dk-suite-scroll", instance);

const {
  scrollLeft: bgColorScrollLeft,
  onScroll: onBgColorScroll,
  centerById: centerBgColorById,
} = useScrollCenter(".dk-color-scroll", instance);

const {
  scrollLeft: textColorScrollLeft,
  onScroll: onTextColorScroll,
  centerById: centerTextColorById,
} = useScrollCenter(".dk-color-scroll", instance);

const showSlideBar = computed(
  () =>
    Boolean(props.selectedCard) &&
    (props.selectedSlides || []).length > 1 &&
    ["overview", "image", "color", "layout"].includes(activeTab.value)
);

const stepSlide = (delta) => {
  const len = (props.selectedSlides || []).length;
  if (len <= 1) return;
  const next = Math.max(0, Math.min(len - 1, Number(props.activeSlideIndex || 0) + delta));
  if (next !== props.activeSlideIndex) {
    emit("select-slide", next);
  }
};

let lastEmittedDockHeight = 0;
const emitDockHeight = () => {
  const slideExtra = showSlideBar.value ? 44 : 0;
  const visiblePanel = activeTab.value ? (snapHeightPx.value + 72 + slideExtra) : 0;
  const nextH = Math.round(dockBarHeightPx.value + visiblePanel);
  if (Math.abs(nextH - lastEmittedDockHeight) <= 2) return;
  lastEmittedDockHeight = nextH;
  emit("height-change", nextH);
};

const measureDockBarHeight = () => {
  if (!props.visible) return;
  nextTick(() => {
    try {
      const q = instance?.proxy ? uni.createSelectorQuery().in(instance.proxy) : uni.createSelectorQuery();
      q.select(".dk-bar-fixed")
        .boundingClientRect((rect) => {
          if (rect && rect.height > 30) {
            const h = Math.ceil(rect.height);
            if (Math.abs(h - dockBarHeightPx.value) > 1) {
              dockBarHeightPx.value = h;
            }
            emitDockHeight();
          }
        })
        .exec();
    } catch (_) {}
  });
};

let contentMeasureTimer = null;
let readyFallbackTimer = null;
const measureContentHeight = () => {
  if (!props.visible || !activeTab.value) {
    sheetReady.value = false;
    contentHeightPx.value = 0;
    emitDockHeight();
    return;
  }
  const run = () => {
    try {
      const q = instance?.proxy ? uni.createSelectorQuery().in(instance.proxy) : uni.createSelectorQuery();
      q.select(".dk-content-measure")
        .boundingClientRect((rect) => {
          if (rect && rect.height > 16) {
            const measured = Math.ceil(rect.height) + 10;
            if (Math.abs(measured - contentHeightPx.value) > 2) {
              contentHeightPx.value = measured;
            }
          }
          if (activeTab.value && !sheetReady.value) {
            sheetReady.value = true;
          }
          emitDockHeight();
        })
        .exec();
    } catch (_) {
      if (activeTab.value) sheetReady.value = true;
    }
  };
  nextTick(() => {
    run();
    if (contentMeasureTimer) clearTimeout(contentMeasureTimer);
    contentMeasureTimer = setTimeout(run, 80);
    if (!sheetReady.value) {
      if (readyFallbackTimer) clearTimeout(readyFallbackTimer);
      readyFallbackTimer = setTimeout(() => {
        if (activeTab.value && !sheetReady.value) sheetReady.value = true;
      }, 120);
    }
  });
};

watch(
  () => `${props.visible ? 1 : 0}:${props.selectedCard ? 1 : 0}:${props.selectedSlides.length}`,
  () => {
    if (props.visible) measureDockBarHeight();
  },
  { immediate: true }
);

const resetPanelScrollToTop = () => {
  nextTick(() => {
    try {
      const q = instance?.proxy ? uni.createSelectorQuery().in(instance.proxy) : uni.createSelectorQuery();
      q.select(".dk-panel-scroll")
        .node()
        .exec((res) => {
          const node = res?.[0]?.node;
          if (node && typeof node.scrollTo === "function") {
            node.scrollTo({ top: 0, animated: false });
          }
        });
    } catch (_) {}
  });
};

watch(
  () => `${activeTab.value}|${subPage.value}|${props.selectedCard?.uid || ""}`,
  (nextKey, prevKey) => {
    if (nextKey === prevKey || prevKey === undefined) return;
    // 仅在切换 Tab / 子页 / 选中卡片时通过 ScrollViewContext 滚回顶部，操作当前页内按钮绝不跳顶
    resetPanelScrollToTop();
  }
);

watch(
  () =>
    [
      props.visible ? 1 : 0,
      activeTab.value,
      subPage.value,
      snapLevel.value,
      imageLayerTab.value,
      colorRole.value,
      imageFineTab.value,
      stickerFineTab.value,
      layoutSubTab.value,
      props.selectedCard ? 1 : 0,
      props.selectedCard?.uid || "",
      props.selectedCard?.bgImage ? 1 : 0,
      props.selectedCard?.textBgMode || "",
      Array.isArray(props.selectedCard?.stickers) ? props.selectedCard.stickers.length : 0,
      props.extractedPalette ? 1 : 0,
      props.fabStyle,
      props.fabImage ? 1 : 0,
    ].join("|"),
  () => {
    if (props.visible) {
      measureContentHeight();
      emitDockHeight();
    }
  },
  { immediate: true }
);

// 使用原始字符串 key 监听，避免滑块 @changing 更新 selectedCardEffective 对象引用时误触发重置 subPage 导致精修页退出！
watch(
  () => `${props.visible ? 1 : 0}:${props.selectedCard ? 1 : 0}`,
  (nextKey, prevKey) => {
    if (nextKey === prevKey) return;
    const vis = Boolean(props.visible);
    const hasCard = Boolean(props.selectedCard);
    const prevVis = prevKey ? prevKey.startsWith("1:") : false;
    if (!vis) {
      sheetReady.value = false;
      contentHeightPx.value = 0;
      return;
    }
    subPage.value = "";
    if (!hasCard) {
      // 点击顶部「装扮」进入全局态，或从单卡切回全局态：默认展开第一个全局 Tab（风格主题）
      if (!prevVis || ["overview", "type", "image", "color", "size", "layout"].includes(activeTab.value)) {
        activeTab.value = "official";
        snapLevel.value = "mid";
        contentHeightPx.value = estimatedTabHeight("official");
        measureContentHeight();
      }
      return;
    }
    if (hasCard && (!prevVis || !["overview", "type", "image", "color", "size", "layout"].includes(activeTab.value))) {
      // 长按卡片进入装扮或首次点击卡片：立即预设精简估算高度并展开 L1 总览，绝不闪出最大高度
      activeTab.value = "overview";
      snapLevel.value = "mini";
      contentHeightPx.value = estimatedTabHeight("overview");
      measureContentHeight();
    }
  },
  { immediate: true }
);

watch(
  () => props.selectedCard?.uid || "",
  (uid, prevUid) => {
    if (uid === prevUid && prevUid !== undefined) return;
    subPage.value = "";
    if (uid && uid !== prevUid && activeTab.value !== "size") {
      activeTab.value = "overview";
      snapLevel.value = "mini";
      contentHeightPx.value = estimatedTabHeight("overview");
    }
    const list = Array.isArray(props.selectedCard?.stickers) ? props.selectedCard.stickers : [];
    activeStickerId.value = list[0]?.id || "";
    imageLayerTab.value = !props.selectedCard?.bgImage && list.length > 0 ? "stickers" : "bg";
  },
  { immediate: true }
);

watch(
  () => (Array.isArray(props.selectedCard?.stickers) ? props.selectedCard.stickers.map((s) => s.id).join(",") : ""),
  (nextIds, prevIds) => {
    const list = Array.isArray(props.selectedCard?.stickers) ? props.selectedCard.stickers : [];
    const prevList = prevIds ? prevIds.split(",").filter(Boolean) : [];
    if (!list.length) {
      activeStickerId.value = "";
      if (subPage.value === "sticker-fine") subPage.value = "";
      return;
    }
    if (list.length > prevList.length) {
      const added = list.find((s) => !prevList.includes(s.id)) || list[list.length - 1];
      if (added?.id) activeStickerId.value = added.id;
      if (activeTab.value === "image") imageLayerTab.value = "stickers";
    } else if (!list.some((s) => s.id === activeStickerId.value)) {
      activeStickerId.value = list[0].id;
    }
  }
);

watch(
  () => props.extractedPalette,
  (pal) => {
    if (pal && props.selectedCard) {
      activeTab.value = "image";
      imageLayerTab.value = "bg";
      subPage.value = "";
      snapLevel.value = "mid";
    }
  }
);

const cardLabel = computed(() => {
  const c = rawCardObj.value;
  if (!c?.type) return "卡片";
  return c.cfg?.customTitle || cardTypeMeta.value?.name || "卡片";
});

const currentStickers = computed(() =>
  Array.isArray(props.selectedCard?.stickers) ? props.selectedCard.stickers : []
);

const activeStickerIndex = computed(() => {
  const list = currentStickers.value;
  if (!list.length) return -1;
  const idx = list.findIndex((s) => s.id === activeStickerId.value);
  return idx >= 0 ? idx : 0;
});

const activeSticker = computed(() =>
  activeStickerIndex.value >= 0 ? currentStickers.value[activeStickerIndex.value] : null
);

const hasCardImageOrSticker = computed(
  () => Boolean(props.selectedCard?.bgImage) || currentStickers.value.length > 0
);

const isGifUrl = (raw) => isGifImageUrl(raw);

const stickerThumbUrl = (raw) => {
  const u = String(raw || "").trim();
  if (!u) return "";
  const resolved = u.startsWith("cloud://") ? (props.imageUrlMap?.[u] || "") : u;
  if (!resolved) return "";
  return isGifImageUrl(resolved)
    ? resolved
    : buildOptimizedImageUrl(resolved, { width: 140, height: 140, mode: "lfit", quality: 80 });
};

const stickerCornerTag = (st) => {
  const x = Number(st?.x ?? 50);
  const y = Number(st?.y ?? 50);
  const hit = MULTI_STICKER_ANCHORS.find((a) => Math.abs(x - a.x) <= 14 && Math.abs(y - a.y) <= 14);
  return hit ? hit.label : "自定义";
};

const isActiveStickerAnchor = (a) => {
  const st = activeSticker.value;
  if (!st) return false;
  return Math.abs(Number(st.x ?? 50) - a.x) <= 8 && Math.abs(Number(st.y ?? 50) - a.y) <= 8;
};

const buildPatchedStickers = (patch) => {
  const target = activeSticker.value;
  if (!target) return null;
  return currentStickers.value.map((s) => (s.id === target.id ? { ...s, ...patch } : s));
};

const livePatchActiveSticker = (patch) => {
  const next = buildPatchedStickers(patch);
  if (next) emit("live-patch-card", { stickers: next });
};

const patchActiveSticker = (patch) => {
  const next = buildPatchedStickers(patch);
  if (next) emit("patch-card", { stickers: next });
};

const handleRemoveSticker = (stickerId) => {
  emit("remove-sticker", stickerId);
};

const openStickerFinePage = () => {
  if (!activeSticker.value) return;
  stickerFineTab.value = "frame";
  subPage.value = "sticker-fine";
  snapLevel.value = "mini";
};

const isStickerMode = computed(() => {
  const fit = props.selectedCard?.bgFit || "cover";
  return fit === "sticker" || String(fit).startsWith("sticker");
});

const isCustomCardBg = computed(() => {
  const c = String(props.selectedCard?.bgColor || "").trim().toUpperCase();
  return Boolean(c) && !QUICK_CARD_BG_COLORS.some((x) => x.toUpperCase() === c);
});

const isCustomCardText = computed(() => {
  const c = String(props.selectedCard?.textColor || "").trim().toUpperCase();
  return Boolean(c) && !QUICK_CARD_TEXT_COLORS.some((x) => x.toUpperCase() === c);
});

const currentSpanShort = computed(() => {
  const meta = getSpanMeta(props.selectedCard?.span);
  if (meta.key === "span-3") return "1/4";
  if (meta.key === "span-4") return "1/3";
  if (meta.key === "span-6") return "半宽";
  if (meta.key === "span-6x2") return "大画报";
  if (meta.key === "span-12") return "整行";
  return "大卡";
});

const isCoverMoodActive = (m) => {
  const op = Math.round(Number(props.selectedCard?.bgImageOpacity ?? 100));
  const mk = Math.round(Number(props.selectedCard?.bgMask ?? 10));
  return Math.abs(op - m.opacity) <= 6 && Math.abs(mk - m.mask) <= 6;
};

const applyCoverMood = (m) => {
  emit("patch-card", { bgImageOpacity: m.opacity, bgMask: m.mask });
};

const switchImageMode = (mode) => {
  if (mode === "sticker") {
    emit("patch-card", {
      bgFit: "sticker",
      bgPosX: 88,
      bgPosY: 88,
      bgScale: 52,
      bgRadius: Number(props.selectedCard?.bgRadius ?? 20),
    });
  } else {
    emit("patch-card", {
      bgFit: "cover",
      bgPosX: 50,
      bgPosY: 50,
      bgScale: 100,
    });
  }
};

const isAnchorActive = (a) => {
  const cx = Math.round(Number(props.selectedCard?.bgPosX ?? (isStickerMode.value ? 88 : 50)));
  const cy = Math.round(Number(props.selectedCard?.bgPosY ?? (isStickerMode.value ? 88 : 50)));
  return Math.abs(cx - a.x) <= 8 && Math.abs(cy - a.y) <= 8;
};

const applyAnchor = (a) => {
  emit("patch-card", { bgPosX: a.x, bgPosY: a.y });
};

const toggleTab = (tab) => {
  subPage.value = "";
  const isSame = activeTab.value === tab || (tab === "overview" && activeTab.value === "type");
  const next = isSame ? "" : tab;
  activeTab.value = next;
  if (next === "size" || next === "overview") {
    snapLevel.value = "mini";
  } else if (next) {
    snapLevel.value = "mid";
  }
  if (next === "suites") {
    nextTick(() => {
      const idx = HOME_STYLE_SUITES.findIndex((s) => s.key === props.activeSuiteKey);
      if (idx >= 0) centerSuiteById(`dk-suite-${idx}`);
    });
  }
};

const backToOverview = () => {
  subPage.value = "";
  activeTab.value = props.selectedCard ? "overview" : "";
  snapLevel.value = "mini";
};

const openLayoutTypoTab = () => {
  subPage.value = "";
  if (activeTab.value === "layout" && layoutSubTab.value === "typo") {
    activeTab.value = "";
    return;
  }
  layoutSubTab.value = "typo";
  activeTab.value = "layout";
  snapLevel.value = "mid";
};

const openLayoutContentTab = () => {
  subPage.value = "";
  layoutSubTab.value = "content";
  activeTab.value = "layout";
  snapLevel.value = "mid";
};

const openGlobalCustomColor = (target = "bg") => {
  globalColorTarget.value = target === "accent" ? "accent" : "bg";
  subPage.value = "global-color-custom";
  snapLevel.value = "mid";
};

const openTypePicker = () => {
  subPage.value = "";
  activeTab.value = "type";
  snapLevel.value = "mid";
};

const handlePickCardType = (targetType) => {
  if (!rawCardObj.value?.uid) return;
  if (rawCardObj.value.type !== targetType) {
    emit("change-card-type", { card: rawCardObj.value, type: targetType });
  }
  activeTab.value = "overview";
  snapLevel.value = "mini";
};

const closePanel = () => {
  subPage.value = "";
  activeTab.value = "";
};

const switchToGlobalMode = () => {
  subPage.value = "";
  emit("exit-card-mode");
};

const openImageFinePage = () => {
  imageFineTab.value = "frame";
  subPage.value = "image-fine";
  snapLevel.value = "mini";
};

const exitSubPage = () => {
  subPage.value = "";
  snapLevel.value = "mid";
};

const openCardCustomColor = () => {
  const field = colorRole.value === "bg" ? "bgColor" : "textColor";
  cardCustomColorBackup = String(props.selectedCard?.[field] || "");
  cardCustomColorDraft = cardCustomColorBackup;
  subPage.value = "color-custom";
  snapLevel.value = "mid";
  nextTick(() => {
    cardHsvPadRef.value?.refreshRect?.();
    setTimeout(() => cardHsvPadRef.value?.refreshRect?.(), 220);
  });
};

const onCardCustomColorChanging = (hex) => {
  cardCustomColorDraft = hex;
  const field = colorRole.value === "bg" ? "bgColor" : "textColor";
  emit("live-patch-card", { [field]: hex });
};

const onCardCustomColorChange = (hex) => {
  cardCustomColorDraft = hex;
  const field = colorRole.value === "bg" ? "bgColor" : "textColor";
  emit("patch-card", { [field]: hex });
};

const vibrateDock = (type = "light") => {
  try {
    if (typeof uni.vibrateShort === "function") {
      uni.vibrateShort({ type });
    }
  } catch (_) {}
};

const onDockDragStart = () => {
  // 进入抽屉拖拽瞬间给予清晰短震动，确认已进入可拖拽状态
  vibrateDock("light");
};

const onDockSnapCommit = ({ level, changed } = {}) => {
  if (SNAP_ORDER.includes(level)) {
    snapLevel.value = level;
    if (changed) vibrateDock("light");
    emitDockHeight();
  }
};

// 标题区上下轻滑调高度（停在最小高度，不自动关闭抽屉）
const onHeaderTouchStart = (e) => {
  grabStartY = Number(e?.touches?.[0]?.clientY || 0);
};
const onHeaderTouchMove = () => {};
const onHeaderTouchEnd = (e) => {
  if (!activeTab.value) return;
  const endY = Number(e?.changedTouches?.[0]?.clientY || 0);
  const dy = endY - grabStartY;
  if (Math.abs(dy) < 36) return;
  const idx = SNAP_ORDER.indexOf(snapLevel.value);
  if (dy > 36 && idx > 0) {
    snapLevel.value = SNAP_ORDER[idx - 1];
  } else if (dy < -36 && idx < SNAP_ORDER.length - 1) {
    snapLevel.value = SNAP_ORDER[idx + 1];
  }
};

const handleSelectSuite = (suite, idx) => {
  centerSuiteById(`dk-suite-${idx}`);
  emit("apply-suite", suite);
};

const pickPresetCardColor = (field, hex, idx) => {
  emit("patch-card", { [field]: hex });
  if (field === "bgColor") centerBgColorById(`dk-bg-sw-${idx}`);
  else centerTextColorById(`dk-tx-sw-${idx}`);
};

const onGrabTouchStart = (e) => {
  grabStartY = Number(e?.touches?.[0]?.clientY || 0);
};

const onGrabTouchEnd = (e) => {
  if (!activeTab.value) return;
  const endY = Number(e?.changedTouches?.[0]?.clientY || 0);
  const dy = endY - grabStartY;
  const idx = SNAP_ORDER.indexOf(snapLevel.value);
  if (dy > 34 && idx > 0) {
    snapLevel.value = SNAP_ORDER[idx - 1];
  } else if (dy < -34 && idx < SNAP_ORDER.length - 1) {
    snapLevel.value = SNAP_ORDER[idx + 1];
  }
};

const cycleSnapLevel = () => {
  if (!activeTab.value) return;
  const s = heightStops.value;
  if (s.full <= s.mini + 16) {
    snapLevel.value = "mini";
    return;
  }
  if (s.full <= s.mid + 16) {
    snapLevel.value = snapLevel.value === "mini" ? "full" : "mini";
    return;
  }
  const idx = SNAP_ORDER.indexOf(snapLevel.value);
  snapLevel.value = SNAP_ORDER[(idx + 1) % SNAP_ORDER.length];
};

const openPanel = (tabName = "") => {
  subPage.value = "";
  activeTab.value = tabName;
  if (tabName === "size" || tabName === "overview") snapLevel.value = "mini";
  else if (tabName) snapLevel.value = "mid";
};

defineExpose({ openPanel, closePanel, onDockDragStart, onDockSnapCommit });
</script>

<style lang="scss" scoped>
.dk-root {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 1050;
  pointer-events: none;
}
.dk-sheet {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 1050;
  pointer-events: auto;
  transform: translate3d(0, 120%, 0);
  opacity: 0;
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.98));
  border-top: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
  border-radius: 34rpx 34rpx 0 0;
  box-shadow: 0 -14rpx 40rpx rgba(15, 23, 42, 0.14);
  padding: 6rpx 24rpx 0;
  box-sizing: border-box;
  overscroll-behavior: contain;
  will-change: transform;
}
.dk-root.is-sheet-closed .dk-sheet {
  opacity: 0;
  pointer-events: none;
  box-shadow: none;
}
.dk-bar-placeholder {
  width: 100%;
  flex-shrink: 0;
}
.dk-bar-fixed {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 1060;
  pointer-events: auto;
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.99));
  border-top: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
  border-radius: 30rpx 30rpx 0 0;
  box-shadow: 0 -10rpx 28rpx rgba(15, 23, 42, 0.1);
  padding: 14rpx 24rpx calc(18rpx + env(safe-area-inset-bottom));
  box-sizing: border-box;
}
.dk-bar-fixed.has-open-sheet {
  border-radius: 0;
  box-shadow: none;
}
.dk-mode-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding-bottom: 12rpx;
  margin-bottom: 10rpx;
  border-bottom: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.06));
}
.dk-mode-pill {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 5rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  max-width: 52%;
  box-sizing: border-box;
}
.dk-mode-dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  background: var(--theme-accent-solid, #ff5c93);
  flex-shrink: 0;
}
.dk-mode-pill-txt {
  font-size: 21rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff5c93);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.dk-mode-hint {
  font-size: 21rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #7a93aa);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.dk-mode-switch-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  border: 2rpx solid var(--theme-accent-solid, #ff5c93);
  color: var(--theme-accent-solid, #ff5c93);
  font-size: 22rpx;
  font-weight: 800;
  line-height: 1.25;
  box-sizing: border-box;
  flex-shrink: 0;
}
.dk-grab-zone {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 16rpx 0 12rpx;
  min-height: 46rpx;
}
.dk-handle {
  width: 76rpx;
  height: 8rpx;
  border-radius: 999rpx;
  background: var(--theme-divider, rgba(148, 163, 184, 0.56));
}
.dk-grab-hint {
  margin-top: 6rpx;
  font-size: 21rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #8a9db2);
}

.dk-panel {
  padding-bottom: 6rpx;
}
.dk-drag-header {
  width: 100%;
}
.dk-panel-viewport {
  width: 100%;
  overflow: hidden;
}
.dk-panel-static {
  width: 100%;
  height: 100%;
  overflow: hidden;
}
.dk-panel-scroll {
  width: 100%;
  height: 100%;
  overscroll-behavior: contain;
}
.dk-content-measure {
  width: 100%;
  box-sizing: border-box;
  padding-bottom: 12rpx;
}
.dk-scroll-tail {
  width: 100%;
  flex-shrink: 0;
}
.dk-panel-stack {
  display: flex;
  flex-direction: column;
  gap: 16rpx;
  padding-bottom: 6rpx;
}
.dk-panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-bottom: 14rpx;
}
.dk-head-copy {
  display: flex;
  flex-direction: column;
  gap: 2rpx;
  min-width: 0;
}
.dk-head-copy.center {
  align-items: center;
}
.dk-panel-title {
  font-size: 29rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dk-panel-sub {
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.dk-panel-close {
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
  padding: 6rpx 10rpx;
  flex-shrink: 0;
}
.dk-panel-head-right {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
}
.dk-back-pill {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  flex-shrink: 0;
}
.dk-confirm-pill {
  padding: 8rpx 22rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
  font-size: 24rpx;
  font-weight: 800;
}
.dk-store-link {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-accent-solid, #ff5c93);
  font-size: 22rpx;
  font-weight: 700;
}

/* L1 卡片总览身份栏 + 1 秒专属快控 */
.dk-ov-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding: 4rpx 0;
  margin-bottom: 14rpx;
}
.dk-ov-identity {
  display: flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
  overflow: visible;
}
.dk-ov-ic {
  width: 52rpx;
  height: 52rpx;
  border-radius: 16rpx;
  background: var(--theme-badge-bg, #fff0f6);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.dk-ov-name {
  font-size: 29rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.dk-swap-type-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  border: 2rpx solid var(--theme-accent-solid, #ff5c93);
  color: var(--theme-accent-solid, #ff5c93);
  font-size: 22rpx;
  font-weight: 800;
  line-height: 1.25;
  box-sizing: border-box;
  flex-shrink: 0;
}
.dk-ov-tools {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  flex-shrink: 0;
}
.dk-ov-tool-btn {
  width: 52rpx;
  height: 52rpx;
  border-radius: 14rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  display: flex;
  align-items: center;
  justify-content: center;
}
.dk-ov-tool-btn.danger {
  background: rgba(239, 68, 68, 0.1);
}
.dk-quick-box {
  padding: 14rpx 16rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f8fb);
}
.dk-quick-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
  margin-bottom: 12rpx;
}
.dk-member-head {
  margin-top: 16rpx;
}
.dk-quick-lbl {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.dk-quick-more {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #ff5c93);
  flex-shrink: 0;
}
.dk-quick-scroll {
  width: 100%;
  white-space: nowrap;
}
.dk-quick-row {
  display: inline-flex;
  gap: 10rpx;
}
.dk-quick-wrap {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.dk-quick-grid-3 {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10rpx;
}
.dk-quick-grid-4 {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10rpx;
}
.dk-q-chip {
  padding: 12rpx 20rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  flex-shrink: 0;
}
.dk-q-chip.compact {
  padding: 10rpx 18rpx;
  font-size: 23rpx;
}
.dk-q-chip.center {
  padding: 12rpx 8rpx;
  text-align: center;
}
.dk-q-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff5c93);
  color: var(--theme-accent-solid, #ff5c93);
}
.dk-q-chip.accent-dashed {
  border-style: dashed;
  border-color: var(--theme-accent-solid, #ff5c93);
  color: var(--theme-accent-solid, #ff5c93);
}
.dk-quick-empty {
  display: block;
  font-size: 23rpx;
  line-height: 1.5;
  color: var(--theme-text-muted, #7a93aa);
}
.dk-mini-seg {
  display: inline-flex;
  gap: 6rpx;
  padding: 4rpx;
  border-radius: 14rpx;
  background: var(--theme-card-solid, #ffffff);
}
.dk-mini-seg-item {
  padding: 6rpx 16rpx;
  border-radius: 10rpx;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
}
.dk-mini-seg-item.active {
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
}

/* L2 换卡片类型 3 列网格 */
.dk-type-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12rpx;
  padding-bottom: 6rpx;
}
.dk-type-card {
  padding: 16rpx 10rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6rpx;
  box-sizing: border-box;
}
.dk-type-card.active {
  border-color: var(--theme-accent-solid, #ff5c93);
  background: var(--theme-badge-bg, #fff0f6);
}
.dk-type-ic {
  width: 58rpx;
  height: 58rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #ffffff);
  display: flex;
  align-items: center;
  justify-content: center;
}
.dk-type-name {
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  text-align: center;
}
.dk-type-tag {
  font-size: 20rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #7a93aa);
}

/* 风格主题 & 布局推荐 */
.dk-suite-scroll {
  width: 100%;
  white-space: nowrap;
}
.dk-suite-row {
  display: inline-flex;
  gap: 16rpx;
  padding: 4rpx 4rpx 8rpx;
}
.dk-official-card {
  width: 236rpx;
  flex-shrink: 0;
  padding: 12rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
  box-sizing: border-box;
}
.dk-official-card.active {
  border-color: var(--theme-accent-solid, #ff5c93);
  background: var(--theme-badge-bg, #fff0f6);
}
.dk-official-cover {
  position: relative;
  width: 100%;
  height: 126rpx;
  border-radius: 16rpx;
  overflow: hidden;
  margin-bottom: 10rpx;
}
.dk-official-poster {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}
.dk-official-cat {
  position: absolute;
  left: 8rpx;
  top: 8rpx;
  padding: 3rpx 12rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.56);
  color: #ffffff;
  font-size: 20rpx;
  font-weight: 700;
}
.dk-official-fab {
  position: absolute;
  right: 8rpx;
  bottom: 8rpx;
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  padding: 4rpx;
  box-sizing: border-box;
  box-shadow: 0 4rpx 10rpx rgba(15, 23, 42, 0.2);
}
.dk-official-fab-img {
  width: 100%;
  height: 100%;
}
.dk-official-more {
  border-style: dashed;
  border-color: var(--theme-accent-solid, #ff5c93);
  background: var(--theme-badge-bg, #fff5f9);
  display: flex;
  align-items: stretch;
}
.dk-official-more-box {
  width: 100%;
  min-height: 184rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  padding: 12rpx 8rpx;
  box-sizing: border-box;
  white-space: normal;
  text-align: center;
}
.dk-official-more-title {
  font-size: 25rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff5c93);
}
.dk-official-more-sub {
  font-size: 21rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #7a93aa);
}
.dk-suite-card {
  width: 224rpx;
  padding: 14rpx;
  border-radius: 24rpx;
  background: var(--theme-surface-soft, #f5f8fb);
  color: var(--theme-text-main, #2f4860);
  border: 3rpx solid var(--theme-divider, rgba(15, 23, 42, 0.06));
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.06);
  box-sizing: border-box;
  flex-shrink: 0;
  overflow: hidden;
}
.dk-suite-card.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff5c93);
}
.dk-mini-grid {
  display: grid;
  grid-template-columns: repeat(12, 1fr);
  gap: 4rpx;
  padding: 10rpx;
  border-radius: 14rpx;
  background: var(--theme-bg, #eef2f6);
  margin-bottom: 10rpx;
}
.dk-mb {
  border-radius: 5rpx;
}
.dk-mb.tone-accent {
  background: var(--theme-accent-solid, #ff5c93);
  opacity: 0.9;
}
.dk-mb.tone-card {
  background: var(--theme-card-solid, #ffffff);
  box-shadow: 0 1rpx 3rpx rgba(15, 23, 42, 0.08);
}
.dk-suite-name {
  display: block;
  font-size: 25rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.dk-suite-tag {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}

/* 智能取色魔法条 */
.dk-extract-card {
  padding: 16rpx 18rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f6f9fc);
  border: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
}
.dk-extract-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12rpx;
}
.dk-extract-title-row {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
}
.dk-extract-title {
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dk-extract-btn {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
  font-size: 22rpx;
  font-weight: 800;
}
.dk-extract-swatches {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10rpx;
}
.dk-ex-dot {
  height: 54rpx;
  border-radius: 14rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22rpx;
  font-weight: 800;
  border: 1rpx solid rgba(15, 23, 42, 0.08);
}

/* 换图动作条 & 素材库 */
.dk-layer-seg {
  margin-bottom: 14rpx;
}
.dk-sticker-bar {
  display: flex;
  flex-direction: column;
}
.dk-sticker-chips-scroll {
  width: 100%;
  white-space: nowrap;
}
.dk-sticker-chips-row {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  padding: 2rpx 2rpx 4rpx;
}
.dk-st-chip {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  padding: 10rpx 12rpx 10rpx 10rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
  flex-shrink: 0;
}
.dk-st-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff5c93);
}
.dk-st-thumb {
  width: 56rpx;
  height: 56rpx;
  border-radius: 12rpx;
  background: var(--theme-card-solid, #ffffff);
  flex-shrink: 0;
}
.dk-st-meta {
  display: flex;
  flex-direction: column;
  gap: 2rpx;
}
.dk-st-name {
  font-size: 23rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dk-st-pos {
  font-size: 19rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #7a93aa);
}
.dk-st-del {
  width: 36rpx;
  height: 36rpx;
  border-radius: 50%;
  background: rgba(15, 23, 42, 0.08);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-text-sub, #5a7c9a);
  margin-left: 2rpx;
}
.dk-st-add-chip {
  height: 76rpx;
  padding: 0 22rpx;
  border-radius: 20rpx;
  border: 2rpx dashed var(--theme-accent-solid, #ff5c93);
  background: var(--theme-badge-bg, #fff0f6);
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  font-size: 23rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff5c93);
  flex-shrink: 0;
}
.dk-st-anchor-box {
  padding: 14rpx 16rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f6f9fc);
}
.dk-st-anchor-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10rpx;
}
.dk-st-anchor-title {
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dk-st-anchor-tip {
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.dk-st-anchor-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 8rpx;
}
.dk-lib-sub {
  font-size: 21rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
}
.dk-lib-item.disabled {
  opacity: 0.45;
}
.dk-lib-plus {
  position: absolute;
  right: 6rpx;
  bottom: 6rpx;
  width: 30rpx;
  height: 30rpx;
  border-radius: 50%;
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22rpx;
  font-weight: 800;
  box-shadow: 0 2rpx 6rpx rgba(15, 23, 42, 0.18);
}
.dk-img-actions {
  display: flex;
  gap: 12rpx;
}
.dk-action-pill {
  flex: 1;
  height: 82rpx;
  min-height: 82rpx;
  border-radius: 22rpx;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  padding: 0 24rpx;
  box-sizing: border-box;
  font-size: 25rpx;
  font-weight: 800;
}
.dk-action-pill.full {
  flex: none;
  width: 100%;
  height: 84rpx;
  min-height: 84rpx;
  display: flex;
}
.dk-action-pill.primary {
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
}
.dk-action-pill.danger {
  flex: 0 0 150rpx;
  background: rgba(239, 68, 68, 0.1);
  color: #ef4444;
}
.dk-lib-box {
  padding: 14rpx 16rpx 12rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f6f9fc);
}
.dk-lib-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12rpx;
}
.dk-lib-title {
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dk-lib-tabs {
  display: inline-flex;
  gap: 8rpx;
}
.dk-lib-tab {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
  background: var(--theme-card-solid, #ffffff);
}
.dk-lib-tab.active {
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
}
.dk-lib-scroll {
  width: 100%;
  white-space: nowrap;
}
.dk-lib-row {
  display: inline-flex;
  gap: 14rpx;
}
.dk-lib-item {
  width: 164rpx;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}
.dk-lib-item.is-sticker {
  width: 124rpx;
}
.dk-lib-thumb-wrap {
  position: relative;
  width: 100%;
  height: 100rpx;
  border-radius: 16rpx;
  overflow: hidden;
  border: 3rpx solid transparent;
  background: var(--theme-card-solid, #ffffff);
  box-sizing: border-box;
}
.dk-lib-thumb-wrap.is-sticker {
  height: 112rpx;
  padding: 10rpx;
}
.dk-lib-item.active .dk-lib-thumb-wrap {
  border-color: var(--theme-accent-solid, #ff5c93);
}
.dk-lib-thumb {
  width: 100%;
  height: 100%;
  display: block;
}
.dk-lib-badge {
  position: absolute;
  right: 6rpx;
  top: 6rpx;
  padding: 2rpx 8rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.56);
  color: #ffffff;
  font-size: 18rpx;
  font-weight: 700;
}
.dk-lib-badge.gif {
  background: var(--theme-accent-solid, #ff5c93);
}
.dk-lib-name {
  font-size: 21rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #5a7c9a);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.dk-lib-more {
  width: 140rpx;
}
.dk-lib-more-box {
  width: 100%;
  height: 100rpx;
  border-radius: 16rpx;
  border: 2rpx dashed var(--theme-accent-solid, #ff5c93);
  background: var(--theme-badge-bg, #fff0f6);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4rpx;
  box-sizing: border-box;
}
.dk-lib-more-txt {
  font-size: 21rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff5c93);
}

/* L2 摆法分段 + 观感胶囊 + L3 钻取条 */
.dk-mode-seg {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 10rpx;
  padding: 6rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f3f7fb);
}
.dk-mode-opt {
  height: 68rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.dk-mode-opt.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-accent-solid, #ff5c93);
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.08);
}
.dk-mood-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10rpx;
}
.dk-mood-chip {
  height: 64rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  border: 2rpx solid transparent;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.dk-mood-chip.active {
  border-color: var(--theme-accent-solid, #ff5c93);
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-accent-solid, #ff5c93);
}
.dk-drill-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18rpx 20rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
}
.dk-drill-left {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
}
.dk-drill-title {
  font-size: 26rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dk-drill-sub {
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.dk-drill-arrow {
  font-size: 34rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #8a9db2);
}

/* L3 画面精修分段与大号滑条 */
.dk-fine-tabs {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10rpx;
  margin-bottom: 16rpx;
}
.dk-fine-tab {
  height: 64rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.dk-fine-tab.active {
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
}
.dk-fine-body {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.dk-chip-row {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.dk-pill-chip {
  padding: 10rpx 22rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  border: 2rpx solid transparent;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.dk-pill-chip.active {
  border-color: var(--theme-accent-solid, #ff5c93);
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-accent-solid, #ff5c93);
}
.dk-slider-box {
  padding: 12rpx 18rpx 6rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f6f9fc);
}
.dk-slider-box.compact-top {
  margin-top: 14rpx;
}
.dk-slider-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.dk-slider-name {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.dk-slider-val {
  font-size: 25rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff5c93);
}
.dk-slider {
  margin: 10rpx 0 4rpx;
}

/* 单卡配色大圆点色卡 */
.dk-sync-all-btn {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-accent-solid, #ff5c93);
  font-size: 22rpx;
  font-weight: 700;
}
.dk-color-scroll {
  width: 100%;
  margin-top: 16rpx;
  white-space: nowrap;
}
.dk-swatch-row {
  display: inline-flex;
  align-items: center;
  gap: 16rpx;
  padding: 6rpx 4rpx;
}
.dk-swatch {
  width: 66rpx;
  height: 66rpx;
  border-radius: 50%;
  flex-shrink: 0;
  border: 3rpx solid rgba(15, 23, 42, 0.12);
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
}
.dk-swatch.active {
  border: 4rpx solid var(--theme-accent-solid, #ff5c93);
  box-shadow: 0 4rpx 14rpx rgba(15, 23, 42, 0.18);
  transform: scale(1.06);
}
.dk-swatch.auto {
  background: var(--theme-surface-soft, #eef2f6);
}
.dk-auto-txt {
  font-size: 21rpx;
  font-weight: 800;
  color: var(--theme-text-sub, #5a7c9a);
}
.dk-swatch.rainbow {
  background: conic-gradient(from 0deg, #ff4d8d, #f59e0b, #10b981, #3b82f6, #8b5cf6, #ff4d8d);
  border-color: transparent;
}
.dk-rainbow-inner {
  width: 44rpx;
  height: 44rpx;
  border-radius: 50%;
  border: 3rpx solid #ffffff;
}
.dk-custom-color-stage {
  padding-top: 4rpx;
}

/* 可视化卡片格数选择器 */
.dk-span-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12rpx;
}
.dk-span-card {
  padding: 14rpx 12rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6rpx;
  box-sizing: border-box;
}
.dk-span-card.active {
  border-color: var(--theme-accent-solid, #ff5c93);
  background: var(--theme-badge-bg, #fff0f6);
}
.dk-span-preview {
  width: 100%;
  height: 54rpx;
  padding: 6rpx;
  border-radius: 12rpx;
  background: var(--theme-card-solid, #ffffff);
  display: flex;
  align-items: center;
  justify-content: flex-start;
  box-sizing: border-box;
  border: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
}
.dk-span-block {
  border-radius: 8rpx;
  background: var(--theme-accent-solid, #ff5c93);
  opacity: 0.85;
}
.dk-span-name {
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dk-span-desc {
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
}

/* 子页切换条 */
/* 多页卡片分段式子页切换条（位于抽屉头部下方，支持左右步进 + 均分/横向胶囊切换） */
.dk-slide-bar {
  display: flex;
  align-items: center;
  gap: 6rpx;
  padding: 6rpx;
  margin-bottom: 14rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  box-sizing: border-box;
}
.dk-slide-step {
  width: 48rpx;
  height: 52rpx;
  border-radius: 14rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28rpx;
  font-weight: 800;
  color: var(--theme-text-sub, #5a7c9a);
  flex-shrink: 0;
}
.dk-slide-step.disabled {
  opacity: 0.28;
}
.dk-slide-seg {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 6rpx;
}
.dk-slide-scroll {
  flex: 1;
  min-width: 0;
  white-space: nowrap;
}
.dk-slide-row {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
}
.dk-slide-pill {
  flex: 1;
  min-width: 0;
  height: 52rpx;
  padding: 0 14rpx;
  border-radius: 14rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
  transition: background 0.16s ease, box-shadow 0.16s ease;
}
.dk-slide-pill.scroll-item {
  flex: none;
  padding: 0 18rpx;
}
.dk-slide-pill-txt {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.dk-slide-pill.active {
  background: var(--theme-card-solid, #ffffff);
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.08);
}
.dk-slide-pill.active .dk-slide-pill-txt {
  color: var(--theme-accent-solid, #ff5c93);
  font-weight: 800;
}

/* 底部主 Dock 栏：全局 4 格与单卡 5 格高度与视觉完全统一 */
.dk-bar {
  display: grid;
  gap: 10rpx;
}
.dk-bar.cols-4 {
  grid-template-columns: repeat(4, 1fr);
}
.dk-bar.cols-5 {
  grid-template-columns: repeat(5, 1fr);
  gap: 8rpx;
}
.dk-btn {
  position: relative;
  height: 92rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4rpx;
  padding: 8rpx 4rpx;
  box-sizing: border-box;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f8fb);
  border: 2rpx solid transparent;
  transition: background 0.18s ease, border-color 0.18s ease, box-shadow 0.18s ease, transform 0.16s ease;
}
.dk-btn-ic {
  position: relative;
  width: 48rpx;
  height: 38rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}
.dk-btn-dot {
  position: absolute;
  top: 0;
  right: 2rpx;
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  background: var(--theme-accent-solid, #ff5c93);
}
.dk-btn-color-dot {
  width: 32rpx;
  height: 32rpx;
  border-radius: 50%;
  border: 3rpx solid rgba(15, 23, 42, 0.16);
}
.dk-btn.active {
  background: var(--theme-accent, #ff5c93);
  border-color: var(--theme-accent-solid, #ff5c93);
  box-shadow: 0 8rpx 20rpx rgba(15, 23, 42, 0.14);
  transform: translateY(-2rpx);
}
.dk-btn.active .dk-btn-color-dot {
  border-color: var(--theme-accent-text, #ffffff);
}
.dk-btn-txt {
  font-size: 22rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  white-space: nowrap;
}
.dk-btn.active .dk-btn-txt {
  color: var(--theme-accent-text, #ffffff);
}
</style>
