<template>
  <view class="dlp-wrap">
    <!-- 顶部 2 分段：排版样式 vs 卡片内容（所有改动即改即生效，无需保存/取消按钮） -->
    <view class="dlp-seg-2">
      <view
        class="dlp-seg-opt"
        :class="{ active: subTab === 'typo' }"
        @tap="subTab = 'typo'"
      >
        <text>排版样式</text>
      </view>
      <view
        class="dlp-seg-opt"
        :class="{ active: subTab === 'content' }"
        @tap="subTab = 'content'"
      >
        <text>卡片内容</text>
      </view>
    </view>

    <!-- ① 排版样式：字号、九宫格位置、文字底板与透明度 -->
    <view v-if="subTab === 'typo'" class="dlp-stack">
      <view class="dlp-block">
        <text class="dlp-label">
          {{ slides.length > 1 ? `本页字体大小（第 ${activeSlideIndex + 1} 页独立生效）` : "字体大小" }}
        </text>
        <view class="dlp-grid-4">
          <view
            v-for="fs in FONT_SCALE_OPTIONS"
            :key="fs.key"
            class="dlp-chip center"
            :class="{ active: (selectedCard.fontScale || 'md') === fs.key }"
            @tap="$emit('patch-card', { fontScale: fs.key })"
          >
            <text>{{ fs.label }}</text>
          </view>
        </view>
      </view>

      <view class="dlp-block">
        <text class="dlp-label">文字位置（上下吸附留白 / 九宫格停靠）</text>
        <view class="dlp-pos-grid">
          <view
            v-for="opt in SPREAD_ALIGN_OPTIONS"
            :key="opt.key"
            class="dlp-pos-cell"
            :class="{
              active:
                resolvedVAlign === '' &&
                (selectedCard.textAlign || defaultHAlign) === opt.h,
            }"
            @tap="$emit('patch-card', { textVAlign: '', textAlign: opt.h })"
          >
            <view class="dlp-pos-spread-dots">
              <view class="dlp-pos-sdot"></view>
              <view class="dlp-pos-sdot"></view>
            </view>
            <text class="dlp-pos-lbl">{{ opt.label }}</text>
          </view>
          <view
            v-for="cell in TEXT_POSITION_GRID"
            :key="cell.key"
            class="dlp-pos-cell"
            :class="{
              active:
                resolvedVAlign === cell.v &&
                (selectedCard.textAlign || defaultHAlign) === cell.h,
            }"
            @tap="$emit('patch-card', { textVAlign: cell.v, textAlign: cell.h })"
          >
            <view class="dlp-pos-dot"></view>
            <text class="dlp-pos-lbl">{{ cell.label }}</text>
          </view>
        </view>
        <text
          v-if="rawCard.type === 'budget' && rawCard.span === 'span-12x2' && rawCard.cfg?.showDailyHint !== false"
          class="dlp-pos-hint"
        >
          提示：当前预算卡含日均消费内容较满，如需更大上下留白可在「卡片内容」中关闭日均提示
        </text>
      </view>

      <view class="dlp-block">
        <text class="dlp-label">文字背景底板（有图时更清晰）</text>
        <view class="dlp-grid-3">
          <view
            v-for="bm in TEXT_BG_MODES"
            :key="bm.key"
            class="dlp-chip center"
            :class="{ active: normalizedTextBgMode === bm.key }"
            @tap="$emit('patch-card', { textBgMode: bm.key })"
          >
            <text>{{ bm.label }}</text>
          </view>
        </view>

        <template v-if="normalizedTextBgMode !== 'none'">
          <text class="dlp-sub-label">底板颜色</text>
          <scroll-view class="dlp-sw-scroll" scroll-x :show-scrollbar="false">
            <view class="dlp-sw-row">
              <view
                v-for="col in QUICK_TEXT_BG_COLORS"
                :key="col || 'auto-tbg'"
                class="dlp-swatch"
                :class="{ active: (selectedCard.textBgColor || '') === col, auto: !col }"
                :style="col ? { background: col } : {}"
                @tap="$emit('patch-card', { textBgColor: col })"
              >
                <text v-if="!col" class="dlp-auto-txt">自动</text>
              </view>
            </view>
          </scroll-view>

          <view class="dlp-slider-box">
            <view class="dlp-slider-head">
              <text class="dlp-slider-name">底板不透明度</text>
              <text class="dlp-slider-val">{{ Math.round(Number(selectedCard.textBgOpacity ?? 78)) }}%</text>
            </view>
            <slider
              class="dlp-slider"
              :value="Math.round(Number(selectedCard.textBgOpacity ?? 78))"
              :min="0"
              :max="100"
              :block-size="24"
              :activeColor="accentColor"
              @changing="(e) => $emit('live-patch-card', { textBgOpacity: Number(e.detail.value) })"
              @change="(e) => $emit('patch-card', { textBgOpacity: Number(e.detail.value) })"
            />
          </view>
        </template>
      </view>
    </view>

    <!-- ② 卡片内容：全部 9 类卡片专属配置，修改即实时生效 -->
    <view v-else class="dlp-stack">
      <!-- ① 收支核心卡 -->
      <template v-if="rawCard.type === 'summary'">
        <view class="dlp-block">
          <text class="dlp-label">卡内账本页（多选可左右滑动）</text>
          <view class="dlp-chips">
            <view
              v-for="opt in summarySlideOptions"
              :key="opt.key"
              class="dlp-chip"
              :class="{ active: activeSummarySlideKeys.includes(opt.key) }"
              @tap="toggleSummarySlide(opt.key)"
            >
              <text>{{ activeSummarySlideKeys.includes(opt.key) ? "✓ " : "+ " }}{{ opt.label }}</text>
            </view>
          </view>
        </view>
        <view class="dlp-block">
          <text class="dlp-label">展示指标（可多选）</text>
          <view class="dlp-chips">
            <view
              v-for="f in SUMMARY_FIELD_OPTIONS"
              :key="f.key"
              class="dlp-chip"
              :class="{ active: activeSummaryFields.includes(f.key) }"
              @tap="toggleSummaryField(f.key)"
            >
              <text>{{ activeSummaryFields.includes(f.key) ? "✓ " : "+ " }}{{ f.label }}</text>
            </view>
          </view>
        </view>
        <view v-if="memberOptions.length > 1" class="dlp-block">
          <text class="dlp-label">统计成员（共享账本）</text>
          <view class="dlp-chips">
            <view
              v-for="m in memberOptions"
              :key="m.key || 'all'"
              class="dlp-chip"
              :class="{ active: activeMemberId === m.key }"
              @tap="patchCfg({ memberId: m.key })"
            >
              <text>{{ activeMemberId === m.key ? "✓ " : "" }}{{ m.label }}</text>
            </view>
          </view>
        </view>
      </template>

      <!-- ② 周期收支卡 -->
      <template v-else-if="rawCard.type === 'period'">
        <view class="dlp-block">
          <text class="dlp-label">统计维度（选 1 项固定，多选可左右滑动）</text>
          <view class="dlp-grid-4">
            <view
              v-for="p in PERIOD_OPTIONS"
              :key="p.key"
              class="dlp-chip center"
              :class="{ active: activePeriods.includes(p.key) }"
              @tap="togglePeriod(p.key)"
            >
              <text>{{ activePeriods.includes(p.key) ? "✓ " : "" }}{{ p.label }}</text>
            </view>
          </view>
        </view>
        <view class="dlp-block">
          <text class="dlp-label">显示内容</text>
          <view class="dlp-grid-3">
            <view
              v-for="dm in PERIOD_DISPLAY_MODE_OPTIONS"
              :key="dm.key"
              class="dlp-chip center"
              :class="{ active: activePeriodDisplayMode === dm.key }"
              @tap="patchCfg({ displayMode: dm.key })"
            >
              <text>{{ dm.label }}</text>
            </view>
          </view>
        </view>
        <view v-if="memberOptions.length > 1" class="dlp-block">
          <text class="dlp-label">统计成员（共享账本）</text>
          <view class="dlp-chips">
            <view
              v-for="m in memberOptions"
              :key="m.key || 'all'"
              class="dlp-chip"
              :class="{ active: activeMemberId === m.key }"
              @tap="patchCfg({ memberId: m.key })"
            >
              <text>{{ activeMemberId === m.key ? "✓ " : "" }}{{ m.label }}</text>
            </view>
          </view>
        </view>
      </template>

      <!-- ③ 单分类收支卡 -->
      <template v-else-if="rawCard.type === 'category'">
        <view class="dlp-block">
          <text class="dlp-label">收支类型与周期</text>
          <view class="dlp-grid-2">
            <view
              class="dlp-chip center"
              :class="{ active: rawCard.cfg?.entryType !== 'INCOME' }"
              @tap="switchCatEntryType('EXPENSE')"
            >
              <text>支出分类</text>
            </view>
            <view
              class="dlp-chip center"
              :class="{ active: rawCard.cfg?.entryType === 'INCOME' }"
              @tap="switchCatEntryType('INCOME')"
            >
              <text>收入分类</text>
            </view>
          </view>
          <view class="dlp-chips" style="margin-top: 10rpx;">
            <view
              v-for="p in CAT_PERIOD_OPTIONS"
              :key="p.key"
              class="dlp-chip"
              :class="{ active: normalizedCatPeriod === p.key }"
              @tap="patchCfg({ period: p.key })"
            >
              <text>{{ normalizedCatPeriod === p.key ? "✓ " : "" }}{{ p.label }}</text>
            </view>
          </view>
        </view>
        <view v-if="memberOptions.length > 1" class="dlp-block">
          <text class="dlp-label">统计成员（共享账本）</text>
          <view class="dlp-chips">
            <view
              v-for="m in memberOptions"
              :key="m.key || 'all'"
              class="dlp-chip"
              :class="{ active: activeMemberId === m.key }"
              @tap="patchCfg({ memberId: m.key })"
            >
              <text>{{ activeMemberId === m.key ? "✓ " : "" }}{{ m.label }}</text>
            </view>
          </view>
        </view>
        <view class="dlp-block">
          <text class="dlp-label">选择分类</text>
          <view class="dlp-chips">
            <view
              v-for="c in filteredCategoryOptions"
              :key="c.categoryKey"
              class="dlp-chip"
              :class="{ active: rawCard.cfg?.categoryKey === c.categoryKey }"
              @tap="patchCfg({ categoryKey: c.categoryKey, categoryName: c.categoryName })"
            >
              <text>{{ c.categoryName }}</text>
            </view>
          </view>
        </view>
      </template>

      <!-- ④ 圆环预算卡 -->
      <template v-else-if="rawCard.type === 'budget'">
        <view class="dlp-block">
          <text class="dlp-label">快捷范围预设</text>
          <view class="dlp-grid-3">
            <view
              v-for="bp in visibleBudgetPresets"
              :key="bp.key"
              class="dlp-chip center"
              :class="{ active: !hasExplicitBudgetSlides && (rawCard.cfg?.bookFilter || 'all') === bp.key }"
              @tap="patchCfg({ bookFilter: bp.key, budgetSlides: [] })"
            >
              <text>{{ bp.label }}</text>
            </view>
          </view>
        </view>

        <view v-if="books.length > 1" class="dlp-block">
          <text class="dlp-label">自选卡内预算页（多选可左右滑动）</text>
          <view class="dlp-chips">
            <view
              class="dlp-chip"
              :class="{ active: isBudgetSlideChecked('all') }"
              @tap="toggleBudgetSlide('all')"
            >
              <text>{{ isBudgetSlideChecked("all") ? "✓ " : "+ " }}所有账本汇总</text>
            </view>
            <view
              v-for="b in books"
              :key="b.id"
              class="dlp-chip"
              :class="{ active: isBudgetSlideChecked(`book:${b.id}`) }"
              @tap="toggleBudgetSlide(`book:${b.id}`)"
            >
              <text>{{ isBudgetSlideChecked(`book:${b.id}`) ? "✓ " : "+ " }}{{ b.name }}</text>
            </view>
          </view>
        </view>

        <view class="dlp-block">
          <text class="dlp-label">默认预算维度与日均提示</text>
          <view class="dlp-grid-2">
            <view
              class="dlp-chip center"
              :class="{ active: rawCard.cfg?.scope !== 'mine' }"
              @tap="patchCfg({ scope: 'book' })"
            >
              <text>整本总预算</text>
            </view>
            <view
              class="dlp-chip center"
              :class="{ active: rawCard.cfg?.scope === 'mine' }"
              @tap="patchCfg({ scope: 'mine' })"
            >
              <text>我的个人预算</text>
            </view>
          </view>
          <view class="dlp-chips" style="margin-top: 10rpx;">
            <view
              class="dlp-chip"
              :class="{ active: rawCard.cfg?.showDailyHint !== false }"
              @tap="patchCfg({ showDailyHint: rawCard.cfg?.showDailyHint === false })"
            >
              <text>{{ rawCard.cfg?.showDailyHint !== false ? "✓ " : "+ " }}显示日均消费与剩余每日可消费</text>
            </view>
          </view>
        </view>
      </template>

      <!-- ⑤ 纪念日 / 倒计时卡（支持 1~5 条，支持周/月/年/春节循环） -->
      <template v-else-if="rawCard.type === 'countdown'">
        <view class="dlp-block">
          <view class="dlp-head-row">
            <text class="dlp-label no-mb">卡内条目（{{ countdownItems.length }}/5）</text>
            <view v-if="countdownItems.length < 5" class="dlp-add-mini" @tap="addCountdownItem">
              <text>+ 加一条</text>
            </view>
          </view>
          <view class="dlp-grid-3" style="margin-top: 10rpx;">
            <view
              v-for="m in COUNTDOWN_MODES"
              :key="m.key"
              class="dlp-chip center"
              :class="{ active: currentCountdownResolved.baseMode === m.key }"
              @tap="setCountdownBaseMode(m.key)"
            >
              <text>{{ m.label }}</text>
            </view>
          </view>

          <!-- 常用循环快捷预设（倒计时模式露出） -->
          <template v-if="currentCountdownResolved.baseMode === 'countdown'">
            <text class="dlp-sub-label">快捷场景（一键填入）</text>
            <view class="dlp-chips">
              <view
                v-for="p in COUNTDOWN_QUICK_PRESETS"
                :key="p.key"
                class="dlp-chip"
                @tap="applyCountdownPreset(p)"
              >
                <text>{{ p.icon }} {{ p.title }}</text>
              </view>
            </view>

            <text class="dlp-sub-label">循环周期</text>
            <view class="dlp-chips">
              <view
                v-for="r in COUNTDOWN_REPEAT_OPTIONS"
                :key="r.key"
                class="dlp-chip"
                :class="{ active: currentCountdownResolved.repeat === r.key }"
                @tap="setCountdownRepeat(r.key)"
              >
                <text>{{ r.label }}</text>
              </view>
            </view>
          </template>

          <text class="dlp-sub-label">条目名称</text>
          <input
            :value="currentCountdownItem.label"
            class="dlp-input"
            maxlength="12"
            placeholder="例如：发薪日 / 距离过年 / 纪念日"
            @input="(e) => updateCountdownItem({ label: e.detail.value })"
          />

          <template v-if="currentCountdownResolved.baseMode !== 'streak'">
            <!-- 每周循环：周一~周日 7 颗胶囊 -->
            <template v-if="currentCountdownResolved.baseMode === 'countdown' && currentCountdownResolved.repeat === 'weekly'">
              <text class="dlp-sub-label">每周几循环</text>
              <view class="dlp-weekday-grid">
                <view
                  v-for="w in COUNTDOWN_WEEKDAY_OPTIONS"
                  :key="w.key"
                  class="dlp-weekday-chip"
                  :class="{ active: currentCountdownWeekday === w.key }"
                  @tap="updateCountdownItem({ repeat: 'weekly', repeatWeekday: w.key })"
                >
                  <text>{{ w.short }}</text>
                </view>
              </view>
            </template>

            <!-- 每月循环：常用发薪日胶囊 + 1~31 日选择器 -->
            <template v-else-if="currentCountdownResolved.baseMode === 'countdown' && currentCountdownResolved.repeat === 'monthly'">
              <text class="dlp-sub-label">每月几号循环（小月自动贴合月底）</text>
              <view class="dlp-chips" style="margin-bottom: 10rpx;">
                <view
                  v-for="d in COUNTDOWN_MONTHLY_QUICK_DAYS"
                  :key="d"
                  class="dlp-chip"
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
                <view class="dlp-picker">
                  <text>{{ currentCountdownMonthDay === 31 ? "每月底（31日，小月自动按月末）" : `每月 ${currentCountdownMonthDay} 日` }}</text>
                  <text class="dlp-picker-arrow">›</text>
                </view>
              </picker>
            </template>

            <!-- 每年春节循环：自动滚动提示 -->
            <template v-else-if="currentCountdownResolved.baseMode === 'countdown' && currentCountdownResolved.repeat === 'yearly_cny'">
              <view class="dlp-cycle-preview">
                <text>🧧 已开启农历正月初一每年自动循环，下次春节：{{ currentCountdownPreview.nextDate }}（{{ currentCountdownPreview.headline }}）</text>
              </view>
            </template>

            <!-- 每年公历循环 / 不循环 / 正计时：日期选择器 -->
            <template v-else>
              <text class="dlp-sub-label">
                {{
                  currentCountdownResolved.baseMode === "countup"
                    ? "起始日期"
                    : (currentCountdownResolved.repeat === "yearly" ? "每年的月日（自动按年循环）" : "目标日期")
                }}
              </text>
              <picker
                mode="date"
                :value="currentCountdownItem.targetDate || '2027-02-06'"
                @change="(e) => updateCountdownItem({ targetDate: e.detail.value })"
              >
                <view class="dlp-picker">
                  <text>
                    {{
                      currentCountdownResolved.repeat === "yearly"
                        ? formatYearlyMonthDay(currentCountdownItem.targetDate)
                        : (currentCountdownItem.targetDate || "点击选择日期")
                    }}
                  </text>
                  <text class="dlp-picker-arrow">›</text>
                </view>
              </picker>
            </template>

            <view v-if="currentCountdownPreview.cycleLabel && currentCountdownResolved.repeat !== 'yearly_cny'" class="dlp-cycle-preview">
              <text>预览：{{ currentCountdownPreview.headline }} · {{ currentCountdownPreview.cycleLabel }}{{ currentCountdownPreview.nextDate ? `（下次 ${currentCountdownPreview.nextDate}）` : "" }}</text>
            </view>
          </template>

          <view v-if="countdownItems.length > 1" class="dlp-del-btn" @tap="removeCurrentCountdownItem">
            <text>删除当前这条倒计时</text>
          </view>
        </view>
      </template>

      <!-- ⑥ 攒钱荷包卡 -->
      <template v-else-if="rawCard.type === 'wallet'">
        <view class="dlp-block">
          <text class="dlp-label">展示荷包（多选可左右滑动）</text>
          <view class="dlp-chips">
            <view
              class="dlp-chip"
              :class="{ active: activeWalletIds.includes('ALL') }"
              @tap="toggleWallet('ALL')"
            >
              <text>{{ activeWalletIds.includes("ALL") ? "✓ " : "+ " }}全部荷包汇总</text>
            </view>
            <view
              v-for="w in activeWalletList"
              :key="w.id"
              class="dlp-chip"
              :class="{ active: activeWalletIds.includes(String(w.id)) }"
              @tap="toggleWallet(String(w.id))"
            >
              <text>{{ activeWalletIds.includes(String(w.id)) ? "✓ " : "+ " }}{{ w.name }}</text>
            </view>
          </view>
          <view class="dlp-chips" style="margin-top: 10rpx;">
            <view
              class="dlp-chip"
              :class="{ active: rawCard.cfg?.showProgress !== false }"
              @tap="patchCfg({ showProgress: rawCard.cfg?.showProgress === false })"
            >
              <text>{{ rawCard.cfg?.showProgress !== false ? "✓ " : "+ " }}显示目标进度信息</text>
            </view>
          </view>
        </view>
      </template>

      <!-- ⑥-b 心愿单进度卡 -->
      <template v-else-if="rawCard.type === 'wish'">
        <view class="dlp-block">
          <text class="dlp-label">进度遮挡样式</text>
          <view class="dlp-grid-2">
            <view
              class="dlp-chip center"
              :class="{ active: (rawCard.cfg?.maskStyle || 'gray') === 'gray' }"
              @tap="patchCfg({ maskStyle: 'gray' })"
            >
              <text>半透明灰蒙层</text>
            </view>
            <view
              class="dlp-chip center"
              :class="{ active: rawCard.cfg?.maskStyle === 'frost' }"
              @tap="patchCfg({ maskStyle: 'frost' })"
            >
              <text>磨砂去雾</text>
            </view>
          </view>
        </view>
        <view class="dlp-block">
          <text class="dlp-label">展示心愿（多选可左右滑动）</text>
          <view v-if="activeWishList.length" class="dlp-chips">
            <view
              class="dlp-chip"
              :class="{ active: !activeWishIds.length }"
              @tap="patchCfg({ wishId: 'AUTO', wishIds: [] })"
            >
              <text>{{ !activeWishIds.length ? "✓ " : "" }}自动全部进行中</text>
            </view>
            <view
              v-for="w in activeWishList"
              :key="w.id"
              class="dlp-chip"
              :class="{ active: activeWishIds.includes(String(w.id)) }"
              @tap="toggleWish(String(w.id))"
            >
              <text>{{ activeWishIds.includes(String(w.id)) ? "✓ " : "+ " }}{{ w.title }} ({{ w.achieved ? '已圆梦' : w.status === 'READY' ? '待圆梦' : (w.progressPercent || 0) + '%' }})</text>
            </view>
          </view>
          <text v-else class="dlp-empty">暂无心愿，可在荷包心愿墙创建后自动同步到这里。</text>
          <view class="dlp-chips" style="margin-top: 10rpx;">
            <view
              class="dlp-chip"
              :class="{ active: rawCard.cfg?.showAmount !== false }"
              @tap="patchCfg({ showAmount: rawCard.cfg?.showAmount === false })"
            >
              <text>{{ rawCard.cfg?.showAmount !== false ? "✓ " : "+ " }}显示已攒 / 目标金额</text>
            </view>
          </view>
        </view>
      </template>

      <!-- ⑦ 分账计算器卡 -->
      <template v-else-if="rawCard.type === 'calculator'">
        <view class="dlp-block">
          <text class="dlp-label">展示分账方案（多选可左右滑动）</text>
          <view v-if="activeCalcList.length" class="dlp-chips">
            <view
              class="dlp-chip"
              :class="{ active: !(rawCard.cfg?.calculatorIds || []).length }"
              @tap="patchCfg({ calculatorIds: [] })"
            >
              <text>{{ !(rawCard.cfg?.calculatorIds || []).length ? "✓ " : "" }}自动全部常用方案</text>
            </view>
            <view
              v-for="c in activeCalcList"
              :key="c.id"
              class="dlp-chip"
              :class="{ active: (rawCard.cfg?.calculatorIds || []).includes(String(c.id)) }"
              @tap="toggleCalc(String(c.id))"
            >
              <text>{{ (rawCard.cfg?.calculatorIds || []).includes(String(c.id)) ? "✓ " : "+ " }}{{ c.name }}</text>
            </view>
          </view>
          <text v-else class="dlp-empty">暂无分账计算器，可在底部「分账计算」页创建。</text>
        </view>
      </template>

      <!-- ⑧ 近期流水卡 -->
      <template v-else-if="rawCard.type === 'recent'">
        <view class="dlp-block">
          <text class="dlp-label">显示条数</text>
          <view class="dlp-grid-3">
            <view
              v-for="n in [2, 3, 5]"
              :key="n"
              class="dlp-chip center"
              :class="{ active: Number(rawCard.cfg?.limit || 3) === n }"
              @tap="patchCfg({ limit: n })"
            >
              <text>最近 {{ n }} 笔</text>
            </view>
          </view>
          <text class="dlp-sub-label">筛选视角（多选可左右滑动）</text>
          <view class="dlp-chips">
            <view
              v-for="opt in RECENT_FILTER_OPTIONS"
              :key="opt.key"
              class="dlp-chip"
              :class="{ active: activeRecentFilters.includes(opt.key) }"
              @tap="toggleRecentFilter(opt.key)"
            >
              <text>{{ activeRecentFilters.includes(opt.key) ? "✓ " : "+ " }}{{ opt.label }}</text>
            </view>
          </view>
        </view>
        <view v-if="memberOptions.length > 1" class="dlp-block">
          <text class="dlp-label">指定成员（共享账本）</text>
          <view class="dlp-chips">
            <view
              v-for="m in memberOptions"
              :key="m.key || 'all'"
              class="dlp-chip"
              :class="{ active: activeMemberId === m.key }"
              @tap="patchCfg({ memberId: m.key })"
            >
              <text>{{ activeMemberId === m.key ? "✓ " : "" }}{{ m.label }}</text>
            </view>
          </view>
        </view>
      </template>

      <!-- ⑨ 贴纸 / 画报卡（1~5 页相册） -->
      <template v-else-if="rawCard.type === 'poster'">
        <view class="dlp-block">
          <view class="dlp-head-row">
            <text class="dlp-label no-mb">画报页数（{{ posterSlides.length }}/5）</text>
            <view v-if="posterSlides.length < 5" class="dlp-add-mini" @tap="addPosterSlide">
              <text>+ 加一页</text>
            </view>
          </view>
          <view class="dlp-grid-2" style="margin-top: 10rpx;">
            <view
              v-for="pm in POSTER_MODES"
              :key="pm.key"
              class="dlp-chip center"
              :class="{ active: (currentPosterSlide.overlayMode || 'slogan') === pm.key }"
              @tap="updatePosterSlide({ overlayMode: pm.key })"
            >
              <text>{{ pm.label }}</text>
            </view>
          </view>

          <template v-if="(currentPosterSlide.overlayMode || 'slogan') === 'slogan'">
            <text class="dlp-sub-label">本页主标语（20字内）</text>
            <input
              :value="currentPosterSlide.slogan"
              class="dlp-input"
              maxlength="20"
              placeholder="例如：今年攒下 3 万！"
              @input="(e) => updatePosterSlide({ slogan: e.detail.value })"
            />
            <text class="dlp-sub-label">副标小字（选填）</text>
            <input
              :value="currentPosterSlide.subSlogan"
              class="dlp-input"
              maxlength="18"
              placeholder="例如：自律带来自由 ✨"
              @input="(e) => updatePosterSlide({ subSlogan: e.detail.value })"
            />
          </template>

          <view class="dlp-poster-actions">
            <view class="dlp-poster-btn primary" @tap="$emit('pick-image', selectedCard)">
              <text>{{ selectedCard.bgImage ? "更换本页美图" : "上传本页美图" }}</text>
            </view>
            <view v-if="posterSlides.length > 1" class="dlp-poster-btn danger" @tap="removeCurrentPosterSlide">
              <text>删除本页</text>
            </view>
          </view>
        </view>
      </template>

      <!-- 通用数据卡自定义标题 -->
      <view
        v-if="['summary', 'category', 'wallet', 'period'].includes(rawCard.type) && slides.length <= 1"
        class="dlp-block"
      >
        <text class="dlp-label">自定义卡片标题（选填，留空显示默认）</text>
        <input
          :value="rawCard.cfg?.customTitle || ''"
          class="dlp-input"
          maxlength="12"
          placeholder="例如：干饭基金 / 旅行攒钱"
          @input="(e) => patchCfg({ customTitle: e.detail.value })"
        />
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import { useRealWeChatUser } from "@/utils/clientEnv.js";
import {
  COUNTDOWN_MONTHLY_QUICK_DAYS,
  COUNTDOWN_QUICK_PRESETS,
  COUNTDOWN_REPEAT_OPTIONS,
  COUNTDOWN_WEEKDAY_OPTIONS,
  FONT_SCALE_OPTIONS,
  QUICK_TEXT_BG_COLORS,
  TEXT_POSITION_GRID,
  computeCountdownDisplay,
  resolveCountdownModeAndRepeat,
} from "@/utils/homeLayout.js";

