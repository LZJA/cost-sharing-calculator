<template>
  <view v-if="visible" class="modal-mask ledger-sheet-root">
    <view class="modal-backdrop" @tap="handleClose"></view>
    <view class="modal-sheet tall-sheet">
      <view class="sheet-header">
        <text class="sheet-title">{{ editingEntryId ? (editingReadOnly ? "查看记账记录" : "编辑记账记录") : "手动记一笔" }}</text>
        <view class="sheet-header-right">
          <view
            v-if="editingEntryId && !editingReadOnly"
            class="header-exclude-pill"
            :class="{ active: form.excludeFromSummary || (form.type === 'EXPENSE' && form.excludeFromBudget) }"
            @tap="emitOpenExclude"
          >
            <text>{{ excludePillLabel }}</text>
            <text class="header-exclude-caret">▾</text>
          </view>
          <text class="sheet-close" @tap="handleClose">✕</text>
        </view>
      </view>

      <!-- 新增时显示目标账本防记错条；编辑他人记录时显示只读提示 -->
      <view v-if="!editingEntryId" class="target-book-bar" :class="{ shared: targetBook && !targetBook.personal }">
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
      <view v-if="!editingEntryId && bookPickerOpen && books.length > 1" class="target-book-options">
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
      <view v-if="editingEntryId && editingReadOnly" class="readonly-banner">
        <AppIcon name="lock" color="#5a7c9a" :size="26" />
        <text>该笔记录由「{{ entry?.recorderName || "同伴" }}」记入，仅记账人本人或账本创建者可修改或删除</text>
      </view>

      <view class="sheet-body-wrap">
        <scroll-view class="sheet-body-scroll" scroll-y @scroll="editingAmount = false">
          <view class="sheet-body-inner" :class="{ 'is-readonly': editingReadOnly }">
            <view class="manual-type-tabs">
              <view
                class="manual-type-tab"
                :class="{ active: form.type === 'EXPENSE' }"
                @tap="!editingReadOnly && switchType('EXPENSE')"
              >支出</view>
              <view
                class="manual-type-tab income"
                :class="{ active: form.type === 'INCOME' }"
                @tap="!editingReadOnly && switchType('INCOME')"
              >收入</view>
            </view>

            <view class="manual-amount-card" @tap="!editingReadOnly && (editingAmount = true)">
              <text class="manual-currency">¥</text>
              <input
                v-if="editingAmount && !editingReadOnly"
                v-model="form.amount"
                type="digit"
                :focus="true"
                :cursor-spacing="24"
                class="manual-amount-input"
                placeholder="0.00"
                @blur="editingAmount = false"
                @confirm="editingAmount = false"
              />
              <text v-else class="manual-amount-display" :class="{ empty: !form.amount }">
                {{ form.amount || "0.00" }}
              </text>
            </view>

            <view class="section-label-row">
              <view class="section-label-left">
                <text class="section-label">选择分类</text>
                <text class="selected-cat-crumb">{{ categoryBreadcrumb }}</text>
              </view>
              <text
                v-if="!editingReadOnly"
                class="section-action-link"
                @tap="$emit('open-custom-cat', { type: form.type, parentKey: '', level: 'GROUP' })"
              >+ 新增大类</text>
            </view>
            <!-- 常用类目快捷置顶行 -->
            <view v-if="frequentCategories.length && !editingReadOnly" class="freq-cat-bar">
              <text class="freq-cat-tag">常用</text>
              <scroll-view class="freq-cat-scroll" scroll-x :show-scrollbar="false">
                <view class="freq-cat-row">
                  <view
                    v-for="fc in frequentCategories"
                    :key="fc.key"
                    class="freq-cat-chip"
                    :class="{ active: form.categoryKey === fc.key }"
                    @tap="pickFrequentCategory(fc)"
                  >
                    <CategoryIcon
                      :category-key="fc.key"
                      :parent-key="fc.parentKey || ''"
                      :icon-name="fc.iconName || ''"
                      :color="fc.color || ''"
                      :bg-color="fc.bgColor || ''"
                      :icon-url="fc.iconUrl || ''"
                      :size="30"
                      :icon-size="18"
                      radius="50%"
                    />
                    <text>{{ fc.name }}</text>
                  </view>
                </view>
              </scroll-view>
            </view>
            <!-- 一级大类网格 -->
            <view class="cat-grid">
              <view
                v-for="grp in categoryTree"
                :key="grp.key"
                class="cat-tile"
                :class="{ active: parentKey === grp.key }"
                @tap="!editingReadOnly && selectGroup(grp)"
              >
                <CategoryIcon
                  :category-key="grp.key"
                  :icon-name="grp.iconName || ''"
                  :color="grp.color || ''"
                  :bg-color="grp.bgColor || ''"
                  :icon-url="grp.iconUrl || ''"
                  :size="76"
                  :icon-size="36"
                  radius="50%"
                />
                <text class="cat-tile-name">{{ grp.name }}</text>
              </view>
            </view>
            <!-- 二级细分类目胶囊区 -->
            <view v-if="activeGroup" class="sub-cat-panel">
              <view class="sub-cat-panel-head">
                <text class="sub-cat-panel-title">「{{ activeGroup.name }}」二级细分类目</text>
                <text
                  v-if="!editingReadOnly"
                  class="sub-cat-add-link"
                  @tap="$emit('open-custom-cat', { type: form.type, parentKey: activeGroup.key, level: 'CATEGORY' })"
                >+ 新增子类</text>
              </view>
              <view v-if="activeGroup.children?.length" class="sub-cat-chips">
                <view
                  v-for="sub in activeGroup.children"
                  :key="sub.key"
                  class="sub-cat-chip"
                  :class="{ active: form.categoryKey === sub.key }"
                  @tap="!editingReadOnly && selectCategory(sub)"
                >
                  <CategoryIcon
                    :category-key="sub.key"
                    :parent-key="sub.parentKey || ''"
                    :icon-name="sub.iconName || ''"
                    :color="sub.color || ''"
                    :bg-color="sub.bgColor || ''"
                    :icon-url="sub.iconUrl || ''"
                    :size="36"
                    :icon-size="20"
                    radius="50%"
                  />
                  <text>{{ sub.name }}</text>
                </view>
              </view>
              <view v-else class="sub-cat-empty-wrap">
                <view
                  class="sub-cat-chip"
                  :class="{ active: form.categoryKey === activeGroup.key }"
                  @tap="!editingReadOnly && selectCategory({ key: activeGroup.key, name: activeGroup.name, emoji: activeGroup.emoji || '🏷️', parentKey: activeGroup.key })"
                >
                  <CategoryIcon
                    :category-key="activeGroup.key"
                    :icon-name="activeGroup.iconName || ''"
                    :icon-url="activeGroup.iconUrl || ''"
                    :size="36"
                    radius="50%"
                  />
                  <text>{{ activeGroup.name }}（直接记入）</text>
                </view>
                <text class="sub-cat-empty-tip">可点右上角「+ 新增子类」继续细分</text>
              </view>
            </view>

            <view class="form-row">
              <text class="form-row-label">事项标题</text>
              <input v-model="form.title" :disabled="editingReadOnly" :cursor-spacing="24" class="form-row-input" placeholder="例如：午饭、打车、交电费" />
            </view>
            <view class="form-row">
              <text class="form-row-label">记账日期</text>
              <picker mode="date" :disabled="editingReadOnly" :value="form.entryDate" @change="(e) => (form.entryDate = e.detail.value)">
                <view class="form-row-picker">
                  <text>{{ form.entryDate }}</text>
                  <text v-if="!editingReadOnly" class="iconfont icon-a-icon-down picker-caret"></text>
                </view>
              </picker>
            </view>
            <view v-if="form.type === 'EXPENSE' && availableWallets.length" class="form-row">
              <view class="wallet-field-head">
                <text class="form-row-label" style="margin-bottom:0">从攒钱荷包支取</text>
                <text v-if="selectedWallet" class="wallet-field-tip">将自动扣减荷包余额</text>
              </view>
              <view class="pay-chips">
                <view
                  class="wallet-opt-chip"
                  :class="{ active: !form.walletId }"
                  @tap="!editingReadOnly && selectWallet(null)"
                >
                  <text>不使用</text>
                </view>
                <view
                  v-for="w in availableWallets"
                  :key="w.id"
                  class="wallet-opt-chip"
                  :class="{ active: String(form.walletId) === String(w.id) }"
                  @tap="!editingReadOnly && selectWallet(w)"
                >
                  <AppIcon
                    :name="walletVisual(w).icon"
                    :color="String(form.walletId) === String(w.id) ? '#ffffff' : walletVisual(w).color"
                    :size="26"
                    :stroke-width="1.9"
                  />
                  <text>{{ w.name }}</text>
                  <text class="wallet-opt-bal">{{ walletPrivacyHidden ? "****" : `¥${formatMoney(w.balance)}` }}</text>
                </view>
              </view>
              <!-- 资金来源：自由余额 vs 心愿专款 -->
              <view v-if="selectedWallet && spendableWishes.length" class="wallet-subcat-box">
                <view class="wallet-source-head">
                  <text class="wallet-subcat-label" style="margin-bottom:0">资金来源</text>
                  <text class="wallet-source-meta">
                    {{
                      walletPrivacyHidden
                        ? "自由 **** · 专款 ****"
                        : `自由 ¥${formatMoney(effectiveFreeBalance)} · 专款 ¥${formatMoney(selectedWallet.wishLockedBalance || 0)}`
                    }}
                  </text>
                </view>
                <view class="pay-chips" style="margin-top:10rpx">
                  <view
                    class="wallet-subcat-chip"
                    :class="{ active: !isWishSpendSelected }"
                    @tap="!editingReadOnly && selectFundingWish(null)"
                  >
                    <text>自由余额</text>
                    <text class="wallet-opt-bal">{{ walletPrivacyHidden ? "****" : `¥${formatMoney(effectiveFreeBalance)}` }}</text>
                  </view>
                  <view
                    v-for="w in spendableWishes"
                    :key="w.id"
                    class="wallet-subcat-chip wish-chip"
                    :class="{ active: isWishSpendSelected && String(form.walletWishId) === String(w.id) }"
                    @tap="!editingReadOnly && selectFundingWish(w)"
                  >
                    <text>✨ {{ w.title }}</text>
                    <text class="wallet-opt-bal">{{ walletPrivacyHidden ? "****" : `¥${formatMoney(effectiveWishBal(w))}` }}</text>
                  </view>
                </view>
                <view v-if="selectedFundingWish" class="wish-spend-extra">
                  <text class="wish-spend-tip">从「{{ selectedFundingWish.title }}」专款支出，不回退攒钱进度</text>
                  <view
                    v-if="!editingReadOnly"
                    class="wish-fulfill-toggle"
                    :class="{ checked: form.fulfillWish }"
                    @tap="form.fulfillWish = !form.fulfillWish"
                  >
                    <view class="wish-fulfill-box">{{ form.fulfillWish ? "✓" : "" }}</view>
                    <text class="wish-fulfill-text">记完即标记该心愿已圆梦（余款退回自由余额）</text>
                  </view>
                </view>
                <view
                  v-else-if="matchedCategoryWish && !editingReadOnly"
                  class="wish-match-hint"
                  @tap="selectFundingWish(matchedCategoryWish)"
                >
                  <text>💡 该分类关联心愿「{{ matchedCategoryWish.title }}」，点此改用其专款支付 ›</text>
                </view>
              </view>

              <view v-if="selectedWallet?.categories?.length" class="wallet-subcat-box">
                <text class="wallet-subcat-label">荷包分类（可选）</text>
                <view class="pay-chips">
                  <view
                    class="wallet-subcat-chip"
                    :class="{ active: !form.walletCategoryId }"
                    @tap="!editingReadOnly && (form.walletCategoryId = null)"
                  >不归类</view>
                  <view
                    v-for="cat in selectedWallet.categories"
                    :key="cat.id"
                    class="wallet-subcat-chip"
                    :class="{ active: String(form.walletCategoryId) === String(cat.id) }"
                    @tap="!editingReadOnly && (form.walletCategoryId = cat.id)"
                  >
                    <AppIcon
                      :name="cat.icon || 'tag'"
                      :color="String(form.walletCategoryId) === String(cat.id) ? '#ffffff' : '#d64580'"
                      :size="20"
                    />
                    <text>{{ cat.name }}</text>
                  </view>
                </view>
              </view>
              <text v-if="walletInsufficientText" class="wallet-warn-text">{{ walletInsufficientText }}</text>
              <text v-else-if="walletBorrowNoticeText" class="wallet-borrow-text">{{ walletBorrowNoticeText }}</text>
            </view>
            <view class="form-row">
              <text class="form-row-label">支付方式</text>
              <view class="pay-chips">
                <text
                  v-for="pm in paymentMethods"
                  :key="pm"
                  class="pay-chip"
                  :class="{ active: form.paymentMethod === pm }"
                  @tap="!editingReadOnly && (form.paymentMethod = pm)"
                >{{ pm }}</text>
              </view>
            </view>
            <view class="form-row">
              <text class="form-row-label">备注</text>
              <input v-model="form.note" :disabled="editingReadOnly" :cursor-spacing="24" class="form-row-input" placeholder="可选，记录地点或同行人" />
            </view>
          </view>
        </scroll-view>
      </view>

      <view v-if="editingEntryId && !editingReadOnly" class="manual-edit-footer-wrap">
        <text class="manual-voice-edit-hint">按住语音改此条：可说“日期改今天”“金额改15”“分类改生活用品”</text>
        <view class="sheet-footer manual-edit-footer">
          <view class="sheet-btn-delete" @tap="deleteEntry">删除</view>
          <view
            class="manual-voice-edit-btn"
            :class="{ recording: isRecording && manualVoiceEditing }"
            @touchstart.prevent="$emit('voice-edit-start')"
            @touchend.prevent="$emit('voice-end')"
            @touchcancel.prevent="$emit('voice-cancel')"
          >
            <AppIcon name="mic" color="#ffffff" :size="28" />
            <text class="manual-voice-edit-label">
              {{ isRecording && manualVoiceEditing ? `听你说 ${recordSeconds}s…` : "按住语音改" }}
            </text>
          </view>
          <button
            class="sheet-btn primary manual-save-btn"
            :loading="saving"
            :disabled="saving"
            @tap="saveEntry"
          >
            保存修改
          </button>
        </view>
      </view>
      <view v-else class="sheet-footer">
        <button
          v-if="!editingReadOnly"
          class="sheet-btn primary"
          :loading="saving"
          :disabled="saving"
          @tap="saveEntry"
        >
          确认记账
        </button>
        <button v-else class="sheet-btn primary" @tap="handleClose">关闭</button>
      </view>
    </view>

    <!-- A1 应急挪用二次确认弹层（含防呆切换「为该心愿买单」） -->
    <view v-if="borrowDialog.visible" class="borrow-modal-mask" @tap="borrowDialog.visible = false">
      <view class="borrow-modal-card" @tap.stop>
        <text class="borrow-modal-title">自由余额不足，请选择处理方式</text>
        <text class="borrow-modal-desc">
          荷包「{{ selectedWallet?.name }}」当前自由余额 ¥{{ formatMoney(effectiveFreeBalance) }}，本次支出 ¥{{ formatMoney(borrowDialog.amount) }}，尚缺 ¥{{ formatMoney(borrowDialog.shortfall) }} 锁定在心愿专款中。
        </text>
        <view v-if="spendableWishes.length > 1" class="borrow-wish-picker">
          <text class="borrow-wish-label">选择涉及的心愿：</text>
          <view class="pay-chips">
            <view
              v-for="w in spendableWishes"
              :key="w.id"
              class="wallet-subcat-chip"
              :class="{ active: String(borrowDialog.wishId) === String(w.id) }"
              @tap="borrowDialog.wishId = w.id"
            >
              <text>{{ w.title }} ¥{{ formatMoney(effectiveWishBal(w)) }}</text>
            </view>
          </view>
        </view>
        <view class="borrow-modal-actions">
          <view class="borrow-btn primary" @tap="confirmBorrowChoice('BORROW')">
            <text class="borrow-btn-title">临时挪用「{{ borrowTargetWish?.title || "心愿专款" }}」¥{{ formatMoney(borrowDialog.shortfall) }}</text>
            <text class="borrow-btn-sub">属于日常/应急支出，被挪用心愿的攒钱进度将相应回退</text>
          </view>
          <view class="borrow-btn spend" @tap="confirmBorrowChoice('SPEND')">
            <text class="borrow-btn-title">✨ 这笔就是为「{{ borrowTargetWish?.title || "该心愿" }}」花的</text>
            <text class="borrow-btn-sub">直接走该心愿圆梦专款，绝不回退攒钱进度</text>
          </view>
          <view class="borrow-btn cancel" @tap="borrowDialog.visible = false">取消，回去调整</view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import dayjs from "dayjs";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import CategoryIcon from "@/components/CategoryIcon/CategoryIcon.vue";
