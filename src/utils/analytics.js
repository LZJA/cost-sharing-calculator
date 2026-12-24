import api from "../api/costSharingApi.js";

const FORBIDDEN_KEYS = new Set([
  "text",
  "rawinput",
  "note",
  "title",
  "transcript",
  "openid",
  "token",
  "password",
  "secret",
]);

const MAX_BATCH = 10;
const FLUSH_DELAY_MS = 4000;

let sessionId = createSessionId();
let queue = [];
let flushTimer = null;
let flushing = false;
let clientVersionCache = "";
let visitedPagesInSession = new Set();

function createSessionId() {
  return `s_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 8)}`;
}

function resolveClientVersion() {
  if (clientVersionCache) return clientVersionCache;
  try {
    const info = typeof wx !== "undefined" && typeof wx.getAccountInfoSync === "function"
      ? wx.getAccountInfoSync()
      : null;
    clientVersionCache = info?.miniProgram?.version || info?.miniProgram?.envVersion || "dev";
  } catch (_) {
    clientVersionCache = "unknown";
  }
  return clientVersionCache;
}

export function sanitizeAnalyticsProps(rawProps) {
  if (!rawProps || typeof rawProps !== "object") return undefined;
  const clean = {};
  let count = 0;
  for (const [k, v] of Object.entries(rawProps)) {
    if (count >= 12) break;
    if (!k || k.length > 32) continue;
    if (FORBIDDEN_KEYS.has(k.toLowerCase())) continue;
    if (v === undefined || v === null) continue;
    if (typeof v === "string") {
      clean[k] = v.length > 64 ? v.slice(0, 64) : v;
      count++;
    } else if (typeof v === "number" || typeof v === "boolean") {
      clean[k] = v;
      count++;
    }
  }
  return count > 0 ? clean : undefined;
}

export function trackEvent(eventName, { page = "", bookId = null, props = null, immediate = false } = {}) {
  if (!eventName || typeof eventName !== "string") return;
  try {
    const cleanName = eventName.trim();
    const cleanPage = page || "";
    // 同一会话内每个页面最多上报 1 次 page_view，避免来回切 Tab 刷屏
    if (cleanName === "page_view") {
      const pageKey = cleanPage.trim() || "_default";
      if (visitedPagesInSession.has(pageKey)) return;
      visitedPagesInSession.add(pageKey);
    }
    queue.push({
      eventName: cleanName,
      sessionId,
      page: cleanPage,
      bookId: bookId != null && Number.isFinite(Number(bookId)) ? Number(bookId) : null,
      props: sanitizeAnalyticsProps(props),
      clientVersion: resolveClientVersion(),
    });
    if (queue.length > 60) {
      queue = queue.slice(-50);
    }
    if (immediate || queue.length >= MAX_BATCH) {
      flushAnalytics();
    } else if (!flushTimer) {
      flushTimer = setTimeout(() => {
        flushTimer = null;
        flushAnalytics();
      }, FLUSH_DELAY_MS);
    }
  } catch (_) {}
}

export function trackAppOpen(scene = null) {
  sessionId = createSessionId();
  visitedPagesInSession = new Set();
  const props = {};
  if (scene != null && scene !== "") props.scene = Number(scene) || String(scene);
  trackEvent("app_open", { page: "app", props });
}

export async function flushAnalytics() {
  if (flushing || !queue.length) return;
  if (flushTimer) {
    clearTimeout(flushTimer);
    flushTimer = null;
  }
  if (!api?.analytics?.sendEvents) {
    queue = [];
    return;
  }
  const batch = queue.splice(0, 30);
  flushing = true;
  try {
    await api.analytics.sendEvents(batch);
  } catch (_) {
    // 埋点静默失败，绝不干扰业务或无限重试
  } finally {
    flushing = false;
    if (queue.length >= MAX_BATCH) {
      flushAnalytics();
    }
  }
}

export function _resetAnalyticsForTest() {
  queue = [];
  if (flushTimer) {
    clearTimeout(flushTimer);
    flushTimer = null;
  }
  flushing = false;
  sessionId = createSessionId();
  visitedPagesInSession = new Set();
}
