package com.costsharing.calculator.ai;

import com.costsharing.calculator.auth.WechatIdentity;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:aitest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=year,month",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never",
        "logging.level.org.hibernate.SQL=WARN",
        "spring.jpa.show-sql=false",
        "ai.rate-limit.per-minute=3",
        "ai.rate-limit.per-day=10",
        "ai.rate-limit.max-audio-bytes=131072"
})
@AutoConfigureMockMvc
@Transactional
class AiFeaturesTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean WechatIdentity wechat;
    @MockBean AiGateway aiGateway;

    String token;

    @BeforeEach
    void setup() throws Exception {
        when(wechat.exchange(anyString())).thenAnswer(i -> "openid-" + i.getArgument(0));
        String code = "ai-user-" + UUID.randomUUID();
        String body = mvc.perform(post("/auth/login")
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        token = "Bearer " + json.readTree(body).path("data").path("token").asText();
    }

    @Test
    void voiceLedgerParseRunsAliyunAsrThenDeepSeekAndReturnsMultiEntryDrafts() throws Exception {
        when(aiGateway.transcribeAudio(any(byte[].class), anyString()))
                .thenReturn("今天早上喝咖啡28块，中午和同事吃火锅260");
        when(aiGateway.chatJson(anyString(), anyString(), anyDouble(), anyInt()))
                .thenReturn("""
                        {
                          "summary": "已识别 2 笔支出，合计 288.00 元",
                          "entries": [
                            {
                              "type": "EXPENSE",
                              "amount": 28,
                              "categoryKey": "drink",
                              "title": "早上喝咖啡",
                              "note": "",
                              "entryDate": "2026-12-05",
                              "paymentMethod": "微信支付"
                            },
                            {
                              "type": "EXPENSE",
                              "amount": 260,
                              "categoryKey": "dining",
                              "title": "和同事吃火锅",
                              "note": "同事聚餐",
                              "entryDate": "2026-12-05",
                              "paymentMethod": "微信支付"
                            }
                          ]
                        }
                        """);

        MockMultipartFile audio = new MockMultipartFile("file", "record.mp3", "audio/mpeg", "fake-mp3".getBytes());
        mvc.perform(multipart("/ai/ledger/voice-parse")
                        .file(audio)
                        .param("referenceDate", "2026-12-05")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.transcript").value("今天早上喝咖啡28块，中午和同事吃火锅260"))
                .andExpect(jsonPath("$.data.entries.length()").value(2))
                .andExpect(jsonPath("$.data.entries[0].categoryKey").value("drink"))
                .andExpect(jsonPath("$.data.entries[0].sourceType").value("VOICE"))
                .andExpect(jsonPath("$.data.entries[1].amount").value(260.0));
    }

    @Test
    void aiCalculatorGenerateAutoRepairsInvalidConfigAndReturnsSamplePreview() throws Exception {
        // 首次返回故意漏掉余款分摊（partial=true 但没有 remainder 步骤），触发后端校验与自动修复
        String invalidFirst = """
                {
                  "name": "合租水电",
                  "description": "按入住天数分摊",
                  "avatar": "🏠",
                  "explanation": "房主按天数均摊",
                  "config": {
                    "fees": [{"key": "water", "name": "水费", "emoji": "💧"}],
                    "members": [
                      {"key": "owner", "name": "房主", "emoji": "👤"},
                      {"key": "a", "name": "小谢", "emoji": "🌸"},
                      {"key": "b", "name": "大头", "emoji": "🌻"}
                    ],
                    "useStayDays": true,
                    "dayLabels": {"total": "月份总天数", "counted": "入住天数"},
                    "rules": [
                      {
                        "name": "默认分账",
                        "steps": [
                          {
                            "type": "share",
                            "allocationMode": "days",
                            "source": "total",
                            "sources": ["total"],
                            "partial": true,
                            "shares": [{"member": "owner", "weight": 1, "basis": "days/totalDays/memberCount"}]
                          }
                        ]
                      }
                    ]
                  }
                }
                """;
        String validRepaired = """
                {
                  "name": "合租水电",
                  "description": "房主按入住天数均摊，其余两人平分",
                  "avatar": "🏠",
                  "explanation": "房主先按入住天数占比均摊承担一部分，剩下的费用由小谢和大头平均分担。",
                  "config": {
                    "fees": [{"key": "water", "name": "水费", "emoji": "💧"}],
                    "members": [
                      {"key": "owner", "name": "房主", "emoji": "👤"},
                      {"key": "a", "name": "小谢", "emoji": "🌸"},
                      {"key": "b", "name": "大头", "emoji": "🌻"}
                    ],
                    "useStayDays": true,
                    "dayLabels": {"total": "月份总天数", "counted": "入住天数"},
                    "rules": [
                      {
                        "name": "默认分账",
                        "steps": [
                          {
                            "type": "share",
                            "allocationMode": "days",
                            "source": "total",
                            "sources": ["total"],
                            "partial": true,
                            "shares": [{"member": "owner", "weight": 1, "basis": "days/totalDays/memberCount"}]
                          },
                          {
                            "type": "share",
                            "allocationMode": "equal",
                            "source": "remainder:total",
                            "sources": ["remainder:total"],
                            "partial": false,
                            "shares": [{"member": "a", "weight": 1}, {"member": "b", "weight": 1}]
                          }
                        ]
                      }
                    ]
                  }
                }
                """;

        when(aiGateway.chatJson(anyString(), anyString(), anyDouble(), anyInt()))
                .thenReturn(invalidFirst, validRepaired);

        mvc.perform(post("/ai/calculator/generate")
                        .header("Authorization", token)
                        .contentType("application/json")
                        .content("{\"prompt\":\"合租水电，房主小谢大头3人，房主按入住天数均摊，剩下的两人平分\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("合租水电"))
                .andExpect(jsonPath("$.data.config.rules[0].steps.length()").value(2))
                .andExpect(jsonPath("$.data.samplePreview.shares.length()").value(3));
    }

    @Test
    void aiInsightUsesServerCacheAndRateLimiterBlocksExcessiveRequestsAndOversizedAudio() throws Exception {
        // 先记一笔账
        mvc.perform(post("/ledger/entries")
                        .header("Authorization", token)
                        .contentType("application/json")
                        .content("""
                                {
                                  "entries": [
                                    {"type": "EXPENSE", "amount": 98.5, "categoryKey": "dining", "title": "烤肉", "entryDate": "2026-12-06"}
                                  ]
                                }
                                """))
                .andExpect(status().isOk());

        when(aiGateway.chatJson(anyString(), anyString(), anyDouble(), anyInt()))
                .thenReturn("""
                        {
                          "headline": "本月餐饮支出集中",
                          "highlights": ["餐饮支出 98.50 元占 100%"],
                          "suggestions": ["建议设置月度餐饮预算"]
                        }
                        """);

        // 首次调用命中 AI（cached=false）
        mvc.perform(post("/ai/ledger/insight")
                        .header("Authorization", token)
                        .contentType("application/json")
                        .content("{\"year\":2026,\"month\":12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cached").value(false))
                .andExpect(jsonPath("$.data.headline").value("本月餐饮支出集中"));

        // 二次调用未变更账单，直接命中缓存（cached=true），不重复调用 AI
        mvc.perform(post("/ai/ledger/insight")
                        .header("Authorization", token)
                        .contentType("application/json")
                        .content("{\"year\":2026,\"month\":12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.cached").value(true));
        verify(aiGateway, times(1)).chatJson(anyString(), anyString(), anyDouble(), anyInt());

        // 超过音频大小上限（128KB 测试配置）被拦截
        byte[] oversized = new byte[150 * 1024];
        MockMultipartFile bigAudio = new MockMultipartFile("file", "big.mp3", "audio/mpeg", oversized);
        mvc.perform(multipart("/ai/asr").file(bigAudio).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("过大")));

        // 连续强制刷新超过每分钟 3 次限额（上面已消耗 1 次，再来 2 次成功，第 3 次触发限流）
        mvc.perform(post("/ai/ledger/insight").header("Authorization", token)
                        .contentType("application/json").content("{\"year\":2026,\"month\":12,\"forceRefresh\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        mvc.perform(post("/ai/ledger/insight").header("Authorization", token)
                        .contentType("application/json").content("{\"year\":2026,\"month\":12,\"forceRefresh\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200));
        mvc.perform(post("/ai/ledger/insight").header("Authorization", token)
                        .contentType("application/json").content("{\"year\":2026,\"month\":12,\"forceRefresh\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("过于频繁")));
    }

    @Test
    void aiLedgerParserAccuratelySeparatesFreshProduceDailyGoodsAndMeals() throws Exception {
        // 即使大模型把抽纸误归成 shopping、把买草莓误归成 drink、但水果茶/牛肉面应保持 drink/dining
        when(aiGateway.chatJson(anyString(), anyString(), anyDouble(), anyInt()))
                .thenReturn("""
                        {
                          "summary": "已识别 4 笔支出",
                          "entries": [
                            {"type": "EXPENSE", "amount": 26, "categoryKey": "drink", "title": "买草莓和青菜", "note": "生鲜店", "entryDate": "2026-12-06"},
                            {"type": "EXPENSE", "amount": 19.9, "categoryKey": "shopping", "title": "买抽纸和洗衣液", "note": "超市", "entryDate": "2026-12-06"},
                            {"type": "EXPENSE", "amount": 18, "categoryKey": "drink", "title": "杨枝甘露水果茶", "note": "", "entryDate": "2026-12-06"},
                            {"type": "EXPENSE", "amount": 32, "categoryKey": "dining", "title": "番茄牛肉面", "note": "午饭", "entryDate": "2026-12-06"}
                          ]
                        }
                        """);

        mvc.perform(post("/ai/ledger/parse")
                        .header("Authorization", token)
                        .contentType("application/json")
                        .content("""
                                {"text":"买草莓和青菜26，买抽纸和洗衣液19.9，杨枝甘露水果茶18，番茄牛肉面32","referenceDate":"2026-12-06"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.entries[0].categoryKey").value("fresh_produce"))
                .andExpect(jsonPath("$.data.entries[0].categoryName").value("买菜生鲜"))
                .andExpect(jsonPath("$.data.entries[1].categoryKey").value("daily_goods"))
                .andExpect(jsonPath("$.data.entries[1].categoryName").value("日用消耗"))
                .andExpect(jsonPath("$.data.entries[2].categoryKey").value("drink"))
                .andExpect(jsonPath("$.data.entries[3].categoryKey").value("dining"));
    }

    @Test
    void aiVoiceOrTextUpdateModifiesDateAmountAndCategoryWithBeforeAfterDiff() throws Exception {
        // 先记一条写错日期的记录（2026-12-19 坐地铁 12 元）
        String createdBody = mvc.perform(post("/ledger/entries")
                        .header("Authorization", token)
                        .contentType("application/json")
                        .content("""
                                {
                                  "entries": [
                                    {
                                      "type": "EXPENSE",
                                      "amount": 12.00,
                                      "categoryKey": "transport",
                                      "title": "坐地铁",
                                      "entryDate": "2026-12-19",
                                      "paymentMethod": "微信支付",
                                      "sourceType": "VOICE"
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long entryId = json.readTree(createdBody).path("data").get(0).path("id").asLong();

        when(aiGateway.transcribeAudio(any(byte[].class), anyString()))
                .thenReturn("把第一条坐地铁的日期改成今天，金额改成15块，分类改成电影玩乐");
        when(aiGateway.chatJson(anyString(), anyString(), anyDouble(), anyInt()))
                .thenReturn("""
                        {
                          "action": "UPDATE",
                          "summary": "已识别 1 条修改：坐地铁",
                          "updates": [
                            {
                              "entryId": %d,
                              "entryDate": "2026-12-06",
                              "amount": 15.00,
                              "categoryKey": "entertainment",
                              "reason": "将第1条「坐地铁」的日期改为 2026-12-06，金额改为 15.00，分类改为电影玩乐"
                            }
                          ]
                        }
                        """.formatted(entryId));

        MockMultipartFile audio = new MockMultipartFile("file", "edit.mp3", "audio/mpeg", "fake-mp3".getBytes());
        mvc.perform(multipart("/ai/ledger/voice-parse")
                        .file(audio)
                        .param("referenceDate", "2026-12-06")
                        .param("year", "2026")
                        .param("month", "12")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.action").value("UPDATE"))
                .andExpect(jsonPath("$.data.updates.length()").value(1))
                .andExpect(jsonPath("$.data.updates[0].entryId").value(entryId))
                .andExpect(jsonPath("$.data.updates[0].before.entryDate").value("2026-12-19"))
                .andExpect(jsonPath("$.data.updates[0].after.entryDate").value("2026-12-06"))
                .andExpect(jsonPath("$.data.updates[0].before.amount").value(12.0))
                .andExpect(jsonPath("$.data.updates[0].after.amount").value(15.0))
                .andExpect(jsonPath("$.data.updates[0].after.categoryKey").value("entertainment"))
                .andExpect(jsonPath("$.data.updates[0].after.categoryName").value("电影玩乐"))
                .andExpect(jsonPath("$.data.updates[0].after.title").value("坐地铁"))
                .andExpect(jsonPath("$.data.updates[0].changedFields.length()").value(3));
    }

    @Test
    void voiceBillFillParsesAmountsDaysPayerAndNoteForCalculator() throws Exception {
        String calcBody = mvc.perform(post("/calculators")
                        .header("Authorization", token)
                        .contentType("application/json")
                        .content("""
                                {
                                  "name": "合租水电",
                                  "config": {
                                    "fees": [
                                      {"key": "water", "name": "水费", "emoji": "💧"},
                                      {"key": "electric", "name": "电费", "emoji": "⚡"}
                                    ],
                                    "members": [
                                      {"key": "m1", "name": "李子", "emoji": "🍐"},
                                      {"key": "m2", "name": "小谢", "emoji": "🌸"}
                                    ],
                                    "useStayDays": true,
                                    "dayLabels": {"total": "月份总天数", "counted": "入住天数"},
                                    "rules": [{
                                      "name": "默认分账",
                                      "steps": [
                                        {"type": "share", "source": "total", "partial": true, "shares": [{"member": "m1", "weight": 1, "basis": "days/totalDays/memberCount"}]},
                                        {"type": "share", "source": "remainder:total", "partial": false, "shares": [{"member": "m2", "weight": 1}]}
                                      ]
                                    }]
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long calcId = json.readTree(calcBody).path("data").path("id").asLong();

        when(aiGateway.transcribeAudio(any(), anyString()))
                .thenReturn("11月水费85电费240，住了18天，李子垫付，备注含补差价");
        when(aiGateway.chatJson(anyString(), anyString(), anyDouble(), anyInt()))
                .thenReturn("""
                        {
                          "year": 2026,
                          "month": 11,
                          "fees": {"water": 85.00, "electric": 240.00},
                          "days": 18,
                          "payers": {"*": "m1"},
                          "note": "含补差价",
                          "summary": "已快填：水费 ¥85.00、电费 ¥240.00、入住 18 天"
                        }
                        """);

        MockMultipartFile audio = new MockMultipartFile("file", "bill.mp3", "audio/mpeg", "fake-mp3".getBytes());
        mvc.perform(multipart("/ai/bill/voice-parse")
                        .file(audio)
                        .param("calculatorId", String.valueOf(calcId))
                        .param("referenceYear", "2026")
                        .param("referenceMonth", "12")
                        .header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.month").value(11))
                .andExpect(jsonPath("$.data.fees.water").value(85.0))
                .andExpect(jsonPath("$.data.fees.electric").value(240.0))
                .andExpect(jsonPath("$.data.days").value(18))
                .andExpect(jsonPath("$.data.payers['*']").value("m1"))
                .andExpect(jsonPath("$.data.note").value("含补差价"));
    }
}
