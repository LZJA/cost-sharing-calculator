package com.costsharing.calculator.theme;

import com.costsharing.calculator.auth.WechatIdentity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:officialthemes;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=year,month",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never",
        "analytics.internal-admin-key=test-secret-key-2026",
        "logging.level.org.hibernate.SQL=WARN",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
@Transactional
class OfficialThemeControllerTest {

    private static final String ADMIN_KEY = "test-secret-key-2026";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired OfficialThemeService service;
    @MockBean WechatIdentity wechat;

    @Test
    void seedsDefaultCatalogAndSupportsDynamicCategoriesPacksAndMaintenanceSwitch() throws Exception {
        // 1. 小程序公开接口免登录即可拉取初始 5 类目 + 19 套官方主题
        String pubBody = mvc.perform(get("/themes/official"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.maintenanceMode").value(false))
                .andExpect(jsonPath("$.data.categories.length()").value(5))
                .andExpect(jsonPath("$.data.packs.length()").value(19))
                .andReturn().getResponse().getContentAsString();

        JsonNode firstPack = json.readTree(pubBody).path("data").path("packs").get(0);
        assertTrue(firstPack.path("cards").isArray() && firstPack.path("cards").size() >= 5);
        assertFalse(firstPack.path("category").asText().isBlank());

        // 2. 内部管理接口无密钥或错误密钥均被拒绝
        mvc.perform(get("/internal/admin/official-themes/catalog"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/internal/admin/official-themes/catalog")
                        .header("X-Internal-Admin-Key", "wrong"))
                .andExpect(status().isForbidden());

        // 3. 动态新增类目「复古胶片风」并在该类目下新增主题，立即在公开接口生效（免发版）
        mvc.perform(post("/internal/admin/official-themes/categories")
                        .header("X-Internal-Admin-Key", ADMIN_KEY)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "key", "retro",
                                "label", "复古胶片风",
                                "sortOrder", 50,
                                "enabled", true
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.key").value("retro"))
                .andExpect(jsonPath("$.data.label").value("复古胶片风"));

        mvc.perform(post("/internal/admin/official-themes/packs")
                        .header("X-Internal-Admin-Key", ADMIN_KEY)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.ofEntries(
                                Map.entry("key", "official-kodak-autumn"),
                                Map.entry("slug", "kodak-autumn"),
                                Map.entry("name", "胶片秋日咖啡"),
                                Map.entry("categoryKey", "retro"),
                                Map.entry("badge", "胶片实拍"),
                                Map.entry("tagline", "暖调柯达秋日街角咖啡馆"),
                                Map.entry("isDark", false),
                                Map.entry("bgColor", "#F8F3EC"),
                                Map.entry("bgMode", "solid"),
                                Map.entry("accentColor", "#C86D3B"),
                                Map.entry("swatches", List.of("#F8F3EC", "#E8C5A5", "#C86D3B")),
                                Map.entry("posterUrl", "https://image.higheq.top/cost-sharing/official-themes/kodak-autumn/poster.jpg"),
                                Map.entry("fabUrl", "https://image.higheq.top/cost-sharing/official-themes/kodak-autumn/fab.png"),
                                Map.entry("backgrounds", Map.of(
                                        "summary", "https://image.higheq.top/cost-sharing/official-themes/kodak-autumn/bg_summary.jpg"
                                )),
                                Map.entry("quickMenuIcons", Map.of(
                                        "voice", "https://image.higheq.top/cost-sharing/official-themes/kodak-autumn/fab.png",
                                        "text", "https://image.higheq.top/cost-sharing/official-themes/kodak-autumn/poster.jpg",
                                        "manual", "https://image.higheq.top/cost-sharing/official-themes/kodak-autumn/poster.jpg",
                                        "template", "https://image.higheq.top/cost-sharing/official-themes/kodak-autumn/poster.jpg"
                                )),
                                Map.entry("cards", List.of(
                                        Map.of("uid", "oka_sum", "type", "summary", "span", "span-12", "bgColor", "#F8F3EC", "bgImage", "https://image.higheq.top/cost-sharing/official-themes/kodak-autumn/bg_summary.jpg", "bgFit", "cover")
                                )),
                                Map.entry("sortOrder", 200),
                                Map.entry("enabled", true)
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.category").value("复古胶片风"));

        mvc.perform(get("/themes/official"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categories.length()").value(6))
                .andExpect(jsonPath("$.data.packs.length()").value(20));

        // 4. 开启提审装修升级开关：公开接口立即隐藏全部官方类目与图片链接，管理端仍可看到全量数据
        mvc.perform(put("/internal/admin/official-themes/maintenance")
                        .header("X-Internal-Admin-Key", ADMIN_KEY)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "maintenanceMode", true,
                                "maintenanceMessage", "精品主题正在装修升级，敬请期待"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maintenanceMode").value(true))
                .andExpect(jsonPath("$.data.packs.length()").value(20));

        mvc.perform(get("/themes/official"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maintenanceMode").value(true))
                .andExpect(jsonPath("$.data.maintenanceMessage").value("精品主题正在装修升级，敬请期待"))
                .andExpect(jsonPath("$.data.categories.length()").value(0))
                .andExpect(jsonPath("$.data.packs.length()").value(0));

        // 维护模式下新用户默认主题自动跳过，确保提审期回退纯色默认皮肤
        org.assertj.core.api.Assertions.assertThat(service.buildDefaultNewUserThemeSeed()).isEmpty();

        // 5. 关闭维护开关并禁用新类目 -> 该类目与旗下主题同步从公开接口隐藏
        mvc.perform(put("/internal/admin/official-themes/maintenance")
                        .header("X-Internal-Admin-Key", ADMIN_KEY)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("maintenanceMode", false))))
                .andExpect(status().isOk());

        // 关闭维护模式后新用户默认主题生效为「阳光郁金香田野」
        var defaultSeed = service.buildDefaultNewUserThemeSeed();
        org.assertj.core.api.Assertions.assertThat(defaultSeed).isPresent();
        org.assertj.core.api.Assertions.assertThat(defaultSeed.get().customThemeJson()).contains("official-sunlit-meadow");
        org.assertj.core.api.Assertions.assertThat(defaultSeed.get().homeLayoutJson()).contains("\"type\":\"wish\"");

        mvc.perform(post("/internal/admin/official-themes/categories")
                        .header("X-Internal-Admin-Key", ADMIN_KEY)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "key", "retro",
                                "label", "复古胶片风",
                                "sortOrder", 50,
                                "enabled", false
                        ))))
                .andExpect(status().isOk());

        mvc.perform(get("/themes/official"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categories.length()").value(5))
                .andExpect(jsonPath("$.data.packs.length()").value(19));

        // 6. 删除仍有主题引用的类目被拦截，先删主题再删类目成功
        mvc.perform(delete("/internal/admin/official-themes/categories/retro")
                        .header("X-Internal-Admin-Key", ADMIN_KEY))
                .andExpect(status().isBadRequest());

        mvc.perform(delete("/internal/admin/official-themes/packs/official-kodak-autumn")
                        .header("X-Internal-Admin-Key", ADMIN_KEY))
                .andExpect(status().isOk());

        mvc.perform(delete("/internal/admin/official-themes/categories/retro")
                        .header("X-Internal-Admin-Key", ADMIN_KEY))
                .andExpect(status().isOk());
    }
}
