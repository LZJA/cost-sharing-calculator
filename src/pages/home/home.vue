<template>
  <view class="container" :class="themeClass" :style="themeStyle">
    <!-- 状态栏占位 -->
    <view class="status-bar" :style="{ height: statusBarHeight + 'px' }"></view>

    <!-- 胶囊对齐标题栏 -->
    <view class="nav-header" :style="{ minHeight: navHeight + 'px', paddingRight: rightInset + 'px' }">
      <view class="header-title-group">
        <text class="header-title">分账计算</text>
        <text v-if="loaded && activeCalculators.length" class="header-count-pill">{{ activeCalculators.length }} 个计算器</text>
      </view>
    </view>

    <!-- 极简副标题（外观主题与统计报表已归口至首页/统计/我的） -->
    <view class="account-bar">
      <text class="account-subtitle">按比例、天数或自定义规则精准分摊</text>
    </view>

    <!-- 顶部双列新建区 -->
    <view class="quick-create-grid">
      <view class="quick-tile ai-tile" @click="createCalculatorWithAi">
        <view class="tile-icon ai-tile-icon">
          <AppIcon name="sparkles" color="#ffffff" :size="34" />
        </view>
        <view class="tile-copy">
          <view class="tile-title-row">
            <text class="tile-title">口述快捷新建</text>
            <text class="tile-badge">推荐</text>
          </view>
          <text class="tile-desc">说一句话快速填规则</text>
        </view>
      </view>

      <view class="quick-tile manual-tile" @click="createCalculator">
        <view class="tile-icon manual-tile-icon">
          <AppIcon name="plus" color="#4e8587" :size="34" :stroke-width="2.4" />
        </view>
        <view class="tile-copy">
          <text class="tile-title">手动新建</text>
          <text class="tile-desc">自定义人员与分法</text>
        </view>
      </view>
    </view>

    <view class="section-heading">
      <text class="section-title">我的计算器 <text v-if="isRealUser" class="section-sub">（含同伴共享）</text></text>
    </view>

    <view v-if="loadError" class="account-error" @tap="loadCardData">{{ loadError }} · 点击重试</view>
    <view v-else-if="loaded && !activeCalculators.length && !archivedCalculators.length" class="empty-calculators">
      <view class="empty-icon-ring">
        <AppIcon name="calculator" color="#ff6b9d" :size="48" />
      </view>
      <text class="empty-title">还没有分账计算器</text>
      <text class="empty-desc">
        {{
          isRealUser
            ? "点击上方「口述快捷新建」或「手动新建」，也可以通过同伴的微信邀请直接加入共享计算器。"
            : "点击上方「口述快捷新建」或「手动新建」，快速创建你的分账计算器。"
        }}
      </text>
    </view>

    <!-- 现代化计算器卡片列表 -->
    <view class="cards-container">
      <view
        v-for="calculator in activeCalculators"
        :key="calculator.id"
        class="card"
        :class="{ 'has-bg': calculator.background && calculator.enableBackground, pinned: calculator.pinned }"
        @click="openCalculator(calculator)"
      >
        <image
          v-if="calculator.background && calculator.enableBackground"
          mode="aspectFill"
          :src="calculator.background"
          class="card-bg-image"
        />
        <view
          v-if="calculator.background && calculator.enableBackground"
          class="card-overlay"
        ></view>

        <view class="card-top">
          <view class="card-icon-box" :class="{ 'is-emoji': hasCustomEmoji(calculator) }">
            <text v-if="hasCustomEmoji(calculator)" class="card-emoji-char">{{ calculator.avatar }}</text>
            <AppIcon v-else name="calculator" color="#ff6b9d" :size="40" />
          </view>

          <view class="card-info">
            <view class="card-title-row">
              <text class="card-title">{{ calculator.name }}</text>
              <text v-if="calculator.pinned" class="role-pill pin-pill">置顶</text>
              <text
                class="role-pill"
                :class="calculator.currentRole === 'OWNER' ? 'owner' : 'shared'"
              >{{ calculator.currentRole === 'OWNER' ? '我创建的' : '同伴共享' }}</text>
            </view>
            <text class="card-desc">{{ calculator.description || "点击进入填写当月金额并试算分摊" }}</text>
          </view>
        </view>

        <view v-if="cardMetaPills(calculator).length" class="card-meta-row">
          <text
            v-for="(pill, idx) in cardMetaPills(calculator)"
            :key="idx"
            class="card-meta-pill"
          >{{ pill }}</text>
        </view>

        <view class="card-footer">
          <view class="card-enter-hint">
            <text class="card-enter-text">开始分账</text>
            <text class="iconfont icon-a-icon-right card-enter-arrow"></text>
          </view>
          <view class="card-actions">
            <view v-if="calculator.currentRole === 'OWNER'" class="card-action-pill" @tap.stop="editCalculator(calculator)">
              <AppIcon
                name="edit"
                :color="calculator.background && calculator.enableBackground ? '#ffffff' : '#5a7c9a'"
                :size="24"
              />
              <text class="card-action-label">编辑</text>
            </view>
            <view class="card-action-pill" @tap.stop="openCalculatorMenu(calculator)">
              <text class="card-action-label">更多 ⋯</text>
            </view>
          </view>
        </view>
      </view>
    </view>

    <!-- 已归档计算器折叠区（历史账单与报表随时可查，首页保持清爽） -->
    <view v-if="archivedCalculators.length" class="archived-section">
      <view class="archived-toggle-bar" @tap="archivedExpanded = !archivedExpanded">
        <text class="archived-toggle-title">已归档计算器（{{ archivedCalculators.length }}）</text>
        <text class="archived-toggle-arrow">{{ archivedExpanded ? "收起 ▲" : "展开 ▾" }}</text>
      </view>
      <view v-if="archivedExpanded" class="archived-list">
        <view
          v-for="calc in archivedCalculators"
          :key="calc.id"
          class="archived-card"
          @tap="openCalculator(calc)"
        >
          <view class="archived-card-left">
            <text class="archived-card-emoji">{{ hasCustomEmoji(calc) ? calc.avatar : "📦" }}</text>
            <view class="archived-card-copy">
              <text class="archived-card-name">{{ calc.name }}</text>
              <text class="archived-card-sub">已归档 · 点开仍可查看历史账单与报表</text>
            </view>
          </view>
          <view class="archived-card-actions">
            <text
              v-if="calc.currentRole === 'OWNER'"
              class="archived-restore-btn"
              @tap.stop="toggleArchiveCalculator(calc, false)"
            >恢复</text>
            <text
              class="archived-copy-btn"
              @tap.stop="duplicateCalculator(calc)"
            >复制</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 底部轻提示 -->
    <view v-if="activeCalculators.length" class="footer-tip">
      <view class="tip-row">
        <AppIcon name="lightbulb" color="#7c95aa" :size="26" />
        <text class="tip-text">点开卡片填金额试算，确认后再保存成账单</text>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, onMounted, getCurrentInstance } from "vue";
