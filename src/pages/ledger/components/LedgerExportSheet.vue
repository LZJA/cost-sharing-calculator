<template>
  <view v-if="visible" class="modal-mask">
    <view class="modal-backdrop" @tap="$emit('close')"></view>
    <view class="modal-sheet">
      <view class="sheet-header">
        <view>
          <view class="sheet-title-row">
            <AppIcon name="download" color="#ff6b9d" :size="34" />
            <text class="sheet-title">导出账单与分享月报</text>
          </view>
          <text class="sheet-sub">{{ bookName || "个人账本" }} · {{ year }}年{{ month }}月</text>
        </view>
        <text class="sheet-close" @tap="$emit('close')">✕</text>
      </view>
      <view class="sheet-body-inner export-options">
        <view class="calc-option" @tap="$emit('export-excel', 'month')">
          <view class="calc-icon-circle ai">
            <AppIcon name="file-text" color="#ff6b9d" :size="34" />
          </view>
          <view class="calc-info">
            <text class="calc-name">导出本月 Excel 表格（.xlsx）</text>
            <text class="calc-desc">含账单明细与收支汇总双工作表，支持微信预览与转发</text>
          </view>
          <text class="calc-go">导出 ›</text>
        </view>
        <view class="calc-option" @tap="$emit('export-excel', 'year')">
          <view class="calc-icon-circle">
            <AppIcon name="download" color="#4e8587" :size="34" />
          </view>
          <view class="calc-info">
            <text class="calc-name">导出 {{ year }} 年全年 Excel（.xlsx）</text>
            <text class="calc-desc">汇总全年记账明细与分类占比，方便备份与年度复盘</text>
          </view>
          <text class="calc-go">导出 ›</text>
        </view>
        <view class="calc-option" @tap="$emit('generate-poster')">
          <view class="calc-icon-circle ai">
            <AppIcon name="image" color="#ff6b9d" :size="34" />
          </view>
          <view class="calc-info">
            <text class="calc-name">生成本月账单分享长图</text>
            <text class="calc-desc">含收支汇总、分类排行与大额支出，长按保存发群</text>
          </view>
          <text class="calc-go">生成 ›</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import AppIcon from "@/components/AppIcon/AppIcon.vue";

defineProps({
  visible: { type: Boolean, default: false },
  bookName: { type: String, default: "个人账本" },
  year: { type: Number, required: true },
  month: { type: Number, required: true },
});

defineEmits(["close", "export-excel", "generate-poster"]);
</script>

<style lang="scss" scoped>
@import "./sheet-base.scss";

.export-options {
  padding: 12rpx 28rpx 32rpx;
}
</style>
