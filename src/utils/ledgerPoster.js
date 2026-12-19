import { formatMoney } from "./ledger.js";
import { resolveThemePosterPalette } from "./theme.js";

/**
 * 使用微信小程序 Canvas 渲染账单月报长图 / 共享账本 AA 对账单长图，并预览或保存相册。
 */
function resolvePosterPalette() {
  return resolveThemePosterPalette();
}

function drawRoundedRect(ctx, x, y, w, h, r) {
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.arcTo(x + w, y, x + w, y + h, r);
  ctx.arcTo(x + w, y + h, x, y + h, r);
  ctx.arcTo(x, y + h, x, y, r);
  ctx.arcTo(x, y, x + w, y, r);
  ctx.closePath();
}

function drawCard(ctx, x, y, w, h, r, palette) {
  drawRoundedRect(ctx, x, y, w, h, r);
  ctx.setFillStyle(palette.cardBg);
  ctx.fill();
  if (palette.isDark) {
    ctx.setStrokeStyle(palette.cardBorder);
    ctx.setLineWidth(1);
    ctx.stroke();
  }
}

function saveOrPreviewImage(tempFilePath) {
  return new Promise((resolve) => {
    uni.previewImage({
      urls: [tempFilePath],
      current: tempFilePath,
      success: () => resolve(tempFilePath),
      fail: () => {
        uni.saveImageToPhotosAlbum({
          filePath: tempFilePath,
          success: () => {
            uni.showToast({ title: "已保存到相册", icon: "success" });
            resolve(tempFilePath);
          },
          fail: () => {
            uni.showToast({ title: "生成成功，请长按保存", icon: "none" });
            resolve(tempFilePath);
          },
        });
      },
    });
  });
}

function renderToTempImage(canvasId, instance, width, height) {
  return new Promise((resolve, reject) => {
    setTimeout(() => {
      uni.canvasToTempFilePath(
        {
          canvasId,
          x: 0,
          y: 0,
          width,
          height,
          destWidth: width * 2,
          destHeight: height * 2,
          fileType: "png",
          quality: 1,
          success: (res) => resolve(res.tempFilePath),
          fail: (err) => reject(err),
        },
        instance
      );
    }, 120);
  });
}

