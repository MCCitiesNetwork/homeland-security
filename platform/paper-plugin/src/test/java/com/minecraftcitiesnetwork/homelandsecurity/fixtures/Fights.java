package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightDtoImp;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Builds fights out of the production attack types.
 * <p>
 * Deliberately not hand-rolled stubs. {@code DeathCause} and {@code SelfDefenceResolver} both branch
 * on {@code instanceof}, and the real types nest - a projectile hit is a {@code ProjectileAttackDto}
 * and an {@code AttackerAttackDto} at once. A test double declared as
 * {@code implements AttackerAttackDto} would be a shape production never builds, so the test would
 * pass green while exercising a branch the real code cannot reach.
 * <p>
 * Every hit advances a fixed clock by one second and is stamped where the pen currently is, so list
 * order and timestamp order agree unless a test deliberately breaks them.
 * <p>
 * Every hit is recorded with the life of each side, as the recorder writes it: each player's life is
 * how many times they have died before it, counting the blows that killed them in this fight and the
 * deaths {@link #diedUnseen} adds. The answerer's life is the one they are in, unless
 * {@link #ofAnEarlierLife} or {@link #leftBehind} says the harm was begun that many deaths back; the
 * victim side's is the one they are in, unless {@link #whileItsOwnerIsDead} says it landed on the life
 * that had just ended. A fight stored before lives were kept is built with {@link #livesNotRecorded},
 * and one hit with {@link #notRecorded}.
 */
public final class Fights {

    /** Fixed and far from both zero and now, so a timestamp defaulting to either is visible. */
    private static final long CLOCK_START_MS = 1_735_689_600_000L;

    private static final byte[] SWORD = {1, 2, 3};
    private static final byte[] BOW = {4, 5, 6};
    private static final byte[] ARROW = {7, 8, 9};
    private static final byte[] ROD = {10, 11, 12};

    private final List<AttackDto> attacks = new ArrayList<>();
    private final List<Told> notices = new ArrayList<>();
    private final Map<Integer, Integer> begunDeathsBack = new HashMap<>();
    private final Map<Integer, Integer> landedOnTheLifeThatEnded = new HashMap<>();
    private final Map<Integer, List<UUID>> unseenDeathsBefore = new HashMap<>();
    private final Set<Integer> notRecorded = new HashSet<>();
    private boolean livesRecorded = true;
    private final Set<UUID> involved = new LinkedHashSet<>();

    private long clockMs = CLOCK_START_MS;
    private UUID world = Players.OVERWORLD;
    private double penX;
    private double penY = 64;
    private double penZ;

    private Fights() {
    }

    public static Fights fight() {
        return new Fights();
    }

    /** Moves the pen. Subsequent hits land here until it is moved again. */
    public Fights at(double x, double y, double z) {
        this.penX = x;
        this.penY = y;
        this.penZ = z;
        return this;
    }

    public Fights inWorld(UUID world) {
        this.world = world;
        return this;
    }

    public Fights melee(UUID attacker, UUID victim) {
        return weapon(attacker, victim, true, false);
    }

    public Fights kill(UUID attacker, UUID victim) {
        return weapon(attacker, victim, true, true);
    }

    /** A landed melee hit for a stated amount, for rules that weigh how much somebody did. */
    public Fights meleeFor(UUID attacker, UUID victim, double damage) {
        return weapon(attacker, victim, true, false, damage);
    }

    /**
     * A landed melee hit stamped at an explicit instant, leaving the clock alone - for tests that
     * make list order defy timestamp order. The stamp survives only to whole seconds:
     * {@code TimestampDto} stores no milliseconds.
     */
    public Fights meleeAt(long epochMilli, UUID attacker, UUID victim) {
        return weaponAt(epochMilli, attacker, victim, false);
    }

    /** A killing blow stamped at an explicit instant; the timestamp caveats of {@link #meleeAt}. */
    public Fights killAt(long epochMilli, UUID attacker, UUID victim) {
        return weaponAt(epochMilli, attacker, victim, true);
    }

    /** A landed blow with an empty hand, which leaves no weapon behind. */
    public Fights punch(UUID attacker, UUID victim) {
        attacks.add(WeaponAttackDto.of(tick(), attacker, victim, pen(), true, 1.0, false, new byte[0]));
        involved.add(attacker);
        involved.add(victim);
        return this;
    }

    /** A killing blow for a stated amount. */
    public Fights killFor(UUID attacker, UUID victim, double damage) {
        return weapon(attacker, victim, true, true, damage);
    }

    /** Moves the clock on without recording anything, so the next hit lands after a lull. */
    public Fights pause(long seconds) {
        clockMs += seconds * 1_000L;
        return this;
    }

    public Fights shot(UUID attacker, UUID victim) {
        return projectile(attacker, victim, true, false);
    }

    public Fights shotKill(UUID attacker, UUID victim) {
        return projectile(attacker, victim, true, true);
    }

    /** A swing that reached somebody and took nothing off them: a shield held up, as production records one. */
    public Fights blocked(UUID attacker, UUID victim) {
        return weapon(attacker, victim, false, false);
    }

    /**
     * A landed arrow written with no shooter on it, as production writes one whose archer had left
     * the world before it landed, and who still answers for it.
     */
    public Fights anonymousShotFor(UUID archer, UUID victim) {
        AttackDto shot = AnonymousProjectileAttackDto.of(tick(), victim, pen(), true, 5.0, false, BOW, ARROW, 14.5, 30.0, -10.0);
        ((RecordedAttack) shot).answers(archer, victim, Lawfulness.CRIME);
        attacks.add(shot);
        involved.add(victim);
        return this;
    }

    /** A projectile recorded against someone it did not land on. */
    public Fights miss(UUID attacker, UUID victim) {
        return projectile(attacker, victim, false, false);
    }

    /**
     * A landed projectile hit with stated shot geometry, for the replay that reconstructs the
     * shooter's position out of the recorded angles and range.
     */
    public Fights shotFrom(UUID attacker, UUID victim, double distance, double yaw, double pitch) {
        return projectileFrom(attacker, victim, false, distance, yaw, pitch);
    }

    /** As {@link #shotFrom}, but the killing blow. */
    public Fights shotKillFrom(UUID attacker, UUID victim, double distance, double yaw, double pitch) {
        return projectileFrom(attacker, victim, true, distance, yaw, pitch);
    }

    /**
     * A fishing rod pulling somebody, as production records it: a shot that did no damage, filed
     * as not having hit. It does not count toward blame, and it does count as having started
     * something with them.
     */
    public Fights pull(UUID attacker, UUID victim) {
        attacks.add(ProjectileAttackDto.of(
                tick(), attacker, victim, pen(), false, 0.0, false, ROD, new byte[0], 5.5, 120.0, -20.0));
        involved.add(attacker);
        involved.add(victim);
        return this;
    }

    /** Damage a hazard dealt to somebody this attacker had put in its way, with the rod. */
    public Fights hazard(UUID attacker, UUID victim, Hazard hazard, double damage) {
        return hazard(attacker, victim, hazard, damage, false);
    }

    /** As {@link #hazard}, but the damage that killed them. */
    public Fights hazardKill(UUID attacker, UUID victim, Hazard hazard, double damage) {
        return hazard(attacker, victim, hazard, damage, true);
    }

    /** A fall nobody is answerable for, as production records damage with no attacker. */
    public Fights fall(UUID victim, double damage) {
        attacks.add(AnonymousAttackDto.of(tick(), victim, pen(), true, damage, false));
        involved.add(victim);
        return this;
    }

    /** A fall nobody is answerable for that killed them. */
    public Fights fallKill(UUID victim, double damage) {
        attacks.add(AnonymousAttackDto.of(tick(), victim, pen(), true, damage, true));
        involved.add(victim);
        return this;
    }

    /** A pet's bite, recorded under the pet and answered for by its owner, as production records one. */
    public Fights petBite(UUID pet, UUID owner, UUID victim, double damage) {
        return petAttack(pet, owner, victim, damage, false);
    }

    /** As {@link #petBite}, but the bite that killed them. */
    public Fights petKill(UUID pet, UUID owner, UUID victim, double damage) {
        return petAttack(pet, owner, victim, damage, true);
    }

    /** As {@link #petBite}, but no crime as it landed: the owner's duel with the victim, say. */
    public Fights lawfulPetBite(UUID pet, UUID owner, UUID victim, double damage) {
        return petAttack(pet, owner, victim, damage, false, Lawfulness.DUEL);
    }

    private Fights petAttack(UUID pet, UUID owner, UUID victim, double damage, boolean wasLethal) {
        return petAttack(pet, owner, victim, damage, wasLethal, Lawfulness.CRIME);
    }

    private Fights petAttack(UUID pet, UUID owner, UUID victim, double damage, boolean wasLethal, Lawfulness lawful) {
        WeaponAttackDto bite = WeaponAttackDto.of(tick(), pet, victim, pen(), true, damage, wasLethal, new byte[0]);
        ((RecordedAttack) bite).answers(owner, victim, lawful);
        attacks.add(bite);
        involved.add(pet);
        involved.add(victim);
        return this;
    }

    /** A player's hit on somebody's pet: recorded on the pet, and landing on its owner's side. */
    public Fights hitOnPet(UUID attacker, UUID pet, UUID owner) {
        return hitOnPet(attacker, pet, owner, false);
    }

    /** As {@link #hitOnPet}, but the hit that killed the pet. */
    public Fights petKilled(UUID attacker, UUID pet, UUID owner) {
        return hitOnPet(attacker, pet, owner, true);
    }

    private Fights hitOnPet(UUID attacker, UUID pet, UUID owner, boolean wasLethal) {
        WeaponAttackDto hit = WeaponAttackDto.of(tick(), attacker, pet, pen(), true, 4.0, wasLethal, SWORD);
        ((RecordedAttack) hit).answers(attacker, owner, Lawfulness.CRIME);
        attacks.add(hit);
        involved.add(attacker);
        involved.add(pet);
        return this;
    }

    /** A hit inside a duel: no crime as it landed, nobody's to answer for, and it opens no exchange. */
    public Fights lawfulHitFor(UUID attacker, UUID victim, double damage) {
        return lawfulAttack(attacker, victim, damage, false, Lawfulness.DUEL);
    }

    /** As {@link #lawfulHitFor}, but the hit that killed them. */
    public Fights lawfulKillFor(UUID attacker, UUID victim, double damage) {
        return lawfulAttack(attacker, victim, damage, true, Lawfulness.DUEL);
    }

    /** A hit on somebody who had consented to being killed: lawful, and it opens the exchange. */
    public Fights consentHitFor(UUID attacker, UUID victim, double damage) {
        return lawfulAttack(attacker, victim, damage, false, Lawfulness.CONSENT);
    }

    /** A lawful hit stored before the reason was kept (V9 to V12). */
    public Fights unknownHitFor(UUID attacker, UUID victim, double damage) {
        return lawfulAttack(attacker, victim, damage, false, Lawfulness.UNKNOWN);
    }

    /** A hit that was no crime as it landed, for the reason given. */
    public Fights lawfulAttackFor(UUID attacker, UUID victim, double damage, Lawfulness why) {
        return lawfulAttack(attacker, victim, damage, false, why);
    }

    /** As {@link #lawfulPetBite}, for the reason given. */
    public Fights lawfulPetBiteFor(UUID pet, UUID owner, UUID victim, double damage, Lawfulness why) {
        return petAttack(pet, owner, victim, damage, false, why);
    }

    private Fights lawfulAttack(UUID attacker, UUID victim, double damage, boolean wasLethal, Lawfulness why) {
        WeaponAttackDto hit = WeaponAttackDto.of(tick(), attacker, victim, pen(), true, damage, wasLethal, SWORD);
        ((RecordedAttack) hit).answers(attacker, victim, why);
        attacks.add(hit);
        involved.add(attacker);
        involved.add(victim);
        return this;
    }

    /** The blast of TNT somebody lit: no attacker of its own, and the lighter answers for it. */
    public Fights blastFor(UUID lighter, UUID victim, double damage) {
        return blast(lighter, victim, damage, false);
    }

    /** As {@link #blastFor}, but the blast that killed them. */
    public Fights blastKillFor(UUID lighter, UUID victim, double damage) {
        return blast(lighter, victim, damage, true);
    }

    /** Thorns armour hurting whoever struck its wearer: no attacker of its own, and nobody answers. */
    public Fights thornsFor(UUID wearer, UUID victim, double damage) {
        EntityAttackDto pricked = EntityAttackDto.of(tick(), victim, pen(), true, damage, false, "THORNS");
        ((RecordedAttack) pricked).answeredByNobody(victim, Lawfulness.CRIME);
        attacks.add(pricked);
        involved.add(victim);
        return this;
    }

    /** Thorns as rows written before it was nobody's hold it: its wearer answering. */
    public Fights storedThornsFor(UUID wearer, UUID victim, double damage) {
        EntityAttackDto pricked = EntityAttackDto.of(tick(), victim, pen(), true, damage, false, "THORNS");
        ((RecordedAttack) pricked).answers(wearer, victim, Lawfulness.CRIME);
        attacks.add(pricked);
        involved.add(victim);
        return this;
    }

    /** A lingering cloud somebody's potion spread killing them: no attacker of its own, and the thrower answers. */
    public Fights cloudKillFor(UUID thrower, UUID victim, double damage) {
        EntityAttackDto cloud = EntityAttackDto.of(tick(), victim, pen(), true, damage, true, "AREA_EFFECT_CLOUD");
        ((RecordedAttack) cloud).answers(thrower, victim, Lawfulness.CRIME);
        attacks.add(cloud);
        involved.add(victim);
        return this;
    }

    private Fights blast(UUID lighter, UUID victim, double damage, boolean wasLethal) {
        EntityAttackDto blast = EntityAttackDto.of(tick(), victim, pen(), true, damage, wasLethal, "TNT");
        ((RecordedAttack) blast).answers(lighter, victim, Lawfulness.CRIME);
        attacks.add(blast);
        involved.add(victim);
        return this;
    }

    public Fights mobHitFor(UUID victim, String entityType, double damage) {
        return entity(victim, entityType, true, false, damage);
    }

    public Fights mobKillFor(UUID victim, String entityType, double damage) {
        return entity(victim, entityType, true, true, damage);
    }

    public Fights mobHit(UUID victim, String entityType) {
        return entity(victim, entityType, true, false);
    }

    public Fights mobKill(UUID victim, String entityType) {
        return entity(victim, entityType, true, true);
    }

    /**
     * A killing blow recorded as not having landed. Nonsense as gameplay, but the two rule classes
     * disagree about it, so the suite has to be able to build one.
     */
    public Fights lethalMiss(UUID attacker, UUID victim) {
        return weapon(attacker, victim, false, true);
    }

    /**
     * A killing blow that names an attacker and that the recorder was told nobody answers for. A
     * row stored since answers were kept can say this; one stored before says nothing.
     */
    public Fights killNobodyAnswersFor(UUID attacker, UUID victim, double damage) {
        AttackDto blow = WeaponAttackDto.of(tick(), attacker, victim, pen(), true, damage, true, SWORD);
        ((RecordedAttack) blow).answeredByNobody(victim, Lawfulness.CRIME);
        attacks.add(blow);
        involved.add(attacker);
        involved.add(victim);
        return this;
    }

    /**
     * The hit just added is harm its answerer left behind when they died: a burn they lit, an arrow
     * in flight, landing after their death.
     */
    public Fights ofAnEarlierLife() {
        return leftBehind(1);
    }

    /** The hit just added is harm begun this many deaths of its answerer before it landed. */
    public Fights leftBehind(int deaths) {
        begunDeathsBack.put(attacks.size() - 1, deaths);
        return this;
    }

    /**
     * The hit just added landed on a pet while its owner was dead, so on the life that had just
     * ended, as the recorder writes it.
     */
    public Fights whileItsOwnerIsDead() {
        landedOnTheLifeThatEnded.put(attacks.size() - 1, 1);
        return this;
    }

    /**
     * The player dies where the fight does not see - their own TNT, somewhere else - before the next
     * hit: they are in their next life from then on.
     */
    public Fights diedUnseen(UUID player) {
        unseenDeathsBefore.computeIfAbsent(attacks.size(), _ -> new ArrayList<>()).add(player);
        return this;
    }

    /** The hit just added says nothing of lives, as one stored before they were kept. */
    public Fights notRecorded() {
        notRecorded.add(attacks.size() - 1);
        return this;
    }

    /** The whole fight as one stored before the life of each hit was kept. */
    public Fights livesNotRecorded() {
        this.livesRecorded = false;
        return this;
    }

    /** Appends an already-built attack, for tests that need list order to defy timestamp order. */
    public Fights raw(AttackDto attack) {
        attacks.add(attack);
        involved.add(attack.victimUniqueIdentifier());
        return this;
    }

    /** The bystander was told, as the attacker opened on the victim, that they may step in. */
    public Fights told(UUID attacker, UUID victim, UUID bystander) {
        notices.add(new Told(attacker, victim, bystander, clockMs, attacks.size(), Optional.empty()));
        return this;
    }

    /**
     * As {@link #told}, naming the lives it was told in rather than the lives each of the three is in
     * as it is told: a notice of a life that has ended, say.
     */
    public Fights toldIn(UUID attacker, int attackerLife, UUID victim, int victimLife, UUID bystander, int bystanderLife) {
        notices.add(new Told(attacker, victim, bystander, clockMs, attacks.size(),
                Optional.of(new StepInNotice.Lives(attackerLife, victimLife, bystanderLife))));
        return this;
    }

    /** A notice to give the fight, with where in its hits it was told. */
    private record Told(UUID attacker, UUID victim, UUID bystander, long at, int beforeHit, Optional<StepInNotice.Lives> lives) {

        /** The notice, telling the lives each of the three is in at that point, unless it names them. */
        StepInNotice notice(boolean livesRecorded, Map<UUID, Integer> deaths) {
            if (!livesRecorded) {
                return new StepInNotice(attacker, victim, bystander, at);
            }
            StepInNotice.Lives told = lives.orElseGet(() -> new StepInNotice.Lives(deaths.getOrDefault(attacker, 0),
                    deaths.getOrDefault(victim, 0), deaths.getOrDefault(bystander, 0)));
            return new StepInNotice(attacker, victim, bystander, at, Optional.of(told));
        }
    }

    public FightDtoImp build() {
        Map<UUID, Integer> deaths = new HashMap<>();
        List<StepInNotice> told = new ArrayList<>();
        for (int index = 0; index < attacks.size(); index++) {
            unseenDeathsBefore.getOrDefault(index, List.of()).forEach(player -> deaths.merge(player, 1, Integer::sum));
            told.addAll(noticesBefore(index, deaths));
            AttackDto attack = attacks.get(index);
            int begunBack = begunDeathsBack.getOrDefault(index, 0);
            if (livesRecorded && !notRecorded.contains(index) && attack instanceof RecordedAttack recorded
                    && recorded.attackerLife().isEmpty()) {
                int attackerLife = attack.answeringAttacker()
                        .map(attacker -> deaths.getOrDefault(attacker, 0) - begunBack)
                        .orElse(0);
                int victimSideLife = deaths.getOrDefault(attack.answeringVictim(), 0) - landedOnTheLifeThatEnded.getOrDefault(index, 0);
                if (attackerLife < 0 || victimSideLife < 0) {
                    throw new IllegalStateException("Hit " + index + " is of a life before the first: say who died first with diedUnseen");
                }
                recorded.inLives(attackerLife, victimSideLife);
            }
            if (attack.wasLethal() && attack.wasHit() && attack.victimUniqueIdentifier().equals(attack.answeringVictim())) {
                deaths.merge(attack.victimUniqueIdentifier(), 1, Integer::sum);
            }
        }
        FightDtoImp fight = new FightDtoImp(
                TimestampDto.of(CLOCK_START_MS),
                TimestampDto.of(clockMs),
                attacks,
                involved,
                UUID.nameUUIDFromBytes(("fight-" + attacks.size()).getBytes(StandardCharsets.UTF_8)));
        told.addAll(noticesBefore(attacks.size(), deaths));
        told.forEach(fight::addStepInNotice);
        return fight;
    }

    private List<StepInNotice> noticesBefore(int hit, Map<UUID, Integer> deaths) {
        return notices.stream().filter(notice -> notice.beforeHit() == hit).map(notice -> notice.notice(livesRecorded, deaths)).toList();
    }

    /** The timestamp the next recorded hit will carry. */
    public long nextTimestampMs() {
        return clockMs;
    }

    public LocationDto pen() {
        return LocationDto.of(world, penX, penY, penZ);
    }

    private Fights weapon(UUID attacker, UUID victim, boolean wasHit, boolean wasLethal) {
        return weapon(attacker, victim, wasHit, wasLethal, 4.0);
    }

    private Fights weapon(UUID attacker, UUID victim, boolean wasHit, boolean wasLethal, double damage) {
        attacks.add(WeaponAttackDto.of(tick(), attacker, victim, pen(), wasHit, damage, wasLethal, SWORD));
        involved.add(attacker);
        involved.add(victim);
        return this;
    }

    private Fights weaponAt(long epochMilli, UUID attacker, UUID victim, boolean wasLethal) {
        attacks.add(WeaponAttackDto.of(
                TimestampDto.of(epochMilli), attacker, victim, pen(), true, wasLethal ? 7.0 : 4.0, wasLethal, SWORD));
        involved.add(attacker);
        involved.add(victim);
        return this;
    }

    private Fights projectileFrom(UUID attacker, UUID victim, boolean wasLethal, double distance, double yaw, double pitch) {
        attacks.add(ProjectileAttackDto.of(
                tick(), attacker, victim, pen(), true, 6.5, wasLethal, BOW, ARROW, distance, yaw, pitch));
        involved.add(attacker);
        involved.add(victim);
        return this;
    }

    /** The bytes {@link #shotFrom} records as the bow, for asserting a reconstructed hand. */
    public static byte[] bowBytes() {
        return BOW.clone();
    }

    /** The bytes {@link #shotFrom} records as the arrow, for asserting a reconstructed shot. */
    public static byte[] arrowBytes() {
        return ARROW.clone();
    }

    /** The bytes {@link #pull} and {@link #hazard} record as the fishing rod. */
    public static byte[] rodBytes() {
        return ROD.clone();
    }

    /** The bytes every melee builder records as the sword, for asserting a reconstructed hand. */
    public static byte[] swordBytes() {
        return SWORD.clone();
    }

    private Fights projectile(UUID attacker, UUID victim, boolean wasHit, boolean wasLethal) {
        attacks.add(ProjectileAttackDto.of(
                tick(), attacker, victim, pen(), wasHit, 6.0, wasLethal, BOW, ARROW, 12.5, 45.0, -30.0));
        involved.add(attacker);
        involved.add(victim);
        return this;
    }

    private Fights hazard(UUID attacker, UUID victim, Hazard hazard, double damage, boolean wasLethal) {
        attacks.add(HazardAttackDto.of(tick(), attacker, victim, pen(), damage, wasLethal, hazard, ROD));
        involved.add(attacker);
        involved.add(victim);
        return this;
    }

    private Fights entity(UUID victim, String entityType, boolean wasHit, boolean wasLethal) {
        return entity(victim, entityType, wasHit, wasLethal, 5.0);
    }

    private Fights entity(UUID victim, String entityType, boolean wasHit, boolean wasLethal, double damage) {
        attacks.add(EntityAttackDto.of(tick(), victim, pen(), wasHit, damage, wasLethal, entityType));
        involved.add(victim);
        return this;
    }

    private TimestampDto tick() {
        TimestampDto stamp = TimestampDto.of(clockMs);
        clockMs += 1_000L;
        return stamp;
    }
}
