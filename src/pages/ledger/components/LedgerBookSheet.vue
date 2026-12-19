<template>
  <view v-if="visible" class="modal-mask">
    <view class="modal-backdrop" @tap="handleClose"></view>
    <view class="modal-sheet tall-sheet">
      <view class="sheet-header">
        <view>
          <view class="sheet-title-row">
            <AppIcon name="book" color="#ff6b9d" :size="34" />
            <text class="sheet-title">
              {{ createdInviteBook ? "共享账本已创建" : (createBookMode ? "新建共享账本" : "切换记账本") }}
            </text>
          </view>
          <text class="sheet-sub">
            {{
              createdInviteBook
                ? "发给微信好友确认加入后，即可实时共同记账与月度对账"
                : (createBookMode ? "选个场景一键开账，建完直接发微信邀请同伴" : "个人私密账本与多人共享账本相互独立")
            }}
          </text>
        </view>
        <text class="sheet-close" @tap="handleClose">✕</text>
      </view>

      <view class="sheet-body-wrap">
        <scroll-view class="sheet-body-scroll" scroll-y>
          <view class="sheet-body-inner">
            <template v-if="createdInviteBook">
              <view class="created-invite-card">
                <view class="created-invite-badge" :style="{ background: bookVisual(createdInviteBook).bg }">
                  <AppIcon :name="bookVisual(createdInviteBook).icon" :color="bookVisual(createdInviteBook).color" :size="44" />
                </view>
                <text class="created-invite-name">「{{ createdInviteBook.name }}」已就绪</text>
                <text class="created-invite-desc">
                  已为你自动切换到该共享账本。现在发一份微信邀请卡片给室友、伴侣或旅伴，对方点开确认即可一起记账。
                </text>
                <view v-if="hasReadyInviteForCreated" class="created-invite-ready-tip">
                  <AppIcon name="check" color="#168659" :size="24" />
                  <text>邀请卡片已准备好（7天有效，限1人加入）</text>
                </view>
              </view>
            </template>

            <template v-else-if="!createBookMode">
              <view
                v-for="b in books"
                :key="b.id"
                class="book-option"
                :class="{
                  active: currentBook && String(currentBook.id) === String(b.id),
                  'has-bg': hasBookBg(b),
                }"
                @tap="$emit('switch', b)"
              >
                <image
                  v-if="hasBookBg(b)"
                  class="book-bg-image"
                  mode="aspectFill"
                  :src="b.background"
                />
                <view v-if="hasBookBg(b)" class="book-bg-overlay"></view>

                <view class="book-opt-content">
                  <view
                    class="book-opt-badge"
                    :style="hasBookBg(b) ? {} : { background: bookVisual(b).bg }"
                  >
                    <AppIcon
                      :name="bookVisual(b).icon"
                      :color="hasBookBg(b) ? '#ffffff' : bookVisual(b).color"
                      :size="34"
                    />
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
                  <view class="book-opt-actions">
                    <view
                      v-if="b.currentRole === 'OWNER'"
                      class="book-cover-btn"
                      @tap.stop="$emit('cover', b)"
                    >
                      <AppIcon name="image" :color="hasBookBg(b) ? '#ffffff' : '#5a7c9a'" :size="22" />
                      <text>封面</text>
                    </view>
                    <text
                      v-if="!b.personal"
                      class="book-manage-link"
                      @tap.stop="$emit('manage', b.id)"
                    >管理 ›</text>
                  </view>
                </view>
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
              <text class="section-label">常用共享场景（点一下快填）</text>
              <view class="scene-template-grid">
                <view
                  v-for="scene in sceneTemplates"
                  :key="scene.key"
                  class="scene-template-card"
                  :class="{ active: newBookForm.name === scene.name && newBookForm.icon === scene.icon }"
                  @tap="applySceneTemplate(scene)"
                >
                  <view class="scene-icon-badge" :style="{ background: bookVisual({ icon: scene.icon }).bg }">
                    <AppIcon :name="bookVisual({ icon: scene.icon }).icon" :color="bookVisual({ icon: scene.icon }).color" :size="28" />
                  </view>
                  <view class="scene-copy">
                    <text class="scene-name">{{ scene.name }}</text>
                    <text class="scene-desc">{{ scene.desc }}</text>
                  </view>
                </view>
              </view>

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

      <view v-if="createdInviteBook" class="sheet-footer">
        <button class="sheet-btn secondary" @tap="handleClose">先自己记一笔</button>
        <button
          v-if="hasReadyInviteForCreated"
          class="sheet-btn primary"
          open-type="share"
          data-book-invite="1"
        >
          发给微信好友
        </button>
        <button
          v-else
          class="sheet-btn primary"
          :loading="creatingInvite"
          :disabled="creatingInvite"
          @tap="$emit('create-invite', createdInviteBook)"
        >
          生成微信邀请卡片
        </button>
      </view>

      <view v-else-if="createBookMode" class="sheet-footer">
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
import { LEDGER_BOOK_ICONS, SHARED_BOOK_SCENE_TEMPLATES } from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  books: { type: Array, default: () => [] },
  currentBook: { type: Object, default: null },
  calculators: { type: Array, default: () => [] },
  initialCreateMode: { type: Boolean, default: false },
  quickInviteLink: { type: Object, default: null },
  creatingInvite: { type: Boolean, default: false },
});

const emit = defineEmits(["close", "switch", "created", "manage", "cover", "open-account", "request-calculators", "create-invite"]);

const bookIconOptions = LEDGER_BOOK_ICONS;
const sceneTemplates = SHARED_BOOK_SCENE_TEMPLATES;
const createBookMode = ref(false);
const creatingBook = ref(false);
const createdInviteBook = ref(null);
const newBookForm = ref({ name: "", icon: "💑", defaultCalculatorId: null });

