package com.costsharing.calculator.ledger;

import com.costsharing.calculator.analytics.AnalyticsExcludedAccount;
import com.costsharing.calculator.analytics.AnalyticsExcludedAccountRepository;
import com.costsharing.calculator.auth.Account;
import com.costsharing.calculator.auth.AccountRepository;
import com.costsharing.calculator.auth.WechatIdentity;
import com.costsharing.calculator.entity.Calculator;
import com.costsharing.calculator.formula.DefaultConfigs;
import com.costsharing.calculator.repository.CalculatorRepository;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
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
    @Autowired LedgerEntryRepository entryRepository;
    @Autowired CalculatorRepository calculatorRepository;
    @Autowired AccountRepository accountRepository;
    @Autowired AnalyticsExcludedAccountRepository excludedAccountRepository;
    @MockBean WechatIdentity wechat;

    String userA;
    String userB;
    String userC;
    long accountA;
    long accountB;
    long accountC;

    @BeforeEach
    void setup() throws Exception {
        when(wechat.exchange(anyString())).thenAnswer(i -> "openid-" + i.getArgument(0));
        String suffix = UUID.randomUUID().toString();
        JsonNode a = loginInfo("ledger-a-" + suffix);
        JsonNode b = loginInfo("ledger-b-" + suffix);
        JsonNode c = loginInfo("ledger-c-" + suffix);
        userA = "Bearer " + a.path("token").asText();
        userB = "Bearer " + b.path("token").asText();
        userC = "Bearer " + c.path("token").asText();
        accountA = a.path("account").path("id").asLong();
        accountB = b.path("account").path("id").asLong();
        accountC = c.path("account").path("id").asLong();

        rename(userA, "小李");
        rename(userB, "小红");
        rename(userC, "小王");
    }

    private JsonNode loginInfo(String code) throws Exception {
        String body = mvc.perform(post("/auth/login")
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).path("data");
    }

    private void rename(String authHeader, String displayName) throws Exception {
        mvc.perform(put("/auth/me")
                        .header("Authorization", authHeader)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("displayName", displayName))))
                .andExpect(status().isOk());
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

    @Test
    void legacyEntriesWithNullBookIdAreAutoMigratedIntoPersonalBook() throws Exception {
        LedgerEntry legacy = new LedgerEntry();
        legacy.setAccountId(accountA);
        legacy.setBookId(null);
        legacy.setType("EXPENSE");
        legacy.setAmount(new BigDecimal("88.50"));
        legacy.setCategoryKey("dining");
        legacy.setCategoryName("餐饮");
        legacy.setCategoryEmoji("🍜");
        legacy.setTitle("老数据拉面");
        legacy.setEntryDate(LocalDate.of(2026, 12, 2));
        legacy.setYear(2026);
        legacy.setMonth(12);
        legacy.setPaymentMethod("微信支付");
        legacy.setSourceType("MANUAL");
        entryRepository.saveAndFlush(legacy);

        mvc.perform(get("/ledger/entries")
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.personal").value(true))
                .andExpect(jsonPath("$.data.totalExpense").value(88.5))
                .andExpect(jsonPath("$.data.entries.length()").value(1))
                .andExpect(jsonPath("$.data.entries[0].title").value("老数据拉面"))
                .andExpect(jsonPath("$.data.entries[0].bookId").isNumber())
                .andExpect(jsonPath("$.data.entries[0].recorderName").value("小李"))
                .andExpect(jsonPath("$.data.entries[0].canEdit").value(true));
    }

    @Test
    void sharedBookFullWorkflowSupportsInvitesPermissionsMemberFilterStatsLeaveRemoveAndDefaultCalculator() throws Exception {
        // 准备一个归属 userA 的默认分账计算器
        Calculator calc = new Calculator();
        calc.setName("两人生活分账");
        calc.setDescription("月度共同花销");
        calc.setAvatar("💑");
        calc.setOwnerId(accountA);
        calc.setConfig(DefaultConfigs.gezi());
        calc = calculatorRepository.saveAndFlush(calc);

        // 1. 列出账本，默认只有个人账本；个人账本不允许生成邀请或解散
        String listBody = mvc.perform(get("/ledger/books").header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].personal").value(true))
                .andReturn().getResponse().getContentAsString();
        long personalBookId = json.readTree(listBody).path("data").get(0).path("id").asLong();

        mvc.perform(post("/ledger/books/" + personalBookId + "/invitations").header("Authorization", userA))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/ledger/books/" + personalBookId).header("Authorization", userA))
                .andExpect(status().isBadRequest());

        // 2. 新建共享账本并关联默认计算器
        String createBookBody = mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "name", "两人小家",
                                "icon", "💑",
                                "defaultCalculatorId", calc.getId()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("两人小家"))
                .andExpect(jsonPath("$.data.personal").value(false))
                .andExpect(jsonPath("$.data.currentRole").value("OWNER"))
                .andExpect(jsonPath("$.data.defaultCalculatorId").value(calc.getId()))
                .andExpect(jsonPath("$.data.defaultCalculatorName").value("两人生活分账"))
                .andReturn().getResponse().getContentAsString();
        long sharedBookId = json.readTree(createBookBody).path("data").path("id").asLong();

        // 非成员不能访问共享账本
        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userB))
                .andExpect(status().isNotFound());

        // 3. OWNER 生成两份邀请，userB 预览并接受第一份；第一份单次消费后 userC 不可复用
        String inv1Body = mvc.perform(post("/ledger/books/" + sharedBookId + "/invitations")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token1 = json.readTree(inv1Body).path("data").path("token").asText();

        String inv2Body = mvc.perform(post("/ledger/books/" + sharedBookId + "/invitations")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token2 = json.readTree(inv2Body).path("data").path("token").asText();

        mvc.perform(get("/ledger/invitations/" + token1).header("Authorization", userB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookName").value("两人小家"))
                .andExpect(jsonPath("$.data.ownerName").value("小李"))
                .andExpect(jsonPath("$.data.alreadyJoined").value(false));

        mvc.perform(post("/ledger/invitations/" + token1 + "/accept").header("Authorization", userB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookId").value(sharedBookId));

        // 已被消费的 token1 对 userC 返回 410，但对已加入的 userB 幂等可读
        mvc.perform(get("/ledger/invitations/" + token1).header("Authorization", userC))
                .andExpect(status().isGone());
        mvc.perform(get("/ledger/invitations/" + token1).header("Authorization", userB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyJoined").value(true));

        // 4. OWNER 和 MEMBER 各自记账，校验记账人昵称与改删权限边界
        String entryABody = mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "entries", new Object[]{Map.of(
                                        "type", "EXPENSE",
                                        "amount", 300,
                                        "categoryKey", "grocery",
                                        "title", "山姆采购",
                                        "entryDate", "2026-12-04",
                                        "paymentMethod", "微信支付"
                                )}
                        ))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long entryAId = json.readTree(entryABody).path("data").get(0).path("id").asLong();

        String entryBBody = mvc.perform(post("/ledger/entries")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "entries", new Object[]{Map.of(
                                        "type", "EXPENSE",
                                        "amount", 100,
                                        "categoryKey", "dining",
                                        "title", "周末晚餐",
                                        "entryDate", "2026-12-05",
                                        "paymentMethod", "支付宝"
                                )}
                        ))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long entryBId = json.readTree(entryBBody).path("data").get(0).path("id").asLong();

        // MEMBER 可以修改自己的记录，但不能修改或删除 OWNER 的记录（403）
        mvc.perform(put("/ledger/entries/" + entryBId)
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "type", "EXPENSE",
                                "amount", 120,
                                "categoryKey", "dining",
                                "title", "周末大餐",
                                "entryDate", "2026-12-05"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.amount").value(120.0));

        mvc.perform(put("/ledger/entries/" + entryAId)
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "type", "EXPENSE",
                                "amount", 1,
                                "categoryKey", "dining",
                                "title", "越权修改",
                                "entryDate", "2026-12-04"
                        ))))
                .andExpect(status().isForbidden());

        mvc.perform(delete("/ledger/entries/" + entryAId).header("Authorization", userB))
                .andExpect(status().isForbidden());

        // MEMBER 不能修改账本设置或生成邀请（403）
        mvc.perform(put("/ledger/books/" + sharedBookId)
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", "改名"))))
                .andExpect(status().isForbidden());
        mvc.perform(post("/ledger/books/" + sharedBookId + "/invitations").header("Authorization", userB))
                .andExpect(status().isForbidden());

        // 5. Phase 2: 按成员筛选 & 统计页成员支出对比
        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(420.0))
                .andExpect(jsonPath("$.data.memberStats.length()").value(2))
                .andExpect(jsonPath("$.data.entries[0].recorderName").value("小红"))
                .andExpect(jsonPath("$.data.entries[0].canEdit").value(true))
                .andExpect(jsonPath("$.data.entries[1].recorderName").value("小李"))
                .andExpect(jsonPath("$.data.entries[1].canEdit").value(false));

        // 仅筛选小李的记录
        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .param("memberId", String.valueOf(accountA))
                        .header("Authorization", userB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(300.0))
                .andExpect(jsonPath("$.data.entries.length()").value(1))
                .andExpect(jsonPath("$.data.memberStats.length()").value(2));

        // 统计接口返回成员支出占比（300 vs 120）
        mvc.perform(get("/ledger/statistics")
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.personal").value(false))
                .andExpect(jsonPath("$.data.defaultCalculatorName").value("两人生活分账"))
                .andExpect(jsonPath("$.data.memberStats.length()").value(2))
                .andExpect(jsonPath("$.data.memberStats[0].displayName").value("小李"))
                .andExpect(jsonPath("$.data.memberStats[0].expense").value(300.0))
                .andExpect(jsonPath("$.data.memberStats[0].expensePercentage").value(71.4))
                .andExpect(jsonPath("$.data.memberStats[1].displayName").value("小红"))
                .andExpect(jsonPath("$.data.memberStats[1].expense").value(120.0));

        // 6. 移除成员会保留其历史记账并作废全部未使用的旧邀请（token2 失效）
        mvc.perform(delete("/ledger/books/" + sharedBookId + "/members/" + accountB)
                        .header("Authorization", userA))
                .andExpect(status().isOk());

        // userB 失去访问权，token2 已被自动撤销
        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userB))
                .andExpect(status().isNotFound());
        mvc.perform(get("/ledger/invitations/" + token2).header("Authorization", userB))
                .andExpect(status().isGone());

        // 历史记录仍完整保留，统计中已移除成员标注为 FORMER
        mvc.perform(get("/ledger/statistics")
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(420.0))
                .andExpect(jsonPath("$.data.memberStats[1].role").value("FORMER"));

        // 7. 重新邀请 userC 加入，userC 主动退出；OWNER 不能退出但可以解散
        String inv3Body = mvc.perform(post("/ledger/books/" + sharedBookId + "/invitations")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token3 = json.readTree(inv3Body).path("data").path("token").asText();

        mvc.perform(post("/ledger/invitations/" + token3 + "/accept").header("Authorization", userC))
                .andExpect(status().isOk());
        mvc.perform(post("/ledger/books/" + sharedBookId + "/leave").header("Authorization", userC))
                .andExpect(status().isOk());
        mvc.perform(post("/ledger/books/" + sharedBookId + "/leave").header("Authorization", userA))
                .andExpect(status().isBadRequest());

        // OWNER 清除默认计算器并解散共享账本
        mvc.perform(put("/ledger/books/" + sharedBookId)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("clearDefaultCalculator", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.defaultCalculatorId").value(nullValue()));

        mvc.perform(delete("/ledger/books/" + sharedBookId).header("Authorization", userA))
                .andExpect(status().isOk());
    }

    @Test
    void budgetCustomCategoriesTemplatesAaSettlementAndCsvExportWorkEndToEnd() throws Exception {
        // 1. 创建共享账本并邀请 userB 加入
        String bookBody = mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", "合租生活"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long bookId = json.readTree(bookBody).path("data").path("id").asLong();

        String invBody = mvc.perform(post("/ledger/books/" + bookId + "/invitations")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String inviteToken = json.readTree(invBody).path("data").path("token").asText();
        mvc.perform(post("/ledger/invitations/" + inviteToken + "/accept").header("Authorization", userB))
                .andExpect(status().isOk());

        // 2. 自定义分类：新增「猫粮」并能正常入账与查询
        String catBody = mvc.perform(post("/ledger/categories/custom")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", bookId,
                                "type", "EXPENSE",
                                "name", "猫粮",
                                "iconName", "pet",
                                "color", "#9333ea",
                                "bgColor", "#f8f0ff"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("猫粮"))
                .andExpect(jsonPath("$.data.custom").value(true))
                .andReturn().getResponse().getContentAsString();
        String customKey = json.readTree(catBody).path("data").path("key").asText();

        mvc.perform(get("/ledger/categories").param("bookId", String.valueOf(bookId)).header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expense[?(@.key=='" + customKey + "')].name").value(hasItem("猫粮")));

        // 3. 记账：userA 垫付 620（含自定义分类猫粮 220 + 餐饮 400），userB 垫付 380
        String aEntries = """
                {
                  "bookId": %d,
                  "entries": [
                    {"type": "EXPENSE", "amount": 220, "categoryKey": "%s", "title": "皇家猫粮", "entryDate": "2026-12-03"},
                    {"type": "EXPENSE", "amount": 400, "categoryKey": "dining", "title": "周末聚餐", "entryDate": "2026-12-04"}
                  ]
                }
                """.formatted(bookId, customKey);
        mvc.perform(post("/ledger/entries").header("Authorization", userA).contentType("application/json").content(aEntries))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].categoryName").value("猫粮"));

        String bEntries = """
                {
                  "bookId": %d,
                  "entries": [
                    {"type": "EXPENSE", "amount": 380, "categoryKey": "grocery", "title": "山姆采购", "entryDate": "2026-12-05"}
                  ]
                }
                """.formatted(bookId);
        mvc.perform(post("/ledger/entries").header("Authorization", userB).contentType("application/json").content(bEntries))
                .andExpect(status().isOk());

        // 4. 设置月度总预算 1200 + 餐饮分类预算 350（总预算已用 1000=83.3% WARNING，餐饮 400/350 EXCEEDED）
        String budgetPayload = """
                {
                  "bookId": %d,
                  "monthlyBudget": 1200,
                  "categoryBudgets": [
                    {"categoryKey": "dining", "amount": 350}
                  ]
                }
                """.formatted(bookId);
        mvc.perform(put("/ledger/budgets").header("Authorization", userA).contentType("application/json").content(budgetPayload))
                .andExpect(status().isOk());

        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.budget.monthlyBudget").value(1200.0))
                .andExpect(jsonPath("$.data.budget.used").value(1000.0))
                .andExpect(jsonPath("$.data.budget.remaining").value(200.0))
                .andExpect(jsonPath("$.data.budget.status").value("WARNING"))
                .andExpect(jsonPath("$.data.budget.categoryProgress[0].status").value("EXCEEDED"));

        // 5. 固定周期账单模板：创建每月房租模板 -> 校验 pendingRecurringCount=1 -> 一键入账 -> pendingRecurringCount=0
        String tplBody = mvc.perform(post("/ledger/templates")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "name": "每月房租",
                                  "type": "EXPENSE",
                                  "amount": 2000,
                                  "categoryKey": "housing",
                                  "title": "12月房租",
                                  "paymentMethod": "银行卡",
                                  "recurring": true,
                                  "dayOfMonth": 1
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long tplId = json.readTree(tplBody).path("data").path("id").asLong();

        mvc.perform(get("/ledger/templates")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingRecurringCount").value(1));

        mvc.perform(post("/ledger/templates/apply")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {"bookId": %d, "templateIds": [%d], "entryDate": "2026-12-06"}
                                """.formatted(bookId, tplId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].entryDate").value("2026-12-01"));

        mvc.perform(get("/ledger/templates")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingRecurringCount").value(0));

        // 5b. 编辑固定周期模板：修改名称、金额、分类、每月入账日与备注
        mvc.perform(put("/ledger/templates/" + tplId)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "name": "每月房租与物业",
                                  "type": "EXPENSE",
                                  "amount": 2250.5,
                                  "categoryKey": "communication",
                                  "title": "每月房租与物业",
                                  "note": "含宽带与物业",
                                  "paymentMethod": "支付宝",
                                  "recurring": true,
                                  "dayOfMonth": 15
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("每月房租与物业"))
                .andExpect(jsonPath("$.data.amount").value(2250.5))
                .andExpect(jsonPath("$.data.categoryKey").value("communication"))
                .andExpect(jsonPath("$.data.dayOfMonth").value(15))
                .andExpect(jsonPath("$.data.paymentMethod").value("支付宝"))
                .andExpect(jsonPath("$.data.note").value("含宽带与物业"));

        // 6. 极简 AA 清算：总支出 3000（A=2620, B=380），人均 1500 -> B 转 A 1120 元；标记结清后持久化
        mvc.perform(get("/ledger/settlement")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(3000.0))
                .andExpect(jsonPath("$.data.perPersonAmount").value(1500.0))
                .andExpect(jsonPath("$.data.transfers.length()").value(1))
                .andExpect(jsonPath("$.data.transfers[0].fromName").value("小红"))
                .andExpect(jsonPath("$.data.transfers[0].toName").value("小李"))
                .andExpect(jsonPath("$.data.transfers[0].amount").value(1120.0))
                .andExpect(jsonPath("$.data.settled").value(false));

        mvc.perform(post("/ledger/settlement/mark")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {"bookId": %d, "year": 2026, "month": 12, "settled": true}
                                """.formatted(bookId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.settled").value(true))
                .andExpect(jsonPath("$.data.settledByName").value("小李"));

        // 7. CSV 与原生 Excel (.xlsx) 导出：包含自定义分类、账单明细与汇总双工作表
        mvc.perform(get("/ledger/entries/export")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(4))
                .andExpect(jsonPath("$.data.filename").value(containsString("2026-12.csv")))
                .andExpect(jsonPath("$.data.csvContent").value(containsString("皇家猫粮")))
                .andExpect(jsonPath("$.data.csvContent").value(containsString("猫粮")));

        String xlsxResp = mvc.perform(get("/ledger/entries/export-excel")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(4))
                .andExpect(jsonPath("$.data.filename").value(containsString("2026-12.xlsx")))
                .andExpect(jsonPath("$.data.base64Content").isNotEmpty())
                .andReturn().getResponse().getContentAsString();

        byte[] xlsxBytes = java.util.Base64.getDecoder()
                .decode(json.readTree(xlsxResp).path("data").path("base64Content").asText());
        java.util.Map<String, String> zipEntries = new java.util.HashMap<>();
        try (java.util.zip.ZipInputStream zis = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(xlsxBytes))) {
            java.util.zip.ZipEntry ze;
            while ((ze = zis.getNextEntry()) != null) {
                zipEntries.put(ze.getName(), new String(zis.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        org.junit.jupiter.api.Assertions.assertTrue(zipEntries.containsKey("xl/workbook.xml"));
        org.junit.jupiter.api.Assertions.assertTrue(zipEntries.containsKey("xl/worksheets/sheet1.xml"));
        org.junit.jupiter.api.Assertions.assertTrue(zipEntries.containsKey("xl/worksheets/sheet2.xml"));
        org.junit.jupiter.api.Assertions.assertTrue(zipEntries.get("xl/worksheets/sheet1.xml").contains("皇家猫粮"));
        org.junit.jupiter.api.Assertions.assertTrue(zipEntries.get("xl/worksheets/sheet2.xml").contains("猫粮"));
    }

    @Test
    void twoLevelCategoryStatisticsFilteringAndBudget() throws Exception {
        String token = userA;
        String booksResp = mvc.perform(get("/ledger/books").header("Authorization", token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long bookId = json.readTree(booksResp).path("data").get(0).path("id").asLong();

        // 1. 分类接口返回一级大类列表与二级归属信息
        mvc.perform(get("/ledger/categories").param("bookId", String.valueOf(bookId)).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expenseGroups[0].key").value("cat_food"))
                .andExpect(jsonPath("$.data.expenseGroups[0].name").value("餐饮"))
                .andExpect(jsonPath("$.data.expenseGroups.length()").value(11))
                .andExpect(jsonPath("$.data.expense[0].key").value("breakfast"))
                .andExpect(jsonPath("$.data.expense[0].parentKey").value("cat_food"));

        // 2. 在「餐饮」大类下创建自定义二级分类「下午茶」
        String customBody = mvc.perform(post("/ledger/categories/custom")
                        .header("Authorization", token)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "type": "EXPENSE",
                                  "name": "下午茶",
                                  "parentKey": "cat_food",
                                  "iconName": "flame",
                                  "color": "#ea580c",
                                  "bgColor": "#fff3e8"
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.parentKey").value("cat_food"))
                .andExpect(jsonPath("$.data.parentName").value("餐饮"))
                .andReturn().getResponse().getContentAsString();
        String customKey = json.readTree(customBody).path("data").path("key").asText();

        // 3. 批量记入 4 笔餐饮大类支出（三餐 200 + 买菜 100 + 奶茶 50 + 下午茶 50 = 400）与 1 笔日用品（100）
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", token)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    {"type": "EXPENSE", "amount": 200, "categoryKey": "dining", "title": "聚餐火锅", "entryDate": "2026-12-02"},
                                    {"type": "EXPENSE", "amount": 100, "categoryKey": "fresh_produce", "title": "买水果蔬菜", "entryDate": "2026-12-03"},
                                    {"type": "EXPENSE", "amount": 50, "categoryKey": "drink", "title": "喝奶茶", "entryDate": "2026-12-04"},
                                    {"type": "EXPENSE", "amount": 50, "categoryKey": "%s", "title": "下午茶点心", "entryDate": "2026-12-05"},
                                    {"type": "EXPENSE", "amount": 100, "categoryKey": "daily_goods", "title": "买抽纸洗衣液", "entryDate": "2026-12-06"}
                                  ]
                                }
                                """.formatted(bookId, customKey)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].parentCategoryKey").value("cat_food"))
                .andExpect(jsonPath("$.data[0].parentCategoryName").value("餐饮"));

        // 4. 给一级大类「餐饮(cat_food)」设预算 350，应按整个餐饮大类汇总 400 并触发 EXCEEDED
        mvc.perform(put("/ledger/budgets")
                        .header("Authorization", token)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "monthlyBudget": 1000,
                                  "categoryBudgets": [{"categoryKey": "cat_food", "amount": 350}]
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categoryProgress[0].categoryKey").value("cat_food"))
                .andExpect(jsonPath("$.data.categoryProgress[0].categoryName").value("餐饮"))
                .andExpect(jsonPath("$.data.categoryProgress[0].used").value(400.0))
                .andExpect(jsonPath("$.data.categoryProgress[0].status").value("EXCEEDED"));

        // 5. 按一级大类 cat_food 筛选流水应返回全部 4 笔餐饮账单；按二级 fresh_produce 仅返回 1 笔
        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .param("categoryKey", "cat_food")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries.length()").value(4));

        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .param("categoryKey", "fresh_produce")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries.length()").value(1));

        // 6. 月度与年度统计均返回按一级大类汇总的 expenseCategoryGroups 及二级 children 占比
        for (String monthParam : new String[]{"12", ""}) {
            var req = get("/ledger/statistics")
                    .param("bookId", String.valueOf(bookId))
                    .param("year", "2026")
                    .header("Authorization", token);
            if (!monthParam.isEmpty()) req = req.param("month", monthParam);
            mvc.perform(req)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.expenseCategoryGroups[0].groupKey").value("cat_food"))
                    .andExpect(jsonPath("$.data.expenseCategoryGroups[0].groupName").value("餐饮"))
                    .andExpect(jsonPath("$.data.expenseCategoryGroups[0].amount").value(400.0))
                    .andExpect(jsonPath("$.data.expenseCategoryGroups[0].count").value(4))
                    .andExpect(jsonPath("$.data.expenseCategoryGroups[0].percentage").value(80.0))
                    .andExpect(jsonPath("$.data.expenseCategoryGroups[0].children.length()").value(4))
                    .andExpect(jsonPath("$.data.expenseCategoryGroups[0].children[0].categoryKey").value("dining"))
                    .andExpect(jsonPath("$.data.expenseCategoryGroups[0].children[0].groupPercentage").value(50.0))
                    .andExpect(jsonPath("$.data.expenseCategoryGroups[0].children[1].categoryKey").value("fresh_produce"))
                    .andExpect(jsonPath("$.data.expenseCategoryGroups[0].children[1].groupPercentage").value(25.0))
                    .andExpect(jsonPath("$.data.expenseCategoryGroups[1].groupKey").value("cat_life"))
                    .andExpect(jsonPath("$.data.expenseCategoryGroups[1].amount").value(100.0))
                    .andExpect(jsonPath("$.data.expenseCategoryGroups[1].percentage").value(20.0));
        }
    }

    @Test
    void statisticsTopExpensesReturnsUpToTenSortedByAmountDesc() throws Exception {
        StringBuilder entriesJson = new StringBuilder();
        for (int i = 1; i <= 12; i++) {
            if (i > 1) entriesJson.append(",");
            entriesJson.append("""
                    {
                      "type": "EXPENSE",
                      "amount": %d.00,
                      "categoryKey": "dining",
                      "title": "消费%d",
                      "entryDate": "2026-12-%02d",
                      "sourceType": "MANUAL"
                    }
                    """.formatted(i * 10, i, i));
        }
        entriesJson.append("""
                ,{
                  "type": "INCOME",
                  "amount": 9999.00,
                  "categoryKey": "salary",
                  "title": "大额工资",
                  "entryDate": "2026-12-15",
                  "sourceType": "MANUAL"
                }
                """);

        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("{\"entries\":[" + entriesJson + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(13));

        for (String monthParam : new String[]{"12", ""}) {
            var req = get("/ledger/statistics")
                    .param("year", "2026")
                    .header("Authorization", userA);
            if (!monthParam.isEmpty()) req = req.param("month", monthParam);
            mvc.perform(req)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.topExpenses.length()").value(10))
                    .andExpect(jsonPath("$.data.topExpenses[0].title").value("消费12"))
                    .andExpect(jsonPath("$.data.topExpenses[0].amount").value(120.0))
                    .andExpect(jsonPath("$.data.topExpenses[9].title").value("消费3"))
                    .andExpect(jsonPath("$.data.topExpenses[9].amount").value(30.0));
        }
    }

    @Test
    void sharedBookStatisticsSupportsFilteringBySingleMemberForMonthYearAndExcel() throws Exception {
        // 创建共享账本并邀请 userB 加入
        String bookBody = mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "name": "两人生活账本",
                                  "icon": "home"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long bookId = json.readTree(bookBody).path("data").path("id").asLong();

        String inviteBody = mvc.perform(post("/ledger/books/" + bookId + "/invitations")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(inviteBody).path("data").path("token").asText();

        mvc.perform(post("/ledger/invitations/" + token + "/accept")
                        .header("Authorization", userB))
                .andExpect(status().isOk());

        // 设置整本账本的月度预算
        mvc.perform(put("/ledger/budgets")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "monthlyBudget": 2000
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        // userA(小李) 上月支出 200，本月支出 600
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    {"type":"EXPENSE","amount":200.00,"categoryKey":"dining","title":"小李上月聚餐","entryDate":"2026-11-10","sourceType":"MANUAL"},
                                    {"type":"EXPENSE","amount":600.00,"categoryKey":"dining","title":"小李买菜聚餐","entryDate":"2026-12-03","sourceType":"MANUAL"}
                                  ]
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        // userB(小红) 上月支出 100，本月支出 150 + 50 收入 500
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    {"type":"EXPENSE","amount":100.00,"categoryKey":"transport","title":"小红上月打车","entryDate":"2026-11-12","sourceType":"MANUAL"},
                                    {"type":"EXPENSE","amount":150.00,"categoryKey":"shopping","title":"小红买日用品","entryDate":"2026-12-04","sourceType":"MANUAL"},
                                    {"type":"EXPENSE","amount":50.00,"categoryKey":"transport","title":"小红打车","entryDate":"2026-12-05","sourceType":"MANUAL"},
                                    {"type":"INCOME","amount":500.00,"categoryKey":"reimburse","title":"小红报销","entryDate":"2026-12-06","sourceType":"MANUAL"}
                                  ]
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        // 1. 不传 memberId 时：返回整本账本汇总与月度预算
        mvc.perform(get("/ledger/statistics")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.selectedMemberId").value(nullValue()))
                .andExpect(jsonPath("$.data.totalExpense").value(800.0))
                .andExpect(jsonPath("$.data.memberStats.length()").value(2))
                .andExpect(jsonPath("$.data.budget.monthlyBudget").value(2000.0));

        // 2. 按月筛选小红 (accountB)：仅统计小红本人，同时保留全部 memberStats，且不误挂整本预算
        mvc.perform(get("/ledger/statistics")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .param("memberId", String.valueOf(accountB))
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.selectedMemberId").value(accountB))
                .andExpect(jsonPath("$.data.selectedMemberName").value("小红"))
                .andExpect(jsonPath("$.data.totalExpense").value(200.0))
                .andExpect(jsonPath("$.data.totalIncome").value(500.0))
                .andExpect(jsonPath("$.data.balance").value(300.0))
                .andExpect(jsonPath("$.data.entryCount").value(3))
                .andExpect(jsonPath("$.data.previousExpense").value(100.0))
                .andExpect(jsonPath("$.data.expenseChangePercent").value(100.0))
                .andExpect(jsonPath("$.data.topExpenses.length()").value(2))
                .andExpect(jsonPath("$.data.topExpenses[0].title").value("小红买日用品"))
                .andExpect(jsonPath("$.data.memberStats.length()").value(2))
                .andExpect(jsonPath("$.data.budget").value(nullValue()));

        // 3. 按年筛选小红 (accountB)：11月+12月合计支出 300，memberStats 保留全员
        mvc.perform(get("/ledger/statistics")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("memberId", String.valueOf(accountB))
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.periodType").value("YEAR"))
                .andExpect(jsonPath("$.data.selectedMemberId").value(accountB))
                .andExpect(jsonPath("$.data.selectedMemberName").value("小红"))
                .andExpect(jsonPath("$.data.totalExpense").value(300.0))
                .andExpect(jsonPath("$.data.totalIncome").value(500.0))
                .andExpect(jsonPath("$.data.entryCount").value(4))
                .andExpect(jsonPath("$.data.memberStats.length()").value(2));

        // 4. 导出小红单人月度 Excel
        mvc.perform(get("/ledger/entries/export-excel")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .param("memberId", String.valueOf(accountB))
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(3))
                .andExpect(jsonPath("$.data.filename").value(containsString("小红")));
    }

    @Test
    void customLevel1GroupAndLevel2SubcategoryWorkEndToEndAcrossCategoriesEntriesStatsAndDelete() throws Exception {
        // 1. 新增自定义一级大类「养车」
        String groupResp = mvc.perform(post("/ledger/categories/custom")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "type": "EXPENSE",
                                  "level": "GROUP",
                                  "name": "养车",
                                  "iconName": "car",
                                  "color": "#2563eb",
                                  "bgColor": "#edf4ff"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.level").value("GROUP"))
                .andExpect(jsonPath("$.data.key").value(startsWith("cat_custom_")))
                .andReturn().getResponse().getContentAsString();
        long groupId = json.readTree(groupResp).path("data").path("id").asLong();
        String groupKey = json.readTree(groupResp).path("data").path("key").asText();

        // 2. 在自定义一级大类「养车」下新增二级分类「精洗打蜡」
        String subResp = mvc.perform(post("/ledger/categories/custom")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "type": "EXPENSE",
                                  "level": "CATEGORY",
                                  "parentKey": "%s",
                                  "name": "精洗打蜡",
                                  "iconName": "car",
                                  "color": "#0891b2",
                                  "bgColor": "#eaf9fb"
                                }
                                """.formatted(groupKey)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.level").value("CATEGORY"))
                .andExpect(jsonPath("$.data.parentKey").value(groupKey))
                .andExpect(jsonPath("$.data.parentName").value("养车"))
                .andReturn().getResponse().getContentAsString();
        String subKey = json.readTree(subResp).path("data").path("key").asText();

        // 3. 分类列表返回自定义大类在 expenseGroups 中（且在「其他支出」之前），自定义子类在 expense 中
        mvc.perform(get("/ledger/categories").header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expenseGroups[?(@.key=='" + groupKey + "')].name").value(contains("养车")))
                .andExpect(jsonPath("$.data.expenseGroups[?(@.key=='" + groupKey + "')].custom").value(contains(true)))
                .andExpect(jsonPath("$.data.expense[?(@.key=='" + subKey + "')].parentKey").value(contains(groupKey)))
                .andExpect(jsonPath("$.data.expense[?(@.key=='" + groupKey + "')]").isEmpty());

        // 4. 分别直接按自定义一级大类和自定义二级子类各记一笔账
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "entries": [
                                    {"type":"EXPENSE","amount":300.00,"categoryKey":"%s","title":"年度保养","entryDate":"2026-12-03","sourceType":"MANUAL"},
                                    {"type":"EXPENSE","amount":50.00,"categoryKey":"%s","title":"精洗车辆","entryDate":"2026-12-04","sourceType":"MANUAL"}
                                  ]
                                }
                                """.formatted(groupKey, subKey)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].categoryKey").value(groupKey))
                .andExpect(jsonPath("$.data[0].parentCategoryKey").value(groupKey))
                .andExpect(jsonPath("$.data[1].categoryKey").value(subKey))
                .andExpect(jsonPath("$.data[1].parentCategoryKey").value(groupKey));

        // 5. 按自定义大类筛选流水 & 月度统计汇总均应归入「养车」合计 350
        mvc.perform(get("/ledger/entries")
                        .param("year", "2026")
                        .param("month", "12")
                        .param("categoryKey", groupKey)
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries.length()").value(2));

        mvc.perform(get("/ledger/statistics")
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expenseCategoryGroups[0].groupKey").value(groupKey))
                .andExpect(jsonPath("$.data.expenseCategoryGroups[0].groupName").value("养车"))
                .andExpect(jsonPath("$.data.expenseCategoryGroups[0].amount").value(350.0))
                .andExpect(jsonPath("$.data.expenseCategoryGroups[0].count").value(2));

        // 6. 删除自定义一级大类后，其下自定义子类自动安全归入「其他支出」
        mvc.perform(delete("/ledger/categories/custom/" + groupId).header("Authorization", userA))
                .andExpect(status().isOk());

        mvc.perform(get("/ledger/categories").header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expenseGroups[?(@.key=='" + groupKey + "')]").isEmpty())
                .andExpect(jsonPath("$.data.expense[?(@.key=='" + subKey + "')].parentKey").value(contains("cat_other_expense")));
    }

    @Test
    void sharedBookTemplatesAndRecurringRemindersAreIsolatedPerMember() throws Exception {
        // 创建共享账本并让 userB 加入
        String bookBody = mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "name": "合租共享账本",
                                  "icon": "home"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long bookId = json.readTree(bookBody).path("data").path("id").asLong();

        String inviteBody = mvc.perform(post("/ledger/books/" + bookId + "/invitations")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(inviteBody).path("data").path("token").asText();

        mvc.perform(post("/ledger/invitations/" + token + "/accept")
                        .header("Authorization", userB))
                .andExpect(status().isOk());

        // 1. userA 创建每月固定房租模板
        String tplABody = mvc.perform(post("/ledger/templates")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "name": "小李房租",
                                  "type": "EXPENSE",
                                  "amount": 3000.00,
                                  "categoryKey": "housing",
                                  "recurring": true,
                                  "dayOfMonth": 1
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long tplAId = json.readTree(tplABody).path("data").path("id").asLong();

        // userA 看到 1 条待入账固定模板；userB 完全隔离看不到且 pendingRecurringCount=0
        mvc.perform(get("/ledger/templates")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingRecurringCount").value(1))
                .andExpect(jsonPath("$.data.templates.length()").value(1));

        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingRecurringCount").value(1));

        mvc.perform(get("/ledger/templates")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingRecurringCount").value(0))
                .andExpect(jsonPath("$.data.templates.length()").value(0));

        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingRecurringCount").value(0));

        // 2. userB 无权修改、删除或误导入 userA 的模板
        mvc.perform(put("/ledger/templates/" + tplAId)
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "name": "篡改房租",
                                  "type": "EXPENSE",
                                  "amount": 1.00,
                                  "categoryKey": "housing",
                                  "recurring": true,
                                  "dayOfMonth": 1
                                }
                                """.formatted(bookId)))
                .andExpect(status().isForbidden());

        mvc.perform(delete("/ledger/templates/" + tplAId)
                        .header("Authorization", userB))
                .andExpect(status().isForbidden());

        mvc.perform(post("/ledger/templates/apply")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "templateIds": [%d],
                                  "entryDate": "2026-12-05"
                                }
                                """.formatted(bookId, tplAId)))
                .andExpect(status().isNotFound());

        // 3. userB 创建并一键入账自己的固定模板，记账人归属 accountB，不影响 userA 的待入账状态
        String tplBBody = mvc.perform(post("/ledger/templates")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "name": "小红地铁月卡",
                                  "type": "EXPENSE",
                                  "amount": 200.00,
                                  "categoryKey": "transport",
                                  "recurring": true,
                                  "dayOfMonth": 2
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long tplBId = json.readTree(tplBBody).path("data").path("id").asLong();

        mvc.perform(post("/ledger/templates/apply")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "templateIds": [%d],
                                  "entryDate": "2026-12-05"
                                }
                                """.formatted(bookId, tplBId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].accountId").value(accountB))
                .andExpect(jsonPath("$.data[0].title").value("小红地铁月卡"));

        // userB 已入账 pendingRecurringCount=0；userA 仍为 1
        mvc.perform(get("/ledger/templates")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingRecurringCount").value(0));

        mvc.perform(get("/ledger/templates")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingRecurringCount").value(1))
                .andExpect(jsonPath("$.data.templates.length()").value(1));
    }

    @Test
    void applySplitResultPreservesUpfrontAndWritesActualSharesPerBookMemberWithIdempotency() throws Exception {
        // 创建 A(小李) 与 B(小红) 的共享账本（C 小王不属于该账本）
        String bookBody = mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("{\"name\":\"温暖小窝\",\"icon\":\"💑\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long sharedBookId = json.readTree(bookBody).path("data").path("id").asLong();

        String inviteBody = mvc.perform(post("/ledger/books/" + sharedBookId + "/invitations")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(inviteBody).path("data").path("token").asText();
        mvc.perform(post("/ledger/invitations/" + token + "/accept").header("Authorization", userB))
                .andExpect(status().isOk());

        // 1. A 在共享账本垫付水费 100 + 电费 220 + 燃气费 80（合计 400）
        String createdBody = mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    {"type":"EXPENSE","amount":100.00,"categoryKey":"housing","title":"水费","entryDate":"2026-12-06","sourceType":"MANUAL"},
                                    {"type":"EXPENSE","amount":220.00,"categoryKey":"housing","title":"电费","entryDate":"2026-12-06","sourceType":"MANUAL"},
                                    {"type":"EXPENSE","amount":80.00,"categoryKey":"housing","title":"燃气费","entryDate":"2026-12-06","sourceType":"MANUAL"}
                                  ]
                                }
                                """.formatted(sharedBookId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode created = json.readTree(createdBody).path("data");
        long id1 = created.get(0).path("id").asLong();
        long id2 = created.get(1).path("id").asLong();
        long id3 = created.get(2).path("id").asLong();

        // 模拟保存分账账单时先关联了原 3 笔记录
        mvc.perform(post("/ledger/entries/link-bill")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "entryIds": [%d, %d, %d],
                                  "billId": 888,
                                  "calculatorId": 15,
                                  "calculatorName": "四人合租水电燃"
                                }
                                """.formatted(id1, id2, id3)))
                .andExpect(status().isOk());

        // 2. 越权校验：映射给不属于该账本的 accountC 应返回 403
        mvc.perform(post("/ledger/entries/apply-split-result")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "billId": 888,
                                  "calculatorId": 15,
                                  "calculatorName": "四人合租水电燃",
                                  "title": "12月水电燃分账",
                                  "categoryKey": "housing",
                                  "entryDate": "2026-12-06",
                                  "paymentMethod": "微信支付",
                                  "billTotalAmount": 400.00,
                                  "replaceSourceEntryIds": [%d, %d, %d],
                                  "allocations": [
                                    {"accountId": %d, "amount": 110.00, "sourceMemberNames": "外部成员"}
                                  ]
                                }
                                """.formatted(sharedBookId, id1, id2, id3, accountC)))
                .andExpect(status().isForbidden());

        // 3. 正确回写：原位将 A 的 3 笔消费（水费100+电费220+燃气80=400）按 4 人分账结果挂载账本成员 A=110、B=110（外部 E/F 180 不入账本）
        // 原始 3 笔明细、日期与分类 100% 保留，绝不物理删除原流水！
        mvc.perform(post("/ledger/entries/apply-split-result")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "billId": 888,
                                  "calculatorId": 15,
                                  "calculatorName": "四人合租水电燃",
                                  "title": "12月水电燃分账",
                                  "categoryKey": "housing",
                                  "entryDate": "2026-12-06",
                                  "paymentMethod": "微信支付",
                                  "billTotalAmount": 400.00,
                                  "replaceSourceEntryIds": [%d, %d, %d],
                                  "allocations": [
                                    {"accountId": %d, "amount": 110.00, "sourceMemberNames": "C"},
                                    {"accountId": %d, "amount": 110.00, "sourceMemberNames": "D"}
                                  ]
                                }
                                """.formatted(sharedBookId, id1, id2, id3, accountA, accountB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.replacedCount").value(3))
                .andExpect(jsonPath("$.data.updatedInPlaceCount").value(3))
                .andExpect(jsonPath("$.data.createdEntries.length()").value(0))
                .andExpect(jsonPath("$.data.updatedEntries.length()").value(3))
                .andExpect(jsonPath("$.data.updatedEntries[0].title").value("水费"))
                .andExpect(jsonPath("$.data.updatedEntries[0].amount").value(100.0))
                .andExpect(jsonPath("$.data.updatedEntries[0].effectiveAmount").value(55.0))
                .andExpect(jsonPath("$.data.updatedEntries[0].splitShares.length()").value(2))
                .andExpect(jsonPath("$.data.updatedEntries[0].linkedBillId").value(888));

        // 4. 校验共享账本保留了全部 3 条原始消费明细，且账本有效总支出降为 220，A 与 B 各实担 110（50%），同时保留 A 先行垫付 400
        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(220.0))
                .andExpect(jsonPath("$.data.entries.length()").value(3));

        mvc.perform(get("/ledger/statistics")
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(220.0))
                .andExpect(jsonPath("$.data.memberStats[0].expense").value(110.0))
                .andExpect(jsonPath("$.data.memberStats[0].paidExpense").value(400.0))
                .andExpect(jsonPath("$.data.memberStats[1].expense").value(110.0))
                .andExpect(jsonPath("$.data.memberStats[1].paidExpense").value(0.0));

        // 5. 防重复同步：再次将同一 billId=888 同步到同一账本应返回错误
        mvc.perform(post("/ledger/entries/apply-split-result")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "billId": 888,
                                  "title": "12月水电燃分账",
                                  "categoryKey": "housing",
                                  "entryDate": "2026-12-06",
                                  "allocations": [
                                    {"accountId": %d, "amount": 110.00}
                                  ]
                                }
                                """.formatted(sharedBookId, accountA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(not(200)))
                .andExpect(jsonPath("$.message").value(containsString("已同步")));

        // 6. 同一分账单仍可选择同步到另一个账本（如 A 的个人账本，不替换共享账本记录）
        mvc.perform(post("/ledger/entries/apply-split-result")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "billId": 888,
                                  "calculatorId": 15,
                                  "calculatorName": "四人合租水电燃",
                                  "title": "12月水电燃分账",
                                  "categoryKey": "housing",
                                  "entryDate": "2026-12-06",
                                  "allocations": [
                                    {"accountId": %d, "amount": 110.00, "sourceMemberNames": "C"}
                                  ]
                                }
                                """.formatted(accountA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.replacedCount").value(0))
                .andExpect(jsonPath("$.data.createdEntries.length()").value(1));
    }

    @Test
    void entriesAndDrilldownSupportServerPaginationAndFullYearQuery() throws Exception {
        String payload = """
                {
                  "entries": [
                    {"type": "EXPENSE", "amount": 50.00, "categoryKey": "dining", "title": "1月早餐", "entryDate": "2026-01-10"},
                    {"type": "EXPENSE", "amount": 80.00, "categoryKey": "drink", "title": "3月下午茶", "entryDate": "2026-03-15"},
                    {"type": "EXPENSE", "amount": 120.00, "categoryKey": "dining", "title": "12月聚餐1", "entryDate": "2026-12-01"},
                    {"type": "EXPENSE", "amount": 150.00, "categoryKey": "dining", "title": "12月聚餐2", "entryDate": "2026-12-02"},
                    {"type": "EXPENSE", "amount": 200.00, "categoryKey": "transport", "title": "12月高铁", "entryDate": "2026-12-03"}
                  ]
                }
                """;
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 1. 不传 page/pageSize 时保持完全向后兼容：返回当月全部 3 条记录
        mvc.perform(get("/ledger/entries")
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries.length()").value(3))
                .andExpect(jsonPath("$.data.totalEntries").value(3))
                .andExpect(jsonPath("$.data.hasMore").value(false));

        // 2. 传入 page/pageSize 时按页切片，同时仍返回整月汇总金额
        mvc.perform(get("/ledger/entries")
                        .param("year", "2026")
                        .param("month", "12")
                        .param("page", "1")
                        .param("pageSize", "2")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(470.0))
                .andExpect(jsonPath("$.data.totalEntries").value(3))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(2))
                .andExpect(jsonPath("$.data.hasMore").value(true))
                .andExpect(jsonPath("$.data.entries.length()").value(2));

        mvc.perform(get("/ledger/entries")
                        .param("year", "2026")
                        .param("month", "12")
                        .param("page", "2")
                        .param("pageSize", "2")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries.length()").value(1))
                .andExpect(jsonPath("$.data.hasMore").value(false));

        // 3. 年度下钻单接口：按一级大类 cat_food 一次查出全年 4 条餐饮消费并分页
        mvc.perform(get("/ledger/entries/drilldown")
                        .param("year", "2026")
                        .param("type", "EXPENSE")
                        .param("categoryKey", "cat_food")
                        .param("page", "1")
                        .param("pageSize", "2")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.totalCount").value(4))
                .andExpect(jsonPath("$.data.totalExpense").value(400.0))
                .andExpect(jsonPath("$.data.hasMore").value(true))
                .andExpect(jsonPath("$.data.entries.length()").value(2));

        mvc.perform(get("/ledger/entries/drilldown")
                        .param("year", "2026")
                        .param("type", "EXPENSE")
                        .param("categoryKey", "cat_food")
                        .param("page", "2")
                        .param("pageSize", "2")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries.length()").value(2))
                .andExpect(jsonPath("$.data.hasMore").value(false));
    }

    @Test
    void crossBookTransferSupportsCopyMoveTwoLayerDedupCustomCategorySyncAndSettledMonths() throws Exception {
        // 1. 获取 A 的个人账本，并创建两个共享账本（sharedA、sharedB），邀请 B 加入 sharedA
        String booksBody = mvc.perform(get("/ledger/books").header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long personalBookId = json.readTree(booksBody).path("data").get(0).path("id").asLong();

        long sharedBookA = json.readTree(mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {"name": "合租小家", "icon": "🏠"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        long sharedBookB = json.readTree(mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {"name": "厦门旅行", "icon": "✈️"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).path("data").path("id").asLong();

        String inviteToken = json.readTree(mvc.perform(post("/ledger/books/" + sharedBookA + "/invitations")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).path("data").path("token").asText();
        mvc.perform(post("/ledger/invitations/" + inviteToken + "/accept").header("Authorization", userB))
                .andExpect(status().isOk());

        // 2. 在 sharedBookA 创建自定义一级大类「养车」及自定义二级子类「精洗打蜡」
        String customGroupKey = json.readTree(mvc.perform(post("/ledger/categories/custom")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {"bookId": %d, "type": "EXPENSE", "level": "GROUP", "name": "养车", "iconName": "car", "color": "#2563eb", "bgColor": "#edf4ff"}
                                """.formatted(sharedBookA)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).path("data").path("key").asText();

        String customSubKey = json.readTree(mvc.perform(post("/ledger/categories/custom")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {"bookId": %d, "type": "EXPENSE", "level": "CATEGORY", "parentKey": "%s", "name": "精洗打蜡", "iconName": "sparkles", "color": "#2563eb", "bgColor": "#edf4ff"}
                                """.formatted(sharedBookA, customGroupKey)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).path("data").path("key").asText();

        // 3. A 在 sharedBookA 录入 2 笔，B 录入 1 笔
        JsonNode createdA = json.readTree(mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    {"type": "EXPENSE", "amount": 68.00, "categoryKey": "%s", "title": "周末洗车", "note": "小区门口", "entryDate": "2026-12-05", "rawInput": "私人语音原话"},
                                    {"type": "EXPENSE", "amount": 120.00, "categoryKey": "dining", "title": "烤肉聚餐", "entryDate": "2026-12-06"}
                                  ]
                                }
                                """.formatted(sharedBookA, customSubKey)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).path("data");
        long entryA1 = createdA.get(0).path("id").asLong();
        long entryA2 = createdA.get(1).path("id").asLong();

        long entryB1 = json.readTree(mvc.perform(post("/ledger/entries")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    {"type": "EXPENSE", "amount": 35.00, "categoryKey": "dining", "title": "小红买水果", "entryDate": "2026-12-06"}
                                  ]
                                }
                                """.formatted(sharedBookA)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString()).path("data").get(0).path("id").asLong();

        // 4. 在个人账本手录一条同日同金额相似记录（用于触发疑似重复）
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    {"type": "EXPENSE", "amount": 120.00, "categoryKey": "dining", "title": "烤肉聚餐AA", "entryDate": "2026-12-06"}
                                  ]
                                }
                                """.formatted(personalBookId)))
                .andExpect(status().isOk());

        // 5. 将 sharedBookA 12月标记为已结清（验证：已结清不拦截复制迁移，仅返回提示）
        mvc.perform(post("/ledger/settlement/mark")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {"bookId": %d, "year": 2026, "month": 12, "settled": true}
                                """.formatted(sharedBookA)))
                .andExpect(status().isOk());

        // 6. 预览 sharedBookA -> personalBook (COPY)：A1=READY(同步养车+洗车), A2=SUSPECTED_DUPLICATE, B1=BLOCKED
        mvc.perform(post("/ledger/entries/transfer/preview")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "sourceBookId": %d,
                                  "targetBookId": %d,
                                  "mode": "COPY",
                                  "entryIds": [%d, %d, %d]
                                }
                                """.formatted(sharedBookA, personalBookId, entryA1, entryA2, entryB1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.readyCount").value(1))
                .andExpect(jsonPath("$.data.suspectedDuplicateCount").value(1))
                .andExpect(jsonPath("$.data.blockedCount").value(1))
                .andExpect(jsonPath("$.data.syncCategoryNames", containsInAnyOrder("养车", "精洗打蜡")));

        // 7. 执行 sharedBookA -> personalBook (COPY，不强制导疑似重复)：仅导入 A1 且自动在个人账本创建「养车」「洗车」
        mvc.perform(post("/ledger/entries/transfer/execute")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "sourceBookId": %d,
                                  "targetBookId": %d,
                                  "mode": "COPY",
                                  "entryIds": [%d, %d, %d]
                                }
                                """.formatted(sharedBookA, personalBookId, entryA1, entryA2, entryB1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.copiedCount").value(1))
                .andExpect(jsonPath("$.data.skippedSuspectedCount").value(1))
                .andExpect(jsonPath("$.data.blockedCount").value(1))
                .andExpect(jsonPath("$.data.syncedCategoryCount").value(2));

        // 验证个人账本已自动拥有自定义分类「精洗打蜡」与一级大类「养车」
        mvc.perform(get("/ledger/categories")
                        .param("bookId", String.valueOf(personalBookId))
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expense[*].name", hasItem("精洗打蜡")))
                .andExpect(jsonPath("$.data.expenseGroups[*].name", hasItem("养车")));

        // 8. 再次执行相同 COPY：A1 命中血缘强去重自动跳过；A2 通过 forceEntryIds 强制导入成功
        mvc.perform(post("/ledger/entries/transfer/execute")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "sourceBookId": %d,
                                  "targetBookId": %d,
                                  "mode": "COPY",
                                  "entryIds": [%d, %d],
                                  "forceEntryIds": [%d]
                                }
                                """.formatted(sharedBookA, personalBookId, entryA1, entryA2, entryA2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.copiedCount").value(1))
                .andExpect(jsonPath("$.data.skippedExactCount").value(1));

        // 9. 反向从个人账本把刚导入的副本导回 sharedBookA：命中血缘强去重，全部自动跳过，绝不重复！
        JsonNode personalEntries = json.readTree(mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(personalBookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8)).path("data").path("entries");
        long copiedA1InPersonal = -1L;
        for (JsonNode n : personalEntries) {
            if ("周末洗车".equals(n.path("title").asText())) {
                copiedA1InPersonal = n.path("id").asLong();
            }
        }
        mvc.perform(post("/ledger/entries/transfer/preview")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "sourceBookId": %d,
                                  "targetBookId": %d,
                                  "mode": "COPY",
                                  "entryIds": [%d]
                                }
                                """.formatted(personalBookId, sharedBookA, copiedA1InPersonal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.exactDuplicateCount").value(1))
                .andExpect(jsonPath("$.data.readyCount").value(0));

        // 10. MOVE 模式遇到目标已存在重复时：不删除原账本记录（保护数据不丢失）
        mvc.perform(post("/ledger/entries/transfer/execute")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "sourceBookId": %d,
                                  "targetBookId": %d,
                                  "mode": "MOVE",
                                  "entryIds": [%d]
                                }
                                """.formatted(personalBookId, sharedBookA, copiedA1InPersonal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.movedCount").value(0))
                .andExpect(jsonPath("$.data.skippedExactCount").value(1));

        // 11. sharedBookA -> sharedBookB (MOVE)：无重复则原子移出 A、写入 B，且隐私保护清空 rawInput
        mvc.perform(post("/ledger/entries/transfer/execute")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "sourceBookId": %d,
                                  "targetBookId": %d,
                                  "mode": "MOVE",
                                  "entryIds": [%d],
                                  "includeNote": false
                                }
                                """.formatted(sharedBookA, sharedBookB, entryA1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.movedCount").value(1))
                .andExpect(jsonPath("$.data.syncedCategoryCount").value(2));

        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(sharedBookB))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries.length()").value(1))
                .andExpect(jsonPath("$.data.entries[0].title").value("周末洗车"))
                .andExpect(jsonPath("$.data.entries[0].categoryName").value("精洗打蜡"))
                .andExpect(jsonPath("$.data.entries[0].note").value(nullValue()))
                .andExpect(jsonPath("$.data.entries[0].rawInput").value(nullValue()));
    }

    @Test
    void batchDeleteRespectsPermissionsInSharedBook() throws Exception {
        // 创建共享账本并邀请 userB 加入
        String bookBody = mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("{\"name\": \"批量删除测试账本\", \"icon\": \"home\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long bookId = json.readTree(bookBody).path("data").path("id").asLong();

        String inviteBody = mvc.perform(post("/ledger/books/" + bookId + "/invitations")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String inviteToken = json.readTree(inviteBody).path("data").path("token").asText();
        mvc.perform(post("/ledger/invitations/" + inviteToken + "/accept")
                        .header("Authorization", userB))
                .andExpect(status().isOk());

        // userA 记 2 笔，userB 记 2 笔
        String aEntriesBody = mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    {"type":"EXPENSE","amount":30.00,"categoryKey":"dining","title":"A午饭","entryDate":"2026-12-01"},
                                    {"type":"EXPENSE","amount":40.00,"categoryKey":"drink","title":"A奶茶","entryDate":"2026-12-02"}
                                  ]
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long a1 = json.readTree(aEntriesBody).path("data").get(0).path("id").asLong();
        long a2 = json.readTree(aEntriesBody).path("data").get(1).path("id").asLong();

        String bEntriesBody = mvc.perform(post("/ledger/entries")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    {"type":"EXPENSE","amount":15.00,"categoryKey":"transport","title":"B打车","entryDate":"2026-12-03"},
                                    {"type":"EXPENSE","amount":25.00,"categoryKey":"fresh_produce","title":"B买菜","entryDate":"2026-12-04"}
                                  ]
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long b1 = json.readTree(bEntriesBody).path("data").get(0).path("id").asLong();
        long b2 = json.readTree(bEntriesBody).path("data").get(1).path("id").asLong();

        // 1. 普通成员 userB 尝试只批量删 userA 的记录 -> 403
        mvc.perform(post("/ledger/entries/batch-delete")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content("{\"entryIds\": [" + a1 + "]}"))
                .andExpect(status().isForbidden());

        // 2. 普通成员 userB 混选自己 b1 与 userA 的 a1 -> 删除 b1，跳过 a1
        mvc.perform(post("/ledger/entries/batch-delete")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content("{\"entryIds\": [" + a1 + ", " + b1 + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deletedCount").value(1))
                .andExpect(jsonPath("$.data.skippedNoPermissionCount").value(1));

        // 3. 账本创建者 userA 批量删除剩余全部记录（含 userB 的 b2）-> 全部删除成功
        mvc.perform(post("/ledger/entries/batch-delete")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("{\"entryIds\": [" + a1 + ", " + a2 + ", " + b2 + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deletedCount").value(3))
                .andExpect(jsonPath("$.data.skippedNoPermissionCount").value(0));

        // 4. 校验该月流水已清空
        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries.length()").value(0));
    }

    @Test
    void applySplitResultWithoutBillIdWritesToLedgerDirectly() throws Exception {
        String personalBody = mvc.perform(get("/ledger/books").header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long personalBookId = json.readTree(personalBody).path("data").get(0).path("id").asLong();

        mvc.perform(post("/ledger/entries/apply-split-result")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "calculatorName": "临时聚餐分账",
                                  "title": "周末火锅分账",
                                  "categoryKey": "dining",
                                  "entryDate": "2026-12-15",
                                  "paymentMethod": "微信支付",
                                  "billTotalAmount": 240.00,
                                  "allocations": [
                                    { "accountId": %d, "amount": 80.00, "sourceMemberNames": "小李" }
                                  ]
                                }
                                """.formatted(personalBookId, accountA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.createdEntries.length()").value(1))
                .andExpect(jsonPath("$.data.createdEntries[0].amount").value(80.0))
                .andExpect(jsonPath("$.data.createdEntries[0].linkedBillId").value(nullValue()));
    }

    @Test
    void coupleProportionalInPlaceSplitPreservesCategoriesDailyTrendsAndCopiesMyBorneSharesToPersonalBook() throws Exception {
        // 1. 创建情侣共享账本「两人小家」，A(小李=月薪8千) 与 B(小红=月薪2万) 共记
        String bookBody = mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("{\"name\":\"两人小家\",\"icon\":\"💑\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long coupleBookId = json.readTree(bookBody).path("data").path("id").asLong();

        String inviteBody = mvc.perform(post("/ledger/books/" + coupleBookId + "/invitations")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(inviteBody).path("data").path("token").asText();
        mvc.perform(post("/ledger/invitations/" + token + "/accept").header("Authorization", userB))
                .andExpect(status().isOk());

        // 2. A 在不同日期垫付买菜 1100 + 餐费 1300 + 打车 380 = 2780；B 垫付房租 2400 + 水电 280 + 打车 140 = 2820（合计 5600）
        String aCreated = mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    {"type":"EXPENSE","amount":1100.00,"categoryKey":"fresh_produce","title":"周末买菜生鲜","entryDate":"2026-11-08"},
                                    {"type":"EXPENSE","amount":1300.00,"categoryKey":"dining","title":"纪念日火锅日料","entryDate":"2026-11-16"},
                                    {"type":"EXPENSE","amount":380.00,"categoryKey":"transport","title":"日常打车A","entryDate":"2026-11-22"}
                                  ]
                                }
                                """.formatted(coupleBookId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String bCreated = mvc.perform(post("/ledger/entries")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    {"type":"EXPENSE","amount":2400.00,"categoryKey":"housing","title":"11月房租","entryDate":"2026-11-01"},
                                    {"type":"EXPENSE","amount":280.00,"categoryKey":"utilities","title":"11月水电费","entryDate":"2026-11-05"},
                                    {"type":"EXPENSE","amount":140.00,"categoryKey":"transport","title":"加班打车B","entryDate":"2026-11-25"}
                                  ]
                                }
                                """.formatted(coupleBookId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode aList = json.readTree(aCreated).path("data");
        JsonNode bList = json.readTree(bCreated).path("data");
        long e1 = aList.get(0).path("id").asLong();
        long e2 = aList.get(1).path("id").asLong();
        long e3 = aList.get(2).path("id").asLong();
        long e4 = bList.get(0).path("id").asLong();
        long e5 = bList.get(1).path("id").asLong();
        long e6 = bList.get(2).path("id").asLong();

        // 3. 由同伴 B（非账本创建者）发起按 2:5 比例分账原位回写（A 实担 1600，B 实担 4000）
        mvc.perform(post("/ledger/entries/apply-split-result")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "billId": 9901,
                                  "calculatorId": 21,
                                  "calculatorName": "同居生活费",
                                  "title": "11月同居分账",
                                  "categoryKey": "housing",
                                  "entryDate": "2026-11-30",
                                  "billTotalAmount": 5600.00,
                                  "replaceSourceEntryIds": [%d, %d, %d, %d, %d, %d],
                                  "allocations": [
                                    {"accountId": %d, "amount": 1600.00, "sourceMemberNames": "小李"},
                                    {"accountId": %d, "amount": 4000.00, "sourceMemberNames": "小红"}
                                  ]
                                }
                                """.formatted(coupleBookId, e1, e2, e3, e4, e5, e6, accountA, accountB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.updatedInPlaceCount").value(6));

        // 4. 全员统计验证：6 笔明细、真实分类占比（住房/餐饮/交通）与多日趋势 100% 保留，成员对比按实担 4000(71.4%) vs 1600(28.6%)
        mvc.perform(get("/ledger/statistics")
                        .param("bookId", String.valueOf(coupleBookId))
                        .param("year", "2026")
                        .param("month", "11")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(5600.0))
                .andExpect(jsonPath("$.data.entryCount").value(6))
                .andExpect(jsonPath("$.data.expenseCategories.length()").value(5))
                .andExpect(jsonPath("$.data.memberStats[0].accountId").value(accountB))
                .andExpect(jsonPath("$.data.memberStats[0].expense").value(4000.0))
                .andExpect(jsonPath("$.data.memberStats[0].paidExpense").value(2820.0))
                .andExpect(jsonPath("$.data.memberStats[0].netSettlement").value(-1180.0))
                .andExpect(jsonPath("$.data.memberStats[1].accountId").value(accountA))
                .andExpect(jsonPath("$.data.memberStats[1].expense").value(1600.0))
                .andExpect(jsonPath("$.data.memberStats[1].paidExpense").value(2780.0))
                .andExpect(jsonPath("$.data.memberStats[1].netSettlement").value(1180.0));

        // 5. 单人筛选双视角验证：查看 A 的实担（6 笔共 1600） vs 查看 A 的本人垫付（3 笔共 2780）
        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(coupleBookId))
                        .param("year", "2026")
                        .param("month", "11")
                        .param("memberId", String.valueOf(accountA))
                        .param("memberView", "BORNE")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(1600.0))
                .andExpect(jsonPath("$.data.entries.length()").value(6));

        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(coupleBookId))
                        .param("year", "2026")
                        .param("month", "11")
                        .param("memberId", String.valueOf(accountA))
                        .param("memberView", "PAID")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(2780.0))
                .andExpect(jsonPath("$.data.entries.length()").value(3));

        // 6. 月度结算验证：自动对齐分账后的 4000 / 1600 实担，给出 B -> A 转账 1180.00
        mvc.perform(get("/ledger/settlement")
                        .param("bookId", String.valueOf(coupleBookId))
                        .param("year", "2026")
                        .param("month", "11")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.transfers.length()").value(1))
                .andExpect(jsonPath("$.data.transfers[0].fromAccountId").value(accountB))
                .andExpect(jsonPath("$.data.transfers[0].toAccountId").value(accountA))
                .andExpect(jsonPath("$.data.transfers[0].amount").value(1180.0));

        // 7. 在共享账本「全部成员」下勾选全部 6 笔（含同伴 B 刷卡付的房租/水电/打车），一键复制转入 A 的个人账本
        String booksResp = mvc.perform(get("/ledger/books").header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long personalBookA = 0;
        for (JsonNode b : json.readTree(booksResp).path("data")) {
            if (b.path("personal").asBoolean()) {
                personalBookA = b.path("id").asLong();
                break;
            }
        }

        String transferReq = """
                {
                  "sourceBookId": %d,
                  "targetBookId": %d,
                  "mode": "COPY",
                  "entryIds": [%d, %d, %d, %d, %d, %d]
                }
                """.formatted(coupleBookId, personalBookA, e1, e2, e3, e4, e5, e6);

        mvc.perform(post("/ledger/entries/transfer/preview")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(transferReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readyCount").value(6))
                .andExpect(jsonPath("$.data.blockedCount").value(0))
                .andExpect(jsonPath("$.data.readyExpense").value(1600.0));

        mvc.perform(post("/ledger/entries/transfer/execute")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(transferReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.copiedCount").value(6));

        // 个人账本精确落入 6 笔带原日期、原分类的实担流水，合计正好 1600.00！
        mvc.perform(get("/ledger/statistics")
                        .param("bookId", String.valueOf(personalBookA))
                        .param("year", "2026")
                        .param("month", "11")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(1600.0))
                .andExpect(jsonPath("$.data.entryCount").value(6))
                .andExpect(jsonPath("$.data.expenseCategories.length()").value(5));

        // 即使本月还有一笔跳过的支出，结算差额仍只来自前面已确认的六笔。
        mvc.perform(post("/ledger/entries").header("Authorization", userA)
                        .contentType("application/json").content("""
                                {"bookId":%d,"entries":[{"type":"EXPENSE","amount":90.00,"categoryKey":"dining",
                                "title":"暂不分账","entryDate":"2026-11-26"}]}
                                """.formatted(coupleBookId)))
                .andExpect(status().isOk());
        mvc.perform(get("/ledger/settlement").header("Authorization", userA)
                        .param("bookId", String.valueOf(coupleBookId)).param("year", "2026").param("month", "11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasSplitShares").value(true))
                .andExpect(jsonPath("$.data.totalExpense").value(5690.0))
                .andExpect(jsonPath("$.data.transfers[0].amount").value(1180.0));

        mvc.perform(post("/ledger/entries/transfer/preview").header("Authorization", userA)
                        .contentType("application/json").content(transferReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.exactDuplicateCount").value(6))
                .andExpect(jsonPath("$.data.readyCount").value(0));
    }

    @Test
    void perFeeSharesPreserveCentsAndSkipUnmappedFeesInPersonalBook() throws Exception {
        String created = mvc.perform(post("/ledger/books").header("Authorization", userA)
                        .contentType("application/json").content("{\"name\":\"周末聚餐\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long bookId = json.readTree(created).path("data").path("id").asLong();
        String records = mvc.perform(post("/ledger/entries").header("Authorization", userA)
                        .contentType("application/json").content("""
                                {"bookId":%d,"entries":[
                                  {"type":"EXPENSE","amount":15.01,"categoryKey":"dining","title":"午餐","entryDate":"2026-11-01"},
                                  {"type":"EXPENSE","amount":15.01,"categoryKey":"dining","title":"晚餐","entryDate":"2026-11-02"},
                                  {"type":"EXPENSE","amount":25.00,"categoryKey":"dining","title":"酒水","entryDate":"2026-11-02"}
                                ]}
                                """.formatted(bookId)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode rows = json.readTree(records).path("data");
        long a = rows.get(0).path("id").asLong(), b = rows.get(1).path("id").asLong(), c = rows.get(2).path("id").asLong();
        mvc.perform(post("/ledger/entries/apply-split-result").header("Authorization", userA)
                        .contentType("application/json").content("""
                                {"title":"本周实担","billTotalAmount":55.02,"preserveDetailsInTarget":true,
                                 "replaceSourceEntryIds":[%d,%d,%d],"entryFeeKeys":{"%d":"food","%d":"food","%d":"drink"},
                                 "feeMemberAmounts":{"food":{"%d":15.01},"drink":{}},
                                 "allocations":[{"accountId":%d,"amount":15.01}]}
                                """.formatted(a,b,c,a,b,c,accountA,accountA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.createdEntries.length()").value(2))
                .andExpect(jsonPath("$.data.createdEntries[0].title").value("午餐"))
                .andExpect(jsonPath("$.data.createdEntries[0].amount").value(7.51))
                .andExpect(jsonPath("$.data.createdEntries[1].title").value("晚餐"))
                .andExpect(jsonPath("$.data.createdEntries[1].amount").value(7.50));
    }

    @Test
    void statisticsSupportsSamePeriodComparisonForInProgressAndFullComparisonForCompleted() throws Exception {
        java.time.LocalDate today = java.time.LocalDate.now(LedgerSupport.CHINA_ZONE);
        java.time.YearMonth currentYm = java.time.YearMonth.from(today);
        java.time.YearMonth prevYm = currentYm.minusMonths(1);
        java.time.YearMonth completedYm = currentYm.minusMonths(2);
        java.time.YearMonth completedPrevYm = currentYm.minusMonths(3);

        String created = mvc.perform(post("/ledger/books").header("Authorization", userA)
                        .contentType("application/json").content("{\"name\":\"同期测试账本\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long bookId = json.readTree(created).path("data").path("id").asLong();

        boolean hasLatePrevDay = today.getDayOfMonth() < prevYm.lengthOfMonth();
        String latePrevEntry = hasLatePrevDay
                ? ",{\"type\":\"EXPENSE\",\"amount\":500.00,\"categoryKey\":\"shopping\",\"title\":\"上月末大额\",\"entryDate\":\""
                  + prevYm.atEndOfMonth() + "\"}"
                : "";

        mvc.perform(post("/ledger/entries").header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    {"type":"EXPENSE","amount":150.00,"categoryKey":"dining","title":"本月1号午餐","entryDate":"%s"},
                                    {"type":"EXPENSE","amount":100.00,"categoryKey":"dining","title":"上月1号午餐","entryDate":"%s"}%s,
                                    {"type":"EXPENSE","amount":200.00,"categoryKey":"dining","title":"历史月消费","entryDate":"%s"},
                                    {"type":"EXPENSE","amount":400.00,"categoryKey":"dining","title":"更早历史月消费","entryDate":"%s"}
                                  ]
                                }
                                """.formatted(
                                bookId,
                                currentYm.atDay(1),
                                prevYm.atDay(1),
                                latePrevEntry,
                                completedYm.atDay(10),
                                completedPrevYm.atDay(10))))
                .andExpect(status().isOk());

        // 1. 当月进行中：samePeriodCompared = true，previousSamePeriodExpense 仅统计上月 1 日~今日
        mvc.perform(get("/ledger/statistics")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", String.valueOf(currentYm.getYear()))
                        .param("month", String.valueOf(currentYm.getMonthValue()))
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.samePeriodCompared").value(true))
                .andExpect(jsonPath("$.data.previousExpense").value(hasLatePrevDay ? 600.0 : 100.0))
                .andExpect(jsonPath("$.data.previousSamePeriodExpense").value(100.0))
                .andExpect(jsonPath("$.data.samePeriodChangePercent").value(50.0));

        // 2. 已完结历史月：samePeriodCompared = false，按整月对比
        mvc.perform(get("/ledger/statistics")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", String.valueOf(completedYm.getYear()))
                        .param("month", String.valueOf(completedYm.getMonthValue()))
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.samePeriodCompared").value(false))
                .andExpect(jsonPath("$.data.previousExpense").value(400.0))
                .andExpect(jsonPath("$.data.previousSamePeriodExpense").value(400.0))
                .andExpect(jsonPath("$.data.expenseChangePercent").value(-50.0))
                .andExpect(jsonPath("$.data.samePeriodChangePercent").value(-50.0));
    }

    @Test
    void userAndBookAvatarsSyncAcrossBooksInviteStatsAndEntryCount() throws Exception {
        String userAvatar = "cloud://prod-env/user-avatars/u1.jpg";
        String bookAvatar = "cloud://prod-env/book-avatars/b1.jpg";
        String updatedBookAvatar = "cloud://prod-env/book-avatars/b2.jpg";

        mvc.perform(put("/auth/me/avatar")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("{\"avatar\":\"" + userAvatar + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatar").value(userAvatar));

        String createdBookRaw = mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "name": "两人小窝",
                                  "icon": "💑",
                                  "avatar": "cloud://prod-env/book-avatars/b1.jpg"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatar").value(bookAvatar))
                .andExpect(jsonPath("$.data.members[0].avatar").value(userAvatar))
                .andReturn().getResponse().getContentAsString();
        long bookId = json.readTree(createdBookRaw).path("data").path("id").asLong();

        // 邀请预览包含账本自定义头像
        String inviteRaw = mvc.perform(post("/ledger/books/" + bookId + "/invitations")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String inviteToken = json.readTree(inviteRaw).path("data").path("token").asText();
        mvc.perform(get("/ledger/invitations/" + inviteToken)
                        .header("Authorization", userB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookAvatar").value(bookAvatar));

        // 记一笔并验证统计成员头像与 /auth/me 累计记账笔数
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    { "type": "EXPENSE", "amount": 58.00, "title": "买菜", "categoryKey": "dining", "entryDate": "2026-03-10" }
                                  ]
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        mvc.perform(get("/auth/me").header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ledgerEntryCount").value(1))
                .andExpect(jsonPath("$.data.ledgerDaysCount").value(1));

        // 同一天再记一笔不增加天数，另一天记一笔天数 +1
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    { "type": "EXPENSE", "amount": 18.00, "title": "咖啡", "categoryKey": "dining", "entryDate": "2026-03-10" },
                                    { "type": "EXPENSE", "amount": 26.00, "title": "午饭", "categoryKey": "dining", "entryDate": "2026-03-12" }
                                  ]
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        mvc.perform(get("/auth/me").header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.ledgerEntryCount").value(3))
                .andExpect(jsonPath("$.data.ledgerDaysCount").value(2));

        mvc.perform(get("/ledger/statistics")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "3")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberStats[0].avatar").value(userAvatar));

        // 更换与清除账本头像
        mvc.perform(put("/ledger/books/" + bookId)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("{\"avatar\":\"" + updatedBookAvatar + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatar").value(updatedBookAvatar));

        mvc.perform(put("/ledger/books/" + bookId)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("{\"clearAvatar\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatar").doesNotExist());
    }

    @Test
    void overviewAggregatesPeriodsCategoriesAndDualTrackBudget() throws Exception {
        String bookRaw = mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("{\"name\":\"小家庭\",\"icon\":\"💑\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long bookId = json.readTree(bookRaw).path("data").path("id").asLong();

        String invRaw = mvc.perform(post("/ledger/books/" + bookId + "/invitations")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(invRaw).path("data").path("token").asText();
        mvc.perform(post("/ledger/invitations/" + token + "/accept").header("Authorization", userB))
                .andExpect(status().isOk());

        // A 记餐饮 120 + 工资 8500；B 记交通 80
        mvc.perform(post("/ledger/entries").header("Authorization", userA).contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    { "type": "EXPENSE", "amount": 120.00, "title": "聚餐", "categoryKey": "dining", "entryDate": "2026-04-05" },
                                    { "type": "INCOME", "amount": 8500.00, "title": "工资", "categoryKey": "salary", "entryDate": "2026-04-05" }
                                  ]
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk());
        mvc.perform(post("/ledger/entries").header("Authorization", userB).contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    { "type": "EXPENSE", "amount": 80.00, "title": "打车", "categoryKey": "taxi", "entryDate": "2026-04-06" }
                                  ]
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        // 保存整本预算 2000 + A 的个人预算 500
        mvc.perform(put("/ledger/budgets").header("Authorization", userA).contentType("application/json")
                        .content("{\"bookId\":" + bookId + ",\"monthlyBudget\":2000,\"personalMonthlyBudget\":500,\"scope\":\"BOTH\"}"))
                .andExpect(status().isOk());

        // B 只保存自己的个人预算 300，不影响整本预算 2000 也不影响 A 的 500
        mvc.perform(put("/ledger/budgets").header("Authorization", userB).contentType("application/json")
                        .content("{\"bookId\":" + bookId + ",\"personalMonthlyBudget\":300,\"scope\":\"PERSONAL\"}"))
                .andExpect(status().isOk());

        mvc.perform(get("/ledger/overview")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "4")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.monthSummary.expense").value(200.0))
                .andExpect(jsonPath("$.data.monthSummary.income").value(8500.0))
                .andExpect(jsonPath("$.data.yearSummary.expense").value(200.0))
                .andExpect(jsonPath("$.data.budget.monthlyBudget").value(2000.0))
                .andExpect(jsonPath("$.data.budget.used").value(200.0))
                .andExpect(jsonPath("$.data.budget.personalBudget.monthlyBudget").value(500.0))
                .andExpect(jsonPath("$.data.budget.personalBudget.used").value(120.0));

        mvc.perform(get("/ledger/overview")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "4")
                        .header("Authorization", userB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.budget.monthlyBudget").value(2000.0))
                .andExpect(jsonPath("$.data.budget.personalBudget.monthlyBudget").value(300.0))
                .andExpect(jsonPath("$.data.budget.personalBudget.used").value(80.0));

        // 额外验证多账本预算汇总（bookBudgets 包含个人账本 + 共享账本，各算各的互不串账）
        String booksJson = mvc.perform(get("/ledger/books").header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long personalBookId = json.readTree(booksJson).path("data").get(0).path("id").asLong();

        mvc.perform(post("/ledger/entries").header("Authorization", userA).contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    { "type": "EXPENSE", "amount": 45.50, "title": "咖啡", "categoryKey": "dining", "entryDate": "2026-04-07" }
                                  ]
                                }
                                """.formatted(personalBookId)))
                .andExpect(status().isOk());
        mvc.perform(put("/ledger/budgets").header("Authorization", userA).contentType("application/json")
                        .content("{\"bookId\":" + personalBookId + ",\"monthlyBudget\":1000,\"scope\":\"BOOK\"}"))
                .andExpect(status().isOk());

        mvc.perform(get("/ledger/overview")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "4")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookBudgets.length()").value(2))
                .andExpect(jsonPath("$.data.bookBudgets[0].personal").value(true))
                .andExpect(jsonPath("$.data.bookBudgets[0].budget.monthlyBudget").value(1000.0))
                .andExpect(jsonPath("$.data.bookBudgets[0].budget.used").value(45.5))
                .andExpect(jsonPath("$.data.bookBudgets[0].monthSummary.expense").value(45.5))
                .andExpect(jsonPath("$.data.bookBudgets[1].bookId").value(bookId))
                .andExpect(jsonPath("$.data.bookBudgets[1].personal").value(false))
                .andExpect(jsonPath("$.data.bookBudgets[1].budget.monthlyBudget").value(2000.0))
                .andExpect(jsonPath("$.data.bookBudgets[1].budget.used").value(200.0))
                .andExpect(jsonPath("$.data.bookBudgets[1].monthSummary.expense").value(200.0))
                .andExpect(jsonPath("$.data.bookBudgets[1].budget.personalBudget.monthlyBudget").value(500.0))
                .andExpect(jsonPath("$.data.bookBudgets[1].budget.personalBudget.used").value(120.0))
                .andExpect(jsonPath("$.data.daySummary.expense").isNumber())
                .andExpect(jsonPath("$.data.calculators").isArray());
    }

    @Test
    void drilldownSupportsAllTimePeriodForCategoryCards() throws Exception {
        String createdRaw = mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("{\"name\":\"分类明细测试\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long bookId = json.readTree(createdRaw).path("data").path("id").asLong();

        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    { "type": "EXPENSE", "amount": 50.00, "title": "去年晚餐", "categoryKey": "dining", "entryDate": "2025-11-12" },
                                    { "type": "EXPENSE", "amount": 30.00, "title": "今年1月早餐", "categoryKey": "dining", "entryDate": "2026-01-05" },
                                    { "type": "EXPENSE", "amount": 80.00, "title": "今年3月火锅", "categoryKey": "dining", "entryDate": "2026-03-18" },
                                    { "type": "EXPENSE", "amount": 99.00, "title": "买衣服", "categoryKey": "shopping", "entryDate": "2026-03-18" }
                                  ]
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        // 本月：仅返回 2026-03 饮食
        mvc.perform(get("/ledger/entries/drilldown")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "3")
                        .param("type", "EXPENSE")
                        .param("categoryKey", "dining")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.totalExpense").value(80.0));

        // 本年：返回 2026 全年饮食
        mvc.perform(get("/ledger/entries/drilldown")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("type", "EXPENSE")
                        .param("categoryKey", "dining")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.totalExpense").value(110.0));

        // 全部：跨年汇总全部饮食
        mvc.perform(get("/ledger/entries/drilldown")
                        .param("bookId", String.valueOf(bookId))
                        .param("allTime", "true")
                        .param("type", "EXPENSE")
                        .param("categoryKey", "dining")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(3))
                .andExpect(jsonPath("$.data.totalExpense").value(160.0));
    }

    @Test
    void entryExcludeFromBudgetAndExcludeFromSummaryRulesApplyConsistently() throws Exception {
        String created = mvc.perform(post("/ledger/books").header("Authorization", userA)
                        .contentType("application/json").content("{\"name\":\"不计入规则测试\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long bookId = json.readTree(created).path("data").path("id").asLong();

        mvc.perform(put("/ledger/budgets").header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {"bookId":%d,"monthlyBudget":1000}
                                """.formatted(bookId)))
                .andExpect(status().isOk());

        String entriesResp = mvc.perform(post("/ledger/entries").header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "bookId": %d,
                                  "entries": [
                                    {"type":"EXPENSE","amount":100.00,"categoryKey":"dining","title":"正常午饭","entryDate":"2026-08-05"},
                                    {"type":"EXPENSE","amount":500.00,"categoryKey":"shopping","title":"买大件","entryDate":"2026-08-06","excludeFromBudget":true},
                                    {"type":"EXPENSE","amount":300.00,"categoryKey":"dining","title":"帮朋友代付","entryDate":"2026-08-07","excludeFromSummary":true},
                                    {"type":"INCOME","amount":200.00,"categoryKey":"reimburse","title":"押金退回","entryDate":"2026-08-08","excludeFromSummary":true}
                                  ]
                                }
                                """.formatted(bookId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].excludeFromBudget").value(false))
                .andExpect(jsonPath("$.data[0].excludeFromSummary").value(false))
                .andExpect(jsonPath("$.data[1].excludeFromBudget").value(true))
                .andExpect(jsonPath("$.data[1].excludeFromSummary").value(false))
                .andExpect(jsonPath("$.data[2].excludeFromSummary").value(true))
                .andExpect(jsonPath("$.data[2].excludeFromBudget").value(true))
                .andExpect(jsonPath("$.data[3].excludeFromSummary").value(true))
                .andExpect(jsonPath("$.data[3].excludeFromBudget").value(false))
                .andReturn().getResponse().getContentAsString();

        long excludedSummaryId = json.readTree(entriesResp).path("data").get(2).path("id").asLong();

        // 1. 月账单：总支出=600(100+500)，总收入=0，预算已用=100(排除500与300)，列表仍保留4条
        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "8")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(600.0))
                .andExpect(jsonPath("$.data.totalIncome").value(0.0))
                .andExpect(jsonPath("$.data.budget.used").value(100.0))
                .andExpect(jsonPath("$.data.entries.length()").value(4));

        // 2. 统计页：仅统计未标记「不计入收支」的 2 笔支出（合计 600）
        mvc.perform(get("/ledger/statistics")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "8")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(600.0))
                .andExpect(jsonPath("$.data.totalIncome").value(0.0))
                .andExpect(jsonPath("$.data.entryCount").value(2))
                .andExpect(jsonPath("$.data.budget.used").value(100.0));

        // 3. 首页总览：月度汇总=600、预算已用=100、近期账单保留4条并带标识
        mvc.perform(get("/ledger/overview")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "8")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.monthSummary.expense").value(600.0))
                .andExpect(jsonPath("$.data.monthSummary.income").value(0.0))
                .andExpect(jsonPath("$.data.budget.used").value(100.0))
                .andExpect(jsonPath("$.data.recentEntries.length()").value(4));

        // 4. 共享结算：不计收支的 300 剔除，仅不计预算的 500 仍参与结算（600）
        mvc.perform(get("/ledger/settlement")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "8")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(600.0));

        // 5. 编辑取消「不计入收支」与「不计入预算」后立即恢复计入（总支出=900、预算已用=400）
        mvc.perform(put("/ledger/entries/" + excludedSummaryId).header("Authorization", userA)
                        .contentType("application/json")
                        .content("""
                                {
                                  "type":"EXPENSE","amount":300.00,"categoryKey":"dining",
                                  "title":"帮朋友代付","entryDate":"2026-08-07",
                                  "excludeFromSummary":false,"excludeFromBudget":false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.excludeFromSummary").value(false))
                .andExpect(jsonPath("$.data.excludeFromBudget").value(false));

        mvc.perform(get("/ledger/entries")
                        .param("bookId", String.valueOf(bookId))
                        .param("year", "2026")
                        .param("month", "8")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(900.0))
                .andExpect(jsonPath("$.data.budget.used").value(400.0));
    }

    @Test
    void createSharedBookBlocksSandboxBotsAndAllowsRealWeChatRelease() throws Exception {
        String payload = json.writeValueAsString(Map.of("name", "情侣小家", "icon", "💑"));

        // 1. 体验版/审核沙箱(trial)、开发版(develop) 直接拒绝
        mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .header("X-Client-Env-Version", "trial")
                        .header("X-Client-Platform", "android")
                        .header("X-Client-Scene", "1001")
                        .header("X-Client-Host", "wechat")
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isForbidden());

        mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .header("X-Client-Env-Version", "develop")
                        .header("X-Client-Platform", "ios")
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isForbidden());

        // 2. 开发者工具(devtools)、微信爬虫(1129)、单页沙箱(1154)、非微信宿主 均拒绝
        mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .header("X-Client-Env-Version", "release")
                        .header("X-Client-Platform", "devtools")
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isForbidden());

        mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .header("X-Client-Env-Version", "release")
                        .header("X-Client-Platform", "ios")
                        .header("X-Client-Scene", "1129")
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isForbidden());

        mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .header("X-Client-Env-Version", "release")
                        .header("X-Client-Platform", "ios")
                        .header("X-Client-Scene", "1154")
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isForbidden());

        mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .header("X-Client-Env-Version", "release")
                        .header("X-Client-Platform", "android")
                        .header("X-Client-Host", "wxwork")
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isForbidden());

        // 3. 真实微信正式版客户端正常创建成功
        String createdBody = mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .header("X-Client-Env-Version", "release")
                        .header("X-Client-Platform", "ios")
                        .header("X-Client-Scene", "1001")
                        .header("X-Client-Host", "wechat")
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("情侣小家"))
                .andExpect(jsonPath("$.data.personal").value(false))
                .andReturn().getResponse().getContentAsString();
        long createdBookId = json.readTree(createdBody).path("data").path("id").asLong();

        // 3.1 共享账本生成邀请链接同样拦截体验沙箱/开发者工具，并放行真实微信正式版
        mvc.perform(post("/ledger/books/{id}/invitations", createdBookId)
                        .header("Authorization", userA)
                        .header("X-Client-Env-Version", "trial")
                        .header("X-Client-Platform", "android")
                        .header("X-Client-Scene", "1001")
                        .header("X-Client-Host", "wechat"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/ledger/books/{id}/invitations", createdBookId)
                        .header("Authorization", userA)
                        .header("X-Client-Env-Version", "release")
                        .header("X-Client-Platform", "devtools"))
                .andExpect(status().isForbidden());

        String inviteBody = mvc.perform(post("/ledger/books/{id}/invitations", createdBookId)
                        .header("Authorization", userA)
                        .header("X-Client-Env-Version", "release")
                        .header("X-Client-Platform", "ios")
                        .header("X-Client-Scene", "1001")
                        .header("X-Client-Host", "wechat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String inviteToken = json.readTree(inviteBody).path("data").path("token").asText();

        // 3.2 接受共享账本邀请同样拦截沙箱/开发者工具环境
        mvc.perform(post("/ledger/invitations/{token}/accept", inviteToken)
                        .header("Authorization", userB)
                        .header("X-Client-Env-Version", "trial")
                        .header("X-Client-Platform", "android")
                        .header("X-Client-Scene", "1001")
                        .header("X-Client-Host", "wechat"))
                .andExpect(status().isForbidden());

        // 4. 已在后台标记为机器人/排除账号的 userB 即使带上真实头也禁止新建共享账本
        excludedAccountRepository.save(new AnalyticsExcludedAccount(accountB, "review bot"));
        mvc.perform(post("/ledger/books")
                        .header("Authorization", userB)
                        .header("X-Client-Env-Version", "release")
                        .header("X-Client-Platform", "android")
                        .header("X-Client-Scene", "1001")
                        .header("X-Client-Host", "wechat")
                        .contentType("application/json")
                        .content(payload))
                .andExpect(status().isForbidden());

        // 5. 后台开启 theme_unlimited 的白名单账号在体验版(trial)/开发者工具(devtools)中可直接放行自测，且 /auth/me 返回 themeUnlimited=true
        Account whitelistedAccount = accountRepository.findById(accountA).orElseThrow();
        whitelistedAccount.setThemeUnlimited(true);
        accountRepository.save(whitelistedAccount);

        mvc.perform(get("/auth/me").header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.themeUnlimited").value(true));

        mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .header("X-Client-Env-Version", "trial")
                        .header("X-Client-Platform", "devtools")
                        .header("X-Client-Scene", "1001")
                        .header("X-Client-Host", "wechat")
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", "体验版自测账本", "icon", "💑"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("体验版自测账本"));

        mvc.perform(post("/ledger/books/{id}/invitations", createdBookId)
                        .header("Authorization", userA)
                        .header("X-Client-Env-Version", "trial")
                        .header("X-Client-Platform", "android"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty());
    }
}
