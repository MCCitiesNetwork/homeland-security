package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/murder-investigation-detail-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the
 * file.
 */
@ConfigSerializable
public record MurderInvestigationMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("investigation-name-minimessage") @Required @NotNull String investigationNameMiniMessage,
        @Setting("investigation-status-minimessage") @Required @NotNull String investigationStatusMiniMessage,
        @Setting("death-cause-minimessage") @Required @NotNull String deathCauseMiniMessage,
        @Setting("crime-location-minimessage") @Required @NotNull String crimeLocationMiniMessage,
        @Setting("incident-minimessage") @Required @NotNull String incidentMiniMessage,
        @Setting("self-defence-minimessage") @Required @NotNull String selfDefenceMiniMessage,
        @Setting("evidence-label") @Required @NotNull String evidenceLabel,
        @Setting("suspects-label") @Required @NotNull String suspectsLabel,
        @Setting("attacks-label") @Required @NotNull String attacksLabel,
        @Setting("steps-label") @Required @NotNull String stepsLabel,
        @Setting("crime-scene-label") @Required @NotNull String crimeSceneLabel,
        @Setting("replay-label") @Required @NotNull String replayLabel,
        @Setting("solve-label") @Required @NotNull String solveLabel,
        @Setting("close-investigation-button-tooltip-minimessage") @Required @NotNull String closeInvestigationButtonTooltipMiniMessage,
        @Setting("drop-label") @Required @NotNull String dropLabel,
        @Setting("drop-button-tooltip-minimessage") @Required @NotNull String dropButtonTooltipMiniMessage,
        @Setting("void-label") @Required @NotNull String voidLabel,
        @Setting("case-admin-label") @Required @NotNull String caseAdminLabel,
        @Setting("solved-status-minimessage") @Required @NotNull String solvedStatusMiniMessage,
        @Setting("stale-status-minimessage") @Required @NotNull String staleStatusMiniMessage
) implements ScreenSettings {
}
