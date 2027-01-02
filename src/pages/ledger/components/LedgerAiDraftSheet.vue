<template>
  <view v-if="visible" class="modal-mask ledger-sheet-root">
    <view class="modal-backdrop" @tap="handleClose"></view>
    <view class="modal-sheet tall-sheet">
      <view class="sheet-header">
        <view>
          <view class="sheet-title-row">
            <AppIcon name="sparkles" color="#ff6b9d" :size="34" />
            <text class="sheet-title">速记草稿确认</text>
          </view>
          <text class="sheet-sub">{{ localSummary }}</text>
        </view>
        <text class="sheet-close" @tap="handleClose">✕</text>
      </view>
      <view v-if="localTranscript" class="transcript-box">
        <text class="transcript-label">识别原话：</text>
        <text class="transcript-text">{{ localTranscript }}</text>
      </view>

      <!-- 防记错账本提示条 -->
      <view class="target-book-bar" :class="{ shared: targetBook && !targetBook.personal }">
        <view class="target-book-main">
          <text class="target-book-label">将记入：</text>
          <BookAvatar :book="targetBook" :size="36" :icon-size="22" radius="10rpx" />
          <text class="target-book-name">{{ targetBook?.name || "个人账本" }}</text>
          <text class="target-book-tag">{{ targetBook?.personal ? "私密" : "共享" }}</text>
        </view>
        <view v-if="books.length > 1" class="target-book-switch" @tap="bookPickerOpen = !bookPickerOpen">
          <text>{{ bookPickerOpen ? "收起" : "切换账本" }}</text>
          <text v-if="!bookPickerOpen" class="iconfont icon-a-icon-down switch-caret"></text>
        </view>
      </view>
      <view v-if="bookPickerOpen && books.length > 1" class="target-book-options">
        <view
          v-for="b in books"
          :key="b.id"
          class="target-book-chip"
          :class="{ active: String(targetBookId) === String(b.id) }"
          @tap="pickTargetBook(b.id)"
        >
          <BookAvatar
            :book="b"
            :size="32"
            :icon-size="20"
            radius="8rpx"
            :icon-color="String(targetBookId) === String(b.id) ? '#ff6b9d' : ''"
          />
          <text>{{ b.name }}</text>
        </view>
      </view>

      <view class="sheet-body-wrap">
        <scroll-view class="sheet-body-scroll" scroll-y @scroll="finishEditAmount">
          <view class="sheet-body-inner">
            <view v-for="(draft, idx) in drafts" :key="idx" class="draft-card">
              <view class="draft-head">
                <view class="draft-type-switch">
                  <text class="mini-seg" :class="{ active: draft.type === 'EXPENSE' }" @tap="switchType(draft, 'EXPENSE')">支出</text>
                  <text class="mini-seg income" :class="{ active: draft.type === 'INCOME' }" @tap="switchType(draft, 'INCOME')">收入</text>
                </view>
                <text class="draft-remove" @tap="removeDraft(idx)">删除</text>
              </view>

              <view class="draft-row">
                <view class="draft-cat-pill" @tap="toggleCatPicker(idx)">
                  <CategoryIcon
                    :category-key="draft.categoryKey"
                    :type="draft.type || 'EXPENSE'"
                    :categories="allCategoriesFlat"
                    :size="38"
                    radius="50%"
                  />
                  <text>{{ draft.categoryName }}</text>
                  <text class="iconfont icon-a-icon-down pill-caret"></text>
                </view>
                <view class="draft-amount-box" :class="{ editing: editingAmountIdx === idx }" @tap.stop="editingAmountIdx = idx">
                  <text class="currency">¥</text>
                  <input
                    v-if="editingAmountIdx === idx"
                    v-model="draft.amount"
                    type="digit"
                    :focus="true"
                    class="draft-amount-input"
                    placeholder="0.00"
                    @blur="finishEditAmount"
                    @confirm="finishEditAmount"
                  />
                  <text v-else class="draft-amount-display" :class="{ empty: !draft.amount }">
                    {{ draft.amount || "0.00" }}
                  </text>
                </view>
              </view>

              <view v-if="activeCatIdx === idx" class="inline-cat-grid">
                <view
                  v-for="cat in categoriesForType(draft.type)"
                  :key="cat.key"
                  class="cat-chip"
                  :class="{ active: draft.categoryKey === cat.key }"
                  @tap="pickCategory(draft, cat)"
                >
                  <CategoryIcon
                    :category-key="cat.key"
                    :parent-key="cat.parentKey || ''"
                    :icon-name="cat.iconName || ''"
                    :icon-url="cat.iconUrl || ''"
                    :type="draft.type || 'EXPENSE'"
                    :size="34"
                    radius="50%"
                  />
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
                  <picker
                    v-if="draft.type === 'EXPENSE' && availableWallets.length"
                    mode="selector"
                    :range="walletPickerLabels"
                    :value="walletPickerIndex(draft.walletId)"
                    @change="onPickDraftWallet(draft, $event)"
                  >
                    <view class="draft-pill" :class="{ 'wallet-active': Boolean(draft.walletId) }">
                      <AppIcon name="wallet-purse" :color="draft.walletId ? '#d64580' : '#5a7c9a'" :size="26" :stroke-width="1.9" />
                      <text>{{ draftWalletLabel(draft) }}</text>
                      <text class="iconfont icon-a-icon-down pill-caret"></text>
                    </view>
                  </picker>
                  <picker
                    v-if="draft.type === 'EXPENSE' && draftWalletCategories(draft).length"
                    mode="selector"
                    :range="draftWalletCategoryLabels(draft)"
                    :value="draftWalletCategoryIndex(draft)"
                    @change="onPickDraftWalletCategory(draft, $event)"
                  >
                    <view class="draft-pill" :class="{ 'wallet-active': Boolean(draft.walletCategoryId) }">
                      <AppIcon name="tag" :color="draft.walletCategoryId ? '#d64580' : '#5a7c9a'" :size="22" />
                      <text>{{ draftWalletCategoryLabel(draft) }}</text>
                      <text class="iconfont icon-a-icon-down pill-caret"></text>
                    </view>
                  </picker>
                </view>
                <input v-model="draft.note" class="draft-note-input" placeholder="备注（可选）" />
                <view class="draft-stat-flags">
                  <view
                    v-if="draft.type === 'EXPENSE'"
                    class="draft-flag-chip"
                    :class="{
                      active: draft.excludeFromBudget || draft.excludeFromSummary,
                      locked: draft.excludeFromSummary,
                    }"
                    @tap="toggleDraftExcludeBudget(draft)"
                  >
                    <text>{{ draft.excludeFromBudget || draft.excludeFromSummary ? "✓ " : "" }}不计预算</text>
                  </view>
                  <view
                    class="draft-flag-chip"
                    :class="{ active: draft.excludeFromSummary }"
                    @tap="toggleDraftExcludeSummary(draft)"
                  >
                    <text>{{ draft.excludeFromSummary ? "✓ " : "" }}不计收支</text>
                  </view>
                </view>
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
                @touchstart.prevent="$emit('voice-append-start')"
                @touchend.prevent="$emit('voice-end')"
                @touchcancel.prevent="$emit('voice-cancel')"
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
        <button class="sheet-btn secondary compact-cancel" @tap="handleClose">取消</button>
        <button class="sheet-btn primary" :loading="saving" :disabled="!drafts.length || saving" @tap="confirmSave">
          确认记入（{{ drafts.length }}笔）
        </button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import BookAvatar from "@/components/BookAvatar/BookAvatar.vue";
