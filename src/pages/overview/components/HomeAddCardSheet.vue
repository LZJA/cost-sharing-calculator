<template>
  <view v-if="visible" class="add-mask" @touchmove.stop.prevent>
    <view class="add-backdrop" @tap="$emit('close')"></view>
    <view class="add-sheet">
      <view class="add-head">
        <view>
          <text class="add-title">添加卡片 & 记账钮</text>
          <text class="add-sub">同类卡片可添加多张，自由搭出你的专属主页</text>
        </view>
        <view class="add-close" @tap="$emit('close')">
          <AppIcon name="x" color="#7a93aa" :size="28" />
        </view>
      </view>

      <scroll-view class="add-scroll" scroll-y>
        <view class="add-body">
          <!-- 添加新卡片 -->
          <text class="add-sec-title">添加小组件卡片</text>
          <view class="add-list">
            <view
              v-for="item in CARD_TYPE_CATALOG"
              :key="item.type"
              class="add-row"
              @tap="$emit('add-card', item.type)"
            >
              <view class="add-ic">
                <AppIcon :name="item.icon" :color="accentColor" :size="32" />
              </view>
              <view class="add-copy">
                <view class="add-name-row">
                  <text class="add-name">{{ item.name }}</text>
                  <text class="add-tag">{{ item.tag }}</text>
                </view>
                <text class="add-desc">{{ item.desc }}</text>
              </view>
              <view class="add-plus"><text>+ 添加</text></view>
            </view>
          </view>

          <!-- 悬浮快捷入账按钮风格 -->
          <text class="add-sec-title">右下角悬浮记账钮样式</text>
          <view class="fab-style-grid">
            <view
              v-for="opt in FAB_STYLES"
              :key="opt.key"
              class="fab-style-item"
              :class="{ active: fabStyle === opt.key }"
              @tap="$emit('change-fab-style', opt.key)"
            >
              <text class="fs-name">{{ opt.label }}</text>
              <text class="fs-desc">{{ opt.desc }}</text>
            </view>
          </view>

          <template v-if="fabStyle === 'circle'">
            <text class="add-sec-title">圆钮图标样式</text>
            <view class="fab-style-grid">
              <view
                v-for="ic in FAB_ICONS"
                :key="ic.key"
                class="fab-style-item"
                :class="{ active: !fabImage && fabIcon === ic.key }"
                @tap="$emit('change-fab-icon', ic.key)"
              >
                <text class="fs-name">{{ ic.label }}</text>
              </view>
            </view>
          </template>

          <!-- 自定义图片（极简圆钮：卡通小图 / 透明贴纸；双键药丸：药丸背景图） -->
          <view v-if="fabStyle === 'circle' || fabStyle === 'pill'" class="fab-custom-card" :class="{ active: Boolean(fabImage) }">
            <view class="fcc-top">
              <view
                class="fcc-preview"
                :class="
                  fabStyle === 'pill'
                    ? (fabImage ? 'pill' : 'pill-empty')
                    : (fabImage ? (fabImageFit === 'sticker' ? 'sticker' : 'circle') : 'empty')
                "
                @tap="$emit('pick-fab-image')"
              >
                <image
                  v-if="fabImage"
                  class="fcc-img"
                  :class="{
                    pill: fabStyle === 'pill',
                    circle: fabStyle === 'circle' && fabImageFit !== 'sticker',
                    'is-sticker-bleed': isPillStickerBleed,
                  }"
                  :src="fabImage"
                  :mode="fabStyle === 'circle' && fabImageFit === 'sticker' ? 'aspectFit' : 'aspectFill'"
                  :webp="!isGifImageUrl(fabImage)"
                />
                <AppIcon v-else name="image" :color="accentColor" :size="34" />
              </view>
              <view class="fcc-copy">
                <view class="fcc-title-row">
                  <text class="fcc-title">{{ fabStyle === "pill" ? "自定义药丸背景图" : "自定义卡通小图按钮" }}</text>
                  <text v-if="fabImage" class="fcc-tag">使用中</text>
                </view>
                <text class="fcc-desc">{{
                  fabStyle === "pill"
                    ? "上传插画、风景或卡通图铺满双键药丸底色，自动柔光护字"
                    : "上传 Hello Kitty、宠物头像或透明 PNG 贴纸当记账钮"
                }}</text>
              </view>
            </view>

            <view class="fcc-actions">
              <view class="fcc-btn primary" @tap="$emit('pick-fab-image')">
                <AppIcon name="image" color="#ffffff" :size="22" raw-color />
                <text>{{ fabImage ? "换一张图" : (fabStyle === "pill" ? "上传背景图" : "上传小图") }}</text>
              </view>
              <template v-if="fabImage">
                <template v-if="fabStyle === 'circle'">
                  <view
                    class="fcc-btn"
                    :class="{ active: fabImageFit === 'circle' }"
                    @tap="$emit('change-fab-image-fit', 'circle')"
                  >
                    <text>圆形头像</text>
                  </view>
                  <view
                    class="fcc-btn"
                    :class="{ active: fabImageFit === 'sticker' }"
                    @tap="$emit('change-fab-image-fit', 'sticker')"
                  >
                    <text>透明贴纸</text>
                  </view>
                </template>
                <view class="fcc-btn danger" @tap="$emit('clear-fab-image')">
                  <text>{{ fabStyle === "pill" ? "清除背景" : "清除" }}</text>
                </view>
              </template>
            </view>
          </view>
        </view>
      </scroll-view>
    </view>
  </view>
</template>

