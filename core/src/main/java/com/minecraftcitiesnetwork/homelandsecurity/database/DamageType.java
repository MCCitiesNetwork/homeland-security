package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
    public static @NotNull DamageType fromDto(@NotNull AttackDto dto) {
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
    public static @NotNull DamageType fromDb(@Nullable String dbValue) {
        if (dbValue == null || dbValue.isBlank()) return ANONYMOUS;
        try {
            return DamageType.valueOf(dbValue.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return ANONYMOUS;
        }
    }

}

