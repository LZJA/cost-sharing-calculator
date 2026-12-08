<template>
  <view class="container">
    <view class="status-bar" :style="{ height: statusBarHeight + 'px' }"></view>

    <!-- 胶囊对齐标题栏：多账本切换器 -->
    <view class="nav-header" :style="{ minHeight: navHeight + 'px', paddingRight: rightInset + 'px' }">
      <view class="book-switcher" @tap="openBookModal(false)">
        <view class="book-switch-badge" :style="{ background: bookVisual(currentBook).bg }">
          <AppIcon :name="bookVisual(currentBook).icon" :color="bookVisual(currentBook).color" :size="28" />
        </view>
        <text class="nav-title">{{ currentBook?.name || "个人账本" }}</text>
        <text v-if="!isPersonalBook && currentBook" class="book-shared-pill">共享·{{ currentBook.memberCount }}人</text>
        <text class="iconfont icon-a-icon-down book-switch-caret"></text>
      </view>
    </view>

    <!-- 年月切换与多选分账栏（固定年月宽度防左右抖动，且预留边界绝不溢出） -->
    <view class="top-bar">
      <view class="month-nav">
        <view class="month-arrow" @tap="shiftMonth(-1)">
          <AppIcon name="chevron-left" color="#5a7c9a" :size="28" :stroke-width="2.4" />
        </view>
        <picker mode="date" fields="month" :value="pickerMonthValue" @change="onMonthPick">
          <view class="month-title">
            <text class="month-text">{{ year }}年{{ month }}月</text>
            <AppIcon name="chevron-down" color="#5a7c9a" :size="22" :stroke-width="2.2" />
          </view>
        </picker>
        <view class="month-arrow" @tap="shiftMonth(1)">
          <AppIcon name="chevron-right" color="#5a7c9a" :size="28" :stroke-width="2.4" />
        </view>
      </view>
      <view v-if="selectMode || !isPersonalBook" class="top-actions">
        <view v-if="selectMode" class="pill-btn active" @tap="toggleSelectMode">
          退出多选
        </view>
        <view
          v-else
          class="pill-btn settle-pill"
          @tap="openMonthlySettlement"
        >
          月度结算
        </view>
      </view>
    </view>

    <!-- 非当前月份提示条（独立成行，不挤压顶部按钮） -->
    <view v-if="!isCurrentMonth" class="history-month-bar">
      <text class="history-month-hint">当前正在查看 {{ year }}年{{ month }}月 账单</text>
      <view class="today-pill" @tap="jumpToCurrentMonth">
        <AppIcon name="rotate-ccw" color="#d64580" :size="20" />
        <text>回到本月</text>
      </view>
    </view>

    <!-- 月度汇总卡 -->
    <view class="summary-card">
      <view class="summary-main">
        <view class="summary-col">
          <text class="summary-label">{{ selectedMemberLabel ? `${selectedMemberLabel} · ${isCurrentMonth ? "本月" : "当月"}支出（元）` : `${isCurrentMonth ? "本月" : "当月"}支出（元）` }}</text>
          <text class="summary-expense">¥{{ formatMoney(ledger.totalExpense) }}</text>
        </view>
        <view class="summary-right">
          <view class="summary-mini">
            <text class="mini-label">{{ isCurrentMonth ? "本月收入" : "当月收入" }}</text>
            <text class="mini-value income">+¥{{ formatMoney(ledger.totalIncome) }}</text>
          </view>
          <view class="summary-mini">
            <text class="mini-label">{{ isCurrentMonth ? "本月结余" : "当月结余" }}</text>
            <text class="mini-value">¥{{ formatMoney(ledger.balance) }}</text>
          </view>
        </view>
      </view>

      <!-- 月度预算进度条 -->
      <view v-if="hasMonthlyBudget" class="budget-strip" @tap="openBudgetModal">
        <view class="budget-strip-top">
          <view class="budget-label-row">
            <AppIcon name="target" :color="budgetColor" :size="24" />
            <text class="budget-label-text">月度预算 ¥{{ formatMoney(ledger.budget.monthlyBudget) }}</text>
            <text class="budget-pct-badge" :class="budgetStatusClass">{{ ledger.budget.usedPercent }}%</text>
          </view>
          <text class="budget-remain-text" :class="budgetStatusClass">
            {{
              ledger.budget.status === "EXCEEDED"
                ? `已超支 ¥${formatMoney(Math.abs(ledger.budget.remaining))}`
                : `剩 ¥${formatMoney(ledger.budget.remaining)} · 日均 ¥${formatMoney(ledger.budget.dailyAvailable)}`
            }}
          </text>
        </view>
        <view class="budget-track">
          <view
            class="budget-fill"
            :style="{
              width: Math.min(100, Number(ledger.budget.usedPercent || 0)) + '%',
              background: budgetColor,
            }"
          ></view>
        </view>
      </view>

      <view class="summary-footer">
        <view class="summary-meta-wrap">
          <view v-if="!isPersonalBook && currentBook?.members?.length" class="avatar-stack">
            <view
              v-for="m in currentBook.members.slice(0, 4)"
              :key="m.accountId"
              class="mini-avatar"
            >{{ m.displayName ? [...m.displayName][0] : "友" }}</view>
          </view>
          <text class="summary-meta">
            共 {{ ledger.entryCount }} 笔 · {{ isPersonalBook ? "个人私密账本" : `${currentBook?.memberCount || 1}人共同记账` }}
          </text>
        </view>
        <view class="summary-links">
          <view v-if="!hasMonthlyBudget" class="budget-set-pill" @tap="openBudgetModal">
            <AppIcon name="target" color="#3a7577" :size="22" />
            <text>设预算</text>
          </view>
          <text v-if="isPersonalBook" class="summary-link" @tap="openBookModal(true)">邀请共记 ›</text>
          <text v-else class="summary-link" @tap="openBookMembers">管理同伴 ›</text>
        </view>
      </view>
    </view>

    <!-- 固定周期账单待入账提醒 -->
    <view v-if="ledger.pendingRecurringCount > 0 && !selectMode" class="recurring-banner" @tap="openTemplateModal(true)">
      <view class="recurring-banner-left">
        <AppIcon name="repeat" color="#d64580" :size="28" />
        <text class="recurring-banner-text">
          本月有 {{ ledger.pendingRecurringCount }} 笔{{ isPersonalBook ? "固定周期账单" : "我的固定账单" }}待入账
        </text>
      </view>
      <text class="recurring-banner-action">一键入账 ›</text>
    </view>

    <!-- 共享账本按成员筛选（二期对账增强） -->
    <scroll-view
      v-if="!isPersonalBook && ledger.memberStats?.length"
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
          v-for="m in ledger.memberStats"
          :key="m.accountId"
          class="member-chip"
          :class="{ active: String(selectedMemberId) === String(m.accountId) }"
          @tap="selectMemberFilter(m.accountId)"
        >
          <view class="member-chip-avatar">{{ m.displayName ? [...m.displayName][0] : "友" }}</view>
          <text class="member-chip-name">{{ isCurrentUser(m.accountId) ? `${m.displayName}(我)` : m.displayName }}</text>
          <text class="member-chip-amt">¥{{ formatCompactMoney(m.expense) || "0" }}</text>
        </view>
      </view>
    </scroll-view>

    <!-- 视图切换 + 筛选栏 -->
    <view class="toolbar-row">
      <view class="view-tabs">
        <view class="view-tab" :class="{ active: viewMode === 'list' }" @tap="viewMode = 'list'">
          <AppIcon name="list" :color="viewMode === 'list' ? '#ff6b9d' : '#5a7c9a'" :size="28" />
          <text>明细</text>
        </view>
        <view class="view-tab" :class="{ active: viewMode === 'calendar' }" @tap="viewMode = 'calendar'">
          <AppIcon name="calendar" :color="viewMode === 'calendar' ? '#ff6b9d' : '#5a7c9a'" :size="28" />
          <text>日历</text>
        </view>
      </view>
      <view class="type-filters">
        <view
          v-for="item in typeFilterOptions"
          :key="item.value"
          class="filter-chip"
          :class="{ active: filterType === item.value }"
          @tap="setFilterType(item.value)"
        >
          {{ item.label }}
        </view>
      </view>
    </view>

    <!-- 快捷工具行：搜索筛选 / 快捷模板 / 自定义分类 / 导出分享 -->
    <view class="quick-tools-row">
      <view
        class="quick-tool-pill"
        :class="{ active: searchBarOpen || hasActiveSearchFilter }"
        @tap="toggleSearchBar"
      >
        <AppIcon name="search" :color="(searchBarOpen || hasActiveSearchFilter) ? '#ff6b9d' : '#5a7c9a'" :size="24" />
        <text>{{ hasActiveSearchFilter ? "筛选中" : "搜索筛选" }}</text>
      </view>
      <view class="quick-tool-pill" @tap="openTemplateModal(false)">
        <AppIcon name="repeat" color="#5a7c9a" :size="24" />
        <text>模板/固定</text>
        <text v-if="ledger.pendingRecurringCount > 0" class="tool-dot"></text>
      </view>
      <view class="quick-tool-pill" @tap="openCustomCategoryModal">
        <AppIcon name="tag" color="#5a7c9a" :size="24" />
        <text>分类管理</text>
      </view>
      <view class="quick-tool-pill" @tap="openExportModal">
        <AppIcon name="download" color="#5a7c9a" :size="24" />
        <text>导出/月报</text>
      </view>
    </view>

    <!-- 首页高频快捷「一点即记」横向胶囊条（仅当存在日常快捷模板时展示） -->
    <view v-if="quickEntryTemplates.length && !selectMode" class="quick-entry-strip">
      <view class="quick-entry-head">
        <view class="quick-entry-title-row">
          <AppIcon name="sparkles" color="#d64580" :size="24" />
          <text class="quick-entry-title">一点即记</text>
          <text class="quick-entry-sub">{{ selectedDate ? `记入 ${selectedDate}` : (isCurrentMonth ? "点一下直接记账" : `记入 ${year}年${month}月1日`) }}</text>
        </view>
        <text class="quick-entry-manage" @tap="openTemplateModal(false)">管理 ›</text>
      </view>
      <scroll-view class="quick-entry-scroll" scroll-x :show-scrollbar="false">
        <view class="quick-entry-row">
          <view
            v-for="tpl in quickEntryTemplates"
            :key="tpl.id"
            class="quick-entry-chip"
            :class="{ busy: quickSubmittingId === tpl.id, income: tpl.type === 'INCOME' }"
            @tap="quickRecordFromTemplate(tpl)"
          >
            <view class="quick-entry-icon" :style="{ background: catVisual(tpl.categoryKey).bg }">
              <AppIcon :name="catVisual(tpl.categoryKey).icon" :color="catVisual(tpl.categoryKey).color" :size="24" />
            </view>
            <text class="quick-entry-name">{{ tpl.name }}</text>
            <text class="quick-entry-amt" :class="{ income: tpl.type === 'INCOME' }">
              {{ tpl.type === "INCOME" ? "+" : "" }}¥{{ formatCompactMoney(tpl.amount) || formatMoney(tpl.amount) }}
            </text>
          </view>
          <view class="quick-entry-add" @tap="openCreateQuickTemplate">
            <AppIcon name="plus" color="#d64580" :size="22" />
            <text>新增</text>
          </view>
        </view>
      </scroll-view>
    </view>

    <!-- 可折叠搜索与分类筛选条 -->
    <view v-if="searchBarOpen || hasActiveSearchFilter" class="search-filter-card">
      <view class="search-input-row">
        <AppIcon name="search" color="#8a9cb0" :size="26" />
        <input
          v-model="searchKeyword"
          class="search-input"
          placeholder="搜索事项、备注、分类或支付方式…"
          confirm-type="search"
          @input="onSearchInput"
          @confirm="loadMonthData"
        />
        <text v-if="searchKeyword || filterCategoryKey" class="search-clear" @tap="clearSearchFilters">清空</text>
      </view>
      <scroll-view
        class="cat-filter-scroll"
        scroll-x
        scroll-with-animation
        :scroll-left="catFilterScrollLeft"
        :show-scrollbar="false"
        @scroll="onCatFilterScroll"
      >
        <view class="cat-filter-row">
          <view
            id="cat-filter-all"
            class="cat-filter-chip"
            :class="{ active: !filterCategoryKey }"
            @tap="selectFilterGroup('', -1)"
          >全部分类</view>
          <view
            v-for="(grp, idx) in filterGroupOptions"
            :key="grp.key"
            :id="'cat-filter-idx-' + idx"
            class="cat-filter-chip"
            :class="{ active: activeFilterParentKey === grp.key }"
            @tap="selectFilterGroup(grp.key, idx)"
          >
            <AppIcon :name="catVisual(grp.key).icon" :color="activeFilterParentKey === grp.key ? '#ff6b9d' : catVisual(grp.key).color" :size="22" />
            <text>{{ grp.name }}</text>
          </view>
        </view>
      </scroll-view>
      <!-- 选中多子类一级大类后展开二级细分类目筛选 -->
      <view v-if="activeFilterGroupChildren.length > 1" class="sub-filter-row">
        <view
          class="sub-filter-chip"
          :class="{ active: filterCategoryKey === activeFilterParentKey }"
          @tap="selectFilterSubCategory(activeFilterParentKey)"
        >全部{{ activeFilterGroupName }}</view>
        <view
          v-for="sub in activeFilterGroupChildren"
          :key="sub.key"
          class="sub-filter-chip"
          :class="{ active: filterCategoryKey === sub.key }"
          @tap="selectFilterSubCategory(sub.key)"
        >
          <AppIcon :name="catVisual(sub.key).icon" :color="filterCategoryKey === sub.key ? '#ff6b9d' : catVisual(sub.key).color" :size="20" />
          <text>{{ sub.name }}</text>
        </view>
      </view>
    </view>

    <!-- 日历视图 -->
    <view v-if="viewMode === 'calendar'" class="calendar-card">
      <view class="calendar-weekdays">
        <text v-for="w in weekdayLabels" :key="w" class="weekday-cell">{{ w }}</text>
      </view>
      <view class="calendar-grid">
        <view
          v-for="cell in calendarCells"
          :key="cell.key"
          class="cal-cell"
          :class="{
            empty: cell.empty,
            today: cell.isToday,
            selected: !cell.empty && selectedDate === cell.date,
            'has-data': !cell.empty && cell.count > 0,
          }"
          @tap="!cell.empty && toggleCalendarDate(cell.date)"
        >
          <template v-if="!cell.empty">
            <text class="cal-day">{{ cell.day }}</text>
            <text v-if="cell.expense > 0" class="cal-expense">-{{ formatCompactMoney(cell.expense) }}</text>
            <text v-if="cell.income > 0" class="cal-income">+{{ formatCompactMoney(cell.income) }}</text>
          </template>
        </view>
      </view>
      <view v-if="selectedDate" class="selected-date-bar">
        <text class="selected-date-text">已筛日期：{{ selectedDate }}</text>
        <view class="clear-date-pill" @tap="clearSelectedDate">
          <text>清除筛选</text>
        </view>
      </view>
    </view>

    <!-- 明细视图下的单日筛选提示条（切回明细仍可一键清除日期筛选） -->
    <view v-if="selectedDate && viewMode !== 'calendar'" class="selected-date-banner">
      <view class="selected-date-left">
        <AppIcon name="calendar" color="#ff6b9d" :size="26" />
        <text class="selected-date-text">已筛日期：{{ selectedDate }}</text>
      </view>
      <view class="clear-date-pill" @tap="clearSelectedDate">
        <text>清除筛选</text>
      </view>
    </view>

    <!-- 多选提示 -->
    <view v-if="selectMode" class="select-banner">
      <text class="select-banner-text">勾选要共同分摊的支出条目（共 {{ selectableExpenseIds.length }} 笔可选）</text>
      <text
        v-if="selectableExpenseIds.length > 0"
        class="select-banner-all"
        @tap="toggleSelectAll"
      >{{ isAllSelected ? "取消全选" : "全选" }}</text>
    </view>

    <!-- 错误与空状态 -->
    <view v-if="loadError" class="state-card error-card" @tap="loadMonthData">
      <text>{{ loadError }} · 点击重试</text>
    </view>
    <view v-else-if="loaded && !groupedEntries.length" class="state-card empty-card">
      <view class="empty-icon-ring">
        <AppIcon name="mic" color="#ff6b9d" :size="52" />
      </view>
      <text class="empty-title">{{ selectedDate ? "这一天还没有记账记录" : "本月还没有记账记录" }}</text>
      <text class="empty-desc">按住下方麦克风说说今天花了什么，例如：「中午吃面28，打车19，昨晚超市买菜86」</text>
    </view>

    <!-- 按日期分组的账单流水 -->
    <view v-else class="entry-groups">
      <view v-for="group in groupedEntries" :key="group.date" class="day-group">
        <view class="day-header">
          <text class="day-title">{{ group.label }}</text>
          <view class="day-subtotals">
            <text v-if="group.expense > 0" class="day-exp">支 ¥{{ formatMoney(group.expense) }}</text>
            <text v-if="group.income > 0" class="day-inc">收 ¥{{ formatMoney(group.income) }}</text>
          </view>
        </view>

        <view class="day-list">
          <uni-swipe-action>
            <view v-for="entry in group.items" :key="entry.id" class="entry-swipe-wrap">
              <uni-swipe-action-item
                :right-options="canSwipeDelete(entry) ? swipeOptions : []"
                @click="handleSwipeClick($event, entry)"
              >
                <view
                  class="entry-row"
                  :class="{ checked: selectMode && isSelected(entry.id) }"
                  @tap="onEntryTap(entry)"
                >
                  <view v-if="selectMode && entry.type === 'EXPENSE'" class="check-box" :class="{ on: isSelected(entry.id) }">
                    {{ isSelected(entry.id) ? "✓" : "" }}
                  </view>
                  <view class="entry-emoji" :style="{ background: catVisual(entry.categoryKey).bg }">
                    <AppIcon :name="catVisual(entry.categoryKey).icon" :color="catVisual(entry.categoryKey).color" :size="38" />
                  </view>
                  <view class="entry-main">
                    <view class="entry-top-line">
                      <text class="entry-title">{{ entry.title }}</text>
                      <text class="entry-amount" :class="entry.type === 'INCOME' ? 'income' : 'expense'">
                        {{ entry.type === "INCOME" ? "+" : "-" }}¥{{ formatMoney(entry.amount) }}
                      </text>
                    </view>
                    <view class="entry-meta-line">
                      <view class="entry-tags">
                        <text v-if="!isPersonalBook && entry.recorderName" class="tag-recorder">{{ entry.recorderName }}</text>
                        <text class="tag-cat">{{ entry.categoryName }}</text>
                        <text class="tag-pay">{{ entry.paymentMethod }}</text>
                        <view v-if="entry.sourceType === 'VOICE'" class="tag-ai">
                          <AppIcon name="mic" color="#d64580" :size="20" />
                          <text>语音</text>
                        </view>
                        <view v-else-if="entry.sourceType === 'TEXT'" class="tag-ai">
                          <AppIcon name="sparkles" color="#d64580" :size="20" />
                          <text>速记</text>
                        </view>
                        <text
                          v-if="entry.linkedBillId"
                          class="tag-split clickable"
                          @tap.stop="openLinkedBillDetail(entry)"
                        >已分账{{ entry.linkedCalculatorName ? ` · ${entry.linkedCalculatorName}` : "" }} ›</text>
                      </view>
                    </view>
                    <text v-if="entry.note" class="entry-note">{{ entry.note }}</text>
                  </view>
                </view>
              </uni-swipe-action-item>
            </view>
          </uni-swipe-action>
        </view>
      </view>
    </view>

    <!-- 多选模式底部操作条 -->
    <view v-if="selectMode" class="bottom-dock select-dock">
      <view class="select-dock-left">
        <view
          class="select-all-trigger"
          :class="{ disabled: !selectableExpenseIds.length }"
          @tap="toggleSelectAll"
        >
          <view class="check-box select-all-box" :class="{ on: isAllSelected }">
            {{ isAllSelected ? "✓" : "" }}
          </view>
          <text class="select-all-label">全选</text>
        </view>
        <view class="select-summary">
          <text class="select-count">已选 {{ selectedIds.length }}/{{ selectableExpenseIds.length }} 笔</text>
          <text class="select-total">共 ¥{{ formatMoney(selectedTotalAmount) }}</text>
        </view>
      </view>
      <button
        class="dock-primary-btn"
        :disabled="selectedIds.length === 0"
        @tap="splitSelectedEntries"
      >
        去分账 →
      </button>
    </view>

    <!-- 常规底部悬浮 AI 语音/文字输入栏 -->
    <view v-else class="bottom-dock">
      <view class="dock-toggle" @tap="toggleInputMode">
        <AppIcon :name="inputMode === 'voice' ? 'keyboard' : 'mic'" color="#5a7c9a" :size="38" />
      </view>

      <view
        v-if="inputMode === 'voice'"
        class="voice-hold-btn"
        :class="{ recording: isRecording }"
        @touchstart.prevent="handleVoiceStart"
        @touchend.prevent="handleVoiceEnd"
        @touchcancel.prevent="handleVoiceCancel"
      >
        <AppIcon name="mic" color="#ffffff" :size="32" />
        <text class="voice-hold-text">
          {{ isRecording ? `正在听你说… ${recordSeconds}s（松开识别）` : "按住说话 · 语音速记" }}
        </text>
      </view>

      <view v-else class="text-input-wrap">
        <input
          v-model="aiTextInput"
          class="ai-text-input"
          placeholder="记账或改账，如：买苹果25 / 第一条日期改今天"
          confirm-type="send"
          @confirm="submitTextAiParse"
        />
        <view class="text-send-btn" @tap="submitTextAiParse">快捷记/改</view>
      </view>

      <view class="manual-btn" @tap="openManualModal()">
        <AppIcon name="plus" color="#5a7c9a" :size="30" :stroke-width="2.4" />
        <text class="manual-label">手记</text>
      </view>
    </view>

    <!-- 删账 5 秒撤销浮动条 -->
    <view v-if="undoBannerVisible && lastDeletedEntry" class="undo-toast-bar">
      <text class="undo-toast-text">已删除「{{ lastDeletedEntry.title || lastDeletedEntry.categoryName }}」</text>
      <view class="undo-toast-btn" @tap="undoLastDelete">
        <AppIcon name="rotate-ccw" color="#ffffff" :size="24" />
        <text>撤销</text>
      </view>
    </view>

    <!-- 一点即记 6 秒结果反馈条（显式提供「改金额」与「撤销」，零隐藏手势） -->
    <view v-else-if="quickFeedbackVisible && lastQuickEntry" class="undo-toast-bar quick-feedback-bar">
      <text class="undo-toast-text">
        已记「{{ lastQuickEntry.title || lastQuickEntry.categoryName }}」{{ lastQuickEntry.type === "INCOME" ? "+" : "-" }}¥{{ formatMoney(lastQuickEntry.amount) }}
      </text>
      <view class="quick-feedback-actions">
        <view class="quick-feedback-edit" @tap="editLastQuickEntry">改金额</view>
        <view class="undo-toast-btn" @tap="undoLastQuickEntry">
          <AppIcon name="rotate-ccw" color="#ffffff" :size="22" />
          <text>撤销</text>
        </view>
      </view>
    </view>

    <!-- 速记草稿确认弹窗（成熟先草稿后确认机制） -->
    <view v-if="draftModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="closeDraftModal"></view>
      <view class="modal-sheet tall-sheet">
        <view class="sheet-header">
          <view>
            <view class="sheet-title-row">
              <AppIcon name="sparkles" color="#ff6b9d" :size="34" />
              <text class="sheet-title">速记草稿确认</text>
            </view>
            <text class="sheet-sub">{{ draftSummary }}</text>
          </view>
          <text class="sheet-close" @tap="closeDraftModal">✕</text>
        </view>
        <view v-if="draftTranscript" class="transcript-box">
          <text class="transcript-label">识别原话：</text>
          <text class="transcript-text">{{ draftTranscript }}</text>
        </view>

        <!-- 防记错账本提示条 -->
        <view class="target-book-bar" :class="{ shared: draftTargetBook && !draftTargetBook.personal }">
          <view class="target-book-main">
            <text class="target-book-label">将记入：</text>
            <AppIcon :name="bookVisual(draftTargetBook).icon" :color="bookVisual(draftTargetBook).color" :size="24" />
            <text class="target-book-name">{{ draftTargetBook?.name || "个人账本" }}</text>
            <text class="target-book-tag">{{ draftTargetBook?.personal ? "私密" : "共享" }}</text>
          </view>
          <view v-if="books.length > 1" class="target-book-switch" @tap="draftBookPickerOpen = !draftBookPickerOpen">
            <text>{{ draftBookPickerOpen ? "收起" : "切换账本" }}</text>
            <text v-if="!draftBookPickerOpen" class="iconfont icon-a-icon-down switch-caret"></text>
          </view>
        </view>
        <view v-if="draftBookPickerOpen && books.length > 1" class="target-book-options">
          <view
            v-for="b in books"
            :key="b.id"
            class="target-book-chip"
            :class="{ active: String(draftTargetBookId) === String(b.id) }"
            @tap="pickDraftTargetBook(b.id)"
          >
            <AppIcon :name="bookVisual(b).icon" :color="String(draftTargetBookId) === String(b.id) ? '#ff6b9d' : bookVisual(b).color" :size="22" />
            <text>{{ b.name }}</text>
          </view>
        </view>

        <view class="sheet-body-wrap">
          <scroll-view class="sheet-body-scroll" scroll-y @scroll="finishEditDraftAmount">
            <view class="sheet-body-inner">
            <view v-for="(draft, idx) in drafts" :key="idx" class="draft-card">
            <view class="draft-head">
              <view class="draft-type-switch">
                <text
                  class="mini-seg"
                  :class="{ active: draft.type === 'EXPENSE' }"
                  @tap="switchDraftType(draft, 'EXPENSE')"
                >支出</text>
                <text
                  class="mini-seg income"
                  :class="{ active: draft.type === 'INCOME' }"
                  @tap="switchDraftType(draft, 'INCOME')"
                >收入</text>
              </view>
              <text class="draft-remove" @tap="removeDraft(idx)">删除</text>
            </view>

            <view class="draft-row">
              <view class="draft-cat-pill" @tap="toggleDraftCategoryPicker(idx)">
                <AppIcon :name="catVisual(draft.categoryKey).icon" :color="catVisual(draft.categoryKey).color" :size="28" />
                <text>{{ draft.categoryName }}</text>
                <text class="iconfont icon-a-icon-down pill-caret"></text>
              </view>
              <view class="draft-amount-box" :class="{ editing: editingDraftAmountIdx === idx }" @tap.stop="startEditDraftAmount(idx)">
                <text class="currency">¥</text>
                <input
                  v-if="editingDraftAmountIdx === idx"
                  v-model="draft.amount"
                  type="digit"
                  :focus="true"
                  class="draft-amount-input"
                  placeholder="0.00"
                  @blur="finishEditDraftAmount"
                  @confirm="finishEditDraftAmount"
                />
                <text v-else class="draft-amount-display" :class="{ empty: !draft.amount }">
                  {{ draft.amount || "0.00" }}
                </text>
              </view>
            </view>

            <view v-if="activeDraftCatIdx === idx" class="inline-cat-grid">
              <view
                v-for="cat in categoriesForType(draft.type)"
                :key="cat.key"
                class="cat-chip"
                :class="{ active: draft.categoryKey === cat.key }"
                @tap="pickDraftCategory(draft, cat)"
              >
                <AppIcon :name="catVisual(cat.key).icon" :color="catVisual(cat.key).color" :size="24" />
                <text>{{ cat.name }}</text>
              </view>
            </view>

            <view class="draft-fields">
              <input v-model="draft.title" class="draft-input" placeholder="消费事项" />
              <view class="draft-sub-row">
                <picker mode="date" :value="draft.entryDate" @change="(e) => (draft.entryDate = e.detail.value)">
                  <view class="draft-pill">
                    <AppIcon name="calendar" color="#5a7c9a" :size="24" />
                    <text>{{ draft.entryDate }}</text>
                  </view>
                </picker>
                <picker
                  mode="selector"
                  :range="paymentMethods"
                  :value="paymentIndex(draft.paymentMethod)"
                  @change="(e) => (draft.paymentMethod = paymentMethods[Number(e.detail.value)])"
                >
                  <view class="draft-pill">
                    <AppIcon name="credit-card" color="#5a7c9a" :size="24" />
                    <text>{{ draft.paymentMethod }}</text>
                    <text class="iconfont icon-a-icon-down pill-caret"></text>
                  </view>
                </picker>
              </view>
              <input v-model="draft.note" class="draft-note-input" placeholder="备注（可选）" />
            </view>
          </view>

          <!-- 草稿页内快捷补充：+ 手动加一笔 / 按住语音补充 -->
          <view class="draft-append-row">
            <view class="draft-append-btn" @tap="appendEmptyDraft">
              <AppIcon name="plus" color="#5a7c9a" :size="24" />
              <text>加一笔</text>
            </view>
            <view
              class="draft-append-btn voice"
              @touchstart.prevent="startDraftVoiceAppend"
              @touchend.prevent="handleVoiceEnd"
              @touchcancel.prevent="handleVoiceCancel"
            >
              <AppIcon name="mic" color="#d64580" :size="24" />
              <text>按住语音补充</text>
            </view>
          </view>
          </view>
          </scroll-view>
        </view>

        <view class="ai-disclaimer-inline">
          <text class="ai-disclaimer-text">请核对金额、日期和分类后确认记入账本</text>
        </view>

        <view class="sheet-footer">
          <button class="sheet-btn secondary compact-cancel" @tap="closeDraftModal">取消</button>
          <button class="sheet-btn primary" :loading="savingDrafts" :disabled="!drafts.length || savingDrafts" @tap="confirmSaveDrafts">
            确认记入（{{ drafts.length }}笔）
          </button>
        </view>
      </view>
    </view>

    <!-- AI 语音/文字智能改账确认弹窗（前后对比 Diff + 可微调） -->
    <view v-if="updateModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="closeUpdateModal"></view>
      <view class="modal-sheet tall-sheet">
        <view class="sheet-header">
          <view>
            <view class="sheet-title-row">
              <AppIcon name="sparkles" color="#ff6b9d" :size="34" />
              <text class="sheet-title">语音改账确认</text>
            </view>
            <text class="sheet-sub">{{ updateSummary }}</text>
          </view>
          <text class="sheet-close" @tap="closeUpdateModal">✕</text>
        </view>

        <view v-if="updateTranscript" class="transcript-box">
          <text class="transcript-label">识别原话：</text>
          <text class="transcript-text">{{ updateTranscript }}</text>
        </view>

        <view class="sheet-body-wrap">
          <scroll-view class="sheet-body-scroll" scroll-y @scroll="editingUpdateAmountIdx = -1">
            <view class="sheet-body-inner">
              <view v-for="(item, idx) in updateProposals" :key="item.entryId" class="draft-card update-diff-card">
                <view class="draft-head">
                  <view class="update-origin-tag">
                    <AppIcon name="edit" color="#3a7577" :size="22" />
                    <text>原记录：{{ item.before.title }}（{{ item.before.entryDate }} · ¥{{ formatMoney(item.before.amount) }}）</text>
                  </view>
                  <text v-if="updateProposals.length > 1" class="draft-remove" @tap="removeUpdateProposal(idx)">移除</text>
                </view>

                <!-- 变更项高亮对比 -->
                <view class="diff-pills">
                  <view v-for="(line, lIdx) in formatUpdateDiffLines(item)" :key="lIdx" class="diff-pill">
                    <text>{{ line }}</text>
                  </view>
                </view>

                <!-- 修改后结果可微调 -->
                <view class="draft-row">
                  <view class="draft-cat-pill" @tap="toggleUpdateCatPicker(idx)">
                    <AppIcon :name="catVisual(item.after.categoryKey).icon" :color="catVisual(item.after.categoryKey).color" :size="28" />
                    <text>{{ item.after.categoryName }}</text>
                    <text class="iconfont icon-a-icon-down pill-caret"></text>
                  </view>
                  <view class="draft-amount-box" :class="{ editing: editingUpdateAmountIdx === idx }" @tap.stop="editingUpdateAmountIdx = idx">
                    <text class="currency">¥</text>
                    <input
                      v-if="editingUpdateAmountIdx === idx"
                      v-model="item.after.amount"
                      type="digit"
                      :focus="true"
                      class="draft-amount-input"
                      placeholder="0.00"
                      @blur="editingUpdateAmountIdx = -1"
                      @confirm="editingUpdateAmountIdx = -1"
                    />
                    <text v-else class="draft-amount-display">{{ item.after.amount || "0.00" }}</text>
                  </view>
                </view>

                <view v-if="activeUpdateCatIdx === idx" class="inline-cat-grid">
                  <view
                    v-for="cat in categoriesForType(item.after.type)"
                    :key="cat.key"
                    class="cat-chip"
                    :class="{ active: item.after.categoryKey === cat.key }"
                    @tap="pickUpdateCategory(item, cat)"
                  >
                    <AppIcon :name="catVisual(cat.key).icon" :color="catVisual(cat.key).color" :size="24" />
                    <text>{{ cat.name }}</text>
                  </view>
                </view>

                <view class="draft-fields">
                  <input v-model="item.after.title" class="draft-input" placeholder="消费事项" />
                  <view class="draft-sub-row">
                    <picker mode="date" :value="item.after.entryDate" @change="(e) => (item.after.entryDate = e.detail.value)">
                      <view class="draft-pill" :class="{ changed: item.after.entryDate !== item.before.entryDate }">
                        <AppIcon name="calendar" color="#5a7c9a" :size="24" />
                        <text>{{ item.after.entryDate }}</text>
                      </view>
                    </picker>
                    <picker
                      mode="selector"
                      :range="paymentMethods"
                      :value="paymentIndex(item.after.paymentMethod)"
                      @change="(e) => (item.after.paymentMethod = paymentMethods[Number(e.detail.value)])"
                    >
                      <view class="draft-pill" :class="{ changed: item.after.paymentMethod !== item.before.paymentMethod }">
                        <AppIcon name="credit-card" color="#5a7c9a" :size="24" />
                        <text>{{ item.after.paymentMethod }}</text>
                        <text class="iconfont icon-a-icon-down pill-caret"></text>
                      </view>
                    </picker>
                  </view>
                  <input v-model="item.after.note" class="draft-note-input" placeholder="备注（可选）" />
                </view>
              </view>
            </view>
          </scroll-view>
        </view>

        <view class="ai-disclaimer-inline">
          <text class="ai-disclaimer-text">请核对变更内容后确认更新记录</text>
        </view>

        <view class="sheet-footer">
          <button class="sheet-btn secondary compact-cancel" @tap="closeUpdateModal">取消</button>
          <button class="sheet-btn primary" :loading="savingUpdates" :disabled="!updateProposals.length || savingUpdates" @tap="confirmApplyUpdates">
            确认修改（{{ updateProposals.length }}条）
          </button>
        </view>
      </view>
    </view>

    <!-- 手动记一笔 / 编辑已有条目弹窗 -->
    <view v-if="manualModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="closeManualModal"></view>
      <view class="modal-sheet tall-sheet">
        <view class="sheet-header">
          <text class="sheet-title">{{ editingEntryId ? (editingReadOnly ? "查看记账记录" : "编辑记账记录") : "手动记一笔" }}</text>
          <text class="sheet-close" @tap="closeManualModal">✕</text>
        </view>

        <!-- 新增时显示目标账本防记错条；编辑他人记录时显示只读提示 -->
        <view v-if="!editingEntryId" class="target-book-bar" :class="{ shared: manualTargetBook && !manualTargetBook.personal }">
          <view class="target-book-main">
            <text class="target-book-label">将记入：</text>
            <AppIcon :name="bookVisual(manualTargetBook).icon" :color="bookVisual(manualTargetBook).color" :size="24" />
            <text class="target-book-name">{{ manualTargetBook?.name || "个人账本" }}</text>
            <text class="target-book-tag">{{ manualTargetBook?.personal ? "私密" : "共享" }}</text>
          </view>
          <view v-if="books.length > 1" class="target-book-switch" @tap="manualBookPickerOpen = !manualBookPickerOpen">
            <text>{{ manualBookPickerOpen ? "收起" : "切换账本" }}</text>
            <text v-if="!manualBookPickerOpen" class="iconfont icon-a-icon-down switch-caret"></text>
          </view>
        </view>
        <view v-if="!editingEntryId && manualBookPickerOpen && books.length > 1" class="target-book-options">
          <view
            v-for="b in books"
            :key="b.id"
            class="target-book-chip"
            :class="{ active: String(manualTargetBookId) === String(b.id) }"
            @tap="pickManualTargetBook(b.id)"
          >
            <AppIcon :name="bookVisual(b).icon" :color="String(manualTargetBookId) === String(b.id) ? '#ff6b9d' : bookVisual(b).color" :size="22" />
            <text>{{ b.name }}</text>
          </view>
        </view>
        <view v-if="editingEntryId && editingReadOnly" class="readonly-banner">
          <AppIcon name="lock" color="#5a7c9a" :size="26" />
          <text>该笔记录由「{{ editingEntryObj?.recorderName || "同伴" }}」记入，仅记账人本人或账本创建者可修改或删除</text>
        </view>

        <view class="sheet-body-wrap">
          <scroll-view class="sheet-body-scroll" scroll-y @scroll="editingManualAmount = false">
            <view class="sheet-body-inner" :class="{ 'is-readonly': editingReadOnly }">
            <view class="manual-type-tabs">
            <view
              class="manual-type-tab"
              :class="{ active: manualForm.type === 'EXPENSE' }"
              @tap="!editingReadOnly && switchManualType('EXPENSE')"
            >支出</view>
            <view
              class="manual-type-tab income"
              :class="{ active: manualForm.type === 'INCOME' }"
              @tap="!editingReadOnly && switchManualType('INCOME')"
            >收入</view>
          </view>

          <view class="manual-amount-card" @tap="!editingReadOnly && (editingManualAmount = true)">
            <text class="manual-currency">¥</text>
            <input
              v-if="editingManualAmount && !editingReadOnly"
              v-model="manualForm.amount"
              type="digit"
              :focus="true"
              class="manual-amount-input"
              placeholder="0.00"
              @blur="editingManualAmount = false"
              @confirm="editingManualAmount = false"
            />
            <text v-else class="manual-amount-display" :class="{ empty: !manualForm.amount }">
              {{ manualForm.amount || "0.00" }}
            </text>
          </view>

          <view class="section-label-row">
            <view class="section-label-left">
              <text class="section-label">选择分类</text>
              <text class="selected-cat-crumb">{{ manualCategoryBreadcrumb }}</text>
            </view>
            <text v-if="!editingReadOnly" class="section-action-link" @tap="openCustomCategoryModal('', 'GROUP')">+ 新增大类</text>
          </view>
          <!-- 一级大类网格 -->
          <view class="cat-grid">
            <view
              v-for="grp in manualCategoryTree"
              :key="grp.key"
              class="cat-tile"
              :class="{ active: manualParentKey === grp.key }"
              @tap="!editingReadOnly && selectManualGroup(grp)"
            >
              <view class="cat-icon-badge" :style="{ background: catVisual(grp.key).bg }">
                <AppIcon :name="catVisual(grp.key).icon" :color="catVisual(grp.key).color" :size="36" />
              </view>
              <text class="cat-tile-name">{{ grp.name }}</text>
            </view>
          </view>
          <!-- 二级细分类目胶囊区 -->
          <view v-if="manualActiveGroup" class="sub-cat-panel">
            <view class="sub-cat-panel-head">
              <text class="sub-cat-panel-title">「{{ manualActiveGroup.name }}」二级细分类目</text>
              <text v-if="!editingReadOnly" class="sub-cat-add-link" @tap="openCustomCategoryModal(manualActiveGroup.key, 'CATEGORY')">+ 新增子类</text>
            </view>
            <view v-if="manualActiveGroup.children?.length" class="sub-cat-chips">
              <view
                v-for="sub in manualActiveGroup.children"
                :key="sub.key"
                class="sub-cat-chip"
                :class="{ active: manualForm.categoryKey === sub.key }"
                @tap="!editingReadOnly && selectManualCategory(sub)"
              >
                <AppIcon
                  :name="catVisual(sub.key).icon"
                  :color="manualForm.categoryKey === sub.key ? '#d64580' : catVisual(sub.key).color"
                  :size="24"
                />
                <text>{{ sub.name }}</text>
              </view>
            </view>
            <view v-else class="sub-cat-empty-wrap">
              <view
                class="sub-cat-chip"
                :class="{ active: manualForm.categoryKey === manualActiveGroup.key }"
                @tap="!editingReadOnly && selectManualCategory({ key: manualActiveGroup.key, name: manualActiveGroup.name, emoji: manualActiveGroup.emoji || '🏷️', parentKey: manualActiveGroup.key })"
              >
                <AppIcon
                  :name="catVisual(manualActiveGroup.key).icon"
                  :color="manualForm.categoryKey === manualActiveGroup.key ? '#d64580' : catVisual(manualActiveGroup.key).color"
                  :size="24"
                />
                <text>{{ manualActiveGroup.name }}（直接记入）</text>
              </view>
              <text class="sub-cat-empty-tip">可点右上角「+ 新增子类」继续细分</text>
            </view>
          </view>

          <view class="form-row">
            <text class="form-row-label">事项标题</text>
            <input v-model="manualForm.title" :disabled="editingReadOnly" class="form-row-input" placeholder="例如：午饭、打车、交电费" />
          </view>
          <view class="form-row">
            <text class="form-row-label">记账日期</text>
            <picker mode="date" :disabled="editingReadOnly" :value="manualForm.entryDate" @change="(e) => (manualForm.entryDate = e.detail.value)">
              <view class="form-row-picker">
                <text>{{ manualForm.entryDate }}</text>
                <text v-if="!editingReadOnly" class="iconfont icon-a-icon-down picker-caret"></text>
              </view>
            </picker>
          </view>
          <view class="form-row">
            <text class="form-row-label">支付方式</text>
            <view class="pay-chips">
              <text
                v-for="pm in paymentMethods"
                :key="pm"
                class="pay-chip"
                :class="{ active: manualForm.paymentMethod === pm }"
                @tap="!editingReadOnly && (manualForm.paymentMethod = pm)"
              >{{ pm }}</text>
            </view>
          </view>
          <view class="form-row">
            <text class="form-row-label">备注</text>
            <input v-model="manualForm.note" :disabled="editingReadOnly" class="form-row-input" placeholder="可选，记录地点或同行人" />
          </view>
          </view>
          </scroll-view>
        </view>

        <view v-if="editingEntryId && !editingReadOnly" class="manual-edit-footer-wrap">
          <text class="manual-voice-edit-hint">按住语音改此条：可说“日期改今天”“金额改15”“分类改生活用品”</text>
          <view class="sheet-footer manual-edit-footer">
            <view class="sheet-btn-delete" @tap="deleteEditingEntry">删除</view>
            <view
              class="manual-voice-edit-btn"
              :class="{ recording: isRecording && manualVoiceEditing }"
              @touchstart.prevent="startManualVoiceEdit"
              @touchend.prevent="handleVoiceEnd"
              @touchcancel.prevent="handleVoiceCancel"
            >
              <AppIcon name="mic" color="#ffffff" :size="28" />
              <text class="manual-voice-edit-label">
                {{ isRecording && manualVoiceEditing ? `听你说 ${recordSeconds}s…` : "按住语音改" }}
              </text>
            </view>
            <button
              class="sheet-btn primary manual-save-btn"
              :loading="savingManual"
              :disabled="savingManual"
              @tap="saveManualEntry"
            >
              保存修改
            </button>
          </view>
        </view>
        <view v-else class="sheet-footer">
          <button
            v-if="!editingReadOnly"
            class="sheet-btn primary"
            :loading="savingManual"
            :disabled="savingManual"
            @tap="saveManualEntry"
          >
            确认记账
          </button>
          <button v-else class="sheet-btn primary" @tap="closeManualModal">关闭</button>
        </view>
      </view>
    </view>

    <!-- 账本切换 & 新建共享账本弹窗 -->
    <view v-if="bookModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="closeBookModal"></view>
      <view class="modal-sheet tall-sheet">
        <view class="sheet-header">
          <view>
            <view class="sheet-title-row">
              <AppIcon name="book" color="#ff6b9d" :size="34" />
              <text class="sheet-title">{{ createBookMode ? "新建共享账本" : "切换记账本" }}</text>
            </view>
            <text class="sheet-sub">
              {{ createBookMode ? "新建后可通过微信邀请同伴一起记账与对账" : "个人私密账本与多人共享账本相互独立" }}
            </text>
          </view>
          <text class="sheet-close" @tap="closeBookModal">✕</text>
        </view>

        <view class="sheet-body-wrap">
          <scroll-view class="sheet-body-scroll" scroll-y>
            <view class="sheet-body-inner">
              <template v-if="!createBookMode">
                <view
                  v-for="b in books"
                  :key="b.id"
                  class="book-option"
                  :class="{ active: currentBook && String(currentBook.id) === String(b.id) }"
                  @tap="switchBook(b)"
                >
                  <view class="book-opt-badge" :style="{ background: bookVisual(b).bg }">
                    <AppIcon :name="bookVisual(b).icon" :color="bookVisual(b).color" :size="34" />
                  </view>
                  <view class="book-opt-info">
                    <view class="book-opt-top">
                      <text class="book-opt-name">{{ b.name }}</text>
                      <text v-if="currentBook && String(currentBook.id) === String(b.id)" class="book-cur-badge">当前</text>
                    </view>
                    <text class="book-opt-desc">
                      {{ b.personal ? "仅自己可见 · 个人私密账本" : `${b.memberCount}人共记 · ${b.currentRole === "OWNER" ? "我创建的" : "受邀加入"}${b.defaultCalculatorName ? ` · 默认分账：${b.defaultCalculatorName}` : ""}` }}
                    </text>
                  </view>
                  <text
                    v-if="!b.personal"
                    class="book-manage-link"
                    @tap.stop="goManageBook(b.id)"
                  >管理 ›</text>
                </view>

                <view class="book-option create-trigger" @tap="enterCreateBookMode">
                  <view class="calc-icon-circle ai">
                    <AppIcon name="users" color="#ff6b9d" :size="36" />
                  </view>
                  <view class="book-opt-info">
                    <text class="book-opt-name">新建共享账本</text>
                    <text class="book-opt-desc">情侣生活、合租日常、旅行出游，邀请微信好友一起记</text>
                  </view>
                  <text class="calc-go">新建 ›</text>
                </view>

                <view class="account-entry-row" @tap="openAccountFromModal">
                  <text class="account-entry-text">我的账号与称呼设置</text>
                  <text class="account-entry-arrow">前往 ›</text>
                </view>
              </template>

              <template v-else>
                <text class="section-label">选择账本图标</text>
                <view class="book-icon-grid">
                  <view
                    v-for="ic in bookIconOptions"
                    :key="ic"
                    class="book-icon-chip"
                    :class="{ active: newBookForm.icon === ic }"
                    @tap="newBookForm.icon = ic"
                  >
                    <AppIcon :name="bookVisual({ icon: ic }).icon" :color="newBookForm.icon === ic ? '#ff6b9d' : bookVisual({ icon: ic }).color" :size="34" />
                  </view>
                </view>

                <view class="form-row">
                  <text class="form-row-label">共享账本名称</text>
                  <input
                    v-model="newBookForm.name"
                    class="form-row-input"
                    maxlength="60"
                    placeholder="例如：两人小家、合租日常、厦门旅行"
                  />
                </view>

                <view class="form-row">
                  <text class="form-row-label">默认关联分账计算器（可选，便于月底一键结算）</text>
                  <picker
                    mode="selector"
                    :range="createBookCalcLabels"
                    :value="createBookCalcIndex"
                    @change="onCreateBookCalcPick"
                  >
                    <view class="form-row-picker">
                      <text>{{ createBookCalcLabels[createBookCalcIndex] || "暂不关联" }}</text>
                      <text class="iconfont icon-a-icon-down picker-caret"></text>
                    </view>
                  </picker>
                </view>
              </template>
            </view>
          </scroll-view>
        </view>

        <view v-if="createBookMode" class="sheet-footer">
          <button class="sheet-btn secondary" @tap="createBookMode = false">返回列表</button>
          <button class="sheet-btn primary" :loading="creatingBook" :disabled="creatingBook" @tap="submitCreateBook">
            创建共享账本
          </button>
        </view>
      </view>
    </view>

    <!-- 共享账本月度一键结算弹窗（极简 AA 清算 + 计算器分账双模式） -->
    <view v-if="settlementModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="settlementModalVisible = false"></view>
      <view class="modal-sheet tall-sheet">
        <view class="sheet-header">
          <view>
            <view class="sheet-title-row">
              <AppIcon name="calculator" color="#ff6b9d" :size="34" />
              <text class="sheet-title">月度结算</text>
            </view>
            <text class="sheet-sub">{{ year }}年{{ month }}月 · {{ currentBook?.name || "共享账本" }}</text>
          </view>
          <text class="sheet-close" @tap="settlementModalVisible = false">✕</text>
        </view>

        <view class="settle-mode-tabs">
          <view class="settle-mode-tab" :class="{ active: settlementTab === 'aa' }" @tap="settlementTab = 'aa'">
            极简 AA 清算
          </view>
          <view class="settle-mode-tab" :class="{ active: settlementTab === 'calculator' }" @tap="settlementTab = 'calculator'">
            按计算器分账
          </view>
        </view>

        <view class="sheet-body-wrap">
          <scroll-view class="sheet-body-scroll" scroll-y>
            <view class="sheet-body-inner">
              <!-- Tab 1: 极简 AA 清算 -->
              <template v-if="settlementTab === 'aa'">
                <view v-if="aaSettlement" class="aa-summary-card">
                  <view class="aa-kpi-row">
                    <view class="aa-kpi">
                      <text class="aa-kpi-label">本月总支出</text>
                      <text class="aa-kpi-val">¥{{ formatMoney(aaSettlement.totalExpense) }}</text>
                    </view>
                    <view class="aa-kpi">
                      <text class="aa-kpi-label">人均应付（{{ aaSettlement.participantCount }}人）</text>
                      <text class="aa-kpi-val accent">¥{{ formatMoney(aaSettlement.perPersonAmount) }}</text>
                    </view>
                  </view>
                  <view v-if="aaSettlement.settled" class="aa-settled-badge">
                    <AppIcon name="check-circle" color="#16a34a" :size="24" />
                    <text>已结清 · {{ aaSettlement.settledByName || "成员" }}于 {{ aaSettlement.settledAt || "本月" }}确认</text>
                  </view>
                </view>

                <text class="section-label">成员垫付明细</text>
                <view v-if="aaSettlement?.memberBalances?.length" class="aa-list">
                  <view v-for="m in aaSettlement.memberBalances" :key="m.accountId" class="aa-member-row">
                    <view class="aa-member-left">
                      <text class="aa-member-name">{{ m.displayName }}</text>
                      <text class="aa-member-sub">已垫付 ¥{{ formatMoney(m.paid) }} · 应付 ¥{{ formatMoney(m.shouldPay) }}</text>
                    </view>
                    <text class="aa-member-net" :class="Number(m.netBalance) >= 0 ? 'pos' : 'neg'">
                      {{ Number(m.netBalance) >= 0 ? `应收 +¥${formatMoney(m.netBalance)}` : `应付 ¥${formatMoney(Math.abs(m.netBalance))}` }}
                    </text>
                  </view>
                </view>

                <text class="section-label">极简转账方案（最少转账次数）</text>
                <view v-if="!aaSettlement?.transfers?.length" class="aa-balanced-tip">
                  <AppIcon name="check-circle" color="#16a34a" :size="30" />
                  <text>收支已平衡，本月无需转账</text>
                </view>
                <view v-else class="aa-transfer-list">
                  <view v-for="(tr, idx) in aaSettlement.transfers" :key="idx" class="aa-transfer-card">
                    <view class="aa-transfer-names">
                      <text class="aa-from">{{ tr.fromName }}</text>
                      <AppIcon name="arrow-right" color="#ff6b9d" :size="24" />
                      <text class="aa-to">{{ tr.toName }}</text>
                    </view>
                    <text class="aa-transfer-amt">¥{{ formatMoney(tr.amount) }}</text>
                  </view>
                </view>
              </template>

              <!-- Tab 2: 按计算器分账（原有流程） -->
              <template v-else>
                <text class="section-label">结算范围</text>
                <view class="settle-scope-tabs">
                  <view
                    class="settle-scope-tab"
                    :class="{ active: settlementOnlyUnlinked }"
                    @tap="settlementOnlyUnlinked = true"
                  >
                    <text class="scope-title">仅未分账支出</text>
                    <text class="scope-sub">{{ settlementPreviewUnlinked.unlinkedCount }}笔 · ¥{{ formatMoney(settlementPreviewUnlinked.totalAmount) }}</text>
                  </view>
                  <view
                    class="settle-scope-tab"
                    :class="{ active: !settlementOnlyUnlinked }"
                    @tap="settlementOnlyUnlinked = false"
                  >
                    <text class="scope-title">本月全部支出</text>
                    <text class="scope-sub">{{ settlementPreviewAll.totalExpenseCount }}笔 · ¥{{ formatMoney(settlementPreviewAll.totalAmount) }}</text>
                  </view>
                </view>
                <view class="settle-pick-entries-row" @tap="enterSelectModeFromSettlement">
                  <view class="settle-pick-left">
                    <AppIcon name="list" color="#4e8587" :size="26" />
                    <text class="settle-pick-text">只分其中几笔？返回列表手动勾选明细</text>
                  </view>
                  <text class="settle-pick-go">去勾选 ›</text>
                </view>

                <text class="section-label">目标分账计算器</text>
                <view v-if="!sortedCalculators.length" class="empty-calc-tip">
                  <text>还没有可用的分账计算器，可以先去新建一个</text>
                </view>
                <view
                  v-for="calc in sortedCalculators"
                  :key="calc.id"
                  class="calc-option"
                  :class="{ 'is-picked': String(settlementCalcId) === String(calc.id) }"
                  @tap="settlementCalcId = calc.id"
                >
                  <text class="calc-avatar">{{ calc.avatar || "📒" }}</text>
                  <view class="calc-info">
                    <view class="book-opt-top">
                      <text class="calc-name">{{ calc.name }}</text>
                      <text v-if="isDefaultCalculator(calc.id)" class="default-calc-badge">账本默认</text>
                    </view>
                    <text class="calc-desc">{{ calc.description || "自动填入金额并试算成员分摊" }}</text>
                  </view>
                  <text class="calc-go">{{ String(settlementCalcId) === String(calc.id) ? "✓" : "选择" }}</text>
                </view>

                <view class="calc-option ai-create" @tap="createCalculatorWithAiFromSettle">
                  <view class="calc-icon-circle ai">
                    <AppIcon name="sparkles" color="#ff6b9d" :size="36" />
                  </view>
                  <view class="calc-info">
                    <text class="calc-name">口述快捷新建分账计算器</text>
                    <text class="calc-desc">说一句话快速填入人员与分摊比例</text>
                  </view>
                  <text class="calc-go">新建 ›</text>
                </view>
              </template>
            </view>
          </scroll-view>
        </view>

        <view v-if="settlementTab === 'aa'" class="sheet-footer">
          <button class="sheet-btn secondary" :disabled="!aaSettlement" @tap="exportAaPoster">
            生成对账长图
          </button>
          <button
            class="sheet-btn primary"
            :loading="markingSettlement"
            :disabled="!aaSettlement || markingSettlement"
            @tap="toggleMarkAaSettled"
          >
            {{ aaSettlement?.settled ? "撤销结清状态" : "标记本月已结清" }}
          </button>
        </view>
        <view v-else class="sheet-footer">
          <button class="sheet-btn secondary" @tap="settlementModalVisible = false">取消</button>
          <button
            class="sheet-btn primary"
            :disabled="!activeSettlement.entries.length || !settlementCalcId"
            @tap="confirmMonthlySettlement"
          >
            带入 ¥{{ formatMoney(activeSettlement.totalAmount) }} 去分账 →
          </button>
        </view>
      </view>
    </view>

    <!-- 月度预算与分类预算设置弹窗 -->
    <view v-if="budgetModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="budgetModalVisible = false"></view>
      <view class="modal-sheet tall-sheet">
        <view class="sheet-header">
          <view>
            <view class="sheet-title-row">
              <AppIcon name="target" color="#ff6b9d" :size="34" />
              <text class="sheet-title">月度预算设置</text>
            </view>
            <text class="sheet-sub">{{ currentBook?.name || "个人账本" }} · 超 80% 橙色预警，超支红色提醒</text>
          </view>
          <text class="sheet-close" @tap="budgetModalVisible = false">✕</text>
        </view>
        <view class="sheet-body-wrap">
          <scroll-view class="sheet-body-scroll" scroll-y @scroll="editingBudgetKey = ''">
            <view class="sheet-body-inner">
              <view class="form-row">
                <text class="form-row-label">月度总预算（元，留空或填 0 表示不限制）</text>
                <view class="manual-amount-card compact" @tap="editingBudgetKey = '__TOTAL__'">
                  <text class="manual-currency">¥</text>
                  <input
                    v-if="editingBudgetKey === '__TOTAL__'"
                    v-model="budgetForm.monthlyBudget"
                    type="digit"
                    :focus="true"
                    class="manual-amount-input"
                    placeholder="例如：3000"
                    @blur="editingBudgetKey = ''"
                    @confirm="editingBudgetKey = ''"
                  />
                  <text v-else class="manual-amount-display" :class="{ empty: !budgetForm.monthlyBudget }">
                    {{ budgetForm.monthlyBudget || "例如：3000" }}
                  </text>
                </view>
              </view>
              <text class="section-label">大类预算（可选，自动汇总该大类下全部二级支出）</text>
              <view class="cat-budget-list">
                <view v-for="grp in expenseGroups" :key="grp.key" class="cat-budget-row" @tap="editingBudgetKey = grp.key">
                  <view class="cat-budget-left">
                    <view class="cat-mini-badge" :style="{ background: catVisual(grp.key).bg }">
                      <AppIcon :name="catVisual(grp.key).icon" :color="catVisual(grp.key).color" :size="26" />
                    </view>
                    <text class="cat-budget-name">{{ grp.name }}</text>
                  </view>
                  <input
                    v-if="editingBudgetKey === grp.key"
                    v-model="budgetForm.categories[grp.key]"
                    type="digit"
                    :focus="true"
                    class="cat-budget-input"
                    placeholder="不限"
                    @blur="editingBudgetKey = ''"
                    @confirm="editingBudgetKey = ''"
                  />
                  <text v-else class="cat-budget-display" :class="{ empty: !budgetForm.categories[grp.key] }">
                    {{ budgetForm.categories[grp.key] || "不限" }}
                  </text>
                </view>
              </view>
            </view>
          </scroll-view>
        </view>
        <view class="sheet-footer">
          <button class="sheet-btn secondary" @tap="clearBudgetForm">清空预算</button>
          <button class="sheet-btn primary" :loading="savingBudget" :disabled="savingBudget" @tap="saveBudgetSettings">
            保存预算
          </button>
        </view>
      </view>
    </view>

    <!-- 快捷模板 / 每月固定账单弹窗 -->
    <view v-if="templateModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="templateModalVisible = false"></view>
      <view class="modal-sheet tall-sheet">
        <view class="sheet-header">
          <view>
            <view class="sheet-title-row">
              <AppIcon name="repeat" color="#ff6b9d" :size="34" />
              <text class="sheet-title">{{ templateCreateMode ? (editingTemplateId ? "编辑固定/快捷模板" : "新增快捷/固定模板") : "快捷模板与固定账单" }}</text>
            </view>
            <text class="sheet-sub">
              {{ templateCreateMode
                ? (editingTemplateId
                  ? (isPersonalBook ? "修改名称、金额、分类或每月入账日后保存" : "仅自己可见与导入，修改后不影响账本同伴")
                  : (isPersonalBook ? "支持房租、宽带、地铁卡、会员等每月固定账单" : "仅本人维护与一键入账，入账自动记在自己名下"))
                : (isPersonalBook
                  ? `${year}年${month}月 · 勾选模板一键批量入账，可随时编辑修改`
                  : `${year}年${month}月 · 仅自己可见与导入，入账自动记在自己名下`) }}
            </text>
          </view>
          <text class="sheet-close" @tap="templateModalVisible = false">✕</text>
        </view>
        <view class="sheet-body-wrap">
          <scroll-view class="sheet-body-scroll" scroll-y>
            <view class="sheet-body-inner">
              <template v-if="!templateCreateMode">
                <view v-if="!templates.length" class="empty-inline-card">
                  <text class="empty-inline-title">还没有快捷或固定账单模板</text>
                  <text class="empty-inline-desc">可以把房租、水电、宽带、通勤卡存成模板，每月一键入账</text>
                </view>
                <view
                  v-for="tpl in templates"
                  :key="tpl.id"
                  class="tpl-card"
                  :class="{ checked: selectedTemplateIds.includes(tpl.id) }"
                  @tap="toggleSelectTemplate(tpl.id)"
                >
                  <view class="check-box" :class="{ on: selectedTemplateIds.includes(tpl.id) }">
                    {{ selectedTemplateIds.includes(tpl.id) ? "✓" : "" }}
                  </view>
                  <view class="cat-mini-badge" :style="{ background: catVisual(tpl.categoryKey).bg }">
                    <AppIcon :name="catVisual(tpl.categoryKey).icon" :color="catVisual(tpl.categoryKey).color" :size="28" />
                  </view>
                  <view class="tpl-main">
                    <view class="tpl-top">
                      <text class="tpl-name">{{ tpl.name }}</text>
                      <text class="tpl-amt" :class="tpl.type === 'INCOME' ? 'income' : ''">
                        {{ tpl.type === "INCOME" ? "+" : "-" }}¥{{ formatMoney(tpl.amount) }}
                      </text>
                    </view>
                    <view class="tpl-tags">
                      <text class="tag-cat">{{ tpl.categoryName }}</text>
                      <text v-if="tpl.recurring" class="tag-recurring">每月{{ tpl.dayOfMonth || 1 }}日固定</text>
                      <text v-else class="tag-quick-pill">首页一点即记</text>
                      <text v-if="tpl.appliedThisMonth" class="tag-applied">本月已入账</text>
                    </view>
                  </view>
                  <view class="tpl-actions">
                    <view class="tpl-action-btn edit" @tap.stop="openEditTemplateForm(tpl)">
                      <AppIcon name="edit" color="#5a7c9a" :size="26" />
                    </view>
                    <view class="tpl-action-btn" @tap.stop="removeTemplate(tpl)">
                      <AppIcon name="trash" color="#a0b0c0" :size="26" />
                    </view>
                  </view>
                </view>
              </template>

              <template v-else>
                <view class="manual-type-tabs">
                  <view class="manual-type-tab" :class="{ active: templateForm.type === 'EXPENSE' }" @tap="switchTemplateType('EXPENSE')">支出</view>
                  <view class="manual-type-tab income" :class="{ active: templateForm.type === 'INCOME' }" @tap="switchTemplateType('INCOME')">收入</view>
                </view>
                <view class="tpl-mode-grid">
                  <view
                    class="tpl-mode-card"
                    :class="{ active: !templateForm.recurring }"
                    @tap="templateForm.recurring = false"
                  >
                    <text class="tpl-mode-title">日常高频快捷</text>
                    <text class="tpl-mode-desc">放首页一点即记，适合地铁、咖啡</text>
                  </view>
                  <view
                    class="tpl-mode-card"
                    :class="{ active: templateForm.recurring }"
                    @tap="templateForm.recurring = true"
                  >
                    <text class="tpl-mode-title">每月固定账单</text>
                    <text class="tpl-mode-desc">按月顶部提醒，适合房租、宽带</text>
                  </view>
                </view>
                <view class="form-row">
                  <text class="form-row-label">模板名称</text>
                  <input
                    v-model="templateForm.name"
                    class="form-row-input"
                    :placeholder="templateForm.recurring ? '例如：每月房租、宽带费、视频会员' : '例如：上下班地铁、公交、早餐、咖啡'"
                  />
                </view>
                <view class="form-row">
                  <text class="form-row-label">默认金额（元）</text>
                  <input v-model="templateForm.amount" type="digit" class="form-row-input" placeholder="0.00" />
                </view>
                <view class="section-label-row">
                  <view class="section-label-left">
                    <text class="section-label">选择分类</text>
                    <text class="selected-cat-crumb">{{ templateCategoryBreadcrumb }}</text>
                  </view>
                </view>
                <view class="custom-parent-chips">
                  <view
                    v-for="grp in templateCategoryTree"
                    :key="grp.key"
                    class="custom-parent-chip"
                    :class="{ active: templateParentKey === grp.key }"
                    @tap="selectTemplateGroup(grp)"
                  >
                    <AppIcon :name="catVisual(grp.key).icon" :color="templateParentKey === grp.key ? '#d64580' : catVisual(grp.key).color" :size="22" />
                    <text>{{ grp.name }}</text>
                  </view>
                </view>
                <view v-if="templateActiveGroup" class="sub-cat-panel">
                  <view class="sub-cat-panel-head">
                    <text class="sub-cat-panel-title">「{{ templateActiveGroup.name }}」二级细分类目</text>
                  </view>
                  <view v-if="templateActiveGroup.children?.length" class="sub-cat-chips">
                    <view
                      v-for="sub in templateActiveGroup.children"
                      :key="sub.key"
                      class="sub-cat-chip"
                      :class="{ active: templateForm.categoryKey === sub.key }"
                      @tap="pickTemplateCategory(sub)"
                    >
                      <AppIcon
                        :name="catVisual(sub.key).icon"
                        :color="templateForm.categoryKey === sub.key ? '#d64580' : catVisual(sub.key).color"
                        :size="24"
                      />
                      <text>{{ sub.name }}</text>
                    </view>
                  </view>
                  <view v-else class="sub-cat-chips">
                    <view
                      class="sub-cat-chip"
                      :class="{ active: templateForm.categoryKey === templateActiveGroup.key }"
                      @tap="pickTemplateCategory({ key: templateActiveGroup.key, name: templateActiveGroup.name, parentKey: templateActiveGroup.key })"
                    >
                      <AppIcon
                        :name="catVisual(templateActiveGroup.key).icon"
                        :color="templateForm.categoryKey === templateActiveGroup.key ? '#d64580' : catVisual(templateActiveGroup.key).color"
                        :size="24"
                      />
                      <text>{{ templateActiveGroup.name }}（直接记入）</text>
                    </view>
                  </view>
                </view>
                <view v-if="templateForm.recurring" class="form-row">
                  <text class="form-row-label">每月入账日（1-31）</text>
                  <input v-model="templateForm.dayOfMonth" type="number" class="form-row-input" placeholder="例如：1 或 15" />
                  <text class="form-row-hint day-hint">一键入账时按该日期记录；遇 2 月或小月无该日期时，自动按当月最后一天入账</text>
                </view>
                <view class="form-row">
                  <text class="form-row-label">支付方式</text>
                  <view class="pay-chips">
                    <text
                      v-for="pm in paymentMethods"
                      :key="pm"
                      class="pay-chip"
                      :class="{ active: templateForm.paymentMethod === pm }"
                      @tap="templateForm.paymentMethod = pm"
                    >{{ pm }}</text>
                  </view>
                </view>
                <view class="form-row">
                  <text class="form-row-label">备注（可选）</text>
                  <input v-model="templateForm.note" class="form-row-input" placeholder="可选补充说明" />
                </view>
              </template>
            </view>
          </scroll-view>
        </view>
        <view v-if="!templateCreateMode" class="sheet-footer">
          <button class="sheet-btn secondary" @tap="openCreateTemplateForm">+ 新增模板</button>
          <button
            class="sheet-btn primary"
            :loading="applyingTemplates"
            :disabled="!selectedTemplateIds.length || applyingTemplates"
            @tap="applySelectedTemplates"
          >
            一键入账（{{ selectedTemplateIds.length }}笔）
          </button>
        </view>
        <view v-else class="sheet-footer">
          <button class="sheet-btn secondary" @tap="cancelTemplateForm">返回列表</button>
          <button class="sheet-btn primary" :loading="savingTemplate" :disabled="savingTemplate" @tap="submitCreateTemplate">
            {{ editingTemplateId ? "保存修改" : "保存模板" }}
          </button>
        </view>
      </view>
    </view>

    <!-- 自定义分类管理弹窗 -->
    <view v-if="customCatModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="customCatModalVisible = false"></view>
      <view class="modal-sheet tall-sheet">
        <view class="sheet-header">
          <view>
            <view class="sheet-title-row">
              <AppIcon name="tag" color="#ff6b9d" :size="34" />
              <text class="sheet-title">自定义分类管理</text>
            </view>
            <text class="sheet-sub">新增后会自动参与手动记账与语音/文字速记</text>
          </view>
          <text class="sheet-close" @tap="customCatModalVisible = false">✕</text>
        </view>
        <view class="sheet-body-wrap">
          <scroll-view class="sheet-body-scroll" scroll-y>
            <view class="sheet-body-inner">
              <view class="manual-type-tabs">
                <view class="manual-type-tab" :class="{ active: customCatForm.type === 'EXPENSE' }" @tap="switchCustomCatType('EXPENSE')">支出分类</view>
                <view class="manual-type-tab income" :class="{ active: customCatForm.type === 'INCOME' }" @tap="switchCustomCatType('INCOME')">收入分类</view>
              </view>

              <view class="custom-level-tabs">
                <view
                  class="custom-level-tab"
                  :class="{ active: customCatForm.level === 'GROUP' }"
                  @tap="customCatForm.level = 'GROUP'"
                >
                  <text class="custom-level-title">一级大类</text>
                  <text class="custom-level-desc">如：养车、育儿、美妆</text>
                </view>
                <view
                  class="custom-level-tab"
                  :class="{ active: customCatForm.level === 'CATEGORY' }"
                  @tap="customCatForm.level = 'CATEGORY'"
                >
                  <text class="custom-level-title">二级子类</text>
                  <text class="custom-level-desc">如：夜宵、洗车、护肤</text>
                </view>
              </view>

              <view class="form-row">
                <text class="form-row-label">
                  {{ customCatForm.level === "GROUP" ? "新一级大类名称（如：养车、育儿、美妆）" : "新二级分类名称（如：夜宵、早餐、洗车、护肤）" }}
                </text>
                <input
                  v-model="customCatForm.name"
                  maxlength="12"
                  class="form-row-input"
                  :placeholder="customCatForm.level === 'GROUP' ? '输入 1-12 字一级大类名称' : '输入 1-12 字二级分类名称'"
                />
              </view>

              <template v-if="customCatForm.level !== 'GROUP'">
                <text class="section-label">所属一级大类（统计时自动汇总至该大类）</text>
                <view class="custom-parent-chips">
                  <view
                    v-for="grp in groupsForType(customCatForm.type)"
                    :key="grp.key"
                    class="custom-parent-chip"
                    :class="{ active: customCatForm.parentKey === grp.key }"
                    @tap="customCatForm.parentKey = grp.key"
                  >
                    <AppIcon :name="catVisual(grp.key).icon" :color="customCatForm.parentKey === grp.key ? '#d64580' : catVisual(grp.key).color" :size="22" />
                    <text>{{ grp.name }}</text>
                  </view>
                </view>
              </template>

              <text class="section-label">选择图标（{{ visibleCustomIcons.length }}个）</text>
              <scroll-view
                class="icon-group-tabs-scroll"
                scroll-x
                scroll-with-animation
                :scroll-left="iconGroupScrollLeft"
                :show-scrollbar="false"
                @scroll="onIconGroupScroll"
              >
                <view class="icon-group-tabs">
                  <view
                    id="icon-group-tab-all"
                    class="icon-group-tab"
                    :class="{ active: customIconGroupKey === 'all' }"
                    @tap="selectCustomIconGroup('all')"
                  >全部</view>
                  <view
                    v-for="grp in customIconGroups"
                    :key="grp.key"
                    :id="'icon-group-tab-' + grp.key"
                    class="icon-group-tab"
                    :class="{ active: customIconGroupKey === grp.key }"
                    @tap="selectCustomIconGroup(grp.key)"
                  >{{ grp.label }}</view>
                </view>
              </scroll-view>
              <view class="custom-icon-grid">
                <view
                  v-for="ic in visibleCustomIcons"
                  :key="ic.name"
                  class="custom-icon-cell"
                  :class="{ active: customCatForm.iconName === ic.name }"
                  @tap="customCatForm.iconName = ic.name"
                >
                  <AppIcon :name="ic.name" :color="customCatForm.iconName === ic.name ? customCatForm.color : '#5a7c9a'" :size="30" />
                  <text class="custom-icon-label">{{ ic.label }}</text>
                </view>
              </view>

              <text class="section-label">选择配色</text>
              <view class="custom-color-row">
                <view
                  v-for="c in customColorOptions"
                  :key="c.color"
                  class="custom-color-dot"
                  :class="{ active: customCatForm.color === c.color }"
                  :style="{ background: c.color }"
                  @tap="pickCustomColor(c)"
                ></view>
              </view>

              <text class="section-label">已创建的自定义分类（{{ currentTypeCustomItems.length }}）</text>
              <view v-if="!currentTypeCustomItems.length" class="empty-inline-card compact">
                <text class="empty-inline-desc">暂无自定义分类，选择一级大类或二级子类后点击下方按钮即可添加</text>
              </view>
              <view v-else class="custom-cat-list">
                <view v-for="c in currentTypeCustomItems" :key="`${c.level}-${c.id}`" class="custom-cat-row">
                  <view class="custom-cat-left">
                    <view class="cat-mini-badge" :style="{ background: c.bgColor || '#fff0f6' }">
                      <AppIcon :name="c.iconName || 'tag'" :color="c.color || '#ff6b9d'" :size="28" />
                    </view>
                    <view class="custom-cat-copy">
                      <view class="custom-cat-title-line">
                        <text class="custom-cat-name">{{ c.name }}</text>
                        <text class="custom-level-badge" :class="{ group: c.level === 'GROUP' }">
                          {{ c.level === "GROUP" ? "一级大类" : "二级子类" }}
                        </text>
                      </view>
                      <text class="custom-cat-parent">
                        {{ c.level === "GROUP" ? "支持直接记账，也可在其下继续新增二级子类" : `归属：${c.parentName || "其他"}` }}
                      </text>
                    </view>
                  </view>
                  <view class="tpl-del-btn" @tap="removeCustomCategory(c)">
                    <AppIcon name="trash" color="#a0b0c0" :size="26" />
                  </view>
                </view>
              </view>
            </view>
          </scroll-view>
        </view>
        <view class="sheet-footer">
          <button class="sheet-btn secondary" @tap="customCatModalVisible = false">关闭</button>
          <button class="sheet-btn primary" :loading="savingCustomCat" :disabled="savingCustomCat" @tap="submitCreateCustomCategory">
            {{ customCatForm.level === "GROUP" ? "添加一级大类" : "添加二级分类" }}
          </button>
        </view>
      </view>
    </view>

    <!-- 导出 CSV & 月度账单长图弹窗 -->
    <view v-if="exportModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="exportModalVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <view>
            <view class="sheet-title-row">
              <AppIcon name="download" color="#ff6b9d" :size="34" />
              <text class="sheet-title">导出账单与分享月报</text>
            </view>
            <text class="sheet-sub">{{ currentBook?.name || "个人账本" }} · {{ year }}年{{ month }}月</text>
          </view>
          <text class="sheet-close" @tap="exportModalVisible = false">✕</text>
        </view>
        <view class="sheet-body-inner export-options">
          <view class="calc-option" @tap="handleExportExcel('month')">
            <view class="calc-icon-circle ai">
              <AppIcon name="file-text" color="#ff6b9d" :size="34" />
            </view>
            <view class="calc-info">
              <text class="calc-name">导出本月 Excel 表格（.xlsx）</text>
              <text class="calc-desc">含账单明细与收支汇总双工作表，支持微信预览与转发</text>
            </view>
            <text class="calc-go">导出 ›</text>
          </view>
          <view class="calc-option" @tap="handleExportExcel('year')">
            <view class="calc-icon-circle">
              <AppIcon name="download" color="#4e8587" :size="34" />
            </view>
            <view class="calc-info">
              <text class="calc-name">导出 {{ year }} 年全年 Excel（.xlsx）</text>
              <text class="calc-desc">汇总全年记账明细与分类占比，方便备份与年度复盘</text>
            </view>
            <text class="calc-go">导出 ›</text>
          </view>
          <view class="calc-option" @tap="handleGenerateMonthPoster">
            <view class="calc-icon-circle ai">
              <AppIcon name="image" color="#ff6b9d" :size="34" />
            </view>
            <view class="calc-info">
              <text class="calc-name">生成本月账单分享长图</text>
              <text class="calc-desc">含收支汇总、分类排行与大额支出，长按保存发群</text>
            </view>
            <text class="calc-go">生成 ›</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 已分账反向穿透：关联分账账单详情弹窗 -->
    <view v-if="linkedBillModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="linkedBillModalVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <view>
            <view class="sheet-title-row">
              <AppIcon name="calculator" color="#ff6b9d" :size="34" />
              <text class="sheet-title">关联分账账单详情</text>
            </view>
            <text class="sheet-sub">
              {{ linkedBillEntry?.linkedCalculatorName || "分账计算器" }}
              {{ linkedBillDetail ? ` · ${linkedBillDetail.year}年${linkedBillDetail.month}月` : "" }}
            </text>
          </view>
          <text class="sheet-close" @tap="linkedBillModalVisible = false">✕</text>
        </view>
        <scroll-view class="sheet-body" scroll-y>
          <view class="sheet-body-inner">
            <view v-if="linkedBillLoading" class="empty-inline-card compact">
              <text class="empty-inline-desc">正在加载分账明细…</text>
            </view>
            <view v-else-if="linkedBillError" class="empty-inline-card compact">
              <text class="empty-inline-desc">{{ linkedBillError }}</text>
            </view>
            <template v-else-if="linkedBillDetail">
              <view class="aa-summary-card">
                <view class="aa-kpi-row">
                  <view class="aa-kpi">
                    <text class="aa-kpi-label">分账总费用</text>
                    <text class="aa-kpi-val">¥{{ formatMoney(linkedBillDetail.totalAmount) }}</text>
                  </view>
                  <view class="aa-kpi">
                    <text class="aa-kpi-label">分账规则</text>
                    <text class="aa-kpi-val small">{{ linkedBillDetail.ruleName || "默认分账" }}</text>
                  </view>
                </view>
              </view>
              <text v-if="linkedBillFees.length" class="section-label">费用明细</text>
              <view v-if="linkedBillFees.length" class="aa-list">
                <view v-for="(f, idx) in linkedBillFees" :key="idx" class="aa-member-row">
                  <text class="aa-member-name">{{ f.emoji ? `${f.emoji} ` : "" }}{{ f.name }}</text>
                  <text class="aa-member-net">¥{{ formatMoney(f.amount) }}</text>
                </view>
              </view>
              <text v-if="linkedBillDetail.shares?.length" class="section-label">成员分摊结果</text>
              <view v-if="linkedBillDetail.shares?.length" class="aa-list">
                <view v-for="(s, idx) in linkedBillDetail.shares" :key="idx" class="aa-member-row">
                  <text class="aa-member-name">{{ s.emoji ? `${s.emoji} ` : "" }}{{ s.name }}</text>
                  <text class="aa-member-net neg">应付 ¥{{ formatMoney(s.amount) }}</text>
                </view>
              </view>
            </template>
          </view>
        </scroll-view>
        <view class="sheet-footer">
          <button class="sheet-btn secondary" @tap="linkedBillModalVisible = false">关闭</button>
          <button
            v-if="linkedBillEntry?.linkedCalculatorId"
            class="sheet-btn primary"
            @tap="goToLinkedBillList"
          >
            查看全部历史账单 ›
          </button>
        </view>
      </view>
    </view>

    <!-- 离屏海报画布（用于生成月报与 AA 对账单长图） -->
    <canvas
      canvas-id="ledgerPosterCanvas"
      class="offscreen-canvas"
      :style="{ width: '360px', height: '900px' }"
    ></canvas>

    <!-- 选择分账计算器弹窗（记账簿 -> 分账核心联动） -->
    <view v-if="splitModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="splitModalVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <view>
            <view class="sheet-title-row">
              <AppIcon name="calculator" color="#ff6b9d" :size="34" />
              <text class="sheet-title">选择分账计算器</text>
            </view>
            <text class="sheet-sub">
              已选 {{ pendingSplitEntries.length }} 笔，合计 ¥{{ formatMoney(pendingSplitTotal) }}，将自动带入金额和月份
            </text>
          </view>
          <text class="sheet-close" @tap="splitModalVisible = false">✕</text>
        </view>

        <scroll-view class="sheet-body" scroll-y>
          <view class="sheet-body-inner">
          <view v-if="!sortedCalculators.length" class="empty-calc-tip">
            <text>还没有分账计算器，可以直接口述快捷新建一个！</text>
          </view>
          <view
            v-for="calc in sortedCalculators"
            :key="calc.id"
            class="calc-option"
            @tap="goSplitWithCalculator(calc)"
          >
            <text class="calc-avatar">{{ calc.avatar || "📒" }}</text>
            <view class="calc-info">
              <view class="book-opt-top">
                <text class="calc-name">{{ calc.name }}</text>
                <text v-if="isDefaultCalculator(calc.id)" class="default-calc-badge">账本默认</text>
              </view>
              <text class="calc-desc">{{ calc.description || "点击自动填入金额并试算分摊" }}</text>
              <text v-if="splitPreviewText(calc)" class="calc-prefill-preview">{{ splitPreviewText(calc) }}</text>
            </view>
            <text class="calc-go">分账 ›</text>
          </view>

          <view class="calc-option ai-create" @tap="createCalculatorWithAi">
            <view class="calc-icon-circle ai">
              <AppIcon name="sparkles" color="#ff6b9d" :size="36" />
            </view>
            <view class="calc-info">
              <text class="calc-name">口述快捷新建分账计算器</text>
              <text class="calc-desc">说一句话快速填入人员与分摊方案，无需逐项配置</text>
            </view>
            <text class="calc-go">新建 ›</text>
          </view>
          </view>
        </scroll-view>
      </view>
    </view>

    <!-- 录音中悬浮指示层（置于全部弹窗之后且 z-index 最高，避免在草稿/编辑弹窗内按住语音时被遮挡） -->
    <view v-if="isRecording" class="recording-overlay">
      <view class="recording-box">
        <view class="recording-mic-circle" :class="{ warning: isRecordCountdownWarning }">
          <AppIcon name="mic" color="#ffffff" :size="56" />
        </view>
        <text class="recording-title">
          {{ manualVoiceEditing ? "正在语音改此条 " : (draftVoiceAppending ? "正在语音补充 " : "正在聆听 ") }}{{ recordSeconds }}s
        </text>
        <text v-if="isRecordCountdownWarning" class="recording-countdown">
          即将达到 60s 上限，剩余 {{ recordRemaining }}s
        </text>
        <text v-else-if="manualVoiceEditing" class="recording-hint">例如：「日期改成今天，金额改成15，标签改成生活用品」</text>
        <text v-else class="recording-hint">记账：「买苹果25，买抽纸18」 · 改账：「第一条日期改今天」</text>
        <view class="recording-actions">
          <view class="rec-cancel" @tap="handleVoiceCancel">取消</view>
          <view class="rec-done" @tap="handleVoiceEnd">说完了</view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, getCurrentInstance, nextTick, onMounted, onUnmounted, ref } from "vue";
