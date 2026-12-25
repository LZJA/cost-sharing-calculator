package com.costsharing.calculator.auth;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
@Data @Entity @Table(name="app_accounts")
public class Account {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @JsonIgnore @Column(nullable=false, length=128) private String openid;
    // OpenID 区分大小写，用摘要索引避免 MySQL 默认字符排序规则合并不同身份。
    @JsonIgnore @Column(nullable=false, unique=true, length=64) private String openidHash;
    @Column(nullable=false, length=40) private String displayName = "微信用户";
    @Column(name="theme_key", length=40) private String themeKey = "mint-sakura";
    @Column(name="avatar_url", length=500) private String avatar;
    @Column(name="custom_theme_json", columnDefinition="TEXT") private String customThemeJson;
    @Column(name="home_layout_json", columnDefinition="TEXT") private String homeLayoutJson;
    @Column(name="category_skin_json", columnDefinition="TEXT") private String categorySkinJson;
    @Column(name="theme_unlimited", nullable=false) private Boolean themeUnlimited = false;
    @Column(name="theme_tickets", nullable=false) private Integer themeTickets = 0;
    @Column(name="extra_theme_slots", nullable=false) private Integer extraThemeSlots = 0;
    @Column(name="invited_by_account_id") private Long invitedByAccountId;

    @PrePersist
    void onCreateDefaults() {
        if (themeUnlimited == null) themeUnlimited = false;
        if (themeTickets == null) themeTickets = 0;
        if (extraThemeSlots == null) extraThemeSlots = 0;
    }
}
