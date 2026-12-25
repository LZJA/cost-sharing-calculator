import { computed, ref } from "vue";
import { setClientEnvAccountWhitelist } from "./clientEnv.js";
import { MAX_SAVED_CUSTOM_THEMES } from "./theme.js";

const PENDING_REFERRAL_KEY = "cost_sharing_pending_referral_v1";
const REFERRAL_WELCOME_KEY = "cost_sharing_referral_welcome_v1";
const CACHED_ACCOUNT_ID_KEY = "cost_sharing_account_id_v1";
const ENTITLEMENTS_CACHE_KEY = "cost_sharing_theme_entitlements_v1";
const LAST_SEEN_INVITED_KEY = "cost_sharing_last_seen_invited_v1";

const PENDING_REFERRAL_TTL_MS = 15 * 60 * 1000;
const SYNC_THROTTLE_MS = 10 * 1000;

export const DEFAULT_FREE_THEME_SLOTS = 3;

export const DEFAULT_FREE_OFFICIAL_PACK_KEYS = new Set([
  "official-ink-jiangnan",
  "official-sunlit-meadow",
  "official-strawberry-bunny",
  "official-cream-cloud-sheep",
  "official-obsidian-cyber-cat",
]);

function safeGetStorage(key) {
  try {
    if (typeof uni !== "undefined" && typeof uni.getStorageSync === "function") {
      return uni.getStorageSync(key);
    }
  } catch (_) {}
  return "";
}

function safeSetStorage(key, val) {
  try {
    if (typeof uni !== "undefined" && typeof uni.setStorageSync === "function") {
      uni.setStorageSync(key, val);
    }
  } catch (_) {}
}

function safeRemoveStorage(key) {
  try {
    if (typeof uni !== "undefined" && typeof uni.removeStorageSync === "function") {
      uni.removeStorageSync(key);
    }
  } catch (_) {}
}

export function getCachedAccountId() {
  const raw = safeGetStorage(CACHED_ACCOUNT_ID_KEY);
  const num = Number(raw);
  return Number.isFinite(num) && num > 0 ? Math.floor(num) : null;
}

export function setCachedAccountId(accountId) {
  const num = Number(accountId);
  if (Number.isFinite(num) && num > 0) {
    safeSetStorage(CACHED_ACCOUNT_ID_KEY, String(Math.floor(num)));
  }
}

/**
 * 捕获小程序冷启动/热启动路径参数中的邀请信息（支持 ?inviter=1&scene=theme&pack=official-xxx）
 */
export function captureReferralFromQuery(query = null) {
  if (!query || typeof query !== "object") return null;
  const rawInviter = query.inviter ?? query.inviterId ?? query.ref;
  const inviterId = Number(rawInviter);
  const rawPack = String(query.pack || query.packKey || "").trim().toLowerCase();
  const packKey = /^[a-z0-9][a-z0-9_-]{1,62}$/.test(rawPack) ? rawPack : "";
  const rawScene = String(query.scene || query.inviteScene || "").trim().toLowerCase();
  const scene = ["theme", "book", "calculator", "share"].includes(rawScene)
    ? rawScene
    : (packKey ? "theme" : "share");

  if (!Number.isFinite(inviterId) || inviterId <= 0) {
    return null;
  }
  const payload = {
    inviterId: Math.floor(inviterId),
    scene,
    packKey,
    ts: Date.now(),
  };
  safeSetStorage(PENDING_REFERRAL_KEY, JSON.stringify(payload));
  return payload;
}

export function getPendingReferral() {
  const raw = safeGetStorage(PENDING_REFERRAL_KEY);
  if (!raw) return null;
  try {
    const parsed = typeof raw === "string" ? JSON.parse(raw) : raw;
    if (!parsed || typeof parsed !== "object") return null;
    const inviterId = Number(parsed.inviterId);
    const ts = Number(parsed.ts || 0);
    if (!Number.isFinite(inviterId) || inviterId <= 0) return null;
    if (ts > 0 && Date.now() - ts > PENDING_REFERRAL_TTL_MS) {
      safeRemoveStorage(PENDING_REFERRAL_KEY);
      return null;
    }
    return {
      inviterId: Math.floor(inviterId),
      scene: String(parsed.scene || "share"),
      packKey: String(parsed.packKey || ""),
      ts,
    };
  } catch (_) {
    return null;
  }
}