import { onShareAppMessage, onShow } from "@dcloudio/uni-app";
import dayjs from "dayjs";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import {
  CUSTOM_CATEGORY_COLOR_OPTIONS,
  CUSTOM_CATEGORY_ICON_GROUPS,
  CUSTOM_CATEGORY_ICON_OPTIONS,
  getBookVisual,
  getCategoryVisual,
} from "@/utils/icons.js";
import { navigationLayout } from "@/utils/navigation.js";
import {
  DEFAULT_EXPENSE_CATEGORIES,
  DEFAULT_EXPENSE_GROUPS,
  DEFAULT_INCOME_CATEGORIES,
  DEFAULT_INCOME_GROUPS,
  DEFAULT_PAYMENT_METHODS,
  LEDGER_BOOK_ICONS,
  budgetStatusColor,
  buildCalendarGrid,
  buildCategoryTree,
  buildSplitPrefill,
  exportExcelFile,
  formatCompactMoney,
  formatDateISO,
  formatMoney,
  groupEntriesByDate,
  pad2,
  resolveActiveLedgerBook,
  resolveCategoryParentKey,
  savePendingSplitTransfer,
  selectMonthlySettlementEntries,
  setActiveLedgerBookId,
  sortCalculatorsForBook,
} from "@/utils/ledger.js";
import { generateAaSettlementPoster, generateMonthlyReportPoster } from "@/utils/ledgerPoster.js";
import { VOICE_MAX_SECONDS, VOICE_WARNING_SECONDS, createVoiceRecorder } from "@/utils/voiceRecorder.js";

