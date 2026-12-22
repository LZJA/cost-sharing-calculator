package com.costsharing.calculator.ledger;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LedgerWalletWishRepository extends JpaRepository<LedgerWalletWish, Long> {

    List<LedgerWalletWish> findByWalletIdOrderByAchievedAscSortOrderAscIdAsc(Long walletId);

    List<LedgerWalletWish> findByWalletIdInOrderByAchievedAscSortOrderAscIdAsc(Collection<Long> walletIds);

    List<LedgerWalletWish> findByBookIdOrderByAchievedAscSortOrderAscIdAsc(Long bookId);

    Optional<LedgerWalletWish> findByIdAndWalletId(Long id, Long walletId);

    List<LedgerWalletWish> findByWalletIdAndCategoryId(Long walletId, Long categoryId);

    void deleteByWalletId(Long walletId);
}
