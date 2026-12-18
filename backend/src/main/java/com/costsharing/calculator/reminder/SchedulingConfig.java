package com.costsharing.calculator.reminder;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "wechat.subscribe.scheduling-enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
