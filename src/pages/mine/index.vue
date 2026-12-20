<template>
  <view class="container" :class="themeClass" :style="themeStyle">
    <view class="status-bar" :style="{ height: statusBarHeight + 'px' }"></view>
    <view class="top-bar" :style="{ minHeight: navHeight + 'px', paddingRight: rightInset + 'px' }">
      <text class="page-title">我的</text>
    </view>

    <!-- 个人名片卡 -->
    <view class="mine-card profile-card">
      <view class="profile-top">
        <view class="avatar-trigger" @tap="openAvatarSheet">
          <AppAvatar
            :src="account?.avatar"
            :name="account?.displayName || '我'"
            :size="96"
            radius="30rpx"
            :bg="theme.accent"
            :color="theme.accentText"
            :font-size="40"
            fallback="我"
          />
          <view class="avatar-cam-badge">
            <AppIcon name="camera" color="#ffffff" :size="18" raw-color />
          </view>
        </view>
        <view class="profile-copy">
          <view class="profile-name-row">
            <text class="profile-name">{{ account?.displayName || "微信用户" }}</text>
            <view class="rename-pill" @tap="openRenameModal">
              <AppIcon name="edit" :color="theme.accentSolid" :size="22" />
              <text>改称呼</text>
            </view>
          </view>
          <text class="profile-sub">
            {{
              account?.id
                ? account.ledgerDaysCount != null
                  ? `已累计记账 ${Number(account.ledgerDaysCount || 0)} 天 · ${Number(account.ledgerEntryCount || 0)} 笔`
                  : `已累计记账 ${Number(account.ledgerEntryCount || 0)} 笔`
                : "正在加载账号信息…"
            }}
          </text>
        </view>
      </view>

      <view class="profile-stats">
        <view class="pstat-item" @tap="openLedgerTab">
          <text class="pstat-num">{{ books.length }}</text>
          <text class="pstat-label">记账本</text>
        </view>
        <view class="pstat-sep"></view>
        <view class="pstat-item" @tap="openHomeTab">
          <text class="pstat-num">{{ activeCalcCount }}</text>
          <text class="pstat-label">分账计算器</text>
        </view>
        <view class="pstat-sep"></view>
        <view class="pstat-item" @tap="openThemeCenter">
          <text class="pstat-num">{{ APP_THEMES.length }}</text>
          <text class="pstat-label">套外观主题</text>
        </view>
      </view>
    </view>

    <!-- 外观主题（21 套皮肤直达 + 快捷切换） -->
    <view class="mine-card">
      <view class="card-head" @tap="openThemeCenter">
        <view class="card-head-left">
          <view class="head-ic" :style="{ background: theme.badgeBg }">
            <AppIcon name="palette" :color="theme.accentSolid" :size="30" />
          </view>
          <view>
            <text class="card-title">外观主题</text>
            <text class="card-sub">当前：{{ theme.name }}（{{ theme.isDark ? "暗夜玻璃" : "浅色意境" }}）</text>
          </view>
        </view>
        <view class="card-more">
          <text>全部 {{ APP_THEMES.length }} 套 ›</text>
        </view>
      </view>

      <scroll-view
        class="quick-theme-scroll"
        scroll-x
        scroll-with-animation
        :scroll-left="quickThemeScrollLeft"
        :show-scrollbar="false"
        @scroll="onQuickThemeScroll"
      >
        <view class="quick-theme-row">
          <view
            v-for="(item, idx) in quickThemes"
            :key="item.key"
            :id="'qt-chip-' + idx"
            class="qt-chip"
            :class="{ active: item.key === themeKey }"
            @tap="handleQuickSelectTheme(item.key, idx)"
          >
            <view class="qt-swatch" :style="{ background: item.bg }">
              <view class="qt-dot" :style="{ background: item.accentSolid }"></view>
            </view>
            <text class="qt-name">{{ item.name }}</text>
          </view>
        </view>
      </scroll-view>
    </view>

    <!-- 隐私保护默认设置 -->
    <view class="mine-card">
      <view class="card-head static">
        <view class="card-head-left">
          <view class="head-ic" :style="{ background: theme.badgeBg }">
            <AppIcon :name="summaryHidden || walletHidden ? 'eye-off' : 'eye'" :color="theme.accentSolid" :size="30" />
          </view>
          <view>
            <text class="card-title">隐私保护</text>
            <text class="card-sub">与记账簿首页及荷包详情页小眼睛实时同步</text>
          </view>
        </view>
      </view>

      <view class="setting-row">
        <view class="setting-texts">
          <text class="setting-name">汇总卡隐藏收支与结余</text>
          <text class="setting-desc">开启后记账首页支出、收入、结余与预算显示为 ****</text>
        </view>
        <AppSwitch :checked="summaryHidden" :color="theme.accentSolid" @change="onToggleSummaryPrivacy" />
      </view>

      <view class="setting-row">
        <view class="setting-texts">
          <text class="setting-name">攒钱荷包隐藏余额与明细</text>
          <text class="setting-desc">开启后首页荷包余额及荷包详情明细默认脱敏显示</text>
        </view>
        <AppSwitch :checked="walletHidden" :color="theme.accentSolid" @change="onToggleWalletPrivacy" />
      </view>
    </view>

    <!-- 账本与常用管理 -->
    <view class="mine-card">
      <view class="card-head static">
        <view class="card-head-left">
          <view class="head-ic" :style="{ background: theme.badgeBg }">
            <AppIcon name="book" :color="theme.accentSolid" :size="30" />
          </view>
          <view>
            <text class="card-title">账本与资产管理</text>
            <text class="card-sub">管理个人与共享账本封面、成员和常用工具</text>
          </view>
        </view>
      </view>

      <view class="menu-row" @tap="openCurrentWallets">
        <view class="menu-left">
          <view>
            <text class="menu-title">攒钱荷包</text>
            <text class="menu-sub">当前账本「{{ currentBook?.name || "个人账本" }}」</text>
          </view>
        </view>
        <text class="menu-arrow">前往 ›</text>
      </view>

      <view class="menu-row" @tap="openBillHistory">
        <view class="menu-left">
          <view>
            <text class="menu-title">历史分账账单</text>
            <text class="menu-sub">查看所有已保存的 AA 分账记录与收款状态</text>
          </view>
        </view>
        <text class="menu-arrow">前往 ›</text>
      </view>

      <view class="menu-row" @tap="openAccountDetail">
        <view class="menu-left">
          <view>
            <text class="menu-title">账号与称呼详情</text>
            <text class="menu-sub">查看账号编号与修改给同伴展示的名字</text>
          </view>
        </view>
        <text class="menu-arrow">前往 ›</text>
      </view>

      <!-- 我的账本快速列表 -->
      <view v-if="books.length" class="books-sub-list">
        <text class="books-sub-title">我的记账本（点击切换或管理）</text>
        <view
          v-for="b in books"
          :key="b.id"
          class="book-mini-row"
          :class="{ active: currentBook && String(currentBook.id) === String(b.id) }"
          @tap="switchAndOpenLedger(b)"
        >
          <view class="bm-left">
            <BookAvatar :book="b" :size="54" :icon-size="26" radius="16rpx" />
            <view class="bm-copy">
              <view class="bm-title-row">
                <text class="bm-name">{{ b.name }}</text>
                <text v-if="currentBook && String(currentBook.id) === String(b.id)" class="bm-cur">当前</text>
              </view>
              <text class="bm-meta">
                {{ b.personal ? "个人私密账本" : `${b.memberCount}人共记 · ${b.currentRole === "OWNER" ? "我创建的" : "受邀加入"}` }}
              </text>
            </view>
          </view>
          <text v-if="!b.personal" class="bm-manage" @tap.stop="openBookManage(b.id)">管理 ›</text>
        </view>
      </view>
    </view>

    <!-- 更换头像弹窗 -->
    <view v-if="avatarSheetVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="avatarSheetVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <view>
            <text class="sheet-title">设置个人头像</text>
            <text class="sheet-sub">将自动同步到共享账本、统计排行与同伴列表</text>
          </view>
          <text class="sheet-close" @tap="avatarSheetVisible = false">✕</text>
        </view>
        <view class="sheet-body-inner avatar-sheet-body">
          <AppAvatar
            :src="account?.avatar"
            :name="account?.displayName || '我'"
            :size="128"
            radius="36rpx"
            :bg="theme.accent"
            :color="theme.accentText"
            :font-size="52"
            fallback="我"
          />
          <view class="avatar-actions">
            <button
              class="sheet-btn primary avatar-action-btn"
              open-type="chooseAvatar"
              :disabled="uploadingAvatar"
              @chooseavatar="onWechatChooseAvatar"
            >
              使用微信头像
            </button>
            <button
              class="sheet-btn secondary avatar-action-btn"
              :disabled="uploadingAvatar"
              @tap="pickAlbumAvatar"
            >
              从相册选图并裁剪
            </button>
            <button
              v-if="account?.avatar"
              class="avatar-clear-btn"
              :disabled="uploadingAvatar"
              @tap="clearUserAvatar"
            >
              恢复默认首字头像
            </button>
          </view>
        </view>
      </view>
    </view>

    <!-- 修改称呼弹窗 -->
    <view v-if="renameVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="renameVisible = false"></view>
      <view class="modal-sheet">
        <view class="sheet-header">
          <view>
            <text class="sheet-title">修改给同伴看的名字</text>
            <text class="sheet-sub">用于共享账本与分账同伴列表展示</text>
          </view>
          <text class="sheet-close" @tap="renameVisible = false">✕</text>
        </view>
        <view class="sheet-body-inner">
          <input
            v-model="renameDraft"
            class="form-row-input"
            maxlength="40"
            placeholder="例如：李子"
            focus
          />
        </view>
        <view class="sheet-footer">
          <button class="sheet-btn secondary" @tap="renameVisible = false">取消</button>
          <button class="sheet-btn primary" :loading="savingName" :disabled="savingName" @tap="submitRename">
            保存名字
          </button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, getCurrentInstance, nextTick, onMounted, ref } from "vue";
