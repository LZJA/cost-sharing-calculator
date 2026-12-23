<template>
  <view class="container" :class="[themeClass, { 'has-sticky-footer': !aiEntryMode }]" :style="themeStyle">
    <CustomHeader :title="calculatorId ? '编辑计算器' : (aiEntryMode ? '口述快捷新建' : '新建分账计算器')" />

    <!-- 口述快速填入分账配置卡片：从快捷入口进入时全屏专注展示；手动新建/编辑时默认折叠为一行轻提示 -->
    <view class="ai-builder-card" :class="{ compact: !aiPanelOpen }">
      <view class="ai-builder-head" @tap="toggleAiPanel">
        <view class="ai-builder-title-wrap">
          <view class="ai-builder-badge">
            <AppIcon name="sparkles" color="#ffffff" :size="24" />
            <text>快捷配置</text>
          </view>
          <text class="ai-builder-title">{{ calculatorId ? "口述微调分账规则" : "口述快速填入分账规则" }}</text>
        </view>
        <text v-if="!aiEntryMode" class="ai-builder-toggle">
          {{ aiPanelOpen ? "收起" : "语音快填" }}
          <text class="iconfont picker-arrow" :class="aiPanelOpen ? 'icon-icon-top' : 'icon-a-icon-down'"></text>
        </text>
      </view>
      <view v-if="aiPanelOpen" class="ai-builder-body">
        <text class="ai-builder-hint">直接说出参与人、费用项和分法，系统自动填入对应规则并通过校验，无需手动逐项配置。</text>
        <view class="ai-examples">
          <text
            v-for="sample in aiPromptExamples"
            :key="sample.label"
            class="ai-example-chip"
            @tap="aiPrompt = sample.prompt"
          >{{ sample.label }}</text>
        </view>
        <textarea
          v-model="aiPrompt"
          class="ai-prompt-input"
          placeholder="例如：合租水电分账，人员有李子、小谢、大头，费用有水费、电费、燃气费。李子按入住天数占比均摊，剩下的小谢和大头平分。"
          maxlength="400"
        />
        <view class="ai-action-row">
          <view
            class="ai-voice-btn"
            :class="{ recording: aiRecording, warning: aiRecording && aiRecordSeconds >= 45 }"
            @touchstart.prevent="startAiVoice"
            @touchend.prevent="stopAiVoice"
            @touchcancel.prevent="cancelAiVoice"
          >
            <AppIcon name="mic" color="#ffffff" :size="28" />
            <text>{{
              aiRecording
                ? (aiRecordSeconds >= 45 ? `即将结束，剩 ${aiRecordRemaining}s（松开解析）` : `正在听… ${aiRecordSeconds}s（松开解析）`)
                : "按住口述规则"
            }}</text>
          </view>
          <button
            class="ai-gen-btn"
            :loading="aiGenerating"
            :disabled="aiGenerating || !aiPrompt.trim()"
            @tap="generateConfigByText"
          >
            {{ aiGenerating ? "解析中…" : "一键填入" }}
          </button>
        </view>
        <text v-if="aiError" class="error">{{ aiError }}</text>

        <view v-if="aiProposal" class="ai-proposal-box">
          <view class="ai-proposal-head">
            <text class="ai-proposal-name">{{ aiProposal.avatar || "📒" }} {{ aiProposal.name }}</text>
            <text class="ai-proposal-tag">已通过校验</text>
          </view>
          <view class="ai-proposal-meta">
            <view class="ai-meta-pill">
              <AppIcon name="users" color="#5a7c9a" :size="24" />
              <text>{{ (aiProposal.config?.members || []).map((m) => m.name).join("、") }}</text>
            </view>
            <view class="ai-meta-pill">
              <AppIcon name="wallet" color="#5a7c9a" :size="24" />
              <text>{{ (aiProposal.config?.fees || []).map((f) => f.name).join("、") }}</text>
            </view>
          </view>
          <view v-if="aiProposal.samplePreview?.shares?.length" class="ai-sample-box">
            <text class="ai-sample-title">试算示意（{{ aiProposal.samplePreview.assumption }}）：</text>
            <view v-for="s in aiProposal.samplePreview.shares" :key="s.key" class="ai-sample-row">
              <text>{{ s.emoji || "👤" }} {{ s.name }}</text>
              <text class="ai-sample-val">¥{{ Number(s.amount || 0).toFixed(2) }}</text>
            </view>
          </view>
          <button class="ai-apply-btn" @tap="applyAiProposal">一键应用到配置并确认试算 →</button>
          <text class="ai-inline-disclaimer">请试算核对各项规则无误后再保存</text>
        </view>
        <view v-if="aiEntryMode" class="switch-manual-row" @tap="switchToManualMode">
          <text class="switch-manual-link">想自己逐步配置？切换到手动新建 →</text>
        </view>
      </view>
    </view>

    <!-- 三步进度条 -->
    <view v-if="!aiEntryMode" class="setup-progress">
      <view
        v-for="(title, index) in wizardTitles"
        :key="title"
        class="progress-item"
        :class="{ active: wizardStep === index, done: wizardStep > index }"
        @tap="goWizardStep(index)"
      >
        <view class="progress-step-core">
          <text class="progress-number">{{ wizardStep > index ? "✓" : index + 1 }}</text>
          <text class="progress-label">{{ title }}</text>
        </view>
        <view v-if="index < wizardTitles.length - 1" class="progress-line" :class="{ filled: wizardStep > index }"></view>
      </view>
    </view>

    <!-- 主配置内容区 -->
    <view v-if="!aiEntryMode" class="wizard-content">
      <!-- ==================== STEP 1: 基本信息 ==================== -->
      <view v-show="wizardStep === 0">
        <!-- 实时卡片预览 -->
        <view class="live-preview-card">
          <view class="live-preview-avatar">{{ form.avatar || "📒" }}</view>
          <view class="live-preview-copy">
            <text class="live-preview-name">{{ form.name.trim() || "未命名分账计算器" }}</text>
            <text class="live-preview-desc">{{ form.description.trim() || "创建后每次只需填入金额，自动算出每人应付" }}</text>
            <view class="live-preview-pills">
              <text class="live-pill">{{ form.config.members.length }} 位参与人</text>
              <text class="live-pill">{{ form.config.fees.length }} 项费用</text>
              <text class="live-pill">{{ form.config.rules.length }} 套方案</text>
            </view>
          </view>
        </view>

        <!-- 新建时提供一键套用场景模板 -->
        <view v-if="!calculatorId" class="surface-card">
          <view class="card-section-head">
            <text class="card-section-title">常用场景一键套用</text>
            <text class="card-section-sub">选一个模板快速起步，随时可改</text>
          </view>
          <view class="template-grid">
            <view
              v-for="tpl in calculatorTemplates"
              :key="tpl.id"
              class="template-card"
              :class="{ selected: activeTemplateId === tpl.id }"
              @tap="applySceneTemplate(tpl.id)"
            >
              <view class="template-top">
                <text class="template-emoji">{{ tpl.avatar }}</text>
                <text class="template-badge">{{ activeTemplateId === tpl.id ? "已套用 ✓" : tpl.badge }}</text>
              </view>
              <text class="template-name">{{ tpl.name }}</text>
              <text class="template-desc">{{ tpl.description }}</text>
            </view>
          </view>
        </view>

        <!-- 基本信息表单 -->
        <view class="surface-card">
          <view class="card-section-head">
            <text class="card-section-title">基本信息</text>
            <text class="card-section-sub">给计算器起个好辨认的名字和图标</text>
          </view>

          <view class="form-group">
            <view class="label-row">
              <text class="label">计算器名称 <text class="required-dot">*</text></text>
              <text class="char-count">{{ (form.name || "").length }}/30</text>
            </view>
            <input
              v-model="form.name"
              maxlength="30"
              class="input"
              placeholder="例如：合租水电、周末出游、两人小家"
            />
          </view>

          <view class="form-group">
            <view class="label-row">
              <text class="label">一句话说明（选填）</text>
              <text class="char-count">{{ (form.description || "").length }}/60</text>
            </view>
            <input
              v-model="form.description"
              maxlength="60"
              class="input"
              placeholder="例如：每月水电燃气按天数分摊"
            />
          </view>

          <view class="form-group last-group">
            <view class="label-row">
              <text class="label">选择图标</text>
              <text class="subtle-inline" @tap="customAvatarOpen = !customAvatarOpen">
                {{ customAvatarOpen ? "收起自定义" : "自定义 Emoji" }}
              </text>
            </view>
            <view class="avatar-picker-grid">
              <view
                v-for="emoji in calculatorAvatars"
                :key="emoji"
                class="avatar-chip"
                :class="{ active: form.avatar === emoji }"
                @tap="form.avatar = emoji"
              >
                <text>{{ emoji }}</text>
              </view>
            </view>
            <input
              v-if="customAvatarOpen"
              v-model="form.avatar"
              maxlength="4"
              class="input custom-emoji-input"
              placeholder="输入任意 Emoji，如 🏖️"
            />
          </view>
        </view>

        <text v-if="calculatorId" class="delete-calculator" @tap="removeCalculator">删除这个计算器</text>
      </view>

      <!-- ==================== STEP 2: 费用和人员 ==================== -->
      <view v-show="wizardStep === 1">
        <!-- 参与人员卡片 -->
        <view class="surface-card">
          <view class="card-section-head">
            <view class="head-with-badge">
              <text class="card-section-title">参与人员</text>
              <text class="count-badge">{{ form.config.members.length }} 人</text>
            </view>
            <text class="card-section-sub">点击头像可换图标；改名不影响历史账单</text>
          </view>

          <view v-for="(member, index) in form.config.members" :key="member.key" class="entity-block">
            <view class="member-row">
              <view
                class="emoji-trigger"
                :class="{ open: activeEmojiTarget === `member:${index}` }"
                @tap="toggleEmojiPicker(`member:${index}`)"
              >
                <text>{{ member.emoji || "👤" }}</text>
              </view>
              <input
                v-model="member.name"
                maxlength="20"
                class="input"
                :placeholder="`输入第 ${index + 1} 位成员名字`"
              />
              <view
                class="icon-remove-btn"
                :class="{ disabled: form.config.members.length <= 2 }"
                @tap="removeMember(index)"
              >
                <text>删除</text>
              </view>
            </view>
            <view v-if="activeEmojiTarget === `member:${index}`" class="inline-emoji-tray">
              <text
                v-for="ic in memberEmojis"
                :key="ic"
                class="tray-emoji"
                :class="{ active: member.emoji === ic }"
                @tap="pickEntityEmoji(member, ic)"
              >{{ ic }}</text>
            </view>
          </view>

          <button class="btn btn-secondary small add-entity-btn" @tap="addMember">＋ 添加参与人员</button>
        </view>

        <!-- 费用项卡片 -->
        <view class="surface-card">
          <view class="card-section-head">
            <view class="head-with-badge">
              <text class="card-section-title">费用项</text>
              <text class="count-badge teal">{{ form.config.fees.length }} 项</text>
            </view>
            <text class="card-section-sub">定义需要分摊的费用名称，记账时再填金额</text>
          </view>

          <!-- 常见费用一键添加胶囊 -->
          <view class="quick-presets-wrap">
            <text class="quick-presets-label">快捷添加：</text>
            <view class="quick-presets-list">
              <view
                v-for="item in quickFeePresets"
                :key="item.name"
                class="quick-fee-chip"
                :class="{ added: hasFeeNamed(item.name) }"
                @tap="addQuickFee(item)"
              >
                <text>{{ item.emoji }} {{ item.name }}</text>
                <text class="quick-fee-mark">{{ hasFeeNamed(item.name) ? "✓" : "+" }}</text>
              </view>
            </view>
          </view>

          <view v-for="(fee, index) in form.config.fees" :key="fee.key" class="entity-block">
            <view class="member-row">
              <view
                class="emoji-trigger fee"
                :class="{ open: activeEmojiTarget === `fee:${index}` }"
                @tap="toggleEmojiPicker(`fee:${index}`)"
              >
                <text>{{ fee.emoji || "💰" }}</text>
              </view>
              <input
                v-model="fee.name"
                maxlength="20"
                class="input"
                :placeholder="`输入第 ${index + 1} 项费用名称`"
              />
              <view
                class="icon-remove-btn"
                :class="{ disabled: form.config.fees.length <= 1 || isFeeReferenced(fee.key) }"
                @tap="removeFee(index)"
              >
                <text>{{ isFeeReferenced(fee.key) ? "已引用" : "删除" }}</text>
              </view>
            </view>
            <view v-if="activeEmojiTarget === `fee:${index}`" class="inline-emoji-tray">
              <text
                v-for="ic in feeEmojis"
                :key="ic"
                class="tray-emoji"
                :class="{ active: fee.emoji === ic }"
                @tap="pickEntityEmoji(fee, ic)"
              >{{ ic }}</text>
            </view>
          </view>

          <button class="btn btn-secondary small add-entity-btn" @tap="addFee">＋ 添加自定义费用项</button>
        </view>
      </view>

      <!-- ==================== STEP 3: 分配方式 & 试算验证 ==================== -->
      <view v-show="wizardStep === 2">
        <!-- 概览摘要 + 天数设置折叠栏 -->
        <view class="surface-card compact-card">
          <view class="setup-summary">
            <view class="summary-chips">
              <text class="summary-chip">{{ form.config.members.length }} 位参与人</text>
              <text class="summary-chip teal">{{ form.config.fees.length }} 项费用</text>
              <text v-if="form.config.useStayDays" class="summary-chip pink">已启用天数折算</text>
              <text v-if="form.config.useMemberDays" class="summary-chip pink">已启用每人天数</text>
            </view>
            <text class="subtle-link-inline" @tap="goWizardStep(1)">修改人员/费用 ›</text>
          </view>

          <view class="optional-settings">
            <view class="optional-heading" @tap="daySettingsOpen = !daySettingsOpen">
              <text>天数折算与字段名称设置</text>
              <text class="optional-toggle">
                {{ daySettingsOpen ? "收起" : (form.config.useStayDays ? "自定义名称" : "未开启") }}
                <text class="iconfont picker-arrow" :class="daySettingsOpen ? 'icon-icon-top' : 'icon-a-icon-down'"></text>
              </text>
            </view>
            <view v-show="daySettingsOpen" class="optional-body">
              <view class="form-group switch-row">
                <text class="label">启用天数比例输入</text>
                <AppSwitch :checked="form.config.useStayDays" @change="onStayDaysChange" />
              </view>
              <view v-if="form.config.useStayDays">
                <text class="hint">记账时可输入总天数和参与天数，按天数占比折算承担金额。</text>
                <view class="day-label-grid">
                  <view class="form-group">
                    <text class="field-label">总天数字段名</text>
                    <input v-model="form.config.dayLabels.total" class="input" placeholder="周期总天数" />
                  </view>
                  <view class="form-group">
                    <text class="field-label">参与天数字段名</text>
                    <input v-model="form.config.dayLabels.counted" class="input" placeholder="入住天数" />
                  </view>
                </view>
              </view>
            </view>
          </view>
        </view>

        <!-- 多套方案切换 Tab 栏 -->
        <view class="rule-tabs-bar">
          <scroll-view
            class="rule-tabs-scroll"
            scroll-x
            scroll-with-animation
            :scroll-left="ruleTabsScrollLeft"
            :show-scrollbar="false"
            @scroll="onRuleTabsScroll"
          >
            <view class="rule-tabs-inner">
              <view
                v-for="(r, rIdx) in form.config.rules"
                :key="rIdx"
                :id="'rule-tab-' + rIdx"
                class="rule-tab-pill"
                :class="{ active: activeRuleIndex === rIdx }"
                @tap="selectActiveRule(rIdx)"
              >
                <text>{{ r.name?.trim() || `方案 ${rIdx + 1}` }}</text>
              </view>
              <view class="rule-tab-add" @tap="addRuleAndFocus">
                <text>＋ 多套方案</text>
              </view>
            </view>
          </scroll-view>
        </view>

        <!-- 当前激活的分配方案卡片 -->
        <view v-if="activeRule" class="surface-card rule-main-card">
          <view v-if="form.config.rules.length > 1 || detailed(activeRule)" class="rule-name-box">
            <view class="rule-heading">
              <text class="field-label">方案名称</text>
              <text v-if="form.config.rules.length > 1" class="remove" @tap="removeRule(activeRuleIndex)">删除此方案</text>
            </view>
            <input v-model="activeRule.name" class="input" placeholder="例如：日常分摊、周末方案、特殊分账" />
          </view>

          <text class="field-label">选择分摊方式</text>
          <view class="preset-grid">
            <view
              v-for="preset in allocationPresets"
              :key="preset.value"
              class="preset-card"
              :class="{ selected: rulePreset(activeRule) === preset.value }"
              @tap="choosePreset(activeRule, preset.value)"
            >
              <view class="preset-card-top">
                <view class="preset-icon-box" :class="{ selected: rulePreset(activeRule) === preset.value }">
                  <AppIcon :name="preset.icon" :color="rulePreset(activeRule) === preset.value ? '#ff6b9d' : '#5a7c9a'" :size="32" />
                </view>
                <text v-if="rulePreset(activeRule) === preset.value" class="preset-check">✓</text>
              </view>
              <text class="choice-title">{{ preset.label }}</text>
              <text class="choice-desc">{{ preset.description }}</text>
            </view>
          </view>

          <!-- 分摊步骤列表 -->
          <view v-for="(step, stepIndex) in activeRule.steps" :key="stepIndex" class="step-card">
            <view class="step-heading">
              <view class="step-number">{{ stepIndex + 1 }}</view>
              <picker
                v-if="detailed(activeRule)"
                class="step-action"
                mode="selector"
                :range="stepTypeLabels"
                :value="step.type === 'transfer' ? 1 : 0"
                @change="(e) => changeStepType(step, e.detail.value)"
              >
                <view class="step-title">
                  {{ step.type === "transfer" ? "替某人分担费用" : "分配一笔费用" }}
                  <text class="iconfont icon-a-icon-down picker-arrow"></text>
                </view>
              </picker>
              <text v-else class="step-title step-action">
                {{ rulePreset(activeRule) === "days" ? (stepIndex === 0 ? "第 1 步：先按天数折算" : "第 2 步：再分剩余费用") : "分配全部费用" }}
              </text>
              <text v-if="detailed(activeRule) && activeRule.steps.length > 1" class="remove" @tap="activeRule.steps.splice(stepIndex, 1)">删除</text>
            </view>

            <!-- 分配一笔费用 -->
            <template v-if="step.type === 'share'">
              <view v-if="detailed(activeRule)">
                <view class="fee-selection-heading">
                  <text class="field-label">要分哪些费用？<text class="multi-select-label">可多选</text></text>
                  <text v-if="stepSources(activeRule, stepIndex).length" class="subtle-link-inline" @tap="selectAllSources(activeRule, stepIndex)">全选待分配</text>
                </view>
                <view class="fee-source-options">
                  <view
                    v-for="source in stepSources(activeRule, stepIndex)"
                    :key="source.value"
                    class="fee-source-option"
                    :class="{ active: isFeeSelected(step, source.value) }"
                    @tap="toggleFeeSource(activeRule, stepIndex, source.value)"
                  >
                    <text class="fee-source-check">{{ isFeeSelected(step, source.value) ? "✓" : "＋" }}</text>
                    <text class="fee-source-label">{{ source.emoji || "💰" }} {{ source.label }}</text>
                  </view>
                  <view
                    v-for="source in invalidSelectedSources(activeRule, stepIndex)"
                    :key="source"
                    class="fee-source-option unavailable"
                    @tap="toggleFeeSource(activeRule, stepIndex, source)"
                  >
                    <text>× {{ sourceLabel(source) }}（点此移除）</text>
                  </view>
                </view>
                <text v-if="validSourceSelection(activeRule, stepIndex)" class="mode-explanation">
                  {{ selectedFeesText(activeRule, stepIndex) }}，合并后按下方规则分配。
                </text>
                <text v-else class="error">请至少选择一项可用费用。已在前面分配的费用不能重复选择。</text>

                <text class="field-label spaced">这一步分多少？</text>
                <view class="choice-grid">
                  <view class="choice-card" :class="{ selected: !step.partial }" @tap="changeScope(step, false)">
                    <text class="choice-title">全部分完</text>
                    <text class="choice-desc">本笔费用不留到下一步</text>
                  </view>
                  <view class="choice-card" :class="{ selected: !!step.partial }" @tap="changeScope(step, true)">
                    <text class="choice-title">先分出一部分</text>
                    <text class="choice-desc">剩余金额在后续步骤分配</text>
                  </view>
                </view>

                <text class="field-label spaced">怎么分？</text>
                <view class="choice-grid">
                  <template v-if="!step.partial">
                    <view class="choice-card" :class="{ selected: allocationMode(step) === 'equal' }" @tap="changeMode(activeRule, stepIndex, 'equal')">
                      <text class="choice-title">平均分</text>
                      <text class="choice-desc">每人相同，无需填数字</text>
                    </view>
                    <view class="choice-card" :class="{ selected: allocationMode(step) === 'ratio' }" @tap="changeMode(activeRule, stepIndex, 'ratio')">
                      <text class="choice-title">按份数分</text>
                      <text class="choice-desc">如 1 份 : 2 份</text>
                    </view>
                    <view class="choice-card" :class="{ selected: allocationMode(step) === 'memberDays' }" @tap="changeMode(activeRule, stepIndex, 'memberDays')">
                      <text class="choice-title">按每人天数</text>
                      <text class="choice-desc">按各自入住天数加权分</text>
                    </view>
                  </template>
                  <template v-else>
                    <view class="choice-card" :class="{ selected: allocationMode(step) === 'percent' }" @tap="changeMode(activeRule, stepIndex, 'percent')">
                      <text class="choice-title">按百分比分</text>
                      <text class="choice-desc">直接填 20%、50%</text>
                    </view>
                    <view class="choice-card" :class="{ selected: allocationMode(step) === 'days' }" @tap="changeMode(activeRule, stepIndex, 'days')">
                      <text class="choice-title">按天数折算</text>
                      <text class="choice-desc">单人按参与天数折算</text>
                    </view>
                    <view class="choice-card" :class="{ selected: allocationMode(step) === 'fixed' }" @tap="changeMode(activeRule, stepIndex, 'fixed')">
                      <text class="choice-title">先扣固定金额</text>
                      <text class="choice-desc">如先固定出 ¥200，余款再分</text>
                    </view>
                  </template>
                </view>
              </view>

              <view v-if="rulePreset(activeRule) === 'days' && stepIndex === 1">
                <text class="field-label">剩余费用怎么分？</text>
                <view class="choice-grid">
                  <view class="choice-card" :class="{ selected: allocationMode(step) === 'equal' }" @tap="changeMode(activeRule, stepIndex, 'equal')">
                    <text class="choice-title">平均分</text>
                    <text class="choice-desc">剩余费用每人一样多</text>
                  </view>
                  <view class="choice-card" :class="{ selected: allocationMode(step) === 'ratio' }" @tap="changeMode(activeRule, stepIndex, 'ratio')">
                    <text class="choice-title">按份数分</text>
                    <text class="choice-desc">例如 1 份 : 2 份</text>
                  </view>
                </view>
              </view>

              <text class="mode-explanation">{{ modeExplanation(step) }}</text>
            </template>

            <!-- 替某人分担费用 -->
            <template v-else>
              <text class="field-label">替谁分担？</text>
              <picker
                mode="selector"
                :range="memberNames"
                :value="memberIndex(step.from)"
                @change="(e) => changeTransferFrom(step, form.config.members[Number(e.detail.value)].key)"
              >
                <view class="picker">
                  <text class="picker-label">{{ memberName(step.from) }}</text>
                  <text class="iconfont icon-a-icon-down picker-arrow"></text>
                </view>
              </picker>

              <text class="field-label spaced">替对方承担已分配金额的多少？</text>
              <view class="transfer-input-row">
                <view class="number-box transfer-percent">
                  <input
                    :value="percentageValue(step, 'ratio')"
                    type="digit"
                    class="number-input"
                    placeholder="50"
                    @input="(e) => setPercentage(step, 'ratio', e.detail.value)"
                  />
                  <text class="number-unit">%</text>
                </view>
                <view class="quick-pct-chips">
                  <text
                    v-for="pct in [25, 50, 75, 100]"
                    :key="pct"
                    class="quick-pct-chip"
                    :class="{ active: Number(percentageValue(step, 'ratio')) === pct }"
                    @tap="setPercentage(step, 'ratio', String(pct))"
                  >{{ pct }}%</text>
                </view>
              </view>
              <text class="mode-explanation">填 50% 表示替对方承担一半，对方自己的金额会相应减少一半。</text>

              <text class="field-label spaced">这部分由其他人怎么分担？</text>
              <view class="choice-grid">
                <view class="choice-card" :class="{ selected: allocationMode(step) === 'equal' }" @tap="changeMode(activeRule, stepIndex, 'equal')">
                  <text class="choice-title">平均分担</text>
                  <text class="choice-desc">每人承担一样多</text>
                </view>
                <view class="choice-card" :class="{ selected: allocationMode(step) === 'ratio' }" @tap="changeMode(activeRule, stepIndex, 'ratio')">
                  <text class="choice-title">按份数分担</text>
                  <text class="choice-desc">例如 1 份 : 2 份</text>
                </view>
              </view>
            </template>

            <!-- 参与人选择 -->
            <view v-if="rulePreset(activeRule) === 'days' && stepIndex === 0" class="day-person-select">
              <text class="field-label">谁按天数计算？</text>
              <picker
                mode="selector"
                :range="memberNames"
                :value="memberIndex(step.shares[0]?.member)"
                @change="(e) => changeDayPerson(activeRule, form.config.members[Number(e.detail.value)].key)"
              >
                <view class="picker">
                  <text class="picker-label">{{ memberName(step.shares[0]?.member) }}</text>
                  <text class="iconfont icon-a-icon-down picker-arrow"></text>
                </view>
              </picker>
            </view>
            <view v-else>
              <view class="participants-heading">
                <text class="field-label">{{ step.type === "transfer" ? "谁来承担这部分？" : "谁参与这一步？" }}</text>
                <view class="participants-actions">
                  <text class="selected-count">已选 {{ allocationRows(step).length }}/{{ selectableMembers(step).length }} 人</text>
                  <text
                    v-if="allocationRows(step).length < selectableMembers(step).length"
                    class="subtle-link-inline"
                    @tap="selectAllParticipants(step)"
                  >全选</text>
                </view>
              </view>
              <view class="person-chips">
                <view
                  v-for="member in selectableMembers(step)"
                  :key="member.key"
                  class="person-chip"
                  :class="{ active: isParticipant(step, member.key) }"
                  @tap="toggleParticipant(step, member.key)"
                >
                  <text class="person-check">{{ isParticipant(step, member.key) ? "✓" : "＋" }}</text>
                  <text>{{ member.emoji || "👤" }} {{ memberName(member.key) }}</text>
                </view>
              </view>
            </view>

            <!-- 百分比模式实时分配进度条 + 一键均分 -->
            <view v-if="allocationMode(step) === 'percent'" class="percent-progress-box">
              <view class="percent-progress-head">
                <text class="percent-progress-label" :class="{ over: stepPercentTotal(step) > 100, exact: stepPercentTotal(step) === 100 }">
                  已分配 {{ stepPercentTotal(step) }}% / 100%
                </text>
                <text class="subtle-link-inline" @tap="equalizeStepPercent(step)">一键均分</text>
              </view>
              <view class="percent-bar-track">
                <view
                  class="percent-bar-fill"
                  :class="{ over: stepPercentTotal(step) > 100, exact: stepPercentTotal(step) === 100 }"
                  :style="{ width: Math.min(100, Math.max(0, stepPercentTotal(step))) + '%' }"
                ></view>
              </view>
            </view>

            <!-- 逐人权重/百分比/天数配置 -->
            <view v-for="share in allocationRows(step)" :key="share.member" class="allocation-person">
              <view v-if="!(rulePreset(activeRule) === 'days' && stepIndex === 0)" class="allocation-person-header">
                <text class="allocation-name">{{ memberEmoji(share.member) }} {{ memberName(share.member) }}</text>
                <text v-if="allocationMode(step) === 'equal'" class="share-percent">平均承担 {{ fractionText(step, share) }}%</text>
                <text
                  v-else-if="allocationMode(step) === 'percent' && stepPercentTotal(step) !== 100"
                  class="fill-remain-btn"
                  @tap="fillRowRemainingPercent(step, share)"
                >补足剩余</text>
              </view>

              <!-- 份数模式：带 - / + 步进按钮 -->
              <view v-if="allocationMode(step) === 'ratio' || allocationMode(step) === 'custom'" class="allocation-field">
                <view class="allocation-copy">
                  <text class="field-label">承担份数</text>
                  <text class="field-tip">份数越多，承担越多</text>
                </view>
                <view class="stepper-box">
                  <view class="stepper-btn" @tap="stepShareWeight(share, -1)">−</view>
                  <input v-model.number="share.weight" type="digit" class="stepper-input" placeholder="1" />
                  <text class="stepper-unit">份</text>
                  <view class="stepper-btn plus" @tap="stepShareWeight(share, 1)">＋</view>
                </view>
              </view>

              <!-- 百分比模式 -->
              <view v-if="allocationMode(step) === 'percent'" class="allocation-field">
                <view class="allocation-copy">
                  <text class="field-label">占比</text>
                  <text class="field-tip">直接填百分数，如 50</text>
                </view>
                <view class="number-box">
                  <input
                    :value="percentageValue(share, 'weight')"
                    type="digit"
                    class="number-input"
                    placeholder="50"
                    @input="(e) => setPercentage(share, 'weight', e.detail.value)"
                  />
                  <text class="number-unit">%</text>
                </view>
              </view>

              <!-- 固定金额先扣模式 -->
              <view v-if="allocationMode(step) === 'fixed'" class="allocation-field">
                <view class="allocation-copy">
                  <text class="field-label">优先固定承担</text>
                  <text class="field-tip">账单低于该金额时按实际封顶，剩余金额在下一步分</text>
                </view>
                <view class="number-box">
                  <text class="number-unit">¥</text>
                  <input v-model.number="share.weight" type="digit" class="number-input" placeholder="200" />
                </view>
              </view>

              <!-- 按每人各自天数模式 -->
              <view v-if="allocationMode(step) === 'memberDays'" class="allocation-field">
                <view class="allocation-copy">
                  <text class="field-label">按本人入住天数加权</text>
                  <text class="field-tip">记账时可分别为每位成员填实际入住天数</text>
                </view>
              </view>

              <!-- 天数折算模式 -->
              <template v-if="allocationMode(step) === 'days' || allocationMode(step) === 'custom'">
                <text class="field-label">承担金额怎么算？</text>
                <picker
                  mode="selector"
                  :range="basisLabels(step)"
                  :value="basisChoice(step, share)"
                  @change="(e) => changeBasis(step, share, Number(e.detail.value))"
                >
                  <view class="picker">
                    <text class="picker-label">{{ basisLabels(step)[basisChoice(step, share)] }}</text>
                    <text class="iconfont icon-a-icon-down picker-arrow"></text>
                  </view>
                </picker>
                <text class="field-tip day-formula">{{ dayFormula(share) }}</text>
                <template v-if="allocationMode(step) === 'days'">
                  <view v-if="showMultiplier(share)" class="allocation-field">
                    <text class="field-label">上述结果再乘以</text>
                    <view class="number-box">
                      <input v-model.number="share.weight" type="digit" class="number-input" placeholder="1" />
                      <text class="number-unit">倍</text>
                    </view>
                  </view>
                  <text v-else class="subtle-link" @tap="expandMultiplier(share)">需要调整倍数？</text>
                </template>
              </template>

              <text class="allocation-example">{{ personExample(step, share) }}</text>
            </view>

            <view class="allocation-summary" :class="{ invalid: stepError(step) }">
              <text class="summary-title">{{ allocationSummary(step) }}</text>
              <text v-if="stepError(step)" class="error">{{ stepError(step) }}</text>
              <text v-else class="summary-note">
                {{ step.type === "transfer" ? transferExplanation(step) : "以上按本笔费用 100 元实时示意，尾差以试算结果为准。" }}
              </text>
            </view>

            <view v-if="step.type === 'share' && step.partial && needsRemainder(step)" class="remainder-tip">
              <text v-if="remainderStepIndex(activeRule, stepIndex) >= 0">
                剩余费用已安排在第 {{ remainderStepIndex(activeRule, stepIndex) + 1 }} 步，可在下方继续调整。
              </text>
              <template v-else>
                <text>这一步还有剩余费用，需要安排由谁承担。</text>
                <button class="remainder-button" @tap="addRemainderStep(activeRule, stepIndex)">＋ 一键安排剩余费用</button>
              </template>
            </view>
          </view>

          <button v-if="detailed(activeRule)" class="add-step-button" @tap="addStep(activeRule)">＋ 添加下一步骤</button>

          <!-- 方案费用完整度状态条 -->
          <view class="completeness-bar" :class="{ complete: activeRuleStatus.complete }">
            <text v-if="activeRuleStatus.complete" class="completeness-text">✓ 当前方案所有费用项均已分配完毕</text>
            <view v-else class="completeness-warn-row">
              <text class="completeness-text">待分配：{{ activeRuleStatus.pendingLabels.join("、") }}</text>
              <text v-if="detailed(activeRule)" class="completeness-action" @tap="addStep(activeRule)">去安排 ›</text>
            </view>
          </view>
        </view>

        <!-- 试算验证卡片 -->
        <view class="surface-card preview-card">
          <view class="card-section-head preview-head-row">
            <view>
              <text class="card-section-title">试算验证</text>
              <text class="card-section-sub">仅验证分法，不会生成正式账单</text>
            </view>
            <view class="quick-trial-pill" @tap="fillSampleAndPreview">填 100 元快算</view>
          </view>

          <view v-if="form.config.rules.length > 1" class="form-group">
            <picker mode="selector" :range="ruleNames" :value="previewRuleIndex" @change="onPreviewRuleChange">
              <view class="picker">
                <text class="picker-label">试算方案：{{ ruleNames[previewRuleIndex] || "请选择" }}</text>
                <text class="iconfont icon-a-icon-down picker-arrow"></text>
              </view>
            </picker>
          </view>

          <view class="preview-inputs-grid">
            <view v-for="fee in form.config.fees" :key="fee.key" class="preview-fee-item">
              <text class="preview-fee-label">{{ fee.emoji || "💰" }} {{ fee.name || "未命名费用" }}</text>
              <view class="preview-money-box">
                <text class="preview-currency">¥</text>
                <input v-model="preview.fees[fee.key]" type="digit" class="preview-money-input" placeholder="0.00" />
              </view>
            </view>
          </view>

          <view v-if="form.config.useStayDays" class="day-label-grid">
            <view class="form-group">
              <text class="field-label">{{ dayLabels.total }}</text>
              <input v-model.number="preview.totalDays" type="number" class="input" placeholder="30" />
            </view>
            <view class="form-group">
              <text class="field-label">{{ dayLabels.counted }}</text>
              <input v-model.number="preview.ownerDays" type="number" class="input" placeholder="15" />
            </view>
          </view>

          <view v-if="form.config.useMemberDays" class="preview-inputs-grid">
            <view v-for="member in form.config.members" :key="member.key" class="preview-fee-item">
              <text class="preview-fee-label">{{ member.emoji || "👤" }} {{ member.name || "成员" }}（天数）</text>
              <view class="preview-money-box">
                <input v-model.number="preview.memberDays[member.key]" type="number" class="preview-money-input" placeholder="30" />
                <text class="preview-currency">天</text>
              </view>
            </view>
          </view>

          <button class="btn trial-button" :loading="previewLoading" :disabled="previewLoading" @tap="runPreview">
            {{ previewLoading ? "正在试算…" : "试算分摊金额" }}
          </button>
          <text v-if="previewError" class="error">{{ previewError }}</text>

          <view v-if="previewResult.length" class="preview-result-box">
            <view class="preview-summary">
              <text>试算结果 · 不会记账</text>
              <text class="preview-total-val">合计 ¥{{ previewResultTotal.toFixed(2) }}</text>
            </view>
            <view v-for="share in previewResult" :key="share.key" class="result-bar-row">
              <view class="result-bar-top">
                <text class="result-label">{{ share.emoji || "👤" }} {{ share.name }}</text>
                <text class="result-value">
                  ¥{{ share.amount.toFixed(2) }}
                  <text class="result-pct">({{ previewSharePct(share.amount) }}%)</text>
                </text>
              </view>
              <view class="result-track">
                <view class="result-fill" :style="{ width: Math.max(3, previewSharePct(share.amount)) + '%' }"></view>
              </view>
            </view>
          </view>
        </view>

        <text v-if="formError" class="error form-error">{{ formError }}</text>
      </view>
    </view>

    <!-- 固定吸底向导操作栏 -->
    <view v-if="!aiEntryMode" class="sticky-wizard-footer">
      <button v-if="wizardStep > 0" class="back-step-button" @tap="goWizardStep(wizardStep - 1)">上一步</button>
      <button
        v-if="wizardStep === 2"
        class="btn btn-primary save-calculator-button"
        :loading="saving"
        :disabled="saving"
        @tap="save"
      >{{ saving ? "正在保存…" : (calculatorId ? "保存修改" : "保存计算器") }}</button>
      <button v-else class="btn btn-primary" @tap="goWizardStep(wizardStep + 1)">
        {{ wizardStep === 0 ? "下一步：费用和人员 →" : "下一步：分配方式 →" }}
      </button>
    </view>

    <!-- 口述规则录音悬浮指示层（置顶显示，避免手指遮挡状态） -->
    <view v-if="aiRecording" class="recording-overlay">
      <view class="recording-box">
        <view class="recording-mic-circle" :class="{ warning: aiRecordSeconds >= 45 }">
          <AppIcon name="mic" color="#ffffff" :size="56" />
        </view>
        <text class="recording-title">正在聆听规则 {{ aiRecordSeconds }}s</text>
        <text v-if="aiRecordSeconds >= 45" class="recording-countdown">即将到达 60s 上限，剩余 {{ aiRecordRemaining }}s</text>
        <text v-else class="recording-hint">例如：「合租水电，李子按入住天数，剩下小谢和大头平分」</text>
        <view class="recording-actions">
          <view class="rec-cancel" @tap="cancelAiVoice">取消</view>
          <view class="rec-done" @tap="stopAiVoice">说完了</view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref, watch } from "vue";
