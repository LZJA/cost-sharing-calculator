package com.costsharing.calculator.analytics;

import com.costsharing.calculator.auth.Account;
import com.costsharing.calculator.auth.CurrentAccount;
import com.costsharing.calculator.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/analytics")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @PostMapping("/events")
    public ApiResponse<Map<String, Object>> ingest(
            @RequestBody(required = false) AnalyticsDtos.IngestRequest body) {
        Account account = CurrentAccount.account();
        int accepted = analyticsService.ingest(account, body);
        return ApiResponse.success(Map.of("accepted", accepted));
    }
}
