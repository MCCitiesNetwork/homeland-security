package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocations;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.InvestigationStep;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.InvestigationStepProvider;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The path through a murder investigation: visit the scene, search it, analyze the evidence, close
 * the case.
 * <p>
 * Steps are stateless rules, so the sequence is built once and shared by every murder investigation
 * and every detective.
 */
public class MurderInvestigationStepProvider implements InvestigationStepProvider<MurderInvestigation> {

    private static final int TOTAL_STEPS = 4;

    private final @NotNull List<InvestigationStep<MurderInvestigation>> steps;

    public MurderInvestigationStepProvider(@NotNull Supplier<InvestigationProgressManager> investigationProgressManager,
            @NotNull Supplier<InvestigationScannerLocations> investigationScannerLocations,
            @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper, @NotNull Supplier<InvestigationStepsConfig> investigationStepsConfig) {
        this.steps = List.of(
                new VisitSceneStep(investigationProgressManager, investigationScannerLocations, investigationAccessHelper, investigationStepsConfig, 1,
                TOTAL_STEPS),
                new SearchSceneStep(investigationProgressManager, investigationScannerLocations, investigationAccessHelper, investigationStepsConfig, 2,
                TOTAL_STEPS),
                new AnalyzeEvidenceStep(investigationProgressManager, investigationScannerLocations, investigationAccessHelper,
                investigationStepsConfig, 3, TOTAL_STEPS),
                new SolveCaseStep(investigationProgressManager, investigationScannerLocations, investigationAccessHelper, investigationStepsConfig, 4,
                TOTAL_STEPS)
        );
    }

    @Override
    public @NotNull Class<MurderInvestigation> investigationType() {
        return MurderInvestigation.class;
    }

    @Override
    public @NotNull List<InvestigationStep<MurderInvestigation>> getSteps(@NotNull MurderInvestigation investigation) {
        return steps;
    }
}
