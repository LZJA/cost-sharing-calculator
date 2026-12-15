package com.costsharing.calculator.formula;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/** 落库时把当时的名字和头像一起记下，之后改名不影响旧账单。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShareResult {

    private String key;
    private String name;
    private String emoji;
    private BigDecimal amount;

    /** 可选：该成员的分摊构成明细（按费用项/步骤拆解）。旧账单为 null。 */
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<ShareDetail> details;

    public ShareResult(String key, String name, String emoji, BigDecimal amount) {
        this(key, name, emoji, amount, null);
    }
}