import { onShareAppMessage, onShareTimeline, onShow } from "@dcloudio/uni-app";
import api from "@/api/costSharingApi.js";
import AppAvatar from "@/components/AppAvatar/AppAvatar.vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import AppSwitch from "@/components/AppSwitch/AppSwitch.vue";
import BookAvatar from "@/components/BookAvatar/BookAvatar.vue";
import { navigationLayout } from "@/utils/navigation.js";
import {
  chooseCardBackground,
  deleteFromCloud,
  uploadImageWithCompress,
} from "@/utils/uploadImage.js";
import {
  isSummaryPrivacyHidden,
  isWalletPrivacyHidden,
  resolveActiveLedgerBook,
  setActiveLedgerBookId,
  setSummaryPrivacyHidden,
  setWalletPrivacyHidden,
} from "@/utils/ledger.js";
import {
  APP_THEMES,
  hydrateThemeFromAccount,
  useAppTheme,
} from "@/utils/theme.js";

const { theme, themeKey, themeClass, themeStyle, syncChrome, selectTheme } = useAppTheme();
const pageInstance = getCurrentInstance();

const statusBarHeight = ref(20);
const navHeight = ref(44);
const rightInset = ref(16);

const account = ref(null);
const books = ref([]);
const calculators = ref([]);
const summaryHidden = ref(isSummaryPrivacyHidden());
const walletHidden = ref(isWalletPrivacyHidden());

