package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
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
     * The hit that killed this person, or empty if the fight records none.
     *
     * @param fight the fight the death happened in
     * @param victimUniqueIdentifier whose death is being explained
     */
    public static @NotNull Optional<AttackDto> lastLethalOn(@NotNull FightDto fight, @NotNull UUID victimUniqueIdentifier) {
        Objects.requireNonNull(fight, "fight");
        Objects.requireNonNull(victimUniqueIdentifier, "victimUniqueIdentifier");
        return lastLethalOn(List.copyOf(fight.attacks()), victimUniqueIdentifier, fight.attacks().size());
    }

    /**
     * The last hit that killed this person strictly before index {@code before}, or empty if there
     * is none. Callers that need the exchange leading up to a killing use this to find where the
     * previous death of the same player closed the window.
     *
     * @param attacks the recorded hits, in the order they were dealt
     * @param victimUniqueIdentifier whose death is being explained
     * @param before exclusive upper bound on the index to search
     */
    public static @NotNull Optional<AttackDto> lastLethalOn(
            @NotNull List<AttackDto> attacks,
            @NotNull UUID victimUniqueIdentifier,
            int before
    ) {
        OptionalInt index = lastLethalIndexOn(attacks, victimUniqueIdentifier, before);
        return index.isPresent() ? Optional.of(attacks.get(index.getAsInt())) : Optional.empty();
    }

    /**
     * As {@link #lastLethalOn(List, UUID, int)}, but the index, or empty if there is none. Callers
     * walking the exchange that led to a killing need the position, not just the hit.
     */
    public static @NotNull OptionalInt lastLethalIndexOn(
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
                    && victimUniqueIdentifier.equals(attack.victimUniqueIdentifier())) {
                return OptionalInt.of(index);
            }
        }
        return OptionalInt.empty();
    }

    /**
     * The hits of the life a death ended: everything after the victim's earlier death in the same
     * fight, the killing blow included. All of it when they had not died in it before, or have not
     * died at all.
     * <p>
     * A fight goes on after a death in it, so the hits of an earlier life are still there, and they
     * are another case's or none. Blame, the case file and the evidence all read a death from here,
     * so they cannot disagree about where a life began.
     * <p>
     * It answers about the victim's last death in the list, so the list must end at the death being
     * judged: in a list that goes on past it, the hits after it are read as part of the life it ended.
     *
     * @param attacks the hits to read, in the order they were dealt
     * @return a copy, which a later change to {@code attacks} leaves as it is
     */
    public static @NotNull List<AttackDto> lifeEndingInDeath(@NotNull List<AttackDto> attacks, @NotNull UUID victimUniqueIdentifier) {
        Objects.requireNonNull(attacks, "attacks");
        Objects.requireNonNull(victimUniqueIdentifier, "victimUniqueIdentifier");
        OptionalInt killingBlow = lastLethalIndexOn(attacks, victimUniqueIdentifier, attacks.size());
        int earlierDeath = killingBlow.isPresent()
                ? lastLethalIndexOn(attacks, victimUniqueIdentifier, killingBlow.getAsInt()).orElse(-1)
                : -1;
        return List.copyOf(attacks.subList(earlierDeath + 1, attacks.size()));
    }
}
