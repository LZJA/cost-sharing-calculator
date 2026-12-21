<template>
  <view v-if="visible && draft" class="ed-mask" @touchmove.stop.prevent>
    <view class="ed-backdrop" @tap="$emit('close')"></view>
    <view class="ed-sheet">
      <view class="ed-head">
        <view>
          <text class="ed-title">装扮 · {{ cardMeta?.name || "卡片" }}</text>
          <text class="ed-sub">上方画布实时预览 · 自由调节内容、字号、位置与文字底板</text>
        </view>
        <view class="ed-close" @tap="$emit('close')">
          <AppIcon name="x" color="#7a93aa" :size="28" />
        </view>
      </view>

      <!-- 双层积木切换 Tab -->
      <view class="ed-tabs">
        <view class="ed-tab" :class="{ active: activeTab === 'content' }" @tap="activeTab = 'content'">
          <text>内容与排版</text>
        </view>
        <view class="ed-tab" :class="{ active: activeTab === 'style' }" @tap="activeTab = 'style'">
          <text>格数与操作</text>
        </view>
      </view>

      <scroll-view class="ed-scroll" scroll-y>
        <view class="ed-body">
          <!-- Tab 1: 卡内内容配置 -->
          <template v-if="activeTab === 'content'">
            <!-- ① 收支核心卡 -->
            <template v-if="draft.type === 'summary'">
              <text class="ed-label">选择展示的指标（可多选）</text>
              <view class="ed-chips">
                <view
                  v-for="f in SUMMARY_FIELD_OPTIONS"
                  :key="f.key"
                  class="ed-chip"
                  :class="{ on: (draft.cfg.fields || []).includes(f.key) }"
                  @tap="toggleSummaryField(f.key)"
                >
                  <text>{{ (draft.cfg.fields || []).includes(f.key) ? "✓ " : "+ " }}{{ f.label }}</text>
                </view>
              </view>
            </template>

            <!-- ② 周期收支卡 -->
            <template v-else-if="draft.type === 'period'">
              <text class="ed-label">选择统计周期</text>
              <view class="ed-seg-3">
                <view
                  v-for="p in PERIOD_OPTIONS"
                  :key="p.key"
                  class="ed-seg"
                  :class="{ active: draft.cfg.period === p.key }"
                  @tap="draft.cfg.period = p.key"
                >
                  <text>{{ p.label }}</text>
                </view>
              </view>
            </template>

            <!-- ③ 单分类收支卡 -->
            <template v-else-if="draft.type === 'category'">
              <text class="ed-label">收支类型</text>
              <view class="ed-seg-2">
                <view
                  class="ed-seg"
                  :class="{ active: draft.cfg.entryType !== 'INCOME' }"
                  @tap="switchCategoryEntryType('EXPENSE')"
                >
                  <text>支出分类</text>
                </view>
                <view
                  class="ed-seg"
                  :class="{ active: draft.cfg.entryType === 'INCOME' }"
                  @tap="switchCategoryEntryType('INCOME')"
                >
                  <text>收入分类（工资/理财等）</text>
                </view>
              </view>

              <text class="ed-label">统计周期</text>
              <view class="ed-seg-3">
                <view
                  v-for="p in CAT_PERIOD_OPTIONS"
                  :key="p.key"
                  class="ed-seg"
                  :class="{ active: draft.cfg.period === p.key }"
                  @tap="draft.cfg.period = p.key"
                >
                  <text>{{ p.label }}</text>
                </view>
              </view>

              <text class="ed-label">选择分类</text>
              <view class="ed-chips">
                <view
                  v-for="c in filteredCategoryOptions"
                  :key="c.categoryKey"
                  class="ed-chip"
                  :class="{ on: draft.cfg.categoryKey === c.categoryKey }"
                  @tap="pickCategory(c)"
                >
                  <text>{{ c.categoryName }}</text>
                </view>
              </view>
            </template>

            <!-- ④ 圆环月度预算卡 -->
            <template v-else-if="draft.type === 'budget'">
              <text class="ed-label">默认展示预算维度（共享账本支持随时切换）</text>
              <view class="ed-seg-2">
                <view
                  class="ed-seg"
                  :class="{ active: draft.cfg.scope !== 'mine' }"
                  @tap="draft.cfg.scope = 'book'"
                >
                  <text>整本总预算</text>
                </view>
                <view
                  class="ed-seg"
                  :class="{ active: draft.cfg.scope === 'mine' }"
                  @tap="draft.cfg.scope = 'mine'"
                >
                  <text>我的个人预算</text>
                </view>
              </view>
              <view class="ed-chips">
                <view
                  class="ed-chip"
                  :class="{ on: draft.cfg.showDailyHint !== false }"
                  @tap="draft.cfg.showDailyHint = draft.cfg.showDailyHint === false"
                >
                  <text>{{ draft.cfg.showDailyHint !== false ? "✓ " : "+ " }}显示日均消费与剩余每日可消费</text>
                </view>
              </view>
            </template>

            <!-- ⑤ 纪念日 / 倒计时卡 -->
            <template v-else-if="draft.type === 'countdown'">
              <text class="ed-label">计时方式</text>
              <view class="ed-seg-2">
                <view
                  v-for="m in COUNTDOWN_MODES"
                  :key="m.key"
                  class="ed-seg"
                  :class="{ active: draft.cfg.mode === m.key }"
                  @tap="draft.cfg.mode = m.key"
                >
                  <text>{{ m.label }}</text>
                </view>
              </view>

              <text class="ed-label">卡片名称（如：相恋纪念 / 距离过年 / 生日）</text>
              <input
                v-model="draft.cfg.label"
                class="ed-input"
                maxlength="12"
                placeholder="例如：距离过年"
              />

              <template v-if="draft.cfg.mode !== 'streak'">
                <text class="ed-label">目标 / 起始日期</text>
                <picker mode="date" :value="draft.cfg.targetDate || '2027-02-06'" @change="onCountdownDateChange">
                  <view class="ed-picker">
                    <text>{{ draft.cfg.targetDate || "点击选择日期" }}</text>
                    <text class="ed-picker-arrow">›</text>
                  </view>
                </picker>
              </template>
            </template>

            <!-- ⑥ 攒钱荷包卡 -->
            <template v-else-if="draft.type === 'wallet'">
              <text class="ed-label">展示哪个荷包（可添加多张荷包卡分别展示）</text>
              <view class="ed-chips">
                <view
                  class="ed-chip"
                  :class="{ on: String(draft.cfg.walletId || 'ALL') === 'ALL' }"
                  @tap="draft.cfg.walletId = 'ALL'"
                >
                  <text>全部荷包汇总</text>
                </view>
                <view
                  v-for="w in wallets"
                  :key="w.id"
                  class="ed-chip"
                  :class="{ on: String(draft.cfg.walletId) === String(w.id) }"
                  @tap="draft.cfg.walletId = String(w.id)"
                >
                  <text>{{ w.name }}</text>
                </view>
              </view>
              <view class="ed-chips">
                <view
                  class="ed-chip"
                  :class="{ on: draft.cfg.showProgress !== false }"
                  @tap="draft.cfg.showProgress = draft.cfg.showProgress === false"
                >
                  <text>{{ draft.cfg.showProgress !== false ? "✓ " : "+ " }}显示进度信息</text>
                </view>
              </view>
            </template>

            <!-- ⑦ 近期流水卡 -->
            <template v-else-if="draft.type === 'recent'">
              <text class="ed-label">显示条数</text>
              <view class="ed-seg-3">
                <view
                  v-for="n in [2, 3, 5]"
                  :key="n"
                  class="ed-seg"
                  :class="{ active: Number(draft.cfg.limit || 3) === n }"
                  @tap="draft.cfg.limit = n"
                >
                  <text>最近 {{ n }} 笔</text>
                </view>
              </view>
              <text class="ed-label">筛选口径</text>
              <view class="ed-seg-3">
                <view
                  class="ed-seg"
                  :class="{ active: (draft.cfg.filter || 'all') === 'all' }"
                  @tap="draft.cfg.filter = 'all'"
                >
                  <text>全部收支</text>
                </view>
                <view
                  class="ed-seg"
                  :class="{ active: draft.cfg.filter === 'expense' }"
                  @tap="draft.cfg.filter = 'expense'"
                >
                  <text>仅看支出</text>
                </view>
                <view
                  class="ed-seg"
                  :class="{ active: draft.cfg.filter === 'mine' }"
                  @tap="draft.cfg.filter = 'mine'"
                >
                  <text>仅本人</text>
                </view>
              </view>
            </template>

            <!-- ⑧ 贴纸 / 画报卡 -->
            <template v-else-if="draft.type === 'poster'">
              <text class="ed-label">叠加内容</text>
              <view class="ed-seg-2">
                <view
                  v-for="pm in POSTER_MODES"
                  :key="pm.key"
                  class="ed-seg"
                  :class="{ active: (draft.cfg.overlayMode || 'slogan') === pm.key }"
                  @tap="draft.cfg.overlayMode = pm.key"
                >
                  <text>{{ pm.label }}</text>
                </view>
              </view>
              <template v-if="(draft.cfg.overlayMode || 'slogan') === 'slogan'">
                <text class="ed-label">主文案（20字内）</text>
                <input
                  v-model="draft.cfg.slogan"
                  class="ed-input"
                  maxlength="20"
                  placeholder="例如：今年攒下 3 万！"
                />
                <text class="ed-label">副标小字（选填，18字内）</text>
                <input
                  v-model="draft.cfg.subSlogan"
                  class="ed-input"
                  maxlength="18"
                  placeholder="例如：自律带来自由 ✨"
                />
              </template>
            </template>

            <!-- 通用数据卡自定义标题（留空沿用默认名） -->
            <template v-if="['summary', 'category', 'wallet', 'period'].includes(draft.type)">
              <text class="ed-label">自定义卡片标题（选填，留空显示默认）</text>
              <input
                v-model="draft.cfg.customTitle"
                class="ed-input"
                maxlength="12"
                placeholder="例如：干饭基金 / 旅行攒钱"
              />
            </template>

            <!-- 通用灵活排版：字号大小 + 九宫格位置 + 文字底板开关与配色 -->
            <template v-if="draft.type !== 'poster' || (draft.cfg.overlayMode || 'slogan') !== 'pure'">
              <view class="ed-divider"></view>
              <text class="ed-label">字体大小</text>
              <view class="ed-seg-4">
                <view
                  v-for="fs in FONT_SCALE_OPTIONS"
                  :key="fs.key"
                  class="ed-seg"
                  :class="{ active: (draft.fontScale || 'md') === fs.key }"
                  @tap="draft.fontScale = fs.key"
                >
                  <text>{{ fs.label }}</text>
                </view>
              </view>

              <text class="ed-label">文字位置（九宫格自由停靠）</text>
              <view class="ed-pos-grid">
                <view
                  v-for="cell in TEXT_POSITION_GRID"
                  :key="cell.key"
                  class="ed-pos-cell"
                  :class="{
                    active:
                      (draft.textVAlign || defaultVAlign) === cell.v &&
                      (draft.textAlign || defaultHAlign) === cell.h,
                  }"
                  @tap="pickTextPos(cell)"
                >
                  <view class="ed-pos-dot"></view>
                  <text class="ed-pos-lbl">{{ cell.label }}</text>
                </view>
              </view>

              <text class="ed-label">文字颜色（点彩虹圆自由取色）</text>
              <view class="ed-swatches">
                <view
                  class="ed-swatch rainbow"
                  :class="{ active: openPadKey === 'textColor' || isCustomTextColor }"
                  @tap="togglePad('textColor')"
                >
                  <view v-if="isCustomTextColor" class="ed-rainbow-inner" :style="{ background: draft.textColor }"></view>
                  <AppIcon v-else name="palette" color="#ffffff" :size="24" raw-color />
                </view>
                <view
                  v-for="col in QUICK_CARD_TEXT_COLORS"
                  :key="col || 'auto-tc'"
                  class="ed-swatch"
                  :class="{ active: (draft.textColor || '') === col, auto: !col }"
                  :style="col ? { background: col } : {}"
                  @tap="pickDraftColor('textColor', col)"
                >
                  <text v-if="!col" class="ed-auto-txt">自动</text>
                </view>
              </view>
              <HsvColorPad
                v-if="openPadKey === 'textColor'"
                :model-value="draft.textColor || ''"
                fallback-hex="#2F4860"
                title="自定义文字颜色"
                @changing="(hex) => (draft.textColor = hex)"
                @change="(hex) => (draft.textColor = hex)"
                @close="openPadKey = ''"
              />

              <text class="ed-label">文字背景底板</text>
              <view class="ed-seg-3">
                <view
                  v-for="bm in TEXT_BG_MODES"
                  :key="bm.key"
                  class="ed-seg"
                  :class="{ active: (draft.textBgMode || defaultTextBgMode) === bm.key }"
                  @tap="draft.textBgMode = bm.key"
                >
                  <text>{{ bm.label }}</text>
                </view>
              </view>

              <template v-if="(draft.textBgMode || defaultTextBgMode) !== 'none'">
                <text class="ed-label">底板颜色（点彩虹圆自由取色）</text>
                <view class="ed-swatches">
                  <view
                    class="ed-swatch rainbow"
                    :class="{ active: openPadKey === 'textBgColor' || isCustomTextBgColor }"
                    @tap="togglePad('textBgColor')"
                  >
                    <view v-if="isCustomTextBgColor" class="ed-rainbow-inner" :style="{ background: draft.textBgColor }"></view>
                    <AppIcon v-else name="palette" color="#ffffff" :size="24" raw-color />
                  </view>
                  <view
                    v-for="col in QUICK_TEXT_BG_COLORS"
                    :key="col || 'auto-tb'"
                    class="ed-swatch"
                    :class="{ active: (draft.textBgColor || '') === col, auto: !col }"
                    :style="col ? { background: col } : {}"
                    @tap="pickDraftColor('textBgColor', col)"
                  >
                    <text v-if="!col" class="ed-auto-txt">自动</text>
                  </view>
                </view>
                <HsvColorPad
                  v-if="openPadKey === 'textBgColor'"
                  :model-value="draft.textBgColor || ''"
                  fallback-hex="#FFFFFF"
                  title="自定义文字底板颜色"
                  @changing="(hex) => (draft.textBgColor = hex)"
                  @change="(hex) => (draft.textBgColor = hex)"
                  @close="openPadKey = ''"
                />
                <view class="ed-slider-row">
                  <text class="ed-label">底板不透明度</text>
                  <text class="ed-val">{{ Math.round(Number(draft.textBgOpacity ?? 84)) }}%</text>
                </view>
                <slider
                  :value="Math.round(Number(draft.textBgOpacity ?? 84))"
                  :min="15"
                  :max="100"
                  :block-size="18"
                  @change="(e) => (draft.textBgOpacity = Number(e.detail.value || 84))"
                  @changing="(e) => (draft.textBgOpacity = Number(e.detail.value || 84))"
                />
              </template>
            </template>
          </template>

          <!-- Tab 2: 占据格数与外观装扮 -->
          <template v-else>
            <text class="ed-label">占据单元格规格（12 列自动密排）</text>
            <view class="ed-span-grid">
              <view
                v-for="s in GRID_SPANS"
                :key="s.key"
                class="ed-span-item"
                :class="{ active: draft.span === s.key }"
                @tap="draft.span = s.key"
              >
                <text class="ed-span-name">{{ s.label }}</text>
                <text class="ed-span-desc">{{ s.desc }}</text>
              </view>
            </view>

            <text class="ed-label">卡片底色（点彩虹圆自由取色，空圆跟随全局主题）</text>
            <view class="ed-swatches">
              <view
                class="ed-swatch rainbow"
                :class="{ active: openPadKey === 'bgColor' || isCustomBgColor }"
                @tap="togglePad('bgColor')"
              >
                <view v-if="isCustomBgColor" class="ed-rainbow-inner" :style="{ background: draft.bgColor }"></view>
                <AppIcon v-else name="palette" color="#ffffff" :size="24" raw-color />
              </view>
              <view
                v-for="col in QUICK_CARD_BG_COLORS"
                :key="col || 'auto'"
                class="ed-swatch"
                :class="{ active: (draft.bgColor || '') === col, auto: !col }"
                :style="col ? { background: col } : {}"
                @tap="pickDraftColor('bgColor', col)"
              >
                <text v-if="!col" class="ed-auto-txt">默认</text>
              </view>
            </view>
            <HsvColorPad
              v-if="openPadKey === 'bgColor'"
              :model-value="draft.bgColor || ''"
              fallback-hex="#FFE4EF"
              title="自定义卡片背景色"
              @changing="(hex) => (draft.bgColor = hex)"
              @change="(hex) => (draft.bgColor = hex)"
              @close="openPadKey = ''"
            />

            <text class="ed-label">背景图快捷操作（精细缩放与位置可在底部「贴图取色」实时调）</text>
            <view class="ed-bg-actions">
              <view class="ed-bg-btn primary" @tap="$emit('pick-image', draft)">
                <text>{{ draft.bgImage ? "更换背景图" : "上传相册图" }}</text>
              </view>
              <view v-if="draft.bgImage" class="ed-bg-btn danger" @tap="clearBgImage">
                <text>清除图片</text>
              </view>
            </view>

            <text class="ed-label">排序与卡片操作（也可在首页按住左上角手柄拖拽排序）</text>
            <view class="ed-ops">
              <view class="ed-op-btn" @tap="$emit('move', -1)"><text>↑ 前移</text></view>
              <view class="ed-op-btn" @tap="$emit('move', 1)"><text>↓ 后移</text></view>
              <view class="ed-op-btn" @tap="$emit('duplicate')"><text>复制一张</text></view>
              <view class="ed-op-btn danger" @tap="$emit('delete')"><text>移除卡片</text></view>
            </view>
          </template>
        </view>
      </scroll-view>

      <view class="ed-footer">
        <button class="ed-btn secondary" @tap="$emit('close')">取消</button>
        <button class="ed-btn primary" @tap="handleSave">保存修改</button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import HsvColorPad from "@/components/HsvColorPad/HsvColorPad.vue";
