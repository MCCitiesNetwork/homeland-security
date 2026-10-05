package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight;

import com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import net.democracycraft.homelandSecurity.api.data.damage.AnonymousAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import net.democracycraft.homelandSecurity.api.data.damage.HazardAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.FightManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.AttributionRule;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAttribution;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.HazardBlame;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotIntentPipeline;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent.ShotIntentRule;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.WindCharge;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static net.democracycraft.homelandSecurity.fixtures.Players.OVERWORLD;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The two listeners together, fed the events a launch produces, read back as the fight they leave.
 * <p>
 * {@code HazardBlameTest} is the rule. This is that the events reach it: that a pull is written at
 * all, that the landing is written against the fisher, and that a blast of TNT is not mistaken for
 * a wind charge.
 */
class HazardRecordingTest {

    private static final byte[] WIND_CHARGE = {21, 22, 23};

    private final World world = world();
    private final Player alice = player(ALICE, 10.0D, 64.0D, 10.0D);
    private final Player bob = player(BOB, 14.0D, 64.0D, 10.0D);
    private final Player carl = player(CARL, 12.0D, 64.0D, 12.0D);
    private final Server server = server(alice, bob, carl);

    private final FightManagerImp fights = new FightManagerImp();
    private final HazardBlame blame = new HazardBlame();
    private final AtomicLong tick = new AtomicLong(1_000L);
    private final AtomicReference<InvestigationLifecycleConfig> config = new AtomicReference<>(config(5));

    private final DamageRecordListener recorder = new DamageRecordListener(
            fights,
            FirstExchangeObserver.NONE,
            new ProjectileShotListener(new ShotIntentPipeline(() -> ShotIntentRule.DEFAULT.unbudgeted(), Runnable::run), tick::get),
            new PendingWeaponHits(),
            tick::get,
            blame,
            HazardRecordingTest::hazardOf,
            config::get);
    private final HazardBlameListener listener = new HazardBlameListener(
            server, blame, recorder, config::get, tick::get, () -> WIND_CHARGE.clone(), HazardRecordingTest::hazardOf);

    @Test
    @DisplayName("fished into the air and killed by the landing: the fight names the fisher")
    void aLaunchThenTheLandingNamesTheFisher() {
        listener.onFish(pull(alice, bob));
        leavesTheGround(bob);
        tick.addAndGet(50L);
        EntityDamageEvent landing = hazard(bob, "fall", 18.0D);
        recorder.onEntityDamage(landing);
        listener.onHazardDamage(landing);

        List<AttackDto> attacks = attacksOnBob();
        assertThat(attacks).hasSize(2);
        assertThat(attacks.get(0))
                .as("the pull: written, dealt nothing, filed as not having hit")
                .isInstanceOf(ProjectileAttackDto.class);
        assertThat(attacks.get(0).wasHit()).isFalse();
        assertThat(attacks.get(0).getDamage()).isZero();
        assertThat(attacks.get(1)).isInstanceOf(HazardAttackDto.class);
        HazardAttackDto fall = (HazardAttackDto) attacks.get(1);
        assertThat(fall.getAttackerUniqueIdentifier()).isEqualTo(ALICE);
        assertThat(fall.getHazard()).isEqualTo(Hazard.FALL);
        assertThat(fall.getDamage()).isEqualTo(18.0D);

        verify(bob).setKiller(alice);
        assertThat(CaseAttribution.resolvePerpetratorIds(attacks, BOB, AttributionRule.DEFAULT))
                .as("nothing is lethal until the death stamps it")
                .isEmpty();
    }

    @Test
    @DisplayName("a fall nobody caused is still nobody's, and credits nobody")
    void aFallNobodyCausedIsAnonymous() {
        EntityDamageEvent landing = hazard(bob, "fall", 6.0D);
        recorder.onEntityDamage(landing);
        listener.onHazardDamage(landing);

        assertThat(attacksOnBob()).singleElement().isInstanceOf(AnonymousAttackDto.class);
        verify(bob, never()).setKiller(any());
    }

