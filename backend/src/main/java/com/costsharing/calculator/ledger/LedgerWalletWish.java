package com.costsharing.calculator.ledger;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 攒钱荷包心愿单（按当前余额顺序分配进度并逐步点亮卡片；攒满高亮，标记已圆梦后永久锁定高光并释放余额点亮下一个心愿）。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "ledger_wallet_wishes", indexes = {
        @Index(name = "idx_wallet_wish_wallet", columnList = "wallet_id,achieved,sort_order")
})
public class LedgerWalletWish {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "wallet_id", nullable = false)
    private Long walletId;

    @Column(name = "book_id", nullable = false)
    private Long bookId;

    @Column(nullable = false, length = 60)
    private String title;

    @Column(nullable = false, length = 32)
    private String icon = "sparkles";

    @Column(name = "target_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal targetAmount;

    @Column(length = 200)
    private String note;

    /** 可选：关联该荷包下的一个分类（例如「海南旅行」），圆梦后展示实际花费。 */
    @Column(name = "category_id")
    private Long categoryId;

    /** 是否已标记圆梦（锁定永久点亮高光，不再占用当前荷包余额池）。 */
    @Column(nullable = false)
    private boolean achieved = false;

    @Column(name = "achieved_at")
    private LocalDateTime achievedAt;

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
