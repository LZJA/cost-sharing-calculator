<template>
  <view v-if="visible" class="modal-mask">
    <view class="modal-backdrop" @tap="$emit('close')"></view>
    <view class="modal-sheet tall-sheet">
      <view class="sheet-header">
        <view>
          <view class="sheet-title-row">
            <AppIcon name="tag" color="#ff6b9d" :size="34" />
            <text class="sheet-title">自定义分类管理</text>
          </view>
          <text class="sheet-sub">新增后会自动参与手动记账与语音/文字速记</text>
        </view>
        <text class="sheet-close" @tap="$emit('close')">✕</text>
      </view>
      <view class="sheet-body-wrap">
        <scroll-view class="sheet-body-scroll" scroll-y>
          <view class="sheet-body-inner">
            <view class="manual-type-tabs">
              <view class="manual-type-tab" :class="{ active: form.type === 'EXPENSE' }" @tap="switchType('EXPENSE')">支出分类</view>
              <view class="manual-type-tab income" :class="{ active: form.type === 'INCOME' }" @tap="switchType('INCOME')">收入分类</view>
            </view>

            <view class="custom-level-tabs">
              <view
                class="custom-level-tab"
                :class="{ active: form.level === 'GROUP' }"
                @tap="form.level = 'GROUP'"
              >
                <text class="custom-level-title">一级大类</text>
                <text class="custom-level-desc">如：养车、育儿、美妆</text>
              </view>
              <view
                class="custom-level-tab"
                :class="{ active: form.level === 'CATEGORY' }"
                @tap="form.level = 'CATEGORY'"
              >
                <text class="custom-level-title">二级子类</text>
                <text class="custom-level-desc">如：夜宵、洗车、护肤</text>
              </view>
            </view>

            <view class="form-row">
              <text class="form-row-label">
                {{ form.level === "GROUP" ? "新一级大类名称（如：养车、育儿、美妆）" : "新二级分类名称（如：夜宵、早餐、洗车、护肤）" }}
              </text>
              <input
                v-model="form.name"
                maxlength="12"
                class="form-row-input"
                :placeholder="form.level === 'GROUP' ? '输入 1-12 字一级大类名称' : '输入 1-12 字二级分类名称'"
              />
            </view>

            <template v-if="form.level !== 'GROUP'">
              <text class="section-label">所属一级大类（统计时自动汇总至该大类）</text>
              <view class="custom-parent-chips">
                <view
                  v-for="grp in groupsForType(form.type)"
                  :key="grp.key"
                  class="custom-parent-chip"
                  :class="{ active: form.parentKey === grp.key }"
                  @tap="form.parentKey = grp.key"
                >
                  <AppIcon :name="catVisual(grp.key).icon" :color="form.parentKey === grp.key ? '#d64580' : catVisual(grp.key).color" :size="22" />
                  <text>{{ grp.name }}</text>
                </view>
              </view>
            </template>

            <text class="section-label">选择图标（{{ visibleCustomIcons.length }}个）</text>
            <scroll-view
              class="icon-group-tabs-scroll"
              scroll-x
              scroll-with-animation
              :scroll-left="iconGroupScrollLeft"
              :show-scrollbar="false"
              @scroll="onIconGroupScroll"
            >
              <view class="icon-group-tabs">
                <view
                  id="icon-group-tab-all"
                  class="icon-group-tab"
                  :class="{ active: customIconGroupKey === 'all' }"
                  @tap="selectCustomIconGroup('all')"
                >全部</view>
                <view
                  v-for="grp in customIconGroups"
                  :key="grp.key"
                  :id="'icon-group-tab-' + grp.key"
                  class="icon-group-tab"
                  :class="{ active: customIconGroupKey === grp.key }"
                  @tap="selectCustomIconGroup(grp.key)"
                >{{ grp.label }}</view>
              </view>
            </scroll-view>
            <view class="custom-icon-grid">
              <view
                v-for="ic in visibleCustomIcons"
                :key="ic.name"
                class="custom-icon-cell"
                :class="{ active: form.iconName === ic.name }"
                @tap="form.iconName = ic.name"
              >
                <AppIcon :name="ic.name" :color="form.iconName === ic.name ? form.color : '#5a7c9a'" :size="30" />
                <text class="custom-icon-label">{{ ic.label }}</text>
              </view>
            </view>

            <text class="section-label">选择配色</text>
            <view class="custom-color-row">
              <view
                v-for="c in customColorOptions"
                :key="c.color"
                class="custom-color-dot"
                :class="{ active: form.color === c.color }"
                :style="{ background: c.color }"
                @tap="pickColor(c)"
              ></view>
            </view>

            <text class="section-label">已创建的自定义分类（{{ currentTypeCustomItems.length }}）</text>
            <view v-if="!currentTypeCustomItems.length" class="empty-inline-card compact">
              <text class="empty-inline-desc">暂无自定义分类，选择一级大类或二级子类后点击下方按钮即可添加</text>
            </view>
            <view v-else class="custom-cat-list">
              <view v-for="c in currentTypeCustomItems" :key="`${c.level}-${c.id}`" class="custom-cat-row">
                <view class="custom-cat-left">
                  <view class="cat-mini-badge" :style="{ background: c.bgColor || '#fff0f6' }">
                    <AppIcon :name="c.iconName || 'tag'" :color="c.color || '#ff6b9d'" :size="28" />
                  </view>
                  <view class="custom-cat-copy">
                    <view class="custom-cat-title-line">
                      <text class="custom-cat-name">{{ c.name }}</text>
                      <text class="custom-level-badge" :class="{ group: c.level === 'GROUP' }">
                        {{ c.level === "GROUP" ? "一级大类" : "二级子类" }}
                      </text>
                    </view>
                    <text class="custom-cat-parent">
                      {{ c.level === "GROUP" ? "支持直接记账，也可在其下继续新增二级子类" : `归属：${c.parentName || "其他"}` }}
                    </text>
                  </view>
                </view>
                <view class="tpl-del-btn" @tap="removeCategory(c)">
                  <AppIcon name="trash" color="#a0b0c0" :size="26" />
                </view>
              </view>
            </view>
          </view>
        </scroll-view>
      </view>
      <view class="sheet-footer">
        <button class="sheet-btn secondary" @tap="$emit('close')">关闭</button>
        <button class="sheet-btn primary" :loading="saving" :disabled="saving" @tap="submitCreate">
          {{ form.level === "GROUP" ? "添加一级大类" : "添加二级分类" }}
        </button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, getCurrentInstance, nextTick, ref, watch } from "vue";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import {
  CUSTOM_CATEGORY_COLOR_OPTIONS,
  CUSTOM_CATEGORY_ICON_GROUPS,
  getCategoryVisual,
} from "@/utils/icons.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  bookId: { type: [Number, String], default: null },
  initialType: { type: String, default: "EXPENSE" },
  initialParentKey: { type: String, default: "" },
  initialLevel: { type: String, default: "CATEGORY" },
  expenseCategories: { type: Array, default: () => [] },
  incomeCategories: { type: Array, default: () => [] },
  expenseGroups: { type: Array, default: () => [] },
  incomeGroups: { type: Array, default: () => [] },
});

