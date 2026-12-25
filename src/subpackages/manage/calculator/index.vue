<template>
  <view class="container" :class="themeClass" :style="themeStyle">
    <CustomHeader :title="calculator.name || '分账计算'" />

    <view v-if="calculator.id" class="calculator-toolbar">
      <text
        class="access-pill"
        :class="calculator.currentRole === 'OWNER' ? 'owner' : 'shared'"
      >{{ calculator.currentRole === 'OWNER' ? '我创建的' : '同伴共享' }}</text>
      <view class="toolbar-actions">
        <view v-if="canManageCompanions" class="toolbar-pill" @tap="viewCompanions">
          <AppIcon name="users" color="#4b6884" :size="24" />
          <text>同伴</text>
        </view>
        <view class="toolbar-pill bills-pill" @tap="viewBillList">
          <AppIcon name="file-text" color="#2f7a78" :size="24" />
          <text>历史账单</text>
          <text class="iconfont icon-a-icon-right pill-arrow"></text>
        </view>
      </view>
    </view>

    <view v-if="!calculator.id" class="empty-calc-card">
      <text class="empty-calc-title">{{ refreshing ? "正在加载分账方案…" : "请先选择分账方案" }}</text>
      <text class="empty-calc-desc">{{
        refreshing
          ? "稍等片刻，正在读取费用项与分摊规则"
          : (errorMessage || "请从分账首页选择已有方案或新建方案后开始计算")
      }}</text>
      <button v-if="!refreshing" class="btn btn-primary empty-calc-btn" @tap="goSplitHome">
        返回分账首页
      </button>
    </view>

    <view v-else class="form-container">
      <!-- 语音/口述快填账单条（仅临时音频流转写，不上传 OSS） -->
      <view v-if="calculator.id" class="voice-fill-card">
        <view class="voice-fill-top">
          <view
            class="voice-fill-hold-btn"
            :class="{ recording: voiceRecording, warning: voiceRecording && voiceSeconds >= 45 }"
            @touchstart.prevent="startVoiceFill"
            @touchend.prevent="stopVoiceFill"
            @touchcancel.prevent="cancelVoiceFill"
          >
            <AppIcon name="mic" color="#ffffff" :size="26" />
            <text>{{
              voiceRecording
                ? (voiceSeconds >= 45 ? `剩 ${voiceRemaining}s，松开快填` : `正在听 ${voiceSeconds}s，松开快填`)
                : "按住口述快填金额"
            }}</text>
          </view>
          <view class="voice-fill-text-toggle" @tap="voiceTextOpen = !voiceTextOpen">
            <text>{{ voiceTextOpen ? "收起文字" : "文字快填" }}</text>
          </view>
        </view>
        <view v-if="voiceTextOpen" class="voice-text-box">
          <input
            v-model="voiceTextDraft"
            class="voice-text-input"
            maxlength="200"
            placeholder="如：水费85 电费240 燃气62 住了18天 李子垫付"
            confirm-type="done"
            @confirm="submitTextFill"
          />
          <button
            class="voice-text-submit"
            :loading="voiceParsing"
            :disabled="voiceParsing || !voiceTextDraft.trim()"
            @tap="submitTextFill"
          >快填</button>
        </view>
        <text v-if="voiceFillBanner" class="voice-fill-banner">{{ voiceFillBanner }}</text>
      </view>

      <view v-if="editingBillId" class="edit-bill-banner">
        <view class="edit-bill-copy">
          <text class="edit-bill-title">正在编辑历史账单</text>
          <text class="edit-bill-sub">修改金额、天数或备注后重新试算，确认将直接更新原账单</text>
        </view>
        <text class="edit-bill-cancel" @tap="cancelEditBill">取消编辑</text>
      </view>

      <view v-if="ledgerBanner" class="ledger-banner">
        <view class="ledger-banner-head">
          <view class="ledger-banner-row">
            <AppIcon name="sparkles" color="#d64580" :size="26" />
            <text class="ledger-banner-title">{{ ledgerBanner }}</text>
          </view>
          <view
            v-if="ledgerAllocations.length"
            class="ledger-review-trigger"
            @tap="openAllocationModal('ALL')"
          >
            <text>明细复核</text>
            <text class="iconfont icon-a-icon-right review-arrow"></text>
          </view>
        </view>

        <!-- 待确认归类优先高亮提醒（不静默塞入首项，防漏防错） -->
        <view
          v-if="allocationSummary.unassignedGroup.count > 0"
          class="ledger-unassigned-card"
          @tap="openAllocationModal(UNASSIGNED_KEY)"
        >
          <view class="unassigned-left">
            <text class="unassigned-badge">⚠️ 待确认 {{ allocationSummary.unassignedGroup.count }} 笔</text>
            <text class="unassigned-desc">共 ¥{{ allocationSummary.unassignedGroup.amount.toFixed(2) }} 暂未计入分账</text>
          </view>
          <text class="unassigned-cta">去选归属 ›</text>
        </view>

        <!-- 智能归类汇总网格：无论 10 笔还是 300 笔，首屏固定高度整洁展示，点击查看/调整对应明细 -->
        <view
          v-if="allocationSummary.activeFeeGroups.length"
          class="ledger-group-grid"
        >
          <view
            v-for="grp in allocationSummary.activeFeeGroups"
            :key="grp.feeKey"
            class="ledger-group-card"
            @tap="openAllocationModal(grp.feeKey)"
          >
            <view class="grp-top">
              <text class="grp-name">{{ grp.emoji ? `${grp.emoji} ` : "" }}{{ grp.feeName }}</text>
              <text class="grp-count">{{ grp.count }}笔 ›</text>
            </view>
            <text class="grp-amount">¥{{ grp.amount.toFixed(2) }}</text>
          </view>
        </view>

        <view
          v-if="allocationSummary.excludedGroup.count > 0"
          class="ledger-excluded-bar"
          @tap="openAllocationModal(EXCLUDED_KEY)"
        >
          <text>本次不分 {{ allocationSummary.excludedGroup.count }} 笔 · ¥{{ allocationSummary.excludedGroup.amount.toFixed(2) }}</text>
          <text class="excluded-link">查看 ›</text>
        </view>

        <text v-if="ledgerMappingHint" class="ledger-banner-sub">{{ ledgerMappingHint }}</text>
      </view>

      <!-- 三步流程轻提示 -->
      <view class="bill-steps-bar">
        <view class="step-pill active">
          <text class="step-dot">1</text>
          <text>填金额</text>
        </view>
        <text class="step-sep">›</text>
        <view class="step-pill" :class="{ active: showResult }">
          <text class="step-dot">2</text>
          <text>看试算</text>
        </view>
        <text class="step-sep">›</text>
        <view class="step-pill" :class="{ active: hasSaved }">
          <text class="step-dot">3</text>
          <text>确认保存</text>
        </view>
      </view>

      <!-- 账单周期（年月并排双列） -->
      <view class="section-head">
        <text class="section-label">账单周期</text>
      </view>
      <view class="period-grid">
        <picker mode="selector" :range="yearOptions" :value="yearIndex" @change="onYearChange">
          <view class="picker-card">
            <text class="picker-caption">年份</text>
            <view class="picker-val-row">
              <text class="picker-label">{{ form.year ? `${form.year}年` : "请选择" }}</text>
              <text class="iconfont icon-a-icon-down picker-arrow"></text>
            </view>
          </view>
        </picker>
        <picker mode="selector" :range="monthOptions" :value="monthIndex" @change="onMonthChange">
          <view class="picker-card">
            <text class="picker-caption">月份</text>
            <view class="picker-val-row">
              <text class="picker-label">{{ form.month ? `${form.month}月` : "请选择" }}</text>
              <text class="iconfont icon-a-icon-down picker-arrow"></text>
            </view>
          </view>
        </picker>
      </view>

      <!-- 天数比例输入区 -->
      <view v-if="config.useStayDays" class="days-card">
        <view class="days-card-head">
          <view class="days-card-head-left">
            <AppIcon name="calendar" color="#2f7a78" :size="24" />
            <text class="days-card-title">天数比例参数</text>
          </view>
          <text
            class="days-auto-tag"
            :class="{ resettable: Number(form.totalDays) !== selectedMonthDays }"
            @tap="syncTotalDaysForPeriod"
          >{{ Number(form.totalDays) === selectedMonthDays ? `${form.month}月共 ${selectedMonthDays} 天` : `恢复 ${selectedMonthDays} 天` }}</text>
        </view>
        <view class="days-grid">
          <view class="day-field">
            <text class="day-label">{{ dayLabels.total }}</text>
            <view class="day-input-box">
              <input v-model.number="form.totalDays" type="number" class="day-input" :placeholder="String(selectedMonthDays)" />
              <text class="day-unit">天</text>
            </view>
          </view>
          <view class="day-field">
            <text class="day-label">{{ dayLabels.counted }}</text>
            <view class="day-input-box">
              <input v-model.number="form.ownerDays" type="number" class="day-input" placeholder="0" />
              <text class="day-unit">天</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 每人独立入住天数输入区 -->
      <view v-if="config.useMemberDays && memberDefinitions.length" class="days-card member-days-card">
        <view class="days-card-head">
          <view class="days-card-head-left">
            <AppIcon name="users" color="#2f7a78" :size="24" />
            <text class="days-card-title">每人入住天数（默认满月 {{ selectedMonthDays }} 天）</text>
          </view>
          <text class="days-auto-tag resettable" @tap="resetMemberDaysToFullMonth">全员满月</text>
        </view>
        <view class="member-days-grid">
          <view v-for="m in memberDefinitions" :key="m.key" class="day-field">
            <text class="day-label">{{ m.emoji ? `${m.emoji} ${m.name}` : m.name }}</text>
            <view class="day-input-box">
              <input
                v-model.number="form.memberDays[m.key]"
                type="number"
                class="day-input"
                :placeholder="String(selectedMonthDays)"
              />
              <text class="day-unit">天</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 费用项输入区 -->
      <view class="section-head">
        <text class="section-label">费用明细</text>
        <text class="section-total">已填合计 ¥{{ enteredFeeTotal.toFixed(2) }}</text>
      </view>
      <view class="fee-list">
        <view
          v-for="fee in feeDefinitions"
          :key="fee.key"
          class="fee-row"
          :class="{ prefilled: isPrefilledFee(fee.key) }"
        >
          <view class="fee-left">
            <view class="fee-icon-badge">
              <text v-if="fee.emoji" class="fee-logo">{{ fee.emoji }}</text>
              <AppIcon v-else name="coins" color="#5a7c9a" :size="28" />
            </view>
            <view class="fee-name-col">
              <text class="fee-name">{{ fee.name }}</text>
              <text v-if="isPrefilledFee(fee.key)" class="fee-prefill-tag">已带入</text>
              <text
                v-else-if="lastFeeAmount(fee.key) != null && !hasFeeValue(fee.key)"
                class="fee-last-chip clickable"
                @tap="applySingleLastFee(fee.key)"
              >{{ lastBillPeriodLabel }} ¥{{ lastFeeAmount(fee.key).toFixed(2) }} · 沿用</text>
              <text
                v-else-if="lastFeeAmount(fee.key) != null"
                class="fee-last-chip"
              >{{ lastBillPeriodLabel }} ¥{{ lastFeeAmount(fee.key).toFixed(2) }}</text>
            </view>
          </view>
          <view class="fee-input-box">
            <text class="currency-prefix">¥</text>
            <input
              v-model="form.fees[fee.key]"
              type="digit"
              class="fee-input"
              placeholder="0.00"
              placeholder-class="fee-placeholder"
            />
          </view>
        </view>
      </view>

      <!-- 分配方案切换 -->
      <view v-if="config.rules.length > 1" class="rule-section">
        <view class="section-head">
          <text class="section-label">分配方案</text>
        </view>
        <view class="rule-chips">
          <view
            v-for="(name, idx) in ruleNames"
            :key="idx"
            class="rule-chip"
            :class="{ active: ruleIndex === idx }"
            @tap="ruleIndex = idx"
          >
            {{ name }}
          </view>
        </view>
      </view>

      <!-- 按需垫付人选择（支持从共享账本流水自动汇总每人垫付，也支持手动指定） -->
      <view v-if="memberDefinitions.length >= 2" class="payer-section">
        <view class="section-head">
          <text class="section-label">
            {{ payerMode === 'ledgerAuto' ? '垫付金额（已从记账流水自动汇总）' : '垫付人（选填 · 默认不跟踪收款）' }}
          </text>
          <view class="payer-mode-links">
            <text
              v-if="payerMode !== 'ledgerAuto' && autoPaidSummary.length > 0"
              class="section-action-link teal"
              @tap="restoreAutoLedgerPayers"
            >恢复自动汇总</text>
            <text
              v-if="payerMode === 'ledgerAuto'"
              class="section-action-link"
              @tap="switchFromAutoToManualPayer"
            >改手动指定</text>
            <text
              v-else-if="feeDefinitions.length > 1"
              class="section-action-link"
              @tap="togglePayerMode"
            >{{ payerMode === 'perFee' ? '改回整单垫付' : '按项分别指定' }}</text>
          </view>
        </view>

        <view v-if="payerMode === 'ledgerAuto'" class="auto-paid-card">
          <view class="auto-paid-list">
            <view v-for="m in memberDefinitions" :key="m.key" class="auto-paid-item">
              <view class="auto-paid-member">
                <text class="auto-paid-name">{{ m.emoji ? `${m.emoji} ${m.name}` : m.name }}</text>
                <text v-if="autoPaidCountFor(m.key) > 0" class="auto-paid-cnt">{{ autoPaidCountFor(m.key) }}笔</text>
              </view>
              <view class="auto-paid-input-wrap">
                <text class="auto-paid-prefix">已垫 ¥</text>
                <input
                  v-model="form.paidAmounts[m.key]"
                  type="digit"
                  class="auto-paid-input"
                  placeholder="0.00"
                />
              </view>
            </view>
          </view>
          <text class="auto-paid-tip">算完后将自动抵消各自垫付，给出最少转账平账指引</text>
        </view>
        <view v-else-if="payerMode === 'single'" class="payer-chips">
          <view
            class="payer-chip"
            :class="{ active: !singlePayerKey }"
            @tap="setSinglePayer('')"
          >不指定</view>
          <view
            v-for="m in memberDefinitions"
            :key="m.key"
            class="payer-chip"
            :class="{ active: singlePayerKey === m.key }"
            @tap="setSinglePayer(m.key)"
          >{{ m.emoji ? `${m.emoji} ${m.name}` : m.name }}</view>
        </view>
        <view v-else class="per-fee-payers">
          <view v-for="fee in feeDefinitions" :key="fee.key" class="per-fee-payer-row">
            <text class="per-fee-payer-name">{{ fee.emoji || '💰' }} {{ fee.name }}</text>
            <view class="per-fee-payer-chips">
              <text
                class="mini-payer-chip"
                :class="{ active: !form.payers[fee.key] }"
                @tap="setFeePayer(fee.key, '')"
              >不指定</text>
              <text
                v-for="m in memberDefinitions"
                :key="m.key"
                class="mini-payer-chip"
                :class="{ active: form.payers[fee.key] === m.key }"
                @tap="setFeePayer(fee.key, m.key)"
              >{{ m.name }}</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 账单简注（选填，30字内） -->
      <view class="note-section">
        <view class="section-head">
          <text class="section-label">费用简注（选填）</text>
        </view>
        <view class="note-input-box">
          <input
            v-model="form.note"
            maxlength="30"
            class="note-input"
            placeholder="例如：含上月差价（30字内）"
            placeholder-class="fee-placeholder"
          />
        </view>
      </view>

      <view class="button-group">
        <button
          class="btn btn-primary"
          :loading="calculating"
          :disabled="calculating || saving || !calculator.id || (showResult && hasSaved)"
          @tap="calculateBill"
        >
          {{ showResult && hasSaved ? '修改金额后可重新试算' : '查看分摊结果' }}
        </button>
      </view>

      <text v-if="errorMessage" class="error">{{ errorMessage }}</text>

      <!-- 现代票据式分摊结果卡片 -->
      <view v-if="showResult" class="result">
        <view class="result-top">
          <view class="result-header">
            <view class="result-title-row">
              <AppIcon name="coins" color="#ff6b9d" :size="32" />
              <text class="result-title">费用分摊结果</text>
            </view>
            <text class="save-badge" :class="{ saved: hasSaved }">
              {{ hasSaved ? (editingBillId ? '✓ 已更新' : '✓ 已保存') : '试算预览 · 未保存' }}
            </text>
          </view>
          <view class="result-total-block">
            <text class="result-total-label">{{ form.year }}年{{ form.month }}月 总费用</text>
            <text class="result-total-val">¥{{ totalAmount.toFixed(2) }}</text>
          </view>
          <text v-if="resultBill?.note" class="result-note-line">备注：{{ resultBill.note }}</text>
        </view>

        <view class="share-cards">
          <view
            v-for="share in shares"
            :key="share.key"
            class="share-card-item"
            :class="{ expandable: hasShareDetails(share), expanded: isShareExpanded(share.key) }"
            @tap="toggleShareDetails(share)"
          >
            <view class="share-row">
              <view class="share-left">
                <view class="share-avatar">
                  <text v-if="share.emoji">{{ share.emoji }}</text>
                  <text v-else>{{ share.name ? [...share.name][0] : '友' }}</text>
                </view>
                <view class="share-info">
                  <view class="share-name-row">
                    <text class="share-name">{{ share.name }}</text>
                    <text v-if="hasShareDetails(share)" class="share-detail-toggle">
                      {{ isShareExpanded(share.key) ? '收起明细 ▲' : '看明细 ▾' }}
                    </text>
                  </view>
                  <text class="share-pct">占总费用 {{ sharePercent(share.amount) }}%</text>
                </view>
              </view>
              <text class="share-amount">¥{{ Number(share.amount || 0).toFixed(2) }}</text>
            </view>
            <view v-if="hasShareDetails(share) && isShareExpanded(share.key)" class="share-details-box">
              <view
                v-for="(d, dIdx) in share.details"
                :key="dIdx"
                class="share-detail-line"
              >
                <view class="share-detail-left">
                  <text class="share-detail-label">{{ d.label }}</text>
                  <text v-if="d.note" class="share-detail-note">{{ d.note }}</text>
                </view>
                <text class="share-detail-amt" :class="{ negative: Number(d.amount || 0) < 0 }">
                  {{ Number(d.amount || 0) < 0 ? `-¥${Math.abs(Number(d.amount)).toFixed(2)}` : `¥${Number(d.amount || 0).toFixed(2)}` }}
                </text>
              </view>
            </view>
          </view>
        </view>

        <!-- 按需转账指引与收款状态（仅在指定了垫付人时出现） -->
        <view v-if="resultTransfers.length" class="transfers-box">
          <view class="transfers-head">
            <view class="transfers-title-row">
              <text class="transfers-title">转账指引</text>
              <text v-if="hasSaved" class="transfers-progress" :class="{ settled: allTransfersPaid }">
                {{ allTransfersPaid ? '✓ 已全部结清' : `待收 ${unpaidTransferCount} 笔` }}
              </text>
            </view>
            <text
              v-if="hasSaved && !allTransfersPaid"
              class="mark-all-paid-btn"
              @tap="markAllTransfersPaid"
            >一键全员已收</text>
          </view>
          <view class="transfers-list">
            <view v-for="t in resultTransfers" :key="t.id" class="transfer-row" :class="{ paid: t.paid }">
              <view class="transfer-left">
                <text class="transfer-text">{{ t.fromName }} → {{ t.toName }}</text>
                <text class="transfer-amt">¥{{ Number(t.amount || 0).toFixed(2) }}</text>
              </view>
              <view
                v-if="hasSaved"
                class="transfer-status-pill"
                :class="{ paid: t.paid }"
                @tap="toggleTransferPaid(t)"
              >
                {{ t.paid ? '✓ 已收' : '标记已收' }}
              </view>
              <text v-else class="transfer-preview-hint">保存后可勾选已收</text>
            </view>
          </view>
        </view>

        <view class="result-actions">
          <button
            class="btn btn-primary"
            :loading="saving"
            :disabled="saving || hasSaved"
            @tap="saveBill()"
          >
            {{
              hasSaved
                ? (editingBillId ? '✓ 已更新原账单' : '✓ 已保存至账单列表')
                : (editingBillId ? '确认更新历史账单' : '确认保存账单')
            }}
          </button>
          <view
            class="sync-ledger-button"
            :class="{ synced: Boolean(syncedBookName), highlighted: hasSaved && !syncedBookName }"
            @tap="openSyncModal"
          >
            <AppIcon name="wallet" :color="syncedBookName ? '#168659' : (hasSaved ? '#ffffff' : '#d64580')" :size="28" />
            <text>{{
              syncedBookName
                ? `已同步到「${syncedBookName}」 · 再同步其他账本`
                : (hasSaved ? '同步实际支出到记账簿' : '直接同步到记账簿（可选同时保存）')
            }}</text>
            <text v-if="hasSaved && !syncedBookName" class="sync-next-badge">推荐</text>
          </view>
          <view class="share-btn-row">
            <view class="poster-button half" @tap="copyShareText">
              <AppIcon name="file-text" color="#4b6884" :size="26" />
              <text>复制对账文案</text>
            </view>
            <view class="poster-button half" @tap="generatePoster">
              <AppIcon name="image" color="#4b6884" :size="26" />
              <text>生成分享海报</text>
            </view>
          </view>
        </view>
      </view>
    </view>

    <!-- 归类费用明细复核弹窗 -->
    <LedgerAllocationSheet
      :visible="allocModalVisible"
      :allocations="ledgerAllocations"
      :fee-definitions="feeDefinitions"
      :initial-fee-key="allocModalInitialFeeKey"
      @close="allocModalVisible = false"
      @change-single="handleSingleAllocationChange"
      @change-batch="handleBatchAllocationChange"
    />

    <!-- 分账结果回写记账簿弹窗（复用组件） -->
    <SplitSyncLedgerSheet
      :visible="syncModalVisible"
      :bill="resultBill"
      :calculator-id="calculator.id"
      :calculator-name="calculator.name || ''"
      :source-entry-ids="includedSourceEntryIds"
      :source-entries="includedSourceEntries"
      :source-allocations="includedLedgerAllocations"
      :source-book-id="syncSourceBookId"
      :synced-book-ids="resultBill?.syncedBookIds || syncedBookIds"
      :allow-save-bill-option="!hasSaved"
      :ensure-bill-saved="ensureBillSavedForSync"
      @close="closeSyncModal"
      @synced="handleSyncedToLedger"
    />

    <SharePoster ref="sharePosterRef" :data="posterData" />
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import dayjs from "dayjs";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import SharePoster from "../components/SharePoster/SharePoster.vue";
import SplitSyncLedgerSheet from "../components/SplitSyncLedgerSheet/SplitSyncLedgerSheet.vue";
import LedgerAllocationSheet from "./components/LedgerAllocationSheet.vue";
import api from "@/api/costSharingApi.js";
import { useAppTheme } from "@/utils/theme.js";
import { useRealWeChatUser } from "@/utils/clientEnv.js";

