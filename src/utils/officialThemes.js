import { computed, ref } from "vue";
import { createCardInstance, normalizeHomeLayout } from "./homeLayout.js";
import { buildOptimizedImageUrl, isGifImageUrl } from "./imageOptimize.js";
import { buildCustomThemeDefinition } from "./theme.js";
import { DEFAULT_FREE_OFFICIAL_PACK_KEYS } from "./referral.js";

export const OFFICIAL_THEME_OSS_BASE = "https://image.higheq.top/cost-sharing/official-themes";

const assetUrl = (slug, file) => `${OFFICIAL_THEME_OSS_BASE}/${slug}/${file}`;

/**
 * 风格化主题分类（替代笼统的「精品主题」分类，更便于按人群与审美挑选）
 */
export const OFFICIAL_THEME_CATEGORIES = [
  { key: "festival", label: "节日限定" },
  { key: "scenic", label: "治愈风景风" },
  { key: "sweet", label: "女生甜美风" },
  { key: "cartoon", label: "卡通 IP 风" },
  { key: "cool", label: "男生潮酷风" },
];

/**
 * 本地仅内置 4 套免费基础兜底主题（对应 DEFAULT_FREE_OFFICIAL_PACK_KEYS），用于首次离线/冷启动首屏兜底；
 * 完整官方主题库由后端 /themes/official（见 backend/src/main/resources/official-themes-seed.json 及管理后台）动态下发并缓存，避免持续撑大主包。
 */
