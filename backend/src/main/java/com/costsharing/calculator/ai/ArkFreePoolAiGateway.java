package com.costsharing.calculator.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 即插即用的火山方舟（Volcengine Ark）免费额度自动轮换装饰器（@Primary）：
 * - 零侵入原有 HttpAiGateway 与业务 Service；
 * - 语音转写优先消耗免费多模态音频池，全耗尽/不支持格式/异常时无缝回落 Qwen ASR；
 * - 结构化 JSON 解析优先消耗免费文字池，全耗尽/异常时无缝回落 DeepSeek 付费通道；
 * - 免费额度全部用完后，将 ai.ark-free-pool.enabled=false 或直接删除本文件与配置块即可零残留卸载。
 */
@Slf4j
@Primary
@Service
@ConditionalOnProperty(prefix = "ai.ark-free-pool", name = "enabled", havingValue = "true")
public class ArkFreePoolAiGateway implements AiGateway {

    private static final String DEFAULT_ARK_API_URL = "https://ark.cn-beijing.volces.com/api/v3";
    private static final long COOLDOWN_MILLIS = 5 * 60 * 1000L;
    private static final int MAX_SLOW_FAILURES_PER_REQUEST = 1;

    private static final String AUDIO_TRANSCRIBE_PROMPT =
            "请逐字准确转写这段语音的中文内容，把口语数字转成阿拉伯数字，只输出转写文本本身，不要添加任何前缀、引号或解释。如果没有清晰人声请返回空字符串。";

    private static final Set<String> SUPPORTED_ARK_AUDIO_FORMATS = Set.of("mp3", "wav", "m4a", "aac", "flac");

    private static final List<String> DEFAULT_TEXT_MODELS = List.of(
            "deepseek-v4-1-flash-261214",
            "deepseek-v4-1-flash-economy-261214",
            "deepseek-v4-1-flash-261017",
            "deepseek-v4-1-flash-economy-261017",
            "deepseek-v4-1-flash-260910",
            "deepseek-v4-flash-ga-260731",
            "deepseek-v4-pro-ga-260813",
            "doubao-seed-2-2-turbo-261215",
            "coze-2-2-turbo-261215",
            "doubao-seed-2-1-lite-260915",
            "doubao-seed-2-0-lite-260428",
            "doubao-seed-2-0-mini-260428",
            "doubao-seed-2-1-turbo-260628",
            "doubao-seed-2-1-pro-260915"
    );

    private static final List<String> DEFAULT_AUDIO_MODELS = List.of(
            "doubao-seed-2-1-lite-260915",
            "coze-2-2-turbo-261215",
            "doubao-seed-2-2-turbo-261215"
    );

    @Value("${ai.ark-free-pool.api-key:}")
    private String arkApiKey;

    @Value("${ai.ark-free-pool.api-url:" + DEFAULT_ARK_API_URL + "}")
    private String arkApiUrl;

    @Value("${ai.ark-free-pool.timeout-seconds:12}")
    private int timeoutSeconds;

    @Value("${ai.ark-free-pool.text-models:}")
    private String configuredTextModels;

    @Value("${ai.ark-free-pool.audio-models:}")
    private String configuredAudioModels;

    private final HttpAiGateway delegate;
    private final ObjectMapper objectMapper;
    private final ArkTransport transport;

    private final Set<String> exhaustedModels = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> cooldownUntil = new ConcurrentHashMap<>();

    @FunctionalInterface
    interface ArkTransport {
        ArkResponse post(String endpoint, String apiKey, String jsonBody, int timeoutSeconds) throws Exception;
    }

    record ArkResponse(int statusCode, String body) {}

    @Autowired
    public ArkFreePoolAiGateway(HttpAiGateway delegate, ObjectMapper objectMapper) {
        this(delegate, objectMapper, buildDefaultTransport());
    }

    ArkFreePoolAiGateway(HttpAiGateway delegate, ObjectMapper objectMapper, ArkTransport transport) {
        this.delegate = delegate;
        this.objectMapper = objectMapper;
        this.transport = transport;
    }

    @PostConstruct
    void logStartup() {
        log.info("[ArkFreePool] 已启用即插即用火山方舟免费池：文本模型 {} 个，语音模型 {} 个，超时 {}s（耗尽/异常自动无感回落 DeepSeek / Qwen）",
                resolveTextModels().size(), resolveAudioModels().size(), timeoutSeconds);
    }

