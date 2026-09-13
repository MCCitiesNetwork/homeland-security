package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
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
public class MurderInvestigationMenuConfig extends InvestigationDetailMenuConfig {

    private final String viewAttacksButtonMiniMessage;

    private final int viewAttacksButtonWidth;

    private final String crimeLocationMiniMessage;

    private final int crimeLocationWidth;

    private final String incidentMiniMessage;

    private final int incidentWidth;

    private final String deathCauseMiniMessage;

    private final int deathCauseWidth;

    private final String selfDefenceMiniMessage;

    private final int selfDefenceWidth;

    private final String viewStepsButtonMiniMessage;

    private final int viewStepsButtonWidth;

    private final String replayButtonMiniMessage;

    private final int replayButtonWidth;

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
        this.replayButtonMiniMessage = "";
        this.replayButtonWidth = 0;
    }

    public MurderInvestigationMenuConfig(
            @NotNull MurderInvestigationMenuSettings settings,
            @NotNull Map<String, String> placeholders) {
        super(
                settings.investigationTitleWidth(),
                settings.investigationMenuTitleMiniMessage(),
                settings.investigationNameMiniMessage(),
                settings.investigationStatusMiniMessage(),
                settings.viewCluesButtonMiniMessage(),
                settings.viewCluesButtonWidth(),
                settings.viewSuspectsButtonMiniMessage(),
                settings.viewSuspectsButtonWidth(),
                settings.viewCrimeSceneButtonMiniMessage(),
                settings.viewCrimeSceneButtonWidth(),
                settings.closeInvestigationButtonMiniMessage(),
                settings.closeInvestigationButtonWidth(),
                settings.backButtonMiniMessage(),
                settings.backButtonWidth(),
                placeholders
        );
        this.viewAttacksButtonMiniMessage = settings.viewAttacksButtonMiniMessage();
        this.viewAttacksButtonWidth = settings.viewAttacksButtonWidth();
        this.crimeLocationMiniMessage = settings.crimeLocationMiniMessage();
        this.crimeLocationWidth = settings.crimeLocationWidth();
        this.incidentMiniMessage = settings.incidentMiniMessage();
        this.incidentWidth = settings.incidentWidth();
        this.deathCauseMiniMessage = settings.deathCauseMiniMessage();
        this.deathCauseWidth = settings.deathCauseWidth();
        this.selfDefenceMiniMessage = settings.selfDefenceMiniMessage();
        this.selfDefenceWidth = settings.selfDefenceWidth();
        this.viewStepsButtonMiniMessage = settings.viewStepsButtonMiniMessage();
        this.viewStepsButtonWidth = settings.viewStepsButtonWidth();
        this.replayButtonMiniMessage = settings.replayButtonMiniMessage();
        this.replayButtonWidth = settings.replayButtonWidth();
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

    /**
     * The replay button, falling back to plain text so the button exists before the key is
     * filled - a blank label would render an invisible, unclickable-looking button.
     */
    public @NotNull Component getReplayButton() {
        if (replayButtonMiniMessage == null || replayButtonMiniMessage.isBlank()) {
            return Component.text("Replay Fight");
        }
        return MiniMessageUtil.parseOrPlain(replayButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getReplayButtonWidth() {
        return replayButtonWidth >= 1 && replayButtonWidth <= 1024 ? replayButtonWidth : DEFAULT_BUTTON_WIDTH;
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
