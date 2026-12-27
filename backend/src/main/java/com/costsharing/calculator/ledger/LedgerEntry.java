package com.costsharing.calculator.ledger;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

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

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "split_shares", columnDefinition = "json")
    private List<LedgerEntryShare> splitShares;

    @Column(name = "split_synced")
    private Boolean splitSynced = false;

    @Column(name = "split_fee_name", length = 60)
    private String splitFeeName;

    @Column(name = "origin_entry_id")
    private Long originEntryId;

    @Column(name = "wallet_id")
    private Long walletId;

    @Column(name = "wallet_name", length = 60)
    private String walletName;

    @Column(name = "wallet_category_id")
    private Long walletCategoryId;

    @Column(name = "wallet_category_name", length = 60)
    private String walletCategoryName;

    @Column(name = "wallet_wish_id")
    private Long walletWishId;

    @Column(name = "wallet_wish_title", length = 60)
    private String walletWishTitle;

    @Column(name = "wallet_wish_effect", length = 16)
    private String walletWishEffect;

    @Column(name = "exclude_from_budget")
    private Boolean excludeFromBudget = false;

    @Column(name = "exclude_from_summary")
    private Boolean excludeFromSummary = false;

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

    /**
     * 本次保存支出时是否自动消解了同日期的「无消费打卡」，用于前端温柔提示。
     */
    @Transient
    private Boolean clearedNoSpendCheckin;

    @Transient
    private String parentCategoryKey;

    @Transient
    private String parentCategoryName;

    /** 当前查询视角下的生效金额（全员视角为账本内实担总额，单人实担视角为该成员实担份额）。 */
    @Transient
    private BigDecimal effectiveAmount;

    /** 当前登录用户在此流水上的实际承担金额（未分账时：本人录入为原金额，他人录入为 0）。 */
    @Transient
    private BigDecimal myShareAmount;

    public boolean hasSplitShares() {
        // 空快照表示该笔由账本外成员承担，null 才表示没有逐笔份额。
        return splitShares != null && (!splitShares.isEmpty() || Boolean.TRUE.equals(splitSynced))
                && !LedgerCategoryCatalog.TYPE_INCOME.equals(type);
    }

    /** 是否由记账本内的攒钱荷包支取（仅支出有效）。 */
    public boolean isWalletFunded() {
        return walletId != null && !LedgerCategoryCatalog.TYPE_INCOME.equals(type);
    }

    /** 是否不计入总收支与统计图表（不计入收支时自动也不计入预算）。 */
    public boolean isExcludedFromSummary() {
        return Boolean.TRUE.equals(excludeFromSummary);
    }

    /** 是否不计入月度预算（仅支出有效；不计入收支时自动也不计入预算）。 */
    public boolean isExcludedFromBudget() {
        return !LedgerCategoryCatalog.TYPE_INCOME.equals(type)
                && (Boolean.TRUE.equals(excludeFromBudget) || Boolean.TRUE.equals(excludeFromSummary));
    }

    /** 账本维度下的有效消费金额（若有原位分摊份额则取账本成员实担之和，避免外部人员报销部分虚增账本总支出）。 */
    public BigDecimal effectiveBookAmount() {
        if (!hasSplitShares()) {
            return LedgerSupport.scale(amount);
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (LedgerEntryShare s : splitShares) {
            if (s != null && s.getAmount() != null && s.getAmount().signum() > 0) {
                sum = sum.add(s.getAmount());
            }
        }
        return LedgerSupport.scale(sum);
    }

    /** 指定成员在此流水上的实际承担金额。 */
    public BigDecimal shareAmountFor(Long targetAccountId) {
        if (targetAccountId == null) {
            return effectiveBookAmount();
        }
        if (hasSplitShares()) {
            BigDecimal sum = BigDecimal.ZERO;
            for (LedgerEntryShare s : splitShares) {
                if (s != null && Objects.equals(s.getAccountId(), targetAccountId) && s.getAmount() != null) {
                    sum = sum.add(s.getAmount());
                }
            }
            return LedgerSupport.scale(sum);
        }
        return Objects.equals(accountId, targetAccountId) ? LedgerSupport.scale(amount) : LedgerSupport.scale(BigDecimal.ZERO);
    }

    /** 指定成员在「按实际承担」视角下是否参与了此流水。 */
    public boolean involvesMember(Long targetAccountId) {
        if (targetAccountId == null) return true;
        if (hasSplitShares()) {
            return shareAmountFor(targetAccountId).signum() > 0;
        }
        return Objects.equals(accountId, targetAccountId);
    }
}
