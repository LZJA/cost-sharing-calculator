<template>
  <view class="sharing-page">
    <CustomHeader title="账本与成员" />

    <!-- 账本设置 & 默认分账计算器（创建者可编辑） -->
    <view v-if="book" class="sharing-card">
      <view class="book-head">
        <view class="book-big-badge" :style="{ background: bookVisual(book).bg }">
          <AppIcon :name="bookVisual(book).icon" :color="bookVisual(book).color" :size="44" />
        </view>
        <view class="book-head-copy">
          <text class="sharing-title">{{ book.name }}</text>
          <text class="book-meta">
            {{ book.personal ? "个人私密账本" : `共享账本 · 共 ${members.length} 人` }}
          </text>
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

    <!-- 成员列表 -->
    <view class="sharing-card">
      <text class="sharing-title">共同记账成员</text>
      <text class="sharing-note">
        所有成员都可查看流水、统计和新增记账；同伴仅可编辑或删除自己记的账，创建者可管理成员、账本设置与全部记录。
      </text>
      <view v-for="person in members" :key="person.accountId" class="person-row">
        <view class="person-info">
          <text class="person-avatar">{{ person.displayName ? [...person.displayName][0] : "友" }}</text>
          <view class="person-text">
            <text class="person-name">{{ person.displayName }}</text>
            <text class="person-role">{{ person.role === "OWNER" ? "创建者" : "同伴" }}</text>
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

    <!-- 微信邀请同伴（仅创建者可见） -->
    <view v-if="currentRole === 'OWNER' && book && !book.personal" class="sharing-card">
      <text class="sharing-title">邀请新同伴</text>
      <text class="sharing-note">
        每份邀请限一人加入，7 天内有效。对方打开微信邀请卡片并确认后，即可一起在这个账本里记账与对账。
      </text>
      <button class="sharing-primary" :loading="busy" :disabled="busy" @tap="createInvite">
        生成一份微信邀请
      </button>
      <view v-if="link" class="ready-invite">
        <text>邀请已准备好，发送给一位同伴</text>
        <button class="sharing-primary share-btn" open-type="share" data-invite="true">
          发送微信邀请卡片
        </button>
      </view>
      <view v-for="invite in invitations" :key="invite.id" class="person-row">
        <view class="invite-copy">
          <text class="person-name">待使用的邀请 #{{ invite.id }}</text>
          <text class="person-role">{{ expiry(invite.expiresAt) }} 到期</text>
        </view>
        <button class="text-button" @tap="revokeInvite(invite.id)">撤销</button>
      </view>
      <text class="sharing-note">移除同伴会同时撤销所有未使用邀请，历史记账记录保留。</text>
    </view>

    <!-- 退出或解散共享账本 -->
    <view v-if="book && !book.personal" class="sharing-card danger-card">
      <template v-if="currentRole === 'OWNER'">
        <text class="sharing-title">解散共享账本</text>
        <text class="sharing-note">
          解散后将删除该账本下的所有流水与邀请，且无法恢复。建议先完成月度分账结算后再操作。
        </text>
        <button class="danger-outline-btn" @tap="dissolveBook">解散共享账本</button>
      </template>
      <template v-else>
        <text class="sharing-title">退出共享账本</text>
        <text class="sharing-note">
          退出后你将不再看到此账本，也不再参与记账；你之前记下的历史流水会保留在账本中，避免对账缺口。
        </text>
        <button class="danger-outline-btn" @tap="leaveBook">退出此共享账本</button>
      </template>
    </view>
  </view>
</template>

<script setup>
import { computed, ref } from "vue";
import { onLoad, onShareAppMessage } from "@dcloudio/uni-app";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import api from "@/api/costSharingApi.js";
import { getBookVisual } from "@/utils/icons.js";
import { LEDGER_BOOK_ICONS, setActiveLedgerBookId } from "@/utils/ledger.js";

const bookVisual = (b) => getBookVisual(b?.icon, b?.personal === true);