export const OFFICIAL_THEME_PACKS = [
  {
    key: "official-ink-jiangnan",
    slug: "ink-jiangnan",
    name: "青绿江南山水",
    categoryKey: "scenic",
    category: "治愈风景风",
    badge: "宋风连景",
    tagline: "淡雅青绿亭台水墨画卷 · 水彩小白兔游园",
    isDark: false,
    bgColor: "#F2F7F3",
    bgMode: "solid",
    accentColor: "#4A7E66",
    swatches: ["#DCECE3", "#88B69B", "#4A7E66"],
    posterUrl: assetUrl("ink-jiangnan", "poster.jpg"),
    fabUrl: assetUrl("ink-jiangnan", "fab.png"),
    fabImageFit: "sticker",
    backgrounds: {
      summary: assetUrl("ink-jiangnan", "bg_summary.jpg"),
      budget: assetUrl("ink-jiangnan", "bg_budget.jpg"),
      half1: assetUrl("ink-jiangnan", "bg_half_1.jpg"),
      half2: assetUrl("ink-jiangnan", "bg_half_2.jpg"),
      meadow: assetUrl("ink-jiangnan", "poster_meadow.jpg"),
      cat1: assetUrl("ink-jiangnan", "card_1.jpg"),
      cat2: assetUrl("ink-jiangnan", "card_2.jpg"),
      cat3: assetUrl("ink-jiangnan", "card_3.jpg"),
      cat4: assetUrl("ink-jiangnan", "card_4.jpg"),
    },
    stickers: {},
    quickMenuIcons: {
      voice: assetUrl("ink-jiangnan", "fab.png"),
      text: assetUrl("ink-jiangnan", "card_1.jpg"),
      manual: assetUrl("ink-jiangnan", "card_3.jpg"),
      template: assetUrl("ink-jiangnan", "card_4.jpg"),
    },
    buildCards(assets) {
      return [
        createCardInstance("summary", {
          uid: "oij_sum",
          span: "span-12",
          bgColor: "#E5F0E9",
          textColor: "#234B3A",
          bgImage: assets.backgrounds.summary,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 0,
          bgImageOpacity: 100,
          textAlign: "center",
          cfg: { fields: ["expense", "income", "balance"], summarySlides: [] },
        }),
        createCardInstance("period", {
          uid: "oij_p1",
          span: "span-6",
          bgColor: "#E4F1EA",
          textColor: "#234B3A",
          bgImage: assets.backgrounds.half1,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 8,
          bgImageOpacity: 96,
          cfg: { period: "month", periods: ["month", "year"] },
        }),
        createCardInstance("period", {
          uid: "oij_p2",
          span: "span-6",
          bgColor: "#E4F1EA",
          textColor: "#234B3A",
          bgImage: assets.backgrounds.half2,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 8,
          bgImageOpacity: 96,
          cfg: { period: "week", periods: ["week", "day"] },
        }),
        // 复刻图 6 经典 12 列构图：左 4 格水彩小白兔 + 右 2×2 草地双兔倒计时大卡
        createCardInstance("category", {
          uid: "oij_c1",
          span: "span-3",
          bgColor: "#E8F3EC",
          textColor: "#234B3A",
          bgImage: assets.backgrounds.cat1,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 6,
          bgImageOpacity: 96,
          cfg: { categoryKey: "cat_food", categoryName: "饮食", entryType: "EXPENSE", period: "month" },
        }),
        createCardInstance("category", {
          uid: "oij_c2",
          span: "span-3",
          bgColor: "#E8F3EC",
          textColor: "#234B3A",
          bgImage: assets.backgrounds.cat2,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 6,
          bgImageOpacity: 96,
          cfg: { categoryKey: "cat_travel", categoryName: "交通", entryType: "EXPENSE", period: "month" },
        }),
        createCardInstance("countdown", {
          uid: "oij_cd",
          span: "span-6x2",
          bgColor: "#DCECD6",
          textColor: "#234B3A",
          bgImage: assets.backgrounds.meadow,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 6,
          bgImageOpacity: 98,
          textAlign: "center",
          textVAlign: "top",
          textBgMode: "pill",
          textBgColor: "#FFFFFF",
          textBgOpacity: 78,
          cfg: { label: "坚持记账", mode: "streak" },
        }),
        createCardInstance("category", {
          uid: "oij_c3",
          span: "span-3",
          bgColor: "#E8F3EC",
          textColor: "#234B3A",
          bgImage: assets.backgrounds.cat3,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 6,
          bgImageOpacity: 96,
          cfg: { categoryKey: "cat_shopping", categoryName: "购物", entryType: "EXPENSE", period: "month" },
        }),
        createCardInstance("wallet", {
          uid: "oij_wal",
          span: "span-3",
          bgColor: "#E8F3EC",
          textColor: "#234B3A",
          bgImage: assets.backgrounds.cat4,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 8,
          bgImageOpacity: 96,
          cfg: { walletId: "ALL", walletIds: [], showProgress: false },
        }),
        createCardInstance("budget", {
          uid: "oij_bud",
          span: "span-12x2",
          bgColor: "#DCECD9",
          textColor: "#234B3A",
          bgImage: assets.backgrounds.budget,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 16,
          bgImageOpacity: 94,
          cfg: { scope: "book", bookFilter: "all", budgetSlides: [], showDailyHint: true },
        }),
        createCardInstance("wish", {
          uid: "oij_wish",
          span: "span-12",
          bgColor: "#F2F7F3",
          bgImage: assets.posterUrl,
          bgMask: 0,
          textColor: "",
          cfg: { wishId: "AUTO", wishIds: [], maskStyle: "gray", showAmount: true },
        }),
        createCardInstance("recent", {
          uid: "oij_rec",
          span: "span-12x2",
          bgColor: "#FFFFFF",
          textColor: "#234B3A",
          cfg: { limit: 3, filter: "all", filters: ["all", "expense"] },
        }),
      ];
    },
  },
  {
    key: "official-cream-cloud-sheep",
    slug: "cream-cloud-sheep",
    name: "奶油云朵羊手账",
    categoryKey: "cartoon",
    category: "卡通 IP 风",
    badge: "一卡一景",
    tagline: "纯白奶油极简线条 · 每张小卡独立呆萌姿势",
    isDark: false,
    bgColor: "#FFFCE8",
    bgMode: "soft-gradient",
    accentColor: "#E0A42B",
    swatches: ["#FFFCE8", "#FFF4B8", "#5A3D31"],
    posterUrl: assetUrl("cream-cloud-sheep", "poster.jpg"),
    fabUrl: assetUrl("cream-cloud-sheep", "fab_v2.png"),
    fabImageFit: "sticker",
    backgrounds: {
      summary: assetUrl("cream-cloud-sheep", "bg_summary.jpg"),
      food: assetUrl("cream-cloud-sheep", "card_food.jpg"),
      life: assetUrl("cream-cloud-sheep", "card_life.jpg"),
      travel: assetUrl("cream-cloud-sheep", "card_travel.jpg"),
      shopping: assetUrl("cream-cloud-sheep", "card_shopping.jpg"),
      wallet: assetUrl("cream-cloud-sheep", "card_wallet.jpg"),
      leisure: assetUrl("cream-cloud-sheep", "card_leisure.jpg"),
    },
    stickers: {},
    quickMenuIcons: {
      voice: assetUrl("cream-cloud-sheep", "fab_v2.png"),
      text: assetUrl("cream-cloud-sheep", "card_food.jpg"),
      manual: assetUrl("cream-cloud-sheep", "card_travel.jpg"),
      template: assetUrl("cream-cloud-sheep", "card_wallet.jpg"),
    },
    buildCards(assets) {
      return [
        createCardInstance("summary", {
          uid: "ocs_sum",
          span: "span-12",
          bgColor: "#FFFFFF",
          textColor: "#4A3428",
          bgImage: assets.backgrounds.summary,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 0,
          bgImageOpacity: 100,
          cfg: { fields: ["expense", "income", "balance"], summarySlides: [] },
        }),
        createCardInstance("poster", {
          uid: "ocs_pos",
          span: "span-6x2",
          bgColor: "#FFF7C6",
          textColor: "#5A3D31",
          bgImage: assets.posterUrl,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 0,
          fontScale: "lg",
          textAlign: "center",
          textVAlign: "top",
          textBgMode: "none",
          cfg: { overlayMode: "slogan", slogan: "公主请暴富" },
        }),
        createCardInstance("category", {
          uid: "ocs_c1",
          span: "span-6",
          bgColor: "#FFFFFF",
          textColor: "#4A3428",
          bgImage: assets.backgrounds.food,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 0,
          bgImageOpacity: 100,
          cfg: { categoryKey: "cat_food", categoryName: "餐饮", entryType: "EXPENSE", period: "month" },
        }),
        createCardInstance("category", {
          uid: "ocs_c2",
          span: "span-6",
          bgColor: "#FFFFFF",
          textColor: "#4A3428",
          bgImage: assets.backgrounds.life,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 0,
          bgImageOpacity: 100,
          cfg: { categoryKey: "cat_life", categoryName: "日常", entryType: "EXPENSE", period: "month" },
        }),
        createCardInstance("category", {
          uid: "ocs_c3",
          span: "span-4",
          bgColor: "#FFFFFF",
          textColor: "#4A3428",
          bgImage: assets.backgrounds.travel,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 0,
          bgImageOpacity: 100,
          cfg: { categoryKey: "cat_travel", categoryName: "交通", entryType: "EXPENSE", period: "month" },
        }),
        createCardInstance("category", {
          uid: "ocs_c4",
          span: "span-4",
          bgColor: "#FFFFFF",
          textColor: "#4A3428",
          bgImage: assets.backgrounds.shopping,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 0,
          bgImageOpacity: 100,
          cfg: { categoryKey: "cat_shopping", categoryName: "购物", entryType: "EXPENSE", period: "month" },
        }),
        createCardInstance("wallet", {
          uid: "ocs_wal",
          span: "span-4",
          bgColor: "#FFFFFF",
          textColor: "#4A3428",
          bgImage: assets.backgrounds.wallet,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 0,
          bgImageOpacity: 100,
          cfg: { walletId: "ALL", walletIds: [], showProgress: false },
        }),
        createCardInstance("budget", {
          uid: "ocs_bud",
          span: "span-12x2",
          bgColor: "#FFFFFF",
          textColor: "#4A3428",
          cfg: { scope: "book", bookFilter: "all", budgetSlides: [], showDailyHint: true },
        }),
        createCardInstance("period", {
          uid: "ocs_per",
          span: "span-6",
          bgColor: "#FFFFFF",
          textColor: "#4A3428",
          bgImage: assets.backgrounds.leisure,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 12,
          bgImageOpacity: 92,
          cfg: { period: "year", periods: ["year", "month", "day"] },
        }),
        createCardInstance("countdown", {
          uid: "ocs_cd",
          span: "span-6",
          bgColor: "#FFF7CC",
          textColor: "#8C5A16",
          cfg: { label: "坚持记账", mode: "streak" },
        }),
        createCardInstance("wish", {
          uid: "ocs_wish",
          span: "span-12",
          bgColor: "#FFFDF5",
          bgImage: assets.posterUrl,
          bgMask: 0,
          textColor: "",
          cfg: { wishId: "AUTO", wishIds: [], maskStyle: "gray", showAmount: true },
        }),
        createCardInstance("recent", {
          uid: "ocs_rec",
          span: "span-12x2",
          bgColor: "#FFFFFF",
          textColor: "#4A3428",
          cfg: { limit: 3, filter: "all", filters: ["all", "expense"] },
        }),
      ];
    },
  },
  {
    key: "official-strawberry-bunny",
    slug: "strawberry-bunny",
    name: "草莓奶油兔",
    categoryKey: "sweet",
    category: "女生甜美风",
    badge: "动图手账",
    tagline: "软糯奶霜粉 · 治愈系垂耳兔动图手账",
    isDark: false,
    bgColor: "#FFEFF5",
    bgMode: "soft-gradient",
    accentColor: "#F43F8E",
    swatches: ["#FFEFF5", "#FFD6E7", "#F43F8E"],
    posterUrl: assetUrl("strawberry-bunny", "poster.jpg"),
    fabUrl: assetUrl("strawberry-bunny", "fab.png"),
    fabAnimUrl: assetUrl("strawberry-bunny", "fab_anim.gif"),
    fabImageFit: "sticker",
    backgrounds: {
      summaryGif: assetUrl("strawberry-bunny", "bg_summary.gif"),
      summary: assetUrl("strawberry-bunny", "bg_summary.jpg"),
      budget: assetUrl("strawberry-bunny", "bg_budget.jpg"),
      recent: assetUrl("strawberry-bunny", "bg_recent.jpg"),
      mini: assetUrl("strawberry-bunny", "bg_mini.jpg"),
    },
    stickers: {
      berry: assetUrl("strawberry-bunny", "sticker_berry.png"),
      cake: assetUrl("strawberry-bunny", "sticker_cake.png"),
      jar: assetUrl("strawberry-bunny", "sticker_jar.png"),
    },
    quickMenuIcons: {
      voice: assetUrl("strawberry-bunny", "fab.png"),
      text: assetUrl("strawberry-bunny", "sticker_berry.png"),
      manual: assetUrl("strawberry-bunny", "sticker_cake.png"),
      template: assetUrl("strawberry-bunny", "sticker_jar.png"),
    },
    buildCards(assets) {
      return [
        createCardInstance("summary", {
          uid: "osb_sum",
          span: "span-12",
          bgColor: "#FFFDF9",
          textColor: "#5C362A",
          // 支出核心大卡使用单文件 GIF 动图：左侧纯净奶霜留白保障金额清晰，右侧草莓兔呼吸微动+星光花瓣飘浮
          bgImage: assets.backgrounds.summaryGif,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 0,
          bgImageOpacity: 100,
          cfg: { fields: ["expense", "income", "balance", "count"], summarySlides: [] },
        }),
        createCardInstance("category", {
          uid: "osb_c1",
          span: "span-6",
          bgColor: "#FFE4EF",
          textColor: "#5C362A",
          // 饮食卡金额与 + 钮在右下角，正圆草莓蛋糕放左下角留白区，零遮挡更精致
          bgImage: assets.stickers.cake,
          bgFit: "sticker",
          bgPosX: 6,
          bgPosY: 94,
          bgScale: 54,
          bgRadius: 999,
          bgImageOpacity: 96,
          cfg: { categoryKey: "cat_food", categoryName: "饮食", entryType: "EXPENSE", period: "month" },
        }),
        createCardInstance("poster", {
          uid: "osb_pos",
          span: "span-6x2",
          bgColor: "#FFFDF9",
          textColor: "#5C362A",
          bgImage: assets.posterUrl,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 44,
          bgScale: 100,
          bgMask: 0,
          textAlign: "left",
          textVAlign: "bottom",
          textBgMode: "pill",
          textBgColor: "#FFFFFF",
          textBgOpacity: 90,
          cfg: { overlayMode: "slogan", slogan: "温柔生活 慢慢攒钱" },
        }),
        createCardInstance("wallet", {
          uid: "osb_wal",
          span: "span-6",
          bgColor: "#FFFDF9",
          textColor: "#5C362A",
          // 余额在左下角，星星罐贴紧右下角呼应
          bgImage: assets.stickers.jar,
          bgFit: "sticker",
          bgPosX: 96,
          bgPosY: 92,
          bgScale: 56,
          bgRadius: 0,
          bgImageOpacity: 94,
          cfg: { walletId: "ALL", walletIds: [], showProgress: true },
        }),
        createCardInstance("budget", {
          uid: "osb_bud",
          span: "span-12x2",
          bgColor: "#FFFDF9",
          textColor: "#5C362A",
          // 预算大卡启用专属蕾丝手账图文背景：中部留白护字，右下角垂耳兔+星星罐探头呼应
          bgImage: assets.backgrounds.budget,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 10,
          bgImageOpacity: 95,
          cfg: { scope: "book", bookFilter: "all", budgetSlides: [], showDailyHint: true },
        }),
        createCardInstance("countdown", {
          uid: "osb_cd",
          span: "span-4",
          bgColor: "#FFE4EF",
          textColor: "#BE185D",
          bgImage: assets.backgrounds.mini,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 8,
          bgImageOpacity: 94,
          cfg: { label: "坚持记账", mode: "streak" },
        }),
        createCardInstance("period", {
          uid: "osb_per",
          span: "span-4",
          bgColor: "#FFFDF9",
          textColor: "#5C362A",
          bgImage: assets.backgrounds.mini,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 14,
          bgImageOpacity: 84,
          cfg: { period: "month", periods: ["month", "week", "day"] },
        }),
        createCardInstance("category", {
          uid: "osb_c2",
          span: "span-4",
          bgColor: "#FFE4EF",
          textColor: "#5C362A",
          bgImage: assets.backgrounds.mini,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 8,
          bgImageOpacity: 94,
          cfg: { categoryKey: "cat_shopping", categoryName: "购物", entryType: "EXPENSE", period: "month" },
        }),
        createCardInstance("wish", {
          uid: "osb_wish",
          span: "span-12",
          bgColor: "#FFF5F8",
          bgImage: assets.posterUrl,
          bgMask: 0,
          textColor: "",
          cfg: { wishId: "AUTO", wishIds: [], maskStyle: "gray", showAmount: true },
        }),
        createCardInstance("recent", {
          uid: "osb_rec",
          span: "span-12x2",
          bgColor: "#FFFDF9",
          textColor: "#5C362A",
          // 近期账单大卡启用草莓格纹手账纸图文背景：垂耳兔在右下角执笔记账
          bgImage: assets.backgrounds.recent,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 12,
          bgImageOpacity: 95,
          cfg: { limit: 3, filter: "all", filters: ["all", "expense"] },
        }),
      ];
    },
  },
  {
    key: "official-obsidian-cyber-cat",
    slug: "obsidian-cyber-cat",
    name: "黑金机甲猫",
    categoryKey: "cool",
    category: "男生潮酷风",
    badge: "暗夜潮酷",
    tagline: "曜石黑金 HUD · 霓虹机甲猫全套插画",
    isDark: true,
    bgColor: "#0B0F19",
    bgMode: "soft-gradient",
    accentColor: "#F5C451",
    swatches: ["#0B0F19", "#F5C451", "#38BDF8"],
    posterUrl: assetUrl("obsidian-cyber-cat", "poster_v2.jpg"),
    fabUrl: assetUrl("obsidian-cyber-cat", "fab_v2.png"),
    fabImageFit: "sticker",
    backgrounds: {
      summary: assetUrl("obsidian-cyber-cat", "bg_summary_v2.jpg"),
      budget: assetUrl("obsidian-cyber-cat", "bg_budget_v2.jpg"),
      recent: assetUrl("obsidian-cyber-cat", "bg_recent_v2.jpg"),
      vault: assetUrl("obsidian-cyber-cat", "card_vault_v2.jpg"),
      coffee: assetUrl("obsidian-cyber-cat", "card_coffee_v2.jpg"),
      calc: assetUrl("obsidian-cyber-cat", "card_calc_v2.jpg"),
      portrait: assetUrl("obsidian-cyber-cat", "card_portrait_v2.jpg"),
    },
    stickers: {},
    quickMenuIcons: {
      voice: assetUrl("obsidian-cyber-cat", "fab_v2.png"),
      text: assetUrl("obsidian-cyber-cat", "card_calc_v2.jpg"),
      manual: assetUrl("obsidian-cyber-cat", "card_coffee_v2.jpg"),
      template: assetUrl("obsidian-cyber-cat", "card_vault_v2.jpg"),
    },
    buildCards(assets) {
      return [
        createCardInstance("summary", {
          uid: "occ_sum",
          span: "span-12",
          bgColor: "#0B0F19",
          textColor: "#F8FAFC",
          bgImage: assets.backgrounds.summary,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 0,
          bgImageOpacity: 100,
          cfg: { fields: ["expense", "income", "balance", "count"], summarySlides: [] },
        }),
        createCardInstance("poster", {
          uid: "occ_pos",
          span: "span-6x2",
          bgColor: "#0E1320",
          textColor: "#FEF08A",
          bgImage: assets.posterUrl,
          bgFit: "cover",
          bgPosX: 56,
          bgPosY: 46,
          bgScale: 100,
          bgMask: 0,
          textAlign: "left",
          textVAlign: "bottom",
          textBgMode: "pill",
          textBgColor: "#0B0F19",
          textBgOpacity: 84,
          cfg: { overlayMode: "slogan", slogan: "稳步攒钱 · 掌控节奏" },
        }),
        createCardInstance("wallet", {
          uid: "occ_wal",
          span: "span-6",
          bgColor: "#141B2B",
          textColor: "#F8FAFC",
          bgImage: assets.backgrounds.vault,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 42,
          bgScale: 100,
          bgMask: 22,
          bgImageOpacity: 100,
          cfg: { walletId: "ALL", walletIds: [], showProgress: true },
        }),
        createCardInstance("period", {
          uid: "occ_per",
          span: "span-6",
          bgColor: "#141B2B",
          textColor: "#F8FAFC",
          bgImage: assets.backgrounds.coffee,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 36,
          bgScale: 100,
          bgMask: 22,
          bgImageOpacity: 100,
          cfg: { period: "year", periods: ["year", "month", "day"] },
        }),
        createCardInstance("budget", {
          uid: "occ_bud",
          span: "span-12x2",
          bgColor: "#141B2B",
          textColor: "#F8FAFC",
          bgImage: assets.backgrounds.budget,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 8,
          bgImageOpacity: 96,
          cfg: { scope: "book", bookFilter: "all", budgetSlides: [], showDailyHint: true },
        }),
        createCardInstance("calculator", {
          uid: "occ_cal",
          span: "span-6",
          bgColor: "#141B2B",
          textColor: "#F8FAFC",
          bgImage: assets.backgrounds.calc,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 40,
          bgScale: 100,
          bgMask: 22,
          bgImageOpacity: 100,
          cfg: { calculatorIds: [] },
        }),
        createCardInstance("countdown", {
          uid: "occ_cd",
          span: "span-6",
          bgColor: "#141B2B",
          textColor: "#F5C451",
          bgImage: assets.backgrounds.portrait,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 34,
          bgScale: 100,
          bgMask: 30,
          bgImageOpacity: 100,
          textAlign: "center",
          textVAlign: "middle",
          textBgMode: "pill",
          textBgColor: "#0B0F19",
          textBgOpacity: 74,
          cfg: { label: "坚持记账", mode: "streak" },
        }),
        createCardInstance("wish", {
          uid: "occ_wish",
          span: "span-12",
          bgColor: "#0F172A",
          bgImage: assets.posterUrl,
          bgMask: 0,
          textColor: "",
          cfg: { wishId: "AUTO", wishIds: [], maskStyle: "gray", showAmount: true },
        }),
        createCardInstance("recent", {
          uid: "occ_rec",
          span: "span-12x2",
          bgColor: "#141B2B",
          textColor: "#F8FAFC",
          bgImage: assets.backgrounds.recent,
          bgFit: "cover",
          bgPosX: 50,
          bgPosY: 50,
          bgScale: 100,
          bgMask: 10,
          bgImageOpacity: 96,
          cfg: { limit: 3, filter: "all", filters: ["all", "expense"] },
        }),
      ];
    },
  },
];

