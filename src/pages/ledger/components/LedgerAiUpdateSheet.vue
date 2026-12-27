<template>
  <view v-if="visible" class="modal-mask ledger-sheet-root">
    <view class="modal-backdrop" @tap="handleClose"></view>
    <view class="modal-sheet tall-sheet">
      <view class="sheet-header">
        <view>
          <view class="sheet-title-row">
            <AppIcon name="sparkles" color="#ff6b9d" :size="34" />
            <text class="sheet-title">语音改账确认</text>
          </view>
          <text class="sheet-sub">{{ summary }}</text>
        </view>
        <text class="sheet-close" @tap="handleClose">✕</text>
      </view>

      <view v-if="transcript" class="transcript-box">
        <text class="transcript-label">识别原话：</text>
        <text class="transcript-text">{{ transcript }}</text>
      </view>

      <view class="sheet-body-wrap">
        <scroll-view class="sheet-body-scroll" scroll-y @scroll="editingAmountIdx = -1">
          <view class="sheet-body-inner">
            <view v-for="(item, idx) in proposals" :key="item.entryId" class="draft-card update-diff-card">
              <view class="draft-head">
                <view class="update-origin-tag">
                  <AppIcon name="edit" color="#3a7577" :size="22" />
                  <text>原记录：{{ item.before.title }}（{{ item.before.entryDate }} · ¥{{ formatMoney(item.before.amount) }}）</text>
                </view>
                <text v-if="proposals.length > 1" class="draft-remove" @tap="removeProposal(idx)">移除</text>
              </view>

              <!-- 变更项高亮对比 -->
              <view class="diff-pills">
                <view v-for="(line, lIdx) in formatDiffLines(item)" :key="lIdx" class="diff-pill">
                  <text>{{ line }}</text>
                </view>
              </view>

              <!-- 修改后结果可微调 -->
              <view class="draft-row">
                <view class="draft-cat-pill" @tap="toggleCatPicker(idx)">
                  <CategoryIcon
                    :category-key="item.after.categoryKey"
                    :type="item.after.type || 'EXPENSE'"
                    :categories="allCategoriesFlat"
                    :size="38"
                    radius="50%"
                  />
                  <text>{{ item.after.categoryName }}</text>
                  <text class="iconfont icon-a-icon-down pill-caret"></text>
                </view>
                <view class="draft-amount-box" :class="{ editing: editingAmountIdx === idx }" @tap.stop="editingAmountIdx = idx">
                  <text class="currency">¥</text>
                  <input
                    v-if="editingAmountIdx === idx"
                    v-model="item.after.amount"
                    type="digit"
                    :focus="true"
                    class="draft-amount-input"
                    placeholder="0.00"
                    @blur="editingAmountIdx = -1"
                    @confirm="editingAmountIdx = -1"
                  />
                  <text v-else class="draft-amount-display">{{ item.after.amount || "0.00" }}</text>
                </view>
              </view>

              <view v-if="activeCatIdx === idx" class="inline-cat-grid">
                <view
                  v-for="cat in categoriesForType(item.after.type)"
                  :key="cat.key"
                  class="cat-chip"
                  :class="{ active: item.after.categoryKey === cat.key }"
                  @tap="pickCategory(item, cat)"
                >
                  <CategoryIcon
                    :category-key="cat.key"
                    :parent-key="cat.parentKey || ''"
                    :icon-name="cat.iconName || ''"
                    :icon-url="cat.iconUrl || ''"
                    :type="item.after.type || 'EXPENSE'"
                    :size="34"
                    radius="50%"
                  />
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
                <view class="draft-stat-flags">
                  <view
                    v-if="item.after.type !== 'INCOME'"
                    class="draft-flag-chip"
                    :class="{
                      active: item.after.excludeFromBudget || item.after.excludeFromSummary,
                      locked: item.after.excludeFromSummary,
                    }"
                    @tap="toggleUpdateExcludeBudget(item.after)"
                  >
                    <text>{{ item.after.excludeFromBudget || item.after.excludeFromSummary ? "✓ " : "" }}不计预算</text>
                  </view>
                  <view
                    class="draft-flag-chip"
                    :class="{ active: item.after.excludeFromSummary }"
                    @tap="toggleUpdateExcludeSummary(item.after)"
                  >
                    <text>{{ item.after.excludeFromSummary ? "✓ " : "" }}不计收支</text>
                  </view>
                </view>
              </view>
            </view>
          </view>
        </scroll-view>
      </view>

      <view class="ai-disclaimer-inline">
        <text class="ai-disclaimer-text">请核对变更内容后确认更新记录</text>
      </view>

      <view class="sheet-footer">
        <button class="sheet-btn secondary compact-cancel" @tap="handleClose">取消</button>
        <button class="sheet-btn primary" :loading="saving" :disabled="!proposals.length || saving" @tap="confirmApply">
          确认修改（{{ proposals.length }}条）
        </button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import CategoryIcon from "@/components/CategoryIcon/CategoryIcon.vue";
