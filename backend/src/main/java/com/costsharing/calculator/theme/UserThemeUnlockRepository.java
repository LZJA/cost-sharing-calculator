package com.costsharing.calculator.theme;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserThemeUnlockRepository extends JpaRepository<UserThemeUnlock, Long> {

    List<UserThemeUnlock> findByAccountIdOrderByCreatedAtDesc(Long accountId);

    boolean existsByAccountIdAndThemeKey(Long accountId, String themeKey);
}
