<template>
  <view class="container" :class="themeClass" :style="themeStyle">
    <CustomHeader :title="headerTitle" />

    <!-- 同账本荷包快速切换条（多个荷包时支持左右滑动 + 点击居中） -->
    <view v-if="bookWallets.length > 0" class="switcher-row">
      <scroll-view
        class="switcher-scroll"
        scroll-x
        scroll-with-animation
        :scroll-left="switcherScrollLeft"
        :show-scrollbar="false"
        @scroll="onSwitcherScroll"
      >
        <view class="switcher-inner">
          <view
            v-for="(w, idx) in bookWallets"
            :key="w.id"
            :id="'sw-pill-' + idx"
            class="sw-pill"
            :class="{ active: String(w.id) === String(walletId), archived: w.archived }"
            @tap="switchWallet(w, idx)"
          >
            <AppIcon
              :name="walletVisual(w).icon"
              :color="String(w.id) === String(walletId) ? theme.accentText : walletVisual(w).color"
              :size="22"
            />
            <text>{{ w.name }}{{ w.archived ? "（已归档）" : "" }}</text>
          </view>
        </view>
      </scroll-view>
      <view class="sw-add-btn" @tap="openCreateSheet">
        <AppIcon name="plus" color="#5a7c9a" :size="24" />
      </view>
    </view>

    <!-- 加载中 / 空荷包引导 -->
    <view v-if="loading && !detail" class="state-card">
      <text class="state-text">正在加载荷包数据…</text>
    </view>
    <view v-else-if="!detail" class="state-card">
      <view class="empty-ic-ring">
        <image class="empty-piggy-img" src="/static/icons/piggy-wallet.png" mode="aspectFit" />
      </view>
      <text class="state-title">还没有攒钱荷包</text>
      <text class="state-sub">建一个旅游基金或日常攒钱荷包，每月结余随时转入，记账直接支取</text>
      <view class="state-cta" @tap="openCreateSheet">+ 创建第一个荷包</view>
    </view>

    <template v-else>
      <!-- 荷包核心资产卡 -->
      <view class="hero-card" :class="{ 'has-bg': hasHeroBg }">
        <image
          v-if="hasHeroBg"
          class="hero-bg-image"
          mode="aspectFill"
          :src="heroBgDisplayUrl"
        />
        <view v-if="hasHeroBg" class="hero-bg-overlay"></view>

        <view class="hero-content">
          <view class="hero-top">
            <view class="hero-meta">
              <view
                class="hero-ic-badge"
                :style="hasHeroBg ? {} : { background: currentVisual.bg }"
              >
                <AppIcon
                  :name="currentVisual.icon"
                  :color="hasHeroBg ? '#ffffff' : currentVisual.color"
                  :size="30"
                />
              </view>
              <view class="hero-name-col">
                <view class="hero-name-row">
                  <text class="hero-name">{{ detail.wallet.name }}</text>
                  <text class="hero-book-tag">{{ detail.bookName }}</text>
                  <text v-if="detail.wallet.archived" class="hero-archived-tag">已归档</text>
                </view>
                <view class="hero-bal-label-row">
                  <text class="hero-bal-label">当前余额（元）</text>
                  <view class="privacy-eye-btn pink" @tap.stop="toggleWalletPrivacy">
                    <AppIcon
                      :name="walletPrivacyHidden ? 'eye-off' : 'eye'"
                      :color="hasHeroBg ? '#ffffff' : '#d64580'"
                      :size="22"
                    />
                  </view>
                </view>
              </view>
            </view>
            <view class="hero-top-actions">
              <view class="hero-edit-btn" @tap.stop="openCoverActions">
                <AppIcon name="image" :color="hasHeroBg ? '#ffffff' : '#5a7c9a'" :size="22" />
                <text>封面</text>
              </view>
              <view class="hero-edit-btn" @tap="openEditSheet">
                <AppIcon name="edit" :color="hasHeroBg ? '#ffffff' : '#5a7c9a'" :size="22" />
                <text>管理</text>
              </view>
            </view>
          </view>

          <text class="hero-balance">{{ formatMaskedMoney(detail.wallet.balance, walletPrivacyHidden) }}</text>

          <!-- 可选攒钱目标进度条 -->
          <view v-if="detail.wallet.targetAmount > 0" class="goal-wrap">
            <view class="goal-head">
              <text class="goal-label">
                攒钱目标 {{ formatMaskedMoney(detail.wallet.targetAmount, walletPrivacyHidden) }}
              </text>
              <text class="goal-pct">已达成 {{ detail.wallet.progressPercent }}%</text>
            </view>
            <view class="goal-track">
              <view
                class="goal-fill"
                :style="{
                  width: Math.min(100, Number(detail.wallet.progressPercent || 0)) + '%',
                  background: hasHeroBg ? 'linear-gradient(90deg, #ff9ac1 0%, #ffffff 100%)' : currentVisual.color,
                }"
              ></view>
            </view>
          </view>

          <view class="hero-stats-row">
            <view class="hero-stat-item">
              <text class="hs-label">累计存入</text>
              <text class="hs-val inc">{{ formatMaskedMoney(detail.wallet.totalDeposited, walletPrivacyHidden) }}</text>
            </view>
            <view class="hero-stat-item">
              <text class="hs-label">累计支取</text>
              <text class="hs-val">{{ formatMaskedMoney(detail.wallet.totalWithdrawn, walletPrivacyHidden) }}</text>
            </view>
            <view v-if="detail.wallet.monthlyPlanAmount > 0" class="hero-stat-item">
              <text class="hs-label">月定存计划</text>
              <text class="hs-val">{{ formatMaskedMoney(detail.wallet.monthlyPlanAmount, walletPrivacyHidden) }}</text>
            </view>
          </view>

          <view v-if="!detail.wallet.archived" class="hero-actions">
            <view class="hero-btn primary" @tap="openDepositSheet">
              <AppIcon name="plus" :color="theme.accentText" :size="26" />
              <text>存入一笔</text>
            </view>
            <view class="hero-btn secondary" @tap="openWithdrawSheet">
              <text>取回 / 转出</text>
            </view>
          </view>
          <view v-else class="archived-banner">
            <text>此荷包已归档，记账支取入口已隐藏；历史余额与明细完整保留。</text>
          </view>
        </view>
      </view>

      <!-- 按月筛选 + 成员存入统计卡 -->
      <view class="period-card">
        <view class="period-head">
          <view v-if="scope === 'MONTH'" class="month-nav">
            <view class="m-arrow" @tap="shiftMonth(-1)">
              <AppIcon name="chevron-left" color="#5a7c9a" :size="26" :stroke-width="2.4" />
            </view>
            <picker mode="date" fields="month" :value="pickerMonthValue" @change="onMonthPick">
              <view class="m-pill">
                <text class="m-text">{{ year }}年{{ month }}月</text>
                <AppIcon name="chevron-down" color="#5a7c9a" :size="20" />
              </view>
            </picker>
            <view class="m-arrow" @tap="shiftMonth(1)">
              <AppIcon name="chevron-right" color="#5a7c9a" :size="26" :stroke-width="2.4" />
            </view>
          </view>
          <text v-else class="all-period-title">全部月份汇总</text>

          <view class="scope-seg">
            <text class="scope-opt" :class="{ active: scope === 'MONTH' }" @tap="setScope('MONTH')">按月</text>
            <text class="scope-opt" :class="{ active: scope === 'ALL' }" @tap="setScope('ALL')">全部</text>
          </view>
        </view>

        <view class="period-kpi">
          <view class="kpi-col">
            <text class="kpi-label">{{ scope === "MONTH" ? "本月存入" : "总存入" }}</text>
            <text class="kpi-val inc">{{ formatMaskedMoney(detail.periodDeposited, walletPrivacyHidden, "+¥") }}</text>
          </view>
          <view class="kpi-col">
            <text class="kpi-label">{{ scope === "MONTH" ? "本月支取" : "总支取" }}</text>
            <text class="kpi-val exp">{{ formatMaskedMoney(detail.periodWithdrawn, walletPrivacyHidden, "-¥") }}</text>
          </view>
          <view class="kpi-col">
            <text class="kpi-label">{{ scope === "MONTH" ? "本月净增" : "累计净留存" }}</text>
            <text class="kpi-val">
              {{
                walletPrivacyHidden
                  ? "****"
                  : `${Number(detail.periodNetChange || 0) >= 0 ? "+" : "-"}¥${formatMoney(Math.abs(Number(detail.periodNetChange || 0)))}`
              }}
            </text>
          </view>
        </view>

        <!-- 共享账本成员存入明细胶囊 -->
        <view v-if="!detail.personal && detail.memberDeposits?.length" class="member-section">
          <text class="member-sec-label">{{ scope === "MONTH" ? `${month}月成员存入` : "成员累计存入" }}（点击按人筛选）</text>
          <scroll-view
            class="member-scroll"
            scroll-x
            scroll-with-animation
            :scroll-left="walletMemberScrollLeft"
            :show-scrollbar="false"
            @scroll="onWalletMemberScroll"
          >
            <view class="member-row">
              <view
                id="wallet-member-all"
                class="member-chip"
                :class="{ active: selectedMemberId === null }"
                @tap="selectMember(null)"
              >
                <text>全部成员</text>
              </view>
              <view
                v-for="m in detail.memberDeposits"
                :key="m.accountId"
                :id="'wallet-member-' + m.accountId"
                class="member-chip"
                :class="{ active: String(selectedMemberId) === String(m.accountId) }"
                @tap="selectMember(m.accountId)"
              >
                <text class="mc-name">{{ m.displayName }}</text>
                <text class="mc-amt">{{ formatMaskedMoney(m.depositedAmount, walletPrivacyHidden, "+¥", true) }}</text>
              </view>
            </view>
          </scroll-view>
        </view>
      </view>

      <!-- 类型筛选 -->
      <view class="tx-filter-row">
        <view
          v-for="opt in txTypeOptions"
          :key="opt.value"
          class="tx-chip"
          :class="{ active: selectedTxType === opt.value }"
          @tap="selectTxType(opt.value)"
        >
          <text>{{ opt.label }}</text>
        </view>
      </view>

      <!-- 变动明细列表 -->
      <view class="tx-list-card">
        <view class="tx-list-head">
          <text class="tx-list-title">
            {{ scope === "MONTH" ? `${year}年${month}月明细` : "全部资金明细" }}
          </text>
          <text class="tx-list-count">共 {{ detail.transactions.length }} 笔</text>
        </view>

        <view v-if="!detail.transactions.length" class="tx-empty">
          <text>{{ scope === "MONTH" ? `${year}年${month}月暂无存取记录` : "暂无存取记录，点击上方「存入一笔」开始攒钱吧" }}</text>
        </view>

        <view v-else class="tx-items">
          <view v-for="tx in detail.transactions" :key="tx.id" class="tx-row">
            <view class="tx-left">
              <view class="tx-ic" :class="txIconClass(tx)">
                <AppIcon :name="txIconName(tx)" :color="txIconColor(tx)" :size="28" />
              </view>
              <view class="tx-info">
                <text class="tx-title">{{ tx.title }}</text>
                <view class="tx-tags">
                  <text class="tx-tag">{{ formatShortDate(tx.txDate) }}</text>
                  <text class="tx-tag" :class="txSourceTagClass(tx)">{{ formatTxSourceTag(tx) }}</text>
                  <text v-if="!detail.personal && tx.operatorName" class="tx-tag">
                    {{ tx.txType === "DEPOSIT" ? `${tx.operatorName}存入` : `${tx.operatorName}操作` }}
                  </text>
                </view>
                <text v-if="tx.note" class="tx-note">{{ tx.note }}</text>
              </view>
            </view>
            <view class="tx-right">
              <text class="tx-amt" :class="{ inc: tx.txType === 'DEPOSIT' }">
                {{
                  walletPrivacyHidden
                    ? "****"
                    : `${tx.txType === "DEPOSIT" ? "+" : "-"}¥${formatMoney(tx.amount)}`
                }}
              </text>
              <text class="tx-bal">
                {{ walletPrivacyHidden ? "余额 ****" : `余 ¥${formatMoney(tx.balanceAfter)}` }}
              </text>
              <text v-if="tx.canDelete" class="tx-del-link" @tap.stop="confirmDeleteTx(tx)">撤销</text>
            </view>
          </view>
        </view>
      </view>
    </template>

    <!-- ==================== 弹窗 1：存入一笔（本人结余转入 / 直接存入） ==================== -->
    <view v-if="depositVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="depositVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <text class="sheet-title">存入「{{ detail?.wallet?.name }}」</text>
          <text class="sheet-close" @tap="depositVisible = false">✕</text>
        </view>

        <view class="sheet-body">
          <view class="source-tabs">
            <view
              class="source-tab"
              :class="{ active: depositForm.sourceType === 'MONTHLY_SURPLUS' }"
              @tap="switchDepositSource('MONTHLY_SURPLUS')"
            >从某月结余转入</view>
            <view
              class="source-tab"
              :class="{ active: depositForm.sourceType === 'DIRECT' }"
              @tap="switchDepositSource('DIRECT')"
            >直接存入</view>
          </view>

          <!-- 本人结余限额透明面板 -->
          <view v-if="depositForm.sourceType === 'MONTHLY_SURPLUS'" class="surplus-box">
            <view class="surplus-head">
              <text class="surplus-title">结余所属月份</text>
              <view class="month-nav compact">
                <view class="m-arrow sm" @tap="shiftSurplusMonth(-1)">‹</view>
                <picker mode="date" fields="month" :value="surplusPickerValue" @change="onSurplusMonthPick">
                  <text class="m-pill sm">{{ depositForm.sourceYear }}年{{ depositForm.sourceMonth }}月 ▾</text>
                </picker>
                <view class="m-arrow sm" @tap="shiftSurplusMonth(1)">›</view>
              </view>
            </view>

            <view v-if="surplusLoading" class="surplus-loading">正在计算本人当月剩余可转结余…</view>
            <template v-else-if="surplusInfo">
              <view class="surplus-main-row">
                <view>
                  <text class="surplus-sub">本人该月剩余可转结余</text>
                  <text class="surplus-avail" :class="{ zero: Number(surplusInfo.availableSurplus || 0) <= 0 }">
                    ¥{{ formatMoney(surplusInfo.availableSurplus) }}
                  </text>
                </view>
                <view
                  v-if="Number(surplusInfo.availableSurplus || 0) > 0"
                  class="surplus-fill-btn"
                  @tap="fillAllSurplus"
                >全部转入</view>
              </view>
              <text class="surplus-detail">
                本人收入 ¥{{ formatMoney(surplusInfo.myIncome) }} − 日常支出 ¥{{ formatMoney(surplusInfo.myNonWalletExpense) }} − 已转入各荷包 ¥{{ formatMoney(surplusInfo.alreadyTransferred) }}
              </text>
              <text v-if="Number(surplusInfo.availableSurplus || 0) <= 0" class="surplus-zero-tip">
                该月本人无剩余可转结余（可切换其他月份，或切上方「直接存入」）
              </text>
            </template>
          </view>
          <view v-else class="direct-tip-box">
            <text>直接存入不受当月记账收入/结余限制，也不会计入账本日常支出。</text>
          </view>

          <view class="field-group">
            <text class="field-label">存入金额（元）</text>
            <view class="amt-input-box">
              <text class="amt-prefix">¥</text>
              <input
                v-model="depositForm.amount"
                type="digit"
                class="amt-input"
                placeholder="0.00"
              />
            </view>
            <text v-if="depositOverLimitText" class="field-error">{{ depositOverLimitText }}</text>
          </view>

          <view class="field-row-2">
            <view class="field-group half">
              <text class="field-label">存入日期</text>
              <picker mode="date" :value="depositForm.txDate" @change="(e) => (depositForm.txDate = e.detail.value)">
                <view class="field-picker">{{ depositForm.txDate }}</view>
              </picker>
            </view>
            <view class="field-group half">
              <text class="field-label">标题（可选）</text>
              <input v-model="depositForm.title" class="field-input" placeholder="如：12月旅游基金" />
            </view>
          </view>

          <view class="field-group">
            <text class="field-label">备注（可选）</text>
            <input v-model="depositForm.note" class="field-input" placeholder="记录存入说明" />
          </view>
        </view>

        <view class="sheet-footer">
          <view class="btn-cancel" @tap="depositVisible = false">取消</view>
          <view
            class="btn-confirm"
            :class="{ disabled: depositing || Boolean(depositOverLimitText) }"
            @tap="submitDeposit"
          >{{ depositing ? "存入中…" : "确认存入" }}</view>
        </view>
      </view>
    </view>

    <!-- ==================== 弹窗 2：取回 / 手动转出 ==================== -->
    <view v-if="withdrawVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="withdrawVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <text class="sheet-title">从「{{ detail?.wallet?.name }}」转出</text>
          <text class="sheet-close" @tap="withdrawVisible = false">✕</text>
        </view>
        <view class="sheet-body">
          <view class="withdraw-avail-bar">
            <text>当前可转出余额：¥{{ formatMoney(detail?.wallet?.balance || 0) }}</text>
            <text class="surplus-fill-btn" @tap="fillAllWithdraw">全部转出</text>
          </view>
          <view class="direct-tip-box">
            <text>手动转出仅将资金从荷包取回，不产生记账本消费支出；若需记录消费扣款请直接在记账簿记一笔并选择此荷包。</text>
          </view>
          <view class="field-group">
            <text class="field-label">转出金额（元）</text>
            <view class="amt-input-box">
              <text class="amt-prefix">¥</text>
              <input v-model="withdrawForm.amount" type="digit" class="amt-input" placeholder="0.00" />
            </view>
          </view>
          <view class="field-row-2">
            <view class="field-group half">
              <text class="field-label">转出日期</text>
              <picker mode="date" :value="withdrawForm.txDate" @change="(e) => (withdrawForm.txDate = e.detail.value)">
                <view class="field-picker">{{ withdrawForm.txDate }}</view>
              </picker>
            </view>
            <view class="field-group half">
              <text class="field-label">标题（可选）</text>
              <input v-model="withdrawForm.title" class="field-input" placeholder="如：临时取回" />
            </view>
          </view>
          <view class="field-group">
            <text class="field-label">备注（可选）</text>
            <input v-model="withdrawForm.note" class="field-input" placeholder="说明转出原因" />
          </view>
        </view>
        <view class="sheet-footer">
          <view class="btn-cancel" @tap="withdrawVisible = false">取消</view>
          <view class="btn-confirm" :class="{ disabled: withdrawing }" @tap="submitWithdraw">
            {{ withdrawing ? "处理中…" : "确认转出" }}
          </view>
        </view>
      </view>
    </view>

    <!-- ==================== 弹窗 3：新建 / 编辑荷包 ==================== -->
    <view v-if="formVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="closeFormSheet"></view>
      <view class="modal-sheet tall">
        <view class="sheet-header">
          <text class="sheet-title">{{ isEditMode ? "管理攒钱荷包" : "新建攒钱荷包" }}</text>
          <text class="sheet-close" @tap="closeFormSheet">✕</text>
        </view>
        <scroll-view class="sheet-scroll" scroll-y>
          <view class="sheet-body">
            <!-- 快捷预设（仅新建时显示） -->
            <view v-if="!isEditMode" class="field-group">
              <text class="field-label">常用荷包模板（一键填充）</text>
              <view class="preset-row">
                <view
                  v-for="p in walletPresets"
                  :key="p.name"
                  class="preset-chip"
                  @tap="applyPreset(p)"
                >
                  <AppIcon :name="p.icon" :color="WALLET_COLOR_THEMES[p.color].color" :size="22" />
                  <text>{{ p.name }}</text>
                </view>
              </view>
            </view>

            <view class="field-group">
              <text class="field-label">荷包名称</text>
              <input v-model="walletForm.name" class="field-input" maxlength="60" placeholder="例如：旅游基金、每月攒钱、应急金" />
            </view>

            <view class="field-group">
              <text class="field-label">选择图标</text>
              <view class="icon-pick-grid">
                <view
                  v-for="ic in WALLET_ICON_OPTIONS"
                  :key="ic.name"
                  class="icon-pick-item"
                  :class="{ active: walletForm.icon === ic.name }"
                  @tap="walletForm.icon = ic.name"
                >
                  <AppIcon
                    :name="ic.name"
                    :color="walletForm.icon === ic.name ? activeTheme.color : '#5a7c9a'"
                    :size="30"
                  />
                  <text class="icon-pick-label">{{ ic.label }}</text>
                </view>
              </view>
            </view>

            <view class="field-group">
              <text class="field-label">主题颜色</text>
              <view class="color-row">
                <view
                  v-for="th in colorThemeList"
                  :key="th.key"
                  class="color-chip"
                  :class="{ active: walletForm.color === th.key }"
                  :style="{ borderColor: walletForm.color === th.key ? th.color : 'transparent', background: th.softBg }"
                  @tap="walletForm.color = th.key"
                >
                  <view class="color-dot" :style="{ background: th.color }"></view>
                  <text :style="{ color: th.color }">{{ th.label }}</text>
                </view>
              </view>
            </view>

            <view class="field-group">
              <text class="field-label">荷包大卡封面图（可选，仅在详情大卡展示）</text>
              <view v-if="walletFormBgPreview" class="cover-preview-card">
                <image class="cover-preview-img" mode="aspectFill" :src="walletFormBgPreview" />
                <view class="cover-preview-mask"></view>
                <view class="cover-preview-bar">
                  <text class="cover-preview-status">{{ walletForm.enableBackground ? "已启用封面" : "封面已暂停" }}</text>
                  <view class="cover-preview-btns">
                    <text class="cover-mini-btn" @tap="pickWalletFormCover">更换</text>
                    <text class="cover-mini-btn danger" @tap="removeWalletFormCover">移除</text>
                  </view>
                </view>
              </view>
              <view v-else class="cover-upload-box" @tap="pickWalletFormCover">
                <AppIcon name="image" color="#5a7c9a" :size="30" />
                <text class="cover-upload-title">上传荷包封面图（支持裁剪）</text>
              </view>
              <view v-if="walletForm.background" class="switch-row compact">
                <view class="switch-texts">
                  <text class="switch-title">在详情大卡显示封面图</text>
                </view>
                <AppSwitch
                  :checked="walletForm.enableBackground"
                  color="#ff6b9d"
                  @change="(e) => (walletForm.enableBackground = Boolean(e.detail.value))"
                />
              </view>
            </view>

            <view class="field-row-2">
              <view class="field-group half">
                <text class="field-label">攒钱目标（可选）</text>
                <input v-model="walletForm.targetAmount" type="digit" class="field-input" placeholder="如 5000" />
              </view>
              <view class="field-group half">
                <text class="field-label">每月计划存入（可选）</text>
                <input v-model="walletForm.monthlyPlanAmount" type="digit" class="field-input" placeholder="如 500" />
              </view>
            </view>

            <view class="switch-row">
              <view class="switch-texts">
                <text class="switch-title">支取不占日常月度预算</text>
                <text class="switch-sub">开启后，从该荷包支取的消费仍计入总支出与分类统计，但不会把当月日常预算打红</text>
              </view>
              <AppSwitch
                :checked="walletForm.excludeFromBudget"
                color="#ff6b9d"
                @change="(e) => (walletForm.excludeFromBudget = Boolean(e.detail.value))"
              />
            </view>

            <!-- 编辑模式下的归档/删除区 -->
            <view v-if="isEditMode && detail?.canManage" class="danger-zone">
              <view class="danger-btn neutral" @tap="toggleArchiveWallet">
                {{ detail.wallet.archived ? "恢复此荷包" : "归档隐藏荷包" }}
              </view>
              <view class="danger-btn red" @tap="confirmDeleteWallet">删除荷包</view>
            </view>
          </view>
        </scroll-view>
        <view class="sheet-footer">
          <view class="btn-cancel" @tap="closeFormSheet">取消</view>
          <view class="btn-confirm" :class="{ disabled: savingWallet }" @tap="submitWalletForm">
            {{ savingWallet ? "保存中…" : (isEditMode ? "保存修改" : "确认创建") }}
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, getCurrentInstance, nextTick, ref } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import { useAppTheme } from "@/utils/theme.js";
import { useScrollCenter } from "@/utils/scrollCenter.js";

