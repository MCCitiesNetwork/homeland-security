package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;

import java.util.List;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Hazard;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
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
    private static final LocationDto LOCATION = LocationDto.of(Players.OVERWORLD, 128.5, 64.25, -256.75);
    private static final byte[] WEAPON = {10, 20, 30};
    private static final byte[] PROJECTILE = {40, 50, 60};

    private static AttackDto roundTrip(AttackDto attack) {
        return AttackRowMapper.fromEntity(AttackRowMapper.toEntity(INVESTIGATION, attack, 3));
    }

    @Test
    @DisplayName("a projectile attack survives the round trip")
    void projectileSurvivesTheRoundTrip() {
        ProjectileAttackDto original = ProjectileAttackDto.of(
                UUID.randomUUID(),
                TimestampDto.of(TIMESTAMP_MS),
                Players.ALICE,
                Players.BOB,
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

        Assertions.assertThat(read).isInstanceOf(ProjectileAttackDto.class);
        ProjectileAttackDto projectile = (ProjectileAttackDto) read;

        Assertions.assertThat(projectile.uniqueIdentifier()).isEqualTo(original.uniqueIdentifier());
        Assertions.assertThat(projectile.timestamp().toEpochMilliUtc()).isEqualTo(TIMESTAMP_MS);
        Assertions.assertThat(projectile.attackerUniqueIdentifier()).as("attacker").isEqualTo(Players.ALICE);
        Assertions.assertThat(projectile.victimUniqueIdentifier()).as("victim").isEqualTo(Players.BOB);
        Assertions.assertThat(projectile.wasHit()).isTrue();
        Assertions.assertThat(projectile.damage()).isEqualTo(7.5);
        Assertions.assertThat(projectile.wasLethal()).isFalse();
        Assertions.assertThat(projectile.weaponBytes()).isEqualTo(WEAPON);
        Assertions.assertThat(projectile.projectileBytes()).isEqualTo(PROJECTILE);
        Assertions.assertThat(projectile.distanceFromTarget()).as("distance").isEqualTo(12.5);
        Assertions.assertThat(projectile.yawAngleAtShot()).as("yaw").isEqualTo(45.0);
        Assertions.assertThat(projectile.pitchAngleAtShot()).as("pitch").isEqualTo(-30.0);
        assertLocationSurvived(projectile);
    }

    @Test
    @DisplayName("a shot carried on into the fight that goes on after a death is the same shot under an id of its own")
    void aCopiedShotKeepsEverythingButItsId() {
        // What a carried-on fight holds: every hit copied the way a stored one is read back. A shot
        // is the longest constructor, so a swapped argument shows here first.
        ProjectileAttackDto original = ProjectileAttackDto.of(
                UUID.fromString("5a4b3c2d-1e0f-4a9b-8c7d-6e5f4a3b2c1d"),
                TimestampDto.of(TIMESTAMP_MS),
                Players.ALICE,
                Players.BOB,
                LOCATION,
                true,
                6.75,
                false,
                WEAPON,
                PROJECTILE,
                17.25,
                -112.5,
                22.5);
        ((RecordedAttack) original).answers(Players.CARL, Players.DANA, Lawfulness.CONSENT);
        ((RecordedAttack) original).inLives(4, 7);

        AttackDto copied = AttackRowMapper.copy(original);

        Assertions.assertThat(copied).isInstanceOf(ProjectileAttackDto.class);
        ProjectileAttackDto shot = (ProjectileAttackDto) copied;
        Assertions.assertThat(shot.uniqueIdentifier()).as("an id of its own").isNotEqualTo(original.uniqueIdentifier());
        Assertions.assertThat(shot.timestamp().toEpochMilliUtc()).isEqualTo(TIMESTAMP_MS);
        Assertions.assertThat(shot.attackerUniqueIdentifier()).as("attacker").isEqualTo(Players.ALICE);
        Assertions.assertThat(shot.victimUniqueIdentifier()).as("victim").isEqualTo(Players.BOB);
        Assertions.assertThat(shot.wasHit()).as("hit").isTrue();
        Assertions.assertThat(shot.damage()).as("damage").isEqualTo(6.75);
        Assertions.assertThat(shot.wasLethal()).as("lethal").isFalse();
        Assertions.assertThat(shot.weaponBytes()).as("bow").isEqualTo(WEAPON);
        Assertions.assertThat(shot.projectileBytes()).as("arrow").isEqualTo(PROJECTILE);
        Assertions.assertThat(shot.distanceFromTarget()).as("distance").isEqualTo(17.25);
        Assertions.assertThat(shot.yawAngleAtShot()).as("yaw").isEqualTo(-112.5);
        Assertions.assertThat(shot.pitchAngleAtShot()).as("pitch").isEqualTo(22.5);
        Assertions.assertThat(shot.answeringAttacker()).as("who answers").contains(Players.CARL);
        Assertions.assertThat(shot.answeringVictim()).as("whose side").isEqualTo(Players.DANA);
        Assertions.assertThat(shot.lawfulness()).as("why it was lawful").isEqualTo(Lawfulness.CONSENT);
        Assertions.assertThat(shot.attackerLife()).as("its shooter's life").hasValue(4);
        Assertions.assertThat(shot.victimSideLife()).as("the life of its victim's side").hasValue(7);
        assertLocationSurvived(shot);
    }

    @Test
    @DisplayName("the life of each side survives the row, each in its own column")
    void theLivesSurviveTheRow() {
        for (int life = 0; life <= 3; life++) {
            WeaponAttackDto swing = WeaponAttackDto.of(TimestampDto.of(TIMESTAMP_MS), Players.ALICE, Players.BOB, LOCATION, true, 4.5, false, WEAPON);
            ((RecordedAttack) swing).inLives(life, life + 5);

            AttackEntity row = AttackRowMapper.toEntity(INVESTIGATION, swing, 3);
            AttackDto read = AttackRowMapper.fromEntity(row);

            Assertions.assertThat(row.attackerLife()).isEqualTo(life);
            Assertions.assertThat(row.victimSideLife()).isEqualTo(life + 5);
            Assertions.assertThat(read.attackerLife()).hasValue(life);
            Assertions.assertThat(read.victimSideLife()).hasValue(life + 5);
        }
    }

    @Test
    @DisplayName("a hit stored before lives were kept, with a life below zero on either side, or with only one, is not recorded on either")
    void aHitFromBeforeLivesIsNotRecorded() {
        AttackEntity row = AttackRowMapper.toEntity(INVESTIGATION,
                WeaponAttackDto.of(TimestampDto.of(TIMESTAMP_MS), Players.ALICE, Players.BOB, LOCATION, true, 4.5, false, WEAPON), 3);
        AttackEntity unreadable = withLives(row, -1, 2);
        AttackEntity unreadableVictimSide = withLives(row, 2, -1);
        AttackEntity halfStored = withLives(row, 2, null);
        AttackEntity otherHalfStored = withLives(row, null, 2);

        Assertions.assertThat(row.attackerLife()).as("not recorded is a NULL").isNull();
        Assertions.assertThat(row.victimSideLife()).as("not recorded is a NULL").isNull();
        Assertions.assertThat(AttackRowMapper.fromEntity(row).attackerLife()).isEmpty();
        Assertions.assertThat(AttackRowMapper.fromEntity(row).victimSideLife()).isEmpty();
        Assertions.assertThat(unreadable.hasUnreadableLives()).isTrue();
        Assertions.assertThat(unreadableVictimSide.hasUnreadableLives()).isTrue();
        Assertions.assertThat(halfStored.hasUnreadableLives()).as("only one of the two, as a step-in notice reads it").isTrue();
        Assertions.assertThat(otherHalfStored.hasUnreadableLives()).as("only the other").isTrue();
        for (AttackEntity notRecorded : List.of(unreadable, unreadableVictimSide, halfStored, otherHalfStored)) {
            AttackDto read = AttackRowMapper.fromEntity(notRecorded);
            Assertions.assertThat(read.attackerLife()).as("both or neither").isEmpty();
            Assertions.assertThat(read.victimSideLife()).as("both or neither").isEmpty();
        }
    }

    private static AttackEntity withLives(AttackEntity row, Integer attackerLife, Integer victimSideLife) {
        return new AttackEntity(row.uniqueIdentifier(), row.investigationUuid(), row.damageType(), row.timestampEpochMs(),
                row.victimUuid(), row.world(), row.attackXLocation(), row.attackYLocation(), row.attackZLocation(), row.wasHit(),
                row.damage(), row.wasLethal(), row.attackerUuid(), row.damagerEntityType(), row.weaponBytes(), row.projectileBytes(),
                row.distance(), row.yaw(), row.pitch(), row.dealtOrder(), row.answeringAttackerUuid(), row.answeringVictimUuid(),
                row.lawfulness(), attackerLife, victimSideLife);
    }

    @Test
    @DisplayName("a weapon attack survives the round trip")
    void weaponSurvivesTheRoundTrip() {
        WeaponAttackDto original = WeaponAttackDto.of(
                UUID.randomUUID(),
                TimestampDto.of(TIMESTAMP_MS),
                Players.ALICE,
                Players.BOB,
                LOCATION,
                true,
                4.25,
                true,
                WEAPON);

        AttackDto read = roundTrip(original);

        Assertions.assertThat(read).isInstanceOf(WeaponAttackDto.class);
        WeaponAttackDto weapon = (WeaponAttackDto) read;

        Assertions.assertThat(weapon.uniqueIdentifier()).isEqualTo(original.uniqueIdentifier());
        Assertions.assertThat(weapon.timestamp().toEpochMilliUtc()).isEqualTo(TIMESTAMP_MS);
        Assertions.assertThat(weapon.attackerUniqueIdentifier()).as("attacker").isEqualTo(Players.ALICE);
        Assertions.assertThat(weapon.victimUniqueIdentifier()).as("victim").isEqualTo(Players.BOB);
        Assertions.assertThat(weapon.wasHit()).isTrue();
        Assertions.assertThat(weapon.damage()).isEqualTo(4.25);
        Assertions.assertThat(weapon.wasLethal()).isTrue();
        Assertions.assertThat(weapon.weaponBytes()).isEqualTo(WEAPON);
        assertLocationSurvived(weapon);
    }

    @Test
    @DisplayName("a mob attack survives the round trip")
    void entitySurvivesTheRoundTrip() {
        EntityAttackDto original = EntityAttackDto.of(
                UUID.randomUUID(),
                TimestampDto.of(TIMESTAMP_MS),
                Players.BOB,
                LOCATION,
                true,
                5.5,
                true,
                "ZOMBIE");

        AttackDto read = roundTrip(original);

        Assertions.assertThat(read).isInstanceOf(EntityAttackDto.class);
        EntityAttackDto entity = (EntityAttackDto) read;

        Assertions.assertThat(entity.uniqueIdentifier()).isEqualTo(original.uniqueIdentifier());
        Assertions.assertThat(entity.timestamp().toEpochMilliUtc()).isEqualTo(TIMESTAMP_MS);
        Assertions.assertThat(entity.victimUniqueIdentifier()).as("victim").isEqualTo(Players.BOB);
        Assertions.assertThat(entity.entityType()).isEqualTo("ZOMBIE");
        Assertions.assertThat(entity.wasHit()).isTrue();
        Assertions.assertThat(entity.damage()).isEqualTo(5.5);
        Assertions.assertThat(entity.wasLethal()).isTrue();
        assertLocationSurvived(entity);
    }

    @Test
    @DisplayName("a hazard attack survives the round trip")
    void hazardSurvivesTheRoundTrip() {
        HazardAttackDto original = HazardAttackDto.of(
                UUID.randomUUID(),
                TimestampDto.of(TIMESTAMP_MS),
                Players.ALICE,
                Players.BOB,
                LOCATION,
                18.5,
                true,
                Hazard.LAVA,
                WEAPON);

        AttackDto read = roundTrip(original);

        Assertions.assertThat(read)
                .as("read back as a weapon attack, a fall would be reported as a melee killing")
                .isInstanceOf(HazardAttackDto.class)
                .isNotInstanceOf(WeaponAttackDto.class);
        HazardAttackDto hazard = (HazardAttackDto) read;

        Assertions.assertThat(hazard.uniqueIdentifier()).isEqualTo(original.uniqueIdentifier());
        Assertions.assertThat(hazard.timestamp().toEpochMilliUtc()).isEqualTo(TIMESTAMP_MS);
        Assertions.assertThat(hazard.attackerUniqueIdentifier()).as("attacker").isEqualTo(Players.ALICE);
        Assertions.assertThat(hazard.victimUniqueIdentifier()).as("victim").isEqualTo(Players.BOB);
        Assertions.assertThat(hazard.wasHit()).isTrue();
        Assertions.assertThat(hazard.damage()).isEqualTo(18.5);
        Assertions.assertThat(hazard.wasLethal()).isTrue();
        Assertions.assertThat(hazard.hazard()).isEqualTo(Hazard.LAVA);
        Assertions.assertThat(hazard.causeBytes()).isEqualTo(WEAPON);
        assertLocationSurvived(hazard);
    }

    @Test
    @DisplayName("who answers for a hit, who it was on and why it was lawful all survive the row")
    void whatAHitSaidAsItLandedSurvivesTheRow() {
        // A pet's bite on somebody's pet, inside a duel: all three differ from what the hit names.
        WeaponAttackDto bite = WeaponAttackDto.of(TimestampDto.of(TIMESTAMP_MS), Players.ALICE, Players.BOB, LOCATION, true, 4.5, false, WEAPON);
        ((RecordedAttack) bite).answers(Players.CARL, Players.DANA, Lawfulness.DUEL);

        AttackDto read = roundTrip(bite);

        Assertions.assertThat(((AttackerAttackDto) read).attackerUniqueIdentifier()).as("still recorded under the pet").isEqualTo(Players.ALICE);
        Assertions.assertThat(read.answeringAttacker()).contains(Players.CARL);
        Assertions.assertThat(read.answeringVictim()).isEqualTo(Players.DANA);
        Assertions.assertThat(read.lawfulness()).isEqualTo(Lawfulness.DUEL);
    }

    @Test
    @DisplayName("an explosion nobody dealt keeps the player who lit it")
    void aBlastKeepsItsLighter() {
        EntityAttackDto blast = EntityAttackDto.of(TimestampDto.of(TIMESTAMP_MS), Players.BOB, LOCATION, true, 9.5, false, "TNT");
        ((RecordedAttack) blast).answers(Players.ALICE, Players.BOB, Lawfulness.CRIME);

        AttackDto read = roundTrip(blast);

        Assertions.assertThat(read).isNotInstanceOf(AttackerAttackDto.class);
        Assertions.assertThat(read.answeringAttacker()).contains(Players.ALICE);
    }

    @Test
    @DisplayName("Thorns stored as its wearer's reads back as nobody's: rows written before it was nobody's named the wearer")
    void storedThornsReadsAsNobodys() {
        AttackDto stored = Fights.fight().storedThornsFor(Players.BOB, Players.ALICE, 2.0D).build().attacks().iterator().next();

        AttackEntity row = AttackRowMapper.toEntity(INVESTIGATION, stored, 3);
        Assertions.assertThat(row.answeringAttackerUuid()).as("written as it was stored then").isEqualTo(Players.BOB);

        AttackDto read = AttackRowMapper.fromEntity(row);
        Assertions.assertThat(read.answeringAttacker()).isEmpty();
        Assertions.assertThat(read.answeringVictim()).isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("a hit stored before any of it was kept answers for itself, and is written back as it was read")
    void aHitFromBeforeAnswersForItself() {
        WeaponAttackDto punch = WeaponAttackDto.of(TimestampDto.of(TIMESTAMP_MS), Players.ALICE, Players.BOB, LOCATION, true, 4.5, false, WEAPON);

        AttackEntity row = AttackRowMapper.toEntity(INVESTIGATION, punch, 3);
        Assertions.assertThat(row.answeringAttackerUuid()).isNull();
        Assertions.assertThat(row.answeringVictimUuid()).isNull();
        Assertions.assertThat(row.lawfulness()).isNull();

        AttackDto read = AttackRowMapper.fromEntity(row);
        Assertions.assertThat(read.answeringAttacker()).contains(Players.ALICE);
        Assertions.assertThat(read.answeringVictim()).isEqualTo(Players.BOB);
        Assertions.assertThat(read.wasLawful()).isFalse();
    }

    @Test
    @DisplayName("a hit told nobody answers for it is written as nobody's and reads back as nobody's, not its attacker's")
    void aHitNobodyAnswersForStaysNobodys() {
        WeaponAttackDto swing = WeaponAttackDto.of(TimestampDto.of(TIMESTAMP_MS), Players.ALICE, Players.BOB, LOCATION, true, 4.5, false, WEAPON);
        ((RecordedAttack) swing).answeredByNobody(Players.BOB, Lawfulness.CRIME);
        Assertions.assertThat(swing.answeringAttacker()).isEmpty();

        AttackEntity row = AttackRowMapper.toEntity(INVESTIGATION, swing, 3);
        Assertions.assertThat(row.answeringAttackerUuid()).isNull();
        Assertions.assertThat(row.answeringVictimUuid()).as("so the row says it was told").isEqualTo(Players.BOB);
        Assertions.assertThat(row.lawfulness()).isEqualTo("CRIME");

        AttackDto read = AttackRowMapper.fromEntity(row);
        Assertions.assertThat(((AttackerAttackDto) read).attackerUniqueIdentifier()).isEqualTo(Players.ALICE);
        Assertions.assertThat(read.answeringAttacker()).isEmpty();
        Assertions.assertThat(read.answeringVictim()).isEqualTo(Players.BOB);
    }

    @Test
    @DisplayName("a shot stored before any of it was kept, with no shooter in its row, answers for nobody")
    void aShotFromBeforeWithNoShooterAnswersForNobody() {
        AttackEntity row = AttackRowMapper.toEntity(INVESTIGATION, ProjectileAttackDto.of(TimestampDto.of(TIMESTAMP_MS),
                Players.ALICE, Players.BOB, LOCATION, true, 6.5, false, WEAPON, WEAPON, 12.0, 90.0, 5.0), 3);
        AttackEntity withoutShooter = new AttackEntity(
                row.uniqueIdentifier(), row.investigationUuid(), row.damageType(), row.timestampEpochMs(),
                row.victimUuid(), row.world(), row.attackXLocation(), row.attackYLocation(),
                row.attackZLocation(), row.wasHit(), row.damage(), row.wasLethal(),
                null, row.damagerEntityType(), row.weaponBytes(), row.projectileBytes(), row.distance(), row.yaw(),
                row.pitch(), row.dealtOrder(), null, null, null, null, null);

        AttackDto read = AttackRowMapper.fromEntity(withoutShooter);

        Assertions.assertThat(read).isInstanceOf(AnonymousAttackDto.class);
        Assertions.assertThat(read.answeringAttacker()).isEmpty();
    }

    @Test
    @DisplayName("a creature's hit stored before any of it was kept answers for nobody")
    void aCreaturesHitFromBeforeAnswersForNobody() {
        EntityAttackDto bite = EntityAttackDto.of(TimestampDto.of(TIMESTAMP_MS), Players.BOB, LOCATION, true, 3.0, false, "ZOMBIE");

        AttackEntity row = AttackRowMapper.toEntity(INVESTIGATION, bite, 3);
        Assertions.assertThat(row.answeringVictimUuid()).isNull();

        AttackDto read = AttackRowMapper.fromEntity(row);
        Assertions.assertThat(read.answeringAttacker()).isEmpty();
        Assertions.assertThat(read.answeringVictim()).isEqualTo(Players.BOB);
    }

    @Test
    @DisplayName("a hazard row whose hazard column is empty reads as a hazard this version does not know")
    void aHazardRowWithNoHazardNameIsUnknown() {
        AttackEntity row = AttackRowMapper.toEntity(INVESTIGATION, HazardAttackDto.of(
                UUID.randomUUID(), TimestampDto.of(TIMESTAMP_MS), Players.ALICE, Players.BOB, LOCATION,
                18.5, true, Hazard.FALL, WEAPON), 3);
        AttackEntity withoutHazard = new AttackEntity(
                row.uniqueIdentifier(), row.investigationUuid(), row.damageType(), row.timestampEpochMs(),
                row.victimUuid(), row.world(), row.attackXLocation(), row.attackYLocation(),
                row.attackZLocation(), row.wasHit(), row.damage(), row.wasLethal(),
                row.attackerUuid(), null, row.weaponBytes(), null, null, null, null, row.dealtOrder(), null, null, null, null, null);

        Assertions.assertThat(withoutHazard.storedHazard()).isEqualTo(Hazard.UNKNOWN);
        AttackDto read = AttackRowMapper.fromEntity(withoutHazard);
        Assertions.assertThat(read).isInstanceOf(HazardAttackDto.class);
        Assertions.assertThat(((HazardAttackDto) read).hazard()).isEqualTo(Hazard.UNKNOWN);
        Assertions.assertThat(((AttackerAttackDto) read).attackerUniqueIdentifier()).as("and keeps who did it").isEqualTo(Players.ALICE);
    }

    @Test
    @DisplayName("a hazard row that names nobody reads as damage nobody dealt")
    void aHazardRowWithoutAnAttackerIsAnonymous() {
        AttackEntity row = AttackRowMapper.toEntity(INVESTIGATION, HazardAttackDto.of(
                UUID.randomUUID(), TimestampDto.of(TIMESTAMP_MS), Players.ALICE, Players.BOB, LOCATION,
                18.5, true, Hazard.FALL, WEAPON), 3);
        AttackEntity withoutAttacker = new AttackEntity(
                row.uniqueIdentifier(), row.investigationUuid(), row.damageType(), row.timestampEpochMs(),
                row.victimUuid(), row.world(), row.attackXLocation(), row.attackYLocation(),
                row.attackZLocation(), row.wasHit(), row.damage(), row.wasLethal(),
                null, row.damagerEntityType(), null, null, null, null, null, row.dealtOrder(), null, null, null, null, null);

        AttackDto read = AttackRowMapper.fromEntity(withoutAttacker);

        Assertions.assertThat(read).isInstanceOf(AnonymousAttackDto.class);
        Assertions.assertThat(read.damage()).isEqualTo(18.5);
        Assertions.assertThat(read.wasLethal()).isTrue();
        assertLocationSurvived(read);
    }

    @Test
    @DisplayName("a shot or a swing stored with no attacker reads as damage nobody dealt, under its own id")
    void aShotOrASwingWithoutAnAttackerIsAnonymous() {
        AttackDto shot = ProjectileAttackDto.of(UUID.randomUUID(), TimestampDto.of(TIMESTAMP_MS), Players.ALICE, Players.BOB,
                LOCATION, false, 0.0, false, WEAPON, PROJECTILE, 12.5, 45.0, -30.0);
        AttackDto swing = WeaponAttackDto.of(UUID.randomUUID(), TimestampDto.of(TIMESTAMP_MS), Players.ALICE, Players.BOB,
                LOCATION, true, 6.5, true, WEAPON);

        for (AttackDto original : List.of(shot, swing)) {
            AttackDto read = AttackRowMapper.fromEntity(withoutAttacker(AttackRowMapper.toEntity(INVESTIGATION, original, 3)));

            Assertions.assertThat(read).as("%s", original.getClass().getSimpleName()).isInstanceOf(AnonymousAttackDto.class);
            Assertions.assertThat(read.uniqueIdentifier()).isEqualTo(original.uniqueIdentifier());
            Assertions.assertThat(read.victimUniqueIdentifier()).isEqualTo(Players.BOB);
            Assertions.assertThat(read.wasHit()).isEqualTo(original.wasHit());
            Assertions.assertThat(read.damage()).isEqualTo(original.damage());
            Assertions.assertThat(read.wasLethal()).isEqualTo(original.wasLethal());
            Assertions.assertThat(read.answeringAttacker()).isEmpty();
            assertLocationSurvived(read);
        }
    }

    /** The row as one written before a shot with no shooter was written as nobody's: every column kept but the attacker. */
    private static AttackEntity withoutAttacker(AttackEntity row) {
        return new AttackEntity(
                row.uniqueIdentifier(), row.investigationUuid(), row.damageType(), row.timestampEpochMs(),
                row.victimUuid(), row.world(), row.attackXLocation(), row.attackYLocation(),
                row.attackZLocation(), row.wasHit(), row.damage(), row.wasLethal(),
                null, row.damagerEntityType(), row.weaponBytes(), row.projectileBytes(), row.distance(), row.yaw(),
                row.pitch(), row.dealtOrder(), null, null, null, null, null);
    }

    @Test
    @DisplayName("the attacker and victim are not transposed")
    void theAttackerAndVictimAreNotTransposed() {
        // Two UUIDs sitting next to each other in a thirteen-argument call. The whole point.
        WeaponAttackDto original = WeaponAttackDto.of(
                UUID.randomUUID(), TimestampDto.of(TIMESTAMP_MS), Players.ALICE, Players.BOB, LOCATION,
                true, 1.0, false, WEAPON);

        WeaponAttackDto read = (WeaponAttackDto) roundTrip(original);

        Assertions.assertThat(read.attackerUniqueIdentifier())
                .as("ALICE struck BOB; reading it back the other way round would blame the victim")
                .isEqualTo(Players.ALICE);
        Assertions.assertThat(read.victimUniqueIdentifier()).isEqualTo(Players.BOB);
    }

    @Test
    @DisplayName("a missed projectile keeps its flags")
    void aMissKeepsItsFlags() {
        ProjectileAttackDto original = ProjectileAttackDto.of(
                UUID.randomUUID(), TimestampDto.of(TIMESTAMP_MS), Players.ALICE, Players.BOB, LOCATION,
                false, 0.0, false, WEAPON, PROJECTILE, 3.5, 90.0, 15.0);

        AttackDto read = roundTrip(original);

        Assertions.assertThat(read.wasHit()).as("a miss must not come back as a hit; it would make ALICE a suspect").isFalse();
        Assertions.assertThat(read.wasLethal()).isFalse();
    }

    private static void assertLocationSurvived(AttackDto attack) {
        LocationDto location = attack.location();
        Assertions.assertThat(location.world()).as("world").isEqualTo(Players.OVERWORLD);
        Assertions.assertThat(location.x()).as("x").isEqualTo(128.5);
        Assertions.assertThat(location.y()).as("y").isEqualTo(64.25);
        Assertions.assertThat(location.z()).as("z").isEqualTo(-256.75);
    }
}