import CategoryIcon from "@/components/CategoryIcon/CategoryIcon.vue";
import { getBookVisual, getCategoryVisual } from "@/utils/icons.js";
import { DEFAULT_EXPENSE_CATEGORIES, formatDateISO, formatMoney, resolveActiveLedgerBook } from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  transcript: { type: String, default: "" },
  summary: { type: String, default: "" },
  initialDrafts: { type: Array, default: () => [] },
  books: { type: Array, default: () => [] },
  activeBookId: { type: [Number, String], default: null },
  todayISO: { type: String, required: true },
  expenseCategories: { type: Array, default: () => [] },
  incomeCategories: { type: Array, default: () => [] },
  expenseGroups: { type: Array, default: () => [] },
  incomeGroups: { type: Array, default: () => [] },
  paymentMethods: { type: Array, default: () => [] },
  wallets: { type: Array, default: () => [] },
  walletPrivacyHidden: { type: Boolean, default: false },
});

const emit = defineEmits(["close", "saved", "voice-append-start", "voice-end", "voice-cancel"]);

const drafts = ref([]);
const localTranscript = ref("");
const localSummary = ref("");
const activeCatIdx = ref(-1);
const editingAmountIdx = ref(-1);
const saving = ref(false);
const targetBookId = ref(null);
const bookPickerOpen = ref(false);
const localWallets = ref([]);

