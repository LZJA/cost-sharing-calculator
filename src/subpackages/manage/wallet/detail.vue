<template>
  <page-meta :page-style="(depositVisible || withdrawVisible || formVisible || catModalVisible || wishModalVisible || txCatVisible || fulfillVisible) ? 'overflow: hidden;' : ''" />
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
              :size="26"
              :stroke-width="1.9"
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
        <AppIcon name="wallet-purse" color="#d64580" :size="68" :stroke-width="1.8" />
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
          lazy-load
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

          <!-- 自由余额 vs 心愿专款拆分条 -->
          <view
            v-if="Number(detail.wallet.wishLockedBalance || 0) > 0 || detail.wishes?.length"
            class="hero-split-strip"
          >
            <view class="hero-split-item">
              <text class="hero-split-dot free"></text>
              <text class="hero-split-label">自由余额</text>
              <text class="hero-split-val">{{ formatMaskedMoney(detail.wallet.freeBalance ?? detail.wallet.balance, walletPrivacyHidden) }}</text>
            </view>
            <text class="hero-split-sep">·</text>
            <view class="hero-split-item">
              <text class="hero-split-dot locked"></text>
              <text class="hero-split-label">心愿专款</text>
              <text class="hero-split-val">{{ formatMaskedMoney(detail.wallet.wishLockedBalance || 0, walletPrivacyHidden) }}</text>
            </view>
          </view>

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

      <!-- ==================== 攒钱心愿单 · 左清右雾横滑影集（仅展示进行中，已点亮进心愿墙收藏） ==================== -->
      <view class="minimal-sec-wrap">
        <view class="minimal-sec-head">
          <view class="minimal-sec-left">
            <text class="minimal-sec-title">心愿单</text>
            <text
              v-if="inProgressWishes.length"
              class="minimal-sec-meta"
            >
              进行中 {{ inProgressWishes.length }}
            </text>
          </view>
          <view class="minimal-sec-actions">
            <view
              v-if="inProgressWishes.length"
              class="minimal-sec-link wish-mask-toggle"
              @tap="toggleWishMaskStyle"
            >
              <text>{{ wishMaskStyle === "gray" ? "灰蒙层" : "磨砂雾" }} ⇄</text>
            </view>
            <view class="minimal-sec-link" @tap="openWishWall(inProgressWishes.length ? 'progress' : 'collected')">
              <text>心愿墙{{ collectedWishes.length ? ` · 已点亮 ${collectedWishes.length}` : "" }} ›</text>
            </view>
            <view v-if="!detail.wallet.archived" class="minimal-sec-action" @tap="openCreateWishSheet">
              <text>+ 许心愿</text>
            </view>
          </view>
        </view>

        <!-- 无任何心愿 -->
        <view
          v-if="!detail.wishes?.length"
          class="wish-empty-strip"
          @tap="!detail.wallet.archived && openCreateWishSheet()"
        >
          <view class="wish-empty-copy">
            <text class="wish-empty-title">许下一个攒钱心愿</text>
            <text class="wish-empty-sub">存入时可选计入指定心愿，随进度从左向右拨雾点亮并永久收藏</text>
          </view>
          <text v-if="!detail.wallet.archived" class="wish-empty-cta">去许愿 ›</text>
        </view>

        <!-- 所有心愿都已点亮收藏 -->
        <view
          v-else-if="!inProgressWishes.length"
          class="wish-collected-banner"
          @tap="openWishWall('collected')"
        >
          <view class="wish-empty-copy">
            <text class="wish-collected-title">已点亮收藏 {{ collectedWishes.length }} 个心愿</text>
            <text class="wish-empty-sub">全部心愿均已达成，去心愿墙重温收藏或再许一个新心愿</text>
          </view>
          <text class="wish-collected-cta">看收藏 ›</text>
        </view>

        <!-- 仅 1 个进行中心愿：全宽铺满 -->
        <view v-else-if="inProgressWishes.length === 1" class="wish-single-wrap">
          <view
            v-for="(w, idx) in inProgressWishes"
            :key="w.id"
            class="wish-stage single"
            :class="['state-' + String(w.status || 'LOCKED').toLowerCase()]"
            @tap="openEditWishSheet(w)"
          >
            <image
              v-if="wishBgUrl(w)"
              class="wish-bg-img"
              mode="aspectFill"
              lazy-load
              :src="wishBgUrl(w)"
            />
            <view v-else class="wish-bg-fallback" :class="'grad-' + (idx % 4)">
              <view class="wish-orb orb-a"></view>
              <view class="wish-orb orb-b"></view>
            </view>

            <view
              v-if="wishProgressPct(w) < 100"
              class="wish-frost-veil"
              :class="{ 'is-gray': wishMaskStyle === 'gray' }"
              :style="{ left: wishProgressPct(w) + '%' }"
            ></view>
            <view class="wish-read-scrim" :class="{ 'is-gray': wishMaskStyle === 'gray' }"></view>
            <view
              v-if="wishProgressPct(w) > 0 && wishProgressPct(w) < 100"
              class="wish-light-seam"
              :class="{ 'is-gray': wishMaskStyle === 'gray' }"
              :style="{ left: wishProgressPct(w) + '%' }"
            ></view>

            <view class="wish-stage-content">
              <view class="wish-stage-top">
                <view class="wish-stage-title-col">
                  <text class="wish-stage-title">{{ w.title }}</text>
                  <text v-if="w.note" class="wish-stage-note">{{ w.note }}</text>
                </view>
                <view class="wish-pct-badge" :class="String(w.status || 'LOCKED').toLowerCase()">
                  <text v-if="w.status === 'READY'">已攒满 · 待圆梦</text>
                  <text v-else-if="w.status === 'IN_PROGRESS'">{{ w.progressPercent }}%</text>
                  <text v-else>0% 待存入</text>
                </view>
              </view>

              <view class="wish-stage-bottom">
                <view class="wish-stage-money">
                  <text class="wish-stage-saved">
                    {{ formatMaskedMoney(w.savedAmount, walletPrivacyHidden) }}
                  </text>
                  <text class="wish-stage-target">
                    / {{ formatMaskedMoney(w.targetAmount, walletPrivacyHidden) }}
                  </text>
                </view>
                <view class="wish-stage-foot-right">
                  <text v-if="Number(w.wishSpentAmount || 0) > 0" class="wish-stage-hint">
                    已花 {{ formatMaskedMoney(w.wishSpentAmount, walletPrivacyHidden) }} · 剩 {{ formatMaskedMoney(w.wishBalance || 0, walletPrivacyHidden) }}
                  </text>
                  <text v-else-if="w.status === 'READY'" class="wish-stage-hint">
                    专款 {{ formatMaskedMoney(w.wishBalance ?? w.savedAmount, walletPrivacyHidden) }}
                  </text>
                  <text v-else class="wish-stage-hint">
                    差 {{ formatMaskedMoney(w.remainingAmount, walletPrivacyHidden) }}
                  </text>
                  <text
                    v-if="!detail.wallet.archived && w.status === 'READY'"
                    class="wish-save-pill fulfill"
                    @tap.stop="openFulfillWishSheet(w)"
                  >✨ 去圆梦</text>
                  <text
                    v-else-if="!detail.wallet.archived"
                    class="wish-save-pill"
                    @tap.stop="openDepositSheet(w.id)"
                  >+ 攒一笔</text>
                </view>
              </view>
            </view>

            <view class="wish-hairline">
              <view
                class="wish-hairline-fill"
                :style="{ width: wishProgressPct(w) + '%' }"
              ></view>
            </view>
          </view>
        </view>

        <!-- 多个进行中心愿：宽屏横向露边滑览 -->
        <scroll-view v-else class="wish-rail-scroll" scroll-x :show-scrollbar="false">
          <view class="wish-rail-inner">
            <view
              v-for="(w, idx) in inProgressWishes"
              :key="w.id"
              class="wish-stage multi"
              :class="['state-' + String(w.status || 'LOCKED').toLowerCase()]"
              @tap="openEditWishSheet(w)"
            >
              <image
                v-if="wishBgUrl(w)"
                class="wish-bg-img"
                mode="aspectFill"
                lazy-load
                :src="wishBgUrl(w)"
              />
              <view v-else class="wish-bg-fallback" :class="'grad-' + (idx % 4)">
                <view class="wish-orb orb-a"></view>
                <view class="wish-orb orb-b"></view>
              </view>

              <view
                v-if="wishProgressPct(w) < 100"
                class="wish-frost-veil"
                :class="{ 'is-gray': wishMaskStyle === 'gray' }"
                :style="{ left: wishProgressPct(w) + '%' }"
              ></view>
              <view class="wish-read-scrim" :class="{ 'is-gray': wishMaskStyle === 'gray' }"></view>
              <view
                v-if="wishProgressPct(w) > 0 && wishProgressPct(w) < 100"
                class="wish-light-seam"
                :class="{ 'is-gray': wishMaskStyle === 'gray' }"
                :style="{ left: wishProgressPct(w) + '%' }"
              ></view>

              <view class="wish-stage-content">
                <view class="wish-stage-top">
                  <view class="wish-stage-title-col">
                    <text class="wish-stage-title">{{ w.title }}</text>
                    <text v-if="w.note" class="wish-stage-note">{{ w.note }}</text>
                  </view>
                  <view class="wish-pct-badge" :class="String(w.status || 'LOCKED').toLowerCase()">
                    <text v-if="w.status === 'READY'">已攒满 · 待圆梦</text>
                    <text v-else-if="w.status === 'IN_PROGRESS'">{{ w.progressPercent }}%</text>
                    <text v-else>0% 待存入</text>
                  </view>
                </view>

                <view class="wish-stage-bottom">
                  <view class="wish-stage-money">
                    <text class="wish-stage-saved">
                      {{ formatMaskedMoney(w.savedAmount, walletPrivacyHidden) }}
                    </text>
                    <text class="wish-stage-target">
                      / {{ formatMaskedMoney(w.targetAmount, walletPrivacyHidden) }}
                    </text>
                  </view>
                  <view class="wish-stage-foot-right">
                    <text v-if="Number(w.wishSpentAmount || 0) > 0" class="wish-stage-hint">
                      已花 {{ formatMaskedMoney(w.wishSpentAmount, walletPrivacyHidden) }} · 剩 {{ formatMaskedMoney(w.wishBalance || 0, walletPrivacyHidden) }}
                    </text>
                    <text v-else-if="w.status === 'READY'" class="wish-stage-hint">
                      专款 {{ formatMaskedMoney(w.wishBalance ?? w.savedAmount, walletPrivacyHidden) }}
                    </text>
                    <text v-else class="wish-stage-hint">
                      差 {{ formatMaskedMoney(w.remainingAmount, walletPrivacyHidden) }}
                    </text>
                    <text
                      v-if="!detail.wallet.archived && w.status === 'READY'"
                      class="wish-save-pill fulfill"
                      @tap.stop="openFulfillWishSheet(w)"
                    >✨ 去圆梦</text>
                    <text
                      v-else-if="!detail.wallet.archived"
                      class="wish-save-pill"
                      @tap.stop="openDepositSheet(w.id)"
                    >+ 攒一笔</text>
                  </view>
                </view>
              </view>

              <view class="wish-hairline">
                <view
                  class="wish-hairline-fill"
                  :style="{ width: wishProgressPct(w) + '%' }"
                ></view>
              </view>
            </view>
          </view>
        </scroll-view>
      </view>

      <!-- ==================== 荷包分类 · 无框磨砂自动居中条（方案 A） ==================== -->
      <view class="minimal-sec-wrap cat-sec-wrap">
        <view class="minimal-sec-head">
          <view class="minimal-sec-left">
            <text class="minimal-sec-title">分类</text>
            <text class="minimal-sec-meta">
              {{ detail.categories?.length ? "点击居中 · 长按编辑" : "按行程或专项看总花费" }}
            </text>
          </view>
          <view class="minimal-sec-action" @tap="openCreateCategorySheet">
            <text>+ 新建</text>
          </view>
        </view>

        <view v-if="!detail.categories?.length" class="cat-empty-strip">
          <view class="cat-suggest-row">
            <view
              v-for="s in suggestedCategoryPresets"
              :key="s.name"
              class="cat-suggest-chip"
              @tap="openCreateCategoryWithPreset(s)"
            >
              <text>+ {{ s.name }}</text>
            </view>
          </view>
        </view>

        <scroll-view
          v-else
          class="cat-rail-scroll"
          scroll-x
          scroll-with-animation
          :scroll-left="catRailScrollLeft"
          :show-scrollbar="false"
          @scroll="onCatRailScroll"
        >
          <view class="cat-rail-row">
            <!-- 全部 -->
            <view
              id="wallet-cat-all"
              class="cat-rail-chip"
              :class="{ active: selectedCategoryId === null }"
              @tap="selectWalletCategory(null)"
            >
              <text class="crc-name">全部</text>
              <text class="crc-amt">{{ formatMaskedMoney(detail.wallet.totalWithdrawn, walletPrivacyHidden) }}</text>
            </view>

            <!-- 各自定义分类（点击居中筛选，长按编辑/删除） -->
            <view
              v-for="c in detail.categories"
              :key="c.id"
              :id="'wallet-cat-' + c.id"
              class="cat-rail-chip"
              :class="{ active: String(selectedCategoryId) === String(c.id) }"
              @tap="selectWalletCategory(c.id, c)"
              @longpress="openEditCategorySheet(c)"
            >
              <text class="crc-name">{{ c.name }}</text>
              <text class="crc-amt">
                {{ formatMaskedMoney(c.spentAmount, walletPrivacyHidden) }} · {{ c.spentPercent }}%
              </text>
            </view>

            <!-- 未分类（有未分类支出时显示） -->
            <view
              v-if="Number(detail.uncategorizedSpent || 0) > 0"
              id="wallet-cat-0"
              class="cat-rail-chip"
              :class="{ active: selectedCategoryId === 0 }"
              @tap="selectWalletCategory(0)"
            >
              <text class="crc-name">未分类</text>
              <text class="crc-amt">{{ formatMaskedMoney(detail.uncategorizedSpent, walletPrivacyHidden) }}</text>
            </view>
          </view>
        </scroll-view>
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
          <view class="tx-list-head-left">
            <text class="tx-list-title">
              {{ scope === "MONTH" ? `${year}年${month}月明细` : "全部资金明细" }}
            </text>
            <view v-if="activeCategoryFilterLabel" class="tx-filter-badge" @tap="selectWalletCategory(null)">
              <text>{{ activeCategoryFilterLabel }} ✕</text>
            </view>
          </view>
          <text class="tx-list-count">共 {{ detail.transactions.length }} 笔</text>
        </view>

        <view v-if="!detail.transactions.length" class="tx-empty">
          <text>{{ activeCategoryFilterLabel ? `当前筛选下暂无「${activeCategoryFilterLabel}」记录` : (scope === "MONTH" ? `${year}年${month}月暂无存取记录` : "暂无存取记录，点击上方「存入一笔」开始攒钱吧") }}</text>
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
                  <text
                    v-if="tx.wishTitle"
                    class="tx-tag"
                    :class="txWishTagClass(tx)"
                    @tap.stop="openWishWall('progress')"
                  >
                    {{ formatTxWishTag(tx) }}
                  </text>
                  <view
                    v-if="tx.walletCategoryName"
                    class="tx-tag cat-pill"
                    @tap.stop="openTxCategorySheet(tx)"
                  >
                    <text>{{ tx.walletCategoryName }}</text>
                  </view>
                  <view
                    v-else-if="tx.txType !== 'DEPOSIT' && detail.categories?.length"
                    class="tx-tag cat-assign"
                    @tap.stop="openTxCategorySheet(tx)"
                  >
                    <text>+ 归类</text>
                  </view>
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
      <view class="modal-sheet tall">
        <view class="sheet-header">
          <text class="sheet-title">存入「{{ detail?.wallet?.name }}」</text>
          <text class="sheet-close" @tap="depositVisible = false">✕</text>
        </view>

        <scroll-view class="sheet-scroll" scroll-y>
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
            <text v-else-if="depositWishOverflowTip" class="field-sub-tip">{{ depositWishOverflowTip }}</text>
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

          <view v-if="depositableWishes.length" class="field-group">
            <text class="field-label">计入心愿单（可选）</text>
            <view class="inline-cat-chips">
              <view
                class="inline-cat-chip"
                :class="{ active: depositForm.wishId == null }"
                @tap="depositForm.wishId = null"
              >不计入心愿单</view>
              <view
                v-for="w in depositableWishes"
                :key="w.id"
                class="inline-cat-chip"
                :class="{ active: String(depositForm.wishId) === String(w.id) }"
                @tap="depositForm.wishId = w.id"
              >
                <text>{{ w.title }} · 差¥{{ formatMoney(w.remainingAmount) }}</text>
              </view>
            </view>
            <text class="field-sub-tip">金额会全额加入荷包总余额；选中某心愿后专款将锁定在该心愿内，攒满 100% 即可去圆梦</text>
          </view>

          <view class="field-group">
            <text class="field-label">备注（可选）</text>
            <input v-model="depositForm.note" class="field-input" placeholder="记录存入说明" />
          </view>
        </view>
        </scroll-view>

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
            <view class="withdraw-avail-col">
              <text>自由余额：¥{{ formatMoney(detail?.wallet?.freeBalance ?? detail?.wallet?.balance ?? 0) }}</text>
              <text v-if="Number(detail?.wallet?.wishLockedBalance || 0) > 0" class="withdraw-locked-sub">
                另有 ¥{{ formatMoney(detail.wallet.wishLockedBalance) }} 锁定在心愿专款（总余额 ¥{{ formatMoney(detail.wallet.balance) }}）
              </text>
            </view>
            <text class="surplus-fill-btn" @tap="fillAllWithdraw">转出自由余额</text>
          </view>
          <view class="direct-tip-box">
            <text>手动转出仅将资金从荷包取回，不产生记账本消费支出；若超出自由余额，需确认临时挪用心愿专款。</text>
          </view>
          <view class="field-group">
            <text class="field-label">转出金额（元）</text>
            <view class="amt-input-box">
              <text class="amt-prefix">¥</text>
              <input v-model="withdrawForm.amount" type="digit" class="amt-input" placeholder="0.00" />
            </view>
            <text v-if="withdrawBorrowHint" class="field-warn">{{ withdrawBorrowHint }}</text>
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
          <view v-if="detail?.categories?.length" class="field-group">
            <text class="field-label">归属荷包分类（可选）</text>
            <view class="inline-cat-chips">
              <view
                class="inline-cat-chip"
                :class="{ active: withdrawForm.walletCategoryId == null }"
                @tap="withdrawForm.walletCategoryId = null"
              >不归类</view>
              <view
                v-for="c in detail.categories"
                :key="c.id"
                class="inline-cat-chip"
                :class="{ active: String(withdrawForm.walletCategoryId) === String(c.id) }"
                @tap="withdrawForm.walletCategoryId = c.id"
              >
                <text>{{ c.name }}</text>
              </view>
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
                <image class="cover-preview-img" mode="aspectFill" lazy-load :src="walletFormBgPreview" />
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

    <!-- ==================== 弹窗 4：新建 / 编辑荷包分类 ==================== -->
    <view v-if="catModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="catModalVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <text class="sheet-title">{{ catForm.id ? "编辑荷包分类" : "新建荷包分类" }}</text>
          <text class="sheet-close" @tap="catModalVisible = false">✕</text>
        </view>
        <scroll-view class="sheet-scroll" scroll-y>
          <view class="sheet-body">
            <view class="field-group">
              <text class="field-label">分类名称</text>
              <input
                v-model="catForm.name"
                class="field-input"
                maxlength="40"
                placeholder="例如：海南旅行、深圳旅行、年度大件"
              />
            </view>
            <view class="field-group">
              <text class="field-label">标签强调色</text>
              <view class="color-row">
                <view
                  v-for="th in colorThemeList"
                  :key="th.key"
                  class="color-chip"
                  :class="{ active: catForm.color === th.key }"
                  :style="{ borderColor: catForm.color === th.key ? th.color : 'transparent', background: th.softBg }"
                  @tap="catForm.color = th.key"
                >
                  <view class="color-dot" :style="{ background: th.color }"></view>
                  <text :style="{ color: th.color }">{{ th.label }}</text>
                </view>
              </view>
            </view>
            <view v-if="catForm.id" class="danger-zone">
              <view class="danger-btn red" @tap="confirmDeleteCategory">删除此分类（保留流水记录）</view>
            </view>
          </view>
        </scroll-view>
        <view class="sheet-footer">
          <view class="btn-cancel" @tap="catModalVisible = false">取消</view>
          <view class="btn-confirm" :class="{ disabled: savingCat }" @tap="submitCategoryForm">
            {{ savingCat ? "保存中…" : (catForm.id ? "保存修改" : "确认新建") }}
          </view>
        </view>
      </view>
    </view>

    <!-- ==================== 弹窗 5：新建 / 编辑攒钱心愿 ==================== -->
    <view v-if="wishModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="closeWishModal"></view>
      <view class="modal-sheet tall">
        <view class="sheet-header">
          <text class="sheet-title">{{ wishForm.id ? "管理攒钱心愿" : "许下一个攒钱心愿" }}</text>
          <text class="sheet-close" @tap="closeWishModal">✕</text>
        </view>
        <scroll-view class="sheet-scroll" scroll-y>
          <view class="sheet-body">
            <view class="field-group">
              <text class="field-label">心愿名称</text>
              <input
                v-model="wishForm.title"
                class="field-input"
                maxlength="60"
                placeholder="例如：云南旅行、海南三亚五日游、换一台新相机"
              />
            </view>
            <view class="field-group">
              <text class="field-label">心愿目标金额（元）</text>
              <view class="amt-input-box">
                <text class="amt-prefix">¥</text>
                <input v-model="wishForm.targetAmount" type="digit" class="amt-input" placeholder="如 3000" />
              </view>
            </view>

            <!-- 心愿自定义背景图上传（左清右雾点亮效果） -->
            <view class="field-group">
              <text class="field-label">心愿背景图（可选，随攒钱进度从左到右逐渐清晰）</text>
              <view v-if="wishFormBgPreview" class="wish-cover-preview">
                <image class="cover-preview-img" mode="aspectFill" lazy-load :src="wishFormBgPreview" />
                <view class="wish-cover-demo-frost" :class="{ 'is-gray': wishMaskStyle === 'gray' }"></view>
                <view class="wish-cover-demo-seam" :class="{ 'is-gray': wishMaskStyle === 'gray' }"></view>
                <view class="cover-preview-mask" :class="{ 'is-gray': wishMaskStyle === 'gray' }"></view>
                <view class="cover-preview-bar">
                  <text class="cover-preview-status">
                    {{ wishMaskStyle === "gray" ? "左清右灰半透明预览" : "左清右雾点亮预览" }}
                  </text>
                  <view class="cover-preview-btns">
                    <text class="cover-mini-btn" @tap="pickWishFormCover">更换</text>
                    <text class="cover-mini-btn danger" @tap="removeWishFormCover">移除</text>
                  </view>
                </view>
              </view>
              <view v-else class="cover-upload-box" @tap="pickWishFormCover">
                <AppIcon name="image" color="#5a7c9a" :size="30" />
                <text class="cover-upload-title">上传心愿封面图（支持裁剪）</text>
              </view>
            </view>

            <view v-if="detail?.categories?.length" class="field-group">
              <text class="field-label">关联荷包分类（可选，圆梦后自动统计实际花费）</text>
              <view class="inline-cat-chips">
                <view
                  class="inline-cat-chip"
                  :class="{ active: wishForm.categoryId == null }"
                  @tap="wishForm.categoryId = null"
                >暂不关联</view>
                <view
                  v-for="c in detail.categories"
                  :key="c.id"
                  class="inline-cat-chip"
                  :class="{ active: String(wishForm.categoryId) === String(c.id) }"
                  @tap="wishForm.categoryId = c.id"
                >
                  <text>{{ c.name }}</text>
                </view>
              </view>
            </view>
            <view class="field-group">
              <text class="field-label">心愿寄语（可选）</text>
              <input v-model="wishForm.note" class="field-input" maxlength="200" placeholder="写一句给自己的小期待" />
            </view>

            <view
              v-if="wishForm.id && !wishForm.achieved && wishEditingRemaining > 0 && Number(detail?.unallocatedBalance || 0) > 0 && !detail?.wallet?.archived"
              class="alloc-box"
            >
              <view class="alloc-head">
                <text class="alloc-title">从荷包自由余额划入</text>
                <text class="alloc-avail">可用 ¥{{ formatMoney(detail.unallocatedBalance) }}</text>
              </view>
              <text class="alloc-sub">不改变荷包总余额，将自由余额转入此心愿专款</text>
              <view class="alloc-row">
                <input
                  v-model="wishAllocateAmount"
                  type="digit"
                  class="alloc-input"
                  placeholder="输入划入金额"
                />
                <text class="alloc-quick-btn" @tap="fillSuggestedAllocate">补满差额</text>
                <view
                  class="alloc-submit-btn"
                  :class="{ disabled: allocatingWish }"
                  @tap="submitWishAllocate"
                >{{ allocatingWish ? "划入中" : "划入" }}</view>
              </view>
            </view>

            <view
              v-if="wishForm.id && !wishForm.achieved && wishEditingBalance > 0 && !detail?.wallet?.archived"
              class="alloc-box dealloc"
            >
              <view class="alloc-head">
                <text class="alloc-title">退回荷包自由余额</text>
                <text class="alloc-avail">可退回 ¥{{ formatMoney(wishEditingBalance) }}</text>
              </view>
              <text class="alloc-sub">将心愿专款退回自由余额，心愿攒钱进度会相应回退</text>
              <view class="alloc-row">
                <input
                  v-model="wishDeallocateAmount"
                  type="digit"
                  class="alloc-input"
                  placeholder="输入退回金额"
                />
                <text class="alloc-quick-btn" @tap="wishDeallocateAmount = wishEditingBalance.toFixed(2)">全部退回</text>
                <view
                  class="alloc-submit-btn neutral"
                  :class="{ disabled: deallocatingWish }"
                  @tap="submitWishDeallocate"
                >{{ deallocatingWish ? "退回中" : "退回" }}</view>
              </view>
            </view>

            <view v-if="wishForm.id" class="wish-edit-actions">
              <view
                v-if="!wishForm.achieved && wishEditingRemaining > 0 && !detail?.wallet?.archived"
                class="wish-act-btn"
                @tap="depositFromWishModal"
              >
                <text>+ 存入一笔到此心愿</text>
              </view>
              <view
                v-if="!wishForm.achieved && !detail?.wallet?.archived"
                class="wish-act-btn gold"
                @tap="fulfillFromWishModal"
              >
                <text>✨ 去圆梦</text>
              </view>
              <view v-else class="wish-act-btn gold" @tap="toggleWishAchievedFromModal">
                <text>移回进行中</text>
              </view>
            </view>
            <view v-if="wishForm.id" class="danger-zone">
              <view class="danger-btn red" @tap="confirmDeleteWish">删除心愿</view>
            </view>
          </view>
        </scroll-view>
        <view class="sheet-footer">
          <view class="btn-cancel" @tap="closeWishModal">取消</view>
          <view class="btn-confirm" :class="{ disabled: savingWish }" @tap="submitWishForm">
            {{ savingWish ? "保存中…" : (wishForm.id ? "保存修改" : "放进心愿单") }}
          </view>
        </view>
      </view>
    </view>

    <!-- ==================== 弹窗 6：单条流水快速归类 ==================== -->
    <view v-if="txCatVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="txCatVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <text class="sheet-title">设置归属分类</text>
          <text class="sheet-close" @tap="txCatVisible = false">✕</text>
        </view>
        <view class="sheet-body">
          <text class="tx-cat-target-name">「{{ txCatTarget?.title }}」（¥{{ formatMoney(txCatTarget?.amount || 0) }}）</text>
          <view class="tx-cat-opt-list">
            <view
              class="tx-cat-opt-row"
              :class="{ active: txCatTarget?.walletCategoryId == null }"
              @tap="assignTxCategory(null)"
            >
              <text class="tx-cat-opt-title">不归类（未分类）</text>
              <text v-if="txCatTarget?.walletCategoryId == null" class="tx-cat-opt-check">✓</text>
            </view>
            <view
              v-for="c in detail?.categories || []"
              :key="c.id"
              class="tx-cat-opt-row"
              :class="{ active: String(txCatTarget?.walletCategoryId) === String(c.id) }"
              @tap="assignTxCategory(c.id)"
            >
              <view class="tx-cat-opt-left">
                <AppIcon :name="c.icon || 'tag'" :color="WALLET_COLOR_THEMES[c.color]?.color || currentVisual.color" :size="24" />
                <text class="tx-cat-opt-title">{{ c.name }}</text>
              </view>
              <text v-if="String(txCatTarget?.walletCategoryId) === String(c.id)" class="tx-cat-opt-check">✓</text>
            </view>
          </view>
        </view>
      </view>
    </view>

    <!-- ==================== 弹窗 7：心愿圆梦消费弹层 ==================== -->
    <WishFulfillSheet
      :visible="fulfillVisible"
      :wish="fulfillTargetWish"
      :wallet-categories="detail?.categories || []"
      :free-balance="Number(detail?.wallet?.freeBalance ?? detail?.wallet?.balance ?? 0)"
      :book-id="detail?.wallet?.bookId ?? bookId"
      @close="fulfillVisible = false"
      @fulfilled="onWishFulfilled"
    />

    <!-- ==================== 弹窗 8：心愿点亮高光庆祝弹层 ==================== -->
    <view v-if="celebrationWish" class="celebrate-mask" @tap="celebrationWish = null">
      <view class="celebrate-card" @tap.stop>
        <view v-if="wishBgUrl(celebrationWish)" class="celebrate-photo-wrap">
          <image class="celebrate-photo" mode="aspectFill" lazy-load :src="wishBgUrl(celebrationWish)" />
        </view>
        <view v-else class="celebrate-halo">
          <AppIcon name="sparkles" color="#ffffff" :size="48" />
        </view>
        <text class="celebrate-badge">心愿已 100% 点亮并收入心愿墙</text>
        <text class="celebrate-title">「{{ celebrationWish.title }}」达成啦</text>
        <text class="celebrate-sub">
          目标 {{ formatMaskedMoney(celebrationWish.targetAmount, walletPrivacyHidden) }} 已永久收藏进心愿墙，后续荷包日常支出不会熄灭这份纪念～
        </text>
        <view class="celebrate-btn" @tap="goWishWallFromCelebrate">去心愿墙看看收藏</view>
        <text class="celebrate-later" @tap="celebrationWish = null">留在当前荷包</text>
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
const {
  scrollLeft: catRailScrollLeft,
  onScroll: onCatRailScroll,
  centerById: centerCatRailItem,
} = useScrollCenter(".cat-rail-scroll");
import dayjs from "dayjs";
import api from "@/api/costSharingApi.js";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import AppSwitch from "@/components/AppSwitch/AppSwitch.vue";
import WishFulfillSheet from "@/components/WishFulfillSheet/WishFulfillSheet.vue";
import {
  WALLET_COLOR_THEMES,
  WALLET_ICON_OPTIONS,
  getWalletVisual,
} from "@/utils/icons.js";
import {
  formatMaskedMoney,
  formatMoney,
  getWishMaskStyle,
  isWalletPrivacyHidden,
  setWishMaskStyle,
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
const todayISO = ref(dayjs().format("YYYY-MM-DD"));
const refreshTodayISO = () => {
  const next = dayjs().format("YYYY-MM-DD");
  todayISO.value = next;
  return next;
};

const bookId = ref(null);
const walletId = ref(null);
const year = ref(dayjs().year());
const month = ref(dayjs().month() + 1);
const scope = ref("MONTH");
const selectedMemberId = ref(null);
const selectedTxType = ref("");
const selectedCategoryId = ref(null);

const loading = ref(false);
const bookWallets = ref([]);
const detail = ref(null);
const heroBgDisplayUrl = ref("");
const wishBgUrls = ref({});
const walletPrivacyHidden = ref(isWalletPrivacyHidden());
const wishMaskStyle = ref(getWishMaskStyle("frost"));
const toggleWishMaskStyle = () => {
  wishMaskStyle.value = setWishMaskStyle(wishMaskStyle.value === "gray" ? "frost" : "gray");
};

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
  txDate: todayISO.value,
  title: "",
  note: "",
  wishId: null,
});

