package com.minecraftcitiesnetwork.homelandsecurity.duel;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;

/**
 * Who has challenged whom, and who is duelling whom.
 * <p>
 * Bookkeeping only, against a clock the caller passes in, so the rules can be tested without a
 * server. Telling players what happened, and running the clock, is {@code DuelManager}'s job.
 * <p>
 * A player is in one duel at most. They may send and receive several challenges, but accepting one
 * withdraws every other challenge to or from either player, so nobody ends up in two duels.
 * <p>
 * Main thread only.
 */
public final class DuelRegistry {

    /** Open challenges, to the moment each one lapses. */
    private final @NotNull Map<Challenge, Long> challenges = new HashMap<>();

    /** Each active duel, under both of its players. */
    private final @NotNull Map<UUID, Duel> duels = new HashMap<>();

    /** Duels whose players have already been told it is about to end. */
    private final @NotNull Set<Duel> warned = new HashSet<>();

    /** Records a challenge, replacing an earlier one between the same two in the same direction. */
    public void challenge(@NotNull UUID challenger, @NotNull UUID challenged, long expiresAtMs) {
        challenges.put(new Challenge(challenger, challenged), expiresAtMs);
    }

    public boolean hasChallenge(@NotNull UUID challenger, @NotNull UUID challenged, long nowMs) {
        Long expiresAt = challenges.get(new Challenge(challenger, challenged));
        return expiresAt != null && expiresAt > nowMs;
    }

    /** When an open challenge lapses, or empty when there is none or it already has. */
    public @NotNull OptionalLong challengeExpiresAtMs(@NotNull UUID challenger, @NotNull UUID challenged, long nowMs) {
        Long expiresAt = challenges.get(new Challenge(challenger, challenged));
        return expiresAt != null && expiresAt > nowMs ? OptionalLong.of(expiresAt) : OptionalLong.empty();
    }

    /**
     * Starts the duel a challenge asked for.
     *
     * @return the duel, or empty when there is no open challenge or either player is already duelling
     */
    public @NotNull Optional<Duel> accept(@NotNull UUID challenged, @NotNull UUID challenger, long nowMs, long endsAtMs) {
        if (!hasChallenge(challenger, challenged, nowMs) || duels.containsKey(challenger) || duels.containsKey(challenged)) {
            return Optional.empty();
        }

        challenges.keySet().removeIf(open -> open.involves(challenger) || open.involves(challenged));

        Duel duel = new Duel(challenger, challenged, endsAtMs);
        duels.put(challenger, duel);
        duels.put(challenged, duel);
        return Optional.of(duel);
    }

    /** @return whether there was a challenge to decline */
    public boolean decline(@NotNull UUID challenged, @NotNull UUID challenger) {
        return challenges.remove(new Challenge(challenger, challenged)) != null;
    }

    public @NotNull Optional<Duel> duelOf(@NotNull UUID player) {
        return Optional.ofNullable(duels.get(player));
    }

    public boolean areDuelling(@NotNull UUID first, @NotNull UUID second) {
        Duel duel = duels.get(first);
        return duel != null && !first.equals(second) && duel.involves(second);
    }

    /** Ends this player's duel, if they are in one. */
    public @NotNull Optional<Duel> end(@NotNull UUID player) {
        Duel duel = duels.get(player);
        if (duel == null) {
            return Optional.empty();
        }
        duels.remove(duel.challenger());
        duels.remove(duel.challenged());
        warned.remove(duel);
        return Optional.of(duel);
    }

    /** Forgets a player who left: their challenges both ways, and their duel. */
    public @NotNull Optional<Duel> forget(@NotNull UUID player) {
        challenges.keySet().removeIf(open -> open.involves(player));
        return end(player);
    }

    /**
     * Ends every duel that has run out and drops every challenge that has lapsed.
     *
     * @return the duels that ended
     */
    public @NotNull List<Duel> expire(long nowMs) {
        challenges.values().removeIf(expiresAt -> expiresAt <= nowMs);

        List<Duel> ended = new ArrayList<>();
        for (Duel duel : activeDuels()) {
            if (duel.endsAtMs() <= nowMs) {
                end(duel.challenger());
                ended.add(duel);
            }
        }
        return ended;
    }

    /**
     * The duels now inside their final warning, each returned once.
     *
     * @param warningMs how long before its end a duel is warned about; zero or less warns about none
     */
    public @NotNull List<Duel> dueForWarning(long nowMs, long warningMs) {
        List<Duel> due = new ArrayList<>();
        if (warningMs <= 0L) {
            return due;
        }
        for (Duel duel : activeDuels()) {
            if (duel.endsAtMs() - nowMs <= warningMs && duel.endsAtMs() > nowMs && warned.add(duel)) {
                due.add(duel);
            }
        }
        return due;
    }

    /** Each active duel once, though it is held under both of its players. A copy, safe to end duels while walking it. */
    private @NotNull Set<Duel> activeDuels() {
        return new LinkedHashSet<>(duels.values());
    }

    private record Challenge(@NotNull UUID challenger, @NotNull UUID challenged) {
        boolean involves(@NotNull UUID player) {
            return challenger.equals(player) || challenged.equals(player);
        }
    }
}
