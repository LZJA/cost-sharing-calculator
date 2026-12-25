package com.costsharing.calculator.theme;

import com.costsharing.calculator.auth.AccessException;
import com.costsharing.calculator.auth.Account;
import com.costsharing.calculator.auth.AccountRepository;
import com.costsharing.calculator.auth.AuthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class UserCustomThemeService {

    public static final int MAX_THEMES_PER_ACCOUNT = 30;
    private static final int MAX_HOME_LAYOUT_LEN = 32000;
    private static final int MAX_CATEGORY_SKIN_LEN = 16000;

    private final UserCustomThemeRepository repository;
    private final AccountRepository accounts;
    private final AuthService authService;
    private final ThemeEntitlementService entitlementService;
    private final ObjectMapper objectMapper;

    public record ThemeDto(
            String id,
            String name,
            String category,
            String bgColor,
            String bgMode,
            String accentColor,
            String bgImage,
            Integer bgMask,
            boolean includeHomeLayout,
            String homeLayoutJson,
            boolean includeCategorySkin,
            String categorySkinJson,
            String coverImage,
            long updatedAt
    ) {}

    public record UpsertRequest(
            String id,
            String name,
            String category,
            String bgColor,
            String bgMode,
            String accentColor,
            String bgImage,
            Integer bgMask,
            Boolean includeHomeLayout,
            String homeLayoutJson,
            Boolean includeCategorySkin,
            String categorySkinJson,
            String coverImage,
            Boolean activate
    ) {}

    public record ActivateRequest(Boolean applyLayout, Boolean applyCategorySkin) {}

    public record MutationResponse(
            ThemeDto theme,
            AuthService.AccountProfile profile
    ) {}

    @Transactional
    public List<ThemeDto> listMine(Long accountId) {
        migrateLegacyEmbeddedThemesIfNeeded(accountId);
        return repository.findByAccountIdOrderByUpdatedAtDesc(accountId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public MutationResponse upsertMine(Long accountId, UpsertRequest req) {
        if (req == null) throw new AccessException(400, "缺少主题配置");
        migrateLegacyEmbeddedThemesIfNeeded(accountId);
        Account account = accounts.findById(accountId).orElseThrow(() -> new AccessException(401, "请先登录"));

        String requestedUid = sanitizeUid(req.id());
        Optional<UserCustomTheme> existingOpt = requestedUid.isEmpty()
                ? Optional.empty()
                : repository.findByAccountIdAndThemeUid(accountId, requestedUid);

        UserCustomTheme entity;
        if (existingOpt.isPresent()) {
            entity = existingOpt.get();
        } else {
            long currentCount = repository.countByAccountId(accountId);
            int maxAllowed = entitlementService.effectiveMaxSlots(account);
            if (currentCount >= maxAllowed) {
                if (maxAllowed < MAX_THEMES_PER_ACCOUNT) {
                    throw new AccessException(400, "我的主题位置已满（" + currentCount + "/" + maxAllowed + "），邀请 1 位新好友可免费加 1 套我的主题位置");
                }
                throw new AccessException(400, "最多保存 " + MAX_THEMES_PER_ACCOUNT + " 套个性化主题，请先删除旧主题");
            }
            entity = new UserCustomTheme();
            entity.setAccountId(accountId);
            entity.setThemeUid(requestedUid.isEmpty() ? generateUid() : requestedUid);
        }

        long seq = repository.countByAccountId(accountId) + 1;
        String cleanName = sanitizeName(req.name(), existingOpt.isPresent() ? entity.getName() : "我的主题 " + seq);
        String bgColor = normalizeHex(req.bgColor(), "#FFEAF2");
        String accentColor = normalizeHex(req.accentColor(), "#FF4D8D");
        String bgMode = "solid".equalsIgnoreCase(req.bgMode()) ? "solid" : "soft-gradient";
        String bgImage = normalizeOptionalUrl(req.bgImage());
        int bgMask = clampMask(req.bgMask());
        String category = sanitizeCategory(req.category());

        boolean includeLayout = Boolean.TRUE.equals(req.includeHomeLayout());
        String validatedLayout = includeLayout ? validateJsonObject(req.homeLayoutJson(), MAX_HOME_LAYOUT_LEN, "首页布局快照") : null;
        if (validatedLayout == null) {
            includeLayout = false;
        }
        boolean includeCategorySkin = Boolean.TRUE.equals(req.includeCategorySkin());
        String validatedCategorySkin = includeCategorySkin
                ? validateJsonObject(req.categorySkinJson(), MAX_CATEGORY_SKIN_LEN, "类目皮肤配置")
                : null;
        if (validatedCategorySkin == null) {
            includeCategorySkin = false;
        }
        String coverImage = normalizeOptionalUrl(req.coverImage());

        entitlementService.assertHomeLayoutOfficialAssetsUsable(account, bgImage);
        entitlementService.assertHomeLayoutOfficialAssetsUsable(account, coverImage);
        entitlementService.assertHomeLayoutOfficialAssetsUsable(account, validatedLayout);
        entitlementService.assertHomeLayoutOfficialAssetsUsable(account, validatedCategorySkin);

        entity.setName(cleanName);
        entity.setCategory(category);
        entity.setBgColor(bgColor);
        entity.setBgMode(bgMode);
        entity.setAccentColor(accentColor);
        entity.setPageBgImage(bgImage);
        entity.setBgMask(bgMask);
        entity.setIncludeHomeLayout(includeLayout);
        entity.setHomeLayoutJson(validatedLayout);
        entity.setIncludeCategorySkin(includeCategorySkin);
        entity.setCategorySkinJson(validatedCategorySkin);
        entity.setCoverImage(coverImage);
        entity.setUpdatedAt(Instant.now());

        UserCustomTheme saved = repository.save(entity);

        if (Boolean.TRUE.equals(req.activate())) {
            applyThemeToAccount(account, saved, includeLayout, includeCategorySkin);
        }
        return new MutationResponse(toDto(saved), authService.profile(account));
    }

    @Transactional
    public MutationResponse activateMine(Long accountId, String themeUid, boolean applyLayout) {
        return activateMine(accountId, themeUid, applyLayout, true);
    }

    @Transactional
    public MutationResponse activateMine(Long accountId, String themeUid, boolean applyLayout, boolean applyCategorySkin) {
        Account account = accounts.findById(accountId).orElseThrow(() -> new AccessException(401, "请先登录"));
        UserCustomTheme entity = repository.findByAccountIdAndThemeUid(accountId, sanitizeUid(themeUid))
                .orElseThrow(() -> new AccessException(404, "个性化主题不存在"));

        applyThemeToAccount(
                account,
                entity,
                applyLayout && Boolean.TRUE.equals(entity.getIncludeHomeLayout()),
                applyCategorySkin && Boolean.TRUE.equals(entity.getIncludeCategorySkin()));
        return new MutationResponse(toDto(entity), authService.profile(account));
    }

    @Transactional
    public AuthService.AccountProfile deleteMine(Long accountId, String themeUid) {
        Account account = accounts.findById(accountId).orElseThrow(() -> new AccessException(401, "请先登录"));
        String cleanUid = sanitizeUid(themeUid);
        repository.findByAccountIdAndThemeUid(accountId, cleanUid).ifPresent(repository::delete);

        // 如果删除的是当前激活的个性化主题，清除 activeSavedId（保留当前颜色不突兀闪跳）
        clearActiveSavedIdIfMatched(account, cleanUid);
        return authService.profile(account);
    }

    private void applyThemeToAccount(Account account, UserCustomTheme theme, boolean applyLayout, boolean applyCategorySkin) {
        Map<String, Object> slim = new LinkedHashMap<>();
        slim.put("bgColor", theme.getBgColor());
        slim.put("bgMode", theme.getBgMode());
        slim.put("accentColor", theme.getAccentColor());
        slim.put("bgImage", theme.getPageBgImage() == null ? "" : theme.getPageBgImage());
        slim.put("bgMask", theme.getBgMask() == null ? 15 : theme.getBgMask());
        slim.put("activeSavedId", theme.getThemeUid());
        slim.put("activeSavedName", theme.getName());
        try {
            account.setCustomThemeJson(objectMapper.writeValueAsString(slim));
        } catch (Exception e) {
            throw new AccessException(500, "保存主题配置失败");
        }
        account.setThemeKey("custom");
        if (applyLayout && theme.getHomeLayoutJson() != null && !theme.getHomeLayoutJson().isBlank()) {
            account.setHomeLayoutJson(theme.getHomeLayoutJson());
        }
        if (applyCategorySkin && theme.getCategorySkinJson() != null && !theme.getCategorySkinJson().isBlank()) {
            account.setCategorySkinJson(theme.getCategorySkinJson());
        }
        accounts.save(account);
    }

    private void clearActiveSavedIdIfMatched(Account account, String deletedUid) {
        String raw = account.getCustomThemeJson();
        if (raw == null || raw.isBlank()) return;
        try {
            JsonNode node = objectMapper.readTree(raw);
            if (node == null || !node.isObject()) return;
            String activeId = node.path("activeSavedId").asText("");
            if (!deletedUid.equals(activeId)) return;
            Map<String, Object> slim = new LinkedHashMap<>();
            slim.put("bgColor", normalizeHex(node.path("bgColor").asText(null), "#FFEAF2"));
            slim.put("bgMode", "solid".equalsIgnoreCase(node.path("bgMode").asText("")) ? "solid" : "soft-gradient");
            slim.put("accentColor", normalizeHex(node.path("accentColor").asText(null), "#FF4D8D"));
            slim.put("bgImage", node.path("bgImage").asText(""));
            slim.put("bgMask", node.path("bgMask").asInt(15));
            slim.put("activeSavedId", "");
            slim.put("activeSavedName", "");
            account.setCustomThemeJson(objectMapper.writeValueAsString(slim));
            accounts.save(account);
        } catch (Exception ignored) {
        }
    }

    /**
     * 兼容历史过渡版：若 app_accounts.custom_theme_json 中曾暂存过 savedThemes 数组，
     * 自动一次性迁移至 user_custom_themes 独立子表并瘦身 app_accounts.custom_theme_json。
     */
    private void migrateLegacyEmbeddedThemesIfNeeded(Long accountId) {
        Account account = accounts.findById(accountId).orElse(null);
        if (account == null || account.getCustomThemeJson() == null || !account.getCustomThemeJson().contains("\"savedThemes\"")) {
            return;
        }
        try {
            JsonNode root = objectMapper.readTree(account.getCustomThemeJson());
            JsonNode arr = root != null ? root.get("savedThemes") : null;
            if (arr != null && arr.isArray()) {
                for (int i = 0; i < arr.size() && i < MAX_THEMES_PER_ACCOUNT; i++) {
                    JsonNode item = arr.get(i);
                    if (item == null || !item.isObject()) continue;
                    String uid = sanitizeUid(item.path("id").asText(""));
                    if (uid.isEmpty()) uid = generateUid();
                    if (repository.findByAccountIdAndThemeUid(accountId, uid).isPresent()) continue;
                    UserCustomTheme entity = new UserCustomTheme();
                    entity.setAccountId(accountId);
                    entity.setThemeUid(uid);
                    entity.setName(sanitizeName(item.path("name").asText(""), "我的主题 " + (i + 1)));
                    entity.setCategory("custom");
                    entity.setBgColor(normalizeHex(item.path("bgColor").asText(null), "#FFEAF2"));
                    entity.setBgMode("solid".equalsIgnoreCase(item.path("bgMode").asText("")) ? "solid" : "soft-gradient");
                    entity.setAccentColor(normalizeHex(item.path("accentColor").asText(null), "#FF4D8D"));
                    entity.setPageBgImage(normalizeOptionalUrl(item.path("bgImage").asText(null)));
                    entity.setBgMask(clampMask(item.path("bgMask").asInt(15)));
                    entity.setIncludeHomeLayout(false);
                    entity.setUpdatedAt(Instant.ofEpochMilli(item.path("updatedAt").asLong(System.currentTimeMillis())));
                    repository.save(entity);
                }
            }
            // 瘦身 app_accounts.custom_theme_json，移除 savedThemes 数组，降低鉴权内存占用
            Map<String, Object> slim = new LinkedHashMap<>();
            slim.put("bgColor", normalizeHex(root.path("bgColor").asText(null), "#FFEAF2"));
            slim.put("bgMode", "solid".equalsIgnoreCase(root.path("bgMode").asText("")) ? "solid" : "soft-gradient");
            slim.put("accentColor", normalizeHex(root.path("accentColor").asText(null), "#FF4D8D"));
            slim.put("bgImage", root.path("bgImage").asText(""));
            slim.put("bgMask", clampMask(root.path("bgMask").asInt(15)));
            String activeId = sanitizeUid(root.path("activeSavedId").asText(""));
            slim.put("activeSavedId", activeId);
            if (!activeId.isEmpty()) {
                repository.findByAccountIdAndThemeUid(accountId, activeId)
                        .ifPresent(t -> slim.put("activeSavedName", t.getName()));
            }
            account.setCustomThemeJson(objectMapper.writeValueAsString(slim));
            accounts.save(account);
        } catch (Exception ignored) {
        }
    }

    private ThemeDto toDto(UserCustomTheme entity) {
        return new ThemeDto(
                entity.getThemeUid(),
                entity.getName(),
                entity.getCategory() == null ? "custom" : entity.getCategory(),
                entity.getBgColor(),
                entity.getBgMode(),
                entity.getAccentColor(),
                entity.getPageBgImage() == null ? "" : entity.getPageBgImage(),
                entity.getBgMask() == null ? 15 : entity.getBgMask(),
                Boolean.TRUE.equals(entity.getIncludeHomeLayout()),
                entity.getHomeLayoutJson(),
                Boolean.TRUE.equals(entity.getIncludeCategorySkin()),
                entity.getCategorySkinJson(),
                entity.getCoverImage() == null ? "" : entity.getCoverImage(),
                entity.getUpdatedAt() != null ? entity.getUpdatedAt().toEpochMilli() : System.currentTimeMillis()
        );
    }

    private String validateJsonObject(String raw, int maxLen, String label) {
        if (raw == null || raw.isBlank()) return null;
        String trimmed = raw.trim();
        if (trimmed.length() > maxLen) {
            throw new AccessException(400, label + "过大");
        }
        try {
            JsonNode node = objectMapper.readTree(trimmed);
            if (node == null || !node.isObject()) {
                throw new AccessException(400, label + "格式不正确");
            }
            return objectMapper.writeValueAsString(node);
        } catch (AccessException e) {
            throw e;
        } catch (Exception e) {
            throw new AccessException(400, label + "不是合法 JSON");
        }
    }

    private static String sanitizeUid(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9-]", "");
        return cleaned.length() > 36 ? cleaned.substring(0, 36) : cleaned;
    }

    private static String generateUid() {
        return "ut-" + Long.toString(System.currentTimeMillis(), 36)
                + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);
    }

    private static String sanitizeName(String raw, String fallback) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.isEmpty()) trimmed = fallback;
        return trimmed.length() > 16 ? trimmed.substring(0, 16) : trimmed;
    }

    private static String sanitizeCategory(String raw) {
        String clean = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
        return clean.isEmpty() ? "custom" : (clean.length() > 24 ? clean.substring(0, 24) : clean);
    }

    private static String normalizeHex(String raw, String fallback) {
        if (raw == null) return fallback;
        String s = raw.trim();
        String hex = s.startsWith("#") ? s.substring(1) : s;
        if (hex.matches("^[0-9a-fA-F]{6}$")) return "#" + hex.toUpperCase(Locale.ROOT);
        if (hex.matches("^[0-9a-fA-F]{3}$")) {
            return ("#" + hex.charAt(0) + hex.charAt(0) + hex.charAt(1) + hex.charAt(1) + hex.charAt(2) + hex.charAt(2))
                    .toUpperCase(Locale.ROOT);
        }
        return fallback;
    }

    private static int clampMask(Integer raw) {
        if (raw == null) return 15;
        return Math.max(0, Math.min(80, raw));
    }

    private static String normalizeOptionalUrl(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String trimmed = raw.trim();
        if (trimmed.length() > 500) throw new AccessException(400, "图片链接过长");
        if (!(trimmed.startsWith("cloud://") || trimmed.startsWith("https://") || trimmed.startsWith("http://"))) {
            throw new AccessException(400, "不支持的图片链接格式");
        }
        return trimmed;
    }
}