const withdrawVisible = ref(false);
const withdrawing = ref(false);
const withdrawForm = ref({
  amount: "",
  txDate: todayISO.value,
  title: "",
  note: "",
  walletCategoryId: null,
});

// 荷包分类弹窗状态
const catModalVisible = ref(false);
const savingCat = ref(false);
const catForm = ref({
  id: null,
  name: "",
  icon: "tag",
  color: "pink",
});

// 流水快速归类弹窗
const txCatVisible = ref(false);
const txCatTarget = ref(null);

// 心愿单弹窗与点亮庆祝弹层
const wishModalVisible = ref(false);
const savingWish = ref(false);
const wishForm = ref({
  id: null,
  title: "",
  icon: "sparkles",
  background: "",
  targetAmount: "",
  note: "",
  categoryId: null,
  achieved: false,
});
const wishFormBgPreview = ref("");
const wishFormOriginalBg = ref("");
const wishAllocateAmount = ref("");
const allocatingWish = ref(false);
const wishDeallocateAmount = ref("");
const deallocatingWish = ref(false);
const wishEditingRemaining = ref(0);
const wishEditingBalance = ref(0);
const wishEditingObj = ref(null);
const fulfillVisible = ref(false);
const fulfillTargetWish = ref(null);
const celebrationWish = ref(null);
let hasLoadedOnce = false;

