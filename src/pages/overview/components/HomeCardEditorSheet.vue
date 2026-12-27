<template>
  <view v-if="visible && draft" class="ed-mask" @touchmove.stop.prevent>
    <view class="ed-backdrop" @tap="$emit('close')"></view>
    <view class="ed-sheet" :class="{ compact: compactSheet }">
      <view
        class="ed-grab-zone"
        @touchstart.stop="onEdGrabStart"
        @touchend.stop="onEdGrabEnd"
        @tap.stop="compactSheet = !compactSheet"
      >
        <view class="ed-grab-bar"></view>
      </view>
      <view class="ed-head">
        <view>
          <text class="ed-title">内容与排版 · {{ cardMeta?.name || "卡片" }}</text>
          <text class="ed-sub">1项固定展示，2项及以上支持左右滑动 · 尺寸与背景请在底部装扮栏调整</text>
        </view>
        <view class="ed-close" @tap="$emit('close')">
          <AppIcon name="x" color="#7a93aa" :size="28" />
        </view>
      </view>

      <!-- 多页卡片子页切换条（选择当前要单独编辑哪一页，与上方画布联动） -->
      <view v-if="editorSlides.length > 1" class="ed-slide-bar">
        <text class="ed-slide-bar-lbl">当前子页</text>
        <scroll-view class="ed-slide-scroll" scroll-x :show-scrollbar="false">
          <view class="ed-slide-row">
            <view
              v-for="(sl, sIdx) in editorSlides"
              :key="sl.key"
              class="ed-slide-pill"
              :class="{ active: sIdx === activeSlideIndex }"
              @tap="pickEditorSlide(sIdx)"
            >
              <text>{{ sIdx + 1 }}/{{ editorSlides.length }} {{ sl.shortTitle || sl.bookName || sl.label || "页" }}</text>
            </view>
          </view>
        </scroll-view>
      </view>

      <scroll-view class="ed-scroll" :class="{ compact: compactSheet }" scroll-y>
        <view class="ed-body">
          <!-- 卡内内容配置（尺寸/换图/配色统一收口在底部装扮抽屉，避免双入口重复） -->
          <template v-if="true">
            <!-- ① 收支核心卡 -->
            <template v-if="draft.type === 'summary'">
              <text class="ed-label">选择卡内页（勾选 1 项固定显示，勾选 2 项及以上左右滑动切换）</text>
              <view class="ed-chips">
                <view
                  v-for="opt in summarySlideOptions"
                  :key="opt.key"
                  class="ed-chip"
                  :class="{ on: activeSummarySlideKeys.includes(opt.key) }"
                  @tap="toggleSummarySlide(opt.key)"
                >
                  <text>{{ activeSummarySlideKeys.includes(opt.key) ? "✓ " : "+ " }}{{ opt.label }}</text>
                </view>
              </view>

              <text class="ed-label">选择展示的指标（可多选）</text>
              <view class="ed-chips">
                <view
                  v-for="f in SUMMARY_FIELD_OPTIONS"
                  :key="f.key"
                  class="ed-chip"
                  :class="{ on: (draft.cfg.fields || []).includes(f.key) }"
                  @tap="toggleSummaryField(f.key)"
                >
                  <text>{{ (draft.cfg.fields || []).includes(f.key) ? "✓ " : "+ " }}{{ f.label }}</text>
                </view>
              </view>

              <template v-if="editorMemberOptions.length > 1">
                <text class="ed-label">统计成员（共享账本）</text>
                <view class="ed-chips">
                  <view
                    v-for="m in editorMemberOptions"
                    :key="m.key || 'all'"
                    class="ed-chip"
                    :class="{ on: activeEditorMemberId === m.key }"
                    @tap="draft.cfg.memberId = m.key"
                  >
                    <text>{{ activeEditorMemberId === m.key ? "✓ " : "" }}{{ m.label }}</text>
                  </view>
                </view>
              </template>
            </template>

            <!-- ② 周期收支卡（年 / 月 / 周 / 日自由多选 + 收支展示筛选 + 共享账本按成员查看） -->
            <template v-else-if="draft.type === 'period'">
              <text class="ed-label">勾选统计维度（选 1 项固定单卡，选 2～4 项可左右滑动切换；也可复制出多张分别放年、月日）</text>
              <view class="ed-chips">
                <view
                  v-for="p in PERIOD_OPTIONS"
                  :key="p.key"
                  class="ed-chip"
                  :class="{ on: activePeriods.includes(p.key) }"
                  @tap="togglePeriodOption(p.key)"
                >
                  <text>{{ activePeriods.includes(p.key) ? "✓ " : "+ " }}{{ p.label }}</text>
                </view>
              </view>

              <text class="ed-label">显示内容</text>
              <view class="ed-seg-3">
                <view
                  v-for="dm in PERIOD_DISPLAY_MODE_OPTIONS"
                  :key="dm.key"
                  class="ed-seg"
                  :class="{ active: activeDraftPeriodDisplayMode === dm.key }"
                  @tap="draft.cfg.displayMode = dm.key"
                >
                  <text>{{ dm.label }}</text>
                </view>
              </view>

              <template v-if="editorMemberOptions.length > 1">
                <text class="ed-label">统计成员（共享账本）</text>
                <view class="ed-chips">
                  <view
                    v-for="m in editorMemberOptions"
                    :key="m.key || 'all'"
                    class="ed-chip"
                    :class="{ on: activeEditorMemberId === m.key }"
                    @tap="draft.cfg.memberId = m.key"
                  >
                    <text>{{ activeEditorMemberId === m.key ? "✓ " : "" }}{{ m.label }}</text>
                  </view>
                </view>
              </template>
            </template>

            <!-- ③ 单分类收支卡 -->
            <template v-else-if="draft.type === 'category'">
              <text class="ed-label">收支类型</text>
              <view class="ed-seg-2">
                <view
                  class="ed-seg"
                  :class="{ active: draft.cfg.entryType !== 'INCOME' }"
                  @tap="switchCategoryEntryType('EXPENSE')"
                >
                  <text>支出分类</text>
                </view>
                <view
                  class="ed-seg"
                  :class="{ active: draft.cfg.entryType === 'INCOME' }"
                  @tap="switchCategoryEntryType('INCOME')"
                >
                  <text>收入分类（工资/理财等）</text>
                </view>
              </view>

              <text class="ed-label">默认统计周期（首页轻点周期标签也可原地轮切 日/周/月/年/总）</text>
              <view class="ed-chips">
                <view
                  v-for="p in CAT_PERIOD_OPTIONS"
                  :key="p.key"
                  class="ed-chip"
                  :class="{ on: normalizedDraftCatPeriod === p.key }"
                  @tap="draft.cfg.period = p.key"
                >
                  <text>{{ normalizedDraftCatPeriod === p.key ? "✓ " : "" }}{{ p.label }}</text>
                </view>
              </view>

              <template v-if="editorMemberOptions.length > 1">
                <text class="ed-label">统计成员（共享账本）</text>
                <view class="ed-chips">
                  <view
                    v-for="m in editorMemberOptions"
                    :key="m.key || 'all'"
                    class="ed-chip"
                    :class="{ on: activeEditorMemberId === m.key }"
                    @tap="draft.cfg.memberId = m.key"
                  >
                    <text>{{ activeEditorMemberId === m.key ? "✓ " : "" }}{{ m.label }}</text>
                  </view>
                </view>
              </template>

              <text class="ed-label">选择分类</text>
              <view class="ed-chips">
                <view
                  v-for="c in filteredCategoryOptions"
                  :key="c.categoryKey"
                  class="ed-chip"
                  :class="{ on: draft.cfg.categoryKey === c.categoryKey }"
                  @tap="pickCategory(c)"
                >
                  <text>{{ c.categoryName }}</text>
                </view>
              </view>
            </template>

            <!-- ④ 圆环月度预算卡 -->
            <template v-else-if="draft.type === 'budget'">
              <text class="ed-label">快捷范围预设</text>
              <view class="ed-seg-3">
                <view
                  class="ed-seg"
                  :class="{ active: !hasExplicitBudgetSlides && (draft.cfg.bookFilter || 'all') === 'all' }"
                  @tap="pickBudgetPreset('all')"
                >
                  <text>所有账本</text>
                </view>
                <view
                  class="ed-seg"
                  :class="{ active: !hasExplicitBudgetSlides && draft.cfg.bookFilter === 'personal' }"
                  @tap="pickBudgetPreset('personal')"
                >
                  <text>个人账本</text>
                </view>
                <view
                  v-if="isRealUser"
                  class="ed-seg"
                  :class="{ active: !hasExplicitBudgetSlides && draft.cfg.bookFilter === 'shared' }"
                  @tap="pickBudgetPreset('shared')"
                >
                  <text>共享账本</text>
                </view>
              </view>

              <template v-if="books.length > 1">
                <text class="ed-label">自由勾选要放进卡里的预算页（选 1 项固定不滑动，选 2 项及以上左右滑动）</text>
                <view class="ed-chips">
                  <view
                    class="ed-chip"
                    :class="{ on: isBudgetSlideChecked('all') }"
                    @tap="toggleBudgetSlide('all')"
                  >
                    <text>{{ isBudgetSlideChecked("all") ? "✓ " : "+ " }}所有账本汇总</text>
                  </view>
                  <view
                    v-for="b in books"
                    :key="b.id"
                    class="ed-chip"
                    :class="{ on: isBudgetSlideChecked(`book:${b.id}`) }"
                    @tap="toggleBudgetSlide(`book:${b.id}`)"
                  >
                    <text>{{ isBudgetSlideChecked(`book:${b.id}`) ? "✓ " : "+ " }}{{ b.name }}（{{ b.personal ? "个人" : "共享" }}）</text>
                  </view>
                </view>
              </template>

              <text class="ed-label">默认展示预算维度（共享/汇总支持随时切换）</text>
              <view class="ed-seg-2">
                <view
                  class="ed-seg"
                  :class="{ active: draft.cfg.scope !== 'mine' }"
                  @tap="draft.cfg.scope = 'book'"
                >
                  <text>整本总预算</text>
                </view>
                <view
                  class="ed-seg"
                  :class="{ active: draft.cfg.scope === 'mine' }"
                  @tap="draft.cfg.scope = 'mine'"
                >
                  <text>我的个人预算</text>
                </view>
              </view>
              <view class="ed-chips">
                <view
                  class="ed-chip"
                  :class="{ on: draft.cfg.showDailyHint !== false }"
                  @tap="draft.cfg.showDailyHint = draft.cfg.showDailyHint === false"
                >
                  <text>{{ draft.cfg.showDailyHint !== false ? "✓ " : "+ " }}显示日均消费与剩余每日可消费</text>
                </view>
              </view>
            </template>

            <!-- ⑤ 纪念日 / 倒计时卡（支持叠放 1～5 条，支持周/月/年/春节循环） -->
            <template v-else-if="draft.type === 'countdown'">
              <view class="ed-multi-head">
                <text class="ed-label no-top">卡内纪念日（{{ countdownItems.length }}/5，1条固定、多条左右滑动）</text>
                <view v-if="countdownItems.length < 5" class="ed-add-mini" @tap="addCountdownItem">
                  <text>+ 加一条</text>
                </view>
              </view>

              <text class="ed-label">当前页计时方式</text>
              <view class="ed-seg-3">
                <view
                  v-for="m in COUNTDOWN_MODES"
                  :key="m.key"
                  class="ed-seg"
                  :class="{ active: currentCountdownResolved.baseMode === m.key }"
                  @tap="setCountdownBaseMode(m.key)"
                >
                  <text>{{ m.label }}</text>
                </view>
              </view>

              <template v-if="currentCountdownResolved.baseMode === 'countdown'">
                <text class="ed-label">快捷场景（一键填入）</text>
                <view class="ed-chips">
                  <view
                    v-for="p in COUNTDOWN_QUICK_PRESETS"
                    :key="p.key"
                    class="ed-chip"
                    @tap="applyCountdownPreset(p)"
                  >
                    <text>{{ p.icon }} {{ p.title }}</text>
                  </view>
                </view>

                <text class="ed-label">循环周期</text>
                <view class="ed-chips">
                  <view
                    v-for="r in COUNTDOWN_REPEAT_OPTIONS"
                    :key="r.key"
                    class="ed-chip"
                    :class="{ active: currentCountdownResolved.repeat === r.key }"
                    @tap="setCountdownRepeat(r.key)"
                  >
                    <text>{{ r.label }}</text>
                  </view>
                </view>
              </template>

              <text class="ed-label">卡片名称（如：发薪日 / 距离过年 / 纪念日）</text>
              <input
                :value="currentCountdownItem.label"
                class="ed-input"
                maxlength="12"
                placeholder="例如：发薪日"
                @input="(e) => updateCountdownItem({ label: e.detail.value })"
              />

              <template v-if="currentCountdownResolved.baseMode !== 'streak'">
                <template v-if="currentCountdownResolved.baseMode === 'countdown' && currentCountdownResolved.repeat === 'weekly'">
                  <text class="ed-label">每周几循环</text>
                  <view class="ed-weekday-grid">
                    <view
                      v-for="w in COUNTDOWN_WEEKDAY_OPTIONS"
                      :key="w.key"
                      class="ed-weekday-chip"
                      :class="{ active: currentCountdownWeekday === w.key }"
                      @tap="updateCountdownItem({ repeat: 'weekly', repeatWeekday: w.key })"
                    >
                      <text>{{ w.short }}</text>
                    </view>
                  </view>
                </template>

                <template v-else-if="currentCountdownResolved.baseMode === 'countdown' && currentCountdownResolved.repeat === 'monthly'">
                  <text class="ed-label">每月几号循环（小月自动贴合月底）</text>
                  <view class="ed-chips" style="margin-bottom: 10rpx;">
                    <view
                      v-for="d in COUNTDOWN_MONTHLY_QUICK_DAYS"
                      :key="d"
                      class="ed-chip"
                      :class="{ active: currentCountdownMonthDay === d }"
                      @tap="updateCountdownItem({ repeat: 'monthly', repeatDay: d })"
                    >
                      <text>{{ d === 31 ? "月底(31)" : `${d}日` }}</text>
                    </view>
                  </view>
                  <picker
                    mode="selector"
                    :range="MONTHLY_DAY_RANGE_LABELS"
                    :value="Math.max(0, Math.min(30, currentCountdownMonthDay - 1))"
                    @change="(e) => updateCountdownItem({ repeat: 'monthly', repeatDay: Number(e.detail.value) + 1 })"
                  >
                    <view class="ed-picker">
                      <text>{{ currentCountdownMonthDay === 31 ? "每月底（31日，小月自动按月末）" : `每月 ${currentCountdownMonthDay} 日` }}</text>
                      <text class="ed-picker-arrow">›</text>
                    </view>
                  </picker>
                </template>

                <template v-else-if="currentCountdownResolved.baseMode === 'countdown' && currentCountdownResolved.repeat === 'yearly_cny'">
                  <view class="ed-cycle-preview">
                    <text>🧧 已开启农历正月初一每年自动循环，下次春节：{{ currentCountdownPreview.nextDate }}（{{ currentCountdownPreview.headline }}）</text>
                  </view>
                </template>

                <template v-else>
                  <text class="ed-label">
                    {{
                      currentCountdownResolved.baseMode === "countup"
                        ? "起始日期"
                        : (currentCountdownResolved.repeat === "yearly" ? "每年的月日（自动按年循环）" : "目标日期")
                    }}
                  </text>
                  <picker
                    mode="date"
                    :value="currentCountdownItem.targetDate || '2027-02-06'"
                    @change="onCountdownDateChange"
                  >
                    <view class="ed-picker">
                      <text>
                        {{
                          currentCountdownResolved.repeat === "yearly"
                            ? formatYearlyMonthDay(currentCountdownItem.targetDate)
                            : (currentCountdownItem.targetDate || "点击选择日期")
                        }}
                      </text>
                      <text class="ed-picker-arrow">›</text>
                    </view>
                  </picker>
                </template>

                <view v-if="currentCountdownPreview.cycleLabel && currentCountdownResolved.repeat !== 'yearly_cny'" class="ed-cycle-preview">
                  <text>预览：{{ currentCountdownPreview.headline }} · {{ currentCountdownPreview.cycleLabel }}{{ currentCountdownPreview.nextDate ? `（下次 ${currentCountdownPreview.nextDate}）` : "" }}</text>
                </view>
              </template>

              <view v-if="countdownItems.length > 1" class="ed-del-slide-row">
                <view class="ed-del-slide-btn" @tap="removeCurrentCountdownItem">
                  <text>删除当前这条倒计时</text>
                </view>
              </view>
            </template>

            <!-- ⑥ 攒钱荷包卡（自由勾选 1 个或多个荷包滑动） -->
            <template v-else-if="draft.type === 'wallet'">
              <text class="ed-label">勾选展示的荷包（选 1 项固定显示，选多项可左右滑动切换并直接存钱）</text>
              <view class="ed-chips">
                <view
                  class="ed-chip"
                  :class="{ on: activeWalletIds.includes('ALL') }"
                  @tap="toggleWalletOption('ALL')"
                >
                  <text>{{ activeWalletIds.includes("ALL") ? "✓ " : "+ " }}全部荷包汇总</text>
                </view>
                <view
                  v-for="w in wallets"
                  :key="w.id"
                  class="ed-chip"
                  :class="{ on: activeWalletIds.includes(String(w.id)) }"
                  @tap="toggleWalletOption(String(w.id))"
                >
                  <text>{{ activeWalletIds.includes(String(w.id)) ? "✓ " : "+ " }}{{ w.name }}</text>
                </view>
              </view>
              <view class="ed-chips">
                <view
                  class="ed-chip"
                  :class="{ on: draft.cfg.showProgress !== false }"
                  @tap="draft.cfg.showProgress = draft.cfg.showProgress === false"
                >
                  <text>{{ draft.cfg.showProgress !== false ? "✓ " : "+ " }}显示进度信息</text>
                </view>
              </view>
            </template>

            <!-- ⑥-b 心愿单进度卡 -->
            <template v-else-if="draft.type === 'wish'">
              <text class="ed-label">进度遮挡样式（左侧解锁区域清晰可见，右侧按所选样式遮挡）</text>
              <view class="ed-seg-2">
                <view
                  class="ed-seg"
                  :class="{ active: (draft.cfg.maskStyle || 'gray') === 'gray' }"
                  @tap="draft.cfg.maskStyle = 'gray'"
                >
                  <text>半透明灰蒙层</text>
                </view>
                <view
                  class="ed-seg"
                  :class="{ active: draft.cfg.maskStyle === 'frost' }"
                  @tap="draft.cfg.maskStyle = 'frost'"
                >
                  <text>磨砂去雾</text>
                </view>
              </view>

              <text class="ed-label">勾选展示的心愿（不勾选时自动展示进行中心愿，选多项可左右滑动）</text>
              <view v-if="wishes.length" class="ed-chips">
                <view
                  class="ed-chip"
                  :class="{ on: !activeWishIds.length }"
                  @tap="draft.cfg.wishId = 'AUTO'; draft.cfg.wishIds = []"
                >
                  <text>{{ !activeWishIds.length ? "✓ " : "" }}自动全部进行中</text>
                </view>
                <view
                  v-for="w in wishes"
                  :key="w.id"
                  class="ed-chip"
                  :class="{ on: activeWishIds.includes(String(w.id)) }"
                  @tap="toggleWishOption(String(w.id))"
                >
                  <text>{{ activeWishIds.includes(String(w.id)) ? "✓ " : "+ " }}{{ w.title }}</text>
                </view>
              </view>
              <text v-else class="ed-hint">还没有心愿，可先在攒钱荷包心愿墙许愿，创建后会自动同步到这里。</text>

              <view class="ed-chips">
                <view
                  class="ed-chip"
                  :class="{ on: draft.cfg.showAmount !== false }"
                  @tap="draft.cfg.showAmount = draft.cfg.showAmount === false"
                >
                  <text>{{ draft.cfg.showAmount !== false ? "✓ " : "+ " }}显示已攒 / 目标金额</text>
                </view>
              </view>
            </template>

            <!-- ⑦ 分账计算器卡（自由勾选 1 个或多个分账方案） -->
            <template v-else-if="draft.type === 'calculator'">
              <text class="ed-label">勾选要展示的分账方案（不勾选时自动展示常用方案；选 1 个固定、选多个左右滑动）</text>
              <view v-if="calculators.length" class="ed-chips">
                <view
                  class="ed-chip"
                  :class="{ on: !(draft.cfg.calculatorIds || []).length }"
                  @tap="draft.cfg.calculatorIds = []"
                >
                  <text>{{ !(draft.cfg.calculatorIds || []).length ? "✓ " : "" }}自动全部常用方案</text>
                </view>
                <view
                  v-for="calc in calculators"
                  :key="calc.id"
                  class="ed-chip"
                  :class="{ on: (draft.cfg.calculatorIds || []).includes(String(calc.id)) }"
                  @tap="toggleCalculatorOption(String(calc.id))"
                >
                  <text>{{ (draft.cfg.calculatorIds || []).includes(String(calc.id)) ? "✓ " : "+ " }}{{ calc.avatar || "🧮" }} {{ calc.name }}</text>
                </view>
              </view>
              <text v-else class="ed-hint">你还没有创建分账计算器，可在底部「分账计算」页创建后自动同步到这里。</text>
            </template>

            <!-- ⑧ 近期流水卡（自由勾选多视角） -->
            <template v-else-if="draft.type === 'recent'">
              <text class="ed-label">显示条数</text>
              <view class="ed-seg-3">
                <view
                  v-for="n in [2, 3, 5]"
                  :key="n"
                  class="ed-seg"
                  :class="{ active: Number(draft.cfg.limit || 3) === n }"
                  @tap="draft.cfg.limit = n"
                >
                  <text>最近 {{ n }} 笔</text>
                </view>
              </view>
              <text class="ed-label">筛选视角（选 1 项固定，选 2～3 项可左右滑动切换）</text>
              <view class="ed-chips">
                <view
                  v-for="opt in RECENT_FILTER_OPTIONS"
                  :key="opt.key"
                  class="ed-chip"
                  :class="{ on: activeRecentFilters.includes(opt.key) }"
                  @tap="toggleRecentFilter(opt.key)"
                >
                  <text>{{ activeRecentFilters.includes(opt.key) ? "✓ " : "+ " }}{{ opt.label }}</text>
                </view>
              </view>

              <template v-if="editorMemberOptions.length > 1">
                <text class="ed-label">指定成员（共享账本）</text>
                <view class="ed-chips">
                  <view
                    v-for="m in editorMemberOptions"
                    :key="m.key || 'all'"
                    class="ed-chip"
                    :class="{ on: activeEditorMemberId === m.key }"
                    @tap="draft.cfg.memberId = m.key"
                  >
                    <text>{{ activeEditorMemberId === m.key ? "✓ " : "" }}{{ m.label }}</text>
                  </view>
                </view>
              </template>
            </template>

            <!-- ⑨ 贴纸 / 画报卡（支持 1～5 页变身手账相册） -->
            <template v-else-if="draft.type === 'poster'">
              <view class="ed-multi-head">
                <text class="ed-label no-top">画报页数（{{ posterSlides.length }}/5，1页单图、多页左右滑动翻相册）</text>
                <view v-if="posterSlides.length < 5" class="ed-add-mini" @tap="addPosterSlide">
                  <text>+ 加一页</text>
                </view>
              </view>

              <text class="ed-label">本页叠加内容</text>
              <view class="ed-seg-2">
                <view
                  v-for="pm in POSTER_MODES"
                  :key="pm.key"
                  class="ed-seg"
                  :class="{ active: (currentPosterSlide.overlayMode || 'slogan') === pm.key }"
                  @tap="updatePosterSlide({ overlayMode: pm.key })"
                >
                  <text>{{ pm.label }}</text>
                </view>
              </view>
              <template v-if="(currentPosterSlide.overlayMode || 'slogan') === 'slogan'">
                <text class="ed-label">本页主文案（20字内）</text>
                <input
                  :value="currentPosterSlide.slogan"
                  class="ed-input"
                  maxlength="20"
                  placeholder="例如：今年攒下 3 万！"
                  @input="(e) => updatePosterSlide({ slogan: e.detail.value })"
                />
                <text class="ed-label">本页副标小字（选填，18字内）</text>
                <input
                  :value="currentPosterSlide.subSlogan"
                  class="ed-input"
                  maxlength="18"
                  placeholder="例如：自律带来自由 ✨"
                  @input="(e) => updatePosterSlide({ subSlogan: e.detail.value })"
                />
              </template>

              <view class="ed-bg-actions" style="margin-top: 16rpx;">
                <view class="ed-bg-btn primary" @tap="emitPickImage">
                  <text>{{ activeStyleObj.bgImage ? "更换本页美图" : "上传本页美图" }}</text>
                </view>
                <view v-if="posterSlides.length > 1" class="ed-bg-btn danger" @tap="removeCurrentPosterSlide">
                  <text>删除本页</text>
                </view>
              </view>
            </template>

            <!-- 通用数据卡自定义标题（单页时生效，留空沿用默认名） -->
            <template v-if="['summary', 'category', 'wallet', 'period'].includes(draft.type) && editorSlides.length <= 1">
              <text class="ed-label">自定义卡片标题（选填，留空显示默认）</text>
              <input
                v-model="draft.cfg.customTitle"
                class="ed-input"
                maxlength="12"
                placeholder="例如：干饭基金 / 旅行攒钱"
              />
            </template>

            <!-- 通用灵活排版：支持每页独立字号、九宫格位置、文字颜色与文字底板 -->
            <template v-if="draft.type !== 'poster' || (currentPosterSlide.overlayMode || 'slogan') !== 'pure'">
              <view class="ed-divider"></view>
              <text class="ed-label">
                {{ editorSlides.length > 1 ? `本页字体大小（第 ${activeSlideIndex + 1} 页独立生效）` : "字体大小" }}
              </text>
              <view class="ed-seg-4">
                <view
                  v-for="fs in FONT_SCALE_OPTIONS"
                  :key="fs.key"
                  class="ed-seg"
                  :class="{ active: (activeStyleObj.fontScale || 'md') === fs.key }"
                  @tap="updateActiveStyle({ fontScale: fs.key })"
                >
                  <text>{{ fs.label }}</text>
                </view>
              </view>

              <text class="ed-label">文字位置（上下吸附留白 / 九宫格停靠）</text>
              <view class="ed-pos-grid">
                <view
                  v-for="opt in SPREAD_ALIGN_OPTIONS"
                  :key="opt.key"
                  class="ed-pos-cell"
                  :class="{
                    active:
                      resolvedVAlign === '' &&
                      (activeStyleObj.textAlign || defaultHAlign) === opt.h,
                  }"
                  @tap="updateActiveStyle({ textVAlign: '', textAlign: opt.h })"
                >
                  <view class="ed-pos-spread-dots">
                    <view class="ed-pos-sdot"></view>
                    <view class="ed-pos-sdot"></view>
                  </view>
                  <text class="ed-pos-lbl">{{ opt.label }}</text>
                </view>
                <view
                  v-for="cell in TEXT_POSITION_GRID"
                  :key="cell.key"
                  class="ed-pos-cell"
                  :class="{
                    active:
                      resolvedVAlign === cell.v &&
                      (activeStyleObj.textAlign || defaultHAlign) === cell.h,
                  }"
                  @tap="pickTextPos(cell)"
                >
                  <view class="ed-pos-dot"></view>
                  <text class="ed-pos-lbl">{{ cell.label }}</text>
                </view>
              </view>

              <text class="ed-label">
                {{ editorSlides.length > 1 ? "本页文字颜色（更多自定义色可在底部「配色」微调）" : "文字颜色（更多自定义色可在底部「配色」微调）" }}
              </text>
              <view class="ed-swatches">
                <view
                  v-for="col in QUICK_CARD_TEXT_COLORS"
                  :key="col || 'auto-tc'"
                  class="ed-swatch"
                  :class="{ active: (activeStyleObj.textColor || '') === col, auto: !col }"
                  :style="col ? { background: col } : {}"
                  @tap="pickDraftColor('textColor', col)"
                >
                  <text v-if="!col" class="ed-auto-txt">自动</text>
                </view>
              </view>

              <text class="ed-label">文字背景底板</text>
              <view class="ed-seg-3">
                <view
                  v-for="bm in TEXT_BG_MODES"
                  :key="bm.key"
                  class="ed-seg"
                  :class="{ active: (activeStyleObj.textBgMode || defaultTextBgMode) === bm.key }"
                  @tap="updateActiveStyle({ textBgMode: bm.key })"
                >
                  <text>{{ bm.label }}</text>
                </view>
              </view>

              <template v-if="(activeStyleObj.textBgMode || defaultTextBgMode) !== 'none'">
                <text class="ed-label">底板颜色</text>
                <view class="ed-swatches">
                  <view
                    v-for="col in QUICK_TEXT_BG_COLORS"
                    :key="col || 'auto-tb'"
                    class="ed-swatch"
                    :class="{ active: (activeStyleObj.textBgColor || '') === col, auto: !col }"
                    :style="col ? { background: col } : {}"
                    @tap="pickDraftColor('textBgColor', col)"
                  >
                    <text v-if="!col" class="ed-auto-txt">自动</text>
                  </view>
                </view>
                <view class="ed-slider-row">
                  <text class="ed-label">底板不透明度</text>
                  <text class="ed-val">{{ Math.round(Number(activeStyleObj.textBgOpacity ?? 84)) }}%</text>
                </view>
                <slider
                  :value="Math.round(Number(activeStyleObj.textBgOpacity ?? 84))"
                  :min="0"
                  :max="100"
                  :block-size="22"
                  @change="(e) => updateActiveStyle({ textBgOpacity: Number(e.detail.value ?? 84) })"
                  @changing="(e) => updateActiveStyle({ textBgOpacity: Number(e.detail.value ?? 84) })"
                />
              </template>
            </template>

            <view class="ed-divider"></view>
            <text class="ed-label">卡片管理（也可在首页按住左上角手柄拖拽排序）</text>
            <view class="ed-ops">
              <view class="ed-op-btn" @tap="$emit('move', -1)"><text>↑ 前移</text></view>
              <view class="ed-op-btn" @tap="$emit('move', 1)"><text>↓ 后移</text></view>
              <view class="ed-op-btn" @tap="$emit('duplicate')"><text>复制一张</text></view>
              <view class="ed-op-btn danger" @tap="$emit('delete')"><text>移除卡片</text></view>
            </view>
          </template>
        </view>
      </scroll-view>

      <view class="ed-footer">
        <button class="ed-btn secondary" @tap="$emit('close')">取消</button>
        <button class="ed-btn primary" @tap="handleSave">保存修改</button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { useRealWeChatUser } from "@/utils/clientEnv.js";