import { getCategoryVisual } from "@/utils/icons.js";
import { formatMoney } from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  transcript: { type: String, default: "" },
  summary: { type: String, default: "" },
  initialProposals: { type: Array, default: () => [] },
  todayISO: { type: String, required: true },
  expenseCategories: { type: Array, default: () => [] },
  incomeCategories: { type: Array, default: () => [] },
  expenseGroups: { type: Array, default: () => [] },
  incomeGroups: { type: Array, default: () => [] },
  paymentMethods: { type: Array, default: () => [] },
});

const emit = defineEmits(["close", "saved"]);

const proposals = ref([]);
const activeCatIdx = ref(-1);
const editingAmountIdx = ref(-1);
const saving = ref(false);

const categoriesForType = (type) => (type === "INCOME" ? props.incomeCategories : props.expenseCategories);
const allCategoriesFlat = computed(() => [
  ...props.expenseCategories,
  ...props.incomeCategories,
  ...props.expenseGroups,
  ...props.incomeGroups,
]);
const catVisual = (key) =>
  getCategoryVisual(key, [
    ...props.expenseCategories,
    ...props.incomeCategories,
    ...props.expenseGroups,
    ...props.incomeGroups,
  ]);
const paymentIndex = (method) => {
  const idx = props.paymentMethods.indexOf(method);
  return idx >= 0 ? idx : 0;
};

watch(
  () => props.visible,
  (val) => {
    if (!val) {
      activeCatIdx.value = -1;
      editingAmountIdx.value = -1;
      return;
    }
    proposals.value = (props.initialProposals || []).map((u) => ({
      ...u,
      before: { ...u.before },
      after: { ...u.after },
    }));
    activeCatIdx.value = -1;
    editingAmountIdx.value = -1;
  },
  { immediate: true }
);

const formatDiffLines = (item) => {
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
  if (Boolean(b.excludeFromSummary) !== Boolean(a.excludeFromSummary)) {
    lines.push(`收支统计：${b.excludeFromSummary ? "不计入" : "计入"} → ${a.excludeFromSummary ? "不计入" : "计入"}`);
  } else if (Boolean(b.excludeFromBudget) !== Boolean(a.excludeFromBudget)) {
    lines.push(`预算统计：${b.excludeFromBudget ? "不计入" : "计入"} → ${a.excludeFromBudget ? "不计入" : "计入"}`);
  }
  return lines;
};

const toggleUpdateExcludeBudget = (after) => {
  if (after.type === "INCOME" || after.excludeFromSummary) return;
  after.excludeFromBudget = !after.excludeFromBudget;
};

const toggleUpdateExcludeSummary = (after) => {
  const next = !after.excludeFromSummary;
  after.excludeFromSummary = next;
  if (next && after.type !== "INCOME") {
    after.excludeFromBudget = true;
  }
};

const toggleCatPicker = (idx) => {
  activeCatIdx.value = activeCatIdx.value === idx ? -1 : idx;
};

const pickCategory = (item, cat) => {
  item.after.categoryKey = cat.key;
  item.after.categoryName = cat.name;
  item.after.categoryEmoji = cat.emoji;
  activeCatIdx.value = -1;
};

const removeProposal = (idx) => {
  editingAmountIdx.value = -1;
  proposals.value.splice(idx, 1);
  if (!proposals.value.length) handleClose();
};

const handleClose = () => {
  activeCatIdx.value = -1;
  editingAmountIdx.value = -1;
  emit("close");
};

const confirmApply = async () => {
  if (saving.value || !proposals.value.length) return;
  for (const item of proposals.value) {
    const amt = Number(item.after.amount);
    if (!Number.isFinite(amt) || amt <= 0) {
      uni.showToast({ title: "修改后的金额必须大于 0", icon: "none" });
      return;
    }
  }
  saving.value = true;
  try {
    let lastDateStr = "";
    for (const item of proposals.value) {
      const a = item.after;
      await api.ledger.update(item.entryId, {
        type: a.type,
        amount: Number(Number(a.amount).toFixed(2)),
        categoryKey: a.categoryKey,
        categoryName: a.categoryName,
        categoryEmoji: a.categoryEmoji,
        title: (a.title || a.categoryName || "").trim(),
        note: (a.note || "").trim(),
        entryDate: a.entryDate || props.todayISO,
        paymentMethod: a.paymentMethod || "微信支付",
        sourceType: a.sourceType || "VOICE",
        rawInput: a.rawInput || "",
        walletId: a.type === "INCOME" ? null : (a.walletId ?? null),
        excludeFromSummary: Boolean(a.excludeFromSummary),
        excludeFromBudget: a.type === "INCOME" ? false : Boolean(a.excludeFromBudget || a.excludeFromSummary),
      });
      lastDateStr = a.entryDate || lastDateStr;
    }
    const count = proposals.value.length;
    uni.showToast({ title: `已更新 ${count} 条记录`, icon: "success" });
    emit("saved", { lastDateStr });
  } catch (_) {
  } finally {
    saving.value = false;
  }
};
</script>

