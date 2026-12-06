package com.costsharing.calculator.ledger;

import com.costsharing.calculator.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/ledger")
@RequiredArgsConstructor
public class LedgerController {

    private final LedgerService ledgerService;

    @GetMapping("/categories")
    public ApiResponse<Map<String, Object>> categories() {
        return ApiResponse.success(ledgerService.categories());
    }

    @GetMapping("/entries")
    public ApiResponse<LedgerDtos.MonthLedgerResponse> getEntries(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String categoryKey,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long memberId) {
        try {
            return ApiResponse.success(ledgerService.getMonthLedger(
                    bookId, year, month, date, type, categoryKey, keyword, memberId));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/entries")
    public ApiResponse<List<LedgerEntry>> createEntries(@Valid @RequestBody LedgerDtos.BatchCreateRequest request) {
        try {
            return ApiResponse.success(ledgerService.createBatch(request.getBookId(), request.getEntries()));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/entries/{id}")
    public ApiResponse<LedgerEntry> updateEntry(
            @PathVariable Long id,
            @Valid @RequestBody LedgerDtos.EntryRequest request) {
        try {
            return ApiResponse.success(ledgerService.update(id, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/entries/{id}")
    public ApiResponse<Void> deleteEntry(@PathVariable Long id) {
        ledgerService.delete(id);
        return ApiResponse.success();
    }

    @PostMapping("/entries/link-bill")
    public ApiResponse<List<LedgerEntry>> linkSplitBill(@Valid @RequestBody LedgerDtos.LinkBillRequest request) {
        try {
            return ApiResponse.success(ledgerService.linkSplitBill(request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/statistics")
    public ApiResponse<LedgerDtos.StatisticsResponse> getStatistics(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        try {
            return ApiResponse.success(ledgerService.getStatistics(bookId, year, month));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
