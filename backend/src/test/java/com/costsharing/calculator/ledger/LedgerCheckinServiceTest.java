package com.costsharing.calculator.ledger;

import com.costsharing.calculator.auth.Account;
import com.costsharing.calculator.auth.AccountRepository;
import com.costsharing.calculator.auth.CurrentAccount;
import com.costsharing.calculator.reminder.ReminderService;
import com.costsharing.calculator.reminder.UserReminderPreference;
import com.costsharing.calculator.reminder.UserReminderPreferenceRepository;
import com.costsharing.calculator.reminder.WechatSubscribeClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:checkintest;MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=year,month",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never",
        "wechat.subscribe.scheduling-enabled=false"
})
@Transactional
class LedgerCheckinServiceTest {

    @Autowired private AccountRepository accountRepository;
    @Autowired private LedgerBookRepository bookRepository;
    @Autowired private LedgerBookService bookService;
    @Autowired private LedgerEntryService entryService;
    @Autowired private LedgerCheckinService checkinService;
    @Autowired private LedgerOverviewService overviewService;
    @Autowired private LedgerStatisticsService statisticsService;
    @Autowired private UserLedgerCheckinRepository checkinRepository;
    @Autowired private UserReminderPreferenceRepository prefRepository;
    @Autowired private ReminderService reminderService;

    @MockBean private WechatSubscribeClient subscribeClient;

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    private Account setupAccount(String openid) {
        Account acc = new Account();
        acc.setOpenid(openid);
        acc.setOpenidHash("hash-" + openid);
        acc.setDisplayName("测试用户");
        acc = accountRepository.save(acc);

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setAttribute(CurrentAccount.ATTRIBUTE, acc);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
        return acc;
    }

    private LedgerDtos.EntryRequest buildEntryReq(String type, LocalDate date, String amount, String title) {
        LedgerDtos.EntryRequest r = new LedgerDtos.EntryRequest();
        r.setType(type);
        r.setEntryDate(date);
        r.setAmount(new BigDecimal(amount));
        r.setTitle(title);
        r.setCategoryKey(LedgerCategoryCatalog.TYPE_INCOME.equals(type) ? "salary" : "dining");
        return r;
    }

    @Test
    void noSpendCheckinMakeupWindowStreakAutoResolveAndReminderSkip() {
        Account acc = setupAccount("checkin-user-1");
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);

        // 昨天有支出记录
        entryService.createBatch(List.of(buildEntryReq(LedgerCategoryCatalog.TYPE_EXPENSE, today.minusDays(1), "25.00", "午饭")));

        // 1. 边界校验：未来日期 & 超过 3 天前均拒绝
        LedgerDtos.NoSpendCheckinRequest futureReq = new LedgerDtos.NoSpendCheckinRequest();
        futureReq.setDate(today.plusDays(1));
        assertThrows(IllegalArgumentException.class, () -> checkinService.checkinNoSpend(futureReq));

        LedgerDtos.NoSpendCheckinRequest tooOldReq = new LedgerDtos.NoSpendCheckinRequest();
        tooOldReq.setDate(today.minusDays(4));
        assertThrows(IllegalArgumentException.class, () -> checkinService.checkinNoSpend(tooOldReq));

        // 昨天已有支出，不能打无消费卡
        LedgerDtos.NoSpendCheckinRequest conflictReq = new LedgerDtos.NoSpendCheckinRequest();
        conflictReq.setDate(today.minusDays(1));
        assertThrows(IllegalArgumentException.class, () -> checkinService.checkinNoSpend(conflictReq));

        // 2. 前天(-2) 与大前天(-3) 可补卡，今天(0) 打卡 → 连续 4 天！
        LedgerDtos.NoSpendCheckinRequest d3 = new LedgerDtos.NoSpendCheckinRequest();
        d3.setDate(today.minusDays(3));
        d3.setReasonTag("cook");
        checkinService.checkinNoSpend(d3);