import BookAvatar from "@/components/BookAvatar/BookAvatar.vue";
import { getBookVisual, getCategoryVisual, getWalletVisual } from "@/utils/icons.js";
import { resolveBadgeBg, useAppTheme } from "@/utils/theme.js";

const { isDarkTheme } = useAppTheme();
import {
  DEFAULT_EXPENSE_CATEGORIES,
  buildCategoryTree,
  formatDateISO,
  formatMoney,
  resolveActiveLedgerBook,
  resolveCategoryParentKey,
} from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  entry: { type: Object, default: null },
  focusAmount: { type: Boolean, default: false },
  books: { type: Array, default: () => [] },
  activeBookId: { type: [Number, String], default: null },
  selectedDate: { type: String, default: "" },
  year: { type: Number, required: true },
  month: { type: Number, required: true },
  todayISO: { type: String, required: true },
  expenseCategories: { type: Array, default: () => [] },
  incomeCategories: { type: Array, default: () => [] },
  expenseGroups: { type: Array, default: () => [] },
  incomeGroups: { type: Array, default: () => [] },
  paymentMethods: { type: Array, default: () => [] },
  wallets: { type: Array, default: () => [] },
  walletPrivacyHidden: { type: Boolean, default: false },
  isRecording: { type: Boolean, default: false },
  manualVoiceEditing: { type: Boolean, default: false },
  recordSeconds: { type: Number, default: 0 },
});

