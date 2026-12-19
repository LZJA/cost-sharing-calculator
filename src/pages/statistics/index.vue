<template>
  <view class="container">
    <view class="status-bar" :style="{ height: statusBarHeight + 'px' }"></view>

    <view class="nav-header" :style="{ minHeight: navHeight + 'px', paddingRight: rightInset + 'px' }">
      <text class="header-title">统计分析</text>
    </view>

    <view class="mode-switch">
      <view class="mode-tab" :class="{ active: activeDomain === 'ledger' }" @tap="activeDomain = 'ledger'">
        <AppIcon name="wallet" :color="activeDomain === 'ledger' ? '#ff6b9d' : '#5a7c9a'" :size="28" />
        <text>记账簿</text>
      </view>
      <view class="mode-tab" :class="{ active: activeDomain === 'split' }" @tap="switchToSplitDomain">
        <AppIcon name="calculator" :color="activeDomain === 'split' ? '#ff6b9d' : '#5a7c9a'" :size="28" />
        <text>分账账单</text>
      </view>
    </view>

    <!-- 记账簿统计视图 -->
    <template v-if="activeDomain === 'ledger'">
      <!-- 账本切换条（个人账本 / 共享账本）+ 导出/月报 -->
      <view v-if="books.length" class="book-bar">
        <view class="book-pill" @tap="bookModalVisible = true">
          <view class="book-pill-badge" :style="{ background: bookVisual(currentBook).bg }">
            <AppIcon :name="bookVisual(currentBook).icon" :color="bookVisual(currentBook).color" :size="24" />
          </view>
          <text class="book-pill-name">{{ currentBook?.name || "个人账本" }}</text>
          <text v-if="!isPersonalBook && currentBook" class="book-pill-badge-text">共享·{{ currentBook.memberCount }}人</text>
          <text class="iconfont icon-a-icon-down book-pill-caret"></text>
        </view>
        <view class="book-bar-actions">
          <view class="stats-tool-btn" @tap="handleExportStatsExcel">
            <AppIcon name="download" color="#5a7c9a" :size="22" />
            <text>Excel</text>
          </view>
          <view class="stats-tool-btn primary" @tap="handleGenerateStatsPoster">
            <AppIcon name="image" color="#d64580" :size="22" />
            <text>月报图</text>
          </view>
          <text v-if="!isPersonalBook && currentBook" class="book-manage-btn" @tap="openBookMembers">同伴 ›</text>
        </view>
      </view>

      <!-- 按月 / 按年切换 + 时间选择 -->
      <view class="period-bar">
        <view class="granularity-tabs">
          <view class="gran-tab" :class="{ active: periodType === 'MONTH' }" @tap="setPeriodType('MONTH')">按月</view>
          <view class="gran-tab" :class="{ active: periodType === 'YEAR' }" @tap="setPeriodType('YEAR')">按年</view>
        </view>
        <view class="period-nav">
          <view class="nav-arrow" @tap="shiftPeriod(-1)">
            <AppIcon name="chevron-left" color="#5a7c9a" :size="28" :stroke-width="2.4" />
          </view>
          <text class="period-label">{{ periodType === "MONTH" ? `${year}年${month}月` : `${year}年` }}</text>
          <view class="nav-arrow" @tap="shiftPeriod(1)">
            <AppIcon name="chevron-right" color="#5a7c9a" :size="28" :stroke-width="2.4" />
          </view>
        </view>
      </view>

      <!-- 共享账本按成员查看统计 -->
      <scroll-view
        v-if="!isPersonalBook && stats.memberStats?.length"
        class="member-filter-scroll"
        scroll-x
        :show-scrollbar="false"
      >
        <view class="member-filter-row">
          <view
            class="member-chip"
            :class="{ active: selectedMemberId === null }"
            @tap="selectMemberFilter(null)"
          >
            <text class="member-chip-name">全部成员</text>
          </view>
          <view
            v-for="m in stats.memberStats"
            :key="m.accountId"
            class="member-chip"
            :class="{ active: isMemberSelected(m.accountId) }"
            @tap="selectMemberFilter(m.accountId)"
          >
            <view class="member-chip-avatar">{{ m.displayName ? [...m.displayName][0] : "友" }}</view>
            <text class="member-chip-name">{{ isCurrentUser(m.accountId) ? `${m.displayName}(我)` : m.displayName }}</text>
            <text class="member-chip-amt">¥{{ formatCompactMoney(m.expense) || "0" }}</text>
          </view>
        </view>
      </scroll-view>

      <!-- 核心指标卡 -->
      <view class="kpi-grid">
        <view class="kpi-card primary">
          <view class="kpi-head-row">
            <text class="kpi-label">
              {{
                selectedMemberName
                  ? `${selectedMemberName} · ${memberCompareMode === "PAID" ? "先行垫付" : "实际承担"}`
                  : (periodType === "MONTH"
                    ? (periodPhase.isCurrent ? "本月总支出" : `${month}月总支出`)
                    : (periodPhase.isCurrent ? "本年总支出" : `${year}年总支出`))
              }}
            </text>
            <text v-if="selectedMemberId !== null" class="kpi-reset-pill" @tap="selectMemberFilter(null)">
              看全员 ›
            </text>
          </view>
          <text class="kpi-val">¥{{ formatMoney(stats.totalExpense) }}</text>
          <text class="kpi-sub" :class="kpiComparison.tone">
            {{ kpiComparison.text }}
          </text>
        </view>
        <view class="kpi-card">
          <text class="kpi-label">总收入</text>
          <text class="kpi-val income">¥{{ formatMoney(stats.totalIncome) }}</text>
          <text class="kpi-sub">结余 ¥{{ formatMoney(stats.balance) }}</text>
        </view>
        <view class="kpi-card">
          <text class="kpi-label">{{ periodType === "MONTH" ? "日均支出" : "月均支出" }}</text>
          <text class="kpi-val">¥{{ formatMoney(stats.avgExpense) }}</text>
          <text class="kpi-sub">共 {{ stats.entryCount }} 笔</text>
        </view>
      </view>

      <!-- 月度预算达成卡片（仅月度且已设置预算时展示） -->
      <view v-if="periodType === 'MONTH' && hasBudget" class="section-card budget-stats-card">
        <view class="card-head">
          <view class="card-title-row">
            <AppIcon name="target" :color="statsBudgetColor" :size="30" />
            <text class="card-title">{{ periodPhase.isCompleted ? "月度预算达成" : "月度预算进度" }}</text>
          </view>
          <text class="budget-stats-badge" :class="statsBudgetClass">
            {{
              stats.budget.status === "EXCEEDED"
                ? "已超支"
                : (periodPhase.isCompleted
                  ? "预算达标"
                  : (stats.budget.status === "WARNING" ? "接近上限" : "节奏健康"))
            }} · {{ stats.budget.usedPercent }}%
          </text>
        </view>
        <view class="budget-stats-nums">
          <text class="budget-stats-main">
            已花 ¥{{ formatMoney(stats.budget.used) }} / 预算 ¥{{ formatMoney(stats.budget.monthlyBudget) }}
          </text>
          <text class="budget-stats-sub" :class="statsBudgetClass">
            {{
              stats.budget.status === "EXCEEDED"
                ? `超支 ¥${formatMoney(Math.abs(stats.budget.remaining))}`
                : (periodPhase.isCompleted
                  ? `结余预算 ¥${formatMoney(stats.budget.remaining)}`
                  : `剩余 ¥${formatMoney(stats.budget.remaining)}（日均可用 ¥${formatMoney(stats.budget.dailyAvailable)}）`)
            }}
          </text>
        </view>
        <view class="rank-track">
          <view
            class="rank-bar"
            :style="{
              width: Math.min(100, Number(stats.budget.usedPercent || 0)) + '%',
              background: statsBudgetColor,
            }"
          ></view>
        </view>
        <view v-if="stats.budget.categoryProgress?.length" class="cat-budget-progress-list">
          <view v-for="cb in stats.budget.categoryProgress" :key="cb.categoryKey" class="cat-bp-row">
            <text class="cat-bp-name">{{ cb.categoryName }}</text>
            <text class="cat-bp-val" :class="cb.status === 'EXCEEDED' ? 'exceeded' : cb.status === 'WARNING' ? 'warning' : ''">
              ¥{{ formatMoney(cb.used) }} / ¥{{ formatMoney(cb.budget) }} ({{ cb.usedPercent }}%)
            </text>
          </view>
        </view>
      </view>

      <!-- 账单小结卡片（进行中进度管控 / 已完结复盘；月初样本不足且无预算预警时自动隐藏） -->
      <view v-if="ledgerSummary" class="section-card summary-digest-card">
        <view class="card-head">
          <view class="card-title-row">
            <AppIcon name="file-text" color="#ff6b9d" :size="30" />
            <text class="card-title">{{ ledgerSummary.title }}</text>
          </view>
          <text class="digest-badge" :class="ledgerSummary.badge.tone">
            {{ ledgerSummary.badge.text }}
          </text>
        </view>

        <text class="digest-headline">{{ ledgerSummary.headline }}</text>

        <view v-if="ledgerSummary.tags.length" class="digest-tags">
          <text
            v-for="(tag, idx) in ledgerSummary.tags"
            :key="'t' + idx"
            class="digest-tag"
            :class="tag.tone"
          >{{ tag.label }}</text>
        </view>

        <view class="digest-highlights">
          <view v-for="(item, idx) in ledgerSummary.highlights" :key="'h' + idx" class="digest-row">
            <text class="digest-pill" :class="item.tone">{{ item.label }}</text>
            <text class="digest-text">{{ item.text }}</text>
          </view>
        </view>

        <view v-if="ledgerSummary.tips.length" class="digest-tips">
          <view class="tips-title-row">
            <AppIcon name="lightbulb" color="#d64580" :size="26" />
            <text class="tips-title">实用建议</text>
          </view>
          <text v-for="(tip, idx) in ledgerSummary.tips" :key="'s' + idx" class="tip-line">
            {{ idx + 1 }}. {{ tip }}
          </text>
        </view>
      </view>

      <!-- 共享账本：成员支出对比（支持分账后「实际承担」与「先行垫付」双视角切换） -->
      <view v-if="!stats.personal && stats.memberStats?.length" class="section-card member-compare-card">
        <view class="card-head">
          <view class="card-title-row">
            <AppIcon name="users" color="#4e8587" :size="30" />
            <text class="card-title">成员支出对比</text>
          </view>
          <view class="member-head-right">
            <view v-if="hasCustomMemberSplit" class="mini-switch">
              <text
                class="mini-btn"
                :class="{ active: memberCompareMode === 'BORNE' }"
                @tap="switchMemberCompareMode('BORNE')"
              >实担</text>
              <text
                class="mini-btn"
                :class="{ active: memberCompareMode === 'PAID' }"
                @tap="switchMemberCompareMode('PAID')"
              >垫付</text>
            </view>
            <text
              v-if="periodType === 'MONTH' && bookTotalExpense > 0"
              class="settle-shortcut"
              @tap="openMonthlySettlementFromStats"
            >
              {{ stats.defaultCalculatorName ? `用「${stats.defaultCalculatorName}」结算 ›` : "一键月度结算 ›" }}
            </text>
            <text v-else class="card-hint">点击查看单人统计</text>
          </view>
        </view>
        <view class="rank-list">
          <view
            v-for="(member, idx) in displayedMemberStats"
            :key="member.accountId || idx"
            class="rank-item clickable-row member-stat-row"
            :class="{ 'is-selected': isMemberSelected(member.accountId) }"
            @tap="toggleMemberFilter(member.accountId)"
          >
            <view class="member-stat-avatar" :style="{ background: memberAvatarBg(idx) }">
              <text>{{ member.displayName ? [...member.displayName][0] : "友" }}</text>
            </view>
            <view class="rank-main">
              <view class="rank-top">
                <view class="member-name-line">
                  <text class="rank-name">{{ isCurrentUser(member.accountId) ? `${member.displayName}(我)` : member.displayName }}</text>
                  <text class="member-role-tag" :class="{ former: member.role === 'FORMER' }">
                    {{ member.role === "OWNER" ? "创建者" : member.role === "FORMER" ? "已退出" : "同伴" }}
                  </text>
                  <text v-if="isMemberSelected(member.accountId)" class="member-active-tag">查看中</text>
                  <text class="rank-count">({{ member.displayCount }}笔)</text>
                </view>
                <text class="rank-amount">¥{{ formatMoney(member.displayAmount) }} · {{ member.displayPct }}%</text>
              </view>
              <view class="rank-track">
                <view
                  class="rank-bar"
                  :style="rankBarStyle(member.displayPct, barColor(idx), member.displayAmount)"
                ></view>
              </view>
              <text v-if="hasCustomMemberSplit && member.settlementHint" class="member-split-sub">
                {{ member.settlementHint }}
              </text>
              <text v-if="Number(member.income) > 0" class="member-income-sub">
                本期收入 +¥{{ formatMoney(member.income) }}
              </text>
            </view>
          </view>
        </view>
      </view>

      <!-- 趋势柱状图（超轻量无依赖可视化） -->
      <view class="section-card">
        <view class="card-head">
          <view class="card-title-row">
            <AppIcon name="chart-bar" color="#5a7c9a" :size="30" />
            <text class="card-title">{{ periodType === "MONTH" ? "每日支出趋势" : "月度支出趋势" }}</text>
          </view>
          <text
            v-if="selectedTrendPoint && Number(selectedTrendPoint.expense) > 0"
            class="trend-focus clickable"
            @tap="openTrendDrilldown(selectedTrendPoint, selectedTrendIdx)"
          >
            {{ selectedTrendPoint.label }}：支 ¥{{ formatMoney(selectedTrendPoint.expense) }} · 明细 ›
          </text>
          <text v-else-if="selectedTrendPoint" class="trend-focus">
            {{ selectedTrendPoint.label }}：支 ¥{{ formatMoney(selectedTrendPoint.expense) }}
          </text>
        </view>
        <view v-if="!hasExpenseData" class="empty-inline">本期暂无支出数据</view>
        <scroll-view v-else class="bar-scroll" scroll-x>
          <view class="bar-chart">
            <view
              v-for="(point, idx) in stats.trend"
              :key="point.label"
              class="bar-col"
              :class="{ active: selectedTrendIdx === idx }"
              @tap="selectedTrendIdx = idx"
            >
              <text v-if="point.expense > 0" class="bar-val">{{ formatCompactMoney(point.expense) }}</text>
              <view class="bar-track">
                <view class="bar-fill" :style="{ height: barHeightPercent(point.expense) + '%' }"></view>
              </view>
              <text class="bar-label">{{ point.label.replace("日", "") }}</text>
            </view>
          </view>
        </scroll-view>
      </view>

      <!-- 一级大类占比排行（点击可展开二级细分类目与消费占比，再点看具体流水） -->
      <view class="section-card">
        <view class="card-head">
          <view class="card-title-row">
            <AppIcon name="pie-chart" color="#5a7c9a" :size="30" />
            <text class="card-title">分类占比排行</text>
          </view>
          <view class="mini-switch">
            <text class="mini-btn" :class="{ active: rankType === 'EXPENSE' }" @tap="switchRankType('EXPENSE')">支出</text>
            <text class="mini-btn" :class="{ active: rankType === 'INCOME' }" @tap="switchRankType('INCOME')">收入</text>
          </view>
        </view>
        <view v-if="!activeCategoryGroups.length" class="empty-inline">暂无分类统计数据</view>
        <view v-else class="rank-list">
          <view
            v-for="(grp, idx) in activeCategoryGroups"
            :key="idx"
            class="group-rank-block"
          >
            <view
              class="rank-item clickable-row"
              :class="{ 'is-expanded': isGroupExpanded(grp.groupKey) }"
              @tap="onGroupRowTap(grp)"
            >
              <view class="rank-emoji" :style="{ background: catVisual(grp.groupKey).bg }">
                <AppIcon :name="catVisual(grp.groupKey).icon" :color="catVisual(grp.groupKey).color" :size="34" />
              </view>
              <view class="rank-main">
                <view class="rank-top">
                  <view class="rank-name-wrap">
                    <text class="rank-name">{{ grp.groupName }} <text class="rank-count">({{ grp.count }}笔)</text></text>
                    <view v-if="hasExpandableChildren(grp)" class="sub-expand-pill">
                      <text>{{ isGroupExpanded(grp.groupKey) ? "收起" : `${grp.children.length}个子类` }}</text>
                      <text
                        class="iconfont sub-expand-caret"
                        :class="isGroupExpanded(grp.groupKey) ? 'icon-icon-top' : 'icon-a-icon-down'"
                      ></text>
                    </view>
                  </view>
                  <text class="rank-amount">
                    ¥{{ formatMoney(grp.amount) }} · {{ grp.percentage }}%{{ hasExpandableChildren(grp) ? "" : " ›" }}
                  </text>
                </view>
                <view class="rank-track">
                  <view
                    class="rank-bar"
                    :style="rankBarStyle(grp.percentage, barColor(idx), grp.amount)"
                  ></view>
                </view>
              </view>
            </view>

            <!-- 展开后的二级细分类目消费明细 -->
            <view v-if="isGroupExpanded(grp.groupKey) && grp.children?.length" class="sub-rank-box">
              <view
                v-for="(sub, subIdx) in grp.children"
                :key="subIdx"
                class="sub-rank-row"
                @tap="openCategoryDrilldown(sub)"
              >
                <view class="sub-rank-icon" :style="{ background: catVisual(sub.categoryKey).bg }">
                  <AppIcon :name="catVisual(sub.categoryKey).icon" :color="catVisual(sub.categoryKey).color" :size="26" />
                </view>
                <view class="sub-rank-main">
                  <view class="sub-rank-top">
                    <text class="sub-rank-name">{{ sub.categoryName }} <text class="rank-count">({{ sub.count }}笔)</text></text>
                    <view class="sub-rank-vals">
                      <text class="sub-rank-amt">¥{{ formatMoney(sub.amount) }}</text>
                      <text class="sub-rank-pct">占{{ grp.groupName }} {{ sub.groupPercentage }}% ›</text>
                    </view>
                  </view>
                  <view class="sub-rank-track">
                    <view
                      class="sub-rank-bar"
                      :style="rankBarStyle(sub.groupPercentage, catVisual(sub.categoryKey).color, sub.amount)"
                    ></view>
                  </view>
                </view>
              </view>

              <view class="sub-rank-footer" @tap="openGroupDrilldown(grp)">
                <text>查看「{{ grp.groupName }}」全部 {{ grp.count }} 笔账单明细 ›</text>
              </view>
            </view>
          </view>
        </view>
      </view>

      <!-- 本期大额支出 Top 10 -->
      <view v-if="stats.topExpenses?.length" class="section-card">
        <view class="card-head">
          <view class="card-title-row">
            <AppIcon name="flame" color="#ff6b9d" :size="30" />
            <text class="card-title">单笔支出排行 Top 10</text>
          </view>
          <text class="card-hint">可一键去分账</text>
        </view>
        <view v-for="(entry, idx) in stats.topExpenses.slice(0, 10)" :key="idx" class="top-row">
          <text class="top-index">{{ idx + 1 }}</text>
          <view class="top-icon-badge" :style="{ background: catVisual(entry.categoryKey).bg }">
            <AppIcon :name="catVisual(entry.categoryKey).icon" :color="catVisual(entry.categoryKey).color" :size="30" />
          </view>
          <view class="top-info">
            <text class="top-title">{{ entry.title }}</text>
            <text class="top-date">
              {{ entry.entryDate }} · {{ entry.categoryName }}{{ !stats.personal && entry.recorderName ? ` · ${entry.splitShares?.length ? `${entry.recorderName}垫付` : entry.recorderName}` : "" }}{{ hasSplitAmountDiff(entry) ? ` · 原账¥${formatMoney(entry.amount)}` : "" }}
            </text>
          </view>
          <text class="top-amount">¥{{ formatMoney(statsEntryAmount(entry)) }}</text>
          <text class="top-split" @tap="openSplitPicker(entry)">分账</text>
        </view>
      </view>
    </template>

    <!-- 分账账单统计入口 -->
    <template v-else>
      <view class="section-card split-entry-card">
        <view class="split-hero-badge">
          <AppIcon name="chart-bar" color="#ff6b9d" :size="56" />
        </view>
        <text class="split-hero-title">分账计算器深度图表统计</text>
        <text class="split-hero-desc">查看各分账计算器的月度趋势折线图、费用构成饼图、成员分摊占比及生成分享报表海报。</text>
        <button class="split-open-btn" @tap="openFullSplitStatistics">进入分账统计报表 →</button>
      </view>

      <view v-if="calculators.length" class="section-card">
        <text class="card-title">我的分账计算器</text>
        <view v-for="calc in calculators" :key="calc.id" class="calc-link-row" @tap="openFullSplitStatistics">
          <text class="calc-icon">{{ calc.avatar || "📒" }}</text>
          <view class="calc-copy">
            <text class="calc-name">{{ calc.name }}</text>
            <text class="calc-desc">{{ calc.description || "查看历史账单与趋势图表" }}</text>
          </view>
          <text class="calc-arrow">查看 ›</text>
        </view>
      </view>
    </template>

    <!-- 账本切换弹窗 -->
    <view v-if="bookModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="bookModalVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <text class="sheet-title">选择要统计的账本</text>
          <text class="sheet-close" @tap="bookModalVisible = false">✕</text>
        </view>
        <scroll-view class="sheet-body" scroll-y>
          <view class="sheet-body-inner">
              <view
                v-for="b in books"
                :key="b.id"
                class="calc-link-row"
                :class="{ 'book-row-active': currentBook && String(currentBook.id) === String(b.id) }"
                @tap="switchStatsBook(b)"
              >
                <view class="book-opt-badge" :style="{ background: bookVisual(b).bg }">
                  <AppIcon :name="bookVisual(b).icon" :color="bookVisual(b).color" :size="30" />
                </view>
                <view class="calc-copy">
                  <text class="calc-name">{{ b.name }}</text>
                  <text class="calc-desc">{{ b.personal ? "个人私密账本" : `共享账本 · ${b.memberCount}人共记` }}</text>
                </view>
                <text class="calc-arrow">{{ currentBook && String(currentBook.id) === String(b.id) ? "当前 ✓" : "切换 ›" }}</text>
              </view>
          </view>
        </scroll-view>
      </view>
    </view>

    <!-- 分账计算器选择弹窗 -->
    <view v-if="splitModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="splitModalVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <text class="sheet-title">选择分账计算器</text>
          <text class="sheet-close" @tap="splitModalVisible = false">✕</text>
        </view>
        <scroll-view class="sheet-body" scroll-y>
          <view class="sheet-body-inner">
          <view v-for="calc in sortedCalculators" :key="calc.id" class="calc-link-row" @tap="goSplit(calc)">
            <text class="calc-icon">{{ calc.avatar || "📒" }}</text>
            <view class="calc-copy">
              <view class="member-name-line">
                <text class="calc-name">{{ calc.name }}</text>
                <text v-if="stats.defaultCalculatorId && String(stats.defaultCalculatorId) === String(calc.id)" class="default-tag">账本默认</text>
              </view>
              <text class="calc-desc">{{ calc.description || "点击带入金额去分账" }}</text>
            </view>
            <text class="calc-arrow">分账 ›</text>
          </view>
          </view>
        </scroll-view>
      </view>
    </view>
    <!-- 统计分类/日期下钻明细弹窗 -->
    <view v-if="drilldownVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="drilldownVisible = false"></view>
      <view class="modal-sheet tall-sheet">
        <view class="sheet-header">
          <view>
            <text class="sheet-title">{{ drilldownTitle }}</text>
            <text class="sheet-sub">{{ drilldownSub }}</text>
          </view>
          <text class="sheet-close" @tap="drilldownVisible = false">✕</text>
        </view>
        <view class="sheet-body-wrap">
          <scroll-view class="sheet-body-scroll" scroll-y :lower-threshold="120" @scrolltolower="loadMoreDrilldown">
            <view class="sheet-body-inner">
              <view v-if="drilldownLoading && !drilldownEntries.length" class="empty-inline">正在加载明细…</view>
              <view v-else-if="!drilldownEntries.length" class="empty-inline">暂无匹配明细记录</view>
              <view v-else class="drilldown-list">
                <view v-for="entry in drilldownEntries" :key="entry.id" class="drilldown-row">
                  <view class="top-icon-badge" :style="{ background: catVisual(entry.categoryKey).bg }">
                    <AppIcon :name="catVisual(entry.categoryKey).icon" :color="catVisual(entry.categoryKey).color" :size="30" />
                  </view>
                  <view class="top-info">
                    <text class="top-title">{{ entry.title }}</text>
                    <text class="top-date">
                      {{ entry.entryDate }} · {{ entry.categoryName }}{{ !stats.personal && entry.recorderName ? ` · ${entry.splitShares?.length ? `${entry.recorderName}垫付` : entry.recorderName}` : "" }}{{ hasSplitAmountDiff(entry) ? ` · 原账¥${formatMoney(entry.amount)}` : "" }}
                    </text>
                  </view>
                  <text class="top-amount" :class="{ income: entry.type === 'INCOME' }">
                    {{ entry.type === "INCOME" ? "+" : "-" }}¥{{ formatMoney(statsEntryAmount(entry)) }}
                  </text>
                  <text v-if="entry.type === 'EXPENSE'" class="top-split" @tap="splitFromDrilldown(entry)">分账</text>
                </view>
                <view v-if="drilldownHasMore" class="drilldown-load-more" @tap="loadMoreDrilldown">
                  <text>{{ drilldownLoading ? "正在加载更多…" : `上滑自动加载更多（已显示 ${drilldownEntries.length} / ${drilldownTotal} 笔）` }}</text>
                </view>
                <view v-else-if="drilldownTotal > 30" class="drilldown-load-end">
                  <text>已全部加载 · 共 {{ drilldownTotal }} 笔</text>
                </view>
              </view>
            </view>
          </scroll-view>
        </view>
      </view>
    </view>

    <!-- 离屏月报长图画布 -->
    <canvas
      canvas-id="statsPosterCanvas"
      class="offscreen-canvas"
      :style="{ width: '360px', height: '900px' }"
    ></canvas>
  </view>
