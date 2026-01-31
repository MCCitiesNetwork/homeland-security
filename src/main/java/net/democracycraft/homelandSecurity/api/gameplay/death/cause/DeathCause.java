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

        int projectile = size(dm.getDamagesByType(ProjectileAttackDto.class));
        int weapon = size(dm.getDamagesByType(WeaponAttackDto.class));
        int entity = size(dm.getDamagesByType(EntityAttackDto.class));

        // Prefer the lethal hit if we have one.
        AttackDto lethal = findLethal(fight.getAttacks());
        if (lethal != null) {
            switch (lethal) {
                case ProjectileAttackDto ignored -> {
                    return SHOT;
                }
                case WeaponAttackDto ignored -> {
                    return MELEE;
                }
                case EntityAttackDto ignored -> {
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

    private static AttackDto findLethal(@NotNull Collection<AttackDto> attacks) {
        for (AttackDto attackDto : attacks) {
            if (attackDto != null && attackDto.wasLethal()) return attackDto;
        }
        return null;
    }
}