import {
  CARD_TYPE_CATALOG,
  FONT_SCALE_OPTIONS,
  GRID_SPANS,
  QUICK_CARD_BG_COLORS,
  QUICK_CARD_TEXT_COLORS,
  QUICK_TEXT_BG_COLORS,
  TEXT_POSITION_GRID,
} from "@/utils/homeLayout.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  card: { type: Object, default: null },
  categories: { type: Array, default: () => [] },
  wallets: { type: Array, default: () => [] },
});

const emit = defineEmits(["close", "save", "preview", "delete", "duplicate", "move", "pick-image"]);

const activeTab = ref("content");
const draft = ref(null);
const openPadKey = ref(""); // "" | "textColor" | "textBgColor" | "bgColor"

const isCustomTextColor = computed(() => {
  const c = String(draft.value?.textColor || "");
  return Boolean(c) && !QUICK_CARD_TEXT_COLORS.includes(c);
});
const isCustomTextBgColor = computed(() => {
  const c = String(draft.value?.textBgColor || "");
  return Boolean(c) && !QUICK_TEXT_BG_COLORS.includes(c);
});
const isCustomBgColor = computed(() => {
  const c = String(draft.value?.bgColor || "");
  return Boolean(c) && !QUICK_CARD_BG_COLORS.includes(c);
});