import { onShow } from "@dcloudio/uni-app";
import api from "@/api/costSharingApi.js";
import { trackEvent } from "@/utils/analytics.js";
import { buildInviteSharePath } from "@/utils/referral.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import {
  uploadImageWithCompress,
  deleteFromCloud,
  resolveCloudImageUrl,
  resolveCloudImageUrlsBatch,
} from "@/utils/uploadImage.js";
import { useAppTheme } from "@/utils/theme.js";
import { useRealWeChatUser } from "@/utils/clientEnv.js";

const { theme, themeClass, themeStyle, syncChrome } = useAppTheme();
const { isRealUser, refreshClientEnv } = useRealWeChatUser();

// 状态栏与胶囊对齐高度
const statusBarHeight = ref(20);
const navHeight = ref(44);
const rightInset = ref(16);

// 计算器列表，从后端读取
const calculators = ref([]);
const loadError = ref("");
const loaded = ref(false);
const archivedExpanded = ref(false);
const activeCalculators = computed(() => calculators.value.filter((c) => !c?.archived));
const archivedCalculators = computed(() => calculators.value.filter((c) => Boolean(c?.archived)));
const openAccount = () => uni.navigateTo({ url: "/subpackages/manage/account/index" });
const openThemeCenter = () => uni.navigateTo({ url: "/subpackages/manage/theme/index" });