    @Test
    @DisplayName("punched off a ledge: the landing is the puncher's, with what they hit them with")
    void aPunchThenTheLandingNamesThePuncher() {
        recorder.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        leavesTheGround(bob);
        tick.addAndGet(30L);
        recorder.onEntityDamage(hazard(bob, "fall", 12.0D));

        List<AttackDto> attacks = attacksOnBob();
        assertThat(attacks.get(0)).isInstanceOf(WeaponAttackDto.class);
        assertThat(attacks.get(1)).isInstanceOf(HazardAttackDto.class);
        assertThat(((HazardAttackDto) attacks.get(1)).getAttackerUniqueIdentifier()).isEqualTo(ALICE);
    }

    @Test
    @DisplayName("a snowball deals nothing and still puts somebody off a ledge")
    void aSnowballIsAHitThatDealtNothing() {
        recorder.onEntityDamageByEntity(thrown(Snowball.class, alice, bob, 0.0D));
        leavesTheGround(bob);
        tick.addAndGet(30L);
        recorder.onEntityDamage(hazard(bob, "lava", 4.0D));

        List<AttackDto> attacks = attacksOnBob();
        assertThat(attacks.get(0)).isInstanceOf(ProjectileAttackDto.class);
        assertThat(attacks.get(0).wasHit()).as("not a share of the damage, and never the killing blow").isFalse();
        assertThat(((HazardAttackDto) attacks.get(1)).getAttackerUniqueIdentifier()).isEqualTo(ALICE);
        assertThat(((HazardAttackDto) attacks.get(1)).getHazard()).isEqualTo(Hazard.LAVA);
    }

    @Test
    @DisplayName("a wind charge thrown at somebody's feet is the thrower's doing")
    void aWindChargeBlastIsTheThrowers() {
        listener.onProjectileHit(burst(alice));
        listener.onKnockback(blast(alice, bob, new Vector(0.0D, 1.2D, 0.0D)));
        leavesTheGround(bob);
        tick.addAndGet(40L);
        recorder.onEntityDamage(hazard(bob, "fall", 9.0D));

        List<AttackDto> attacks = attacksOnBob();
        assertThat(((ProjectileAttackDto) attacks.get(0)).getWeaponBytes()).isEqualTo(WIND_CHARGE);
        assertThat(((HazardAttackDto) attacks.get(1)).getAttackerUniqueIdentifier()).isEqualTo(ALICE);
        assertThat(((HazardAttackDto) attacks.get(1)).getCauseBytes()).isEqualTo(WIND_CHARGE);
    }

    @Test
    @DisplayName("a blast with no wind charge behind it is TNT, and not this rule's business")
    void aBlastWithoutAWindChargeIsIgnored() {
        listener.onKnockback(blast(alice, bob, new Vector(0.0D, 1.2D, 0.0D)));

        assertThat(fights.getFights()).isEmpty();
        assertThat(blame.followed()).isEmpty();
    }

    @Test
    @DisplayName("a wind charge that burst on an earlier tick does not claim a later blast")
    void anOldBurstClaimsNothing() {
        listener.onProjectileHit(burst(alice));
        tick.incrementAndGet();
        listener.run();

        listener.onKnockback(blast(alice, bob, new Vector(0.0D, 1.2D, 0.0D)));

        assertThat(fights.getFights()).isEmpty();
    }

    @Test
    @DisplayName("a blast that moved nobody, on a server with explosion knockback off, is nothing")
    void aBlastThatMovedNobodyIsNothing() {
        listener.onProjectileHit(burst(alice));
        listener.onKnockback(blast(alice, bob, new Vector(0.0D, 0.0D, 0.0D)));

        assertThat(fights.getFights()).isEmpty();
    }

    @Test
    @DisplayName("launching yourself with your own wind charge, just after being hit, is your own fall")
    void launchingYourselfWipesTheSlate() {
        recorder.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        listener.onProjectileHit(burst(bob));
        listener.onKnockback(blast(bob, bob, new Vector(0.0D, 1.2D, 0.0D)));
        tick.addAndGet(10L);
        recorder.onEntityDamage(hazard(bob, "fall", 12.0D));

        assertThat(attacksOnBob().get(1)).isInstanceOf(AnonymousAttackDto.class);
    }