const togglePad = (key) => {
  openPadKey.value = openPadKey.value === key ? "" : key;
};

const pickDraftColor = (field, col) => {
  if (!draft.value) return;
  draft.value[field] = col;
  if (openPadKey.value === field) openPadKey.value = "";
};

const SUMMARY_FIELD_OPTIONS = [
  { key: "expense", label: "本月支出" },
  { key: "income", label: "本月收入" },
  { key: "balance", label: "月结余" },
  { key: "count", label: "账单笔数" },
  { key: "daily", label: "本月日均" },
  { key: "days", label: "累计记账天数" },
];

const PERIOD_OPTIONS = [
  { key: "year", label: "本年" },
  { key: "month", label: "本月" },
  { key: "week", label: "本周" },
];

const CAT_PERIOD_OPTIONS = [
  { key: "month", label: "本月 (月)" },
  { key: "year", label: "本年 (年)" },
  { key: "total", label: "累计 (总)" },
];

const COUNTDOWN_MODES = [
  { key: "countdown", label: "倒计时（距目标剩几天）" },
  { key: "countup", label: "正计时（已过多少天）" },
  { key: "annual", label: "每年循环（生日/纪念日）" },
  { key: "streak", label: "记账累计天数" },
];

const POSTER_MODES = [
  { key: "pure", label: "纯图无字" },
  { key: "slogan", label: "存钱小目标" },
  { key: "date", label: "今日日期" },
  { key: "streak", label: "记账打卡" },
];