const { isRealUser } = useRealWeChatUser();
import HsvColorPad from "@/components/HsvColorPad/HsvColorPad.vue";
import {
  CARD_TYPE_CATALOG,
  COUNTDOWN_MONTHLY_QUICK_DAYS,
  COUNTDOWN_QUICK_PRESETS,
  COUNTDOWN_REPEAT_OPTIONS,
  COUNTDOWN_WEEKDAY_OPTIONS,
  FONT_SCALE_OPTIONS,
  GRID_SPANS,
  QUICK_CARD_BG_COLORS,
  QUICK_CARD_TEXT_COLORS,
  QUICK_TEXT_BG_COLORS,
  TEXT_POSITION_GRID,
  buildCardSlides,
  computeCountdownDisplay,
  patchCardSlideStyle,
  resolveCountdownModeAndRepeat,
  resolveEffectiveSlideCard,
} from "@/utils/homeLayout.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  card: { type: Object, default: null },
  overview: { type: Object, default: null },
  categories: { type: Array, default: () => [] },
  wallets: { type: Array, default: () => [] },
  wishes: { type: Array, default: () => [] },
  books: { type: Array, default: () => [] },
  calculators: { type: Array, default: () => [] },
  initialSlideIndex: { type: Number, default: 0 },
});

const emit = defineEmits(["close", "save", "preview", "slide-change", "delete", "duplicate", "move", "pick-image"]);

