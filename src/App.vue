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
    await new Promise((resolve, reject) => {
      // 初始化云开发
      if (wx.cloud) {
        wx.cloud.init({
          env: "prod-0gko48kec6190500", // 替换为您的云托管环境ID
          traceUser: true,
        });
        console.log("云开发初始化成功");
        resolve();
      } else {
        console.error("请使用 2.2.3 或以上的基础库以使用云能力");
        reject();
      }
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
