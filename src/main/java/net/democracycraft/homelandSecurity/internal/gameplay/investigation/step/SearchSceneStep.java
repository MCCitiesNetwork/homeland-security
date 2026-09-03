package net.democracycraft.homelandSecurity.internal.gameplay.investigation.step;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.LocationStep;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.StepInfo;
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

    public SearchSceneStep(@NotNull HomelandSecurity plugin, int order, int totalSteps) {
        super(plugin, "search-scene", order, totalSteps);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> isCompleted(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        InvestigationStatus status = investigation.getStatus();
        return CompletableFuture.completedFuture(status == InvestigationStatus.SEARCHED || status.isClosed());
    }

    @Override
    public @NotNull Optional<Location> getTargetLocation(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        Location crimeLocation = investigation.getCrimeLocation();
        return crimeLocation.getWorld() != null ? Optional.of(crimeLocation) : Optional.empty();
    }

    @Override
    public @NotNull StepInfo getStepInfo(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        Map<String, String> placeholders = basePlaceholders(investigation);
        putLocationPlaceholders(placeholders, detective, getTargetLocation(detective, investigation).orElse(null));
        return StepInfo.of(placeholders);
    }
}
