package com.costsharing.calculator.ledger;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * 记账簿统一门面服务（向后兼容调用方），按领域职责委托给对应子服务处理：
 * - {@link LedgerCategoryService}: 分类目录与自定义分类
 * - {@link LedgerBudgetService}: 月度/分类预算与共享账本月度结算
 * - {@link LedgerTemplateService}: 快捷模板与每月固定账单
 * - {@link LedgerEntryService}: 流水 CRUD、分账回写、月度与跨月下钻分页查询
 * - {@link LedgerStatisticsService}: 月度/年度统计报表与 CSV/Excel 导出
 */
@Service
@RequiredArgsConstructor
public class LedgerService {

    public static final ZoneId CHINA_ZONE = LedgerSupport.CHINA_ZONE;

    private final LedgerCategoryService categoryService;
    private final LedgerBudgetService budgetService;
    private final LedgerTemplateService templateService;
    private final LedgerEntryService entryService;
    private final LedgerStatisticsService statisticsService;
    private final LedgerTransferService transferService;
    private final LedgerWalletService walletService;

    public Map<String, Object> categories() {
        return categoryService.categories();
    }

    public Map<String, Object> categories(Long bookId) {
        return categoryService.categories(bookId);
    }

    public Map<String, Object> categories(Long bookId, boolean includeHidden) {
        return categoryService.categories(bookId, includeHidden);
    }

    public List<LedgerCustomCategory> findCustomCategoriesForBook(Long bookId) {
        return categoryService.findCustomCategoriesForBook(bookId);
    }

    public LedgerDtos.CategoryItem createCustomCategory(LedgerDtos.CreateCustomCategoryRequest request) {
        return categoryService.createCustomCategory(request);
    }

    public LedgerDtos.CategoryItem updateCategory(String categoryKey, LedgerDtos.UpdateCategoryRequest request) {
        return categoryService.updateCategory(categoryKey, request);
    }

    public void deleteCategory(String categoryKey, Long bookId, String type, boolean migrateChildren) {
        categoryService.deleteCategory(categoryKey, bookId, type, migrateChildren);
    }

    public void restoreCategory(String categoryKey, Long bookId, String type) {
        categoryService.restoreCategory(categoryKey, bookId, type);
    }

    public void reorderCategories(LedgerDtos.ReorderCategoriesRequest request) {
        categoryService.reorderCategories(request);
    }

    public void deleteCustomCategory(Long id) {
        categoryService.deleteCustomCategory(id);
    }

    public LedgerDtos.BudgetSummary saveBudgets(LedgerDtos.SaveBudgetRequest request) {
        return budgetService.saveBudgets(request);
    }

    public LedgerDtos.BudgetSummary getBudgetSummary(Long bookId, Integer year, Integer month) {
        return budgetService.getBudgetSummary(bookId, year, month);
    }

    public LedgerDtos.SettlementSummary getSettlement(Long bookId, Integer year, Integer month) {
        return budgetService.getSettlement(bookId, year, month);
    }

    public LedgerDtos.SettlementSummary markSettlement(LedgerDtos.MarkSettlementRequest request) {
        return budgetService.markSettlement(request);
    }

    public LedgerDtos.TemplatesResponse listTemplates(Long bookId, Integer year, Integer month) {
        return templateService.listTemplates(bookId, year, month);
    }

    public LedgerDtos.TemplateView createTemplate(LedgerDtos.TemplateRequest request) {
        return templateService.createTemplate(request);
    }

    public LedgerDtos.TemplateView updateTemplate(Long id, LedgerDtos.TemplateRequest request) {
        return templateService.updateTemplate(id, request);
    }

    public void deleteTemplate(Long id) {
        templateService.deleteTemplate(id);
    }

    public List<LedgerEntry> applyTemplates(LedgerDtos.ApplyTemplatesRequest request) {
        return templateService.applyTemplates(request);
    }

    public List<LedgerEntry> findEditableEntriesForAi(Long bookId, Integer year, Integer month, Long targetEntryId) {
        return entryService.findEditableEntriesForAi(bookId, year, month, targetEntryId);
    }

    public List<LedgerEntry> createBatch(List<LedgerDtos.EntryRequest> requests) {
        return entryService.createBatch(requests);
    }

    public List<LedgerEntry> createBatch(Long bookId, List<LedgerDtos.EntryRequest> requests) {
        return entryService.createBatch(bookId, requests);
    }

