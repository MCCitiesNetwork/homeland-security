package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.firearms;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FirstExchangeObserver;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.LawfulHits;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.PendingWeaponHits;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.PlayerLives;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.ProjectileShots;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.ShotIntentTicker;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentRule;
import me.deecaad.weaponmechanics.weapon.projectile.weaponprojectile.WeaponProjectile;
import me.deecaad.weaponmechanics.weapon.weaponevents.ProjectileEndEvent;
import me.deecaad.weaponmechanics.weapon.weaponevents.ProjectileHitEntityEvent;
import me.deecaad.weaponmechanics.weapon.weaponevents.WeaponShootEvent;
import org.assertj.core.api.Assertions;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Cow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A shotgun fires many projectiles at one pull of the trigger. Alice shoots somebody else while Bob
 * stands ten blocks behind them: a pellet that goes past Bob was aimed at him only when the blast hit
 * nobody. Case B62E-4DE8 read such a pellet as Alice opening fire on a bystander.
 */
class ShotgunBlastTest {

    private final FightManagerImp fights = new FightManagerImp();
    private final AtomicLong tick = new AtomicLong(100L);
    private final World world = Mockito.mock(World.class);
    private final Player alice = Mockito.mock(Player.class);
    private final ShotIntentPipeline pipeline = new ShotIntentPipeline(() -> ShotIntentRule.DEFAULT, Runnable::run);
    private final WeaponMechanicsShotListener guns = new WeaponMechanicsShotListener(
            new PendingWeaponHits(() -> true), pipeline, tick::get);
    private final Server server = Mockito.mock(Server.class);
    private final ShotIntentTicker ticker = new ShotIntentTicker(fights, FirstExchangeObserver.NONE, pipeline,
            new ProjectileShots(pipeline, () -> true), server, ShotgunBlastTest::settings, _ -> true, tick::get,
            LawfulHits.NONE, new PlayerLives(), Loggers.quiet("ShotgunBlastTest"));

