package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocations;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletableFuture;

/**
 * Last step: review everything and close the case from the investigation menu.
 * <p>
 * Completed only by {@code SOLVED}: a case gone {@code COLD} was given up on, not solved, and
 * marking the step done would tell its detective they finished.
 */
public class SolveCaseStep extends AbstractInvestigationStep<MurderInvestigation> {

    public SolveCaseStep(@NotNull Supplier<InvestigationProgressManager> investigationProgressManager,
            @NotNull Supplier<InvestigationScannerLocations> investigationScannerLocations,
            @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper, @NotNull Supplier<InvestigationStepsConfig> investigationStepsConfig,
            int order, int totalSteps) {
        super(investigationProgressManager, investigationScannerLocations, investigationAccessHelper, investigationStepsConfig, "solve-case", order,
                totalSteps);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> isCompleted(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        return CompletableFuture.completedFuture(investigation.status() == InvestigationStatus.SOLVED);
    }
}
