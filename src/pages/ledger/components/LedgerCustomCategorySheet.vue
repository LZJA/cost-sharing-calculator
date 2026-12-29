<template>
  <view v-if="visible" class="modal-mask ledger-sheet-root">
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
                <text class="custom-level-desc">如：养车、育儿、追星</text>
              </view>
              <view
                class="custom-level-tab"
                :class="{ active: form.level === 'CATEGORY' }"
                @tap="form.level = 'CATEGORY'"
              >
                <text class="custom-level-title">二级子类</text>
                <text class="custom-level-desc">如：火锅、美甲、盲盒</text>
              </view>
            </view>

            <!-- 对齐参考图：左侧方形图标选择框 + 右侧名称输入 & 类目库/相册快捷按钮 -->
            <view class="icon-name-row">
              <view class="icon-pick-square" @tap="libraryVisible = true">
                <CategoryIcon
                  v-if="form.hasPickedIcon"
                  :category-key="form.iconName || 'cat_other_expense'"
                  :icon-name="form.iconName"
                  :icon-url="form.iconUrl"
                  :type="form.type"
                  :size="80"
                  radius="18rpx"
                />
                <view v-else class="icon-pick-q-circle">
                  <text class="icon-pick-q">?</text>
                </view>
                <text class="icon-pick-square-tip">{{ form.hasPickedIcon ? "更换图标" : "点击选择" }}</text>
              </view>

              <view class="icon-name-right">
                <text class="form-row-label">
                  {{ form.level === "GROUP" ? "一级大类名称（建议 4 字内）" : "二级分类名称（建议 4 字内）" }}
                </text>
                <input
                  v-model="form.name"
                  maxlength="12"
                  :cursor-spacing="24"
                  class="form-row-input"
                  :placeholder="form.level === 'GROUP' ? '输入名称，或选类目库自动填充' : '输入名称，或选类目库自动填充'"
                />
                <view class="icon-action-pills">
                  <view class="icon-action-pill primary" @tap="libraryVisible = true">
                    <text>类目图片库</text>
                  </view>
                  <view class="icon-action-pill" @tap="pickAlbumImage">
                    <text>{{ uploading ? "上传中…" : "相册图片" }}</text>
                  </view>
                </view>
              </view>
            </view>

            <template v-if="form.level !== 'GROUP'">
              <view class="section-head-row">
                <text class="section-label compact">所属一级大类</text>
                <text
                  v-if="groupsForType(form.type).length > 4"
                  class="section-toggle-txt"
                  @tap="parentsExpanded = !parentsExpanded"
                >{{ parentsExpanded ? "收起" : `展开全部 (${groupsForType(form.type).length})` }}</text>
              </view>
              <view v-if="parentsExpanded" class="custom-parent-chips">
                <view
                  v-for="grp in groupsForType(form.type)"
                  :key="grp.key"
                  class="custom-parent-chip"
                  :class="{ active: form.parentKey === grp.key }"
                  @tap="form.parentKey = grp.key"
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
              <scroll-view v-else class="custom-parent-scroll" scroll-x :show-scrollbar="false">
                <view class="custom-parent-scroll-row">
                  <view
                    v-for="grp in groupsForType(form.type)"
                    :key="grp.key"
                    class="custom-parent-chip nowrap"
                    :class="{ active: form.parentKey === grp.key }"
                    @tap="form.parentKey = grp.key"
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
              </scroll-view>
            </template>

            <text class="section-label">已创建的自定义分类（{{ currentTypeCustomItems.length }}）</text>
            <view v-if="!currentTypeCustomItems.length" class="empty-inline-card compact">
              <text class="empty-inline-desc">暂无自定义分类，点选上方「类目图片库」或上传相册图即可快速新增</text>
            </view>
            <view v-else class="custom-cat-list">
              <view v-for="c in currentTypeCustomItems" :key="`${c.level}-${c.id}`" class="custom-cat-row">
                <view class="custom-cat-left">
                  <CategoryIcon
                    :category-key="c.key"
                    :parent-key="c.level === 'CATEGORY' ? (c.parentKey || '') : ''"
                    :icon-name="c.iconName || ''"
                    :icon-url="c.iconUrl || ''"
                    :type="form.type"
                    :size="56"
                    radius="50%"
                  />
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

    <CategoryIconLibrarySheet
      :visible="libraryVisible"
      :selected-icon-id="form.iconName"
      :selected-icon-url="form.iconUrl"
      :initial-section="matchedLibrarySection"
      @close="libraryVisible = false"
      @select="onSelectFromLibrary"
    />
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import CategoryIcon from "@/components/CategoryIcon/CategoryIcon.vue";
import CategoryIconLibrarySheet from "@/components/CategoryIconLibrarySheet/CategoryIconLibrarySheet.vue";
import { uploadImageWithCompress } from "@/utils/uploadImage.js";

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

const saving = ref(false);
const uploading = ref(false);
const libraryVisible = ref(false);
const parentsExpanded = ref(false);

const PARENT_SECTION_MAP = {
  cat_food: "food",
  cat_beauty: "beauty",
  cat_life: "life",
  cat_housing: "home",
  cat_shopping: "shopping",
  cat_travel: "travel",
  cat_leisure: "leisure",
  cat_social: "social",
  cat_trip: "trip",
  cat_medical: "medical",
  cat_education: "education",
  cat_pet: "pet",
  cat_finance: "income",
  cat_other_expense: "other",
};