const OFFICIAL_CATALOG_CACHE_KEY = "official_theme_catalog_cache_v1";
const DEFAULT_MAINTENANCE_MESSAGE = "主题商店正在装修升级中，敬请期待 ✨";
const SYNC_THROTTLE_MS = 15000;

const defaultCategories = OFFICIAL_THEME_CATEGORIES.map((c, idx) => ({
  key: c.key,
  label: c.label,
  sortOrder: (idx + 1) * 10,
  enabled: true,
}));

const activeCategoriesRef = ref([...defaultCategories]);
const activePacksRef = ref([...OFFICIAL_THEME_PACKS]);
const activePackMapRef = ref(new Map(OFFICIAL_THEME_PACKS.map((p) => [p.key, p])));
const maintenanceModeRef = ref(false);
const maintenanceMessageRef = ref(DEFAULT_MAINTENANCE_MESSAGE);
const catalogVersionRef = ref(0);

let lastSyncedAt = 0;
let inFlightSync = null;

function rebuildPackMap(packs) {
  activePackMapRef.value = new Map((packs || []).map((p) => [String(p.key || "").trim().toLowerCase(), p]));
}

function normalizeRemotePack(raw, catLabelMap) {
  if (!raw || typeof raw !== "object") return null;
  const key = String(raw.key || "").trim().toLowerCase();
  const slug = String(raw.slug || "").trim().toLowerCase();
  const name = String(raw.name || "").trim();
  const categoryKey = String(raw.categoryKey || "").trim().toLowerCase();
  const posterUrl = String(raw.posterUrl || "").trim();
  const fabUrl = String(raw.fabUrl || "").trim();
  if (!key || !slug || !name || !categoryKey || !posterUrl || !fabUrl) return null;
  const category = String(catLabelMap.get(categoryKey) || raw.category || categoryKey).trim();
  return {
    key,
    slug,
    name,
    categoryKey,
    category,
    badge: String(raw.badge || "").trim(),
    tagline: String(raw.tagline || "").trim(),
    isDark: Boolean(raw.isDark),
    bgColor: String(raw.bgColor || "#FFFFFF").trim(),
    bgMode: String(raw.bgMode || "soft-gradient").trim(),
    accentColor: String(raw.accentColor || "#FF4D8D").trim(),
    swatches: Array.isArray(raw.swatches) ? raw.swatches.filter(Boolean).map(String) : [],
    posterUrl,
    fabUrl,
    fabAnimUrl: raw.fabAnimUrl ? String(raw.fabAnimUrl).trim() : "",
    fabImageFit: String(raw.fabImageFit || "sticker").trim(),
    backgrounds: raw.backgrounds && typeof raw.backgrounds === "object" ? { ...raw.backgrounds } : {},
    stickers: raw.stickers && typeof raw.stickers === "object" ? { ...raw.stickers } : {},
    quickMenuIcons: raw.quickMenuIcons && typeof raw.quickMenuIcons === "object" ? { ...raw.quickMenuIcons } : {},
    cards: Array.isArray(raw.cards) ? raw.cards : [],
    categorySkin: raw.categorySkin && typeof raw.categorySkin === "object" ? { ...raw.categorySkin } : {},
    sortOrder: Number.isFinite(Number(raw.sortOrder)) ? Number(raw.sortOrder) : 0,
    unlockMode: String(raw.unlockMode || (DEFAULT_FREE_OFFICIAL_PACK_KEYS.has(key) ? "FREE" : "TICKET")).trim().toUpperCase() === "TICKET"
      ? "TICKET"
      : "FREE",
    priceCents: Number.isFinite(Number(raw.priceCents)) ? Math.max(0, Number(raw.priceCents)) : 0,
    enabled: raw.enabled !== false,
  };
}

