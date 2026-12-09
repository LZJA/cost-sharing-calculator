<template>
  <view class="echarts-wrap" :style="{ width: width > 0 ? `${width}px` : '100%', height: `${height}px` }">
    <ec-canvas
      class="echarts-canvas-host"
      :canvas-id="canvasId"
      :width="width"
      :height="height"
      :ec="ec"
    />
  </view>
</template>

<script setup>
import { ref, reactive, watch, onBeforeUnmount } from 'vue'
import * as echarts from './echarts.min.js'
import ecCanvas from '@/components/ec-canvas/ec-canvas.vue'

const props = defineProps({
  option: {
    type: Object,
    default: () => ({})
  },
  canvasId: {
    type: String,
    default: () => 'echarts-' + Math.random().toString(36).substring(2, 9)
  },
  // 0 表示自适应容器宽度
  width: {
    type: Number,
    default: 0
  },
  height: {
    type: Number,
    default: 300
  }
})

const emit = defineEmits(['ready', 'click', 'legendselectchanged', 'dataZoom', 'restore', 'finished'])

// 非响应式持有 ECharts 实例，避免 Vue 3 ref() 深度 Proxy 劫持导致重绘与交互卡顿
let echartsInstance = null
const isReady = ref(false)

const ec = reactive({
  onInit: initChart
})

function initChart(canvas, width, height, dpr) {
  if (echartsInstance) {
    try {
      echartsInstance.dispose()
    } catch (_) {}
    echartsInstance = null
  }

  const chart = echarts.init(canvas, null, {
    width,
    height,
    devicePixelRatio: dpr
  })

  echartsInstance = chart
  canvas.setChart(chart)

  if (props.option && Object.keys(props.option).length) {
    chart.setOption(props.option, true)
  }

  chart.on('click', (params) => emit('click', params))
  chart.on('legendselectchanged', (params) => emit('legendselectchanged', params))
  chart.on('dataZoom', (params) => emit('dataZoom', params))
  chart.on('restore', (params) => emit('restore', params))
  chart.on('finished', () => {
    isReady.value = true
    emit('finished')
  })

  isReady.value = true
  emit('ready', chart)
  return chart
}

const setOption = (option, notMerge = true, lazyUpdate = false) => {
  if (echartsInstance && option && Object.keys(option).length) {
    echartsInstance.setOption(option, notMerge, lazyUpdate)
  }
}

const clear = () => {
  if (echartsInstance) {
    echartsInstance.clear()
  }
}

const dispose = () => {
  if (echartsInstance) {
    try {
      echartsInstance.dispose()
    } catch (_) {}
    echartsInstance = null
    isReady.value = false
  }
}

// 浅监听 option 引用变化（computed 每次变更返回新对象），避免 deep: true 递归遍历整棵配置树
watch(() => props.option, (newOption) => {
  if (isReady.value && newOption && Object.keys(newOption).length) {
    setOption(newOption, true)
  }
})

onBeforeUnmount(() => {
  dispose()
})

defineExpose({
  getChart: () => echartsInstance,
  setOption,
  clear,
  dispose
})
</script>

<style>
:host {
  display: block;
  width: 100%;
}
</style>

<style lang="scss" scoped>
.echarts-wrap {
  display: block;
  width: 100%;
}
.echarts-canvas-host {
  display: block;
  width: 100%;
  height: 100%;
}
</style>