    @BeforeEach
    void aliceAndBobStandInTheWorld() {
        Mockito.when(world.getUID()).thenReturn(Players.OVERWORLD);
        Mockito.when(alice.getUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(alice.isValid()).thenReturn(true);
        Mockito.when(alice.getEyeLocation()).thenReturn(new Location(world, 0.0D, 65.6D, 0.0D));
        Player bob = Mockito.mock(Player.class);
        Mockito.when(bob.getUniqueId()).thenReturn(Players.BOB);
        Mockito.when(bob.getWorld()).thenReturn(world);
        Mockito.when(bob.getLocation()).thenReturn(new Location(world, 0.0D, 64.0D, 10.0D));
        Mockito.doReturn(List.of(bob)).when(server).getOnlinePlayers();
        ticker.run();
        tick.incrementAndGet();
    }

    @Test
    @DisplayName("a pellet past Bob is no attack on him when another of the same blast has hit somebody")
    void aBlastThatHitSomebodyIsAMissAtNobody() {
        WeaponProjectile wide = fired();
        WeaponProjectile onTarget = fired();
        hit(onTarget);
        ended(onTarget);
        ended(wide);

        runTicks(10);

        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE)).isEmpty();
    }

    @Test
    @DisplayName("nor when the pellet past Bob ended before the one that hit was even fired")
    void aPelletThatEndsInsideTheBlast() {
        ended(fired());
        WeaponProjectile onTarget = fired();
        hit(onTarget);
        ended(onTarget);

        runTicks(10);

        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE)).isEmpty();
    }

    @Test
    @DisplayName("nor when the one that hits lands a few ticks after the pellet past Bob ended")
    void aPelletThatHitsLater() {
        WeaponProjectile onTarget = fired();
        ended(fired());
        runTicks(3);
        hit(onTarget);
        ended(onTarget);

        runTicks(10);

        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE)).isEmpty();
    }

    @Test
    @DisplayName("a blast that hit nobody is still a miss at Bob, recorded on the next tick and once")
    void aBlastThatHitNobodyIsAMiss() {
        WeaponProjectile first = fired();
        WeaponProjectile second = fired();
        ended(first);
        ended(second);

        runTicks(1);

        assertOneMissAtBob();
    }

    @Test
    @DisplayName("a pellet still flying into the sky does not keep the miss at Bob from being recorded")
    void aPelletThatNeverEnds() {
        fired();
        ended(fired());

        runTicks(10);

        assertOneMissAtBob();
    }

    @Test
    @DisplayName("the next pull of the trigger is judged on its own: hitting somebody before excuses nothing")
    void theNextBlastIsJudgedOnItsOwn() {
        WeaponProjectile onTarget = fired();
        hit(onTarget);
        ended(onTarget);
        runTicks(20);

        ended(fired());
        runTicks(1);

        assertOneMissAtBob();
    }

    @Test
    @DisplayName("one pellet in a cow does not excuse the rest, which went past Bob")
    void aPelletInAMobExcusesNothing() {
        WeaponProjectile inTheCow = fired();
        WeaponProjectile wide = fired();
        hit(inTheCow, Mockito.mock(Cow.class));
        ended(inTheCow);
        ended(wide);

        runTicks(10);

        assertOneMissAtBob();
    }

    @Test
    @DisplayName("a pellet that reached Bob himself, whose damage may have been refused, leaves the others as misses at him")
    void aPelletThatReachedBobLeavesTheMiss() {
        WeaponProjectile onBob = fired();
        WeaponProjectile wide = fired();
        hit(onBob, player(Players.BOB));
        ended(onBob);
        ended(wide);

        runTicks(10);

        assertOneMissAtBob();
    }

    private void assertOneMissAtBob() {
        Assertions.assertThat(fights.getFightsByAttacker(Players.ALICE)).singleElement().satisfies(fight ->
                Assertions.assertThat(fight.attacks()).singleElement().satisfies(miss -> {
                    Assertions.assertThat(miss.victimUniqueIdentifier()).isEqualTo(Players.BOB);
                    Assertions.assertThat(miss.wasHit()).isFalse();
                }));
    }

    private void runTicks(int ticks) {
        for (int i = 0; i < ticks; i++) {
            tick.incrementAndGet();
            ticker.run();
        }
    }

    private WeaponProjectile fired() {
        WeaponProjectile pellet = Mockito.mock(WeaponProjectile.class);
        Mockito.when(pellet.getShooter()).thenReturn(alice);
        Mockito.when(pellet.getWorld()).thenReturn(world);
        Mockito.when(pellet.getLocation()).thenReturn(new Vector(0.0D, 65.6D, 0.0D));
        Mockito.when(pellet.getWeaponTitle()).thenReturn("spas12");
        WeaponShootEvent shoot = Mockito.mock(WeaponShootEvent.class);
        Mockito.when(shoot.getProjectile()).thenReturn(pellet);
        guns.onShoot(shoot);
        return pellet;
    }

    private void hit(WeaponProjectile pellet) {
        hit(pellet, player(Players.CARL));
    }

    private static Player player(UUID id) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        return player;
    }

    private void hit(WeaponProjectile pellet, LivingEntity reached) {
        ProjectileHitEntityEvent hit = Mockito.mock(ProjectileHitEntityEvent.class);
        Mockito.when(hit.getProjectile()).thenReturn(pellet);
        Mockito.when(hit.getEntity()).thenReturn(reached);
        guns.onHitEntity(hit);
    }

    private void ended(WeaponProjectile pellet) {
        ProjectileEndEvent end = Mockito.mock(ProjectileEndEvent.class);
        Mockito.when(end.getProjectile()).thenReturn(pellet);
        Mockito.when(end.getLocation()).thenReturn(new Location(world, 0.0D, 65.6D, 40.0D));
        guns.onEnd(end);
    }

    private static InvestigationLifecycleSettings settings() {
        return new InvestigationLifecycleSettings(30, 2, 1, 1, "%case%", 15, 10, 0.0D, 30, 30, 0.8D, false, 100,
                1.5D, 1.0D, 10, 64, 1024, 32.0D, true, 10, 5, 1.0D, 10, true);
    }
}
