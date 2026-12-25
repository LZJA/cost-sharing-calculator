import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import {
  EXPECTED_MP_APP_ID,
  _resetClientEnvForTest,
  evaluateRealWeChatUser,
  refreshClientEnv,
  setClientEnvAccountWhitelist,
  useRealWeChatUser,
} from "../src/utils/clientEnv.js";

function makeRealWeChatContext(overrides = {}) {
  const accountInfo = {
    miniProgram: {
      appId: EXPECTED_MP_APP_ID,
      envVersion: "release",
      version: "1.2.3",
      ...(overrides.miniProgram || {}),
    },
  };
  const appBaseInfo = {
    SDKVersion: "3.4.2",
    version: "8.0.50",
    host: { env: "WeChat" },
    ...(overrides.appBaseInfo || {}),
  };
  const deviceInfo = {
    brand: "iPhone",
    model: "iPhone 15 Pro<iPhone16,1>",
    system: "iOS 17.5.1",
    platform: "ios",
    benchmarkLevel: -1,
    abi: "",
    ...(overrides.deviceInfo || {}),
  };
  const windowInfo = {
    windowWidth: 393,
    windowHeight: 852,
    screenWidth: 393,
    screenHeight: 852,
    pixelRatio: 3,
    ...(overrides.windowInfo || {}),
  };
  const enterOptions = {
    scene: 1001,
    apiCategory: "default",
    ...(overrides.enterOptions || {}),
  };
  const wx = {
    login() {},
    getAccountInfoSync: () => accountInfo,
    getAppBaseInfo: () => appBaseInfo,
    getDeviceInfo: () => deviceInfo,
    getWindowInfo: () => windowInfo,
    getEnterOptionsSync: () => enterOptions,
    getLaunchOptionsSync: () => enterOptions,
    ...(overrides.wx || {}),
  };
  return {
    globalObj: overrides.globalObj || {},
    wx,
    navigator: overrides.navigator ?? null,
    accountInfo: overrides.accountInfo !== undefined ? overrides.accountInfo : accountInfo,
    appBaseInfo: overrides.appBaseInfoObj !== undefined ? overrides.appBaseInfoObj : appBaseInfo,
    deviceInfo: overrides.deviceInfoObj !== undefined ? overrides.deviceInfoObj : deviceInfo,
    windowInfo: overrides.windowInfoObj !== undefined ? overrides.windowInfoObj : windowInfo,
    enterOptions: overrides.enterOptionsObj !== undefined ? overrides.enterOptionsObj : enterOptions,
  };
}

test("真实微信正式版用户（iOS/Android/鸿蒙/Mac/Windows）均判定为真实用户", () => {
  const realCases = [
    { platform: "ios", brand: "iPhone", model: "iPhone 15 Pro<iPhone16,1>", system: "iOS 17.5" },
    { platform: "android", brand: "Xiaomi", model: "23116PN5BC", system: "Android 14", abi: "arm64-v8a" },
    { platform: "android", brand: "google", model: "Pixel 8", system: "Android 14", abi: "arm64-v8a" },
    { platform: "ohos", brand: "HUAWEI", model: "ALN-AL00", system: "HarmonyOS 5.0.0" },
    { platform: "mac", brand: "Apple", model: "MacBookPro18,1", system: "macOS 14.5", abi: "x86_64" },
    { platform: "windows", brand: "", model: "", system: "Windows 11 x64", abi: "x86_64" },
  ];

  for (const deviceInfo of realCases) {
    const res = evaluateRealWeChatUser(makeRealWeChatContext({ deviceInfo }));
    assert.equal(res.isRealUser, true, `expected real user for ${JSON.stringify(deviceInfo)}, got ${res.reason}`);
    assert.equal(res.reason, "ok");
  }
});

test("非正式版（体验版审核沙箱 trial / 开发版 develop）判定为非真实用户", () => {
  for (const envVersion of ["trial", "develop", ""]) {
    const res = evaluateRealWeChatUser(makeRealWeChatContext({ miniProgram: { envVersion } }));
    assert.equal(res.isRealUser, false);
    assert.match(res.reason, /^(non_release_|missing_env_version)/);
  }
});

