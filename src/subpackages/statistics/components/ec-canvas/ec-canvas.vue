<template>
  <canvas
    v-if="isUseNewCanvas"
    type="2d"
    class="ec-canvas"
    :canvas-id="canvasId"
    :id="canvasId"
    :style="canvasStyle"
    @touchstart="touchStart"
    @touchmove="touchMove"
    @touchend="touchEnd"
    @touchcancel="touchEnd"
  ></canvas>
  <canvas
    v-else
    class="ec-canvas"
    :canvas-id="canvasId"
    :id="canvasId"
    :style="canvasStyle"
    @touchstart="touchStart"
    @touchmove="touchMove"
    @touchend="touchEnd"
    @touchcancel="touchEnd"
  ></canvas>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, getCurrentInstance } from 'vue'
import WxCanvas from './wx-canvas.js'

const props = defineProps({
  canvasId: {
    type: String,
    default: 'ec-canvas'
  },
  // 0 表示自适应父容器 100% 宽度，避免固定 375px 在卡片内溢出
  width: {
    type: Number,
    default: 0
  },
  height: {
    type: Number,
    default: 300
  },
  ec: {
    type: Object,
    default: () => ({})
  },
  forceUseOldCanvas: {
    type: Boolean,
    default: false
  }
})

const fallbackWidth = ref(0)

const canvasStyle = computed(() => {
  const effectiveWidth = props.width > 0 ? props.width : fallbackWidth.value
  return {
    display: 'block',
    width: effectiveWidth > 0 ? `${effectiveWidth}px` : '100%',
    height: `${props.height}px`
  }
})

const getDefaultCanvasWidth = () => {
  try {
    const info = typeof wx !== 'undefined' && typeof wx.getWindowInfo === 'function'
      ? wx.getWindowInfo()
      : uni.getSystemInfoSync()
    const winW = Number(info?.windowWidth || 375)
    // 扣除页面左右边距(24rpx*2)与卡片内边距(24rpx*2)，保证任意屏宽自适应且不溢出
    return Math.max(260, Math.floor(winW - 48))
  } catch (_) {
    return 320
  }
}

// 仅模板需要的状态保持响应式；ECharts 实例与 Canvas 节点绝不放进 Vue ref，避免深度 Proxy 拖垮交互性能
const isUseNewCanvas = ref(false)
let canvasNode = null
let chart = null
let ctx = null
let lastMoveTime = 0
let pendingMoveTimer = null
let pendingMoveEvent = null

const MOVE_THROTTLE_MS = 32
const instance = getCurrentInstance()

const getRenderDpr = () => {
  try {
    const info = typeof wx !== 'undefined' && typeof wx.getWindowInfo === 'function'
      ? wx.getWindowInfo()
      : uni.getSystemInfoSync()
    const rawDpr = Number(info?.pixelRatio || 2)
    // 高分屏 3x/3.5x 下 Canvas 2D 像素量翻倍以上，限制在 2 以内兼顾清晰度与帧率
    return Math.min(Math.max(rawDpr, 1), 2)
  } catch (_) {
    return 2
  }
}

const checkIsUseNewCanvas = () => {
  if (props.forceUseOldCanvas) return false
  try {
    const appBaseInfo = wx.getAppBaseInfo()
    const SDKVersion = appBaseInfo.SDKVersion
    const [major, minor, patch] = SDKVersion.split('.').map((n) => parseInt(n, 10))
    if (major > 2) return true
    if (major === 2 && minor > 9) return true
    if (major === 2 && minor === 9 && patch >= 0) return true
  } catch (_) {
    return false
  }
  return false
}

const init = (callback) => {
  try {
    const appBaseInfo = wx.getAppBaseInfo()
    const [major, minor, patch] = appBaseInfo.SDKVersion.split('.').map((n) => parseInt(n, 10))
    const isValid = major > 2 || (major === 2 && minor > 9) || (major === 2 && minor === 9 && patch >= 0)
    if (!isValid) {
      console.error('微信基础库版本过低，需大于等于 2.9.0 版本。')
      return
    }
  } catch (_) {}

  const query = uni.createSelectorQuery().in(instance)
  const dpr = getRenderDpr()

  if (isUseNewCanvas.value) {
    query
      .select('.ec-canvas')
      .fields({ node: true, size: true })
      .exec((res) => {
        if (!res || !res[0] || !res[0].node) {
          console.error('[ec-canvas] 未获取到 canvas 节点')
          return
        }

        const node = res[0].node
        const measuredWidth = Number(res[0].width || 0)
        const measuredHeight = Number(res[0].height || 0)
        const renderWidth = measuredWidth >= 40 ? measuredWidth : (props.width > 0 ? props.width : getDefaultCanvasWidth())
        const renderHeight = measuredHeight >= 40 ? measuredHeight : (props.height || 300)
        if (measuredWidth < 40 && props.width <= 0) {
          fallbackWidth.value = renderWidth
        }
        canvasNode = node
        const canvasContext = node.getContext('2d')
        const canvas = new WxCanvas(canvasContext, props.canvasId, true, node)
        ctx = canvas

        if (typeof callback === 'function') {
          chart = callback(canvas, renderWidth, renderHeight, dpr)
        } else if (props.ec && props.ec.onInit) {
          chart = props.ec.onInit(canvas, renderWidth, renderHeight, dpr)
        }
      })
  } else {
    query
      .select('.ec-canvas')
      .boundingClientRect((res) => {
        if (!res) {
          console.error('未获取到 canvas 信息')
          return
        }
        const canvasContext = uni.createCanvasContext(props.canvasId, instance)
        const canvas = new WxCanvas(canvasContext, props.canvasId, false)
        ctx = canvas

        const measuredWidth = Number(res.width || 0)
        const measuredHeight = Number(res.height || 0)
        const renderWidth = measuredWidth >= 40 ? measuredWidth : (props.width > 0 ? props.width : getDefaultCanvasWidth())
        const renderHeight = measuredHeight >= 40 ? measuredHeight : (props.height || 300)
        if (measuredWidth < 40 && props.width <= 0) {
          fallbackWidth.value = renderWidth
        }
        if (typeof callback === 'function') {
          chart = callback(canvas, renderWidth, renderHeight, dpr)
        } else if (props.ec && props.ec.onInit) {
          chart = props.ec.onInit(canvas, renderWidth, renderHeight, dpr)
        }
      })
      .exec()
  }
}

