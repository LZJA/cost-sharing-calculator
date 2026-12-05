<template>
  <view class="container">
    <view class="status-bar" :style="{ height: statusBarHeight + 'px' }"></view>

    <!-- 胶囊对齐标题栏 -->
    <view class="nav-header" :style="{ minHeight: navHeight + 'px', paddingRight: rightInset + 'px' }">
      <text class="nav-title">AI 记账簿</text>
    </view>

    <!-- 年月切换与多选分账栏（全宽展示，不与右上角胶囊挤压换行） -->
    <view class="top-bar">
      <view class="month-nav">
        <view class="month-arrow" @tap="shiftMonth(-1)">‹</view>
        <picker mode="date" fields="month" :value="pickerMonthValue" @change="onMonthPick">
          <view class="month-title">
            <text class="month-text">{{ year }}年{{ month }}月</text>
            <text class="iconfont icon-a-icon-down month-caret"></text>
          </view>
        </picker>
        <view class="month-arrow" @tap="shiftMonth(1)">›</view>
      </view>
      <view class="top-actions">
        <view class="pill-btn" :class="{ active: selectMode }" @tap="toggleSelectMode">
          {{ selectMode ? "完成" : "多选分账" }}
        </view>
      </view>
    </view>

    <!-- 月度汇总卡 -->
    <view class="summary-card">
      <view class="summary-main">
        <view class="summary-col">
          <text class="summary-label">本月支出（元）</text>
          <text class="summary-expense">¥{{ formatMoney(ledger.totalExpense) }}</text>
        </view>
        <view class="summary-right">
          <view class="summary-mini">
            <text class="mini-label">本月收入</text>
            <text class="mini-value income">+¥{{ formatMoney(ledger.totalIncome) }}</text>
          </view>
          <view class="summary-mini">
            <text class="mini-label">本月结余</text>
            <text class="mini-value">¥{{ formatMoney(ledger.balance) }}</text>
          </view>
        </view>
      </view>
      <view class="summary-footer">
        <text class="summary-meta">共 {{ ledger.entryCount }} 笔记录 · 个人私密账本</text>
        <text class="summary-link" @tap="openAccount">我的账号 ›</text>
      </view>
    </view>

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
        <text class="clear-date-btn" @tap="clearSelectedDate">查看整月</text>
      </view>
    </view>

    <!-- 多选提示 -->
    <view v-if="selectMode" class="select-banner">
      <text class="select-banner-text">勾选要共同分摊的支出条目，点击底部「合并去分账」</text>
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
          <view
            v-for="entry in group.items"
            :key="entry.id"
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
                  <text class="tag-cat">{{ entry.categoryName }}</text>
                  <text class="tag-pay">{{ entry.paymentMethod }}</text>
                  <view v-if="entry.sourceType === 'VOICE'" class="tag-ai">
                    <AppIcon name="mic" color="#d64580" :size="20" />
                    <text>语音</text>
                  </view>
                  <view v-else-if="entry.sourceType === 'TEXT'" class="tag-ai">
                    <AppIcon name="sparkles" color="#d64580" :size="20" />
                    <text>AI</text>
                  </view>
                  <text v-if="entry.linkedBillId" class="tag-split">已分账{{ entry.linkedCalculatorName ? ` · ${entry.linkedCalculatorName}` : "" }}</text>
                </view>
                <view
                  v-if="!selectMode && entry.type === 'EXPENSE'"
                  class="quick-split-btn"
                  @tap.stop="openSplitPicker([entry])"
                >
                  去分账
                </view>
              </view>
              <text v-if="entry.note" class="entry-note">{{ entry.note }}</text>
            </view>
          </view>
        </view>
      </view>
    </view>

    <!-- 微信 AI 合规声明 -->
    <view class="ai-disclaimer-footer">
      <text class="ai-disclaimer-text">智能记账解析内容由AI生成，仅供参考</text>
    </view>

    <!-- 多选模式底部操作条 -->
    <view v-if="selectMode" class="bottom-dock select-dock">
      <view class="select-summary">
        <text class="select-count">已选 {{ selectedIds.length }} 笔</text>
        <text class="select-total">共 ¥{{ formatMoney(selectedTotalAmount) }}</text>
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
          {{ isRecording ? `正在听你说… ${recordSeconds}s（松开识别）` : "按住说话 · AI 自动记账" }}
        </text>
      </view>

      <view v-else class="text-input-wrap">
        <input
          v-model="aiTextInput"
          class="ai-text-input"
          placeholder="一句话记一笔或多笔，如：午饭35 打车18"
          confirm-type="send"
          @confirm="submitTextAiParse"
        />
        <view class="text-send-btn" @tap="submitTextAiParse">AI 记账</view>
      </view>

      <view class="manual-btn" @tap="openManualModal()">
        <AppIcon name="plus" color="#5a7c9a" :size="30" :stroke-width="2.4" />
        <text class="manual-label">手记</text>
      </view>
    </view>

    <!-- 录音中悬浮指示层 -->
    <view v-if="isRecording" class="recording-overlay">
      <view class="recording-box">
        <view class="recording-mic-circle">
          <AppIcon name="mic" color="#ffffff" :size="56" />
        </view>
        <text class="recording-title">正在聆听 {{ recordSeconds }}s</text>
        <text class="recording-hint">例如：「早上买咖啡28，中午吃火锅260」</text>
        <view class="recording-actions">
          <view class="rec-cancel" @tap="handleVoiceCancel">取消</view>
          <view class="rec-done" @tap="handleVoiceEnd">说完了</view>
        </view>
      </view>
    </view>

    <!-- AI 草稿确认弹窗（成熟先草稿后确认机制） -->
    <view v-if="draftModalVisible" class="modal-mask" @tap="closeDraftModal">
      <view class="modal-sheet tall-sheet" @tap.stop>
        <view class="sheet-header">
          <view>
            <view class="sheet-title-row">
              <AppIcon name="sparkles" color="#ff6b9d" :size="34" />
              <text class="sheet-title">AI 记账草稿确认</text>
            </view>
            <text class="sheet-sub">{{ draftSummary }}</text>
          </view>
          <text class="sheet-close" @tap="closeDraftModal">✕</text>
        </view>
        <view v-if="draftTranscript" class="transcript-box">
          <text class="transcript-label">识别原话：</text>
          <text class="transcript-text">{{ draftTranscript }}</text>
        </view>

        <view class="sheet-body-wrap">
          <scroll-view class="sheet-body-scroll" scroll-y>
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
              <view class="draft-amount-box">
                <text class="currency">¥</text>
                <input v-model="draft.amount" type="digit" class="draft-amount-input" placeholder="0.00" />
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
          </view>
          </scroll-view>
        </view>

        <view class="ai-disclaimer-inline">
          <text class="ai-disclaimer-text">以上草稿内容由AI生成，仅供参考，请核对后记入账本</text>
        </view>

        <view class="sheet-footer">
          <button class="sheet-btn secondary" @tap="closeDraftModal">取消</button>
          <button class="sheet-btn primary" :loading="savingDrafts" :disabled="!drafts.length || savingDrafts" @tap="confirmSaveDrafts">
            确认记入账本（{{ drafts.length }}笔）
          </button>
        </view>
      </view>
    </view>

    <!-- 手动记一笔 / 编辑已有条目弹窗 -->
    <view v-if="manualModalVisible" class="modal-mask" @tap="closeManualModal">
      <view class="modal-sheet tall-sheet" @tap.stop>
        <view class="sheet-header">
          <text class="sheet-title">{{ editingEntryId ? "编辑记账记录" : "手动记一笔" }}</text>
          <text class="sheet-close" @tap="closeManualModal">✕</text>
        </view>

        <view class="sheet-body-wrap">
          <scroll-view class="sheet-body-scroll" scroll-y>
            <view class="sheet-body-inner">
            <view class="manual-type-tabs">
            <view
              class="manual-type-tab"
              :class="{ active: manualForm.type === 'EXPENSE' }"
              @tap="switchManualType('EXPENSE')"
            >支出</view>
            <view
              class="manual-type-tab income"
              :class="{ active: manualForm.type === 'INCOME' }"
              @tap="switchManualType('INCOME')"
            >收入</view>
          </view>

          <view class="manual-amount-card">
            <text class="manual-currency">¥</text>
            <input v-model="manualForm.amount" type="digit" class="manual-amount-input" placeholder="0.00" />
          </view>

          <text class="section-label">选择分类</text>
          <view class="cat-grid">
            <view
              v-for="cat in categoriesForType(manualForm.type)"
              :key="cat.key"
              class="cat-tile"
              :class="{ active: manualForm.categoryKey === cat.key }"
              @tap="selectManualCategory(cat)"
            >
              <view class="cat-icon-badge" :style="{ background: catVisual(cat.key).bg }">
                <AppIcon :name="catVisual(cat.key).icon" :color="catVisual(cat.key).color" :size="36" />
              </view>
              <text class="cat-tile-name">{{ cat.name }}</text>
            </view>
          </view>

          <view class="form-row">
            <text class="form-row-label">事项标题</text>
            <input v-model="manualForm.title" class="form-row-input" placeholder="例如：午饭、打车、交电费" />
          </view>
          <view class="form-row">
            <text class="form-row-label">记账日期</text>
            <picker mode="date" :value="manualForm.entryDate" @change="(e) => (manualForm.entryDate = e.detail.value)">
              <view class="form-row-picker">
                <text>{{ manualForm.entryDate }}</text>
                <text class="iconfont icon-a-icon-down picker-caret"></text>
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
                @tap="manualForm.paymentMethod = pm"
              >{{ pm }}</text>
            </view>
          </view>
          <view class="form-row">
            <text class="form-row-label">备注</text>
            <input v-model="manualForm.note" class="form-row-input" placeholder="可选，记录地点或同行人" />
          </view>
          </view>
          </scroll-view>
        </view>

        <view class="sheet-footer">
          <button v-if="editingEntryId" class="sheet-btn danger" @tap="deleteEditingEntry">删除</button>
          <button
            v-if="editingEntryId && manualForm.type === 'EXPENSE'"
            class="sheet-btn secondary"
            @tap="splitFromEditModal"
          >去分账</button>
          <button class="sheet-btn primary" :loading="savingManual" :disabled="savingManual" @tap="saveManualEntry">
            {{ editingEntryId ? "保存修改" : "确认记账" }}
          </button>
        </view>
      </view>
    </view>

    <!-- 选择分账计算器弹窗（记账簿 -> 分账核心联动） -->
    <view v-if="splitModalVisible" class="modal-mask" @tap="splitModalVisible = false">
      <view class="modal-sheet" @tap.stop>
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
          <view v-if="!calculators.length" class="empty-calc-tip">
            <text>还没有分账计算器，可以直接用 AI 口述新建一个！</text>
          </view>
          <view
            v-for="calc in calculators"
            :key="calc.id"
            class="calc-option"
            @tap="goSplitWithCalculator(calc)"
          >
            <text class="calc-avatar">{{ calc.avatar || "📒" }}</text>
            <view class="calc-info">
              <text class="calc-name">{{ calc.name }}</text>
              <text class="calc-desc">{{ calc.description || "点击自动填入金额并试算分摊" }}</text>
            </view>
            <text class="calc-go">分账 ›</text>
          </view>

          <view class="calc-option ai-create" @tap="createCalculatorWithAi">
            <view class="calc-icon-circle ai">
              <AppIcon name="sparkles" color="#ff6b9d" :size="36" />
            </view>
            <view class="calc-info">
              <text class="calc-name">AI 口述新建分账计算器</text>
              <text class="calc-desc">说一句话自动生成人员与分摊方案，无需手动配置</text>
            </view>
            <text class="calc-go">新建 ›</text>
          </view>
          </view>
        </scroll-view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from "vue";
