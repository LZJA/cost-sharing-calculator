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
import java.util.Map;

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
        /** 可选：从当前账本的指定攒钱荷包支取（仅支出有效）。 */
        private Long walletId;
        /** 可选：所属荷包内子分类 ID（需归属所选荷包，仅支出有效）。 */
        private Long walletCategoryId;
        /** 可选：指定从荷包内某个心愿单专款支取（或 A1 应急挪用时的目标心愿 ID）。 */
        private Long walletWishId;
        /** 可选：心愿支取效果：SPEND（为该心愿买单，不倒退进度，默认）/ BORROW（A1 自由余额不足应急挪用，进度回退）。 */
        private String walletWishEffect;
        /** 可选：当自由余额不足以覆盖普通支取时，用户经 A1 二次确认后传 true 允许从心愿专款应急补扣。 */
        private Boolean allowBorrowFromWishes;
        /** 可选：从心愿专款买单时，记完后顺手标记该心愿已圆梦并将余款退回荷包自由余额。 */
        private Boolean fulfillWish;
        /** 可选：不计入月度预算（仅支出有效）。 */
        private Boolean excludeFromBudget;
        /** 可选：不计入总收支与图表统计（支出勾此项时自动不计入预算）。 */
        private Boolean excludeFromSummary;
    }

    @Data
    public static class BatchCreateRequest {
        private Long bookId;

        @Valid
        @NotEmpty(message = "请至少提供一条记账记录")
        private List<EntryRequest> entries;
    }

    @Data
    public static class BatchDeleteRequest {
        @NotEmpty(message = "请选择要删除的记账记录")
        @Size(max = 200, message = "单次最多批量删除 200 条记录")
        private List<Long> entryIds;
    }

    public record BatchDeleteResponse(
            int deletedCount,
            int skippedNoPermissionCount
    ) {}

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
    public static class SplitAllocationItem {
        @NotNull(message = "缺少账本成员 ID")
        private Long accountId;

        @NotNull(message = "分摊金额不能为空")
        @DecimalMin(value = "0.01", message = "分摊金额必须大于 0")
        private BigDecimal amount;

        @Size(max = 100, message = "分账成员说明过长")
        private String sourceMemberNames;
    }

    @Data
    public static class ApplySplitResultRequest {
        private Long bookId;

        /** 可选：不传表示仅写入记账本，不关联特定历史分账单。 */
        private Long billId;

        private Long calculatorId;

        @Size(max = 100, message = "计算器名称过长")
        private String calculatorName;

        @NotBlank(message = "请填写账单标题")
        @Size(max = 100, message = "账单标题不能超过 100 个字")
        private String title;

        private String categoryKey;
        private String categoryName;
        private LocalDate entryDate;
        private String paymentMethod;

        @Size(max = 200, message = "备注过长")
        private String note;

        private BigDecimal billTotalAmount;

        private List<Long> replaceSourceEntryIds;

        /** 可选：来源流水 ID -> 计算器费用项 key（用于不同费用项不同分摊比例时的精细原位拆解）。 */
        private Map<Long, String> entryFeeKeys;

        /** 可选：来源流水 ID -> 计算器费用项名称（用于流水上标记归属的费用类型）。 */
        private Map<Long, String> entryFeeNames;

        /** 可选：费用项 key -> (账本成员 accountId -> 该成员在该费用项上实际承担金额)。 */
        private Map<String, Map<Long, BigDecimal>> feeMemberAmounts;

        /** 可选：跨账本同步（如从共享账本同步到个人账本）且携带来源流水时，是否按原流水类目与日期逐笔写入实担明细。 */
        private Boolean preserveDetailsInTarget;

        @Valid
        @NotEmpty(message = "请至少将一位分账成员对应到账本成员")
        private List<SplitAllocationItem> allocations;
    }

    public record ApplySplitResultResponse(
            Long bookId,
            String bookName,
            int replacedCount,
            List<LedgerEntry> createdEntries,
            int updatedInPlaceCount,
            List<LedgerEntry> updatedEntries
    ) {
        public ApplySplitResultResponse(
                Long bookId,
                String bookName,
                int replacedCount,
                List<LedgerEntry> createdEntries) {
            this(bookId, bookName, replacedCount, createdEntries, 0, List.of());
        }
    }

    @Data
    public static class CreateBookRequest {
        @NotBlank(message = "请填写账本名称")
        @Size(max = 60, message = "账本名称不能超过 60 个字")
        private String name;

        @Size(max = 16, message = "图标过长")
        private String icon;

        @Size(max = 500, message = "头像地址过长")
        private String avatar;

        private Long defaultCalculatorId;

        @Size(max = 500, message = "封面图地址过长")
        private String background;

        private Boolean enableBackground;
    }

    @Data
    public static class UpdateBookRequest {
        @Size(max = 60, message = "账本名称不能超过 60 个字")
        private String name;

        @Size(max = 16, message = "图标过长")
        private String icon;

        @Size(max = 500, message = "头像地址过长")
        private String avatar;

        private Boolean clearAvatar;

        private Long defaultCalculatorId;

        private Boolean clearDefaultCalculator;

        @Size(max = 500, message = "封面图地址过长")
        private String background;

        private Boolean clearBackground;

        private Boolean enableBackground;
    }

    public record BookMemberView(
            Long accountId,
            String displayName,
            String role,
            Instant joinedAt,
            String avatar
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
            String defaultCalculatorName,
            String background,
            boolean enableBackground,
            String avatar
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
            boolean alreadyJoined,
            String bookAvatar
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
            double expensePercentage,
            BigDecimal paidExpense,
            int paidCount,
            double paidPercentage,
            BigDecimal netSettlement,
            boolean hasSplitShares,
            String avatar
    ) {
        public MemberStat(
                Long accountId,
                String displayName,
                String role,
                BigDecimal expense,
                BigDecimal income,
                int count,
                double expensePercentage) {
            this(accountId, displayName, role, expense, income, count, expensePercentage,
                    expense, count, expensePercentage, BigDecimal.ZERO.setScale(2), false, null);
        }
    }

    public record DailySummary(
            String date,
            int day,
            BigDecimal expense,
            BigDecimal income,
            int count
    ) {}

    @Data
    public static class CreateCustomCategoryRequest {
        private Long bookId;

        private String type = LedgerCategoryCatalog.TYPE_EXPENSE;

        /**
         * GROUP = 自定义一级大类；CATEGORY(默认/为空) = 自定义二级细分类目
         */
        @Size(max = 16, message = "分类层级参数过长")
        private String level;

        @NotBlank(message = "请填写分类名称")
        @Size(max = 12, message = "分类名称不能超过 12 个字")
        private String name;

        @Size(max = 48, message = "所属大类标识过长")
        private String parentKey;

        @Size(max = 32, message = "图标名称过长")
        private String iconName;

        @Size(max = 16, message = "颜色格式过长")
        private String color;

        @Size(max = 16, message = "背景色格式过长")
        private String bgColor;

        @Size(max = 500, message = "自定义图标地址过长")
        private String iconUrl;

        private Integer sortOrder;
    }

    @Data
    public static class UpdateCategoryRequest {
        private Long bookId;

        private String type;

        @Size(max = 16, message = "分类层级参数过长")
        private String level;

        @Size(max = 12, message = "分类名称不能超过 12 个字")
        private String name;

        @Size(max = 48, message = "所属大类标识过长")
        private String parentKey;

        @Size(max = 32, message = "图标名称过长")
        private String iconName;

        @Size(max = 16, message = "颜色格式过长")
        private String color;

        @Size(max = 16, message = "背景色格式过长")
        private String bgColor;

        @Size(max = 500, message = "自定义图标地址过长")
        private String iconUrl;

        private Boolean clearIconUrl;

        private Integer sortOrder;
    }

    @Data
    public static class ReorderCategoriesRequest {
        private Long bookId;

        private String type = LedgerCategoryCatalog.TYPE_EXPENSE;

        /**
         * GROUP = 排序一级大类；CATEGORY = 排序指定大类下的二级子类
         */
        @Size(max = 16, message = "分类层级参数过长")
        private String level = "GROUP";

        @Size(max = 48, message = "所属大类标识过长")
        private String parentKey;

        private List<String> keys;
    }

    public record CategoryItem(
            Long id,
            String key,
            String name,
            String emoji,
            String type,
            String iconName,
            String color,
            String bgColor,
            boolean custom,
            String parentKey,
            String parentName,
            String level,
            boolean hidden,
            boolean overridden,
            int sortOrder,
            String iconUrl
    ) {
        public CategoryItem(
                Long id, String key, String name, String emoji, String type,
                String iconName, String color, String bgColor, boolean custom,
                String parentKey, String parentName) {
            this(id, key, name, emoji, type, iconName, color, bgColor, custom, parentKey, parentName, "CATEGORY", false, false, 0, null);
        }

        public CategoryItem(
                Long id, String key, String name, String emoji, String type,
                String iconName, String color, String bgColor, boolean custom,
                String parentKey, String parentName, String level) {
            this(id, key, name, emoji, type, iconName, color, bgColor, custom, parentKey, parentName, level, false, false, 0, null);
        }
    }

    @Data
    public static class CategoryBudgetInput {
        @NotBlank(message = "缺少分类标识")
        private String categoryKey;

        @DecimalMin(value = "0", message = "分类预算不能为负数")
        private BigDecimal amount;
    }

    @Data
    public static class SaveBudgetRequest {
        private Long bookId;

        @DecimalMin(value = "0", message = "月总预算不能为负数")
        private BigDecimal monthlyBudget;

        @DecimalMin(value = "0", message = "个人月预算不能为负数")
        private BigDecimal personalMonthlyBudget;

        /**
         * 保存范围：BOOK（默认，仅保存账本总预算与分类预算）/ PERSONAL（仅保存本人预算）/ BOTH（同时保存）
         */
        private String scope;

        @Valid
        private List<CategoryBudgetInput> categoryBudgets;
    }

    public record CategoryBudgetProgress(
            String categoryKey,
            String categoryName,
            BigDecimal budget,
            BigDecimal used,
            BigDecimal remaining,
            double usedPercent,
            String status
    ) {}

    public record PersonalBudgetProgress(
            BigDecimal monthlyBudget,
            BigDecimal used,
            BigDecimal remaining,
            double usedPercent,
            BigDecimal dailyAvailable,
            BigDecimal avgDailyUsed,
            String status
    ) {}

    public record BudgetSummary(
            BigDecimal monthlyBudget,
            BigDecimal used,
            BigDecimal remaining,
            double usedPercent,
            BigDecimal dailyAvailable,
            String status,
            List<CategoryBudgetProgress> categoryProgress,
            BigDecimal walletExcludedExpense,
            BigDecimal avgDailyUsed,
            PersonalBudgetProgress personalBudget
    ) {
        public BudgetSummary(
                BigDecimal monthlyBudget,
                BigDecimal used,
                BigDecimal remaining,
                double usedPercent,
                BigDecimal dailyAvailable,
                String status,
                List<CategoryBudgetProgress> categoryProgress) {
            this(monthlyBudget, used, remaining, usedPercent, dailyAvailable, status, categoryProgress,
                    BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(2), null);
        }

        public BudgetSummary(
                BigDecimal monthlyBudget,
                BigDecimal used,
                BigDecimal remaining,
                double usedPercent,
                BigDecimal dailyAvailable,
                String status,
                List<CategoryBudgetProgress> categoryProgress,
                BigDecimal walletExcludedExpense) {
            this(monthlyBudget, used, remaining, usedPercent, dailyAvailable, status, categoryProgress,
                    walletExcludedExpense, BigDecimal.ZERO.setScale(2), null);
        }
    }

    @Data
    public static class TemplateRequest {
        private Long bookId;

        @NotBlank(message = "请填写模板名称")
        @Size(max = 60, message = "模板名称不能超过 60 个字")
        private String name;

        private String type = LedgerCategoryCatalog.TYPE_EXPENSE;

        @NotNull(message = "金额不能为空")
        @DecimalMin(value = "0.01", message = "金额必须大于 0")
        private BigDecimal amount;

        private String categoryKey;
        private String categoryName;
        private String title;
        private String note;
        private String paymentMethod;
        private boolean recurring;
        private Integer dayOfMonth;
    }

    @Data
    public static class ApplyTemplatesRequest {
        private Long bookId;

        @NotEmpty(message = "请至少选择一个模板")
        private List<Long> templateIds;

        private LocalDate entryDate;
    }

    public record TemplateView(
            Long id,
            Long bookId,
            String name,
            String type,
            BigDecimal amount,
            String categoryKey,
            String categoryName,
            String title,
            String note,
            String paymentMethod,
            boolean recurring,
            Integer dayOfMonth,
            String lastAppliedMonth,
            boolean appliedThisMonth
    ) {}

    public record TemplatesResponse(
            Long bookId,
            String yearMonth,
            int pendingRecurringCount,
            List<TemplateView> templates
    ) {}

    public record SettlementMemberBalance(
            Long accountId,
            String displayName,
            String role,
            BigDecimal paid,
            BigDecimal shouldPay,
            BigDecimal netBalance
    ) {}

    public record SettlementTransfer(
            Long fromAccountId,
            String fromName,
            Long toAccountId,
            String toName,
            BigDecimal amount
    ) {}

    public record SettlementSummary(
            Long bookId,
            String bookName,
            int year,
            int month,
            BigDecimal totalExpense,
            int participantCount,
            BigDecimal perPersonAmount,
            boolean hasSplitShares,
            List<SettlementMemberBalance> memberBalances,
            List<SettlementTransfer> transfers,
            boolean settled,
            String settledByName,
            String settledAt
    ) {}

    @Data
    public static class MarkSettlementRequest {
        private Long bookId;
        @NotNull(message = "年份不能为空")
        private Integer year;
        @NotNull(message = "月份不能为空")
        private Integer month;
        private boolean settled;
    }

    public record ExportCsvResponse(
            String filename,
            int count,
            String csvContent
    ) {}

    public record ExportExcelResponse(
            String filename,
            int count,
            String base64Content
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
            List<LedgerEntry> entries,
            BudgetSummary budget,
            int pendingRecurringCount,
            int totalEntries,
            int page,
            int pageSize,
            boolean hasMore,
            List<NoSpendCheckinItem> noSpendCheckins,
            int streakDays,
            long ledgerDaysCount,
            boolean todayNoSpendCheckedIn
    ) {
        public MonthLedgerResponse(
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
                List<LedgerEntry> entries,
                BudgetSummary budget,
                int pendingRecurringCount,
                int totalEntries,
                int page,
                int pageSize,
                boolean hasMore) {
            this(bookId, bookName, personal, currentRole, defaultCalculatorId, defaultCalculatorName,
                    year, month, totalExpense, totalIncome, balance, entryCount,
                    dailySummaries, memberStats, entries, budget, pendingRecurringCount,
                    totalEntries, page, pageSize, hasMore, List.of(), 0, 0L, false);
        }

        public MonthLedgerResponse(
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
                List<LedgerEntry> entries,
                BudgetSummary budget,
                int pendingRecurringCount) {
            this(bookId, bookName, personal, currentRole, defaultCalculatorId, defaultCalculatorName,
                    year, month, totalExpense, totalIncome, balance, entryCount,
                    dailySummaries, memberStats, entries, budget, pendingRecurringCount,
                    entries == null ? 0 : entries.size(), 1, entries == null ? 0 : entries.size(), false,
                    List.of(), 0, 0L, false);
        }
    }

    public record DrilldownResponse(
            Long bookId,
            int year,
            Integer month,
            int totalCount,
            BigDecimal totalExpense,
            BigDecimal totalIncome,
            int page,
            int pageSize,
            boolean hasMore,
            List<LedgerEntry> entries
    ) {}

    @Data
    public static class TransferEntriesRequest {
        @NotNull(message = "缺少源账本 ID")
        private Long sourceBookId;

        @NotNull(message = "请选择目标账本")
        private Long targetBookId;

        /**
         * COPY（默认）：复制到目标账本，源账本保留；MOVE：移动到目标账本，源账本移出。
         */
        private String mode = "COPY";

        @NotEmpty(message = "请至少选择一条记账记录")
        private List<Long> entryIds;

        /**
         * 流向共享账本时是否同时带入备注（默认 true）。
         */
        private Boolean includeNote = Boolean.TRUE;

        /**
         * execute 时用户明确勾选「仍然转入」的疑似重复条目 ID 列表。
         */
        private List<Long> forceEntryIds;
    }

    public record TransferMatchedEntry(
            Long id,
            String title,
            String categoryName,
            BigDecimal amount,
            LocalDate entryDate,
            String type,
            String paymentMethod
    ) {}

    public record TransferPreviewItem(
            Long entryId,
            String title,
            String categoryKey,
            String categoryName,
            String type,
            BigDecimal amount,
            LocalDate entryDate,
            String status,
            String reason,
            TransferMatchedEntry matchedEntry
    ) {}

    public record TransferPreviewResponse(
            Long sourceBookId,
            String sourceBookName,
            Long targetBookId,
            String targetBookName,
            boolean targetPersonal,
            String mode,
            int totalSelected,
            int readyCount,
            int exactDuplicateCount,
            int suspectedDuplicateCount,
            int blockedCount,
            BigDecimal readyExpense,
            BigDecimal readyIncome,
            List<String> syncCategoryNames,
            List<String> settledMonthWarnings,
            List<TransferPreviewItem> items
    ) {}

    public record TransferExecuteResponse(
            Long sourceBookId,
            Long targetBookId,
            String targetBookName,
            String mode,
            int transferredCount,
            int movedCount,
            int copiedCount,
            int skippedExactCount,
            int skippedSuspectedCount,
            int blockedCount,
            int syncedCategoryCount
    ) {}

    public record CategoryStat(
            String categoryKey,
            String categoryName,
            String categoryEmoji,
            BigDecimal amount,
            int count,
            double percentage,
            String parentKey,
            String parentName,
            double groupPercentage
    ) {
        public CategoryStat(String categoryKey, String categoryName, String categoryEmoji, BigDecimal amount, int count, double percentage) {
            this(categoryKey, categoryName, categoryEmoji, amount, count, percentage, null, null, 0.0);
        }
    }

    public record CategoryGroupStat(
            String groupKey,
            String groupName,
            String groupEmoji,
            String iconName,
            String color,
            String bgColor,
            BigDecimal amount,
            int count,
            double percentage,
            List<CategoryStat> children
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
            List<CategoryGroupStat> expenseCategoryGroups,
            List<CategoryGroupStat> incomeCategoryGroups,
            List<MemberStat> memberStats,
            List<TrendPoint> trend,
            List<LedgerEntry> topExpenses,
            BudgetSummary budget,
            Long selectedMemberId,
            String selectedMemberName,
            BigDecimal previousSamePeriodExpense,
            double samePeriodChangePercent,
            boolean samePeriodCompared,
            int noSpendDays
    ) {
        public StatisticsResponse(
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
                List<CategoryGroupStat> expenseCategoryGroups,
                List<CategoryGroupStat> incomeCategoryGroups,
                List<MemberStat> memberStats,
                List<TrendPoint> trend,
                List<LedgerEntry> topExpenses,
                BudgetSummary budget,
                Long selectedMemberId,
                String selectedMemberName,
                BigDecimal previousSamePeriodExpense,
                double samePeriodChangePercent,
                boolean samePeriodCompared) {
            this(bookId, bookName, personal, defaultCalculatorId, defaultCalculatorName,
                    periodType, year, month, totalExpense, totalIncome, balance, avgExpense,
                    entryCount, previousExpense, expenseChangePercent,
                    expenseCategories, incomeCategories, expenseCategoryGroups, incomeCategoryGroups,
                    memberStats, trend, topExpenses, budget, selectedMemberId, selectedMemberName,
                    previousSamePeriodExpense, samePeriodChangePercent, samePeriodCompared, 0);
        }
    }

    // ======================== 攒钱荷包（按记账本隔离） ========================

    @Data
    public static class CreateWalletRequest {
        private Long bookId;

        @NotBlank(message = "请填写荷包名称")
        @Size(max = 60, message = "荷包名称不能超过 60 个字")
        private String name;

        @Size(max = 32, message = "图标标识过长")
        private String icon;

        @Size(max = 24, message = "主题色过长")
        private String color;

        @Size(max = 500, message = "封面图地址过长")
        private String background;

        private Boolean enableBackground;

        @DecimalMin(value = "0.01", message = "目标金额必须大于 0")
        private BigDecimal targetAmount;

        @DecimalMin(value = "0.01", message = "每月定存计划金额必须大于 0")
        private BigDecimal monthlyPlanAmount;

        private Boolean excludeFromBudget;
    }

    @Data
    public static class UpdateWalletRequest {
        @Size(max = 60, message = "荷包名称不能超过 60 个字")
        private String name;

        @Size(max = 32, message = "图标标识过长")
        private String icon;

        @Size(max = 24, message = "主题色过长")
        private String color;

        @Size(max = 500, message = "封面图地址过长")
        private String background;

        private Boolean clearBackground;

        private Boolean enableBackground;

        private BigDecimal targetAmount;
        private Boolean clearTargetAmount;

        private BigDecimal monthlyPlanAmount;
        private Boolean clearMonthlyPlanAmount;

        private Boolean excludeFromBudget;
        private Boolean archived;
    }

    @Data
    public static class WalletDepositRequest {
        @NotNull(message = "存入金额不能为空")
        @DecimalMin(value = "0.01", message = "存入金额必须大于 0")
        private BigDecimal amount;

        /** MONTHLY_SURPLUS（从某月个人结余转入）或 DIRECT（直接存入）。 */
        private String sourceType;

        private Integer sourceYear;
        private Integer sourceMonth;
        private LocalDate txDate;

        /** 可选：归属荷包内子分类 ID。 */
        private Long walletCategoryId;

        /** 可选：关联心愿单 ID（SPEND 表示从该心愿专款转出；BORROW 表示 A1 应急挪用优先扣该心愿）。 */
        private Long wishId;

        /** 可选：SPEND（心愿买单，不退进度）或 BORROW（A1 应急挪用，进度回退）。 */
        private String wishEffect;

        /** 可选：自由余额不足时经 A1 二次确认允许从心愿专款应急挪用。 */
        private Boolean allowBorrowFromWishes;

        @Size(max = 100, message = "标题不能超过 100 个字")
        private String title;

        @Size(max = 300, message = "备注不能超过 300 个字")
        private String note;
    }

    @Data
    public static class WalletWithdrawRequest {
        @NotNull(message = "转出金额不能为空")
        @DecimalMin(value = "0.01", message = "转出金额必须大于 0")
        private BigDecimal amount;

        private LocalDate txDate;

        /** 可选：归属荷包内子分类 ID。 */
        private Long walletCategoryId;

        /** 可选：关联心愿单 ID（SPEND 表示从该心愿专款转出；BORROW 表示 A1 应急挪用优先扣该心愿）。 */
        private Long wishId;

        /** 可选：SPEND（心愿买单，不退进度）或 BORROW（A1 应急挪用，进度回退）。 */
        private String wishEffect;

        /** 可选：自由余额不足时经 A1 二次确认允许从心愿专款应急挪用。 */
        private Boolean allowBorrowFromWishes;

        @Size(max = 100, message = "标题不能超过 100 个字")
        private String title;

        @Size(max = 300, message = "备注不能超过 300 个字")
        private String note;
    }

    @Data
    public static class WalletCategoryRequest {
        @NotBlank(message = "请填写分类名称")
        @Size(max = 40, message = "分类名称不能超过 40 个字")
        private String name;

        @Size(max = 32, message = "图标标识过长")
        private String icon;

        @Size(max = 24, message = "主题色过长")
        private String color;
    }

    @Data
    public static class UpdateWalletTxCategoryRequest {
        /** 传 null 表示清除分类归属（变为未分类）。 */
        private Long walletCategoryId;
    }

    @Data
    public static class CreateWalletWishRequest {
        @NotBlank(message = "请填写心愿名称")
        @Size(max = 60, message = "心愿名称不能超过 60 个字")
        private String title;

        @Size(max = 32, message = "图标标识过长")
        private String icon;

        @Size(max = 500, message = "背景图地址过长")
        private String background;

        @NotNull(message = "心愿目标金额不能为空")
        @DecimalMin(value = "0.01", message = "目标金额必须大于 0")
        private BigDecimal targetAmount;

        @Size(max = 200, message = "心愿备注不能超过 200 个字")
        private String note;

        /** 可选：关联该荷包下的一个分类（圆梦后可查看实际花费）。 */
        private Long categoryId;
    }

    @Data
    public static class UpdateWalletWishRequest {
        @Size(max = 60, message = "心愿名称不能超过 60 个字")
        private String title;

        @Size(max = 32, message = "图标标识过长")
        private String icon;

        @Size(max = 500, message = "背景图地址过长")
        private String background;

        private Boolean clearBackground;

        @DecimalMin(value = "0.01", message = "目标金额必须大于 0")
        private BigDecimal targetAmount;

        @Size(max = 200, message = "心愿备注不能超过 200 个字")
        private String note;

        private Long categoryId;
        private Boolean clearCategory;
        private Boolean achieved;
        private Boolean pinTop;
    }

    @Data
    public static class AllocateWalletWishRequest {
        @NotNull(message = "划拨金额不能为空")
        @DecimalMin(value = "0.01", message = "划拨金额必须大于 0")
        private BigDecimal amount;
    }

    @Data
    public static class DeallocateWalletWishRequest {
        @NotNull(message = "退回金额不能为空")
        @DecimalMin(value = "0.01", message = "退回金额必须大于 0")
        private BigDecimal amount;
    }

    @Data
    public static class FulfillWalletWishRequest {
        /** EXPENSE（消费圆梦，按实际花费扣减荷包并可选同步记账）/ RELEASE_ONLY（仅标记已圆梦，余款全部退回自由余额）。 */
        private String mode;

        /** 实际花费金额（mode=EXPENSE 且 >0 时扣减荷包余额；可为 0 表示此前已通过记账分笔花完，仅收尾圆梦并释放尾款）。 */
        @DecimalMin(value = "0.00", message = "花费金额不能为负数")
        private BigDecimal actualAmount;

        /** mode=EXPENSE 且 actualAmount>0 时，是否同步生成一条记账本支出流水（默认 true）。 */
        private Boolean recordLedgerEntry;

        /** 同步记账时的记账分类 key（如 travel / shopping / other）。 */
        private String categoryKey;

        /** 可选：归属荷包支出分类 ID（不传时若 clearWalletCategory!=true 且心愿已关联分类则自动带入）。 */
        private Long walletCategoryId;

        /** 明确传 true 表示本次圆梦消费不归类任何荷包分类。 */
        private Boolean clearWalletCategory;

        /** 当实际花费大于「心愿剩余专款 + 自由余额」时，允许从其他心愿应急补扣。 */
        private Boolean allowBorrowFromWishes;

        private LocalDate txDate;

        @Size(max = 100, message = "标题不能超过 100 个字")
        private String title;

        @Size(max = 300, message = "备注不能超过 300 个字")
        private String note;
    }

    public record WalletCategoryBrief(
            Long id,
            String name,
            String icon,
            String color
    ) {}

    public record WalletCategoryStat(
            Long id,
            String name,
            String icon,
            String color,
            BigDecimal spentAmount,
            BigDecimal periodSpentAmount,
            BigDecimal depositedAmount,
            int txCount,
            double spentPercent
    ) {}

    public record WalletWishBrief(
            Long id,
            String title,
            String icon,
            BigDecimal targetAmount,
            BigDecimal savedAmount,
            BigDecimal wishBalance,
            BigDecimal wishSpentAmount,
            String status,
            Long categoryId
    ) {}

    public record WalletWishView(
            Long id,
            Long walletId,
            String walletName,
            String title,
            String icon,
            String background,
            BigDecimal targetAmount,
            BigDecimal savedAmount,
            BigDecimal remainingAmount,
            BigDecimal allocatedAmount,
            int depositCount,
            double progressPercent,
            String status,
            boolean lit,
            boolean achieved,
            String achievedDate,
            String note,
            Long categoryId,
            String categoryName,
            BigDecimal categorySpent,
            int sortOrder,
            BigDecimal wishSpentAmount,
            BigDecimal wishBalance,
            int spendCount
    ) {
        public WalletWishView(
                Long id, Long walletId, String walletName, String title, String icon, String background,
                BigDecimal targetAmount, BigDecimal savedAmount, BigDecimal remainingAmount,
                BigDecimal allocatedAmount, int depositCount, double progressPercent,
                String status, boolean lit, boolean achieved, String achievedDate,
                String note, Long categoryId, String categoryName, BigDecimal categorySpent, int sortOrder) {
            this(id, walletId, walletName, title, icon, background,
                    targetAmount, savedAmount, remainingAmount, allocatedAmount, depositCount, progressPercent,
                    status, lit, achieved, achievedDate, note, categoryId, categoryName, categorySpent, sortOrder,
                    BigDecimal.ZERO.setScale(2), achieved ? BigDecimal.ZERO.setScale(2) : savedAmount, 0);
        }
    }

    public record BookWishesResponse(
            Long bookId,
            String bookName,
            List<WalletSummary> wallets,
            List<WalletWishView> inProgressWishes,
            List<WalletWishView> collectedWishes,
            int totalCount,
            int inProgressCount,
            int collectedCount
    ) {}

    public record WalletSummary(
            Long id,
            Long bookId,
            String name,
            String icon,
            String color,
            String background,
            boolean enableBackground,
            BigDecimal balance,
            BigDecimal targetAmount,
            BigDecimal monthlyPlanAmount,
            boolean excludeFromBudget,
            boolean archived,
            BigDecimal totalDeposited,
            BigDecimal totalWithdrawn,
            double progressPercent,
            List<WalletCategoryBrief> categories,
            int litWishCount,
            int totalWishCount,
            BigDecimal freeBalance,
            BigDecimal wishLockedBalance,
            List<WalletWishBrief> activeWishes
    ) {
        public WalletSummary(
                Long id, Long bookId, String name, String icon, String color,
                String background, boolean enableBackground, BigDecimal balance,
                BigDecimal targetAmount, BigDecimal monthlyPlanAmount,
                boolean excludeFromBudget, boolean archived,
                BigDecimal totalDeposited, BigDecimal totalWithdrawn, double progressPercent) {
            this(id, bookId, name, icon, color, background, enableBackground, balance,
                    targetAmount, monthlyPlanAmount, excludeFromBudget, archived,
                    totalDeposited, totalWithdrawn, progressPercent, List.of(), 0, 0,
                    balance, BigDecimal.ZERO.setScale(2), List.of());
        }

        public WalletSummary(
                Long id, Long bookId, String name, String icon, String color,
                String background, boolean enableBackground, BigDecimal balance,
                BigDecimal targetAmount, BigDecimal monthlyPlanAmount,
                boolean excludeFromBudget, boolean archived,
                BigDecimal totalDeposited, BigDecimal totalWithdrawn, double progressPercent,
                List<WalletCategoryBrief> categories, int litWishCount, int totalWishCount) {
            this(id, bookId, name, icon, color, background, enableBackground, balance,
                    targetAmount, monthlyPlanAmount, excludeFromBudget, archived,
                    totalDeposited, totalWithdrawn, progressPercent, categories, litWishCount, totalWishCount,
                    balance, BigDecimal.ZERO.setScale(2), List.of());
        }
    }

    public record WalletListResponse(
            Long bookId,
            String bookName,
            boolean personal,
            BigDecimal totalBalance,
            int activeCount,
            List<WalletSummary> wallets
    ) {}

    public record WalletSurplusResponse(
            Long bookId,
            int year,
            int month,
            BigDecimal myIncome,
            BigDecimal myNonWalletExpense,
            BigDecimal rawBalance,
            BigDecimal alreadyTransferred,
            BigDecimal availableSurplus
    ) {}

    public record WalletMemberDepositStat(
            Long accountId,
            String displayName,
            BigDecimal depositedAmount,
            int depositCount,
            BigDecimal withdrawnAmount
    ) {}

    public record WalletTransactionView(
            Long id,
            Long walletId,
            Long accountId,
            String operatorName,
            String txType,
            String sourceType,
            BigDecimal amount,
            BigDecimal balanceAfter,
            LocalDate txDate,
            Integer sourceYear,
            Integer sourceMonth,
            Long linkedEntryId,
            String title,
            String note,
            boolean canDelete,
            Long walletCategoryId,
            String walletCategoryName,
            Long wishId,
            String wishTitle,
            BigDecimal wishAmount,
            String wishEffect
    ) {}

    public record WalletDetailResponse(
            WalletSummary wallet,
            String bookName,
            boolean personal,
            boolean canManage,
            String scope,
            int year,
            int month,
            BigDecimal periodDeposited,
            BigDecimal periodWithdrawn,
            BigDecimal periodNetChange,
            List<WalletMemberDepositStat> memberDeposits,
            List<WalletTransactionView> transactions,
            List<WalletCategoryStat> categories,
            BigDecimal uncategorizedSpent,
            List<WalletWishView> wishes,
            int litWishCount,
            int achievedWishCount,
            BigDecimal unallocatedBalance
    ) {}

    public record PeriodTotals(
            BigDecimal expense,
            BigDecimal income,
            BigDecimal balance,
            int entryCount,
            BigDecimal avgDailyExpense
    ) {}

    public record OverviewCategoryAmount(
            String categoryKey,
            String categoryName,
            String parentKey,
            String type,
            BigDecimal dayAmount,
            BigDecimal weekAmount,
            BigDecimal monthAmount,
            BigDecimal yearAmount,
            BigDecimal totalAmount
    ) {
        public OverviewCategoryAmount(
                String categoryKey,
                String categoryName,
                String parentKey,
                String type,
                BigDecimal monthAmount,
                BigDecimal yearAmount,
                BigDecimal totalAmount) {
            this(categoryKey, categoryName, parentKey, type,
                    BigDecimal.ZERO, BigDecimal.ZERO, monthAmount, yearAmount, totalAmount);
        }
    }

    public record OverviewMemberBreakdown(
            Long accountId,
            String displayName,
            boolean currentUser,
            PeriodTotals monthSummary,
            PeriodTotals yearSummary,
            PeriodTotals weekSummary,
            PeriodTotals daySummary,
            List<OverviewCategoryAmount> categoryAmounts
    ) {}

    public record OverviewRecentEntry(
            Long id,
            String type,
            BigDecimal amount,
            String title,
            String categoryKey,
            String categoryName,
            LocalDate entryDate,
            String paymentMethod,
            Long accountId,
            String recorderName,
            boolean excludeFromBudget,
            boolean excludeFromSummary
    ) {
        public OverviewRecentEntry(
                Long id,
                String type,
                BigDecimal amount,
                String title,
                String categoryKey,
                String categoryName,
                LocalDate entryDate,
                String paymentMethod,
                Long accountId,
                String recorderName) {
            this(id, type, amount, title, categoryKey, categoryName, entryDate, paymentMethod, accountId, recorderName, false, false);
        }
    }

    public record OverviewBookBudget(
            Long bookId,
            String bookName,
            boolean personal,
            int memberCount,
            BudgetSummary budget,
            PeriodTotals monthSummary
    ) {
        public OverviewBookBudget(
                Long bookId,
                String bookName,
                boolean personal,
                int memberCount,
                BudgetSummary budget) {
            this(bookId, bookName, personal, memberCount, budget, null);
        }
    }

    public record OverviewCalculatorItem(
            Long id,
            String name,
            String avatar,
            int memberCount,
            int feeCount,
            long billCount,
            long unsettledCount,
            String latestBillPeriod,
            BigDecimal latestBillTotal,
            boolean latestBillUnsettled,
            boolean pinned
    ) {}

    // ======================== 每日无消费打卡 ========================

    @Data
    public static class NoSpendCheckinRequest {
        private Long bookId;

        private LocalDate date;

        @Size(max = 32, message = "原因标签长度不能超过 32 字")
        private String reasonTag;

        @Size(max = 100, message = "备注长度不能超过 100 字")
        private String note;
    }

    public record NoSpendCheckinItem(
            String date,
            int day,
            String reasonTag,
            String note
    ) {}

    public record NoSpendCheckinResponse(
            String date,
            String reasonTag,
            String note,
            boolean newlyCreated,
            boolean canceled,
            long ledgerDaysCount,
            int streakDays,
            int monthNoSpendDays,
            boolean todayNoSpendCheckedIn
    ) {}

    public record OverviewResponse(
            Long bookId,
            String bookName,
            boolean personal,
            int memberCount,
            String currentRole,
            int year,
            int month,
            PeriodTotals monthSummary,
            PeriodTotals yearSummary,
            PeriodTotals weekSummary,
            PeriodTotals daySummary,
            BudgetSummary budget,
            List<OverviewCategoryAmount> categoryAmounts,
            List<WalletSummary> wallets,
            BigDecimal walletTotalBalance,
            List<OverviewRecentEntry> recentEntries,
            List<TemplateView> quickTemplates,
            long ledgerEntryCount,
            long ledgerDaysCount,
            List<OverviewBookBudget> bookBudgets,
            List<OverviewCalculatorItem> calculators,
            List<OverviewMemberBreakdown> memberBreakdowns,
            int streakDays,
            boolean todayNoSpendCheckedIn,
            String todayNoSpendReasonTag,
            int monthNoSpendDays
    ) {
        public OverviewResponse(
                Long bookId,
                String bookName,
                boolean personal,
                int memberCount,
                String currentRole,
                int year,
                int month,
                PeriodTotals monthSummary,
                PeriodTotals yearSummary,
                PeriodTotals weekSummary,
                PeriodTotals daySummary,
                BudgetSummary budget,
                List<OverviewCategoryAmount> categoryAmounts,
                List<WalletSummary> wallets,
                BigDecimal walletTotalBalance,
                List<OverviewRecentEntry> recentEntries,
                List<TemplateView> quickTemplates,
                long ledgerEntryCount,
                long ledgerDaysCount,
                List<OverviewBookBudget> bookBudgets,
                List<OverviewCalculatorItem> calculators,
                List<OverviewMemberBreakdown> memberBreakdowns) {
            this(bookId, bookName, personal, memberCount, currentRole, year, month,
                    monthSummary, yearSummary, weekSummary, daySummary, budget, categoryAmounts,
                    wallets, walletTotalBalance, recentEntries, quickTemplates,
                    ledgerEntryCount, ledgerDaysCount, bookBudgets, calculators, memberBreakdowns,
                    0, false, null, 0);
        }

        public OverviewResponse(
                Long bookId,
                String bookName,
                boolean personal,
                int memberCount,
                String currentRole,
                int year,
                int month,
                PeriodTotals monthSummary,
                PeriodTotals yearSummary,
                PeriodTotals weekSummary,
                PeriodTotals daySummary,
                BudgetSummary budget,
                List<OverviewCategoryAmount> categoryAmounts,
                List<WalletSummary> wallets,
                BigDecimal walletTotalBalance,
                List<OverviewRecentEntry> recentEntries,
                List<TemplateView> quickTemplates,
                long ledgerEntryCount,
                long ledgerDaysCount,
                List<OverviewBookBudget> bookBudgets,
                List<OverviewCalculatorItem> calculators) {
            this(bookId, bookName, personal, memberCount, currentRole, year, month,
                    monthSummary, yearSummary, weekSummary, daySummary, budget, categoryAmounts,
                    wallets, walletTotalBalance, recentEntries, quickTemplates,
                    ledgerEntryCount, ledgerDaysCount, bookBudgets, calculators, List.of(),
                    0, false, null, 0);
        }

        public OverviewResponse(
                Long bookId,
                String bookName,
                boolean personal,
                int memberCount,
                String currentRole,
                int year,
                int month,
                PeriodTotals monthSummary,
                PeriodTotals yearSummary,
                PeriodTotals weekSummary,
                BudgetSummary budget,
                List<OverviewCategoryAmount> categoryAmounts,
                List<WalletSummary> wallets,
                BigDecimal walletTotalBalance,
                List<OverviewRecentEntry> recentEntries,
                List<TemplateView> quickTemplates,
                long ledgerEntryCount,
                long ledgerDaysCount) {
            this(bookId, bookName, personal, memberCount, currentRole, year, month,
                    monthSummary, yearSummary, weekSummary, null, budget, categoryAmounts,
                    wallets, walletTotalBalance, recentEntries, quickTemplates,
                    ledgerEntryCount, ledgerDaysCount, List.of(), List.of(), List.of(),
                    0, false, null, 0);
        }
    }
}