<script setup>
import { computed } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { CARD_TYPE_CATALOG, shouldBleedPillFabImage } from "@/utils/homeLayout.js";
import { isGifImageUrl } from "@/utils/imageOptimize.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  accentColor: { type: String, default: "#ff6b9d" },
  fabStyle: { type: String, default: "circle" },
  fabIcon: { type: String, default: "edit" },
  fabImage: { type: String, default: "" },
  fabImageFit: { type: String, default: "circle" },
});

const isPillStickerBleed = computed(
  () => props.fabStyle === "pill" && shouldBleedPillFabImage(props.fabImage, props.fabImageFit)
);

defineEmits([
  "close",
  "add-card",
  "change-fab-style",
  "change-fab-icon",
  "pick-fab-image",
  "clear-fab-image",
  "change-fab-image-fit",
]);

const FAB_STYLES = [
  { key: "circle", label: "极简圆钮", desc: "轻点菜单/长按语音" },
  { key: "pill", label: "双键药丸", desc: "语音 + 记账直达" },
  { key: "hidden", label: "隐藏浮钮", desc: "画面零遮挡" },
];

const FAB_ICONS = [
  { key: "edit", label: "羽毛笔" },
  { key: "plus", label: "极简加号" },
  { key: "mic", label: "麦克风" },
];
</script>

<style lang="scss" scoped>
.add-mask {
  position: fixed;
  inset: 0;
  z-index: 1150;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.add-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
}
.add-sheet {
  position: relative;
  z-index: 2;
  max-height: 85vh;
  display: flex;
  flex-direction: column;
  background: var(--theme-card-solid, #ffffff);
  border-radius: 36rpx 36rpx 0 0;
  overflow: hidden;
  padding-bottom: 12rpx;
}
.add-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  padding: 28rpx 28rpx 18rpx;
  border-bottom: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.add-title {
  display: block;
  font-size: 32rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.add-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.add-close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f5f9fc);
}
.add-scroll {
  flex: 1;
  min-height: 0;
  max-height: 68vh;
}
.add-body {
  padding: 20rpx 28rpx 34rpx;
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}
.add-sec-title {
  display: block;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  margin-top: 8rpx;
}
.add-list {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}
.add-row {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 18rpx 20rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f5f9fc);
}
.add-ic {
  width: 64rpx;
  height: 64rpx;
  border-radius: 18rpx;
  background: var(--theme-badge-bg, #fff0f6);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.add-copy {
  flex: 1;
  min-width: 0;
}
.add-name-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.add-name {
  font-size: 27rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.add-tag {
  font-size: 19rpx;
  font-weight: 700;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
}
.add-desc {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.add-plus {
  flex-shrink: 0;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 22rpx;
  font-weight: 700;
}
.fab-style-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12rpx;
}
.fab-style-item {
  padding: 16rpx 10rpx;
  border-radius: 18rpx;
  text-align: center;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
}
.fab-style-item.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
  background: var(--theme-pill-bg, #fff5f9);
}
.fs-name {
  display: block;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.fs-desc {
  display: block;
  margin-top: 4rpx;
  font-size: 19rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.fab-custom-card {
  margin-top: 16rpx;
  padding: 18rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
}
.fab-custom-card.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
  background: var(--theme-pill-bg, #fff5f9);
}
.fcc-top {
  display: flex;
  align-items: center;
  gap: 16rpx;
}
.fcc-preview {
  position: relative;
  width: 88rpx;
  height: 88rpx;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  box-sizing: border-box;
  line-height: 0;
  font-size: 0;
}
.fcc-preview.empty {
  border-radius: 50%;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx dashed var(--theme-accent-solid, #ff6b9d);
}
.fcc-preview.circle {
  border-radius: 50%;
  background: transparent;
  border: none;
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.14);
}
.fcc-preview.sticker {
  border-radius: 16rpx;
  background: transparent;
}
.fcc-preview.pill,
.fcc-preview.pill-empty {
  width: 132rpx;
  height: 70rpx;
  border-radius: 999rpx;
}
.fcc-preview.pill {
  background: transparent;
  border: none;
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.14);
}
.fcc-preview.pill-empty {
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx dashed var(--theme-accent-solid, #ff6b9d);
}
.fcc-img {
  display: block;
  width: 100%;
  height: 100%;
}
.fcc-img.circle {
  border-radius: 50%;
}
.fcc-img.pill {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  left: 0;
  width: 100%;
  height: 100%;
  border-radius: 999rpx;
}
.fcc-img.pill.is-sticker-bleed {
  top: -15%;
  right: auto;
  bottom: auto;
  left: -15%;
  width: 130%;
  height: 130%;
  border-radius: 0;
}
.fcc-copy {
  flex: 1;
  min-width: 0;
}
.fcc-title-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.fcc-title {
  font-size: 25rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.fcc-tag {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  font-size: 18rpx;
  font-weight: 700;
}
.fcc-desc {
  display: block;
  margin-top: 4rpx;
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.4;
}
.fcc-actions {
  margin-top: 14rpx;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10rpx;
}
.fcc-btn {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.18));
  font-size: 21rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.fcc-btn.primary {
  background: var(--theme-accent, #ff6b9d);
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
}
.fcc-btn.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-solid, #ff6b9d);
  background: var(--theme-badge-bg, #fff0f6);
}
.fcc-btn.danger {
  color: #ef4444;
  border-color: rgba(239, 68, 68, 0.24);
  background: rgba(239, 68, 68, 0.08);
}
.tpl-list {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}
.tpl-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 18rpx 22rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f9fc);
}
.tpl-name {
  display: block;
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.tpl-desc {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.tpl-go {
  flex-shrink: 0;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #ff6b9d);
}
</style>
