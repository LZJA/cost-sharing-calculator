<template>
  <page-meta
    :page-style="
      (bookModalVisible || budgetModalVisible || customCatModalVisible || draftModalVisible || excludeSheetVisible || exportModalVisible || linkedBillModalVisible || manualModalVisible || reminderModalVisible || settlementModalVisible || splitModalVisible || templateModalVisible || transferModalVisible || updateModalVisible || noSpendModal.visible)
        ? 'overflow: hidden;'
        : ''
    "
  />
  <view class="container" :class="[themeClass, { 'select-mode-pad': selectMode }]" :style="themeStyle">
    <view class="status-bar" :style="{ height: statusBarHeight + 'px' }"></view>

    <!-- 胶囊对齐标题栏：多账本切换器 + 记账提醒 -->
    <view class="nav-header" :style="{ minHeight: navHeight + 'px', paddingRight: rightInset + 'px' }">
      <view class="book-switcher" @tap="openBookModal(false)">
        <BookAvatar :book="currentBook" :size="48" :icon-size="28" radius="14rpx" />
        <text class="nav-title">{{ currentBook?.name || "个人账本" }}</text>
        <text v-if="!isPersonalBook && currentBook" class="book-shared-pill">共享·{{ currentBook.memberCount }}人</text>
        <text class="iconfont icon-a-icon-down book-switch-caret"></text>
      </view>
      <view
        v-if="!selectMode"
        class="nav-bell-btn"
        :class="{ active: hasActiveReminder }"
        @tap="openReminderModal"
      >
        <AppIcon name="bell" :color="hasActiveReminder ? theme.accentText : '#5a7c9a'" :size="28" />
        <view v-if="hasActiveReminder" class="reminder-dot active"></view>
      </view>
    </view>

    <!-- 记满第 2 笔触发：右上角「添加到我的小程序」轻引导气泡 -->
    <view
      v-if="addMyMpTipVisible"
      class="add-mp-tip"
      :style="{ top: (statusBarHeight + navHeight + 6) + 'px' }"
      @tap="closeAddMyMpTip"
    >
      <view class="add-mp-tip-arrow"></view>
      <text class="add-mp-tip-text">好用怕找不到？点右上角 ··· 添加到我的小程序，下拉秒开</text>
      <text class="add-mp-tip-close">✕</text>
    </view>

    <!-- 年月切换与多选分账栏 -->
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
      <view class="top-actions">
        <view v-if="selectMode" class="pill-btn active" @tap="toggleSelectMode">
          退出
        </view>
        <template v-else>
          <view class="pill-btn" @tap="toggleSelectMode">批量管理</view>
          <view v-if="!isPersonalBook" class="pill-btn settle-pill" @tap="openMonthlySettlement">
            月度结算
          </view>
        </template>
      </view>
    </view>

    <!-- 非当前月份提示条 -->
    <view v-if="!isCurrentMonth" class="history-month-bar">
      <text class="history-month-hint">当前正在查看 {{ year }}年{{ month }}月 账单</text>
      <view class="today-pill" @tap="jumpToCurrentMonth">
        <AppIcon name="rotate-ccw" color="#d64580" :size="20" />
        <text>回到本月</text>
      </view>
    </view>

    <!-- 紧凑月度汇总卡（看板/圆环预算/荷包详情已归口首页，记账簿首屏优先露出流水明细） -->
    <view class="summary-card">
      <view class="summary-main">
        <view class="summary-col">
          <view class="summary-label-row">
            <text class="summary-label">{{
              selectedMemberLabel
                ? `${selectedMemberLabel} · ${isCurrentMonth ? "本月" : "当月"}${memberViewMode === "PAID" ? "先行垫付" : "实际承担"}（元）`
                : `${isCurrentMonth ? "本月" : "当月"}支出（元）`
            }}</text>
            <view class="privacy-eye-btn" @tap.stop="toggleSummaryPrivacy">
              <AppIcon :name="summaryPrivacyHidden ? 'eye-off' : 'eye'" color="#5a7c9a" :size="24" />
            </view>
          </view>
          <text class="summary-expense">{{ formatMaskedMoney(ledger.totalExpense, summaryPrivacyHidden) }}</text>
        </view>
        <view class="summary-right">
          <view class="summary-mini">
            <text class="mini-label">{{ isCurrentMonth ? "本月收入" : "当月收入" }}</text>
            <text class="mini-value income">{{ formatMaskedMoney(ledger.totalIncome, summaryPrivacyHidden, "+¥") }}</text>
          </view>
          <view class="summary-mini">
            <text class="mini-label">{{ isCurrentMonth ? "本月结余" : "当月结余" }}</text>
            <text class="mini-value">{{ formatMaskedMoney(ledger.balance, summaryPrivacyHidden) }}</text>
          </view>
        </view>
      </view>

      <view class="summary-footer">
        <view class="summary-meta-wrap">
          <view v-if="!isPersonalBook && currentBook?.members?.length" class="avatar-stack">
            <view
              v-for="(m, idx) in currentBook.members.slice(0, 4)"
              :key="m.accountId"
              class="mini-avatar-wrap"
            >
              <AppAvatar
                :src="m.avatar"
                :name="m.displayName"
                :size="36"
                radius="50%"
                :bg="idx % 2 === 1 ? 'linear-gradient(135deg, #64b5f6 0%, #4dd0e1 100%)' : theme.accent"
                :color="idx % 2 === 1 ? '#ffffff' : theme.accentText"
                :font-size="18"
              />
            </view>
          </view>
          <text class="summary-meta">
            共 {{ ledger.entryCount }} 笔 · {{ isPersonalBook ? "个人私密账本" : `${currentBook?.memberCount || 1}人共记` }}
          </text>
        </view>
        <view class="summary-links">
          <text v-if="isPersonalBook && canCreateSharedBook" class="summary-link" @tap="openBookModal(true)">邀请共记 ›</text>
          <text v-else-if="!isPersonalBook && canCreateSharedBook" class="summary-link" @tap="openBookMembers">管理同伴 ›</text>
        </view>
      </view>

      <!-- 单行轻量快捷胶囊：预算状态 + 攒钱荷包直达（大幅压缩顶部占高，首屏多看流水） -->
      <view v-if="!selectMode" class="summary-compact-pills">
        <view class="sc-pill" @tap="openBudgetModal">
          <AppIcon
            name="budget-pie"
            :color="hasMonthlyBudget && (ledger.budget.status === 'EXCEEDED' || ledger.budget.status === 'WARNING') ? budgetColor : '#d64580'"
            :raw-color="Boolean(hasMonthlyBudget && (ledger.budget.status === 'EXCEEDED' || ledger.budget.status === 'WARNING'))"
            :size="28"
            :stroke-width="1.9"
          />
          <text class="sc-pill-txt">
            {{
              hasMonthlyBudget
                ? (summaryPrivacyHidden
                    ? `预算 ${ledger.budget.usedPercent}%`
                    : (ledger.budget.status === "EXCEEDED"
                        ? `超支 ¥${formatMoney(Math.abs(ledger.budget.remaining))}`
                        : `预算 ${ledger.budget.usedPercent}% · 剩¥${formatCompactMoney(ledger.budget.remaining) || formatMoney(ledger.budget.remaining)}`))
                : "设月度预算"
            }}
          </text>
        </view>
        <view class="sc-pill wallet" @tap="openCompactWalletEntry">
          <AppIcon name="wallet-purse" color="#d64580" :size="28" :stroke-width="1.9" />
          <text class="sc-pill-txt">
            {{
              wallets.length
                ? (walletPrivacyHidden
                    ? "荷包 **** ›"
                    : `荷包 ¥${formatCompactMoney(walletTotalBalance) || formatMoney(walletTotalBalance)} ›`)
                : "+ 攒钱荷包"
            }}
          </text>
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

    <!-- 智能轻引导位（互斥展示，最多露出 1 条，保持首页清爽） -->
    <view v-if="showSoloSharedInviteBanner" class="nudge-banner invite-nudge">
      <view class="nudge-main">
        <AppIcon name="users" color="#d64580" :size="26" />
        <text class="nudge-text">账本目前只有你 1 人 · 邀请室友/伴侣一起记账对账</text>
      </view>
      <view class="nudge-actions">
        <button
          v-if="hasReadyQuickInviteForCurrent"
          class="nudge-cta share-btn"
          open-type="share"
          data-book-invite="1"
        >
          发给好友
        </button>
        <view
          v-else
          class="nudge-cta"
          @tap="generateQuickBookInvite(currentBook)"
        >
          {{ creatingQuickInvite ? "生成中…" : "邀请同伴" }}
        </view>
        <text class="nudge-close" @tap="dismissCurrentNudge('solo_invite')">✕</text>
      </view>
    </view>

    <view v-else-if="showBudgetNudgeBanner" class="nudge-banner budget-nudge">
      <view class="nudge-main" @tap="openBudgetModal">
        <AppIcon name="target" color="#2f7a78" :size="26" />
        <text class="nudge-text">本月已记 {{ ledger.entryCount }} 笔，设个月度预算每天看余量更有数</text>
      </view>
      <view class="nudge-actions">
        <view class="nudge-cta teal" @tap="openBudgetModal">去设置</view>
        <text class="nudge-close" @tap="dismissCurrentNudge('budget_nudge')">✕</text>
      </view>
    </view>

    <view v-else-if="showSharedSplitNudgeBanner" class="nudge-banner split-nudge">
      <view class="nudge-main" @tap="enterSplitSelectFromNudge">
        <AppIcon name="coins" color="#d64580" :size="26" />
        <text class="nudge-text">本月已有 {{ unsplitSharedExpenseCount }} 笔共同支出 · 试试一键勾选 AA 分账</text>
      </view>
      <view class="nudge-actions">
        <view class="nudge-cta" @tap="enterSplitSelectFromNudge">去分账</view>
        <text class="nudge-close" @tap="dismissCurrentNudge('shared_split_nudge')">✕</text>
      </view>
    </view>

    <view v-else-if="showReminderNudgeBanner" class="nudge-banner reminder-nudge">
      <view class="nudge-main" @tap="openReminderModal">
        <AppIcon name="bell" color="#2f7a78" :size="26" />
        <text class="nudge-text">
          {{ isPersonalBook ? "怕忘记记账？开个每晚提醒（已记账不打扰）" : "开启同伴入账提醒，共享账本新动态第一时间知道" }}
        </text>
      </view>
      <view class="nudge-actions">
        <view class="nudge-cta teal" @tap="quickSubscribeFromBanner">一键开启</view>
        <text class="nudge-close" @tap="dismissCurrentNudge('reminder_nudge')">✕</text>
      </view>
    </view>

    <!-- 共享账本按成员筛选 -->
    <scroll-view
      v-if="!isPersonalBook && ledger.memberStats?.length"
      class="member-filter-scroll"
      scroll-x
      scroll-with-animation
      :scroll-left="memberFilterScrollLeft"
      :show-scrollbar="false"
      @scroll="onMemberFilterScroll"
    >
      <view class="member-filter-row">
        <view
          id="ledger-member-all"
          class="member-chip"
          :class="{ active: selectedMemberId === null }"
          @tap="selectMemberFilter(null)"
        >
          <text class="member-chip-name">全部成员</text>
        </view>
        <view
          v-for="m in ledger.memberStats"
          :key="m.accountId"
          :id="'ledger-member-' + m.accountId"
          class="member-chip"
          :class="{ active: String(selectedMemberId) === String(m.accountId) }"
          @tap="selectMemberFilter(m.accountId)"
        >
          <AppAvatar
            :src="m.avatar"
            :name="m.displayName"
            :size="36"
            radius="50%"
            :bg="String(selectedMemberId) === String(m.accountId) ? 'rgba(255, 255, 255, 0.25)' : theme.accent"
            :color="String(selectedMemberId) === String(m.accountId) ? '#ffffff' : theme.accentText"
            :font-size="18"
          />
          <text class="member-chip-name">{{ isCurrentUser(m.accountId) ? `${m.displayName}(我)` : m.displayName }}</text>
          <text class="member-chip-amt">¥{{ formatCompactMoney(m.expense) || "0" }}</text>
        </view>
      </view>
    </scroll-view>

    <!-- 共享账本分账实担对账提示条（全员平账摘要 / 单人实担 vs 垫付切换） -->
    <view v-if="!isPersonalBook && selectedMemberStat && hasCustomSplitSettlement" class="member-settlement-bar">
      <view class="ms-left">
        <text class="ms-text">
          实担 ¥{{ formatMoney(selectedMemberStat.expense) }} · 垫付 ¥{{ formatMoney(selectedMemberStat.paidExpense) }}
        </text>
        <text
          v-if="Math.abs(Number(selectedMemberStat.netSettlement || 0)) >= 0.01"
          class="ms-net-pill"
          :class="Number(selectedMemberStat.netSettlement) > 0 ? 'pos' : 'neg'"
        >
          {{
            Number(selectedMemberStat.netSettlement) > 0
              ? `待收 +¥${formatMoney(selectedMemberStat.netSettlement)}`
              : `需补转 ¥${formatMoney(Math.abs(selectedMemberStat.netSettlement))}`
          }}
        </text>
      </view>
      <view class="ms-view-switch">
        <text
          class="ms-switch-opt"
          :class="{ active: memberViewMode === 'BORNE' }"
          @tap="setMemberViewMode('BORNE')"
        >实际承担</text>
        <text
          class="ms-switch-opt"
          :class="{ active: memberViewMode === 'PAID' }"
          @tap="setMemberViewMode('PAID')"
        >本人垫付</text>
      </view>
    </view>
    <view
      v-else-if="!isPersonalBook && selectedMemberId === null && splitSettlementSummaryText"
      class="member-settlement-bar all-members"
      @tap="openMonthlySettlement"
    >
      <view class="ms-left">
        <AppIcon name="check-circle" color="#0f766e" :size="24" />
        <text class="ms-text">{{ splitSettlementSummaryText }}</text>
      </view>
      <text class="ms-action">平账详情 ›</text>
    </view>

    <!-- 视图切换 + 筛选栏 -->
    <view class="toolbar-row">
      <view class="view-tabs">
        <view class="view-tab" :class="{ active: viewMode === 'list' }" @tap="viewMode = 'list'">
          <AppIcon name="list" :color="viewMode === 'list' ? theme.accentText : '#5a7c9a'" :size="28" />
          <text>明细</text>
        </view>
        <view class="view-tab" :class="{ active: viewMode === 'calendar' }" @tap="viewMode = 'calendar'">
          <AppIcon name="calendar" :color="viewMode === 'calendar' ? theme.accentText : '#5a7c9a'" :size="28" />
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

    <!-- 快捷工具行 -->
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
      <view class="quick-tool-pill" @tap="openCustomCategoryModal()">
        <AppIcon name="tag" color="#5a7c9a" :size="24" />
        <text>分类管理</text>
      </view>
      <view class="quick-tool-pill" @tap="openExportModal">
        <AppIcon name="download" color="#5a7c9a" :size="24" />
        <text>导出/月报</text>
      </view>
    </view>

    <!-- 首页高频快捷「一点即记」横向胶囊条 -->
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
            <CategoryIcon
              :category-key="tpl.categoryKey"
              :categories="[...allCategories, ...allGroups]"
              :size="42"
              :icon-size="22"
              radius="12rpx"
            />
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
          @confirm="loadMonthData({ resetLimit: true })"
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
            <CategoryIcon
              :category-key="grp.key"
              :categories="[...allCategories, ...allGroups]"
              :size="28"
              :icon-size="18"
              radius="50%"
            />
            <text>{{ grp.name }}</text>
          </view>
        </view>
      </scroll-view>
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
          <CategoryIcon
            :category-key="sub.key"
            :parent-key="activeFilterParentKey"
            :categories="[...allCategories, ...allGroups]"
            :size="26"
            :icon-size="16"
            radius="50%"
          />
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
            'is-nospend': !cell.empty && cell.isNoSpend && cell.expense <= 0,
          }"
          @tap="!cell.empty && toggleCalendarDate(cell.date)"
        >
          <template v-if="!cell.empty">
            <text class="cal-day">{{ cell.day }}</text>
            <text v-if="cell.expense > 0" class="cal-expense">-{{ formatCompactMoney(cell.expense) }}</text>
            <text v-if="cell.income > 0" class="cal-income">+{{ formatCompactMoney(cell.income) }}</text>
            <text v-if="cell.isNoSpend && cell.expense <= 0" class="cal-nospend">0消费</text>
          </template>
        </view>
      </view>
      <view v-if="monthNoSpendCount > 0" class="cal-nospend-summary">
        <text class="cal-nospend-summary-text">🌱 本月已无消费打卡 {{ monthNoSpendCount }} 天（与消费日共同计入连续记账）</text>
      </view>
      <view v-if="selectedDate" class="selected-date-bar">
        <text class="selected-date-text">
          已筛日期：{{ selectedDate }}{{ selectedDateCheckin ? " · 0消费日" : "" }}
        </text>
        <view class="selected-date-actions">
          <view
            v-if="selectedDateCheckin"
            class="nospend-action-pill checked"
            @tap="openNoSpendModalForDate(selectedDate)"
          >
            <text>✓ 看鼓励</text>
          </view>
          <view
            v-else-if="canCheckinSelectedDate"
            class="nospend-action-pill"
            @tap="triggerNoSpendCheckin(selectedDate)"
          >
            <text>{{ selectedDate === todayISO ? "今日无消费" : "补打无消费" }}</text>
          </view>
          <view class="clear-date-pill" @tap="clearSelectedDate">
            <text>清除筛选</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 明细视图下的单日筛选提示条 -->
    <view v-if="selectedDate && viewMode !== 'calendar'" class="selected-date-banner">
      <view class="selected-date-left">
        <AppIcon name="calendar" color="#ff6b9d" :size="26" />
        <text class="selected-date-text">已筛日期：{{ selectedDate }}</text>
      </view>
      <view class="clear-date-pill" @tap="clearSelectedDate">
        <text>清除筛选</text>
      </view>
    </view>

    <!-- 批量整理提示 -->
    <view v-if="selectMode" class="select-banner">
      <text class="select-banner-text">勾选流水可转入账本、共同分账或批量删除（共 {{ selectableEntryIds.length }} 笔）</text>
      <text
        v-if="selectableEntryIds.length > 0"
        class="select-banner-all"
        @tap="toggleSelectAll"
      >{{ isAllSelected ? "取消全选" : "全选" }}</text>
    </view>

    <!-- 今日无消费轻打卡提示条（仅当前月列表态、今日无支出或已打卡时出现） -->
    <view
      v-if="showTodayNoSpendBanner"
      class="nospend-today-card"
      :class="{ checked: Boolean(todayNoSpendCheckin) }"
      @tap="todayNoSpendCheckin ? openNoSpendModalForDate(todayISO) : triggerNoSpendCheckin(todayISO)"
    >
      <view class="nospend-today-avatar">
        <image
          v-if="ledgerBannerPersona.avatarUrl"
          class="nospend-today-img"
          :src="ledgerBannerPersona.avatarUrl"
          mode="aspectFit"
        />
        <text v-else class="nospend-today-emoji">🌱</text>
      </view>
      <view class="nospend-today-body">
        <text class="nospend-today-title">
          {{ todayNoSpendCheckin ? "今日无消费已打卡 · 省钱小能手" : "今天一分没花？点此「今日无消费」打卡" }}
        </text>
        <text class="nospend-today-desc">
          {{
            todayNoSpendCheckin
              ? `${todayNoSpendReasonText ? `标签：${todayNoSpendReasonText} · ` : ""}若晚些有支出将自动转为正常记账`
              : "标记今天没有消费，稳稳续上你的连续记账天数～"
          }}
        </text>
      </view>
      <text class="nospend-today-arrow">
        {{ todayNoSpendCheckin ? "看鼓励 ›" : "去打卡 ›" }}
      </text>
    </view>

    <!-- 错误与空状态 -->
    <view v-if="loadError" class="state-card error-card" @tap="loadMonthData">
      <text>{{ loadError }} · 点击重试</text>
    </view>
    <view v-else-if="loaded && !groupedEntries.length" class="state-card empty-card">
      <view class="empty-icon-ring">
        <AppIcon :name="selectedDateCheckin ? 'sparkles' : 'mic'" color="#ff6b9d" :size="52" />
      </view>
      <text class="empty-title">
        {{
          selectedDate
            ? (selectedDateCheckin ? "这一天已标记为无消费日 🌱" : "这一天还没有记账记录")
            : "本月还没有记账记录"
        }}
      </text>
      <text class="empty-desc">
        {{
          selectedDate
            ? (selectedDateCheckin
                ? `${selectedDateCheckinReasonText ? `原因：${selectedDateCheckinReasonText} · ` : ""}已计入连续坚持记账天数，如有支出直接记账将自动覆盖`
                : "可按住下方麦克风说话、切换打字速记，若当天未消费也可直接打卡")
            : "说一句或打一句话，自动拆分多笔并归类；点下方示例立刻试一试"
        }}
      </text>
      <view v-if="selectedDate && selectedDateCheckin" class="empty-nospend-actions">
        <view class="empty-nospend-btn checked" @tap="openNoSpendModalForDate(selectedDate)">
          <text>查看主题人物鼓励 / 撤销</text>
        </view>
      </view>
      <view v-else-if="selectedDate && canCheckinSelectedDate" class="empty-nospend-actions">
        <view class="empty-nospend-btn" @tap="triggerNoSpendCheckin(selectedDate)">
          <text>🌱 {{ selectedDate === todayISO ? "标记今日无消费打卡" : "补打无消费卡" }}</text>
        </view>
      </view>
      <template v-if="!selectedDate">
        <view class="empty-samples">
          <view
            v-for="sample in emptyQuickSamples"
            :key="sample.text"
            class="empty-sample-chip"
            @tap="tryQuickSample(sample.text)"
          >
            <text class="empty-sample-text">「{{ sample.label }}」</text>
            <text class="empty-sample-tag">{{ sample.tag }}</text>
          </view>
        </view>
        <view class="empty-quick-actions">
          <view class="empty-quick-btn primary" @tap="focusTextQuickInput">
            <AppIcon name="keyboard" color="#ffffff" :size="24" />
            <text>打字一句记多笔</text>
          </view>
          <view class="empty-quick-btn secondary" @tap="openManualModal()">
            <AppIcon name="plus" color="#4b6884" :size="24" />
            <text>手动记一笔</text>
          </view>
        </view>
      </template>
    </view>

    <!-- 按日期分组的账单流水（渐进式懒加载） -->
    <view v-else class="entry-groups">
      <!-- 一次性左滑手势轻引导（用过左滑或关闭后永久隐藏） -->
      <view v-if="!swipeHintDismissed && !selectMode" class="swipe-hint-bar">
        <view class="swipe-hint-left">
          <AppIcon name="lightbulb" color="#5a7c9a" :size="24" />
          <text class="swipe-hint-text">左滑任意账单，可快捷设置「不计入预算/收支」或删除</text>
        </view>
        <text class="swipe-hint-close" @tap="dismissSwipeHint">✕</text>
      </view>
      <view v-for="group in groupedEntries" :key="group.date" class="day-group">
        <view class="day-header">
          <text class="day-title">{{ group.label }}</text>
          <view class="day-subtotals">
            <text v-if="group.expense > 0" class="day-exp">支 ¥{{ formatMoney(group.expense) }}</text>
            <text v-if="group.income > 0" class="day-inc">收 ¥{{ formatMoney(group.income) }}</text>
          </view>
        </view>

        <view class="day-list">
          <uni-swipe-action ref="swipeActionRefs">
            <view v-for="entry in group.items" :key="entry.id" class="entry-swipe-wrap">
              <uni-swipe-action-item
                :right-options="canSwipeDelete(entry) ? swipeOptions : []"
                :show="String(swipeOpenId) === String(entry.id) ? 'right' : 'none'"
                @change="onSwipeItemChange($event, entry)"
                @click="handleSwipeClick($event, entry)"
              >
                <view
                  class="entry-row"
                  :class="{ checked: selectMode && isSelected(entry.id) }"
                  @tap="onEntryTap(entry)"
                >
                  <view v-if="selectMode" class="check-box" :class="{ on: isSelected(entry.id) }">
                    {{ isSelected(entry.id) ? "✓" : "" }}
                  </view>
                  <CategoryIcon
                    :category-key="entry.categoryKey"
                    :parent-key="entry.parentCategoryKey || ''"
                    :categories="[...allCategories, ...allGroups]"
                    :size="72"
                    :icon-size="36"
                    radius="22rpx"
                  />
                  <view class="entry-main">
                    <view class="entry-top-line">
                      <text class="entry-title">{{ entry.title }}</text>
                      <view class="entry-amt-col">
                        <text
                          class="entry-amount"
                          :class="[entry.type === 'INCOME' ? 'income' : 'expense', { 'is-excluded': entry.excludeFromSummary }]"
                        >
                          {{ entry.type === "INCOME" ? "+" : "-" }}¥{{ formatMoney(entryDisplayAmount(entry)) }}
                        </text>
                        <text v-if="showOriginalReceiptHint(entry)" class="entry-orig-sub">
                          总账 ¥{{ formatMoney(entry.amount) }}
                        </text>
                      </view>
                    </view>
                    <view class="entry-meta-line">
                      <view class="entry-tags">
                        <text v-if="!isPersonalBook && entry.recorderName" class="tag-recorder">
                          {{ (!entry.walletId && entry.splitShares?.length) ? `${entry.recorderName}垫付` : entry.recorderName }}
                        </text>
                        <view
                          v-if="entry.walletId && entry.walletName"
                          class="tag-wallet"
                          @tap.stop="openWalletDetail(entry.walletId)"
                        >
                          <AppIcon name="wallet-purse" color="#d64580" :size="20" :stroke-width="1.9" />
                          <text>{{ entry.walletName }}{{ entry.walletCategoryName ? ` · ${entry.walletCategoryName}` : "" }}支付 ›</text>
                        </view>
                        <text
                          v-if="entry.walletWishTitle"
                          class="tag-wallet-wish"
                          :class="{ borrow: entry.walletWishEffect === 'BORROW' }"
                        >{{ entry.walletWishEffect === "BORROW" ? `挪用 · ${entry.walletWishTitle}` : `✨ ${entry.walletWishTitle}` }}</text>
                        <text class="tag-cat">{{ entry.categoryName }}</text>
                        <text class="tag-pay">{{ entry.paymentMethod }}</text>
                        <text v-if="entry.excludeFromSummary" class="tag-exclude">不计收支</text>
                        <text v-else-if="entry.excludeFromBudget" class="tag-exclude">不计预算</text>
                        <view v-if="entry.sourceType === 'VOICE'" class="tag-ai">
                          <AppIcon name="mic" color="#d64580" :size="20" />
                          <text>语音</text>
                        </view>
                        <view v-else-if="entry.sourceType === 'TEXT'" class="tag-ai">
                          <AppIcon name="sparkles" color="#d64580" :size="20" />
                          <text>速记</text>
                        </view>
                        <text
                          v-if="entry.linkedBillId || entry.splitShares?.length"
                          class="tag-split clickable"
                          @tap.stop="openLinkedBillDetail(entry)"
                        >{{ formatEntrySplitTag(entry) }} ›</text>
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

      <view v-if="remainingEntryCount > 0" class="load-more-bar" @tap="loadMoreEntries">
        <text>{{ loadingMoreEntries ? "正在加载更多流水…" : `上滑自动加载更多（剩余 ${remainingEntryCount} 笔）` }}</text>
      </view>
      <view
        v-else-if="(ledger.entries || []).length > ENTRY_PAGE_STEP"
        class="load-more-end"
      >
        <text>已展示全部 {{ ledger.entries.length }} 笔流水</text>
      </view>
    </view>

    <!-- 批量整理底部操作条（双行防拥挤：上行全选+汇总，下行删除/去分账/转入账本） -->
    <view v-if="selectMode" class="bottom-dock select-dock">
      <view class="select-dock-top">
        <view
          class="select-all-trigger"
          :class="{ disabled: !selectableEntryIds.length }"
          @tap="toggleSelectAll"
        >
          <view class="check-box select-all-box" :class="{ on: isAllSelected }">
            {{ isAllSelected ? "✓" : "" }}
          </view>
          <text class="select-all-label">全选</text>
        </view>
        <view class="select-summary-inline">
          <text class="select-count">已选 {{ selectedIds.length }} 笔</text>
          <text class="select-total">¥{{ formatMoney(selectedTotalAmount) }}</text>
        </view>
      </view>
      <view class="select-dock-actions">
        <view
          class="dock-danger-btn"
          :class="{ disabled: selectedIds.length === 0 || deletingBatch }"
          @tap="batchDeleteSelectedEntries"
        >
          <AppIcon name="trash" color="#e11d48" :size="26" />
          <text>删除</text>
        </view>
        <button
          class="dock-secondary-btn"
          :disabled="selectedExpenseEntries.length === 0"
          @tap="splitSelectedEntries"
        >
          去分账
        </button>
        <button
          class="dock-primary-btn"
          :disabled="selectedIds.length === 0"
          @tap="openTransferModal"
        >
          转入账本
        </button>
      </view>
    </view>

    <!-- 常规底部悬浮语音/文字速记栏 -->
    <view v-else class="bottom-dock">
      <view
        v-if="showDockTextTip"
        class="dock-text-tip"
        @tap="focusTextQuickInput"
      >
        <text class="dock-text-tip-copy">不方便说话？点此打字一句记多笔</text>
        <text class="dock-text-tip-close" @tap.stop="dismissCurrentNudge('dock_text_tip')">✕</text>
      </view>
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
        <AppIcon name="mic" :color="isRecording ? '#ffffff' : theme.accentText" :size="32" />
        <text class="voice-hold-text">
          {{ isRecording ? `正在听你说… ${recordSeconds}s（松开识别）` : "按住说话 · 语音速记" }}
        </text>
      </view>

      <view v-else class="text-input-wrap">
        <input
          v-model="aiTextInput"
          class="ai-text-input"
          placeholder="记/改账，如：买苹果25"
          placeholder-class="ai-text-placeholder"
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

    <!-- 一点即记 6 秒结果反馈条 -->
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

    <!-- 正向保存反馈条（连续记账天数 + 预算余量） -->
    <view v-else-if="saveFeedbackVisible && saveFeedbackText" class="undo-toast-bar save-feedback-bar" @tap="hideSaveFeedback">
      <view class="save-feedback-left">
        <AppIcon name="sparkles" color="#ff9ab8" :size="26" />
        <text class="undo-toast-text">{{ saveFeedbackText }}</text>
      </view>
      <text v-if="!hasMonthlyBudget && ledger.entryCount >= 3" class="save-feedback-cta" @tap.stop="openBudgetFromFeedback">设预算</text>
    </view>

    <!-- 左滑「不计入」底部单选弹窗（适配全站浅/暗夜主题，一步点选即刻生效） -->
    <view v-if="excludeSheetVisible && excludeSheetEntry" class="exclude-sheet-mask" @touchmove.stop.prevent>
      <view class="exclude-sheet-backdrop" @tap="closeExcludeSheet"></view>
      <view class="exclude-sheet">
        <view class="exclude-sheet-head">
          <view class="exclude-sheet-head-copy">
            <text class="exclude-sheet-title">统计方式</text>
            <text class="exclude-sheet-sub">
              {{ excludeSheetEntry.title || excludeSheetEntry.categoryName }} ·
              {{ excludeSheetEntry.type === "INCOME" ? "+" : "-" }}¥{{ formatMoney(entryDisplayAmount(excludeSheetEntry)) }}
            </text>
          </view>
          <text class="exclude-sheet-close" @tap="closeExcludeSheet">✕</text>
        </view>
        <view class="exclude-sheet-opts">
          <view
            v-for="opt in excludeSheetOptions"
            :key="opt.key"
            class="exclude-opt-row"
            :class="{ active: currentExcludeMode === opt.key, disabled: excludeSheetSaving }"
            @tap="applyExcludeMode(opt.key)"
          >
            <view class="exclude-opt-copy">
              <text class="exclude-opt-title">{{ opt.title }}</text>
              <text class="exclude-opt-desc">{{ opt.desc }}</text>
            </view>
            <view class="exclude-opt-check" :class="{ on: currentExcludeMode === opt.key }">
              <text v-if="currentExcludeMode === opt.key">✓</text>
            </view>
          </view>
        </view>
        <view class="exclude-sheet-cancel" @tap="closeExcludeSheet">
          <text>取消</text>
        </view>
      </view>
    </view>

    <!-- 拆分后的 11 个独立弹窗子组件（关闭时不挂载，显著降低 setData 体积） -->
    <LedgerAiDraftSheet
      v-if="draftModalVisible"
      ref="draftSheetRef"
      :visible="draftModalVisible"
      :transcript="draftTranscript"
      :summary="draftSummary"
      :initial-drafts="initialDrafts"
      :books="books"
      :active-book-id="activeBookId"
      :today-i-s-o="todayISO"
      :expense-categories="expenseCategories"
      :income-categories="incomeCategories"
      :expense-groups="expenseGroups"
      :income-groups="incomeGroups"
      :payment-methods="paymentMethods"
      :wallets="wallets"
      :wallet-privacy-hidden="walletPrivacyHidden"
      @close="draftModalVisible = false"
      @saved="onDraftsSaved"
      @voice-append-start="startDraftVoiceAppend"
      @voice-end="handleVoiceEnd"
      @voice-cancel="handleVoiceCancel"
    />

    <LedgerAiUpdateSheet
      v-if="updateModalVisible"
      :visible="updateModalVisible"
      :transcript="updateTranscript"
      :summary="updateSummary"
      :initial-proposals="updateProposals"
      :today-i-s-o="todayISO"
      :expense-categories="expenseCategories"
      :income-categories="incomeCategories"
      :expense-groups="expenseGroups"
      :income-groups="incomeGroups"
      :payment-methods="paymentMethods"
      @close="updateModalVisible = false"
      @saved="onUpdatesSaved"
    />

    <LedgerManualSheet
      v-if="manualModalVisible"
      ref="manualSheetRef"
      :visible="manualModalVisible"
      :entry="editingEntryObj"
      :focus-amount="manualFocusAmount"
      :books="books"
      :active-book-id="activeBookId"
      :selected-date="selectedDate"
      :year="year"
      :month="month"
      :today-i-s-o="todayISO"
      :expense-categories="expenseCategories"
      :income-categories="incomeCategories"
      :expense-groups="expenseGroups"
      :income-groups="incomeGroups"
      :payment-methods="paymentMethods"
      :wallets="wallets"
      :wallet-privacy-hidden="walletPrivacyHidden"
      :is-recording="isRecording"
      :manual-voice-editing="manualVoiceEditing"
      :record-seconds="recordSeconds"
      @close="closeManualModal"
      @saved="onManualSaved"
      @deleted="onManualDeleted"
      @open-custom-cat="openCustomCategoryModal"
      @open-exclude="openExcludeSheet"
      @voice-edit-start="startManualVoiceEdit"
      @voice-end="handleVoiceEnd"
      @voice-cancel="handleVoiceCancel"
    />

    <LedgerBookSheet
      v-if="bookModalVisible"
      :visible="bookModalVisible"
      :books="books"
      :current-book="currentBook"
      :calculators="calculators"
      :initial-create-mode="bookModalCreateMode"
      :allow-create="canCreateSharedBook"
      :quick-invite-link="quickInviteLink"
      :creating-invite="creatingQuickInvite"
      :draft-avatar="newBookAvatarDraft"
      @close="closeBookModal"
      @switch="switchBook"
      @created="onBookCreated"
      @manage="goManageBook"
      @cover="openBookCoverActions"
      @avatar="openBookAvatarActions"
      @pick-draft-avatar="pickNewBookAvatar"
      @clear-draft-avatar="clearNewBookAvatar"
      @open-account="openAccountFromModal"
      @open-theme="openThemeFromModal"
      @request-calculators="loadCalculatorsSilent"
      @create-invite="generateQuickBookInvite"
    />

    <LedgerSettlementSheet
      v-if="settlementModalVisible"
      :visible="settlementModalVisible"
      :book="currentBook"
      :year="year"
      :month="month"
      :aa-settlement="aaSettlement"
      :month-entries="settlementMonthEntries"
      :calculators="calculators"
      @close="settlementModalVisible = false"
      @updated-aa="(val) => (aaSettlement = val)"
      @export-poster="exportAaPoster"
      @enter-select="enterSelectModeFromSettlement"
      @confirm-split="confirmMonthlySettlement"
      @create-ai="createCalculatorWithAiFromSettle"
    />

    <LedgerBudgetSheet
      v-if="budgetModalVisible"
      :visible="budgetModalVisible"
      :book-id="activeBookId"
      :book-name="currentBook?.name || '个人账本'"
      :budget="ledger.budget"
      :expense-groups="expenseGroups"
      :all-categories="allCategories"
      :all-groups="allGroups"
      @close="budgetModalVisible = false"
      @saved="onBudgetSaved"
    />

    <LedgerReminderSheet
      v-if="reminderModalVisible"
      :visible="reminderModalVisible"
      :preferences="reminderPrefs"
      @close="reminderModalVisible = false"
      @updated="onReminderUpdated"
    />

    <LedgerTemplateSheet
      v-if="templateModalVisible"
      :visible="templateModalVisible"
      :book-id="activeBookId"
      :is-personal-book="isPersonalBook"
      :year="year"
      :month="month"
      :is-current-month="isCurrentMonth"
      :today-i-s-o="todayISO"
      :templates="templates"
      :expense-categories="expenseCategories"
      :income-categories="incomeCategories"
      :expense-groups="expenseGroups"
      :income-groups="incomeGroups"
      :payment-methods="paymentMethods"
      :initial-preselect-pending="templatePreselectPending"
      :initial-create-mode="templateStartCreate"
      @close="templateModalVisible = false"
      @refresh-templates="onTemplatesChanged"
      @applied="onTemplatesApplied"
    />

    <LedgerCustomCategorySheet
      v-if="customCatModalVisible"
      :visible="customCatModalVisible"
      :book-id="activeBookId"
      :initial-type="customCatInit.type"
      :initial-parent-key="customCatInit.parentKey"
      :initial-level="customCatInit.level"
      :expense-categories="expenseCategories"
      :income-categories="incomeCategories"
      :expense-groups="expenseGroups"
      :income-groups="incomeGroups"
      @close="customCatModalVisible = false"
      @created="onCustomCategoryCreated"
      @deleted="loadCategories"
    />

    <LedgerExportSheet
      v-if="exportModalVisible"
      :visible="exportModalVisible"
      :book-name="currentBook?.name || '个人账本'"
      :year="year"
      :month="month"
      @close="exportModalVisible = false"
      @export-excel="handleExportExcel"
      @generate-poster="handleGenerateMonthPoster"
    />

    <LedgerLinkedBillSheet
      v-if="linkedBillModalVisible"
      :visible="linkedBillModalVisible"
      :entry="linkedBillEntry"
      :loading="linkedBillLoading"
      :error="linkedBillError"
      :detail="linkedBillDetail"
      @close="linkedBillModalVisible = false"
      @view-bill-list="goToLinkedBillList"
    />

    <LedgerSplitPickerSheet
      v-if="splitModalVisible"
      :visible="splitModalVisible"
      :entries="pendingSplitEntries"
      :calculators="calculators"
      :default-calculator-id="currentBook?.defaultCalculatorId ?? null"
      @close="splitModalVisible = false"
      @pick="goSplitWithCalculator"
      @create-ai="createCalculatorWithAi"
    />

    <LedgerTransferSheet
      v-if="transferModalVisible"
      :visible="transferModalVisible"
      :source-book="currentBook"
      :books="books"
      :entry-ids="selectedIds"
      @close="transferModalVisible = false"
      @completed="onTransferCompleted"
    />

    <NoSpendCheckinModal
      :visible="noSpendModal.visible"
      :date="noSpendModal.date"
      :is-makeup="noSpendModal.isMakeup"
      :newly-created="noSpendModal.newlyCreated"
      :streak-days="noSpendModal.streakDays"
      :ledger-days-count="noSpendModal.ledgerDaysCount"
      :month-no-spend-days="noSpendModal.monthNoSpendDays"
      :reason-tag="noSpendModal.reasonTag"
      :undo-loading="noSpendModal.undoLoading"
      @close="noSpendModal.visible = false"
      @select-reason="handleNoSpendReasonUpdate"
      @undo="handleNoSpendUndo"
    />

    <!-- 离屏海报画布（用于生成月报与 AA 对账单长图） -->
    <canvas
      canvas-id="ledgerPosterCanvas"
      class="offscreen-canvas"
      :style="{ width: '360px', height: '900px' }"
    ></canvas>

    <!-- 录音中悬浮指示层（置于全部弹窗之后且 z-index 最高） -->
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
import { onReachBottom, onShareAppMessage, onShareTimeline, onShow } from "@dcloudio/uni-app";
import dayjs from "dayjs";
import api from "@/api/costSharingApi.js";
import AppAvatar from "@/components/AppAvatar/AppAvatar.vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import CategoryIcon from "@/components/CategoryIcon/CategoryIcon.vue";
import { hydrateCategorySkinFromAccount } from "@/utils/categorySkin.js";
import BookAvatar from "@/components/BookAvatar/BookAvatar.vue";
import NoSpendCheckinModal from "@/components/NoSpendCheckinModal/index.vue";
import LedgerAiDraftSheet from "./components/LedgerAiDraftSheet.vue";
import LedgerAiUpdateSheet from "./components/LedgerAiUpdateSheet.vue";
import LedgerBookSheet from "./components/LedgerBookSheet.vue";
import {
  chooseCardBackground,
  deleteFromCloud,
  resolveCloudImageUrl,
  uploadImageWithCompress,
} from "@/utils/uploadImage.js";
import { hydrateThemeFromAccount, resolveBadgeBg, useAppTheme } from "@/utils/theme.js";
import { useRealWeChatUser } from "@/utils/clientEnv.js";
import { consumePendingLedgerAction, getStoredHomeLayout } from "@/utils/homeLayout.js";
import {
  getNoSpendDateEligibility,
  getNoSpendReasonLabel,
  resolveThemeCheckinPersona,
} from "@/utils/noSpendCheckin.js";
import { useScrollCenter } from "@/utils/scrollCenter.js";

