<template>
  <view class="echarts-combo-chart">
    <ECharts :canvas-id="canvasId" :option="chartOption" :height="300" />
  </view>
</template>

<script setup>
import { computed, ref } from "vue";
import ECharts from "./ECharts.vue";
import { buildComboChartOption } from "../utils/chartOptions.js";

const props = defineProps({
  data: { type: Object, default: () => ({}) },
});

const canvasId = ref("comboChart-" + Date.now());
const chartOption = computed(() => buildComboChartOption(props.data));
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