const { theme, themeClass, themeStyle, syncChrome } = useAppTheme();
const {
  scrollLeft: walletMemberScrollLeft,
  onScroll: onWalletMemberScroll,
  centerById: centerWalletMemberChip,
} = useScrollCenter(".member-scroll");
import dayjs from "dayjs";
import api from "@/api/costSharingApi.js";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import AppSwitch from "@/components/AppSwitch/AppSwitch.vue";
import {
  WALLET_COLOR_THEMES,
  WALLET_ICON_OPTIONS,
  getWalletVisual,
} from "@/utils/icons.js";
import {
  formatMaskedMoney,
  formatMoney,
  isWalletPrivacyHidden,
  pad2,
  setWalletPrivacyHidden,
} from "@/utils/ledger.js";
import {
  chooseCardBackground,
  deleteFromCloud,
  resolveCloudImageUrl,
  uploadImageWithCompress,
} from "@/utils/uploadImage.js";

const pageInstance = getCurrentInstance();
const todayISO = dayjs().format("YYYY-MM-DD");

const bookId = ref(null);
const walletId = ref(null);
const year = ref(dayjs().year());
const month = ref(dayjs().month() + 1);
const scope = ref("MONTH");
const selectedMemberId = ref(null);
const selectedTxType = ref("");