const { theme, themeKey, activeSavedThemeId, isDarkTheme, themeClass, themeStyle, syncChrome } = useAppTheme();
const { canCreateSharedBook, refreshClientEnv } = useRealWeChatUser();
const {
  scrollLeft: memberFilterScrollLeft,
  onScroll: onMemberFilterScroll,
  centerById: centerLedgerMemberChip,
} = useScrollCenter(".member-filter-scroll");
import LedgerBudgetSheet from "./components/LedgerBudgetSheet.vue";
import LedgerReminderSheet from "./components/LedgerReminderSheet.vue";
import LedgerCustomCategorySheet from "./components/LedgerCustomCategorySheet.vue";
import LedgerExportSheet from "./components/LedgerExportSheet.vue";
import LedgerLinkedBillSheet from "./components/LedgerLinkedBillSheet.vue";
import LedgerManualSheet from "./components/LedgerManualSheet.vue";
import LedgerSettlementSheet from "./components/LedgerSettlementSheet.vue";
import LedgerSplitPickerSheet from "./components/LedgerSplitPickerSheet.vue";
import LedgerTemplateSheet from "./components/LedgerTemplateSheet.vue";
import LedgerTransferSheet from "./components/LedgerTransferSheet.vue";
import { getBookVisual, getCategoryVisual, getWalletVisual } from "@/utils/icons.js";
import { navigationLayout } from "@/utils/navigation.js";
import {
  DEFAULT_EXPENSE_CATEGORIES,
  DEFAULT_EXPENSE_GROUPS,
  DEFAULT_INCOME_CATEGORIES,
  DEFAULT_INCOME_GROUPS,
  DEFAULT_PAYMENT_METHODS,
  EMPTY_STATE_QUICK_SAMPLES,
  budgetStatusColor,
  buildCalendarGrid,
  buildCategoryTree,
  buildSaveFeedbackMessage,
  buildSplitPrefill,
  computeAaSettlement,
  computeLedgerStreak,
  dismissNudge,
  exportExcelFile,
  formatCompactMoney,
  formatDateISO,
  formatMaskedMoney,
  formatMoney,
  groupEntriesByDate,
  isNudgeDismissed,
  isSummaryPrivacyHidden,
  isWalletPrivacyHidden,
  pad2,
  recordLedgerSaveMilestone,
  resolveActiveLedgerBook,
  resolveCategoryParentKey,
  getLocalTodayISO,
  resolveDayRollover,
  savePendingSplitTransfer,
  selectMonthlySettlementEntries,
  setActiveLedgerBookId,
  setSummaryPrivacyHidden,
  setWalletPrivacyHidden,
} from "@/utils/ledger.js";
import { generateAaSettlementPoster, generateMonthlyReportPoster } from "@/utils/ledgerPoster.js";
import { VOICE_MAX_SECONDS, VOICE_WARNING_SECONDS, createVoiceRecorder } from "@/utils/voiceRecorder.js";
import { trackEvent } from "@/utils/analytics.js";
import { buildInviteSharePath } from "@/utils/referral.js";
import {
  DEFAULT_DAILY_TEMPLATE_ID,
  DEFAULT_PARTNER_TEMPLATE_ID,
  countAcceptedTemplates,
  createDefaultReminderPrefs,
  requestWechatSubscribe,
} from "@/utils/reminders.js";

