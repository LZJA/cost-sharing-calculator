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

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:catmgmttest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=year,month",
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
class LedgerCategoryManagementTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockBean WechatIdentity wechat;

    String ownerAuth;
    String memberAuth;

    @BeforeEach
    void setup() throws Exception {
        when(wechat.exchange(anyString())).thenAnswer(i -> "openid-" + i.getArgument(0));
        String suffix = UUID.randomUUID().toString();
        ownerAuth = "Bearer " + loginToken("cat-owner-" + suffix);
        memberAuth = "Bearer " + loginToken("cat-member-" + suffix);
    }

    private String loginToken(String code) throws Exception {
        String body = mvc.perform(post("/auth/login")
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("code", code))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).path("data").path("token").asText();
    }

    @Test
    void builtinCategoriesSupportEditHideMigrateRestoreReorderAndSharedMemberEdit() throws Exception {
        // 1. 创建共享账本并邀请 member 加入
        String bookBody = mvc.perform(post("/ledger/books")
                        .header("Authorization", ownerAuth)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", "情侣小窝"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long sharedBookId = json.readTree(bookBody).path("data").path("id").asLong();

        String invBody = mvc.perform(post("/ledger/books/" + sharedBookId + "/invitations")
                        .header("Authorization", ownerAuth))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String inviteToken = json.readTree(invBody).path("data").path("token").asText();

        mvc.perform(post("/ledger/invitations/" + inviteToken + "/accept")
                        .header("Authorization", memberAuth))
                .andExpect(status().isOk());

        // 2. 共享账本普通成员可直接改名并修改内置大类「住房缴费」与内置子类「水电燃气」
        mvc.perform(put("/ledger/categories/cat_housing")
                        .header("Authorization", memberAuth)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "type", "EXPENSE",
                                "level", "GROUP",
                                "name", "我们小窝",
                                "iconName", "heart",
                                "color", "#db2777",
                                "bgColor", "#fdf2f8"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.name").value("我们小窝"))
                .andExpect(jsonPath("$.data.overridden").value(true));

        mvc.perform(put("/ledger/categories/utilities")
                        .header("Authorization", memberAuth)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "type", "EXPENSE",
                                "level", "CATEGORY",
                                "name", "电费水费",
                                "parentKey", "cat_housing"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("电费水费"));

        // 3. 兜底分类不可删除
        mvc.perform(delete("/ledger/categories/cat_other_expense")
                        .param("bookId", String.valueOf(sharedBookId))
                        .header("Authorization", memberAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(not(200)));

        // 4. 删除（软隐藏）内置大类 cat_housing 且迁移子类到其他支出
        mvc.perform(delete("/ledger/categories/cat_housing")
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("migrateChildren", "true")
                        .header("Authorization", memberAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 正常列表不再含 cat_housing，且 utilities 已迁移到 cat_other_expense
        String catActiveBody = mvc.perform(get("/ledger/categories")
                        .param("bookId", String.valueOf(sharedBookId))
                        .header("Authorization", ownerAuth))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode activeData = json.readTree(catActiveBody).path("data");
        List<String> activeGroupKeys = activeData.path("expenseGroups").findValuesAsText("key");
        assertThat(activeGroupKeys).doesNotContain("cat_housing");

        JsonNode utilitiesNode = null;
        for (JsonNode n : activeData.path("expense")) {
            if ("utilities".equals(n.path("key").asText())) utilitiesNode = n;
        }
        assertThat(utilitiesNode).isNotNull();
        assertThat(utilitiesNode.path("parentKey").asText()).isEqualTo("cat_other_expense");

        // includeHidden=true 能看到被隐藏的 cat_housing
        String catAllBody = mvc.perform(get("/ledger/categories")
                        .param("bookId", String.valueOf(sharedBookId))
                        .param("includeHidden", "true")
                        .header("Authorization", ownerAuth))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        boolean foundHiddenHousing = false;
        for (JsonNode g : json.readTree(catAllBody).path("data").path("expenseGroups")) {
            if ("cat_housing".equals(g.path("key").asText()) && g.path("hidden").asBoolean()) {
                foundHiddenHousing = true;
            }
        }
        assertThat(foundHiddenHousing).isTrue();

        // 5. 一键恢复内置大类与子类
        mvc.perform(post("/ledger/categories/cat_housing/restore")
                        .param("bookId", String.valueOf(sharedBookId))
                        .header("Authorization", ownerAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        mvc.perform(post("/ledger/categories/utilities/restore")
                        .param("bookId", String.valueOf(sharedBookId))
                        .header("Authorization", ownerAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 6. 大类排序：将 cat_housing 排到首位
        mvc.perform(put("/ledger/categories/reorder")
                        .header("Authorization", memberAuth)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bookId", sharedBookId,
                                "type", "EXPENSE",
                                "level", "GROUP",
                                "keys", List.of("cat_housing", "cat_food", "cat_travel")
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        String reorderedBody = mvc.perform(get("/ledger/categories")
                        .param("bookId", String.valueOf(sharedBookId))
                        .header("Authorization", ownerAuth))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(reorderedBody).path("data").path("expenseGroups").get(0).path("key").asText())
                .isEqualTo("cat_housing");
    }

    @Test
    void categorySkinPersistsOnAccountAndCustomThemesWithoutResettingBookCategories() throws Exception {
        String skinJson = json.writeValueAsString(Map.of(
                "skinKey", "preset-journal-outline",
                "name", "手账描边",
                "renderMode", "vector",
                "presetKey", "preset-journal-outline",
                "accentColor", "#78B356"
        ));

        // 1. 直接保存账号当前类目皮肤
        mvc.perform(put("/auth/me/category-skin")
                        .header("Authorization", ownerAuth)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("categorySkinJson", skinJson))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categorySkinJson", containsString("preset-journal-outline")));

        // 2. 保存「我的主题」自动打包类目皮肤
        String upsertBody = mvc.perform(post("/themes/custom")
                        .header("Authorization", ownerAuth)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "name", "春日手账",
                                "bgColor", "#F2F7EE",
                                "bgMode", "solid",
                                "accentColor", "#78B356",
                                "includeCategorySkin", true,
                                "categorySkinJson", skinJson,
                                "activate", true
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.theme.includeCategorySkin").value(true))
                .andExpect(jsonPath("$.data.theme.categorySkinJson", containsString("preset-journal-outline")))
                .andReturn().getResponse().getContentAsString();
        String themeUid = json.readTree(upsertBody).path("data").path("theme").path("id").asText();

        // 3. 切到另一套类目皮肤，再切回「我的主题」，应自动恢复该主题的类目皮肤
        String otherSkinJson = json.writeValueAsString(Map.of(
                "skinKey", "preset-minimal-flat",
                "name", "极简纯净",
                "renderMode", "vector",
                "presetKey", "preset-minimal-flat"
        ));
        mvc.perform(put("/auth/me/category-skin")
                        .header("Authorization", ownerAuth)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("categorySkinJson", otherSkinJson))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categorySkinJson", containsString("preset-minimal-flat")));

        mvc.perform(post("/themes/custom/" + themeUid + "/activate")
                        .header("Authorization", ownerAuth)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("applyLayout", true, "applyCategorySkin", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profile.categorySkinJson", containsString("preset-journal-outline")));
    }
}