const loading = ref(false);
const bookWallets = ref([]);
const detail = ref(null);
const heroBgDisplayUrl = ref("");
const walletPrivacyHidden = ref(isWalletPrivacyHidden());

const switcherScrollLeft = ref(0);
let actualSwitcherScrollLeft = 0;

// 弹窗状态
const depositVisible = ref(false);
const depositing = ref(false);
const surplusLoading = ref(false);
const surplusInfo = ref(null);
const depositForm = ref({
  sourceType: "MONTHLY_SURPLUS",
  sourceYear: dayjs().year(),
  sourceMonth: dayjs().month() + 1,
  amount: "",
  txDate: todayISO,
  title: "",
  note: "",
});

const withdrawVisible = ref(false);
const withdrawing = ref(false);
const withdrawForm = ref({
  amount: "",
  txDate: todayISO,
  title: "",
  note: "",
});

const formVisible = ref(false);
const isEditMode = ref(false);
const savingWallet = ref(false);
const openedInCreateMode = ref(false);
const walletForm = ref({
  name: "",
  icon: "piggy-bank",
  color: "pink",
  background: "",
  enableBackground: true,
  targetAmount: "",
  monthlyPlanAmount: "",
  excludeFromBudget: true,
});
const walletFormBgPreview = ref("");
const walletFormOriginalBg = ref("");

