import { getCurrentInstance, nextTick, ref } from "vue";

/**
 * 横向 scroll-view 点击项自动平滑居中 Composable。
 * 兼容微信小程序与 H5，处理 scroll-left 同值不触发动画的边界。
 */
export function useScrollCenter(scrollSelector, { instance = null } = {}) {
  const vm = instance || getCurrentInstance();
  const scrollLeft = ref(0);
  let actualScrollLeft = 0;

  const onScroll = (e) => {
    actualScrollLeft = Number(e?.detail?.scrollLeft || 0);
  };

  const centerById = (itemId) => {
    if (!itemId) return;
    nextTick(() => {
      try {
        if (typeof uni === "undefined" || typeof uni.createSelectorQuery !== "function") return;
        const query = uni.createSelectorQuery();
        if (vm?.proxy) query.in(vm.proxy);
        query.select(scrollSelector).boundingClientRect();
        query.select(scrollSelector).scrollOffset();
        query.select(`#${itemId}`).boundingClientRect();
        query.exec((res) => {
          const sr = res?.[0];
          const so = res?.[1];
          const ir = res?.[2];
          if (!sr || !ir || !sr.width) return;
          const cur = so?.scrollLeft ?? actualScrollLeft;
          const center = cur + (ir.left - sr.left) + ir.width / 2;
          const target = Math.max(0, Math.round(center - sr.width / 2));
          scrollLeft.value = target === scrollLeft.value ? target + 0.1 : target;
        });
      } catch (_) {}
    });
  };

  return {
    scrollLeft,
    onScroll,
    centerById,
  };
}
