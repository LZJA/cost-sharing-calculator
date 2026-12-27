package com.costsharing.calculator.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserLedgerCheckinRepository extends JpaRepository<UserLedgerCheckin, Long> {

    Optional<UserLedgerCheckin> findByAccountIdAndCheckinDate(Long accountId, LocalDate checkinDate);

    boolean existsByAccountIdAndCheckinDate(Long accountId, LocalDate checkinDate);

    List<UserLedgerCheckin> findByAccountIdAndCheckinDateBetweenOrderByCheckinDateAsc(
            Long accountId, LocalDate startDate, LocalDate endDate);

    long countByAccountIdAndCheckinDateBetween(Long accountId, LocalDate startDate, LocalDate endDate);

    @Query("SELECT DISTINCT c.checkinDate FROM UserLedgerCheckin c WHERE c.accountId = :accountId")
    List<LocalDate> findDistinctCheckinDatesByAccountId(@Param("accountId") Long accountId);

    List<UserLedgerCheckin> findByAccountIdAndCheckinDateIn(Long accountId, Collection<LocalDate> checkinDates);

    long deleteByAccountIdAndCheckinDate(Long accountId, LocalDate checkinDate);
}
