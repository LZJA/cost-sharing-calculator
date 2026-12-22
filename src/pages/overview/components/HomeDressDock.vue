<template>
  <view v-if="visible" class="dk-wrap">
    <view class="dk-handle"></view>

    <!-- 紧凑实时子面板（上半屏始终露出真实首页画布） -->
    <view v-if="activeTab" class="dk-panel">
      <!-- 画布态 ⓪：风格整套主题（一键套用配色 + 排布 + 专属贴纸与记账钮） -->
      <template v-if="!selectedCard && activeTab === 'official'">
        <view class="dk-panel-head">
          <text class="dk-panel-title">风格整套主题 · 一键换肤（支持撤销）</text>
          <text class="dk-panel-close" @tap="activeTab = ''">收起</text>
        </view>
        <scroll-view class="dk-suite-scroll" scroll-x :show-scrollbar="false">
          <view class="dk-suite-row">
            <view
              v-for="pack in officialPacks"
              :key="pack.key"
              class="dk-official-card"
              :class="{ active: activeOfficialKey === pack.key }"
              @tap="$emit('apply-official-pack', pack)"
            >
              <view class="dk-official-cover" :style="{ background: pack.bg }">
                <image class="dk-official-poster" :src="pack.posterThumb" mode="aspectFill" lazy-load webp />
                <view class="dk-official-fab" :style="{ background: pack.cardSolid }">
                  <image class="dk-official-fab-img" :src="pack.fabThumb" mode="aspectFit" lazy-load webp />
                </view>
                <view class="dk-official-cat">
                  <text>{{ pack.category }}</text>
                </view>
                <view v-if="!checkPackUnlocked(pack)" class="dk-official-lock">
                  <text>🔒 1券</text>
                </view>
              </view>
              <text class="dk-suite-name">{{ pack.name }}</text>
              <text class="dk-suite-tag">{{ pack.badge }}</text>
            </view>
          </view>
        </scroll-view>
      </template>

      <!-- 画布态 ①：纯个性布局推荐（不改变当前色系，点击自动滚动居中） -->
      <template v-else-if="!selectedCard && activeTab === 'suites'">
        <view class="dk-panel-head">
          <text class="dk-panel-title">个性布局推荐 · 仅换排布不改色系</text>
          <text class="dk-panel-close" @tap="activeTab = ''">收起</text>
        </view>
        <scroll-view
          class="dk-suite-scroll"
          scroll-x
          :scroll-left="suiteScrollLeft"
          scroll-with-animation
          :show-scrollbar="false"
          @scroll="onSuiteScroll"
        >
          <view class="dk-suite-row">
            <view
              v-for="(s, idx) in HOME_STYLE_SUITES"
              :key="s.key"
              :id="'dk-suite-' + idx"
              class="dk-suite-card"
              :class="{ active: activeSuiteKey === s.key }"
              @tap="handleSelectSuite(s, idx)"
            >
              <view class="dk-mini-grid">
                <view
                  v-for="(blk, bIdx) in s.miniBlocks || []"
                  :key="bIdx"
                  class="dk-mb"
                  :class="blk.tone === 'accent' ? 'tone-accent' : 'tone-card'"
                  :style="{
                    gridColumn: `span ${blk.cols}`,
                    gridRow: `span ${blk.rows}`,
                    height: blk.rows > 1 ? '43rpx' : '19rpx',
                  }"
                ></view>
              </view>
              <text class="dk-suite-name">{{ s.name }}</text>
              <text class="dk-suite-tag">{{ s.tag }}</text>
            </view>
          </view>
        </scroll-view>
      </template>

      <!-- 单卡态 ①：贴图 & 自动取色魔法条 -->
      <template v-else-if="selectedCard && activeTab === 'image'">
        <view class="dk-panel-head">
          <text class="dk-panel-title">「{{ cardLabel }}」背景图与智能取色</text>
          <text class="dk-panel-close" @tap="activeTab = ''">收起</text>
        </view>

        <!-- 传图自动提取专属配色魔法条 -->
        <view v-if="extractedPalette" class="dk-extract-card">
          <view class="dk-extract-top">
            <view class="dk-extract-title-row">
              <AppIcon name="sparkles" :color="accentColor" :size="24" raw-color />
              <text class="dk-extract-title">已从图片提取专属配色</text>
            </view>
            <view class="dk-extract-btn" @tap="$emit('apply-extracted-all', extractedPalette)">
              <text>一键配全屏</text>
            </view>
          </view>
          <view class="dk-extract-swatches">
            <view
              class="dk-ex-dot"
              :style="{ background: extractedPalette.bgColor, color: extractedPalette.isDark ? '#fff' : '#334155' }"
              @tap="$emit('apply-extracted-part', { part: 'bg', palette: extractedPalette })"
            >
              <text>页背景</text>
            </view>
            <view
              class="dk-ex-dot"
              :style="{ background: extractedPalette.accentColor, color: '#fff' }"
              @tap="$emit('apply-extracted-part', { part: 'accent', palette: extractedPalette })"
            >
              <text>强调色</text>
            </view>
            <view
              class="dk-ex-dot"
              :style="{ background: extractedPalette.cardBg, color: extractedPalette.isDark ? '#fff' : '#334155' }"
              @tap="$emit('apply-extracted-part', { part: 'card', palette: extractedPalette })"
            >
              <text>卡底色</text>
            </view>
            <view
              class="dk-ex-dot"
              :style="{ background: extractedPalette.softCardBg, color: extractedPalette.isDark ? '#fff' : '#334155' }"
              @tap="$emit('apply-extracted-part', { part: 'softCard', palette: extractedPalette })"
            >
              <text>高亮卡</text>
            </view>
          </view>
        </view>

        <view class="dk-img-actions">
          <view class="dk-action-pill primary" @tap="$emit('pick-image', selectedCard)">
            <AppIcon name="image" :color="accentText" :size="24" raw-color />
            <text>{{ selectedCard.bgImage ? "相册换图（含GIF）" : "上传相册图（含GIF）" }}</text>
          </view>
          <view
            v-if="selectedCard.bgImage"
            class="dk-action-pill danger"
            @tap="$emit('clear-image', selectedCard)"
          >
            <text>清除图</text>
          </view>
        </view>

        <!-- 内置主题图库：一键为任意大卡/小卡套用图文背景、GIF动图或卡通贴纸 -->
        <view class="dk-lib-box">
          <view class="dk-lib-head">
            <text class="dk-lib-title">主题素材库 · 一键套用</text>
            <view class="dk-lib-tabs">
              <view
                class="dk-lib-tab"
                :class="{ active: assetLibTab === 'bg' }"
                @tap.stop="assetLibTab = 'bg'"
              >
                <text>图文背景</text>
              </view>
              <view
                class="dk-lib-tab"
                :class="{ active: assetLibTab === 'sticker' }"
                @tap.stop="assetLibTab = 'sticker'"
              >
                <text>卡通贴纸</text>
              </view>
            </view>
          </view>
          <scroll-view class="dk-lib-scroll" scroll-x :show-scrollbar="false">
            <view class="dk-lib-row">
              <view
                v-for="item in activeLibItems"
                :key="item.id"
                class="dk-lib-item"
                :class="{
                  'is-sticker': assetLibTab === 'sticker',
                  active: (selectedCard.bgImage || '') === item.url,
                }"
                @tap.stop="$emit('apply-theme-asset', item)"
              >
                <view class="dk-lib-thumb-wrap" :class="{ 'is-sticker': assetLibTab === 'sticker' }">
                  <image
                    class="dk-lib-thumb"
                    :src="item.thumb"
                    :mode="assetLibTab === 'sticker' ? 'aspectFit' : 'aspectFill'"
                    :webp="!item.isGif"
                    lazy-load
                  />
                  <view v-if="item.tag" class="dk-lib-badge" :class="{ gif: item.isGif }">
                    <text>{{ item.tag }}</text>
                  </view>
                </view>
                <text class="dk-lib-name">{{ item.label }}</text>
              </view>
            </view>
          </scroll-view>
        </view>

        <!-- 贴图摆法 & 精细图片工坊（支持铺满缩放平移 / 自由贴纸位置大小圆角透明度，实时预览） -->
        <template v-if="selectedCard.bgImage">
          <view class="dk-mode-seg">
            <view
              class="dk-mode-opt"
              :class="{ active: !isStickerMode }"
              @tap.stop="switchImageMode('cover')"
            >
              <text>铺满图文背景</text>
            </view>
            <view
              class="dk-mode-opt"
              :class="{ active: isStickerMode }"
              @tap.stop="switchImageMode('sticker')"
            >
              <text>自由贴纸</text>
            </view>
          </view>

          <scroll-view class="dk-img-studio-scroll" scroll-y>
            <!-- 模式 A：整卡铺满（图文观感预设 + 焦点快捷锚点 + 缩放 + XY 平移 + 图片透明 + 文字遮罩） -->
            <template v-if="!isStickerMode">
              <view class="dk-mood-row">
                <view
                  v-for="m in COVER_MOOD_PRESETS"
                  :key="m.key"
                  class="dk-mood-chip"
                  :class="{ active: isCoverMoodActive(m) }"
                  @tap.stop="applyCoverMood(m)"
                >
                  <text>{{ m.label }}</text>
                </view>
              </view>

              <view class="dk-anchor-row">
                <view
                  v-for="a in COVER_ANCHORS"
                  :key="a.key"
                  class="dk-anchor-chip"
                  :class="{ active: isAnchorActive(a) }"
                  @tap="applyAnchor(a)"
                >
                  <text>{{ a.label }}</text>
                </view>
              </view>

              <view class="dk-slider-row">
                <text class="dk-slider-lbl">画面缩放 {{ Math.round(Number(selectedCard.bgScale ?? 100)) }}%</text>
                <slider
                  class="dk-slider"
                  :value="Math.round(Number(selectedCard.bgScale ?? 100))"
                  :min="100"
                  :max="200"
                  :block-size="18"
                  :activeColor="accentColor"
                  @changing="(e) => $emit('live-patch-card', { bgScale: Number(e.detail.value) })"
                  @change="(e) => $emit('patch-card', { bgScale: Number(e.detail.value) })"
                />
              </view>

              <view class="dk-slider-row">
                <text class="dk-slider-lbl">水平焦点 {{ Math.round(Number(selectedCard.bgPosX ?? 50)) }}%</text>
                <slider
                  class="dk-slider"
                  :value="Math.round(Number(selectedCard.bgPosX ?? 50))"
                  :min="0"
                  :max="100"
                  :block-size="18"
                  :activeColor="accentColor"
                  @changing="(e) => $emit('live-patch-card', { bgPosX: Number(e.detail.value) })"
                  @change="(e) => $emit('patch-card', { bgPosX: Number(e.detail.value) })"
                />
              </view>

              <view class="dk-slider-row">
                <text class="dk-slider-lbl">垂直焦点 {{ Math.round(Number(selectedCard.bgPosY ?? 50)) }}%</text>
                <slider
                  class="dk-slider"
                  :value="Math.round(Number(selectedCard.bgPosY ?? 50))"
                  :min="0"
                  :max="100"
                  :block-size="18"
                  :activeColor="accentColor"
                  @changing="(e) => $emit('live-patch-card', { bgPosY: Number(e.detail.value) })"
                  @change="(e) => $emit('patch-card', { bgPosY: Number(e.detail.value) })"
                />
              </view>

              <view class="dk-slider-row">
                <text class="dk-slider-lbl">图片不透明 {{ Math.round(Number(selectedCard.bgImageOpacity ?? 100)) }}%</text>
                <slider
                  class="dk-slider"
                  :value="Math.round(Number(selectedCard.bgImageOpacity ?? 100))"
                  :min="20"
                  :max="100"
                  :block-size="18"
                  :activeColor="accentColor"
                  @changing="(e) => $emit('live-patch-card', { bgImageOpacity: Number(e.detail.value) })"
                  @change="(e) => $emit('patch-card', { bgImageOpacity: Number(e.detail.value) })"
                />
              </view>

              <view class="dk-slider-row">
                <text class="dk-slider-lbl">文字清晰遮罩 {{ Math.round(Number(selectedCard.bgMask ?? 10)) }}%</text>
                <slider
                  class="dk-slider"
                  :value="Math.round(Number(selectedCard.bgMask ?? 10))"
                  :min="0"
                  :max="75"
                  :block-size="18"
                  :activeColor="accentColor"
                  @changing="(e) => $emit('live-patch-card', { bgMask: Number(e.detail.value) })"
                  @change="(e) => $emit('patch-card', { bgMask: Number(e.detail.value) })"
                />
              </view>
            </template>

            <!-- 模式 B：自由贴纸（快捷停靠 + 圆角形状 + 贴纸大小 + XY 位置 + 透明度） -->
            <template v-else>
              <view class="dk-anchor-row">
                <view
                  v-for="a in STICKER_ANCHORS"
                  :key="a.key"
                  class="dk-anchor-chip"
                  :class="{ active: isAnchorActive(a) }"
                  @tap="applyAnchor(a)"
                >
                  <text>{{ a.label }}</text>
                </view>
              </view>

              <view class="dk-radius-row">
                <text class="dk-mini-lbl">形状</text>
                <view class="dk-radius-chips">
                  <view
                    v-for="r in STICKER_RADIUS_OPTIONS"
                    :key="r.key"
                    class="dk-anchor-chip"
                    :class="{ active: Number(selectedCard.bgRadius ?? 20) === r.key }"
                    @tap="$emit('patch-card', { bgRadius: r.key })"
                  >
                    <text>{{ r.label }}</text>
                  </view>
                </view>
              </view>

              <view class="dk-slider-row">
                <text class="dk-slider-lbl">贴纸大小 {{ Math.round(Number(selectedCard.bgScale ?? 52)) }}%</text>
                <slider
                  class="dk-slider"
                  :value="Math.round(Number(selectedCard.bgScale ?? 52))"
                  :min="22"
                  :max="96"
                  :block-size="18"
                  :activeColor="accentColor"
                  @changing="(e) => $emit('live-patch-card', { bgScale: Number(e.detail.value) })"
                  @change="(e) => $emit('patch-card', { bgScale: Number(e.detail.value) })"
                />
              </view>

              <view class="dk-slider-row">
                <text class="dk-slider-lbl">左右位置 {{ Math.round(Number(selectedCard.bgPosX ?? 86)) }}%</text>
                <slider
                  class="dk-slider"
                  :value="Math.round(Number(selectedCard.bgPosX ?? 86))"
                  :min="0"
                  :max="100"
                  :block-size="18"
                  :activeColor="accentColor"
                  @changing="(e) => $emit('live-patch-card', { bgPosX: Number(e.detail.value) })"
                  @change="(e) => $emit('patch-card', { bgPosX: Number(e.detail.value) })"
                />
              </view>

              <view class="dk-slider-row">
                <text class="dk-slider-lbl">上下位置 {{ Math.round(Number(selectedCard.bgPosY ?? 86)) }}%</text>
                <slider
                  class="dk-slider"
                  :value="Math.round(Number(selectedCard.bgPosY ?? 86))"
                  :min="0"
                  :max="100"
                  :block-size="18"
                  :activeColor="accentColor"
                  @changing="(e) => $emit('live-patch-card', { bgPosY: Number(e.detail.value) })"
                  @change="(e) => $emit('patch-card', { bgPosY: Number(e.detail.value) })"
                />
              </view>

              <view class="dk-slider-row">
                <text class="dk-slider-lbl">贴纸不透明 {{ Math.round(Number(selectedCard.bgImageOpacity ?? 100)) }}%</text>
                <slider
                  class="dk-slider"
                  :value="Math.round(Number(selectedCard.bgImageOpacity ?? 100))"
                  :min="20"
                  :max="100"
                  :block-size="18"
                  :activeColor="accentColor"
                  @changing="(e) => $emit('live-patch-card', { bgImageOpacity: Number(e.detail.value) })"
                  @change="(e) => $emit('patch-card', { bgImageOpacity: Number(e.detail.value) })"
                />
              </view>
            </template>
          </scroll-view>
        </template>
      </template>

      <!-- 单卡态 ②：单卡配色 + 自由色盘自定义背景/文字色 + 一键同步到全部卡片 -->
      <template v-else-if="selectedCard && activeTab === 'color'">
        <view class="dk-panel-head">
          <text class="dk-panel-title">「{{ cardLabel }}」配色</text>
          <view class="dk-sync-all-btn" @tap="$emit('sync-style-all', selectedCard)">
            <AppIcon name="wand" :color="accentColor" :size="22" raw-color />
            <text>同步配色到全部卡</text>
          </view>
        </view>

        <view class="dk-sub-row first">
          <text class="dk-mini-lbl">底色</text>
          <scroll-view
            class="dk-color-scroll dk-bg-color-scroll flex1"
            scroll-x
            scroll-with-animation
            :scroll-left="bgColorScrollLeft"
            :show-scrollbar="false"
            @scroll="onBgColorScroll"
          >
            <view class="dk-swatch-row">
              <!-- 自由色盘入口 -->
              <view
                id="dk-bg-sw-custom"
                class="dk-swatch rainbow"
                :class="{ active: customColorTarget === 'bg' || isCustomCardBg }"
                @tap.stop="toggleCustomColorPad('bg')"
              >
                <view
                  v-if="isCustomCardBg"
                  class="dk-rainbow-inner"
                  :style="{ background: selectedCard.bgColor }"
                ></view>
                <AppIcon v-else name="palette" color="#ffffff" :size="24" raw-color />
              </view>
              <view
                v-for="(hex, idx) in QUICK_CARD_BG_COLORS"
                :key="hex || 'auto'"
                :id="'dk-bg-sw-' + idx"
                class="dk-swatch"
                :class="{ active: (selectedCard.bgColor || '') === hex, auto: !hex }"
                :style="hex ? { background: hex } : {}"
                @tap.stop="pickPresetCardColor('bgColor', hex, idx)"
              >
                <text v-if="!hex" class="dk-auto-txt">默</text>
              </view>
            </view>
          </scroll-view>
        </view>

        <view class="dk-sub-row">
          <text class="dk-mini-lbl">字色</text>
          <scroll-view
            class="dk-color-scroll dk-text-color-scroll flex1"
            scroll-x
            scroll-with-animation
            :scroll-left="textColorScrollLeft"
            :show-scrollbar="false"
            @scroll="onTextColorScroll"
          >
            <view class="dk-swatch-row compact">
              <!-- 自由色盘入口 -->
              <view
                id="dk-tx-sw-custom"
                class="dk-swatch sm rainbow"
                :class="{ active: customColorTarget === 'text' || isCustomCardText }"
                @tap.stop="toggleCustomColorPad('text')"
              >
                <view
                  v-if="isCustomCardText"
                  class="dk-rainbow-inner sm"
                  :style="{ background: selectedCard.textColor }"
                ></view>
                <AppIcon v-else name="palette" color="#ffffff" :size="20" raw-color />
              </view>
              <view
                v-for="(hex, idx) in QUICK_CARD_TEXT_COLORS"
                :key="hex || 'auto-t'"
                :id="'dk-tx-sw-' + idx"
                class="dk-swatch sm"
                :class="{ active: (selectedCard.textColor || '') === hex, auto: !hex }"
                :style="hex ? { background: hex } : {}"
                @tap.stop="pickPresetCardColor('textColor', hex, idx)"
              >
                <text v-if="!hex" class="dk-auto-txt">自</text>
              </view>
            </view>
          </scroll-view>
        </view>

        <!-- 展开自由色盘（支持卡片背景色 / 文字色实时自定义） -->
        <HsvColorPad
          v-if="customColorTarget === 'bg'"
          :model-value="selectedCard.bgColor || ''"
          :fallback-hex="accentColor"
          title="自定义卡片背景色"
          @changing="(hex) => $emit('live-patch-card', { bgColor: hex })"
          @change="(hex) => $emit('patch-card', { bgColor: hex })"
          @close="customColorTarget = ''"
        />
        <HsvColorPad
          v-else-if="customColorTarget === 'text'"
          :model-value="selectedCard.textColor || ''"
          fallback-hex="#2F4860"
          title="自定义卡片文字色"
          @changing="(hex) => $emit('live-patch-card', { textColor: hex })"
          @change="(hex) => $emit('patch-card', { textColor: hex })"
          @close="customColorTarget = ''"
        />

        <view v-if="!customColorTarget" class="dk-slider-row">
          <text class="dk-slider-lbl">底色不透明 {{ Math.round(Number(selectedCard.bgOpacity ?? 94)) }}%</text>
          <slider
            class="dk-slider"
            :value="Math.round(Number(selectedCard.bgOpacity ?? 94))"
            :min="20"
            :max="100"
            :block-size="18"
            :activeColor="accentColor"
            @changing="(e) => $emit('live-patch-card', { bgOpacity: Number(e.detail.value) })"
            @change="(e) => $emit('patch-card', { bgOpacity: Number(e.detail.value) })"
          />
        </view>
      </template>
    </view>

    <!-- 多页卡片子页切换条（每页独立背景图与配色） -->
    <view v-if="selectedCard && selectedSlides.length > 1" class="dk-slide-strip">
      <text class="dk-slide-lbl">装扮子页</text>
      <scroll-view class="dk-slide-scroll" scroll-x :show-scrollbar="false">
        <view class="dk-slide-row">
          <view
            v-for="(sl, sIdx) in selectedSlides"
            :key="sl.key"
            class="dk-slide-chip"
            :class="{ active: sIdx === activeSlideIndex }"
            @tap="$emit('select-slide', sIdx)"
          >
            <text>{{ sIdx + 1 }}/{{ selectedSlides.length }} {{ sl.shortTitle || sl.bookName || sl.label || "页" }}</text>
          </view>
        </view>
      </scroll-view>
    </view>

    <!-- 底部主 Dock 栏：随是否选中卡片自动切换 -->
    <view v-if="selectedCard" class="dk-bar cols-4">
      <view
        class="dk-btn"
        :class="{ active: activeTab === 'image' }"
        @tap="toggleTab('image')"
      >
        <view class="dk-btn-ic">
          <AppIcon name="image" :color="activeTab === 'image' ? accentColor : iconMuted" :size="34" />
        </view>
        <text class="dk-btn-txt">贴图取色</text>
      </view>
      <view
        class="dk-btn"
        :class="{ active: activeTab === 'color' }"
        @tap="toggleTab('color')"
      >
        <view class="dk-btn-ic">
          <AppIcon name="palette" :color="activeTab === 'color' ? accentColor : iconMuted" :size="34" />
        </view>
        <text class="dk-btn-txt">卡配色</text>
      </view>
      <view class="dk-btn" @tap="$emit('cycle-span', selectedCard)">
        <view class="dk-btn-ic">
          <AppIcon name="grid" :color="iconMuted" :size="34" />
        </view>
        <text class="dk-btn-txt">格数·{{ currentSpanShort }}</text>
      </view>
      <view class="dk-btn" @tap="$emit('open-content-editor', selectedCard)">
        <view class="dk-btn-ic">
          <AppIcon name="sliders" :color="iconMuted" :size="34" />
        </view>
        <text class="dk-btn-txt">卡内内容</text>
      </view>
    </view>

    <view v-else class="dk-bar cols-4">
      <view
        class="dk-btn"
        :class="{ active: activeTab === 'official' }"
        @tap="toggleTab('official')"
      >
        <view class="dk-btn-ic">
          <AppIcon name="sparkles" :color="activeTab === 'official' ? accentColor : iconMuted" :size="34" />
        </view>
        <text class="dk-btn-txt">风格主题</text>
      </view>
      <view
        class="dk-btn"
        :class="{ active: activeTab === 'suites' }"
        @tap="toggleTab('suites')"
      >
        <view class="dk-btn-ic">
          <AppIcon name="layout" :color="activeTab === 'suites' ? accentColor : iconMuted" :size="34" />
        </view>
        <text class="dk-btn-txt">布局推荐</text>
      </view>
      <view class="dk-btn" @tap="$emit('open-bg-picker')">
        <view class="dk-btn-ic">
          <AppIcon name="palette" :color="accentColor" :size="34" />
        </view>
        <text class="dk-btn-txt">全局背景色</text>
      </view>
      <view class="dk-btn" @tap="$emit('open-add-sheet')">
        <view class="dk-btn-ic">
          <AppIcon name="plus" :color="iconMuted" :size="34" :stroke-width="2.3" />
        </view>
        <text class="dk-btn-txt">加卡片/钮</text>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, getCurrentInstance, nextTick, ref, watch } from "vue";
