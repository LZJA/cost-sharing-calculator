package com.costsharing.calculator.formula;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/** 单个成员在某一步分摊中的费用明细，用于对账透明展示。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShareDetail {

    private String label;
    private String source;
    private BigDecimal amount;
    private String note;
}
