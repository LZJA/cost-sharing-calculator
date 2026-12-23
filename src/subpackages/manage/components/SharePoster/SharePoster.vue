<template>
  <view class="share-poster-container" :class="themeClass" :style="themeStyle" v-if="visible" @touchmove.stop.prevent>
    <view class="mask" @click="close"></view>
    <view class="content" @touchmove.stop>
      <canvas
        canvas-id="shareCanvas"
        id="shareCanvas"
        class="canvas"
        :style="{ width: canvasWidth + 'px', height: canvasHeight + 'px' }"
      ></canvas>
      <view class="btn-group">
        <button class="btn copy-btn" @click="copyText">复制文字</button>
        <button class="btn save-btn" @click="saveImage">保存相册</button>
        <button class="btn share-btn" @click="shareToWeChat">分享好友</button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, nextTick, getCurrentInstance } from "vue";
import { getBillFees, buildBillShareText } from "@/utils/formula.js";
import { resolveThemePosterPalette, useAppTheme } from "@/utils/theme.js";

const { theme, themeClass, themeStyle } = useAppTheme();

const props = defineProps({
  data: {
    type: Object,
    required: true,
  },
});

const emit = defineEmits(["close"]);

const visible = ref(false);
const canvasWidth = ref(320);

const activeFees = computed(() => getBillFees(props.data));
const activeShares = computed(() => (Array.isArray(props.data?.shares) ? props.data.shares : []));
const activeTransfers = computed(() => (Array.isArray(props.data?.transfers) ? props.data.transfers : []));

const canvasHeight = computed(() => {
  const feeCount = Math.max(1, activeFees.value.length);
  const shareCount = Math.max(1, activeShares.value.length);
  const transferExtra = activeTransfers.value.length ? (44 + activeTransfers.value.length * 26) : 0;
  const noteExtra = props.data?.note ? 36 : 0;
  const metaExtra = (props.data?.ruleName || props.data?.totalDays) ? 24 : 0;
  return Math.max(520, 310 + metaExtra + feeCount * 28 + shareCount * 32 + transferExtra + noteExtra);
});

const tempFilePath = ref("");
const instance = getCurrentInstance();

const show = async () => {
  tempFilePath.value = "";
  visible.value = true;
  await nextTick();
  drawPoster();
};

const close = () => {
  visible.value = false;
  emit("close");
};

const copyText = () => {
  const text = buildBillShareText(props.data, { calculatorName: props.data?.calculatorName });
  if (!text) return;
  uni.setClipboardData({
    data: text,
    success: () => {
      uni.showToast({ title: "对账文案已复制", icon: "success" });
    },
  });
};

const clipText = (text, maxChars = 18) => {
  const s = String(text || "").trim();
  return s.length > maxChars ? `${s.slice(0, maxChars - 1)}…` : s;
};

