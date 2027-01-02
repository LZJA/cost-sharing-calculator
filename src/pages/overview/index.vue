<template>
  <page-meta :page-style="isDragScrollLocked ? 'overflow: hidden;' : ''" />
  <view
    class="ov-page"
    :class="[effectiveThemeClass, { 'is-editing': editMode, 'is-drag-locked': isDragScrollLocked }]"
    :style="effectiveThemeStyle"
    @tap="onPageBlankTap"
  >
    <scroll-view
      id="ov-main-scroll"
      class="ov-scroll"
      :scroll-y="dragIndex !== -1 ? true : !isDragHandleTouching"
      :scroll-top="ovScrollTop"
      :scroll-with-animation="ovScrollAnimated"
      :enhanced="true"
      :bounces="true"
      :show-scrollbar="false"
      @scroll="onOvScroll"
    >
      <view class="status-bar" :style="{ height: statusBarHeight + 'px' }"></view>

      <!-- 胶囊对齐顶部栏：左侧账本切换 + 右侧仅 1 颗精美彩绘调色盘「装扮」按钮 -->
      <view class="ov-nav" :style="{ minHeight: navHeight + 'px', paddingRight: rightInset + 'px' }" @tap.stop>
        <view class="book-switcher" @tap="openBookPicker(false)">
          <BookAvatar :book="currentBook" :size="48" :icon-size="26" radius="14rpx" />
          <text class="book-name">{{ currentBook?.name || '个人账本' }}</text>
          <text v-if="!isPersonalBook && currentBook" class="shared-pill"> 共享·{{ currentBook.memberCount || 2 }}人 </text>
          <AppIcon name="chevron-down" :color="effectiveTheme.textSub" :size="24" />
        </view>

        <view class="nav-actions">
          <view v-if="!editMode" class="dress-pill" @tap="enterEditMode">
            <image class="dress-palette-ic" :src="dressPaletteIconUri" mode="aspectFit" />
            <text class="nav-pill-txt">装扮</text>
          </view>
          <template v-else>
            <view v-if="undoStack.length > 0" class="nav-pill icon-pill" @tap="handleUndo">
              <AppIcon name="rotate-ccw" :color="effectiveTheme.textMain" :size="24" />
            </view>
            <view class="nav-pill accent" @tap="exitEditMode">
              <AppIcon name="check" :color="effectiveTheme.accentText" :size="24" raw-color />
              <text class="nav-pill-txt">完成</text>
            </view>
          </template>
        </view>
      </view>

      <!-- 装扮态顶部轻操作条：左侧模式提示（单卡时可一键回全局）/ 右侧一键「存为主题」 -->
      <view v-if="editMode" class="edit-strip" @tap.stop="handleExitCardMode">
        <view v-if="selectedCard" class="edit-strip-back" @tap.stop="handleExitCardMode">
          <text>‹ 全局</text>
        </view>
        <text class="edit-strip-txt">
          {{
            editingThemeContext
              ? selectedCard
                ? `编辑单卡 · 拖动左上角可排序`
                : `正在装扮「${editingThemeContext.name}」· 轻点卡片调单卡`
              : selectedCard
                ? '拖动左上角排序 · 点右下角选尺寸'
                : '全局装扮中 · 轻点任意卡片可单独编辑'
          }}
        </text>
        <view class="save-theme-pill" @tap.stop="openSaveThemeModal">
          <AppIcon name="sparkles" :color="effectiveTheme.accentSolid" :size="22" />
          <text class="save-theme-pill-txt">存为主题</text>
        </view>
      </view>

      <!-- 断网/首屏拉取失败轻提示条（仅未拉取到任何数据时显示，一键重试） -->
      <view v-if="overviewLoadError && !overviewHasLoaded" class="ov-error-banner" @tap.stop="loadBooksAndOverview">
        <text class="ov-error-txt">{{ overviewLoadError }}</text>
        <text class="ov-error-retry">轻点重试</text>
      </view>

      <!-- 12 列自动密排 Bento 画布 -->
      <view class="bento-grid" @touchmove="onGridTouchMove" @touchend="onGridTouchEnd" @touchcancel="onGridTouchEnd">
        <view
          v-for="(card, idx) in displayCards"
          :key="card.uid"
          :id="'ov-card-' + card.uid"
          class="bento-card"
          :class="[
            card.span,
            `type-${card.type}`,
            {
              'editing-wiggle': editMode && dragIndex !== idx && selectedCardUid !== card.uid,
              'is-selected': editMode && selectedCardUid === card.uid,
              'is-dragging': dragIndex === idx,
              'is-drop-target': dragIndex !== -1 && dragOverIndex === idx && dragIndex !== idx
            }
          ]"
          :style="cardSurfaceStyle(effCard(card))"
          @tap.stop="onCardTap(card, idx)"
          @longpress="onCardLongPress(idx, $event)"
        >
          <!-- 编辑模式角标：左上矢量拖拽手柄 + 右上删除（选中态显示右下原地变形钮） -->
          <view v-if="editMode" class="card-edit-bar">
            <view
              class="card-drag-handle"
              :class="{ selected: selectedCardUid === card.uid }"
              @touchstart.stop="onDragHandleTouchStart(idx, $event)"
              @touchmove.stop.prevent="onDragHandleTouchMove($event)"
              @touchend.stop="onDragHandleTouchEnd"
              @touchcancel.stop="onDragHandleTouchEnd"
              @tap.stop="selectCardFromHandle(card)"
            >
              <AppIcon name="grip" :color="selectedCardUid === card.uid ? effectiveTheme.accentSolid : effectiveTheme.textSub" :size="22" raw-color />
            </view>
            <view v-if="selectedCardUid === card.uid" class="card-del-badge" @tap.stop="quickDeleteCard(card)">
              <AppIcon name="x" color="#ffffff" :size="20" :stroke-width="2.4" raw-color />
            </view>
          </view>
          <view v-if="editMode && selectedCardUid === card.uid" class="card-resize-badge" @tap.stop="openCardSizePicker(card)">
            <AppIcon name="maximize" :color="effectiveTheme.accentText" :size="18" :stroke-width="2.3" raw-color />
            <text>{{ shortSpanLabel(card.span) }}</text>
          </view>

          <!-- 卡片轮播视口（多页卡渲染完整水平滑轨，WXS 渲染线程 60fps 跟手滑入滑出，每页独立样式与背景图） -->
          <view class="card-carousel-viewport">
            <view
              class="card-carousel-track"
              :class="['slides-' + Math.min(10, Math.max(1, cardSlides(card).length)), { 'is-multi': cardSlides(card).length > 1 }]"
              :data-uid="card.uid"
              :data-slide-idx="cardSlideIndex(card)"
              :data-slide-count="cardSlides(card).length"
              :data-edit-mode="editMode ? 1 : 0"
              :slideprop="cardSlideIndex(card) + ':' + cardSlides(card).length"
              :change:slideprop="cardCarousel.onPropChange"
              @touchstart="cardCarousel.onTouchStart"
              @touchmove="cardCarousel.onTouchMove"
              @touchend="cardCarousel.onTouchEnd"
              @touchcancel="cardCarousel.onTouchEnd"
            >
              <view
                v-for="(sl, sIdx) in cardSlides(card)"
                :key="sl.key"
                class="card-carousel-slide"
                :class="[
                  `fs-${effCardForSlide(card, sl).fontScale || 'md'}`,
                  `ta-${effCardForSlide(card, sl).textAlign || (card.type === 'countdown' ? 'center' : 'left')}`,
                  `tv-${effCardForSlide(card, sl).textVAlign || 'default'}`,
                  { 'has-custom-text': Boolean(effCardForSlide(card, sl).textColor) }
                ]"
                :style="slideSurfaceStyle(card, sl)"
              >
                <!-- 每张子页独立背景图层（铺满缩放/XY焦点/透明/遮罩 OR 自由贴纸，原生支持 GIF 动图） -->
                <template v-if="card.type !== 'wish' && resolvedCardImage(effCardForSlide(card, sl))">
                  <image
                    v-if="cardImageMeta(effCardForSlide(card, sl)).mode === 'cover'"
                    class="card-bg-cover"
                    :src="resolvedCardImage(effCardForSlide(card, sl))"
                    mode="aspectFill"
                    lazy-load
                    :webp="!isGifImageUrl(resolvedCardImage(effCardForSlide(card, sl)))"
                    :style="cardImageMeta(effCardForSlide(card, sl)).style"
                  />
                  <view
                    v-if="cardImageMeta(effCardForSlide(card, sl)).mode === 'cover' && Number(effCardForSlide(card, sl).bgMask || 0) > 0"
                    class="card-bg-mask"
                    :style="{ background: cardMaskRgba(effCardForSlide(card, sl)) }"
                  ></view>
                  <view v-if="cardImageMeta(effCardForSlide(card, sl)).mode === 'sticker'" class="card-sticker-stage">
                    <image
                      class="card-sticker-free"
                      :src="resolvedCardImage(effCardForSlide(card, sl))"
                      :mode="cardImageMeta(effCardForSlide(card, sl)).isCircle ? 'aspectFill' : 'aspectFit'"
                      lazy-load
                      :webp="!isGifImageUrl(resolvedCardImage(effCardForSlide(card, sl)))"
                      :style="cardImageMeta(effCardForSlide(card, sl)).style"
                    />
                  </view>
                </template>

                <!-- 心愿单专属进度遮挡背景层（左清右遮，支持半透明灰蒙层 / 磨砂去雾） -->
                <template v-if="card.type === 'wish'">
                  <image
                    v-if="wishCardBgUrl(card, sl)"
                    class="hwish-bg-img"
                    mode="aspectFill"
                    lazy-load
                    :webp="!isGifImageUrl(wishCardBgUrl(card, sl))"
                    :src="wishCardBgUrl(card, sl)"
                  />
                  <view
                    v-else-if="!effCardForSlide(card, sl).bgColor"
                    class="hwish-bg-fallback"
                    :class="'grad-' + (sIdx % 4)"
                  >
                    <view class="hwish-orb orb-a"></view>
                    <view class="hwish-orb orb-b"></view>
                  </view>
                  <view
                    v-if="!sl.empty && !sl.achieved && !sl.ready && sl.progressPercent < 100"
                    class="hwish-veil"
                    :class="(card.cfg?.maskStyle || 'gray') === 'gray' ? 'is-gray' : 'is-frost'"
                    :style="{ left: sl.progressPercent + '%' }"
                  ></view>
                  <view
                    class="hwish-scrim"
                    :class="{ 'is-gray': (card.cfg?.maskStyle || 'gray') === 'gray', achieved: sl.achieved || sl.ready }"
                  ></view>
                  <view
                    v-if="!sl.empty && sl.progressPercent > 0 && sl.progressPercent < 100"
                    class="hwish-seam"
                    :class="{ 'is-gray': (card.cfg?.maskStyle || 'gray') === 'gray' }"
                    :style="{ left: sl.progressPercent + '%' }"
                  ></view>
                  <view v-if="!sl.empty" class="hwish-hairline">
                    <view
                      class="hwish-hairline-fill"
                      :class="{ achieved: sl.achieved || sl.ready }"
                      :style="{ width: sl.progressPercent + '%' }"
                    ></view>
                  </view>
                </template>

                <!-- 多张独立叠加贴纸层（最多 3 张，可与铺满底图同时叠加，各自独立角位/大小/圆角/透明） -->
                <view v-if="effCardForSlide(card, sl).stickers && effCardForSlide(card, sl).stickers.length" class="card-sticker-stage">
                  <image
                    v-for="st in resolvedCardStickers(effCardForSlide(card, sl), card.span)"
                    :key="st.id"
                    class="card-sticker-free"
                    :src="st.src"
                    :mode="st.isCircle ? 'aspectFill' : 'aspectFit'"
                    lazy-load
                    :webp="!st.isGif"
                    :style="st.style"
                  />
                </view>

                <!-- 卡片主体内容层（九宫格位置/对齐与每页独立文字底板） -->
                <view class="card-inner" :class="{ 'has-mini-dots': showBottomMiniDots(card) }" :style="cardInnerStyle(effCardForSlide(card, sl))">
                  <!-- ① 收支核心卡（支持多账本 / 多周期左右滑动切换） -->
                  <template v-if="card.type === 'summary'">
                    <view class="card-text-box" :style="dataCardBackdropStyle(effCardForSlide(card, sl))">
                      <view class="sum-head">
                        <view class="sum-head-left">
                          <text class="card-kicker">{{ summaryCardKicker(card, sl) }}</text>
                        </view>
                        <view class="sum-head-right">
                          <view v-if="cardSlides(card).length > 1 && isWideSpan(card.span)" class="bud-pager" @tap.stop>
                            <view class="bud-pager-arrow" :class="{ disabled: sIdx <= 0 }" @tap.stop="setCardSlideIndex(card, sIdx - 1)">
                              <text>‹</text>
                            </view>
                            <view class="bud-pager-dots">
                              <view
                                v-for="(dotSl, dotIdx) in cardSlides(card)"
                                :key="dotSl.key"
                                class="bud-pager-dot"
                                :class="{ active: dotIdx === sIdx }"
                                @tap.stop="setCardSlideIndex(card, dotIdx)"
                              ></view>
                            </view>
                            <view
                              class="bud-pager-arrow"
                              :class="{ disabled: sIdx >= cardSlides(card).length - 1 }"
                              @tap.stop="setCardSlideIndex(card, sIdx + 1)"
                            >
                              <text>›</text>
                            </view>
                          </view>
                          <view class="eye-btn" @tap.stop="togglePrivacy">
                            <AppIcon
                              :name="privacyHidden ? 'eye-off' : 'eye'"
                              :color="effCardForSlide(card, sl).textColor || theme.textMuted"
                              :size="24"
                              :raw-color="Boolean(effCardForSlide(card, sl).textColor)"
                            />
                          </view>
                        </view>
                      </view>
                      <text class="sum-big" :class="{ compact: isNarrowSpan(card.span), half: card.span === 'span-6' }">
                        {{ summaryLeadValue(card, sl) }}
                      </text>
                      <view class="sum-metrics">
                        <view v-for="m in summaryExtraMetrics(card, sl)" :key="m.key" class="sum-metric-item">
                          <text class="sum-metric-label">{{ m.label }}</text>
                          <text class="sum-metric-val">{{ m.value }}</text>
                        </view>
                      </view>
                    </view>
                  </template>

                  <!-- ② 圆环月度预算卡（支持所有账本 / 个人账本 / 共享账本自由勾选 + 图文背景 + 左右滑动切换） -->
                  <template v-else-if="card.type === 'budget'">
                    <view
                      class="bud-swipe-area"
                      :class="{ compact: isNarrowSpan(card.span), half: isHalfSpan(card.span) }"
                      :style="dataCardBackdropStyle(effCardForSlide(card, sl))"
                    >
                      <view class="bud-head">
                        <view class="bud-title-group">
                          <text class="card-title">本月预算</text>
                          <view v-if="sl?.canToggleScope" class="bud-scope-seg" @tap.stop>
                            <view
                              class="bud-scope-opt"
                              :class="{ active: effectiveBudgetScope(card, sl) === 'book' }"
                              @tap.stop="toggleBudgetCardScope(card, 'book')"
                            >
                              <text>整本</text>
                            </view>
                            <view
                              class="bud-scope-opt"
                              :class="{ active: effectiveBudgetScope(card, sl) === 'mine' }"
                              @tap.stop="toggleBudgetCardScope(card, 'mine')"
                            >
                              <text>我的</text>
                            </view>
                          </view>
                        </view>
                        <view class="bud-limit-btn" @tap.stop="openBudgetModal(card)">
                          <text class="bud-limit-txt">
                            {{ budgetInfo(card, sl).configured ? formatMaskedMoney(budgetInfo(card, sl).limit, privacyHidden, '') : '去设置' }}
                          </text>
                          <AppIcon
                            name="edit"
                            :color="effCardForSlide(card, sl).textColor || effectiveTheme.accentSolid"
                            :size="22"
                            :raw-color="Boolean(effCardForSlide(card, sl).textColor)"
                          />
                        </view>
                      </view>

                      <!-- 账本来源小标题 + 左右滑动页码指示（单页时不显示指示器） -->
                      <view class="bud-book-bar">
                        <view class="bud-book-pill">
                          <view
                            class="bud-book-dot"
                            :class="sl?.kind === 'all' || sl?.kind === 'all_shared' ? 'all' : sl?.personal ? 'personal' : 'shared'"
                          ></view>
                          <text class="bud-book-txt">
                            {{ sl?.badgeText || currentBook?.name || '个人账本' }}
                          </text>
                        </view>
                        <view v-if="cardSlides(card).length > 1" class="bud-pager" @tap.stop>
                          <view class="bud-pager-arrow" :class="{ disabled: sIdx <= 0 }" @tap.stop="setCardSlideIndex(card, sIdx - 1)">
                            <text>‹</text>
                          </view>
                          <view class="bud-pager-dots">
                            <view
                              v-for="(dotSl, dotIdx) in cardSlides(card)"
                              :key="dotSl.key"
                              class="bud-pager-dot"
                              :class="{ active: dotIdx === sIdx }"
                              @tap.stop="setCardSlideIndex(card, dotIdx)"
                            ></view>
                          </view>
                          <view
                            class="bud-pager-arrow"
                            :class="{ disabled: sIdx >= cardSlides(card).length - 1 }"
                            @tap.stop="setCardSlideIndex(card, sIdx + 1)"
                          >
                            <text>›</text>
                          </view>
                        </view>
                      </view>

                      <template v-if="budgetInfo(card, sl).configured">
                        <view class="bud-main" :class="{ compact: isNarrowSpan(card.span) }">
                          <view class="bud-ring" :class="{ compact: isNarrowSpan(card.span) }">
                            <image class="bud-ring-svg" :src="budgetRingSvgUri(card, sl)" mode="aspectFit" />
                            <view class="bud-ring-center">
                              <view class="bud-ring-num-row">
                                <text class="bud-ring-pct" :style="{ color: budgetStatusColorHex(card, sl) }">
                                  {{ Math.round(budgetInfo(card, sl).usedPercent) }}
                                </text>
                                <text class="bud-ring-unit" :style="{ color: budgetStatusColorHex(card, sl) }">%</text>
                              </view>
                              <text
                                v-if="!isNarrowSpan(card.span)"
                                class="bud-ring-sub"
                                :class="{
                                  'is-warn': budgetInfo(card, sl).status === 'WARNING',
                                  'is-exceeded': budgetInfo(card, sl).status === 'EXCEEDED'
                                }"
                              >
                                {{ budgetRingStatusLabel(card, sl) }}
                              </text>
                            </view>
                          </view>
                          <view class="bud-stats">
                            <view class="bud-stat-col">
                              <text class="bud-stat-num">
                                {{ formatMaskedMoney(budgetInfo(card, sl).used, privacyHidden, '') }}
                              </text>
                              <text class="bud-stat-label">
                                {{ effectiveBudgetScope(card, sl) === 'mine' ? '我已承担' : '已消费' }}
                              </text>
                            </view>
                            <view class="bud-stat-divider"></view>
                            <view class="bud-stat-col">
                              <text class="bud-stat-num" :style="{ color: budgetRemainingColorHex(card, sl) }">
                                {{ formatMaskedMoney(Math.abs(budgetInfo(card, sl).remaining), privacyHidden, budgetInfo(card, sl).exceeded ? '-' : '') }}
                              </text>
                              <text class="bud-stat-label">
                                {{ budgetInfo(card, sl).exceeded ? '已超支' : '剩余额度' }}
                              </text>
                            </view>
                          </view>
                        </view>

                        <view v-if="card.cfg?.showDailyHint !== false && card.span === 'span-12x2'" class="bud-daily">
                          <view class="bud-daily-row">
                            <view class="bud-dot-label">
                              <view class="bud-dot amber"></view>
                              <text>本月日均消费</text>
                            </view>
                            <text class="bud-daily-val">
                              {{ formatMaskedMoney(budgetInfo(card, sl).avgDailyUsed, privacyHidden, '') }}
                            </text>
                          </view>
                          <view class="bud-daily-row">
                            <view class="bud-dot-label">
                              <view class="bud-dot blue"></view>
                              <text>剩余每日可消费</text>
                            </view>
                            <text class="bud-daily-val">
                              {{ formatMaskedMoney(budgetInfo(card, sl).dailyRemaining, privacyHidden, '') }}
                            </text>
                          </view>
                        </view>
                      </template>

                      <view v-else class="bud-empty" @tap.stop="openBudgetModal(card)">
                        <text class="bud-empty-title">
                          {{ budgetEmptyTitle(card, sl) }}
                        </text>
                        <text class="bud-empty-cta">
                          {{
                            sl?.kind === 'empty_shared'
                              ? canCreateSharedBook
                                ? '点此切换展示范围或去创建共享账本 ›'
                                : '点此切换预算展示范围 ›'
                              : '点此设置，开启圆环进度提醒 ›'
                          }}
                        </text>
                      </view>
                    </view>
                  </template>

                  <!-- ③ 周期收支卡（年 / 月 / 周 / 日自由勾选，支持收支都看 / 仅支出 / 仅收入，1项固定、多项可滑动） -->
                  <template v-else-if="card.type === 'period'">
                    <view class="card-text-box" :style="dataCardBackdropStyle(effCardForSlide(card, sl))">
                      <text class="card-kicker">{{ periodLabel(card, sl) }}</text>
                      <view class="period-nums" :class="{ single: periodDisplayMode(card, sl) !== 'both' }">
                        <text
                          v-if="periodDisplayMode(card, sl) !== 'expense'"
                          class="period-inc"
                          :class="{ solo: periodDisplayMode(card, sl) === 'income' }"
                        >
                          +{{ formatMaskedMoney(periodData(card, sl).income, privacyHidden, '') }}
                        </text>
                        <text
                          v-if="periodDisplayMode(card, sl) !== 'income'"
                          class="period-exp"
                          :class="{ solo: periodDisplayMode(card, sl) === 'expense' }"
                        >
                          -{{ formatMaskedMoney(periodData(card, sl).expense, privacyHidden, '') }}
                        </text>
                      </view>
                    </view>
                  </template>

                  <!-- ④ 单分类收支卡（正常态轻点 (月) 切换周期，右下角迷你 + 支持 2 秒原地快记） -->
                  <template v-else-if="card.type === 'category'">
                    <view
                      class="card-text-box cat-box"
                      :class="{ compact: isNarrowSpan(card.span), half: isHalfSpan(card.span) }"
                      :style="dataCardBackdropStyle(effCardForSlide(card, sl))"
                    >
                      <view class="cat-top">
                        <text class="cat-name">{{ shortCategoryName(card) }}</text>
                        <text v-if="cardMemberTag(card)" class="cat-member">·{{ cardMemberTag(card) }}</text>
                        <text class="cat-period" @tap.stop="cycleCategoryPeriod(card)">{{ categoryPeriodTag(card) }}</text>
                      </view>
                      <view class="cat-bottom">
                        <CategoryIcon
                          v-if="!effCardForSlide(card, sl).bgImage && !isNarrowSpan(card.span)"
                          :category-key="card.cfg?.categoryKey || 'tag'"
                          :category-name="shortCategoryName(card)"
                          :type="card.cfg?.entryType || 'EXPENSE'"
                          :categories="overviewAllCategories"
                          :size="isHalfSpan(card.span) ? 38 : 44"
                          :icon-size="isHalfSpan(card.span) ? 20 : 24"
                          radius="12rpx"
                        />
                        <text class="cat-amt" :class="{ income: card.cfg?.entryType === 'INCOME' }">
                          {{ formatMaskedMoney(categoryAmount(card), privacyHidden, '') }}
                        </text>
                        <view v-if="!editMode" class="cat-quick-plus" @tap.stop="openCategoryQuickPad(card)">
                          <AppIcon name="plus" :color="effectiveTheme.accentSolid" :size="20" :stroke-width="2.6" raw-color />
                        </view>
                      </view>
                    </view>
                  </template>

                  <!-- ⑤ 纪念日 / 倒计时卡（支持叠放 1～5 条左右滑动；大方块卡采用杂志感大号数字+里程碑排版） -->
                  <template v-else-if="card.type === 'countdown'">
                    <view class="cd-stage" :class="{ 'is-tall': isTallSpan(card.span) }" :style="countdownStageStyle(effCardForSlide(card, sl))">
                      <view
                        class="cd-wrap"
                        :class="{
                          'has-backdrop': hasCountdownBackdrop(effCardForSlide(card, sl)),
                          'is-tall': isTallSpan(card.span)
                        }"
                        :style="countdownBoxStyle(effCardForSlide(card, sl), card.span)"
                      >
                        <template v-if="isTallSpan(card.span)">
                          <text class="cd-kicker">{{ countdownInfo(card, sl).sub }}</text>
                          <view v-if="countdownDisplayParts(card, sl).isNumericDays" class="cd-hero-row">
                            <text class="cd-hero-num">{{ countdownDisplayParts(card, sl).num }}</text>
                            <text class="cd-hero-unit">{{ countdownDisplayParts(card, sl).unit }}</text>
                          </view>
                          <text v-else class="cd-headline tall">{{ countdownInfo(card, sl).headline }}</text>
                          <text v-if="countdownMilestoneHint(card, sl)" class="cd-milestone">
                            {{ countdownMilestoneHint(card, sl) }}
                          </text>
                          <view
                            v-if="!editMode && isStreakCountdownSlide(card, sl) && showHomeNoSpendPill"
                            class="cd-nospend-pill"
                            :class="{ checked: overview.todayNoSpendCheckedIn }"
                            @tap.stop="handleHomeNoSpendTap"
                          >
                            <text>{{ overview.todayNoSpendCheckedIn ? '✓ 今日0消费' : '今日无消费' }}</text>
                          </view>
                        </template>
                        <template v-else>
                          <text class="cd-headline">{{ countdownInfo(card, sl).headline }}</text>
                          <text class="cd-sub">{{ countdownInfo(card, sl).sub }}</text>
                          <view
                            v-if="!editMode && isStreakCountdownSlide(card, sl) && showHomeNoSpendPill"
                            class="cd-nospend-pill compact"
                            :class="{ checked: overview.todayNoSpendCheckedIn }"
                            @tap.stop="handleHomeNoSpendTap"
                          >
                            <text>{{ overview.todayNoSpendCheckedIn ? '✓ 今日0消费' : '今日无消费' }}</text>
                          </view>
                        </template>
                      </view>
                    </view>
                  </template>

                  <!-- ⑥ 攒钱荷包卡（自由勾选单个或多个荷包滑动，小卡自动紧凑单行防折行） -->
                  <template v-else-if="card.type === 'wallet'">
                    <view
                      class="card-text-box wal-box"
                      :class="{ compact: isNarrowSpan(card.span), half: isHalfSpan(card.span) }"
                      :style="dataCardBackdropStyle(effCardForSlide(card, sl))"
                    >
                      <view class="wal-top" :class="{ 'has-quick': !editMode && Boolean(walletCardInfo(card, sl).walletId) }">
                        <text class="wal-title">{{ walletCardTitle(card, sl) }}</text>
                        <view v-if="!editMode && walletCardInfo(card, sl).walletId" class="wal-quick-btn" @tap.stop="openWalletQuickPad(card)">
                          <text>+存</text>
                        </view>
                        <text v-else-if="walletCardSub(card, sl)" class="wal-sub">{{ walletCardSub(card, sl) }}</text>
                      </view>
                      <view class="wal-bottom">
                        <text class="wal-amt">
                          {{ formatMaskedMoney(walletCardInfo(card, sl).balance, privacyHidden) }}
                        </text>
                        <view v-if="card.cfg?.showProgress !== false && walletCardInfo(card, sl).hasTarget" class="wal-bar">
                          <view class="wal-bar-fill" :style="{ width: walletCardInfo(card, sl).pct + '%' }"></view>
                        </view>
                      </view>
                    </view>
                  </template>

                  <!-- ⑥-b 心愿单进度卡（左清右遮，支持半透明灰蒙层 / 磨砂去雾与多心愿滑动） -->
                  <template v-else-if="card.type === 'wish'">
                    <view
                      class="card-text-box hwish-box"
                      :class="{
                        compact: isNarrowSpan(card.span),
                        half: isHalfSpan(card.span),
                        tall: isTallSpan(card.span),
                        empty: sl.empty
                      }"
                      :style="dataCardBackdropStyle(effCardForSlide(card, sl))"
                    >
                      <view class="hwish-top">
                        <view class="hwish-title-col">
                          <view class="hwish-title-row">
                            <text class="hwish-title">{{ sl.title }}</text>
                            <text v-if="!sl.empty && isWideSpan(card.span) && sl.walletName" class="hwish-wallet-tag">
                              {{ sl.walletName }}
                            </text>
                          </view>
                          <text v-if="sl.note && isTallSpan(card.span)" class="hwish-note">{{ sl.note }}</text>
                        </view>
                        <view class="hwish-pct-badge" :class="{ achieved: sl.achieved, ready: sl.ready, empty: sl.empty }">
                          <text v-if="sl.empty">去许愿 ›</text>
                          <text v-else-if="sl.achieved">已圆梦</text>
                          <text v-else-if="sl.ready">{{ isWideSpan(card.span) ? '已攒满 · 待圆梦' : '待圆梦' }}</text>
                          <text v-else>{{ sl.progressPercent }}%</text>
                        </view>
                      </view>

                      <view v-if="!sl.empty" class="hwish-bottom">
                        <view v-if="card.cfg?.showAmount !== false" class="hwish-money">
                          <template v-if="!sl.achieved && Number(sl.wishSpentAmount || 0) > 0 && isWideSpan(card.span)">
                            <text class="hwish-saved">剩 {{ formatMaskedMoney(sl.wishBalance, privacyHidden) }}</text>
                            <text class="hwish-target">
                              · 已花 {{ formatMaskedMoney(sl.wishSpentAmount, privacyHidden) }}
                            </text>
                          </template>
                          <template v-else>
                            <text class="hwish-saved">{{ formatMaskedMoney(sl.savedAmount, privacyHidden) }}</text>
                            <text v-if="!isNarrowSpan(card.span)" class="hwish-target">
                              / {{ formatMaskedMoney(sl.targetAmount, privacyHidden) }}
                            </text>
                          </template>
                        </view>
                        <view v-else class="hwish-money">
                          <text class="hwish-target">
                            {{ sl.achieved ? '心愿已圆梦' : (sl.ready ? '已攒满 · 待圆梦' : `进度 ${sl.progressPercent}%`) }}
                          </text>
                        </view>
                        <view
                          v-if="!editMode && !sl.achieved && sl.ready && sl.walletId && !isNarrowSpan(card.span)"
                          class="hwish-save-pill fulfill"
                          @tap.stop="openWishFulfillPad(card, sl)"
                        >
                          <text>{{ isHalfSpan(card.span) ? '去圆梦' : '✨ 去圆梦' }}</text>
                        </view>
                        <view
                          v-else-if="!editMode && !sl.achieved && sl.walletId && !isNarrowSpan(card.span)"
                          class="hwish-save-pill"
                          @tap.stop="openWishQuickPad(card, sl)"
                        >
                          <text>{{ isHalfSpan(card.span) ? '+攒' : '+ 攒一笔' }}</text>
                        </view>
                      </view>
                      <view v-else class="hwish-empty-foot">
                        <text class="hwish-note">点此前往心愿墙，用攒钱进度点亮封面</text>
                      </view>
                    </view>
                  </template>

                  <!-- ⑦ 分账计算器卡（直达常用分账方案，支持多方案滑动切换） -->
                  <template v-else-if="card.type === 'calculator'">
                    <view
                      class="card-text-box calc-box"
                      :class="{ compact: isNarrowSpan(card.span), half: isHalfSpan(card.span) }"
                      :style="dataCardBackdropStyle(effCardForSlide(card, sl))"
                    >
                      <view class="calc-top">
                        <view class="calc-title-wrap">
                          <text class="calc-avatar">{{ sl.avatar || '🧮' }}</text>
                          <text class="calc-name">{{ sl.name }}</text>
                        </view>
                        <view v-if="!editMode && !sl.empty && !isNarrowSpan(card.span)" class="calc-go-pill" @tap.stop="openCalculatorCard(card)">
                          <text>{{ isHalfSpan(card.span) ? '分账' : '去分账' }}</text>
                        </view>
                      </view>
                      <template v-if="!sl.empty">
                        <view class="calc-mid">
                          <text v-if="sl.latestBillTotal != null" class="calc-amt">
                            {{ formatMaskedMoney(sl.latestBillTotal, privacyHidden) }}
                          </text>
                          <text v-else class="calc-amt empty-amt">待记首单</text>
                          <view v-if="sl.unsettledCount > 0" class="calc-status warn">
                            <text>{{ sl.unsettledCount }}笔待结</text>
                          </view>
                          <view v-else-if="sl.billCount > 0" class="calc-status ok">
                            <text>已结清</text>
                          </view>
                        </view>
                        <text class="calc-meta">
                          {{ sl.latestBillPeriod ? `最近 ${sl.latestBillPeriod} · ${sl.memberCount}人` : `${sl.memberCount}人 · ${sl.feeCount}项费用` }}
                        </text>
                      </template>
                      <view v-else class="calc-empty">
                        <text class="calc-meta">暂无分账方案，点此前往创建 ›</text>
                      </view>
                    </view>
                  </template>

                  <!-- ⑧ 近期账单列表卡（支持 全部 / 仅支出 / 仅本人 左右滑动切换 + 图文背景文字底板） -->
                  <template v-else-if="card.type === 'recent'">
                    <view
                      class="rec-wrap"
                      :class="{ compact: isNarrowSpan(card.span), half: isHalfSpan(card.span) }"
                      :style="dataCardBackdropStyle(effCardForSlide(card, sl))"
                    >
                      <view class="rec-head">
                        <view class="rec-head-left">
                          <text class="card-title">近期账单</text>
                          <view v-if="cardMemberTag(card)" class="rec-filter-tag">
                            <text>{{ cardMemberTag(card) }}</text>
                          </view>
                          <view v-if="cardSlides(card).length > 1" class="rec-filter-tag">
                            <text>{{ sl.label }}</text>
                          </view>
                        </view>
                        <view class="rec-head-right">
                          <view v-if="cardSlides(card).length > 1 && isWideSpan(card.span)" class="bud-pager" @tap.stop>
                            <view class="bud-pager-arrow" :class="{ disabled: sIdx <= 0 }" @tap.stop="setCardSlideIndex(card, sIdx - 1)">
                              <text>‹</text>
                            </view>
                            <view class="bud-pager-dots">
                              <view
                                v-for="(dotSl, dotIdx) in cardSlides(card)"
                                :key="dotSl.key"
                                class="bud-pager-dot"
                                :class="{ active: dotIdx === sIdx }"
                                @tap.stop="setCardSlideIndex(card, dotIdx)"
                              ></view>
                            </view>
                            <view
                              class="bud-pager-arrow"
                              :class="{ disabled: sIdx >= cardSlides(card).length - 1 }"
                              @tap.stop="setCardSlideIndex(card, sIdx + 1)"
                            >
                              <text>›</text>
                            </view>
                          </view>
                          <view class="rec-more" @tap.stop="goLedger()">
                            <text>全部 ›</text>
                          </view>
                        </view>
                      </view>
                      <view v-if="filteredRecentEntries(card, sl).length" class="rec-list">
                        <view v-for="entry in filteredRecentEntries(card, sl)" :key="entry.id" class="rec-row">
                          <CategoryIcon
                            :category-key="entry.categoryKey || 'tag'"
                            :category-name="entry.categoryName || ''"
                            :type="entry.type || 'EXPENSE'"
                            :categories="overviewAllCategories"
                            :size="48"
                            :icon-size="24"
                            radius="14rpx"
                          />
                          <view class="rec-copy">
                            <view class="rec-name-row">
                              <text class="rec-name">{{ entry.categoryName || '未分类' }}</text>
                              <text v-if="entry.excludeFromSummary" class="rec-exclude-tag">不计收支</text>
                              <text v-else-if="entry.excludeFromBudget" class="rec-exclude-tag">不计预算</text>
                            </view>
                            <text class="rec-meta"> {{ formatShortDate(entry.entryDate) }}{{ formatEntrySubtitle(entry) }} </text>
                          </view>
                          <text class="rec-amt" :class="[entry.type === 'INCOME' ? 'inc' : 'exp', { 'is-excluded': entry.excludeFromSummary }]">
                            {{ entry.type === 'INCOME' ? '+' : '-' }}{{ formatMaskedMoney(entry.amount, privacyHidden, '') }}
                          </text>
                        </view>
                      </view>
                      <view v-else class="rec-empty">
                        <text>本月暂无记录，点右下角快速记一笔</text>
                      </view>
                    </view>
                  </template>

                  <!-- ⑨ 贴纸 / 画报卡（支持 1～5 页变身手账相册，每页独立美图与图文排版） -->
                  <template v-else-if="card.type === 'poster'">
                    <view v-if="!effCardForSlide(card, sl).bgImage && sl.overlayMode === 'pure'" class="poster-empty">
                      <AppIcon name="image" :color="theme.textMuted" :size="36" />
                      <text class="poster-empty-txt">{{ editMode ? '点此上传美图' : '纯图画报' }}</text>
                    </view>
                    <view v-else-if="sl.overlayMode !== 'pure'" class="poster-stage" :style="posterStageStyle(effCardForSlide(card, sl))">
                      <view
                        class="poster-overlay"
                        :class="{ 'no-bg': effCardForSlide(card, sl).textBgMode === 'none' }"
                        :style="posterOverlayStyle(effCardForSlide(card, sl))"
                      >
                        <text class="poster-caption" :style="posterCaptionStyle(effCardForSlide(card, sl))">{{ posterCaption(card, sl) }}</text>
                        <view
                          v-if="!editMode && sl.overlayMode === 'streak' && showHomeNoSpendPill"
                          class="cd-nospend-pill compact"
                          :class="{ checked: overview.todayNoSpendCheckedIn }"
                          @tap.stop="handleHomeNoSpendTap"
                        >
                          <text>{{ overview.todayNoSpendCheckedIn ? '✓ 今日0消费' : '今日无消费' }}</text>
                        </view>
                        <text v-if="sl.subSlogan && sl.overlayMode === 'slogan'" class="poster-sub" :style="posterSubStyle(effCardForSlide(card, sl))">
                          {{ sl.subSlogan }}
                        </text>
                      </view>
                    </view>
                  </template>
                </view>
              </view>
            </view>
          </view>

          <!-- 极简底部圆点指示器（仅半宽/小方/画报等多页卡显示；单页卡完全隐藏） -->
          <view v-if="showBottomMiniDots(card)" class="card-mini-dots" @tap.stop>
            <view
              v-for="(sl, sIdx) in cardSlides(card)"
              :key="sl.key"
              class="card-mini-dot"
              :class="{ active: sIdx === cardSlideIndex(card) }"
              @tap.stop="setCardSlideIndex(card, sIdx)"
            ></view>
          </view>
        </view>
      </view>

      <!-- 底部动态留白：装扮态随抽屉高度动态撑开，确保最底部卡片也能滚到抽屉上方完整预览 -->
      <view class="ov-bottom-spacer" :class="{ 'has-dock': editMode }" :style="editMode ? { height: `${Math.max(360, dockHeightPx + 180)}px` } : {}"></view>
    </scroll-view>

    <!-- 拖拽中全屏手势锁定层（防止真机/模拟器拖拽时触发底层页面滚动回弹） -->
    <view
      v-if="dragIndex !== -1"
      class="drag-capture-layer"
      @touchmove.stop.prevent="onGridTouchMove"
      @touchend.stop="onGridTouchEnd"
      @touchcancel.stop="onGridTouchEnd"
    ></view>

    <!-- 拖拽中的浮动指示标签（GPU translate3d 零重排） -->
    <view
      v-if="dragIndex !== -1"
      class="drag-ghost"
      :style="{ transform: `translate3d(${dragGhostX}px, ${dragGhostY}px, 0)` }"
    >
      <AppIcon name="grip" :color="effectiveTheme.accentText" :size="22" raw-color />
      <text>拖动中 · {{ dragCardName }}</text>
    </view>

    <!-- 沉浸装扮底部三档可拖拽多层级抽屉（多页卡自动支持按子页独立换图与配色） -->
    <view @tap.stop>
      <HomeDressDock
        ref="dressDockRef"
        :visible="editMode && !saveThemeModalVisible"
        :selected-card="selectedCardEffective"
        :raw-selected-card="selectedCard"
        :selected-slides="selectedCardSlides"
        :active-slide-index="selectedCardSlideIndex"
        :active-suite-key="activeSuiteKey"
        :active-official-key="activeOfficialThemeKey"
        :extracted-palette="extractedPalette"
        :image-url-map="cardImageUrlMap"
        :initial-custom-theme="colorPickerInitialCustom"
        :fab-style="layout.fabStyle"
        :fab-icon="layout.fabIcon"
        :fab-image="resolvedFabImage"
        :fab-image-fit="layout.fabImageFit || 'circle'"
        :wallets="overview.wallets || []"
        :wishes="overview.wishes || []"
        :categories="overview.categories || []"
        :calculators="overview.calculators || []"
        :books="books"
        :members="overview.memberBreakdowns || []"
        :is-personal-book="isPersonalBook"
        :accent-color="effectiveTheme.accentSolid"
        :accent-text="effectiveTheme.accentText"
        :icon-muted="effectiveTheme.textSub"
        @apply-suite="handleApplyStyleSuite"
        @apply-official-pack="handleApplyOfficialPack"
        @open-theme-store="openThemeStoreFromDock"
        @apply-theme-asset="handleApplyThemeAsset"
        @live-custom-theme="handlePreviewCustomTheme"
        @commit-custom-theme="handleCommitInlineCustomTheme"
        @add-card="handleAddCard"
        @change-fab-style="handleChangeFabStyle"
        @change-fab-icon="handleChangeFabIcon"
        @pick-fab-image="handlePickFabImage"
        @clear-fab-image="handleClearFabImage"
        @change-fab-image-fit="handleChangeFabImageFit"
        @pick-image="handlePickCardImage"
        @clear-image="handleClearCardImage"
        @pick-sticker="handlePickCardSticker"
        @add-sticker-asset="handleAddStickerAsset"
        @remove-sticker="handleRemoveCardSticker"
        @patch-card="handlePatchSelectedCard"
        @patch-card-cfg="handlePatchSelectedCardCfg"
        @change-card-type="handleChangeCardType"
        @duplicate-card="handleDuplicateSelectedCard"
        @delete-card="quickDeleteCard"
        @live-patch-card="handleLivePatchSelectedCard"
        @cancel-live-patch="clearLiveCardOverride"
        @select-slide="handleSelectSelectedCardSlide"
        @sync-style-all="handleSyncStyleToAll"
        @set-span="handleSetCardSpan"
        @apply-extracted-all="handleApplyExtractedAll"
        @apply-extracted-part="handleApplyExtractedPart"
        @exit-card-mode="handleExitCardMode"
        @height-change="onDressDockHeightChange"
      />
    </view>

    <!-- 正常态 2 秒原地快捷记账数字键盘（供单分类收支卡使用） -->
    <HomeQuickPadSheet
      :visible="quickPadVisible"
      :mode="quickPadMeta.mode"
      :title="quickPadMeta.title"
      :subtitle="quickPadMeta.subtitle"
      :icon-name="quickPadMeta.iconName"
      :icon-color="quickPadMeta.iconColor"
      :icon-bg="quickPadMeta.iconBg"
      :is-income="quickPadMeta.isIncome"
      :submitting="quickPadSubmitting"
      @close="quickPadVisible = false"
      @submit="handleQuickPadSubmit"
    />

    <!-- 荷包 / 心愿单「存一笔」弹窗（与荷包详情与心愿墙共用完整存入弹窗：某月结余转入 / 直接存入 / 可选计入心愿单） -->
    <WishDepositSheet
      :visible="wishDepositVisible"
      :wish="wishDepositTarget"
      :wallet="walletDepositTarget"
      :wishes="overview.wishes || []"
      :book-id="activeBookId"
      @close="closeDepositSheet"
      @submitted="handleWishDepositSubmitted"
    />

    <!-- 首页心愿单「去圆梦」弹窗（已攒满心愿直接原地圆梦并可选同步记账） -->
    <WishFulfillSheet
      :visible="wishFulfillVisible"
      :wish="wishFulfillTarget"
      :wallet-categories="wishFulfillWalletCategories"
      :free-balance="wishFulfillWalletFreeBalance"
      :book-id="activeBookId"
      @close="wishFulfillVisible = false"
      @fulfilled="handleWishFulfilled"
    />

    <!-- 单分类明细抽屉（轻点分类卡原地查看该分类在当前周期的流水，不打断首页心流） -->
    <HomeCategoryDrilldownSheet
      :visible="categoryDrilldownVisible"
      :book-id="activeBookId"
      :book-name="currentBook?.name || '个人账本'"
      :is-shared-book="currentBook?.personal === false"
      :category-key="categoryDrilldownMeta.categoryKey"
      :entry-type="categoryDrilldownMeta.entryType"
      :period="categoryDrilldownMeta.period"
      :year="overview?.year || new Date().getFullYear()"
      :month="overview?.month || new Date().getMonth() + 1"
      :title="categoryDrilldownMeta.title"
      :icon-name="categoryDrilldownMeta.iconName"
      :icon-color="categoryDrilldownMeta.iconColor"
      :icon-bg="categoryDrilldownMeta.iconBg"
      :accent-text="effectiveTheme.accentText || '#ffffff'"
      :privacy-hidden="privacyHidden"
      @close="categoryDrilldownVisible = false"
      @quick-add="handleCategoryDrilldownQuickAdd"
    />

    <!-- 悬浮快速记账入口（样式一：原生 5 Tab 上方悬浮，支持极简圆钮/双键药丸/隐藏） -->
    <template v-if="!editMode && !isQuickLedgerModalOpen && layout.fabStyle !== 'hidden'">
      <!-- 4 合 1 主题融合快速记账面板（1+3 Bento 分层结构，自适应全站浅色/暗夜/精品主题） -->
      <view v-if="fabMenuOpen" class="fab-menu-layer">
        <view class="fab-menu-backdrop" @tap="fabMenuOpen = false"></view>
        <view class="fab-menu-pop" :class="{ 'is-dark': effectiveTheme.isDark }">
          <view class="fab-menu-tint"></view>
          <view class="fab-menu-inner">
            <view class="fab-menu-head">
              <view class="fab-head-left">
                <image
                  v-if="resolvedFabImage"
                  class="fab-head-sticker"
                  :class="layout.fabImageFit === 'sticker' ? 'sticker' : 'circle'"
                  :src="resolvedFabImage"
                  :mode="layout.fabImageFit === 'sticker' ? 'aspectFit' : 'aspectFill'"
                  lazy-load
                  :webp="!isGifImageUrl(resolvedFabImage)"
                />
                <view v-else class="fab-head-badge">
                  <AppIcon name="sparkles" :color="effectiveTheme.accentSolid" :size="24" raw-color />
                </view>
                <text class="fab-head-title">快速记一笔</text>
              </view>
              <view class="fab-book-pill">
                <text class="fab-book-pill-txt">{{ currentBook?.name || '个人账本' }}</text>
              </view>
            </view>

            <!-- 主入口：语音快记（主题主色渐变 Hero 卡，自动跟随主题贴纸图） -->
            <view class="fab-hero-btn" :class="{ 'on-light-accent': effectiveTheme.accentText !== '#ffffff' }" @tap="triggerLedgerAction('voice')">
              <view class="fab-hero-orb" :class="{ 'has-theme-img': Boolean(quickMenuIcons?.voice) }">
                <image v-if="quickMenuIcons?.voice" class="fab-hero-img" :src="quickMenuIcons.voice" mode="aspectFit" lazy-load webp />
                <AppIcon v-else name="mic" :color="effectiveTheme.accentText" :size="32" raw-color />
              </view>
              <view class="fab-hero-copy">
                <text class="fab-hero-title">语音快记</text>
                <text class="fab-hero-sub">说一句话，自动拆分多笔消费</text>
              </view>
              <view class="fab-hero-arrow">
                <AppIcon name="chevron-right" :color="effectiveTheme.accentText" :size="26" raw-color />
              </view>
            </view>

            <!-- 辅入口：3 列同色系 Bento 卡片（套系主题下自动展示专属贴纸图标，铺满圆角无底色露边） -->
            <view class="fab-menu-grid">
              <view class="fab-tile" @tap="triggerLedgerAction('text')">
                <view class="fab-tile-ic" :class="{ 'has-theme-img': Boolean(quickMenuIcons?.text) }">
                  <image v-if="quickMenuIcons?.text" class="fab-tile-img" :src="quickMenuIcons.text" mode="aspectFill" lazy-load webp />
                  <AppIcon v-else name="keyboard" :color="effectiveTheme.accentSolid" :size="30" raw-color />
                </view>
                <text class="fab-tile-title">打字速记</text>
                <text class="fab-tile-sub">一句话快速拆账</text>
              </view>
              <view class="fab-tile" @tap="triggerLedgerAction('manual')">
                <view class="fab-tile-ic" :class="{ 'has-theme-img': Boolean(quickMenuIcons?.manual) }">
                  <image
                    v-if="quickMenuIcons?.manual"
                    class="fab-tile-img"
                    :class="{ circle: quickMenuIcons.isCircleManual }"
                    :src="quickMenuIcons.manual"
                    mode="aspectFill"
                    lazy-load
                    webp
                  />
                  <AppIcon v-else name="edit" :color="effectiveTheme.accentSolid" :size="28" raw-color />
                </view>
                <text class="fab-tile-title">手动明细</text>
                <text class="fab-tile-sub">选分类精记</text>
              </view>
              <view class="fab-tile" @tap="triggerLedgerAction('template')">
                <view class="fab-tile-ic" :class="{ 'has-theme-img': Boolean(quickMenuIcons?.template) }">
                  <image v-if="quickMenuIcons?.template" class="fab-tile-img" :src="quickMenuIcons.template" mode="aspectFill" lazy-load webp />
                  <AppIcon v-else name="zap" :color="effectiveTheme.accentSolid" :size="28" raw-color />
                </view>
                <text class="fab-tile-title">快捷模板</text>
                <text class="fab-tile-sub">固定账秒记</text>
              </view>
            </view>
          </view>
        </view>
      </view>

      <!-- 极简圆钮（支持内置图标 / 自定义圆形头像 / 透明卡通贴纸） -->
      <view
        v-if="layout.fabStyle === 'circle'"
        class="fab-circle"
        :class="{
          'is-open': fabMenuOpen,
          'is-photo': Boolean(resolvedFabImage) && !fabMenuOpen && (layout.fabImageFit || 'circle') === 'circle',
          'is-sticker': Boolean(resolvedFabImage) && !fabMenuOpen && layout.fabImageFit === 'sticker'
        }"
        @tap="fabMenuOpen = !fabMenuOpen"
        @longpress="onFabLongPress"
      >
        <image
          v-if="resolvedFabImage && !fabMenuOpen"
          class="fab-custom-img"
          :class="layout.fabImageFit === 'sticker' ? 'sticker' : 'circle'"
          :src="resolvedFabImage"
          :mode="layout.fabImageFit === 'sticker' ? 'aspectFit' : 'aspectFill'"
          lazy-load
          :webp="!isGifImageUrl(resolvedFabImage)"
        />
        <AppIcon
          v-else
          :name="fabMenuOpen ? 'x' : layout.fabIcon || 'edit'"
          :color="fabMenuOpen ? effectiveTheme.textMain : effectiveTheme.accentText"
          :size="fabMenuOpen ? 36 : 40"
          raw-color
        />
      </view>

      <!-- 双键药丸（支持自定义背景图 + 柔光护字遮罩） -->
      <view v-else-if="layout.fabStyle === 'pill'" class="fab-pill" :class="{ 'has-bg': Boolean(resolvedFabImage) }">
        <image
          v-if="resolvedFabImage"
          class="fab-pill-bg"
          :class="{ 'is-sticker-bleed': isPillStickerBleed }"
          :src="resolvedFabImage"
          mode="aspectFill"
          lazy-load
          :webp="!isGifImageUrl(resolvedFabImage)"
        />
        <view v-if="resolvedFabImage" class="fab-pill-scrim"></view>
        <view class="fab-pill-half" @tap="triggerLedgerAction('voice')">
          <AppIcon name="mic" :color="resolvedFabImage ? '#ffffff' : effectiveTheme.accentText" :size="28" raw-color />
          <text class="fab-pill-txt">语音</text>
        </view>
        <view class="fab-pill-div"></view>
        <view class="fab-pill-half" @tap="triggerLedgerAction('manual')">
          <AppIcon name="edit" :color="resolvedFabImage ? '#ffffff' : effectiveTheme.accentText" :size="28" raw-color />
          <text class="fab-pill-txt">记一笔</text>
        </view>
      </view>
    </template>

    <!-- 首页原地快捷记账弹窗组（语音速记 / 打字速记 / 手动明细 / 速记草稿确认 / 快捷模板，无需跳离首页） -->
    <HomeQuickAiSheet
      ref="quickAiSheetRef"
      :visible="quickAiModalVisible"
      :initial-mode="quickAiInitialMode"
      :books="books"
      :active-book-id="activeBookId"
      :is-recording="quickVoiceRecording"
      :record-seconds="quickVoiceSeconds"
      :record-remaining="quickVoiceRemaining"
      :parsing="quickAiParsing"
      @close="closeQuickAiModal"
      @select-book="handleQuickSheetBookChange"
      @voice-start="startQuickAiVoice"
      @voice-end="stopQuickAiVoice"
      @voice-cancel="cancelQuickAiVoice"
      @submit-text="submitQuickAiText"
      @switch-manual="switchQuickAiToManual"
      @go-ledger="goLedgerFromQuickSheet"
    />

    <view v-if="hasLedgerOverlayOpen" class="ov-ledger-sheets-host">
      <LedgerAiDraftSheet
        v-if="quickDraftModalVisible"
        ref="quickDraftSheetRef"
        :visible="quickDraftModalVisible"
        :transcript="quickDraftTranscript"
        :summary="quickDraftSummary"
        :initial-drafts="quickInitialDrafts"
        :books="books"
        :active-book-id="activeBookId"
        :today-i-s-o="todayISO"
        :expense-categories="quickExpenseCategories"
        :income-categories="quickIncomeCategories"
        :expense-groups="quickExpenseGroups"
        :income-groups="quickIncomeGroups"
        :payment-methods="quickPaymentMethods"
        :wallets="quickLedgerWallets"
        :wallet-privacy-hidden="privacyHidden"
        @close="quickDraftModalVisible = false"
        @saved="onQuickDraftsSaved"
        @voice-append-start="startQuickDraftVoiceAppend"
        @voice-end="stopQuickAiVoice"
        @voice-cancel="cancelQuickAiVoice"
      />

      <LedgerAiUpdateSheet
        v-if="quickUpdateModalVisible"
        :visible="quickUpdateModalVisible"
        :transcript="quickUpdateTranscript"
        :summary="quickUpdateSummary"
        :initial-proposals="quickUpdateProposals"
        :today-i-s-o="todayISO"
        :expense-categories="quickExpenseCategories"
        :income-categories="quickIncomeCategories"
        :expense-groups="quickExpenseGroups"
        :income-groups="quickIncomeGroups"
        :payment-methods="quickPaymentMethods"
        @close="quickUpdateModalVisible = false"
        @saved="onQuickUpdatesSaved"
      />

      <LedgerManualSheet
        v-if="quickManualModalVisible"
        ref="quickManualSheetRef"
        :visible="quickManualModalVisible"
        :entry="null"
        :focus-amount="true"
        :books="books"
        :active-book-id="activeBookId"
        :selected-date="''"
        :year="currentYear"
        :month="currentMonth"
        :today-i-s-o="todayISO"
        :expense-categories="quickExpenseCategories"
        :income-categories="quickIncomeCategories"
        :expense-groups="quickExpenseGroups"
        :income-groups="quickIncomeGroups"
        :payment-methods="quickPaymentMethods"
        :wallets="quickLedgerWallets"
        :wallet-privacy-hidden="privacyHidden"
        :is-recording="quickVoiceRecording"
        :manual-voice-editing="false"
        :record-seconds="quickVoiceSeconds"
        @close="quickManualModalVisible = false"
        @saved="onQuickManualSaved"
        @open-custom-cat="openQuickCustomCategoryModal"
      />

      <LedgerTemplateSheet
        v-if="quickTemplateModalVisible"
        :visible="quickTemplateModalVisible"
        :book-id="activeBookId"
        :is-personal-book="isPersonalBook"
        :year="currentYear"
        :month="currentMonth"
        :is-current-month="true"
        :today-i-s-o="todayISO"
        :templates="quickLedgerTemplates"
        :expense-categories="quickExpenseCategories"
        :income-categories="quickIncomeCategories"
        :expense-groups="quickExpenseGroups"
        :income-groups="quickIncomeGroups"
        :payment-methods="quickPaymentMethods"
        :initial-preselect-pending="false"
        :initial-create-mode="false"
        @close="quickTemplateModalVisible = false"
        @refresh-templates="loadQuickLedgerTemplates(true)"
        @applied="onQuickTemplatesApplied"
      />

      <LedgerBookSheet
        v-if="bookPickerVisible"
        :visible="bookPickerVisible"
        :books="books"
        :current-book="currentBook"
        :calculators="bookSheetCalculators"
        :initial-create-mode="bookModalCreateMode"
        :allow-create="canCreateSharedBook"
        :quick-invite-link="quickBookInviteLink"
        :creating-invite="creatingQuickBookInvite"
        :draft-avatar="newBookAvatarDraft"
        @close="closeBookPicker"
        @switch="selectBook"
        @created="onBookCreated"
        @manage="goManageBook"
        @cover="openBookCoverActions"
        @avatar="openBookAvatarActions"
        @pick-draft-avatar="pickNewBookAvatar"
        @clear-draft-avatar="clearNewBookAvatar"
        @open-account="openAccountFromBookModal"
        @open-theme="openThemeFromBookModal"
        @request-calculators="loadBookSheetCalculators"
        @create-invite="generateQuickBookInvite"
      />

      <LedgerCustomCategorySheet
        v-if="quickCustomCatModalVisible"
        :visible="quickCustomCatModalVisible"
        :book-id="activeBookId"
        :initial-type="quickCustomCatInit.type"
        :initial-parent-key="quickCustomCatInit.parentKey"
        :initial-level="quickCustomCatInit.level"
        :expense-categories="quickExpenseCategories"
        :income-categories="quickIncomeCategories"
        :expense-groups="quickExpenseGroups"
        :income-groups="quickIncomeGroups"
        @close="quickCustomCatModalVisible = false"
        @created="onQuickCustomCategoryCreated"
        @deleted="loadQuickLedgerCategories(true)"
      />
    </view>

    <!-- 弹窗 1：双层卡片编辑器（支持多页叠放配置、每页独立样式与上方画布实时预览） -->
    <HomeCardEditorSheet
      :visible="cardEditorVisible"
      :card="editingCard"
      :overview="overview"
      :categories="overview.categories || []"
      :wallets="overview.wallets || []"
      :wishes="overview.wishes || []"
      :books="books"
      :calculators="overview.calculators || []"
      :initial-slide-index="editingCardSlideIndex"
      @close="handleCloseCardEditor"
      @preview="handlePreviewCard"
      @slide-change="handleEditorSlideChange"
      @save="handleSaveCard"
      @delete="handleDeleteCard"
      @duplicate="handleDuplicateCard"
      @move="handleMoveCard"
      @pick-image="handlePickCardImage"
    />

    <!-- 弹窗 2：积木组件库与悬浮记账钮设置 -->
    <HomeAddCardSheet
      :visible="addSheetVisible"
      :accent-color="effectiveTheme.accentSolid"
      :fab-style="layout.fabStyle"
      :fab-icon="layout.fabIcon"
      :fab-image="resolvedFabImage"
      :fab-image-fit="layout.fabImageFit || 'circle'"
      @close="addSheetVisible = false"
      @add-card="handleAddCard"
      @change-fab-style="handleChangeFabStyle"
      @change-fab-icon="handleChangeFabIcon"
      @pick-fab-image="handlePickFabImage"
      @clear-fab-image="handleClearFabImage"
      @change-fab-image-fit="handleChangeFabImageFit"
    />

    <!-- 弹窗 3：月度预算设置（支持所有账本 / 个人账本 / 共享账本自由切换与配置） -->
    <HomeBudgetModal
      :visible="budgetModalVisible"
      :is-personal-book="isPersonalBook"
      :book-budget="overview.budget?.monthlyBudget || 0"
      :personal-budget="overview.budget?.personalBudget?.monthlyBudget || 0"
      :book-budgets="overview.bookBudgets || []"
      :initial-book-id="budgetModalTargetBookId"
      :initial-book-filter="budgetModalBookFilter"
      :initial-budget-slides="budgetModalSelectedSlides"
      :card-uid="budgetModalCardUid"
      :opened-from-all="budgetModalOpenedFromAll"
      :saving="budgetSaving"
      @close="budgetModalVisible = false"
      @save="handleSaveBudget"
    />

    <!-- 弹窗 4：全局自由色盘主题（装扮态开启上半屏实时透视预览） -->
    <ColorPickerSheet
      :visible="colorPickerVisible"
      :initial-custom="colorPickerInitialCustom"
      :fallback-accent="theme.accentSolid"
      :saving="themeSaving"
      :live-preview="true"
      @preview="handlePreviewCustomTheme"
      @close="handleCloseColorPicker"
      @confirm="handleConfirmCustomTheme"
    />

    <!-- 弹窗 5：将当前首页装扮（配色 + 布局 + 背景图）一键存为我的个性化主题 -->
    <view v-if="saveThemeModalVisible" class="ov-sheet-mask" @tap.stop="saveThemeModalVisible = false" @touchmove.stop.prevent>
      <view class="ov-sheet save-theme-sheet" @tap.stop>
        <view class="ov-sheet-head">
          <view>
            <text class="ov-sheet-title">存为我的个性化主题</text>
            <text class="ov-sheet-sub">
              {{
                entitlements.unlimited
                  ? `专属免限 · 已保存 ${savedCustomThemes.length} / ${entitlements.maxSlots} 套`
                  : `已保存 ${savedCustomThemes.length} / ${entitlements.maxSlots} 套（邀新好友可加 1 套我的主题位置）`
              }}
            </text>
          </view>
          <view class="ov-sheet-close" @tap="saveThemeModalVisible = false">
            <AppIcon name="x" :color="effectiveTheme.textMuted" :size="26" />
          </view>
        </view>

        <view class="save-theme-preview">
          <view class="stp-swatch" :style="{ background: effectiveTheme.bg }">
            <view class="stp-dot" :style="{ background: effectiveTheme.accentSolid }"></view>
          </view>
          <view class="stp-info">
            <text class="stp-title">{{ effectiveTheme.name }}</text>
            <text class="stp-meta">
              {{ layout.cards.length }} 张卡片 · {{ layoutBgImageCount > 0 ? `${layoutBgImageCount} 张背景图` : '无背景贴图' }} ·
              {{ effectiveTheme.isDark ? '暗夜玻璃' : '浅色意境' }}
            </text>
          </view>
        </view>

        <view v-if="saveTargetSavedTheme" class="stp-mode-seg">
          <view class="stp-mode-opt" :class="{ active: saveThemeMode === 'update' }" @tap="switchSaveThemeMode('update')">
            <text>更新「{{ saveTargetSavedTheme.name }}」</text>
          </view>
          <view class="stp-mode-opt" :class="{ active: saveThemeMode === 'create' }" @tap="switchSaveThemeMode('create')">
            <text>另存为新主题</text>
          </view>
        </view>

        <view class="stp-field">
          <text class="stp-label">主题名称</text>
          <input v-model="saveThemeName" class="stp-input" maxlength="16" placeholder="例如：蜜桃小窝、极夜绿洲（留空自动命名）" />
        </view>

        <view class="stp-pack-row" @tap="saveThemeIncludeLayout = !saveThemeIncludeLayout">
          <view class="stp-pack-copy">
            <text class="stp-pack-title">同时打包首页布局与背景图</text>
            <text class="stp-pack-sub">{{
              saveThemeIncludeLayout ? '切回这套主题时，自动还原当前卡片排布、贴图与配色' : '仅保存当前全局配色，切换时不改动首页布局'
            }}</text>
          </view>
          <view class="stp-pack-pill" :class="{ active: saveThemeIncludeLayout }">
            <text>{{ saveThemeIncludeLayout ? '已打包' : '仅配色' }}</text>
          </view>
        </view>

        <view v-if="isSaveThemeQuotaFull" class="stp-quota-warn">
          <text>
            {{
              canCreateSharedBook && !entitlements.unlimited && entitlements.maxSlots < entitlements.capSlots
                ? `我的主题位置已满（${savedCustomThemes.length}/${entitlements.maxSlots}），邀请 1 位新好友即可免费加 1 套我的主题位置并获赠 1 张装扮券，或删除旧主题后再新建。`
                : `已达 ${entitlements.maxSlots} 套保存上限，请前往「我的 → 外观主题 → 我的主题」删除旧主题后再新建，或切换上方更新已有主题。`
            }}
          </text>
          <button
            v-if="canCreateSharedBook && !entitlements.unlimited && entitlements.maxSlots < entitlements.capSlots"
            class="stp-expand-btn"
            open-type="share"
            data-share-scene="theme"
          >
            送好友装扮券 · 加 1 套我的主题位置
          </button>
        </view>

        <view class="stp-footer">
          <button class="stp-btn secondary" @tap="saveThemeModalVisible = false">取消</button>
          <button class="stp-btn primary" :loading="savingThemePack" :disabled="savingThemePack || isSaveThemeQuotaFull" @tap="handleSubmitSaveThemePack">
            {{
              isSaveThemeQuotaFull
                ? `位置已满 (${savedCustomThemes.length}/${entitlements.maxSlots})`
                : saveThemeMode === 'update' && saveTargetSavedTheme
                  ? '更新并应用主题'
                  : '存入我的个性主题'
            }}
          </button>
        </view>
      </view>
    </view>

    <!-- 弹窗 6：首页装扮栏点击未解锁精品主题时的实景小窗预览与解锁/送同款引导 -->
    <view v-if="pendingUnlockPack" class="ov-sheet-mask">
      <view class="ov-sheet-backdrop" @tap.stop="pendingUnlockPack = null" @touchmove.stop.prevent></view>
      <view class="ov-sheet ov-unlock-sheet" @tap.stop>
        <ThemeHomePreview :pack-key="pendingUnlockPack.key" :category-label="pendingUnlockPack.category" lock-badge="🔒 1张券永久解锁" :height="500" />
        <text class="ov-unlock-title">{{ pendingUnlockPack.name }}</text>
        <text class="ov-unlock-sub">{{ pendingUnlockPack.tagline }} · 含整套首页卡片布局与贴图</text>
        <view class="ov-unlock-actions">
          <button
            v-if="entitlements.tickets > 0"
            class="stp-btn primary ov-full-btn"
            :loading="unlockingPack"
            :disabled="unlockingPack"
            @tap="confirmUnlockDockPack"
          >
            使用 1 张兑换券永久解锁并换上（余 {{ entitlements.tickets }} 张）
          </button>
          <button
            v-if="canCreateSharedBook"
            class="stp-btn ov-full-btn"
            :class="entitlements.tickets > 0 ? 'secondary' : 'primary'"
            open-type="share"
            :data-pack-key="pendingUnlockPack.key"
          >
            送好友同款装扮 · 双方各得 1 张券
          </button>
          <view class="ov-unlock-cancel" @tap="pendingUnlockPack = null">
            <text>先看看别的</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 弹窗 7：新用户通过好友邀请进入时弹出的「好友送你同款装扮」实景预览欢迎礼卡 -->
    <view v-if="referralWelcomeModal && canCreateSharedBook" class="ov-sheet-mask">
      <view class="ov-sheet-backdrop" @tap.stop="referralWelcomeModal = null" @touchmove.stop.prevent></view>
      <view class="ov-sheet ov-unlock-sheet" @tap.stop>
        <ThemeHomePreview
          v-if="welcomeSharedPack"
          :pack-key="welcomeSharedPack.key"
          category-label="🎁 好友赠礼"
          lock-badge="免费领 1 张装扮券"
          :height="480"
        />
        <text class="ov-unlock-title">
          {{ referralWelcomeModal.inviterName || '好友' }} 送你 {{ referralWelcomeModal.ticketsGranted || 1 }} 张精品装扮券 🎁
        </text>
        <text class="ov-unlock-sub">
          {{
            welcomeSharedPack
              ? `可立即免费领取并换上 TA 分享的「${welcomeSharedPack.name}」同款首页，也可以去外观主题页任选喜欢的一套！`
              : '已自动存入你的账号，可随时去「我的 → 外观主题」任选一套精品装扮永久解锁！'
          }}
        </text>
        <view class="ov-unlock-actions">
          <button v-if="welcomeSharedPack" class="stp-btn primary ov-full-btn" :loading="unlockingPack" :disabled="unlockingPack" @tap="claimWelcomeSharedPack">
            免费领取并换上「{{ welcomeSharedPack.name }}」✨
          </button>
          <button v-else class="stp-btn primary ov-full-btn" @tap="goPickThemeFromWelcome">去挑一套喜欢的精品装扮 ✨</button>
          <view class="ov-unlock-cancel" @tap="referralWelcomeModal = null">
            <text>稍后再换</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 今日无消费打卡 · 主题人物鼓励弹窗 -->
    <NoSpendCheckinModal
      :visible="noSpendModal.visible"
      :date="noSpendModal.date"
      :is-makeup="false"
      :newly-created="noSpendModal.newlyCreated"
      :streak-days="noSpendModal.streakDays"
      :ledger-days-count="noSpendModal.ledgerDaysCount"
      :month-no-spend-days="noSpendModal.monthNoSpendDays"
      :reason-tag="noSpendModal.reasonTag"
      :undo-loading="noSpendModal.undoLoading"
      @close="noSpendModal.visible = false"
      @select-reason="handleHomeNoSpendReason"
      @undo="handleHomeNoSpendUndo"
    />
  </view>
