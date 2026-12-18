package com.costsharing.calculator.service;

import com.costsharing.calculator.auth.*;
import com.costsharing.calculator.dto.BillRequest;
import com.costsharing.calculator.dto.PreviewRequest;
import com.costsharing.calculator.entity.Bill;
import com.costsharing.calculator.entity.Calculator;
import com.costsharing.calculator.formula.BillInput;
import com.costsharing.calculator.formula.BillTransfer;
import com.costsharing.calculator.formula.FeeAmount;
import com.costsharing.calculator.formula.FormulaEngine;
import com.costsharing.calculator.formula.FeeCatalog;
import com.costsharing.calculator.formula.ShareResult;
import com.costsharing.calculator.formula.TransferCalculator;
import com.costsharing.calculator.ledger.LedgerBookMember;
import com.costsharing.calculator.ledger.LedgerBookMemberRepository;
import com.costsharing.calculator.ledger.LedgerBookRepository;
import com.costsharing.calculator.ledger.LedgerEntryRepository;
import com.costsharing.calculator.repository.BillRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Slf4j
@Service
public class BillService {

    private final BillRepository billRepository;
    private final CalculatorService calculatorService;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final LedgerBookRepository ledgerBookRepository;
    private final LedgerBookMemberRepository ledgerBookMemberRepository;

    @Autowired
    public BillService(BillRepository billRepository,
                       CalculatorService calculatorService,
                       LedgerEntryRepository ledgerEntryRepository,
                       LedgerBookRepository ledgerBookRepository,
                       LedgerBookMemberRepository ledgerBookMemberRepository) {
        this.billRepository = billRepository;
        this.calculatorService = calculatorService;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.ledgerBookRepository = ledgerBookRepository;
        this.ledgerBookMemberRepository = ledgerBookMemberRepository;
    }

    /** 兼容轻量单元测试构造。 */
    BillService(BillRepository billRepository, CalculatorService calculatorService) {
        this(billRepository, calculatorService, null, null, null);
    }

    public List<ShareResult> preview(PreviewRequest request) {
        BillInput input = new BillInput(
                request.getWaterBill(),
                request.getElectricBill(),
                request.getGasBill(),
                request.getTotalDays(),
                request.getDays() != null ? request.getDays() : request.getOwnerDays(),
                request.getFees(),
                request.getMemberDays());
        return FormulaEngine.calculate(request.getConfig(), request.getRuleName(), input);
    }

    @Transactional
    public Bill calculateAndSave(BillRequest request) {
        Calculator calculator = calculatorService.getById(request.getCalculatorId());
        Bill bill = new Bill();
        bill.setCalculatorId(calculator.getId());
        bill.setCreatedBy(CurrentAccount.id());
        applyBillData(bill, calculator, request);

        log.info("保存账单: calculatorId={}, {}-{}, total={}",
                calculator.getId(), request.getYear(), request.getMonth(), bill.getTotalAmount());
        Bill saved = billRepository.save(bill);
        enrichBills(List.of(saved), calculator);
        return saved;
    }

    @Transactional
    public Bill updateBill(Long id, BillRequest request) {
        Bill bill = billRepository.findById(id)
                .orElseThrow(() -> new AccessException(404, "账单不存在或无权访问"));
        Calculator calculator = calculatorService.getById(bill.getCalculatorId());
        if (request.getCalculatorId() != null && !Objects.equals(request.getCalculatorId(), bill.getCalculatorId())) {
            throw new IllegalArgumentException("不能修改账单所属的计算器");
        }
        Long currentAccountId = CurrentAccount.id();
        boolean isOwner = "OWNER".equals(calculator.getCurrentRole());
        boolean isCreator = bill.getCreatedBy() != null && Objects.equals(bill.getCreatedBy(), currentAccountId);
        if (!isOwner && !isCreator) {
            throw new AccessException(403, "仅账单创建人或计算器创建者可编辑账单");
        }
        applyBillData(bill, calculator, request);

        log.info("更新账单: id={}, calculatorId={}, {}-{}, total={}",
                bill.getId(), calculator.getId(), request.getYear(), request.getMonth(), bill.getTotalAmount());
        Bill saved = billRepository.save(bill);
        enrichBills(List.of(saved), calculator);
        return saved;
    }