        LedgerDtos.NoSpendCheckinRequest d2 = new LedgerDtos.NoSpendCheckinRequest();
        d2.setDate(today.minusDays(2));
        d2.setReasonTag("restraint");
        checkinService.checkinNoSpend(d2);

        LedgerDtos.NoSpendCheckinRequest d0 = new LedgerDtos.NoSpendCheckinRequest();
        d0.setDate(today);
        d0.setReasonTag("home");
        LedgerDtos.NoSpendCheckinResponse todayRes = checkinService.checkinNoSpend(d0);

        assertTrue(todayRes.newlyCreated());
        assertTrue(todayRes.todayNoSpendCheckedIn());
        assertEquals(4, todayRes.streakDays());
        assertEquals(4L, todayRes.ledgerDaysCount());
        assertEquals("home", todayRes.reasonTag());

        // 3. 当天新增 INCOME 收入不消解无消费打卡
        List<LedgerEntry> incSaved = entryService.createBatch(List.of(
                buildEntryReq(LedgerCategoryCatalog.TYPE_INCOME, today, "100.00", "退款")));
        assertNull(incSaved.get(0).getClearedNoSpendCheckin());
        assertTrue(checkinRepository.existsByAccountIdAndCheckinDate(acc.getId(), today));

        // 4. 首页总览与统计页均反映无消费状态
        LedgerDtos.OverviewResponse ov = overviewService.getOverview(null, today.getYear(), today.getMonthValue());
        assertTrue(ov.todayNoSpendCheckedIn());
        assertEquals("home", ov.todayNoSpendReasonTag());
        assertEquals(4, ov.streakDays());
        assertEquals(4L, ov.ledgerDaysCount());

        LedgerDtos.StatisticsResponse monthStats = statisticsService.getStatistics(null, today.getYear(), today.getMonthValue());
        assertTrue(monthStats.noSpendDays() >= 1);

        // 5. 20:00 微信提醒检测到今日已无消费打卡，应自动跳过
        when(subscribeClient.isConfigured()).thenReturn(true);
        UserReminderPreference pref = new UserReminderPreference();
        pref.setAccountId(acc.getId());
        pref.setDailyReminderEnabled(true);
        pref.setDailyRemindHour(20);
        pref.setDailyRemindMinute(0);
        pref.setDailyQuota(5);
        prefRepository.save(pref);

        int sent = reminderService.dispatchDueDailyReminders(
                ZonedDateTime.of(today, LocalTime.of(20, 5), LedgerSupport.CHINA_ZONE));
        assertEquals(0, sent);
        verify(subscribeClient, never()).sendSubscribeMessage(anyString(), anyString(), anyString(), anyMap());

        // 6. 晚上又产生一笔 EXPENSE 支出 → 自动消解今天无消费打卡，但连续天数依然是 4 天
        List<LedgerEntry> expSaved = entryService.createBatch(List.of(
                buildEntryReq(LedgerCategoryCatalog.TYPE_EXPENSE, today, "38.00", "晚餐")));
        assertEquals(Boolean.TRUE, expSaved.get(0).getClearedNoSpendCheckin());
        assertFalse(checkinRepository.existsByAccountIdAndCheckinDate(acc.getId(), today));

