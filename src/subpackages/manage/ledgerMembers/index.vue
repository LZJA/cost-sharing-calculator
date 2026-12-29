<template>
  <view v-if="bookId" class="sharing-page" :class="themeClass" :style="themeStyle">
    <CustomHeader title="账本设置" />

    <!-- 加载中 / 加载失败缺省态 -->
    <view v-if="!book" class="sharing-card">
      <text v-if="loading && !error" class="sharing-note">正在读取账本信息…</text>
      <template v-else>
        <text class="sharing-title">暂无法读取账本信息</text>
        <text v-if="error" class="sharing-error">{{ error }}</text>
        <button class="sharing-primary" @tap="refresh">重新加载</button>
        <button class="home-button" @tap="goLedger">返回记账簿</button>
      </template>
    </view>

    <template v-else>
    <!-- 账本设置 & 默认分账计算器（创建者可编辑） -->
    <view class="sharing-card">
      <view class="book-head" :class="{ 'has-bg': hasBookBg }">
        <image
          v-if="hasBookBg"
          class="book-head-bg"
          mode="aspectFill"
          :src="bookBgDisplayUrl"
        />
        <view v-if="hasBookBg" class="book-head-overlay"></view>
        <view class="book-head-inner">
          <view class="book-avatar-trigger" @tap="currentRole === 'OWNER' && openBookAvatarActions()">
            <BookAvatar
              :book="book"
              :size="84"
              :icon-size="44"
              radius="24rpx"
              :icon-color="hasBookBg ? '#ffffff' : ''"
              :bg-override="hasBookBg ? 'rgba(255, 255, 255, 0.22)' : ''"
            />
            <view v-if="currentRole === 'OWNER'" class="book-avatar-cam">
              <AppIcon name="camera" color="#ffffff" :size="16" raw-color />
            </view>
          </view>
          <view class="book-head-copy">
            <text class="sharing-title">{{ book.name }}</text>
            <text class="book-meta">
              {{ book.personal ? "个人私密账本" : `共享账本 · 共 ${members.length} 人` }}
            </text>
          </view>
          <view v-if="currentRole === 'OWNER'" class="book-cover-action" @tap="openBookCoverActions">
            <AppIcon name="image" :color="hasBookBg ? '#ffffff' : '#5a7c9a'" :size="24" />
            <text>封面</text>
          </view>
        </view>
      </view>

      <template v-if="currentRole === 'OWNER' && !book.personal">
        <text class="field-label">账本图标</text>
        <view class="icon-picker">
          <view
            v-for="ic in iconOptions"
            :key="ic"
            class="icon-chip"
            :class="{ active: editForm.icon === ic }"
            @tap="editForm.icon = ic"
          >
            <AppIcon :name="bookVisual({ icon: ic }).icon" :color="editForm.icon === ic ? '#ff6b9d' : bookVisual({ icon: ic }).color" :size="32" />
          </view>
        </view>

        <text class="field-label">账本名称</text>
        <input
          v-model="editForm.name"
          class="sharing-input"
          maxlength="60"
          placeholder="例如：两人小家、合租日常、旅行账本"
        />

        <text class="field-label">默认分账计算器（用于月度一键结算）</text>
        <picker
          mode="selector"
          :range="calculatorOptionLabels"
          :value="selectedCalcIndex"
          @change="onCalculatorPick"
        >
          <view class="picker-field">
            <text class="picker-text">{{ calculatorOptionLabels[selectedCalcIndex] || "暂不关联" }}</text>
            <text class="iconfont icon-a-icon-down picker-arrow"></text>
          </view>
        </picker>

        <button class="sharing-primary" :loading="savingBook" :disabled="savingBook" @tap="saveBookSettings">
          保存账本设置
        </button>
      </template>

      <template v-else-if="!book.personal">
        <view class="readonly-info">
          <text class="readonly-label">默认分账计算器</text>
          <text class="readonly-value">{{ book.defaultCalculatorName || "未关联（结算时手动选择）" }}</text>
        </view>
      </template>
    </view>

    <!-- 使用人列表 -->
    <view class="sharing-card">
      <text class="sharing-title">账本使用人</text>
      <text class="sharing-note">
        用于管理该账本的收支录入与统计查看权限：使用人可记录及核对收支明细，仅可修改本人录入的账目；管理员可维护账本配置与全部记录。
      </text>
      <view v-for="person in members" :key="person.accountId" class="person-row">
        <view class="person-info">
          <AppAvatar
            :src="person.avatar"
            :name="person.displayName"
            :size="72"
            radius="24rpx"
            bg="var(--theme-badge-bg, #e6f3f0)"
            color="var(--theme-badge-text, #4a7d80)"
            :font-size="30"
          />
          <view class="person-text">
            <text class="person-name">{{ person.displayName }}</text>
            <text class="person-role">{{ person.role === "OWNER" ? "管理员" : "使用人" }}</text>
          </view>
        </view>
        <button
          v-if="currentRole === 'OWNER' && person.role !== 'OWNER'"
          class="text-button danger"
          @tap="removeMember(person)"
        >移除</button>
      </view>
      <text v-if="error" class="sharing-error" @tap="refresh">{{ error }} · 点击重试</text>
    </view>

    <!-- 添加账本使用人（仅管理员且真实微信用户可见） -->
    <view v-if="currentRole === 'OWNER' && !book.personal && canManageCompanions" class="sharing-card">
      <text class="sharing-title">添加账本使用人</text>
      <text class="sharing-note">
        每个链接限一人加入，7 天内有效。对方打开卡片并确认后，即可在此账本内记账与核对收支。
      </text>
      <button class="sharing-primary" :loading="busy" :disabled="busy" @tap="createInvite">
        生成加入链接
      </button>
      <view v-if="link" class="ready-invite">
        <text>加入链接已生成，可发送给对应成员</text>
        <text class="invite-gift-hint">✨ 对方若是新用户，双方还将额外获赠 1 张精品装扮兑换券</text>
        <button class="sharing-primary share-btn" open-type="share" data-invite="true">
          转发加入卡片
        </button>
      </view>
      <view v-for="invite in invitations" :key="invite.id" class="person-row">
        <view class="invite-copy">
          <text class="person-name">待确认链接 #{{ invite.id }}</text>
          <text class="person-role">{{ expiry(invite.expiresAt) }} 到期</text>
        </view>
        <button class="text-button" @tap="revokeInvite(invite.id)">撤销</button>
      </view>
      <text class="sharing-note">移除使用人会同时撤销未确认链接，历史记账记录保留。</text>
    </view>

    <!-- 退出或删除账本 -->
    <view v-if="!book.personal" class="sharing-card danger-card">
      <template v-if="currentRole === 'OWNER'">
        <text class="sharing-title">删除此账本</text>
        <text class="sharing-note">
          删除后将清空该账本下的所有流水与权限记录，且无法恢复。建议先完成月度分账结算后再操作。
        </text>
        <button class="danger-outline-btn" @tap="dissolveBook">删除此账本</button>
      </template>
      <template v-else>
        <text class="sharing-title">退出此账本</text>
        <text class="sharing-note">
          退出后你将不再看到此账本，也不再参与记账；你之前记下的历史流水会保留在账本中，避免对账缺口。
        </text>
        <button class="danger-outline-btn" @tap="leaveBook">退出此账本</button>
      </template>
    </view>
    </template>
  </view>
