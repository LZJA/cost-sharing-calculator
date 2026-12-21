package com.costsharing.calculator.theme;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserCustomThemeRepository extends JpaRepository<UserCustomTheme, Long> {
    List<UserCustomTheme> findByAccountIdOrderByUpdatedAtDesc(Long accountId);
    Optional<UserCustomTheme> findByAccountIdAndThemeUid(Long accountId, String themeUid);
    long countByAccountId(Long accountId);
}