const activeTab = ref("content");
const compactSheet = ref(false);
let edGrabStartY = 0;
const onEdGrabStart = (e) => {
  edGrabStartY = Number(e?.touches?.[0]?.clientY || 0);
};
const onEdGrabEnd = (e) => {
  const endY = Number(e?.changedTouches?.[0]?.clientY || 0);
  if (endY - edGrabStartY > 30) compactSheet.value = true;
  else if (endY - edGrabStartY < -30) compactSheet.value = false;
};
const draft = ref(null);
const activeSlideIndex = ref(0);
const openPadKey = ref("");

const editorSlides = computed(() => {
  if (!draft.value) return [];
  return buildCardSlides(draft.value, props.overview || { bookBudgets: [], wallets: props.wallets, calculators: props.calculators });
});

watch(
  () => editorSlides.value.length,
  (len) => {
    if (len > 0 && activeSlideIndex.value >= len) {
      activeSlideIndex.value = len - 1;
    }
  }
);

const activeSlideKey = computed(() => {
  const list = editorSlides.value;
  if (!list.length) return "";
  return list[Math.min(activeSlideIndex.value, list.length - 1)]?.key || "";
});

const activeStyleObj = computed(() => {
  if (!draft.value) return {};
  if (editorSlides.value.length <= 1) return draft.value;
  return resolveEffectiveSlideCard(draft.value, activeSlideKey.value) || draft.value;
});