const quickThemeScrollLeft = ref(0);
let actualQuickThemeScrollLeft = 0;

const renameVisible = ref(false);
const renameDraft = ref("");
const savingName = ref(false);
const avatarSheetVisible = ref(false);
const uploadingAvatar = ref(false);

const quickThemes = computed(() => APP_THEMES);

const onQuickThemeScroll = (e) => {
  actualQuickThemeScrollLeft = Number(e?.detail?.scrollLeft || 0);
};

const centerQuickThemeChip = (idx) => {
  if (idx < 0) return;
  nextTick(() => {
    try {
      const query = uni.createSelectorQuery().in(pageInstance?.proxy);
      query.select(".quick-theme-scroll").boundingClientRect();
      query.select(".quick-theme-scroll").scrollOffset();
      query.select(`#qt-chip-${idx}`).boundingClientRect();
      query.exec((res) => {
        const sr = res?.[0];
        const so = res?.[1];
        const ir = res?.[2];
        if (!sr || !ir) return;
        const cur = so?.scrollLeft ?? actualQuickThemeScrollLeft;
        const center = cur + (ir.left - sr.left) + ir.width / 2;
        const target = Math.max(0, Math.round(center - sr.width / 2));
        quickThemeScrollLeft.value = target === quickThemeScrollLeft.value ? target + 0.1 : target;
      });
    } catch (_) {}
  });
};

const centerActiveQuickTheme = () => {
  const idx = quickThemes.value.findIndex((t) => t.key === themeKey.value);
  if (idx >= 0) centerQuickThemeChip(idx);
};