const emit = defineEmits([
  "close",
  "saved",
  "deleted",
  "open-custom-cat",
  "open-exclude",
  "voice-edit-start",
  "voice-end",
  "voice-cancel",
]);

const saving = ref(false);
const editingAmount = ref(false);
const parentKey = ref("cat_food");
const targetBookId = ref(null);
const bookPickerOpen = ref(false);
const localWallets = ref([]);

const availableWallets = computed(() => {
  const list = localWallets.value.length || String(targetBookId.value ?? props.activeBookId) !== String(props.activeBookId)
    ? localWallets.value
    : (props.wallets || []);
  return list.filter((w) => w && !w.archived);
});
const selectedWallet = computed(() =>
  availableWallets.value.find((w) => String(w.id) === String(form.value.walletId)) || null
);
const walletVisual = (w) => getWalletVisual(w?.icon, w?.color);

const isEditingSameWallet = computed(
  () => Boolean(editingEntryId.value && selectedWallet.value && String(props.entry?.walletId) === String(selectedWallet.value.id))
);

const spendableWishes = computed(() => {
  if (!selectedWallet.value) return [];
  const list = Array.isArray(selectedWallet.value.activeWishes) ? selectedWallet.value.activeWishes : [];
  return list.filter(
    (w) =>
      w &&
      (Number(w.wishBalance || 0) > 0 ||
        (isEditingSameWallet.value && String(props.entry?.walletWishId) === String(w.id)))
  );
});

