<template>
  <view v-if="visible" class="sync-modal-mask">
    <view class="sync-modal-backdrop" @tap="close"></view>
    <view class="sync-modal-sheet">
      <view class="sync-sheet-head">
        <view>
          <view class="sync-sheet-title-row">
            <AppIcon name="wallet" color="#ff6b9d" :size="32" />
            <text class="sync-sheet-title">同步实际支出到记账簿</text>
          </view>
          <text class="sync-sheet-sub">
            {{
              sourceEntryIds.length
                ? (bookMatchesSource
                  ? "保留全部原始记账明细、日期与分类，在原流水上记录各成员实际承担份额"
                  : "可将本人分账实担份额按原消费日期与类目同步到所选账本")
                : "将本次分账结果按成员实际承担写入所选账本"
            }}
          </text>
        </view>
        <text class="sync-sheet-close" @tap="close">✕</text>
      </view>

      <view class="sync-sheet-body-wrap">
        <scroll-view class="sync-sheet-scroll" scroll-y>
          <view class="sync-sheet-inner">
            <!-- 1. 选择目标账本 -->
            <text class="sync-section-label">选择要写入的记账本</text>
            <view v-if="loading" class="sync-loading-hint">正在加载账本与成员…</view>
            <scroll-view
              v-else
              class="sync-book-scroll"
              scroll-x
              scroll-with-animation
              :scroll-left="syncBookScrollLeft"
              :show-scrollbar="false"
              @scroll="onSyncBookScroll"
            >
              <view class="sync-book-row">
                <view
                  v-for="book in books"
                  :key="book.id"
                  :id="'sync-book-' + book.id"
                  class="sync-book-chip"
                  :class="{
                    active: String(selectedBookId) === String(book.id),
                    synced: isBookSynced(book.id),
                  }"
                  @tap="selectBook(book)"
                >
                  <view class="sync-book-name-row">
                    <text class="sync-book-name">{{ book.name }}</text>
                    <text v-if="isBookSynced(book.id)" class="sync-book-done">已同步 ✓</text>
                  </view>
                  <text class="sync-book-badge">
                    {{ book.personal !== false ? "个人" : `共享·${book.memberCount || (book.members?.length || 2)}人` }}
                  </text>
                </view>
              </view>
            </scroll-view>

            <view v-if="isSelectedBookSynced" class="sync-warn-bar">
              <text class="sync-warn-text">该分账单已同步到「{{ activeBook?.name }}」，可切换上方其他账本再同步一份</text>
            </view>

            <!-- 2. 分账成员 -> 账本成员映射 -->
            <view class="sync-section-head">
              <text class="sync-section-label no-mb">分账成员对应到账本成员</text>
              <text class="sync-section-tip">外部人员选「不计入」</text>
            </view>
            <view class="sync-map-list">
              <view
                v-for="share in positiveShares"
                :key="share.key || share.name"
                class="sync-map-card"
                :class="{ mapped: memberMapping[share.key] != null }"
              >
                <view class="sync-map-top">
                  <view class="sync-map-member">
                    <text class="sync-map-name">{{ share.name }}</text>
                    <text class="sync-map-amt">¥{{ Number(share.amount || 0).toFixed(2) }}</text>
                  </view>
                  <text class="sync-map-arrow">→</text>
                  <text class="sync-map-target" :class="{ muted: memberMapping[share.key] == null }">
                    {{ mappedBookMemberLabel(memberMapping[share.key]) }}
                  </text>
                </view>
                <view class="sync-target-chips">
                  <view
                    class="sync-target-chip"
                    :class="{ active: memberMapping[share.key] == null }"
                    @tap="setShareMemberTarget(share.key, null)"
                  >不计入</view>
                  <view
                    v-for="m in activeBookMembers"
                    :key="m.accountId"
                    class="sync-target-chip member"
                    :class="{ active: String(memberMapping[share.key]) === String(m.accountId) }"
                    @tap="setShareMemberTarget(share.key, m.accountId)"
                  >
                    {{ isCurrentUser(m.accountId) ? `${m.displayName}(我)` : m.displayName }}
                  </view>
                </view>
              </view>
            </view>

            <view class="sync-preview-bar" :class="{ empty: !aggregatedPreview.length }">
              <text v-if="aggregatedPreview.length && isInPlaceAttribution" class="sync-preview-text">
                {{ previewText }}。更新 {{ sourceEntryIds.length }} 笔的承担份额，原明细和分类保留。
              </text>
              <text v-else-if="aggregatedPreview.length && isCrossBookPreserveDetails" class="sync-preview-text">
                按原类目与日期同步实担明细到「{{ activeBook?.name }}」：{{ previewText }}（共 ¥{{ previewTotal }}）
              </text>
              <text v-else-if="aggregatedPreview.length" class="sync-preview-text">
                将写入 {{ aggregatedPreview.length }} 条支出：{{ previewText }}（共 ¥{{ previewTotal }}）
              </text>
              <text v-else class="sync-preview-text">请至少为一位分账成员选择对应的账本成员</text>
            </view>

            <!-- 3. 归类与描述（仅在新建汇总记录时展示；原位挂载或按原明细同步时自动沿用每笔原分类与原日期） -->
            <template v-if="!isInPlaceAttribution && !isCrossBookPreserveDetails">
            <text class="sync-section-label">账单分类与描述</text>
            <view class="sync-field-box">
              <text class="sync-field-label">事项标题</text>
              <input
                v-model="form.title"
                maxlength="50"
                class="sync-field-input"
                placeholder="例如：12月水电燃分账、聚餐分账"
              />
            </view>

            <view class="sync-field-box">
              <view class="sync-cat-head" @tap="catPickerOpen = !catPickerOpen">
                <view>
                  <text class="sync-field-label no-mb">支出分类</text>
                  <text class="sync-cat-selected">{{ categoryBreadcrumb }}</text>
                </view>
                <text class="sync-cat-toggle">{{ catPickerOpen ? "收起 ▲" : "更换分类 ›" }}</text>
              </view>
              <view v-if="catPickerOpen" class="sync-cat-picker">
                <view class="sync-parent-chips">
                  <view
                    v-for="grp in categoryTree"
                    :key="grp.key"
                    class="sync-parent-chip"
                    :class="{ active: parentKey === grp.key }"
                    @tap="selectGroup(grp)"
                  >
                    <text>{{ grp.name }}</text>
                  </view>
                </view>
                <view v-if="activeGroup" class="sync-sub-chips">
                  <template v-if="activeGroup.children?.length">
                    <view
                      v-for="sub in activeGroup.children"
                      :key="sub.key"
                      class="sync-sub-chip"
                      :class="{ active: form.categoryKey === sub.key }"
                      @tap="selectCategory(sub)"
                    >{{ sub.name }}</view>
                  </template>
                  <view
                    v-else
                    class="sync-sub-chip"
                    :class="{ active: form.categoryKey === activeGroup.key }"
                    @tap="selectCategory({ key: activeGroup.key, name: activeGroup.name, parentKey: activeGroup.key })"
                  >{{ activeGroup.name }}（直接记入）</view>
                </view>
              </view>
            </view>

            <view class="sync-field-row">
              <view class="sync-field-box half">
                <text class="sync-field-label">入账日期</text>
                <picker mode="date" :value="form.entryDate" @change="(e) => (form.entryDate = e.detail.value)">
                  <view class="sync-date-val">{{ form.entryDate }} ›</view>
                </picker>
              </view>
              <view class="sync-field-box half">
                <text class="sync-field-label">支付方式</text>
                <picker
                  mode="selector"
                  :range="paymentMethods"
                  :value="Math.max(0, paymentMethods.indexOf(form.paymentMethod))"
                  @change="(e) => (form.paymentMethod = paymentMethods[e.detail.value] || '微信支付')"
                >
                  <view class="sync-date-val">{{ form.paymentMethod }} ›</view>
                </picker>
              </view>
            </view>
            </template>

            <!-- 4. 未保存试算时：是否同时保存为分账历史账单 -->
            <view v-if="allowSaveBillOption && !bill?.id" class="sync-replace-card save-bill-card">
              <view class="sync-replace-copy">
                <text class="sync-replace-title">同时保存为分账历史账单</text>
                <text class="sync-replace-desc">
                  {{
                    form.saveBillTogether
                      ? "确认后将先保存分账单并建立双向关联，后续可随时查看明细与报表"
                      : "仅写入记账本，不在分账历史账单中留存记录（适合临时试算）"
                  }}
                </text>
              </view>
              <AppSwitch
                :checked="form.saveBillTogether"
                color="#ff6b9d"
                @change="(e) => (form.saveBillTogether = e.detail.value)"
              />
            </view>

            <!-- 5. 原位挂载 / 跨账本保留原明细模式提示与开关 -->
            <view v-if="sourceEntryIds.length && bookMatchesSource" class="sync-replace-card in-place-card">
              <view class="sync-replace-copy">
                <text class="sync-replace-title">
                  ✓ 保留原 {{ sourceEntryIds.length }} 笔记账明细与类目（共 ¥{{ sourceTotal.toFixed(2) }}）
                </text>
                <text class="sync-replace-desc">
                  按原日期和分类统计消费，点成员可对比实际承担和垫付金额。
                </text>
              </view>
            </view>
            <view v-else-if="sourceEntryIds.length && !bookMatchesSource" class="sync-replace-card">
              <view class="sync-replace-copy">
                <text class="sync-replace-title">
                  按原消费日期与类目逐笔同步（{{ sourceEntryIds.length }} 笔）
                </text>
                <text class="sync-replace-desc">
                  {{
                    form.preserveDetailsInTarget
                      ? "开启后将实担份额按每笔原日期、原分类写入目标账本（自动去重，保留完整分类统计）"
                      : "每位对应成员写入 1 条分账汇总记录"
                  }}
                </text>
              </view>
              <AppSwitch
                :checked="form.preserveDetailsInTarget"
                color="#ff6b9d"
                @change="(e) => (form.preserveDetailsInTarget = e.detail.value)"
              />
            </view>
          </view>
        </scroll-view>
      </view>

      <view class="sync-sheet-footer">
        <button class="sync-btn secondary" @tap="close">暂不同步</button>
        <button
          class="sync-btn primary"
          :loading="submitting"
          :disabled="submitting || loading || !aggregatedPreview.length || isSelectedBookSynced"
          @tap="submit"
        >
          {{
            isSelectedBookSynced
              ? "该账本已同步"
              : (allowSaveBillOption && !bill?.id && form.saveBillTogether ? "保存并同步到账本" : "确认同步到账本")
          }}
        </button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import dayjs from "dayjs";
