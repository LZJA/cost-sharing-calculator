<template>
  <view v-if="visible" class="modal-mask ledger-sheet-root">
    <view class="modal-backdrop" @tap="$emit('close')"></view>
    <view class="modal-sheet tall-sheet">
      <view class="sheet-header">
        <view>
          <view class="sheet-title-row">
            <AppIcon name="target" color="#ff6b9d" :size="34" />
            <text class="sheet-title">月度预算设置</text>
          </view>
          <text class="sheet-sub">{{ bookName || "个人账本" }} · 超 80% 橙色预警，超支红色提醒</text>
        </view>
        <text class="sheet-close" @tap="$emit('close')">✕</text>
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
                  :cursor-spacing="24"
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
                  <CategoryIcon
                    :category-key="grp.key"
                    :icon-name="grp.iconName || ''"
                    :icon-url="grp.iconUrl || ''"
                    :size="48"
                    radius="50%"
                  />
                  <text class="cat-budget-name">{{ grp.name }}</text>
                </view>
                <input
                  v-if="editingBudgetKey === grp.key"
                  v-model="budgetForm.categories[grp.key]"
                  type="digit"
                  :focus="true"
                  :cursor-spacing="24"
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
</template>

<script setup>
import { ref, watch } from "vue";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import CategoryIcon from "@/components/CategoryIcon/CategoryIcon.vue";
import { getCategoryVisual } from "@/utils/icons.js";
import { resolveBadgeBg, useAppTheme } from "@/utils/theme.js";

const { isDarkTheme } = useAppTheme();

const props = defineProps({
  visible: { type: Boolean, default: false },
  bookId: { type: [Number, String], default: null },
  bookName: { type: String, default: "个人账本" },
  budget: { type: Object, default: null },
  expenseGroups: { type: Array, default: () => [] },
  allCategories: { type: Array, default: () => [] },
  allGroups: { type: Array, default: () => [] },
});

const emit = defineEmits(["close", "saved"]);

const savingBudget = ref(false);
const editingBudgetKey = ref("");
const budgetForm = ref({ monthlyBudget: "", categories: {} });

const catVisual = (key) => {
  const v = getCategoryVisual(key, [...props.allCategories, ...props.allGroups]);
  return { ...v, bg: resolveBadgeBg(v.color, v.bg, isDarkTheme.value) };
};

watch(
  () => props.visible,
  (val) => {
    if (!val) {
      editingBudgetKey.value = "";
      return;
    }
    const b = props.budget;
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
    editingBudgetKey.value = "";
  },
  { immediate: true }
);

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
      bookId: props.bookId,
      monthlyBudget: monthly > 0 ? Number(monthly.toFixed(2)) : 0,
      categoryBudgets,
    });
    uni.showToast({ title: "预算已保存", icon: "success" });
    emit("saved");
  } catch (_) {
  } finally {
    savingBudget.value = false;
  }
};
</script>

<style lang="scss" scoped>
.manual-amount-card {
  display: flex;
  align-items: center;
  background: var(--theme-input-bg, #f8fafc);
  border: 2rpx solid var(--theme-input-border, #e6eef5);
  border-radius: 20rpx;
  padding: 14rpx 20rpx;
  margin-bottom: 12rpx;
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
.cat-budget-list {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}
.cat-budget-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12rpx 16rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f8fbfd);
}
.cat-budget-left {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.cat-budget-name {
  font-size: 26rpx;
  font-weight: 600;
  color: var(--theme-text-main, #334e68);
}
.cat-budget-input,
.cat-budget-display {
  width: 180rpx;
  box-sizing: border-box;
  text-align: right;
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2c3e50);
  padding: 8rpx 14rpx;
  border-radius: 12rpx;
  background: var(--theme-input-bg, #ffffff);
  border: 1rpx solid var(--theme-input-border, #e2e8f0);
  line-height: 36rpx;
  min-height: 54rpx;
}
.cat-budget-display.empty {
  color: var(--theme-text-muted, #9fb0c0);
  font-weight: 500;
}
</style>
