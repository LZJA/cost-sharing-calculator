import { computed, ref } from "vue";

export const EXPECTED_MP_APP_ID = "wx443fb670b28db0aa";

export const REAL_WECHAT_PLATFORMS = new Set([
  "ios",
  "android",
  "ohos",
  "mac",
  "windows",
]);

const MOBILE_PLATFORMS = new Set(["ios", "android", "ohos"]);

/**
 * 微信官方非真实交互/爬虫场景值：
 * - 1129: 微信搜索爬虫访问
 * - 1154: 朋友圈内打开“单页模式”（预览沙箱，不可正常交互）
 */
export const BLOCKED_WECHAT_SCENES = new Set([1129, 1154]);

const BLOCKED_API_CATEGORIES = new Set(["browseonly"]);

const SUSPICIOUS_DEVICE_PATTERN =
  /(?:devtools|simulator|emulator|sandbox|headless|virtual|vbox|vmware|qemu|genymotion|goldfish|ranchu|android\s*sdk|sdk_gphone|aosp|generic|bot|spider|crawler|automated|monkey|testdevice)/i;

const SUSPICIOUS_SYSTEM_PATTERN =
  /(?:devtools|sandbox|emulator|simulator|headless|bot|crawler)/i;

const SUSPICIOUS_UA_PATTERN =
  /(?:headless|phantom|puppeteer|playwright|selenium|webdriver|bot|spider|crawler|curl|wget|python-requests|httpclient)/i;

const ANDROID_EMULATOR_ABIS = new Set(["x86", "x86_64", "i386"]);

let cachedLaunchOptions = null;
// 仅保存在内存中的服务端白名单标识（theme_unlimited=true），不从本地缓存读取，防止伪造或切号串权
let accountWhitelisted = false;

function safeCall(fn) {
  try {
    return typeof fn === "function" ? fn() : null;
  } catch (_) {
    return null;
  }
}

function normalizeOptions(raw) {
  if (!raw || typeof raw !== "object") return null;
  return {
    scene: raw.scene,
    apiCategory: raw.apiCategory,
  };
}

/**
 * 采集当前运行时的微信环境快照（支持单元测试注入 mock）。
 */
export function collectRuntimeSnapshot(overrides = {}) {
  const globalObj =
    overrides.globalObj !== undefined
      ? overrides.globalObj
      : typeof globalThis !== "undefined"
        ? globalThis
        : {};
  const wxObj =
    overrides.wx !== undefined
      ? overrides.wx
      : typeof wx !== "undefined"
        ? wx
        : null;
  const navigatorObj =
    overrides.navigator !== undefined
      ? overrides.navigator
      : globalObj?.navigator || (typeof navigator !== "undefined" ? navigator : null);

  let legacySystemInfo = null;
  const getLegacySystemInfo = () => {
    if (legacySystemInfo !== null) return legacySystemInfo;
    legacySystemInfo = safeCall(() => wxObj?.getSystemInfoSync?.()) || undefined;
    return legacySystemInfo;
  };

  const accountInfo =
    overrides.accountInfo !== undefined
      ? overrides.accountInfo
      : safeCall(() => wxObj?.getAccountInfoSync?.());

  const appBaseInfo =
    overrides.appBaseInfo !== undefined
      ? overrides.appBaseInfo
      : safeCall(() => wxObj?.getAppBaseInfo?.()) || getLegacySystemInfo() || null;

  const deviceInfo =
    overrides.deviceInfo !== undefined
      ? overrides.deviceInfo
      : safeCall(() => wxObj?.getDeviceInfo?.()) || getLegacySystemInfo() || null;

  const windowInfo =
    overrides.windowInfo !== undefined
      ? overrides.windowInfo
      : safeCall(() => wxObj?.getWindowInfo?.()) || getLegacySystemInfo() || null;

  const liveEnterOptions = safeCall(() => wxObj?.getEnterOptionsSync?.());
  const enterOptions =
    overrides.enterOptions !== undefined
      ? overrides.enterOptions
      : normalizeOptions(cachedLaunchOptions) ||
        liveEnterOptions ||
        safeCall(() => wxObj?.getLaunchOptionsSync?.()) ||
        null;

  return {
    globalObj,
    wxObj,
    navigatorObj,
    accountInfo,
    appBaseInfo,
    deviceInfo,
    windowInfo,
    enterOptions,
  };
}