const togglePinCalculator = async (calc) => {
  if (!calc?.id) return;
  try {
    const nextPinned = !calc.pinned;
    await api.calculator.pin(calc.id, nextPinned);
    uni.showToast({ title: nextPinned ? "已置顶" : "已取消置顶", icon: "success" });
    await loadCardData();
  } catch (_) {}
};

const toggleArchiveCalculator = async (calc, archived) => {
  if (!calc?.id) return;
  try {
    await api.calculator.archive(calc.id, archived);
    uni.showToast({ title: archived ? "已归档隐藏" : "已恢复到列表", icon: "success" });
    await loadCardData();
  } catch (_) {}
};

const duplicateCalculator = async (calc) => {
  if (!calc?.id) return;
  try {
    const created = await api.calculator.duplicate(calc.id);
    uni.showToast({ title: `已复制「${created?.name || "副本"}」`, icon: "success" });
    await loadCardData();
  } catch (_) {}
};

const openCalculatorMenu = (calc) => {
  if (!calc?.id) return;
  const isOwner = calc.currentRole === "OWNER";
  const actions = isOwner
    ? [
        { label: calc.pinned ? "取消置顶" : "置顶显示", run: () => togglePinCalculator(calc) },
        { label: "复制为新计算器", run: () => duplicateCalculator(calc) },
        { label: "更换卡片背景", run: () => editBackground(calc.id) },
        { label: "归档隐藏（保留历史账单）", run: () => toggleArchiveCalculator(calc, true) },
      ]
    : [
        { label: "复制为我的计算器", run: () => duplicateCalculator(calc) },
      ];
  uni.showActionSheet({
    itemList: actions.map((a) => a.label),
    success: (res) => {
      actions[res.tapIndex]?.run();
    },
  });
};

const hasCustomEmoji = (calculator) => {
  const avatar = String(calculator?.avatar || "").trim();
  return Boolean(avatar && avatar !== "📒");
};

const cardMetaPills = (calculator) => {
  const cfg = calculator?.config || {};
  const pills = [];
  const members = Array.isArray(cfg.members) ? cfg.members : [];
  const fees = Array.isArray(cfg.fees) ? cfg.fees : [];
  const rules = Array.isArray(cfg.rules) ? cfg.rules : [];
  if (members.length) {
    const names = members.map((m) => m?.name).filter(Boolean).slice(0, 3).join("、");
    pills.push(names ? `${members.length}人 · ${names}${members.length > 3 ? "等" : ""}` : `${members.length} 位成员`);
  }
  if (fees.length) {
    pills.push(`${fees.length} 项费用`);
  }
  if (cfg.useStayDays) {
    pills.push("支持按天数折算");
  } else if (rules.length > 1) {
    pills.push(`${rules.length} 套方案`);
  }
  return pills;
};

const openCalculator = (calculator) => {
  uni.navigateTo({
    url: `/subpackages/manage/calculator/index?id=${calculator.id}`,
    fail: (err) => {
      console.error("导航失败", err);
      uni.showToast({ title: "页面跳转失败", icon: "none" });
    },
  });
};

const createCalculator = () => {
  uni.navigateTo({ url: "/subpackages/manage/calculator/edit" });
};

const createCalculatorWithAi = () => {
  uni.navigateTo({ url: "/subpackages/manage/calculator/edit?ai=1" });
};

const editCalculator = (calculator) => {
  uni.navigateTo({ url: `/subpackages/manage/calculator/edit?id=${calculator.id}` });
};

// 导航到统计分析页面
const navigateToStatistics = () => {
  uni.navigateTo({
    url: "/subpackages/statistics/index",
    fail: (err) => {
      console.error("导航失败", err);
      uni.showToast({
        title: "页面跳转失败",
        icon: "none",
      });
    },
  });
};

// 图片裁剪
const cropImage = (imagePath, cardType) => {
  uni.navigateTo({
    url: `/subpackages/manage/imageCrop/index?imagePath=${encodeURIComponent(
      imagePath,
    )}&cardType=${cardType}`,
    fail: () => {
      uni.previewImage({
        urls: [imagePath],
        success: async () => {
          setCardBackground(imagePath, cardType);
        },
      });
    },
  });
};