</template>

<script setup>
import { computed, getCurrentInstance, onMounted, ref } from "vue";
import { onShareAppMessage, onShareTimeline, onShow } from "@dcloudio/uni-app";
import dayjs from "dayjs";
import api from "@/api/costSharingApi.js";
import { trackEvent } from "@/utils/analytics.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { getBookVisual, getCategoryVisual } from "@/utils/icons.js";
import { navigationLayout } from "@/utils/navigation.js";
import {
  budgetStatusColor,
  buildCategoryGroupStatsFallback,
  buildLedgerSummary,
  buildSplitPrefill,
  exportExcelFile,
  formatCompactMoney,
  formatDateISO,
  formatExpenseComparison,
  formatMoney,
  resolveActiveLedgerBook,
  resolveStatsPeriodPhase,
  savePendingSplitTransfer,
  selectMonthlySettlementEntries,
  setActiveLedgerBookId,
  sortCalculatorsForBook,
} from "@/utils/ledger.js";
import { generateMonthlyReportPoster } from "@/utils/ledgerPoster.js";

const pageInstance = getCurrentInstance();

const statusBarHeight = ref(20);
const navHeight = ref(44);
const rightInset = ref(100);
const activeDomain = ref("ledger");
const periodType = ref("MONTH");
const year = ref(dayjs().year());
const month = ref(dayjs().month() + 1);
const rankType = ref("EXPENSE");
const selectedTrendIdx = ref(-1);

