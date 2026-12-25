package com.costsharing.calculator.oss;

import com.costsharing.calculator.auth.Account;
import com.costsharing.calculator.auth.AccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:osscleanuptest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=year,month",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never",
        "analytics.internal-admin-key=test-admin-secret",
        "logging.level.org.hibernate.SQL=WARN",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
class OssCleanupServiceTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepo;
    @Autowired OssCleanupService cleanupService;
    @MockBean OssService ossService;

    @BeforeEach
    void setupMocks() {
        reset(ossService);
        when(ossService.getNormalizedPrefix()).thenReturn("cost-sharing/");
        when(ossService.isManagedImageObjectKey(anyString())).thenAnswer(inv -> {
            String k = inv.getArgument(0, String.class);
            return k != null && k.startsWith("cost-sharing/") && !k.contains("..")
                    && (k.endsWith(".jpg") || k.endsWith(".png") || k.endsWith(".gif") || k.endsWith(".webp"));
        });
    }

    @Test
    void extractsNormalizedKeysFromUrlsWithQueryParamsAndJsonEscapes() {
        Pattern p = OssCleanupService.buildPrefixPattern("cost-sharing/");
        Set<String> out = new java.util.HashSet<>();
        String jsonText = "{\"bg\":\"https:\\/\\/image.higheq.top\\/cost-sharing\\/official-themes\\/xmas\\/bg.gif?v=2\","
                + "\"thumb\":\"https://bucket.oss-cn-hangzhou.aliyuncs.com/cost-sharing/home-cards/7/123-abc.jpg?x-oss-process=image/resize,w_400\"}";
        OssCleanupService.extractKeysFromText(jsonText, p, out);

        assertTrue(out.contains("cost-sharing/official-themes/xmas/bg.gif"));
        assertTrue(out.contains("cost-sharing/home-cards/7/123-abc.jpg"));
        assertEquals(2, out.size());
    }

    @Test
    void scansOrphansRespectingUserHomeLayoutGracePeriodAndDoubleChecksBeforeDelete() throws Exception {
        // 模拟某老用户首页依然引用了一张已删除主题的图片
        Account acc = new Account();
        acc.setOpenid("wx-oss-test-1");
        acc.setOpenidHash("hash-oss-test-1");
        acc.setDisplayName("老用户");
        acc.setHomeLayoutJson("{\"cards\":[{\"bgImage\":\"https://image.higheq.top/cost-sharing/official-themes/old-deleted/used_by_user.jpg?v=1\"}]}");
        accountRepo.save(acc);

        Instant oldTime = Instant.now().minus(48, ChronoUnit.HOURS);
        Instant freshTime = Instant.now().minus(1, ChronoUnit.HOURS);

        String usedKey = "cost-sharing/official-themes/old-deleted/used_by_user.jpg";
        String orphanOldKey = "cost-sharing/official-themes/old-deleted/unused_old.jpg";
        String orphanFreshKey = "cost-sharing/official-themes/new-draft/just_uploaded.png";

        when(ossService.listObjects(anyString(), anyInt())).thenReturn(List.of(
                new OssService.OssObjectInfo(usedKey, 200_000, oldTime, "https://image.higheq.top/" + usedKey),
                new OssService.OssObjectInfo(orphanOldKey, 350_000, oldTime, "https://image.higheq.top/" + orphanOldKey),
                new OssService.OssObjectInfo(orphanFreshKey, 120_000, freshTime, "https://image.higheq.top/" + orphanFreshKey)
        ));
        when(ossService.deleteObjectByAdmin(orphanOldKey)).thenReturn(true);

        // 1. 无密钥拒绝访问
        mvc.perform(get("/internal/admin/official-themes/oss/orphans"))
                .andExpect(status().isForbidden());

        // 2. 默认 24h 宽限期扫描：usedKey 被用户引用跳过，orphanFreshKey 在宽限期内跳过，仅返回 orphanOldKey
        mvc.perform(get("/internal/admin/official-themes/oss/orphans")
                        .header("X-Internal-Admin-Key", "test-admin-secret")
                        .param("scope", "official-themes")
                        .param("minAgeHours", "24"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.totalOssScanned").value(3))
                .andExpect(jsonPath("$.data.skippedRecentCount").value(1))
                .andExpect(jsonPath("$.data.orphanCount").value(1))
                .andExpect(jsonPath("$.data.orphans", hasSize(1)))
                .andExpect(jsonPath("$.data.orphans[0].key").value(orphanOldKey))
                .andExpect(jsonPath("$.data.orphans[0].group").value("official-themes/old-deleted"))
                .andExpect(jsonPath("$.data.orphans[0].inSeedFallback").value(false));

        // 3. 删除时故意混入仍在被引用的 usedKey + 越界目录 chat-images/a.jpg -> 二次复检拦截 usedKey 与越界路径，仅删 orphanOldKey
        String body = "{\"keys\":[\"" + orphanOldKey + "\",\"" + usedKey + "\",\"chat-images/other.jpg\"]}";
        mvc.perform(post("/internal/admin/official-themes/oss/orphans/delete")
                        .header("X-Internal-Admin-Key", "test-admin-secret")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.deletedCount").value(1))
                .andExpect(jsonPath("$.data.skippedReferencedCount").value(1))
                .andExpect(jsonPath("$.data.failedCount").value(1))
                .andExpect(jsonPath("$.data.deletedKeys[0]").value(orphanOldKey))
                .andExpect(jsonPath("$.data.skippedReferencedKeys[0]").value(usedKey));

        verify(ossService, times(1)).deleteObjectByAdmin(orphanOldKey);
        verify(ossService, never()).deleteObjectByAdmin(usedKey);
        verify(ossService, never()).deleteObjectByAdmin("chat-images/other.jpg");
    }

    @Test
    void scansCategoryIconsScopeAndProtectsAccountCategorySkinReferences() throws Exception {
        Account acc = new Account();
        acc.setOpenid("wx-oss-cat-test");
        acc.setOpenidHash("hash-oss-cat-test");
        acc.setDisplayName("类目贴图用户");
        acc.setCategorySkinJson("{\"skinKey\":\"preset-macaron\",\"customIcons\":{\"subway\":\"https://image.higheq.top/cost-sharing/category-icons/9/used_subway.png\"}}");
        accountRepo.save(acc);

        Instant oldTime = Instant.now().minus(48, ChronoUnit.HOURS);
        String usedCatKey = "cost-sharing/category-icons/9/used_subway.png";
        String orphanCatKey = "cost-sharing/category-icons/9/unused_old_cat.png";

        when(ossService.listObjects(eq("category-icons/"), anyInt())).thenReturn(List.of(
                new OssService.OssObjectInfo(usedCatKey, 18_000, oldTime, "https://image.higheq.top/" + usedCatKey),
                new OssService.OssObjectInfo(orphanCatKey, 22_000, oldTime, "https://image.higheq.top/" + orphanCatKey)
        ));
        when(ossService.listObjects(eq(""), anyInt())).thenReturn(List.of(
                new OssService.OssObjectInfo(usedCatKey, 18_000, oldTime, "https://image.higheq.top/" + usedCatKey),
                new OssService.OssObjectInfo(orphanCatKey, 22_000, oldTime, "https://image.higheq.top/" + orphanCatKey)
        ));
        when(ossService.deleteObjectByAdmin(orphanCatKey)).thenReturn(true);

        mvc.perform(get("/internal/admin/official-themes/oss/orphans")
                        .header("X-Internal-Admin-Key", "test-admin-secret")
                        .param("scope", "category-icons")
                        .param("minAgeHours", "24"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scope").value("category-icons"))
                .andExpect(jsonPath("$.data.totalOssScanned").value(2))
                .andExpect(jsonPath("$.data.orphanCount").value(1))
                .andExpect(jsonPath("$.data.orphans[0].key").value(orphanCatKey))
                .andExpect(jsonPath("$.data.orphans[0].group").value("category-icons"));

        String body = "{\"keys\":[\"" + orphanCatKey + "\",\"" + usedCatKey + "\"]}";
        mvc.perform(post("/internal/admin/official-themes/oss/orphans/delete")
                        .header("X-Internal-Admin-Key", "test-admin-secret")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deletedCount").value(1))
                .andExpect(jsonPath("$.data.skippedReferencedCount").value(1))
                .andExpect(jsonPath("$.data.deletedKeys[0]").value(orphanCatKey))
                .andExpect(jsonPath("$.data.skippedReferencedKeys[0]").value(usedCatKey));
    }
}
