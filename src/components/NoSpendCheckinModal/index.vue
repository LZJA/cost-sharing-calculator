<template>
  <view v-if="visible" class="nsc-mask" @tap="handleClose" @touchmove.stop.prevent>
    <view
      class="nsc-modal"
      :class="{ 'is-dark': isDarkTheme }"
      :style="modalVarsStyle"
      @tap.stop
    >
      <view class="nsc-top-pill">
        <text>{{ persona.badge }}</text>
      </view>

      <!-- 主题角色展示区 -->
      <view class="nsc-hero">
        <view class="nsc-halo">
          <text class="nsc-spark s1">✦</text>
          <text class="nsc-spark s2">✧</text>
          <image
            v-if="persona.avatarUrl"
            class="nsc-avatar"
            :src="persona.avatarUrl"
            mode="aspectFit"
          />
          <view v-else class="nsc-avatar-fallback">
            <text class="nsc-fallback-emoji">🌱</text>
          </view>
        </view>
      </view>

      <text class="nsc-persona-name">{{ persona.personaName }}</text>

      <!-- 角色鼓励对话框 -->
      <view class="nsc-bubble">
        <text class="nsc-bubble-text">{{ currentQuote }}</text>
      </view>
      <view v-if="persona.quotes.length > 1" class="nsc-refresh" @tap="nextQuote">
        <text>↻ 换一句角色鼓励语</text>
      </view>

      <!-- 连续天数与本月无消费成就 -->
      <view class="nsc-metrics">
        <view class="nsc-metric-card">
          <text class="nsc-metric-val">{{ displayStreakDays }} 天</text>
          <text class="nsc-metric-lbl">
            {{ newlyCreated ? "已连续坚持记账 (+1)" : "当前连续坚持记账" }}
          </text>
        </view>
        <view class="nsc-metric-card">
          <text class="nsc-metric-val">第 {{ displayMonthZeroDays }} 天</text>
          <text class="nsc-metric-lbl">{{ isMakeup ? `${dateCaption}补卡 · 本月无消费` : "本月累计无消费" }}</text>
        </view>
      </view>

      <!-- 选填无消费原因小标签 -->
      <view class="nsc-reason-box">
        <text class="nsc-reason-title">顺手记一下为什么没花钱（选填）</text>
        <view class="nsc-reason-list">
          <view
            v-for="opt in reasonOptions"
            :key="opt.key"
            class="nsc-reason-chip"
            :class="{ active: selectedReason === opt.key }"
            @tap="selectReason(opt.key)"
          >
            <text>{{ opt.fullLabel }}</text>
          </view>
        </view>
      </view>

      <!-- 主按钮与撤销 -->
      <view class="nsc-actions">
        <view class="nsc-btn-primary" @tap="handleClose">
          <text>收下鼓励，继续保持</text>
        </view>
        <view v-if="canUndo" class="nsc-btn-undo" @tap="handleUndo">
          <text>{{ undoLoading ? "撤销中…" : `点错了？撤销${isMakeup ? "该日" : "今日"}无消费标记` }}</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import { useAppTheme } from "../../utils/theme.js";
import { getStoredHomeLayout } from "../../utils/homeLayout.js";
import {
  NO_SPEND_REASON_OPTIONS,
  resolveThemeCheckinPersona,
} from "../../utils/noSpendCheckin.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  date: { type: String, default: "" },
  isMakeup: { type: Boolean, default: false },
  newlyCreated: { type: Boolean, default: true },
  streakDays: { type: Number, default: 0 },
  ledgerDaysCount: { type: Number, default: 0 },
  monthNoSpendDays: { type: Number, default: 1 },
  reasonTag: { type: String, default: "" },
  canUndo: { type: Boolean, default: true },
  undoLoading: { type: Boolean, default: false },
});

const emit = defineEmits(["close", "select-reason", "undo"]);

const { theme, themeKey, activeSavedThemeId, isDarkTheme } = useAppTheme();
const reasonOptions = NO_SPEND_REASON_OPTIONS;
const quoteIndex = ref(0);
const selectedReason = ref("");

