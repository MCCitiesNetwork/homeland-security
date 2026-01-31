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
 */
public abstract class InvestigationMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "investigation-title-width")
    private final int investigationTitleWidth;

    @ConfigValue(fieldName = "investigation-description-width")
    private final int investigationDescriptionWidth;

    @ConfigValue(fieldName = "investigation-menu-title-minimessage")
    private final String investigationMenuTitleMiniMessage;

    @ConfigValue(fieldName = "investigation-name-minimessage")
    private final String investigationNameMiniMessage;

    @ConfigValue(fieldName = "investigation-description-minimessage")
    private final String investigationDescriptionMiniMessage;

    @ConfigValue(fieldName = "investigation-status-minimessage")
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
        return investigationTitleWidth;
    }

    public @Range(from = 1, to = 1024) int getInvestigationDescriptionWidth() {
        return investigationDescriptionWidth;
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(investigationMenuTitleMiniMessage, placeholders);
    }
}

