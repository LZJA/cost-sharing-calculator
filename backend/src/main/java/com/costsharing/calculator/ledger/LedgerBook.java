package com.costsharing.calculator.ledger;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 记账本主表。每位用户默认拥有一个不可删除的个人账本，并可新建多个共享账本邀请同伴共同记账。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "ledger_books", indexes = {
        @Index(name = "idx_ledger_book_owner_personal", columnList = "owner_id,is_personal")
})
public class LedgerBook {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(nullable = false, length = 16)
    private String icon = "📒";

    @Column(name = "avatar_url", length = 500)
    private String avatar;

    @Column(name = "owner_id", nullable = false)
    private Long ownerId;

    @Column(name = "is_personal", nullable = false)
    private boolean personal = false;

    @Column(name = "default_calculator_id")
    private Long defaultCalculatorId;

    @Column(length = 500)
    private String background;

    @Column(name = "enable_background")
    private Boolean enableBackground = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