const books = ref([]);
const activeBookId = ref(null);
const bookModalVisible = ref(false);
const currentAccount = ref(null);
const selectedMemberId = ref(null);
const memberCompareMode = ref("BORNE");
const currentBook = computed(() => resolveActiveLedgerBook(books.value, activeBookId.value));
const isPersonalBook = computed(() => !currentBook.value || currentBook.value.personal !== false);

const isCurrentUser = (accountId) =>
  currentAccount.value?.id != null && String(currentAccount.value.id) === String(accountId);
const isMemberSelected = (accountId) =>
  selectedMemberId.value !== null && String(selectedMemberId.value) === String(accountId);

const selectedMemberName = computed(() => {
  if (isPersonalBook.value || selectedMemberId.value === null) return "";
  const found = (stats.value.memberStats || []).find((m) => String(m.accountId) === String(selectedMemberId.value));
  return found?.displayName || stats.value.selectedMemberName || "";
});

const bookTotalExpense = computed(() => {
  const members = stats.value.memberStats || [];
  if (members.length) {
    return members.reduce((sum, m) => sum + Number(m.expense || 0), 0);
  }
  return Number(stats.value.totalExpense || 0);
});

const hasCustomMemberSplit = computed(() =>
  (stats.value.memberStats || []).some(
    (m) => m?.hasSplitShares || (m?.paidExpense != null && Math.abs(Number(m.paidExpense) - Number(m.expense || 0)) >= 0.01)
  )
);

