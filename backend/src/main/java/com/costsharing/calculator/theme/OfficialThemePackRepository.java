package com.costsharing.calculator.theme;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OfficialThemePackRepository extends JpaRepository<OfficialThemePack, Long> {

    List<OfficialThemePack> findAllByOrderBySortOrderAscIdAsc();

    List<OfficialThemePack> findByEnabledTrueOrderBySortOrderAscIdAsc();

    Optional<OfficialThemePack> findByThemeKey(String themeKey);

    Optional<OfficialThemePack> findBySlug(String slug);

    long countByCategoryKey(String categoryKey);
}