const pickEditorSlide = (idx) => {
  activeSlideIndex.value = Math.max(0, Math.min(editorSlides.value.length - 1, idx));
  if (draft.value?.uid) {
    emit("slide-change", { cardUid: draft.value.uid, index: activeSlideIndex.value });
  }
};

const updateActiveStyle = (patch) => {
  if (!draft.value || !patch) return;
  draft.value = patchCardSlideStyle(
    draft.value,
    activeSlideKey.value,
    patch,
    editorSlides.value.length
  );
};

const isCustomTextColor = computed(() => {
  const c = String(activeStyleObj.value?.textColor || "");
  return Boolean(c) && !QUICK_CARD_TEXT_COLORS.includes(c);
});
const isCustomTextBgColor = computed(() => {
  const c = String(activeStyleObj.value?.textBgColor || "");
  return Boolean(c) && !QUICK_TEXT_BG_COLORS.includes(c);
});
const isCustomBgColor = computed(() => {
  const c = String(activeStyleObj.value?.bgColor || "");
  return Boolean(c) && !QUICK_CARD_BG_COLORS.includes(c);
});

const togglePad = (key) => {
  openPadKey.value = openPadKey.value === key ? "" : key;
};

const pickDraftColor = (field, col) => {
  if (!draft.value) return;
  updateActiveStyle({ [field]: col });
  if (openPadKey.value === field) openPadKey.value = "";
};