const emit = defineEmits(["close", "created", "deleted"]);

const instance = getCurrentInstance();
const customIconGroups = CUSTOM_CATEGORY_ICON_GROUPS;
const customColorOptions = CUSTOM_CATEGORY_COLOR_OPTIONS;

const saving = ref(false);
const customIconGroupKey = ref("all");
const iconGroupScrollLeft = ref(0);
let actualIconGroupScrollLeft = 0;

const form = ref({
  type: "EXPENSE",
  level: "CATEGORY",
  parentKey: "cat_food",
  name: "",
  iconName: "tag",
  color: "#ff6b9d",
  bgColor: "#fff0f6",
});

const categoriesForType = (type) => (type === "INCOME" ? props.incomeCategories : props.expenseCategories);
const groupsForType = (type) => (type === "INCOME" ? props.incomeGroups : props.expenseGroups);
const catVisual = (key) =>
  getCategoryVisual(key, [
    ...props.expenseCategories,
    ...props.incomeCategories,
    ...props.expenseGroups,
    ...props.incomeGroups,
  ]);

const visibleCustomIcons = computed(() => {
  if (customIconGroupKey.value === "all") {
    return customIconGroups.flatMap((g) => g.items);
  }
  const found = customIconGroups.find((g) => g.key === customIconGroupKey.value);
  return found ? found.items : customIconGroups.flatMap((g) => g.items);
});