const availableWallets = computed(() => {
  const list = String(targetBookId.value ?? props.activeBookId) === String(props.activeBookId)
    ? (props.wallets || [])
    : localWallets.value;
  return list.filter((w) => w && !w.archived);
});
const walletPickerLabels = computed(() => [
  "不从荷包支取",
  ...availableWallets.value.map((w) =>
    props.walletPrivacyHidden ? w.name : `${w.name}（剩 ¥${formatMoney(w.balance)}）`
  ),
]);
const walletPickerIndex = (walletId) => {
  if (!walletId) return 0;
  const idx = availableWallets.value.findIndex((w) => String(w.id) === String(walletId));
  return idx >= 0 ? idx + 1 : 0;
};
const draftWalletLabel = (draft) => {
  if (!draft?.walletId) return "不用荷包";
  const hit = availableWallets.value.find((w) => String(w.id) === String(draft.walletId));
  return hit ? `${hit.name}支付` : (draft.walletName ? `${draft.walletName}支付` : "不用荷包");
};
const onPickDraftWallet = (draft, e) => {
  const idx = Number(e?.detail?.value || 0);
  if (idx <= 0) {
    draft.walletId = null;
    draft.walletName = null;
    draft.walletCategoryId = null;
    draft.walletCategoryName = null;
  } else {
    const w = availableWallets.value[idx - 1];
    if (String(draft.walletId) !== String(w?.id)) {
      draft.walletCategoryId = null;
      draft.walletCategoryName = null;
    }
    draft.walletId = w ? w.id : null;
    draft.walletName = w ? w.name : null;
  }
};
const draftWalletCategories = (draft) => {
  if (!draft?.walletId) return [];
  const w = availableWallets.value.find((item) => String(item.id) === String(draft.walletId));
  return Array.isArray(w?.categories) ? w.categories : [];
};
const draftWalletCategoryLabels = (draft) => [
  "不选荷包分类",
  ...draftWalletCategories(draft).map((c) => c.name),
];
const draftWalletCategoryIndex = (draft) => {
  if (!draft?.walletCategoryId) return 0;
  const idx = draftWalletCategories(draft).findIndex((c) => String(c.id) === String(draft.walletCategoryId));
  return idx >= 0 ? idx + 1 : 0;
};
const draftWalletCategoryLabel = (draft) => {
  if (!draft?.walletCategoryId) return "荷包分类";
  const hit = draftWalletCategories(draft).find((c) => String(c.id) === String(draft.walletCategoryId));
  return hit ? hit.name : (draft.walletCategoryName || "荷包分类");
};
const onPickDraftWalletCategory = (draft, e) => {
  const idx = Number(e?.detail?.value || 0);
  if (idx <= 0) {
    draft.walletCategoryId = null;
    draft.walletCategoryName = null;
  } else {
    const cat = draftWalletCategories(draft)[idx - 1];
    draft.walletCategoryId = cat ? cat.id : null;
    draft.walletCategoryName = cat ? cat.name : null;
  }
};

const targetBook = computed(() =>
  resolveActiveLedgerBook(props.books, targetBookId.value ?? props.activeBookId)
);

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
const bookVisual = (b) => getBookVisual(b?.icon, b?.personal !== false);
const paymentIndex = (method) => {
  const idx = props.paymentMethods.indexOf(method);
  return idx >= 0 ? idx : 0;
};

const recomputeSummary = () => {
  const total = drafts.value.reduce((s, d) => s + (Number(d.amount) || 0), 0);
  localSummary.value = `共 ${drafts.value.length} 笔草稿，合计 ¥${formatMoney(total)}`;
};

