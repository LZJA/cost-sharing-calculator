package com.costsharing.calculator.theme;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

/**
 * 官方主题库全局运行配置（如提审期装修升级开关、提示文案），修改数据库即生效。
 */
@Data
@Entity
@Table(name = "official_theme_configs")
public class OfficialThemeConfig {

    @Id
    @Column(name = "config_key", nullable = false, length = 64)
    private String configKey;

    @Column(name = "config_value", nullable = false, length = 500)
    private String configValue;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }
}
