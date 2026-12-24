package com.costsharing.calculator.analytics;

import com.costsharing.calculator.auth.Account;
import com.costsharing.calculator.auth.AccountRepository;
import com.costsharing.calculator.auth.AuthService;
import com.costsharing.calculator.auth.WechatIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:analyticstest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=year,month",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "analytics.internal-admin-key=test-secret-admin-key",
        "analytics.test-account-ids=999"
})
class AnalyticsControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AuthService authService;
    @Autowired AccountRepository accountRepo;
    @Autowired AnalyticsEventRepository eventRepo;
    @Autowired AnalyticsService analyticsService;
    @Autowired EntityManager entityManager;
    @MockBean WechatIdentity wechatIdentity;

    private String loginAs(String openid) {
        String code = "code-" + openid;
        when(wechatIdentity.exchange(code)).thenReturn(openid);
        return "Bearer " + authService.login(code).token();
    }

    @Test
    void ingestsWhitelistedEventsStripsSensitivePropsAndServesAdminDashboard() throws Exception {
        String token = loginAs("wx-analytics-user-1");
        Account acc = accountRepo.findAll().stream().findFirst().orElseThrow();

        String payload = json.writeValueAsString(Map.of("events", List.of(
                Map.of(
                        "eventName", "app_open",
                        "sessionId", "sess-1",
                        "page", "ledger",
                        "props", Map.of("scene", 1001, "note", "秘密备注不应该保存", "rawInput", "隐私输入")
                ),
                Map.of(
                        "eventName", "voice_fail",
                        "sessionId", "sess-1",
                        "page", "ledger",
                        "props", Map.of("reason", "mic_denied")
                ),
                Map.of(
                        "eventName", "parse_result",
                        "sessionId", "sess-1",
                        "page", "ledger",
                        "props", Map.of("channel", "TEXT", "ok", true, "durationMs", 820, "itemCount", 2)
                ),
                Map.of(
                        "eventName", "unknown_garbage_event",
                        "sessionId", "sess-1",
                        "page", "ledger"
                )
        )));

        mvc.perform(post("/analytics/events")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accepted").value(3));

        List<AnalyticsEvent> stored = eventRepo.findTop120ByAccountIdOrderByCreatedAtDesc(acc.getId());
        assertThat(stored).hasSize(3);
        AnalyticsEvent openEv = stored.stream().filter(e -> "app_open".equals(e.getEventName())).findFirst().orElseThrow();
        assertThat(openEv.getPropsJson()).contains("scene");
        assertThat(openEv.getPropsJson()).doesNotContain("秘密备注");
        assertThat(openEv.getPropsJson()).doesNotContain("rawInput");

        // 无内部密钥或密钥错误应返回 403
        mvc.perform(get("/internal/admin/analytics/dashboard"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/internal/admin/analytics/dashboard")
                        .header("X-Internal-Admin-Key", "wrong-key"))
                .andExpect(status().isForbidden());

        // 正确密钥返回完整看板与单人时间轴
        mvc.perform(get("/internal/admin/analytics/dashboard")
                        .param("days", "14")
                        .param("excludeTest", "true")
                        .header("X-Internal-Admin-Key", "test-secret-admin-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kpi.totalUsers").value(1))
                .andExpect(jsonPath("$.data.kpi.todayActiveUsers").value(1))
                .andExpect(jsonPath("$.data.funnel.voiceMicDeniedCount").value(1))
                .andExpect(jsonPath("$.data.funnel.parseSuccessCount").value(1))
                .andExpect(jsonPath("$.data.funnel.avgParseDurationMs").value(820))
                .andExpect(jsonPath("$.data.activeUsers[0].accountId").value(acc.getId()))
                .andExpect(jsonPath("$.data.activeUsers[0].totalOpensRange").value(1));

        mvc.perform(get("/internal/admin/analytics/users/" + acc.getId() + "/timeline")
                        .header("X-Internal-Admin-Key", "test-secret-admin-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountId").value(acc.getId()))
                .andExpect(jsonPath("$.data.events.length()").value(3));
    }

    @Test
    void ingestsThemeAppliedAndPurgesExpiredEvents() throws Exception {
        String token = loginAs("wx-analytics-user-2");
        Account acc = accountRepo.findAll().stream()
                .filter(a -> "wx-analytics-user-2".equals(a.getOpenid()))
                .findFirst().orElseThrow();

        String payload = json.writeValueAsString(Map.of("events", List.of(
                Map.of(
                        "eventName", "theme_applied",
                        "sessionId", "sess-2",
                        "page", "overview",
                        "props", Map.of("source", "official", "themeKey", "official-hanli-sword-immortal")
                )
        )));

        mvc.perform(post("/analytics/events")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accepted").value(1));

        // 插入一条 200 天前的旧事件（绕过 @CreationTimestamp 回写），确认定期清理会只删过期数据而保留新数据
        AnalyticsEvent expired = new AnalyticsEvent();
        expired.setAccountId(acc.getId());
        expired.setEventName("page_view");
        expired.setPage("overview");
        expired = eventRepo.saveAndFlush(expired);
        entityManager.createNativeQuery("UPDATE analytics_events SET created_at = :ts WHERE id = :id")
                .setParameter("ts", LocalDateTime.now().minusDays(200))
                .setParameter("id", expired.getId())
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        int deleted = analyticsService.purgeExpiredEvents();
        assertThat(deleted).isEqualTo(1);
        List<AnalyticsEvent> remaining = eventRepo.findTop120ByAccountIdOrderByCreatedAtDesc(acc.getId());
        assertThat(remaining).hasSize(1);
        assertThat(remaining.get(0).getEventName()).isEqualTo("theme_applied");
    }
}