test("开发者工具、Linux 容器、Android x86 模拟器与沙箱机型判定为非真实用户", () => {
  const fakeDevices = [
    { platform: "devtools", brand: "devtools", model: "iPhone 15" },
    { platform: "linux", brand: "linux", model: "headless" },
    { platform: "android", brand: "Xiaomi", model: "MI 14", abi: "x86_64" },
    { platform: "android", brand: "google", model: "Android SDK built for x86", abi: "arm64-v8a" },
    { platform: "android", brand: "generic", model: "sdk_gphone64_arm64", abi: "arm64-v8a" },
    { platform: "ios", brand: "iPhone", model: "iPhone Simulator" },
    { platform: "android", brand: "HUAWEI", model: "" },
  ];

  for (const deviceInfo of fakeDevices) {
    const res = evaluateRealWeChatUser(makeRealWeChatContext({ deviceInfo }));
    assert.equal(res.isRealUser, false, `expected blocked for ${JSON.stringify(deviceInfo)}`);
  }
});

test("微信搜索爬虫(1129)、朋友圈单页沙箱(1154)、browseOnly 及缺失场景值判定为非真实用户", () => {
  const cases = [
    { scene: 1129, apiCategory: "default" },
    { scene: 1154, apiCategory: "browseOnly" },
    { scene: 1001, apiCategory: "browseOnly" },
    { scene: 0, apiCategory: "default" },
    { scene: undefined, apiCategory: "default" },
  ];

  for (const enterOptions of cases) {
    const res = evaluateRealWeChatUser(makeRealWeChatContext({ enterOptions }));
    assert.equal(res.isRealUser, false, `expected blocked for ${JSON.stringify(enterOptions)}`);
  }

  // 从单页模式点击“前往小程序”(1155) 应放行
  const resumed = evaluateRealWeChatUser(
    makeRealWeChatContext({ enterOptions: { scene: 1155, apiCategory: "default" } })
  );
  assert.equal(resumed.isRealUser, true);
});

test("非微信环境（缺失 wx、第三方宿主、游客 appId、WebDriver、自动化驱动、爬虫 UA、0 尺寸视口）均拦截", () => {
  assert.equal(evaluateRealWeChatUser({ wx: null, globalObj: {}, navigator: null }).isRealUser, false);
  assert.equal(
    evaluateRealWeChatUser(makeRealWeChatContext({ navigator: { webdriver: true } })).reason,
    "webdriver"
  );
  assert.equal(
    evaluateRealWeChatUser(makeRealWeChatContext({ globalObj: { __wxAutomator: {} } })).reason,
    "automator"
  );
  assert.equal(
    evaluateRealWeChatUser(makeRealWeChatContext({ navigator: { userAgent: "HeadlessChrome/120" } })).reason,
    "bot_ua"
  );
  assert.equal(
    evaluateRealWeChatUser(makeRealWeChatContext({ miniProgram: { appId: "touristappid" } })).reason,
    "invalid_appid"
  );
  assert.equal(
    evaluateRealWeChatUser(makeRealWeChatContext({ appBaseInfo: { host: { env: "wxwork" } } })).reason,
    "non_wechat_host_wxwork"
  );
  assert.equal(
    evaluateRealWeChatUser(makeRealWeChatContext({ appBaseInfo: { SDKVersion: "0.0.0" } })).reason,
    "invalid_sdk_version"
  );
  assert.equal(
    evaluateRealWeChatUser(makeRealWeChatContext({ windowInfo: { windowWidth: 0, windowHeight: 0, pixelRatio: 0 } })).reason,
    "invalid_window_metrics"
  );
});

test("refreshClientEnv 在单页模式切换至正式小程序场景后可即时响应更新 canCreateSharedBook", () => {
  const prevWx = globalThis.wx;
  try {
    let liveEnter = { scene: 1154, apiCategory: "browseOnly" };
    globalThis.wx = {
      login() {},
      getAccountInfoSync: () => ({ miniProgram: { appId: EXPECTED_MP_APP_ID, envVersion: "release" } }),
      getAppBaseInfo: () => ({ SDKVersion: "3.4.2", version: "8.0.50", host: { env: "WeChat" } }),
      getDeviceInfo: () => ({ brand: "iPhone", model: "iPhone 15", system: "iOS 17.5", platform: "ios" }),
      getWindowInfo: () => ({ windowWidth: 393, windowHeight: 852, pixelRatio: 3 }),
      getEnterOptionsSync: () => liveEnter,
      getLaunchOptionsSync: () => liveEnter,
    };

    _resetClientEnvForTest();
    const { canCreateSharedBook } = useRealWeChatUser();
    assert.equal(canCreateSharedBook.value, false);

    liveEnter = { scene: 1155, apiCategory: "default" };
    refreshClientEnv(liveEnter);
    assert.equal(canCreateSharedBook.value, true);
  } finally {
    if (prevWx === undefined) delete globalThis.wx;
    else globalThis.wx = prevWx;
    _resetClientEnvForTest();
  }
});

