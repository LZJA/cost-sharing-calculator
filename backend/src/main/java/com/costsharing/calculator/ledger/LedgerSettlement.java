package com.costsharing.calculator.ledger;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 共享账本月度极简 AA 清算与结清状态记录。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "ledger_settlements",
        uniqueConstraints = @UniqueConstraint(name = "uk_ledger_settlement_book_ym", columnNames = {"book_id", "year", "month"}))
public class LedgerSettlement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "book_id", nullable = false)
    private Long bookId;

    @Column(nullable = false)
    private Integer year;

    @Column(nullable = false)
    private Integer month;

    @Column(name = "total_expense", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalExpense = BigDecimal.ZERO;

    @Column(name = "per_person_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal perPersonAmount = BigDecimal.ZERO;

    @Column(name = "transfers_json", columnDefinition = "TEXT")
    private String transfersJson;

    @Column(nullable = false)
    private boolean settled = false;

    @Column(name = "settled_by")
    private Long settledBy;

    @Column(name = "settled_at")
    private LocalDateTime settledAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