const bookId = ref("");
const book = ref(null);
const members = ref([]);
const invitations = ref([]);
const currentRole = ref("");
const calculators = ref([]);
const link = ref(null);
const busy = ref(false);
const savingBook = ref(false);
const error = ref("");
const iconOptions = LEDGER_BOOK_ICONS;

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
      editForm.value = {
        name: book.value.name || "",
        icon: book.value.icon || "💑",
        defaultCalculatorId: book.value.defaultCalculatorId || null,
      };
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
    error.value = e?.message || "加载账本成员失败";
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
  if (busy.value) return;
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
  if (bookId.value) refresh();
});

onShareAppMessage((event) => {
  if (event.from === "button" && link.value && Date.parse(link.value.expiresAt) > Date.now()) {
    return {
      title: `邀请你加入「${book.value?.name || "共享账本"}」一起记账`,
      path: `/pages/ledgerInvite/index?token=${encodeURIComponent(link.value.token)}`,
    };
  }
  return { title: "小脑瓜共享记账分账 · 一起轻松记账", path: "/pages/ledger/index" };
});
</script>

<style scoped lang="scss">
@import "@/styles/sharing.scss";
.book-head {
  display: flex;
  align-items: center;
  gap: 20rpx;
  margin-bottom: 24rpx;
}
.book-big-icon {
  width: 88rpx;
  height: 88rpx;
  line-height: 88rpx;
  text-align: center;
  border-radius: 24rpx;
  background: #f4f8fa;
  font-size: 46rpx;
  flex-shrink: 0;
}
.book-head-copy { flex: 1; min-width: 0; }
.book-meta { display: block; margin-top: 6rpx; font-size: 24rpx; color: #7a929d; }
.field-label {
  display: block;
  margin-top: 22rpx;
  font-size: 24rpx;
  font-weight: 600;
  color: #5b7988;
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
  background: #f3f7f9;
  border: 2rpx solid transparent;
}
.icon-chip.active {
  background: #fff0f6;
  border-color: #ff6b9d;
}
.picker-field {
  margin-top: 12rpx;
  height: 88rpx;
  padding: 0 24rpx;
  background: #f4f8f9;
  border: 1rpx solid #dce8eb;
  border-radius: 18rpx;
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: #466b7a;
  font-size: 27rpx;
}
.picker-text { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.picker-arrow { color: #7a929d; margin-left: 12rpx; }
.readonly-info {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-top: 18rpx;
  border-top: 1rpx solid #edf1f2;
  font-size: 25rpx;
}
.readonly-label { color: #7a929d; }
.readonly-value { color: #436674; font-weight: 600; }

.person-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20rpx;
  padding: 26rpx 0;
  border-bottom: 1rpx solid #edf1f2;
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
  color: #4a7d80;
  background: #e6f3f0;
  font-size: 30rpx;
  font-weight: 700;
}
.person-text { display: flex; align-items: baseline; gap: 14rpx; min-width: 0; }
.invite-copy { display: flex; flex-direction: column; gap: 4rpx; }
.person-name { font-size: 29rpx; line-height: 40rpx; color: #436674; font-weight: 600; }
.person-role { color: #8b9ea6; font-size: 23rpx; line-height: 32rpx; }
.text-button {
  flex-shrink: 0;
  padding: 10rpx 0 10rpx 20rpx;
  background: transparent;
  color: #5c8796;
  font-size: 25rpx;
  line-height: 1.5;
  margin: 0;
}
.text-button::after { border: none; }
.danger { color: #bc737c; }
.ready-invite {
  margin-top: 24rpx;
  background: #edf6f3;
  padding: 24rpx;
  border-radius: 20rpx;
  color: #4d8278;
  font-size: 25rpx;
}
.share-btn { background: linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%); }
.danger-outline-btn {
  margin-top: 12rpx;
  border-radius: 20rpx;
  background: #fff1f4;
  color: #d9486a;
  font-size: 28rpx;
  font-weight: 600;
  line-height: 84rpx;
  border: 1rpx solid #f9cdd7;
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
