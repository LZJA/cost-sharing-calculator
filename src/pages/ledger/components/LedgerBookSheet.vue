<template>
  <view v-if="visible" class="modal-mask">
    <view class="modal-backdrop" @tap="handleClose"></view>
    <view class="modal-sheet tall-sheet">
      <view class="sheet-header">
        <view>
          <view class="sheet-title-row">
            <AppIcon name="book" color="#ff6b9d" :size="34" />
            <text class="sheet-title">{{ createBookMode ? "新建共享账本" : "切换记账本" }}</text>
          </view>
          <text class="sheet-sub">
            {{ createBookMode ? "新建后可通过微信邀请同伴一起记账与对账" : "个人私密账本与多人共享账本相互独立" }}
          </text>
        </view>
        <text class="sheet-close" @tap="handleClose">✕</text>
      </view>

      <view class="sheet-body-wrap">
        <scroll-view class="sheet-body-scroll" scroll-y>
          <view class="sheet-body-inner">
            <template v-if="!createBookMode">
              <view
                v-for="b in books"
                :key="b.id"
                class="book-option"
                :class="{ active: currentBook && String(currentBook.id) === String(b.id) }"
                @tap="$emit('switch', b)"
              >
                <view class="book-opt-badge" :style="{ background: bookVisual(b).bg }">
                  <AppIcon :name="bookVisual(b).icon" :color="bookVisual(b).color" :size="34" />
                </view>
                <view class="book-opt-info">
                  <view class="book-opt-top">
                    <text class="book-opt-name">{{ b.name }}</text>
                    <text v-if="currentBook && String(currentBook.id) === String(b.id)" class="book-cur-badge">当前</text>
                  </view>
                  <text class="book-opt-desc">
                    {{ b.personal ? "仅自己可见 · 个人私密账本" : `${b.memberCount}人共记 · ${b.currentRole === "OWNER" ? "我创建的" : "受邀加入"}${b.defaultCalculatorName ? ` · 默认分账：${b.defaultCalculatorName}` : ""}` }}
                  </text>
                </view>
                <text
                  v-if="!b.personal"
                  class="book-manage-link"
                  @tap.stop="$emit('manage', b.id)"
                >管理 ›</text>
              </view>

              <view class="book-option create-trigger" @tap="enterCreateMode">
                <view class="calc-icon-circle ai">
                  <AppIcon name="users" color="#ff6b9d" :size="36" />
                </view>
                <view class="book-opt-info">
                  <text class="book-opt-name">新建共享账本</text>
                  <text class="book-opt-desc">情侣生活、合租日常、旅行出游，邀请微信好友一起记</text>
                </view>
                <text class="calc-go">新建 ›</text>
              </view>

              <view class="account-entry-row" @tap="$emit('open-account')">
                <text class="account-entry-text">我的账号与称呼设置</text>
                <text class="account-entry-arrow">前往 ›</text>
              </view>
            </template>

            <template v-else>
              <text class="section-label">选择账本图标</text>
              <view class="book-icon-grid">
                <view
                  v-for="ic in bookIconOptions"
                  :key="ic"
                  class="book-icon-chip"
                  :class="{ active: newBookForm.icon === ic }"
                  @tap="newBookForm.icon = ic"
                >
                  <AppIcon :name="bookVisual({ icon: ic }).icon" :color="newBookForm.icon === ic ? '#ff6b9d' : bookVisual({ icon: ic }).color" :size="34" />
                </view>
              </view>

              <view class="form-row">
                <text class="form-row-label">共享账本名称</text>
                <input
                  v-model="newBookForm.name"
                  class="form-row-input"
                  maxlength="60"
                  placeholder="例如：两人小家、合租日常、厦门旅行"
                />
              </view>

              <view class="form-row">
                <text class="form-row-label">默认关联分账计算器（可选，便于月底一键结算）</text>
                <picker
                  mode="selector"
                  :range="createBookCalcLabels"
                  :value="createBookCalcIndex"
                  @change="onCreateBookCalcPick"
                >
                  <view class="form-row-picker">
                    <text>{{ createBookCalcLabels[createBookCalcIndex] || "暂不关联" }}</text>
                    <text class="iconfont icon-a-icon-down picker-caret"></text>
                  </view>
                </picker>
              </view>
            </template>
          </view>
        </scroll-view>
      </view>

      <view v-if="createBookMode" class="sheet-footer">
        <button class="sheet-btn secondary" @tap="createBookMode = false">返回列表</button>
        <button class="sheet-btn primary" :loading="creatingBook" :disabled="creatingBook" @tap="submitCreateBook">
          创建共享账本
        </button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { getBookVisual } from "@/utils/icons.js";
