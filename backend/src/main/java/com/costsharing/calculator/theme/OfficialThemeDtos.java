package com.costsharing.calculator.theme;

import java.util.List;
import java.util.Map;

public final class OfficialThemeDtos {

    private OfficialThemeDtos() {}

    public record CategoryDto(
            String key,
            String label,
            int sortOrder,
            boolean enabled
    ) {}

    public record PackDto(
            String key,
            String slug,
            String name,
            String categoryKey,
            String category,
            String badge,
            String tagline,
            boolean isDark,
            String bgColor,
            String bgMode,
            String accentColor,
            List<String> swatches,
            String posterUrl,
            String fabUrl,
            String fabAnimUrl,
            String fabImageFit,
            Map<String, String> backgrounds,
            Map<String, String> stickers,
            Map<String, String> quickMenuIcons,
            List<Map<String, Object>> cards,
            Map<String, Object> categorySkin,
            int sortOrder,
            String unlockMode,
            int priceCents,
            boolean enabled
    ) {}

    public record CatalogResponse(
            long version,
            boolean maintenanceMode,
            String maintenanceMessage,
            List<CategoryDto> categories,
            List<PackDto> packs
    ) {}

    public record UpsertCategoryRequest(
            String key,
            String label,
            Integer sortOrder,
            Boolean enabled
    ) {}

    public record UpsertPackRequest(
            String key,
            String slug,
            String name,
            String categoryKey,
            String badge,
            String tagline,
            Boolean isDark,
            String bgColor,
            String bgMode,
            String accentColor,
            List<String> swatches,
            String posterUrl,
            String fabUrl,
            String fabAnimUrl,
            String fabImageFit,
            Map<String, String> backgrounds,
            Map<String, String> stickers,
            Map<String, String> quickMenuIcons,
            List<Map<String, Object>> cards,
            Map<String, Object> categorySkin,
            Integer sortOrder,
            String unlockMode,
            Integer priceCents,
            Boolean enabled
    ) {}

    public record MaintenanceRequest(
            Boolean maintenanceMode,
            String maintenanceMessage
    ) {}
}
