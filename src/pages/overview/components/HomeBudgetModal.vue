<template>
  <view v-if="visible" class="bm-mask" @touchmove.stop.prevent>
    <view class="bm-backdrop" @tap="$emit('close')"></view>
    <view class="bm-sheet">
      <view class="bm-head">
        <view class="bm-head-copy">
          <text class="bm-title">月度预算设置</text>
          <text class="bm-sub">
            {{
              selectedBook
                ? `正在编辑：${selectedBook.bookName}（${selectedBook.personal ? "个人账本" : "共享账本"}）`
                : "选择账本并设置本月支出上限"
            }}
          </text>
        </view>
        <view class="bm-close" @tap="$emit('close')">
          <AppIcon name="x" color="#7a93aa" :size="28" />
        </view>
      </view>

      <scroll-view class="bm-scroll" scroll-y>
        <view class="bm-body">
          <!-- ① 首页预算卡展示范围（支持快捷预设 + 自由勾选 1～N 个预算页，1 页不滑动、多页左右滑） -->
          <view class="bm-section">
            <view class="bm-section-head">
              <text class="bm-section-title">首页卡片展示范围</text>
              <text class="bm-section-tip">
                {{ selectedSlideKeys.length > 1 ? `已选 ${selectedSlideKeys.length} 页 · 可滑动` : "单页固定显示" }}
              </text>
            </view>
            <view class="bm-filter-seg">
              <view
                v-for="opt in visibleFilterOptions"
                :key="opt.key"
                class="bm-filter-opt"
                :class="{ active: !usingCustomSlides && selectedFilter === opt.key }"
                @tap="pickPresetFilter(opt.key)"
              >
                <text>{{ opt.label }}</text>
              </view>
            </view>
            <view v-if="normalizedBooks.length > 1" class="bm-custom-slides">
              <text class="bm-custom-lbl">自由勾选卡片内显示的页（1项不滑动，2项及以上左右滑动）：</text>
              <view class="bm-slide-chips">
                <view
                  class="bm-slide-chip"
                  :class="{ on: isSlideChecked('all') }"
                  @tap="toggleBudgetSlideKey('all')"
                >
                  <text>{{ isSlideChecked("all") ? "✓ " : "+ " }}所有账本汇总</text>
                </view>
                <view
                  v-for="b in normalizedBooks"
                  :key="`sl-${b.bookId}`"
                  class="bm-slide-chip"
                  :class="{ on: isSlideChecked(`book:${b.bookId}`) }"
                  @tap="toggleBudgetSlideKey(`book:${b.bookId}`)"
                >
                  <text>{{ isSlideChecked(`book:${b.bookId}`) ? "✓ " : "+ " }}{{ b.bookName }}</text>
                </view>
              </view>
            </view>
            <text class="bm-filter-hint">{{ activeFilterHint }}</text>
          </view>

          <!-- ② 多账本切换器（仅当用户拥有 >= 2 个账本时显示） -->
          <view v-if="normalizedBooks.length > 1" class="bm-section">
            <view class="bm-section-head">
              <text class="bm-section-title">选择要设置预算的账本</text>
              <text class="bm-section-tip">共 {{ normalizedBooks.length }} 本</text>
            </view>
            <scroll-view
              id="bm-books-scroll"
              class="bm-books-scroll"
              scroll-x
              scroll-with-animation
              :scroll-left="bookScrollLeft"
              @scroll="onBookScroll"
            >
              <view class="bm-books-row">
                <view
                  v-for="b in normalizedBooks"
                  :key="b.bookId"
                  :id="bookItemId(b.bookId)"
                  class="bm-book-chip"
                  :class="{ active: String(b.bookId) === String(selectedBookId) }"
                  @tap="selectBook(b.bookId)"
                >
                  <text class="bm-book-chip-tag">{{ b.personal ? "个人" : "共享" }}</text>
                  <text class="bm-book-chip-name">{{ b.bookName }}</text>
                </view>
              </view>
            </scroll-view>
            <text v-if="openedFromAll" class="bm-all-tip">
              「所有账本」汇总进度将自动合计你为各账本设置的预算与支出。
            </text>
          </view>

          <!-- ③ 当前所选账本的预算输入框 -->
          <template v-if="selectedBook">
            <view class="bm-card">
              <view class="bm-card-top">
                <text class="bm-card-title">
                  {{
                    selectedBook.personal
                      ? `「${selectedBook.bookName}」月度总预算（元）`
                      : `「${selectedBook.bookName}」账本总预算（全员共用）`
                  }}
                </text>
                <text class="bm-card-hint">留空或 0 不限制</text>
              </view>
              <input
                v-model="bookAmount"
                type="digit"
                :cursor-spacing="24"
                class="bm-input"
                placeholder="例如：5000"
              />
              <text v-if="!selectedBook.personal" class="bm-card-desc">
                统计整个共享账本本月全部有效支出，所有成员均可查看进度。
              </text>
            </view>

            <view v-if="!selectedBook.personal" class="bm-card personal">
              <view class="bm-card-top">
                <text class="bm-card-title">「{{ selectedBook.bookName }}」我的预算（个人维度）</text>
                <text class="bm-card-hint">仅控制本人花费</text>
              </view>
              <input
                v-model="personalAmount"
                type="digit"
                :cursor-spacing="24"
                class="bm-input"
                placeholder="例如：2500"
              />
              <text class="bm-card-desc">
                按你本人在该账本的实际承担支出计算（含分账实担，未分账按本人录入计），与其他成员互不影响。
              </text>
            </view>
          </template>
        </view>
      </scroll-view>

      <view class="bm-footer">
        <button class="bm-btn secondary" @tap="$emit('close')">取消</button>
        <button class="bm-btn primary" :loading="saving" :disabled="saving" @tap="submit">保存设置</button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, getCurrentInstance, nextTick, ref, watch } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import { useScrollCenter } from "@/utils/scrollCenter.js";
