<template>
  <view class="echarts-bar-chart">
    <ECharts :canvas-id="canvasId" :option="chartOption" :height="300" />
  </view>
</template>

<script setup>
import { computed, ref } from "vue";
import ECharts from "./ECharts.vue";
import { buildBarChartOption } from "../utils/chartOptions.js";
import { useAppTheme } from "@/utils/theme.js";

const props = defineProps({
  data: { type: Object, default: () => ({}) },
});

const { theme, isDarkTheme } = useAppTheme();
const canvasId = ref("barChart-" + Date.now());
const chartOption = computed(() =>
  buildBarChartOption(props.data, {
    isDark: isDarkTheme.value,
    accentColor: theme.value.accentSolid,
    textSub: theme.value.textSub,
    textMuted: theme.value.textMuted,
  }),
);
</script>

<style lang="scss" scoped>
.echarts-bar-chart {
  width: 100%;
  min-height: 600rpx;
  display: flex;
  justify-content: center;
  align-items: center;
}
</style>
