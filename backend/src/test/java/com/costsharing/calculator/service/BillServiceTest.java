package com.costsharing.calculator.service;

import com.costsharing.calculator.dto.BillRequest;
import com.costsharing.calculator.dto.PreviewRequest;
import com.costsharing.calculator.entity.Bill;
import com.costsharing.calculator.entity.Calculator;
import com.costsharing.calculator.formula.*;
import com.costsharing.calculator.repository.BillRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import com.costsharing.calculator.auth.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BillServiceTest {
    @BeforeEach void authenticate() {
        var request = new MockHttpServletRequest(); var account = new Account(); account.setId(1L);
        request.setAttribute(CurrentAccount.ATTRIBUTE, account);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
    @AfterEach void clearIdentity() { RequestContextHolder.resetRequestAttributes(); }
    @Test
    void savesCustomFeeSnapshotsAndUsesSameResultAsPreview() {
        var repository = mock(BillRepository.class);
        var calculators = mock(CalculatorService.class);
        var service = new BillService(repository, calculators);
        var calculator = new Calculator();
        calculator.setId(1L);
        var config = DefaultConfigs.lizi();
        config.setFees(List.of(new FeeConfig("trip", "交通费", "🚕")));
        calculator.setConfig(config);
        when(calculators.getById(1L)).thenReturn(calculator);
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var request = new BillRequest();
        request.setCalculatorId(1L);
        request.setYear(2026);
        request.setMonth(11);
        request.setFees(Map.of("trip", new BigDecimal("300")));
        request.setTotalDays(90);
        request.setDays(45);
        Bill saved = service.calculateAndSave(request);
        assertEquals(new BigDecimal("300.00"), saved.getTotalAmount());
        assertEquals("交通费", saved.getFees().get(0).getName());
        assertEquals(45, saved.getOwnerDays());
        assertEquals(BigDecimal.ZERO, saved.getWaterBill());
        var preview = new PreviewRequest();
        preview.setConfig(config);
        preview.setFees(request.getFees());
        preview.setTotalDays(90);
        preview.setDays(45);
        assertEquals(saved.getShares(), service.preview(preview));
        config.getFees().get(0).setName("打车费");
        assertEquals("交通费", saved.getFees().get(0).getName());
    }

    @Test
    void updateBillRecalculatesNoteAndEnforcesPermission() {
        var repository = mock(BillRepository.class);
        var calculators = mock(CalculatorService.class);
        var service = new BillService(repository, calculators);
        var calculator = new Calculator();
        calculator.setId(1L);
        calculator.setCurrentRole("OWNER");
        calculator.setConfig(DefaultConfigs.lizi());

        Bill existing = new Bill();
        existing.setId(10L);
        existing.setCalculatorId(1L);
        existing.setCreatedBy(2L);
        existing.setYear(2026);
        existing.setMonth(11);
        existing.setTotalAmount(new BigDecimal("100.00"));

        when(repository.findById(10L)).thenReturn(java.util.Optional.of(existing));
        when(calculators.getById(1L)).thenReturn(calculator);
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var req = new BillRequest();
        req.setCalculatorId(1L);
        req.setYear(2026);
        req.setMonth(12);
        req.setFees(Map.of("water", new BigDecimal("60"), "electric", new BigDecimal("180"), "gas", new BigDecimal("60")));
        req.setTotalDays(30);
        req.setDays(15);
        req.setNote("  补上月电费差价  ");

        Bill updated = service.updateBill(10L, req);
        assertEquals(12, updated.getMonth());
        assertEquals(new BigDecimal("300.00"), updated.getTotalAmount());
        assertEquals("补上月电费差价", updated.getNote());
        assertTrue(updated.isCanEdit());
        assertNotNull(updated.getShares().get(0).getDetails());

        // 非创建人普通成员不可编辑
        calculator.setCurrentRole("MEMBER");
        assertThrows(AccessException.class, () -> service.updateBill(10L, req));
    }

    @Test
    void optionalPayersComputeMinimalTransfersAndToggleSettlementStatus() {
        var repository = mock(BillRepository.class);
        var calculators = mock(CalculatorService.class);
        var service = new BillService(repository, calculators);
        var calculator = new Calculator();
        calculator.setId(1L);
        calculator.setCurrentRole("OWNER");
        calculator.setConfig(DefaultConfigs.lizi());

        when(calculators.getById(1L)).thenReturn(calculator);
        when(repository.save(any())).thenAnswer(invocation -> {
            Bill b = invocation.getArgument(0);
            if (b.getId() == null) b.setId(20L);
            return b;
        });

        // 1. 不指定垫付人：transfers 为空，unsettled 为 false（零打扰）
        var reqNoPayer = new BillRequest();
        reqNoPayer.setCalculatorId(1L);
        reqNoPayer.setYear(2026);
        reqNoPayer.setMonth(12);
        reqNoPayer.setFees(Map.of("water", new BigDecimal("100"), "electric", new BigDecimal("100"), "gas", new BigDecimal("100")));
        reqNoPayer.setTotalDays(30);
        reqNoPayer.setDays(15);
        Bill noPayerBill = service.calculateAndSave(reqNoPayer);
        assertNull(noPayerBill.getTransfers());
        assertEquals(Boolean.FALSE, noPayerBill.getUnsettled());

        reqNoPayer.setPaidAmounts(Map.of("owner", new BigDecimal("175"), "sister", new BigDecimal("125")));
        Bill mixed = service.calculateAndSave(reqNoPayer);
        assertEquals(1, mixed.getTransfers().size());
        assertEquals("datou", mixed.getTransfers().get(0).getFromKey());
        assertEquals("owner", mixed.getTransfers().get(0).getToKey());
        assertEquals(new BigDecimal("125.00"), mixed.getTransfers().get(0).getAmount());
        reqNoPayer.setPaidAmounts(Map.of("owner", new BigDecimal("175")));
        assertThrows(IllegalArgumentException.class, () -> service.calculateAndSave(reqNoPayer));
        reqNoPayer.setPaidAmounts(null);

        // 2. 指定房主垫付整单：房主应付 50，垫付 300 -> 其余两人各转 125 给房主
        reqNoPayer.setPayers(Map.of("*", "owner"));
        Bill tracked = service.calculateAndSave(reqNoPayer);
        assertNotNull(tracked.getTransfers());
        assertEquals(2, tracked.getTransfers().size());
        assertEquals(Boolean.TRUE, tracked.getUnsettled());
        assertTrue(tracked.getTransfers().stream().allMatch(t ->
                "owner".equals(t.getToKey()) && new BigDecimal("125.00").compareTo(t.getAmount()) == 0 && !t.isPaid()));

        // 3. 逐条勾选已收与一键全员已收
        when(repository.findById(20L)).thenReturn(java.util.Optional.of(tracked));
        String firstId = tracked.getTransfers().get(0).getId();
        Bill afterFirst = service.updateTransferStatus(20L, firstId, true, null);
        assertEquals(Boolean.TRUE, afterFirst.getUnsettled());
        assertEquals(1, afterFirst.getTransfers().stream().filter(BillTransfer::isPaid).count());

        Bill afterAll = service.updateTransferStatus(20L, null, null, true);
        assertEquals(Boolean.FALSE, afterAll.getUnsettled());
        assertTrue(afterAll.getTransfers().stream().allMatch(BillTransfer::isPaid));
    }
}
