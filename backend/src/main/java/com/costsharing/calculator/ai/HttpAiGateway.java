package com.costsharing.calculator.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/**
 * 基于 Java 17 HttpClient 调用阿里云百炼（语音转文字）与 DeepSeek（结构化 JSON 生成）。
 * 配置项与 high-eq-project 保持完全一致。
 */
@Slf4j
@Service
public class HttpAiGateway implements AiGateway {

    @Value("${ai.deepseek.api-key:}")
    private String deepseekApiKey;

    @Value("${ai.deepseek.api-url:https://api.deepseek.com/v1}")
    private String deepseekApiUrl;

    @Value("${ai.deepseek.model:deepseek-chat}")
    private String deepseekModel;

    @Value("${ai.deepseek.timeout-seconds:45}")
    private int deepseekTimeoutSeconds;

    @Value("${ai.qwen.api-key:}")
    private String qwenApiKey;

    @Value("${ai.qwen.api-url:https://dashscope.aliyuncs.com/compatible-mode/v1}")
    private String qwenApiUrl;

    @Value("${ai.qwen.asr-model:qwen3-asr-flash}")
    private String qwenAsrModel;

    @Value("${ai.qwen.timeout-seconds:45}")
    private int qwenTimeoutSeconds;

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public HttpAiGateway(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    @Override
    public String transcribeAudio(byte[] audioBytes, String mimeType) {
        if (audioBytes == null || audioBytes.length == 0) {
            throw new IllegalArgumentException("录音内容为空，请重新说话");
        }
        if (qwenApiKey == null || qwenApiKey.isBlank()) {
            throw new IllegalStateException("服务端未配置阿里云语音识别密钥（QWEN_API_KEY）");
        }

        String safeMime = normalizeAudioMime(mimeType);
        String base64 = Base64.getEncoder().encodeToString(audioBytes);
        String dataUri = "data:" + safeMime + ";base64," + base64;

        Map<String, Object> inputAudio = new LinkedHashMap<>();
        inputAudio.put("data", dataUri);

        Map<String, Object> contentItem = new LinkedHashMap<>();
        contentItem.put("type", "input_audio");
        contentItem.put("input_audio", inputAudio);

        Map<String, Object> userMessage = new LinkedHashMap<>();
        userMessage.put("role", "user");
        userMessage.put("content", List.of(contentItem));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", qwenAsrModel);
        payload.put("messages", List.of(userMessage));
        payload.put("stream", false);
        payload.put("asr_options", Map.of("enable_itn", true));

        String responseText = postJson(
                trimSlash(qwenApiUrl) + "/chat/completions",
                qwenApiKey,
                payload,
                qwenTimeoutSeconds,
                "阿里云语音识别"
        );
        String transcript = extractMessageContent(responseText);
        if (transcript.isBlank()) {
            throw new IllegalArgumentException("未听清语音内容，请靠近麦克风重试");
        }
        return transcript.trim();
    }

    @Override
    public String chatJson(String systemPrompt, String userPrompt, double temperature, int maxTokens) {
        if (deepseekApiKey == null || deepseekApiKey.isBlank()) {
            throw new IllegalStateException("服务端未配置 DeepSeek 密钥（DEEPSEEK_API_KEY）");
        }

        List<Map<String, String>> messages = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            messages.add(Map.of("role", "system", "content", systemPrompt));
        }
        messages.add(Map.of("role", "user", "content", userPrompt));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", deepseekModel);
        payload.put("messages", messages);
        payload.put("temperature", temperature);
        payload.put("max_tokens", maxTokens);
        payload.put("response_format", Map.of("type", "json_object"));

        String responseText = postJson(
                trimSlash(deepseekApiUrl) + "/chat/completions",
                deepseekApiKey,
                payload,
                deepseekTimeoutSeconds,
                "DeepSeek AI"
        );
        return extractMessageContent(responseText);
    }

    private String postJson(String url, String apiKey, Map<String, Object> payload, int timeoutSeconds, String label) {
        try {
            String body = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(Math.max(10, timeoutSeconds)))
                    .header("Authorization", "Bearer " + apiKey.trim())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.error("{} 请求失败: status={}, body={}", label, response.statusCode(), snippet(response.body()));
                throw new RuntimeException(label + "服务调用失败（HTTP " + response.statusCode() + "），请稍后重试");
            }
            return response.body();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("{} 调用异常", label, e);
            throw new RuntimeException(label + "服务暂不可用，请稍后重试");
        }
    }

    private String extractMessageContent(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                throw new RuntimeException("AI 返回格式异常：缺少 choices");
            }
            JsonNode contentNode = choices.get(0).path("message").path("content");
            if (contentNode.isTextual()) {
                return contentNode.asText();
            }
            if (contentNode.isArray()) {
                StringBuilder sb = new StringBuilder();
                for (JsonNode part : contentNode) {
                    if (part.has("text")) {
                        sb.append(part.path("text").asText(""));
                    }
                }
                return sb.toString();
            }
            return "";
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("解析 AI 响应失败: {}", snippet(responseBody), e);
            throw new RuntimeException("解析 AI 响应失败");
        }
    }

    static String normalizeAudioMime(String mimeType) {
        if (mimeType == null || mimeType.isBlank()) {
            return "audio/mpeg";
        }
        String lower = mimeType.trim().toLowerCase();
        if (lower.contains("wav")) return "audio/wav";
        if (lower.contains("aac") || lower.contains("m4a")) return "audio/mp4";
        if (lower.contains("ogg") || lower.contains("opus")) return "audio/ogg";
        if (lower.contains("webm")) return "audio/webm";
        if (lower.contains("mp3") || lower.contains("mpeg")) return "audio/mpeg";
        return lower.startsWith("audio/") ? lower : "audio/mpeg";
    }

    private String trimSlash(String url) {
        return url != null && url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private String snippet(String text) {
        if (text == null) return "";
        return text.length() <= 300 ? text : text.substring(0, 300) + "...";
    }
}
