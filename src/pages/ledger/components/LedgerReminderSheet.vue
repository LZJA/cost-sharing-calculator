<template>
  <view v-if="visible" class="modal-mask ledger-sheet-root">
    <view class="modal-backdrop" @tap="$emit('close')"></view>
    <view class="modal-sheet tall-sheet">
      <view class="sheet-header">
        <view>
          <view class="sheet-title-row">
            <AppIcon name="bell" color="#ff6b9d" :size="34" />
            <text class="sheet-title">微信记账提醒</text>
          </view>
          <text class="sheet-sub">{{ isRealUser ? "轻量服务通知，帮你养成顺手记账和同伴同步习惯" : "轻量服务通知，帮你养成顺手记账习惯" }}</text>
        </view>
        <text class="sheet-close" @tap="$emit('close')">✕</text>
      </view>

      <view class="sheet-body-wrap">
        <scroll-view class="sheet-body-scroll" scroll-y>
          <view class="sheet-body-inner">
            <!-- 卡片 1：每晚记账提醒 -->
            <view class="reminder-card">
              <view class="reminder-card-head">
                <view class="reminder-title-group">
                  <view class="reminder-icon-badge pink">
                    <AppIcon name="clock" color="#d64580" :size="28" />
                  </view>
                  <view>
                    <text class="reminder-card-title">每日晚间记账提醒</text>
                    <text class="reminder-card-meta">
                      {{ dailyStatusText }}
                    </text>
                  </view>
                </view>
                <AppSwitch
                  :checked="Boolean(prefs.dailyReminderEnabled && prefs.dailyQuota > 0)"
                  color="#ff7eb3"
                  :disabled="busy"
                  @change="onDailySwitchChange"
                />
              </view>

              <text class="reminder-desc">
                到点检查你当天是否已记账：仅在当天未记账时发 1 条微信提醒；如果今天已经记过账，会自动跳过不打扰且不扣减次数。
              </text>

              <view class="time-pick-row">
                <text class="time-pick-label">提醒时间</text>
                <view class="time-chips">
                  <view
                    v-for="opt in timeOptions"
                    :key="opt.label"
                    class="time-chip"
                    :class="{ active: isSelectedTime(opt) }"
                    @tap="selectRemindTime(opt)"
                  >
                    {{ opt.label }}
                  </view>
                </view>
              </view>

              <view class="reminder-card-foot">
                <text class="quota-text">剩余可用提醒：{{ prefs.dailyQuota || 0 }} 次</text>
                <view class="subscribe-mini-btn" @tap="subscribeSingle('daily')">
                  <text>{{ prefs.dailyQuota > 0 ? "+1 补充次数" : "去授权开启" }}</text>
                </view>
              </view>
            </view>

            <!-- 卡片 2：共享账本同伴入账提醒 -->
            <view v-if="isRealUser" class="reminder-card">
              <view class="reminder-card-head">
                <view class="reminder-title-group">
                  <view class="reminder-icon-badge teal">
                    <AppIcon name="users" color="#2f7a78" :size="28" />
                  </view>
                  <view>
                    <text class="reminder-card-title">共享账本同伴动态提醒</text>
                    <text class="reminder-card-meta">
                      {{ partnerStatusText }}
                    </text>
                  </view>
                </view>
                <AppSwitch
                  :checked="Boolean(prefs.partnerNotifyEnabled && prefs.partnerQuota > 0)"
                  color="#4bb3b0"
                  raw-color
                  :disabled="busy"
                  @change="onPartnerSwitchChange"
                />
              </view>

              <text class="reminder-desc">
                同伴在共享账本记下新支出或同步分账时，第一时间微信提醒你核对；{{ prefs.partnerCooldownMinutes || 30 }} 分钟内多次记账自动冷却合并，绝不刷屏。
              </text>

              <view class="reminder-card-foot">
                <text class="quota-text">剩余可用提醒：{{ prefs.partnerQuota || 0 }} 次</text>
                <view class="subscribe-mini-btn teal" @tap="subscribeSingle('partner')">
                  <text>{{ prefs.partnerQuota > 0 ? "+1 补充次数" : "去授权开启" }}</text>
                </view>
              </view>
            </view>

            <!-- 一次性订阅使用说明 -->
            <view class="reminder-tip-box">
              <text class="reminder-tip-title">微信订阅小贴士</text>
              <text class="reminder-tip-line">1. 微信一次性订阅每授权一次可接收 1 条服务通知，可随时点「+1 补充次数」叠加额度。</text>
              <text class="reminder-tip-line">2. 授权弹窗底部勾选「总是保持以上选择，不再询问」后，以后点补充次数会秒加额度、不再反复弹窗。</text>
            </view>
          </view>
        </scroll-view>
      </view>

      <view class="sheet-footer">
        <button class="sheet-btn secondary" @tap="$emit('close')">先不用</button>
        <button v-if="isRealUser" class="sheet-btn primary" :loading="busy" :disabled="busy" @tap="subscribeBoth">
          {{ bothHaveQuota ? "一键各补充 1 次" : "一键开启两项提醒" }}
        </button>
        <button v-else class="sheet-btn primary" :loading="busy" :disabled="busy" @tap="subscribeSingle('daily')">
          {{ Number(prefs.dailyQuota || 0) > 0 ? "补充 1 次提醒" : "一键开启提醒" }}
        </button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref } from "vue";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import AppSwitch from "@/components/AppSwitch/AppSwitch.vue";