const props = defineProps({
  selectedCard: { type: Object, default: () => ({}) },
  rawCard: { type: Object, default: () => ({}) },
  slides: { type: Array, default: () => [] },
  activeSlideIndex: { type: Number, default: 0 },
  initialSubTab: { type: String, default: "typo" },
  wallets: { type: Array, default: () => [] },
  wishes: { type: Array, default: () => [] },
  categories: { type: Array, default: () => [] },
  calculators: { type: Array, default: () => [] },
  books: { type: Array, default: () => [] },
  members: { type: Array, default: () => [] },
  isPersonalBook: { type: Boolean, default: true },
  accentColor: { type: String, default: "#ff5c93" },
});

const emit = defineEmits([
  "patch-card",
  "live-patch-card",
  "patch-card-cfg",
  "select-slide",
  "pick-image",
  "content-resize",
]);

const subTab = ref(props.initialSubTab === "content" ? "content" : "typo");
watch(subTab, () => emit("content-resize"));

watch(
  () => props.initialSubTab,
  (val) => {
    if (val === "typo" || val === "content") subTab.value = val;
  }
);

const TEXT_BG_MODES = [
  { key: "none", label: "无底板" },
  { key: "card", label: "柔光毛玻璃" },
  { key: "pill", label: "胶囊标签" },
];