const { themeClass, themeStyle, syncChrome } = useAppTheme();
const { canManageCompanions, refreshClientEnv } = useRealWeChatUser();
import { trackEvent } from "@/utils/analytics.js";
import { getFeeDefinitions, getFeeAmounts, getBillFees, getDayLabels, buildBillShareText, computeTransfersPreview } from "@/utils/formula.js";
import { createVoiceRecorder, VOICE_MAX_SECONDS } from "@/utils/voiceRecorder.js";
import {
  buildSplitPrefill,
  consumePendingSplitTransfer,
  EXCLUDED_FEE_KEY,
  groupFeeAllocations,
  inferCalculatorPaidAmounts,
  loadSplitSyncMemory,
  saveFeeMatchMemory,
  summarizeFeeAllocations,
  UNASSIGNED_FEE_KEY,
} from "@/utils/ledger.js";

const calculator = ref({});
const config = computed(() => calculator.value.config || { fees: [], members: [], rules: [], useStayDays: false });
const feeDefinitions = computed(() => getFeeDefinitions(config.value));
const memberDefinitions = computed(() => Array.isArray(config.value?.members) ? config.value.members : []);
const dayLabels = computed(() => getDayLabels(config.value));

const getDaysInMonth = (year, month) => {
  const y = Number(year);
  const m = Number(month);
  if (!Number.isInteger(y) || !Number.isInteger(m) || m < 1 || m > 12) return 30;
  return new Date(y, m, 0).getDate();
};

