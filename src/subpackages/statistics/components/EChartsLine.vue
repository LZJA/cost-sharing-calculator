<template>
  <view class="echarts-line-chart">
    <ECharts :canvas-id="canvasId" :option="chartOption" :height="300" />
  </view>
</template>

<script setup>
import { computed, ref } from "vue";
import ECharts from "./ECharts.vue";
import { buildLineChartOption } from "../utils/chartOptions.js";

const props = defineProps({
  data: { type: Object, default: () => ({}) },
});

const canvasId = ref("lineChart-" + Date.now());
const chartOption = computed(() => buildLineChartOption(props.data));
</script>

<style lang="scss" scoped>
.echarts-line-chart {
  width: 100%;
  min-height: 600rpx;
  display: flex;
  justify-content: center;
  align-items: center;
}
</style>
