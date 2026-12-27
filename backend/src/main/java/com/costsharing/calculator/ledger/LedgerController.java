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
    private final LedgerOverviewService overviewService;
    private final LedgerCheckinService checkinService;

    @GetMapping("/overview")
    public ApiResponse<LedgerDtos.OverviewResponse> overview(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        try {
            return ApiResponse.success(overviewService.getOverview(bookId, year, month));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/categories")
    public ApiResponse<Map<String, Object>> categories(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false, defaultValue = "false") boolean includeHidden) {
        return ApiResponse.success(ledgerService.categories(bookId, includeHidden));
    }

    @PostMapping("/categories/custom")
    public ApiResponse<LedgerDtos.CategoryItem> createCustomCategory(
            @Valid @RequestBody LedgerDtos.CreateCustomCategoryRequest request) {
        try {
            return ApiResponse.success(ledgerService.createCustomCategory(request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/categories/reorder")
    public ApiResponse<Void> reorderCategories(
            @Valid @RequestBody LedgerDtos.ReorderCategoriesRequest request) {
        try {
            ledgerService.reorderCategories(request);
            return ApiResponse.success();
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/categories/{categoryKey}")
    public ApiResponse<LedgerDtos.CategoryItem> updateCategory(
            @PathVariable String categoryKey,
            @Valid @RequestBody LedgerDtos.UpdateCategoryRequest request) {
        try {
            return ApiResponse.success(ledgerService.updateCategory(categoryKey, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/categories/{categoryKey}")
    public ApiResponse<Void> deleteCategory(
            @PathVariable String categoryKey,
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false, defaultValue = "true") boolean migrateChildren) {
        try {
            ledgerService.deleteCategory(categoryKey, bookId, type, migrateChildren);
            return ApiResponse.success();
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/categories/{categoryKey}/restore")
    public ApiResponse<Void> restoreCategory(
            @PathVariable String categoryKey,
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) String type) {
        try {
            ledgerService.restoreCategory(categoryKey, bookId, type);
            return ApiResponse.success();
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/categories/custom/{id}")
    public ApiResponse<Void> deleteCustomCategory(@PathVariable Long id) {
        ledgerService.deleteCustomCategory(id);
        return ApiResponse.success();
    }

    @GetMapping("/budgets")
    public ApiResponse<LedgerDtos.BudgetSummary> getBudgets(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        try {
            return ApiResponse.success(ledgerService.getBudgetSummary(bookId, year, month));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/budgets")
    public ApiResponse<LedgerDtos.BudgetSummary> saveBudgets(
            @Valid @RequestBody LedgerDtos.SaveBudgetRequest request) {
        try {
            return ApiResponse.success(ledgerService.saveBudgets(request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/templates")
    public ApiResponse<LedgerDtos.TemplatesResponse> listTemplates(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        try {
            return ApiResponse.success(ledgerService.listTemplates(bookId, year, month));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/templates")
    public ApiResponse<LedgerDtos.TemplateView> createTemplate(
            @Valid @RequestBody LedgerDtos.TemplateRequest request) {
        try {
            return ApiResponse.success(ledgerService.createTemplate(request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/templates/{id}")
    public ApiResponse<LedgerDtos.TemplateView> updateTemplate(
            @PathVariable Long id,
            @Valid @RequestBody LedgerDtos.TemplateRequest request) {
        try {
            return ApiResponse.success(ledgerService.updateTemplate(id, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/templates/{id}")
    public ApiResponse<Void> deleteTemplate(@PathVariable Long id) {
        ledgerService.deleteTemplate(id);
        return ApiResponse.success();
    }

    @PostMapping("/templates/apply")
    public ApiResponse<List<LedgerEntry>> applyTemplates(
            @Valid @RequestBody LedgerDtos.ApplyTemplatesRequest request) {
        try {
            return ApiResponse.success(ledgerService.applyTemplates(request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/settlement")
    public ApiResponse<LedgerDtos.SettlementSummary> getSettlement(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        try {
            return ApiResponse.success(ledgerService.getSettlement(bookId, year, month));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/settlement/mark")
    public ApiResponse<LedgerDtos.SettlementSummary> markSettlement(
            @Valid @RequestBody LedgerDtos.MarkSettlementRequest request) {
        try {
            return ApiResponse.success(ledgerService.markSettlement(request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/entries/export")
    public ApiResponse<LedgerDtos.ExportCsvResponse> exportCsv(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        try {
            return ApiResponse.success(ledgerService.exportCsv(bookId, year, month));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/entries/export-excel")
    public ApiResponse<LedgerDtos.ExportExcelResponse> exportExcel(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) String memberView) {
        try {
            return ApiResponse.success(ledgerService.exportExcel(bookId, year, month, memberId, memberView));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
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
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String memberView) {
        try {
            return ApiResponse.success(ledgerService.getMonthLedger(
                    bookId, year, month, date, type, categoryKey, keyword, memberId, page, pageSize, memberView));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/entries/drilldown")
    public ApiResponse<LedgerDtos.DrilldownResponse> getDrilldownEntries(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Boolean allTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String categoryKey,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer pageSize,
            @RequestParam(required = false) String memberView) {
        try {
            return ApiResponse.success(ledgerService.getDrilldownEntries(
                    bookId, year, month, allTime, date, type, categoryKey, keyword, memberId, page, pageSize, memberView));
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

    @PostMapping("/entries/batch-delete")
    public ApiResponse<LedgerDtos.BatchDeleteResponse> batchDeleteEntries(
            @Valid @RequestBody LedgerDtos.BatchDeleteRequest request) {
        try {
            return ApiResponse.success(ledgerService.batchDelete(request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/entries/link-bill")
    public ApiResponse<List<LedgerEntry>> linkSplitBill(@Valid @RequestBody LedgerDtos.LinkBillRequest request) {
        try {
            return ApiResponse.success(ledgerService.linkSplitBill(request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/entries/apply-split-result")
    public ApiResponse<LedgerDtos.ApplySplitResultResponse> applySplitResult(
            @Valid @RequestBody LedgerDtos.ApplySplitResultRequest request) {
        try {
            return ApiResponse.success(ledgerService.applySplitResult(request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/entries/transfer/preview")
    public ApiResponse<LedgerDtos.TransferPreviewResponse> previewTransfer(
            @Valid @RequestBody LedgerDtos.TransferEntriesRequest request) {
        try {
            return ApiResponse.success(ledgerService.previewTransfer(request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/entries/transfer/execute")
    public ApiResponse<LedgerDtos.TransferExecuteResponse> executeTransfer(
            @Valid @RequestBody LedgerDtos.TransferEntriesRequest request) {
        try {
            return ApiResponse.success(ledgerService.executeTransfer(request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/statistics")
    public ApiResponse<LedgerDtos.StatisticsResponse> getStatistics(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) String memberView) {
        try {
            return ApiResponse.success(ledgerService.getStatistics(bookId, year, month, memberId, memberView));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    // ======================== 攒钱荷包接口 ========================

    @GetMapping("/wallets")
    public ApiResponse<LedgerDtos.WalletListResponse> listWallets(
            @RequestParam(required = false) Long bookId,
            @RequestParam(defaultValue = "false") boolean includeArchived) {
        try {
            return ApiResponse.success(ledgerService.listWallets(bookId, includeArchived));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/wallets/surplus")
    public ApiResponse<LedgerDtos.WalletSurplusResponse> getWalletSurplus(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        try {
            return ApiResponse.success(ledgerService.getWalletSurplus(bookId, year, month));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/wallets")
    public ApiResponse<LedgerDtos.WalletSummary> createWallet(
            @Valid @RequestBody LedgerDtos.CreateWalletRequest request) {
        try {
            return ApiResponse.success(ledgerService.createWallet(request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/wallets/{id}")
    public ApiResponse<LedgerDtos.WalletDetailResponse> getWalletDetail(
            @PathVariable Long id,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) String scope,
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) String txType,
            @RequestParam(required = false) Long walletCategoryId) {
        try {
            return ApiResponse.success(ledgerService.getWalletDetail(id, year, month, scope, memberId, txType, walletCategoryId));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/wallets/{id}")
    public ApiResponse<LedgerDtos.WalletSummary> updateWallet(
            @PathVariable Long id,
            @Valid @RequestBody LedgerDtos.UpdateWalletRequest request) {
        try {
            return ApiResponse.success(ledgerService.updateWallet(id, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/wallets/{id}")
    public ApiResponse<Void> deleteWallet(@PathVariable Long id) {
        try {
            ledgerService.deleteWallet(id);
            return ApiResponse.success();
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/wallets/{id}/deposit")
    public ApiResponse<LedgerDtos.WalletDetailResponse> depositWallet(
            @PathVariable Long id,
            @Valid @RequestBody LedgerDtos.WalletDepositRequest request) {
        try {
            return ApiResponse.success(ledgerService.depositWallet(id, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/wallets/{id}/withdraw")
    public ApiResponse<LedgerDtos.WalletDetailResponse> withdrawWallet(
            @PathVariable Long id,
            @Valid @RequestBody LedgerDtos.WalletWithdrawRequest request) {
        try {
            return ApiResponse.success(ledgerService.withdrawWallet(id, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/wallets/{id}/transactions/{txId}")
    public ApiResponse<LedgerDtos.WalletDetailResponse> deleteWalletTransaction(
            @PathVariable Long id,
            @PathVariable Long txId) {
        try {
            return ApiResponse.success(ledgerService.deleteWalletTransaction(id, txId));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/wallets/{id}/transactions/{txId}/category")
    public ApiResponse<LedgerDtos.WalletTransactionView> updateWalletTransactionCategory(
            @PathVariable Long id,
            @PathVariable Long txId,
            @RequestBody(required = false) LedgerDtos.UpdateWalletTxCategoryRequest request) {
        try {
            return ApiResponse.success(ledgerService.updateWalletTransactionCategory(id, txId, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/wallets/{id}/categories")
    public ApiResponse<LedgerDtos.WalletCategoryBrief> createWalletCategory(
            @PathVariable Long id,
            @Valid @RequestBody LedgerDtos.WalletCategoryRequest request) {
        try {
            return ApiResponse.success(ledgerService.createWalletCategory(id, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/wallets/{id}/categories/{categoryId}")
    public ApiResponse<LedgerDtos.WalletCategoryBrief> updateWalletCategory(
            @PathVariable Long id,
            @PathVariable Long categoryId,
            @Valid @RequestBody LedgerDtos.WalletCategoryRequest request) {
        try {
            return ApiResponse.success(ledgerService.updateWalletCategory(id, categoryId, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/wallets/{id}/categories/{categoryId}")
    public ApiResponse<Void> deleteWalletCategory(
            @PathVariable Long id,
            @PathVariable Long categoryId) {
        try {
            ledgerService.deleteWalletCategory(id, categoryId);
            return ApiResponse.success();
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/wallets/{id}/wishes")
    public ApiResponse<LedgerDtos.WalletWishView> createWalletWish(
            @PathVariable Long id,
            @Valid @RequestBody LedgerDtos.CreateWalletWishRequest request) {
        try {
            return ApiResponse.success(ledgerService.createWalletWish(id, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PutMapping("/wallets/{id}/wishes/{wishId}")
    public ApiResponse<LedgerDtos.WalletWishView> updateWalletWish(
            @PathVariable Long id,
            @PathVariable Long wishId,
            @Valid @RequestBody LedgerDtos.UpdateWalletWishRequest request) {
        try {
            return ApiResponse.success(ledgerService.updateWalletWish(id, wishId, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/wallets/{id}/wishes/{wishId}/allocate")
    public ApiResponse<LedgerDtos.WalletWishView> allocateWalletWish(
            @PathVariable Long id,
            @PathVariable Long wishId,
            @Valid @RequestBody LedgerDtos.AllocateWalletWishRequest request) {
        try {
            return ApiResponse.success(ledgerService.allocateWalletWish(id, wishId, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/wallets/{id}/wishes/{wishId}/deallocate")
    public ApiResponse<LedgerDtos.WalletWishView> deallocateWalletWish(
            @PathVariable Long id,
            @PathVariable Long wishId,
            @Valid @RequestBody LedgerDtos.DeallocateWalletWishRequest request) {
        try {
            return ApiResponse.success(ledgerService.deallocateWalletWish(id, wishId, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/wallets/{id}/wishes/{wishId}/fulfill")
    public ApiResponse<LedgerDtos.WalletWishView> fulfillWalletWish(
            @PathVariable Long id,
            @PathVariable Long wishId,
            @Valid @RequestBody(required = false) LedgerDtos.FulfillWalletWishRequest request) {
        try {
            return ApiResponse.success(ledgerService.fulfillWalletWish(id, wishId, request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/wallets/{id}/wishes/{wishId}")
    public ApiResponse<Void> deleteWalletWish(
            @PathVariable Long id,
            @PathVariable Long wishId) {
        try {
            ledgerService.deleteWalletWish(id, wishId);
            return ApiResponse.success();
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @PostMapping("/checkins/no-spend")
    public ApiResponse<LedgerDtos.NoSpendCheckinResponse> checkinNoSpend(
            @Valid @RequestBody(required = false) LedgerDtos.NoSpendCheckinRequest request) {
        try {
            return ApiResponse.success(checkinService.checkinNoSpend(request));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @DeleteMapping("/checkins/no-spend")
    public ApiResponse<LedgerDtos.NoSpendCheckinResponse> cancelNoSpend(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        try {
            return ApiResponse.success(checkinService.cancelNoSpend(bookId, date));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }

    @GetMapping("/wishes")
    public ApiResponse<LedgerDtos.BookWishesResponse> listBookWishes(
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Long walletId) {
        try {
            return ApiResponse.success(ledgerService.listBookWishes(bookId, walletId));
        } catch (IllegalArgumentException e) {
            return ApiResponse.error(e.getMessage());
        }
    }
}
