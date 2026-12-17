package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAttack;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.RecordedAnonymousAttack;
import com.minecraftcitiesnetwork.homelandsecurity.database.DamageType;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * Converts one attack between its recorded form and its database row.
 * <p>
 * Pulled out of {@link AttacksModule} so it can be tested. Both directions are pure - no plugin, no
 * database, no scheduler - and this is where a whole class of production defect lives: the
 * constructor calls below take up to thirteen positional arguments with three separate runs of
 * adjacent same-typed parameters - two UUIDs together, then three doubles. Swap a pair and it
 * compiles silently.
 * <p>
 * That is not hypothetical. Arguments to the timestamp types were transposed exactly that way, and
 * every time read back out of the database came back as 1970 until somebody noticed by eye. A
 * round-trip assertion with a distinct value in every field is the test that catches it.
 */
final class AttackRowMapper {

    private AttackRowMapper() {
    }

    /** @param dealtOrder where the hit came in its fight, counted from zero */
    static @NotNull AttackEntity toEntity(@NotNull UUID investigationUuid, @NotNull AttackDto attack, int dealtOrder) {
        Optional<ProjectileFields> projectile = projectileFields(attack);

        boolean described = attack instanceof RecordedAttack recorded && recorded.hasAnswers();

        return new AttackEntity(
                attack.uniqueIdentifier(),
                investigationUuid,
                DamageType.fromDto(attack).name(),
                attack.timestamp().toEpochMilliUtc(),
                attack.victimUniqueIdentifier(),
                attack.location().world(),
                attack.location().x(),
                attack.location().y(),
                attack.location().z(),
                attack.wasHit(),
                attack.damage(),
                attack.wasLethal(),
                attackerId(attack).orElse(null),
                entityType(attack).orElse(null),
                weaponBytes(attack).orElse(null),
                projectile.map(ProjectileFields::bytes).orElse(null),
                projectile.map(ProjectileFields::distance).orElse(null),
                projectile.map(ProjectileFields::yaw).orElse(null),
                projectile.map(ProjectileFields::pitch).orElse(null),
                dealtOrder,
                // Only for an attack that was told: one read from before these were kept is written
                // back as it was read, with none of the three.
                described ? attack.answeringAttacker().orElse(null) : null,
                described ? attack.answeringVictim() : null,
                described ? attack.lawfulness().name() : null,
                // Not recorded is how it reads back: a row from before it was kept stays one.
                attack.attackerLife().isPresent() ? attack.attackerLife().getAsInt() : null,
                attack.victimSideLife().isPresent() ? attack.victimSideLife().getAsInt() : null);
    }

    private static @NotNull Optional<String> entityType(@NotNull AttackDto attack) {
        return attack instanceof EntityAttackDto entityAttack ? Optional.of(entityAttack.entityType()) : Optional.empty();
    }

    private static @NotNull Optional<UUID> attackerId(@NotNull AttackDto attack) {
        return attack instanceof AttackerAttackDto attackerAttack ? Optional.of(attackerAttack.attackerUniqueIdentifier()) : Optional.empty();
    }

    /**
     * What the weapon column holds. A hazard attack is never a weapon attack, so the item that put
     * them in the hazard takes the column and nothing else does.
     */
    private static @NotNull Optional<byte[]> weaponBytes(@NotNull AttackDto attack) {
        if (attack instanceof WeaponAttackDto weaponAttack) {
            return Optional.of(weaponAttack.weaponBytes());
        }
        if (attack instanceof HazardAttackDto hazardAttack) {
            return Optional.of(hazardAttack.causeBytes());
        }
        return Optional.empty();
    }

    /** What a projectile attack adds to a row. */
    private record ProjectileFields(byte @NotNull [] bytes, double distance, double yaw, double pitch) {
    }

    private static @NotNull Optional<ProjectileFields> projectileFields(@NotNull AttackDto attack) {
        if (attack instanceof ProjectileAttackDto projectileAttack) {
            return Optional.of(new ProjectileFields(projectileAttack.projectileBytes(), projectileAttack.distanceFromTarget(),
                    projectileAttack.yawAngleAtShot(), projectileAttack.pitchAngleAtShot()));
        }
        return Optional.empty();
    }

    /**
     * The same hit under an id of its own, for a fight that carries on from another. Made the way
     * a stored hit is read back, so it is exactly what a restart would make of it.
     */
    static @NotNull AttackDto copy(@NotNull AttackDto attack) {
        return fromEntity(toEntity(NO_CASE, attack, 0).withUniqueIdentifier(UUID.randomUUID()));
    }

    /** The case a copied hit is not yet in. Never stored. */
    private static final @NotNull UUID NO_CASE = new UUID(0L, 0L);

    /** Whether Thorns armour dealt it, as {@code CaseAttribution.isThorns} reads it: the fight package cannot name attribution. */
    private static boolean isThorns(@NotNull AttackDto attack) {
        return attack instanceof EntityAttackDto dealt && "THORNS".equals(dealt.entityType());
    }