</template>

<!-- #ifdef MP-WEIXIN -->
<script module="cardCarousel" lang="wxs" src="./cardCarousel.wxs"></script>
<!-- #endif -->

<script setup>
import { computed, getCurrentInstance, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { onHide, onShareAppMessage, onShareTimeline, onShow } from '@dcloudio/uni-app'
import api from '@/api/costSharingApi.js'
import AppIcon from '@/components/AppIcon/AppIcon.vue'
import CategoryIcon from '@/components/CategoryIcon/CategoryIcon.vue'
import BookAvatar from '@/components/BookAvatar/BookAvatar.vue'
import ColorPickerSheet from '@/components/ColorPickerSheet/ColorPickerSheet.vue'
import ThemeHomePreview from '@/components/ThemeHomePreview/ThemeHomePreview.vue'
import WishDepositSheet from '@/components/WishDepositSheet/WishDepositSheet.vue'
import WishFulfillSheet from '@/components/WishFulfillSheet/WishFulfillSheet.vue'
import NoSpendCheckinModal from '@/components/NoSpendCheckinModal/index.vue'
import HomeAddCardSheet from './components/HomeAddCardSheet.vue'
import HomeBudgetModal from './components/HomeBudgetModal.vue'
import HomeCardEditorSheet from './components/HomeCardEditorSheet.vue'
import HomeDressDock from './components/HomeDressDock.vue'
import HomeQuickAiSheet from './components/HomeQuickAiSheet.vue'
import HomeQuickPadSheet from './components/HomeQuickPadSheet.vue'
import HomeCategoryDrilldownSheet from './components/HomeCategoryDrilldownSheet.vue'
import LedgerAiDraftSheet from '../ledger/components/LedgerAiDraftSheet.vue'
import LedgerAiUpdateSheet from '../ledger/components/LedgerAiUpdateSheet.vue'
import LedgerBookSheet from '../ledger/components/LedgerBookSheet.vue'
import LedgerCustomCategorySheet from '../ledger/components/LedgerCustomCategorySheet.vue'
import LedgerManualSheet from '../ledger/components/LedgerManualSheet.vue'
import LedgerTemplateSheet from '../ledger/components/LedgerTemplateSheet.vue'
import { getBudgetRingSvgUri, getCategoryVisual, getDressPaletteIconUri } from '@/utils/icons.js'
import { extractPaletteFromImagePath } from '@/utils/colorExtract.js'
import { navigationLayout } from '@/utils/navigation.js'
import { VOICE_MAX_SECONDS, createVoiceRecorder } from '@/utils/voiceRecorder.js'
import { trackEvent } from '@/utils/analytics.js'
import { useRealWeChatUser } from '@/utils/clientEnv.js'
import {
  DEFAULT_EXPENSE_CATEGORIES,
  DEFAULT_EXPENSE_GROUPS,
  DEFAULT_INCOME_CATEGORIES,
  DEFAULT_INCOME_GROUPS,
  DEFAULT_PAYMENT_METHODS,
  formatDateISO,
  formatMaskedMoney,
  isSummaryPrivacyHidden,
  resolveActiveLedgerBook,
  setActiveLedgerBookId,
  setSummaryPrivacyHidden
} from '@/utils/ledger.js'
import {
  CARD_TYPE_CATALOG,
  MAX_CARD_STICKERS,
  applyLayoutPreservingVisuals,
  applyStyleToAllCards,
  buildCardSlides,
  buildTemplateCards,
  collectLayoutImageUrls,
  computeCardImageStyles,
  computeCountdownDisplay,
  computeStickerItemStyle,
  computeTextBackdropStyle,
  convertCardType,
  createCardInstance,
  getFontScaleFactor,
  getSpanMeta,
  getStoredHomeLayout,
  nextSpanKey,
  normalizeHomeLayout,
  normalizeOverviewResponse,
  patchCardSlideStyle,
  pickNextStickerAnchor,
  reorderCards,
  resolveBudgetSlideMetrics,
  resolveEffectiveSlideCard,
  resolveOverviewMemberScope,
  setPendingLedgerAction,
  setStoredHomeLayout,
  shouldBleedPillFabImage
} from '@/utils/homeLayout.js'
import {
  buildOfficialThemeBundle,
  getOfficialThemePackByKey,
  isOfficialThemeKey,
  resolveQuickMenuIcons,
  syncOfficialThemeCatalog,
  useOfficialThemeCatalog
} from '@/utils/officialThemes.js'
import { buildInviteSharePath, consumeNewInviteArrivalDelta, consumeReferralWelcome, useThemeEntitlements } from '@/utils/referral.js'
import { buildOptimizedImageUrl, getHomeCardImageSlot, isGifImageUrl } from '@/utils/imageOptimize.js'
import {
  MAX_SAVED_CUSTOM_THEMES,
  buildCustomThemeDefinition,
  buildThemeCssVars,
  extractCoverImageFromHomeLayout,
  hydrateThemeFromAccount,
  isDarkColor,
  isImageReferencedBySavedThemes,
  useAppTheme
} from '@/utils/theme.js'
import { getActiveCategorySkin, hydrateCategorySkinFromAccount, serializeCategorySkin } from '@/utils/categorySkin.js'
import { chooseCardBackground, deleteFromCloud, resolveCloudImageUrl, resolveCloudImageUrlsBatch, uploadImageWithCompress } from '@/utils/uploadImage.js'

const instance = getCurrentInstance()
const { canCreateSharedBook, refreshClientEnv } = useRealWeChatUser()
const statusBarHeight = ref(20)
const navHeight = ref(44)
const rightInset = ref(104)
let isDevtoolsPlatform = false

const detectDevtoolsPlatform = () => {
  try {
    const dev = typeof uni.getDeviceInfo === 'function' ? uni.getDeviceInfo() : uni.getSystemInfoSync?.()
    isDevtoolsPlatform = String(dev?.platform || '').toLowerCase() === 'devtools'
  } catch (_) {}
}
detectDevtoolsPlatform()

/**
 * 微信开发者工具模拟器调用 vibrateShort 会晃动整个模拟器窗体造成“页面抖动”错觉；
 * 仅在真机触发轻触感反馈，模拟器静默跳过。
 */
const triggerHaptic = (type = 'light') => {
  if (isDevtoolsPlatform) return
  try {
    uni.vibrateShort({ type })
  } catch (_) {}
}

const initTopInset = () => {
  const apply = (info) => {
    let capsule
    try {
      capsule = uni.getMenuButtonBoundingClientRect?.() || (typeof wx !== 'undefined' ? wx.getMenuButtonBoundingClientRect?.() : undefined)
    } catch (_) {}
    const nav = navigationLayout(info, capsule, typeof wx !== 'undefined')
    statusBarHeight.value = nav.statusBarHeight
    navHeight.value = nav.navHeight
    rightInset.value = nav.rightInset
  }
  if (typeof uni.getWindowInfo === 'function') {
    try {
      apply(uni.getWindowInfo())
      return
    } catch (_) {}
  }
  uni.getSystemInfo({
    success: apply,
    fail: () => apply({ statusBarHeight: 20, windowWidth: 375 })
  })
}

initTopInset()
onMounted(() => {
  initTopInset()
})
const {
  theme,
  themeKey,
  isDarkTheme,
  themeClass,
  themeStyle,
  customTheme,
  savedCustomThemes,
  activeSavedThemeId,
  saveCustomTheme,
  syncSavedCustomThemes,
  upsertSavedCustomTheme,
  syncChrome
} = useAppTheme()
const previewCustomTheme = ref(null)
const colorPickerInitialCustom = computed(() => {
  if (themeKey.value === 'custom') {
    return customTheme.value
  }
  return {
    bgColor: theme.value?.navBg || theme.value?.swatches?.[0] || '#FFEAF2',
    bgMode: 'soft-gradient',
    accentColor: theme.value?.accentSolid || '#FF4D8D',
    bgImage: '',
    bgMask: 15
  }
})
const effectiveTheme = computed(() => (previewCustomTheme.value ? buildCustomThemeDefinition(previewCustomTheme.value) : theme.value))
const effectiveThemeStyle = computed(() => (previewCustomTheme.value ? buildThemeCssVars(effectiveTheme.value) : themeStyle.value))
const effectiveThemeClass = computed(() => (effectiveTheme.value?.isDark ? 'theme-dark' : 'theme-light'))
const dressPaletteIconUri = computed(() => getDressPaletteIconUri(effectiveTheme.value?.accentSolid || '#FF5C93'))
const selectedCardUid = ref('')
const selectedCard = computed(() => layout.value.cards.find((c) => c.uid === selectedCardUid.value) || null)
const selectedCardSlides = computed(() => (selectedCard.value ? cardSlides(selectedCard.value) : []))
const selectedCardSlideIndex = computed(() => (selectedCard.value ? cardSlideIndex(selectedCard.value) : 0))
const selectedCardEffective = computed(() => (selectedCard.value ? effCard(selectedCard.value) : null))
const activeSuiteKey = ref('')
const activeOfficialThemeKey = computed(() => (themeKey.value === 'custom' && isOfficialThemeKey(activeSavedThemeId.value) ? activeSavedThemeId.value : ''))
const extractedPalette = ref(null)
const undoStack = ref([])
const editingThemeContext = ref(null)
const saveThemeModalVisible = ref(false)
const saveThemeMode = ref('create') // "create" | "update"
const saveThemeName = ref('')
const saveThemeIncludeLayout = ref(true)
const savingThemePack = ref(false)

const layoutBgImageCount = computed(() => collectLayoutImageUrls(layout.value).length)

const resolvedFabImage = computed(() => {
  const raw = String(layout.value?.fabImage || '').trim()
  if (!raw) return ''
  const url = raw.startsWith('cloud://') ? cardImageUrlMap.value[raw] || '' : raw
  if (!url) return ''
  if (layout.value?.fabStyle === 'pill') {
    return buildOptimizedImageUrl(url, { width: 680, height: 680, mode: 'lfit', quality: 82 })
  }
  const slot = layout.value?.fabImageFit === 'sticker' ? 'home-sticker' : 'avatar'
  return buildOptimizedImageUrl(url, { slot })
})

const isPillStickerBleed = computed(
  () => layout.value?.fabStyle === 'pill' && shouldBleedPillFabImage(layout.value?.fabImage || resolvedFabImage.value, layout.value?.fabImageFit)
)

const quickMenuIcons = computed(() =>
  resolveQuickMenuIcons(effectiveTheme.value?.savedId || activeSavedThemeId.value || customTheme.value?.activeSavedId, layout.value?.fabImage || '')
)

const saveTargetSavedTheme = computed(() => {
  if (editingThemeContext.value?.id) {
    return (
      savedCustomThemes.value.find((t) => t.savedId === editingThemeContext.value.id) || {
        savedId: editingThemeContext.value.id,
        name: editingThemeContext.value.name || '我的主题'
      }
    )
  }
  if (themeKey.value === 'custom' && activeSavedThemeId.value) {
    return savedCustomThemes.value.find((t) => t.savedId === activeSavedThemeId.value) || null
  }
  return null
})

const { previews: officialThemePreviews } = useOfficialThemeCatalog()
const { entitlements, checkPackUnlocked, syncThemeEntitlements, hydrateThemeEntitlements } = useThemeEntitlements()

const pendingUnlockPack = ref(null)
const unlockingPack = ref(false)
const referralWelcomeModal = ref(null)

const welcomeSharedPack = computed(() => {
  const pk = referralWelcomeModal.value?.packKey
  if (!pk) return null
  return officialThemePreviews.value.find((p) => p.key === pk) || null
})

const isSaveThemeQuotaFull = computed(() => {
  const isUpdate = saveThemeMode.value === 'update' && Boolean(saveTargetSavedTheme.value?.savedId)
  const limit = entitlements.value.maxSlots || MAX_SAVED_CUSTOM_THEMES
  return !isUpdate && savedCustomThemes.value.length >= limit
})

const quickPadVisible = ref(false)
const quickPadSubmitting = ref(false)
const quickPadMeta = ref({
  mode: 'category',
  title: '',
  subtitle: '',
  iconName: 'tag',
  iconColor: '#ff5c93',
  iconBg: '#fff0f6',
  isIncome: false,
  card: null,
  walletId: null
})

const wishDepositVisible = ref(false)
const wishDepositTarget = ref(null)
const walletDepositTarget = ref(null)

const closeDepositSheet = () => {
  wishDepositVisible.value = false
}

const noSpendModal = ref({
  visible: false,
  date: '',
  newlyCreated: true,
  streakDays: 0,
  ledgerDaysCount: 0,
  monthNoSpendDays: 1,
  reasonTag: '',
  undoLoading: false
})
const noSpendBusy = ref(false)

const currentUserTodayExpense = computed(() => {
  const ov = overview.value || {}
  if (ov.personal !== false) return Number(ov.dayExpense || 0)
  const me = (ov.memberBreakdowns || []).find((m) => m?.currentUser)
  return me ? Number(me.dayExpense || 0) : Number(ov.dayExpense || 0)
})

const showHomeNoSpendPill = computed(
  () => Boolean(overview.value?.todayNoSpendCheckedIn) || currentUserTodayExpense.value <= 0
)

const isStreakCountdownSlide = (card, slide = null) => {
  const mode = countdownInfo(card, slide).mode || card?.cfg?.mode || ''
  return mode === 'streak' || mode === 'ledger_days'
}

const handleHomeNoSpendTap = async () => {
  if (noSpendBusy.value) return
  const today = new Date()
  const todayStr = formatDateISO(today.getFullYear(), today.getMonth() + 1, today.getDate())
  if (overview.value?.todayNoSpendCheckedIn) {
    noSpendModal.value = {
      visible: true,
      date: todayStr,
      newlyCreated: false,
      streakDays: Number(overview.value.streakDays || overview.value.ledgerDaysCount || 1),
      ledgerDaysCount: Number(overview.value.ledgerDaysCount || 1),
      monthNoSpendDays: Math.max(1, Number(overview.value.monthNoSpendDays || 1)),
      reasonTag: overview.value.todayNoSpendReasonTag || '',
      undoLoading: false
    }
    return
  }
  noSpendBusy.value = true
  try {
    const bookId = activeBookId.value ?? overview.value?.bookId ?? null
    const res = await api.ledger.checkinNoSpend({ date: todayStr, bookId })
    triggerHaptic('medium')
    overview.value = {
      ...overview.value,
      ledgerDaysCount: Number(res?.ledgerDaysCount ?? overview.value.ledgerDaysCount ?? 0),
      streakDays: Number(res?.streakDays ?? overview.value.streakDays ?? 0),
      monthNoSpendDays: Number(res?.monthNoSpendDays ?? 1),
      todayNoSpendCheckedIn: true,
      todayNoSpendReasonTag: res?.reasonTag || ''
    }
    noSpendModal.value = {
      visible: true,
      date: res?.date || todayStr,
      newlyCreated: Boolean(res?.newlyCreated ?? true),
      streakDays: Number(res?.streakDays || res?.ledgerDaysCount || 1),
      ledgerDaysCount: Number(res?.ledgerDaysCount || 1),
      monthNoSpendDays: Math.max(1, Number(res?.monthNoSpendDays || 1)),
      reasonTag: res?.reasonTag || '',
      undoLoading: false
    }
  } catch (_) {
  } finally {
    noSpendBusy.value = false
  }
}

const handleHomeNoSpendReason = async ({ date, reasonTag }) => {
  try {
    const bookId = activeBookId.value ?? overview.value?.bookId ?? null
    const res = await api.ledger.checkinNoSpend({ date, reasonTag: reasonTag || '', bookId })
    noSpendModal.value.reasonTag = res?.reasonTag || ''
    overview.value = {
      ...overview.value,
      todayNoSpendReasonTag: res?.reasonTag || ''
    }
  } catch (_) {}
}

const handleHomeNoSpendUndo = async ({ date }) => {
  if (noSpendModal.value.undoLoading) return
  noSpendModal.value.undoLoading = true
  try {
    const bookId = activeBookId.value ?? overview.value?.bookId ?? null
    const res = await api.ledger.cancelNoSpendCheckin(date, bookId)
    overview.value = {
      ...overview.value,
      ledgerDaysCount: Number(res?.ledgerDaysCount ?? overview.value.ledgerDaysCount ?? 0),
      streakDays: Number(res?.streakDays ?? overview.value.streakDays ?? 0),
      monthNoSpendDays: Number(res?.monthNoSpendDays ?? 0),
      todayNoSpendCheckedIn: Boolean(res?.todayNoSpendCheckedIn),
      todayNoSpendReasonTag: ''
    }
    noSpendModal.value.visible = false
    uni.showToast({ title: '已撤销今日无消费标记', icon: 'none' })
  } catch (_) {
  } finally {
    noSpendModal.value.undoLoading = false
  }
}

const categoryDrilldownVisible = ref(false)
const categoryDrilldownMeta = ref({
  categoryKey: '',
  entryType: 'EXPENSE',
  period: 'month',
  title: '分类',
  iconName: 'tag',
  iconColor: '#ff5c93',
  iconBg: '#fff0f6',
  card: null
})

const books = ref([])
const activeBookId = ref(null)
const currentAccountId = ref(null)
const currentBook = computed(() => resolveActiveLedgerBook(books.value, activeBookId.value))
const isPersonalBook = computed(() => currentBook.value?.personal !== false)

const nowDate = new Date()
const currentYear = ref(nowDate.getFullYear())
const currentMonth = ref(nowDate.getMonth() + 1)
const privacyHidden = ref(isSummaryPrivacyHidden())

const layout = ref(getStoredHomeLayout())
const overview = ref({
  year: currentYear.value,
  month: currentMonth.value,
  monthExpense: 0,
  monthIncome: 0,
  monthBalance: 0,
  monthEntryCount: 0,
  monthAvgDailyExpense: 0,
  yearExpense: 0,
  yearIncome: 0,
  weekExpense: 0,
  weekIncome: 0,
  dayExpense: 0,
  dayIncome: 0,
  ledgerEntryCount: 0,
  ledgerDaysCount: 0,
  streakDays: 0,
  todayNoSpendCheckedIn: false,
  todayNoSpendReasonTag: '',
  monthNoSpendDays: 0,
  walletTotalBalance: 0,
  budget: null,
  bookBudgets: [],
  categories: [],
  wallets: [],
  wishes: [],
  calculators: [],
  recentEntries: [],
  quickTemplates: []
})

const editMode = ref(false)
const fabMenuOpen = ref(false)
const bookPickerVisible = ref(false)
const bookModalCreateMode = ref(false)
const bookSheetCalculators = ref([])
const quickBookInviteLink = ref(null)
const creatingQuickBookInvite = ref(false)
const newBookAvatarDraft = ref('')
const cardEditorVisible = ref(false)
const addSheetVisible = ref(false)
const budgetModalVisible = ref(false)
const budgetModalTargetBookId = ref(null)
const budgetModalBookFilter = ref('all')
const budgetModalSelectedSlides = ref([])
const budgetModalCardUid = ref('')
const budgetModalOpenedFromAll = ref(false)
const cardSlideIndexMap = ref({})
let cardJustSwipedAt = 0
const editingCardSlideIndex = ref(0)
const colorPickerVisible = ref(false)
const editingCard = ref(null)
const previewingCard = ref(null)
const displayCards = computed(() => {
  const list = layout.value.cards || []
  if (!previewingCard.value?.uid) return list
  return list.map((c) => (c.uid === previewingCard.value.uid ? previewingCard.value : c))
})
const budgetSaving = ref(false)
const themeSaving = ref(false)
const cardImageUrlMap = ref({})
const wishBgUrlMap = ref({})

const resolveWishCardImages = async (wishes = []) => {
  const rawList = Array.from(
    new Set((wishes || []).map((w) => String(w?.background || '').trim()).filter(Boolean))
  )
  if (!rawList.length) {
    wishBgUrlMap.value = {}
    return
  }
  const entries = await Promise.all(
    rawList.map(async (raw) => {
      try {
        const resolved = await resolveCloudImageUrl(raw, { slot: 'wallet-cover' })
        return [raw, resolved || raw]
      } catch (_) {
        return [raw, raw]
      }
    })
  )
  wishBgUrlMap.value = Object.fromEntries(entries)
}

const wishCardBgUrl = (card, slide = null) => {
  const eff = effCardForSlide(card, slide)
  const rawCardImg = String(eff?.bgImage || '').trim()
  const customCardImg = resolvedCardImage(eff)
  const isOfficialThemeFallback = /\/official-themes\//i.test(rawCardImg)
  const rawWishBg = String(slide?.background || '').trim()
  const resolvedWishBg = rawWishBg ? wishBgUrlMap.value[rawWishBg] || (rawWishBg.startsWith('http') ? rawWishBg : '') : ''
  // 1) 用户在首页装扮里手动换过非官方底图 -> 尊重手动底图；
  // 2) 心愿本身上传了专属封面图 -> 优先展示心愿自己的封面图（左清右遮点亮）；
  // 3) 心愿未设封面或处于空态 -> 自动回退到当前官方主题预配的同色系风景/插画底图。
  if (customCardImg && !isOfficialThemeFallback) return customCardImg
  if (resolvedWishBg) return resolvedWishBg
  return customCardImg || ''
}
let accountHydrated = false
let cloudSyncTimer = null

// 拖拽排序状态（带会话令牌与位移防误触，避免点按手柄或异步测量导致抖动/卡死）
const dragIndex = ref(-1)
const dragOverIndex = ref(-1)
const dragGhostX = ref(0)
const dragGhostY = ref(0)
const isDragHandleTouching = ref(false)
const isDragScrollLocked = computed(() => dragIndex.value !== -1 || isDragHandleTouching.value)
const ovScrollTop = ref(0)
const ovScrollAnimated = ref(true)
let lastScrollTopPx = 0
let lastScrollHeightPx = 0
let ovScrollViewportHeightPx = 720
let suppressAutoScrollUntil = 0
let cachedCardRects = []
let dragSessionToken = 0
let pendingHandleDrag = null
let pendingHandleTimer = null
let lastDragMoveAt = 0
let pendingDropTargetIdx = -1
let pendingDropTargetTimer = null
let dragPointerX = 0
let dragPointerY = 0
let dragAutoScrollStepPx = 0
let dragAutoScrollTimer = null
let cachedOvScrollNode = null
const DRAG_MOVE_THROTTLE_MS = 32
const DRAG_TARGET_DEBOUNCE_MS = 55
const DRAG_EDGE_SCROLL_INTERVAL_MS = 24

const resolveOvScrollNode = () => {
  if (cachedOvScrollNode) return
  try {
    const q = instance?.proxy ? uni.createSelectorQuery().in(instance.proxy) : uni.createSelectorQuery()
    q.select('#ov-main-scroll')
      .node()
      .exec((res) => {
        const node = res?.[0]?.node
        if (node && typeof node.scrollTo === 'function') {
          cachedOvScrollNode = node
        }
      })
  } catch (_) {}
}

const scrollOverviewToTopDirect = (nextTop) => {
  if (cachedOvScrollNode && typeof cachedOvScrollNode.scrollTo === 'function') {
    try {
      cachedOvScrollNode.scrollTo({ top: nextTop, animated: false })
      return
    } catch (_) {
      cachedOvScrollNode = null
    }
  }
  ovScrollTop.value = nextTop
}

const onOvScroll = (event) => {
  lastScrollTopPx = Math.max(0, Number(event?.detail?.scrollTop || 0))
  const sh = Number(event?.detail?.scrollHeight || 0)
  if (sh > 0) lastScrollHeightPx = sh
}

const dragCardName = computed(() => {
  const c = layout.value.cards[dragIndex.value]
  if (!c) return ''
  return CARD_TYPE_CATALOG.find((x) => x.type === c.type)?.name || '卡片'
})

const resolvedCardImage = (card) => {
  const raw = String(card?.bgImage || '').trim()
  if (!raw) return ''
  const isSticker = card?.bgFit === 'sticker' || String(card?.bgFit || '').startsWith('sticker')
  const slot = getHomeCardImageSlot(card?.span, isSticker)
  if (raw.startsWith('cloud://')) {
    const url = cardImageUrlMap.value[raw] || ''
    return url ? buildOptimizedImageUrl(url, { slot }) : ''
  }
  return buildOptimizedImageUrl(raw, { slot })
}

const resolvedStickerUrl = (raw) => {
  const url = String(raw || '').trim()
  if (!url) return ''
  const resolved = url.startsWith('cloud://') ? cardImageUrlMap.value[url] || '' : url
  if (!resolved) return ''
  return isGifImageUrl(resolved) ? resolved : buildOptimizedImageUrl(resolved, { slot: 'home-sticker' })
}

const resolvedCardStickers = (effCardObj, spanKey) => {
  const list = effCardObj?.stickers
  if (!Array.isArray(list) || !list.length) return []
  const span = spanKey || effCardObj?.span || 'span-6'
  const out = []
  for (let i = 0; i < list.length; i++) {
    const st = list[i]
    const src = resolvedStickerUrl(st?.url)
    if (!src) continue
    const meta = computeStickerItemStyle(st, span)
    out.push({
      id: st.id || `st_${i}`,
      src,
      isGif: isGifImageUrl(src),
      isCircle: meta.isCircle,
      style: meta.style
    })
  }
  return out
}

const hydrateCardImages = async () => {
  const allUrls = collectLayoutImageUrls(layout.value)
  const cloudIds = allUrls.filter((u) => u.startsWith('cloud://') && !cardImageUrlMap.value[u])
  if (!cloudIds.length) return
  const resolved = await resolveCloudImageUrlsBatch(cloudIds)
  const next = { ...cardImageUrlMap.value }
  for (const [id, url] of Object.entries(resolved)) {
    if (url && !url.startsWith('cloud://')) next[id] = url
  }
  cardImageUrlMap.value = next
}

const persistHomeLayout = (nextLayout) => {
  const normalized = setStoredHomeLayout(nextLayout)
  layout.value = normalized
  hydrateCardImages()
  if (cloudSyncTimer) clearTimeout(cloudSyncTimer)
  cloudSyncTimer = setTimeout(() => {
    api.auth.updateHomeLayout(JSON.stringify(normalized)).catch(() => {})
  }, 350)
}

const hydrateAccountPreferences = async () => {
  if (accountHydrated) return
  accountHydrated = true
  try {
    const profile = await api.auth.me()
    if (!profile) return
    if (profile.id != null) currentAccountId.value = profile.id
    hydrateThemeFromAccount(profile)
    hydrateCategorySkinFromAccount(profile)
    if (profile.homeLayoutJson) {
      const normalized = setStoredHomeLayout(profile.homeLayoutJson)
      layout.value = normalized
      hydrateCardImages()
    }
  } catch (_) {}
}

const overviewLoadError = ref('')
const overviewHasLoaded = ref(false)

const loadBooksAndOverview = async () => {
  try {
    const list = await api.ledger.books()
    const rawBooks = Array.isArray(list) ? list : []
    await Promise.all(
      rawBooks.map(async (item) => {
        if (!item?.background) return
        const storedBackground = item.background
        item.storedBackground = storedBackground
        item.background = await resolveCloudImageUrl(storedBackground, { slot: 'book-cover' })
      })
    )
    books.value = rawBooks
    const resolved = resolveActiveLedgerBook(books.value, activeBookId.value)
    if (resolved) {
      activeBookId.value = resolved.id
      setActiveLedgerBookId(resolved.id)
    }
  } catch (_) {}

  const today = new Date()
  todayISO.value = formatDateISO(today)
  currentYear.value = today.getFullYear()
  currentMonth.value = today.getMonth() + 1
  try {
    const params = { year: currentYear.value, month: currentMonth.value }
    if (activeBookId.value != null) params.bookId = activeBookId.value
    const wishParams = activeBookId.value != null ? { bookId: activeBookId.value } : {}
    const [ovRes, wishRes] = await Promise.allSettled([
      api.ledger.overview(params),
      api.ledger.walletWishes(wishParams),
      loadQuickLedgerCategories(true)
    ])
    const normalized = ovRes.status === 'fulfilled' ? normalizeOverviewResponse(ovRes.value) : null
    const allWishes =
      wishRes.status === 'fulfilled' && wishRes.value
        ? [...(wishRes.value.inProgressWishes || []), ...(wishRes.value.collectedWishes || [])]
        : (overview.value?.wishes || [])
    if (normalized) {
      overview.value = { ...normalized, wishes: allWishes }
      overviewHasLoaded.value = true
      overviewLoadError.value = ''
    } else if (wishRes.status === 'fulfilled') {
      overview.value = { ...overview.value, wishes: allWishes }
      if (!overviewHasLoaded.value) {
        overviewLoadError.value = '首页账本数据加载失败，请检查网络后重试'
      }
    } else if (!overviewHasLoaded.value) {
      overviewLoadError.value = '首页账本数据加载失败，请检查网络后重试'
    }
    resolveWishCardImages(allWishes)
  } catch (_) {
    if (!overviewHasLoaded.value) {
      overviewLoadError.value = '首页账本数据加载失败，请检查网络后重试'
    }
  }
}

onShow(async () => {
  refreshClientEnv()
  syncChrome(true)
  layout.value = getStoredHomeLayout()
  privacyHidden.value = isSummaryPrivacyHidden()
  hydrateCardImages()
  await Promise.all([
    hydrateAccountPreferences(),
    loadBooksAndOverview(),
    syncSavedCustomThemes(() => api.customThemes.listSilent()),
    syncOfficialThemeCatalog(() => api.officialThemes.catalog()),
    syncThemeEntitlements(() => api.themeEntitlements.getSilent(), { force: true })
  ])
  trackEvent('page_view', { page: 'overview', bookId: activeBookId.value })
  if (canCreateSharedBook.value) {
    const welcome = consumeReferralWelcome()
    if (welcome?.rewarded) {
      referralWelcomeModal.value = welcome
    } else {
      const newInvites = consumeNewInviteArrivalDelta(entitlements.value)
      if (newInvites > 0) {
        uni.showToast({
          title: entitlements.value.unlimited
            ? `🎉 ${newInvites} 位新好友已通过你的邀请加入并领券！`
            : `🎉 ${newInvites} 位新好友加入啦！+${newInvites} 张装扮券，多 ${newInvites} 套我的主题位置`,
          icon: 'none',
          duration: 2800
        })
      }
    }
  }
  try {
    const rawEditCtx = uni.getStorageSync('overview_pending_edit_theme_v1')
    if (rawEditCtx) {
      uni.removeStorageSync('overview_pending_edit_theme_v1')
      const parsed = typeof rawEditCtx === 'string' ? JSON.parse(rawEditCtx) : rawEditCtx
      if (parsed?.id) {
        editingThemeContext.value = { id: String(parsed.id), name: String(parsed.name || '我的主题') }
      }
    }
    if (uni.getStorageSync('overview_pending_dress_v1')) {
      uni.removeStorageSync('overview_pending_dress_v1')
      enterEditMode()
    }
  } catch (_) {}
})

// 样式辅助
const isNarrowSpan = (span) => span === 'span-3' || span === 'span-4'
const isHalfSpan = (span) => span === 'span-6' || span === 'span-6x2'
const isWideSpan = (span) => span === 'span-12' || span === 'span-12x2'
const isTallSpan = (span) => span === 'span-6x2' || span === 'span-12x2'

// 通用多页叠放滑块引擎（单页不滑动，>=2 页渲染水平轮播轨，由 WXS 渲染线程 60fps 跟手滑入滑出）
const cardSlidesMap = computed(() => {
  const map = {}
  const ov = overview.value
  for (const card of displayCards.value) {
    if (card?.uid) {
      map[card.uid] = buildCardSlides(card, ov)
    }
  }
  return map
})

const cardSlides = (card) => {
  if (!card) return []
  if (card.uid && cardSlidesMap.value[card.uid]) return cardSlidesMap.value[card.uid]
  return buildCardSlides(card, overview.value)
}

const cardSlideIndex = (card) => {
  const slides = cardSlides(card)
  if (!slides.length) return 0
  const raw = Number(cardSlideIndexMap.value[card?.uid] ?? 0)
  if (!Number.isFinite(raw) || raw < 0) return 0
  return Math.min(raw, slides.length - 1)
}

const setCardSlideIndex = (card, idx) => {
  const slides = cardSlides(card)
  if (!card?.uid || !slides.length) return
  const clamped = Math.max(0, Math.min(slides.length - 1, idx))
  if (cardSlideIndex(card) !== clamped) {
    cardSlideIndexMap.value = { ...cardSlideIndexMap.value, [card.uid]: clamped }
    triggerHaptic('light')
  }
}

const stepCardSlide = (card, delta) => {
  setCardSlideIndex(card, cardSlideIndex(card) + delta)
}

const activeCardSlide = (card) => {
  const slides = cardSlides(card)
  if (!slides.length) return null
  return slides[cardSlideIndex(card)] || slides[0]
}

const dressDockRef = ref(null)
const dockHeightPx = ref(160)
const liveCardOverride = ref(null) // { uid, slideKey, patch } — 60fps 轻量单卡实时预览，不重建整个 layout.cards
let livePatchThrottleTs = 0
let liveThemeThrottleTs = 0
let windowHeightPx = 720

const refreshWindowHeight = () => {
  try {
    const info = typeof uni.getWindowInfo === 'function' ? uni.getWindowInfo() : uni.getSystemInfoSync?.()
    if (info?.windowHeight > 0) windowHeightPx = Number(info.windowHeight)
  } catch (_) {}
}
refreshWindowHeight()

const scrollCardIntoViewAboveDock = (cardUid) => {
  if (!editMode.value || !cardUid) return
  if (Date.now() < suppressAutoScrollUntil) return
  refreshWindowHeight()
  nextTick(() => {
    setTimeout(() => {
      if (Date.now() < suppressAutoScrollUntil) return
      try {
        const q = instance?.proxy ? uni.createSelectorQuery().in(instance.proxy) : uni.createSelectorQuery()
        q.select(`#ov-card-${cardUid}`).boundingClientRect()
        q.select('#ov-main-scroll').scrollOffset()
        q.exec((res) => {
          const rect = res?.[0]
          const scrollMeta = res?.[1]
          if (!rect) return
          const curScrollTop = Number.isFinite(Number(scrollMeta?.scrollTop)) ? Number(scrollMeta.scrollTop) : lastScrollTopPx
          const topSafe = statusBarHeight.value + navHeight.value + 54
          const bottomSafe = windowHeightPx - Math.max(120, dockHeightPx.value) - 18
          // 仅当卡片被底部装扮抽屉遮挡或顶出导航栏时才平滑滚入上半屏黄金预览区
          if (rect.bottom > bottomSafe || rect.top < topSafe) {
            const availH = Math.max(140, bottomSafe - topSafe)
            const desiredTop = rect.height < availH ? topSafe + Math.round((availH - rect.height) * 0.42) : topSafe + 8
            const targetScrollTop = Math.max(0, Math.round(curScrollTop + rect.top - desiredTop))
            ovScrollAnimated.value = true
            ovScrollTop.value = curScrollTop
            nextTick(() => {
              ovScrollTop.value = targetScrollTop
            })
          }
        })
      } catch (_) {}
    }, 90)
  })
}

const onDressDockHeightChange = (h) => {
  const nextH = Number(h || 0)
  if (nextH > 0) {
    const prevH = dockHeightPx.value
    dockHeightPx.value = nextH
    // 仅当抽屉高度实际显著变高且不在撤销保护期时才滚入预览区，防止点击撤回/改内容时页面乱跳
    if (selectedCardUid.value && nextH > prevH + 14 && Date.now() >= suppressAutoScrollUntil) {
      scrollCardIntoViewAboveDock(selectedCardUid.value)
    }
  }
}

const clearLiveCardOverride = () => {
  liveCardOverride.value = null
}

const effCardForSlide = (card, sl) => {
  if (!card) return {}
  const slides = cardSlides(card)
  const base = slides.length <= 1 ? card : resolveEffectiveSlideCard(card, sl?.key) || card
  const ov = liveCardOverride.value
  if (ov && ov.uid === card.uid) {
    const matchSlide = slides.length <= 1 || !ov.slideKey || ov.slideKey === sl?.key
    if (matchSlide && ov.patch) return { ...base, ...ov.patch }
  }
  return base
}

const effCard = (card) => {
  if (!card) return {}
  const slides = cardSlides(card)
  const sl = slides.length <= 1 ? null : slides[cardSlideIndex(card)] || slides[0]
  return effCardForSlide(card, sl)
}

const hasPerSlideSurface = (card) => {
  const styles = card?.slideStyles
  if (!styles || typeof styles !== 'object') return false
  return Object.values(styles).some((st) => st && (st.bgColor || st.bgOpacity !== undefined))
}

const slideSurfaceStyle = (card, sl) => {
  if (!card || cardSlides(card).length <= 1 || !hasPerSlideSurface(card)) return {}
  const eff = effCardForSlide(card, sl)
  const style = cardSurfaceStyle(eff)
  if (!style.background) {
    style.background = effectiveTheme.value?.cardBg || 'rgba(255, 255, 255, 0.94)'
  }
  return style
}

const showBottomMiniDots = (card) => {
  if (!card) return false
  const slides = cardSlides(card)
  if (slides.length <= 1) return false
  // 预算卡始终在账本来源条内自带分页；整行宽卡的收支/近期账单也在顶栏自带分页
  if (card.type === 'budget') return false
  if ((card.type === 'summary' || card.type === 'recent') && isWideSpan(card.span)) return false
  return true
}

const onCarouselSlideCommit = (payload) => {
  const uid = payload?.uid
  const nextIdx = Number(payload?.nextIdx)
  if (payload?.moved) {
    cardJustSwipedAt = Date.now()
  }
  if (!uid || !Number.isFinite(nextIdx)) return
  const card = displayCards.value.find((c) => c.uid === uid)
  if (!card) return
  const slides = cardSlides(card)
  if (!slides.length) return
  const clamped = Math.max(0, Math.min(slides.length - 1, nextIdx))
  if (cardSlideIndex(card) !== clamped) {
    cardSlideIndexMap.value = { ...cardSlideIndexMap.value, [uid]: clamped }
    triggerHaptic('light')
  }
}

const hexToRgbaSafe = (hex, alpha) => {
  const clean = String(hex || '')
    .trim()
    .replace('#', '')
  if (!/^[0-9a-fA-F]{6}$/.test(clean)) return hex
  const r = parseInt(clean.slice(0, 2), 16)
  const g = parseInt(clean.slice(2, 4), 16)
  const b = parseInt(clean.slice(4, 6), 16)
  return `rgba(${r}, ${g}, ${b}, ${Number(alpha.toFixed(2))})`
}

const cardSurfaceStyle = (card) => {
  const style = {}
  const op = Math.max(20, Math.min(100, Number(card?.bgOpacity ?? 94))) / 100
  if (card?.bgColor) {
    style.background = op < 0.99 ? hexToRgbaSafe(card.bgColor, op) : card.bgColor
  } else if (op < 0.93) {
    style.background = effectiveTheme.value?.isDark ? `rgba(15, 23, 42, ${Number(op.toFixed(2))})` : `rgba(255, 255, 255, ${Number(op.toFixed(2))})`
  }
  return style
}

const cardImageMeta = (card) => computeCardImageStyles(card)

const cardTextStyle = (card) => {
  const style = {}
  if (card?.textColor) {
    style.color = card.textColor
  } else if (card?.textBgMode && card.textBgMode !== 'none' && card?.textBgColor) {
    style.color = isDarkColor(card.textBgColor) ? '#F8FAFC' : '#2F4860'
  } else if (card?.bgColor) {
    style.color = isDarkColor(card.bgColor) ? '#F8FAFC' : '#2F4860'
  }
  return style
}

const cardInnerStyle = (card) => {
  const style = { ...cardTextStyle(card) }
  if (card?.textAlign) {
    style.textAlign = card.textAlign
  }
  if (card?.type !== 'poster' && card?.type !== 'countdown') {
    const v = card?.textVAlign
    if (v === 'top') style.justifyContent = 'flex-start'
    else if (v === 'middle') style.justifyContent = 'center'
    else if (v === 'bottom') style.justifyContent = 'flex-end'
  }
  return style
}

const dataCardBackdropStyle = (card) => {
  if (!card?.textBgMode || card.textBgMode === 'none') return {}
  return computeTextBackdropStyle(card, effectiveTheme.value?.isDark)
}

const hasCountdownBackdrop = (card) => Boolean(card?.textBgMode && card.textBgMode !== 'none')

const countdownStageStyle = (card) => {
  const v = card?.textVAlign === '' ? 'spread' : card?.textVAlign || 'middle'
  const h = card?.textAlign || 'center'
  return {
    justifyContent: v === 'spread' ? 'space-between' : v === 'top' ? 'flex-start' : v === 'bottom' ? 'flex-end' : 'center',
    alignItems: h === 'left' ? 'flex-start' : h === 'right' ? 'flex-end' : 'center'
  }
}

const countdownBoxStyle = (card, span = '') => {
  const h = card?.textAlign || 'center'
  const tall = isTallSpan(span || card?.span)
  const style = {
    alignItems: h === 'left' ? 'flex-start' : h === 'right' ? 'flex-end' : 'center',
    textAlign: h
  }
  if (!hasCountdownBackdrop(card)) return style
  const rawOpacity = Number(card?.textBgOpacity ?? 78)
  const refinedOpacity = tall
    ? Math.max(0, Math.min(48, Math.round(rawOpacity * 0.56)))
    : card.textBgMode === 'pill'
      ? Math.max(0, Math.min(64, Math.round(rawOpacity * 0.78)))
      : Math.max(0, Math.min(100, rawOpacity))
  const base = computeTextBackdropStyle({ ...card, textBgOpacity: refinedOpacity }, effectiveTheme.value?.isDark)
  const isDarkBg = effectiveTheme.value?.isDark || /^#(?:0|1|2|3)/i.test(String(card?.textBgColor || '').trim())
  const ratio = Math.max(0, Math.min(1, refinedOpacity / 100))
  return {
    ...base,
    ...style,
    borderRadius: tall ? '22rpx' : card.textBgMode === 'pill' ? '26rpx' : '20rpx',
    padding: tall ? '18rpx 20rpx 16rpx' : card.textBgMode === 'pill' ? '12rpx 26rpx' : '14rpx 22rpx',
    border: ratio > 0.05 ? (isDarkBg ? `1rpx solid rgba(255, 255, 255, ${(ratio * 0.18).toFixed(2)})` : `1rpx solid rgba(255, 255, 255, ${(ratio * 0.46).toFixed(2)})`) : 'none',
    boxShadow: ratio > 0.08 ? (isDarkBg ? `0 6rpx 18rpx rgba(0, 0, 0, ${(ratio * 0.2).toFixed(2)})` : `0 4rpx 14rpx rgba(15, 23, 42, ${(ratio * 0.05).toFixed(2)})`) : 'none'
  }
}

const posterStageStyle = (card) => {
  const v = card?.textVAlign === '' ? 'spread' : card?.textVAlign || 'bottom'
  const h = card?.textAlign || 'left'
  return {
    justifyContent: v === 'spread' ? 'space-between' : v === 'top' ? 'flex-start' : v === 'middle' ? 'center' : 'flex-end',
    alignItems: h === 'left' ? 'flex-start' : h === 'right' ? 'flex-end' : 'center'
  }
}

const posterOverlayStyle = (card) => {
  const base = computeTextBackdropStyle(card, effectiveTheme.value?.isDark)
  const h = card?.textAlign || 'left'
  return {
    ...base,
    textAlign: h,
    alignItems: h === 'left' ? 'flex-start' : h === 'right' ? 'flex-end' : 'center'
  }
}

const posterCaptionStyle = (card) => {
  const factor = getFontScaleFactor(card?.fontScale || 'md')
  const size = Math.round(24 * factor)
  const style = { fontSize: `${size}rpx` }
  if (card?.textColor) {
    style.color = card.textColor
  } else if (card?.textBgMode === 'none') {
    style.color = card?.bgImage ? '#FFFFFF' : effectiveTheme.value?.textMain || '#2F4860'
    if (card?.bgImage) style.textShadow = '0 2rpx 10rpx rgba(15, 23, 42, 0.55)'
  } else if (card?.textBgColor) {
    style.color = isDarkColor(card.textBgColor) ? '#FFFFFF' : '#2F4860'
  }
  return style
}

const posterSubStyle = (card) => {
  const factor = getFontScaleFactor(card?.fontScale || 'md')
  const size = Math.max(18, Math.round(19 * factor))
  const cap = posterCaptionStyle(card)
  return {
    fontSize: `${size}rpx`,
    color: cap.color || '#5a7c9a',
    textShadow: cap.textShadow || 'none'
  }
}

const cardMaskRgba = (card) => {
  const alpha = Math.max(0, Math.min(0.75, Number(card?.bgMask || 0) / 100))
  if (card?.bgColor && /^#[0-9a-fA-F]{6}$/.test(card.bgColor)) {
    const r = parseInt(card.bgColor.slice(1, 3), 16)
    const g = parseInt(card.bgColor.slice(3, 5), 16)
    const b = parseInt(card.bgColor.slice(5, 7), 16)
    return `rgba(${r}, ${g}, ${b}, ${alpha})`
  }
  const dark = card?.bgColor ? isDarkColor(card.bgColor) : isDarkTheme.value
  return dark ? `rgba(15, 23, 42, ${alpha})` : `rgba(255, 255, 255, ${alpha})`
}

// ① Summary 卡片计算（支持多账本 / 多周期滑动）
const SUMMARY_LABEL_MAP = {
  expense: '支出',
  income: '收入',
  balance: '结余',
  count: '账单数',
  daily: '日均',
  days: '打卡'
}

const activeSummarySlide = (card) =>
  activeCardSlide(card) || {
    key: 'current',
    kickerPrefix: `${currentMonth.value}月`,
    expense: Number(overview.value?.monthExpense || 0),
    income: Number(overview.value?.monthIncome || 0),
    balance: Number(overview.value?.monthBalance || 0),
    count: Number(overview.value?.monthEntryCount || 0),
    avgDaily: Number(overview.value?.monthAvgDailyExpense || 0)
  }

const summaryLeadKey = (card) => {
  const fields = Array.isArray(card?.cfg?.fields) && card.cfg.fields.length ? card.cfg.fields : ['expense']
  return fields.includes('expense') ? 'expense' : fields[0]
}

const summaryLeadLabel = (card) => SUMMARY_LABEL_MAP[summaryLeadKey(card)] || '支出'

const summaryCardKicker = (card, slide = null) => {
  const sl = slide || activeSummarySlide(card)
  if (cardSlides(card).length > 1) {
    return `${sl.kickerPrefix} · ${summaryLeadLabel(card)}`
  }
  return card.cfg?.customTitle || `${sl.kickerPrefix} · ${summaryLeadLabel(card)}`
}

const formatSummaryMetricValue = (card, key, slide = null) => {
  const sl = slide || activeSummarySlide(card)
  const ov = overview.value || {}
  if (key === 'expense') return formatMaskedMoney(sl.expense, privacyHidden.value, '')
  if (key === 'income') return formatMaskedMoney(sl.income, privacyHidden.value, '')
  if (key === 'balance') return formatMaskedMoney(sl.balance, privacyHidden.value, '')
  if (key === 'count') return `${Number(sl.count || 0)} 笔`
  if (key === 'daily') {
    const backendAvg = Number(sl.avgDaily || 0)
    const day = Math.max(1, new Date().getDate())
    const avg = backendAvg > 0 ? backendAvg : Number(sl.expense || 0) / day
    return formatMaskedMoney(avg, privacyHidden.value, '')
  }
  if (key === 'days') return `${Number(ov.ledgerDaysCount || 0)} 天`
  return '0.00'
}

const summaryLeadValue = (card, slide = null) => formatSummaryMetricValue(card, summaryLeadKey(card), slide)

const summaryExtraMetrics = (card, slide = null) => {
  const lead = summaryLeadKey(card)
  const fields = Array.isArray(card?.cfg?.fields) ? card.cfg.fields : ['expense', 'income', 'balance', 'count']
  const limit = isNarrowSpan(card.span) || card.span === 'span-6' ? 1 : 3
  return fields
    .filter((k) => k !== lead)
    .slice(0, limit)
    .map((k) => ({
      key: k,
      label: SUMMARY_LABEL_MAP[k] || k,
      value: formatSummaryMetricValue(card, k, slide)
    }))
}

// ② Budget 卡片计算（使用通用多页滑块引擎）
const activeBudgetSlide = (card) => activeCardSlide(card)

const effectiveBudgetScope = (card, slide = null) => {
  const sl = slide || activeBudgetSlide(card)
  if (!sl?.canToggleScope) return 'book'
  return card?.cfg?.scope === 'mine' ? 'mine' : 'book'
}

const budgetInfo = (card, slide = null) => {
  const sl = slide || activeBudgetSlide(card)
  return resolveBudgetSlideMetrics(sl, card?.cfg?.scope === 'mine' ? 'mine' : 'book')
}

const budgetEmptyTitle = (card, slide = null) => {
  const sl = slide || activeBudgetSlide(card)
  if (sl?.kind === 'empty_shared') return '暂未加入任何共享账本'
  if (sl?.kind === 'all' || sl?.kind === 'all_shared') {
    return effectiveBudgetScope(card, sl) === 'mine' ? '尚未为各账本设置我的月度预算' : '尚未为各账本设置月度预算'
  }
  return effectiveBudgetScope(card, sl) === 'mine' ? `尚未设置「${sl?.bookName || '本账本'}」我的预算` : `尚未设置「${sl?.bookName || '本账本'}」本月预算`
}

const budgetAccentColorHex = (card, slide = null) => {
  const eff = effCardForSlide(card, slide)
  const themeDark = Boolean(effectiveTheme.value?.isDark)
  const cardDark = eff?.textColor
    ? !isDarkColor(eff.textColor)
    : eff?.bgColor
      ? isDarkColor(eff.bgColor)
      : themeDark
  if (eff?.textColor && cardDark !== themeDark) {
    return eff.textColor
  }
  return effectiveTheme.value?.badgeText || effectiveTheme.value?.accentSolid || eff?.textColor || effectiveTheme.value?.textMain || '#2F4860'
}

const budgetStatusColorHex = (card, slide = null) => {
  const st = budgetInfo(card, slide).status
  const dark = Boolean(effectiveTheme.value?.isDark)
  if (st === 'EXCEEDED') return dark ? '#fb7185' : '#dc2626'
  return budgetAccentColorHex(card, slide)
}

const budgetRemainingColorHex = (card, slide = null) => {
  const exceeded = budgetInfo(card, slide).exceeded
  const dark = Boolean(effectiveTheme.value?.isDark)
  if (exceeded) return dark ? '#fb7185' : '#dc2626'
  return budgetAccentColorHex(card, slide)
}

const budgetRingStatusLabel = (card, slide = null) => {
  const st = budgetInfo(card, slide).status
  if (st === 'EXCEEDED') return '已超支'
  if (st === 'WARNING') return '偏高'
  return '已用'
}

const budgetRingSvgUri = (card, slide = null) => {
  const info = budgetInfo(card, slide)
  const eff = effCardForSlide(card, slide)
  const t = effectiveTheme.value || theme.value
  return getBudgetRingSvgUri({
    percent: info.usedPercent,
    status: info.status,
    accentSolid: t?.accentSolid || '#ff5c93',
    accentGradient: t?.accent || '',
    isDark: Boolean(t?.isDark),
    hasBgImage: Boolean(eff?.bgImage)
  })
}

const toggleBudgetCardScope = (card, scope) => {
  const nextCards = layout.value.cards.map((c) => (c.uid === card.uid ? { ...c, cfg: { ...(c.cfg || {}), scope } } : c))
  persistHomeLayout({ ...layout.value, cards: nextCards })
}

const cardMemberTag = (card) => {
  const scope = resolveOverviewMemberScope(overview.value, card?.cfg?.memberId)
  return scope.scoped ? scope.shortName : ''
}

// ③ Period 卡片计算（支持年/月/周/日自由组合 + 共享账本按单成员查看，1项静态、多项左右滑动）
const periodLabel = (card, slide = null) => {
  const sl = slide || activeCardSlide(card)
  const memberSuffix = sl?.memberName ? ` · ${sl.memberName}` : ''
  if (cardSlides(card).length > 1) return `${sl?.label || '本月'}${memberSuffix}`
  if (card.cfg?.customTitle) return card.cfg.customTitle
  return `${sl?.label || '本年'}${memberSuffix}`
}

const periodData = (card, slide = null) => {
  const sl = slide || activeCardSlide(card)
  return { income: Number(sl?.income || 0), expense: Number(sl?.expense || 0) }
}

const periodDisplayMode = (card, slide = null) => {
  const raw = slide?.displayMode || card?.cfg?.displayMode
  return raw === 'expense' || raw === 'income' ? raw : 'both'
}

// ④ Category 卡片计算（支持轻点标签原地切 日/周/月/年/总 + 共享账本按单成员查看）
const cycleCategoryPeriod = (card) => {
  if (editMode.value || !card?.uid) return
  const order = ['day', 'week', 'month', 'year', 'total']
  const rawCur = card?.cfg?.period || 'month'
  const cur = rawCur === 'all' ? 'total' : rawCur
  const next = order[(order.indexOf(cur) + 1) % order.length]
  const nextCards = layout.value.cards.map((c) => (c.uid === card.uid ? { ...c, cfg: { ...(c.cfg || {}), period: next } } : c))
  persistHomeLayout({ ...layout.value, cards: nextCards })
  triggerHaptic('light')
}

const findCategoryStat = (card) => {
  const key = card?.cfg?.categoryKey
  const wantType = card?.cfg?.entryType === 'INCOME' ? 'INCOME' : 'EXPENSE'
  const memberScope = resolveOverviewMemberScope(overview.value, card?.cfg?.memberId)
  const list = memberScope.source?.categories || overview.value?.categories || []
  return list.find((c) => c.categoryKey === key && c.type === wantType) || list.find((c) => c.categoryKey === key) || null
}

const shortCategoryName = (card) => {
  const custom = String(card?.cfg?.customTitle || '').trim()
  if (custom) return custom.length > 6 ? custom.slice(0, 6) : custom
  const stat = findCategoryStat(card)
  const raw = String(card?.cfg?.categoryName || stat?.categoryName || '分类')
  return raw.length > 4 ? raw.slice(0, 4) : raw
}

const categoryPeriodTag = (card) => {
  const p = card?.cfg?.period || 'month'
  if (p === 'day') return '(日)'
  if (p === 'week') return '(周)'
  if (p === 'year') return '(年)'
  if (p === 'total' || p === 'all') return '(总)'
  return '(月)'
}

const categoryAmount = (card) => {
  const stat = findCategoryStat(card)
  if (!stat) return 0
  const p = card?.cfg?.period || 'month'
  if (p === 'day') return Number(stat.dayAmount || 0)
  if (p === 'week') return Number(stat.weekAmount || 0)
  if (p === 'year') return Number(stat.yearAmount || 0)
  if (p === 'total' || p === 'all') return Number(stat.totalAmount || 0)
  return Number(stat.monthAmount || 0)
}

const categoryVisual = (card) => {
  const stat = findCategoryStat(card)
  return getCategoryVisual(stat?.icon || card?.cfg?.categoryKey || 'tag')
}

// ⑤ Countdown 卡片（支持 1～5 条叠放滑动，支持周/月/年/春节循环）
const countdownInfo = (card, slide = null) => {
  const sl = slide || activeCardSlide(card)
  if (sl) {
    return {
      headline: sl.headline,
      sub: sl.sub,
      days: sl.days,
      mode: sl.mode,
      repeat: sl.repeat || 'none',
      targetDate: sl.targetDate,
      nextDate: sl.nextDate || '',
      cycleLabel: sl.cycleLabel || ''
    }
  }
  const base = computeCountdownDisplay(card?.cfg || {}, overview.value?.ledgerDaysCount || 0)
  return { ...base, mode: card?.cfg?.mode || 'streak', targetDate: card?.cfg?.targetDate || '' }
}

const countdownDisplayParts = (card, slide = null) => {
  const headline = String(countdownInfo(card, slide).headline || '').trim()
  const m = headline.match(/^(\d+)\s*(天)$/)
  if (m) {
    return { isNumericDays: true, num: m[1], unit: m[2] }
  }
  return { isNumericDays: false, num: '', unit: '' }
}

const countdownMilestoneHint = (card, slide = null) => {
  const info = countdownInfo(card, slide)
  const mode = info.mode || card?.cfg?.mode || 'streak'
  if (mode === 'streak' || mode === 'ledger_days') {
    const days = Math.max(0, Number(info.days || 0))
    if (days <= 0) return '今天开始记第一笔 ✨'
    const milestones = [7, 14, 21, 30, 50, 60, 100, 180, 365, 500, 1000]
    const next = milestones.find((m) => m > days)
    return next ? `距 ${next} 天目标还差 ${next - days} 天` : `已达成 ${days} 天超长坚持 ✨`
  }
  if (info.cycleLabel) {
    return info.nextDate ? `${info.cycleLabel} · ${info.nextDate}` : info.cycleLabel
  }
  if (info.targetDate) {
    return `目标日 · ${info.targetDate}`
  }
  return ''
}

// ⑥ Wallet 卡片（支持单荷包或多荷包滑动）
const walletCardInfo = (card, slide = null) => {
  const sl = slide || activeCardSlide(card)
  if (sl) {
    return {
      title: sl.title || '攒钱荷包',
      sub: sl.sub || '',
      balance: Number(sl.balance || 0),
      hasTarget: Boolean(sl.hasTarget),
      pct: Number(sl.pct || 0),
      walletId: sl.walletId ?? null
    }
  }
  return { title: '攒钱荷包', sub: '待创建', balance: 0, hasTarget: false, pct: 0, walletId: null }
}

const walletCardTitle = (card, slide = null) => {
  const info = walletCardInfo(card, slide)
  const raw = cardSlides(card).length > 1 ? info.title : card.cfg?.customTitle || info.title
  if (isNarrowSpan(card?.span) && raw === '攒钱荷包') {
    return '荷包'
  }
  return raw
}

const walletCardSub = (card, slide = null) => {
  const raw = String(walletCardInfo(card, slide).sub || '').trim()
  if (!raw) return ''
  if (isNarrowSpan(card?.span)) {
    const countMatch = raw.match(/^(\d+)个荷包$/)
    if (countMatch) return `${countMatch[1]}个`
    if (raw === '待创建') return '新建'
  }
  return raw
}

// ⑦ Calculator 分账计算器卡片
const activeCalculatorSlide = (card) =>
  activeCardSlide(card) || {
    key: 'calc:empty',
    empty: true,
    id: null,
    name: '分账计算器',
    avatar: '🧮',
    memberCount: 0,
    feeCount: 0,
    billCount: 0,
    unsettledCount: 0,
    latestBillPeriod: '',
    latestBillTotal: null,
    latestBillUnsettled: false
  }

const openCalculatorCard = (card) => {
  const sl = activeCalculatorSlide(card)
  if (!sl.empty && sl.id != null) {
    uni.navigateTo({ url: `/subpackages/manage/calculator/index?id=${sl.id}` })
    return
  }
  uni.switchTab({ url: '/pages/home/home' })
}

// ⑧ Recent 卡片（支持 全部 / 仅支出 / 仅本人 多视角滑动）
const activeRecentSlide = (card) => activeCardSlide(card) || { key: 'recent:all', filter: 'all', label: '全部收支' }

const filteredRecentEntries = (card, slide = null) => {
  const list = Array.isArray(overview.value?.recentEntries) ? overview.value.recentEntries : []
  const sl = slide || activeRecentSlide(card)
  const filter = sl?.filter || card?.cfg?.filter || 'all'
  const memberScope = resolveOverviewMemberScope(overview.value, card?.cfg?.memberId)
  const limit = Math.max(1, Math.min(5, Number(card?.cfg?.limit || 3)))
  return list
    .filter((e) => {
      if (memberScope.scoped && memberScope.accountId != null) {
        if (String(e.accountId) !== String(memberScope.accountId)) return false
      }
      if (filter === 'expense') return e.type === 'EXPENSE'
      if (filter === 'mine') {
        if (e.accountId != null && currentAccountId.value != null) {
          return String(e.accountId) === String(currentAccountId.value)
        }
        return e.canEdit !== false
      }
      return true
    })
    .slice(0, limit)
}

const formatEntrySubtitle = (entry) => {
  const note = String(entry?.note || '').trim()
  if (note) return ` · ${note}`
  const title = String(entry?.title || '').trim()
  if (title && title !== String(entry?.categoryName || '').trim()) return ` · ${title}`
  return ''
}

const entryVisual = (entry) => getCategoryVisual(entry?.categoryKey || 'tag')

const formatShortDate = (iso) => {
  if (!iso) return ''
  const parts = String(iso).split('-')
  if (parts.length === 3) return `${Number(parts[1])}/${Number(parts[2])}`
  return iso
}

// ⑨ Poster 卡片（支持 1～5 页变身手账相册）
const activePosterSlide = (card) =>
  activeCardSlide(card) || {
    key: 'poster:main',
    id: 'main',
    overlayMode: card?.cfg?.overlayMode || 'slogan',
    slogan: card?.cfg?.slogan || '好好生活，慢慢攒钱',
    subSlogan: card?.cfg?.subSlogan || ''
  }

const posterCaption = (card, slide = null) => {
  const sl = slide || activePosterSlide(card)
  const mode = sl.overlayMode || 'slogan'
  if (mode === 'date') {
    const d = new Date()
    const weeks = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
    return `${d.getMonth() + 1}月${d.getDate()}日 ${weeks[d.getDay()]}`
  }
  if (mode === 'streak') {
    return `已坚持记账 ${Number(overview.value?.ledgerDaysCount || 0)} 天`
  }
  return String(sl.slogan || '好好生活，慢慢攒钱').trim()
}

// 交互事件
const togglePrivacy = () => {
  privacyHidden.value = !privacyHidden.value
  setSummaryPrivacyHidden(privacyHidden.value)
}

const openBookPicker = (startCreate = false) => {
  refreshClientEnv()
  bookModalCreateMode.value = startCreate === true && canCreateSharedBook.value
  bookPickerVisible.value = true
}

const closeBookPicker = () => {
  if (newBookAvatarDraft.value) {
    deleteFromCloud(newBookAvatarDraft.value).catch(() => {})
  }
  newBookAvatarDraft.value = ''
  bookModalCreateMode.value = false
  bookPickerVisible.value = false
}

const selectBook = async (book) => {
  bookPickerVisible.value = false
  quickBookInviteLink.value = null
  if (!book || String(book.id) === String(activeBookId.value)) return
  activeBookId.value = book.id
  setActiveLedgerBookId(book.id)
  await loadBooksAndOverview()
}

const onBookCreated = async (created) => {
  newBookAvatarDraft.value = ''
  trackEvent('book_created', { page: 'overview', bookId: created?.id, props: { personal: false } })
  if (created?.id) {
    activeBookId.value = created.id
    setActiveLedgerBookId(created.id)
  }
  quickBookInviteLink.value = null
  await loadBooksAndOverview()
}

const goManageBook = (bookId) => {
  refreshClientEnv()
  closeBookPicker()
  if (!canCreateSharedBook.value || !bookId) return
  uni.navigateTo({ url: `/subpackages/manage/ledgerMembers/index?bookId=${bookId}` })
}

const openAccountFromBookModal = () => {
  closeBookPicker()
  uni.switchTab({ url: '/pages/mine/index' })
}

const openThemeFromBookModal = () => {
  closeBookPicker()
  uni.navigateTo({ url: '/subpackages/manage/theme/index' })
}

const loadBookSheetCalculators = async () => {
  try {
    bookSheetCalculators.value = (await api.calculator.getAll()) || []
  } catch (_) {
    bookSheetCalculators.value = []
  }
}

const generateQuickBookInvite = async (targetBook) => {
  refreshClientEnv()
  if (!canCreateSharedBook.value) return
  const bookObj = targetBook || currentBook.value
  if (!bookObj?.id || creatingQuickBookInvite.value) return
  creatingQuickBookInvite.value = true
  try {
    const res = await api.ledger.createBookInvite(bookObj.id)
    if (res?.token) {
      quickBookInviteLink.value = {
        ...res,
        bookId: bookObj.id,
        bookName: bookObj.name || '共享账本'
      }
      trackEvent('invite_action', { page: 'overview', bookId: bookObj.id, props: { step: 'generate', target: 'book' } })
      uni.showToast({ title: '邀请已生成，点发给好友', icon: 'none' })
    }
  } catch (err) {
    uni.showToast({ title: err?.message || '生成邀请失败', icon: 'none' })
  } finally {
    creatingQuickBookInvite.value = false
  }
}

const pickNewBookAvatar = () => {
  chooseCardBackground({
    cardType: 'new-book-avatar',
    cropWidth: 400,
    cropHeight: 400,
    onDirectSelected: setCardBackground
  })
}

const clearNewBookAvatar = () => {
  const old = newBookAvatarDraft.value
  newBookAvatarDraft.value = ''
  if (old) {
    deleteFromCloud(old).catch(() => {})
  }
}

const openBookAvatarActions = (book) => {
  if (!book?.id || book.currentRole !== 'OWNER') return
  if (!book.avatar) {
    chooseCardBackground({
      cardType: `book-avatar:${book.id}`,
      cropWidth: 400,
      cropHeight: 400,
      onDirectSelected: setCardBackground
    })
    return
  }
  const actions = [
    {
      label: '更换账本头像',
      run: () =>
        chooseCardBackground({
          cardType: `book-avatar:${book.id}`,
          cropWidth: 400,
          cropHeight: 400,
          onDirectSelected: setCardBackground
        })
    },
    {
      label: '恢复默认图标',
      run: async () => {
        const oldAvatar = book.avatar
        try {
          await api.ledger.updateBook(book.id, { clearAvatar: true })
          const liveBook = (books.value || []).find((b) => String(b.id) === String(book.id)) || book
          liveBook.avatar = null
          if (oldAvatar) {
            deleteFromCloud(oldAvatar).catch(() => {})
          }
          uni.showToast({ title: '已恢复默认图标', icon: 'success' })
        } catch (_) {}
      }
    }
  ]
  uni.showActionSheet({
    itemList: actions.map((a) => a.label),
    success: (res) => actions[res.tapIndex]?.run()
  })
}

const toggleBookBackgroundEnabled = async (book, nextEnabled) => {
  if (!book?.id) return
  try {
    await api.ledger.updateBook(book.id, { enableBackground: nextEnabled })
    book.enableBackground = nextEnabled
    uni.showToast({ title: nextEnabled ? '已启用封面' : '已隐藏封面', icon: 'success' })
  } catch (_) {}
}

const clearBookBackground = async (book) => {
  if (!book?.id) return
  const oldBg = book.storedBackground || book.background
  try {
    await api.ledger.updateBook(book.id, { clearBackground: true, enableBackground: true })
    book.background = ''
    book.storedBackground = ''
    if (oldBg) {
      deleteFromCloud(oldBg).catch((err) => console.error('清理旧账本封面失败', err))
    }
    uni.showToast({ title: '已清除封面', icon: 'success' })
  } catch (_) {}
}

const openBookCoverActions = (book) => {
  if (!book?.id || book.currentRole !== 'OWNER') return
  const rawBg = book.storedBackground || book.background
  if (!rawBg) {
    chooseCardBackground({
      cardType: `book:${book.id}`,
      cropWidth: 640,
      cropHeight: 260,
      onDirectSelected: setCardBackground
    })
    return
  }
  const enabled = book.enableBackground !== false
  const actions = [
    {
      label: '更换封面图',
      run: () =>
        chooseCardBackground({
          cardType: `book:${book.id}`,
          cropWidth: 640,
          cropHeight: 260,
          onDirectSelected: setCardBackground
        })
    },
    {
      label: enabled ? '暂时隐藏封面' : '显示封面图',
      run: () => toggleBookBackgroundEnabled(book, !enabled)
    },
    {
      label: '清除封面图',
      run: () => clearBookBackground(book)
    }
  ]
  uni.showActionSheet({
    itemList: actions.map((a) => a.label),
    success: (res) => actions[res.tapIndex]?.run()
  })
}

const pushUndoSnapshot = () => {
  const snap = {
    layout: JSON.parse(JSON.stringify(layout.value)),
    customTheme: customTheme.value ? JSON.parse(JSON.stringify(customTheme.value)) : null
  }
  undoStack.value = [...undoStack.value.slice(-14), snap]
}

const handleUndo = () => {
  if (!undoStack.value.length) return
  // 撤销期间禁止自动滚动，避免点击顶部撤回按钮时页面向下跳动
  suppressAutoScrollUntil = Date.now() + 650
  clearLiveCardOverride()
  const last = undoStack.value[undoStack.value.length - 1]
  undoStack.value = undoStack.value.slice(0, -1)
  if (last?.layout) {
    persistHomeLayout(last.layout)
  }
  if (last?.customTheme) {
    saveCustomTheme(last.customTheme)
    api.auth.updateCustomTheme(JSON.stringify(last.customTheme)).catch(() => {})
  }
  if (selectedCardUid.value && !layout.value.cards.some((c) => c.uid === selectedCardUid.value)) {
    selectedCardUid.value = ''
  }
  triggerHaptic('light')
  uni.showToast({ title: '已撤销上一步', icon: 'none' })
}

const shortSpanLabel = (spanKey) => {
  const m = getSpanMeta(spanKey)
  return (m?.label || '半宽').replace('小方卡', '').replace('中方卡', '').replace('横卡', '').replace('大画报', '2×2').replace('大卡', '大').trim()
}

const onPageBlankTap = () => {
  if (editMode.value && selectedCardUid.value) {
    selectedCardUid.value = ''
  }
}

const enterEditMode = () => {
  fabMenuOpen.value = false
  quickPadVisible.value = false
  selectedCardUid.value = ''
  editMode.value = true
}

const handleExitCardMode = () => {
  if (!selectedCardUid.value) return
  clearLiveCardOverride()
  selectedCardUid.value = ''
  triggerHaptic('light')
}

const exitEditMode = () => {
  if (cloudSyncTimer) {
    clearTimeout(cloudSyncTimer)
    cloudSyncTimer = null
    api.auth.updateHomeLayout(JSON.stringify(layout.value)).catch(() => {})
  }
  if (inlineThemeSyncTimer) {
    clearTimeout(inlineThemeSyncTimer)
    inlineThemeSyncTimer = null
    if (customTheme.value) {
      api.auth.updateCustomTheme(JSON.stringify(customTheme.value), true).catch(() => {})
    }
  }
  editMode.value = false
  selectedCardUid.value = ''
  dragIndex.value = -1
  dragOverIndex.value = -1
  isDragHandleTouching.value = false
  previewCustomTheme.value = null
  editingThemeContext.value = null
  undoStack.value = []
  uni.showToast({ title: '专属首页已保存并同步', icon: 'none' })
}

const openSaveThemeModal = () => {
  const target = saveTargetSavedTheme.value
  if (target) {
    saveThemeMode.value = 'update'
    saveThemeName.value = target.name || ''
  } else {
    saveThemeMode.value = 'create'
    saveThemeName.value = ''
  }
  saveThemeIncludeLayout.value = true
  saveThemeModalVisible.value = true
}

const switchSaveThemeMode = (mode) => {
  saveThemeMode.value = mode
  if (mode === 'update' && saveTargetSavedTheme.value) {
    saveThemeName.value = saveTargetSavedTheme.value.name || ''
  } else if (mode === 'create') {
    saveThemeName.value = ''
  }
}

const handleSubmitSaveThemePack = async () => {
  if (savingThemePack.value) return
  if (isSaveThemeQuotaFull.value) {
    const limit = entitlements.value.maxSlots || MAX_SAVED_CUSTOM_THEMES
    uni.showToast({
      title:
        !entitlements.value.unlimited && limit < entitlements.value.capSlots
          ? `我的主题位置已满（${limit}套），邀新好友可免费加 1 套位置`
          : `最多可保存 ${limit} 套主题，请先删除旧主题`,
      icon: 'none'
    })
    return
  }
  savingThemePack.value = true
  try {
    const cur = effectiveTheme.value
    const isCustomBase = themeKey.value === 'custom'
    const bgColor = isCustomBase ? customTheme.value?.bgColor || cur?.navBg || '#FFEAF2' : cur?.navBg || cur?.swatches?.[0] || '#FFEAF2'
    const bgMode = isCustomBase ? customTheme.value?.bgMode || 'soft-gradient' : 'soft-gradient'
    const accentColor = isCustomBase ? customTheme.value?.accentColor || cur?.accentSolid || '#FF4D8D' : cur?.accentSolid || '#FF4D8D'
    const bgImage = isCustomBase ? customTheme.value?.bgImage || '' : ''
    const bgMask = isCustomBase ? (customTheme.value?.bgMask ?? 15) : 15

    const isUpdate = saveThemeMode.value === 'update' && Boolean(saveTargetSavedTheme.value?.savedId)
    const includeLayout = Boolean(saveThemeIncludeLayout.value)
    const homeLayoutJson = includeLayout ? JSON.stringify(layout.value) : ''
    const categorySkinJson = serializeCategorySkin(getActiveCategorySkin())
    const coverImage = includeLayout ? extractCoverImageFromHomeLayout(layout.value) : bgImage

    const { saved } = await upsertSavedCustomTheme(
      {
        id: isUpdate ? saveTargetSavedTheme.value.savedId : '',
        name: String(saveThemeName.value || '').trim(),
        bgColor,
        bgMode,
        accentColor,
        bgImage,
        bgMask,
        includeHomeLayout: includeLayout,
        homeLayoutJson,
        includeCategorySkin: true,
        categorySkinJson,
        coverImage
      },
      (payload) => api.customThemes.upsert(payload),
      { includeTabBar: true, activate: true }
    )
    editingThemeContext.value = { id: saved.id, name: saved.name }
    saveThemeModalVisible.value = false
    triggerHaptic('medium')
    uni.showToast({
      title: isUpdate ? `已更新「${saved.name}」` : `已存入我的个性主题「${saved.name}」`,
      icon: 'none'
    })
  } finally {
    savingThemePack.value = false
  }
}

const openColorPicker = () => {
  fabMenuOpen.value = false
  colorPickerVisible.value = true
}

const handlePreviewCustomTheme = (draftObj) => {
  if (!draftObj) {
    previewCustomTheme.value = null
    return
  }
  const now = Date.now()
  if (now - liveThemeThrottleTs < 64) return
  liveThemeThrottleTs = now
  previewCustomTheme.value = { ...draftObj }
}

const handleCloseColorPicker = () => {
  colorPickerVisible.value = false
  previewCustomTheme.value = null
}

const handleConfirmCustomTheme = async (customObj) => {
  pushUndoSnapshot()
  themeSaving.value = true
  try {
    await saveCustomTheme(customObj, (jsonStr, activate) => api.auth.updateCustomTheme(jsonStr, activate), { includeTabBar: true, activate: true })
    previewCustomTheme.value = null
    colorPickerVisible.value = false
    activeSuiteKey.value = ''
    uni.showToast({ title: '已应用全局背景色', icon: 'none' })
  } finally {
    themeSaving.value = false
  }
}

// 装扮抽屉内嵌全局背景色：轻点/松手即刻生效，无需单独「应用」确认栏，统一在首页顶部点「完成」保存
let inlineThemeSyncTimer = null
const handleCommitInlineCustomTheme = (customObj) => {
  if (!customObj) return
  pushUndoSnapshot()
  previewCustomTheme.value = null
  activeSuiteKey.value = ''
  saveCustomTheme(customObj, null, { includeTabBar: true, activate: true })
  if (inlineThemeSyncTimer) clearTimeout(inlineThemeSyncTimer)
  inlineThemeSyncTimer = setTimeout(() => {
    api.auth.updateCustomTheme(JSON.stringify(customObj), true).catch(() => {})
  }, 320)
}

const handleApplyStyleSuite = async (suite) => {
  if (!suite) return
  pushUndoSnapshot()
  clearLiveCardOverride()
  activeSuiteKey.value = suite.key
  const templateCards = buildTemplateCards(suite.templateKey)
  const hadImages = (layout.value.cards || []).some((c) => Boolean(c?.bgImage))
  const cards = applyLayoutPreservingVisuals(layout.value.cards || [], templateCards)
  persistHomeLayout({ ...layout.value, cards })
  triggerHaptic('light')
  uni.showToast({
    title: hadImages ? `已切换「${suite.name}」并保留原背景图 ✨` : `已换上「${suite.name}」布局`,
    icon: 'none'
  })
}

const applyOfficialPackDirectly = async (packOrKey) => {
  const bundle = buildOfficialThemeBundle(packOrKey?.key || packOrKey)
  if (!bundle) return
  pushUndoSnapshot()
  activeSuiteKey.value = ''
  await saveCustomTheme(bundle.customTheme, (jsonStr, activate) => api.auth.updateCustomTheme(jsonStr, activate), { includeTabBar: true, activate: true })
  persistHomeLayout(bundle.homeLayout)
  trackEvent('theme_applied', { page: 'overview', props: { themeKey: bundle.pack.key, themeType: 'official' } })
  triggerHaptic('medium')
  uni.showToast({ title: `已换上整套「${bundle.pack.name}」✨`, icon: 'none' })
}

const handleApplyOfficialPack = async (pack) => {
  if (!pack) return
  if (!checkPackUnlocked(pack)) {
    pendingUnlockPack.value = pack
    return
  }
  await applyOfficialPackDirectly(pack)
}

const confirmUnlockDockPack = async () => {
  const target = pendingUnlockPack.value
  if (!target || unlockingPack.value) return
  unlockingPack.value = true
  try {
    const nextEnt = await api.themeEntitlements.unlock(target.key)
    hydrateThemeEntitlements(nextEnt, { persist: true })
    pendingUnlockPack.value = null
    await applyOfficialPackDirectly(target)
  } catch (_) {
  } finally {
    unlockingPack.value = false
  }
}

const claimWelcomeSharedPack = async () => {
  const target = welcomeSharedPack.value
  if (!target || unlockingPack.value) return
  unlockingPack.value = true
  try {
    if (!checkPackUnlocked(target)) {
      const nextEnt = await api.themeEntitlements.unlock(target.key)
      hydrateThemeEntitlements(nextEnt, { persist: true })
    }
    referralWelcomeModal.value = null
    await applyOfficialPackDirectly(target)
  } catch (_) {
  } finally {
    unlockingPack.value = false
  }
}

const goPickThemeFromWelcome = () => {
  referralWelcomeModal.value = null
  uni.navigateTo({ url: '/subpackages/manage/theme/index' })
}

const openThemeStoreFromDock = () => {
  uni.navigateTo({ url: '/subpackages/manage/theme/index' })
}

const handleApplyThemeAsset = (asset) => {
  if (!selectedCard.value || !asset?.url) return
  if (asset.themeKey) {
    const ownerPack = getOfficialThemePackByKey(asset.themeKey)
    if (ownerPack && !checkPackUnlocked(ownerPack)) {
      pendingUnlockPack.value = officialThemePreviews.value.find((p) => p.key === ownerPack.key) || ownerPack
      return
    }
  }
  const card = selectedCard.value
  if (asset.fit === 'sticker') {
    handlePatchSelectedCard({
      bgImage: asset.url,
      bgFit: 'sticker',
      bgPosX: 94,
      bgPosY: 92,
      bgScale: 56,
      bgRadius: asset.isCircle ? 999 : 0,
      bgImageOpacity: 96
    })
  } else {
    const isPoster = card.type === 'poster'
    handlePatchSelectedCard({
      bgImage: asset.url,
      bgFit: 'cover',
      bgPosX: 50,
      bgPosY: 50,
      bgScale: 100,
      bgMask: isPoster ? 0 : (asset.suggestedMask ?? 12),
      bgImageOpacity: isPoster ? 100 : (asset.suggestedOpacity ?? 94)
    })
  }
  triggerHaptic('light')
  uni.showToast({
    title: asset.isGif ? `已应用「${asset.label}」GIF 动图 ✨` : `已应用「${asset.label}」`,
    icon: 'none'
  })
}

const handleAddStickerAsset = (asset) => {
  if (!selectedCard.value || !asset?.url) return
  if (asset.themeKey) {
    const ownerPack = getOfficialThemePackByKey(asset.themeKey)
    if (ownerPack && !checkPackUnlocked(ownerPack)) {
      pendingUnlockPack.value = officialThemePreviews.value.find((p) => p.key === ownerPack.key) || ownerPack
      return
    }
  }
  const card = selectedCard.value
  const slides = cardSlides(card)
  const slideKey = slides.length > 1 ? activeCardSlide(card)?.key : ''
  const eff = resolveEffectiveSlideCard(card, slideKey) || card
  const curStickers = Array.isArray(eff?.stickers) ? eff.stickers : []
  if (curStickers.length >= MAX_CARD_STICKERS) {
    uni.showToast({ title: `单张卡片最多叠加 ${MAX_CARD_STICKERS} 张贴纸`, icon: 'none' })
    return
  }
  const anchor = pickNextStickerAnchor(curStickers)
  const nextSticker = {
    id: `st_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
    url: asset.url,
    x: anchor.x,
    y: anchor.y,
    scale: 48,
    radius: asset.isCircle ? 999 : 0,
    opacity: 100
  }
  const nextStickers = [...curStickers, nextSticker]
  handlePatchSelectedCard({ stickers: nextStickers })
  triggerHaptic('light')
  uni.showToast({
    title: `已叠加第 ${nextStickers.length} 张贴纸 ✨`,
    icon: 'none'
  })
}

const handleRemoveCardSticker = (stickerId) => {
  const rawCard = selectedCard.value
  if (!rawCard || !stickerId) return
  clearLiveCardOverride()
  const slides = cardSlides(rawCard)
  const slideKey = slides.length > 1 ? activeCardSlide(rawCard)?.key : ''
  const eff = resolveEffectiveSlideCard(rawCard, slideKey) || rawCard
  const curStickers = Array.isArray(eff?.stickers) ? eff.stickers : []
  const target = curStickers.find((s) => s.id === stickerId)
  if (!target) return
  pushUndoSnapshot()
  const nextStickers = curStickers.filter((s) => s.id !== stickerId)
  const updated = patchCardSlideStyle(rawCard, slideKey, { stickers: nextStickers }, slides.length)
  const nextCards = layout.value.cards.map((c) => (c.uid === rawCard.uid ? updated : c))
  const nextLayout = { ...layout.value, cards: nextCards }
  persistHomeLayout(nextLayout)
  if (target.url) {
    const stillReferenced = collectLayoutImageUrls(nextLayout).includes(target.url) || isImageReferencedBySavedThemes(target.url)
    if (!stillReferenced) {
      deleteFromCloud(target.url)
    }
  }
  triggerHaptic('light')
  uni.showToast({ title: '已移除贴纸', icon: 'none' })
}

const handleSelectSelectedCardSlide = (idx) => {
  if (!selectedCard.value) return
  setCardSlideIndex(selectedCard.value, idx)
}

const handlePatchSelectedCard = (patch) => {
  if (!selectedCard.value || !patch) return
  clearLiveCardOverride()
  pushUndoSnapshot()
  const card = selectedCard.value
  const slides = cardSlides(card)
  const slideKey = slides.length > 1 ? activeCardSlide(card)?.key : ''
  const updated = patchCardSlideStyle(card, slideKey, patch, slides.length)
  const nextCards = layout.value.cards.map((c) => (c.uid === card.uid ? updated : c))
  persistHomeLayout({ ...layout.value, cards: nextCards })
}

const handleLivePatchSelectedCard = (patch) => {
  if (!selectedCard.value || !patch) return
  const now = Date.now()
  if (now - livePatchThrottleTs < 56) return
  livePatchThrottleTs = now
  const card = selectedCard.value
  const slides = cardSlides(card)
  const slideKey = slides.length > 1 ? activeCardSlide(card)?.key : ''
  const prev =
    liveCardOverride.value && liveCardOverride.value.uid === card.uid && liveCardOverride.value.slideKey === slideKey ? liveCardOverride.value.patch : {}
  liveCardOverride.value = {
    uid: card.uid,
    slideKey,
    patch: { ...prev, ...patch }
  }
}

const handleSyncStyleToAll = (card) => {
  const src = card || selectedCardEffective.value || selectedCard.value
  if (!src) return
  clearLiveCardOverride()
  pushUndoSnapshot()
  const nextCards = applyStyleToAllCards(layout.value.cards, src)
  persistHomeLayout({ ...layout.value, cards: nextCards })
  triggerHaptic('light')
  uni.showToast({ title: '已将配色同步到全部卡片', icon: 'none' })
}

const handleSetCardSpan = ({ card, span } = {}) => {
  const target = card || selectedCard.value
  if (!target || !span || target.span === span) return
  clearLiveCardOverride()
  pushUndoSnapshot()
  const nextCards = layout.value.cards.map((c) => (c.uid === target.uid ? { ...c, span } : c))
  persistHomeLayout({ ...layout.value, cards: nextCards })
  triggerHaptic('light')
  scrollCardIntoViewAboveDock(target.uid)
}

const handlePatchSelectedCardCfg = (cfgPatch) => {
  const target = selectedCard.value
  if (!target || !cfgPatch) return
  clearLiveCardOverride()
  pushUndoSnapshot()
  const nextCards = layout.value.cards.map((c) => (c.uid === target.uid ? { ...c, cfg: { ...(c.cfg || {}), ...cfgPatch } } : c))
  persistHomeLayout({ ...layout.value, cards: nextCards })
  triggerHaptic('light')
}

const handleChangeCardType = ({ card, type } = {}) => {
  const target = card || selectedCard.value
  if (!target || !type || target.type === type) return
  clearLiveCardOverride()
  pushUndoSnapshot()
  const converted = convertCardType(target, type, {
    wallets: overview.value?.wallets || [],
    wishes: overview.value?.wishes || [],
    categories: overview.value?.categories || [],
    calculators: overview.value?.calculators || []
  })
  const nextCards = layout.value.cards.map((c) => (c.uid === target.uid ? converted : c))
  cardSlideIndexMap.value = { ...cardSlideIndexMap.value, [target.uid]: 0 }
  persistHomeLayout({ ...layout.value, cards: nextCards })
  triggerHaptic('medium')
  const nextMeta = CARD_TYPE_CATALOG.find((x) => x.type === type)
  uni.showToast({
    title: target.bgImage ? `已换为「${nextMeta?.name || '新卡片'}」并保留原图 ✨` : `已换为「${nextMeta?.name || '新卡片'}」`,
    icon: 'none'
  })
  scrollCardIntoViewAboveDock(target.uid)
}

const handleDuplicateSelectedCard = (card) => {
  const target = card || selectedCard.value
  if (!target) return
  if (layout.value.cards.length >= 24) {
    uni.showToast({ title: '首页最多放 24 张卡片哦', icon: 'none' })
    return
  }
  pushUndoSnapshot()
  const clone = createCardInstance(target.type, {
    ...JSON.parse(JSON.stringify(target)),
    uid: undefined
  })
  const idx = layout.value.cards.findIndex((c) => c.uid === target.uid)
  const nextCards = [...layout.value.cards]
  nextCards.splice(idx >= 0 ? idx + 1 : nextCards.length, 0, clone)
  persistHomeLayout({ ...layout.value, cards: nextCards })
  selectedCardUid.value = clone.uid
  triggerHaptic('light')
  uni.showToast({ title: '已复制一张卡片', icon: 'none' })
  scrollCardIntoViewAboveDock(clone.uid)
}

const openCardSizePicker = (card) => {
  if (!card) return
  selectedCardUid.value = card.uid
  nextTick(() => {
    dressDockRef.value?.openPanel?.('size')
    scrollCardIntoViewAboveDock(card.uid)
  })
}

const quickDeleteCard = (card) => {
  if (!card) return
  if (layout.value.cards.length <= 1) {
    uni.showToast({ title: '至少保留 1 张首页卡片哦', icon: 'none' })
    return
  }
  pushUndoSnapshot()
  const nextCards = layout.value.cards.filter((c) => c.uid !== card.uid)
  persistHomeLayout({ ...layout.value, cards: nextCards })
  if (selectedCardUid.value === card.uid) selectedCardUid.value = ''
  uni.showToast({ title: '已移除，点右上角可撤销', icon: 'none' })
}

const handleClearCardImage = (card) => {
  const rawCard = layout.value.cards.find((c) => c.uid === (card?.uid || selectedCardUid.value)) || selectedCard.value
  if (!rawCard) return
  const slides = cardSlides(rawCard)
  const slideKey = slides.length > 1 ? activeCardSlide(rawCard)?.key : ''
  const eff = resolveEffectiveSlideCard(rawCard, slideKey) || rawCard
  const oldImg = eff?.bgImage
  if (!oldImg) return
  pushUndoSnapshot()
  const updated = patchCardSlideStyle(rawCard, slideKey, { bgImage: '' }, slides.length)
  const nextCards = layout.value.cards.map((c) => (c.uid === rawCard.uid ? updated : c))
  const nextLayout = { ...layout.value, cards: nextCards }
  persistHomeLayout(nextLayout)
  const stillReferenced = collectLayoutImageUrls(nextLayout).includes(oldImg) || isImageReferencedBySavedThemes(oldImg)
  if (!stillReferenced) {
    deleteFromCloud(oldImg)
  }
  uni.showToast({ title: '已清除图片', icon: 'none' })
}

const handleApplyExtractedAll = async (pal) => {
  if (!pal) return
  pushUndoSnapshot()
  const customObj = {
    bgColor: pal.bgColor,
    accentColor: pal.accentColor,
    bgMode: pal.bgMode || 'soft-gradient'
  }
  saveCustomTheme(customObj, (jsonStr, activate) => api.auth.updateCustomTheme(jsonStr, activate))
  const nextCards = layout.value.cards.map((c) => {
    if (c.uid === selectedCardUid.value) return c
    return { ...c, bgColor: '', textColor: '' }
  })
  persistHomeLayout({ ...layout.value, cards: nextCards })
  triggerHaptic('medium')
  uni.showToast({ title: '已按图片配色一键统一全屏', icon: 'none' })
}

const handleApplyExtractedPart = ({ part, palette }) => {
  if (!palette) return
  pushUndoSnapshot()
  if (part === 'bg') {
    const next = { ...(customTheme.value || {}), bgColor: palette.bgColor, bgMode: 'soft-gradient' }
    saveCustomTheme(next, (jsonStr, activate) => api.auth.updateCustomTheme(jsonStr, activate))
  } else if (part === 'accent') {
    const next = { ...(customTheme.value || {}), accentColor: palette.accentColor }
    saveCustomTheme(next, (jsonStr, activate) => api.auth.updateCustomTheme(jsonStr, activate))
  } else if (part === 'card' && selectedCard.value) {
    handlePatchSelectedCard({ bgColor: palette.cardBg })
  } else if (part === 'softCard' && selectedCard.value) {
    handlePatchSelectedCard({ bgColor: palette.softCardBg })
  }
}

// 日常高频 2 秒原地快记（分类小卡）与荷包存钱
const openCategoryDrilldown = (card) => {
  if (!card?.cfg?.categoryKey) return
  const visual = categoryVisual(card)
  categoryDrilldownMeta.value = {
    categoryKey: card.cfg.categoryKey,
    entryType: card.cfg.entryType === 'INCOME' ? 'INCOME' : 'EXPENSE',
    period: card.cfg.period || 'month',
    title: shortCategoryName(card),
    iconName: visual.icon,
    iconColor: visual.color,
    iconBg: visual.bg,
    card
  }
  categoryDrilldownVisible.value = true
}

const handleCategoryDrilldownQuickAdd = () => {
  const card = categoryDrilldownMeta.value.card
  categoryDrilldownVisible.value = false
  if (card) openCategoryQuickPad(card)
}

const openCategoryQuickPad = (card) => {
  const visual = categoryVisual(card)
  const isIncome = card?.cfg?.entryType === 'INCOME'
  quickPadMeta.value = {
    mode: 'category',
    title: shortCategoryName(card),
    subtitle: `${currentBook.value?.name || '个人账本'} · 2秒原地入账`,
    iconName: visual.icon,
    iconColor: visual.color,
    iconBg: visual.bg,
    isIncome,
    card,
    walletId: null
  }
  quickPadVisible.value = true
}

const openWalletQuickPad = (card) => {
  const info = walletCardInfo(card)
  if (!info.walletId) return
  wishDepositTarget.value = null
  walletDepositTarget.value = { id: info.walletId, name: info.title || '攒钱荷包' }
  wishDepositVisible.value = true
}

const openWishQuickPad = (card, slide = null) => {
  const sl = slide || activeCardSlide(card)
  if (!sl?.id || !sl?.walletId) return
  walletDepositTarget.value = null
  wishDepositTarget.value = sl
  wishDepositVisible.value = true
}

const wishFulfillVisible = ref(false)
const wishFulfillTarget = ref(null)
const wishFulfillWallet = computed(() =>
  (overview.value?.wallets || []).find((w) => String(w.id) === String(wishFulfillTarget.value?.walletId)) || null
)
const wishFulfillWalletCategories = computed(() => wishFulfillWallet.value?.categories || [])
const wishFulfillWalletFreeBalance = computed(() =>
  Number(wishFulfillWallet.value?.freeBalance ?? wishFulfillWallet.value?.balance ?? 0)
)

const openWishFulfillPad = (card, slide = null) => {
  const sl = slide || activeCardSlide(card)
  if (!sl?.id || !sl?.walletId || sl.achieved) return
  wishFulfillTarget.value = sl
  wishFulfillVisible.value = true
}

const handleWishFulfilled = async (updatedWish) => {
  triggerHaptic('medium')
  await loadBooksAndOverview()
  uni.showToast({
    title: updatedWish?.title ? `「${updatedWish.title}」已圆梦收藏` : '心愿已圆梦收藏',
    icon: 'success',
    duration: 2400
  })
}

const handleWishDepositSubmitted = async ({ mode, wish, amount }) => {
  triggerHaptic('light')
  trackEvent('entry_saved', {
    page: 'overview',
    bookId: activeBookId.value,
    props: { source: mode === 'wish' || wish?.id ? 'wish_deposit' : 'wallet_deposit', count: 1 }
  })
  await loadBooksAndOverview()
  if (wish?.id) {
    const updated = (overview.value?.wishes || []).find((w) => String(w.id) === String(wish.id))
    if (updated?.status === 'READY') {
      triggerHaptic('medium')
      uni.showToast({ title: `「${updated.title}」已攒满 100%，可去心愿单圆梦`, icon: 'none', duration: 2600 })
      return
    }
    if (updated?.achieved) {
      triggerHaptic('medium')
      uni.showToast({ title: `「${updated.title}」已圆梦收藏！`, icon: 'none', duration: 2400 })
      return
    }
    uni.showToast({ title: `已存入 ¥${amount} 并推进心愿进度`, icon: 'success' })
    return
  }
  uni.showToast({ title: `已存入 ¥${amount}`, icon: 'success' })
}

const handleQuickPadSubmit = async ({ amount, note }) => {
  if (quickPadSubmitting.value) return
  quickPadSubmitting.value = true
  try {
    const todayIso = formatDateISO(new Date())
    const card = quickPadMeta.value.card
    const catKey = card?.cfg?.categoryKey || 'dining'
    const catName = shortCategoryName(card)
    const entryType = card?.cfg?.entryType === 'INCOME' ? 'INCOME' : 'EXPENSE'
    await api.ledger.createBatch(
      [
        {
          type: entryType,
          amount,
          categoryKey: catKey,
          categoryName: catName,
          title: note || catName,
          note: note || '',
          entryDate: todayIso,
          paymentMethod: '微信支付',
          sourceType: 'MANUAL'
        }
      ],
      activeBookId.value
    )
    quickPadVisible.value = false
    triggerHaptic('light')
    trackEvent('entry_saved', { page: 'overview', bookId: activeBookId.value, props: { source: 'quick_pad', count: 1 } })
    uni.showToast({ title: `已秒记 ${catName} ¥${amount}`, icon: 'success' })
    await loadBooksAndOverview()
  } catch (_) {
  } finally {
    quickPadSubmitting.value = false
  }
}

const openBudgetModal = (card = null) => {
  const targetCard = card || layout.value.cards.find((c) => c.type === 'budget') || null
  const slide = targetCard ? activeBudgetSlide(targetCard) : null
  const isAggSlide = slide?.kind === 'all' || slide?.kind === 'all_shared' || slide?.kind === 'empty_shared'
  budgetModalCardUid.value = targetCard?.uid || ''
  budgetModalBookFilter.value = String(targetCard?.cfg?.bookFilter || 'all')
  budgetModalSelectedSlides.value = Array.isArray(targetCard?.cfg?.budgetSlides) ? [...targetCard.cfg.budgetSlides] : []
  budgetModalOpenedFromAll.value = Boolean(isAggSlide)
  budgetModalTargetBookId.value = slide?.bookId != null ? slide.bookId : activeBookId.value
  budgetModalVisible.value = true
}

const handleSaveBudget = async (payload) => {
  budgetSaving.value = true
  try {
    if (payload.cardUid) {
      const targetCard = layout.value.cards.find((c) => c.uid === payload.cardUid)
      if (targetCard) {
        const nextBudgetSlides = Array.isArray(payload.budgetSlides) ? payload.budgetSlides : null
        const nextFilter = payload.bookFilter || targetCard.cfg?.bookFilter || 'all'
        const prevSlidesJson = JSON.stringify(targetCard.cfg?.budgetSlides || [])
        const nextSlidesJson = JSON.stringify(nextBudgetSlides || [])
        if ((targetCard.cfg?.bookFilter || 'all') !== nextFilter || prevSlidesJson !== nextSlidesJson) {
          const nextCards = layout.value.cards.map((c) =>
            c.uid === payload.cardUid
              ? {
                  ...c,
                  cfg: {
                    ...(c.cfg || {}),
                    bookFilter: nextFilter,
                    budgetSlides: nextBudgetSlides || []
                  }
                }
              : c
          )
          persistHomeLayout({ ...layout.value, cards: nextCards })
          cardSlideIndexMap.value = { ...cardSlideIndexMap.value, [payload.cardUid]: 0 }
        }
      }
    }
    const targetBookId = payload.bookId != null ? payload.bookId : activeBookId.value
    if (targetBookId != null) {
      await api.ledger.saveBudgets({
        bookId: targetBookId,
        monthlyBudget: payload.monthlyBudget,
        personalMonthlyBudget: payload.personalMonthlyBudget,
        scope: payload.scope
      })
      trackEvent('budget_saved', { page: 'overview', bookId: targetBookId, props: { hasBudget: true } })
    }
    budgetModalVisible.value = false
    uni.showToast({ title: '预算设置已保存', icon: 'none' })
    await loadBooksAndOverview()
  } catch (_) {
  } finally {
    budgetSaving.value = false
  }
}

const goLedger = () => {
  uni.switchTab({ url: '/pages/ledger/index' })
}

// 首页原地快捷记账弹窗状态（语音速记 / 打字速记 / 手动明细 / 快捷模板，无需跳转到记账页）
const todayISO = ref(formatDateISO(new Date()))
const refreshTodayISO = () => {
  const now = new Date()
  const next = formatDateISO(now)
  todayISO.value = next
  currentYear.value = now.getFullYear()
  currentMonth.value = now.getMonth() + 1
  return next
}
const quickAiSheetRef = ref(null)
const quickDraftSheetRef = ref(null)
const quickManualSheetRef = ref(null)

const quickAiModalVisible = ref(false)
const quickAiInitialMode = ref('voice')
const quickAiParsing = ref(false)
const quickVoiceRecording = ref(false)
const quickVoiceSeconds = ref(0)
const quickVoiceRemaining = ref(VOICE_MAX_SECONDS)
const quickDraftVoiceAppending = ref(false)

const quickDraftModalVisible = ref(false)
const quickDraftTranscript = ref('')
const quickDraftSummary = ref('')
const quickInitialDrafts = ref([])

const quickUpdateModalVisible = ref(false)
const quickUpdateTranscript = ref('')
const quickUpdateSummary = ref('')
const quickUpdateProposals = ref([])

const quickManualModalVisible = ref(false)
const quickTemplateModalVisible = ref(false)
const quickCustomCatModalVisible = ref(false)
const quickCustomCatInit = ref({ type: 'EXPENSE', parentKey: '', level: 'CATEGORY' })

const quickExpenseCategories = ref([...DEFAULT_EXPENSE_CATEGORIES])
const quickIncomeCategories = ref([...DEFAULT_INCOME_CATEGORIES])
const quickExpenseGroups = ref([...DEFAULT_EXPENSE_GROUPS])
const quickIncomeGroups = ref([...DEFAULT_INCOME_GROUPS])
const overviewAllCategories = ref([
  ...DEFAULT_EXPENSE_CATEGORIES,
  ...DEFAULT_INCOME_CATEGORIES,
  ...DEFAULT_EXPENSE_GROUPS,
  ...DEFAULT_INCOME_GROUPS
])
const quickPaymentMethods = ref([...DEFAULT_PAYMENT_METHODS])
const quickLedgerWallets = ref([])
const quickLedgerTemplates = ref([])

let quickCategoriesBookId = null
let quickWalletsBookId = null
let quickVoiceRecorder = null

const hasLedgerOverlayOpen = computed(
  () =>
    bookPickerVisible.value ||
    quickDraftModalVisible.value ||
    quickUpdateModalVisible.value ||
    quickManualModalVisible.value ||
    quickTemplateModalVisible.value ||
    quickCustomCatModalVisible.value
)

const isQuickLedgerModalOpen = computed(() => quickAiModalVisible.value || hasLedgerOverlayOpen.value || wishFulfillVisible.value)

const loadQuickLedgerCategories = async (force = false) => {
  const bid = activeBookId.value
  if (!force && bid != null && String(quickCategoriesBookId) === String(bid)) return
  try {
    const res = await api.ledger.categories(bid, true)
    const rawExpense = Array.isArray(res?.expense) ? res.expense : []
    const rawIncome = Array.isArray(res?.income) ? res.income : []
    const rawExpenseGroups = Array.isArray(res?.expenseGroups) ? res.expenseGroups : []
    const rawIncomeGroups = Array.isArray(res?.incomeGroups) ? res.incomeGroups : []
    const visibleExpense = rawExpense.filter((c) => !c?.hidden)
    const visibleIncome = rawIncome.filter((c) => !c?.hidden)
    const visibleExpenseGroups = rawExpenseGroups.filter((g) => !g?.hidden)
    const visibleIncomeGroups = rawIncomeGroups.filter((g) => !g?.hidden)
    if (visibleExpense.length) quickExpenseCategories.value = visibleExpense
    if (visibleIncome.length) quickIncomeCategories.value = visibleIncome
    quickExpenseGroups.value = visibleExpenseGroups.length ? visibleExpenseGroups : [...DEFAULT_EXPENSE_GROUPS]
    quickIncomeGroups.value = visibleIncomeGroups.length ? visibleIncomeGroups : [...DEFAULT_INCOME_GROUPS]
    overviewAllCategories.value = [
      ...(rawExpense.length ? rawExpense : quickExpenseCategories.value),
      ...(rawIncome.length ? rawIncome : quickIncomeCategories.value),
      ...(rawExpenseGroups.length ? rawExpenseGroups : quickExpenseGroups.value),
      ...(rawIncomeGroups.length ? rawIncomeGroups : quickIncomeGroups.value)
    ]
    if (res?.paymentMethods?.length) quickPaymentMethods.value = res.paymentMethods
    quickCategoriesBookId = bid
  } catch (_) {}
}

const loadQuickLedgerWallets = async (force = false) => {
  const bid = activeBookId.value
  if (!force && bid != null && String(quickWalletsBookId) === String(bid)) return
  try {
    const res = await api.ledger.wallets({ bookId: bid })
    quickLedgerWallets.value = Array.isArray(res?.wallets) ? res.wallets : Array.isArray(overview.value?.wallets) ? overview.value.wallets : []
    quickWalletsBookId = bid
  } catch (_) {
    quickLedgerWallets.value = Array.isArray(overview.value?.wallets) ? overview.value.wallets : []
  }
}

const loadQuickLedgerTemplates = async (force = false) => {
  if (!force && quickLedgerTemplates.value.length && quickTemplateModalVisible.value) return
  try {
    const res = await api.ledger.templates({
      bookId: activeBookId.value,
      year: currentYear.value,
      month: currentMonth.value
    })
    quickLedgerTemplates.value = Array.isArray(res?.templates) ? res.templates : []
  } catch (_) {
    quickLedgerTemplates.value = []
  }
}

const presentQuickAiParseResult = (result, append = false) => {
  if (result?.action === 'UPDATE' && Array.isArray(result.updates) && result.updates.length) {
    quickAiModalVisible.value = false
    quickUpdateTranscript.value = result.transcript || ''
    quickUpdateSummary.value = result.summary || `已为你识别 ${result.updates.length} 条修改`
    quickUpdateProposals.value = result.updates.map((u) => ({
      ...u,
      before: { ...u.before },
      after: {
        ...u.after,
        amount: String(Number(u.after?.amount || 0).toFixed(2))
      }
    }))
    quickUpdateModalVisible.value = true
    return
  }
  if (!result?.entries?.length) {
    uni.showToast({ title: '未识别到消费或修改指令，请重试', icon: 'none' })
    return
  }
  const normalized = result.entries.map((item) => ({
    ...item,
    amount: String(Number(item.amount || 0).toFixed(2))
  }))
  if (append && quickDraftModalVisible.value) {
    quickDraftSheetRef.value?.appendDrafts(normalized, result.transcript || '')
    uni.showToast({ title: `已补充 ${normalized.length} 笔`, icon: 'success' })
    return
  }
  quickAiModalVisible.value = false
  quickAiSheetRef.value?.clearText?.()
  quickDraftTranscript.value = result.transcript || ''
  quickDraftSummary.value = result.summary || `共识别 ${result.entries.length} 笔`
  quickInitialDrafts.value = normalized
  quickDraftModalVisible.value = true
}

const ensureQuickVoiceRecorder = () => {
  if (quickVoiceRecorder) return quickVoiceRecorder
  quickVoiceRecorder = createVoiceRecorder({
    onStart: () => {
      quickVoiceRecording.value = true
      quickVoiceSeconds.value = 0
      quickVoiceRemaining.value = VOICE_MAX_SECONDS
    },
    onTick: (sec, remaining) => {
      quickVoiceSeconds.value = sec
      quickVoiceRemaining.value = remaining ?? Math.max(0, VOICE_MAX_SECONDS - sec)
    },
    onStop: async (tempFilePath) => {
      const appending = quickDraftVoiceAppending.value
      quickDraftVoiceAppending.value = false
      quickVoiceRecording.value = false
      quickAiParsing.value = true
      const startedAt = Date.now()
      try {
        await Promise.all([loadQuickLedgerCategories(), loadQuickLedgerWallets()])
        const currentToday = refreshTodayISO()
        const result = await api.ai.voiceParseLedger(tempFilePath, currentToday, activeBookId.value, {
          year: currentYear.value,
          month: currentMonth.value
        })
        const okCount = (result?.entries?.length || 0) + (result?.updates?.length || 0)
        trackEvent('parse_result', {
          page: 'overview',
          bookId: activeBookId.value,
          props: { source: 'voice', ok: okCount > 0, count: okCount, durationMs: Date.now() - startedAt }
        })
        presentQuickAiParseResult(result, appending)
      } catch (_) {
        trackEvent('parse_result', {
          page: 'overview',
          bookId: activeBookId.value,
          props: { source: 'voice', ok: false, durationMs: Date.now() - startedAt }
        })
      } finally {
        quickAiParsing.value = false
      }
    },
    onError: (err) => {
      quickVoiceRecording.value = false
      quickDraftVoiceAppending.value = false
      quickAiParsing.value = false
      const msg = String(err?.message || '')
      const reason = /权限|拒绝|授权|麦克风/.test(msg) ? 'mic_denied' : 'recorder_err'
      trackEvent('voice_fail', { page: 'overview', bookId: activeBookId.value, props: { reason } })
      uni.showToast({ title: err?.message || '录音失败，请重试', icon: 'none' })
    }
  })
  return quickVoiceRecorder
}

const startQuickAiVoice = async () => {
  if (quickAiParsing.value) return
  quickDraftVoiceAppending.value = false
  trackEvent('voice_start', { page: 'overview', bookId: activeBookId.value, props: { context: 'overview' } })
  try {
    await ensureQuickVoiceRecorder().start()
  } catch (err) {
    quickVoiceRecording.value = false
    const msg = String(err?.message || '')
    const reason = /权限|拒绝|授权|麦克风/.test(msg) ? 'mic_denied' : 'recorder_err'
    trackEvent('voice_fail', { page: 'overview', bookId: activeBookId.value, props: { reason } })
    if (err?.message) uni.showToast({ title: err.message, icon: 'none' })
  }
}

const startQuickDraftVoiceAppend = async () => {
  if (quickAiParsing.value) return
  quickDraftVoiceAppending.value = true
  trackEvent('voice_start', { page: 'overview', bookId: activeBookId.value, props: { context: 'overview_append' } })
  try {
    await ensureQuickVoiceRecorder().start()
  } catch (err) {
    quickVoiceRecording.value = false
    quickDraftVoiceAppending.value = false
    const msg = String(err?.message || '')
    const reason = /权限|拒绝|授权|麦克风/.test(msg) ? 'mic_denied' : 'recorder_err'
    trackEvent('voice_fail', { page: 'overview', bookId: activeBookId.value, props: { reason } })
    if (err?.message) uni.showToast({ title: err.message, icon: 'none' })
  }
}

const stopQuickAiVoice = () => {
  quickVoiceRecorder?.stop()
}

const cancelQuickAiVoice = () => {
  quickVoiceRecorder?.cancel()
  quickVoiceRecording.value = false
  quickDraftVoiceAppending.value = false
}

const closeQuickAiModal = () => {
  cancelQuickAiVoice()
  quickAiModalVisible.value = false
}

const handleQuickSheetBookChange = async (bookId) => {
  if (bookId == null || String(bookId) === String(activeBookId.value)) return
  activeBookId.value = bookId
  setActiveLedgerBookId(bookId)
  quickCategoriesBookId = null
  quickWalletsBookId = null
  await Promise.all([loadQuickLedgerCategories(true), loadQuickLedgerWallets(true)])
}

const submitQuickAiText = async (text) => {
  if (quickAiParsing.value || !text) return
  quickAiParsing.value = true
  const startedAt = Date.now()
  try {
    await Promise.all([loadQuickLedgerCategories(), loadQuickLedgerWallets()])
    const currentToday = refreshTodayISO()
    const result = await api.ai.parseLedger({
      text,
      referenceDate: currentToday,
      sourceType: 'TEXT',
      bookId: activeBookId.value,
      year: currentYear.value,
      month: currentMonth.value
    })
    const okCount = (result?.entries?.length || 0) + (result?.updates?.length || 0)
    trackEvent('parse_result', {
      page: 'overview',
      bookId: activeBookId.value,
      props: { source: 'text', ok: okCount > 0, count: okCount, durationMs: Date.now() - startedAt }
    })
    presentQuickAiParseResult(result, false)
  } catch (_) {
    trackEvent('parse_result', {
      page: 'overview',
      bookId: activeBookId.value,
      props: { source: 'text', ok: false, durationMs: Date.now() - startedAt }
    })
  } finally {
    quickAiParsing.value = false
  }
}

const syncBookAfterQuickSave = async (targetBookId) => {
  if (targetBookId != null && String(targetBookId) !== String(activeBookId.value)) {
    activeBookId.value = targetBookId
    setActiveLedgerBookId(targetBookId)
    quickCategoriesBookId = null
  }
  quickWalletsBookId = null
  triggerHaptic('light')
  await loadBooksAndOverview()
}

const onQuickManualSaved = async ({ targetBookId, savedCount = 1 } = {}) => {
  quickManualModalVisible.value = false
  trackEvent('entry_saved', {
    page: 'overview',
    bookId: targetBookId ?? activeBookId.value,
    props: { source: 'manual', count: Number(savedCount) || 1 }
  })
  await syncBookAfterQuickSave(targetBookId)
}

const onQuickDraftsSaved = async ({ targetBookId, savedCount = 1 } = {}) => {
  quickDraftModalVisible.value = false
  trackEvent('entry_saved', {
    page: 'overview',
    bookId: targetBookId ?? activeBookId.value,
    props: { source: 'ai', count: Number(savedCount) || 1 }
  })
  await syncBookAfterQuickSave(targetBookId)
}

const onQuickUpdatesSaved = async () => {
  quickUpdateModalVisible.value = false
  quickWalletsBookId = null
  triggerHaptic('light')
  await loadBooksAndOverview()
}

const onQuickTemplatesApplied = async () => {
  quickTemplateModalVisible.value = false
  quickWalletsBookId = null
  trackEvent('quick_template_used', { page: 'overview', bookId: activeBookId.value, props: { recurring: false } })
  trackEvent('entry_saved', { page: 'overview', bookId: activeBookId.value, props: { source: 'template', count: 1 } })
  triggerHaptic('light')
  await Promise.all([loadQuickLedgerTemplates(true), loadBooksAndOverview()])
}

const openQuickCustomCategoryModal = (opts = null) => {
  const isCustomOpts = opts && typeof opts === 'object' && !opts.currentTarget && !opts.detail
  quickCustomCatInit.value = {
    type: isCustomOpts && opts.type === 'INCOME' ? 'INCOME' : 'EXPENSE',
    parentKey: isCustomOpts && typeof opts.parentKey === 'string' ? opts.parentKey : '',
    level: isCustomOpts && opts.level === 'GROUP' ? 'GROUP' : 'CATEGORY'
  }
  quickCustomCatModalVisible.value = true
}

const onQuickCustomCategoryCreated = async ({ created, isGroup, type, name }) => {
  await loadQuickLedgerCategories(true)
  if (quickManualModalVisible.value) {
    quickManualSheetRef.value?.applyNewCustomCategory?.(created, isGroup, type, name)
  }
}

const switchQuickAiToManual = () => {
  closeQuickAiModal()
  triggerLedgerAction('manual')
}

const goLedgerFromQuickSheet = () => {
  closeQuickAiModal()
  goLedger()
}

const triggerLedgerAction = async (action) => {
  fabMenuOpen.value = false
  refreshTodayISO()
  if (action === 'voice' || action === 'text') {
    quickAiInitialMode.value = action === 'text' ? 'text' : 'voice'
    quickAiModalVisible.value = true
    loadQuickLedgerCategories()
    loadQuickLedgerWallets()
    return
  }
  if (action === 'manual') {
    quickManualModalVisible.value = true
    await Promise.all([loadQuickLedgerCategories(), loadQuickLedgerWallets()])
    return
  }
  if (action === 'template') {
    quickTemplateModalVisible.value = true
    await Promise.all([loadQuickLedgerCategories(), loadQuickLedgerTemplates(true)])
    return
  }
  setPendingLedgerAction(action)
  uni.switchTab({ url: '/pages/ledger/index' })
}

const onFabLongPress = () => {
  triggerHaptic('medium')
  triggerLedgerAction('voice')
}

onHide(() => {
  cancelQuickAiVoice()
})

onUnmounted(() => {
  quickVoiceRecorder?.destroy()
  quickVoiceRecorder = null
})

const openCardEditor = (card) => {
  const raw = layout.value.cards.find((c) => c.uid === card?.uid) || card
  editingCard.value = JSON.parse(JSON.stringify(raw))
  editingCardSlideIndex.value = cardSlideIndex(raw)
  previewingCard.value = null
  cardEditorVisible.value = true
}

const handleEditorSlideChange = ({ cardUid, index }) => {
  if (!cardUid || !Number.isFinite(Number(index))) return
  cardSlideIndexMap.value = { ...cardSlideIndexMap.value, [cardUid]: Math.max(0, Number(index)) }
}

const handlePreviewCard = (draftCard) => {
  previewingCard.value = draftCard ? { ...draftCard } : null
}

const handleCloseCardEditor = () => {
  cardEditorVisible.value = false
  previewingCard.value = null
}

const isSummarySlideForCurrentBook = (card) => {
  const sl = activeSummarySlide(card)
  if (!sl) return true
  if (sl.key === 'all') return false
  if (sl.bookId != null && activeBookId.value != null) {
    return String(sl.bookId) === String(activeBookId.value)
  }
  return true
}

const onCardTap = (card) => {
  if (dragIndex.value !== -1) return
  if (editMode.value) {
    clearLiveCardOverride()
    const nextUid = selectedCardUid.value === card.uid ? '' : card.uid
    selectedCardUid.value = nextUid
    if (nextUid) scrollCardIntoViewAboveDock(nextUid)
    return
  }
  if (Date.now() - cardJustSwipedAt < 260) return
  if (card.type === 'summary') {
    if (isSummarySlideForCurrentBook(card)) {
      goLedger()
    }
  } else if (card.type === 'recent') {
    goLedger()
  } else if (card.type === 'budget') {
    openBudgetModal(card)
  } else if (card.type === 'category') {
    openCategoryDrilldown(card)
  } else if (card.type === 'period') {
    uni.switchTab({ url: '/pages/statistics/index' })
  } else if (card.type === 'wallet') {
    const info = walletCardInfo(card)
    const wallets = Array.isArray(overview.value?.wallets) ? overview.value.wallets : []
    const fallbackWallet = wallets.find((w) => w && !w.archived) || wallets[0] || null
    const targetWalletId = info.walletId || fallbackWallet?.id || null
    const bId = activeBookId.value || ''
    if (targetWalletId) {
      uni.navigateTo({
        url: `/subpackages/manage/wallet/detail?id=${targetWalletId}&walletId=${targetWalletId}&bookId=${bId}`
      })
    } else {
      uni.navigateTo({
        url: `/subpackages/manage/wallet/detail?mode=create&bookId=${bId}`
      })
    }
  } else if (card.type === 'wish') {
    const sl = activeCardSlide(card)
    const bId = activeBookId.value || ''
    const query = [`bookId=${bId}`]
    if (sl?.walletId) query.push(`walletId=${sl.walletId}`)
    if (sl?.achieved) query.push('tab=collected')
    uni.navigateTo({
      url: `/subpackages/manage/wallet/wishes?${query.join('&')}`
    })
  } else if (card.type === 'calculator') {
    openCalculatorCard(card)
  }
}

// 拖拽排序（编辑模式下仅支持按住左上角手柄拖动，避免卡片正文长按引发页面滚动冲突；非编辑态长按卡片进入装扮）
const measureCards = () =>
  new Promise((resolve) => {
    const query = instance?.proxy ? uni.createSelectorQuery().in(instance.proxy) : uni.createSelectorQuery()
    query.selectAll('.bento-card').boundingClientRect()
    query.select('#ov-main-scroll').scrollOffset()
    query.select('#ov-main-scroll').boundingClientRect()
    query.exec((res) => {
      const rects = Array.isArray(res?.[0]) ? res[0] : []
      const scrollMeta = res?.[1]
      const scrollBox = res?.[2]
      if (scrollMeta) {
        if (Number.isFinite(Number(scrollMeta.scrollTop))) {
          lastScrollTopPx = Math.max(0, Number(scrollMeta.scrollTop))
        }
        if (Number(scrollMeta.scrollHeight) > 0) {
          lastScrollHeightPx = Number(scrollMeta.scrollHeight)
        }
      }
      if (scrollBox && Number(scrollBox.height) > 0) {
        ovScrollViewportHeightPx = Number(scrollBox.height)
      }
      resolve(rects.map((r) => ({ left: r.left, right: r.right, top: r.top, bottom: r.bottom })))
    })
  })

const stopDragAutoScroll = () => {
  if (dragAutoScrollTimer) {
    clearInterval(dragAutoScrollTimer)
    dragAutoScrollTimer = null
  }
  dragAutoScrollStepPx = 0
}

const hitTestDragTarget = (x, y) => {
  let hitIdx = -1
  for (let i = 0; i < cachedCardRects.length; i++) {
    const r = cachedCardRects[i]
    if (x >= r.left && x <= r.right && y >= r.top && y <= r.bottom) {
      hitIdx = i
      break
    }
  }
  if (hitIdx === -1 || hitIdx === dragOverIndex.value) {
    clearPendingDropTarget()
    return
  }
  if (hitIdx !== pendingDropTargetIdx) {
    clearPendingDropTarget()
    pendingDropTargetIdx = hitIdx
    pendingDropTargetTimer = setTimeout(() => {
      pendingDropTargetTimer = null
      if (dragIndex.value !== -1 && pendingDropTargetIdx === hitIdx && dragOverIndex.value !== hitIdx) {
        dragOverIndex.value = hitIdx
        triggerHaptic('light')
      }
      pendingDropTargetIdx = -1
    }, DRAG_TARGET_DEBOUNCE_MS)
  }
}

const updateDragEdgeAutoScroll = (y) => {
  if (dragIndex.value === -1) {
    stopDragAutoScroll()
    return
  }
  const topZone = statusBarHeight.value + navHeight.value + 92
  const bottomLimit = Math.min(windowHeightPx - 110, windowHeightPx - Math.max(84, Math.min(dockHeightPx.value, 220)) - 36)
  let step = 0
  if (y < topZone) {
    const ratio = Math.min(1, Math.max(0, (topZone - y) / 92))
    step = -(5 + Math.round(ratio * 11))
  } else if (y > bottomLimit) {
    const ratio = Math.min(1, Math.max(0, (y - bottomLimit) / 96))
    step = 5 + Math.round(ratio * 11)
  }
  dragAutoScrollStepPx = step
  if (step === 0) {
    stopDragAutoScroll()
    return
  }
  if (!dragAutoScrollTimer) {
    ovScrollAnimated.value = false
    resolveOvScrollNode()
    dragAutoScrollTimer = setInterval(() => {
      if (dragIndex.value === -1 || !dragAutoScrollStepPx) {
        stopDragAutoScroll()
        return
      }
      const maxScroll = lastScrollHeightPx > ovScrollViewportHeightPx
        ? Math.max(0, lastScrollHeightPx - ovScrollViewportHeightPx)
        : Math.max(0, lastScrollTopPx + 420)
      const nextTop = Math.max(0, Math.min(maxScroll, Math.round(lastScrollTopPx + dragAutoScrollStepPx)))
      const actualDelta = nextTop - lastScrollTopPx
      if (Math.abs(actualDelta) < 1) return
      lastScrollTopPx = nextTop
      scrollOverviewToTopDirect(nextTop)
      // 同步平移卡片坐标缓存，滚屏时实时命中下方/上方新露出的目标卡片
      for (let i = 0; i < cachedCardRects.length; i++) {
        cachedCardRects[i].top -= actualDelta
        cachedCardRects[i].bottom -= actualDelta
      }
      hitTestDragTarget(dragPointerX, dragPointerY)
    }, DRAG_EDGE_SCROLL_INTERVAL_MS)
  }
}

const clearPendingHandleDrag = () => {
  if (pendingHandleTimer) {
    clearTimeout(pendingHandleTimer)
    pendingHandleTimer = null
  }
  pendingHandleDrag = null
}

const startDragAt = async (idx, touch) => {
  const token = ++dragSessionToken
  // 立即同步进入拖拽态并锁定底层 scroll-view，避免等待异步测量期间手指滑动触发页面滚动
  isDragHandleTouching.value = true
  dragIndex.value = idx
  dragOverIndex.value = idx
  if (touch) {
    dragGhostX.value = Math.max(16, touch.clientX - 70)
    dragGhostY.value = Math.max(60, touch.clientY - 36)
  }
  triggerHaptic('medium')
  const rects = await measureCards()
  // 若松手发生在测量完成之前，直接丢弃本次测量结果
  if (token !== dragSessionToken || dragIndex.value !== idx) return
  cachedCardRects = rects
}

const selectCardFromHandle = (card) => {
  if (!editMode.value || dragIndex.value !== -1 || !card) return
  clearLiveCardOverride()
  selectedCardUid.value = card.uid
  scrollCardIntoViewAboveDock(card.uid)
}

const onDragHandleTouchStart = (idx, event) => {
  if (!editMode.value) return
  const touch = event?.touches?.[0] || event?.changedTouches?.[0]
  clearPendingHandleDrag()
  // 手指落到手柄上立刻锁定页面滚动，杜绝真机 iOS 在首帧 touchmove 时接管为页面滚动
  isDragHandleTouching.value = true
  pendingHandleDrag = {
    idx,
    startX: touch?.clientX || 0,
    startY: touch?.clientY || 0,
    touch,
    started: false
  }
  // 按住手柄 140ms 或拖动超过 6px 才激活拖拽，轻点不抖动、不误触发拖拽
  pendingHandleTimer = setTimeout(() => {
    if (pendingHandleDrag && !pendingHandleDrag.started) {
      pendingHandleDrag.started = true
      startDragAt(pendingHandleDrag.idx, pendingHandleDrag.touch)
    }
  }, 140)
}

const onDragHandleTouchMove = (event) => {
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
      startDragAt(pendingHandleDrag.idx, touch)
    }
  }
  if (dragIndex.value !== -1) {
    onGridTouchMove(event)
  }
}

const onDragHandleTouchEnd = () => {
  const wasPending = Boolean(pendingHandleDrag)
  clearPendingHandleDrag()
  isDragHandleTouching.value = false
  if (dragIndex.value !== -1) {
    onGridTouchEnd()
  } else if (wasPending) {
    // 取消可能仍在异步 measureCards 中的过期会话
    dragSessionToken++
  }
}

const onCardLongPress = (idx) => {
  const card = layout.value.cards[idx]
  if (!editMode.value) {
    editMode.value = true
    fabMenuOpen.value = false
    quickPadVisible.value = false
    selectedCardUid.value = card?.uid || ''
    triggerHaptic('medium')
    uni.showToast({ title: '已选中卡片，按住左上角手柄拖动或用下方装扮栏', icon: 'none' })
    return
  }
  // 编辑态下长按卡片不再触发拖拽（仅左上角拖拽手柄可拖动，避免与页面滚动手势冲突）
  if (card?.uid && selectedCardUid.value !== card.uid) {
    clearLiveCardOverride()
    selectedCardUid.value = card.uid
    scrollCardIntoViewAboveDock(card.uid)
  }
}

const clearPendingDropTarget = () => {
  if (pendingDropTargetTimer) {
    clearTimeout(pendingDropTargetTimer)
    pendingDropTargetTimer = null
  }
  pendingDropTargetIdx = -1
}

const onGridTouchMove = (event) => {
  if (dragIndex.value === -1) return
  const touch = event?.touches?.[0]
  if (!touch) return
  const now = Date.now()
  if (now - lastDragMoveAt < DRAG_MOVE_THROTTLE_MS) return
  lastDragMoveAt = now

  const x = touch.clientX
  const y = touch.clientY
  dragPointerX = x
  dragPointerY = y
  const nextX = Math.round(Math.max(12, x - 70))
  const nextY = Math.round(Math.max(54, y - 36))
  if (Math.abs(nextX - dragGhostX.value) >= 2 || Math.abs(nextY - dragGhostY.value) >= 2) {
    dragGhostX.value = nextX
    dragGhostY.value = nextY
  }

  updateDragEdgeAutoScroll(y)
  hitTestDragTarget(x, y)
}

const onGridTouchEnd = () => {
  clearPendingHandleDrag()
  stopDragAutoScroll()
  ovScrollAnimated.value = true
  const flushedTarget = pendingDropTargetIdx
  clearPendingDropTarget()
  lastDragMoveAt = 0
  isDragHandleTouching.value = false
  dragSessionToken++
  if (dragIndex.value === -1) return
  const from = dragIndex.value
  const to = flushedTarget >= 0 ? flushedTarget : dragOverIndex.value
  dragIndex.value = -1
  dragOverIndex.value = -1
  cachedCardRects = []
  if (from !== to && to >= 0) {
    pushUndoSnapshot()
    const reordered = reorderCards(layout.value.cards, from, to)
    persistHomeLayout({ ...layout.value, cards: reordered })
  }
}

// 卡片增删改查
const handleSaveCard = (updated) => {
  pushUndoSnapshot()
  const prev = layout.value.cards.find((c) => c.uid === updated.uid)
  const prevImgs = prev ? collectLayoutImageUrls({ cards: [prev] }) : []
  const nextCards = layout.value.cards.map((c) => (c.uid === updated.uid ? updated : c))
  const nextLayout = { ...layout.value, cards: nextCards }
  persistHomeLayout(nextLayout)
  // 回收被清除且不再被引用的旧图（含每张子页独立背景图）
  const nextAllImgs = new Set(collectLayoutImageUrls(nextLayout))
  for (const img of prevImgs) {
    if (!nextAllImgs.has(img) && !isImageReferencedBySavedThemes(img)) {
      deleteFromCloud(img)
    }
  }
  cardEditorVisible.value = false
  previewingCard.value = null
  uni.showToast({ title: '卡片已更新', icon: 'none' })
}

const handleDeleteCard = () => {
  if (!editingCard.value) return
  if (layout.value.cards.length <= 1) {
    uni.showToast({ title: '至少保留 1 张首页卡片哦', icon: 'none' })
    return
  }
  pushUndoSnapshot()
  const target = editingCard.value
  const targetImgs = collectLayoutImageUrls({ cards: [target] })
  const nextCards = layout.value.cards.filter((c) => c.uid !== target.uid)
  const nextLayout = { ...layout.value, cards: nextCards }
  persistHomeLayout(nextLayout)
  if (selectedCardUid.value === target.uid) selectedCardUid.value = ''
  const nextAllImgs = new Set(collectLayoutImageUrls(nextLayout))
  for (const img of targetImgs) {
    if (!nextAllImgs.has(img) && !isImageReferencedBySavedThemes(img)) {
      deleteFromCloud(img)
    }
  }
  cardEditorVisible.value = false
  previewingCard.value = null
}

const handleDuplicateCard = () => {
  if (!editingCard.value) return
  if (layout.value.cards.length >= 24) {
    uni.showToast({ title: '最多添加 24 张卡片', icon: 'none' })
    return
  }
  const src = editingCard.value
  const copy = createCardInstance(src.type, {
    span: src.span,
    bgColor: src.bgColor,
    bgOpacity: src.bgOpacity,
    bgImage: src.bgImage,
    bgFit: src.bgFit,
    bgMask: src.bgMask,
    textColor: src.textColor,
    slideStyles: JSON.parse(JSON.stringify(src.slideStyles || {})),
    cfg: JSON.parse(JSON.stringify(src.cfg || {}))
  })
  const idx = layout.value.cards.findIndex((c) => c.uid === src.uid)
  const nextCards = [...layout.value.cards]
  nextCards.splice(idx >= 0 ? idx + 1 : nextCards.length, 0, copy)
  persistHomeLayout({ ...layout.value, cards: nextCards })
  cardEditorVisible.value = false
  uni.showToast({ title: '已复制一张', icon: 'none' })
}

const handleMoveCard = (delta) => {
  if (!editingCard.value) return
  const idx = layout.value.cards.findIndex((c) => c.uid === editingCard.value.uid)
  const targetIdx = idx + delta
  if (idx < 0 || targetIdx < 0 || targetIdx >= layout.value.cards.length) return
  const reordered = reorderCards(layout.value.cards, idx, targetIdx)
  persistHomeLayout({ ...layout.value, cards: reordered })
}

const handleAddCard = (type) => {
  if (layout.value.cards.length >= 24) {
    uni.showToast({ title: '最多添加 24 张卡片', icon: 'none' })
    return
  }
  pushUndoSnapshot()
  const card = createCardInstance(type)
  persistHomeLayout({ ...layout.value, cards: [...layout.value.cards, card] })
  addSheetVisible.value = false
  selectedCardUid.value = card.uid
  scrollCardIntoViewAboveDock(card.uid)
  uni.showToast({ title: '已添加并选中，可直接原地调整', icon: 'none' })
}

const handleApplyTemplate = (templateKey) => {
  pushUndoSnapshot()
  const cards = buildTemplateCards(templateKey)
  persistHomeLayout({ ...layout.value, cards })
  selectedCardUid.value = ''
  addSheetVisible.value = false
  uni.showToast({ title: '已切换排布，点右上角可撤销', icon: 'none' })
}

const cleanupUnusedFabImage = (oldImg, nextLayout = layout.value) => {
  if (!oldImg) return
  const stillUsed = collectLayoutImageUrls(nextLayout).includes(oldImg)
  if (!stillUsed && !isImageReferencedBySavedThemes(oldImg)) {
    deleteFromCloud(oldImg)
  }
}

const handleChangeFabStyle = (fabStyle) => {
  persistHomeLayout({ ...layout.value, fabStyle })
}

const handleChangeFabIcon = (fabIcon) => {
  const oldImg = layout.value.fabImage
  const next = { ...layout.value, fabIcon, fabImage: '' }
  persistHomeLayout(next)
  if (oldImg) cleanupUnusedFabImage(oldImg, next)
}

const handleChangeFabImageFit = (fabImageFit) => {
  persistHomeLayout({ ...layout.value, fabImageFit: fabImageFit === 'sticker' ? 'sticker' : 'circle' })
}

const handleClearFabImage = () => {
  const oldImg = layout.value.fabImage
  const next = { ...layout.value, fabImage: '' }
  persistHomeLayout(next)
  if (oldImg) cleanupUnusedFabImage(oldImg, next)
  uni.showToast({ title: '已恢复默认图标', icon: 'none' })
}

const handlePickFabImage = () => {
  addSheetVisible.value = false
  const isPill = layout.value?.fabStyle === 'pill'
  chooseCardBackground({
    cardType: '__fab_icon__',
    cropWidth: isPill ? 520 : 320,
    cropHeight: isPill ? 220 : 320,
    onDirectSelected: (tempFilePath) => setCardBackground(tempFilePath, '__fab_icon__')
  })
}

// 卡片背景图选择 & 裁剪页回调（支持多页卡片按子页 slideKey 独立上传背景图）
const handlePickCardImage = (payloadCard, explicitSlideKey = '') => {
  const isWrapped = payloadCard && payloadCard.card && !payloadCard.uid
  const draftCard = isWrapped ? payloadCard.card : payloadCard
  if (!draftCard?.uid) return
  const storedRaw = layout.value.cards.find((c) => c.uid === draftCard.uid)
  const cardToSync = isWrapped ? draftCard : storedRaw || draftCard
  const slides = cardSlides(cardToSync)
  const resolvedSlideKey = String((isWrapped ? payloadCard.slideKey : explicitSlideKey) || (slides.length > 1 ? activeCardSlide(cardToSync)?.key : ''))
  if (isWrapped) {
    const nextCards = layout.value.cards.map((c) => (c.uid === draftCard.uid ? { ...draftCard } : c))
    layout.value = normalizeHomeLayout({ ...layout.value, cards: nextCards })
    editingCard.value = { ...draftCard }
  }
  const spanMeta = getSpanMeta(cardToSync.span)
  const targetToken = resolvedSlideKey ? `${cardToSync.uid}::${resolvedSlideKey}` : cardToSync.uid
  chooseCardBackground({
    cardType: targetToken,
    cropWidth: spanMeta.cropWidth || 480,
    cropHeight: spanMeta.cropHeight || 360,
    onDirectSelected: (tempFilePath, token) => setCardBackground(tempFilePath, token)
  })
}

// 为卡片追加一张相册叠加贴纸（最多 3 张，支持透明 PNG / GIF / 卡通图）
const handlePickCardSticker = (payloadCard) => {
  const rawCard = layout.value.cards.find((c) => c.uid === (payloadCard?.uid || selectedCardUid.value)) || selectedCard.value
  if (!rawCard?.uid) return
  const slides = cardSlides(rawCard)
  const resolvedSlideKey = slides.length > 1 ? String(activeCardSlide(rawCard)?.key || '') : ''
  const eff = resolveEffectiveSlideCard(rawCard, resolvedSlideKey) || rawCard
  const curStickers = Array.isArray(eff?.stickers) ? eff.stickers : []
  if (curStickers.length >= MAX_CARD_STICKERS) {
    uni.showToast({ title: `单张卡片最多叠加 ${MAX_CARD_STICKERS} 张贴纸`, icon: 'none' })
    return
  }
  const targetToken = `__sticker__::${rawCard.uid}::${resolvedSlideKey}`
  chooseCardBackground({
    cardType: targetToken,
    cropWidth: 360,
    cropHeight: 360,
    onDirectSelected: (tempFilePath, token) => setCardBackground(tempFilePath, token)
  })
}

const setCardBackground = async (tempFilePath, cardToken) => {
  if (!tempFilePath || !cardToken) return
  const rawToken = String(cardToken || '')
  if (rawToken === 'new-book-avatar') {
    let loadingClosed = false
    try {
      uni.showLoading({ title: '上传中...' })
      const oldDraft = newBookAvatarDraft.value
      const { fileID } = await uploadImageWithCompress(tempFilePath, {
        folder: 'book-avatars',
        slot: 'avatar',
        quality: 78,
        needCompress: true
      })
      newBookAvatarDraft.value = fileID
      if (oldDraft && oldDraft !== fileID) {
        deleteFromCloud(oldDraft).catch(() => {})
      }
      uni.hideLoading()
      loadingClosed = true
      uni.showToast({ title: '头像已上传', icon: 'success' })
    } catch (error) {
      console.error('上传新建账本头像失败', error)
      uni.hideLoading()
      loadingClosed = true
      uni.showToast({ title: '上传头像失败，请重试', icon: 'none' })
    } finally {
      if (!loadingClosed) uni.hideLoading()
    }
    return
  }
  if (rawToken.startsWith('book-avatar:')) {
    const targetBookId = rawToken.slice('book-avatar:'.length)
    const book = (books.value || []).find((b) => String(b.id) === targetBookId)
    if (!book) {
      uni.showToast({ title: '账本不存在，请刷新后重试', icon: 'none' })
      return
    }
    let loadingClosed = false
    try {
      uni.showLoading({ title: '上传中...' })
      const oldAvatar = book.avatar
      const { fileID } = await uploadImageWithCompress(tempFilePath, {
        folder: 'book-avatars',
        slot: 'avatar',
        quality: 78,
        needCompress: true
      })
      await api.ledger.updateBook(book.id, { avatar: fileID })
      const liveBook = (books.value || []).find((b) => String(b.id) === String(book.id)) || book
      liveBook.avatar = fileID
      if (oldAvatar && oldAvatar !== fileID) {
        deleteFromCloud(oldAvatar).catch(() => {})
      }
      uni.hideLoading()
      loadingClosed = true
      uni.showToast({ title: '账本头像已更新', icon: 'success' })
    } catch (error) {
      console.error('更新账本头像失败', error)
      uni.hideLoading()
      loadingClosed = true
      uni.showToast({ title: '更新头像失败，请重试', icon: 'none' })
    } finally {
      if (!loadingClosed) uni.hideLoading()
    }
    return
  }
  if (rawToken.startsWith('book:')) {
    const targetBookId = rawToken.slice('book:'.length)
    const book = (books.value || []).find((b) => String(b.id) === targetBookId)
    if (!book) {
      uni.showToast({ title: '账本不存在，请刷新后重试', icon: 'none' })
      return
    }
    let loadingClosed = false
    try {
      uni.showLoading({ title: '上传中...' })
      const { fileID } = await uploadImageWithCompress(tempFilePath, {
        folder: 'book-backgrounds',
        slot: 'book-cover',
        quality: 80,
        needCompress: true
      })
      const oldBg = book.storedBackground || book.background
      await api.ledger.updateBook(book.id, {
        background: fileID,
        enableBackground: true
      })
      const resolvedUrl = (await resolveCloudImageUrl(fileID, { slot: 'book-cover' })) || tempFilePath
      const liveBook = (books.value || []).find((b) => String(b.id) === String(book.id)) || book
      liveBook.storedBackground = fileID
      liveBook.background = resolvedUrl
      liveBook.enableBackground = true
      if (oldBg && oldBg !== fileID) {
        deleteFromCloud(oldBg).catch((err) => console.error('清理旧账本封面失败', err))
      }
      uni.hideLoading()
      loadingClosed = true
      uni.showToast({ title: '账本封面已更新', icon: 'success' })
    } catch (error) {
      console.error('更新账本封面失败', error)
      uni.hideLoading()
      loadingClosed = true
      uni.showToast({ title: '更新封面失败，请重试', icon: 'none' })
    } finally {
      if (!loadingClosed) uni.hideLoading()
    }
    return
  }
  if (cardToken === '__fab_icon__') {
    try {
      const isPill = layout.value?.fabStyle === 'pill'
      const uploadSlot = isPill ? 'home-span-6' : 'avatar'
      const uploaded = await uploadImageWithCompress(tempFilePath, {
        folder: 'home-card-backgrounds',
        slot: uploadSlot,
        needCompress: true
      })
      const fileID = uploaded?.fileID
      if (!fileID) return
      pushUndoSnapshot()
      const tempUrl = await resolveCloudImageUrl(fileID, { slot: uploadSlot })
      if (tempUrl) {
        cardImageUrlMap.value = { ...cardImageUrlMap.value, [fileID]: tempUrl }
      }
      const oldFab = layout.value.fabImage
      const isPngLike = /\.png$|\.webp$/i.test(String(tempFilePath).split('?')[0])
      const nextLayout = {
        ...layout.value,
        fabStyle: isPill ? 'pill' : 'circle',
        fabImage: fileID,
        fabImageFit: isPill ? 'circle' : layout.value.fabImage ? layout.value.fabImageFit : isPngLike ? 'sticker' : 'circle'
      }
      persistHomeLayout(nextLayout)
      if (oldFab && oldFab !== fileID) cleanupUnusedFabImage(oldFab, nextLayout)
      triggerHaptic('light')
      uni.showToast({ title: isPill ? '已换上药丸背景图 ✨' : '已换上自定义记账钮 ✨', icon: 'none' })
    } catch (_) {}
    return
  }
  if (String(cardToken).startsWith('__sticker__::')) {
    try {
      const rest = String(cardToken).slice('__sticker__::'.length)
      const sepIdx = rest.indexOf('::')
      const cardUid = sepIdx >= 0 ? rest.slice(0, sepIdx) : rest
      const slideKey = sepIdx >= 0 ? rest.slice(sepIdx + 2) : ''
      const targetCard = layout.value.cards.find((c) => c.uid === cardUid)
      if (!targetCard) return
      const slides = cardSlides(targetCard)
      const effTarget = resolveEffectiveSlideCard(targetCard, slideKey) || targetCard
      const curStickers = Array.isArray(effTarget?.stickers) ? effTarget.stickers : []
      if (curStickers.length >= MAX_CARD_STICKERS) {
        uni.showToast({ title: `单张卡片最多叠加 ${MAX_CARD_STICKERS} 张贴纸`, icon: 'none' })
        return
      }
      const uploaded = await uploadImageWithCompress(tempFilePath, {
        folder: 'home-card-backgrounds',
        slot: 'home-sticker',
        needCompress: true
      })
      const fileID = uploaded?.fileID
      if (!fileID) return
      pushUndoSnapshot()
      const tempUrl = await resolveCloudImageUrl(fileID, { slot: 'home-sticker' })
      if (tempUrl) {
        cardImageUrlMap.value = { ...cardImageUrlMap.value, [fileID]: tempUrl }
      }
      const anchor = pickNextStickerAnchor(curStickers)
      const nextSticker = {
        id: `st_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
        url: fileID,
        x: anchor.x,
        y: anchor.y,
        scale: 48,
        radius: 0,
        opacity: 100
      }
      const nextStickers = [...curStickers, nextSticker]
      const updatedCard = patchCardSlideStyle(targetCard, slideKey, { stickers: nextStickers }, slides.length)
      const nextCards = layout.value.cards.map((c) => (c.uid === cardUid ? updatedCard : c))
      persistHomeLayout({ ...layout.value, cards: nextCards })
      selectedCardUid.value = cardUid
      if (editingCard.value && editingCard.value.uid === cardUid) {
        editingCard.value = JSON.parse(JSON.stringify(updatedCard))
      }
      triggerHaptic('light')
      uni.showToast({ title: `已叠加第 ${nextStickers.length} 张贴纸 ✨`, icon: 'none' })
    } catch (_) {}
    return
  }
  try {
    const rawStr = String(cardToken)
    const sepIdx = rawStr.indexOf('::')
    const cardUid = sepIdx >= 0 ? rawStr.slice(0, sepIdx) : rawStr
    const slideKey = sepIdx >= 0 ? rawStr.slice(sepIdx + 2) : ''
    const targetCard = layout.value.cards.find((c) => c.uid === cardUid)
    if (!targetCard) return
    const slides = cardSlides(targetCard)
    const effTarget = resolveEffectiveSlideCard(targetCard, slideKey) || targetCard
    const isSticker = effTarget?.bgFit === 'sticker' || String(effTarget?.bgFit || '').startsWith('sticker')
    const slot = getHomeCardImageSlot(targetCard?.span, isSticker)
    const [uploaded, palette] = await Promise.all([
      uploadImageWithCompress(tempFilePath, {
        folder: 'home-card-backgrounds',
        slot,
        needCompress: true
      }),
      extractPaletteFromImagePath(tempFilePath).catch(() => null)
    ])
    const fileID = uploaded?.fileID
    if (!fileID) return
    pushUndoSnapshot()
    const tempUrl = await resolveCloudImageUrl(fileID, { slot })
    if (tempUrl) {
      cardImageUrlMap.value = { ...cardImageUrlMap.value, [fileID]: tempUrl }
    }
    const oldImg = effTarget?.bgImage || ''
    const updatedCard = patchCardSlideStyle(targetCard, slideKey, { bgImage: fileID }, slides.length)
    const nextCards = layout.value.cards.map((c) => (c.uid === cardUid ? updatedCard : c))
    const nextLayout = { ...layout.value, cards: nextCards }
    persistHomeLayout(nextLayout)
    selectedCardUid.value = cardUid
    if (editingCard.value && editingCard.value.uid === cardUid) {
      editingCard.value = JSON.parse(JSON.stringify(updatedCard))
    }
    if (palette) {
      extractedPalette.value = palette
      uni.showToast({ title: '换图成功，下方已自动提取配色 ✨', icon: 'none' })
    } else {
      uni.showToast({ title: slideKey && slides.length > 1 ? '当前页背景图已更换 ✨' : '卡片背景已更换', icon: 'none' })
    }
    if (oldImg && oldImg !== fileID) {
      const stillUsed = collectLayoutImageUrls(nextLayout).includes(oldImg) || isImageReferencedBySavedThemes(oldImg)
      if (!stillUsed) deleteFromCloud(oldImg)
    }
  } catch (_) {}
}