const pageInstance = getCurrentInstance();
const ENTRY_PAGE_STEP = 40;

const statusBarHeight = ref(20);
const navHeight = ref(44);
const rightInset = ref(100);
const todayISO = ref(getLocalTodayISO());

const year = ref(dayjs().year());
const month = ref(dayjs().month() + 1);
const isCurrentMonth = computed(() => {
  const [ty, tm] = String(todayISO.value || "").split("-").map(Number);
  return year.value === ty && month.value === tm;
});

const syncTodayState = () => {
  const rolled = resolveDayRollover({
    previousTodayISO: todayISO.value,
    currentYear: year.value,
    currentMonth: month.value,
    selectedDate: selectedDate.value,
  });
  todayISO.value = rolled.todayISO;
  if (rolled.changedDay) {
    year.value = rolled.year;
    month.value = rolled.month;
    selectedDate.value = rolled.selectedDate;
  }
  return rolled.todayISO;
};
const viewMode = ref("list");
const filterType = ref("");
const selectedDate = ref("");
const selectedMemberId = ref(null);
const memberViewMode = ref("BORNE");
const searchBarOpen = ref(false);
const searchKeyword = ref("");
const filterCategoryKey = ref("");
const catFilterScrollLeft = ref(0);
let actualCatScrollLeft = 0;
let searchDebounceTimer = null;
const loaded = ref(false);
const loadError = ref("");
const visibleEntryLimit = ref(ENTRY_PAGE_STEP);
const loadingMoreEntries = ref(false);

// 独立隐私小眼睛 & 攒钱荷包状态
const summaryPrivacyHidden = ref(isSummaryPrivacyHidden());
const walletPrivacyHidden = ref(isWalletPrivacyHidden());
const wallets = ref([]);
const walletTotalBalance = ref(0);
const focusedWalletId = ref(null);
const walletScrollLeft = ref(0);
let actualWalletScrollLeft = 0;

const walletVisual = (w) => getWalletVisual(w?.icon, w?.color);

const toggleSummaryPrivacy = () => {
  summaryPrivacyHidden.value = setSummaryPrivacyHidden(!summaryPrivacyHidden.value);
};

const toggleWalletPrivacy = () => {
  walletPrivacyHidden.value = setWalletPrivacyHidden(!walletPrivacyHidden.value);
};

const onWalletScroll = (e) => {
  actualWalletScrollLeft = Number(e?.detail?.scrollLeft || 0);
};

const scrollWalletPillToCenter = (selectorId) => {
  nextTick(() => {
    try {
      const query = uni.createSelectorQuery().in(pageInstance?.proxy);
      query.select(".emb-w-scroll").boundingClientRect();
      query.select(".emb-w-scroll").scrollOffset();
      query.select(`#${selectorId}`).boundingClientRect();
      query.exec((res) => {
        const scrollRect = res?.[0];
        const scrollOffset = res?.[1];
        const itemRect = res?.[2];
        if (!scrollRect || !itemRect) return;
        const currentLeft = scrollOffset?.scrollLeft ?? actualWalletScrollLeft;
        const itemCenter = currentLeft + (itemRect.left - scrollRect.left) + itemRect.width / 2;
        const targetLeft = Math.max(0, Math.round(itemCenter - scrollRect.width / 2));
        if (targetLeft === walletScrollLeft.value) {
          walletScrollLeft.value = Math.max(0, Math.round(currentLeft));
          nextTick(() => {
            walletScrollLeft.value = targetLeft;
          });
        } else {
          walletScrollLeft.value = targetLeft;
        }
      });
    } catch (_) {}
  });
};

const loadWalletsSilent = async () => {
  if (activeBookId.value == null) return;
  try {
    const res = await api.ledger.wallets({ bookId: activeBookId.value });
    wallets.value = Array.isArray(res?.wallets) ? res.wallets : [];
    walletTotalBalance.value = Number(res?.totalBalance || 0);
    if (wallets.value.length && !wallets.value.some((w) => String(w.id) === String(focusedWalletId.value))) {
      focusedWalletId.value = wallets.value[0].id;
    } else if (!wallets.value.length) {
      focusedWalletId.value = null;
    }
  } catch (_) {}
};

const openWalletDetail = (walletId, extraAction = "") => {
  if (!walletId) return;
  const actionQuery = extraAction ? `&action=${encodeURIComponent(extraAction)}` : "";
  uni.navigateTo({
    url: `/subpackages/manage/wallet/detail?id=${walletId}&year=${year.value}&month=${month.value}${actionQuery}`,
  });
};

const onWalletPillTap = (w, idx) => {
  if (!w?.id) return;
  focusedWalletId.value = w.id;
  scrollWalletPillToCenter(`wallet-pill-${idx}`);
  setTimeout(() => {
    openWalletDetail(w.id);
  }, 110);
};

const openCreateWallet = () => {
  const bId = activeBookId.value != null ? activeBookId.value : "";
  uni.navigateTo({
    url: `/subpackages/manage/wallet/detail?mode=create&bookId=${bId}&year=${year.value}&month=${month.value}`,
  });
};

const openQuickSurplusDeposit = () => {
  if (!wallets.value.length) {
    openCreateWallet();
    return;
  }
  const target =
    wallets.value.find((w) => String(w.id) === String(focusedWalletId.value)) || wallets.value[0];
  openWalletDetail(target.id, "deposit");
};

const openCompactWalletEntry = () => {
  if (!wallets.value.length) {
    openCreateWallet();
    return;
  }
  const target =
    wallets.value.find((w) => String(w.id) === String(focusedWalletId.value)) || wallets.value[0];
  openWalletDetail(target.id);
};

// 当前账号与多账本状态
const currentAccount = ref(null);
const books = ref([]);
const activeBookId = ref(null);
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
  noSpendCheckins: [],
  streakDays: 0,
  ledgerDaysCount: 0,
  todayNoSpendCheckedIn: false,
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
const selectedMemberStat = computed(() => {
  if (selectedMemberId.value === null) return null;
  return (ledger.value.memberStats || []).find(
    (m) => String(m.accountId) === String(selectedMemberId.value)
  ) || null;
});
const hasCustomSplitSettlement = computed(() =>
  (ledger.value.memberStats || []).some(
    (m) => m?.hasSplitShares || (m?.paidExpense != null && Math.abs(Number(m.paidExpense) - Number(m.expense || 0)) >= 0.01)
  )
);
const splitSettlementSummaryText = computed(() => {
  if (!hasCustomSplitSettlement.value || isPersonalBook.value) return "";
  const settlement = computeAaSettlement(ledger.value.memberStats || []);
  if (!settlement?.transfers?.length) {
    return "已按分账更新成员实担份额，当前收支已平";
  }
  const first = settlement.transfers[0];
  return settlement.transfers.length === 1
    ? `分账平账指引：${first.fromName} → ${first.toName} ¥${formatMoney(first.amount)}`
    : `分账平账指引：${first.fromName} → ${first.toName} 等 ${settlement.transfers.length} 笔`;
});

const entryDisplayAmount = (entry) => {
  if (!entry) return 0;
  if (entry.type === "INCOME") return Number(entry.amount || 0);
  if (entry.effectiveAmount != null && Number.isFinite(Number(entry.effectiveAmount))) {
    return Number(entry.effectiveAmount);
  }
  return Number(entry.amount || 0);
};

const showOriginalReceiptHint = (entry) => {
  if (!entry || entry.type === "INCOME") return false;
  const disp = entryDisplayAmount(entry);
  const orig = Number(entry.amount || 0);
  return Math.abs(disp - orig) >= 0.01;
};

const formatEntrySplitTag = (entry) => {
  if (!entry) return "已分账";
  if (selectedMemberId.value == null && !isPersonalBook.value && entry.splitShares?.length && entry.myShareAmount != null) {
    const myAmt = Number(entry.myShareAmount || 0);
    return myAmt > 0 ? `已分账 · 我担¥${formatMoney(myAmt)}` : "已分账 · 我免摊";
  }
  if (entry.splitFeeName) {
    return `已分账 · ${entry.splitFeeName}`;
  }
  return `已分账${entry.linkedCalculatorName ? ` · ${entry.linkedCalculatorName}` : ""}`;
};

const expenseCategories = ref([...DEFAULT_EXPENSE_CATEGORIES]);
const incomeCategories = ref([...DEFAULT_INCOME_CATEGORIES]);
const expenseGroups = ref([...DEFAULT_EXPENSE_GROUPS]);
const incomeGroups = ref([...DEFAULT_INCOME_GROUPS]);
const paymentMethods = ref([...DEFAULT_PAYMENT_METHODS]);

const weekdayLabels = ["一", "二", "三", "四", "五", "六", "日"];
const typeFilterOptions = [
  { label: "全部", value: "" },
  { label: "支出", value: "EXPENSE" },
  { label: "收入", value: "INCOME" },
];

const pickerMonthValue = computed(() => `${year.value}-${pad2(month.value)}`);
const calendarCells = computed(() =>
  buildCalendarGrid(
    year.value,
    month.value,
    ledger.value.dailySummaries,
    todayISO.value,
    ledger.value.noSpendCheckins || []
  )
);
const noSpendCheckinMap = computed(() => {
  const m = new Map();
  for (const item of ledger.value?.noSpendCheckins || []) {
    if (item?.date) m.set(String(item.date), item);
  }
  return m;
});
const monthNoSpendCount = computed(() => noSpendCheckinMap.value.size);
const todaySummary = computed(() =>
  (ledger.value?.dailySummaries || []).find((d) => String(d?.date || "") === todayISO.value) || null
);
const todayHasExpense = computed(() => Number(todaySummary.value?.expense || 0) > 0);
const todayNoSpendCheckin = computed(() => {
  const hit = noSpendCheckinMap.value.get(todayISO.value);
  if (hit) return hit;
  if (ledger.value?.todayNoSpendCheckedIn) {
    return { date: todayISO.value, reasonTag: "" };
  }
  return null;
});
const todayNoSpendReasonText = computed(() => getNoSpendReasonLabel(todayNoSpendCheckin.value?.reasonTag));
const showTodayNoSpendBanner = computed(() =>
  loaded.value &&
  !loadError.value &&
  !selectMode.value &&
  viewMode.value === "list" &&
  !selectedDate.value &&
  isCurrentMonth.value &&
  !hasActiveSearchFilter.value &&
  !filterType.value &&
  selectedMemberId.value === null &&
  (Boolean(todayNoSpendCheckin.value) || !todayHasExpense.value)
);
const selectedDateCheckin = computed(() =>
  selectedDate.value ? noSpendCheckinMap.value.get(selectedDate.value) || null : null
);
const selectedDateCheckinReasonText = computed(() =>
  getNoSpendReasonLabel(selectedDateCheckin.value?.reasonTag)
);
const selectedDateHasExpense = computed(() => {
  if (!selectedDate.value) return false;
  const sum = (ledger.value?.dailySummaries || []).find((d) => String(d?.date || "") === selectedDate.value);
  return Number(sum?.expense || 0) > 0;
});
const canCheckinSelectedDate = computed(() => {
  if (!selectedDate.value || selectedDateCheckin.value || selectedDateHasExpense.value) return false;
  return getNoSpendDateEligibility(selectedDate.value, todayISO.value).eligible;
});
const ledgerBannerPersona = computed(() => {
  let fabImg = "";
  try {
    fabImg = String(getStoredHomeLayout()?.fabImage || "").trim();
  } catch (_) {}
  return resolveThemeCheckinPersona({
    themeKey: themeKey.value,
    activeSavedId: activeSavedThemeId.value,
    fabImageUrl: fabImg,
    themeName: theme.value?.name || "",
    streakDays: ledgerStreak.value.streakDays,
    monthNoSpendDays: monthNoSpendCount.value,
  });
});

const noSpendModal = ref({
  visible: false,
  date: "",
  isMakeup: false,
  newlyCreated: true,
  streakDays: 0,
  ledgerDaysCount: 0,
  monthNoSpendDays: 1,
  reasonTag: "",
  undoLoading: false,
});
const noSpendSubmitting = ref(false);

const triggerNoSpendCheckin = async (dateStr = "") => {
  if (noSpendSubmitting.value) return;
  const currentToday = syncTodayState();
  const targetDate = dateStr || currentToday;
  const elig = getNoSpendDateEligibility(targetDate, currentToday);
  if (!elig.eligible) {
    uni.showToast({ title: elig.reason || "该日期不支持无消费打卡", icon: "none" });
    return;
  }
  noSpendSubmitting.value = true;
  try {
    const bookId = activeBookId.value ?? ledger.value?.bookId ?? null;
    const res = await api.ledger.checkinNoSpend({ date: targetDate, bookId });
    try { uni.vibrateShort({ type: "medium" }); } catch (_) {}
    await loadMonthData();
    noSpendModal.value = {
      visible: true,
      date: res?.date || targetDate,
      isMakeup: targetDate !== currentToday,
      newlyCreated: Boolean(res?.newlyCreated ?? true),
      streakDays: Number(res?.streakDays || ledger.value?.streakDays || 1),
      ledgerDaysCount: Number(res?.ledgerDaysCount || ledger.value?.ledgerDaysCount || 1),
      monthNoSpendDays: Math.max(1, Number(res?.monthNoSpendDays || monthNoSpendCount.value || 1)),
      reasonTag: res?.reasonTag || "",
      undoLoading: false,
    };
  } catch (_) {
  } finally {
    noSpendSubmitting.value = false;
  }
};

const openNoSpendModalForDate = (dateStr = "") => {
  const currentToday = syncTodayState();
  const targetDate = dateStr || currentToday;
  const hit = noSpendCheckinMap.value.get(targetDate);
  noSpendModal.value = {
    visible: true,
    date: targetDate,
    isMakeup: targetDate !== currentToday,
    newlyCreated: false,
    streakDays: Number(ledger.value?.streakDays || ledgerStreak.value.streakDays || 1),
    ledgerDaysCount: Number(ledger.value?.ledgerDaysCount || 1),
    monthNoSpendDays: Math.max(1, monthNoSpendCount.value || 1),
    reasonTag: hit?.reasonTag || "",
    undoLoading: false,
  };
};

const handleNoSpendReasonUpdate = async ({ date, reasonTag }) => {
  try {
    const currentToday = syncTodayState();
    const bookId = activeBookId.value ?? ledger.value?.bookId ?? null;
    const res = await api.ledger.checkinNoSpend({ date: date || currentToday, reasonTag: reasonTag || "", bookId });
    noSpendModal.value.reasonTag = res?.reasonTag || "";
    await loadMonthData();
  } catch (_) {}
};

const handleNoSpendUndo = async ({ date }) => {
  if (noSpendModal.value.undoLoading) return;
  noSpendModal.value.undoLoading = true;
  try {
    const currentToday = syncTodayState();
    const bookId = activeBookId.value ?? ledger.value?.bookId ?? null;
    await api.ledger.cancelNoSpendCheckin(date || currentToday, bookId);
    noSpendModal.value.visible = false;
    await loadMonthData();
    uni.showToast({ title: "已撤销无消费标记", icon: "none" });
  } catch (_) {
  } finally {
    noSpendModal.value.undoLoading = false;
  }
};
const visibleEntries = computed(() => (ledger.value.entries || []).slice(0, visibleEntryLimit.value));
const remainingEntryCount = computed(() =>
  Math.max(0, (ledger.value.entries || []).length - visibleEntryLimit.value)
);
const groupedEntries = computed(() => groupEntriesByDate(visibleEntries.value, todayISO.value));

const loadMoreEntries = () => {
  if (loadingMoreEntries.value || remainingEntryCount.value <= 0) return;
  loadingMoreEntries.value = true;
  visibleEntryLimit.value += ENTRY_PAGE_STEP;
  nextTick(() => {
    loadingMoreEntries.value = false;
  });
};

// 弹窗开关与子组件引用
const draftSheetRef = ref(null);
const manualSheetRef = ref(null);
const draftModalVisible = ref(false);
const draftTranscript = ref("");
const draftSummary = ref("");
const initialDrafts = ref([]);

const updateModalVisible = ref(false);
const updateTranscript = ref("");
const updateSummary = ref("");
const updateProposals = ref([]);

const manualModalVisible = ref(false);
const editingEntryObj = ref(null);
const manualFocusAmount = ref(false);

const bookModalVisible = ref(false);
const bookModalCreateMode = ref(false);

const settlementModalVisible = ref(false);
const aaSettlement = ref(null);
const settlementMonthEntries = ref([]);

const budgetModalVisible = ref(false);
const reminderModalVisible = ref(false);
const reminderPrefs = ref(createDefaultReminderPrefs());
const reminderPrefsLoaded = ref(false);

