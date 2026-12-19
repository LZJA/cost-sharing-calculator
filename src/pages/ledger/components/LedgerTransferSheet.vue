<template>
  <view v-if="visible" class="modal-mask">
    <view class="modal-backdrop" @tap="handleClose"></view>
    <view class="modal-sheet tall-sheet">
      <view class="sheet-header">
        <view>
          <view class="sheet-title-row">
            <AppIcon name="repeat" color="#ff6b9d" :size="34" />
            <text class="sheet-title">批量转入其他账本</text>
          </view>
          <text class="sheet-sub">
            来源：{{ sourceBook?.name || "当前账本" }} · 已选 {{ entryIds.length }} 笔
          </text>
        </view>
        <text class="sheet-close" @tap="handleClose">✕</text>
      </view>

      <view class="sheet-body-wrap">
        <scroll-view class="sheet-body-scroll" scroll-y>
          <view class="sheet-body-inner">
            <!-- 1. 目标账本选择 -->
            <text class="section-label">选择目标账本</text>
            <view class="target-book-grid">
              <view
                v-for="b in candidateBooks"
                :key="b.id"
                class="target-book-card"
                :class="{ active: String(targetBookId) === String(b.id) }"
                @tap="selectTargetBook(b.id)"
              >
                <BookAvatar
                  :book="b"
                  :size="54"
                  :icon-size="28"
                  radius="16rpx"
                  :icon-color="String(targetBookId) === String(b.id) ? '#ff6b9d' : ''"
                />
                <view class="target-book-meta">
                  <text class="target-book-name">{{ b.name }}</text>
                  <text class="target-book-type">{{ b.personal ? "个人私密" : `共享 · ${b.memberCount || 1}人` }}</text>
                </view>
                <text v-if="String(targetBookId) === String(b.id)" class="target-book-check">✓</text>
              </view>
            </view>

            <!-- 2. 转入方式切换（默认复制，可切换移动） -->
            <text class="section-label">转入方式</text>
            <view class="mode-switch-grid">
              <view
                class="mode-card"
                :class="{ active: mode === 'COPY' }"
                @tap="switchMode('COPY')"
              >
                <view class="mode-card-head">
                  <text class="mode-card-title">复制到目标账本</text>
                  <text class="mode-default-tag">默认</text>
                </view>
                <text class="mode-card-desc">原账本保留记录，目标账本新增副本</text>
              </view>
              <view
                class="mode-card"
                :class="{ active: mode === 'MOVE' }"
                @tap="switchMode('MOVE')"
              >
                <view class="mode-card-head">
                  <text class="mode-card-title">移动到目标账本</text>
                </view>
                <text class="mode-card-desc">原账本将移出，适合误记纠错</text>
              </view>
            </view>

            <view v-if="copyToPersonal" class="info-banner cat-sync-banner">
              <text class="info-banner-text">已分账的支出只复制你的实担份额，包括同伴垫付的。未分账的只复制你自己记的原额。零份额自动跳过，同源记录如有金额变化会更新。</text>
            </view>

            <!-- 3. 预览状态与结果摘要 -->
            <view v-if="loadingPreview" class="preview-loading-card">
              <text>正在核对重复记录与自定义分类…</text>
            </view>

            <view v-else-if="previewError" class="preview-error-card" @tap="fetchPreview">
              <text>{{ previewError }} · 点击重试</text>
            </view>

            <template v-else-if="preview">
              <!-- 摘要卡 -->
              <view class="preview-summary-card">
                <view class="preview-summary-top">
                  <text class="preview-summary-title">
                    本次将{{ mode === "MOVE" ? "移动" : "复制" }} {{ actionableCount }} 笔到「{{ preview.targetBookName }}」
                  </text>
                  <text class="preview-summary-amounts">
                    <template v-if="actionableExpense > 0">支 ¥{{ formatMoney(actionableExpense) }}</template>
                    <template v-if="actionableExpense > 0 && actionableIncome > 0"> · </template>
                    <template v-if="actionableIncome > 0">收 ¥{{ formatMoney(actionableIncome) }}</template>
                    <template v-if="actionableExpense === 0 && actionableIncome === 0">无可转入金额</template>
                  </text>
                </view>
                <view class="preview-stat-pills">
                  <text class="stat-pill ok">可转入 {{ preview.readyCount }} 笔</text>
                  <text v-if="preview.exactDuplicateCount > 0" class="stat-pill skip">
                    已存在跳过 {{ preview.exactDuplicateCount }} 笔
                  </text>
                  <text v-if="preview.suspectedDuplicateCount > 0" class="stat-pill warn">
                    疑似重复 {{ preview.suspectedDuplicateCount }} 笔
                  </text>
                  <text v-if="preview.blockedCount > 0" class="stat-pill blocked">
                    不可处理 {{ preview.blockedCount }} 笔
                  </text>
                </view>
              </view>

              <!-- 自定义分类自动同步提示 -->
              <view v-if="preview.syncCategoryNames?.length" class="info-banner cat-sync-banner">
                <AppIcon name="tag" color="#3a7577" :size="24" />
                <text class="info-banner-text">
                  目标账本缺少自定义分类，将自动创建：{{ preview.syncCategoryNames.join("、") }}
                </text>
              </view>

              <!-- 已结清月份温和提示（不拦截，由用户自主决定） -->
              <view v-if="preview.settledMonthWarnings?.length" class="info-banner warn-banner">
                <AppIcon name="sparkles" color="#b45309" :size="24" />
                <view class="warn-banner-lines">
                  <text v-for="(w, idx) in preview.settledMonthWarnings" :key="idx" class="warn-banner-text">{{ w }}</text>
                </view>
              </view>

              <!-- 疑似重复逐条确认区 -->
              <view v-if="suspectedItems.length" class="preview-section">
                <view class="preview-section-head">
                  <text class="section-label no-mb">疑似重复（{{ suspectedItems.length }} 笔）</text>
                  <text class="preview-section-hint">默认跳过，勾选后仍转入</text>
                </view>
                <view
                  v-for="item in suspectedItems"
                  :key="item.entryId"
                  class="suspected-card"
                  :class="{ forced: isForced(item.entryId) }"
                  @tap="toggleForce(item.entryId)"
                >
                  <view class="suspected-top">
                    <view class="check-box" :class="{ on: isForced(item.entryId) }">
                      {{ isForced(item.entryId) ? "✓" : "" }}
                    </view>
                    <view class="suspected-main">
                      <view class="suspected-row">
                        <text class="suspected-title">{{ item.title }}</text>
                        <text class="suspected-amt" :class="{ income: item.type === 'INCOME' }">
                          {{ item.type === "INCOME" ? "+" : "-" }}¥{{ formatMoney(item.amount) }}
                        </text>
                      </view>
                      <text class="suspected-meta">{{ item.entryDate }} · {{ item.categoryName }}</text>
                    </view>
                  </view>
                  <view v-if="item.matchedEntry" class="matched-box">
                    <text class="matched-label">目标账本已有：</text>
                    <text class="matched-desc">
                      {{ item.matchedEntry.title }}（{{ item.matchedEntry.entryDate }} · {{ item.matchedEntry.categoryName }} · ¥{{ formatMoney(item.matchedEntry.amount) }}）
                    </text>
                  </view>
                </view>
              </view>

              <!-- 跳过 / 不可处理明细（默认折叠） -->
              <view v-if="skippedOrBlockedItems.length" class="preview-section">
                <view class="collapse-head" @tap="showSkippedList = !showSkippedList">
                  <text class="collapse-title">
                    已跳过或不可处理的 {{ skippedOrBlockedItems.length }} 笔明细
                  </text>
                  <text class="collapse-arrow">{{ showSkippedList ? "收起 ▴" : "查看 ▾" }}</text>
                </view>
                <view v-if="showSkippedList" class="skipped-list">
                  <view v-for="item in skippedOrBlockedItems" :key="item.entryId" class="skipped-row">
                    <view class="skipped-row-top">
                      <text class="skipped-title">{{ item.title }}（¥{{ formatMoney(item.amount) }}）</text>
                      <text class="skipped-tag" :class="item.status === 'BLOCKED' ? 'blocked' : 'dup'">
                        {{ item.status === "BLOCKED" ? "不可处理" : "重复跳过" }}
                      </text>
                    </view>
                    <text class="skipped-reason">{{ item.entryDate }} · {{ item.reason }}</text>
                  </view>
                </view>
              </view>

              <!-- 目标为共享账本时的隐私备注开关 -->
              <view v-if="!preview.targetPersonal" class="note-option-row" @tap="includeNote = !includeNote">
                <view class="note-option-copy">
                  <text class="note-option-title">同时带入备注</text>
                  <text class="note-option-desc">语音原始口述文本不会同步到共享账本</text>
                </view>
                <view class="check-box" :class="{ on: includeNote }">
                  {{ includeNote ? "✓" : "" }}
                </view>
              </view>
            </template>
          </view>
        </scroll-view>
      </view>

      <view class="sheet-footer">
        <button class="sheet-btn secondary compact-cancel" @tap="handleClose">取消</button>
        <button
          class="sheet-btn primary"
          :loading="submitting"
          :disabled="submitting || loadingPreview || !preview || actionableCount === 0"
          @tap="confirmExecute"
        >
          {{ mode === "MOVE" ? `确认移动（${actionableCount}笔）` : `确认复制（${actionableCount}笔）` }}
        </button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import BookAvatar from "@/components/BookAvatar/BookAvatar.vue";
