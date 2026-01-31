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
 * Configuration for the investigation detail menu.
 * Shows detailed information about a single investigation with navigation to sub-sections.
 */
@Configurable(name = "GeneratedInvestigationDetailMenuConfig")
public class InvestigationDetailMenuConfig extends InvestigationMenuConfig {

    @ConfigValue(fieldName = "view-clues-button-minimessage")
    private final String viewCluesButtonMiniMessage;

    @ConfigValue(fieldName = "view-clues-button-width")
    private final int viewCluesButtonWidth;

    @ConfigValue(fieldName = "view-suspects-button-minimessage")
    private final String viewSuspectsButtonMiniMessage;

    @ConfigValue(fieldName = "view-suspects-button-width")
    private final int viewSuspectsButtonWidth;

    @ConfigValue(fieldName = "view-victim-button-minimessage")
    private final String viewVictimButtonMiniMessage;

    @ConfigValue(fieldName = "view-victim-button-width")
    private final int viewVictimButtonWidth;

    @ConfigValue(fieldName = "view-crime-scene-button-minimessage")
    private final String viewCrimeSceneButtonMiniMessage;

    @ConfigValue(fieldName = "view-crime-scene-button-width")
    private final int viewCrimeSceneButtonWidth;

    @ConfigValue(fieldName = "close-investigation-button-minimessage")
    private final String closeInvestigationButtonMiniMessage;

    @ConfigValue(fieldName = "close-investigation-button-width")
    private final int closeInvestigationButtonWidth;

    @ConfigValue(fieldName = "back-button-minimessage")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width")
    private final int backButtonWidth;

    @ConfigValue(fieldName = "victim-info-minimessage")
    private final String victimInfoMiniMessage;

    @ConfigValue(fieldName = "victim-info-width")
    private final int victimInfoWidth;

    @ConfigValue(fieldName = "clue-count-minimessage")
    private final String clueCountMiniMessage;

    @ConfigValue(fieldName = "clue-count-width")
    private final int clueCountWidth;

    public InvestigationDetailMenuConfig(
            @Range(from = 1, to = 1024) int investigationTitleWidth,
            @Range(from = 1, to = 1024) int investigationDescriptionWidth,
            @NotNull String investigationMenuTitleMiniMessage,
            @NotNull String investigationNameMiniMessage,
            @NotNull String investigationDescriptionMiniMessage,
            @NotNull String investigationStatusMiniMessage,
            @NotNull String viewCluesButtonMiniMessage,
            @Range(from = 1, to = 1024) int viewCluesButtonWidth,
            @NotNull String viewSuspectsButtonMiniMessage,
            @Range(from = 1, to = 1024) int viewSuspectsButtonWidth,
            @NotNull String viewVictimButtonMiniMessage,
            @Range(from = 1, to = 1024) int viewVictimButtonWidth,
            @NotNull String viewCrimeSceneButtonMiniMessage,
            @Range(from = 1, to = 1024) int viewCrimeSceneButtonWidth,
            @NotNull String closeInvestigationButtonMiniMessage,
            @Range(from = 1, to = 1024) int closeInvestigationButtonWidth,
            @NotNull String backButtonMiniMessage,
            @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull String victimInfoMiniMessage,
            @Range(from = 1, to = 1024) int victimInfoWidth,
            @NotNull String clueCountMiniMessage,
            @Range(from = 1, to = 1024) int clueCountWidth,
            @NotNull Map<String, String> placeholders) {
        super(investigationTitleWidth, investigationDescriptionWidth,
                investigationMenuTitleMiniMessage, investigationNameMiniMessage,
                investigationDescriptionMiniMessage, investigationStatusMiniMessage,
                placeholders);
        this.viewCluesButtonMiniMessage = viewCluesButtonMiniMessage;
        this.viewCluesButtonWidth = viewCluesButtonWidth;
        this.viewSuspectsButtonMiniMessage = viewSuspectsButtonMiniMessage;
        this.viewSuspectsButtonWidth = viewSuspectsButtonWidth;
        this.viewVictimButtonMiniMessage = viewVictimButtonMiniMessage;
        this.viewVictimButtonWidth = viewVictimButtonWidth;
        this.viewCrimeSceneButtonMiniMessage = viewCrimeSceneButtonMiniMessage;
        this.viewCrimeSceneButtonWidth = viewCrimeSceneButtonWidth;
        this.closeInvestigationButtonMiniMessage = closeInvestigationButtonMiniMessage;
        this.closeInvestigationButtonWidth = closeInvestigationButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.victimInfoMiniMessage = victimInfoMiniMessage;
        this.victimInfoWidth = victimInfoWidth;
        this.clueCountMiniMessage = clueCountMiniMessage;
        this.clueCountWidth = clueCountWidth;
    }