/**
 * 使用后端 /themes/official 返回的动态类目、主题与维护开关刷新内存和本地缓存。
 * 支持新增任意类目、新增主题、改名排序以及提审装修升级模式，无需重新发版小程序。
 */
export function hydrateOfficialThemeCatalog(payload, { persist = true } = {}) {
  if (!payload || typeof payload !== "object") return false;
  const maintenanceMode = Boolean(payload.maintenanceMode);
  const maintenanceMessage = String(payload.maintenanceMessage || "").trim() || DEFAULT_MAINTENANCE_MESSAGE;
  maintenanceModeRef.value = maintenanceMode;
  maintenanceMessageRef.value = maintenanceMessage;

  if (maintenanceMode) {
    activeCategoriesRef.value = [];
    activePacksRef.value = [];
    rebuildPackMap([]);
  } else {
    const rawCats = Array.isArray(payload.categories) ? payload.categories : [];
    const normalizedCats = rawCats
      .filter((c) => c && c.enabled !== false && String(c.key || "").trim() && String(c.label || "").trim())
      .map((c, idx) => ({
        key: String(c.key).trim().toLowerCase(),
        label: String(c.label).trim(),
        sortOrder: Number.isFinite(Number(c.sortOrder)) ? Number(c.sortOrder) : (idx + 1) * 10,
        enabled: true,
      }))
      .sort((a, b) => a.sortOrder - b.sortOrder);

    const effectiveCats = normalizedCats.length ? normalizedCats : [...defaultCategories];
    const catLabelMap = new Map(effectiveCats.map((c) => [c.key, c.label]));

    const rawPacks = Array.isArray(payload.packs) ? payload.packs : [];
    const normalizedPacks = rawPacks
      .map((p) => normalizeRemotePack(p, catLabelMap))
      .filter((p) => p && p.enabled !== false && catLabelMap.has(p.categoryKey))
      .sort((a, b) => a.sortOrder - b.sortOrder);

    activeCategoriesRef.value = effectiveCats;
    activePacksRef.value = normalizedPacks;
    rebuildPackMap(normalizedPacks);
  }

  catalogVersionRef.value = Number(payload.version || Date.now());
  if (persist && typeof uni !== "undefined" && typeof uni.setStorageSync === "function") {
    try {
      uni.setStorageSync(OFFICIAL_CATALOG_CACHE_KEY, JSON.stringify(payload));
    } catch (_) {}
  }
  return true;
}

