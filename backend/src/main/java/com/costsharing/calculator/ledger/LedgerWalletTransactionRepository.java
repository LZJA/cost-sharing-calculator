package com.costsharing.calculator.ledger;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LedgerWalletTransactionRepository extends JpaRepository<LedgerWalletTransaction, Long> {

    List<LedgerWalletTransaction> findByWalletIdOrderByTxDateDescIdDesc(Long walletId);

    List<LedgerWalletTransaction> findByWalletIdOrderByTxDateAscIdAsc(Long walletId);

    List<LedgerWalletTransaction> findByWalletIdAndYearAndMonthOrderByTxDateDescIdDesc(Long walletId, int year, int month);

    List<LedgerWalletTransaction> findByWalletIdIn(Collection<Long> walletIds);

    Optional<LedgerWalletTransaction> findByLinkedEntryId(Long linkedEntryId);

    List<LedgerWalletTransaction> findByLinkedEntryIdIn(Collection<Long> linkedEntryIds);

    List<LedgerWalletTransaction> findByBookIdAndAccountIdAndSourceTypeAndSourceYearAndSourceMonth(
            Long bookId, Long accountId, String sourceType, Integer sourceYear, Integer sourceMonth);

    List<LedgerWalletTransaction> findByWalletIdAndWalletCategoryId(Long walletId, Long walletCategoryId);

    List<LedgerWalletTransaction> findByWalletIdAndWishId(Long walletId, Long wishId);

    long countByWalletIdAndTxType(Long walletId, String txType);

    void deleteByWalletId(Long walletId);
}