import AppIcon from "@/components/AppIcon/AppIcon.vue";
import HsvColorPad from "@/components/HsvColorPad/HsvColorPad.vue";
import { useScrollCenter } from "@/utils/scrollCenter.js";
import {
  CARD_TYPE_CATALOG,
  HOME_STYLE_SUITES,
  QUICK_CARD_BG_COLORS,
  QUICK_CARD_TEXT_COLORS,
  STICKER_RADIUS_OPTIONS,
  getSpanMeta,
} from "@/utils/homeLayout.js";
import { listOfficialImageAssets, useOfficialThemeCatalog } from "@/utils/officialThemes.js";
import { useThemeEntitlements } from "@/utils/referral.js";

const { previews: officialPacks } = useOfficialThemeCatalog();
const { checkPackUnlocked } = useThemeEntitlements();

const instance = getCurrentInstance();

const props = defineProps({
  visible: { type: Boolean, default: false },
  selectedCard: { type: Object, default: null },
  selectedSlides: { type: Array, default: () => [] },
  activeSlideIndex: { type: Number, default: 0 },
  activeSuiteKey: { type: String, default: "" },
  activeOfficialKey: { type: String, default: "" },
  extractedPalette: { type: Object, default: null },
  accentColor: { type: String, default: "#ff5c93" },
  accentText: { type: String, default: "#ffffff" },
  iconMuted: { type: String, default: "#5a7c9a" },
});

