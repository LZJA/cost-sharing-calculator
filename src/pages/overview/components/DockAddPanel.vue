<template>
  <view class="dap-wrap">
    <view class="dap-seg">
      <view
        class="dap-seg-opt"
        :class="{ active: subTab === 'cards' }"
        @tap="subTab = 'cards'"
      >
        <text>添加卡片</text>
      </view>
      <view
        class="dap-seg-opt"
        :class="{ active: subTab === 'fab' }"
        @tap="subTab = 'fab'"
      >
        <text>悬浮记账钮</text>
      </view>
    </view>

    <!-- ① 添加 9 类小组件卡片（轻点即加到首页并选中，不退出抽屉） -->
    <view v-if="subTab === 'cards'" class="dap-list">
      <view
        v-for="item in CARD_TYPE_CATALOG"
        :key="item.type"
        class="dap-row"
        @tap="$emit('add-card', item.type)"
      >
        <view class="dap-ic">
          <AppIcon :name="item.icon" :color="accentColor" :size="30" raw-color />
        </view>
        <view class="dap-copy">
          <view class="dap-name-row">
            <text class="dap-name">{{ item.name }}</text>
            <text class="dap-tag">{{ item.tag }}</text>
          </view>
          <text class="dap-desc">{{ item.desc }}</text>
        </view>
        <view class="dap-plus"><text>+ 添加</text></view>
      </view>
    </view>

    <!-- ② 右下角悬浮记账钮样式与自定义图片（即改即生效） -->
    <view v-else class="dap-fab-stack">
      <text class="dap-sec-title">悬浮记账钮风格</text>
      <view class="dap-fab-grid">
        <view
          v-for="opt in FAB_STYLES"
          :key="opt.key"
          class="dap-fab-opt"
          :class="{ active: fabStyle === opt.key }"
          @tap="$emit('change-fab-style', opt.key)"
        >
          <text class="dap-fab-name">{{ opt.label }}</text>
          <text class="dap-fab-desc">{{ opt.desc }}</text>
        </view>
      </view>

      <template v-if="fabStyle === 'circle'">
        <text class="dap-sec-title">圆钮默认图标</text>
        <view class="dap-fab-grid">
          <view
            v-for="ic in FAB_ICONS"
            :key="ic.key"
            class="dap-fab-opt"
            :class="{ active: !fabImage && fabIcon === ic.key }"
            @tap="$emit('change-fab-icon', ic.key)"
          >
            <text class="dap-fab-name">{{ ic.label }}</text>
          </view>
        </view>
      </template>

      <view
        v-if="fabStyle === 'circle' || fabStyle === 'pill'"
        class="dap-custom-card"
        :class="{ active: Boolean(fabImage) }"
      >
        <view class="dap-cc-top">
          <view
            class="dap-cc-preview"
            :class="
              fabStyle === 'pill'
                ? (fabImage ? 'pill' : 'pill-empty')
                : (fabImage ? (fabImageFit === 'sticker' ? 'sticker' : 'circle') : 'empty')
            "
            @tap="$emit('pick-fab-image')"
          >
            <image
              v-if="fabImage"
              class="dap-cc-img"
              :class="{
                pill: fabStyle === 'pill',
                circle: fabStyle === 'circle' && fabImageFit !== 'sticker',
                'is-sticker-bleed': isPillStickerBleed,
              }"
              :src="fabImage"
              :mode="fabStyle === 'circle' && fabImageFit === 'sticker' ? 'aspectFit' : 'aspectFill'"
              :webp="!isGifImageUrl(fabImage)"
            />
            <AppIcon v-else name="image" :color="accentColor" :size="32" raw-color />
          </view>
          <view class="dap-cc-copy">
            <view class="dap-cc-title-row">
              <text class="dap-cc-title">{{ fabStyle === "pill" ? "自定义药丸背景图" : "自定义卡通小图按钮" }}</text>
              <text v-if="fabImage" class="dap-cc-badge">使用中</text>
            </view>
            <text class="dap-cc-desc">{{
              fabStyle === "pill"
                ? "上传插画、风景或卡通图铺满双键药丸底色，自动柔光护字"
                : "上传卡通角色、宠物头像或透明 PNG 贴纸当记账钮"
            }}</text>
          </view>
        </view>

        <view class="dap-cc-actions">
          <view class="dap-cc-btn primary" @tap="$emit('pick-fab-image')">
            <AppIcon name="image" color="#ffffff" :size="22" raw-color />
            <text>{{ fabImage ? "换一张图" : (fabStyle === "pill" ? "上传背景图" : "上传小图") }}</text>
          </view>
          <template v-if="fabImage">
            <template v-if="fabStyle === 'circle'">
              <view
                class="dap-cc-btn"
                :class="{ active: fabImageFit === 'circle' }"
                @tap="$emit('change-fab-image-fit', 'circle')"
              >
                <text>圆形头像</text>
              </view>
              <view
                class="dap-cc-btn"
                :class="{ active: fabImageFit === 'sticker' }"
                @tap="$emit('change-fab-image-fit', 'sticker')"
              >
                <text>透明贴纸</text>
              </view>
            </template>
            <view class="dap-cc-btn danger" @tap="$emit('clear-fab-image')">
              <text>{{ fabStyle === "pill" ? "清除背景" : "清除" }}</text>
            </view>
          </template>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { CARD_TYPE_CATALOG, shouldBleedPillFabImage } from "@/utils/homeLayout.js";