const displayedMemberStats = computed(() => {
  const list = Array.isArray(stats.value.memberStats) ? stats.value.memberStats : [];
  const isPaid = memberCompareMode.value === "PAID";
  return list
    .map((m) => {
      const borne = Number(m?.expense || 0);
      const paid = Number(m?.paidExpense != null ? m.paidExpense : borne);
      const borneCnt = Number(m?.count || 0);
      const paidCnt = Number(m?.paidCount != null ? m.paidCount : borneCnt);
      const bornePct = Number(m?.expensePercentage || 0);
      const paidPct = Number(m?.paidPercentage != null ? m.paidPercentage : bornePct);
      const net = Number(m?.netSettlement != null ? m.netSettlement : (paid - borne));
      let settlementHint = "";
      if (hasCustomMemberSplit.value) {
        const netLabel = net > 0.005
          ? `待收回 +¥${formatMoney(net)}`
          : (net < -0.005 ? `需补转 ¥${formatMoney(Math.abs(net))}` : "垫付与实担持平");
        settlementHint = isPaid
          ? `分账后实担 ¥${formatMoney(borne)}（${bornePct}%） · ${netLabel}`
          : `先行垫付 ¥${formatMoney(paid)}（${paidCnt}笔） · ${netLabel}`;
      }
      return {
        ...m,
        displayAmount: isPaid ? paid : borne,
        displayCount: isPaid ? paidCnt : borneCnt,
        displayPct: isPaid ? paidPct : bornePct,
        settlementHint,
      };
    })
    .sort((a, b) => b.displayAmount - a.displayAmount);
});

const statsEntryAmount = (entry) => {
  if (!entry) return 0;
  if (entry.type === "INCOME") return Number(entry.amount || 0);
  if (entry.effectiveAmount != null && Number.isFinite(Number(entry.effectiveAmount))) {
    return Number(entry.effectiveAmount);
  }
  return Number(entry.amount || 0);
};

const hasSplitAmountDiff = (entry) => {
  if (!entry || entry.type === "INCOME") return false;
  return Math.abs(statsEntryAmount(entry) - Number(entry.amount || 0)) >= 0.01;
};

const stats = ref({
  bookId: null,
  bookName: "个人账本",
  personal: true,
  defaultCalculatorId: null,
  defaultCalculatorName: null,
  periodType: "MONTH",
  totalExpense: 0,
  totalIncome: 0,
  balance: 0,
  avgExpense: 0,
  entryCount: 0,
  previousExpense: 0,
  expenseChangePercent: 0,
  previousSamePeriodExpense: 0,
  samePeriodChangePercent: 0,
  samePeriodCompared: false,
  expenseCategories: [],
  incomeCategories: [],
  expenseCategoryGroups: [],
  incomeCategoryGroups: [],
  memberStats: [],
  trend: [],
  topExpenses: [],
  selectedMemberId: null,
  selectedMemberName: null,
});

const calculators = ref([]);
const splitModalVisible = ref(false);
const targetEntries = ref([]);
const customCategories = ref([]);
const categoryGroups = ref({ expense: [], income: [] });
const expandedGroupKeys = ref({});

// 下钻明细弹窗（服务端分页，年度下钻单请求懒加载）
const DRILLDOWN_PAGE_SIZE = 30;
const drilldownVisible = ref(false);
const drilldownLoading = ref(false);
const drilldownTitle = ref("");
const drilldownSub = ref("");
const drilldownEntries = ref([]);
const drilldownPage = ref(1);
const drilldownTotal = ref(0);
const drilldownHasMore = ref(false);
const drilldownQuery = ref(null);

const palette = ["#ff6b9d", "#5b9bd5", "#4cc9a0", "#f6ad55", "#9f7aea", "#f56565", "#38b2ac"];
const memberBgPalette = ["#e8f6f3", "#fff0f6", "#eef5ff", "#fff6e8", "#f3efff"];
const barColor = (idx) => palette[idx % palette.length];
const rankBarStyle = (percentage, color, amount = 1) => {
  if (Number(amount || 0) <= 0) {
    return `width:0%;background:${color}`;
  }
  const pct = Math.max(0, Math.min(100, Number(percentage || 0)));
  const width = Math.max(2, pct);
  return `width:${width}%;background:${color}`;
};
const memberAvatarBg = (idx) => memberBgPalette[idx % memberBgPalette.length];
const catVisual = (key) => getCategoryVisual(key, [
  ...customCategories.value,
  ...(categoryGroups.value.expense || []),
  ...(categoryGroups.value.income || []),
]);
const bookVisual = (b) => getBookVisual(b?.icon, b?.personal !== false);

const periodPhase = computed(() =>
  resolveStatsPeriodPhase({
    periodType: periodType.value,
    year: year.value,
    month: periodType.value === "MONTH" ? month.value : null,
  })
);
const kpiComparison = computed(() =>
  formatExpenseComparison({
    ...stats.value,
    periodType: periodType.value,
    year: year.value,
    month: periodType.value === "MONTH" ? month.value : null,
  })
);
const hasBudget = computed(
  () =>
    selectedMemberId.value === null &&
    Boolean(stats.value?.budget?.monthlyBudget && Number(stats.value.budget.monthlyBudget) > 0)
);
const ledgerSummary = computed(() =>
  buildLedgerSummary({
    ...stats.value,
    periodType: periodType.value,
    year: year.value,
    month: periodType.value === "MONTH" ? month.value : null,
    selectedMemberId: isPersonalBook.value ? null : selectedMemberId.value,
    selectedMemberName: selectedMemberName.value || null,
  })
);
const statsBudgetColor = computed(() => {
  const s = stats.value?.budget?.status;
  if (periodPhase.value.isCompleted && s === "WARNING") return "#4cc9a0";
  return budgetStatusColor(s);
});
const statsBudgetClass = computed(() => {
  const s = stats.value?.budget?.status;
  if (s === "EXCEEDED") return "exceeded";
  if (s === "WARNING" && !periodPhase.value.isCompleted) return "warning";
  return "";
});

const sortedCalculators = computed(() =>
  sortCalculatorsForBook(calculators.value, stats.value.defaultCalculatorId)
);

const activeCategories = computed(() =>
  rankType.value === "INCOME" ? stats.value.incomeCategories || [] : stats.value.expenseCategories || []
);

