package com.costsharing.calculator.analytics;

import java.util.List;
import java.util.Map;

public final class AnalyticsDtos {

    private AnalyticsDtos() {}

    public record IngestRequest(List<EventItem> events) {}

    public record EventItem(
            String eventName,
            String sessionId,
            String page,
            Long bookId,
            Map<String, Object> props,
            String clientVersion
    ) {}

    public record KpiSummary(
            int totalUsers,
            int todayNewUsers,
            int todayActiveUsers,
            int wau7d,
            int todayEntries,
            long totalEntries,
            int activatedUsers,
            double firstEntryActivationRate,
            double day1RetentionRate,
            double day7RetentionRate,
            int sharedBookUsers,
            int rangeActiveUsers,
            int rangeNewUsers,
            long rangeEntries,
            int rangeActivatedUsers,
            double rangeActivationRate,
            int rangeSharedBookUsers
    ) {}

    public record DailyTrendPoint(
            String date,
            int dau,
            int opens,
            double avgOpensPerUser,
            int entries,
            int newUsers
    ) {}

    public record FunnelStep(
            String key,
            String label,
            int users,
            double rateFromTop,
            double rateFromPrev
    ) {}

    public record FunnelSummary(
            List<FunnelStep> steps,
            int voiceStartCount,
            int voiceMicDeniedCount,
            int parseSuccessCount,
            int parseFailCount,
            int avgParseDurationMs
    ) {}

    public record FeatureUsageItem(
            String key,
            String label,
            int users,
            long count
    ) {}

    public record SourceBreakdownItem(
            String source,
            String label,
            long count,
            double percentage
    ) {}

    public record ActiveUserRow(
            Long accountId,
            String displayName,
            String firstSeenAt,
            String lastActiveAt,
            int activeDays7d,
            int totalOpensRange,
            double avgDailyOpens,
            int entryCount,
            int voiceCount,
            int textCount,
            int manualCount,
            int calculatorCount,
            int billCount,
            int sharedBookCount,
            String topFeature,
            boolean testAccount,
            boolean botAccount,
            boolean manuallyExcluded,
            String excludeReason
    ) {}

    public record DashboardResponse(
            int days,
            boolean excludeTestAccounts,
            List<Long> testAccountIds,
            int excludedBotCount,
            int excludedTotalCount,
            String generatedAt,
            KpiSummary kpi,
            List<DailyTrendPoint> dailyTrend,
            FunnelSummary funnel,
            List<FeatureUsageItem> featureUsage,
            List<SourceBreakdownItem> entrySourceBreakdown,
            List<ActiveUserRow> activeUsers
    ) {}

    public record TimelineEventItem(
            String time,
            String source,
            String eventName,
            String label,
            String detail,
            String page
    ) {}

    public record UserTimelineResponse(
            Long accountId,
            String displayName,
            int entryCount,
            int calculatorCount,
            int billCount,
            int sharedBookCount,
            List<TimelineEventItem> events
    ) {}
}
