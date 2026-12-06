package com.costsharing.calculator.ledger;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LedgerBookMemberRepository extends JpaRepository<LedgerBookMember, Long> {

    List<LedgerBookMember> findByAccountIdOrderByJoinedAtAscIdAsc(Long accountId);

    List<LedgerBookMember> findByBookIdOrderByJoinedAtAscIdAsc(Long bookId);

    List<LedgerBookMember> findByBookIdInOrderByJoinedAtAscIdAsc(Collection<Long> bookIds);

    Optional<LedgerBookMember> findByBookIdAndAccountId(Long bookId, Long accountId);

    boolean existsByBookIdAndAccountId(Long bookId, Long accountId);

    void deleteByBookIdAndAccountId(Long bookId, Long accountId);

    void deleteByBookId(Long bookId);
}