const emit = defineEmits([
  "apply-suite",
  "apply-official-pack",
  "apply-theme-asset",
  "open-bg-picker",
  "open-add-sheet",
  "pick-image",
  "clear-image",
  "patch-card",
  "live-patch-card",
  "select-slide",
  "sync-style-all",
  "cycle-span",
  "open-content-editor",
  "apply-extracted-all",
  "apply-extracted-part",
]);

const COVER_MOOD_PRESETS = [
  { key: "vivid", label: "原图鲜明", opacity: 100, mask: 0 },
  { key: "soft", label: "柔光图文", opacity: 94, mask: 14 },
  { key: "watermark", label: "淡雅水印", opacity: 48, mask: 12 },
  { key: "contrast", label: "护眼高对比", opacity: 90, mask: 38 },
];

const assetLibTab = ref("bg"); // "bg" | "sticker"
const officialAssetLib = computed(() => listOfficialImageAssets(props.activeOfficialKey));
const activeLibItems = computed(() =>
  assetLibTab.value === "sticker"
    ? officialAssetLib.value.stickers
    : officialAssetLib.value.backgrounds
);

const isCoverMoodActive = (m) => {
  const op = Math.round(Number(props.selectedCard?.bgImageOpacity ?? 100));
  const mk = Math.round(Number(props.selectedCard?.bgMask ?? 10));
  return Math.abs(op - m.opacity) <= 6 && Math.abs(mk - m.mask) <= 6;
};

