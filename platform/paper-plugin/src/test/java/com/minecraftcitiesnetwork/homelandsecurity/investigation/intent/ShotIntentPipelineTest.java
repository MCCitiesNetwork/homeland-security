package com.minecraftcitiesnetwork.homelandsecurity.investigation.intent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;


/**
 * The budget half: what the worker refuses to do, and that the hand-off between threads loses
 * nothing it should keep.
 * <p>
 * Most tests use a direct executor so the worker runs inline and the test reads as a sequence.
 * The last one uses a real thread, because the flag that stops two drains overlapping is the kind
 * of thing that passes inline and races for real.
 */
class ShotIntentPipelineTest {

    private static final ShotIntentRule RULE = ShotIntentRule.DEFAULT;

    private static ShotIntentPipeline inline(ShotIntentRule rule) {
        return new ShotIntentPipeline(() -> rule, Runnable::run);
    }

    @Test
    @DisplayName("a shot past somebody comes back on the main thread with them named")
    void aNearMissIsHandedBackToTheMainThread() {
        ShotIntentPipeline pipeline = inline(RULE);
        pipeline.publish(Crowds.one(Players.BOB, 10.0D, 0.8D));

        Assertions.assertThat(pipeline.submit(Crowds.downRange(Players.ALICE, 40.0D, 1L))).isTrue();
        List<IntentResult> results = drained(pipeline);

        Assertions.assertThat(results).hasSize(1);
        Assertions.assertThat(results.getFirst().candidates()).extracting(NearMiss::victim).containsExactly(Players.BOB);
        Assertions.assertThat(results.getFirst().snapshotTick()).isEqualTo(1L);
        Assertions.assertThat(pipeline.evaluated()).isEqualTo(1L);
    }

    @Test
    @DisplayName("a magazine emptied at somebody is judged once per cooldown, not once per round")
    void aShooterIsJudgedOncePerCooldown() {
        ShotIntentPipeline pipeline = inline(RULE);
        pipeline.publish(Crowds.one(Players.BOB, 10.0D, 0.0D));

        // Thirty rounds over thirty ticks at a ten-tick cooldown: ticks 1, 11 and 21 are judged.
        for (long tick = 1; tick <= 30; tick++) {
            pipeline.submit(Crowds.downRange(Players.ALICE, 40.0D, tick));
        }

        Assertions.assertThat(pipeline.evaluated()).isEqualTo(3L);
        Assertions.assertThat(pipeline.droppedCooldown()).isEqualTo(27L);
        Assertions.assertThat(drained(pipeline)).hasSize(3);
    }

    @Test
    void theCooldownIsPerShooter() {
        ShotIntentPipeline pipeline = inline(RULE);
        pipeline.publish(Crowds.one(Players.BOB, 10.0D, 0.0D));

        pipeline.submit(Crowds.downRange(Players.ALICE, 40.0D, 1L));
        pipeline.submit(Crowds.downRange(Players.CARL, 40.0D, 1L));

        Assertions.assertThat(pipeline.evaluated()).isEqualTo(2L);
        Assertions.assertThat(pipeline.droppedCooldown()).isZero();
    }

    @Test
    @DisplayName("a tick that would evaluate more shots than the cap drops the rest and does not fall behind")
    void aTickOverTheCapDropsTheRest() {
        ShotIntentRule capped = new ShotIntentRule(1.5D, 1.0D, 0, 5, 1024);
        ShotIntentPipeline pipeline = inline(capped);
        pipeline.publish(Crowds.one(Players.BOB, 10.0D, 0.0D));

        for (int i = 0; i < 20; i++) pipeline.submit(Crowds.downRange(Players.ALICE, 40.0D, 7L));
        for (int i = 0; i < 3; i++) pipeline.submit(Crowds.downRange(Players.ALICE, 40.0D, 8L));

        Assertions.assertThat(pipeline.evaluated()).isEqualTo(8L);
        Assertions.assertThat(pipeline.droppedTickCap()).isEqualTo(15L);
    }