import { getBookVisual } from "@/utils/icons.js";
import { formatMoney } from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  sourceBook: { type: Object, default: null },
  books: { type: Array, default: () => [] },
  entryIds: { type: Array, default: () => [] },
});

const emit = defineEmits(["close", "completed"]);

const mode = ref("COPY");
const targetBookId = ref(null);
const includeNote = ref(true);
const forceEntryIds = ref([]);
const loadingPreview = ref(false);
const previewError = ref("");
const preview = ref(null);
const submitting = ref(false);
const showSkippedList = ref(false);
let previewSeq = 0;

const bookVisual = (book) => getBookVisual(book?.icon, book?.personal !== false);

// 过滤当前账本；从共享账本打开时将「个人账本」置顶方便回流
const candidateBooks = computed(() => {
  const srcId = props.sourceBook?.id;
  const list = (props.books || []).filter((b) => String(b.id) !== String(srcId));
  if (props.sourceBook && props.sourceBook.personal === false) {
    return [...list].sort((a, b) => Number(b.personal !== false) - Number(a.personal !== false));
  }
  return list;
});

const copyToPersonal = computed(() =>
  mode.value === "COPY" && props.sourceBook?.personal === false &&
  candidateBooks.value.some((b) => b.personal && String(b.id) === String(targetBookId.value))
);

