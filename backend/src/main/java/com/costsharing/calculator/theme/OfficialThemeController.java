package com.costsharing.calculator.theme;

import com.costsharing.calculator.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序公开读取的官方主题与类目目录接口（支持免发版热更新与审核装修模式）。
 */
@RestController
@RequestMapping("/themes/official")
@RequiredArgsConstructor
public class OfficialThemeController {

    private final OfficialThemeService officialThemeService;

    @GetMapping
    public ApiResponse<OfficialThemeDtos.CatalogResponse> catalog() {
        return ApiResponse.success(officialThemeService.getPublicCatalog());
    }
}