// 设置卡片背景
const setCardBackground = async (tempFilePath, calculatorId) => {
  try {
    const card = calculators.value.find((item) => String(item.id) === String(calculatorId));
    if (!card) throw new Error("计算器不存在，请刷新后重试");
    uni.showLoading({ title: "上传中..." });

    const { fileID } = await uploadImageWithCompress(tempFilePath, {
      folder: "card-backgrounds",
      slot: "calc-cover",
      quality: 78,
      needCompress: true,
    });
    const oldBackground = card.storedBackground || card.background;
    await api.calculator.update(card.id, {
      name: card.name,
      description: card.description,
      avatar: card.avatar,
      background: fileID,
      enableBackground: true,
      config: card.config,
    });
    card.storedBackground = fileID;
    try { card.background = await resolveCloudImageUrl(fileID, { slot: "calc-cover" }); }
    catch (error) { card.background = fileID; console.error("加载背景失败", error); }
    card.enableBackground = true;
    // 新背景保存成功后再清理旧文件，避免保存失败时丢失原背景。
    if (oldBackground && oldBackground !== fileID) {
      deleteFromCloud(oldBackground).catch((error) => console.error("清理旧背景失败", error));
    }
    uni.showToast({ title: "设置成功", icon: "success" });
  } catch (error) {
    console.error("设置背景失败", error);
    uni.showToast({
      title: "设置背景失败，请重试",
      icon: "none",
    });
  } finally {
    uni.hideLoading();
  }
};

// 编辑卡片背景
const editBackground = (type) => {
  uni.chooseImage({
    count: 1,
    sourceType: ["album"],
    sizeType: ["compressed"],
    success: async (res) => {
      const tempFilePath = res.tempFilePaths[0];

      try {
        uni.showModal({
          title: "图片处理",
          content: "是否要裁剪图片？",
          success: async (modalRes) => {
            if (modalRes.confirm) {
              cropImage(tempFilePath, type);
            } else {
              setCardBackground(tempFilePath, type);
            }
          },
        });
      } catch (error) {
        uni.hideLoading();
        console.error("设置失败", error);
        uni.showToast({ title: "设置失败", icon: "none" });
      }
    },
    fail: (err) => {
      console.error("选择图片失败", err);
      uni.showToast({ title: "选择图片失败", icon: "none" });
    },
  });
};

const cardLoading = ref(false);
const loadCardData = async () => {
  if (cardLoading.value) return;
  cardLoading.value = true;
  try {
    const items = (await api.calculator.getAll()) || [];
    const cloudBgIds = items
      .filter((item) => item.background?.startsWith("cloud://"))
      .map((item) => item.background);
    const resolvedMap = cloudBgIds.length
      ? await resolveCloudImageUrlsBatch(cloudBgIds, { slot: "calc-cover" })
      : {};
    for (const item of items) {
      if (item.background?.startsWith("cloud://")) {
        item.storedBackground = item.background;
        item.background = resolvedMap[item.background] || item.background;
      } else if (item.background) {
        item.background = await resolveCloudImageUrl(item.background, { slot: "calc-cover" });
      }
    }
    calculators.value = items;
    loadError.value = "";
    loaded.value = true;
  } catch (e) {
    calculators.value = [];
    loadError.value = e.message || "加载失败";
    console.error("加载计算器失败", e);
  } finally { cardLoading.value = false; }
};

// 页面加载时初始化
onMounted(() => {
  uni.getSystemInfo({
    success: (res) => {
      statusBarHeight.value = res.statusBarHeight || 20;
      try {
        if (typeof uni.getMenuButtonBoundingClientRect === "function") {
          const menu = uni.getMenuButtonBoundingClientRect();
          if (menu && menu.height) {
            navHeight.value = Math.max(44, (menu.top - statusBarHeight.value) * 2 + menu.height);
            rightInset.value = Math.max(16, (res.windowWidth || 375) - menu.left + 12);
          }
        }
      } catch (_) {}
    },
    fail: () => {
      statusBarHeight.value = 20;
    },
  });

  loadCardData();
});

// 从配置页返回时刷新列表
onShow(() => {
  refreshClientEnv();
  syncChrome(true);
  trackEvent("page_view", { page: "home" });
  loadCardData();
});

// 页面分享配置
const onShareAppMessage = () => {
  return {
    title: "小脑瓜共享记账分账 · 轻松分摊共同开支",
    desc: "自定义费用、人员和分摊规则，轻松记录每一笔共同开支！",
    path: buildInviteSharePath("/pages/home/home", { scene: "share" }),
    imageUrl: "",
    success: function (res) {
      console.log("分享成功", res);
    },
    fail: function (res) {
      console.log("分享失败", res);
    },
  };
};