import { useRealWeChatUser } from "@/utils/clientEnv.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  isPersonalBook: { type: Boolean, default: true },
  bookBudget: { type: [Number, String], default: null },
  personalBudget: { type: [Number, String], default: null },
  bookBudgets: { type: Array, default: () => [] },
  initialBookId: { type: [Number, String], default: null },
  initialBookFilter: { type: String, default: "all" },
  initialBudgetSlides: { type: Array, default: () => [] },
  cardUid: { type: String, default: "" },
  openedFromAll: { type: Boolean, default: false },
  saving: { type: Boolean, default: false },
});

const emit = defineEmits(["close", "save"]);

const FILTER_OPTIONS = [
  { key: "all", label: "所有账本", hint: "展示全部账本汇总，并支持在预算卡上左右滑动切换每个账本" },
  { key: "personal", label: "个人账本", hint: "预算卡片固定展示你的个人账本本月预算" },
  { key: "shared", label: "共享账本", hint: "预算卡片仅展示共享账本（若有多本共享账本支持左右滑动）" },
];
const { isRealUser } = useRealWeChatUser();
const visibleFilterOptions = computed(() =>
  isRealUser.value ? FILTER_OPTIONS : FILTER_OPTIONS.filter((o) => o.key !== "shared")
);

const instance = getCurrentInstance();
const {
  scrollLeft: bookScrollLeft,
  onScroll: onBookScroll,
  centerById: scrollBookToCenter,
} = useScrollCenter("#bm-books-scroll", { instance });
const bookItemId = (id) => `bm-book-chip-${String(id ?? "0")}`;

const selectedFilter = ref("all");
const selectedSlideKeys = ref([]);
const usingCustomSlides = computed(() => selectedSlideKeys.value.length > 0);
const selectedBookId = ref(null);
const bookAmount = ref("");
const personalAmount = ref("");

const normalizedBooks = computed(() => {
  if (Array.isArray(props.bookBudgets) && props.bookBudgets.length) {
    return props.bookBudgets;
  }
  return [
    {
      bookId: props.initialBookId ?? null,
      bookName: props.isPersonalBook ? "个人账本" : "共享账本",
      personal: props.isPersonalBook,
      budget: {
        monthlyBudget: Number(props.bookBudget || 0),
        personalBudget: { monthlyBudget: Number(props.personalBudget || 0) },
      },
    },
  ];
});