const drawPoster = () => {
  const ctx = uni.createCanvasContext("shareCanvas", instance);
  const w = canvasWidth.value;
  const h = canvasHeight.value;
  const palette = resolveThemePosterPalette(theme.value);
  const { year, month, calculatorName, ruleName, totalDays, ownerDays, totalAmount, note } = props.data;
  const fees = activeFees.value;
  const shares = activeShares.value;
  const transfers = activeTransfers.value;
  const totalNum = Number(totalAmount || 0);

  // 跟随当前主题的渐变背景
  const gradient = ctx.createLinearGradient(0, 0, w, h);
  gradient.addColorStop(0, palette.bg0);
  gradient.addColorStop(0.55, palette.bg1);
  gradient.addColorStop(1, palette.bg2);
  ctx.setFillStyle(gradient);
  ctx.fillRect(0, 0, w, h);

  // 顶部标题
  ctx.setFontSize(19);
  ctx.setFillStyle(palette.textMain);
  ctx.setTextAlign("center");
  ctx.fillText(clipText(calculatorName || "费用分摊结果", 14), w / 2, 34);

  // 主卡片（浅色/暗夜玻璃自适应）
  const pad = 16;
  const cardY = 50;
  const cardW = w - pad * 2;
  const cardH = h - cardY - 34;
  ctx.setFillStyle(palette.cardBg);
  ctx.setShadow(0, 8, 18, palette.cardShadow);
  roundRect(ctx, pad, cardY, cardW, cardH, 16);
  ctx.fill();
  ctx.setShadow(0, 0, 0, "transparent");
  if (palette.isDark) {
    ctx.setStrokeStyle(palette.cardBorder);
    ctx.setLineWidth(1);
    roundRect(ctx, pad, cardY, cardW, cardH, 16);
    ctx.stroke();
  }

  const leftX = pad + 18;
  const rightX = w - pad - 18;
  let y = cardY + 30;

  // 账期 + 总金额顶栏
  const periodLabel = year && month ? `${year}年${month}月账单` : (month ? `${month}月账单` : "本次分账账单");
  ctx.setFontSize(16);
  ctx.setFillStyle(palette.textMain);
  ctx.setTextAlign("left");
  ctx.fillText(periodLabel, leftX, y);

  ctx.setFontSize(18);
  ctx.setFillStyle(palette.accent);
  ctx.setTextAlign("right");
  ctx.fillText(`¥${totalNum.toFixed(2)}`, rightX, y);
  y += 22;

  // 方案与天数元信息
  const metaParts = [];
  if (ruleName) metaParts.push(ruleName);
  if (totalDays) metaParts.push(`参与 ${ownerDays ?? 0}/${totalDays} 天`);
  if (metaParts.length) {
    ctx.setFontSize(11);
    ctx.setFillStyle(palette.textMuted);
    ctx.setTextAlign("left");
    ctx.fillText(clipText(metaParts.join(" · "), 30), leftX, y);
    y += 20;
  }

  // 分隔线
  ctx.setStrokeStyle(palette.divider);
  ctx.setLineWidth(1);
  ctx.beginPath();
  ctx.moveTo(leftX, y - 6);
  ctx.lineTo(rightX, y - 6);
  ctx.stroke();
  y += 14;

  // 账单明细区
  ctx.setFontSize(12);
  ctx.setFillStyle(palette.textMuted);
  ctx.setTextAlign("left");
  ctx.fillText("账单明细", leftX, y);
  y += 22;

  fees.forEach((fee) => {
    ctx.setFontSize(13);
    ctx.setFillStyle(palette.textSub);
    ctx.setTextAlign("left");
    ctx.fillText(clipText(`${fee.emoji || "💰"} ${fee.name}`, 16), leftX, y);

    ctx.setFontSize(13);
    ctx.setFillStyle(palette.textMain);
    ctx.setTextAlign("right");
    ctx.fillText(`¥${Number(fee.amount || 0).toFixed(2)}`, rightX, y);
    y += 26;
  });

  // 虚线分隔
  ctx.setStrokeStyle(palette.divider);
  ctx.setLineDash([4, 4]);
  ctx.beginPath();
  ctx.moveTo(leftX, y - 8);
  ctx.lineTo(rightX, y - 8);
  ctx.stroke();
  ctx.setLineDash([]);
  y += 14;

  // 分摊结果卡片块
  const boxTop = y - 14;
  const boxH = 26 + shares.length * 30 + 8;
  ctx.setFillStyle(palette.accentPanelBg);
  roundRect(ctx, leftX - 8, boxTop, rightX - leftX + 16, boxH, 10);
  ctx.fill();

  ctx.setFontSize(12);
  ctx.setFillStyle(palette.accentStrong);
  ctx.setTextAlign("left");
  ctx.fillText("成员分摊结果", leftX, y + 4);
  y += 28;

  shares.forEach((share) => {
    const amt = Number(share.amount || 0);
    const pct = totalNum > 0 ? ((amt / totalNum) * 100).toFixed(1) : "0.0";
    ctx.setFontSize(14);
    ctx.setFillStyle(palette.textMain);
    ctx.setTextAlign("left");
    ctx.fillText(clipText(`${share.emoji || ""} ${share.name}`.trim(), 12), leftX, y);

    ctx.setFontSize(11);
    ctx.setFillStyle(palette.textMuted);
    ctx.setTextAlign("right");
    ctx.fillText(`${pct}%`, rightX - 74, y);

    ctx.setFontSize(15);
    ctx.setFillStyle(palette.accent);
    ctx.setTextAlign("right");
    ctx.fillText(`¥${amt.toFixed(2)}`, rightX, y);
    y += 30;
  });

  // 转账指引（如有）
  if (transfers.length) {
    y += 12;
    const tBoxTop = y - 14;
    const tBoxH = 24 + transfers.length * 24 + 8;
    ctx.setFillStyle(palette.transferPanelBg);
    roundRect(ctx, leftX - 8, tBoxTop, rightX - leftX + 16, tBoxH, 10);
    ctx.fill();

    ctx.setFontSize(12);
    ctx.setFillStyle(palette.transferTitle);
    ctx.setTextAlign("left");
    ctx.fillText("转账指引", leftX, y + 2);
    y += 24;

    transfers.forEach((t) => {
      ctx.setFontSize(12);
      ctx.setFillStyle(palette.textSub);
      ctx.setTextAlign("left");
      ctx.fillText(clipText(`${t.fromName} → ${t.toName}`, 16), leftX, y);

      ctx.setFontSize(13);
      ctx.setFillStyle(t.paid ? palette.incColor : palette.transferAmount);
      ctx.setTextAlign("right");
      ctx.fillText(`¥${Number(t.amount || 0).toFixed(2)}${t.paid ? " 已收" : ""}`, rightX, y);
      y += 24;
    });
  }

  // 备注（如有）
  if (note) {
    y += 10;
    ctx.setFontSize(11);
    ctx.setFillStyle(palette.textMuted);
    ctx.setTextAlign("left");
    ctx.fillText(clipText(`备注：${note}`, 28), leftX, y);
  }

  // 底部水印
  ctx.setFontSize(11);
  ctx.setFillStyle(palette.watermark);
  ctx.setTextAlign("center");
  ctx.fillText("小脑瓜共享记账分账 · 清晰对账", w / 2, h - 12);

  ctx.draw(false, () => {
    uni.canvasToTempFilePath(
      {
        canvasId: "shareCanvas",
        success: (res) => {
          tempFilePath.value = res.tempFilePath;
        },
        fail: (err) => {
          console.error("生成图片失败", err);
        },
      },
      instance
    );
  });
};