defineExpose({ setCardBackground, onCarouselSlideCommit })

onShareAppMessage((event) => {
  const invite = quickBookInviteLink.value
  if (
    event?.from === 'button' &&
    event?.target?.dataset?.bookInvite === '1' &&
    invite?.token &&
    Date.parse(invite.expiresAt) > Date.now()
  ) {
    trackEvent('invite_action', { page: 'overview', bookId: invite.bookId, props: { step: 'share', target: 'book' } })
    return {
      title: `邀请你加入「${invite.bookName || currentBook.value?.name || '共享账本'}」一起记账`,
      path: buildInviteSharePath(`/pages/ledgerInvite/index?token=${encodeURIComponent(invite.token)}`, { scene: 'book' })
    }
  }
  const ds = event?.target?.dataset || {}
  const packKey = ds.packKey || pendingUnlockPack.value?.key || activeOfficialThemeKey.value || ''
  const pack = packKey ? officialThemePreviews.value.find((p) => p.key === packKey) || getOfficialThemePackByKey(packKey) : null
  trackEvent('invite_action', {
    page: 'overview',
    props: { step: 'share', target: pack ? 'theme' : 'app', packKey: pack?.key || '' }
  })
  if (pack) {
    return {
      title: `送你一套「${pack.name}」记账首页，点开领同款 ✨`,
      path: buildInviteSharePath('/pages/overview/index', { scene: 'theme', packKey: pack.key }),
      imageUrl: pack.posterThumb || pack.posterUrl || ''
    }
  }
  return {
    title: '送你一张精品记账首页装扮券，点开搭出专属首页 ✨',
    path: buildInviteSharePath('/pages/overview/index', { scene: ds.shareScene || 'share' })
  }
})