const effectivePresetKeys = () => {
  const list = normalizedBooks.value;
  if (selectedFilter.value === "personal") {
    const p = list.find((b) => b.personal) || list[0];
    return p ? [`book:${p.bookId}`] : [];
  }
  if (selectedFilter.value === "shared") {
    return list.filter((b) => !b.personal).map((b) => `book:${b.bookId}`);
  }
  if (selectedFilter.value.startsWith("book:")) {
    return [selectedFilter.value];
  }
  return list.length > 1 ? ["all", ...list.map((b) => `book:${b.bookId}`)] : list.map((b) => `book:${b.bookId}`);
};

const isSlideChecked = (key) => {
  const active = usingCustomSlides.value ? selectedSlideKeys.value : effectivePresetKeys();
  return active.includes(key);
};

const pickPresetFilter = (key) => {
  selectedFilter.value = key;
  selectedSlideKeys.value = [];
};

const toggleBudgetSlideKey = (key) => {
  const base = usingCustomSlides.value ? [...selectedSlideKeys.value] : effectivePresetKeys();
  const idx = base.indexOf(key);
  if (idx >= 0) {
    if (base.length <= 1) return;
    base.splice(idx, 1);
  } else {
    base.push(key);
  }
  selectedSlideKeys.value = base;
};

const selectedBook = computed(() => {
  const list = normalizedBooks.value;
  if (!list.length) return null;
  return list.find((b) => String(b.bookId) === String(selectedBookId.value)) || list[0];
});

const activeFilterHint = computed(() => {
  if (usingCustomSlides.value) {
    return selectedSlideKeys.value.length > 1
      ? `已自选 ${selectedSlideKeys.value.length} 个预算页，支持左右滑动且每页可独立设置样式与背景图`
      : "仅选 1 页，预算卡固定展示且不启用滑动";
  }
  const found = FILTER_OPTIONS.find((o) => o.key === selectedFilter.value);
  return found ? found.hint : "已锁定指定单本账本（可在「装扮 → 卡片设置」修改）";
});

const hydrateInputsForBook = (book) => {
  const bLim = Number(book?.budget?.monthlyBudget || 0);
  const pLim = Number(book?.budget?.personalBudget?.monthlyBudget || 0);
  bookAmount.value = bLim > 0 ? String(bLim) : "";
  personalAmount.value = pLim > 0 ? String(pLim) : "";
};

const selectBook = (bookId) => {
  selectedBookId.value = bookId;
  const found = normalizedBooks.value.find((b) => String(b.bookId) === String(bookId));
  if (found) hydrateInputsForBook(found);
  nextTick(() => scrollBookToCenter(bookItemId(bookId)));
};

watch(
  () => props.visible,
  (val) => {
    if (!val) return;
    const rawFilter = String(props.initialBookFilter || "all");
    selectedFilter.value = rawFilter;
    selectedSlideKeys.value = Array.isArray(props.initialBudgetSlides)
      ? props.initialBudgetSlides.map((k) => String(k || "")).filter(Boolean)
      : [];
    const list = normalizedBooks.value;
    const target = list.find((b) => String(b.bookId) === String(props.initialBookId)) || list[0];
    selectedBookId.value = target?.bookId ?? null;
    hydrateInputsForBook(target);
    if (list.length > 1 && target?.bookId != null) {
      nextTick(() => scrollBookToCenter(bookItemId(target.bookId)));
    }
  },
  { immediate: true }
);

const parsePositive = (raw) => {
  const n = Number(String(raw || "").trim());
  if (!Number.isFinite(n) || n <= 0) return 0;
  return Math.round(n * 100) / 100;
};

const submit = () => {
  const target = selectedBook.value;
  const isPersonal = target ? Boolean(target.personal) : props.isPersonalBook;
  emit("save", {
    bookId: target?.bookId ?? props.initialBookId ?? null,
    monthlyBudget: parsePositive(bookAmount.value),
    personalMonthlyBudget: parsePositive(personalAmount.value),
    scope: isPersonal ? "BOOK" : "BOTH",
    bookFilter: selectedFilter.value,
    budgetSlides: [...selectedSlideKeys.value],
    cardUid: props.cardUid,
  });
};
</script>