const applyCoverMood = (m) => {
  emit("patch-card", { bgImageOpacity: m.opacity, bgMask: m.mask });
};

const COVER_ANCHORS = [
  { key: "center", label: "居中", x: 50, y: 50 },
  { key: "top", label: "偏上", x: 50, y: 12 },
  { key: "bottom", label: "偏下", x: 50, y: 88 },
  { key: "left", label: "偏左", x: 12, y: 50 },
  { key: "right", label: "偏右", x: 88, y: 50 },
];

const STICKER_ANCHORS = [
  { key: "center", label: "居中", x: 50, y: 50 },
  { key: "br", label: "右下", x: 94, y: 94 },
  { key: "bl", label: "左下", x: 6, y: 94 },
  { key: "tr", label: "右上", x: 94, y: 6 },
  { key: "tl", label: "左上", x: 6, y: 6 },
];

const isStickerMode = computed(() => {
  const fit = String(props.selectedCard?.bgFit || "cover");
  return fit === "sticker" || fit.startsWith("sticker");
});

const switchImageMode = (mode) => {
  if (mode === "sticker") {
    emit("patch-card", {
      bgFit: "sticker",
      bgScale: 52,
      bgPosX: 88,
      bgPosY: 88,
      bgRadius: Number(props.selectedCard?.bgRadius ?? 20),
    });
  } else {
    emit("patch-card", {
      bgFit: "cover",
      bgScale: 100,
      bgPosX: 50,
      bgPosY: 50,
    });
  }
};