import api from "@/api/costSharingApi.js";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import AppSwitch from "@/components/AppSwitch/AppSwitch.vue";
import { getBillFees } from "@/utils/formula.js";
import { useScrollCenter } from "@/utils/scrollCenter.js";
import {
  aggregateSplitAllocations,
  buildCategoryTree,
  buildInitialSplitMemberMapping,
  buildPerFeeMemberAllocations,
  buildSplitSyncTitle,
  DEFAULT_EXPENSE_CATEGORIES,
  DEFAULT_EXPENSE_GROUPS,
  DEFAULT_PAYMENT_METHODS,
  inferSplitSyncCategory,
  loadLastSyncBookId,
  loadSplitSyncMemory,
  resolveActiveLedgerBook,
  resolveCategoryParentKey,
  saveSplitSyncMemory,
} from "@/utils/ledger.js";

const props = defineProps({
  visible: { type: Boolean, default: false },
  bill: { type: Object, default: null },
  calculatorId: { type: [Number, String], default: null },
  calculatorName: { type: String, default: "" },
  sourceEntryIds: { type: Array, default: () => [] },
  sourceEntries: { type: Array, default: () => [] },
  sourceAllocations: { type: Array, default: () => [] },
  sourceBookId: { type: [Number, String], default: null },
  syncedBookIds: { type: Array, default: () => [] },
  allowSaveBillOption: { type: Boolean, default: false },
  ensureBillSaved: { type: Function, default: null },
});

