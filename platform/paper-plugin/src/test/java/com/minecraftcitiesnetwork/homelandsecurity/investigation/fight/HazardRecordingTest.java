package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent;
import io.papermc.paper.event.entity.EntityKnockbackEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.KillingBlows;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.HazardBlame;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentPipeline;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.intent.ShotIntentRule;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.WindCharge;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.Vector;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard.LastingHarm;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.entity.Witch;
import org.bukkit.projectiles.ProjectileSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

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
    private final Player alice = player(Players.ALICE, 10.0D, 64.0D, 10.0D);
    private final Player bob = player(Players.BOB, 14.0D, 64.0D, 10.0D);
    private final Player carl = player(Players.CARL, 12.0D, 64.0D, 12.0D);
    private final Server server = server(alice, bob, carl);

    private final FightManagerImp fights = new FightManagerImp();
    private final HazardBlame blame = new HazardBlame();
    private final AtomicLong tick = new AtomicLong(1_000L);
    private final AtomicReference<InvestigationLifecycleSettings> config = new AtomicReference<>(config(5));

    private final PendingWeaponHits weaponHits = new PendingWeaponHits(() -> true);

    /** Who is duelling whom, for the hits that are lawful as they land. */
    private final Set<Set<UUID>> lawfulPairs = new HashSet<>();

    /** Each hit the recorder told the duels of, in order. */
    private final List<Judged> judged = new ArrayList<>();

    private record Judged(UUID attacker, UUID victimSide, boolean lawful) {
    }

    /** What a burn or a potion is recorded with, standing in for an item only a server can read. */
    private static final byte[] SWORD = {1, 2, 3};

    private final LawfulHits lawful =
            (victim, victimSide, attacker, where) -> lawfulPairs.contains(Set.of(victimSide, attacker)) ? Lawfulness.DUEL : Lawfulness.CRIME;
    private final LastingHarm lasting = new LastingHarm();

    private final SetOffBlasts setOffBlasts = new SetOffBlasts(tick::get, DamageSource::toString);
    private final PlayerLives lives = new PlayerLives();

    private final ProjectileShots shots =
            new ProjectileShots(new ShotIntentPipeline(() -> ShotIntentRule.DEFAULT.unbudgeted(), Runnable::run), () -> true);
    private final ProjectileShotListener shotListener = new ProjectileShotListener(shots, tick::get);

    private final FightRecorder recorder = new FightRecorder(
            fights,
            FirstExchangeObserver.NONE,
            shots,
            weaponHits,
            tick::get,
            blame,
            HazardRecordingTest::hazardOf,
            config::get,
            lawful,
            (attacker, victimSide, lawful) -> judged.add(new Judged(attacker, victimSide, lawful)),
            lasting,
            source -> LastingHarm.Kind.ofDamageType(source.toString()),
            setOffBlasts::blastOf,
            lives);

    /** Reads each damage event, as the server hands it, and hands its values to the recorder. */
    private final DamageRecordListener damage = new DamageRecordListener(server, recorder);

    /** Which lasting harm the next effect event is, since an effect type cannot be read with no server. */
    private LastingHarm.Kind effectKind;
    private final LastingHarmListener lastingListener = new LastingHarmListener(
            lasting, lawful, tick::get, _ -> SWORD.clone(), _ -> Optional.ofNullable(effectKind));
    private final HazardBlameListener listener = new HazardBlameListener(
            server, blame, recorder, config::get, tick::get, WIND_CHARGE.clone());

    @Test
    @DisplayName("a hit is judged before it is written, so a shot fired first can be written ahead of it")
    void aHitIsJudgedBeforeItIsWritten() {
        List<Integer> writtenWhenJudged = new ArrayList<>();
        FightRecorder heard = new FightRecorder(
                fights, FirstExchangeObserver.NONE, shots, weaponHits, tick::get, blame, HazardRecordingTest::hazardOf, config::get, lawful,
                (_, _, _) -> writtenWhenJudged.add(fights.fights().size()),
                lasting, source -> LastingHarm.Kind.ofDamageType(source.toString()), setOffBlasts::blastOf, lives);

        new DamageRecordListener(server, heard).onEntityDamageByEntity(hit(alice, bob, 4.0D));

        Assertions.assertThat(writtenWhenJudged).containsExactly(0);
        Assertions.assertThat(attacksOnBob()).hasSize(1);
    }

    @Test
    @DisplayName("fished into the air and killed by the landing: the fight names the fisher")
    void aLaunchThenTheLandingNamesTheFisher() {
        listener.onFish(pull(alice, bob));
        leavesTheGround(bob);
        tick.addAndGet(50L);
        EntityDamageEvent landing = hazard(bob, "fall", 18.0D);
        damage.onEntityDamage(landing);

        List<AttackDto> attacks = attacksOnBob();
        Assertions.assertThat(attacks).hasSize(2);
        Assertions.assertThat(attacks.get(0))
                .as("the pull: written, dealt nothing, filed as not having hit")
                .isInstanceOf(ProjectileAttackDto.class);
        Assertions.assertThat(attacks.get(0).wasHit()).isFalse();
        Assertions.assertThat(attacks.get(0).damage()).isZero();
        Assertions.assertThat(attacks.get(1)).isInstanceOf(HazardAttackDto.class);
        HazardAttackDto fall = (HazardAttackDto) attacks.get(1);
        Assertions.assertThat(fall.attackerUniqueIdentifier()).isEqualTo(Players.ALICE);
        Assertions.assertThat(fall.hazard()).isEqualTo(Hazard.FALL);
        Assertions.assertThat(fall.damage()).isEqualTo(18.0D);

        Mockito.verify(bob).setKiller(alice);
        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(attacks, Players.BOB, AttributionRule.DEFAULT))
                .as("nothing is lethal until the death stamps it")
                .isEmpty();
    }

    @Test
    @DisplayName("the recorder says who it charged harm to: the puncher for the landing, nobody for a fall of their own")
    void theRecorderSaysWhoItChargedHarmTo() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        leavesTheGround(bob);
        tick.addAndGet(30L);
        DamageSource landing = hazard(bob, "fall", 12.0D).getDamageSource();
        DamageSource ownFall = hazard(carl, "fall", 6.0D).getDamageSource();

        Assertions.assertThat(recorder.recordHarm(bob, landing, 12.0D)).contains(Players.ALICE);
        Assertions.assertThat(recorder.recordHarm(carl, ownFall, 6.0D)).isEmpty();
        Assertions.assertThat(recorder.recordHarm(carl, ownFall, 0.0D)).as("nothing taken, nothing recorded").isEmpty();
    }

    @Test
    @DisplayName("a fall nobody caused is still nobody's, and credits nobody")
    void aFallNobodyCausedIsAnonymous() {
        EntityDamageEvent landing = hazard(bob, "fall", 6.0D);
        damage.onEntityDamage(landing);

        Assertions.assertThat(attacksOnBob()).singleElement().isInstanceOf(AnonymousAttackDto.class);
        Mockito.verify(bob, Mockito.never()).setKiller(ArgumentMatchers.any());
    }

    @Test
    @DisplayName("a reload that shortens the fight distance routes the next hit by it")
    void aReloadedFightDistanceRoutesTheNextHit() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));

        config.set(configWithFightDistance(10));
        Mockito.when(bob.getLocation()).thenReturn(new Location(world, 34.0D, 64.0D, 10.0D, 90.0F, -15.0F));
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));

        Assertions.assertThat(fights.fights())
                .as("20 blocks from the last hit is inside the old 100 and outside the reloaded 10")
                .hasSize(2);
    }

    @Test
    @DisplayName("a blow is written as the health it took, not as how hard it was")
    void aBlowIsWrittenAsTheHealthItTook() {
        Mockito.when(bob.getHealth()).thenReturn(20.0D);
        damage.onEntityDamageByEntity(hit(alice, bob, 7.0D));
        Mockito.when(bob.getHealth()).thenReturn(3.0D);
        damage.onEntityDamageByEntity(hit(alice, bob, 7.0D));
        Mockito.when(bob.getHealth()).thenReturn(1.0D);
        damage.onEntityDamage(hazard(bob, "fall", 30.0D));

        Assertions.assertThat(attacksOnBob()).extracting(AttackDto::damage).containsExactly(7.0D, 3.0D, 1.0D);
    }

    @Test
    @DisplayName("a swing a shield stopped is written as a swing that did not land, so it can be seen who started it")
    void aSwingThatTookNothingIsWrittenAsOneThatDidNotLand() {
        damage.onEntityDamageByEntity(hit(alice, bob, 0.0D));

        Assertions.assertThat(attacksOnBob()).singleElement().satisfies(swing -> {
            Assertions.assertThat(swing).isInstanceOf(WeaponAttackDto.class);
            Assertions.assertThat(swing.wasHit()).isFalse();
            Assertions.assertThat(swing.damage()).isZero();
            Assertions.assertThat(swing.answeringAttacker()).contains(Players.ALICE);
        });
        Assertions.assertThat(recorder.lastHitOn(Players.BOB)).as("no blow for a death to read").isEmpty();
    }

    @Test
    @DisplayName("a swing a shield stopped moved nobody, so lava they step into a moment later is nobody's")
    void aBlockedSwingIsNoKnock() {
        Mockito.when(bob.isBlocking()).thenReturn(true);
        damage.onEntityDamageByEntity(stopped(hit(alice, bob, 0.0D), 4.0D));
        tick.addAndGet(15L);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        Assertions.assertThat(attacksOnBob().getLast()).isNotInstanceOf(HazardAttackDto.class);
        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).isEmpty();
    }

    @Test
    @DisplayName("a swing a shield stopped does not take over the knock that came before it")
    void aBlockedSwingKeepsTheKnockBeforeIt() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        Mockito.when(bob.isBlocking()).thenReturn(true);
        damage.onEntityDamageByEntity(stopped(hit(carl, bob, 0.0D), 4.0D));
        tick.addAndGet(15L);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).as("Alice's knock, not Carl's blocked swing")
                .contains(Players.ALICE);
    }

    @Test
    @DisplayName("a blow armour soaked still knocked them back, so lava they land in a moment later is the hitter's")
    void aSoakedBlowIsStillAKnock() {
        damage.onEntityDamageByEntity(hit(alice, bob, 0.0D));
        tick.addAndGet(15L);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).contains(Players.ALICE);
    }

    @Test
    @DisplayName("an arrow a shield stopped is no knock: lava they walk into a moment later is their own")
    void aBlockedArrowIsNoKnock() {
        Mockito.when(bob.isBlocking()).thenReturn(true);
        damage.onEntityDamageByEntity(stopped(thrown(Arrow.class, alice, bob, 0.0D), 6.0D));
        tick.addAndGet(15L);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        Assertions.assertThat(attacksOnBob().getLast()).isNotInstanceOf(HazardAttackDto.class);
        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).isEmpty();
    }

    @Test
    @DisplayName("a snowball carries nothing for a shield to stop, so it still knocks somebody holding one up")
    void aSnowballAtAShieldIsStillAKnock() {
        Mockito.when(bob.isBlocking()).thenReturn(true);
        damage.onEntityDamageByEntity(thrown(Snowball.class, alice, bob, 0.0D));
        tick.addAndGet(15L);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).contains(Players.ALICE);
    }

    @Test
    @DisplayName("Thorns is nobody's, and is no swing of what they hold")
    void thornsIsNobodys() {
        EntityDamageByEntityEvent pricked = hit(bob, alice, 2.0D);
        Mockito.when(pricked.getCause()).thenReturn(EntityDamageEvent.DamageCause.THORNS);
        damage.onEntityDamageByEntity(pricked);

        List<AttackDto> onAlice = fights.getFightsByVictim(Players.ALICE).iterator().next().attacks().stream()
                .filter(attack -> attack.victimUniqueIdentifier().equals(Players.ALICE)).toList();
        Assertions.assertThat(onAlice).singleElement().satisfies(attack -> {
            Assertions.assertThat(attack).isNotInstanceOf(AttackerAttackDto.class);
            Assertions.assertThat(CaseAttribution.isThorns(attack)).isTrue();
            Assertions.assertThat(attack.answeringAttacker()).isEmpty();
        });
    }

    @Test
    @DisplayName("Thorns moves nobody the hazard rule hears of: lava after it is still whoever knocked them")
    void thornsKeepsTheKnockBeforeIt() {
        damage.onEntityDamageByEntity(hit(carl, bob, 4.0D));
        EntityDamageByEntityEvent pricked = hit(alice, bob, 2.0D);
        Mockito.when(pricked.getCause()).thenReturn(EntityDamageEvent.DamageCause.THORNS);
        damage.onEntityDamageByEntity(pricked);
        tick.addAndGet(15L);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).as("Carl's knock, not Alice's Thorns")
                .contains(Players.CARL);
    }

    @Test
    @DisplayName("a respawn anchor somebody set off beside a player is that somebody's blast")
    void aRespawnAnchorIsWhoeverSetItOff() {
        setOffBlasts.clicked(Players.ALICE, 14, 64, 11);
        damage.onEntityDamage(blastFrom(bob, new Location(world, 14.5D, 64.5D, 11.5D)));

        Assertions.assertThat(attacksOnBob()).singleElement().satisfies(blast -> {
            Assertions.assertThat(blast.answeringAttacker()).contains(Players.ALICE);
            Assertions.assertThat(CaseAttribution.isExplosion(blast)).isTrue();
        });
    }

    @Test
    @DisplayName("an anchor that blows up a tick after somebody clicked one is nobody's, and so is one nobody clicked")
    void aBlastNobodySetOffThisTickIsNobodys() {
        setOffBlasts.clicked(Players.ALICE, 14, 64, 11);
        tick.incrementAndGet();
        damage.onEntityDamage(blastFrom(bob, new Location(world, 14.5D, 64.5D, 11.5D)));

        Assertions.assertThat(attacksOnBob()).singleElement().isInstanceOf(AnonymousAttackDto.class);
    }

    @Test
    @DisplayName("a blast the server gives no place for is nobody's, even when one player clicked an anchor this tick")
    void aBlastWithNoPlaceIsNobodys() {
        setOffBlasts.clicked(Players.ALICE, 14, 64, 11);
        damage.onEntityDamage(hazard(bob, SetOffBlasts.DAMAGE_TYPE, 12.0D));

        Assertions.assertThat(attacksOnBob()).singleElement().satisfies(blast -> {
            Assertions.assertThat(blast).isInstanceOf(AnonymousAttackDto.class);
            Assertions.assertThat(blast.answeringAttacker()).isEmpty();
        });
    }

    @Test
    @DisplayName("two anchors clicked on one tick: each blast is whoever clicked the block it came from")
    void eachBlastIsItsOwnClickers() {
        setOffBlasts.clicked(Players.ALICE, 14, 64, 11);
        setOffBlasts.clicked(Players.CARL, 90, 64, 90);

        Location carls = new Location(world, 90.5D, 64.5D, 90.5D);
        Assertions.assertThat(setOffBlasts.by(SetOffBlasts.DAMAGE_TYPE, carls)).contains(Players.CARL);
        Assertions.assertThat(setOffBlasts.by(SetOffBlasts.DAMAGE_TYPE, new Location(world, 14.5D, 64.5D, 11.5D))).contains(Players.ALICE);
        Assertions.assertThat(setOffBlasts.by(SetOffBlasts.DAMAGE_TYPE, new Location(world, 40.0D, 64.0D, 40.0D)))
                .as("a blast nobody clicked the block of").isEmpty();
    }

    @Test
    @DisplayName("their own anchor is their own business")
    void theirOwnAnchorIsTheirOwnBusiness() {
        setOffBlasts.clicked(Players.BOB, 14, 64, 11);
        damage.onEntityDamage(blastFrom(bob, new Location(world, 14.5D, 64.5D, 11.5D)));

        Assertions.assertThat(fights.getFightsByVictim(Players.BOB)).isEmpty();
    }

    @Test
    @DisplayName("punched off a ledge: the landing is the puncher's, with what they hit them with")
    void aPunchThenTheLandingNamesThePuncher() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        leavesTheGround(bob);
        tick.addAndGet(30L);
        damage.onEntityDamage(hazard(bob, "fall", 12.0D));

        List<AttackDto> attacks = attacksOnBob();
        Assertions.assertThat(attacks.get(0)).isInstanceOf(WeaponAttackDto.class);
        Assertions.assertThat(attacks.get(1)).isInstanceOf(HazardAttackDto.class);
        Assertions.assertThat(((HazardAttackDto) attacks.get(1)).attackerUniqueIdentifier()).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("a creature's harmless shot is not written: only a participant's shot is")
    void aCreaturesHarmlessShotIsNotWritten() {
        EntityDamageByEntityEvent snowball = thrown(Snowball.class, alice, bob, 0.0D);
        Skeleton skeleton = Mockito.mock(Skeleton.class);
        Mockito.when(skeleton.getUniqueId()).thenReturn(UUID.randomUUID());
        Mockito.when(((Projectile) snowball.getDamager()).getShooter()).thenReturn(skeleton);

        damage.onEntityDamageByEntity(snowball);

        Assertions.assertThat(fights.getFightsByVictim(Players.BOB)).isEmpty();
    }

    @Test
    @DisplayName("a snowball whose thrower left the world before it landed, never tracked, is written with no shooter on it")
    void aHarmlessShotWithNoShooterKnownNamesNoShooter() {
        EntityDamageByEntityEvent snowball = thrown(Snowball.class, alice, bob, 0.0D);
        Mockito.when(world.getEntity(Players.ALICE)).thenReturn(null);

        damage.onEntityDamageByEntity(snowball);

        // Not a shot whose shooter is missing: a shot with none, as a dispenser's is. Who answers
        // for it is still asked of the server, as for any hit.
        Assertions.assertThat(attacksOnBob()).singleElement().satisfies(attack -> {
            Assertions.assertThat(attack).isInstanceOf(AnonymousProjectileAttackDto.class).isNotInstanceOf(AttackerAttackDto.class);
            Assertions.assertThat(attack.wasHit()).isFalse();
            Assertions.assertThat(attack.answeringAttacker()).contains(Players.ALICE);
        });
    }

    @Test
    @DisplayName("an arrow whose archer logged out before it landed is theirs to answer for, and its kill names them")
    void anArcherWhoLoggedOutAnswersForTheirArrow() {
        EntityDamageByEntityEvent shot = thrown(Arrow.class, alice, bob, 6.0D);
        Projectile arrow = (Projectile) shot.getDamager();
        shotListener.onProjectileLaunch(new ProjectileLaunchEvent(arrow));
        // Alice logs out: the server names nobody behind the arrow now, though it keeps her id.
        Mockito.when(arrow.getShooter()).thenReturn(null);
        Mockito.when(arrow.getOwnerUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(world.getEntity(Players.ALICE)).thenReturn(null);

        damage.onEntityDamageByEntity(shot);

        Assertions.assertThat(attacksOnBob()).singleElement().satisfies(attack -> {
            Assertions.assertThat(attack).isInstanceOf(ProjectileAttackDto.class);
            Assertions.assertThat(((ProjectileAttackDto) attack).attackerUniqueIdentifier()).isEqualTo(Players.ALICE);
            Assertions.assertThat(attack.answeringAttacker()).as("from the same source as the shooter").contains(Players.ALICE);
        });
        FightDto fight = fights.getFightsByVictim(Players.BOB).iterator().next();
        KillingBlows.stamp(fight, Players.BOB, AttributionRule.DEFAULT, TimestampDto.now());
        Assertions.assertThat(CaseAttribution.resolvePerpetratorIds(fight, Players.BOB, AttributionRule.DEFAULT))
                .as("the case opens against her")
                .containsExactly(Players.ALICE);
    }

    @Test
    @DisplayName("an arrow Carl deflected is his, as the server says: he shot it and he answers for it")
    void aDeflectedArrowIsTheDeflectors() {
        EntityDamageByEntityEvent shot = thrown(Arrow.class, alice, bob, 6.0D);
        Projectile arrow = (Projectile) shot.getDamager();
        shotListener.onProjectileLaunch(new ProjectileLaunchEvent(arrow));
        // Carl knocks it back: the server makes him its owner, and its damage names him.
        Mockito.when(arrow.getShooter()).thenReturn(carl);
        Mockito.when(arrow.getOwnerUniqueId()).thenReturn(Players.CARL);
        Mockito.when(shot.getDamageSource().getCausingEntity()).thenReturn(carl);

        damage.onEntityDamageByEntity(shot);

        Assertions.assertThat(attacksOnBob()).singleElement().satisfies(attack -> {
            Assertions.assertThat(((ProjectileAttackDto) attack).attackerUniqueIdentifier()).isEqualTo(Players.CARL);
            Assertions.assertThat(attack.answeringAttacker()).contains(Players.CARL);
            Assertions.assertThat(((ProjectileAttackDto) attack).weaponBytes()).as("Alice's bow is no evidence against Carl").isEmpty();
        });
    }

    @Test
    @DisplayName("punched, then thrown off a ledge by an anchor somebody else set off: the landing is the blaster's")
    void anAnchorBlastThenTheLandingNamesTheBlaster() {
        damage.onEntityDamageByEntity(hit(carl, bob, 4.0D));
        setOffBlasts.clicked(Players.ALICE, 14, 64, 11);
        damage.onEntityDamage(blastFrom(bob, new Location(world, 14.5D, 64.5D, 11.5D)));
        leavesTheGround(bob);
        tick.addAndGet(30L);
        damage.onEntityDamage(hazard(bob, "fall", 12.0D));

        AttackDto landing = attacksOnBob().getLast();
        Assertions.assertThat(landing).isInstanceOf(HazardAttackDto.class);
        Assertions.assertThat(landing.answeringAttacker()).as("not Carl, whose punch came before the blast").contains(Players.ALICE);
    }

    @Test
    @DisplayName("a snowball deals nothing and still puts somebody off a ledge")
    void aSnowballIsAHitThatDealtNothing() {
        damage.onEntityDamageByEntity(thrown(Snowball.class, alice, bob, 0.0D));
        leavesTheGround(bob);
        tick.addAndGet(30L);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        List<AttackDto> attacks = attacksOnBob();
        Assertions.assertThat(attacks.get(0)).isInstanceOf(ProjectileAttackDto.class);
        Assertions.assertThat(attacks.get(0).wasHit()).as("not a share of the damage, and never the killing blow").isFalse();
        Assertions.assertThat(((HazardAttackDto) attacks.get(1)).attackerUniqueIdentifier()).isEqualTo(Players.ALICE);
        Assertions.assertThat(((HazardAttackDto) attacks.get(1)).hazard()).isEqualTo(Hazard.LAVA);
    }

    @Test
    @DisplayName("a snowball whose thrower logged out before it landed still puts somebody off a ledge, and the landing is theirs")
    void aSnowballFromAThrowerWhoLoggedOutIsStillWritten() {
        EntityDamageByEntityEvent snowball = thrown(Snowball.class, alice, bob, 0.0D);
        Projectile thrownBall = (Projectile) snowball.getDamager();
        shotListener.onProjectileLaunch(new ProjectileLaunchEvent(thrownBall));
        // Alice logs out: the server names nobody behind the snowball now.
        Mockito.when(thrownBall.getShooter()).thenReturn(null);
        Mockito.when(world.getEntity(Players.ALICE)).thenReturn(null);

        damage.onEntityDamageByEntity(snowball);
        leavesTheGround(bob);
        tick.addAndGet(30L);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        List<AttackDto> attacks = attacksOnBob();
        Assertions.assertThat(attacks).hasSize(2);
        Assertions.assertThat(attacks.get(0)).isInstanceOf(ProjectileAttackDto.class);
        Assertions.assertThat(((ProjectileAttackDto) attacks.get(0)).attackerUniqueIdentifier()).isEqualTo(Players.ALICE);
        Assertions.assertThat(attacks.get(0).wasHit()).isFalse();
        Assertions.assertThat(((HazardAttackDto) attacks.get(1)).attackerUniqueIdentifier()).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("a wind charge thrown at somebody's feet is the thrower's doing")
    void aWindChargeBlastIsTheThrowers() {
        listener.onProjectileHit(burst(alice));
        listener.onKnockback(blast(alice, bob, new Vector(0.0D, 1.2D, 0.0D)));
        leavesTheGround(bob);
        tick.addAndGet(40L);
        damage.onEntityDamage(hazard(bob, "fall", 9.0D));

        List<AttackDto> attacks = attacksOnBob();
        Assertions.assertThat(((ProjectileAttackDto) attacks.get(0)).weaponBytes()).isEqualTo(WIND_CHARGE);
        Assertions.assertThat(((HazardAttackDto) attacks.get(1)).attackerUniqueIdentifier()).isEqualTo(Players.ALICE);
        Assertions.assertThat(((HazardAttackDto) attacks.get(1)).causeBytes()).isEqualTo(WIND_CHARGE);
    }

    @Test
    @DisplayName("a blast with no wind charge behind it is TNT, and not this rule's business")
    void aBlastWithoutAWindChargeIsIgnored() {
        listener.onKnockback(blast(alice, bob, new Vector(0.0D, 1.2D, 0.0D)));

        Assertions.assertThat(fights.fights()).isEmpty();
        Assertions.assertThat(blame.followed()).isEmpty();
    }

    @Test
    @DisplayName("a wind charge that burst on an earlier tick does not claim a later blast")
    void anOldBurstClaimsNothing() {
        listener.onProjectileHit(burst(alice));
        tick.incrementAndGet();
        listener.tick();

        listener.onKnockback(blast(alice, bob, new Vector(0.0D, 1.2D, 0.0D)));

        Assertions.assertThat(fights.fights()).isEmpty();
    }

    @Test
    @DisplayName("a blast that moved nobody, on a server with explosion knockback off, is nothing")
    void aBlastThatMovedNobodyIsNothing() {
        listener.onProjectileHit(burst(alice));
        listener.onKnockback(blast(alice, bob, new Vector(0.0D, 0.0D, 0.0D)));

        Assertions.assertThat(fights.fights()).isEmpty();
    }

    @Test
    @DisplayName("launching yourself with your own wind charge, just after being hit, is your own fall")
    void launchingYourselfWipesTheSlate() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        listener.onProjectileHit(burst(bob));
        listener.onKnockback(blast(bob, bob, new Vector(0.0D, 1.2D, 0.0D)));
        tick.addAndGet(10L);
        damage.onEntityDamage(hazard(bob, "fall", 12.0D));

        Assertions.assertThat(attacksOnBob().get(1)).isInstanceOf(AnonymousAttackDto.class);
    }

    @Test
    @DisplayName("throwing an ender pearl is moving yourself")
    void anEnderPearlWipesTheSlate() {
        listener.onFish(pull(alice, bob));
        leavesTheGround(bob);
        PlayerTeleportEvent pearl = Mockito.mock(PlayerTeleportEvent.class);
        Mockito.when(pearl.getPlayer()).thenReturn(bob);
        Mockito.when(pearl.getCause()).thenReturn(PlayerTeleportEvent.TeleportCause.ENDER_PEARL);
        listener.onTeleport(pearl);
        damage.onEntityDamage(hazard(bob, "fall", 12.0D));

        Assertions.assertThat(attacksOnBob().get(1)).isInstanceOf(AnonymousAttackDto.class);
    }

    @Test
    @DisplayName("the damage of landing an ender pearl is not a fall")
    void landingAnEnderPearlIsNotAHazard() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        damage.onEntityDamage(hazard(bob, "ender_pearl", 5.0D));

        Assertions.assertThat(attacksOnBob().get(1)).isInstanceOf(AnonymousAttackDto.class);
    }

    @Test
    @DisplayName("a creature's hit is written as nobody's, and still wipes the slate")
    void aCreaturesHitWipesTheSlate() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        Zombie zombie = Mockito.mock(Zombie.class);
        Mockito.when(zombie.getType()).thenReturn(EntityType.ZOMBIE);
        EntityDamageByEntityEvent bite = damageEvent();
        Mockito.when(bite.getEntity()).thenReturn(bob);
        Mockito.when(bite.getDamager()).thenReturn(zombie);
        Mockito.when(bite.getFinalDamage()).thenReturn(3.0D);
        damage.onEntityDamageByEntity(bite);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        List<AttackDto> attacks = attacksOnBob();
        Assertions.assertThat(attacks).hasSize(3);
        Assertions.assertThat(attacks.get(1))
                .as("written, so a death it causes is not laid on the punch before it")
                .isInstanceOf(EntityAttackDto.class)
                .isNotInstanceOf(AttackerAttackDto.class);
        Assertions.assertThat(attacks.get(1).damage()).isEqualTo(3.0D);
        Assertions.assertThat(attacks.get(2)).isInstanceOf(AnonymousAttackDto.class);
    }

    @Test
    @DisplayName("a skeleton's arrow is written as nobody's shot")
    void aCreaturesArrowIsWrittenAsNobodys() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        Skeleton skeleton = Mockito.mock(Skeleton.class);
        UUID skeletonId = UUID.fromString("5ce1e707-0000-4000-8000-00000000b0e5");
        Mockito.when(skeleton.getUniqueId()).thenReturn(skeletonId);
        Mockito.when(world.getEntity(skeletonId)).thenReturn(skeleton);
        Arrow arrow = Mockito.mock(Arrow.class);
        Mockito.when(arrow.getUniqueId()).thenReturn(UUID.randomUUID());
        Mockito.when(arrow.getShooter()).thenReturn(skeleton);
        Mockito.when(arrow.getLocation()).thenReturn(new Location(world, 12.0D, 65.0D, 10.0D));
        EntityDamageByEntityEvent shot = damageEvent();
        Mockito.when(shot.getEntity()).thenReturn(bob);
        Mockito.when(shot.getDamager()).thenReturn(arrow);
        Mockito.when(shot.getFinalDamage()).thenReturn(5.0D);
        damage.onEntityDamageByEntity(shot);

        List<AttackDto> attacks = attacksOnBob();
        Assertions.assertThat(attacks).hasSize(2);
        Assertions.assertThat(attacks.get(1)).isInstanceOf(AnonymousProjectileAttackDto.class);
        Assertions.assertThat(attacks.get(1).damage()).isEqualTo(5.0D);
    }

    @Test
    @DisplayName("tapped in the air: the landing stays with whoever launched them")
    void aTapInTheAirDoesNotTakeTheLanding() {
        listener.onFish(pull(alice, bob));
        leavesTheGround(bob);
        tick.addAndGet(10L);
        damage.onEntityDamageByEntity(hit(carl, bob, 1.0D));
        tick.addAndGet(30L);
        damage.onEntityDamage(hazard(bob, "fall", 18.0D));

        List<AttackDto> attacks = attacksOnBob();
        Assertions.assertThat(attacks).hasSize(3);
        Assertions.assertThat(((WeaponAttackDto) attacks.get(1)).attackerUniqueIdentifier()).isEqualTo(Players.CARL);
        Assertions.assertThat(((HazardAttackDto) attacks.get(2)).attackerUniqueIdentifier()).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("with the rule switched off nothing new is written")
    void switchedOffItRecordsWhatItAlwaysDid() {
        config.set(config(0));

        listener.onFish(pull(alice, bob));
        damage.onEntityDamageByEntity(thrown(Snowball.class, alice, bob, 0.0D));
        Assertions.assertThat(fights.fights()).as("no pull, no snowball").isEmpty();

        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));
        Assertions.assertThat(attacksOnBob().get(1)).isInstanceOf(AnonymousAttackDto.class);
    }

    @Test
    @DisplayName("somebody who has died or left is no longer followed")
    void theDeadAreNotFollowed() {
        listener.onFish(pull(alice, bob));
        Mockito.when(bob.isDead()).thenReturn(true);

        listener.tick();

        Assertions.assertThat(blame.followed()).isEmpty();
    }

    /** One tick passes with them in the air, as the tick task would see it. */
    @Test
    @DisplayName("their own grenade is written nowhere, and the death can still tell it was theirs")
    void aWeaponHitOnYourselfIsToldToTheDeath() {
        weaponHits.store(new WeaponHit(Players.BOB, Players.BOB, new byte[] {7, 8, 9}, true,
                LocationDto.of(Players.OVERWORLD, 14.5D, 64.0D, 10.25D), 2.5D, 91.0F, -4.5F, tick.get()));

        damage.onEntityDamageByEntity(hit(bob, bob, 9.0D));

        Assertions.assertThat(fights.getFightsByVictim(Players.BOB)).isEmpty();
        Assertions.assertThat(recorder.lastHitOn(Players.BOB))
                .as("otherwise the death has no killer, and blames whoever hit them last")
                .hasValueSatisfying(last -> {
                    Assertions.assertThat(last.answeringAttacker()).contains(Players.BOB);
                    Assertions.assertThat(last.written()).isFalse();
                });
        Assertions.assertThat(weaponHits.size()).as("and the report is not left waiting").isZero();
    }

    @Test
    @DisplayName("a hit is read after everything that may cancel it: a weapon plugin cancels a swing with a gun at HIGHEST")
    void aHitIsRecordedOnceNothingCanCancelIt() throws NoSuchMethodException {
        EventHandler handler = DamageRecordListener.class
                .getMethod("onEntityDamageByEntity", EntityDamageByEntityEvent.class)
                .getAnnotation(EventHandler.class);

        Assertions.assertThat(handler.priority()).isEqualTo(EventPriority.MONITOR);
    }

    @Test
    @DisplayName("the death can ask what the victim was last hit by this tick, and a hit on an earlier tick is not this death's")
    void theRecorderKnowsTheLastHitOfTheTick() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        Assertions.assertThat(recorder.lastHitOn(Players.BOB)).hasValueSatisfying(last -> {
            Assertions.assertThat(last.answeringAttacker()).contains(Players.ALICE);
            Assertions.assertThat(last.written()).isTrue();
        });
        Assertions.assertThat(recorder.lastHitOn(Players.BOB)).as("asked once, by the one death").isEmpty();

        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        tick.incrementAndGet();
        Assertions.assertThat(recorder.lastHitOn(Players.BOB)).as("a hit on an earlier tick is not this death's").isEmpty();
    }

    @Test
    @DisplayName("a fall somebody was sent on says who answers for it, which the death cannot")
    void aChargedHazardSaysWhoAnswers() {
        listener.onFish(pull(alice, bob));
        leavesTheGround(bob);
        tick.addAndGet(50L);
        damage.onEntityDamage(hazard(bob, "fall", 18.0D));

        Assertions.assertThat(recorder.lastHitOn(Players.BOB))
                .hasValueSatisfying(last -> Assertions.assertThat(last.answeringAttacker()).contains(Players.ALICE));
    }

    @Test
    @DisplayName("a death nothing was recorded for is written as nobody's blow, into the fight already open")
    void aDeathWithNoDamageEventIsWrittenAsNobodys() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        tick.addAndGet(40L);

        recorder.recordUnattributedDeath(bob);

        List<AttackDto> attacks = attacksOnBob();
        Assertions.assertThat(attacks).hasSize(2);
        Assertions.assertThat(attacks.get(1)).isInstanceOf(AnonymousAttackDto.class);
        Assertions.assertThat(attacks.get(1).answeringAttacker()).isEmpty();
        Assertions.assertThat(attacks.get(1).damage()).as("it says what killed them, not how much it took").isZero();
    }

    @Test
    @DisplayName("an owner hitting their own pet is their own business, and is written nowhere")
    void anOwnersHitOnTheirOwnPetIsNotAnAttack() {
        // Written, it made the owner a suspect in their own pet's death whenever somebody else
        // was named for it too.
        UUID rexId = UUID.fromString("0d09f00d-0000-4000-8000-00000000d09f");
        Wolf rex = Mockito.mock(Wolf.class);
        Mockito.when(rex.getUniqueId()).thenReturn(rexId);
        Mockito.when(rex.getHealth()).thenReturn(20.0D);
        Mockito.when(rex.getOwner()).thenReturn(alice);
        Mockito.when(rex.getOwnerUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(rex.getWorld()).thenReturn(world);
        Mockito.when(rex.getLocation()).thenReturn(new Location(world, 11.0D, 64.0D, 10.0D));

        EntityDamageByEntityEvent ownPet = damageEvent();
        Mockito.when(ownPet.getEntity()).thenReturn(rex);
        Mockito.when(ownPet.getDamager()).thenReturn(alice);
        Mockito.when(ownPet.getFinalDamage()).thenReturn(4.0D);
        damage.onEntityDamageByEntity(ownPet);
        Assertions.assertThat(fights.getFightsByVictim(rexId)).isEmpty();

        EntityDamageByEntityEvent somebodyElses = damageEvent();
        Mockito.when(somebodyElses.getEntity()).thenReturn(rex);
        Mockito.when(somebodyElses.getDamager()).thenReturn(bob);
        Mockito.when(somebodyElses.getFinalDamage()).thenReturn(4.0D);
        damage.onEntityDamageByEntity(somebodyElses);
        Assertions.assertThat(fights.getFightsByVictim(rexId)).as("anybody else's hit on it is an attack").hasSize(1);
    }

    // ---- what a hit says as it lands: who answers, whose side, and whether it was lawful ----

    @Test
    @DisplayName("TNT somebody lit is written as nobody's blow that its lighter answers for")
    void aBlastIsItsLighters() {
        damage.onEntityDamageByEntity(blastOf(alice, bob, 9.0D));

        AttackDto blast = attacksOnBob().getFirst();
        Assertions.assertThat(blast).isInstanceOf(EntityAttackDto.class).isNotInstanceOf(AttackerAttackDto.class);
        Assertions.assertThat(blast.answeringAttacker()).contains(Players.ALICE);
        Assertions.assertThat(blast.answeringVictim()).isEqualTo(Players.BOB);
    }

    @Test
    @DisplayName("blown off a ledge by TNT somebody lit: the landing is the lighter's")
    void aBlastThenTheLandingNamesTheLighter() {
        damage.onEntityDamageByEntity(blastOf(alice, bob, 3.0D));
        leavesTheGround(bob);
        tick.addAndGet(30L);
        damage.onEntityDamage(hazard(bob, "fall", 12.0D));

        AttackDto landing = attacksOnBob().get(1);
        Assertions.assertThat(landing).isInstanceOf(HazardAttackDto.class);
        Assertions.assertThat(landing.answeringAttacker()).contains(Players.ALICE);
    }

    @Test
    @DisplayName("blown off a ledge by TNT nobody lit: the landing is nobody's, whoever hit them before")
    void aBlastNobodyLitTakesTheLandingFromWhoeverHitThemBefore() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        damage.onEntityDamageByEntity(blastOf(null, bob, 3.0D));
        leavesTheGround(bob);
        tick.addAndGet(30L);
        damage.onEntityDamage(hazard(bob, "fall", 12.0D));

        Assertions.assertThat(attacksOnBob().get(2).answeringAttacker()).isEmpty();
    }

    @Test
    @DisplayName("an end crystal somebody set off is written as nobody's blow that they answer for")
    void aCrystalIsWhoeverSetItOff() {
        EnderCrystal crystal = Mockito.mock(EnderCrystal.class);
        Mockito.when(crystal.getType()).thenReturn(EntityType.END_CRYSTAL);
        EntityDamageByEntityEvent blast = damageEvent();
        Mockito.when(blast.getEntity()).thenReturn(bob);
        Mockito.when(blast.getDamager()).thenReturn(crystal);
        Mockito.when(blast.getFinalDamage()).thenReturn(12.0D);
        Mockito.when(blast.getDamageSource().getCausingEntity()).thenReturn(alice);

        damage.onEntityDamageByEntity(blast);

        AttackDto written = attacksOnBob().getFirst();
        Assertions.assertThat(written).isInstanceOf(EntityAttackDto.class).isNotInstanceOf(AttackerAttackDto.class);
        Assertions.assertThat(written.answeringAttacker()).contains(Players.ALICE);
    }

    @Test
    @DisplayName("TNT nobody lit - set off by redstone - is nobody's")
    void aBlastNobodyLitIsNobodys() {
        damage.onEntityDamageByEntity(blastOf(null, bob, 9.0D));

        Assertions.assertThat(attacksOnBob().getFirst().answeringAttacker()).isEmpty();
    }

    @Test
    @DisplayName("their own TNT is their own business, and is written nowhere")
    void yourOwnBlastIsNotAnAttack() {
        damage.onEntityDamageByEntity(blastOf(bob, bob, 9.0D));

        Assertions.assertThat(fights.getFightsByVictim(Players.BOB)).isEmpty();
    }

    @Test
    @DisplayName("knocked off a ledge inside a duel that runs out before the landing: the landing is as lawful as the knock")
    void aLandingIsAsLawfulAsWhatSentThem() {
        lawfulPairs.add(Set.of(Players.ALICE, Players.BOB));
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        leavesTheGround(bob);
        lawfulPairs.clear();
        tick.addAndGet(30L);
        damage.onEntityDamage(hazard(bob, "fall", 12.0D));

        Assertions.assertThat(attacksOnBob()).extracting(AttackDto::wasLawful).containsExactly(true, true);
    }

    // ---- which way they were sent ----

    @Test
    @DisplayName("knocked one way and found in lava the other way a moment later: written as nobody's")
    void lavaAgainstTheKnockbackIsNobodys() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        listener.onKnockback(knockback(bob, new Vector(0.4D, 0.4D, 0.0D)));
        tick.addAndGet(15L);
        standsAt(bob, 8.0D, 10.0D);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).isEmpty();
    }

    @Test
    @DisplayName("knocked one way and found in lava that way a moment later: written as the hitter's")
    void lavaAlongTheKnockbackIsTheHitters() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        listener.onKnockback(knockback(bob, new Vector(0.4D, 0.4D, 0.0D)));
        tick.addAndGet(15L);
        standsAt(bob, 16.0D, 10.0D);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).contains(Players.ALICE);
    }

    @Test
    @DisplayName("pulled toward the fisher and found in lava behind where they stood: written as nobody's")
    void lavaAgainstThePullIsNobodys() {
        // Alice is four blocks west of Bob, so the pull sends him west.
        listener.onFish(pull(alice, bob));
        tick.addAndGet(15L);
        standsAt(bob, 16.0D, 10.0D);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).isEmpty();
    }

    // ---- harm that lasts: a burn, withering, poison ----

    @Test
    @DisplayName("set alight inside a duel and burning for eight seconds: every second of it is the duel's")
    void aLongBurnInsideADuelStaysTheDuels() {
        // The report. Fire Aspect II burns for eight seconds, and the burn was charged for five.
        lawfulPairs.add(Set.of(Players.ALICE, Players.BOB));
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        lastingListener.onCombust(setAlight(alice, bob, 8.0F));

        for (int second = 1; second <= 8; second++) {
            tick.addAndGet(20L);
            damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));
            Assertions.assertThat(recorder.lastHitOn(Players.BOB)).as("burning, second %s", second).hasValueSatisfying(last -> {
                Assertions.assertThat(last.answeringAttacker()).as("or the death never asks the duel").contains(Players.ALICE);
                Assertions.assertThat(last.lawfulness()).isEqualTo(Lawfulness.DUEL);
            });
        }
    }

    @Test
    @DisplayName("a burn is written as the hazard of whoever lit it, with what they lit it with")
    void aBurnIsWrittenAsItsLighters() {
        lastingListener.onCombust(setAlight(alice, bob, 8.0F));
        tick.addAndGet(140L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        AttackDto burn = attacksOnBob().getFirst();
        Assertions.assertThat(burn).isInstanceOf(HazardAttackDto.class);
        Assertions.assertThat(((HazardAttackDto) burn).hazard()).isEqualTo(Hazard.FIRE);
        Assertions.assertThat(((HazardAttackDto) burn).attackerUniqueIdentifier()).isEqualTo(Players.ALICE);
        Assertions.assertThat(((HazardAttackDto) burn).causeBytes()).containsExactly(SWORD);
    }

    @Test
    @DisplayName("the server's kill credit for a long burn is whoever lit it, as the case says")
    void aLongBurnsKillCreditIsItsLighters() {
        lastingListener.onCombust(setAlight(alice, bob, 8.0F));
        tick.addAndGet(140L);
        EntityDamageEvent burning = hazard(bob, "on_fire", 1.0D);
        damage.onEntityDamage(burning);

        Mockito.verify(bob).setKiller(alice);
    }

    /**
     * End to end, from the recorder through the fight, routing, telling and combat: Alice sets Bob
     * alight, and her own TNT kills her, which no fight holds a blow for. Her burn ticks on, of the life
     * that ended. It holds Bob in combat and not Alice; her first blow once she is back is a first
     * blow, told as one.
     */
    @Test
    @DisplayName("a burn of a life her own TNT ended: Bob is held in combat, not Alice, and her first blow back is a first blow")
    void aBurnLeftBeforeAnOwnDeathIsOfTheLifeThatEnded() {
        List<String> told = new ArrayList<>();
        FightRecorder heard = new FightRecorder(
                fights,
                (opening, _) -> told.add(opening.answeringAttacker().map(Players::nameOf).orElse("nobody") + ">"
                        + Players.nameOf(opening.answeringVictim())),
                new ProjectileShots(new ShotIntentPipeline(() -> ShotIntentRule.DEFAULT.unbudgeted(), Runnable::run), () -> true),
                weaponHits, tick::get, blame, HazardRecordingTest::hazardOf, config::get, lawful,
                (attacker, victimSide, isLawful) -> judged.add(new Judged(attacker, victimSide, isLawful)),
                lasting, source -> LastingHarm.Kind.ofDamageType(source.toString()), setOffBlasts::blastOf, lives);
        DamageRecordListener heardDamage = new DamageRecordListener(server, heard);
        heardDamage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        lastingListener.onCombust(setAlight(alice, bob, 8.0F));
        tick.addAndGet(5L);
        // Her own TNT: written nowhere, and the fight is told all the same.
        heard.died(Players.ALICE);
        tick.addAndGet(20L);
        heardDamage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        Assertions.assertThat(attackerLivesOnBob()).as("the blow, and the burn of the life that ended").containsExactly(0, 0);
        Assertions.assertThat(CombatState.isInCombat(fights, () -> FightLimits.DEFAULT, server, Players.ALICE)).as("Alice").isFalse();
        Assertions.assertThat(CombatState.isInCombat(fights, () -> FightLimits.DEFAULT, server, Players.BOB)).as("Bob").isTrue();

        tick.addAndGet(20L);
        heardDamage.onEntityDamageByEntity(hit(alice, bob, 4.0D));

        Assertions.assertThat(told).as("her first blow, and her first blow back").containsExactly("ALICE>BOB", "ALICE>BOB");
        Assertions.assertThat(CombatState.isInCombat(fights, () -> FightLimits.DEFAULT, server, Players.ALICE)).isTrue();
    }

    @Test
    @DisplayName("an arrow Bob loosed before Carl killed him, landing in a fight of its own: it starts nothing and tells nobody")
    void anArrowLeftBehindInAFreshFightStartsNothing() {
        leftBehindInAFreshFight(() -> {
            EntityDamageByEntityEvent arrow = thrown(Arrow.class, bob, carl, 3.0D);
            Mockito.when(arrow.getDamager().getTicksLived()).thenReturn(40);
            return Optional.of(arrow);
        });
    }

    @Test
    @DisplayName("TNT Bob lit before Carl killed him, going off in a fight of its own: it starts nothing and tells nobody")
    void tntLeftBehindInAFreshFightStartsNothing() {
        leftBehindInAFreshFight(() -> {
            EntityDamageByEntityEvent blast = blastOf(bob, carl, 3.0D);
            Mockito.when(blast.getDamager().getTicksLived()).thenReturn(60);
            return Optional.of(blast);
        });
    }

    @Test
    @DisplayName("a burn Bob lit before Carl killed him, ticking in a fight of its own: it starts nothing and tells nobody")
    void aBurnLeftBehindInAFreshFightStartsNothing() {
        lastingListener.onCombust(setAlight(bob, carl, 8.0F));
        leftBehindInAFreshFight(Optional::empty);
    }

    /**
     * Carl kills Bob, and the fight that held it is gone, as one where every hit was on Bob goes.
     * Then harm Bob began before he died lands on Carl, in a fight of its own: the arrow or the blast
     * the supplier gives, or a burn already lit when it gives none. It is of Bob's life that ended, so
     * it starts no exchange, tells nobody, and holds Carl in combat and not Bob; and Bob's first blow,
     * back, is a first blow.
     */
    private void leftBehindInAFreshFight(Supplier<Optional<EntityDamageByEntityEvent>> harm) {
        List<String> told = new ArrayList<>();
        FightRecorder heard = new FightRecorder(
                fights,
                (opening, _) -> told.add(opening.answeringAttacker().map(Players::nameOf).orElse("nobody") + ">"
                        + Players.nameOf(opening.answeringVictim())),
                new ProjectileShots(new ShotIntentPipeline(() -> ShotIntentRule.DEFAULT.unbudgeted(), Runnable::run), () -> true),
                weaponHits, tick::get, blame, HazardRecordingTest::hazardOf, config::get, lawful,
                (attacker, victimSide, isLawful) -> judged.add(new Judged(attacker, victimSide, isLawful)),
                lasting, source -> LastingHarm.Kind.ofDamageType(source.toString()), setOffBlasts::blastOf, lives);
        DamageRecordListener heardDamage = new DamageRecordListener(server, heard);
        heardDamage.onEntityDamageByEntity(hit(carl, bob, 20.0D));
        tick.addAndGet(5L);
        heard.died(Players.BOB);
        List.copyOf(fights.fights()).forEach(fights::removeFight);
        told.clear();
        tick.addAndGet(20L);
        harm.get().ifPresentOrElse(heardDamage::onEntityDamageByEntity, () -> heardDamage.onEntityDamage(hazard(carl, "on_fire", 1.0D)));

        Assertions.assertThat(told).as("nobody told of a first blow").isEmpty();
        Assertions.assertThat(CombatState.isInCombat(fights, () -> FightLimits.DEFAULT, server, Players.BOB)).as("Bob").isFalse();
        Assertions.assertThat(CombatState.isInCombat(fights, () -> FightLimits.DEFAULT, server, Players.CARL)).as("Carl").isTrue();

        tick.addAndGet(20L);
        heardDamage.onEntityDamageByEntity(hit(bob, carl, 4.0D));
        Assertions.assertThat(told).as("Bob's first blow back").containsExactly("BOB>CARL");
    }

    @Test
    @DisplayName("knocked into lava and still burning ten seconds later: the burn is whoever knocked them in")
    void theBurnAfterLavaIsTheKnockers() {
        // Lava leaves them alight for fifteen seconds, and the hazard rule counts five from the hit.
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        tick.addAndGet(10L);
        Mockito.when(bob.getFireTicks()).thenReturn(300);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        tick.addAndGet(200L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        AttackDto burn = attacksOnBob().getLast();
        Assertions.assertThat(burn.answeringAttacker()).contains(Players.ALICE);
        Assertions.assertThat(((HazardAttackDto) burn).hazard()).isEqualTo(Hazard.FIRE);
    }

    @Test
    @DisplayName("knocked into a fire and still burning after the hazard window: the burn is whoever knocked them in")
    void theBurnAfterAFireIsTheKnockers() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        tick.addAndGet(10L);
        Mockito.when(bob.getFireTicks()).thenReturn(160);
        damage.onEntityDamage(hazard(bob, "in_fire", 1.0D));

        tick.addAndGet(140L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).contains(Players.ALICE);
    }

    @Test
    @DisplayName("the burn after lava stops being theirs once the fire the lava lit would have gone out")
    void theBurnAfterLavaEndsWithItsFire() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        tick.addAndGet(10L);
        Mockito.when(bob.getFireTicks()).thenReturn(300);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        tick.addAndGet(400L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).isEmpty();
    }

    @Test
    @DisplayName("already burning when hit: a tick of that burn inside the hazard window does not hand over the rest")
    void aBurnOfTheirOwnIsNotHandedOver() {
        Mockito.when(bob.getFireTicks()).thenReturn(300);
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        tick.addAndGet(10L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        tick.addAndGet(200L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).isEmpty();
    }

    @Test
    @DisplayName("walking into lava on their own leaves a burn that is nobody's")
    void theirOwnLavaIsNobodys() {
        Mockito.when(bob.getFireTicks()).thenReturn(300);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));
        tick.addAndGet(100L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        Assertions.assertThat(attacksOnBob()).extracting(AttackDto::answeringAttacker).containsOnly(Optional.empty());
    }

    @Test
    @DisplayName("knocked into lava while burning from somebody else's blade: the burn is now the knocker's")
    void lavaTakesOverAnEarlierBurn() {
        lastingListener.onCombust(setAlight(alice, bob, 8.0F));
        tick.addAndGet(20L);
        damage.onEntityDamageByEntity(hit(carl, bob, 4.0D));
        tick.addAndGet(10L);
        Mockito.when(bob.getFireTicks()).thenReturn(300);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));

        tick.addAndGet(200L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).contains(Players.CARL);
    }

    @Test
    @DisplayName("a shorter fire lit over a longer burn changes nothing: the burn stays whoever's it was")
    void aShorterFireDoesNotTakeOverALongerBurn() {
        lastingListener.onCombust(setAlight(alice, bob, 8.0F));
        Mockito.when(bob.getFireTicks()).thenReturn(150);
        lastingListener.onCombust(setAlight(carl, bob, 4.0F));

        tick.addAndGet(140L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        Assertions.assertThat(attacksOnBob().getFirst().answeringAttacker()).contains(Players.ALICE);
    }

    @Test
    @DisplayName("setting your own pet alight, or yourself, is your own business")
    void yourOwnFireIsNobodysCrime() {
        lastingListener.onCombust(setAlight(alice, bob, 8.0F));
        lastingListener.onCombust(setAlight(bob, bob, 8.0F));

        tick.addAndGet(40L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        Assertions.assertThat(attacksOnBob().getFirst().answeringAttacker()).isEmpty();
    }

    @Test
    @DisplayName("a creature setting them alight ends a burn somebody lit")
    void aCreaturesFireIsNobodys() {
        lastingListener.onCombust(setAlight(alice, bob, 8.0F));
        Zombie zombie = Mockito.mock(Zombie.class);
        EntityCombustByEntityEvent byZombie = Mockito.mock(EntityCombustByEntityEvent.class);
        Mockito.when(byZombie.getEntity()).thenReturn(bob);
        Mockito.when(byZombie.getCombuster()).thenReturn(zombie);
        Mockito.when(byZombie.getDuration()).thenReturn(8.0F);
        lastingListener.onCombust(byZombie);

        tick.addAndGet(120L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        Assertions.assertThat(attacksOnBob().getFirst().answeringAttacker()).isEmpty();
    }

    @Test
    @DisplayName("withered by a tipped arrow: every time it hurts them is the archer's")
    void anArrowsWitherIsTheArchers() {
        EntityDamageByEntityEvent arrow = thrown(Arrow.class, alice, bob, 3.0D);
        damage.onEntityDamageByEntity(arrow);
        lastingListener.onArrow(arrow);
        effectKind = LastingHarm.Kind.WITHER;
        lastingListener.onEffect(effect(bob, EntityPotionEffectEvent.Cause.ARROW, 200));

        tick.addAndGet(160L);
        damage.onEntityDamage(hazard(bob, "wither", 1.0D));

        AttackDto withering = attacksOnBob().getLast();
        Assertions.assertThat(withering.answeringAttacker()).contains(Players.ALICE);
        Assertions.assertThat(((HazardAttackDto) withering).hazard()).isEqualTo(Hazard.WITHER);
    }

    @Test
    @DisplayName("poisoned by a splash potion: the poison is the thrower's, though the potion dealt nothing")
    void aSplashPotionsPoisonIsTheThrowers() {
        ThrownPotion potion = Mockito.mock(ThrownPotion.class);
        Mockito.when(potion.getShooter()).thenReturn(alice);
        PotionSplashEvent splash = Mockito.mock(PotionSplashEvent.class);
        Mockito.when(splash.getPotion()).thenReturn(potion);
        Mockito.when(splash.getAffectedEntities()).thenReturn(List.of(bob));
        lastingListener.onSplash(splash);
        effectKind = LastingHarm.Kind.POISON;
        lastingListener.onEffect(effect(bob, EntityPotionEffectEvent.Cause.POTION_SPLASH, 400));

        tick.addAndGet(25L);
        damage.onEntityDamage(hazard(bob, "magic", 1.0D));

        Assertions.assertThat(attacksOnBob().getFirst().answeringAttacker()).contains(Players.ALICE);
    }

    @Test
    @DisplayName("a witch's potion landing on the tick a player's did is the witch's, and nobody's")
    void aLaterPotionNobodyAnswersForTakesOver() {
        lastingListener.onSplash(splashBy(alice, bob));
        lastingListener.onSplash(splashBy(Mockito.mock(Witch.class), bob));
        effectKind = LastingHarm.Kind.POISON;
        lastingListener.onEffect(effect(bob, EntityPotionEffectEvent.Cause.POTION_SPLASH, 400));

        tick.addAndGet(25L);
        damage.onEntityDamage(hazard(bob, "magic", 1.0D));

        Assertions.assertThat(attacksOnBob().getFirst().answeringAttacker()).isEmpty();
    }

    private static PotionSplashEvent splashBy(ProjectileSource thrower, Player reached) {
        ThrownPotion potion = Mockito.mock(ThrownPotion.class);
        Mockito.when(potion.getShooter()).thenReturn(thrower);
        PotionSplashEvent splash = Mockito.mock(PotionSplashEvent.class);
        Mockito.when(splash.getPotion()).thenReturn(potion);
        Mockito.when(splash.getAffectedEntities()).thenReturn(List.of(reached));
        return splash;
    }

    @Test
    @DisplayName("magic damage with no poison behind it is nobody's, as it was")
    void magicWithNoPoisonIsNobodys() {
        damage.onEntityDamage(hazard(bob, "magic", 4.0D));

        Assertions.assertThat(attacksOnBob().getFirst().answeringAttacker()).isEmpty();
    }

    @Test
    @DisplayName("poison that was cured is over: magic after it is nobody's")
    void aCuredEffectIsOver() {
        EntityDamageByEntityEvent arrow = thrown(Arrow.class, alice, bob, 3.0D);
        damage.onEntityDamageByEntity(arrow);
        lastingListener.onArrow(arrow);
        effectKind = LastingHarm.Kind.POISON;
        lastingListener.onEffect(effect(bob, EntityPotionEffectEvent.Cause.ARROW, 400));
        EntityPotionEffectEvent cured = Mockito.mock(EntityPotionEffectEvent.class);
        Mockito.when(cured.getEntity()).thenReturn(bob);
        Mockito.when(cured.getAction()).thenReturn(EntityPotionEffectEvent.Action.REMOVED);
        lastingListener.onEffect(cured);

        tick.addAndGet(25L);
        damage.onEntityDamage(hazard(bob, "magic", 1.0D));

        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).isEmpty();
    }

    private static EntityCombustByEntityEvent setAlight(Player by, Player victim, float seconds) {
        EntityCombustByEntityEvent event = Mockito.mock(EntityCombustByEntityEvent.class);
        Mockito.when(event.getEntity()).thenReturn(victim);
        Mockito.when(event.getCombuster()).thenReturn(by);
        Mockito.when(event.getDuration()).thenReturn(seconds);
        return event;
    }

    private static EntityPotionEffectEvent effect(Player victim, EntityPotionEffectEvent.Cause cause, int ticks) {
        PotionEffect applied = Mockito.mock(PotionEffect.class);
        Mockito.when(applied.getDuration()).thenReturn(ticks);
        EntityPotionEffectEvent event = Mockito.mock(EntityPotionEffectEvent.class);
        Mockito.when(event.getEntity()).thenReturn(victim);
        Mockito.when(event.getAction()).thenReturn(EntityPotionEffectEvent.Action.ADDED);
        Mockito.when(event.getCause()).thenReturn(cause);
        Mockito.when(event.getNewEffect()).thenReturn(applied);
        return event;
    }

    @Test
    @DisplayName("the duels are told of each hit somebody answers for, with its answer, and of nothing else")
    void theDuelsAreToldOfEachJudgedHit() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        damage.onEntityDamage(hazard(bob, "starve", 1.0D));

        Assertions.assertThat(judged).containsExactly(new Judged(Players.ALICE, Players.BOB, false));
    }

    @Test
    @DisplayName("a landing that takes a lawful knock's answer is that knock again: the duels are not told twice")
    void aLawfulLandingIsNotJudgedAgain() {
        lawfulPairs.add(Set.of(Players.ALICE, Players.BOB));
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        leavesTheGround(bob);
        tick.addAndGet(30L);
        damage.onEntityDamage(hazard(bob, "fall", 12.0D));

        Assertions.assertThat(judged).containsExactly(new Judged(Players.ALICE, Players.BOB, true));
    }

    @Test
    @DisplayName("a landing somebody outside a duel sent them on is told, as the crime it is")
    void anUnlawfulLandingIsJudged() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        leavesTheGround(bob);
        tick.addAndGet(30L);
        damage.onEntityDamage(hazard(bob, "fall", 12.0D));

        Assertions.assertThat(judged).containsExactly(new Judged(Players.ALICE, Players.BOB, false), new Judged(Players.ALICE, Players.BOB, false));
    }

    @Test
    @DisplayName("a hit inside a duel is written, and marked lawful; the same hit outside one is not")
    void aHitIsMarkedLawfulAsItLands() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        lawfulPairs.add(Set.of(Players.ALICE, Players.BOB));
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        lawfulPairs.clear();
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));

        Assertions.assertThat(attacksOnBob()).extracting(AttackDto::wasLawful)
                .as("before the duel, inside it, and after it ran out")
                .containsExactly(false, true, false);
    }

    @Test
    @DisplayName("a hit on somebody's wolf lands on their side, though the wolf never bit anybody")
    void aHitOnAPetLandsOnItsOwnersSide() {
        UUID rexId = UUID.fromString("0d09f00d-0000-4000-8000-00000000d09f");
        Wolf rex = Mockito.mock(Wolf.class);
        Mockito.when(rex.getUniqueId()).thenReturn(rexId);
        Mockito.when(rex.getHealth()).thenReturn(20.0D);
        Mockito.when(rex.getOwner()).thenReturn(alice);
        Mockito.when(rex.getOwnerUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(rex.getWorld()).thenReturn(world);
        Mockito.when(rex.getLocation()).thenReturn(new Location(world, 11.0D, 64.0D, 10.0D));
        EntityDamageByEntityEvent kick = damageEvent();
        Mockito.when(kick.getEntity()).thenReturn(rex);
        Mockito.when(kick.getDamager()).thenReturn(bob);
        Mockito.when(kick.getFinalDamage()).thenReturn(4.0D);

        damage.onEntityDamageByEntity(kick);

        AttackDto written = fights.getFightsByVictim(rexId).iterator().next().attacks().iterator().next();
        Assertions.assertThat(written.victimUniqueIdentifier()).as("recorded on the wolf").isEqualTo(rexId);
        Assertions.assertThat(written.answeringVictim()).isEqualTo(Players.ALICE);
        Assertions.assertThat(written.answeringAttacker()).contains(Players.BOB);
    }

    private EntityDamageByEntityEvent blastOf(Player lighter, Player victim, double damage) {
        TNTPrimed tnt = Mockito.mock(TNTPrimed.class);
        Mockito.when(tnt.getType()).thenReturn(EntityType.TNT);
        Mockito.when(tnt.getSource()).thenReturn(lighter);
        EntityDamageByEntityEvent event = damageEvent();
        Mockito.when(event.getEntity()).thenReturn(victim);
        Mockito.when(event.getDamager()).thenReturn(tnt);
        Mockito.when(event.getFinalDamage()).thenReturn(damage);
        return event;
    }

    /** A hit as the server reports it, naming no cause of its own: who dealt it is all there is. */
    private static EntityDamageByEntityEvent damageEvent() {
        EntityDamageByEntityEvent event = Mockito.mock(EntityDamageByEntityEvent.class);
        Mockito.when(event.getDamageSource()).thenReturn(Mockito.mock(DamageSource.class));
        return event;
    }

    private void leavesTheGround(Player player) {
        Mockito.when(((LivingEntity) player).isOnGround()).thenReturn(false);
        tick.addAndGet(3L);
        listener.tick();
    }

    // ---- which life of each side a hit is of ----

    /** Which life of whoever answers for it each hit on Bob was begun in, in the order written. */
    private List<Integer> attackerLivesOnBob() {
        return attacksOnBob().stream().map(attack -> attack.attackerLife().orElse(-1)).toList();
    }

    @Test
    @DisplayName("a death tells of the exchanges in fights still open, and not of one gone quiet that nothing took away")
    void aDeathTellsOnlyOfOpenFights() throws InterruptedException {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        damage.onEntityDamageByEntity(hit(bob, alice, 4.0D));
        Assertions.assertThat(recorder.died(Players.BOB)).as("still going").containsExactly(Players.ALICE);

        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        damage.onEntityDamageByEntity(hit(bob, alice, 4.0D));
        config.set(config(5, 0));
        Thread.sleep(5L);
        Assertions.assertThat(recorder.died(Players.BOB)).as("over by the clock").isEmpty();
    }

    @Test
    @DisplayName("a burn Alice lit, ticking after she died, is of the life that ended; one ticking before is of hers")
    void aBurnLitBeforeADeathIsOfTheLifeThatEnded() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        lastingListener.onCombust(setAlight(alice, bob, 8.0F));
        tick.addAndGet(20L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));
        tick.addAndGet(5L);
        recorder.died(Players.ALICE);
        tick.addAndGet(15L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        Assertions.assertThat(attackerLivesOnBob()).as("all lit in her first life").containsExactly(0, 0, 0);
        Assertions.assertThat(lives.life(Players.ALICE)).as("and she is in her second").isEqualTo(1);
    }

    @Test
    @DisplayName("a burn Alice lit on the tick she was killed is of the life that ended: a dead player lights nothing")
    void aBurnLitOnTheTickItsLighterDiedIsOfTheLifeThatEnded() {
        tick.set(8_000L);
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        lastingListener.onCombust(setAlight(alice, bob, 8.0F));
        recorder.died(Players.ALICE);
        tick.set(8_020L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        Assertions.assertThat(attackerLivesOnBob()).as("the blow, and its burn after she died").containsExactly(0, 0);
    }

    @Test
    @DisplayName("a burn lava left, after a knock begun before the knocker died, is begun at the knock")
    void aBurnHandedOverFromLavaIsBegunAtTheKnock() {
        tick.set(5_000L);
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        tick.set(5_005L);
        recorder.died(Players.ALICE);
        tick.set(5_010L);
        Mockito.when(bob.getFireTicks()).thenReturn(300);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));
        tick.set(5_200L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        Assertions.assertThat(attacksOnBob().getLast().answeringAttacker()).contains(Players.ALICE);
        Assertions.assertThat(attackerLivesOnBob())
                .as("the knock, then the lava she fell into after Alice died, then the burn that lava left")
                .containsExactly(0, 0, 0);
        Assertions.assertThat(lives.life(Players.ALICE)).isEqualTo(1);
    }

    @Test
    @DisplayName("Alice back and swinging again is her new life: a blade's harm is begun as it lands")
    void aSwingAfterADeathIsOfTheNewLife() {
        recorder.died(Players.ALICE);
        tick.addAndGet(40L);
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));

        Assertions.assertThat(attackerLivesOnBob()).containsExactly(1);
    }

    @Test
    @DisplayName("TNT Alice lit before she died twice, going off after, is two lives back; lit after, of the new one")
    void litTntCountsEveryDeathSinceItWasLit() {
        tick.set(1_000L);
        recorder.died(Players.ALICE);
        tick.set(1_010L);
        recorder.died(Players.ALICE);
        tick.set(1_020L);
        EntityDamageByEntityEvent litBefore = blastOf(alice, bob, 6.0D);
        Mockito.when(litBefore.getDamager().getTicksLived()).thenReturn(60);
        damage.onEntityDamageByEntity(litBefore);
        tick.addAndGet(20L);
        EntityDamageByEntityEvent litAfter = blastOf(alice, bob, 6.0D);
        Mockito.when(litAfter.getDamager().getTicksLived()).thenReturn(10);
        damage.onEntityDamageByEntity(litAfter);

        Assertions.assertThat(attackerLivesOnBob()).as("lit in her first life, and in her third").containsExactly(0, 2);
    }

    @Test
    @DisplayName("an arrow Alice loosed before she died, landing after, is of the life that ended")
    void anArrowInFlightIsOfTheLifeItWasLoosedIn() {
        tick.set(2_000L);
        recorder.died(Players.ALICE);
        tick.set(2_010L);
        EntityDamageByEntityEvent arrow = thrown(Arrow.class, alice, bob, 3.0D);
        Mockito.when(arrow.getDamager().getTicksLived()).thenReturn(25);

        damage.onEntityDamageByEntity(arrow);

        Assertions.assertThat(attackerLivesOnBob()).containsExactly(0);
    }

    @Test
    @DisplayName("a fall after an arrow Alice loosed before she died knocked Bob off is of the life that ended, as the arrow is")
    void aFallAfterARangedKnockIsOfTheKnocksLife() {
        tick.set(2_000L);
        recorder.died(Players.ALICE);
        tick.set(2_010L);
        EntityDamageByEntityEvent arrow = thrown(Arrow.class, alice, bob, 3.0D);
        Mockito.when(arrow.getDamager().getTicksLived()).thenReturn(25);
        damage.onEntityDamageByEntity(arrow);
        leavesTheGround(bob);
        tick.addAndGet(50L);
        damage.onEntityDamage(hazard(bob, "fall", 18.0D));

        Assertions.assertThat(attackerLivesOnBob()).as("the arrow, and the fall it sent him on").containsExactly(0, 0);
    }

    @Test
    @DisplayName("lava an arrow Alice loosed before she died knocked Bob into, and the burn it left: both of the life that ended")
    void theLavaAndTheBurnAfterARangedKnockAreOfTheKnocksLife() {
        tick.set(2_000L);
        recorder.died(Players.ALICE);
        tick.set(2_010L);
        EntityDamageByEntityEvent arrow = thrown(Arrow.class, alice, bob, 3.0D);
        Mockito.when(arrow.getDamager().getTicksLived()).thenReturn(25);
        damage.onEntityDamageByEntity(arrow);
        tick.addAndGet(10L);
        Mockito.when(bob.getFireTicks()).thenReturn(300);
        damage.onEntityDamage(hazard(bob, "lava", 4.0D));
        tick.addAndGet(200L);
        damage.onEntityDamage(hazard(bob, "on_fire", 1.0D));

        Assertions.assertThat(attackerLivesOnBob()).as("the arrow, the lava and the burn").containsExactly(0, 0, 0);
    }

    @Test
    @DisplayName("a fall after TNT Alice lit before she died threw Bob is of the life that ended, as the blast is")
    void aFallAfterABlastIsOfTheBlastsLife() {
        tick.set(2_000L);
        recorder.died(Players.ALICE);
        tick.set(2_010L);
        EntityDamageByEntityEvent blast = blastOf(alice, bob, 3.0D);
        Mockito.when(blast.getDamager().getTicksLived()).thenReturn(60);
        damage.onEntityDamageByEntity(blast);
        leavesTheGround(bob);
        tick.addAndGet(50L);
        damage.onEntityDamage(hazard(bob, "fall", 18.0D));

        Assertions.assertThat(attackerLivesOnBob()).containsExactly(0, 0);
    }

    @Test
    @DisplayName("a fall after a wind charge Alice threw before she died is of the life that ended, as the blast is")
    void aFallAfterAWindChargeIsOfTheChargesLife() {
        tick.set(6_000L);
        recorder.died(Players.ALICE);
        tick.set(6_010L);
        ProjectileHitEvent burst = burst(alice);
        Mockito.when(burst.getEntity().getTicksLived()).thenReturn(30);
        listener.onProjectileHit(burst);
        listener.onKnockback(blast(alice, bob, new Vector(0.0D, 1.2D, 0.0D)));
        leavesTheGround(bob);
        tick.addAndGet(50L);
        damage.onEntityDamage(hazard(bob, "fall", 18.0D));

        Assertions.assertThat(attackerLivesOnBob()).containsExactly(0, 0);
    }

    @Test
    @DisplayName("a fall after a blow Alice struck back in her new life is of that life: the control")
    void aFallAfterAMeleeKnockIsOfTheLifeTheBlowIsOf() {
        tick.set(2_000L);
        recorder.died(Players.ALICE);
        tick.set(2_100L);
        damage.onEntityDamageByEntity(hit(alice, bob, 3.0D));
        leavesTheGround(bob);
        tick.addAndGet(50L);
        damage.onEntityDamage(hazard(bob, "fall", 18.0D));

        Assertions.assertThat(attackerLivesOnBob()).containsExactly(1, 1);
    }

    @Test
    @DisplayName("a cloud Alice's potion spread before she died is of the life that ended")
    void aCloudIsOfTheLifeItWasSpreadIn() {
        tick.set(3_000L);
        recorder.died(Players.ALICE);
        tick.set(3_040L);
        AreaEffectCloud cloud = Mockito.mock(AreaEffectCloud.class);
        Mockito.when(cloud.getType()).thenReturn(EntityType.AREA_EFFECT_CLOUD);
        Mockito.when(cloud.getTicksLived()).thenReturn(100);
        EntityDamageByEntityEvent event = damageEvent();
        Mockito.when(event.getDamageSource().getCausingEntity()).thenReturn(alice);
        Mockito.when(event.getEntity()).thenReturn(bob);
        Mockito.when(event.getDamager()).thenReturn(cloud);
        Mockito.when(event.getFinalDamage()).thenReturn(3.0D);

        damage.onEntityDamageByEntity(event);

        Assertions.assertThat(attacksOnBob()).singleElement().satisfies(hit -> {
            Assertions.assertThat(hit.answeringAttacker()).contains(Players.ALICE);
            Assertions.assertThat(hit.attackerLife()).hasValue(0);
        });
    }

    @Test
    @DisplayName("a wind charge Alice threw before she died, bursting after, is of the life that ended")
    void aWindChargeBlastIsOfTheLifeItWasThrownIn() {
        tick.set(6_000L);
        recorder.died(Players.ALICE);
        tick.set(6_010L);
        ProjectileHitEvent burst = burst(alice);
        Mockito.when(burst.getEntity().getTicksLived()).thenReturn(30);
        listener.onProjectileHit(burst);
        listener.onKnockback(blast(alice, bob, new Vector(0.0D, 1.2D, 0.0D)));

        Assertions.assertThat(attacksOnBob()).singleElement().satisfies(hit -> {
            Assertions.assertThat(hit.wasHit()).isFalse();
            Assertions.assertThat(hit.attackerLife()).hasValue(0);
        });
    }

    @Test
    @DisplayName("a wolf biting while its owner is dead fights for the life that ended; once they are back, or only offline, for this one")
    void aBiteIsOfTheLifeThatEndedOnlyWhileItsOwnerIsDead() {
        Wolf rex = wolfOf(alice);
        recorder.died(Players.ALICE);
        tick.addAndGet(40L);
        Mockito.when(alice.isDead()).thenReturn(true);
        damage.onEntityDamageByEntity(biteOf(rex, bob));
        Mockito.when(alice.isDead()).thenReturn(false);
        damage.onEntityDamageByEntity(biteOf(rex, bob));
        Mockito.when(alice.isOnline()).thenReturn(false);
        damage.onEntityDamageByEntity(biteOf(rex, bob));

        Assertions.assertThat(attackerLivesOnBob()).as("dead, back, offline").containsExactly(0, 1, 1);
    }

    @Test
    @DisplayName("a wolf struck while its owner is dead is struck for the life that ended; once they are back, or only offline, for this one")
    void aPetStruckWhileItsOwnerIsDeadLandsOnTheLifeThatEnded() {
        Wolf rex = wolfOf(alice);
        recorder.died(Players.ALICE);
        tick.addAndGet(40L);
        Mockito.when(alice.isDead()).thenReturn(true);
        damage.onEntityDamageByEntity(kickOf(bob, rex));
        Mockito.when(alice.isDead()).thenReturn(false);
        damage.onEntityDamageByEntity(kickOf(bob, rex));
        Mockito.when(alice.isOnline()).thenReturn(false);
        damage.onEntityDamageByEntity(kickOf(bob, rex));

        List<AttackDto> onRex = List.copyOf(fights.getFightsByVictim(rex.getUniqueId()).iterator().next().attacks());
        Assertions.assertThat(onRex).extracting(attack -> attack.victimSideLife().orElse(-1))
                .as("dead, back, offline").containsExactly(0, 1, 1);
        Assertions.assertThat(onRex).extracting(attack -> attack.attackerLife().orElse(-1))
                .as("Bob, who struck it, was in his first life throughout").containsExactly(0, 0, 0);
    }

    @Test
    @DisplayName("only a pet is struck for a life that ended: a hit on a player lands on the life they are in, whatever the server says")
    void aHitOnAPlayerIsNeverBehindTheirLife() {
        recorder.died(Players.BOB);
        tick.addAndGet(40L);
        Mockito.when(bob.isDead()).thenReturn(true);
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        damage.onEntityDamage(hazard(bob, "cactus", 1.0D));
        damage.onEntityDamageByEntity(blastOf(alice, bob, 6.0D));
        listener.onFish(pull(alice, bob));

        Assertions.assertThat(attacksOnBob()).hasSizeGreaterThanOrEqualTo(4).allSatisfy(attack ->
                Assertions.assertThat(attack.victimSideLife()).hasValue(1));
    }

    /**
     * A body killed this tick can still be written as dealing a blow on it after its death - a blow
     * landing on the same tick - and a blow can land on it after. Both are of the life that just
     * ended, not of the next one.
     */
    @Test
    @DisplayName("a hit by Alice, or on her, written after her death on the same tick is of the life that ended")
    void aHitAfterADeathOnItsTickIsOfTheLifeThatEnded() {
        tick.set(7_000L);
        recorder.died(Players.ALICE);
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        damage.onEntityDamageByEntity(hit(bob, alice, 4.0D));
        tick.set(7_001L);
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));

        Assertions.assertThat(attacksOnBob()).filteredOn(attack -> attack.answeringAttacker().equals(Optional.of(Players.ALICE)))
                .extracting(attack -> attack.attackerLife().orElse(-1))
                .as("on the tick she died, then the next").containsExactly(0, 1);
        AttackDto onAlice = fights.getFightsByVictim(Players.ALICE).iterator().next().attacks().stream()
                .filter(attack -> attack.victimUniqueIdentifier().equals(Players.ALICE)).findFirst().orElseThrow();
        Assertions.assertThat(onAlice.victimSideLife()).hasValue(0);
    }

    @Test
    @DisplayName("a hit nobody answers for is of this life: there is nobody whose life it could be of")
    void aHitNobodyAnswersForIsOfThisLife() {
        damage.onEntityDamage(hazard(bob, "cactus", 1.0D));

        Assertions.assertThat(attackerLivesOnBob()).containsExactly(0);
    }

    @Test
    @DisplayName("every hit the recorder writes says the life of each side: none comes out unrecorded")
    void everyWrittenHitIsRecorded() {
        damage.onEntityDamageByEntity(hit(alice, bob, 4.0D));
        damage.onEntityDamage(hazard(bob, "cactus", 1.0D));
        damage.onEntityDamageByEntity(thrown(Snowball.class, alice, bob, 0.0D));
        damage.onEntityDamageByEntity(blastOf(alice, bob, 6.0D));
        listener.onFish(pull(alice, bob));
        recorder.recordUnattributedDeath(bob);

        Assertions.assertThat(attacksOnBob()).hasSizeGreaterThanOrEqualTo(5).allSatisfy(attack -> {
            Assertions.assertThat(attack.attackerLife()).as("recorded").isPresent();
            Assertions.assertThat(attack.victimSideLife()).as("recorded").isPresent();
        });
    }

    private Wolf wolfOf(Player owner) {
        UUID ownerId = owner.getUniqueId();
        Wolf rex = Mockito.mock(Wolf.class);
        Mockito.when(rex.getUniqueId()).thenReturn(UUID.fromString("0d09f00d-0000-4000-8000-00000000d09f"));
        Mockito.when(rex.getOwner()).thenReturn(owner);
        Mockito.when(rex.getOwnerUniqueId()).thenReturn(ownerId);
        Mockito.when(rex.getWorld()).thenReturn(world);
        Mockito.when(rex.getLocation()).thenReturn(new Location(world, 11.0D, 64.0D, 10.0D));
        Mockito.when(rex.getType()).thenReturn(EntityType.WOLF);
        return rex;
    }

    private static EntityDamageByEntityEvent kickOf(Player attacker, Wolf pet) {
        EntityDamageByEntityEvent kick = damageEvent();
        Mockito.when(kick.getEntity()).thenReturn(pet);
        Mockito.when(kick.getDamager()).thenReturn(attacker);
        Mockito.when(kick.getFinalDamage()).thenReturn(4.0D);
        return kick;
    }

    private static EntityDamageByEntityEvent biteOf(Wolf pet, Player victim) {
        EntityDamageByEntityEvent bite = damageEvent();
        Mockito.when(bite.getEntity()).thenReturn(victim);
        Mockito.when(bite.getDamager()).thenReturn(pet);
        Mockito.when(bite.getFinalDamage()).thenReturn(2.0D);
        return bite;
    }

    private List<AttackDto> attacksOnBob() {
        FightDto fight = fights.getFightsByVictim(Players.BOB).iterator().next();
        return CaseAttribution.attacksInvolving(fight, Players.BOB);
    }

    private static PlayerFishEvent pull(Player fisher, Player caught) {
        PlayerFishEvent event = Mockito.mock(PlayerFishEvent.class);
        Mockito.when(event.getState()).thenReturn(PlayerFishEvent.State.CAUGHT_ENTITY);
        Mockito.when(event.getPlayer()).thenReturn(fisher);
        Mockito.when(event.getCaught()).thenReturn(caught);
        Mockito.when(event.getHand()).thenReturn(EquipmentSlot.HAND);
        return event;
    }

    private static EntityDamageByEntityEvent hit(Player attacker, Player victim, double damage) {
        EntityDamageByEntityEvent event = damageEvent();
        Mockito.when(event.getEntity()).thenReturn(victim);
        Mockito.when(event.getDamager()).thenReturn(attacker);
        Mockito.when(event.getFinalDamage()).thenReturn(damage);
        return event;
    }

    /** {@code event} as a blow that carried {@code carried} and had all of it taken off before it landed. */
    private static EntityDamageByEntityEvent stopped(EntityDamageByEntityEvent event, double carried) {
        Mockito.when(event.getDamage()).thenReturn(carried);
        return event;
    }

    private <T extends Projectile> EntityDamageByEntityEvent thrown(Class<T> kind, Player thrower, Player victim, double damage) {
        T projectile = Mockito.mock(kind);
        Mockito.when(projectile.getUniqueId()).thenReturn(UUID.randomUUID());
        Mockito.when(projectile.getShooter()).thenReturn(thrower);
        Mockito.when(projectile.getLocation()).thenReturn(new Location(world, 12.0D, 65.0D, 10.0D));
        EntityDamageByEntityEvent event = damageEvent();
        Mockito.when(event.getEntity()).thenReturn(victim);
        Mockito.when(event.getDamager()).thenReturn(projectile);
        Mockito.when(event.getFinalDamage()).thenReturn(damage);
        return event;
    }

    /**
     * Damage of a Minecraft damage type. The type itself cannot be built or mocked without a
     * server - its constants read the registry as the class loads - so the source carries the key
     * as its description and {@link #hazardOf} reads it the way {@code Hazards.of} reads the type.
     */
    private static EntityDamageEvent hazard(Player victim, String damageType, double damage) {
        DamageSource source = Mockito.mock(DamageSource.class);
        Mockito.when(source.toString()).thenReturn(damageType);
        EntityDamageEvent event = Mockito.mock(EntityDamageEvent.class);
        Mockito.when(event.getEntity()).thenReturn(victim);
        Mockito.when(event.getDamageSource()).thenReturn(source);
        Mockito.when(event.getFinalDamage()).thenReturn(damage);
        return event;
    }

    /** A bed or anchor blowing up beside the victim, from the block at {@code from}. */
    private static EntityDamageEvent blastFrom(Player victim, Location from) {
        EntityDamageEvent event = hazard(victim, SetOffBlasts.DAMAGE_TYPE, 12.0D);
        DamageSource source = event.getDamageSource();
        Mockito.when(source.getDamageLocation()).thenReturn(from);
        return event;
    }

    private static Optional<Hazard> hazardOf(DamageSource source) {
        return Hazard.ofDamageType(source.toString());
    }

    private static ProjectileHitEvent burst(Player thrower) {
        WindCharge windCharge = Mockito.mock(WindCharge.class);
        Mockito.when(windCharge.getShooter()).thenReturn(thrower);
        ProjectileHitEvent event = Mockito.mock(ProjectileHitEvent.class);
        Mockito.when(event.getEntity()).thenReturn(windCharge);
        return event;
    }

    private static EntityKnockbackByEntityEvent blast(Player thrower, Player victim, Vector knockback) {
        EntityKnockbackByEntityEvent event = Mockito.mock(EntityKnockbackByEntityEvent.class);
        Mockito.when(event.getCause()).thenReturn(EntityKnockbackEvent.Cause.EXPLOSION);
        Mockito.when(event.getHitBy()).thenReturn(thrower);
        Mockito.when(event.getEntity()).thenReturn(victim);
        Mockito.when(event.getKnockback()).thenReturn(knockback);
        return event;
    }

    /** A knockback with nobody named on it, as a plain hit's is. */
    private static EntityKnockbackEvent knockback(Player victim, Vector knockback) {
        EntityKnockbackEvent event = Mockito.mock(EntityKnockbackEvent.class);
        Mockito.when(event.getCause()).thenReturn(EntityKnockbackEvent.Cause.ENTITY_ATTACK);
        Mockito.when(event.getEntity()).thenReturn(victim);
        Mockito.when(event.getKnockback()).thenReturn(knockback);
        return event;
    }

    private void standsAt(Player player, double x, double z) {
        Mockito.when(player.getLocation()).thenReturn(new Location(world, x, 64.0D, z, 90.0F, -15.0F));
    }

    private static World world() {
        World world = Mockito.mock(World.class);
        Mockito.when(world.getUID()).thenReturn(Players.OVERWORLD);
        return world;
    }

    private Player player(UUID id, double x, double y, double z) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        Mockito.when(player.getWorld()).thenReturn(world);
        Mockito.when(player.getLocation()).thenReturn(new Location(world, x, y, z, 90.0F, -15.0F));
        Mockito.when(player.getInventory()).thenReturn(Mockito.mock(PlayerInventory.class));
        Mockito.when(((LivingEntity) player).isOnGround()).thenReturn(true);
        // A mock answers 0.0, which taken() reads as health it cannot read; a living player has health.
        Mockito.when(player.getHealth()).thenReturn(20.0D);
        return player;
    }

    private Server server(Player... players) {
        Server server = Mockito.mock(Server.class);
        for (Player player : players) {
            UUID id = player.getUniqueId();
            Mockito.when(server.getPlayer(id)).thenReturn(player);
            Mockito.when(server.getEntity(id)).thenReturn(player);
            Mockito.when(world.getEntity(id)).thenReturn(player);
        }
        return server;
    }

    private static InvestigationLifecycleSettings configWithFightDistance(int fightMaxDistanceBlocks) {
        return new InvestigationLifecycleSettings(30, 2, 1, 1, "%case%", 15, 10, 0.0D, 30, 30, 0.8D, false, fightMaxDistanceBlocks,
                1.5D, 1.0D, 10, 64, 1024, 32.0D, false, 10, 5, 1.0D, 10, true);
    }

    private static InvestigationLifecycleSettings config(int hazardWindowSeconds) {
        return config(hazardWindowSeconds, 30);
    }

    private static InvestigationLifecycleSettings config(int hazardWindowSeconds, int fightTimeoutSeconds) {
        return new InvestigationLifecycleSettings(30, 2, 1, 1, "%case%", 15, 10, 0.0D, fightTimeoutSeconds, 30, 0.8D, false, 100,
                1.5D, 1.0D, 10, 64, 1024, 32.0D, false, 10, hazardWindowSeconds, 1.0D, 10, true);
    }
}