const activeCategoryGroups = computed(() => {
  const fromApi = rankType.value === "INCOME"
    ? stats.value.incomeCategoryGroups
    : stats.value.expenseCategoryGroups;
  if (Array.isArray(fromApi) && fromApi.length) {
    return fromApi;
  }
  const groups = rankType.value === "INCOME" ? categoryGroups.value.income : categoryGroups.value.expense;
  return buildCategoryGroupStatsFallback(activeCategories.value, rankType.value, customCategories.value, groups);
});

const isGroupExpanded = (groupKey) => Boolean(expandedGroupKeys.value[groupKey]);
const hasExpandableChildren = (grp) => {
  const children = grp?.children || [];
  if (children.length > 1) return true;
  if (children.length === 1 && children[0].categoryName !== grp.groupName) return true;
  return false;
};

const switchRankType = (nextType) => {
  if (rankType.value === nextType) return;
  rankType.value = nextType;
  expandedGroupKeys.value = {};
};

const onGroupRowTap = (grp) => {
  if (!grp?.groupKey) return;
  if (!hasExpandableChildren(grp)) {
    openGroupDrilldown(grp);
    return;
  }
  expandedGroupKeys.value = {
    ...expandedGroupKeys.value,
    [grp.groupKey]: !expandedGroupKeys.value[grp.groupKey],
  };
};

const maxTrendExpense = computed(() => {
  const values = (stats.value.trend || []).map((p) => Number(p.expense || 0));
  return Math.max(0, ...values);
});

const hasExpenseData = computed(() => maxTrendExpense.value > 0);

const selectedTrendPoint = computed(() => {
  if (selectedTrendIdx.value < 0) return null;
  return (stats.value.trend || [])[selectedTrendIdx.value] || null;
});

const barHeightPercent = (amount) => {
  const max = maxTrendExpense.value;
  if (!max || !amount) return 0;
  return Math.max(6, Math.round((Number(amount) / max) * 100));
};

const loadCurrentAccount = async () => {
  if (currentAccount.value?.id != null) return;
  try {
    currentAccount.value = await api.auth.me();
  } catch (_) {}
};

const loadBooks = async () => {
  try {
    const prevBookId = activeBookId.value;
    const list = await api.ledger.books();
    books.value = Array.isArray(list) ? list : [];
    const resolved = resolveActiveLedgerBook(books.value);
    if (resolved) {
      if (prevBookId !== null && String(prevBookId) !== String(resolved.id)) {
        selectedMemberId.value = null;
      }
      activeBookId.value = resolved.id;
      setActiveLedgerBookId(resolved.id);
      if (resolved.personal !== false) {
        selectedMemberId.value = null;
      }
    }
  } catch (_) {}
};

const loadCategories = async () => {
  try {
    const res = await api.ledger.categories(activeBookId.value);
    customCategories.value = [...(res?.expense || []), ...(res?.income || [])];
    categoryGroups.value = {
      expense: res?.expenseGroups || [],
      income: res?.incomeGroups || [],
    };
  } catch (_) {}
};

const switchStatsBook = async (book) => {
  if (!book) return;
  activeBookId.value = book.id;
  selectedMemberId.value = null;
  setActiveLedgerBookId(book.id);
  bookModalVisible.value = false;
  await Promise.all([loadCategories(), loadStatistics()]);
};

const selectMemberFilter = (memberId) => {
  const nextId = memberId == null ? null : memberId;
  if (String(selectedMemberId.value) === String(nextId) && (selectedMemberId.value === null) === (nextId === null)) {
    return;
  }
  selectedMemberId.value = nextId;
  loadStatistics();
};

const toggleMemberFilter = (memberId) => {
  if (isMemberSelected(memberId)) {
    selectMemberFilter(null);
  } else {
    selectMemberFilter(memberId);
  }
};

const openBookMembers = () => {
  if (!currentBook.value?.id) return;
  uni.navigateTo({ url: `/subpackages/manage/ledgerMembers/index?bookId=${currentBook.value.id}` });
};

const switchMemberCompareMode = (mode) => {
  if (memberCompareMode.value === mode) return;
  memberCompareMode.value = mode;
  if (!isPersonalBook.value && selectedMemberId.value !== null) {
    loadStatistics();
  }
};

const loadStatistics = async () => {
  try {
    const params = { year: year.value };
    if (activeBookId.value != null) params.bookId = activeBookId.value;
    if (periodType.value === "MONTH") params.month = month.value;
    if (!isPersonalBook.value && selectedMemberId.value !== null) {
      params.memberId = selectedMemberId.value;
      params.memberView = memberCompareMode.value;
    }
    const data = await api.ledger.statistics(params);
    stats.value = data || stats.value;
    selectedTrendIdx.value = -1;
    expandedGroupKeys.value = {};
  } catch (_) {}
};

const setPeriodType = (next) => {
  if (periodType.value === next) return;
  periodType.value = next;
  loadStatistics();
};

const shiftPeriod = (delta) => {
  if (periodType.value === "MONTH") {
    const target = dayjs(`${year.value}-${String(month.value).padStart(2, "0")}-01`).add(delta, "month");
    year.value = target.year();
    month.value = target.month() + 1;
  } else {
    year.value += delta;
  }
  loadStatistics();
};

// 一级大类全部流水下钻
const openGroupDrilldown = async (grp) => {
  if (!grp?.groupKey) return;
  await openCategoryDrilldown({
    categoryKey: grp.groupKey,
    categoryName: grp.groupName,
    count: grp.count,
    amount: grp.amount,
  });
};

const fetchDrilldownPage = async (page = 1, append = false) => {
  if (!drilldownQuery.value) return;
  drilldownLoading.value = true;
  try {
    const res = await api.ledger.drilldown({
      ...drilldownQuery.value,
      page,
      pageSize: DRILLDOWN_PAGE_SIZE,
    });
    const list = res?.entries || [];
    drilldownEntries.value = append ? [...drilldownEntries.value, ...list] : list;
    drilldownPage.value = Number(res?.page || page);
    drilldownTotal.value = Number(res?.totalCount ?? drilldownEntries.value.length);
    drilldownHasMore.value = Boolean(res?.hasMore);
  } catch (_) {
  } finally {
    drilldownLoading.value = false;
  }
};

const loadMoreDrilldown = async () => {
  if (drilldownLoading.value || !drilldownHasMore.value) return;
  await fetchDrilldownPage(drilldownPage.value + 1, true);
};

// 分类占比点击下钻（支持一级大类 key 与二级细分类目 key；年度单接口分页拉取）
const openCategoryDrilldown = async (cat) => {
  if (!cat?.categoryKey) return;
  const memberPrefix = selectedMemberName.value ? `${selectedMemberName.value} · ` : "";
  const query = {
    bookId: activeBookId.value,
    year: year.value,
    type: rankType.value,
    categoryKey: cat.categoryKey,
  };
  if (periodType.value === "MONTH") query.month = month.value;
  if (!isPersonalBook.value && selectedMemberId.value !== null) {
    query.memberId = selectedMemberId.value;
    query.memberView = memberCompareMode.value;
  }
  drilldownTitle.value = `${cat.categoryName} · 明细`;
  drilldownSub.value = `${memberPrefix}${periodType.value === "MONTH" ? `${year.value}年${month.value}月` : `${year.value}年`} · 共 ${cat.count} 笔 · ¥${formatMoney(cat.amount)}`;
  drilldownEntries.value = [];
  drilldownPage.value = 1;
  drilldownTotal.value = Number(cat.count || 0);
  drilldownHasMore.value = false;
  drilldownQuery.value = query;
  drilldownVisible.value = true;
  await fetchDrilldownPage(1, false);
};

// 趋势图某日/某月点击下钻
const openTrendDrilldown = async (point, idx) => {
  if (!point || idx < 0) return;
  const memberPrefix = selectedMemberName.value ? `${selectedMemberName.value} · ` : "";
  const query = {
    bookId: activeBookId.value,
    year: year.value,
  };
  if (!isPersonalBook.value && selectedMemberId.value !== null) {
    query.memberId = selectedMemberId.value;
    query.memberView = memberCompareMode.value;
  }
  if (periodType.value === "MONTH") {
    query.month = month.value;
    query.date = formatDateISO(year.value, month.value, idx + 1);
    drilldownTitle.value = `${year.value}年${month.value}月${idx + 1}日 · 明细`;
    drilldownSub.value = `${memberPrefix}当日支出 ¥${formatMoney(point.expense)} · 共 ${point.count} 笔`;
  } else {
    const targetMonth = idx + 1;
    query.month = targetMonth;
    drilldownTitle.value = `${year.value}年${targetMonth}月 · 明细`;
    drilldownSub.value = `${memberPrefix}当月支出 ¥${formatMoney(point.expense)} · 共 ${point.count} 笔`;
  }
  drilldownEntries.value = [];
  drilldownPage.value = 1;
  drilldownTotal.value = Number(point.count || 0);
  drilldownHasMore.value = false;
  drilldownQuery.value = query;
  drilldownVisible.value = true;
  await fetchDrilldownPage(1, false);
};