// 分享到朋友圈
const onShareTimeline = () => {
  return {
    title: "小脑瓜共享记账分账 · 语音记账与AA分账",
    query: "",
    imageUrl: "",
    success: function (res) {
      console.log("分享朋友圈成功", res);
    },
    fail: function (res) {
      console.log("分享朋友圈失败", res);
    },
  };
};

const instance = getCurrentInstance();
if (instance) {
  instance.ctx.onShareAppMessage = onShareAppMessage;
  instance.ctx.onShareTimeline = onShareTimeline;
}

defineExpose({
  setCardBackground,
  onShareAppMessage,
  onShareTimeline,
});
</script>

<style lang="scss" scoped>
.status-bar {
  width: 100%;
  background: transparent;
}

.container {
  min-height: 100vh;
  padding: 0 24rpx 44rpx;
  box-sizing: border-box;
  background: var(--theme-bg);
}

.nav-header {
  display: flex;
  align-items: center;
  padding: 0 4rpx 6rpx;
  box-sizing: border-box;
}
.header-title-group {
  display: flex;
  align-items: center;
  gap: 14rpx;
}
.header-title {
  font-size: 38rpx;
  font-weight: 800;
  color: var(--theme-nav-text, #2f4b66);
  letter-spacing: 0.5rpx;
}
.header-count-pill {
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.72));
  border: 1rpx solid var(--theme-card-border, transparent);
  color: var(--theme-text-sub, #4b6884);
  font-size: 21rpx;
  font-weight: 600;
  line-height: 1.2;
}

.account-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 14rpx;
  padding: 0 4rpx 18rpx;
}
.account-subtitle {
  flex: 1;
  min-width: 0;
  font-size: 23rpx;
  color: var(--theme-text-sub, #5c7a91);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.bar-links {
  display: flex;
  align-items: center;
  gap: 12rpx;
  flex-shrink: 0;
}
.bar-pill {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  height: 54rpx;
  padding: 0 18rpx;
  border-radius: 999rpx;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.88));
  border: 1rpx solid var(--theme-card-border, rgba(255, 107, 157, 0.25));
  box-shadow: var(--theme-card-shadow, 0 4rpx 12rpx rgba(90, 124, 154, 0.06));
}
.bar-pill-text {
  font-size: 23rpx;
  color: var(--theme-accent-solid, #d64580);
  font-weight: 700;
  line-height: 1;
}
.account-link {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 2rpx;
  flex-shrink: 0;
  height: 54rpx;
  color: var(--theme-text-main, #366a70);
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.84));
  border: 1rpx solid var(--theme-card-border, rgba(54, 106, 112, 0.22));
  border-radius: 999rpx;
  padding: 0 12rpx 0 20rpx;
  box-shadow: var(--theme-card-shadow, 0 4rpx 12rpx rgba(90, 124, 154, 0.06));
}
.account-link-text {
  font-size: 23rpx;
  font-weight: 600;
  line-height: 1;
}
.account-arrow {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28rpx;
  height: 28rpx;
  font-size: 26rpx;
  line-height: 1;
}

