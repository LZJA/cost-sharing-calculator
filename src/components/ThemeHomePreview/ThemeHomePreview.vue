<template>
  <view class="thp-wrap">
    <view class="thp-phone" :style="phoneFrameStyle">
      <!-- 顶部迷你状态栏 + 灵动岛 + 胶囊标签 -->
      <view class="thp-statusbar">
        <text class="thp-time" :style="{ color: previewTheme.textMain }">9:41</text>
        <view class="thp-island"></view>
        <view class="thp-top-pills">
          <text v-if="hasAnimatedAsset" class="thp-gif-tag">✨ 动图</text>
          <text v-if="categoryLabel" class="thp-cat-tag">{{ categoryLabel }}</text>
        </view>
      </view>

      <!-- 迷你首页顶栏（月份胶囊 + 预览提示） -->
      <view class="thp-nav">
        <view class="thp-month-pill" :style="navPillStyle">
          <text>2026年12月 ▾</text>
        </view>
        <view v-if="lockBadge" class="thp-lock-pill">
          <text>{{ lockBadge }}</text>
        </view>
      </view>

      <!-- 可滚动的 12 列真实首页装扮网格 -->
      <scroll-view
        class="thp-scroll"
        scroll-y
        :show-scrollbar="false"
        :style="{ height: height + 'rpx' }"
      >
        <view class="thp-grid">
          <view
            v-for="(card, idx) in previewCards"
            :key="card.uid || idx"
            class="thp-card"
            :class="[card.span, { 'is-dark-card': card.isDarkCard }]"
            :style="card.boxStyle"
          >
            <!-- 整卡背景图（保留 GIF 动图特效） -->
            <image
              v-if="card.bgSrc && card.bgFit !== 'sticker'"
              class="thp-bg-cover"
              :src="card.bgSrc"
              mode="aspectFill"
              :webp="!card.isGif"
              :style="card.imgStyle"
            />
            <view
              v-if="card.bgSrc && card.bgFit !== 'sticker' && card.maskRgba"
              class="thp-bg-mask"
              :style="{ background: card.maskRgba }"
            ></view>

            <!-- 贴纸模式背景 -->
            <image
              v-if="card.bgSrc && card.bgFit === 'sticker'"
              class="thp-bg-sticker"
              :src="card.bgSrc"
              mode="aspectFit"
              :webp="!card.isGif"
              :style="card.imgStyle"
            />

            <!-- 卡片内容（高度还原首页各类卡片排布与配色） -->
            <view class="thp-inner" :class="[card.alignClass, card.vAlignClass]">
              <!-- 收支核心卡 -->
              <template v-if="card.type === 'summary'">
                <view class="thp-sum-top">
                  <text class="thp-label">本月支出</text>
                  <text class="thp-mini-chip" :style="card.chipStyle">全部账本</text>
                </view>
                <text class="thp-sum-val">¥2,680.50</text>
                <view class="thp-sum-sub">
                  <text>收入 ¥8,500</text>
                  <text>·</text>
                  <text>结余 ¥5,819</text>
                </view>
              </template>

              <!-- 预算卡 -->
              <template v-else-if="card.type === 'budget'">
                <view class="thp-row-between">
                  <text class="thp-label">本月预算</text>
                  <text class="thp-mini-chip" :style="card.chipStyle">剩余 46%</text>
                </view>
                <view class="thp-bud-mid">
                  <view class="thp-bud-ring" :style="{ borderColor: previewTheme.accentSolid }">
                    <text class="thp-bud-pct">54%</text>
                  </view>
                  <view class="thp-bud-nums">
                    <text class="thp-bud-main">¥2,319.50</text>
                    <text class="thp-muted">剩余可用 · 预算 ¥5,000</text>
                  </view>
                </view>
                <view class="thp-bar-track">
                  <view class="thp-bar-fill" :style="{ width: '54%', background: previewTheme.accentSolid }"></view>
                </view>
              </template>

              <!-- 近期账单卡 -->
              <template v-else-if="card.type === 'recent'">
                <view class="thp-row-between">
                  <text class="thp-label">近期账单</text>
                  <text class="thp-muted">最近 3 笔</text>
                </view>
                <view class="thp-rec-list">
                  <view class="thp-rec-row">
                    <text class="thp-rec-name">☕ 拿铁咖啡</text>
                    <text class="thp-rec-amt">-¥28.00</text>
                  </view>
                  <view class="thp-rec-row">
                    <text class="thp-rec-name">🍜 晚餐面馆</text>
                    <text class="thp-rec-amt">-¥56.00</text>
                  </view>
                  <view class="thp-rec-row">
                    <text class="thp-rec-name">🛒 超市采购</text>
                    <text class="thp-rec-amt">-¥89.50</text>
                  </view>
                </view>
              </template>

              <!-- 画报 / 贴纸卡 -->
              <template v-else-if="card.type === 'poster'">
                <text v-if="card.slogan" class="thp-poster-slogan" :class="{ 'has-bg': card.textBgMode && card.textBgMode !== 'none' }">
                  {{ card.slogan }}
                </text>
              </template>

              <!-- 攒钱荷包卡 -->
              <template v-else-if="card.type === 'wallet'">
                <text class="thp-label">攒钱荷包</text>
                <text class="thp-mid-val">¥3,200</text>
                <view class="thp-bar-track compact">
                  <view class="thp-bar-fill" :style="{ width: '64%', background: previewTheme.accentSolid }"></view>
                </view>
              </template>

              <!-- 倒计时 / 纪念日卡 -->
              <template v-else-if="card.type === 'countdown'">
                <text class="thp-label">{{ card.countdownTitle }}</text>
                <text class="thp-mid-val">128 天</text>
              </template>

              <!-- 分账计算器卡 -->
              <template v-else-if="card.type === 'calculator'">
                <text class="thp-label">分账方案</text>
                <text class="thp-mid-val">已结清</text>
              </template>

              <!-- 分类 / 周期小卡 -->
              <template v-else>
                <text class="thp-label">{{ card.cardTitle }}</text>
                <text class="thp-mid-val">{{ card.sampleAmount }}</text>
                <text class="thp-micro-sub">{{ card.cardSub }}</text>
              </template>
            </view>
          </view>
        </view>
      </scroll-view>

      <!-- 悬浮灵动记账钮预览 -->
      <view v-if="fabSrc" class="thp-fab-float">
        <image
          class="thp-fab-img"
          :class="{ 'is-cover': fabFit === 'cover' }"
          :src="fabSrc"
          :mode="fabFit === 'cover' ? 'aspectFill' : 'aspectFit'"
          :webp="!fabIsGif"
        />
      </view>
      <view v-else class="thp-fab-circle" :style="{ background: previewTheme.accent, color: previewTheme.accentText }">
        <text>+</text>
      </view>

      <!-- 底部滑动提示 + 迷你 TabBar -->
      <view class="thp-scroll-hint">
        <text>上下滑动预览整套首页 ↕</text>
      </view>
      <view class="thp-tabbar" :style="tabbarStyle">
        <view class="thp-tab active" :style="{ color: previewTheme.accentSolid }">
          <view class="thp-tab-dot" :style="{ background: previewTheme.accentSolid }"></view>
          <text>首页</text>
        </view>
        <view class="thp-tab">
          <view class="thp-tab-dot"></view>
          <text>账本</text>
        </view>
        <view class="thp-tab">
          <view class="thp-tab-dot"></view>
          <text>统计</text>
        </view>
        <view class="thp-tab">
          <view class="thp-tab-dot"></view>
          <text>我的</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed } from "vue";
