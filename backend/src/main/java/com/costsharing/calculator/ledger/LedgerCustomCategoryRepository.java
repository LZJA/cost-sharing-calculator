package com.costsharing.calculator.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LedgerCustomCategoryRepository extends JpaRepository<LedgerCustomCategory, Long> {

    List<LedgerCustomCategory> findByBookIdOrderByIdAsc(Long bookId);

    boolean existsByBookIdAndTypeAndName(Long bookId, String type, String name);

    void deleteByBookId(Long bookId);
}
