package com.costsharing.calculator.analytics;

import com.costsharing.calculator.auth.AccessException;
import com.costsharing.calculator.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 仅供 high-eq-backend 内网管理员转发调用的统计看板接口（独立共享密钥校验，不向普通用户开放）。
 */
@RestController
@RequestMapping("/internal/admin/analytics")
@RequiredArgsConstructor
public class InternalAdminAnalyticsController {

    public static final String ADMIN_KEY_HEADER = "X-Internal-Admin-Key";

    private final AnalyticsService analyticsService;

    @Value("${analytics.internal-admin-key:}")
    private String internalAdminKey;

    @GetMapping("/dashboard")
    public ApiResponse<AnalyticsDtos.DashboardResponse> dashboard(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @RequestParam(defaultValue = "14") int days,
            @RequestParam(defaultValue = "true") boolean excludeTest) {
        requireInternalKey(providedKey);
        return ApiResponse.success(analyticsService.buildDashboard(days, excludeTest));
    }

    @GetMapping("/users/{accountId}/timeline")
    public ApiResponse<AnalyticsDtos.UserTimelineResponse> userTimeline(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @PathVariable Long accountId,
            @RequestParam(defaultValue = "80") int limit) {
        requireInternalKey(providedKey);
        return ApiResponse.success(analyticsService.buildUserTimeline(accountId, limit));
    }

    @PostMapping("/exclusions/{accountId}")
    public ApiResponse<Void> excludeAccount(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @PathVariable Long accountId,
            @RequestParam(defaultValue = "AUDIT_BOT") String reason) {
        requireInternalKey(providedKey);
        analyticsService.excludeAccount(accountId, reason);
        return ApiResponse.success();
    }

    @DeleteMapping("/exclusions/{accountId}")
    public ApiResponse<Void> unexcludeAccount(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @PathVariable Long accountId) {
        requireInternalKey(providedKey);
        analyticsService.unexcludeAccount(accountId);
        return ApiResponse.success();
    }

    private void requireInternalKey(String providedKey) {
        if (internalAdminKey == null || internalAdminKey.isBlank()) {
            throw new AccessException(403, "未配置内部管理密钥");
        }
        if (providedKey == null || providedKey.isBlank()) {
            throw new AccessException(403, "无权限访问管理统计接口");
        }
        boolean matched = MessageDigest.isEqual(
                internalAdminKey.trim().getBytes(StandardCharsets.UTF_8),
                providedKey.trim().getBytes(StandardCharsets.UTF_8)
        );
        if (!matched) {
            throw new AccessException(403, "内部管理密钥校验失败");
        }
    }
}
