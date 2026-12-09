<template>
  <view class="echarts-bar-chart">
    <ECharts :canvas-id="canvasId" :option="chartOption" :height="300" />
  </view>
</template>

<script setup>
import { computed, ref } from "vue";
import ECharts from "./ECharts.vue";
import { buildBarChartOption } from "../utils/chartOptions.js";

const props = defineProps({
  data: { type: Object, default: () => ({}) },
});

const canvasId = ref("barChart-" + Date.now());
const chartOption = computed(() => buildBarChartOption(props.data));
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