const currentTypeCustomItems = computed(() => {
  const customGroups = groupsForType(form.value.type)
    .filter((g) => g && g.custom)
    .map((g) => ({
      id: g.id,
      key: g.key,
      name: g.name,
      iconName: g.iconName,
      color: g.color,
      bgColor: g.bgColor,
      level: "GROUP",
      parentName: "",
    }));
  const customSubs = categoriesForType(form.value.type)
    .filter((c) => c && c.custom)
    .map((c) => ({ ...c, level: "CATEGORY" }));
  return [...customGroups, ...customSubs];
});

watch(
  () => props.visible,
  (val) => {
    if (!val) return;
    const defaultType = props.initialType === "INCOME" ? "INCOME" : "EXPENSE";
    const defaultGroups = groupsForType(defaultType);
    const validPreset =
      typeof props.initialParentKey === "string" && defaultGroups.some((g) => g.key === props.initialParentKey)
        ? props.initialParentKey
        : defaultGroups[0]?.key || "cat_food";
    form.value = {
      type: defaultType,
      level: props.initialLevel === "GROUP" ? "GROUP" : "CATEGORY",
      parentKey: validPreset,
      name: "",
      iconName: "tag",
      color: "#ff6b9d",
      bgColor: "#fff0f6",
    };
    customIconGroupKey.value = "all";
    iconGroupScrollLeft.value = 0;
    actualIconGroupScrollLeft = 0;
  },
  { immediate: true }
);

const onIconGroupScroll = (e) => {
  actualIconGroupScrollLeft = Number(e?.detail?.scrollLeft || 0);
};

const scrollIconGroupToCenter = (selectorId) => {
  nextTick(() => {
    try {
      const query = uni.createSelectorQuery().in(instance?.proxy);
      query.select(".icon-group-tabs-scroll").boundingClientRect();
      query.select(".icon-group-tabs-scroll").scrollOffset();
      query.select(`#${selectorId}`).boundingClientRect();
      query.exec((res) => {
        const scrollRect = res?.[0];
        const scrollOffset = res?.[1];
        const itemRect = res?.[2];
        if (!scrollRect || !itemRect) return;
        const currentLeft = scrollOffset?.scrollLeft ?? actualIconGroupScrollLeft;
        const itemCenter = currentLeft + (itemRect.left - scrollRect.left) + itemRect.width / 2;
        const targetLeft = Math.max(0, Math.round(itemCenter - scrollRect.width / 2));
        if (targetLeft === iconGroupScrollLeft.value) {
          iconGroupScrollLeft.value = Math.max(0, Math.round(currentLeft));
          nextTick(() => {
            iconGroupScrollLeft.value = targetLeft;
          });
        } else {
          iconGroupScrollLeft.value = targetLeft;
        }
      });
    } catch (_) {}
  });
};

const selectCustomIconGroup = (key) => {
  customIconGroupKey.value = key;
  scrollIconGroupToCenter(key === "all" ? "icon-group-tab-all" : `icon-group-tab-${key}`);
};

const switchType = (nextType) => {
  if (form.value.type === nextType) return;
  form.value.type = nextType;
  form.value.parentKey =
    groupsForType(nextType)[0]?.key || (nextType === "INCOME" ? "cat_work_income" : "cat_food");
};

const pickColor = (item) => {
  form.value.color = item.color;
  form.value.bgColor = item.bg;
};

