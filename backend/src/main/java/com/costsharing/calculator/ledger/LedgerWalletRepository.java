package com.costsharing.calculator.ledger;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LedgerWalletRepository extends JpaRepository<LedgerWallet, Long> {

    List<LedgerWallet> findByBookIdOrderByArchivedAscSortOrderAscIdAsc(Long bookId);

    List<LedgerWallet> findByBookIdAndArchivedFalseOrderBySortOrderAscIdAsc(Long bookId);

    List<LedgerWallet> findByIdIn(Collection<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from LedgerWallet w where w.id = :id")
    Optional<LedgerWallet> findByIdForUpdate(@Param("id") Long id);
}
