/**
 * 图片上传、2x 尺寸压缩与读取优化工具。
 * - 所有新上传的图片直传阿里云 OSS（独立目录 cost-sharing/，通过后端 PostPolicy 签名，不经过业务服务器带宽与内存）。
 * - 上传前按业务槽位（slot）自动缩放到 2x 物理尺寸并压缩，避免上传数 MB 大图。
 * - 读取时对阿里云 OSS URL 自动拼接 x-oss-process 2x 缩放与 WebP 转码参数；
 *   对历史遗留的 cloud:// 文件 ID 保持兼容（16ms 批量合并 + 90 分钟双层缓存）。
 */
import api from "../api/costSharingApi.js";
import {
  buildOptimizedImageUrl,
  computeTarget2xDimensions,
  isAliyunOssUrl,
  registerOssImageHosts,
  resolveImageSlotSpec,
} from "./imageOptimize.js";

const CLOUD_CONFIG = {
  env: "prod-0gko48kec6190500",
  serviceName: "cost-sharing",
};

const TEMP_URL_CACHE_TTL_MS = 90 * 60 * 1000;
const DISK_CACHE_KEY = "app_cloud_img_url_cache_v1";
const DISK_CACHE_MAX_ENTRIES = 120;
const BATCH_CHUNK_SIZE = 45;
const COALESCE_DELAY_MS = 16;

const tempUrlCache = new Map();
const pendingTempUrlRequests = new Map();
let diskCacheLoaded = false;
let diskSaveTimer = null;

function hydrateDiskCache() {
  if (diskCacheLoaded) return;
  diskCacheLoaded = true;
  try {
    if (typeof uni === "undefined" || typeof uni.getStorageSync !== "function") return;
    const raw = uni.getStorageSync(DISK_CACHE_KEY);
    if (!raw) return;
    const parsed = typeof raw === "string" ? JSON.parse(raw) : raw;
    if (!parsed || typeof parsed !== "object") return;
    const now = Date.now();
    for (const [fileID, entry] of Object.entries(parsed)) {
      if (entry && entry.url && Number(entry.expiresAt) > now) {
        tempUrlCache.set(fileID, { url: entry.url, expiresAt: Number(entry.expiresAt) });
      }
    }
  } catch (_) {}
}

function schedulePersistDiskCache() {
  if (typeof uni === "undefined" || typeof uni.setStorageSync !== "function") return;
  if (diskSaveTimer) return;
  diskSaveTimer = setTimeout(() => {
    diskSaveTimer = null;
    try {
      const now = Date.now();
      const entries = [];
      for (const [k, v] of tempUrlCache.entries()) {
        if (v && v.url && v.expiresAt > now) {
          entries.push([k, v]);
        }
      }
      entries.sort((a, b) => b[1].expiresAt - a[1].expiresAt);
      const trimmed = Object.fromEntries(entries.slice(0, DISK_CACHE_MAX_ENTRIES));
      uni.setStorageSync(DISK_CACHE_KEY, JSON.stringify(trimmed));
    } catch (_) {}
  }, 400);
}

const EXT_TO_MIME = {
  jpg: "image/jpeg",
  jpeg: "image/jpeg",
  png: "image/png",
  webp: "image/webp",
  gif: "image/gif",
};

function extractFileNameAndMime(tempFilePath) {
  const cleanPath = String(tempFilePath || "").split("?")[0];
  const extMatch = cleanPath.match(/\.([a-zA-Z0-9]{2,5})$/);
  const ext = extMatch ? extMatch[1].toLowerCase() : "jpg";
  const safeExt = EXT_TO_MIME[ext] ? ext : "jpg";
  const contentType = EXT_TO_MIME[safeExt] || "image/jpeg";
  return { fileName: `img.${safeExt}`, contentType };
}

