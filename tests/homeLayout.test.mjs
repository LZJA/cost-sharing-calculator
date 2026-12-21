import test from "node:test";
import assert from "node:assert/strict";

import {
  HOME_STYLE_SUITES,
  HOME_TEMPLATES,
  applyStyleToAllCards,
  buildDefaultHomeLayout,
  buildTemplateCards,
  computeCardImageStyles,
  computeCountdownDisplay,
  computeTextBackdropStyle,
  consumePendingLedgerAction,
  createCardInstance,
  nextSpanKey,
  normalizeCard,
  normalizeHomeLayout,
  normalizeOverviewResponse,
  reorderCards,
  setPendingLedgerAction,
} from "../src/utils/homeLayout.js";
import {
  buildOptimizedImageUrl,
  computeTarget2xDimensions,
  getHomeCardImageSlot,
  registerOssImageHosts,
} from "../src/utils/imageOptimize.js";
import {
  deleteFromCloud,
  isManagedImageUrl,
  resolveCloudImageUrl,
  resolveCloudImageUrlsBatch,
  uploadToCloud,
} from "../src/utils/uploadImage.js";
import { extractPaletteFromPixels } from "../src/utils/colorExtract.js";
import { getDressPaletteIconUri, getSvgIconDataUri } from "../src/utils/icons.js";
import {
  CUSTOM_THEME_KEY,
  buildCustomThemeDefinition,
  buildSavedThemeList,
  hexToHsv,
  hsvToHex,
  hydrateThemeFromAccount,
  isDarkColor,
  isImageReferencedBySavedThemes,
  resetThemeSessionState,
  resolveNearestTabIconSlug,
  useAppTheme,
} from "../src/utils/theme.js";

test("DIY 首页 12 列布局引擎：模板、多实例创建、拖拽重排与容错规范化", () => {
  const def = buildDefaultHomeLayout();
  assert.equal(def.fabStyle, "circle");
  assert.ok(def.cards.length >= 6);

  // 10 套纯布局预设模板均可正确构建，且不强制写死卡片颜色（不改变当前主题色系）
  assert.equal(HOME_TEMPLATES.length, 10);
  for (const tpl of HOME_TEMPLATES) {
    const cards = buildTemplateCards(tpl.key);
    assert.ok(cards.length >= 5);
    assert.ok(cards.every((c) => c.uid && c.type && c.span && c.bgColor === "" && c.textColor === ""));
  }

  // 多实例创建
  const c1 = createCardInstance("wallet", { cfg: { walletId: "101" } });
  const c2 = createCardInstance("wallet", { cfg: { walletId: "202" } });
  assert.notEqual(c1.uid, c2.uid);
  assert.equal(c1.cfg.walletId, "101");
  assert.equal(c2.cfg.walletId, "202");

  // 拖拽重排
  const moved = reorderCards(["a", "b", "c", "d"], 0, 2);
  assert.deepEqual(moved, ["b", "c", "a", "d"]);
  assert.deepEqual(reorderCards(["a", "b"], 0, 99), ["a", "b"]);

  // 非法输入自动回退并过滤非法卡片
  const fallback = normalizeHomeLayout("not-valid-json");
  assert.ok(fallback.cards.length >= 6);

  const cleaned = normalizeHomeLayout({
    fabStyle: "pill",
    fabIcon: "mic",
    cards: [
      { uid: "x1", type: "summary", span: "span-12", bgColor: "#ffe4ef", bgMask: 999 },
      { uid: "bad", type: "unknown-type", span: "span-12" },
    ],
  });
  assert.equal(cleaned.fabStyle, "pill");
  assert.equal(cleaned.fabIcon, "mic");
  assert.equal(cleaned.cards.length, 1);
  assert.equal(cleaned.cards[0].bgColor, "#FFE4EF");
  assert.equal(cleaned.cards[0].bgMask, 75);
});