const templateModalVisible = ref(false);
const templatePreselectPending = ref(false);
const templateStartCreate = ref(false);
const templates = ref([]);
const quickEntryTemplates = computed(() =>
  (templates.value || []).filter((t) => t && !t.recurring)
);

const customCatModalVisible = ref(false);
const customCatInit = ref({ type: "EXPENSE", parentKey: "", level: "CATEGORY" });

const exportModalVisible = ref(false);

const linkedBillModalVisible = ref(false);
const linkedBillLoading = ref(false);
const linkedBillError = ref("");
const linkedBillEntry = ref(null);
const linkedBillDetail = ref(null);

const selectMode = ref(false);
const selectedIds = ref([]);
const splitModalVisible = ref(false);
const transferModalVisible = ref(false);
const pendingSplitEntries = ref([]);
const calculators = ref([]);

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

// 撤销与一点即记反馈条
const undoBannerVisible = ref(false);
const lastDeletedEntry = ref(null);
let undoTimer = null;

const quickFeedbackVisible = ref(false);
const lastQuickEntry = ref(null);
const quickSubmittingId = ref(null);
let quickFeedbackTimer = null;

// P0/P1 留存激活与轻引导状态
const emptyQuickSamples = EMPTY_STATE_QUICK_SAMPLES;
const quickInviteLink = ref(null);
const creatingQuickInvite = ref(false);
const addMyMpTipVisible = ref(false);
let addMyMpTipTimer = null;
const saveFeedbackVisible = ref(false);
const saveFeedbackText = ref("");
let saveFeedbackTimer = null;
const dismissedNudgeState = ref({
  dock_text_tip: isNudgeDismissed("dock_text_tip"),
  solo_invite: false,
  budget_nudge: isNudgeDismissed("budget_nudge"),
  shared_split_nudge: isNudgeDismissed("shared_split_nudge"),
  reminder_nudge: isNudgeDismissed("reminder_nudge"),
});

const ledgerStreak = computed(() => {
  const local = computeLedgerStreak(
    ledger.value?.dailySummaries || [],
    todayISO.value,
    ledger.value?.noSpendCheckins || []
  );
  const serverStreak = Number(ledger.value?.streakDays || 0);
  return {
    streakDays: serverStreak > 0 ? serverStreak : local.streakDays,
    recordedToday: Boolean(ledger.value?.todayNoSpendCheckedIn || local.recordedToday),
  };
});
const hasReadyQuickInviteForCurrent = computed(() => {
  const link = quickInviteLink.value;
  if (!currentBook.value?.id || !link?.token) return false;
  return String(link.bookId) === String(currentBook.value.id) && Date.parse(link.expiresAt) > Date.now();
});
const unsplitSharedExpenseCount = computed(() =>
  (ledger.value?.entries || []).filter((e) => e && e.type === "EXPENSE" && !e.linkedBillId && !e.splitSynced && !e.splitShares?.length).length
);
const showSoloSharedInviteBanner = computed(() =>
  canCreateSharedBook.value &&
  loaded.value &&
  !selectMode.value &&
  !isPersonalBook.value &&
  currentBook.value &&
  Number(currentBook.value.memberCount || 1) <= 1 &&
  !dismissedNudgeState.value.solo_invite
);
const showBudgetNudgeBanner = computed(() =>
  loaded.value &&
  !selectMode.value &&
  isCurrentMonth.value &&
  !hasMonthlyBudget.value &&
  Number(ledger.value?.entryCount || 0) >= 3 &&
  !dismissedNudgeState.value.budget_nudge
);
const showSharedSplitNudgeBanner = computed(() =>
  loaded.value &&
  !selectMode.value &&
  !isPersonalBook.value &&
  unsplitSharedExpenseCount.value >= 3 &&
  !dismissedNudgeState.value.shared_split_nudge
);
const hasActiveReminder = computed(() =>
  (Boolean(reminderPrefs.value?.dailyReminderEnabled) && Number(reminderPrefs.value?.dailyQuota || 0) > 0) ||
  (Boolean(reminderPrefs.value?.partnerNotifyEnabled) && Number(reminderPrefs.value?.partnerQuota || 0) > 0)
);
const showReminderNudgeBanner = computed(() =>
  loaded.value &&
  reminderPrefsLoaded.value &&
  !selectMode.value &&
  !hasActiveReminder.value &&
  Number(ledger.value?.entryCount || 0) >= 2 &&
  !dismissedNudgeState.value.reminder_nudge
);
const showDockTextTip = computed(() =>
  loaded.value &&
  !selectMode.value &&
  inputMode.value === "voice" &&
  Number(ledger.value?.entryCount || 0) === 0 &&
  !dismissedNudgeState.value.dock_text_tip
);

const selectableEntryIds = computed(() =>
  (ledger.value.entries || []).map((e) => e.id)
);
const isAllSelected = computed(
  () =>
    selectableEntryIds.value.length > 0 &&
    selectableEntryIds.value.every((id) => selectedIds.value.includes(id))
);
const selectedEntries = computed(() => {
  const idSet = new Set(selectedIds.value);
  return (ledger.value.entries || []).filter((e) => idSet.has(e.id));
});
const selectedDeletableEntries = computed(() =>
  selectedEntries.value.filter((e) => e.canEdit !== false)
);
const selectedExpenseEntries = computed(() =>
  selectedEntries.value.filter((e) => e.type === "EXPENSE")
);
const selectedTotalAmount = computed(() =>
  selectedEntries.value.reduce((sum, e) => sum + entryDisplayAmount(e), 0)
);
const deletingBatch = ref(false);

const allCategories = computed(() => [...expenseCategories.value, ...incomeCategories.value]);
const allGroups = computed(() => [...expenseGroups.value, ...incomeGroups.value]);
function categoriesForType(type) {
  return type === "INCOME" ? incomeCategories.value : expenseCategories.value;
}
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
  return (
    hit?.parentKey ||
    resolveCategoryParentKey(hit?.type || "EXPENSE", filterCategoryKey.value, allCategories.value, allGroups.value)
  );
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

function catVisual(categoryKey) {
  const v = getCategoryVisual(categoryKey, [...allCategories.value, ...allGroups.value]);
  return { ...v, bg: resolveBadgeBg(v.color, v.bg, isDarkTheme.value) };
}
function bookVisual(book) {
  return getBookVisual(book?.icon, book?.personal !== false);
}
const isCurrentUser = (accountId) =>
  currentAccount.value?.id != null && String(currentAccount.value.id) === String(accountId);

const openBookMembers = () => {
  refreshClientEnv();
  if (!canCreateSharedBook.value || !currentBook.value?.id) return;
  uni.navigateTo({ url: `/subpackages/manage/ledgerMembers/index?bookId=${currentBook.value.id}` });
};
const goManageBook = (bookId) => {
  refreshClientEnv();
  bookModalVisible.value = false;
  if (!canCreateSharedBook.value || !bookId) return;
  uni.navigateTo({ url: `/subpackages/manage/ledgerMembers/index?bookId=${bookId}` });
};
const openAccountFromModal = () => {
  bookModalVisible.value = false;
  uni.switchTab({ url: "/pages/mine/index" });
};
const openThemeFromModal = () => {
  bookModalVisible.value = false;
  uni.navigateTo({ url: "/subpackages/manage/theme/index" });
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
  } catch (_) {}
};

const loadBooks = async () => {
  try {
    const needFetchAccount = !currentAccount.value;
    const [list, me] = await Promise.all([
      api.ledger.books(),
      needFetchAccount ? api.auth.me().catch(() => null) : Promise.resolve(currentAccount.value),
    ]);
    if (me) {
      currentAccount.value = me;
      if (needFetchAccount) {
        hydrateThemeFromAccount(me);
        hydrateCategorySkinFromAccount(me);
      }
    }
    const rawBooks = Array.isArray(list) ? list : [];
    await Promise.all(
      rawBooks.map(async (item) => {
        if (!item?.background) return;
        const storedBackground = item.background;
        item.storedBackground = storedBackground;
        item.background = await resolveCloudImageUrl(storedBackground, { slot: "book-cover" });
      })
    );
    books.value = rawBooks;
    const resolved = resolveActiveLedgerBook(books.value);
    if (resolved) {
      activeBookId.value = resolved.id;
      setActiveLedgerBookId(resolved.id);
    }
  } catch (_) {}
};

const newBookAvatarDraft = ref("");

const closeBookModal = () => {
  if (newBookAvatarDraft.value) {
    deleteFromCloud(newBookAvatarDraft.value).catch(() => {});
  }
  newBookAvatarDraft.value = "";
  bookModalVisible.value = false;
};

const pickNewBookAvatar = () => {
  chooseCardBackground({
    cardType: "new-book-avatar",
    cropWidth: 400,
    cropHeight: 400,
    onDirectSelected: setCardBackground,
  });
};

const clearNewBookAvatar = () => {
  const old = newBookAvatarDraft.value;
  newBookAvatarDraft.value = "";
  if (old) {
    deleteFromCloud(old).catch(() => {});
  }
};

const openBookAvatarActions = (book) => {
  if (!book?.id || book.currentRole !== "OWNER") return;
  if (!book.avatar) {
    chooseCardBackground({
      cardType: `book-avatar:${book.id}`,
      cropWidth: 400,
      cropHeight: 400,
      onDirectSelected: setCardBackground,
    });
    return;
  }
  const actions = [
    {
      label: "更换账本头像",
      run: () =>
        chooseCardBackground({
          cardType: `book-avatar:${book.id}`,
          cropWidth: 400,
          cropHeight: 400,
          onDirectSelected: setCardBackground,
        }),
    },
    {
      label: "恢复默认图标",
      run: async () => {
        const oldAvatar = book.avatar;
        try {
          await api.ledger.updateBook(book.id, { clearAvatar: true });
          const liveBook = (books.value || []).find((b) => String(b.id) === String(book.id)) || book;
          liveBook.avatar = null;
          if (oldAvatar) {
            deleteFromCloud(oldAvatar).catch(() => {});
          }
          uni.showToast({ title: "已恢复默认图标", icon: "success" });
        } catch (_) {}
      },
    },
  ];
  uni.showActionSheet({
    itemList: actions.map((a) => a.label),
    success: (res) => actions[res.tapIndex]?.run(),
  });
};

// 账本切换弹窗封面图设置（复用计算器上传与裁剪工具）
const openBookCoverActions = (book) => {
  if (!book?.id || book.currentRole !== "OWNER") return;
  const rawBg = book.storedBackground || book.background;
  if (!rawBg) {
    chooseCardBackground({
      cardType: `book:${book.id}`,
      cropWidth: 640,
      cropHeight: 260,
      onDirectSelected: setCardBackground,
    });
    return;
  }
  const enabled = book.enableBackground !== false;
  const actions = [
    {
      label: "更换封面图",
      run: () =>
        chooseCardBackground({
          cardType: `book:${book.id}`,
          cropWidth: 640,
          cropHeight: 260,
          onDirectSelected: setCardBackground,
        }),
    },
    {
      label: enabled ? "暂时隐藏封面" : "显示封面图",
      run: () => toggleBookBackgroundEnabled(book, !enabled),
    },
    {
      label: "清除封面图",
      run: () => clearBookBackground(book),
    },
  ];
  uni.showActionSheet({
    itemList: actions.map((a) => a.label),
    success: (res) => actions[res.tapIndex]?.run(),
  });
};

const toggleBookBackgroundEnabled = async (book, nextEnabled) => {
  if (!book?.id) return;
  try {
    await api.ledger.updateBook(book.id, { enableBackground: nextEnabled });
    book.enableBackground = nextEnabled;
    uni.showToast({ title: nextEnabled ? "已启用封面" : "已隐藏封面", icon: "success" });
  } catch (_) {}
};

const clearBookBackground = async (book) => {
  if (!book?.id) return;
  const oldBg = book.storedBackground || book.background;
  try {
    await api.ledger.updateBook(book.id, { clearBackground: true, enableBackground: true });
    book.background = "";
    book.storedBackground = "";
    if (oldBg) {
      deleteFromCloud(oldBg).catch((err) => console.error("清理旧账本封面失败", err));
    }
    uni.showToast({ title: "已清除封面", icon: "success" });
  } catch (_) {}
};

const setCardBackground = async (tempFilePath, cardType = "") => {
  if (!tempFilePath) return;
  const rawType = String(cardType || "");
  if (rawType === "new-book-avatar") {
    let loadingClosed = false;
    try {
      uni.showLoading({ title: "上传中..." });
      const oldDraft = newBookAvatarDraft.value;
      const { fileID } = await uploadImageWithCompress(tempFilePath, {
        folder: "book-avatars",
        slot: "avatar",
        quality: 78,
        needCompress: true,
      });
      newBookAvatarDraft.value = fileID;
      if (oldDraft && oldDraft !== fileID) {
        deleteFromCloud(oldDraft).catch(() => {});
      }
      uni.hideLoading();
      loadingClosed = true;
      uni.showToast({ title: "头像已上传", icon: "success" });
    } catch (error) {
      console.error("上传新建账本头像失败", error);
      uni.hideLoading();
      loadingClosed = true;
      uni.showToast({ title: "上传头像失败，请重试", icon: "none" });
    } finally {
      if (!loadingClosed) uni.hideLoading();
    }
    return;
  }
  if (rawType.startsWith("book-avatar:")) {
    const targetBookId = rawType.slice("book-avatar:".length);
    const book = (books.value || []).find((b) => String(b.id) === targetBookId);
    if (!book) {
      uni.showToast({ title: "账本不存在，请刷新后重试", icon: "none" });
      return;
    }
    let loadingClosed = false;
    try {
      uni.showLoading({ title: "上传中..." });
      const oldAvatar = book.avatar;
      const { fileID } = await uploadImageWithCompress(tempFilePath, {
        folder: "book-avatars",
        slot: "avatar",
        quality: 78,
        needCompress: true,
      });
      await api.ledger.updateBook(book.id, { avatar: fileID });
      const liveBook = (books.value || []).find((b) => String(b.id) === String(book.id)) || book;
      liveBook.avatar = fileID;
      if (oldAvatar && oldAvatar !== fileID) {
        deleteFromCloud(oldAvatar).catch(() => {});
      }
      uni.hideLoading();
      loadingClosed = true;
      uni.showToast({ title: "账本头像已更新", icon: "success" });
    } catch (error) {
      console.error("更新账本头像失败", error);
      uni.hideLoading();
      loadingClosed = true;
      uni.showToast({ title: "更新头像失败，请重试", icon: "none" });
    } finally {
      if (!loadingClosed) uni.hideLoading();
    }
    return;
  }
  const targetBookId = rawType.startsWith("book:")
    ? rawType.slice("book:".length)
    : rawType;
  const book = (books.value || []).find((b) => String(b.id) === targetBookId);
  if (!book) {
    uni.showToast({ title: "账本不存在，请刷新后重试", icon: "none" });
    return;
  }
  let loadingClosed = false;
  try {
    uni.showLoading({ title: "上传中..." });
    const { fileID } = await uploadImageWithCompress(tempFilePath, {
      folder: "book-backgrounds",
      slot: "book-cover",
      quality: 80,
      needCompress: true,
    });
    const oldBg = book.storedBackground || book.background;
    await api.ledger.updateBook(book.id, {
      background: fileID,
      enableBackground: true,
    });
    const resolvedUrl = (await resolveCloudImageUrl(fileID, { slot: "book-cover" })) || tempFilePath;
    // 返回页面时 onShow 可能刷新 books.value，按 ID 重新定位当前列表项以保证 UI 立即更新
    const liveBook = (books.value || []).find((b) => String(b.id) === String(book.id)) || book;
    liveBook.storedBackground = fileID;
    liveBook.background = resolvedUrl;
    liveBook.enableBackground = true;
    if (oldBg && oldBg !== fileID) {
      deleteFromCloud(oldBg).catch((err) => console.error("清理旧账本封面失败", err));
    }
    uni.hideLoading();
    loadingClosed = true;
    uni.showToast({ title: "封面设置成功", icon: "success" });
  } catch (error) {
    console.error("设置账本封面失败", error);
    uni.hideLoading();
    loadingClosed = true;
    uni.showToast({ title: "设置封面失败，请重试", icon: "none" });
  } finally {
    if (!loadingClosed) uni.hideLoading();
  }
};

const loadMonthData = async ({ resetLimit = false, ensureEntryId = null } = {}) => {
  try {
    const params = { year: year.value, month: month.value };
    if (activeBookId.value != null) params.bookId = activeBookId.value;
    if (selectedDate.value) params.date = selectedDate.value;
    if (filterType.value) params.type = filterType.value;
    if (filterCategoryKey.value) params.categoryKey = filterCategoryKey.value;
    if (searchKeyword.value.trim()) params.keyword = searchKeyword.value.trim();
    if (selectedMemberId.value != null && !isPersonalBook.value) {
      params.memberId = selectedMemberId.value;
      params.memberView = memberViewMode.value;
    }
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
      noSpendCheckins: [],
      streakDays: 0,
      ledgerDaysCount: 0,
      todayNoSpendCheckedIn: false,
    };
    if (resetLimit) {
      visibleEntryLimit.value = ENTRY_PAGE_STEP;
    } else {
      let nextLimit = Math.max(ENTRY_PAGE_STEP, visibleEntryLimit.value);
      if (ensureEntryId != null && Array.isArray(ledger.value.entries)) {
        const idx = ledger.value.entries.findIndex((item) => item && String(item.id) === String(ensureEntryId));
        if (idx >= nextLimit) {
          nextLimit = Math.ceil((idx + 1) / ENTRY_PAGE_STEP) * ENTRY_PAGE_STEP;
        }
      }
      visibleEntryLimit.value = nextLimit;
    }
    loadError.value = "";
    loaded.value = true;
  } catch (err) {
    loadError.value = err?.message || "加载账本失败";
    loaded.value = true;
  }
};

// 账本切换 & 新建
const openBookModal = (startCreate = false) => {
  refreshClientEnv();
  bookModalCreateMode.value = Boolean(startCreate) && canCreateSharedBook.value;
  bookModalVisible.value = true;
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
  quickInviteLink.value = null;
  dismissedNudgeState.value.solo_invite = false;
  bookModalVisible.value = false;
  await Promise.all([loadCategories(), loadMonthData({ resetLimit: true }), loadWalletsSilent(), loadTemplatesSilent(), loadReminderPrefsSilent()]);
};

const generateQuickBookInvite = async (targetBook) => {
  refreshClientEnv();
  if (!canCreateSharedBook.value) return;
  const bookObj = targetBook || currentBook.value;
  if (!bookObj?.id || creatingQuickInvite.value) return;
  creatingQuickInvite.value = true;
  try {
    const res = await api.ledger.createBookInvite(bookObj.id);
    if (res?.token) {
      quickInviteLink.value = {
        ...res,
        bookId: bookObj.id,
        bookName: bookObj.name || "共享账本",
      };
      trackEvent("invite_action", { page: "ledger", bookId: bookObj.id, props: { step: "generate", target: "book" } });
      uni.showToast({ title: "邀请已生成，点发给好友", icon: "none" });
    }
  } catch (err) {
    uni.showToast({ title: err?.message || "生成邀请失败", icon: "none" });
  } finally {
    creatingQuickInvite.value = false;
  }
};

const onBookCreated = async (created) => {
  newBookAvatarDraft.value = "";
  trackEvent("book_created", { page: "ledger", bookId: created?.id, props: { personal: false } });
  activeBookId.value = created.id;
  setActiveLedgerBookId(created.id);
  selectedMemberId.value = null;
  selectedDate.value = "";
  quickInviteLink.value = null;
  dismissedNudgeState.value.solo_invite = false;
  await loadBooks();
  await Promise.all([loadMonthData({ resetLimit: true }), loadWalletsSilent(), loadTemplatesSilent()]);
};

const dismissCurrentNudge = (key) => {
  dismissedNudgeState.value = { ...dismissedNudgeState.value, [key]: true };
  if (key !== "solo_invite") {
    dismissNudge(key);
  }
};

const closeAddMyMpTip = () => {
  addMyMpTipVisible.value = false;
  if (addMyMpTipTimer) {
    clearTimeout(addMyMpTipTimer);
    addMyMpTipTimer = null;
  }
};

const hideSaveFeedback = () => {
  saveFeedbackVisible.value = false;
  saveFeedbackText.value = "";
  if (saveFeedbackTimer) {
    clearTimeout(saveFeedbackTimer);
    saveFeedbackTimer = null;
  }
};

const openBudgetFromFeedback = () => {
  hideSaveFeedback();
  openBudgetModal();
};