import { onShow } from "@dcloudio/uni-app";
import dayjs from "dayjs";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { getCategoryVisual } from "@/utils/icons.js";
import { navigationLayout } from "@/utils/navigation.js";
import {
  DEFAULT_EXPENSE_CATEGORIES,
  DEFAULT_INCOME_CATEGORIES,
  DEFAULT_PAYMENT_METHODS,
  buildCalendarGrid,
  buildSplitPrefill,
  formatCompactMoney,
  formatDateISO,
  formatMoney,
  groupEntriesByDate,
  pad2,
  savePendingSplitTransfer,
} from "@/utils/ledger.js";
import { createVoiceRecorder } from "@/utils/voiceRecorder.js";

const statusBarHeight = ref(20);
const navHeight = ref(44);
const rightInset = ref(100);
const todayISO = dayjs().format("YYYY-MM-DD");

const year = ref(dayjs().year());
const month = ref(dayjs().month() + 1);
const viewMode = ref("list");
const filterType = ref("");
const selectedDate = ref("");
const loaded = ref(false);
const loadError = ref("");

const ledger = ref({
  totalExpense: 0,
  totalIncome: 0,
  balance: 0,
  entryCount: 0,
  dailySummaries: [],
  entries: [],
});

const expenseCategories = ref([...DEFAULT_EXPENSE_CATEGORIES]);
const incomeCategories = ref([...DEFAULT_INCOME_CATEGORIES]);
const paymentMethods = ref([...DEFAULT_PAYMENT_METHODS]);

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