import { onLoad, onShow } from "@dcloudio/uni-app";
import CustomHeader from "@/components/CustomHeader/CustomHeader.vue";
import { useAppTheme } from "@/utils/theme.js";
import { useScrollCenter } from "@/utils/scrollCenter.js";

const { themeClass, themeStyle, syncChrome } = useAppTheme();
const {
  scrollLeft: ruleTabsScrollLeft,
  onScroll: onRuleTabsScroll,
  centerById: centerRuleTab,
} = useScrollCenter(".rule-tabs-scroll");
onShow(() => { syncChrome(false); });
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import AppSwitch from "@/components/AppSwitch/AppSwitch.vue";
import api from "@/api/costSharingApi.js";
import {
  allocationMode,
  allocationRows,
  setAllocationMode,
  sampleFraction,
  percentText,
  parsePercentage,
  nextFeeSource,
  selectedFeeSources,
  sourceGroupKey,
  setFeeSources,
  expandedFeeSources,
  stepSourceOptions,
  DAY_BASIS,
  DAY_PER_MEMBER,
  MEMBER_DAYS_BASIS,
  FIXED_AMOUNT_BASIS,
  CALCULATOR_AVATARS,
  MEMBER_EMOJIS,
  FEE_EMOJIS,
  QUICK_FEE_PRESETS,
  CALCULATOR_TEMPLATES,
  buildTemplateDraft,
  equalizePercentShares,
  fillRemainingPercent,
  stepAllocationPercentTotal,
  ruleFeeAllocationStatus,
} from "@/subpackages/manage/utils/ruleEditor.js";
import {
  createMemberKey,
  createFeeKey,
  emptyCalculatorConfig,
  getFeeDefinitions,
  getFeeSources,
  getFeeAmounts,
  getDayLabels,
} from "@/utils/formula.js";
import { createVoiceRecorder } from "@/utils/voiceRecorder.js";

