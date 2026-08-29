package net.democracycraft.homelandSecurity.internal.gameplay.investigation.step;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.InvestigationStep;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.InvestigationStepProvider;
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

    public MurderInvestigationStepProvider(@NotNull HomelandSecurity plugin) {
        this.steps = List.of(
                new VisitSceneStep(plugin, 1, TOTAL_STEPS),
                new SearchSceneStep(plugin, 2, TOTAL_STEPS),
                new AnalyzeEvidenceStep(plugin, 3, TOTAL_STEPS),
                new SolveCaseStep(plugin, 4, TOTAL_STEPS)
        );
    }

    @Override
    public @NotNull Class<MurderInvestigation> getInvestigationType() {
        return MurderInvestigation.class;
    }

    @Override
    public @NotNull List<InvestigationStep<MurderInvestigation>> getSteps(@NotNull MurderInvestigation investigation) {
        return steps;
    }
}