const splitFromDrilldown = (entry) => {
  drilldownVisible.value = false;
  openSplitPicker(entry);
};

// 统计页直接导出 Excel (.xlsx) & 生成账单报告长图
const handleExportStatsExcel = async () => {
  try {
    const params = { bookId: activeBookId.value, year: year.value };
    if (periodType.value === "MONTH") params.month = month.value;
    if (!isPersonalBook.value && selectedMemberId.value !== null) {
      params.memberId = selectedMemberId.value;
      params.memberView = memberCompareMode.value;
    }
    const res = await api.ledger.exportExcel(params);
    if (!res?.count) {
      uni.showToast({ title: "本期暂无可导出的账单记录", icon: "none" });
      return;
    }
    await exportExcelFile(res.filename, res.base64Content);
  } catch (_) {}
};

const handleGenerateStatsPoster = async () => {
  if (!stats.value?.entryCount) {
    uni.showToast({ title: "本期暂无账单数据可生成报告", icon: "none" });
    return;
  }
  uni.showLoading({ title: "正在生成报告长图…" });
  try {
    const periodLabel = periodType.value === "MONTH" ? `${year.value}年${month.value}月` : `${year.value}年全年`;
    await generateMonthlyReportPoster({
      canvasId: "statsPosterCanvas",
      instance: pageInstance?.proxy,
      stats: {
        ...stats.value,
        selectedMemberName: selectedMemberName.value || stats.value.selectedMemberName || null,
      },
      periodLabel,
    });
  } catch (_) {
    uni.showToast({ title: "生成报告失败，请重试", icon: "none" });
  } finally {
    uni.hideLoading();
  }
};

const loadCalculators = async () => {
  try {
    calculators.value = (await api.calculator.getAll()) || [];
  } catch (_) {}
};

const switchToSplitDomain = () => {
  activeDomain.value = "split";
  loadCalculators();
};

const openFullSplitStatistics = () => {
  uni.navigateTo({ url: "/subpackages/statistics/index" });
};

const openSplitPicker = async (entry) => {
  targetEntries.value = Array.isArray(entry) ? entry : [entry];
  await loadCalculators();
  if (!calculators.value.length) {
    uni.showToast({ title: "请先创建一个分账计算器", icon: "none" });
    return;
  }
  splitModalVisible.value = true;
};

const openMonthlySettlementFromStats = async () => {
  if (!activeBookId.value) return;
  try {
    const [monthData] = await Promise.all([
      api.ledger.getMonth({ bookId: activeBookId.value, year: year.value, month: month.value }),
      loadCalculators(),
    ]);
    const unlinked = selectMonthlySettlementEntries(monthData?.entries || [], true);
    const chosen = unlinked.entries.length ? unlinked : selectMonthlySettlementEntries(monthData?.entries || [], false);
    if (!chosen.entries.length) {
      uni.showToast({ title: "本月暂无可结算支出", icon: "none" });
      return;
    }
    targetEntries.value = chosen.entries;
    const defaultCalc = stats.value.defaultCalculatorId
      ? calculators.value.find((c) => String(c.id) === String(stats.value.defaultCalculatorId))
      : null;
    if (defaultCalc) {
      goSplit(defaultCalc);
      return;
    }
    if (!calculators.value.length) {
      uni.showToast({ title: "请先创建一个分账计算器", icon: "none" });
      return;
    }
    splitModalVisible.value = true;
  } catch (_) {}
};

const goSplit = (calc) => {
  if (!targetEntries.value.length) return;
  savePendingSplitTransfer(buildSplitPrefill(targetEntries.value, calc));
  splitModalVisible.value = false;
  uni.navigateTo({ url: `/pages/calculator/index?id=${calc.id}&fromLedger=1` });
};

const initTopInset = () => {
  const apply = (info) => {
    let capsule;
    try {
      capsule = uni.getMenuButtonBoundingClientRect?.() || wx?.getMenuButtonBoundingClientRect?.();
    } catch (_) {}
    const layout = navigationLayout(info, capsule, typeof wx !== "undefined");
    statusBarHeight.value = layout.statusBarHeight;
    navHeight.value = layout.navHeight;
    rightInset.value = layout.rightInset;
  };
  if (typeof uni.getWindowInfo === "function") {
    try { apply(uni.getWindowInfo()); return; } catch (_) {}
  }
  uni.getSystemInfo({ success: apply, fail: () => apply({ statusBarHeight: 20, windowWidth: 375 }) });
};

onMounted(() => {
  initTopInset();
});

onShow(async () => {
  await Promise.all([loadCurrentAccount(), loadBooks()]);
  trackEvent("page_view", { page: "statistics", bookId: activeBookId.value });
  await Promise.all([loadCategories(), loadStatistics()]);
  if (activeDomain.value === "split") loadCalculators();
});

onShareAppMessage(() => ({
  title: "小脑瓜共享记账分账 · 收支统计与消费洞察",
  path: "/pages/statistics/index",
}));