const currentYear = dayjs().year();
const initialMonth = dayjs().month() + 1;
const yearOptions = Array.from({ length: Math.min(10, currentYear - 2020 + 1) }, (_, i) => `${currentYear - i}年`);
const monthOptions = Array.from({ length: 12 }, (_, i) => `${i + 1}月`);
const yearIndex = ref(0);
const monthIndex = ref(initialMonth - 1);
const ruleIndex = ref(0);

const UNASSIGNED_KEY = typeof UNASSIGNED_FEE_KEY === "string" ? UNASSIGNED_FEE_KEY : "__UNASSIGNED__";
const EXCLUDED_KEY = typeof EXCLUDED_FEE_KEY === "string" ? EXCLUDED_FEE_KEY : "__EXCLUDED__";

const form = ref({
  year: currentYear,
  month: initialMonth,
  totalDays: getDaysInMonth(currentYear, initialMonth),
  ownerDays: 0,
  memberDays: {},
  fees: {},
  note: "",
  payers: {},
  paidAmounts: {},
});
const payerMode = ref("single");
const autoPaidSummary = ref([]);
const sourceBookMembers = ref([]);
const currentMeInfo = ref(null);
const singlePayerKey = computed(() => form.value.payers?.["*"] || "");

const autoPaidCountFor = (memberKey) => {
  const hit = autoPaidSummary.value.find((item) => item.memberKey === memberKey);
  return hit ? hit.count : 0;
};

const switchFromAutoToManualPayer = () => {
  form.value.paidAmounts = {};
  form.value.payers = {};
  payerMode.value = "single";
};

const restoreAutoLedgerPayers = () => {
  if (!autoPaidSummary.value.length) return;
  const nextPaid = {};
  autoPaidSummary.value.forEach((item) => {
    if (item.amount > 0) nextPaid[item.memberKey] = item.amount.toFixed(2);
  });
  form.value.payers = {};
  form.value.paidAmounts = nextPaid;
  payerMode.value = "ledgerAuto";
};

const setSinglePayer = (memberKey) => {
  form.value.paidAmounts = {};
  form.value.payers = memberKey ? { "*": memberKey } : {};
};
const setFeePayer = (feeKey, memberKey) => {
  form.value.paidAmounts = {};
  const next = { ...(form.value.payers || {}) };
  delete next["*"];
  if (memberKey) next[feeKey] = memberKey;
  else delete next[feeKey];
  form.value.payers = next;
};
const togglePayerMode = () => {
  form.value.paidAmounts = {};
  if (payerMode.value === "single") {
    const cur = singlePayerKey.value;
    const next = {};
    if (cur) {
      feeDefinitions.value.forEach((f) => { next[f.key] = cur; });
    }
    form.value.payers = next;
    payerMode.value = "perFee";
  } else {
    const values = Object.values(form.value.payers || {}).filter(Boolean);
    const first = values.length ? values[0] : "";
    form.value.payers = first ? { "*": first } : {};
    payerMode.value = "single";
  }
};
const cleanPayersPayload = () => {
  if (payerMode.value === "ledgerAuto") return null;
  const cleaned = {};
  Object.entries(form.value.payers || {}).forEach(([k, v]) => {
    if (k && v) cleaned[k] = v;
  });
  return Object.keys(cleaned).length ? cleaned : null;
};
const cleanPaidAmountsPayload = () => {
  if (payerMode.value !== "ledgerAuto") return null;
  const cleaned = {};
  Object.entries(form.value.paidAmounts || {}).forEach(([k, v]) => {
    const num = Number(v);
    if (k && Number.isFinite(num) && num > 0) {
      cleaned[k] = Number(num.toFixed(2));
    }
  });
  return Object.keys(cleaned).length ? cleaned : null;
};

const selectedMonthDays = computed(() => getDaysInMonth(form.value.year, form.value.month));
const syncTotalDaysForPeriod = () => {
  const days = getDaysInMonth(form.value.year, form.value.month);
  const prevTotal = Number(form.value.totalDays);
  form.value.totalDays = days;
  const ownerDays = Number(form.value.ownerDays);
  if (Number.isFinite(ownerDays) && ownerDays > days) {
    form.value.ownerDays = days;
  }
  if (config.value?.useMemberDays && memberDefinitions.value.length) {
    const next = { ...(form.value.memberDays || {}) };
    memberDefinitions.value.forEach((m) => {
      const cur = Number(next[m.key]);
      if (next[m.key] == null || next[m.key] === "" || !Number.isFinite(cur) || cur === prevTotal || cur > days) {
        next[m.key] = days;
      }
    });
    form.value.memberDays = next;
  }
};

const resetMemberDaysToFullMonth = () => {
  const days = selectedMonthDays.value;
  const next = {};
  memberDefinitions.value.forEach((m) => { next[m.key] = days; });
  form.value.memberDays = next;
};

watch(
  () => memberDefinitions.value.map((m) => m.key).join("|"),
  () => {
    if (!config.value?.useMemberDays || !memberDefinitions.value.length) return;
    const days = selectedMonthDays.value;
    const next = { ...(form.value.memberDays || {}) };
    memberDefinitions.value.forEach((m) => {
      if (next[m.key] == null || next[m.key] === "") next[m.key] = days;
    });
    form.value.memberDays = next;
  },
  { immediate: true },
);

const resultBill = ref(null);
const shares = computed(() => resultBill.value?.shares || []);
const resultTransfers = computed(() => (Array.isArray(resultBill.value?.transfers) ? resultBill.value.transfers : []));
const unpaidTransferCount = computed(() => resultTransfers.value.filter((t) => !t.paid).length);
const allTransfersPaid = computed(() => resultTransfers.value.length > 0 && unpaidTransferCount.value === 0);
const calculating = ref(false);
const saving = ref(false);
const hasSaved = ref(false);
const previewRequest = ref(null);
const showResult = ref(false);
const errorMessage = ref("");
const sharePosterRef = ref(null);
const ledgerBanner = ref("");
const ledgerMappingHint = ref("");
const ledgerAllocations = ref([]);
const allocModalVisible = ref(false);
const allocModalInitialFeeKey = ref("ALL");
const prefilledFeeKeys = ref({});
const syncSourceEntryIds = ref([]);
const syncSourceEntries = ref([]);
const syncSourceBookId = ref(null);
const syncedBookName = ref("");
const syncedBookIds = ref([]);
const syncModalVisible = ref(false);
const expandedShareKeys = ref({});
const editingBillId = ref(null);
const editBillLoaded = ref(false);

// 语音/文字快填金额状态
const voiceRecording = ref(false);
const voiceSeconds = ref(0);
const voiceRemaining = ref(60);
const voiceParsing = ref(false);
const voiceTextOpen = ref(false);
const voiceTextDraft = ref("");
const voiceFillBanner = ref("");
let voiceRecorder = null;