test("服务端白名单账号（theme_unlimited=true）可在体验版/开发版放行，清零后立即恢复拦截", () => {
  const prevWx = globalThis.wx;
  try {
    globalThis.wx = {
      login() {},
      getAccountInfoSync: () => ({ miniProgram: { appId: EXPECTED_MP_APP_ID, envVersion: "trial" } }),
      getAppBaseInfo: () => ({ SDKVersion: "3.4.2", version: "8.0.50", host: { env: "WeChat" } }),
      getDeviceInfo: () => ({ brand: "iPhone", model: "iPhone 15", system: "iOS 17.5", platform: "ios" }),
      getWindowInfo: () => ({ windowWidth: 393, windowHeight: 852, pixelRatio: 3 }),
      getEnterOptionsSync: () => ({ scene: 1001, apiCategory: "default" }),
      getLaunchOptionsSync: () => ({ scene: 1001, apiCategory: "default" }),
    };

    _resetClientEnvForTest();
    const { isRealUser, canCreateSharedBook, canManageCompanions, clientEnv } = useRealWeChatUser();
    assert.equal(isRealUser.value, false);
    assert.equal(clientEnv.value.reason, "non_release_trial");

    // 收到服务端 themeUnlimited=true 后，体验版即时放行
    setClientEnvAccountWhitelist(true);
    assert.equal(isRealUser.value, true);
    assert.equal(canCreateSharedBook.value, true);
    assert.equal(canManageCompanions.value, true);
    assert.equal(clientEnv.value.reason, "whitelist_account");

    // 刷新环境（如页面 onShow）仍保持白名单放行
    refreshClientEnv({ scene: 1001 });
    assert.equal(isRealUser.value, true);

    // 登出/冷启动清零后立即恢复对体验版的拦截
    setClientEnvAccountWhitelist(false);
    assert.equal(isRealUser.value, false);
    assert.equal(clientEnv.value.reason, "non_release_trial");
  } finally {
    if (prevWx === undefined) delete globalThis.wx;
    else globalThis.wx = prevWx;
    _resetClientEnvForTest();
  }
});

