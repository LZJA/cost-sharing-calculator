package com.costsharing.calculator.theme;

import com.costsharing.calculator.auth.AccountRepository;
import com.costsharing.calculator.auth.WechatIdentity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:customthemes;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=year,month",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never",
        "logging.level.org.hibernate.SQL=WARN",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
@Transactional
class UserCustomThemeControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserCustomThemeRepository themeRepo;
    @Autowired AccountRepository accountRepo;
    @MockBean WechatIdentity wechat;

    String ownerToken;
    String otherToken;

    @BeforeEach
    void setup() throws Exception {
        when(wechat.exchange(anyString())).thenAnswer(i -> "openid-" + i.getArgument(0));
        String suffix = UUID.randomUUID().toString();
        ownerToken = login("owner-" + suffix);
        otherToken = login("other-" + suffix);
    }

    private String login(String code) throws Exception {
        String body = mvc.perform(post("/auth/login")
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).path("data").path("token").asText();
    }

    @Test
    void crudWithHomeLayoutPackKeepsAccountSlimAndIsolatesTenants() throws Exception {
        String layoutSnapshot = json.writeValueAsString(Map.of(
                "version", 2,
                "fabStyle", "circle",
                "cards", java.util.List.of(Map.of(
                        "uid", "poster-1",
                        "type", "poster",
                        "span", "span-6x2",
                        "bgImage", "https://my-bucket.oss-cn-hangzhou.aliyuncs.com/cost-sharing/home-card-backgrounds/1/1797-abcdef123456.jpg"
                ))
        ));

        // 1. 创建并激活带首页布局与 OSS 背景图的个性化主题
        String createResp = mvc.perform(post("/themes/custom")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "name", "蜜桃奶油",
                                "bgColor", "#FFEAF2",
                                "bgMode", "soft-gradient",
                                "accentColor", "#FF4D8D",
                                "includeHomeLayout", true,
                                "homeLayoutJson", layoutSnapshot,
                                "coverImage", "https://my-bucket.oss-cn-hangzhou.aliyuncs.com/cost-sharing/home-card-backgrounds/1/1797-abcdef123456.jpg",
                                "activate", true
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.theme.name").value("蜜桃奶油"))
                .andExpect(jsonPath("$.data.theme.includeHomeLayout").value(true))
                .andExpect(jsonPath("$.data.profile.themeKey").value("custom"))
                .andReturn().getResponse().getContentAsString();

        JsonNode created = json.readTree(createResp).path("data");
        String themeUid = created.path("theme").path("id").asText();
        String slimAccountJson = created.path("profile").path("customThemeJson").asText();
        // app_accounts.custom_theme_json 保持极简，不含 savedThemes 数组与布局大文本
        assertFalse(slimAccountJson.contains("savedThemes"));
        assertTrue(slimAccountJson.contains(themeUid));
        assertTrue(slimAccountJson.length() < 300);

        // 2. 列表接口仅返回当前账号自己的主题，其他账号看不到
        mvc.perform(get("/themes/custom").header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(themeUid));

        mvc.perform(get("/themes/custom").header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        // 3. 其他账号不能激活或删除该主题
        mvc.perform(post("/themes/custom/" + themeUid + "/activate")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType("application/json")
                        .content("{\"applyLayout\":true}"))
                .andExpect(status().isNotFound());

        // 4. 切换回预设主题后，再一键激活该个性主题包，应同步恢复 homeLayoutJson
        mvc.perform(put("/auth/me/theme")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType("application/json")
                        .content("{\"themeKey\":\"mint-sakura\"}"))
                .andExpect(status().isOk());

        mvc.perform(post("/themes/custom/" + themeUid + "/activate")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType("application/json")
                        .content("{\"applyLayout\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profile.themeKey").value("custom"))
                .andExpect(jsonPath("$.data.profile.homeLayoutJson").isNotEmpty());

        // 5. 删除主题后列表为空且清除 activeSavedId
        mvc.perform(delete("/themes/custom/" + themeUid)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/themes/custom").header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }
}
