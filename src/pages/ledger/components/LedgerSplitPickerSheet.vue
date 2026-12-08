<template>
  <view v-if="visible" class="modal-mask">
    <view class="modal-backdrop" @tap="$emit('close')"></view>
    <view class="modal-sheet">
      <view class="sheet-header">
        <view>
          <view class="sheet-title-row">
            <AppIcon name="calculator" color="#ff6b9d" :size="34" />
            <text class="sheet-title">选择分账计算器</text>
          </view>
          <text class="sheet-sub">
            已选 {{ entries.length }} 笔，合计 ¥{{ formatMoney(totalAmount) }}，将自动带入金额和月份
          </text>
        </view>
        <text class="sheet-close" @tap="$emit('close')">✕</text>
      </view>

      <scroll-view class="sheet-body" scroll-y>
        <view class="sheet-body-inner">
          <view v-if="!sortedCalculators.length" class="empty-calc-tip">
            <text>还没有分账计算器，可以直接口述快捷新建一个！</text>
          </view>
          <view
            v-for="calc in sortedCalculators"
            :key="calc.id"
            class="calc-option"
            @tap="$emit('pick', calc)"
          >
            <text class="calc-avatar">{{ calc.avatar || "📒" }}</text>
            <view class="calc-info">
              <view class="book-opt-top">
                <text class="calc-name">{{ calc.name }}</text>
                <text v-if="isDefaultCalculator(calc.id)" class="default-calc-badge">账本默认</text>
              </view>
              <text class="calc-desc">{{ calc.description || "点击自动填入金额并试算分摊" }}</text>
              <text v-if="splitPreviewText(calc)" class="calc-prefill-preview">{{ splitPreviewText(calc) }}</text>
            </view>
            <text class="calc-go">分账 ›</text>
          </view>

          <view class="calc-option ai-create" @tap="$emit('create-ai')">
            <view class="calc-icon-circle ai">
              <AppIcon name="sparkles" color="#ff6b9d" :size="36" />
            </view>
            <view class="calc-info">
              <text class="calc-name">口述快捷新建分账计算器</text>
              <text class="calc-desc">说一句话快速填入人员与分摊方案，无需逐项配置</text>
            </view>
            <text class="calc-go">新建 ›</text>
          </view>
        </view>
      </scroll-view>
    </view>
  </view>
</template>

<script setup>
import { computed } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { buildSplitPrefill, formatMoney, sortCalculatorsForBook } from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  entries: { type: Array, default: () => [] },
  calculators: { type: Array, default: () => [] },
  defaultCalculatorId: { type: [Number, String], default: null },
});

defineEmits(["close", "pick", "create-ai"]);

const sortedCalculators = computed(() =>
  sortCalculatorsForBook(props.calculators, props.defaultCalculatorId)
);

const totalAmount = computed(() =>
  (props.entries || []).reduce((sum, e) => sum + Number(e.amount || 0), 0)
);

const isDefaultCalculator = (calcId) =>
  props.defaultCalculatorId != null && String(props.defaultCalculatorId) === String(calcId);

const splitPreviewText = (calc) => {
  if (!props.entries?.length || !calc) return "";
  const prefill = buildSplitPrefill(props.entries, calc);
  const byFee = new Map();
  (prefill.allocations || []).forEach((item) => {
    if (!item?.feeKey) return;
    const prev = byFee.get(item.feeKey) || { name: item.feeName, amount: 0 };
    prev.amount = Number((prev.amount + Number(item.amount || 0)).toFixed(2));
    byFee.set(item.feeKey, prev);
  });
  const parts = Array.from(byFee.values())
    .filter((x) => x.amount > 0)
    .map((x) => `${x.name} ¥${formatMoney(x.amount)}`);
  return parts.length ? `自动填入：${parts.join(" · ")}` : "";
};
</script>

<style lang="scss" scoped>
@import "./sheet-base.scss";

.calc-prefill-preview {
  display: block;
  margin-top: 6rpx;
  font-size: 21rpx;
  font-weight: 600;
  color: #d64580;
  line-height: 1.4;
}
</style>
