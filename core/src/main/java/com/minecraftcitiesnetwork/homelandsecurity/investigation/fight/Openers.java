package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Whether a hit opens an exchange: says who struck first, starts a fight, tells anybody, carries a
 * pet's fight on. A crime does. So does a hit on somebody who consented, or in a place that makes no
 * case: neither makes the one struck the aggressor when they answer. Consent spares the attacker a
 * charge; it does not hand them the victim's right to defend themselves. A duel's hit does not open
 * one: both agreed to it, so neither started anything by it.
 * <p>
 * A lawful hit stored before the reason was kept is read per pair: a duel when the other side also
 * landed one, since a duel goes both ways, and consent when not.
 */
public final class Openers {

    /** For a fight that holds only hits recorded with their reason: a live one. It notes nothing. */
    public static final @NotNull Openers BY_REASON = new Openers(Set.of(), false);

    /** Each attacker and victim, in that order, of a lawful hit stored before the reason. */
    private final @NotNull Set<List<UUID>> unknownDirections;

    /** Whether hits are noted into {@link #unknownDirections}; {@link #BY_REASON} notes none. */
    private final boolean notes;

    private Openers(@NotNull Set<List<UUID>> unknownDirections, boolean notes) {
        this.unknownDirections = unknownDirections;
        this.notes = notes;
    }

    /** Reads these hits, once each, for the pairs whose old lawful hits went both ways. */
    public static @NotNull Openers of(@NotNull Collection<? extends AttackDto> attacks) {
        Openers openers = new Openers(new HashSet<>(), true);
        attacks.forEach(openers::note);
        return openers;
    }

    /** Notes a hit as it is added to the fight this reads. */
    public void note(@NotNull AttackDto attack) {
        if (!notes) {
            throw new IllegalStateException("BY_REASON reads a live fight; it notes nothing");
        }
        if (attack.lawfulness() == Lawfulness.UNKNOWN) {
            attack.answeringAttacker().ifPresent(by -> unknownDirections.add(List.of(by, attack.answeringVictim())));
        }
    }

    /** Whether this hit opens an exchange between whoever answers on each side. */
    public boolean opens(@NotNull AttackDto attack) {
        return switch (attack.lawfulness()) {
            case CRIME, CONSENT, PLACE -> true;
            case DUEL -> false;
            case UNKNOWN -> attack.answeringAttacker()
                    .map(by -> !unknownDirections.contains(List.of(attack.answeringVictim(), by)))
                    .orElse(true);
        };
    }
}
