package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocations;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.LocationStep;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.StepInfo;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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

    public AnalyzeEvidenceStep(@NotNull Supplier<InvestigationProgressManager> investigationProgressManager,
            @NotNull Supplier<InvestigationScannerLocations> investigationScannerLocations,
            @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper, @NotNull Supplier<InvestigationStepsConfig> investigationStepsConfig,
            int order, int totalSteps) {
        super(investigationProgressManager, investigationScannerLocations, investigationAccessHelper, investigationStepsConfig, "analyze-evidence",
                order, totalSteps);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> isCompleted(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        List<ItemClue> itemClues = List.copyOf(investigation.clueManager().getCluesByType(ItemClue.class));
        if (itemClues.isEmpty()) {
            return CompletableFuture.completedFuture(true);
        }

        // One lookup per clue, composed: the step is done when every one of them has been scanned
        // by this detective. allOf keeps the manager's async facade intact - nothing blocks.
        List<CompletableFuture<Boolean>> lookups = itemClues.stream()
                .map(clue -> investigationProgressManager.get()
                        .hasScannedClue(investigation.uniqueIdentifier(), detective.getUniqueId(), clue.uniqueIdentifier())
                        .exceptionally(_ -> false)) // a failed lookup reads as not scanned
                .toList();

        return CompletableFuture.allOf(lookups.toArray(new CompletableFuture<?>[0]))
                .thenApply(_ -> lookups.stream().allMatch(lookup -> lookup.getNow(false)));
    }

    @Override
    public @NotNull Optional<Location> getTargetLocation(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        return nearestScanner(detective);
    }

    @Override
    public @NotNull StepInfo getStepInfo(@NotNull Player detective, @NotNull MurderInvestigation investigation) {
        Map<String, String> placeholders = basePlaceholders(investigation);
        // One snapshot serves the nearest scanner and the count, so the two agree.
        List<Location> scanners = investigationScannerLocations.get().locations();
        nearestScanner(detective, scanners).ifPresentOrElse(
                target -> putLocationPlaceholders(placeholders, detective, target),
                () -> putUnknownLocationPlaceholders(placeholders));
        placeholders.put("%scanner_count%", String.valueOf(scanners.size()));
        placeholders.put("%clue_count%",
                String.valueOf(investigation.clueManager().getCluesByType(ItemClue.class).size()));
        return StepInfo.of(placeholders);
    }

    /**
     * The scanner closest to where the detective stands, same world only - guiding across worlds
     * would show a distance that means nothing.
     */
    private @NotNull Optional<Location> nearestScanner(@NotNull Player detective) {
        return nearestScanner(detective, investigationScannerLocations.get().locations());
    }

    private static @NotNull Optional<Location> nearestScanner(@NotNull Player detective, @NotNull List<Location> scanners) {
        Location detectiveLocation = Positions.of(detective);
        return scanners.stream()
                .filter(scanner -> Objects.equals(detectiveLocation.getWorld(), scanner.getWorld()))
                .min(Comparator.comparingDouble(scanner -> scanner.distanceSquared(detectiveLocation)));
    }
}
