package net.democracycraft.homelandSecurity.internal.gameplay.record;

import net.democracycraft.homelandSecurity.api.util.event.EventPublisher;
import net.democracycraft.homelandSecurity.internal.gameplay.event.KillLimitReachedEvent;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.data.config.game.KillLimitConfig;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerKillPairRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.PlayerKillTotalRow;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.PlayerKillsModule;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The kill limit counters, run on the sentence model: rows in the database, a cache in memory,
 * decay applied lazily on every read so counts are exact at any instant, and a periodic sweep
 * that persists what decayed and deletes what reached zero - a restart reconstructs the exact
 * state from rows plus elapsed time.
 * <p>
 * Two fundamentally separate ledgers, each losing ONE kill per configured period on its own
 * clock: the per-victim pairs (killer against one victim) and the killer's total. A new kill
 * never resets a running clock - partial progress toward the next drop is kept, checkpoint
 * semantics like sentences.
 */
public class KillLimitManager {

    /** How often a blocked attacker is told why their hits do nothing. */
    private static final long BLOCK_NOTICE_INTERVAL_MS = 3_000L;

    /** One counter: its persisted row identity, current count and decay checkpoint. */
    static final class Counter {
        private final @NotNull UUID rowUuid;
        private int count;
        private long checkpointAtEpochMs;
        private boolean dirty;

        Counter(@NotNull UUID rowUuid, int count, long checkpointAtEpochMs) {
            this.rowUuid = rowUuid;
            this.count = count;
            this.checkpointAtEpochMs = checkpointAtEpochMs;
        }
    }

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull PlayerKillsModule module;

    /** killer -> victim -> pair counter. */
    private final Map<UUID, Map<UUID, Counter>> pairCounters = new ConcurrentHashMap<>();
    /** killer -> total counter (its rowUuid is the killer, the table's own key). */
    private final Map<UUID, Counter> totalCounters = new ConcurrentHashMap<>();
    /** attacker -> last time they were told a hit was blocked. */
    private final Map<UUID, Long> lastBlockNoticeAt = new ConcurrentHashMap<>();

    private @Nullable BukkitTask sweepTask;

    private final @NotNull EventPublisher events;

