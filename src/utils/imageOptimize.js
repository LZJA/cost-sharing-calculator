/**
 * 统一图片尺寸（2x 物理像素）、阿里云 OSS x-oss-process 转 WebP、以及非阻塞批处理配置。
 * 既支持当前微信云存储（上传前精确 2x 缩放压缩 + 合并批拉临时链接 + 本地持久缓存），
 * 也原生支持阿里云 OSS 图片处理参数（x-oss-process=image/resize,...,format,webp/quality,q_80）。
 */

export const IMAGE_SLOT_PRESETS = {
  // 首页 12 列 Bento 卡片（以 375pt 逻辑屏宽 × 2x 物理像素计算，足够清晰且体积最小）
  "home-span-3": { width: 360, height: 360, quality: 78, mode: "fill" },
  "home-span-4": { width: 460, height: 360, quality: 78, mode: "fill" },
  "home-span-6": { width: 680, height: 380, quality: 80, mode: "fill" },
  "home-span-6x2": { width: 680, height: 740, quality: 82, mode: "fill" },
  "home-span-12": { width: 1080, height: 420, quality: 82, mode: "fill" },
  "home-span-12x2": { width: 1080, height: 780, quality: 82, mode: "fill" },
  "home-sticker": { width: 520, height: 520, quality: 80, mode: "lfit" },

  // 全站其他场景 2x 规格
  avatar: { width: 240, height: 240, quality: 78, mode: "fill" },
  "book-cover": { width: 1080, height: 540, quality: 80, mode: "fill" },
  "wallet-cover": { width: 1080, height: 540, quality: 80, mode: "fill" },
  "calc-cover": { width: 1080, height: 600, quality: 80, mode: "fill" },
};

const DEFAULT_OSS_HOST_PATTERNS = [
  /\.aliyuncs\.com$/i,
  /^image\.higheq\.top$/i,
];

let customOssHosts = [];

/**
 * 可选注册自定义阿里云 OSS 绑定域名（例如 img.yourdomain.com）
 */
export function registerOssImageHosts(hosts = []) {
  if (!Array.isArray(hosts)) return;
  customOssHosts = hosts
    .map((h) => String(h || "").trim().toLowerCase())
    .filter(Boolean);
}

export function getHomeCardImageSlot(spanKey = "span-6", isSticker = false) {
  if (isSticker) return "home-sticker";
  const key = `home-${String(spanKey || "span-6")}`;
  return IMAGE_SLOT_PRESETS[key] ? key : "home-span-6";
}

export function resolveImageSlotSpec(slotOrOptions = {}) {
  if (typeof slotOrOptions === "string") {
    return IMAGE_SLOT_PRESETS[slotOrOptions] || IMAGE_SLOT_PRESETS["home-span-6"];
  }
  const opts = slotOrOptions && typeof slotOrOptions === "object" ? slotOrOptions : {};
  const preset = opts.slot && IMAGE_SLOT_PRESETS[opts.slot] ? IMAGE_SLOT_PRESETS[opts.slot] : null;
  const width = Math.max(80, Math.min(2000, Math.round(Number(opts.width || preset?.width || 720))));
  const height = opts.height || preset?.height
    ? Math.max(80, Math.min(2000, Math.round(Number(opts.height || preset?.height))))
    : 0;
  const quality = Math.max(40, Math.min(95, Math.round(Number(opts.quality || preset?.quality || 80))));
  const mode = opts.mode || preset?.mode || "lfit";
  return { width, height, quality, mode };
}

function extractUrlHost(url) {
  const m = String(url || "").match(/^https?:\/\/([^/?#]+)/i);
  if (!m) return "";
  return m[1].split(":")[0].toLowerCase();
}

export function isAliyunOssUrl(url) {
  const raw = String(url || "").trim();
  if (!/^https?:\/\//i.test(raw)) return false;
  const host = extractUrlHost(raw);
  if (!host) return false;
  if (DEFAULT_OSS_HOST_PATTERNS.some((re) => re.test(host))) return true;
  if (customOssHosts.includes(host)) return true;
  return false;
}

export function isGifImageUrl(url) {
  const clean = String(url || "").trim().split(/[?#]/)[0].toLowerCase();
  return clean.endsWith(".gif");
}

/**
 * 为阿里云 OSS 图片链接追加 2x 尺寸缩放 + 自动旋转 + 转 WebP + 质量压缩参数。
 * - 自动跳过本地临时路径、data URI、cloud:// 未解析 ID、GIF 动图、非 OSS 签名链接及已包含 x-oss-process 的链接。
 * - 传 forceOssProcess: true 可用于已绑定独立 CDN 域名的阿里云 OSS。
 */
export function buildOptimizedImageUrl(url, options = {}) {
  const raw = String(url || "").trim();
  if (!raw || !/^https?:\/\//i.test(raw)) return raw;
  if (/[?&]x-oss-process=/i.test(raw)) return raw;
  // GIF 动图原样返回，避免 OSS 静态缩放/转 WebP 丢失动画帧
  if (isGifImageUrl(raw)) return raw;

  const opts = typeof options === "string" ? { slot: options } : (options || {});
  const shouldApplyOss = Boolean(opts.forceOssProcess) || isAliyunOssUrl(raw);
  if (!shouldApplyOss) return raw;

  const spec = resolveImageSlotSpec(opts);
  const fitMode = spec.mode === "fill" && spec.height > 0 ? "m_fill" : "m_lfit";
  const resizeParts = ["image/resize", fitMode, `w_${spec.width}`];
  if (spec.height > 0 && fitMode === "m_fill") {
    resizeParts.push(`h_${spec.height}`);
  }
  resizeParts.push("limit_1");

  const format = opts.format === "jpg" || opts.format === "png" ? opts.format : "webp";
  const processExpr = `${resizeParts.join(",")}/auto-orient,1/format,${format}/quality,q_${spec.quality}`;

  const [basePart, hashPart] = raw.split("#");
  const joiner = basePart.includes("?") ? "&" : "?";
  const next = `${basePart}${joiner}x-oss-process=${processExpr}`;
  return hashPart !== undefined ? `${next}#${hashPart}` : next;
}

/**
 * 计算图片等比缩放至 2x 上限内的目标像素宽高（绝不放大原图）。
 */
export function computeTarget2xDimensions(srcW, srcH, maxW, maxH = 0) {
  const w = Number(srcW || 0);
  const h = Number(srcH || 0);
  if (!Number.isFinite(w) || !Number.isFinite(h) || w <= 0 || h <= 0) {
    return { width: Math.round(maxW || 720), height: Math.round(maxH || maxW || 720), needResize: false };
  }
  const limW = Math.max(80, Number(maxW || w));
  const limH = maxH > 0 ? Math.max(80, Number(maxH)) : limW * 2;
  const ratio = Math.min(1, limW / w, limH / h);
  if (ratio >= 0.96) {
    return { width: Math.round(w), height: Math.round(h), needResize: false };
  }
  return {
    width: Math.max(1, Math.round(w * ratio)),
    height: Math.max(1, Math.round(h * ratio)),
    needResize: true,
  };
}
