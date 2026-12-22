package com.costsharing.calculator.theme;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

/**
 * 官方风格主题类目表（数据库动态配置，新增或改名类目无需发版）。
 */
@Data
@Entity
@Table(
        name = "official_theme_categories",
        indexes = {
                @Index(name = "idx_otc_enabled_sort", columnList = "enabled,sort_order")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_otc_key", columnNames = {"category_key"})
        }
)
public class OfficialThemeCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "category_key", nullable = false, length = 40)
    private String categoryKey;

    @Column(name = "label", nullable = false, length = 40)
    private String label;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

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
        if (sortOrder == null) sortOrder = 0;
        if (enabled == null) enabled = true;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
