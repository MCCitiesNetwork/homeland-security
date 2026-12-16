package com.minecraftcitiesnetwork.homelandsecurity.api.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.EntityAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.LethalAttacks;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Canonical, persistable cause of death for an investigation.
 */
public enum DeathCause {
    MELEE,
    SHOT,
    ENTITY,
    /** Killed by the world - a fall, lava - after a player put them in its way. */
    HAZARD,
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
        List<AttackDto> attacks = fight.attacks().stream()
                .filter(attack -> victimUniqueIdentifier.equals(attack.victimUniqueIdentifier()))
                .toList();

        // Prefer the lethal hit if we have one.
        return LethalAttacks.lastLethalOn(fight, victimUniqueIdentifier)
                .flatMap(DeathCause::ofKillingBlow)
                .orElseGet(() -> byCounts(attacks));
    }

    /** How the killing blow killed them, or empty for a kind of blow that says nothing about it. */
    private static @NotNull Optional<DeathCause> ofKillingBlow(@NotNull AttackDto lethal) {
        return switch (lethal) {
            case HazardAttackDto _ -> Optional.of(HAZARD);
            case ProjectileAttackDto _ -> Optional.of(SHOT);
            case WeaponAttackDto _ -> Optional.of(MELEE);
            case EntityAttackDto _ -> Optional.of(ENTITY);
            default -> Optional.empty();
        };
    }

    /** The kind of hit they took most of, for a death with no killing blow that says how. */
    private static @NotNull DeathCause byCounts(@NotNull List<AttackDto> attacks) {
        int projectile = 0;
        int weapon = 0;
        int entity = 0;
        int hazard = 0;
        for (AttackDto attack : attacks) {
            switch (attack) {
                case HazardAttackDto _ -> hazard++;
                case ProjectileAttackDto _ -> projectile++;
                case WeaponAttackDto _ -> weapon++;
                case EntityAttackDto _ -> entity++;
                default -> {
                }
            }
        }

        if (projectile == 0 && weapon == 0 && entity == 0 && hazard == 0) return UNKNOWN;

        // Tie-breaker order: projectile > weapon > hazard > entity, over disjoint counts.
        //
        // These buckets have to be counted by most specific type, not by instanceof. The attack
        // types nest - a projectile is a weapon attack, and every player attack is an entity attack
        // - so counting with instanceof made entity >= weapon >= projectile always true. SHOT then
        // needed every hit to be an arrow, MELEE needed no mob hit at all, and a player punched ten
        // times who took one zombie bite was reported as killed by a mob. A hazard attack is an
        // entity attack as well, for the same reason, and is counted before one for the same reason.
        if (projectile >= weapon && projectile >= hazard && projectile >= entity) return SHOT;
        if (weapon >= hazard && weapon >= entity) return MELEE;
        if (hazard >= entity) return HAZARD;
        return ENTITY;
    }
}