onShareTimeline(() => ({
  title: '小脑瓜记账分账 · 搭出你的专属记账首页'
}))
</script>

<style lang="scss" scoped>
.ov-page {
  height: 100vh;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  background: var(--theme-bg, #f7f4ef);
  color: var(--theme-text-main, #2f4860);
  box-sizing: border-box;
}

.ov-scroll {
  flex: 1;
  height: 100%;
  min-height: 0;
  width: 100%;
  box-sizing: border-box;
}

.ov-page.is-drag-locked .ov-scroll,
.ov-page.is-drag-locked .bento-grid {
  touch-action: none;
}

.status-bar {
  width: 100%;
}

.ov-nav {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  width: 100%;
  padding-top: 4rpx;
  padding-bottom: 14rpx;
  padding-left: 24rpx;
  box-sizing: border-box;
}

.book-switcher {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  flex: 0 1 auto;
  min-width: 0;
  max-width: 100%;
  padding: 8rpx 18rpx 8rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.78));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.72));
  box-shadow: var(--theme-card-shadow, 0 4rpx 14rpx rgba(90, 124, 154, 0.08));
  box-sizing: border-box;
}

.book-name {
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.shared-pill {
  flex-shrink: 0;
  font-size: 19rpx;
  font-weight: 700;
  padding: 3rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
}

.nav-actions {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
}

.dress-pill {
  height: 60rpx;
  padding: 0 20rpx 0 14rpx;
  border-radius: 999rpx;
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.84));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.72));
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.08);
  box-sizing: border-box;
}