const suspectedItems = computed(() =>
  (preview.value?.items || []).filter((i) => i.status === "SUSPECTED_DUPLICATE")
);

const skippedOrBlockedItems = computed(() =>
  (preview.value?.items || []).filter((i) => i.status === "EXACT_DUPLICATE" || i.status === "BLOCKED")
);

const isForced = (id) => forceEntryIds.value.includes(id);

const toggleForce = (id) => {
  const idx = forceEntryIds.value.indexOf(id);
  if (idx >= 0) forceEntryIds.value.splice(idx, 1);
  else forceEntryIds.value.push(id);
};

const actionableItems = computed(() => {
  const items = preview.value?.items || [];
  return items.filter(
    (i) => i.status === "READY" || (i.status === "SUSPECTED_DUPLICATE" && forceEntryIds.value.includes(i.entryId))
  );
});

const actionableCount = computed(() => actionableItems.value.length);
const actionableExpense = computed(() =>
  actionableItems.value
    .filter((i) => i.type !== "INCOME")
    .reduce((sum, i) => sum + Number(i.amount || 0), 0)
);
const actionableIncome = computed(() =>
  actionableItems.value
    .filter((i) => i.type === "INCOME")
    .reduce((sum, i) => sum + Number(i.amount || 0), 0)
);

