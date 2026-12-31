package com.costsharing.calculator.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HttpAiGatewayTest {

    private final HttpAiGateway gateway = new HttpAiGateway(new ObjectMapper());

    @Test
    void extractsTranscriptFromNativeQwenAudio4AndLegacyResponses() {
        String nativeJson = """
                {
                  "sentence": {"sentence_id": 1, "text": "午饭花了35.5元"},
                  "text": "午饭花了35.5元",
                  "output": {"text": "午饭花了35.5元"}
                }
                """;
        assertThat(gateway.extractAsrText(nativeJson)).isEqualTo("午饭花了35.5元");

        String nestedOnly = """
                {"output": {"sentence": {"text": "超市买菜68块"}}}
                """;
        assertThat(gateway.extractAsrText(nestedOnly)).isEqualTo("超市买菜68块");

        String legacyJson = """
                {"choices": [{"message": {"content": "打车花了22块"}}]}
                """;
        assertThat(gateway.extractAsrText(legacyJson)).isEqualTo("打车花了22块");
    }

    @Test
    void detectsNativeAsrModelAndResolvesAudioFormats() {
        assertThat(HttpAiGateway.isNativeAudioAsrModel("qwen-audio-4-asr")).isTrue();
        assertThat(HttpAiGateway.isNativeAudioAsrModel("qwen-audio-3.1-asr-flash")).isTrue();
        assertThat(HttpAiGateway.isNativeAudioAsrModel("qwen3-asr-flash")).isFalse();

        assertThat(HttpAiGateway.resolveAudioFormat("audio/mpeg")).isEqualTo("mp3");
        assertThat(HttpAiGateway.resolveAudioFormat("audio/mp4")).isEqualTo("mp4");
        assertThat(HttpAiGateway.resolveAudioFormat("audio/wav")).isEqualTo("wav");
        assertThat(HttpAiGateway.resolveAudioFormat("audio/webm")).isEqualTo("webm");
    }
}