const formVisible = ref(false);
const isEditMode = ref(false);
const savingWallet = ref(false);
const openedInCreateMode = ref(false);
const walletForm = ref({
  name: "",
  icon: "wallet-purse",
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
  { name: "日常攒钱", icon: "wallet-purse", color: "teal" },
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
const inProgressWishes = computed(() => (detail.value?.wishes || []).filter((w) => !w.achieved));
const depositableWishes = computed(() =>
  inProgressWishes.value.filter((w) => Number(w.remainingAmount || 0) > 0)
);
const collectedWishes = computed(() => (detail.value?.wishes || []).filter((w) => w.achieved));
const currentVisual = computed(() => getWalletVisual(detail.value?.wallet?.icon, detail.value?.wallet?.color));
const activeTheme = computed(() => WALLET_COLOR_THEMES[walletForm.value.color] || WALLET_COLOR_THEMES.pink);
const pickerMonthValue = computed(() => `${year.value}-${pad2(month.value)}`);
const surplusPickerValue = computed(() => `${depositForm.value.sourceYear}-${pad2(depositForm.value.sourceMonth)}`);

const suggestedCategoryPresets = computed(() => {
  const name = String(detail.value?.wallet?.name || "");
  if (/旅|游|出行|度假|游玩/.test(name)) {
    return [
      { name: "海南旅行", icon: "travel", color: "teal" },
      { name: "深圳旅行", icon: "train", color: "blue" },
      { name: "周末短途", icon: "compass", color: "amber" },
    ];
  }
  return [
    { name: "专项计划", icon: "tag", color: detail.value?.wallet?.color || "pink" },
    { name: "大件心愿", icon: "gift", color: "purple" },
    { name: "临时支出", icon: "shopping-bag", color: "blue" },
  ];
});

const activeCategoryFilterLabel = computed(() => {
  if (selectedCategoryId.value === null) return "";
  if (selectedCategoryId.value === 0) return "未分类";
  const hit = (detail.value?.categories || []).find(
    (c) => String(c.id) === String(selectedCategoryId.value)
  );
  return hit ? hit.name : "";
});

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

const depositWishOverflowTip = computed(() => {
  if (depositForm.value.wishId == null) return "";
  const w = depositableWishes.value.find((item) => String(item.id) === String(depositForm.value.wishId));
  if (!w) return "";
  const rem = Number(w.remainingAmount || 0);
  const amt = Number(depositForm.value.amount || 0);
  if (rem <= 0 || !Number.isFinite(amt) || amt <= rem + 0.0001) return "";
  return `超出心愿差额的 ¥${formatMoney(amt - rem)} 将自动存入荷包自由余额`;
});

const withdrawBorrowHint = computed(() => {
  if (!detail.value?.wallet) return "";
  const amt = Number(withdrawForm.value.amount || 0);
  if (!Number.isFinite(amt) || amt <= 0) return "";
  const bal = Number(detail.value.wallet.balance || 0);
  const free = Number(detail.value.wallet.freeBalance ?? bal);
  if (amt > bal + 0.0001) {
    return `超出荷包总余额（当前总余额 ¥${formatMoney(bal)}）`;
  }
  if (amt > free + 0.0001) {
    return `超出自由余额 ¥${formatMoney(free)}，确认后将从心愿专款临时挪用 ¥${formatMoney(amt - free)}（进度会回退）`;
  }
  return "";
});

const walletVisual = (w) => getWalletVisual(w?.icon, w?.color);

const wishBgUrl = (w) => {
  if (!w?.background) return "";
  return wishBgUrls.value[String(w.background)] || (String(w.background).startsWith("http") ? w.background : "");
};

const wishProgressPct = (w) => {
  if (!w) return 0;
  if (w.achieved || w.lit) return 100;
  const raw = Number(w.progressPercent || 0);
  if (!Number.isFinite(raw)) return 0;
  return Math.max(0, Math.min(100, raw));
};

const resolveWishBackgrounds = async (wishes = []) => {
  const rawList = Array.from(
    new Set((wishes || []).map((w) => String(w?.background || "").trim()).filter(Boolean))
  );
  if (!rawList.length) {
    wishBgUrls.value = {};
    return;
  }
  const entries = await Promise.all(
    rawList.map(async (raw) => {
      try {
        const resolved = await resolveCloudImageUrl(raw, { slot: "wallet-cover" });
        return [raw, resolved || raw];
      } catch (_) {
        return [raw, raw];
      }
    })
  );
  wishBgUrls.value = Object.fromEntries(entries);
};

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
    if (idx >= 0) {
      centerSwitcherPill(idx);
      setTimeout(() => centerSwitcherPill(idx), 80);
    }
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
    if (selectedCategoryId.value != null) params.walletCategoryId = selectedCategoryId.value;
    const res = await api.ledger.walletDetail(walletId.value, params);
    detail.value = res;
    heroBgDisplayUrl.value = res?.wallet?.background
      ? await resolveCloudImageUrl(res.wallet.background, { slot: "wallet-cover" })
      : "";
    await resolveWishBackgrounds(res?.wishes || []);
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
  selectedCategoryId.value = null;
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

const selectWalletCategory = (catId, catStat = null) => {
  const nextId = selectedCategoryId.value === catId ? null : catId;
  selectedCategoryId.value = nextId;
  centerCatRailItem(
    nextId === null ? "wallet-cat-all" : nextId === 0 ? "wallet-cat-0" : `wallet-cat-${nextId}`
  );
  // 点击某个行程/专项分类时，若当前月份下该分类无花费但累计有记录，自动切到「全部」以直接看全行程明细
  if (
    nextId != null &&
    nextId !== 0 &&
    scope.value === "MONTH" &&
    catStat &&
    Number(catStat.periodSpentAmount || 0) <= 0 &&
    Number(catStat.txCount || 0) > 0
  ) {
    scope.value = "ALL";
  }
  loadDetail();
};

// ==================== 荷包分类管理 ====================
const openCreateCategorySheet = () => {
  catForm.value = {
    id: null,
    name: "",
    icon: /旅|游|出行|度假/.test(detail.value?.wallet?.name || "") ? "travel" : "tag",
    color: detail.value?.wallet?.color || "pink",
  };
  catModalVisible.value = true;
};

const openCreateCategoryWithPreset = (preset) => {
  catForm.value = {
    id: null,
    name: preset.name || "",
    icon: preset.icon || "tag",
    color: preset.color || detail.value?.wallet?.color || "pink",
  };
  catModalVisible.value = true;
};

const openEditCategorySheet = (cat) => {
  if (!cat?.id) return;
  catForm.value = {
    id: cat.id,
    name: cat.name || "",
    icon: cat.icon || "tag",
    color: cat.color || "pink",
  };
  catModalVisible.value = true;
};

const submitCategoryForm = async () => {
  if (savingCat.value) return;
  const name = (catForm.value.name || "").trim();
  if (!name) {
    uni.showToast({ title: "请填写分类名称", icon: "none" });
    return;
  }
  savingCat.value = true;
  try {
    const payload = {
      name,
      icon: catForm.value.icon || "tag",
      color: catForm.value.color || "pink",
    };
    if (catForm.value.id) {
      await api.ledger.updateWalletCategory(walletId.value, catForm.value.id, payload);
      uni.showToast({ title: "分类已更新", icon: "success" });
    } else {
      await api.ledger.createWalletCategory(walletId.value, payload);
      uni.showToast({ title: "分类已创建", icon: "success" });
    }
    catModalVisible.value = false;
    await loadDetail();
  } catch (_) {
  } finally {
    savingCat.value = false;
  }
};

const confirmDeleteCategory = () => {
  if (!catForm.value.id) return;
  uni.showModal({
    title: "确认删除分类",
    content: `确定删除「${catForm.value.name}」吗？历史存取流水和余额都会完整保留，仅变为未分类。`,
    confirmColor: "#e11d48",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        const deletedId = catForm.value.id;
        await api.ledger.deleteWalletCategory(walletId.value, deletedId);
        if (String(selectedCategoryId.value) === String(deletedId)) {
          selectedCategoryId.value = null;
        }
        catModalVisible.value = false;
        uni.showToast({ title: "已删除分类", icon: "success" });
        await loadDetail();
      } catch (_) {}
    },
  });
};