const fetchPreview = async () => {
  if (!props.sourceBook?.id || !targetBookId.value || !props.entryIds?.length) return;
  const seq = ++previewSeq;
  loadingPreview.value = true;
  previewError.value = "";
  try {
    const res = await api.ledger.previewTransfer({
      sourceBookId: props.sourceBook.id,
      targetBookId: targetBookId.value,
      mode: mode.value,
      entryIds: props.entryIds,
      includeNote: includeNote.value,
    });
    if (seq !== previewSeq) return;
    preview.value = res;
    forceEntryIds.value = [];
    showSkippedList.value = false;
  } catch (err) {
    if (seq !== previewSeq) return;
    previewError.value = err?.message || "加载预览失败";
  } finally {
    if (seq === previewSeq) loadingPreview.value = false;
  }
};

watch(
  () => props.visible,
  (val) => {
    if (!val) {
      preview.value = null;
      previewError.value = "";
      forceEntryIds.value = [];
      return;
    }
    mode.value = "COPY";
    includeNote.value = true;
    showSkippedList.value = false;
    targetBookId.value = candidateBooks.value[0]?.id ?? null;
    fetchPreview();
  },
  { immediate: true }
);

const selectTargetBook = (bookId) => {
  if (String(targetBookId.value) === String(bookId)) return;
  targetBookId.value = bookId;
  fetchPreview();
};

const switchMode = (nextMode) => {
  if (mode.value === nextMode) return;
  mode.value = nextMode;
  fetchPreview();
};

const handleClose = () => {
  emit("close");
};

const confirmExecute = async () => {
  if (submitting.value || !targetBookId.value || actionableCount.value === 0) return;
  submitting.value = true;
  try {
    const res = await api.ledger.executeTransfer({
      sourceBookId: props.sourceBook.id,
      targetBookId: targetBookId.value,
      mode: mode.value,
      entryIds: props.entryIds,
      includeNote: includeNote.value,
      forceEntryIds: forceEntryIds.value,
    });
    emit("completed", res);
  } catch (_) {
  } finally {
    submitting.value = false;
  }
};
</script>

<style lang="scss" scoped>
@import "./sheet-base.scss";

