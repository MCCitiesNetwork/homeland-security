package net.democracycraft.homelandSecurity.internal.data.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/investigation-steps-config.yml}, as Configurate reads them.
 * {@link InvestigationStepsConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record InvestigationStepsSettings(
        @Setting("actionbar-interval-ticks") int actionBarIntervalTicks,
        @Setting("step-refresh-interval-ticks") int stepRefreshIntervalTicks,
        @Setting("actionbar-hidden-by-default") boolean actionBarHiddenByDefault,
        @Setting("all-steps-complete-actionbar-minimessage") String allStepsCompleteActionBarMiniMessage,
        @Setting("visit-scene-name-minimessage") String visitSceneNameMiniMessage,
        @Setting("visit-scene-description-minimessage") String visitSceneDescriptionMiniMessage,
        @Setting("visit-scene-menu-info-minimessage") String visitSceneMenuInfoMiniMessage,
        @Setting("visit-scene-actionbar-minimessage") String visitSceneActionBarMiniMessage,
        @Setting("search-scene-name-minimessage") String searchSceneNameMiniMessage,
        @Setting("search-scene-description-minimessage") String searchSceneDescriptionMiniMessage,
        @Setting("search-scene-menu-info-minimessage") String searchSceneMenuInfoMiniMessage,
        @Setting("search-scene-actionbar-minimessage") String searchSceneActionBarMiniMessage,
        @Setting("analyze-evidence-name-minimessage") String analyzeEvidenceNameMiniMessage,
        @Setting("analyze-evidence-description-minimessage") String analyzeEvidenceDescriptionMiniMessage,
        @Setting("analyze-evidence-menu-info-minimessage") String analyzeEvidenceMenuInfoMiniMessage,
        @Setting("analyze-evidence-actionbar-minimessage") String analyzeEvidenceActionBarMiniMessage,
        @Setting("solve-case-name-minimessage") String solveCaseNameMiniMessage,
        @Setting("solve-case-description-minimessage") String solveCaseDescriptionMiniMessage,
        @Setting("solve-case-menu-info-minimessage") String solveCaseMenuInfoMiniMessage,
        @Setting("solve-case-actionbar-minimessage") String solveCaseActionBarMiniMessage
) {
}