import { buildOptimizedImageUrl, isGifImageUrl } from "@/utils/imageOptimize.js";
import { buildOfficialThemeBundle } from "@/utils/officialThemes.js";
import { buildCustomThemeDefinition } from "@/utils/theme.js";

const props = defineProps({
  packKey: { type: String, default: "" },
  categoryLabel: { type: String, default: "" },
  lockBadge: { type: String, default: "" },
  height: { type: Number, default: 460 },
});

const SAMPLE_AMOUNTS = ["¥628", "¥412", "¥540", "¥286", "¥195", "¥320"];

const bundle = computed(() => (props.packKey ? buildOfficialThemeBundle(props.packKey) : null));

const previewTheme = computed(() => {
  if (!bundle.value?.customTheme) {
    return buildCustomThemeDefinition({ bgColor: "#FFEAF2", accentColor: "#FF4D8D", bgMode: "soft-gradient" });
  }
  return buildCustomThemeDefinition(bundle.value.customTheme);
});

const hexToRgba = (hex, alpha) => {
  if (!hex || !/^#[0-9a-fA-F]{6}$/.test(hex)) return "";
  const r = parseInt(hex.slice(1, 3), 16);
  const g = parseInt(hex.slice(3, 5), 16);
  const b = parseInt(hex.slice(5, 7), 16);
  return `rgba(${r}, ${g}, ${b}, ${alpha})`;
};

const isDarkHex = (hex) => {
  if (!hex || !/^#[0-9a-fA-F]{6}$/.test(hex)) return false;
  const r = parseInt(hex.slice(1, 3), 16);
  const g = parseInt(hex.slice(3, 5), 16);
  const b = parseInt(hex.slice(5, 7), 16);
  return (r * 299 + g * 587 + b * 114) / 1000 < 145;
};

const phoneFrameStyle = computed(() => ({
  background: previewTheme.value.bg,
  color: previewTheme.value.textMain,
  borderColor: previewTheme.value.isDark
    ? "rgba(255, 255, 255, 0.16)"
    : "rgba(15, 23, 42, 0.09)",
}));

const navPillStyle = computed(() => ({
  background: previewTheme.value.isDark ? "rgba(255, 255, 255, 0.14)" : "rgba(255, 255, 255, 0.82)",
  color: previewTheme.value.textMain,
}));

const tabbarStyle = computed(() => ({
  background: previewTheme.value.isDark ? "rgba(15, 23, 42, 0.82)" : "rgba(255, 255, 255, 0.88)",
  color: previewTheme.value.textMuted,
  borderTopColor: previewTheme.value.isDark ? "rgba(255, 255, 255, 0.1)" : "rgba(15, 23, 42, 0.06)",
}));

const fabSrc = computed(() => {
  const raw = bundle.value?.homeLayout?.fabImage || "";
  if (!raw) return "";
  return isGifImageUrl(raw)
    ? raw
    : buildOptimizedImageUrl(raw, { width: 160, height: 160, mode: "lfit", quality: 84 });
});
const fabIsGif = computed(() => isGifImageUrl(bundle.value?.homeLayout?.fabImage || ""));
const fabFit = computed(() => bundle.value?.homeLayout?.fabImageFit || "sticker");

const periodLabel = (p) => {
  if (p === "day") return "今日支出";
  if (p === "week") return "本周支出";
  if (p === "year") return "今年支出";
  return "本月支出";
};

const previewCards = computed(() => {
  const cards = bundle.value?.homeLayout?.cards || [];
  const t = previewTheme.value;
  return cards.map((card, idx) => {
    const rawBg = card.bgImage || "";
    const gif = isGifImageUrl(rawBg);
    const isWide = card.span === "span-12" || card.span === "span-12x2";
    const isTall = card.span === "span-6x2" || card.span === "span-12x2";
    const bgSrc = !rawBg
      ? ""
      : gif
        ? rawBg
        : buildOptimizedImageUrl(rawBg, {
            width: isWide ? 560 : 300,
            height: isTall ? 360 : 220,
            mode: card.bgFit === "sticker" ? "lfit" : "fill",
            quality: 80,
          });
    const bgColor = card.bgColor || t.cardSolid || "#FFFFFF";
    const textColor = card.textColor || t.textMain || "#1E293B";
    const maskVal = Math.max(0, Math.min(75, Number(card.bgMask || 0)));
    const maskRgba = maskVal > 0
      ? (hexToRgba(bgColor, maskVal / 100) || (t.isDark ? `rgba(15,23,42,${maskVal / 100})` : `rgba(255,255,255,${maskVal / 100})`))
      : "";
    const opacityVal = Math.max(20, Math.min(100, Number(card.bgImageOpacity ?? 100))) / 100;
    const isDarkCard = isDarkHex(bgColor) || t.isDark;
    const alignClass = card.textAlign === "center"
      ? "align-center"
      : card.textAlign === "right"
        ? "align-right"
        : "align-left";
    const vAlignClass = card.textVAlign === "top"
      ? "valign-top"
      : card.textVAlign === "bottom"
        ? "valign-bottom"
        : "valign-center";

    let cardTitle = "饮食";
    let cardSub = "本月";
    if (card.type === "category") {
      cardTitle = card.cfg?.categoryName || "饮食";
      cardSub = card.cfg?.period === "year" ? "本年" : card.cfg?.period === "all" ? "累计" : "本月";
    } else if (card.type === "period") {
      cardTitle = periodLabel(card.cfg?.period);
      cardSub = "共 12 笔";
    }

    const slogan = card.cfg?.slogan
      || (Array.isArray(card.cfg?.slides) && card.cfg.slides[0]?.slogan)
      || "";

    return {
      uid: card.uid,
      type: card.type,
      span: card.span || "span-6",
      bgFit: card.bgFit || "cover",
      bgSrc,
      isGif: gif,
      maskRgba,
      isDarkCard,
      alignClass,
      vAlignClass,
      textBgMode: card.textBgMode || "none",
      slogan,
      cardTitle,
      cardSub,
      countdownTitle: card.cfg?.title || "纪念日",
      sampleAmount: SAMPLE_AMOUNTS[idx % SAMPLE_AMOUNTS.length],
      boxStyle: {
        backgroundColor: bgColor,
        color: textColor,
        borderColor: isDarkCard ? "rgba(255,255,255,0.14)" : "rgba(15,23,42,0.06)",
      },
      imgStyle: {
        opacity: opacityVal,
      },
      chipStyle: {
        background: isDarkCard ? "rgba(255,255,255,0.18)" : "rgba(255,255,255,0.72)",
        color: textColor,
      },
    };
  });
});

const hasAnimatedAsset = computed(
  () => fabIsGif.value || previewCards.value.some((c) => c.isGif)
);
</script>

<style scoped lang="scss">
.thp-wrap {
  width: 100%;
  margin-bottom: 18rpx;
}

.thp-phone {
  position: relative;
  width: 100%;
  border-radius: 30rpx;
  border: 2rpx solid rgba(15, 23, 42, 0.09);
  overflow: hidden;
  box-shadow: 0 14rpx 34rpx rgba(15, 23, 42, 0.14);
}

.thp-statusbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12rpx 18rpx 6rpx;
}

.thp-time {
  font-size: 20rpx;
  font-weight: 800;
  letter-spacing: 0.4rpx;
}

.thp-island {
  width: 108rpx;
  height: 22rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.82);
}