const emit = defineEmits(["close", "synced"]);

const loading = ref(false);
const submitting = ref(false);
const catPickerOpen = ref(false);
const books = ref([]);
const selectedBookId = ref(null);
const currentAccountId = ref(null);
const categories = ref([]);
const groups = ref([]);
const parentKey = ref("cat_other_expense");
const paymentMethods = ref(["微信支付", "支付宝", "银行卡", "现金", "其他"]);
const memberMapping = ref({});
const localSyncedBookIds = ref([]);

const form = ref({
  title: "",
  categoryKey: "other_expense",
  categoryName: "其他支出",
  entryDate: dayjs().format("YYYY-MM-DD"),
  paymentMethod: "微信支付",
  preserveDetailsInTarget: true,
  saveBillTogether: true,
});

const positiveShares = computed(() =>
  (props.bill?.shares || []).filter((s) => Number(s?.amount || 0) > 0)
);

const allSyncedBookIds = computed(() => {
  const set = new Set();
  (props.syncedBookIds || []).forEach((id) => { if (id != null) set.add(String(id)); });
  (props.bill?.syncedBookIds || []).forEach((id) => { if (id != null) set.add(String(id)); });
  localSyncedBookIds.value.forEach((id) => { if (id != null) set.add(String(id)); });
  return set;
});