const avatarChar = computed(() => {
  const name = String(account.value?.displayName || "我").trim();
  return name ? [...name][0] : "我";
});

const currentBook = computed(() => resolveActiveLedgerBook(books.value));
const activeCalcCount = computed(() => (calculators.value || []).filter((c) => !c?.archived).length);
const bookVisual = (b) => getBookVisual(b?.icon, b?.personal !== false);

const refreshData = async () => {
  try {
    const [me, bookList, calcList] = await Promise.all([
      api.auth.me().catch(() => null),
      api.ledger.books().catch(() => []),
      api.calculator.getAll().catch(() => []),
    ]);
    if (me) {
      account.value = me;
      hydrateThemeFromAccount(me);
    }
    books.value = Array.isArray(bookList) ? bookList : [];
    calculators.value = Array.isArray(calcList) ? calcList : [];
  } catch (_) {}
};

const handleQuickSelectTheme = async (key, idx) => {
  if (typeof idx === "number") centerQuickThemeChip(idx);
  const applied = await selectTheme(key, (k) => api.auth.updateTheme(k), { includeTabBar: true });
  uni.showToast({ title: `已切换「${applied.name}」`, icon: "none" });
};

const onToggleSummaryPrivacy = (e) => {
  summaryHidden.value = setSummaryPrivacyHidden(Boolean(e?.detail?.value));
};

const onToggleWalletPrivacy = (e) => {
  walletHidden.value = setWalletPrivacyHidden(Boolean(e?.detail?.value));
};

const openAvatarSheet = () => {
  avatarSheetVisible.value = true;
};

const uploadAndSaveUserAvatar = async (tempFilePath) => {
  if (!tempFilePath || uploadingAvatar.value) return;
  uploadingAvatar.value = true;
  try {
    const oldAvatar = account.value?.avatar || "";
    const { fileID } = await uploadImageWithCompress(tempFilePath, {
      folder: "user-avatars",
      quality: 70,
      needCompress: true,
    });
    account.value = await api.auth.updateAvatar(fileID);
    avatarSheetVisible.value = false;
    if (oldAvatar && oldAvatar.startsWith("cloud://") && oldAvatar !== fileID) {
      deleteFromCloud(oldAvatar).catch(() => {});
    }
    uni.showToast({ title: "头像已更新", icon: "success" });
  } catch (err) {
    console.error("更新个人头像失败", err);
    uni.showToast({ title: err?.message || "更新头像失败，请重试", icon: "none" });
  } finally {
    uploadingAvatar.value = false;
  }
};

const onWechatChooseAvatar = (e) => {
  const url = e?.detail?.avatarUrl;
  if (!url) return;
  uploadAndSaveUserAvatar(url);
};

const pickAlbumAvatar = () => {
  avatarSheetVisible.value = false;
  chooseCardBackground({
    cardType: "user-avatar",
    cropWidth: 400,
    cropHeight: 400,
    onDirectSelected: (tempPath) => uploadAndSaveUserAvatar(tempPath),
  });
};

const setCardBackground = async (tempFilePath, cardType = "") => {
  if (!tempFilePath) return;
  if (cardType === "user-avatar") {
    await uploadAndSaveUserAvatar(tempFilePath);
  }
};

const clearUserAvatar = async () => {
  if (uploadingAvatar.value) return;
  uploadingAvatar.value = true;
  try {
    const oldAvatar = account.value?.avatar || "";
    account.value = await api.auth.updateAvatar("");
    avatarSheetVisible.value = false;
    if (oldAvatar && oldAvatar.startsWith("cloud://")) {
      deleteFromCloud(oldAvatar).catch(() => {});
    }
    uni.showToast({ title: "已恢复默认头像", icon: "success" });
  } catch (err) {
    uni.showToast({ title: err?.message || "操作失败", icon: "none" });
  } finally {
    uploadingAvatar.value = false;
  }
};

defineExpose({ setCardBackground });

const openRenameModal = () => {
  renameDraft.value = account.value?.displayName || "";
  renameVisible.value = true;
};

const submitRename = async () => {
  if (savingName.value) return;
  const trimmed = renameDraft.value.trim();
  if (!trimmed) {
    uni.showToast({ title: "请填写名字", icon: "none" });
    return;
  }
  savingName.value = true;
  try {
    account.value = await api.auth.rename(trimmed);
    renameVisible.value = false;
    uni.showToast({ title: "已保存", icon: "success" });
  } catch (_) {
  } finally {
    savingName.value = false;
  }
};

