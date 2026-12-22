package com.costsharing.calculator.ledger;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 攒钱荷包内自定义分类（例如旅游荷包下的「海南旅行」「深圳旅行」等），用于按专项/行程统计花费与归类。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "ledger_wallet_categories", uniqueConstraints = {
        @UniqueConstraint(name = "uk_wallet_cat_name", columnNames = {"wallet_id", "name"})
}, indexes = {
        @Index(name = "idx_wallet_cat_wallet", columnList = "wallet_id,sort_order")
})
public class LedgerWalletCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "wallet_id", nullable = false)
    private Long walletId;

    @Column(name = "book_id", nullable = false)
    private Long bookId;

    @Column(nullable = false, length = 40)
    private String name;

    @Column(nullable = false, length = 32)
    private String icon = "tag";

    @Column(nullable = false, length = 24)
    private String color = "pink";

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
