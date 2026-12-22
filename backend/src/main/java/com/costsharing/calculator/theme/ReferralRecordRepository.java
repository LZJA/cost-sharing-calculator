package com.costsharing.calculator.theme;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReferralRecordRepository extends JpaRepository<ReferralRecord, Long> {

    boolean existsByInviteeAccountId(Long inviteeAccountId);

    Optional<ReferralRecord> findByInviteeAccountId(Long inviteeAccountId);

    long countByInviterAccountId(Long inviterAccountId);

    List<ReferralRecord> findTop50ByInviterAccountIdOrderByCreatedAtDesc(Long inviterAccountId);
}
