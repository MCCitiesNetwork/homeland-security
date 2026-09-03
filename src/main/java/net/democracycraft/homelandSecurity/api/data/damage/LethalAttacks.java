package net.democracycraft.homelandSecurity.api.data.damage;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * One answer to "which hit killed this person".
 * <p>
 * There were three. {@code DeathCause} scanned the whole fight for the <em>first</em> lethal hit,
 * ignoring who it landed on. {@code SelfDefenceResolver} took the <em>last</em> lethal hit on the
 * named victim and required it to have landed. The crime-scene reload took the first lethal hit in
 * the fight, so when two people died in one brawl the second victim's scene was rebuilt at the first
 * victim's body.
 * <p>
 * The rule, in one place:
 * <ul>
 *   <li><b>Scoped to the victim.</b> A fight holds every hit between everyone drawn into it.
 *   <li><b>The last one, not the first.</b> A fight outlives a death that opened no case - a
 *       consented duel, a death in a world that makes no cases - so the killing being explained is
 *       the most recent.
 *   <li><b>It has to have landed.</b> A record flagged lethal that never hit is contradictory data,
 *       not a killing.
 * </ul>
 */
public final class LethalAttacks {

    private LethalAttacks() {
    }

    /**
     * The hit that killed this person, or null if the fight records none.
     *
     * @param fight the fight the death happened in
     * @param victimUniqueIdentifier whose death is being explained
     */
    public static @Nullable AttackDto lastLethalOn(@NotNull FightDto fight, @NotNull UUID victimUniqueIdentifier) {
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(victimUniqueIdentifier, "victimUniqueIdentifier");
        return lastLethalOn(List.copyOf(fight.getAttacks()), victimUniqueIdentifier, fight.getAttacks().size());
    }

    /**
     * The last hit that killed this person strictly before index {@code before}, or null if there is
     * none. Callers that need the exchange leading up to a killing use this to find where the
     * previous death of the same player closed the window.
     *
     * @param attacks the recorded hits, in the order they were dealt
     * @param victimUniqueIdentifier whose death is being explained
     * @param before exclusive upper bound on the index to search
     */
    public static @Nullable AttackDto lastLethalOn(
            @NotNull List<AttackDto> attacks,
            @NotNull UUID victimUniqueIdentifier,
            int before
    ) {
        int index = lastLethalIndexOn(attacks, victimUniqueIdentifier, before);
        return index < 0 ? null : attacks.get(index);
    }

    /**
     * As {@link #lastLethalOn(List, UUID, int)}, but the index, or -1. Callers walking the exchange
     * that led to a killing need the position, not just the hit.
     */
    public static int lastLethalIndexOn(
            @NotNull List<AttackDto> attacks,
            @NotNull UUID victimUniqueIdentifier,
            int before
    ) {
        Objects.requireNonNull(attacks, "attacks");
        Objects.requireNonNull(victimUniqueIdentifier, "victimUniqueIdentifier");

        for (int index = Math.min(before, attacks.size()) - 1; index >= 0; index--) {
            AttackDto attack = attacks.get(index);
            if (attack == null) {
                continue;
            }
            if (attack.wasLethal()
                    && attack.wasHit()
                    && victimUniqueIdentifier.equals(attack.getVictimUniqueIdentifier())) {
                return index;
            }
        }
        return -1;
    }
}