import { LEDGER_BOOK_ICONS } from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  books: { type: Array, default: () => [] },
  currentBook: { type: Object, default: null },
  calculators: { type: Array, default: () => [] },
  initialCreateMode: { type: Boolean, default: false },
});

const emit = defineEmits(["close", "switch", "created", "manage", "open-account", "request-calculators"]);

const bookIconOptions = LEDGER_BOOK_ICONS;
const createBookMode = ref(false);
const creatingBook = ref(false);
const newBookForm = ref({ name: "", icon: "💑", defaultCalculatorId: null });

const bookVisual = (book) => getBookVisual(book?.icon, book?.personal !== false);

const createBookCalcLabels = computed(() => [
  "暂不关联（结算时手动选择）",
  ...(props.calculators || []).map((c) => `${c.avatar || "📒"} ${c.name}`),
]);

const createBookCalcIndex = computed(() => {
  if (!newBookForm.value.defaultCalculatorId) return 0;
  const idx = (props.calculators || []).findIndex(
    (c) => String(c.id) === String(newBookForm.value.defaultCalculatorId)
  );
  return idx >= 0 ? idx + 1 : 0;
});

watch(
  () => props.visible,
  (val) => {
    if (val) {
      createBookMode.value = Boolean(props.initialCreateMode);
      newBookForm.value = { name: "", icon: "💑", defaultCalculatorId: null };
      if (props.initialCreateMode) emit("request-calculators");
    } else {
      createBookMode.value = false;
    }
  },
  { immediate: true }
);

const handleClose = () => {
  createBookMode.value = false;
  emit("close");
};

const enterCreateMode = () => {
  newBookForm.value = { name: "", icon: "💑", defaultCalculatorId: null };
  createBookMode.value = true;
  emit("request-calculators");
};

const onCreateBookCalcPick = (e) => {
  const idx = Number(e.detail.value || 0);
  newBookForm.value.defaultCalculatorId = idx <= 0 ? null : (props.calculators[idx - 1]?.id || null);
};

const submitCreateBook = async () => {
  if (creatingBook.value) return;
  const name = newBookForm.value.name.trim();
  if (!name) {
    uni.showToast({ title: "请填写共享账本名称", icon: "none" });
    return;
  }
  creatingBook.value = true;
  try {
    const payload = { name, icon: newBookForm.value.icon || "💑" };
    if (newBookForm.value.defaultCalculatorId) {
      payload.defaultCalculatorId = newBookForm.value.defaultCalculatorId;
    }
    const created = await api.ledger.createBook(payload);
    createBookMode.value = false;
    emit("created", created);
  } catch (_) {
  } finally {
    creatingBook.value = false;
  }
};
</script>

<style lang="scss" scoped>
@import "./sheet-base.scss";

.book-option {
  display: flex;
  align-items: center;
  gap: 18rpx;
  padding: 22rpx;
  border-radius: 22rpx;
  background: #f8fafc;
  border: 2rpx solid #e6eef5;
  margin-bottom: 16rpx;
}
.book-option.active {
  background: #fff4f8;
  border-color: #ff85ae;
}
.book-option.create-trigger {
  background: linear-gradient(135deg, #fff2f7 0%, #f1f9ff 100%);
  border: 2rpx dashed #ff9ab8;
}
.book-opt-badge {
  width: 68rpx;
  height: 68rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.book-opt-info {
  flex: 1;
  min-width: 0;
}
.book-opt-name {
  font-size: 29rpx;
  font-weight: 700;
  color: #334e68;
}
.book-cur-badge {
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: #ff6b9d;
  color: #fff;
  font-size: 19rpx;
  font-weight: 700;
}
.book-opt-desc {
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  color: #7a93aa;
}
.book-manage-link {
  padding: 10rpx 16rpx;
  border-radius: 999rpx;
  background: rgba(78, 133, 135, 0.1);
  color: #3f7678;
  font-size: 23rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.account-entry-row {
  margin-top: 12rpx;
  padding: 22rpx 20rpx;
  border-radius: 18rpx;
  background: #f5f9fc;
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.account-entry-text {
  font-size: 26rpx;
  color: #4b6884;
  font-weight: 600;
}
.account-entry-arrow {
  font-size: 24rpx;
  color: #7a93aa;
}
.book-icon-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 14rpx;
  margin-bottom: 22rpx;
}
.book-icon-chip {
  width: 78rpx;
  height: 78rpx;
  border-radius: 20rpx;
  background: #f5f8fb;
  border: 2rpx solid transparent;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.book-icon-chip.active {
  background: #fff0f6;
  border-color: #ff6b9d;
}
</style>
