package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotDetails;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotSegment;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.OptionalLong;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.mockito.MockedStatic;
import org.mockito.Mockito;


/**
 * The main thread's one task a tick: snapshot who is where, hand the worker's findings to the
 * fight, and never record the same pair twice in a breath.
 */
class ShotIntentTickerTest {

    /** Held here because a {@link Location} holds its world weakly: one nothing else holds can be collected mid-test. */
    private final World world = world();
    private final FightManagerImp fights = new FightManagerImp();
    // Cooldown off: these tests are about what the ticker does with results, not what the worker drops.
    private final ShotIntentPipeline pipeline = new ShotIntentPipeline(() -> ShotIntentRule.DEFAULT.unbudgeted(), Runnable::run);
    private final AtomicLong tick = new AtomicLong(100L);
    private final Server server = serverWith(bobStandingAt(100.0D, 64.0D, 110.0D));

    private LawfulHits lawful = LawfulHits.NONE;
    private FirstExchangeObserver firstExchanges = FirstExchangeObserver.NONE;
    private final ProjectileShots projectiles = new ProjectileShots(pipeline, () -> true);

    private ShotIntentTicker ticker(boolean missesEnabled, Predicate<UUID> recordableWorld) {
        return new ShotIntentTicker(fights, firstExchanges, pipeline, projectiles, server,
                () -> config(!missesEnabled), recordableWorld, tick::get, lawful, new PlayerLives(), Loggers.quiet("ShotIntentTickerTest"));
    }