const openTxCategorySheet = (tx) => {
  txCatTarget.value = tx;
  txCatVisible.value = true;
};

const assignTxCategory = async (catId) => {
  if (!txCatTarget.value?.id) return;
  try {
    await api.ledger.updateWalletTxCategory(walletId.value, txCatTarget.value.id, {
      walletCategoryId: catId ?? null,
    });
    txCatVisible.value = false;
    txCatTarget.value = null;
    uni.showToast({ title: catId != null ? "已归类" : "已清除分类", icon: "success" });
    await loadDetail();
  } catch (_) {}
};

// ==================== 攒钱心愿单（左清右雾点亮） ====================
const openCreateWishSheet = () => {
  wishFormOriginalBg.value = "";
  wishFormBgPreview.value = "";
  wishForm.value = {
    id: null,
    title: "",
    icon: /旅|游|出行|度假/.test(detail.value?.wallet?.name || "") ? "travel" : "sparkles",
    background: "",
    targetAmount: "",
    note: "",
    categoryId: null,
    achieved: false,
  };
  wishModalVisible.value = true;
};

const openWishWall = (tab = "progress") => {
  const bId = detail.value?.wallet?.bookId ?? bookId.value ?? "";
  const wId = walletId.value ?? "";
  uni.navigateTo({
    url: `/subpackages/manage/wallet/wishes?bookId=${bId}&walletId=${wId}&tab=${tab}`,
  });
};