onShareTimeline(() => ({
  title: "小脑瓜共享记账分账 · 收支统计与消费洞察",
  query: "",
}));
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  padding: 0 24rpx 60rpx;
  background: linear-gradient(135deg, #a8edea 0%, #fed6e3 50%, #ffecd2 100%);
}
.status-bar { width: 100%; }
.nav-header {
  display: flex;
  align-items: center;
  box-sizing: border-box;
}
.header-title { font-size: 38rpx; font-weight: 800; color: #3c5873; }
.mode-switch {
  display: flex;
  margin: 10rpx 0 18rpx;
  background: rgba(255, 255, 255, 0.6);
  border-radius: 999rpx;
  padding: 6rpx;
}
.mode-tab {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  padding: 14rpx 0;
  border-radius: 999rpx;
  font-size: 28rpx;
  line-height: 1;
  font-weight: 600;
  color: #5a7c9a;
}
.mode-tab.active {
  background: #fff;
  color: #ff6b9d;
  box-shadow: 0 4rpx 14rpx rgba(90, 124, 154, 0.14);
}

.period-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20rpx;
}
.granularity-tabs {
  display: flex;
  background: rgba(255, 255, 255, 0.6);
  border-radius: 999rpx;
  padding: 4rpx;
}
.gran-tab {
  padding: 10rpx 24rpx;
  border-radius: 999rpx;
  font-size: 24rpx;
  color: #5a7c9a;
  font-weight: 600;
}
.gran-tab.active { background: #5a7c9a; color: #fff; }
.period-nav { display: flex; align-items: center; gap: 14rpx; }
.nav-arrow {
  width: 52rpx;
  height: 52rpx;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.7);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 34rpx;
  color: #5a7c9a;
  font-weight: 700;
}
.period-label {
  font-size: 30rpx;
  font-weight: 700;
  color: #3c5873;
  width: 186rpx;
  text-align: center;
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.member-head-right {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.member-split-sub {
  display: block;
  margin-top: 8rpx;
  font-size: 21rpx;
  color: #4b6884;
  font-weight: 600;
}
.kpi-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 16rpx; margin-bottom: 20rpx; }
.kpi-card {
  background: rgba(255, 255, 255, 0.85);
  border-radius: 24rpx;
  padding: 24rpx;
  box-shadow: 0 8rpx 22rpx rgba(90, 124, 154, 0.08);
}
.kpi-card.primary { grid-column: 1 / -1; background: linear-gradient(135deg, rgba(255, 255, 255, 0.94) 0%, rgba(255, 240, 246, 0.92) 100%); }
.kpi-label { display: block; font-size: 24rpx; color: #7a93aa; }
.kpi-val { display: block; margin-top: 8rpx; font-size: 40rpx; font-weight: 800; color: #334e68; }
.kpi-val.income { color: #1f9d6b; }
.kpi-sub { display: block; margin-top: 8rpx; font-size: 22rpx; color: #7a93aa; }
.kpi-sub.up { color: #e05279; font-weight: 600; }
.kpi-sub.down { color: #1f9d6b; font-weight: 600; }

.section-card {
  background: rgba(255, 255, 255, 0.86);
  border-radius: 26rpx;
  padding: 26rpx 24rpx;
  margin-bottom: 22rpx;
  box-shadow: 0 8rpx 24rpx rgba(90, 124, 154, 0.08);
}
.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 18rpx;
}
.card-title { font-size: 30rpx; font-weight: 800; color: #334e68; }
.card-hint { font-size: 22rpx; color: #7a93aa; }
.trend-focus { font-size: 22rpx; color: #ff6b9d; font-weight: 700; }

.ai-insight-card { border: 2rpx solid rgba(255, 154, 184, 0.35); }
.ai-btn {
  margin: 0;
  padding: 0 24rpx;
  height: 60rpx;
  line-height: 60rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
  color: #fff;
  font-size: 24rpx;
  font-weight: 700;
  border: none;
}
.ai-btn::after { border: none; }
.insight-placeholder { font-size: 25rpx; color: #7a93aa; line-height: 1.5; }
.insight-headline { display: block; font-size: 28rpx; font-weight: 700; color: #334e68; margin-bottom: 12rpx; }
.insight-item { display: flex; gap: 10rpx; font-size: 25rpx; color: #4b6884; line-height: 1.5; margin-bottom: 8rpx; }
.dot { color: #ff6b9d; font-weight: 800; }
.insight-tips {
  margin-top: 14rpx;
  padding: 16rpx 18rpx;
  border-radius: 16rpx;
  background: #fff7fa;
}
.tips-title { display: block; font-size: 24rpx; font-weight: 700; color: #d64580; margin-bottom: 8rpx; }
.tip-line { display: block; font-size: 24rpx; color: #5a7c9a; line-height: 1.5; margin-bottom: 4rpx; }

.empty-inline { text-align: center; padding: 36rpx 0; font-size: 25rpx; color: #829ab1; }
.bar-scroll { width: 100%; }
.bar-chart { display: flex; align-items: flex-end; gap: 14rpx; padding: 26rpx 6rpx 8rpx; min-width: 100%; }
.bar-col {
  min-width: 52rpx;
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
}
.bar-val { font-size: 18rpx; color: #7a93aa; margin-bottom: 6rpx; }
.bar-track {
  width: 24rpx;
  height: 180rpx;
  border-radius: 999rpx;
  background: #eef4f9;
  display: flex;
  align-items: flex-end;
  overflow: hidden;
}
.bar-fill {
  width: 100%;
  border-radius: 999rpx;
  background: linear-gradient(180deg, #ff7eb3 0%, #ffb3d9 100%);
}
.bar-col.active .bar-fill { background: linear-gradient(180deg, #e04877 0%, #ff6b9d 100%); }
.bar-label { margin-top: 8rpx; font-size: 20rpx; color: #7a93aa; }
.bar-col.active .bar-label { color: #ff5c8d; font-weight: 700; }

.mini-switch { display: flex; gap: 8rpx; }
.mini-btn {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  background: #eef4f9;
  color: #5a7c9a;
}
.mini-btn.active { background: #ff6b9d; color: #fff; font-weight: 700; }

.rank-list { display: flex; flex-direction: column; gap: 20rpx; }
.rank-item { display: flex; align-items: center; gap: 16rpx; }
.rank-emoji {
  width: 64rpx;
  height: 64rpx;
  border-radius: 18rpx;
  background: #f3f7fb;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 34rpx;
}
.rank-main { flex: 1; min-width: 0; }
.rank-top { display: flex; justify-content: space-between; align-items: baseline; margin-bottom: 8rpx; }
.rank-name { font-size: 26rpx; font-weight: 700; color: #334e68; }
.rank-count { font-weight: 400; font-size: 22rpx; color: #7a93aa; }
.rank-amount { font-size: 24rpx; font-weight: 700; color: #4b6884; }
.rank-track { height: 14rpx; border-radius: 999rpx; background: #edf3f8; overflow: hidden; }
.rank-bar { height: 100%; border-radius: 999rpx; }

.top-row {
  display: flex;
  align-items: center;
  gap: 14rpx;
  padding: 14rpx 0;
  border-bottom: 1rpx solid #f1f5f9;
}
.top-row:last-child { border-bottom: none; }
.top-index { width: 42rpx; flex-shrink: 0; text-align: center; font-size: 26rpx; font-weight: 800; color: #ff6b9d; }
.top-emoji { font-size: 36rpx; }
.top-info { flex: 1; min-width: 0; }
.top-title { display: block; font-size: 28rpx; font-weight: 600; color: #334e68; }
.top-date { display: block; font-size: 22rpx; color: #7a93aa; margin-top: 4rpx; }
.top-amount { font-size: 28rpx; font-weight: 800; color: #334e68; }
.top-split {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(255, 107, 157, 0.12);
  color: #ff6b9d;
  font-size: 22rpx;
  font-weight: 600;
}

.split-entry-card { text-align: center; padding: 48rpx 32rpx; }
.split-hero-emoji { display: block; font-size: 76rpx; margin-bottom: 14rpx; }
.split-hero-title { display: block; font-size: 34rpx; font-weight: 800; color: #334e68; }
.split-hero-desc { display: block; margin: 14rpx 0 28rpx; font-size: 25rpx; color: #64748b; line-height: 1.6; }
.split-open-btn {
  height: 86rpx;
  line-height: 86rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
  color: #fff;
  font-size: 30rpx;
  font-weight: 700;
  border: none;
}
.split-open-btn::after { border: none; }

.calc-link-row {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 20rpx 0;
  border-bottom: 1rpx solid #eef3f7;
}
.calc-link-row:last-child { border-bottom: none; }
.calc-icon { font-size: 42rpx; }
.calc-copy { flex: 1; min-width: 0; }
.calc-name { display: block; font-size: 28rpx; font-weight: 700; color: #334e68; }
.calc-desc { display: block; font-size: 22rpx; color: #7a93aa; margin-top: 4rpx; }
.calc-arrow { font-size: 24rpx; color: #ff6b9d; font-weight: 700; }

.modal-mask {
  position: fixed;
  inset: 0;
  z-index: 100;
  display: flex;
  align-items: flex-end;
}
.modal-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
}
.modal-sheet {
  position: relative;
  z-index: 1;
  width: 100%;
  max-height: 70vh;
  background: #fff;
  border-radius: 32rpx 32rpx 0 0;
  display: flex;
  flex-direction: column;
}
.sheet-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 28rpx 32rpx 18rpx;
  border-bottom: 1rpx solid #eef2f6;
}
.sheet-title { font-size: 32rpx; font-weight: 800; color: #334e68; }
.sheet-close { font-size: 32rpx; color: #829ab1; padding: 6rpx 10rpx; }
.sheet-body { width: 100%; max-height: 55vh; box-sizing: border-box; }
.sheet-body-inner { padding: 16rpx 28rpx 40rpx; width: 100%; box-sizing: border-box; }
.card-title-row { display: flex; align-items: center; gap: 10rpx; line-height: 1; }
.tips-title-row { display: flex; align-items: center; gap: 8rpx; line-height: 1; margin-bottom: 8rpx; }
.tips-title-row .tips-title { margin-bottom: 0; }
.top-icon-badge {
  width: 56rpx;
  height: 56rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.split-hero-badge {
  width: 116rpx;
  height: 116rpx;
  margin: 0 auto 18rpx;
  border-radius: 32rpx;
  background: linear-gradient(135deg, #fff0f6 0%, #eef7ff 100%);
  display: flex;
  align-items: center;
  justify-content: center;
}
.ai-card-disclaimer {
  display: block;
  margin-top: 14rpx;
  font-size: 20rpx;
  color: #8a9db2;
  text-align: right;
}
.ai-disclaimer-footer {
  padding: 8rpx 16rpx 24rpx;
  text-align: center;
}
.ai-disclaimer-text {
  font-size: 22rpx;
  color: #7a93aa;
}

.book-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 18rpx;
  gap: 12rpx;
}
.book-pill {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.78);
  box-shadow: 0 4rpx 14rpx rgba(90, 124, 154, 0.08);
  max-width: 72%;
}
.book-pill-icon { font-size: 30rpx; line-height: 1; }
.book-pill-name {
  font-size: 26rpx;
  font-weight: 700;
  color: #334e68;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.book-pill-badge {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: #e6f5f2;
  color: #2f7d76;
  font-size: 19rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.book-pill-caret { font-size: 24rpx; color: #5a7c9a; flex-shrink: 0; }
.book-manage-btn {
  font-size: 24rpx;
  font-weight: 700;
  color: #ff6b9d;
  flex-shrink: 0;
}

.member-compare-card {
  border: 2rpx solid rgba(78, 133, 135, 0.22);
}
.settle-shortcut {
  font-size: 22rpx;
  font-weight: 700;
  color: #ff6b9d;
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(255, 107, 157, 0.12);
}
.member-stat-avatar {
  width: 64rpx;
  height: 64rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28rpx;
  font-weight: 800;
  color: #367275;
  flex-shrink: 0;
}
.member-name-line {
  display: flex;
  align-items: center;
  gap: 8rpx;
  flex-wrap: wrap;
}
.member-role-tag {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: #edf6f3;
  color: #3f7678;
  font-size: 19rpx;
  font-weight: 600;
}
.member-role-tag.former {
  background: #f1f5f9;
  color: #829ab1;
}
.member-income-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 21rpx;
  color: #1f9d6b;
}
.default-tag {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: #e6f5f2;
  color: #2f7d76;
  font-size: 19rpx;
  font-weight: 700;
}
.book-row-active {
  background: #fff5f9;
  padding-left: 16rpx;
  padding-right: 16rpx;
  border-radius: 18rpx;
}
.book-pill-badge {
  width: 38rpx;
  height: 38rpx;
  border-radius: 12rpx;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.book-pill-badge-text {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: #edf6f3;
  color: #3f7678;
  font-size: 20rpx;
  font-weight: 700;
}
.book-bar-actions {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.stats-tool-btn {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  padding: 8rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.85);
  color: #5a7c9a;
  font-size: 21rpx;
  font-weight: 700;
}
.stats-tool-btn.primary {
  background: #fff0f6;
  color: #d64580;
}
.book-opt-badge {
  width: 60rpx;
  height: 60rpx;
  border-radius: 18rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.budget-stats-badge {
  font-size: 22rpx;
  font-weight: 700;
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: #fff0f6;
  color: #d64580;
}
.budget-stats-badge.warning { background: #fef3c7; color: #b45309; }
.budget-stats-badge.exceeded { background: #fee2e2; color: #dc2626; }
.budget-stats-nums {
  display: flex;
  flex-direction: column;
  gap: 6rpx;
  margin-bottom: 14rpx;
}
.budget-stats-main { font-size: 26rpx; font-weight: 700; color: #2c3e50; }
.budget-stats-sub { font-size: 22rpx; color: #5a7c9a; }
.budget-stats-sub.warning { color: #b45309; font-weight: 600; }
.budget-stats-sub.exceeded { color: #dc2626; font-weight: 700; }
.cat-budget-progress-list {
  margin-top: 14rpx;
  padding-top: 12rpx;
  border-top: 1rpx solid #edf2f7;
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}
.cat-bp-row {
  display: flex;
  justify-content: space-between;
  font-size: 22rpx;
}
.cat-bp-name { color: #4b6884; font-weight: 600; }
.cat-bp-val { color: #5a7c9a; font-weight: 700; }
.cat-bp-val.warning { color: #b45309; }
.cat-bp-val.exceeded { color: #dc2626; }
.cache-tag {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: #edf6f3;
  color: #3f7678;
  font-size: 19rpx;
  font-weight: 600;
}
.trend-focus.clickable {
  color: #ff6b9d;
  font-weight: 700;
}
.clickable-row:active {
  opacity: 0.72;
}
.tall-sheet {
  height: 76vh;
  display: flex;
  flex-direction: column;
}
.sheet-body-wrap {
  position: relative;
  flex: 1;
  min-height: 0;
}
.sheet-body-scroll {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  left: 0;
  width: 100%;
  height: 100%;
}
.sheet-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 22rpx;
  color: #7a8da0;
}
.drilldown-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.drilldown-row {
  display: flex;
  align-items: center;
  gap: 14rpx;
  padding: 16rpx;
  border-radius: 18rpx;
  background: #f8fbfd;
}
.top-amount.income { color: #16a34a; }
.offscreen-canvas {
  position: fixed;
  left: -9999px;
  top: -9999px;
  pointer-events: none;
}

/* 账单小结卡片 */
.summary-digest-card {
  border: 2rpx solid rgba(255, 154, 184, 0.3);
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.94) 0%, rgba(255, 250, 252, 0.9) 100%);
}
.digest-badge {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 700;
  background: #edf4fa;
  color: #4b6884;
}
.digest-badge.good { background: #e8faf2; color: #168659; }
.digest-badge.warn { background: #fff6e6; color: #b45309; }
.digest-badge.danger { background: #fee2e2; color: #dc2626; }
.digest-headline {
  display: block;
  font-size: 28rpx;
  font-weight: 700;
  color: #2c4359;
  line-height: 1.5;
  margin-bottom: 14rpx;
}
.digest-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
  margin-bottom: 18rpx;
}
.digest-tag {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  font-size: 21rpx;
  font-weight: 600;
  background: #f1f6fa;
  color: #5a7c9a;
}
.digest-tag.good { background: #ebfbf4; color: #15803d; }
.digest-tag.warn { background: #fff7e6; color: #b45309; }
.digest-tag.danger { background: #fef2f2; color: #dc2626; }
.digest-highlights {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.digest-row {
  display: flex;
  align-items: flex-start;
  gap: 12rpx;
}
.digest-pill {
  flex-shrink: 0;
  margin-top: 2rpx;
  padding: 4rpx 12rpx;
  border-radius: 10rpx;
  font-size: 20rpx;
  font-weight: 700;
  background: #edf4fa;
  color: #4b6884;
}
.digest-pill.pink { background: #fff0f6; color: #d64580; }
.digest-pill.teal { background: #e6f6f3; color: #2f7d76; }
.digest-pill.amber { background: #fff6e6; color: #b45309; }
.digest-pill.blue { background: #edf4ff; color: #2563eb; }
.digest-text {
  flex: 1;
  font-size: 24rpx;
  color: #4b6884;
  line-height: 1.55;
}
.digest-tips {
  margin-top: 18rpx;
  padding: 16rpx 18rpx;
  border-radius: 16rpx;
  background: #fff7fa;
}

/* 二级分类占比展开样式 */
.group-rank-block {
  display: flex;
  flex-direction: column;
}
.rank-name-wrap {
  display: flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
  flex-wrap: wrap;
}
.sub-expand-pill {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  padding: 3rpx 12rpx;
  border-radius: 999rpx;
  background: #f1f6fb;
  color: #5a7c9a;
  font-size: 20rpx;
  font-weight: 600;
  line-height: 1.3;
}
.rank-item.is-expanded .sub-expand-pill {
  background: #fff0f6;
  color: #d64580;
}
.sub-expand-caret {
  font-size: 18rpx;
  line-height: 1;
}
.sub-rank-box {
  margin-top: 12rpx;
  margin-left: 16rpx;
  padding: 16rpx 18rpx 12rpx;
  border-radius: 20rpx;
  background: #f7fafd;
  border-left: 6rpx solid #ffb3cf;
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}
.sub-rank-row {
  display: flex;
  align-items: center;
  gap: 14rpx;
}
.sub-rank-icon {
  width: 52rpx;
  height: 52rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.sub-rank-main {
  flex: 1;
  min-width: 0;
}
.sub-rank-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
  margin-bottom: 8rpx;
}
.sub-rank-name {
  font-size: 24rpx;
  font-weight: 700;
  color: #334e68;
}
.sub-rank-vals {
  display: flex;
  align-items: baseline;
  gap: 8rpx;
  flex-shrink: 0;
}
.sub-rank-amt {
  font-size: 25rpx;
  font-weight: 800;
  color: #243b53;
}
.sub-rank-pct {
  font-size: 20rpx;
  color: #7c95aa;
  font-weight: 600;
}
.sub-rank-track {
  height: 10rpx;
  border-radius: 999rpx;
  background: #e6eef5;
  overflow: hidden;
}
.sub-rank-bar {
  height: 100%;
  border-radius: 999rpx;
}
.sub-rank-footer {
  padding-top: 12rpx;
  border-top: 1rpx dashed #dce7f0;
  text-align: center;
  font-size: 22rpx;
  font-weight: 700;
  color: #d64580;
}

/* 共享账本按成员查看统计 */
.member-filter-scroll {
  width: 100%;
  margin-bottom: 18rpx;
  white-space: nowrap;
}
.member-filter-row {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  padding: 2rpx 4rpx;
}
.member-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.78);
  color: #4b6884;
  font-size: 23rpx;
  border: 1rpx solid rgba(255, 255, 255, 0.92);
  box-shadow: 0 4rpx 12rpx rgba(90, 124, 154, 0.06);
}
.member-chip.active {
  background: #4e8587;
  color: #fff;
  border-color: #4e8587;
}
.member-chip-avatar {
  width: 34rpx;
  height: 34rpx;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  line-height: 1;
  border-radius: 50%;
  background: #e6f3f0;
  color: #3f7678;
  font-size: 19rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.member-chip.active .member-chip-avatar {
  background: rgba(255, 255, 255, 0.25);
  color: #fff;
}
.member-chip-name { font-weight: 600; }
.member-chip-amt { font-size: 21rpx; opacity: 0.85; }
.kpi-head-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}
.kpi-reset-pill {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(78, 133, 135, 0.12);
  color: #367275;
  font-size: 21rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.member-stat-row {
  padding: 12rpx 14rpx;
  margin: -6rpx -14rpx;
  border-radius: 20rpx;
  border: 2rpx solid transparent;
}
.member-stat-row.is-selected {
  background: #eff8f7;
  border-color: rgba(78, 133, 135, 0.35);
}
.member-active-tag {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: #4e8587;
  color: #fff;
  font-size: 19rpx;
  font-weight: 700;
}
.drilldown-load-more {
  margin-top: 20rpx;
  padding: 18rpx 24rpx;
  border-radius: 20rpx;
  background: #eff8f7;
  color: #367275;
  font-size: 24rpx;
  font-weight: 600;
  text-align: center;
}
.drilldown-load-end {
  margin-top: 16rpx;
  padding: 12rpx 0 8rpx;
  color: #94a3b8;
  font-size: 22rpx;
  text-align: center;
}
</style>