const calculatorId = ref(null);
const form = ref({
  name: "",
  description: "",
  avatar: "📒",
  background: "",
  enableBackground: true,
  config: emptyCalculatorConfig(),
});

const wizardStep = ref(0);
const formError = ref("");
const saving = ref(false);
const wizardTitles = ["基本信息", "费用和人员", "分配方式"];
const daySettingsOpen = ref(false);
const multiplePlansOpen = ref(false);
const activeRuleIndex = ref(0);
const activeTemplateId = ref("");
const customAvatarOpen = ref(false);
const activeEmojiTarget = ref("");
const presetOverrides = ref(new Map());

const calculatorAvatars = CALCULATOR_AVATARS;
const memberEmojis = MEMBER_EMOJIS;
const feeEmojis = FEE_EMOJIS;
const quickFeePresets = QUICK_FEE_PRESETS;
const calculatorTemplates = CALCULATOR_TEMPLATES;

const allocationPresets = [
  { value: "equal", icon: "scale", label: "大家平均分", description: "选好参与人，每个人一样多" },
  { value: "ratio", icon: "chart-bar", label: "按份数分", description: "如 1 份和 2 份，按 1:2 分摊" },
  { value: "days", icon: "calendar", label: "单人按天，余款再分", description: "一人按天数算，其他人分余款" },
  { value: "memberDays", icon: "users", label: "每人各自天数", description: "按各自实际入住天数加权分" },
  { value: "custom", icon: "sliders", label: "自定义安排", description: "按项设、先扣定额或替人分担" },
];

const activeRule = computed(() => {
  const rules = form.value.config.rules || [];
  if (!rules.length) return null;
  const idx = Math.min(Math.max(0, activeRuleIndex.value), rules.length - 1);
  return rules[idx];
});

const activeRuleStatus = computed(() =>
  activeRule.value
    ? ruleFeeAllocationStatus(activeRule.value, form.value.config.fees)
    : { complete: true, pendingOptions: [], pendingLabels: [] }
);

const selectActiveRule = (idx) => {
  activeRuleIndex.value = idx;
  previewRuleIndex.value = idx;
  centerRuleTab(`rule-tab-${idx}`);
};

const applySceneTemplate = (templateId) => {
  const draft = buildTemplateDraft(templateId, createMemberKey, createFeeKey);
  if (!draft) return;
  const commit = () => {
    presetOverrides.value = new Map();
    form.value = {
      ...form.value,
      name: draft.name,
      description: draft.description,
      avatar: draft.avatar,
      config: draft.config,
    };
    activeTemplateId.value = templateId;
    activeRuleIndex.value = 0;
    previewRuleIndex.value = 0;
    const sampleFees = {};
    draft.config.fees.forEach((f) => { sampleFees[f.key] = 100; });
    preview.value = { fees: sampleFees, totalDays: 30, ownerDays: 15 };
    uni.showToast({ title: `已套用「${draft.name}」模板`, icon: "success" });
  };
  const hasCustomInput = form.value.name.trim() && activeTemplateId.value !== templateId;
  if (hasCustomInput && !activeTemplateId.value) {
    uni.showModal({
      title: "套用场景模板",
      content: `套用「${draft.name}」会预填名称、人员、费用和默认分法，是否继续？`,
      success: (res) => { if (res.confirm) commit(); },
    });
  } else {
    commit();
  }
};

const toggleEmojiPicker = (target) => {
  activeEmojiTarget.value = activeEmojiTarget.value === target ? "" : target;
};

const pickEntityEmoji = (entity, emoji) => {
  entity.emoji = emoji;
  activeEmojiTarget.value = "";
};

const hasFeeNamed = (name) =>
  form.value.config.fees.some((fee) => (fee.name || "").trim() === name);

const isFeeReferenced = (feeKey) =>
  form.value.config.rules.some((rule) =>
    rule.steps.some((step) =>
      step.type === "share" && selectedFeeSources(step).some((source) => [feeKey, `remainder:${feeKey}`].includes(source))
    )
  );

