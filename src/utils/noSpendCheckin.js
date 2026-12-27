import { getAllOfficialThemePacks, getOfficialThemePackByKey } from "./officialThemes.js";
import { buildOptimizedImageUrl } from "./imageOptimize.js";

export const NO_SPEND_MAKEUP_WINDOW_DAYS = 3;

export const NO_SPEND_REASON_OPTIONS = [
  { key: "home", emoji: "🏠", label: "宅家充电", fullLabel: "🏠 宅家充电" },
  { key: "cook", emoji: "🍳", label: "自己做饭", fullLabel: "🍳 自己做饭" },
  { key: "restraint", emoji: "🧘", label: "理性克制", fullLabel: "🧘 理性克制" },
  { key: "treat", emoji: "🎁", label: "有人请客", fullLabel: "🎁 有人请客" },
];

export function getNoSpendReasonMeta(tag) {
  const key = String(tag || "").trim().toLowerCase();
  if (!key) return null;
  return NO_SPEND_REASON_OPTIONS.find((item) => item.key === key) || null;
}

export function getNoSpendReasonLabel(tag) {
  const meta = getNoSpendReasonMeta(tag);
  return meta ? meta.fullLabel : "";
}

function parseIsoDayStart(iso) {
  const parts = String(iso || "").split("-").map(Number);
  if (parts.length !== 3 || !parts[0] || !parts[1] || !parts[2]) return null;
  return new Date(parts[0], parts[1] - 1, parts[2], 0, 0, 0, 0);
}

/**
 * 判断 dateISO 是否处于允许打无消费卡的窗口内：今天以及近 3 天（diffDays ∈ [0, 3]）。
 */
export function getNoSpendDateEligibility(dateISO, todayISO) {
  const target = parseIsoDayStart(dateISO);
  const today = parseIsoDayStart(todayISO);
  if (!target || !today) {
    return { eligible: false, diffDays: 999, isToday: false, reason: "日期无效" };
  }
  const diffDays = Math.round((today.getTime() - target.getTime()) / 86400000);
  if (diffDays < 0) {
    return { eligible: false, diffDays, isToday: false, reason: "不能提前为未来日期打卡哦" };
  }
  if (diffDays > NO_SPEND_MAKEUP_WINDOW_DAYS) {
    return {
      eligible: false,
      diffDays,
      isToday: false,
      reason: `仅支持今天及近 ${NO_SPEND_MAKEUP_WINDOW_DAYS} 天补打无消费卡`,
    };
  }
  return { eligible: true, diffDays, isToday: diffDays === 0, reason: "" };
}

/**
 * 按主题 slug / 关键词匹配专属角色鼓励人设与语料库（直接复用官方主题已有的 fabAnimUrl / fabUrl）。
 */