watch(
  () => [props.visible, props.reasonTag, props.date],
  ([vis, tag]) => {
    if (vis) {
      selectedReason.value = String(tag || "");
      quoteIndex.value = 0;
    }
  },
  { immediate: true }
);

const fabImageUrl = computed(() => {
  try {
    const layout = getStoredHomeLayout();
    return String(layout?.fabImage || "").trim();
  } catch (_) {
    return "";
  }
});

const persona = computed(() =>
  resolveThemeCheckinPersona({
    themeKey: themeKey.value,
    activeSavedId: activeSavedThemeId.value,
    fabImageUrl: fabImageUrl.value,
    themeName: theme.value?.name || "",
    streakDays: props.streakDays,
    monthNoSpendDays: props.monthNoSpendDays,
    isMakeup: props.isMakeup,
  })
);

const currentQuote = computed(() => {
  const list = persona.value.quotes || [];
  if (!list.length) return "今天一分钱都没花，太自律啦！";
  return list[quoteIndex.value % list.length];
});

const displayStreakDays = computed(() => Math.max(1, Number(props.streakDays || props.ledgerDaysCount || 1)));
const displayMonthZeroDays = computed(() => Math.max(1, Number(props.monthNoSpendDays || 1)));

const dateCaption = computed(() => {
  if (!props.date || !props.isMakeup) return "今日";
  const parts = String(props.date).split("-");
  if (parts.length === 3) return `${Number(parts[1])}月${Number(parts[2])}日`;
  return props.date;
});

const modalVarsStyle = computed(() => {
  const accent = theme.value?.accentSolid || "#FF6B9D";
  const onAccent = theme.value?.accentText || "#FFFFFF";
  const soft = theme.value?.badgeBg || theme.value?.accentSoft || "rgba(255, 107, 157, 0.12)";
  const inkAccent = theme.value?.badgeText || accent;
  return {
    "--nsc-accent": accent,
    "--nsc-on-accent": onAccent,
    "--nsc-soft": soft,
    "--nsc-ink-accent": inkAccent,
  };
});

function nextQuote() {
  quoteIndex.value += 1;
}

function selectReason(tagKey) {
  const next = selectedReason.value === tagKey ? "" : tagKey;
  selectedReason.value = next;
  emit("select-reason", { date: props.date, reasonTag: next });
}

function handleUndo() {
  if (props.undoLoading) return;
  emit("undo", { date: props.date });
}

function handleClose() {
  emit("close");
}
</script>

<style scoped>
.nsc-mask {
  position: fixed;
  inset: 0;
  z-index: 980;
  background: rgba(15, 23, 42, 0.48);
  backdrop-filter: blur(8px);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 36rpx;
}

.nsc-modal {
  width: 100%;
  max-width: 620rpx;
  border-radius: 40rpx;
  background: #ffffff;
  padding: 36rpx 32rpx 30rpx;
  box-shadow: 0 24rpx 64rpx rgba(15, 23, 42, 0.22);
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  animation: nscPop 0.24s cubic-bezier(0.22, 1, 0.36, 1);
}

.nsc-modal.is-dark {
  background: #1e2330;
  color: #f1f5f9;
  border: 2rpx solid rgba(255, 255, 255, 0.08);
}

@keyframes nscPop {
  from {
    opacity: 0;
    transform: scale(0.92) translateY(16rpx);
  }
  to {
    opacity: 1;
    transform: scale(1) translateY(0);
  }
}

.nsc-top-pill {
  padding: 8rpx 22rpx;
  border-radius: 999rpx;
  background: var(--nsc-soft);
  color: var(--nsc-ink-accent);
  font-size: 23rpx;
  font-weight: 700;
}

.nsc-hero {
  margin: 18rpx 0 8rpx;
}

.nsc-halo {
  width: 176rpx;
  height: 176rpx;
  border-radius: 50%;
  background: radial-gradient(circle, var(--nsc-soft) 0%, rgba(255, 255, 255, 0) 74%);
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
}

.nsc-avatar {
  width: 152rpx;
  height: 152rpx;
  animation: nscFloat 2.8s ease-in-out infinite;
}

