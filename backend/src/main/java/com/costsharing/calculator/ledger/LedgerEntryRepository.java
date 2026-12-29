package com.costsharing.calculator.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    List<LedgerEntry> findByBookIdAndYearAndMonthOrderByEntryDateDescIdDesc(Long bookId, Integer year, Integer month);

    List<LedgerEntry> findByBookIdInAndYearAndMonthOrderByEntryDateDescIdDesc(Collection<Long> bookIds, Integer year, Integer month);

    List<LedgerEntry> findTop30ByBookIdOrderByEntryDateDescIdDesc(Long bookId);

    List<LedgerEntry> findByBookIdAndYearOrderByEntryDateDescIdDesc(Long bookId, Integer year);

    List<LedgerEntry> findByBookIdOrderByEntryDateDescIdDesc(Long bookId);

    List<LedgerEntry> findByAccountIdAndYearAndMonthOrderByEntryDateDescIdDesc(Long accountId, Integer year, Integer month);

    List<LedgerEntry> findByAccountIdAndYearOrderByEntryDateDescIdDesc(Long accountId, Integer year);

    List<LedgerEntry> findByAccountIdAndEntryDateOrderByIdDesc(Long accountId, LocalDate entryDate);

    boolean existsByAccountIdAndEntryDate(Long accountId, LocalDate entryDate);

    long countByAccountId(Long accountId);

    long countByBookId(Long bookId);

    @Query("SELECT COUNT(DISTINCT e.entryDate) FROM LedgerEntry e WHERE e.accountId = :accountId")
    long countDistinctEntryDateByAccountId(@Param("accountId") Long accountId);

    @Query("SELECT DISTINCT e.entryDate FROM LedgerEntry e WHERE e.accountId = :accountId")
    List<LocalDate> findDistinctEntryDatesByAccountId(@Param("accountId") Long accountId);

    @Query("SELECT DISTINCT e.entryDate FROM LedgerEntry e WHERE e.bookId = :bookId")
    List<LocalDate> findDistinctEntryDatesByBookId(@Param("bookId") Long bookId);

    boolean existsByAccountIdAndEntryDateAndType(Long accountId, LocalDate entryDate, String type);

    boolean existsByBookIdAndEntryDateAndType(Long bookId, LocalDate entryDate, String type);

    boolean existsByAccountIdAndCreatedAtGreaterThanEqual(Long accountId, LocalDateTime createdAt);

    @Query("SELECT DISTINCT e.accountId FROM LedgerEntry e WHERE e.entryDate = :entryDate AND e.accountId IN :accountIds")
    List<Long> findDistinctAccountIdsByEntryDateAndAccountIdIn(
            @Param("entryDate") LocalDate entryDate,
            @Param("accountIds") Collection<Long> accountIds);

    @Query("SELECT DISTINCT e.accountId FROM LedgerEntry e WHERE e.createdAt >= :createdAt AND e.accountId IN :accountIds")
    List<Long> findDistinctAccountIdsByCreatedAtGreaterThanEqualAndAccountIdIn(
            @Param("createdAt") LocalDateTime createdAt,
            @Param("accountIds") Collection<Long> accountIds);

    Optional<LedgerEntry> findByIdAndAccountId(Long id, Long accountId);

    List<LedgerEntry> findByIdInAndAccountId(Collection<Long> ids, Long accountId);

    List<LedgerEntry> findByBookIdAndLinkedBillId(Long bookId, Long linkedBillId);

    @Query("SELECT DISTINCT e.linkedBillId, e.bookId FROM LedgerEntry e WHERE e.linkedBillId IN :billIds AND e.bookId IN :bookIds AND (e.splitSynced = true OR (e.splitSynced IS NULL AND e.note LIKE '%回写%'))")
    List<Object[]> findSyncedBookPairs(@Param("billIds") Collection<Long> billIds, @Param("bookIds") Collection<Long> bookIds);

    List<LedgerEntry> findByBookIdAndOriginEntryIdIn(Long bookId, Collection<Long> originEntryIds);

    List<LedgerEntry> findByBookIdAndAccountIdAndEntryDateIn(Long bookId, Long accountId, Collection<LocalDate> entryDates);

    List<LedgerEntry> findByWalletIdAndWalletCategoryId(Long walletId, Long walletCategoryId);

    List<LedgerEntry> findByWalletIdAndWalletWishId(Long walletId, Long walletWishId);

    void deleteByBookId(Long bookId);

    boolean existsByAccountIdAndBookIdIsNull(Long accountId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update LedgerEntry e set e.bookId = :bookId where e.accountId = :accountId and e.bookId is null")
    int assignBookIdForLegacyEntries(@Param("accountId") Long accountId, @Param("bookId") Long bookId);
}
