package com.costsharing.calculator.reminder;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 微信小程序一次性订阅消息客户端：使用 stable_token 自动缓存并在令牌失效时重试一次。
 */
@Slf4j
@Component
public class WechatSubscribeClient {

    private final String appId;
    private final String secret;
    private final String miniprogramState;
    private final RestClient client;
    private final ObjectMapper json;

    private final Object tokenLock = new Object();
    private volatile String cachedToken;
    private volatile Instant tokenExpiresAt = Instant.EPOCH;

    @Autowired
    public WechatSubscribeClient(
            @Value("${WECHAT_APP_ID:}") String appId,
            @Value("${WECHAT_APP_SECRET:}") String secret,
            @Value("${wechat.subscribe.miniprogram-state:formal}") String miniprogramState,
            ObjectMapper json
    ) {
        this(appId, secret, miniprogramState, "https://api.weixin.qq.com", json);
    }

    WechatSubscribeClient(
            String appId,
            String secret,
            String miniprogramState,
            String baseUrl,
            ObjectMapper json
    ) {
        this.appId = appId == null ? "" : appId.trim();
        this.secret = secret == null ? "" : secret.trim();
        this.miniprogramState = (miniprogramState == null || miniprogramState.isBlank())
                ? "formal" : miniprogramState.trim();
        this.json = json;
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(5).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(8).toMillis());
        this.client = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    public boolean isConfigured() {
        return !appId.isBlank() && !secret.isBlank();
    }

    public SendResult sendSubscribeMessage(String openid, String templateId, String page, Map<String, String> fields) {
        if (!isConfigured()) {
            return new SendResult(false, -1, "未配置微信 AppID/Secret");
        }
        if (openid == null || openid.isBlank() || templateId == null || templateId.isBlank()) {
            return new SendResult(false, -2, "缺少 openid 或 templateId");
        }
        try {
            String token = getAccessToken(false);
            if (token == null) {
                return new SendResult(false, -3, "获取微信 access_token 失败");
            }
            SendResult result = doSend(token, openid, templateId, page, fields);
            if (!result.success() && (result.errCode() == 40001 || result.errCode() == 42001 || result.errCode() == 40014)) {
                log.warn("微信 access_token 失效(errCode={})，强制刷新后重试一次", result.errCode());
                String refreshed = getAccessToken(true);
                if (refreshed != null) {
                    result = doSend(refreshed, openid, templateId, page, fields);
                }
            }
            return result;
        } catch (Exception e) {
            log.warn("发送微信订阅消息异常: templateId={}, err={}", templateId, e.getMessage());
            return new SendResult(false, -4, e.getMessage() == null ? "网络异常" : e.getMessage());
        }
    }

    private SendResult doSend(String accessToken, String openid, String templateId, String page, Map<String, String> fields) throws Exception {
        Map<String, Object> data = new LinkedHashMap<>();
        if (fields != null) {
            for (Map.Entry<String, String> entry : fields.entrySet()) {
                data.put(entry.getKey(), Map.of("value", entry.getValue() == null ? "" : entry.getValue()));
            }
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("touser", openid);
        payload.put("template_id", templateId);
        if (page != null && !page.isBlank()) {
            payload.put("page", page);
        }
        payload.put("miniprogram_state", miniprogramState);
        payload.put("lang", "zh_CN");
        payload.put("data", data);

        byte[] payloadBytes = json.writeValueAsBytes(payload);
        String body = client.post()
                .uri(uriBuilder -> uriBuilder.path("/cgi-bin/message/subscribe/send")
                        .queryParam("access_token", accessToken)
                        .build())
                .contentType(MediaType.APPLICATION_JSON)
                .contentLength(payloadBytes.length)
                .body(payloadBytes)
                .retrieve()
                .body(String.class);

        WechatReply reply = body == null ? null : json.readValue(body, WechatReply.class);
        if (reply == null) {
            return new SendResult(false, -5, "微信返回为空");
        }
        int code = reply.errcode() == null ? 0 : reply.errcode();
        if (code == 0) {
            return new SendResult(true, 0, "ok");
        }
        return new SendResult(false, code, reply.errmsg() == null ? "发送失败" : reply.errmsg());
    }

    private String getAccessToken(boolean forceRefresh) {
        Instant now = Instant.now();
        if (!forceRefresh && cachedToken != null && now.isBefore(tokenExpiresAt)) {
            return cachedToken;
        }
        synchronized (tokenLock) {
            now = Instant.now();
            if (!forceRefresh && cachedToken != null && now.isBefore(tokenExpiresAt)) {
                return cachedToken;
            }
            try {
                Map<String, Object> req = new LinkedHashMap<>();
                req.put("grant_type", "client_credential");
                req.put("appid", appId);
                req.put("secret", secret);
                req.put("force_refresh", forceRefresh);

                byte[] reqBytes = json.writeValueAsBytes(req);
                String body = client.post()
                        .uri("/cgi-bin/stable_token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .contentLength(reqBytes.length)
                        .body(reqBytes)
                        .retrieve()
                        .body(String.class);

                TokenReply reply = body == null ? null : json.readValue(body, TokenReply.class);
                if (reply == null || reply.accessToken() == null || reply.accessToken().isBlank()) {
                    log.warn("获取微信 stable_token 失败: errcode={}, errmsg={}",
                            reply == null ? null : reply.errcode(),
                            reply == null ? "empty" : reply.errmsg());
                    return null;
                }
                int ttl = reply.expiresIn() != null && reply.expiresIn() > 300 ? reply.expiresIn() - 300 : 300;
                cachedToken = reply.accessToken();
                tokenExpiresAt = Instant.now().plusSeconds(ttl);
                return cachedToken;
            } catch (Exception e) {
                log.warn("请求微信 stable_token 异常: {}", e.getMessage());
                return null;
            }
        }
    }

    public record SendResult(boolean success, int errCode, String errMsg) {
        public boolean isQuotaExhaustedOrRefused() {
            return errCode == 43101;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TokenReply(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("expires_in") Integer expiresIn,
            Integer errcode,
            String errmsg
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record WechatReply(Integer errcode, String errmsg) {}
}
