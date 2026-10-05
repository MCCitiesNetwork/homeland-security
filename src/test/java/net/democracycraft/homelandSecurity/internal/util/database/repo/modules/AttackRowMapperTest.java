package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.OVERWORLD;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AnonymousAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.EntityAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.Hazard;
import net.democracycraft.homelandSecurity.api.data.damage.HazardAttackDto;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.AttacksTableDaoImpl;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Saves an attack and reads it back, asserting nothing moved.
 * <p>
 * This is the shape of test that would have caught the 1970 bug in minutes. The mappers call
 * constructors with long runs of same-typed positional arguments, so a transposition compiles
 * cleanly and produces plausible-looking nonsense.
 * <p>
 * Two rules make these actually catch a swap, and both matter more than the number of cases:
 * <ul>
 *   <li><b>Every field gets a distinct value.</b> Distance 12.5, yaw 45.0, pitch -30.0 - never 0.0
 *       and never equal to each other, or a swap round-trips perfectly and the test passes.
 *   <li><b>Timestamps sit far from both zero and now.</b> The symptom of the original bug was a
 *       value defaulting to the epoch, which a timestamp near either would have hidden.
 * </ul>
 */
class AttackRowMapperTest {

    private static final UUID INVESTIGATION = UUID.fromString("0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0");
    private static final long TIMESTAMP_MS = 1_735_689_601_000L;
    private static final LocationDto LOCATION = LocationDto.of(OVERWORLD, 128.5, 64.25, -256.75);
    private static final byte[] WEAPON = {10, 20, 30};
    private static final byte[] PROJECTILE = {40, 50, 60};

    private static AttackDto roundTrip(AttackDto attack) {
        return AttackRowMapper.fromEntity(AttackRowMapper.toEntity(INVESTIGATION, attack));
    }

    @Test
    @DisplayName("a projectile attack survives the round trip")
    void projectileSurvivesTheRoundTrip() {
        ProjectileAttackDto original = ProjectileAttackDto.of(
                UUID.randomUUID(),
                TimestampDto.of(TIMESTAMP_MS),
                ALICE,
                BOB,
                LOCATION,
                true,
                7.5,
                false,
                WEAPON,
                PROJECTILE,
                12.5,
                45.0,
                -30.0);

        AttackDto read = roundTrip(original);

        assertThat(read).isInstanceOf(ProjectileAttackDto.class);
        ProjectileAttackDto projectile = (ProjectileAttackDto) read;

        assertThat(projectile.getUniqueIdentifier()).isEqualTo(original.getUniqueIdentifier());
        assertThat(projectile.getTimestamp().toEpochMilliUtc()).isEqualTo(TIMESTAMP_MS);
        assertThat(projectile.getAttackerUniqueIdentifier()).as("attacker").isEqualTo(ALICE);
        assertThat(projectile.getVictimUniqueIdentifier()).as("victim").isEqualTo(BOB);
        assertThat(projectile.wasHit()).isTrue();
        assertThat(projectile.getDamage()).isEqualTo(7.5);
        assertThat(projectile.wasLethal()).isFalse();
        assertThat(projectile.getWeaponBytes()).isEqualTo(WEAPON);
        assertThat(projectile.getProjectileBytes()).isEqualTo(PROJECTILE);
        assertThat(projectile.distanceFromTarget()).as("distance").isEqualTo(12.5);
        assertThat(projectile.yawAngleAtShot()).as("yaw").isEqualTo(45.0);
        assertThat(projectile.pitchAngleAtShot()).as("pitch").isEqualTo(-30.0);
        assertLocationSurvived(projectile);
    }

    @Test
    @DisplayName("a weapon attack survives the round trip")
    void weaponSurvivesTheRoundTrip() {
        WeaponAttackDto original = WeaponAttackDto.of(
                UUID.randomUUID(),
                TimestampDto.of(TIMESTAMP_MS),
                ALICE,
                BOB,
                LOCATION,
                true,
                4.25,
                true,
                WEAPON);

        AttackDto read = roundTrip(original);

        assertThat(read).isInstanceOf(WeaponAttackDto.class);
        WeaponAttackDto weapon = (WeaponAttackDto) read;

        assertThat(weapon.getUniqueIdentifier()).isEqualTo(original.getUniqueIdentifier());
        assertThat(weapon.getTimestamp().toEpochMilliUtc()).isEqualTo(TIMESTAMP_MS);
        assertThat(weapon.getAttackerUniqueIdentifier()).as("attacker").isEqualTo(ALICE);
        assertThat(weapon.getVictimUniqueIdentifier()).as("victim").isEqualTo(BOB);
        assertThat(weapon.wasHit()).isTrue();
        assertThat(weapon.getDamage()).isEqualTo(4.25);
        assertThat(weapon.wasLethal()).isTrue();
        assertThat(weapon.getWeaponBytes()).isEqualTo(WEAPON);
        assertLocationSurvived(weapon);
    }

