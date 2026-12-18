package com.costsharing.calculator.reminder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 共享账本有新流水写入后发布的领域事件（事务提交后异步通知账本同伴）。
 */
public record SharedLedgerEntriesCreatedEvent(
        Long bookId,
        String bookName,
        Long actorAccountId,
        String actorName,
        int entryCount,
        BigDecimal totalAmount,
        String firstEntryTitle,
        LocalDateTime occurredAt
) {
}