const SUMMARY_FIELD_OPTIONS = [
  { key: "expense", label: "支出" },
  { key: "income", label: "收入" },
  { key: "balance", label: "结余" },
  { key: "count", label: "账单数" },
  { key: "daily", label: "日均" },
  { key: "days", label: "打卡天数" },
];

const PERIOD_OPTIONS = [
  { key: "day", label: "今日" },
  { key: "week", label: "本周" },
  { key: "month", label: "本月" },
  { key: "year", label: "今年" },
];

const CAT_PERIOD_OPTIONS = [
  { key: "day", label: "今日" },
  { key: "week", label: "本周" },
  { key: "month", label: "本月" },
  { key: "year", label: "今年" },
  { key: "total", label: "累计" },
];

const normalizedCatPeriod = computed(() => {
  const p = String(props.rawCard?.cfg?.period || "month");
  return p === "all" ? "total" : p;
});

const memberOptions = computed(() => {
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

const activeMemberId = computed(() => {
  const raw = String(props.rawCard?.cfg?.memberId ?? "").trim();
  if (!raw || raw === "all") return "";
  const list = Array.isArray(props.members) ? props.members : [];
  const cur = list.find((m) => m?.currentUser);
  if (cur && String(cur.accountId) === raw) return "mine";
  return raw;
});

const BUDGET_PRESETS = [
  { key: "all", label: "所有账本" },
  { key: "personal", label: "个人账本" },
  { key: "shared", label: "共享账本" },
];
const { isRealUser } = useRealWeChatUser();
const visibleBudgetPresets = computed(() =>
  isRealUser.value ? BUDGET_PRESETS : BUDGET_PRESETS.filter((o) => o.key !== "shared")
);

const COUNTDOWN_MODES = [
  { key: "countdown", label: "倒计时" },
  { key: "countup", label: "纪念日正计" },
  { key: "streak", label: "坚持记账" },
];

const MONTHLY_DAY_RANGE_LABELS = Array.from({ length: 31 }, (_, i) =>
  i === 30 ? "每月 31 日（月底）" : `每月 ${i + 1} 日`
);

const RECENT_FILTER_OPTIONS = [
  { key: "all", label: "全部" },
  { key: "expense", label: "仅支出" },
  { key: "mine", label: "仅本人" },
];

const POSTER_MODES = [
  { key: "pure", label: "纯图画报" },
  { key: "slogan", label: "标语文字" },
  { key: "date", label: "今日日期" },
  { key: "book", label: "当前账本" },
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

const SPREAD_ALIGN_OPTIONS = [
  { key: "spread-left", h: "left", label: "上下·左" },
  { key: "spread-center", h: "center", label: "上下·中" },
  { key: "spread-right", h: "right", label: "上下·右" },
];

const defaultVAlign = computed(() => {
  if (props.rawCard?.type === "poster") return "bottom";
  if (props.rawCard?.type === "countdown") return "middle";
  return "";
});
const resolvedVAlign = computed(() =>
  props.selectedCard?.textVAlign !== undefined ? props.selectedCard.textVAlign : defaultVAlign.value
);
const defaultHAlign = computed(() =>
  props.rawCard?.type === "countdown" ? "center" : "left"
);
const defaultTextBgMode = computed(() =>
  props.rawCard?.type === "poster" ? "pill" : "none"
);
const normalizedTextBgMode = computed(() => {
  const raw = props.selectedCard?.textBgMode;
  if (raw === "frosted") return "card";
  return raw || defaultTextBgMode.value;
});

const patchCfg = (patch) => emit("patch-card-cfg", patch);

// Summary
const summarySlideOptions = computed(() => {
  const opts = [
    { key: "current", label: "当前账本" },
    { key: "all", label: "全部账本汇总" },
  ];
  for (const b of props.books || []) {
    opts.push({ key: `book:${b.id}`, label: b.name || `账本${b.id}` });
  }
  return opts;
});
const activeSummarySlideKeys = computed(() => {
  const list = props.rawCard?.cfg?.summarySlides;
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
  patchCfg({ summarySlides: cur });
};
const activeSummaryFields = computed(() => {
  const list = props.rawCard?.cfg?.fields;
  return Array.isArray(list) && list.length ? list : ["expense", "income", "balance"];
});
const toggleSummaryField = (key) => {
  const cur = [...activeSummaryFields.value];
  const idx = cur.indexOf(key);
  if (idx >= 0) {
    if (cur.length <= 1) return;
    cur.splice(idx, 1);
  } else {
    cur.push(key);
  }
  patchCfg({ fields: cur });
};

// Period
const PERIOD_DISPLAY_MODE_OPTIONS = [
  { key: "both", label: "收支都看" },
  { key: "expense", label: "仅看支出" },
  { key: "income", label: "仅看收入" },
];
const activePeriods = computed(() => {
  const list = props.rawCard?.cfg?.periods;
  return Array.isArray(list) && list.length ? list : [props.rawCard?.cfg?.period || "year"];
});
const activePeriodDisplayMode = computed(() => {
  const mode = props.rawCard?.cfg?.displayMode;
  return mode === "expense" || mode === "income" ? mode : "both";
});
const togglePeriod = (key) => {
  const cur = [...activePeriods.value];
  const idx = cur.indexOf(key);
  if (idx >= 0) {
    if (cur.length <= 1) return;
    cur.splice(idx, 1);
  } else {
    cur.push(key);
  }
  patchCfg({ periods: cur, period: cur[0] });
};

// Category
const filteredCategoryOptions = computed(() => {
  const isInc = props.rawCard?.cfg?.entryType === "INCOME";
  const fromOv = (props.categories || []).filter((c) => {
    const t = c?.type || c?.entryType || "EXPENSE";
    return isInc ? t === "INCOME" : t !== "INCOME";
  });
  const base = fromOv.length
    ? fromOv.map((c) => ({ categoryKey: c.categoryKey || c.key, categoryName: c.categoryName || c.name }))
    : (isInc ? FALLBACK_INCOME_CATS : FALLBACK_EXPENSE_CATS);
  const seen = new Set();
  return base.filter((x) => {
    if (!x.categoryKey || seen.has(x.categoryKey)) return false;
    seen.add(x.categoryKey);
    return true;
  });
});
const switchCatEntryType = (nextType) => {
  const first = (nextType === "INCOME" ? FALLBACK_INCOME_CATS : FALLBACK_EXPENSE_CATS)[0];
  patchCfg({ entryType: nextType, categoryKey: first.categoryKey, categoryName: first.categoryName });
};

// Budget
const hasExplicitBudgetSlides = computed(
  () => Array.isArray(props.rawCard?.cfg?.budgetSlides) && props.rawCard.cfg.budgetSlides.length > 0
);
const isBudgetSlideChecked = (key) =>
  Array.isArray(props.rawCard?.cfg?.budgetSlides) && props.rawCard.cfg.budgetSlides.includes(key);
const toggleBudgetSlide = (key) => {
  const cur = Array.isArray(props.rawCard?.cfg?.budgetSlides) ? [...props.rawCard.cfg.budgetSlides] : [];
  const idx = cur.indexOf(key);
  if (idx >= 0) cur.splice(idx, 1);
  else cur.push(key);
  patchCfg({ budgetSlides: cur });
};

// Countdown
const countdownItems = computed(() => {
  const cfg = props.rawCard?.cfg || {};
  if (Array.isArray(cfg.items) && cfg.items.length) return cfg.items;
  return [{
    id: "cd_0",
    mode: cfg.mode || "countdown",
    repeat: cfg.repeat || "",
    repeatWeekday: cfg.repeatWeekday,
    repeatDay: cfg.repeatDay,
    label: cfg.label || "距离过年",
    targetDate: cfg.targetDate || "2027-02-06",
  }];
});
const currentCountdownIdx = computed(() =>
  Math.max(0, Math.min(countdownItems.value.length - 1, props.activeSlideIndex))
);
const currentCountdownItem = computed(() => countdownItems.value[currentCountdownIdx.value] || countdownItems.value[0]);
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
const syncFirstCountdownToCfg = (list) => {
  const first = list[0] || {};
  patchCfg({
    items: list,
    mode: first.mode,
    repeat: first.repeat || "none",
    repeatWeekday: first.repeatWeekday ?? null,
    repeatDay: first.repeatDay ?? null,
    label: first.label,
    targetDate: first.targetDate,
  });
};
const updateCountdownItem = (patch) => {
  const list = countdownItems.value.map((it, i) => (i === currentCountdownIdx.value ? { ...it, ...patch } : it));
  syncFirstCountdownToCfg(list);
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
  if (countdownItems.value.length >= 5) return;
  const next = [
    ...countdownItems.value,
    { id: `cd_${Date.now()}`, mode: "countdown", repeat: "monthly", repeatDay: 15, label: "发薪日", targetDate: "2027-02-06" },
  ];
  syncFirstCountdownToCfg(next);
  emit("select-slide", next.length - 1);
};
const removeCurrentCountdownItem = () => {
  if (countdownItems.value.length <= 1) return;
  const next = countdownItems.value.filter((_, i) => i !== currentCountdownIdx.value);
  syncFirstCountdownToCfg(next);
  emit("select-slide", Math.max(0, currentCountdownIdx.value - 1));
};

// Wallet
const activeWalletList = computed(() => (props.wallets || []).filter((w) => w && !w.archived));
const activeWalletIds = computed(() => {
  const list = props.rawCard?.cfg?.walletIds;
  if (Array.isArray(list) && list.length) return list.map(String);
  return [String(props.rawCard?.cfg?.walletId || "ALL")];
});
const toggleWallet = (idStr) => {
  if (idStr === "ALL") {
    patchCfg({ walletId: "ALL", walletIds: [] });
    return;
  }
  const cur = activeWalletIds.value.filter((x) => x !== "ALL");
  const idx = cur.indexOf(idStr);
  if (idx >= 0) {
    if (cur.length <= 1) return;
    cur.splice(idx, 1);
  } else {
    cur.push(idStr);
  }
  patchCfg({ walletId: cur[0] || "ALL", walletIds: cur });
};

// Wish
const activeWishList = computed(() => (props.wishes || []).filter(Boolean));
const activeWishIds = computed(() => {
  const list = props.rawCard?.cfg?.wishIds;
  if (Array.isArray(list) && list.length) {
    return list.map(String).filter((x) => x && x !== "AUTO" && x !== "ALL");
  }
  const single = String(props.rawCard?.cfg?.wishId || "AUTO").trim();
  if (single && single !== "AUTO" && single !== "ALL") return [single];
  return [];
});
const toggleWish = (idStr) => {
  const cur = [...activeWishIds.value];
  const idx = cur.indexOf(idStr);
  if (idx >= 0) cur.splice(idx, 1);
  else cur.push(idStr);
  patchCfg({ wishId: cur.length ? cur[0] : "AUTO", wishIds: cur });
};

// Calculator
const activeCalcList = computed(() => (props.calculators || []).filter((c) => c && !c.archived));
const toggleCalc = (idStr) => {
  const cur = Array.isArray(props.rawCard?.cfg?.calculatorIds) ? props.rawCard.cfg.calculatorIds.map(String) : [];
  const idx = cur.indexOf(idStr);
  if (idx >= 0) cur.splice(idx, 1);
  else cur.push(idStr);
  patchCfg({ calculatorIds: cur });
};

// Recent
const activeRecentFilters = computed(() => {
  const list = props.rawCard?.cfg?.filters;
  return Array.isArray(list) && list.length ? list : [props.rawCard?.cfg?.filter || "all"];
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
  patchCfg({ filters: cur, filter: cur[0] });
};

// Poster
const posterSlides = computed(() => {
  const cfg = props.rawCard?.cfg || {};
  if (Array.isArray(cfg.slides) && cfg.slides.length) return cfg.slides;
  return [{ id: "ps_0", overlayMode: cfg.overlayMode || "slogan", slogan: cfg.slogan || "", subSlogan: cfg.subSlogan || "" }];
});
const currentPosterIdx = computed(() =>
  Math.max(0, Math.min(posterSlides.value.length - 1, props.activeSlideIndex))
);
const currentPosterSlide = computed(() => posterSlides.value[currentPosterIdx.value] || posterSlides.value[0]);
const updatePosterSlide = (patch) => {
  const list = posterSlides.value.map((s, i) => (i === currentPosterIdx.value ? { ...s, ...patch } : s));
  const first = list[0] || {};
  patchCfg({
    slides: list,
    overlayMode: first.overlayMode,
    slogan: first.slogan,
    subSlogan: first.subSlogan,
  });
};
const addPosterSlide = () => {
  if (posterSlides.value.length >= 5) return;
  const next = [
    ...posterSlides.value,
    { id: `ps_${Date.now()}`, overlayMode: "slogan", slogan: "", subSlogan: "" },
  ];
  patchCfg({ slides: next });
  emit("select-slide", next.length - 1);
};
const removeCurrentPosterSlide = () => {
  if (posterSlides.value.length <= 1) return;
  const next = posterSlides.value.filter((_, i) => i !== currentPosterIdx.value);
  const first = next[0] || {};
  patchCfg({
    slides: next,
    overlayMode: first.overlayMode,
    slogan: first.slogan,
    subSlogan: first.subSlogan,
  });
  emit("select-slide", Math.max(0, currentPosterIdx.value - 1));
};
</script>

<style lang="scss" scoped>
.dlp-wrap {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  padding-bottom: 10rpx;
}
.dlp-seg-2 {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 10rpx;
  padding: 6rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f3f7fb);
}
.dlp-seg-opt {
  height: 64rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.dlp-seg-opt.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-accent-solid, #ff5c93);
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.08);
}
.dlp-stack {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.dlp-block {
  padding: 14rpx 16rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f6f9fc);
}
.dlp-head-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.dlp-label {
  display: block;
  margin-bottom: 12rpx;
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dlp-label.no-mb {
  margin-bottom: 0;
}
.dlp-sub-label {
  display: block;
  margin: 14rpx 0 8rpx;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.dlp-add-mini {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-accent-solid, #ff5c93);
  font-size: 22rpx;
  font-weight: 800;
}
.dlp-grid-2 {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 10rpx;
}
.dlp-grid-3 {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10rpx;
}
.dlp-grid-4 {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10rpx;
}
.dlp-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.dlp-chip {
  padding: 12rpx 20rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.dlp-chip.center {
  padding: 12rpx 8rpx;
  text-align: center;
}
.dlp-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff5c93);
  color: var(--theme-accent-solid, #ff5c93);
}
.dlp-pos-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10rpx;
}
.dlp-pos-hint {
  display: block;
  margin-top: 10rpx;
  font-size: 20rpx;
  line-height: 1.45;
  color: var(--theme-text-muted, #7a93aa);
}
.dlp-weekday-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 8rpx;
}
.dlp-weekday-chip {
  height: 60rpx;
  border-radius: 14rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.dlp-weekday-chip.active {
  background: var(--theme-accent-solid, #ff5c93);
  border-color: var(--theme-accent-solid, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
}
.dlp-cycle-preview {
  margin-top: 10rpx;
  padding: 12rpx 16rpx;
  border-radius: 14rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 21rpx;
  font-weight: 600;
  line-height: 1.45;
}
.dlp-pos-cell {
  height: 68rpx;
  box-sizing: border-box;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
}
.dlp-pos-cell.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff5c93);
}
.dlp-pos-dot {
  width: 12rpx;
  height: 12rpx;
  border-radius: 50%;
  background: var(--theme-text-muted, #94a3b8);
  flex-shrink: 0;
}
.dlp-pos-spread-dots {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: space-between;
  height: 22rpx;
  flex-shrink: 0;
}
.dlp-pos-sdot {
  width: 8rpx;
  height: 8rpx;
  border-radius: 50%;
  background: var(--theme-text-muted, #94a3b8);
}
.dlp-pos-cell.active .dlp-pos-dot,
.dlp-pos-cell.active .dlp-pos-sdot {
  background: var(--theme-accent-solid, #ff5c93);
}
.dlp-pos-lbl {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
  white-space: nowrap;
}
.dlp-sw-scroll {
  width: 100%;
  white-space: nowrap;
}
.dlp-sw-row {
  display: inline-flex;
  gap: 14rpx;
  padding: 4rpx 2rpx;
}
.dlp-swatch {
  width: 58rpx;
  height: 58rpx;
  border-radius: 50%;
  border: 3rpx solid rgba(15, 23, 42, 0.12);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  box-sizing: border-box;
}
.dlp-swatch.active {
  border: 4rpx solid var(--theme-accent-solid, #ff5c93);
  transform: scale(1.06);
}
.dlp-swatch.auto {
  background: var(--theme-card-solid, #ffffff);
}
.dlp-auto-txt {
  font-size: 20rpx;
  font-weight: 800;
  color: var(--theme-text-sub, #5a7c9a);
}
.dlp-slider-box {
  margin-top: 12rpx;
  padding: 10rpx 14rpx 4rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #ffffff);
}
.dlp-slider-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.dlp-slider-name {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.dlp-slider-val {
  font-size: 23rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff5c93);
}
.dlp-slider {
  margin: 8rpx 0 4rpx;
}
.dlp-input {
  width: 100%;
  height: 76rpx;
  padding: 0 20rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.1));
  font-size: 25rpx;
  color: var(--theme-text-main, #2f4860);
  box-sizing: border-box;
}
.dlp-picker {
  height: 76rpx;
  padding: 0 20rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.1));
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.dlp-picker-arrow {
  font-size: 30rpx;
  color: var(--theme-text-muted, #8a9db2);
}
.dlp-del-btn {
  margin-top: 14rpx;
  height: 68rpx;
  border-radius: 16rpx;
  background: rgba(239, 68, 68, 0.1);
  color: #ef4444;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  font-weight: 700;
}
.dlp-poster-actions {
  margin-top: 14rpx;
  display: flex;
  gap: 10rpx;
}
.dlp-poster-btn {
  flex: 1;
  height: 70rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  font-weight: 800;
}
.dlp-poster-btn.primary {
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
}
.dlp-poster-btn.danger {
  flex: 0 0 160rpx;
  background: rgba(239, 68, 68, 0.1);
  color: #ef4444;
}
.dlp-empty {
  display: block;
  font-size: 23rpx;
  color: var(--theme-text-muted, #7a93aa);
}
</style>
