<template>
  <page-meta :page-style="(wishModalVisible || depositVisible || fulfillVisible) ? 'overflow: hidden;' : ''" />
  <view class="container" :class="themeClass" :style="themeStyle">
    <CustomHeader title="心愿单" />

    <!-- 顶部心愿统计概览卡 -->
    <view class="summary-card">
      <view class="summary-main">
        <view class="summary-stat">
          <text class="summary-num gold">{{ data?.collectedCount || 0 }}</text>
          <text class="summary-label">已点亮收藏</text>
        </view>
        <view class="summary-divider"></view>
        <view class="summary-stat">
          <text class="summary-num">{{ data?.inProgressCount || 0 }}</text>
          <text class="summary-label">进行中</text>
        </view>
        <view class="summary-divider"></view>
        <view class="summary-stat wide">
          <text class="summary-num amt">{{ formatMaskedMoney(collectedTotalTarget, walletPrivacyHidden) }}</text>
          <text class="summary-label">累计圆梦目标</text>
        </view>
      </view>
      <view class="summary-foot">
        <text class="summary-tip">
          {{ activeWallets.length ? "每次存入荷包可选计入心愿，攒满 100% 即永久点亮收藏" : "心愿单需创建在攒钱荷包内，先新建一个荷包即可许愿攒钱" }}
        </text>
        <view v-if="activeWallets.length" class="create-btn" @tap="openCreateWish">
          <text>+ 许心愿</text>
        </view>
        <view v-else class="create-btn" @tap="goCreateWallet">
          <text>+ 新建荷包</text>
        </view>
      </view>
    </view>

    <!-- 荷包筛选条（多个荷包时显示，点击自动居中） -->
    <scroll-view
      v-if="wallets.length > 1"
      class="wish-wallet-scroll"
      scroll-x
      scroll-with-animation
      :scroll-left="walletScrollLeft"
      :show-scrollbar="false"
      @scroll="onWalletScroll"
    >
      <view class="wish-wallet-row">
        <view
          id="wish-wallet-all"
          class="ww-pill"
          :class="{ active: selectedWalletId == null }"
          @tap="selectWalletFilter(null)"
        >
          <text>全部荷包</text>
        </view>
        <view
          v-for="w in wallets"
          :key="w.id"
          :id="'wish-wallet-' + w.id"
          class="ww-pill"
          :class="{ active: String(selectedWalletId) === String(w.id) }"
          @tap="selectWalletFilter(w.id)"
        >
          <text>{{ w.name }}</text>
        </view>
      </view>
    </scroll-view>

    <!-- 双 Tab 切换：进行中 / 已点亮收藏 -->
    <view class="tab-seg">
      <view
        class="tab-item"
        :class="{ active: activeTab === 'progress' }"
        @tap="activeTab = 'progress'"
      >
        <text>进行中</text>
        <text class="tab-count">{{ inProgressList.length }}</text>
      </view>
      <view
        class="tab-item"
        :class="{ active: activeTab === 'collected' }"
        @tap="activeTab = 'collected'"
      >
        <text>已点亮收藏</text>
        <text class="tab-count gold">{{ collectedList.length }}</text>
      </view>
    </view>

    <!-- 加载态 -->
    <view v-if="loading && !data" class="empty-card">
      <text class="empty-sub">正在加载心愿单…</text>
    </view>

    <!-- ==================== Tab 1：进行中心愿（左清右雾） ==================== -->
    <template v-else-if="activeTab === 'progress'">
      <view v-if="!inProgressList.length" class="empty-card">
        <template v-if="!activeWallets.length">
          <view class="empty-icon-ring">
            <AppIcon name="wallet-purse" color="#d64580" :size="48" :stroke-width="1.8" />
          </view>
          <text class="empty-title">{{ wallets.length ? "当前没有启用中的攒钱荷包" : "先创建一个攒钱荷包吧" }}</text>
          <text class="empty-sub">
            心愿单需要创建在攒钱荷包内，往荷包存钱即可同步推进进度、从左到右点亮心愿封面
          </text>
          <view class="empty-guide-steps">
            <view class="guide-step">
              <text class="guide-step-num">1</text>
              <text class="guide-step-txt">创建攒钱荷包</text>
            </view>
            <text class="guide-step-arrow">→</text>
            <view class="guide-step">
              <text class="guide-step-num">2</text>
              <text class="guide-step-txt">在荷包内许下心愿</text>
            </view>
          </view>
          <view class="empty-cta" @tap="goCreateWallet">+ 去创建攒钱荷包</view>
          <text v-if="wallets.length" class="empty-sub-link" @tap="goFirstArchivedWallet">
            查看已归档荷包（可恢复启用）›
          </text>
        </template>
        <template v-else>
          <text class="empty-title">{{ collectedList.length ? "当前没有进行中的心愿" : "还没有许下心愿" }}</text>
          <text class="empty-sub">
            {{ collectedList.length ? "已有心愿都已点亮收藏，再许一个新目标开启下一段期待吧" : "把想去的旅行、想买的好物放进心愿单，每一笔存入都会让封面逐渐清晰" }}
          </text>
          <view class="empty-cta" @tap="openCreateWish">+ 许下一个心愿</view>
        </template>
      </view>

      <view v-else class="wish-list">
        <!-- 进度遮挡样式切换（半透明灰蒙层 / 磨砂去雾） -->
        <view class="wish-mask-bar">
          <text class="wish-mask-lbl">进度遮挡样式</text>
          <view class="wish-mask-seg">
            <view
              class="wish-mask-opt"
              :class="{ active: wishMaskStyle === 'gray' }"
              @tap="selectWishMaskStyle('gray')"
            >
              <text>半透明灰蒙层</text>
            </view>
            <view
              class="wish-mask-opt"
              :class="{ active: wishMaskStyle === 'frost' }"
              @tap="selectWishMaskStyle('frost')"
            >
              <text>磨砂去雾</text>
            </view>
          </view>
        </view>

        <view
          v-for="(w, idx) in inProgressList"
          :key="w.id"
          class="wish-stage"
          :class="['state-' + String(w.status || 'LOCKED').toLowerCase()]"
          @tap="openEditWish(w)"
        >
          <image
            v-if="wishBgUrl(w)"
            class="wish-bg-img"
            mode="aspectFill"
            lazy-load
            :src="wishBgUrl(w)"
          />
          <view v-else class="wish-bg-fallback" :class="'grad-' + (idx % 4)">
            <view class="wish-orb orb-a"></view>
            <view class="wish-orb orb-b"></view>
          </view>

          <!-- 进度遮挡层（左清右灰半透明 OR 左清右雾毛玻璃） -->
          <view
            v-if="wishProgressPct(w) < 100"
            class="wish-frost-veil"
            :class="{ 'is-gray': wishMaskStyle === 'gray' }"
            :style="{ left: wishProgressPct(w) + '%' }"
          ></view>
          <view class="wish-read-scrim" :class="{ 'is-gray': wishMaskStyle === 'gray' }"></view>
          <view
            v-if="wishProgressPct(w) > 0 && wishProgressPct(w) < 100"
            class="wish-light-seam"
            :class="{ 'is-gray': wishMaskStyle === 'gray' }"
            :style="{ left: wishProgressPct(w) + '%' }"
          ></view>

          <view class="wish-stage-content">
            <view class="wish-stage-top">
              <view class="wish-title-col">
                <view class="wish-title-row">
                  <text class="wish-stage-title">{{ w.title }}</text>
                  <text v-if="selectedWalletId == null && w.walletName" class="wish-wallet-tag">{{ w.walletName }}</text>
                </view>
                <text v-if="w.note" class="wish-stage-note">{{ w.note }}</text>
              </view>
              <view class="wish-pct-badge" :class="String(w.status || 'LOCKED').toLowerCase()">
                <text v-if="w.status === 'READY'">已攒满 · 待圆梦</text>
                <text v-else-if="w.status === 'IN_PROGRESS'">{{ w.progressPercent }}%</text>
                <text v-else>0% 待存入</text>
              </view>
            </view>

            <view class="wish-stage-bottom">
              <view class="wish-money-col">
                <view class="wish-money-row">
                  <text class="wish-stage-saved">{{ formatMaskedMoney(w.savedAmount, walletPrivacyHidden) }}</text>
                  <text class="wish-stage-target">/ {{ formatMaskedMoney(w.targetAmount, walletPrivacyHidden) }}</text>
                </view>
                <text v-if="Number(w.wishSpentAmount || 0) > 0" class="wish-meta-line">
                  圆梦中 · 已花 {{ formatMaskedMoney(w.wishSpentAmount, walletPrivacyHidden) }} · 专款剩 {{ formatMaskedMoney(w.wishBalance || 0, walletPrivacyHidden) }}
                </text>
                <text v-else-if="w.status === 'READY'" class="wish-meta-line">
                  专款 {{ formatMaskedMoney(w.wishBalance ?? w.savedAmount, walletPrivacyHidden) }} 已就位{{ w.depositCount > 0 ? ` · 共攒 ${w.depositCount} 笔` : "" }}
                </text>
                <text v-else class="wish-meta-line">
                  差 {{ formatMaskedMoney(w.remainingAmount, walletPrivacyHidden) }} 攒满{{ w.depositCount > 0 ? ` · 已攒 ${w.depositCount} 笔` : "" }}
                </text>
              </view>
              <view class="wish-card-actions">
                <text
                  v-if="w.status === 'READY'"
                  class="wish-save-pill fulfill"
                  @tap.stop="openFulfillWish(w)"
                >✨ 去圆梦</text>
                <text v-else class="wish-save-pill" @tap.stop="openQuickDeposit(w)">+ 攒一笔</text>
              </view>
            </view>
          </view>

          <view class="wish-hairline">
            <view class="wish-hairline-fill" :style="{ width: wishProgressPct(w) + '%' }"></view>
          </view>
        </view>
      </view>
    </template>

    <!-- ==================== Tab 2：已点亮收藏（全清晰高光收藏墙） ==================== -->
    <template v-else>
      <view v-if="!collectedList.length" class="empty-card">
        <text class="empty-title">还没有点亮的心愿收藏</text>
        <text class="empty-sub">
          {{ activeWallets.length ? "当你为心愿攒满 100% 目标金额，它就会永久清晰点亮并陈列在这里" : "心愿单需创建在攒钱荷包内，先创建一个荷包并许下心愿，攒满 100% 即可永久清晰收藏在这里" }}
        </text>
        <view v-if="!activeWallets.length" class="empty-cta" @tap="goCreateWallet">+ 去创建攒钱荷包</view>
        <view v-else-if="inProgressList.length" class="empty-cta" @tap="activeTab = 'progress'">去看进行中心愿</view>
        <view v-else class="empty-cta" @tap="openCreateWish">+ 许下一个心愿</view>
      </view>

      <view v-else class="wish-list">
        <view
          v-for="(w, idx) in collectedList"
          :key="w.id"
          class="wish-stage collected"
          @tap="openEditWish(w)"
        >
          <image
            v-if="wishBgUrl(w)"
            class="wish-bg-img"
            mode="aspectFill"
            lazy-load
            :src="wishBgUrl(w)"
          />
          <view v-else class="wish-bg-fallback" :class="'grad-' + (idx % 4)">
            <view class="wish-orb orb-a"></view>
            <view class="wish-orb orb-b"></view>
          </view>

          <!-- 100% 全清晰无模糊，仅保留底部柔和文字底衬 -->
          <view class="wish-read-scrim collected"></view>

          <view class="wish-stage-content">
            <view class="wish-stage-top">
              <view class="wish-title-col">
                <view class="wish-title-row">
                  <text class="wish-stage-title">{{ w.title }}</text>
                  <text v-if="selectedWalletId == null && w.walletName" class="wish-wallet-tag">{{ w.walletName }}</text>
                </view>
                <text v-if="w.note" class="wish-stage-note">{{ w.note }}</text>
              </view>
              <view class="wish-pct-badge achieved">
                <text>已点亮</text>
              </view>
            </view>

            <view class="wish-stage-bottom">
              <view class="wish-money-col">
                <view class="wish-money-row">
                  <text class="wish-stage-saved">{{ formatMaskedMoney(w.targetAmount, walletPrivacyHidden) }}</text>
                  <text class="wish-stage-target">已达成</text>
                </view>
                <text v-if="Number(w.wishSpentAmount || 0) > 0" class="wish-meta-line gold">
                  圆梦实际花费 {{ formatMaskedMoney(w.wishSpentAmount, walletPrivacyHidden) }}{{ w.categoryName ? ` · ${w.categoryName}` : "" }}
                </text>
                <text v-else-if="w.categoryName" class="wish-meta-line gold">
                  {{ w.categoryName }}实际花费 {{ formatMaskedMoney(w.categorySpent || 0, walletPrivacyHidden) }}
                </text>
                <text v-else-if="w.depositCount > 0" class="wish-meta-line gold">
                  历经 {{ w.depositCount }} 笔专属攒钱点亮
                </text>
              </view>
              <text class="wish-collected-date">
                {{ w.achievedDate ? `${w.achievedDate} 收藏` : "已永久收藏" }}
              </text>
            </view>
          </view>

          <view class="wish-hairline">
            <view class="wish-hairline-fill achieved" style="width: 100%"></view>
          </view>
        </view>
      </view>
    </template>

    <!-- ==================== 弹窗 1：快捷存入到此心愿（与首页心愿单共用组件） ==================== -->
    <WishDepositSheet
      :visible="depositVisible"
      :wish="depositTargetWish"
      :book-id="bookId"
      @close="depositVisible = false"
      @submitted="onQuickDepositSubmitted"
    />

    <!-- ==================== 弹窗 2：新建 / 编辑心愿 ==================== -->
    <view v-if="wishModalVisible" class="modal-mask">
      <view class="modal-backdrop" @tap="closeWishModal"></view>
      <view class="modal-sheet tall">
        <view class="sheet-header">
          <text class="sheet-title">{{ wishForm.id ? "管理心愿" : "许下一个心愿" }}</text>
          <text class="sheet-close" @tap="closeWishModal">✕</text>
        </view>
        <scroll-view class="sheet-scroll" scroll-y>
          <view class="sheet-body">
            <view v-if="!wishForm.id && activeWallets.length > 1" class="field-group">
              <text class="field-label">所属荷包</text>
              <view class="inline-chips">
                <view
                  v-for="w in activeWallets"
                  :key="w.id"
                  class="inline-chip"
                  :class="{ active: String(wishForm.walletId) === String(w.id) }"
                  @tap="wishForm.walletId = w.id"
                >{{ w.name }}</view>
              </view>
            </view>

            <view class="field-group">
              <text class="field-label">心愿名称</text>
              <input
                v-model="wishForm.title"
                class="field-input"
                maxlength="60"
                placeholder="例如：云南旅行、换一台新相机"
              />
            </view>

            <view class="field-group">
              <text class="field-label">心愿目标金额（元）</text>
              <view class="amt-input-box">
                <text class="amt-prefix">¥</text>
                <input v-model="wishForm.targetAmount" type="digit" class="amt-input" placeholder="如 5000" />
              </view>
            </view>

            <view class="field-group">
              <text class="field-label">心愿背景图（可选，随进度从左到右逐渐清晰）</text>
              <view v-if="wishFormBgPreview" class="wish-cover-preview">
                <image class="cover-preview-img" mode="aspectFill" lazy-load :src="wishFormBgPreview" />
                <view
                  v-if="!wishForm.achieved"
                  class="wish-cover-demo-frost"
                  :class="{ 'is-gray': wishMaskStyle === 'gray' }"
                ></view>
                <view
                  v-if="!wishForm.achieved"
                  class="wish-cover-demo-seam"
                  :class="{ 'is-gray': wishMaskStyle === 'gray' }"
                ></view>
                <view class="cover-preview-mask" :class="{ 'is-gray': wishMaskStyle === 'gray' }"></view>
                <view class="cover-preview-bar">
                  <text class="cover-preview-status">
                    {{ wishForm.achieved ? "已点亮全清晰效果" : (wishMaskStyle === 'gray' ? "左清右灰半透明预览" : "左清右雾点亮预览") }}
                  </text>
                  <view class="cover-preview-btns">
                    <text class="cover-mini-btn" @tap="pickWishCover">更换</text>
                    <text class="cover-mini-btn danger" @tap="removeWishCover">移除</text>
                  </view>
                </view>
              </view>
              <view v-else class="cover-upload-box" @tap="pickWishCover">
                <AppIcon name="image" color="#5a7c9a" :size="30" />
                <text class="cover-upload-title">上传心愿封面图（支持裁剪）</text>
              </view>
            </view>

            <view v-if="editingWalletCategories.length" class="field-group">
              <text class="field-label">关联荷包分类（可选，收藏后自动记录实际花费）</text>
              <view class="inline-chips">
                <view
                  class="inline-chip"
                  :class="{ active: wishForm.categoryId == null }"
                  @tap="wishForm.categoryId = null"
                >暂不关联</view>
                <view
                  v-for="c in editingWalletCategories"
                  :key="c.id"
                  class="inline-chip"
                  :class="{ active: String(wishForm.categoryId) === String(c.id) }"
                  @tap="wishForm.categoryId = c.id"
                >{{ c.name }}</view>
              </view>
            </view>

            <view class="field-group">
              <text class="field-label">心愿寄语（可选）</text>
              <input v-model="wishForm.note" class="field-input" maxlength="200" placeholder="写一句给自己的期待" />
            </view>

            <!-- 从所属荷包已有自由余额划拨 -->
            <view
              v-if="wishForm.id && !wishForm.achieved && editingWishRemaining > 0 && editingWalletUnallocated > 0"
              class="alloc-box"
            >
              <view class="alloc-head">
                <text class="alloc-title">从荷包自由余额划入</text>
                <text class="alloc-avail">可用 ¥{{ formatMoney(editingWalletUnallocated) }}</text>
              </view>
              <text class="alloc-sub">不改变荷包总余额，将自由余额转入此心愿专款</text>
              <view class="alloc-row">
                <input v-model="allocateAmount" type="digit" class="alloc-input" placeholder="输入划入金额" />
                <text class="alloc-quick-btn" @tap="fillAllocateSuggested">补满差额</text>
                <view class="alloc-submit-btn" :class="{ disabled: allocating }" @tap="submitAllocate">
                  {{ allocating ? "划入中" : "划入" }}
                </view>
              </view>
            </view>

            <!-- 退回荷包自由余额 -->
            <view
              v-if="wishForm.id && !wishForm.achieved && editingWishBalance > 0"
              class="alloc-box dealloc"
            >
              <view class="alloc-head">
                <text class="alloc-title">退回荷包自由余额</text>
                <text class="alloc-avail">可退回 ¥{{ formatMoney(editingWishBalance) }}</text>
              </view>
              <text class="alloc-sub">将心愿专款退回自由余额，心愿攒钱进度会相应回退</text>
              <view class="alloc-row">
                <input v-model="deallocateAmount" type="digit" class="alloc-input" placeholder="输入退回金额" />
                <text class="alloc-quick-btn" @tap="deallocateAmount = editingWishBalance.toFixed(2)">全部退回</text>
                <view class="alloc-submit-btn neutral" :class="{ disabled: deallocating }" @tap="submitDeallocate">
                  {{ deallocating ? "退回中" : "退回" }}
                </view>
              </view>
            </view>

            <view v-if="wishForm.id" class="wish-edit-actions">
              <view v-if="!wishForm.achieved" class="wish-act-btn gold" @tap="fulfillFromModal">
                <text>✨ 去圆梦</text>
              </view>
              <view v-else class="wish-act-btn gold" @tap="toggleAchievedFromModal">
                <text>移回进行中</text>
              </view>
            </view>

            <view v-if="wishForm.id" class="danger-zone">
              <view class="danger-btn red" @tap="confirmDeleteWish">删除心愿</view>
            </view>
          </view>
        </scroll-view>
        <view class="sheet-footer">
          <view class="btn-cancel" @tap="closeWishModal">取消</view>
          <view class="btn-confirm" :class="{ disabled: savingWish }" @tap="submitWishForm">
            {{ savingWish ? "保存中…" : (wishForm.id ? "保存修改" : "放进心愿单") }}
          </view>
        </view>
      </view>
    </view>

    <!-- ==================== 弹窗 2.5：心愿圆梦消费弹层 ==================== -->
    <WishFulfillSheet
      :visible="fulfillVisible"
      :wish="fulfillTargetWish"
      :wallet-categories="fulfillWalletCategories"
      :free-balance="fulfillWalletFreeBalance"
      :book-id="bookId"
      @close="fulfillVisible = false"
      @fulfilled="onWishFulfilled"
    />

    <!-- ==================== 弹窗 3：点亮收藏庆祝弹层 ==================== -->
    <view v-if="celebrationWish" class="celebrate-mask" @tap="celebrationWish = null">
      <view class="celebrate-card" @tap.stop>
        <view v-if="wishBgUrl(celebrationWish)" class="celebrate-photo-wrap">
          <image class="celebrate-photo" mode="aspectFill" lazy-load :src="wishBgUrl(celebrationWish)" />
        </view>
        <view v-else class="celebrate-halo">
          <AppIcon name="sparkles" color="#ffffff" :size="48" />
        </view>
        <text class="celebrate-badge">心愿已 100% 点亮并收入收藏</text>
        <text class="celebrate-title">「{{ celebrationWish.title }}」达成啦</text>
        <text class="celebrate-sub">
          目标 {{ formatMaskedMoney(celebrationWish.targetAmount, walletPrivacyHidden) }} 已永久收藏进心愿墙，随时回来重温这份成就感～
        </text>
        <view class="celebrate-btn" @tap="viewCollectedAfterCelebrate">查看已点亮收藏</view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import api from "@/api/costSharingApi.js";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import WishDepositSheet from "@/components/WishDepositSheet/WishDepositSheet.vue";