.target-book-grid {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
  margin-bottom: 24rpx;
}
.target-book-card {
  display: flex;
  align-items: center;
  gap: 14rpx;
  padding: 16rpx 18rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 2rpx solid var(--theme-input-border, #e4edf5);
}
.target-book-card.active {
  background: var(--theme-badge-bg, #fff2f7);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.target-book-badge {
  width: 56rpx;
  height: 56rpx;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.target-book-meta {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.target-book-name {
  font-size: 27rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
}
.target-book-type {
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.target-book-check {
  font-size: 28rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff6b9d);
}

.mode-switch-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 12rpx;
  margin-bottom: 24rpx;
}
.mode-card {
  padding: 16rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f8fc);
  border: 2rpx solid var(--theme-input-border, #e4edf5);
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}
.mode-card.active {
  background: var(--theme-badge-bg, #fff1f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.mode-card-head {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.mode-card-title {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
}
.mode-card.active .mode-card-title {
  color: var(--theme-badge-text, #d64580);
}
.mode-default-tag {
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #ffe0ec);
  color: var(--theme-badge-text, #d64580);
  font-size: 18rpx;
  font-weight: 700;
}
.mode-card-desc {
  font-size: 20rpx;
  color: var(--theme-text-muted, #7c95aa);
  line-height: 1.35;
}

.preview-loading-card,
.preview-error-card {
  padding: 36rpx 20rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f8fbfd);
  text-align: center;
  font-size: 25rpx;
  color: var(--theme-text-muted, #64748b);
}
.preview-error-card {
  color: #ef4444;
  background: rgba(239, 68, 68, 0.12);
}

.preview-summary-card {
  padding: 20rpx 22rpx;
  border-radius: 22rpx;
  background: var(--theme-pill-bg, linear-gradient(135deg, #fff5f9 0%, #f3f9fc 100%));
  border: 1rpx solid var(--theme-divider, #f4dce6);
  margin-bottom: 18rpx;
}
.preview-summary-top {
  display: flex;
  flex-direction: column;
  gap: 6rpx;
  margin-bottom: 14rpx;
}
.preview-summary-title {
  font-size: 28rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2c3e50);
}
.preview-summary-amounts {
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #d64580);
}
.preview-stat-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8rpx;
}
.stat-pill {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  font-size: 21rpx;
  font-weight: 700;
}
.stat-pill.ok {
  background: rgba(16, 185, 129, 0.14);
  color: var(--theme-inc-color, #15803d);
}
.stat-pill.skip {
  background: var(--theme-surface-soft, #eef4fa);
  color: var(--theme-text-sub, #5a7c9a);
}
.stat-pill.warn {
  background: rgba(245, 158, 11, 0.16);
  color: #d97706;
}
.stat-pill.blocked {
  background: rgba(239, 68, 68, 0.14);
  color: #ef4444;
}

.info-banner {
  display: flex;
  align-items: flex-start;
  gap: 10rpx;
  padding: 14rpx 18rpx;
  border-radius: 16rpx;
  margin-bottom: 16rpx;
}
.cat-sync-banner {
  background: rgba(16, 185, 129, 0.12);
  border: 1rpx solid rgba(16, 185, 129, 0.3);
}
.info-banner-text {
  flex: 1;
  font-size: 22rpx;
  color: var(--theme-inc-color, #2f6c6e);
  line-height: 1.45;
  font-weight: 600;
}
.warn-banner {
  background: rgba(245, 158, 11, 0.12);
  border: 1rpx solid rgba(245, 158, 11, 0.34);
}
.warn-banner-lines {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}
.warn-banner-text {
  font-size: 22rpx;
  color: #d97706;
  line-height: 1.45;
}

.preview-section {
  margin-bottom: 18rpx;
}
.preview-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10rpx;
}
.section-label.no-mb {
  margin-bottom: 0;
}
.preview-section-hint {
  font-size: 21rpx;
  color: #d97706;
  font-weight: 600;
}

.suspected-card {
  padding: 16rpx;
  border-radius: 18rpx;
  background: rgba(245, 158, 11, 0.1);
  border: 2rpx solid rgba(245, 158, 11, 0.36);
  margin-bottom: 12rpx;
}
.suspected-card.forced {
  background: var(--theme-badge-bg, #fff2f7);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.suspected-top {
  display: flex;
  align-items: flex-start;
  gap: 12rpx;
}
.check-box {
  width: 38rpx;
  height: 38rpx;
  border-radius: 50%;
  border: 3rpx solid var(--theme-input-border, #c8d8e6);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 22rpx;
  font-weight: 800;
  color: var(--theme-accent-text, #fff);
  flex-shrink: 0;
  margin-top: 2rpx;
}
.check-box.on {
  background: var(--theme-accent, #ff6b9d);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.suspected-main {
  flex: 1;
  min-width: 0;
}
.suspected-row {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: 10rpx;
}
.suspected-title {
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2c3e50);
}
.suspected-amt {
  font-size: 26rpx;
  font-weight: 800;
  color: var(--theme-text-main, #334e68);
  flex-shrink: 0;
}
.suspected-amt.income {
  color: var(--theme-inc-color, #16a34a);
}
.suspected-meta {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.matched-box {
  margin-top: 10rpx;
  padding: 10rpx 14rpx;
  border-radius: 12rpx;
  background: var(--theme-surface-soft, rgba(15, 23, 42, 0.04));
  font-size: 21rpx;
  line-height: 1.4;
  color: var(--theme-text-muted, #64748b);
}
.matched-label {
  font-weight: 700;
  color: var(--theme-text-sub, #475569);
}

.collapse-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14rpx 18rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f4f7fb);
}
.collapse-title {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #4b6884);
}
.collapse-arrow {
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
  font-weight: 600;
}
.skipped-list {
  margin-top: 10rpx;
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}
.skipped-row {
  padding: 12rpx 16rpx;
  border-radius: 14rpx;
  background: var(--theme-surface-soft, #f8fbfd);
}
.skipped-row-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
}
.skipped-title {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
}
.skipped-tag {
  font-size: 19rpx;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.skipped-tag.dup {
  background: var(--theme-card-solid, #eef4fa);
  color: var(--theme-text-sub, #5a7c9a);
}
.skipped-tag.blocked {
  background: rgba(239, 68, 68, 0.14);
  color: #ef4444;
}
.skipped-reason {
  display: block;
  margin-top: 4rpx;
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
}

.note-option-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 16rpx 18rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f8fbfd);
}
.note-option-copy {
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.note-option-title {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #334e68);
}
.note-option-desc {
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
}
</style>
