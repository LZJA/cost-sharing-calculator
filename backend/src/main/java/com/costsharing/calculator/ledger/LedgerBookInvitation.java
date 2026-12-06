package com.costsharing.calculator.ledger;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 共享账本微信邀请记录。只存随机令牌的 SHA-256 摘要，7 天有效、单次使用、支持撤销。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "ledger_book_invitations", indexes = {
        @Index(name = "idx_ledger_invite_book", columnList = "book_id")
})
public class LedgerBookInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "book_id", nullable = false)
    private Long bookId;

    @JsonIgnore
    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private boolean revoked = false;

    @Column(name = "accepted_by")
    private Long acceptedBy;
}
