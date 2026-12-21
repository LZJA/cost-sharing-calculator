import { hexToRgb, isDarkColor, normalizeHexColor } from "./theme.js";

function clampByte(n) {
  return Math.max(0, Math.min(255, Math.round(n)));
}

function rgbToHex(r, g, b) {
  return `#${[r, g, b]
    .map((v) => clampByte(v).toString(16).padStart(2, "0"))
    .join("")
    .toUpperCase()}`;
}

function rgbToHsl(r, g, b) {
  const rn = r / 255;
  const gn = g / 255;
  const bn = b / 255;
  const max = Math.max(rn, gn, bn);
  const min = Math.min(rn, gn, bn);
  const d = max - min;
  const l = (max + min) / 2;
  let h = 0;
  let s = 0;
  if (d !== 0) {
    s = d / (1 - Math.abs(2 * l - 1));
    if (max === rn) h = ((gn - bn) / d) % 6;
    else if (max === gn) h = (bn - rn) / d + 2;
    else h = (rn - gn) / d + 4;
    h = Math.round(h * 60);
    if (h < 0) h += 360;
  }
  return { h, s, l };
}

function hslToRgb(h, s, l) {
  const c = (1 - Math.abs(2 * l - 1)) * s;
  const x = c * (1 - Math.abs(((h / 60) % 2) - 1));
  const m = l - c / 2;
  let r1 = 0;
  let g1 = 0;
  let b1 = 0;
  if (h < 60) [r1, g1, b1] = [c, x, 0];
  else if (h < 120) [r1, g1, b1] = [x, c, 0];
  else if (h < 180) [r1, g1, b1] = [0, c, x];
  else if (h < 240) [r1, g1, b1] = [0, x, c];
  else if (h < 300) [r1, g1, b1] = [x, 0, c];
  else [r1, g1, b1] = [c, 0, x];
  return {
    r: clampByte((r1 + m) * 255),
    g: clampByte((g1 + m) * 255),
    b: clampByte((b1 + m) * 255),
  };
}

function mixRgb(a, b, ratio) {
  return {
    r: clampByte(a.r * (1 - ratio) + b.r * ratio),
    g: clampByte(a.g * (1 - ratio) + b.g * ratio),
    b: clampByte(a.b * (1 - ratio) + b.b * ratio),
  };
}

/**
 * 纯函数：从 RGBA 像素数组提取高颜值、防撞色的主题四色方案。
 * 适合动漫贴图 / 角色壁纸 / 风景照，保证配出的背景柔和高级、文字清晰可读。
 */
