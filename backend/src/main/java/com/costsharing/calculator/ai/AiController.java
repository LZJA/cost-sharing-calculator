package com.costsharing.calculator.ai;

import com.costsharing.calculator.dto.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;

/**
 * AI 语音识别、智能记账解析、AI 分账配置生成与消费洞察接口。
 */
@Slf4j
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiGateway aiGateway;
    private final AiLedgerParserService ledgerParserService;
    private final AiCalculatorConfigService calculatorConfigService;
    private final AiBillFillService billFillService;
    private final AiRateLimiter rateLimiter;
    private final ObjectMapper objectMapper;

    @PostMapping(value = "/asr", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<AiDtos.AsrResponse> transcribe(@RequestPart("file") MultipartFile file) {
        try {
            if (file == null || file.isEmpty()) {
                return ApiResponse.error("录音文件不能为空");
            }
            rateLimiter.checkAudioSize(file.getSize());
            rateLimiter.checkAndAcquire("asr");
            String text = aiGateway.transcribeAudio(file.getBytes(), resolveMimeType(file));
            return ApiResponse.success(new AiDtos.AsrResponse(text));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResponse.error(e.getMessage());
        } catch (Exception e) {
            log.error("语音转文字失败", e);
            return ApiResponse.error("语音识别失败，请稍后重试");
        }
    }

    @PostMapping("/ledger/parse")
    public ApiResponse<AiDtos.LedgerParseResponse> parseLedger(@Valid @RequestBody AiDtos.LedgerParseRequest request) {
        try {
            rateLimiter.checkAndAcquire("ledger_parse");
            return ApiResponse.success(ledgerParserService.parseText(
                    request.getText(),
                    request.getReferenceDate(),
                    request.getSourceType(),
                    request.getBookId(),
                    request.getYear(),
                    request.getMonth(),
                    request.getTargetEntryId()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResponse.error(e.getMessage());
        } catch (com.costsharing.calculator.auth.AccessException e) {
            throw e;
        } catch (Exception e) {
            log.error("速记解析失败", e);
            return ApiResponse.error("速记解析失败，请稍后重试");
        }
    }

    @PostMapping(value = "/ledger/voice-parse", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<AiDtos.LedgerParseResponse> voiceParseLedger(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String referenceDate,
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Long targetEntryId) {
        try {
            if (file == null || file.isEmpty()) {
                return ApiResponse.error("录音文件不能为空");
            }
            LocalDate parsedReferenceDate = com.costsharing.calculator.config.LenientLocalDateConfig.parseLenient(referenceDate);
            rateLimiter.checkAudioSize(file.getSize());
            rateLimiter.checkAndAcquire("ledger_voice_parse");
            return ApiResponse.success(ledgerParserService.parseVoice(
                    file.getBytes(), resolveMimeType(file), parsedReferenceDate, bookId, year, month, targetEntryId));
        } catch (java.time.format.DateTimeParseException e) {
            return ApiResponse.error("参考日期格式不正确");
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResponse.error(e.getMessage());
        } catch (com.costsharing.calculator.auth.AccessException e) {
            throw e;
        } catch (Exception e) {
            log.error("语音记账解析失败", e);
            return ApiResponse.error("语音记账解析失败，请稍后重试");
        }
    }

    @PostMapping("/calculator/generate")
    public ApiResponse<AiDtos.CalculatorGenerateResponse> generateCalculator(
            @Valid @RequestBody AiDtos.CalculatorGenerateRequest request) {
        try {
            rateLimiter.checkAndAcquire("calculator_generate");
            return ApiResponse.success(calculatorConfigService.generate(request));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResponse.error(e.getMessage());
        } catch (Exception e) {
            log.error("解析分账配置失败", e);
            return ApiResponse.error("分账规则解析失败，请换个说法重试");
        }
    }

    @PostMapping(value = "/calculator/voice-generate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<AiDtos.CalculatorGenerateResponse> voiceGenerateCalculator(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String contextJson) {
        try {
            if (file == null || file.isEmpty()) {
                return ApiResponse.error("录音文件不能为空");
            }
            rateLimiter.checkAudioSize(file.getSize());
            rateLimiter.checkAndAcquire("calculator_voice_generate");
            AiDtos.CalculatorGenerateRequest context = null;
            if (contextJson != null && !contextJson.isBlank()) {
                context = objectMapper.readValue(contextJson, AiDtos.CalculatorGenerateRequest.class);
            }
            return ApiResponse.success(calculatorConfigService.generateFromVoice(
                    file.getBytes(), resolveMimeType(file), context));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResponse.error(e.getMessage());
        } catch (Exception e) {
            log.error("语音解析分账配置失败", e);
            return ApiResponse.error("语音解析分账规则失败，请重试");
        }
    }

    @PostMapping("/bill/parse")
    public ApiResponse<AiDtos.BillFillParseResponse> parseBillFill(
            @Valid @RequestBody AiDtos.BillFillParseRequest request) {
        try {
            rateLimiter.checkAndAcquire("bill_parse");
            return ApiResponse.success(billFillService.parseText(
                    request.getCalculatorId(),
                    request.getText(),
                    request.getReferenceYear(),
                    request.getReferenceMonth()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResponse.error(e.getMessage());
        } catch (com.costsharing.calculator.auth.AccessException e) {
            throw e;
        } catch (Exception e) {
            log.error("文本快填分账账单失败", e);
            return ApiResponse.error("解析失败，请重试");
        }
    }

    @PostMapping(value = "/bill/voice-parse", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<AiDtos.BillFillParseResponse> voiceParseBillFill(
            @RequestPart("file") MultipartFile file,
            @RequestParam Long calculatorId,
            @RequestParam(required = false) Integer referenceYear,
            @RequestParam(required = false) Integer referenceMonth) {
        try {
            if (file == null || file.isEmpty()) {
                return ApiResponse.error("录音文件不能为空");
            }
            rateLimiter.checkAudioSize(file.getSize());
            rateLimiter.checkAndAcquire("bill_voice_parse");
            return ApiResponse.success(billFillService.parseVoice(
                    file.getBytes(), resolveMimeType(file), calculatorId, referenceYear, referenceMonth));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResponse.error(e.getMessage());
        } catch (com.costsharing.calculator.auth.AccessException e) {
            throw e;
        } catch (Exception e) {
            log.error("语音快填分账账单失败", e);
            return ApiResponse.error("语音快填失败，请重试");
        }
    }

    @PostMapping("/ledger/insight")
    public ApiResponse<AiDtos.LedgerInsightResponse> ledgerInsight(
            @RequestBody(required = false) AiDtos.LedgerInsightRequest request) {
        try {
            Integer year = request != null ? request.getYear() : null;
            Integer month = request != null ? request.getMonth() : null;
            Long bookId = request != null ? request.getBookId() : null;
            boolean forceRefresh = request != null && Boolean.TRUE.equals(request.getForceRefresh());
            return ApiResponse.success(ledgerParserService.generateInsight(
                    year, month, bookId, forceRefresh, () -> rateLimiter.checkAndAcquire("ledger_insight")));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResponse.error(e.getMessage());
        } catch (com.costsharing.calculator.auth.AccessException e) {
            throw e;
        } catch (Exception e) {
            log.error("生成消费洞察失败", e);
            return ApiResponse.error("消费简评生成失败，请稍后重试");
        }
    }

    private String resolveMimeType(MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType != null && contentType.startsWith("audio/")) {
            return contentType;
        }
        String name = file.getOriginalFilename();
        if (name != null) {
            String lower = name.toLowerCase();
            if (lower.endsWith(".wav")) return "audio/wav";
            if (lower.endsWith(".aac") || lower.endsWith(".m4a")) return "audio/mp4";
            if (lower.endsWith(".ogg") || lower.endsWith(".opus")) return "audio/ogg";
            if (lower.endsWith(".mp3")) return "audio/mpeg";
        }
        return "audio/mpeg";
    }
}