const isAnchorActive = (a) => {
  const curX = Math.round(Number(props.selectedCard?.bgPosX ?? 50));
  const curY = Math.round(Number(props.selectedCard?.bgPosY ?? 50));
  return Math.abs(curX - a.x) <= 6 && Math.abs(curY - a.y) <= 6;
};

const applyAnchor = (a) => {
  emit("patch-card", { bgPosX: a.x, bgPosY: a.y });
};

const activeTab = ref("suites");
const customColorTarget = ref(""); // "" | "bg" | "text"
const suiteScrollLeft = ref(0);
let actualSuiteScrollLeft = 0;

const isCustomCardBg = computed(() => {
  const c = String(props.selectedCard?.bgColor || "");
  return Boolean(c) && !QUICK_CARD_BG_COLORS.includes(c);
});

const isCustomCardText = computed(() => {
  const c = String(props.selectedCard?.textColor || "");
  return Boolean(c) && !QUICK_CARD_TEXT_COLORS.includes(c);
});

const {
  scrollLeft: bgColorScrollLeft,
  onScroll: onBgColorScroll,
  centerById: centerBgColorSwatch,
} = useScrollCenter(".dk-bg-color-scroll");

const {
  scrollLeft: textColorScrollLeft,
  onScroll: onTextColorScroll,
  centerById: centerTextColorSwatch,
} = useScrollCenter(".dk-text-color-scroll");

