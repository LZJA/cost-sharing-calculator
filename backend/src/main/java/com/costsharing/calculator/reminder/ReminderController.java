package com.costsharing.calculator.reminder;

import com.costsharing.calculator.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 微信一次性订阅消息提醒设置与授权回传接口。
 */
@RestController
@RequestMapping("/reminders")
@RequiredArgsConstructor
public class ReminderController {

    private final ReminderService reminderService;

    @GetMapping("/preferences")
    public ApiResponse<ReminderDtos.PreferenceResponse> getPreferences() {
        return ApiResponse.success(reminderService.getPreferences());
    }

    @PutMapping("/preferences")
    public ApiResponse<ReminderDtos.PreferenceResponse> updatePreferences(
            @RequestBody ReminderDtos.UpdatePreferenceRequest request) {
        return ApiResponse.success(reminderService.updatePreferences(request));
    }

    @PostMapping("/subscribe-report")
    public ApiResponse<ReminderDtos.PreferenceResponse> reportSubscribe(
            @RequestBody ReminderDtos.SubscribeReportRequest request) {
        return ApiResponse.success(reminderService.reportSubscribeResults(request));
    }
}
