<template>
  <view class="sharing-page" :class="themeClass" :style="themeStyle">
    <CustomHeader title="一起分账" />
    <view class="sharing-card">
      <template v-if="invitation">
        <text class="sharing-title">{{ invitation.ownerName }} 邀请你</text>
        <text class="calculator-name">加入「{{ invitation.calculatorName }}」</text>
        <text class="sharing-note">加入后可查看计算器及其全部账单，也可以新增账单。配置和同伴由创建者管理。你在其他计算器里的数据仍独立。</text>
        <form @submit="accept">
          <text v-if="!invitation.alreadyJoined" class="sharing-note">给同伴看的名字</text>
          <input
            v-if="!invitation.alreadyJoined"
            v-model="displayName"
            name="nickname"
            type="nickname"
            class="sharing-input"
            maxlength="40"
            placeholder="点此一键填入微信昵称，方便同伴辨认"
            @blur="onNicknameSync"
            @change="onNicknameSync"
          />
          <button class="sharing-primary" form-type="submit" :loading="busy" :disabled="busy">{{ invitation.alreadyJoined ? '打开计算器' : '确认加入' }}</button>
        </form>
        <button class="home-button" @tap="goHome">返回我的计算器</button>
      </template>
      <template v-else-if="!token">
        <text class="empty-title">暂未选择分账方案</text>
        <text class="sharing-note">请返回分账首页选择已有方案或新建分账方案。</text>
        <button class="sharing-primary" @tap="goHome">前往分账首页</button>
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

const { themeClass, themeStyle, syncChrome } = useAppTheme();
onShow(() => { syncChrome(false); });
const token = ref('');
const invitation = ref(null);
const busy = ref(false);
const error = ref('');
const displayName = ref('');
const goHome = () => uni.reLaunch({ url: '/pages/home/home' });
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
  if (busy.value) return;
  const formValue = e?.detail?.value?.nickname;
  if (typeof formValue === 'string') {
    displayName.value = formValue;
  }
  if (!invitation.value?.alreadyJoined && !displayName.value.trim()) { uni.showToast({ title: '请填写给同伴看的名字', icon: 'none' }); return; }
  busy.value = true;
  try {
    if (!invitation.value?.alreadyJoined) await api.auth.rename(displayName.value.trim());
    const id = await api.companion.accept(token.value);
    uni.redirectTo({ url: `/pages/calculator/index?id=${id}` });
  } catch (e) { error.value = e.message; }
  finally { busy.value = false; }
};
onLoad((options) => { token.value = options.token || ''; load(); });
</script>
<style scoped lang="scss">
@import '@/styles/sharing.scss';
.calculator-name { display: block; margin-top: 24rpx; font-size: 32rpx; color: var(--theme-accent-solid, #4c7b7c); line-height: 1.6; }
.empty-title { display: block; font-size: 32rpx; font-weight: 700; color: var(--theme-text-main, #2f4858); }
.home-button { background: transparent; color: var(--theme-text-sub, #6e8b9a); margin-top: 24rpx; font-size: 27rpx; }
.home-button::after { border: none; }
</style>
