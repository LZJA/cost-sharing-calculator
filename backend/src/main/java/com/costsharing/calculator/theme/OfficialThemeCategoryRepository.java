package com.costsharing.calculator.theme;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OfficialThemeCategoryRepository extends JpaRepository<OfficialThemeCategory, Long> {

    List<OfficialThemeCategory> findAllByOrderBySortOrderAscIdAsc();

    List<OfficialThemeCategory> findByEnabledTrueOrderBySortOrderAscIdAsc();

    Optional<OfficialThemeCategory> findByCategoryKey(String categoryKey);

    boolean existsByCategoryKey(String categoryKey);
}
