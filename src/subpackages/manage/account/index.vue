<template>
  <view class="sharing-page" :class="themeClass" :style="themeStyle">
    <CustomHeader title="我的账号" />
    <view class="sharing-card">
      <view class="account-avatar-row">
        <AppAvatar
          :src="account?.avatar"
          :name="displayName || account?.displayName || '我'"
          :size="108"
          radius="32rpx"
          :bg="theme.accent"
          :color="theme.accentText"
          :font-size="44"
          fallback="我"
        />
        <view class="account-avatar-actions">
          <text class="sharing-title">个人头像</text>
          <text class="sharing-note compact">用于个人主页与账单记录展示</text>
          <view class="avatar-btn-row">
            <button
              class="mini-avatar-btn primary"
              open-type="chooseAvatar"
              :disabled="uploadingAvatar || !account"
              @chooseavatar="onWechatChooseAvatar"
            >
              微信头像
            </button>
            <button
              class="mini-avatar-btn"
              :disabled="uploadingAvatar || !account"
              @tap="pickAlbumAvatar"
            >
              相册裁剪
            </button>
            <button
              v-if="account?.avatar"
              class="mini-avatar-btn danger"
              :disabled="uploadingAvatar"
              @tap="clearAvatar"
            >
              清除
            </button>
          </view>
        </view>
      </view>
    </view>

    <view class="sharing-card">
      <text class="sharing-title">我的显示名称</text>
      <text class="sharing-note">点击输入框可一键填入微信昵称，用于在记账明细与分账记录中标识记录人，与分账方案里的费用承担人名称相互独立。</text>
      <form @submit="save">
        <input
          v-model="displayName"
          name="nickname"
          type="nickname"
          class="sharing-input"
          maxlength="40"
          placeholder="点此一键填入微信昵称"
          @blur="onNicknameSync"
          @change="onNicknameSync"
        />
        <button class="sharing-primary" form-type="submit" :loading="busy" :disabled="busy || !account">保存名称</button>
      </form>
      <text v-if="error" class="sharing-error">{{ error }}</text>
    </view>

    <view class="sharing-card" @tap="openThemeCenter">
      <view class="theme-entry-row">
        <view>
          <text class="sharing-title">外观主题</text>
          <text class="theme-entry-sub">当前：{{ theme.name }} · 共 {{ APP_THEMES.length }} 套浅色与暗夜风格</text>
        </view>
        <text class="theme-entry-go">去切换 ›</text>
      </view>
    </view>
  </view>
</template>
<script setup>
import { ref } from 'vue';
import { onLoad, onShow } from '@dcloudio/uni-app';
import AppAvatar from '@/components/AppAvatar/AppAvatar.vue';
import CustomHeader from '@/components/CustomHeader/CustomHeader.vue';
import api from '@/api/costSharingApi.js';
import { APP_THEMES, hydrateThemeFromAccount, useAppTheme } from '@/utils/theme.js';
import { chooseCardBackground, deleteFromCloud, uploadImageWithCompress } from '@/utils/uploadImage.js';

const { theme, themeClass, themeStyle, syncChrome } = useAppTheme();
const account = ref(null);
const displayName = ref('');
const error = ref('');
const busy = ref(false);
const uploadingAvatar = ref(false);
const openThemeCenter = () => uni.navigateTo({ url: '/subpackages/manage/theme/index' });
onLoad(async () => {
  try {
    account.value = await api.auth.me();
    displayName.value = account.value?.displayName === '微信用户' ? '' : (account.value?.displayName || '');
    hydrateThemeFromAccount(account.value);
  } catch (e) { error.value = e.message; }
});
onShow(() => {
  syncChrome(false);
});
const onNicknameSync = (e) => {
  const value = e?.detail?.value;
  if (typeof value === 'string' && value !== displayName.value) {
    displayName.value = value;
  }
};
const save = async (e) => {
  if (busy.value) return;
  const formValue = e?.detail?.value?.nickname;
  if (typeof formValue === 'string') {
    displayName.value = formValue;
  }
  if (!displayName.value.trim()) { uni.showToast({ title: '请填写名字', icon: 'none' }); return; }
  busy.value = true;
  try { account.value = await api.auth.rename(displayName.value.trim()); error.value = ''; uni.showToast({ title: '已保存', icon: 'success' }); }
  catch (e) { error.value = e.message; }
  finally { busy.value = false; }
};
const uploadAndSaveAvatar = async (tempPath) => {
  if (!tempPath || uploadingAvatar.value) return;
  uploadingAvatar.value = true;
  try {
    const oldAvatar = account.value?.avatar || '';
    const { fileID } = await uploadImageWithCompress(tempPath, { folder: 'user-avatars', slot: 'avatar', quality: 78, needCompress: true });
    account.value = await api.auth.updateAvatar(fileID);
    if (oldAvatar && oldAvatar !== fileID) {
      deleteFromCloud(oldAvatar).catch(() => {});
    }
    uni.showToast({ title: '头像已更新', icon: 'success' });
  } catch (e) {
    uni.showToast({ title: e?.message || '更新头像失败', icon: 'none' });
  } finally {
    uploadingAvatar.value = false;
  }
};
const onWechatChooseAvatar = (e) => {
  const url = e?.detail?.avatarUrl;
  if (url) uploadAndSaveAvatar(url);
};
const pickAlbumAvatar = () => {
  chooseCardBackground({
    cardType: 'account-avatar',
    cropWidth: 400,
    cropHeight: 400,
    onDirectSelected: (tempPath) => uploadAndSaveAvatar(tempPath),
  });
};
const setCardBackground = async (tempPath, cardType = '') => {
  if (tempPath && cardType === 'account-avatar') await uploadAndSaveAvatar(tempPath);
};
const clearAvatar = async () => {
  if (uploadingAvatar.value) return;
  uploadingAvatar.value = true;
  try {
    const oldAvatar = account.value?.avatar || '';
    account.value = await api.auth.updateAvatar('');
    if (oldAvatar) deleteFromCloud(oldAvatar).catch(() => {});
    uni.showToast({ title: '已恢复默认头像', icon: 'success' });
  } catch (e) {
    uni.showToast({ title: e?.message || '操作失败', icon: 'none' });
  } finally {
    uploadingAvatar.value = false;
  }
};
defineExpose({ setCardBackground });
</script>
<style scoped lang="scss">
@import '@/styles/sharing.scss';
.account-avatar-row {
  display: flex;
  align-items: center;
  gap: 22rpx;
}
.account-avatar-actions {
  flex: 1;
  min-width: 0;
}
.sharing-note.compact {
  margin: 6rpx 0 14rpx;
}
.avatar-btn-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12rpx;
}
.mini-avatar-btn {
  margin: 0;
  padding: 0 22rpx;
  height: 58rpx;
  line-height: 58rpx;
  border-radius: 999rpx;
  font-size: 23rpx;
  font-weight: 700;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-sub, #4b6884);
  &::after { border: none; }
}
.mini-avatar-btn.primary {
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-accent-solid, #ff6b9d);
}
.mini-avatar-btn.danger {
  background: rgba(239, 68, 68, 0.1);
  color: #ef4444;
}
.theme-entry-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}
.theme-entry-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 24rpx;
  color: var(--theme-text-muted, #7a929d);
}
.theme-entry-go {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #ff6b9d);
  flex-shrink: 0;
}
</style>
