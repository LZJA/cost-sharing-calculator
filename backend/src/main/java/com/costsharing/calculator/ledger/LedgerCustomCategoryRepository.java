package com.costsharing.calculator.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LedgerCustomCategoryRepository extends JpaRepository<LedgerCustomCategory, Long> {

    List<LedgerCustomCategory> findByBookIdOrderByIdAsc(Long bookId);

    Optional<LedgerCustomCategory> findByBookIdAndCategoryKey(Long bookId, String categoryKey);

    boolean existsByBookIdAndTypeAndName(Long bookId, String type, String name);

    void deleteByBookId(Long bookId);
}
