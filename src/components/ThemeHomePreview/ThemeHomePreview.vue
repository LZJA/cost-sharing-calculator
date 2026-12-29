<template>
  <view class="thp-wrap">
    <view class="thp-phone" :style="phoneFrameStyle">
      <!-- 顶部迷你状态栏 + 灵动岛 + 胶囊标签 -->
      <view class="thp-statusbar">
        <text class="thp-time" :style="{ color: previewTheme.textMain }">9:41</text>
        <view class="thp-island"></view>
        <view class="thp-top-pills">
          <text v-if="hasAnimatedAsset" class="thp-gif-tag">动图</text>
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

      <!-- 按真实手机 0.55x 严格等比缩放的 12 列首页装扮网格 -->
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
            <!-- 整卡背景图（保留 GIF 动图与 bgPosX/bgPosY/bgScale 焦点，不二次裁剪） -->
            <image
              v-if="card.bgSrc && card.imageMode === 'cover'"
              class="thp-bg-cover"
              :src="card.bgSrc"
              mode="aspectFill"
              lazy-load
              :webp="!card.isGif"
              :style="card.imgStyle"
            />
            <view
              v-if="card.bgSrc && card.imageMode === 'cover' && card.maskRgba"
              class="thp-bg-mask"
              :style="{ background: card.maskRgba }"
            ></view>

            <!-- 自由贴纸模式背景（同步 0.55x 等比缩放位置与尺寸） -->
            <view v-if="card.bgSrc && card.imageMode === 'sticker'" class="thp-sticker-stage">
              <image
                class="thp-bg-sticker"
                :src="card.bgSrc"
                :mode="card.isStickerCircle ? 'aspectFill' : 'aspectFit'"
                lazy-load
                :webp="!card.isGif"
                :style="card.imgStyle"
              />
            </view>

            <!-- 多张独立叠加贴纸（同步 0.55x 等比缩放位置与尺寸） -->
            <view v-if="card.stickers && card.stickers.length" class="thp-sticker-stage">
              <image
                v-for="st in card.stickers"
                :key="st.id"
                class="thp-bg-sticker"
                :src="st.src"
                :mode="st.isCircle ? 'aspectFill' : 'aspectFit'"
                lazy-load
                :webp="!st.isGif"
                :style="st.style"
              />
            </view>

            <!-- 卡片内容（高度还原首页各类卡片排布、比例与配色） -->
            <view
              class="thp-inner"
              :class="[
                card.type === 'poster' ? card.alignClass : '',
                card.type === 'poster' ? card.vAlignClass : '',
                'type-' + card.type,
              ]"
            >
              <!-- 收支核心卡 -->
              <template v-if="card.type === 'summary'">
                <view class="thp-sum-top">
                  <text class="thp-label">12月 · 支出</text>
                  <text class="thp-mini-chip" :style="card.chipStyle">全部账本</text>
                </view>
                <text class="thp-sum-val">2680.50</text>
                <view class="thp-sum-sub">
                  <text>收入 8500.00</text>
                  <text>结余 5819.50</text>
                </view>
              </template>

              <!-- 预算卡（还原真实首页圆环 + 左右数据 + 底部日均透明提示，不遮挡右下插画） -->
              <template v-else-if="card.type === 'budget'">
                <view class="thp-row-between">
                  <text class="thp-label">本月预算</text>
                  <text class="thp-mini-chip" :style="card.chipStyle">¥5,000</text>
                </view>
                <view class="thp-bud-mid" :class="{ compact: card.isCompact }">
                  <view class="thp-bud-ring" :style="{ borderColor: previewTheme.accentSolid }">
                    <text class="thp-bud-pct">54%</text>
                  </view>
                  <view class="thp-bud-stats">
                    <view class="thp-bud-col">
                      <text class="thp-bud-num">2680.50</text>
                      <text class="thp-muted">已消费</text>
                    </view>
                    <view class="thp-bud-div"></view>
                    <view class="thp-bud-col">
                      <text class="thp-bud-num">2319.50</text>
                      <text class="thp-muted">剩余额度</text>
                    </view>
                  </view>
                </view>
                <view v-if="card.span === 'span-12x2'" class="thp-bud-daily" :style="card.softPanelStyle">
                  <view class="thp-bud-drow">
                    <text class="thp-muted">本月日均消费</text>
                    <text class="thp-bud-dval">121.84</text>
                  </view>
                  <view class="thp-bud-drow">
                    <text class="thp-muted">剩余每日可消费</text>
                    <text class="thp-bud-dval">257.72</text>
                  </view>
                </view>
              </template>

              <!-- 近期账单卡 -->
              <template v-else-if="card.type === 'recent'">
                <view class="thp-row-between">
                  <text class="thp-label">近期账单</text>
                  <text class="thp-muted">全部 ›</text>
                </view>
                <view class="thp-rec-list">
                  <view class="thp-rec-row" :style="card.softPanelStyle">
                    <text class="thp-rec-name">拿铁咖啡</text>
                    <text class="thp-rec-amt">-28.00</text>
                  </view>
                  <view class="thp-rec-row" :style="card.softPanelStyle">
                    <text class="thp-rec-name">晚餐面馆</text>
                    <text class="thp-rec-amt">-56.00</text>
                  </view>
                  <view class="thp-rec-row" :style="card.softPanelStyle">
                    <text class="thp-rec-name">超市采购</text>
                    <text class="thp-rec-amt">-89.50</text>
                  </view>
                </view>
              </template>

              <!-- 画报 / 贴纸卡 -->
              <template v-else-if="card.type === 'poster'">
                <text
                  v-if="card.slogan"
                  class="thp-poster-slogan"
                  :class="{ 'has-bg': card.textBgMode && card.textBgMode !== 'none' }"
                >
                  {{ card.slogan }}
                </text>
              </template>

              <!-- 攒钱荷包卡 -->
              <template v-else-if="card.type === 'wallet'">
                <text class="thp-label">荷包</text>
                <text class="thp-mid-val">¥3,200</text>
                <view class="thp-bar-track compact">
                  <view class="thp-bar-fill" :style="{ width: '64%', background: previewTheme.accentSolid }"></view>
                </view>
              </template>

              <!-- 心愿单进度卡 -->
              <template v-else-if="card.type === 'wish'">
                <view class="thp-wish-veil" :class="{ 'is-frost': card.cfg?.maskStyle === 'frost' }"></view>
                <view class="thp-wish-seam"></view>
                <view class="thp-row-between thp-wish-front">
                  <text class="thp-label">云南旅行心愿</text>
                  <text class="thp-mini-chip" :style="card.chipStyle">62%</text>
                </view>
                <text class="thp-mid-val thp-wish-front">¥3,100 / ¥5,000</text>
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
                <view class="thp-cat-top">
                  <text class="thp-label">{{ card.cardTitle }}</text>
                  <text class="thp-micro-sub">({{ card.cardSubShort }})</text>
                </view>
                <text class="thp-mid-val">{{ card.sampleAmount }}</text>
              </template>
            </view>
          </view>
        </view>
      </scroll-view>

      <!-- 悬浮灵动记账钮预览 -->
      <view v-if="fabSrc" class="thp-fab-float">
        <image
          class="thp-fab-img"
          :class="{ 'is-cover': fabFit === 'cover' || fabFit === 'circle' }"
          :src="fabSrc"
          :mode="fabFit === 'sticker' ? 'aspectFit' : 'aspectFill'"
          lazy-load
          :webp="!fabIsGif"
        />
      </view>
      <view v-else class="thp-fab-circle" :style="{ background: previewTheme.accent, color: previewTheme.accentText }">
        <text>+</text>
      </view>

      <!-- 底部滑动提示 + 迷你 TabBar -->
      <view class="thp-scroll-hint">
        <text>上下滑动预览 ↕</text>
      </view>
      <view class="thp-tabbar" :style="tabbarStyle">
        <view class="thp-tab active" :style="{ color: previewTheme.accentSolid }">
          <view class="thp-tab-dot" :style="{ background: previewTheme.accentSolid }"></view>
          <text>首页</text>
        </view>
        <view class="thp-tab">
          <view class="thp-tab-dot"></view>
          <text>记账簿</text>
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
import { computeCardImageStyles, computeStickerItemStyle } from "@/utils/homeLayout.js";
import { buildOptimizedImageUrl, isGifImageUrl } from "@/utils/imageOptimize.js";
import { buildOfficialThemeBundle } from "@/utils/officialThemes.js";
import { buildCustomThemeDefinition } from "@/utils/theme.js";

