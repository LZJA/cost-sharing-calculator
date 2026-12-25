package com.costsharing.calculator.theme;

import com.costsharing.calculator.auth.AuthService;
import com.costsharing.calculator.auth.CurrentAccount;
import com.costsharing.calculator.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/themes/custom")
@RequiredArgsConstructor
public class UserCustomThemeController {

    private final UserCustomThemeService themeService;

    @GetMapping
    public ApiResponse<List<UserCustomThemeService.ThemeDto>> listMine() {
        return ApiResponse.success(themeService.listMine(CurrentAccount.id()));
    }

    @PostMapping
    public ApiResponse<UserCustomThemeService.MutationResponse> upsertMine(
            @RequestBody UserCustomThemeService.UpsertRequest request) {
        return ApiResponse.success(themeService.upsertMine(CurrentAccount.id(), request));
    }

    @PostMapping("/{themeUid}/activate")
    public ApiResponse<UserCustomThemeService.MutationResponse> activateMine(
            @PathVariable String themeUid,
            @RequestBody(required = false) UserCustomThemeService.ActivateRequest request) {
        boolean applyLayout = request == null || !Boolean.FALSE.equals(request.applyLayout());
        boolean applyCategorySkin = request == null || !Boolean.FALSE.equals(request.applyCategorySkin());
        return ApiResponse.success(themeService.activateMine(CurrentAccount.id(), themeUid, applyLayout, applyCategorySkin));
    }

    @DeleteMapping("/{themeUid}")
    public ApiResponse<AuthService.AccountProfile> deleteMine(@PathVariable String themeUid) {
        return ApiResponse.success(themeService.deleteMine(CurrentAccount.id(), themeUid));
    }
}