    @Test
    @DisplayName("a shot past Bob, judged against where Bob stood, opens a fight with Bob next tick")
    void aShotPastSomebodyOpensAFight() {
        ShotIntentTicker ticker = ticker(true, _ -> true);

        ticker.run();                                   // publishes where Bob stands
        pipeline.submit(shotDownRange(tick.incrementAndGet()));
        ticker.run();                                   // drains the result and records it

        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE)).hasSize(1);
        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE).iterator().next().involvedPlayers()).contains(Players.BOB);
    }

    @Test
    @DisplayName("a magazine at the same person records one miss, not one per round")
    void aSecondMissAtTheSamePersonIsCoalesced() {
        ShotIntentTicker ticker = ticker(true, _ -> true);
        ticker.run();

        for (int round = 0; round < 3; round++) {
            pipeline.submit(shotDownRange(tick.addAndGet(5L)));
            ticker.run();
        }

        int attacks = fights.getFightsByAttacker(Players.ALICE).iterator().next().attacks().size();
        Assertions.assertThat(attacks).as("three rounds inside the coalesce window").isEqualTo(1);

        pipeline.submit(shotDownRange(tick.addAndGet(ShotIntentTicker.PAIR_COALESCE_TICKS)));
        ticker.run();
        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE).iterator().next().attacks().size())
                .as("and one more once the window has passed").isEqualTo(2);
    }

    @Test
    void aWorldThatNeverOpensACaseRecordsNothing() {
        ShotIntentTicker ticker = ticker(true, _ -> false);
        ticker.run();
        pipeline.submit(shotDownRange(tick.incrementAndGet()));
        ticker.run();

        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE)).isEmpty();
    }

    @Test
    void theMissesSwitchTurnsRecordingOff() {
        ShotIntentTicker ticker = ticker(false, _ -> true);
        ticker.run();
        pipeline.submit(shotDownRange(tick.incrementAndGet()));
        ticker.run();

        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE)).isEmpty();
    }

    @Test
    @DisplayName("an arrow that goes past Bob and then hits somebody behind him was not shot at Bob")
    void anArrowThatHitsSomebodyElseIsNoMiss() {
        ShotIntentTicker ticker = ticker(true, _ -> true);
        ticker.run();
        Arrow arrow = aliceLooses();
        flyPastBob(arrow, ticker);

        projectiles.landed(arrow, Optional.of(carl()), tick.incrementAndGet());
        runTicks(ticker, 10);

        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE)).isEmpty();
    }

    @Test
    @DisplayName("nor is one of a crossbow's three arrows, when another of them has hit somebody")
    void aMultishotThatHitsSomebodyElseIsNoMiss() {
        ShotIntentTicker ticker = ticker(true, _ -> true);
        ticker.run();
        Arrow wide = aliceLooses();
        Arrow onTarget = aliceLooses();
        projectiles.landed(onTarget, Optional.of(carl()), tick.get());
        flyPastBob(wide, ticker);

        projectiles.landed(wide, Optional.empty(), tick.incrementAndGet());
        runTicks(ticker, 10);

        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE)).isEmpty();
    }

    @Test
    @DisplayName("an arrow that goes past Bob and into the ground is a miss at him")
    void anArrowThatHitsNobodyIsAMiss() {
        ShotIntentTicker ticker = ticker(true, _ -> true);
        ticker.run();
        Arrow arrow = aliceLooses();
        flyPastBob(arrow, ticker);

        projectiles.landed(arrow, Optional.empty(), tick.incrementAndGet());
        runTicks(ticker, 1);

        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE)).hasSize(1);
    }

    @Test
    @DisplayName("an arrow still flying long after it passed Bob is a miss at him without waiting for it to land")
    void anArrowStillFlyingIsAMiss() {
        ShotIntentTicker ticker = ticker(true, _ -> true);
        ticker.run();
        flyPastBob(aliceLooses(), ticker);

        runTicks(ticker, 10);

        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE)).hasSize(1);
    }

    @Test
    @DisplayName("an arrow that goes past Bob and into a cow is still a miss at him")
    void aMobBehindHimExcusesNothing() {
        ShotIntentTicker ticker = ticker(true, _ -> true);
        ticker.run();
        Arrow arrow = aliceLooses();
        flyPastBob(arrow, ticker);

        projectiles.landed(arrow, Optional.of(Mockito.mock(Cow.class)), tick.incrementAndGet());
        runTicks(ticker, 10);

        Assertions.assertThat(attacksByAlice()).hasSize(1);
    }

    @Test
    @DisplayName("Bob shoots back while Alice's arrow still flies: her miss is recorded first")
    void aMissIsRecordedBeforeTheBlowThatAnswersIt() {
        ShotIntentTicker ticker = ticker(true, _ -> true);
        ticker.run();
        flyPastBob(aliceLooses(), ticker);
        Assertions.assertThat(attacksByAlice()).as("waiting to see where the arrow goes").isEmpty();

        ticker.beforeHit(Players.BOB, Players.ALICE);

        Assertions.assertThat(attacksByAlice()).hasSize(1);
        runTicks(ticker, 10);
        Assertions.assertThat(attacksByAlice()).as("once only").hasSize(1);
    }

    @Test
    @DisplayName("a blow between two others does not hurry it")
    void aBlowBetweenOthersLeavesItWaiting() {
        ShotIntentTicker ticker = ticker(true, _ -> true);
        ticker.run();
        flyPastBob(aliceLooses(), ticker);

        ticker.beforeHit(Players.CARL, Players.ALICE);
        ticker.beforeHit(Players.ALICE, Players.BOB);

        Assertions.assertThat(attacksByAlice()).isEmpty();
    }

    @Test
    @DisplayName("Bob's shot past Alice, settled at once, is recorded behind hers past him that still waits")
    void twoMissesKeepTheirOrder() {
        Player bob = bobStandingAt(100.0D, 64.0D, 110.0D);
        Player alice = Mockito.mock(Player.class);
        Mockito.when(alice.getUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(alice.getWorld()).thenReturn(world);
        Mockito.when(alice.getLocation()).thenReturn(new Location(world, 100.0D, 64.0D, 100.0D));
        Mockito.doReturn(List.of(alice, bob)).when(server).getOnlinePlayers();
        ShotIntentTicker ticker = ticker(true, _ -> true);
        ticker.run();
        flyPastBob(aliceLooses(), ticker);

        pipeline.submit(new ShotSegment(Players.BOB, Players.OVERWORLD, 100.0D, 65.6D, 110.0D, 100.0D, 65.6D, 80.0D, tick.incrementAndGet()));
        ticker.run();

        Assertions.assertThat(attacksByAlice()).extracting(attack -> attack.answeringAttacker().orElseThrow())
                .containsExactly(Players.ALICE, Players.BOB);
    }

    @Test
    @DisplayName("a shot fired inside a duel stays the duel's, though the duel ends while the miss waits")
    void lawfulnessIsSettledAsItPasses() {
        Lawfulness[] now = {Lawfulness.DUEL};
        lawful = (_, _, _, _) -> now[0];
        try (MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class)) {
                bukkit.when(() -> Bukkit.getWorld(Players.OVERWORLD)).thenReturn(world);
            ShotIntentTicker ticker = ticker(true, _ -> true);
            ticker.run();
            flyPastBob(aliceLooses(), ticker);
            runTicks(ticker, 1);
            now[0] = Lawfulness.CRIME;
            runTicks(ticker, 10);
        }

        Assertions.assertThat(attacksByAlice()).singleElement()
                .satisfies(miss -> Assertions.assertThat(miss.lawfulness()).isEqualTo(Lawfulness.DUEL));
    }

    @Test
    @DisplayName("a miss that fails as it is recorded costs itself: it is not tried again, and later shots are judged")
    void aFailureCostsOneMiss() {
        int[] asked = {0};
        firstExchanges = (_, _) -> {
            asked[0]++;
            throw new IllegalStateException("the notice failed");
        };
        ShotIntentTicker ticker = ticker(true, _ -> true);
        ticker.run();
        pipeline.submit(shotDownRange(tick.incrementAndGet()));

        Assertions.assertThatCode(() -> runTicks(ticker, 30)).doesNotThrowAnyException();
        Assertions.assertThat(asked[0]).isEqualTo(1);

        int before = attacksByAlice().size();
        pipeline.submit(shotDownRange(tick.incrementAndGet()));
        ticker.run();
        Assertions.assertThat(attacksByAlice()).hasSize(before + 1);
    }

    private List<AttackDto> attacksByAlice() {
        return fights.getFightsByAttacker(Players.ALICE).stream().flatMap(fight -> fight.attacks().stream()).toList();
    }

    private static Player carl() {
        Player carl = Mockito.mock(Player.class);
        Mockito.when(carl.getUniqueId()).thenReturn(Players.CARL);
        return carl;
    }

    private void runTicks(ShotIntentTicker ticker, int ticks) {
        for (int i = 0; i < ticks; i++) {
            tick.incrementAndGet();
            ticker.run();
        }
    }

    /** An arrow Alice looses down range, ten blocks short of Bob. */
    private Arrow aliceLooses() {
        Arrow arrow = Mockito.mock(Arrow.class);
        Location origin = new Location(world, 100.0D, 65.6D, 100.0D);
        Mockito.when(arrow.getUniqueId()).thenReturn(UUID.randomUUID());
        Mockito.when(arrow.isValid()).thenReturn(true);
        Mockito.when(arrow.getLocation()).thenReturn(origin);
        projectiles.launched(arrow, new ProjectileShots.ShotMeta(Optional.of(Players.ALICE), Optional.of(Players.ALICE),
                new byte[] {1}, new byte[0], LocationDto.of(origin), 0.0F, 0.0F, tick.get()));
        return arrow;
    }

    private void flyPastBob(Arrow arrow, ShotIntentTicker ticker) {
        Location beyond = new Location(world, 100.0D, 65.6D, 115.0D);
        Mockito.when(arrow.getLocation()).thenReturn(beyond);
        runTicks(ticker, 1);
    }

    private static World world() {
        World world = Mockito.mock(World.class);
        Mockito.when(world.getUID()).thenReturn(Players.OVERWORLD);
        return world;
    }

    private static ShotSegment shotDownRange(long at) {
        return new ShotSegment(Players.ALICE, Players.OVERWORLD, 100.0D, 65.6D, 100.0D, 100.0D, 65.6D, 140.0D, at, true,
                new ShotDetails(new byte[] {1}, new byte[0], 0.0F, 0.0F, OptionalLong.of(0L)));
    }

    private Player bobStandingAt(double x, double y, double z) {
        Player bob = Mockito.mock(Player.class);
        Mockito.when(bob.getUniqueId()).thenReturn(Players.BOB);
        Mockito.when(bob.getWorld()).thenReturn(world);
        Mockito.when(bob.getLocation()).thenReturn(new Location(world, x, y, z));
        return bob;
    }

    private static Server serverWith(Player... players) {
        Server server = Mockito.mock(Server.class);
        Mockito.doReturn(List.of(players)).when(server).getOnlinePlayers();
        return server;
    }

    private static InvestigationLifecycleSettings config(boolean disableMisses) {
        return new InvestigationLifecycleSettings(30, 2, 1, 1, "%case%", 15, 10, 0.0D, 30, 30, 0.8D, disableMisses, 100,
                1.5D, 1.0D, 10, 64, 1024, 32.0D, true, 10, 5, 1.0D, 10, true);
    }
}
