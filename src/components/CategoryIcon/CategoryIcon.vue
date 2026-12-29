<template>
  <view class="cat-skin-ic" :style="wrapStyle">
    <image
      v-if="visual.mode === 'image' && visual.imageUrl && !imgFailed"
      class="cat-skin-img"
      :src="visual.imageUrl"
      :mode="visual.fit || 'aspectFit'"
      lazy-load
      :webp="!isGif"
      :style="imgStyle"
      @error="onImgError"
    />
    <AppIcon
      v-else
      :name="visual.icon"
      :color="visual.color"
      :size="resolvedIconSize"
      raw-color
    />
  </view>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import AppIcon from '../AppIcon/AppIcon.vue'
import { resolveCategorySkinVisual, useCategorySkin } from '../../utils/categorySkin.js'
import { isGifImageUrl } from '../../utils/imageOptimize.js'
import { useAppTheme } from '../../utils/theme.js'

const props = defineProps({
  categoryKey: { type: String, default: '' },
  categoryName: { type: String, default: '' },
  iconName: { type: String, default: '' },
  color: { type: String, default: '' },
  bgColor: { type: String, default: '' },
  parentKey: { type: String, default: '' },
  iconUrl: { type: String, default: '' },
  type: { type: String, default: '' },
  size: { type: Number, default: 68 },
  iconSize: { type: Number, default: 0 },
  radius: { type: String, default: '50%' },
  skinOverride: { type: Object, default: null },
  categories: { type: Array, default: () => [] }
})

const { theme } = useAppTheme()
const { categorySkin } = useCategorySkin()
const imgFailed = ref(false)

const visual = computed(() =>
  resolveCategorySkinVisual(
    {
      key: props.categoryKey,
      name: props.categoryName,
      iconName: props.iconName,
      color: props.color,
      bgColor: props.bgColor,
      parentKey: props.parentKey,
      iconUrl: props.iconUrl,
      type: props.type
    },
    props.skinOverride || categorySkin.value,
    theme.value,
    props.categories
  )
)

watch(
  () => visual.value.imageUrl,
  () => {
    imgFailed.value = false
  }
)

function onImgError() {
  imgFailed.value = true
}

const isGif = computed(() => isGifImageUrl(visual.value.imageUrl))

const resolvedIconSize = computed(() => {
  if (props.iconSize > 0) return props.iconSize
  return Math.max(22, Math.round(props.size * 0.54))
})

const wrapStyle = computed(() => {
  const s = `${props.size}rpx`
  const padPx = visual.value.padding ? Math.max(4, Math.round((props.size * visual.value.padding) / 100)) : 0
  return {
    width: s,
    height: s,
    padding: padPx ? `${padPx}rpx` : '0',
    borderRadius: props.radius,
    background: visual.value.bg || 'transparent',
    border: visual.value.border && visual.value.border !== 'none' ? visual.value.border : 'none',
    boxShadow: visual.value.shadow || 'none'
  }
})

const imgStyle = computed(() => ({
  borderRadius: visual.value.fit === 'aspectFill' ? props.radius : '0'
}))
</script>

<style scoped>
.cat-skin-ic {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  overflow: hidden;
  box-sizing: border-box;
  position: relative;
}
.cat-skin-img {
  width: 100%;
  height: 100%;
  display: block;
}
</style>
