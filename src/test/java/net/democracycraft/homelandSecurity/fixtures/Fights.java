package net.democracycraft.homelandSecurity.fixtures;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AnonymousAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.EntityAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import net.democracycraft.homelandSecurity.api.data.damage.HazardAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import net.democracycraft.homelandSecurity.internal.data.damage.FightDtoImp;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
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
 */
public final class Fights {

    /** Fixed and far from both zero and now, so a timestamp defaulting to either is visible. */
    private static final long CLOCK_START_MS = 1_735_689_600_000L;

    private static final byte[] SWORD = {1, 2, 3};
    private static final byte[] BOW = {4, 5, 6};
    private static final byte[] ARROW = {7, 8, 9};
    private static final byte[] ROD = {10, 11, 12};

    private final List<AttackDto> attacks = new ArrayList<>();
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

    /** Appends an already-built attack, for tests that need list order to defy timestamp order. */
    public Fights raw(AttackDto attack) {
        attacks.add(attack);
        involved.add(attack.getVictimUniqueIdentifier());
        return this;
    }

    public FightDtoImp build() {
        return new FightDtoImp(
                TimestampDto.of(CLOCK_START_MS),
                TimestampDto.of(clockMs),
                attacks,
                involved,
                UUID.nameUUIDFromBytes(("fight-" + attacks.size()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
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
        attacks.add(EntityAttackDto.of(tick(), victim, pen(), wasHit, 5.0, wasLethal, entityType));
        involved.add(victim);
        return this;
    }

    private TimestampDto tick() {
        TimestampDto stamp = TimestampDto.of(clockMs);
        clockMs += 1_000L;
        return stamp;
    }
}