export function clearPendingReferral() {
  safeRemoveStorage(PENDING_REFERRAL_KEY);
}

/**
 * 登录返回新用户获赠邀请礼券时暂存欢迎提示，供首页弹出「好友送你同款装扮」卡片
 */
export function saveReferralWelcome(welcome = null) {
  if (!welcome || !welcome.rewarded) return;
  safeSetStorage(
    REFERRAL_WELCOME_KEY,
    JSON.stringify({
      rewarded: true,
      inviterName: String(welcome.inviterName || "好友"),
      ticketsGranted: Number(welcome.ticketsGranted || 1),
      packKey: String(welcome.packKey || ""),
      scene: String(welcome.scene || "share"),
      ts: Date.now(),
    })
  );
}

export function consumeReferralWelcome() {
  const raw = safeGetStorage(REFERRAL_WELCOME_KEY);
  if (!raw) return null;
  safeRemoveStorage(REFERRAL_WELCOME_KEY);
  try {
    const parsed = typeof raw === "string" ? JSON.parse(raw) : raw;
    if (!parsed?.rewarded) return null;
    if (parsed.ts && Date.now() - Number(parsed.ts) > PENDING_REFERRAL_TTL_MS) return null;
    return parsed;
  } catch (_) {
    return null;
  }
}

/**
 * 为任意微信转发路径自动附带 inviter / scene / pack 参数，保证免限白名单与普通用户均可正常送好友装扮券
 */
export function buildInviteSharePath(basePath = "/pages/overview/index", options = {}) {
  const path = String(basePath || "/pages/overview/index");
  const accountId = options.inviterId || getCachedAccountId();
  const params = [];
  if (accountId) {
    params.push(`inviter=${encodeURIComponent(String(accountId))}`);
  }
  if (options.scene) {
    params.push(`scene=${encodeURIComponent(String(options.scene))}`);
  }
  if (options.packKey) {
    params.push(`pack=${encodeURIComponent(String(options.packKey))}`);
  }
  if (!params.length) return path;
  return `${path}${path.includes("?") ? "&" : "?"}${params.join("&")}`;
}

// ==================== 全局响应式主题权益 Store ====================

function normalizeEntitlements(raw) {
  const obj = raw && typeof raw === "object" ? raw : {};
  const unlimited = Boolean(obj.unlimited);
  const gateEnabled = obj.gateEnabled !== false;
  const freeSlots = Number.isFinite(Number(obj.freeSlots)) ? Math.max(1, Number(obj.freeSlots)) : DEFAULT_FREE_THEME_SLOTS;
  const extraSlots = Number.isFinite(Number(obj.extraSlots)) ? Math.max(0, Number(obj.extraSlots)) : 0;
  const capSlots = Number.isFinite(Number(obj.capSlots)) ? Math.max(freeSlots, Number(obj.capSlots)) : MAX_SAVED_CUSTOM_THEMES;
  const maxSlots = Number.isFinite(Number(obj.maxSlots))
    ? Math.max(freeSlots, Math.min(capSlots, Number(obj.maxSlots)))
    : (unlimited || !gateEnabled ? capSlots : Math.min(capSlots, freeSlots + extraSlots));
  const tickets = Number.isFinite(Number(obj.tickets)) ? Math.max(0, Number(obj.tickets)) : 0;
  const invitedCount = Number.isFinite(Number(obj.invitedCount)) ? Math.max(0, Number(obj.invitedCount)) : 0;
  const unlockedPackKeys = Array.isArray(obj.unlockedPackKeys)
    ? obj.unlockedPackKeys.map((k) => String(k || "").trim().toLowerCase()).filter(Boolean)
    : [];
  const invitedByName = obj.invitedByName ? String(obj.invitedByName) : "";
  return {
    unlimited,
    gateEnabled,
    freeSlots,
    extraSlots,
    maxSlots,
    capSlots,
    tickets,
    invitedCount,
    unlockedPackKeys,
    invitedByName,
    loaded: Boolean(obj.loaded),
  };
}

const entitlementsRef = ref(
  (() => {
    const cached = safeGetStorage(ENTITLEMENTS_CACHE_KEY);
    if (cached) {
      try {
        const parsed = typeof cached === "string" ? JSON.parse(cached) : cached;
        return normalizeEntitlements({ ...parsed, loaded: false });
      } catch (_) {}
    }
    return normalizeEntitlements({});
  })()
);

