package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.damage.AttackerDamageDto;
import net.democracycraft.homelandSecurity.api.data.damage.DamageDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Determines whether a murder should be marked as self-defence based on recorded fight data.
 */
final class SelfDefenceResolver {

    private SelfDefenceResolver() {
    }

    /**
     * A fight is considered self-defence if:
     * <ul>
     *     <li>The deceased player was the attacker of the first recorded hit, and</li>
     *     <li>The terminal (lethal) hit was dealt by the first victim.</li>
     * </ul>
     *
     * <p>
     * Note: ordering is derived from the recorded attack list order (first element = first hit).
     */
    static boolean isSelfDefence(@NotNull FightDto fight, @NotNull UUID deceasedUniqueIdentifier) {
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(deceasedUniqueIdentifier, "deceasedUniqueIdentifier");

        AttackerDamageDto firstAttack = firstAttackerDamage(fight);
        if (firstAttack == null) return false;

        UUID firstAttacker = firstAttack.getAttackerUniqueIdentifier();
        UUID firstVictim = firstAttack.getVictimUniqueIdentifier();

        if (!deceasedUniqueIdentifier.equals(firstAttacker)) return false;

        return fight.getDamageManager()
                .getDamagesByAttacker(firstVictim)
                .stream()
                .filter(DamageDto::wasHit)
                .anyMatch(DamageDto::wasLethal);
    }

    private static AttackerDamageDto firstAttackerDamage(@NotNull FightDto fight) {
        // Prefer the original list ordering (it is built incrementally during the fight).
        for (DamageDto damage : fight.getAttacks()) {
            if (!(damage instanceof AttackerDamageDto attackerDamage)) continue;
            if (!attackerDamage.wasHit()) continue;
            return attackerDamage;
        }
        return null;
    }
}