const goWishWallFromCelebrate = () => {
  celebrationWish.value = null;
  openWishWall("collected");
};

const openEditWishSheet = async (w) => {
  if (!w?.id) return;
  wishFormOriginalBg.value = w.background || "";
  wishFormBgPreview.value = w.background
    ? (wishBgUrl(w) || (await resolveCloudImageUrl(w.background, { slot: "wallet-cover" })))
    : "";
  wishAllocateAmount.value = "";
  wishDeallocateAmount.value = "";
  wishEditingRemaining.value = Number(w.remainingAmount || 0);
  wishEditingBalance.value = Number(w.wishBalance ?? (w.achieved ? 0 : w.savedAmount) ?? 0);
  wishEditingObj.value = w;
  wishForm.value = {
    id: w.id,
    title: w.title || "",
    icon: w.icon || "sparkles",
    background: w.background || "",
    targetAmount: w.targetAmount != null ? String(w.targetAmount) : "",
    note: w.note || "",
    categoryId: w.categoryId ?? null,
    achieved: Boolean(w.achieved),
  };
  wishModalVisible.value = true;
};

const fillSuggestedAllocate = () => {
  const avail = Number(detail.value?.unallocatedBalance || 0);
  const remain = Number(wishEditingRemaining.value || 0);
  const best = remain > 0 ? Math.min(avail, remain) : avail;
  if (best > 0) wishAllocateAmount.value = best.toFixed(2);
};

const submitWishAllocate = async () => {
  if (allocatingWish.value || !wishForm.value.id) return;
  const amt = Number(wishAllocateAmount.value);
  if (!Number.isFinite(amt) || amt <= 0) {
    uni.showToast({ title: "请输入大于 0 的划入金额", icon: "none" });
    return;
  }
  allocatingWish.value = true;
  try {
    const updated = await api.ledger.allocateWalletWish(walletId.value, wishForm.value.id, {
      amount: Number(amt.toFixed(2)),
    });
    wishAllocateAmount.value = "";
    wishModalVisible.value = false;
    await loadDetail();
    if (updated?.status === "READY") {
      try { uni.vibrateShort({ type: "medium" }); } catch (_) {}
      uni.showToast({ title: "已攒满 100%，可随时点击去圆梦", icon: "none", duration: 2400 });
    } else {
      uni.showToast({ title: "已划入心愿专款", icon: "success" });
    }
  } catch (_) {
  } finally {
    allocatingWish.value = false;
  }
};

const submitWishDeallocate = async () => {
  if (deallocatingWish.value || !wishForm.value.id) return;
  const amt = Number(wishDeallocateAmount.value);
  if (!Number.isFinite(amt) || amt <= 0) {
    uni.showToast({ title: "请输入大于 0 的退回金额", icon: "none" });
    return;
  }
  deallocatingWish.value = true;
  try {
    await api.ledger.deallocateWalletWish(walletId.value, wishForm.value.id, {
      amount: Number(amt.toFixed(2)),
    });
    wishDeallocateAmount.value = "";
    wishModalVisible.value = false;
    uni.showToast({ title: "已退回荷包自由余额", icon: "success" });
    await loadDetail();
  } catch (_) {
  } finally {
    deallocatingWish.value = false;
  }
};

const openFulfillWishSheet = (w) => {
  if (!w?.id || w.achieved) return;
  fulfillTargetWish.value = w;
  fulfillVisible.value = true;
};

const fulfillFromWishModal = () => {
  const target = wishEditingObj.value;
  closeWishModal();
  if (target) openFulfillWishSheet(target);
};

const onWishFulfilled = async (updatedWish) => {
  await loadDetail();
  if (updatedWish?.achieved) {
    try { uni.vibrateShort({ type: "medium" }); } catch (_) {}
    celebrationWish.value = updatedWish;
  } else {
    uni.showToast({ title: "已圆梦收藏", icon: "success" });
  }
};

const depositFromWishModal = () => {
  const targetWishId = wishForm.value.id;
  closeWishModal();
  openDepositSheet(targetWishId);
};

const closeWishModal = () => {
  const unsavedBg = wishForm.value.background;
  if (unsavedBg && unsavedBg !== wishFormOriginalBg.value) {
    deleteFromCloud(unsavedBg).catch(() => {});
  }
  wishModalVisible.value = false;
};

const pickWishFormCover = () => {
  chooseCardBackground({
    cardType: "wallet-wish-form",
    cropWidth: 680,
    cropHeight: 340,
    onDirectSelected: setCardBackground,
  });
};

const removeWishFormCover = () => {
  const currentBg = wishForm.value.background;
  if (currentBg && currentBg !== wishFormOriginalBg.value) {
    deleteFromCloud(currentBg).catch(() => {});
  }
  wishForm.value.background = "";
  wishFormBgPreview.value = "";
};

const submitWishForm = async () => {
  if (savingWish.value) return;
  const title = (wishForm.value.title || "").trim();
  if (!title) {
    uni.showToast({ title: "请填写心愿名称", icon: "none" });
    return;
  }
  const targetNum = Number(wishForm.value.targetAmount);
  if (!Number.isFinite(targetNum) || targetNum <= 0) {
    uni.showToast({ title: "请输入大于 0 的目标金额", icon: "none" });
    return;
  }
  savingWish.value = true;
  try {
    const oldBg = wishFormOriginalBg.value;
    const nextBg = (wishForm.value.background || "").trim();
    if (wishForm.value.id) {
      await api.ledger.updateWalletWish(walletId.value, wishForm.value.id, {
        title,
        icon: wishForm.value.icon || "sparkles",
        background: nextBg || null,
        clearBackground: !nextBg,
        targetAmount: Number(targetNum.toFixed(2)),
        note: (wishForm.value.note || "").trim(),
        categoryId: wishForm.value.categoryId ?? null,
        clearCategory: wishForm.value.categoryId == null,
      });
      if (oldBg && oldBg !== nextBg) {
        deleteFromCloud(oldBg).catch((err) => console.error("清理旧心愿背景失败", err));
      }
      wishFormOriginalBg.value = nextBg;
      uni.showToast({ title: "心愿已更新", icon: "success" });
    } else {
      const created = await api.ledger.createWalletWish(walletId.value, {
        title,
        icon: wishForm.value.icon || "sparkles",
        background: nextBg || null,
        targetAmount: Number(targetNum.toFixed(2)),
        note: (wishForm.value.note || "").trim(),
        categoryId: wishForm.value.categoryId ?? null,
      });
      wishFormOriginalBg.value = created?.background || nextBg;
      if (created?.lit && !created?.achieved) {
        celebrationWish.value = created;
      } else {
        uni.showToast({ title: "已放进心愿单", icon: "success" });
      }
    }
    wishModalVisible.value = false;
    await loadDetail();
  } catch (_) {
  } finally {
    savingWish.value = false;
  }
};

const quickAchieveWish = (w) => {
  if (!w?.id || w.achieved) return;
  uni.showModal({
    title: "确认标记已圆梦？",
    content: `「${w.title}」将永久锁定为圆梦高光卡片 🏆，即使后续花掉这笔钱也不会熄灭，并释放余下余额继续点亮下一个心愿！`,
    confirmText: "圆梦打卡",
    confirmColor: "#d97706",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.updateWalletWish(walletId.value, w.id, { achieved: true });
        try { uni.vibrateShort({ type: "medium" }); } catch (_) {}
        uni.showToast({ title: "🏆 恭喜圆梦成功！", icon: "none" });
        await loadDetail();
      } catch (_) {}
    },
  });
};

