<template>
  <view v-if="token" class="sharing-page" :class="themeClass" :style="themeStyle">
    <CustomHeader title="账本权限确认" />
    <view class="sharing-card">
      <template v-if="invitation">
        <view class="invite-hero">
          <BookAvatar
            :avatar="invitation.bookAvatar"
            :icon="invitation.bookIcon || '💑'"
            :personal="false"
            :size="96"
            :icon-size="48"
            radius="28rpx"
          />
          <view class="invite-hero-copy">
            <text class="sharing-title">{{ invitation.ownerName }} 授权接入账本</text>
            <text class="book-name">「{{ invitation.bookName }}」</text>
          </view>
        </view>
        <text class="member-pill">当前使用人：{{ invitation.memberCount }} 位</text>
        <text class="sharing-note">
          确认后可在此账本内记录收支明细、核对分类统计与月度结算。本人录入的账目随时可改删，账本配置由管理员维护，你的个人账本数据仍完全独立。
        </text>
        <form v-if="canManageCompanions" @submit="accept">
          <template v-if="!invitation.alreadyJoined">
            <text class="field-label">对账备注名</text>
            <input
              v-model="displayName"
              name="nickname"
              type="nickname"
              class="sharing-input"
              maxlength="40"
              placeholder="点此填入昵称或备注名，便于核对账目"
              @blur="onNicknameSync"
              @change="onNicknameSync"
            />
          </template>
          <button class="sharing-primary accept-btn" form-type="submit" :loading="busy" :disabled="busy">
            {{ invitation.alreadyJoined ? "打开账本" : "确认接入账本" }}
          </button>
        </form>
        <text v-else class="sharing-note">请在真实微信客户端正式版小程序中打开并确认接入账本。</text>
        <button class="home-button" @tap="goLedger">返回我的记账簿</button>
      </template>

      <template v-else>
        <text v-if="!error" class="sharing-note">正在读取账本信息…</text>
        <text v-if="error" class="sharing-error">{{ error }}</text>
        <button v-if="error" class="sharing-primary" @tap="load">重新加载</button>
        <button class="home-button" @tap="goLedger">返回我的记账簿</button>
      </template>
    </view>
  </view>
</template>

<script setup>
import { ref } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import BookAvatar from "@/components/BookAvatar/BookAvatar.vue";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import api from "@/api/costSharingApi.js";
import { useAppTheme } from "@/utils/theme.js";
import { useRealWeChatUser } from "@/utils/clientEnv.js";

const { themeClass, themeStyle, syncChrome } = useAppTheme();
const { canManageCompanions, refreshClientEnv } = useRealWeChatUser();
onShow(() => { refreshClientEnv(); syncChrome(false); });
import { trackEvent } from "@/utils/analytics.js";
import { setActiveLedgerBookId } from "@/utils/ledger.js";

const token = ref("");
const invitation = ref(null);
const busy = ref(false);
const error = ref("");
const displayName = ref("");

const goLedger = () => {
  if (typeof uni.switchTab === "function") {
    uni.switchTab({
      url: "/pages/ledger/index",
      fail: () => typeof uni.reLaunch === "function" && uni.reLaunch({ url: "/pages/ledger/index" }),
    });
  } else if (typeof uni.reLaunch === "function") {
    uni.reLaunch({ url: "/pages/ledger/index" });
  }
};

const load = async () => {
  error.value = "";
  invitation.value = null;
  if (!token.value) {
    return;
  }
  try {
    const [preview, account] = await Promise.all([
      api.ledger.previewBookInvite(token.value),
      api.auth.me(),
    ]);
    invitation.value = preview;
    displayName.value = account?.displayName === "微信用户" ? "" : (account?.displayName || "");
    if (typeof trackEvent === "function") {
      trackEvent("invite_action", { page: "ledgerInvite", bookId: preview?.bookId ?? null, props: { step: "preview", target: "book" } });
    }
  } catch (e) {
    error.value = e?.message || "邀请已失效，请联系账本创建者重新邀请";
  }
};

const onNicknameSync = (e) => {
  const value = e?.detail?.value;
  if (typeof value === "string" && value !== displayName.value) {
    displayName.value = value;
  }
};

const accept = async (e) => {
  refreshClientEnv();
  if (busy.value || !invitation.value || !canManageCompanions.value) return;
  if (invitation.value.alreadyJoined) {
    setActiveLedgerBookId(invitation.value.bookId);
    goLedger();
    return;
  }
  const formValue = e?.detail?.value?.nickname;
  if (typeof formValue === "string") {
    displayName.value = formValue;
  }
  if (!displayName.value.trim()) {
    uni.showToast({ title: "请填写对账备注名", icon: "none" });
    return;
  }
  busy.value = true;
  try {
    await api.auth.rename(displayName.value.trim());
    const result = await api.ledger.acceptBookInvite(token.value);
    if (typeof trackEvent === "function") {
      trackEvent("invite_action", { page: "ledgerInvite", bookId: result?.bookId || invitation.value.bookId, props: { step: "accept", target: "book" }, immediate: true });
    }
    setActiveLedgerBookId(result?.bookId || invitation.value.bookId);
    uni.showToast({ title: "已接入账本", icon: "success" });
    setTimeout(() => goLedger(), 350);
  } catch (e) {
    error.value = e?.message || "加入失败，请稍后重试";
  } finally {
    busy.value = false;
  }
};

onLoad((options) => {
  token.value = options?.token || "";
  if (!token.value) {
    goLedger();
    return;
  }
  load();
});
</script>

<style scoped lang="scss">
@import "@/styles/sharing.scss";
.invite-hero {
  display: flex;
  align-items: center;
  gap: 20rpx;
}
.invite-icon {
  width: 92rpx;
  height: 92rpx;
  line-height: 92rpx;
  text-align: center;
  border-radius: 26rpx;
  background: var(--theme-badge-bg, #fff2f7);
  font-size: 48rpx;
  flex-shrink: 0;
}
.invite-hero-copy { flex: 1; min-width: 0; }
.book-name {
  display: block;
  margin-top: 8rpx;
  font-size: 31rpx;
  color: var(--theme-accent-solid, #4c7b7c);
  font-weight: 700;
  line-height: 1.5;
}
.member-pill {
  display: inline-block;
  margin-top: 18rpx;
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #edf6f3);
  color: var(--theme-badge-text, #4a7d80);
  font-size: 22rpx;
  font-weight: 600;
}
.field-label {
  display: block;
  margin-top: 16rpx;
  font-size: 24rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #5b7988);
}
.accept-btn {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #ffffff);
}
.empty-title {
  display: block;
  font-size: 32rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4858);
}
.home-button {
  background: transparent;
  color: var(--theme-text-sub, #6e8b9a);
  margin-top: 24rpx;
  font-size: 27rpx;
}
.home-button::after { border: none; }
</style>
