package com.costsharing.calculator.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LedgerBudgetRepository extends JpaRepository<LedgerBudget, Long> {

    List<LedgerBudget> findByBookIdOrderByIdAsc(Long bookId);

    Optional<LedgerBudget> findByBookIdAndCategoryKey(Long bookId, String categoryKey);

    void deleteByBookId(Long bookId);
}
