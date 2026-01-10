package net.democracycraft.homelandSecurity.api.gameplay.death.cause;

import net.democracycraft.homelandSecurity.api.data.damage.*;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/**
 * Canonical, persistable cause of death for an investigation.
 */
public enum DeathCause {
    MELEE,
    SHOT,
    ENTITY,
    UNKNOWN;

    /**
     * Infers a death cause from a fight by picking the most frequent damage family.
     */
    public static @NotNull DeathCause fromFight(@NotNull FightDto fight) {
        var dm = fight.getDamageManager();

        int projectile = size(dm.getDamagesByType(ProjectileDamageDto.class));
        int weapon = size(dm.getDamagesByType(WeaponDamageDto.class));
        int entity = size(dm.getDamagesByType(EntityDamageDto.class));

        // Prefer the lethal hit if we have one.
        DamageDto lethal = findLethal(fight.getAttacks());
        if (lethal != null) {
            switch (lethal) {
                case ProjectileDamageDto ignored -> {
                    return SHOT;
                }
                case WeaponDamageDto ignored -> {
                    return MELEE;
                }
                case EntityDamageDto ignored -> {
                    return ENTITY;
                }
                default -> {
                }
            }
        }

        if (projectile == 0 && weapon == 0 && entity == 0) return UNKNOWN;

        // Tie-breaker order: projectile > weapon > entity
        if (projectile >= weapon && projectile >= entity) return SHOT;
        if (weapon >= entity) return MELEE;
        return ENTITY;
    }

    private static int size(Collection<?> c) {
        return c == null ? 0 : c.size();
    }

    private static DamageDto findLethal(@NotNull Collection<DamageDto> attacks) {
        for (DamageDto damageDto : attacks) {
            if (damageDto != null && damageDto.wasLethal()) return damageDto;
        }
        return null;
    }
}
