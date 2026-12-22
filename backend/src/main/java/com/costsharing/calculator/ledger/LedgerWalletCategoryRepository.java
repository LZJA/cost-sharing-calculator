package com.costsharing.calculator.ledger;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LedgerWalletCategoryRepository extends JpaRepository<LedgerWalletCategory, Long> {

    List<LedgerWalletCategory> findByWalletIdOrderBySortOrderAscIdAsc(Long walletId);

    List<LedgerWalletCategory> findByWalletIdInOrderBySortOrderAscIdAsc(Collection<Long> walletIds);

    Optional<LedgerWalletCategory> findByIdAndWalletId(Long id, Long walletId);

    List<LedgerWalletCategory> findByIdIn(Collection<Long> ids);

    void deleteByWalletId(Long walletId);
}