test("前端所有新建共享账本、账本与同伴及邀请入口均已绑定真实微信用户隐藏与拦截保护", () => {
  const appSrc = readFileSync(new URL("../src/App.vue", import.meta.url), "utf8");
  assert.match(appSrc, /setAccountWhitelistSync\(setClientEnvAccountWhitelist\)/);
  const sheetSrc = readFileSync(new URL("../src/pages/ledger/components/LedgerBookSheet.vue", import.meta.url), "utf8");
  const ledgerSrc = readFileSync(new URL("../src/pages/ledger/index.vue", import.meta.url), "utf8");
  const overviewSrc = readFileSync(new URL("../src/pages/overview/index.vue", import.meta.url), "utf8");
  const mineSrc = readFileSync(new URL("../src/pages/mine/index.vue", import.meta.url), "utf8");
  const calcSrc = readFileSync(new URL("../src/subpackages/manage/calculator/index.vue", import.meta.url), "utf8");
  const ledgerMembersSrc = readFileSync(new URL("../src/subpackages/manage/ledgerMembers/index.vue", import.meta.url), "utf8");
  const companionsSrc = readFileSync(new URL("../src/subpackages/manage/companions/index.vue", import.meta.url), "utf8");

  assert.match(appSrc, /refreshClientEnv\(options\)/);
  assert.match(sheetSrc, /v-if="canCreateSharedBook" class="book-option create-trigger"/);
  assert.match(sheetSrc, /v-if="!b\.personal && canCreateSharedBook"/);
  assert.match(sheetSrc, /if \(!canCreateSharedBook\.value\) return;/);
  assert.match(sheetSrc, /if \(!canCreateSharedBook\.value \|\| creatingBook\.value\) return;/);

  assert.match(ledgerSrc, /v-if="isPersonalBook && canCreateSharedBook"[\s\S]*邀请共记/);
  assert.match(ledgerSrc, /v-else-if="!isPersonalBook && canCreateSharedBook"[\s\S]*管理同伴/);
  assert.match(ledgerSrc, /showSoloSharedInviteBanner = computed\(\(\) =>\s*canCreateSharedBook\.value &&/);
  assert.match(ledgerSrc, /:allow-create="canCreateSharedBook"/);

  assert.match(overviewSrc, /:allow-create="canCreateSharedBook"/);
  assert.match(overviewSrc, /canCreateSharedBook\s*\?\s*'点此切换展示范围或去创建共享账本 ›'\s*:\s*'点此切换预算展示范围 ›'/);

  // 「我的」页面「账本与同伴」入口与抽屉隐藏拦截
  assert.match(mineSrc, /v-if="canManageCompanions" class="menu-tile" @tap="openBooksSheet"[\s\S]*账本与同伴/);
  assert.match(mineSrc, /v-if="booksSheetVisible && canManageCompanions"/);
  assert.match(mineSrc, /const openBooksSheet = \(\) => \{\s*refreshClientEnv\(\)\s*if \(!canManageCompanions\.value\) return/);

  // 分账计算器「同伴」按钮隐藏拦截
  assert.match(calcSrc, /v-if="canManageCompanions" class="toolbar-pill" @tap="viewCompanions"/);
  assert.match(calcSrc, /if \(!canManageCompanions\.value \|\| !calculator\.value\?\.id\) return;/);

  // 同伴管理落地页的生成邀请区块隐藏与方法拦截
  assert.match(ledgerMembersSrc, /v-if="currentRole === 'OWNER' && !book\.personal && canManageCompanions"/);
  assert.match(ledgerMembersSrc, /if \(busy\.value \|\| !canManageCompanions\.value\) return;/);
  assert.match(companionsSrc, /v-if="group\.currentRole === 'OWNER' && canManageCompanions"/);
  assert.match(companionsSrc, /if \(busy\.value \|\| !canManageCompanions\.value\) return;/);

  // 接受邀请落地页（账本 & 分账计算器）隐藏与提交拦截
  const ledgerInviteSrc = readFileSync(new URL("../src/pages/ledgerInvite/index.vue", import.meta.url), "utf8");
  const invitationSrc = readFileSync(new URL("../src/pages/invitation/index.vue", import.meta.url), "utf8");
  assert.match(ledgerInviteSrc, /<form v-if="canManageCompanions" @submit="accept">/);
  assert.match(ledgerInviteSrc, /if \(busy\.value \|\| !invitation\.value \|\| !canManageCompanions\.value\) return;/);
  assert.match(invitationSrc, /<form v-if="canManageCompanions" @submit="accept">/);
  assert.match(invitationSrc, /if \(busy\.value \|\| !canManageCompanions\.value\) return;/);

  // 同伴动态提醒、分账首页共享文案、预算共享筛选与主题邀新送券全部接入真实用户隐藏
  const reminderSrc = readFileSync(new URL("../src/pages/ledger/components/LedgerReminderSheet.vue", import.meta.url), "utf8");
  const homeSrc = readFileSync(new URL("../src/pages/home/home.vue", import.meta.url), "utf8");
  const budgetModalSrc = readFileSync(new URL("../src/pages/overview/components/HomeBudgetModal.vue", import.meta.url), "utf8");
  const dressDockSrc = readFileSync(new URL("../src/pages/overview/components/HomeDressDock.vue", import.meta.url), "utf8");
  const layoutPanelSrc = readFileSync(new URL("../src/pages/overview/components/DockLayoutPanel.vue", import.meta.url), "utf8");
  const cardEditorSrc = readFileSync(new URL("../src/pages/overview/components/HomeCardEditorSheet.vue", import.meta.url), "utf8");
  const themeSrc = readFileSync(new URL("../src/subpackages/manage/theme/index.vue", import.meta.url), "utf8");

  assert.match(reminderSrc, /<view v-if="isRealUser" class="reminder-card">/);
  assert.match(homeSrc, /<text v-if="isRealUser" class="section-sub">（含同伴共享）<\/text>/);
  assert.match(budgetModalSrc, /visibleFilterOptions = computed/);
  assert.match(dressDockSrc, /visibleBudgetQuickPresets = computed/);
  assert.match(layoutPanelSrc, /visibleBudgetPresets = computed/);
  assert.match(cardEditorSrc, /v-if="isRealUser"[\s\S]*共享账本/);
  assert.match(themeSrc, /<view v-if="isRealUser" class="entitlement-bar">/);
  assert.match(themeSrc, /<button v-if="isRealUser" class="tile-gift-btn"/);
  assert.match(themeSrc, /v-if="referralListVisible && isRealUser"/);
  assert.match(mineSrc, /v-if="canManageCompanions"[\s\S]*送好友同款装扮/);
  assert.match(overviewSrc, /v-if="referralWelcomeModal && canCreateSharedBook"/);
});
