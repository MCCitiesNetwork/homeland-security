package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.FightManager;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.IntentResult;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.NearMiss;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.PlayerSnapshot;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotIntent;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotIntentPipeline;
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

    private final FightManager fightManager;
    private final FirstExchangeObserver firstExchanges;
    private final ShotIntentPipeline pipeline;
    private final ProjectileShotListener projectiles;
    private final Server server;
    private final Supplier<InvestigationLifecycleConfig> lifecycleConfig;
    private final Predicate<UUID> recordableWorld;
    private final LongSupplier currentTick;

    private final Map<Pair, Long> lastRecordedTick = new HashMap<>();
    private long lastSweepTick = Long.MIN_VALUE;

    /**
     * @param recordableWorld whether a miss in this world is worth a record at all - the same
     *                        worlds list the clue collector uses, so a training range records
     *                        nothing
     */
    public ShotIntentTicker(@NotNull FightManager fightManager,
                            @NotNull FirstExchangeObserver firstExchanges,
                            @NotNull ShotIntentPipeline pipeline,
                            @NotNull ProjectileShotListener projectiles,
                            @NotNull Server server,
                            @NotNull Supplier<InvestigationLifecycleConfig> lifecycleConfig,
                            @NotNull Predicate<UUID> recordableWorld,
                            @NotNull LongSupplier currentTick) {
        this.fightManager = fightManager;
        this.firstExchanges = firstExchanges;
        this.pipeline = pipeline;
        this.projectiles = projectiles;
        this.server = server;
        this.lifecycleConfig = lifecycleConfig;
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
            Location at = player.getLocation();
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

        MissedShots.record(fightManager, firstExchanges, result.shot(), chosen);
    }

    /** Everyone in a fight the shooter is already in: the people a miss is most likely aimed at. */
    private @NotNull Set<UUID> opponentsOf(@NotNull UUID shooter) {
        Set<UUID> opponents = new HashSet<>();
        for (FightDto fight : fightManager.getFightsByAttacker(shooter)) {
            for (UUID involved : fight.getInvolvedPlayers()) {
                if (!involved.equals(shooter)) opponents.add(involved);
            }
        }
        return opponents;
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

    private record Pair(UUID shooter, UUID victim) {
    }
}
