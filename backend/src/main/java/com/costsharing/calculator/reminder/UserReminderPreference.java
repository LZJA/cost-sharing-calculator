package com.costsharing.calculator.reminder;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 用户微信一次性订阅消息提醒偏好与剩余配额。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "user_reminder_preferences", indexes = {
        @Index(name = "idx_urp_daily_active", columnList = "daily_reminder_enabled,daily_quota"),
        @Index(name = "idx_urp_partner_active", columnList = "partner_notify_enabled,partner_quota")
})
public class UserReminderPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false, unique = true)
    private Long accountId;

    @Column(name = "daily_reminder_enabled", nullable = false)
    private boolean dailyReminderEnabled = false;

    @Column(name = "daily_remind_hour", nullable = false)
    private int dailyRemindHour = 21;

    @Column(name = "daily_remind_minute", nullable = false)
    private int dailyRemindMinute = 0;

    @Column(name = "daily_quota", nullable = false)
    private int dailyQuota = 0;

    @Column(name = "last_daily_sent_date")
    private LocalDate lastDailySentDate;

    @Column(name = "partner_notify_enabled", nullable = false)
    private boolean partnerNotifyEnabled = false;

    @Column(name = "partner_quota", nullable = false)
    private int partnerQuota = 0;

    @Column(name = "last_partner_sent_at")
    private LocalDateTime lastPartnerSentAt;

    @Column(name = "last_error_code")
    private Integer lastErrorCode;

    @Column(name = "last_error_msg", length = 200)
    private String lastErrorMsg;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
