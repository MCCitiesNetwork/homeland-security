package com.minecraftcitiesnetwork.homelandsecurity.investigation.intent;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;
import java.util.logging.Logger;
import org.assertj.core.api.Assertions;


/**
 * The shootout harness. Drives the pipeline the way a tick loop would - one snapshot and one
 * result drain per tick on the "main" thread, shots arriving on other threads - at a load well
 * beyond anything the server will see, and measures the two numbers that matter:
 * <ul>
 *   <li>what the main thread paid per tick, which must stay a small fraction of the 50 ms budget
 *       whatever the shot rate, because that is the whole point of the design;</li>
 *   <li>what the worker paid per tick, which only has to keep up.</li>
 * </ul>
 * The bounds are deliberately loose: this is a smoke bound against a regression that makes the
 * work scale with shots instead of players, not a benchmark. The measured figures are printed so
 * a real number is in the build log.
 * <p>
 * Twenty shooters on full auto at ten rounds a second is 200 shots a second, or 10 a tick. The
 * harness fires 200 a tick - twenty times that - with the cooldown off, so every one of them is
 * evaluated against the whole crowd.
 */
@Tag("load")
class ShotIntentLoadTest {

    private static final Logger LOGGER = Loggers.quiet(ShotIntentLoadTest.class.getName());

    private static final int PLAYERS = 200;
    private static final int SHOOTERS = 20;
    private static final int SHOTS_PER_TICK = 200;
    private static final int TICKS = 200;
    private static final double ARENA = 120.0D;

    private static final double MAIN_THREAD_BUDGET_MS_PER_TICK = 5.0D;
    private static final double WORKER_BUDGET_MS_PER_TICK = 20.0D;

    @Test
    @DisplayName("200 shots a tick into 200 players costs the main thread almost nothing and the worker keeps up")
    void aShootoutStaysInsideTheTickBudget() throws Exception {
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            ShotIntentRule unbudgeted = ShotIntentRule.DEFAULT.unbudgeted();
            ShotIntentPipeline pipeline = new ShotIntentPipeline(() -> unbudgeted, worker);
            Random random = new Random(20260911L);
            UUID[] shooters = new UUID[SHOOTERS];
            for (int i = 0; i < SHOOTERS; i++) shooters[i] = Players.named("crowd-" + i);

            AtomicInteger delivered = new AtomicInteger();
            long mainNanos = 0L;
            long submitNanos = 0L;
            long workerStart = System.nanoTime();

            for (long tick = 1; tick <= TICKS; tick++) {
                long snapshotStart = System.nanoTime();
                PlayerSnapshot crowd = Crowds.arena(PLAYERS, ARENA, tick, tick);
                pipeline.publish(crowd);
                pipeline.drainResults(_ -> delivered.incrementAndGet());
                mainNanos += System.nanoTime() - snapshotStart;

                // Shots arrive from the event thread. Timed separately: this is what a
                // WeaponMechanics handler pays per shot.
                long submitStart = System.nanoTime();
                submitShots(pipeline, crowd, random, tick, SHOTS_PER_TICK, i -> shooters[random.nextInt(SHOOTERS)]);
                submitNanos += System.nanoTime() - submitStart;
            }

            ShotIntentPipelineTest.awaitIdle(pipeline);
            long workerElapsed = System.nanoTime() - workerStart;
            worker.shutdown();
            Assertions.assertThat(worker.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
            pipeline.drainResults(_ -> delivered.incrementAndGet());

            double mainMsPerTick = mainNanos / 1e6 / TICKS;
            double submitMicrosPerShot = submitNanos / 1e3 / (double) (SHOTS_PER_TICK * TICKS);
            double workerMsPerTick = workerElapsed / 1e6 / TICKS;

            LOGGER.info(String.format("""
                    ShotIntent load: %d players, %d shots/tick, %d ticks
                      main thread  snapshot+drain  %.3f ms/tick
                      event thread submit          %.3f us/shot
                      worker       wall            %.3f ms/tick (includes main-thread time)
                      evaluated %d, dropped %d, near misses delivered %d""",
                    PLAYERS, SHOTS_PER_TICK, TICKS, mainMsPerTick, submitMicrosPerShot, workerMsPerTick,
                    pipeline.evaluated(), pipeline.droppedQueueFull(), delivered.get()));

            Assertions.assertThat(pipeline.evaluated() + pipeline.droppedQueueFull()).isEqualTo((long) SHOTS_PER_TICK * TICKS);
            Assertions.assertThat(pipeline.droppedQueueFull())
                    .as("the worker fell behind a queue of %d", unbudgeted.maxQueuedShots())
                    .isZero();
            Assertions.assertThat(delivered.get()).as("a crowd this dense should produce near misses").isPositive();
            Assertions.assertThat(mainMsPerTick).isLessThan(MAIN_THREAD_BUDGET_MS_PER_TICK);
            Assertions.assertThat(workerMsPerTick).isLessThan(WORKER_BUDGET_MS_PER_TICK);
        } finally {
            worker.shutdownNow();
        }
    }

    /** Submits one tick's shots, the {@code i}th fired by {@code shooterOf(i)}. */
    private static void submitShots(ShotIntentPipeline pipeline, PlayerSnapshot crowd, Random random, long tick, int count,
                                    IntFunction<UUID> shooterOf) {
        for (int i = 0; i < count; i++) {
            pipeline.submit(randomShot(shooterOf.apply(i), crowd, random, tick));
        }
    }

    @Test
    @DisplayName("with the default cooldown, twenty shooters on full auto are judged forty times a second, not two hundred")
    void theCooldownCollapsesAutomaticFire() {
        ShotIntentPipeline pipeline = new ShotIntentPipeline(() -> ShotIntentRule.DEFAULT, Runnable::run);
        Random random = new Random(7L);
        UUID[] shooters = new UUID[SHOOTERS];
        for (int i = 0; i < SHOOTERS; i++) shooters[i] = Players.named("crowd-" + i);

        int ticks = 20;
        int shotsPerTick = 10;                          // 20 shooters at 10 rounds/s is 200/s
        for (long tick = 1; tick <= ticks; tick++) {
            PlayerSnapshot crowd = Crowds.arena(PLAYERS, ARENA, tick, tick);
            pipeline.publish(crowd);
            submitShots(pipeline, crowd, random, tick, shotsPerTick, i -> shooters[i % SHOOTERS]);
        }

        long fired = (long) ticks * shotsPerTick;
        Assertions.assertThat(pipeline.evaluated() + pipeline.droppedCooldown()).isEqualTo(fired);
        // Each of the shooters that fired is judged at most once per ten ticks: 2 times in 20.
        Assertions.assertThat(pipeline.evaluated()).isLessThanOrEqualTo(2L * SHOOTERS);
    }

    /** A shot from the shooter's own position toward a random point in the arena. */
    private static ShotSegment randomShot(UUID shooter, PlayerSnapshot crowd, Random random, long tick) {
        int index = 0;
        for (int i = 0; i < crowd.size(); i++) {
            if (crowd.id(i).equals(shooter)) {
                index = i;
                break;
            }
        }
        double eyeY = crowd.y(index) + 1.62D;
        return new ShotSegment(shooter, crowd.world(index),
                crowd.x(index), eyeY, crowd.z(index),
                random.nextDouble() * ARENA, eyeY + random.nextGaussian() * 0.5D, random.nextDouble() * ARENA,
                tick);
    }
}
