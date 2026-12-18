package com.costsharing.calculator.analytics;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 小程序行为埋点事件表（脱敏结构化属性，仅用于活跃度、漏斗与功能热力分析）。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "analytics_events", indexes = {
        @Index(name = "idx_ae_created_event", columnList = "created_at,event_name"),
        @Index(name = "idx_ae_account_created", columnList = "account_id,created_at")
})
public class AnalyticsEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "session_id", length = 64)
    private String sessionId;

    @Column(name = "event_name", nullable = false, length = 64)
    private String eventName;

    @Column(length = 64)
    private String page;

    @Column(name = "book_id")
    private Long bookId;

    @Column(name = "props_json", columnDefinition = "TEXT")
    private String propsJson;

    @Column(name = "client_version", length = 32)
    private String clientVersion;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