    public Bill getBillById(Long id) {
        Bill bill = billRepository.findById(id)
                .orElseThrow(() -> new AccessException(404, "账单不存在或无权访问"));
        Calculator calculator = calculatorService.getById(bill.getCalculatorId());
        enrichBills(List.of(bill), calculator);
        return bill;
    }

    public Page<Bill> getBillsPage(Long calculatorId, Integer year, Integer month,
                                   Integer startYear, Integer startMonth,
                                   Integer endYear, Integer endMonth,
                                   int page, int size) {
        return getBillsPage(calculatorId, year, month, startYear, startMonth, endYear, endMonth, false, page, size);
    }

    public Page<Bill> getBillsPage(Long calculatorId, Integer year, Integer month,
                                   Integer startYear, Integer startMonth,
                                   Integer endYear, Integer endMonth,
                                   boolean unsettledOnly,
                                   int page, int size) {
        Calculator calculator = calculatorService.getById(calculatorId);
        Page<Bill> result = billRepository.findByCalculatorAndRange(
                calculatorId, year, month, startYear, startMonth, endYear, endMonth, unsettledOnly,
                PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size))));
        enrichBills(result.getContent(), calculator);
        return result;
    }

    @Transactional
    public Bill updateTransferStatus(Long id, String transferId, Boolean paid, Boolean markAllPaid) {
        Bill bill = billRepository.findById(id)
                .orElseThrow(() -> new AccessException(404, "账单不存在或无权访问"));
        Calculator calculator = calculatorService.getById(bill.getCalculatorId());
        List<BillTransfer> current = bill.getTransfers();
        if (current == null || current.isEmpty()) {
            throw new IllegalArgumentException("该账单未开启垫付收款跟踪");
        }
        String nowIso = java.time.Instant.now().toString();
        List<BillTransfer> updated = new ArrayList<>(current.size());
        boolean matched = false;
        for (BillTransfer item : current) {
            BillTransfer copy = new BillTransfer(
                    item.getId(), item.getFromKey(), item.getFromName(),
                    item.getToKey(), item.getToName(), item.getAmount(),
                    item.isPaid(), item.getPaidAt());
            if (markAllPaid != null) {
                copy.setPaid(markAllPaid);
                copy.setPaidAt(markAllPaid ? (copy.getPaidAt() != null ? copy.getPaidAt() : nowIso) : null);
                matched = true;
            } else if (transferId != null && transferId.equals(item.getId())) {
                boolean nextPaid = Boolean.TRUE.equals(paid);
                copy.setPaid(nextPaid);
                copy.setPaidAt(nextPaid ? nowIso : null);
                matched = true;
            }
            updated.add(copy);
        }
        if (!matched) {
            throw new IllegalArgumentException("找不到对应的转账记录");
        }
        bill.setTransfers(updated);
        bill.setUnsettled(TransferCalculator.hasUnsettled(updated));
        Bill saved = billRepository.save(bill);
        enrichBills(List.of(saved), calculator);
        return saved;
    }

    @Transactional
    public void deleteBill(Long id) {
        Bill bill = billRepository.findById(id).orElseThrow(() -> new AccessException(404, "账单不存在或无权访问"));
        calculatorService.requireOwner(bill.getCalculatorId());
        billRepository.delete(bill);
        log.info("删除账单: id={}", id);
    }

    private void applyBillData(Bill bill, Calculator calculator, BillRequest request) {
        BillInput input = new BillInput(
                request.getWaterBill(),
                request.getElectricBill(),
                request.getGasBill(),
                request.getTotalDays(),
                request.getDays() != null ? request.getDays() : request.getOwnerDays(),
                request.getFees(),
                request.getMemberDays());
        List<ShareResult> shares = FormulaEngine.calculate(
                calculator.getConfig(), request.getRuleName(), input);

        Map<String, BigDecimal> fees = FeeCatalog.amounts(calculator.getConfig(), input);
        BigDecimal total = fees.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        List<FeeAmount> feeSnapshots = FeeCatalog.snapshot(calculator.getConfig(), fees);
        Map<String, String> normalizedPayers = TransferCalculator.normalizePayers(request.getPayers(), calculator.getConfig());
        Map<String, BigDecimal> normalizedPaidAmounts = TransferCalculator.normalizePaidAmounts(request.getPaidAmounts(), calculator.getConfig());
        if (normalizedPaidAmounts != null
                && normalizedPaidAmounts.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add).compareTo(total) != 0) {
            throw new IllegalArgumentException("垫付金额合计与分账费用不一致，请重新核对");
        }
        List<BillTransfer> transfers = TransferCalculator.compute(
                shares, feeSnapshots, normalizedPayers, normalizedPaidAmounts, bill.getTransfers());

        bill.setYear(request.getYear());
        bill.setMonth(request.getMonth());
        bill.setFees(feeSnapshots);
        bill.setWaterBill(fees.getOrDefault("water", BigDecimal.ZERO));
        bill.setElectricBill(fees.getOrDefault("electric", BigDecimal.ZERO));
        bill.setGasBill(fees.getOrDefault("gas", BigDecimal.ZERO));
        bill.setTotalDays(request.getTotalDays());
        bill.setOwnerDays(input.getOwnerDays());
        bill.setMemberDays(request.getMemberDays() != null && !request.getMemberDays().isEmpty()
                ? new LinkedHashMap<>(request.getMemberDays()) : null);
        bill.setRuleName(request.getRuleName());
        bill.setNote(normalizeNote(request.getNote()));
        bill.setTotalAmount(total);
        bill.setShares(shares);
        bill.setPayers(normalizedPayers);
        bill.setPaidAmounts(normalizedPaidAmounts);
        bill.setTransfers(transfers.isEmpty() ? null : transfers);
        bill.setUnsettled(TransferCalculator.hasUnsettled(transfers));
    }

    private static String normalizeNote(String note) {
        if (note == null) return null;
        String trimmed = note.trim();
        if (trimmed.isEmpty()) return null;
        return trimmed.length() > 300 ? trimmed.substring(0, 300) : trimmed;
    }

    private void enrichBills(List<Bill> bills, Calculator calculator) {
        if (bills == null || bills.isEmpty()) return;
        Long currentAccountId = CurrentAccount.id();
        boolean isOwner = "OWNER".equals(calculator.getCurrentRole());
        Map<Long, List<Long>> syncedByBill = new HashMap<>();

        if (ledgerEntryRepository != null && ledgerBookRepository != null && ledgerBookMemberRepository != null && currentAccountId != null) {
            List<Long> billIds = bills.stream().map(Bill::getId).filter(Objects::nonNull).toList();
            if (!billIds.isEmpty()) {
                Set<Long> accessibleBookIds = new LinkedHashSet<>();
                ledgerBookRepository.findFirstByOwnerIdAndPersonalTrueOrderByIdAsc(currentAccountId)
                        .ifPresent(book -> accessibleBookIds.add(book.getId()));
                for (LedgerBookMember member : ledgerBookMemberRepository.findByAccountIdOrderByJoinedAtAscIdAsc(currentAccountId)) {
                    if (member.getBookId() != null) accessibleBookIds.add(member.getBookId());
                }
                if (!accessibleBookIds.isEmpty()) {
                    List<Object[]> pairs = ledgerEntryRepository.findSyncedBookPairs(billIds, accessibleBookIds);
                    for (Object[] pair : pairs) {
                        if (pair == null || pair.length < 2 || pair[0] == null || pair[1] == null) continue;
                        Long bId = ((Number) pair[0]).longValue();
                        Long bookId = ((Number) pair[1]).longValue();
                        syncedByBill.computeIfAbsent(bId, k -> new ArrayList<>()).add(bookId);
                    }
                }
            }
        }

        for (Bill bill : bills) {
            bill.setCanDelete(isOwner);
            bill.setCanEdit(isOwner || (bill.getCreatedBy() != null && Objects.equals(bill.getCreatedBy(), currentAccountId)));
            List<Long> synced = bill.getId() != null ? syncedByBill.get(bill.getId()) : null;
            bill.setSyncedBookIds(synced != null ? synced : Collections.emptyList());
        }
    }
}
