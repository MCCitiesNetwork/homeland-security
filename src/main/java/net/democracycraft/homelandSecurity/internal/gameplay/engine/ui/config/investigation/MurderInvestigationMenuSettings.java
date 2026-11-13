package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/murder-investigation-detail-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the
 * file.
 */
@ConfigSerializable
public record MurderInvestigationMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("investigation-name-minimessage") String investigationNameMiniMessage,
        @Setting("investigation-status-minimessage") String investigationStatusMiniMessage,
        @Setting("death-cause-minimessage") String deathCauseMiniMessage,
        @Setting("crime-location-minimessage") String crimeLocationMiniMessage,
        @Setting("incident-minimessage") String incidentMiniMessage,
        @Setting("self-defence-minimessage") String selfDefenceMiniMessage,
        @Setting("evidence-label") String evidenceLabel,
        @Setting("suspects-label") String suspectsLabel,
        @Setting("attacks-label") String attacksLabel,
        @Setting("steps-label") String stepsLabel,
        @Setting("crime-scene-label") String crimeSceneLabel,
        @Setting("replay-label") String replayLabel,
        @Setting("solve-label") String solveLabel,
        @Setting("close-investigation-button-tooltip-minimessage") String closeInvestigationButtonTooltipMiniMessage,
        @Setting("drop-label") String dropLabel,
        @Setting("drop-investigation-button-tooltip-minimessage") String dropInvestigationButtonTooltipMiniMessage,
        @Setting("void-label") String voidLabel,
        @Setting("case-admin-label") String caseAdminLabel,
        @Setting("solved-status-minimessage") String solvedStatusMiniMessage,
        @Setting("dropped-status-minimessage") String droppedStatusMiniMessage,
        @Setting("stale-status-minimessage") String staleStatusMiniMessage
) implements ScreenSettings {
}
