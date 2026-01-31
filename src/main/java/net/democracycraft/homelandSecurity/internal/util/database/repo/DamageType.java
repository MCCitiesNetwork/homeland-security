package net.democracycraft.homelandSecurity.internal.util.database.repo;

import net.democracycraft.homelandSecurity.api.data.damage.*;

/**
 * Canonical damage types stored in the database.
 */
public enum DamageType {
    PROJECTILE,
    WEAPON,
    ENTITY,
    ANONYMOUS;

    /**
     * Resolves the canonical {@link DamageType} for a {@link AttackDto} instance.
     */
    public static DamageType fromDto(AttackDto dto) {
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

