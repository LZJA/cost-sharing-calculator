package com.costsharing.calculator.theme;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

/**
 * 官方整套主题配置表（含全局配色、OSS 图集、快捷记账图标与首页 12 列卡片布局 JSON）。
 * 后续上新主题仅需上传 OSS 并在本表写入一条记录，小程序与后端均无需重新发版。
 */
@Data
@Entity
@Table(
        name = "official_theme_packs",
        indexes = {
                @Index(name = "idx_otp_enabled_sort", columnList = "enabled,sort_order"),
                @Index(name = "idx_otp_category_key", columnList = "category_key")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_otp_theme_key", columnNames = {"theme_key"}),
                @UniqueConstraint(name = "uk_otp_slug", columnNames = {"slug"})
        }
)
public class OfficialThemePack {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "theme_key", nullable = false, length = 64)
    private String themeKey;

    @Column(name = "slug", nullable = false, length = 64)
    private String slug;

    @Column(name = "name", nullable = false, length = 40)
    private String name;

    @Column(name = "category_key", nullable = false, length = 40)
    private String categoryKey;

    @Column(name = "badge", length = 24)
    private String badge;

    @Column(name = "tagline", length = 120)
    private String tagline;

    @Column(name = "is_dark", nullable = false)
    private Boolean isDark = false;

    @Column(name = "bg_color", nullable = false, length = 16)
    private String bgColor;

    @Column(name = "bg_mode", nullable = false, length = 24)
    private String bgMode = "soft-gradient";

    @Column(name = "accent_color", nullable = false, length = 16)
    private String accentColor;

    @Column(name = "swatches_json", nullable = false, length = 200)
    private String swatchesJson = "[]";

    @Column(name = "poster_url", nullable = false, length = 500)
    private String posterUrl;

    @Column(name = "fab_url", nullable = false, length = 500)
    private String fabUrl;

    @Column(name = "fab_anim_url", length = 500)
    private String fabAnimUrl;

    @Column(name = "fab_image_fit", nullable = false, length = 24)
    private String fabImageFit = "sticker";

    @Column(name = "backgrounds_json", columnDefinition = "TEXT")
    private String backgroundsJson;

    @Column(name = "stickers_json", columnDefinition = "TEXT")
    private String stickersJson;

    @Column(name = "quick_menu_icons_json", columnDefinition = "TEXT")
    private String quickMenuIconsJson;

    @Column(name = "cards_json", columnDefinition = "TEXT")
    private String cardsJson;

    @Column(name = "category_skin_json", columnDefinition = "TEXT")
    private String categorySkinJson;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @Column(name = "unlock_mode", length = 16)
    private String unlockMode = "FREE";

    @Column(name = "price_cents")
    private Integer priceCents = 0;

    @Column(name = "enabled", nullable = false)
    private Boolean enabled = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (isDark == null) isDark = false;
        if (bgMode == null || bgMode.isBlank()) bgMode = "soft-gradient";
        if (fabImageFit == null || fabImageFit.isBlank()) fabImageFit = "sticker";
        if (swatchesJson == null || swatchesJson.isBlank()) swatchesJson = "[]";
        if (sortOrder == null) sortOrder = 0;
        if (unlockMode == null || unlockMode.isBlank()) unlockMode = "FREE";
        if (priceCents == null || priceCents < 0) priceCents = 0;
        if (enabled == null) enabled = true;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