const celebrateLedgerSave = (savedCount = 1, { showBar = true } = {}) => {
  const milestone = recordLedgerSaveMilestone(savedCount, ledger.value?.entryCount || 0);
  if (milestone.shouldShowAddMyMpTip) {
    addMyMpTipVisible.value = true;
    if (addMyMpTipTimer) clearTimeout(addMyMpTipTimer);
    addMyMpTipTimer = setTimeout(() => {
      addMyMpTipVisible.value = false;
    }, 7000);
  }
  if (!showBar) return;
  const msg = buildSaveFeedbackMessage({
    savedCount,
    totalEntryCount: Number(ledger.value?.entryCount || 0),
    streakDays: ledgerStreak.value.streakDays,
    budget: hasMonthlyBudget.value ? ledger.value?.budget : null,
  });
  undoBannerVisible.value = false;
  quickFeedbackVisible.value = false;
  saveFeedbackText.value = msg;
  saveFeedbackVisible.value = true;
  if (saveFeedbackTimer) clearTimeout(saveFeedbackTimer);
  saveFeedbackTimer = setTimeout(() => {
    saveFeedbackVisible.value = false;
    saveFeedbackText.value = "";
  }, 4500);
};

const focusTextQuickInput = () => {
  inputMode.value = "text";
  dismissCurrentNudge("dock_text_tip");
};

const tryQuickSample = (sampleText) => {
  if (!sampleText) return;
  trackEvent("empty_sample_click", { page: "ledger", bookId: activeBookId.value, props: { sample: sampleText } });
  inputMode.value = "text";
  aiTextInput.value = sampleText;
  dismissCurrentNudge("dock_text_tip");
  submitTextAiParse();
};

const enterSplitSelectFromNudge = () => {
  selectMode.value = true;
  selectedIds.value = [];
  uni.showToast({ title: "勾选共同支出后点「去分账」", icon: "none" });
};

// 筛选与月份切换
const selectMemberFilter = (accountId) => {
  const next = String(selectedMemberId.value) === String(accountId) ? null : accountId;
  selectedMemberId.value = next;
  centerLedgerMemberChip(next == null ? "ledger-member-all" : `ledger-member-${next}`);
  if (next === null) memberViewMode.value = "BORNE";
  selectedIds.value = [];
  loadMonthData({ resetLimit: true });
};

const setMemberViewMode = (mode) => {
  if (memberViewMode.value === mode) return;
  memberViewMode.value = mode;
  selectedIds.value = [];
  loadMonthData({ resetLimit: true });
};

const shiftMonth = (delta) => {
  const target = dayjs(`${year.value}-${pad2(month.value)}-01`).add(delta, "month");
  year.value = target.year();
  month.value = target.month() + 1;
  selectedDate.value = "";
  selectedIds.value = [];
  loadMonthData({ resetLimit: true });
};

const jumpToCurrentMonth = () => {
  year.value = dayjs().year();
  month.value = dayjs().month() + 1;
  selectedDate.value = "";
  selectedIds.value = [];
  loadMonthData({ resetLimit: true });
};

const toggleSearchBar = () => {
  searchBarOpen.value = !searchBarOpen.value;
};

const onSearchInput = () => {
  if (searchDebounceTimer) clearTimeout(searchDebounceTimer);
  searchDebounceTimer = setTimeout(() => {
    loadMonthData({ resetLimit: true });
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
    loadMonthData({ resetLimit: true });
    return;
  }
  const nextKey = activeFilterParentKey.value === groupKey && filterCategoryKey.value === groupKey ? "" : groupKey;
  filterCategoryKey.value = nextKey;
  if (!nextKey) {
    scrollCatFilterToCenter("cat-filter-all");
  } else {
    const targetIdx = idx >= 0 ? idx : filterGroupOptions.value.findIndex((g) => g.key === nextKey);
    scrollCatFilterToCenter(targetIdx >= 0 ? `cat-filter-idx-${targetIdx}` : "cat-filter-all");
  }
  loadMonthData({ resetLimit: true });
};

const selectFilterSubCategory = (key) => {
  filterCategoryKey.value = key;
  loadMonthData({ resetLimit: true });
};

const clearSearchFilters = () => {
  searchKeyword.value = "";
  filterCategoryKey.value = "";
  scrollCatFilterToCenter("cat-filter-all");
  loadMonthData({ resetLimit: true });
};

const onMonthPick = (e) => {
  const [y, m] = String(e.detail.value || "").split("-").map(Number);
  if (y && m) {
    year.value = y;
    month.value = m;
    selectedDate.value = "";
    selectedIds.value = [];
    loadMonthData({ resetLimit: true });
  }
};

const setFilterType = (val) => {
  filterType.value = val;
  loadMonthData({ resetLimit: true });
};

const toggleCalendarDate = (dateStr) => {
  selectedDate.value = selectedDate.value === dateStr ? "" : dateStr;
  loadMonthData({ resetLimit: true });
};

const clearSelectedDate = () => {
  selectedDate.value = "";
  loadMonthData({ resetLimit: true });
};

// 语音与文字速记/改账
const toggleInputMode = () => {
  inputMode.value = inputMode.value === "voice" ? "text" : "voice";
  if (inputMode.value === "text") {
    dismissCurrentNudge("dock_text_tip");
  }
};

const handleVoiceStart = async () => {
  draftVoiceAppending.value = false;
  manualVoiceEditing.value = false;
  trackEvent("voice_start", { page: "ledger", bookId: activeBookId.value, props: { context: "home" } });
  try {
    recordSeconds.value = 0;
    recordRemaining.value = VOICE_MAX_SECONDS;
    await recorder.start();
  } catch (err) {
    isRecording.value = false;
    const msg = String(err?.message || "");
    const reason = /权限|拒绝|授权|麦克风/.test(msg) ? "mic_denied" : "recorder_err";
    trackEvent("voice_fail", { page: "ledger", bookId: activeBookId.value, props: { reason } });
    if (err?.message) uni.showToast({ title: err.message, icon: "none" });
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
    if (err?.message) uni.showToast({ title: err.message, icon: "none" });
  }
};

const startManualVoiceEdit = async () => {
  if (!editingEntryObj.value?.id || editingEntryObj.value?.canEdit === false) return;
  draftVoiceAppending.value = false;
  manualVoiceEditing.value = true;
  try {
    recordSeconds.value = 0;
    recordRemaining.value = VOICE_MAX_SECONDS;
    await recorder.start();
  } catch (err) {
    manualVoiceEditing.value = false;
    isRecording.value = false;
    if (err?.message) uni.showToast({ title: err.message, icon: "none" });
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

const presentParseResult = (result, append = false, forManualEdit = false) => {
  if (result?.action === "UPDATE" && Array.isArray(result.updates) && result.updates.length) {
    if (forManualEdit && manualModalVisible.value) {
      const target = result.updates[0];
      if (target?.after) {
        manualSheetRef.value?.applyVoicePatch(target.after);
        uni.showToast({ title: "已语音填入修改，请确认保存", icon: "none", duration: 2400 });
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
    updateModalVisible.value = true;
    return;
  }

  if (!result?.entries?.length) {
    uni.showToast({ title: "未识别到消费或修改指令，请重试", icon: "none" });
    return;
  }
  const normalized = result.entries.map((item) => ({
    ...item,
    amount: String(Number(item.amount || 0).toFixed(2)),
  }));
  if (append && draftModalVisible.value) {
    draftSheetRef.value?.appendDrafts(normalized, result.transcript || "");
    uni.showToast({ title: `已补充 ${normalized.length} 笔`, icon: "success" });
    return;
  }
  draftTranscript.value = result.transcript || "";
  draftSummary.value = result.summary || `共识别 ${result.entries.length} 笔`;
  initialDrafts.value = normalized;
  draftModalVisible.value = true;
};

const submitTextAiParse = async () => {
  const text = aiTextInput.value.trim();
  if (!text) {
    uni.showToast({ title: "请输入要记账或修改的一句话", icon: "none" });
    return;
  }
  const t0 = Date.now();
  const currentToday = syncTodayState();
  try {
    const result = await api.ai.parseLedger({
      text,
      referenceDate: currentToday,
      sourceType: "TEXT",
      bookId: activeBookId.value,
      year: year.value,
      month: month.value,
    });
    const itemCount = result?.action === "UPDATE"
      ? (result?.updates?.length || 0)
      : (result?.entries?.length || 0);
    trackEvent("parse_result", {
      page: "ledger",
      bookId: activeBookId.value,
      props: {
        channel: "TEXT",
        ok: itemCount > 0,
        durationMs: Date.now() - t0,
        itemCount,
        action: result?.action || "CREATE",
      },
    });
    aiTextInput.value = "";
    presentParseResult(result);
  } catch (_) {
    trackEvent("parse_result", {
      page: "ledger",
      bookId: activeBookId.value,
      props: { channel: "TEXT", ok: false, durationMs: Date.now() - t0 },
    });
  }
};

const onDraftsSaved = async ({ targetBookId, firstDate, savedCount = 1, clearedNoSpend = false }) => {
  draftModalVisible.value = false;
  if (targetBookId != null && String(targetBookId) !== String(activeBookId.value)) {
    activeBookId.value = targetBookId;
    setActiveLedgerBookId(targetBookId);
    selectedMemberId.value = null;
  }
  const parts = String(firstDate || "").split("-").map(Number);
  if (parts.length === 3 && parts[0] && parts[1]) {
    year.value = parts[0];
    month.value = parts[1];
    selectedDate.value = "";
  }
  await Promise.all([loadMonthData(), loadWalletsSilent()]);
  trackEvent("entry_saved", {
    page: "ledger",
    bookId: activeBookId.value,
    props: { source: inputMode.value === "text" ? "TEXT" : "VOICE", count: savedCount, bookType: isPersonalBook.value ? "personal" : "shared" },
  });
  celebrateLedgerSave(savedCount);
  if (clearedNoSpend) {
    uni.showToast({ title: "已记账，当日已转为正常记账日，连续天数继续保持~", icon: "none", duration: 2800 });
  }
};

const onUpdatesSaved = async ({ lastDateStr }) => {
  updateModalVisible.value = false;
  if (lastDateStr) {
    const [y, m] = lastDateStr.split("-").map(Number);
    if (y && m) {
      year.value = y;
      month.value = m;
      selectedDate.value = "";
    }
  }
  await Promise.all([loadMonthData(), loadWalletsSilent()]);
};

// 手动记账与编辑
const openManualModal = (entry = null, options = {}) => {
  syncTodayState();
  editingEntryObj.value = entry || null;
  manualFocusAmount.value = Boolean(options?.focusAmount);
  manualModalVisible.value = true;
};

const closeManualModal = () => {
  manualModalVisible.value = false;
  editingEntryObj.value = null;
  manualFocusAmount.value = false;
};

const onManualSaved = async ({ isEdit, targetBookId, savedCount = 1, clearedNoSpend = false }) => {
  const editedId = editingEntryObj.value?.id ?? null;
  closeManualModal();
  const bookSwitched = !isEdit && targetBookId != null && String(targetBookId) !== String(activeBookId.value);
  if (bookSwitched) {
    activeBookId.value = targetBookId;
    setActiveLedgerBookId(targetBookId);
    selectedMemberId.value = null;
  }
  await Promise.all([
    loadMonthData({ resetLimit: bookSwitched, ensureEntryId: isEdit ? editedId : null }),
    loadWalletsSilent(),
  ]);
  if (!isEdit) {
    trackEvent("entry_saved", {
      page: "ledger",
      bookId: activeBookId.value,
      props: { source: "MANUAL", count: savedCount, bookType: isPersonalBook.value ? "personal" : "shared" },
    });
    celebrateLedgerSave(savedCount);
  }
  if (clearedNoSpend) {
    uni.showToast({ title: "已记账，当日已转为正常记账日，连续天数继续保持~", icon: "none", duration: 2800 });
  }
};

const onManualDeleted = async (snapshot) => {
  closeManualModal();
  if (snapshot) showUndoBannerFor(snapshot);
  await Promise.all([loadMonthData(), loadWalletsSilent()]);
};

// 左滑菜单（不计入 + 删除）与撤销
const swipeOptions = ref([
  {
    text: "不计入",
    style: {
      backgroundColor: "#5a7c9a",
      color: "#fff",
      fontSize: "26rpx",
      padding: "0 26rpx",
    },
  },
  {
    text: "删除",
    style: {
      backgroundColor: "#ff6b9d",
      color: "#fff",
      fontSize: "26rpx",
      padding: "0 28rpx",
    },
  },
]);

const SWIPE_HINT_STORAGE_KEY = "ledger_swipe_exclude_hint_seen_v1";
const swipeHintDismissed = ref(Boolean(uni.getStorageSync(SWIPE_HINT_STORAGE_KEY)));
const dismissSwipeHint = () => {
  if (swipeHintDismissed.value) return;
  swipeHintDismissed.value = true;
  try {
    uni.setStorageSync(SWIPE_HINT_STORAGE_KEY, "1");
  } catch (_) {}
};

const swipeActionRefs = ref([]);
const swipeOpenId = ref(null);

const onSwipeItemChange = (openState, entry) => {
  if (!entry?.id) return;
  if (openState === "right" || openState === "left") {
    swipeOpenId.value = entry.id;
  } else if (String(swipeOpenId.value) === String(entry.id)) {
    swipeOpenId.value = null;
  }
};

const closeAllSwipeMenus = () => {
  swipeOpenId.value = null;
  const list = Array.isArray(swipeActionRefs.value)
    ? swipeActionRefs.value
    : (swipeActionRefs.value ? [swipeActionRefs.value] : []);
  list.forEach((inst) => {
    try {
      inst?.closeAll?.();
    } catch (_) {}
  });
};

const excludeSheetVisible = ref(false);
const excludeSheetEntry = ref(null);
const excludeSheetSaving = ref(false);

const currentExcludeMode = computed(() => {
  const e = excludeSheetEntry.value;
  if (!e) return "normal";
  if (e.excludeFromSummary) return "exclude_summary";
  if (e.type !== "INCOME" && e.excludeFromBudget) return "exclude_budget";
  return "normal";
});

const excludeSheetOptions = computed(() => {
  const isIncome = excludeSheetEntry.value?.type === "INCOME";
  if (isIncome) {
    return [
      { key: "normal", title: "正常计入", desc: "计入总收入、结余与统计图表" },
      { key: "exclude_summary", title: "不计入收支", desc: "仅保留流水，不计入总收入、结余与图表" },
    ];
  }
  return [
    { key: "normal", title: "正常计入", desc: "计入总收支、图表与本月预算" },
    { key: "exclude_budget", title: "仅不计入预算", desc: "仍计入总支出与图表，但不扣本月预算" },
    { key: "exclude_summary", title: "不计入收支与预算", desc: "总收支、图表、预算与结算均不计入" },
  ];
});

const openExcludeSheet = (entry) => {
  if (!entry?.id || entry.canEdit === false) return;
  excludeSheetEntry.value = entry;
  excludeSheetVisible.value = true;
};

const closeExcludeSheet = () => {
  if (excludeSheetSaving.value) return;
  excludeSheetVisible.value = false;
  excludeSheetEntry.value = null;
  closeAllSwipeMenus();
};

const applyExcludeMode = async (mode) => {
  const entry = excludeSheetEntry.value;
  if (!entry?.id || excludeSheetSaving.value) return;
  if (mode === currentExcludeMode.value) {
    closeExcludeSheet();
    return;
  }
  const isIncome = entry.type === "INCOME";
  const nextExclSummary = mode === "exclude_summary";
  const nextExclBudget = !isIncome && (nextExclSummary || mode === "exclude_budget");
  excludeSheetSaving.value = true;
  try {
    await api.ledger.update(entry.id, {
      type: entry.type || "EXPENSE",
      amount: Number(Number(entry.amount || 0).toFixed(2)),
      categoryKey: entry.categoryKey,
      categoryName: entry.categoryName,
      categoryEmoji: entry.categoryEmoji || "📝",
      title: entry.title || entry.categoryName || "",
      note: entry.note || "",
      entryDate: entry.entryDate || todayISO.value,
      paymentMethod: entry.paymentMethod || "微信支付",
      sourceType: entry.sourceType || "MANUAL",
      rawInput: entry.rawInput || "",
      walletId: isIncome ? null : (entry.walletId ?? null),
      walletCategoryId: isIncome ? null : (entry.walletCategoryId ?? null),
      excludeFromSummary: nextExclSummary,
      excludeFromBudget: nextExclBudget,
    });
    if (editingEntryObj.value && String(editingEntryObj.value.id) === String(entry.id)) {
      editingEntryObj.value = {
        ...editingEntryObj.value,
        excludeFromSummary: nextExclSummary,
        excludeFromBudget: nextExclBudget,
      };
      manualSheetRef.value?.applyExcludeState?.({
        excludeFromSummary: nextExclSummary,
        excludeFromBudget: nextExclBudget,
      });
    }
    excludeSheetVisible.value = false;
    excludeSheetEntry.value = null;
    closeAllSwipeMenus();
    const toastTitle =
      mode === "normal"
        ? "已恢复正常计入"
        : (mode === "exclude_budget" ? "已设为仅不计入预算" : (isIncome ? "已设为不计入收支" : "已设为不计入收支与预算"));
    uni.showToast({ title: toastTitle, icon: "success" });
    await Promise.all([loadMonthData(), loadWalletsSilent()]);
  } catch (_) {
  } finally {
    excludeSheetSaving.value = false;
  }
};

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
      entryDate: snapshot.entryDate || todayISO.value,
      paymentMethod: snapshot.paymentMethod || "微信支付",
      sourceType: snapshot.sourceType || "MANUAL",
      rawInput: snapshot.rawInput || "",
      walletId: snapshot.type === "INCOME" ? null : (snapshot.walletId ?? null),
      walletCategoryId: snapshot.type === "INCOME" ? null : (snapshot.walletCategoryId ?? null),
      excludeFromSummary: Boolean(snapshot.excludeFromSummary),
      excludeFromBudget: snapshot.type === "INCOME" ? false : Boolean(snapshot.excludeFromBudget || snapshot.excludeFromSummary),
    }], snapshot.bookId);
    uni.showToast({ title: "已撤销删除", icon: "success" });
    await Promise.all([loadMonthData(), loadWalletsSilent()]);
  } catch (_) {}
};

const handleSwipeClick = (e, entry) => {
  if (!entry?.id || entry.canEdit === false) return;
  dismissSwipeHint();
  if (e?.index === 0) {
    closeAllSwipeMenus();
    openExcludeSheet(entry);
    return;
  }
  if (e?.index !== 1) return;
  closeAllSwipeMenus();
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
        await Promise.all([loadMonthData(), loadWalletsSilent()]);
      } catch (_) {}
    },
  });
};

// 多选、跨账本转入与去分账
const toggleSelectMode = () => {
  selectMode.value = !selectMode.value;
  selectedIds.value = [];
};

const toggleSelectAll = () => {
  if (!selectableEntryIds.value.length) return;
  if (isAllSelected.value) selectedIds.value = [];
  else selectedIds.value = [...selectableEntryIds.value];
};

const isSelected = (id) => selectedIds.value.includes(id);

const onEntryTap = (entry) => {
  if (!selectMode.value) {
    openManualModal(entry);
    return;
  }
  const idx = selectedIds.value.indexOf(entry.id);
  if (idx >= 0) selectedIds.value.splice(idx, 1);
  else selectedIds.value.push(entry.id);
};

const openTransferModal = () => {
  if (!selectedIds.value.length) return;
  const others = (books.value || []).filter((b) => String(b.id) !== String(currentBook.value?.id));
  if (!others.length) {
    if (!canCreateSharedBook.value) {
      uni.showToast({ title: "暂无其他账本可转移", icon: "none" });
      return;
    }
    uni.showModal({
      title: "暂无其他账本",
      content: "新建一个共享账本后，即可将选中的记录复制或移动到目标账本，现在去新建吗？",
      confirmText: "去新建",
      cancelText: "稍后",
      success: (res) => {
        if (res.confirm) openBookModal(true);
      },
    });
    return;
  }
  transferModalVisible.value = true;
};

const onTransferCompleted = async (res) => {
  transferModalVisible.value = false;
  selectMode.value = false;
  selectedIds.value = [];
  await Promise.all([loadMonthData(), loadWalletsSilent()]);

  const verb = res?.mode === "MOVE" ? "移动" : "复制";
  const count = Number(res?.transferredCount || 0);
  const skipped = Number(res?.skippedExactCount || 0) + Number(res?.skippedSuspectedCount || 0);
  const syncedCats = Number(res?.syncedCategoryCount || 0);
  const parts = [`已${verb} ${count} 笔到「${res?.targetBookName || "目标账本"}」`];
  if (skipped > 0) parts.push(`跳过重复 ${skipped} 笔`);
  if (syncedCats > 0) parts.push(`同步创建 ${syncedCats} 个自定义分类`);
  const summaryText = parts.join("，");

  if (count > 0 && res?.targetBookId != null) {
    uni.showModal({
      title: "转入完成",
      content: summaryText,
      cancelText: "留在当前",
      confirmText: "查看目标账本",
      confirmColor: "#ff6b9d",
      success: async (modalRes) => {
        if (modalRes.confirm) {
          const target = (books.value || []).find((b) => String(b.id) === String(res.targetBookId));
          if (target) await switchBook(target);
        }
      },
    });
  } else {
    uni.showToast({ title: summaryText, icon: "none", duration: 2500 });
  }
};

