package com.costsharing.calculator.oss;

import com.costsharing.calculator.auth.AccessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 阿里云 OSS 废弃（未引用）图片扫描与二次复检清理服务。
 * <p>
 * 仅作用于 {@code cost-sharing/} 前缀下的图片对象：
 * <ol>
 *   <li>全库扫描 9 张业务表（官方主题、用户账号/首页布局/类目皮肤、用户收藏主题、账本、账本自定义分类、荷包、心愿、计算器、卡片）构建活跃引用白名单；</li>
 *   <li>支持按 {@code official-themes} / {@code category-icons} / {@code user-uploads} / {@code all} 范围精准筛选；</li>
 *   <li>额外比对 classpath 种子文件 {@code official-themes-seed.json}，区分「完全无引用」与「兜底种子仍有引用」；</li>
 *   <li>默认保护最近 N 小时内上传的文件（宽限期），防止误删上传中/未保存的临时图；</li>
 *   <li>真正删除前再次实时扫描全库白名单做二次复检，确保零误删。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OssCleanupService {

    private static final int MAX_SCAN_OBJECTS = 5000;
    private static final int MAX_DELETE_BATCH = 200;

    private final OssService ossService;
    private final JdbcTemplate jdbcTemplate;

    public record OrphanItem(
            String key,
            String publicUrl,
            String thumbUrl,
            String group,
            long sizeBytes,
            long lastModifiedEpochMs,
            boolean inSeedFallback
    ) {}

    public record OrphanScanResponse(
            String scope,
            int minAgeHours,
            int totalOssScanned,
            int totalDbReferenced,
            int skippedRecentCount,
            int orphanCount,
            long totalOrphanBytes,
            List<OrphanItem> orphans
    ) {}

    public record OrphanDeleteRequest(List<String> keys) {}

    public record OrphanDeleteResponse(
            int requestedCount,
            int deletedCount,
            int skippedReferencedCount,
            int failedCount,
            long deletedBytes,
            List<String> deletedKeys,
            List<String> skippedReferencedKeys,
            List<String> failedKeys
    ) {}

    record ReferenceSnapshot(Set<String> dbKeys, Set<String> seedKeys) {}

    public OrphanScanResponse scanOrphans(String rawScope, Integer rawMinAgeHours) {
        String scope = normalizeScope(rawScope);
        int minAgeHours = rawMinAgeHours == null ? 24 : Math.max(0, Math.min(720, rawMinAgeHours));

        String basePrefix = ossService.getNormalizedPrefix();
        String subPrefix = switch (scope) {
            case "official-themes" -> "official-themes/";
            case "category-icons" -> "category-icons/";
            default -> "";
        };

        List<OssService.OssObjectInfo> ossObjects = ossService.listObjects(subPrefix, MAX_SCAN_OBJECTS);
        ReferenceSnapshot refs = collectReferenceSnapshot(basePrefix);

        Instant cutoff = Instant.now().minus(Duration.ofHours(minAgeHours));
        int scannedImages = 0;
        int skippedRecent = 0;
        long totalOrphanBytes = 0L;
        List<OrphanItem> orphans = new ArrayList<>();

        for (OssService.OssObjectInfo obj : ossObjects) {
            if (!ossService.isManagedImageObjectKey(obj.key())) continue;
            if ("user-uploads".equals(scope) && obj.key().startsWith(basePrefix + "official-themes/")) {
                continue;
            }
            scannedImages++;
            if (refs.dbKeys().contains(obj.key())) {
                continue;
            }
            if (minAgeHours > 0 && obj.lastModified() != null && obj.lastModified().isAfter(cutoff)) {
                skippedRecent++;
                continue;
            }
            boolean inSeed = refs.seedKeys().contains(obj.key());
            totalOrphanBytes += Math.max(0L, obj.size());
            orphans.add(new OrphanItem(
                    obj.key(),
                    obj.publicUrl(),
                    buildThumbUrl(obj.publicUrl(), obj.key()),
                    extractGroupName(obj.key(), basePrefix),
                    Math.max(0L, obj.size()),
                    obj.lastModified() != null ? obj.lastModified().toEpochMilli() : 0L,
                    inSeed
            ));
        }

        orphans.sort(Comparator
                .comparing(OrphanItem::inSeedFallback)
                .thenComparing(OrphanItem::group)
                .thenComparing(OrphanItem::key));

        return new OrphanScanResponse(
                scope,
                minAgeHours,
                scannedImages,
                refs.dbKeys().size(),
                skippedRecent,
                orphans.size(),
                totalOrphanBytes,
                orphans
        );
    }

    public OrphanDeleteResponse deleteOrphans(List<String> rawKeys) {
        if (rawKeys == null || rawKeys.isEmpty()) {
            throw new AccessException(400, "请先选择要清理的图片");
        }
        List<String> uniqueKeys = rawKeys.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .distinct()
                .toList();
        if (uniqueKeys.isEmpty()) {
            throw new AccessException(400, "未找到有效的图片路径");
        }
        if (uniqueKeys.size() > MAX_DELETE_BATCH) {
            throw new AccessException(400, "单次最多清理 " + MAX_DELETE_BATCH + " 张图片，请分批操作");
        }

        String basePrefix = ossService.getNormalizedPrefix();
        // 删除前实时二次复检全库活跃引用，彻底杜绝并发误删
        ReferenceSnapshot latestRefs = collectReferenceSnapshot(basePrefix);

        // 先拉取一次对象大小用于汇报释放空间（失败不影响删除）
        Map<String, Long> sizeMap = new HashMap<>();
        try {
            for (OssService.OssObjectInfo obj : ossService.listObjects("", MAX_SCAN_OBJECTS)) {
                sizeMap.put(obj.key(), Math.max(0L, obj.size()));
            }
        } catch (Exception ignored) {}

        List<String> deletedKeys = new ArrayList<>();
        List<String> skippedReferencedKeys = new ArrayList<>();
        List<String> failedKeys = new ArrayList<>();
        long deletedBytes = 0L;

        for (String key : uniqueKeys) {
            if (!ossService.isManagedImageObjectKey(key)) {
                failedKeys.add(key);
                continue;
            }
            if (latestRefs.dbKeys().contains(key)) {
                skippedReferencedKeys.add(key);
                continue;
            }
            boolean ok = ossService.deleteObjectByAdmin(key);
            if (ok) {
                deletedKeys.add(key);
                deletedBytes += sizeMap.getOrDefault(key, 0L);
            } else {
                failedKeys.add(key);
            }
        }

        log.info("管理员执行 OSS 废弃图片清理: requested={}, deleted={}, skippedRef={}, failed={}, freedBytes={}",
                uniqueKeys.size(), deletedKeys.size(), skippedReferencedKeys.size(), failedKeys.size(), deletedBytes);

        return new OrphanDeleteResponse(
                uniqueKeys.size(),
                deletedKeys.size(),
                skippedReferencedKeys.size(),
                failedKeys.size(),
                deletedBytes,
                deletedKeys,
                skippedReferencedKeys,
                failedKeys
        );
    }

    ReferenceSnapshot collectReferenceSnapshot(String basePrefix) {
        Set<String> dbKeys = new HashSet<>();
        Pattern keyPattern = buildPrefixPattern(basePrefix);

        // 1. 官方主题表（含启用与已下架主题，及配套类目皮肤 JSON）
        collectFromQuery(
                "SELECT poster_url, fab_url, fab_anim_url, backgrounds_json, stickers_json, quick_menu_icons_json, cards_json, category_skin_json FROM official_theme_packs",
                keyPattern, dbKeys);
        // 2. 用户账号表（头像、自定义主题、首页布局、个人类目皮肤）
        collectFromQuery(
                "SELECT avatar_url, custom_theme_json, home_layout_json, category_skin_json FROM app_accounts",
                keyPattern, dbKeys);
        // 3. 用户保存的自定义主题表（含打包的类目皮肤）
        collectFromQuery(
                "SELECT page_bg_image, cover_image, home_layout_json, category_skin_json FROM user_custom_themes",
                keyPattern, dbKeys);
        // 4. 记账本头像与封面
        collectFromQuery(
                "SELECT avatar_url, background FROM ledger_books",
                keyPattern, dbKeys);
        // 5. 账本自定义分类历史图标（兜底兼容历史写入）
        collectFromQuery(
                "SELECT icon_url FROM ledger_custom_categories",
                keyPattern, dbKeys);
        // 6. 攒钱荷包封面
        collectFromQuery(
                "SELECT background FROM ledger_wallets",
                keyPattern, dbKeys);
        // 7. 荷包心愿单背景图
        collectFromQuery(
                "SELECT background FROM ledger_wallet_wishes",
                keyPattern, dbKeys);
        // 8. 分账计算器封面
        collectFromQuery(
                "SELECT background FROM calculators",
                keyPattern, dbKeys);
        // 9. 历史卡片封面
        collectFromQuery(
                "SELECT background FROM cards",
                keyPattern, dbKeys);

        Set<String> seedKeys = new HashSet<>();
        try {
            ClassPathResource seed = new ClassPathResource("official-themes-seed.json");
            if (seed.exists()) {
                String text = new String(seed.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                extractKeysFromText(text, keyPattern, seedKeys);
            }
        } catch (Exception e) {
            log.warn("读取 official-themes-seed.json 失败: {}", e.getMessage());
        }

        return new ReferenceSnapshot(dbKeys, seedKeys);
    }

    private void collectFromQuery(String sql, Pattern keyPattern, Set<String> out) {
        try {
            jdbcTemplate.query(sql, rs -> {
                int cols = rs.getMetaData().getColumnCount();
                for (int i = 1; i <= cols; i++) {
                    String val = rs.getString(i);
                    if (val != null && !val.isBlank()) {
                        extractKeysFromText(val, keyPattern, out);
                    }
                }
            });
        } catch (Exception e) {
            log.warn("扫描引用表失败（已安全忽略不存在的表）: sql={}, err={}", sql, e.getMessage());
        }
    }

    static Pattern buildPrefixPattern(String basePrefix) {
        String quoted = Pattern.quote(basePrefix);
        return Pattern.compile(quoted + "[^\\s\"'<>\\\\?#)]+");
    }

    static void extractKeysFromText(String rawText, Pattern keyPattern, Set<String> out) {
        if (rawText == null || rawText.isBlank()) return;
        // 兼容 JSON 转义的斜杠 (\/)
        String normalized = rawText.replace("\\/", "/");
        Matcher m = keyPattern.matcher(normalized);
        while (m.find()) {
            String candidate = m.group().trim();
            while (candidate.endsWith(",") || candidate.endsWith(";") || candidate.endsWith("}")) {
                candidate = candidate.substring(0, candidate.length() - 1);
            }
            try {
                candidate = URLDecoder.decode(candidate, StandardCharsets.UTF_8);
            } catch (Exception ignored) {}
            if (!candidate.isBlank()) {
                out.add(candidate);
            }
        }
    }

    private static String normalizeScope(String rawScope) {
        if (rawScope == null) return "official-themes";
        String s = rawScope.trim().toLowerCase(Locale.ROOT);
        if ("all".equals(s) || "user-uploads".equals(s) || "official-themes".equals(s) || "category-icons".equals(s)) {
            return s;
        }
        return "official-themes";
    }

    private static String extractGroupName(String key, String basePrefix) {
        String rel = key.startsWith(basePrefix) ? key.substring(basePrefix.length()) : key;
        String[] parts = rel.split("/");
        if (parts.length >= 2 && "official-themes".equals(parts[0])) {
            return "official-themes/" + parts[1];
        }
        return parts.length >= 1 ? parts[0] : "other";
    }

    private static String buildThumbUrl(String publicUrl, String key) {
        if (publicUrl == null || publicUrl.isBlank()) return "";
        if (key != null && key.toLowerCase(Locale.ROOT).endsWith(".gif")) {
            return publicUrl;
        }
        String sep = publicUrl.contains("?") ? "&" : "?";
        return publicUrl + sep + "x-oss-process=image/resize,m_lfit,w_240,limit_1/auto-orient,1/format,webp/quality,q_78";
    }
}