// 输入与语音录音状态
const inputMode = ref("voice");
const aiTextInput = ref("");
const isRecording = ref(false);
const recordSeconds = ref(0);
let recorder = null;

// AI 草稿确认弹窗状态
const draftModalVisible = ref(false);
const draftTranscript = ref("");
const draftSummary = ref("");
const drafts = ref([]);
const activeDraftCatIdx = ref(-1);
const savingDrafts = ref(false);

// 手动记账 / 编辑弹窗
const manualModalVisible = ref(false);
const editingEntryId = ref(null);
const editingEntryObj = ref(null);
const savingManual = ref(false);
const manualForm = ref(emptyManualForm());

// 多选与去分账联动
const selectMode = ref(false);
const selectedIds = ref([]);
const splitModalVisible = ref(false);
const pendingSplitEntries = ref([]);
const calculators = ref([]);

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

function categoriesForType(type) {
  return type === "INCOME" ? incomeCategories.value : expenseCategories.value;
}

function catVisual(categoryKey) {
  return getCategoryVisual(categoryKey);
}

function paymentIndex(method) {
  const idx = paymentMethods.value.indexOf(method);
  return idx >= 0 ? idx : 0;
}

const openAccount = () => uni.navigateTo({ url: "/pages/account/index" });

const loadCategories = async () => {
  try {
    const res = await api.ledger.categories();
    if (res?.expense?.length) expenseCategories.value = res.expense;
    if (res?.income?.length) incomeCategories.value = res.income;
    if (res?.paymentMethods?.length) paymentMethods.value = res.paymentMethods;
  } catch (_) {
    // 使用内置标准分类兜底
  }
};

