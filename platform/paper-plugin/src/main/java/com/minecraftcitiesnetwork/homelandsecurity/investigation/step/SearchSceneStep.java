package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocations;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.LocationStep;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.StepInfo;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Second step: run the search minigame and brush the clues out of the scene.
 * <p>
 * Completed when the investigation reaches {@code SEARCHED} - the status only a won search sets,
 * and the authoritative signal that the scene has been searched. A timed-out search never touches
 * SEARCHED: it closes the case straight to {@code COLD}. Status is per-investigation rather than
 * per-detective, which matches the game: a scene is searched once.
 */
public class SearchSceneStep extends AbstractInvestigationStep<MurderInvestigation>
        implements LocationStep<MurderInvestigation> {

    public SearchSceneStep(@NotNull Supplier<InvestigationProgressManager> investigationProgressManager,
            @NotNull Supplier<InvestigationScannerLocations> investigationScannerLocations,
            @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper, @NotNull Supplier<InvestigationStepsConfig> investigationStepsConfig,
            int order, int totalSteps) {
        super(investigationProgressManager, investigationScannerLocations, investigationAccessHelper, investigationStepsConfig, "search-scene", order,
                totalSteps);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> isCompleted(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        InvestigationStatus status = investigation.status();
        return CompletableFuture.completedFuture(status == InvestigationStatus.SEARCHED || status.isClosed());
    }

    @Override
    public @NotNull Optional<Location> getTargetLocation(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        Location crimeLocation = investigation.crimeLocation();
        return crimeLocation.getWorld() != null ? Optional.of(crimeLocation) : Optional.empty();
    }

    @Override
    public @NotNull StepInfo getStepInfo(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        Map<String, String> placeholders = basePlaceholders(investigation);
        getTargetLocation(detective, investigation).ifPresentOrElse(
                target -> putLocationPlaceholders(placeholders, detective, target),
                () -> putUnknownLocationPlaceholders(placeholders));
        return StepInfo.of(placeholders);
    }
}