    public KillLimitManager(@NotNull HomelandSecurity plugin, @NotNull EventPublisher events) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.events = Objects.requireNonNull(events, "events");
        this.module = new PlayerKillsModule(plugin.getHomelandDatabase());
    }

    /**
     * Loads both ledgers, applies the decay their rows accumulated while the server was down,
     * drops what decayed to zero, and starts the sweep.
     */
    public void load() {
        module.loadAllPairs()
                .thenCombine(module.loadAllTotals(), (pairs, totals) -> {
                    plugin.getServer().getScheduler().runTask(plugin, () -> seed(pairs, totals));
                    return (Void) null;
                })
                .exceptionally(loadFailed -> {
                    StyledLog.error(plugin.getComponentLogger(), "KillLimit",
                            "Failed to load the kill limit counters: " + loadFailed.getMessage());
                    return null;
                });
    }

    private void seed(
            @NotNull List<PlayerKillPairRow> pairs,
            @NotNull List<PlayerKillTotalRow> totals
    ) {
        long now = System.currentTimeMillis();
        KillLimitConfig config = config();
        long pairPeriod = config != null ? config.getPerVictimDecayMillis() : 0L;
        long totalPeriod = config != null ? config.getTotalDecayMillis() : 0L;

        pairCounters.clear();
        totalCounters.clear();

        int expired = 0;
        List<PlayerKillPairRow> pairDeletes = new ArrayList<>();
        List<PlayerKillTotalRow> totalDeletes = new ArrayList<>();
        for (PlayerKillPairRow pair : pairs) {
            Counter counter = new Counter(pair.pairUuid(), pair.killCount(), pair.lastDecayAtEpochMs());
            if (pairPeriod > 0) {
                applyDecay(counter, pairPeriod, now);
            }
            if (counter.count <= 0) {
                pairDeletes.add(pair);
                expired++;
                continue;
            }
            pairCounters.computeIfAbsent(pair.killerUniqueIdentifier(), _ -> new ConcurrentHashMap<>())
                    .put(pair.victimUniqueIdentifier(), counter);
        }

        for (PlayerKillTotalRow total : totals) {
            Counter counter = new Counter(total.killerUniqueIdentifier(), total.killCount(), total.lastDecayAtEpochMs());
            if (totalPeriod > 0) {
                applyDecay(counter, totalPeriod, now);
            }
            if (counter.count <= 0) {
                totalDeletes.add(total);
                expired++;
                continue;
            }
            totalCounters.put(total.killerUniqueIdentifier(), counter);
        }
        module.writePairs(pairDeletes, List.of());
        module.writeTotals(totalDeletes, List.of());

        StyledLog.info(plugin.getComponentLogger(), "KillLimit",
                "Loaded " + pairCounters.values().stream().mapToInt(Map::size).sum() + " pair counter(s) and "
                        + totalCounters.size() + " total counter(s), dropped " + expired + " decayed to zero offline.");

        startSweepTask();
    }

    private void startSweepTask() {
        if (sweepTask != null) {
            sweepTask.cancel();
        }
        KillLimitConfig config = config();
        long interval = config != null ? config.getSweepIntervalTicks() : 600L;
        sweepTask = new BukkitRunnable() {
            @Override
            public void run() {
                sweep();
            }
        }.runTaskTimer(plugin, interval, interval);
    }

    /**
     * Counts one kill on both ledgers, tells the killer when this kill is the one that crosses a
     * limit, and persists the changed rows. World gating is the caller's - the listener only
     * calls this for kills inside investigation worlds.
     */
    public void recordKill(@NotNull Player killer, @NotNull UUID victimUniqueIdentifier, @NotNull String victimName) {
        KillLimitConfig config = config();
        if (config == null) {
            return;
        }

        long now = System.currentTimeMillis();

        if (config.getPerVictimKillLimit() > 0) {
            Counter pair = pairCounters
                    .computeIfAbsent(killer.getUniqueId(), _ -> new ConcurrentHashMap<>())
                    .computeIfAbsent(victimUniqueIdentifier, _ -> new Counter(UUID.randomUUID(), 0, now));
            bump(pair, config.getPerVictimDecayMillis(), now);
            module.savePair(new PlayerKillPairRow(
                            pair.rowUuid, killer.getUniqueId(), victimUniqueIdentifier, pair.count, pair.checkpointAtEpochMs))
                    .exceptionally(saveFailed -> warnSave(killer.getUniqueId(), saveFailed));
            pair.dirty = false;

            if (pair.count == config.getPerVictimKillLimit()) {
                long remaining = remainingMs(pair, config.getPerVictimKillLimit(), config.getPerVictimDecayMillis(), now);
                Messages.send(killer, MessageKeys.KILL_LIMIT_PAIR_REACHED,
                        Messages.value("player", victimName),
                        Messages.value("remaining", DurationUtil.format(remaining)));
                events.publish(new KillLimitReachedEvent(killer, victimUniqueIdentifier, config.getPerVictimKillLimit(), remaining));
            }
        }

        if (config.getTotalKillLimit() > 0) {
            Counter total = totalCounters
                    .computeIfAbsent(killer.getUniqueId(), killerId -> new Counter(killerId, 0, now));
            bump(total, config.getTotalDecayMillis(), now);
            module.saveTotal(new PlayerKillTotalRow(
                            killer.getUniqueId(), total.count, total.checkpointAtEpochMs))
                    .exceptionally(saveFailed -> warnSave(killer.getUniqueId(), saveFailed));
            total.dirty = false;

            if (total.count == config.getTotalKillLimit()) {
                long remaining = remainingMs(total, config.getTotalKillLimit(), config.getTotalDecayMillis(), now);
                Messages.send(killer, MessageKeys.KILL_LIMIT_TOTAL_REACHED,
                        Messages.value("remaining", DurationUtil.format(remaining)));
                events.publish(new KillLimitReachedEvent(killer, null, config.getTotalKillLimit(), remaining));
            }
        }
    }

    /** Whether damage from this attacker to this victim is blocked by the pair ledger. */
    public boolean isPairBlocked(@NotNull UUID attackerUniqueIdentifier, @NotNull UUID victimUniqueIdentifier) {
        KillLimitConfig config = config();
        if (config == null || config.getPerVictimKillLimit() <= 0) {
            return false;
        }
        Counter pair = pairCounter(attackerUniqueIdentifier, victimUniqueIdentifier);
        if (pair == null) {
            return false;
        }
        applyDecay(pair, config.getPerVictimDecayMillis(), System.currentTimeMillis());
        return pair.count >= config.getPerVictimKillLimit();
    }

    /** Whether damage from this attacker to anyone is blocked by the total ledger. */
    public boolean isTotalBlocked(@NotNull UUID attackerUniqueIdentifier) {
        KillLimitConfig config = config();
        if (config == null || config.getTotalKillLimit() <= 0) {
            return false;
        }
        Counter total = totalCounters.get(attackerUniqueIdentifier);
        if (total == null) {
            return false;
        }
        applyDecay(total, config.getTotalDecayMillis(), System.currentTimeMillis());
        return total.count >= config.getTotalKillLimit();
    }

    /** Time until the pair block lifts, for messages. Zero when not blocked. */
    public long remainingPairMs(@NotNull UUID attackerUniqueIdentifier, @NotNull UUID victimUniqueIdentifier) {
        KillLimitConfig config = config();
        Counter pair = pairCounter(attackerUniqueIdentifier, victimUniqueIdentifier);
        if (config == null || pair == null) {
            return 0L;
        }
        return remainingMs(pair, config.getPerVictimKillLimit(), config.getPerVictimDecayMillis(), System.currentTimeMillis());
    }

    /** Time until the total block lifts, for messages. Zero when not blocked. */
    public long remainingTotalMs(@NotNull UUID attackerUniqueIdentifier) {
        KillLimitConfig config = config();
        Counter total = totalCounters.get(attackerUniqueIdentifier);
        if (config == null || total == null) {
            return 0L;
        }
        return remainingMs(total, config.getTotalKillLimit(), config.getTotalDecayMillis(), System.currentTimeMillis());
    }

    /**
     * The kills counted against this player right now, per victim and in total, with decay applied.
     * Reading changes nothing: the sweep still persists what decayed.
     *
     * @param killerUniqueIdentifier the player whose kills to read
     * @return their counts; empty when the config has not loaded
     */
    public @NotNull KillCounts killsOf(@NotNull UUID killerUniqueIdentifier) {
        KillLimitConfig config = config();
        if (config == null) {
            return KillCounts.NONE;
        }
        return countsAt(pairCounters.get(killerUniqueIdentifier), totalCounters.get(killerUniqueIdentifier),
                config.getPerVictimDecayMillis(), config.getTotalDecayMillis(), System.currentTimeMillis());
    }

    /**
     * The counts these counters hold at {@code now}, each decayed on its own clock. A victim whose
     * count has decayed to zero is left out.
     */
    static @NotNull KillCounts countsAt(
            @Nullable Map<UUID, Counter> byVictim,
            @Nullable Counter total,
            long perVictimDecayMs,
            long totalDecayMs,
            long now
    ) {
        Map<UUID, Integer> perVictim = new HashMap<>();
        if (byVictim != null) {
            for (Map.Entry<UUID, Counter> entry : byVictim.entrySet()) {
                int count = decayedCount(entry.getValue(), perVictimDecayMs, now);
                if (count > 0) {
                    perVictim.put(entry.getKey(), count);
                }
            }
        }
        int totalCount = total == null ? 0 : decayedCount(total, totalDecayMs, now);
        return new KillCounts(perVictim, totalCount);
    }

    /**
     * Whether a blocked attacker should be told right now. Rate limited so a sword combo is one
     * line, not one per swing.
     */
    public boolean shouldNotifyBlocked(@NotNull UUID attackerUniqueIdentifier) {
        long now = System.currentTimeMillis();
        Long last = lastBlockNoticeAt.get(attackerUniqueIdentifier);
        if (last != null && now - last < BLOCK_NOTICE_INTERVAL_MS) {
            return false;
        }
        lastBlockNoticeAt.put(attackerUniqueIdentifier, now);
        return true;
    }

    /**
     * Applies decay everywhere, deletes counters that reached zero and persists the ones a decay
     * changed - the database tracks current counts within one sweep interval.
     */
    private void sweep() {
        KillLimitConfig config = config();
        if (config == null) {
            return;
        }
        long now = System.currentTimeMillis();
        List<PlayerKillPairRow> pairDeletes = new ArrayList<>();
        List<PlayerKillPairRow> pairSaves = new ArrayList<>();
        List<PlayerKillTotalRow> totalDeletes = new ArrayList<>();
        List<PlayerKillTotalRow> totalSaves = new ArrayList<>();

        for (Map.Entry<UUID, Map<UUID, Counter>> byKiller : pairCounters.entrySet()) {
            for (Map.Entry<UUID, Counter> entry : new ArrayList<>(byKiller.getValue().entrySet())) {
                Counter pair = entry.getValue();
                applyDecay(pair, config.getPerVictimDecayMillis(), now);
                if (pair.count <= 0) {
                    byKiller.getValue().remove(entry.getKey());
                    pairDeletes.add(new PlayerKillPairRow(
                            pair.rowUuid, byKiller.getKey(), entry.getKey(), 0, pair.checkpointAtEpochMs));
                } else if (pair.dirty) {
                    pair.dirty = false;
                    pairSaves.add(new PlayerKillPairRow(
                            pair.rowUuid, byKiller.getKey(), entry.getKey(), pair.count, pair.checkpointAtEpochMs));
                }
            }
        }
        pairCounters.entrySet().removeIf(entry -> entry.getValue().isEmpty());

        for (Map.Entry<UUID, Counter> entry : new ArrayList<>(totalCounters.entrySet())) {
            Counter total = entry.getValue();
            applyDecay(total, config.getTotalDecayMillis(), now);
            if (total.count <= 0) {
                totalCounters.remove(entry.getKey());
                totalDeletes.add(new PlayerKillTotalRow(entry.getKey(), 0, total.checkpointAtEpochMs));
            } else if (total.dirty) {
                total.dirty = false;
                totalSaves.add(new PlayerKillTotalRow(entry.getKey(), total.count, total.checkpointAtEpochMs));
            }
        }

        // One batch per table per pass, not a statement each.
        module.writePairs(pairDeletes, pairSaves);
        module.writeTotals(totalDeletes, totalSaves);
    }

    /** Pending decay first, then the new kill; a counter coming from zero starts its clock now. */
    private static void bump(@NotNull Counter counter, long periodMs, long now) {
        applyDecay(counter, periodMs, now);
        if (counter.count <= 0) {
            counter.checkpointAtEpochMs = now;
        }
        counter.count++;
    }

    /**
     * The lazy advance: consume every full period since the checkpoint as one kill each. The
     * checkpoint only rolls forward by the periods actually consumed, so partial progress toward
     * the next drop is never lost.
     */
    private static void applyDecay(@NotNull Counter counter, long periodMs, long now) {
        int applied = counter.count - decayedCount(counter, periodMs, now);
        if (applied <= 0) {
            return;
        }
        counter.count -= applied;
        counter.checkpointAtEpochMs = counter.count == 0 ? now : counter.checkpointAtEpochMs + applied * periodMs;
        counter.dirty = true;
    }

    /** What the counter reads at {@code now}: one kill fewer for every full period since its checkpoint. */
    private static int decayedCount(@NotNull Counter counter, long periodMs, long now) {
        if (counter.count <= 0 || periodMs <= 0) {
            return counter.count;
        }
        long steps = (now - counter.checkpointAtEpochMs) / periodMs;
        if (steps <= 0) {
            return counter.count;
        }
        return counter.count - (int) Math.min(steps, counter.count);
    }

    /** When the count drops under the limit: the (count - limit + 1)-th next decay, from the checkpoint. */
    private static long remainingMs(@NotNull Counter counter, int limit, long periodMs, long now) {
        if (limit <= 0 || counter.count < limit) {
            return 0L;
        }
        long dropsNeeded = counter.count - limit + 1L;
        return Math.max(0L, counter.checkpointAtEpochMs + dropsNeeded * periodMs - now);
    }

    private @Nullable Counter pairCounter(@NotNull UUID attackerUniqueIdentifier, @NotNull UUID victimUniqueIdentifier) {
        Map<UUID, Counter> byVictim = pairCounters.get(attackerUniqueIdentifier);
        return byVictim != null ? byVictim.get(victimUniqueIdentifier) : null;
    }

    private @Nullable Void warnSave(@NotNull UUID killerUniqueIdentifier, @NotNull Throwable saveFailed) {
        StyledLog.warn(plugin.getComponentLogger(), "KillLimit",
                "Failed to persist a kill counter of " + killerUniqueIdentifier + ": " + saveFailed.getMessage());
        return null;
    }

    private @Nullable KillLimitConfig config() {
        try {
            return plugin.getKillLimitConfig();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }
}