const TEXT_BG_MODES = [
  { key: "none", label: "无底板" },
  { key: "pill", label: "磨砂胶囊" },
  { key: "card", label: "圆角色块" },
];

const defaultVAlign = computed(() =>
  draft.value?.type === "poster" ? "bottom" : (draft.value?.type === "countdown" ? "middle" : "top")
);
const defaultHAlign = computed(() =>
  draft.value?.type === "countdown" ? "center" : "left"
);
const defaultTextBgMode = computed(() =>
  draft.value?.type === "poster" ? "pill" : "none"
);

const pickTextPos = (cell) => {
  if (!draft.value || !cell) return;
  draft.value.textVAlign = cell.v;
  draft.value.textAlign = cell.h;
};

const cardMeta = computed(() =>
  CARD_TYPE_CATALOG.find((c) => c.type === draft.value?.type) || null
);

const filteredCategoryOptions = computed(() => {
  const wantType = draft.value?.cfg?.entryType === "INCOME" ? "INCOME" : "EXPENSE";
  const list = (props.categories || []).filter((c) => c.type === wantType);
  // 去重优先保留大类和常用收入子类
  const seen = new Set();
  const res = [];
  for (const item of list) {
    if (!item?.categoryKey || seen.has(item.categoryKey)) continue;
    seen.add(item.categoryKey);
    res.push(item);
  }
  return res;
});

