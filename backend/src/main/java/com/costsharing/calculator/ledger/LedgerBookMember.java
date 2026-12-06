package com.costsharing.calculator.ledger;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 记账本成员关系表。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "ledger_book_members",
        uniqueConstraints = @UniqueConstraint(name = "uk_ledger_book_member", columnNames = {"book_id", "account_id"}),
        indexes = @Index(name = "idx_ledger_member_account", columnList = "account_id"))
public class LedgerBookMember {

    public static final String ROLE_OWNER = "OWNER";
    public static final String ROLE_MEMBER = "MEMBER";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "book_id", nullable = false)
    private Long bookId;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(nullable = false, length = 16)
    private String role = ROLE_MEMBER;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt = Instant.now();
}
