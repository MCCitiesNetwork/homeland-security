package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the investigation clues list menu.
 * Shows all clues associated with an investigation.
 */
@Configurable(name = "GeneratedInvestigationClueListMenuConfig")
public class InvestigationClueListMenuConfig extends InvestigationMenuConfig {

    @ConfigValue(fieldName = "clue-item-button-minimessage")
    private final String clueItemButtonMiniMessage;

    @ConfigValue(fieldName = "clue-item-button-width")
    private final int clueItemButtonWidth;

    @ConfigValue(fieldName = "clue-type-label-minimessage")
    private final String clueTypeLabelMiniMessage;

    @ConfigValue(fieldName = "clue-type-label-width")
    private final int clueTypeLabelWidth;

    @ConfigValue(fieldName = "next-page-button-minimessage")
    private final String nextPageButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-width")
    private final int nextPageButtonWidth;

    @ConfigValue(fieldName = "previous-page-button-minimessage")
    private final String previousPageButtonMiniMessage;

    @ConfigValue(fieldName = "previous-page-button-width")
    private final int previousPageButtonWidth;

    @ConfigValue(fieldName = "back-button-minimessage")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width")
    private final int backButtonWidth;

    @ConfigValue(fieldName = "no-clues-minimessage")
    private final String noCluesMiniMessage;

    public InvestigationClueListMenuConfig(
            @Range(from = 1, to = 1024) int investigationTitleWidth,
            @Range(from = 1, to = 1024) int investigationDescriptionWidth,
            @NotNull String investigationMenuTitleMiniMessage,
            @NotNull String investigationNameMiniMessage,
            @NotNull String investigationDescriptionMiniMessage,
            @NotNull String investigationStatusMiniMessage,
            @NotNull String clueItemButtonMiniMessage,
            @Range(from = 1, to = 1024) int clueItemButtonWidth,
            @NotNull String clueTypeLabelMiniMessage,
            @Range(from = 1, to = 1024) int clueTypeLabelWidth,
            @NotNull String nextPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int nextPageButtonWidth,
            @NotNull String previousPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int previousPageButtonWidth,
            @NotNull String backButtonMiniMessage,
            @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull String noCluesMiniMessage,
            @NotNull Map<String, String> placeholders) {
        super(investigationTitleWidth, investigationDescriptionWidth,
                investigationMenuTitleMiniMessage, investigationNameMiniMessage,
                investigationDescriptionMiniMessage, investigationStatusMiniMessage,
                placeholders);
        this.clueItemButtonMiniMessage = clueItemButtonMiniMessage;
        this.clueItemButtonWidth = clueItemButtonWidth;
        this.clueTypeLabelMiniMessage = clueTypeLabelMiniMessage;
        this.clueTypeLabelWidth = clueTypeLabelWidth;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.nextPageButtonWidth = nextPageButtonWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.previousPageButtonWidth = previousPageButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.noCluesMiniMessage = noCluesMiniMessage;
    }

    public InvestigationClueListMenuConfig(@NotNull GeneratedInvestigationClueListMenuConfig config, @NotNull Map<String, String> placeholders) {
        super(
                config.getInvestigationTitleWidth(),
                config.getInvestigationDescriptionWidth(),
                config.getInvestigationMenuTitleMiniMessage(),
                config.getInvestigationNameMiniMessage(),
                config.getInvestigationDescriptionMiniMessage(),
                config.getInvestigationStatusMiniMessage(),
                placeholders
        );
        this.clueItemButtonMiniMessage = config.getClueItemButtonMiniMessage();
        this.clueItemButtonWidth = config.getClueItemButtonWidth();
        this.clueTypeLabelMiniMessage = config.getClueTypeLabelMiniMessage();
        this.clueTypeLabelWidth = config.getClueTypeLabelWidth();
        this.nextPageButtonMiniMessage = config.getNextPageButtonMiniMessage();
        this.nextPageButtonWidth = config.getNextPageButtonWidth();
        this.previousPageButtonMiniMessage = config.getPreviousPageButtonMiniMessage();
        this.previousPageButtonWidth = config.getPreviousPageButtonWidth();
        this.backButtonMiniMessage = config.getBackButtonMiniMessage();
        this.backButtonWidth = config.getBackButtonWidth();
        this.noCluesMiniMessage = config.getNoCluesMiniMessage();
    }

    public @NotNull Component getClueItemButton() {
        return MiniMessageUtil.parseOrPlain(clueItemButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getClueItemButtonWidth() {
        return clueItemButtonWidth;
    }

    public @NotNull Component getClueTypeLabel() {
        return MiniMessageUtil.parseOrPlain(clueTypeLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getClueTypeLabelWidth() {
        return clueTypeLabelWidth;
    }

    public @NotNull Component getNextPageButton() {
        return MiniMessageUtil.parseOrPlain(nextPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getNextPageButtonWidth() {
        return nextPageButtonWidth;
    }

    public @NotNull Component getPreviousPageButton() {
        return MiniMessageUtil.parseOrPlain(previousPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPreviousPageButtonWidth() {
        return previousPageButtonWidth;
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth;
    }

    public @NotNull Component getNoCluesMessage() {
        return MiniMessageUtil.parseOrPlain(noCluesMiniMessage, placeholders);
    }

    @Contract(" -> new")
    public static @NotNull InvestigationClueListMenuConfig createTestConfig() {
        return new InvestigationClueListMenuConfig(
                400,                                              // investigationTitleWidth
                800,                                              // investigationDescriptionWidth
                "<gold>Investigation Clues</gold>",              // investigationMenuTitleMiniMessage
                "<yellow>%investigation_name%</yellow>",         // investigationNameMiniMessage
                "<gray>%investigation_description%</gray>",      // investigationDescriptionMiniMessage
                "<aqua>Status: %investigation_status%</aqua>",   // investigationStatusMiniMessage
                "<white>%clue_name%</white>",                    // clueItemButtonMiniMessage
                300,                                              // clueItemButtonWidth
                "<gray>Type: %clue_type%</gray>",                // clueTypeLabelMiniMessage
                200,                                              // clueTypeLabelWidth
                "<green>Next →</green>",                         // nextPageButtonMiniMessage
                100,                                              // nextPageButtonWidth
                "<green>← Previous</green>",                     // previousPageButtonMiniMessage
                100,                                              // previousPageButtonWidth
                "<gray>← Back</gray>",                           // backButtonMiniMessage
                100,                                              // backButtonWidth
                "<red>No clues found</red>",                     // noCluesMiniMessage
                Map.of()
        );
    }
}

