package com.costsharing.calculator.theme;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

/**
 * 好友邀请拉新记录表。对 invitee_account_id 建唯一索引，确保每个新微信账号终身只计一次有效拉新。
 */
@Data
@Entity
@Table(
        name = "referral_records",
        indexes = {
                @Index(name = "idx_rr_inviter_created", columnList = "inviter_account_id,created_at")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_rr_invitee", columnNames = {"invitee_account_id"})
        }
)
public class ReferralRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "inviter_account_id", nullable = false)
    private Long inviterAccountId;

    @Column(name = "invitee_account_id", nullable = false)
    private Long inviteeAccountId;

    @Column(name = "scene", nullable = false, length = 24)
    private String scene = "share";

    @Column(name = "pack_key", length = 64)
    private String packKey;

    @Column(name = "tickets_to_inviter", nullable = false)
    private Integer ticketsToInviter = 1;

    @Column(name = "slots_to_inviter", nullable = false)
    private Integer slotsToInviter = 2;

    @Column(name = "tickets_to_invitee", nullable = false)
    private Integer ticketsToInvitee = 1;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
        if (scene == null || scene.isBlank()) scene = "share";
        if (ticketsToInviter == null) ticketsToInviter = 1;
        if (slotsToInviter == null) slotsToInviter = 2;
        if (ticketsToInvitee == null) ticketsToInvitee = 1;
    }
}