.quick-create-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16rpx;
  margin-bottom: 28rpx;
}
.quick-tile {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 24rpx 20rpx;
  border-radius: 26rpx;
  box-shadow: var(--theme-card-shadow, 0 10rpx 24rpx rgba(90, 124, 154, 0.08));
  transition: transform 0.14s ease, box-shadow 0.14s ease;
}
.quick-tile:active {
  transform: scale(0.98);
}
.ai-tile {
  background: var(--theme-card-bg, linear-gradient(135deg, rgba(255, 246, 250, 0.96) 0%, rgba(244, 251, 255, 0.96) 100%));
  border: 1.5rpx solid var(--theme-accent-solid, rgba(255, 138, 174, 0.42));
}
.manual-tile {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border: 1.5rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.95));
}
.tile-icon {
  width: 72rpx;
  height: 72rpx;
  border-radius: 22rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.ai-tile-icon {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #8fc5e8 100%));
  box-shadow: var(--theme-card-shadow, 0 6rpx 16rpx rgba(255, 126, 179, 0.28));
}
.manual-tile-icon {
  background: var(--theme-badge-bg, #eaf5f5);
}
.tile-copy {
  flex: 1;
  min-width: 0;
}
.tile-title-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.tile-title {
  display: block;
  font-size: 27rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4b66);
  line-height: 1.3;
  white-space: nowrap;
}
.tile-badge {
  padding: 3rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff6b9d 0%, #ff9ab8 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 18rpx;
  font-weight: 700;
  line-height: 1.25;
  flex-shrink: 0;
}
.tile-desc {
  display: block;
  margin-top: 6rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #748ea4);
  line-height: 1.35;
}

.section-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 0 6rpx 16rpx;
}
.section-title {
  font-size: 28rpx;
  font-weight: 800;
  color: var(--theme-text-main, #3a5670);
}
.section-sub {
  font-size: 22rpx;
  font-weight: 500;
  color: var(--theme-text-muted, #6e8aa1);
}

.account-error {
  margin: 0 0 24rpx;
  padding: 26rpx 28rpx;
  border-radius: 24rpx;
  background: rgba(239, 68, 68, 0.14);
  border: 1rpx solid rgba(239, 68, 68, 0.3);
  color: #ef4444;
  font-size: 25rpx;
  font-weight: 600;
  text-align: center;
}
.empty-calculators {
  margin: 0 0 28rpx;
  padding: 52rpx 36rpx;
  border-radius: 28rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, transparent);
  box-shadow: var(--theme-card-shadow, 0 10rpx 28rpx rgba(90, 124, 154, 0.08));
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}
.empty-icon-ring {
  width: 96rpx;
  height: 96rpx;
  border-radius: 50%;
  background: var(--theme-badge-bg, #fff0f6);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 18rpx;
}
.empty-title {
  font-size: 30rpx;
  font-weight: 800;
  color: var(--theme-text-main, #334e68);
  margin-bottom: 10rpx;
}
.empty-desc {
  font-size: 24rpx;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.6;
}

.cards-container {
  display: flex;
  flex-direction: column;
  gap: 22rpx;
  margin-bottom: 28rpx;
}

.card {
  position: relative;
  overflow: hidden;
  border-radius: 28rpx;
  padding: 28rpx 28rpx 22rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.93));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.95));
  box-shadow: var(--theme-card-shadow, 0 10rpx 28rpx rgba(90, 124, 154, 0.09));
  transition: transform 0.15s ease, box-shadow 0.15s ease;
}
.card:active {
  transform: scale(0.985);
}
.card.has-bg {
  border: none;
  box-shadow: 0 14rpx 32rpx rgba(36, 59, 83, 0.16);
}

.card-bg-image {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  border-radius: 28rpx;
  z-index: 0;
}
.card-overlay {
  position: absolute;
  inset: 0;
  background: linear-gradient(
    180deg,
    rgba(15, 23, 42, 0.26) 0%,
    rgba(15, 23, 42, 0.42) 55%,
    rgba(15, 23, 42, 0.62) 100%
  );
  border-radius: 28rpx;
  z-index: 1;
}

