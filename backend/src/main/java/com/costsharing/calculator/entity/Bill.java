package com.costsharing.calculator.entity;

import com.costsharing.calculator.formula.BillTransfer;
import com.costsharing.calculator.formula.ShareResult;
import com.costsharing.calculator.formula.FeeAmount;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 通用账单。每人金额记在 shares 里，并带上当时的名字，改名不影响旧账。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "bills", indexes = {
        @Index(name = "idx_bill_calculator_month", columnList = "calculator_id,year,month")
})
public class Bill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "calculator_id", nullable = false)
    private Long calculatorId;

    private Long createdBy;

    @Transient private boolean canDelete;

    @Transient private boolean canEdit;

    @Transient private List<Long> syncedBookIds;

    @Column(nullable = false)
    private Integer year;

    @Column(nullable = false)
    private Integer month;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal waterBill = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal electricBill = BigDecimal.ZERO;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal gasBill = BigDecimal.ZERO;

    private Integer totalDays;

    private Integer ownerDays;

    /** 可选：每人独立入住天数映射（memberKey -> days）。 */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    private Map<String, Integer> memberDays;

    @Column(length = 50)
    private String ruleName;

    @Column(length = 300)
    private String note;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    private List<FeeAmount> fees;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "json")
    private List<ShareResult> shares;

    /** 可选：垫付人映射（"*" 表示整单由一人垫付，或按费用 key 分别指定垫付人）。 */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    private Map<String, String> payers;

    /** 可选：按成员直接汇总的先行垫付金额（memberKey -> amount，适配共享账本多人交替垫付）。 */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "paid_amounts", columnDefinition = "json")
    private Map<String, BigDecimal> paidAmounts;

    /** 可选：基于垫付人算出的净转账清单及逐条收款状态。未指定垫付人时为空。 */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    private List<BillTransfer> transfers;

    /** 是否存在未结清转账（仅当指定了垫付人且仍有未收项时为 true）。 */
    private Boolean unsettled = false;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
