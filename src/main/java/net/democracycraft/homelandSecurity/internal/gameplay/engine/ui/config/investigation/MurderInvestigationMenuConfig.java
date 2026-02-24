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
 * Configuration for the murder investigation detail menu.
 * Extends InvestigationDetailMenuConfig with murder-specific fields.
 * <p>
 * Additional placeholders:
 * <ul>
 *   <li>{@code %fight_id%} - The unique identifier of the fight</li>
 *   <li>{@code %attack_count%} - Number of attacks in the fight</li>
 *   <li>{@code %death_cause%} - The cause of death</li>
 *   <li>{@code %self_defence%} - Whether it was self-defense (true/false)</li>
 * </ul>
 */
@Configurable(name = "GeneratedMurderInvestigationMenuConfig")
public class MurderInvestigationMenuConfig extends InvestigationDetailMenuConfig {

    @ConfigValue(fieldName = "view-fight-button-minimessage", comment = "Text for the view fight details button. Placeholders: %attack_count%")
    private final String viewFightButtonMiniMessage;

    @ConfigValue(fieldName = "view-fight-button-width", comment = "Width of view fight button in pixels")
    private final int viewFightButtonWidth;

    @ConfigValue(fieldName = "fight-info-minimessage", comment = "Label showing fight information. Placeholders: %attack_count%, %fight_id%")
    private final String fightInfoMiniMessage;

    @ConfigValue(fieldName = "fight-info-width", comment = "Width of fight info label in pixels")
    private final int fightInfoWidth;

    @ConfigValue(fieldName = "death-cause-minimessage", comment = "Label showing death cause. Placeholders: %death_cause%")
    private final String deathCauseMiniMessage;

    @ConfigValue(fieldName = "death-cause-width", comment = "Width of death cause label in pixels")
    private final int deathCauseWidth;

    @ConfigValue(fieldName = "self-defence-minimessage", comment = "Label showing if it was self defence. Placeholders: %self_defence%")
    private final String selfDefenceMiniMessage;

    @ConfigValue(fieldName = "self-defence-width", comment = "Width of self defence label in pixels")
    private final int selfDefenceWidth;

    public MurderInvestigationMenuConfig(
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
            @NotNull String viewFightButtonMiniMessage,
            @Range(from = 1, to = 1024) int viewFightButtonWidth,
            @NotNull String fightInfoMiniMessage,
            @Range(from = 1, to = 1024) int fightInfoWidth,
            @NotNull String deathCauseMiniMessage,
            @Range(from = 1, to = 1024) int deathCauseWidth,
            @NotNull String selfDefenceMiniMessage,
            @Range(from = 1, to = 1024) int selfDefenceWidth,
            @NotNull Map<String, String> placeholders) {
        super(investigationTitleWidth, investigationDescriptionWidth,
                investigationMenuTitleMiniMessage, investigationNameMiniMessage,
                investigationDescriptionMiniMessage, investigationStatusMiniMessage,
                viewCluesButtonMiniMessage, viewCluesButtonWidth,
                viewSuspectsButtonMiniMessage, viewSuspectsButtonWidth,
                viewVictimButtonMiniMessage, viewVictimButtonWidth,
                viewCrimeSceneButtonMiniMessage, viewCrimeSceneButtonWidth,
                closeInvestigationButtonMiniMessage, closeInvestigationButtonWidth,
                backButtonMiniMessage, backButtonWidth,
                victimInfoMiniMessage, victimInfoWidth,
                clueCountMiniMessage, clueCountWidth,
                placeholders);
        this.viewFightButtonMiniMessage = viewFightButtonMiniMessage;
        this.viewFightButtonWidth = viewFightButtonWidth;
        this.fightInfoMiniMessage = fightInfoMiniMessage;
        this.fightInfoWidth = fightInfoWidth;
        this.deathCauseMiniMessage = deathCauseMiniMessage;
        this.deathCauseWidth = deathCauseWidth;
        this.selfDefenceMiniMessage = selfDefenceMiniMessage;
        this.selfDefenceWidth = selfDefenceWidth;
    }

