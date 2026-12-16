package com.minecraftcitiesnetwork.homelandsecurity.killlimit;

import java.util.logging.Logger;
import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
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
import java.util.Optional;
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

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<KillLimitSettings> killLimitConfig;
    private final @NotNull PlayerKillsModule module;

    /** killer -> victim -> pair counter. */
    private final @NotNull Map<UUID, Map<UUID, Counter>> pairCounters = new ConcurrentHashMap<>();
    /** killer -> total counter (its rowUuid is the killer, the table's own key). */
    private final @NotNull Map<UUID, Counter> totalCounters = new ConcurrentHashMap<>();
    /** attacker -> last time they were told a hit was blocked. */
    private final @NotNull Map<UUID, Long> lastBlockNoticeAt = new ConcurrentHashMap<>();

    private @Nullable BukkitTask sweepTask;

    private final @NotNull EventPublisher events;

    public KillLimitManager(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<HomelandDatabase> homelandDatabase,
            @NotNull Supplier<KillLimitSettings> killLimitConfig,
            @NotNull EventPublisher events) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.logger = logger;
        this.killLimitConfig = killLimitConfig;
        this.events = Objects.requireNonNull(events, "events");
        this.module = new PlayerKillsModule(homelandDatabase.get());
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
                    StyledLog.error(logger, "KillLimit", "Failed to load the kill limit counters", loadFailed);
                    return null;
                });
    }

    private void seed(
            @NotNull List<PlayerKillPairEntity> pairs,
            @NotNull List<PlayerKillTotalEntity> totals
    ) {
        long now = System.currentTimeMillis();
        Optional<KillLimitSettings> config = config();
        long pairPeriod = config.map(KillLimitSettings::perVictimDecayMillis).orElse(0L);
        long totalPeriod = config.map(KillLimitSettings::totalDecayMillis).orElse(0L);

        pairCounters.clear();
        totalCounters.clear();

        int expired = 0;
        List<PlayerKillPairEntity> pairDeletes = new ArrayList<>();
        List<PlayerKillTotalEntity> totalDeletes = new ArrayList<>();
        for (PlayerKillPairEntity pair : pairs) {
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

        for (PlayerKillTotalEntity total : totals) {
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

        StyledLog.info(logger, "KillLimit",
                "Loaded " + pairCounters.values().stream().mapToInt(Map::size).sum() + " pair counter(s) and "
                        + totalCounters.size() + " total counter(s), dropped " + expired + " decayed to zero offline.");

        startSweepTask();
    }

    private void startSweepTask() {
        if (sweepTask != null) {
            sweepTask.cancel();
        }
        long interval = config().map(KillLimitSettings::sweepIntervalTicks).orElse(600L);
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
        Optional<KillLimitSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        KillLimitSettings config = loaded.orElseThrow();

        long now = System.currentTimeMillis();

        if (config.perVictimKillLimit() > 0) {
            Counter pair = pairCounters
                    .computeIfAbsent(killer.getUniqueId(), _ -> new ConcurrentHashMap<>())
                    .computeIfAbsent(victimUniqueIdentifier, _ -> new Counter(UUID.randomUUID(), 0, now));
            bump(pair, config.perVictimDecayMillis(), now);
            module.savePair(new PlayerKillPairEntity(
                            pair.rowUuid, killer.getUniqueId(), victimUniqueIdentifier, pair.count, pair.checkpointAtEpochMs))
                    .exceptionally(saveFailed -> {
                        warnSave(killer.getUniqueId(), saveFailed);
                        return null;
                    });
            pair.dirty = false;

            if (pair.count == config.perVictimKillLimit()) {
                long remaining = remainingMs(pair, config.perVictimKillLimit(), config.perVictimDecayMillis(), now);
                Messages.send(killer, MessageKeys.KILL_LIMIT_PAIR_REACHED,
                        Messages.value("player", victimName),
                        Messages.value("remaining", DurationUtil.format(remaining)));
                events.publish(new KillLimitReachedEvent(killer, victimUniqueIdentifier, config.perVictimKillLimit(), remaining));
            }
        }

        if (config.totalKillLimit() > 0) {
            Counter total = totalCounters
                    .computeIfAbsent(killer.getUniqueId(), killerId -> new Counter(killerId, 0, now));
            bump(total, config.totalDecayMillis(), now);
            module.saveTotal(new PlayerKillTotalEntity(
                            killer.getUniqueId(), total.count, total.checkpointAtEpochMs))
                    .exceptionally(saveFailed -> {
                        warnSave(killer.getUniqueId(), saveFailed);
                        return null;
                    });
            total.dirty = false;

            if (total.count == config.totalKillLimit()) {
                long remaining = remainingMs(total, config.totalKillLimit(), config.totalDecayMillis(), now);
                Messages.send(killer, MessageKeys.KILL_LIMIT_TOTAL_REACHED,
                        Messages.value("remaining", DurationUtil.format(remaining)));
                events.publish(new KillLimitReachedEvent(killer, config.totalKillLimit(), remaining));
            }
        }
    }

    /** Whether damage from this attacker to this victim is blocked by the pair ledger. */
    public boolean isPairBlocked(@NotNull UUID attackerUniqueIdentifier, @NotNull UUID victimUniqueIdentifier) {
        Optional<KillLimitSettings> loaded = config();
        if (loaded.isEmpty()) {
            return false;
        }
        KillLimitSettings config = loaded.orElseThrow();
        if (config.perVictimKillLimit() <= 0) {
            return false;
        }
        Optional<Counter> found = pairCounter(attackerUniqueIdentifier, victimUniqueIdentifier);
        if (found.isEmpty()) {
            return false;
        }
        Counter pair = found.orElseThrow();
        applyDecay(pair, config.perVictimDecayMillis(), System.currentTimeMillis());
        return pair.count >= config.perVictimKillLimit();
    }

    /** Whether damage from this attacker to anyone is blocked by the total ledger. */
    public boolean isTotalBlocked(@NotNull UUID attackerUniqueIdentifier) {
        Optional<KillLimitSettings> loaded = config();
        if (loaded.isEmpty()) {
            return false;
        }
        KillLimitSettings config = loaded.orElseThrow();
        if (config.totalKillLimit() <= 0) {
            return false;
        }
        Counter total = totalCounters.get(attackerUniqueIdentifier);
        if (total == null) {
            return false;
        }
        applyDecay(total, config.totalDecayMillis(), System.currentTimeMillis());
        return total.count >= config.totalKillLimit();
    }

    /** Time until the pair block lifts, for messages. Zero when not blocked. */
    public long remainingPairMs(@NotNull UUID attackerUniqueIdentifier, @NotNull UUID victimUniqueIdentifier) {
        Optional<KillLimitSettings> loaded = config();
        Optional<Counter> found = pairCounter(attackerUniqueIdentifier, victimUniqueIdentifier);
        if (loaded.isEmpty() || found.isEmpty()) {
            return 0L;
        }
        KillLimitSettings config = loaded.orElseThrow();
        Counter pair = found.orElseThrow();
        return remainingMs(pair, config.perVictimKillLimit(), config.perVictimDecayMillis(), System.currentTimeMillis());
    }

    /** Time until the total block lifts, for messages. Zero when not blocked. */
    public long remainingTotalMs(@NotNull UUID attackerUniqueIdentifier) {
        Optional<KillLimitSettings> loaded = config();
        Counter total = totalCounters.get(attackerUniqueIdentifier);
        if (loaded.isEmpty() || total == null) {
            return 0L;
        }
        KillLimitSettings config = loaded.orElseThrow();
        return remainingMs(total, config.totalKillLimit(), config.totalDecayMillis(), System.currentTimeMillis());
    }

    /**
     * The kills counted against this player right now, per victim and in total, with decay applied.
     * Reading changes nothing: the sweep still persists what decayed.
     *
     * @param killerUniqueIdentifier the player whose kills to read
     * @return their counts; empty when the config has not loaded
     */
    public @NotNull KillCounts killsOf(@NotNull UUID killerUniqueIdentifier) {
        Optional<KillLimitSettings> loaded = config();
        if (loaded.isEmpty()) {
            return KillCounts.NONE;
        }
        KillLimitSettings config = loaded.orElseThrow();
        Map<UUID, Counter> byVictim = pairCounters.getOrDefault(killerUniqueIdentifier, Map.of());
        Counter total = totalCounters.get(killerUniqueIdentifier);
        return total == null
                ? countsAt(byVictim, config.perVictimDecayMillis(), System.currentTimeMillis())
                : countsAt(byVictim, total, config.perVictimDecayMillis(), config.totalDecayMillis(), System.currentTimeMillis());
    }

    /**
     * The counts these counters hold at {@code now}, each decayed on its own clock. A victim whose
     * count has decayed to zero is left out.
     */
    static @NotNull KillCounts countsAt(
            @NotNull Map<UUID, Counter> byVictim,
            @NotNull Counter total,
            long perVictimDecayMs,
            long totalDecayMs,
            long now
    ) {
        return new KillCounts(perVictimAt(byVictim, perVictimDecayMs, now), decayedCount(total, totalDecayMs, now));
    }

    /** As the form with a total, for a killer with none counted. */
    static @NotNull KillCounts countsAt(
            @NotNull Map<UUID, Counter> byVictim,
            long perVictimDecayMs,
            long now
    ) {
        return new KillCounts(perVictimAt(byVictim, perVictimDecayMs, now), 0);
    }

    private static @NotNull Map<UUID, Integer> perVictimAt(@NotNull Map<UUID, Counter> byVictim, long perVictimDecayMs, long now) {
        Map<UUID, Integer> perVictim = new HashMap<>();
        for (Map.Entry<UUID, Counter> entry : byVictim.entrySet()) {
            int count = decayedCount(entry.getValue(), perVictimDecayMs, now);
            if (count > 0) {
                perVictim.put(entry.getKey(), count);
            }
        }
        return perVictim;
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

    /** Decays one killer's counters against each victim, moving each to the deletes or the saves it belongs in. */
    private void sweepKiller(
            Map.@NotNull Entry<UUID, Map<UUID, Counter>> byKiller,
            @NotNull KillLimitSettings config,
            long now,
            @NotNull List<PlayerKillPairEntity> pairDeletes,
            @NotNull List<PlayerKillPairEntity> pairSaves) {
        for (Map.Entry<UUID, Counter> entry : new ArrayList<>(byKiller.getValue().entrySet())) {
            Counter pair = entry.getValue();
            applyDecay(pair, config.perVictimDecayMillis(), now);
            if (pair.count <= 0) {
                byKiller.getValue().remove(entry.getKey());
                pairDeletes.add(new PlayerKillPairEntity(
                        pair.rowUuid, byKiller.getKey(), entry.getKey(), 0, pair.checkpointAtEpochMs));
            } else if (pair.dirty) {
                pair.dirty = false;
                pairSaves.add(new PlayerKillPairEntity(
                        pair.rowUuid, byKiller.getKey(), entry.getKey(), pair.count, pair.checkpointAtEpochMs));
            }
        }
    }

    /**
     * Applies decay everywhere, deletes counters that reached zero and persists the ones a decay
     * changed - the database tracks current counts within one sweep interval.
     */
    private void sweep() {
        Optional<KillLimitSettings> loaded = config();
        if (loaded.isEmpty()) {
            return;
        }
        KillLimitSettings config = loaded.orElseThrow();
        long now = System.currentTimeMillis();
        List<PlayerKillPairEntity> pairDeletes = new ArrayList<>();
        List<PlayerKillPairEntity> pairSaves = new ArrayList<>();
        List<PlayerKillTotalEntity> totalDeletes = new ArrayList<>();
        List<PlayerKillTotalEntity> totalSaves = new ArrayList<>();

        pairCounters.entrySet().forEach(byKiller -> sweepKiller(byKiller, config, now, pairDeletes, pairSaves));
        pairCounters.entrySet().removeIf(entry -> entry.getValue().isEmpty());

        for (Map.Entry<UUID, Counter> entry : new ArrayList<>(totalCounters.entrySet())) {
            Counter total = entry.getValue();
            applyDecay(total, config.totalDecayMillis(), now);
            if (total.count <= 0) {
                totalCounters.remove(entry.getKey());
                totalDeletes.add(new PlayerKillTotalEntity(entry.getKey(), 0, total.checkpointAtEpochMs));
            } else if (total.dirty) {
                total.dirty = false;
                totalSaves.add(new PlayerKillTotalEntity(entry.getKey(), total.count, total.checkpointAtEpochMs));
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

    private @NotNull Optional<Counter> pairCounter(@NotNull UUID attackerUniqueIdentifier, @NotNull UUID victimUniqueIdentifier) {
        return Optional.ofNullable(pairCounters.get(attackerUniqueIdentifier)).map(byVictim -> byVictim.get(victimUniqueIdentifier));
    }

    private void warnSave(@NotNull UUID killerUniqueIdentifier, @NotNull Throwable saveFailed) {
        StyledLog.warn(logger, "KillLimit", "Failed to persist a kill counter of " + killerUniqueIdentifier, saveFailed);
    }

    private @NotNull Optional<KillLimitSettings> config() {
        try {
            return Optional.of(killLimitConfig.get());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }
}