const PREVIEW_SCALE = 0.55;

const props = defineProps({
  packKey: { type: String, default: "" },
  categoryLabel: { type: String, default: "" },
  lockBadge: { type: String, default: "" },
  height: { type: Number, default: 520 },
});

const SAMPLE_AMOUNTS = ["628.40", "412.00", "540.20", "286.00", "195.50", "320.00"];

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
  background: previewTheme.value.isDark ? "rgba(15, 23, 42, 0.84)" : "rgba(255, 255, 255, 0.9)",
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
  if (p === "day") return "今日";
  if (p === "week") return "本周";
  if (p === "year") return "今年";
  return "本月";
};

const scaleStickerStyle = (style = {}) => {
  const next = { ...style };
  for (const key of ["width", "height", "borderRadius"]) {
    const val = next[key];
    if (typeof val === "string" && val.endsWith("rpx")) {
      const n = parseFloat(val);
      if (Number.isFinite(n) && n < 500) {
        next[key] = `${Math.max(12, Math.round(n * PREVIEW_SCALE))}rpx`;
      }
    }
  }
  return next;
};

const previewCards = computed(() => {
  const cards = bundle.value?.homeLayout?.cards || [];
  const t = previewTheme.value;
  return cards.map((card, idx) => {
    const rawBg = card.bgImage || "";
    const gif = isGifImageUrl(rawBg);
    const isWide = card.span === "span-12" || card.span === "span-12x2";
    // 使用 lfit 等比缩放（零服务器端裁剪），确保预算卡/画报卡角落插画完整呈现
    const bgSrc = !rawBg
      ? ""
      : gif
        ? rawBg
        : buildOptimizedImageUrl(rawBg, {
            width: isWide ? 720 : 400,
            mode: "lfit",
            quality: 82,
          });
    const bgColor = card.bgColor || t.cardSolid || "#FFFFFF";
    const textColor = card.textColor || t.textMain || "#1E293B";
    const maskVal = Math.max(0, Math.min(75, Number(card.bgMask || 0)));
    const maskRgba = maskVal > 0
      ? (hexToRgba(bgColor, maskVal / 100) || (t.isDark ? `rgba(15,23,42,${maskVal / 100})` : `rgba(255,255,255,${maskVal / 100})`))
      : "";
    const imgMeta = computeCardImageStyles(card);
    const imgStyle = imgMeta.mode === "sticker" ? scaleStickerStyle(imgMeta.style) : imgMeta.style;
    const stickers = Array.isArray(card.stickers)
      ? card.stickers
          .filter((st) => st && st.url)
          .map((st, sIdx) => {
            const stGif = isGifImageUrl(st.url);
            const stSrc = stGif
              ? st.url
              : buildOptimizedImageUrl(st.url, { width: 220, height: 220, mode: "lfit", quality: 80 });
            const stMeta = computeStickerItemStyle(st, card.span || "span-6");
            return {
              id: st.id || `st_${sIdx}`,
              src: stSrc,
              isGif: stGif,
              isCircle: stMeta.isCircle,
              style: scaleStickerStyle(stMeta.style),
            };
          })
      : [];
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
    let cardSubShort = "月";
    if (card.type === "category") {
      cardTitle = card.cfg?.categoryName || "饮食";
      cardSubShort = card.cfg?.period === "year" ? "年" : card.cfg?.period === "all" ? "累" : "月";
    } else if (card.type === "period") {
      cardTitle = periodLabel(card.cfg?.period);
      cardSubShort = card.cfg?.displayMode === "expense" ? "支出" : card.cfg?.displayMode === "income" ? "收入" : "收支";
    }

    const slogan = card.cfg?.slogan
      || (Array.isArray(card.cfg?.slides) && card.cfg.slides[0]?.slogan)
      || "";

    return {
      uid: card.uid,
      type: card.type,
      span: card.span || "span-6",
      isCompact: card.span === "span-3" || card.span === "span-4" || card.span === "span-6",
      imageMode: imgMeta.mode,
      isStickerCircle: imgMeta.isCircle,
      bgSrc,
      isGif: gif,
      stickers,
      maskRgba,
      isDarkCard,
      alignClass,
      vAlignClass,
      textBgMode: card.textBgMode || "none",
      slogan,
      cardTitle,
      cardSubShort,
      countdownTitle: card.cfg?.label || card.cfg?.title || "坚持记账",
      sampleAmount: SAMPLE_AMOUNTS[idx % SAMPLE_AMOUNTS.length],
      boxStyle: {
        backgroundColor: bgColor,
        color: textColor,
        borderColor: isDarkCard ? "rgba(255,255,255,0.14)" : "rgba(15,23,42,0.06)",
      },
      imgStyle,
      chipStyle: {
        background: isDarkCard ? "rgba(255,255,255,0.18)" : "rgba(255,255,255,0.72)",
        color: textColor,
      },
      softPanelStyle: {
        background: isDarkCard ? "rgba(255,255,255,0.10)" : "rgba(15,23,42,0.04)",
      },
    };
  });
});