    @Test
    @DisplayName("throwing an ender pearl is moving yourself")
    void anEnderPearlWipesTheSlate() {
        listener.onFish(pull(alice, bob));
        leavesTheGround(bob);
        PlayerTeleportEvent pearl = mock(PlayerTeleportEvent.class);
        when(pearl.getPlayer()).thenReturn(bob);
        when(pearl.getCause()).thenReturn(PlayerTeleportEvent.TeleportCause.ENDER_PEARL);
        listener.onTeleport(pearl);
        recorder.onEntityDamage(hazard(bob, "fall", 12.0D));

        assertThat(attacksOnBob().get(1)).isInstanceOf(AnonymousAttackDto.class);
    }

    @Test
    @DisplayName("the damage of landing an ender pearl is not a fall")
    void landingAnEnderPearlIsNotAHazard() {
        recorder.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        recorder.onEntityDamage(hazard(bob, "ender_pearl", 5.0D));

        assertThat(attacksOnBob().get(1)).isInstanceOf(AnonymousAttackDto.class);
    }

    @Test
    @DisplayName("a creature's hit is written nowhere, and still wipes the slate")
    void aCreaturesHitWipesTheSlate() {
        recorder.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        Zombie zombie = mock(Zombie.class);
        EntityDamageByEntityEvent bite = mock(EntityDamageByEntityEvent.class);
        when(bite.getEntity()).thenReturn(bob);
        when(bite.getDamager()).thenReturn(zombie);
        when(bite.getFinalDamage()).thenReturn(3.0D);
        recorder.onEntityDamageByEntity(bite);
        recorder.onEntityDamage(hazard(bob, "lava", 4.0D));

        List<AttackDto> attacks = attacksOnBob();
        assertThat(attacks).hasSize(2);
        assertThat(attacks.get(1)).isInstanceOf(AnonymousAttackDto.class);
    }

    @Test
    @DisplayName("tapped in the air: the landing stays with whoever launched them")
    void aTapInTheAirDoesNotTakeTheLanding() {
        listener.onFish(pull(alice, bob));
        leavesTheGround(bob);
        tick.addAndGet(10L);
        recorder.onEntityDamageByEntity(hit(carl, bob, 1.0D));
        tick.addAndGet(30L);
        recorder.onEntityDamage(hazard(bob, "fall", 18.0D));

        List<AttackDto> attacks = attacksOnBob();
        assertThat(attacks).hasSize(3);
        assertThat(((WeaponAttackDto) attacks.get(1)).getAttackerUniqueIdentifier()).isEqualTo(CARL);
        assertThat(((HazardAttackDto) attacks.get(2)).getAttackerUniqueIdentifier()).isEqualTo(ALICE);
    }

    @Test
    @DisplayName("hazard damage something cancelled credits nobody")
    void cancelledHazardDamageIsNothing() {
        listener.onFish(pull(alice, bob));
        leavesTheGround(bob);
        EntityDamageEvent landing = hazard(bob, "fall", 18.0D);
        when(landing.isCancelled()).thenReturn(true);
        recorder.onEntityDamage(landing);

        assertThat(attacksOnBob()).hasSize(1);
        assertThat(blame.chargedOn(BOB, Hazard.FALL, tick.get())).isEmpty();
    }

    @Test
    @DisplayName("with the rule switched off nothing new is written")
    void switchedOffItRecordsWhatItAlwaysDid() {
        config.set(config(0));

        listener.onFish(pull(alice, bob));
        recorder.onEntityDamageByEntity(thrown(Snowball.class, alice, bob, 0.0D));
        assertThat(fights.getFights()).as("no pull, no snowball").isEmpty();

        recorder.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        recorder.onEntityDamage(hazard(bob, "lava", 4.0D));
        assertThat(attacksOnBob().get(1)).isInstanceOf(AnonymousAttackDto.class);
    }

    @Test
    @DisplayName("somebody who has died or left is no longer followed")
    void theDeadAreNotFollowed() {
        listener.onFish(pull(alice, bob));
        when(bob.isDead()).thenReturn(true);

        listener.run();

        assertThat(blame.followed()).isEmpty();
    }

    /** One tick passes with them in the air, as the tick task would see it. */
    private void leavesTheGround(Player player) {
        when(((LivingEntity) player).isOnGround()).thenReturn(false);
        tick.addAndGet(3L);
        listener.run();
    }