watch(
  () => props.visible,
  (val) => {
    if (!val) {
      activeCatIdx.value = -1;
      editingAmountIdx.value = -1;
      bookPickerOpen.value = false;
      return;
    }
    drafts.value = (props.initialDrafts || []).map((item) => ({
      ...item,
      excludeFromSummary: Boolean(item.excludeFromSummary),
      excludeFromBudget: item.type === "INCOME" ? false : Boolean(item.excludeFromBudget || item.excludeFromSummary),
    }));
    localTranscript.value = props.transcript || "";
    localSummary.value = props.summary || `共识别 ${drafts.value.length} 笔`;
    activeCatIdx.value = -1;
    editingAmountIdx.value = -1;
    targetBookId.value = props.activeBookId;
    localWallets.value = [...(props.wallets || [])];
    bookPickerOpen.value = false;
  },
  { immediate: true }
);

const appendDrafts = (normalized, extraTranscript = "") => {
  drafts.value.push(...normalized.map((item) => ({ ...item })));
  if (extraTranscript) {
    localTranscript.value = localTranscript.value
      ? `${localTranscript.value}；${extraTranscript}`
      : extraTranscript;
  }
  recomputeSummary();
};

defineExpose({ appendDrafts });

const handleClose = () => {
  activeCatIdx.value = -1;
  editingAmountIdx.value = -1;
  bookPickerOpen.value = false;
  emit("close");
};

const pickTargetBook = async (bookId) => {
  targetBookId.value = bookId;
  bookPickerOpen.value = false;
  drafts.value.forEach((d) => {
    d.walletId = null;
    d.walletName = null;
    d.walletCategoryId = null;
    d.walletCategoryName = null;
  });
  if (String(bookId) === String(props.activeBookId)) {
    localWallets.value = [...(props.wallets || [])];
    return;
  }
  try {
    const res = await api.ledger.wallets({ bookId });
    localWallets.value = res?.wallets || [];
  } catch (_) {
    localWallets.value = [];
  }
};

const switchType = (draft, nextType) => {
  if (draft.type === nextType) return;
  draft.type = nextType;
  if (nextType === "INCOME") {
    draft.walletId = null;
    draft.walletName = null;
    draft.walletCategoryId = null;
    draft.walletCategoryName = null;
    draft.excludeFromBudget = false;
  } else if (draft.excludeFromSummary) {
    draft.excludeFromBudget = true;
  }
  const fallback = categoriesForType(nextType)[0];
  if (fallback) {
    draft.categoryKey = fallback.key;
    draft.categoryName = fallback.name;
    draft.categoryEmoji = fallback.emoji;
  }
};

const toggleDraftExcludeBudget = (draft) => {
  if (draft.type !== "EXPENSE" || draft.excludeFromSummary) return;
  draft.excludeFromBudget = !draft.excludeFromBudget;
};

const toggleDraftExcludeSummary = (draft) => {
  const next = !draft.excludeFromSummary;
  draft.excludeFromSummary = next;
  if (next && draft.type === "EXPENSE") {
    draft.excludeFromBudget = true;
  }
};

const toggleCatPicker = (idx) => {
  activeCatIdx.value = activeCatIdx.value === idx ? -1 : idx;
};

const pickCategory = (draft, cat) => {
  draft.categoryKey = cat.key;
  draft.categoryName = cat.name;
  draft.categoryEmoji = cat.emoji;
  activeCatIdx.value = -1;
};

const removeDraft = (idx) => {
  editingAmountIdx.value = -1;
  drafts.value.splice(idx, 1);
  if (!drafts.value.length) handleClose();
  else recomputeSummary();
};

const finishEditAmount = () => {
  if (editingAmountIdx.value !== -1) {
    editingAmountIdx.value = -1;
    recomputeSummary();
  }
};

const appendEmptyDraft = () => {
  const first = props.expenseCategories[0] || DEFAULT_EXPENSE_CATEGORIES[0];
  drafts.value.push({
    type: "EXPENSE",
    amount: "",
    categoryKey: first.key,
    categoryName: first.name,
    categoryEmoji: first.emoji,
    title: "",
    note: "",
    entryDate: formatDateISO(new Date()) || props.todayISO,
    paymentMethod: "微信支付",
    sourceType: "MANUAL",
    rawInput: "",
    excludeFromBudget: false,
    excludeFromSummary: false,
  });
  recomputeSummary();
};