const hasAnimatedAsset = computed(
  () =>
    fabIsGif.value ||
    previewCards.value.some((c) => c.isGif || (c.stickers && c.stickers.some((s) => s.isGif)))
);
</script>

<style scoped lang="scss">
.thp-wrap {
  width: 100%;
  display: flex;
  justify-content: center;
  margin-bottom: 16rpx;
}

/* 严格按真实手机 0.55x 比例居中的纤细手机预览框（416rpx 宽，真实 9:16+ 竖屏比例） */
.thp-phone {
  position: relative;
  width: 416rpx;
  max-width: 100%;
  border-radius: 34rpx;
  border: 2rpx solid rgba(15, 23, 42, 0.09);
  overflow: hidden;
  box-shadow: 0 16rpx 36rpx rgba(15, 23, 42, 0.16);
  box-sizing: border-box;
}

.thp-statusbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10rpx 14rpx 4rpx;
}

.thp-time {
  font-size: 16rpx;
  font-weight: 800;
  letter-spacing: 0.3rpx;
}

.thp-island {
  width: 78rpx;
  height: 18rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.84);
}

.thp-top-pills {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
}

.thp-gif-tag {
  padding: 1rpx 7rpx;
  border-radius: 999rpx;
  background: rgba(255, 107, 157, 0.92);
  color: #ffffff;
  font-size: 13rpx;
  font-weight: 800;
}