const pageInstance = getCurrentInstance();

const statusBarHeight = ref(20);
const navHeight = ref(44);
const rightInset = ref(100);
const todayISO = dayjs().format("YYYY-MM-DD");

const year = ref(dayjs().year());
const month = ref(dayjs().month() + 1);
const isCurrentMonth = computed(
  () => year.value === dayjs().year() && month.value === dayjs().month() + 1
);
const viewMode = ref("list");
const filterType = ref("");
const selectedDate = ref("");
const selectedMemberId = ref(null);
const searchBarOpen = ref(false);
const searchKeyword = ref("");
const filterCategoryKey = ref("");
const catFilterScrollLeft = ref(0);
let actualCatScrollLeft = 0;
let searchDebounceTimer = null;
const loaded = ref(false);
const loadError = ref("");

// 当前账号与多账本状态
const currentAccount = ref(null);
const books = ref([]);
const activeBookId = ref(null);
const bookIconOptions = LEDGER_BOOK_ICONS;

const currentBook = computed(() => resolveActiveLedgerBook(books.value, activeBookId.value));
const isPersonalBook = computed(() => !currentBook.value || currentBook.value.personal !== false);

const ledger = ref({
  bookId: null,
  bookName: "个人账本",
  personal: true,
  currentRole: "OWNER",
  defaultCalculatorId: null,
  defaultCalculatorName: null,
  totalExpense: 0,
  totalIncome: 0,
  balance: 0,
  entryCount: 0,
  dailySummaries: [],
  memberStats: [],
  entries: [],
  budget: null,
  pendingRecurringCount: 0,
});

