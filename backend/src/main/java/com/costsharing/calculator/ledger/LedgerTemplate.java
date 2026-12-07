package com.costsharing.calculator.ledger;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 快捷记账模板 & 每月固定周期账单（如房租、宽带、地铁月卡、会员）。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "ledger_templates",
        indexes = {
                @Index(name = "idx_ledger_template_book", columnList = "book_id"),
                @Index(name = "idx_ledger_template_book_account", columnList = "book_id,account_id")
        })
public class LedgerTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "book_id", nullable = false)
    private Long bookId;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(nullable = false, length = 16)
    private String type = LedgerCategoryCatalog.TYPE_EXPENSE;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "category_key", nullable = false, length = 48)
    private String categoryKey;

    @Column(name = "category_name", nullable = false, length = 40)
    private String categoryName;

    @Column(name = "category_emoji", nullable = false, length = 16)
    private String categoryEmoji = "📝";

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 300)
    private String note;

    @Column(name = "payment_method", nullable = false, length = 32)
    private String paymentMethod = "微信支付";

    @Column(nullable = false)
    private boolean recurring = false;

    @Column(name = "day_of_month")
    private Integer dayOfMonth;

    @Column(name = "last_applied_month", length = 7)
    private String lastAppliedMonth;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
