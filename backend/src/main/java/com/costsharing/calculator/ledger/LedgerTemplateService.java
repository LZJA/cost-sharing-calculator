package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.AccessException;
import com.costsharing.calculator.auth.CurrentAccount;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 记账簿快捷模板与每月固定账单服务。
 */
@Service
@RequiredArgsConstructor
public class LedgerTemplateService {

    private final LedgerEntryRepository repository;
    private final LedgerBookService bookService;
    private final LedgerCustomCategoryRepository customCategoryRepository;
    private final LedgerTemplateRepository templateRepository;
    private final LedgerSupport support;

    @Transactional
    public LedgerDtos.TemplatesResponse listTemplates(Long bookId, Integer year, Integer month) {
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        int y = year != null ? year : today.getYear();
        int m = month != null ? month : today.getMonthValue();
        LedgerSupport.validateYearMonth(y, m);
        String ym = LedgerSupport.formatYearMonth(y, m);
        Long accountId = CurrentAccount.id();
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(bookId);
        // 按「账本 + 个人」隔离：共享账本中每人仅维护和一键导入自己的快捷/固定模板，避免误导入与付款人错位
        List<LedgerTemplate> list = templateRepository
                .findByBookIdAndAccountIdOrderByRecurringDescIdDesc(access.book().getId(), accountId);

        int pending = 0;
        List<LedgerDtos.TemplateView> views = new ArrayList<>();
        for (LedgerTemplate t : list) {
            boolean applied = ym.equals(t.getLastAppliedMonth());
            if (t.isRecurring() && !applied) pending++;
            views.add(toTemplateView(t, ym));
        }
        return new LedgerDtos.TemplatesResponse(access.book().getId(), ym, pending, views);
    }

    @Transactional
    public LedgerDtos.TemplateView createTemplate(LedgerDtos.TemplateRequest request) {
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(request.getBookId());
        Long bookId = access.book().getId();
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(bookId);
        LedgerTemplate t = new LedgerTemplate();
        t.setBookId(bookId);
        t.setAccountId(CurrentAccount.id());
        applyTemplateRequest(t, request, customs);
        t = templateRepository.save(t);
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        return toTemplateView(t, LedgerSupport.formatYearMonth(today.getYear(), today.getMonthValue()));
    }