.thp-cat-tag {
  padding: 1rpx 7rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.42);
  color: #ffffff;
  font-size: 13rpx;
  font-weight: 700;
}

.thp-nav {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6rpx;
  padding: 4rpx 13rpx 8rpx;
}

.thp-month-pill {
  padding: 4rpx 10rpx;
  border-radius: 999rpx;
  font-size: 15rpx;
  font-weight: 800;
}

.thp-lock-pill {
  padding: 4rpx 10rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.58);
  color: #fef08a;
  font-size: 14rpx;
  font-weight: 700;
}

.thp-scroll {
  width: 100%;
  box-sizing: border-box;
}

/* 真实首页 702rpx 宽 / 176rpx 行高 / 18rpx 间距 -> 严格 0.55x = 386rpx 宽 / 97rpx 行高 / 10rpx 间距 */
.thp-grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  grid-auto-rows: 97rpx;
  grid-auto-flow: dense;
  gap: 10rpx;
  padding: 4rpx 13rpx 74rpx;
  box-sizing: border-box;
}

.thp-card {
  position: relative;
  border-radius: 16rpx;
  border: 1rpx solid rgba(15, 23, 42, 0.06);
  overflow: hidden;
  box-sizing: border-box;
  box-shadow: 0 4rpx 10rpx rgba(15, 23, 42, 0.06);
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
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  width: 100%;
  height: 100%;
  display: block;
  z-index: 0;
  transform-origin: center center;
}

.thp-bg-mask {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 1;
  pointer-events: none;
}

.thp-sticker-stage {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 1;
  pointer-events: none;
  overflow: hidden;
}

.thp-bg-sticker {
  position: absolute;
  display: block;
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
  justify-content: space-between;
}