/**
 * 综合判断当前进入的是否为“真实微信客户端中的正式版真人用户”。
 *
 * 拦截范围：
 * 1. 非微信宿主（H5/Node/第三方容器/游客 AppID/缺失 wx 核心 API）
 * 2. 自动化驱动与爬虫（WebDriver、miniprogram-automator、爬虫 UA）
 * 3. 非正式版环境（develop 开发版、trial 体验版/审核沙箱）
 * 4. 模拟器/沙箱/异常设备（devtools、linux、Android x86 模拟器、虚拟机/沙箱机型、0 尺寸无头视口）
 * 5. 微信爬虫与单页沙箱场景（scene=1129 微信爬虫、scene=1154 朋友圈单页、apiCategory=browseOnly、缺失场景值）
 */
export function evaluateRealWeChatUser(overrides = {}) {
  const {
    globalObj,
    wxObj,
    navigatorObj,
    accountInfo,
    appBaseInfo,
    deviceInfo,
    windowInfo,
    enterOptions,
  } = collectRuntimeSnapshot(overrides);

  const envVersion = String(accountInfo?.miniProgram?.envVersion || "")
    .trim()
    .toLowerCase();
  const appId = String(accountInfo?.miniProgram?.appId || "").trim();
  const platform = String(deviceInfo?.platform || "")
    .trim()
    .toLowerCase();
  const hostEnv = String(appBaseInfo?.host?.env || "")
    .trim()
    .toLowerCase();
  const sceneNum = Number(enterOptions?.scene);
  const scene = Number.isFinite(sceneNum) && sceneNum > 0 ? Math.floor(sceneNum) : 0;

  const makeResult = (isRealUser, reason) => ({
    isRealUser,
    reason,
    envVersion,
    appId,
    platform,
    hostEnv,
    scene,
  });

  // 0. 服务端白名单账号（theme_unlimited=true）允许在体验版/开发版自测完整功能
  const isWhitelisted =
    overrides.accountWhitelisted !== undefined
      ? Boolean(overrides.accountWhitelisted)
      : accountWhitelisted;
  if (isWhitelisted) {
    return makeResult(true, "whitelist_account");
  }

  // 1. 自动化测试 / WebDriver / 无头浏览器特征
  if (navigatorObj?.webdriver === true) {
    return makeResult(false, "webdriver");
  }
  if (
    globalObj?.__wxAutomator ||
    globalObj?.__uniAutomator ||
    wxObj?.automator
  ) {
    return makeResult(false, "automator");
  }
  if (
    typeof navigatorObj?.userAgent === "string" &&
    SUSPICIOUS_UA_PATTERN.test(navigatorObj.userAgent)
  ) {
    return makeResult(false, "bot_ua");
  }

  // 2. 真实微信小程序运行时 API 完整性校验
  const hasCoreWxApi =
    wxObj &&
    typeof wxObj === "object" &&
    typeof wxObj.login === "function" &&
    typeof wxObj.getAccountInfoSync === "function" &&
    (typeof wxObj.getEnterOptionsSync === "function" ||
      typeof wxObj.getLaunchOptionsSync === "function") &&
    (typeof wxObj.getDeviceInfo === "function" ||
      typeof wxObj.getSystemInfoSync === "function");
  if (!hasCoreWxApi) {
    return makeResult(false, "non_wechat_runtime");
  }

  // 3. 小程序账号与正式版环境校验（拦截 develop / trial 体验审核沙箱 / touristappid）
  if (!accountInfo?.miniProgram) {
    return makeResult(false, "missing_account_info");
  }
  if (!appId || appId.toLowerCase() === "touristappid" || appId !== EXPECTED_MP_APP_ID) {
    return makeResult(false, "invalid_appid");
  }
  if (envVersion !== "release") {
    return makeResult(
      false,
      envVersion ? `non_release_${envVersion}` : "missing_env_version"
    );
  }

  // 4. 微信宿主与基础库校验
  if (hostEnv && hostEnv !== "wechat") {
    return makeResult(false, `non_wechat_host_${hostEnv}`);
  }
  const sdkVersion = String(appBaseInfo?.SDKVersion || "").trim();
  if (!/^\d+\.\d+(?:\.\d+)?/.test(sdkVersion) || /^0(?:\.0)+$/.test(sdkVersion)) {
    return makeResult(false, "invalid_sdk_version");
  }
  const wechatVersion = String(appBaseInfo?.version || "").trim();
  if (
    wechatVersion &&
    (/^0(?:\.0)+$/.test(wechatVersion) || SUSPICIOUS_DEVICE_PATTERN.test(wechatVersion))
  ) {
    return makeResult(false, "invalid_wechat_version");
  }

  // 5. 物理设备与平台校验（拦截 devtools / linux / 模拟器 / 沙箱机型）
  if (!REAL_WECHAT_PLATFORMS.has(platform)) {
    return makeResult(false, platform ? `invalid_platform_${platform}` : "missing_platform");
  }
  const brand = String(deviceInfo?.brand || "").trim();
  const model = String(deviceInfo?.model || "").trim();
  const system = String(deviceInfo?.system || "").trim();
  const abi = String(deviceInfo?.abi || "")
    .trim()
    .toLowerCase();

  if (brand && SUSPICIOUS_DEVICE_PATTERN.test(brand)) {
    return makeResult(false, "suspicious_brand");
  }
  if (model && SUSPICIOUS_DEVICE_PATTERN.test(model)) {
    return makeResult(false, "suspicious_model");
  }
  if (
    brand.toLowerCase() === "unknown" &&
    (!model || model.toLowerCase() === "unknown")
  ) {
    return makeResult(false, "unknown_device");
  }
  if (system && SUSPICIOUS_SYSTEM_PATTERN.test(system)) {
    return makeResult(false, "suspicious_system");
  }
  if (platform === "android" && abi && ANDROID_EMULATOR_ABIS.has(abi)) {
    return makeResult(false, "android_x86_emulator");
  }
  if (MOBILE_PLATFORMS.has(platform) && !model) {
    return makeResult(false, "missing_mobile_model");
  }

  // 6. 视口合理性校验（拦截 0 尺寸无头容器）
  if (windowInfo && typeof windowInfo === "object") {
    const w = Number(windowInfo.windowWidth ?? windowInfo.screenWidth);
    const h = Number(windowInfo.windowHeight ?? windowInfo.screenHeight);
    const dpr = Number(windowInfo.pixelRatio);
    if (
      (Number.isFinite(w) && w < 200) ||
      (Number.isFinite(h) && h < 200) ||
      (Number.isFinite(dpr) && dpr <= 0)
    ) {
      return makeResult(false, "invalid_window_metrics");
    }
  }

  // 7. 启动/热切场景值与 API 模式校验（拦截 1129 爬虫、1154 朋友圈单页、browseOnly）
  if (!scene) {
    return makeResult(false, "invalid_scene");
  }
  if (BLOCKED_WECHAT_SCENES.has(scene)) {
    return makeResult(false, `blocked_scene_${scene}`);
  }
  const apiCategory = String(enterOptions?.apiCategory || "")
    .trim()
    .toLowerCase();
  if (apiCategory && BLOCKED_API_CATEGORIES.has(apiCategory)) {
    return makeResult(false, `blocked_api_category_${apiCategory}`);
  }

  return makeResult(true, "ok");
}

