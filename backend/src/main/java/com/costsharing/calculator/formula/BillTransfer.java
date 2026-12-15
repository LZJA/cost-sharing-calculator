package com.costsharing.calculator.formula;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** 基于垫付人与各成员分摊额计算出的最小净转账项，支持逐条勾选已收/待收。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BillTransfer {

    private String id;
    private String fromKey;
    private String fromName;
    private String toKey;
    private String toName;
    private BigDecimal amount;
    private boolean paid;
    private String paidAt;
}
