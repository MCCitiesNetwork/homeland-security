package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotDetails;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotSegment;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.OptionalLong;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


/**
 * The main thread's one task a tick: snapshot who is where, hand the worker's findings to the
 * fight, and never record the same pair twice in a breath.
 */
class ShotIntentTickerTest {

    private final FightManagerImp fights = new FightManagerImp();
    // Cooldown off: these tests are about what the ticker does with results, not what the worker drops.
    private final ShotIntentPipeline pipeline = new ShotIntentPipeline(() -> ShotIntentRule.DEFAULT.unbudgeted(), Runnable::run);
    private final AtomicLong tick = new AtomicLong(100L);
    private final Server server = serverWith(bobStandingAt(100.0D, 64.0D, 110.0D));

    private ShotIntentTicker ticker(boolean missesEnabled, Predicate<UUID> recordableWorld) {
        return new ShotIntentTicker(fights, FirstExchangeObserver.NONE, pipeline, new ProjectileShots(pipeline, () -> true), server,
                () -> config(!missesEnabled), recordableWorld, tick::get, LawfulHits.NONE, new PlayerLives());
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

    private static ShotSegment shotDownRange(long at) {
        return new ShotSegment(Players.ALICE, Players.OVERWORLD, 100.0D, 65.6D, 100.0D, 100.0D, 65.6D, 140.0D, at, true,
                new ShotDetails(new byte[] {1}, new byte[0], 0.0F, 0.0F, OptionalLong.of(0L)));
    }

    private static Player bobStandingAt(double x, double y, double z) {
        World world = Mockito.mock(World.class);
        Mockito.when(world.getUID()).thenReturn(Players.OVERWORLD);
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
