<template>
  <view v-if="visible" class="qai-mask" @touchmove.stop.prevent>
    <view class="qai-backdrop" @tap="handleClose"></view>
    <view class="qai-sheet">
      <!-- 顶部标题 + 账本切换 -->
      <view class="qai-head">
        <view class="qai-head-left">
          <view class="qai-title-row">
            <AppIcon :name="mode === 'voice' ? 'mic' : 'sparkles'" color="#ff5c93" :size="30" />
            <text class="qai-title">{{ mode === "voice" ? "语音快记" : "AI 一句话记账" }}</text>
          </view>
          <text class="qai-sub">
            {{ mode === "voice" ? "说一句话，自动拆分多笔消费并归类" : "输入任意消费或收入描述，AI 自动识别入账" }}
          </text>
        </view>
        <view class="qai-close" @tap="handleClose">
          <AppIcon name="x" color="#7a93aa" :size="26" />
        </view>
      </view>

      <!-- 目标账本防记错条 -->
      <view class="qai-book-bar" :class="{ shared: currentBook && !currentBook.personal }">
        <view class="qai-book-main">
          <text class="qai-book-label">记入：</text>
          <BookAvatar :book="currentBook" :size="34" :icon-size="20" radius="10rpx" />
          <text class="qai-book-name">{{ currentBook?.name || "个人账本" }}</text>
          <text class="qai-book-tag">{{ currentBook?.personal ? "私密" : "共享" }}</text>
        </view>
        <view v-if="books.length > 1" class="qai-book-switch" @tap="bookPickerOpen = !bookPickerOpen">
          <text>{{ bookPickerOpen ? "收起" : "切换" }}</text>
        </view>
      </view>
      <view v-if="bookPickerOpen && books.length > 1" class="qai-book-chips">
        <view
          v-for="b in books"
          :key="b.id"
          class="qai-book-chip"
          :class="{ active: String(activeBookId) === String(b.id) }"
          @tap="pickBook(b.id)"
        >
          <BookAvatar :book="b" :size="28" :icon-size="18" radius="8rpx" />
          <text>{{ b.name }}</text>
        </view>
      </view>

      <!-- 语音 / 文字 双模式切换 -->
      <view class="qai-mode-tabs">
        <view class="qai-mode-tab" :class="{ active: mode === 'voice' }" @tap="switchMode('voice')">
          <AppIcon name="mic" :color="mode === 'voice' ? '#ff5c93' : '#7a93aa'" :size="24" />
          <text>按住语音</text>
        </view>
        <view class="qai-mode-tab" :class="{ active: mode === 'text' }" @tap="switchMode('text')">
          <AppIcon name="sparkles" :color="mode === 'text' ? '#ff5c93' : '#7a93aa'" :size="24" />
          <text>文字一句话</text>
        </view>
      </view>

      <!-- 模式 1：语音按住说话 -->
      <view v-if="mode === 'voice'" class="qai-voice-panel">
        <view class="qai-voice-status">
          <template v-if="isRecording">
            <view class="qai-wave" :class="{ cancelling: slideCancelling }">
              <view class="qai-bar b1"></view>
              <view class="qai-bar b2"></view>
              <view class="qai-bar b3"></view>
              <view class="qai-bar b4"></view>
              <view class="qai-bar b5"></view>
            </view>
            <text class="qai-rec-time" :class="{ warn: slideCancelling || recordRemaining <= 15 }">
              {{ slideCancelling ? "松开手指取消录音" : `正在聆听 ${recordSeconds}s${recordRemaining <= 15 ? `（剩 ${recordRemaining}s）` : ""}` }}
            </text>
          </template>
          <template v-else-if="parsing">
            <text class="qai-rec-time">AI 正在识别并拆分账单…</text>
          </template>
          <template v-else>
            <text class="qai-voice-hint">试试这样说：「午饭外卖 32，下午奶茶 18」</text>
          </template>
        </view>

        <view
          class="qai-hold-btn"
          :class="{ recording: isRecording && !slideCancelling, cancelling: isRecording && slideCancelling, disabled: parsing }"
          @touchstart.prevent="onVoiceTouchStart"
          @touchmove.prevent="onVoiceTouchMove"
          @touchend.prevent="onVoiceTouchEnd"
          @touchcancel.prevent="onVoiceTouchCancel"
        >
          <AppIcon name="mic" color="#ffffff" :size="38" raw-color />
          <text class="qai-hold-txt">
            {{
              parsing
                ? "识别处理中…"
                : (isRecording ? (slideCancelling ? "松手取消" : "松手立即记账") : "按住说话记一笔")
            }}
          </text>
        </view>
        <text class="qai-hold-sub">
          {{ isRecording ? "向上滑动可取消本次录音" : "松开自动识别金额、分类与时间，确认后直接入账" }}
        </text>
      </view>

      <!-- 模式 2：AI 一句话文字输入 -->
      <view v-else class="qai-text-panel">
        <textarea
          v-model="textValue"
          class="qai-textarea"
          :focus="visible && mode === 'text'"
          :maxlength="160"
          :auto-height="false"
          :cursor-spacing="28"
          confirm-type="send"
          placeholder="例如：午饭外卖 32，下午奶茶 18，微信支付"
          @confirm="handleSubmitText"
        />
        <view class="qai-examples">
          <view
            v-for="sample in SAMPLE_PROMPTS"
            :key="sample"
            class="qai-sample-chip"
            @tap="textValue = sample"
          >
            <text>{{ sample }}</text>
          </view>
        </view>
        <view
          class="qai-submit-btn"
          :class="{ disabled: parsing || !textValue.trim() }"
          @tap="handleSubmitText"
        >
          <AppIcon name="sparkles" color="#ffffff" :size="26" raw-color />
          <text>{{ parsing ? "AI 解析中…" : "智能解析记一笔" }}</text>
        </view>
      </view>

      <!-- 底部辅助直达 -->
      <view class="qai-foot">
        <view class="qai-foot-link" @tap="$emit('switch-manual')">
          <AppIcon name="edit" color="#5a7c9a" :size="22" />
          <text>改用手动明细</text>
        </view>
        <view class="qai-foot-link" @tap="$emit('go-ledger')">
          <text>查看完整记账簿 ›</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import BookAvatar from "@/components/BookAvatar/BookAvatar.vue";
