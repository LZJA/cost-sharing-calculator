package com.costsharing.calculator.theme;

import com.costsharing.calculator.auth.CurrentAccount;
import com.costsharing.calculator.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用户主题装扮权益、拉新兑换券解锁与邀请记录接口（需登录态）。
 */
@RestController
@RequestMapping("/themes")
@RequiredArgsConstructor
public class ThemeEntitlementController {

    private final ThemeEntitlementService entitlementService;

    @GetMapping("/entitlements")
    public ApiResponse<ThemeEntitlementService.EntitlementsDto> getEntitlements() {
        return ApiResponse.success(entitlementService.getEntitlements(CurrentAccount.id()));
    }

    @PostMapping("/official/{themeKey}/unlock")
    public ApiResponse<ThemeEntitlementService.EntitlementsDto> unlockOfficialPack(
            @PathVariable String themeKey) {
        return ApiResponse.success(entitlementService.unlockOfficialPack(CurrentAccount.id(), themeKey));
    }

    @GetMapping("/referrals")
    public ApiResponse<List<ThemeEntitlementService.ReferralItemDto>> listMyReferrals() {
        return ApiResponse.success(entitlementService.listMyReferrals(CurrentAccount.id()));
    }
}
