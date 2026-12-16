package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.IntentResult;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.NearMiss;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.PlayerSnapshot;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntent;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The main thread's whole share of judging missed shots: one call a tick, however many shots
 * were fired.
 * <p>
 * In order: record what the worker found since last tick, walk the arrows still in flight, then
 * hand the worker a fresh snapshot of where everyone stands. Fight state is main-thread-owned
 * everywhere else in the plugin, which is why recording happens here and not on the worker; the
 * worker never sees an entity, only the snapshot this task copies for it.
 */
public final class ShotIntentTicker implements Runnable {

    /**
     * Ticks within which a second miss from the same shooter at the same person records nothing.
     * A magazine is one fight, not thirty rows and thirty clue candidates.
     */
    static final long PAIR_COALESCE_TICKS = 20L;

    private static final long SWEEP_INTERVAL_TICKS = 1_200L;

    private final @NotNull FightManager fightManager;
    private final @NotNull FirstExchangeObserver firstExchanges;
    private final @NotNull ShotIntentPipeline pipeline;
    private final @NotNull ProjectileShots projectiles;
    private final @NotNull Server server;
    private final @NotNull Supplier<InvestigationLifecycleSettings> lifecycleConfig;
    private final @NotNull Supplier<FightLimits> fightLimits;
    private final @NotNull Predicate<UUID> recordableWorld;
    private final @NotNull LongSupplier currentTick;

    private final @NotNull Map<Pair, Long> lastRecordedTick = new HashMap<>();
    private long lastSweepTick = Long.MIN_VALUE;
    private final @NotNull LawfulHits lawful;

    /** Which life of a shooter a miss belongs to. */
    private final @NotNull PlayerLives lives;

    /**
     * @param recordableWorld whether a miss in this world is worth a record at all - the same
     *                        worlds list the clue collector uses, so a training range records
     *                        nothing
     */
    public ShotIntentTicker(@NotNull FightManager fightManager,
                            @NotNull FirstExchangeObserver firstExchanges,
                            @NotNull ShotIntentPipeline pipeline,
                            @NotNull ProjectileShots projectiles,
                            @NotNull Server server,
                            @NotNull Supplier<InvestigationLifecycleSettings> lifecycleConfig,
                            @NotNull Predicate<UUID> recordableWorld,
                            @NotNull LongSupplier currentTick,
                            @NotNull LawfulHits lawful,
                            @NotNull PlayerLives lives) {
        this.lawful = lawful;
        this.lives = lives;
        this.fightManager = fightManager;
        this.firstExchanges = firstExchanges;
        this.pipeline = pipeline;
        this.projectiles = projectiles;
        this.server = server;
        this.lifecycleConfig = lifecycleConfig;
        this.fightLimits = FightLimits.supplier(lifecycleConfig);
        this.recordableWorld = recordableWorld;
        this.currentTick = currentTick;
    }

    @Override
    public void run() {
        long tick = currentTick.getAsLong();
        pipeline.drainResults(result -> record(result, tick));
        projectiles.sampleInFlight(tick);
        pipeline.publish(snapshot(tick));
        sweepIfDue(tick);
    }

    private @NotNull PlayerSnapshot snapshot(long tick) {
        PlayerSnapshot.Builder builder = PlayerSnapshot.builder(tick);
        for (Player player : server.getOnlinePlayers()) {
            if (!FightParticipants.isValid(player)) continue;
            Location at = Positions.of(player);
            builder.add(player.getUniqueId(), player.getWorld().getUID(), at.getX(), at.getY(), at.getZ());
        }
        return builder.build();
    }

    private void record(@NotNull IntentResult result, long tick) {
        if (!missesEnabled() || !recordableWorld.test(result.shot().world())) return;

        List<NearMiss> candidates = result.candidates();
        if (candidates.isEmpty()) return;
        UUID shooter = result.shot().shooter();
        // A lone candidate is the choice whoever they are fighting, so the opponent set - a walk over
        // every fight the shooter is in - is only built to break a tie.
        NearMiss chosen = candidates.size() == 1
                ? candidates.getFirst()
                : ShotIntent.choose(candidates, opponentsOf(shooter)::contains).orElseThrow();

        Pair pair = new Pair(shooter, chosen.victim());
        Long last = lastRecordedTick.get(pair);
        if (last != null && tick - last < PAIR_COALESCE_TICKS) return;
        lastRecordedTick.put(pair, tick);

        MissedShots.record(fightManager, fightLimits, firstExchanges, result.shot(), chosen, lawful, lives, tick);
    }

    /** Everyone in a fight the shooter is already in: the people a miss is most likely aimed at. */
    private @NotNull Set<UUID> opponentsOf(@NotNull UUID shooter) {
        return fightManager.getFightsByAttacker(shooter).stream()
                .flatMap(fight -> fight.involvedPlayers().stream())
                .filter(involved -> !involved.equals(shooter))
                .collect(Collectors.toCollection(HashSet::new));
    }

    private boolean missesEnabled() {
        try {
            return lifecycleConfig.get().areProjectileMissesEnabled();
        } catch (IllegalStateException | NullPointerException configNotLoaded) {
            return true;
        }
    }

    private void sweepIfDue(long tick) {
        if (lastSweepTick != Long.MIN_VALUE && tick - lastSweepTick < SWEEP_INTERVAL_TICKS) return;
        lastSweepTick = tick;
        lastRecordedTick.values().removeIf(recorded -> tick - recorded >= PAIR_COALESCE_TICKS);
    }

    private record Pair(@NotNull UUID shooter, @NotNull UUID victim) {
    }
}
