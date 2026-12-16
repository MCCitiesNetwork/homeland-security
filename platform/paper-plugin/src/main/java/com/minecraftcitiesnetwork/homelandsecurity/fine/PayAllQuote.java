package com.minecraftcitiesnetwork.homelandsecurity.fine;

import org.jetbrains.annotations.NotNull;

/**
 * What paying everything now would take, as the Pay All confirmation states it.
 *
 * @param owedCents    what the player owes in total
 * @param coveredCents what their balance covers of it now; never more than {@code owedCents}
 */
public record PayAllQuote(long owedCents, long coveredCents) {

    /** How much of what is owed the balance covers. */
    public enum Coverage {
        /** The balance covers nothing. */
        NONE,
        /** The balance covers part of it. */
        PART,
        /** The balance covers all of it. */
        ALL
    }

    public PayAllQuote {
        owedCents = Math.max(0L, owedCents);
        coveredCents = Math.clamp(coveredCents, 0L, owedCents);
    }

    /**
     * The quote for a player who owes {@code owedCents} and whose balance holds {@code balanceCents}
     * toward it.
     */
    public static @NotNull PayAllQuote of(long owedCents, long balanceCents) {
        return new PayAllQuote(owedCents, balanceCents);
    }

    /** What would still be owed after paying. */
    public long leftCents() {
        return owedCents - coveredCents;
    }

    public @NotNull Coverage coverage() {
        if (coveredCents <= 0L) {
            return Coverage.NONE;
        }
        return coveredCents >= owedCents ? Coverage.ALL : Coverage.PART;
    }
}