</template>

<script setup>
import { computed, ref } from "vue";
import { onLoad, onShareAppMessage, onShow } from "@dcloudio/uni-app";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import { useAppTheme } from "@/utils/theme.js";
import { useRealWeChatUser } from "@/utils/clientEnv.js";
import { buildInviteSharePath } from "@/utils/referral.js";

const { themeClass, themeStyle, syncChrome } = useAppTheme();
const { canManageCompanions, refreshClientEnv } = useRealWeChatUser();
import AppAvatar from "@/components/AppAvatar/AppAvatar.vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import BookAvatar from "@/components/BookAvatar/BookAvatar.vue";
import api from "@/api/costSharingApi.js";
import { getBookVisual } from "@/utils/icons.js";
import { LEDGER_BOOK_ICONS, setActiveLedgerBookId } from "@/utils/ledger.js";
import {
  chooseCardBackground,
  deleteFromCloud,
  resolveCloudImageUrl,
  uploadImageWithCompress,
} from "@/utils/uploadImage.js";

const bookVisual = (b) => getBookVisual(b?.icon, b?.personal === true);

const bookId = ref("");
const book = ref(null);
const bookBgDisplayUrl = ref("");
const hasBookBg = computed(() => Boolean(bookBgDisplayUrl.value && book.value?.enableBackground !== false));
const members = ref([]);
const invitations = ref([]);
const currentRole = ref("");
const calculators = ref([]);
const link = ref(null);
const busy = ref(false);
const loading = ref(false);
const savingBook = ref(false);
const error = ref("");
const iconOptions = LEDGER_BOOK_ICONS;
const goLedger = () => {
  if (typeof uni.switchTab === "function") {
    uni.switchTab({
      url: "/pages/ledger/index",
      fail: () => typeof uni.reLaunch === "function" && uni.reLaunch({ url: "/pages/ledger/index" }),
    });
  } else if (typeof uni.reLaunch === "function") {
    uni.reLaunch({ url: "/pages/ledger/index" });
  }
};

