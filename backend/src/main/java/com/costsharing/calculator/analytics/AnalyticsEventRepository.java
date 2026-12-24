package com.costsharing.calculator.analytics;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface AnalyticsEventRepository extends JpaRepository<AnalyticsEvent, Long> {

    List<AnalyticsEvent> findByCreatedAtGreaterThanEqualOrderByCreatedAtAsc(LocalDateTime since);

    List<AnalyticsEvent> findTop120ByAccountIdOrderByCreatedAtDesc(Long accountId);

    @Query("SELECT DISTINCT e.accountId, e.clientVersion FROM AnalyticsEvent e WHERE e.clientVersion IS NOT NULL")
    List<Object[]> findDistinctAccountClientVersions();

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM AnalyticsEvent e WHERE e.createdAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") LocalDateTime cutoff);
}