        LedgerDtos.OverviewResponse ovAfter = overviewService.getOverview(null, today.getYear(), today.getMonthValue());
        assertFalse(ovAfter.todayNoSpendCheckedIn());
        assertEquals(4, ovAfter.streakDays());
        assertEquals(4L, ovAfter.ledgerDaysCount());
    }

    @Test
    void noSpendCheckinIsIsolatedPerBook() {
        Account acc = setupAccount("checkin-book-iso-user");
        LocalDate today = LocalDate.now(LedgerSupport.CHINA_ZONE);

        LedgerBook personalBook = bookService.ensurePersonalBook(acc.getId());
        LedgerDtos.CreateBookRequest createShared = new LedgerDtos.CreateBookRequest();
        createShared.setName("温暖小窝");
        LedgerDtos.BookSummary sharedSummary = bookService.createBook(createShared);
        Long personalBookId = personalBook.getId();
        Long sharedBookId = sharedSummary.id();

        // 1. 共享账本今天记了一笔支出，个人账本今天仍是 0 支出
        LedgerDtos.EntryRequest sharedExp = buildEntryReq(LedgerCategoryCatalog.TYPE_EXPENSE, today, "68.00", "买菜");
        entryService.createBatch(sharedBookId, List.of(sharedExp));

        // 2. 共享账本今天不能打无消费卡
        LedgerDtos.NoSpendCheckinRequest sharedCheckin = new LedgerDtos.NoSpendCheckinRequest();
        sharedCheckin.setBookId(sharedBookId);
        sharedCheckin.setDate(today);
        assertThrows(IllegalArgumentException.class, () -> checkinService.checkinNoSpend(sharedCheckin));

        // 3. 个人账本今天未消费，仍可独立打无消费卡！
        LedgerDtos.NoSpendCheckinRequest personalCheckin = new LedgerDtos.NoSpendCheckinRequest();
        personalCheckin.setBookId(personalBookId);
        personalCheckin.setDate(today);
        personalCheckin.setReasonTag("home");
        LedgerDtos.NoSpendCheckinResponse personalRes = checkinService.checkinNoSpend(personalCheckin);
        assertTrue(personalRes.newlyCreated());
        assertTrue(personalRes.todayNoSpendCheckedIn());
        assertEquals(1, personalRes.monthNoSpendDays());

        // 4. 首页/统计按账本严格隔离无消费状态
        LedgerDtos.OverviewResponse personalOv = overviewService.getOverview(personalBookId, today.getYear(), today.getMonthValue());
        LedgerDtos.OverviewResponse sharedOv = overviewService.getOverview(sharedBookId, today.getYear(), today.getMonthValue());
        assertTrue(personalOv.todayNoSpendCheckedIn());
        assertEquals(1, personalOv.monthNoSpendDays());
        assertFalse(sharedOv.todayNoSpendCheckedIn());
        assertEquals(0, sharedOv.monthNoSpendDays());

        LedgerDtos.StatisticsResponse personalStats = statisticsService.getStatistics(personalBookId, today.getYear(), today.getMonthValue());
        LedgerDtos.StatisticsResponse sharedStats = statisticsService.getStatistics(sharedBookId, today.getYear(), today.getMonthValue());
        assertEquals(1, personalStats.noSpendDays());
        assertEquals(0, sharedStats.noSpendDays());

        // 5. 在共享账本再记一笔支出，不会消解个人账本的无消费打卡
        LedgerDtos.EntryRequest sharedExp2 = buildEntryReq(LedgerCategoryCatalog.TYPE_EXPENSE, today, "18.00", "奶茶");
        List<LedgerEntry> savedShared2 = entryService.createBatch(sharedBookId, List.of(sharedExp2));
        assertNull(savedShared2.get(0).getClearedNoSpendCheckin());
        assertTrue(checkinRepository.existsByAccountIdAndBookIdAndCheckinDate(acc.getId(), personalBookId, today));

        // 6. 在个人账本记支出后，才会消解个人账本的无消费打卡
        LedgerDtos.EntryRequest personalExp = buildEntryReq(LedgerCategoryCatalog.TYPE_EXPENSE, today, "12.00", "早饭");
        List<LedgerEntry> savedPersonal = entryService.createBatch(personalBookId, List.of(personalExp));
        assertEquals(Boolean.TRUE, savedPersonal.get(0).getClearedNoSpendCheckin());
        assertFalse(checkinRepository.existsByAccountIdAndBookIdAndCheckinDate(acc.getId(), personalBookId, today));
    }
}