const editForm = ref({
  name: "",
  icon: "💑",
  defaultCalculatorId: null,
});

const expiry = (value) => (value ? String(value).slice(0, 10) : "");

const calculatorOptionLabels = computed(() => [
  "暂不关联（结算时手动选择）",
  ...calculators.value.map((c) => `${c.avatar || "📒"} ${c.name}`),
]);

const selectedCalcIndex = computed(() => {
  if (!editForm.value.defaultCalculatorId) return 0;
  const idx = calculators.value.findIndex((c) => String(c.id) === String(editForm.value.defaultCalculatorId));
  return idx >= 0 ? idx + 1 : 0;
});

const onCalculatorPick = (e) => {
  const idx = Number(e.detail.value || 0);
  if (idx <= 0) {
    editForm.value.defaultCalculatorId = null;
  } else {
    editForm.value.defaultCalculatorId = calculators.value[idx - 1]?.id || null;
  }
};

const refresh = async () => {
  if (!bookId.value) return;
  loading.value = true;
  try {
    const [res, calcList] = await Promise.all([
      api.ledger.bookMembers(bookId.value),
      api.calculator.getAll().catch(() => []),
    ]);
    book.value = res.book || null;
    members.value = res.members || [];
    invitations.value = res.invitations || [];
    currentRole.value = res.currentRole || "";
    calculators.value = calcList || [];
    if (book.value) {
      bookBgDisplayUrl.value = book.value.background
        ? await resolveCloudImageUrl(book.value.background)
        : "";
      editForm.value = {
        name: book.value.name || "",
        icon: book.value.icon || "💑",
        defaultCalculatorId: book.value.defaultCalculatorId || null,
      };
    } else {
      bookBgDisplayUrl.value = "";
    }
    error.value = "";
    if (link.value && !invitations.value.some((i) => i.id === link.value.id)) {
      link.value = null;
    }
  } catch (e) {
    book.value = null;
    members.value = [];
    invitations.value = [];
    currentRole.value = "";
    link.value = null;
    error.value = e?.message || "加载账本设置失败";
  } finally {
    loading.value = false;
  }
};

const saveBookSettings = async () => {
  if (savingBook.value || !book.value) return;
  const name = editForm.value.name.trim();
  if (!name) {
    uni.showToast({ title: "请填写账本名称", icon: "none" });
    return;
  }
  savingBook.value = true;
  try {
    const payload = {
      name,
      icon: editForm.value.icon || "💑",
    };
    if (editForm.value.defaultCalculatorId) {
      payload.defaultCalculatorId = editForm.value.defaultCalculatorId;
    } else {
      payload.clearDefaultCalculator = true;
    }
    await api.ledger.updateBook(book.value.id, payload);
    uni.showToast({ title: "账本设置已保存", icon: "success" });
    await refresh();
  } catch (e) {
    error.value = e?.message || "保存失败";
  } finally {
    savingBook.value = false;
  }
};

const createInvite = async () => {
  refreshClientEnv();
  if (busy.value || !canManageCompanions.value) return;
  busy.value = true;
  try {
    link.value = await api.ledger.createBookInvite(bookId.value);
    await refresh();
  } catch (e) {
    error.value = e?.message || "生成邀请失败";
  } finally {
    busy.value = false;
  }
};

const revokeInvite = async (inviteId) => {
  try {
    await api.ledger.revokeBookInvite(bookId.value, inviteId);
    if (link.value?.id === inviteId) link.value = null;
    await refresh();
  } catch (e) {
    error.value = e?.message || "撤销邀请失败";
  }
};

const removeMember = (person) => {
  uni.showModal({
    title: "移除同伴",
    content: `移除「${person.displayName}」后，对方将无法再查看或新增流水，其历史记账记录保留。所有未使用邀请也会同步撤销。`,
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.removeBookMember(bookId.value, person.accountId);
        link.value = null;
        await refresh();
      } catch (e) {
        error.value = e?.message || "移除同伴失败";
      }
    },
  });
};