    public MurderInvestigationMenuConfig(
            @NotNull GeneratedMurderInvestigationMenuConfig config,
            @NotNull Map<String, String> placeholders) {
        super(
                config.getInvestigationTitleWidth(),
                config.getInvestigationDescriptionWidth(),
                config.getInvestigationMenuTitleMiniMessage(),
                config.getInvestigationNameMiniMessage(),
                config.getInvestigationDescriptionMiniMessage(),
                config.getInvestigationStatusMiniMessage(),
                config.getViewCluesButtonMiniMessage(),
                config.getViewCluesButtonWidth(),
                config.getViewSuspectsButtonMiniMessage(),
                config.getViewSuspectsButtonWidth(),
                config.getViewVictimButtonMiniMessage(),
                config.getViewVictimButtonWidth(),
                config.getViewCrimeSceneButtonMiniMessage(),
                config.getViewCrimeSceneButtonWidth(),
                config.getCloseInvestigationButtonMiniMessage(),
                config.getCloseInvestigationButtonWidth(),
                config.getBackButtonMiniMessage(),
                config.getBackButtonWidth(),
                config.getVictimInfoMiniMessage(),
                config.getVictimInfoWidth(),
                config.getClueCountMiniMessage(),
                config.getClueCountWidth(),
                placeholders
        );
        this.viewFightButtonMiniMessage = config.getViewFightButtonMiniMessage();
        this.viewFightButtonWidth = config.getViewFightButtonWidth();
        this.fightInfoMiniMessage = config.getFightInfoMiniMessage();
        this.fightInfoWidth = config.getFightInfoWidth();
        this.deathCauseMiniMessage = config.getDeathCauseMiniMessage();
        this.deathCauseWidth = config.getDeathCauseWidth();
        this.selfDefenceMiniMessage = config.getSelfDefenceMiniMessage();
        this.selfDefenceWidth = config.getSelfDefenceWidth();
    }

    private static final int DEFAULT_BUTTON_WIDTH = 150;
    private static final int DEFAULT_LABEL_WIDTH = 300;

    public @NotNull Component getViewFightButton() {
        return MiniMessageUtil.parseOrPlain(viewFightButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getViewFightButtonWidth() {
        return viewFightButtonWidth > 0 ? viewFightButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getFightInfo() {
        return MiniMessageUtil.parseOrPlain(fightInfoMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getFightInfoWidth() {
        return fightInfoWidth > 0 ? fightInfoWidth : DEFAULT_LABEL_WIDTH;
    }

    public @NotNull Component getDeathCause() {
        return MiniMessageUtil.parseOrPlain(deathCauseMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getDeathCauseWidth() {
        return deathCauseWidth > 0 ? deathCauseWidth : DEFAULT_LABEL_WIDTH;
    }

    public @NotNull Component getSelfDefence() {
        return MiniMessageUtil.parseOrPlain(selfDefenceMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getSelfDefenceWidth() {
        return selfDefenceWidth > 0 ? selfDefenceWidth : DEFAULT_LABEL_WIDTH;
    }

    @Contract(" -> new")
    public static @NotNull MurderInvestigationMenuConfig createTestConfig() {
        return new MurderInvestigationMenuConfig(
                400,                                                      // investigationTitleWidth
                800,                                                      // investigationDescriptionWidth
                "<red>Murder Investigation Details</red>",               // investigationMenuTitleMiniMessage
                "<yellow>%investigation_title%</yellow>",                // investigationNameMiniMessage
                "",                                                       // investigationDescriptionMiniMessage (empty to avoid null issue)
                "<aqua>Status: %investigation_status%</aqua>",           // investigationStatusMiniMessage
                "<green>View Clues (%clue_count%)</green>",              // viewCluesButtonMiniMessage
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
                "<gold>View Fight (%attack_count% attacks)</gold>",      // viewFightButtonMiniMessage
                180,                                                      // viewFightButtonWidth
                "<white>Fight: %attack_count% attacks</white>",          // fightInfoMiniMessage
                300,                                                      // fightInfoWidth
                "<gray>Death Cause: %death_cause%</gray>",               // deathCauseMiniMessage
                300,                                                      // deathCauseWidth
                "<yellow>Self Defence: %self_defence%</yellow>",         // selfDefenceMiniMessage
                200,                                                      // selfDefenceWidth
                Map.of()
        );
    }
}