const isBookSynced = (bookId) => Boolean(props.bill?.id && bookId != null && allSyncedBookIds.value.has(String(bookId)));

const activeBook = computed(() =>
  books.value.find((b) => String(b.id) === String(selectedBookId.value)) || books.value[0] || null
);

const isSelectedBookSynced = computed(() => activeBook.value ? isBookSynced(activeBook.value.id) : false);

const activeBookMembers = computed(() => {
  const book = activeBook.value;
  if (!book) return [];
  if (Array.isArray(book.members) && book.members.length) return book.members;
  if (book.ownerId != null) {
    return [{ accountId: book.ownerId, displayName: book.ownerName || "我", role: "OWNER" }];
  }
  if (currentAccountId.value != null) {
    return [{ accountId: currentAccountId.value, displayName: "我", role: "OWNER" }];
  }
  return [];
});

const bookMatchesSource = computed(() =>
  props.sourceBookId != null && selectedBookId.value != null && String(props.sourceBookId) === String(selectedBookId.value)
);

const isInPlaceAttribution = computed(() =>
  props.sourceEntryIds.length > 0 && (bookMatchesSource.value || props.sourceBookId == null)
);

const isCrossBookPreserveDetails = computed(() =>
  props.sourceEntryIds.length > 0 && !bookMatchesSource.value && props.sourceBookId != null && Boolean(form.value.preserveDetailsInTarget)
);

const sourceTotal = computed(() =>
  (props.sourceEntries || []).reduce((sum, e) => sum + Number(e?.amount || 0), 0)
);

const categoryTree = computed(() => {
  const cats = categories.value.length ? categories.value : DEFAULT_EXPENSE_CATEGORIES;
  const grps = groups.value.length ? groups.value : DEFAULT_EXPENSE_GROUPS;
  return buildCategoryTree("EXPENSE", cats, grps);
});

const activeGroup = computed(() => {
  const tree = categoryTree.value;
  return tree.find((g) => g.key === parentKey.value) || tree[0] || null;
});

const categoryBreadcrumb = computed(() => {
  const gName = activeGroup.value?.name || "";
  const cName = form.value.categoryName || "";
  if (gName && cName && gName !== cName) return `${gName} · ${cName}`;
  return cName || gName || "其他支出";
});

const aggregatedPreview = computed(() =>
  aggregateSplitAllocations(positiveShares.value, memberMapping.value)
);

const previewText = computed(() =>
  aggregatedPreview.value
    .map((item) => {
      const m = activeBookMembers.value.find((mb) => String(mb.accountId) === String(item.accountId));
      const label = m?.displayName || "成员";
      return `${label} ¥${Number(item.amount || 0).toFixed(2)}`;
    })
    .join("、")
);

const previewTotal = computed(() =>
  aggregatedPreview.value.reduce((sum, item) => sum + Number(item.amount || 0), 0).toFixed(2)
);

const isCurrentUser = (accountId) =>
  currentAccountId.value != null && String(currentAccountId.value) === String(accountId);

const mappedBookMemberLabel = (accountId) => {
  if (accountId == null) return "不计入账本";
  const hit = activeBookMembers.value.find((m) => String(m.accountId) === String(accountId));
  if (!hit) return "不计入账本";
  return isCurrentUser(hit.accountId) ? `${hit.displayName}(我)` : hit.displayName;
};

const setShareMemberTarget = (shareKey, accountId) => {
  memberMapping.value = { ...memberMapping.value, [shareKey]: accountId };
};

const selectCategory = (cat) => {
  if (!cat) return;
  form.value.categoryKey = cat.key;
  form.value.categoryName = cat.name;
  if (cat.parentKey) parentKey.value = cat.parentKey;
};

const selectGroup = (group) => {
  if (!group) return;
  parentKey.value = group.key;
  const children = group.children || [];
  if (children.length) {
    if (!children.some((c) => c.key === form.value.categoryKey)) {
      selectCategory(children[0]);
    }
  } else {
    selectCategory({ key: group.key, name: group.name, parentKey: group.key });
  }
};