const colorThemeList = Object.values(WALLET_COLOR_THEMES);
const walletPresets = [
  { name: "旅游基金", icon: "travel", color: "pink" },
  { name: "日常攒钱", icon: "piggy-bank", color: "teal" },
  { name: "应急备用", icon: "shield", color: "blue" },
  { name: "租房储备", icon: "home", color: "amber" },
  { name: "心愿基金", icon: "gift", color: "purple" },
];
const txTypeOptions = [
  { label: "全部", value: "" },
  { label: "存入", value: "DEPOSIT" },
  { label: "记账支取", value: "ENTRY_EXPENSE" },
  { label: "转出", value: "MANUAL_OUT" },
];

const headerTitle = computed(() => detail.value?.wallet?.name || "攒钱荷包");
const hasHeroBg = computed(() => Boolean(heroBgDisplayUrl.value && detail.value?.wallet?.enableBackground !== false));
const currentVisual = computed(() => getWalletVisual(detail.value?.wallet?.icon, detail.value?.wallet?.color));
const activeTheme = computed(() => WALLET_COLOR_THEMES[walletForm.value.color] || WALLET_COLOR_THEMES.pink);
const pickerMonthValue = computed(() => `${year.value}-${pad2(month.value)}`);
const surplusPickerValue = computed(() => `${depositForm.value.sourceYear}-${pad2(depositForm.value.sourceMonth)}`);

const depositOverLimitText = computed(() => {
  if (depositForm.value.sourceType !== "MONTHLY_SURPLUS" || !surplusInfo.value) return "";
  const amt = Number(depositForm.value.amount || 0);
  if (!Number.isFinite(amt) || amt <= 0) return "";
  const avail = Number(surplusInfo.value.availableSurplus || 0);
  if (amt > avail + 0.0001) {
    return `超出本人 ${depositForm.value.sourceYear}年${depositForm.value.sourceMonth}月剩余可转结余（最高 ¥${formatMoney(avail)}）`;
  }
  return "";
});

const walletVisual = (w) => getWalletVisual(w?.icon, w?.color);

const toggleWalletPrivacy = () => {
  walletPrivacyHidden.value = setWalletPrivacyHidden(!walletPrivacyHidden.value);
};

const onSwitcherScroll = (e) => {
  actualSwitcherScrollLeft = Number(e?.detail?.scrollLeft || 0);
};

const centerSwitcherPill = (idx) => {
  nextTick(() => {
    try {
      const query = uni.createSelectorQuery().in(pageInstance?.proxy);
      query.select(".switcher-scroll").boundingClientRect();
      query.select(".switcher-scroll").scrollOffset();
      query.select(`#sw-pill-${idx}`).boundingClientRect();
      query.exec((res) => {
        const sr = res?.[0];
        const so = res?.[1];
        const ir = res?.[2];
        if (!sr || !ir) return;
        const cur = so?.scrollLeft ?? actualSwitcherScrollLeft;
        const center = cur + (ir.left - sr.left) + ir.width / 2;
        const target = Math.max(0, Math.round(center - sr.width / 2));
        switcherScrollLeft.value = target;
      });
    } catch (_) {}
  });
};

const loadBookWallets = async (targetBookId) => {
  if (targetBookId == null) return;
  try {
    const res = await api.ledger.wallets({ bookId: targetBookId, includeArchived: true });
    bookWallets.value = Array.isArray(res?.wallets) ? res.wallets : [];
    const idx = bookWallets.value.findIndex((w) => String(w.id) === String(walletId.value));
    if (idx >= 0) centerSwitcherPill(idx);
  } catch (_) {}
};

const loadDetail = async () => {
  if (!walletId.value) return;
  loading.value = true;
  try {
    const params = {
      year: year.value,
      month: month.value,
      scope: scope.value,
    };
    if (selectedMemberId.value != null) params.memberId = selectedMemberId.value;
    if (selectedTxType.value) params.txType = selectedTxType.value;
    const res = await api.ledger.walletDetail(walletId.value, params);
    detail.value = res;
    heroBgDisplayUrl.value = res?.wallet?.background
      ? await resolveCloudImageUrl(res.wallet.background)
      : "";
    if (res?.wallet?.bookId != null) {
      bookId.value = res.wallet.bookId;
      await loadBookWallets(res.wallet.bookId);
    }
  } catch (_) {
  } finally {
    loading.value = false;
  }
};

const switchWallet = async (w, idx) => {
  if (!w?.id || String(w.id) === String(walletId.value)) return;
  walletId.value = w.id;
  selectedMemberId.value = null;
  selectedTxType.value = "";
  centerSwitcherPill(idx);
  await loadDetail();
};

const setScope = (nextScope) => {
  if (scope.value === nextScope) return;
  scope.value = nextScope;
  loadDetail();
};

const shiftMonth = (delta) => {
  const d = dayjs(`${year.value}-${pad2(month.value)}-01`).add(delta, "month");
  year.value = d.year();
  month.value = d.month() + 1;
  loadDetail();
};

const onMonthPick = (e) => {
  const [y, m] = String(e?.detail?.value || "").split("-").map(Number);
  if (y && m) {
    year.value = y;
    month.value = m;
    loadDetail();
  }
};

const selectMember = (mId) => {
  selectedMemberId.value = mId;
  centerWalletMemberChip(mId == null ? "wallet-member-all" : `wallet-member-${mId}`);
  loadDetail();
};

const selectTxType = (t) => {
  selectedTxType.value = t;
  loadDetail();
};

// ==================== 存入逻辑 ====================
const fetchSurplus = async () => {
  const bId = detail.value?.wallet?.bookId ?? bookId.value;
  if (bId == null) return;
  surplusLoading.value = true;
  try {
    surplusInfo.value = await api.ledger.walletSurplus({
      bookId: bId,
      year: depositForm.value.sourceYear,
      month: depositForm.value.sourceMonth,
    });
  } catch (_) {
    surplusInfo.value = null;
  } finally {
    surplusLoading.value = false;
  }
};

const openDepositSheet = async () => {
  depositForm.value = {
    sourceType: "MONTHLY_SURPLUS",
    sourceYear: year.value,
    sourceMonth: month.value,
    amount: "",
    txDate: todayISO,
    title: "",
    note: "",
  };
  depositVisible.value = true;
  await fetchSurplus();
};

const switchDepositSource = async (src) => {
  depositForm.value.sourceType = src;
  if (src === "MONTHLY_SURPLUS") {
    await fetchSurplus();
  }
};

const shiftSurplusMonth = async (delta) => {
  const d = dayjs(`${depositForm.value.sourceYear}-${pad2(depositForm.value.sourceMonth)}-01`).add(delta, "month");
  depositForm.value.sourceYear = d.year();
  depositForm.value.sourceMonth = d.month() + 1;
  await fetchSurplus();
};

const onSurplusMonthPick = async (e) => {
  const [y, m] = String(e?.detail?.value || "").split("-").map(Number);
  if (y && m) {
    depositForm.value.sourceYear = y;
    depositForm.value.sourceMonth = m;
    await fetchSurplus();
  }
};

const fillAllSurplus = () => {
  const avail = Number(surplusInfo.value?.availableSurplus || 0);
  if (avail > 0) depositForm.value.amount = avail.toFixed(2);
};

const submitDeposit = async () => {
  if (depositing.value || depositOverLimitText.value) return;
  const amt = Number(depositForm.value.amount);
  if (!Number.isFinite(amt) || amt <= 0) {
    uni.showToast({ title: "请输入大于 0 的存入金额", icon: "none" });
    return;
  }
  depositing.value = true;
  try {
    const payload = {
      amount: Number(amt.toFixed(2)),
      sourceType: depositForm.value.sourceType,
      txDate: depositForm.value.txDate || todayISO,
      title: (depositForm.value.title || "").trim(),
      note: (depositForm.value.note || "").trim(),
    };
    if (depositForm.value.sourceType === "MONTHLY_SURPLUS") {
      payload.sourceYear = depositForm.value.sourceYear;
      payload.sourceMonth = depositForm.value.sourceMonth;
    }
    await api.ledger.depositWallet(walletId.value, payload);
    depositVisible.value = false;
    uni.showToast({ title: "已存入荷包", icon: "success" });
    await loadDetail();
  } catch (_) {
  } finally {
    depositing.value = false;
  }
};

// ==================== 转出逻辑 ====================
const openWithdrawSheet = () => {
  withdrawForm.value = {
    amount: "",
    txDate: todayISO,
    title: "",
    note: "",
  };
  withdrawVisible.value = true;
};

const fillAllWithdraw = () => {
  const bal = Number(detail.value?.wallet?.balance || 0);
  if (bal > 0) withdrawForm.value.amount = bal.toFixed(2);
};

const submitWithdraw = async () => {
  if (withdrawing.value) return;
  const amt = Number(withdrawForm.value.amount);
  if (!Number.isFinite(amt) || amt <= 0) {
    uni.showToast({ title: "请输入大于 0 的转出金额", icon: "none" });
    return;
  }
  const bal = Number(detail.value?.wallet?.balance || 0);
  if (amt > bal + 0.0001) {
    uni.showToast({ title: `余额不足（可用 ¥${formatMoney(bal)}）`, icon: "none" });
    return;
  }
  withdrawing.value = true;
  try {
    await api.ledger.withdrawWallet(walletId.value, {
      amount: Number(amt.toFixed(2)),
      txDate: withdrawForm.value.txDate || todayISO,
      title: (withdrawForm.value.title || "").trim(),
      note: (withdrawForm.value.note || "").trim(),
    });
    withdrawVisible.value = false;
    uni.showToast({ title: "已转出", icon: "success" });
    await loadDetail();
  } catch (_) {
  } finally {
    withdrawing.value = false;
  }
};

