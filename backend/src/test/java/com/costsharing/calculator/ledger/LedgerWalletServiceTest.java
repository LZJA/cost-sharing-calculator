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
}