const splitSelectedEntries = () => {
  const picked = selectedExpenseEntries.value;
  if (!picked.length) {
    uni.showToast({ title: "请选择至少一笔支出记录分账", icon: "none" });
    return;
  }
  openSplitPicker(picked);
};

const batchDeleteSelectedEntries = () => {
  if (!selectedIds.value.length || deletingBatch.value) return;
  const deletable = selectedDeletableEntries.value;
  if (!deletable.length) {
    uni.showToast({ title: "所选记录均由同伴录入，仅本人或创建者可删除", icon: "none" });
    return;
  }
  const skipped = selectedEntries.value.length - deletable.length;
  const totalAmt = deletable.reduce((sum, e) => sum + Number(e.amount || 0), 0);
  const content = skipped > 0
    ? `已选 ${selectedEntries.value.length} 笔，其中 ${deletable.length} 笔可删除（合计 ¥${formatMoney(totalAmt)}），另有 ${skipped} 笔由同伴录入将自动跳过。确定删除吗？删除后无法恢复。`
    : `确定删除已选的 ${deletable.length} 笔记录（合计 ¥${formatMoney(totalAmt)}）吗？删除后无法恢复。`;

  uni.showModal({
    title: "确认批量删除",
    content,
    confirmText: "确认删除",
    confirmColor: "#e11d48",
    success: async (res) => {
      if (!res.confirm) return;
      deletingBatch.value = true;
      try {
        const result = await api.ledger.batchDelete(deletable.map((e) => e.id));
        selectMode.value = false;
        selectedIds.value = [];
        await Promise.all([loadMonthData(), loadWalletsSilent()]);
        const delCount = Number(result?.deletedCount ?? deletable.length);
        const skipCount = Number(result?.skippedNoPermissionCount ?? skipped);
        const tip = skipCount > 0
          ? `已删除 ${delCount} 笔，跳过 ${skipCount} 笔他人记录`
          : `已删除 ${delCount} 笔记录`;
        uni.showToast({ title: tip, icon: "success" });
      } catch (_) {
      } finally {
        deletingBatch.value = false;
      }
    },
  });
};

const openSplitPicker = async (entries) => {
  pendingSplitEntries.value = entries;
  await loadCalculatorsSilent();
  splitModalVisible.value = true;
};

const goSplitWithCalculator = (calc) => {
  const prefill = buildSplitPrefill(pendingSplitEntries.value, calc);
  savePendingSplitTransfer(prefill);
  splitModalVisible.value = false;
  selectMode.value = false;
  selectedIds.value = [];
  uni.navigateTo({ url: `/subpackages/manage/calculator/index?id=${calc.id}&fromLedger=1` });
};

const createCalculatorWithAi = () => {
  splitModalVisible.value = false;
  uni.navigateTo({ url: "/subpackages/manage/calculator/edit?ai=1" });
};

// 共享账本月度结算
const openMonthlySettlement = async () => {
  if (!currentBook.value) return;
  try {
    const needFullMonth = Boolean(
      selectedDate.value || filterType.value || filterCategoryKey.value ||
      searchKeyword.value.trim() || selectedMemberId.value != null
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
    settlementModalVisible.value = true;
  } catch (_) {}
};

const enterSelectModeFromSettlement = () => {
  settlementModalVisible.value = false;
  selectMode.value = true;
  selectedIds.value = [];
};

const exportAaPoster = async () => {
  if (!aaSettlement.value) return;
  uni.showLoading({ title: "正在生成对账长图…" });
  let loadingClosed = false;
  try {
    await generateAaSettlementPoster({
      canvasId: "ledgerPosterCanvas",
      instance: pageInstance?.proxy,
      settlement: aaSettlement.value,
    });
  } catch (_) {
    uni.hideLoading();
    loadingClosed = true;
    uni.showToast({ title: "生成长图失败，请重试", icon: "none" });
  } finally {
    if (!loadingClosed) uni.hideLoading();
  }
};

const confirmMonthlySettlement = ({ calc, entries }) => {
  if (!calc || !entries?.length) return;
  const prefill = buildSplitPrefill(entries, calc);
  savePendingSplitTransfer(prefill);
  settlementModalVisible.value = false;
  uni.navigateTo({ url: `/subpackages/manage/calculator/index?id=${calc.id}&fromLedger=1` });
};

const createCalculatorWithAiFromSettle = () => {
  settlementModalVisible.value = false;
  uni.navigateTo({ url: "/subpackages/manage/calculator/edit?ai=1" });
};

// 月度预算设置
const openBudgetModal = () => {
  budgetModalVisible.value = true;
};

const onBudgetSaved = async () => {
  budgetModalVisible.value = false;
  trackEvent("budget_saved", { page: "ledger", bookId: activeBookId.value, props: { hasBudget: true } });
  await loadMonthData();
};

// 微信一次性订阅提醒
const loadReminderPrefsSilent = async () => {
  try {
    const res = await api.reminders.getPreferences();
    if (res) {
      reminderPrefs.value = { ...createDefaultReminderPrefs(), ...res };
      reminderPrefsLoaded.value = true;
    }
  } catch (_) {}
};

const openReminderModal = () => {
  reminderModalVisible.value = true;
  loadReminderPrefsSilent();
};

const onReminderUpdated = (updated) => {
  if (updated) {
    reminderPrefs.value = { ...createDefaultReminderPrefs(), ...updated };
    reminderPrefsLoaded.value = true;
  }
};

const quickSubscribeFromBanner = () => {
  const dailyId = reminderPrefs.value?.dailyTemplateId || DEFAULT_DAILY_TEMPLATE_ID;
  const partnerId = reminderPrefs.value?.partnerTemplateId || DEFAULT_PARTNER_TEMPLATE_ID;
  const ids = isPersonalBook.value ? [dailyId] : [dailyId, partnerId];
  requestWechatSubscribe(ids).then(async (subRes) => {
    const accepted = subRes.ok ? countAcceptedTemplates(subRes.results, ids) : 0;
    if (typeof trackEvent === "function") {
      trackEvent("subscribe_action", {
        page: "ledger",
        bookId: activeBookId.value,
        props: { scene: "nudge_banner", acceptedCount: accepted, requestedCount: ids.length, result: accepted > 0 ? "accept" : "reject" },
        immediate: true,
      });
    }
    if (accepted > 0) {
      try {
        const updated = await api.reminders.reportSubscribe(subRes.results);
        onReminderUpdated(updated);
        uni.showToast({ title: accepted > 1 ? "已开启两项微信提醒" : "已开启每晚记账提醒", icon: "success" });
      } catch (err) {
        uni.showToast({ title: err?.message || "同步订阅状态失败", icon: "none" });
      }
    } else {
      openReminderModal();
    }
  });
};

// 快捷模板 & 一点即记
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
  const currentToday = syncTodayState();
  quickSubmittingId.value = tpl.id;
  const entryDate = selectedDate.value || (
    isCurrentMonth.value ? currentToday : formatDateISO(year.value, month.value, 1)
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
    const clearedNoSpend = Array.isArray(created) && created.some((e) => Boolean(e?.clearedNoSpendCheckin));
    try { uni.vibrateShort({ type: "light" }); } catch (_) {}
    await loadMonthData();
    const first = Array.isArray(created) ? created[0] : null;
    trackEvent("quick_template_used", { page: "ledger", bookId: activeBookId.value, props: { recurring: false } });
    trackEvent("entry_saved", {
      page: "ledger",
      bookId: activeBookId.value,
      props: { source: "QUICK_TPL", count: 1, bookType: isPersonalBook.value ? "personal" : "shared" },
    });
    celebrateLedgerSave(1, { showBar: !first?.id });
    if (first?.id) showQuickFeedback(first);
    if (clearedNoSpend) {
      uni.showToast({ title: "已记账，当日已转为正常记账日，连续天数继续保持~", icon: "none", duration: 2800 });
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
  templatePreselectPending.value = false;
  templateStartCreate.value = true;
  templateModalVisible.value = true;
};

const openTemplateModal = async (preselectPending = false) => {
  try {
    const res = await api.ledger.templates({
      bookId: activeBookId.value,
      year: year.value,
      month: month.value,
    });
    templates.value = res?.templates || [];
    templatePreselectPending.value = Boolean(preselectPending);
    templateStartCreate.value = false;
    templateModalVisible.value = true;
  } catch (_) {}
};

const onTemplatesChanged = async () => {
  await Promise.all([loadTemplatesSilent(), loadMonthData()]);
};

const onTemplatesApplied = async () => {
  templateModalVisible.value = false;
  trackEvent("quick_template_used", { page: "ledger", bookId: activeBookId.value, props: { recurring: true } });
  await Promise.all([loadTemplatesSilent(), loadMonthData()]);
};

// 分类管理（从顶部「分类管理」直接进入独立全能分类管理与皮肤页；记账弹窗内快速新增仍保留弹窗直达）
const openCustomCategoryModal = (opts = null) => {
  const isCustomOpts = opts && typeof opts === "object" && !opts.currentTarget && !opts.detail;
  if (!isCustomOpts) {
    const query = activeBookId.value ? `?bookId=${activeBookId.value}` : "";
    uni.navigateTo({ url: `/subpackages/manage/category/index${query}` });
    return;
  }
  customCatInit.value = {
    type: opts.type === "INCOME" ? "INCOME" : "EXPENSE",
    parentKey: typeof opts.parentKey === "string" ? opts.parentKey : "",
    level: opts.level === "GROUP" ? "GROUP" : "CATEGORY",
  };
  customCatModalVisible.value = true;
};

const onCustomCategoryCreated = async ({ created, isGroup, type, name }) => {
  await loadCategories();
  if (manualModalVisible.value) {
    manualSheetRef.value?.applyNewCustomCategory(created, isGroup, type, name);
  }
};

// 导出与月报长图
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
    trackEvent("export_triggered", { page: "ledger", bookId: activeBookId.value, props: { exportType: "excel" } });
    await exportExcelFile(res.filename, res.base64Content);
  } catch (_) {}
};

const handleGenerateMonthPoster = async () => {
  exportModalVisible.value = false;
  uni.showLoading({ title: "正在生成月报长图…" });
  let loadingClosed = false;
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
    trackEvent("export_triggered", { page: "ledger", bookId: activeBookId.value, props: { exportType: "month_poster" } });
  } catch (_) {
    uni.hideLoading();
    loadingClosed = true;
    uni.showToast({ title: "生成长图失败，请重试", icon: "none" });
  } finally {
    if (!loadingClosed) uni.hideLoading();
  }
};

// 已分账反向穿透查看详情（支持原位分摊明细即时预览）
const openLinkedBillDetail = async (entry) => {
  if (!entry?.linkedBillId && !entry?.splitShares?.length) return;
  linkedBillEntry.value = entry;
  linkedBillDetail.value = null;
  linkedBillError.value = "";
  linkedBillModalVisible.value = true;
  if (!entry.linkedBillId) {
    linkedBillLoading.value = false;
    return;
  }
  linkedBillLoading.value = true;
  try {
    linkedBillDetail.value = await api.bill.getById(entry.linkedBillId);
  } catch (err) {
    linkedBillError.value = err?.message || "关联的分账账单可能已被删除或无权查看";
  } finally {
    linkedBillLoading.value = false;
  }
};

const goToLinkedBillList = (calcId) => {
  linkedBillModalVisible.value = false;
  if (calcId) {
    uni.navigateTo({ url: `/subpackages/manage/billList/index?id=${calcId}` });
  }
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
        const t0 = Date.now();
        const currentToday = syncTodayState();
        const opts = { year: year.value, month: month.value };
        if (forManualEdit && editingEntryObj.value?.id) {
          opts.targetEntryId = editingEntryObj.value.id;
        }
        const result = await api.ai.voiceParseLedger(tempFilePath, currentToday, activeBookId.value, opts);
        const itemCount = result?.action === "UPDATE"
          ? (result?.updates?.length || 0)
          : (result?.entries?.length || 0);
        trackEvent("parse_result", {
          page: "ledger",
          bookId: activeBookId.value,
          props: {
            channel: "VOICE",
            ok: itemCount > 0,
            durationMs: Date.now() - t0,
            itemCount,
            action: result?.action || "CREATE",
          },
        });
        presentParseResult(result, appending, forManualEdit);
      } catch (_) {
        trackEvent("parse_result", {
          page: "ledger",
          bookId: activeBookId.value,
          props: { channel: "VOICE", ok: false },
        });
      }
    },
    onError: (err) => {
      isRecording.value = false;
      draftVoiceAppending.value = false;
      manualVoiceEditing.value = false;
      const msg = String(err?.message || "");
      const reason = /权限|拒绝|授权|麦克风/.test(msg)
        ? "mic_denied"
        : (/太短|过短/.test(msg) ? "too_short" : "recorder_err");
      trackEvent("voice_fail", { page: "ledger", bookId: activeBookId.value, props: { reason } });
      uni.showToast({ title: err?.message || "录音失败", icon: "none" });
    },
  });
});

onShow(async () => {
  refreshClientEnv();
  syncChrome(true);
  const prevYM = `${year.value}-${month.value}`;
  syncTodayState();
  const monthRolled = prevYM !== `${year.value}-${month.value}`;
  summaryPrivacyHidden.value = isSummaryPrivacyHidden();
  walletPrivacyHidden.value = isWalletPrivacyHidden();
  const prevBookId = activeBookId.value;
  await loadBooks();
  trackEvent("page_view", { page: "ledger", bookId: activeBookId.value });
  const bookChanged = String(prevBookId) !== String(activeBookId.value);
  if (bookChanged) {
    selectedMemberId.value = null;
    selectedDate.value = "";
    filterCategoryKey.value = "";
  }
  await Promise.all([loadCategories(), loadMonthData({ resetLimit: bookChanged || monthRolled }), loadWalletsSilent(), loadTemplatesSilent(), loadReminderPrefsSilent()]);
  const pendingAction = consumePendingLedgerAction();
  if (pendingAction === "text") {
    focusTextQuickInput();
  } else if (pendingAction === "manual") {
    openManualModal();
  } else if (pendingAction === "template") {
    openTemplateModal(false);
  } else if (pendingAction === "voice") {
    inputMode.value = "voice";
    uni.showToast({ title: "按住底部语音钮报金额即可入账", icon: "none" });
  }
});

const isAnyModalOpen = computed(() =>
  draftModalVisible.value ||
  updateModalVisible.value ||
  manualModalVisible.value ||
  bookModalVisible.value ||
  settlementModalVisible.value ||
  budgetModalVisible.value ||
  reminderModalVisible.value ||
  templateModalVisible.value ||
  customCatModalVisible.value ||
  exportModalVisible.value ||
  linkedBillModalVisible.value ||
  splitModalVisible.value ||
  transferModalVisible.value
);

onReachBottom(() => {
  if (isAnyModalOpen.value || loadError.value) return;
  if (remainingEntryCount.value > 0) {
    loadMoreEntries();
  }
});

onShareAppMessage((event) => {
  const invite = quickInviteLink.value;
  if (
    event?.from === "button" &&
    event?.target?.dataset?.bookInvite === "1" &&
    invite?.token &&
    Date.parse(invite.expiresAt) > Date.now()
  ) {
    trackEvent("invite_action", { page: "ledger", bookId: invite.bookId, props: { step: "share", target: "book" } });
    return {
      title: `邀请你加入「${invite.bookName || currentBook.value?.name || "共享账本"}」一起记账`,
      path: buildInviteSharePath(`/pages/ledgerInvite/index?token=${encodeURIComponent(invite.token)}`, { scene: "book" }),
    };
  }
  return {
    title: "小脑瓜共享记账分账 · 语音记账与多人分账",
    path: buildInviteSharePath("/pages/ledger/index", { scene: "share" }),
  };
});

onShareTimeline(() => ({
  title: "小脑瓜共享记账分账 · 语音记账与多人分账",
  query: "",
}));

onUnmounted(() => {
  recorder?.destroy();
  if (undoTimer) clearTimeout(undoTimer);
  if (quickFeedbackTimer) clearTimeout(quickFeedbackTimer);
  if (searchDebounceTimer) clearTimeout(searchDebounceTimer);
  if (addMyMpTipTimer) clearTimeout(addMyMpTipTimer);
  if (saveFeedbackTimer) clearTimeout(saveFeedbackTimer);
});