import { resolveActiveLedgerBook } from "@/utils/ledger.js";

const SAMPLE_PROMPTS = [
  "午饭外卖 32，奶茶 18",
  "打车去公司 26",
  "超市买水果 48",
];

const props = defineProps({
  visible: { type: Boolean, default: false },
  initialMode: { type: String, default: "voice" }, // "voice" | "text"
  books: { type: Array, default: () => [] },
  activeBookId: { type: [Number, String], default: null },
  isRecording: { type: Boolean, default: false },
  recordSeconds: { type: Number, default: 0 },
  recordRemaining: { type: Number, default: 60 },
  parsing: { type: Boolean, default: false },
});

const emit = defineEmits([
  "close",
  "select-book",
  "voice-start",
  "voice-end",
  "voice-cancel",
  "submit-text",
  "switch-manual",
  "go-ledger",
]);

const mode = ref("voice");
const textValue = ref("");
const bookPickerOpen = ref(false);
const slideCancelling = ref(false);
let touchStartY = 0;

const currentBook = computed(() => resolveActiveLedgerBook(props.books, props.activeBookId));

watch(
  () => [props.visible, props.initialMode],
  ([vis, initMode]) => {
    if (vis) {
      mode.value = initMode === "text" ? "text" : "voice";
      bookPickerOpen.value = false;
      slideCancelling.value = false;
    } else {
      slideCancelling.value = false;
    }
  }
);

const switchMode = (nextMode) => {
  if (props.isRecording || props.parsing) return;
  mode.value = nextMode === "text" ? "text" : "voice";
};

const pickBook = (bookId) => {
  bookPickerOpen.value = false;
  emit("select-book", bookId);
};

const handleClose = () => {
  if (props.isRecording) {
    emit("voice-cancel");
  }
  emit("close");
};

const onVoiceTouchStart = (e) => {
  if (props.parsing) return;
  const touch = e?.touches?.[0] || e?.changedTouches?.[0];
  touchStartY = Number(touch?.clientY || 0);
  slideCancelling.value = false;
  emit("voice-start");
};

const onVoiceTouchMove = (e) => {
  if (!props.isRecording) return;
  const touch = e?.touches?.[0] || e?.changedTouches?.[0];
  const curY = Number(touch?.clientY || 0);
  slideCancelling.value = touchStartY > 0 && touchStartY - curY > 56;
};

const onVoiceTouchEnd = () => {
  if (!props.isRecording) {
    slideCancelling.value = false;
    return;
  }
  const cancelled = slideCancelling.value;
  slideCancelling.value = false;
  if (cancelled) {
    emit("voice-cancel");
    uni.showToast({ title: "已取消录音", icon: "none" });
  } else {
    emit("voice-end");
  }
};

const onVoiceTouchCancel = () => {
  slideCancelling.value = false;
  if (props.isRecording) emit("voice-cancel");
};

const handleSubmitText = () => {
  if (props.parsing) return;
  const txt = textValue.value.trim();
  if (!txt) {
    uni.showToast({ title: "请输入要记账的一句话", icon: "none" });
    return;
  }
  emit("submit-text", txt);
};

defineExpose({
  clearText: () => {
    textValue.value = "";
  },
});
</script>