const SUMMARY_FIELD_OPTIONS = [
  { key: "expense", label: "本月支出" },
  { key: "income", label: "本月收入" },
  { key: "balance", label: "月结余" },
  { key: "count", label: "账单笔数" },
  { key: "daily", label: "本月日均" },
  { key: "days", label: "累计记账天数" },
];

const PERIOD_OPTIONS = [
  { key: "year", label: "本年" },
  { key: "month", label: "本月" },
  { key: "week", label: "本周" },
  { key: "day", label: "今日" },
];

const PERIOD_DISPLAY_MODE_OPTIONS = [
  { key: "both", label: "收支都看" },
  { key: "expense", label: "仅看支出" },
  { key: "income", label: "仅看收入" },
];

const activeDraftPeriodDisplayMode = computed(() => {
  const mode = draft.value?.cfg?.displayMode;
  return mode === "expense" || mode === "income" ? mode : "both";
});

const CAT_PERIOD_OPTIONS = [
  { key: "day", label: "今日 (日)" },
  { key: "week", label: "本周 (周)" },
  { key: "month", label: "本月 (月)" },
  { key: "year", label: "本年 (年)" },
  { key: "total", label: "累计 (总)" },
];

const normalizedDraftCatPeriod = computed(() => {
  const p = String(draft.value?.cfg?.period || "month");
  return p === "all" ? "total" : p;
});