    private static ArkTransport buildDefaultTransport() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        return (endpoint, apiKey, jsonBody, timeoutSec) -> {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(Math.max(8, timeoutSec)))
                    .header("Authorization", "Bearer " + apiKey.trim())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resp = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new ArkResponse(resp.statusCode(), resp.body());
        };
    }

    @Override
    public String transcribeAudio(byte[] audioBytes, String mimeType) {
        if (audioBytes == null || audioBytes.length == 0) {
            throw new IllegalArgumentException("录音内容为空，请重新说话");
        }
        if (arkApiKey == null || arkApiKey.isBlank()) {
            return delegate.transcribeAudio(audioBytes, mimeType);
        }

        String audioFormat = resolveArkAudioFormat(mimeType);
        if (audioFormat == null) {
            log.debug("[ArkFreePool] 音频格式 {} 不在火山直连支持列表内，直接走兜底 Qwen ASR", mimeType);
            return delegate.transcribeAudio(audioBytes, mimeType);
        }

        List<String> pool = resolveAudioModels();
        String base64 = Base64.getEncoder().encodeToString(audioBytes);
        String endpoint = trimSlash(arkApiUrl) + "/chat/completions";
        int slowFailures = 0;

        for (String model : pool) {
            if (!isModelAvailable(model)) continue;

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", model);
            payload.put("messages", List.of(Map.of(
                    "role", "user",
                    "content", List.of(
                            Map.of("type", "input_audio", "input_audio", Map.of("data", base64, "format", audioFormat)),
                            Map.of("type", "text", "text", AUDIO_TRANSCRIBE_PROMPT)
                    )
            )));
            payload.put("max_tokens", 300);
            payload.put("temperature", 0.1);
            payload.put("thinking", Map.of("type", "disabled"));

            AttemptResult result = invokeArk(model, endpoint, payload, "语音转写");
            if (result.success) {
                String text = cleanTranscript(result.content);
                if (!text.isBlank()) {
                    log.info("[ArkFreePool] 语音转写命中免费模型 {}", model);
                    return text;
                }
                // 免费模型未听清时交给专用 Qwen ASR 再兜底确认，避免误判
                log.info("[ArkFreePool] 免费模型 {} 返回空转写，交给兜底 Qwen ASR 复核", model);
                return delegate.transcribeAudio(audioBytes, mimeType);
            }

            if (result.quotaExhausted) {
                markExhausted(model, pool, "语音");
            } else {
                markCooldown(model);
                if (++slowFailures >= MAX_SLOW_FAILURES_PER_REQUEST) {
                    log.warn("[ArkFreePool] 本次语音请求连续 {} 次异常，直接回落 Qwen ASR", slowFailures);
                    break;
                }
            }
        }

        log.info("[ArkFreePool] 免费语音池暂不可用，无缝回落 Qwen ASR");
        return delegate.transcribeAudio(audioBytes, mimeType);
    }

    @Override
    public String chatJson(String systemPrompt, String userPrompt, double temperature, int maxTokens) {
        if (arkApiKey == null || arkApiKey.isBlank()) {
            return delegate.chatJson(systemPrompt, userPrompt, temperature, maxTokens);
        }

        List<String> pool = resolveTextModels();
        String endpoint = trimSlash(arkApiUrl) + "/chat/completions";

        List<Map<String, String>> messages = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            messages.add(Map.of("role", "system", "content", systemPrompt));
        }
        messages.add(Map.of("role", "user", "content", userPrompt));

        int slowFailures = 0;
        for (String model : pool) {
            if (!isModelAvailable(model)) continue;

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("model", model);
            payload.put("messages", messages);
            payload.put("temperature", temperature);
            payload.put("max_tokens", maxTokens);
            payload.put("response_format", Map.of("type", "json_object"));
            payload.put("thinking", Map.of("type", "disabled"));

            AttemptResult result = invokeArk(model, endpoint, payload, "JSON解析");
            if (result.success) {
                String normalizedJson = extractValidJson(result.content);
                if (normalizedJson != null) {
                    log.info("[ArkFreePool] JSON解析命中免费模型 {}", model);
                    return normalizedJson;
                }
                log.warn("[ArkFreePool] 免费模型 {} 返回非合法 JSON，冷却 5 分钟并切换下一个模型", model);
                markCooldown(model);
                if (++slowFailures >= MAX_SLOW_FAILURES_PER_REQUEST) break;
                continue;
            }

            if (result.quotaExhausted) {
                markExhausted(model, pool, "文本");
            } else {
                markCooldown(model);
                if (++slowFailures >= MAX_SLOW_FAILURES_PER_REQUEST) {
                    log.warn("[ArkFreePool] 本次文本请求连续 {} 次异常，直接回落 DeepSeek 付费通道", slowFailures);
                    break;
                }
            }
        }

        log.info("[ArkFreePool] 免费文本池暂不可用，无缝回落 DeepSeek 付费通道");
        return delegate.chatJson(systemPrompt, userPrompt, temperature, maxTokens);
    }

    private record AttemptResult(boolean success, boolean quotaExhausted, String content) {}

    private AttemptResult invokeArk(String model, String endpoint, Map<String, Object> payload, String scene) {
        try {
            String body = objectMapper.writeValueAsString(payload);
            ArkResponse resp = transport.post(endpoint, arkApiKey, body, timeoutSeconds);
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                String content = extractMessageContent(resp.body());
                return new AttemptResult(true, false, content);
            }
            boolean exhausted = isQuotaExhaustedError(resp.statusCode(), resp.body());
            if (!exhausted) {
                log.warn("[ArkFreePool] {} 调用模型 {} 失败: HTTP {}, body={}",
                        scene, model, resp.statusCode(), snippet(resp.body()));
            }
            return new AttemptResult(false, exhausted, "");
        } catch (Exception e) {
            log.warn("[ArkFreePool] {} 调用模型 {} 异常: {}", scene, model, e.getMessage());
            return new AttemptResult(false, false, "");
        }
    }

    static boolean isQuotaExhaustedError(int statusCode, String body) {
        if (statusCode != 429 && statusCode != 403 && statusCode != 400) {
            return false;
        }
        String lower = body == null ? "" : body.toLowerCase(Locale.ROOT);
        if (lower.contains("setlimitexceeded")
                || lower.contains("quotaexceeded")
                || lower.contains("freequota")
                || lower.contains("accountoverdue")
                || lower.contains("modelnotopen")
                || lower.contains("insufficient")
                || lower.contains("exhausted")
                || lower.contains("免费")
                || lower.contains("安心体验")
                || lower.contains("limit exceeded")) {
            return true;
        }
        // 403 通常是安心体验暂停/未开通
        return statusCode == 403;
    }

    static String resolveArkAudioFormat(String mimeType) {
        if (mimeType == null || mimeType.isBlank()) return "mp3";
        String lower = mimeType.trim().toLowerCase(Locale.ROOT);
        String fmt;
        if (lower.contains("mp3") || lower.contains("mpeg")) fmt = "mp3";
        else if (lower.contains("wav")) fmt = "wav";
        else if (lower.contains("m4a")) fmt = "m4a";
        else if (lower.contains("aac")) fmt = "aac";
        else if (lower.contains("flac")) fmt = "flac";
        else fmt = null;
        return fmt != null && SUPPORTED_ARK_AUDIO_FORMATS.contains(fmt) ? fmt : null;
    }

    String extractValidJson(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                trimmed = trimmed.substring(firstNewline + 1, lastFence).trim();
            }
        }
        int start = trimmed.indexOf('{');
        int end = trimmed.lastIndexOf('}');
        if (start >= 0 && end > start) {
            trimmed = trimmed.substring(start, end + 1);
        }
        try {
            JsonNode node = objectMapper.readTree(trimmed);
            return node.isObject() ? trimmed : null;
        } catch (Exception e) {
            return null;
        }
    }

    private String cleanTranscript(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if ((s.startsWith("「") && s.endsWith("」")) || (s.startsWith("\"") && s.endsWith("\""))) {
            s = s.substring(1, s.length() - 1).trim();
        }
        if ("无".equals(s) || "无语音".equals(s) || "空".equals(s) || "/sil".equalsIgnoreCase(s)) {
            return "";
        }
        return s;
    }

    private String extractMessageContent(String responseBody) throws Exception {
        JsonNode root = objectMapper.readTree(responseBody);
        JsonNode choices = root.path("choices");
        if (!choices.isArray() || choices.isEmpty()) return "";
        JsonNode contentNode = choices.get(0).path("message").path("content");
        if (contentNode.isTextual()) return contentNode.asText();
        if (contentNode.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode part : contentNode) {
                if (part.has("text")) sb.append(part.path("text").asText(""));
            }
            return sb.toString();
        }
        return "";
    }

    private boolean isModelAvailable(String model) {
        if (exhaustedModels.contains(model)) return false;
        Long until = cooldownUntil.get(model);
        if (until == null) return true;
        if (System.currentTimeMillis() >= until) {
            cooldownUntil.remove(model);
            return true;
        }
        return false;
    }

    private void markExhausted(String model, List<String> pool, String poolLabel) {
        exhaustedModels.add(model);
        long remaining = pool.stream().filter(m -> !exhaustedModels.contains(m)).count();
        log.warn("[ArkFreePool] {}模型 {} 免费额度已耗尽（安心体验自动暂停），已永久跳过，当前池剩余可用免费模型数: {}",
                poolLabel, model, remaining);
    }

    private void markCooldown(String model) {
        cooldownUntil.put(model, System.currentTimeMillis() + COOLDOWN_MILLIS);
    }

    List<String> resolveTextModels() {
        return parseModelList(configuredTextModels, DEFAULT_TEXT_MODELS);
    }

    List<String> resolveAudioModels() {
        return parseModelList(configuredAudioModels, DEFAULT_AUDIO_MODELS);
    }

    private List<String> parseModelList(String raw, List<String> defaults) {
        if (raw == null || raw.isBlank()) return defaults;
        List<String> list = Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();
        return list.isEmpty() ? defaults : list;
    }

    boolean isExhausted(String model) {
        return exhaustedModels.contains(model);
    }

    void setConfigForTest(String apiKey, String apiUrl, String textModels, String audioModels) {
        this.arkApiKey = apiKey;
        this.arkApiUrl = apiUrl == null ? DEFAULT_ARK_API_URL : apiUrl;
        this.configuredTextModels = textModels;
        this.configuredAudioModels = audioModels;
        this.timeoutSeconds = 20;
    }

    private String trimSlash(String url) {
        if (url == null || url.isBlank()) return DEFAULT_ARK_API_URL;
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private String snippet(String text) {
        if (text == null) return "";
        return text.length() <= 240 ? text : text.substring(0, 240) + "...";
    }
}
