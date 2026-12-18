package com.costsharing.calculator.analytics;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 管理员手动标记排除的账号（审核机器人、体验版测试号等），不计入真实业务统计。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "analytics_excluded_accounts")
public class AnalyticsExcludedAccount {

    @Id
    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(nullable = false, length = 32)
    private String reason = "AUDIT_BOT";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public AnalyticsExcludedAccount(Long accountId, String reason) {
        this.accountId = accountId;
        this.reason = (reason == null || reason.isBlank()) ? "AUDIT_BOT" : reason.trim();
    }
}