.dress-palette-ic {
  width: 34rpx;
  height: 34rpx;
  flex-shrink: 0;
}

.nav-pill {
  height: 60rpx;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6rpx;
  padding: 0 22rpx;
  border-radius: 999rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.08));
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.05);
  box-sizing: border-box;
}

.nav-pill.icon-pill {
  width: 60rpx;
  padding: 0;
}

.nav-pill.accent {
  background: var(--theme-accent, #ff6b9d);
  border-color: transparent;
}

.nav-pill.accent .nav-pill-txt {
  color: var(--theme-accent-text, #ffffff);
}

.nav-pill-txt {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
  white-space: nowrap;
}

.edit-strip {
  margin: 0 24rpx 14rpx;
  padding: 10rpx 12rpx 10rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.8));
  border: 1rpx dashed var(--theme-accent-solid, #ff6b9d);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}

.edit-strip-back {
  flex-shrink: 0;
  padding: 5rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  border: 1rpx solid var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-solid, #ff6b9d);
  font-size: 21rpx;
  font-weight: 800;
}

.edit-strip-txt {
  flex: 1;
  min-width: 0;
  font-size: 21rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #5a7c9a);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.save-theme-pill {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  border: 1rpx solid var(--theme-accent-solid, #ff6b9d);
}

.save-theme-pill-txt {
  font-size: 22rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff6b9d);
}

/* 存为主题轻弹窗 */
.save-theme-sheet {
  padding-bottom: calc(28rpx + env(safe-area-inset-bottom));
}

.ov-sheet-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}

