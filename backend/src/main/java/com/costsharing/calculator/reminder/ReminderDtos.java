package com.costsharing.calculator.reminder;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

public final class ReminderDtos {

    private ReminderDtos() {}

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PreferenceResponse {
        private boolean enabled;
        private String dailyTemplateId;
        private String partnerTemplateId;
        private boolean dailyReminderEnabled;
        private int dailyRemindHour;
        private int dailyRemindMinute;
        private int dailyQuota;
        private boolean partnerNotifyEnabled;
        private int partnerQuota;
        private int partnerCooldownMinutes;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdatePreferenceRequest {
        private Boolean dailyReminderEnabled;
        private Integer dailyRemindHour;
        private Integer dailyRemindMinute;
        private Boolean partnerNotifyEnabled;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubscribeReportRequest {
        /**
         * wx.requestSubscribeMessage 返回的 { templateId: "accept" | "reject" | "ban" } 映射
         */
        private Map<String, String> results;
    }
}