    @Transactional
    public LedgerDtos.TemplateView updateTemplate(Long id, LedgerDtos.TemplateRequest request) {
        LedgerTemplate t = templateRepository.findById(id)
                .orElseThrow(() -> new AccessException(404, "记账模板不存在"));
        bookService.resolveAccessibleBook(t.getBookId());
        if (!Objects.equals(t.getAccountId(), CurrentAccount.id())) {
            throw new AccessException(403, "仅模板创建人本人可修改此模板");
        }
        List<LedgerCustomCategory> customs = customCategoryRepository.findByBookIdOrderByIdAsc(t.getBookId());
        applyTemplateRequest(t, request, customs);
        t = templateRepository.save(t);
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);
        return toTemplateView(t, LedgerSupport.formatYearMonth(today.getYear(), today.getMonthValue()));
    }

    @Transactional
    public void deleteTemplate(Long id) {
        LedgerTemplate t = templateRepository.findById(id)
                .orElseThrow(() -> new AccessException(404, "记账模板不存在"));
        bookService.resolveAccessibleBook(t.getBookId());
        if (!Objects.equals(t.getAccountId(), CurrentAccount.id())) {
            throw new AccessException(403, "仅模板创建人本人可删除此模板");
        }
        templateRepository.delete(t);
    }

    @Transactional
    public List<LedgerEntry> applyTemplates(LedgerDtos.ApplyTemplatesRequest request) {
        LedgerBookService.AccessibleBook access = bookService.resolveAccessibleBook(request.getBookId());
        Long bookId = access.book().getId();
        Long accountId = CurrentAccount.id();
        LocalDate baseDate = request.getEntryDate() != null ? request.getEntryDate() : LocalDate.now(LedgerSupport.CHINA_ZONE);
        YearMonth ym = YearMonth.of(baseDate.getYear(), baseDate.getMonthValue());
        String ymStr = LedgerSupport.formatYearMonth(ym.getYear(), ym.getMonthValue());

        List<LedgerTemplate> found = templateRepository.findAllById(request.getTemplateIds()).stream()
                .filter(t -> Objects.equals(t.getBookId(), bookId) && Objects.equals(t.getAccountId(), accountId))
                .toList();
        if (found.isEmpty()) {
            throw new AccessException(404, "未找到可用的记账模板");
        }

        List<LedgerEntry> created = new ArrayList<>();
        for (LedgerTemplate t : found) {
            LocalDate entryDate = baseDate;
            if (t.isRecurring() && t.getDayOfMonth() != null && t.getDayOfMonth() >= 1) {
                int day = Math.min(t.getDayOfMonth(), ym.lengthOfMonth());
                entryDate = LocalDate.of(ym.getYear(), ym.getMonthValue(), day);
            }
            LedgerEntry entry = new LedgerEntry();
            entry.setBookId(bookId);
            entry.setAccountId(accountId);
            entry.setType(t.getType());
            entry.setAmount(LedgerSupport.scale(t.getAmount()));
            entry.setCategoryKey(t.getCategoryKey());
            entry.setCategoryName(t.getCategoryName());
            entry.setCategoryEmoji(t.getCategoryEmoji());
            entry.setTitle(t.getTitle());
            entry.setNote(t.getNote());
            entry.setEntryDate(entryDate);
            entry.setYear(entryDate.getYear());
            entry.setMonth(entryDate.getMonthValue());
            entry.setPaymentMethod(t.getPaymentMethod());
            entry.setSourceType("MANUAL");
            created.add(entry);
            t.setLastAppliedMonth(ymStr);
        }

        templateRepository.saveAll(found);
        List<LedgerEntry> saved = repository.saveAll(created);
        support.enrichEntries(saved, access, accountId);
        return saved;
    }

    public int countPendingRecurring(Long bookId, Long accountId, int year, int month) {
        String ym = LedgerSupport.formatYearMonth(year, month);
        List<LedgerTemplate> list = templateRepository.findByBookIdAndAccountIdOrderByRecurringDescIdDesc(bookId, accountId);
        int count = 0;
        for (LedgerTemplate t : list) {
            if (t.isRecurring() && !ym.equals(t.getLastAppliedMonth())) {
                count++;
            }
        }
        return count;
    }

    private void applyTemplateRequest(
            LedgerTemplate t, LedgerDtos.TemplateRequest req, List<LedgerCustomCategory> customs) {
        String name = req.getName() == null ? "" : req.getName().trim();
        if (name.isEmpty()) throw new IllegalArgumentException("请填写模板名称");
        if (req.getAmount() == null || req.getAmount().signum() <= 0) {
            throw new IllegalArgumentException("金额必须大于 0");
        }
        String type = LedgerCategoryCatalog.normalizeType(req.getType());
        LedgerCategoryCatalog.Category cat = LedgerCategoryCatalog.resolve(
                type, req.getCategoryKey(), req.getCategoryName(), customs);
        t.setName(LedgerSupport.trimToMax(name, 60));
        t.setType(type);
        t.setAmount(LedgerSupport.scale(req.getAmount()));
        t.setCategoryKey(cat.key());
        t.setCategoryName(cat.name());
        t.setCategoryEmoji(cat.emoji());
        String title = req.getTitle() != null && !req.getTitle().isBlank() ? req.getTitle().trim() : name;
        t.setTitle(LedgerSupport.trimToMax(title, 100));
        t.setNote(LedgerSupport.trimToMax(req.getNote(), 300));
        t.setPaymentMethod(LedgerCategoryCatalog.normalizePaymentMethod(req.getPaymentMethod()));
        t.setRecurring(req.isRecurring());
        if (req.isRecurring()) {
            int day = req.getDayOfMonth() == null ? 1 : Math.max(1, Math.min(31, req.getDayOfMonth()));
            t.setDayOfMonth(day);
        } else {
            t.setDayOfMonth(null);
        }
    }

    private LedgerDtos.TemplateView toTemplateView(LedgerTemplate t, String currentYm) {
        return new LedgerDtos.TemplateView(
                t.getId(), t.getBookId(), t.getName(), t.getType(), LedgerSupport.scale(t.getAmount()),
                t.getCategoryKey(), t.getCategoryName(), t.getTitle(), t.getNote(),
                t.getPaymentMethod(), t.isRecurring(), t.getDayOfMonth(),
                t.getLastAppliedMonth(), currentYm.equals(t.getLastAppliedMonth()));
    }
}