const hasMonthlyBudget = computed(
  () => Boolean(ledger.value?.budget?.monthlyBudget && Number(ledger.value.budget.monthlyBudget) > 0)
);
const budgetColor = computed(() => budgetStatusColor(ledger.value?.budget?.status));
const budgetStatusClass = computed(() => {
  const s = ledger.value?.budget?.status;
  if (s === "EXCEEDED") return "exceeded";
  if (s === "WARNING") return "warning";
  return "";
});

const hasActiveSearchFilter = computed(
  () => Boolean(searchKeyword.value.trim() || filterCategoryKey.value)
);

const selectedMemberLabel = computed(() => {
  if (selectedMemberId.value === null) return "";
  const hit = (ledger.value.memberStats || []).find(
    (m) => String(m.accountId) === String(selectedMemberId.value)
  );
  return hit ? hit.displayName : "";
});

const expenseCategories = ref([...DEFAULT_EXPENSE_CATEGORIES]);
const incomeCategories = ref([...DEFAULT_INCOME_CATEGORIES]);
const expenseGroups = ref([...DEFAULT_EXPENSE_GROUPS]);
const incomeGroups = ref([...DEFAULT_INCOME_GROUPS]);
const paymentMethods = ref([...DEFAULT_PAYMENT_METHODS]);
const manualParentKey = ref("cat_food");

const weekdayLabels = ["一", "二", "三", "四", "五", "六", "日"];
const typeFilterOptions = [
  { label: "全部", value: "" },
  { label: "支出", value: "EXPENSE" },
  { label: "收入", value: "INCOME" },
];

const pickerMonthValue = computed(() => `${year.value}-${pad2(month.value)}`);
const calendarCells = computed(() =>
  buildCalendarGrid(year.value, month.value, ledger.value.dailySummaries, todayISO)
);
const groupedEntries = computed(() => groupEntriesByDate(ledger.value.entries, todayISO));

// 账本切换 & 新建共享账本弹窗
const bookModalVisible = ref(false);
const createBookMode = ref(false);
const creatingBook = ref(false);
const newBookForm = ref({ name: "", icon: "💑", defaultCalculatorId: null });

// 输入与语音录音状态
const inputMode = ref("voice");
const aiTextInput = ref("");
const isRecording = ref(false);
const recordSeconds = ref(0);
const recordRemaining = ref(VOICE_MAX_SECONDS);
const isRecordCountdownWarning = computed(
  () => isRecording.value && recordSeconds.value >= VOICE_WARNING_SECONDS
);
const draftVoiceAppending = ref(false);
const manualVoiceEditing = ref(false);
let recorder = null;

// AI 语音/文字改账确认弹窗状态
const updateModalVisible = ref(false);
const updateTranscript = ref("");
const updateSummary = ref("");
const updateProposals = ref([]);
const activeUpdateCatIdx = ref(-1);
const editingUpdateAmountIdx = ref(-1);
const savingUpdates = ref(false);

// 删账 5 秒撤销浮动条
const undoBannerVisible = ref(false);
const lastDeletedEntry = ref(null);
let undoTimer = null;

// 一点即记 6 秒结果反馈条（支持改金额 / 撤销）
const quickFeedbackVisible = ref(false);
const lastQuickEntry = ref(null);
const quickSubmittingId = ref(null);
let quickFeedbackTimer = null;

// 月度预算设置弹窗
const budgetModalVisible = ref(false);
const savingBudget = ref(false);
const budgetForm = ref({ monthlyBudget: "", categories: {} });

// 快捷模板 / 每月固定账单弹窗
const templateModalVisible = ref(false);
const templateCreateMode = ref(false);
const editingTemplateId = ref(null);
const templateParentKey = ref("cat_life");
const templates = ref([]);
const quickEntryTemplates = computed(() =>
  (templates.value || []).filter((t) => t && !t.recurring)
);
const selectedTemplateIds = ref([]);
const savingTemplate = ref(false);
const applyingTemplates = ref(false);
const templateForm = ref({
  name: "",
  type: "EXPENSE",
  amount: "",
  categoryKey: "housing",
  categoryName: "居家水电",
  title: "",
  note: "",
  paymentMethod: "微信支付",
  recurring: true,
  dayOfMonth: "1",
});
const templateCategoryTree = computed(() =>
  buildCategoryTree(templateForm.value.type, categoriesForType(templateForm.value.type), groupsForType(templateForm.value.type))
);
const templateActiveGroup = computed(() => {
  const tree = templateCategoryTree.value;
  if (!tree.length) return null;
  return tree.find((g) => g.key === templateParentKey.value) || tree[0];
});
const templateCategoryBreadcrumb = computed(() => {
  const grpName = templateActiveGroup.value?.name || "";
  const catName = templateForm.value.categoryName || "";
  if (grpName && catName && grpName !== catName) return `${grpName} / ${catName}`;
  return catName || grpName || "未选择";
});

// 自定义分类管理弹窗
const customCatModalVisible = ref(false);
const savingCustomCat = ref(false);
const customIconGroups = CUSTOM_CATEGORY_ICON_GROUPS;
const customIconGroupKey = ref("all");
const iconGroupScrollLeft = ref(0);
let actualIconGroupScrollLeft = 0;
const onIconGroupScroll = (e) => {
  actualIconGroupScrollLeft = Number(e?.detail?.scrollLeft || 0);
};
const scrollIconGroupToCenter = (selectorId) => {
  nextTick(() => {
    try {
      const query = uni.createSelectorQuery().in(pageInstance?.proxy);
      query.select(".icon-group-tabs-scroll").boundingClientRect();
      query.select(".icon-group-tabs-scroll").scrollOffset();
      query.select(`#${selectorId}`).boundingClientRect();
      query.exec((res) => {
        const scrollRect = res?.[0];
        const scrollOffset = res?.[1];
        const itemRect = res?.[2];
        if (!scrollRect || !itemRect) return;
        const currentLeft = scrollOffset?.scrollLeft ?? actualIconGroupScrollLeft;
        const itemCenter = currentLeft + (itemRect.left - scrollRect.left) + itemRect.width / 2;
        const targetLeft = Math.max(0, Math.round(itemCenter - scrollRect.width / 2));
        if (targetLeft === iconGroupScrollLeft.value) {
          iconGroupScrollLeft.value = Math.max(0, Math.round(currentLeft));
          nextTick(() => {
            iconGroupScrollLeft.value = targetLeft;
          });
        } else {
          iconGroupScrollLeft.value = targetLeft;
        }
      });
    } catch (_) {}
  });
};
const selectCustomIconGroup = (key) => {
  customIconGroupKey.value = key;
  scrollIconGroupToCenter(key === "all" ? "icon-group-tab-all" : `icon-group-tab-${key}`);
};
const visibleCustomIcons = computed(() => {
  if (customIconGroupKey.value === "all") {
    return customIconGroups.flatMap((g) => g.items);
  }
  const found = customIconGroups.find((g) => g.key === customIconGroupKey.value);
  return found ? found.items : customIconGroups.flatMap((g) => g.items);
});
const customColorOptions = CUSTOM_CATEGORY_COLOR_OPTIONS;
const customCatForm = ref({
  type: "EXPENSE",
  level: "CATEGORY",
  parentKey: "cat_food",
  name: "",
  iconName: "tag",
  color: "#ff6b9d",
  bgColor: "#fff0f6",
});

// 导出 CSV / 月报弹窗
const exportModalVisible = ref(false);

// 已分账反向穿透弹窗
const linkedBillModalVisible = ref(false);
const linkedBillLoading = ref(false);
const linkedBillError = ref("");
const linkedBillEntry = ref(null);
const linkedBillDetail = ref(null);

const linkedBillFees = computed(() => {
  const b = linkedBillDetail.value;
  if (!b) return [];
  if (Array.isArray(b.fees) && b.fees.length) return b.fees;
  const fallback = [];
  if (Number(b.waterBill || 0) > 0) fallback.push({ name: "水费", emoji: "💧", amount: b.waterBill });
  if (Number(b.electricBill || 0) > 0) fallback.push({ name: "电费", emoji: "⚡", amount: b.electricBill });
  if (Number(b.gasBill || 0) > 0) fallback.push({ name: "燃气费", emoji: "🔥", amount: b.gasBill });
  return fallback;
});

// AI 草稿确认弹窗状态（含防记错目标账本）
const draftModalVisible = ref(false);
const draftTranscript = ref("");
const draftSummary = ref("");
const drafts = ref([]);
const activeDraftCatIdx = ref(-1);
const editingDraftAmountIdx = ref(-1);
const editingManualAmount = ref(false);
const editingBudgetKey = ref("");
const savingDrafts = ref(false);
const draftTargetBookId = ref(null);
const draftBookPickerOpen = ref(false);

const draftTargetBook = computed(() =>
  resolveActiveLedgerBook(books.value, draftTargetBookId.value ?? activeBookId.value)
);

// 手动记账 / 编辑弹窗
const manualModalVisible = ref(false);
const editingEntryId = ref(null);
const editingEntryObj = ref(null);
const savingManual = ref(false);
const manualForm = ref(emptyManualForm());
const manualTargetBookId = ref(null);
const manualBookPickerOpen = ref(false);

const manualTargetBook = computed(() =>
  resolveActiveLedgerBook(books.value, manualTargetBookId.value ?? activeBookId.value)
);
const editingReadOnly = computed(() =>
  Boolean(editingEntryId.value && editingEntryObj.value && editingEntryObj.value.canEdit === false)
);

// 多选、去分账与月度一键结算
const selectMode = ref(false);
const selectedIds = ref([]);
const splitModalVisible = ref(false);
const pendingSplitEntries = ref([]);
const calculators = ref([]);

const settlementModalVisible = ref(false);
const settlementTab = ref("aa");
const aaSettlement = ref(null);
const markingSettlement = ref(false);
const settlementOnlyUnlinked = ref(true);
const settlementMonthEntries = ref([]);
const settlementCalcId = ref(null);

const sortedCalculators = computed(() =>
  sortCalculatorsForBook(calculators.value, currentBook.value?.defaultCalculatorId)
);

const isDefaultCalculator = (calcId) =>
  currentBook.value?.defaultCalculatorId != null
  && String(currentBook.value.defaultCalculatorId) === String(calcId);

const createBookCalcLabels = computed(() => [
  "暂不关联（结算时手动选择）",
  ...calculators.value.map((c) => `${c.avatar || "📒"} ${c.name}`),
]);

const createBookCalcIndex = computed(() => {
  if (!newBookForm.value.defaultCalculatorId) return 0;
  const idx = calculators.value.findIndex(
    (c) => String(c.id) === String(newBookForm.value.defaultCalculatorId)
  );
  return idx >= 0 ? idx + 1 : 0;
});

const settlementPreviewUnlinked = computed(() =>
  selectMonthlySettlementEntries(settlementMonthEntries.value, true)
);
const settlementPreviewAll = computed(() =>
  selectMonthlySettlementEntries(settlementMonthEntries.value, false)
);
const activeSettlement = computed(() =>
  settlementOnlyUnlinked.value ? settlementPreviewUnlinked.value : settlementPreviewAll.value
);

const selectableExpenseIds = computed(() =>
  (ledger.value.entries || [])
    .filter((e) => e.type === "EXPENSE")
    .map((e) => e.id)
);

const isAllSelected = computed(
  () =>
    selectableExpenseIds.value.length > 0
    && selectableExpenseIds.value.every((id) => selectedIds.value.includes(id))
);

const selectedTotalAmount = computed(() => {
  const idSet = new Set(selectedIds.value);
  return (ledger.value.entries || [])
    .filter((e) => idSet.has(e.id))
    .reduce((sum, e) => sum + Number(e.amount || 0), 0);
});

const pendingSplitTotal = computed(() =>
  pendingSplitEntries.value.reduce((sum, e) => sum + Number(e.amount || 0), 0)
);

function emptyManualForm(dateStr = todayISO) {
  const first = expenseCategories.value[0] || DEFAULT_EXPENSE_CATEGORIES[0];
  return {
    type: "EXPENSE",
    amount: "",
    categoryKey: first.key,
    categoryName: first.name,
    categoryEmoji: first.emoji,
    title: "",
    note: "",
    entryDate: dateStr,
    paymentMethod: "微信支付",
    sourceType: "MANUAL",
  };
}

const allCategories = computed(() => [...expenseCategories.value, ...incomeCategories.value]);
const allGroups = computed(() => [...expenseGroups.value, ...incomeGroups.value]);

function groupsForType(type) {
  return type === "INCOME" ? incomeGroups.value : expenseGroups.value;
}

const filterGroupOptions = computed(() => {
  if (filterType.value === "INCOME") return incomeGroups.value;
  if (filterType.value === "EXPENSE") return expenseGroups.value;
  return allGroups.value;
});

const activeFilterParentKey = computed(() => {
  if (!filterCategoryKey.value) return "";
  if (allGroups.value.some((g) => g.key === filterCategoryKey.value)) {
    return filterCategoryKey.value;
  }
  const hit = allCategories.value.find((c) => c.key === filterCategoryKey.value);
  return hit?.parentKey || resolveCategoryParentKey(hit?.type || "EXPENSE", filterCategoryKey.value, allCategories.value, allGroups.value);
});

const activeFilterGroupName = computed(() => {
  const hit = allGroups.value.find((g) => g.key === activeFilterParentKey.value);
  return hit?.name || "";
});

const activeFilterGroupChildren = computed(() => {
  if (!activeFilterParentKey.value) return [];
  const grp = allGroups.value.find((g) => g.key === activeFilterParentKey.value);
  if (!grp) return [];
  const tree = buildCategoryTree(grp.type, categoriesForType(grp.type), groupsForType(grp.type));
  return tree.find((node) => node.key === grp.key)?.children || [];
});

const manualCategoryTree = computed(() =>
  buildCategoryTree(manualForm.value.type, categoriesForType(manualForm.value.type), groupsForType(manualForm.value.type))
);

const manualActiveGroup = computed(() => {
  const tree = manualCategoryTree.value;
  return tree.find((g) => g.key === manualParentKey.value) || tree[0] || null;
});

const manualCategoryBreadcrumb = computed(() => {
  const gName = manualActiveGroup.value?.name || "";
  const cName = manualForm.value.categoryName || "";
  if (!gName || !cName || gName === cName) return cName || gName;
  return `${gName} · ${cName}`;
});

const currentTypeCustomCats = computed(() =>
  categoriesForType(customCatForm.value.type).filter((c) => c && c.custom)
);

const currentTypeCustomItems = computed(() => {
  const customGroups = groupsForType(customCatForm.value.type)
    .filter((g) => g && g.custom)
    .map((g) => ({
      id: g.id,
      key: g.key,
      name: g.name,
      iconName: g.iconName,
      color: g.color,
      bgColor: g.bgColor,
      level: "GROUP",
      parentName: "",
    }));
  const customSubs = currentTypeCustomCats.value.map((c) => ({
    ...c,
    level: "CATEGORY",
  }));
  return [...customGroups, ...customSubs];
});

function categoriesForType(type) {
  return type === "INCOME" ? incomeCategories.value : expenseCategories.value;
}

function catVisual(categoryKey) {
  return getCategoryVisual(categoryKey, [...allCategories.value, ...allGroups.value]);
}

function bookVisual(book) {
  return getBookVisual(book?.icon, book?.personal !== false);
}

function paymentIndex(method) {
  const idx = paymentMethods.value.indexOf(method);
  return idx >= 0 ? idx : 0;
}

const isCurrentUser = (accountId) =>
  currentAccount.value?.id != null && String(currentAccount.value.id) === String(accountId);

const openBookMembers = () => {
  if (!currentBook.value?.id) return;
  uni.navigateTo({ url: `/pages/ledgerMembers/index?bookId=${currentBook.value.id}` });
};

const goManageBook = (bookId) => {
  bookModalVisible.value = false;
  uni.navigateTo({ url: `/pages/ledgerMembers/index?bookId=${bookId}` });
};

const openAccountFromModal = () => {
  bookModalVisible.value = false;
  uni.navigateTo({ url: "/pages/account/index" });
};

const loadCalculatorsSilent = async () => {
  try {
    calculators.value = (await api.calculator.getAll()) || [];
  } catch (_) {
    calculators.value = [];
  }
};

const loadCategories = async () => {
  try {
    const res = await api.ledger.categories(activeBookId.value);
    if (res?.expense?.length) expenseCategories.value = res.expense;
    if (res?.income?.length) incomeCategories.value = res.income;
    expenseGroups.value = res?.expenseGroups?.length ? res.expenseGroups : [...DEFAULT_EXPENSE_GROUPS];
    incomeGroups.value = res?.incomeGroups?.length ? res.incomeGroups : [...DEFAULT_INCOME_GROUPS];
    if (res?.paymentMethods?.length) paymentMethods.value = res.paymentMethods;
  } catch (_) {
    // 使用内置标准分类兜底
  }
};

const loadBooks = async () => {
  try {
    const [list, me] = await Promise.all([
      api.ledger.books(),
      currentAccount.value ? Promise.resolve(currentAccount.value) : api.auth.me().catch(() => null),
    ]);
    if (me) currentAccount.value = me;
    books.value = Array.isArray(list) ? list : [];
    const resolved = resolveActiveLedgerBook(books.value);
    if (resolved) {
      activeBookId.value = resolved.id;
      setActiveLedgerBookId(resolved.id);
    }
  } catch (_) {
    // 兼容模式：即使拉取账本列表失败，仍按默认个人账本请求流水
  }
};

const loadMonthData = async () => {
  try {
    const params = { year: year.value, month: month.value };
    if (activeBookId.value != null) params.bookId = activeBookId.value;
    if (selectedDate.value) params.date = selectedDate.value;
    if (filterType.value) params.type = filterType.value;
    if (filterCategoryKey.value) params.categoryKey = filterCategoryKey.value;
    if (searchKeyword.value.trim()) params.keyword = searchKeyword.value.trim();
    if (selectedMemberId.value != null && !isPersonalBook.value) params.memberId = selectedMemberId.value;
    const data = await api.ledger.getMonth(params);
    ledger.value = data || {
      totalExpense: 0,
      totalIncome: 0,
      balance: 0,
      entryCount: 0,
      dailySummaries: [],
      memberStats: [],
      entries: [],
      budget: null,
      pendingRecurringCount: 0,
    };
    loadError.value = "";
    loaded.value = true;
  } catch (err) {
    loadError.value = err?.message || "加载账本失败";
    loaded.value = true;
  }
};

const openBookModal = async (startCreate = false) => {
  createBookMode.value = Boolean(startCreate);
  newBookForm.value = { name: "", icon: "💑", defaultCalculatorId: null };
  bookModalVisible.value = true;
  if (startCreate) {
    await loadCalculatorsSilent();
  }
};

const enterCreateBookMode = async () => {
  newBookForm.value = { name: "", icon: "💑", defaultCalculatorId: null };
  createBookMode.value = true;
  await loadCalculatorsSilent();
};

