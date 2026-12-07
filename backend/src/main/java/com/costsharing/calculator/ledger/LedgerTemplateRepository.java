package com.costsharing.calculator.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LedgerTemplateRepository extends JpaRepository<LedgerTemplate, Long> {

    List<LedgerTemplate> findByBookIdOrderByRecurringDescIdDesc(Long bookId);

    List<LedgerTemplate> findByBookIdAndAccountIdOrderByRecurringDescIdDesc(Long bookId, Long accountId);

    void deleteByBookId(Long bookId);
}
