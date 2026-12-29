/** 为自定义导航避开微信右上角的系统胶囊，兼容不同屏宽和状态栏。 */
export function navigationLayout(windowInfo = {}, capsule, hasSystemMenu = false) {
  const windowWidth = Number(windowInfo.windowWidth) || 375;
  const statusBarHeight = Number.isFinite(windowInfo.statusBarHeight) ? windowInfo.statusBarHeight : 20;
  const validCapsule = capsule && capsule.left > 0 && capsule.left < windowWidth && capsule.height > 0;
  const rightInset = validCapsule ? windowWidth - capsule.left + 8 : hasSystemMenu ? 104 : 0;
  const gap = validCapsule ? Math.max(0, capsule.top - statusBarHeight) : 6;
  return { statusBarHeight, navHeight: Math.max(44, validCapsule ? capsule.height + gap * 2 : 44), rightInset };
}

/**
 * 统一读取窗口尺寸与胶囊位置（优先使用 wx/uni.getWindowInfo 替代已废弃的 getSystemInfo）。
 */
export function readNavigationLayout(options = {}) {
  const hasSystemMenu = options.hasSystemMenu ?? (typeof wx !== "undefined");
  let info = { statusBarHeight: 20, windowWidth: 375, windowHeight: 760 };
  try {
    if (typeof uni !== "undefined" && typeof uni.getWindowInfo === "function") {
      info = uni.getWindowInfo() || info;
    } else if (typeof wx !== "undefined" && typeof wx.getWindowInfo === "function") {
      info = wx.getWindowInfo() || info;
    } else if (typeof uni !== "undefined" && typeof uni.getSystemInfoSync === "function") {
      info = uni.getSystemInfoSync() || info;
    }
  } catch (_) {}
  let capsule;
  try {
    if (typeof uni !== "undefined" && typeof uni.getMenuButtonBoundingClientRect === "function") {
      capsule = uni.getMenuButtonBoundingClientRect();
    } else if (typeof wx !== "undefined" && typeof wx.getMenuButtonBoundingClientRect === "function") {
      capsule = wx.getMenuButtonBoundingClientRect();
    }
  } catch (_) {}
  const layout = navigationLayout(info, capsule, hasSystemMenu);
  return {
    ...layout,
    windowWidth: Number(info?.windowWidth) || 375,
    windowHeight: Number(info?.windowHeight) || 760,
  };
}