const PERSONA_PROFILES = [
  {
    match: ["line-puppy", "line-puppy-diary"],
    name: "线条小狗 · 小白摇尾巴夸夸你",
    badge: "🐾 汪汪守财小卫士",
    quotes: [
      "汪！今天一分钱都没花也太棒啦，奖励你一颗小肉骨头，继续一起攒钱呀～",
      "贴贴！管住手手的一天好厉害，小白已经帮你把连续记账天数稳稳接住啦！",
      "呼噜呼噜～不花钱的日子也很闪闪发光，明天也要记得来找小白打卡哦！",
    ],
  },
  {
    match: ["breeze-sponge", "undersea-buddy-cp"],
    name: "海绵宝宝 · 比奇堡元气鼓励",
    badge: "🫧 比奇堡省钱大师",
    quotes: [
      "我准备好了！今天居然实现了零消费，你简直是比奇堡最厉害的攒钱大师！",
      "耶！派大星都在为你鼓掌啦，今天钱包鼓鼓的，连续记账天数稳稳 +1！",
      "蟹老板看到你今天一分没花，都要忍不住给你发一枚金色贝壳勋章啦～",
    ],
  },
  {
    match: ["maruko-sakura", "vintage-sakura-girl"],
    name: "樱桃小丸子 · 放学后的温柔肯定",
    badge: "🌸 樱花攒钱小达人",
    quotes: [
      "哇～今天居然连零嘴都没买！小丸子佩服得五体投地，省下的钱离布丁又近一步啦！",
      "嘿嘿，其实不花钱也能过得很开心对吧？爷爷一定也要给你写一首夸夸俳句！",
      "坚持打卡的你闪闪发光呀，今天也乖乖守住了小钱包，给自己点个大大的赞～",
    ],
  },
  {
    match: ["hanli-sword-immortal"],
    name: "韩立 · 稳健攒灵石心法",
    badge: "⚔️ 灵石分毫未损",
    quotes: [
      "道友定力非凡，今日灵石分毫未损，距筑基小目标又进了一步。",
      "修行贵在细水长流，今日无耗且不忘留痕，此等心性实属难得。",
      "财侣法地，财为首重。今日守财有道，连续修行天数已为你续上！",
    ],
  },
  {
    match: ["chiikawa"],
    name: "吉伊卡哇 · 软糯贴贴夸夸",
    badge: "🍡 努力攒钱小可爱",
    quotes: [
      "哇呀～今天一分钱都没有花，真的超级超级厉害呢！一起开心转圈圈！",
      "呜哇！守住小钱包的你太优秀啦，连续记账稳稳接力，奖励一颗大布丁～",
      "哪怕今天没有消费也认真来打个卡，这就是最棒的习惯呀！",
    ],
  },
  {
    match: ["strawberry-bunny"],
    name: "草莓奶油兔 · 甜甜夸夸你",
    badge: "🍓 奶油罐满格",
    quotes: [
      "蹦蹦跳跳来给你送草莓啦！今天零消费超自律，钱包甜度拉满～",
      "小兔竖起耳朵听见啦——今天一分没花，连续记账稳稳续上！",
      "克制住买买买的冲动太棒了，省下来的钱慢慢变成更喜欢的宝贝吧～",
    ],
  },
  {
    match: ["cream-cloud-sheep"],
    name: "奶油云朵羊 · 软绵绵夸奖",
    badge: "☁️ 云朵轻盈守财日",
    quotes: [
      "咩～今天像云朵一样轻盈，没有多余开销，心情和钱包都软乎乎的！",
      "乖乖来打无消费卡的你超认真，小羊给你盖一个松软的今日通关章～",
      "不花钱的慢生活也很治愈呀，明天继续一起温柔记账吧！",
    ],
  },
  {
    match: ["obsidian-cyber-cat"],
    name: "黑金机甲猫 · 资产护盾已启动",
    badge: "⚡ 零损耗防御成功",
    quotes: [
      "滴——今日消费护盾 100% 完好，零支出达成，财富能量条持续充能中！",
      "喵！理性消费协议执行满分，连续记账链路已锁定，继续保持节奏。",
      "黑金金库今日零流出，指挥官的克制力堪称顶级水准！",
    ],
  },
  {
    match: ["xmas-jingle-hearth", "xmas-kawaii-party", "xmas-ginger-bear", "xmas-snow-cabin"],
    name: "圣诞暖炉伙伴 · 节日叮当夸奖",
    badge: "🎄 暖冬攒钱小礼物",
    quotes: [
      "叮叮当～今天一分没花，像往圣诞袜里悄悄多存了一份惊喜礼物！",
      "壁炉暖暖的，钱包也鼓鼓的！今日无消费打卡成功，好运持续派送中～",
      "姜饼小熊举起小星星为你喝彩：坚持记账的每一天都很闪耀！",
    ],
  },
  {
    match: ["ink-jiangnan"],
    name: "青绿江南 · 烟雨清欢手记",
    badge: "🎋 清简度日",
    quotes: [
      "一盏清茶，半日闲暇，今日分文未耗，心境自在而盈满。",
      "细水长流见初心，无消费日亦留青墨一笔，连续坚持再添一程。",
      "江南烟雨缓，积跬步以致千里，今日守财有度，甚好。",
    ],
  },
  {
    match: ["sunlit-meadow", "forest-pond-pups", "whitewall-rose"],
    name: "田野森系伙伴 · 阳光治愈夸夸",
    badge: "🌿 轻盈零消费日",
    quotes: [
      "迎着微风和阳光，今天没有花一分钱，反而收获了满满的松弛感呢～",
      "森林里的小芽又长高了一点，你的连续记账天数也稳稳 +1 啦！",
      "不慌不忙过好今天，认真打卡的你正在把生活打理得闪闪发光～",
    ],
  },
  {
    match: ["cheese-peach-cp", "lucky-pink-duo", "macaron-dessert-house"],
    name: "甜系暴富萌宠 · 双倍好运加持",
    badge: "🍑 暴富进度条 +1",
    quotes: [
      "叮咚！今天零消费达成，暴富小存钱罐又偷偷变重了一点点～",
      "两只小可爱一起给你比心！坚持记录每一天，好运和存款都会奔你而来！",
      "管住手就是赚到，今天也是甜甜的省钱冠军呀～",
    ],
  },
  {
    match: ["travel-doodle-bear", "iceblue-penguin"],
    name: "涂鸦小旅伴 · 轻松攒旅费",
    badge: "🧳 梦想基金储备日",
    quotes: [
      "今天零消费通关！省下的每一笔小钱，都在悄悄帮你攒下一次出发的机票～",
      "摇摇晃晃来击个掌！今天也稳稳守住了连续记账纪录，超棒的！",
      "自由的底气来自每一天的清醒自律，给你盖一枚旅行邮戳印章！",
    ],
  },
];

const FALLBACK_PERSONA = {
  name: "小脑瓜记账伙伴 · 暖心鼓励",
  badge: "🌱 今日零消费达成",
  quotes: [
    "今天一分钱都没花也记得来打卡，这份清醒和自律真的超级棒！",
    "省下的每一块钱，都是给未来自己留下的底气，连续记账稳稳 +1！",
    "消费有度、记账有痕，今天的你把生活节奏拿捏得刚刚好～",
    "没有支出也认真留下一笔记录，坚持记账的好习惯正在慢慢发光！",
  ],
};