// ==================== 撤销单条明细 ====================
const confirmDeleteTx = (tx) => {
  if (!tx?.canDelete) return;
  const extra = tx.sourceType === "MONTHLY_SURPLUS"
    ? `撤销后将同步恢复本人 ${tx.sourceYear}年${tx.sourceMonth}月的可转结余额度。`
    : "撤销后将重新计算荷包余额。";
  uni.showModal({
    title: "确认撤销记录",
    content: `确定撤销「${tx.title}（¥${formatMoney(tx.amount)}）」吗？${extra}`,
    confirmColor: "#e11d48",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.deleteWalletTransaction(walletId.value, tx.id);
        uni.showToast({ title: "已撤销", icon: "success" });
        await loadDetail();
      } catch (_) {}
    },
  });
};

// ==================== 荷包封面图配置（复用计算器上传与裁剪逻辑） ====================
const openCoverActions = () => {
  const w = detail.value?.wallet;
  if (!w?.id) return;
  if (!w.background) {
    chooseCardBackground({
      cardType: `wallet:${w.id}`,
      cropWidth: 640,
      cropHeight: 420,
      onDirectSelected: setCardBackground,
    });
    return;
  }
  const enabled = w.enableBackground !== false;
  const actions = [
    {
      label: "更换封面图",
      run: () =>
        chooseCardBackground({
          cardType: `wallet:${w.id}`,
          cropWidth: 640,
          cropHeight: 420,
          onDirectSelected: setCardBackground,
        }),
    },
    {
      label: enabled ? "暂时隐藏封面" : "显示封面图",
      run: () => toggleWalletBackgroundEnabled(!enabled),
    },
    {
      label: "清除封面图",
      run: () => clearWalletBackground(),
    },
  ];
  uni.showActionSheet({
    itemList: actions.map((a) => a.label),
    success: (res) => actions[res.tapIndex]?.run(),
  });
};

const pickWalletFormCover = () => {
  const cardType = isEditMode.value && walletId.value ? `wallet-form:${walletId.value}` : "wallet-form:new";
  chooseCardBackground({
    cardType,
    cropWidth: 640,
    cropHeight: 420,
    onDirectSelected: setCardBackground,
  });
};

const removeWalletFormCover = () => {
  const currentBg = walletForm.value.background;
  if (currentBg && currentBg !== walletFormOriginalBg.value) {
    deleteFromCloud(currentBg).catch(() => {});
  }
  walletForm.value.background = "";
  walletFormBgPreview.value = "";
};

const toggleWalletBackgroundEnabled = async (nextEnabled) => {
  if (!walletId.value) return;
  try {
    await api.ledger.updateWallet(walletId.value, { enableBackground: nextEnabled });
    if (detail.value?.wallet) detail.value.wallet.enableBackground = nextEnabled;
    uni.showToast({ title: nextEnabled ? "已启用封面" : "已隐藏封面", icon: "success" });
  } catch (_) {}
};

const clearWalletBackground = async () => {
  const w = detail.value?.wallet;
  if (!w?.id) return;
  const oldBg = w.background;
  try {
    await api.ledger.updateWallet(w.id, { clearBackground: true, enableBackground: true });
    w.background = null;
    heroBgDisplayUrl.value = "";
    if (oldBg) {
      deleteFromCloud(oldBg).catch((err) => console.error("清理旧荷包封面失败", err));
    }
    uni.showToast({ title: "已清除封面", icon: "success" });
  } catch (_) {}
};

const setCardBackground = async (tempFilePath, cardType = "") => {
  if (!tempFilePath) return;
  const isFormUpload = String(cardType || "").startsWith("wallet-form:");
  try {
    uni.showLoading({ title: "上传中..." });
    const { fileID } = await uploadImageWithCompress(tempFilePath, {
      folder: "wallet-backgrounds",
      slot: "wallet-cover",
      quality: 80,
      needCompress: true,
    });
    const previewUrl = await resolveCloudImageUrl(fileID, { slot: "wallet-cover" });

    if (isFormUpload) {
      const prevTemp = walletForm.value.background;
      if (prevTemp && prevTemp !== walletFormOriginalBg.value && prevTemp !== fileID) {
        deleteFromCloud(prevTemp).catch(() => {});
      }
      walletForm.value.background = fileID;
      walletForm.value.enableBackground = true;
      walletFormBgPreview.value = previewUrl || tempFilePath;
      uni.showToast({ title: "封面已上传，保存后生效", icon: "none" });
      return;
    }

    const targetId = String(cardType || "").startsWith("wallet:")
      ? Number(String(cardType).slice("wallet:".length))
      : walletId.value;
    if (!targetId) throw new Error("荷包不存在");
    const oldBg = detail.value?.wallet?.background;
    await api.ledger.updateWallet(targetId, {
      background: fileID,
      enableBackground: true,
    });
    if (detail.value?.wallet && String(detail.value.wallet.id) === String(targetId)) {
      detail.value.wallet.background = fileID;
      detail.value.wallet.enableBackground = true;
      heroBgDisplayUrl.value = previewUrl || tempFilePath;
    }
    if (oldBg && oldBg !== fileID) {
      deleteFromCloud(oldBg).catch((err) => console.error("清理旧荷包封面失败", err));
    }
    uni.showToast({ title: "封面设置成功", icon: "success" });
  } catch (error) {
    console.error("设置荷包封面失败", error);
    uni.showToast({ title: "设置封面失败，请重试", icon: "none" });
  } finally {
    uni.hideLoading();
  }
};

// ==================== 新建 / 编辑 / 归档 / 删除荷包 ====================
const openCreateSheet = () => {
  isEditMode.value = false;
  walletFormOriginalBg.value = "";
  walletFormBgPreview.value = "";
  walletForm.value = {
    name: "",
    icon: "piggy-bank",
    color: "pink",
    background: "",
    enableBackground: true,
    targetAmount: "",
    monthlyPlanAmount: "",
    excludeFromBudget: true,
  };
  formVisible.value = true;
};

const openEditSheet = async () => {
  if (!detail.value?.wallet) return;
  const w = detail.value.wallet;
  isEditMode.value = true;
  walletFormOriginalBg.value = w.background || "";
  walletFormBgPreview.value = heroBgDisplayUrl.value || (w.background ? await resolveCloudImageUrl(w.background) : "");
  walletForm.value = {
    name: w.name || "",
    icon: w.icon || "piggy-bank",
    color: w.color || "pink",
    background: w.background || "",
    enableBackground: w.enableBackground !== false,
    targetAmount: w.targetAmount ? String(w.targetAmount) : "",
    monthlyPlanAmount: w.monthlyPlanAmount ? String(w.monthlyPlanAmount) : "",
    excludeFromBudget: w.excludeFromBudget !== false,
  };
  formVisible.value = true;
};

const closeFormSheet = () => {
  const unsavedBg = walletForm.value.background;
  if (unsavedBg && unsavedBg !== walletFormOriginalBg.value) {
    deleteFromCloud(unsavedBg).catch(() => {});
  }
  formVisible.value = false;
  if (openedInCreateMode.value && !detail.value) {
    uni.navigateBack({ fail: () => uni.switchTab({ url: "/pages/ledger/index" }) });
  }
};

const applyPreset = (p) => {
  walletForm.value.name = p.name;
  walletForm.value.icon = p.icon;
  walletForm.value.color = p.color;
};

const submitWalletForm = async () => {
  if (savingWallet.value) return;
  const name = (walletForm.value.name || "").trim();
  if (!name) {
    uni.showToast({ title: "请填写荷包名称", icon: "none" });
    return;
  }
  const targetNum = walletForm.value.targetAmount !== "" ? Number(walletForm.value.targetAmount) : null;
  if (targetNum !== null && (!Number.isFinite(targetNum) || targetNum <= 0)) {
    uni.showToast({ title: "目标金额需大于 0", icon: "none" });
    return;
  }
  const planNum = walletForm.value.monthlyPlanAmount !== "" ? Number(walletForm.value.monthlyPlanAmount) : null;
  if (planNum !== null && (!Number.isFinite(planNum) || planNum <= 0)) {
    uni.showToast({ title: "月定存计划金额需大于 0", icon: "none" });
    return;
  }

  savingWallet.value = true;
  try {
    if (isEditMode.value && walletId.value) {
      const oldBg = walletFormOriginalBg.value;
      const nextBg = (walletForm.value.background || "").trim();
      await api.ledger.updateWallet(walletId.value, {
        name,
        icon: walletForm.value.icon,
        color: walletForm.value.color,
        background: nextBg || null,
        clearBackground: !nextBg,
        enableBackground: walletForm.value.enableBackground,
        targetAmount: targetNum,
        clearTargetAmount: targetNum === null,
        monthlyPlanAmount: planNum,
        clearMonthlyPlanAmount: planNum === null,
        excludeFromBudget: walletForm.value.excludeFromBudget,
      });
      if (oldBg && oldBg !== nextBg) {
        deleteFromCloud(oldBg).catch((err) => console.error("清理旧荷包封面失败", err));
      }
      walletFormOriginalBg.value = nextBg;
      formVisible.value = false;
      uni.showToast({ title: "已更新荷包", icon: "success" });
      await loadDetail();
    } else {
      const created = await api.ledger.createWallet({
        bookId: bookId.value,
        name,
        icon: walletForm.value.icon,
        color: walletForm.value.color,
        background: (walletForm.value.background || "").trim() || null,
        enableBackground: walletForm.value.enableBackground,
        targetAmount: targetNum,
        monthlyPlanAmount: planNum,
        excludeFromBudget: walletForm.value.excludeFromBudget,
      });
      walletFormOriginalBg.value = created?.background || "";
      openedInCreateMode.value = false;
      formVisible.value = false;
      walletId.value = created.id;
      uni.showToast({ title: "荷包已创建", icon: "success" });
      await loadDetail();
    }
  } catch (_) {
  } finally {
    savingWallet.value = false;
  }
};

