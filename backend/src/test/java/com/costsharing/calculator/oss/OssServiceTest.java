package com.costsharing.calculator.oss;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class OssServiceTest {

    private OssService service;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new OssService(objectMapper);
        ReflectionTestUtils.setField(service, "endpoint", "oss-cn-hangzhou.aliyuncs.com");
        ReflectionTestUtils.setField(service, "bucketName", "demo-bucket");
        ReflectionTestUtils.setField(service, "publicUrlBase", "https://demo-bucket.oss-cn-hangzhou.aliyuncs.com");
        ReflectionTestUtils.setField(service, "prefix", "cost-sharing/");
        ReflectionTestUtils.setField(service, "accessKeyId", "test-ak-id");
        ReflectionTestUtils.setField(service, "accessKeySecret", "test-ak-secret");
        ReflectionTestUtils.setField(service, "presignExpireSeconds", 300L);
    }

    @Test
    void generatePostPolicyProducesIsolatedCostSharingKeyAndValidSignature() throws Exception {
        var res = service.generatePostPolicy(7L, "home-cards", "maple.png", "image/png");

        assertEquals("https://demo-bucket.oss-cn-hangzhou.aliyuncs.com", res.host());
        assertTrue(res.objectKey().startsWith("cost-sharing/home-cards/7/"));
        assertTrue(res.objectKey().endsWith(".png"));
        assertEquals("https://demo-bucket.oss-cn-hangzhou.aliyuncs.com/" + res.objectKey(), res.publicUrl());
        assertEquals("test-ak-id", res.accessKeyId());
        assertEquals("200", res.successActionStatus());

        String decodedPolicy = new String(Base64.getDecoder().decode(res.policy()), StandardCharsets.UTF_8);
        JsonNode policyJson = objectMapper.readTree(decodedPolicy);
        assertNotNull(policyJson.get("expiration").asText());
        assertEquals(4, policyJson.get("conditions").size());
        assertEquals(
                OssService.signHmacSha1Base64(res.policy(), "test-ak-secret"),
                res.signature()
        );
    }

    @Test
    void invalidFolderFallsBackAndOwnershipIsolatesPrefixAndAccount() {
        var res = service.generatePostPolicy(7L, "../chat-images", "avatar.webp", "image/webp");
        assertTrue(res.objectKey().startsWith("cost-sharing/card-backgrounds/7/"));

        String ownUrlWithProcess = res.publicUrl() + "?x-oss-process=image/resize,m_fill,w_680,h_740/format,webp";
        assertEquals(res.objectKey(), service.extractOwnedObjectKey(7L, ownUrlWithProcess));

        // 其他账号不能删除
        assertNull(service.extractOwnedObjectKey(8L, ownUrlWithProcess));
        // high-eq 的 chat-images 目录绝对不能被删除
        assertNull(service.extractOwnedObjectKey(7L, "https://demo-bucket.oss-cn-hangzhou.aliyuncs.com/chat-images/7/1710000000-abcdef123456.jpg"));
    }
}
