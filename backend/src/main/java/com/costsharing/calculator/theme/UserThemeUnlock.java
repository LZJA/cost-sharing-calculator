package com.costsharing.calculator.theme;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

/**
 * 用户已永久解锁的精品主题包记录表（支持拉新兑换券、后台赠送及未来微信虚拟支付）。
 */
@Data
@Entity
@Table(
        name = "user_theme_unlocks",
        indexes = {
                @Index(name = "idx_utu_account", columnList = "account_id")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_utu_account_theme", columnNames = {"account_id", "theme_key"})
        }
)
public class UserThemeUnlock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "theme_key", nullable = false, length = 64)
    private String themeKey;

    @Column(name = "source", nullable = false, length = 24)
    private String source = "TICKET";

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
        if (source == null || source.isBlank()) source = "TICKET";
    }
}
