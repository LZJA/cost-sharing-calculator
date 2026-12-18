package com.costsharing.calculator.ledger;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 单条记账流水在分账结算后各账本成员的实际承担份额快照。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LedgerEntryShare {

    private Long accountId;

    private String displayName;

    private BigDecimal amount;
}
