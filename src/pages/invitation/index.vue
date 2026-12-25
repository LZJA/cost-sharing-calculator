<template>
  <view v-if="token" class="sharing-page" :class="themeClass" :style="themeStyle">
    <CustomHeader title="分账权限确认" />
    <view class="sharing-card">
      <template v-if="invitation">
        <text class="sharing-title">{{ invitation.ownerName }} 授权使用分账方案</text>
        <text class="calculator-name">「{{ invitation.calculatorName }}」</text>
        <text class="sharing-note">确认后可查看该分账计算器与水电等费用账单明细，并支持录入账单。方案配置与权限由管理员维护，你在其他方案里的数据保持独立。</text>
        <form v-if="canManageCompanions" @submit="accept">
          <text v-if="!invitation.alreadyJoined" class="sharing-note">对账备注名</text>
          <input
            v-if="!invitation.alreadyJoined"
            v-model="displayName"
            name="nickname"
            type="nickname"
            class="sharing-input"
            maxlength="40"
            placeholder="点此填入昵称或备注名，便于核对账目"
            @blur="onNicknameSync"
            @change="onNicknameSync"
          />
          <button class="sharing-primary" form-type="submit" :loading="busy" :disabled="busy">{{ invitation.alreadyJoined ? '打开计算器' : '确认接入方案' }}</button>
        </form>
        <text v-else class="sharing-note">请在真实微信客户端正式版小程序中打开并确认接入分账方案。</text>
        <button class="home-button" @tap="goHome">返回我的计算器</button>
      </template>
      <template v-else>
        <text v-if="!error" class="sharing-note">正在读取分账方案…</text>
        <text v-if="error" class="sharing-error">{{ error }}</text>
        <button v-if="error" class="sharing-primary" @tap="load">重新加载</button>
        <button class="home-button" @tap="goHome">返回我的计算器</button>
      </template>
    </view>
  </view>
</template>
<script setup>
import { ref } from 'vue';
import { onLoad, onShow } from '@dcloudio/uni-app';
import CustomHeader from '@/components/CustomHeader/CustomHeader.vue';
import api from '@/api/costSharingApi.js';
import { useAppTheme } from '@/utils/theme.js';
import { useRealWeChatUser } from '@/utils/clientEnv.js';

const { themeClass, themeStyle, syncChrome } = useAppTheme();
const { canManageCompanions, refreshClientEnv } = useRealWeChatUser();
onShow(() => { refreshClientEnv(); syncChrome(false); });
const token = ref('');
const invitation = ref(null);
const busy = ref(false);
const error = ref('');
const displayName = ref('');
const goHome = () => {
  if (typeof uni.switchTab === 'function') {
    uni.switchTab({
      url: '/pages/home/home',
      fail: () => typeof uni.reLaunch === 'function' && uni.reLaunch({ url: '/pages/home/home' }),
    });
  } else if (typeof uni.reLaunch === 'function') {
    uni.reLaunch({ url: '/pages/home/home' });
  }
};
const load = async () => {
  error.value = ''; invitation.value = null;
  if (!token.value) { return; }
  try {
    const [preview, account] = await Promise.all([api.companion.preview(token.value), api.auth.me()]);
    invitation.value = preview;
    displayName.value = account.displayName === '微信用户' ? '' : account.displayName;
  } catch (e) { error.value = e.message; }
};
const onNicknameSync = (e) => {
  const value = e?.detail?.value;
  if (typeof value === 'string' && value !== displayName.value) {
    displayName.value = value;
  }
};
const accept = async (e) => {
  refreshClientEnv();
  if (busy.value || !canManageCompanions.value) return;
  const formValue = e?.detail?.value?.nickname;
  if (typeof formValue === 'string') {
    displayName.value = formValue;
  }
  if (!invitation.value?.alreadyJoined && !displayName.value.trim()) { uni.showToast({ title: '请填写对账备注名', icon: 'none' }); return; }
  busy.value = true;
  try {
    if (!invitation.value?.alreadyJoined) await api.auth.rename(displayName.value.trim());
    const id = await api.companion.accept(token.value);
    uni.redirectTo({ url: `/subpackages/manage/calculator/index?id=${id}` });
  } catch (e) { error.value = e.message; }
  finally { busy.value = false; }
};
onLoad((options) => {
  token.value = options?.token || '';
  if (!token.value) {
    goHome();
    return;
  }
  load();
});
</script>
<style scoped lang="scss">
@import '@/styles/sharing.scss';
.calculator-name { display: block; margin-top: 24rpx; font-size: 32rpx; color: var(--theme-accent-solid, #4c7b7c); line-height: 1.6; }
.empty-title { display: block; font-size: 32rpx; font-weight: 700; color: var(--theme-text-main, #2f4858); }
.home-button { background: transparent; color: var(--theme-text-sub, #6e8b9a); margin-top: 24rpx; font-size: 27rpx; }
.home-button::after { border: none; }
</style>