const submitCreate = async () => {
  if (saving.value) return;
  const name = form.value.name.trim();
  const isGroup = form.value.level === "GROUP";
  if (!name) {
    uni.showToast({ title: isGroup ? "请输入一级大类名称" : "请输入二级分类名称", icon: "none" });
    return;
  }
  saving.value = true;
  try {
    const created = await api.ledger.createCustomCategory({
      bookId: props.bookId,
      type: form.value.type,
      level: form.value.level,
      parentKey: isGroup ? undefined : form.value.parentKey,
      name,
      iconName: form.value.iconName,
      color: form.value.color,
      bgColor: form.value.bgColor,
    });
    form.value.name = "";
    if (isGroup && created?.key) {
      form.value.parentKey = created.key;
    }
    emit("created", { created, isGroup, type: form.value.type, name });
    uni.showToast({ title: `已添加${isGroup ? "大类" : ""}「${name}」`, icon: "success" });
  } catch (_) {
  } finally {
    saving.value = false;
  }
};

const removeCategory = (cat) => {
  const isGroup = cat?.level === "GROUP";
  uni.showModal({
    title: isGroup ? "删除自定义一级大类" : "删除自定义分类",
    content: isGroup
      ? `确定删除一级大类「${cat.name}」吗？其下自定义子类将自动归入「其他」，历史账单不受影响。`
      : `确定删除「${cat.name}」吗？（已记入的旧账单仍会保留）`,
    confirmColor: "#ff6b9d",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.deleteCustomCategory(cat.id);
        emit("deleted");
        uni.showToast({ title: "已删除", icon: "success" });
      } catch (_) {}
    },
  });
};
</script>

<style lang="scss" scoped>
@import "./sheet-base.scss";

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
.custom-level-tabs {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12rpx;
  margin-bottom: 20rpx;
}
.custom-level-tab {
  padding: 14rpx 16rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f8fc);
  border: 2rpx solid var(--theme-input-border, #e4edf5);
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.custom-level-tab.active {
  background: var(--theme-badge-bg, #fff1f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.custom-level-title {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
}
.custom-level-tab.active .custom-level-title {
  color: var(--theme-badge-text, #d64580);
}
.custom-level-desc {
  font-size: 20rpx;
  color: var(--theme-text-muted, #7c95aa);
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
.icon-group-tabs-scroll {
  width: 100%;
  margin-bottom: 14rpx;
  white-space: nowrap;
}
.icon-group-tabs {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  padding: 0 16rpx 4rpx 0;
}
.icon-group-tab {
  flex-shrink: 0;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f4f7fb);
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 22rpx;
  font-weight: 600;
}
.icon-group-tab.active {
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-weight: 700;
}
.custom-icon-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 10rpx;
  margin-bottom: 20rpx;
}
.custom-icon-cell {
  padding: 12rpx 4rpx 10rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f4f7fb);
  border: 2rpx solid transparent;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6rpx;
}
.custom-icon-cell.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.custom-icon-label {
  font-size: 19rpx;
  color: var(--theme-text-muted, #6b849c);
  line-height: 1.1;
}
.custom-icon-cell.active .custom-icon-label {
  color: var(--theme-badge-text, #d64580);
  font-weight: 700;
}
.custom-color-row {
  display: flex;
  flex-wrap: wrap;
  gap: 16rpx;
  margin-bottom: 22rpx;
}
.custom-color-dot {
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  border: 4rpx solid transparent;
}
.custom-color-dot.active {
  border-color: var(--theme-text-main, #2c3e50);
  transform: scale(1.08);
}
.custom-cat-list {
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}
.custom-cat-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12rpx 16rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f8fbfd);
}
.custom-cat-left {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.custom-cat-copy {
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.custom-cat-title-line {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.custom-cat-name {
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2c3e50);
}
.custom-level-badge {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #eef4fa);
  color: var(--theme-text-sub, #4b6884);
  font-size: 19rpx;
  font-weight: 700;
}
.custom-level-badge.group {
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
}
.custom-cat-parent {
  font-size: 20rpx;
  color: var(--theme-text-muted, #7c95aa);
  font-weight: 500;
}
.tpl-del-btn {
  padding: 10rpx;
  flex-shrink: 0;
}
</style>
