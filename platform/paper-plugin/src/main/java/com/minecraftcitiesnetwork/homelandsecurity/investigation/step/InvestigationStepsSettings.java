package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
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
        @Setting("all-steps-complete-actionbar-minimessage") @Required @NotNull String allStepsCompleteActionBarMiniMessage,
        @Setting("visit-scene-name-minimessage") @Required @NotNull String visitSceneNameMiniMessage,
        @Setting("visit-scene-description-minimessage") @Required @NotNull String visitSceneDescriptionMiniMessage,
        @Setting("visit-scene-menu-info-minimessage") @Required @NotNull String visitSceneMenuInfoMiniMessage,
        @Setting("visit-scene-actionbar-minimessage") @Required @NotNull String visitSceneActionBarMiniMessage,
        @Setting("search-scene-name-minimessage") @Required @NotNull String searchSceneNameMiniMessage,
        @Setting("search-scene-description-minimessage") @Required @NotNull String searchSceneDescriptionMiniMessage,
        @Setting("search-scene-menu-info-minimessage") @Required @NotNull String searchSceneMenuInfoMiniMessage,
        @Setting("search-scene-actionbar-minimessage") @Required @NotNull String searchSceneActionBarMiniMessage,
        @Setting("analyze-evidence-name-minimessage") @Required @NotNull String analyzeEvidenceNameMiniMessage,
        @Setting("analyze-evidence-description-minimessage") @Required @NotNull String analyzeEvidenceDescriptionMiniMessage,
        @Setting("analyze-evidence-menu-info-minimessage") @Required @NotNull String analyzeEvidenceMenuInfoMiniMessage,
        @Setting("analyze-evidence-actionbar-minimessage") @Required @NotNull String analyzeEvidenceActionBarMiniMessage,
        @Setting("solve-case-name-minimessage") @Required @NotNull String solveCaseNameMiniMessage,
        @Setting("solve-case-description-minimessage") @Required @NotNull String solveCaseDescriptionMiniMessage,
        @Setting("solve-case-menu-info-minimessage") @Required @NotNull String solveCaseMenuInfoMiniMessage,
        @Setting("solve-case-actionbar-minimessage") @Required @NotNull String solveCaseActionBarMiniMessage
) {
}