const hasReadyInviteForCreated = computed(() => {
  const b = createdInviteBook.value;
  const link = props.quickInviteLink;
  if (!b?.id || !link?.token) return false;
  return String(link.bookId) === String(b.id) && Date.parse(link.expiresAt) > Date.now();
});

const bookVisual = (book) => getBookVisual(book?.icon, book?.personal !== false);
const hasBookBg = (book) => Boolean(book?.background && book?.enableBackground !== false);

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
      createdInviteBook.value = null;
      createBookMode.value = Boolean(props.initialCreateMode);
      newBookForm.value = { name: "", icon: "💑", defaultCalculatorId: null };
      if (props.initialCreateMode) emit("request-calculators");
    } else {
      createBookMode.value = false;
      createdInviteBook.value = null;
    }
  },
  { immediate: true }
);

const handleClose = () => {
  createBookMode.value = false;
  createdInviteBook.value = null;
  emit("close");
};

const enterCreateMode = () => {
  createdInviteBook.value = null;
  newBookForm.value = { name: "", icon: "💑", defaultCalculatorId: null };
  createBookMode.value = true;
  emit("request-calculators");
};

const applySceneTemplate = (scene) => {
  if (!scene) return;
  newBookForm.value = {
    ...newBookForm.value,
    name: scene.name,
    icon: scene.icon,
  };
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
    createdInviteBook.value = created;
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
  position: relative;
  overflow: hidden;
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
.book-option.has-bg {
  background: #1e293b;
  border-color: rgba(255, 255, 255, 0.25);
  box-shadow: 0 10rpx 24rpx rgba(24, 39, 58, 0.16);
}
.book-option.has-bg.active {
  border-color: #ff85ae;
  box-shadow: 0 10rpx 26rpx rgba(255, 107, 157, 0.28);
}
.book-bg-image {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  border-radius: 20rpx;
  z-index: 0;
}
.book-bg-overlay {
  position: absolute;
  inset: 0;
  border-radius: 20rpx;
  background: linear-gradient(
    180deg,
    rgba(15, 23, 42, 0.28) 0%,
    rgba(15, 23, 42, 0.48) 55%,
    rgba(15, 23, 42, 0.66) 100%
  );
  z-index: 1;
}
.book-opt-content {
  position: relative;
  z-index: 2;
  width: 100%;
  display: flex;
  align-items: center;
  gap: 16rpx;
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
.book-option.has-bg .book-opt-badge {
  background: rgba(255, 255, 255, 0.22);
  border: 1rpx solid rgba(255, 255, 255, 0.34);
  backdrop-filter: blur(8px);
}
.book-opt-info {
  flex: 1;
  min-width: 0;
}
.book-opt-top {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.book-opt-name {
  font-size: 29rpx;
  font-weight: 700;
  color: #334e68;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.book-option.has-bg .book-opt-name {
  color: #ffffff;
  text-shadow: 0 2rpx 8rpx rgba(15, 23, 42, 0.42);
}
.book-cur-badge {
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: #ff6b9d;
  color: #fff;
  font-size: 19rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.book-opt-desc {
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  color: #7a93aa;
}
.book-option.has-bg .book-opt-desc {
  color: rgba(255, 255, 255, 0.88);
}
.book-opt-actions {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
}
.book-cover-btn {
  display: inline-flex;
  align-items: center;
  gap: 5rpx;
  padding: 10rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(90, 124, 154, 0.1);
  color: #4b6884;
  font-size: 21rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.book-option.has-bg .book-cover-btn {
  background: rgba(15, 23, 42, 0.38);
  color: #ffffff;
  border: 1rpx solid rgba(255, 255, 255, 0.34);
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
.book-option.has-bg .book-manage-link {
  background: rgba(15, 23, 42, 0.38);
  color: #ffffff;
  border: 1rpx solid rgba(255, 255, 255, 0.34);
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
.scene-template-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12rpx;
  margin-bottom: 22rpx;
}
.scene-template-card {
  display: flex;
  align-items: center;
  gap: 12rpx;
  padding: 16rpx 14rpx;
  border-radius: 18rpx;
  background: #f6f9fc;
  border: 2rpx solid #e6eef5;
}
.scene-template-card.active {
  background: #fff4f8;
  border-color: #ff85ae;
}
.scene-icon-badge {
  width: 52rpx;
  height: 52rpx;
  border-radius: 14rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.scene-copy {
  flex: 1;
  min-width: 0;
}
.scene-name {
  display: block;
  font-size: 25rpx;
  font-weight: 700;
  color: #334e68;
}
.scene-desc {
  display: block;
  margin-top: 2rpx;
  font-size: 20rpx;
  color: #7a93aa;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.created-invite-card {
  padding: 36rpx 24rpx 28rpx;
  border-radius: 24rpx;
  background: linear-gradient(135deg, #fff5f9 0%, #f1f9ff 100%);
  border: 1.5rpx solid rgba(255, 133, 174, 0.35);
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}
.created-invite-badge {
  width: 96rpx;
  height: 96rpx;
  border-radius: 28rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 18rpx;
}
.created-invite-name {
  font-size: 32rpx;
  font-weight: 800;
  color: #243b53;
}
.created-invite-desc {
  margin-top: 12rpx;
  font-size: 24rpx;
  color: #5a7c9a;
  line-height: 1.55;
}
.created-invite-ready-tip {
  margin-top: 18rpx;
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: #ecfdf5;
  color: #168659;
  font-size: 22rpx;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
}
</style>
