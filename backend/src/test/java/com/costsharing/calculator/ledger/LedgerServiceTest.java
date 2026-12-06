package com.costsharing.calculator.ledger;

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
}