const addQuickFee = (preset) => {
  if (hasFeeNamed(preset.name)) {
    uni.showToast({ title: `已有「${preset.name}」`, icon: "none" });
    return;
  }
  const fees = form.value.config.fees;
  // 若仅有一项默认未改动的“费用”或空白费用，直接替换它更顺手
  const replaceable = fees.length === 1 && (!fees[0].name.trim() || fees[0].name.trim() === "费用")
    && !isFeeReferenced(fees[0].key);
  if (replaceable) {
    fees[0].name = preset.name;
    fees[0].emoji = preset.emoji;
  } else {
    fees.push({ key: createFeeKey(), name: preset.name, emoji: preset.emoji });
  }
};

const singleSource = (step) => (selectedFeeSources(step).length === 1 ? selectedFeeSources(step)[0] : null);
const rulePreset = (rule) => {
  if (presetOverrides.value.has(rule)) return presetOverrides.value.get(rule);
  const steps = rule.steps || [];
  if (steps.length === 1 && steps[0].type === "share" && singleSource(steps[0]) === "total" && !steps[0].partial) {
    const mode = allocationMode(steps[0]);
    if (["equal", "ratio", "memberDays"].includes(mode)) return mode;
  }
  if (
    steps.length === 2
    && steps[0].type === "share"
    && singleSource(steps[0]) === "total"
    && steps[0].partial
    && allocationMode(steps[0]) === "days"
    && steps[0].shares.length === 1
    && steps[1].type === "share"
    && singleSource(steps[1]) === "remainder:total"
    && !steps[1].partial
  ) return "days";
  return "custom";
};
const detailed = (rule) => rulePreset(rule) === "custom";
const choosePreset = (rule, preset) => {
  if (rulePreset(rule) === preset) return;
  if (preset === "custom") {
    if (rule.steps.length === 1 && rule.steps[0].type === "share" && singleSource(rule.steps[0]) === "total" && !rule.steps[0].partial) {
      const original = rule.steps[0];
      rule.steps = form.value.config.fees.map((fee) => ({
        ...original,
        source: fee.key,
        sources: [fee.key],
        shares: original.shares.map((row) => ({ ...row })),
      }));
    }
    presetOverrides.value.set(rule, preset);
    return;
  }
  const apply = () => {
    const step = newShareStep();
    rule.steps = [step];
    setAllocationMode(step, preset, form.value.config.members);
    presetOverrides.value.set(rule, preset);
    if (preset === "days") {
      form.value.config.useStayDays = true;
      addRemainderStep(rule, 0);
    }
    if (preset === "memberDays") {
      form.value.config.useMemberDays = true;
    }
  };
  const hasSpecialSetup = rule.steps.length > 1
    || rule.steps.some((step) => step.type === "transfer" || step.partial || allocationRows(step).some((row) => row.basis || Number(row.weight) !== 1));
  if (hasSpecialSetup) {
    uni.showModal({
      title: "切换分法",
      content: "这会重新设置当前方案的分配步骤，其他方案和历史账单不受影响。是否继续？",
      success: (result) => { if (result.confirm) apply(); },
    });
  } else apply();
};
const changeDayPerson = (rule, key) => {
  const first = rule.steps[0];
  first.shares = [{ ...first.shares[0], member: key }];
  const remaining = rule.steps[1];
  const previous = new Map(remaining.shares.map((row) => [row.member, row]));
  remaining.shares = form.value.config.members
    .filter((member) => member.key !== key)
    .map((member) => previous.get(member.key) || { member: member.key, weight: 1, basis: "" });
};
const goWizardStep = (index) => {
  activeEmojiTarget.value = "";
  if (index > 0) {
    const error = validateBasic();
    if (error) { wizardStep.value = 0; uni.showToast({ title: error, icon: "none" }); return; }
  }
  if (index > 1) {
    const error = validatePeopleFees();
    if (error) { wizardStep.value = 1; uni.showToast({ title: error, icon: "none" }); return; }
  }
  wizardStep.value = index;
  uni.pageScrollTo?.({ scrollTop: 0, duration: 0 });
};

const stepTypeLabels = ["分配一笔费用", "替某人分担费用"];
const feeSources = computed(() => getFeeSources(form.value.config));
const dayLabels = computed(() => getDayLabels(form.value.config));

const memberNames = computed(() =>
  form.value.config.members.map((member, index) => member.name || `成员${index + 1}`)
);
const ruleNames = computed(() => form.value.config.rules.map((rule) => rule.name || "未命名"));

const memberName = (key) => {
  const member = form.value.config.members.find((item) => item.key === key);
  return member ? member.name || `成员${form.value.config.members.indexOf(member) + 1}` : "请选择人员";
};
const memberEmoji = (key) => {
  const member = form.value.config.members.find((item) => item.key === key);
  return member?.emoji || "👤";
};
const memberIndex = (key) => {
  const index = form.value.config.members.findIndex((item) => item.key === key);
  return index < 0 ? 0 : index;
};
const sourceLabel = (source) =>
  feeSources.value.find((item) => item.value === source)?.label
  || (source?.startsWith("remainder:") ? "费用组的剩余金额" : "费用已删除，请重新选择");
const stepSources = (rule, index) => stepSourceOptions(rule, index, form.value.config.fees);
const isFeeSelected = (step, source) => expandedFeeSources(step, form.value.config.fees).includes(source);
const validSourceSelection = (rule, index) => {
  const selected = expandedFeeSources(rule.steps[index], form.value.config.fees);
  const options = new Set(stepSources(rule, index).map((option) => option.value));
  return selected.length > 0 && new Set(selected).size === selected.length && selected.every((source) => options.has(source));
};
const invalidSelectedSources = (rule, index) => {
  const options = new Set(stepSources(rule, index).map((option) => option.value));
  return [...new Set(expandedFeeSources(rule.steps[index], form.value.config.fees))].filter((source) => !options.has(source));
};
const selectedFeesText = (rule, index) => {
  const options = new Map(stepSources(rule, index).map((source) => [source.value, source.label]));
  const selected = expandedFeeSources(rule.steps[index], form.value.config.fees);
  return `已选 ${selected.length} 项：${selected.map((source) => options.get(source) || sourceLabel(source)).join(" + ")}`;
};
const sourceAnchors = ref(new Map());
const updateFeeSelection = (rule, index, sources) => {
  const step = rule.steps[index];
  const oldOrigin = sourceGroupKey(selectedFeeSources(step)) || sourceAnchors.value.get(step);
  setFeeSources(step, sources);
  const newOrigin = sourceGroupKey(selectedFeeSources(step));
  if (!newOrigin) {
    if (oldOrigin) sourceAnchors.value.set(step, oldOrigin);
    return;
  }
  sourceAnchors.value.set(step, newOrigin);
  if (!oldOrigin || oldOrigin === newOrigin) return;
  // 费用组选项变动时同步更新后续余款引用，也覆盖余款再次与其他费用合并的情况。
  const replacements = new Map([[`remainder:${oldOrigin}`, `remainder:${newOrigin}`]]);
  rule.steps.slice(index + 1).forEach((later) => {
    if (later.type !== "share") return;
    const original = selectedFeeSources(later);
    const changed = original.map((source) => replacements.get(source) || source);
    if (original.every((source, i) => source === changed[i])) return;
    const before = sourceGroupKey(original);
    setFeeSources(later, changed);
    const after = sourceGroupKey(changed);
    if (later.partial && before && after && before !== after) replacements.set(`remainder:${before}`, `remainder:${after}`);
  });
};
const toggleFeeSource = (rule, index, source) => {
  const selected = [...new Set(expandedFeeSources(rule.steps[index], form.value.config.fees))];
  updateFeeSelection(rule, index, selected.includes(source) ? selected.filter((item) => item !== source) : [...selected, source]);
};
const selectAllSources = (rule, index) => updateFeeSelection(rule, index, stepSources(rule, index).map((source) => source.value));

const addFee = () => {
  const usedEmojis = new Set(form.value.config.fees.map((f) => f.emoji));
  const nextEmoji = FEE_EMOJIS.find((e) => !usedEmojis.has(e)) || FEE_EMOJIS[form.value.config.fees.length % FEE_EMOJIS.length];
  form.value.config.fees.push({ key: createFeeKey(), name: "", emoji: nextEmoji });
};
const removeFee = (index) => {
  if (form.value.config.fees.length <= 1) {
    uni.showToast({ title: "至少保留一项费用", icon: "none" });
    return;
  }
  const fee = form.value.config.fees[index];
  if (isFeeReferenced(fee.key)) {
    uni.showToast({ title: "请先调整引用此费用的分摊步骤", icon: "none" });
    return;
  }
  form.value.config.fees.splice(index, 1);
  activeEmojiTarget.value = "";
};

const addMember = () => {
  const targets = form.value.config.rules.flatMap((rule) => {
    const preset = rulePreset(rule);
    const rows = rule.steps.flatMap(allocationRows);
    const allSelected = form.value.config.members.every((member) => rows.some((row) => row.member === member.key));
    if (!allSelected) return [];
    if (["equal", "ratio", "memberDays"].includes(preset)) return [rule.steps[0].shares];
    if (preset === "days") return [rule.steps[1].shares];
    return [];
  });
  const usedEmojis = new Set(form.value.config.members.map((m) => m.emoji));
  const nextEmoji = MEMBER_EMOJIS.find((e) => !usedEmojis.has(e)) || MEMBER_EMOJIS[form.value.config.members.length % MEMBER_EMOJIS.length];
  const member = { key: createMemberKey(), name: "", emoji: nextEmoji };
  form.value.config.members.push(member);
  targets.forEach((rows) => {
    const basis = rows[0]?.basis === MEMBER_DAYS_BASIS ? MEMBER_DAYS_BASIS : "";
    rows.push({ member: member.key, weight: 1, basis });
  });
};
const removeMember = (index) => {
  if (form.value.config.members.length <= 2) {
    uni.showToast({ title: "至少保留两个人", icon: "none" });
    return;
  }
  const dayRules = form.value.config.rules.filter((rule) => rulePreset(rule) === "days");
  const removed = form.value.config.members[index].key;
  form.value.config.members.splice(index, 1);
  form.value.config.rules.forEach((rule) => {
    rule.steps.forEach((step) => {
      if (step.shares) step.shares = step.shares.filter((share) => share.member !== removed);
      if (step.to) step.to = step.to.filter((share) => share.member !== removed);
      if (step.from === removed) changeTransferFrom(step, form.value.config.members[0]?.key || "");
    });
  });
  dayRules.forEach((rule) => {
    if (!rule.steps[0].shares.length) changeDayPerson(rule, form.value.config.members[0].key);
  });
  activeEmojiTarget.value = "";
};

const onStayDaysChange = (event) => {
  const usesStayDays = form.value.config.rules.some((rule) =>
    rule.steps.some((step) => step.type === "share" && (step.shares || []).some((share) =>
      ["days/totalDays", "days/totalDays/memberCount"].includes(share.basis)))
  );
  if (!event.detail.value && usesStayDays) {
    // 让 switch 回到当前配置，保留原规则，避免静默改变分摊比例。
    form.value.config.useStayDays = false;
    setTimeout(() => { form.value.config.useStayDays = true; }, 0);
    uni.showToast({ title: "请先把规则中的天数比例改为固定", icon: "none" });
    return;
  }
  form.value.config.useStayDays = event.detail.value;
};

const percentageDrafts = ref(new Map());
const expandedMultipliers = ref(new Set());
const percentageValue = (row, field) => percentageDrafts.value.get(row)?.[field] ?? percentText(row[field]);
const setPercentage = (row, field, text) => {
  percentageDrafts.value.set(row, { ...percentageDrafts.value.get(row), [field]: text });
  row[field] = parsePercentage(text);
};
const stepPercentTotal = (step) => stepAllocationPercentTotal(step);
const equalizeStepPercent = (step) => {
  equalizePercentShares(step);
  allocationRows(step).forEach((row) => percentageDrafts.value.delete(row));
};
const fillRowRemainingPercent = (step, row) => {
  fillRemainingPercent(step, row);
  percentageDrafts.value.delete(row);
};
const stepShareWeight = (row, delta) => {
  const current = Number(row.weight);
  const base = Number.isFinite(current) ? current : 0;
  row.weight = Math.max(0, Number((base + delta).toFixed(2)));
};

const showMultiplier = (row) => Number(row.weight) !== 1 || expandedMultipliers.value.has(row);
const expandMultiplier = (row) => expandedMultipliers.value.add(row);
const selectableMembers = (step) => form.value.config.members.filter((member) => step.type !== "transfer" || member.key !== step.from);
const isParticipant = (step, key) => allocationRows(step).some((row) => row.member === key);
const toggleParticipant = (step, key) => {
  const rows = allocationRows(step);
  const mode = allocationMode(step);
  const index = rows.findIndex((row) => row.member === key);
  if (index >= 0) {
    if (rows.length === 1) {
      uni.showToast({ title: "这一步至少选择一人", icon: "none" });
      return;
    }
    rows.splice(index, 1);
  } else {
    rows.push({
      member: key,
      weight: mode === "percent" ? 0 : (mode === "fixed" ? 100 : 1),
      basis: mode === "days"
        ? DAY_PER_MEMBER
        : (mode === "memberDays" ? MEMBER_DAYS_BASIS : (mode === "fixed" ? FIXED_AMOUNT_BASIS : "")),
    });
  }
  if (mode === "equal") rows.forEach((row) => { row.weight = 1; row.basis = ""; });
};
const selectAllParticipants = (step) => {
  const rows = allocationRows(step);
  const mode = allocationMode(step);
  selectableMembers(step).forEach((member) => {
    if (!rows.some((row) => row.member === member.key)) {
      rows.push({
        member: member.key,
        weight: mode === "percent" ? 0 : (mode === "fixed" ? 100 : 1),
        basis: mode === "days"
          ? DAY_PER_MEMBER
          : (mode === "memberDays" ? MEMBER_DAYS_BASIS : (mode === "fixed" ? FIXED_AMOUNT_BASIS : "")),
      });
    }
  });
  if (mode === "equal") rows.forEach((row) => { row.weight = 1; row.basis = ""; });
};