const toggleArchiveWallet = async () => {
  if (!detail.value?.wallet) return;
  const nextArchived = !detail.value.wallet.archived;
  uni.showModal({
    title: nextArchived ? "确认归档荷包" : "恢复荷包",
    content: nextArchived
      ? "归档后将从记账支取选项中隐藏，但历史余额与明细完整保留，随时可恢复。"
      : "恢复后可继续存入资金并在记账时支取。",
    confirmColor: "#ff6b9d",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.updateWallet(walletId.value, { archived: nextArchived });
        formVisible.value = false;
        uni.showToast({ title: nextArchived ? "已归档" : "已恢复", icon: "success" });
        await loadDetail();
      } catch (_) {}
    },
  });
};

const confirmDeleteWallet = () => {
  if (!detail.value?.wallet) return;
  uni.showModal({
    title: "确认删除荷包",
    content: `确定永久删除「${detail.value.wallet.name}」吗？（余额需为 0 且无关联记账支取记录；否则请使用归档）`,
    confirmColor: "#e11d48",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.deleteWallet(walletId.value);
        formVisible.value = false;
        uni.showToast({ title: "已删除荷包", icon: "success" });
        setTimeout(() => {
          uni.navigateBack({ fail: () => uni.switchTab({ url: "/pages/ledger/index" }) });
        }, 400);
      } catch (_) {}
    },
  });
};

// ==================== 格式化辅助 ====================
const formatShortDate = (iso) => {
  const s = String(iso || "");
  return s.length >= 10 ? s.slice(5) : s;
};

const txIconClass = (tx) => {
  if (tx.txType === "DEPOSIT") return "inc";
  if (tx.txType === "ENTRY_EXPENSE") return "exp";
  return "out";
};

const txIconName = (tx) => {
  if (tx.txType === "DEPOSIT") return "plus";
  if (tx.txType === "ENTRY_EXPENSE") return "piggy-bank";
  return "rotate-ccw";
};

const txIconColor = (tx) => {
  if (tx.txType === "DEPOSIT") return "#16a34a";
  if (tx.txType === "ENTRY_EXPENSE") return "#d64580";
  return "#5a7c9a";
};

const txSourceTagClass = (tx) => {
  if (tx.sourceType === "MONTHLY_SURPLUS") return "surplus";
  if (tx.txType === "ENTRY_EXPENSE") return "expense";
  return "";
};

const formatTxSourceTag = (tx) => {
  if (tx.sourceType === "MONTHLY_SURPLUS") {
    return `${tx.sourceMonth || ""}月结余转入`;
  }
  if (tx.sourceType === "DIRECT") return "直接存入";
  if (tx.txType === "ENTRY_EXPENSE") return "记账支取";
  return "手动转出";
};

onLoad(async (options) => {
  walletPrivacyHidden.value = isWalletPrivacyHidden();
  if (options?.year && Number(options.year)) year.value = Number(options.year);
  if (options?.month && Number(options.month)) month.value = Number(options.month);
  if (options?.bookId && Number(options.bookId)) bookId.value = Number(options.bookId);

  if (options?.id && Number(options.id)) {
    walletId.value = Number(options.id);
    await loadDetail();
    if (options?.action === "deposit" && detail.value && !detail.value.wallet.archived) {
      await openDepositSheet();
    }
    return;
  }

  if (options?.mode === "create") {
    openedInCreateMode.value = true;
    await loadBookWallets(bookId.value);
    openCreateSheet();
  }
});

onShow(() => {
  syncChrome(false);
});

defineExpose({
  setCardBackground,
});
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  padding: 0 24rpx calc(60rpx + env(safe-area-inset-bottom));
  box-sizing: border-box;
  background: var(--theme-bg);
}

