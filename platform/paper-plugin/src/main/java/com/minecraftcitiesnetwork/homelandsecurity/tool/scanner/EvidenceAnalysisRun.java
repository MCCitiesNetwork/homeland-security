package com.minecraftcitiesnetwork.homelandsecurity.tool.scanner;

import com.minecraftcitiesnetwork.homelandsecurity.config.SoundKeys;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.tool.block.ScannerAnalysisSettings;
import com.minecraftcitiesnetwork.homelandsecurity.util.Contents;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueItemMarks;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Runs one bench analysis over everything a detective is carrying.
 * <p>
 * The detective commits the batch and waits: the bar runs for as long as the batch is large, the
 * bench works audibly while it does, and the results arrive together at the end. Picking through
 * evidence one item at a time was three clicks for a guaranteed payout, which is not a decision.
 * <p>
 * Awards are only applied once the run completes, so walking away from a half-finished analysis
 * banks nothing - the wait is the cost of the reward.
 */
public final class EvidenceAnalysisRun {

    private static final @NotNull String BAR_FULL = "█";
    private static final @NotNull String BAR_EMPTY = "░";

    private EvidenceAnalysisRun() {
    }

    /**
     * Starts an analysis of every clue the player carries, reporting the outcome to {@code onDone}.
     *
     * @param onDone receives one summary line per case, in the order the cases were first seen
     */
    public static void start(
            @NotNull Plugin plugin, @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelperSupplier,
            @NotNull Supplier<InvestigationManager> investigationManagerSupplier,
            @NotNull Player player,
            @NotNull List<InventoryClues.Carried> batch,
            @NotNull ScannerAnalysisSettings config,
            @NotNull Consumer<Map<UUID, Outcome>> onDone
    ) {
        long totalTicks = config.durationTicks(batch.size());

        new BukkitRunnable() {
            long elapsed = 0L;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancel();
                    return;
                }

                elapsed++;
                double fraction = Math.min(1.0d, (double) elapsed / totalTicks);

                showProgress(player, config, batch.size(), fraction);
                if (elapsed % config.workingSoundIntervalTicks() == 0) {
                    playWorking(player, config, fraction);
                }

                if (elapsed >= totalTicks) {
                    cancel();
                    player.sendActionBar(Component.empty());
                    playComplete(player, config);
                    award(plugin, investigationAccessHelperSupplier, investigationManagerSupplier, player, batch, onDone);
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    /**
     * What one case yielded from the batch.
     * <p>
     * {@code refusedBecause} carries why the bench would not take the evidence, because a count of
     * refusals on its own tells a detective nothing they can act on. It is a per-case fact - a
     * closed case refuses all of its evidence for the same reason - so the first one stands for all.
     */
    public record Outcome(
            @NotNull String caseName,
            int scanned,
            int alreadyKnown,
            int refused,
            int points,
            @NotNull Optional<InvestigationAccessHelper.ProgressEligibility> refusedBecause
    ) {

        /** An outcome with nothing counted and no refusal. */
        Outcome(@NotNull String caseName) {
            this(caseName, 0, 0, 0, 0, Optional.empty());
        }

        @NotNull Outcome plus(
                boolean allowed,
                boolean first,
                int award,
                @NotNull InvestigationAccessHelper.ProgressEligibility eligibility) {
            if (!allowed) {
                return new Outcome(caseName, scanned, alreadyKnown, refused + 1, points,
                        refusedBecause.or(() -> Optional.of(eligibility)));
            }
            if (!first) {
                return new Outcome(caseName, scanned, alreadyKnown + 1, refused, points, refusedBecause);
            }
            return new Outcome(caseName, scanned + 1, alreadyKnown, refused, points + award, refusedBecause);
        }
    }

    private static void award(
            @NotNull Plugin plugin, @NotNull Supplier<InvestigationAccessHelper> investigationAccessHelper,
            @NotNull Supplier<InvestigationManager> investigationManager,
            @NotNull Player player,
            @NotNull List<InventoryClues.Carried> batch,
            @NotNull Consumer<Map<UUID, Outcome>> onDone
    ) {
        InvestigationAccessHelper helper = investigationAccessHelper.get();
        Map<UUID, Outcome> outcomes = new LinkedHashMap<>();
        List<CompletableFuture<Void>> awards = new ArrayList<>();

        for (InventoryClues.Carried carried : batch) {
            Optional<Investigation<?, ?>> found =
                    investigationManager.get().getInvestigation(carried.investigationId());
            if (found.isEmpty()) {
                continue;
            }
            Investigation<?, ?> investigation = found.orElseThrow();
            String caseName = PlainTextComponentSerializer.plainText().serialize(investigation.title());

            awards.add(helper.awardAnalyzeEvidence(player, investigation, carried.clue())
                    .thenAccept(analysis -> {
                        synchronized (outcomes) {
                            Outcome running = outcomes.getOrDefault(
                                    carried.investigationId(), new Outcome(caseName));
                            outcomes.put(carried.investigationId(), running.plus(
                                    analysis.isAllowed(), analysis.firstScan(), analysis.award(),
                                    analysis.eligibility()));
                        }
                        if (analysis.isAllowed() && analysis.firstScan()) {
                            // The bench keeps what it analysed: the item is evidence in the case
                            // file now, not something to carry back and hand in a second time.
                            plugin.getServer().getScheduler().runTask(plugin,
                                    () -> consume(player, carried.clue().uniqueIdentifier()));
                        }
                    })
                    .exceptionally(_ -> null));
        }

        CompletableFuture.allOf(awards.toArray(new CompletableFuture<?>[0]))
                .thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (player.isOnline()) {
                        onDone.accept(outcomes);
                    }
                }));
    }

    private static void consume(@NotNull Player player, @NotNull UUID clueId) {
        ItemStack[] contents = Contents.all(player.getInventory());
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null) {
                continue;
            }
            if (ClueItemMarks.of(item).filter(marks -> marks.clueId().equals(clueId)).isPresent()) {
                int remaining = item.getAmount() - 1;
                if (remaining <= 0) {
                    player.getInventory().setItem(slot, null);
                } else {
                    item.setAmount(remaining);
                }
                return;
            }
        }
    }

    private static void showProgress(
            @NotNull Player player, @NotNull ScannerAnalysisSettings config, int total, double fraction) {
        if (!config.showsActionBar()) {
            return;
        }
        String template = config.actionBarLine();
        int length = config.actionBarLength();
        int filled = (int) Math.round(fraction * length);

        player.sendActionBar(MiniMessageUtil.parseOrPlain(template, Map.of(
                "%progress%", String.valueOf((int) Math.round(fraction * 100)),
                "%total%", String.valueOf(total),
                "%bar%", BAR_FULL.repeat(filled) + BAR_EMPTY.repeat(Math.max(0, length - filled))
        )));
    }

    private static void playWorking(
            @NotNull Player player, @NotNull ScannerAnalysisSettings config, double fraction) {
        Optional<Key> key = SoundKeys.of(config.workingSound());
        if (key.isEmpty()) {
            return;
        }
        // The pitch climbs across the run, so the bench audibly approaches finishing.
        float pitch = Math.clamp(config.workingSoundPitch() + (float) fraction * 0.5f, 0.5f, 2.0f);
        player.playSound(Sound.sound(key.orElseThrow(), Sound.Source.BLOCK, config.workingSoundVolume(), pitch));
    }

    private static void playComplete(@NotNull Player player, @NotNull ScannerAnalysisSettings config) {
        Optional<Key> key = SoundKeys.of(config.completeSound());
        if (key.isEmpty()) {
            return;
        }
        player.playSound(Sound.sound(
                key.orElseThrow(), Sound.Source.BLOCK, config.completeSoundVolume(), config.completeSoundPitch()));
    }

}
