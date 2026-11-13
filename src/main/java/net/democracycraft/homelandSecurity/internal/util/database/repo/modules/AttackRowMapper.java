package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.*;
import net.democracycraft.homelandSecurity.internal.data.damage.AnonymousAttackDtoImp;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.AttackRow;
import net.democracycraft.homelandSecurity.internal.util.database.repo.DamageType;
import org.jetbrains.annotations.NotNull;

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

    static @NotNull AttackRow toEntity(@NotNull UUID investigationUuid, @NotNull AttackDto attack) {
        String damagerEntityType = null;
        UUID attackerUuid = null;
        byte[] weaponBytes = null;
        byte[] projectileBytes = null;
        Double distance = null;
        Double yaw = null;
        Double pitch = null;

        // Entity attack specific fields
        if (attack instanceof EntityAttackDto entityAttack) {
            damagerEntityType = entityAttack.getEntityType();
        }

        // Attacker attack specific fields
        if (attack instanceof AttackerAttackDto attackerAttack) {
            attackerUuid = attackerAttack.getAttackerUniqueIdentifier();
        }

        // Weapon attack specific fields
        if (attack instanceof WeaponAttackDto weaponAttack) {
            weaponBytes = weaponAttack.getWeaponBytes();
        }

        // A hazard's name is its entity type, written above. The item that put them in the hazard
        // takes the weapon column: a hazard attack is never a weapon attack, so nothing else does.
        if (attack instanceof HazardAttackDto hazardAttack) {
            weaponBytes = hazardAttack.getCauseBytes();
        }

        // Projectile attack specific fields
        if (attack instanceof ProjectileAttackDto projectileAttack) {
            projectileBytes = projectileAttack.getProjectileBytes();
            distance = projectileAttack.distanceFromTarget();
            yaw = projectileAttack.yawAngleAtShot();
            pitch = projectileAttack.pitchAngleAtShot();
        }

        return new AttackRow(
                attack.getUniqueIdentifier(),
                investigationUuid,
                DamageType.fromDto(attack).name(),
                attack.getTimestamp().toEpochMilliUtc(),
                attack.getVictimUniqueIdentifier(),
                attack.getLocation().world(),
                attack.getLocation().x(),
                attack.getLocation().y(),
                attack.getLocation().z(),
                attack.wasHit(),
                attack.getDamage(),
                attack.wasLethal(),
                attackerUuid,
                damagerEntityType,
                weaponBytes,
                projectileBytes,
                distance,
                yaw,
                pitch);
    }

    static @NotNull AttackDto fromEntity(@NotNull AttackRow row) {
        DamageType damageType = DamageType.fromDb(row.damageType());
        LocationDto location = LocationDto.of(
                row.world(),
                row.attackXLocation(),
                row.attackYLocation(),
                row.attackZLocation()
        );

        return switch (damageType) {
            case PROJECTILE -> ProjectileAttackDto.of(
                    row.uniqueIdentifier(),
                    TimestampDto.of(row.timestampEpochMs()),
                    row.attackerUuid(),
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
            case WEAPON -> WeaponAttackDto.of(
                    row.uniqueIdentifier(),
                    TimestampDto.of(row.timestampEpochMs()),
                    row.attackerUuid(),
                    row.victimUuid(),
                    location,
                    row.wasHit(),
                    row.damage(),
                    row.wasLethal(),
                    row.weaponBytes() != null ? row.weaponBytes() : new byte[0]
            );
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
            case ANONYMOUS -> new AnonymousAttackDtoImp(
                    row.uniqueIdentifier(),
                    TimestampDto.of(row.timestampEpochMs()),
                    row.victimUuid(),
                    location,
                    row.wasHit(),
                    row.damage(),
                    row.wasLethal()
            );
        };
    }

    /**
     * A hazard row without an attacker says nothing a hazard attack can carry, so it reads as the
     * anonymous damage it would otherwise have been: the fall still happened, and nobody is named
     * for it.
     */
    private static @NotNull AttackDto hazardOrAnonymous(@NotNull AttackRow row, @NotNull LocationDto location) {
        if (row.attackerUuid() == null) {
            return new AnonymousAttackDtoImp(
                    row.uniqueIdentifier(),
                    TimestampDto.of(row.timestampEpochMs()),
                    row.victimUuid(),
                    location,
                    row.wasHit(),
                    row.damage(),
                    row.wasLethal()
            );
        }
        return HazardAttackDto.of(
                row.uniqueIdentifier(),
                TimestampDto.of(row.timestampEpochMs()),
                row.attackerUuid(),
                row.victimUuid(),
                location,
                row.damage(),
                row.wasLethal(),
                Hazard.ofStored(row.damagerEntityType()),
                row.weaponBytes() != null ? row.weaponBytes() : new byte[0]
        );
    }
}