.save-theme-preview {
  display: flex;
  align-items: center;
  gap: 18rpx;
  padding: 18rpx 20rpx;
  margin: 0 28rpx 20rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}

.stp-swatch {
  width: 72rpx;
  height: 72rpx;
  border-radius: 20rpx;
  position: relative;
  flex-shrink: 0;
  border: 2rpx solid rgba(255, 255, 255, 0.72);
  box-shadow: 0 6rpx 14rpx rgba(15, 23, 42, 0.14);
}

.stp-dot {
  position: absolute;
  right: 8rpx;
  bottom: 8rpx;
  width: 18rpx;
  height: 18rpx;
  border-radius: 50%;
  border: 2rpx solid #ffffff;
}

.stp-info {
  flex: 1;
  min-width: 0;
}

.stp-title {
  display: block;
  font-size: 27rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}

.stp-meta {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}

.stp-mode-seg {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12rpx;
  margin: 0 28rpx 20rpx;
}

.stp-mode-opt {
  padding: 14rpx 12rpx;
  border-radius: 16rpx;
  text-align: center;
  font-size: 23rpx;
  font-weight: 700;
  background: var(--theme-surface-soft, #f5f9fc);
  color: var(--theme-text-sub, #5a7c9a);
  border: 2rpx solid transparent;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.stp-mode-opt.active {
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-accent-solid, #ff6b9d);
  border-color: var(--theme-accent-solid, #ff6b9d);
}

.stp-field {
  margin: 0 28rpx 18rpx;
}

.stp-label {
  display: block;
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  margin-bottom: 10rpx;
}

.stp-input {
  width: 100%;
  height: 78rpx;
  padding: 0 22rpx;
  border-radius: 18rpx;
  background: var(--theme-input-bg, #f7fafd);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  color: var(--theme-text-main, #2f4860);
  font-size: 26rpx;
  font-weight: 600;
  box-sizing: border-box;
}

.stp-pack-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
  margin: 0 28rpx 24rpx;
  padding: 16rpx 18rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}

.stp-pack-copy {
  flex: 1;
  min-width: 0;
}

.stp-pack-title {
  display: block;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}

.stp-pack-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
}

.stp-pack-pill {
  flex-shrink: 0;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  font-size: 21rpx;
  font-weight: 700;
  background: rgba(148, 163, 184, 0.2);
  color: var(--theme-text-sub, #5a7c9a);
}

.stp-pack-pill.active {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}

.stp-footer {
  display: grid;
  grid-template-columns: 1fr 1.6fr;
  gap: 14rpx;
  padding: 0 28rpx;
}

.stp-btn {
  margin: 0;
  height: 82rpx;
  line-height: 82rpx;
  border-radius: 22rpx;
  font-size: 27rpx;
  font-weight: 700;
}

.stp-btn::after {
  border: none;
}

.stp-quota-warn {
  margin: 0 28rpx 18rpx;
  padding: 14rpx 18rpx;
  border-radius: 16rpx;
  background: rgba(245, 158, 11, 0.14);
  border: 1rpx solid rgba(245, 158, 11, 0.34);
  font-size: 21rpx;
  line-height: 1.5;
  font-weight: 600;
  color: #b45309;
}

.ov-page.theme-dark .stp-quota-warn {
  background: rgba(251, 191, 36, 0.16);
  color: #fbbf24;
}

.stp-expand-btn {
  margin: 12rpx 0 0;
  height: 62rpx;
  line-height: 62rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 23rpx;
  font-weight: 800;
}
.stp-expand-btn::after {
  border: none;
}

.ov-sheet-backdrop {
  position: absolute;
  inset: 0;
  z-index: 1;
}

.ov-unlock-sheet {
  position: relative;
  z-index: 2;
  padding: 28rpx 28rpx calc(32rpx + env(safe-area-inset-bottom));
}
.ov-unlock-hero {
  position: relative;
  height: 280rpx;
  border-radius: 24rpx;
  overflow: hidden;
  margin-bottom: 18rpx;
}
.ov-unlock-poster {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}
.ov-unlock-scrim {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.25) 0%, rgba(15, 23, 42, 0) 50%, rgba(15, 23, 42, 0.2) 100%);
}
.ov-unlock-badges {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16rpx;
}
.ov-unlock-cat {
  padding: 5rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.92);
  color: #1e293b;
  font-size: 20rpx;
  font-weight: 800;
}
.ov-unlock-lock {
  padding: 5rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.72);
  color: #ffffff;
  font-size: 20rpx;
  font-weight: 700;
}
.ov-unlock-title {
  display: block;
  font-size: 31rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.ov-unlock-sub {
  display: block;
  margin: 8rpx 0 22rpx;
  font-size: 22rpx;
  line-height: 1.5;
  color: var(--theme-text-muted, #7a93aa);
}
.ov-unlock-actions {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.ov-full-btn {
  width: 100%;
  margin: 0;
}
.ov-full-btn::after {
  border: none;
}
.ov-unlock-cancel {
  padding: 14rpx 0 6rpx;
  text-align: center;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
}

.stp-btn.secondary {
  background: var(--theme-surface-soft, #f5f9fc);
  color: var(--theme-text-sub, #5a7c9a);
}

.stp-btn.primary {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}

.edit-strip-txt {
  font-size: 20rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #5a7c9a);
}

/* 12 列自动密排 Bento Grid */
.bento-grid {
  padding: 4rpx 24rpx 20rpx;
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  grid-auto-rows: minmax(176rpx, auto);
  grid-auto-flow: dense;
  gap: 18rpx;
}

.bento-card {
  position: relative;
  border-radius: 28rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.94));
  border: 2rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.06));
  box-shadow: 0 8rpx 24rpx rgba(15, 23, 42, 0.05);
  overflow: hidden;
  box-sizing: border-box;
  transition:
    transform 0.16s ease,
    box-shadow 0.16s ease,
    border-color 0.16s ease;
}

.card-carousel-viewport {
  position: relative;
  width: 100%;
  height: 100%;
  border-radius: inherit;
  overflow: hidden;
  transform: translateZ(0);
}

.card-carousel-track {
  display: flex;
  flex-direction: row;
  align-items: stretch;
  width: 100%;
  height: 100%;
  min-height: 100%;
  transform: translate3d(0%, 0, 0) translate3d(0px, 0, 0);
  backface-visibility: hidden;
  -webkit-backface-visibility: hidden;
}

.card-carousel-track.slides-1 {
  width: 100%;
}
.card-carousel-track.slides-2 {
  width: 200%;
}
.card-carousel-track.slides-3 {
  width: 300%;
}
.card-carousel-track.slides-4 {
  width: 400%;
}
.card-carousel-track.slides-5 {
  width: 500%;
}
.card-carousel-track.slides-6 {
  width: 600%;
}
.card-carousel-track.slides-7 {
  width: 700%;
}
.card-carousel-track.slides-8 {
  width: 800%;
}
.card-carousel-track.slides-9 {
  width: 900%;
}
.card-carousel-track.slides-10 {
  width: 1000%;
}

.card-carousel-slide {
  position: relative;
  flex: 1 0 0%;
  width: 0;
  min-width: 0;
  box-sizing: border-box;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  isolation: isolate;
}

.card-carousel-slide.has-custom-text .cat-amt.income,
.card-carousel-slide.has-custom-text .cd-headline,
.card-carousel-slide.has-custom-text .cd-hero-num,
.card-carousel-slide.has-custom-text .bud-empty-cta,
.card-carousel-slide.has-custom-text .period-inc,
.card-carousel-slide.has-custom-text .period-exp,
.card-carousel-slide.has-custom-text .hwish-box,
.card-carousel-slide.has-custom-text .hwish-title,
.card-carousel-slide.has-custom-text .hwish-saved,
.card-carousel-slide.has-custom-text .hwish-wallet-tag,
.card-carousel-slide.has-custom-text .hwish-pct-badge:not(.achieved):not(.ready),
.card-carousel-slide.has-custom-text .hwish-save-pill:not(.fulfill) {
  color: inherit;
  text-shadow: 0 1rpx 4rpx rgba(0, 0, 0, 0.16);
}

.card-carousel-slide.has-custom-text .hwish-target,
.card-carousel-slide.has-custom-text .hwish-note {
  color: inherit;
  opacity: 0.86;
  text-shadow: 0 1rpx 4rpx rgba(0, 0, 0, 0.14);
}

.bento-card.span-3 {
  grid-column: span 3;
  grid-row: span 1;
}

.bento-card.span-4 {
  grid-column: span 4;
  grid-row: span 1;
}

.bento-card.span-6 {
  grid-column: span 6;
  grid-row: span 1;
}

.bento-card.span-6x2 {
  grid-column: span 6;
  grid-row: span 2;
}

.bento-card.span-12 {
  grid-column: span 12;
  grid-row: span 1;
}

.bento-card.span-12x2 {
  grid-column: span 12;
  grid-row: span 2;
}

.bento-card.editing-wiggle {
  border: 2rpx dashed var(--theme-card-border, rgba(148, 163, 184, 0.45));
}

.bento-card.is-selected {
  border: 2rpx solid var(--theme-accent-solid, #ff5c93);
  box-shadow:
    0 0 0 3rpx var(--theme-accent-solid, #ff5c93),
    0 12rpx 28rpx rgba(15, 23, 42, 0.14);
  z-index: 12;
}

.card-del-badge {
  pointer-events: auto;
  width: 38rpx;
  height: 38rpx;
  border-radius: 50%;
  background: rgba(15, 23, 42, 0.56);
  display: flex;
  align-items: center;
  justify-content: center;
}

.card-resize-badge {
  position: absolute;
  right: 10rpx;
  bottom: 10rpx;
  z-index: 14;
  display: inline-flex;
  align-items: center;
  gap: 5rpx;
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
  font-size: 20rpx;
  font-weight: 800;
  box-shadow: 0 6rpx 14rpx rgba(15, 23, 42, 0.18);
}

.cat-quick-plus {
  width: 36rpx;
  height: 36rpx;
  border-radius: 50%;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d6336c);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 26rpx;
  font-weight: 900;
  flex-shrink: 0;
}

.wal-quick-btn {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d6336c);
  font-size: 20rpx;
  font-weight: 800;
  flex-shrink: 0;
}

.bento-card.is-dragging {
  opacity: 0.42;
  transform: scale(0.96);
}

.bento-card.is-drop-target {
  transform: scale(1.02);
  box-shadow: 0 0 0 4rpx var(--theme-accent-solid, #ff6b9d);
}

.card-bg-cover {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  z-index: 0;
  transform-origin: center center;
}

.card-bg-mask {
  position: absolute;
  inset: 0;
  z-index: 1;
  pointer-events: none;
}

.card-sticker-stage {
  position: absolute;
  inset: 12rpx;
  z-index: 1;
  pointer-events: none;
}

.card-sticker-free {
  position: absolute;
  overflow: hidden;
  pointer-events: none;
}

.card-edit-bar {
  position: absolute;
  top: 10rpx;
  left: 10rpx;
  right: 10rpx;
  z-index: 8;
  display: flex;
  justify-content: space-between;
  align-items: center;
  pointer-events: none;
}

.card-drag-handle {
  position: relative;
  pointer-events: auto;
  width: 44rpx;
  height: 38rpx;
  border-radius: 12rpx;
  background: var(--theme-surface-soft, rgba(148, 163, 184, 0.16));
  border: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
  display: inline-flex;
  align-items: center;
  justify-content: center;
  touch-action: none;
}

.card-drag-handle::after {
  content: '';
  position: absolute;
  inset: -14rpx;
}

.card-drag-handle.selected {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff5c93);
}

.card-edit-badge {
  pointer-events: auto;
  width: 44rpx;
  height: 44rpx;
  border-radius: 50%;
  background: var(--theme-accent, #ff6b9d);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 4rpx 10rpx rgba(15, 23, 42, 0.18);
}

.card-inner {
  position: relative;
  z-index: 2;
  transform: translate3d(0, 0, 0);
  flex: 1;
  width: 100%;
  height: 100%;
  min-height: 176rpx;
  padding: 20rpx 20rpx;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.card-inner.has-mini-dots {
  padding-bottom: 30rpx;
}

.card-mini-dots {
  position: absolute;
  left: 50%;
  bottom: 10rpx;
  transform: translateX(-50%);
  z-index: 6;
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 4rpx 10rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.08);
}

.card-mini-dot {
  width: 8rpx;
  height: 8rpx;
  border-radius: 999rpx;
  background: rgba(148, 163, 184, 0.56);
  transition:
    width 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    background-color 0.24s ease;
}

.card-mini-dot.active {
  width: 20rpx;
  background: var(--theme-accent-solid, #ff6b9d);
}

.bento-card.span-3 .card-inner {
  padding: 16rpx 14rpx;
}

/* 装扮态为顶部手柄/删除钮留出专属通道，彻底避免压住卡片标题文字 */
.ov-page.is-editing .card-inner {
  padding-top: 56rpx;
}

.ov-page.is-editing .bento-card.span-3 .card-inner {
  padding-top: 52rpx;
}

.ov-page.is-editing .bento-card.is-selected .poster-stage {
  padding-bottom: 46rpx;
}

.card-text-box {
  width: 100%;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 8rpx;
}

.cat-box,
.wal-box {
  flex: 1;
}

.card-kicker {
  font-size: 23rpx;
  font-weight: 700;
  opacity: 0.78;
}

.card-title {
  font-size: 28rpx;
  font-weight: 800;
}

/* ① Summary */
.sum-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8rpx;
}

.sum-head-left {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sum-head-right {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  flex-shrink: 0;
}

/* ⑥-b 心愿单进度卡（左清右遮，支持半透明灰蒙层 / 磨砂去雾） */
.hwish-bg-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  z-index: 0;
}

.hwish-bg-fallback {
  position: absolute;
  inset: 0;
  z-index: 0;
  overflow: hidden;
}

.hwish-bg-fallback.grad-0 {
  background: linear-gradient(125deg, #2b264d 0%, #6d3d64 52%, #d87a68 100%);
}
.hwish-bg-fallback.grad-1 {
  background: linear-gradient(125deg, #16324f 0%, #2a6277 54%, #6db3a8 100%);
}
.hwish-bg-fallback.grad-2 {
  background: linear-gradient(125deg, #4b252c 0%, #9b4b4c 52%, #e6a16c 100%);
}
.hwish-bg-fallback.grad-3 {
  background: linear-gradient(125deg, #242947 0%, #4a4e7d 50%, #b57ba6 100%);
}

.hwish-orb {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.hwish-orb.orb-a {
  width: 220rpx;
  height: 220rpx;
  left: -40rpx;
  top: -70rpx;
  background: radial-gradient(circle, rgba(254, 240, 199, 0.56) 0%, rgba(254, 240, 199, 0) 70%);
}

.hwish-orb.orb-b {
  width: 260rpx;
  height: 260rpx;
  right: -30rpx;
  bottom: -80rpx;
  background: radial-gradient(circle, rgba(251, 146, 168, 0.42) 0%, rgba(251, 146, 168, 0) 72%);
}

.hwish-veil {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  z-index: 1;
  pointer-events: none;
  transition: left 0.36s cubic-bezier(0.22, 1, 0.36, 1);
}

.hwish-veil.is-gray {
  backdrop-filter: none;
  -webkit-backdrop-filter: none;
  background: rgba(24, 28, 36, 0.48);
}

.hwish-veil.is-frost {
  backdrop-filter: blur(12px) saturate(0.68) brightness(0.86);
  -webkit-backdrop-filter: blur(12px) saturate(0.68) brightness(0.86);
  background: linear-gradient(90deg, rgba(255, 255, 255, 0.24) 0%, rgba(255, 255, 255, 0.14) 100%);
}

.hwish-scrim {
  position: absolute;
  inset: 0;
  z-index: 1;
  pointer-events: none;
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.16) 0%, rgba(15, 23, 42, 0.06) 44%, rgba(15, 23, 42, 0.62) 100%);
}

.hwish-scrim.is-gray {
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.08) 0%, rgba(15, 23, 42, 0) 30%, rgba(15, 23, 42, 0) 64%, rgba(15, 23, 42, 0.44) 100%);
}

.hwish-scrim.achieved {
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.1) 0%, rgba(15, 23, 42, 0.04) 48%, rgba(15, 23, 42, 0.56) 100%);
}

.hwish-seam {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 3rpx;
  z-index: 1;
  pointer-events: none;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.14) 0%, rgba(255, 255, 255, 0.94) 48%, rgba(254, 243, 199, 0.96) 56%, rgba(255, 255, 255, 0.14) 100%);
  box-shadow: 0 0 18rpx 4rpx rgba(255, 245, 220, 0.52);
  transition: left 0.36s cubic-bezier(0.22, 1, 0.36, 1);
}