    @Test
    @DisplayName("a full queue drops the newest shot rather than making anyone wait")
    void aFullQueueDropsRatherThanBlocks() {
        ShotIntentRule tiny = new ShotIntentRule(1.5D, 1.0D, 0, 64, 2);
        // An executor that never runs: the queue can only fill.
        ShotIntentPipeline pipeline = new ShotIntentPipeline(() -> tiny, _ -> { });

        Assertions.assertThat(pipeline.submit(Crowds.downRange(Players.ALICE, 40.0D, 1L))).isTrue();
        Assertions.assertThat(pipeline.submit(Crowds.downRange(Players.ALICE, 40.0D, 2L))).isTrue();
        Assertions.assertThat(pipeline.submit(Crowds.downRange(Players.ALICE, 40.0D, 3L))).isFalse();
        Assertions.assertThat(pipeline.droppedQueueFull()).isEqualTo(1L);
        Assertions.assertThat(pipeline.queued()).isEqualTo(2);
    }

    @Test
    @DisplayName("a shot is judged against the newest snapshot, so a target who moved out of the line is not named")
    void theNewestSnapshotWins() {
        ShotIntentPipeline pipeline = inline(RULE);
        pipeline.publish(Crowds.one(Players.BOB, 10.0D, 0.0D));
        pipeline.publish(Crowds.one(Players.BOB, 10.0D, 5.0D));

        pipeline.submit(Crowds.downRange(Players.ALICE, 40.0D, 1L));

        Assertions.assertThat(drained(pipeline)).isEmpty();
    }

    @Test
    @DisplayName("a shot queued before the worker had a snapshot is judged when one arrives")
    void aShotWaitsForTheFirstSnapshot() {
        AtomicReference<Runnable> parked = new AtomicReference<>();
        ShotIntentPipeline pipeline = new ShotIntentPipeline(() -> RULE, parked::set);

        pipeline.submit(Crowds.downRange(Players.ALICE, 40.0D, 1L));
        parked.getAndSet(null).run();               // judged against EMPTY: nobody there
        Assertions.assertThat(drained(pipeline)).isEmpty();

        ShotIntentRule noCooldown = RULE.unbudgeted();
        ShotIntentPipeline again = new ShotIntentPipeline(() -> noCooldown, parked::set);
        again.submit(Crowds.downRange(Players.ALICE, 40.0D, 1L));
        again.publish(Crowds.one(Players.BOB, 10.0D, 0.0D));  // publish while a drain is scheduled but not run
        parked.getAndSet(null).run();

        Assertions.assertThat(drained(again)).hasSize(1);
    }

    @Test
    @DisplayName("shots submitted from several threads all reach the worker exactly once")
    void concurrentSubmissionsAreAllJudgedOnce() throws Exception {
        ExecutorService worker = Executors.newSingleThreadExecutor();
        ExecutorService shooters = Executors.newFixedThreadPool(8);
        try {
            ShotIntentRule noCooldown = RULE.unbudgeted();
            ShotIntentPipeline pipeline = new ShotIntentPipeline(() -> noCooldown, worker);
            pipeline.publish(Crowds.one(Players.BOB, 10.0D, 0.0D));

            int shots = 2_000;
            CountDownLatch done = new CountDownLatch(shots);
            for (int i = 0; i < shots; i++) {
                long tick = i;
                shooters.execute(() -> {
                    pipeline.submit(Crowds.downRange(Players.ALICE, 40.0D, tick));
                    done.countDown();
                });
            }
            Assertions.assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
            awaitIdle(pipeline);
            worker.shutdown();
            Assertions.assertThat(worker.awaitTermination(10, TimeUnit.SECONDS)).isTrue();

            Assertions.assertThat(pipeline.evaluated() + pipeline.droppedQueueFull()).isEqualTo(shots);
            Assertions.assertThat(drained(pipeline)).hasSize((int) pipeline.evaluated());
            Assertions.assertThat(pipeline.queued()).isZero();
        } finally {
            shooters.shutdownNow();
            worker.shutdownNow();
        }
    }

    /** Spins until the worker has nothing queued and no drain in flight. */
    static void awaitIdle(ShotIntentPipeline pipeline) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while (pipeline.busy()) {
            if (System.nanoTime() > deadline) throw new AssertionError("worker never went idle: " + pipeline.queued() + " queued");
            Thread.sleep(1);
        }
    }

    private static List<IntentResult> drained(ShotIntentPipeline pipeline) {
        List<IntentResult> results = new ArrayList<>();
        pipeline.drainResults(results::add);
        return results;
    }
}
