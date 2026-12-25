package com.costsharing.calculator.theme;

import com.costsharing.calculator.auth.AccessException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.util.*;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class OfficialThemeService implements ApplicationRunner {

    public static final String CONFIG_MAINTENANCE = "store_maintenance";
    public static final String CONFIG_MAINTENANCE_MSG = "store_maintenance_message";
    public static final String CONFIG_UNLOCK_MODES_INIT = "unlock_modes_initialized_v1";
    public static final String CONFIG_DEFAULT_NEW_USER_PACK = "default_new_user_pack_key";
    public static final String CONFIG_SEED_PACK_PREFIX = "seed:";
    public static final String DEFAULT_MAINTENANCE_MSG = "主题商店正在装修升级中，敬请期待 ✨";

    private static final Set<String> DEFAULT_FREE_PACK_KEYS = Set.of(
            "official-ink-jiangnan",
            "official-sunlit-meadow",
            "official-strawberry-bunny",
            "official-cream-cloud-sheep",
            "official-obsidian-cyber-cat"
    );

    private static final long PUBLIC_CACHE_TTL_MS = 30_000L;
    private static final Pattern KEY_PATTERN = Pattern.compile("^[a-z0-9][a-z0-9_-]{1,62}$");
    private static final Pattern HEX_PATTERN = Pattern.compile("^#[0-9A-Fa-f]{6}$");

    private static final TypeReference<List<String>> STRING_LIST_TYPE = new TypeReference<>() {};
    private static final TypeReference<Map<String, String>> STRING_MAP_TYPE = new TypeReference<>() {};
    private static final TypeReference<Map<String, Object>> OBJECT_MAP_TYPE = new TypeReference<>() {};
    private static final TypeReference<List<Map<String, Object>>> CARD_LIST_TYPE = new TypeReference<>() {};

    private final OfficialThemeCategoryRepository categoryRepo;
    private final OfficialThemePackRepository packRepo;
    private final OfficialThemeConfigRepository configRepo;
    private final ObjectMapper objectMapper;

    @Value("${theme.default-new-user-pack-key:official-sunlit-meadow}")
    private String defaultNewUserPackKey;

    private volatile CachedCatalog publicCache;

    private record CachedCatalog(OfficialThemeDtos.CatalogResponse response, long expiresAtMs) {}

    public record DefaultNewUserThemeSeed(String themeKey, String customThemeJson, String homeLayoutJson, String categorySkinJson) {}

    /**
     * 为全新注册账号构建默认免费精品主题初始化包（默认：official-sunlit-meadow 阳光郁金香田野）。
     * 联动提审维护开关（maintenanceMode）与主题上架/免费状态：开启维护或下架/收费时自动返回 empty，新用户平滑回退薄荷樱花。
     */
    public Optional<DefaultNewUserThemeSeed> buildDefaultNewUserThemeSeed() {
        if ("true".equalsIgnoreCase(getConfigValue(CONFIG_MAINTENANCE, "false"))) {
            return Optional.empty();
        }
        String configuredKey = getConfigValue(CONFIG_DEFAULT_NEW_USER_PACK, defaultNewUserPackKey);
        String targetKey = normalizeKey(configuredKey);
        if (targetKey.isEmpty() || "none".equals(targetKey) || "mint-sakura".equals(targetKey)) {
            return Optional.empty();
        }
        OfficialThemePack pack = packRepo.findByThemeKey(targetKey).orElse(null);
        if (pack == null || Boolean.FALSE.equals(pack.getEnabled())) {
            return Optional.empty();
        }
        if (!"FREE".equalsIgnoreCase(normalizeUnlockMode(pack.getUnlockMode()))) {
            return Optional.empty();
        }
        List<Map<String, Object>> cards = readJson(pack.getCardsJson(), CARD_LIST_TYPE, List.of());
        if (cards.isEmpty()) {
            return Optional.empty();
        }

        Map<String, Object> customTheme = new LinkedHashMap<>();
        customTheme.put("bgColor", normalizeHex(pack.getBgColor(), "#F2F7EE"));
        customTheme.put("bgMode", (pack.getBgMode() == null || pack.getBgMode().isBlank()) ? "soft-gradient" : pack.getBgMode());
        customTheme.put("accentColor", normalizeHex(pack.getAccentColor(), "#78B356"));
        customTheme.put("bgImage", "");
        customTheme.put("bgMask", 0);
        customTheme.put("activeSavedId", pack.getThemeKey());
        customTheme.put("activeSavedName", pack.getName());

        String fabImage = (pack.getFabAnimUrl() != null && !pack.getFabAnimUrl().isBlank())
                ? pack.getFabAnimUrl()
                : (pack.getFabUrl() != null ? pack.getFabUrl() : "");
        Map<String, Object> homeLayout = new LinkedHashMap<>();
        homeLayout.put("version", 1);
        homeLayout.put("fabStyle", "circle");
        homeLayout.put("fabIcon", "edit");
        homeLayout.put("fabImage", fabImage);
        homeLayout.put("fabImageFit", (pack.getFabImageFit() == null || pack.getFabImageFit().isBlank()) ? "sticker" : pack.getFabImageFit());
        homeLayout.put("cards", cards);

        String customThemeJson = writeJson(customTheme, "");
        String homeLayoutJson = writeJson(homeLayout, "");
        if (customThemeJson.isBlank() || homeLayoutJson.isBlank()) {
            return Optional.empty();
        }
        String categorySkinJson = (pack.getCategorySkinJson() != null && !pack.getCategorySkinJson().isBlank())
                ? pack.getCategorySkinJson()
                : null;
        return Optional.of(new DefaultNewUserThemeSeed("custom", customThemeJson, homeLayoutJson, categorySkinJson));
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureSeeded();
        ensureInitialUnlockModesBackfilled();
    }

    /**
     * 针对已灌入旧版主题数据的线上库，仅执行一次默认解锁模式初始化（4 套代表作 FREE，其余 TICKET）；
     * 初始化后写入标记键，后续重启绝不覆盖运营在后台手动调整的 unlockMode。
     */
    @Transactional
    public void ensureInitialUnlockModesBackfilled() {
        if (configRepo.existsById(CONFIG_UNLOCK_MODES_INIT)) {
            return;
        }
        List<OfficialThemePack> all = packRepo.findAll();
        if (all.isEmpty()) {
            return;
        }
        boolean anyChanged = false;
        for (OfficialThemePack p : all) {
            boolean isFree = DEFAULT_FREE_PACK_KEYS.contains(p.getThemeKey());
            String desiredMode = isFree ? "FREE" : "TICKET";
            int desiredPrice = isFree ? 0 : ("festival".equalsIgnoreCase(p.getCategoryKey()) ? 390 : 290);
            if (!desiredMode.equalsIgnoreCase(p.getUnlockMode())) {
                p.setUnlockMode(desiredMode);
                anyChanged = true;
            }
            if (p.getPriceCents() == null || p.getPriceCents() == 0 && desiredPrice > 0) {
                p.setPriceCents(desiredPrice);
                anyChanged = true;
            }
        }
        if (anyChanged) {
            packRepo.saveAll(all);
            evictCache();
        }
        saveConfigValue(CONFIG_UNLOCK_MODES_INIT, "true");
    }

    /**
     * 启动时增量补齐官方类目与主题种子数据：
     * 1. 空库时灌入全量类目与主题；
     * 2. 已有数据的线上库仅增量插入「从未导入过且库中不存在」的新种子主题，
     *    并通过 official_theme_configs 写入 seed:<key> 标记，绝不覆盖或复活运营在后台修改/下架/删除的旧主题。
     */
    @Transactional
    public void ensureSeeded() {
        boolean needConfig = !configRepo.existsById(CONFIG_MAINTENANCE);
        if (needConfig) {
            saveConfigValue(CONFIG_MAINTENANCE, "false");
            if (!configRepo.existsById(CONFIG_MAINTENANCE_MSG)) {
                saveConfigValue(CONFIG_MAINTENANCE_MSG, DEFAULT_MAINTENANCE_MSG);
            }
        }
        ClassPathResource seedResource = new ClassPathResource("official-themes-seed.json");
        if (!seedResource.exists()) {
            log.warn("official-themes-seed.json not found on classpath, skip auto-seeding.");
            if (needConfig) evictCache();
            return;
        }
        boolean wasEmptyPacks = packRepo.count() == 0;
        boolean needCategories = categoryRepo.count() == 0;
        boolean anyChanged = needConfig;
        try (InputStream is = seedResource.getInputStream()) {
            JsonNode root = objectMapper.readTree(is);
            if (needCategories && root.has("categories") && root.get("categories").isArray()) {
                int idx = 0;
                for (JsonNode c : root.get("categories")) {
                    String key = normalizeKey(c.path("key").asText(""));
                    String label = c.path("label").asText("").trim();
                    if (key.isEmpty() || label.isEmpty() || categoryRepo.existsByCategoryKey(key)) continue;
                    OfficialThemeCategory entity = new OfficialThemeCategory();
                    entity.setCategoryKey(key);
                    entity.setLabel(label);
                    entity.setSortOrder(c.has("sortOrder") ? c.get("sortOrder").asInt((idx + 1) * 10) : (idx + 1) * 10);
                    entity.setEnabled(c.path("enabled").asBoolean(true));
                    categoryRepo.save(entity);
                    idx++;
                }
                if (idx > 0) {
                    log.info("Seeded {} official theme categories", idx);
                    anyChanged = true;
                }
            }
            if (root.has("packs") && root.get("packs").isArray()) {
                int idx = 0;
                int inserted = 0;
                for (JsonNode p : root.get("packs")) {
                    idx++;
                    String key = normalizeKey(p.path("key").asText(""));
                    String slug = normalizeKey(p.path("slug").asText(""));
                    if (key.isEmpty() || slug.isEmpty()) continue;
                    String seedMarkerKey = seedMarkerKey(key);
                    if (packRepo.findByThemeKey(key).isPresent()) {
                        if (!configRepo.existsById(seedMarkerKey)) {
                            saveConfigValue(seedMarkerKey, "1");
                        }
                        continue;
                    }
                    if (configRepo.existsById(seedMarkerKey)) {
                        // 运营曾在后台删除过该种子主题，不再复活
                        continue;
                    }
                    OfficialThemePack entity = new OfficialThemePack();
                    entity.setThemeKey(key);
                    entity.setSlug(slug);
                    entity.setName(p.path("name").asText("").trim());
                    entity.setCategoryKey(normalizeKey(p.path("categoryKey").asText("")));
                    entity.setBadge(p.path("badge").asText(""));
                    entity.setTagline(p.path("tagline").asText(""));
                    entity.setIsDark(p.path("isDark").asBoolean(false));
                    entity.setBgColor(normalizeHex(p.path("bgColor").asText("#FFFFFF"), "#FFFFFF"));
                    entity.setBgMode(p.path("bgMode").asText("soft-gradient"));
                    entity.setAccentColor(normalizeHex(p.path("accentColor").asText("#FF4D8D"), "#FF4D8D"));
                    entity.setSwatchesJson(objectMapper.writeValueAsString(
                            p.has("swatches") ? p.get("swatches") : List.of()));
                    entity.setPosterUrl(p.path("posterUrl").asText(""));
                    entity.setFabUrl(p.path("fabUrl").asText(""));
                    String anim = p.path("fabAnimUrl").asText("");
                    entity.setFabAnimUrl(anim.isBlank() ? null : anim);
                    entity.setFabImageFit(p.path("fabImageFit").asText("sticker"));
                    entity.setBackgroundsJson(objectMapper.writeValueAsString(
                            p.has("backgrounds") ? p.get("backgrounds") : Map.of()));
                    entity.setStickersJson(objectMapper.writeValueAsString(
                            p.has("stickers") ? p.get("stickers") : Map.of()));
                    entity.setQuickMenuIconsJson(objectMapper.writeValueAsString(
                            p.has("quickMenuIcons") ? p.get("quickMenuIcons") : Map.of()));
                    entity.setCardsJson(objectMapper.writeValueAsString(
                            p.has("cards") ? p.get("cards") : List.of()));
                    if (p.has("categorySkin") && p.get("categorySkin").isObject()) {
                        entity.setCategorySkinJson(objectMapper.writeValueAsString(p.get("categorySkin")));
                    }
                    entity.setSortOrder(p.has("sortOrder") ? p.get("sortOrder").asInt(idx * 10) : idx * 10);
                    String seedUnlock = p.path("unlockMode").asText("");
                    if (seedUnlock.isBlank()) {
                        seedUnlock = DEFAULT_FREE_PACK_KEYS.contains(key) ? "FREE" : "TICKET";
                    }
                    entity.setUnlockMode(normalizeUnlockMode(seedUnlock));
                    int seedPrice = p.has("priceCents")
                            ? Math.max(0, p.get("priceCents").asInt(0))
                            : ("FREE".equals(entity.getUnlockMode()) ? 0 : ("festival".equals(entity.getCategoryKey()) ? 390 : 290));
                    entity.setPriceCents(seedPrice);
                    entity.setEnabled(p.path("enabled").asBoolean(true));
                    packRepo.save(entity);
                    saveConfigValue(seedMarkerKey, "1");
                    inserted++;
                }
                if (inserted > 0) {
                    log.info("Seeded {} official theme packs", inserted);
                    anyChanged = true;
                }
                if (wasEmptyPacks && inserted > 0) {
                    saveConfigValue(CONFIG_UNLOCK_MODES_INIT, "true");
                }
            }
            if (anyChanged) {
                evictCache();
            }
        } catch (Exception ex) {
            log.error("Failed to seed official themes from JSON", ex);
        }
    }

    private String seedMarkerKey(String packKey) {
        int maxLen = 64 - CONFIG_SEED_PACK_PREFIX.length();
        String trimmed = packKey.length() > maxLen ? packKey.substring(0, maxLen) : packKey;
        return CONFIG_SEED_PACK_PREFIX + trimmed;
    }

    /**
     * 小程序公开拉取接口：返回所有启用中的类目和主题（若处于提审装修升级模式，返回空主题与空类目，不暴露官方素材链接）。
     */
    @Transactional(readOnly = true)
    public OfficialThemeDtos.CatalogResponse getPublicCatalog() {
        long now = System.currentTimeMillis();
        CachedCatalog cached = this.publicCache;
        if (cached != null && now < cached.expiresAtMs()) {
            return cached.response();
        }
        OfficialThemeDtos.CatalogResponse fresh = loadCatalog(false);
        this.publicCache = new CachedCatalog(fresh, now + PUBLIC_CACHE_TTL_MS);
        return fresh;
    }

    /**
     * 管理后台全量查询接口（包含停用类目、停用主题以及维护模式状态）。
     */
    @Transactional(readOnly = true)
    public OfficialThemeDtos.CatalogResponse getAdminCatalog() {
        return loadCatalog(true);
    }

    @Transactional
    public OfficialThemeDtos.CatalogResponse updateMaintenance(OfficialThemeDtos.MaintenanceRequest req) {
        if (req != null && req.maintenanceMode() != null) {
            saveConfigValue(CONFIG_MAINTENANCE, req.maintenanceMode() ? "true" : "false");
        }
        if (req != null && req.maintenanceMessage() != null) {
            String msg = req.maintenanceMessage().trim();
            saveConfigValue(CONFIG_MAINTENANCE_MSG, msg.isEmpty() ? DEFAULT_MAINTENANCE_MSG : truncate(msg, 200));
        }
        evictCache();
        return loadCatalog(true);
    }

    @Transactional
    public OfficialThemeDtos.CategoryDto upsertCategory(OfficialThemeDtos.UpsertCategoryRequest req) {
        if (req == null) throw new AccessException(400, "类目参数不能为空");
        String key = normalizeKey(req.key());
        if (!KEY_PATTERN.matcher(key).matches()) {
            throw new AccessException(400, "类目 key 需为 2-40 位小写字母/数字/短横线");
        }
        String label = req.label() == null ? "" : req.label().trim();
        if (label.isEmpty() || label.length() > 40) {
            throw new AccessException(400, "类目名称长度需为 1-40 字");
        }
        OfficialThemeCategory entity = categoryRepo.findByCategoryKey(key).orElseGet(OfficialThemeCategory::new);
        entity.setCategoryKey(key);
        entity.setLabel(label);
        if (req.sortOrder() != null) entity.setSortOrder(req.sortOrder());
        if (req.enabled() != null) entity.setEnabled(req.enabled());
        OfficialThemeCategory saved = categoryRepo.save(entity);
        evictCache();
        return toCategoryDto(saved);
    }

    @Transactional
    public void deleteCategory(String rawKey) {
        String key = normalizeKey(rawKey);
        OfficialThemeCategory existing = categoryRepo.findByCategoryKey(key)
                .orElseThrow(() -> new AccessException(404, "类目不存在: " + key));
        long refCount = packRepo.countByCategoryKey(key);
        if (refCount > 0) {
            throw new AccessException(400, "该类目下仍有 " + refCount + " 套主题，请先迁移或删除后再删除类目");
        }
        categoryRepo.delete(existing);
        evictCache();
    }

    @Transactional
    public OfficialThemeDtos.PackDto upsertPack(OfficialThemeDtos.UpsertPackRequest req) {
        if (req == null) throw new AccessException(400, "主题参数不能为空");
        String key = normalizeKey(req.key());
        String slug = normalizeKey(req.slug());
        if (!KEY_PATTERN.matcher(key).matches()) {
            throw new AccessException(400, "主题 key 需为 2-63 位小写字母/数字/短横线");
        }
        if (!KEY_PATTERN.matcher(slug).matches()) {
            throw new AccessException(400, "主题 slug 需为 2-63 位小写字母/数字/短横线");
        }
        String name = req.name() == null ? "" : req.name().trim();
        if (name.isEmpty() || name.length() > 40) {
            throw new AccessException(400, "主题名称长度需为 1-40 字");
        }
        String catKey = normalizeKey(req.categoryKey());
        OfficialThemeCategory category = categoryRepo.findByCategoryKey(catKey)
                .orElseThrow(() -> new AccessException(400, "所属类目不存在: " + catKey));
        String posterUrl = req.posterUrl() == null ? "" : req.posterUrl().trim();
        String fabUrl = req.fabUrl() == null ? "" : req.fabUrl().trim();
        if (posterUrl.isEmpty() || fabUrl.isEmpty()) {
            throw new AccessException(400, "主题主图 posterUrl 与浮钮 fabUrl 不能为空");
        }

        OfficialThemePack entity = packRepo.findByThemeKey(key).orElseGet(OfficialThemePack::new);
        Optional<OfficialThemePack> slugConflict = packRepo.findBySlug(slug);
        if (slugConflict.isPresent() && !Objects.equals(slugConflict.get().getId(), entity.getId())) {
            throw new AccessException(400, "slug 已被其他主题占用: " + slug);
        }

        entity.setThemeKey(key);
        entity.setSlug(slug);
        entity.setName(name);
        entity.setCategoryKey(catKey);
        entity.setBadge(req.badge() == null ? "" : truncate(req.badge().trim(), 24));
        entity.setTagline(req.tagline() == null ? "" : truncate(req.tagline().trim(), 120));
        entity.setIsDark(Boolean.TRUE.equals(req.isDark()));
        entity.setBgColor(normalizeHex(req.bgColor(), "#FFFFFF"));
        entity.setBgMode(req.bgMode() == null || req.bgMode().isBlank() ? "soft-gradient" : truncate(req.bgMode().trim(), 24));
        entity.setAccentColor(normalizeHex(req.accentColor(), "#FF4D8D"));
        entity.setSwatchesJson(writeJson(req.swatches() == null ? List.of() : req.swatches(), "[]"));
        entity.setPosterUrl(truncate(posterUrl, 500));
        entity.setFabUrl(truncate(fabUrl, 500));
        String anim = req.fabAnimUrl() == null ? "" : req.fabAnimUrl().trim();
        entity.setFabAnimUrl(anim.isEmpty() ? null : truncate(anim, 500));
        entity.setFabImageFit(req.fabImageFit() == null || req.fabImageFit().isBlank() ? "sticker" : truncate(req.fabImageFit().trim(), 24));
        entity.setBackgroundsJson(writeJson(req.backgrounds() == null ? Map.of() : req.backgrounds(), "{}"));
        entity.setStickersJson(writeJson(req.stickers() == null ? Map.of() : req.stickers(), "{}"));
        entity.setQuickMenuIconsJson(writeJson(req.quickMenuIcons() == null ? Map.of() : req.quickMenuIcons(), "{}"));
        entity.setCardsJson(writeJson(req.cards() == null ? List.of() : req.cards(), "[]"));
        if (req.categorySkin() != null) {
            entity.setCategorySkinJson(req.categorySkin().isEmpty() ? null : writeJson(req.categorySkin(), null));
        }
        if (req.sortOrder() != null) entity.setSortOrder(req.sortOrder());
        if (req.unlockMode() != null && !req.unlockMode().isBlank()) {
            entity.setUnlockMode(normalizeUnlockMode(req.unlockMode()));
        } else if (entity.getUnlockMode() == null || entity.getUnlockMode().isBlank()) {
            entity.setUnlockMode("FREE");
        }
        if (req.priceCents() != null) {
            entity.setPriceCents(Math.max(0, req.priceCents()));
        }
        if (req.enabled() != null) entity.setEnabled(req.enabled());

        OfficialThemePack saved = packRepo.save(entity);
        evictCache();
        return toPackDto(saved, Map.of(category.getCategoryKey(), category.getLabel()));
    }

    @Transactional
    public void deletePack(String rawKey) {
        String key = normalizeKey(rawKey);
        OfficialThemePack existing = packRepo.findByThemeKey(key)
                .orElseThrow(() -> new AccessException(404, "主题不存在: " + key));
        packRepo.delete(existing);
        evictCache();
    }

    public void evictCache() {
        this.publicCache = null;
    }

    private OfficialThemeDtos.CatalogResponse loadCatalog(boolean includeDisabled) {
        boolean maintenanceMode = "true".equalsIgnoreCase(getConfigValue(CONFIG_MAINTENANCE, "false"));
        String maintenanceMsg = getConfigValue(CONFIG_MAINTENANCE_MSG, DEFAULT_MAINTENANCE_MSG);

        if (!includeDisabled && maintenanceMode) {
            return new OfficialThemeDtos.CatalogResponse(
                    System.currentTimeMillis(),
                    true,
                    maintenanceMsg,
                    List.of(),
                    List.of()
            );
        }

        List<OfficialThemeCategory> catEntities = includeDisabled
                ? categoryRepo.findAllByOrderBySortOrderAscIdAsc()
                : categoryRepo.findByEnabledTrueOrderBySortOrderAscIdAsc();

        Map<String, String> catLabelMap = new LinkedHashMap<>();
        List<OfficialThemeDtos.CategoryDto> categories = new ArrayList<>();
        for (OfficialThemeCategory c : catEntities) {
            catLabelMap.put(c.getCategoryKey(), c.getLabel());
            categories.add(toCategoryDto(c));
        }

        List<OfficialThemePack> packEntities = includeDisabled
                ? packRepo.findAllByOrderBySortOrderAscIdAsc()
                : packRepo.findByEnabledTrueOrderBySortOrderAscIdAsc();

        List<OfficialThemeDtos.PackDto> packs = new ArrayList<>();
        for (OfficialThemePack p : packEntities) {
            if (!includeDisabled && !catLabelMap.containsKey(p.getCategoryKey())) {
                // 类目被禁用时，该类目下的主题在小程序端自动隐藏
                continue;
            }
            packs.add(toPackDto(p, catLabelMap));
        }

        return new OfficialThemeDtos.CatalogResponse(
                System.currentTimeMillis(),
                maintenanceMode,
                maintenanceMsg,
                categories,
                packs
        );
    }

    private OfficialThemeDtos.CategoryDto toCategoryDto(OfficialThemeCategory c) {
        return new OfficialThemeDtos.CategoryDto(
                c.getCategoryKey(),
                c.getLabel(),
                c.getSortOrder() == null ? 0 : c.getSortOrder(),
                !Boolean.FALSE.equals(c.getEnabled())
        );
    }

    private OfficialThemeDtos.PackDto toPackDto(OfficialThemePack p, Map<String, String> catLabelMap) {
        String catLabel = catLabelMap.getOrDefault(p.getCategoryKey(), p.getCategoryKey());
        return new OfficialThemeDtos.PackDto(
                p.getThemeKey(),
                p.getSlug(),
                p.getName(),
                p.getCategoryKey(),
                catLabel,
                p.getBadge() == null ? "" : p.getBadge(),
                p.getTagline() == null ? "" : p.getTagline(),
                Boolean.TRUE.equals(p.getIsDark()),
                p.getBgColor(),
                p.getBgMode() == null ? "soft-gradient" : p.getBgMode(),
                p.getAccentColor(),
                readJson(p.getSwatchesJson(), STRING_LIST_TYPE, List.of()),
                p.getPosterUrl(),
                p.getFabUrl(),
                p.getFabAnimUrl(),
                p.getFabImageFit() == null ? "sticker" : p.getFabImageFit(),
                readJson(p.getBackgroundsJson(), STRING_MAP_TYPE, Map.of()),
                readJson(p.getStickersJson(), STRING_MAP_TYPE, Map.of()),
                readJson(p.getQuickMenuIconsJson(), STRING_MAP_TYPE, Map.of()),
                readJson(p.getCardsJson(), CARD_LIST_TYPE, List.of()),
                readJson(p.getCategorySkinJson(), OBJECT_MAP_TYPE, Map.of()),
                p.getSortOrder() == null ? 0 : p.getSortOrder(),
                normalizeUnlockMode(p.getUnlockMode()),
                p.getPriceCents() == null ? 0 : Math.max(0, p.getPriceCents()),
                !Boolean.FALSE.equals(p.getEnabled())
        );
    }

    private String getConfigValue(String key, String fallback) {
        return configRepo.findById(key)
                .map(OfficialThemeConfig::getConfigValue)
                .filter(v -> v != null && !v.isBlank())
                .orElse(fallback);
    }

    private void saveConfigValue(String key, String value) {
        OfficialThemeConfig cfg = configRepo.findById(key).orElseGet(OfficialThemeConfig::new);
        cfg.setConfigKey(key);
        cfg.setConfigValue(value);
        configRepo.save(cfg);
    }

    private String writeJson(Object val, String fallback) {
        try {
            return objectMapper.writeValueAsString(val);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private <T> T readJson(String raw, TypeReference<T> ref, T fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            T parsed = objectMapper.readValue(raw, ref);
            return parsed != null ? parsed : fallback;
        } catch (Exception ex) {
            return fallback;
        }
    }

    private static String normalizeKey(String raw) {
        return raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeHex(String raw, String fallback) {
        String s = raw == null ? "" : raw.trim();
        return HEX_PATTERN.matcher(s).matches() ? s.toUpperCase(Locale.ROOT) : fallback;
    }

    private static String normalizeUnlockMode(String raw) {
        if (raw != null && "TICKET".equalsIgnoreCase(raw.trim())) {
            return "TICKET";
        }
        return "FREE";
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
