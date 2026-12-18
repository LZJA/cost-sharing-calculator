package com.costsharing.calculator.analytics;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface AnalyticsEventRepository extends JpaRepository<AnalyticsEvent, Long> {

    List<AnalyticsEvent> findByCreatedAtGreaterThanEqualOrderByCreatedAtAsc(LocalDateTime since);

    List<AnalyticsEvent> findTop120ByAccountIdOrderByCreatedAtDesc(Long accountId);
}
