package com.costsharing.calculator.theme;

import com.costsharing.calculator.auth.AccessException;
import com.costsharing.calculator.dto.ApiResponse;
import com.costsharing.calculator.oss.OssCleanupService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 内部管理端官方主题与类目维护接口（沿用 X-Internal-Admin-Key 鉴权，不向普通用户开放）。
 */
@RestController
@RequestMapping("/internal/admin/official-themes")
@RequiredArgsConstructor
public class InternalAdminOfficialThemeController {

    public static final String ADMIN_KEY_HEADER = "X-Internal-Admin-Key";

    private final OfficialThemeService officialThemeService;
    private final ThemeEntitlementService entitlementService;
    private final OssCleanupService ossCleanupService;

    @Value("${analytics.internal-admin-key:}")
    private String internalAdminKey;

    @GetMapping("/catalog")
    public ApiResponse<OfficialThemeDtos.CatalogResponse> catalog(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey) {
        requireInternalKey(providedKey);
        return ApiResponse.success(officialThemeService.getAdminCatalog());
    }

    @PutMapping("/maintenance")
    public ApiResponse<OfficialThemeDtos.CatalogResponse> updateMaintenance(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @RequestBody OfficialThemeDtos.MaintenanceRequest request) {
        requireInternalKey(providedKey);
        return ApiResponse.success(officialThemeService.updateMaintenance(request));
    }

    @PostMapping("/categories")
    public ApiResponse<OfficialThemeDtos.CategoryDto> upsertCategory(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @RequestBody OfficialThemeDtos.UpsertCategoryRequest request) {
        requireInternalKey(providedKey);
        return ApiResponse.success(officialThemeService.upsertCategory(request));
    }

    @DeleteMapping("/categories/{categoryKey}")
    public ApiResponse<Void> deleteCategory(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @PathVariable String categoryKey) {
        requireInternalKey(providedKey);
        officialThemeService.deleteCategory(categoryKey);
        return ApiResponse.success();
    }

    @PostMapping("/packs")
    public ApiResponse<OfficialThemeDtos.PackDto> upsertPack(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @RequestBody OfficialThemeDtos.UpsertPackRequest request) {
        requireInternalKey(providedKey);
        return ApiResponse.success(officialThemeService.upsertPack(request));
    }

    @DeleteMapping("/packs/{themeKey}")
    public ApiResponse<Void> deletePack(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @PathVariable String themeKey) {
        requireInternalKey(providedKey);
        officialThemeService.deletePack(themeKey);
        return ApiResponse.success();
    }

    @PostMapping("/cache/evict")
    public ApiResponse<Void> evictCache(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey) {
        requireInternalKey(providedKey);
        officialThemeService.evictCache();
        return ApiResponse.success();
    }

    @GetMapping("/gate")
    public ApiResponse<java.util.Map<String, Boolean>> getReferralGate(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey) {
        requireInternalKey(providedKey);
        return ApiResponse.success(java.util.Map.of("referralGateEnabled", entitlementService.isGateEnabled()));
    }

    @PutMapping("/gate")
    public ApiResponse<java.util.Map<String, Boolean>> updateReferralGate(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @RequestBody ThemeEntitlementService.AdminGateRequest request) {
        requireInternalKey(providedKey);
        boolean enabled = request == null || !Boolean.FALSE.equals(request.referralGateEnabled());
        entitlementService.setGateEnabled(enabled);
        return ApiResponse.success(java.util.Map.of("referralGateEnabled", enabled));
    }

    @GetMapping("/accounts")
    public ApiResponse<java.util.List<ThemeEntitlementService.AdminAccountEntitlementDto>> listAccounts(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @RequestParam(required = false) String keyword) {
        requireInternalKey(providedKey);
        return ApiResponse.success(entitlementService.listAdminAccounts(keyword));
    }

    @PutMapping("/accounts/{accountId}/entitlement")
    public ApiResponse<ThemeEntitlementService.AdminAccountEntitlementDto> updateAccountEntitlement(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @PathVariable Long accountId,
            @RequestBody ThemeEntitlementService.AdminUpdateEntitlementRequest request) {
        requireInternalKey(providedKey);
        return ApiResponse.success(entitlementService.updateAdminAccountEntitlement(accountId, request));
    }

    @GetMapping("/oss/orphans")
    public ApiResponse<OssCleanupService.OrphanScanResponse> scanOssOrphans(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @RequestParam(defaultValue = "official-themes") String scope,
            @RequestParam(defaultValue = "24") Integer minAgeHours) {
        requireInternalKey(providedKey);
        return ApiResponse.success(ossCleanupService.scanOrphans(scope, minAgeHours));
    }

    @PostMapping("/oss/orphans/delete")
    public ApiResponse<OssCleanupService.OrphanDeleteResponse> deleteOssOrphans(
            @RequestHeader(value = ADMIN_KEY_HEADER, required = false) String providedKey,
            @RequestBody OssCleanupService.OrphanDeleteRequest request) {
        requireInternalKey(providedKey);
        return ApiResponse.success(ossCleanupService.deleteOrphans(request != null ? request.keys() : null));
    }

    private void requireInternalKey(String providedKey) {
        if (internalAdminKey == null || internalAdminKey.isBlank()) {
            throw new AccessException(403, "未配置内部管理密钥");
        }
        if (providedKey == null || providedKey.isBlank()) {
            throw new AccessException(403, "无权限访问主题管理接口");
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