const applyBillFillResult = async (res) => {
  if (!res) return;
  if (res.year) {
    const yIdx = currentYear - Number(res.year);
    if (yIdx >= 0 && yIdx < yearOptions.length) {
      yearIndex.value = yIdx;
      form.value.year = Number(res.year);
    }
  }
  if (res.month && res.month >= 1 && res.month <= 12) {
    monthIndex.value = Number(res.month) - 1;
    form.value.month = Number(res.month);
  }
  let filledFeeCount = 0;
  if (res.fees && typeof res.fees === "object") {
    const nextFees = { ...(form.value.fees || {}) };
    Object.entries(res.fees).forEach(([k, v]) => {
      if (v != null && Number.isFinite(Number(v))) {
        nextFees[k] = String(Number(v));
        filledFeeCount += 1;
      }
    });
    form.value.fees = nextFees;
  }
  if (config.value.useStayDays && res.days != null) {
    form.value.ownerDays = Number(res.days);
  }
  if (config.value.useMemberDays && res.memberDays && typeof res.memberDays === "object") {
    const nextDays = { ...(form.value.memberDays || {}) };
    Object.entries(res.memberDays).forEach(([k, v]) => {
      if (v != null && Number.isFinite(Number(v))) nextDays[k] = Number(v);
    });
    form.value.memberDays = nextDays;
  }
  if (res.ruleName && ruleNames.value.length) {
    const rIdx = ruleNames.value.indexOf(res.ruleName);
    if (rIdx >= 0) ruleIndex.value = rIdx;
  }
  if (res.payers && typeof res.payers === "object" && Object.keys(res.payers).length) {
    form.value.payers = { ...res.payers };
    payerMode.value = res.payers["*"] ? "single" : "perFee";
  }
  if (res.note) {
    form.value.note = String(res.note).trim().slice(0, 30);
  }
  voiceFillBanner.value = res.summary || (res.transcript ? `识别到：「${res.transcript}」` : "");
  if (filledFeeCount > 0) {
    await calculateBill();
  } else {
    uni.showToast({ title: voiceFillBanner.value || "未识别到具体金额", icon: "none" });
  }
};

const getBillVoiceRecorder = () => {
  if (voiceRecorder || typeof createVoiceRecorder !== "function") return voiceRecorder;
  voiceRecorder = createVoiceRecorder({
    onStart: () => {
      voiceRecording.value = true;
      voiceSeconds.value = 0;
      voiceRemaining.value = typeof VOICE_MAX_SECONDS === "number" ? VOICE_MAX_SECONDS : 60;
    },
    onTick: (sec, rem) => {
      voiceSeconds.value = sec;
      voiceRemaining.value = rem;
    },
    onStop: async (tempFilePath) => {
      voiceRecording.value = false;
      if (!calculator.value?.id || !api.ai?.voiceParseBill) return;
      voiceParsing.value = true;
      try {
        const res = await api.ai.voiceParseBill(tempFilePath, calculator.value.id, {
          referenceYear: form.value.year,
          referenceMonth: form.value.month,
        });
        await applyBillFillResult(res);
      } catch (_) {
      } finally {
        voiceParsing.value = false;
      }
    },
    onError: (err) => {
      voiceRecording.value = false;
      if (err?.message) uni.showToast({ title: err.message, icon: "none" });
    },
  });
  return voiceRecorder;
};

const startVoiceFill = async () => {
  if (voiceParsing.value || !calculator.value?.id) return;
  const rec = getBillVoiceRecorder();
  if (!rec) {
    voiceTextOpen.value = true;
    uni.showToast({ title: "当前环境请使用文字快填", icon: "none" });
    return;
  }
  try {
    await rec.start();
  } catch (err) {
    voiceRecording.value = false;
    if (err?.message) uni.showToast({ title: err.message, icon: "none" });
  }
};
const stopVoiceFill = () => { voiceRecorder?.stop(); };
const cancelVoiceFill = () => {
  voiceRecorder?.cancel();
  voiceRecording.value = false;
};

const submitTextFill = async () => {
  const text = (voiceTextDraft.value || "").trim();
  if (!text || voiceParsing.value || !calculator.value?.id || !api.ai?.parseBill) return;
  voiceParsing.value = true;
  try {
    const res = await api.ai.parseBill({
      calculatorId: calculator.value.id,
      text,
      referenceYear: form.value.year,
      referenceMonth: form.value.month,
    });
    voiceTextDraft.value = "";
    voiceTextOpen.value = false;
    await applyBillFillResult(res);
  } catch (_) {
  } finally {
    voiceParsing.value = false;
  }
};

const hasShareDetails = (share) => Array.isArray(share?.details) && share.details.length > 0;
const isShareExpanded = (key) => Boolean(expandedShareKeys.value[key]);
const toggleShareDetails = (share) => {
  if (!hasShareDetails(share)) return;
  expandedShareKeys.value = {
    ...expandedShareKeys.value,
    [share.key]: !expandedShareKeys.value[share.key],
  };
};

const isPrefilledFee = (feeKey) => Boolean(prefilledFeeKeys.value[feeKey] && Number(form.value.fees?.[feeKey] || 0) > 0);
const refreshPrefilledMarkers = (feeMap) => {
  const next = {};
  Object.entries(feeMap || {}).forEach(([k, v]) => {
    if (Number(v || 0) > 0) next[k] = true;
  });
  prefilledFeeKeys.value = next;
};
const allocationSummary = computed(() => {
  if (typeof groupFeeAllocations === "function") {
    return groupFeeAllocations(ledgerAllocations.value, feeDefinitions.value);
  }
  const active = [];
  let total = 0;
  ledgerAllocations.value.forEach((a) => { total += Number(a?.amount || 0); });
  return {
    feeGroups: [],
    activeFeeGroups: active,
    unassignedGroup: { feeKey: UNASSIGNED_KEY, count: 0, amount: 0 },
    excludedGroup: { feeKey: EXCLUDED_KEY, count: 0, amount: 0 },
    includedCount: ledgerAllocations.value.length,
    includedAmount: total,
    totalCount: ledgerAllocations.value.length,
    totalAmount: total,
  };
});

const includedLedgerAllocations = computed(() =>
  ledgerAllocations.value.filter(
    (item) => item && item.feeKey && item.feeKey !== UNASSIGNED_KEY && item.feeKey !== EXCLUDED_KEY
  )
);

const includedSourceEntryIds = computed(() => {
  if (!ledgerAllocations.value.length) return syncSourceEntryIds.value;
  return includedLedgerAllocations.value.map((a) => a.entryId).filter((id) => id != null);
});

const includedSourceEntries = computed(() => {
  if (!ledgerAllocations.value.length) return syncSourceEntries.value;
  const idSet = new Set(includedSourceEntryIds.value.map((id) => String(id)));
  return syncSourceEntries.value.filter((e) => e?.id != null && idSet.has(String(e.id)));
});

const updateLedgerBannerAndHint = () => {
  if (!ledgerAllocations.value.length) return;
  const sum = allocationSummary.value;
  if (sum.totalCount > 0) {
    ledgerBanner.value = `已归入 ${sum.includedCount}/${sum.totalCount} 笔 · ¥${sum.includedAmount.toFixed(2)}`;
  }
  if (feeDefinitions.value.length) {
    if (sum.unassignedGroup.count > 0) {
      ledgerMappingHint.value = `有 ${sum.unassignedGroup.count} 笔未能自动识别，点击上方「待确认」或任意费用卡片可复核明细`;
    } else {
      ledgerMappingHint.value = "已智能汇总填入各费用框，点击任意归类卡片可查看或批量调整对应明细";
    }
  }
};

const refreshAutoPaidFromLedger = (activateIfMatched = false) => {
  if (typeof inferCalculatorPaidAmounts !== "function" || !ledgerAllocations.value.length || memberDefinitions.value.length < 2) {
    return false;
  }
  const savedMem = typeof loadSplitSyncMemory === "function" && syncSourceBookId.value != null
    ? loadSplitSyncMemory(calculator.value?.id, syncSourceBookId.value)?.memberMapping
    : null;
  const inferred = inferCalculatorPaidAmounts({
    allocations: ledgerAllocations.value,
    calculatorMembers: memberDefinitions.value,
    bookMembers: sourceBookMembers.value,
    savedMemberMapping: savedMem,
    currentAccountId: currentMeInfo.value?.id ?? null,
    currentUserName: currentMeInfo.value?.displayName || "",
  });
  if (inferred.matchedEntryCount > 0 && inferred.unmatchedEntryCount === 0) {
    autoPaidSummary.value = inferred.summaryItems;
    if (activateIfMatched || payerMode.value === "ledgerAuto") {
      const nextPaid = {};
      Object.entries(inferred.paidAmounts).forEach(([k, v]) => {
        nextPaid[k] = Number(v).toFixed(2);
      });
      form.value.payers = {};
      form.value.paidAmounts = nextPaid;
      payerMode.value = "ledgerAuto";
    }
    return true;
  }
  autoPaidSummary.value = [];
  if (payerMode.value === "ledgerAuto") {
    form.value.paidAmounts = {};
    payerMode.value = "single";
  }
  return false;
};

const openAllocationModal = (feeKey = "ALL") => {
  allocModalInitialFeeKey.value = feeKey || "ALL";
  allocModalVisible.value = true;
};

const applyAllocationUpdates = (updater) => {
  const nextAllocations = updater(ledgerAllocations.value);
  ledgerAllocations.value = nextAllocations;
  if (typeof summarizeFeeAllocations === "function") {
    const nextFees = summarizeFeeAllocations(nextAllocations, feeDefinitions.value);
    form.value.fees = { ...form.value.fees, ...nextFees };
    refreshPrefilledMarkers(nextFees);
  }
  updateLedgerBannerAndHint();
  refreshAutoPaidFromLedger(false);
};

const resolveFeeTargetMeta = (feeKey) => {
  if (feeKey === EXCLUDED_KEY) {
    return { key: EXCLUDED_KEY, name: "本次不分", matched: false };
  }
  if (feeKey === UNASSIGNED_KEY) {
    return { key: UNASSIGNED_KEY, name: "待确认归类", matched: false };
  }
  const hit = feeDefinitions.value.find((f) => f.key === feeKey);
  return hit ? { key: hit.key, name: hit.name, matched: true } : null;
};

const handleSingleAllocationChange = ({ index, feeKey }) => {
  const meta = resolveFeeTargetMeta(feeKey);
  if (!meta || !ledgerAllocations.value[index]) return;
  const targetItem = ledgerAllocations.value[index];
  if (meta.matched && typeof saveFeeMatchMemory === "function" && targetItem?.title) {
    saveFeeMatchMemory(calculator.value?.id, targetItem.title, meta.key);
  }
  applyAllocationUpdates((list) =>
    list.map((item, i) => (i === index ? { ...item, feeKey: meta.key, feeName: meta.name, matched: meta.matched } : item))
  );
};

const handleBatchAllocationChange = ({ indices, feeKey }) => {
  const meta = resolveFeeTargetMeta(feeKey);
  if (!meta || !Array.isArray(indices) || !indices.length) return;
  const idxSet = new Set(indices);
  if (meta.matched && typeof saveFeeMatchMemory === "function") {
    const titles = indices.map((idx) => ledgerAllocations.value[idx]?.title).filter(Boolean);
    saveFeeMatchMemory(calculator.value?.id, titles, meta.key);
  }
  applyAllocationUpdates((list) =>
    list.map((item, i) => (idxSet.has(i) ? { ...item, feeKey: meta.key, feeName: meta.name, matched: meta.matched } : item))
  );
};

