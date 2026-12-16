package com.minecraftcitiesnetwork.homelandsecurity.investigation.intent;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Takes shots in from whichever thread fires them, judges them on a worker, and hands the results
 * back on the main thread. The main thread's share of a shootout is one call to
 * {@link #publish} and one to {@link #drainResults} per tick, however many rounds were fired.
 * <p>
 * Three threads touch this and each has its own path:
 * <ul>
 *   <li><b>Event thread</b> - {@link #submit}. Offers to a bounded queue and kicks the worker if
 *       it is idle. When the queue is full the shot is dropped and counted; nothing waits.</li>
 *   <li><b>Worker</b> - {@link #drain()}. Runs on the executor, one drain at a time. Applies the
 *       shooter cooldown and the per-tick cap before doing any geometry, evaluates the survivors
 *       against the newest snapshot, and queues what it finds. All the cooldown state lives here
 *       and is touched by nothing else, so it needs no locking.</li>
 *   <li><b>Main thread</b> - {@link #publish} each tick with a fresh snapshot, then
 *       {@link #drainResults} to record what the worker found. Fight state is main-thread-owned
 *       everywhere else in the plugin, which is why the recording cannot happen on the worker.</li>
 * </ul>
 * The executor must run tasks one at a time - a single-thread executor - so that shots from one
 * shooter are judged in the order they were fired and the cooldown map is never shared. A direct
 * executor works too and is what the tests use to make the worker synchronous.
 */
public final class ShotIntentPipeline {

    /** How often, in ticks, the cooldown map is swept of shooters who have stopped firing. */
    private static final long SWEEP_INTERVAL_TICKS = 1_200L;

    private final @NotNull Supplier<ShotIntentRule> rule;
    private final @NotNull Executor worker;
    private final @NotNull BlockingQueue<ShotSegment> pending;
    private final @NotNull Queue<IntentResult> results = new ConcurrentLinkedQueue<>();
    private final @NotNull AtomicReference<PlayerSnapshot> snapshot = new AtomicReference<>(PlayerSnapshot.EMPTY);
    private final @NotNull AtomicBoolean draining = new AtomicBoolean();
    private final @NotNull AtomicLong droppedQueueFull = new AtomicLong();
    private final @NotNull AtomicLong droppedCooldown = new AtomicLong();
    private final @NotNull AtomicLong droppedTickCap = new AtomicLong();
    private final @NotNull AtomicLong evaluated = new AtomicLong();

    // Worker-only state. Never read or written from another thread.
    private final @NotNull Map<UUID, Long> lastEvaluatedTick = new HashMap<>();
    private long capTick = Long.MIN_VALUE;
    private int evaluatedThisTick;
    private long lastSweepTick = Long.MIN_VALUE;

    /**
     * @param rule   a supplier because {@code /hs reload} swaps the config instance; the queue
     *               bound is read once at construction, everything else on every drain
     * @param worker where {@link #drain()} runs; must execute one task at a time
     */
    public ShotIntentPipeline(@NotNull Supplier<ShotIntentRule> rule, @NotNull Executor worker) {
        this.rule = rule;
        this.worker = worker;
        this.pending = new ArrayBlockingQueue<>(rule.get().maxQueuedShots());
    }

    /**
     * Hands a shot to the worker. Returns false when the queue is full and the shot was dropped.
     * Safe from any thread and never blocks.
     */
    public boolean submit(@NotNull ShotSegment shot) {
        if (!pending.offer(shot)) {
            droppedQueueFull.incrementAndGet();
            return false;
        }
        scheduleDrain();
        return true;
    }

    /** Main thread, once per tick, before {@link #drainResults}. */
    public void publish(@NotNull PlayerSnapshot players) {
        snapshot.set(players);
        if (!pending.isEmpty()) scheduleDrain();
    }

    /** Main thread, once per tick. Empties the result queue into the consumer. */
    public int drainResults(@NotNull Consumer<IntentResult> consumer) {
        int count = 0;
        IntentResult result;
        while ((result = results.poll()) != null) {
            consumer.accept(result);
            count++;
        }
        return count;
    }

    private void scheduleDrain() {
        if (!draining.compareAndSet(false, true)) return;
        try {
            worker.execute(this::drain);
        } catch (RejectedExecutionException shuttingDown) {
            // The executor is gone, which only happens on disable. Leave the shots queued and the
            // flag clear so nothing is stuck if a publish arrives before the plugin is fully down.
            draining.set(false);
        }
    }

    /** The worker's whole job. Package-private so a test can run it by hand. */
    void drain() {
        try {
            ShotIntentRule current = rule.get();
            Queue<ShotSegment> batch = new ArrayDeque<>();
            pending.drainTo(batch);
            for (ShotSegment shot : batch) {
                evaluate(shot, current);
            }
        } finally {
            draining.set(false);
            // A submit that raced the flag reset would otherwise wait for the next publish.
            if (!pending.isEmpty()) scheduleDrain();
        }
    }

    private void evaluate(@NotNull ShotSegment shot, @NotNull ShotIntentRule current) {
        long tick = shot.tick();
        sweepIfDue(tick, current);

        Long last = lastEvaluatedTick.get(shot.shooter());
        if (shot.rateLimited() && last != null && current.shooterCooldownTicks() > 0
                && tick - last < current.shooterCooldownTicks()) {
            droppedCooldown.incrementAndGet();
            return;
        }

        if (tick != capTick) {
            capTick = tick;
            evaluatedThisTick = 0;
        }
        if (evaluatedThisTick >= current.maxEvaluationsPerTick()) {
            droppedTickCap.incrementAndGet();
            return;
        }
        evaluatedThisTick++;
        if (shot.rateLimited()) lastEvaluatedTick.put(shot.shooter(), tick);
        evaluated.incrementAndGet();

        PlayerSnapshot players = Objects.requireNonNull(snapshot.get(), "A snapshot is always published.");
        List<NearMiss> found = ShotIntent.candidates(shot, players, current);
        if (!found.isEmpty()) {
            results.add(new IntentResult(shot, players.tick(), found));
        }
    }

    private void sweepIfDue(long tick, @NotNull ShotIntentRule current) {
        if (lastSweepTick != Long.MIN_VALUE && tick - lastSweepTick < SWEEP_INTERVAL_TICKS) return;
        lastSweepTick = tick;
        long stale = tick - current.shooterCooldownTicks();
        Iterator<Map.Entry<UUID, Long>> it = lastEvaluatedTick.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue() < stale) it.remove();
        }
    }

    /** Shots refused because the queue was full. */
    public long droppedQueueFull() {
        return droppedQueueFull.get();
    }

    /** Shots skipped because the shooter had been judged within the cooldown. */
    public long droppedCooldown() {
        return droppedCooldown.get();
    }

    /** Shots skipped because the tick's evaluation cap was already spent. */
    public long droppedTickCap() {
        return droppedTickCap.get();
    }

    /** Shots the geometry actually ran for. */
    public long evaluated() {
        return evaluated.get();
    }

    /** Shots waiting for the worker right now. */
    public int queued() {
        return pending.size();
    }

    /** True while a drain is scheduled or running. With {@link #queued()} zero and this false, the worker is idle. */
    public boolean busy() {
        return draining.get() || !pending.isEmpty();
    }
}