const changeTransferFrom = (step, key) => {
  step.from = key;
  step.to = (step.to || []).filter((row) => row.member !== key);
  if (!step.to.length) step.to = selectableMembers(step).map((member) => ({ member: member.key, weight: 1 }));
};
const changeScope = (step, partial) => {
  if (!!step.partial === partial) return;
  setAllocationMode(step, partial ? "percent" : "equal", form.value.config.members);
  allocationRows(step).forEach((row) => percentageDrafts.value.delete(row));
};
const changeMode = (rule, index, mode) => {
  const step = rule.steps[index];
  if (allocationMode(step) === mode) return;
  setAllocationMode(step, mode, form.value.config.members);
  allocationRows(step).forEach((row) => percentageDrafts.value.delete(row));
  if (mode === "days") {
    form.value.config.useStayDays = true;
    addRemainderStep(rule, index);
  } else if (mode === "memberDays") {
    form.value.config.useMemberDays = true;
  } else if (mode === "fixed") {
    addRemainderStep(rule, index);
  }
};
const fractionText = (step, row) => percentText(sampleFraction(step, row, form.value.config.members.length));
const totalWeight = (step) => allocationRows(step).reduce((sum, row) => sum + (Number(row.weight) || 0), 0);
const needsRemainder = (step) => allocationRows(step).some((row) => !!row.basis) || totalWeight(step) < 1 - 1e-9;
const remainderStepIndex = (rule, index) => {
  const origin = sourceGroupKey(selectedFeeSources(rule.steps[index]));
  return origin ? rule.steps.findIndex((step, i) => i > index && step.type === "share" && selectedFeeSources(step).includes(`remainder:${origin}`)) : -1;
};
const addRemainderStep = (rule, index) => {
  if (remainderStepIndex(rule, index) >= 0) return;
  const step = rule.steps[index];
  const origin = sourceGroupKey(selectedFeeSources(step));
  if (!origin) { uni.showToast({ title: "请先选择要分配的费用", icon: "none" }); return; }
  const selected = new Set(allocationRows(step).map((row) => row.member));
  const others = form.value.config.members.filter((member) => !selected.has(member.key));
  rule.steps.splice(index + 1, 0, {
    type: "share",
    source: `remainder:${origin}`,
    partial: false,
    allocationMode: "equal",
    shares: (others.length ? others : form.value.config.members).map((member) => ({ member: member.key, weight: 1, basis: "" })),
  });
};
const basisValues = (step) => (allocationMode(step) === "custom" ? ["", DAY_BASIS, DAY_PER_MEMBER] : [DAY_BASIS, DAY_PER_MEMBER]);
const basisLabels = (step) => (allocationMode(step) === "custom"
  ? ["固定份数", "按参与天数折算", "先按总人数均分，再按参与天数折算"]
  : ["按参与天数折算", "先按总人数均分，再按参与天数折算"]);
const basisChoice = (step, row) => Math.max(0, basisValues(step).indexOf(row.basis || ""));
const changeBasis = (step, row, index) => {
  row.basis = basisValues(step)[index];
  if (row.basis) form.value.config.useStayDays = true;
};
const dayFormula = (row) => {
  if (!row.basis) return "按这里填写的固定份数分配。";
  const average = row.basis === DAY_PER_MEMBER ? ` ÷ 总人数（${form.value.config.members.length}人）` : "";
  const multiplier = Number(row.weight) === 1 ? "" : ` × ${row.weight ?? "待填"}倍`;
  return `本笔费用 × ${dayLabels.value.counted} ÷ ${dayLabels.value.total}${average}${multiplier}`;
};
const modeExplanation = (step) => {
  const mode = allocationMode(step);
  if (mode === "equal") return "选好参与人即可，每个人承担一样多。";
  if (mode === "ratio") return "这里填的是份数，不是金额。例如 1 份和 2 份，分别承担三分之一和三分之二。";
  if (mode === "memberDays") return "记账时填入每位成员各自入住天数，自动按个人天数占比加权分摊（默认满月，只改出差/请假的人即可）。";
  if (mode === "fixed") return "选中的成员先各自固定承担指定金额（如车位费 ¥200），剩余金额在后续步骤分配；若当月账单低于固定额则按实际封顶。";
  if (mode === "percent") return "直接填写百分数，例如填 50 就是承担 50%，不需要输入 0.5。合计不足 100% 时，需继续分配剩余费用。";
  if (mode === "days") return `按「${dayLabels.value.counted} / ${dayLabels.value.total}」计算，剩余费用在下一步分配。`;
  return "这一步保留了原来的组合规则。下方可逐人调整份数和天数方式，也可选择上面的分法重新设置。";
};
const personExample = (step, row) => {
  const mode = allocationMode(step);
  if (mode === "fixed") return `优先固定承担 ¥${Number(row.weight || 0).toFixed(2)}，剩余费用流入下一步分配`;
  if (mode === "memberDays") return "按本人实际入住天数 ÷ 参与人总人天比例承担";
  const ratio = sampleFraction(step, row, form.value.config.members.length);
  const percent = percentText(ratio);
  if (step.type === "transfer") return `对方原先承担 100 元时，这一步替其承担约 ${(100 * Number(step.ratio || 0) * ratio).toFixed(2)} 元（分担部分的 ${percent}%）。`;
  const days = row.basis ? "，假设参与半个周期" : "";
  const target = step.type === "transfer" ? "待分担金额" : "本笔费用";
  const shares = mode === "ratio" ? `${row.weight ?? "待填"} 份 / 共 ${totalWeight(step)} 份，` : "";
  return `${shares}占 ${percent}% · ${target} 100 元时${days}，约承担 ${(ratio * 100).toFixed(2)} 元`;
};
const stepError = (step) => {
  const rows = allocationRows(step);
  const mode = allocationMode(step);
  const partial = step.type === "share" && step.partial;
  if (!rows.length) return "请至少选择一位参与人";
  if (step.type === "transfer" && (step.ratio == null || !Number.isFinite(Number(step.ratio)) || step.ratio < 0 || step.ratio > 1)) return "请填写 0% 到 100% 之间的分担比例";
  if (rows.some((row) => row.weight == null || row.weight === "" || !Number.isFinite(Number(row.weight)) || row.weight < 0)) {
    return mode === "fixed" ? "请填写有效的非负固定金额" : "请为每位参与人填写有效的份数或比例";
  }
  if (!partial && totalWeight(step) <= 0) return "承担份数合计必须大于 0";
  if (partial && mode !== "fixed") {
    const max = rows.reduce((sum, row) => sum + Number(row.weight) / (row.basis === DAY_PER_MEMBER ? form.value.config.members.length : 1), 0);
    if (max > 1 + 1e-9) return "承担比例合计不能超过 100%";
  }
  return "";
};
const allocationSummary = (step) => {
  if (step.type === "transfer") return `将 ${memberName(step.from)} 已分配金额的 ${percentText(step.ratio)}% 转由下方人员承担`;
  const mode = allocationMode(step);
  if (mode === "equal") return `${allocationRows(step).length} 人平均分，每人承担 ${percentText(1 / Math.max(1, allocationRows(step).length))}%`;
  if (mode === "memberDays") return `${allocationRows(step).length} 人按各自实际入住天数加权分完`;
  if (mode === "fixed") return `优先固定扣除 ¥${totalWeight(step).toFixed(2)}，剩余金额由后续步骤分配`;
  if (!step.partial) return `共 ${totalWeight(step)} 份，按份数分完整笔费用`;
  if (allocationRows(step).some((row) => row.basis)) return "按天数先计算这一步，剩余费用继续安排";
  const percent = Number((totalWeight(step) * 100).toFixed(6));
  return percent > 100 ? `已分配 ${percent}%，超过了总费用` : `已分配 ${percent}%，剩余 ${Number((100 - percent).toFixed(6))}%`;
};
const transferExplanation = (step) =>
  `${memberName(step.from)} 的金额会减少，这部分由 ${allocationRows(step).map((row) => memberName(row.member)).join("、") || "待选人员"}${allocationMode(step) === "equal" ? "平均" : "按份数"}承担。`;

const newShareStep = (source = "total") => ({
  type: "share",
  source,
  partial: false,
  allocationMode: "equal",
  shares: form.value.config.members.map((member) => ({ member: member.key, weight: 1, basis: "" })),
});
const addRule = () => {
  const nextIndex = form.value.config.rules.length + 1;
  form.value.config.rules.push({ name: `方案${nextIndex}`, steps: [newShareStep()] });
};
const addRuleAndFocus = () => {
  addRule();
  const lastIdx = form.value.config.rules.length - 1;
  activeRuleIndex.value = lastIdx;
  previewRuleIndex.value = lastIdx;
  centerRuleTab(`rule-tab-${lastIdx}`);
};
const removeRule = (index) => {
  if (form.value.config.rules.length <= 1) {
    uni.showToast({ title: "至少保留一套方案", icon: "none" });
    return;
  }
  form.value.config.rules.splice(index, 1);
  const clamped = Math.min(activeRuleIndex.value, form.value.config.rules.length - 1);
  activeRuleIndex.value = clamped;
  previewRuleIndex.value = Math.min(previewRuleIndex.value, form.value.config.rules.length - 1);
};
const addStep = (rule) => {
  const options = stepSources(rule, rule.steps.length).filter((option) => !option.optional);
  if (options.length) {
    const step = newShareStep(options[0].value);
    if (options.length > 1) setFeeSources(step, options.map((option) => option.value));
    rule.steps.push(step);
  } else {
    const from = form.value.config.members[0]?.key || "";
    rule.steps.push({
      type: "transfer",
      from,
      ratio: 0.5,
      allocationMode: "equal",
      to: form.value.config.members.filter((member) => member.key !== from).map((member) => ({ member: member.key, weight: 1 })),
    });
    uni.showToast({ title: "费用已分完，可添加分担调整", icon: "none" });
  }
};
const changeStepType = (step, value) => {
  if (Number(value) === 1) {
    step.type = "transfer";
    step.partial = false;
    step.from = step.from || form.value.config.members[0]?.key || "";
    step.ratio = step.ratio ?? 0.5;
    step.to = step.to || selectableMembers(step).map((member) => ({ member: member.key, weight: 1 }));
    step.allocationMode = allocationRows(step).every((row) => row.weight === 1) ? "equal" : "ratio";
  } else {
    step.type = "share";
    const sources = selectedFeeSources(step);
    setFeeSources(step, sources.length ? sources : ["total"]);
    step.shares = step.shares || form.value.config.members.map((member) => ({ member: member.key, weight: 1, basis: "" }));
    step.allocationMode = undefined;
  }
};

const preview = ref({ fees: {}, totalDays: 30, ownerDays: 15, memberDays: {} });
const previewRuleIndex = ref(0);
const previewResult = ref([]);
const previewError = ref("");
const previewResultTotal = computed(() =>
  previewResult.value.reduce((sum, share) => sum + Number(share.amount || 0), 0)
);
const previewSharePct = (amount) => {
  const total = previewResultTotal.value;
  if (!total) return 0;
  return Number(((Number(amount || 0) / total) * 100).toFixed(1));
};

watch(() => form.value.config.fees.map((fee) => fee.key).join("|"), () => {
  const keys = form.value.config.fees.map((fee) => fee.key);
  if (keys.length && !keys.some((key) => preview.value.fees[key] !== undefined)) preview.value.fees[keys[0]] = 100;
}, { immediate: true });
watch(() => form.value.config.members.map((m) => m.key).join("|"), () => {
  const next = { ...(preview.value.memberDays || {}) };
  form.value.config.members.forEach((m, idx) => {
    if (next[m.key] == null) next[m.key] = idx === 0 ? 30 : Math.max(10, 30 - idx * 10);
  });
  preview.value.memberDays = next;
}, { immediate: true });
let previewVersion = 0;
watch([() => form.value.config, preview, previewRuleIndex], () => {
  previewVersion += 1;
  previewResult.value = [];
  previewError.value = "";
  formError.value = "";
}, { deep: true, flush: "sync" });

const onPreviewRuleChange = (event) => {
  previewRuleIndex.value = Number(event.detail.value);
};

const previewLoading = ref(false);
const runPreview = async () => {
  if (previewLoading.value) return;
  previewLoading.value = true;
  previewError.value = "";
  previewResult.value = [];
  const version = previewVersion;
  try {
    const ruleName = form.value.config.rules[previewRuleIndex.value]?.name;
    const memberDaysPayload = form.value.config.useMemberDays
      ? Object.fromEntries(form.value.config.members.map((m) => [m.key, Number(preview.value.memberDays?.[m.key] ?? 30)]))
      : null;
    const result = await api.bill.preview({
      config: form.value.config,
      ruleName,
      fees: getFeeAmounts(form.value.config, preview.value.fees),
      totalDays: (form.value.config.useStayDays || form.value.config.useMemberDays) ? preview.value.totalDays : null,
      days: form.value.config.useStayDays ? preview.value.ownerDays : null,
      memberDays: memberDaysPayload,
    });
    if (version === previewVersion) previewResult.value = result;
  } catch (error) {
    if (version === previewVersion) previewError.value = error.message;
  } finally {
    previewLoading.value = false;
  }
};

const fillSampleAndPreview = () => {
  const nextFees = {};
  form.value.config.fees.forEach((fee) => { nextFees[fee.key] = 100; });
  const nextMemberDays = {};
  form.value.config.members.forEach((m, idx) => {
    nextMemberDays[m.key] = idx === 0 ? 30 : Math.max(10, 30 - idx * 10);
  });
  preview.value = { fees: nextFees, totalDays: 30, ownerDays: 15, memberDays: nextMemberDays };
  previewRuleIndex.value = activeRuleIndex.value;
  runPreview();
};

const validateBasic = () => (!form.value.name.trim() ? "请先填写计算器名称" : "");
const validatePeopleFees = () => {
  if (form.value.config.members.length < 2) return "至少添加两位参与人";
  if (form.value.config.members.some((member) => !member.name.trim())) return "请填写每位参与人的名字";
  if (!form.value.config.fees.length) return "至少添加一项费用";
  if (form.value.config.fees.some((fee) => !fee.name.trim())) return "请填写每项费用的名称";
  const feeNames = form.value.config.fees.map((fee) => fee.name.trim());
  if (new Set(feeNames).size !== feeNames.length) return "费用名称不能重复";
  return "";
};
const validate = () => {
  const basic = validateBasic() || validatePeopleFees();
  if (basic) return basic;
  if (form.value.config.useStayDays && (!form.value.config.dayLabels.total.trim() || !form.value.config.dayLabels.counted.trim())) return "天数字段名称不能为空";
  if (form.value.config.rules.some((rule) => !rule.name.trim())) return "规则名字不能为空";
  const names = form.value.config.rules.map((rule) => rule.name.trim());
  if (new Set(names).size !== names.length) return "规则名字不能重复";
  for (const rule of form.value.config.rules) {
    if (!rule.steps.length) return `方案「${rule.name}」还没有分配步骤`;
    for (const [index, step] of rule.steps.entries()) {
      const error = stepError(step);
      if (error) return error;
      if (step.type === "share" && !validSourceSelection(rule, index)) return `第 ${index + 1} 步的费用不可再次分配，或尚未选择费用，请调整费用来源`;
    }
    const next = nextFeeSource(rule, form.value.config.fees);
    if (next) return `「${stepSources(rule, rule.steps.length).find((option) => option.value === next)?.label || sourceLabel(next)}」还没有分配，请安排剩余费用或添加下一步`;
  }
  return "";
};

