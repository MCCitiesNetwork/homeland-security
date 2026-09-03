package net.democracycraft.homelandSecurity.api.gameplay.death.cause;

import net.democracycraft.homelandSecurity.api.data.damage.*;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * Canonical, persistable cause of death for an investigation.
 */
public enum DeathCause {
    MELEE,
    SHOT,
    ENTITY,
    UNKNOWN;

    /**
     * Infers how one person died from the fight they died in.
     * <p>
     * Only hits on that person count. A fight holds every hit between everyone in it, so reading the
     * cause off all of them described whichever kind of violence was most common in the brawl - and
     * the lethal hit it preferred could be somebody else's death entirely.
     *
     * @param fight the fight the death happened in
     * @param victimUniqueIdentifier whose death is being explained
     */
    public static @NotNull DeathCause fromFight(@NotNull FightDto fight, @NotNull UUID victimUniqueIdentifier) {
        List<AttackDto> attacks = fight.getAttacks().stream()
                .filter(attack -> victimUniqueIdentifier.equals(attack.getVictimUniqueIdentifier()))
                .toList();

        int projectile = 0;
        int weapon = 0;
        int entity = 0;
        for (AttackDto attack : attacks) {
            switch (attack) {
                case ProjectileAttackDto ignored -> projectile++;
                case WeaponAttackDto ignored -> weapon++;
                case EntityAttackDto ignored -> entity++;
                default -> {
                }
            }
        }

        // Prefer the lethal hit if we have one.
        AttackDto lethal = LethalAttacks.lastLethalOn(fight, victimUniqueIdentifier);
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

        // Tie-breaker order: projectile > weapon > entity, over disjoint counts.
        //
        // These buckets have to be counted by most specific type, not by instanceof. The attack
        // types nest - a projectile is a weapon attack, and every player attack is an entity attack
        // - so counting with instanceof made entity >= weapon >= projectile always true. SHOT then
        // needed every hit to be an arrow, MELEE needed no mob hit at all, and a player punched ten
        // times who took one zombie bite was reported as killed by a mob.
        if (projectile >= weapon && projectile >= entity) return SHOT;
        if (weapon >= entity) return MELEE;
        return ENTITY;
    }
}
