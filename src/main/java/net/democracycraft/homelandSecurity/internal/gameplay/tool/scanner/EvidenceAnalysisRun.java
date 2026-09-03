package net.democracycraft.homelandSecurity.internal.gameplay.tool.scanner;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationAccessHelper;
import net.democracycraft.homelandSecurity.internal.data.config.game.tool.block.ScannerAnalysisConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

    private static final String BAR_FULL = "█";
    private static final String BAR_EMPTY = "░";

    private EvidenceAnalysisRun() {
    }

    /**
     * Starts an analysis of every clue the player carries, reporting the outcome to {@code onDone}.
     *
     * @param onDone receives one summary line per case, in the order the cases were first seen
     */
    public static void start(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player,
            @NotNull List<InventoryClues.Carried> batch,
            @NotNull ScannerAnalysisConfig config,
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
                if (elapsed % config.getWorkingSoundIntervalTicks() == 0) {
                    playWorking(player, config, fraction);
                }

                if (elapsed >= totalTicks) {
                    cancel();
                    player.sendActionBar(Component.empty());
                    playComplete(player, config);
                    award(plugin, player, batch, onDone);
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
            @Nullable InvestigationAccessHelper.ProgressEligibility refusedBecause
    ) {

        Outcome plus(
                boolean allowed,
                boolean first,
                int award,
                @Nullable InvestigationAccessHelper.ProgressEligibility eligibility) {
            if (!allowed) {
                return new Outcome(caseName, scanned, alreadyKnown, refused + 1, points,
                        refusedBecause == null ? eligibility : refusedBecause);
            }
            if (!first) {
                return new Outcome(caseName, scanned, alreadyKnown + 1, refused, points, refusedBecause);
            }
            return new Outcome(caseName, scanned + 1, alreadyKnown, refused, points + award, refusedBecause);
        }
    }

    private static void award(
            @NotNull HomelandSecurity plugin,
            @NotNull Player player,
            @NotNull List<InventoryClues.Carried> batch,
            @NotNull Consumer<Map<UUID, Outcome>> onDone
    ) {
        InvestigationAccessHelper helper = plugin.getInvestigationAccessHelper();
        Map<UUID, Outcome> outcomes = new LinkedHashMap<>();
        List<CompletableFuture<Void>> awards = new ArrayList<>();

        for (InventoryClues.Carried carried : batch) {
            Investigation<?, ?> investigation =
                    plugin.getInvestigationManager().getInvestigation(carried.investigationId());
            if (investigation == null) {
                continue;
            }
            String caseName = PlainTextComponentSerializer.plainText().serialize(investigation.getTitle());

            awards.add(helper.awardAnalyzeEvidence(player, investigation, carried.clue())
                    .thenAccept(analysis -> {
                        synchronized (outcomes) {
                            Outcome running = outcomes.getOrDefault(
                                    carried.investigationId(), new Outcome(caseName, 0, 0, 0, 0, null));
                            outcomes.put(carried.investigationId(), running.plus(
                                    analysis.isAllowed(), analysis.firstScan(), analysis.award(),
                                    analysis.eligibility()));
                        }
                        if (analysis.isAllowed() && analysis.firstScan()) {
                            // The bench keeps what it analysed: the item is evidence in the case
                            // file now, not something to carry back and hand in a second time.
                            plugin.getServer().getScheduler().runTask(plugin,
                                    () -> consume(player, carried.clue().getUniqueIdentifier()));
                        }
                    })
                    .exceptionally(failed -> null));
        }

        CompletableFuture.allOf(awards.toArray(new CompletableFuture[0]))
                .thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (player.isOnline()) {
                        onDone.accept(outcomes);
                    }
                }));
    }

    private static void consume(@NotNull Player player, @NotNull UUID clueId) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null) {
                continue;
            }
            String stored = item.getPersistentDataContainer()
                    .get(HomelandSecurityNamespacedKey.CLUE.getKey(), PersistentDataType.STRING);
            if (stored != null && stored.equalsIgnoreCase(clueId.toString())) {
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
            @NotNull Player player, @NotNull ScannerAnalysisConfig config, int total, double fraction) {
        String template = config.getActionBarMiniMessage();
        if (template.isBlank()) {
            return;
        }
        int length = config.getActionBarLength();
        int filled = (int) Math.round(fraction * length);

        player.sendActionBar(MiniMessageUtil.parseOrPlain(template, Map.of(
                "%progress%", String.valueOf((int) Math.round(fraction * 100)),
                "%total%", String.valueOf(total),
                "%bar%", BAR_FULL.repeat(filled) + BAR_EMPTY.repeat(Math.max(0, length - filled))
        )));
    }

    private static void playWorking(
            @NotNull Player player, @NotNull ScannerAnalysisConfig config, double fraction) {
        String sound = config.getWorkingSound();
        if (sound.isBlank()) {
            return;
        }
        Key key = keyOrNull(sound);
        if (key == null) {
            return;
        }
        // The pitch climbs across the run, so the bench audibly approaches finishing.
        float pitch = Math.clamp(config.getWorkingSoundPitch() + (float) fraction * 0.5f, 0.5f, 2.0f);
        player.playSound(Sound.sound(key, Sound.Source.BLOCK, config.getWorkingSoundVolume(), pitch));
    }

    private static void playComplete(@NotNull Player player, @NotNull ScannerAnalysisConfig config) {
        String sound = config.getCompleteSound();
        if (sound.isBlank()) {
            return;
        }
        Key key = keyOrNull(sound);
        if (key == null) {
            return;
        }
        player.playSound(Sound.sound(
                key, Sound.Source.BLOCK, config.getCompleteSoundVolume(), config.getCompleteSoundPitch()));
    }

    private static Key keyOrNull(@NotNull String sound) {
        try {
            return Key.key(sound);
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }
}
