package com.costsharing.calculator.ledger;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 记账本预算设置：categoryKey = "__TOTAL__" 表示月总预算，其余值表示分类预算。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "ledger_budgets",
        uniqueConstraints = @UniqueConstraint(name = "uk_ledger_budget_book_cat", columnNames = {"book_id", "category_key"}),
        indexes = @Index(name = "idx_ledger_budget_book", columnList = "book_id"))
public class LedgerBudget {

    public static final String TOTAL_KEY = "__TOTAL__";
    public static final String USER_TOTAL_PREFIX = "__USER_TOTAL__:";

    public static String userTotalKey(Long accountId) {
        return USER_TOTAL_PREFIX + accountId;
    }

    public static boolean isUserTotalKey(String key) {
        return key != null && key.startsWith(USER_TOTAL_PREFIX);
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "book_id", nullable = false)
    private Long bookId;

    @Column(name = "category_key", nullable = false, length = 40)
    private String categoryKey = TOTAL_KEY;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