const applyContextForBook = async (book) => {
  if (!book) return;
  selectedBookId.value = book.id;
  catPickerOpen.value = false;

  let cats = [...DEFAULT_EXPENSE_CATEGORIES];
  let grps = [...DEFAULT_EXPENSE_GROUPS];
  try {
    const res = api.ledger?.categories ? await api.ledger.categories(book.id) : null;
    if (res?.expense?.length) cats = res.expense;
    if (res?.expenseGroups?.length) grps = res.expenseGroups;
    if (res?.paymentMethods?.length) paymentMethods.value = res.paymentMethods;
  } catch (_) {}
  if (String(selectedBookId.value) !== String(book.id)) return;
  categories.value = cats;
  groups.value = grps;

  const memory = loadSplitSyncMemory(props.calculatorId, book.id);
  const activeFees = getBillFees(props.bill);

  memberMapping.value = buildInitialSplitMemberMapping({
    shares: positiveShares.value,
    book,
    currentAccountId: currentAccountId.value,
    savedMapping: memory?.memberMapping || null,
  });

  const inferredKey = inferSplitSyncCategory({
    sourceEntries: props.sourceEntries,
    fees: activeFees,
    calculatorName: props.calculatorName || "",
    savedCategoryKey: memory?.categoryKey || "",
    availableCategories: cats,
  });
  const matchedCat = cats.find((c) => c.key === inferredKey)
    || grps.find((g) => g.key === inferredKey)
    || cats[cats.length - 1];
  if (matchedCat) {
    form.value.categoryKey = matchedCat.key;
    form.value.categoryName = matchedCat.name;
    parentKey.value = resolveCategoryParentKey("EXPENSE", matchedCat.key, cats, grps);
  }

  form.value.preserveDetailsInTarget = props.sourceEntryIds.length > 0;
};

const {
  scrollLeft: syncBookScrollLeft,
  onScroll: onSyncBookScroll,
  centerById: centerSyncBookChip,
} = useScrollCenter(".sync-book-scroll");

const selectBook = async (book) => {
  if (!book) return;
  centerSyncBookChip(`sync-book-${book.id}`);
  if (String(book.id) === String(selectedBookId.value)) return;
  await applyContextForBook(book);
};

const initSheet = async () => {
  if (!props.bill) return;
  loading.value = true;
  catPickerOpen.value = false;
  localSyncedBookIds.value = [];

  const activeFees = getBillFees(props.bill);
  const billYear = Number(props.bill.year || dayjs().year());
  const billMonth = Number(props.bill.month || (dayjs().month() + 1));
  const srcDate = props.sourceEntries[0]?.entryDate;
  const fallbackDate = billYear === dayjs().year() && billMonth === dayjs().month() + 1
    ? dayjs().format("YYYY-MM-DD")
    : `${billYear}-${String(billMonth).padStart(2, "0")}-01`;

  form.value.title = buildSplitSyncTitle({
    month: billMonth,
    fees: activeFees,
    calculatorName: props.calculatorName || "",
    sourceEntries: props.sourceEntries,
  });
  form.value.entryDate = srcDate || fallbackDate;
  form.value.paymentMethod = props.sourceEntries[0]?.paymentMethod || DEFAULT_PAYMENT_METHODS[0] || "微信支付";
  form.value.saveBillTogether = true;

  try {
    const [booksList, me] = await Promise.all([
      api.ledger?.books ? api.ledger.books() : Promise.resolve([]),
      currentAccountId.value != null
        ? Promise.resolve({ id: currentAccountId.value })
        : (api.auth?.me ? api.auth.me().catch(() => null) : Promise.resolve(null)),
    ]);
    if (me?.id != null) currentAccountId.value = me.id;
    books.value = Array.isArray(booksList) ? booksList : [];

    const lastBookId = loadLastSyncBookId(props.calculatorId);
    const preferredBookId = props.sourceBookId ?? lastBookId;
    // 若首选账本已同步，优先挑一本未同步的账本
    let initialBook = resolveActiveLedgerBook(books.value, preferredBookId);
    if (initialBook && isBookSynced(initialBook.id)) {
      const unsynced = books.value.find((b) => !isBookSynced(b.id));
      if (unsynced) initialBook = unsynced;
    }
    if (initialBook) {
      await applyContextForBook(initialBook);
    }
  } catch (_) {
  } finally {
    loading.value = false;
  }
};