const pinWishTop = async () => {
  if (!wishForm.value.id) return;
  try {
    await api.ledger.updateWalletWish(walletId.value, wishForm.value.id, { pinTop: true });
    wishModalVisible.value = false;
    uni.showToast({ title: "已置顶优先点亮", icon: "success" });
    await loadDetail();
  } catch (_) {}
};

const toggleWishAchievedFromModal = async () => {
  if (!wishForm.value.id) return;
  const nextVal = !wishForm.value.achieved;
  try {
    await api.ledger.updateWalletWish(walletId.value, wishForm.value.id, { achieved: nextVal });
    wishModalVisible.value = false;
    uni.showToast({ title: nextVal ? "🏆 恭喜圆梦成功！" : "已恢复攒钱中", icon: "none" });
    await loadDetail();
  } catch (_) {}
};

const confirmDeleteWish = () => {
  if (!wishForm.value.id) return;
  const bgToDelete = wishFormOriginalBg.value || wishForm.value.background;
  uni.showModal({
    title: "删除攒钱心愿",
    content: `确定删除心愿「${wishForm.value.title}」吗？`,
    confirmColor: "#e11d48",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.deleteWalletWish(walletId.value, wishForm.value.id);
        if (bgToDelete) {
          deleteFromCloud(bgToDelete).catch(() => {});
        }
        wishFormOriginalBg.value = "";
        wishForm.value.background = "";
        wishModalVisible.value = false;
        uni.showToast({ title: "已删除心愿", icon: "success" });
        await loadDetail();
      } catch (_) {}
    },
  });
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