let syncingInitial = false;
watch(
  () => [props.visible, props.card],
  ([vis, card]) => {
    if (!vis || !card) return;
    syncingInitial = true;
    openPadKey.value = "";
    draft.value = JSON.parse(JSON.stringify(card));
    if (!draft.value.cfg) draft.value.cfg = {};
    setTimeout(() => {
      syncingInitial = false;
    }, 0);
  },
  { immediate: true, deep: true }
);

watch(
  draft,
  (val) => {
    if (!props.visible || syncingInitial || !val) return;
    emit("preview", JSON.parse(JSON.stringify(val)));
  },
  { deep: true }
);

const toggleSummaryField = (key) => {
  const list = Array.isArray(draft.value.cfg.fields) ? [...draft.value.cfg.fields] : [];
  const idx = list.indexOf(key);
  if (idx >= 0) {
    if (list.length <= 1) return;
    list.splice(idx, 1);
  } else {
    list.push(key);
  }
  draft.value.cfg.fields = list;
};

const switchCategoryEntryType = (entryType) => {
  draft.value.cfg.entryType = entryType;
  const first = filteredCategoryOptions.value[0];
  if (first) {
    draft.value.cfg.categoryKey = first.categoryKey;
    draft.value.cfg.categoryName = first.categoryName;
  }
};

