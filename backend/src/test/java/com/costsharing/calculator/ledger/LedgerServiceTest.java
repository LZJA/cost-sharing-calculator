package com.costsharing.calculator.ledger;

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

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:ledgertest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=year,month",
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
class LedgerServiceTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean WechatIdentity wechat;

    String userA;
    String userB;

    @BeforeEach
    void setup() throws Exception {
        when(wechat.exchange(anyString())).thenAnswer(i -> "openid-" + i.getArgument(0));
        String suffix = UUID.randomUUID().toString();
        userA = login("ledger-a-" + suffix);
        userB = login("ledger-b-" + suffix);
    }

    private String login(String code) throws Exception {
        String body = mvc.perform(post("/auth/login")
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).path("data").path("token").asText();
    }

    @Test
    void personalLedgerSupportsBatchCreateCalendarSummaryStatsAndSplitLinkingWithAccountIsolation() throws Exception {
        String payload = """
                {
                  "entries": [
                    {
                      "type": "EXPENSE",
                      "amount": 280.00,
                      "categoryKey": "dining",
                      "title": "和朋友吃火锅",
                      "note": "海底捞",
                      "entryDate": "2026-12-03",
                      "paymentMethod": "微信支付",
                      "sourceType": "VOICE",
                      "rawInput": "昨天吃火锅280"
                    },
                    {
                      "type": "EXPENSE",
                      "amount": 45.50,
                      "categoryKey": "transport",
                      "title": "打车回家",
                      "entryDate": "2026-12-03",
                      "paymentMethod": "支付宝",
                      "sourceType": "VOICE"
                    },
                    {
                      "type": "INCOME",
                      "amount": 1000.00,
                      "categoryKey": "reimburse",
                      "title": "差旅报销",
                      "entryDate": "2026-12-05",
                      "paymentMethod": "银行卡",
                      "sourceType": "TEXT"
                    }
                  ]
                }
                """;

        String createdBody = mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andReturn().getResponse().getContentAsString();

        JsonNode created = json.readTree(createdBody).path("data");
        long firstId = created.get(0).path("id").asLong();

        // 按年月查询，包含日历每日汇总
        mvc.perform(get("/ledger/entries")
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(325.5))
                .andExpect(jsonPath("$.data.totalIncome").value(1000.0))
                .andExpect(jsonPath("$.data.balance").value(674.5))
                .andExpect(jsonPath("$.data.dailySummaries.length()").value(2))
                .andExpect(jsonPath("$.data.entries.length()").value(3));

        // 账号隔离：userB 看不到 userA 的账本，也无法删改
        mvc.perform(get("/ledger/entries")
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries.length()").value(0));

        mvc.perform(delete("/ledger/entries/" + firstId).header("Authorization", userB))
                .andExpect(status().isNotFound());

        // 按单日筛选
        mvc.perform(get("/ledger/entries")
                        .param("year", "2026")
                        .param("month", "12")
                        .param("date", "2026-12-03")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries.length()").value(2));

        // 月度与年度统计
        mvc.perform(get("/ledger/statistics")
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.periodType").value("MONTH"))
                .andExpect(jsonPath("$.data.totalExpense").value(325.5))
                .andExpect(jsonPath("$.data.expenseCategories[0].categoryKey").value("dining"))
                .andExpect(jsonPath("$.data.trend.length()").value(31));

        mvc.perform(get("/ledger/statistics")
                        .param("year", "2026")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.periodType").value("YEAR"))
                .andExpect(jsonPath("$.data.trend.length()").value(12));

        // 关联分账账单
        String linkPayload = """
                {
                  "entryIds": [%d],
                  "billId": 99,
                  "calculatorId": 12,
                  "calculatorName": "周末聚餐分账"
                }
                """.formatted(firstId);
        mvc.perform(post("/ledger/entries/link-bill")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(linkPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].linkedBillId").value(99))
                .andExpect(jsonPath("$.data[0].linkedCalculatorName").value("周末聚餐分账"));

        // 删除条目
        mvc.perform(delete("/ledger/entries/" + firstId).header("Authorization", userA))
                .andExpect(status().isOk());
    }
}