const toggleCustomColorPad = (target) => {
  customColorTarget.value = customColorTarget.value === target ? "" : target;
  if (target === "bg") centerBgColorSwatch("dk-bg-sw-custom");
  if (target === "text") centerTextColorSwatch("dk-tx-sw-custom");
};

const pickPresetCardColor = (field, hex, idx) => {
  customColorTarget.value = "";
  if (typeof idx === "number") {
    if (field === "bgColor") centerBgColorSwatch(`dk-bg-sw-${idx}`);
    if (field === "textColor") centerTextColorSwatch(`dk-tx-sw-${idx}`);
  }
  emit("patch-card", { [field]: hex });
};

const onSuiteScroll = (e) => {
  actualSuiteScrollLeft = Number(e?.detail?.scrollLeft || 0);
};

const centerSuiteCard = (idx) => {
  if (idx < 0) return;
  nextTick(() => {
    try {
      const query = uni.createSelectorQuery().in(instance?.proxy);
      query.select(".dk-suite-scroll").boundingClientRect();
      query.select(".dk-suite-scroll").scrollOffset();
      query.select(`#dk-suite-${idx}`).boundingClientRect();
      query.exec((res) => {
        const sr = res?.[0];
        const so = res?.[1];
        const ir = res?.[2];
        if (!sr || !ir) return;
        const cur = so?.scrollLeft ?? actualSuiteScrollLeft;
        const center = cur + (ir.left - sr.left) + ir.width / 2;
        const target = Math.max(0, Math.round(center - sr.width / 2));
        suiteScrollLeft.value = target === suiteScrollLeft.value ? target + 0.1 : target;
      });
    } catch (_) {}
  });
};

const centerActiveSuite = () => {
  if (!props.activeSuiteKey) return;
  const idx = HOME_STYLE_SUITES.findIndex((s) => s.key === props.activeSuiteKey);
  if (idx >= 0) centerSuiteCard(idx);
};

const handleSelectSuite = (suite, idx) => {
  centerSuiteCard(idx);
  emit("apply-suite", suite);
};

watch(
  () => props.visible,
  (val) => {
    if (val) {
      activeTab.value = props.selectedCard ? "image" : "suites";
      if (!props.selectedCard) centerActiveSuite();
    }
  }
);

watch(
  () => props.selectedCard?.uid,
  (uid, prevUid) => {
    customColorTarget.value = "";
    if (!props.visible) return;
    if (uid && !prevUid) {
      // 从画布态刚点中卡片：切到卡片默认最常用操作（有刚提取的配色就留在贴图取色）
      activeTab.value = props.extractedPalette ? "image" : "color";
    } else if (!uid && prevUid) {
      activeTab.value = "suites";
      centerActiveSuite();
    }
  }
);

watch(
  () => props.extractedPalette,
  (pal) => {
    if (pal && props.selectedCard) {
      activeTab.value = "image";
    }
  }
);

const toggleTab = (tab) => {
  customColorTarget.value = "";
  activeTab.value = activeTab.value === tab ? "" : tab;
  if (activeTab.value === "suites") {
    centerActiveSuite();
  }
};

const cardLabel = computed(() => {
  if (!props.selectedCard) return "卡片";
  const found = CARD_TYPE_CATALOG.find((c) => c.type === props.selectedCard.type);
  return found?.name || "卡片";
});

const currentSpanShort = computed(() => {
  const m = getSpanMeta(props.selectedCard?.span);
  return (m?.label || "半宽").replace("小方卡", "").replace("中方卡", "").replace("横卡", "").replace("大画报", "2×2").replace("大卡", "大").trim();
});
</script>