const roundRect = (ctx, x, y, w, h, r) => {
  if (w < 2 * r) r = w / 2;
  if (h < 2 * r) r = h / 2;
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.arcTo(x + w, y, x + w, y + h, r);
  ctx.arcTo(x + w, y + h, x, y + h, r);
  ctx.arcTo(x, y + h, x, y, r);
  ctx.arcTo(x, y, x + w, y, r);
  ctx.closePath();
};

const saveImage = () => {
  if (!tempFilePath.value) {
    uni.showToast({ title: "图片生成中...", icon: "none" });
    return;
  }
  uni.saveImageToPhotosAlbum({
    filePath: tempFilePath.value,
    success: () => {
      uni.showToast({ title: "已保存到相册", icon: "success" });
      close();
    },
    fail: (err) => {
      console.error("保存失败", err);
      uni.showToast({ title: "保存失败，请检查权限", icon: "none" });
    },
  });
};

const shareToWeChat = () => {
  if (!tempFilePath.value) {
    uni.showToast({ title: "图片生成中...", icon: "none" });
    return;
  }
  wx.showShareImageMenu({
    path: tempFilePath.value,
    needShowEntrance: false,
    success: () => {
      close();
    },
    fail: (err) => {
      console.error("分享失败", err);
      if (err.errMsg && err.errMsg.indexOf("cancel") === -1) {
        uni.showModal({
          title: "提示",
          content: "分享失败，请尝试保存到相册后手动分享",
          showCancel: false,
        });
      }
    },
  });
};

defineExpose({ show });
</script>

<style lang="scss" scoped>
.share-poster-container {
  position: fixed;
  top: 0;
  left: 0;
  width: 100vw;
  height: 100vh;
  z-index: 88;
  display: flex;
  justify-content: center;
  align-items: center;
}

.mask {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  background: rgba(0, 0, 0, 0.6);
}

.content {
  position: relative;
  z-index: 88;
  display: flex;
  flex-direction: column;
  align-items: center;
  max-height: 92vh;
  overflow-y: auto;
}

.btn-group {
  flex-shrink: 0;
  margin-top: 26rpx;
  display: flex;
  gap: 16rpx;
}

.canvas {
  flex-shrink: 0;
  border-radius: 16rpx;
  overflow: hidden;
}

.btn {
  font-size: 26rpx;
  font-weight: 700;
  padding: 0 28rpx;
  height: 76rpx;
  line-height: 76rpx;
  border-radius: 38rpx;
  border: none;
  margin: 0;
  &::after {
    border: none;
  }
}

.copy-btn {
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.94));
  color: var(--theme-text-main, #3e627f);
  border: 1rpx solid var(--theme-card-border, transparent);
}

.save-btn {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #fff);
}

.share-btn {
  background: linear-gradient(135deg, #38b2ac 0%, #56ccf2 100%);
  color: #fff;
}
</style>
