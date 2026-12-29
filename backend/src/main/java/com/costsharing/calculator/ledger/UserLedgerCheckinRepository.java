package com.costsharing.calculator.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserLedgerCheckinRepository extends JpaRepository<UserLedgerCheckin, Long> {

    Optional<UserLedgerCheckin> findByAccountIdAndBookIdAndCheckinDate(Long accountId, Long bookId, LocalDate checkinDate);

    boolean existsByAccountIdAndBookIdAndCheckinDate(Long accountId, Long bookId, LocalDate checkinDate);

    boolean existsByAccountIdAndCheckinDate(Long accountId, LocalDate checkinDate);

    @Query("SELECT DISTINCT c.accountId FROM UserLedgerCheckin c WHERE c.checkinDate = :checkinDate AND c.accountId IN :accountIds")
    List<Long> findDistinctAccountIdsByCheckinDateAndAccountIdIn(
            @Param("checkinDate") LocalDate checkinDate,
            @Param("accountIds") Collection<Long> accountIds);

    List<UserLedgerCheckin> findByAccountIdAndBookIdAndCheckinDateBetweenOrderByCheckinDateAsc(
            Long accountId, Long bookId, LocalDate startDate, LocalDate endDate);

    long countByAccountIdAndBookIdAndCheckinDateBetween(Long accountId, Long bookId, LocalDate startDate, LocalDate endDate);

    @Query("SELECT DISTINCT c.checkinDate FROM UserLedgerCheckin c WHERE c.accountId = :accountId")
    List<LocalDate> findDistinctCheckinDatesByAccountId(@Param("accountId") Long accountId);

    @Query("SELECT DISTINCT c.checkinDate FROM UserLedgerCheckin c WHERE c.accountId = :accountId AND c.bookId = :bookId")
    List<LocalDate> findDistinctCheckinDatesByAccountIdAndBookId(@Param("accountId") Long accountId, @Param("bookId") Long bookId);

    List<UserLedgerCheckin> findByBookIdAndCheckinDateIn(Long bookId, Collection<LocalDate> checkinDates);

    long deleteByAccountIdAndBookIdAndCheckinDate(Long accountId, Long bookId, LocalDate checkinDate);

    void deleteByBookId(Long bookId);

    @Query("SELECT DISTINCT c.accountId FROM UserLedgerCheckin c WHERE c.bookId IS NULL")
    List<Long> findDistinctAccountIdsWithNullBookId();

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE UserLedgerCheckin c SET c.bookId = :bookId WHERE c.accountId = :accountId AND c.bookId IS NULL")
    int assignBookIdForLegacyCheckins(@Param("accountId") Long accountId, @Param("bookId") Long bookId);
}
