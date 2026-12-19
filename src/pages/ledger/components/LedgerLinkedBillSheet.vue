<template>
  <view v-if="visible" class="modal-mask">
    <view class="modal-backdrop" @tap="$emit('close')"></view>
    <view class="modal-sheet">
      <view class="sheet-header">
        <view>
          <view class="sheet-title-row">
            <AppIcon name="calculator" color="#ff6b9d" :size="34" />
            <text class="sheet-title">关联分账账单详情</text>
          </view>
          <text class="sheet-sub">
            {{ entry?.linkedCalculatorName || "分账计算器" }}
            {{ detail ? ` · ${detail.year}年${detail.month}月` : "" }}
          </text>
        </view>
        <text class="sheet-close" @tap="$emit('close')">✕</text>
      </view>
      <scroll-view class="sheet-body" scroll-y>
        <view class="sheet-body-inner">
          <!-- 单笔流水原位分摊明细（即时展示，无需等待网络） -->
          <view v-if="entry?.splitShares?.length" class="entry-share-card">
            <view class="entry-share-head">
              <text class="entry-share-title">本笔消费：「{{ entry.title }}」</text>
              <text class="entry-share-orig">
                原账 ¥{{ formatMoney(entry.amount) }}{{ entry.recorderName ? ` · ${entry.recorderName}垫付` : "" }}
              </text>
            </view>
            <view class="aa-list compact-mb">
              <view v-for="(es, sIdx) in entry.splitShares" :key="sIdx" class="aa-member-row">
                <text class="aa-member-name">{{ es.displayName || "成员" }}</text>
                <text class="aa-member-net neg">实担 ¥{{ formatMoney(es.amount) }}</text>
              </view>
            </view>
          </view>

          <view v-if="loading" class="empty-inline-card compact">
            <text class="empty-inline-desc">正在加载分账明细…</text>
          </view>
          <view v-else-if="error && !entry?.splitShares?.length" class="empty-inline-card compact">
            <text class="empty-inline-desc">{{ error }}</text>
          </view>
          <template v-else-if="detail">
            <view class="aa-summary-card">
              <view class="aa-kpi-row">
                <view class="aa-kpi">
                  <text class="aa-kpi-label">本次分账总费用</text>
                  <text class="aa-kpi-val">¥{{ formatMoney(detail.totalAmount) }}</text>
                </view>
                <view class="aa-kpi">
                  <text class="aa-kpi-label">分账规则</text>
                  <text class="aa-kpi-val small">{{ detail.ruleName || "默认分账" }}</text>
                </view>
              </view>
            </view>
            <text v-if="billFees.length" class="section-label">总费用构成</text>
            <view v-if="billFees.length" class="aa-list">
              <view v-for="(f, idx) in billFees" :key="idx" class="aa-member-row">
                <text class="aa-member-name">{{ f.emoji ? `${f.emoji} ` : "" }}{{ f.name }}</text>
                <text class="aa-member-net">¥{{ formatMoney(f.amount) }}</text>
              </view>
            </view>
            <text v-if="detail.shares?.length" class="section-label">整单成员总分摊</text>
            <view v-if="detail.shares?.length" class="aa-list">
              <view v-for="(s, idx) in detail.shares" :key="idx" class="aa-member-row">
                <text class="aa-member-name">{{ s.emoji ? `${s.emoji} ` : "" }}{{ s.name }}</text>
                <text class="aa-member-net neg">应担 ¥{{ formatMoney(s.amount) }}</text>
              </view>
            </view>
            <text v-if="detail.transfers?.length" class="section-label">平账转账指引</text>
            <view v-if="detail.transfers?.length" class="aa-list">
              <view v-for="(tr, tIdx) in detail.transfers" :key="tIdx" class="aa-member-row">
                <text class="aa-member-name">{{ tr.fromName }} → {{ tr.toName }}</text>
                <text class="aa-member-net teal">¥{{ formatMoney(tr.amount) }}{{ tr.paid ? " · 已收" : "" }}</text>
              </view>
            </view>
          </template>
        </view>
      </scroll-view>
      <view class="sheet-footer">
        <button class="sheet-btn secondary" @tap="$emit('close')">关闭</button>
        <button
          v-if="entry?.linkedCalculatorId"
          class="sheet-btn primary"
          @tap="$emit('view-bill-list', entry.linkedCalculatorId)"
        >
          查看全部历史账单 ›
        </button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { formatMoney } from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  entry: { type: Object, default: null },
  loading: { type: Boolean, default: false },
  error: { type: String, default: "" },
  detail: { type: Object, default: null },
});

defineEmits(["close", "view-bill-list"]);

const billFees = computed(() => {
  const b = props.detail;
  if (!b) return [];
  if (Array.isArray(b.fees) && b.fees.length) return b.fees;
  const fallback = [];
  if (Number(b.waterBill || 0) > 0) fallback.push({ name: "水费", emoji: "💧", amount: b.waterBill });
  if (Number(b.electricBill || 0) > 0) fallback.push({ name: "电费", emoji: "⚡", amount: b.electricBill });
  if (Number(b.gasBill || 0) > 0) fallback.push({ name: "燃气费", emoji: "🔥", amount: b.gasBill });
  return fallback;
});
</script>

<style lang="scss" scoped>
@import "./sheet-base.scss";

.aa-summary-card {
  padding: 20rpx 22rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, linear-gradient(135deg, #fff5f9 0%, #f3f9fc 100%));
  border: 1rpx solid #f4dce6;
  margin-bottom: 20rpx;
}
.aa-kpi-row {
  display: flex;
  justify-content: space-between;
  gap: 16rpx;
}
.aa-kpi {
  flex: 1;
}
.aa-kpi-label {
  display: block;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a8da0);
}
.aa-kpi-val {
  display: block;
  margin-top: 6rpx;
  font-size: 36rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2c3e50);
}
.aa-kpi-val.small {
  font-size: 28rpx;
}
.aa-list {
  background: var(--theme-surface-soft, #f8fbfd);
  border-radius: 20rpx;
  padding: 8rpx 18rpx;
  margin-bottom: 20rpx;
}
.aa-member-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16rpx 0;
  border-bottom: 1rpx solid var(--theme-divider, #edf2f7);
}
.aa-member-row:last-child {
  border-bottom: none;
}
.aa-member-name {
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2c3e50);
}
.aa-member-net {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #334e68);
}
.aa-member-net.neg {
  color: #ef4444;
}
.aa-member-net.teal {
  color: var(--theme-inc-color, #0f766e);
}
.entry-share-card {
  margin-bottom: 20rpx;
}
.entry-share-head {
  display: flex;
  flex-direction: column;
  gap: 4rpx;
  margin-bottom: 10rpx;
}
.entry-share-title {
  font-size: 27rpx;
  font-weight: 800;
  color: var(--theme-text-main, #1e293b);
}
.entry-share-orig {
  font-size: 22rpx;
  color: var(--theme-text-muted, #64748b);
}
.aa-list.compact-mb {
  margin-bottom: 6rpx;
}
</style>