const ruleNames = computed(() => config.value.rules.map((rule) => rule.name));
const totalAmount = computed(() => Number(resultBill.value?.totalAmount || 0));
const enteredFeeTotal = computed(() =>
  feeDefinitions.value.reduce((sum, fee) => {
    const val = Number(form.value.fees?.[fee.key]);
    return sum + (Number.isFinite(val) && val > 0 ? val : 0);
  }, 0),
);
const sharePercent = (amount) => {
  if (!totalAmount.value) return "0.0";
  return ((Number(amount || 0) / totalAmount.value) * 100).toFixed(1);
};

watch(
  [() => form.value.year, () => form.value.month],
  () => {
    syncTotalDaysForPeriod();
  },
  { flush: "sync" },
);

let inputVersion = 0;
watch([form, ruleIndex], () => {
  inputVersion += 1;
  showResult.value = false;
  hasSaved.value = false;
  syncedBookName.value = "";
  syncedBookIds.value = [];
  previewRequest.value = null;
}, { deep: true, flush: "sync" });

const onYearChange = (event) => {
  yearIndex.value = Number(event.detail.value);
  form.value.year = currentYear - yearIndex.value;
};
const onMonthChange = (event) => {
  monthIndex.value = Number(event.detail.value);
  form.value.month = monthIndex.value + 1;
};
const onRuleChange = (event) => {
  ruleIndex.value = Number(event.detail.value);
};

const viewCompanions = () => {
  refreshClientEnv();
  if (!canManageCompanions.value || !calculator.value?.id) return;
  uni.navigateTo({ url: `/subpackages/manage/companions/index?id=${calculator.value.id}` });
};

const viewBillList = () => {
  uni.navigateTo({
    url: `/subpackages/manage/billList/index?calculatorId=${calculator.value.id}&name=${encodeURIComponent(calculator.value.name || "")}`,
  });
};

const cancelEditBill = () => {
  editingBillId.value = null;
  form.value.note = "";
  form.value.payers = {};
  form.value.paidAmounts = {};
  payerMode.value = "single";
  uni.showToast({ title: "已切换为新增账单", icon: "none" });
};

const lastBillFeeMap = ref({});
const lastBillPeriodLabel = ref("上次");
const lastBillRefLoaded = ref(false);

const hasFeeValue = (feeKey) => {
  const raw = form.value.fees?.[feeKey];
  return raw !== undefined && raw !== null && String(raw).trim() !== "";
};
const lastFeeAmount = (feeKey) => {
  const val = lastBillFeeMap.value?.[feeKey];
  return Number.isFinite(val) && val > 0 ? val : null;
};
const loadLastBillReference = async () => {
  if (!calculator.value?.id || lastBillRefLoaded.value || typeof api.bill?.getPage !== "function") return;
  try {
    const page = await api.bill.getPage({ calculatorId: calculator.value.id, page: 0, size: 1 });
    lastBillRefLoaded.value = true;
    const latest = page?.content?.[0];
    if (!latest) {
      lastBillFeeMap.value = {};
      return;
    }
    const nextMap = {};
    getBillFees(latest).forEach((f) => {
      const amt = Number(f?.amount);
      if (f?.key && Number.isFinite(amt) && amt > 0) {
        nextMap[f.key] = amt;
      }
    });
    lastBillFeeMap.value = nextMap;
    lastBillPeriodLabel.value = latest.month ? `${latest.month}月` : "上次";
  } catch (_) {}
};
const applySingleLastFee = (feeKey) => {
  const amt = lastFeeAmount(feeKey);
  if (amt == null) return;
  form.value.fees = { ...(form.value.fees || {}), [feeKey]: String(amt) };
};

const toggleTransferPaid = async (transfer) => {
  if (!hasSaved.value || !resultBill.value?.id || !transfer?.id || typeof api.bill?.updateTransferStatus !== "function") return;
  try {
    const updated = await api.bill.updateTransferStatus(resultBill.value.id, {
      transferId: transfer.id,
      paid: !transfer.paid,
    });
    resultBill.value = updated;
  } catch (_) {}
};

const markAllTransfersPaid = async () => {
  if (!hasSaved.value || !resultBill.value?.id || typeof api.bill?.updateTransferStatus !== "function") return;
  try {
    const updated = await api.bill.updateTransferStatus(resultBill.value.id, { markAllPaid: true });
    resultBill.value = updated;
    uni.showToast({ title: "已全部标记结清", icon: "success" });
  } catch (_) {}
};

const confirmUnassignedBeforeCalculate = async () => {
  const pending = allocationSummary.value?.unassignedGroup;
  if (!pending || pending.count <= 0 || typeof uni.showModal !== "function") {
    return "proceed";
  }
  return await new Promise((resolve) => {
    uni.showModal({
      title: "还有待确认归类的账单",
      content: `有 ${pending.count} 笔账单（共 ¥${pending.amount.toFixed(2)}）尚未指定费用类型，暂未计入本次分账。要先指定归属，还是本次跳过这几笔？`,
      confirmText: "去选归属",
      cancelText: "本次跳过",
      confirmColor: "#ff6b9d",
      success: (res) => resolve(res?.confirm ? "review" : "proceed"),
      fail: () => resolve("proceed"),
    });
  });
};

const hasPendingUnassigned = () =>
  Boolean(
    allocationSummary.value?.unassignedGroup?.count > 0
      && typeof uni.showModal === "function"
  );

const calculateBill = async () => {
  if (calculating.value || saving.value || !calculator.value.id) return;
  if (showResult.value && hasSaved.value) return;
  if (hasPendingUnassigned()) {
    const unassignedDecision = await confirmUnassignedBeforeCalculate();
    if (unassignedDecision === "review" || calculating.value || saving.value) {
      if (unassignedDecision === "review") openAllocationModal(UNASSIGNED_KEY);
      return;
    }
  }
  calculating.value = true;
  errorMessage.value = "";
  showResult.value = false;
  const ruleName = config.value.rules[ruleIndex.value]?.name;
  const version = inputVersion;
  try {
    const payersPayload = cleanPayersPayload();
    const paidAmountsPayload = cleanPaidAmountsPayload();
    if (payerMode.value === "ledgerAuto") {
      const paidCents = Object.values(paidAmountsPayload || {}).reduce((n, v) => n + Math.round(v * 100), 0);
      if (paidCents !== Math.round(enteredFeeTotal.value * 100)) {
        throw new Error(`垫付合计 ¥${(paidCents / 100).toFixed(2)}，与费用合计 ¥${enteredFeeTotal.value.toFixed(2)} 不一致，请核对后再算。`);
      }
    }
    const memberDaysPayload = config.value.useMemberDays
      ? Object.fromEntries(memberDefinitions.value.map((m) => [
          m.key,
          Number.isFinite(Number(form.value.memberDays?.[m.key])) ? Number(form.value.memberDays[m.key]) : selectedMonthDays.value,
        ]))
      : null;
    const request = {
      calculatorId: calculator.value.id,
      year: form.value.year,
      month: form.value.month,
      fees: getFeeAmounts(config.value, form.value.fees),
      totalDays: (config.value.useStayDays || config.value.useMemberDays) ? form.value.totalDays : null,
      days: config.value.useStayDays ? form.value.ownerDays : null,
      memberDays: memberDaysPayload,
      ruleName,
      note: (form.value.note || "").trim() || null,
      payers: payersPayload,
      paidAmounts: paidAmountsPayload,
    };
    const results = await api.bill.preview({ ...request, config: config.value });
    if (version === inputVersion) {
      previewRequest.value = request;
      const feeRows = feeDefinitions.value.map((fee) => ({ ...fee, amount: request.fees[fee.key] }));
      const previewTransfers = typeof computeTransfersPreview === "function"
        ? computeTransfersPreview(results, feeRows, payersPayload, paidAmountsPayload)
        : [];
      resultBill.value = {
        ...request,
        id: editingBillId.value ? Number(editingBillId.value) : null,
        fees: feeRows,
        shares: results,
        transfers: previewTransfers,
        totalAmount: Number(results.reduce((sum, share) => sum + share.amount, 0).toFixed(2)),
      };
      expandedShareKeys.value = {};
      hasSaved.value = false;
      showResult.value = true;
    }
  } catch (error) {
    if (version === inputVersion) errorMessage.value = error.message || "计算失败，请重试";
  } finally {
    calculating.value = false;
  }
};

const confirmSameMonthDuplicate = async (year, month) => {
  if (editingBillId.value || typeof api.bill?.getPage !== "function" || typeof uni.showModal !== "function") {
    return true;
  }
  try {
    const page = await api.bill.getPage({
      calculatorId: calculator.value.id,
      year,
      month,
      page: 0,
      size: 1,
    });
    const existingCount = Number(page?.totalElements || page?.content?.length || 0);
    if (!existingCount) return true;
    const latest = page?.content?.[0];
    const latestAmt = latest ? `（最近一笔 ¥${Number(latest.totalAmount || 0).toFixed(2)}）` : "";
    return await new Promise((resolve) => {
      uni.showModal({
        title: "本月已有分账账单",
        content: `${year}年${month}月已保存 ${existingCount} 笔账单${latestAmt}，确定再新增一笔吗？`,
        confirmText: "继续保存",
        cancelText: "取消",
        confirmColor: "#ff6b9d",
        success: (res) => resolve(Boolean(res?.confirm)),
        fail: () => resolve(true),
      });
    });
  } catch (_) {
    return true;
  }
};

const saveBill = async (options = {}) => {
  if (saving.value || hasSaved.value || !showResult.value || !previewRequest.value) {
    return hasSaved.value ? resultBill.value : null;
  }
  saving.value = true;
  errorMessage.value = "";
  const version = inputVersion;
  try {
    if (!options.skipDuplicateCheck) {
      const proceed = await confirmSameMonthDuplicate(previewRequest.value.year, previewRequest.value.month);
      if (!proceed || version !== inputVersion) return null;
    }
    const bill = editingBillId.value && typeof api.bill?.update === "function"
      ? await api.bill.update(editingBillId.value, previewRequest.value)
      : await api.bill.save(previewRequest.value);

    if (includedSourceEntryIds.value.length && api.ledger?.linkBill) {
      const entryIds = [...includedSourceEntryIds.value];
      await api.ledger.linkBill({
        entryIds,
        billId: bill.id,
        calculatorId: calculator.value.id,
        calculatorName: calculator.value.name || "",
      }).catch((err) => console.error("关联记账簿失败", err));
    }
    if (version === inputVersion) {
      resultBill.value = bill;
      hasSaved.value = true;
      if (typeof trackEvent === "function") {
        trackEvent("calculator_saved", {
          page: "calculator",
          props: {
            fromLedger: Boolean(fromLedger.value),
            feeCount: feeDefinitions.value.length,
            memberCount: (config.value?.members || []).length,
          },
        });
      }
      syncedBookName.value = "";
      syncedBookIds.value = Array.isArray(bill.syncedBookIds) ? [...bill.syncedBookIds] : [];
      if (editingBillId.value) {
        uni.showToast({ title: "账单已更新", icon: "success" });
      }
      // 若本次是从记账簿带着原垫付流水跳转而来，保存后直接弹出「同步实际支出到记账簿」确认卡
      if (!options.skipAutoSyncPopup && includedSourceEntryIds.value.length && api.ledger?.books && api.ledger?.applySplitResult) {
        openSyncModal();
      } else if (!editingBillId.value && !options.skipAutoSyncPopup) {
        uni.showToast({ title: "已保存，可点下方同步到记账簿", icon: "none", duration: 2400 });
      }
    } else {
      uni.showToast({ title: "上一笔账单已保存，可在列表查看", icon: "none" });
    }
    return bill;
  } catch (error) {
    errorMessage.value = error.message || "保存失败，请重试";
    return null;
  } finally {
    saving.value = false;
  }
};