const openDepositSheet = async (presetWishId = null) => {
  const currentToday = refreshTodayISO();
  const validWishId =
    typeof presetWishId === "number" || (typeof presetWishId === "string" && /^\d+$/.test(presetWishId))
      ? Number(presetWishId)
      : null;
  depositForm.value = {
    sourceType: "MONTHLY_SURPLUS",
    sourceYear: year.value,
    sourceMonth: month.value,
    amount: "",
    txDate: currentToday,
    title: "",
    note: "",
    wishId: validWishId,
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
  const prevReadyIds = new Set(
    (detail.value?.wishes || []).filter((w) => w.status === "READY" || w.achieved).map((w) => String(w.id))
  );
  depositing.value = true;
  try {
    const payload = {
      amount: Number(amt.toFixed(2)),
      sourceType: depositForm.value.sourceType,
      txDate: depositForm.value.txDate || refreshTodayISO(),
      title: (depositForm.value.title || "").trim(),
      note: (depositForm.value.note || "").trim(),
      wishId: depositForm.value.wishId ?? null,
    };
    if (depositForm.value.sourceType === "MONTHLY_SURPLUS") {
      payload.sourceYear = depositForm.value.sourceYear;
      payload.sourceMonth = depositForm.value.sourceMonth;
    }
    await api.ledger.depositWallet(walletId.value, payload);
    depositVisible.value = false;
    await loadDetail();
    const newlyReady = (detail.value?.wishes || []).find(
      (w) => w.status === "READY" && !prevReadyIds.has(String(w.id))
    );
    if (newlyReady) {
      try { uni.vibrateShort({ type: "medium" }); } catch (_) {}
      uni.showToast({ title: `「${newlyReady.title}」已攒满 100%，可点击去圆梦`, icon: "none", duration: 2600 });
    } else {
      uni.showToast({ title: payload.wishId ? "已存入并锁定至心愿专款" : "已存入荷包自由余额", icon: "success" });
    }
  } catch (_) {
  } finally {
    depositing.value = false;
  }
};

// ==================== 转出逻辑 ====================
const openWithdrawSheet = () => {
  const currentToday = refreshTodayISO();
  withdrawForm.value = {
    amount: "",
    txDate: currentToday,
    title: "",
    note: "",
    walletCategoryId: selectedCategoryId.value && selectedCategoryId.value > 0 ? selectedCategoryId.value : null,
  };
  withdrawVisible.value = true;
};

const fillAllWithdraw = () => {
  const free = Number(detail.value?.wallet?.freeBalance ?? detail.value?.wallet?.balance ?? 0);
  const bal = Number(detail.value?.wallet?.balance || 0);
  const target = free > 0 ? free : bal;
  if (target > 0) withdrawForm.value.amount = target.toFixed(2);
};

const executeWithdraw = async (allowBorrow = false) => {
  const amt = Number(withdrawForm.value.amount);
  withdrawing.value = true;
  try {
    await api.ledger.withdrawWallet(walletId.value, {
      amount: Number(amt.toFixed(2)),
      txDate: withdrawForm.value.txDate || refreshTodayISO(),
      title: (withdrawForm.value.title || "").trim(),
      note: (withdrawForm.value.note || "").trim(),
      walletCategoryId: withdrawForm.value.walletCategoryId ?? null,
      allowBorrowFromWishes: Boolean(allowBorrow),
      wishEffect: allowBorrow ? "BORROW" : null,
    });
    withdrawVisible.value = false;
    uni.showToast({ title: allowBorrow ? "已临时挪用并转出" : "已转出", icon: "success" });
    await loadDetail();
  } catch (_) {
  } finally {
    withdrawing.value = false;
  }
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
    uni.showToast({ title: `余额不足（当前总余额 ¥${formatMoney(bal)}）`, icon: "none" });
    return;
  }
  const free = Number(detail.value?.wallet?.freeBalance ?? bal);
  if (amt > free + 0.0001) {
    const shortfall = amt - free;
    uni.showModal({
      title: "自由余额不足，是否临时挪用？",
      content: `荷包当前自由余额 ¥${formatMoney(free)}，其余 ¥${formatMoney(detail.value?.wallet?.wishLockedBalance || 0)} 已锁定在心愿专款中。本次需从心愿专款临时挪用 ¥${formatMoney(shortfall)}，被挪用心愿的进度将相应回退。`,
      confirmText: "确认临时挪用",
      confirmColor: "#d97706",
      success: (res) => {
        if (res.confirm) executeWithdraw(true);
      },
    });
    return;
  }
  await executeWithdraw(false);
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
  const isWishFormUpload = String(cardType || "") === "wallet-wish-form";
  try {
    uni.showLoading({ title: "上传中..." });
    const { fileID } = await uploadImageWithCompress(tempFilePath, {
      folder: "wallet-backgrounds",
      slot: "wallet-cover",
      quality: 80,
      needCompress: true,
    });
    const previewUrl = await resolveCloudImageUrl(fileID, { slot: "wallet-cover" });

    if (isWishFormUpload) {
      const prevTemp = wishForm.value.background;
      if (prevTemp && prevTemp !== wishFormOriginalBg.value && prevTemp !== fileID) {
        deleteFromCloud(prevTemp).catch(() => {});
      }
      wishForm.value.background = fileID;
      wishFormBgPreview.value = previewUrl || tempFilePath;
      uni.hideLoading();
      uni.showToast({ title: "背景图已上传，保存后生效", icon: "none" });
      return;
    }

    if (isFormUpload) {
      const prevTemp = walletForm.value.background;
      if (prevTemp && prevTemp !== walletFormOriginalBg.value && prevTemp !== fileID) {
        deleteFromCloud(prevTemp).catch(() => {});
      }
      walletForm.value.background = fileID;
      walletForm.value.enableBackground = true;
      walletFormBgPreview.value = previewUrl || tempFilePath;
      uni.hideLoading();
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
    uni.hideLoading();
    uni.showToast({ title: "封面设置成功", icon: "success" });
  } catch (error) {
    console.error("设置荷包封面失败", error);
    uni.hideLoading();
    uni.showToast({ title: "设置封面失败，请重试", icon: "none" });
  }
};

// ==================== 新建 / 编辑 / 归档 / 删除荷包 ====================
const openCreateSheet = () => {
  isEditMode.value = false;
  walletFormOriginalBg.value = "";
  walletFormBgPreview.value = "";
  walletForm.value = {
    name: "",
    icon: "wallet-purse",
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
    icon: getWalletVisual(w.icon, w.color).icon,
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
  if (tx.txType === "ENTRY_EXPENSE") return "wallet-purse";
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
  if (tx.sourceType === "WISH_FULFILL") return "心愿圆梦";
  if (tx.txType === "ENTRY_EXPENSE") return "记账支取";
  return "手动转出";
};

const txWishTagClass = (tx) => {
  if (tx.txType === "DEPOSIT") return "wish-pill";
  if (tx.wishEffect === "BORROW") return "wish-pill borrow";
  return "wish-pill fulfill";
};

const formatTxWishTag = (tx) => {
  if (tx.txType === "DEPOSIT") return `攒入 · ${tx.wishTitle}`;
  if (tx.wishEffect === "BORROW") return `临时挪用 · ${tx.wishTitle}`;
  return `✨ 圆梦 · ${tx.wishTitle}`;
};

onLoad(async (options) => {
  walletPrivacyHidden.value = isWalletPrivacyHidden();
  if (options?.year && Number(options.year)) year.value = Number(options.year);
  if (options?.month && Number(options.month)) month.value = Number(options.month);
  if (options?.bookId && Number(options.bookId)) bookId.value = Number(options.bookId);

  const resolvedWalletId = Number(options?.id || options?.walletId || 0);
  if (resolvedWalletId > 0) {
    walletId.value = resolvedWalletId;
    await loadDetail();
    hasLoadedOnce = true;
    if (options?.action === "deposit" && detail.value && !detail.value.wallet.archived) {
      await openDepositSheet();
    }
    return;
  }

  if (options?.mode === "create") {
    openedInCreateMode.value = true;
    await loadBookWallets(bookId.value);
    hasLoadedOnce = true;
    openCreateSheet();
  }
});

onShow(() => {
  syncChrome(false);
  refreshTodayISO();
  walletPrivacyHidden.value = isWalletPrivacyHidden();
  wishMaskStyle.value = getWishMaskStyle("frost");
  if (hasLoadedOnce && walletId.value) {
    loadDetail();
  }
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
.hero-split-strip {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10rpx;
  margin-top: 10rpx;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, rgba(90, 124, 154, 0.08));
}
.hero-split-item {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
}
.hero-split-dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
}
.hero-split-dot.free {
  background: var(--theme-inc-color, #16a34a);
}
.hero-split-dot.locked {
  background: #f59e0b;
}
.hero-split-label {
  font-size: 21rpx;
  color: var(--theme-text-muted, #64748b);
}
.hero-split-val {
  font-size: 22rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  font-variant-numeric: tabular-nums;
}
.hero-split-sep {
  font-size: 21rpx;
  color: var(--theme-text-muted, #94a3b8);
}
.hero-card.has-bg .hero-split-strip {
  background: rgba(15, 23, 42, 0.36);
  border: 1rpx solid rgba(255, 255, 255, 0.22);
}
.hero-card.has-bg .hero-split-label,
.hero-card.has-bg .hero-split-sep {
  color: rgba(255, 255, 255, 0.8);
}
.hero-card.has-bg .hero-split-val {
  color: #ffffff;
}
.withdraw-avail-col {
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.withdraw-locked-sub {
  font-size: 20rpx;
  font-weight: 600;
  color: #b45309;
}
.field-warn {
  font-size: 21rpx;
  font-weight: 600;
  color: #d97706;
  line-height: 1.45;
}
.tx-tag.wish-pill.fulfill {
  background: rgba(245, 158, 11, 0.16);
  color: #b45309;
  font-weight: 700;
}
.tx-tag.wish-pill.borrow {
  background: rgba(239, 68, 68, 0.14);
  color: #dc2626;
  font-weight: 700;
}
.wish-pct-badge.ready {
  background: linear-gradient(135deg, #f59e0b 0%, #d97706 100%);
  color: #ffffff;
}
.wish-save-pill.fulfill {
  background: linear-gradient(135deg, #f59e0b 0%, #d97706 100%);
  color: #ffffff;
}
.alloc-box.dealloc {
  background: rgba(245, 158, 11, 0.08);
  border-color: rgba(245, 158, 11, 0.26);
}
.alloc-submit-btn.neutral {
  background: #475569;
  color: #ffffff;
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

/* ==================== 方案 A：无框极简区块头 ==================== */
.minimal-sec-wrap {
  margin-bottom: 20rpx;
}
.minimal-sec-wrap.cat-sec-wrap {
  margin-bottom: 18rpx;
}
.minimal-sec-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding: 0 4rpx 12rpx;
}
.minimal-sec-left {
  display: flex;
  align-items: baseline;
  gap: 12rpx;
  min-width: 0;
}
.minimal-sec-title {
  font-size: 28rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  letter-spacing: 0.4rpx;
}
.minimal-sec-meta {
  font-size: 21rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #829ab1);
}
.minimal-sec-meta.full {
  color: #d97706;
  font-weight: 700;
}
.minimal-sec-actions {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  flex-shrink: 0;
}
.minimal-sec-link {
  padding: 7rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, rgba(148, 163, 184, 0.14));
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 21rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.minimal-sec-action {
  padding: 7rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.14));
  color: var(--theme-badge-text, #d64580);
  font-size: 22rpx;
  font-weight: 700;
  flex-shrink: 0;
}

.wish-collected-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18rpx;
  padding: 24rpx 26rpx;
  border-radius: 24rpx;
  background: linear-gradient(135deg, rgba(251, 191, 36, 0.16) 0%, rgba(245, 158, 11, 0.08) 100%);
  border: 1.5rpx solid rgba(245, 158, 11, 0.42);
}
.wish-collected-title {
  font-size: 26rpx;
  font-weight: 800;
  color: #b45309;
}
.wish-collected-cta {
  font-size: 23rpx;
  font-weight: 800;
  color: #b45309;
  flex-shrink: 0;
}

/* 心愿空态极简引导条 */
.wish-empty-strip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18rpx;
  padding: 24rpx 26rpx;
  border-radius: 24rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.82));
  border: 1.5rpx dashed var(--theme-input-border, rgba(214, 90, 98, 0.34));
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(90, 124, 154, 0.06));
}
.wish-empty-copy {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}
.wish-empty-title {
  font-size: 26rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.wish-empty-sub {
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.45;
}
.wish-empty-cta {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #d64580);
  flex-shrink: 0;
}

/* 心愿单：单心愿全宽 / 多心愿宽屏横滑 */
.wish-single-wrap {
  width: 100%;
}
.wish-rail-scroll {
  width: 100%;
  white-space: nowrap;
}
.wish-rail-inner {
  display: inline-flex;
  align-items: stretch;
  gap: 16rpx;
  padding: 2rpx 4rpx 6rpx 0;
}
.wish-stage {
  position: relative;
  overflow: hidden;
  border-radius: 26rpx;
  height: 216rpx;
  background: #1e293b;
  box-shadow: 0 12rpx 28rpx rgba(15, 23, 42, 0.14);
  box-sizing: border-box;
  isolation: isolate;
}
.wish-stage.single {
  width: 100%;
}
.wish-stage.multi {
  width: 604rpx;
  flex-shrink: 0;
}
.wish-stage.state-lit {
  box-shadow: 0 0 0 2.5rpx rgba(255, 214, 165, 0.85), 0 14rpx 34rpx rgba(245, 158, 11, 0.24);
}
.wish-stage.state-achieved {
  box-shadow: 0 0 0 2.5rpx rgba(251, 191, 36, 0.92), 0 14rpx 36rpx rgba(245, 158, 11, 0.28);
}

.wish-bg-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  z-index: 0;
}

/* 无上传照片时的 4 套高质感大气渐变底图（含柔光球，左清右雾同样层次分明） */
.wish-bg-fallback {
  position: absolute;
  inset: 0;
  z-index: 0;
  overflow: hidden;
}
.wish-bg-fallback.grad-0 {
  background: linear-gradient(125deg, #2b264d 0%, #6d3d64 52%, #d87a68 100%);
}
.wish-bg-fallback.grad-1 {
  background: linear-gradient(125deg, #16324f 0%, #2a6277 54%, #6db3a8 100%);
}
.wish-bg-fallback.grad-2 {
  background: linear-gradient(125deg, #4b252c 0%, #9b4b4c 52%, #e6a16c 100%);
}
.wish-bg-fallback.grad-3 {
  background: linear-gradient(125deg, #242947 0%, #4a4e7d 50%, #b57ba6 100%);
}
.wish-orb {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}
.wish-orb.orb-a {
  width: 240rpx;
  height: 240rpx;
  left: -40rpx;
  top: -70rpx;
  background: radial-gradient(circle, rgba(254, 240, 199, 0.56) 0%, rgba(254, 240, 199, 0) 70%);
}
.wish-orb.orb-b {
  width: 280rpx;
  height: 280rpx;
  right: -30rpx;
  bottom: -90rpx;
  background: radial-gradient(circle, rgba(251, 146, 168, 0.42) 0%, rgba(251, 146, 168, 0) 72%);
}

/* 未达进度右侧毛玻璃模糊层（左清右雾核心视觉） */
.wish-frost-veil {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  z-index: 1;
  pointer-events: none;
  backdrop-filter: blur(12px) saturate(0.68) brightness(0.86);
  -webkit-backdrop-filter: blur(12px) saturate(0.68) brightness(0.86);
  background: linear-gradient(90deg, rgba(255, 255, 255, 0.24) 0%, rgba(255, 255, 255, 0.14) 100%);
  transition: left 0.36s cubic-bezier(0.22, 1, 0.36, 1);
}
.wish-frost-veil.is-gray {
  backdrop-filter: none;
  -webkit-backdrop-filter: none;
  background: rgba(24, 28, 36, 0.48);
}

/* 底部文字可读渐暗层 */
.wish-read-scrim {
  position: absolute;
  inset: 0;
  z-index: 2;
  pointer-events: none;
  background: linear-gradient(
    180deg,
    rgba(15, 23, 42, 0.18) 0%,
    rgba(15, 23, 42, 0.08) 42%,
    rgba(15, 23, 42, 0.66) 100%
  );
}
.wish-read-scrim.is-gray {
  background: linear-gradient(
    180deg,
    rgba(15, 23, 42, 0.08) 0%,
    rgba(15, 23, 42, 0) 30%,
    rgba(15, 23, 42, 0) 64%,
    rgba(15, 23, 42, 0.46) 100%
  );
}

/* 进度边界微光竖线 */
.wish-light-seam {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 3rpx;
  z-index: 3;
  pointer-events: none;
  background: linear-gradient(
    180deg,
    rgba(255, 255, 255, 0.14) 0%,
    rgba(255, 255, 255, 0.94) 46%,
    rgba(254, 243, 199, 0.96) 56%,
    rgba(255, 255, 255, 0.14) 100%
  );
  box-shadow: 0 0 18rpx 4rpx rgba(255, 245, 220, 0.52), -10rpx 0 22rpx rgba(255, 255, 255, 0.22);
  transition: left 0.36s cubic-bezier(0.22, 1, 0.36, 1);
}
.wish-light-seam.is-gray {
  width: 2rpx;
  background: rgba(255, 255, 255, 0.86);
  box-shadow: 0 0 10rpx rgba(255, 255, 255, 0.42);
}

.wish-stage-content {
  position: relative;
  z-index: 4;
  height: 100%;
  padding: 22rpx 26rpx 22rpx;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}
.wish-stage-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16rpx;
}
.wish-stage-title-col {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}
.wish-stage-title {
  font-size: 31rpx;
  font-weight: 800;
  color: #ffffff;
  line-height: 1.2;
  text-shadow: 0 2rpx 10rpx rgba(15, 23, 42, 0.42);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.wish-stage-note {
  font-size: 21rpx;
  color: rgba(255, 255, 255, 0.84);
  text-shadow: 0 2rpx 6rpx rgba(15, 23, 42, 0.38);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.wish-pct-badge {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.42);
  border: 1rpx solid rgba(255, 255, 255, 0.26);
  backdrop-filter: blur(8px);
  -webkit-backdrop-filter: blur(8px);
  font-size: 21rpx;
  font-weight: 800;
  color: #ffffff;
  font-variant-numeric: tabular-nums;
  flex-shrink: 0;
}
.wish-pct-badge.lit {
  background: linear-gradient(135deg, rgba(254, 243, 199, 0.96), rgba(251, 191, 36, 0.94));
  border-color: rgba(255, 255, 255, 0.72);
  color: #451a03;
  box-shadow: 0 4rpx 14rpx rgba(245, 158, 11, 0.38);
}
.wish-pct-badge.achieved {
  background: linear-gradient(135deg, rgba(251, 191, 36, 0.94), rgba(245, 158, 11, 0.94));
  border-color: rgba(254, 243, 199, 0.8);
  color: #451a03;
  box-shadow: 0 4rpx 14rpx rgba(245, 158, 11, 0.42);
}

.wish-stage-bottom {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 14rpx;
}
.wish-stage-money {
  display: flex;
  align-items: baseline;
  gap: 6rpx;
  min-width: 0;
}
.wish-stage-saved {
  font-size: 30rpx;
  font-weight: 800;
  color: #ffffff;
  font-variant-numeric: tabular-nums;
  text-shadow: 0 2rpx 8rpx rgba(15, 23, 42, 0.45);
}
.wish-stage-target {
  font-size: 21rpx;
  font-weight: 600;
  color: rgba(255, 255, 255, 0.8);
  font-variant-numeric: tabular-nums;
}
.wish-stage-foot-right {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.wish-save-pill {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.24);
  border: 1rpx solid rgba(255, 255, 255, 0.36);
  backdrop-filter: blur(6px);
  -webkit-backdrop-filter: blur(6px);
  color: #ffffff;
  font-size: 20rpx;
  font-weight: 700;
}
.wish-stage-hint {
  font-size: 20rpx;
  font-weight: 600;
  color: rgba(255, 255, 255, 0.9);
  text-shadow: 0 2rpx 6rpx rgba(15, 23, 42, 0.36);
}
.wish-stage-hint.achieved {
  color: #fde68a;
  font-weight: 700;
}
.wish-stage-hint.muted {
  color: rgba(255, 255, 255, 0.72);
}
.wish-achieve-pill {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.92);
  color: #b45309;
  font-size: 20rpx;
  font-weight: 800;
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.22);
}

/* 底部极细高光进度丝线 */
.wish-hairline {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 5rpx;
  background: rgba(255, 255, 255, 0.22);
  z-index: 5;
}
.wish-hairline-fill {
  height: 100%;
  background: linear-gradient(90deg, rgba(255, 255, 255, 0.82) 0%, #fde68a 100%);
  transition: width 0.36s cubic-bezier(0.22, 1, 0.36, 1);
}
.wish-hairline-fill.lit,
.wish-hairline-fill.achieved {
  background: linear-gradient(90deg, #fcd34d 0%, #fef08a 50%, #f59e0b 100%);
}

/* 弹窗内心愿背景左清右雾小预览 */
.wish-cover-preview {
  position: relative;
  height: 184rpx;
  border-radius: 22rpx;
  overflow: hidden;
  background: #1e293b;
}
.wish-cover-demo-frost {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  left: 55%;
  z-index: 1;
  pointer-events: none;
  backdrop-filter: blur(10px) saturate(0.72) brightness(0.88);
  -webkit-backdrop-filter: blur(10px) saturate(0.72) brightness(0.88);
  background: rgba(255, 255, 255, 0.18);
}
.wish-cover-demo-frost.is-gray {
  backdrop-filter: none;
  -webkit-backdrop-filter: none;
  background: rgba(24, 28, 36, 0.48);
}
.wish-cover-demo-seam {
  position: absolute;
  top: 0;
  bottom: 0;
  left: 55%;
  width: 2rpx;
  z-index: 2;
  pointer-events: none;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.2), rgba(255, 255, 255, 0.95), rgba(255, 255, 255, 0.2));
}
.wish-cover-demo-seam.is-gray {
  background: rgba(255, 255, 255, 0.86);
}
.cover-preview-mask.is-gray {
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.06) 0%, rgba(15, 23, 42, 0) 56%, rgba(15, 23, 42, 0.46) 100%);
}

/* ==================== 方案 A：无框磨砂自动居中分类条 ==================== */
.cat-empty-strip {
  padding: 4rpx 0;
}
.cat-suggest-row {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
}
.cat-suggest-chip {
  padding: 12rpx 24rpx;
  border-radius: 999rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.86));
  border: 1rpx solid var(--theme-card-border, rgba(90, 124, 154, 0.16));
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-main, #3c5873);
  box-shadow: var(--theme-card-shadow, 0 4rpx 12rpx rgba(90, 124, 154, 0.06));
}
.cat-rail-scroll {
  width: 100%;
  white-space: nowrap;
}
.cat-rail-row {
  display: inline-flex;
  align-items: stretch;
  gap: 14rpx;
  padding: 4rpx 8rpx 8rpx 2rpx;
}
.cat-rail-chip {
  flex-shrink: 0;
  min-width: 172rpx;
  max-width: 280rpx;
  padding: 16rpx 24rpx;
  border-radius: 22rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.88));
  border: 1rpx solid var(--theme-card-border, rgba(90, 124, 154, 0.12));
  box-shadow: var(--theme-card-shadow, 0 6rpx 16rpx rgba(90, 124, 154, 0.06));
  display: flex;
  flex-direction: column;
  gap: 6rpx;
  box-sizing: border-box;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}
