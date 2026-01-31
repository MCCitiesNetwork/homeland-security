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
 * Configuration for the investigation suspects list menu.
 * Shows all perpetrators/suspects associated with an investigation.
 */
@Configurable(name = "GeneratedInvestigationSuspectListMenuConfig")
public class InvestigationSuspectListMenuConfig extends InvestigationMenuConfig {

    @ConfigValue(fieldName = "suspect-item-button-minimessage")
    private final String suspectItemButtonMiniMessage;

    @ConfigValue(fieldName = "suspect-item-button-width")
    private final int suspectItemButtonWidth;

    @ConfigValue(fieldName = "suspect-role-label-minimessage")
    private final String suspectRoleLabelMiniMessage;

    @ConfigValue(fieldName = "suspect-role-label-width")
    private final int suspectRoleLabelWidth;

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

    @ConfigValue(fieldName = "no-suspects-minimessage")
    private final String noSuspectsMiniMessage;

    @ConfigValue(fieldName = "suspect-head-display-width")
    private final int suspectHeadDisplayWidth;

    @ConfigValue(fieldName = "suspect-head-display-height")
    private final int suspectHeadDisplayHeight;

    public InvestigationSuspectListMenuConfig(
            @Range(from = 1, to = 1024) int investigationTitleWidth,
            @Range(from = 1, to = 1024) int investigationDescriptionWidth,
            @NotNull String investigationMenuTitleMiniMessage,
            @NotNull String investigationNameMiniMessage,
            @NotNull String investigationDescriptionMiniMessage,
            @NotNull String investigationStatusMiniMessage,
            @NotNull String suspectItemButtonMiniMessage,
            @Range(from = 1, to = 1024) int suspectItemButtonWidth,
            @NotNull String suspectRoleLabelMiniMessage,
            @Range(from = 1, to = 1024) int suspectRoleLabelWidth,
            @NotNull String nextPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int nextPageButtonWidth,
            @NotNull String previousPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int previousPageButtonWidth,
            @NotNull String backButtonMiniMessage,
            @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull String noSuspectsMiniMessage,
            @Range(from = 1, to = 256) int suspectHeadDisplayWidth,
            @Range(from = 1, to = 256) int suspectHeadDisplayHeight,
            @NotNull Map<String, String> placeholders) {
        super(investigationTitleWidth, investigationDescriptionWidth,
                investigationMenuTitleMiniMessage, investigationNameMiniMessage,
                investigationDescriptionMiniMessage, investigationStatusMiniMessage,
                placeholders);
        this.suspectItemButtonMiniMessage = suspectItemButtonMiniMessage;
        this.suspectItemButtonWidth = suspectItemButtonWidth;
        this.suspectRoleLabelMiniMessage = suspectRoleLabelMiniMessage;
        this.suspectRoleLabelWidth = suspectRoleLabelWidth;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.nextPageButtonWidth = nextPageButtonWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.previousPageButtonWidth = previousPageButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.noSuspectsMiniMessage = noSuspectsMiniMessage;
        this.suspectHeadDisplayWidth = suspectHeadDisplayWidth;
        this.suspectHeadDisplayHeight = suspectHeadDisplayHeight;
    }

    public InvestigationSuspectListMenuConfig(@NotNull GeneratedInvestigationSuspectListMenuConfig config, @NotNull Map<String, String> placeholders) {
        super(
                config.getInvestigationTitleWidth(),
                config.getInvestigationDescriptionWidth(),
                config.getInvestigationMenuTitleMiniMessage(),
                config.getInvestigationNameMiniMessage(),
                config.getInvestigationDescriptionMiniMessage(),
                config.getInvestigationStatusMiniMessage(),
                placeholders
        );
        this.suspectItemButtonMiniMessage = config.getSuspectItemButtonMiniMessage();
        this.suspectItemButtonWidth = config.getSuspectItemButtonWidth();
        this.suspectRoleLabelMiniMessage = config.getSuspectRoleLabelMiniMessage();
        this.suspectRoleLabelWidth = config.getSuspectRoleLabelWidth();
        this.nextPageButtonMiniMessage = config.getNextPageButtonMiniMessage();
        this.nextPageButtonWidth = config.getNextPageButtonWidth();
        this.previousPageButtonMiniMessage = config.getPreviousPageButtonMiniMessage();
        this.previousPageButtonWidth = config.getPreviousPageButtonWidth();
        this.backButtonMiniMessage = config.getBackButtonMiniMessage();
        this.backButtonWidth = config.getBackButtonWidth();
        this.noSuspectsMiniMessage = config.getNoSuspectsMiniMessage();
        this.suspectHeadDisplayWidth = config.getSuspectHeadDisplayWidth();
        this.suspectHeadDisplayHeight = config.getSuspectHeadDisplayHeight();
    }

    public @NotNull Component getSuspectItemButton() {
        return MiniMessageUtil.parseOrPlain(suspectItemButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getSuspectItemButtonWidth() {
        return suspectItemButtonWidth;
    }

    public @NotNull Component getSuspectRoleLabel() {
        return MiniMessageUtil.parseOrPlain(suspectRoleLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getSuspectRoleLabelWidth() {
        return suspectRoleLabelWidth;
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

    public @NotNull Component getNoSuspectsMessage() {
        return MiniMessageUtil.parseOrPlain(noSuspectsMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 256) int getSuspectHeadDisplayWidth() {
        return suspectHeadDisplayWidth;
    }

    public @Range(from = 1, to = 256) int getSuspectHeadDisplayHeight() {
        return suspectHeadDisplayHeight;
    }

    @Contract(" -> new")
    public static @NotNull InvestigationSuspectListMenuConfig createTestConfig() {
        return new InvestigationSuspectListMenuConfig(
                400,                                              // investigationTitleWidth
                800,                                              // investigationDescriptionWidth
                "<gold>Investigation Suspects</gold>",           // investigationMenuTitleMiniMessage
                "<yellow>%investigation_name%</yellow>",         // investigationNameMiniMessage
                "<gray>%investigation_description%</gray>",      // investigationDescriptionMiniMessage
                "<aqua>Status: %investigation_status%</aqua>",   // investigationStatusMiniMessage
                "<white>%suspect_name%</white>",                 // suspectItemButtonMiniMessage
                300,                                              // suspectItemButtonWidth
                "<gray>Role: %suspect_role%</gray>",             // suspectRoleLabelMiniMessage
                200,                                              // suspectRoleLabelWidth
                "<green>Next →</green>",                         // nextPageButtonMiniMessage
                100,                                              // nextPageButtonWidth
                "<green>← Previous</green>",                     // previousPageButtonMiniMessage
                100,                                              // previousPageButtonWidth
                "<gray>← Back</gray>",                           // backButtonMiniMessage
                100,                                              // backButtonWidth
                "<red>No suspects found</red>",                  // noSuspectsMiniMessage
                20,                                               // suspectHeadDisplayWidth
                20,                                               // suspectHeadDisplayHeight
                Map.of()
        );
    }
}

