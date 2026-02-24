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

    @ConfigValue(fieldName = "investigation-description-width", comment = "Width of investigation description in pixels")
    private final int investigationDescriptionWidth;

    @ConfigValue(fieldName = "investigation-menu-title-minimessage", comment = "The MiniMessage title of the menu. Placeholders: %investigation_title%")
    private final String investigationMenuTitleMiniMessage;

    @ConfigValue(fieldName = "investigation-name-minimessage", comment = "Label showing investigation name. Placeholders: %investigation_title%")
    private final String investigationNameMiniMessage;

    @ConfigValue(fieldName = "investigation-description-minimessage", comment = "Label showing investigation description. Placeholders: %investigation_description%")
    private final String investigationDescriptionMiniMessage;

    @ConfigValue(fieldName = "investigation-status-minimessage", comment = "Label showing investigation status. Placeholders: %investigation_status%")
    private final String investigationStatusMiniMessage;

    protected final Map<String, String> placeholders;

    protected InvestigationMenuConfig(
            @Range(from = 1, to = 1024) int investigationTitleWidth,
            @Range(from = 1, to = 1024) int investigationDescriptionWidth,
            @NotNull String investigationMenuTitleMiniMessage,
            @NotNull String investigationNameMiniMessage,
            @NotNull String investigationDescriptionMiniMessage,
            @NotNull String investigationStatusMiniMessage,
            @NotNull Map<String, String> placeholders) {
        this.investigationTitleWidth = investigationTitleWidth;
        this.investigationDescriptionWidth = investigationDescriptionWidth;
        this.investigationMenuTitleMiniMessage = investigationMenuTitleMiniMessage;
        this.investigationNameMiniMessage = investigationNameMiniMessage;
        this.investigationDescriptionMiniMessage = investigationDescriptionMiniMessage;
        this.investigationStatusMiniMessage = investigationStatusMiniMessage;
        this.placeholders = placeholders;
    }

    protected static final int DEFAULT_TITLE_WIDTH = 400;
    protected static final int DEFAULT_DESCRIPTION_WIDTH = 800;

    public @NotNull Component getInvestigationName() {
        return MiniMessageUtil.parseOrPlain(investigationNameMiniMessage, placeholders);
    }

    public @NotNull Component getInvestigationDescription() {
        return MiniMessageUtil.parseOrPlain(investigationDescriptionMiniMessage, placeholders);
    }

    public @NotNull Component getInvestigationStatus() {
        return MiniMessageUtil.parseOrPlain(investigationStatusMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getInvestigationTitleWidth() {
        return investigationTitleWidth > 0 ? investigationTitleWidth : DEFAULT_TITLE_WIDTH;
    }

    public @Range(from = 1, to = 1024) int getInvestigationDescriptionWidth() {
        return investigationDescriptionWidth > 0 ? investigationDescriptionWidth : DEFAULT_DESCRIPTION_WIDTH;
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(investigationMenuTitleMiniMessage, placeholders);
    }
}

