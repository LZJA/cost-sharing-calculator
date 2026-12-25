package com.costsharing.calculator.ledger;

import com.costsharing.calculator.ai.AiGateway;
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

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 记账本攒钱荷包端到端集成测试：
 * 1. 按记账本隔离 + 个人当月剩余可转结余跨荷包严格限额 + 撤销恢复额度；
 * 2. 记账支取原子扣款、防透支、编辑/删除/批量删/跨账本移出自动退回；
 * 3. 预算默认排除荷包支取、共享账本月度 AA 清算自动排除荷包支取；
 * 4. AI 文本/语音解析自动识别目标荷包。
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:wallettest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=year,month",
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
class LedgerWalletServiceTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean WechatIdentity wechat;
    @MockBean AiGateway aiGateway;

    String userA;
    String userB;
    long accountA;
    long accountB;
    long sharedBookId;
    long personalBookAId;

    @BeforeEach
    void setup() throws Exception {
        when(wechat.exchange(anyString())).thenAnswer(i -> "openid-" + i.getArgument(0));
        String suffix = UUID.randomUUID().toString();
        JsonNode a = loginInfo("wallet-a-" + suffix);
        JsonNode b = loginInfo("wallet-b-" + suffix);
        userA = "Bearer " + a.path("token").asText();
        userB = "Bearer " + b.path("token").asText();
        accountA = a.path("account").path("id").asLong();
        accountB = b.path("account").path("id").asLong();

        rename(userA, "李子");
        rename(userB, "鸽子");

        // 获取 A 的个人账本
        JsonNode booksA = json.readTree(mvc.perform(get("/ledger/books").header("Authorization", userA))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        personalBookAId = booksA.get(0).path("id").asLong();

        // A 创建共享账本并邀请 B 加入
        String createdBody = mvc.perform(post("/ledger/books")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", "温暖小窝", "icon", "💑"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        sharedBookId = json.readTree(createdBody).path("data").path("id").asLong();

        String inviteBody = mvc.perform(post("/ledger/books/" + sharedBookId + "/invitations")
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(inviteBody).path("data").path("token").asText();

        mvc.perform(post("/ledger/invitations/" + token + "/accept")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("displayName", "鸽子"))))
                .andExpect(status().isOk());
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

    private long createWallet(String authHeader, long bookId, String name, String icon, String color, Double target) throws Exception {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("bookId", bookId);
        body.put("name", name);
        body.put("icon", icon);
        body.put("color", color);
        if (target != null) body.put("targetAmount", target);
        String resp = mvc.perform(post("/ledger/wallets")
                        .header("Authorization", authHeader)
                        .contentType("application/json")
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(resp).path("data").path("id").asLong();
    }

    @Test
    void personalMonthlySurplusCapEnforcedPerMemberAndAcrossAllWalletsInBook() throws Exception {
        // 12月：A 收入 500、日常支出 300 => A 个人结余 200
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "entries", List.of(
                                        Map.of("type", "INCOME", "amount", 500, "categoryKey", "salary", "title", "A工资", "entryDate", "2026-12-01"),
                                        Map.of("type", "EXPENSE", "amount", 300, "categoryKey", "dining", "title", "A日常餐", "entryDate", "2026-12-02")
                                )
                        ))))
                .andExpect(status().isOk());

        // 12月：B 收入 600、日常支出 300 => B 个人结余 300
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "entries", List.of(
                                        Map.of("type", "INCOME", "amount", 600, "categoryKey", "salary", "title", "B工资", "entryDate", "2026-12-01"),
                                        Map.of("type", "EXPENSE", "amount", 300, "categoryKey", "dining", "title", "B日常餐", "entryDate", "2026-12-02")
                                )
                        ))))
                .andExpect(status().isOk());

        long dailyWalletId = createWallet(userA, sharedBookId, "日常存储荷包", "piggy-bank", "teal", 5000.0);
        long travelWalletId = createWallet(userA, sharedBookId, "旅游基金", "travel", "pink", 2000.0);

        // 查询本人可转结余：A=200，B=300
        mvc.perform(get("/ledger/wallets/surplus").header("Authorization", userA)
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026").param("month", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.availableSurplus").value(200.0));

        mvc.perform(get("/ledger/wallets/surplus").header("Authorization", userB)
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026").param("month", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.availableSurplus").value(300.0));

        // A 试图超转 250（企图动用 B 的结余）被拦截
        mvc.perform(post("/ledger/wallets/" + dailyWalletId + "/deposit")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 250, "sourceType", "MONTHLY_SURPLUS",
                                "sourceYear", 2026, "sourceMonth", 12, "txDate", "2026-12-05"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.message", containsString("剩余可转结余")));

        // A 从 12 月结余转 100 到日常存储荷包
        String depResp = mvc.perform(post("/ledger/wallets/" + dailyWalletId + "/deposit")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 100, "sourceType", "MONTHLY_SURPLUS",
                                "sourceYear", 2026, "sourceMonth", 12, "txDate", "2026-12-05"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.wallet.balance").value(100.0))
                .andReturn().getResponse().getContentAsString();
        long aDailyTxId = json.readTree(depResp).path("data").path("transactions").get(0).path("id").asLong();

        // A 此时查询可转结余只剩 100（跨荷包共享本人月结余池，防重复转入）
        mvc.perform(get("/ledger/wallets/surplus").header("Authorization", userA)
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026").param("month", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alreadyTransferred").value(100.0))
                .andExpect(jsonPath("$.data.availableSurplus").value(100.0));

        // A 再向旅游基金转 150 被拒绝
        mvc.perform(post("/ledger/wallets/" + travelWalletId + "/deposit")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 150, "sourceType", "MONTHLY_SURPLUS",
                                "sourceYear", 2026, "sourceMonth", 12, "txDate", "2026-12-06"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500));

        // A 转剩余 100 到旅游基金成功；B 独立转 300 到旅游基金成功
        mvc.perform(post("/ledger/wallets/" + travelWalletId + "/deposit")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 100, "sourceType", "MONTHLY_SURPLUS",
                                "sourceYear", 2026, "sourceMonth", 12, "txDate", "2026-12-06"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(post("/ledger/wallets/" + travelWalletId + "/deposit")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 300, "sourceType", "MONTHLY_SURPLUS",
                                "sourceYear", 2026, "sourceMonth", 12, "txDate", "2026-12-07"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.wallet.balance").value(400.0))
                .andExpect(jsonPath("$.data.memberDeposits[0].displayName").value("鸽子"))
                .andExpect(jsonPath("$.data.memberDeposits[0].depositedAmount").value(300.0))
                .andExpect(jsonPath("$.data.memberDeposits[1].displayName").value("李子"))
                .andExpect(jsonPath("$.data.memberDeposits[1].depositedAmount").value(100.0));

        // A 撤销日常存储荷包的那笔 100 结余转入 => 12 月剩余可转结余立即恢复为 100
        mvc.perform(delete("/ledger/wallets/" + dailyWalletId + "/transactions/" + aDailyTxId)
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.wallet.balance").value(0.0));

        mvc.perform(get("/ledger/wallets/surplus").header("Authorization", userA)
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026").param("month", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.availableSurplus").value(100.0));
    }

    @Test
    void entryWalletExpenseSyncsBalanceBudgetAaSettlementAndTransferMove() throws Exception {
        long travelWalletId = createWallet(userA, sharedBookId, "旅游基金", "travel", "pink", 2000.0);

        // A 直接存入 400
        mvc.perform(post("/ledger/wallets/" + travelWalletId + "/deposit")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 400, "sourceType", "DIRECT", "txDate", "2026-12-01"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 设置月度预算 500
        mvc.perform(put("/ledger/budgets")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("bookId", sharedBookId, "monthlyBudget", 500))))
                .andExpect(status().isOk());

        // B 记一笔普通日常消费 100；A 记一笔从旅游基金支取的订酒店 200
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "entries", List.of(Map.of(
                                        "type", "EXPENSE", "amount", 100, "categoryKey", "dining",
                                        "title", "买菜", "entryDate", "2026-12-10"
                                ))
                        ))))
                .andExpect(status().isOk());

        String hotelResp = mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "entries", List.of(Map.of(
                                        "type", "EXPENSE", "amount", 200, "categoryKey", "travel",
                                        "title", "订酒店", "entryDate", "2026-12-12", "walletId", travelWalletId
                                ))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].walletId").value(travelWalletId))
                .andExpect(jsonPath("$.data[0].walletName").value("旅游基金"))
                .andReturn().getResponse().getContentAsString();
        long hotelEntryId = json.readTree(hotelResp).path("data").get(0).path("id").asLong();

        // 荷包余额变为 200；超额支取 250 被拦截
        mvc.perform(get("/ledger/wallets/" + travelWalletId).header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(200.0));

        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "entries", List.of(Map.of(
                                        "type", "EXPENSE", "amount", 250, "categoryKey", "travel",
                                        "title", "买机票", "entryDate", "2026-12-13", "walletId", travelWalletId
                                ))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.message", containsString("余额不足")));

        // 记账簿汇总：总支出含 200+100=300，但月度预算排除荷包支取 200 只计 100
        mvc.perform(get("/ledger/entries").header("Authorization", userA)
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026").param("month", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(300.0))
                .andExpect(jsonPath("$.data.budget.used").value(100.0))
                .andExpect(jsonPath("$.data.budget.walletExcludedExpense").value(200.0));

        // 共享月度 AA 清算：自动排除旅游基金支付的 200，只平 B 垫付的 100 => A 转给 B 50
        mvc.perform(get("/ledger/settlement").header("Authorization", userA)
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026").param("month", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(100.0))
                .andExpect(jsonPath("$.data.transfers", hasSize(1)))
                .andExpect(jsonPath("$.data.transfers[0].fromName").value("李子"))
                .andExpect(jsonPath("$.data.transfers[0].toName").value("鸽子"))
                .andExpect(jsonPath("$.data.transfers[0].amount").value(50.0));

        // 编辑订酒店金额 200 -> 260 => 荷包余额变为 140
        mvc.perform(put("/ledger/entries/" + hotelEntryId)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "type", "EXPENSE", "amount", 260, "categoryKey", "travel",
                                "title", "订酒店加早", "entryDate", "2026-12-12", "walletId", travelWalletId
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/ledger/wallets/" + travelWalletId).header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(140.0));

        // 跨账本 MOVE 到个人账本 => 自动解绑并退回原共享荷包余额至 400
        mvc.perform(post("/ledger/entries/transfer/execute")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "sourceBookId", sharedBookId,
                                "targetBookId", personalBookAId,
                                "mode", "MOVE",
                                "entryIds", List.of(hotelEntryId)
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.movedCount").value(1));

        mvc.perform(get("/ledger/wallets/" + travelWalletId).header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(400.0));
    }

    @Test
    void aiParserDetectsWalletFromNaturalLanguagePrompt() throws Exception {
        long travelWalletId = createWallet(userA, sharedBookId, "旅游基金", "travel", "pink", 3000.0);

        // 模拟 AI 仅返回基础支出草稿（未主动填 walletId），验证兜底识别器也能从原话精准匹配「旅游基金」
        when(aiGateway.chatJson(anyString(), anyString(), anyDouble(), anyInt())).thenReturn("""
                {
                  "action": "CREATE",
                  "summary": "已识别 1 笔支出",
                  "entries": [
                    {
                      "type": "EXPENSE",
                      "amount": 200.00,
                      "categoryKey": "travel",
                      "title": "订酒店",
                      "note": "",
                      "entryDate": "2026-12-19",
                      "paymentMethod": "微信支付",
                      "walletId": null
                    }
                  ]
                }
                """);

        mvc.perform(post("/ai/ledger/parse")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "text", "从旅游基金订酒店200",
                                "bookId", sharedBookId,
                                "referenceDate", "2026-12-19"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries[0].walletId").value(travelWalletId))
                .andExpect(jsonPath("$.data.entries[0].walletName").value("旅游基金"));
    }

    @Test
    void walletAndBookCoverBackgroundLifecycle() throws Exception {
        long travelWalletId = createWallet(userA, sharedBookId, "旅游基金", "travel", "pink", 3000.0);

        // 1. 荷包设置封面图 -> 停用 -> 清除
        mvc.perform(put("/ledger/wallets/" + travelWalletId)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "background", "cloud://prod-env/wallet-backgrounds/travel.jpg",
                                "enableBackground", true
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.background").value("cloud://prod-env/wallet-backgrounds/travel.jpg"))
                .andExpect(jsonPath("$.data.enableBackground").value(true));

        mvc.perform(put("/ledger/wallets/" + travelWalletId)
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("enableBackground", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.background").value("cloud://prod-env/wallet-backgrounds/travel.jpg"))
                .andExpect(jsonPath("$.data.enableBackground").value(false));

        mvc.perform(put("/ledger/wallets/" + travelWalletId)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("clearBackground", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.background").doesNotExist());

        // 2. 个人账本与共享账本设置/切换/清除封面图（非创建者禁止改共享账本封面）
        mvc.perform(put("/ledger/books/" + personalBookAId)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "background", "cloud://prod-env/book-backgrounds/personal.jpg",
                                "enableBackground", true
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.background").value("cloud://prod-env/book-backgrounds/personal.jpg"))
                .andExpect(jsonPath("$.data.enableBackground").value(true));

        mvc.perform(put("/ledger/books/" + sharedBookId)
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "background", "cloud://prod-env/book-backgrounds/hack.jpg"
                        ))))
                .andExpect(status().isForbidden());

        mvc.perform(put("/ledger/books/" + sharedBookId)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "background", "cloud://prod-env/book-backgrounds/shared.jpg",
                                "enableBackground", true
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.background").value("cloud://prod-env/book-backgrounds/shared.jpg"));

        mvc.perform(put("/ledger/books/" + sharedBookId)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("clearBackground", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.background").doesNotExist());
    }

    @Test
    void walletCategoriesSpendAggregationAndRetroactiveRecategorization() throws Exception {
        long travelWalletId = createWallet(userA, sharedBookId, "旅游荷包", "travel", "pink", 8000.0);

        // 存入 5000
        mvc.perform(post("/ledger/wallets/" + travelWalletId + "/deposit")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 5000, "sourceType", "DIRECT", "txDate", "2026-12-01"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 创建两个荷包分类：海南旅行、深圳旅行
        String hainanResp = mvc.perform(post("/ledger/wallets/" + travelWalletId + "/categories")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", "海南旅行", "icon", "travel", "color", "teal"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.name").value("海南旅行"))
                .andReturn().getResponse().getContentAsString();
        long hainanCatId = json.readTree(hainanResp).path("data").path("id").asLong();

        String shenzhenResp = mvc.perform(post("/ledger/wallets/" + travelWalletId + "/categories")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", "深圳旅行", "icon", "train", "color", "blue"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn().getResponse().getContentAsString();
        long shenzhenCatId = json.readTree(shenzhenResp).path("data").path("id").asLong();

        // 记一笔带荷包分类的支取（2000 -> 海南旅行）与一笔未分类支取（800）
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "entries", List.of(
                                        Map.of(
                                                "type", "EXPENSE", "amount", 2000, "categoryKey", "travel",
                                                "title", "三亚机票酒店", "entryDate", "2026-12-05",
                                                "walletId", travelWalletId, "walletCategoryId", hainanCatId
                                        ),
                                        Map.of(
                                                "type", "EXPENSE", "amount", 800, "categoryKey", "travel",
                                                "title", "深圳高铁住宿", "entryDate", "2026-12-08",
                                                "walletId", travelWalletId
                                        )
                                )
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].walletCategoryId").value(hainanCatId))
                .andExpect(jsonPath("$.data[0].walletCategoryName").value("海南旅行"));

        // 拉取荷包详情，找到那笔未分类交易并事后归类到「深圳旅行」
        String detailBody = mvc.perform(get("/ledger/wallets/" + travelWalletId)
                        .header("Authorization", userA)
                        .param("scope", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.uncategorizedSpent").value(800.0))
                .andExpect(jsonPath("$.data.categories[0].name").value("海南旅行"))
                .andExpect(jsonPath("$.data.categories[0].spentAmount").value(2000.0))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        JsonNode txs = json.readTree(detailBody).path("data").path("transactions");
        long uncategorizedTxId = -1;
        for (JsonNode tx : txs) {
            if ("深圳高铁住宿".equals(tx.path("title").asText())) {
                uncategorizedTxId = tx.path("id").asLong();
            }
        }
        org.junit.jupiter.api.Assertions.assertTrue(uncategorizedTxId > 0);

        mvc.perform(put("/ledger/wallets/" + travelWalletId + "/transactions/" + uncategorizedTxId + "/category")
                        .header("Authorization", userB)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("walletCategoryId", shenzhenCatId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.walletCategoryId").value(shenzhenCatId))
                .andExpect(jsonPath("$.data.walletCategoryName").value("深圳旅行"));

        // 按分类筛选明细，且月度记账流水已同步写回分类名
        mvc.perform(get("/ledger/wallets/" + travelWalletId)
                        .header("Authorization", userA)
                        .param("scope", "ALL")
                        .param("walletCategoryId", String.valueOf(shenzhenCatId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.uncategorizedSpent").value(0.0))
                .andExpect(jsonPath("$.data.transactions", hasSize(1)))
                .andExpect(jsonPath("$.data.transactions[0].title").value("深圳高铁住宿"))
                .andExpect(jsonPath("$.data.categories[1].spentAmount").value(800.0));

        // 重命名「海南旅行」->「三亚海岛游」，旧流水同步更新展示名
        mvc.perform(put("/ledger/wallets/" + travelWalletId + "/categories/" + hainanCatId)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", "三亚海岛游", "icon", "travel", "color", "teal"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("三亚海岛游"));

        mvc.perform(get("/ledger/entries")
                        .header("Authorization", userA)
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("year", "2026").param("month", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries[*].walletCategoryName", hasItems("三亚海岛游", "深圳旅行")));

        // 删除「深圳旅行」：不删交易、不改余额，对应支出自动归入未分类
        mvc.perform(delete("/ledger/wallets/" + travelWalletId + "/categories/" + shenzhenCatId)
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/ledger/wallets/" + travelWalletId)
                        .header("Authorization", userA)
                        .param("scope", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(2200.0))
                .andExpect(jsonPath("$.data.uncategorizedSpent").value(800.0))
                .andExpect(jsonPath("$.data.categories", hasSize(1)));
    }

    @Test
    void walletWishesIndependentDepositsAllocationAndCollectionWall() throws Exception {
        long travelWalletId = createWallet(userA, sharedBookId, "旅游荷包", "travel", "pink", null);

        // 先建一个分类「海南旅行」
        String catResp = mvc.perform(post("/ledger/wallets/" + travelWalletId + "/categories")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", "海南旅行", "icon", "travel", "color", "pink"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long hainanCatId = json.readTree(catResp).path("data").path("id").asLong();

        // 普通存入 2500（不指定任何心愿单）-> 荷包余额 2500，但两个新建心愿均为 0%，互不自动点亮
        mvc.perform(post("/ledger/wallets/" + travelWalletId + "/deposit")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 2500, "sourceType", "DIRECT", "txDate", "2026-12-01"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(2500.0))
                .andExpect(jsonPath("$.data.unallocatedBalance").value(2500.0));

        // 添加两个心愿：心愿1(2000，关联海南旅行，带自定义背景图)、心愿2(1000) -> 独立进度初始均为 0%
        String w1Resp = mvc.perform(post("/ledger/wallets/" + travelWalletId + "/wishes")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "title", "三亚五日游", "icon", "travel",
                                "background", "https://cdn.example.com/cost-sharing/wallet-backgrounds/sanya.jpg",
                                "targetAmount", 2000,
                                "note", "一起去看海", "categoryId", hainanCatId
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("LOCKED"))
                .andExpect(jsonPath("$.data.lit").value(false))
                .andExpect(jsonPath("$.data.savedAmount").value(0.0))
                .andExpect(jsonPath("$.data.background").value("https://cdn.example.com/cost-sharing/wallet-backgrounds/sanya.jpg"))
                .andExpect(jsonPath("$.data.progressPercent").value(0.0))
                .andReturn().getResponse().getContentAsString();
        long wish1Id = json.readTree(w1Resp).path("data").path("id").asLong();

        // 验证心愿背景图可清除后再重新设置
        mvc.perform(put("/ledger/wallets/" + travelWalletId + "/wishes/" + wish1Id)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("clearBackground", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.background").doesNotExist());

        mvc.perform(put("/ledger/wallets/" + travelWalletId + "/wishes/" + wish1Id)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "background", "https://cdn.example.com/cost-sharing/wallet-backgrounds/sanya-v2.jpg"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.background").value("https://cdn.example.com/cost-sharing/wallet-backgrounds/sanya-v2.jpg"));

        String w2Resp = mvc.perform(post("/ledger/wallets/" + travelWalletId + "/wishes")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "title", "川西自驾", "icon", "car", "targetAmount", 1000
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("LOCKED"))
                .andExpect(jsonPath("$.data.savedAmount").value(0.0))
                .andReturn().getResponse().getContentAsString();
        long wish2Id = json.readTree(w2Resp).path("data").path("id").asLong();

        // 从荷包已有自由余额 2500 中划拨 1200 给心愿1 -> 心愿1 变为 60%，心愿2 仍为 0%，剩余自由余额 1300
        mvc.perform(post("/ledger/wallets/" + travelWalletId + "/wishes/" + wish1Id + "/allocate")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("amount", 1200))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.savedAmount").value(1200.0))
                .andExpect(jsonPath("$.data.allocatedAmount").value(1200.0))
                .andExpect(jsonPath("$.data.progressPercent").value(60.0));

        // 划拨超过剩余自由余额 1300 被拦截
        mvc.perform(post("/ledger/wallets/" + travelWalletId + "/wishes/" + wish2Id + "/allocate")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("amount", 1500))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.message", containsString("可划拨自由余额")));

        // 存入 800 并指定计入心愿1 -> 心愿1 满 2000 进入 READY（已攒满·待圆梦，专款继续锁定不自动释放），心愿2 仍独立为 0%，荷包余额 3300
        String depWish1Resp = mvc.perform(post("/ledger/wallets/" + travelWalletId + "/deposit")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 800, "sourceType", "DIRECT", "txDate", "2026-12-05", "wishId", wish1Id
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(3300.0))
                .andExpect(jsonPath("$.data.wallet.freeBalance").value(1300.0))
                .andExpect(jsonPath("$.data.wallet.wishLockedBalance").value(2000.0))
                .andExpect(jsonPath("$.data.litWishCount").value(1))
                .andExpect(jsonPath("$.data.achievedWishCount").value(0))
                .andExpect(jsonPath("$.data.wishes[0].status").value("READY"))
                .andExpect(jsonPath("$.data.wishes[0].lit").value(true))
                .andExpect(jsonPath("$.data.wishes[0].achieved").value(false))
                .andExpect(jsonPath("$.data.wishes[0].wishBalance").value(2000.0))
                .andExpect(jsonPath("$.data.transactions[0].wishId").value(wish1Id))
                .andExpect(jsonPath("$.data.transactions[0].wishTitle").value("三亚五日游"))
                .andReturn().getResponse().getContentAsString();
        long depWish1TxId = json.readTree(depWish1Resp).path("data").path("transactions").get(0).path("id").asLong();

        // 撤销那笔 800 存入心愿1 的流水 -> 心愿1 回退为 60% 进行中，自由余额保持 1300
        mvc.perform(delete("/ledger/wallets/" + travelWalletId + "/transactions/" + depWish1TxId)
                        .header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.litWishCount").value(0))
                .andExpect(jsonPath("$.data.wishes[0].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.wishes[0].progressPercent").value(60.0));

        // 再存 800 指定心愿1 -> 再次进入 READY（100%）
        mvc.perform(post("/ledger/wallets/" + travelWalletId + "/deposit")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 800, "sourceType", "DIRECT", "txDate", "2026-12-06", "wishId", wish1Id
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.litWishCount").value(1))
                .andExpect(jsonPath("$.data.wishes[0].status").value("READY"));

        // 存入 400 指定计入心愿2 -> 心愿2 独立变为 40% (depositCount=1)，总余额 3700 = 自由 1300 + 心愿1(2000) + 心愿2(400)
        mvc.perform(post("/ledger/wallets/" + travelWalletId + "/deposit")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 400, "sourceType", "DIRECT", "txDate", "2026-12-07", "wishId", wish2Id
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(3700.0))
                .andExpect(jsonPath("$.data.wallet.freeBalance").value(1300.0))
                .andExpect(jsonPath("$.data.wallet.wishLockedBalance").value(2400.0));

        // 真正去海南花了 1800（点击「去圆梦」消费圆梦，自动带入关联分类「海南旅行」，同步记账，未花完的 200 自动释放回自由余额）
        mvc.perform(post("/ledger/wallets/" + travelWalletId + "/wishes/" + wish1Id + "/fulfill")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "mode", "EXPENSE",
                                "actualAmount", 1800,
                                "recordLedgerEntry", true,
                                "categoryKey", "travel",
                                "txDate", "2026-12-10",
                                "title", "海南全程开销"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACHIEVED"))
                .andExpect(jsonPath("$.data.achieved").value(true))
                .andExpect(jsonPath("$.data.wishSpentAmount").value(1800.0))
                .andExpect(jsonPath("$.data.wishBalance").value(0.0))
                .andExpect(jsonPath("$.data.categorySpent").value(1800.0));

        // 验证余额守恒：总余额 3700 - 1800 = 1900 = 自由余额(1300 + 200退回 = 1500) + 心愿2锁定(400)
        mvc.perform(get("/ledger/wallets/" + travelWalletId)
                        .header("Authorization", userA)
                        .param("scope", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(1900.0))
                .andExpect(jsonPath("$.data.wallet.freeBalance").value(1500.0))
                .andExpect(jsonPath("$.data.wallet.wishLockedBalance").value(400.0))
                .andExpect(jsonPath("$.data.unallocatedBalance").value(1500.0))
                .andExpect(jsonPath("$.data.achievedWishCount").value(1));

        // 独立心愿墙接口：返回「进行中 1 个(川西自驾 40%)」+「已点亮收藏 1 个(三亚五日游, 实花 1800)」
        mvc.perform(get("/ledger/wishes")
                        .header("Authorization", userA)
                        .param("bookId", String.valueOf(sharedBookId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.inProgressCount").value(1))
                .andExpect(jsonPath("$.data.collectedCount").value(1))
                .andExpect(jsonPath("$.data.inProgressWishes[0].title").value("川西自驾"))
                .andExpect(jsonPath("$.data.inProgressWishes[0].progressPercent").value(40.0))
                .andExpect(jsonPath("$.data.inProgressWishes[0].depositCount").value(1))
                .andExpect(jsonPath("$.data.collectedWishes[0].title").value("三亚五日游"))
                .andExpect(jsonPath("$.data.collectedWishes[0].status").value("ACHIEVED"))
                .andExpect(jsonPath("$.data.collectedWishes[0].wishSpentAmount").value(1800.0))
                .andExpect(jsonPath("$.data.collectedWishes[0].categorySpent").value(1800.0));

        // 荷包列表接口同步返回 categories、freeBalance、activeWishes 与心愿收藏计数
        mvc.perform(get("/ledger/wallets").header("Authorization", userA)
                        .param("bookId", String.valueOf(sharedBookId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallets[0].categories[0].name").value("海南旅行"))
                .andExpect(jsonPath("$.data.wallets[0].litWishCount").value(1))
                .andExpect(jsonPath("$.data.wallets[0].totalWishCount").value(2))
                .andExpect(jsonPath("$.data.wallets[0].freeBalance").value(1500.0))
                .andExpect(jsonPath("$.data.wallets[0].wishLockedBalance").value(400.0))
                .andExpect(jsonPath("$.data.wallets[0].activeWishes", hasSize(1)))
                .andExpect(jsonPath("$.data.wallets[0].activeWishes[0].title").value("川西自驾"));
    }

    @Test
    void wishEnvelopeSpendDoesNotRollbackAndDepositOverflowAndDeallocateWorkCleanly() throws Exception {
        long walletId = createWallet(userA, sharedBookId, "心愿专款荷包", "travel", "teal", null);

        // 创建心愿（目标 1000）
        String wResp = mvc.perform(post("/ledger/wallets/" + walletId + "/wishes")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "title", "换新手机", "icon", "gift", "targetAmount", 1000
                        ))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long wishId = json.readTree(wResp).path("data").path("id").asLong();

        // 超额存入 1200 到目标 1000 的心愿 -> 1000 填满心愿进入 READY，多出 200 自动进自由余额
        mvc.perform(post("/ledger/wallets/" + walletId + "/deposit")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 1200, "sourceType", "DIRECT", "txDate", "2026-12-01", "wishId", wishId
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(1200.0))
                .andExpect(jsonPath("$.data.wallet.freeBalance").value(200.0))
                .andExpect(jsonPath("$.data.wallet.wishLockedBalance").value(1000.0))
                .andExpect(jsonPath("$.data.wishes[0].status").value("READY"))
                .andExpect(jsonPath("$.data.wishes[0].progressPercent").value(100.0))
                .andExpect(jsonPath("$.data.wishes[0].wishBalance").value(1000.0))
                .andExpect(jsonPath("$.data.transactions[0].wishAmount").value(1000.0));

        // 记账本分笔为心愿买单：先买配件 300（walletWishId=wishId, SPEND）-> 进度保持 100% 不回退，wishBalance=700，freeBalance=200
        String e1Resp = mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "entries", List.of(Map.of(
                                        "type", "EXPENSE", "amount", 300, "categoryKey", "shopping",
                                        "title", "买手机壳充电器", "entryDate", "2026-12-03",
                                        "walletId", walletId, "walletWishId", wishId, "walletWishEffect", "SPEND"
                                ))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].walletWishId").value(wishId))
                .andExpect(jsonPath("$.data[0].walletWishTitle").value("换新手机"))
                .andExpect(jsonPath("$.data[0].walletWishEffect").value("SPEND"))
                .andReturn().getResponse().getContentAsString();
        long entry1Id = json.readTree(e1Resp).path("data").get(0).path("id").asLong();

        mvc.perform(get("/ledger/wallets/" + walletId).header("Authorization", userA).param("scope", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(900.0))
                .andExpect(jsonPath("$.data.wallet.freeBalance").value(200.0))
                .andExpect(jsonPath("$.data.wallet.wishLockedBalance").value(700.0))
                .andExpect(jsonPath("$.data.wishes[0].status").value("READY"))
                .andExpect(jsonPath("$.data.wishes[0].progressPercent").value(100.0))
                .andExpect(jsonPath("$.data.wishes[0].wishSpentAmount").value(300.0))
                .andExpect(jsonPath("$.data.wishes[0].wishBalance").value(700.0))
                .andExpect(jsonPath("$.data.wishes[0].spendCount").value(1));

        // 编辑该笔消费金额 300 -> 400 -> wishBalance 精确变为 600，进度依然 100%
        mvc.perform(put("/ledger/entries/" + entry1Id)
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "type", "EXPENSE", "amount", 400, "categoryKey", "shopping",
                                "title", "买配件升级", "entryDate", "2026-12-03",
                                "walletId", walletId, "walletWishId", wishId, "walletWishEffect", "SPEND"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/ledger/wallets/" + walletId).header("Authorization", userA).param("scope", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(800.0))
                .andExpect(jsonPath("$.data.wallet.freeBalance").value(200.0))
                .andExpect(jsonPath("$.data.wishes[0].wishBalance").value(600.0))
                .andExpect(jsonPath("$.data.wishes[0].wishSpentAmount").value(400.0));

        // 主动退回 200 到自由余额（deallocate）-> 进度真实回退到 80%（IN_PROGRESS），freeBalance=400, wishBalance=400
        mvc.perform(post("/ledger/wallets/" + walletId + "/wishes/" + wishId + "/deallocate")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("amount", 200))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.progressPercent").value(80.0))
                .andExpect(jsonPath("$.data.wishBalance").value(400.0));

        // 退回超过当前 wishBalance(400) 被拦截
        mvc.perform(post("/ledger/wallets/" + walletId + "/wishes/" + wishId + "/deallocate")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("amount", 450))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.message", containsString("可退回专款")));

        // 仅标记已圆梦释放尾款（RELEASE_ONLY）-> ACHIEVED，剩余 400 全部回流到自由余额（400+400=800）
        mvc.perform(post("/ledger/wallets/" + walletId + "/wishes/" + wishId + "/fulfill")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("mode", "RELEASE_ONLY"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACHIEVED"))
                .andExpect(jsonPath("$.data.wishBalance").value(0.0))
                .andExpect(jsonPath("$.data.wishSpentAmount").value(400.0));

        mvc.perform(get("/ledger/wallets/" + walletId).header("Authorization", userA).param("scope", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(800.0))
                .andExpect(jsonPath("$.data.wallet.freeBalance").value(800.0))
                .andExpect(jsonPath("$.data.wallet.wishLockedBalance").value(0.0));
    }

    @Test
    void walletOutflowA1BorrowProtectionAndReversibility() throws Exception {
        long walletId = createWallet(userA, sharedBookId, "综合攒钱荷包", "wallet", "blue", null);

        String wResp = mvc.perform(post("/ledger/wallets/" + walletId + "/wishes")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "title", "买Switch", "icon", "gift", "targetAmount", 1000
                        ))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long wishId = json.readTree(wResp).path("data").path("id").asLong();

        // 存入 100 到自由余额 + 存入 1000 到心愿（总 1100：自由 100 + 锁定 1000）
        mvc.perform(post("/ledger/wallets/" + walletId + "/deposit")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 100, "sourceType", "DIRECT", "txDate", "2026-12-01"
                        ))))
                .andExpect(status().isOk());
        mvc.perform(post("/ledger/wallets/" + walletId + "/deposit")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 1000, "sourceType", "DIRECT", "txDate", "2026-12-02", "wishId", wishId
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wishes[0].status").value("READY"));

        // 1. 记一笔普通支出 300（未开启 allowBorrowFromWishes）-> 超过自由余额 100，被 A1 保护机制拦截！
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "entries", List.of(Map.of(
                                        "type", "EXPENSE", "amount", 300, "categoryKey", "dining",
                                        "title", "聚餐大餐", "entryDate", "2026-12-05", "walletId", walletId
                                ))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.message", containsString("自由余额不足")));

        // 2. 用户经 A1 二次确认允许临时挪用（allowBorrowFromWishes=true）-> 自由余额 100 清零 + 心愿挪用 200 -> 进度真实回退至 80%！
        String borrowEntryResp = mvc.perform(post("/ledger/entries")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "entries", List.of(Map.of(
                                        "type", "EXPENSE", "amount", 300, "categoryKey", "dining",
                                        "title", "聚餐大餐", "entryDate", "2026-12-05",
                                        "walletId", walletId, "walletWishId", wishId,
                                        "walletWishEffect", "BORROW", "allowBorrowFromWishes", true
                                ))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].walletWishId").value(wishId))
                .andExpect(jsonPath("$.data[0].walletWishEffect").value("BORROW"))
                .andReturn().getResponse().getContentAsString();
        long borrowEntryId = json.readTree(borrowEntryResp).path("data").get(0).path("id").asLong();

        mvc.perform(get("/ledger/wallets/" + walletId).header("Authorization", userA).param("scope", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(800.0))
                .andExpect(jsonPath("$.data.wallet.freeBalance").value(0.0))
                .andExpect(jsonPath("$.data.wallet.wishLockedBalance").value(800.0))
                .andExpect(jsonPath("$.data.wishes[0].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.data.wishes[0].progressPercent").value(80.0))
                .andExpect(jsonPath("$.data.wishes[0].wishBalance").value(800.0))
                .andExpect(jsonPath("$.data.wishes[0].wishSpentAmount").value(0.0));

        // 3. 删除该笔挪用记账流水 -> 余额恢复 1100，自由余额恢复 100，心愿进度自动恢复 100% READY！
        mvc.perform(delete("/ledger/entries/" + borrowEntryId).header("Authorization", userA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(get("/ledger/wallets/" + walletId).header("Authorization", userA).param("scope", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wallet.balance").value(1100.0))
                .andExpect(jsonPath("$.data.wallet.freeBalance").value(100.0))
                .andExpect(jsonPath("$.data.wallet.wishLockedBalance").value(1000.0))
                .andExpect(jsonPath("$.data.wishes[0].status").value("READY"))
                .andExpect(jsonPath("$.data.wishes[0].progressPercent").value(100.0));

        // 4. 手动转出同样受 A1 保护：转出 250 未确认被拦截，确认后成功挪用 150
        mvc.perform(post("/ledger/wallets/" + walletId + "/withdraw")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 250, "txDate", "2026-12-06", "title", "应急取现"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.message", containsString("自由余额不足")));

        mvc.perform(post("/ledger/wallets/" + walletId + "/withdraw")
                        .header("Authorization", userA)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "amount", 250, "txDate", "2026-12-06", "title", "应急取现",
                                "allowBorrowFromWishes", true
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.wallet.balance").value(850.0))
                .andExpect(jsonPath("$.data.wallet.freeBalance").value(0.0))
                .andExpect(jsonPath("$.data.wishes[0].progressPercent").value(85.0))
                .andExpect(jsonPath("$.data.wishes[0].wishBalance").value(850.0))
                .andExpect(jsonPath("$.data.transactions[0].wishEffect").value("BORROW"))
                .andExpect(jsonPath("$.data.transactions[0].wishAmount").value(150.0));
    }
}
