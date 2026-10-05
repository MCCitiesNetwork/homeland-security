package net.democracycraft.homelandSecurity.internal.util.database.repo;

import net.democracycraft.homelandSecurity.api.data.damage.*;

/**
 * Canonical damage types stored in the database.
 */
public enum DamageType {
    PROJECTILE,
    WEAPON,
    ENTITY,
    /**
     * Damage a hazard dealt to somebody a player put in its way. Stored with the attacker, the
     * hazard's name in the entity-type column and the item they used in the weapon column, so it
     * needed no column of its own. A version older than this one reads the row as
     * {@link #ANONYMOUS}, which is how it recorded the same fall.
     */
    HAZARD,
    ANONYMOUS;

    /**
     * Resolves the canonical {@link DamageType} for a {@link AttackDto} instance.
     */
    public static DamageType fromDto(AttackDto dto) {
        // Before ENTITY: a hazard attack is an entity attack too, the way every attacker attack is.
        if (dto instanceof HazardAttackDto) return HAZARD;
        if (dto instanceof ProjectileAttackDto) return PROJECTILE;
        if (dto instanceof WeaponAttackDto) return WEAPON;
        if (dto instanceof EntityAttackDto) return ENTITY;
        if (dto instanceof AnonymousAttackDto) return ANONYMOUS;
        return ANONYMOUS;
    }

    /**
     * Parses a database value to {@link DamageType}. Defaults to {@link #ANONYMOUS}.
     */
    public static DamageType fromDb(String dbValue) {
        if (dbValue == null || dbValue.isBlank()) return ANONYMOUS;
        try {
            return DamageType.valueOf(dbValue.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return ANONYMOUS;
        }
    }

}