const effectiveWishBal = (w) => {
  if (!w) return 0;
  let bal = Number(w.wishBalance || 0);
  if (
    isEditingSameWallet.value &&
    String(props.entry?.walletWishId) === String(w.id) &&
    props.entry?.walletWishEffect !== "BORROW"
  ) {
    bal += Number(props.entry?.amount || 0);
  }
  return Math.max(0, bal);
};

const effectiveFreeBalance = computed(() => {
  if (!selectedWallet.value) return 0;
  let free = Number(selectedWallet.value.freeBalance ?? selectedWallet.value.balance ?? 0);
  if (isEditingSameWallet.value && !props.entry?.walletWishId) {
    free += Number(props.entry?.amount || 0);
  }
  return Math.max(0, free);
});

const effectiveTotalUsable = computed(() => {
  if (!selectedWallet.value) return 0;
  let usable = Number(selectedWallet.value.balance || 0);
  if (isEditingSameWallet.value) {
    usable += Number(props.entry?.amount || 0);
  }
  return Math.max(0, usable);
});

const isWishSpendSelected = computed(
  () => form.value.walletWishId != null && form.value.walletWishEffect !== "BORROW"
);

const selectedFundingWish = computed(() => {
  if (!isWishSpendSelected.value) return null;
  return spendableWishes.value.find((w) => String(w.id) === String(form.value.walletWishId)) || null;
});

const matchedCategoryWish = computed(() => {
  if (!selectedWallet.value || form.value.walletCategoryId == null || isWishSpendSelected.value) return null;
  return (
    spendableWishes.value.find(
      (w) => w.categoryId != null && String(w.categoryId) === String(form.value.walletCategoryId)
    ) || null
  );
});

const borrowDialog = ref({
  visible: false,
  amount: 0,
  shortfall: 0,
  wishId: null,
});

const borrowTargetWish = computed(
  () => spendableWishes.value.find((w) => String(w.id) === String(borrowDialog.value.wishId)) || spendableWishes.value[0] || null
);

const walletInsufficientText = computed(() => {
  if (form.value.type !== "EXPENSE" || !selectedWallet.value) return "";
  const amt = Number(form.value.amount || 0);
  if (!Number.isFinite(amt) || amt <= 0) return "";
  if (amt > effectiveTotalUsable.value + 0.0001) {
    return `荷包「${selectedWallet.value.name}」总余额不足（当前可用 ¥${formatMoney(effectiveTotalUsable.value)}）`;
  }
  return "";
});

const walletBorrowNoticeText = computed(() => {
  if (form.value.type !== "EXPENSE" || !selectedWallet.value || walletInsufficientText.value) return "";
  const amt = Number(form.value.amount || 0);
  if (!Number.isFinite(amt) || amt <= 0) return "";
  if (!spendableWishes.value.length) return "";
  if (isWishSpendSelected.value && selectedFundingWish.value) {
    const wb = effectiveWishBal(selectedFundingWish.value);
    const maxNoBorrow = wb + effectiveFreeBalance.value;
    if (amt > maxNoBorrow + 0.0001) {
      return `超出该心愿专款与自由余额合计（¥${formatMoney(maxNoBorrow)}），提交时需确认从其他心愿补足`;
    }
    if (amt > wb + 0.0001) {
      return `超出该心愿专款 ¥${formatMoney(wb)}，差额 ¥${formatMoney(amt - wb)} 将自动从荷包自由余额补足`;
    }
    return "";
  }
  if (amt > effectiveFreeBalance.value + 0.0001) {
    const shortfall = amt - effectiveFreeBalance.value;
    return `超出自由余额 ¥${formatMoney(effectiveFreeBalance.value)}，提交时可选择临时挪用心愿专款（差 ¥${formatMoney(shortfall)}）或改由心愿买单`;
  }
  return "";
});

function createEmptyForm(dateStr) {
  const first = props.expenseCategories[0] || DEFAULT_EXPENSE_CATEGORIES[0];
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
    walletId: null,
    walletCategoryId: null,
    walletWishId: null,
    walletWishEffect: null,
    fulfillWish: false,
    excludeFromBudget: false,
    excludeFromSummary: false,
  };
}

const form = ref(createEmptyForm(props.todayISO));

const editingEntryId = computed(() => props.entry?.id ?? null);
const editingReadOnly = computed(() => Boolean(props.entry?.id && props.entry?.canEdit === false));
const excludePillLabel = computed(() => {
  if (form.value.excludeFromSummary) return "不计收支";
  if (form.value.type === "EXPENSE" && form.value.excludeFromBudget) return "不计预算";
  return "计入中";
});
const emitOpenExclude = () => {
  if (!editingEntryId.value || editingReadOnly.value) return;
  emit("open-exclude", {
    ...(props.entry || {}),
    id: editingEntryId.value,
    type: form.value.type,
    amount: Number(form.value.amount || props.entry?.amount || 0),
    title: form.value.title || form.value.categoryName || props.entry?.title || "",
    categoryName: form.value.categoryName || props.entry?.categoryName || "",
    excludeFromSummary: Boolean(form.value.excludeFromSummary),
    excludeFromBudget:
      form.value.type === "EXPENSE"
        ? Boolean(form.value.excludeFromBudget || form.value.excludeFromSummary)
        : false,
  });
};
const targetBook = computed(() =>
  resolveActiveLedgerBook(props.books, targetBookId.value ?? props.activeBookId)
);

const categoriesForType = (type) => (type === "INCOME" ? props.incomeCategories : props.expenseCategories);
const groupsForType = (type) => (type === "INCOME" ? props.incomeGroups : props.expenseGroups);
const catVisual = (key) => {
  const v = getCategoryVisual(key, [
    ...props.expenseCategories,
    ...props.incomeCategories,
    ...props.expenseGroups,
    ...props.incomeGroups,
  ]);
  return { ...v, bg: resolveBadgeBg(v.color, v.bg, isDarkTheme.value) };
};
const bookVisual = (b) => getBookVisual(b?.icon, b?.personal !== false);

