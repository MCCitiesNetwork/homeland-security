package net.democracycraft.homelandSecurity.internal.gameplay.investigation.step;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.LocationStep;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.StepInfo;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Third step: take the brushed clues to an evidence scanner.
 * <p>
 * The guiding target is the scanner <em>nearest to the detective right now</em>, re-picked on every
 * read - walk away from one and towards another and the action bar switches its guidance. Completed
 * when this detective has scanned every item clue of the case; scanning is per-detective, so each
 * detective walks this step for themselves.
 */
public class AnalyzeEvidenceStep extends AbstractInvestigationStep<MurderInvestigation>
        implements LocationStep<MurderInvestigation> {

    public AnalyzeEvidenceStep(@NotNull HomelandSecurity plugin, int order, int totalSteps) {
        super(plugin, "analyze-evidence", order, totalSteps);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> isCompleted(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        List<ItemClue> itemClues = List.copyOf(investigation.getClueManager().getCluesByType(ItemClue.class));
        if (itemClues.isEmpty()) {
            return CompletableFuture.completedFuture(true);
        }

        // One lookup per clue, composed: the step is done when every one of them has been scanned
        // by this detective. allOf keeps the manager's async facade intact - nothing blocks.
        List<CompletableFuture<Boolean>> lookups = itemClues.stream()
                .map(clue -> plugin.getInvestigationProgressManager()
                        .hasScannedClue(investigation.getUniqueIdentifier(), detective.getUniqueId(), clue.getUniqueIdentifier())
                        .exceptionally(throwable -> false)) // a failed lookup reads as not scanned
                .toList();

        return CompletableFuture.allOf(lookups.toArray(new CompletableFuture[0]))
                .thenApply(ignored -> lookups.stream().allMatch(lookup -> lookup.getNow(false)));
    }

    @Override
    public @NotNull Optional<Location> getTargetLocation(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        return nearestScanner(detective);
    }

    @Override
    public @NotNull StepInfo getStepInfo(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        Map<String, String> placeholders = basePlaceholders(investigation);
        putLocationPlaceholders(placeholders, detective, nearestScanner(detective).orElse(null));
        placeholders.put("%scanner_count%",
                String.valueOf(plugin.getInvestigationScannerLocations().getLocations().size()));
        placeholders.put("%clue_count%",
                String.valueOf(investigation.getClueManager().getCluesByType(ItemClue.class).size()));
        return StepInfo.of(placeholders);
    }

    /**
     * The scanner closest to where the detective stands, same world only - guiding across worlds
     * would show a distance that means nothing.
     */
    private @NotNull Optional<Location> nearestScanner(@NotNull Player detective) {
        Location detectiveLocation = detective.getLocation();

        Location nearest = null;
        double nearestDistanceSquared = Double.MAX_VALUE;

        for (Location scanner : plugin.getInvestigationScannerLocations().getLocations()) {
            if (scanner.getWorld() == null || !scanner.getWorld().equals(detectiveLocation.getWorld())) {
                continue;
            }
            double distanceSquared = scanner.distanceSquared(detectiveLocation);
            if (distanceSquared < nearestDistanceSquared) {
                nearest = scanner;
                nearestDistanceSquared = distanceSquared;
            }
        }

        return Optional.ofNullable(nearest);
    }
}