export function resetOfficialThemeCatalogToDefaults() {
  maintenanceModeRef.value = false;
  maintenanceMessageRef.value = DEFAULT_MAINTENANCE_MESSAGE;
  activeCategoriesRef.value = [...defaultCategories];
  activePacksRef.value = [...OFFICIAL_THEME_PACKS];
  rebuildPackMap(OFFICIAL_THEME_PACKS);
  catalogVersionRef.value = 0;
  lastSyncedAt = 0;
  inFlightSync = null;
}

// 启动时优先恢复上次同步的远端主题目录缓存，离线也能看到最新类目与主题
try {
  if (typeof uni !== "undefined" && typeof uni.getStorageSync === "function") {
    const cachedRaw = uni.getStorageSync(OFFICIAL_CATALOG_CACHE_KEY);
    if (cachedRaw) {
      const parsed = typeof cachedRaw === "string" ? JSON.parse(cachedRaw) : cachedRaw;
      hydrateOfficialThemeCatalog(parsed, { persist: false });
    }
  }
} catch (_) {}

/**
 * 静默拉取后端官方主题与类目目录（内置防抖与并发合并，失败时静默保留缓存或本地兜底）。
 */
export async function syncOfficialThemeCatalog(fetcher, { force = false } = {}) {
  if (typeof fetcher !== "function") return false;
  const now = Date.now();
  if (!force && lastSyncedAt > 0 && now - lastSyncedAt < SYNC_THROTTLE_MS) {
    return false;
  }
  if (inFlightSync) return inFlightSync;
  inFlightSync = (async () => {
    try {
      const data = await fetcher();
      if (data && typeof data === "object" && (Array.isArray(data.packs) || data.maintenanceMode === true)) {
        hydrateOfficialThemeCatalog(data, { persist: true });
        lastSyncedAt = Date.now();
        return true;
      }
      return false;
    } catch (_) {
      return false;
    } finally {
      inFlightSync = null;
    }
  })();
  return inFlightSync;
}

