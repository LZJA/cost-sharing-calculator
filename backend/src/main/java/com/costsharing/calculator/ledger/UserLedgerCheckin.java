package com.costsharing.calculator.ledger;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 用户每日无消费打卡记录（按账号 + 账本维度独立隔离，避免不同账本互相干扰；同时跨账本汇入个人连续坚持记账天数）。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "user_ledger_checkins", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_ledger_checkin_account_book_date", columnNames = {"account_id", "book_id", "checkin_date"})
}, indexes = {
        @Index(name = "idx_user_ledger_checkin_account_book_date", columnList = "account_id,book_id,checkin_date"),
        @Index(name = "idx_user_ledger_checkin_book_date", columnList = "book_id,checkin_date")
})
public class UserLedgerCheckin {

    public static final String TYPE_NO_SPEND = "NO_SPEND";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "book_id")
    private Long bookId;

    @Column(name = "checkin_date", nullable = false)
    private LocalDate checkinDate;

    @Column(name = "checkin_type", nullable = false, length = 20)
    private String checkinType = TYPE_NO_SPEND;

    @Column(name = "reason_tag", length = 32)
    private String reasonTag;

    @Column(length = 100)
    private String note;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