const leaveBook = () => {
  uni.showModal({
    title: "退出共享账本",
    content: `确定退出「${book.value?.name || "共享账本"}」吗？你历史记录的流水会保留在账本中。`,
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.leaveBook(bookId.value);
        setActiveLedgerBookId(null);
        uni.showToast({ title: "已退出账本", icon: "success" });
        setTimeout(() => uni.switchTab({ url: "/pages/ledger/index" }), 400);
      } catch (e) {
        error.value = e?.message || "退出失败";
      }
    },
  });
};

const dissolveBook = () => {
  uni.showModal({
    title: "解散共享账本",
    content: `确定解散「${book.value?.name || "共享账本"}」吗？账本内的所有记账流水将被永久删除且无法恢复。`,
    confirmColor: "#d9486a",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.ledger.deleteBook(bookId.value);
        setActiveLedgerBookId(null);
        uni.showToast({ title: "账本已解散", icon: "success" });
        setTimeout(() => uni.switchTab({ url: "/pages/ledger/index" }), 400);
      } catch (e) {
        error.value = e?.message || "解散失败";
      }
    },
  });
};

onLoad((options) => {
  bookId.value = options?.bookId || options?.id || "";
  if (!bookId.value) {
    goLedger();
    return;
  }
  refresh();
});
onShow(() => {
  refreshClientEnv();
  syncChrome(false);
});

onShareAppMessage((event) => {
  if (event.from === "button" && link.value && Date.parse(link.value.expiresAt) > Date.now()) {
    return {
      title: `邀请你加入「${book.value?.name || "共享账本"}」一起记账`,
      path: buildInviteSharePath(`/pages/ledgerInvite/index?token=${encodeURIComponent(link.value.token)}`, {
        scene: "book",
      }),
    };
  }
  return {
    title: "小脑瓜共享记账分账 · 一起轻松记账",
    path: buildInviteSharePath("/pages/ledger/index", { scene: "book" }),
  };
});

const openBookCoverActions = () => {
  if (!book.value?.id || currentRole.value !== "OWNER") return;
  if (!book.value.background) {
    chooseCardBackground({
      cardType: `book:${book.value.id}`,
      cropWidth: 640,
      cropHeight: 260,
      onDirectSelected: setCardBackground,
    });
    return;
  }
  const enabled = book.value.enableBackground !== false;
  const actions = [
    {
      label: "更换封面图",
      run: () =>
        chooseCardBackground({
          cardType: `book:${book.value.id}`,
          cropWidth: 640,
          cropHeight: 260,
          onDirectSelected: setCardBackground,
        }),
    },
    {
      label: enabled ? "暂时隐藏封面" : "显示封面图",
      run: async () => {
        try {
          await api.ledger.updateBook(book.value.id, { enableBackground: !enabled });
          book.value.enableBackground = !enabled;
          uni.showToast({ title: !enabled ? "已启用封面" : "已隐藏封面", icon: "success" });
        } catch (_) {}
      },
    },
    {
      label: "清除封面图",
      run: async () => {
        const oldBg = book.value.background;
        try {
          await api.ledger.updateBook(book.value.id, { clearBackground: true, enableBackground: true });
          book.value.background = null;
          bookBgDisplayUrl.value = "";
          if (oldBg) {
            deleteFromCloud(oldBg).catch(() => {});
          }
          uni.showToast({ title: "已清除封面", icon: "success" });
        } catch (_) {}
      },
    },
  ];
  uni.showActionSheet({
    itemList: actions.map((a) => a.label),
    success: (res) => actions[res.tapIndex]?.run(),
  });
};

const openBookAvatarActions = () => {
  if (!book.value?.id || currentRole.value !== "OWNER") return;
  if (!book.value.avatar) {
    chooseCardBackground({
      cardType: `book-avatar:${book.value.id}`,
      cropWidth: 400,
      cropHeight: 400,
      onDirectSelected: setCardBackground,
    });
    return;
  }
  const actions = [
    {
      label: "更换账本头像",
      run: () =>
        chooseCardBackground({
          cardType: `book-avatar:${book.value.id}`,
          cropWidth: 400,
          cropHeight: 400,
          onDirectSelected: setCardBackground,
        }),
    },
    {
      label: "恢复默认图标",
      run: async () => {
        const oldAvatar = book.value.avatar;
        try {
          await api.ledger.updateBook(book.value.id, { clearAvatar: true });
          book.value.avatar = null;
          if (oldAvatar) {
            deleteFromCloud(oldAvatar).catch(() => {});
          }
          uni.showToast({ title: "已恢复默认图标", icon: "success" });
        } catch (_) {}
      },
    },
  ];
  uni.showActionSheet({
    itemList: actions.map((a) => a.label),
    success: (res) => actions[res.tapIndex]?.run(),
  });
};