const editorMemberOptions = computed(() => {
  const ov = props.overview;
  if (!ov || ov.personal === true) return [];
  const list = Array.isArray(ov.memberBreakdowns) ? ov.memberBreakdowns : [];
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

const activeEditorMemberId = computed(() => {
  const raw = String(draft.value?.cfg?.memberId ?? "").trim();
  if (!raw || raw === "all") return "";
  const list = Array.isArray(props.overview?.memberBreakdowns) ? props.overview.memberBreakdowns : [];
  const cur = list.find((m) => m?.currentUser);
  if (cur && String(cur.accountId) === raw) return "mine";
  return raw;
});

const RECENT_FILTER_OPTIONS = [
  { key: "all", label: "全部收支" },
  { key: "expense", label: "仅看支出" },
  { key: "mine", label: "仅本人" },
];

const COUNTDOWN_MODES = [
  { key: "countdown", label: "倒计时" },
  { key: "countup", label: "正计时" },
  { key: "streak", label: "坚持记账" },
];

const MONTHLY_DAY_RANGE_LABELS = Array.from({ length: 31 }, (_, i) =>
  i === 30 ? "每月 31 日（月底）" : `每月 ${i + 1} 日`
);

const POSTER_MODES = [
  { key: "pure", label: "纯图无字" },
  { key: "slogan", label: "存钱小目标" },
  { key: "date", label: "今日日期" },
  { key: "streak", label: "记账打卡" },
];

const TEXT_BG_MODES = [
  { key: "none", label: "无底板" },
  { key: "pill", label: "磨砂胶囊" },
  { key: "card", label: "圆角色块" },
];

const SPREAD_ALIGN_OPTIONS = [
  { key: "spread-left", h: "left", label: "上下·左" },
  { key: "spread-center", h: "center", label: "上下·中" },
  { key: "spread-right", h: "right", label: "上下·右" },
];

const defaultVAlign = computed(() =>
  draft.value?.type === "poster" ? "bottom" : (draft.value?.type === "countdown" ? "middle" : "")
);
const resolvedVAlign = computed(() =>
  activeStyleObj.value?.textVAlign !== undefined ? activeStyleObj.value.textVAlign : defaultVAlign.value
);
const defaultHAlign = computed(() =>
  draft.value?.type === "countdown" ? "center" : "left"
);
const defaultTextBgMode = computed(() =>
  draft.value?.type === "poster" ? "pill" : "none"
);

const pickTextPos = (cell) => {
  if (!draft.value || !cell) return;
  updateActiveStyle({ textVAlign: cell.v, textAlign: cell.h });
};

const cardMeta = computed(() =>
  CARD_TYPE_CATALOG.find((c) => c.type === draft.value?.type) || null
);

// ① Summary 多页选项
const summarySlideOptions = computed(() => {
  const opts = [{ key: "current", label: "当前账本(月)" }];
  if ((props.books || []).length > 1) {
    opts.push({ key: "all", label: "所有账本汇总" });
    for (const b of props.books) {
      opts.push({ key: `book:${b.id}`, label: `${b.name}(${b.personal ? "个人" : "共享"})` });
    }
  }
  opts.push({ key: "period:year", label: "本年累计" });
  opts.push({ key: "period:week", label: "本周收支" });
  opts.push({ key: "period:day", label: "今日收支" });
  return opts;
});

const activeSummarySlideKeys = computed(() => {
  const list = draft.value?.cfg?.summarySlides;
  return Array.isArray(list) && list.length ? list : ["current"];
});

const toggleSummarySlide = (key) => {
  const cur = [...activeSummarySlideKeys.value];
  const idx = cur.indexOf(key);
  if (idx >= 0) {
    if (cur.length <= 1) return;
    cur.splice(idx, 1);
  } else {
    cur.push(key);
  }
  draft.value.cfg.summarySlides = cur;
};

// ② Period 年月周日自由多选
const activePeriods = computed(() => {
  const list = draft.value?.cfg?.periods;
  if (Array.isArray(list) && list.length) return list;
  return [draft.value?.cfg?.period || "year"];
});

const togglePeriodOption = (key) => {
  const cur = [...activePeriods.value];
  const idx = cur.indexOf(key);
  if (idx >= 0) {
    if (cur.length <= 1) return;
    cur.splice(idx, 1);
  } else {
    cur.push(key);
  }
  draft.value.cfg.periods = cur;
  draft.value.cfg.period = cur[0];
};

// ④ Budget 预设 + 自由勾选
const hasExplicitBudgetSlides = computed(() =>
  Array.isArray(draft.value?.cfg?.budgetSlides) && draft.value.cfg.budgetSlides.length > 0
);

const effectiveBudgetPresetKeys = () => {
  const list = props.books || [];
  const f = String(draft.value?.cfg?.bookFilter || "all");
  if (f === "personal") {
    const p = list.find((b) => b.personal) || list[0];
    return p ? [`book:${p.id}`] : [];
  }
  if (f === "shared") {
    return list.filter((b) => !b.personal).map((b) => `book:${b.id}`);
  }
  if (f.startsWith("book:")) return [f];
  return list.length > 1 ? ["all", ...list.map((b) => `book:${b.id}`)] : list.map((b) => `book:${b.id}`);
};

const isBudgetSlideChecked = (key) => {
  const active = hasExplicitBudgetSlides.value
    ? draft.value.cfg.budgetSlides
    : effectiveBudgetPresetKeys();
  return active.includes(key);
};

const pickBudgetPreset = (key) => {
  draft.value.cfg.bookFilter = key;
  draft.value.cfg.budgetSlides = [];
};

const toggleBudgetSlide = (key) => {
  const cur = hasExplicitBudgetSlides.value
    ? [...draft.value.cfg.budgetSlides]
    : effectiveBudgetPresetKeys();
  const idx = cur.indexOf(key);
  if (idx >= 0) {
    if (cur.length <= 1) return;
    cur.splice(idx, 1);
  } else {
    cur.push(key);
  }
  draft.value.cfg.budgetSlides = cur;
};

// ⑤ Countdown 多条管理
const countdownItems = computed(() => {
  const list = draft.value?.cfg?.items;
  if (Array.isArray(list) && list.length) return list;
  return [{
    id: "main",
    mode: draft.value?.cfg?.mode || "countdown",
    repeat: draft.value?.cfg?.repeat || "",
    repeatWeekday: draft.value?.cfg?.repeatWeekday,
    repeatDay: draft.value?.cfg?.repeatDay,
    label: draft.value?.cfg?.label || "距离春节",
    targetDate: draft.value?.cfg?.targetDate || "2027-02-06",
  }];
});

const currentCountdownItem = computed(() =>
  countdownItems.value[Math.min(activeSlideIndex.value, countdownItems.value.length - 1)] || countdownItems.value[0]
);
const currentCountdownResolved = computed(() => resolveCountdownModeAndRepeat(currentCountdownItem.value));
const currentCountdownWeekday = computed(() => {
  const v = Number(currentCountdownItem.value?.repeatWeekday);
  return Number.isFinite(v) && v >= 1 && v <= 7 ? v : 5;
});
const currentCountdownMonthDay = computed(() => {
  const v = Number(currentCountdownItem.value?.repeatDay);
  if (Number.isFinite(v) && v >= 1 && v <= 31) return Math.round(v);
  const parts = String(currentCountdownItem.value?.targetDate || "").split("-").map(Number);
  if (parts.length === 3 && parts[2] >= 1 && parts[2] <= 31) return parts[2];
  return 15;
});
const currentCountdownPreview = computed(() => computeCountdownDisplay(currentCountdownItem.value, 0));
const formatYearlyMonthDay = (raw) => {
  const parts = String(raw || "").split("-").map(Number);
  if (parts.length === 3 && parts[1] >= 1 && parts[1] <= 12 && parts[2] >= 1 && parts[2] <= 31) {
    return `每年 ${parts[1]} 月 ${parts[2]} 日`;
  }
  return "点击选择月日";
};

const ensureCountdownItemsArray = () => {
  if (!Array.isArray(draft.value.cfg.items) || !draft.value.cfg.items.length) {
    draft.value.cfg.items = countdownItems.value.map((x) => ({ ...x }));
  }
};

const syncFirstDraftCountdown = () => {
  const first = draft.value.cfg.items?.[0];
  if (!first) return;
  draft.value.cfg.mode = first.mode;
  draft.value.cfg.repeat = first.repeat || "none";
  draft.value.cfg.repeatWeekday = first.repeatWeekday ?? null;
  draft.value.cfg.repeatDay = first.repeatDay ?? null;
  draft.value.cfg.label = first.label;
  draft.value.cfg.targetDate = first.targetDate;
};

const updateCountdownItem = (patch) => {
  ensureCountdownItemsArray();
  const idx = Math.min(activeSlideIndex.value, draft.value.cfg.items.length - 1);
  draft.value.cfg.items[idx] = { ...draft.value.cfg.items[idx], ...patch };
  if (idx === 0) syncFirstDraftCountdown();
};

const setCountdownBaseMode = (baseMode) => {
  if (baseMode === "streak") {
    updateCountdownItem({ mode: "streak", repeat: "none", label: currentCountdownItem.value?.label || "坚持记账" });
  } else if (baseMode === "countup") {
    updateCountdownItem({ mode: "countup", repeat: "none" });
  } else {
    const keepRepeat = currentCountdownResolved.value.baseMode === "countdown"
      ? currentCountdownResolved.value.repeat
      : "none";
    updateCountdownItem({ mode: "countdown", repeat: keepRepeat });
  }
};

const setCountdownRepeat = (repeatKey) => {
  const patch = { mode: "countdown", repeat: repeatKey };
  if (repeatKey === "weekly" && !currentCountdownItem.value?.repeatWeekday) {
    patch.repeatWeekday = 5;
  }
  if (repeatKey === "monthly" && !currentCountdownItem.value?.repeatDay) {
    patch.repeatDay = currentCountdownMonthDay.value || 15;
  }
  updateCountdownItem(patch);
};

const applyCountdownPreset = (preset) => {
  if (!preset) return;
  updateCountdownItem({
    mode: preset.mode || "countdown",
    repeat: preset.repeat || "none",
    repeatWeekday: preset.repeatWeekday ?? null,
    repeatDay: preset.repeatDay ?? null,
    label: preset.label,
    ...(preset.targetDate ? { targetDate: preset.targetDate } : {}),
  });
};

const addCountdownItem = () => {
  ensureCountdownItemsArray();
  if (draft.value.cfg.items.length >= 5) return;
  draft.value.cfg.items.push({
    id: `cd_${Date.now().toString(36).slice(-4)}`,
    mode: "countdown",
    repeat: "monthly",
    repeatDay: 15,
    label: "发薪日",
    targetDate: "2027-01-01",
  });
  pickEditorSlide(draft.value.cfg.items.length - 1);
};

const removeCurrentCountdownItem = () => {
  ensureCountdownItemsArray();
  if (draft.value.cfg.items.length <= 1) return;
  const idx = Math.min(activeSlideIndex.value, draft.value.cfg.items.length - 1);
  draft.value.cfg.items.splice(idx, 1);
  syncFirstDraftCountdown();
  pickEditorSlide(Math.max(0, idx - 1));
};

// ⑥ Wallet 多选
const activeWalletIds = computed(() => {
  const list = draft.value?.cfg?.walletIds;
  if (Array.isArray(list) && list.length) return list.map(String);
  return [String(draft.value?.cfg?.walletId || "ALL")];
});

const toggleWalletOption = (idStr) => {
  const cur = [...activeWalletIds.value];
  const idx = cur.indexOf(idStr);
  if (idx >= 0) {
    if (cur.length <= 1) return;
    cur.splice(idx, 1);
  } else {
    cur.push(idStr);
  }
  draft.value.cfg.walletIds = cur;
  draft.value.cfg.walletId = cur[0];
};

// ⑥-b Wish 多选
const activeWishIds = computed(() => {
  const list = draft.value?.cfg?.wishIds;
  if (Array.isArray(list) && list.length) {
    return list.map(String).filter((x) => x && x !== "AUTO" && x !== "ALL");
  }
  const single = String(draft.value?.cfg?.wishId || "AUTO").trim();
  if (single && single !== "AUTO" && single !== "ALL") return [single];
  return [];
});

const toggleWishOption = (idStr) => {
  const cur = [...activeWishIds.value];
  const idx = cur.indexOf(idStr);
  if (idx >= 0) cur.splice(idx, 1);
  else cur.push(idStr);
  draft.value.cfg.wishId = cur.length ? cur[0] : "AUTO";
  draft.value.cfg.wishIds = cur;
};

// ⑦ Calculator 多选
const toggleCalculatorOption = (idStr) => {
  const cur = Array.isArray(draft.value.cfg.calculatorIds)
    ? draft.value.cfg.calculatorIds.map(String)
    : [];
  const idx = cur.indexOf(idStr);
  if (idx >= 0) {
    cur.splice(idx, 1);
  } else {
    cur.push(idStr);
  }
  draft.value.cfg.calculatorIds = cur;
};

// ⑧ Recent 多视角勾选
const activeRecentFilters = computed(() => {
  const list = draft.value?.cfg?.filters;
  if (Array.isArray(list) && list.length) return list;
  return [draft.value?.cfg?.filter || "all"];
});

const toggleRecentFilter = (key) => {
  const cur = [...activeRecentFilters.value];
  const idx = cur.indexOf(key);
  if (idx >= 0) {
    if (cur.length <= 1) return;
    cur.splice(idx, 1);
  } else {
    cur.push(key);
  }
  draft.value.cfg.filters = cur;
  draft.value.cfg.filter = cur[0];
};

// ⑨ Poster 多页相册管理
const posterSlides = computed(() => {
  const list = draft.value?.cfg?.slides;
  if (Array.isArray(list) && list.length) return list;
  return [{
    id: "main",
    overlayMode: draft.value?.cfg?.overlayMode || "slogan",
    slogan: draft.value?.cfg?.slogan || "好好生活，慢慢攒钱",
    subSlogan: draft.value?.cfg?.subSlogan || "",
  }];
});

const currentPosterSlide = computed(() =>
  posterSlides.value[Math.min(activeSlideIndex.value, posterSlides.value.length - 1)] || posterSlides.value[0]
);

const ensurePosterSlidesArray = () => {
  if (!Array.isArray(draft.value.cfg.slides) || !draft.value.cfg.slides.length) {
    draft.value.cfg.slides = posterSlides.value.map((x) => ({ ...x }));
  }
};

const updatePosterSlide = (patch) => {
  ensurePosterSlidesArray();
  const idx = Math.min(activeSlideIndex.value, draft.value.cfg.slides.length - 1);
  draft.value.cfg.slides[idx] = { ...draft.value.cfg.slides[idx], ...patch };
  if (idx === 0) {
    draft.value.cfg.overlayMode = draft.value.cfg.slides[0].overlayMode;
    draft.value.cfg.slogan = draft.value.cfg.slides[0].slogan;
    draft.value.cfg.subSlogan = draft.value.cfg.slides[0].subSlogan;
  }
};

const addPosterSlide = () => {
  ensurePosterSlidesArray();
  if (draft.value.cfg.slides.length >= 5) return;
  draft.value.cfg.slides.push({
    id: `p_${Date.now().toString(36).slice(-4)}`,
    overlayMode: "slogan",
    slogan: "记录美好生活 ✨",
    subSlogan: "",
  });
  pickEditorSlide(draft.value.cfg.slides.length - 1);
};

const removeCurrentPosterSlide = () => {
  ensurePosterSlidesArray();
  if (draft.value.cfg.slides.length <= 1) return;
  const idx = Math.min(activeSlideIndex.value, draft.value.cfg.slides.length - 1);
  draft.value.cfg.slides.splice(idx, 1);
  pickEditorSlide(Math.max(0, idx - 1));
};

const filteredCategoryOptions = computed(() => {
  const wantType = draft.value?.cfg?.entryType === "INCOME" ? "INCOME" : "EXPENSE";
  const list = (props.categories || []).filter((c) => c.type === wantType);
  const seen = new Set();
  const res = [];
  for (const item of list) {
    if (!item?.categoryKey || seen.has(item.categoryKey)) continue;
    seen.add(item.categoryKey);
    res.push(item);
  }
  return res;
});

let syncingInitial = false;
watch(
  () => [props.visible, props.card],
  ([vis, card]) => {
    if (!vis || !card) return;
    syncingInitial = true;
    openPadKey.value = "";
    draft.value = JSON.parse(JSON.stringify(card));
    if (!draft.value.cfg) draft.value.cfg = {};
    if (!draft.value.slideStyles) draft.value.slideStyles = {};
    activeSlideIndex.value = Math.max(0, Number(props.initialSlideIndex || 0));
    setTimeout(() => {
      syncingInitial = false;
    }, 0);
  },
  { immediate: true, deep: true }
);

watch(
  draft,
  (val) => {
    if (!props.visible || syncingInitial || !val) return;
    emit("preview", JSON.parse(JSON.stringify(val)));
  },
  { deep: true }
);

const toggleSummaryField = (key) => {
  const list = Array.isArray(draft.value.cfg.fields) ? [...draft.value.cfg.fields] : [];
  const idx = list.indexOf(key);
  if (idx >= 0) {
    if (list.length <= 1) return;
    list.splice(idx, 1);
  } else {
    list.push(key);
  }
  draft.value.cfg.fields = list;
};

const switchCategoryEntryType = (entryType) => {
  draft.value.cfg.entryType = entryType;
  const first = filteredCategoryOptions.value[0];
  if (first) {
    draft.value.cfg.categoryKey = first.categoryKey;
    draft.value.cfg.categoryName = first.categoryName;
  }
};

const pickCategory = (cat) => {
  draft.value.cfg.categoryKey = cat.categoryKey;
  draft.value.cfg.categoryName = cat.categoryName;
};

const onCountdownDateChange = (e) => {
  updateCountdownItem({ targetDate: e?.detail?.value || "" });
};

const emitPickImage = () => {
  emit("pick-image", {
    card: JSON.parse(JSON.stringify(draft.value)),
    slideKey: editorSlides.value.length > 1 ? activeSlideKey.value : "",
  });
};

const clearBgImage = () => {
  updateActiveStyle({ bgImage: "" });
};

const handleSave = () => {
  emit("save", JSON.parse(JSON.stringify(draft.value)));
};
</script>

<style lang="scss" scoped>
.ed-mask {
  position: fixed;
  inset: 0;
  z-index: 1150;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.ed-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.1);
}
.ed-sheet {
  position: relative;
  z-index: 2;
  max-height: 70vh;
  display: flex;
  flex-direction: column;
  background: var(--theme-card-solid, #ffffff);
  border-radius: 36rpx 36rpx 0 0;
  box-shadow: 0 -14rpx 36rpx rgba(15, 23, 42, 0.14);
  overflow: hidden;
  padding-bottom: 12rpx;
  transition: max-height 0.2s ease;
}
.ed-sheet.compact {
  max-height: 48vh;
}
.ed-grab-zone {
  display: flex;
  justify-content: center;
  padding: 14rpx 0 6rpx;
}
.ed-grab-bar {
  width: 72rpx;
  height: 8rpx;
  border-radius: 999rpx;
  background: var(--theme-divider, rgba(148, 163, 184, 0.45));
}
.ed-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12rpx;
  padding: 10rpx 28rpx 16rpx;
}
.ed-title {
  display: block;
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.ed-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 23rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.ed-close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f5f9fc);
  flex-shrink: 0;
}
.ed-tabs {
  margin: 0 28rpx 12rpx;
  padding: 6rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6rpx;
}
.ed-tab {
  text-align: center;
  padding: 14rpx 0;
  border-radius: 16rpx;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.ed-tab.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-text-main, #2f4860);
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.08);
}
.ed-slide-bar {
  margin: 0 28rpx 12rpx;
  padding: 8rpx 12rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.ed-slide-bar-lbl {
  font-size: 20rpx;
  font-weight: 800;
  color: var(--theme-text-muted, #7a93aa);
  flex-shrink: 0;
}
.ed-slide-scroll {
  flex: 1;
  min-width: 0;
  white-space: nowrap;
}
.ed-slide-row {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
}
.ed-slide-pill {
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-divider, rgba(148, 163, 184, 0.2));
  font-size: 21rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  flex-shrink: 0;
}
.ed-slide-pill.active {
  background: var(--theme-accent, #ff6b9d);
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
}
.ed-scroll {
  flex: 1;
  min-height: 200rpx;
  max-height: 48vh;
}
.ed-scroll.compact {
  max-height: 26vh;
}
.ed-body {
  padding: 4rpx 28rpx 28rpx;
}
.ed-multi-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
  margin-top: 18rpx;
  margin-bottom: 10rpx;
}
.ed-add-mini {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-accent-solid, #ff6b9d);
  font-size: 22rpx;
  font-weight: 800;
  flex-shrink: 0;
}
.ed-del-slide-row {
  margin-top: 16rpx;
  display: flex;
  justify-content: flex-end;
}
.ed-del-slide-btn {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(239, 68, 68, 0.1);
  color: #dc2626;
  font-size: 22rpx;
  font-weight: 700;
}
.ed-hint {
  display: block;
  font-size: 22rpx;
  line-height: 1.5;
  color: var(--theme-text-muted, #7a93aa);
  padding: 12rpx 16rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f5f9fc);
}
.ed-label {
  display: block;
  margin-top: 20rpx;
  margin-bottom: 10rpx;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.ed-label.no-top {
  margin-top: 0;
  margin-bottom: 0;
}
.ed-body > .ed-label:first-child {
  margin-top: 6rpx;
}
.ed-divider {
  height: 1rpx;
  margin: 24rpx 0 8rpx;
  background: var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.ed-seg-2,
.ed-seg-3,
.ed-seg-4 {
  display: grid;
  gap: 10rpx;
}
.ed-seg-2 { grid-template-columns: repeat(2, 1fr); }
.ed-seg-3 { grid-template-columns: repeat(3, 1fr); }
.ed-seg-4 { grid-template-columns: repeat(4, 1fr); }
.ed-seg {
  padding: 15rpx 10rpx;
  border-radius: 16rpx;
  text-align: center;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.ed-seg.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-solid, #ff6b9d);
}
.ed-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.ed-chip {
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.ed-chip.on {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-solid, #ff6b9d);
}
.ed-input {
  height: 76rpx;
  padding: 0 22rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  color: var(--theme-text-main, #2f4860);
  font-size: 26rpx;
  font-weight: 600;
}
.ed-picker {
  height: 76rpx;
  padding: 0 22rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 26rpx;
  font-weight: 600;
  color: var(--theme-text-main, #2f4860);
}
.ed-picker-arrow {
  font-size: 32rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.ed-pos-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10rpx;
}
.ed-pos-cell {
  height: 68rpx;
  box-sizing: border-box;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  padding: 0 8rpx;
  border-radius: 14rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
}
.ed-pos-cell.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.ed-pos-dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  background: var(--theme-text-muted, #7a93aa);
  flex-shrink: 0;
}
.ed-pos-spread-dots {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: space-between;
  height: 20rpx;
  flex-shrink: 0;
}
.ed-pos-sdot {
  width: 7rpx;
  height: 7rpx;
  border-radius: 50%;
  background: var(--theme-text-muted, #7a93aa);
}
.ed-pos-cell.active .ed-pos-dot,
.ed-pos-cell.active .ed-pos-sdot {
  background: var(--theme-accent-solid, #ff6b9d);
}
.ed-pos-lbl {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  white-space: nowrap;
}
.ed-pos-cell.active .ed-pos-lbl {
  color: var(--theme-accent-solid, #ff6b9d);
}
.ed-swatches {
  display: flex;
  flex-wrap: wrap;
  gap: 14rpx;
}
.ed-swatch {
  width: 58rpx;
  height: 58rpx;
  border-radius: 50%;
  border: 3rpx solid rgba(148, 163, 184, 0.28);
  display: flex;
  align-items: center;
  justify-content: center;
  box-sizing: border-box;
}
.ed-swatch.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
  box-shadow: 0 0 0 4rpx rgba(255, 107, 157, 0.22);
}
.ed-swatch.auto {
  background: var(--theme-surface-soft, #f5f9fc);
}
.ed-swatch.rainbow {
  background: conic-gradient(#ef4444, #f59e0b, #10b981, #3b82f6, #8b5cf6, #ec4899, #ef4444);
  border-color: rgba(255, 255, 255, 0.9);
}
.ed-rainbow-inner {
  width: 34rpx;
  height: 34rpx;
  border-radius: 50%;
  border: 3rpx solid #ffffff;
}
.ed-auto-txt {
  font-size: 19rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.ed-slider-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 12rpx;
}
.ed-val {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #ff6b9d);
}
.ed-span-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12rpx;
}
.ed-span-item {
  padding: 16rpx 18rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
}
.ed-span-item.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.ed-span-name {
  display: block;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.ed-span-desc {
  display: block;
  margin-top: 4rpx;
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.ed-bg-actions {
  display: flex;
  gap: 12rpx;
}
.ed-bg-btn {
  flex: 1;
  height: 74rpx;
  border-radius: 18rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 25rpx;
  font-weight: 700;
}
.ed-bg-btn.primary {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
.ed-bg-btn.danger {
  background: rgba(239, 68, 68, 0.1);
  color: #dc2626;
}
.ed-ops {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10rpx;
}
.ed-op-btn {
  padding: 14rpx 6rpx;
  border-radius: 14rpx;
  text-align: center;
  background: var(--theme-surface-soft, #f5f9fc);
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.ed-op-btn.danger {
  background: rgba(239, 68, 68, 0.1);
  color: #dc2626;
}
.ed-footer {
  display: grid;
  grid-template-columns: 1fr 1.6fr;
  gap: 16rpx;
  padding: 16rpx 28rpx 20rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.ed-btn {
  margin: 0;
  height: 80rpx;
  line-height: 80rpx;
  border-radius: 22rpx;
  font-size: 27rpx;
  font-weight: 700;
}
.ed-btn::after {
  border: none;
}
.ed-btn.secondary {
  background: var(--theme-surface-soft, #f5f9fc);
  color: var(--theme-text-sub, #5a7c9a);
}
.ed-btn.primary {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
.ed-weekday-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 8rpx;
}
.ed-weekday-chip {
  height: 62rpx;
  border-radius: 14rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.ed-weekday-chip.active {
  background: var(--theme-accent-solid, #ff6b9d);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
.ed-cycle-preview {
  margin-top: 12rpx;
  padding: 12rpx 16rpx;
  border-radius: 14rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 22rpx;
  font-weight: 600;
  line-height: 1.45;
}
</style>
