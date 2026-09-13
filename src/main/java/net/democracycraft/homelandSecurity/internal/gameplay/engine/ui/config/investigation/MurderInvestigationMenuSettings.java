package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in
 * {@code game-config/menu-config/investigation/murder-investigation-detail-menu.yml}, as
 * Configurate reads them. {@link MurderInvestigationMenuConfig} is built from this and is what the
 * plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record MurderInvestigationMenuSettings(
        @Setting("investigation-title-width") int investigationTitleWidth,
        @Setting("investigation-menu-title-minimessage") String investigationMenuTitleMiniMessage,
        @Setting("investigation-name-minimessage") String investigationNameMiniMessage,
        @Setting("investigation-status-minimessage") String investigationStatusMiniMessage,
        @Setting("view-clues-button-minimessage") String viewCluesButtonMiniMessage,
        @Setting("view-clues-button-width") int viewCluesButtonWidth,
        @Setting("view-suspects-button-minimessage") String viewSuspectsButtonMiniMessage,
        @Setting("view-suspects-button-width") int viewSuspectsButtonWidth,
        @Setting("view-crime-scene-button-minimessage") String viewCrimeSceneButtonMiniMessage,
        @Setting("view-crime-scene-button-width") int viewCrimeSceneButtonWidth,
        @Setting("close-investigation-button-minimessage") String closeInvestigationButtonMiniMessage,
        @Setting("close-investigation-button-width") int closeInvestigationButtonWidth,
        @Setting("close-investigation-button-tooltip-minimessage") String closeInvestigationButtonTooltipMiniMessage,
        @Setting("drop-investigation-button-minimessage") String dropInvestigationButtonMiniMessage,
        @Setting("drop-investigation-button-width") int dropInvestigationButtonWidth,
        @Setting("drop-investigation-button-tooltip-minimessage") String dropInvestigationButtonTooltipMiniMessage,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth,
        @Setting("view-attacks-button-minimessage") String viewAttacksButtonMiniMessage,
        @Setting("view-attacks-button-width") int viewAttacksButtonWidth,
        @Setting("crime-location-minimessage") String crimeLocationMiniMessage,
        @Setting("crime-location-width") int crimeLocationWidth,
        @Setting("incident-minimessage") String incidentMiniMessage,
        @Setting("incident-width") int incidentWidth,
        @Setting("death-cause-minimessage") String deathCauseMiniMessage,
        @Setting("death-cause-width") int deathCauseWidth,
        @Setting("self-defence-minimessage") String selfDefenceMiniMessage,
        @Setting("self-defence-width") int selfDefenceWidth,
        @Setting("view-steps-button-minimessage") String viewStepsButtonMiniMessage,
        @Setting("view-steps-button-width") int viewStepsButtonWidth,
        @Setting("replay-button-minimessage") String replayButtonMiniMessage,
        @Setting("replay-button-width") int replayButtonWidth
) {
}