const setCardBackground = async (tempFilePath, cardType = "") => {
  if (!tempFilePath || !book.value?.id) return;
  if (String(cardType || "").startsWith("book-avatar:")) {
    let loadingClosed = false;
    try {
      uni.showLoading({ title: "上传中..." });
      const { fileID } = await uploadImageWithCompress(tempFilePath, {
        folder: "book-avatars",
        slot: "avatar",
        quality: 78,
        needCompress: true,
      });
      const oldAvatar = book.value.avatar;
      await api.ledger.updateBook(book.value.id, { avatar: fileID });
      book.value.avatar = fileID;
      if (oldAvatar && oldAvatar !== fileID) {
        deleteFromCloud(oldAvatar).catch(() => {});
      }
      uni.hideLoading();
      loadingClosed = true;
      uni.showToast({ title: "账本头像已更新", icon: "success" });
    } catch (err) {
      console.error("设置账本头像失败", err);
      uni.hideLoading();
      loadingClosed = true;
      uni.showToast({ title: "设置头像失败，请重试", icon: "none" });
    } finally {
      if (!loadingClosed) uni.hideLoading();
    }
    return;
  }
  let loadingClosed = false;
  try {
    uni.showLoading({ title: "上传中..." });
    const { fileID } = await uploadImageWithCompress(tempFilePath, {
      folder: "book-backgrounds",
      slot: "book-cover",
      quality: 80,
      needCompress: true,
    });
    const oldBg = book.value.background;
    await api.ledger.updateBook(book.value.id, {
      background: fileID,
      enableBackground: true,
    });
    book.value.background = fileID;
    book.value.enableBackground = true;
    bookBgDisplayUrl.value = (await resolveCloudImageUrl(fileID, { slot: "book-cover" })) || tempFilePath;
    if (oldBg && oldBg !== fileID) {
      deleteFromCloud(oldBg).catch(() => {});
    }
    uni.hideLoading();
    loadingClosed = true;
    uni.showToast({ title: "封面设置成功", icon: "success" });
  } catch (err) {
    console.error("设置账本封面失败", err);
    uni.hideLoading();
    loadingClosed = true;
    uni.showToast({ title: "设置封面失败，请重试", icon: "none" });
  } finally {
    if (!loadingClosed) uni.hideLoading();
  }
};

defineExpose({
  setCardBackground,
});
</script>

