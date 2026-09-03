package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Base configuration for investigation menus.
 * Provides common fields for displaying investigation information.
 * <p>
 * Common placeholders available to all investigation menus:
 * <ul>
 *   <li>{@code %investigation_title%} - The title of the investigation</li>
 *   <li>{@code %investigation_status%} - The current status of the investigation (OPEN, CLOSED, COLD)</li>
 * </ul>
 */
public abstract class InvestigationMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "investigation-title-width", comment = "Width of investigation title in pixels")
    private final int investigationTitleWidth;

    @ConfigValue(fieldName = "investigation-menu-title-minimessage", comment = "The MiniMessage title of the menu. Placeholders: %investigation_title%")
    private final String investigationMenuTitleMiniMessage;

    @ConfigValue(fieldName = "investigation-name-minimessage", comment = "Label showing investigation name. Placeholders: %investigation_title%")
    private final String investigationNameMiniMessage;

    @ConfigValue(fieldName = "investigation-status-minimessage", comment = "Label showing investigation status. Placeholders: %investigation_status%")
    private final String investigationStatusMiniMessage;

    protected final Map<String, String> placeholders;

    protected InvestigationMenuConfig(
            @Range(from = 1, to = 1024) int investigationTitleWidth,
            @NotNull String investigationMenuTitleMiniMessage,
            @NotNull String investigationNameMiniMessage,
            @NotNull String investigationStatusMiniMessage,
            @NotNull Map<String, String> placeholders) {
        this.investigationTitleWidth = investigationTitleWidth;
        this.investigationMenuTitleMiniMessage = investigationMenuTitleMiniMessage;
        this.investigationNameMiniMessage = investigationNameMiniMessage;
        this.investigationStatusMiniMessage = investigationStatusMiniMessage;
        this.placeholders = placeholders;
    }

    protected static final int DEFAULT_TITLE_WIDTH = 400;

    public @NotNull Component getInvestigationName() {
        return MiniMessageUtil.parseOrPlain(investigationNameMiniMessage, placeholders);
    }

    public @NotNull Component getInvestigationStatus() {
        // The status is a configured label with its own colour, so it is inlined before parsing.
        // Bound as a value it would be literal text and its tags would be shown rather than applied.
        String status = placeholders.getOrDefault("%investigation_status%", "");
        String composed = MiniMessageUtil.composeTemplate(
                investigationStatusMiniMessage, Map.of("%investigation_status%", status));

        return MiniMessageUtil.parseOrPlain(composed, placeholders);
    }

    public @Range(from = 1, to = 1024) int getInvestigationTitleWidth() {
        return investigationTitleWidth > 0 ? investigationTitleWidth : DEFAULT_TITLE_WIDTH;
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(investigationMenuTitleMiniMessage, placeholders);
    }
}