const closeBookModal = () => {
  bookModalVisible.value = false;
  createBookMode.value = false;
};

const onCreateBookCalcPick = (e) => {
  const idx = Number(e.detail.value || 0);
  newBookForm.value.defaultCalculatorId = idx <= 0 ? null : (calculators.value[idx - 1]?.id || null);
};

const switchBook = async (book) => {
  if (!book) return;
  activeBookId.value = book.id;
  setActiveLedgerBookId(book.id);
  selectedDate.value = "";
  selectedMemberId.value = null;
  filterCategoryKey.value = "";
  searchKeyword.value = "";
  selectMode.value = false;
  selectedIds.value = [];
  bookModalVisible.value = false;
  await Promise.all([loadCategories(), loadMonthData(), loadTemplatesSilent()]);
};

const submitCreateBook = async () => {
  if (creatingBook.value) return;
  const name = newBookForm.value.name.trim();
  if (!name) {
    uni.showToast({ title: "请填写共享账本名称", icon: "none" });
    return;
  }
  creatingBook.value = true;
  try {
    const payload = { name, icon: newBookForm.value.icon || "💑" };
    if (newBookForm.value.defaultCalculatorId) {
      payload.defaultCalculatorId = newBookForm.value.defaultCalculatorId;
    }
    const created = await api.ledger.createBook(payload);
    closeBookModal();
    activeBookId.value = created.id;
    setActiveLedgerBookId(created.id);
    selectedMemberId.value = null;
    selectedDate.value = "";
    await loadBooks();
    await Promise.all([loadMonthData(), loadTemplatesSilent()]);
    uni.showModal({
      title: "共享账本已创建",
      content: `已切换到「${created.name}」，现在去生成微信邀请卡片发给同伴吗？`,
      confirmText: "去邀请",
      cancelText: "稍后",
      success: (res) => {
        if (res.confirm) {
          uni.navigateTo({ url: `/pages/ledgerMembers/index?bookId=${created.id}` });
        }
      },
    });
  } catch (_) {
  } finally {
    creatingBook.value = false;
  }
};

const selectMemberFilter = (accountId) => {
  selectedMemberId.value = String(selectedMemberId.value) === String(accountId) ? null : accountId;
  selectedIds.value = [];
  loadMonthData();
};

const shiftMonth = (delta) => {
  const target = dayjs(`${year.value}-${pad2(month.value)}-01`).add(delta, "month");
  year.value = target.year();
  month.value = target.month() + 1;
  selectedDate.value = "";
  selectedIds.value = [];
  loadMonthData();
};

const jumpToCurrentMonth = () => {
  year.value = dayjs().year();
  month.value = dayjs().month() + 1;
  selectedDate.value = "";
  selectedIds.value = [];
  loadMonthData();
};

const toggleSearchBar = () => {
  searchBarOpen.value = !searchBarOpen.value;
};

const onSearchInput = () => {
  if (searchDebounceTimer) clearTimeout(searchDebounceTimer);
  searchDebounceTimer = setTimeout(() => {
    loadMonthData();
  }, 320);
};

const onCatFilterScroll = (e) => {
  actualCatScrollLeft = Number(e?.detail?.scrollLeft || 0);
};

const scrollCatFilterToCenter = (selectorId) => {
  nextTick(() => {
    try {
      const query = uni.createSelectorQuery().in(pageInstance?.proxy);
      query.select(".cat-filter-scroll").boundingClientRect();
      query.select(".cat-filter-scroll").scrollOffset();
      query.select(`#${selectorId}`).boundingClientRect();
      query.exec((res) => {
        const scrollRect = res?.[0];
        const scrollOffset = res?.[1];
        const itemRect = res?.[2];
        if (!scrollRect || !itemRect) return;
        const currentLeft = scrollOffset?.scrollLeft ?? actualCatScrollLeft;
        const itemCenter = currentLeft + (itemRect.left - scrollRect.left) + itemRect.width / 2;
        const targetLeft = Math.max(0, Math.round(itemCenter - scrollRect.width / 2));
        if (targetLeft === catFilterScrollLeft.value) {
          catFilterScrollLeft.value = Math.max(0, Math.round(currentLeft));
          nextTick(() => {
            catFilterScrollLeft.value = targetLeft;
          });
        } else {
          catFilterScrollLeft.value = targetLeft;
        }
      });
    } catch (_) {}
  });
};

const selectFilterGroup = (groupKey, idx = -1) => {
  if (!groupKey) {
    filterCategoryKey.value = "";
    scrollCatFilterToCenter("cat-filter-all");
    loadMonthData();
    return;
  }
  const nextKey = activeFilterParentKey.value === groupKey && filterCategoryKey.value === groupKey ? "" : groupKey;
  filterCategoryKey.value = nextKey;
  if (!nextKey) {
    scrollCatFilterToCenter("cat-filter-all");
  } else {
    const targetIdx = idx >= 0
      ? idx
      : filterGroupOptions.value.findIndex((g) => g.key === nextKey);
    scrollCatFilterToCenter(targetIdx >= 0 ? `cat-filter-idx-${targetIdx}` : "cat-filter-all");
  }
  loadMonthData();
};

const selectFilterSubCategory = (key) => {
  filterCategoryKey.value = key;
  loadMonthData();
};

const clearSearchFilters = () => {
  searchKeyword.value = "";
  filterCategoryKey.value = "";
  scrollCatFilterToCenter("cat-filter-all");
  loadMonthData();
};

const onMonthPick = (e) => {
  const [y, m] = String(e.detail.value || "").split("-").map(Number);
  if (y && m) {
    year.value = y;
    month.value = m;
    selectedDate.value = "";
    selectedIds.value = [];
    loadMonthData();
  }
};

const setFilterType = (val) => {
  filterType.value = val;
  loadMonthData();
};

const toggleCalendarDate = (dateStr) => {
  selectedDate.value = selectedDate.value === dateStr ? "" : dateStr;
  loadMonthData();
};

const clearSelectedDate = () => {
  selectedDate.value = "";
  loadMonthData();
};

const toggleInputMode = () => {
  inputMode.value = inputMode.value === "voice" ? "text" : "voice";
};

const handleVoiceStart = async () => {
  draftVoiceAppending.value = false;
  manualVoiceEditing.value = false;
  try {
    recordSeconds.value = 0;
    recordRemaining.value = VOICE_MAX_SECONDS;
    await recorder.start();
  } catch (err) {
    isRecording.value = false;
    if (err?.message) {
      uni.showToast({ title: err.message, icon: "none" });
    }
  }
};

const startDraftVoiceAppend = async () => {
  draftVoiceAppending.value = true;
  manualVoiceEditing.value = false;
  try {
    recordSeconds.value = 0;
    recordRemaining.value = VOICE_MAX_SECONDS;
    await recorder.start();
  } catch (err) {
    draftVoiceAppending.value = false;
    isRecording.value = false;
    if (err?.message) {
      uni.showToast({ title: err.message, icon: "none" });
    }
  }
};

const startManualVoiceEdit = async () => {
  if (!editingEntryId.value || editingReadOnly.value) return;
  draftVoiceAppending.value = false;
  manualVoiceEditing.value = true;
  try {
    recordSeconds.value = 0;
    recordRemaining.value = VOICE_MAX_SECONDS;
    await recorder.start();
  } catch (err) {
    manualVoiceEditing.value = false;
    isRecording.value = false;
    if (err?.message) {
      uni.showToast({ title: err.message, icon: "none" });
    }
  }
};

const handleVoiceEnd = () => {
  recorder?.stop();
};

const handleVoiceCancel = () => {
  recorder?.cancel();
  isRecording.value = false;
  draftVoiceAppending.value = false;
  manualVoiceEditing.value = false;
};

const recomputeDraftSummary = () => {
  const total = drafts.value.reduce((s, d) => s + (Number(d.amount) || 0), 0);
  draftSummary.value = `共 ${drafts.value.length} 笔草稿，合计 ¥${formatMoney(total)}`;
};

const appendEmptyDraft = () => {
  const first = expenseCategories.value[0] || DEFAULT_EXPENSE_CATEGORIES[0];
  drafts.value.push({
    type: "EXPENSE",
    amount: "",
    categoryKey: first.key,
    categoryName: first.name,
    categoryEmoji: first.emoji,
    title: "",
    note: "",
    entryDate: todayISO,
    paymentMethod: "微信支付",
    sourceType: "MANUAL",
    rawInput: "",
  });
  recomputeDraftSummary();
};

const presentParseResult = (result, append = false, forManualEdit = false) => {
  // 场景1：AI 识别为「修改已有账单」意图
  if (result?.action === "UPDATE" && Array.isArray(result.updates) && result.updates.length) {
    if (forManualEdit && manualModalVisible.value) {
      const target = result.updates[0];
      const after = target?.after;
      if (after) {
        manualForm.value = {
          ...manualForm.value,
          type: after.type || manualForm.value.type,
          amount: String(Number(after.amount || 0).toFixed(2)),
          categoryKey: after.categoryKey || manualForm.value.categoryKey,
          categoryName: after.categoryName || manualForm.value.categoryName,
          categoryEmoji: after.categoryEmoji || manualForm.value.categoryEmoji,
          title: after.title || manualForm.value.title,
          note: after.note ?? manualForm.value.note,
          entryDate: after.entryDate || manualForm.value.entryDate,
          paymentMethod: after.paymentMethod || manualForm.value.paymentMethod,
        };
        const changedNames = formatUpdateDiffLines(target);
        uni.showToast({
          title: changedNames.length ? `已语音填入修改，请确认保存` : "已识别修改",
          icon: "none",
          duration: 2400,
        });
      }
      return;
    }

    updateTranscript.value = result.transcript || "";
    updateSummary.value = result.summary || `已为你识别 ${result.updates.length} 条修改`;
    updateProposals.value = result.updates.map((u) => ({
      ...u,
      before: { ...u.before },
      after: {
        ...u.after,
        amount: String(Number(u.after?.amount || 0).toFixed(2)),
      },
    }));
    activeUpdateCatIdx.value = -1;
    editingUpdateAmountIdx.value = -1;
    updateModalVisible.value = true;
    return;
  }

  // 场景2：新增记账草稿
  if (!result?.entries?.length) {
    uni.showToast({ title: "未识别到消费或修改指令，请重试", icon: "none" });
    return;
  }
  const normalized = result.entries.map((item) => ({
    ...item,
    amount: String(Number(item.amount || 0).toFixed(2)),
  }));
  if (append && draftModalVisible.value) {
    drafts.value.push(...normalized);
    if (result.transcript) {
      draftTranscript.value = draftTranscript.value
        ? `${draftTranscript.value}；${result.transcript}`
        : result.transcript;
    }
    recomputeDraftSummary();
    uni.showToast({ title: `已补充 ${normalized.length} 笔`, icon: "success" });
    return;
  }
  draftTranscript.value = result.transcript || "";
  draftSummary.value = result.summary || `共识别 ${result.entries.length} 笔`;
  drafts.value = normalized;
  activeDraftCatIdx.value = -1;
  draftTargetBookId.value = activeBookId.value;
  draftBookPickerOpen.value = false;
  draftModalVisible.value = true;
};

const formatUpdateDiffLines = (item) => {
  if (!item?.before || !item?.after) return [];
  const b = item.before;
  const a = item.after;
  const lines = [];
  if (b.entryDate !== a.entryDate) lines.push(`日期：${b.entryDate} → ${a.entryDate}`);
  if (Number(b.amount) !== Number(a.amount)) lines.push(`金额：¥${formatMoney(b.amount)} → ¥${formatMoney(a.amount)}`);
  if (b.categoryKey !== a.categoryKey) lines.push(`分类：${b.categoryName} → ${a.categoryName}`);
  if (b.type !== a.type) lines.push(`类型：${b.type === "INCOME" ? "收入" : "支出"} → ${a.type === "INCOME" ? "收入" : "支出"}`);
  if ((b.title || "") !== (a.title || "")) lines.push(`事项：${b.title} → ${a.title}`);
  if ((b.paymentMethod || "") !== (a.paymentMethod || "")) lines.push(`支付：${b.paymentMethod} → ${a.paymentMethod}`);
  if ((b.note || "") !== (a.note || "")) lines.push(`备注：${b.note || "无"} → ${a.note || "无"}`);
  return lines;
};

const toggleUpdateCatPicker = (idx) => {
  activeUpdateCatIdx.value = activeUpdateCatIdx.value === idx ? -1 : idx;
};

const pickUpdateCategory = (item, cat) => {
  item.after.categoryKey = cat.key;
  item.after.categoryName = cat.name;
  item.after.categoryEmoji = cat.emoji;
  activeUpdateCatIdx.value = -1;
};

const removeUpdateProposal = (idx) => {
  editingUpdateAmountIdx.value = -1;
  updateProposals.value.splice(idx, 1);
  if (!updateProposals.value.length) updateModalVisible.value = false;
};

const closeUpdateModal = () => {
  updateModalVisible.value = false;
  activeUpdateCatIdx.value = -1;
  editingUpdateAmountIdx.value = -1;
};

const confirmApplyUpdates = async () => {
  if (savingUpdates.value || !updateProposals.value.length) return;
  for (const item of updateProposals.value) {
    const amt = Number(item.after.amount);
    if (!Number.isFinite(amt) || amt <= 0) {
      uni.showToast({ title: "修改后的金额必须大于 0", icon: "none" });
      return;
    }
  }
  savingUpdates.value = true;
  try {
    let lastDateStr = "";
    for (const item of updateProposals.value) {
      const a = item.after;
      await api.ledger.update(item.entryId, {
        type: a.type,
        amount: Number(Number(a.amount).toFixed(2)),
        categoryKey: a.categoryKey,
        categoryName: a.categoryName,
        categoryEmoji: a.categoryEmoji,
        title: (a.title || a.categoryName || "").trim(),
        note: (a.note || "").trim(),
        entryDate: a.entryDate || todayISO,
        paymentMethod: a.paymentMethod || "微信支付",
        sourceType: a.sourceType || "VOICE",
        rawInput: a.rawInput || "",
      });
      lastDateStr = a.entryDate || lastDateStr;
    }
    const count = updateProposals.value.length;
    closeUpdateModal();
    if (lastDateStr) {
      const [y, m] = lastDateStr.split("-").map(Number);
      if (y && m) {
        year.value = y;
        month.value = m;
        selectedDate.value = "";
      }
    }
    uni.showToast({ title: `已更新 ${count} 条记录`, icon: "success" });
    await loadMonthData();
  } catch (_) {
  } finally {
    savingUpdates.value = false;
  }
};

const pickDraftTargetBook = (bookId) => {
  draftTargetBookId.value = bookId;
  draftBookPickerOpen.value = false;
};

const pickManualTargetBook = (bookId) => {
  manualTargetBookId.value = bookId;
  manualBookPickerOpen.value = false;
};

const submitTextAiParse = async () => {
  const text = aiTextInput.value.trim();
  if (!text) {
    uni.showToast({ title: "请输入要记账或修改的一句话", icon: "none" });
    return;
  }
  try {
    const result = await api.ai.parseLedger({
      text,
      referenceDate: todayISO,
      sourceType: "TEXT",
      bookId: activeBookId.value,
      year: year.value,
      month: month.value,
    });
    aiTextInput.value = "";
    presentParseResult(result);
  } catch (_) {}
};

const switchDraftType = (draft, nextType) => {
  if (draft.type === nextType) return;
  draft.type = nextType;
  const fallback = categoriesForType(nextType)[0];
  if (fallback) {
    draft.categoryKey = fallback.key;
    draft.categoryName = fallback.name;
    draft.categoryEmoji = fallback.emoji;
  }
};

const toggleDraftCategoryPicker = (idx) => {
  activeDraftCatIdx.value = activeDraftCatIdx.value === idx ? -1 : idx;
};

const pickDraftCategory = (draft, cat) => {
  draft.categoryKey = cat.key;
  draft.categoryName = cat.name;
  draft.categoryEmoji = cat.emoji;
  activeDraftCatIdx.value = -1;
};

const removeDraft = (idx) => {
  editingDraftAmountIdx.value = -1;
  drafts.value.splice(idx, 1);
  if (!drafts.value.length) draftModalVisible.value = false;
  else recomputeDraftSummary();
};

const startEditDraftAmount = (idx) => {
  editingDraftAmountIdx.value = idx;
};

const finishEditDraftAmount = () => {
  if (editingDraftAmountIdx.value !== -1) {
    editingDraftAmountIdx.value = -1;
    recomputeDraftSummary();
  }
};

const closeDraftModal = () => {
  draftModalVisible.value = false;
  activeDraftCatIdx.value = -1;
  editingDraftAmountIdx.value = -1;
  draftBookPickerOpen.value = false;
};

const confirmSaveDrafts = async () => {
  if (savingDrafts.value || !drafts.value.length) return;
  const payload = [];
  for (const item of drafts.value) {
    const amount = Number(item.amount);
    if (!Number.isFinite(amount) || amount <= 0) {
      uni.showToast({ title: "请填写大于 0 的金额", icon: "none" });
      return;
    }
    payload.push({
      type: item.type,
      amount: Number(amount.toFixed(2)),
      categoryKey: item.categoryKey,
      categoryName: item.categoryName,
      categoryEmoji: item.categoryEmoji,
      title: (item.title || item.categoryName || "").trim(),
      note: (item.note || "").trim(),
      entryDate: item.entryDate || todayISO,
      paymentMethod: item.paymentMethod || "微信支付",
      sourceType: item.sourceType || "TEXT",
      rawInput: item.rawInput || draftTranscript.value,
    });
  }
  const targetId = draftTargetBookId.value ?? activeBookId.value;
  savingDrafts.value = true;
  try {
    await api.ledger.createBatch(payload, targetId);
    draftModalVisible.value = false;
    draftBookPickerOpen.value = false;
    // 如果临时切换了目标账本，同步切过去便于立刻看到入账记录
    if (targetId != null && String(targetId) !== String(activeBookId.value)) {
      activeBookId.value = targetId;
      setActiveLedgerBookId(targetId);
      selectedMemberId.value = null;
    }
    const firstDate = String(payload[0].entryDate || "").split("-").map(Number);
    if (firstDate.length === 3 && firstDate[0] && firstDate[1]) {
      year.value = firstDate[0];
      month.value = firstDate[1];
      selectedDate.value = "";
    }
    uni.showToast({ title: `已记入 ${payload.length} 笔`, icon: "success" });
    await loadMonthData();
  } catch (_) {
  } finally {
    savingDrafts.value = false;
  }
};

// 手动记账与编辑
const openManualModal = (entry = null, options = {}) => {
  manualBookPickerOpen.value = false;
  if (entry) {
    editingEntryId.value = entry.id;
    editingEntryObj.value = entry;
    manualForm.value = {
      type: entry.type || "EXPENSE",
      amount: String(Number(entry.amount || 0).toFixed(2)),
      categoryKey: entry.categoryKey,
      categoryName: entry.categoryName,
      categoryEmoji: entry.categoryEmoji || "📝",
      title: entry.title || "",
      note: entry.note || "",
      entryDate: entry.entryDate || todayISO,
      paymentMethod: entry.paymentMethod || "微信支付",
      sourceType: entry.sourceType || "MANUAL",
    };
  } else {
    editingEntryId.value = null;
    editingEntryObj.value = null;
    manualTargetBookId.value = activeBookId.value;
    const defaultDate = selectedDate.value || (
      year.value === dayjs().year() && month.value === dayjs().month() + 1
        ? todayISO
        : formatDateISO(year.value, month.value, 1)
    );
    manualForm.value = emptyManualForm(defaultDate);
  }
  manualParentKey.value = resolveCategoryParentKey(
    manualForm.value.type,
    manualForm.value.categoryKey,
    categoriesForType(manualForm.value.type),
    groupsForType(manualForm.value.type),
  );
  editingManualAmount.value = Boolean(options?.focusAmount);
  manualModalVisible.value = true;
};

const closeManualModal = () => {
  manualModalVisible.value = false;
  editingEntryId.value = null;
  editingEntryObj.value = null;
  editingManualAmount.value = false;
  manualBookPickerOpen.value = false;
};

const switchManualType = (nextType) => {
  if (manualForm.value.type === nextType) return;
  manualForm.value.type = nextType;
  const first = categoriesForType(nextType)[0];
  if (first) {
    selectManualCategory(first);
    manualParentKey.value = resolveCategoryParentKey(
      nextType,
      first.key,
      categoriesForType(nextType),
      groupsForType(nextType),
    );
  }
};

const selectManualGroup = (group) => {
  if (!group) return;
  manualParentKey.value = group.key;
  const children = group.children || [];
  if (children.length) {
    if (!children.some((c) => c.key === manualForm.value.categoryKey)) {
      selectManualCategory(children[0]);
    }
  } else {
    selectManualCategory({
      key: group.key,
      name: group.name,
      emoji: group.emoji || "🏷️",
      parentKey: group.key,
    });
  }
};

const selectManualCategory = (cat) => {
  manualForm.value.categoryKey = cat.key;
  manualForm.value.categoryName = cat.name;
  manualForm.value.categoryEmoji = cat.emoji;
  if (cat.parentKey) {
    manualParentKey.value = cat.parentKey;
  }
};

const saveManualEntry = async () => {
  if (savingManual.value || editingReadOnly.value) return;
  const amount = Number(manualForm.value.amount);
  if (!Number.isFinite(amount) || amount <= 0) {
    uni.showToast({ title: "请输入大于 0 的金额", icon: "none" });
    return;
  }
  const payload = {
    type: manualForm.value.type,
    amount: Number(amount.toFixed(2)),
    categoryKey: manualForm.value.categoryKey,
    categoryName: manualForm.value.categoryName,
    categoryEmoji: manualForm.value.categoryEmoji,
    title: (manualForm.value.title || manualForm.value.categoryName || "").trim(),
    note: (manualForm.value.note || "").trim(),
    entryDate: manualForm.value.entryDate || todayISO,
    paymentMethod: manualForm.value.paymentMethod || "微信支付",
    sourceType: manualForm.value.sourceType || "MANUAL",
  };
  const targetId = manualTargetBookId.value ?? activeBookId.value;
  savingManual.value = true;
  try {
    if (editingEntryId.value) {
      await api.ledger.update(editingEntryId.value, payload);
      uni.showToast({ title: "已更新", icon: "success" });
    } else {
      await api.ledger.createBatch([payload], targetId);
      if (targetId != null && String(targetId) !== String(activeBookId.value)) {
        activeBookId.value = targetId;
        setActiveLedgerBookId(targetId);
        selectedMemberId.value = null;
      }
      uni.showToast({ title: "记账成功", icon: "success" });
    }
    closeManualModal();
    await loadMonthData();
  } catch (_) {
  } finally {
    savingManual.value = false;
  }
};

// 左滑删除选项（与分账账单列表保持一致）
const swipeOptions = ref([
  {
    text: "删除",
    style: {
      backgroundColor: "#ff6b9d",
      color: "#fff",
      fontSize: "28rpx",
      padding: "0 30rpx",
    },
  },
]);

const canSwipeDelete = (entry) => !selectMode.value && entry && entry.canEdit !== false;

const showUndoBannerFor = (entry) => {
  if (undoTimer) clearTimeout(undoTimer);
  lastDeletedEntry.value = { ...entry, bookId: entry.bookId ?? activeBookId.value };
  undoBannerVisible.value = true;
  undoTimer = setTimeout(() => {
    undoBannerVisible.value = false;
    lastDeletedEntry.value = null;
  }, 5500);
};

const undoLastDelete = async () => {
  const snapshot = lastDeletedEntry.value;
  if (!snapshot) return;
  if (undoTimer) clearTimeout(undoTimer);
  undoBannerVisible.value = false;
  lastDeletedEntry.value = null;
  try {
    await api.ledger.createBatch([{
      type: snapshot.type || "EXPENSE",
      amount: Number(snapshot.amount),
      categoryKey: snapshot.categoryKey,
      categoryName: snapshot.categoryName,
      categoryEmoji: snapshot.categoryEmoji,
      title: snapshot.title || snapshot.categoryName,
      note: snapshot.note || "",
      entryDate: snapshot.entryDate || todayISO,
      paymentMethod: snapshot.paymentMethod || "微信支付",
      sourceType: snapshot.sourceType || "MANUAL",
      rawInput: snapshot.rawInput || "",
    }], snapshot.bookId);
    uni.showToast({ title: "已撤销删除", icon: "success" });
    await loadMonthData();
  } catch (_) {}
};

const handleSwipeClick = (e, entry) => {
  if (e?.index !== 0 || !entry?.id || entry.canEdit === false) return;
  const label = entry.title || entry.categoryName || "这条记录";
  uni.showModal({
    title: "确认删除",
    content: `确定要删除「${label}（¥${formatMoney(entry.amount)}）」吗？`,
    confirmColor: "#ff6b9d",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.delete(entry.id);
        showUndoBannerFor(entry);
        await loadMonthData();
      } catch (_) {}
    },
  });
};

const deleteEditingEntry = () => {
  if (!editingEntryId.value || editingReadOnly.value) return;
  const snapshot = editingEntryObj.value ? { ...editingEntryObj.value } : null;
  uni.showModal({
    title: "删除记录",
    content: "确定删除这条记账记录吗？删除后 5 秒内可撤销。",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.delete(editingEntryId.value);
        closeManualModal();
        if (snapshot) showUndoBannerFor(snapshot);
        await loadMonthData();
      } catch (_) {}
    },
  });
};

const splitFromEditModal = () => {
  const target = editingEntryObj.value;
  closeManualModal();
  if (target) openSplitPicker([target]);
};

// 多选与去分账
const toggleSelectMode = () => {
  selectMode.value = !selectMode.value;
  selectedIds.value = [];
};

const toggleSelectAll = () => {
  if (!selectableExpenseIds.value.length) return;
  if (isAllSelected.value) {
    selectedIds.value = [];
  } else {
    selectedIds.value = [...selectableExpenseIds.value];
  }
};

const isSelected = (id) => selectedIds.value.includes(id);

const onEntryTap = (entry) => {
  if (!selectMode.value) {
    openManualModal(entry);
    return;
  }
  if (entry.type !== "EXPENSE") {
    uni.showToast({ title: "仅支出记录支持分账", icon: "none" });
    return;
  }
  const idx = selectedIds.value.indexOf(entry.id);
  if (idx >= 0) selectedIds.value.splice(idx, 1);
  else selectedIds.value.push(entry.id);
};