watch(() => props.visible, (val) => {
  if (val) initSheet();
});

const close = () => {
  catPickerOpen.value = false;
  emit("close");
};

const submit = async () => {
  if (submitting.value || !activeBook.value || isSelectedBookSynced.value) return;
  const allocations = aggregatedPreview.value;
  if (!allocations.length) {
    uni.showToast({ title: "请至少对应一位账本成员", icon: "none" });
    return;
  }
  const billMonth = Number(props.bill?.month || (dayjs().month() + 1));
  const title = (form.value.title || "").trim() || `${billMonth}月分账支出`;
  const passSourceIds = isInPlaceAttribution.value || isCrossBookPreserveDetails.value;

  submitting.value = true;
  try {
    let targetBill = props.bill;
    if (!targetBill?.id && props.allowSaveBillOption && form.value.saveBillTogether && typeof props.ensureBillSaved === "function") {
      const saved = await props.ensureBillSaved();
      if (!saved?.id) {
        submitting.value = false;
        return;
      }
      targetBill = saved;
    }

    const activeFees = getBillFees(targetBill);
    const entryFeeKeys = {};
    const entryFeeNames = {};
    (props.sourceAllocations || []).forEach((item) => {
      if (item?.entryId != null && item?.feeKey) {
        entryFeeKeys[item.entryId] = item.feeKey;
        if (item.feeName) entryFeeNames[item.entryId] = item.feeName;
      }
    });
    const feeMemberAmounts = typeof buildPerFeeMemberAllocations === "function"
      ? buildPerFeeMemberAllocations(targetBill?.shares || [], memberMapping.value, activeFees)
      : {};

    const totalNum = Number(targetBill?.totalAmount || 0);
    const res = await api.ledger.applySplitResult({
      bookId: activeBook.value.id,
      billId: targetBill?.id || null,
      calculatorId: props.calculatorId ? Number(props.calculatorId) : null,
      calculatorName: props.calculatorName || "",
      title,
      categoryKey: form.value.categoryKey,
      categoryName: form.value.categoryName,
      entryDate: form.value.entryDate,
      paymentMethod: form.value.paymentMethod,
      note: targetBill?.note || "",
      billTotalAmount: Number(totalNum.toFixed(2)),
      replaceSourceEntryIds: passSourceIds ? [...props.sourceEntryIds] : [],
      entryFeeKeys: Object.keys(entryFeeKeys).length ? entryFeeKeys : null,
      entryFeeNames: Object.keys(entryFeeNames).length ? entryFeeNames : null,
      feeMemberAmounts: Object.keys(feeMemberAmounts).length ? feeMemberAmounts : null,
      preserveDetailsInTarget: isCrossBookPreserveDetails.value,
      allocations,
    });

    saveSplitSyncMemory(props.calculatorId, activeBook.value.id, {
      memberMapping: { ...memberMapping.value },
      categoryKey: form.value.categoryKey,
    });

    if (targetBill?.id) {
      localSyncedBookIds.value = [...new Set([...localSyncedBookIds.value, activeBook.value.id])];
    }

    const inPlaceCount = Number(res?.updatedInPlaceCount || 0);
    if (inPlaceCount > 0) {
      uni.showToast({ title: `已更新 ${inPlaceCount} 笔分摊份额，原明细已保留`, icon: "success", duration: 2400 });
    } else {
      const createdCount = res?.createdEntries?.length || allocations.length;
      uni.showToast({ title: `已同步 ${createdCount} 条实担明细到账本`, icon: "success", duration: 2400 });
    }

    emit("synced", {
      bookId: activeBook.value.id,
      bookName: res?.bookName || activeBook.value.name || "记账本",
      replacedCount: res?.replacedCount || 0,
      updatedInPlaceCount: inPlaceCount,
      replacedSource: isInPlaceAttribution.value,
      savedBill: targetBill?.id ? targetBill : null,
    });
    close();
  } catch (_) {
  } finally {
    submitting.value = false;
  }
};
</script>

