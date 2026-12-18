package com.costsharing.calculator.reminder;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserReminderPreferenceRepository extends JpaRepository<UserReminderPreference, Long> {

    Optional<UserReminderPreference> findByAccountId(Long accountId);

    List<UserReminderPreference> findByDailyReminderEnabledTrueAndDailyQuotaGreaterThan(int minQuota);

    List<UserReminderPreference> findByAccountIdInAndPartnerNotifyEnabledTrueAndPartnerQuotaGreaterThan(
            Collection<Long> accountIds, int minQuota);
}
