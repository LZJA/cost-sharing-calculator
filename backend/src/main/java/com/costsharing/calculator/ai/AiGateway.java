package com.costsharing.calculator.ai;

/**
 * AI 与语音识别网关抽象：
 * - transcribeAudio：阿里云百炼 Qwen ASR（qwen-audio-4-asr）语音转文字
 * - chatJson：DeepSeek 大模型结构化 JSON 生成
 */
public interface AiGateway {

    String transcribeAudio(byte[] audioBytes, String mimeType);

    String chatJson(String systemPrompt, String userPrompt, double temperature, int maxTokens);
}