.hwish-seam.is-gray {
  width: 2rpx;
  background: rgba(255, 255, 255, 0.86);
  box-shadow: 0 0 10rpx rgba(255, 255, 255, 0.42);
}

.hwish-hairline {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 5rpx;
  background: rgba(255, 255, 255, 0.22);
  z-index: 3;
  pointer-events: none;
}

.hwish-hairline-fill {
  height: 100%;
  background: linear-gradient(90deg, rgba(255, 255, 255, 0.86) 0%, #fde68a 100%);
}

.hwish-hairline-fill.achieved {
  background: linear-gradient(90deg, #fcd34d 0%, #fef08a 50%, #f59e0b 100%);
}

.hwish-box {
  position: relative;
  z-index: 5;
  flex: 1;
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 8rpx;
  color: #ffffff;
}

.hwish-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12rpx;
}

.hwish-title-col {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}

.hwish-title-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
}

.hwish-title {
  font-size: 30rpx;
  font-weight: 800;
  color: #ffffff;
  line-height: 1.2;
  text-shadow: 0 2rpx 10rpx rgba(15, 23, 42, 0.48);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.hwish-wallet-tag {
  font-size: 18rpx;
  font-weight: 700;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.34);
  border: 1rpx solid rgba(255, 255, 255, 0.24);
  color: rgba(255, 255, 255, 0.94);
  flex-shrink: 0;
}

.hwish-note {
  font-size: 20rpx;
  color: rgba(255, 255, 255, 0.88);
  text-shadow: 0 2rpx 6rpx rgba(15, 23, 42, 0.42);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.hwish-pct-badge {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.46);
  border: 1rpx solid rgba(255, 255, 255, 0.28);
  font-size: 21rpx;
  font-weight: 800;
  color: #ffffff;
  font-variant-numeric: tabular-nums;
  flex-shrink: 0;
  line-height: 1.3;
}

.hwish-pct-badge.achieved,
.hwish-pct-badge.ready {
  background: linear-gradient(135deg, rgba(251, 191, 36, 0.94), rgba(245, 158, 11, 0.94));
  border-color: rgba(254, 243, 199, 0.82);
  color: #451a03;
}

.hwish-bottom {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 10rpx;
}

.hwish-money {
  display: flex;
  align-items: baseline;
  gap: 6rpx;
  min-width: 0;
  overflow: hidden;
}

.hwish-saved {
  font-size: 28rpx;
  font-weight: 800;
  color: #ffffff;
  font-variant-numeric: tabular-nums;
  text-shadow: 0 2rpx 8rpx rgba(15, 23, 42, 0.46);
  white-space: nowrap;
}

.hwish-target {
  font-size: 20rpx;
  font-weight: 600;
  color: rgba(255, 255, 255, 0.84);
  font-variant-numeric: tabular-nums;
  text-shadow: 0 2rpx 6rpx rgba(15, 23, 42, 0.4);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.hwish-save-pill {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.22);
  border: 1rpx solid rgba(255, 255, 255, 0.36);
  color: #ffffff;
  font-size: 20rpx;
  font-weight: 700;
  flex-shrink: 0;
  line-height: 1.2;
}
.hwish-save-pill.fulfill {
  background: linear-gradient(135deg, rgba(251, 191, 36, 0.94), rgba(245, 158, 11, 0.94));
  border-color: rgba(254, 243, 199, 0.82);
  color: #451a03;
  font-weight: 800;
}

.hwish-empty-foot {
  display: flex;
  align-items: center;
}

.hwish-box.compact .hwish-top {
  gap: 6rpx;
}

.hwish-box.compact .hwish-title {
  font-size: 24rpx;
}

.hwish-box.compact .hwish-pct-badge {
  padding: 2rpx 10rpx;
  font-size: 19rpx;
}

.hwish-box.compact .hwish-saved {
  font-size: 24rpx;
}

/* 心愿单半宽卡（span-6 / span-6x2）：金额改为两行叠放，配合紧凑 +攒 胶囊，彻底避免数字被 … 截断 */
.hwish-box.half .hwish-top {
  gap: 8rpx;
}
.hwish-box.half .hwish-title {
  font-size: 26rpx;
}
.hwish-box.half .hwish-pct-badge {
  padding: 3rpx 12rpx;
  font-size: 20rpx;
}
.hwish-box.half .hwish-bottom {
  align-items: flex-end;
  gap: 8rpx;
}
.hwish-box.half .hwish-money {
  flex: 1;
  min-width: 0;
  flex-direction: column;
  align-items: flex-start;
  gap: 2rpx;
}
.hwish-box.half .hwish-saved {
  font-size: 26rpx;
  line-height: 1.15;
}
.hwish-box.half .hwish-target {
  font-size: 19rpx;
  line-height: 1.15;
}
.hwish-box.half .hwish-save-pill {
  padding: 5rpx 12rpx;
  font-size: 19rpx;
}

/* ⑦ Calculator 分账计算器卡片 */
.calc-box {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 8rpx;
}

.calc-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8rpx;
}

.calc-title-wrap {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
  flex: 1;
}

.calc-avatar {
  font-size: 26rpx;
  line-height: 1;
  flex-shrink: 0;
}

.calc-name {
  font-size: 24rpx;
  font-weight: 800;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.calc-go-pill {
  flex-shrink: 0;
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d6336c);
  font-size: 20rpx;
  font-weight: 800;
}

.calc-mid {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8rpx;
}

.calc-amt {
  font-size: 32rpx;
  font-weight: 900;
  letter-spacing: -0.5rpx;
}

.calc-amt.empty-amt {
  font-size: 26rpx;
  opacity: 0.65;
}

.calc-status {
  padding: 3rpx 10rpx;
  border-radius: 999rpx;
  font-size: 18rpx;
  font-weight: 800;
  flex-shrink: 0;
}

.calc-status.warn {
  background: rgba(245, 158, 11, 0.16);
  color: #d97706;
}

