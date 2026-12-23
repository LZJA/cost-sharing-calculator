package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.Account;
import com.costsharing.calculator.auth.AccountRepository;
import com.costsharing.calculator.auth.CurrentAccount;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:overviewmembertest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=year,month",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@Transactional
class LedgerOverviewServiceTest {

    @Autowired private AccountRepository accountRepository;
    @Autowired private LedgerBookRepository bookRepository;
    @Autowired private LedgerBookMemberRepository memberRepository;
    @Autowired private LedgerEntryRepository entryRepository;
    @Autowired private LedgerOverviewService overviewService;

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void sharedBookOverviewReturnsMemberBreakdownsAndCategoryDayWeekAmounts() {
        Account a = new Account();
        a.setOpenid("ov-member-a");
        a.setOpenidHash("hash-ov-member-a");
        a.setDisplayName("李子");
        a = accountRepository.save(a);

        Account b = new Account();
        b.setOpenid("ov-member-b");
        b.setOpenidHash("hash-ov-member-b");
        b.setDisplayName("鸽子");
        b = accountRepository.save(b);

        LedgerBook book = new LedgerBook();
        book.setName("温暖小窝");
        book.setOwnerId(a.getId());
        book.setPersonal(false);
        book = bookRepository.save(book);

        LedgerBookMember ma = new LedgerBookMember();
        ma.setBookId(book.getId());
        ma.setAccountId(a.getId());
        ma.setRole("OWNER");
        memberRepository.save(ma);

        LedgerBookMember mb = new LedgerBookMember();
        mb.setBookId(book.getId());
        mb.setAccountId(b.getId());
        mb.setRole("MEMBER");
        memberRepository.save(mb);

        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);

        LedgerEntry ea = new LedgerEntry();
        ea.setBookId(book.getId());
        ea.setAccountId(a.getId());
        ea.setType(LedgerCategoryCatalog.TYPE_EXPENSE);
        ea.setAmount(new BigDecimal("18.50"));
        ea.setCategoryKey("dining");
        ea.setCategoryName("餐饮美食");
        ea.setTitle("午饭");
        ea.setEntryDate(today);
        ea.setYear(today.getYear());
        ea.setMonth(today.getMonthValue());
        entryRepository.save(ea);

        LedgerEntry eb = new LedgerEntry();
        eb.setBookId(book.getId());
        eb.setAccountId(b.getId());
        eb.setType(LedgerCategoryCatalog.TYPE_EXPENSE);
        eb.setAmount(new BigDecimal("42.00"));
        eb.setCategoryKey("dining");
        eb.setCategoryName("餐饮美食");
        eb.setTitle("晚饭");
        eb.setEntryDate(today);
        eb.setYear(today.getYear());
        eb.setMonth(today.getMonthValue());
        entryRepository.save(eb);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setAttribute(CurrentAccount.ATTRIBUTE, a);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
        LedgerDtos.OverviewResponse resp = overviewService.getOverview(book.getId(), today.getYear(), today.getMonthValue());

        assertEquals(new BigDecimal("60.50"), resp.daySummary().expense());
        LedgerDtos.OverviewCategoryAmount totalDining = resp.categoryAmounts().stream()
                .filter(c -> "dining".equals(c.categoryKey()) && LedgerCategoryCatalog.TYPE_EXPENSE.equals(c.type()))
                .findFirst()
                .orElseThrow();
        assertEquals(new BigDecimal("60.50"), totalDining.dayAmount());
        assertEquals(new BigDecimal("60.50"), totalDining.weekAmount());

        assertEquals(2, resp.memberBreakdowns().size());
        LedgerDtos.OverviewMemberBreakdown first = resp.memberBreakdowns().get(0);
        assertTrue(first.currentUser());
        assertEquals("李子", first.displayName());
        assertEquals(new BigDecimal("18.50"), first.daySummary().expense());
        LedgerDtos.OverviewCategoryAmount aDining = first.categoryAmounts().stream()
                .filter(c -> "dining".equals(c.categoryKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(new BigDecimal("18.50"), aDining.dayAmount());

        LedgerDtos.OverviewMemberBreakdown second = resp.memberBreakdowns().get(1);
        assertFalse(second.currentUser());
        assertEquals("鸽子", second.displayName());
        assertEquals(new BigDecimal("42.00"), second.daySummary().expense());
        LedgerDtos.OverviewCategoryAmount bDining = second.categoryAmounts().stream()
                .filter(c -> "dining".equals(c.categoryKey()))
                .findFirst()
                .orElseThrow();
        assertEquals(new BigDecimal("42.00"), bDining.dayAmount());
    }
}
