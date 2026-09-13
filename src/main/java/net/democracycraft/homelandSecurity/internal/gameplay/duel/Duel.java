package net.democracycraft.homelandSecurity.internal.gameplay.duel;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Two players who agreed to fight each other, until a moment on the server clock.
 *
 * @param challenger the player who sent the challenge
 * @param challenged the player who accepted it
 * @param endsAtMs   when the duel runs out, in {@link System#currentTimeMillis()} terms
 */
public record Duel(@NotNull UUID challenger, @NotNull UUID challenged, long endsAtMs) {

    public boolean involves(@NotNull UUID player) {
        return challenger.equals(player) || challenged.equals(player);
    }

    /** The other half of the duel. Only meaningful for one of the two. */
    public @NotNull UUID opponentOf(@NotNull UUID player) {
        return challenger.equals(player) ? challenged : challenger;
    }
}
