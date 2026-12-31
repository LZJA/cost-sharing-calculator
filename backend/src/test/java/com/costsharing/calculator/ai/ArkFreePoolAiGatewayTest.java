package com.costsharing.calculator.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ArkFreePoolAiGatewayTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void failsOverToNextTextModelOnQuotaExhaustedAndSkipsExhaustedModelAfterwards() {
        HttpAiGateway delegate = mock(HttpAiGateway.class);
        List<String> calledModels = new ArrayList<>();

        ArkFreePoolAiGateway.ArkTransport transport = (endpoint, apiKey, jsonBody, timeout) -> {
            String model = mapper.readTree(jsonBody).path("model").asText();
            calledModels.add(model);
            if ("m-1".equals(model)) {
                return new ArkFreePoolAiGateway.ArkResponse(
                        429,
                        "{\"error\":{\"code\":\"SetLimitExceeded\",\"message\":\"Safe experience limit exceeded\"}}"
                );
            }
            return new ArkFreePoolAiGateway.ArkResponse(
                    200,
                    "{\"choices\":[{\"message\":{\"content\":\"{\\\"ok\\\":true}\"}}]}"
            );
        };

        ArkFreePoolAiGateway gateway = new ArkFreePoolAiGateway(delegate, mapper, transport);
        gateway.setConfigForTest("test-key", "https://ark.example/api/v3", "m-1,m-2", "a-1");

        String first = gateway.chatJson("sys", "user", 0.2, 200);
        assertThat(first).isEqualTo("{\"ok\":true}");
        assertThat(calledModels).containsExactly("m-1", "m-2");
        assertThat(gateway.isExhausted("m-1")).isTrue();
        verifyNoInteractions(delegate);

        // Second request skips exhausted m-1 directly
        calledModels.clear();
        String second = gateway.chatJson("sys", "user", 0.2, 200);
        assertThat(second).isEqualTo("{\"ok\":true}");
        assertThat(calledModels).containsExactly("m-2");
    }

    @Test
    void fallsBackToDelegateWhenAllTextModelsExhausted() {
        HttpAiGateway delegate = mock(HttpAiGateway.class);
        when(delegate.chatJson(anyString(), anyString(), anyDouble(), anyInt()))
                .thenReturn("{\"fallback\":\"deepseek\"}");

        ArkFreePoolAiGateway.ArkTransport transport = (endpoint, apiKey, jsonBody, timeout) ->
                new ArkFreePoolAiGateway.ArkResponse(403, "{\"error\":{\"code\":\"SetLimitExceeded\"}}");

        ArkFreePoolAiGateway gateway = new ArkFreePoolAiGateway(delegate, mapper, transport);
        gateway.setConfigForTest("test-key", "https://ark.example/api/v3", "m-1,m-2", "a-1");

        String result = gateway.chatJson("sys", "user", 0.2, 200);
        assertThat(result).isEqualTo("{\"fallback\":\"deepseek\"}");
        assertThat(gateway.isExhausted("m-1")).isTrue();
        assertThat(gateway.isExhausted("m-2")).isTrue();
        verify(delegate).chatJson("sys", "user", 0.2, 200);
    }

    @Test
    void coolsDownInvalidJsonModelFallsBackFastAndUsesNextModelOnFollowingCall() {
        HttpAiGateway delegate = mock(HttpAiGateway.class);
        when(delegate.chatJson(anyString(), anyString(), anyDouble(), anyInt()))
                .thenReturn("{\"fallback\":\"deepseek\"}");

        ArkFreePoolAiGateway.ArkTransport transport = (endpoint, apiKey, jsonBody, timeout) -> {
            String model = mapper.readTree(jsonBody).path("model").asText();
            if ("m-1".equals(model)) {
                return new ArkFreePoolAiGateway.ArkResponse(
                        200, "{\"choices\":[{\"message\":{\"content\":\"not a json\"}}]}"
                );
            }
            return new ArkFreePoolAiGateway.ArkResponse(
                    200, "{\"choices\":[{\"message\":{\"content\":\"```json\\n{\\\"amount\\\":28}\\n```\"}}]}"
            );
        };

        ArkFreePoolAiGateway gateway = new ArkFreePoolAiGateway(delegate, mapper, transport);
        gateway.setConfigForTest("test-key", "https://ark.example/api/v3", "m-1,m-2", "a-1");

        // 1st call: m-1 returns invalid JSON -> cools down m-1 and falls back immediately to DeepSeek (fast fail-over)
        assertThat(gateway.chatJson("sys", "user", 0.2, 200)).isEqualTo("{\"fallback\":\"deepseek\"}");
        assertThat(gateway.isExhausted("m-1")).isFalse();
        verify(delegate).chatJson("sys", "user", 0.2, 200);

        // 2nd call: m-1 is in cooldown -> skips straight to m-2 and strips markdown JSON fence
        assertThat(gateway.chatJson("sys", "user", 0.2, 200)).isEqualTo("{\"amount\":28}");
    }

    @Test
    void transcribesAudioWithFreePoolAndBypassesUnsupportedFormatsToQwen() {
        HttpAiGateway delegate = mock(HttpAiGateway.class);
        when(delegate.transcribeAudio(any(byte[].class), eq("audio/webm"))).thenReturn("网页录音转写");
        when(delegate.transcribeAudio(any(byte[].class), eq("audio/mpeg"))).thenReturn("兜底Qwen转写");

        List<String> audioCalls = new ArrayList<>();
        ArkFreePoolAiGateway.ArkTransport transport = (endpoint, apiKey, jsonBody, timeout) -> {
            String model = mapper.readTree(jsonBody).path("model").asText();
            audioCalls.add(model);
            if ("a-1".equals(model)) {
                return new ArkFreePoolAiGateway.ArkResponse(429, "{\"error\":{\"code\":\"SetLimitExceeded\"}}");
            }
            return new ArkFreePoolAiGateway.ArkResponse(
                    200, "{\"choices\":[{\"message\":{\"content\":\"午饭花了35元\"}}]}"
            );
        };

        ArkFreePoolAiGateway gateway = new ArkFreePoolAiGateway(delegate, mapper, transport);
        gateway.setConfigForTest("test-key", "https://ark.example/api/v3", "m-1", "a-1,a-2");

        // Unsupported webm goes straight to Qwen ASR without touching Ark
        assertThat(gateway.transcribeAudio("fake".getBytes(), "audio/webm")).isEqualTo("网页录音转写");
        assertThat(audioCalls).isEmpty();

        // Supported mp3 fails over a-1 -> a-2 seamlessly
        assertThat(gateway.transcribeAudio("fake".getBytes(), "audio/mpeg")).isEqualTo("午饭花了35元");
        assertThat(audioCalls).containsExactly("a-1", "a-2");
        assertThat(gateway.isExhausted("a-1")).isTrue();
    }
}
