package com.costsharing.calculator.ledger;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 记账簿请求与响应数据结构（含多账本、共享邀请与成员统计）。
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
        private Long bookId;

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

    @Data
    public static class CreateBookRequest {
        @NotBlank(message = "请填写账本名称")
        @Size(max = 60, message = "账本名称不能超过 60 个字")
        private String name;

        @Size(max = 16, message = "图标过长")
        private String icon;

        private Long defaultCalculatorId;
    }

    @Data
    public static class UpdateBookRequest {
        @Size(max = 60, message = "账本名称不能超过 60 个字")
        private String name;

        @Size(max = 16, message = "图标过长")
        private String icon;

        private Long defaultCalculatorId;

        private Boolean clearDefaultCalculator;
    }

    public record BookMemberView(
            Long accountId,
            String displayName,
            String role,
            Instant joinedAt
    ) {}

    public record BookSummary(
            Long id,
            String name,
            String icon,
            boolean personal,
            Long ownerId,
            String ownerName,
            String currentRole,
            int memberCount,
            List<BookMemberView> members,
            Long defaultCalculatorId,
            String defaultCalculatorName
    ) {}

    public record BookMembersResponse(
            BookSummary book,
            List<BookMemberView> members,
            List<LedgerBookInvitation> invitations,
            String currentRole
    ) {}

    public record BookInviteLink(
            Long id,
            String token,
            Instant expiresAt
    ) {}

    public record BookInvitePreview(
            Long bookId,
            String bookName,
            String bookIcon,
            String ownerName,
            int memberCount,
            boolean alreadyJoined
    ) {}

    public record BookAcceptResult(
            Long bookId,
            String bookName
    ) {}

    public record MemberStat(
            Long accountId,
            String displayName,
            String role,
            BigDecimal expense,
            BigDecimal income,
            int count,
            double expensePercentage
    ) {}

    public record DailySummary(
            String date,
            int day,
            BigDecimal expense,
            BigDecimal income,
            int count
    ) {}

    public record MonthLedgerResponse(
            Long bookId,
            String bookName,
            boolean personal,
            String currentRole,
            Long defaultCalculatorId,
            String defaultCalculatorName,
            int year,
            int month,
            BigDecimal totalExpense,
            BigDecimal totalIncome,
            BigDecimal balance,
            int entryCount,
            List<DailySummary> dailySummaries,
            List<MemberStat> memberStats,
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
            Long bookId,
            String bookName,
            boolean personal,
            Long defaultCalculatorId,
            String defaultCalculatorName,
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
            List<MemberStat> memberStats,
            List<TrendPoint> trend,
            List<LedgerEntry> topExpenses
    ) {}
}
