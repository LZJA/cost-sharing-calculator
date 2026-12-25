package com.costsharing.calculator.auth;

import com.costsharing.calculator.dto.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/auth") @RequiredArgsConstructor
public class AuthController {
    private final AuthService auth;
    public record LoginRequest(
            @NotBlank @Size(max=256) String code,
            Long inviterId,
            @Size(max=24) String inviteScene,
            @Size(max=64) String invitePackKey
    ) {}
    public record ProfileRequest(@NotBlank @Size(max=40) String displayName) {}
    public record ThemeRequest(@NotBlank @Size(max=40) String themeKey) {}
    public record AvatarRequest(@Size(max=500) String avatar) {}
    public record CustomThemeRequest(@Size(max=8000) String customThemeJson, Boolean activate) {}
    public record HomeLayoutRequest(@Size(max=32000) String homeLayoutJson) {}
    public record CategorySkinRequest(@Size(max=16000) String categorySkinJson) {}
    @PostMapping("/login") public ApiResponse<AuthService.LoginResult> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success(auth.login(request.code(), request.inviterId(), request.inviteScene(), request.invitePackKey()));
    }
    @GetMapping("/me") public ApiResponse<AuthService.AccountProfile> me() {
        return ApiResponse.success(auth.profile(CurrentAccount.account()));
    }
    @PutMapping("/me") public ApiResponse<AuthService.AccountProfile> rename(@Valid @RequestBody ProfileRequest request) {
        return ApiResponse.success(auth.rename(request.displayName()));
    }
    @PutMapping("/me/theme") public ApiResponse<AuthService.AccountProfile> updateTheme(@Valid @RequestBody ThemeRequest request) {
        return ApiResponse.success(auth.updateTheme(request.themeKey()));
    }
    @PutMapping("/me/avatar") public ApiResponse<AuthService.AccountProfile> updateAvatar(@Valid @RequestBody AvatarRequest request) {
        return ApiResponse.success(auth.updateAvatar(request.avatar()));
    }
    @PutMapping("/me/custom-theme") public ApiResponse<AuthService.AccountProfile> updateCustomTheme(@Valid @RequestBody CustomThemeRequest request) {
        return ApiResponse.success(auth.updateCustomTheme(request.customThemeJson(), request.activate()));
    }
    @PutMapping("/me/home-layout") public ApiResponse<AuthService.AccountProfile> updateHomeLayout(@Valid @RequestBody HomeLayoutRequest request) {
        return ApiResponse.success(auth.updateHomeLayout(request.homeLayoutJson()));
    }
    @PutMapping("/me/category-skin") public ApiResponse<AuthService.AccountProfile> updateCategorySkin(@Valid @RequestBody CategorySkinRequest request) {
        return ApiResponse.success(auth.updateCategorySkin(request.categorySkinJson()));
    }
    @DeleteMapping("/session") public ApiResponse<Void> logout(@RequestHeader("Authorization") String header) {
        auth.logout(header.substring(7)); return ApiResponse.success();
    }
}
