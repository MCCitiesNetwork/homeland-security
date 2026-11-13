package net.democracycraft.homelandSecurity.internal.gameplay.duel;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Whether a challenge may be sent or accepted. Neither player may be in a duel or a fight when a
 * duel starts.
 */
public final class DuelChecks {

    /**
     * Where one player stands right now.
     *
     * @param duelling whether they are in a duel
     * @param inCombat whether they are in a fight with another person
     */
    public record Standing(boolean duelling, boolean inCombat) {
    }

    private DuelChecks() {
    }

    /**
     * Whether a challenge may be sent.
     *
     * @param self whether the challenger named themselves
     * @return why not, or empty when the challenge may be sent
     */
    public static @NotNull Optional<DuelRefusal> challenge(boolean self,
                                                           @NotNull Standing challenger,
                                                           @NotNull Standing challenged) {
        if (self) {
            return Optional.of(DuelRefusal.SELF);
        }
        return free(challenger, challenged);
    }

    /**
     * Whether a challenge may be accepted. Asked again at accepting, because either player may have
     * started a fight or another duel since it was sent.
     *
     * @param hasChallenge whether the challenger has an open challenge to the player accepting
     * @return why not, or empty when the duel may start
     */
    public static @NotNull Optional<DuelRefusal> accept(boolean hasChallenge,
                                                        @NotNull Standing accepting,
                                                        @NotNull Standing challenger) {
        if (!hasChallenge) {
            return Optional.of(DuelRefusal.NO_CHALLENGE);
        }
        return free(accepting, challenger);
    }

    private static @NotNull Optional<DuelRefusal> free(@NotNull Standing asking, @NotNull Standing other) {
        if (asking.duelling()) {
            return Optional.of(DuelRefusal.ALREADY_DUELLING);
        }
        if (asking.inCombat()) {
            return Optional.of(DuelRefusal.IN_COMBAT);
        }
        if (other.duelling()) {
            return Optional.of(DuelRefusal.OTHER_DUELLING);
        }
        if (other.inCombat()) {
            return Optional.of(DuelRefusal.OTHER_IN_COMBAT);
        }
        return Optional.empty();
    }
}