const clientEnvStateRef = ref(evaluateRealWeChatUser());

/**
 * 在 App.onLaunch / App.onShow / 页面 onShow 时刷新环境判断。
 * 例如用户从朋友圈单页(1154)点击“前往小程序”(1155)后会即时转为真实用户。
 */
export function refreshClientEnv(options = null) {
  if (options && typeof options === "object" && (options.scene != null || options.apiCategory != null)) {
    cachedLaunchOptions = normalizeOptions(options);
  } else if (typeof wx !== "undefined" && typeof wx.getEnterOptionsSync === "function") {
    const live = safeCall(() => wx.getEnterOptionsSync());
    if (live && (live.scene != null || live.apiCategory != null)) {
      cachedLaunchOptions = normalizeOptions(live);
    }
  }
  const next = evaluateRealWeChatUser();
  clientEnvStateRef.value = next;
  return next;
}

export function setClientEnvAccountWhitelist(allowed) {
  const nextFlag = Boolean(allowed);
  if (accountWhitelisted === nextFlag && clientEnvStateRef.value?.isRealUser === nextFlag) {
    return clientEnvStateRef.value;
  }
  accountWhitelisted = nextFlag;
  const next = evaluateRealWeChatUser();
  clientEnvStateRef.value = next;
  return next;
}

export function getClientEnvState() {
  return clientEnvStateRef.value;
}

export function isRealWeChatUser() {
  return Boolean(clientEnvStateRef.value?.isRealUser);
}

export function useRealWeChatUser() {
  const clientEnv = computed(() => clientEnvStateRef.value);
  const isRealUser = computed(() => Boolean(clientEnvStateRef.value?.isRealUser));
  const canCreateSharedBook = isRealUser;
  const canManageCompanions = isRealUser;
  return {
    clientEnv,
    isRealUser,
    canCreateSharedBook,
    canManageCompanions,
    refreshClientEnv,
  };
}

export function _resetClientEnvForTest() {
  cachedLaunchOptions = null;
  accountWhitelisted = false;
  clientEnvStateRef.value = evaluateRealWeChatUser();
}
