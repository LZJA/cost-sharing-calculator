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
 * 攒钱荷包资金变动明细（支持结余转入、直接存入、记账支取、手动转出）。
 */
@Data
@NoArgsConstructor
@Entity
@Table(name = "ledger_wallet_transactions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_wallet_tx_entry", columnNames = {"linked_entry_id"})
}, indexes = {
        @Index(name = "idx_wtx_wallet_ym", columnList = "wallet_id,year,month,tx_date"),
        @Index(name = "idx_wtx_wallet_cat", columnList = "wallet_id,wallet_category_id"),
        @Index(name = "idx_wtx_wallet_wish", columnList = "wallet_id,wish_id"),
        @Index(name = "idx_wtx_book_surplus", columnList = "book_id,account_id,source_type,source_year,source_month")
})
public class LedgerWalletTransaction {

    public static final String TX_DEPOSIT = "DEPOSIT";
    public static final String TX_ENTRY_EXPENSE = "ENTRY_EXPENSE";
    public static final String TX_MANUAL_OUT = "MANUAL_OUT";

    public static final String SOURCE_MONTHLY_SURPLUS = "MONTHLY_SURPLUS";
    public static final String SOURCE_DIRECT = "DIRECT";
    public static final String SOURCE_LEDGER_ENTRY = "LEDGER_ENTRY";
    public static final String SOURCE_MANUAL = "MANUAL";
    public static final String SOURCE_WISH_FULFILL = "WISH_FULFILL";

    /** 心愿资金变动效果：SPEND = 为实现该心愿买单（进度不倒退）；BORROW = A1 应急挪用（已筹与进度回退）。 */
    public static final String WISH_EFFECT_SPEND = "SPEND";
    public static final String WISH_EFFECT_BORROW = "BORROW";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "wallet_id", nullable = false)
    private Long walletId;

    @Column(name = "book_id", nullable = false)
    private Long bookId;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "tx_type", nullable = false, length = 20)
    private String txType;

    @Column(name = "source_type", nullable = false, length = 24)
    private String sourceType;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "balance_after", nullable = false, precision = 12, scale = 2)
    private BigDecimal balanceAfter = BigDecimal.ZERO.setScale(2);

    @Column(name = "tx_date", nullable = false)
    private LocalDate txDate;

    @Column(nullable = false)
    private Integer year;

    @Column(nullable = false)
    private Integer month;

    /** 当 sourceType = MONTHLY_SURPLUS 时记录归属的结余年份（支持跨月补转上月结余）。 */
    @Column(name = "source_year")
    private Integer sourceYear;

    /** 当 sourceType = MONTHLY_SURPLUS 时记录归属的结余月份。 */
    @Column(name = "source_month")
    private Integer sourceMonth;

    /** 当 txType = ENTRY_EXPENSE 时关联 ledger_entries.id，全局唯一防止重复扣款。 */
    @Column(name = "linked_entry_id")
    private Long linkedEntryId;

    /** 可选：所属荷包内子分类 ID（如旅游荷包下的「海南旅行」）。 */
    @Column(name = "wallet_category_id")
    private Long walletCategoryId;

    /** 可选：所属荷包内子分类名称快照。 */
    @Column(name = "wallet_category_name", length = 60)
    private String walletCategoryName;

    /** 可选：关联心愿单 ID（存入时表示攒入心愿；支取/转出时配合 wishEffect 表示为心愿买单或 A1 应急挪用）。 */
    @Column(name = "wish_id")
    private Long wishId;

    /** 可选：关联心愿单名称快照。 */
    @Column(name = "wish_title", length = 60)
    private String wishTitle;

    /** 可选：本笔流水中归属到 wishId 的精确金额（存入超额溢出或心愿+自由余额混合支付时可小于 amount；旧数据为空时等价于 amount）。 */
    @Column(name = "wish_amount", precision = 12, scale = 2)
    private BigDecimal wishAmount;

    /** 可选：支取/转出对心愿的影响类型：SPEND（心愿买单，不退进度）/ BORROW（A1 应急挪用，进度回退）。 */
    @Column(name = "wish_effect", length = 16)
    private String wishEffect;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 300)
    private String note;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public boolean isInflow() {
        return TX_DEPOSIT.equals(txType);
    }
}
