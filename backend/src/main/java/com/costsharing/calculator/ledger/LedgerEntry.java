package com.costsharing.calculator.ledger;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * AI 语音记账簿流水记录。支持个人私密账本与多人共享账本；account_id 标识记账人/付款人。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "ledger_entries", uniqueConstraints = {
        @UniqueConstraint(name = "uk_ledger_book_origin", columnNames = {"book_id", "origin_entry_id"})
}, indexes = {
        @Index(name = "idx_ledger_account_month", columnList = "account_id,year,month"),
        @Index(name = "idx_ledger_account_date", columnList = "account_id,entry_date"),
        @Index(name = "idx_ledger_book_month", columnList = "book_id,year,month"),
        @Index(name = "idx_ledger_book_date", columnList = "book_id,entry_date"),
        @Index(name = "idx_ledger_book_ym_date", columnList = "book_id,year,month,entry_date")
})
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "book_id")
    private Long bookId;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(nullable = false, length = 16)
    private String type = LedgerCategoryCatalog.TYPE_EXPENSE;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "category_key", nullable = false, length = 40)
    private String categoryKey;

    @Column(name = "category_name", nullable = false, length = 40)
    private String categoryName;

    @Column(name = "category_emoji", nullable = false, length = 16)
    private String categoryEmoji = "📝";

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 300)
    private String note;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(nullable = false)
    private Integer year;

    @Column(nullable = false)
    private Integer month;

    @Column(name = "payment_method", nullable = false, length = 32)
    private String paymentMethod = "微信支付";

    @Column(name = "source_type", nullable = false, length = 16)
    private String sourceType = "MANUAL";

    @Column(name = "raw_input", length = 500)
    private String rawInput;

    @Column(name = "linked_bill_id")
    private Long linkedBillId;

    @Column(name = "linked_calculator_id")
    private Long linkedCalculatorId;

    @Column(name = "linked_calculator_name", length = 100)
    private String linkedCalculatorName;

    @Column(name = "origin_entry_id")
    private Long originEntryId;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Transient
    private String recorderName;

    @Transient
    private Boolean canEdit;

    @Transient
    private String parentCategoryKey;

    @Transient
    private String parentCategoryName;
}