    public LedgerEntry update(Long id, LedgerDtos.EntryRequest request) {
        return entryService.update(id, request);
    }

    public void delete(Long id) {
        entryService.delete(id);
    }

    public LedgerDtos.BatchDeleteResponse batchDelete(LedgerDtos.BatchDeleteRequest request) {
        return entryService.batchDelete(request);
    }

    public List<LedgerEntry> linkSplitBill(LedgerDtos.LinkBillRequest request) {
        return entryService.linkSplitBill(request);
    }

    public LedgerDtos.ApplySplitResultResponse applySplitResult(LedgerDtos.ApplySplitResultRequest request) {
        return entryService.applySplitResult(request);
    }

    public LedgerDtos.TransferPreviewResponse previewTransfer(LedgerDtos.TransferEntriesRequest request) {
        return transferService.preview(request);
    }

    public LedgerDtos.TransferExecuteResponse executeTransfer(LedgerDtos.TransferEntriesRequest request) {
        return transferService.execute(request);
    }

    public LedgerDtos.MonthLedgerResponse getMonthLedger(
            Integer year, Integer month, LocalDate date, String type, String categoryKey, String keyword) {
        return entryService.getMonthLedger(year, month, date, type, categoryKey, keyword);
    }

    public LedgerDtos.MonthLedgerResponse getMonthLedger(
            Long bookId, Integer year, Integer month, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId) {
        return entryService.getMonthLedger(bookId, year, month, date, type, categoryKey, keyword, memberId);
    }

    public LedgerDtos.MonthLedgerResponse getMonthLedger(
            Long bookId, Integer year, Integer month, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId,
            Integer page, Integer pageSize) {
        return entryService.getMonthLedger(bookId, year, month, date, type, categoryKey, keyword, memberId, page, pageSize);
    }

    public LedgerDtos.MonthLedgerResponse getMonthLedger(
            Long bookId, Integer year, Integer month, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId,
            Integer page, Integer pageSize, String memberView) {
        return entryService.getMonthLedger(
                bookId, year, month, date, type, categoryKey, keyword, memberId, page, pageSize, memberView);
    }

    public LedgerDtos.DrilldownResponse getDrilldownEntries(
            Long bookId, Integer year, Integer month, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId,
            Integer page, Integer pageSize) {
        return entryService.getDrilldownEntries(bookId, year, month, date, type, categoryKey, keyword, memberId, page, pageSize);
    }

    public LedgerDtos.DrilldownResponse getDrilldownEntries(
            Long bookId, Integer year, Integer month, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId,
            Integer page, Integer pageSize, String memberView) {
        return entryService.getDrilldownEntries(
                bookId, year, month, false, date, type, categoryKey, keyword, memberId, page, pageSize, memberView);
    }

    public LedgerDtos.DrilldownResponse getDrilldownEntries(
            Long bookId, Integer year, Integer month, Boolean allTime, LocalDate date,
            String type, String categoryKey, String keyword, Long memberId,
            Integer page, Integer pageSize, String memberView) {
        return entryService.getDrilldownEntries(
                bookId, year, month, allTime, date, type, categoryKey, keyword, memberId, page, pageSize, memberView);
    }

    public LedgerDtos.StatisticsResponse getStatistics(Integer year, Integer month) {
        return statisticsService.getStatistics(year, month);
    }

    public LedgerDtos.StatisticsResponse getStatistics(Long bookId, Integer year, Integer month) {
        return statisticsService.getStatistics(bookId, year, month);
    }

    public LedgerDtos.StatisticsResponse getStatistics(Long bookId, Integer year, Integer month, Long memberId) {
        return statisticsService.getStatistics(bookId, year, month, memberId);
    }

    public LedgerDtos.StatisticsResponse getStatistics(
            Long bookId, Integer year, Integer month, Long memberId, String memberView) {
        return statisticsService.getStatistics(bookId, year, month, memberId, memberView);
    }

    public LedgerDtos.ExportCsvResponse exportCsv(Long bookId, Integer year, Integer month) {
        return statisticsService.exportCsv(bookId, year, month);
    }

    public LedgerDtos.ExportExcelResponse exportExcel(Long bookId, Integer year, Integer month) {
        return statisticsService.exportExcel(bookId, year, month);
    }

    public LedgerDtos.ExportExcelResponse exportExcel(Long bookId, Integer year, Integer month, Long memberId) {
        return statisticsService.exportExcel(bookId, year, month, memberId);
    }

