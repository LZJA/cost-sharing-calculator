package com.costsharing.calculator.ledger;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 记账本内攒钱荷包（按账本隔离，支持个人攒钱与共享基金共同存入/支取）。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "ledger_wallets", indexes = {
        @Index(name = "idx_ledger_wallet_book", columnList = "book_id,archived,sort_order")
})
public class LedgerWallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "book_id", nullable = false)
    private Long bookId;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(nullable = false, length = 32)
    private String icon = "wallet";

    @Column(nullable = false, length = 24)
    private String color = "pink";

    @Column(length = 500)
    private String background;

    @Column(name = "enable_background", nullable = false)
    private boolean enableBackground = true;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO.setScale(2);

    @Column(name = "target_amount", precision = 12, scale = 2)
    private BigDecimal targetAmount;

    @Column(name = "monthly_plan_amount", precision = 12, scale = 2)
    private BigDecimal monthlyPlanAmount;

    /** 从该荷包支取的消费是否不占用日常月度消费预算（默认不占用，仍计入账本总支出与分类统计）。 */
    @Column(name = "exclude_from_budget", nullable = false)
    private boolean excludeFromBudget = true;

    @Column(nullable = false)
    private boolean archived = false;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder = 0;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