test("倒计时 / 纪念日 / 打卡天数卡片计算与跨 Tab 记账动作传递", () => {
  const now = new Date(2026, 5, 10); // 2026-06-10

  const cd = computeCountdownDisplay({ mode: "countdown", label: "距离暑假", targetDate: "2026-06-20" }, 12, now);
  assert.equal(cd.headline, "剩10天");
  assert.equal(cd.days, 10);

  const cu = computeCountdownDisplay({ mode: "countup", label: "相恋", targetDate: "2026-06-01" }, 12, now);
  assert.equal(cu.headline, "10天");

  const annual = computeCountdownDisplay({ mode: "annual", label: "生日", targetDate: "2020-06-01" }, 12, now);
  assert.equal(annual.headline, "剩356天");

  const streak = computeCountdownDisplay({ mode: "streak", label: "坚持记账" }, 42, now);
  assert.equal(streak.headline, "42天");

  const store = new Map();
  const prevUni = globalThis.uni;
  globalThis.uni = {
    getStorageSync: (k) => store.get(k),
    setStorageSync: (k, v) => store.set(k, v),
    removeStorageSync: (k) => store.delete(k),
  };
  try {
    setPendingLedgerAction("manual");
    assert.equal(consumePendingLedgerAction(), "manual");
    assert.equal(consumePendingLedgerAction(), null);
  } finally {
    globalThis.uni = prevUni;
  }
});

