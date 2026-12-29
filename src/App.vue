<script>
import { setAccountWhitelistSync, startAccountSession } from "@/api/costSharingApi.js";
import { flushAnalytics, trackAppOpen } from "@/utils/analytics.js";
import { refreshClientEnv, setClientEnvAccountWhitelist } from "@/utils/clientEnv.js";
import { captureReferralFromQuery } from "@/utils/referral.js";
import { getStoredThemeKey, syncThemeSystemChrome } from "@/utils/theme.js";

setAccountWhitelistSync(setClientEnvAccountWhitelist);
export default {
  onLaunch: async function (options) {
    refreshClientEnv(options);
    captureReferralFromQuery(options?.query);
    startAccountSession();
    syncThemeSystemChrome(getStoredThemeKey(), { includeTabBar: true });
    await new Promise((resolve) => {
      // 初始化云开发（图片已支持阿里云 OSS 直传，云能力缺失时静默降级不抛未捕获异常）
      if (typeof wx !== "undefined" && wx?.cloud) {
        wx.cloud.init({
          env: "prod-0gko48kec6190500", // 替换为您的云托管环境ID
          traceUser: true,
        });
      }
      resolve();
    });
  },
  onShow: function (options) {
    console.log("App Show");
    refreshClientEnv(options);
    captureReferralFromQuery(options?.query);
    trackAppOpen(options?.scene);
  },
  onHide: function () {
    console.log("App Hide");
    flushAnalytics();
  },
};
</script>

<style lang="scss">
/*每个页面公共css */
@import "@/static/iconfont/iconfont.css";
@import "@/styles/theme-global.scss";
@import "@/styles/sheet-base.scss";
/* 全局样式 */
page {
  background: transparent;
  min-height: 100vh;
  font-family:
    -apple-system, BlinkMacSystemFont, "Segoe UI", "Microsoft YaHei", "SimHei",
    sans-serif;
  box-sizing: border-box;
}

/* 重置样式 - 微信小程序兼容 */
view,
scroll-view,
text,
button,
input,
textarea,
image,
picker {
  box-sizing: border-box;
}
</style>