import WishFulfillSheet from "@/components/WishFulfillSheet/WishFulfillSheet.vue";
import { useAppTheme } from "@/utils/theme.js";
import { useScrollCenter } from "@/utils/scrollCenter.js";
import {
  formatMaskedMoney,
  formatMoney,
  getWishMaskStyle,
  isWalletPrivacyHidden,
  setWishMaskStyle,
} from "@/utils/ledger.js";
import {
  chooseCardBackground,
  deleteFromCloud,
  resolveCloudImageUrl,
  uploadImageWithCompress,
} from "@/utils/uploadImage.js";

const { themeClass, themeStyle, syncChrome } = useAppTheme();
const {
  scrollLeft: walletScrollLeft,
  onScroll: onWalletScroll,
  centerById: centerWalletChip,
} = useScrollCenter(".wish-wallet-scroll");

const bookId = ref(null);
const selectedWalletId = ref(null);
const activeTab = ref("progress");
const loading = ref(false);
const data = ref(null);
const wishBgUrls = ref({});
const walletPrivacyHidden = ref(isWalletPrivacyHidden());
const wishMaskStyle = ref(getWishMaskStyle("frost"));
let hasLoadedOnce = false;

const selectWishMaskStyle = (style) => {
  wishMaskStyle.value = setWishMaskStyle(style);
};