test("自由色盘自定义主题引擎：HSV 互转、浅深自动派生、Tab 图标近似映射与云端回填", () => {
  const hex = hsvToHex(340, 0.35, 1);
  assert.match(hex, /^#[0-9A-F]{6}$/);
  const back = hexToHsv(hex);
  assert.ok(Math.abs(back.h - 340) <= 3);

  assert.equal(isDarkColor("#FFEAF2"), false);
  assert.equal(isDarkColor("#1E1B4B"), true);

  const lightDef = buildCustomThemeDefinition({
    bgColor: "#FFEAF2",
    accentColor: "#FF4D8D",
    bgMode: "soft",
  });
  assert.equal(lightDef.key, CUSTOM_THEME_KEY);
  assert.equal(lightDef.isDark, false);
  assert.equal(lightDef.navFront, "#000000");
  assert.ok(lightDef.bg.includes("linear-gradient"));

  const darkDef = buildCustomThemeDefinition({
    bgColor: "#14162B",
    accentColor: "#38BDF8",
    bgMode: "solid",
  });
  assert.equal(darkDef.isDark, true);
  assert.equal(darkDef.navFront, "#ffffff");
  assert.equal(darkDef.bg, "#14162B");

  const slug = resolveNearestTabIconSlug("#FF4D8D");
  assert.match(slug, /^[0-9a-f]{6}$/);

  const store = new Map();
  const prevUni = globalThis.uni;
  globalThis.uni = {
    getStorageSync: (k) => store.get(k),
    setStorageSync: (k, v) => store.set(k, v),
    setNavigationBarColor: () => {},
    setTabBarStyle: () => {},
    setTabBarItem: () => {},
  };
  try {
    resetThemeSessionState();
    const { themeKey, theme, customTheme } = useAppTheme();
    hydrateThemeFromAccount({
      themeKey: "custom",
      customThemeJson: JSON.stringify({ bgColor: "#FFF5D6", accentColor: "#F97316", bgMode: "solid" }),
    });
    assert.equal(themeKey.value, "custom");
    assert.equal(customTheme.value.bgColor, "#FFF5D6");
    assert.equal(theme.value.accentSolid, "#F97316");
    assert.equal(theme.value.isDark, false);
    resetThemeSessionState();
  } finally {
    globalThis.uni = prevUni;
  }
});

test("沉浸装扮辅助：图片像素自动取色、套系滑卡、原地切格数与一键同步全部卡片配色", () => {
  // 1. 亮色粉色系图片像素采样 -> 自动派生柔和浅背景与饱满强调色
  const pinkPixels = new Uint8ClampedArray(40 * 4);
  for (let i = 0; i < 40; i++) {
    pinkPixels[i * 4] = 255;
    pinkPixels[i * 4 + 1] = 110;
    pinkPixels[i * 4 + 2] = 165;
    pinkPixels[i * 4 + 3] = 255;
  }
  const lightPal = extractPaletteFromPixels(pinkPixels);
  assert.ok(lightPal);
  assert.equal(lightPal.isDark, false);
  assert.match(lightPal.bgColor, /^#[0-9A-F]{6}$/);
  assert.match(lightPal.accentColor, /^#[0-9A-F]{6}$/);
  assert.match(lightPal.cardBg, /^#[0-9A-F]{6}$/);

  // 2. 暗色夜景图片像素采样 -> 自动派生深夜底色
  const darkPixels = new Uint8ClampedArray(40 * 4);
  for (let i = 0; i < 40; i++) {
    darkPixels[i * 4] = 18;
    darkPixels[i * 4 + 1] = 30;
    darkPixels[i * 4 + 2] = 68;
    darkPixels[i * 4 + 3] = 255;
  }
  const darkPal = extractPaletteFromPixels(darkPixels);
  assert.ok(darkPal);
  assert.equal(darkPal.isDark, true);

  // 3. 原地切格数循环与一键同步配色到全部卡片
  assert.equal(nextSpanKey("span-3"), "span-4");
  assert.equal(nextSpanKey("span-12x2"), "span-3");
  const cards = [
    createCardInstance("summary", { bgColor: "#FFFFFF", bgOpacity: 90, textColor: "" }),
    createCardInstance("poster", { bgColor: "#FFD6E7", bgOpacity: 85, textColor: "#4A1D34", bgImage: "cloud://demo" }),
  ];
  const synced = applyStyleToAllCards(cards, cards[1]);
  assert.equal(synced[0].bgColor, "#FFD6E7");
  assert.equal(synced[0].bgOpacity, 85);
  assert.equal(synced[0].textColor, "#4A1D34");
  assert.equal(synced[1].bgImage, "cloud://demo");

  // 4. 10 套纯布局推荐全部结构互异且含迷你网格、不含主题色覆盖，顶部彩绘调色盘图标为合法 Base64 SVG
  assert.equal(HOME_STYLE_SUITES.length, 10);
  assert.equal(new Set(HOME_STYLE_SUITES.map((s) => s.templateKey)).size, 10);
  assert.ok(
    HOME_STYLE_SUITES.every(
      (s) =>
        s.key
        && s.templateKey
        && !s.customTheme
        && Array.isArray(s.miniBlocks)
        && s.miniBlocks.length >= 3
        && s.tag.length <= 12
    )
  );
  const uri = getDressPaletteIconUri("#FF5C93");
  assert.ok(uri.startsWith("data:image/svg+xml;base64,"));
  for (const iconName of ["grip", "maximize", "wand", "layout", "backspace", "image", "palette", "grid", "sliders"]) {
    const iconUri = getSvgIconDataUri(iconName, "#7C3AED");
    assert.ok(iconUri.startsWith("data:image/svg+xml;base64,"), `icon ${iconName} should render valid base64 svg`);
  }
});

test("首页聚合数据规范化：兼容后端嵌套 OverviewResponse DTO 字段", () => {
  const normalized = normalizeOverviewResponse({
    bookId: 2,
    bookName: "温暖小窝",
    year: 2026,
    month: 12,
    monthSummary: { expense: 1674.29, income: 4500, balance: 2825.71, entryCount: 43, avgDailyExpense: 79.73 },
    yearSummary: { expense: 8514.93, income: 4500, balance: -4014.93, entryCount: 164, avgDailyExpense: 23.99 },
    weekSummary: { expense: 120, income: 0, balance: -120, entryCount: 3, avgDailyExpense: 17.14 },
    budget: {
      monthlyBudget: 3000,
      used: 1674.29,
      remaining: 1325.71,
      usedPercent: 55.8,
      dailyAvailable: 120.52,
      avgDailyUsed: 79.73,
      status: "NORMAL",
      personalBudget: {
        monthlyBudget: 1500,
        used: 900,
        remaining: 600,
        usedPercent: 60,
        dailyAvailable: 54.55,
        avgDailyUsed: 42.86,
        status: "NORMAL",
      },
    },
    categoryAmounts: [
      { categoryKey: "cat_food", categoryName: "餐饮美食", parentKey: "cat_food", type: "EXPENSE", monthAmount: 520, yearAmount: 3100, totalAmount: 3100 },
    ],
    wallets: [{ id: 1, name: "日常攒钱", balance: 880 }],
    walletTotalBalance: 880,
    recentEntries: [{ id: 163, type: "EXPENSE", amount: 60, title: "场地费", categoryKey: "fitness", categoryName: "运动健身", entryDate: "2026-12-09", accountId: 7 }],
    ledgerEntryCount: 44,
    ledgerDaysCount: 6,
  });

  assert.equal(normalized.monthExpense, 1674.29);
  assert.equal(normalized.monthIncome, 4500);
  assert.equal(normalized.monthBalance, 2825.71);
  assert.equal(normalized.monthEntryCount, 43);
  assert.equal(normalized.monthAvgDailyExpense, 79.73);
  assert.equal(normalized.yearExpense, 8514.93);
  assert.equal(normalized.weekExpense, 120);
  assert.equal(normalized.categories.length, 1);
  assert.equal(normalized.categories[0].monthAmount, 520);
  assert.equal(normalized.budget.used, 1674.29);
  assert.equal(normalized.budget.remaining, 1325.71);
  assert.equal(normalized.budget.dailyRemaining, 120.52);
  assert.equal(normalized.budget.personalBudget.used, 900);
  assert.equal(normalized.budget.personalBudget.dailyRemaining, 54.55);
});

test("卡片排版底板与背景图工坊计算：九宫格、字号、底板透明度、缩放平移不露边与旧贴纸兼容", () => {
  // 旧版 sticker-br 无缝迁移到自由贴纸
  const migrated = normalizeCard({ uid: "m1", type: "poster", span: "span-6x2", bgFit: "sticker-br" });
  assert.equal(migrated.bgFit, "sticker");
  assert.equal(migrated.bgPosX, 96);
  assert.equal(migrated.bgPosY, 96);
  assert.equal(migrated.bgScale, 36);

  // 铺满模式调整焦点时自动补足安全缩放余量，绝不露边
  const coverStyle = computeCardImageStyles({ bgFit: "cover", bgScale: 100, bgPosX: 0, bgPosY: 100, bgImageOpacity: 80 });
  assert.equal(coverStyle.mode, "cover");
  assert.match(coverStyle.style.transform, /scale\(1\.28\)/);
  assert.equal(coverStyle.style.opacity, "0.8");

  // 自由贴纸圆形样式
  const stickerStyle = computeCardImageStyles({ bgFit: "sticker", bgScale: 60, bgPosX: 50, bgPosY: 50, bgRadius: 999, bgImageOpacity: 90 });
  assert.equal(stickerStyle.mode, "sticker");
  assert.equal(stickerStyle.isCircle, true);
  assert.equal(stickerStyle.style.width, "60%");
  assert.equal(stickerStyle.style.borderRadius, "9999rpx");

  // 文字底板：无底板 / 磨砂胶囊 / 圆角色块
  assert.deepEqual(computeTextBackdropStyle({ type: "poster", textBgMode: "none" }), {});
  const pillBg = computeTextBackdropStyle({ type: "poster", textBgMode: "pill", textBgColor: "#0F172A", textBgOpacity: 70 });
  assert.equal(pillBg.background, "rgba(15, 23, 42, 0.7)");
  assert.equal(pillBg.borderRadius, "999rpx");
});

test("图片 2x 尺寸优化、阿里云 OSS x-oss-process 转 WebP 与多图并发批合并解析", async () => {
  // 1. 阿里云 OSS 链接自动拼接 2x 尺寸与 WebP 参数
  const ossUrl = "https://my-bucket.oss-cn-hangzhou.aliyuncs.com/home/maple.jpg";
  const opt = buildOptimizedImageUrl(ossUrl, { slot: getHomeCardImageSlot("span-6x2") });
  assert.equal(
    opt,
    "https://my-bucket.oss-cn-hangzhou.aliyuncs.com/home/maple.jpg?x-oss-process=image/resize,m_fill,w_680,h_740,limit_1/auto-orient,1/format,webp/quality,q_82"
  );
  // 幂等不重复拼接
  assert.equal(buildOptimizedImageUrl(opt, { slot: "avatar" }), opt);

  // 支持注册自定义 OSS CDN 域名
  registerOssImageHosts(["img.example.com"]);
  const cdnOpt = buildOptimizedImageUrl("https://img.example.com/a.png?v=2", { slot: "avatar" });
  assert.match(cdnOpt, /\?v=2&x-oss-process=image\/resize,m_fill,w_240,h_240,limit_1\/auto-orient,1\/format,webp\/quality,q_78$/);
  registerOssImageHosts([]);

  // 非 OSS 的微信云存储签名链接保持原样，不破坏签名
  const tcbUrl = "https://636c-prod.tcb.qcloud.la/a.jpg?sign=abc&t=123";
  assert.equal(buildOptimizedImageUrl(tcbUrl, { slot: "avatar" }), tcbUrl);

  // 2. 上传端 2x 缩放计算（只缩不放）
  const shrunk = computeTarget2xDimensions(3000, 2000, 1080, 540);
  assert.equal(shrunk.needResize, true);
  assert.ok(shrunk.width <= 1080 && shrunk.height <= 540);
  const small = computeTarget2xDimensions(320, 320, 680, 740);
  assert.equal(small.needResize, false);

  // 3. 多图同帧并发解析合并为 1 次 wx.cloud.getTempFileURL 批量请求
  let rpcCount = 0;
  const prevWx = globalThis.wx;
  globalThis.wx = {
    cloud: {
      getTempFileURL: ({ fileList, success }) => {
        rpcCount += 1;
        success({
          fileList: fileList.map((id) => ({
            fileID: id,
            tempFileURL: `https://bucket.oss-cn-hangzhou.aliyuncs.com/${id.slice(8)}`,
          })),
        });
      },
    },
  };
  try {
    const [u1, u2, u3] = await Promise.all([
      resolveCloudImageUrl("cloud://env/card1.jpg", { slot: "home-span-3" }),
      resolveCloudImageUrl("cloud://env/card2.jpg", { slot: "home-span-6x2" }),
      resolveCloudImageUrl("cloud://env/card3.jpg", { slot: "avatar" }),
    ]);
    assert.equal(rpcCount, 1);
    assert.match(u1, /w_360,h_360.*format,webp/);
    assert.match(u2, /w_680,h_740.*format,webp/);
    assert.match(u3, /w_240,h_240.*format,webp/);

    // 命中缓存不再发起网络请求
    const batch = await resolveCloudImageUrlsBatch(["cloud://env/card1.jpg", "cloud://env/card2.jpg"]);
    assert.equal(rpcCount, 1);
    assert.ok(batch["cloud://env/card1.jpg"].includes("format,webp"));
  } finally {
    globalThis.wx = prevWx;
  }
});

test("我的个性化主题（独立子表方案 A）：打包首页布局与 OSS 背景图、引用保护、切换还原与按需同步", async () => {
  const storage = new Map();
  const prevUni = globalThis.uni;
  globalThis.uni = {
    getStorageSync: (k) => storage.get(k) || "",
    setStorageSync: (k, v) => storage.set(k, v),
  };

  try {
    resetThemeSessionState();
    const {
      theme,
      themeKey,
      savedCustomThemes,
      activeSavedThemeId,
      syncSavedCustomThemes,
      upsertSavedCustomTheme,
      applySavedCustomTheme,
      deleteSavedCustomTheme,
      saveCustomTheme,
      selectTheme,
    } = useAppTheme();

    const remoteTable = new Map();
    const mockUpsert = async (payload) => {
      const id = payload.id || `ut-srv-${remoteTable.size + 1}`;
      const row = { ...payload, id, updatedAt: Date.now() };
      remoteTable.set(id, row);
      return { theme: row };
    };
    const mockActivate = async (uid, applyLayout) => ({ theme: remoteTable.get(uid), applyLayout });
    const mockDelete = async (uid) => { remoteTable.delete(uid); };

    const cardImg = "https://my-bucket.oss-cn-hangzhou.aliyuncs.com/cost-sharing/home-card-backgrounds/7/1797-abcdef123456.jpg";
    const layoutJson = JSON.stringify({ version: 2, fabStyle: "circle", cards: [{ uid: "p1", type: "poster", span: "span-6x2", bgImage: cardImg }] });

    // 1. 新建保存第一套带首页布局与 OSS 背景图的浅色个性主题
    const r1 = await upsertSavedCustomTheme(
      {
        name: "蜜桃奶油",
        bgColor: "#FFEAF2",
        bgMode: "soft-gradient",
        accentColor: "#FF4D8D",
        includeHomeLayout: true,
        homeLayoutJson: layoutJson,
      },
      mockUpsert,
      { includeTabBar: false, activate: true }
    );
    assert.equal(themeKey.value, CUSTOM_THEME_KEY);
    assert.equal(theme.value.name, "蜜桃奶油");
    assert.equal(activeSavedThemeId.value, r1.saved.id);
    assert.equal(savedCustomThemes.value.length, 1);
    assert.equal(savedCustomThemes.value[0].includeHomeLayout, true);
    assert.equal(savedCustomThemes.value[0].coverImage, cardImg);
    // 引用保护：被已保存个性主题引用的 OSS 图不能被首页删卡误删
    assert.equal(isImageReferencedBySavedThemes(cardImg), true);
    assert.equal(isImageReferencedBySavedThemes(`${cardImg}?x-oss-process=image/format,webp`), true);
    assert.equal(isImageReferencedBySavedThemes("https://my-bucket.oss-cn-hangzhou.aliyuncs.com/cost-sharing/home-card-backgrounds/7/other.jpg"), false);
    // app_custom_theme_v1 保持极简，不含 savedThemes 数组
    assert.equal(storage.get("app_custom_theme_v1").includes("savedThemes"), false);

    // 2. 再保存第二套暗夜个性主题（留空名称自动命名）
    const r2 = await upsertSavedCustomTheme(
      { name: "", bgColor: "#141B2D", bgMode: "solid", accentColor: "#38BDF8", includeHomeLayout: false },
      mockUpsert,
      { includeTabBar: false, activate: true }
    );
    assert.equal(savedCustomThemes.value.length, 2);
    assert.equal(r2.saved.name, "我的主题 2");
    assert.equal(theme.value.isDark, true);
    assert.equal(activeSavedThemeId.value, r2.saved.id);

    // 3. 切回第一套主题，应带回其打包的 homeLayoutJson，并可编辑更新名称
    const activated = await applySavedCustomTheme(r1.saved.id, mockActivate, { includeTabBar: false, applyLayout: true });
    assert.equal(activated.applied.name, "蜜桃奶油");
    assert.equal(activated.homeLayoutJson, layoutJson);
    assert.equal(activeSavedThemeId.value, r1.saved.id);

    await upsertSavedCustomTheme(
      {
        id: r1.saved.id,
        name: "樱花拿铁",
        bgColor: "#FFEAF2",
        bgMode: "solid",
        accentColor: "#E11D48",
        includeHomeLayout: true,
        homeLayoutJson: layoutJson,
      },
      mockUpsert,
      { includeTabBar: false, activate: true }
    );
    assert.equal(savedCustomThemes.value.length, 2);
    assert.equal(theme.value.name, "樱花拿铁");
    assert.equal(theme.value.accentSolid, "#E11D48");

    // 4. 切换到预设主题再调用旧 saveCustomTheme，不影响独立存储的个性主题列表
    await selectTheme("mint-sakura");
    assert.equal(activeSavedThemeId.value, "");
    await saveCustomTheme({ bgColor: "#E8F4FF", accentColor: "#2563EB" }, null, { includeTabBar: false });
    assert.equal(savedCustomThemes.value.length, 2);

    // 5. 删除一套个性主题
    await deleteSavedCustomTheme(r2.saved.id, mockDelete, { includeTabBar: false });
    assert.equal(savedCustomThemes.value.length, 1);
    assert.equal(savedCustomThemes.value[0].name, "樱花拿铁");

    // 6. 模拟冷启动按需拉取独立表列表
    storage.clear();
    resetThemeSessionState();
    assert.equal(savedCustomThemes.value.length, 0);
    await syncSavedCustomThemes(async () => Array.from(remoteTable.values()));
    assert.equal(savedCustomThemes.value.length, 1);
    assert.equal(savedCustomThemes.value[0].name, "樱花拿铁");
    assert.equal(isImageReferencedBySavedThemes(cardImg), true);
  } finally {
    globalThis.uni = prevUni;
    resetThemeSessionState();
  }
});

test("阿里云 OSS 直传签名上传与双兼容清理：直传 OSS 返回公网 URL，删除按类型分流", async () => {
  const prevUni = globalThis.uni;
  const prevWx = globalThis.wx;
  const uploadedForms = [];
  const deletedCloudIds = [];
  const deletedOssUrls = [];

  globalThis.uni = {
    showLoading() {},
    hideLoading() {},
    showToast() {},
    uploadFile: ({ url, filePath, name, formData, success }) => {
      uploadedForms.push({ url, filePath, name, formData });
      success({ statusCode: 200, data: "" });
    },
  };
  globalThis.wx = {
    cloud: {
      deleteFile: ({ fileList, success }) => {
        deletedCloudIds.push(...fileList);
        success({});
      },
    },
  };

  try {
    const res = await uploadToCloud("/tmp/maple.png", "home-card-backgrounds", {
      policyFetcher: async ({ folder, fileName, contentType }) => {
        assert.equal(folder, "home-card-backgrounds");
        assert.equal(fileName, "img.png");
        assert.equal(contentType, "image/png");
        return {
          host: "https://my-bucket.oss-cn-hangzhou.aliyuncs.com",
          objectKey: "cost-sharing/home-card-backgrounds/7/1797000000-abcdef123456.png",
          publicUrl: "https://my-bucket.oss-cn-hangzhou.aliyuncs.com/cost-sharing/home-card-backgrounds/7/1797000000-abcdef123456.png",
          accessKeyId: "test-ak",
          policy: "base64-policy",
          signature: "hmac-sig",
          successActionStatus: "200",
        };
      },
    });

    assert.equal(uploadedForms.length, 1);
    assert.equal(uploadedForms[0].url, "https://my-bucket.oss-cn-hangzhou.aliyuncs.com");
    assert.equal(uploadedForms[0].formData.key, "cost-sharing/home-card-backgrounds/7/1797000000-abcdef123456.png");
    assert.equal(uploadedForms[0].formData.signature, "hmac-sig");
    assert.equal(
      res.fileID,
      "https://my-bucket.oss-cn-hangzhou.aliyuncs.com/cost-sharing/home-card-backgrounds/7/1797000000-abcdef123456.png"
    );

    assert.equal(isManagedImageUrl(res.fileID), true);
    assert.equal(isManagedImageUrl("cloud://prod-env/a.jpg"), true);
    assert.equal(isManagedImageUrl("https://third-party.example.com/photo.jpg"), false);

    // 删除阿里云 OSS 图片自动剥离 x-oss-process 查询参数
    await deleteFromCloud(`${res.fileID}?x-oss-process=image/format,webp`, {
      ossDeleter: async (u) => deletedOssUrls.push(u),
    });
    assert.deepEqual(deletedOssUrls, [res.fileID]);

    // 历史 cloud:// 图片继续走 wx.cloud.deleteFile
    await deleteFromCloud("cloud://prod-env/old.jpg");
    assert.deepEqual(deletedCloudIds, ["cloud://prod-env/old.jpg"]);
  } finally {
    globalThis.uni = prevUni;
    globalThis.wx = prevWx;
  }
});