.cat-rail-chip.active {
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  border-color: transparent;
  box-shadow: var(--theme-card-shadow, 0 10rpx 22rpx rgba(214, 90, 98, 0.24));
}
.crc-name {
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.cat-rail-chip.active .crc-name {
  color: var(--theme-accent-text, #ffffff);
}
.crc-amt {
  font-size: 21rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #7a93aa);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}
.cat-rail-chip.active .crc-amt {
  color: var(--theme-accent-text, #ffffff);
  opacity: 0.86;
}

/* 明细头部分类筛选胶囊 & 行内分类标签 */
.tx-list-head-left {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex-wrap: wrap;
}
.tx-filter-badge {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.14));
  color: var(--theme-badge-text, #d64580);
  font-size: 20rpx;
  font-weight: 700;
}
.tx-tag.cat-pill {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.12));
  color: var(--theme-badge-text, #d64580);
  font-weight: 700;
}
.tx-tag.wish-pill {
  background: rgba(245, 158, 11, 0.14);
  color: #b45309;
  font-weight: 700;
}
.field-sub-tip {
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.45;
}
.alloc-box {
  padding: 18rpx 20rpx;
  border-radius: 20rpx;
  background: rgba(16, 185, 129, 0.08);
  border: 1rpx solid rgba(16, 185, 129, 0.26);
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}
.alloc-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
}
.alloc-title {
  font-size: 23rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.alloc-avail {
  font-size: 21rpx;
  font-weight: 700;
  color: var(--theme-inc-color, #16a34a);
  font-variant-numeric: tabular-nums;
}
.alloc-sub {
  font-size: 20rpx;
  color: var(--theme-text-muted, #64748b);
  line-height: 1.45;
}
.alloc-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.alloc-input {
  flex: 1;
  min-width: 0;
  height: 68rpx;
  padding: 0 18rpx;
  border-radius: 14rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-input-border, #d8e4ee);
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.alloc-quick-btn {
  padding: 0 16rpx;
  height: 68rpx;
  line-height: 68rpx;
  border-radius: 14rpx;
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.14));
  color: var(--theme-badge-text, #d64580);
  font-size: 21rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.alloc-submit-btn {
  padding: 0 24rpx;
  height: 68rpx;
  line-height: 68rpx;
  border-radius: 14rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 22rpx;
  font-weight: 800;
  flex-shrink: 0;
}
.alloc-submit-btn.disabled {
  opacity: 0.5;
}
.celebrate-later {
  margin-top: 4rpx;
  font-size: 23rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #7a93aa);
  padding: 8rpx 20rpx;
}
.tx-tag.cat-assign {
  border: 1rpx dashed var(--theme-input-border, rgba(90, 124, 154, 0.34));
  background: transparent;
  color: var(--theme-text-muted, #7a93aa);
  font-weight: 600;
}

/* 弹窗内分类选择胶囊 & 心愿快捷操作 */
.inline-cat-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.inline-cat-chip {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  border: 1rpx solid var(--theme-input-border, rgba(90, 124, 154, 0.18));
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #4b6884);
}
.inline-cat-chip.active {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
}
.wish-edit-actions {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
  margin-top: 6rpx;
}
.wish-act-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  height: 76rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f6fa);
  border: 1rpx solid var(--theme-input-border, rgba(90, 124, 154, 0.18));
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #3c5873);
}
.wish-act-btn.gold {
  background: rgba(245, 158, 11, 0.14);
  border-color: rgba(245, 158, 11, 0.4);
  color: #b45309;
}

/* 流水快速归类弹窗 */
.tx-cat-target-name {
  font-size: 24rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.tx-cat-opt-list {
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}
.tx-cat-opt-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20rpx 22rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f6f9fc);
  border: 1.5rpx solid transparent;
}
.tx-cat-opt-row.active {
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.12));
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.tx-cat-opt-left {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.tx-cat-opt-title {
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.tx-cat-opt-check {
  font-size: 26rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #d64580);
}

/* 心愿点亮高光庆祝弹层 */
.celebrate-mask {
  position: fixed;
  inset: 0;
  z-index: 200;
  background: rgba(15, 23, 42, 0.62);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40rpx;
}
.celebrate-card {
  width: 100%;
  max-width: 580rpx;
  border-radius: 32rpx;
  padding: 44rpx 34rpx 34rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx solid rgba(251, 191, 36, 0.58);
  box-shadow: 0 24rpx 64rpx rgba(255, 107, 157, 0.34);
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 16rpx;
}
.celebrate-photo-wrap {
  width: 100%;
  height: 240rpx;
  border-radius: 22rpx;
  overflow: hidden;
  box-shadow: 0 10rpx 26rpx rgba(245, 158, 11, 0.24);
}
.celebrate-photo {
  width: 100%;
  height: 100%;
  display: block;
}
.celebrate-halo {
  width: 112rpx;
  height: 112rpx;
  border-radius: 32rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #fbbf24 100%));
  box-shadow: 0 12rpx 32rpx rgba(255, 107, 157, 0.42);
  display: flex;
  align-items: center;
  justify-content: center;
}
.celebrate-badge {
  font-size: 23rpx;
  font-weight: 800;
  color: #d97706;
  background: rgba(245, 158, 11, 0.16);
  padding: 6rpx 20rpx;
  border-radius: 999rpx;
}
.celebrate-title {
  font-size: 34rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.celebrate-sub {
  font-size: 24rpx;
  color: var(--theme-text-muted, #64748b);
  line-height: 1.55;
}
.celebrate-btn {
  margin-top: 10rpx;
  width: 100%;
  height: 84rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 27rpx;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