import { isGifImageUrl } from "@/utils/imageOptimize.js";

const props = defineProps({
  accentColor: { type: String, default: "#ff5c93" },
  fabStyle: { type: String, default: "circle" },
  fabIcon: { type: String, default: "edit" },
  fabImage: { type: String, default: "" },
  fabImageFit: { type: String, default: "circle" },
});

const emit = defineEmits([
  "add-card",
  "change-fab-style",
  "change-fab-icon",
  "pick-fab-image",
  "clear-fab-image",
  "change-fab-image-fit",
  "content-resize",
]);

const subTab = ref("cards"); // "cards" | "fab"
watch(subTab, () => emit("content-resize"));

const isPillStickerBleed = computed(
  () => props.fabStyle === "pill" && shouldBleedPillFabImage(props.fabImage, props.fabImageFit)
);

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
.dap-wrap {
  display: flex;
  flex-direction: column;
  gap: 16rpx;
  padding-bottom: 10rpx;
}
.dap-seg {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 10rpx;
  padding: 6rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f3f7fb);
}
.dap-seg-opt {
  height: 64rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.dap-seg-opt.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-accent-solid, #ff5c93);
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.08);
}
.dap-list {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}
.dap-row {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 16rpx 18rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f5f9fc);
}
.dap-ic {
  width: 60rpx;
  height: 60rpx;
  border-radius: 18rpx;
  background: var(--theme-badge-bg, #fff0f6);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.dap-copy {
  flex: 1;
  min-width: 0;
}
.dap-name-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.dap-name {
  font-size: 26rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dap-tag {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-accent-solid, #ff5c93);
  font-size: 19rpx;
  font-weight: 700;
}
.dap-desc {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  line-height: 1.45;
  color: var(--theme-text-muted, #7a93aa);
}
.dap-plus {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
  font-size: 23rpx;
  font-weight: 800;
  flex-shrink: 0;
}
.dap-fab-stack {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.dap-sec-title {
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-text-sub, #5a7c9a);
}
.dap-fab-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10rpx;
}
.dap-fab-opt {
  padding: 16rpx 10rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
  text-align: center;
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.dap-fab-opt.active {
  border-color: var(--theme-accent-solid, #ff5c93);
  background: var(--theme-badge-bg, #fff0f6);
}
.dap-fab-name {
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dap-fab-desc {
  font-size: 19rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.dap-custom-card {
  padding: 18rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
}
.dap-custom-card.active {
  border-color: var(--theme-accent-solid, #ff5c93);
}
.dap-cc-top {
  display: flex;
  align-items: center;
  gap: 16rpx;
}
.dap-cc-preview {
  width: 92rpx;
  height: 92rpx;
  border-radius: 24rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx dashed var(--theme-divider, rgba(15, 23, 42, 0.14));
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  flex-shrink: 0;
}
.dap-cc-preview.pill,
.dap-cc-preview.pill-empty {
  width: 146rpx;
  height: 76rpx;
  border-radius: 999rpx;
}
.dap-cc-preview.circle {
  border-radius: 50%;
  border-style: solid;
}
.dap-cc-img {
  width: 100%;
  height: 100%;
}
.dap-cc-img.is-sticker-bleed {
  transform: scale(1.3);
}
.dap-cc-copy {
  flex: 1;
  min-width: 0;
}
.dap-cc-title-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.dap-cc-title {
  font-size: 25rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dap-cc-badge {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
  font-size: 18rpx;
  font-weight: 700;
}
.dap-cc-desc {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  line-height: 1.45;
  color: var(--theme-text-muted, #7a93aa);
}
.dap-cc-actions {
  margin-top: 14rpx;
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.dap-cc-btn {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.1));
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.dap-cc-btn.primary {
  background: var(--theme-accent, #ff5c93);
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
}
.dap-cc-btn.active {
  border-color: var(--theme-accent-solid, #ff5c93);
  color: var(--theme-accent-solid, #ff5c93);
  background: var(--theme-badge-bg, #fff0f6);
}
.dap-cc-btn.danger {
  color: #ef4444;
  background: rgba(239, 68, 68, 0.08);
  border-color: transparent;
}
</style>