const ensureBillSavedForSync = async () => {
  if (hasSaved.value && resultBill.value?.id) return resultBill.value;
  return await saveBill({ skipAutoSyncPopup: true });
};

const openSyncModal = () => {
  if (!showResult.value || !resultBill.value) return;
  syncModalVisible.value = true;
};

const closeSyncModal = () => {
  syncModalVisible.value = false;
};

const handleSyncedToLedger = (payload) => {
  if (typeof trackEvent === "function") {
    trackEvent("split_sync_saved", {
      page: "calculator",
      bookId: payload?.bookId ?? null,
      props: { replaceSource: Boolean(payload?.replacedSource) },
    });
  }
  if (payload?.savedBill?.id) {
    resultBill.value = payload.savedBill;
    hasSaved.value = true;
  }
  if (payload?.bookId != null) {
    syncedBookIds.value = [...new Set([...syncedBookIds.value, payload.bookId])];
    if (resultBill.value) {
      resultBill.value = {
        ...resultBill.value,
        syncedBookIds: [...new Set([...(resultBill.value.syncedBookIds || []), payload.bookId])],
      };
    }
  }
  syncedBookName.value = payload?.bookName || "记账本";
};

const copyShareText = () => {
  if (!resultBill.value) return;
  const text = buildBillShareText(resultBill.value, { calculatorName: calculator.value?.name });
  if (!text) return;
  uni.setClipboardData({
    data: text,
    success: () => {
      uni.showToast({ title: "对账文案已复制，可直接发群", icon: "success" });
    },
  });
};

const posterData = computed(() => ({
  year: resultBill.value?.year,
  month: resultBill.value?.month,
  calculatorName: calculator.value?.name || "费用分摊结果",
  ruleName: resultBill.value?.ruleName || "",
  totalDays: resultBill.value?.totalDays,
  ownerDays: resultBill.value?.ownerDays,
  note: resultBill.value?.note || "",
  fees: getBillFees(resultBill.value),
  shares: shares.value.map((share) => ({
    ...share,
    amount: Number(share.amount || 0).toFixed(2),
  })),
  transfers: resultTransfers.value,
  totalAmount: totalAmount.value.toFixed(2),
}));

const generatePoster = () => {
  sharePosterRef.value.show();
};

const requestedId = ref("");
const fromLedger = ref(false);
const ledgerPrefillApplied = ref(false);
const refreshing = ref(false);

const goSplitHome = () => {
  uni.switchTab({ url: "/pages/home/home" });
};

const loadBillForEdit = async () => {
  if (!editingBillId.value || editBillLoaded.value || typeof api.bill?.getById !== "function") return;
  try {
    const bill = await api.bill.getById(editingBillId.value);
    if (!bill) return;
    editBillLoaded.value = true;
    const yIdx = currentYear - Number(bill.year);
    if (yIdx >= 0 && yIdx < yearOptions.length) {
      yearIndex.value = yIdx;
      form.value.year = Number(bill.year);
    }
    if (bill.month >= 1 && bill.month <= 12) {
      monthIndex.value = Number(bill.month) - 1;
      form.value.month = Number(bill.month);
    }
    if (config.value.useStayDays) {
      if (bill.totalDays) form.value.totalDays = Number(bill.totalDays);
      if (bill.ownerDays != null) form.value.ownerDays = Number(bill.ownerDays);
    }
    if (config.value.useMemberDays && bill.memberDays && typeof bill.memberDays === "object") {
      form.value.memberDays = { ...bill.memberDays };
    }
    const nextFees = {};
    feeDefinitions.value.forEach((f) => { nextFees[f.key] = ""; });
    getBillFees(bill).forEach((f) => {
      if (f?.key && f.amount != null) {
        nextFees[f.key] = Number(f.amount) > 0 ? String(f.amount) : "";
      }
    });
    form.value.fees = nextFees;
    form.value.note = bill.note || "";
    if (bill.paidAmounts && typeof bill.paidAmounts === "object" && Object.keys(bill.paidAmounts).length) {
      const nextPaid = {};
      Object.entries(bill.paidAmounts).forEach(([k, v]) => {
        if (Number(v) > 0) nextPaid[k] = Number(v).toFixed(2);
      });
      form.value.paidAmounts = nextPaid;
      form.value.payers = {};
      payerMode.value = "ledgerAuto";
    } else if (bill.payers && typeof bill.payers === "object" && Object.keys(bill.payers).length) {
      form.value.paidAmounts = {};
      form.value.payers = { ...bill.payers };
      payerMode.value = bill.payers["*"] ? "single" : "perFee";
    } else {
      form.value.paidAmounts = {};
      form.value.payers = {};
      payerMode.value = "single";
    }
    if (bill.ruleName && ruleNames.value.length) {
      const rIdx = ruleNames.value.indexOf(bill.ruleName);
      if (rIdx >= 0) ruleIndex.value = rIdx;
    }
    syncedBookIds.value = Array.isArray(bill.syncedBookIds) ? [...bill.syncedBookIds] : [];
  } catch (error) {
    console.error("加载待编辑账单失败", error);
  }
};

const applyLedgerTransfer = () => {
  if (!fromLedger.value || ledgerPrefillApplied.value || typeof consumePendingSplitTransfer !== "function") return;
  const payload = consumePendingSplitTransfer(requestedId.value);
  if (!payload) return;
  ledgerPrefillApplied.value = true;

  // 基于当前最新加载的计算器配置重新执行一次精准映射，确保费用项 key 与输入框 100% 对齐
  const resolved = (Array.isArray(payload.entries) && payload.entries.length && typeof buildSplitPrefill === "function")
    ? buildSplitPrefill(payload.entries, calculator.value)
    : payload;

  const targetYear = resolved.year || payload.year;
  if (targetYear) {
    const yIdx = currentYear - Number(targetYear);
    if (yIdx >= 0 && yIdx < yearOptions.length) {
      yearIndex.value = yIdx;
      form.value.year = Number(targetYear);
    }
  }
  const targetMonth = resolved.month || payload.month;
  if (targetMonth && targetMonth >= 1 && targetMonth <= 12) {
    monthIndex.value = Number(targetMonth) - 1;
    form.value.month = Number(targetMonth);
  }

  const nextFees = {};
  feeDefinitions.value.forEach((f) => {
    nextFees[f.key] = "";
  });
  const sourceFees = resolved.fees || payload.fees;
  if (sourceFees && typeof sourceFees === "object") {
    Object.entries(sourceFees).forEach(([k, v]) => {
      nextFees[k] = v == null ? "" : String(v);
    });
  }
  form.value.fees = nextFees;
  refreshPrefilledMarkers(nextFees);

  ledgerAllocations.value = Array.isArray(resolved.allocations) ? resolved.allocations : [];
  syncSourceEntryIds.value = Array.isArray(resolved.entryIds) && resolved.entryIds.length
    ? [...resolved.entryIds]
    : (Array.isArray(payload.entryIds) ? [...payload.entryIds] : []);
  syncSourceEntries.value = Array.isArray(resolved.entries) && resolved.entries.length
    ? resolved.entries
    : (Array.isArray(payload.entries) ? payload.entries : []);
  syncSourceBookId.value = resolved.sourceBookId ?? payload.sourceBookId ?? syncSourceEntries.value[0]?.bookId ?? null;
  ledgerBanner.value = resolved.summary || payload.summary || "已从记账簿自动带入金额";
  updateLedgerBannerAndHint();

  const matchedImmediately = refreshAutoPaidFromLedger(true);
  if (!matchedImmediately && syncSourceBookId.value != null && api.ledger?.books) {
    Promise.all([
      api.ledger.books().catch(() => []),
      api.auth?.me ? api.auth.me().catch(() => null) : Promise.resolve(null),
    ]).then(([booksList, me]) => {
      if (me) currentMeInfo.value = me;
      const hitBook = Array.isArray(booksList)
        ? booksList.find((b) => String(b?.id) === String(syncSourceBookId.value))
        : null;
      if (Array.isArray(hitBook?.members)) {
        sourceBookMembers.value = hitBook.members;
      }
      refreshAutoPaidFromLedger(true);
    });
  }
};
const refreshCalculator = async () => {
  if (!requestedId.value || refreshing.value) return;
  refreshing.value = true;
  try {
    calculator.value = await api.calculator.getById(requestedId.value);
    if (editingBillId.value) {
      await loadBillForEdit();
    } else {
      applyLedgerTransfer();
      loadLastBillReference();
    }
  } catch (error) {
    calculator.value = {};
    resultBill.value = null;
    showResult.value = false;
    errorMessage.value = error.message;
    console.error("加载计算器失败", error);
  } finally { refreshing.value = false; }
};
onLoad((options) => {
  requestedId.value = options?.id || "";
  fromLedger.value = options?.fromLedger === "1";
  if (options?.editBillId) {
    editingBillId.value = options.editBillId;
  }
  refreshCalculator();
});
onShow(() => {
  refreshClientEnv();
  syncChrome(false);
  if (typeof trackEvent === "function") trackEvent("page_view", { page: "calculator" });
  refreshCalculator();
});
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  padding: 0 24rpx 80rpx;
  box-sizing: border-box;
  background: var(--theme-bg);
  color: var(--theme-text-main, #2f4860);
}