function registerPublicUrlHostIfCustom(publicUrl) {
  try {
    const match = String(publicUrl || "").match(/^https?:\/\/([^/?#]+)/i);
    const host = match ? match[1].toLowerCase() : "";
    if (host && !host.endsWith(".aliyuncs.com")) {
      registerOssImageHosts([host]);
    }
  } catch (_) {}
}

/**
 * 判断图片地址是否为本应用托管图片（历史 cloud:// 或阿里云 OSS cost-sharing/ 目录）。
 */
export const isManagedImageUrl = (urlOrId) => {
  const raw = String(urlOrId || "").trim();
  if (!raw) return false;
  if (raw.startsWith("cloud://")) return true;
  if (/^https?:\/\//i.test(raw)) {
    const base = raw.split("?")[0];
    return isAliyunOssUrl(base) || base.includes("/cost-sharing/");
  }
  return false;
};

/**
 * 直传图片到阿里云 OSS（通过后端 PostPolicy 签名，手机端直接上传到 OSS，0 占用服务器内存/带宽）。
 * 返回值保持 { fileID, url, cloudPath, objectKey }，与历史调用方完全兼容。
 */
export const uploadToCloud = async (tempFilePath, folder = "card-backgrounds", { policyFetcher = null } = {}) => {
  if (typeof uni !== "undefined" && typeof uni.showLoading === "function") {
    uni.showLoading({ title: "上传中..." });
  }
  try {
    const { fileName, contentType } = extractFileNameAndMime(tempFilePath);
    const fetchPolicy = typeof policyFetcher === "function" ? policyFetcher : api.oss.getPostPolicy;
    const policy = await fetchPolicy({ folder, fileName, contentType });
    if (!policy?.host || !policy?.objectKey || !policy?.policy || !policy?.signature) {
      throw new Error("获取图片上传签名失败，请稍后重试");
    }

    await new Promise((resolve, reject) => {
      uni.uploadFile({
        url: policy.host,
        filePath: tempFilePath,
        name: "file",
        formData: {
          key: policy.objectKey,
          policy: policy.policy,
          OSSAccessKeyId: policy.accessKeyId,
          signature: policy.signature,
          success_action_status: policy.successActionStatus || "200",
        },
        success: (res) => {
          if (res.statusCode === 200 || res.statusCode === 204) {
            resolve(res);
          } else {
            reject(new Error(`图片上传失败(${res.statusCode})`));
          }
        },
        fail: (err) => reject(err || new Error("图片直传 OSS 失败")),
      });
    });

    const publicUrl = policy.publicUrl || `${policy.host.replace(/\/+$/, "")}/${policy.objectKey}`;
    registerPublicUrlHostIfCustom(publicUrl);
    if (typeof uni !== "undefined" && typeof uni.hideLoading === "function") {
      uni.hideLoading();
    }
    return {
      fileID: publicUrl,
      url: publicUrl,
      cloudPath: policy.objectKey,
      objectKey: policy.objectKey,
    };
  } catch (err) {
    if (typeof uni !== "undefined" && typeof uni.hideLoading === "function") {
      uni.hideLoading();
    }
    console.error("上传到阿里云 OSS 失败:", err);
    if (typeof uni !== "undefined" && typeof uni.showToast === "function") {
      uni.showToast({ title: err?.message || "上传失败，请重试", icon: "none" });
    }
    throw err;
  }
};

/**
 * 批量获取云文件临时访问链接（单次最多 45 个，显著减少网络并发阻塞）
 * @param {string[]} fileIds
 * @returns {Promise<Map<string, string>>}
 */
export const getTempFileURLBatch = (fileIds = []) => {
  const unique = Array.from(
    new Set((fileIds || []).map((id) => String(id || "").trim()).filter((id) => id.startsWith("cloud://")))
  );
  if (!unique.length) return Promise.resolve(new Map());

  return new Promise((resolve) => {
    if (typeof wx === "undefined" || !wx.cloud?.getTempFileURL) {
      resolve(new Map());
      return;
    }
    const chunks = [];
    for (let i = 0; i < unique.length; i += BATCH_CHUNK_SIZE) {
      chunks.push(unique.slice(i, i + BATCH_CHUNK_SIZE));
    }
    const resultMap = new Map();
    Promise.all(
      chunks.map(
        (chunk) =>
          new Promise((resChunk) => {
            wx.cloud.getTempFileURL({
              fileList: chunk,
              success: (res) => {
                const list = Array.isArray(res?.fileList) ? res.fileList : [];
                for (let idx = 0; idx < list.length; idx++) {
                  const item = list[idx];
                  const fid = item?.fileID || chunk[idx];
                  if (fid && item?.tempFileURL) {
                    resultMap.set(fid, item.tempFileURL);
                  }
                }
                resChunk();
              },
              fail: (err) => {
                console.error("批量获取临时链接失败:", err);
                resChunk();
              },
            });
          })
      )
    ).then(() => resolve(resultMap));
  });
};

/**
 * 单个云文件临时访问链接（兼容历史调用）
 */
export const getTempFileURL = (fileID) => {
  return new Promise((resolve, reject) => {
    wx.cloud.getTempFileURL({
      fileList: [fileID],
      success: (res) => {
        if (res.fileList && res.fileList.length > 0 && res.fileList[0].tempFileURL) {
          resolve(res.fileList[0].tempFileURL);
        } else {
          reject(new Error("获取临时链接失败"));
        }
      },
      fail: (err) => {
        console.error("获取临时链接失败:", err);
        reject(err);
      },
    });
  });
};

/**
 * 删除已上传的图片（同时支持阿里云 OSS URL 与历史微信云存储 cloud://）
 */
export const deleteFromCloud = (fileIdOrUrl, { ossDeleter = null } = {}) => {
  const raw = String(fileIdOrUrl || "").trim();
  if (!raw) return Promise.resolve();

  if (raw.startsWith("cloud://")) {
    return new Promise((resolve) => {
      if (typeof wx === "undefined" || !wx.cloud?.deleteFile) {
        resolve();
        return;
      }
      wx.cloud.deleteFile({
        fileList: [raw],
        success: (res) => resolve(res),
        fail: (err) => {
          console.error("删除历史云文件失败:", err);
          resolve();
        },
      });
    });
  }

  if (isManagedImageUrl(raw)) {
    const cleanUrl = raw.split("?")[0];
    // 官方精品主题素材目录为只读共享资源，用户换图/删卡时绝不触发删除
    if (cleanUrl.includes("/official-themes/")) return Promise.resolve();
    const deleter = typeof ossDeleter === "function" ? ossDeleter : api.oss.deleteObject;
    return Promise.resolve(deleter(cleanUrl)).catch(() => {});
  }

  return Promise.resolve();
};

/**
 * 使用离屏 2D Canvas 将图片等比缩放到 2x 目标像素上限，降低上传体积与首屏流量。
 * 不支持离屏 Canvas 的环境自动回退原路径，不影响主流程。
 */
const isAlphaFormatPath = (filePath) => {
  const clean = String(filePath || "").split("?")[0].toLowerCase();
  return clean.endsWith(".png") || clean.endsWith(".webp");
};

export const MAX_GIF_UPLOAD_BYTES = 2 * 1024 * 1024;

export const isGifFormatPath = (filePath) => {
  const clean = String(filePath || "").split(/[?#]/)[0].toLowerCase();
  return clean.endsWith(".gif");
};

const getLocalFileSizeBytes = (filePath) =>
  new Promise((resolve) => {
    if (!filePath || typeof uni === "undefined") {
      resolve(0);
      return;
    }
    try {
      const fsm = typeof uni.getFileSystemManager === "function"
        ? uni.getFileSystemManager()
        : (typeof wx !== "undefined" && typeof wx.getFileSystemManager === "function"
            ? wx.getFileSystemManager()
            : null);
      if (fsm && typeof fsm.getFileInfo === "function") {
        fsm.getFileInfo({
          filePath,
          success: (res) => resolve(Number(res?.size || 0)),
          fail: () => resolve(0),
        });
        return;
      }
      if (typeof uni.getFileInfo === "function") {
        uni.getFileInfo({
          filePath,
          success: (res) => resolve(Number(res?.size || 0)),
          fail: () => resolve(0),
        });
        return;
      }
    } catch (_) {}
    resolve(0);
  });

export const validateGifSizeLimit = async (tempFilePath, maxBytes = MAX_GIF_UPLOAD_BYTES) => {
  if (!isGifFormatPath(tempFilePath)) return true;
  const size = await getLocalFileSizeBytes(tempFilePath);
  if (size > maxBytes) {
    const maxMb = Math.round((maxBytes / (1024 * 1024)) * 10) / 10;
    const msg = `动图不能超过 ${maxMb}MB，推荐使用轻巧表情包或微动图以保证首页流畅`;
    if (typeof uni !== "undefined" && typeof uni.showToast === "function") {
      uni.showToast({ title: msg, icon: "none", duration: 2600 });
    }
    const err = new Error(msg);
    err.code = "GIF_TOO_LARGE";
    throw err;
  }
  return true;
};

export const resizeImageTo2x = (tempFilePath, maxWidth = 720, maxHeight = 0, quality = 80, { preserveAlpha = false } = {}) => {
  return new Promise((resolve) => {
    if (!tempFilePath || typeof uni === "undefined" || typeof uni.getImageInfo !== "function") {
      resolve(tempFilePath);
      return;
    }
    const keepPng = Boolean(preserveAlpha || isAlphaFormatPath(tempFilePath));
    uni.getImageInfo({
      src: tempFilePath,
      success: (info) => {
        const target = computeTarget2xDimensions(info.width, info.height, maxWidth, maxHeight);
        if (!target.needResize) {
          resolve(tempFilePath);
          return;
        }
        const createCanvas =
          typeof uni.createOffscreenCanvas === "function"
            ? uni.createOffscreenCanvas
            : (typeof wx !== "undefined" && typeof wx.createOffscreenCanvas === "function"
                ? wx.createOffscreenCanvas
                : null);
        if (!createCanvas) {
          resolve(tempFilePath);
          return;
        }
        try {
          const canvas = createCanvas({ type: "2d", width: target.width, height: target.height });
          const ctx = canvas.getContext("2d");
          const img = canvas.createImage();
          img.onload = () => {
            try {
              ctx.clearRect(0, 0, target.width, target.height);
              ctx.drawImage(img, 0, 0, target.width, target.height);
              const exportFn = typeof wx !== "undefined" && typeof wx.canvasToTempFilePath === "function"
                ? wx.canvasToTempFilePath
                : uni.canvasToTempFilePath;
              if (typeof exportFn !== "function") {
                resolve(tempFilePath);
                return;
              }
              exportFn({
                canvas,
                destWidth: target.width,
                destHeight: target.height,
                fileType: keepPng ? "png" : "jpg",
                quality: Math.max(0.5, Math.min(0.95, quality / 100)),
                success: (res) => resolve(res?.tempFilePath || tempFilePath),
                fail: () => resolve(tempFilePath),
              });
            } catch (_) {
              resolve(tempFilePath);
            }
          };
          img.onerror = () => resolve(tempFilePath);
          img.src = tempFilePath;
        } catch (_) {
          resolve(tempFilePath);
        }
      },
      fail: () => resolve(tempFilePath),
    });
  });
};

/**
 * 压缩图片
 */
export const compressImage = (tempFilePath, quality = 65) => {
  return new Promise((resolve) => {
    if (typeof uni === "undefined" || typeof uni.compressImage !== "function") {
      resolve(tempFilePath);
      return;
    }
    uni.compressImage({
      src: tempFilePath,
      quality,
      success: (res) => resolve(res.tempFilePath || tempFilePath),
      fail: (err) => {
        console.error("压缩失败:", err);
        resolve(tempFilePath);
      },
    });
  });
};

/**
 * 上传图片到云存储（先按槽位 2x 等比缩放，再压缩上传）
 * @param {String} tempFilePath
 * @param {Object} options { folder, slot, maxWidth, maxHeight, quality, needCompress }
 */
export const uploadImageWithCompress = async (tempFilePath, options = {}) => {
  const {
    folder = "card-backgrounds",
    slot = "",
    maxWidth = 0,
    maxHeight = 0,
    quality = 0,
    needCompress = true,
    policyFetcher = null,
  } = options;

  // GIF 动图校验 ≤ 2MB 后跳过 Canvas 缩放与有损压缩，完整保留全部动画帧
  if (isGifFormatPath(tempFilePath)) {
    await validateGifSizeLimit(tempFilePath);
    return uploadToCloud(tempFilePath, folder, { policyFetcher });
  }

  const spec = slot || maxWidth
    ? resolveImageSlotSpec({ slot, width: maxWidth, height: maxHeight, quality })
    : { width: 1080, height: 1080, quality: quality || 72 };
  const finalQuality = quality > 0 ? quality : spec.quality;

  let finalPath = tempFilePath;
  const keepAlpha = isAlphaFormatPath(tempFilePath);
  if (needCompress) {
    finalPath = await resizeImageTo2x(finalPath, spec.width, spec.height, finalQuality, { preserveAlpha: keepAlpha });
    // PNG / WebP 透明贴纸跳过 uni.compressImage，避免被微信强制转为不透明 JPG 丢失透明底
    if (!keepAlpha) {
      finalPath = await compressImage(finalPath, finalQuality);
    }
  }
  return uploadToCloud(finalPath, folder, { policyFetcher });
};

// 16ms 并发请求合并器：把同一渲染帧内散落的 N 次 resolveCloudImageUrl 自动合并成 1 次批量 RPC
let coalesceQueue = [];
let coalesceTimer = null;

function flushCoalesceQueue() {
  coalesceTimer = null;
  const batch = coalesceQueue;
  coalesceQueue = [];
  if (!batch.length) return;

  const uniqueIds = Array.from(new Set(batch.map((item) => item.fileID)));
  getTempFileURLBatch(uniqueIds).then((urlMap) => {
    const now = Date.now();
    let changed = false;
    for (const id of uniqueIds) {
      const resolved = urlMap.get(id) || "";
      if (resolved) {
        tempUrlCache.set(id, { url: resolved, expiresAt: now + TEMP_URL_CACHE_TTL_MS });
        changed = true;
      }
      pendingTempUrlRequests.delete(id);
    }
    if (changed) schedulePersistDiskCache();
    for (const item of batch) {
      item.resolve(urlMap.get(item.fileID) || item.fileID);
    }
  });
}

function resolveRawCloudId(fileID) {
  hydrateDiskCache();
  const cached = tempUrlCache.get(fileID);
  if (cached && cached.expiresAt > Date.now() && cached.url) {
    return Promise.resolve(cached.url);
  }
  if (pendingTempUrlRequests.has(fileID)) {
    return pendingTempUrlRequests.get(fileID);
  }
  const req = new Promise((resolve) => {
    coalesceQueue.push({ fileID, resolve });
    if (!coalesceTimer) {
      coalesceTimer = setTimeout(flushCoalesceQueue, COALESCE_DELAY_MS);
    }
  });
  pendingTempUrlRequests.set(fileID, req);
  return req;
}

/**
 * 解析单张图片 URL（带 16ms 批量合并 + 内存/本地双层缓存 + 阿里云 OSS 2x WebP 优化）
 */
export const resolveCloudImageUrl = async (fileIdOrUrl, optimizeOptions = null) => {
  const raw = String(fileIdOrUrl || "").trim();
  if (!raw) return "";
  const resolved = raw.startsWith("cloud://") ? await resolveRawCloudId(raw) : raw;
  return optimizeOptions ? buildOptimizedImageUrl(resolved, optimizeOptions) : buildOptimizedImageUrl(resolved);
};

/**
 * 批量解析多张图片 URL（一次网络请求解析全部未命中缓存的 cloud://，杜绝并发阻塞）
 * @param {string[]} fileIds
 * @param {Object|null} optimizeOptions
 * @returns {Promise<Record<string, string>>}
 */
export const resolveCloudImageUrlsBatch = async (fileIds = [], optimizeOptions = null) => {
  hydrateDiskCache();
  const unique = Array.from(new Set((fileIds || []).map((id) => String(id || "").trim()).filter(Boolean)));
  const out = {};
  const missingCloudIds = [];
  const now = Date.now();

  for (const id of unique) {
    if (!id.startsWith("cloud://")) {
      out[id] = optimizeOptions ? buildOptimizedImageUrl(id, optimizeOptions) : buildOptimizedImageUrl(id);
      continue;
    }
    const cached = tempUrlCache.get(id);
    if (cached && cached.expiresAt > now && cached.url) {
      out[id] = optimizeOptions ? buildOptimizedImageUrl(cached.url, optimizeOptions) : buildOptimizedImageUrl(cached.url);
    } else {
      missingCloudIds.push(id);
    }
  }

  if (missingCloudIds.length) {
    const urlMap = await getTempFileURLBatch(missingCloudIds);
    let changed = false;
    for (const id of missingCloudIds) {
      const url = urlMap.get(id);
      if (url) {
        tempUrlCache.set(id, { url, expiresAt: Date.now() + TEMP_URL_CACHE_TTL_MS });
        changed = true;
        out[id] = optimizeOptions ? buildOptimizedImageUrl(url, optimizeOptions) : buildOptimizedImageUrl(url);
      } else {
        out[id] = id;
      }
    }
    if (changed) schedulePersistDiskCache();
  }

  return out;
};

/**
 * 选择卡片封面图并可选进入裁剪页
 */
export const chooseCardBackground = ({
  cardType = "",
  cropWidth = 600,
  cropHeight = 400,
  onDirectSelected = null,
} = {}) => {
  uni.chooseImage({
    count: 1,
    sourceType: ["album"],
    // 同时开放 original 与 compressed，确保用户在相册勾选原图上传 GIF 动图时不被系统压成静态 JPG
    sizeType: ["original", "compressed"],
    success: async (res) => {
      const tempFilePath = res?.tempFilePaths?.[0];
      if (!tempFilePath) return;
      // GIF 动图不可走 Canvas 裁剪（否则只剩首帧），先校验 <= 2MB 后直接保留动效上传
      if (isGifFormatPath(tempFilePath)) {
        try {
          await validateGifSizeLimit(tempFilePath);
        } catch (_) {
          return;
        }
        if (typeof onDirectSelected === "function") {
          onDirectSelected(tempFilePath, cardType);
        }
        return;
      }
      uni.showModal({
        title: "图片处理",
        content: "是否要裁剪图片？",
        success: (modalRes) => {
          if (modalRes.confirm) {
            uni.navigateTo({
              url: `/subpackages/manage/imageCrop/index?imagePath=${encodeURIComponent(
                tempFilePath
              )}&cardType=${encodeURIComponent(String(cardType))}&width=${cropWidth}&height=${cropHeight}`,
              fail: () => {
                if (typeof onDirectSelected === "function") {
                  onDirectSelected(tempFilePath, cardType);
                }
              },
            });
          } else if (typeof onDirectSelected === "function") {
            onDirectSelected(tempFilePath, cardType);
          }
        },
      });
    },
    fail: (err) => {
      if (err?.errMsg && err.errMsg.includes("cancel")) return;
      console.error("选择图片失败", err);
      uni.showToast({ title: "选择图片失败", icon: "none" });
    },
  });
};

export { buildOptimizedImageUrl };
