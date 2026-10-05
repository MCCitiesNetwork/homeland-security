package net.democracycraft.homelandSecurity.internal.util.database.repo.modules;

import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.TimestampDto;
import net.democracycraft.homelandSecurity.api.data.damage.*;
import net.democracycraft.homelandSecurity.internal.data.damage.AnonymousAttackDtoImp;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.AttacksTableDao;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.AttacksTableDaoImpl;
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

    static AttacksTableDaoImpl toEntity(@NotNull UUID investigationUuid, @NotNull AttackDto attack) {
        AttacksTableDaoImpl.Builder builder = AttacksTableDaoImpl.builder()
                .uniqueIdentifier(attack.getUniqueIdentifier())
                .investigationUniqueIdentifier(investigationUuid)
                .damageType(DamageType.fromDto(attack).name())
                .timestampEpochMs(attack.getTimestamp().toEpochMilliUtc())
                .victimUniqueIdentifier(attack.getVictimUniqueIdentifier())
                .world(attack.getLocation().world().toString())
                .x(attack.getLocation().x())
                .y(attack.getLocation().y())
                .z(attack.getLocation().z())
                .wasHit(attack.wasHit())
                .damage(attack.getDamage())
                .wasLethal(attack.wasLethal());

        // Entity attack specific fields
        if (attack instanceof EntityAttackDto entityAttack) {
            builder.damagerEntityType(entityAttack.getEntityType());
        }

        // Attacker attack specific fields
        if (attack instanceof AttackerAttackDto attackerAttack) {
            builder.attackerUniqueIdentifier(attackerAttack.getAttackerUniqueIdentifier());
        }

        // Weapon attack specific fields
        if (attack instanceof WeaponAttackDto weaponAttack) {
            builder.weaponBytes(weaponAttack.getWeaponBytes());
        }

        // A hazard's name is its entity type, written above. The item that put them in the hazard
        // takes the weapon column: a hazard attack is never a weapon attack, so nothing else does.
        if (attack instanceof HazardAttackDto hazardAttack) {
            builder.weaponBytes(hazardAttack.getCauseBytes());
        }

        // Projectile attack specific fields
        if (attack instanceof ProjectileAttackDto projectileAttack) {
            builder.projectileBytes(projectileAttack.getProjectileBytes());
            builder.distance(projectileAttack.distanceFromTarget());
            builder.yaw(projectileAttack.yawAngleAtShot());
            builder.pitch(projectileAttack.pitchAngleAtShot());
        }

        return builder.build();
    }

    static @NotNull AttackDto fromEntity(@NotNull AttacksTableDao dao) {
        DamageType damageType = DamageType.fromDb(dao.getDamageType());
        LocationDto location = LocationDto.of(
                UUID.fromString(dao.getWorld()),
                dao.getX(),
                dao.getY(),
                dao.getZ()
        );

        return switch (damageType) {
            case PROJECTILE -> ProjectileAttackDto.of(
                    dao.getUniqueIdentifier(),
                    TimestampDto.of(dao.getTimestampEpochMs()),
                    dao.getAttackerUniqueIdentifier(),
                    dao.getVictimUniqueIdentifier(),
                    location,
                    dao.wasHit(),
                    dao.getDamage(),
                    dao.wasLethal(),
                    dao.getWeaponBytes() != null ? dao.getWeaponBytes() : new byte[0],
                    dao.getProjectileBytes() != null ? dao.getProjectileBytes() : new byte[0],
                    dao.getDistance() != null ? dao.getDistance() : 0.0,
                    dao.getYaw() != null ? dao.getYaw() : 0.0,
                    dao.getPitch() != null ? dao.getPitch() : 0.0
            );
            case WEAPON -> WeaponAttackDto.of(
                    dao.getUniqueIdentifier(),
                    TimestampDto.of(dao.getTimestampEpochMs()),
                    dao.getAttackerUniqueIdentifier(),
                    dao.getVictimUniqueIdentifier(),
                    location,
                    dao.wasHit(),
                    dao.getDamage(),
                    dao.wasLethal(),
                    dao.getWeaponBytes() != null ? dao.getWeaponBytes() : new byte[0]
            );
            case HAZARD -> hazardOrAnonymous(dao, location);
            case ENTITY -> EntityAttackDto.of(
                    dao.getUniqueIdentifier(),
                    TimestampDto.of(dao.getTimestampEpochMs()),
                    dao.getVictimUniqueIdentifier(),
                    location,
                    dao.wasHit(),
                    dao.getDamage(),
                    dao.wasLethal(),
                    dao.getDamagerEntityType() != null ? dao.getDamagerEntityType() : "UNKNOWN"
            );
            case ANONYMOUS -> new AnonymousAttackDtoImp(
                    dao.getUniqueIdentifier(),
                    TimestampDto.of(dao.getTimestampEpochMs()),
                    dao.getVictimUniqueIdentifier(),
                    location,
                    dao.wasHit(),
                    dao.getDamage(),
                    dao.wasLethal()
            );
        };
    }

    /**
     * A hazard row without an attacker says nothing a hazard attack can carry, so it reads as the
     * anonymous damage it would otherwise have been: the fall still happened, and nobody is named
     * for it.
     */
    private static @NotNull AttackDto hazardOrAnonymous(@NotNull AttacksTableDao dao, @NotNull LocationDto location) {
        if (dao.getAttackerUniqueIdentifier() == null) {
            return new AnonymousAttackDtoImp(
                    dao.getUniqueIdentifier(),
                    TimestampDto.of(dao.getTimestampEpochMs()),
                    dao.getVictimUniqueIdentifier(),
                    location,
                    dao.wasHit(),
                    dao.getDamage(),
                    dao.wasLethal()
            );
        }
        return HazardAttackDto.of(
                dao.getUniqueIdentifier(),
                TimestampDto.of(dao.getTimestampEpochMs()),
                dao.getAttackerUniqueIdentifier(),
                dao.getVictimUniqueIdentifier(),
                location,
                dao.getDamage(),
                dao.wasLethal(),
                Hazard.ofStored(dao.getDamagerEntityType()),
                dao.getWeaponBytes() != null ? dao.getWeaponBytes() : new byte[0]
        );
    }
}