const confirmSave = async () => {
  if (saving.value || !drafts.value.length) return;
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
      entryDate: item.entryDate || formatDateISO(new Date()) || props.todayISO,
      paymentMethod: item.paymentMethod || "微信支付",
      sourceType: item.sourceType || "TEXT",
      rawInput: item.rawInput || localTranscript.value,
      walletId: item.type === "EXPENSE" ? (item.walletId ?? null) : null,
      walletCategoryId:
        item.type === "EXPENSE" && item.walletId != null
          ? (item.walletCategoryId ?? null)
          : null,
      excludeFromSummary: Boolean(item.excludeFromSummary),
      excludeFromBudget:
        item.type === "EXPENSE"
          ? Boolean(item.excludeFromBudget || item.excludeFromSummary)
          : false,
    });
  }
  const resolvedTargetId = targetBookId.value ?? props.activeBookId;
  saving.value = true;
  try {
    const saved = await api.ledger.createBatch(payload, resolvedTargetId);
    const clearedNoSpend = Array.isArray(saved) && saved.some((e) => Boolean(e?.clearedNoSpendCheckin));
    emit("saved", {
      targetBookId: resolvedTargetId,
      firstDate: payload[0].entryDate,
      savedCount: payload.length,
      clearedNoSpend,
    });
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
.target-book-bar {
  flex-shrink: 0;
  margin: 14rpx 28rpx 0;
  padding: 14rpx 20rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f2f7fb);
  border: 1rpx solid var(--theme-input-border, #dde9f3);
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12rpx;
}
.target-book-bar.shared {
  background: var(--theme-pill-bg, #eef8f6);
  border-color: var(--theme-divider, #bfe4dd);
}
.target-book-main {
  display: flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
  flex: 1;
}
.target-book-label {
  font-size: 23rpx;
  color: var(--theme-text-muted, #64748b);
  flex-shrink: 0;
}
.target-book-name {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.target-book-tag {
  font-size: 19rpx;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, rgba(78, 133, 135, 0.14));
  color: var(--theme-badge-text, #3a7577);
  font-weight: 700;
  flex-shrink: 0;
}
.target-book-switch {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  font-size: 23rpx;
  color: var(--theme-accent-solid, #ff6b9d);
  font-weight: 700;
  flex-shrink: 0;
}
.switch-caret {
  font-size: 20rpx;
}
.target-book-options {
  flex-shrink: 0;
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
  padding: 12rpx 28rpx 0;
}
.target-book-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f4f7fa);
  border: 1rpx solid var(--theme-input-border, #dce7f0);
  font-size: 23rpx;
  color: var(--theme-text-sub, #4b6884);
}
.target-book-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #d64580);
  font-weight: 700;
}
.draft-card {
  background: var(--theme-surface-soft, #f8fafc);
  border-radius: 22rpx;
  padding: 20rpx;
  margin-bottom: 20rpx;
  border: 1rpx solid var(--theme-divider, #e6eef5);
}
.draft-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16rpx;
}
.draft-type-switch {
  display: flex;
  gap: 10rpx;
}
.mini-seg {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  background: var(--theme-card-solid, #e9f0f6);
  color: var(--theme-text-sub, #5a7c9a);
  border: 1rpx solid var(--theme-divider, transparent);
}
.mini-seg.active {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #fff);
  border-color: transparent;
  font-weight: 700;
}
.mini-seg.income.active {
  background: var(--theme-inc-color, #1f9d6b);
  color: #fff;
}
.draft-remove {
  font-size: 24rpx;
  color: #ef4444;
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
.draft-amount-display.empty {
  color: var(--theme-text-muted, #b0c0cf);
  font-weight: 600;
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
  flex-wrap: wrap;
  gap: 10rpx;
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
.draft-pill.wallet-active {
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  border-color: var(--theme-accent-solid, rgba(255, 107, 157, 0.42));
  font-weight: 700;
}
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
  background: var(--theme-surface-soft, #f4f7fb);
  border: 1rpx dashed var(--theme-input-border, #bfd0e0);
  color: var(--theme-text-sub, #4b6884);
  font-size: 25rpx;
  font-weight: 700;
}
.draft-append-btn.voice {
  background: var(--theme-badge-bg, #fff2f7);
  border-color: var(--theme-accent-solid, #ff9eb5);
  color: var(--theme-badge-text, #d64580);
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
