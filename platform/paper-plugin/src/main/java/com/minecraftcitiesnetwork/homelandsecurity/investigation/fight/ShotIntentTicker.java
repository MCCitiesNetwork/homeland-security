package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.IntentResult;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.NearMiss;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.PlayerSnapshot;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntent;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotSegment;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * The main thread's whole share of judging missed shots: one call a tick, however many shots
 * were fired.
 * <p>
 * In order: record what the worker found, once nothing fired with it can still reach somebody else,
 * walk the arrows still in flight, then hand the worker a fresh snapshot of where everyone stands. Fight state is main-thread-owned
 * everywhere else in the plugin, which is why recording happens here and not on the worker; the
 * worker never sees an entity, only the snapshot this task copies for it.
 */
public final class ShotIntentTicker implements Runnable {

    /**
     * Ticks within which a second miss from the same shooter at the same person records nothing.
     * A magazine is one fight, not thirty rows and thirty clue candidates.
     */
    static final long PAIR_COALESCE_TICKS = 20L;

    /**
     * The longest a miss waits to see whether the rest of what was fired with it reaches somebody else.
     * Long enough for a pellet to cross a shotgun's range. A blow the two land on each other
     * meanwhile does not overtake it: see {@link #beforeHit}.
     */
    static final long VOLLEY_WAIT_TICKS = 5L;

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

    /** The near misses whose volley has not settled yet, in the order they were found. */
    private final @NotNull List<Waiting> waiting = new ArrayList<>();
    /** The ones to record now, in order. Each is taken out before it is recorded, so a failure costs only itself. */
    private final @NotNull Queue<Waiting> settled = new ArrayDeque<>();
    private final @NotNull Map<Pair, Long> lastRecordedTick = new HashMap<>();
    private long lastSweepTick = Long.MIN_VALUE;
    private final @NotNull LawfulHits lawful;

    /** Which life of a shooter a miss belongs to. */
    private final @NotNull PlayerLives lives;
    private final @NotNull Logger logger;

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
                            @NotNull PlayerLives lives,
                            @NotNull Logger logger) {
        this.logger = logger;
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
        takeResults();
        List.copyOf(waiting).stream().filter(miss -> isSettled(miss, tick)).forEach(this::release);
        recordSettled(tick);
        projectiles.sampleInFlight(tick);
        pipeline.publish(snapshot(tick));
        sweepIfDue(tick);
    }

    /**
     * Main thread, as a hit is judged and before it is written. A near miss of the player struck, past
     * whoever struck them, is recorded first: they fired first, and whoever is recorded first started
     * the fight. It no longer waits to learn whether the shot goes on to reach somebody else.
     */
    public void beforeHit(@NotNull UUID attacker, @NotNull UUID struck) {
        takeResults();
        move(miss -> miss.isPast(attacker, struck));
        recordSettled(currentTick.getAsLong());
    }

    private void takeResults() {
        pipeline.drainResults(result -> attempt(() -> await(result)));
    }

    /** Settles who a shot went past and whether that was lawful, as things stand now, and has it wait. */
    private void await(@NotNull IntentResult result) {
        if (!missesEnabled() || !recordableWorld.test(result.shot().world())) return;

        List<NearMiss> candidates = result.candidates();
        if (candidates.isEmpty()) return;
        ShotSegment shot = result.shot();
        NearMiss chosen = choose(shot, candidates);
        if (isCoalesced(shot, chosen)) return;
        waiting.add(new Waiting(shot, chosen, MissedShots.lawfulness(lawful, shot, chosen)));
    }

    private @NotNull NearMiss choose(@NotNull ShotSegment shot, @NotNull List<NearMiss> candidates) {
        // A lone candidate is the choice whoever they are fighting, so the opponent set - a walk over
        // every fight the shooter is in - is only built to break a tie.
        if (candidates.size() == 1) return candidates.getFirst();
        return candidates.stream()
                .filter(near -> shot.details().volley().hasTouched(near.victim()))
                .findFirst()
                .orElseGet(() -> ShotIntent.choose(candidates, opponentsOf(shot.shooter())::contains).orElseThrow());
    }

    private static boolean isSettled(@NotNull Waiting miss, long tick) {
        return !miss.isStanding()
                || !miss.shot().details().volley().isFlying()
                || tick - miss.shot().tick() >= VOLLEY_WAIT_TICKS;
    }

    /** Has a miss recorded next, behind any earlier one the other way between the same two players. */
    private void release(@NotNull Waiting miss) {
        int place = waiting.indexOf(miss);
        if (place < 0) return;
        List<Waiting> earlier = List.copyOf(waiting.subList(0, place));
        move(other -> other.isPast(miss.shot().shooter(), miss.near().victim()) && earlier.contains(other));
        move(miss::equals);
    }

    private void move(@NotNull Predicate<Waiting> which) {
        waiting.removeIf(miss -> which.test(miss) && settled.add(miss));
    }

    private void recordSettled(long tick) {
        Waiting miss;
        while ((miss = settled.poll()) != null) {
            Waiting next = miss;
            attempt(() -> record(next, tick));
        }
    }

    /** A near miss that cannot be judged or recorded costs itself, never the ones behind it or the hit being written. */
    private void attempt(@NotNull Runnable work) {
        try {
            work.run();
        } catch (RuntimeException failure) {
            StyledLog.error(logger, "Fight", "A missed shot could not be recorded.", failure);
        }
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

    private void record(@NotNull Waiting miss, long tick) {
        if (!miss.isStanding() || isCoalesced(miss.shot(), miss.near())) return;
        lastRecordedTick.put(new Pair(miss.shot().shooter(), miss.near().victim()), miss.shot().tick());
        MissedShots.record(fightManager, fightLimits, firstExchanges, miss.shot(), miss.near(), miss.lawfulness(), lives, tick);
    }

    private boolean isCoalesced(@NotNull ShotSegment shot, @NotNull NearMiss near) {
        Long last = lastRecordedTick.get(new Pair(shot.shooter(), near.victim()));
        return last != null && shot.tick() - last < PAIR_COALESCE_TICKS;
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

    /** A shot that went past somebody, with who and whether it was lawful settled as it was found. */
    private record Waiting(@NotNull ShotSegment shot, @NotNull NearMiss near, @NotNull Lawfulness lawfulness) {

        /** Whether it is still a miss at them: not once its volley has reached somebody else instead. */
        boolean isStanding() {
            return shot.details().volley().mayBeAimedAt(near.victim());
        }

        boolean isPast(@NotNull UUID passed, @NotNull UUID shooter) {
            return near.victim().equals(passed) && shot.shooter().equals(shooter);
        }
    }

    private record Pair(@NotNull UUID shooter, @NotNull UUID victim) {
    }
}
