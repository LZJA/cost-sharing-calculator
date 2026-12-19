<template>
  <view class="echarts-combo-chart">
    <ECharts :canvas-id="canvasId" :option="chartOption" :height="300" />
  </view>
</template>

<script setup>
import { computed, ref } from "vue";
import ECharts from "./ECharts.vue";
import { buildComboChartOption } from "../utils/chartOptions.js";
import { useAppTheme } from "@/utils/theme.js";

const props = defineProps({
  data: { type: Object, default: () => ({}) },
});

const { theme, isDarkTheme } = useAppTheme();
const canvasId = ref("comboChart-" + Date.now());
const chartOption = computed(() =>
  buildComboChartOption(props.data, {
    isDark: isDarkTheme.value,
    accentColor: theme.value.accentSolid,
    textSub: theme.value.textSub,
    textMuted: theme.value.textMuted,
  }),
);
</script>

<style lang="scss" scoped>
.echarts-combo-chart {
  width: 100%;
  min-height: 600rpx;
  display: flex;
  justify-content: center;
  align-items: center;
}
</style>