const splitSelectedEntries = () => {
  const idSet = new Set(selectedIds.value);
  const picked = (ledger.value.entries || []).filter((e) => idSet.has(e.id));
  if (!picked.length) return;
  openSplitPicker(picked);
};

const openSplitPicker = async (entries) => {
  pendingSplitEntries.value = entries;
  await loadCalculatorsSilent();
  splitModalVisible.value = true;
};

const splitPreviewText = (calc) => {
  if (!pendingSplitEntries.value.length || !calc) return "";
  const prefill = buildSplitPrefill(pendingSplitEntries.value, calc);
  const byFee = new Map();
  (prefill.allocations || []).forEach((item) => {
    if (!item?.feeKey) return;
    const prev = byFee.get(item.feeKey) || { name: item.feeName, amount: 0 };
    prev.amount = Number((prev.amount + Number(item.amount || 0)).toFixed(2));
    byFee.set(item.feeKey, prev);
  });
  const parts = Array.from(byFee.values())
    .filter((x) => x.amount > 0)
    .map((x) => `${x.name} ¥${formatMoney(x.amount)}`);
  return parts.length ? `自动填入：${parts.join(" · ")}` : "";
};

const goSplitWithCalculator = (calc) => {
  const prefill = buildSplitPrefill(pendingSplitEntries.value, calc);
  savePendingSplitTransfer(prefill);
  splitModalVisible.value = false;
  selectMode.value = false;
  selectedIds.value = [];
  uni.navigateTo({ url: `/pages/calculator/index?id=${calc.id}&fromLedger=1` });
};

const createCalculatorWithAi = () => {
  splitModalVisible.value = false;
  uni.navigateTo({ url: "/pages/calculator/edit?ai=1" });
};

// 共享账本月度结算（极简 AA 清算 + 按计算器分账）
const openMonthlySettlement = async () => {
  if (!currentBook.value) return;
  try {
    const needFullMonth = Boolean(
      selectedDate.value || filterType.value || filterCategoryKey.value
      || searchKeyword.value.trim() || selectedMemberId.value != null
    );
    const [monthData, settlementData] = await Promise.all([
      needFullMonth
        ? api.ledger.getMonth({ bookId: currentBook.value.id, year: year.value, month: month.value })
        : Promise.resolve(ledger.value),
      api.ledger.settlement({ bookId: currentBook.value.id, year: year.value, month: month.value }).catch(() => null),
      loadCalculatorsSilent(),
    ]);
    settlementMonthEntries.value = monthData?.entries || [];
    aaSettlement.value = settlementData;
    const preview = selectMonthlySettlementEntries(settlementMonthEntries.value, true);
    if (preview.totalExpenseCount === 0) {
      uni.showToast({ title: "本月暂无可结算的支出记录", icon: "none" });
      return;
    }
    settlementOnlyUnlinked.value = preview.unlinkedCount > 0;
    const defaultId = currentBook.value.defaultCalculatorId;
    const matchedDefault = defaultId != null
      ? calculators.value.find((c) => String(c.id) === String(defaultId))
      : null;
    settlementCalcId.value = matchedDefault?.id || sortedCalculators.value[0]?.id || null;
    settlementTab.value = "aa";
    settlementModalVisible.value = true;
  } catch (_) {}
};

const enterSelectModeFromSettlement = () => {
  settlementModalVisible.value = false;
  selectMode.value = true;
  selectedIds.value = [];
};

const toggleMarkAaSettled = async () => {
  if (!aaSettlement.value || !currentBook.value || markingSettlement.value) return;
  markingSettlement.value = true;
  try {
    const nextSettled = !aaSettlement.value.settled;
    aaSettlement.value = await api.ledger.markSettlement({
      bookId: currentBook.value.id,
      year: year.value,
      month: month.value,
      settled: nextSettled,
    });
    uni.showToast({ title: nextSettled ? "已标记本月结清" : "已恢复为待结清", icon: "success" });
  } catch (_) {
  } finally {
    markingSettlement.value = false;
  }
};

const exportAaPoster = async () => {
  if (!aaSettlement.value) return;
  uni.showLoading({ title: "正在生成对账长图…" });
  try {
    await generateAaSettlementPoster({
      canvasId: "ledgerPosterCanvas",
      instance: pageInstance?.proxy,
      settlement: aaSettlement.value,
    });
  } catch (_) {
    uni.showToast({ title: "生成长图失败，请重试", icon: "none" });
  } finally {
    uni.hideLoading();
  }
};

// 月度预算设置
const openBudgetModal = () => {
  const b = ledger.value?.budget;
  const cats = {};
  (b?.categoryProgress || []).forEach((item) => {
    if (item?.categoryKey && Number(item.budget) > 0) {
      cats[item.categoryKey] = String(Number(item.budget));
    }
  });
  budgetForm.value = {
    monthlyBudget: b?.monthlyBudget && Number(b.monthlyBudget) > 0 ? String(Number(b.monthlyBudget)) : "",
    categories: cats,
  };
  budgetModalVisible.value = true;
};

const clearBudgetForm = () => {
  budgetForm.value = { monthlyBudget: "", categories: {} };
};

const saveBudgetSettings = async () => {
  if (savingBudget.value) return;
  const monthly = Number(budgetForm.value.monthlyBudget || 0);
  if (budgetForm.value.monthlyBudget !== "" && (!Number.isFinite(monthly) || monthly < 0)) {
    uni.showToast({ title: "请输入有效的预算金额", icon: "none" });
    return;
  }
  const categoryBudgets = [];
  Object.entries(budgetForm.value.categories || {}).forEach(([categoryKey, rawVal]) => {
    const num = Number(rawVal || 0);
    if (Number.isFinite(num) && num > 0) {
      categoryBudgets.push({ categoryKey, amount: Number(num.toFixed(2)) });
    }
  });
  savingBudget.value = true;
  try {
    await api.ledger.saveBudgets({
      bookId: activeBookId.value,
      monthlyBudget: monthly > 0 ? Number(monthly.toFixed(2)) : 0,
      categoryBudgets,
    });
    budgetModalVisible.value = false;
    uni.showToast({ title: "预算已保存", icon: "success" });
    await loadMonthData();
  } catch (_) {
  } finally {
    savingBudget.value = false;
  }
};

// 快捷模板 & 固定周期账单
const loadTemplatesSilent = async () => {
  try {
    const res = await api.ledger.templates({
      bookId: activeBookId.value,
      year: year.value,
      month: month.value,
    });
    templates.value = res?.templates || [];
  } catch (_) {}
};

const hideQuickFeedback = () => {
  quickFeedbackVisible.value = false;
  lastQuickEntry.value = null;
  if (quickFeedbackTimer) {
    clearTimeout(quickFeedbackTimer);
    quickFeedbackTimer = null;
  }
};

const showQuickFeedback = (entry) => {
  if (!entry) return;
  undoBannerVisible.value = false;
  lastDeletedEntry.value = null;
  lastQuickEntry.value = entry;
  quickFeedbackVisible.value = true;
  if (quickFeedbackTimer) clearTimeout(quickFeedbackTimer);
  quickFeedbackTimer = setTimeout(() => {
    quickFeedbackVisible.value = false;
    lastQuickEntry.value = null;
  }, 6000);
};

const quickRecordFromTemplate = async (tpl) => {
  if (!tpl?.id || quickSubmittingId.value !== null) return;
  quickSubmittingId.value = tpl.id;
  const entryDate = selectedDate.value || (
    isCurrentMonth.value ? todayISO : formatDateISO(year.value, month.value, 1)
  );
  const payload = {
    type: tpl.type || "EXPENSE",
    amount: Number(Number(tpl.amount || 0).toFixed(2)),
    categoryKey: tpl.categoryKey,
    categoryName: tpl.categoryName,
    title: (tpl.title || tpl.name || tpl.categoryName || "").trim(),
    note: (tpl.note || "").trim(),
    entryDate,
    paymentMethod: tpl.paymentMethod || "微信支付",
    sourceType: "MANUAL",
  };
  try {
    const created = await api.ledger.createBatch([payload], activeBookId.value);
    try { uni.vibrateShort({ type: "light" }); } catch (_) {}
    await loadMonthData();
    const first = Array.isArray(created) ? created[0] : null;
    if (first?.id) {
      showQuickFeedback(first);
    } else {
      uni.showToast({ title: `已记「${payload.title}」`, icon: "success" });
    }
  } catch (_) {
  } finally {
    quickSubmittingId.value = null;
  }
};

const editLastQuickEntry = () => {
  const entry = lastQuickEntry.value;
  if (!entry?.id) return;
  hideQuickFeedback();
  openManualModal(entry, { focusAmount: true });
};

const undoLastQuickEntry = async () => {
  const entry = lastQuickEntry.value;
  if (!entry?.id) return;
  hideQuickFeedback();
  try {
    await api.ledger.delete(entry.id);
    uni.showToast({ title: "已撤销该笔记录", icon: "success" });
    await loadMonthData();
  } catch (_) {}
};

const openCreateQuickTemplate = () => {
  openCreateTemplateForm(false);
  templateModalVisible.value = true;
};

const openTemplateModal = async (preselectPending = false) => {
  templateCreateMode.value = false;
  editingTemplateId.value = null;
  try {
    const res = await api.ledger.templates({
      bookId: activeBookId.value,
      year: year.value,
      month: month.value,
    });
    templates.value = res?.templates || [];
    selectedTemplateIds.value = preselectPending
      ? templates.value.filter((t) => t.recurring && !t.appliedThisMonth).map((t) => t.id)
      : [];
    templateModalVisible.value = true;
  } catch (_) {}
};

const syncTemplateParentByCategory = (type, categoryKey) => {
  const resolved = resolveCategoryParentKey(type, categoryKey, categoriesForType(type), groupsForType(type));
  const groups = groupsForType(type);
  templateParentKey.value = groups.some((g) => g.key === resolved)
    ? resolved
    : (groups[0]?.key || (type === "INCOME" ? "cat_work_income" : "cat_food"));
};

const openCreateTemplateForm = (defaultRecurring = false) => {
  editingTemplateId.value = null;
  const isRecurring = defaultRecurring === true;
  const preferredKey = isRecurring ? "housing" : "transport";
  const preferred = expenseCategories.value.find((c) => c.key === preferredKey)
    || expenseCategories.value[0]
    || DEFAULT_EXPENSE_CATEGORIES[0];
  templateForm.value = {
    name: "",
    type: "EXPENSE",
    amount: "",
    categoryKey: preferred.key,
    categoryName: preferred.name,
    title: "",
    note: "",
    paymentMethod: "微信支付",
    recurring: isRecurring,
    dayOfMonth: "1",
  };
  syncTemplateParentByCategory("EXPENSE", preferred.key);
  templateCreateMode.value = true;
};

const openEditTemplateForm = (tpl) => {
  if (!tpl?.id) return;
  const type = tpl.type === "INCOME" ? "INCOME" : "EXPENSE";
  const pool = categoriesForType(type);
  const matchedCat = pool.find((c) => c.key === tpl.categoryKey) || pool[0];
  const categoryKey = tpl.categoryKey || matchedCat?.key || (type === "INCOME" ? "salary" : "housing");
  const categoryName = tpl.categoryName || matchedCat?.name || (type === "INCOME" ? "工资" : "居家水电");
  editingTemplateId.value = tpl.id;
  templateForm.value = {
    name: tpl.name || "",
    type,
    amount: tpl.amount != null ? String(Number(tpl.amount)) : "",
    categoryKey,
    categoryName,
    title: tpl.title || tpl.name || "",
    note: tpl.note || "",
    paymentMethod: tpl.paymentMethod || "微信支付",
    recurring: Boolean(tpl.recurring),
    dayOfMonth: tpl.dayOfMonth ? String(tpl.dayOfMonth) : "1",
  };
  syncTemplateParentByCategory(type, categoryKey);
  templateCreateMode.value = true;
};

const cancelTemplateForm = () => {
  templateCreateMode.value = false;
  editingTemplateId.value = null;
};

const switchTemplateType = (nextType) => {
  if (templateForm.value.type === nextType) return;
  templateForm.value.type = nextType;
  const tree = buildCategoryTree(nextType, categoriesForType(nextType), groupsForType(nextType));
  const firstGroup = tree[0];
  if (firstGroup) {
    templateParentKey.value = firstGroup.key;
    const firstSub = firstGroup.children?.[0];
    if (firstSub) {
      templateForm.value.categoryKey = firstSub.key;
      templateForm.value.categoryName = firstSub.name;
    }
  }
};

const selectTemplateGroup = (group) => {
  if (!group) return;
  templateParentKey.value = group.key;
  const children = group.children || [];
  if (children.length) {
    if (!children.some((c) => c.key === templateForm.value.categoryKey)) {
      pickTemplateCategory(children[0]);
    }
  } else {
    pickTemplateCategory({
      key: group.key,
      name: group.name,
      parentKey: group.key,
    });
  }
};

const pickTemplateCategory = (cat) => {
  templateForm.value.categoryKey = cat.key;
  templateForm.value.categoryName = cat.name;
  if (cat.parentKey) {
    templateParentKey.value = cat.parentKey;
  }
};

const toggleSelectTemplate = (id) => {
  const idx = selectedTemplateIds.value.indexOf(id);
  if (idx >= 0) selectedTemplateIds.value.splice(idx, 1);
  else selectedTemplateIds.value.push(id);
};

const submitCreateTemplate = async () => {
  if (savingTemplate.value) return;
  const name = templateForm.value.name.trim();
  const amount = Number(templateForm.value.amount);
  if (!name) {
    uni.showToast({ title: "请填写模板名称", icon: "none" });
    return;
  }
  if (!Number.isFinite(amount) || amount <= 0) {
    uni.showToast({ title: "请输入大于 0 的金额", icon: "none" });
    return;
  }
  savingTemplate.value = true;
  const isEditing = Boolean(editingTemplateId.value);
  const payload = {
    bookId: activeBookId.value,
    name,
    type: templateForm.value.type,
    amount: Number(amount.toFixed(2)),
    categoryKey: templateForm.value.categoryKey,
    categoryName: templateForm.value.categoryName,
    title: name,
    note: (templateForm.value.note || "").trim(),
    paymentMethod: templateForm.value.paymentMethod,
    recurring: templateForm.value.recurring,
    dayOfMonth: templateForm.value.recurring ? Math.max(1, Math.min(31, Number(templateForm.value.dayOfMonth) || 1)) : null,
  };
  try {
    if (isEditing) {
      await api.ledger.updateTemplate(editingTemplateId.value, payload);
      uni.showToast({ title: "模板已更新", icon: "success" });
    } else {
      await api.ledger.createTemplate(payload);
      uni.showToast({ title: "模板已保存", icon: "success" });
    }
    editingTemplateId.value = null;
    await openTemplateModal(false);
    await loadMonthData();
  } catch (_) {
  } finally {
    savingTemplate.value = false;
  }
};

const removeTemplate = (tpl) => {
  uni.showModal({
    title: "删除模板",
    content: `确定删除模板「${tpl.name}」吗？`,
    confirmColor: "#ff6b9d",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.deleteTemplate(tpl.id);
        await openTemplateModal(false);
        await loadMonthData();
      } catch (_) {}
    },
  });
};

const applySelectedTemplates = async () => {
  if (applyingTemplates.value || !selectedTemplateIds.value.length) return;
  applyingTemplates.value = true;
  try {
    const entryDate = isCurrentMonth.value ? todayISO : formatDateISO(year.value, month.value, 1);
    const created = await api.ledger.applyTemplates({
      bookId: activeBookId.value,
      templateIds: selectedTemplateIds.value,
      entryDate,
    });
    templateModalVisible.value = false;
    uni.showToast({ title: `已入账 ${created?.length || selectedTemplateIds.value.length} 笔`, icon: "success" });
    await loadMonthData();
  } catch (_) {
  } finally {
    applyingTemplates.value = false;
  }
};

// 自定义分类管理（支持一级大类与二级分类）
const openCustomCategoryModal = (presetParentKey = "", presetLevel = "CATEGORY") => {
  const defaultType = manualModalVisible.value ? manualForm.value.type : "EXPENSE";
  const defaultGroups = groupsForType(defaultType);
  const validPreset = typeof presetParentKey === "string" && defaultGroups.some((g) => g.key === presetParentKey)
    ? presetParentKey
    : (defaultGroups[0]?.key || "cat_food");
  customCatForm.value = {
    type: defaultType,
    level: presetLevel === "GROUP" ? "GROUP" : "CATEGORY",
    parentKey: validPreset,
    name: "",
    iconName: "tag",
    color: "#ff6b9d",
    bgColor: "#fff0f6",
  };
  customIconGroupKey.value = "all";
  iconGroupScrollLeft.value = 0;
  actualIconGroupScrollLeft = 0;
  customCatModalVisible.value = true;
};

const switchCustomCatType = (nextType) => {
  if (customCatForm.value.type === nextType) return;
  customCatForm.value.type = nextType;
  customCatForm.value.parentKey = groupsForType(nextType)[0]?.key || (nextType === "INCOME" ? "cat_work_income" : "cat_food");
};

const pickCustomColor = (item) => {
  customCatForm.value.color = item.color;
  customCatForm.value.bgColor = item.bg;
};

const submitCreateCustomCategory = async () => {
  if (savingCustomCat.value) return;
  const name = customCatForm.value.name.trim();
  const isGroup = customCatForm.value.level === "GROUP";
  if (!name) {
    uni.showToast({ title: isGroup ? "请输入一级大类名称" : "请输入二级分类名称", icon: "none" });
    return;
  }
  savingCustomCat.value = true;
  try {
    const created = await api.ledger.createCustomCategory({
      bookId: activeBookId.value,
      type: customCatForm.value.type,
      level: customCatForm.value.level,
      parentKey: isGroup ? undefined : customCatForm.value.parentKey,
      name,
      iconName: customCatForm.value.iconName,
      color: customCatForm.value.color,
      bgColor: customCatForm.value.bgColor,
    });
    customCatForm.value.name = "";
    await loadCategories();
    if (isGroup && created?.key) {
      customCatForm.value.parentKey = created.key;
    }
    if (manualModalVisible.value && manualForm.value.type === customCatForm.value.type && created?.key) {
      if (isGroup) {
        manualParentKey.value = created.key;
        selectManualCategory({
          key: created.key,
          name: created.name || name,
          emoji: created.emoji || "🏷️",
          parentKey: created.key,
        });
      } else {
        selectManualCategory(created);
      }
    }
    uni.showToast({ title: `已添加${isGroup ? "大类" : ""}「${name}」`, icon: "success" });
  } catch (_) {
  } finally {
    savingCustomCat.value = false;
  }
};

const removeCustomCategory = (cat) => {
  const isGroup = cat?.level === "GROUP";
  uni.showModal({
    title: isGroup ? "删除自定义一级大类" : "删除自定义分类",
    content: isGroup
      ? `确定删除一级大类「${cat.name}」吗？其下自定义子类将自动归入「其他」，历史账单不受影响。`
      : `确定删除「${cat.name}」吗？（已记入的旧账单仍会保留）`,
    confirmColor: "#ff6b9d",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.deleteCustomCategory(cat.id);
        await loadCategories();
        uni.showToast({ title: "已删除", icon: "success" });
      } catch (_) {}
    },
  });
};

// 导出 Excel (.xlsx) & 月度账单分享长图
const openExportModal = () => {
  exportModalVisible.value = true;
};

const handleExportExcel = async (scope) => {
  try {
    const params = { bookId: activeBookId.value, year: year.value };
    if (scope === "month") params.month = month.value;
    const res = await api.ledger.exportExcel(params);
    if (!res?.count) {
      uni.showToast({ title: "所选周期暂无记账记录", icon: "none" });
      return;
    }
    exportModalVisible.value = false;
    await exportExcelFile(res.filename, res.base64Content);
  } catch (_) {}
};

const handleGenerateMonthPoster = async () => {
  exportModalVisible.value = false;
  uni.showLoading({ title: "正在生成月报长图…" });
  try {
    const stats = await api.ledger.statistics({
      bookId: activeBookId.value,
      year: year.value,
      month: month.value,
    });
    await generateMonthlyReportPoster({
      canvasId: "ledgerPosterCanvas",
      instance: pageInstance?.proxy,
      stats,
      periodLabel: `${year.value}年${month.value}月`,
    });
  } catch (_) {
    uni.showToast({ title: "生成长图失败，请重试", icon: "none" });
  } finally {
    uni.hideLoading();
  }
};

// 已分账反向穿透查看详情
const openLinkedBillDetail = async (entry) => {
  if (!entry?.linkedBillId) return;
  linkedBillEntry.value = entry;
  linkedBillDetail.value = null;
  linkedBillError.value = "";
  linkedBillLoading.value = true;
  linkedBillModalVisible.value = true;
  try {
    linkedBillDetail.value = await api.bill.getById(entry.linkedBillId);
  } catch (err) {
    linkedBillError.value = err?.message || "关联的分账账单可能已被删除或无权查看";
  } finally {
    linkedBillLoading.value = false;
  }
};

const goToLinkedBillList = () => {
  const calcId = linkedBillEntry.value?.linkedCalculatorId;
  linkedBillModalVisible.value = false;
  if (calcId) {
    uni.navigateTo({ url: `/pages/billList/index?id=${calcId}` });
  }
};

const confirmMonthlySettlement = () => {
  const targetCalc = calculators.value.find((c) => String(c.id) === String(settlementCalcId.value));
  if (!targetCalc || !activeSettlement.value.entries.length) return;
  const prefill = buildSplitPrefill(activeSettlement.value.entries, targetCalc);
  savePendingSplitTransfer(prefill);
  settlementModalVisible.value = false;
  uni.navigateTo({ url: `/pages/calculator/index?id=${targetCalc.id}&fromLedger=1` });
};

const createCalculatorWithAiFromSettle = () => {
  settlementModalVisible.value = false;
  uni.navigateTo({ url: "/pages/calculator/edit?ai=1" });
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
  recorder = createVoiceRecorder({
    onStart: () => {
      isRecording.value = true;
      recordSeconds.value = 0;
      recordRemaining.value = VOICE_MAX_SECONDS;
    },
    onTick: (sec, remaining) => {
      recordSeconds.value = sec;
      recordRemaining.value = remaining ?? Math.max(0, VOICE_MAX_SECONDS - sec);
    },
    onStop: async (tempFilePath) => {
      const appending = draftVoiceAppending.value;
      const forManualEdit = manualVoiceEditing.value;
      draftVoiceAppending.value = false;
      manualVoiceEditing.value = false;
      isRecording.value = false;
      try {
        const opts = { year: year.value, month: month.value };
        if (forManualEdit && editingEntryId.value) {
          opts.targetEntryId = editingEntryId.value;
        }
        const result = await api.ai.voiceParseLedger(tempFilePath, todayISO, activeBookId.value, opts);
        presentParseResult(result, appending, forManualEdit);
      } catch (_) {}
    },
    onError: (err) => {
      isRecording.value = false;
      draftVoiceAppending.value = false;
      manualVoiceEditing.value = false;
      uni.showToast({ title: err?.message || "录音失败", icon: "none" });
    },
  });
});

onShow(async () => {
  const prevBookId = activeBookId.value;
  await loadBooks();
  if (String(prevBookId) !== String(activeBookId.value)) {
    selectedMemberId.value = null;
    selectedDate.value = "";
    filterCategoryKey.value = "";
  }
  await Promise.all([loadCategories(), loadMonthData(), loadTemplatesSilent()]);
});

onShareAppMessage(() => ({
  title: "记账簿 · 一起轻松记账与分账",
  path: "/pages/ledger/index",
}));