import { trackEvent } from "@/utils/analytics.js";
import { useRealWeChatUser } from "@/utils/clientEnv.js";
import {
  DAILY_REMIND_TIME_OPTIONS,
  DEFAULT_DAILY_TEMPLATE_ID,
  DEFAULT_PARTNER_TEMPLATE_ID,
  countAcceptedTemplates,
  formatRemindTime,
  requestWechatSubscribe,
} from "@/utils/reminders.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  preferences: { type: Object, default: () => ({}) },
});

const emit = defineEmits(["close", "updated"]);
const { isRealUser } = useRealWeChatUser();

const busy = ref(false);
const timeOptions = DAILY_REMIND_TIME_OPTIONS;

const prefs = computed(() => ({
  dailyTemplateId: DEFAULT_DAILY_TEMPLATE_ID,
  partnerTemplateId: DEFAULT_PARTNER_TEMPLATE_ID,
  dailyReminderEnabled: false,
  dailyRemindHour: 21,
  dailyRemindMinute: 0,
  dailyQuota: 0,
  partnerNotifyEnabled: false,
  partnerQuota: 0,
  partnerCooldownMinutes: 30,
  ...(props.preferences || {}),
}));

const dailyTemplateId = computed(() => prefs.value.dailyTemplateId || DEFAULT_DAILY_TEMPLATE_ID);
const partnerTemplateId = computed(() => prefs.value.partnerTemplateId || DEFAULT_PARTNER_TEMPLATE_ID);

const bothHaveQuota = computed(() => Number(prefs.value.dailyQuota || 0) > 0 && Number(prefs.value.partnerQuota || 0) > 0);

const dailyStatusText = computed(() => {
  const quota = Number(prefs.value.dailyQuota || 0);
  const timeStr = formatRemindTime(prefs.value.dailyRemindHour, prefs.value.dailyRemindMinute);
  if (prefs.value.dailyReminderEnabled && quota > 0) {
    return `已开启 · 每晚 ${timeStr}（剩 ${quota} 次）`;
  }
  if (prefs.value.dailyReminderEnabled && quota <= 0) {
    return `每晚 ${timeStr} · 提醒次数已用完，请补充`;
  }
  return `未开启 · 默认每晚 ${timeStr}`;
});

const partnerStatusText = computed(() => {
  const quota = Number(prefs.value.partnerQuota || 0);
  if (prefs.value.partnerNotifyEnabled && quota > 0) {
    return `已开启 · 剩 ${quota} 次提醒`;
  }
  if (prefs.value.partnerNotifyEnabled && quota <= 0) {
    return "提醒次数已用完，请补充";
  }
  return "未开启 · 共享账本实时同步";
});

const isSelectedTime = (opt) =>
  Number(prefs.value.dailyRemindHour) === opt.hour && Number(prefs.value.dailyRemindMinute) === opt.minute;

const syncSubscribeOutcome = async (tmplIds, subRes, scene) => {
  if (!subRes.ok) {
    if (typeof trackEvent === "function") {
      trackEvent("subscribe_action", { page: "ledger", props: { scene, result: "fail" } });
    }
    if (subRes.errCode === 20004) {
      uni.showToast({ title: "已在微信设置关闭订阅消息，请先在右上角设置开启", icon: "none", duration: 2800 });
    } else {
      uni.showToast({ title: "未完成订阅授权", icon: "none" });
    }
    return;
  }

  const accepted = countAcceptedTemplates(subRes.results, tmplIds);
  if (typeof trackEvent === "function") {
    trackEvent("subscribe_action", {
      page: "ledger",
      props: { scene, acceptedCount: accepted, requestedCount: tmplIds.length, result: accepted > 0 ? "accept" : "reject" },
      immediate: true,
    });
  }

  if (accepted <= 0) {
    uni.showToast({ title: "未勾选允许提醒，可随时再次开启", icon: "none" });
    return;
  }

  try {
    const updated = await api.reminders.reportSubscribe(subRes.results);
    emit("updated", updated);
    uni.showToast({
      title: accepted > 1 ? `已开启 ${accepted} 项提醒，各 +1 次` : "订阅成功，提醒次数 +1",
      icon: "success",
    });
  } catch (err) {
    uni.showToast({ title: err?.message || "同步订阅状态失败", icon: "none" });
  }
};