export function extractPaletteFromPixels(rgbaData) {
  if (!rgbaData || rgbaData.length < 4) return null;

  let sumR = 0;
  let sumG = 0;
  let sumB = 0;
  let count = 0;
  let darkCount = 0;

  // 按 12 个色相桶统计饱和度权重，找出最能代表图片气质的主色相
  const buckets = Array.from({ length: 12 }, () => ({ weight: 0, r: 0, g: 0, b: 0 }));

  const stride = Math.max(4, Math.floor(rgbaData.length / 4 / 360) * 4);
  for (let i = 0; i < rgbaData.length; i += stride) {
    const a = rgbaData[i + 3];
    if (a !== undefined && a < 90) continue;
    const r = rgbaData[i];
    const g = rgbaData[i + 1];
    const b = rgbaData[i + 2];
    sumR += r;
    sumG += g;
    sumB += b;
    count += 1;

    const luma = (r * 299 + g * 587 + b * 114) / 1000;
    if (luma < 92) darkCount += 1;

    const { h, s, l } = rgbToHsl(r, g, b);
    // 跳过极白、极黑、纯灰像素，聚焦真正有色彩倾向的区域
    if (s >= 0.16 && l >= 0.12 && l <= 0.92) {
      const idx = Math.floor(((h % 360) / 30)) % 12;
      const w = s * (1 - Math.abs(l - 0.55));
      buckets[idx].weight += w;
      buckets[idx].r += r * w;
      buckets[idx].g += g * w;
      buckets[idx].b += b * w;
    }
  }

  if (!count) return null;

  const avg = { r: sumR / count, g: sumG / count, b: sumB / count };
  let topBucket = null;
  for (const b of buckets) {
    if (b.weight > 0 && (!topBucket || b.weight > topBucket.weight)) {
      topBucket = b;
    }
  }

  const domRgb = topBucket
    ? { r: topBucket.r / topBucket.weight, g: topBucket.g / topBucket.weight, b: topBucket.b / topBucket.weight }
    : avg;
  const domHsl = rgbToHsl(domRgb.r, domRgb.g, domRgb.b);
  const darkImage = darkCount / count > 0.62;

  // 1) 生成全局背景色：亮图做治愈奶油浅色调；暗图做高级低饱和深夜底色
  let bgRgb;
  if (darkImage) {
    bgRgb = hslToRgb(domHsl.h, Math.min(0.32, Math.max(0.16, domHsl.s * 0.5)), 0.13);
  } else {
    const pastelBase = hslToRgb(domHsl.h, Math.min(0.68, Math.max(0.28, domHsl.s)), 0.68);
    bgRgb = mixRgb(pastelBase, { r: 255, g: 255, b: 255 }, 0.68);
  }
  const bgColor = normalizeHexColor(rgbToHex(bgRgb.r, bgRgb.g, bgRgb.b), "#FFEAF2");

  // 2) 生成按钮/强调色：饱和明快且在目标背景上有足够对比度
  const accentSat = Math.min(0.84, Math.max(0.52, domHsl.s || 0.62));
  const accentLight = darkImage ? 0.62 : 0.54;
  const accentRgb = hslToRgb(domHsl.h, accentSat, accentLight);
  const accentColor = normalizeHexColor(rgbToHex(accentRgb.r, accentRgb.g, accentRgb.b), "#FF5C93");

  // 3) 生成同色系配套卡片底色（可直接用于「同步配色到全部卡」）
  const cardRgb = darkImage
    ? hslToRgb(domHsl.h, Math.min(0.28, domHsl.s * 0.45), 0.2)
    : mixRgb(bgRgb, { r: 255, g: 255, b: 255 }, 0.42);
  const cardBg = normalizeHexColor(rgbToHex(cardRgb.r, cardRgb.g, cardRgb.b), "#FFFFFF");

  // 4) 生成第 4 个浅强调点缀色（适合画报卡/高亮卡）
  const softRgb = darkImage
    ? hslToRgb(domHsl.h, Math.min(0.36, domHsl.s * 0.55), 0.26)
    : mixRgb(accentRgb, { r: 255, g: 255, b: 255 }, 0.78);
  const softCardBg = normalizeHexColor(rgbToHex(softRgb.r, softRgb.g, softRgb.b), "#FFE4EF");

  return {
    bgColor,
    accentColor,
    cardBg,
    softCardBg,
    bgMode: "soft-gradient",
    isDark: isDarkColor(bgColor),
  };
}

/**
 * 在微信小程序端使用离屏 2D Canvas 采样本地图片并提取主题配色。
 * 任何环境不支持或读取异常时安全返回 null，绝不阻断主流程。
 */
export function extractPaletteFromImagePath(filePath) {
  return new Promise((resolve) => {
    if (!filePath) {
      resolve(null);
      return;
    }
    try {
      const creator =
        (typeof uni !== "undefined" && typeof uni.createOffscreenCanvas === "function" && uni.createOffscreenCanvas) ||
        (typeof wx !== "undefined" && typeof wx.createOffscreenCanvas === "function" && wx.createOffscreenCanvas);
      if (!creator) {
        resolve(null);
        return;
      }
      const size = 40;
      const canvas = creator({ type: "2d", width: size, height: size });
      if (!canvas || typeof canvas.getContext !== "function" || typeof canvas.createImage !== "function") {
        resolve(null);
        return;
      }
      const ctx = canvas.getContext("2d");
      const img = canvas.createImage();
      let settled = false;
      const done = (val) => {
        if (settled) return;
        settled = true;
        resolve(val);
      };
      const timer = setTimeout(() => done(null), 2200);
      img.onload = () => {
        clearTimeout(timer);
        try {
          ctx.clearRect(0, 0, size, size);
          ctx.drawImage(img, 0, 0, size, size);
          const imgData = ctx.getImageData(0, 0, size, size);
          done(extractPaletteFromPixels(imgData?.data));
        } catch (_) {
          done(null);
        }
      };
      img.onerror = () => {
        clearTimeout(timer);
        done(null);
      };
      img.src = filePath;
    } catch (_) {
      resolve(null);
    }
  });
}

export function hexBrightnessHint(hex) {
  const { r, g, b } = hexToRgb(normalizeHexColor(hex, "#FFFFFF"));
  return (r * 299 + g * 587 + b * 114) / 1000;
}