const pickCategory = (cat) => {
  draft.value.cfg.categoryKey = cat.categoryKey;
  draft.value.cfg.categoryName = cat.categoryName;
};

const onCountdownDateChange = (e) => {
  draft.value.cfg.targetDate = e?.detail?.value || "";
};

const clearBgImage = () => {
  draft.value.bgImage = "";
};

const handleSave = () => {
  emit("save", JSON.parse(JSON.stringify(draft.value)));
};
</script>

<style lang="scss" scoped>
.ed-mask {
  position: fixed;
  inset: 0;
  z-index: 1150;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.ed-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.1);
}
.ed-sheet {
  position: relative;
  z-index: 2;
  max-height: 62vh;
  display: flex;
  flex-direction: column;
  background: var(--theme-card-solid, #ffffff);
  border-radius: 36rpx 36rpx 0 0;
  box-shadow: 0 -14rpx 36rpx rgba(15, 23, 42, 0.14);
  overflow: hidden;
  padding-bottom: 12rpx;
}
.ed-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  padding: 28rpx 28rpx 16rpx;
}
.ed-title {
  display: block;
  font-size: 32rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.ed-sub {
  display: block;
  margin-top: 4rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.ed-close {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f5f9fc);
  flex-shrink: 0;
}
.ed-tabs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10rpx;
  margin: 0 28rpx 14rpx;
  padding: 6rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f9fc);
}
.ed-tab {
  text-align: center;
  padding: 12rpx 0;
  border-radius: 14rpx;
  font-size: 25rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #7a93aa);
}
.ed-tab.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-text-main, #2f4860);
  font-weight: 700;
  box-shadow: 0 2rpx 8rpx rgba(15, 23, 42, 0.08);
}
.ed-scroll {
  flex: 1;
  min-height: 0;
  max-height: 56vh;
}
.ed-body {
  padding: 10rpx 28rpx 28rpx;
  display: flex;
  flex-direction: column;
  gap: 16rpx;
}
.ed-label {
  display: block;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  margin-top: 4rpx;
}
.ed-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
}
.ed-chip {
  padding: 12rpx 22rpx;
  border-radius: 999rpx;
  font-size: 23rpx;
  font-weight: 600;
  background: var(--theme-surface-soft, #f5f9fc);
  color: var(--theme-text-sub, #5a7c9a);
  border: 2rpx solid transparent;
}
.ed-chip.on {
  border-color: var(--theme-accent-solid, #ff6b9d);
  background: var(--theme-pill-bg, #fff5f9);
  color: var(--theme-accent-solid, #ff6b9d);
}
.ed-seg-2 {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12rpx;
}
.ed-seg-3 {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12rpx;
}
.ed-seg {
  text-align: center;
  padding: 15rpx 10rpx;
  border-radius: 16rpx;
  font-size: 23rpx;
  font-weight: 600;
  background: var(--theme-surface-soft, #f5f9fc);
  color: var(--theme-text-sub, #5a7c9a);
  border: 2rpx solid transparent;
}
.ed-seg.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
  background: var(--theme-pill-bg, #fff5f9);
  color: var(--theme-accent-solid, #ff6b9d);
}
.ed-input,
.ed-picker {
  height: 78rpx;
  padding: 0 22rpx;
  border-radius: 18rpx;
  background: var(--theme-input-bg, #f7fafd);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  color: var(--theme-text-main, #2f4860);
  font-size: 27rpx;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.ed-picker-arrow {
  font-size: 32rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.ed-span-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12rpx;
}
.ed-span-item {
  padding: 14rpx 8rpx;
  border-radius: 16rpx;
  text-align: center;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
}
.ed-span-item.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
  background: var(--theme-pill-bg, #fff5f9);
}
.ed-span-name {
  display: block;
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.ed-span-desc {
  display: block;
  margin-top: 4rpx;
  font-size: 19rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.ed-bg-actions {
  display: flex;
  gap: 14rpx;
}
.ed-bg-btn {
  flex: 1;
  text-align: center;
  padding: 18rpx 12rpx;
  border-radius: 18rpx;
  font-size: 25rpx;
  font-weight: 700;
}
.ed-bg-btn.primary {
  background: var(--theme-pill-bg, #fff5f9);
  color: var(--theme-accent-solid, #ff6b9d);
  border: 2rpx solid var(--theme-accent-solid, #ff6b9d);
}
.ed-bg-btn.danger {
  flex: 0 0 180rpx;
  background: rgba(239, 68, 68, 0.1);
  color: #dc2626;
}
.ed-slider-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.ed-val {
  font-size: 23rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.ed-swatches {
  display: flex;
  flex-wrap: wrap;
  gap: 14rpx;
}
.ed-swatch {
  width: 58rpx;
  height: 58rpx;
  border-radius: 50%;
  border: 2rpx solid rgba(15, 23, 42, 0.16);
  display: flex;
  align-items: center;
  justify-content: center;
}
.ed-swatch.auto {
  background: var(--theme-surface-soft, #f5f9fc);
}
.ed-swatch.rainbow {
  background: conic-gradient(#ff5c93, #f59e0b, #10b981, #38bdf8, #8b5cf6, #ff5c93);
  border-color: rgba(255, 255, 255, 0.9);
}
.ed-rainbow-inner {
  width: 30rpx;
  height: 30rpx;
  border-radius: 50%;
  border: 3rpx solid #ffffff;
}
.ed-swatch.active {
  border-color: var(--theme-accent-solid, #ff6b9d);
  box-shadow: 0 0 0 4rpx var(--theme-badge-bg, #fff0f6);
}
.ed-auto-txt {
  font-size: 18rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.ed-ops {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10rpx;
}
.ed-op-btn {
  text-align: center;
  padding: 14rpx 6rpx;
  border-radius: 14rpx;
  font-size: 22rpx;
  font-weight: 600;
  background: var(--theme-surface-soft, #f5f9fc);
  color: var(--theme-text-main, #2f4860);
}
.ed-op-btn.danger {
  background: rgba(239, 68, 68, 0.1);
  color: #dc2626;
}
.ed-footer {
  display: grid;
  grid-template-columns: 1fr 1.6fr;
  gap: 16rpx;
  padding: 16rpx 28rpx 22rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.ed-btn {
  margin: 0;
  height: 82rpx;
  line-height: 82rpx;
  border-radius: 22rpx;
  font-size: 28rpx;
  font-weight: 700;
}
.ed-btn::after {
  border: none;
}
.ed-btn.secondary {
  background: var(--theme-surface-soft, #f5f9fc);
  color: var(--theme-text-sub, #5a7c9a);
}
.ed-btn.primary {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
}
.ed-divider {
  height: 1rpx;
  background: var(--theme-divider, rgba(90, 124, 154, 0.14));
  margin: 6rpx 0;
}
.ed-seg-4 {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10rpx;
}
.ed-pos-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10rpx;
}
.ed-pos-cell {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6rpx;
  padding: 12rpx 8rpx;
  border-radius: 14rpx;
  background: var(--theme-surface-soft, #f5f9fc);
  border: 2rpx solid transparent;
  color: var(--theme-text-sub, #5a7c9a);
}
.ed-pos-cell.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  color: var(--theme-badge-text, #d6336c);
}
.ed-pos-dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.65;
}
.ed-pos-lbl {
  font-size: 21rpx;
  font-weight: 700;
}
</style>