.card-top {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 20rpx;
}
.card-icon-box {
  width: 88rpx;
  height: 88rpx;
  border-radius: 24rpx;
  background: var(--theme-badge-bg, linear-gradient(135deg, #fff0f6 0%, #f0f8ff 100%));
  border: 1rpx solid var(--theme-card-border, rgba(255, 107, 157, 0.16));
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.card-icon-box.is-emoji {
  background: var(--theme-badge-bg, linear-gradient(135deg, #fff5f8 0%, #f2f9ff 100%));
}
.card-emoji-char {
  font-size: 44rpx;
  line-height: 1;
}
.card.has-bg .card-icon-box {
  background: rgba(255, 255, 255, 0.22);
  border-color: rgba(255, 255, 255, 0.35);
  backdrop-filter: blur(8px);
}

.card-info {
  flex: 1;
  min-width: 0;
}
.card-title-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}
.card-title {
  flex: 1;
  min-width: 0;
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #243b53);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.card.has-bg .card-title {
  color: #ffffff;
  text-shadow: 0 2rpx 8rpx rgba(15, 23, 42, 0.35);
}

.role-pill {
  flex-shrink: 0;
  padding: 5rpx 14rpx;
  border-radius: 999rpx;
  font-size: 20rpx;
  font-weight: 700;
  line-height: 1.2;
}
.role-pill.owner {
  background: rgba(16, 185, 129, 0.14);
  color: var(--theme-inc-color, #2f7a78);
}
.role-pill.shared {
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
}
.card.has-bg .role-pill {
  background: rgba(255, 255, 255, 0.22);
  color: #ffffff;
  border: 1rpx solid rgba(255, 255, 255, 0.3);
}

.card-desc {
  display: block;
  margin-top: 8rpx;
  font-size: 24rpx;
  color: var(--theme-text-muted, #6b849c);
  line-height: 1.4;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.card.has-bg .card-desc {
  color: rgba(255, 255, 255, 0.88);
}

.card-meta-row {
  position: relative;
  z-index: 2;
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
  margin-top: 18rpx;
}
.card-meta-pill {
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  color: var(--theme-text-sub, #55708a);
  font-size: 21rpx;
  font-weight: 600;
  line-height: 1.25;
}
.card.has-bg .card-meta-pill {
  background: rgba(15, 23, 42, 0.32);
  color: rgba(255, 255, 255, 0.94);
  border: 1rpx solid rgba(255, 255, 255, 0.18);
}

.card-footer {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  margin-top: 20rpx;
  padding-top: 18rpx;
  border-top: 1rpx solid var(--theme-divider, #eef3f7);
}
.card.has-bg .card-footer {
  border-top-color: rgba(255, 255, 255, 0.24);
}
.card-enter-hint {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  color: var(--theme-accent-solid, #d64580);
}
.card-enter-text {
  font-size: 24rpx;
  font-weight: 700;
}
.card-enter-arrow {
  font-size: 24rpx;
  line-height: 1;
}
.card.has-bg .card-enter-hint {
  color: #ffffff;
}

.card-actions {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.card-action-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f4f8fb);
  border: 1rpx solid var(--theme-input-border, rgba(90, 124, 154, 0.14));
  transition: transform 0.14s ease;
}
.card-action-pill:active {
  transform: scale(0.95);
}
.card-action-label {
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #4b6884);
  line-height: 1;
}
.card.has-bg .card-action-pill {
  background: rgba(15, 23, 42, 0.34);
  border-color: rgba(255, 255, 255, 0.34);
}
.card.has-bg .card-action-label {
  color: #ffffff;
}

.footer-tip {
  text-align: center;
  padding: 12rpx 0 20rpx;
}
.tip-row {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
}
.tip-text {
  font-size: 23rpx;
  color: var(--theme-text-muted, #6b859c);
  font-weight: 500;
}

.role-pill.pin-pill {
  background: rgba(245, 158, 11, 0.16);
  color: #d97706;
}

.archived-section {
  margin: 24rpx 0 12rpx;
}
.archived-toggle-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18rpx 24rpx;
  border-radius: 22rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.72));
  border: 1rpx solid var(--theme-card-border, rgba(255, 255, 255, 0.9));
}
.archived-toggle-title {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.archived-toggle-arrow {
  font-size: 22rpx;
  color: var(--theme-text-muted, #7c95aa);
  font-weight: 600;
}
.archived-list {
  margin-top: 14rpx;
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}
.archived-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
  padding: 20rpx 22rpx;
  border-radius: 22rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.78));
  border: 1rpx solid var(--theme-card-border, rgba(226, 232, 240, 0.9));
}
.archived-card-left {
  display: flex;
  align-items: center;
  gap: 14rpx;
  min-width: 0;
  flex: 1;
}
.archived-card-emoji {
  font-size: 38rpx;
  flex-shrink: 0;
}
.archived-card-copy {
  min-width: 0;
}
.archived-card-name {
  display: block;
  font-size: 27rpx;
  font-weight: 700;
  color: var(--theme-text-main, #475569);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.archived-card-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #94a3b8);
}
.archived-card-actions {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
}
.archived-restore-btn,
.archived-copy-btn {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 700;
}
.archived-restore-btn {
  background: var(--theme-badge-bg, #eaf6f5);
  color: var(--theme-badge-text, #2f7a78);
}
.archived-copy-btn {
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-sub, #475569);
}
</style>