const FREQUENT_CATS_STORAGE_KEY = "ledger-frequent-cats-v1";
const DEFAULT_FREQUENT_KEYS = {
  EXPENSE: ["breakfast", "lunch", "dinner", "drink", "coffee", "fruit", "subway", "daily_goods"],
  INCOME: ["salary", "bonus", "allowance", "reimburse", "red_packet", "refund"],
};
const frequentUsageRef = ref(loadFrequentUsage());

function loadFrequentUsage() {
  try {
    const raw = uni.getStorageSync?.(FREQUENT_CATS_STORAGE_KEY);
    if (raw && typeof raw === "object") {
      return { EXPENSE: raw.EXPENSE || {}, INCOME: raw.INCOME || {} };
    }
  } catch (_) {}
  return { EXPENSE: {}, INCOME: {} };
}

function recordFrequentUsage(type, categoryKey) {
  const t = type === "INCOME" ? "INCOME" : "EXPENSE";
  const k = String(categoryKey || "").trim();
  if (!k) return;
  const next = {
    EXPENSE: { ...(frequentUsageRef.value.EXPENSE || {}) },
    INCOME: { ...(frequentUsageRef.value.INCOME || {}) },
  };
  next[t][k] = Number(next[t][k] || 0) + 1;
  frequentUsageRef.value = next;
  try {
    uni.setStorageSync?.(FREQUENT_CATS_STORAGE_KEY, next);
  } catch (_) {}
}

const categoryTree = computed(() =>
  buildCategoryTree(form.value.type, categoriesForType(form.value.type), groupsForType(form.value.type))
);
const frequentCategories = computed(() => {
  const t = form.value.type === "INCOME" ? "INCOME" : "EXPENSE";
  const allLeafs = [];
  for (const g of categoryTree.value) {
    for (const c of g.children || []) {
      if (c?.key) allLeafs.push(c);
    }
  }
  const byKey = new Map(allLeafs.map((c) => [c.key, c]));
  const counts = frequentUsageRef.value[t] || {};
  const usedKeys = Object.entries(counts)
    .filter(([k, v]) => Number(v) > 0 && byKey.has(k))
    .sort((a, b) => Number(b[1]) - Number(a[1]))
    .map(([k]) => k);
  const mergedKeys = [...usedKeys];
  for (const dk of DEFAULT_FREQUENT_KEYS[t] || []) {
    if (mergedKeys.length >= 8) break;
    if (!mergedKeys.includes(dk) && byKey.has(dk)) mergedKeys.push(dk);
  }
  return mergedKeys.slice(0, 8).map((k) => byKey.get(k)).filter(Boolean);
});
const pickFrequentCategory = (cat) => {
  if (!cat) return;
  parentKey.value = resolveCategoryParentKey(
    form.value.type,
    cat.key,
    categoriesForType(form.value.type),
    groupsForType(form.value.type)
  );
  selectCategory(cat);
};
const activeGroup = computed(() => {
  const tree = categoryTree.value;
  return tree.find((g) => g.key === parentKey.value) || tree[0] || null;
});
const categoryBreadcrumb = computed(() => {
  const gName = activeGroup.value?.name || "";
  const cName = form.value.categoryName || "";
  if (!gName || !cName || gName === cName) return cName || gName;
  return `${gName} · ${cName}`;
});

watch(
  () => props.visible,
  (val) => {
    if (!val) {
      editingAmount.value = false;
      bookPickerOpen.value = false;
      return;
    }
    bookPickerOpen.value = false;
    localWallets.value = [...(props.wallets || [])];
    if (props.entry) {
      targetBookId.value = props.activeBookId;
      form.value = {
        type: props.entry.type || "EXPENSE",
        amount: String(Number(props.entry.amount || 0).toFixed(2)),
        categoryKey: props.entry.categoryKey,
        categoryName: props.entry.categoryName,
        categoryEmoji: props.entry.categoryEmoji || "📝",
        title: props.entry.title || "",
        note: props.entry.note || "",
        entryDate: props.entry.entryDate || props.todayISO,
        paymentMethod: props.entry.paymentMethod || "微信支付",
        sourceType: props.entry.sourceType || "MANUAL",
        walletId: props.entry.walletId ?? null,
        walletCategoryId: props.entry.walletCategoryId ?? null,
        walletWishId: props.entry.walletWishId ?? null,
        walletWishEffect: props.entry.walletWishEffect ?? null,
        fulfillWish: false,
        excludeFromBudget: Boolean(props.entry.excludeFromBudget || props.entry.excludeFromSummary),
        excludeFromSummary: Boolean(props.entry.excludeFromSummary),
      };
    } else {
      targetBookId.value = props.activeBookId;
      const liveNow = dayjs();
      const liveToday = liveNow.format("YYYY-MM-DD");
      const effectiveToday = props.todayISO && props.todayISO >= liveToday ? props.todayISO : liveToday;
      const defaultDate =
        props.selectedDate ||
        (props.year === liveNow.year() && props.month === liveNow.month() + 1
          ? effectiveToday
          : formatDateISO(props.year, props.month, 1));
      form.value = createEmptyForm(defaultDate);
    }
    parentKey.value = resolveCategoryParentKey(
      form.value.type,
      form.value.categoryKey,
      categoriesForType(form.value.type),
      groupsForType(form.value.type)
    );
    editingAmount.value = Boolean(props.focusAmount);
  },
  { immediate: true }
);

const applyVoicePatch = (after) => {
  if (!after) return;
  form.value = {
    ...form.value,
    type: after.type || form.value.type,
    amount: String(Number(after.amount || 0).toFixed(2)),
    categoryKey: after.categoryKey || form.value.categoryKey,
    categoryName: after.categoryName || form.value.categoryName,
    categoryEmoji: after.categoryEmoji || form.value.categoryEmoji,
    title: after.title || form.value.title,
    note: after.note ?? form.value.note,
    entryDate: after.entryDate || form.value.entryDate,
    paymentMethod: after.paymentMethod || form.value.paymentMethod,
    excludeFromSummary: after.excludeFromSummary !== undefined ? Boolean(after.excludeFromSummary) : form.value.excludeFromSummary,
    excludeFromBudget:
      (after.type || form.value.type) === "INCOME"
        ? false
        : (after.excludeFromSummary
          ? true
          : (after.excludeFromBudget !== undefined ? Boolean(after.excludeFromBudget) : form.value.excludeFromBudget)),
  };
  parentKey.value = resolveCategoryParentKey(
    form.value.type,
    form.value.categoryKey,
    categoriesForType(form.value.type),
    groupsForType(form.value.type)
  );
};

