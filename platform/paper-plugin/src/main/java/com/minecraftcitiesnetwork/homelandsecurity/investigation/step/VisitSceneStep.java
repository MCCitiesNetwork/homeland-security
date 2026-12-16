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
 * First step: get to the crime scene.
 * <p>
 * Completed once the detective has set foot in the scene (the same in-memory visit guard the visit
 * award uses), or when the case has already been searched - at that point the scene is gone and
 * going there guides nobody anywhere.
 */
public class VisitSceneStep extends AbstractInvestigationStep<MurderInvestigation>
        implements LocationStep<MurderInvestigation> {

    public VisitSceneStep(@NotNull Supplier<InvestigationProgressManager> investigationProgressManager,
            @NotNull Supplier<InvestigationScannerLocations> investigationScannerLocations,
            @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper, @NotNull Supplier<InvestigationStepsConfig> investigationStepsConfig,
            int order, int totalSteps) {
        super(investigationProgressManager, investigationScannerLocations, investigationAccessHelper, investigationStepsConfig, "visit-scene", order,
                totalSteps);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> isCompleted(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        boolean pastTheScene = investigation.status() == InvestigationStatus.SEARCHED
                || investigation.status().isClosed();
        return CompletableFuture.completedFuture(pastTheScene
                || investigationAccessHelper.get().hasVisitedCrimeScene(detective, investigation));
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
