package com.costsharing.calculator.ledger;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LedgerBookInvitationRepository extends JpaRepository<LedgerBookInvitation, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from LedgerBookInvitation i where i.tokenHash = :hash")
    Optional<LedgerBookInvitation> lockByHash(@Param("hash") String hash);

    Optional<LedgerBookInvitation> findByTokenHash(String hash);

    @Query("select i.bookId from LedgerBookInvitation i where i.tokenHash = :hash")
    Optional<Long> findBookIdByHash(@Param("hash") String hash);

    List<LedgerBookInvitation> findByBookIdOrderByIdDesc(Long bookId);

    void deleteByBookId(Long bookId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update LedgerBookInvitation i set i.revoked = true where i.bookId = :bookId and i.revoked = false")
    void revokeAll(@Param("bookId") Long bookId);
}
