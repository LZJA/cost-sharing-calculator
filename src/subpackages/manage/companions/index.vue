<template>
  <view v-if="calculatorId" class="sharing-page" :class="themeClass" :style="themeStyle">
    <CustomHeader title="分账权限" />
    <view v-if="loading && !loaded" class="sharing-card">
      <text class="sharing-note">正在读取权限信息…</text>
    </view>
    <template v-else>
      <view class="sharing-card">
        <text class="sharing-title">方案使用人</text>
        <text class="sharing-note">用于管理该分账方案的数据查看与录入权限，不会改变分账比例或历史金额。使用人可查看及录入水电等费用账单；管理员负责方案配置与记录维护。</text>
        <view v-for="person in group.people" :key="person.accountId" class="person-row">
          <view class="person-info">
            <AppAvatar
              :src="person.avatar"
              :name="person.displayName"
              :size="72"
              radius="24rpx"
              bg="var(--theme-badge-bg, #e6f3f0)"
              color="var(--theme-badge-text, #4a7d80)"
              :font-size="30"
            />
            <view class="person-text">
              <text class="person-name">{{ person.displayName }}</text>
              <text class="person-role">{{ person.role === 'OWNER' ? '管理员' : '使用人' }}</text>
            </view>
          </view>
          <button v-if="group.currentRole === 'OWNER' && person.role !== 'OWNER'" class="text-button danger" @tap="remove(person)">移除</button>
        </view>
        <text v-if="error" class="sharing-error" @tap="refresh">{{ error }} · 点击重试</text>
      </view>
      <view v-if="group.currentRole === 'OWNER' && canManageCompanions" class="sharing-card">
        <text class="sharing-title">添加使用人</text>
        <text class="sharing-note">每个链接限一人加入，7 天内有效。对方打开卡片并确认后，即可查看该分账方案与水电账单明细。</text>
        <button class="sharing-primary" :loading="busy" :disabled="busy" @tap="createInvite">生成加入链接</button>
        <view v-if="link" class="ready-invite"><text>加入链接已生成，可发送给对应人员</text><text class="invite-gift-hint">✨ 对方若是新用户，双方还将额外获赠 1 张精品装扮兑换券</text><button class="sharing-primary" open-type="share" data-invite="true">转发加入卡片</button></view>
        <view v-for="invite in group.invitations" :key="invite.id" class="person-row">
          <view><text class="person-name">待确认链接 #{{ invite.id }}</text><text class="person-role">{{ expiry(invite.expiresAt) }} 到期</text></view>
          <button class="text-button" @tap="revoke(invite.id)">撤销</button>
        </view>
        <text class="sharing-note">移除使用人会同时撤销未确认链接，之后可重新生成。</text>
      </view>
    </template>
  </view>
</template>
<script setup>
import { ref } from 'vue';
import { onLoad, onShareAppMessage, onShow } from '@dcloudio/uni-app';
import AppAvatar from '@/components/AppAvatar/AppAvatar.vue';
import CustomHeader from '@/components/CustomHeader/CustomHeader.vue';
import api from '@/api/costSharingApi.js';
import { useAppTheme } from '@/utils/theme.js';
import { useRealWeChatUser } from '@/utils/clientEnv.js';
import { buildInviteSharePath } from '@/utils/referral.js';

const { themeClass, themeStyle, syncChrome } = useAppTheme();
const { canManageCompanions, refreshClientEnv } = useRealWeChatUser();
onShow(() => { refreshClientEnv(); syncChrome(false); });
const calculatorId = ref('');
const group = ref({ people: [], invitations: [], currentRole: '' });
const link = ref(null);
const busy = ref(false);
const loading = ref(false);
const loaded = ref(false);
const error = ref('');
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
const expiry = (value) => value ? value.slice(0, 10) : '';
const refresh = async () => {
  if (!calculatorId.value) return;
  loading.value = true;
  try {
    group.value = await api.companion.list(calculatorId.value);
    error.value = '';
    if (link.value && !group.value.invitations.some(i => i.id === link.value.id)) link.value = null;
  } catch (e) { group.value = { people: [], invitations: [], currentRole: '' }; link.value = null; error.value = e.message; }
  finally { loading.value = false; loaded.value = true; }
};
const createInvite = async () => {
  refreshClientEnv();
  if (busy.value || !canManageCompanions.value) return;
  busy.value = true;
  try { link.value = await api.companion.invite(calculatorId.value); await refresh(); }
  catch (e) { error.value = e.message; }
  finally { busy.value = false; }
};
const revoke = async (id) => {
  try { await api.companion.revoke(calculatorId.value, id); if (link.value?.id === id) link.value = null; await refresh(); }
  catch (e) { error.value = e.message; }
};
const remove = (person) => uni.showModal({ title: '移除同伴', content: `移除“${person.displayName}”后，对方将无法再查看或新增账单，历史账单保留。所有未使用邀请也会撤销。`,
  success: async (res) => {
    if (!res.confirm) return;
    try { await api.companion.remove(calculatorId.value, person.accountId); link.value = null; await refresh(); }
    catch (e) { error.value = e.message; }
  }
});
onLoad((options) => {
  calculatorId.value = options?.id || '';
  if (!calculatorId.value) {
    goHome();
    return;
  }
  refresh();
});
onShareAppMessage((event) => {
  if (event.from === 'button' && link.value && Date.parse(link.value.expiresAt) > Date.now()) return {
    title: '邀请你一起分账记账',
    path: buildInviteSharePath(`/pages/invitation/index?token=${encodeURIComponent(link.value.token)}`, { scene: 'calculator' })
  };
  return { title: '小脑瓜共享记账分账', path: buildInviteSharePath('/pages/home/home', { scene: 'calculator' }) };
});
</script>
<style scoped lang="scss">
@import '@/styles/sharing.scss';
.person-row { display: flex; align-items: center; justify-content: space-between; gap: 20rpx; padding: 28rpx 0; border-bottom: 1rpx solid var(--theme-divider, #edf1f2); }
.person-info { display: flex; align-items: center; gap: 20rpx; min-width: 0; flex: 1; }
.person-avatar { flex: 0 0 72rpx; width: 72rpx; height: 72rpx; line-height: 72rpx; text-align: center; border-radius: 24rpx; color: var(--theme-badge-text, #4a7d80); background: var(--theme-badge-bg, #e6f3f0); font-size: 30rpx; font-weight: 700; }
.person-text { display: flex; align-items: baseline; gap: 16rpx; min-width: 0; }
.person-name { font-size: 30rpx; line-height: 42rpx; color: var(--theme-text-main, #436674); white-space: nowrap; }
.person-role { color: var(--theme-text-muted, #8b9ea6); font-size: 23rpx; line-height: 34rpx; white-space: nowrap; }
.text-button { flex-shrink: 0; padding: 12rpx 0 12rpx 20rpx; background: transparent; color: var(--theme-accent-solid, #5c8796); font-size: 25rpx; line-height: 1.5; margin: 0; }
.text-button::after { border: none; }
.danger { color: #ef4444; }
.ready-invite { margin-top: 24rpx; background: rgba(16, 185, 129, 0.12); border: 1rpx solid rgba(16, 185, 129, 0.28); padding: 24rpx; border-radius: 20rpx; color: var(--theme-inc-color, #4d8278); font-size: 25rpx; }
.invite-gift-hint { display: block; margin-top: 8rpx; font-size: 21rpx; color: var(--theme-text-sub, #5a7c9a); }
</style>