    private List<AttackDto> attacksOnBob() {
        FightDto fight = fights.getFightsByVictim(BOB).iterator().next();
        return CaseAttribution.attacksInvolving(fight, BOB);
    }

    private static PlayerFishEvent pull(Player fisher, Player caught) {
        PlayerFishEvent event = mock(PlayerFishEvent.class);
        when(event.getState()).thenReturn(PlayerFishEvent.State.CAUGHT_ENTITY);
        when(event.getPlayer()).thenReturn(fisher);
        when(event.getCaught()).thenReturn(caught);
        when(event.getHand()).thenReturn(EquipmentSlot.HAND);
        return event;
    }

    private static EntityDamageByEntityEvent hit(Player attacker, Player victim, double damage) {
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getEntity()).thenReturn(victim);
        when(event.getDamager()).thenReturn(attacker);
        when(event.getFinalDamage()).thenReturn(damage);
        return event;
    }

    private <T extends org.bukkit.entity.Projectile> EntityDamageByEntityEvent thrown(
            Class<T> kind, Player thrower, Player victim, double damage) {
        T projectile = mock(kind);
        when(projectile.getUniqueId()).thenReturn(UUID.randomUUID());
        when(projectile.getShooter()).thenReturn(thrower);
        when(projectile.getLocation()).thenReturn(new Location(world, 12.0D, 65.0D, 10.0D));
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getEntity()).thenReturn(victim);
        when(event.getDamager()).thenReturn(projectile);
        when(event.getFinalDamage()).thenReturn(damage);
        return event;
    }

    /**
     * Damage of a Minecraft damage type. The type itself cannot be built or mocked without a
     * server - its constants read the registry as the class loads - so the source carries the key
     * as its description and {@link #hazardOf} reads it the way {@code Hazards.of} reads the type.
     */
    private static EntityDamageEvent hazard(Player victim, String damageType, double damage) {
        DamageSource source = mock(DamageSource.class);
        when(source.toString()).thenReturn(damageType);
        EntityDamageEvent event = mock(EntityDamageEvent.class);
        when(event.getEntity()).thenReturn(victim);
        when(event.getDamageSource()).thenReturn(source);
        when(event.getFinalDamage()).thenReturn(damage);
        return event;
    }

    private static Hazard hazardOf(DamageSource source) {
        return Hazard.ofDamageType(source.toString());
    }

    private static ProjectileHitEvent burst(Player thrower) {
        WindCharge windCharge = mock(WindCharge.class);
        when(windCharge.getShooter()).thenReturn(thrower);
        ProjectileHitEvent event = mock(ProjectileHitEvent.class);
        when(event.getEntity()).thenReturn(windCharge);
        return event;
    }

    private static EntityKnockbackByEntityEvent blast(Player thrower, Player victim, Vector knockback) {
        EntityKnockbackByEntityEvent event = mock(EntityKnockbackByEntityEvent.class);
        when(event.getCause()).thenReturn(EntityKnockbackEvent.Cause.EXPLOSION);
        when(event.getHitBy()).thenReturn(thrower);
        when(event.getEntity()).thenReturn(victim);
        when(event.getKnockback()).thenReturn(knockback);
        return event;
    }

    private static World world() {
        World world = mock(World.class);
        when(world.getUID()).thenReturn(OVERWORLD);
        return world;
    }

    private Player player(UUID id, double x, double y, double z) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(id);
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenReturn(new Location(world, x, y, z, 90.0F, -15.0F));
        when(player.getInventory()).thenReturn(mock(PlayerInventory.class));
        when(((LivingEntity) player).isOnGround()).thenReturn(true);
        return player;
    }

    private Server server(Player... players) {
        Server server = mock(Server.class);
        for (Player player : players) {
            UUID id = player.getUniqueId();
            when(server.getPlayer(id)).thenReturn(player);
            when(server.getEntity(id)).thenReturn(player);
            when(world.getEntity(id)).thenReturn(player);
        }
        return server;
    }

    private static InvestigationLifecycleConfig config(int hazardWindowSeconds) {
        return new InvestigationLifecycleConfig(30, 2, 1, 1, "%case%", 15, 10, 0.0D, 30, 30, 0.8D, false, 100,
                1.5D, 1.0D, 10, 64, 1024, 32.0D, false, hazardWindowSeconds, 1.0D, 10);
    }
}
