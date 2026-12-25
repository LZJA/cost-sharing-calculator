package com.costsharing.calculator.ledger;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 按账本维度的自定义记账分类，自动参与手动记账、筛选和 AI 语音/文字解析。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "ledger_custom_categories",
        uniqueConstraints = @UniqueConstraint(name = "uk_ledger_custom_cat_key", columnNames = {"book_id", "category_key"}),
        indexes = @Index(name = "idx_ledger_custom_cat_book", columnList = "book_id,type"))
public class LedgerCustomCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "book_id", nullable = false)
    private Long bookId;

    @Column(nullable = false, length = 16)
    private String type = LedgerCategoryCatalog.TYPE_EXPENSE;

    @Column(name = "category_key", nullable = false, length = 48)
    private String categoryKey;

    @Column(name = "parent_key", length = 48)
    private String parentKey;

    @Column(nullable = false, length = 24)
    private String name;

    @Column(name = "icon_name", nullable = false, length = 32)
    private String iconName = "tag";

    @Column(nullable = false, length = 16)
    private String color = "#ff6b9d";

    @Column(name = "bg_color", nullable = false, length = 16)
    private String bgColor = "#fff0f6";

    /**
     * CUSTOM = 用户自建分类；BUILTIN_OVERRIDE = 对内置分类的改名/改图标/换大类/排序/软删除覆写
     */
    @Column(name = "origin", length = 24)
    private String origin = LedgerCategoryCatalog.ORIGIN_CUSTOM;

    @Column(name = "hidden")
    private Boolean hidden = false;

    @Column(name = "sort_order")
    private Integer sortOrder = 0;

    @Column(name = "icon_url", length = 500)
    private String iconUrl;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreateDefaults() {
        if (origin == null || origin.isBlank()) origin = LedgerCategoryCatalog.ORIGIN_CUSTOM;
        if (hidden == null) hidden = false;
        if (sortOrder == null) sortOrder = 0;
    }
}