.nsc-avatar-fallback {
  width: 124rpx;
  height: 124rpx;
  border-radius: 50%;
  background: var(--nsc-soft);
  display: flex;
  align-items: center;
  justify-content: center;
}

.nsc-fallback-emoji {
  font-size: 62rpx;
}

@keyframes nscFloat {
  0%, 100% {
    transform: translateY(0);
  }
  50% {
    transform: translateY(-8rpx);
  }
}

.nsc-spark {
  position: absolute;
  color: var(--nsc-accent);
  opacity: 0.72;
  font-size: 24rpx;
}
.nsc-spark.s1 {
  top: 10rpx;
  right: 8rpx;
}
.nsc-spark.s2 {
  bottom: 14rpx;
  left: 6rpx;
  font-size: 20rpx;
}

.nsc-persona-name {
  font-size: 23rpx;
  font-weight: 700;
  color: #64748b;
  margin-bottom: 14rpx;
}
.nsc-modal.is-dark .nsc-persona-name {
  color: #94a3b8;
}

.nsc-bubble {
  width: 100%;
  box-sizing: border-box;
  border-radius: 26rpx;
  padding: 22rpx 24rpx;
  background: var(--nsc-soft);
  border: 2rpx solid rgba(148, 163, 184, 0.16);
}

.nsc-bubble-text {
  font-size: 27rpx;
  line-height: 1.55;
  font-weight: 600;
  color: #1e293b;
}
.nsc-modal.is-dark .nsc-bubble-text {
  color: #f8fafc;
}

.nsc-refresh {
  margin-top: 10rpx;
  padding: 6rpx 16rpx;
  font-size: 22rpx;
  font-weight: 600;
  color: var(--nsc-ink-accent);
  opacity: 0.92;
}

.nsc-metrics {
  width: 100%;
  display: flex;
  gap: 16rpx;
  margin-top: 18rpx;
}

.nsc-metric-card {
  flex: 1;
  border-radius: 22rpx;
  padding: 16rpx 14rpx;
  background: #f8fafc;
  border: 2rpx solid rgba(148, 163, 184, 0.15);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4rpx;
}
.nsc-modal.is-dark .nsc-metric-card {
  background: rgba(255, 255, 255, 0.05);
  border-color: rgba(255, 255, 255, 0.08);
}

.nsc-metric-val {
  font-size: 32rpx;
  font-weight: 800;
  color: var(--nsc-ink-accent);
}

.nsc-metric-lbl {
  font-size: 20rpx;
  color: #64748b;
}
.nsc-modal.is-dark .nsc-metric-lbl {
  color: #94a3b8;
}

.nsc-reason-box {
  width: 100%;
  margin-top: 22rpx;
}

.nsc-reason-title {
  display: block;
  font-size: 21rpx;
  color: #64748b;
  margin-bottom: 12rpx;
}
.nsc-modal.is-dark .nsc-reason-title {
  color: #94a3b8;
}

.nsc-reason-list {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 12rpx;
}

.nsc-reason-chip {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 600;
  color: #334155;
  background: #f8fafc;
  border: 2rpx solid rgba(148, 163, 184, 0.26);
}
.nsc-modal.is-dark .nsc-reason-chip {
  background: rgba(255, 255, 255, 0.06);
  color: #e2e8f0;
  border-color: rgba(255, 255, 255, 0.14);
}
.nsc-reason-chip.active {
  background: var(--nsc-accent);
  color: var(--nsc-on-accent);
  border-color: var(--nsc-accent);
}

.nsc-actions {
  width: 100%;
  margin-top: 26rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12rpx;
}

.nsc-btn-primary {
  width: 100%;
  height: 82rpx;
  border-radius: 999rpx;
  background: var(--nsc-accent);
  color: var(--nsc-on-accent);
  font-size: 28rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 10rpx 24rpx rgba(15, 23, 42, 0.14);
}

.nsc-btn-undo {
  padding: 6rpx 16rpx;
  font-size: 22rpx;
  color: #94a3b8;
}
</style>
