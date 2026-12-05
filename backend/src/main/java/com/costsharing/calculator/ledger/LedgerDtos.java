package com.costsharing.calculator.ledger;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 记账簿请求与响应数据结构。
 */
public final class LedgerDtos {

    private LedgerDtos() {}

    @Data
    public static class EntryRequest {
        private String type = LedgerCategoryCatalog.TYPE_EXPENSE;

        @NotNull(message = "金额不能为空")
        @DecimalMin(value = "0.01", message = "金额必须大于 0")
        private BigDecimal amount;

        private String categoryKey;
        private String categoryName;
        private String categoryEmoji;
        private String title;
        private String note;
        private LocalDate entryDate;
        private String paymentMethod;
        private String sourceType;
        private String rawInput;
    }

    @Data
    public static class BatchCreateRequest {
        @Valid
        @NotEmpty(message = "请至少提供一条记账记录")
        private List<EntryRequest> entries;
    }

    @Data
    public static class LinkBillRequest {
        @NotEmpty(message = "请选择要关联的记账记录")
        private List<Long> entryIds;

        @NotNull(message = "缺少分账账单 ID")
        private Long billId;

        @NotNull(message = "缺少计算器 ID")
        private Long calculatorId;

        private String calculatorName;
    }

    public record DailySummary(
            String date,
            int day,
            BigDecimal expense,
            BigDecimal income,
            int count
    ) {}

    public record MonthLedgerResponse(
            int year,
            int month,
            BigDecimal totalExpense,
            BigDecimal totalIncome,
            BigDecimal balance,
            int entryCount,
            List<DailySummary> dailySummaries,
            List<LedgerEntry> entries
    ) {}

    public record CategoryStat(
            String categoryKey,
            String categoryName,
            String categoryEmoji,
            BigDecimal amount,
            int count,
            double percentage
    ) {}

    public record TrendPoint(
            String label,
            BigDecimal expense,
            BigDecimal income,
            int count
    ) {}

    public record StatisticsResponse(
            String periodType,
            int year,
            Integer month,
            BigDecimal totalExpense,
            BigDecimal totalIncome,
            BigDecimal balance,
            BigDecimal avgExpense,
            int entryCount,
            BigDecimal previousExpense,
            double expenseChangePercent,
            List<CategoryStat> expenseCategories,
            List<CategoryStat> incomeCategories,
            List<TrendPoint> trend,
            List<LedgerEntry> topExpenses
    ) {}
}