export function useOfficialThemeCatalog() {
  const categories = computed(() => activeCategoriesRef.value);
  const packs = computed(() => activePacksRef.value);
  const previews = computed(() => listOfficialThemePreviews());
  const maintenanceMode = computed(() => maintenanceModeRef.value);
  const maintenanceMessage = computed(() => maintenanceMessageRef.value);
  return {
    categories,
    packs,
    previews,
    maintenanceMode,
    maintenanceMessage,
    catalogVersion: computed(() => catalogVersionRef.value),
    syncOfficialThemeCatalog,
  };
}

export function getOfficialThemeCategories() {
  return activeCategoriesRef.value;
}

export function getOfficialThemePackByKey(key) {
  return activePackMapRef.value.get(String(key || "").trim().toLowerCase()) || null;
}

export function getAllOfficialThemePacks() {
  return [...activePacksRef.value];
}

export function isOfficialThemeKey(key) {
  return activePackMapRef.value.has(String(key || "").trim().toLowerCase());
}

/**
 * 解析当前生效主题对应的快捷记账弹窗 4 枚主题图标（无对应套系时返回 null，前端回退线性矢量图标）
 */
export function resolveQuickMenuIcons(themeKeyOrSavedId = "", fabImageUrl = "") {
  let pack = getOfficialThemePackByKey(themeKeyOrSavedId);
  if (!pack && fabImageUrl) {
    const raw = String(fabImageUrl);
    pack = activePacksRef.value.find((p) => p.slug && raw.includes(`/official-themes/${p.slug}/`)) || null;
  }
  if (!pack?.quickMenuIcons) return null;
  const opt = { width: 140, height: 140, mode: "lfit", quality: 88 };
  return {
    voice: buildOptimizedImageUrl(pack.quickMenuIcons.voice, opt),
    text: buildOptimizedImageUrl(pack.quickMenuIcons.text, opt),
    manual: buildOptimizedImageUrl(pack.quickMenuIcons.manual, opt),
    template: buildOptimizedImageUrl(pack.quickMenuIcons.template, opt),
    isCircleManual: pack.key === "official-strawberry-bunny",
  };
}