<style lang="scss" scoped>
.dk-wrap {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 900;
  background: var(--theme-card-solid, rgba(255, 255, 255, 0.96));
  border-top: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
  border-radius: 34rpx 34rpx 0 0;
  padding: 12rpx 22rpx 18rpx;
  box-shadow: 0 -12rpx 34rpx rgba(15, 23, 42, 0.14);
}
.dk-handle {
  width: 68rpx;
  height: 7rpx;
  border-radius: 999rpx;
  background: var(--theme-divider, rgba(148, 163, 184, 0.4));
  margin: 0 auto 14rpx;
}
.dk-slide-strip {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-bottom: 12rpx;
  padding: 8rpx 12rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f9fc);
}
.dk-slide-lbl {
  font-size: 20rpx;
  font-weight: 800;
  color: var(--theme-text-muted, #7a93aa);
  flex-shrink: 0;
}
.dk-slide-scroll {
  flex: 1;
  min-width: 0;
  white-space: nowrap;
}
.dk-slide-row {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
}
.dk-slide-chip {
  padding: 6rpx 14rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-divider, rgba(148, 163, 184, 0.2));
  font-size: 20rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  flex-shrink: 0;
}
.dk-slide-chip.active {
  background: var(--theme-accent, #ff5c93);
  border-color: transparent;
  color: var(--theme-accent-text, #ffffff);
}
.dk-panel {
  margin-bottom: 16rpx;
  padding-bottom: 14rpx;
  border-bottom: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
}
.dk-panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12rpx;
  margin-bottom: 14rpx;
}
.dk-panel-title {
  font-size: 24rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dk-panel-close {
  font-size: 22rpx;
  font-weight: 600;
  color: var(--theme-text-muted, #8a9db2);
  padding: 4rpx 8rpx;
}

/* 纯布局滑卡（跟随当前全局主题色，不强制改色） */
.dk-suite-scroll {
  width: 100%;
  white-space: nowrap;
}
.dk-official-card {
  width: 224rpx;
  flex-shrink: 0;
  padding: 10rpx;
  border-radius: 22rpx;
  background: var(--theme-surface-soft, #f8fafc);
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
  box-sizing: border-box;
}
.dk-official-card.active {
  border-color: var(--theme-accent-solid, #ff5c93);
  background: var(--theme-badge-bg, #fff0f6);
}
.dk-official-cover {
  position: relative;
  width: 100%;
  height: 122rpx;
  border-radius: 16rpx;
  overflow: hidden;
  margin-bottom: 10rpx;
}
.dk-official-poster {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}
.dk-official-cat {
  position: absolute;
  left: 8rpx;
  top: 8rpx;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.52);
  color: #ffffff;
  font-size: 17rpx;
  font-weight: 800;
}
.dk-official-lock {
  position: absolute;
  right: 8rpx;
  top: 8rpx;
  padding: 2rpx 10rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.78);
  color: #ffffff;
  font-size: 16rpx;
  font-weight: 800;
}
.dk-official-fab {
  position: absolute;
  right: 8rpx;
  bottom: 8rpx;
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  padding: 5rpx;
  box-sizing: border-box;
  box-shadow: 0 4rpx 10rpx rgba(15, 23, 42, 0.22);
}
.dk-official-fab-img {
  width: 100%;
  height: 100%;
}
.dk-suite-row {
  display: inline-flex;
  gap: 16rpx;
  padding: 4rpx 6rpx 6rpx;
}
.dk-suite-card {
  width: 212rpx;
  padding: 14rpx;
  border-radius: 24rpx;
  background: var(--theme-surface-soft, #f5f8fb);
  color: var(--theme-text-main, #2f4860);
  border: 3rpx solid var(--theme-divider, rgba(15, 23, 42, 0.06));
  box-shadow: 0 6rpx 16rpx rgba(15, 23, 42, 0.06);
  box-sizing: border-box;
  flex-shrink: 0;
  overflow: hidden;
}
.dk-suite-card.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff5c93);
}
.dk-mini-grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  grid-auto-flow: dense;
  gap: 5rpx;
  margin-bottom: 10rpx;
  min-height: 67rpx;
  align-content: start;
}
.dk-mb {
  border-radius: 6rpx;
  box-sizing: border-box;
}
.dk-mb.tone-card {
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
}
.dk-mb.tone-accent {
  background: var(--theme-accent-solid, #ff5c93);
  opacity: 0.38;
}
.dk-suite-card.active .dk-mb.tone-accent {
  opacity: 0.62;
}
.dk-suite-name {
  display: block;
  max-width: 100%;
  font-size: 23rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.dk-suite-tag {
  display: block;
  max-width: 100%;
  margin-top: 3rpx;
  font-size: 19rpx;
  font-weight: 700;
  color: var(--theme-badge-text, #d6336c);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* 自动取色魔法条 */
.dk-extract-card {
  margin-bottom: 14rpx;
  padding: 14rpx 16rpx;
  border-radius: 20rpx;
  background: var(--theme-badge-bg, #fff5f9);
  border: 1rpx solid var(--theme-accent-solid, #ff5c93);
}
.dk-extract-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10rpx;
  margin-bottom: 10rpx;
}
.dk-extract-title-row {
  display: inline-flex;
  align-items: center;
  gap: 8rpx;
}
.dk-extract-title {
  font-size: 22rpx;
  font-weight: 800;
  color: var(--theme-badge-text, #d6336c);
}
.dk-extract-btn {
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
  font-size: 21rpx;
  font-weight: 800;
}
.dk-extract-swatches {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10rpx;
}
.dk-ex-dot {
  height: 48rpx;
  border-radius: 12rpx;
  border: 1rpx solid rgba(15, 23, 42, 0.1);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20rpx;
  font-weight: 700;
}

/* 贴图与摆法 */
.dk-img-actions {
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.dk-action-pill {
  flex: 1;
  height: 68rpx;
  border-radius: 18rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8rpx;
  font-size: 24rpx;
  font-weight: 700;
}
.dk-action-pill.primary {
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
}
.dk-action-pill.danger {
  flex: 0 0 auto;
  padding: 0 24rpx;
  background: rgba(239, 68, 68, 0.1);
  color: #dc2626;
}
.dk-mode-seg {
  margin-top: 12rpx;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8rpx;
  padding: 5rpx;
  border-radius: 16rpx;
  background: var(--theme-surface-soft, #f4f7fb);
}
.dk-mode-opt {
  text-align: center;
  padding: 10rpx 8rpx;
  border-radius: 12rpx;
  font-size: 22rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.dk-mode-opt.active {
  background: var(--theme-card-solid, #ffffff);
  color: var(--theme-badge-text, #d6336c);
  box-shadow: 0 4rpx 10rpx rgba(15, 23, 42, 0.06);
}
.dk-img-studio-scroll {
  max-height: 250rpx;
  margin-top: 10rpx;
}
.dk-lib-box {
  margin-top: 12rpx;
  padding: 12rpx 12rpx 10rpx;
  border-radius: 18rpx;
  background: var(--theme-surface-soft, #f5f8fb);
  border: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.06));
}
.dk-lib-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8rpx;
  margin-bottom: 10rpx;
}
.dk-lib-title {
  font-size: 21rpx;
  font-weight: 800;
  color: var(--theme-text-main, #2f4860);
}
.dk-lib-tabs {
  display: inline-flex;
  gap: 6rpx;
  padding: 3rpx;
  border-radius: 999rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 1rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
}
.dk-lib-tab {
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  font-size: 19rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
}
.dk-lib-tab.active {
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
}
.dk-lib-scroll {
  width: 100%;
  white-space: nowrap;
}
.dk-lib-row {
  display: inline-flex;
  gap: 10rpx;
  padding: 2rpx 2rpx 4rpx;
}
.dk-lib-item {
  width: 150rpx;
  flex-shrink: 0;
  padding: 6rpx;
  border-radius: 16rpx;
  background: var(--theme-card-solid, #ffffff);
  border: 2rpx solid var(--theme-divider, rgba(15, 23, 42, 0.08));
  box-sizing: border-box;
}
.dk-lib-item.is-sticker {
  width: 112rpx;
}
.dk-lib-item.active {
  border-color: var(--theme-accent-solid, #ff5c93);
  background: var(--theme-badge-bg, #fff0f6);
}
.dk-lib-thumb-wrap {
  position: relative;
  width: 100%;
  height: 76rpx;
  border-radius: 10rpx;
  overflow: hidden;
  background: var(--theme-surface-soft, #f1f5f9);
}
.dk-lib-thumb-wrap.is-sticker {
  height: 82rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 6rpx;
  box-sizing: border-box;
}
.dk-lib-thumb {
  width: 100%;
  height: 100%;
}
.dk-lib-badge {
  position: absolute;
  left: 4rpx;
  top: 4rpx;
  padding: 1rpx 7rpx;
  border-radius: 999rpx;
  background: rgba(15, 23, 42, 0.56);
  color: #ffffff;
  font-size: 16rpx;
  font-weight: 800;
  line-height: 1.4;
}
.dk-lib-badge.gif {
  background: var(--theme-accent, #ff5c93);
  color: var(--theme-accent-text, #ffffff);
}
.dk-lib-name {
  display: block;
  margin-top: 5rpx;
  font-size: 18rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  text-align: center;
}
.dk-mood-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8rpx;
  margin-bottom: 8rpx;
}
.dk-mood-chip {
  text-align: center;
  padding: 8rpx 4rpx;
  border-radius: 12rpx;
  background: var(--theme-surface-soft, #f4f7fb);
  font-size: 19rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  border: 2rpx solid transparent;
}
.dk-mood-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d6336c);
  border-color: var(--theme-accent-solid, #ff5c93);
}
.dk-anchor-row {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 8rpx;
  margin-bottom: 6rpx;
}
.dk-anchor-chip {
  text-align: center;
  padding: 9rpx 4rpx;
  border-radius: 12rpx;
  background: var(--theme-surface-soft, #f4f7fb);
  font-size: 20rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  border: 2rpx solid transparent;
}
.dk-anchor-chip.active {
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d6336c);
  border-color: var(--theme-accent-solid, #ff5c93);
}
.dk-radius-row {
  margin-top: 8rpx;
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.dk-radius-chips {
  flex: 1;
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8rpx;
}

/* 单卡配色 */
.dk-sync-all-btn {
  display: inline-flex;
  align-items: center;
  gap: 6rpx;
  padding: 8rpx 18rpx;
  border-radius: 999rpx;
  background: var(--theme-badge-bg, #fff0f6);
  color: var(--theme-badge-text, #d6336c);
  font-size: 21rpx;
  font-weight: 800;
}
.dk-color-scroll {
  width: 100%;
  white-space: nowrap;
}
.dk-color-scroll.flex1 {
  flex: 1;
  min-width: 0;
}
.dk-swatch-row {
  display: inline-flex;
  align-items: center;
  gap: 14rpx;
  padding: 4rpx 2rpx;
}
.dk-swatch-row.compact {
  gap: 12rpx;
}
.dk-swatch {
  width: 56rpx;
  height: 56rpx;
  border-radius: 50%;
  border: 3rpx solid rgba(15, 23, 42, 0.12);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  box-sizing: border-box;
}
.dk-swatch.sm {
  width: 44rpx;
  height: 44rpx;
}
.dk-swatch.auto {
  background: linear-gradient(135deg, #ffffff 0%, #e2e8f0 100%);
}
.dk-swatch.rainbow {
  background: conic-gradient(#ff5c93, #f59e0b, #10b981, #38bdf8, #8b5cf6, #ff5c93);
  border-color: rgba(255, 255, 255, 0.9);
}
.dk-rainbow-inner {
  width: 30rpx;
  height: 30rpx;
  border-radius: 50%;
  border: 3rpx solid #ffffff;
}
.dk-rainbow-inner.sm {
  width: 24rpx;
  height: 24rpx;
}
.dk-swatch.active {
  border-color: var(--theme-accent-solid, #ff5c93);
  transform: scale(1.08);
}
.dk-auto-txt {
  font-size: 19rpx;
  font-weight: 800;
  color: #475569;
}
.dk-sub-row {
  margin-top: 12rpx;
  display: flex;
  align-items: center;
  gap: 14rpx;
}
.dk-sub-row.first {
  margin-top: 0;
}
.dk-mini-lbl {
  font-size: 21rpx;
  font-weight: 700;
  color: var(--theme-text-sub, #5a7c9a);
  flex-shrink: 0;
}
.dk-slider-row {
  margin-top: 10rpx;
  display: flex;
  align-items: center;
  gap: 12rpx;
}
.dk-slider-lbl {
  font-size: 20rpx;
  font-weight: 600;
  color: var(--theme-text-sub, #5a7c9a);
  flex-shrink: 0;
}
.dk-slider {
  flex: 1;
  margin: 0;
}

/* 底部主 Dock 栏 */
.dk-bar {
  display: grid;
  gap: 12rpx;
}
.dk-bar.cols-3 {
  grid-template-columns: repeat(3, 1fr);
}
.dk-bar.cols-4 {
  grid-template-columns: repeat(4, 1fr);
}
.dk-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6rpx;
  padding: 12rpx 6rpx;
  border-radius: 20rpx;
  background: var(--theme-surface-soft, #f5f8fb);
  border: 2rpx solid transparent;
}
.dk-btn-ic {
  width: 52rpx;
  height: 44rpx;
  border-radius: 14rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}
.dk-btn.active {
  background: var(--theme-badge-bg, #fff0f6);
  border-color: var(--theme-accent-solid, #ff5c93);
}
.dk-btn-txt {
  font-size: 21rpx;
  font-weight: 700;
  color: var(--theme-text-main, #2f4860);
  white-space: nowrap;
}
</style>