// 快捷存入弹窗
const depositVisible = ref(false);
const depositTargetWish = ref(null);

// 新建/编辑心愿弹窗
const wishModalVisible = ref(false);
const savingWish = ref(false);
const wishForm = ref({
  id: null,
  walletId: null,
  title: "",
  icon: "sparkles",
  background: "",
  targetAmount: "",
  note: "",
  categoryId: null,
  achieved: false,
});
const wishFormBgPreview = ref("");
const wishFormOriginalBg = ref("");
const editingWalletUnallocated = ref(0);
const editingWishRemaining = ref(0);
const editingWishBalance = ref(0);
const editingWishObj = ref(null);
const allocateAmount = ref("");
const allocating = ref(false);
const deallocateAmount = ref("");
const deallocating = ref(false);
const fulfillVisible = ref(false);
const fulfillTargetWish = ref(null);
const celebrationWish = ref(null);

const wallets = computed(() => data.value?.wallets || []);
const activeWallets = computed(() => wallets.value.filter((w) => !w.archived));
const inProgressList = computed(() => data.value?.inProgressWishes || []);
const collectedList = computed(() => data.value?.collectedWishes || []);

const collectedTotalTarget = computed(() =>
  collectedList.value.reduce((acc, w) => acc + Number(w.targetAmount || 0), 0)
);