const save = async () => {
  if (saving.value) return;
  const message = validate();
  if (message) {
    formError.value = message;
    uni.showToast({ title: "还有配置未完成，请查看下方提示", icon: "none" });
    return;
  }
  saving.value = true;
  formError.value = "";
  const payload = {
    name: form.value.name.trim(),
    description: form.value.description,
    avatar: form.value.avatar,
    background: form.value.background,
    enableBackground: form.value.enableBackground,
    config: form.value.config,
  };
  try {
    if (calculatorId.value) {
      await api.calculator.update(calculatorId.value, payload);
    } else {
      await api.calculator.create(payload);
    }
    uni.showToast({ title: "已保存", icon: "success" });
    setTimeout(() => uni.navigateBack(), 600);
  } catch (error) {
    saving.value = false;
    formError.value = error.message || "保存失败，请重试";
    console.error("保存计算器失败", error);
  }
};

const removeCalculator = () => {
  uni.showModal({
    title: "删除计算器",
    content: "已有账单的计算器不能删除。确定删除？",
    success: async (res) => {
      if (!res.confirm) return;
      try {
        await api.calculator.delete(calculatorId.value);
        uni.showToast({ title: "已删除", icon: "success" });
        setTimeout(() => uni.navigateBack(), 600);
      } catch (error) {
        console.error("删除计算器失败", error);
      }
    },
  });
};

const aiEntryMode = ref(false);
const aiPanelOpen = ref(false);
const aiPrompt = ref("");
const toggleAiPanel = () => {
  if (aiEntryMode.value) return;
  aiPanelOpen.value = !aiPanelOpen.value;
};
const switchToManualMode = () => {
  aiEntryMode.value = false;
  aiPanelOpen.value = false;
};
const aiGenerating = ref(false);
const aiError = ref("");
const aiProposal = ref(null);
const aiRecording = ref(false);
const aiRecordSeconds = ref(0);
const aiRecordRemaining = ref(60);
let aiRecorder = null;

const aiPromptExamples = [
  {
    label: "合租按入住天数",
    prompt: "建一个合租水电分账，人员有李子、小谢、大头，费用有水费、电费、燃气费。李子按入住天数占比均摊先算出来，剩下的水电燃气小谢和大头平分。",
  },
  {
    label: "聚餐按份数",
    prompt: "周末聚餐分账，人员有阿明、小红、阿强、大伟，费用有餐费和酒水。餐费四人均摊，酒水按 1:1:2:2 分摊。",
  },
  {
    label: "出游+替人分担",
    prompt: "自驾游分账，人员有甲、乙、丙、丁，费用有油费、过路费、住宿费。所有费用先四人均摊，最后甲和乙共同替丁承担一半费用。",
  },
];

const ensureAiRecorder = () => {
  if (aiRecorder || typeof createVoiceRecorder !== "function") return aiRecorder;
  aiRecorder = createVoiceRecorder({
    onStart: () => {
      aiRecording.value = true;
      aiRecordSeconds.value = 0;
      aiRecordRemaining.value = 60;
    },
    onTick: (sec, remaining) => {
      aiRecordSeconds.value = sec;
      aiRecordRemaining.value = remaining ?? Math.max(0, 60 - sec);
    },
    onStop: async (tempFilePath) => {
      aiRecording.value = false;
      aiGenerating.value = true;
      aiError.value = "";
      try {
        const context = buildAiContext();
        const result = await api.ai.voiceGenerateCalculator(tempFilePath, context);
        aiPrompt.value = result.transcript || aiPrompt.value;
        aiProposal.value = result;
      } catch (err) {
        aiError.value = err?.message || "语音解析分账规则失败，请重试";
      } finally {
        aiGenerating.value = false;
      }
    },
    onError: (err) => {
      aiRecording.value = false;
      uni.showToast({ title: err?.message || "录音失败", icon: "none" });
    },
  });
  return aiRecorder;
};

const buildAiContext = () => {
  const hasNamedMembers = form.value.config.members.some((m) => m.name && m.name.trim());
  if (!calculatorId.value && !hasNamedMembers) return null;
  return {
    currentName: form.value.name,
    currentDescription: form.value.description,
    currentAvatar: form.value.avatar,
    currentConfig: form.value.config,
  };
};

const startAiVoice = async () => {
  try {
    const rec = ensureAiRecorder();
    if (!rec) {
      uni.showToast({ title: "当前环境请直接输入文字描述", icon: "none" });
      return;
    }
    await rec.start();
  } catch (err) {
    aiRecording.value = false;
    if (err?.message) uni.showToast({ title: err.message, icon: "none" });
  }
};

const stopAiVoice = () => aiRecorder?.stop();
const cancelAiVoice = () => {
  aiRecorder?.cancel();
  aiRecording.value = false;
};

const generateConfigByText = async () => {
  if (aiGenerating.value || !aiPrompt.value.trim()) return;
  aiGenerating.value = true;
  aiError.value = "";
  try {
    const context = buildAiContext() || {};
    aiProposal.value = await api.ai.generateCalculator({
      ...context,
      prompt: aiPrompt.value.trim(),
    });
  } catch (err) {
    aiError.value = err?.message || "解析失败，请补充人员和分法后重试";
  } finally {
    aiGenerating.value = false;
  }
};

const applyAiProposal = () => {
  if (!aiProposal.value?.config) return;
  const proposal = aiProposal.value;
  presetOverrides.value = new Map();
  form.value = {
    ...form.value,
    name: proposal.name || form.value.name || "分账计算器",
    description: proposal.description || form.value.description || "",
    avatar: proposal.avatar || form.value.avatar || "📒",
    config: {
      ...proposal.config,
      fees: getFeeDefinitions(proposal.config),
      dayLabels: getDayLabels(proposal.config),
    },
  };
  const sampleFees = {};
  form.value.config.fees.forEach((f) => { sampleFees[f.key] = 100; });
  preview.value = { fees: sampleFees, totalDays: 30, ownerDays: 15 };
  activeRuleIndex.value = 0;
  previewRuleIndex.value = 0;
  aiEntryMode.value = false;
  aiPanelOpen.value = false;
  wizardStep.value = 2;
  uni.showToast({ title: "已填入分账规则，可试算后保存", icon: "success" });
};

onLoad(async (options) => {
  if (options?.ai === "1" && !options?.id) {
    aiEntryMode.value = true;
    aiPanelOpen.value = true;
  }
  if (!options?.id) return;
  calculatorId.value = options.id;
  aiEntryMode.value = false;
  aiPanelOpen.value = false;
  try {
    const calculator = await api.calculator.getById(options.id);
    if (calculator.currentRole !== "OWNER") {
      uni.showToast({ title: "仅创建者可修改配置", icon: "none" });
      uni.redirectTo({ url: `/subpackages/manage/calculator/index?id=${options.id}` });
      return;
    }
    form.value = {
      name: calculator.name,
      description: calculator.description || "",
      avatar: calculator.avatar || "📒",
      background: calculator.background || "",
      enableBackground: calculator.enableBackground !== false,
      config: {
        ...calculator.config,
        fees: getFeeDefinitions(calculator.config),
        dayLabels: getDayLabels(calculator.config),
      },
    };
    activeRuleIndex.value = 0;
    previewRuleIndex.value = 0;
  } catch (error) {
    console.error("加载计算器失败", error);
  }
});
</script>