defineExpose({
  setCardBackground,
});
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  padding: 0 24rpx 180rpx;
  background: var(--theme-bg);
}
.container.select-mode-pad {
  padding-bottom: 240rpx;
}
.status-bar { width: 100%; }
.nav-header {
  display: flex;
  align-items: center;
  gap: 12rpx;
  padding: 0 0 6rpx;
  box-sizing: border-box;
}
.nav-bell-btn {
  position: relative;
  width: 60rpx;
  height: 60rpx;
  min-width: 60rpx;
  min-height: 60rpx;
  flex: 0 0 60rpx;
  padding: 0;
  box-sizing: border-box;
  border-radius: 50%;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.78));
  border: 1rpx solid var(--theme-card-border, transparent);
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: var(--theme-card-shadow, 0 4rpx 14rpx rgba(90, 124, 154, 0.08));
}
.nav-bell-btn.active {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  border-color: transparent;
}
.nav-title {
  font-size: 38rpx;
  font-weight: 800;
  color: var(--theme-nav-text, #3c5873);
  letter-spacing: 1rpx;
}
.book-switcher {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  flex: 0 1 auto;
  min-width: 0;
  max-width: 100%;
  padding: 8rpx 20rpx 8rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.72));
  border: 1rpx solid var(--theme-card-border, transparent);
  box-shadow: var(--theme-card-shadow, 0 4rpx 14rpx rgba(90, 124, 154, 0.08));
}
.book-switch-badge {
  width: 44rpx;
  height: 44rpx;
  border-radius: 14rpx;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.book-switcher .nav-title {
  font-size: 32rpx;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.book-shared-pill {
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #e6f5f2);
  color: var(--theme-badge-text, #2f7d76);
  font-size: 20rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.book-switch-caret { font-size: 26rpx; color: var(--theme-text-sub, #5a7c9a); flex-shrink: 0; }

.top-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 4rpx 0 16rpx;
  gap: 12rpx;
  width: 100%;
  box-sizing: border-box;
}
.month-nav { display: flex; align-items: center; gap: 8rpx; flex-shrink: 0; }
.month-arrow {
  width: 52rpx;
  height: 52rpx;
  border-radius: 50%;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.7));
  border: 1rpx solid var(--theme-card-border, transparent);
  display: flex;
  align-items: center;
  justify-content: center;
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
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.78));
  border: 1rpx solid var(--theme-card-border, transparent);
  white-space: nowrap;
}
.month-text {
  font-size: 28rpx;
  font-weight: 700;
  color: var(--theme-text-main, #3c5873);
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}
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
  color: var(--theme-text-sub, #5a7c9a);
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.78));
  border: 1rpx solid var(--theme-card-border, transparent);
  white-space: nowrap;
  flex-shrink: 0;
}
.pill-btn.active {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  border-color: transparent;
  color: var(--theme-accent-text, #fff);
}
.settle-pill {
  background: var(--theme-badge-bg, linear-gradient(135deg, #fff0f6 0%, #e9f7f4 100%));
  color: var(--theme-badge-text, #d64580);
  border: 1rpx solid var(--theme-accent-solid, rgba(255, 107, 157, 0.35));
}
.reminder-icon-btn {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 12rpx 14rpx;
}
.reminder-dot {
  position: absolute;
  top: 8rpx;
  right: 8rpx;
  width: 12rpx;
  height: 12rpx;
  border-radius: 50%;
  background: #22c55e;
  box-shadow: 0 0 0 2rpx var(--theme-card-solid, #ffffff);
  box-sizing: border-box;
}

.history-month-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14rpx;
  padding: 10rpx 18rpx;
  border-radius: 18rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.74));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.9));
}
.history-month-hint { font-size: 22rpx; color: var(--theme-text-sub, #5a7c9a); font-weight: 600; }
.today-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  border: 1rpx solid var(--theme-accent-solid, rgba(255, 107, 157, 0.3));
  color: var(--theme-badge-text, #d64580);
  font-size: 22rpx;
  font-weight: 700;
  flex-shrink: 0;
}

.summary-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.82));
  border-radius: 28rpx;
  padding: 28rpx 30rpx 22rpx;
  box-shadow: var(--theme-card-shadow, 0 10rpx 32rpx rgba(90, 124, 154, 0.1));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.9));
  margin-bottom: 22rpx;
}
.summary-main { display: flex; justify-content: space-between; align-items: flex-end; gap: 16rpx; }
.summary-left { min-width: 0; flex: 1; }
.summary-label-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8rpx 10rpx;
  margin-bottom: 8rpx;
}
.summary-label { display: block; font-size: 24rpx; color: var(--theme-text-muted, #7a93aa); }
.privacy-eye-btn {
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, rgba(90, 124, 154, 0.1));
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.privacy-eye-btn.pink {
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.13));
}
.summary-expense { font-size: 50rpx; font-weight: 800; color: var(--theme-text-main, #334e68); letter-spacing: -1rpx; font-variant-numeric: tabular-nums; }
.summary-right { display: flex; flex-direction: column; gap: 10rpx; align-items: flex-end; flex-shrink: 0; }
.summary-mini { display: flex; align-items: baseline; gap: 10rpx; }
.mini-label { font-size: 22rpx; color: var(--theme-text-muted, #7a93aa); }
.mini-value { font-size: 26rpx; font-weight: 700; color: var(--theme-text-sub, #4b6884); }
.mini-value.income { color: var(--theme-inc-color, #1f9d6b); }
.summary-footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12rpx;
  margin-top: 20rpx;
  padding-top: 16rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.12));
}
.summary-meta-wrap { display: flex; align-items: center; gap: 10rpx; min-width: 0; flex: 1; }
.avatar-stack { display: flex; align-items: center; flex-shrink: 0; }
.mini-avatar-wrap {
  border-radius: 50%;
  border: 2rpx solid var(--theme-card-solid, #ffffff);
  margin-left: -10rpx;
  box-shadow: 0 2rpx 6rpx rgba(15, 23, 42, 0.14);
  display: inline-flex;
}
.mini-avatar-wrap:first-child { margin-left: 0; }
.mini-avatar {
  width: 38rpx;
  height: 38rpx;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  line-height: 1;
  box-sizing: border-box;
  border-radius: 50%;
  background: var(--theme-badge-bg, #e4f3f0);
  color: var(--theme-badge-text, #3a7577);
  font-size: 20rpx;
  font-weight: 700;
  border: 2rpx solid var(--theme-card-solid, #fff);
  margin-left: -8rpx;
  flex-shrink: 0;
}
.mini-avatar.alt {
  background: var(--theme-badge-bg, #fceaf1);
  color: var(--theme-badge-text, #d64580);
}
.mini-avatar:first-child { margin-left: 0; }
.summary-meta {
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.3;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 100%;
}
.summary-links { display: flex; align-items: center; gap: 14rpx; flex-shrink: 0; }
.budget-set-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #ebf7f5);
  border: 1rpx solid var(--theme-card-border, rgba(58, 117, 119, 0.28));
  color: var(--theme-badge-text, #3a7577);
  font-size: 22rpx;
  font-weight: 700;
  line-height: 1.2;
}
.summary-link { font-size: 24rpx; color: var(--theme-accent-solid, #ff6b9d); font-weight: 600; }

.summary-compact-pills {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-top: 14rpx;
}

.sc-pill {
  flex: 1;
  min-width: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  height: 54rpx;
  padding: 0 16rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, rgba(90, 124, 154, 0.08));
  border: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.12));
  box-sizing: border-box;
}

.sc-pill.wallet {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: rgba(214, 69, 128, 0.14);
}

.sc-pill-txt {
  font-size: 21rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.sc-pill.wallet .sc-pill-txt {
  color: var(--theme-badge-text, #d64580);
}

/* 融合攒钱荷包区（空态样式1 + 单行可滑动紧凑荷包胶囊） */
.embedded-wallet {
  margin-top: 16rpx;
  padding-top: 16rpx;
  border-top: 1rpx dashed var(--theme-divider, rgba(90, 124, 154, 0.24));
}
.wallet-empty-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}
.wallet-empty-left {
  display: flex;
  align-items: center;
  gap: 14rpx;
  min-width: 0;
  flex: 1;
}
.wallet-empty-ic {
  width: 60rpx;
  height: 60rpx;
  border-radius: 18rpx;
  background: var(--theme-badge-bg, #fff3f8);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.wallet-logo-img {
  width: 48rpx;
  height: 48rpx;
  display: block;
}
.wallet-logo-sm {
  width: 34rpx;
  height: 34rpx;
  display: block;
  flex-shrink: 0;
}
.wallet-empty-texts {
  display: flex;
  flex-direction: column;
  gap: 4rpx;
  min-width: 0;
}
.wallet-empty-title {
  font-size: 25rpx;
  font-weight: 800;
  color: var(--theme-text-main, #3c5873);
}
.wallet-empty-sub {
  font-size: 21rpx;
  color: var(--theme-text-muted, #7c92a6);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.wallet-empty-cta {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, linear-gradient(135deg, #fff0f6 0%, #eefaf8 100%));
  border: 1rpx solid var(--theme-accent-solid, rgba(255, 107, 157, 0.36));
  color: var(--theme-badge-text, #d64580);
  font-size: 22rpx;
  font-weight: 700;
  white-space: nowrap;
  flex-shrink: 0;
}
.emb-w-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12rpx;
}
.emb-w-head-left {
  display: flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
}
.emb-w-title {
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-text-main, #3c5873);
}
.emb-w-total {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #d64580);
  font-variant-numeric: tabular-nums;
}
.emb-w-cta {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 21rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.emb-w-scroll-wrap {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.emb-w-scroll {
  flex: 1;
  min-width: 0;
  width: 0;
  white-space: nowrap;
}
.emb-w-row {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  padding: 2rpx 4rpx 2rpx 0;
}
.emb-w-pill {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  padding: 12rpx 20rpx;
  border-radius: 999rpx;
  border: 1rpx solid var(--theme-card-border, rgba(255, 107, 157, 0.24));
  white-space: nowrap;
  flex-shrink: 0;
}
.emb-w-pill.active {
  box-shadow: var(--theme-card-shadow, 0 4rpx 14rpx rgba(255, 107, 157, 0.18));
}
.emb-w-pill-name {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-main, #3c5873);
}
.emb-w-pill-amt {
  font-size: 23rpx;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}
.emb-w-plus {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  border: 1rpx dashed var(--theme-input-border, rgba(90, 124, 154, 0.42));
  background: var(--theme-surface-soft, rgba(248, 250, 252, 0.9));
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.budget-strip {
  margin-top: 18rpx;
  padding: 14rpx 16rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f8fbfd);
  border: 1rpx solid var(--theme-input-border, #e8f0f6);
}
.budget-strip-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
  margin-bottom: 10rpx;
}
.budget-label-row { display: flex; align-items: center; gap: 8rpx; }
.budget-label-text { font-size: 23rpx; font-weight: 700; color: var(--theme-text-main, #334e68); }
.budget-pct-badge {
  font-size: 20rpx;
  font-weight: 700;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
}
.budget-pct-badge.warning { background: rgba(245, 158, 11, 0.16); color: #d97706; }
.budget-pct-badge.exceeded { background: rgba(239, 68, 68, 0.16); color: #ef4444; }
.budget-remain-text { font-size: 22rpx; color: var(--theme-text-sub, #5a7c9a); font-weight: 600; }
.budget-remain-text.warning { color: #d97706; }
.budget-remain-text.exceeded { color: #ef4444; }
.budget-track { height: 10rpx; border-radius: 999rpx; background: var(--theme-divider, #ebeff5); overflow: hidden; }
.budget-fill { height: 100%; border-radius: 999rpx; transition: width 0.25s ease; }

.recurring-banner {
  margin-bottom: 16rpx;
  padding: 16rpx 22rpx;
  border-radius: 20rpx;
  background: var(--theme-badge-bg, rgba(255, 240, 246, 0.92));
  border: 1rpx solid var(--theme-accent-solid, rgba(255, 107, 157, 0.24));
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.recurring-banner-left { display: flex; align-items: center; gap: 10rpx; }
.recurring-banner-text { font-size: 24rpx; font-weight: 700; color: var(--theme-badge-text, #a9285f); }
.recurring-banner-action { font-size: 23rpx; font-weight: 700; color: var(--theme-accent-solid, #ff6b9d); }

.member-filter-scroll { width: 100%; margin-bottom: 18rpx; white-space: nowrap; }
.member-filter-row { display: inline-flex; align-items: center; gap: 12rpx; padding: 2rpx 4rpx; }
.member-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.72));
  color: var(--theme-text-sub, #4b6884);
  font-size: 23rpx;
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.9));
}
.member-chip.active { background: var(--theme-accent, #4e8587); color: var(--theme-accent-text, #fff); border-color: transparent; }
.member-chip-avatar {
  width: 34rpx;
  height: 34rpx;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  line-height: 1;
  border-radius: 50%;
  background: var(--theme-badge-bg, #e6f3f0);
  color: var(--theme-badge-text, #3f7678);
  font-size: 19rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.member-chip.active .member-chip-avatar { background: rgba(255, 255, 255, 0.25); color: #fff; }
.member-chip-name { font-weight: 600; }
.member-chip-amt { font-size: 21rpx; opacity: 0.85; }

.toolbar-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20rpx;
  gap: 16rpx;
}
.view-tabs {
  display: flex;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.55));
  border: 1rpx solid var(--theme-card-border, transparent);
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
  color: var(--theme-text-sub, #5a7c9a);
}
.view-tab.active {
  background: var(--theme-card-solid, #fff);
  color: var(--theme-accent-solid, #ff6b9d);
  box-shadow: var(--theme-card-shadow, 0 4rpx 12rpx rgba(90, 124, 154, 0.12));
}
.type-filters { display: flex; gap: 10rpx; }
.filter-chip {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  font-size: 24rpx;
  color: var(--theme-text-sub, #5a7c9a);
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.5));
  border: 1rpx solid var(--theme-card-border, transparent);
}
.filter-chip.active { background: var(--theme-accent, #5a7c9a); border-color: transparent; color: var(--theme-accent-text, #fff); font-weight: 600; }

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
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.78));
  color: var(--theme-text-sub, #4b6884);
  font-size: 22rpx;
  font-weight: 600;
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.9));
}
.quick-tool-pill.active {
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  border-color: var(--theme-accent-solid, rgba(255, 107, 157, 0.35));
}
.tool-dot {
  position: absolute;
  top: 8rpx;
  right: 10rpx;
  width: 12rpx;
  height: 12rpx;
  border-radius: 50%;
  background: #ef4444;
}

.quick-entry-strip {
  margin-bottom: 18rpx;
  padding: 16rpx 18rpx 14rpx;
  border-radius: 24rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.82));
  border: 1rpx solid var(--theme-card-border, transparent);
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(90, 124, 154, 0.07));
}
.quick-entry-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12rpx;
}
.quick-entry-title-row { display: flex; align-items: center; gap: 8rpx; }
.quick-entry-title { font-size: 24rpx; font-weight: 800; color: var(--theme-text-main, #334e68); }
.quick-entry-sub { font-size: 20rpx; color: var(--theme-text-muted, #7c95aa); }
.quick-entry-manage { font-size: 22rpx; font-weight: 700; color: var(--theme-text-sub, #5a7c9a); }
.quick-entry-scroll { width: 100%; white-space: nowrap; }
.quick-entry-row { display: inline-flex; align-items: center; gap: 12rpx; padding: 2rpx 2rpx 4rpx; }
.quick-entry-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 16rpx 10rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #ffffff);
  border: 1.5rpx solid var(--theme-card-border, #f1dce6);
  box-shadow: var(--theme-card-shadow, 0 4rpx 12rpx rgba(255, 107, 157, 0.08));
}
.quick-entry-chip.busy { opacity: 0.55; }
.quick-entry-chip.income { border-color: rgba(16, 185, 129, 0.35); }
.quick-entry-icon {
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.quick-entry-name { font-size: 24rpx; font-weight: 700; color: var(--theme-text-main, #334e68); }
.quick-entry-amt { font-size: 23rpx; font-weight: 800; color: var(--theme-accent-solid, #d64580); }
.quick-entry-amt.income { color: var(--theme-inc-color, #16a34a); }
.quick-entry-add {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  padding: 12rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff1f6);
  border: 1.5rpx dashed var(--theme-accent-solid, #ff9ec2);
  color: var(--theme-badge-text, #d64580);
  font-size: 23rpx;
  font-weight: 700;
}

.search-filter-card {
  margin-bottom: 18rpx;
  padding: 16rpx;
  border-radius: 22rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.88));
  border: 1rpx solid var(--theme-card-border, transparent);
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(90, 124, 154, 0.08));
}
.search-input-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  padding: 10rpx 16rpx;
  border-radius: 16rpx;
  background: var(--theme-input-bg, #f4f7fb);
  border: 1rpx solid var(--theme-input-border, transparent);
  margin-bottom: 12rpx;
}
.search-input { flex: 1; font-size: 25rpx; color: var(--theme-text-main, #2c3e50); }
.search-clear { font-size: 23rpx; color: var(--theme-accent-solid, #ff6b9d); font-weight: 700; padding: 4rpx 8rpx; }
.cat-filter-scroll { width: 100%; }
.cat-filter-row { display: flex; align-items: center; gap: 10rpx; padding-bottom: 2rpx; }
.cat-filter-chip {
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f4f7fb);
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 22rpx;
  font-weight: 600;
  border: 1rpx solid transparent;
}
.cat-filter-chip.active { background: var(--theme-badge-bg, #fff0f6); color: var(--theme-badge-text, #d64580); border: 1rpx solid var(--theme-accent-solid, #ff9eb5); }
.sub-filter-row {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
  margin-top: 12rpx;
  padding-top: 12rpx;
  border-top: 1rpx dashed var(--theme-divider, #e4edf5);
}
.sub-filter-chip {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f4f7fb);
  border: 1.5rpx solid transparent;
  color: var(--theme-text-sub, #55708a);
  font-size: 22rpx;
  font-weight: 600;
}
.sub-filter-chip.active { background: var(--theme-badge-bg, #fff0f6); border-color: var(--theme-accent-solid, #ff6b9d); color: var(--theme-badge-text, #d64580); font-weight: 700; }

.calendar-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.85));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 26rpx;
  padding: 20rpx 16rpx;
  margin-bottom: 24rpx;
  box-shadow: var(--theme-card-shadow, 0 8rpx 24rpx rgba(90, 124, 154, 0.08));
}
.calendar-weekdays { display: grid; grid-template-columns: repeat(7, 1fr); margin-bottom: 10rpx; }
.weekday-cell { text-align: center; font-size: 22rpx; color: var(--theme-text-muted, #7a93aa); font-weight: 600; }
.calendar-grid { display: grid; grid-template-columns: repeat(7, 1fr); gap: 8rpx; }
.cal-cell {
  min-height: 92rpx;
  border-radius: 16rpx;
  padding: 8rpx 4rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: flex-start;
  background: var(--theme-surface-soft, rgba(248, 250, 252, 0.7));
}
.cal-cell.empty { background: transparent; }
.cal-cell.today { border: 2rpx solid var(--theme-accent-solid, #ff9a9e); }
.cal-cell.has-data { background: var(--theme-badge-bg, rgba(255, 241, 246, 0.78)); }
.cal-cell.is-nospend {
  background: rgba(31, 138, 76, 0.11);
  border: 1rpx solid rgba(31, 138, 76, 0.28);
}
.cal-cell.selected { background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%)); }
.cal-cell.selected .cal-day,
.cal-cell.selected .cal-expense,
.cal-cell.selected .cal-income,
.cal-cell.selected .cal-nospend { color: var(--theme-accent-text, #fff); }
.cal-day { font-size: 24rpx; font-weight: 700; color: var(--theme-text-main, #3c5873); line-height: 1.2; }
.cal-expense { font-size: 18rpx; color: var(--theme-accent-solid, #e05279); margin-top: 4rpx; line-height: 1.1; }
.cal-income { font-size: 18rpx; color: var(--theme-inc-color, #1f9d6b); margin-top: 2rpx; line-height: 1.1; }
.cal-nospend {
  margin-top: 4rpx;
  padding: 2rpx 8rpx;
  border-radius: 999rpx;
  background: rgba(31, 138, 76, 0.14);
  color: #1f8a4c;
  font-size: 17rpx;
  font-weight: 700;
  line-height: 1.15;
}
.cal-cell.selected .cal-nospend {
  background: rgba(255, 255, 255, 0.22);
}
.cal-nospend-summary {
  margin-top: 14rpx;
  padding: 10rpx 16rpx;
  border-radius: 14rpx;
  background: rgba(31, 138, 76, 0.08);
}
.cal-nospend-summary-text {
  font-size: 21rpx;
  font-weight: 600;
  color: #1f8a4c;
}
.selected-date-actions {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
}
.nospend-action-pill {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: #1f8a4c;
  color: #ffffff;
  font-size: 22rpx;
  font-weight: 700;
}
.nospend-action-pill.checked {
  background: rgba(31, 138, 76, 0.12);
  color: #1f8a4c;
  border: 1rpx solid rgba(31, 138, 76, 0.3);
}

/* 记账页今日无消费轻提示条 */
.nospend-today-card {
  display: flex;
  align-items: center;
  gap: 16rpx;
  margin-bottom: 18rpx;
  padding: 16rpx 20rpx;
  border-radius: 22rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.9));
  border: 1rpx solid var(--theme-card-border, rgba(31, 138, 76, 0.18));
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(90, 124, 154, 0.07));
}
.nospend-today-card.checked {
  border-color: rgba(31, 138, 76, 0.3);
}
.nospend-today-avatar {
  width: 68rpx;
  height: 68rpx;
  border-radius: 20rpx;
  background: var(--theme-badge-bg, rgba(255, 240, 246, 0.85));
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  overflow: hidden;
}
.nospend-today-img {
  width: 58rpx;
  height: 58rpx;
}
.nospend-today-emoji {
  font-size: 34rpx;
}
.nospend-today-body {
  flex: 1;
  min-width: 0;
}
.nospend-today-title {
  display: block;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
}
.nospend-today-desc {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.nospend-today-arrow {
  flex-shrink: 0;
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #ff6b9d);
}
.empty-nospend-actions {
  margin-top: 22rpx;
  display: flex;
  justify-content: center;
}
.empty-nospend-btn {
  padding: 16rpx 34rpx;
  border-radius: 999rpx;
  background: var(--theme-accent-solid, #1f8a4c);
  color: #ffffff;
  font-size: 25rpx;
  font-weight: 700;
  box-shadow: 0 8rpx 20rpx rgba(15, 23, 42, 0.12);
}
.empty-nospend-btn.checked {
  background: rgba(31, 138, 76, 0.12);
  color: #1f8a4c;
  border: 1rpx solid rgba(31, 138, 76, 0.3);
  box-shadow: none;
}
.selected-date-bar {
  margin-top: 16rpx;
  padding-top: 14rpx;
  border-top: 1rpx solid var(--theme-divider, #eef2f6);
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.selected-date-banner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.88));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-left: 8rpx solid var(--theme-accent-solid, #ff6b9d);
  border-radius: 18rpx;
  padding: 16rpx 20rpx;
  margin-bottom: 18rpx;
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(90, 124, 154, 0.08));
}
.selected-date-left { display: inline-flex; align-items: center; gap: 10rpx; min-width: 0; }
.selected-date-text { font-size: 24rpx; color: var(--theme-text-main, #3c5873); font-weight: 700; }
.clear-date-pill {
  flex-shrink: 0;
  padding: 8rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  border: 1rpx solid var(--theme-accent-solid, rgba(255, 107, 157, 0.28));
  color: var(--theme-badge-text, #d64580);
  font-size: 23rpx;
  font-weight: 700;
}

.select-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.86));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-left: 8rpx solid var(--theme-accent-solid, #ff6b9d);
  border-radius: 16rpx;
  padding: 16rpx 20rpx;
  margin-bottom: 18rpx;
}
.select-banner-text { flex: 1; min-width: 0; font-size: 24rpx; color: var(--theme-text-sub, #5a7c9a); }
.select-banner-all {
  flex-shrink: 0;
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 23rpx;
  font-weight: 700;
}

.state-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.78));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 26rpx;
  padding: 64rpx 36rpx;
  text-align: center;
  color: var(--theme-text-sub, #5a7c9a);
}
.error-card { color: #ef4444; font-weight: 600; }
.empty-icon-ring {
  width: 112rpx;
  height: 112rpx;
  margin: 0 auto 20rpx;
  border-radius: 50%;
  background: var(--theme-badge-bg, linear-gradient(135deg, #fff0f6 0%, #eef7ff 100%));
  display: flex;
  align-items: center;
  justify-content: center;
}
.empty-title { display: block; font-size: 32rpx; font-weight: 700; color: var(--theme-text-main, #3c5873); margin-bottom: 12rpx; }
.empty-desc { display: block; font-size: 26rpx; color: var(--theme-text-muted, #7a93aa); line-height: 1.5; }

.entry-groups { display: flex; flex-direction: column; gap: 22rpx; }
.day-group {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.84));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 26rpx;
  padding: 20rpx 22rpx;
  box-shadow: var(--theme-card-shadow, 0 8rpx 24rpx rgba(90, 124, 154, 0.08));
}
.day-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-bottom: 14rpx;
  margin-bottom: 10rpx;
  border-bottom: 1rpx solid var(--theme-divider, #eef3f7);
}
.day-title { font-size: 26rpx; font-weight: 700; color: var(--theme-text-sub, #4b6884); }
.day-subtotals { display: flex; gap: 14rpx; font-size: 22rpx; }
.day-exp { color: var(--theme-accent-solid, #d9486a); font-weight: 600; }
.day-inc { color: var(--theme-inc-color, #1f9d6b); font-weight: 600; }

.day-list { display: flex; flex-direction: column; }
.entry-swipe-wrap { margin-bottom: 14rpx; border-radius: 18rpx; overflow: hidden; }
.entry-swipe-wrap:last-child { margin-bottom: 0; }
.entry-row {
  display: flex;
  align-items: flex-start;
  gap: 16rpx;
  padding: 12rpx 8rpx;
  border-radius: 18rpx;
  background: var(--theme-card-solid, #ffffff);
}
.entry-row.checked { background: var(--theme-badge-bg, rgba(255, 107, 157, 0.08)); }
.check-box {
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
  border: 2rpx solid var(--theme-input-border, #c4d3e0);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  color: #fff;
  margin-top: 14rpx;
  flex-shrink: 0;
}
.check-box.on { background: var(--theme-accent-solid, #ff6b9d); border-color: var(--theme-accent-solid, #ff6b9d); }
.entry-emoji {
  width: 72rpx;
  height: 72rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, linear-gradient(135deg, #f3f8fc 0%, #fff1f5 100%));
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.entry-main { flex: 1; min-width: 0; }
.entry-top-line { display: flex; justify-content: space-between; align-items: baseline; gap: 12rpx; }
.entry-title {
  font-size: 30rpx;
  font-weight: 600;
  color: var(--theme-text-main, #334e68);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.entry-amt-col {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  flex-shrink: 0;
}
.entry-orig-sub {
  font-size: 20rpx;
  color: var(--theme-text-muted, #8ba0b4);
  margin-top: 2rpx;
}
.member-settlement-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding: 12rpx 18rpx;
  margin: -4rpx 0 16rpx;
  border-radius: 18rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.86));
  border: 1rpx solid var(--theme-card-border, rgba(78, 133, 135, 0.25));
}
.member-settlement-bar.all-members {
  background: var(--theme-card-bg, rgba(236, 253, 245, 0.92));
  border-color: var(--theme-card-border, rgba(15, 118, 110, 0.24));
}
.ms-left {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10rpx;
  min-width: 0;
  flex: 1;
}
.ms-text {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
}
.ms-net-pill {
  font-size: 20rpx;
  font-weight: 800;
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
}
.ms-net-pill.pos {
  background: rgba(16, 185, 129, 0.14);
  color: var(--theme-inc-color, #15803d);
}
.ms-net-pill.neg {
  background: rgba(239, 68, 68, 0.14);
  color: #ef4444;
}
.ms-action {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #0f766e);
  flex-shrink: 0;
}
.ms-view-switch {
  display: inline-flex;
  background: var(--theme-surface-soft, #eef3f8);
  border-radius: 999rpx;
  padding: 4rpx;
  flex-shrink: 0;
}
.ms-switch-opt {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  font-size: 21rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #64748b);
}
.ms-switch-opt.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-accent-solid, #d64580);
  font-weight: 800;
  box-shadow: var(--theme-card-shadow, 0 2rpx 8rpx rgba(90, 124, 154, 0.12));
}
.entry-amount { font-size: 32rpx; font-weight: 800; flex-shrink: 0; }
.entry-amount.expense { color: var(--theme-text-main, #334e68); }
.entry-amount.income { color: var(--theme-inc-color, #1f9d6b); }
.entry-amount.is-excluded { opacity: 0.44; text-decoration: line-through; }
.entry-meta-line { display: flex; justify-content: space-between; align-items: center; margin-top: 8rpx; gap: 8rpx; }
.entry-tags { display: flex; flex-wrap: wrap; gap: 8rpx; align-items: center; }
.tag-recorder {
  font-size: 20rpx;
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #e8f5f3);
  color: var(--theme-badge-text, #367275);
  font-weight: 600;
}
.tag-cat, .tag-pay, .tag-ai, .tag-split, .tag-exclude {
  font-size: 20rpx;
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
}
.tag-cat { background: var(--theme-surface-soft, #edf4fa); color: var(--theme-text-sub, #5a7c9a); }
.tag-pay { background: var(--theme-surface-soft, #f5f7fa); color: var(--theme-text-muted, #7a93aa); }
.tag-exclude {
  background: var(--theme-surface-soft, rgba(148, 163, 184, 0.14));
  border: 1rpx solid var(--theme-divider, rgba(148, 163, 184, 0.24));
  color: var(--theme-text-sub, #5a7c9a);
  opacity: 0.86;
  font-weight: 600;
}
.tag-ai {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  line-height: 1;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
}
.tag-split { background: rgba(16, 185, 129, 0.14); color: var(--theme-inc-color, #168659); font-weight: 600; }
.tag-split.clickable { text-decoration: underline; }
.tag-wallet {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 20rpx;
  font-weight: 700;
  line-height: 1;
}
.tag-wallet-wish {
  display: inline-flex;
  align-items: center;
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: rgba(245, 158, 11, 0.16);
  color: #b45309;
  font-size: 20rpx;
  font-weight: 700;
  line-height: 1;
}
.tag-wallet-wish.borrow {
  background: rgba(239, 68, 68, 0.14);
  color: #dc2626;
}
.entry-note { display: block; margin-top: 8rpx; font-size: 22rpx; color: var(--theme-text-muted, #829ab1); }

.load-more-bar {
  padding: 20rpx 24rpx;
  border-radius: 22rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.78));
  border: 1rpx solid var(--theme-card-border, transparent);
  color: var(--theme-text-sub, #5a7691);
  font-size: 24rpx;
  font-weight: 600;
  text-align: center;
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(90, 124, 154, 0.05));
}
.load-more-end {
  padding: 18rpx 24rpx;
  color: var(--theme-text-muted, #829ab1);
  font-size: 22rpx;
  text-align: center;
}

.bottom-dock {
  position: fixed;
  left: 0;
  right: 0;
  bottom: var(--window-bottom, 0px);
  z-index: 40;
  display: flex;
  align-items: center;
  gap: 14rpx;
  padding: 16rpx 20rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.94));
  backdrop-filter: blur(12px);
  border-top: 1rpx solid var(--theme-card-border, rgba(90, 124, 154, 0.12));
  box-shadow: var(--theme-card-shadow, 0 -8rpx 28rpx rgba(90, 124, 154, 0.1));
}
.select-dock {
  flex-direction: column;
  align-items: stretch;
  gap: 12rpx;
  padding: 14rpx 24rpx 18rpx;
}
.select-dock-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}
.select-all-trigger { display: inline-flex; align-items: center; gap: 10rpx; padding: 4rpx 0; flex-shrink: 0; }
.select-all-trigger.disabled { opacity: 0.45; }
.select-all-box { margin-top: 0; }
.select-all-label { font-size: 25rpx; font-weight: 700; color: var(--theme-text-main, #334e68); }
.select-summary-inline {
  display: flex;
  align-items: baseline;
  gap: 12rpx;
  min-width: 0;
}
.select-count { font-size: 23rpx; color: var(--theme-text-muted, #7a93aa); font-weight: 600; }
.select-total { font-size: 30rpx; font-weight: 800; color: var(--theme-text-main, #334e68); font-variant-numeric: tabular-nums; }
.select-dock-actions {
  display: flex;
  align-items: center;
  gap: 12rpx;
  width: 100%;
}
.dock-danger-btn {
  flex: 0 0 156rpx;
  height: 76rpx;
  border-radius: 999rpx;
  background: rgba(239, 68, 68, 0.14);
  border: 1rpx solid rgba(239, 68, 68, 0.28);
  color: #ef4444;
  font-size: 25rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6rpx;
  transition: transform 0.12s ease;
}
.dock-danger-btn:active { transform: scale(0.97); }
.dock-danger-btn.disabled { opacity: 0.42; pointer-events: none; }
.dock-secondary-btn {
  flex: 1;
  margin: 0;
  padding: 0 20rpx;
  height: 76rpx;
  line-height: 76rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #edf4fa);
  color: var(--theme-text-sub, #4b6884);
  font-size: 25rpx;
  font-weight: 700;
  border: none;
}
.dock-secondary-btn::after { border: none; }
.dock-primary-btn {
  flex: 1.2;
  margin: 0;
  padding: 0 24rpx;
  height: 76rpx;
  line-height: 76rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #fff);
  font-size: 26rpx;
  font-weight: 700;
  border: none;
}
.dock-primary-btn::after { border: none; }

.dock-toggle {
  width: 78rpx;
  height: 78rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f1f6fa);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.voice-hold-btn {
  flex: 1;
  height: 84rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  line-height: 1;
  box-shadow: var(--theme-card-shadow, 0 8rpx 22rpx rgba(255, 126, 179, 0.32));
}
.voice-hold-btn.recording {
  background: linear-gradient(135deg, #e11d48 0%, #f43f5e 100%);
  transform: scale(0.98);
}
.voice-hold-text { color: var(--theme-accent-text, #fff); font-size: 28rpx; font-weight: 700; }

.text-input-wrap {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 10rpx;
  background: var(--theme-input-bg, #f3f7fb);
  border: 1rpx solid var(--theme-input-border, transparent);
  border-radius: 999rpx;
  padding: 6rpx 8rpx 6rpx 20rpx;
  height: 84rpx;
}
.ai-text-input { flex: 1; min-width: 0; font-size: 25rpx; color: var(--theme-text-main, #334e68); }
.ai-text-placeholder { color: var(--theme-text-muted, #8fa3b8); font-size: 24rpx; }
.text-send-btn {
  padding: 0 20rpx;
  height: 68rpx;
  line-height: 68rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #fff);
  font-size: 24rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.manual-btn {
  width: 86rpx;
  height: 78rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #edf5fb);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.manual-label { font-size: 20rpx; color: var(--theme-text-sub, #5a7c9a); margin-top: 2rpx; }

.undo-toast-bar {
  position: fixed;
  left: 28rpx;
  right: 28rpx;
  bottom: 148rpx;
  z-index: 95;
  padding: 18rpx 24rpx;
  border-radius: 22rpx;
  background: rgba(15, 23, 42, 0.94);
  display: flex;
  align-items: center;
  justify-content: space-between;
  box-shadow: 0 10rpx 28rpx rgba(0, 0, 0, 0.24);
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
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 24rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.quick-feedback-actions { display: inline-flex; align-items: center; gap: 12rpx; flex-shrink: 0; }
.quick-feedback-edit {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.16);
  border: 1rpx solid rgba(255, 255, 255, 0.32);
  color: #ffffff;
  font-size: 23rpx;
  font-weight: 700;
}

/* P0/P1 留存与轻引导样式 */
.add-mp-tip {
  position: fixed;
  right: 24rpx;
  z-index: 160;
  max-width: 540rpx;
  padding: 16rpx 20rpx;
  border-radius: 20rpx;
  background: rgba(15, 23, 42, 0.94);
  color: #ffffff;
  display: flex;
  align-items: center;
  gap: 12rpx;
  box-shadow: 0 12rpx 28rpx rgba(15, 23, 42, 0.24);
}
.add-mp-tip-arrow {
  position: absolute;
  top: -10rpx;
  right: 88rpx;
  width: 20rpx;
  height: 20rpx;
  background: rgba(15, 23, 42, 0.94);
  transform: rotate(45deg);
}
.add-mp-tip-text {
  font-size: 23rpx;
  line-height: 1.45;
  color: #ffffff;
  flex: 1;
}
.add-mp-tip-close {
  font-size: 24rpx;
  color: rgba(255, 255, 255, 0.72);
  padding: 4rpx 6rpx;
  flex-shrink: 0;
}

.streak-pill {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, linear-gradient(90deg, #fff1f6, #fff6ec));
  border: 1rpx solid var(--theme-card-border, rgba(255, 112, 166, 0.24));
  color: var(--theme-badge-text, #d64580);
  font-size: 20rpx;
  font-weight: 700;
  line-height: 1.25;
  flex-shrink: 0;
}

.nudge-banner {
  margin-bottom: 16rpx;
  padding: 14rpx 18rpx;
  border-radius: 20rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.88));
  border: 1.5rpx solid var(--theme-card-border, rgba(255, 133, 174, 0.34));
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(90, 124, 154, 0.07));
}
.nudge-banner.budget-nudge {
  border-color: var(--theme-card-border, rgba(78, 133, 135, 0.3));
  background: var(--theme-card-bg, rgba(242, 251, 250, 0.92));
}
.nudge-main {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.nudge-text {
  flex: 1;
  min-width: 0;
  font-size: 23rpx;
  font-weight: 600;
  color: var(--theme-text-main, #334e68);
  line-height: 1.4;
}
.nudge-actions {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  flex-shrink: 0;
}
.nudge-cta {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 22rpx;
  font-weight: 700;
  line-height: 1.3;
}
.nudge-cta.teal {
  background: var(--theme-accent, linear-gradient(135deg, #4e8587 0%, #5da19f 100%));
}
.nudge-cta.share-btn {
  margin: 0;
  border: none;
  height: auto;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.nudge-cta.share-btn::after {
  border: none;
}
.nudge-close {
  font-size: 24rpx;
  color: var(--theme-text-muted, #9cb0c2);
  padding: 4rpx 6rpx;
}

.empty-samples {
  margin-top: 24rpx;
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}
.empty-sample-chip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding: 16rpx 22rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, rgba(255, 255, 255, 0.94));
  border: 1.5rpx solid var(--theme-card-border, rgba(255, 133, 174, 0.32));
  box-shadow: var(--theme-card-shadow, 0 4rpx 12rpx rgba(255, 107, 157, 0.08));
  text-align: left;
}
.empty-sample-text {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
}
.empty-sample-tag {
  flex-shrink: 0;
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 20rpx;
  font-weight: 700;
}
.empty-quick-actions {
  margin-top: 22rpx;
  display: flex;
  gap: 14rpx;
}
.empty-quick-btn {
  flex: 1;
  height: 74rpx;
  border-radius: 999rpx;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  font-size: 25rpx;
  font-weight: 700;
}
.empty-quick-btn.primary {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #ffffff);
  box-shadow: var(--theme-card-shadow, 0 6rpx 16rpx rgba(255, 107, 157, 0.25));
}
.empty-quick-btn.secondary {
  background: var(--theme-surface-soft, #f1f6fa);
  color: var(--theme-text-sub, #4b6884);
  border: 1.5rpx solid var(--theme-input-border, #dbe7f0);
}

.dock-text-tip {
  position: absolute;
  left: 20rpx;
  bottom: 122rpx;
  z-index: 96;
  padding: 10rpx 18rpx;
  border-radius: 18rpx;
  background: rgba(15, 23, 42, 0.92);
  color: #ffffff;
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  box-shadow: 0 8rpx 20rpx rgba(15, 23, 42, 0.2);
}
.dock-text-tip::after {
  content: "";
  position: absolute;
  left: 34rpx;
  bottom: -8rpx;
  width: 16rpx;
  height: 16rpx;
  background: rgba(15, 23, 42, 0.92);
  transform: rotate(45deg);
}
.dock-text-tip-copy {
  font-size: 22rpx;
  font-weight: 600;
  color: #ffffff;
}
.dock-text-tip-close {
  font-size: 22rpx;
  color: rgba(255, 255, 255, 0.72);
  padding: 0 4rpx;
}

.save-feedback-left {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex: 1;
  min-width: 0;
}
.save-feedback-cta {
  flex-shrink: 0;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 23rpx;
  font-weight: 700;
}

.offscreen-canvas {
  position: fixed;
  left: -9999px;
  top: -9999px;
  pointer-events: none;
}

.recording-overlay {
  position: fixed;
  inset: 0;
  z-index: 300;
  background: rgba(15, 23, 42, 0.58);
  display: flex;
  align-items: center;
  justify-content: center;
}
.recording-box {
  width: 540rpx;
  background: var(--theme-card-solid, #fff);
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 32rpx;
  padding: 44rpx 36rpx 36rpx;
  text-align: center;
}
.recording-mic-circle {
  width: 120rpx;
  height: 120rpx;
  margin: 0 auto 18rpx;
  border-radius: 50%;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: var(--theme-card-shadow, 0 12rpx 28rpx rgba(255, 107, 157, 0.35));
}
.recording-mic-circle.warning {
  background: linear-gradient(135deg, #f59e0b 0%, #ef4444 100%);
}
.recording-title { display: block; font-size: 34rpx; font-weight: 800; color: var(--theme-accent-solid, #ff5c8d); }
.recording-countdown { display: block; margin-top: 10rpx; font-size: 26rpx; font-weight: 700; color: #ef4444; }
.recording-hint { display: block; margin-top: 14rpx; font-size: 24rpx; color: var(--theme-text-muted, #7a93aa); line-height: 1.5; }
.recording-actions { display: flex; gap: 20rpx; margin-top: 32rpx; }
.rec-cancel, .rec-done {
  flex: 1;
  height: 76rpx;
  line-height: 76rpx;
  border-radius: 999rpx;
  font-size: 28rpx;
  font-weight: 700;
}
.rec-cancel { background: var(--theme-surface-soft, #f1f5f9); color: var(--theme-text-sub, #5a7c9a); }
.rec-done { background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%)); color: var(--theme-accent-text, #fff); }

/* 一次性左滑手势轻提示条 */
.swipe-hint-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding: 12rpx 18rpx;
  margin-bottom: -10rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, rgba(255, 255, 255, 0.72));
  border: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.swipe-hint-left {
  display: flex;
  align-items: center;
  gap: 8rpx;
  flex: 1;
  min-width: 0;
}
.swipe-hint-text {
  font-size: 21rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #5a7c9a);
  line-height: 1.4;
}
.swipe-hint-close {
  font-size: 24rpx;
  color: var(--theme-text-muted, #829ab1);
  padding: 4rpx 8rpx;
  flex-shrink: 0;
}

/* 左滑「不计入」底部单选弹窗 */
.exclude-sheet-mask {
  position: fixed;
  inset: 0;
  z-index: 1200;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.exclude-sheet-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
}
.exclude-sheet {
  position: relative;
  z-index: 1;
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-text-main, #2f4860);
  border-radius: 34rpx 34rpx 0 0;
  padding: 28rpx 28rpx calc(24rpx + env(safe-area-inset-bottom));
  box-shadow: 0 -12rpx 40rpx rgba(15, 23, 42, 0.16);
}
.exclude-sheet-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16rpx;
  padding-bottom: 20rpx;
  border-bottom: 1rpx solid var(--theme-divider, rgba(148, 163, 184, 0.16));
}
.exclude-sheet-head-copy {
  display: flex;
  flex-direction: column;
  gap: 6rpx;
  min-width: 0;
}
.exclude-sheet-title {
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.exclude-sheet-sub {
  font-size: 23rpx;
  color: var(--theme-text-muted, #7a93aa);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.exclude-sheet-close {
  font-size: 32rpx;
  color: var(--theme-text-muted, #7a93aa);
  padding: 4rpx 8rpx;
  line-height: 1;
}
.exclude-sheet-opts {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  padding: 22rpx 0;
}
.exclude-opt-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18rpx;
  padding: 22rpx 24rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f5f7fb);
  border: 2rpx solid transparent;
}
.exclude-opt-row.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.exclude-opt-row.disabled {
  opacity: 0.6;
}
.exclude-opt-copy {
  display: flex;
  flex-direction: column;
  gap: 6rpx;
  flex: 1;
  min-width: 0;
}
.exclude-opt-title {
  font-size: 28rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.exclude-opt-row.active .exclude-opt-title {
  color: var(--theme-badge-text, #d64580);
}
.exclude-opt-desc {
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.4;
}
.exclude-opt-check {
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
  border: 2rpx solid var(--theme-input-border, rgba(148, 163, 184, 0.4));
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-accent-text, #ffffff);
  flex-shrink: 0;
}
.exclude-opt-check.on {
  background: var(--theme-accent-solid, #ff6b9d);
  border-color: transparent;
}
.exclude-sheet-cancel {
  height: 82rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-sub, #5a7c9a);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28rpx;
  font-weight: 700;
}
</style>
