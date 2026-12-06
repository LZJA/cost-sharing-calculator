package com.costsharing.calculator.ledger;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LedgerBookRepository extends JpaRepository<LedgerBook, Long> {

    Optional<LedgerBook> findFirstByOwnerIdAndPersonalTrueOrderByIdAsc(Long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from LedgerBook b where b.id = :id")
    Optional<LedgerBook> lockById(@Param("id") Long id);

    List<LedgerBook> findByIdIn(Collection<Long> ids);
}
