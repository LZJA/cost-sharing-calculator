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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:themeentitlements;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=year,month",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never",
        "analytics.internal-admin-key=entitlement-test-key",
        "logging.level.org.hibernate.SQL=WARN",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
@Transactional
class ThemeEntitlementControllerTest {

    private static final String ADMIN_KEY = "entitlement-test-key";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AccountRepository accountRepo;
    @MockBean WechatIdentity wechat;

    @BeforeEach
    void setup() {
        when(wechat.exchange(anyString())).thenAnswer(i -> "openid-" + i.getArgument(0));
    }

    private JsonNode login(String code, Long inviterId, String scene, String packKey) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", code);
        if (inviterId != null) body.put("inviterId", inviterId);
        if (scene != null) body.put("inviteScene", scene);
        if (packKey != null) body.put("invitePackKey", packKey);
        String resp = mvc.perform(post("/auth/login")
                        .contentType("application/json")
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(resp).path("data");
    }

    @Test
    void fullReferralSlotUnlockWhitelistAndGateFlow() throws Exception {
        String suffix = UUID.randomUUID().toString();

        // 1. 普通新用户 A 注册：默认免费 3 槽位、0 张兑换券、非白名单
        JsonNode loginA = login("user-a-" + suffix, null, null, null);
        String tokenA = loginA.path("token").asText();
        long idA = loginA.path("account").path("id").asLong();
        assertFalse(loginA.path("referralRewarded").asBoolean());

        mvc.perform(get("/themes/entitlements").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unlimited").value(false))
                .andExpect(jsonPath("$.data.gateEnabled").value(true))
                .andExpect(jsonPath("$.data.freeSlots").value(3))
                .andExpect(jsonPath("$.data.maxSlots").value(3))
                .andExpect(jsonPath("$.data.tickets").value(0))
                .andExpect(jsonPath("$.data.invitedCount").value(0));

        // 2. A 保存 3 套自定义主题成功，第 4 套被拦截；更新第 3 套依然允许
        String thirdThemeId = "";
        for (int i = 1; i <= 3; i++) {
            String resp = mvc.perform(post("/themes/custom")
                            .header("Authorization", "Bearer " + tokenA)
                            .contentType("application/json")
                            .content(json.writeValueAsString(Map.of(
                                    "name", "自定义" + i,
                                    "bgColor", "#FFEAF2",
                                    "accentColor", "#FF4D8D",
                                    "activate", false
                            ))))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            if (i == 3) thirdThemeId = json.readTree(resp).path("data").path("theme").path("id").asText();
        }
        mvc.perform(post("/themes/custom")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "name", "自定义4",
                                "bgColor", "#FFEAF2",
                                "accentColor", "#FF4D8D"
                        ))))
                .andExpect(status().isBadRequest());
        // 更新已有主题放行
        mvc.perform(post("/themes/custom")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "id", thirdThemeId,
                                "name", "自定义3改名",
                                "bgColor", "#E8F3FF",
                                "accentColor", "#3B82F6"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.theme.name").value("自定义3改名"));

        // 3. A 0 券时无法解锁 TICKET 主题，但可免费访问 FREE 主题
        mvc.perform(post("/themes/official/official-forest-pond-pups/unlock")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/themes/official/official-ink-jiangnan/unlock")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tickets").value(0));

        // 4. 新用户 B 通过 A 的「送同款」链接首次登录 -> 双向奖励生效
        JsonNode loginB = login("user-b-" + suffix, idA, "theme", "official-forest-pond-pups");
        String tokenB = loginB.path("token").asText();
        long idB = loginB.path("account").path("id").asLong();
        assertTrue(loginB.path("referralRewarded").asBoolean());
        assertEquals(1, loginB.path("referralTicketsGranted").asInt());

        // B 再次登录不重复发券；老用户 A 带 B 的 inviterId 登录也不刷券
        JsonNode reloginB = login("user-b-" + suffix, idA, "theme", "official-forest-pond-pups");
        assertFalse(reloginB.path("referralRewarded").asBoolean());
        JsonNode reloginA = login("user-a-" + suffix, idB, "share", null);
        assertFalse(reloginA.path("referralRewarded").asBoolean());

        // A 变为 1 券、4 套位置（3+1）、已邀 1 人；现在第 4 套自定义主题可以保存成功
        mvc.perform(get("/themes/entitlements").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tickets").value(1))
                .andExpect(jsonPath("$.data.extraSlots").value(1))
                .andExpect(jsonPath("$.data.maxSlots").value(4))
                .andExpect(jsonPath("$.data.invitedCount").value(1));

        mvc.perform(post("/themes/custom")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "name", "自定义4",
                                "bgColor", "#FFEAF2",
                                "accentColor", "#FF4D8D"
                        ))))
                .andExpect(status().isOk());

        // B 用获赠的 1 张券解锁同款主题，且重复调用幂等不扣券
        mvc.perform(post("/themes/official/official-forest-pond-pups/unlock")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tickets").value(0))
                .andExpect(jsonPath("$.data.unlockedPackKeys[0]").value("official-forest-pond-pups"));
        mvc.perform(post("/themes/official/official-forest-pond-pups/unlock")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tickets").value(0));

        // 5. 后台开启 A 的独立免限白名单 -> A 立即享有免限与 30 槽位
        mvc.perform(put("/internal/admin/official-themes/accounts/" + idA + "/entitlement")
                        .header("X-Internal-Admin-Key", ADMIN_KEY)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("themeUnlimited", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.themeUnlimited").value(true))
                .andExpect(jsonPath("$.data.maxSlots").value(30));

        // 白名单用户 A 依然可以邀请新用户 C，且 C 照常收到 1 张装扮兑换券
        JsonNode loginC = login("user-c-" + suffix, idA, "theme", "official-xmas-ginger-bear");
        String tokenC = loginC.path("token").asText();
        assertTrue(loginC.path("referralRewarded").asBoolean());
        assertEquals(1, loginC.path("referralTicketsGranted").asInt());

        mvc.perform(get("/themes/entitlements").header("Authorization", "Bearer " + tokenC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tickets").value(1));
        mvc.perform(get("/themes/referrals").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        // 6. 后台活动总开关关闭后，普通用户 B 临时享有全站无门槛与 30 槽位；重新打开后恢复
        mvc.perform(put("/internal/admin/official-themes/gate")
                        .header("X-Internal-Admin-Key", ADMIN_KEY)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("referralGateEnabled", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.referralGateEnabled").value(false));

        mvc.perform(get("/themes/entitlements").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.gateEnabled").value(false))
                .andExpect(jsonPath("$.data.maxSlots").value(30));

        mvc.perform(put("/internal/admin/official-themes/gate")
                        .header("X-Internal-Admin-Key", ADMIN_KEY)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("referralGateEnabled", true))))
                .andExpect(status().isOk());

        mvc.perform(get("/themes/entitlements").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.gateEnabled").value(true))
                .andExpect(jsonPath("$.data.maxSlots").value(3));

        // 7. 服务端防绕过校验：未解锁 TICKET 主题直接调 PUT /auth/me/custom-theme 与 PUT /auth/me/home-layout 均应被 403 拦截并返回清晰提示语
        String lockedThemeJson = json.writeValueAsString(Map.of(
                "bgColor", "#101828",
                "bgMode", "soft-gradient",
                "accentColor", "#38bdf8",
                "activeSavedId", "official-xmas-ginger-bear",
                "activeSavedName", "圣诞姜饼小熊"
        ));
        String lockedLayoutJson = json.writeValueAsString(Map.of(
                "version", 1,
                "fabImage", "https://image.higheq.top/cost-sharing/official-themes/xmas-ginger-bear/fab.png",
                "cards", java.util.List.of(Map.of(
                        "uid", "c1",
                        "type", "poster",
                        "bgImage", "https://image.higheq.top/cost-sharing/official-themes/xmas-ginger-bear/poster.jpg"
                ))
        ));
        mvc.perform(put("/auth/me/custom-theme")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("customThemeJson", lockedThemeJson, "activate", true))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(ThemeEntitlementService.LOCKED_PACK_ERROR_MESSAGE));
        mvc.perform(put("/auth/me/home-layout")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("homeLayoutJson", lockedLayoutJson))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(ThemeEntitlementService.LOCKED_PACK_ERROR_MESSAGE));
        mvc.perform(post("/themes/custom")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "name", "尝试夹带未解锁素材",
                                "bgColor", "#101828",
                                "accentColor", "#38bdf8",
                                "includeHomeLayout", true,
                                "homeLayoutJson", lockedLayoutJson,
                                "activate", true
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(ThemeEntitlementService.LOCKED_PACK_ERROR_MESSAGE));

        // 免费官方主题允许直接启用与保存布局
        String freeThemeJson = json.writeValueAsString(Map.of(
                "bgColor", "#f4f7f5",
                "bgMode", "soft-gradient",
                "accentColor", "#2f7a68",
                "activeSavedId", "official-ink-jiangnan",
                "activeSavedName", "江南山水"
        ));
        String freeLayoutJson = json.writeValueAsString(Map.of(
                "version", 1,
                "fabImage", "https://image.higheq.top/cost-sharing/official-themes/ink-jiangnan/fab.png",
                "cards", java.util.List.of()
        ));
        mvc.perform(put("/auth/me/custom-theme")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("customThemeJson", freeThemeJson, "activate", true))))
                .andExpect(status().isOk());
        mvc.perform(put("/auth/me/home-layout")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("homeLayoutJson", freeLayoutJson))))
                .andExpect(status().isOk());

        // 白名单用户 A 无需解锁也可直接启用 TICKET 主题及布局
        mvc.perform(put("/auth/me/custom-theme")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("customThemeJson", lockedThemeJson, "activate", true))))
                .andExpect(status().isOk());
        mvc.perform(put("/auth/me/home-layout")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("homeLayoutJson", lockedLayoutJson))))
                .andExpect(status().isOk());

        // 用户 C 用自己的 1 张券解锁后即可正常启用主题及布局
        mvc.perform(post("/themes/official/official-xmas-ginger-bear/unlock")
                        .header("Authorization", "Bearer " + tokenC))
                .andExpect(status().isOk());
        mvc.perform(put("/auth/me/custom-theme")
                        .header("Authorization", "Bearer " + tokenC)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("customThemeJson", lockedThemeJson, "activate", true))))
                .andExpect(status().isOk());
        mvc.perform(put("/auth/me/home-layout")
                        .header("Authorization", "Bearer " + tokenC)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("homeLayoutJson", lockedLayoutJson))))
                .andExpect(status().isOk());
    }
}