.thp-top-pills {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
}

.thp-gif-tag {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: rgba(255, 107, 157, 0.9);
  color: #ffffff;
  font-size: 16rpx;
  font-weight: 800;
}

.thp-cat-tag {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.42);
  color: #ffffff;
  font-size: 16rpx;
  font-weight: 700;
}

.thp-nav {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
  padding: 4rpx 16rpx 10rpx;
}

.thp-month-pill {
  padding: 5rpx 14rpx;
  border-radius: 999rpx;
  font-size: 19rpx;
  font-weight: 800;
}

.thp-lock-pill {
  padding: 5rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.56);
  color: #fef08a;
  font-size: 18rpx;
  font-weight: 700;
}

.thp-scroll {
  width: 100%;
  box-sizing: border-box;
}

.thp-grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  grid-auto-rows: 108rpx;
  grid-auto-flow: dense;
  gap: 10rpx;
  padding: 4rpx 14rpx 92rpx;
  box-sizing: border-box;
}

.thp-card {
  position: relative;
  border-radius: 18rpx;
  border: 1rpx solid rgba(15, 23, 42, 0.06);
  overflow: hidden;
  box-sizing: border-box;
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.06);
}

.thp-card.span-3 {
  grid-column: span 3;
  grid-row: span 1;
}
.thp-card.span-4 {
  grid-column: span 4;
  grid-row: span 1;
}
.thp-card.span-6 {
  grid-column: span 6;
  grid-row: span 1;
}
.thp-card.span-6x2 {
  grid-column: span 6;
  grid-row: span 2;
}
.thp-card.span-12 {
  grid-column: span 12;
  grid-row: span 1;
}
.thp-card.span-12x2 {
  grid-column: span 12;
  grid-row: span 2;
}