    static @NotNull AttackDto fromEntity(@NotNull AttackEntity row) {
        AttackDto attack = built(row);
        if (row.answeringVictimUuid() != null && attack instanceof RecordedAttack read) {
            Lawfulness lawful = lawfulnessOf(row);
            // Thorns is nobody's. Rows written before it was named its wearer.
            if (row.answeringAttackerUuid() != null && !isThorns(attack)) {
                read.answers(row.answeringAttackerUuid(), row.answeringVictimUuid(), lawful);
            } else {
                read.answeredByNobody(row.answeringVictimUuid(), lawful);
            }
        }
        if (attack instanceof RecordedAttack read) {
            OptionalInt victimSideLife = row.storedVictimSideLife();
            row.storedAttackerLife().ifPresent(attackerLife -> read.inLives(attackerLife, victimSideLife.orElseThrow()));
        }
        return attack;
    }

    /**
     * The reason a row stored. NULL is a hit from before V9, and a value nothing writes reads as a
     * crime too: the reading that charges as before, so a corrupt row can never clear anybody.
     */
    private static @NotNull Lawfulness lawfulnessOf(@NotNull AttackEntity row) {
        String stored = row.lawfulness();
        return Arrays.stream(Lawfulness.values())
                .filter(value -> value.name().equals(stored))
                .findFirst()
                .orElse(Lawfulness.CRIME);
    }

    private static @NotNull AttackDto built(@NotNull AttackEntity row) {
        DamageType damageType = DamageType.fromDb(row.damageType());
        LocationDto location = LocationDto.of(
                row.world(),
                row.attackXLocation(),
                row.attackYLocation(),
                row.attackZLocation()
        );

        return switch (damageType) {
            case PROJECTILE -> projectile(row, location);
            case WEAPON -> weapon(row, location);
            case HAZARD -> hazardOrAnonymous(row, location);
            case ENTITY -> EntityAttackDto.of(
                    row.uniqueIdentifier(),
                    TimestampDto.of(row.timestampEpochMs()),
                    row.victimUuid(),
                    location,
                    row.wasHit(),
                    row.damage(),
                    row.wasLethal(),
                    row.damagerEntityType() != null ? row.damagerEntityType() : "UNKNOWN"
            );
            case ANONYMOUS -> anonymous(row, location);
        };
    }

    /**
     * A shot. One stored with no shooter - a harmless one whose shooter had left the victim's world, before those were
     * written as nobody's - reads as the anonymous damage it is: nobody is named for it.
     */
    private static @NotNull AttackDto projectile(@NotNull AttackEntity row, @NotNull LocationDto location) {
        UUID attacker = row.attackerUuid();
        if (attacker == null) {
            return anonymous(row, location);
        }
        return ProjectileAttackDto.of(
                row.uniqueIdentifier(),
                TimestampDto.of(row.timestampEpochMs()),
                attacker,
                row.victimUuid(),
                location,
                row.wasHit(),
                row.damage(),
                row.wasLethal(),
                row.weaponBytes() != null ? row.weaponBytes() : new byte[0],
                row.projectileBytes() != null ? row.projectileBytes() : new byte[0],
                row.distance() != null ? row.distance() : 0.0,
                row.yaw() != null ? row.yaw() : 0.0,
                row.pitch() != null ? row.pitch() : 0.0
        );
    }

    /** A swing. One stored with no attacker reads as anonymous damage, as a shot with no shooter does. */
    private static @NotNull AttackDto weapon(@NotNull AttackEntity row, @NotNull LocationDto location) {
        UUID attacker = row.attackerUuid();
        if (attacker == null) {
            return anonymous(row, location);
        }
        return WeaponAttackDto.of(
                row.uniqueIdentifier(),
                TimestampDto.of(row.timestampEpochMs()),
                attacker,
                row.victimUuid(),
                location,
                row.wasHit(),
                row.damage(),
                row.wasLethal(),
                row.weaponBytes() != null ? row.weaponBytes() : new byte[0]
        );
    }

    /**
     * A hazard row without an attacker says nothing a hazard attack can carry, so it reads as the
     * anonymous damage it would otherwise have been: the fall still happened, and nobody is named
     * for it.
     */
    private static @NotNull AttackDto hazardOrAnonymous(@NotNull AttackEntity row, @NotNull LocationDto location) {
        UUID attacker = row.attackerUuid();
        if (attacker == null) {
            return anonymous(row, location);
        }
        return HazardAttackDto.of(
                row.uniqueIdentifier(),
                TimestampDto.of(row.timestampEpochMs()),
                attacker,
                row.victimUuid(),
                location,
                row.damage(),
                row.wasLethal(),
                row.storedHazard(),
                row.weaponBytes() != null ? row.weaponBytes() : new byte[0]
        );
    }

    /** Damage nobody is named for, keeping the row's own id so a save writes the same row back. */
    private static @NotNull AttackDto anonymous(@NotNull AttackEntity row, @NotNull LocationDto location) {
        return new RecordedAnonymousAttack(
                row.uniqueIdentifier(),
                TimestampDto.of(row.timestampEpochMs()),
                row.victimUuid(),
                location,
                row.wasHit(),
                row.damage(),
                row.wasLethal()
        );
    }
}
