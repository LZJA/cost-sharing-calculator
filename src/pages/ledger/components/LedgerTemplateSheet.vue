<template>
  <view v-if="visible" class="modal-mask ledger-sheet-root">
    <view class="modal-backdrop" @tap="$emit('close')"></view>
    <view class="modal-sheet tall-sheet">
      <view class="sheet-header">
        <view>
          <view class="sheet-title-row">
            <AppIcon name="repeat" color="#ff6b9d" :size="34" />
            <text class="sheet-title">{{ createMode ? (editingId ? "编辑固定/快捷模板" : "新增快捷/固定模板") : "快捷模板与固定账单" }}</text>
          </view>
          <text class="sheet-sub">
            {{ createMode
              ? (editingId
                ? (isPersonalBook ? "修改名称、金额、分类或每月入账日后保存" : "仅自己可见与导入，修改后不影响账本同伴")
                : (isPersonalBook ? "支持房租、宽带、地铁卡、会员等每月固定账单" : "仅本人维护与一键入账，入账自动记在自己名下"))
              : (isPersonalBook
                ? `${year}年${month}月 · 勾选模板一键批量入账，可随时编辑修改`
                : `${year}年${month}月 · 仅自己可见与导入，入账自动记在自己名下`) }}
          </text>
        </view>
        <text class="sheet-close" @tap="$emit('close')">✕</text>
      </view>
      <view class="sheet-body-wrap">
        <scroll-view class="sheet-body-scroll" scroll-y>
          <view class="sheet-body-inner">
            <template v-if="!createMode">
              <view v-if="!templates.length" class="empty-inline-card">
                <text class="empty-inline-title">还没有快捷或固定账单模板</text>
                <text class="empty-inline-desc">可以把房租、水电、宽带、通勤卡存成模板，每月一键入账</text>
              </view>
              <view
                v-for="tpl in templates"
                :key="tpl.id"
                class="tpl-card"
                :class="{ checked: selectedIds.includes(tpl.id) }"
                @tap="toggleSelect(tpl.id)"
              >
                <view class="check-box" :class="{ on: selectedIds.includes(tpl.id) }">
                  {{ selectedIds.includes(tpl.id) ? "✓" : "" }}
                </view>
                <CategoryIcon
                  :category-key="tpl.categoryKey"
                  :type="tpl.type || 'EXPENSE'"
                  :categories="allCategoriesFlat"
                  :size="56"
                  radius="50%"
                />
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
                  <view class="tpl-action-btn edit" @tap.stop="openEditForm(tpl)">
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
                <view class="manual-type-tab" :class="{ active: form.type === 'EXPENSE' }" @tap="switchType('EXPENSE')">支出</view>
                <view class="manual-type-tab income" :class="{ active: form.type === 'INCOME' }" @tap="switchType('INCOME')">收入</view>
              </view>
              <view class="tpl-mode-grid">
                <view class="tpl-mode-card" :class="{ active: !form.recurring }" @tap="form.recurring = false">
                  <text class="tpl-mode-title">日常高频快捷</text>
                  <text class="tpl-mode-desc">放首页一点即记，适合地铁、咖啡</text>
                </view>
                <view class="tpl-mode-card" :class="{ active: form.recurring }" @tap="form.recurring = true">
                  <text class="tpl-mode-title">每月固定账单</text>
                  <text class="tpl-mode-desc">按月顶部提醒，适合房租、宽带</text>
                </view>
              </view>
              <view class="form-row">
                <text class="form-row-label">模板名称</text>
                <input
                  v-model="form.name"
                  class="form-row-input"
                  :placeholder="form.recurring ? '例如：每月房租、宽带费、视频会员' : '例如：上下班地铁、公交、早餐、咖啡'"
                />
              </view>
              <view class="form-row">
                <text class="form-row-label">默认金额（元）</text>
                <input v-model="form.amount" type="digit" class="form-row-input" placeholder="0.00" />
              </view>
              <view class="section-label-row">
                <view class="section-label-left">
                  <text class="section-label">选择分类</text>
                  <text class="selected-cat-crumb">{{ categoryBreadcrumb }}</text>
                </view>
              </view>
              <view class="custom-parent-chips">
                <view
                  v-for="grp in categoryTree"
                  :key="grp.key"
                  class="custom-parent-chip"
                  :class="{ active: parentKey === grp.key }"
                  @tap="selectGroup(grp)"
                >
                  <CategoryIcon
                    :category-key="grp.key"
                    :icon-name="grp.iconName || ''"
                    :icon-url="grp.iconUrl || ''"
                    :type="form.type"
                    :size="32"
                    radius="50%"
                  />
                  <text>{{ grp.name }}</text>
                </view>
              </view>
              <view v-if="activeGroup" class="sub-cat-panel">
                <view class="sub-cat-panel-head">
                  <text class="sub-cat-panel-title">「{{ activeGroup.name }}」二级细分类目</text>
                </view>
                <view v-if="activeGroup.children?.length" class="sub-cat-chips">
                  <view
                    v-for="sub in activeGroup.children"
                    :key="sub.key"
                    class="sub-cat-chip"
                    :class="{ active: form.categoryKey === sub.key }"
                    @tap="pickCategory(sub)"
                  >
                    <CategoryIcon
                      :category-key="sub.key"
                      :parent-key="activeGroup.key"
                      :icon-name="sub.iconName || ''"
                      :icon-url="sub.iconUrl || ''"
                      :type="form.type"
                      :size="34"
                      radius="50%"
                    />
                    <text>{{ sub.name }}</text>
                  </view>
                </view>
                <view v-else class="sub-cat-chips">
                  <view
                    class="sub-cat-chip"
                    :class="{ active: form.categoryKey === activeGroup.key }"
                    @tap="pickCategory({ key: activeGroup.key, name: activeGroup.name, parentKey: activeGroup.key })"
                  >
                    <CategoryIcon
                      :category-key="activeGroup.key"
                      :icon-name="activeGroup.iconName || ''"
                      :icon-url="activeGroup.iconUrl || ''"
                      :type="form.type"
                      :size="34"
                      radius="50%"
                    />
                    <text>{{ activeGroup.name }}（直接记入）</text>
                  </view>
                </view>
              </view>
              <view v-if="form.recurring" class="form-row">
                <text class="form-row-label">每月入账日（1-31）</text>
                <input v-model="form.dayOfMonth" type="number" class="form-row-input" placeholder="例如：1 或 15" />
                <text class="form-row-hint day-hint">一键入账时按该日期记录；遇 2 月或小月无该日期时，自动按当月最后一天入账</text>
              </view>
              <view class="form-row">
                <text class="form-row-label">支付方式</text>
                <view class="pay-chips">
                  <text
                    v-for="pm in paymentMethods"
                    :key="pm"
                    class="pay-chip"
                    :class="{ active: form.paymentMethod === pm }"
                    @tap="form.paymentMethod = pm"
                  >{{ pm }}</text>
                </view>
              </view>
              <view class="form-row">
                <text class="form-row-label">备注（可选）</text>
                <input v-model="form.note" class="form-row-input" placeholder="可选补充说明" />
              </view>
            </template>
          </view>
        </scroll-view>
      </view>
      <view v-if="!createMode" class="sheet-footer">
        <button class="sheet-btn secondary" @tap="openCreateForm(false)">+ 新增模板</button>
        <button
          class="sheet-btn primary"
          :loading="applying"
          :disabled="!selectedIds.length || applying"
          @tap="applySelected"
        >
          一键入账（{{ selectedIds.length }}笔）
        </button>
      </view>
      <view v-else class="sheet-footer">
        <button class="sheet-btn secondary" @tap="cancelForm">返回列表</button>
        <button class="sheet-btn primary" :loading="saving" :disabled="saving" @tap="submitForm">
          {{ editingId ? "保存修改" : "保存模板" }}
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
import { resolveBadgeBg, useAppTheme } from "@/utils/theme.js";

