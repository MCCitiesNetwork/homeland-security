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
     * Resolves the canonical {@link DamageType} for a {@link DamageDto} instance.
     */
    public static DamageType fromDto(DamageDto dto) {
        if (dto instanceof ProjectileDamageDto) return PROJECTILE;
        if (dto instanceof WeaponDamageDto) return WEAPON;
        if (dto instanceof EntityDamageDto) return ENTITY;
        if (dto instanceof AnonymousDamageDto) return ANONYMOUS;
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