let lastSyncMs = 0;
let inFlightSync = null;

export function hydrateThemeEntitlements(data, { persist = true } = {}) {
  if (!data || typeof data !== "object") return entitlementsRef.value;
  const next = normalizeEntitlements({ ...data, loaded: true });
  entitlementsRef.value = next;
  setClientEnvAccountWhitelist(next.unlimited);
  if (persist) {
    safeSetStorage(ENTITLEMENTS_CACHE_KEY, JSON.stringify(next));
  }
  return next;
}

export function resetThemeEntitlementsState() {
  entitlementsRef.value = normalizeEntitlements({});
  setClientEnvAccountWhitelist(false);
  lastSyncMs = 0;
  inFlightSync = null;
}

export async function syncThemeEntitlements(fetcher, { force = false } = {}) {
  if (typeof fetcher !== "function") return entitlementsRef.value;
  const now = Date.now();
  if (!force && lastSyncMs > 0 && now - lastSyncMs < SYNC_THROTTLE_MS) {
    return entitlementsRef.value;
  }
  if (inFlightSync) return inFlightSync;
  inFlightSync = (async () => {
    try {
      const data = await fetcher();
      if (data && typeof data === "object") {
        hydrateThemeEntitlements(data, { persist: true });
        lastSyncMs = Date.now();
      }
    } catch (_) {} finally {
      inFlightSync = null;
    }
    return entitlementsRef.value;
  })();
  return inFlightSync;
}

/**
 * 判断某个精品主题包对当前用户是否已解锁（免费/白名单/活动总闸关闭/已用券永久解锁均返回 true）
 */
export function isOfficialPackUnlocked(packOrKey, ent = entitlementsRef.value) {
  const e = ent || entitlementsRef.value;
  if (e.unlimited || !e.gateEnabled) return true;
  if (!packOrKey) return true;
  const key = typeof packOrKey === "string"
    ? packOrKey.trim().toLowerCase()
    : String(packOrKey.key || "").trim().toLowerCase();
  const mode = typeof packOrKey === "object" && packOrKey.unlockMode
    ? String(packOrKey.unlockMode).trim().toUpperCase()
    : (DEFAULT_FREE_OFFICIAL_PACK_KEYS.has(key) ? "FREE" : "TICKET");
  if (mode !== "TICKET") return true;
  return Array.isArray(e.unlockedPackKeys) && e.unlockedPackKeys.includes(key);
}

/**
 * 检测邀请人是否有新好友成功加入（用于回访时弹一次喜报提示）
 */
export function consumeNewInviteArrivalDelta(ent = entitlementsRef.value) {
  const cur = Number(ent?.invitedCount || 0);
  const rawPrev = safeGetStorage(LAST_SEEN_INVITED_KEY);
  if (rawPrev === "" || rawPrev === null || rawPrev === undefined) {
    safeSetStorage(LAST_SEEN_INVITED_KEY, String(cur));
    return 0;
  }
  const prev = Number(rawPrev);
  if (Number.isFinite(prev) && cur > prev) {
    safeSetStorage(LAST_SEEN_INVITED_KEY, String(cur));
    return cur - prev;
  }
  if (!Number.isFinite(prev) || cur < prev) {
    safeSetStorage(LAST_SEEN_INVITED_KEY, String(cur));
  }
  return 0;
}

export function useThemeEntitlements() {
  const entitlements = computed(() => entitlementsRef.value);
  const unlockedKeySet = computed(() => new Set(entitlementsRef.value.unlockedPackKeys || []));
  const checkPackUnlocked = (packOrKey) => {
    const e = entitlementsRef.value;
    if (e.unlimited || !e.gateEnabled) return true;
    if (!packOrKey) return true;
    const key = typeof packOrKey === "string"
      ? packOrKey.trim().toLowerCase()
      : String(packOrKey.key || "").trim().toLowerCase();
    const mode = typeof packOrKey === "object" && packOrKey.unlockMode
      ? String(packOrKey.unlockMode).trim().toUpperCase()
      : (DEFAULT_FREE_OFFICIAL_PACK_KEYS.has(key) ? "FREE" : "TICKET");
    if (mode !== "TICKET") return true;
    return unlockedKeySet.value.has(key);
  };
  return {
    entitlements,
    checkPackUnlocked,
    syncThemeEntitlements,
    hydrateThemeEntitlements,
  };
}