export async function generateMonthlyReportPoster({ canvasId, instance, stats, periodLabel }) {
  const palette = resolvePosterPalette();
  const width = 360;
  const topCats = (stats?.expenseCategories || []).slice(0, 6);
  const topItems = (stats?.topExpenses || []).slice(0, 4);
  const height = 270 + Math.max(1, topCats.length) * 34 + (topItems.length ? 48 + topItems.length * 32 : 0) + 54;

  const ctx = uni.createCanvasContext(canvasId, instance);
  const grad = ctx.createLinearGradient(0, 0, width, height);
  grad.addColorStop(0, palette.bg0);
  grad.addColorStop(0.55, palette.bg1);
  grad.addColorStop(1, palette.bg2);
  ctx.setFillStyle(grad);
  ctx.fillRect(0, 0, width, height);

  // 头部标题
  const memberSuffix = stats?.selectedMemberName ? ` · ${stats.selectedMemberName}` : "";
  ctx.setFillStyle(palette.textMain);
  ctx.setFontSize(20);
  ctx.fillText(`${stats?.bookName || "个人账本"}${memberSuffix} · 账单报告`, 20, 40);
  ctx.setFillStyle(palette.textSub);
  ctx.setFontSize(12);
  ctx.fillText(`${periodLabel} · 共 ${stats?.entryCount || 0} 笔记录`, 20, 62);

  // 汇总卡片
  drawCard(ctx, 16, 78, width - 32, 108, 14, palette);

  ctx.setFillStyle(palette.textMuted);
  ctx.setFontSize(12);
  ctx.fillText("本期总支出", 30, 102);
  ctx.setFillStyle(palette.textMain);
  ctx.setFontSize(26);
  ctx.fillText(`¥${formatMoney(stats?.totalExpense)}`, 30, 134);

  ctx.setFillStyle(palette.incColor);
  ctx.setFontSize(12);
  ctx.fillText(`收入 +¥${formatMoney(stats?.totalIncome)}`, 30, 164);
  ctx.setFillStyle(palette.textSub);
  ctx.fillText(`结余 ¥${formatMoney(stats?.balance)}`, 185, 164);

  // 分类排行卡片
  let y = 202;
  const catCardH = 44 + Math.max(1, topCats.length) * 34;
  drawCard(ctx, 16, y, width - 32, catCardH, 14, palette);

  ctx.setFillStyle(palette.textMain);
  ctx.setFontSize(14);
  ctx.fillText("支出分类排行", 30, y + 26);

  let rowY = y + 52;
  if (!topCats.length) {
    ctx.setFillStyle(palette.textMuted);
    ctx.setFontSize(12);
    ctx.fillText("本期暂无支出分类数据", 30, rowY);
  } else {
    topCats.forEach((cat) => {
      ctx.setFillStyle(palette.textMain);
      ctx.setFontSize(13);
      ctx.fillText(`${cat.categoryName} (${cat.count}笔)`, 30, rowY);
      ctx.setFillStyle(palette.accent);
      ctx.setFontSize(13);
      ctx.fillText(`¥${formatMoney(cat.amount)} · ${cat.percentage}%`, 196, rowY);

      drawRoundedRect(ctx, 30, rowY + 6, width - 60, 5, 3);
      ctx.setFillStyle(palette.trackBg);
      ctx.fill();
      const barW = Math.max(8, Math.round(((width - 60) * Math.min(100, Number(cat.percentage || 0))) / 100));
      drawRoundedRect(ctx, 30, rowY + 6, barW, 5, 3);
      ctx.setFillStyle(palette.accent);
      ctx.fill();
      rowY += 34;
    });
  }

  y += catCardH + 14;
  if (topItems.length) {
    const topCardH = 44 + topItems.length * 32;
    drawCard(ctx, 16, y, width - 32, topCardH, 14, palette);

    ctx.setFillStyle(palette.textMain);
    ctx.setFontSize(14);
    ctx.fillText("大额支出明细", 30, y + 26);

    let ty = y + 52;
    topItems.forEach((item, idx) => {
      const title = String(item.title || item.categoryName || "").slice(0, 12);
      ctx.setFillStyle(palette.textMain);
      ctx.setFontSize(12);
      ctx.fillText(`${idx + 1}. ${title} (${item.entryDate || ""})`, 30, ty);
      ctx.setFillStyle(palette.accentStrong);
      ctx.fillText(`¥${formatMoney(item.amount)}`, 258, ty);
      ty += 32;
    });
    y += topCardH + 14;
  }

  ctx.setFillStyle(palette.textMuted);
  ctx.setFontSize(11);
  ctx.fillText("由分账记账小程序生成 · 长按可保存或转发微信好友", 44, height - 18);

  await new Promise((resolve) => ctx.draw(false, resolve));
  const filePath = await renderToTempImage(canvasId, instance, width, height);
  return saveOrPreviewImage(filePath);
}