const canvasToTempFilePath = (opt) => {
  if (isUseNewCanvas.value) {
    const query = uni.createSelectorQuery().in(instance)
    query
      .select('.ec-canvas')
      .fields({ node: true, size: true })
      .exec((res) => {
        const node = res?.[0]?.node
        if (!node) return
        opt.canvas = node
        uni.canvasToTempFilePath(opt)
      })
  } else {
    if (!opt.canvasId) {
      opt.canvasId = props.canvasId
    }
    ctx.draw(true, () => {
      uni.canvasToTempFilePath(opt, instance)
    })
  }
}

const getTouchPoint = (touch) => ({
  zrX: typeof touch?.x === 'number' ? touch.x : (touch?.clientX || 0),
  zrY: typeof touch?.y === 'number' ? touch.y : (touch?.clientY || 0),
  preventDefault: () => {},
  stopPropagation: () => {},
  stopImmediatePropagation: () => {}
})

const clearPendingMove = () => {
  if (pendingMoveTimer) {
    clearTimeout(pendingMoveTimer)
    pendingMoveTimer = null
  }
  pendingMoveEvent = null
}

const touchStart = (e) => {
  if (!chart || !e.touches || !e.touches.length) return
  clearPendingMove()
  lastMoveTime = Date.now()
  const handler = chart.getZr().handler
  const eventData = getTouchPoint(e.touches[0])
  handler.dispatch('mousedown', eventData)
  handler.dispatch('mousemove', eventData)
  handler.processGesture && handler.processGesture(wrapTouch(e), 'start')
}

const flushTouchMove = (moveEvent) => {
  if (!chart || !moveEvent?.touches?.length) return
  const handler = chart.getZr().handler
  const eventData = getTouchPoint(moveEvent.touches[0])
  handler.dispatch('mousemove', eventData)
  handler.processGesture && handler.processGesture(wrapTouch(moveEvent), 'change')
}

const touchMove = (e) => {
  if (!chart || !e.touches || !e.touches.length) return
  const now = Date.now()
  const elapsed = now - lastMoveTime
  if (elapsed >= MOVE_THROTTLE_MS) {
    lastMoveTime = now
    clearPendingMove()
    flushTouchMove(e)
  } else {
    pendingMoveEvent = e
    if (!pendingMoveTimer) {
      pendingMoveTimer = setTimeout(() => {
        pendingMoveTimer = null
        lastMoveTime = Date.now()
        const latest = pendingMoveEvent
        pendingMoveEvent = null
        if (latest) flushTouchMove(latest)
      }, MOVE_THROTTLE_MS - elapsed)
    }
  }
}

const touchEnd = (e) => {
  clearPendingMove()
  if (!chart) return
  const touch = e.changedTouches && e.changedTouches[0] ? e.changedTouches[0] : {}
  const handler = chart.getZr().handler
  const eventData = getTouchPoint(touch)
  handler.dispatch('mouseup', eventData)
  handler.dispatch('click', eventData)
  handler.processGesture && handler.processGesture(wrapTouch(e), 'end')
}

const wrapTouch = (event) => {
  if (event.touches && event.touches.length > 0) {
    for (let i = 0; i < event.touches.length; ++i) {
      const touch = event.touches[i]
      touch.offsetX = typeof touch.x === 'number' ? touch.x : (touch.clientX || 0)
      touch.offsetY = typeof touch.y === 'number' ? touch.y : (touch.clientY || 0)
    }
  }
  if (event.changedTouches && event.changedTouches.length > 0) {
    for (let i = 0; i < event.changedTouches.length; ++i) {
      const touch = event.changedTouches[i]
      touch.offsetX = typeof touch.x === 'number' ? touch.x : (touch.clientX || 0)
      touch.offsetY = typeof touch.y === 'number' ? touch.y : (touch.clientY || 0)
    }
  }
  if (!event.preventDefault) event.preventDefault = () => {}
  if (!event.stopPropagation) event.stopPropagation = () => {}
  if (!event.stopImmediatePropagation) event.stopImmediatePropagation = () => {}
  return event
}

onMounted(() => {
  if (!props.ec) return
  if (!props.ec.lazyLoad) {
    init()
  }
})

onBeforeUnmount(() => {
  clearPendingMove()
  chart = null
  canvasNode = null
  ctx = null
})

isUseNewCanvas.value = checkIsUseNewCanvas()

defineExpose({
  init,
  canvasToTempFilePath
})
</script>

<style>
:host {
  display: block;
  width: 100%;
}
</style>

<style scoped>
.ec-canvas {
  display: block;
  width: 100%;
  height: 100%;
  background: transparent;
}
</style>