<style lang="scss" scoped>
.transcript-box {
  flex-shrink: 0;
  margin: 14rpx 28rpx 0;
  padding: 14rpx 18rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  font-size: 24rpx;
  line-height: 1.45;
  color: var(--theme-text-sub, #4b6884);
  max-height: 120rpx;
  overflow-y: auto;
}
.transcript-label {
  font-weight: 700;
  color: var(--theme-text-main, #5a7c9a);
}
.draft-card {
  background: var(--theme-surface-soft, #f8fafc);
  border-radius: 22rpx;
  padding: 20rpx;
  margin-bottom: 20rpx;
  border: 1rpx solid var(--theme-divider, rgba(255, 107, 157, 0.25));
}
.draft-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16rpx;
}
.draft-remove {
  font-size: 24rpx;
  color: #ef4444;
}
.update-origin-tag {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-inc-color, #3a7577);
  background: rgba(16, 185, 129, 0.14);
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
  background: var(--theme-badge-bg, #fff0f6);
  border: 1rpx solid var(--theme-divider, rgba(255, 107, 157, 0.3));
  color: var(--theme-badge-text, #c2255c);
  font-size: 22rpx;
  font-weight: 700;
}
.draft-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14rpx;
  margin-bottom: 14rpx;
}
.draft-cat-pill {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 12rpx 20rpx;
  border-radius: 16rpx;
  background: var(--theme-input-bg, #fff);
  border: 1rpx solid var(--theme-input-border, #dce7f0);
  font-size: 26rpx;
  line-height: 1;
  color: var(--theme-text-main, #334e68);
  font-weight: 600;
}
.draft-amount-box {
  display: flex;
  align-items: center;
  background: var(--theme-input-bg, #fff);
  border: 1rpx solid var(--theme-input-border, #dce7f0);
  border-radius: 16rpx;
  padding: 8rpx 16rpx;
  width: 220rpx;
  min-height: 60rpx;
  box-sizing: border-box;
}
.draft-amount-box.editing {
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.currency {
  font-size: 28rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #ff6b9d);
  margin-right: 6rpx;
}
.draft-amount-input {
  flex: 1;
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #334e68);
  text-align: right;
}
.draft-amount-display {
  flex: 1;
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #334e68);
  text-align: right;
  line-height: 44rpx;
}
.inline-cat-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
  margin-bottom: 14rpx;
}
.cat-chip {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 10rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #fff);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  font-size: 22rpx;
  line-height: 1;
  color: var(--theme-text-sub, #4b6884);
}
.cat-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #ff5c8d);
  font-weight: 600;
}
.draft-fields {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}
.draft-input,
.draft-note-input {
  background: var(--theme-input-bg, #fff);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  border-radius: 14rpx;
  padding: 0 18rpx;
  height: 72rpx;
  font-size: 26rpx;
  color: var(--theme-text-main, #334e68);
}
.draft-sub-row {
  display: flex;
  gap: 12rpx;
}
.draft-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 10rpx 18rpx;
  background: var(--theme-card-solid, #fff);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  border-radius: 14rpx;
  font-size: 22rpx;
  line-height: 1;
  color: var(--theme-text-sub, #5a7c9a);
}
.draft-pill.changed {
  background: var(--theme-badge-bg, #fff0f6);
  border: 1rpx solid var(--theme-accent-solid, #ff9eb5);
  color: var(--theme-badge-text, #c2255c);
}
.ai-disclaimer-inline {
  flex-shrink: 0;
  padding: 10rpx 28rpx 6rpx;
  text-align: center;
  background: var(--theme-card-solid, #fff);
}
.ai-disclaimer-text {
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.5;
}
.draft-stat-flags {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
  margin-top: 6rpx;
}
.draft-flag-chip {
  display: inline-flex;
  align-items: center;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, rgba(148, 163, 184, 0.14));
  border: 1rpx solid var(--theme-divider, rgba(148, 163, 184, 0.24));
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 22rpx;
  font-weight: 600;
}
.draft-flag-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #d64580);
  font-weight: 700;
}
.draft-flag-chip.locked {
  opacity: 0.72;
}
</style>