export async function generateAaSettlementPoster({ canvasId, instance, settlement }) {
  const palette = resolvePosterPalette();
  const width = 360;
  const members = settlement?.memberBalances || [];
  const transfers = settlement?.transfers || [];
  const height = 240 + Math.max(1, members.length) * 32 + 56 + Math.max(1, transfers.length) * 36 + 52;

  const ctx = uni.createCanvasContext(canvasId, instance);
  const grad = ctx.createLinearGradient(0, 0, width, height);
  grad.addColorStop(0, palette.bg0);
  grad.addColorStop(0.55, palette.bg1);
  grad.addColorStop(1, palette.bg2);
  ctx.setFillStyle(grad);
  ctx.fillRect(0, 0, width, height);

  ctx.setFillStyle(palette.textMain);
  ctx.setFontSize(20);
  ctx.fillText(`${settlement?.bookName || "共享账本"} · ${settlement?.hasSplitShares ? "分账" : "AA"} 对账单`, 20, 40);
  ctx.setFillStyle(palette.textSub);
  ctx.setFontSize(12);
  const statusText = settlement?.settled ? "本月已结清" : "待结清";
  ctx.fillText(`${settlement?.year}年${settlement?.month}月 · ${settlement?.participantCount || 1}人参与 · ${statusText}`, 20, 62);

  // 汇总卡片
  drawCard(ctx, 16, 78, width - 32, 86, 14, palette);
  ctx.setFillStyle(palette.textMuted);
  ctx.setFontSize(12);
  ctx.fillText("本月总支出", 30, 102);
  ctx.fillText(settlement?.hasSplitShares ? "需转账合计" : "人均应付", 195, 102);
  ctx.setFillStyle(palette.textMain);
  ctx.setFontSize(22);
  ctx.fillText(`¥${formatMoney(settlement?.totalExpense)}`, 30, 134);
  ctx.setFillStyle(palette.accent);
  const transferTotal = (settlement?.transfers || []).reduce((sum, t) => sum + Number(t.amount), 0);
  ctx.fillText(`¥${formatMoney(settlement?.hasSplitShares ? transferTotal : settlement?.perPersonAmount)}`, 195, 134);

  // 成员垫付卡片
  let y = 178;
  const memH = 44 + Math.max(1, members.length) * 32;
  drawCard(ctx, 16, y, width - 32, memH, 14, palette);
  ctx.setFillStyle(palette.textMain);
  ctx.setFontSize(14);
  ctx.fillText("成员垫付明细", 30, y + 26);

  let my = y + 52;
  members.forEach((m) => {
    const net = Number(m.netBalance || 0);
    ctx.setFillStyle(palette.textMain);
    ctx.setFontSize(13);
    ctx.fillText(`${String(m.displayName || "成员").slice(0, 8)} 垫付 ¥${formatMoney(m.paid)}`, 30, my);
    ctx.setFillStyle(net >= 0 ? palette.incColor : palette.negColor);
    ctx.fillText(`${net >= 0 ? "应收 +" : "应付 "}¥${formatMoney(Math.abs(net))}`, 218, my);
    my += 32;
  });

  // 转账清算卡片
  y += memH + 14;
  const trH = 46 + Math.max(1, transfers.length) * 36;
  drawCard(ctx, 16, y, width - 32, trH, 14, palette);
  ctx.setFillStyle(palette.textMain);
  ctx.setFontSize(14);
  ctx.fillText("极简转账清算方案", 30, y + 26);

  let ty = y + 56;
  if (!transfers.length) {
    ctx.setFillStyle(palette.incColor);
    ctx.setFontSize(13);
    ctx.fillText("收支已完全平衡，无需额外转账", 30, ty);
  } else {
    transfers.forEach((t) => {
      ctx.setFillStyle(palette.textMain);
      ctx.setFontSize(13);
      ctx.fillText(`${String(t.fromName).slice(0, 7)}  →  ${String(t.toName).slice(0, 7)}`, 30, ty);
      ctx.setFillStyle(palette.accentStrong);
      ctx.setFontSize(14);
      ctx.fillText(`转账 ¥${formatMoney(t.amount)}`, 220, ty);
      ty += 36;
    });
  }

  ctx.setFillStyle(palette.textMuted);
  ctx.setFontSize(11);
  ctx.fillText("由分账记账小程序生成 · 长按可转发至微信群核对", 46, height - 18);

  await new Promise((resolve) => ctx.draw(false, resolve));
  const filePath = await renderToTempImage(canvasId, instance, width, height);
  return saveOrPreviewImage(filePath);
}
