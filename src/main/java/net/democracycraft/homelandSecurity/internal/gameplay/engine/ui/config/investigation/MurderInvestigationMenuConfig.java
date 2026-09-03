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

    @ConfigValue(fieldName = "view-attacks-button-minimessage", comment = "Text for the button opening the attack log. Placeholders: %attack_count%")
    private final String viewAttacksButtonMiniMessage;

    @ConfigValue(fieldName = "view-attacks-button-width", comment = "Width of the attack log button in pixels")
    private final int viewAttacksButtonWidth;

    @ConfigValue(fieldName = "crime-location-minimessage", comment = "Where the crime happened. Placeholders: %crime_location%")
    private final String crimeLocationMiniMessage;

    @ConfigValue(fieldName = "crime-location-width", comment = "Width of the crime location label in pixels")
    private final int crimeLocationWidth;

    @ConfigValue(fieldName = "incident-minimessage", comment = "When the fight happened and who was in it. Placeholders: %fight_start%, %fight_end%, %involved_players%, %attack_count%")
    private final String incidentMiniMessage;

    @ConfigValue(fieldName = "incident-width", comment = "Width of the incident label in pixels")
    private final int incidentWidth;

    @ConfigValue(fieldName = "death-cause-minimessage", comment = "Label showing death cause. Placeholders: %death_cause%")
    private final String deathCauseMiniMessage;

    @ConfigValue(fieldName = "death-cause-width", comment = "Width of death cause label in pixels")
    private final int deathCauseWidth;

    @ConfigValue(fieldName = "self-defence-minimessage", comment = "Label showing if it was self defence. Placeholders: %self_defence%")
    private final String selfDefenceMiniMessage;

    @ConfigValue(fieldName = "self-defence-width", comment = "Width of self defence label in pixels")
    private final int selfDefenceWidth;

    @ConfigValue(fieldName = "view-steps-button-minimessage", comment = "Text for the my-steps button, shown only to the case's own detectives.")
    private final String viewStepsButtonMiniMessage;

    @ConfigValue(fieldName = "view-steps-button-width", comment = "Width of the my-steps button, in pixels.")
    private final int viewStepsButtonWidth;

    public MurderInvestigationMenuConfig(
            @Range(from = 1, to = 1024) int investigationTitleWidth,
            @NotNull String investigationMenuTitleMiniMessage,
            @NotNull String investigationNameMiniMessage,
            @NotNull String investigationStatusMiniMessage,
            @NotNull String viewCluesButtonMiniMessage,
            @Range(from = 1, to = 1024) int viewCluesButtonWidth,
            @NotNull String viewSuspectsButtonMiniMessage,
            @Range(from = 1, to = 1024) int viewSuspectsButtonWidth,
            @NotNull String viewCrimeSceneButtonMiniMessage,
            @Range(from = 1, to = 1024) int viewCrimeSceneButtonWidth,
            @NotNull String closeInvestigationButtonMiniMessage,
            @Range(from = 1, to = 1024) int closeInvestigationButtonWidth,
            @NotNull String backButtonMiniMessage,
            @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull String viewAttacksButtonMiniMessage,
            @Range(from = 1, to = 1024) int viewAttacksButtonWidth,
            @NotNull String crimeLocationMiniMessage,
            @Range(from = 1, to = 1024) int crimeLocationWidth,
            @NotNull String incidentMiniMessage,
            @Range(from = 1, to = 1024) int incidentWidth,
            @NotNull String deathCauseMiniMessage,
            @Range(from = 1, to = 1024) int deathCauseWidth,
            @NotNull String selfDefenceMiniMessage,
            @Range(from = 1, to = 1024) int selfDefenceWidth,
            @NotNull Map<String, String> placeholders) {
        super(investigationTitleWidth,
                investigationMenuTitleMiniMessage, investigationNameMiniMessage,
                investigationStatusMiniMessage,
                viewCluesButtonMiniMessage, viewCluesButtonWidth,
                viewSuspectsButtonMiniMessage, viewSuspectsButtonWidth,
                viewCrimeSceneButtonMiniMessage, viewCrimeSceneButtonWidth,
                closeInvestigationButtonMiniMessage, closeInvestigationButtonWidth,
                backButtonMiniMessage, backButtonWidth,
                placeholders);
        this.viewAttacksButtonMiniMessage = viewAttacksButtonMiniMessage;
        this.viewAttacksButtonWidth = viewAttacksButtonWidth;
        this.crimeLocationMiniMessage = crimeLocationMiniMessage;
        this.crimeLocationWidth = crimeLocationWidth;
        this.incidentMiniMessage = incidentMiniMessage;
        this.incidentWidth = incidentWidth;
        this.deathCauseMiniMessage = deathCauseMiniMessage;
        this.deathCauseWidth = deathCauseWidth;
        this.selfDefenceMiniMessage = selfDefenceMiniMessage;
        this.selfDefenceWidth = selfDefenceWidth;
        this.viewStepsButtonMiniMessage = "";
        this.viewStepsButtonWidth = 0;
    }

    public MurderInvestigationMenuConfig(
            @NotNull GeneratedMurderInvestigationMenuConfig config,
            @NotNull Map<String, String> placeholders) {
        super(
                config.getInvestigationTitleWidth(),
                config.getInvestigationMenuTitleMiniMessage(),
                config.getInvestigationNameMiniMessage(),
                config.getInvestigationStatusMiniMessage(),
                config.getViewCluesButtonMiniMessage(),
                config.getViewCluesButtonWidth(),
                config.getViewSuspectsButtonMiniMessage(),
                config.getViewSuspectsButtonWidth(),
                config.getViewCrimeSceneButtonMiniMessage(),
                config.getViewCrimeSceneButtonWidth(),
                config.getCloseInvestigationButtonMiniMessage(),
                config.getCloseInvestigationButtonWidth(),
                config.getBackButtonMiniMessage(),
                config.getBackButtonWidth(),
                placeholders
        );
        this.viewAttacksButtonMiniMessage = config.getViewAttacksButtonMiniMessage();
        this.viewAttacksButtonWidth = config.getViewAttacksButtonWidth();
        this.crimeLocationMiniMessage = config.getCrimeLocationMiniMessage();
        this.crimeLocationWidth = config.getCrimeLocationWidth();
        this.incidentMiniMessage = config.getIncidentMiniMessage();
        this.incidentWidth = config.getIncidentWidth();
        this.deathCauseMiniMessage = config.getDeathCauseMiniMessage();
        this.deathCauseWidth = config.getDeathCauseWidth();
        this.selfDefenceMiniMessage = config.getSelfDefenceMiniMessage();
        this.selfDefenceWidth = config.getSelfDefenceWidth();
        this.viewStepsButtonMiniMessage = config.getViewStepsButtonMiniMessage();
        this.viewStepsButtonWidth = config.getViewStepsButtonWidth();
    }

    /**
     * The my-steps button, falling back to plain text so the button exists before the key is
     * filled - a blank label would render an invisible, unclickable-looking button.
     */
    public @NotNull Component getViewStepsButton() {
        if (viewStepsButtonMiniMessage == null || viewStepsButtonMiniMessage.isBlank()) {
            return Component.text("My steps");
        }
        return MiniMessageUtil.parseOrPlain(viewStepsButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getViewStepsButtonWidth() {
        return viewStepsButtonWidth >= 1 && viewStepsButtonWidth <= 1024 ? viewStepsButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    private static final int DEFAULT_BUTTON_WIDTH = 150;
    private static final int DEFAULT_LABEL_WIDTH = 300;

    public @NotNull Component getViewAttacksButton() {
        return MiniMessageUtil.parseOrPlain(viewAttacksButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getViewAttacksButtonWidth() {
        return viewAttacksButtonWidth > 0 ? viewAttacksButtonWidth : DEFAULT_BUTTON_WIDTH;
    }

    public @NotNull Component getCrimeLocation() {
        return MiniMessageUtil.parseOrPlain(crimeLocationMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getCrimeLocationWidth() {
        return crimeLocationWidth > 0 ? crimeLocationWidth : DEFAULT_LABEL_WIDTH;
    }

    public @NotNull Component getIncident() {
        return MiniMessageUtil.parseOrPlain(incidentMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getIncidentWidth() {
        return incidentWidth > 0 ? incidentWidth : DEFAULT_LABEL_WIDTH;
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
}
