package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.FightManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotDetails;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotIntentPipeline;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotIntentRule;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotSegment;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.OVERWORLD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
        return new ShotIntentTicker(fights, FirstExchangeObserver.NONE, pipeline, new ProjectileShotListener(pipeline, tick::get), server,
                () -> config(!missesEnabled), recordableWorld, tick::get);
    }

    @Test
    @DisplayName("a shot past Bob, judged against where Bob stood, opens a fight with Bob next tick")
    void aShotPastSomebodyOpensAFight() {
        ShotIntentTicker ticker = ticker(true, _ -> true);

        ticker.run();                                   // publishes where Bob stands
        pipeline.submit(shotDownRange(tick.incrementAndGet()));
        ticker.run();                                   // drains the result and records it

        assertThat(fights.getFightsByAttacker(ALICE)).hasSize(1);
        assertThat(fights.getFightsByAttacker(ALICE).iterator().next().getInvolvedPlayers()).contains(BOB);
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

        int attacks = fights.getFightsByAttacker(ALICE).iterator().next().getAttacks().size();
        assertThat(attacks).as("three rounds inside the coalesce window").isEqualTo(1);

        pipeline.submit(shotDownRange(tick.addAndGet(ShotIntentTicker.PAIR_COALESCE_TICKS)));
        ticker.run();
        assertThat(fights.getFightsByAttacker(ALICE).iterator().next().getAttacks().size())
                .as("and one more once the window has passed").isEqualTo(2);
    }

    @Test
    void aWorldThatNeverOpensACaseRecordsNothing() {
        ShotIntentTicker ticker = ticker(true, _ -> false);
        ticker.run();
        pipeline.submit(shotDownRange(tick.incrementAndGet()));
        ticker.run();

        assertThat(fights.getFightsByAttacker(ALICE)).isEmpty();
    }

    @Test
    void theMissesSwitchTurnsRecordingOff() {
        ShotIntentTicker ticker = ticker(false, _ -> true);
        ticker.run();
        pipeline.submit(shotDownRange(tick.incrementAndGet()));
        ticker.run();

        assertThat(fights.getFightsByAttacker(ALICE)).isEmpty();
    }

    private static ShotSegment shotDownRange(long at) {
        return new ShotSegment(ALICE, OVERWORLD, 100.0D, 65.6D, 100.0D, 100.0D, 65.6D, 140.0D, at, true,
                new ShotDetails(new byte[] {1}, new byte[0], 0.0F, 0.0F));
    }

    private static Player bobStandingAt(double x, double y, double z) {
        World world = mock(World.class);
        when(world.getUID()).thenReturn(OVERWORLD);
        Player bob = mock(Player.class);
        when(bob.getUniqueId()).thenReturn(BOB);
        when(bob.getWorld()).thenReturn(world);
        when(bob.getLocation()).thenReturn(new Location(world, x, y, z));
        return bob;
    }

    private static Server serverWith(Player... players) {
        Server server = mock(Server.class);
        doReturn(List.of(players)).when(server).getOnlinePlayers();
        return server;
    }

    private static InvestigationLifecycleConfig config(boolean disableMisses) {
        return new InvestigationLifecycleConfig(30, 2, 1, 1, "%case%", 15, 10, 0.0D, 30, 30, 0.8D, disableMisses, 100,
                1.5D, 1.0D, 10, 64, 1024, 32.0D, true, 5, 1.0D, 10);
    }
}
