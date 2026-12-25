package com.costsharing.calculator.theme;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

/**
 * 用户保存的个性化主题独立子表。
 * 与 app_accounts 解耦，平时所有业务接口鉴权（authenticate）零加载开销；
 * 仅在用户打开「外观主题」或「我的」页时按需读取，支持打包完整首页布局与 OSS 背景图。
 */
@Data
@Entity
@Table(
        name = "user_custom_themes",
        indexes = {
                @Index(name = "idx_uct_account_updated", columnList = "account_id,updated_at")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_uct_account_uid", columnNames = {"account_id", "theme_uid"})
        }
)
public class UserCustomTheme {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "theme_uid", nullable = false, length = 40)
    private String themeUid;

    @Column(name = "name", nullable = false, length = 24)
    private String name;

    @Column(name = "category", nullable = false, length = 32)
    private String category = "custom";

    @Column(name = "bg_color", nullable = false, length = 16)
    private String bgColor = "#FFEAF2";

    @Column(name = "bg_mode", nullable = false, length = 24)
    private String bgMode = "soft-gradient";

    @Column(name = "accent_color", nullable = false, length = 16)
    private String accentColor = "#FF4D8D";

    @Column(name = "page_bg_image", length = 500)
    private String pageBgImage;

    @Column(name = "bg_mask", nullable = false)
    private Integer bgMask = 15;

    @Column(name = "include_home_layout", nullable = false)
    private Boolean includeHomeLayout = false;

    @Column(name = "home_layout_json", columnDefinition = "TEXT")
    private String homeLayoutJson;

    @Column(name = "include_category_skin")
    private Boolean includeCategorySkin = false;

    @Column(name = "category_skin_json", columnDefinition = "TEXT")
    private String categorySkinJson;

    @Column(name = "cover_image", length = 500)
    private String coverImage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (includeCategorySkin == null) includeCategorySkin = false;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