const editingWalletCategories = computed(() => {
  const w = wallets.value.find((item) => String(item.id) === String(wishForm.value.walletId));
  return w?.categories || [];
});

const fulfillWalletObj = computed(() =>
  wallets.value.find((item) => String(item.id) === String(fulfillTargetWish.value?.walletId)) || null
);
const fulfillWalletCategories = computed(() => fulfillWalletObj.value?.categories || []);
const fulfillWalletFreeBalance = computed(() =>
  Number(fulfillWalletObj.value?.freeBalance ?? fulfillWalletObj.value?.balance ?? 0)
);

const wishBgUrl = (w) => {
  if (!w?.background) return "";
  return wishBgUrls.value[String(w.background)] || (String(w.background).startsWith("http") ? w.background : "");
};

const wishProgressPct = (w) => {
  if (!w) return 0;
  if (w.achieved || w.lit) return 100;
  const raw = Number(w.progressPercent || 0);
  if (!Number.isFinite(raw)) return 0;
  return Math.max(0, Math.min(100, raw));
};

const resolveAllWishBgs = async (res) => {
  const all = [...(res?.inProgressWishes || []), ...(res?.collectedWishes || [])];
  const rawList = Array.from(new Set(all.map((w) => String(w?.background || "").trim()).filter(Boolean)));
  if (!rawList.length) {
    wishBgUrls.value = {};
    return;
  }
  const entries = await Promise.all(
    rawList.map(async (raw) => {
      try {
        const resolved = await resolveCloudImageUrl(raw, { slot: "wallet-cover" });
        return [raw, resolved || raw];
      } catch (_) {
        return [raw, raw];
      }
    })
  );
  wishBgUrls.value = Object.fromEntries(entries);
};

const loadWishes = async () => {
  loading.value = true;
  try {
    const params = {};
    if (bookId.value != null) params.bookId = bookId.value;
    if (selectedWalletId.value != null) params.walletId = selectedWalletId.value;
    const res = await api.ledger.walletWishes(params);
    data.value = res;
    if (res?.bookId != null) bookId.value = res.bookId;
    await resolveAllWishBgs(res);
  } catch (_) {
  } finally {
    loading.value = false;
  }
};

const selectWalletFilter = (wId) => {
  selectedWalletId.value = wId;
  centerWalletChip(wId == null ? "wish-wallet-all" : `wish-wallet-${wId}`);
  loadWishes();
};

// ==================== 快捷存入 ====================
const openQuickDeposit = (w) => {
  if (!w?.id || !w?.walletId) return;
  depositTargetWish.value = w;
  depositVisible.value = true;
};

const onQuickDepositSubmitted = async ({ wish }) => {
  await loadWishes();
  const hitReady = inProgressList.value.find(
    (w) => String(w.id) === String(wish?.id) && w.status === "READY"
  );
  if (hitReady) {
    try { uni.vibrateShort({ type: "medium" }); } catch (_) {}
    uni.showToast({ title: `「${hitReady.title}」已攒满 100%，可点击去圆梦`, icon: "none", duration: 2600 });
  } else {
    uni.showToast({ title: "已存入并推进心愿进度", icon: "success" });
  }
};

const openFulfillWish = (w) => {
  if (!w?.id || w.achieved) return;
  fulfillTargetWish.value = w;
  fulfillVisible.value = true;
};

const fulfillFromModal = () => {
  const target = editingWishObj.value;
  closeWishModal();
  if (target) openFulfillWish(target);
};

const onWishFulfilled = async (updatedWish) => {
  await loadWishes();
  if (updatedWish?.achieved) {
    try { uni.vibrateShort({ type: "medium" }); } catch (_) {}
    celebrationWish.value = updatedWish;
  } else {
    uni.showToast({ title: "已圆梦收藏", icon: "success" });
  }
};

const viewCollectedAfterCelebrate = () => {
  celebrationWish.value = null;
  activeTab.value = "collected";
};

const goCreateWallet = () => {
  const bId = bookId.value != null ? `&bookId=${bookId.value}` : "";
  uni.navigateTo({ url: `/subpackages/manage/wallet/detail?mode=create${bId}` });
};

const goFirstArchivedWallet = () => {
  const first = wallets.value[0];
  if (!first?.id) {
    goCreateWallet();
    return;
  }
  const bId = bookId.value != null ? `&bookId=${bookId.value}` : "";
  uni.navigateTo({ url: `/subpackages/manage/wallet/detail?id=${first.id}&walletId=${first.id}${bId}` });
};

// ==================== 新建 / 编辑 / 划拨 / 删除心愿 ====================
const openCreateWish = () => {
  const defaultWalletId =
    selectedWalletId.value != null && activeWallets.value.some((w) => String(w.id) === String(selectedWalletId.value))
      ? selectedWalletId.value
      : activeWallets.value[0]?.id ?? null;
  if (!defaultWalletId) {
    uni.showToast({ title: "请先创建一个启用中的荷包", icon: "none" });
    return;
  }
  wishFormOriginalBg.value = "";
  wishFormBgPreview.value = "";
  editingWalletUnallocated.value = 0;
  editingWishRemaining.value = 0;
  allocateAmount.value = "";
  wishForm.value = {
    id: null,
    walletId: defaultWalletId,
    title: "",
    icon: "sparkles",
    background: "",
    targetAmount: "",
    note: "",
    categoryId: null,
    achieved: false,
  };
  wishModalVisible.value = true;
};

const openEditWish = async (w) => {
  if (!w?.id) return;
  wishFormOriginalBg.value = w.background || "";
  wishFormBgPreview.value = w.background
    ? (wishBgUrl(w) || (await resolveCloudImageUrl(w.background, { slot: "wallet-cover" })))
    : "";
  allocateAmount.value = "";
  deallocateAmount.value = "";
  editingWishRemaining.value = Number(w.remainingAmount || 0);
  editingWishBalance.value = Number(w.wishBalance ?? (w.achieved ? 0 : w.savedAmount) ?? 0);
  editingWishObj.value = w;
  editingWalletUnallocated.value = 0;
  wishForm.value = {
    id: w.id,
    walletId: w.walletId,
    title: w.title || "",
    icon: w.icon || "sparkles",
    background: w.background || "",
    targetAmount: w.targetAmount != null ? String(w.targetAmount) : "",
    note: w.note || "",
    categoryId: w.categoryId ?? null,
    achieved: Boolean(w.achieved),
  };
  wishModalVisible.value = true;
  if (!w.achieved && w.walletId) {
    try {
      const wd = await api.ledger.walletDetail(w.walletId, { scope: "MONTH" });
      editingWalletUnallocated.value = Number(wd?.unallocatedBalance || 0);
    } catch (_) {}
  }
};

