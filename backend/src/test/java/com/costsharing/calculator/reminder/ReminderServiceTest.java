package com.costsharing.calculator.reminder;

import com.costsharing.calculator.auth.Account;
import com.costsharing.calculator.auth.AccountRepository;
import com.costsharing.calculator.auth.AuthService;
import com.costsharing.calculator.auth.WechatIdentity;
import com.costsharing.calculator.ledger.LedgerBook;
import com.costsharing.calculator.ledger.LedgerBookMember;
import com.costsharing.calculator.ledger.LedgerBookMemberRepository;
import com.costsharing.calculator.ledger.LedgerBookRepository;
import com.costsharing.calculator.ledger.LedgerEntry;
import com.costsharing.calculator.ledger.LedgerEntryRepository;
import com.costsharing.calculator.ledger.LedgerSupport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:remindertest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=year,month",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "wechat.subscribe.scheduling-enabled=false",
        "wechat.subscribe.partner-cooldown-minutes=30"
})
class ReminderServiceTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AuthService authService;
    @Autowired AccountRepository accountRepo;
    @Autowired LedgerBookRepository bookRepo;
    @Autowired LedgerBookMemberRepository memberRepo;
    @Autowired LedgerEntryRepository entryRepo;
    @Autowired UserReminderPreferenceRepository prefRepo;
    @Autowired ReminderService reminderService;

    @MockBean WechatIdentity wechatIdentity;
    @MockBean WechatSubscribeClient subscribeClient;

    private String loginAs(String openid) {
        String code = "code-" + openid;
        when(wechatIdentity.exchange(code)).thenReturn(openid);
        return "Bearer " + authService.login(code).token();
    }

    @Test
    void apiReportsSubscribeResultsAndUpdatesPreferences() throws Exception {
        when(subscribeClient.isConfigured()).thenReturn(true);
        String token = loginAs("wx-rem-user-1");

        mvc.perform(get("/reminders/preferences").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.dailyTemplateId").value(ReminderService.DEFAULT_DAILY_TEMPLATE_ID))
                .andExpect(jsonPath("$.data.partnerTemplateId").value(ReminderService.DEFAULT_PARTNER_TEMPLATE_ID))
                .andExpect(jsonPath("$.data.dailyQuota").value(0));

        String reportBody = json.writeValueAsString(Map.of("results", Map.of(
                ReminderService.DEFAULT_DAILY_TEMPLATE_ID, "accept",
                ReminderService.DEFAULT_PARTNER_TEMPLATE_ID, "reject"
        )));
        mvc.perform(post("/reminders/subscribe-report")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reportBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dailyQuota").value(1))
                .andExpect(jsonPath("$.data.dailyReminderEnabled").value(true))
                .andExpect(jsonPath("$.data.partnerQuota").value(0))
                .andExpect(jsonPath("$.data.partnerNotifyEnabled").value(false));

        String updateBody = json.writeValueAsString(Map.of(
                "dailyRemindHour", 20,
                "dailyRemindMinute", 30
        ));
        mvc.perform(put("/reminders/preferences")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dailyRemindHour").value(20))
                .andExpect(jsonPath("$.data.dailyRemindMinute").value(30));
    }

    @Test
    void dailyReminderSkipsIfRecordedTodayAndSendsOnceWhenDue() {
        when(subscribeClient.isConfigured()).thenReturn(true);
        when(subscribeClient.sendSubscribeMessage(anyString(), anyString(), anyString(), anyMap()))
                .thenReturn(new WechatSubscribeClient.SendResult(true, 0, "ok"));

        loginAs("wx-daily-recorded");
        loginAs("wx-daily-unrecorded");
        Account recordedAcc = accountRepo.findAll().stream()
                .filter(a -> "wx-daily-recorded".equals(a.getOpenid())).findFirst().orElseThrow();
        Account unrecordedAcc = accountRepo.findAll().stream()
                .filter(a -> "wx-daily-unrecorded".equals(a.getOpenid())).findFirst().orElseThrow();

        LocalDate today = LocalDate.of(2026, 12, 18);
        LedgerEntry entry = new LedgerEntry();
        entry.setBookId(1L);
        entry.setAccountId(recordedAcc.getId());
        entry.setType("EXPENSE");
        entry.setAmount(new BigDecimal("25.00"));
        entry.setCategoryKey("dining");
        entry.setCategoryName("餐饮美食");
        entry.setCategoryEmoji("🍜");
        entry.setTitle("午饭");
        entry.setEntryDate(today);
        entry.setYear(2026);
        entry.setMonth(12);
        entry.setPaymentMethod("微信支付");
        entry.setSourceType("MANUAL");
        entryRepo.save(entry);

        for (Account acc : new Account[]{recordedAcc, unrecordedAcc}) {
            UserReminderPreference p = new UserReminderPreference();
            p.setAccountId(acc.getId());
            p.setDailyReminderEnabled(true);
            p.setDailyRemindHour(21);
            p.setDailyRemindMinute(0);
            p.setDailyQuota(2);
            prefRepo.save(p);
        }

        // 20:55 尚未到点 -> 不发送
        int early = reminderService.dispatchDueDailyReminders(
                ZonedDateTime.of(today, java.time.LocalTime.of(20, 55), LedgerSupport.CHINA_ZONE));
        assertThat(early).isZero();

        // 21:05 到点 -> 已记账的跳过且保额度，未记账的发 1 条并扣 1 次额度
        int sent = reminderService.dispatchDueDailyReminders(
                ZonedDateTime.of(today, java.time.LocalTime.of(21, 5), LedgerSupport.CHINA_ZONE));
        assertThat(sent).isEqualTo(1);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, String>> dataCaptor = ArgumentCaptor.forClass(Map.class);
        verify(subscribeClient, times(1)).sendSubscribeMessage(
                eq("wx-daily-unrecorded"),
                eq(ReminderService.DEFAULT_DAILY_TEMPLATE_ID),
                eq("pages/ledger/index"),
                dataCaptor.capture()
        );
        verify(subscribeClient, never()).sendSubscribeMessage(eq("wx-daily-recorded"), any(), any(), any());
        assertThat(dataCaptor.getValue()).containsKeys("thing3", "thing4", "time1");
        assertThat(dataCaptor.getValue().get("thing3").length()).isLessThanOrEqualTo(20);
        assertThat(dataCaptor.getValue().get("thing4").length()).isLessThanOrEqualTo(20);

        // 同一天再次巡检 -> 不重复发
        int secondRun = reminderService.dispatchDueDailyReminders(
                ZonedDateTime.of(today, java.time.LocalTime.of(21, 15), LedgerSupport.CHINA_ZONE));
        assertThat(secondRun).isZero();

        assertThat(prefRepo.findByAccountId(recordedAcc.getId()).orElseThrow().getDailyQuota()).isEqualTo(2);
        assertThat(prefRepo.findByAccountId(unrecordedAcc.getId()).orElseThrow().getDailyQuota()).isEqualTo(1);
    }

    @Test
    void partnerNotificationNotifiesPeerWithCooldownAndResetsQuotaOn43101() {
        when(subscribeClient.isConfigured()).thenReturn(true);
        when(subscribeClient.sendSubscribeMessage(anyString(), anyString(), anyString(), anyMap()))
                .thenReturn(new WechatSubscribeClient.SendResult(true, 0, "ok"))
                .thenReturn(new WechatSubscribeClient.SendResult(false, 43101, "user refuse to accept"));

        loginAs("wx-partner-actor");
        loginAs("wx-partner-peer");
        Account actor = accountRepo.findAll().stream()
                .filter(a -> "wx-partner-actor".equals(a.getOpenid())).findFirst().orElseThrow();
        Account peer = accountRepo.findAll().stream()
                .filter(a -> "wx-partner-peer".equals(a.getOpenid())).findFirst().orElseThrow();

        LedgerBook book = new LedgerBook();
        book.setName("室友一起记账本超长测试名字🏠");
        book.setIcon("🏠");
        book.setOwnerId(actor.getId());
        book.setPersonal(false);
        book = bookRepo.save(book);

        LedgerBookMember m1 = new LedgerBookMember();
        m1.setBookId(book.getId());
        m1.setAccountId(actor.getId());
        m1.setRole("OWNER");
        memberRepo.save(m1);
        LedgerBookMember m2 = new LedgerBookMember();
        m2.setBookId(book.getId());
        m2.setAccountId(peer.getId());
        m2.setRole("MEMBER");
        memberRepo.save(m2);

        UserReminderPreference peerPref = new UserReminderPreference();
        peerPref.setAccountId(peer.getId());
        peerPref.setPartnerNotifyEnabled(true);
        peerPref.setPartnerQuota(3);
        prefRepo.save(peerPref);

        LocalDateTime t0 = LocalDateTime.of(2026, 12, 18, 14, 0);
        SharedLedgerEntriesCreatedEvent event = new SharedLedgerEntriesCreatedEvent(
                book.getId(), book.getName(), actor.getId(), "李子", 1, new BigDecimal("128.50"), "交水电费", t0
        );

        int firstSent = reminderService.dispatchPartnerNotifications(event, t0);
        assertThat(firstSent).isEqualTo(1);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, String>> dataCaptor = ArgumentCaptor.forClass(Map.class);
        verify(subscribeClient, times(1)).sendSubscribeMessage(
                eq("wx-partner-peer"),
                eq(ReminderService.DEFAULT_PARTNER_TEMPLATE_ID),
                eq("pages/ledger/index"),
                dataCaptor.capture()
        );
        assertThat(dataCaptor.getValue().get("amount3")).isEqualTo("128.50元");
        assertThat(dataCaptor.getValue().get("thing10").length()).isLessThanOrEqualTo(20);
        assertThat(dataCaptor.getValue().get("thing5").length()).isLessThanOrEqualTo(20);
        assertThat(dataCaptor.getValue().get("time1")).isEqualTo("2026年12月18日 14:00");

        // 10 分钟内冷却跳过
        int cooled = reminderService.dispatchPartnerNotifications(event, t0.plusMinutes(10));
        assertThat(cooled).isZero();

        // 35 分钟后触发第二次发送，模拟微信返回 43101 -> 自动将配额清零
        int refused = reminderService.dispatchPartnerNotifications(event, t0.plusMinutes(35));
        assertThat(refused).isZero();
        assertThat(prefRepo.findByAccountId(peer.getId()).orElseThrow().getPartnerQuota()).isZero();
    }

    @Test
    void formatHelpersProduceValidWechatFieldValues() {
        assertThat(ReminderService.formatAmount(new BigDecimal("1000.00"))).isEqualTo("1000元");
        assertThat(ReminderService.formatAmount(new BigDecimal("28.5"))).isEqualTo("28.50元");
        assertThat(ReminderService.sanitizeThing("超长账本名称😀\n一二三四五六七八九十一二三四五六七八九十", "默认"))
                .hasSize(20)
                .endsWith("…")
                .doesNotContain("\n");
    }

    @Test
    void subscribeClientSendsExplicitContentLengthWithoutChunkedEncoding() throws Exception {
        HttpServer server = HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        java.util.List<String> observedPaths = new java.util.concurrent.CopyOnWriteArrayList<>();
        server.createContext("/cgi-bin/stable_token", exchange -> {
            observedPaths.add(exchange.getRequestURI().getPath());
            String te = exchange.getRequestHeaders().getFirst("Transfer-Encoding");
            String cl = exchange.getRequestHeaders().getFirst("Content-Length");
            if (te != null || cl == null || Integer.parseInt(cl) <= 0) {
                exchange.sendResponseHeaders(412, -1);
                exchange.close();
                return;
            }
            byte[] resp = "{\"access_token\":\"tok-123\",\"expires_in\":7200}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });
        server.createContext("/cgi-bin/message/subscribe/send", exchange -> {
            observedPaths.add(exchange.getRequestURI().getPath());
            String te = exchange.getRequestHeaders().getFirst("Transfer-Encoding");
            String cl = exchange.getRequestHeaders().getFirst("Content-Length");
            if (te != null || cl == null || Integer.parseInt(cl) <= 0) {
                exchange.sendResponseHeaders(412, -1);
                exchange.close();
                return;
            }
            byte[] resp = "{\"errcode\":0,\"errmsg\":\"ok\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            exchange.getResponseBody().write(resp);
            exchange.close();
        });
        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            WechatSubscribeClient realClient = new WechatSubscribeClient(
                    "wx-test-app", "wx-test-secret", "formal", baseUrl, json
            );
            WechatSubscribeClient.SendResult res = realClient.sendSubscribeMessage(
                    "openid-1",
                    ReminderService.DEFAULT_DAILY_TEMPLATE_ID,
                    "pages/ledger/index",
                    Map.of("thing3", "今天还没记账哦", "thing4", "花10秒补一笔", "time1", "2026年12月24日 20:00")
            );
            assertThat(res.success()).isTrue();
            assertThat(res.errCode()).isZero();
            assertThat(observedPaths).containsExactly("/cgi-bin/stable_token", "/cgi-bin/message/subscribe/send");
        } finally {
            server.stop(0);
        }
    }
}