<style lang="scss" scoped>
.bm-mask {
  position: fixed;
  inset: 0;
  z-index: 1180;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.bm-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
}
.bm-sheet {
  position: relative;
  z-index: 2;
  background: var(--theme-card-solid, #ffffff);
  border-radius: 36rpx 36rpx 0 0;
  padding-bottom: 12rpx;
  max-height: 82vh;
  display: flex;
  flex-direction: column;
}
.bm-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12rpx;
  padding: 28rpx 28rpx 18rpx;
  border-bottom: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
  flex-shrink: 0;
}
.bm-head-copy {
  flex: 1;
  min-width: 0;
}
.bm-title {
  display: block;
  font-size: 32rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.bm-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.bm-close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f5f9fc);
  flex-shrink: 0;
}
.bm-scroll {
  max-height: 60vh;
}
.bm-body {
  padding: 22rpx 28rpx;
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}
.bm-section {
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}
.bm-section-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.bm-section-title {
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.bm-section-tip {
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.bm-filter-seg {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10rpx;
  padding: 6rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f9fc);
}
.bm-filter-opt {
  height: 62rpx;
  border-radius: 14rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  transition: all 0.16s ease;
}
.bm-filter-opt.active {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.1);
}
.bm-filter-hint {
  font-size: 21rpx;
  line-height: 1.45;
  color: var(--theme-text-muted, #7a93aa);
}
.bm-custom-slides {
  display: flex;
  flex-direction: column;
  gap: 8rpx;
  margin-top: 4rpx;
}
.bm-custom-lbl {
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.bm-slide-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.bm-slide-chip {
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 700;
  background: var(--theme-surface-soft, #f5f9fc);
  color: var(--theme-text-sub, #5a7c9a);
  border: 2rpx solid transparent;
}
.bm-slide-chip.on {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-solid, #ff6b9d);
}
.bm-books-scroll {
  width: 100%;
  white-space: nowrap;
}
.bm-books-row {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  padding: 2rpx 0;
}
.bm-book-chip {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
  padding: 12rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
  color: var(--theme-text-sub, #5a7c9a);
  flex-shrink: 0;
}
.bm-book-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-solid, #ff6b9d);
}
.bm-book-chip-tag {
  font-size: 18rpx;
  font-weight: 700;
  padding: 2rpx 8rpx;
  border-radius: 999rpx;
  background: rgba(148, 163, 184, 0.18);
}
.bm-book-chip.active .bm-book-chip-tag {
  background: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
.bm-book-chip-name {
  font-size: 24rpx;
  font-weight: 700;
}
.bm-all-tip {
  font-size: 21rpx;
  line-height: 1.45;
  color: var(--theme-text-muted, #7a93aa);
}
.bm-card {
  padding: 22rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f5f9fc);
}
.bm-card.personal {
  border: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.16));
}
.bm-card-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10rpx;
  margin-bottom: 14rpx;
}
.bm-card-title {
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
  flex: 1;
  min-width: 0;
}
.bm-card-hint {
  font-size: 20rpx;
  color: var(--theme-text-muted, #7a93aa);
  flex-shrink: 0;
}
.bm-input {
  height: 80rpx;
  padding: 0 22rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  color: var(--theme-text-main, #2f4860);
  font-size: 30rpx;
  font-weight: 700;
}
.bm-card-desc {
  display: block;
  margin-top: 12rpx;
  font-size: 21rpx;
  line-height: 1.5;
  color: var(--theme-text-muted, #7a93aa);
}
.bm-footer {
  display: grid;
  grid-template-columns: 1fr 1.6fr;
  gap: 16rpx;
  padding: 16rpx 28rpx 22rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
  flex-shrink: 0;
}
.bm-btn {
  margin: 0;
  height: 82rpx;
  line-height: 82rpx;
  border-radius: 22rpx;
  font-size: 28rpx;
  font-weight: 700;
}
.bm-btn::after {
  border: none;
}
.bm-btn.secondary {
  background: var(--theme-surface-soft, #f5f9fc);
  color: var(--theme-text-sub, #5a7c9a);
}
.bm-btn.primary {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
</style>