.thp-bg-cover {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}

.thp-bg-mask {
  position: absolute;
  inset: 0;
}

.thp-bg-sticker {
  position: absolute;
  right: 4rpx;
  bottom: 4rpx;
  width: 66%;
  height: 66%;
  pointer-events: none;
}

.thp-inner {
  position: relative;
  z-index: 2;
  width: 100%;
  height: 100%;
  padding: 10rpx 12rpx;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.thp-inner.align-center {
  align-items: center;
  text-align: center;
}
.thp-inner.align-right {
  align-items: flex-end;
  text-align: right;
}
.thp-inner.valign-top {
  justify-content: flex-start;
}
.thp-inner.valign-bottom {
  justify-content: flex-end;
}

.thp-sum-top,
.thp-row-between {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8rpx;
}

.thp-label {
  font-size: 17rpx;
  font-weight: 700;
  opacity: 0.9;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.thp-mini-chip {
  padding: 2rpx 8rpx;
  border-radius: 999rpx;
  font-size: 15rpx;
  font-weight: 700;
  flex-shrink: 0;
}

.thp-sum-val {
  margin-top: 2rpx;
  font-size: 28rpx;
  font-weight: 900;
  line-height: 1.15;
}

.thp-sum-sub {
  margin-top: 2rpx;
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  font-size: 15rpx;
  font-weight: 600;
  opacity: 0.82;
}

.thp-mid-val {
  margin-top: 4rpx;
  font-size: 22rpx;
  font-weight: 800;
  line-height: 1.15;
}

.thp-micro-sub,
.thp-muted {
  font-size: 15rpx;
  opacity: 0.72;
}

.thp-bud-mid {
  margin: 12rpx 0 10rpx;
  width: 100%;
  display: flex;
  align-items: center;
  gap: 14rpx;
}

.thp-bud-ring {
  width: 58rpx;
  height: 58rpx;
  border-radius: 50%;
  border: 6rpx solid #ff5c93;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  box-sizing: border-box;
}

.thp-bud-pct {
  font-size: 16rpx;
  font-weight: 800;
}

.thp-bud-nums {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2rpx;
}

.thp-bud-main {
  font-size: 24rpx;
  font-weight: 900;
}

.thp-bar-track {
  width: 100%;
  height: 8rpx;
  border-radius: 999rpx;
  background: rgba(148, 163, 184, 0.28);
  overflow: hidden;
}

.thp-bar-track.compact {
  margin-top: 8rpx;
  height: 6rpx;
}

.thp-bar-fill {
  height: 100%;
  border-radius: 999rpx;
}

.thp-rec-list {
  margin-top: 8rpx;
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}

.thp-rec-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6rpx 10rpx;
  border-radius: 10rpx;
  background: rgba(255, 255, 255, 0.16);
  font-size: 17rpx;
  font-weight: 700;
}

.thp-rec-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.thp-rec-amt {
  flex-shrink: 0;
  font-weight: 800;
}

.thp-poster-slogan {
  font-size: 21rpx;
  font-weight: 800;
  letter-spacing: 0.6rpx;
  text-shadow: 0 2rpx 8rpx rgba(15, 23, 42, 0.25);
}

.thp-poster-slogan.has-bg {
  padding: 4rpx 12rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.72);
  text-shadow: none;
}