<style lang="scss" scoped>
.sync-modal-mask {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 120;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.sync-modal-backdrop {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(15, 23, 42, 0.48);
}
.sync-modal-sheet {
  position: relative;
  z-index: 2;
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-text-main, #1e293b);
  border-radius: 36rpx 36rpx 0 0;
  max-height: 86vh;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  padding-bottom: env(safe-area-inset-bottom);
}
.sync-sheet-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16rpx;
  padding: 28rpx 30rpx 20rpx;
  border-bottom: 1rpx solid var(--theme-divider, #f1f5f9);
}
.sync-sheet-title-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
}
.sync-sheet-title {
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #1e293b);
}
.sync-sheet-sub {
  display: block;
  margin-top: 6rpx;
  font-size: 22rpx;
  color: var(--theme-text-muted, #64748b);
  line-height: 1.45;
}
.sync-sheet-close {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-muted, #64748b);
  font-size: 28rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.sync-sheet-body-wrap {
  flex: 1;
  min-height: 0;
  overflow: hidden;
}
.sync-sheet-scroll {
  max-height: 62vh;
}
.sync-sheet-inner {
  padding: 22rpx 30rpx 28rpx;
}
.sync-section-label {
  display: block;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #334155);
  margin-bottom: 12rpx;
}
.sync-section-label.no-mb {
  margin-bottom: 0;
}
.sync-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 22rpx 0 12rpx;
}
.sync-section-tip {
  font-size: 22rpx;
  color: var(--theme-text-muted, #94a3b8);
}
.sync-loading-hint {
  padding: 20rpx;
  text-align: center;
  font-size: 24rpx;
  color: var(--theme-text-muted, #94a3b8);
}
.sync-book-scroll {
  width: 100%;
  white-space: nowrap;
}
.sync-book-row {
  display: inline-flex;
  gap: 14rpx;
  padding-bottom: 4rpx;
}
.sync-book-chip {
  display: inline-flex;
  flex-direction: column;
  gap: 4rpx;
  padding: 14rpx 22rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 2rpx solid var(--theme-input-border, #e2e8f0);
  min-width: 170rpx;
}
.sync-book-chip.active {
  background: var(--theme-badge-bg, #fff1f5);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.sync-book-chip.synced {
  border-color: rgba(22, 163, 74, 0.4);
  background: rgba(16, 185, 129, 0.12);
}
.sync-book-chip.active.synced {
  border-color: var(--theme-inc-color, #16a34a);
}
.sync-book-name-row {
  display: flex;
  align-items: center;
  gap: 8rpx;
}
.sync-book-name {
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
}
.sync-book-done {
  font-size: 19rpx;
  font-weight: 700;
  color: var(--theme-inc-color, #15803d);
  background: rgba(16, 185, 129, 0.16);
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
}
.sync-book-badge {
  font-size: 20rpx;
  color: var(--theme-text-muted, #64748b);
}
.sync-warn-bar {
  margin-top: 12rpx;
  padding: 14rpx 18rpx;
  border-radius: 16rpx;
  background: rgba(16, 185, 129, 0.12);
  border: 1rpx solid rgba(16, 185, 129, 0.32);
}
.sync-warn-text {
  font-size: 22rpx;
  color: var(--theme-inc-color, #15803d);
  font-weight: 600;
}
.sync-map-list {
  display: flex;
  flex-direction: column;
  gap: 14rpx;
}
.sync-map-card {
  padding: 16rpx 18rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 1rpx solid var(--theme-input-border, #e2e8f0);
}
.sync-map-card.mapped {
  background: var(--theme-pill-bg, #fff9fb);
  border-color: var(--theme-accent-solid, #fecdd3);
}
.sync-map-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
  margin-bottom: 12rpx;
}
.sync-map-member {
  display: flex;
  align-items: baseline;
  gap: 10rpx;
}
.sync-map-name {
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
}
.sync-map-amt {
  font-size: 26rpx;
  font-weight: 800;
  color: var(--theme-accent-solid, #ff6b9d);
}
.sync-map-arrow {
  font-size: 22rpx;
  color: var(--theme-text-muted, #94a3b8);
}
.sync-map-target {
  font-size: 23rpx;
  font-weight: 700;
  color: var(--theme-inc-color, #0f766e);
}
.sync-map-target.muted {
  color: var(--theme-text-muted, #94a3b8);
  font-weight: 500;
}
.sync-target-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.sync-target-chip {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  color: var(--theme-text-sub, #64748b);
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-input-border, #e2e8f0);
}
.sync-target-chip.active {
  background: var(--theme-text-sub, #334155);
  color: var(--theme-card-solid, #ffffff);
  border-color: transparent;
  font-weight: 700;
}
.sync-target-chip.member.active {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  border-color: transparent;
}
.sync-preview-bar {
  margin: 18rpx 0 22rpx;
  padding: 14rpx 18rpx;
  border-radius: 16rpx;
  background: rgba(16, 185, 129, 0.12);
  border: 1rpx solid rgba(16, 185, 129, 0.32);
}
.sync-preview-bar.empty {
  background: rgba(239, 68, 68, 0.12);
  border-color: rgba(239, 68, 68, 0.32);
}
.sync-preview-text {
  font-size: 23rpx;
  color: var(--theme-inc-color, #065f46);
  line-height: 1.5;
  font-weight: 600;
}
.sync-preview-bar.empty .sync-preview-text {
  color: #ef4444;
}
.sync-field-box {
  padding: 14rpx 18rpx;
  border-radius: 18rpx;
  background: var(--theme-input-bg, #f8fafc);
  border: 1rpx solid var(--theme-input-border, #e2e8f0);
  margin-bottom: 14rpx;
}
.sync-field-box.half {
  flex: 1;
  margin-bottom: 0;
}
.sync-field-row {
  display: flex;
  gap: 14rpx;
  margin-bottom: 16rpx;
}
.sync-field-label {
  display: block;
  font-size: 21rpx;
  color: var(--theme-text-muted, #64748b);
  margin-bottom: 6rpx;
}
.sync-field-label.no-mb {
  margin-bottom: 0;
}
.sync-field-input {
  font-size: 27rpx;
  color: var(--theme-text-main, #1e293b);
  font-weight: 600;
}
.sync-date-val {
  font-size: 26rpx;
  color: var(--theme-text-main, #1e293b);
  font-weight: 600;
}
.sync-cat-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.sync-cat-selected {
  display: block;
  margin-top: 4rpx;
  font-size: 26rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
}
.sync-cat-toggle {
  font-size: 23rpx;
  color: var(--theme-accent-solid, #ff6b9d);
  font-weight: 600;
}
.sync-cat-picker {
  margin-top: 14rpx;
  padding-top: 14rpx;
  border-top: 1rpx dashed var(--theme-divider, #e2e8f0);
}
.sync-parent-chips,
.sync-sub-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.sync-sub-chips {
  margin-top: 12rpx;
  padding-top: 12rpx;
  border-top: 1rpx solid var(--theme-divider, #f1f5f9);
}
.sync-parent-chip,
.sync-sub-chip {
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  color: var(--theme-text-sub, #475569);
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-input-border, #e2e8f0);
}
.sync-parent-chip.active {
  background: var(--theme-badge-bg, #e0f2fe);
  color: var(--theme-badge-text, #0369a1);
  border-color: var(--theme-accent-solid, #7dd3fc);
  font-weight: 700;
}
.sync-sub-chip.active {
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #ffffff);
  border-color: transparent;
  font-weight: 700;
}
.sync-replace-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
  padding: 18rpx 20rpx;
  border-radius: 20rpx;
  background: rgba(245, 158, 11, 0.12);
  border: 1rpx solid rgba(245, 158, 11, 0.34);
  margin-bottom: 14rpx;
}
.sync-replace-card.save-bill-card {
  background: var(--theme-pill-bg, #f0f9ff);
  border-color: var(--theme-input-border, #bae6fd);
}
.sync-replace-copy {
  flex: 1;
}
.sync-replace-title {
  display: block;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #1e293b);
}
.sync-replace-desc {
  display: block;
  margin-top: 4rpx;
  font-size: 21rpx;
  color: var(--theme-text-muted, #64748b);
  line-height: 1.45;
}
.sync-sheet-footer {
  display: flex;
  gap: 16rpx;
  padding: 18rpx 30rpx 24rpx;
  border-top: 1rpx solid var(--theme-divider, #f1f5f9);
  background: var(--theme-card-solid, #ffffff);
}
.sync-btn {
  flex: 1;
  height: 82rpx;
  line-height: 82rpx;
  border-radius: 41rpx;
  font-size: 28rpx;
  font-weight: 700;
  margin: 0;
  &::after {
    border: none;
  }
}
.sync-btn.secondary {
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-sub, #475569);
  border: 1rpx solid var(--theme-divider, transparent);
  flex: 0 0 210rpx;
}
.sync-btn.primary {
  background: var(--theme-accent, linear-gradient(135deg, #ff6b9d 0%, #ff8fab 100%));
  color: var(--theme-accent-text, #ffffff);
}
.sync-btn.primary[disabled] {
  opacity: 0.5;
}
</style>
