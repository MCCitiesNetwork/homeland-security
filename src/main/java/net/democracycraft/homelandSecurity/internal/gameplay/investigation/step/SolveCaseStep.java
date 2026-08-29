package net.democracycraft.homelandSecurity.internal.gameplay.investigation.step;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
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

    public SolveCaseStep(@NotNull HomelandSecurity plugin, int order, int totalSteps) {
        super(plugin, "solve-case", order, totalSteps);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> isCompleted(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        return CompletableFuture.completedFuture(investigation.getStatus() == InvestigationStatus.SOLVED);
    }
}