// 注意：必须在点击事件同步调用 requestWechatSubscribe，避免微信报「需由用户点击触发」
const subscribeSingle = (kind) => {
  if (busy.value) return;
  if (kind === "partner" && !isRealUser.value) return;
  const tmplId = kind === "daily" ? dailyTemplateId.value : partnerTemplateId.value;
  busy.value = true;
  requestWechatSubscribe([tmplId])
    .then((res) => syncSubscribeOutcome([tmplId], res, kind))
    .finally(() => {
      busy.value = false;
    });
};

const subscribeBoth = () => {
  if (busy.value) return;
  if (!isRealUser.value) {
    subscribeSingle("daily");
    return;
  }
  const ids = [dailyTemplateId.value, partnerTemplateId.value].filter(Boolean);
  busy.value = true;
  requestWechatSubscribe(ids)
    .then((res) => syncSubscribeOutcome(ids, res, "both"))
    .finally(() => {
      busy.value = false;
    });
};

const onDailySwitchChange = (e) => {
  const wantOn = Boolean(e?.detail?.value);
  if (wantOn && Number(prefs.value.dailyQuota || 0) <= 0) {
    subscribeSingle("daily");
    return;
  }
  updatePrefs({ dailyReminderEnabled: wantOn });
};

const onPartnerSwitchChange = (e) => {
  const wantOn = Boolean(e?.detail?.value);
  if (wantOn && Number(prefs.value.partnerQuota || 0) <= 0) {
    subscribeSingle("partner");
    return;
  }
  updatePrefs({ partnerNotifyEnabled: wantOn });
};

const selectRemindTime = (opt) => {
  if (busy.value || isSelectedTime(opt)) return;
  updatePrefs({ dailyRemindHour: opt.hour, dailyRemindMinute: opt.minute });
};

const updatePrefs = async (patch) => {
  if (busy.value) return;
  busy.value = true;
  try {
    const updated = await api.reminders.updatePreferences(patch);
    emit("updated", updated);
    uni.showToast({ title: "提醒设置已更新", icon: "none" });
  } catch (err) {
    uni.showToast({ title: err?.message || "保存失败", icon: "none" });
  } finally {
    busy.value = false;
  }
};
</script>

<style scoped lang="scss">
.reminder-card {
  background: var(--theme-surface-soft, #ffffff);
  border: 2rpx solid var(--theme-divider, #eef3f7);
  border-radius: 26rpx;
  padding: 24rpx;
  margin-bottom: 20rpx;
  box-shadow: 0 6rpx 18rpx rgba(15, 23, 42, 0.06);
}

.reminder-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}

.reminder-title-group {
  display: flex;
  align-items: center;
  gap: 16rpx;
  flex: 1;
  min-width: 0;
}

.reminder-icon-badge {
  width: 64rpx;
  height: 64rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;

  &.pink {
    background: var(--theme-badge-bg, #fff0f6);
  }
  &.teal {
    background: var(--theme-pill-bg, #eaf7f6);
  }
}

.reminder-card-title {
  display: block;
  font-size: 29rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4658);
}

.reminder-card-meta {
  display: block;
  margin-top: 4rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #6b8498);
}

.reminder-desc {
  display: block;
  margin-top: 16rpx;
  font-size: 23rpx;
  line-height: 1.55;
  color: var(--theme-text-sub, #5c7588);
}

.time-pick-row {
  margin-top: 18rpx;
  padding-top: 16rpx;
  border-top: 1rpx dashed var(--theme-divider, #e7eff5);
}

.time-pick-label {
  display: block;
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #6b8498);
  margin-bottom: 12rpx;
}

.time-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
}

.time-chip {
  padding: 10rpx 22rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #f4f7fa);
  border: 1rpx solid var(--theme-input-border, transparent);
  color: var(--theme-text-sub, #567185);
  font-size: 24rpx;
  font-weight: 600;

  &.active {
    background: var(--theme-badge-bg, #fff0f6);
    color: var(--theme-badge-text, #d64580);
    border-color: var(--theme-accent-solid, #ff8cb8);
  }
}

.reminder-card-foot {
  margin-top: 18rpx;
  padding-top: 16rpx;
  border-top: 1rpx solid var(--theme-divider, #f1f5f8);
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.quota-text {
  font-size: 23rpx;
  color: var(--theme-text-sub, #5c7588);
  font-weight: 600;
}

.subscribe-mini-btn {
  padding: 10rpx 24rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 23rpx;
  font-weight: 700;

  &.teal {
    background: var(--theme-badge-bg, #eaf7f6);
    color: var(--theme-badge-text, #2f7a78);
  }
}

.reminder-tip-box {
  background: var(--theme-surface-soft, #f7fafc);
  border-radius: 22rpx;
  padding: 20rpx 22rpx;
  border: 1rpx solid var(--theme-divider, #e7eff5);
}

.reminder-tip-title {
  display: block;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #466075);
  margin-bottom: 8rpx;
}

.reminder-tip-line {
  display: block;
  font-size: 22rpx;
  line-height: 1.6;
  color: var(--theme-text-muted, #6b8498);
  margin-top: 4rpx;
}
</style>