const openThemeCenter = () => uni.navigateTo({ url: "/subpackages/manage/theme/index" });
const openAccountDetail = () => uni.navigateTo({ url: "/subpackages/manage/account/index" });
const openBillHistory = () => uni.navigateTo({ url: "/subpackages/manage/billList/index" });
const openLedgerTab = () => uni.switchTab({ url: "/pages/ledger/index" });
const openHomeTab = () => uni.switchTab({ url: "/pages/home/home" });

const openCurrentWallets = async () => {
  const b = currentBook.value;
  if (!b?.id) {
    uni.switchTab({ url: "/pages/ledger/index" });
    return;
  }
  try {
    const res = await api.ledger.wallets({ bookId: b.id, includeArchived: false });
    const first = res?.wallets?.[0];
    if (first?.id) {
      uni.navigateTo({ url: `/subpackages/manage/wallet/detail?id=${first.id}&bookId=${b.id}` });
    } else {
      uni.navigateTo({ url: `/subpackages/manage/wallet/detail?mode=create&bookId=${b.id}` });
    }
  } catch (_) {
    uni.navigateTo({ url: `/subpackages/manage/wallet/detail?mode=create&bookId=${b.id}` });
  }
};

const switchAndOpenLedger = (b) => {
  if (!b?.id) return;
  setActiveLedgerBookId(b.id);
  uni.switchTab({ url: "/pages/ledger/index" });
};

const openBookManage = (bookId) => {
  uni.navigateTo({ url: `/subpackages/manage/ledgerMembers/index?bookId=${bookId}` });
};

onMounted(() => {
  const applyLayout = (info) => {
    let capsule;
    const hasSystemMenu = typeof wx !== "undefined";
    try {
      if (typeof uni.getMenuButtonBoundingClientRect === "function") capsule = uni.getMenuButtonBoundingClientRect();
      else if (hasSystemMenu && typeof wx.getMenuButtonBoundingClientRect === "function") capsule = wx.getMenuButtonBoundingClientRect();
    } catch (_) {}
    const layout = navigationLayout(info, capsule, hasSystemMenu);
    statusBarHeight.value = layout.statusBarHeight;
    navHeight.value = layout.navHeight;
    rightInset.value = layout.rightInset;
  };
  try {
    if (typeof uni.getWindowInfo === "function") applyLayout(uni.getWindowInfo());
    else uni.getSystemInfo({ success: applyLayout });
  } catch (_) {}
});

onShow(() => {
  summaryHidden.value = isSummaryPrivacyHidden();
  walletHidden.value = isWalletPrivacyHidden();
  syncChrome(true);
  centerActiveQuickTheme();
  refreshData();
});

onShareAppMessage(() => ({
  title: "小脑瓜共享记账分账 · 语音记账与多人分账",
  path: "/pages/ledger/index",
}));

onShareTimeline(() => ({
  title: "小脑瓜共享记账分账 · 语音记账与多人分账",
  query: "",
}));
</script>

<style lang="scss" scoped>
@import "@/pages/ledger/components/sheet-base.scss";

.container {
  min-height: 100vh;
  padding: 0 24rpx calc(48rpx + env(safe-area-inset-bottom));
  box-sizing: border-box;
}
.status-bar {
  width: 100%;
}
.top-bar {
  display: flex;
  align-items: center;
  margin-bottom: 14rpx;
}
.page-title {
  font-size: 38rpx;
  font-weight: 800;
  color: var(--theme-nav-text, #2f4860);
}

.mine-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.9));
  box-shadow: var(--theme-card-shadow, 0 10rpx 28rpx rgba(90, 124, 154, 0.09));
  border-radius: 28rpx;
  padding: 26rpx 24rpx;
  margin-bottom: 20rpx;
}