const applyNewCustomCategory = (created, isGroup, type, name) => {
  if (!props.visible || form.value.type !== type || !created?.key) return;
  if (isGroup) {
    parentKey.value = created.key;
    selectCategory({
      key: created.key,
      name: created.name || name,
      emoji: created.emoji || "🏷️",
      parentKey: created.key,
    });
  } else {
    selectCategory(created);
  }
};

const applyExcludeState = ({ excludeFromSummary, excludeFromBudget } = {}) => {
  const nextSummary = Boolean(excludeFromSummary);
  form.value.excludeFromSummary = nextSummary;
  form.value.excludeFromBudget =
    form.value.type === "INCOME" ? false : Boolean(nextSummary || excludeFromBudget);
};

defineExpose({ applyVoicePatch, applyNewCustomCategory, applyExcludeState });

const handleClose = () => {
  editingAmount.value = false;
  bookPickerOpen.value = false;
  emit("close");
};

const pickTargetBook = async (bookId) => {
  targetBookId.value = bookId;
  bookPickerOpen.value = false;
  form.value.walletId = null;
  form.value.walletCategoryId = null;
  form.value.walletWishId = null;
  form.value.walletWishEffect = null;
  form.value.fulfillWish = false;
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

const selectWallet = (w) => {
  const nextId = w ? w.id : null;
  if (String(form.value.walletId) !== String(nextId)) {
    form.value.walletCategoryId = null;
    form.value.walletWishId = null;
    form.value.walletWishEffect = null;
    form.value.fulfillWish = false;
  }
  form.value.walletId = nextId;
};

const selectFundingWish = (w) => {
  if (!w) {
    form.value.walletWishId = null;
    form.value.walletWishEffect = null;
    form.value.fulfillWish = false;
    return;
  }
  form.value.walletWishId = w.id;
  form.value.walletWishEffect = "SPEND";
  if (w.categoryId != null && form.value.walletCategoryId == null) {
    form.value.walletCategoryId = w.categoryId;
  }
};

const switchType = (nextType) => {
  if (form.value.type === nextType) return;
  form.value.type = nextType;
  if (nextType === "INCOME") {
    form.value.walletId = null;
    form.value.walletCategoryId = null;
    form.value.walletWishId = null;
    form.value.walletWishEffect = null;
    form.value.fulfillWish = false;
    form.value.excludeFromBudget = false;
  } else if (form.value.excludeFromSummary) {
    form.value.excludeFromBudget = true;
  }
  const first = categoriesForType(nextType)[0];
  if (first) {
    selectCategory(first);
    parentKey.value = resolveCategoryParentKey(
      nextType,
      first.key,
      categoriesForType(nextType),
      groupsForType(nextType)
    );
  }
};

const selectGroup = (group) => {
  if (!group) return;
  parentKey.value = group.key;
  const children = group.children || [];
  if (children.length) {
    if (!children.some((c) => c.key === form.value.categoryKey)) {
      selectCategory(children[0]);
    }
  } else {
    selectCategory({
      key: group.key,
      name: group.name,
      emoji: group.emoji || "🏷️",
      parentKey: group.key,
    });
  }
};

const selectCategory = (cat) => {
  form.value.categoryKey = cat.key;
  form.value.categoryName = cat.name;
  form.value.categoryEmoji = cat.emoji;
  if (cat.parentKey) parentKey.value = cat.parentKey;
};

const submitEntryRequest = async ({
  walletWishId = null,
  walletWishEffect = null,
  allowBorrowFromWishes = false,
  fulfillWish = false,
} = {}) => {
  const amount = Number(form.value.amount);
  const payload = {
    type: form.value.type,
    amount: Number(amount.toFixed(2)),
    categoryKey: form.value.categoryKey,
    categoryName: form.value.categoryName,
    categoryEmoji: form.value.categoryEmoji,
    title: (form.value.title || form.value.categoryName || "").trim(),
    note: (form.value.note || "").trim(),
    entryDate: form.value.entryDate || dayjs().format("YYYY-MM-DD"),
    paymentMethod: form.value.paymentMethod || "微信支付",
    sourceType: form.value.sourceType || "MANUAL",
    walletId: form.value.type === "EXPENSE" ? (form.value.walletId ?? null) : null,
    walletCategoryId:
      form.value.type === "EXPENSE" && form.value.walletId != null
        ? (form.value.walletCategoryId ?? null)
        : null,
    walletWishId: form.value.type === "EXPENSE" && form.value.walletId != null ? walletWishId : null,
    walletWishEffect: form.value.type === "EXPENSE" && form.value.walletId != null ? walletWishEffect : null,
    allowBorrowFromWishes: Boolean(allowBorrowFromWishes),
    fulfillWish: Boolean(fulfillWish),
    excludeFromSummary: Boolean(form.value.excludeFromSummary),
    excludeFromBudget:
      form.value.type === "EXPENSE"
        ? Boolean(form.value.excludeFromBudget || form.value.excludeFromSummary)
        : false,
  };
  const resolvedTargetId = targetBookId.value ?? props.activeBookId;
  saving.value = true;
  try {
    if (editingEntryId.value) {
      const updated = await api.ledger.update(editingEntryId.value, payload);
      const clearedNoSpend = Boolean(updated?.clearedNoSpendCheckin);
      if (!clearedNoSpend) {
        uni.showToast({ title: "已更新", icon: "success" });
      }
      emit("saved", { isEdit: true, targetBookId: props.activeBookId, clearedNoSpend });
    } else {
      const created = await api.ledger.createBatch([payload], resolvedTargetId);
      recordFrequentUsage(payload.type, payload.categoryKey);
      const clearedNoSpend = Array.isArray(created) && created.some((e) => Boolean(e?.clearedNoSpendCheckin));
      emit("saved", { isEdit: false, targetBookId: resolvedTargetId, savedCount: 1, clearedNoSpend });
    }
  } catch (_) {
  } finally {
    saving.value = false;
  }
};

const confirmBorrowChoice = async (mode) => {
  const target = borrowTargetWish.value;
  borrowDialog.value.visible = false;
  if (mode === "SPEND" && target) {
    form.value.walletWishId = target.id;
    form.value.walletWishEffect = "SPEND";
    await submitEntryRequest({
      walletWishId: target.id,
      walletWishEffect: "SPEND",
      allowBorrowFromWishes: false,
      fulfillWish: Boolean(form.value.fulfillWish),
    });
    return;
  }
  await submitEntryRequest({
    walletWishId: target?.id ?? null,
    walletWishEffect: "BORROW",
    allowBorrowFromWishes: true,
    fulfillWish: false,
  });
};

const saveEntry = async () => {
  if (saving.value || editingReadOnly.value) return;
  const amount = Number(form.value.amount);
  if (!Number.isFinite(amount) || amount <= 0) {
    uni.showToast({ title: "请输入大于 0 的金额", icon: "none" });
    return;
  }
  if (walletInsufficientText.value) {
    uni.showToast({ title: walletInsufficientText.value, icon: "none" });
    return;
  }

  // 检查是否触发 A1 应急挪用二次确认
  if (form.value.type === "EXPENSE" && selectedWallet.value && spendableWishes.value.length) {
    if (isWishSpendSelected.value && selectedFundingWish.value) {
      const wb = effectiveWishBal(selectedFundingWish.value);
      const maxNoBorrow = wb + effectiveFreeBalance.value;
      if (amount > maxNoBorrow + 0.0001) {
        const shortfall = amount - maxNoBorrow;
        uni.showModal({
          title: "超出该心愿专款与自由余额",
          content: `本次支出还差 ¥${formatMoney(shortfall)}，是否从该荷包其他进行中心愿临时挪用补足？（被挪用心愿进度将相应回退）`,
          confirmText: "确认挪用并记账",
          confirmColor: "#d97706",
          success: (res) => {
            if (res.confirm) {
              submitEntryRequest({
                walletWishId: selectedFundingWish.value.id,
                walletWishEffect: "SPEND",
                allowBorrowFromWishes: true,
                fulfillWish: Boolean(form.value.fulfillWish),
              });
            }
          },
        });
        return;
      }
      await submitEntryRequest({
        walletWishId: selectedFundingWish.value.id,
        walletWishEffect: "SPEND",
        allowBorrowFromWishes: false,
        fulfillWish: Boolean(form.value.fulfillWish),
      });
      return;
    }

    if (amount > effectiveFreeBalance.value + 0.0001) {
      const defaultWish =
        spendableWishes.value.find((w) => String(w.id) === String(form.value.walletWishId)) ||
        spendableWishes.value[spendableWishes.value.length - 1];
      borrowDialog.value = {
        visible: true,
        amount,
        shortfall: amount - effectiveFreeBalance.value,
        wishId: defaultWish?.id ?? null,
      };
      return;
    }
  }

  await submitEntryRequest({
    walletWishId: isWishSpendSelected.value ? form.value.walletWishId : null,
    walletWishEffect: isWishSpendSelected.value ? "SPEND" : null,
    allowBorrowFromWishes: false,
    fulfillWish: isWishSpendSelected.value && Boolean(form.value.fulfillWish),
  });
};

const deleteEntry = () => {
  if (!editingEntryId.value || editingReadOnly.value) return;
  const snapshot = props.entry ? { ...props.entry } : null;
  uni.showModal({
    title: "删除记录",
    content: "确定删除这条记账记录吗？删除后 5 秒内可撤销。",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.delete(editingEntryId.value);
        emit("deleted", snapshot);
      } catch (_) {}
    },
  });
};
</script>