    public InvestigationDetailMenuConfig(@NotNull GeneratedInvestigationDetailMenuConfig config, @NotNull Map<String, String> placeholders) {
        super(
                config.getInvestigationTitleWidth(),
                config.getInvestigationDescriptionWidth(),
                config.getInvestigationMenuTitleMiniMessage(),
                config.getInvestigationNameMiniMessage(),
                config.getInvestigationDescriptionMiniMessage(),
                config.getInvestigationStatusMiniMessage(),
                placeholders
        );
        this.viewCluesButtonMiniMessage = config.getViewCluesButtonMiniMessage();
        this.viewCluesButtonWidth = config.getViewCluesButtonWidth();
        this.viewSuspectsButtonMiniMessage = config.getViewSuspectsButtonMiniMessage();
        this.viewSuspectsButtonWidth = config.getViewSuspectsButtonWidth();
        this.viewVictimButtonMiniMessage = config.getViewVictimButtonMiniMessage();
        this.viewVictimButtonWidth = config.getViewVictimButtonWidth();
        this.viewCrimeSceneButtonMiniMessage = config.getViewCrimeSceneButtonMiniMessage();
        this.viewCrimeSceneButtonWidth = config.getViewCrimeSceneButtonWidth();
        this.closeInvestigationButtonMiniMessage = config.getCloseInvestigationButtonMiniMessage();
        this.closeInvestigationButtonWidth = config.getCloseInvestigationButtonWidth();
        this.backButtonMiniMessage = config.getBackButtonMiniMessage();
        this.backButtonWidth = config.getBackButtonWidth();
        this.victimInfoMiniMessage = config.getVictimInfoMiniMessage();
        this.victimInfoWidth = config.getVictimInfoWidth();
        this.clueCountMiniMessage = config.getClueCountMiniMessage();
        this.clueCountWidth = config.getClueCountWidth();
    }

    public @NotNull Component getViewCluesButton() {
        return MiniMessageUtil.parseOrPlain(viewCluesButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getViewCluesButtonWidth() {
        return viewCluesButtonWidth;
    }

    public @NotNull Component getViewSuspectsButton() {
        return MiniMessageUtil.parseOrPlain(viewSuspectsButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getViewSuspectsButtonWidth() {
        return viewSuspectsButtonWidth;
    }

    public @NotNull Component getViewVictimButton() {
        return MiniMessageUtil.parseOrPlain(viewVictimButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getViewVictimButtonWidth() {
        return viewVictimButtonWidth;
    }

    public @NotNull Component getViewCrimeSceneButton() {
        return MiniMessageUtil.parseOrPlain(viewCrimeSceneButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getViewCrimeSceneButtonWidth() {
        return viewCrimeSceneButtonWidth;
    }

    public @NotNull Component getCloseInvestigationButton() {
        return MiniMessageUtil.parseOrPlain(closeInvestigationButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getCloseInvestigationButtonWidth() {
        return closeInvestigationButtonWidth;
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth;
    }

    public @NotNull Component getVictimInfo() {
        return MiniMessageUtil.parseOrPlain(victimInfoMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getVictimInfoWidth() {
        return victimInfoWidth;
    }

    public @NotNull Component getClueCount() {
        return MiniMessageUtil.parseOrPlain(clueCountMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getClueCountWidth() {
        return clueCountWidth;
    }

    @Contract(" -> new")
    public static @NotNull InvestigationDetailMenuConfig createTestConfig() {
        return new InvestigationDetailMenuConfig(
                400,                                                      // investigationTitleWidth
                800,                                                      // investigationDescriptionWidth
                "<gold>Investigation Details</gold>",                    // investigationMenuTitleMiniMessage
                "<yellow>%investigation_name%</yellow>",                 // investigationNameMiniMessage
                "<gray>%investigation_description%</gray>",              // investigationDescriptionMiniMessage
                "<aqua>Status: %investigation_status%</aqua>",           // investigationStatusMiniMessage
                "<green>View Clues</green>",                             // viewCluesButtonMiniMessage
                150,                                                      // viewCluesButtonWidth
                "<yellow>View Suspects</yellow>",                        // viewSuspectsButtonMiniMessage
                150,                                                      // viewSuspectsButtonWidth
                "<red>View Victim</red>",                                // viewVictimButtonMiniMessage
                150,                                                      // viewVictimButtonWidth
                "<blue>Crime Scene</blue>",                              // viewCrimeSceneButtonMiniMessage
                150,                                                      // viewCrimeSceneButtonWidth
                "<dark_red>Close Investigation</dark_red>",              // closeInvestigationButtonMiniMessage
                180,                                                      // closeInvestigationButtonWidth
                "<gray>← Back</gray>",                                   // backButtonMiniMessage
                100,                                                      // backButtonWidth
                "<white>Victim: %victim_name%</white>",                  // victimInfoMiniMessage
                300,                                                      // victimInfoWidth
                "<aqua>Clues: %clue_count%</aqua>",                      // clueCountMiniMessage
                150,                                                      // clueCountWidth
                Map.of()
        );
    }
}