const { isDarkTheme } = useAppTheme();
import {
  DEFAULT_EXPENSE_CATEGORIES,
  buildCategoryTree,
  formatDateISO,
  formatMoney,
  resolveCategoryParentKey,
} from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  bookId: { type: [Number, String], default: null },
  isPersonalBook: { type: Boolean, default: true },
  year: { type: Number, required: true },
  month: { type: Number, required: true },
  isCurrentMonth: { type: Boolean, default: true },
  todayISO: { type: String, required: true },
  templates: { type: Array, default: () => [] },
  expenseCategories: { type: Array, default: () => [] },
  incomeCategories: { type: Array, default: () => [] },
  expenseGroups: { type: Array, default: () => [] },
  incomeGroups: { type: Array, default: () => [] },
  paymentMethods: { type: Array, default: () => [] },
  initialPreselectPending: { type: Boolean, default: false },
  initialCreateMode: { type: Boolean, default: false },
});

const emit = defineEmits(["close", "refresh-templates", "applied"]);

const createMode = ref(false);
const editingId = ref(null);
const parentKey = ref("cat_life");
const selectedIds = ref([]);
const saving = ref(false);
const applying = ref(false);

const form = ref({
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

const categoriesForType = (type) => (type === "INCOME" ? props.incomeCategories : props.expenseCategories);
const groupsForType = (type) => (type === "INCOME" ? props.incomeGroups : props.expenseGroups);
const allCategoriesFlat = computed(() => [
  ...props.expenseCategories,
  ...props.incomeCategories,
  ...props.expenseGroups,
  ...props.incomeGroups,
]);
const catVisual = (key) => {
  const v = getCategoryVisual(key, [
    ...props.expenseCategories,
    ...props.incomeCategories,
    ...props.expenseGroups,
    ...props.incomeGroups,
  ]);
  return { ...v, bg: resolveBadgeBg(v.color, v.bg, isDarkTheme.value) };
};

const categoryTree = computed(() =>
  buildCategoryTree(form.value.type, categoriesForType(form.value.type), groupsForType(form.value.type))
);
const activeGroup = computed(() => {
  const tree = categoryTree.value;
  if (!tree.length) return null;
  return tree.find((g) => g.key === parentKey.value) || tree[0];
});
const categoryBreadcrumb = computed(() => {
  const grpName = activeGroup.value?.name || "";
  const catName = form.value.categoryName || "";
  if (grpName && catName && grpName !== catName) return `${grpName} / ${catName}`;
  return catName || grpName || "未选择";
});

const syncParentByCategory = (type, categoryKey) => {
  const resolved = resolveCategoryParentKey(type, categoryKey, categoriesForType(type), groupsForType(type));
  const groups = groupsForType(type);
  parentKey.value = groups.some((g) => g.key === resolved)
    ? resolved
    : groups[0]?.key || (type === "INCOME" ? "cat_work_income" : "cat_food");
};

const openCreateForm = (defaultRecurring = false) => {
  editingId.value = null;
  const isRecurring = defaultRecurring === true;
  const preferredKey = isRecurring ? "housing" : "transport";
  const preferred =
    props.expenseCategories.find((c) => c.key === preferredKey) ||
    props.expenseCategories[0] ||
    DEFAULT_EXPENSE_CATEGORIES[0];
  form.value = {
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
  syncParentByCategory("EXPENSE", preferred.key);
  createMode.value = true;
};

const openEditForm = (tpl) => {
  if (!tpl?.id) return;
  const type = tpl.type === "INCOME" ? "INCOME" : "EXPENSE";
  const pool = categoriesForType(type);
  const matchedCat = pool.find((c) => c.key === tpl.categoryKey) || pool[0];
  const categoryKey = tpl.categoryKey || matchedCat?.key || (type === "INCOME" ? "salary" : "housing");
  const categoryName = tpl.categoryName || matchedCat?.name || (type === "INCOME" ? "工资" : "居家水电");
  editingId.value = tpl.id;
  form.value = {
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
  syncParentByCategory(type, categoryKey);
  createMode.value = true;
};

watch(
  () => props.visible,
  (val) => {
    if (!val) {
      createMode.value = false;
      editingId.value = null;
      return;
    }
    if (props.initialCreateMode) {
      openCreateForm(false);
    } else {
      createMode.value = false;
      editingId.value = null;
      selectedIds.value = props.initialPreselectPending
        ? (props.templates || []).filter((t) => t.recurring && !t.appliedThisMonth).map((t) => t.id)
        : [];
    }
  },
  { immediate: true }
);

const cancelForm = () => {
  createMode.value = false;
  editingId.value = null;
};

const switchType = (nextType) => {
  if (form.value.type === nextType) return;
  form.value.type = nextType;
  const tree = buildCategoryTree(nextType, categoriesForType(nextType), groupsForType(nextType));
  const firstGroup = tree[0];
  if (firstGroup) {
    parentKey.value = firstGroup.key;
    const firstSub = firstGroup.children?.[0];
    if (firstSub) {
      form.value.categoryKey = firstSub.key;
      form.value.categoryName = firstSub.name;
    }
  }
};

const selectGroup = (group) => {
  if (!group) return;
  parentKey.value = group.key;
  const children = group.children || [];
  if (children.length) {
    if (!children.some((c) => c.key === form.value.categoryKey)) {
      pickCategory(children[0]);
    }
  } else {
    pickCategory({ key: group.key, name: group.name, parentKey: group.key });
  }
};

const pickCategory = (cat) => {
  form.value.categoryKey = cat.key;
  form.value.categoryName = cat.name;
  if (cat.parentKey) parentKey.value = cat.parentKey;
};

const toggleSelect = (id) => {
  const idx = selectedIds.value.indexOf(id);
  if (idx >= 0) selectedIds.value.splice(idx, 1);
  else selectedIds.value.push(id);
};

const submitForm = async () => {
  if (saving.value) return;
  const name = form.value.name.trim();
  const amount = Number(form.value.amount);
  if (!name) {
    uni.showToast({ title: "请填写模板名称", icon: "none" });
    return;
  }
  if (!Number.isFinite(amount) || amount <= 0) {
    uni.showToast({ title: "请输入大于 0 的金额", icon: "none" });
    return;
  }
  saving.value = true;
  const isEditing = Boolean(editingId.value);
  const payload = {
    bookId: props.bookId,
    name,
    type: form.value.type,
    amount: Number(amount.toFixed(2)),
    categoryKey: form.value.categoryKey,
    categoryName: form.value.categoryName,
    title: name,
    note: (form.value.note || "").trim(),
    paymentMethod: form.value.paymentMethod,
    recurring: form.value.recurring,
    dayOfMonth: form.value.recurring ? Math.max(1, Math.min(31, Number(form.value.dayOfMonth) || 1)) : null,
  };
  try {
    if (isEditing) {
      await api.ledger.updateTemplate(editingId.value, payload);
      uni.showToast({ title: "模板已更新", icon: "success" });
    } else {
      await api.ledger.createTemplate(payload);
      uni.showToast({ title: "模板已保存", icon: "success" });
    }
    editingId.value = null;
    createMode.value = false;
    selectedIds.value = [];
    emit("refresh-templates");
  } catch (_) {
  } finally {
    saving.value = false;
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
        selectedIds.value = selectedIds.value.filter((id) => id !== tpl.id);
        emit("refresh-templates");
      } catch (_) {}
    },
  });
};

const applySelected = async () => {
  if (applying.value || !selectedIds.value.length) return;
  applying.value = true;
  try {
    const liveToday = formatDateISO(new Date()) || props.todayISO;
    const entryDate = props.isCurrentMonth ? liveToday : formatDateISO(props.year, props.month, 1);
    const created = await api.ledger.applyTemplates({
      bookId: props.bookId,
      templateIds: selectedIds.value,
      entryDate,
    });
    uni.showToast({ title: `已入账 ${created?.length || selectedIds.value.length} 笔`, icon: "success" });
    emit("applied");
  } catch (_) {
  } finally {
    applying.value = false;
  }
};
</script>

<style lang="scss" scoped>
.check-box {
  width: 40rpx;
  height: 40rpx;
  border-radius: 50%;
  border: 3rpx solid var(--theme-input-border, #c8d8e6);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-accent-text, #fff);
  flex-shrink: 0;
}
.check-box.on {
  background: var(--theme-accent, #ff6b9d);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.tpl-card {
  display: flex;
  align-items: center;
  gap: 14rpx;
  padding: 18rpx 16rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f8fbfd);
  border: 2rpx solid transparent;
  margin-bottom: 14rpx;
}
.tpl-card.checked {
  background: var(--theme-badge-bg, #fff2f7);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.tpl-main {
  flex: 1;
  min-width: 0;
}
.tpl-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10rpx;
}
.tpl-name {
  font-size: 27rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2c3e50);
}
.tpl-amt {
  font-size: 28rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2c3e50);
}
.tpl-amt.income {
  color: var(--theme-inc-color, #16a34a);
}
.tpl-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8rpx;
  margin-top: 8rpx;
}
.tag-cat {
  font-size: 20rpx;
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #eef4fa);
  color: var(--theme-text-sub, #4b6884);
  font-weight: 600;
}
.tag-recurring {
  font-size: 20rpx;
  padding: 2rpx 10rpx;
  border-radius: 8rpx;
  background: var(--theme-badge-bg, #e0f2fe);
  color: var(--theme-badge-text, #0369a1);
  font-weight: 600;
}
.tag-quick-pill {
  font-size: 20rpx;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #eef6ff);
  color: var(--theme-badge-text, #2563eb);
  font-weight: 600;
}
.tag-applied {
  font-size: 20rpx;
  padding: 2rpx 10rpx;
  border-radius: 8rpx;
  background: rgba(16, 185, 129, 0.16);
  color: var(--theme-inc-color, #15803d);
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
  background: var(--theme-card-solid, #edf4fb);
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
.tpl-mode-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12rpx;
  margin-bottom: 20rpx;
}
.tpl-mode-card {
  padding: 14rpx 16rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f8fc);
  border: 2rpx solid var(--theme-input-border, #e4edf5);
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.tpl-mode-card.active {
  background: var(--theme-badge-bg, #fff1f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.tpl-mode-title {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
}
.tpl-mode-card.active .tpl-mode-title {
  color: var(--theme-badge-text, #d64580);
}
.tpl-mode-desc {
  font-size: 20rpx;
  color: var(--theme-text-muted, #7c95aa);
  line-height: 1.35;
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
  background: var(--theme-surface-soft, #f4f7fb);
  border: 1.5rpx solid var(--theme-input-border, #e2ebf2);
  color: var(--theme-text-sub, #4b6884);
  font-size: 23rpx;
  font-weight: 600;
}
.custom-parent-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #d64580);
  font-weight: 700;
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
.pay-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.pay-chip {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  font-size: 24rpx;
  color: var(--theme-text-sub, #5a7c9a);
}
.pay-chip.active {
  background: var(--theme-accent, #5a7c9a);
  color: var(--theme-accent-text, #fff);
  font-weight: 600;
}
.form-row-hint {
  display: block;
  margin-top: 8rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a8da0);
  line-height: 1.45;
}
</style>