<style scoped lang="scss">
@import "@/styles/sharing.scss";
.home-button {
  background: transparent;
  color: var(--theme-text-sub, #6e8b9a);
  margin-top: 20rpx;
  font-size: 27rpx;
}
.home-button::after {
  border: none;
}
.book-head {
  position: relative;
  overflow: hidden;
  border-radius: 22rpx;
  margin-bottom: 24rpx;
}
.book-head.has-bg {
  padding: 24rpx 22rpx;
  background: #1e293b;
}
.book-avatar-trigger {
  position: relative;
  flex-shrink: 0;
  display: inline-flex;
}
.book-avatar-cam {
  position: absolute;
  right: -6rpx;
  bottom: -6rpx;
  width: 30rpx;
  height: 30rpx;
  border-radius: 50%;
  background: rgba(15, 23, 42, 0.72);
  border: 2rpx solid rgba(255, 255, 255, 0.85);
  display: flex;
  align-items: center;
  justify-content: center;
}
.book-head-bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  border-radius: 22rpx;
  z-index: 0;
}
.book-head-overlay {
  position: absolute;
  inset: 0;
  border-radius: 22rpx;
  background: linear-gradient(180deg, rgba(15, 23, 42, 0.28) 0%, rgba(15, 23, 42, 0.65) 100%);
  z-index: 1;
}
.book-head-inner {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 20rpx;
}
.book-head.has-bg .book-big-badge {
  background: rgba(255, 255, 255, 0.22);
  border: 1rpx solid rgba(255, 255, 255, 0.34);
  backdrop-filter: blur(8px);
}
.book-head.has-bg .sharing-title {
  color: #ffffff;
  text-shadow: 0 2rpx 8rpx rgba(15, 23, 42, 0.4);
}
.book-head.has-bg .book-meta {
  color: rgba(255, 255, 255, 0.88);
}
.book-cover-action {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f6fa);
  color: var(--theme-text-sub, #4b6884);
  font-size: 22rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.book-head.has-bg .book-cover-action {
  background: rgba(15, 23, 42, 0.38);
  color: #ffffff;
  border: 1rpx solid rgba(255, 255, 255, 0.34);
}
.book-big-icon {
  width: 88rpx;
  height: 88rpx;
  line-height: 88rpx;
  text-align: center;
  border-radius: 24rpx;
  background: var(--theme-surface-soft, #f4f8fa);
  font-size: 46rpx;
  flex-shrink: 0;
}
.book-head-copy { flex: 1; min-width: 0; }
.book-meta { display: block; margin-top: 6rpx; font-size: 24rpx; color: var(--theme-text-muted, #7a929d); }
.field-label {
  display: block;
  margin-top: 22rpx;
  font-size: 24rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #5b7988);
}
.icon-picker {
  display: flex;
  flex-wrap: wrap;
  gap: 14rpx;
  margin-top: 12rpx;
}
.icon-chip {
  width: 72rpx;
  height: 72rpx;
  line-height: 72rpx;
  text-align: center;
  font-size: 36rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f3f7f9);
  border: 2rpx solid transparent;
}
.icon-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
}
.picker-field {
  margin-top: 12rpx;
  height: 88rpx;
  padding: 0 24rpx;
  background: var(--theme-input-bg, #f4f8f9);
  border: 1rpx solid var(--theme-input-border, #dce8eb);
  border-radius: 18rpx;
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: var(--theme-text-main, #466b7a);
  font-size: 27rpx;
}
.picker-text { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.picker-arrow { color: var(--theme-text-muted, #7a929d); margin-left: 12rpx; }
.readonly-info {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-top: 18rpx;
  border-top: 1rpx solid var(--theme-divider, #edf1f2);
  font-size: 25rpx;
}
.readonly-label { color: var(--theme-text-muted, #7a929d); }
.readonly-value { color: var(--theme-text-main, #436674); font-weight: 600; }

.person-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20rpx;
  padding: 26rpx 0;
  border-bottom: 1rpx solid var(--theme-divider, #edf1f2);
}
.person-row:last-of-type { border-bottom: none; }
.person-info { display: flex; align-items: center; gap: 20rpx; min-width: 0; flex: 1; }
.person-avatar {
  flex: 0 0 72rpx;
  width: 72rpx;
  height: 72rpx;
  line-height: 72rpx;
  text-align: center;
  border-radius: 24rpx;
  color: var(--theme-badge-text, #4a7d80);
  background: var(--theme-badge-bg, #e6f3f0);
  font-size: 30rpx;
  font-weight: 700;
}
.person-text { display: flex; align-items: baseline; gap: 14rpx; min-width: 0; }
.invite-copy { display: flex; flex-direction: column; gap: 4rpx; }
.person-name { font-size: 29rpx; line-height: 40rpx; color: var(--theme-text-main, #436674); font-weight: 600; }
.person-role { color: var(--theme-text-muted, #8b9ea6); font-size: 23rpx; line-height: 32rpx; }
.text-button {
  flex-shrink: 0;
  padding: 10rpx 0 10rpx 20rpx;
  background: transparent;
  color: var(--theme-accent-solid, #5c8796);
  font-size: 25rpx;
  line-height: 1.5;
  margin: 0;
}
.text-button::after { border: none; }
.danger { color: #ef4444; }
.ready-invite {
  margin-top: 24rpx;
  background: rgba(16, 185, 129, 0.12);
  border: 1rpx solid rgba(16, 185, 129, 0.28);
  padding: 24rpx;
  border-radius: 20rpx;
  color: var(--theme-inc-color, #4d8278);
  font-size: 25rpx;
}
.invite-gift-hint {
  display: block;
  margin-top: 8rpx;
  font-size: 21rpx;
  color: var(--theme-text-sub, #5a7c9a);
}
.share-btn { background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%)); color: var(--theme-accent-text, #ffffff); }
.danger-outline-btn {
  margin-top: 12rpx;
  border-radius: 20rpx;
  background: rgba(239, 68, 68, 0.12);
  color: #ef4444;
  font-size: 28rpx;
  font-weight: 600;
  line-height: 84rpx;
  border: 1rpx solid rgba(239, 68, 68, 0.32);
}
.danger-outline-btn::after { border: none; }
.book-big-badge {
  width: 84rpx;
  height: 84rpx;
  border-radius: 24rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.icon-chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
}
</style>