<style lang="scss" scoped>
.qai-mask {
  position: fixed;
  inset: 0;
  bottom: var(--window-bottom, 0px);
  z-index: 1250;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.qai-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.42);
}
.qai-sheet {
  position: relative;
  z-index: 2;
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-text-main, #2f4860);
  border-radius: 36rpx 36rpx 0 0;
  padding: 26rpx 28rpx 28rpx;
  box-shadow: 0 -12rpx 36rpx rgba(15, 23, 42, 0.18);
}
.qai-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16rpx;
}
.qai-head-left {
  flex: 1;
  min-width: 0;
}
.qai-title-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.qai-title {
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.qai-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.qai-close {
  width: 54rpx;
  height: 54rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f5f9fc);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.qai-book-bar {
  margin-top: 18rpx;
  padding: 12rpx 18rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}
.qai-book-bar.shared {
  background: var(--theme-pill-bg, #fff5f9);
}
.qai-book-main {
  display: flex;
  align-items: center;
  gap: 8rpx;
  min-width: 0;
}
.qai-book-label {
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.qai-book-name {
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.qai-book-tag {
  font-size: 18rpx;
  font-weight: 700;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  flex-shrink: 0;
}
.qai-book-switch {
  flex-shrink: 0;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #ff5c93);
  padding: 4rpx 10rpx;
}
.qai-book-chips {
  margin-top: 12rpx;
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.qai-book-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.qai-book-chip.active {
  background: var(--theme-pill-bg, #fff5f9);
  border-color: var(--theme-accent-solid, #ff5c93);
  color: var(--theme-accent-solid, #ff5c93);
}

.qai-mode-tabs {
  margin-top: 18rpx;
  padding: 6rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 8rpx;
}
.qai-mode-tab {
  height: 68rpx;
  border-radius: 18rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
}
.qai-mode-tab.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-accent-solid, #ff5c93);
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.08);
}

.qai-voice-panel {
  padding: 26rpx 0 12rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
}
.qai-voice-status {
  min-height: 66rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  margin-bottom: 18rpx;
}
.qai-wave {
  display: flex;
  align-items: center;
  gap: 8rpx;
  height: 32rpx;
}
.qai-bar {
  width: 6rpx;
  border-radius: 999rpx;
  background: var(--theme-accent-solid, #ff5c93);
  animation: qaiWave 0.9s ease-in-out infinite;
}
.qai-wave.cancelling .qai-bar {
  background: #ef4444;
}
.qai-bar.b1 { height: 14rpx; animation-delay: 0s; }
.qai-bar.b2 { height: 28rpx; animation-delay: 0.12s; }
.qai-bar.b3 { height: 20rpx; animation-delay: 0.24s; }
.qai-bar.b4 { height: 30rpx; animation-delay: 0.36s; }
.qai-bar.b5 { height: 16rpx; animation-delay: 0.48s; }

@keyframes qaiWave {
  0%, 100% { transform: scaleY(0.55); opacity: 0.7; }
  50% { transform: scaleY(1.15); opacity: 1; }
}

.qai-rec-time {
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff5c93);
}
.qai-rec-time.warn {
  color: #ef4444;
}
.qai-voice-hint {
  font-size: 23rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.qai-hold-btn {
  width: 100%;
  height: 112rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff6b9d 0%, #ff9ab8 100%));
  box-shadow: 0 12rpx 28rpx rgba(15, 23, 42, 0.16);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12rpx;
  transition: transform 0.14s ease, opacity 0.14s ease;
}
.qai-hold-btn.recording {
  transform: scale(0.97);
  box-shadow: 0 6rpx 18rpx rgba(255, 92, 147, 0.36);
}
.qai-hold-btn.cancelling {
  background: linear-gradient(135deg, #ef4444 0%, #f87171 100%);
  transform: scale(0.96);
}
.qai-hold-btn.disabled {
  opacity: 0.56;
}
.qai-hold-txt {
  font-size: 30rpx;
  font-weight: 800;
  color: var(--theme-accent-text, #ffffff);
}
.qai-hold-sub {
  margin-top: 14rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #8a9db2);
}

.qai-text-panel {
  margin-top: 18rpx;
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.qai-textarea {
  width: 100%;
  height: 152rpx;
  padding: 20rpx 22rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f5f8fb);
  color: var(--theme-text-main, #2f4860);
  font-size: 27rpx;
  line-height: 1.5;
  box-sizing: border-box;
}
.qai-examples {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.qai-sample-chip {
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 21rpx;
  font-weight: 700;
}
.qai-submit-btn {
  height: 92rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff6b9d 0%, #ff9ab8 100%));
  color: var(--theme-accent-text, #ffffff);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
  font-size: 28rpx;
  font-weight: 800;
  box-shadow: 0 10rpx 24rpx rgba(15, 23, 42, 0.14);
}
.qai-submit-btn.disabled {
  opacity: 0.48;
}

.qai-foot {
  margin-top: 20rpx;
  padding-top: 16rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.12));
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.qai-foot-link {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  padding: 4rpx 0;
}
</style>
