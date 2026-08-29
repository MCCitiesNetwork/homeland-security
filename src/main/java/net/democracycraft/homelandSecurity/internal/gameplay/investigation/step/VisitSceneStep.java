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
 * First step: get to the crime scene.
 * <p>
 * Completed once the detective has set foot in the scene (the same in-memory visit guard the visit
 * award uses), or when the case has already been searched - at that point the scene is gone and
 * going there guides nobody anywhere.
 */
public class VisitSceneStep extends AbstractInvestigationStep<MurderInvestigation>
        implements LocationStep<MurderInvestigation> {

    public VisitSceneStep(@NotNull HomelandSecurity plugin, int order, int totalSteps) {
        super(plugin, "visit-scene", order, totalSteps);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> isCompleted(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        boolean pastTheScene = investigation.getStatus() == InvestigationStatus.SEARCHED
                || investigation.getStatus().isClosed();
        return CompletableFuture.completedFuture(pastTheScene
                || plugin.getInvestigationAccessHelper().hasVisitedCrimeScene(detective, investigation));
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
