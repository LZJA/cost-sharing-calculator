package com.costsharing.calculator.ai;

import com.costsharing.calculator.formula.CalculatorConfig;
import com.costsharing.calculator.formula.ShareResult;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * AI 接口请求与响应 DTO。
 */
public final class AiDtos {

    private AiDtos() {}

    public record AsrResponse(String text) {}

    @Data
    public static class LedgerParseRequest {
        @NotBlank(message = "请输入要记账的内容")
        private String text;
        private LocalDate referenceDate;
        private String sourceType;
        private Long bookId;
        private Integer year;
        private Integer month;
        private Long targetEntryId;
    }

    public record LedgerDraft(
            String type,
            BigDecimal amount,
            String categoryKey,
            String categoryName,
            String categoryEmoji,
            String title,
            String note,
            String entryDate,
            String paymentMethod,
            String sourceType,
            String rawInput
    ) {}

    public record LedgerUpdateProposal(
            Long entryId,
            LedgerDraft before,
            LedgerDraft after,
            List<String> changedFields,
            String reason
    ) {}

    public record LedgerParseResponse(
            String transcript,
            List<LedgerDraft> entries,
            String summary,
            String action,
            List<LedgerUpdateProposal> updates
    ) {
        public LedgerParseResponse(String transcript, List<LedgerDraft> entries, String summary) {
            this(transcript, entries, summary, "CREATE", List.of());
        }
    }

    @Data
    public static class CalculatorGenerateRequest {
        @NotBlank(message = "请口述或输入您想要的分账方案")
        private String prompt;
        private String currentName;
        private String currentDescription;
        private String currentAvatar;
        private CalculatorConfig currentConfig;
    }

    public record SamplePreview(
            String ruleName,
            BigDecimal totalAmount,
            String assumption,
            List<ShareResult> shares
    ) {}

    public record CalculatorGenerateResponse(
            String transcript,
            String name,
            String description,
            String avatar,
            CalculatorConfig config,
            String explanation,
            SamplePreview samplePreview
    ) {}

    @Data
    public static class LedgerInsightRequest {
        private Integer year;
        private Integer month;
        private Long bookId;
        private Boolean forceRefresh;
    }

    public record LedgerInsightResponse(
            String headline,
            List<String> highlights,
            List<String> suggestions,
            boolean cached
    ) {
        public LedgerInsightResponse(String headline, List<String> highlights, List<String> suggestions) {
            this(headline, highlights, suggestions, false);
        }
    }
}