function findMatchedOfficialPack(themeKeyOrSavedId = "", fabImageUrl = "") {
  const direct = getOfficialThemePackByKey(themeKeyOrSavedId);
  if (direct) return direct;
  const rawFab = String(fabImageUrl || "").trim();
  const packs = getAllOfficialThemePacks();
  if (rawFab) {
    const byUrl = packs.find((p) => p?.slug && rawFab.includes(`/official-themes/${p.slug}/`));
    if (byUrl) return byUrl;
  }
  const keyLower = String(themeKeyOrSavedId || "").trim().toLowerCase();
  if (keyLower) {
    const bySlug = packs.find(
      (p) => p?.slug && (keyLower === p.slug || keyLower === `official-${p.slug}` || keyLower.includes(p.slug))
    );
    if (bySlug) return bySlug;
  }
  return null;
}

function matchPersonaProfile(slug = "", name = "", categoryKey = "") {
  const s = String(slug || "").toLowerCase();
  const n = String(name || "").toLowerCase();
  if (s) {
    const exact = PERSONA_PROFILES.find((p) => p.match.some((m) => s === m || s.includes(m)));
    if (exact) return exact;
  }
  if (n.includes("小狗") || n.includes("奶汪")) return PERSONA_PROFILES[0];
  if (n.includes("海绵") || n.includes("派大星") || n.includes("海星")) return PERSONA_PROFILES[1];
  if (n.includes("丸子") || n.includes("樱花少女")) return PERSONA_PROFILES[2];
  if (n.includes("韩立") || n.includes("剑尊") || n.includes("修仙")) return PERSONA_PROFILES[3];
  if (n.includes("吉伊") || n.includes("卡哇")) return PERSONA_PROFILES[4];
  if (n.includes("草莓") || n.includes("兔")) return PERSONA_PROFILES[5];
  if (n.includes("云朵") || n.includes("羊")) return PERSONA_PROFILES[6];
  if (n.includes("机甲") || n.includes("赛博") || n.includes("猫")) return PERSONA_PROFILES[7];
  if (n.includes("圣诞") || n.includes("雪屋") || categoryKey === "festival") return PERSONA_PROFILES[8];
  if (n.includes("江南") || n.includes("水墨")) return PERSONA_PROFILES[9];
  if (categoryKey === "scenic") return PERSONA_PROFILES[10];
  if (categoryKey === "sweet") return PERSONA_PROFILES[11];
  if (categoryKey === "cartoon") return PERSONA_PROFILES[12];
  return FALLBACK_PERSONA;
}

/**
 * 解析当前主题对应的无消费打卡鼓励角色、贴纸图与语料列表。
 */
export function resolveThemeCheckinPersona({
  themeKey = "",
  activeSavedId = "",
  fabImageUrl = "",
  themeName = "",
  streakDays = 0,
  monthNoSpendDays = 0,
  isMakeup = false,
} = {}) {
  const pack =
    findMatchedOfficialPack(themeKey, fabImageUrl) ||
    findMatchedOfficialPack(activeSavedId, fabImageUrl);

  const slug = pack?.slug || "";
  const resolvedName = pack?.name || themeName || "";
  const profile = matchPersonaProfile(slug, resolvedName, pack?.categoryKey || "");

  let avatarUrl = "";
  let isAnimated = false;
  if (pack?.fabAnimUrl) {
    avatarUrl = pack.fabAnimUrl;
    isAnimated = true;
  } else if (pack?.fabUrl) {
    avatarUrl = buildOptimizedImageUrl(pack.fabUrl, { width: 240, height: 240, mode: "lfit", quality: 90 });
  } else if (fabImageUrl) {
    avatarUrl = String(fabImageUrl).trim();
  }

  const quotes = [...profile.quotes];
  const streak = Math.max(0, Number(streakDays || 0));
  const mDays = Math.max(0, Number(monthNoSpendDays || 0));

  // 里程碑特殊彩蛋语料优先插到前面
  if (isMakeup) {
    quotes.unshift("补打无消费卡成功！还好记得把那天的自律补记回来，连续记账天数稳稳接上啦～");
  } else if ([7, 14, 21, 30, 50, 100, 180, 365].includes(streak)) {
    quotes.unshift(`解锁「连续坚持 ${streak} 天」里程碑！今天用一次超棒的零消费为它加冕，太为你骄傲啦！`);
  } else if (mDays === 5 || mDays === 10 || mDays === 15) {
    quotes.unshift(`本月已经达成第 ${mDays} 个无消费日啦！积少成多的力量超惊人，继续闪闪发光吧～`);
  }

  return {
    slug,
    packName: resolvedName,
    personaName: profile.name,
    badge: isMakeup ? "✨ 补卡续签成功" : profile.badge,
    avatarUrl,
    isAnimated,
    quotes,
  };
}