    @Test
    @DisplayName("a mob attack survives the round trip")
    void entitySurvivesTheRoundTrip() {
        EntityAttackDto original = EntityAttackDto.of(
                UUID.randomUUID(),
                TimestampDto.of(TIMESTAMP_MS),
                BOB,
                LOCATION,
                true,
                5.5,
                true,
                "ZOMBIE");

        AttackDto read = roundTrip(original);

        assertThat(read).isInstanceOf(EntityAttackDto.class);
        EntityAttackDto entity = (EntityAttackDto) read;

        assertThat(entity.getUniqueIdentifier()).isEqualTo(original.getUniqueIdentifier());
        assertThat(entity.getTimestamp().toEpochMilliUtc()).isEqualTo(TIMESTAMP_MS);
        assertThat(entity.getVictimUniqueIdentifier()).as("victim").isEqualTo(BOB);
        assertThat(entity.getEntityType()).isEqualTo("ZOMBIE");
        assertThat(entity.wasHit()).isTrue();
        assertThat(entity.getDamage()).isEqualTo(5.5);
        assertThat(entity.wasLethal()).isTrue();
        assertLocationSurvived(entity);
    }

    @Test
    @DisplayName("a hazard attack survives the round trip")
    void hazardSurvivesTheRoundTrip() {
        HazardAttackDto original = HazardAttackDto.of(
                UUID.randomUUID(),
                TimestampDto.of(TIMESTAMP_MS),
                ALICE,
                BOB,
                LOCATION,
                18.5,
                true,
                Hazard.LAVA,
                WEAPON);

        AttackDto read = roundTrip(original);

        assertThat(read)
                .as("read back as a weapon attack, a fall would be reported as a melee killing")
                .isInstanceOf(HazardAttackDto.class)
                .isNotInstanceOf(WeaponAttackDto.class);
        HazardAttackDto hazard = (HazardAttackDto) read;

        assertThat(hazard.getUniqueIdentifier()).isEqualTo(original.getUniqueIdentifier());
        assertThat(hazard.getTimestamp().toEpochMilliUtc()).isEqualTo(TIMESTAMP_MS);
        assertThat(hazard.getAttackerUniqueIdentifier()).as("attacker").isEqualTo(ALICE);
        assertThat(hazard.getVictimUniqueIdentifier()).as("victim").isEqualTo(BOB);
        assertThat(hazard.wasHit()).isTrue();
        assertThat(hazard.getDamage()).isEqualTo(18.5);
        assertThat(hazard.wasLethal()).isTrue();
        assertThat(hazard.getHazard()).isEqualTo(Hazard.LAVA);
        assertThat(hazard.getCauseBytes()).isEqualTo(WEAPON);
        assertLocationSurvived(hazard);
    }

    @Test
    @DisplayName("a hazard row that names nobody reads as damage nobody dealt")
    void aHazardRowWithoutAnAttackerIsAnonymous() {
        AttacksTableDaoImpl row = AttackRowMapper.toEntity(INVESTIGATION, HazardAttackDto.of(
                UUID.randomUUID(), TimestampDto.of(TIMESTAMP_MS), ALICE, BOB, LOCATION,
                18.5, true, Hazard.FALL, WEAPON));
        AttacksTableDaoImpl withoutAttacker = AttacksTableDaoImpl.builder()
                .uniqueIdentifier(row.getUniqueIdentifier())
                .investigationUniqueIdentifier(row.getInvestigationUniqueIdentifier())
                .damageType(row.getDamageType())
                .timestampEpochMs(row.getTimestampEpochMs())
                .victimUniqueIdentifier(row.getVictimUniqueIdentifier())
                .world(row.getWorld())
                .x(row.getX())
                .y(row.getY())
                .z(row.getZ())
                .wasHit(row.wasHit())
                .damage(row.getDamage())
                .wasLethal(row.wasLethal())
                .damagerEntityType(row.getDamagerEntityType())
                .build();

        AttackDto read = AttackRowMapper.fromEntity(withoutAttacker);

        assertThat(read).isInstanceOf(AnonymousAttackDto.class);
        assertThat(read.getDamage()).isEqualTo(18.5);
        assertThat(read.wasLethal()).isTrue();
        assertLocationSurvived(read);
    }

    @Test
    @DisplayName("the attacker and victim are not transposed")
    void theAttackerAndVictimAreNotTransposed() {
        // Two UUIDs sitting next to each other in a thirteen-argument call. The whole point.
        WeaponAttackDto original = WeaponAttackDto.of(
                UUID.randomUUID(), TimestampDto.of(TIMESTAMP_MS), ALICE, BOB, LOCATION,
                true, 1.0, false, WEAPON);

        WeaponAttackDto read = (WeaponAttackDto) roundTrip(original);

        assertThat(read.getAttackerUniqueIdentifier())
                .as("ALICE struck BOB; reading it back the other way round would blame the victim")
                .isEqualTo(ALICE);
        assertThat(read.getVictimUniqueIdentifier()).isEqualTo(BOB);
    }

    @Test
    @DisplayName("a missed projectile keeps its flags")
    void aMissKeepsItsFlags() {
        ProjectileAttackDto original = ProjectileAttackDto.of(
                UUID.randomUUID(), TimestampDto.of(TIMESTAMP_MS), ALICE, BOB, LOCATION,
                false, 0.0, false, WEAPON, PROJECTILE, 3.5, 90.0, 15.0);

        AttackDto read = roundTrip(original);

        assertThat(read.wasHit()).as("a miss must not come back as a hit; it would make ALICE a suspect").isFalse();
        assertThat(read.wasLethal()).isFalse();
    }

    private static void assertLocationSurvived(AttackDto attack) {
        LocationDto location = attack.getLocation();
        assertThat(location.world()).as("world").isEqualTo(OVERWORLD);
        assertThat(location.x()).as("x").isEqualTo(128.5);
        assertThat(location.y()).as("y").isEqualTo(64.25);
        assertThat(location.z()).as("z").isEqualTo(-256.75);
    }
}