    public LedgerDtos.ExportExcelResponse exportExcel(
            Long bookId, Integer year, Integer month, Long memberId, String memberView) {
        return statisticsService.exportExcel(bookId, year, month, memberId, memberView);
    }

    public List<LedgerWallet> findActiveWalletsForBook(Long bookId) {
        return walletService.findActiveWalletsForBook(bookId);
    }

    public LedgerDtos.WalletListResponse listWallets(Long bookId, boolean includeArchived) {
        return walletService.listWallets(bookId, includeArchived);
    }

    public LedgerDtos.WalletSurplusResponse getWalletSurplus(Long bookId, Integer year, Integer month) {
        return walletService.getSurplusSummary(bookId, year, month);
    }

    public LedgerDtos.WalletSummary createWallet(LedgerDtos.CreateWalletRequest request) {
        return walletService.createWallet(request);
    }

    public LedgerDtos.WalletSummary updateWallet(Long walletId, LedgerDtos.UpdateWalletRequest request) {
        return walletService.updateWallet(walletId, request);
    }

    public void deleteWallet(Long walletId) {
        walletService.deleteWallet(walletId);
    }

    public LedgerDtos.WalletDetailResponse getWalletDetail(
            Long walletId, Integer year, Integer month, String scope, Long memberId, String txType, Long walletCategoryId) {
        return walletService.getWalletDetail(walletId, year, month, scope, memberId, txType, walletCategoryId);
    }

    public LedgerDtos.WalletDetailResponse depositWallet(Long walletId, LedgerDtos.WalletDepositRequest request) {
        return walletService.deposit(walletId, request);
    }

    public LedgerDtos.WalletDetailResponse withdrawWallet(Long walletId, LedgerDtos.WalletWithdrawRequest request) {
        return walletService.withdrawManual(walletId, request);
    }

    public LedgerDtos.WalletDetailResponse deleteWalletTransaction(Long walletId, Long txId) {
        return walletService.deleteTransaction(walletId, txId);
    }

    public LedgerDtos.WalletCategoryBrief createWalletCategory(Long walletId, LedgerDtos.WalletCategoryRequest request) {
        return walletService.createWalletCategory(walletId, request);
    }

    public LedgerDtos.WalletCategoryBrief updateWalletCategory(
            Long walletId, Long categoryId, LedgerDtos.WalletCategoryRequest request) {
        return walletService.updateWalletCategory(walletId, categoryId, request);
    }

    public void deleteWalletCategory(Long walletId, Long categoryId) {
        walletService.deleteWalletCategory(walletId, categoryId);
    }

    public LedgerDtos.WalletTransactionView updateWalletTransactionCategory(
            Long walletId, Long txId, LedgerDtos.UpdateWalletTxCategoryRequest request) {
        return walletService.updateTransactionCategory(walletId, txId, request);
    }

    public LedgerDtos.WalletWishView createWalletWish(Long walletId, LedgerDtos.CreateWalletWishRequest request) {
        return walletService.createWalletWish(walletId, request);
    }

    public LedgerDtos.WalletWishView updateWalletWish(
            Long walletId, Long wishId, LedgerDtos.UpdateWalletWishRequest request) {
        return walletService.updateWalletWish(walletId, wishId, request);
    }

    public LedgerDtos.WalletWishView allocateWalletWish(
            Long walletId, Long wishId, LedgerDtos.AllocateWalletWishRequest request) {
        return walletService.allocateWishFromBalance(walletId, wishId, request);
    }

    public LedgerDtos.WalletWishView deallocateWalletWish(
            Long walletId, Long wishId, LedgerDtos.DeallocateWalletWishRequest request) {
        return walletService.deallocateWishToBalance(walletId, wishId, request);
    }

    public LedgerDtos.WalletWishView fulfillWalletWish(
            Long walletId, Long wishId, LedgerDtos.FulfillWalletWishRequest request) {
        return walletService.fulfillWalletWish(walletId, wishId, request);
    }

    public void deleteWalletWish(Long walletId, Long wishId) {
        walletService.deleteWalletWish(walletId, wishId);
    }

    public LedgerDtos.BookWishesResponse listBookWishes(Long bookId, Long walletId) {
        return walletService.listBookWishes(bookId, walletId);
    }

    static List<LedgerDtos.SettlementTransfer> simplifyDebts(List<LedgerDtos.SettlementMemberBalance> balances) {
        return LedgerSupport.simplifyDebts(balances);
    }
}