const closeWishModal = () => {
  const unsavedBg = wishForm.value.background;
  if (unsavedBg && unsavedBg !== wishFormOriginalBg.value) {
    deleteFromCloud(unsavedBg).catch(() => {});
  }
  wishModalVisible.value = false;
};

const pickWishCover = () => {
  chooseCardBackground({
    cardType: "wallet-wish-wall",
    cropWidth: 680,
    cropHeight: 340,
    onDirectSelected: setCardBackground,
  });
};

const removeWishCover = () => {
  const cur = wishForm.value.background;
  if (cur && cur !== wishFormOriginalBg.value) {
    deleteFromCloud(cur).catch(() => {});
  }
  wishForm.value.background = "";
  wishFormBgPreview.value = "";
};

const setCardBackground = async (tempFilePath) => {
  if (!tempFilePath) return;
  let loadingClosed = false;
  try {
    uni.showLoading({ title: "上传中..." });
    const { fileID } = await uploadImageWithCompress(tempFilePath, {
      folder: "wallet-backgrounds",
      slot: "wallet-cover",
      quality: 80,
      needCompress: true,
    });
    const previewUrl = await resolveCloudImageUrl(fileID, { slot: "wallet-cover" });
    const prevTemp = wishForm.value.background;
    if (prevTemp && prevTemp !== wishFormOriginalBg.value && prevTemp !== fileID) {
      deleteFromCloud(prevTemp).catch(() => {});
    }
    wishForm.value.background = fileID;
    wishFormBgPreview.value = previewUrl || tempFilePath;
    uni.hideLoading();
    loadingClosed = true;
    uni.showToast({ title: "封面已上传，保存后生效", icon: "none" });
  } catch (_) {
    uni.hideLoading();
    loadingClosed = true;
    uni.showToast({ title: "上传失败，请重试", icon: "none" });
  } finally {
    if (!loadingClosed) uni.hideLoading();
  }
};

const fillAllocateSuggested = () => {
  const avail = Number(editingWalletUnallocated.value || 0);
  const rem = Number(editingWishRemaining.value || 0);
  const val = rem > 0 ? Math.min(avail, rem) : avail;
  if (val > 0) allocateAmount.value = val.toFixed(2);
};

const submitAllocate = async () => {
  if (allocating.value || !wishForm.value.id || !wishForm.value.walletId) return;
  const amt = Number(allocateAmount.value);
  if (!Number.isFinite(amt) || amt <= 0) {
    uni.showToast({ title: "请输入大于 0 的划入金额", icon: "none" });
    return;
  }
  allocating.value = true;
  try {
    const updated = await api.ledger.allocateWalletWish(wishForm.value.walletId, wishForm.value.id, {
      amount: Number(amt.toFixed(2)),
    });
    allocateAmount.value = "";
    wishModalVisible.value = false;
    await loadWishes();
    if (updated?.status === "READY") {
      try { uni.vibrateShort({ type: "medium" }); } catch (_) {}
      uni.showToast({ title: "已攒满 100%，可随时点击去圆梦", icon: "none", duration: 2400 });
    } else {
      uni.showToast({ title: "已划入心愿专款", icon: "success" });
    }
  } catch (_) {
  } finally {
    allocating.value = false;
  }
};

const submitDeallocate = async () => {
  if (deallocating.value || !wishForm.value.id || !wishForm.value.walletId) return;
  const amt = Number(deallocateAmount.value);
  if (!Number.isFinite(amt) || amt <= 0) {
    uni.showToast({ title: "请输入大于 0 的退回金额", icon: "none" });
    return;
  }
  deallocating.value = true;
  try {
    await api.ledger.deallocateWalletWish(wishForm.value.walletId, wishForm.value.id, {
      amount: Number(amt.toFixed(2)),
    });
    deallocateAmount.value = "";
    wishModalVisible.value = false;
    uni.showToast({ title: "已退回荷包自由余额", icon: "success" });
    await loadWishes();
  } catch (_) {
  } finally {
    deallocating.value = false;
  }
};

const submitWishForm = async () => {
  if (savingWish.value) return;
  const title = (wishForm.value.title || "").trim();
  if (!title) {
    uni.showToast({ title: "请填写心愿名称", icon: "none" });
    return;
  }
  const targetNum = Number(wishForm.value.targetAmount);
  if (!Number.isFinite(targetNum) || targetNum <= 0) {
    uni.showToast({ title: "请输入大于 0 的目标金额", icon: "none" });
    return;
  }
  if (!wishForm.value.walletId) {
    uni.showToast({ title: "请选择所属荷包", icon: "none" });
    return;
  }
  savingWish.value = true;
  try {
    const oldBg = wishFormOriginalBg.value;
    const nextBg = (wishForm.value.background || "").trim();
    if (wishForm.value.id) {
      await api.ledger.updateWalletWish(wishForm.value.walletId, wishForm.value.id, {
        title,
        icon: wishForm.value.icon || "sparkles",
        background: nextBg || null,
        clearBackground: !nextBg,
        targetAmount: Number(targetNum.toFixed(2)),
        note: (wishForm.value.note || "").trim(),
        categoryId: wishForm.value.categoryId ?? null,
        clearCategory: wishForm.value.categoryId == null,
      });
      if (oldBg && oldBg !== nextBg) {
        deleteFromCloud(oldBg).catch(() => {});
      }
      wishFormOriginalBg.value = nextBg;
      uni.showToast({ title: "心愿已更新", icon: "success" });
    } else {
      await api.ledger.createWalletWish(wishForm.value.walletId, {
        title,
        icon: wishForm.value.icon || "sparkles",
        background: nextBg || null,
        targetAmount: Number(targetNum.toFixed(2)),
        note: (wishForm.value.note || "").trim(),
        categoryId: wishForm.value.categoryId ?? null,
      });
      wishFormOriginalBg.value = nextBg;
      activeTab.value = "progress";
      uni.showToast({ title: "已放进心愿单", icon: "success" });
    }
    wishModalVisible.value = false;
    await loadWishes();
  } catch (_) {
  } finally {
    savingWish.value = false;
  }
};

const toggleAchievedFromModal = async () => {
  if (!wishForm.value.id || !wishForm.value.walletId) return;
  const nextVal = !wishForm.value.achieved;
  try {
    await api.ledger.updateWalletWish(wishForm.value.walletId, wishForm.value.id, { achieved: nextVal });
    wishModalVisible.value = false;
    activeTab.value = nextVal ? "collected" : "progress";
    uni.showToast({ title: nextVal ? "已点亮并收入收藏" : "已移回进行中", icon: "none" });
    await loadWishes();
  } catch (_) {}
};

const confirmDeleteWish = () => {
  if (!wishForm.value.id || !wishForm.value.walletId) return;
  const bgToDelete = wishFormOriginalBg.value || wishForm.value.background;
  uni.showModal({
    title: "删除心愿",
    content: `确定删除心愿「${wishForm.value.title}」吗？历史存入资金和荷包余额会完整保留。`,
    confirmColor: "#e11d48",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.deleteWalletWish(wishForm.value.walletId, wishForm.value.id);
        if (bgToDelete) {
          deleteFromCloud(bgToDelete).catch(() => {});
        }
        wishFormOriginalBg.value = "";
        wishForm.value.background = "";
        wishModalVisible.value = false;
        uni.showToast({ title: "已删除心愿", icon: "success" });
        await loadWishes();
      } catch (_) {}
    },
  });
};

onLoad(async (options) => {
  walletPrivacyHidden.value = isWalletPrivacyHidden();
  if (options?.bookId && Number(options.bookId)) bookId.value = Number(options.bookId);
  if (options?.walletId && Number(options.walletId)) selectedWalletId.value = Number(options.walletId);
  if (options?.tab === "collected" || options?.tab === "progress") {
    activeTab.value = options.tab;
  }
  await loadWishes();
  hasLoadedOnce = true;
  if (selectedWalletId.value != null) {
    setTimeout(() => centerWalletChip(`wish-wallet-${selectedWalletId.value}`), 80);
  }
});