const KNOWN_BG_META = [
  ["summaryGif", "sum_gif", "动图横幅", 0, 100, ""],
  ["posterGif", "pos_gif", "飘雪动图画报", 0, 100, ""],
  ["summary", "sum", "横卡插画", 0, 100, "横卡"],
  ["budget", "bud", "预算大卡", 10, 95, "大卡"],
  ["recent", "rec", "手账大卡", 12, 95, "大卡"],
  ["mini", "mini", "小卡花边", 8, 92, "小卡"],
  ["cat1", "cat1", "小卡插画1", 0, 100, "小卡"],
  ["cat2", "cat2", "小卡插画2", 0, 100, "小卡"],
  ["cat3", "cat3", "小卡插画3", 0, 100, "小卡"],
  ["cat4", "cat4", "小卡插画4", 0, 100, "小卡"],
  ["half1", "half1", "荷塘左卡", 8, 96, "半宽"],
  ["half2", "half2", "荷塘右卡", 8, 96, "半宽"],
  ["meadow", "meadow", "草地双兔", 6, 98, "画报"],
  ["forest", "forest", "森林草坪", 10, 98, "画报"],
  ["mahjong", "mahjong", "好运麻将", 0, 100, "横幅"],
  ["food", "food", "餐饮插画", 0, 100, "小卡"],
  ["travel", "travel", "出行插画", 0, 100, "小卡"],
  ["shopping", "shopping", "购物插画", 0, 100, "小卡"],
  ["life", "life", "日常插画", 0, 100, "小卡"],
  ["wallet", "wallet", "攒钱插画", 0, 100, "小卡"],
  ["leisure", "leisure", "休闲插画", 0, 100, "小卡"],
  ["vault", "vault", "金库插画", 18, 100, "小卡"],
  ["coffee", "coffee", "咖啡插画", 18, 100, "小卡"],
  ["calc", "calc", "算力插画", 22, 100, "小卡"],
  ["portrait", "portrait", "机甲肖像", 24, 100, "小卡"],
];

/**
 * 汇总内置主题素材库（大卡图文背景 / GIF 动图 / 卡通贴纸），供装扮 Dock 为任意卡片一键换图。
 * 优先把当前生效主题的素材排在最前面，且自动兼容数据库新增主题的任意自定义背景键名。
 * 可传入 options.isPackUnlocked(pack) 过滤掉未解锁的付费/需券主题素材，避免免费暴露。
 */
