package com.costsharing.calculator.ledger;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    List<LedgerEntry> findByAccountIdAndYearAndMonthOrderByEntryDateDescIdDesc(Long accountId, Integer year, Integer month);

    List<LedgerEntry> findByAccountIdAndYearOrderByEntryDateDescIdDesc(Long accountId, Integer year);

    List<LedgerEntry> findByAccountIdAndEntryDateOrderByIdDesc(Long accountId, LocalDate entryDate);

    Optional<LedgerEntry> findByIdAndAccountId(Long id, Long accountId);

    List<LedgerEntry> findByIdInAndAccountId(Collection<Long> ids, Long accountId);
}
