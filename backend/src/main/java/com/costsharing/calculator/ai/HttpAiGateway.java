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
 * 基于 Java 17 HttpClient 调用阿里云百炼（qwen-audio-4-asr 语音转文字）与 DeepSeek（结构化 JSON 生成）。
 * 配置项与 high-eq-project 保持完全一致。
 */
@Slf4j
@Service
public class HttpAiGateway implements AiGateway {

    private static final String DEFAULT_NATIVE_ASR_URL =
            "https://dashscope.aliyuncs.com/api/v1/services/aigc/multimodal-generation/generation";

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

    @Value("${ai.qwen.asr-url:" + DEFAULT_NATIVE_ASR_URL + "}")
    private String qwenAsrUrl;

    @Value("${ai.qwen.asr-model:qwen-audio-4-asr}")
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
            throw new IllegalStateException("语音识别服务暂未就绪，请稍后再试");
        }

        String safeMime = normalizeAudioMime(mimeType);
        String base64 = Base64.getEncoder().encodeToString(audioBytes);
        String dataUri = "data:" + safeMime + ";base64," + base64;
        String resolvedModel = (qwenAsrModel == null || qwenAsrModel.isBlank())
                ? "qwen-audio-4-asr"
                : qwenAsrModel.trim();
        boolean useNative = isNativeAudioAsrModel(resolvedModel);

        String endpoint = useNative
                ? ((qwenAsrUrl == null || qwenAsrUrl.isBlank()) ? DEFAULT_NATIVE_ASR_URL : qwenAsrUrl.trim())
                : (trimSlash(qwenApiUrl) + "/chat/completions");

        Map<String, Object> payload = useNative
                ? buildNativeAsrPayload(resolvedModel, dataUri, resolveAudioFormat(safeMime))
                : buildCompatibleAsrPayload(resolvedModel, dataUri);

        String responseText = postJson(
                endpoint,
                qwenApiKey,
                payload,
                qwenTimeoutSeconds,
                "语音识别"
        );
        String transcript = extractAsrText(responseText);
        if (transcript.isBlank()) {
            throw new IllegalArgumentException("未听清语音内容，请靠近麦克风重试");
        }
        return transcript.trim();
    }

    @Override
    public String chatJson(String systemPrompt, String userPrompt, double temperature, int maxTokens) {
        if (deepseekApiKey == null || deepseekApiKey.isBlank()) {
            throw new IllegalStateException("速记解析服务暂未就绪，请稍后再试");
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
                "速记解析"
        );
        return extractMessageContent(responseText);
    }

    static boolean isNativeAudioAsrModel(String model) {
        if (model == null) return true;
        return model.trim().toLowerCase(Locale.ROOT).startsWith("qwen-audio-");
    }

    static Map<String, Object> buildNativeAsrPayload(String model, String dataUri, String format) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("input", Map.of(
                "messages", List.of(Map.of(
                        "role", "user",
                        "content", List.of(Map.of("audio", dataUri))
                ))
        ));
        payload.put("parameters", Map.of(
                "format", format,
                "asr_options", Map.of(
                        "language", "zh",
                        "enable_itn", true
                )
        ));
        return payload;
    }

    static Map<String, Object> buildCompatibleAsrPayload(String model, String dataUri) {
        Map<String, Object> inputAudio = new LinkedHashMap<>();
        inputAudio.put("data", dataUri);

        Map<String, Object> contentItem = new LinkedHashMap<>();
        contentItem.put("type", "input_audio");
        contentItem.put("input_audio", inputAudio);

        Map<String, Object> userMessage = new LinkedHashMap<>();
        userMessage.put("role", "user");
        userMessage.put("content", List.of(contentItem));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("messages", List.of(userMessage));
        payload.put("stream", false);
        payload.put("asr_options", Map.of("language", "zh", "enable_itn", true));
        return payload;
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
                String respBody = response.body();
                if ("语音识别".equals(label) && respBody != null && respBody.contains("ASR_RESPONSE_HAVE_NO_WORDS")) {
                    throw new IllegalArgumentException("未听清语音内容，请靠近麦克风重试");
                }
                log.error("{} 请求失败: status={}, body={}", label, response.statusCode(), snippet(respBody));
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

    String extractAsrText(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            String direct = root.path("text").asText("");
            if (!direct.isBlank()) return direct.trim();

            String outText = root.path("output").path("text").asText("");
            if (!outText.isBlank()) return outText.trim();

            String outSentence = root.path("output").path("sentence").path("text").asText("");
            if (!outSentence.isBlank()) return outSentence.trim();

            String sentence = root.path("sentence").path("text").asText("");
            if (!sentence.isBlank()) return sentence.trim();

            JsonNode outChoices = root.path("output").path("choices");
            if (outChoices.isArray() && !outChoices.isEmpty()) {
                String fromOut = extractContentFromChoice(outChoices.get(0));
                if (!fromOut.isBlank()) return fromOut.trim();
            }

            JsonNode choices = root.path("choices");
            if (choices.isArray() && !choices.isEmpty()) {
                return extractContentFromChoice(choices.get(0)).trim();
            }
            return "";
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("解析语音识别响应失败: {}", snippet(responseBody), e);
            throw new RuntimeException("语音识别响应解析失败，请稍后重试");
        }
    }

    private String extractMessageContent(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                throw new RuntimeException("解析服务返回格式异常，请稍后重试");
            }
            return extractContentFromChoice(choices.get(0));
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("解析服务响应失败: {}", snippet(responseBody), e);
            throw new RuntimeException("解析响应失败，请稍后重试");
        }
    }

    private String extractContentFromChoice(JsonNode choiceNode) {
        JsonNode contentNode = choiceNode.path("message").path("content");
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
    }

    static String resolveAudioFormat(String mimeType) {
        if (mimeType == null || mimeType.isBlank()) return "mp3";
        String lower = mimeType.toLowerCase(Locale.ROOT);
        if (lower.contains("wav")) return "wav";
        if (lower.contains("mpeg") || lower.contains("mp3")) return "mp3";
        if (lower.contains("webm")) return "webm";
        if (lower.contains("m4a")) return "m4a";
        if (lower.contains("mp4")) return "mp4";
        if (lower.contains("aac")) return "aac";
        if (lower.contains("ogg") || lower.contains("opus")) return "ogg";
        if (lower.contains("flac")) return "flac";
        return "mp3";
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
