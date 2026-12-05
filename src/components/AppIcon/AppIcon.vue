<template>
  <image
    class="app-icon"
    :src="src"
    mode="aspectFit"
    :style="{ width: size + 'rpx', height: size + 'rpx' }"
  />
</template>

<script setup>
import { computed } from "vue";
import { getSvgIconDataUri } from "@/utils/icons.js";

const props = defineProps({
  name: { type: String, required: true },
  color: { type: String, default: "#5a7c9a" },
  size: { type: [Number, String], default: 32 },
  strokeWidth: { type: Number, default: 2 },
});

const src = computed(() => getSvgIconDataUri(props.name, props.color, props.strokeWidth));
</script>

<style>
:host {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  line-height: 0;
  font-size: 0;
}
</style>

<style scoped>
.app-icon {
  display: block;
  flex-shrink: 0;
}
</style>