.profile-top {
  display: flex;
  align-items: center;
  gap: 20rpx;
}
.avatar-trigger {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 96rpx;
  height: 96rpx;
  line-height: 0;
  font-size: 0;
  flex-shrink: 0;
  border-radius: 30rpx;
  box-shadow: 0 8rpx 20rpx rgba(15, 23, 42, 0.14);
}
.avatar-cam-badge {
  position: absolute;
  right: -6rpx;
  bottom: -6rpx;
  width: 34rpx;
  height: 34rpx;
  border-radius: 50%;
  background: rgba(15, 23, 42, 0.72);
  border: 2rpx solid rgba(255, 255, 255, 0.85);
  display: flex;
  align-items: center;
  justify-content: center;
}
.avatar-sheet-body {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 26rpx;
  padding: 20rpx 28rpx 34rpx;
}
.avatar-actions {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.avatar-action-btn {
  width: 100%;
  flex: none !important;
  margin: 0;
}
.avatar-clear-btn {
  width: 100%;
  height: 76rpx;
  line-height: 76rpx;
  border-radius: 22rpx;
  background: transparent;
  color: #ef4444;
  font-size: 25rpx;
  font-weight: 700;
  margin: 0;
  &::after { border: none; }
}
.profile-copy {
  flex: 1;
  min-width: 0;
}
.profile-name-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  flex-wrap: wrap;
}
.profile-name {
  font-size: 34rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.rename-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-accent-solid, #ff6b9d);
  font-size: 21rpx;
  font-weight: 700;
}
.profile-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 23rpx;
  color: var(--theme-text-muted, #7a93aa);
}

.profile-stats {
  display: flex;
  align-items: center;
  margin-top: 22rpx;
  padding-top: 20rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.pstat-item {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4rpx;
}
.pstat-num {
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.pstat-label {
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.pstat-sep {
  width: 1rpx;
  height: 36rpx;
  background: var(--theme-divider, rgba(90, 124, 154, 0.14));
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-bottom: 18rpx;
}
.card-head-left {
  display: flex;
  align-items: center;
  gap: 14rpx;
  min-width: 0;
}
.head-ic {
  width: 60rpx;
  height: 60rpx;
  border-radius: 18rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.card-title {
  display: block;
  font-size: 29rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.card-sub {
  display: block;
  margin-top: 2rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.card-more {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #ff6b9d);
  flex-shrink: 0;
}

.quick-theme-scroll {
  width: 100%;
  white-space: nowrap;
}
.quick-theme-row {
  display: inline-flex;
  gap: 14rpx;
  padding: 4rpx 2rpx;
}
.qt-chip {
  display: inline-flex;
  flex-direction: column;
  align-items: center;
  gap: 8rpx;
  padding: 10rpx 12rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
  width: 128rpx;
  flex-shrink: 0;
}
.qt-chip.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
  background: var(--theme-badge-bg, #fff0f6);
}
.qt-swatch {
  width: 84rpx;
  height: 56rpx;
  border-radius: 14rpx;
  position: relative;
  border: 1rpx solid rgba(255, 255, 255, 0.5);
  box-shadow: 0 4rpx 10rpx rgba(15, 23, 42, 0.14);
}
.qt-dot {
  position: absolute;
  right: 8rpx;
  bottom: 8rpx;
  width: 16rpx;
  height: 16rpx;
  border-radius: 50%;
  border: 2rpx solid #ffffff;
}
.qt-name {
  font-size: 21rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  max-width: 112rpx;
}

.setting-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 18rpx 0;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.12));
}
.setting-texts {
  flex: 1;
  min-width: 0;
}
.setting-name {
  display: block;
  font-size: 27rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.setting-desc {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.45;
}

.menu-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
  padding: 20rpx 0;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.12));
}
.menu-left {
  display: flex;
  align-items: center;
  gap: 16rpx;
  min-width: 0;
}
.menu-title {
  display: block;
  font-size: 27rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.menu-sub {
  display: block;
  margin-top: 3rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.menu-arrow {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
  flex-shrink: 0;
}

.books-sub-list {
  margin-top: 10rpx;
  padding-top: 18rpx;
  border-top: 1rpx dashed var(--theme-divider, rgba(90, 124, 154, 0.18));
}
.books-sub-title {
  display: block;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
  margin-bottom: 12rpx;
}
.book-mini-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding: 16rpx 16rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
  margin-bottom: 10rpx;
}
.book-mini-row.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.bm-left {
  display: flex;
  align-items: center;
  gap: 14rpx;
  min-width: 0;
  flex: 1;
}
.bm-badge {
  width: 54rpx;
  height: 54rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.bm-copy {
  flex: 1;
  min-width: 0;
}
.bm-title-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.bm-name {
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.bm-cur {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 18rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.bm-meta {
  display: block;
  margin-top: 3rpx;
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.bm-manage {
  padding: 8rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 21rpx;
  font-weight: 700;
  flex-shrink: 0;
}
</style>