const loadMonthData = async () => {
  try {
    const params = { year: year.value, month: month.value };
    if (selectedDate.value) params.date = selectedDate.value;
    if (filterType.value) params.type = filterType.value;
    const data = await api.ledger.getMonth(params);
    ledger.value = data || {
      totalExpense: 0,
      totalIncome: 0,
      balance: 0,
      entryCount: 0,
      dailySummaries: [],
      entries: [],
    };
    loadError.value = "";
    loaded.value = true;
  } catch (err) {
    loadError.value = err?.message || "加载账本失败";
    loaded.value = true;
  }
};

const shiftMonth = (delta) => {
  const target = dayjs(`${year.value}-${pad2(month.value)}-01`).add(delta, "month");
  year.value = target.year();
  month.value = target.month() + 1;
  selectedDate.value = "";
  selectedIds.value = [];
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
  try {
    recordSeconds.value = 0;
    await recorder.start();
  } catch (err) {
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
};

const presentParseResult = (result) => {
  if (!result?.entries?.length) {
    uni.showToast({ title: "未识别到消费记录，请重试", icon: "none" });
    return;
  }
  draftTranscript.value = result.transcript || "";
  draftSummary.value = result.summary || `共识别 ${result.entries.length} 笔`;
  drafts.value = result.entries.map((item) => ({
    ...item,
    amount: String(Number(item.amount || 0).toFixed(2)),
  }));
  activeDraftCatIdx.value = -1;
  draftModalVisible.value = true;
};

const submitTextAiParse = async () => {
  const text = aiTextInput.value.trim();
  if (!text) {
    uni.showToast({ title: "请输入要记账的一句话", icon: "none" });
    return;
  }
  try {
    const result = await api.ai.parseLedger({
      text,
      referenceDate: todayISO,
      sourceType: "TEXT",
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
  drafts.value.splice(idx, 1);
  if (!drafts.value.length) draftModalVisible.value = false;
};

const closeDraftModal = () => {
  draftModalVisible.value = false;
  activeDraftCatIdx.value = -1;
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
  savingDrafts.value = true;
  try {
    await api.ledger.createBatch(payload);
    draftModalVisible.value = false;
    // 自动切到第一笔的年月便于立刻看到刚记的账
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
const openManualModal = (entry = null) => {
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
    const defaultDate = selectedDate.value || (
      year.value === dayjs().year() && month.value === dayjs().month() + 1
        ? todayISO
        : formatDateISO(year.value, month.value, 1)
    );
    manualForm.value = emptyManualForm(defaultDate);
  }
  manualModalVisible.value = true;
};

const closeManualModal = () => {
  manualModalVisible.value = false;
  editingEntryId.value = null;
  editingEntryObj.value = null;
};

const switchManualType = (nextType) => {
  if (manualForm.value.type === nextType) return;
  manualForm.value.type = nextType;
  const first = categoriesForType(nextType)[0];
  if (first) selectManualCategory(first);
};

const selectManualCategory = (cat) => {
  manualForm.value.categoryKey = cat.key;
  manualForm.value.categoryName = cat.name;
  manualForm.value.categoryEmoji = cat.emoji;
};

const saveManualEntry = async () => {
  if (savingManual.value) return;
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
  savingManual.value = true;
  try {
    if (editingEntryId.value) {
      await api.ledger.update(editingEntryId.value, payload);
      uni.showToast({ title: "已更新", icon: "success" });
    } else {
      await api.ledger.createBatch([payload]);
      uni.showToast({ title: "记账成功", icon: "success" });
    }
    closeManualModal();
    await loadMonthData();
  } catch (_) {
  } finally {
    savingManual.value = false;
  }
};

const deleteEditingEntry = () => {
  if (!editingEntryId.value) return;
  uni.showModal({
    title: "删除记录",
    content: "确定删除这条记账记录吗？删除后无法恢复。",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.delete(editingEntryId.value);
        closeManualModal();
        uni.showToast({ title: "已删除", icon: "success" });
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
  try {
    calculators.value = (await api.calculator.getAll()) || [];
  } catch (_) {
    calculators.value = [];
  }
  splitModalVisible.value = true;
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
    },
    onTick: (sec) => {
      recordSeconds.value = sec;
    },
    onStop: async (tempFilePath) => {
      isRecording.value = false;
      try {
        const result = await api.ai.voiceParseLedger(tempFilePath, todayISO);
        presentParseResult(result);
      } catch (_) {}
    },
    onError: (err) => {
      isRecording.value = false;
      uni.showToast({ title: err?.message || "录音失败", icon: "none" });
    },
  });
  loadCategories();
});

onShow(() => {
  loadMonthData();
});

onUnmounted(() => {
  recorder?.destroy();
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
  padding: 6rpx 0 20rpx;
  gap: 16rpx;
}
.month-nav { display: flex; align-items: center; gap: 10rpx; flex-shrink: 0; }
.month-arrow {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.65);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 36rpx;
  color: #5a7c9a;
  font-weight: 700;
  flex-shrink: 0;
}
.month-title {
  display: flex;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 22rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.72);
  white-space: nowrap;
}
.month-text { font-size: 30rpx; font-weight: 700; color: #3c5873; white-space: nowrap; }
.month-caret { font-size: 28rpx; color: #5a7c9a; line-height: 1; }
.pill-caret { font-size: 24rpx; color: #7a93aa; margin-left: 6rpx; line-height: 1; }
.picker-caret { font-size: 28rpx; color: #7a93aa; line-height: 1; }
.top-actions { flex-shrink: 0; }
.pill-btn {
  padding: 12rpx 24rpx;
  border-radius: 999rpx;
  font-size: 24rpx;
  font-weight: 600;
  color: #5a7c9a;
  background: rgba(255, 255, 255, 0.75);
  white-space: nowrap;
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
.selected-date-text { font-size: 24rpx; color: #5a7c9a; font-weight: 600; }
.clear-date-btn { font-size: 24rpx; color: #ff6b9d; font-weight: 600; }

.select-banner {
  background: rgba(255, 255, 255, 0.8);
  border-left: 8rpx solid #ff6b9d;
  border-radius: 16rpx;
  padding: 16rpx 20rpx;
  margin-bottom: 18rpx;
}
.select-banner-text { font-size: 24rpx; color: #5a7c9a; }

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

.day-list { display: flex; flex-direction: column; gap: 16rpx; }
.entry-row {
  display: flex;
  align-items: flex-start;
  gap: 16rpx;
  padding: 12rpx 8rpx;
  border-radius: 18rpx;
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
  padding: 16rpx 20rpx calc(16rpx + env(safe-area-inset-bottom));
  background: rgba(255, 255, 255, 0.94);
  backdrop-filter: blur(12px);
  border-top: 1rpx solid rgba(90, 124, 154, 0.12);
  box-shadow: 0 -8rpx 28rpx rgba(90, 124, 154, 0.1);
}
.select-dock { justify-content: space-between; }
.select-summary { display: flex; flex-direction: column; }
.select-count { font-size: 24rpx; color: #7a93aa; }
.select-total { font-size: 34rpx; font-weight: 800; color: #334e68; }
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
  z-index: 90;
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
  background: rgba(15, 23, 42, 0.48);
  display: flex;
  align-items: flex-end;
}
.modal-sheet {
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
}
.currency { font-size: 28rpx; font-weight: 700; color: #ff6b9d; margin-right: 6rpx; }
.draft-amount-input { flex: 1; font-size: 32rpx; font-weight: 800; color: #334e68; text-align: right; }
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
</style>
