package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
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

        AttackerAttackDto firstAttack = firstAttackerDamage(fight);
        if (firstAttack == null) return false;

        UUID firstAttacker = firstAttack.getAttackerUniqueIdentifier();
        UUID firstVictim = firstAttack.getVictimUniqueIdentifier();

        if (!deceasedUniqueIdentifier.equals(firstAttacker)) return false;

        return fight.getDamageManager()
                .getDamagesByAttacker(firstVictim)
                .stream()
                .filter(AttackDto::wasHit)
                .anyMatch(AttackDto::wasLethal);
    }

    private static AttackerAttackDto firstAttackerDamage(@NotNull FightDto fight) {
        // Prefer the original list ordering (it is built incrementally during the fight).
        for (AttackDto damage : fight.getAttacks()) {
            if (!(damage instanceof AttackerAttackDto attackerDamage)) continue;
            if (!attackerDamage.wasHit()) continue;
            return attackerDamage;
        }
        return null;
    }
}