const matchedLibrarySection = computed(() => {
  if (form.value.type === "INCOME") return "income";
  if (form.value.level === "GROUP") return "default";
  return PARENT_SECTION_MAP[String(form.value.parentKey || "").toLowerCase()] || "default";
});

const form = ref({
  type: "EXPENSE",
  level: "CATEGORY",
  parentKey: "cat_food",
  name: "",
  iconName: "cat_other_expense",
  iconUrl: "",
  hasPickedIcon: false,
  color: "#ff6b9d",
  bgColor: "#fff0f6",
});

const categoriesForType = (type) => (type === "INCOME" ? props.incomeCategories : props.expenseCategories);
const groupsForType = (type) => (type === "INCOME" ? props.incomeGroups : props.expenseGroups);

const currentTypeCustomItems = computed(() => {
  const customGroups = groupsForType(form.value.type)
    .filter((g) => g && g.custom)
    .map((g) => ({
      id: g.id,
      key: g.key,
      name: g.name,
      iconName: g.iconName,
      iconUrl: g.iconUrl,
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
      iconName: defaultType === "INCOME" ? "cat_other_income" : "cat_other_expense",
      iconUrl: "",
      hasPickedIcon: false,
      color: "#ff6b9d",
      bgColor: "#fff0f6",
    };
    libraryVisible.value = false;
  },
  { immediate: true }
);

const switchType = (nextType) => {
  if (form.value.type === nextType) return;
  form.value.type = nextType;
  form.value.parentKey =
    groupsForType(nextType)[0]?.key || (nextType === "INCOME" ? "cat_work_income" : "cat_food");
  if (!form.value.hasPickedIcon) {
    form.value.iconName = nextType === "INCOME" ? "cat_other_income" : "cat_other_expense";
  }
};

const onSelectFromLibrary = (payload) => {
  if (!payload) return;
  if (payload.iconId) form.value.iconName = payload.iconId;
  if (payload.iconUrl) form.value.iconUrl = payload.iconUrl;
  form.value.hasPickedIcon = true;
  if (!String(form.value.name || "").trim() && payload.label) {
    form.value.name = String(payload.label).slice(0, 12);
  }
};

const pickAlbumImage = () => {
  if (uploading.value) return;
  uni.chooseImage({
    count: 1,
    sizeType: ["compressed"],
    sourceType: ["album", "camera"],
    success: async (res) => {
      const path = res?.tempFilePaths?.[0];
      if (!path) return;
      uploading.value = true;
      try {
        const uploaded = await uploadImageWithCompress(path, {
          folder: "category-icons",
          maxWidth: 240,
          maxHeight: 240,
          quality: 86,
          needCompress: true,
        });
        const url = typeof uploaded === "string" ? uploaded : uploaded?.fileID || uploaded?.url || "";
        if (url) {
          form.value.iconUrl = url;
          form.value.hasPickedIcon = true;
        }
      } catch (e) {
        uni.showToast({ title: e?.message || "图片上传失败", icon: "none" });
      } finally {
        uploading.value = false;
      }
    },
  });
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
      iconName: form.value.iconName || (form.value.type === "INCOME" ? "cat_other_income" : "cat_other_expense"),
      color: form.value.color,
      bgColor: form.value.bgColor,
      iconUrl: form.value.iconUrl || null,
    });
    form.value.name = "";
    form.value.iconUrl = "";
    form.value.hasPickedIcon = false;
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
.icon-name-row {
  display: flex;
  align-items: flex-start;
  gap: 18rpx;
  margin-bottom: 22rpx;
}
.icon-pick-square {
  width: 144rpx;
  height: 152rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f5f8fc);
  border: 2rpx dashed var(--theme-input-border, #cbd5e1);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  flex-shrink: 0;
}
.icon-pick-q-circle {
  width: 68rpx;
  height: 68rpx;
  border-radius: 50%;
  background: rgba(148, 163, 184, 0.28);
  display: flex;
  align-items: center;
  justify-content: center;
}
.icon-pick-q {
  font-size: 36rpx;
  font-weight: 800;
  color: #ffffff;
}
.icon-pick-square-tip {
  font-size: 20rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #64748b);
}
.icon-name-right {
  flex: 1;
  min-width: 0;
}
.icon-action-pills {
  display: flex;
  gap: 10rpx;
  margin-top: 12rpx;
}
.icon-action-pill {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 600;
  background: var(--theme-surface-soft, #f1f5f9);
  border: 1.5rpx solid var(--theme-input-border, #e2e8f0);
  color: var(--theme-text-sub, #475569);
}
.icon-action-pill.primary {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #d64580);
}
.section-head-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 18rpx 0 10rpx;
}
.section-label.compact {
  margin: 0;
}
.section-toggle-txt {
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-accent-solid, #ff6b9d);
}
.custom-parent-scroll {
  width: 100%;
  white-space: nowrap;
  margin-bottom: 18rpx;
}
.custom-parent-scroll-row {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  padding: 2rpx 2rpx 6rpx;
}
.custom-parent-chip.nowrap {
  flex-shrink: 0;
  white-space: nowrap;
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
  gap: 8rpx;
  padding: 8rpx 16rpx;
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