onUnmounted(() => {
  recorder?.destroy();
  if (undoTimer) clearTimeout(undoTimer);
  if (quickFeedbackTimer) clearTimeout(quickFeedbackTimer);
  if (searchDebounceTimer) clearTimeout(searchDebounceTimer);
});
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  padding: 0 24rpx 180rpx;
  background: linear-gradient(135deg, #a8edea 0%, #fed6e3 50%, #ffecd2 100%);
}
.status-bar { width: 100%; }
.nav-header {
  display: flex;
  align-items: center;
  padding: 6rpx 0 10rpx;
}
.nav-title {
  font-size: 38rpx;
  font-weight: 800;
  color: #3c5873;
  letter-spacing: 1rpx;
}
.top-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6rpx 0 18rpx;
  gap: 12rpx;
  width: 100%;
  box-sizing: border-box;
}
.month-nav { display: flex; align-items: center; gap: 8rpx; flex-shrink: 0; }
.month-arrow {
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
  flex-shrink: 0;
}
.month-title {
  width: 214rpx;
  box-sizing: border-box;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6rpx;
  padding: 10rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.78);
  white-space: nowrap;
}
.month-text {
  font-size: 28rpx;
  font-weight: 700;
  color: #3c5873;
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}
.month-caret { font-size: 24rpx; color: #5a7c9a; line-height: 1; flex-shrink: 0; }
.pill-caret { font-size: 24rpx; color: #7a93aa; margin-left: 6rpx; line-height: 1; }
.picker-caret { font-size: 28rpx; color: #7a93aa; line-height: 1; }
.top-actions {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
}
.pill-btn {
  padding: 12rpx 18rpx;
  border-radius: 999rpx;
  font-size: 24rpx;
  font-weight: 600;
  color: #5a7c9a;
  background: rgba(255, 255, 255, 0.78);
  white-space: nowrap;
  flex-shrink: 0;
}
.pill-btn.active {
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
  color: #fff;
}

.summary-card {
  background: rgba(255, 255, 255, 0.82);
  border-radius: 28rpx;
  padding: 28rpx 30rpx 22rpx;
  box-shadow: 0 10rpx 32rpx rgba(90, 124, 154, 0.1);
  border: 1rpx solid rgba(255, 255, 255, 0.9);
  margin-bottom: 22rpx;
}
.summary-main { display: flex; justify-content: space-between; align-items: flex-end; gap: 20rpx; }
.summary-label { display: block; font-size: 24rpx; color: #7a93aa; margin-bottom: 8rpx; }
.summary-expense { font-size: 50rpx; font-weight: 800; color: #334e68; letter-spacing: -1rpx; }
.summary-right { display: flex; flex-direction: column; gap: 10rpx; align-items: flex-end; }
.summary-mini { display: flex; align-items: baseline; gap: 10rpx; }
.mini-label { font-size: 22rpx; color: #7a93aa; }
.mini-value { font-size: 26rpx; font-weight: 700; color: #4b6884; }
.mini-value.income { color: #1f9d6b; }
.summary-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 20rpx;
  padding-top: 16rpx;
  border-top: 1rpx solid rgba(90, 124, 154, 0.12);
}
.summary-meta { font-size: 22rpx; color: #7a93aa; }
.summary-link { font-size: 24rpx; color: #ff6b9d; font-weight: 600; }

.toolbar-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20rpx;
  gap: 16rpx;
}
.view-tabs {
  display: flex;
  background: rgba(255, 255, 255, 0.55);
  border-radius: 999rpx;
  padding: 6rpx;
}
.view-tab {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  padding: 12rpx 22rpx;
  border-radius: 999rpx;
  font-size: 24rpx;
  line-height: 1;
  font-weight: 600;
  color: #5a7c9a;
}
.view-tab.active {
  background: #fff;
  color: #ff6b9d;
  box-shadow: 0 4rpx 12rpx rgba(90, 124, 154, 0.12);
}
.type-filters { display: flex; gap: 10rpx; }
.filter-chip {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  font-size: 24rpx;
  color: #5a7c9a;
  background: rgba(255, 255, 255, 0.5);
}
.filter-chip.active {
  background: #5a7c9a;
  color: #fff;
  font-weight: 600;
}

.calendar-card {
  background: rgba(255, 255, 255, 0.85);
  border-radius: 26rpx;
  padding: 20rpx 16rpx;
  margin-bottom: 24rpx;
  box-shadow: 0 8rpx 24rpx rgba(90, 124, 154, 0.08);
}
.calendar-weekdays {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  margin-bottom: 10rpx;
}
.weekday-cell { text-align: center; font-size: 22rpx; color: #7a93aa; font-weight: 600; }
.calendar-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 8rpx;
}
.cal-cell {
  min-height: 92rpx;
  border-radius: 16rpx;
  padding: 8rpx 4rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: flex-start;
  background: rgba(248, 250, 252, 0.7);
}
.cal-cell.empty { background: transparent; }
.cal-cell.today { border: 2rpx solid #ff9a9e; }
.cal-cell.has-data { background: rgba(255, 241, 246, 0.78); }
.cal-cell.selected {
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
}
.cal-cell.selected .cal-day,
.cal-cell.selected .cal-expense,
.cal-cell.selected .cal-income { color: #fff; }
.cal-day { font-size: 24rpx; font-weight: 700; color: #3c5873; line-height: 1.2; }
.cal-expense { font-size: 18rpx; color: #e05279; margin-top: 4rpx; line-height: 1.1; }
.cal-income { font-size: 18rpx; color: #1f9d6b; margin-top: 2rpx; line-height: 1.1; }
.selected-date-bar {
  margin-top: 16rpx;
  padding-top: 14rpx;
  border-top: 1rpx solid #eef2f6;
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.selected-date-banner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16rpx;
  background: rgba(255, 255, 255, 0.88);
  border-left: 8rpx solid #ff6b9d;
  border-radius: 18rpx;
  padding: 16rpx 20rpx;
  margin-bottom: 18rpx;
  box-shadow: 0 6rpx 18rpx rgba(90, 124, 154, 0.08);
}
.selected-date-left {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
}
.selected-date-text { font-size: 24rpx; color: #3c5873; font-weight: 700; }
.clear-date-pill {
  flex-shrink: 0;
  padding: 8rpx 20rpx;
  border-radius: 999rpx;
  background: #fff0f6;
  border: 1rpx solid rgba(255, 107, 157, 0.28);
  color: #d64580;
  font-size: 23rpx;
  font-weight: 700;
}

.select-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  background: rgba(255, 255, 255, 0.86);
  border-left: 8rpx solid #ff6b9d;
  border-radius: 16rpx;
  padding: 16rpx 20rpx;
  margin-bottom: 18rpx;
}
.select-banner-text { flex: 1; min-width: 0; font-size: 24rpx; color: #5a7c9a; }
.select-banner-all {
  flex-shrink: 0;
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: #fff0f6;
  color: #d64580;
  font-size: 23rpx;
  font-weight: 700;
}

.state-card {
  background: rgba(255, 255, 255, 0.78);
  border-radius: 26rpx;
  padding: 64rpx 36rpx;
  text-align: center;
  color: #5a7c9a;
}
.error-card { color: #d9486a; font-weight: 600; }
.empty-emoji { display: block; font-size: 72rpx; margin-bottom: 16rpx; }
.empty-title { display: block; font-size: 32rpx; font-weight: 700; color: #3c5873; margin-bottom: 12rpx; }
.empty-desc { display: block; font-size: 26rpx; color: #7a93aa; line-height: 1.5; }

.entry-groups { display: flex; flex-direction: column; gap: 22rpx; }
.day-group {
  background: rgba(255, 255, 255, 0.84);
  border-radius: 26rpx;
  padding: 20rpx 22rpx;
  box-shadow: 0 8rpx 24rpx rgba(90, 124, 154, 0.08);
}
.day-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-bottom: 14rpx;
  margin-bottom: 10rpx;
  border-bottom: 1rpx solid #eef3f7;
}
.day-title { font-size: 26rpx; font-weight: 700; color: #4b6884; }
.day-subtotals { display: flex; gap: 14rpx; font-size: 22rpx; }
.day-exp { color: #d9486a; font-weight: 600; }
.day-inc { color: #1f9d6b; font-weight: 600; }

.day-list { display: flex; flex-direction: column; }
.entry-swipe-wrap {
  margin-bottom: 14rpx;
  border-radius: 18rpx;
  overflow: hidden;
}
.entry-swipe-wrap:last-child {
  margin-bottom: 0;
}
.entry-row {
  display: flex;
  align-items: flex-start;
  gap: 16rpx;
  padding: 12rpx 8rpx;
  border-radius: 18rpx;
  background: #ffffff;
}
.entry-row.checked { background: rgba(255, 107, 157, 0.08); }
.check-box {
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
  border: 2rpx solid #c4d3e0;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  color: #fff;
  margin-top: 14rpx;
  flex-shrink: 0;
}
.check-box.on { background: #ff6b9d; border-color: #ff6b9d; }
.entry-emoji {
  width: 72rpx;
  height: 72rpx;
  border-radius: 20rpx;
  background: linear-gradient(135deg, #f3f8fc 0%, #fff1f5 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 38rpx;
  flex-shrink: 0;
}
.entry-main { flex: 1; min-width: 0; }
.entry-top-line { display: flex; justify-content: space-between; align-items: baseline; gap: 12rpx; }
.entry-title {
  font-size: 30rpx;
  font-weight: 600;
  color: #334e68;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.entry-amount { font-size: 32rpx; font-weight: 800; flex-shrink: 0; }
.entry-amount.expense { color: #334e68; }
.entry-amount.income { color: #1f9d6b; }
.entry-meta-line {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 8rpx;
  gap: 8rpx;
}
.entry-tags { display: flex; flex-wrap: wrap; gap: 8rpx; align-items: center; }
.tag-cat, .tag-pay, .tag-ai, .tag-split {
  font-size: 20rpx;
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
}
.tag-cat { background: #edf4fa; color: #5a7c9a; }
.tag-pay { background: #f5f7fa; color: #7a93aa; }
.tag-ai { background: #fff0f6; color: #d64580; }
.tag-split { background: #e8faf2; color: #168659; font-weight: 600; }
.quick-split-btn {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 600;
  color: #ff6b9d;
  background: rgba(255, 107, 157, 0.12);
  flex-shrink: 0;
}
.entry-note {
  display: block;
  margin-top: 8rpx;
  font-size: 22rpx;
  color: #829ab1;
}

.bottom-dock {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 40;
  display: flex;
  align-items: center;
  gap: 14rpx;
  padding: 16rpx 20rpx;
  background: rgba(255, 255, 255, 0.94);
  backdrop-filter: blur(12px);
  border-top: 1rpx solid rgba(90, 124, 154, 0.12);
  box-shadow: 0 -8rpx 28rpx rgba(90, 124, 154, 0.1);
}
.select-dock { justify-content: space-between; }
.select-dock-left { display: flex; align-items: center; gap: 20rpx; min-width: 0; }
.select-all-trigger {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  padding: 10rpx 8rpx;
  flex-shrink: 0;
}
.select-all-trigger.disabled { opacity: 0.45; }
.select-all-box { margin-right: 0; }
.select-all-label { font-size: 26rpx; font-weight: 700; color: #334e68; }
.select-summary { display: flex; flex-direction: column; min-width: 0; }
.select-count { font-size: 22rpx; color: #7a93aa; }
.select-total { font-size: 32rpx; font-weight: 800; color: #334e68; }
.dock-primary-btn {
  margin: 0;
  padding: 0 38rpx;
  height: 82rpx;
  line-height: 82rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
  color: #fff;
  font-size: 28rpx;
  font-weight: 700;
  border: none;
}
.dock-primary-btn::after { border: none; }

.dock-toggle {
  width: 78rpx;
  height: 78rpx;
  border-radius: 50%;
  background: #f1f6fa;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.dock-toggle-icon { font-size: 36rpx; }
.voice-hold-btn {
  flex: 1;
  height: 84rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8rpx 22rpx rgba(255, 126, 179, 0.32);
}
.voice-hold-btn.recording {
  background: linear-gradient(135deg, #e04877 0%, #ff6b9d 100%);
  transform: scale(0.98);
}
.voice-hold-text { color: #fff; font-size: 28rpx; font-weight: 700; }

.text-input-wrap {
  flex: 1;
  display: flex;
  align-items: center;
  background: #f3f7fb;
  border-radius: 999rpx;
  padding: 6rpx 8rpx 6rpx 24rpx;
  height: 84rpx;
}
.ai-text-input { flex: 1; font-size: 26rpx; color: #334e68; }
.text-send-btn {
  padding: 0 24rpx;
  height: 68rpx;
  line-height: 68rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
  color: #fff;
  font-size: 24rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.manual-btn {
  width: 86rpx;
  height: 78rpx;
  border-radius: 22rpx;
  background: #edf5fb;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.manual-plus { font-size: 30rpx; font-weight: 800; color: #5a7c9a; line-height: 1; }
.manual-label { font-size: 20rpx; color: #5a7c9a; margin-top: 2rpx; }

.recording-overlay {
  position: fixed;
  inset: 0;
  z-index: 300;
  background: rgba(24, 39, 58, 0.55);
  display: flex;
  align-items: center;
  justify-content: center;
}
.recording-box {
  width: 540rpx;
  background: #fff;
  border-radius: 32rpx;
  padding: 44rpx 36rpx 36rpx;
  text-align: center;
}
.recording-mic { display: block; font-size: 84rpx; margin-bottom: 12rpx; }
.recording-title { display: block; font-size: 34rpx; font-weight: 800; color: #ff5c8d; }
.recording-hint { display: block; margin-top: 14rpx; font-size: 24rpx; color: #7a93aa; line-height: 1.5; }
.recording-actions { display: flex; gap: 20rpx; margin-top: 32rpx; }
.rec-cancel, .rec-done {
  flex: 1;
  height: 76rpx;
  line-height: 76rpx;
  border-radius: 999rpx;
  font-size: 28rpx;
  font-weight: 700;
}
.rec-cancel { background: #f1f5f9; color: #5a7c9a; }
.rec-done { background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%); color: #fff; }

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
  background: rgba(15, 23, 42, 0.48);
}
.modal-sheet {
  position: relative;
  z-index: 1;
  width: 100%;
  max-height: 82vh;
  background: #fff;
  border-radius: 34rpx 34rpx 0 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.modal-sheet.tall-sheet {
  height: 82vh;
}
.sheet-header {
  flex-shrink: 0;
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  padding: 26rpx 32rpx 18rpx;
  border-bottom: 1rpx solid #eef2f6;
}
.sheet-title { display: block; font-size: 34rpx; font-weight: 800; color: #334e68; }
.sheet-sub { display: block; margin-top: 6rpx; font-size: 24rpx; color: #7a93aa; }
.sheet-close { font-size: 34rpx; color: #829ab1; padding: 8rpx 12rpx; }
.transcript-box {
  flex-shrink: 0;
  margin: 14rpx 28rpx 0;
  padding: 14rpx 18rpx;
  border-radius: 18rpx;
  background: #f5f9fc;
  font-size: 24rpx;
  line-height: 1.45;
  color: #4b6884;
  max-height: 120rpx;
  overflow-y: auto;
}
.transcript-label { font-weight: 700; color: #5a7c9a; }
.sheet-body-wrap {
  flex: 1;
  min-height: 0;
  position: relative;
  width: 100%;
}
.sheet-body-scroll {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  left: 0;
  width: 100%;
  height: 100%;
  box-sizing: border-box;
}
.sheet-body { flex: 1; width: 100%; max-height: 52vh; box-sizing: border-box; }
.sheet-body-inner { padding: 20rpx 28rpx 28rpx; width: 100%; box-sizing: border-box; }

.draft-card {
  background: #f8fafc;
  border-radius: 22rpx;
  padding: 20rpx;
  margin-bottom: 20rpx;
  border: 1rpx solid #e6eef5;
}
.draft-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16rpx; }
.draft-type-switch { display: flex; gap: 10rpx; }
.mini-seg {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  background: #e9f0f6;
  color: #5a7c9a;
}
.mini-seg.active { background: #ff6b9d; color: #fff; font-weight: 700; }
.mini-seg.income.active { background: #1f9d6b; }
.draft-remove { font-size: 24rpx; color: #e05279; }
.draft-row { display: flex; justify-content: space-between; align-items: center; gap: 14rpx; margin-bottom: 14rpx; }
.draft-cat-pill {
  padding: 12rpx 20rpx;
  border-radius: 16rpx;
  background: #fff;
  border: 1rpx solid #dce7f0;
  font-size: 26rpx;
  color: #334e68;
  font-weight: 600;
}
.draft-amount-box {
  display: flex;
  align-items: center;
  background: #fff;
  border: 1rpx solid #dce7f0;
  border-radius: 16rpx;
  padding: 8rpx 16rpx;
  width: 220rpx;
  min-height: 60rpx;
  box-sizing: border-box;
}
.draft-amount-box.editing {
  border-color: #ff6b9d;
  box-shadow: 0 0 0 2rpx rgba(255, 107, 157, 0.14);
}
.currency { font-size: 28rpx; font-weight: 700; color: #ff6b9d; margin-right: 6rpx; }
.draft-amount-input { flex: 1; font-size: 32rpx; font-weight: 800; color: #334e68; text-align: right; }
.draft-amount-display {
  flex: 1;
  font-size: 32rpx;
  font-weight: 800;
  color: #334e68;
  text-align: right;
  line-height: 44rpx;
}
.draft-amount-display.empty { color: #b0c0cf; font-weight: 600; }
.inline-cat-grid { display: flex; flex-wrap: wrap; gap: 10rpx; margin-bottom: 14rpx; }
.cat-chip {
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: #fff;
  border: 1rpx solid #e2ebf2;
  font-size: 22rpx;
  color: #4b6884;
}
.cat-chip.active { background: #fff0f6; border-color: #ff6b9d; color: #ff5c8d; font-weight: 600; }
.draft-fields { display: flex; flex-direction: column; gap: 12rpx; }
.draft-input, .draft-note-input {
  background: #fff;
  border: 1rpx solid #e2ebf2;
  border-radius: 14rpx;
  padding: 0 18rpx;
  height: 72rpx;
  font-size: 26rpx;
  color: #334e68;
}
.draft-sub-row { display: flex; gap: 12rpx; }
.draft-pill {
  padding: 10rpx 18rpx;
  background: #fff;
  border: 1rpx solid #e2ebf2;
  border-radius: 14rpx;
  font-size: 22rpx;
  color: #5a7c9a;
}

.manual-type-tabs {
  display: flex;
  background: #f1f5f9;
  border-radius: 999rpx;
  padding: 6rpx;
  margin-bottom: 20rpx;
}
.manual-type-tab {
  flex: 1;
  text-align: center;
  padding: 14rpx 0;
  border-radius: 999rpx;
  font-size: 28rpx;
  font-weight: 600;
  color: #5a7c9a;
}
.manual-type-tab.active { background: #ff6b9d; color: #fff; }
.manual-type-tab.income.active { background: #1f9d6b; color: #fff; }
.manual-amount-card {
  display: flex;
  align-items: center;
  background: #f8fafc;
  border: 2rpx solid #e6eef5;
  border-radius: 20rpx;
  padding: 18rpx 24rpx;
  margin-bottom: 22rpx;
}
.manual-currency { font-size: 40rpx; font-weight: 800; color: #ff6b9d; margin-right: 12rpx; }
.manual-amount-input { flex: 1; font-size: 44rpx; font-weight: 800; color: #334e68; }
.manual-amount-display {
  flex: 1;
  font-size: 44rpx;
  font-weight: 800;
  color: #334e68;
  line-height: 60rpx;
  min-height: 60rpx;
}
.manual-amount-display.empty { color: #b0c0cf; font-weight: 600; }
.section-label { display: block; font-size: 26rpx; font-weight: 700; color: #4b6884; margin-bottom: 14rpx; }
.cat-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12rpx;
  margin-bottom: 24rpx;
}
.cat-tile {
  padding: 16rpx 8rpx;
  border-radius: 18rpx;
  background: #f6f9fc;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6rpx;
  border: 2rpx solid transparent;
}
.cat-tile.active { background: #fff0f6; border-color: #ff6b9d; }
.cat-tile-emoji { font-size: 36rpx; }
.cat-tile-name { font-size: 22rpx; color: #4b6884; }
.form-row { margin-bottom: 18rpx; }
.form-row-label { display: block; font-size: 24rpx; color: #64748b; margin-bottom: 8rpx; font-weight: 600; }
.form-row-input, .form-row-picker {
  width: 100%;
  height: 78rpx;
  line-height: 78rpx;
  padding: 0 20rpx;
  background: #f8fafc;
  border: 1rpx solid #e2ebf2;
  border-radius: 16rpx;
  font-size: 28rpx;
  color: #334e68;
}
.form-row-picker {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.pay-chips { display: flex; flex-wrap: wrap; gap: 10rpx; }
.pay-chip {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: #f1f5f9;
  font-size: 24rpx;
  color: #5a7c9a;
}
.pay-chip.active { background: #5a7c9a; color: #fff; font-weight: 600; }

.sheet-footer {
  flex-shrink: 0;
  display: flex;
  gap: 16rpx;
  padding: 16rpx 28rpx 24rpx;
  background: #fff;
  border-top: 1rpx solid #eef2f6;
}
.sheet-btn {
  flex: 1;
  height: 84rpx;
  line-height: 84rpx;
  border-radius: 999rpx;
  font-size: 28rpx;
  font-weight: 700;
  border: none;
}
.sheet-btn::after { border: none; }
.sheet-btn.primary { background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%); color: #fff; }
.sheet-btn.secondary { background: #edf3f8; color: #5a7c9a; }
.sheet-btn.secondary.compact-cancel { flex: 0 0 190rpx; }
.sheet-btn.danger { flex: 0 0 150rpx; background: #fff0f3; color: #d9486a; }

.empty-calc-tip {
  padding: 28rpx 20rpx;
  text-align: center;
  font-size: 26rpx;
  color: #7a93aa;
}
.calc-option {
  display: flex;
  align-items: center;
  gap: 18rpx;
  padding: 22rpx;
  border-radius: 20rpx;
  background: #f8fafc;
  border: 1rpx solid #e6eef5;
  margin-bottom: 16rpx;
}
.calc-option.ai-create {
  background: linear-gradient(135deg, #fff2f7 0%, #f1f9ff 100%);
  border: 2rpx dashed #ff9ab8;
}
.calc-avatar { font-size: 46rpx; }
.calc-info { flex: 1; min-width: 0; }
.calc-name { display: block; font-size: 30rpx; font-weight: 700; color: #334e68; }
.calc-desc { display: block; margin-top: 6rpx; font-size: 22rpx; color: #7a93aa; }
.calc-go { font-size: 26rpx; font-weight: 700; color: #ff6b9d; }
.empty-icon-ring {
  width: 112rpx;
  height: 112rpx;
  margin: 0 auto 20rpx;
  border-radius: 50%;
  background: linear-gradient(135deg, #fff0f6 0%, #eef7ff 100%);
  display: flex;
  align-items: center;
  justify-content: center;
}
.tag-ai {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  line-height: 1;
  background: #fff0f6;
  color: #d64580;
}
.voice-hold-btn {
  flex: 1;
  height: 84rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  line-height: 1;
  box-shadow: 0 8rpx 22rpx rgba(255, 126, 179, 0.32);
}
.recording-mic-circle {
  width: 120rpx;
  height: 120rpx;
  margin: 0 auto 18rpx;
  border-radius: 50%;
  background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 12rpx 28rpx rgba(255, 107, 157, 0.35);
}
.sheet-title-row { display: flex; align-items: center; gap: 10rpx; }
.cat-icon-badge {
  width: 68rpx;
  height: 68rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}
.calc-icon-circle {
  width: 72rpx;
  height: 72rpx;
  border-radius: 20rpx;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.draft-cat-pill {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 12rpx 20rpx;
  border-radius: 16rpx;
  background: #fff;
  border: 1rpx solid #dce7f0;
  font-size: 26rpx;
  line-height: 1;
  color: #334e68;
  font-weight: 600;
}
.cat-chip {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 10rpx 16rpx;
  border-radius: 999rpx;
  background: #fff;
  border: 1rpx solid #e2ebf2;
  font-size: 22rpx;
  line-height: 1;
  color: #4b6884;
}
.draft-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 10rpx 18rpx;
  background: #fff;
  border: 1rpx solid #e2ebf2;
  border-radius: 14rpx;
  font-size: 22rpx;
  line-height: 1;
  color: #5a7c9a;
}
.ai-disclaimer-footer {
  padding: 28rpx 16rpx 12rpx;
  text-align: center;
}
.ai-disclaimer-inline {
  flex-shrink: 0;
  padding: 10rpx 28rpx 6rpx;
  text-align: center;
  background: #fff;
}
.ai-disclaimer-text {
  font-size: 22rpx;
  color: #7a93aa;
  line-height: 1.5;
}

/* 多账本切换与共同记账样式 */
.book-switcher {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  max-width: 100%;
  padding: 8rpx 20rpx 8rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.72);
  box-shadow: 0 4rpx 14rpx rgba(90, 124, 154, 0.08);
}
.book-switch-icon { font-size: 34rpx; line-height: 1; flex-shrink: 0; }
.book-switcher .nav-title {
  font-size: 32rpx;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.book-shared-pill {
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: #e6f5f2;
  color: #2f7d76;
  font-size: 20rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.book-switch-caret { font-size: 26rpx; color: #5a7c9a; flex-shrink: 0; }

.top-actions {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
}
.settle-pill {
  background: linear-gradient(135deg, #fff0f6 0%, #e9f7f4 100%);
  color: #d64580;
  border: 1rpx solid rgba(255, 107, 157, 0.35);
}

.summary-meta-wrap {
  display: flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
}
.avatar-stack { display: flex; align-items: center; }
.mini-avatar {
  width: 38rpx;
  height: 38rpx;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  line-height: 1;
  box-sizing: border-box;
  border-radius: 50%;
  background: #e4f3f0;
  color: #3a7577;
  font-size: 20rpx;
  font-weight: 700;
  border: 2rpx solid #fff;
  margin-left: -8rpx;
  flex-shrink: 0;
}
.mini-avatar:first-child { margin-left: 0; }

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
  background: rgba(255, 255, 255, 0.72);
  color: #4b6884;
  font-size: 23rpx;
  border: 1rpx solid rgba(255, 255, 255, 0.9);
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

.tag-recorder {
  font-size: 20rpx;
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: #e8f5f3;
  color: #367275;
  font-weight: 600;
}

.target-book-bar {
  flex-shrink: 0;
  margin: 14rpx 28rpx 0;
  padding: 14rpx 20rpx;
  border-radius: 18rpx;
  background: #f2f7fb;
  border: 1rpx solid #dde9f3;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12rpx;
}
.target-book-bar.shared {
  background: #eef8f6;
  border-color: #bfe4dd;
}
.target-book-main {
  display: flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
  flex: 1;
}
.target-book-label { font-size: 23rpx; color: #64748b; flex-shrink: 0; }
.target-book-name {
  font-size: 25rpx;
  font-weight: 700;
  color: #334e68;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.target-book-tag {
  font-size: 19rpx;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: rgba(78, 133, 135, 0.14);
  color: #3a7577;
  font-weight: 700;
  flex-shrink: 0;
}
.target-book-switch {
  font-size: 23rpx;
  color: #ff6b9d;
  font-weight: 700;
  flex-shrink: 0;
}
.target-book-options {
  flex-shrink: 0;
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
  padding: 12rpx 28rpx 0;
}
.target-book-chip {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: #f4f7fa;
  border: 1rpx solid #dce7f0;
  font-size: 23rpx;
  color: #4b6884;
}
.target-book-chip.active {
  background: #fff0f6;
  border-color: #ff6b9d;
  color: #d64580;
  font-weight: 700;
}

.readonly-banner {
  flex-shrink: 0;
  margin: 14rpx 28rpx 0;
  padding: 14rpx 18rpx;
  border-radius: 16rpx;
  background: #f4f8fb;
  color: #5a7c9a;
  font-size: 23rpx;
  line-height: 1.45;
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.is-readonly { opacity: 0.85; }

.book-option {
  display: flex;
  align-items: center;
  gap: 18rpx;
  padding: 22rpx;
  border-radius: 22rpx;
  background: #f8fafc;
  border: 2rpx solid #e6eef5;
  margin-bottom: 16rpx;
}
.book-option.active {
  background: #fff4f8;
  border-color: #ff85ae;
}
.book-option.create-trigger {
  background: linear-gradient(135deg, #fff2f7 0%, #f1f9ff 100%);
  border: 2rpx dashed #ff9ab8;
}
.book-opt-icon {
  width: 76rpx;
  height: 76rpx;
  line-height: 76rpx;
  text-align: center;
  border-radius: 20rpx;
  background: #fff;
  font-size: 42rpx;
  flex-shrink: 0;
}
.book-opt-info { flex: 1; min-width: 0; }
.book-opt-top { display: flex; align-items: center; gap: 10rpx; }
.book-opt-name { font-size: 29rpx; font-weight: 700; color: #334e68; }
.book-cur-badge {
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: #ff6b9d;
  color: #fff;
  font-size: 19rpx;
  font-weight: 700;
}
.default-calc-badge {
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: #e6f5f2;
  color: #2f7d76;
  font-size: 19rpx;
  font-weight: 700;
}
.book-opt-desc {
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  color: #7a93aa;
}
.book-manage-link {
  padding: 10rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(78, 133, 135, 0.1);
  color: #3f7678;
  font-size: 23rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.account-entry-row {
  margin-top: 12rpx;
  padding: 22rpx 20rpx;
  border-radius: 18rpx;
  background: #f5f9fc;
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.account-entry-text { font-size: 26rpx; color: #4b6884; font-weight: 600; }
.account-entry-arrow { font-size: 24rpx; color: #7a93aa; }

.book-icon-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 14rpx;
  margin-bottom: 22rpx;
}
.book-icon-chip {
  width: 78rpx;
  height: 78rpx;
  line-height: 78rpx;
  text-align: center;
  border-radius: 20rpx;
  background: #f5f8fb;
  border: 2rpx solid transparent;
  font-size: 38rpx;
}
.book-icon-chip.active {
  background: #fff0f6;
  border-color: #ff6b9d;
}

.settle-scope-tabs {
  display: flex;
  gap: 14rpx;
  margin-bottom: 22rpx;
}
.settle-scope-tab {
  flex: 1;
  padding: 18rpx 16rpx;
  border-radius: 20rpx;
  background: #f5f8fb;
  border: 2rpx solid #e4edf5;
}
.settle-scope-tab.active {
  background: #fff2f7;
  border-color: #ff6b9d;
}
.scope-title { display: block; font-size: 26rpx; font-weight: 700; color: #334e68; }
.scope-sub { display: block; margin-top: 6rpx; font-size: 22rpx; color: #7a93aa; }
.calc-option.is-picked {
  background: #fff2f7;
  border-color: #ff6b9d;
}

/* 账本线性图标徽标 & 回本月 */
.book-switch-badge {
  width: 44rpx;
  height: 44rpx;
  border-radius: 14rpx;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.book-opt-badge {
  width: 68rpx;
  height: 68rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.book-icon-chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.history-month-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14rpx;
  padding: 10rpx 18rpx;
  border-radius: 18rpx;
  background: rgba(255, 255, 255, 0.74);
  border: 1rpx solid rgba(255, 255, 255, 0.9);
}
.history-month-hint {
  font-size: 22rpx;
  color: #5a7c9a;
  font-weight: 600;
}
.today-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: #fff0f6;
  border: 1rpx solid rgba(255, 107, 157, 0.3);
  color: #d64580;
  font-size: 22rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.summary-links {
  display: flex;
  align-items: center;
  gap: 14rpx;
  flex-shrink: 0;
}
.budget-set-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: #ebf7f5;
  border: 1rpx solid rgba(58, 117, 119, 0.28);
  color: #3a7577;
  font-size: 22rpx;
  font-weight: 700;
  line-height: 1.2;
}
.budget-set-pill:active {
  opacity: 0.78;
}

/* 月度预算进度条 */
.budget-strip {
  margin-top: 18rpx;
  padding: 14rpx 16rpx;
  border-radius: 18rpx;
  background: #f8fbfd;
  border: 1rpx solid #e8f0f6;
}
.budget-strip-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
  margin-bottom: 10rpx;
}
.budget-label-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.budget-label-text {
  font-size: 23rpx;
  font-weight: 700;
  color: #334e68;
}
.budget-pct-badge {
  font-size: 20rpx;
  font-weight: 700;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: #fff0f6;
  color: #d64580;
}
.budget-pct-badge.warning {
  background: #fef3c7;
  color: #b45309;
}
.budget-pct-badge.exceeded {
  background: #fee2e2;
  color: #dc2626;
}
.budget-remain-text {
  font-size: 22rpx;
  color: #5a7c9a;
  font-weight: 600;
}
.budget-remain-text.warning { color: #b45309; }
.budget-remain-text.exceeded { color: #dc2626; }
.budget-track {
  height: 10rpx;
  border-radius: 999rpx;
  background: #ebeff5;
  overflow: hidden;
}
.budget-fill {
  height: 100%;
  border-radius: 999rpx;
  transition: width 0.25s ease;
}

/* 固定账单提醒条 */
.recurring-banner {
  margin-bottom: 16rpx;
  padding: 16rpx 22rpx;
  border-radius: 20rpx;
  background: rgba(255, 240, 246, 0.92);
  border: 1rpx solid rgba(255, 107, 157, 0.24);
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.recurring-banner-left {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.recurring-banner-text {
  font-size: 24rpx;
  font-weight: 700;
  color: #a9285f;
}
.recurring-banner-action {
  font-size: 23rpx;
  font-weight: 700;
  color: #ff6b9d;
}

/* 快捷工具行 + 搜索/分类筛选 */
.quick-tools-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-bottom: 16rpx;
}
.quick-tool-pill {
  flex: 1;
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6rpx;
  padding: 12rpx 8rpx;
  border-radius: 18rpx;
  background: rgba(255, 255, 255, 0.78);
  color: #4b6884;
  font-size: 22rpx;
  font-weight: 600;
  border: 1rpx solid rgba(255, 255, 255, 0.9);
}
.quick-tool-pill.active {
  background: #fff0f6;
  color: #d64580;
  border-color: rgba(255, 107, 157, 0.35);
}
.tool-dot {
  position: absolute;
  top: 8rpx;
  right: 10rpx;
  width: 12rpx;
  height: 12rpx;
  border-radius: 50%;
  background: #ff4d6d;
}
.search-filter-card {
  margin-bottom: 18rpx;
  padding: 16rpx;
  border-radius: 22rpx;
  background: rgba(255, 255, 255, 0.88);
  box-shadow: 0 6rpx 18rpx rgba(90, 124, 154, 0.08);
}
.search-input-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  padding: 10rpx 16rpx;
  border-radius: 16rpx;
  background: #f4f7fb;
  margin-bottom: 12rpx;
}
.search-input {
  flex: 1;
  font-size: 25rpx;
  color: #2c3e50;
}
.search-clear {
  font-size: 23rpx;
  color: #ff6b9d;
  font-weight: 700;
  padding: 4rpx 8rpx;
}
.cat-filter-scroll { width: 100%; }
.cat-filter-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
  padding-bottom: 2rpx;
}
.cat-filter-chip {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: #f4f7fb;
  color: #5a7c9a;
  font-size: 22rpx;
  font-weight: 600;
  border: 1rpx solid transparent;
}
.cat-filter-chip.active {
  background: #fff0f6;
  color: #d64580;
  border: 1rpx solid #ff9eb5;
}

/* 已分账可点击样式 */
.tag-split.clickable {
  text-decoration: underline;
}

/* 删账 5 秒撤销条 */
.undo-toast-bar {
  position: fixed;
  left: 28rpx;
  right: 28rpx;
  bottom: 148rpx;
  z-index: 95;
  padding: 18rpx 24rpx;
  border-radius: 22rpx;
  background: rgba(34, 48, 66, 0.94);
  display: flex;
  align-items: center;
  justify-content: space-between;
  box-shadow: 0 10rpx 28rpx rgba(0, 0, 0, 0.2);
}
.undo-toast-text {
  font-size: 25rpx;
  color: #ffffff;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-right: 16rpx;
}
.undo-toast-btn {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: #ff6b9d;
  color: #ffffff;
  font-size: 24rpx;
  font-weight: 700;
  flex-shrink: 0;
}

/* 录音 45s 倒计时提醒 */
.recording-mic-circle.warning {
  background: linear-gradient(135deg, #f59e0b 0%, #ef4444 100%);
}
.recording-countdown {
  display: block;
  margin-top: 10rpx;
  font-size: 26rpx;
  font-weight: 700;
  color: #dc2626;
}

/* 草稿内追加操作行 */
.draft-append-row {
  display: flex;
  gap: 14rpx;
  margin-top: 8rpx;
  margin-bottom: 10rpx;
}
.draft-append-btn {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  padding: 18rpx 14rpx;
  border-radius: 18rpx;
  background: #f4f7fb;
  border: 1rpx dashed #bfd0e0;
  color: #4b6884;
  font-size: 25rpx;
  font-weight: 700;
}
.draft-append-btn.voice {
  background: #fff2f7;
  border-color: #ff9eb5;
  color: #d64580;
}
.target-book-switch {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
}
.switch-caret { font-size: 20rpx; }
.target-book-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
}

/* 分类管理链接 */
.section-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12rpx;
}
.section-label-row .section-label { margin-bottom: 0; }
.section-action-link {
  font-size: 23rpx;
  font-weight: 700;
  color: #ff6b9d;
}

/* AA 极简清算双 Tab */
.settle-mode-tabs {
  display: flex;
  margin: 0 28rpx 14rpx;
  padding: 6rpx;
  border-radius: 18rpx;
  background: #f1f5f9;
  flex-shrink: 0;
}
.settle-mode-tab {
  flex: 1;
  text-align: center;
  padding: 12rpx 0;
  border-radius: 14rpx;
  font-size: 25rpx;
  font-weight: 700;
  color: #5a7c9a;
}
.settle-mode-tab.active {
  background: #ffffff;
  color: #ff6b9d;
  box-shadow: 0 4rpx 12rpx rgba(90, 124, 154, 0.12);
}
.aa-summary-card {
  padding: 20rpx 22rpx;
  border-radius: 22rpx;
  background: linear-gradient(135deg, #fff5f9 0%, #f3f9fc 100%);
  border: 1rpx solid #f4dce6;
  margin-bottom: 20rpx;
}
.aa-kpi-row {
  display: flex;
  justify-content: space-between;
  gap: 16rpx;
}
.aa-kpi { flex: 1; }
.aa-kpi-label { display: block; font-size: 22rpx; color: #7a8da0; }
.aa-kpi-val { display: block; margin-top: 6rpx; font-size: 36rpx; font-weight: 800; color: #2c3e50; }
.aa-kpi-val.accent { color: #ff6b9d; }
.aa-kpi-val.small { font-size: 28rpx; }
.aa-settled-badge {
  margin-top: 14rpx;
  padding: 10rpx 14rpx;
  border-radius: 14rpx;
  background: #ecfdf5;
  color: #15803d;
  font-size: 22rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.aa-list {
  background: #f8fbfd;
  border-radius: 20rpx;
  padding: 8rpx 18rpx;
  margin-bottom: 20rpx;
}
.aa-member-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16rpx 0;
  border-bottom: 1rpx solid #edf2f7;
}
.aa-member-row:last-child { border-bottom: none; }
.aa-member-left { display: flex; flex-direction: column; gap: 4rpx; }
.aa-member-name { font-size: 26rpx; font-weight: 700; color: #2c3e50; }
.aa-member-sub { font-size: 22rpx; color: #7a8da0; }
.aa-member-net { font-size: 25rpx; font-weight: 700; color: #334e68; }
.aa-member-net.pos { color: #16a34a; }
.aa-member-net.neg { color: #e11d48; }
.aa-balanced-tip {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  padding: 28rpx 20rpx;
  border-radius: 20rpx;
  background: #ecfdf5;
  color: #15803d;
  font-size: 26rpx;
  font-weight: 700;
}
.aa-transfer-list { display: flex; flex-direction: column; gap: 12rpx; }
.aa-transfer-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20rpx 22rpx;
  border-radius: 20rpx;
  background: #fff2f7;
  border: 1rpx solid #ffd1e2;
}
.aa-transfer-names {
  display: flex;
  align-items: center;
  gap: 10rpx;
  font-size: 27rpx;
  font-weight: 700;
  color: #2c3e50;
}
.aa-transfer-amt {
  font-size: 30rpx;
  font-weight: 800;
  color: #d64580;
}

/* 预算与分类预算表单 */
.manual-amount-card.compact { padding: 14rpx 20rpx; margin-bottom: 12rpx; }
.cat-budget-list { display: flex; flex-direction: column; gap: 12rpx; }
.cat-budget-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12rpx 16rpx;
  border-radius: 16rpx;
  background: #f8fbfd;
}
.cat-budget-left { display: flex; align-items: center; gap: 12rpx; }
.cat-mini-badge {
  width: 52rpx;
  height: 52rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.cat-budget-name { font-size: 26rpx; font-weight: 600; color: #334e68; }
.cat-budget-input,
.cat-budget-display {
  width: 180rpx;
  box-sizing: border-box;
  text-align: right;
  font-size: 26rpx;
  font-weight: 700;
  color: #2c3e50;
  padding: 8rpx 14rpx;
  border-radius: 12rpx;
  background: #ffffff;
  border: 1rpx solid #e2e8f0;
  line-height: 36rpx;
  min-height: 54rpx;
}
.cat-budget-display.empty { color: #9fb0c0; font-weight: 500; }

/* 模板列表 */
.empty-inline-card {
  padding: 40rpx 24rpx;
  border-radius: 20rpx;
  background: #f8fbfd;
  text-align: center;
}
.empty-inline-card.compact { padding: 26rpx 20rpx; }
.empty-inline-title { display: block; font-size: 27rpx; font-weight: 700; color: #334e68; }
.empty-inline-desc { display: block; margin-top: 8rpx; font-size: 23rpx; color: #7a8da0; }
.tpl-card {
  display: flex;
  align-items: center;
  gap: 14rpx;
  padding: 18rpx 16rpx;
  border-radius: 20rpx;
  background: #f8fbfd;
  border: 2rpx solid transparent;
  margin-bottom: 14rpx;
}
.tpl-card.checked {
  background: #fff2f7;
  border-color: #ff6b9d;
}
.tpl-main { flex: 1; min-width: 0; }
.tpl-top { display: flex; justify-content: space-between; align-items: center; gap: 10rpx; }
.tpl-name { font-size: 27rpx; font-weight: 700; color: #2c3e50; }
.tpl-amt { font-size: 28rpx; font-weight: 800; color: #2c3e50; }
.tpl-amt.income { color: #16a34a; }
.tpl-tags { display: flex; flex-wrap: wrap; gap: 8rpx; margin-top: 8rpx; }
.tag-recurring {
  font-size: 20rpx;
  padding: 2rpx 10rpx;
  border-radius: 8rpx;
  background: #e0f2fe;
  color: #0369a1;
  font-weight: 600;
}
.tag-applied {
  font-size: 20rpx;
  padding: 2rpx 10rpx;
  border-radius: 8rpx;
  background: #dcfce7;
  color: #15803d;
  font-weight: 600;
}
.tpl-actions {
  display: flex;
  align-items: center;
  gap: 4rpx;
  flex-shrink: 0;
}
.tpl-action-btn {
  padding: 10rpx;
  border-radius: 12rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}
.tpl-action-btn.edit {
  background: #edf4fb;
}
.tpl-del-btn {
  padding: 10rpx;
  flex-shrink: 0;
}
.recurring-switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16rpx 18rpx;
  border-radius: 16rpx;
  background: #f8fbfd;
}
.form-row-label.no-mb { margin-bottom: 0; }
.form-row-hint { display: block; margin-top: 4rpx; font-size: 21rpx; color: #7a8da0; }

/* 自定义分类图标 & 颜色选择 */
.icon-group-tabs-scroll {
  width: 100%;
  margin-bottom: 14rpx;
  white-space: nowrap;
}
.icon-group-tabs {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  padding: 0 16rpx 4rpx 0;
}
.icon-group-tab {
  flex-shrink: 0;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: #f4f7fb;
  color: #5a7c9a;
  font-size: 22rpx;
  font-weight: 600;
}
.icon-group-tab.active {
  background: #fff0f6;
  color: #d64580;
  font-weight: 700;
}
.custom-icon-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 10rpx;
  margin-bottom: 20rpx;
}
.custom-icon-cell {
  padding: 12rpx 4rpx 10rpx;
  border-radius: 18rpx;
  background: #f4f7fb;
  border: 2rpx solid transparent;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6rpx;
}
.custom-icon-cell.active {
  background: #fff0f6;
  border-color: #ff6b9d;
}
.custom-icon-label {
  font-size: 19rpx;
  color: #6b849c;
  line-height: 1.1;
}
.custom-icon-cell.active .custom-icon-label {
  color: #d64580;
  font-weight: 700;
}
.custom-color-row {
  display: flex;
  flex-wrap: wrap;
  gap: 16rpx;
  margin-bottom: 22rpx;
}
.custom-color-dot {
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  border: 4rpx solid transparent;
}
.custom-color-dot.active {
  border-color: #2c3e50;
  transform: scale(1.08);
}
.custom-cat-list { display: flex; flex-direction: column; gap: 10rpx; }
.custom-cat-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12rpx 16rpx;
  border-radius: 16rpx;
  background: #f8fbfd;
}
.custom-cat-left { display: flex; align-items: center; gap: 12rpx; }
.custom-cat-name { font-size: 26rpx; font-weight: 700; color: #2c3e50; }
.export-options { padding: 12rpx 28rpx 32rpx; }
.offscreen-canvas {
  position: fixed;
  left: -9999px;
  top: -9999px;
  pointer-events: none;
}

/* AI 语音改账对比弹窗 & 编辑页单条语音修改 */
.update-diff-card {
  border-color: rgba(255, 107, 157, 0.25);
}
.update-origin-tag {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  font-size: 22rpx;
  font-weight: 700;
  color: #3a7577;
  background: #ebf7f5;
  padding: 6rpx 14rpx;
  border-radius: 12rpx;
  max-width: 82%;
}
.diff-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8rpx;
  margin-bottom: 14rpx;
}
.diff-pill {
  padding: 6rpx 14rpx;
  border-radius: 12rpx;
  background: #fff0f6;
  border: 1rpx solid rgba(255, 107, 157, 0.3);
  color: #c2255c;
  font-size: 22rpx;
  font-weight: 700;
}
.draft-pill.changed {
  background: #fff0f6;
  border: 1rpx solid #ff9eb5;
  color: #c2255c;
}
.manual-edit-footer-wrap {
  flex-shrink: 0;
  background: #ffffff;
  border-top: 1rpx solid #eef2f6;
  padding-top: 12rpx;
}
.manual-edit-footer {
  border-top: none;
  padding: 10rpx 24rpx 22rpx;
  gap: 12rpx;
  align-items: center;
}
.sheet-btn-delete {
  flex: 0 0 116rpx;
  height: 84rpx;
  border-radius: 999rpx;
  background: #fff1f2;
  color: #e11d48;
  font-size: 27rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: transform 0.12s ease;
}
.sheet-btn-delete:active {
  transform: scale(0.96);
}
.manual-voice-edit-btn {
  flex: 1.18;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  height: 84rpx;
  padding: 0 20rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #4b8fb0 0%, #64b0bd 100%);
  box-shadow: 0 8rpx 18rpx rgba(75, 143, 176, 0.26);
  transition: transform 0.12s ease, box-shadow 0.12s ease;
}
.manual-voice-edit-btn.recording {
  background: linear-gradient(135deg, #e04877 0%, #ff6b9d 100%);
  transform: scale(0.97);
  box-shadow: 0 4rpx 12rpx rgba(224, 72, 119, 0.34);
}
.manual-voice-edit-label {
  color: #ffffff;
  font-size: 26rpx;
  font-weight: 700;
  white-space: nowrap;
}
.manual-save-btn {
  flex: 1;
  margin: 0;
  box-shadow: 0 8rpx 18rpx rgba(255, 126, 179, 0.28);
}
.manual-voice-edit-hint {
  display: block;
  padding: 0 24rpx;
  text-align: center;
  font-size: 20rpx;
  color: #8fa4b8;
  line-height: 1.4;
}
.settle-pick-entries-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-top: -6rpx;
  margin-bottom: 22rpx;
  padding: 16rpx 20rpx;
  border-radius: 18rpx;
  background: #f2f8f8;
  border: 1rpx solid #d4e8e7;
}
.settle-pick-left {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex: 1;
  min-width: 0;
}
.settle-pick-text {
  font-size: 23rpx;
  color: #3f6f73;
  font-weight: 600;
}
.settle-pick-go {
  font-size: 23rpx;
  color: #3a7577;
  font-weight: 700;
  flex-shrink: 0;
}

/* 二级分类选择器 & 筛选条样式 */
.sub-filter-row {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
  margin-top: 12rpx;
  padding-top: 12rpx;
  border-top: 1rpx dashed #e4edf5;
}
.sub-filter-chip {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: #f4f7fb;
  border: 1.5rpx solid transparent;
  color: #55708a;
  font-size: 22rpx;
  font-weight: 600;
}
.sub-filter-chip.active {
  background: #fff0f6;
  border-color: #ff6b9d;
  color: #d64580;
  font-weight: 700;
}
.section-label-left {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.section-label-left .section-label {
  margin-bottom: 0;
}
.selected-cat-crumb {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: #fff0f6;
  color: #d64580;
  font-size: 21rpx;
  font-weight: 700;
}
.sub-cat-panel {
  margin-top: -10rpx;
  margin-bottom: 24rpx;
  padding: 18rpx 18rpx 16rpx;
  border-radius: 20rpx;
  background: linear-gradient(135deg, #fff7fa 0%, #f5f9fd 100%);
  border: 1.5rpx solid #ffd8e6;
}
.sub-cat-panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14rpx;
}
.sub-cat-panel-title {
  font-size: 23rpx;
  font-weight: 700;
  color: #4b6884;
}
.sub-cat-add-link {
  font-size: 22rpx;
  font-weight: 700;
  color: #d64580;
}
.sub-cat-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
}
.sub-cat-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 12rpx 20rpx;
  border-radius: 999rpx;
  background: #ffffff;
  border: 1.5rpx solid #e3ecf4;
  color: #334e68;
  font-size: 24rpx;
  font-weight: 600;
  transition: all 0.14s ease;
}
.sub-cat-chip.active {
  background: #fff0f6;
  border-color: #ff6b9d;
  color: #d64580;
  font-weight: 700;
  box-shadow: 0 4rpx 12rpx rgba(255, 107, 157, 0.16);
}
.custom-parent-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
  margin-bottom: 22rpx;
}
.custom-parent-chip {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: #f4f7fb;
  border: 1.5rpx solid #e2ebf2;
  color: #4b6884;
  font-size: 23rpx;
  font-weight: 600;
}
.custom-parent-chip.active {
  background: #fff0f6;
  border-color: #ff6b9d;
  color: #d64580;
  font-weight: 700;
}
.custom-cat-copy {
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.custom-cat-parent {
  font-size: 20rpx;
  color: #7c95aa;
  font-weight: 500;
}
.calc-prefill-preview {
  display: block;
  margin-top: 6rpx;
  font-size: 21rpx;
  font-weight: 600;
  color: #d64580;
  line-height: 1.4;
}
.sub-cat-empty-wrap {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12rpx;
}
.sub-cat-empty-tip {
  font-size: 21rpx;
  color: #7c95aa;
}
.custom-level-tabs {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12rpx;
  margin-bottom: 20rpx;
}
.custom-level-tab {
  padding: 14rpx 16rpx;
  border-radius: 18rpx;
  background: #f5f8fc;
  border: 2rpx solid #e4edf5;
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.custom-level-tab.active {
  background: #fff1f6;
  border-color: #ff6b9d;
}
.custom-level-title {
  font-size: 25rpx;
  font-weight: 700;
  color: #334e68;
}
.custom-level-tab.active .custom-level-title {
  color: #d64580;
}
.custom-level-desc {
  font-size: 20rpx;
  color: #7c95aa;
}
.custom-cat-title-line {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.custom-level-badge {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: #eef4fa;
  color: #4b6884;
  font-size: 19rpx;
  font-weight: 700;
}
.custom-level-badge.group {
  background: #fff0f6;
  color: #d64580;
}

/* 首页高频快捷「一点即记」胶囊条 */
.quick-entry-strip {
  margin-bottom: 18rpx;
  padding: 16rpx 18rpx 14rpx;
  border-radius: 24rpx;
  background: rgba(255, 255, 255, 0.82);
  box-shadow: 0 6rpx 18rpx rgba(90, 124, 154, 0.07);
}
.quick-entry-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12rpx;
}
.quick-entry-title-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.quick-entry-title {
  font-size: 24rpx;
  font-weight: 800;
  color: #334e68;
}
.quick-entry-sub {
  font-size: 20rpx;
  color: #7c95aa;
}
.quick-entry-manage {
  font-size: 22rpx;
  font-weight: 700;
  color: #5a7c9a;
}
.quick-entry-scroll {
  width: 100%;
  white-space: nowrap;
}
.quick-entry-row {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  padding: 2rpx 2rpx 4rpx;
}
.quick-entry-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 16rpx 10rpx 10rpx;
  border-radius: 999rpx;
  background: #ffffff;
  border: 1.5rpx solid #f1dce6;
  box-shadow: 0 4rpx 12rpx rgba(255, 107, 157, 0.08);
  transition: transform 0.12s ease, opacity 0.12s ease;
}
.quick-entry-chip:active {
  transform: scale(0.96);
  background: #fff4f8;
}
.quick-entry-chip.busy {
  opacity: 0.55;
}
.quick-entry-chip.income {
  border-color: #d3f2e3;
}
.quick-entry-icon {
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.quick-entry-name {
  font-size: 24rpx;
  font-weight: 700;
  color: #334e68;
}
.quick-entry-amt {
  font-size: 23rpx;
  font-weight: 800;
  color: #d64580;
}
.quick-entry-amt.income {
  color: #16a34a;
}
.quick-entry-add {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  padding: 12rpx 18rpx;
  border-radius: 999rpx;
  background: #fff1f6;
  border: 1.5rpx dashed #ff9ec2;
  color: #d64580;
  font-size: 23rpx;
  font-weight: 700;
}
.quick-feedback-actions {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  flex-shrink: 0;
}
.quick-feedback-edit {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.16);
  border: 1rpx solid rgba(255, 255, 255, 0.32);
  color: #ffffff;
  font-size: 23rpx;
  font-weight: 700;
}
.tag-quick-pill {
  font-size: 20rpx;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: #eef6ff;
  color: #2563eb;
  font-weight: 600;
}
.tpl-mode-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12rpx;
  margin-bottom: 20rpx;
}
.tpl-mode-card {
  padding: 14rpx 16rpx;
  border-radius: 18rpx;
  background: #f5f8fc;
  border: 2rpx solid #e4edf5;
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.tpl-mode-card.active {
  background: #fff1f6;
  border-color: #ff6b9d;
}
.tpl-mode-title {
  font-size: 25rpx;
  font-weight: 700;
  color: #334e68;
}
.tpl-mode-card.active .tpl-mode-title {
  color: #d64580;
}
.tpl-mode-desc {
  font-size: 20rpx;
  color: #7c95aa;
  line-height: 1.35;
}
.day-hint {
  display: block;
  margin-top: 8rpx;
  line-height: 1.45;
}
</style>