<style lang="scss" scoped>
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
.readonly-banner {
  flex-shrink: 0;
  margin: 14rpx 28rpx 0;
  padding: 14rpx 18rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f4f8fb);
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 23rpx;
  line-height: 1.45;
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.is-readonly {
  opacity: 0.85;
}
.manual-type-tabs {
  display: flex;
  background: var(--theme-surface-soft, #f1f5f9);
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
  color: var(--theme-text-sub, #5a7c9a);
}
.manual-type-tab.active {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #fff);
}
.manual-type-tab.income.active {
  background: linear-gradient(135deg, #10b981 0%, #059669 100%);
  color: #ffffff;
}
.manual-amount-card {
  display: flex;
  align-items: center;
  background: var(--theme-input-bg, #f8fafc);
  border: 2rpx solid var(--theme-input-border, #e6eef5);
  border-radius: 20rpx;
  padding: 18rpx 24rpx;
  margin-bottom: 22rpx;
}
.manual-currency {
  font-size: 40rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff6b9d);
  margin-right: 12rpx;
}
.manual-amount-input {
  flex: 1;
  font-size: 44rpx;
  font-weight: 800;
  color: var(--theme-text-main, #334e68);
}
.manual-amount-display {
  flex: 1;
  font-size: 44rpx;
  font-weight: 800;
  color: var(--theme-text-main, #334e68);
  line-height: 60rpx;
  min-height: 60rpx;
}
.manual-amount-display.empty {
  color: var(--theme-text-muted, #b0c0cf);
  font-weight: 600;
}
.cat-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12rpx;
  margin-bottom: 24rpx;
}
.cat-tile {
  padding: 16rpx 8rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f6f9fc);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6rpx;
  border: 2rpx solid transparent;
}
.cat-tile.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.cat-icon-badge {
  width: 68rpx;
  height: 68rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}
.cat-tile-name {
  font-size: 22rpx;
  color: var(--theme-text-sub, #4b6884);
}
.sub-cat-panel {
  margin-top: -10rpx;
  margin-bottom: 24rpx;
  padding: 18rpx 18rpx 16rpx;
  border-radius: 20rpx;
  background: var(--theme-pill-bg, linear-gradient(135deg, #fff7fa 0%, #f5f9fd 100%));
  border: 1.5rpx solid var(--theme-divider, #ffd8e6);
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
  color: var(--theme-text-sub, #4b6884);
}
.sub-cat-add-link {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #d64580);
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
  background: var(--theme-card-solid, #ffffff);
  border: 1.5rpx solid var(--theme-input-border, #e3ecf4);
  color: var(--theme-text-main, #334e68);
  font-size: 24rpx;
  font-weight: 600;
}
.sub-cat-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #d64580);
  font-weight: 700;
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.12);
}
.sub-cat-empty-wrap {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12rpx;
}
.sub-cat-empty-tip {
  font-size: 21rpx;
  color: var(--theme-text-muted, #7c95aa);
}
.pay-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.pay-chip {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  border: 1rpx solid var(--theme-divider, transparent);
  font-size: 24rpx;
  color: var(--theme-text-sub, #5a7c9a);
}
.pay-chip.active {
  background: var(--theme-accent, #5a7c9a);
  color: var(--theme-accent-text, #fff);
  border-color: transparent;
  font-weight: 600;
}
.manual-edit-footer-wrap {
  flex-shrink: 0;
  background: var(--theme-card-solid, #ffffff);
  border-top: 1rpx solid var(--theme-divider, #eef2f6);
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
  background: rgba(239, 68, 68, 0.14);
  color: #ef4444;
  font-size: 27rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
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
  box-shadow: 0 8rpx 18rpx rgba(15, 23, 42, 0.22);
}
.manual-voice-edit-btn.recording {
  background: linear-gradient(135deg, #e11d48 0%, #f43f5e 100%);
  transform: scale(0.97);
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
  box-shadow: 0 8rpx 18rpx rgba(15, 23, 42, 0.18);
}
.manual-voice-edit-hint {
  display: block;
  padding: 0 24rpx;
  text-align: center;
  font-size: 20rpx;
  color: var(--theme-text-muted, #8fa4b8);
  line-height: 1.4;
}
.wallet-field-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10rpx;
}
.wallet-field-tip {
  font-size: 20rpx;
  font-weight: 600;
  color: var(--theme-accent-solid, #d64580);
}
.wallet-opt-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f2f6fa);
  border: 1rpx solid var(--theme-divider, transparent);
  color: var(--theme-text-sub, #4b6884);
  font-size: 22rpx;
  font-weight: 600;
}
.wallet-opt-chip.active {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #fff);
  border-color: transparent;
}
.wallet-opt-bal {
  font-size: 20rpx;
  opacity: 0.85;
  font-variant-numeric: tabular-nums;
}
.wallet-warn-text {
  display: block;
  margin-top: 10rpx;
  font-size: 22rpx;
  color: #e11d48;
  font-weight: 600;
}
.wallet-subcat-box {
  margin-top: 12rpx;
  padding: 12rpx 14rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f6f9fc);
}
.wallet-subcat-label {
  display: block;
  font-size: 21rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
  margin-bottom: 10rpx;
}
.wallet-subcat-chip {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.88));
  border: 1rpx solid var(--theme-input-border, rgba(90, 124, 154, 0.2));
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #4b6884);
}
.sheet-header-right {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
}
.header-exclude-pill {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f2f6fa);
  border: 1rpx solid var(--theme-input-border, rgba(90, 124, 154, 0.2));
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #4b6884);
}
.header-exclude-pill.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #d64580);
}
.header-exclude-caret {
  font-size: 18rpx;
  opacity: 0.78;
}
.wallet-subcat-chip.active {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
  font-weight: 700;
}
.wallet-source-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
}
.wallet-source-meta {
  font-size: 20rpx;
  color: var(--theme-text-muted, #64748b);
  font-variant-numeric: tabular-nums;
}
.wallet-subcat-chip.wish-chip.active {
  background: linear-gradient(135deg, #f59e0b 0%, #d97706 100%);
  color: #ffffff;
}
.wish-spend-extra {
  margin-top: 10rpx;
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}
.wish-spend-tip {
  font-size: 20rpx;
  color: #b45309;
  font-weight: 600;
}
.wish-fulfill-toggle {
  display: flex;
  align-items: center;
  gap: 10rpx;
  padding: 8rpx 12rpx;
  border-radius: 12rpx;
  background: rgba(245, 158, 11, 0.1);
}
.wish-fulfill-box {
  width: 30rpx;
  height: 30rpx;
  border-radius: 8rpx;
  border: 2rpx solid #d97706;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20rpx;
  font-weight: 800;
  color: #ffffff;
  flex-shrink: 0;
}
.wish-fulfill-toggle.checked .wish-fulfill-box {
  background: #d97706;
}
.wish-fulfill-text {
  font-size: 21rpx;
  color: var(--theme-text-main, #334e68);
  font-weight: 600;
}
.wish-match-hint {
  margin-top: 10rpx;
  padding: 10rpx 14rpx;
  border-radius: 12rpx;
  background: rgba(245, 158, 11, 0.12);
  font-size: 21rpx;
  color: #b45309;
  font-weight: 700;
}
.wallet-borrow-text {
  display: block;
  margin-top: 10rpx;
  font-size: 21rpx;
  color: #d97706;
  font-weight: 600;
  line-height: 1.45;
}
.borrow-modal-mask {
  position: fixed;
  inset: 0;
  z-index: 1400;
  background: rgba(15, 23, 42, 0.62);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 36rpx;
}
.borrow-modal-card {
  width: 100%;
  border-radius: 28rpx;
  padding: 30rpx 28rpx 26rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-card-border, transparent);
  box-shadow: 0 20rpx 50rpx rgba(15, 23, 42, 0.28);
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}
.borrow-modal-title {
  font-size: 30rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.borrow-modal-desc {
  font-size: 23rpx;
  color: var(--theme-text-sub, #5a7c9a);
  line-height: 1.55;
}
.borrow-wish-picker {
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}
.borrow-wish-label {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #4b6884);
}
.borrow-modal-actions {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
  margin-top: 6rpx;
}
.borrow-btn {
  padding: 18rpx 22rpx;
  border-radius: 20rpx;
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.borrow-btn.primary {
  background: rgba(245, 158, 11, 0.14);
  border: 1rpx solid rgba(245, 158, 11, 0.42);
}
.borrow-btn.primary .borrow-btn-title {
  color: #b45309;
}
.borrow-btn.spend {
  background: var(--theme-badge-bg, rgba(214, 69, 128, 0.12));
  border: 1rpx solid var(--theme-accent-solid, rgba(214, 69, 128, 0.36));
}
.borrow-btn.spend .borrow-btn-title {
  color: var(--theme-accent-solid, #d64580);
}
.borrow-btn.cancel {
  align-items: center;
  padding: 16rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 25rpx;
  font-weight: 700;
}
.borrow-btn-title {
  font-size: 25rpx;
  font-weight: 800;
}
.borrow-btn-sub {
  font-size: 20rpx;
  color: var(--theme-text-muted, #64748b);
  line-height: 1.4;
}
.freq-cat-bar {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-bottom: 14rpx;
}
.freq-cat-tag {
  flex-shrink: 0;
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 20rpx;
  font-weight: 700;
}
.freq-cat-scroll {
  flex: 1;
  min-width: 0;
  white-space: nowrap;
}
.freq-cat-row {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  padding: 2rpx 0;
}
.freq-cat-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 8rpx 16rpx 8rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.16));
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-text-main, #334e68);
}
.freq-cat-chip.active {
  background: var(--theme-accent-solid, #ff6b9d);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
</style>