.thp-fab-float {
  position: absolute;
  right: 16rpx;
  bottom: 62rpx;
  z-index: 6;
  width: 74rpx;
  height: 74rpx;
  border-radius: 50%;
  overflow: hidden;
  filter: drop-shadow(0 6rpx 12rpx rgba(15, 23, 42, 0.26));
  pointer-events: none;
}

.thp-fab-img {
  width: 100%;
  height: 100%;
}

.thp-fab-img.is-cover {
  border-radius: 50%;
}

.thp-fab-circle {
  position: absolute;
  right: 18rpx;
  bottom: 64rpx;
  z-index: 6;
  width: 62rpx;
  height: 62rpx;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 32rpx;
  font-weight: 800;
  box-shadow: 0 6rpx 14rpx rgba(15, 23, 42, 0.2);
  pointer-events: none;
}

.thp-scroll-hint {
  position: absolute;
  left: 50%;
  bottom: 58rpx;
  transform: translateX(-50%);
  z-index: 5;
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.48);
  color: rgba(255, 255, 255, 0.92);
  font-size: 16rpx;
  font-weight: 700;
  white-space: nowrap;
  pointer-events: none;
}

.thp-tabbar {
  position: relative;
  z-index: 7;
  height: 48rpx;
  border-top: 1rpx solid rgba(15, 23, 42, 0.06);
  display: flex;
  align-items: center;
  justify-content: space-around;
}

.thp-tab {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2rpx;
  font-size: 15rpx;
  font-weight: 700;
}

.thp-tab-dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.45;
}

.thp-tab.active .thp-tab-dot {
  opacity: 1;
}
</style>
