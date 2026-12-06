package com.costsharing.calculator.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface LedgerSettlementRepository extends JpaRepository<LedgerSettlement, Long> {

    Optional<LedgerSettlement> findByBookIdAndYearAndMonth(Long bookId, Integer year, Integer month);

    void deleteByBookId(Long bookId);
}