onShow(() => {
  syncChrome(false);
  walletPrivacyHidden.value = isWalletPrivacyHidden();
  wishMaskStyle.value = getWishMaskStyle("frost");
  if (hasLoadedOnce) {
    loadWishes();
  }
});

defineExpose({
  setCardBackground,
});
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  padding: 0 24rpx calc(60rpx + env(safe-area-inset-bottom));
  box-sizing: border-box;
  background: var(--theme-bg);
}

/* 顶部概览卡 */
.summary-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.92));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 26rpx;
  padding: 24rpx 26rpx 20rpx;
  box-shadow: var(--theme-card-shadow, 0 8rpx 24rpx rgba(90, 124, 154, 0.08));
  margin-bottom: 18rpx;
}
.summary-main {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
}
.summary-stat {
  flex: 0.9;
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}
.summary-stat.wide {
  flex: 1.4;
  align-items: flex-end;
}
.summary-num {
  font-size: 38rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  font-variant-numeric: tabular-nums;
  line-height: 1.15;
}
.summary-num.gold {
  color: #d97706;
}
.summary-num.amt {
  font-size: 32rpx;
}
.summary-label {
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
}
.summary-divider {
  width: 1rpx;
  height: 46rpx;
  background: var(--theme-divider, rgba(90, 124, 154, 0.14));
}
.summary-foot {
  margin-top: 18rpx;
  padding-top: 16rpx;
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.1));
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
}
.summary-tip {
  flex: 1;
  font-size: 21rpx;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.45;
}
.wish-pct-badge.ready {
  background: linear-gradient(135deg, #f59e0b 0%, #d97706 100%);
  color: #ffffff;
}
.wish-save-pill.fulfill {
  background: linear-gradient(135deg, #f59e0b 0%, #d97706 100%);
  color: #ffffff;
}
.alloc-box.dealloc {
  background: rgba(245, 158, 11, 0.08);
  border-color: rgba(245, 158, 11, 0.26);
}
.alloc-submit-btn.neutral {
  background: #475569;
  color: #ffffff;
}
.create-btn {
  padding: 10rpx 22rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 22rpx;
  font-weight: 700;
  flex-shrink: 0;
}

/* 荷包自动居中筛选条 */
.wish-wallet-scroll {
  width: 100%;
  white-space: nowrap;
  margin-bottom: 16rpx;
}
.wish-wallet-row {
  display: inline-flex;
  align-items: center;
  gap: 12rpx;
  padding: 2rpx 4rpx;
}
.ww-pill {
  padding: 10rpx 22rpx;
  border-radius: 999rpx;
  background: var(--theme-pill-bg, rgba(255, 255, 255, 0.84));
  border: 1rpx solid var(--theme-card-border, rgba(90, 124, 154, 0.12));
  color: var(--theme-text-sub, #4b6884);
  font-size: 23rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.ww-pill.active {
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
  box-shadow: var(--theme-card-shadow, 0 6rpx 16rpx rgba(214, 90, 98, 0.24));
}

/* 双 Tab 分段切换 */
.tab-seg {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8rpx;
  padding: 6rpx;
  border-radius: 999rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.78));
  border: 1rpx solid var(--theme-card-border, rgba(90, 124, 154, 0.12));
  margin-bottom: 20rpx;
}
.tab-item {
  height: 70rpx;
  border-radius: 999rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.tab-item.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-text-main, #2f4860);
  box-shadow: var(--theme-card-shadow, 0 4rpx 12rpx rgba(15, 23, 42, 0.08));
}
.tab-count {
  font-size: 21rpx;
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, rgba(148, 163, 184, 0.16));
  color: var(--theme-text-sub, #5a7c9a);
}
.tab-count.gold {
  background: rgba(245, 158, 11, 0.18);
  color: #b45309;
}

/* 空态卡片 */
.empty-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.88));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 26rpx;
  padding: 56rpx 36rpx;
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14rpx;
}
.empty-title {
  font-size: 29rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.empty-sub {
  font-size: 23rpx;
  color: var(--theme-text-muted, #7a93aa);
  line-height: 1.55;
}
.empty-cta {
  margin-top: 8rpx;
  padding: 16rpx 38rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 25rpx;
  font-weight: 700;
}
.empty-icon-ring {
  width: 96rpx;
  height: 96rpx;
  border-radius: 28rpx;
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.12));
  border: 1rpx solid var(--theme-card-border, rgba(255, 107, 157, 0.2));
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 4rpx;
}
.empty-guide-steps {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 10rpx;
  margin: 6rpx 0 4rpx;
  padding: 12rpx 18rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, rgba(90, 124, 154, 0.08));
}
.guide-step {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
}
.guide-step-num {
  width: 34rpx;
  height: 34rpx;
  border-radius: 50%;
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 20rpx;
  font-weight: 800;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
.guide-step-txt {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.guide-step-arrow {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
}
.empty-sub-link {
  margin-top: 6rpx;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-accent-solid, #ff6b9d);
}

/* 心愿列表 */
.wish-mask-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  padding: 2rpx 4rpx 0;
}
.wish-mask-lbl {
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-muted, #7a93aa);
}
.wish-mask-seg {
  display: inline-flex;
  align-items: center;
  gap: 4rpx;
  padding: 4rpx;
  border-radius: 999rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.84));
  border: 1rpx solid var(--theme-card-border, rgba(90, 124, 154, 0.14));
}
.wish-mask-opt {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  font-size: 21rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.wish-mask-opt.active {
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  color: var(--theme-accent-text, #ffffff);
}
.wish-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}
.wish-stage {
  position: relative;
  overflow: hidden;
  border-radius: 26rpx;
  height: 244rpx;
  background: #1e293b;
  box-shadow: 0 12rpx 28rpx rgba(15, 23, 42, 0.14);
  isolation: isolate;
}
.wish-stage.collected {
  height: 256rpx;
  box-shadow: 0 0 0 2.5rpx rgba(251, 191, 36, 0.9), 0 14rpx 34rpx rgba(245, 158, 11, 0.24);
}
.wish-bg-img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  z-index: 0;
}
.wish-bg-fallback {
  position: absolute;
  inset: 0;
  z-index: 0;
  overflow: hidden;
}
.wish-bg-fallback.grad-0 { background: linear-gradient(125deg, #2b264d 0%, #6d3d64 52%, #d87a68 100%); }
.wish-bg-fallback.grad-1 { background: linear-gradient(125deg, #16324f 0%, #2a6277 54%, #6db3a8 100%); }
.wish-bg-fallback.grad-2 { background: linear-gradient(125deg, #4b252c 0%, #9b4b4c 52%, #e6a16c 100%); }
.wish-bg-fallback.grad-3 { background: linear-gradient(125deg, #242947 0%, #4a4e7d 50%, #b57ba6 100%); }
.wish-orb {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}
.wish-orb.orb-a {
  width: 260rpx;
  height: 260rpx;
  left: -40rpx;
  top: -80rpx;
  background: radial-gradient(circle, rgba(254, 240, 199, 0.56) 0%, rgba(254, 240, 199, 0) 70%);
}
.wish-orb.orb-b {
  width: 300rpx;
  height: 300rpx;
  right: -30rpx;
  bottom: -90rpx;
  background: radial-gradient(circle, rgba(251, 146, 168, 0.42) 0%, rgba(251, 146, 168, 0) 72%);
}
.wish-frost-veil {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  z-index: 1;
  pointer-events: none;
  backdrop-filter: blur(12px) saturate(0.68) brightness(0.86);
  -webkit-backdrop-filter: blur(12px) saturate(0.68) brightness(0.86);
  background: linear-gradient(90deg, rgba(255, 255, 255, 0.24) 0%, rgba(255, 255, 255, 0.14) 100%);
  transition: left 0.36s cubic-bezier(0.22, 1, 0.36, 1);
}
.wish-frost-veil.is-gray {
  backdrop-filter: none;
  -webkit-backdrop-filter: none;
  background: rgba(24, 28, 36, 0.48);
}
.wish-read-scrim {
  position: absolute;
  inset: 0;
  z-index: 2;
  pointer-events: none;
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.18) 0%, rgba(15, 23, 42, 0.08) 42%, rgba(15, 23, 42, 0.68) 100%);
}
.wish-read-scrim.is-gray {
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.08) 0%, rgba(15, 23, 42, 0) 30%, rgba(15, 23, 42, 0) 64%, rgba(15, 23, 42, 0.46) 100%);
}
.wish-read-scrim.collected {
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.12) 0%, rgba(15, 23, 42, 0.06) 45%, rgba(15, 23, 42, 0.64) 100%);
}
.wish-light-seam {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 3rpx;
  z-index: 3;
  pointer-events: none;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.14) 0%, rgba(255, 255, 255, 0.94) 48%, rgba(254, 243, 199, 0.96) 56%, rgba(255, 255, 255, 0.14) 100%);
  box-shadow: 0 0 18rpx 4rpx rgba(255, 245, 220, 0.52), -10rpx 0 22rpx rgba(255, 255, 255, 0.22);
}
.wish-light-seam.is-gray {
  width: 2rpx;
  background: rgba(255, 255, 255, 0.86);
  box-shadow: 0 0 10rpx rgba(255, 255, 255, 0.42);
}
.wish-stage-content {
  position: relative;
  z-index: 4;
  height: 100%;
  padding: 24rpx 28rpx 24rpx;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}
