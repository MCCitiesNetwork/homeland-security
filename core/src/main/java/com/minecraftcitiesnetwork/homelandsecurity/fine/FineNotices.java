package com.minecraftcitiesnetwork.homelandsecurity.fine;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * What a debtor is told about their fines. Split out so the ledger can be tested without a server.
 */
public interface FineNotices {

    /**
     * A jailing fined them. Reaches them offline too: an absent prisoner is fined in their absence
     * and should not find their balance lower with no word why.
     *
     * @param debtor     who was fined
     * @param reason     what the fine is for
     * @param fineCents  what the jailing levied
     * @param takenCents what was taken from their balance straight away
     * @param owedCents  everything they still owe
     */
    void levied(@NotNull UUID debtor, @NotNull String reason, long fineCents, long takenCents, long owedCents);

    /**
     * A jailing fined them, and nothing says what for. Otherwise as the form with a reason.
     *
     * @param debtor     who was fined
     * @param fineCents  what the jailing levied
     * @param takenCents what was taken from their balance straight away
     * @param owedCents  everything they still owe
     */
    void levied(@NotNull UUID debtor, long fineCents, long takenCents, long owedCents);

    /**
     * Money was taken toward what they owe. Only worth saying to somebody online: collections happen
     * every few seconds while they play, and an inbox of them helps nobody.
     *
     * @param debtor     whose balance it came from
     * @param takenCents what was taken
     * @param owedCents  everything they still owe
     */
    void collected(@NotNull UUID debtor, long takenCents, long owedCents);

    /**
     * Part of a fine was paid back because the case it was for was erased.
     *
     * @param debtor       who was paid back
     * @param refundCents  what they were paid
     */
    void refunded(@NotNull UUID debtor, long refundCents);
}
