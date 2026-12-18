/**
 * 微信一次性订阅消息辅助模块（每晚记账提醒 + 共享账本同伴动态提醒）。
 * 注意：wx/uni.requestSubscribeMessage 必须在用户点击事件回调中同步触发，不能先 await 接口再调用。
 */

export const DEFAULT_DAILY_TEMPLATE_ID = "CvUvTT4ecdTn-vAZBYq-Y16NoxGlmdqeHrpr9fmg7Us";
export const DEFAULT_PARTNER_TEMPLATE_ID = "1I4jZoiqd5arV8BkgsoM4URgmFb47hg3tqXfY37wzJA";

export const DAILY_REMIND_TIME_OPTIONS = [
  { label: "20:00", hour: 20, minute: 0 },
  { label: "20:30", hour: 20, minute: 30 },
  { label: "21:00", hour: 21, minute: 0 },
  { label: "21:30", hour: 21, minute: 30 },
  { label: "22:00", hour: 22, minute: 0 },
];

export const createDefaultReminderPrefs = () => ({
  enabled: true,
  dailyTemplateId: DEFAULT_DAILY_TEMPLATE_ID,
  partnerTemplateId: DEFAULT_PARTNER_TEMPLATE_ID,
  dailyReminderEnabled: false,
  dailyRemindHour: 21,
  dailyRemindMinute: 0,
  dailyQuota: 0,
  partnerNotifyEnabled: false,
  partnerQuota: 0,
  partnerCooldownMinutes: 30,
});

export const formatRemindTime = (hour = 21, minute = 0) => {
  const h = String(Math.max(0, Math.min(23, Number(hour) || 0))).padStart(2, "0");
  const m = String(Math.max(0, Math.min(59, Number(minute) || 0))).padStart(2, "0");
  return `${h}:${m}`;
};

export const normalizeSubscribeResults = (rawRes, tmplIds = []) => {
  const results = {};
  if (!rawRes || typeof rawRes !== "object") return results;
  for (const id of tmplIds) {
    if (!id) continue;
    const status = rawRes[id];
    if (typeof status === "string" && status) {
      results[id] = status;
    }
  }
  return results;
};

export const countAcceptedTemplates = (results, tmplIds = []) => {
  if (!results || typeof results !== "object") return 0;
  return tmplIds.filter((id) => id && results[id] === "accept").length;
};

/**
 * 同步发起微信一次性订阅弹窗，返回一个 Promise（调用点本身必须在点击事件同步栈中执行）。
 */
export const requestWechatSubscribe = (tmplIds = []) => {
  const validIds = Array.from(new Set((tmplIds || []).filter((id) => typeof id === "string" && id.trim())));
  if (!validIds.length) {
    return Promise.resolve({ ok: false, results: {}, error: "暂未配置订阅模板" });
  }
  if (typeof uni === "undefined" || typeof uni.requestSubscribeMessage !== "function") {
    return Promise.resolve({ ok: false, results: {}, error: "当前环境不支持微信订阅消息" });
  }
  return new Promise((resolve) => {
    uni.requestSubscribeMessage({
      tmplIds: validIds,
      success: (res) => {
        const results = normalizeSubscribeResults(res, validIds);
        resolve({ ok: true, results, raw: res, error: "" });
      },
      fail: (err) => {
        resolve({
          ok: false,
          results: {},
          error: err?.errMsg || "订阅授权未完成",
          errCode: err?.errCode,
        });
      },
    });
  });
};