.calc-status.ok {
  background: rgba(16, 185, 129, 0.14);
  color: var(--theme-inc-color, #059669);
}

.ov-page.theme-dark .calc-status.warn {
  background: rgba(251, 191, 36, 0.2);
  color: #fbbf24;
}

.ov-page.theme-dark .calc-status.ok {
  background: rgba(52, 211, 153, 0.2);
  color: var(--theme-inc-color, #34d399);
}

.calc-meta {
  font-size: 20rpx;
  opacity: 0.68;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.calc-empty {
  margin-top: auto;
}

/* 分账计算器半宽/窄卡防截断适配 */
.calc-box.half .calc-go-pill {
  padding: 3rpx 10rpx;
  font-size: 18rpx;
}
.calc-box.half .calc-mid,
.calc-box.compact .calc-mid {
  flex-wrap: wrap;
  row-gap: 4rpx;
  column-gap: 8rpx;
}
.calc-box.half .calc-amt {
  font-size: 28rpx;
  flex-shrink: 0;
}
.calc-box.compact .calc-amt {
  font-size: 24rpx;
  flex-shrink: 0;
}
.calc-box.compact .calc-name {
  font-size: 22rpx;
}

/* 单分类卡 / 荷包卡 / 预算卡 / 近期账单卡 半宽与窄卡防截断适配 */
.cat-box.compact .cat-quick-plus {
  width: 30rpx;
  height: 30rpx;
}
.cat-box.compact .cat-amt {
  font-size: 22rpx;
  white-space: nowrap;
}
.cat-box.half .cat-badge {
  width: 36rpx;
  height: 36rpx;
  border-radius: 10rpx;
}
.cat-box.half .cat-amt {
  flex-shrink: 0;
  white-space: nowrap;
}
.wal-box.half .wal-quick-btn {
  padding: 3rpx 12rpx;
  font-size: 19rpx;
}
.wal-box.half .wal-amt {
  font-size: 28rpx;
}
.bud-swipe-area.half .bud-head {
  flex-wrap: wrap;
  row-gap: 6rpx;
}
.bud-swipe-area.half .bud-main {
  gap: 14rpx;
  margin: 10rpx 0;
}
.bud-swipe-area.half .bud-ring {
  width: 112rpx;
  height: 112rpx;
}
.bud-swipe-area.half .bud-ring-pct {
  font-size: 24rpx;
}
.bud-swipe-area.half .bud-stat-num {
  font-size: 24rpx;
}
.rec-wrap.compact .rec-ic {
  display: none;
}
.rec-wrap.half .rec-ic {
  width: 42rpx;
  height: 42rpx;
  border-radius: 12rpx;
}
.rec-wrap.half .rec-row {
  gap: 10rpx;
}
.rec-wrap.half .rec-amt {
  font-size: 23rpx;
}

.rec-head-left {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
}

.rec-head-right {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
}

.rec-filter-tag {
  padding: 3rpx 12rpx;
  border-radius: 999rpx;
  background: rgba(148, 163, 184, 0.16);
  font-size: 19rpx;
  font-weight: 700;
  opacity: 0.82;
}

.eye-btn {
  padding: 4rpx;
  opacity: 0.8;
}

.sum-big {
  font-size: 52rpx;
  font-weight: 900;
  letter-spacing: -1rpx;
  line-height: 1.15;
  margin: 8rpx 0 10rpx;
}

.sum-big.compact {
  font-size: 32rpx;
}

.sum-big.half {
  font-size: 38rpx;
}

.sum-metrics {
  display: flex;
  flex-wrap: wrap;
  gap: 18rpx;
}

.sum-metric-item {
  display: inline-flex;
  align-items: baseline;
  gap: 6rpx;
}

.sum-metric-label {
  font-size: 21rpx;
  opacity: 0.68;
}

.sum-metric-val {
  font-size: 23rpx;
  font-weight: 700;
}

/* ② Budget */
.bud-swipe-area {
  width: 100%;
}

.bud-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}

.bud-book-bar {
  margin-top: 8rpx;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
}

.bud-book-pill {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  max-width: 68%;
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: rgba(148, 163, 184, 0.14);
  box-sizing: border-box;
}

.bud-book-dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  flex-shrink: 0;
  background: var(--theme-accent-solid, #ff6b9d);
}

.bud-book-dot.personal {
  background: #3b82f6;
}

.bud-book-dot.shared {
  background: #f59e0b;
}

.bud-book-dot.all {
  background: var(--theme-accent-solid, #ff6b9d);
}

.bud-book-txt {
  font-size: 20rpx;
  font-weight: 700;
  opacity: 0.84;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bud-pager {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  flex-shrink: 0;
}

.bud-pager-arrow {
  width: 30rpx;
  height: 30rpx;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  font-weight: 800;
  line-height: 1;
  background: rgba(148, 163, 184, 0.14);
  opacity: 0.82;
}

.bud-pager-arrow.disabled {
  opacity: 0.28;
}

.bud-pager-dots {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 0 4rpx;
}

.bud-pager-dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 999rpx;
  background: rgba(148, 163, 184, 0.36);
  transition:
    width 0.28s cubic-bezier(0.22, 1, 0.36, 1),
    background-color 0.24s ease;
}

.bud-pager-dot.active {
  width: 24rpx;
  background: var(--theme-accent-solid, #ff6b9d);
}

.bud-title-group {
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.bud-scope-seg {
  display: inline-flex;
  padding: 4rpx;
  border-radius: 999rpx;
  background: rgba(148, 163, 184, 0.16);
}

.bud-scope-opt {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  font-size: 20rpx;
  font-weight: 700;
  opacity: 0.75;
}

.bud-scope-opt.active {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  opacity: 1;
}

.bud-limit-btn {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(148, 163, 184, 0.12);
}

.bud-limit-txt {
  font-size: 24rpx;
  font-weight: 700;
}

.bud-main {
  display: flex;
  align-items: center;
  gap: 24rpx;
  margin: 14rpx 0;
}

.bud-main.compact {
  flex-direction: column;
  gap: 10rpx;
  margin: 8rpx 0;
}

.bud-ring {
  position: relative;
  width: 148rpx;
  height: 148rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.bud-main.compact .bud-ring,
.bud-ring.compact {
  width: 108rpx;
  height: 108rpx;
}

.bud-ring-svg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  display: block;
}

.bud-ring-center {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  line-height: 1;
}

.bud-ring-num-row {
  display: flex;
  align-items: baseline;
  justify-content: center;
}

.bud-ring-pct {
  font-size: 32rpx;
  font-weight: 800;
  letter-spacing: -1rpx;
  font-variant-numeric: tabular-nums;
}

.bud-ring-unit {
  font-size: 18rpx;
  font-weight: 700;
  margin-left: 2rpx;
  opacity: 0.85;
}

.bud-ring-sub {
  margin-top: 4rpx;
  font-size: 18rpx;
  font-weight: 600;
  opacity: 0.62;
  letter-spacing: 0.5rpx;
}

.bud-main.compact .bud-ring-pct,
.bud-ring.compact .bud-ring-pct {
  font-size: 24rpx;
}

.bud-main.compact .bud-ring-unit,
.bud-ring.compact .bud-ring-unit {
  font-size: 15rpx;
}

.bud-stats {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: space-around;
}

.bud-stat-col {
  text-align: center;
}

.bud-stat-num {
  display: block;
  font-size: 32rpx;
  font-weight: 800;
}

.bud-stat-label {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  opacity: 0.68;
}

.bud-stat-divider {
  width: 1rpx;
  height: 48rpx;
  background: var(--theme-divider, rgba(148, 163, 184, 0.26));
}

.bud-daily {
  padding-top: 14rpx;
  border-top: 1rpx dashed var(--theme-divider, rgba(148, 163, 184, 0.32));
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}

.bud-daily-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 22rpx;
}

.bud-dot-label {
  display: flex;
  align-items: center;
  gap: 10rpx;
  opacity: 0.78;
}

.bud-dot {
  width: 14rpx;
  height: 14rpx;
  border-radius: 50%;
}

.bud-dot.amber {
  background: var(--theme-accent-solid, #f59e0b);
  box-shadow: 0 0 8rpx var(--theme-badge-bg, rgba(245, 158, 11, 0.35));
}

.bud-dot.blue {
  background: var(--theme-inc-color, #16a34a);
  box-shadow: 0 0 8rpx rgba(74, 222, 128, 0.3);
}

.bud-daily-val {
  font-weight: 700;
}

.bud-empty {
  padding: 26rpx 0 12rpx;
  text-align: center;
}

.bud-empty-title {
  display: block;
  font-size: 25rpx;
  font-weight: 700;
  opacity: 0.76;
}

.bud-empty-cta {
  display: block;
  margin-top: 8rpx;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #ff6b9d);
}

/* ③ Period */
.period-nums {
  margin-top: auto;
  text-align: right;
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}

.period-inc {
  font-size: 22rpx;
  font-weight: 800;
  color: var(--theme-inc-color, #15803d);
}

.period-exp {
  font-size: 22rpx;
  font-weight: 800;
  color: #dc2626;
}

.period-inc.solo,
.period-exp.solo {
  font-size: 30rpx;
  line-height: 1.2;
}

.ov-page.theme-dark .card-carousel-slide:not(.has-custom-text) .period-exp {
  color: #fb7185;
}

/* ④ Category */
.cat-top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 4rpx;
}

.cat-name {
  font-size: 24rpx;
  font-weight: 800;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.cat-member {
  font-size: 18rpx;
  font-weight: 700;
  opacity: 0.72;
  flex-shrink: 0;
  margin-right: auto;
}

.cat-period {
  font-size: 18rpx;
  opacity: 0.62;
  flex-shrink: 0;
}

.cat-bottom {
  margin-top: auto;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 6rpx;
}

.cat-badge {
  width: 44rpx;
  height: 44rpx;
  border-radius: 14rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.cat-amt {
  font-size: 24rpx;
  font-weight: 900;
  margin-left: auto;
}

.cat-amt.income {
  color: var(--theme-inc-color, #15803d);
}

/* ⑤ Countdown */
.cd-stage {
  flex: 1;
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 0;
}

.cd-wrap {
  display: inline-flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  max-width: 100%;
  box-sizing: border-box;
}

.cd-wrap.has-backdrop {
  will-change: backdrop-filter;
}

.cd-wrap.is-tall {
  width: 100%;
  padding-top: 6rpx;
}

.cd-kicker {
  font-size: 21rpx;
  font-weight: 700;
  letter-spacing: 2rpx;
  opacity: 0.78;
}

.cd-hero-row {
  display: inline-flex;
  align-items: baseline;
  justify-content: center;
  gap: 4rpx;
  margin-top: 4rpx;
}

.cd-hero-num {
  font-size: 62rpx;
  font-weight: 900;
  line-height: 1.05;
  letter-spacing: -1rpx;
  font-variant-numeric: tabular-nums;
  color: var(--theme-accent-solid, #ff6b9d);
}

.cd-hero-unit {
  font-size: 24rpx;
  font-weight: 800;
  opacity: 0.86;
}

.cd-headline {
  font-size: 36rpx;
  font-weight: 900;
  line-height: 1.15;
  color: var(--theme-accent-solid, #ff6b9d);
}

.cd-headline.tall {
  margin-top: 6rpx;
  font-size: 46rpx;
}

.cd-sub {
  margin-top: 6rpx;
  font-size: 21rpx;
  font-weight: 700;
  opacity: 0.82;
}

.cd-milestone {
  margin-top: 8rpx;
  font-size: 19rpx;
  font-weight: 600;
  opacity: 0.72;
  letter-spacing: 0.4rpx;
}

/* ⑥ Wallet */
.wal-top {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 6rpx;
}

.wal-title {
  font-size: 23rpx;
  font-weight: 800;
  opacity: 0.86;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  flex: 1;
  min-width: 0;
}

.wal-sub {
  font-size: 19rpx;
  font-weight: 700;
  opacity: 0.66;
  white-space: nowrap;
  flex-shrink: 0;
}

.wal-bottom {
  margin-top: auto;
}

.wal-amt {
  display: block;
  font-size: 30rpx;
  font-weight: 900;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.wal-box.compact .wal-top {
  gap: 4rpx;
}

.wal-box.compact .wal-top.has-quick {
  flex-direction: column;
  align-items: flex-start;
  gap: 6rpx;
}

.wal-box.compact .wal-title {
  font-size: 24rpx;
  opacity: 1;
}

.wal-box.compact .wal-top.has-quick .wal-title {
  width: 100%;
  flex: none;
  font-size: 22rpx;
  line-height: 1.25;
}

.wal-box.compact .wal-sub {
  font-size: 18rpx;
  opacity: 0.62;
}

.wal-box.compact .wal-amt {
  font-size: 24rpx;
}

.wal-box.compact .wal-quick-btn {
  padding: 2rpx 12rpx;
  font-size: 18rpx;
  line-height: 1.35;
  flex-shrink: 0;
}

.wal-bar {
  margin-top: 8rpx;
  height: 8rpx;
  border-radius: 999rpx;
  background: rgba(148, 163, 184, 0.22);
  overflow: hidden;
}

.wal-bar-fill {
  height: 100%;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff6b9d);
}

/* ⑦ Recent */
.rec-wrap {
  flex: 1;
  width: 100%;
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
}

.rec-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12rpx;
}

.rec-more {
  font-size: 22rpx;
  font-weight: 700;
  opacity: 0.7;
}

.rec-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}

.rec-row {
  display: flex;
  align-items: center;
  gap: 14rpx;
}

.rec-ic {
  width: 56rpx;
  height: 56rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.rec-copy {
  flex: 1;
  min-width: 0;
}

.rec-name {
  display: block;
  font-size: 25rpx;
  font-weight: 700;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rec-meta {
  display: block;
  margin-top: 2rpx;
  font-size: 20rpx;
  opacity: 0.64;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rec-amt {
  flex-shrink: 0;
  font-size: 26rpx;
  font-weight: 800;
}

.rec-amt.exp {
  color: #dc2626;
}

.ov-page.theme-dark .card-carousel-slide:not(.has-custom-text) .rec-amt.exp {
  color: #fb7185;
}

.rec-amt.inc {
  color: var(--theme-inc-color, #15803d);
}

.rec-amt.is-excluded {
  opacity: 0.44;
  text-decoration: line-through;
}

.rec-name-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
}

.rec-exclude-tag {
  flex-shrink: 0;
  font-size: 18rpx;
  font-weight: 600;
  padding: 2rpx 8rpx;
  border-radius: 999rpx;
  background: rgba(148, 163, 184, 0.16);
  color: inherit;
  opacity: 0.76;
}

.rec-empty {
  padding: 26rpx 0;
  text-align: center;
  font-size: 23rpx;
  opacity: 0.62;
}

/* ⑧ Poster */
.poster-empty {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  opacity: 0.68;
}

.poster-empty-txt {
  font-size: 22rpx;
  font-weight: 700;
}

.poster-stage {
  flex: 1;
  width: 100%;
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
}

.poster-overlay {
  display: inline-flex;
  flex-direction: column;
  gap: 4rpx;
  max-width: 100%;
  box-sizing: border-box;
}

.poster-overlay.no-bg {
  backdrop-filter: none;
}

.poster-caption {
  font-size: 24rpx;
  font-weight: 800;
  color: #2f4860;
  line-height: 1.3;
  word-break: break-word;
}

.poster-sub {
  font-size: 19rpx;
  font-weight: 600;
  opacity: 0.85;
  line-height: 1.3;
  word-break: break-word;
}

/* 拖拽全屏手势捕获层 + 浮动指示标签 */
.drag-capture-layer {
  position: fixed;
  inset: 0;
  z-index: 1180;
  background: transparent;
}

.drag-ghost {
  position: fixed;
  left: 0;
  top: 0;
  z-index: 1200;
  pointer-events: none;
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 12rpx 22rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 24rpx;
  font-weight: 800;
  box-shadow: 0 10rpx 26rpx rgba(15, 23, 42, 0.22);
  will-change: transform;
}

.ov-bottom-spacer {
  height: 150rpx;
}

.ov-bottom-spacer.has-dock {
  height: 460rpx;
}

/* 悬浮记账入口 */
.fab-circle {
  position: fixed;
  right: 32rpx;
  bottom: 36rpx;
  z-index: 950;
  width: 108rpx;
  height: 108rpx;
  border-radius: 50%;
  background: var(--theme-accent, #ff6b9d);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 12rpx 30rpx rgba(15, 23, 42, 0.22);
  overflow: hidden;
  box-sizing: border-box;
  transition:
    transform 0.18s ease,
    background 0.18s ease,
    box-shadow 0.18s ease;
}

.fab-circle.is-open {
  width: 96rpx;
  height: 96rpx;
  right: 36rpx;
  bottom: 40rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx solid var(--theme-card-border, rgba(15, 23, 42, 0.08));
  box-shadow: 0 10rpx 28rpx rgba(15, 23, 42, 0.16);
}

.fab-circle.is-photo {
  background: #ffffff;
  border: 4rpx solid rgba(255, 255, 255, 0.94);
  box-shadow: 0 12rpx 30rpx rgba(15, 23, 42, 0.24);
}

.fab-circle.is-sticker {
  width: 120rpx;
  height: 120rpx;
  border-radius: 50%;
  background: transparent;
  box-shadow: none;
  overflow: visible;
}

.fab-circle.is-sticker::before {
  content: '';
  position: absolute;
  left: 6rpx;
  right: 6rpx;
  top: 12rpx;
  bottom: 0;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(15, 23, 42, 0.16) 0%, rgba(15, 23, 42, 0.06) 52%, rgba(15, 23, 42, 0) 74%);
  pointer-events: none;
  z-index: 0;
}

.fab-custom-img {
  position: relative;
  z-index: 1;
  width: 100%;
  height: 100%;
  display: block;
}

.fab-custom-img.circle {
  border-radius: 50%;
}

.fab-custom-img.sticker {
  filter: none;
}

.ov-ledger-sheets-host {
  position: relative;
  z-index: 1220;
}

.fab-pill {
  position: fixed;
  right: 28rpx;
  bottom: 36rpx;
  z-index: 950;
  height: 92rpx;
  padding: 0 18rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff6b9d);
  display: flex;
  align-items: center;
  gap: 14rpx;
  box-shadow: 0 12rpx 30rpx rgba(15, 23, 42, 0.22);
  overflow: hidden;
  box-sizing: border-box;
}

.fab-pill.has-bg {
  background: transparent;
  border: none;
}

.fab-pill-bg {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  left: 0;
  width: 100%;
  height: 100%;
  display: block;
  border-radius: 999rpx;
  z-index: 0;
}

.fab-pill-bg.is-sticker-bleed {
  top: -15%;
  right: auto;
  bottom: auto;
  left: -15%;
  width: 130%;
  height: 130%;
  border-radius: 0;
}

.fab-pill-scrim {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  left: 0;
  border-radius: 999rpx;
  z-index: 1;
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.22) 0%, rgba(15, 23, 42, 0.42) 100%);
  box-shadow: inset 0 0 0 1.5rpx rgba(255, 255, 255, 0.45);
  pointer-events: none;
}

.fab-pill-half {
  position: relative;
  z-index: 2;
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 8rpx 12rpx;
}

.fab-pill-txt {
  font-size: 25rpx;
  font-weight: 800;
  color: var(--theme-accent-text, #ffffff);
}

.fab-pill.has-bg .fab-pill-txt {
  color: #ffffff;
  text-shadow: 0 2rpx 8rpx rgba(15, 23, 42, 0.55);
}

.fab-pill-div {
  position: relative;
  z-index: 2;
  width: 2rpx;
  height: 36rpx;
  background: rgba(255, 255, 255, 0.35);
}

.fab-menu-layer {
  position: fixed;
  inset: 0;
  z-index: 940;
}

.fab-menu-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.28);
  backdrop-filter: blur(6px);
  -webkit-backdrop-filter: blur(6px);
}

.fab-menu-pop {
  position: fixed;
  right: 28rpx;
  bottom: 158rpx;
  z-index: 960;
  width: 520rpx;
  max-width: calc(100vw - 56rpx);
  border-radius: 34rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.94));
  border: 2rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.88));
  box-shadow:
    0 22rpx 56rpx rgba(15, 23, 42, 0.18),
    0 4rpx 14rpx rgba(15, 23, 42, 0.06);
  backdrop-filter: blur(22px);
  -webkit-backdrop-filter: blur(22px);
  overflow: hidden;
  box-sizing: border-box;
  transform-origin: right bottom;
  animation: fabMenuPopIn 0.2s cubic-bezier(0.22, 1, 0.36, 1);
}

.fab-menu-pop.is-dark {
  box-shadow:
    0 24rpx 60rpx rgba(0, 0, 0, 0.48),
    0 0 0 1rpx rgba(255, 255, 255, 0.08);
}

@keyframes fabMenuPopIn {
  from {
    opacity: 0;
    transform: translateY(16rpx) scale(0.94);
  }
  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}

/* 顶部极轻的主题柔光晕染，让卡片与当前主题背景无缝呼应 */
.fab-menu-tint {
  position: absolute;
  left: 0;
  right: 0;
  top: 0;
  height: 150rpx;
  background: var(--theme-bg, transparent);
  opacity: 0.32;
  pointer-events: none;
  z-index: 0;
  mask-image: linear-gradient(180deg, rgba(0, 0, 0, 1) 0%, rgba(0, 0, 0, 0) 100%);
  -webkit-mask-image: linear-gradient(180deg, rgba(0, 0, 0, 1) 0%, rgba(0, 0, 0, 0) 100%);
}

.fab-menu-inner {
  position: relative;
  z-index: 1;
  padding: 22rpx 22rpx 24rpx;
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}

.fab-menu-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding: 0 4rpx;
}

.fab-head-left {
  display: flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
}

.fab-head-sticker {
  width: 48rpx;
  height: 48rpx;
  flex-shrink: 0;
}

.fab-head-sticker.circle {
  border-radius: 50%;
  border: 2rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.9));
}

.fab-head-sticker.sticker {
  filter: none;
}

.fab-head-badge {
  width: 44rpx;
  height: 44rpx;
  border-radius: 14rpx;
  background: var(--theme-badge-bg, #fff0f6);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.fab-head-title {
  font-size: 27rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  letter-spacing: 0.5rpx;
}

.fab-book-pill {
  max-width: 210rpx;
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  flex-shrink: 0;
}

.fab-book-pill-txt {
  display: block;
  font-size: 20rpx;
  font-weight: 700;
  color: var(--theme-badge-text, #ff5c93);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.fab-hero-btn {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 20rpx 20rpx 20rpx 18rpx;
  border-radius: 24rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff6b9d 0%, #ff9ab8 100%));
  box-shadow: 0 10rpx 24rpx rgba(15, 23, 42, 0.14);
  transition:
    transform 0.14s ease,
    opacity 0.14s ease;
}

.fab-hero-btn:active {
  transform: scale(0.98);
  opacity: 0.94;
}

.fab-hero-orb {
  width: 68rpx;
  height: 68rpx;
  border-radius: 22rpx;
  background: rgba(255, 255, 255, 0.22);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  overflow: hidden;
  box-sizing: border-box;
}

.fab-hero-orb.has-theme-img {
  padding: 6rpx;
  background: rgba(255, 255, 255, 0.9);
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.12);
}

.fab-hero-img {
  width: 100%;
  height: 100%;
  display: block;
}

.fab-hero-btn.on-light-accent .fab-hero-orb {
  background: rgba(15, 23, 42, 0.1);
}

.fab-hero-btn.on-light-accent .fab-hero-orb.has-theme-img {
  background: rgba(15, 23, 42, 0.24);
}

.fab-hero-copy {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}

.fab-hero-title {
  font-size: 29rpx;
  font-weight: 800;
  color: var(--theme-accent-text, #ffffff);
  line-height: 1.2;
}

.fab-hero-sub {
  font-size: 20rpx;
  font-weight: 600;
  color: var(--theme-accent-text, #ffffff);
  opacity: 0.84;
  line-height: 1.25;
}

.fab-hero-arrow {
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.18);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.fab-hero-btn.on-light-accent .fab-hero-arrow {
  background: rgba(15, 23, 42, 0.08);
}

.fab-menu-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12rpx;
}

.fab-tile {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 18rpx 8rpx 16rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f7fafd);
  border: 1.5rpx solid var(--theme-divider, rgba(15, 23, 42, 0.06));
  transition:
    transform 0.14s ease,
    background 0.14s ease;
}

.fab-tile:active {
  transform: scale(0.95);
  background: var(--theme-badge-bg, #fff0f6);
}

.fab-tile-ic {
  width: 60rpx;
  height: 60rpx;
  border-radius: 20rpx;
  background: var(--theme-badge-bg, #fff0f6);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 10rpx;
  overflow: hidden;
  box-sizing: border-box;
}

.fab-tile-ic.has-theme-img {
  width: 72rpx;
  height: 72rpx;
  padding: 0;
  border-radius: 22rpx;
  background: transparent;
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.08);
}

.fab-tile-img {
  width: 100%;
  height: 100%;
  display: block;
  border-radius: 22rpx;
}

.fab-tile-img.circle {
  border-radius: 50%;
}

.fab-tile-title {
  font-size: 23rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  line-height: 1.25;
}

.fab-tile-sub {
  margin-top: 4rpx;
  font-size: 18rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.2;
}

/* 预算圆环状态小标签提示色（偏高柔和琥珀、超支警示红；大百分比与圆环主体始终贴合主题色） */
.bud-ring-sub.is-warn {
  opacity: 0.96;
  color: #d97706;
}
.ov-page.theme-dark .bud-ring-sub.is-warn {
  color: #fbbf24;
}
.bud-ring-sub.is-exceeded {
  opacity: 0.96;
  color: #dc2626;
}
.ov-page.theme-dark .bud-ring-sub.is-exceeded {
  color: #fb7185;
}

/* ==================== 卡片九宫格文字位置 & 上下吸附（全 10 类卡片统一响应，置于样式表末尾保证优先级） ==================== */
.card-carousel-slide.tv-default .card-text-box,
.card-carousel-slide.tv-default .bud-swipe-area,
.card-carousel-slide.tv-default .rec-wrap {
  flex: 1;
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}
.card-carousel-slide.tv-default .cd-wrap,
.card-carousel-slide.tv-default .poster-overlay {
  flex: 1;
  width: 100%;
  justify-content: space-between;
}

.card-carousel-slide.tv-top .card-text-box,
.card-carousel-slide.tv-middle .card-text-box,
.card-carousel-slide.tv-bottom .card-text-box,
.card-carousel-slide.tv-top .bud-swipe-area,
.card-carousel-slide.tv-middle .bud-swipe-area,
.card-carousel-slide.tv-bottom .bud-swipe-area,
.card-carousel-slide.tv-top .cat-box,
.card-carousel-slide.tv-middle .cat-box,
.card-carousel-slide.tv-bottom .cat-box,
.card-carousel-slide.tv-top .wal-box,
.card-carousel-slide.tv-middle .wal-box,
.card-carousel-slide.tv-bottom .wal-box,
.card-carousel-slide.tv-top .hwish-box,
.card-carousel-slide.tv-middle .hwish-box,
.card-carousel-slide.tv-bottom .hwish-box,
.card-carousel-slide.tv-top .calc-box,
.card-carousel-slide.tv-middle .calc-box,
.card-carousel-slide.tv-bottom .calc-box,
.card-carousel-slide.tv-top .rec-wrap,
.card-carousel-slide.tv-middle .rec-wrap,
.card-carousel-slide.tv-bottom .rec-wrap {
  flex: 0 0 auto;
  height: auto;
}

.card-carousel-slide.tv-top .cat-bottom,
.card-carousel-slide.tv-middle .cat-bottom,
.card-carousel-slide.tv-bottom .cat-bottom,
.card-carousel-slide.tv-top .wal-bottom,
.card-carousel-slide.tv-middle .wal-bottom,
.card-carousel-slide.tv-bottom .wal-bottom,
.card-carousel-slide.tv-top .hwish-bottom,
.card-carousel-slide.tv-middle .hwish-bottom,
.card-carousel-slide.tv-bottom .hwish-bottom,
.card-carousel-slide.tv-top .hwish-empty-foot,
.card-carousel-slide.tv-middle .hwish-empty-foot,
.card-carousel-slide.tv-bottom .hwish-empty-foot,
.card-carousel-slide.tv-top .period-nums,
.card-carousel-slide.tv-middle .period-nums,
.card-carousel-slide.tv-bottom .period-nums,
.card-carousel-slide.tv-top .calc-empty,
.card-carousel-slide.tv-middle .calc-empty,
.card-carousel-slide.tv-bottom .calc-empty {
  margin-top: 8rpx;
}

/* 水平对齐：收支核心卡 / 周期卡 / 单分类 / 荷包 / 分账计算器 */
.card-carousel-slide.ta-center .sum-metrics {
  justify-content: center;
}
.card-carousel-slide.ta-right .sum-metrics {
  justify-content: flex-end;
}
.card-carousel-slide:not(.tv-default).ta-left .period-nums {
  text-align: left;
  align-items: flex-start;
}
.card-carousel-slide.ta-center .period-nums {
  text-align: center;
  align-items: center;
}
.card-carousel-slide.ta-right .period-nums {
  text-align: right;
  align-items: flex-end;
}
.card-carousel-slide:not(.tv-default).ta-left .cat-bottom {
  justify-content: flex-start;
}
.card-carousel-slide:not(.tv-default).ta-left .cat-amt {
  margin-left: 0;
  margin-right: auto;
}
.card-carousel-slide.ta-center .cat-top,
.card-carousel-slide.ta-center .cat-bottom {
  justify-content: center;
}
.card-carousel-slide.ta-center .cat-amt {
  margin-left: 0;
}
.card-carousel-slide.ta-center .wal-top,
.card-carousel-slide.ta-center .wal-bottom {
  justify-content: center;
  text-align: center;
}
.card-carousel-slide.ta-right .wal-top,
.card-carousel-slide.ta-right .wal-bottom {
  justify-content: flex-end;
  text-align: right;
}

/* 水平对齐：心愿单进度卡 */
.card-carousel-slide.ta-center .hwish-top {
  justify-content: center;
  align-items: center;
}
.card-carousel-slide.ta-center .hwish-title-col {
  flex: 0 1 auto;
  align-items: center;
  text-align: center;
}
.card-carousel-slide.ta-center .hwish-title-row,
.card-carousel-slide.ta-center .hwish-bottom,
.card-carousel-slide.ta-center .hwish-money,
.card-carousel-slide.ta-center .hwish-empty-foot {
  justify-content: center;
  text-align: center;
}
.card-carousel-slide.ta-center .hwish-box.half .hwish-money {
  align-items: center;
}
.card-carousel-slide.ta-right .hwish-top {
  justify-content: flex-end;
  align-items: center;
}
.card-carousel-slide.ta-right .hwish-title-col {
  flex: 0 1 auto;
  align-items: flex-end;
  text-align: right;
}
.card-carousel-slide.ta-right .hwish-title-row,
.card-carousel-slide.ta-right .hwish-bottom,
.card-carousel-slide.ta-right .hwish-money,
.card-carousel-slide.ta-right .hwish-empty-foot {
  justify-content: flex-end;
  text-align: right;
}
.card-carousel-slide.ta-right .hwish-box.half .hwish-money {
  align-items: flex-end;
}

/* 水平对齐：预算卡片（左环右数 / 居中平衡 / 右环左数 + 数值与空态对齐；未调位置时保留经典居中数值） */
.card-carousel-slide:not(.tv-default).ta-left .bud-stat-col,
.card-carousel-slide:not(.tv-default).ta-left .bud-empty {
  text-align: left;
}
.card-carousel-slide.ta-center .bud-head {
  justify-content: center;
}
.card-carousel-slide.ta-center .bud-book-bar {
  justify-content: center;
}
.card-carousel-slide.ta-center .bud-main {
  justify-content: center;
}
.card-carousel-slide.ta-center .bud-stats {
  flex: 0 1 auto;
  gap: 28rpx;
}
.card-carousel-slide.ta-center .bud-stat-col,
.card-carousel-slide.ta-center .bud-empty {
  text-align: center;
}
.card-carousel-slide.ta-right .bud-head {
  flex-direction: row-reverse;
}
.card-carousel-slide.ta-right .bud-book-bar {
  flex-direction: row-reverse;
}
.card-carousel-slide.ta-right .bud-main {
  flex-direction: row-reverse;
}
.card-carousel-slide.ta-right .bud-stat-col,
.card-carousel-slide.ta-right .bud-empty {
  text-align: right;
}

/* ==================== 卡片字号缩放档位（全 9 类卡片完整覆盖，置于样式表末尾不被基础/compact 规则覆盖） ==================== */
/* ① 收支核心卡 */
.card-carousel-slide.fs-sm .sum-big {
  font-size: 42rpx;
}
.card-carousel-slide.fs-lg .sum-big {
  font-size: 62rpx;
}
.card-carousel-slide.fs-xl .sum-big {
  font-size: 72rpx;
}
.card-carousel-slide.fs-sm .sum-big.half {
  font-size: 32rpx;
}
.card-carousel-slide.fs-lg .sum-big.half {
  font-size: 46rpx;
}
.card-carousel-slide.fs-xl .sum-big.half {
  font-size: 54rpx;
}
.card-carousel-slide.fs-sm .sum-big.compact {
  font-size: 26rpx;
}
.card-carousel-slide.fs-lg .sum-big.compact {
  font-size: 38rpx;
}
.card-carousel-slide.fs-xl .sum-big.compact {
  font-size: 44rpx;
}
.card-carousel-slide.fs-sm .sum-metric-label {
  font-size: 18rpx;
}
.card-carousel-slide.fs-lg .sum-metric-label {
  font-size: 25rpx;
}
.card-carousel-slide.fs-xl .sum-metric-label {
  font-size: 29rpx;
}
.card-carousel-slide.fs-sm .sum-metric-val {
  font-size: 20rpx;
}
.card-carousel-slide.fs-lg .sum-metric-val {
  font-size: 27rpx;
}
.card-carousel-slide.fs-xl .sum-metric-val {
  font-size: 32rpx;
}

/* 通用卡片标题 / 小标题 */
.card-carousel-slide.fs-sm .card-kicker {
  font-size: 19rpx;
}
.card-carousel-slide.fs-lg .card-kicker {
  font-size: 27rpx;
}
.card-carousel-slide.fs-xl .card-kicker {
  font-size: 32rpx;
}
.card-carousel-slide.fs-sm .card-title {
  font-size: 24rpx;
}
.card-carousel-slide.fs-lg .card-title {
  font-size: 33rpx;
}
.card-carousel-slide.fs-xl .card-title {
  font-size: 38rpx;
}

/* ② 预算卡 */
.card-carousel-slide.fs-sm .bud-limit-txt {
  font-size: 20rpx;
}
.card-carousel-slide.fs-lg .bud-limit-txt {
  font-size: 28rpx;
}
.card-carousel-slide.fs-xl .bud-limit-txt {
  font-size: 32rpx;
}
.card-carousel-slide.fs-sm .bud-book-txt {
  font-size: 18rpx;
}
.card-carousel-slide.fs-lg .bud-book-txt {
  font-size: 24rpx;
}
.card-carousel-slide.fs-xl .bud-book-txt {
  font-size: 27rpx;
}
.card-carousel-slide.fs-sm .bud-ring-pct {
  font-size: 26rpx;
}
.card-carousel-slide.fs-lg .bud-ring-pct {
  font-size: 38rpx;
}
.card-carousel-slide.fs-xl .bud-ring-pct {
  font-size: 42rpx;
}
.card-carousel-slide.fs-sm .bud-main.compact .bud-ring-pct,
.card-carousel-slide.fs-sm .bud-ring.compact .bud-ring-pct {
  font-size: 20rpx;
}
.card-carousel-slide.fs-lg .bud-main.compact .bud-ring-pct,
.card-carousel-slide.fs-lg .bud-ring.compact .bud-ring-pct {
  font-size: 28rpx;
}
.card-carousel-slide.fs-xl .bud-main.compact .bud-ring-pct,
.card-carousel-slide.fs-xl .bud-ring.compact .bud-ring-pct {
  font-size: 32rpx;
}
.card-carousel-slide.fs-sm .bud-ring-unit,
.card-carousel-slide.fs-sm .bud-ring-sub {
  font-size: 16rpx;
}
.card-carousel-slide.fs-lg .bud-ring-unit,
.card-carousel-slide.fs-lg .bud-ring-sub {
  font-size: 21rpx;
}
.card-carousel-slide.fs-xl .bud-ring-unit,
.card-carousel-slide.fs-xl .bud-ring-sub {
  font-size: 24rpx;
}
.card-carousel-slide.fs-sm .bud-stat-num {
  font-size: 26rpx;
}
.card-carousel-slide.fs-lg .bud-stat-num {
  font-size: 38rpx;
}
.card-carousel-slide.fs-xl .bud-stat-num {
  font-size: 44rpx;
}
.card-carousel-slide.fs-sm .bud-stat-label {
  font-size: 18rpx;
}
.card-carousel-slide.fs-lg .bud-stat-label {
  font-size: 25rpx;
}
.card-carousel-slide.fs-xl .bud-stat-label {
  font-size: 28rpx;
}
.card-carousel-slide.fs-sm .bud-daily-row {
  font-size: 19rpx;
}
.card-carousel-slide.fs-lg .bud-daily-row {
  font-size: 26rpx;
}
.card-carousel-slide.fs-xl .bud-daily-row {
  font-size: 30rpx;
}
.card-carousel-slide.fs-sm .bud-empty-title {
  font-size: 21rpx;
}
.card-carousel-slide.fs-lg .bud-empty-title {
  font-size: 30rpx;
}
.card-carousel-slide.fs-xl .bud-empty-title {
  font-size: 34rpx;
}
.card-carousel-slide.fs-sm .bud-empty-cta {
  font-size: 19rpx;
}
.card-carousel-slide.fs-lg .bud-empty-cta {
  font-size: 26rpx;
}
.card-carousel-slide.fs-xl .bud-empty-cta {
  font-size: 29rpx;
}

/* ③ 周期收支卡 */
.card-carousel-slide.fs-sm .period-inc,
.card-carousel-slide.fs-sm .period-exp {
  font-size: 19rpx;
}
.card-carousel-slide.fs-sm .period-inc.solo,
.card-carousel-slide.fs-sm .period-exp.solo {
  font-size: 25rpx;
}
.card-carousel-slide.fs-lg .period-inc,
.card-carousel-slide.fs-lg .period-exp {
  font-size: 28rpx;
}
.card-carousel-slide.fs-lg .period-inc.solo,
.card-carousel-slide.fs-lg .period-exp.solo {
  font-size: 36rpx;
}
.card-carousel-slide.fs-xl .period-inc,
.card-carousel-slide.fs-xl .period-exp {
  font-size: 34rpx;
}
.card-carousel-slide.fs-xl .period-inc.solo,
.card-carousel-slide.fs-xl .period-exp.solo {
  font-size: 42rpx;
}

/* ④ 单分类收支卡 */
.card-carousel-slide.fs-sm .cat-name {
  font-size: 20rpx;
}
.card-carousel-slide.fs-lg .cat-name {
  font-size: 29rpx;
}
.card-carousel-slide.fs-xl .cat-name {
  font-size: 34rpx;
}
.card-carousel-slide.fs-sm .cat-period,
.card-carousel-slide.fs-sm .cat-member {
  font-size: 16rpx;
}
.card-carousel-slide.fs-lg .cat-period,
.card-carousel-slide.fs-lg .cat-member {
  font-size: 21rpx;
}
.card-carousel-slide.fs-xl .cat-period,
.card-carousel-slide.fs-xl .cat-member {
  font-size: 24rpx;
}
.card-carousel-slide.fs-sm .cat-amt {
  font-size: 20rpx;
}
.card-carousel-slide.fs-lg .cat-amt {
  font-size: 32rpx;
}
.card-carousel-slide.fs-xl .cat-amt {
  font-size: 38rpx;
}

/* ⑤ 倒计时 / 坚持记账卡（含大方块 is-tall） */
.card-carousel-slide.fs-sm .cd-headline {
  font-size: 30rpx;
}
.card-carousel-slide.fs-lg .cd-headline {
  font-size: 44rpx;
}
.card-carousel-slide.fs-xl .cd-headline {
  font-size: 52rpx;
}
.card-carousel-slide.fs-sm .cd-headline.tall {
  font-size: 38rpx;
}
.card-carousel-slide.fs-lg .cd-headline.tall {
  font-size: 54rpx;
}
.card-carousel-slide.fs-xl .cd-headline.tall {
  font-size: 64rpx;
}
.card-carousel-slide.fs-sm .cd-hero-num {
  font-size: 50rpx;
}
.card-carousel-slide.fs-lg .cd-hero-num {
  font-size: 74rpx;
}
.card-carousel-slide.fs-xl .cd-hero-num {
  font-size: 86rpx;
}
.card-carousel-slide.fs-sm .cd-hero-unit {
  font-size: 20rpx;
}
.card-carousel-slide.fs-lg .cd-hero-unit {
  font-size: 28rpx;
}
.card-carousel-slide.fs-xl .cd-hero-unit {
  font-size: 33rpx;
}
.card-carousel-slide.fs-sm .cd-kicker,
.card-carousel-slide.fs-sm .cd-sub {
  font-size: 18rpx;
}
.card-carousel-slide.fs-lg .cd-kicker,
.card-carousel-slide.fs-lg .cd-sub {
  font-size: 25rpx;
}
.card-carousel-slide.fs-xl .cd-kicker,
.card-carousel-slide.fs-xl .cd-sub {
  font-size: 30rpx;
}
.card-carousel-slide.fs-sm .cd-milestone {
  font-size: 17rpx;
}
.card-carousel-slide.fs-lg .cd-milestone {
  font-size: 22rpx;
}
.card-carousel-slide.fs-xl .cd-milestone {
  font-size: 26rpx;
}
.cd-nospend-pill {
  margin-top: 10rpx;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 20rpx;
  font-weight: 700;
  line-height: 1.25;
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.14);
}
.cd-nospend-pill.compact {
  margin-top: 6rpx;
  padding: 4rpx 14rpx;
  font-size: 18rpx;
}
.cd-nospend-pill.checked {
  background: var(--theme-badge-bg, rgba(255, 255, 255, 0.92));
  color: var(--theme-badge-text, #1f8a4c);
  border: 1rpx solid var(--theme-badge-text, rgba(31, 138, 76, 0.35));
  box-shadow: none;
}

/* ⑥ 攒钱荷包卡（含小卡 compact） */
.card-carousel-slide.fs-sm .wal-title {
  font-size: 19rpx;
}
.card-carousel-slide.fs-lg .wal-title {
  font-size: 28rpx;
}
.card-carousel-slide.fs-xl .wal-title {
  font-size: 32rpx;
}
.card-carousel-slide.fs-sm .wal-box.compact .wal-title {
  font-size: 19rpx;
}
.card-carousel-slide.fs-lg .wal-box.compact .wal-title {
  font-size: 27rpx;
}
.card-carousel-slide.fs-xl .wal-box.compact .wal-title {
  font-size: 30rpx;
}
.card-carousel-slide.fs-sm .wal-sub {
  font-size: 16rpx;
}
.card-carousel-slide.fs-lg .wal-sub {
  font-size: 22rpx;
}
.card-carousel-slide.fs-xl .wal-sub {
  font-size: 26rpx;
}
.card-carousel-slide.fs-sm .wal-amt {
  font-size: 24rpx;
}
.card-carousel-slide.fs-lg .wal-amt {
  font-size: 36rpx;
}
.card-carousel-slide.fs-xl .wal-amt {
  font-size: 42rpx;
}
.card-carousel-slide.fs-sm .wal-box.compact .wal-amt {
  font-size: 20rpx;
}
.card-carousel-slide.fs-lg .wal-box.compact .wal-amt {
  font-size: 30rpx;
}
.card-carousel-slide.fs-xl .wal-box.compact .wal-amt {
  font-size: 35rpx;
}

/* ⑦ 分账计算器卡 */
.card-carousel-slide.fs-sm .calc-name {
  font-size: 20rpx;
}
.card-carousel-slide.fs-lg .calc-name {
  font-size: 29rpx;
}
.card-carousel-slide.fs-xl .calc-name {
  font-size: 33rpx;
}
.card-carousel-slide.fs-sm .calc-amt {
  font-size: 26rpx;
}
.card-carousel-slide.fs-lg .calc-amt {
  font-size: 38rpx;
}
.card-carousel-slide.fs-xl .calc-amt {
  font-size: 44rpx;
}
.card-carousel-slide.fs-sm .calc-amt.empty-amt {
  font-size: 22rpx;
}
.card-carousel-slide.fs-lg .calc-amt.empty-amt {
  font-size: 31rpx;
}
.card-carousel-slide.fs-xl .calc-amt.empty-amt {
  font-size: 36rpx;
}
.card-carousel-slide.fs-sm .calc-meta {
  font-size: 18rpx;
}
.card-carousel-slide.fs-lg .calc-meta {
  font-size: 24rpx;
}
.card-carousel-slide.fs-xl .calc-meta {
  font-size: 27rpx;
}

/* ⑧ 近期账单列表卡 */
.card-carousel-slide.fs-sm .rec-more {
  font-size: 19rpx;
}
.card-carousel-slide.fs-lg .rec-more {
  font-size: 26rpx;
}
.card-carousel-slide.fs-xl .rec-more {
  font-size: 29rpx;
}
.card-carousel-slide.fs-sm .rec-name {
  font-size: 21rpx;
}
.card-carousel-slide.fs-lg .rec-name {
  font-size: 30rpx;
}
.card-carousel-slide.fs-xl .rec-name {
  font-size: 34rpx;
}
.card-carousel-slide.fs-sm .rec-meta {
  font-size: 18rpx;
}
.card-carousel-slide.fs-lg .rec-meta {
  font-size: 24rpx;
}
.card-carousel-slide.fs-xl .rec-meta {
  font-size: 27rpx;
}
.card-carousel-slide.fs-sm .rec-amt {
  font-size: 22rpx;
}
.card-carousel-slide.fs-lg .rec-amt {
  font-size: 31rpx;
}
.card-carousel-slide.fs-xl .rec-amt {
  font-size: 36rpx;
}

/* ⑨ 心愿单进度卡字号缩放 */
.card-carousel-slide.fs-sm .hwish-title {
  font-size: 24rpx;
}
.card-carousel-slide.fs-lg .hwish-title {
  font-size: 36rpx;
}
.card-carousel-slide.fs-xl .hwish-title {
  font-size: 42rpx;
}
.card-carousel-slide.fs-sm .hwish-box.compact .hwish-title {
  font-size: 20rpx;
}
.card-carousel-slide.fs-lg .hwish-box.compact .hwish-title {
  font-size: 28rpx;
}
.card-carousel-slide.fs-xl .hwish-box.compact .hwish-title {
  font-size: 32rpx;
}
.card-carousel-slide.fs-sm .hwish-pct-badge {
  font-size: 18rpx;
}
.card-carousel-slide.fs-lg .hwish-pct-badge {
  font-size: 25rpx;
}
.card-carousel-slide.fs-xl .hwish-pct-badge {
  font-size: 29rpx;
}
.card-carousel-slide.fs-sm .hwish-box.compact .hwish-pct-badge {
  font-size: 16rpx;
}
.card-carousel-slide.fs-lg .hwish-box.compact .hwish-pct-badge {
  font-size: 23rpx;
}
.card-carousel-slide.fs-xl .hwish-box.compact .hwish-pct-badge {
  font-size: 26rpx;
}
.card-carousel-slide.fs-sm .hwish-saved {
  font-size: 23rpx;
}
.card-carousel-slide.fs-lg .hwish-saved {
  font-size: 35rpx;
}
.card-carousel-slide.fs-xl .hwish-saved {
  font-size: 41rpx;
}
.card-carousel-slide.fs-sm .hwish-box.compact .hwish-saved {
  font-size: 20rpx;
}
.card-carousel-slide.fs-lg .hwish-box.compact .hwish-saved {
  font-size: 29rpx;
}
.card-carousel-slide.fs-xl .hwish-box.compact .hwish-saved {
  font-size: 34rpx;
}
.card-carousel-slide.fs-sm .hwish-target,
.card-carousel-slide.fs-sm .hwish-note {
  font-size: 17rpx;
}
.card-carousel-slide.fs-lg .hwish-target,
.card-carousel-slide.fs-lg .hwish-note {
  font-size: 24rpx;
}
.card-carousel-slide.fs-xl .hwish-target,
.card-carousel-slide.fs-xl .hwish-note {
  font-size: 28rpx;
}
.card-carousel-slide.fs-sm .hwish-save-pill {
  font-size: 17rpx;
}
.card-carousel-slide.fs-lg .hwish-save-pill {
  font-size: 23rpx;
}
.card-carousel-slide.fs-xl .hwish-save-pill {
  font-size: 26rpx;
}
.ov-error-banner {
  margin: 12rpx 24rpx 4rpx;
  padding: 16rpx 22rpx;
  border-radius: 20rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, rgba(239, 68, 68, 0.25));
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}
.ov-error-txt {
  font-size: 23rpx;
  color: var(--theme-text-sub, #64748b);
  flex: 1;
}
.ov-error-retry {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #ff6b9d);
  flex-shrink: 0;
}
</style>