.wish-stage-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16rpx;
}
.wish-title-col {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}
.wish-title-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
  min-width: 0;
}
.wish-stage-title {
  font-size: 33rpx;
  font-weight: 800;
  color: #ffffff;
  text-shadow: 0 2rpx 10rpx rgba(15, 23, 42, 0.42);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.wish-wallet-tag {
  font-size: 19rpx;
  font-weight: 700;
  padding: 3rpx 12rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.22);
  color: #ffffff;
  flex-shrink: 0;
}
.wish-stage-note {
  font-size: 22rpx;
  color: rgba(255, 255, 255, 0.86);
  text-shadow: 0 2rpx 6rpx rgba(15, 23, 42, 0.36);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.wish-pct-badge {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.42);
  border: 1rpx solid rgba(255, 255, 255, 0.26);
  backdrop-filter: blur(8px);
  -webkit-backdrop-filter: blur(8px);
  font-size: 21rpx;
  font-weight: 800;
  color: #ffffff;
  flex-shrink: 0;
}
.wish-pct-badge.achieved {
  background: linear-gradient(135deg, rgba(251, 191, 36, 0.94), rgba(245, 158, 11, 0.94));
  border-color: rgba(254, 243, 199, 0.82);
  color: #451a03;
  box-shadow: 0 4rpx 14rpx rgba(245, 158, 11, 0.42);
}
.wish-stage-bottom {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 14rpx;
}
.wish-money-col {
  display: flex;
  flex-direction: column;
  gap: 4rpx;
  min-width: 0;
}
.wish-money-row {
  display: flex;
  align-items: baseline;
  gap: 8rpx;
}
.wish-stage-saved {
  font-size: 32rpx;
  font-weight: 800;
  color: #ffffff;
  font-variant-numeric: tabular-nums;
  text-shadow: 0 2rpx 8rpx rgba(15, 23, 42, 0.42);
}
.wish-stage-target {
  font-size: 21rpx;
  font-weight: 600;
  color: rgba(255, 255, 255, 0.82);
  font-variant-numeric: tabular-nums;
}
.wish-meta-line {
  font-size: 20rpx;
  color: rgba(255, 255, 255, 0.86);
}
.wish-meta-line.gold {
  color: #fde68a;
  font-weight: 600;
}
.wish-card-actions {
  display: flex;
  align-items: center;
  gap: 10rpx;
  flex-shrink: 0;
}
.wish-save-pill {
  padding: 8rpx 20rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.24);
  border: 1rpx solid rgba(255, 255, 255, 0.38);
  backdrop-filter: blur(6px);
  -webkit-backdrop-filter: blur(6px);
  color: #ffffff;
  font-size: 21rpx;
  font-weight: 700;
}
.wish-collected-date {
  font-size: 20rpx;
  font-weight: 700;
  color: #fde68a;
  flex-shrink: 0;
}
.wish-hairline {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 5rpx;
  background: rgba(255, 255, 255, 0.22);
  z-index: 5;
}
.wish-hairline-fill {
  height: 100%;
  background: linear-gradient(90deg, rgba(255, 255, 255, 0.82) 0%, #fde68a 100%);
}
.wish-hairline-fill.achieved {
  background: linear-gradient(90deg, #fcd34d 0%, #fef08a 50%, #f59e0b 100%);
}

/* 弹窗基础样式 */
.modal-mask {
  position: fixed;
  inset: 0;
  z-index: 120;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.modal-backdrop {
  position: absolute;
  inset: 0;
  background: rgba(15, 23, 42, 0.56);
}
.modal-sheet {
  position: relative;
  z-index: 1;
  background: var(--theme-card-solid, #ffffff);
  border-top: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 32rpx 32rpx 0 0;
  max-height: 86vh;
  display: flex;
  flex-direction: column;
  padding-bottom: env(safe-area-inset-bottom);
}
.modal-sheet.tall {
  height: 82vh;
}
.sheet-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 26rpx 30rpx 18rpx;
  border-bottom: 1rpx solid var(--theme-divider, #eef2f6);
}
.sheet-title { font-size: 31rpx; font-weight: 800; color: var(--theme-text-main, #334e68); }
.sheet-close { font-size: 32rpx; color: var(--theme-text-muted, #829ab1); padding: 6rpx 10rpx; }
.sheet-scroll { flex: 1; min-height: 0; }
.sheet-body { padding: 22rpx 28rpx 24rpx; display: flex; flex-direction: column; gap: 18rpx; }

.wish-deposit-summary {
  padding: 16rpx 20rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f8fafc);
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 22rpx;
}
.wds-wallet { color: var(--theme-text-sub, #4b6884); font-weight: 700; }
.wds-remain { color: var(--theme-accent-solid, #d64580); font-weight: 800; }

.source-tabs {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8rpx;
  padding: 6rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
}
.source-tab {
  padding: 14rpx 0;
  border-radius: 999rpx;
  text-align: center;
  font-size: 24rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.source-tab.active {
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  color: var(--theme-accent-text, #ffffff);
}

.surplus-box {
  padding: 16rpx 20rpx;
  border-radius: 18rpx;
  background: rgba(16, 185, 129, 0.1);
  border: 1rpx solid rgba(16, 185, 129, 0.28);
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}
.surplus-head { display: flex; align-items: center; justify-content: space-between; }
.surplus-title { font-size: 22rpx; font-weight: 700; color: var(--theme-inc-color, #16a34a); }
.surplus-val { font-size: 34rpx; font-weight: 800; color: var(--theme-inc-color, #16a34a); }
.surplus-sub { font-size: 22rpx; color: var(--theme-text-muted, #7a93aa); }

.field-group { display: flex; flex-direction: column; gap: 10rpx; }
.field-label-row { display: flex; align-items: center; justify-content: space-between; }
.field-label { font-size: 23rpx; font-weight: 700; color: var(--theme-text-sub, #4b6884); }
.quick-fill-pill {
  padding: 4rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.14));
  color: var(--theme-badge-text, #d64580);
  font-size: 21rpx;
  font-weight: 700;
}
.amt-input-box {
  display: flex;
  align-items: center;
  gap: 10rpx;
  padding: 0 22rpx;
  height: 88rpx;
  border-radius: 20rpx;
  background: var(--theme-input-bg, #f5f9fc);
  border: 2rpx solid var(--theme-input-border, #e2ebf2);
}
.amt-prefix { font-size: 34rpx; font-weight: 800; color: var(--theme-accent-solid, #d64580); }
.amt-input { flex: 1; font-size: 38rpx; font-weight: 800; color: var(--theme-text-main, #2f4860); height: 88rpx; }
.field-input, .field-picker {
  height: 76rpx;
  line-height: 76rpx;
  padding: 0 20rpx;
  border-radius: 16rpx;
  background: var(--theme-input-bg, #f5f9fc);
  border: 1rpx solid var(--theme-input-border, #e2ebf2);
  font-size: 26rpx;
  color: var(--theme-text-main, #334e68);
}
.field-error { font-size: 22rpx; color: #ef4444; font-weight: 600; }

.inline-chips { display: flex; flex-wrap: wrap; gap: 10rpx; }
.inline-chip {
  padding: 10rpx 20rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f3f7fb);
  border: 1rpx solid var(--theme-input-border, rgba(90, 124, 154, 0.18));
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #4b6884);
}
.inline-chip.active {
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
}

.cover-upload-box {
  height: 120rpx;
  border-radius: 18rpx;
  background: var(--theme-input-bg, #f5f9fc);
  border: 2rpx dashed var(--theme-input-border, #cbd9e6);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12rpx;
}
.cover-upload-title { font-size: 24rpx; font-weight: 700; color: var(--theme-text-sub, #5a7c9a); }
.wish-cover-preview {
  position: relative;
  height: 184rpx;
  border-radius: 22rpx;
  overflow: hidden;
  background: #1e293b;
}
.cover-preview-img { position: absolute; inset: 0; width: 100%; height: 100%; }
.wish-cover-demo-frost {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  left: 55%;
  z-index: 1;
  backdrop-filter: blur(10px) saturate(0.72) brightness(0.88);
  -webkit-backdrop-filter: blur(10px) saturate(0.72) brightness(0.88);
  background: rgba(255, 255, 255, 0.18);
}
.wish-cover-demo-frost.is-gray {
  backdrop-filter: none;
  -webkit-backdrop-filter: none;
  background: rgba(24, 28, 36, 0.48);
}
.wish-cover-demo-seam {
  position: absolute;
  top: 0;
  bottom: 0;
  left: 55%;
  width: 2rpx;
  z-index: 2;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.2), rgba(255, 255, 255, 0.95), rgba(255, 255, 255, 0.2));
}
.wish-cover-demo-seam.is-gray {
  background: rgba(255, 255, 255, 0.86);
}
.cover-preview-mask {
  position: absolute;
  inset: 0;
  z-index: 2;
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.14) 0%, rgba(15, 23, 42, 0.68) 100%);
}
.cover-preview-mask.is-gray {
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.06) 0%, rgba(15, 23, 42, 0) 56%, rgba(15, 23, 42, 0.46) 100%);
}
.cover-preview-bar {
  position: absolute;
  left: 16rpx;
  right: 16rpx;
  bottom: 14rpx;
  z-index: 3;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.cover-preview-status { font-size: 22rpx; font-weight: 700; color: #ffffff; }
.cover-preview-btns { display: inline-flex; gap: 10rpx; }
.cover-mini-btn {
  padding: 6rpx 18rpx;
  border-radius: 999rpx;
  background: rgba(255, 255, 255, 0.24);
  border: 1rpx solid rgba(255, 255, 255, 0.36);
  color: #ffffff;
  font-size: 22rpx;
  font-weight: 700;
}
.cover-mini-btn.danger { background: rgba(225, 29, 72, 0.72); border-color: rgba(255, 255, 255, 0.28); }

.alloc-box {
  padding: 18rpx 20rpx;
  border-radius: 20rpx;
  background: rgba(16, 185, 129, 0.08);
  border: 1rpx solid rgba(16, 185, 129, 0.26);
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}
.alloc-head { display: flex; align-items: center; justify-content: space-between; }
.alloc-title { font-size: 23rpx; font-weight: 800; color: var(--theme-text-main, #2f4860); }
.alloc-avail { font-size: 21rpx; font-weight: 700; color: var(--theme-inc-color, #16a34a); }
.alloc-sub { font-size: 20rpx; color: var(--theme-text-muted, #64748b); }
.alloc-row { display: flex; align-items: center; gap: 10rpx; }
.alloc-input {
  flex: 1;
  min-width: 0;
  height: 68rpx;
  padding: 0 18rpx;
  border-radius: 14rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-input-border, #d8e4ee);
  font-size: 25rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
}
.alloc-quick-btn {
  padding: 0 16rpx;
  height: 68rpx;
  line-height: 68rpx;
  border-radius: 14rpx;
  background: var(--theme-badge-bg, rgba(255, 107, 157, 0.14));
  color: var(--theme-badge-text, #d64580);
  font-size: 21rpx;
  font-weight: 700;
}
.alloc-submit-btn {
  padding: 0 24rpx;
  height: 68rpx;
  line-height: 68rpx;
  border-radius: 14rpx;
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 22rpx;
  font-weight: 800;
}
.alloc-submit-btn.disabled { opacity: 0.5; }

.wish-edit-actions { display: flex; flex-direction: column; gap: 12rpx; }
.wish-act-btn {
  height: 76rpx;
  border-radius: 999rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  font-weight: 700;
  background: var(--theme-surface-soft, #f1f6fa);
  color: var(--theme-text-main, #3c5873);
}
.wish-act-btn.gold {
  background: rgba(245, 158, 11, 0.14);
  border: 1rpx solid rgba(245, 158, 11, 0.4);
  color: #b45309;
}
.danger-zone {
  padding-top: 16rpx;
  border-top: 1rpx dashed var(--theme-divider, #e2e8f0);
}
.danger-btn {
  height: 74rpx;
  border-radius: 999rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  font-weight: 700;
}
.danger-btn.red { background: rgba(239, 68, 68, 0.14); color: #ef4444; }

.sheet-footer {
  display: flex;
  gap: 16rpx;
  padding: 18rpx 28rpx 24rpx;
  border-top: 1rpx solid var(--theme-divider, #eef2f6);
}
.btn-cancel {
  flex: 0.7;
  height: 84rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-sub, #4b6884);
  font-size: 26rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}
.btn-confirm {
  flex: 1.3;
  height: 84rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 26rpx;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}
.btn-confirm.disabled { opacity: 0.45; }

/* 庆祝弹层 */
.celebrate-mask {
  position: fixed;
  inset: 0;
  z-index: 200;
  background: rgba(15, 23, 42, 0.62);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40rpx;
}
.celebrate-card {
  width: 100%;
  max-width: 580rpx;
  border-radius: 32rpx;
  padding: 40rpx 34rpx 34rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx solid rgba(251, 191, 36, 0.62);
  box-shadow: 0 24rpx 64rpx rgba(245, 158, 11, 0.28);
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  gap: 16rpx;
}
.celebrate-photo-wrap {
  width: 100%;
  height: 240rpx;
  border-radius: 22rpx;
  overflow: hidden;
}
.celebrate-photo { width: 100%; height: 100%; display: block; }
.celebrate-halo {
  width: 112rpx;
  height: 112rpx;
  border-radius: 32rpx;
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #fbbf24 100%));
  display: flex;
  align-items: center;
  justify-content: center;
}
.celebrate-badge {
  font-size: 22rpx;
  font-weight: 800;
  color: #b45309;
  background: rgba(245, 158, 11, 0.16);
  padding: 6rpx 20rpx;
  border-radius: 999rpx;
}
.celebrate-title { font-size: 33rpx; font-weight: 800; color: var(--theme-text-main, #2f4860); }
.celebrate-sub { font-size: 24rpx; color: var(--theme-text-muted, #64748b); line-height: 1.55; }
.celebrate-btn {
  margin-top: 8rpx;
  width: 100%;
  height: 84rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #dd626c 0%, #c94b57 100%));
  color: var(--theme-accent-text, #ffffff);
  font-size: 26rpx;
  font-weight: 800;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