/* 荷包切换条 */
.switcher-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-bottom: 16rpx;
}
.switcher-scroll {
  flex: 1;
  min-width: 0;
  width: 0;
  white-space: nowrap;
}
.switcher-inner {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  padding: 2rpx 4rpx 2rpx 0;
}
.sw-pill {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 12rpx 22rpx;
  border-radius: 999rpx;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.8));
  border: 1rpx solid var(--theme-card-border, transparent);
  color: var(--theme-text-main, #3c5873);
  font-size: 24rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.sw-pill.active {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  border-color: transparent;
  color: var(--theme-accent-text, #fff);
  box-shadow: var(--theme-card-shadow, 0 6rpx 16rpx rgba(255, 107, 157, 0.25));
}
.sw-pill.archived {
  opacity: 0.65;
}
.sw-add-btn {
  width: 58rpx;
  height: 58rpx;
  border-radius: 50%;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.86));
  border: 1rpx dashed var(--theme-input-border, rgba(90, 124, 154, 0.4));
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.state-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.9));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 28rpx;
  padding: 64rpx 36rpx;
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16rpx;
}
.empty-ic-ring {
  width: 104rpx;
  height: 104rpx;
  border-radius: 28rpx;
  background: var(--theme-badge-bg, #fff3f8);
  display: flex;
  align-items: center;
  justify-content: center;
}
.empty-piggy-img {
  width: 80rpx;
  height: 80rpx;
  display: block;
}
.state-text { font-size: 26rpx; color: var(--theme-text-muted, #7a93aa); }
.state-title { font-size: 32rpx; font-weight: 800; color: var(--theme-text-main, #334e68); }
.state-sub { font-size: 24rpx; color: var(--theme-text-muted, #7a93aa); line-height: 1.6; }
.state-cta {
  margin-top: 8rpx;
  padding: 18rpx 40rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #fff);
  font-size: 27rpx;
  font-weight: 700;
}

/* 资产主卡 */
.hero-card {
  position: relative;
  overflow: hidden;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 28rpx;
  padding: 28rpx 28rpx 24rpx;
  box-shadow: var(--theme-card-shadow, 0 10rpx 30rpx rgba(90, 124, 154, 0.1));
  margin-bottom: 20rpx;
}
.hero-card.has-bg {
  background: #1e293b;
  border: none;
  box-shadow: 0 14rpx 34rpx rgba(24, 39, 58, 0.22);
}
.hero-bg-image {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  border-radius: 28rpx;
  z-index: 0;
}
.hero-bg-overlay {
  position: absolute;
  inset: 0;
  border-radius: 28rpx;
  background: linear-gradient(
    180deg,
    rgba(15, 23, 42, 0.28) 0%,
    rgba(15, 23, 42, 0.48) 54%,
    rgba(15, 23, 42, 0.72) 100%
  );
  z-index: 1;
}
.hero-content {
  position: relative;
  z-index: 2;
}
.hero-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12rpx;
}
.hero-top-actions {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
}
.hero-meta {
  display: flex;
  align-items: center;
  gap: 14rpx;
  min-width: 0;
}
.hero-ic-badge {
  width: 68rpx;
  height: 68rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.hero-name-col { display: flex; flex-direction: column; gap: 6rpx; min-width: 0; }
.hero-name-row { display: flex; align-items: center; gap: 10rpx; flex-wrap: wrap; }
.hero-name { font-size: 30rpx; font-weight: 800; color: var(--theme-text-main, #334e68); }
.hero-book-tag {
  font-size: 20rpx;
  font-weight: 700;
  padding: 3rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #e6f5f2);
  color: var(--theme-badge-text, #2f7d76);
}
.hero-archived-tag {
  font-size: 20rpx;
  font-weight: 700;
  padding: 3rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-muted, #64748b);
}
.hero-bal-label-row { display: flex; align-items: center; gap: 10rpx; }
.hero-bal-label { font-size: 22rpx; color: var(--theme-text-muted, #7a93aa); }
.privacy-eye-btn {
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.privacy-eye-btn.pink { background: var(--theme-badge-bg, rgba(255, 107, 157, 0.13)); }
.hero-edit-btn {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f6fa);
  color: var(--theme-text-sub, #4b6884);
  font-size: 22rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.hero-balance {
  display: block;
  margin-top: 14rpx;
  font-size: 56rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  letter-spacing: -1rpx;
  font-variant-numeric: tabular-nums;
}
.goal-wrap {
  margin-top: 16rpx;
  padding: 14rpx 16rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f8fbfd);
}
.goal-head {
  display: flex;
  justify-content: space-between;
  font-size: 22rpx;
  color: var(--theme-text-sub, #5a7c9a);
  margin-bottom: 10rpx;
}
.goal-pct { color: var(--theme-inc-color, #2f7d76); font-weight: 700; }
.goal-track { height: 10rpx; border-radius: 999rpx; background: var(--theme-divider, #e8eef4); overflow: hidden; }
.goal-fill { height: 100%; border-radius: 999rpx; transition: width 0.25s ease; }

.hero-stats-row {
  display: flex;
  gap: 16rpx;
  margin-top: 18rpx;
  padding-top: 16rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.1));
}
.hero-stat-item { flex: 1; display: flex; flex-direction: column; gap: 4rpx; }
.hs-label { font-size: 21rpx; color: var(--theme-text-muted, #7a93aa); }
.hs-val { font-size: 26rpx; font-weight: 800; color: var(--theme-text-main, #3c5873); font-variant-numeric: tabular-nums; }
.hs-val.inc { color: var(--theme-inc-color, #16a34a); }

.hero-actions {
  display: grid;
  grid-template-columns: 1.45fr 1fr;
  gap: 16rpx;
  margin-top: 22rpx;
}
.hero-btn {
  height: 82rpx;
  border-radius: 999rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  font-size: 27rpx;
  font-weight: 700;
}
.hero-btn.primary {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #fff);
  box-shadow: var(--theme-card-shadow, 0 8rpx 20rpx rgba(255, 107, 157, 0.28));
}
.hero-btn.secondary {
  background: var(--theme-surface-soft, #f1f6fa);
  color: var(--theme-text-sub, #4b6884);
}
.archived-banner {
  margin-top: 18rpx;
  padding: 14rpx 18rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  font-size: 22rpx;
  color: var(--theme-text-muted, #64748b);
  line-height: 1.5;
}

/* 荷包大卡有封面图时的浅色可读性覆盖 */
.hero-card.has-bg .hero-ic-badge {
  background: rgba(255, 255, 255, 0.22);
  border: 1rpx solid rgba(255, 255, 255, 0.34);
  backdrop-filter: blur(8px);
}
.hero-card.has-bg .hero-name {
  color: #ffffff;
  text-shadow: 0 2rpx 8rpx rgba(15, 23, 42, 0.38);
}
.hero-card.has-bg .hero-book-tag,
.hero-card.has-bg .hero-archived-tag {
  background: rgba(255, 255, 255, 0.22);
  color: #ffffff;
  border: 1rpx solid rgba(255, 255, 255, 0.3);
}
.hero-card.has-bg .hero-bal-label {
  color: rgba(255, 255, 255, 0.86);
}
.hero-card.has-bg .privacy-eye-btn.pink {
  background: rgba(255, 255, 255, 0.22);
}
.hero-card.has-bg .hero-edit-btn {
  background: rgba(15, 23, 42, 0.36);
  color: #ffffff;
  border: 1rpx solid rgba(255, 255, 255, 0.32);
}
.hero-card.has-bg .hero-balance {
  color: #ffffff;
  text-shadow: 0 3rpx 12rpx rgba(15, 23, 42, 0.42);
}
.hero-card.has-bg .goal-wrap {
  background: rgba(15, 23, 42, 0.34);
  border: 1rpx solid rgba(255, 255, 255, 0.2);
}
.hero-card.has-bg .goal-label {
  color: rgba(255, 255, 255, 0.9);
}
.hero-card.has-bg .goal-pct {
  color: #ffd1e3;
}
.hero-card.has-bg .goal-track {
  background: rgba(255, 255, 255, 0.24);
}
.hero-card.has-bg .hero-stats-row {
  border-top-color: rgba(255, 255, 255, 0.22);
}
.hero-card.has-bg .hs-label {
  color: rgba(255, 255, 255, 0.8);
}
.hero-card.has-bg .hs-val {
  color: #ffffff;
}
.hero-card.has-bg .hs-val.inc {
  color: #86efac;
}
.hero-card.has-bg .hero-btn.secondary {
  background: rgba(255, 255, 255, 0.22);
  color: #ffffff;
  border: 1rpx solid rgba(255, 255, 255, 0.34);
}
.hero-card.has-bg .archived-banner {
  background: rgba(15, 23, 42, 0.42);
  color: rgba(255, 255, 255, 0.9);
}

/* 按月统计 + 成员存入 */
.period-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.88));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 26rpx;
  padding: 22rpx 24rpx;
  box-shadow: var(--theme-card-shadow, 0 8rpx 24rpx rgba(90, 124, 154, 0.08));
  margin-bottom: 18rpx;
}
.period-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-bottom: 18rpx;
}
.month-nav { display: flex; align-items: center; gap: 10rpx; }
.month-nav.compact { gap: 8rpx; }
.m-arrow {
  width: 50rpx;
  height: 50rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f2f6fa);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: var(--theme-text-sub, #5a7c9a);
  font-weight: 700;
}
.m-arrow.sm { width: 42rpx; height: 42rpx; font-size: 26rpx; }
.m-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f2f6fa);
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #3c5873);
  font-variant-numeric: tabular-nums;
}
.m-pill.sm { padding: 6rpx 14rpx; font-size: 23rpx; }
.all-period-title { font-size: 28rpx; font-weight: 800; color: var(--theme-text-main, #3c5873); }
.scope-seg {
  display: inline-flex;
  background: var(--theme-surface-soft, #edf3f8);
  border-radius: 999rpx;
  padding: 4rpx;
  gap: 4rpx;
}
.scope-opt {
  padding: 8rpx 20rpx;
  border-radius: 999rpx;
  font-size: 23rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #5a7c9a);
}
.scope-opt.active {
  background: var(--theme-card-solid, #fff);
  color: var(--theme-accent-solid, #ff6b9d);
  font-weight: 700;
  box-shadow: var(--theme-card-shadow, 0 2rpx 8rpx rgba(90, 124, 154, 0.12));
}

.period-kpi {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12rpx;
  padding: 16rpx 14rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f8fbfd);
  text-align: center;
}
.kpi-col { display: flex; flex-direction: column; gap: 6rpx; }
.kpi-label { font-size: 21rpx; color: var(--theme-text-muted, #7a93aa); }
.kpi-val { font-size: 26rpx; font-weight: 800; color: var(--theme-text-main, #334e68); font-variant-numeric: tabular-nums; }
.kpi-val.inc { color: var(--theme-inc-color, #16a34a); }
.kpi-val.exp { color: var(--theme-accent-solid, #d64580); }

.member-section { margin-top: 18rpx; }
.member-sec-label { display: block; font-size: 21rpx; color: var(--theme-text-muted, #7a93aa); margin-bottom: 10rpx; }
.member-scroll { width: 100%; white-space: nowrap; }
.member-row { display: inline-flex; align-items: center; gap: 12rpx; }
.member-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f4f8fb);
  border: 1rpx solid var(--theme-input-border, rgba(90, 124, 154, 0.14));
  font-size: 23rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #4b6884);
}
.member-chip.active {
  background: var(--theme-accent, #3c5873);
  border-color: transparent;
  color: var(--theme-accent-text, #fff);
}
.mc-amt { color: var(--theme-inc-color, #16a34a); font-weight: 700; font-variant-numeric: tabular-nums; }
.member-chip.active .mc-amt { color: #dcfce7; }

/* 类型筛选 */
.tx-filter-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-bottom: 16rpx;
}
.tx-chip {
  padding: 10rpx 22rpx;
  border-radius: 999rpx;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.78));
  border: 1rpx solid var(--theme-card-border, transparent);
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 23rpx;
  font-weight: 600;
}
.tx-chip.active {
  background: var(--theme-accent, #3c5873);
  border-color: transparent;
  color: var(--theme-accent-text, #fff);
  font-weight: 700;
}

/* 明细卡片 */
.tx-list-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.9));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 26rpx;
  padding: 22rpx 24rpx;
  box-shadow: var(--theme-card-shadow, 0 8rpx 24rpx rgba(90, 124, 154, 0.08));
}
.tx-list-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16rpx;
}
.tx-list-title { font-size: 26rpx; font-weight: 800; color: var(--theme-text-main, #3c5873); }
.tx-list-count { font-size: 22rpx; color: var(--theme-text-muted, #7a93aa); }
.tx-empty { padding: 48rpx 16rpx; text-align: center; font-size: 24rpx; color: var(--theme-text-muted, #829ab1); }
.tx-items { display: flex; flex-direction: column; gap: 18rpx; }
.tx-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14rpx;
  padding-bottom: 18rpx;
  border-bottom: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.09));
}
.tx-row:last-child { padding-bottom: 0; border-bottom: none; }
.tx-left { display: flex; align-items: flex-start; gap: 14rpx; min-width: 0; flex: 1; }
.tx-ic {
  width: 60rpx;
  height: 60rpx;
  border-radius: 18rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.tx-ic.inc { background: rgba(16, 185, 129, 0.14); }
.tx-ic.exp { background: var(--theme-badge-bg, #fff0f6); }
.tx-ic.out { background: var(--theme-surface-soft, #eef4fa); }
.tx-info { display: flex; flex-direction: column; gap: 6rpx; min-width: 0; flex: 1; }
.tx-title { font-size: 27rpx; font-weight: 700; color: var(--theme-text-main, #2f4860); }
.tx-tags { display: flex; flex-wrap: wrap; gap: 8rpx; }
.tx-tag {
  font-size: 20rpx;
  padding: 3rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-muted, #64748b);
}
.tx-tag.surplus { background: rgba(16, 185, 129, 0.14); color: var(--theme-inc-color, #2f7d76); font-weight: 700; }
.tx-tag.expense { background: var(--theme-badge-bg, #fff0f6); color: var(--theme-badge-text, #d64580); font-weight: 700; }
.tx-note { font-size: 22rpx; color: var(--theme-text-muted, #829ab1); }
.tx-right { display: flex; flex-direction: column; align-items: flex-end; gap: 4rpx; flex-shrink: 0; }
.tx-amt { font-size: 28rpx; font-weight: 800; color: var(--theme-text-main, #2f4860); font-variant-numeric: tabular-nums; }
.tx-amt.inc { color: var(--theme-inc-color, #16a34a); }
.tx-bal { font-size: 20rpx; color: var(--theme-text-muted, #829ab1); font-variant-numeric: tabular-nums; }
.tx-del-link { margin-top: 4rpx; font-size: 21rpx; color: #ef4444; font-weight: 600; }

/* 弹窗基础样式 */
.modal-mask {
  position: fixed;
  inset: 0;
  z-index: 120;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.modal-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.56);
}
.modal-sheet {
  position: relative;
  z-index: 1;
  background: var(--theme-card-solid, #fff);
  border-top: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 32rpx 32rpx 0 0;
  max-height: 86vh;
  display: flex;
  flex-direction: column;
  padding-bottom: env(safe-area-inset-bottom);
}
.modal-sheet.tall { height: 82vh; }
.sheet-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 26rpx 30rpx 18rpx;
  border-bottom: 1rpx solid var(--theme-divider, #eef2f6);
}
.sheet-title { font-size: 32rpx; font-weight: 800; color: var(--theme-text-main, #334e68); }
.sheet-close { font-size: 32rpx; color: var(--theme-text-muted, #829ab1); padding: 6rpx 10rpx; }
.sheet-scroll { flex: 1; min-height: 0; }
.sheet-body { padding: 22rpx 28rpx 24rpx; display: flex; flex-direction: column; gap: 18rpx; }

.source-tabs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8rpx;
  padding: 6rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
}
.source-tab {
  padding: 14rpx 0;
  border-radius: 999rpx;
  text-align: center;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.source-tab.active {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #fff);
}

.surplus-box {
  padding: 18rpx 20rpx;
  border-radius: 20rpx;
  background: rgba(16, 185, 129, 0.1);
  border: 1rpx solid rgba(16, 185, 129, 0.28);
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}
.surplus-head { display: flex; align-items: center; justify-content: space-between; }
.surplus-title { font-size: 23rpx; font-weight: 700; color: var(--theme-inc-color, #2f7d76); }
.surplus-loading { font-size: 23rpx; color: var(--theme-text-muted, #7a93aa); padding: 8rpx 0; }
.surplus-main-row { display: flex; align-items: center; justify-content: space-between; gap: 12rpx; }
.surplus-sub { display: block; font-size: 21rpx; color: var(--theme-text-sub, #5a7c9a); }
.surplus-avail { font-size: 38rpx; font-weight: 800; color: var(--theme-inc-color, #16a34a); font-variant-numeric: tabular-nums; }
.surplus-avail.zero { color: var(--theme-text-muted, #94a3b8); }
.surplus-fill-btn {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 22rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.surplus-detail { font-size: 20rpx; color: var(--theme-text-muted, #64748b); line-height: 1.5; }
.surplus-zero-tip { font-size: 21rpx; color: #d97706; font-weight: 600; }

.direct-tip-box {
  padding: 14rpx 18rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f8fafc);
  font-size: 22rpx;
  color: var(--theme-text-muted, #64748b);
  line-height: 1.5;
}
.withdraw-avail-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14rpx 18rpx;
  border-radius: 16rpx;
  background: var(--theme-badge-bg, #fff5f9);
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #3c5873);
}

.field-group { display: flex; flex-direction: column; gap: 10rpx; }
.field-row-2 { display: flex; gap: 14rpx; }
.field-group.half { flex: 1; min-width: 0; }
.field-label { font-size: 23rpx; font-weight: 700; color: var(--theme-text-sub, #4b6884); }
.amt-input-box {
  display: flex;
  align-items: center;
  gap: 10rpx;
  padding: 0 22rpx;
  height: 92rpx;
  border-radius: 20rpx;
  background: var(--theme-input-bg, #f5f9fc);
  border: 2rpx solid var(--theme-input-border, #e2ebf2);
}
.amt-prefix { font-size: 36rpx; font-weight: 800; color: var(--theme-accent-solid, #ff6b9d); }
.amt-input { flex: 1; font-size: 40rpx; font-weight: 800; color: var(--theme-text-main, #2f4860); height: 92rpx; }
.field-input, .field-picker {
  height: 76rpx;
  line-height: 76rpx;
  padding: 0 20rpx;
  border-radius: 16rpx;
  background: var(--theme-input-bg, #f5f9fc);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  font-size: 26rpx;
  color: var(--theme-text-main, #334e68);
}
.field-error { font-size: 22rpx; color: #ef4444; font-weight: 600; }

.preset-row { display: flex; flex-wrap: wrap; gap: 10rpx; }
.preset-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-main, #3c5873);
}
.icon-pick-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12rpx;
}
.icon-pick-item {
  padding: 14rpx 6rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 2rpx solid transparent;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6rpx;
}
.icon-pick-item.active {
  background: var(--theme-badge-bg, #fff5f9);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.icon-pick-label { font-size: 19rpx; color: var(--theme-text-sub, #5a7c9a); font-weight: 600; }

.color-row { display: flex; flex-wrap: wrap; gap: 10rpx; }
.color-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  border: 2rpx solid transparent;
  font-size: 22rpx;
  font-weight: 700;
}
.color-dot { width: 18rpx; height: 18rpx; border-radius: 50%; }

.cover-upload-box {
  height: 120rpx;
  border-radius: 18rpx;
  background: var(--theme-input-bg, #f5f9fc);
  border: 2rpx dashed var(--theme-input-border, #cbd9e6);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12rpx;
}
.cover-upload-title {
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.cover-preview-card {
  position: relative;
  height: 168rpx;
  border-radius: 20rpx;
  overflow: hidden;
  background: #1e293b;
}
.cover-preview-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}
.cover-preview-mask {
  position: absolute;
  inset: 0;
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.14) 0%, rgba(15, 23, 42, 0.68) 100%);
}
.cover-preview-bar {
  position: absolute;
  left: 16rpx;
  right: 16rpx;
  bottom: 14rpx;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  z-index: 2;
}
.cover-preview-status {
  font-size: 22rpx;
  font-weight: 700;
  color: #ffffff;
}
.cover-preview-btns {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
}
.cover-mini-btn {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.24);
  border: 1rpx solid rgba(255, 255, 255, 0.36);
  color: #ffffff;
  font-size: 22rpx;
  font-weight: 700;
}
.cover-mini-btn.danger {
  background: rgba(225, 29, 72, 0.72);
  border-color: rgba(255, 255, 255, 0.28);
}
.switch-row.compact {
  margin-top: 10rpx;
  padding: 12rpx 18rpx;
}

.switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 16rpx 18rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f8fafc);
}
.switch-texts { flex: 1; display: flex; flex-direction: column; gap: 4rpx; }
.switch-title { font-size: 25rpx; font-weight: 700; color: var(--theme-text-main, #334e68); }
.switch-sub { font-size: 20rpx; color: var(--theme-text-muted, #7a93aa); line-height: 1.45; }

.danger-zone {
  display: flex;
  gap: 14rpx;
  margin-top: 6rpx;
  padding-top: 16rpx;
  border-top: 1rpx dashed var(--theme-divider, #e2e8f0);
}
.danger-btn {
  flex: 1;
  height: 74rpx;
  border-radius: 999rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  font-weight: 700;
}
.danger-btn.neutral { background: var(--theme-surface-soft, #f1f5f9); color: var(--theme-text-sub, #475569); }
.danger-btn.red { background: rgba(239, 68, 68, 0.14); color: #ef4444; }

.sheet-footer {
  display: flex;
  gap: 16rpx;
  padding: 18rpx 28rpx 24rpx;
  border-top: 1rpx solid var(--theme-divider, #eef2f6);
}
.btn-cancel {
  flex: 0.7;
  height: 84rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-sub, #4b6884);
  font-size: 27rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}
.btn-confirm {
  flex: 1.3;
  height: 84rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #fff);
  font-size: 27rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: var(--theme-card-shadow, 0 8rpx 20rpx rgba(255, 107, 157, 0.28));
}
.btn-confirm.disabled {
  opacity: 0.45;
  box-shadow: none;
}
</style>