.empty-calc-card {
  margin-top: 24rpx;
  padding: 48rpx 36rpx;
  border-radius: 32rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.94));
  border: 1rpx solid var(--theme-card-border, transparent);
  box-shadow: var(--theme-card-shadow, 0 12rpx 34rpx rgba(90, 124, 154, 0.1));
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 18rpx;
}
.empty-calc-title {
  font-size: 32rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4858);
}
.empty-calc-desc {
  font-size: 26rpx;
  line-height: 1.6;
  color: var(--theme-text-muted, #6e8598);
}
.empty-calc-btn {
  width: 100%;
  margin-top: 12rpx;
}

.calculator-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16rpx;
  margin-bottom: 20rpx;
  padding: 16rpx 20rpx;
  border-radius: 24rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.86));
  border: 1rpx solid var(--theme-card-border, transparent);
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(90, 124, 154, 0.07));
}
.access-pill {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 700;
  line-height: 1.25;
}
.access-pill.owner {
  background: var(--theme-surface-soft, #eaf6f5);
  color: var(--theme-text-sub, #2f7a78);
}
.access-pill.shared {
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
}
.toolbar-actions {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.toolbar-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  height: 58rpx;
  padding: 0 20rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  border: 1rpx solid var(--theme-divider, transparent);
  color: var(--theme-text-sub, #4b6884);
  font-size: 24rpx;
  font-weight: 600;
}
.toolbar-pill.bills-pill {
  background: var(--theme-badge-bg, #e8f5f4);
  color: var(--theme-badge-text, #2f7a78);
  font-weight: 700;
}
.pill-arrow {
  font-size: 24rpx;
  line-height: 1;
}

.form-container {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.94));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 30rpx;
  padding: 28rpx 26rpx 32rpx;
  box-shadow: var(--theme-card-shadow, 0 12rpx 32rpx rgba(90, 124, 154, 0.1));
}

.ledger-banner {
  margin-bottom: 20rpx;
  padding: 18rpx 20rpx;
  border-radius: 22rpx;
  background: var(--theme-pill-bg, linear-gradient(135deg, #fff3f8 0%, #f0f9ff 100%));
  border: 1rpx solid var(--theme-divider, rgba(255, 154, 184, 0.42));
}
.ledger-banner-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}
.ledger-banner-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
  flex: 1;
}
.ledger-banner-title {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-badge-text, #d64580);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: normal;
}
.ledger-review-trigger {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-accent-solid, rgba(214, 69, 128, 0.32));
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #d64580);
  flex-shrink: 0;
}
.review-arrow {
  font-size: 20rpx;
}
.ledger-unassigned-card {
  margin-top: 14rpx;
  padding: 14rpx 18rpx;
  border-radius: 18rpx;
  background: rgba(245, 158, 11, 0.12);
  border: 1.5rpx solid rgba(245, 158, 11, 0.48);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}
.unassigned-left {
  display: flex;
  flex-direction: column;
  gap: 2rpx;
}
.unassigned-badge {
  font-size: 23rpx;
  font-weight: 800;
  color: #d97706;
}
.unassigned-desc {
  font-size: 21rpx;
  color: #d97706;
}
.unassigned-cta {
  font-size: 22rpx;
  font-weight: 800;
  color: #d97706;
  background: rgba(245, 158, 11, 0.18);
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  flex-shrink: 0;
}
.ledger-group-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10rpx;
  margin-top: 14rpx;
}
.ledger-group-card {
  padding: 12rpx 16rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.94));
  border: 1rpx solid var(--theme-divider, rgba(255, 107, 157, 0.28));
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.grp-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8rpx;
}
.grp-name {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.grp-count {
  font-size: 20rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #64748b);
  flex-shrink: 0;
}
.grp-amount {
  font-size: 26rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #d64580);
}
.ledger-excluded-bar {
  margin-top: 10rpx;
  padding: 10rpx 14rpx;
  border-radius: 14rpx;
  background: var(--theme-surface-soft, rgba(241, 245, 249, 0.9));
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 20rpx;
  color: var(--theme-text-muted, #64748b);
}
.excluded-link {
  font-weight: 700;
  color: var(--theme-text-sub, #475569);
  flex-shrink: 0;
}
.ledger-banner-sub {
  display: block;
  margin-top: 10rpx;
  font-size: 21rpx;
  color: var(--theme-text-sub, #5a7c9a);
  line-height: 1.45;
}
.payer-mode-links {
  display: flex;
  align-items: center;
  gap: 14rpx;
}
.section-action-link.teal {
  color: var(--theme-accent-solid, #0f766e);
}
.auto-paid-card {
  padding: 16rpx 18rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f2f9f8);
  border: 1rpx solid var(--theme-divider, #cde2e0);
}
.auto-paid-list {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}
.auto-paid-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
}
.auto-paid-member {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.auto-paid-name {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #243b53);
}
.auto-paid-cnt {
  font-size: 20rpx;
  font-weight: 700;
  color: var(--theme-badge-text, #2f7a78);
  background: var(--theme-badge-bg, #dcf2ef);
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
}
.auto-paid-input-wrap {
  display: flex;
  align-items: center;
  gap: 6rpx;
  padding: 0 16rpx;
  height: 62rpx;
  border-radius: 14rpx;
  background: var(--theme-input-bg, #ffffff);
  border: 1rpx solid var(--theme-input-border, #cde2e0);
  width: 240rpx;
}
.auto-paid-prefix {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #2f7a78);
  flex-shrink: 0;
}
.auto-paid-input {
  flex: 1;
  min-width: 0;
  font-size: 27rpx;
  font-weight: 800;
  color: var(--theme-text-main, #243b53);
  text-align: right;
}
.auto-paid-tip {
  display: block;
  margin-top: 12rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #4f8583);
}
.fee-row.prefilled {
  border-color: var(--theme-accent-solid, rgba(255, 107, 157, 0.45));
  background: var(--theme-pill-bg, #fff9fc);
}
.fee-name-col {
  display: flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
}
.fee-prefill-tag {
  flex-shrink: 0;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 19rpx;
  font-weight: 700;
}

.bill-steps-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8rpx;
  padding: 14rpx 20rpx;
  margin-bottom: 24rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f6f9fc);
}
.step-pill {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #8ba0b4);
}
.step-pill.active {
  color: var(--theme-text-main, #334e68);
  font-weight: 700;
}
.step-dot {
  width: 32rpx;
  height: 32rpx;
  line-height: 32rpx;
  text-align: center;
  border-radius: 50%;
  background: var(--theme-divider, #e2ebf2);
  color: var(--theme-text-sub, #6b849c);
  font-size: 20rpx;
  font-weight: 800;
}
.step-pill.active .step-dot {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #ffffff);
}
.step-sep {
  color: var(--theme-text-muted, #c2d1de);
  font-size: 26rpx;
}

.section-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14rpx;
}
.section-label {
  font-size: 26rpx;
  font-weight: 800;
  color: var(--theme-text-main, #334e68);
}
.section-total {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-badge-text, #d64580);
  background: var(--theme-badge-bg, #fff0f6);
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
}

.period-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14rpx;
  margin-bottom: 24rpx;
}
.picker-card {
  padding: 16rpx 20rpx;
  border-radius: 20rpx;
  background: var(--theme-input-bg, #f7fafd);
  border: 1rpx solid var(--theme-input-border, #e4edf5);
}
.picker-caption {
  display: block;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7e96ac);
  margin-bottom: 6rpx;
}
.picker-val-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.picker-label {
  font-size: 30rpx;
  font-weight: 700;
  color: var(--theme-text-main, #243b53);
}
.picker-arrow {
  color: var(--theme-text-muted, #8ba1af);
  font-size: 28rpx;
  line-height: 1;
}

.days-card {
  margin-bottom: 24rpx;
  padding: 20rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f2f9f8);
  border: 1rpx solid var(--theme-divider, #d6ebe9);
}
.days-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-bottom: 14rpx;
}
.days-card-head-left {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.days-card-title {
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f7a78);
}
.days-auto-tag {
  font-size: 21rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #4f8583);
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.85));
  border: 1rpx solid var(--theme-divider, #cde2e0);
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
}
.days-auto-tag.resettable {
  color: var(--theme-badge-text, #d64580);
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, rgba(255, 107, 157, 0.35));
}
.days-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14rpx;
}
.day-label {
  display: block;
  font-size: 22rpx;
  color: var(--theme-text-sub, #537b7a);
  font-weight: 600;
  margin-bottom: 8rpx;
}
.day-input-box {
  display: flex;
  align-items: center;
  height: 76rpx;
  padding: 0 18rpx;
  border-radius: 16rpx;
  background: var(--theme-input-bg, #ffffff);
  border: 1rpx solid var(--theme-input-border, #cde2e0);
}
.day-input {
  flex: 1;
  min-width: 0;
  height: 76rpx;
  line-height: 76rpx;
  font-size: 30rpx;
  font-weight: 700;
  color: var(--theme-text-main, #243b53);
}
.day-unit {
  font-size: 23rpx;
  color: var(--theme-text-muted, #7c9a99);
  margin-left: 6rpx;
}

.fee-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
  margin-bottom: 24rpx;
}
.fee-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 14rpx 18rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 1rpx solid var(--theme-divider, #e6eef5);
}
.fee-left {
  display: flex;
  align-items: center;
  gap: 14rpx;
  flex: 1;
  min-width: 0;
}
.fee-icon-badge {
  width: 60rpx;
  height: 60rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-divider, #e8f0f6);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.fee-logo {
  font-size: 30rpx;
  line-height: 1;
}
.fee-name {
  font-size: 28rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.fee-input-box {
  display: flex;
  align-items: center;
  width: 240rpx;
  height: 74rpx;
  padding: 0 18rpx;
  border-radius: 16rpx;
  background: var(--theme-input-bg, #ffffff);
  border: 1rpx solid var(--theme-input-border, #dce7f0);
  flex-shrink: 0;
}
.currency-prefix {
  font-size: 28rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff6b9d);
  margin-right: 6rpx;
}
.fee-input {
  flex: 1;
  min-width: 0;
  height: 74rpx;
  line-height: 74rpx;
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #243b53);
  text-align: right;
}
.fee-placeholder {
  color: var(--theme-text-muted, #b7c6d4);
  font-weight: 600;
}

.rule-section {
  margin-bottom: 24rpx;
}
.rule-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
}
.rule-chip {
  padding: 14rpx 24rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  border: 1.5rpx solid var(--theme-input-border, #e1eaf2);
  color: var(--theme-text-sub, #55708a);
  font-size: 25rpx;
  font-weight: 600;
}
.rule-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #d64580);
  font-weight: 700;
}

.button-group {
  display: flex;
  gap: 18rpx;
  margin-top: 12rpx;
}
.btn {
  flex: 1;
  height: 88rpx;
  line-height: 88rpx;
  border-radius: 999rpx;
  font-size: 30rpx;
  font-weight: 700;
  border: none;
  margin: 0;
  &::after {
    border: none;
  }
}
.btn-primary {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #ffffff);
  box-shadow: 0 10rpx 24rpx rgba(15, 23, 42, 0.18);
}
.btn-primary[disabled] {
  opacity: 0.6;
  box-shadow: none;
}

.error {
  display: block;
  margin-top: 18rpx;
  padding: 16rpx 20rpx;
  border-radius: 16rpx;
  background: rgba(239, 68, 68, 0.12);
  color: #ef4444;
  font-size: 24rpx;
  font-weight: 600;
}

.result {
  margin-top: 32rpx;
  border-radius: 26rpx;
  overflow: hidden;
  background: var(--theme-card-solid, #ffffff);
  border: 1.5rpx solid var(--theme-divider, #ffd4e3);
  box-shadow: var(--theme-card-shadow, 0 12rpx 28rpx rgba(15, 23, 42, 0.12));
}
.result-top {
  padding: 24rpx 24rpx 22rpx;
  background: var(--theme-pill-bg, linear-gradient(135deg, #fff5f9 0%, #f2faff 100%));
  border-bottom: 1rpx dashed var(--theme-divider, #f7bfd3);
}
.result-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-bottom: 16rpx;
}
.result-title-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.result-title {
  font-size: 30rpx;
  font-weight: 800;
  color: var(--theme-text-main, #243b53);
}
.save-badge {
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(245, 158, 11, 0.16);
  color: #d97706;
  font-size: 21rpx;
  font-weight: 700;
}
.save-badge.saved {
  background: rgba(16, 185, 129, 0.16);
  color: var(--theme-inc-color, #15803d);
}
.result-total-block {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}
.result-total-label {
  font-size: 24rpx;
  color: var(--theme-text-muted, #6b849c);
  font-weight: 600;
}
.result-total-val {
  font-size: 46rpx;
  font-weight: 900;
  color: var(--theme-text-main, #243b53);
  letter-spacing: -0.5rpx;
}

.share-cards {
  padding: 18rpx 22rpx 8rpx;
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}
.share-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
  padding: 18rpx 20rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f8fafc);
}
.share-left {
  display: flex;
  align-items: center;
  gap: 14rpx;
  min-width: 0;
}
.share-avatar {
  width: 60rpx;
  height: 60rpx;
  border-radius: 50%;
  background: var(--theme-badge-bg, linear-gradient(135deg, #ffe4ef 0%, #e4f4f8 100%));
  color: var(--theme-badge-text, #334e68);
  font-size: 26rpx;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.share-info {
  min-width: 0;
}
.share-name {
  display: block;
  font-size: 28rpx;
  font-weight: 700;
  color: var(--theme-text-main, #243b53);
}
.share-pct {
  display: block;
  margin-top: 2rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7e96ac);
}
.share-amount {
  font-size: 34rpx;
  font-weight: 900;
  color: var(--theme-accent-solid, #e64980);
  flex-shrink: 0;
}

.result-actions {
  padding: 18rpx 22rpx 24rpx;
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.poster-button {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  height: 80rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  border: 1rpx solid var(--theme-divider, #dbe6f0);
  color: var(--theme-text-sub, #4b6884);
  font-size: 27rpx;
  font-weight: 700;
}

.sync-ledger-button {
  height: 84rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, linear-gradient(135deg, #fff2f7 0%, #fff7fb 100%));
  border: 2rpx solid var(--theme-accent-solid, #ffc2d9);
  color: var(--theme-badge-text, #d64580);
  font-size: 27rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  padding: 0 24rpx;
}
.sync-ledger-button.highlighted {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
  box-shadow: 0 8rpx 20rpx rgba(15, 23, 42, 0.18);
}
.sync-next-badge {
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.25);
  color: var(--theme-accent-text, #ffffff);
  font-size: 20rpx;
  font-weight: 700;
}
.sync-ledger-button.synced {
  background: rgba(16, 185, 129, 0.14);
  border-color: rgba(16, 185, 129, 0.36);
  color: var(--theme-inc-color, #168659);
}

.edit-bill-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
  margin-bottom: 20rpx;
  padding: 16rpx 20rpx;
  border-radius: 20rpx;
  background: rgba(245, 158, 11, 0.14);
  border: 1rpx solid rgba(245, 158, 11, 0.42);
}
.edit-bill-copy {
  flex: 1;
}
.edit-bill-title {
  display: block;
  font-size: 25rpx;
  font-weight: 800;
  color: #d97706;
}
.edit-bill-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: #d97706;
}
.edit-bill-cancel {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #ffffff);
  color: #d97706;
  font-size: 22rpx;
  font-weight: 700;
  flex-shrink: 0;
}

.note-section {
  margin-top: 24rpx;
}
.note-count {
  font-size: 21rpx;
  color: var(--theme-text-muted, #94a3b8);
}
.note-input-box {
  padding: 16rpx 20rpx;
  border-radius: 20rpx;
  background: var(--theme-input-bg, #f6f9fc);
  border: 1.5rpx solid var(--theme-input-border, #e4edf5);
}
.note-input {
  width: 100%;
  font-size: 26rpx;
  color: var(--theme-text-main, #243b53);
}

.result-note-line {
  display: block;
  margin-top: 12rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #64748b);
  line-height: 1.45;
}

.share-card-item {
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f8fafc);
  overflow: hidden;
  border: 1rpx solid transparent;
}
.share-card-item.expanded {
  border-color: var(--theme-accent-solid, #ffd4e3);
  background: var(--theme-pill-bg, #fff9fb);
}
.share-card-item .share-row {
  background: transparent;
}
.share-name-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.share-detail-toggle {
  font-size: 20rpx;
  font-weight: 600;
  color: var(--theme-badge-text, #d64580);
  background: var(--theme-badge-bg, #fff0f6);
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
}
.share-details-box {
  padding: 10rpx 20rpx 16rpx 94rpx;
  border-top: 1rpx dashed var(--theme-divider, #f3d6e2);
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}
.share-detail-line {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}
.share-detail-left {
  display: flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
}
.share-detail-label {
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #475569);
}
.share-detail-note {
  font-size: 20rpx;
  color: var(--theme-text-muted, #94a3b8);
}
.share-detail-amt {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334155);
  flex-shrink: 0;
}
.share-detail-amt.negative {
  color: var(--theme-inc-color, #16a34a);
}

.share-btn-row {
  display: flex;
  gap: 14rpx;
}
.poster-button.half {
  flex: 1;
}

.section-label-group {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.section-action-chip {
  padding: 4rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #eaf6f5);
  color: var(--theme-badge-text, #2f7a78);
  font-size: 21rpx;
  font-weight: 700;
}
.section-action-link {
  font-size: 22rpx;
  color: var(--theme-text-sub, #4b6884);
  font-weight: 600;
}

.payer-section {
  margin-top: 24rpx;
}
.payer-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
}
.payer-chip {
  padding: 10rpx 22rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f4f7fb);
  border: 1.5rpx solid var(--theme-input-border, #e2eaf2);
  color: var(--theme-text-sub, #526a82);
  font-size: 24rpx;
  font-weight: 600;
}
.payer-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #d64580);
  font-weight: 700;
}
.per-fee-payers {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
  padding: 14rpx 16rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 1rpx solid var(--theme-divider, #e6eef5);
}
.per-fee-payer-row {
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}
.per-fee-payer-name {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
}
.per-fee-payer-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8rpx;
}
.mini-payer-chip {
  padding: 6rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-input-border, #dbe6f0);
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 21rpx;
  font-weight: 600;
}
.mini-payer-chip.active {
  background: var(--theme-accent, #ff6b9d);
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
}

.transfers-box {
  margin: 10rpx 22rpx 0;
  padding: 18rpx 20rpx;
  border-radius: 20rpx;
  background: rgba(16, 185, 129, 0.1);
  border: 1rpx solid rgba(16, 185, 129, 0.28);
}
.transfers-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-bottom: 12rpx;
}
.transfers-title-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.transfers-title {
  font-size: 25rpx;
  font-weight: 800;
  color: var(--theme-inc-color, #0f766e);
}
.transfers-progress {
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: rgba(245, 158, 11, 0.16);
  color: #d97706;
  font-size: 20rpx;
  font-weight: 700;
}
.transfers-progress.settled {
  background: rgba(16, 185, 129, 0.16);
  color: var(--theme-inc-color, #15803d);
}
.mark-all-paid-btn {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-inc-color, #0f766e);
  text-decoration: underline;
}
.transfers-list {
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}
.transfer-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding: 12rpx 14rpx;
  border-radius: 14rpx;
  background: var(--theme-card-solid, #ffffff);
}
.transfer-row.paid {
  opacity: 0.72;
}
.transfer-left {
  display: flex;
  align-items: baseline;
  gap: 10rpx;
  min-width: 0;
}
.transfer-text {
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
}
.transfer-amt {
  font-size: 26rpx;
  font-weight: 800;
  color: var(--theme-inc-color, #0f766e);
}
.transfer-status-pill {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 21rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.transfer-status-pill.paid {
  background: rgba(16, 185, 129, 0.16);
  color: var(--theme-inc-color, #15803d);
}
.transfer-preview-hint {
  font-size: 20rpx;
  color: var(--theme-text-muted, #94a3b8);
  flex-shrink: 0;
}

.voice-fill-card {
  margin-bottom: 20rpx;
  padding: 14rpx 16rpx;
  border-radius: 22rpx;
  background: var(--theme-pill-bg, linear-gradient(135deg, #fff4f8 0%, #f0f9ff 100%));
  border: 1rpx solid var(--theme-divider, rgba(255, 138, 175, 0.32));
}
.voice-fill-top {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.voice-fill-hold-btn {
  flex: 1;
  height: 70rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff6b9d 0%, #ff9ab8 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 25rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.18);
}
.voice-fill-hold-btn.recording {
  background: linear-gradient(135deg, #0f766e 0%, #14b8a6 100%);
  color: #ffffff;
}
.voice-fill-hold-btn.warning {
  background: linear-gradient(135deg, #d97706 0%, #f59e0b 100%);
  color: #ffffff;
}
.voice-fill-text-toggle {
  height: 70rpx;
  padding: 0 22rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-input-border, #dbe6f0);
  color: var(--theme-text-sub, #4b6884);
  font-size: 23rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.voice-text-box {
  display: flex;
  align-items: center;
  gap: 10rpx;
  margin-top: 12rpx;
}
.voice-text-input {
  flex: 1;
  height: 68rpx;
  padding: 0 18rpx;
  border-radius: 16rpx;
  background: var(--theme-input-bg, #ffffff);
  border: 1rpx solid var(--theme-input-border, #dbe6f0);
  font-size: 24rpx;
  color: var(--theme-text-main, #243b53);
}
.voice-text-submit {
  height: 68rpx;
  line-height: 68rpx;
  padding: 0 26rpx;
  border-radius: 16rpx;
  background: var(--theme-accent, #4e8587);
  color: var(--theme-accent-text, #ffffff);
  font-size: 24rpx;
  font-weight: 700;
  margin: 0;
  &::after {
    border: none;
  }
}
.voice-fill-banner {
  display: block;
  margin-top: 10rpx;
  font-size: 22rpx;
  color: var(--theme-inc-color, #0f766e);
  font-weight: 600;
}

.member-days-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14rpx;
}

.fee-last-chip {
  display: inline-block;
  margin-top: 4rpx;
  font-size: 20rpx;
  color: var(--theme-text-muted, #829ab1);
  line-height: 1.3;
}
.fee-last-chip.clickable {
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #eaf6f5);
  color: var(--theme-badge-text, #2f7a78);
  font-weight: 700;
}
</style>