.thp-inner.type-poster {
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
.thp-row-between,
.thp-cat-top {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6rpx;
}

.thp-label {
  font-size: 14rpx;
  font-weight: 700;
  opacity: 0.92;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.thp-mini-chip {
  padding: 2rpx 7rpx;
  border-radius: 999rpx;
  font-size: 12rpx;
  font-weight: 700;
  flex-shrink: 0;
}

.thp-sum-val {
  font-size: 24rpx;
  font-weight: 900;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
}

.thp-sum-sub {
  display: inline-flex;
  align-items: center;
  gap: 10rpx;
  font-size: 12rpx;
  font-weight: 600;
  opacity: 0.84;
  font-variant-numeric: tabular-nums;
}

.thp-mid-val {
  font-size: 18rpx;
  font-weight: 900;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
}

.thp-micro-sub,
.thp-muted {
  font-size: 12rpx;
  opacity: 0.72;
}

.thp-bud-mid {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 12rpx;
}

.thp-bud-mid.compact {
  gap: 8rpx;
}

.thp-bud-ring {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  border: 6rpx solid #ff5c93;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  box-sizing: border-box;
}

.thp-bud-mid.compact .thp-bud-ring {
  width: 42rpx;
  height: 42rpx;
  border-width: 5rpx;
}

.thp-bud-pct {
  font-size: 14rpx;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}

.thp-bud-stats {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 10rpx;
}

.thp-bud-col {
  display: flex;
  flex-direction: column;
  gap: 2rpx;
  min-width: 0;
}

.thp-bud-div {
  width: 1rpx;
  height: 28rpx;
  background: currentColor;
  opacity: 0.16;
}

.thp-bud-num {
  font-size: 17rpx;
  font-weight: 900;
  font-variant-numeric: tabular-nums;
}

.thp-bud-daily {
  width: 68%;
  padding: 6rpx 10rpx;
  border-radius: 10rpx;
  display: flex;
  flex-direction: column;
  gap: 3rpx;
  box-sizing: border-box;
}

.thp-bud-drow {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6rpx;
}

.thp-bud-dval {
  font-size: 13rpx;
  font-weight: 800;
  font-variant-numeric: tabular-nums;
}

.thp-bar-track {
  width: 100%;
  height: 6rpx;
  border-radius: 999rpx;
  background: rgba(148, 163, 184, 0.26);
  overflow: hidden;
}

.thp-bar-track.compact {
  height: 5rpx;
}

.thp-bar-fill {
  height: 100%;
  border-radius: 999rpx;
}

.thp-rec-list {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}

.thp-rec-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 5rpx 8rpx;
  border-radius: 8rpx;
  font-size: 13rpx;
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
  font-variant-numeric: tabular-nums;
}

.thp-poster-slogan {
  font-size: 17rpx;
  font-weight: 800;
  letter-spacing: 0.4rpx;
  text-shadow: 0 2rpx 6rpx rgba(15, 23, 42, 0.25);
}

.thp-poster-slogan.has-bg {
  padding: 3rpx 10rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.72);
  text-shadow: none;
}

.thp-fab-float {
  position: absolute;
  right: 14rpx;
  bottom: 52rpx;
  z-index: 6;
  width: 60rpx;
  height: 60rpx;
  border-radius: 50%;
  overflow: hidden;
  box-shadow: 0 6rpx 14rpx rgba(15, 23, 42, 0.16);
  pointer-events: none;
}

.thp-fab-img {
  width: 100%;
  height: 100%;
  display: block;
}

.thp-fab-img.is-cover {
  border-radius: 50%;
}

.thp-fab-circle {
  position: absolute;
  right: 14rpx;
  bottom: 54rpx;
  z-index: 6;
  width: 52rpx;
  height: 52rpx;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28rpx;
  font-weight: 800;
  box-shadow: 0 5rpx 12rpx rgba(15, 23, 42, 0.2);
  pointer-events: none;
}

.thp-scroll-hint {
  position: absolute;
  left: 50%;
  bottom: 48rpx;
  transform: translateX(-50%);
  z-index: 5;
  padding: 3rpx 12rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.48);
  color: rgba(255, 255, 255, 0.92);
  font-size: 13rpx;
  font-weight: 700;
  white-space: nowrap;
  pointer-events: none;
}

.thp-tabbar {
  position: relative;
  z-index: 7;
  height: 42rpx;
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
  font-size: 12rpx;
  font-weight: 700;
}

.thp-tab-dot {
  width: 8rpx;
  height: 8rpx;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.45;
}

.thp-tab.active .thp-tab-dot {
  opacity: 1;
}

.thp-wish-veil {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  left: 62%;
  z-index: 0;
  pointer-events: none;
  background: rgba(24, 28, 36, 0.46);
}
.thp-wish-veil.is-frost {
  background: rgba(255, 255, 255, 0.22);
  backdrop-filter: blur(6px);
  -webkit-backdrop-filter: blur(6px);
}
.thp-wish-seam {
  position: absolute;
  top: 0;
  bottom: 0;
  left: 62%;
  width: 2rpx;
  z-index: 1;
  pointer-events: none;
  background: rgba(255, 255, 255, 0.85);
}
.thp-wish-front {
  position: relative;
  z-index: 2;
}
</style>