<style lang="scss" scoped>
.container {
  min-height: 100vh;
  box-sizing: border-box;
  padding: 0 24rpx 60rpx;
  background: var(--theme-bg);
  color: var(--theme-text-main, #2f4860);
}
.container.has-sticky-footer {
  padding-bottom: calc(170rpx + env(safe-area-inset-bottom));
}

/* 快捷口述配置卡片 */
.ai-builder-card {
  margin-bottom: 20rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.94));
  border-radius: 28rpx;
  padding: 26rpx 24rpx;
  border: 1.5rpx solid var(--theme-card-border, rgba(255, 138, 174, 0.36));
  box-shadow: var(--theme-card-shadow, 0 10rpx 28rpx rgba(90, 124, 154, 0.09));
}
.ai-builder-card.compact {
  padding: 18rpx 22rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.88));
  border-color: var(--theme-card-border, rgba(255, 138, 174, 0.25));
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(90, 124, 154, 0.06));
}
.switch-manual-row {
  margin-top: 24rpx;
  padding-top: 20rpx;
  border-top: 1rpx solid var(--theme-divider, #eef2f6);
  text-align: center;
}
.switch-manual-link { font-size: 24rpx; color: var(--theme-text-sub, #5a7c9a); font-weight: 600; }
.ai-builder-head { display: flex; justify-content: space-between; align-items: center; }
.ai-builder-title-wrap { display: flex; align-items: center; gap: 12rpx; }
.ai-builder-badge {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 8rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #fff);
  font-size: 22rpx;
  line-height: 1;
  font-weight: 700;
}
.ai-builder-title { font-size: 28rpx; font-weight: 800; color: var(--theme-text-main, #3c5873); }
.ai-builder-toggle { font-size: 24rpx; color: var(--theme-text-sub, #5a7c9a); font-weight: 600; display: inline-flex; align-items: center; }
.ai-builder-body { margin-top: 18rpx; }
.ai-builder-hint { display: block; font-size: 24rpx; color: var(--theme-text-muted, #708c99); line-height: 1.5; margin-bottom: 14rpx; }
.ai-examples { display: flex; flex-wrap: wrap; gap: 10rpx; margin-bottom: 14rpx; }
.ai-example-chip {
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #f1f6fb);
  border: 1rpx solid var(--theme-divider, transparent);
  color: var(--theme-text-sub, #4b6884);
  font-size: 22rpx;
}
.ai-prompt-input {
  width: 100%;
  box-sizing: border-box;
  height: 150rpx;
  padding: 18rpx 20rpx;
  border-radius: 18rpx;
  background: var(--theme-input-bg, #f8fafc);
  border: 1rpx solid var(--theme-input-border, #dce7f0);
  font-size: 26rpx;
  color: var(--theme-text-main, #334e68);
  line-height: 1.5;
}
.ai-action-row { display: flex; gap: 14rpx; margin-top: 16rpx; align-items: center; }
.ai-voice-btn {
  flex: 1;
  height: 82rpx;
  border-radius: 999rpx;
  background: linear-gradient(135deg, #4b8fb0 0%, #64b0bd 100%);
  box-shadow: 0 8rpx 18rpx rgba(15, 23, 42, 0.22);
  color: #fff;
  font-size: 26rpx;
  line-height: 1;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
}
.ai-voice-btn.recording { background: linear-gradient(135deg, #e11d48 0%, #f43f5e 100%); }
.ai-voice-btn.warning { background: linear-gradient(135deg, #f59e0b 0%, #ef4444 100%); }
.ai-gen-btn {
  margin: 0;
  width: 210rpx;
  height: 82rpx;
  line-height: 82rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  box-shadow: 0 8rpx 18rpx rgba(15, 23, 42, 0.18);
  color: var(--theme-accent-text, #fff);
  font-size: 26rpx;
  font-weight: 700;
  border: none;
}
.ai-gen-btn::after { border: none; }
.ai-proposal-box {
  margin-top: 20rpx;
  padding: 20rpx;
  border-radius: 20rpx;
  background: var(--theme-pill-bg, linear-gradient(135deg, #fff7fa 0%, #f4faff 100%));
  border: 1rpx solid var(--theme-divider, #ffd4e3);
}
.ai-proposal-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10rpx; }
.ai-proposal-name { font-size: 30rpx; font-weight: 800; color: var(--theme-text-main, #334e68); }
.ai-proposal-tag { font-size: 20rpx; padding: 4rpx 12rpx; border-radius: 999rpx; background: rgba(16, 185, 129, 0.14); color: var(--theme-inc-color, #168659); font-weight: 700; }
.ai-proposal-meta { display: flex; flex-wrap: wrap; gap: 10rpx; margin-bottom: 12rpx; }
.ai-meta-pill {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  font-size: 22rpx;
  line-height: 1;
  padding: 8rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #fff);
  color: var(--theme-text-sub, #5a7c9a);
}
.ai-sample-box {
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.85));
  border-radius: 14rpx;
  padding: 14rpx 16rpx;
  margin-bottom: 16rpx;
}
.ai-sample-title { display: block; font-size: 22rpx; color: var(--theme-text-muted, #7a93aa); margin-bottom: 8rpx; }
.ai-sample-row { display: flex; justify-content: space-between; font-size: 24rpx; color: var(--theme-text-main, #334e68); padding: 4rpx 0; }
.ai-sample-val { font-weight: 700; color: var(--theme-accent-solid, #ff5c8d); }
.ai-apply-btn {
  width: 100%;
  height: 76rpx;
  line-height: 76rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #fff);
  font-size: 28rpx;
  font-weight: 700;
  border: none;
}
.ai-apply-btn::after { border: none; }
.ai-inline-disclaimer { display: block; margin-top: 12rpx; text-align: center; font-size: 20rpx; color: var(--theme-text-muted, #829ab1); }

/* 步骤进度条 */
.setup-progress {
  display: flex;
  align-items: center;
  margin: 0 0 22rpx;
  padding: 18rpx 20rpx;
  border-radius: 26rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.9));
  border: 1rpx solid var(--theme-card-border, transparent);
  box-shadow: var(--theme-card-shadow, 0 6rpx 18rpx rgba(90, 124, 154, 0.07));
}
.progress-item {
  flex: 1;
  display: flex;
  align-items: center;
  min-width: 0;
  color: var(--theme-text-muted, #8da0ad);
  font-size: 24rpx;
}
.progress-item:last-child { flex: 0 0 auto; }
.progress-step-core {
  display: flex;
  align-items: center;
  gap: 8rpx;
  flex-shrink: 0;
}
.progress-number {
  width: 40rpx;
  height: 40rpx;
  line-height: 40rpx;
  border-radius: 50%;
  background: var(--theme-surface-soft, #eef3f7);
  text-align: center;
  color: var(--theme-text-sub, #7c95aa);
  font-size: 22rpx;
  font-weight: 700;
}
.progress-label { white-space: nowrap; }
.progress-line {
  flex: 1;
  height: 4rpx;
  margin: 0 12rpx;
  border-radius: 999rpx;
  background: var(--theme-divider, #e6eef4);
}
.progress-line.filled { background: var(--theme-accent-solid, #64b0bd); }
.progress-item.active { color: var(--theme-text-main, #243b53); font-weight: 800; }
.progress-item.active .progress-number { background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%)); color: var(--theme-accent-text, #fff); }
.progress-item.done { color: var(--theme-accent-solid, #2f7a78); font-weight: 600; }
.progress-item.done .progress-number { background: var(--theme-badge-bg, #dff3f1); color: var(--theme-badge-text, #2f7a78); }

/* 通用表面卡片 */
.surface-card {
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.94));
  border: 1rpx solid var(--theme-card-border, transparent);
  border-radius: 28rpx;
  padding: 28rpx 24rpx;
  margin-bottom: 20rpx;
  box-shadow: var(--theme-card-shadow, 0 10rpx 28rpx rgba(90, 124, 154, 0.08));
}
.surface-card.compact-card { padding: 22rpx 24rpx 10rpx; }
.card-section-head { margin-bottom: 20rpx; }
.head-with-badge { display: flex; align-items: center; gap: 12rpx; }
.card-section-title { font-size: 32rpx; font-weight: 800; color: var(--theme-text-main, #243b53); line-height: 1.4; }
.card-section-sub { display: block; margin-top: 6rpx; font-size: 23rpx; color: var(--theme-text-muted, #7c95aa); line-height: 1.5; }
.count-badge {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 21rpx;
  font-weight: 700;
}
.count-badge.teal { background: var(--theme-badge-bg, #e8f6f4); color: var(--theme-badge-text, #2f7a78); }

/* Step 1 实时预览卡与场景模板 */
.live-preview-card {
  display: flex;
  align-items: center;
  gap: 20rpx;
  padding: 24rpx;
  margin-bottom: 20rpx;
  border-radius: 28rpx;
  background: var(--theme-card-bg, linear-gradient(135deg, rgba(255, 255, 255, 0.96) 0%, rgba(255, 244, 249, 0.94) 100%));
  border: 2rpx solid var(--theme-card-border, rgba(255, 154, 184, 0.35));
  box-shadow: var(--theme-card-shadow, 0 10rpx 26rpx rgba(90, 124, 154, 0.08));
}
.live-preview-avatar {
  width: 96rpx;
  height: 96rpx;
  line-height: 96rpx;
  text-align: center;
  border-radius: 28rpx;
  background: var(--theme-surface-soft, #fff);
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.1);
  font-size: 50rpx;
  flex-shrink: 0;
}
.live-preview-copy { flex: 1; min-width: 0; }
.live-preview-name {
  display: block;
  font-size: 32rpx;
  font-weight: 800;
  color: var(--theme-text-main, #243b53);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.live-preview-desc {
  display: block;
  margin-top: 6rpx;
  font-size: 23rpx;
  color: var(--theme-text-muted, #7c95aa);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.live-preview-pills { display: flex; flex-wrap: wrap; gap: 8rpx; margin-top: 12rpx; }
.live-pill {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, rgba(90, 124, 154, 0.09));
  color: var(--theme-text-sub, #4b6884);
  font-size: 20rpx;
  font-weight: 600;
}

.template-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 14rpx;
}
.template-card {
  padding: 18rpx 16rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f7fafc);
  border: 2rpx solid var(--theme-input-border, #e6eff5);
}
.template-card.selected {
  background: var(--theme-badge-bg, #fff3f8);
  border-color: var(--theme-accent-solid, #ff7eb3);
}
.template-top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10rpx; }
.template-emoji { font-size: 38rpx; line-height: 1; }
.template-badge {
  padding: 2rpx 12rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #edf4f9);
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 19rpx;
  font-weight: 700;
}
.template-card.selected .template-badge { background: var(--theme-accent, #ff6b9d); color: var(--theme-accent-text, #fff); }
.template-name { display: block; font-size: 27rpx; font-weight: 700; color: var(--theme-text-main, #243b53); }
.template-desc { display: block; margin-top: 4rpx; font-size: 21rpx; color: var(--theme-text-muted, #7c95aa); line-height: 1.45; }

/* 表单输入与图标选择 */
.form-group { margin-bottom: 24rpx; }
.form-group.last-group { margin-bottom: 0; }
.label-row { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12rpx; }
.label-row .label { margin-bottom: 0; }
.label {
  display: block;
  margin-bottom: 12rpx;
  color: var(--theme-text-main, #334e68);
  font-size: 27rpx;
  font-weight: 700;
}
.required-dot { color: var(--theme-accent-solid, #ff5c8d); }
.char-count { font-size: 21rpx; color: var(--theme-text-muted, #9ab0c1); }
.subtle-inline { font-size: 23rpx; color: var(--theme-text-sub, #5a7c9a); font-weight: 600; }

.avatar-picker-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12rpx;
}
.avatar-chip {
  height: 84rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f6f9fc);
  border: 2rpx solid var(--theme-input-border, #e6eff5);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 40rpx;
}
.avatar-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff6b9d);
  box-shadow: 0 4rpx 12rpx rgba(15, 23, 42, 0.14);
}
.custom-emoji-input { margin-top: 14rpx; }

.input,
.picker {
  box-sizing: border-box;
  background: var(--theme-input-bg, #f8fafc);
  border: 1.5rpx solid var(--theme-input-border, #e1ebf3);
  border-radius: 18rpx;
  color: var(--theme-text-main, #243b53);
  font-size: 28rpx;
}
.input {
  width: 100%;
  min-width: 0;
  height: 86rpx;
  line-height: 86rpx;
  padding: 0 22rpx;
}
.picker {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
  min-height: 86rpx;
  padding: 18rpx 22rpx;
  line-height: 46rpx;
}
.picker-label { flex: 1; min-width: 0; overflow-wrap: break-word; }

/* Step 2 成员与费用行 */
.entity-block { margin-bottom: 16rpx; }
.member-row {
  display: flex;
  gap: 12rpx;
  align-items: center;
}
.member-row .input { flex: 1 1 0; width: 0; }
.emoji-trigger {
  flex: 0 0 86rpx;
  height: 86rpx;
  border-radius: 20rpx;
  background: var(--theme-badge-bg, #fff3f8);
  border: 2rpx solid var(--theme-input-border, #ffd4e5);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 38rpx;
}
.emoji-trigger.fee { background: var(--theme-surface-soft, #edf8f6); border-color: var(--theme-input-border, #bfe4dd); }
.emoji-trigger.open { border-color: var(--theme-accent-solid, #ff6b9d); }
.inline-emoji-tray {
  margin-top: 12rpx;
  padding: 14rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f6f9fc);
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.tray-emoji {
  width: 68rpx;
  height: 68rpx;
  line-height: 68rpx;
  text-align: center;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #fff);
  font-size: 34rpx;
  border: 2rpx solid transparent;
}
.tray-emoji.active { border-color: var(--theme-accent-solid, #ff6b9d); background: var(--theme-badge-bg, #fff0f6); }
.icon-remove-btn {
  flex-shrink: 0;
  padding: 12rpx 18rpx;
  border-radius: 14rpx;
  background: rgba(239, 68, 68, 0.12);
  color: #ef4444;
  font-size: 23rpx;
  font-weight: 600;
  white-space: nowrap;
}
.icon-remove-btn.disabled { background: var(--theme-surface-soft, #f1f5f9); color: var(--theme-text-muted, #9fb2c1); }

.quick-presets-wrap {
  margin-bottom: 20rpx;
  padding: 16rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f6fafc);
}
.quick-presets-label { display: block; font-size: 22rpx; color: var(--theme-text-muted, #7c95aa); font-weight: 600; margin-bottom: 10rpx; }
.quick-presets-list { display: flex; flex-wrap: wrap; gap: 10rpx; }
.quick-fee-chip {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 8rpx 16rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #fff);
  border: 1.5rpx solid var(--theme-input-border, #dce8f0);
  color: var(--theme-text-sub, #3e5d73);
  font-size: 22rpx;
  font-weight: 600;
}
.quick-fee-chip.added { background: var(--theme-badge-bg, #e8f6f4); border-color: var(--theme-accent-solid, #93cbc5); color: var(--theme-badge-text, #2f7a78); }
.quick-fee-mark { font-weight: 800; color: var(--theme-accent-solid, #ff6b9d); }
.quick-fee-chip.added .quick-fee-mark { color: var(--theme-badge-text, #2f7a78); }
.add-entity-btn { width: 100%; margin-top: 8rpx; margin-bottom: 0 !important; }

/* Step 3 概览、多方案 Tabs 与步骤编辑器 */
.setup-summary {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12rpx;
  padding-bottom: 14rpx;
  border-bottom: 1rpx solid var(--theme-divider, #eef3f7);
}
.summary-chips { display: flex; flex-wrap: wrap; gap: 8rpx; }
.summary-chip {
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, #eef4fa);
  color: var(--theme-text-sub, #4b6884);
  font-size: 22rpx;
  font-weight: 700;
}
.summary-chip.teal { background: var(--theme-badge-bg, #e8f6f4); color: var(--theme-badge-text, #2f7a78); }
.summary-chip.pink { background: var(--theme-badge-bg, #fff0f6); color: var(--theme-badge-text, #d64580); }
.subtle-link-inline { font-size: 23rpx; color: var(--theme-accent-solid, #ff6b9d); font-weight: 700; flex-shrink: 0; }

.optional-settings { margin-top: 4rpx; }
.optional-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  color: var(--theme-text-sub, #627d98);
  font-size: 24rpx;
  font-weight: 600;
  padding: 16rpx 0;
}
.optional-toggle { display: inline-flex; align-items: center; color: var(--theme-text-sub, #5a7c9a); }
.optional-body { padding-bottom: 14rpx; }
.switch-row { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16rpx; }
.switch-row .label { margin-bottom: 0; }
.day-label-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 14rpx; margin-top: 12rpx; }

.rule-tabs-bar { margin-bottom: 16rpx; }
.rule-tabs-scroll { width: 100%; white-space: nowrap; }
.rule-tabs-inner { display: inline-flex; align-items: center; gap: 12rpx; padding: 2rpx 2rpx; }
.rule-tab-pill {
  padding: 12rpx 26rpx;
  border-radius: 999rpx;
  background: var(--theme-card-bg, rgba(255, 255, 255, 0.72));
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 25rpx;
  font-weight: 700;
  border: 2rpx solid var(--theme-card-border, transparent);
}
.rule-tab-pill.active {
  background: var(--theme-card-solid, #fff);
  color: var(--theme-accent-solid, #ff6b9d);
  border-color: var(--theme-accent-solid, #ff9ab8);
  box-shadow: 0 4rpx 14rpx rgba(15, 23, 42, 0.14);
}
.rule-tab-add {
  padding: 12rpx 22rpx;
  border-radius: 999rpx;
  background: var(--theme-surface-soft, rgba(255, 255, 255, 0.55));
  border: 1.5rpx dashed var(--theme-accent-solid, #8ab5bd);
  color: var(--theme-accent-solid, #2f7a78);
  font-size: 23rpx;
  font-weight: 700;
}

.rule-name-box { margin-bottom: 24rpx; padding-bottom: 20rpx; border-bottom: 1rpx solid var(--theme-divider, #eef3f7); }
.rule-heading,
.step-heading,
.participants-heading,
.allocation-person-header,
.allocation-field {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14rpx;
}
.rule-heading { margin-bottom: 10rpx; }
.field-label {
  display: block;
  color: var(--theme-text-main, #334e68);
  font-size: 26rpx;
  font-weight: 700;
  line-height: 1.5;
  margin-bottom: 12rpx;
}
.field-label.spaced { margin-top: 26rpx; }
.rule-heading .field-label,
.participants-heading .field-label,
.allocation-field .field-label { margin-bottom: 0; }
.hint { display: block; color: var(--theme-text-muted, #7c95aa); font-size: 23rpx; margin-bottom: 14rpx; line-height: 1.55; }

.preset-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 12rpx; }
.preset-card {
  padding: 18rpx 16rpx;
  background: var(--theme-surface-soft, #f7fafc);
  border: 2rpx solid var(--theme-input-border, #e5edf1);
  border-radius: 20rpx;
}
.preset-card.selected { background: var(--theme-badge-bg, #fff4f8); border-color: var(--theme-accent-solid, #ff85ae); }
.preset-card-top { display: flex; justify-content: space-between; align-items: flex-start; margin-bottom: 10rpx; }
.preset-icon-box {
  width: 56rpx;
  height: 56rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #edf4fa);
  display: flex;
  align-items: center;
  justify-content: center;
}
.preset-icon-box.selected { background: var(--theme-badge-bg, #ffe4ef); }
.preset-check {
  width: 34rpx;
  height: 34rpx;
  line-height: 34rpx;
  text-align: center;
  border-radius: 50%;
  background: var(--theme-accent, #ff6b9d);
  color: var(--theme-accent-text, #fff);
  font-size: 20rpx;
  font-weight: 800;
}
.choice-title { display: block; color: var(--theme-text-main, #334e68); font-size: 26rpx; font-weight: 700; line-height: 1.45; }
.choice-desc { display: block; color: var(--theme-text-muted, #7c909e); font-size: 21rpx; line-height: 1.45; margin-top: 4rpx; }
.preset-card.selected .choice-title { color: var(--theme-badge-text, #c83e72); }

.step-card {
  background: var(--theme-surface-soft, #f8fbfd);
  padding: 22rpx 20rpx;
  margin-top: 22rpx;
  border-radius: 22rpx;
  border: 1.5rpx solid var(--theme-divider, #e3edf5);
}
.step-heading { margin-bottom: 20rpx; }
.step-number {
  flex: 0 0 44rpx;
  height: 44rpx;
  line-height: 44rpx;
  border-radius: 50%;
  text-align: center;
  color: var(--theme-accent-text, #fff);
  font-size: 24rpx;
  font-weight: 800;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
}
.step-action { flex: 1; min-width: 0; }
.step-title { color: var(--theme-text-main, #243b53); font-size: 28rpx; font-weight: 700; line-height: 1.5; }
.picker-arrow { display: inline-flex; align-items: center; justify-content: center; width: 36rpx; height: 36rpx; color: var(--theme-text-muted, #8ba1af); font-size: 30rpx; line-height: 1; }
.remove { color: #ef4444; font-size: 24rpx; font-weight: 600; padding: 6rpx 10rpx; flex-shrink: 0; }

.fee-selection-heading { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12rpx; }
.fee-selection-heading .field-label { margin-bottom: 0; }
.multi-select-label { color: var(--theme-text-muted, #829ba7); font-size: 21rpx; font-weight: 400; margin-left: 10rpx; }
.fee-source-options { display: grid; grid-template-columns: repeat(2, 1fr); gap: 10rpx; }
.fee-source-option {
  display: flex;
  align-items: center;
  gap: 10rpx;
  padding: 16rpx 14rpx;
  border: 2rpx solid var(--theme-input-border, #e4ecf0);
  border-radius: 16rpx;
  background: var(--theme-card-solid, #fff);
  color: var(--theme-text-sub, #627d98);
  font-size: 24rpx;
}
.fee-source-label { flex: 1; min-width: 0; overflow-wrap: anywhere; }
.fee-source-option.active { border-color: var(--theme-accent-solid, #76b6b0); background: var(--theme-badge-bg, #edf8f6); color: var(--theme-badge-text, #2d6f6c); font-weight: 600; }
.fee-source-check {
  flex: 0 0 32rpx;
  height: 32rpx;
  line-height: 32rpx;
  text-align: center;
  border: 1rpx solid var(--theme-input-border, #cbdcde);
  border-radius: 8rpx;
  background: var(--theme-input-bg, #fff);
  font-size: 20rpx;
}
.fee-source-option.active .fee-source-check { color: var(--theme-accent-text, #fff); background: var(--theme-accent-solid, #4da09a); border-color: var(--theme-accent-solid, #4da09a); }
.fee-source-option.unavailable { color: #ef4444; background: rgba(239, 68, 68, 0.1); border-color: rgba(239, 68, 68, 0.3); }

.choice-grid { display: flex; gap: 12rpx; }
.choice-card {
  flex: 1 1 0;
  min-width: 0;
  padding: 16rpx 14rpx;
  background: var(--theme-card-solid, #fff);
  border: 2rpx solid var(--theme-input-border, #e5edf3);
  border-radius: 18rpx;
}
.choice-card.selected { background: var(--theme-badge-bg, #eaf6f5); border-color: var(--theme-accent-solid, #6ab0ab); }
.choice-card.selected .choice-title { color: var(--theme-badge-text, #2a6a68); }
.mode-explanation { display: block; margin-top: 14rpx; color: var(--theme-text-muted, #748996); font-size: 22rpx; line-height: 1.65; }

.transfer-input-row { display: flex; align-items: center; gap: 12rpx; flex-wrap: wrap; }
.quick-pct-chips { display: flex; gap: 8rpx; flex-wrap: wrap; }
.quick-pct-chip {
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #fff);
  border: 1.5rpx solid var(--theme-input-border, #dce7f0);
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 23rpx;
  font-weight: 700;
}
.quick-pct-chip.active { background: var(--theme-accent, #ff6b9d); border-color: transparent; color: var(--theme-accent-text, #fff); }

.day-person-select { margin: 22rpx 0 14rpx; }
.participants-heading { margin: 24rpx 0 12rpx; }
.participants-actions { display: flex; align-items: center; gap: 14rpx; }
.selected-count { color: var(--theme-text-muted, #8b9da8); font-size: 22rpx; }
.person-chips { display: flex; flex-wrap: wrap; gap: 10rpx; margin-bottom: 16rpx; }
.person-chip {
  padding: 12rpx 18rpx;
  border-radius: 999rpx;
  border: 2rpx solid var(--theme-input-border, #e3ebf0);
  color: var(--theme-text-sub, #7f929e);
  background: var(--theme-card-solid, #fff);
  font-size: 24rpx;
}
.person-chip.active { border-color: var(--theme-accent-solid, #7eb8b5); background: var(--theme-badge-bg, #edf8f7); color: var(--theme-badge-text, #2f7072); font-weight: 600; }
.person-check { margin-right: 6rpx; font-weight: 800; }

/* 百分比实时进度条 */
.percent-progress-box {
  margin: 14rpx 0 10rpx;
  padding: 14rpx 16rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #fff);
  border: 1rpx solid var(--theme-divider, #e5eef4);
}
.percent-progress-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10rpx; }
.percent-progress-label { font-size: 23rpx; font-weight: 700; color: var(--theme-text-sub, #4b6884); }
.percent-progress-label.exact { color: var(--theme-inc-color, #168659); }
.percent-progress-label.over { color: #ef4444; }
.percent-bar-track { height: 12rpx; border-radius: 999rpx; background: var(--theme-divider, #edf3f8); overflow: hidden; }
.percent-bar-fill { height: 100%; border-radius: 999rpx; background: var(--theme-accent-solid, #5b9bd5); transition: width 0.2s; }
.percent-bar-fill.exact { background: var(--theme-inc-color, #1f9d6b); }
.percent-bar-fill.over { background: #ef4444; }

/* 逐人份额卡片 + 步进器 */
.allocation-person { border-top: 1rpx solid var(--theme-divider, #e9f0f4); padding: 20rpx 0; }
.allocation-person-header { margin-bottom: 10rpx; }
.allocation-name { color: var(--theme-text-main, #334e68); font-size: 27rpx; font-weight: 700; }
.share-percent { color: var(--theme-accent-solid, #2f7a78); font-size: 23rpx; font-weight: 600; }
.fill-remain-btn {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 21rpx;
  font-weight: 700;
}
.allocation-copy { flex: 1; min-width: 0; }
.field-tip { display: block; margin-top: 4rpx; color: var(--theme-text-muted, #8a9ba5); font-size: 21rpx; line-height: 1.5; }

.stepper-box {
  display: flex;
  align-items: center;
  background: var(--theme-input-bg, #fff);
  border: 1.5rpx solid var(--theme-input-border, #d7e4ec);
  border-radius: 16rpx;
  overflow: hidden;
  height: 76rpx;
}
.stepper-btn {
  width: 64rpx;
  height: 76rpx;
  line-height: 74rpx;
  text-align: center;
  background: var(--theme-surface-soft, #f1f6fa);
  color: var(--theme-text-sub, #4b6884);
  font-size: 32rpx;
  font-weight: 700;
}
.stepper-btn.plus { background: var(--theme-badge-bg, #fff0f6); color: var(--theme-badge-text, #d64580); }
.stepper-input {
  width: 80rpx;
  height: 76rpx;
  line-height: 76rpx;
  text-align: center;
  font-size: 28rpx;
  font-weight: 700;
  color: var(--theme-text-main, #243b53);
}
.stepper-unit { font-size: 22rpx; color: var(--theme-text-muted, #8499a6); padding-right: 10rpx; }

.number-box {
  display: flex;
  align-items: center;
  flex: 0 0 164rpx;
  padding: 0 14rpx;
  height: 78rpx;
  border-radius: 16rpx;
  background: var(--theme-input-bg, #fff);
  border: 1.5rpx solid var(--theme-input-border, #dbe5eb);
}
.number-input { flex: 1; width: 0; height: 76rpx; line-height: 76rpx; font-size: 29rpx; font-weight: 700; color: var(--theme-text-main, #243b53); text-align: center; }
.number-unit { flex-shrink: 0; font-size: 23rpx; color: var(--theme-text-muted, #8499a6); margin-left: 6rpx; }
.transfer-percent { flex: 0 0 176rpx; }
.day-formula { margin: 10rpx 0; color: var(--theme-text-sub, #5b8191); }
.subtle-link { display: inline-block; color: var(--theme-accent-solid, #5a7c9a); font-size: 23rpx; padding: 6rpx 0; }
.allocation-example { display: block; margin-top: 10rpx; color: var(--theme-text-muted, #7b8f9c); font-size: 22rpx; line-height: 1.6; }

.allocation-summary { background: var(--theme-pill-bg, #edf7f6); padding: 18rpx; border-radius: 16rpx; margin-top: 8rpx; }
.allocation-summary.invalid { background: rgba(239, 68, 68, 0.12); }
.summary-title { display: block; color: var(--theme-text-main, #2f7072); font-size: 24rpx; font-weight: 700; line-height: 1.55; }
.summary-note { display: block; color: var(--theme-text-muted, #7a919c); font-size: 21rpx; line-height: 1.55; margin-top: 6rpx; }
.remainder-tip { color: #d97706; font-size: 23rpx; line-height: 1.65; padding-top: 16rpx; }
.remainder-button,
.add-step-button {
  width: 100%;
  margin: 16rpx 0 0;
  padding: 16rpx;
  border-radius: 16rpx;
  border: 1.5rpx dashed var(--theme-accent-solid, #9ec2ca);
  background: var(--theme-surface-soft, #fff);
  color: var(--theme-accent-solid, #2f7a78);
  font-size: 25rpx;
  font-weight: 600;
  line-height: 1.5;
}
.remainder-button::after,
.add-step-button::after { border: none; }

/* 方案完整度条 */
.completeness-bar {
  margin-top: 20rpx;
  padding: 16rpx 18rpx;
  border-radius: 16rpx;
  background: rgba(245, 158, 11, 0.14);
  color: #d97706;
  font-size: 23rpx;
  font-weight: 600;
}
.completeness-bar.complete { background: rgba(16, 185, 129, 0.14); color: var(--theme-inc-color, #168659); }
.completeness-warn-row { display: flex; justify-content: space-between; align-items: center; gap: 12rpx; }
.completeness-text { flex: 1; line-height: 1.45; }
.completeness-action { color: #d97706; font-weight: 800; flex-shrink: 0; }

/* 试算卡片 */
.preview-card { border: 2rpx solid var(--theme-card-border, rgba(100, 176, 189, 0.28)); }
.preview-head-row { display: flex; justify-content: space-between; align-items: flex-start; gap: 12rpx; }
.quick-trial-pill {
  padding: 10rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d64580);
  font-size: 22rpx;
  font-weight: 700;
  flex-shrink: 0;
}
.preview-inputs-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 14rpx;
  margin-bottom: 16rpx;
}
.preview-fee-item {
  background: var(--theme-input-bg, #f8fafc);
  border: 1.5rpx solid var(--theme-input-border, #e3edf5);
  border-radius: 18rpx;
  padding: 14rpx 16rpx;
}
.preview-fee-label {
  display: block;
  font-size: 22rpx;
  color: var(--theme-text-sub, #5a7c9a);
  font-weight: 600;
  margin-bottom: 8rpx;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.preview-money-box { display: flex; align-items: center; gap: 6rpx; }
.preview-currency { font-size: 26rpx; font-weight: 800; color: var(--theme-accent-solid, #ff6b9d); }
.preview-money-input { flex: 1; width: 0; font-size: 30rpx; font-weight: 800; color: var(--theme-text-main, #243b53); }
.trial-button {
  width: 100%;
  background: var(--theme-badge-bg, #eef8f7);
  color: var(--theme-badge-text, #2f7a78);
  border: 1.5rpx solid var(--theme-divider, #b7dedb);
  font-size: 27rpx;
  margin-top: 8rpx;
}
.preview-result-box { margin-top: 18rpx; }
.preview-summary {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: var(--theme-pill-bg, #edf7f5);
  padding: 16rpx 18rpx;
  border-radius: 16rpx;
  color: var(--theme-text-main, #2f7072);
  font-size: 24rpx;
  margin-bottom: 14rpx;
}
.preview-total-val { font-weight: 800; font-size: 26rpx; }
.result-bar-row { padding: 10rpx 4rpx; }
.result-bar-top { display: flex; justify-content: space-between; align-items: baseline; margin-bottom: 8rpx; }
.result-label { font-size: 26rpx; font-weight: 600; color: var(--theme-text-main, #334e68); }
.result-value { font-size: 27rpx; font-weight: 800; color: var(--theme-text-main, #243b53); }
.result-pct { font-size: 21rpx; font-weight: 500; color: var(--theme-text-muted, #7c95aa); margin-left: 6rpx; }
.result-track { height: 12rpx; border-radius: 999rpx; background: var(--theme-divider, #edf3f8); overflow: hidden; }
.result-fill { height: 100%; border-radius: 999rpx; background: var(--theme-accent, linear-gradient(90deg, #ff7eb3 0%, #ff9a9e 100%)); }

/* 按钮与固定吸底操作栏 */
.btn {
  flex: 1;
  border-radius: 999rpx;
  font-size: 29rpx;
  font-weight: 700;
  border: none;
  min-height: 84rpx;
  line-height: 84rpx;
  padding: 0 24rpx;
}
.btn::after { border: none; }
.btn.small { min-height: 76rpx; line-height: 76rpx; font-size: 26rpx; }
.btn-primary {
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  color: var(--theme-accent-text, #fff);
  box-shadow: 0 8rpx 20rpx rgba(15, 23, 42, 0.18);
}
.btn-secondary {
  background: var(--theme-surface-soft, #eef7f7);
  color: var(--theme-accent-solid, #2f7a78);
  border: 1.5rpx dashed var(--theme-accent-solid, #a7d0cd);
}
.error { display: block; color: #ef4444; font-size: 25rpx; margin: 12rpx 0; }
.form-error { padding: 18rpx 20rpx; background: rgba(239, 68, 68, 0.12); border-radius: 18rpx; }
.delete-calculator { display: block; text-align: center; color: #ef4444; font-size: 25rpx; margin-top: 12rpx; padding: 16rpx; }

.sticky-wizard-footer {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 80;
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 18rpx 24rpx calc(18rpx + env(safe-area-inset-bottom));
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.94));
  border-top: 1rpx solid var(--theme-divider, rgba(90, 124, 154, 0.12));
  box-shadow: 0 -8rpx 26rpx rgba(15, 23, 42, 0.14);
}
.back-step-button {
  flex: 0 0 168rpx;
  padding: 0 16rpx;
  background: var(--theme-surface-soft, #f1f5f9);
  color: var(--theme-text-sub, #5a7c9a);
  font-size: 27rpx;
  font-weight: 700;
  line-height: 84rpx;
  height: 84rpx;
  border-radius: 999rpx;
}
.back-step-button::after { border: none; }
.save-calculator-button { box-shadow: 0 10rpx 24rpx rgba(15, 23, 42, 0.2); }

/* 口述规则录音悬浮层 */
.recording-overlay {
  position: fixed;
  inset: 0;
  z-index: 300;
  background: rgba(15, 23, 42, 0.62);
  display: flex;
  align-items: center;
  justify-content: center;
}
.recording-box {
  width: 540rpx;
  background: var(--theme-card-solid, #fff);
  color: var(--theme-text-main, #243b53);
  border-radius: 32rpx;
  padding: 44rpx 36rpx 36rpx;
  text-align: center;
}
.recording-mic-circle {
  width: 120rpx;
  height: 120rpx;
  margin: 0 auto 18rpx;
  border-radius: 50%;
  background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%));
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 12rpx 28rpx rgba(15, 23, 42, 0.25);
}
.recording-mic-circle.warning { background: linear-gradient(135deg, #f59e0b 0%, #ef4444 100%); }
.recording-title { display: block; font-size: 34rpx; font-weight: 800; color: var(--theme-accent-solid, #ff5c8d); }
.recording-countdown { display: block; margin-top: 12rpx; font-size: 25rpx; font-weight: 700; color: #ef4444; }
.recording-hint { display: block; margin-top: 14rpx; font-size: 24rpx; color: var(--theme-text-muted, #7a93aa); line-height: 1.5; }
.recording-actions { display: flex; gap: 20rpx; margin-top: 32rpx; }
.rec-cancel,
.rec-done {
  flex: 1;
  height: 76rpx;
  line-height: 76rpx;
  border-radius: 999rpx;
  font-size: 28rpx;
  font-weight: 700;
}
.rec-cancel { background: var(--theme-surface-soft, #f1f5f9); color: var(--theme-text-sub, #5a7c9a); }
.rec-done { background: var(--theme-accent, linear-gradient(135deg, #ff7eb3 0%, #ff9a9e 100%)); color: var(--theme-accent-text, #fff); }
</style>