export function listOfficialImageAssets(activeThemeKey = "", options = {}) {
  const activeKey = String(activeThemeKey || "").trim().toLowerCase();
  const isPackUnlocked = typeof options?.isPackUnlocked === "function" ? options.isPackUnlocked : null;
  const visiblePacks = isPackUnlocked
    ? activePacksRef.value.filter((pack) => Boolean(isPackUnlocked(pack)))
    : activePacksRef.value;
  const ordered = [...visiblePacks].sort((a, b) => {
    if (a.key === activeKey) return -1;
    if (b.key === activeKey) return 1;
    return 0;
  });

  const backgrounds = [];
  const stickers = [];

  for (const pack of ordered) {
    const bg = pack.backgrounds || {};
    const seenBgKeys = new Set();
    const addBg = (id, label, url, suggestedMask = 10, suggestedOpacity = 95, tag = "") => {
      if (!url) return;
      const isGif = isGifImageUrl(url);
      backgrounds.push({
        id: `${pack.slug}_${id}`,
        themeKey: pack.key,
        themeName: pack.name,
        label,
        tag: isGif ? "GIF 动图" : tag,
        isGif,
        fit: "cover",
        url,
        thumb: isGif
          ? url
          : buildOptimizedImageUrl(url, { width: 320, height: 200, mode: "fill", quality: 80 }),
        suggestedMask,
        suggestedOpacity,
      });
    };

    for (const [key, id, labelSuffix, mask, opacity, tag] of KNOWN_BG_META) {
      if (bg[key]) {
        seenBgKeys.add(key);
        addBg(id, `${pack.name}·${labelSuffix}`, bg[key], mask, opacity, tag);
      }
    }
    Object.entries(bg).forEach(([k, u]) => {
      if (!seenBgKeys.has(k) && u) {
        addBg(k, `${pack.name}·主题素材`, u, 8, 95, "插画");
      }
    });
    addBg("pos", `${pack.name}·主画报`, pack.posterUrl, 0, 100, "画报");

    const addSticker = (id, label, url, isCircle = false) => {
      if (!url) return;
      const isGif = isGifImageUrl(url);
      stickers.push({
        id: `${pack.slug}_st_${id}`,
        themeKey: pack.key,
        themeName: pack.name,
        label,
        tag: isGif ? "GIF 动图" : "",
        isGif,
        fit: "sticker",
        isCircle,
        url,
        thumb: isGif
          ? url
          : buildOptimizedImageUrl(url, { width: 180, height: 180, mode: "lfit", quality: 84 }),
      });
    };

    if (pack.fabAnimUrl) addSticker("fab_gif", `${pack.name}·灵动挂件`, pack.fabAnimUrl, false);
    const st = pack.stickers || {};
    Object.entries(st).forEach(([k, u]) => {
      const labelMap = {
        berry: "草莓贴纸",
        cake: "草莓蛋糕",
        jar: "星星罐",
        bolt: "能量闪电",
        vault: "金库徽章",
        coffee: "暗夜咖啡",
        summary: "暴富桃桃",
        tea: "奶茶干杯",
        piggy: "投币小猪",
      };
      addSticker(k, labelMap[k] || k, u, pack.slug === "strawberry-bunny" && k === "cake");
    });
  }

  return { backgrounds, stickers };
}

/**
 * 构建单个官方主题套系的完整应用包（全局配色 + 首页 12 列布局与专属图文背景/GIF动图/灵动记账钮）
 * 支持数据库下发的纯数据 cards 数组与本地 buildCards 函数双模式。
 */
export function buildOfficialThemeBundle(packOrKey) {
  const pack = typeof packOrKey === "string" ? getOfficialThemePackByKey(packOrKey) : packOrKey;
  if (!pack) return null;
  const customTheme = {
    bgColor: pack.bgColor,
    bgMode: pack.bgMode || "soft-gradient",
    accentColor: pack.accentColor,
    bgImage: "",
    bgMask: 0,
    activeSavedId: pack.key,
    activeSavedName: pack.name,
  };
  let cards = [];
  if (Array.isArray(pack.cards) && pack.cards.length > 0) {
    cards = pack.cards;
  } else if (typeof pack.buildCards === "function") {
    cards = pack.buildCards(pack);
  }
  const homeLayout = normalizeHomeLayout({
    version: 1,
    fabStyle: "circle",
    fabIcon: "edit",
    fabImage: pack.fabAnimUrl || pack.fabUrl || "",
    fabImageFit: pack.fabImageFit || "sticker",
    cards,
  });
  return { pack, customTheme, homeLayout };
}

/**
 * 构建用于「外观主题」风格分类渲染的展示列表
 */
export function listOfficialThemePreviews() {
  return activePacksRef.value.map((pack) => {
    const def = buildCustomThemeDefinition({
      bgColor: pack.bgColor,
      bgMode: pack.bgMode,
      accentColor: pack.accentColor,
      activeSavedId: pack.key,
      activeSavedName: pack.name,
    });
    return {
      ...def,
      key: pack.key,
      name: pack.name,
      categoryKey: pack.categoryKey,
      category: pack.category,
      badge: pack.badge,
      tagline: pack.tagline,
      swatches: pack.swatches,
      unlockMode: pack.unlockMode || (DEFAULT_FREE_OFFICIAL_PACK_KEYS.has(pack.key) ? "FREE" : "TICKET"),
      priceCents: Number(pack.priceCents || 0),
      isOfficialPack: true,
      posterThumb: buildOptimizedImageUrl(pack.posterUrl, { width: 640, height: 480, mode: "fill", quality: 82 }),
      fabThumb: buildOptimizedImageUrl(pack.fabUrl, { width: 160, height: 160, mode: "lfit", quality: 85 }),
    };
  });
}
