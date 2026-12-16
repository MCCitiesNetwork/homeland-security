package com.minecraftcitiesnetwork.homelandsecurity.fine;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A jailing levied the fines of the charges it answered for, and the first collection toward them
 * has finished. Fired on the main thread.
 */
public class FineLeviedEvent extends Event {

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull UUID debtorUniqueIdentifier;
    private final long fineCents;
    private final long takenCents;
    private final long owedCents;
    private final @Nullable String reason;

    /**
     * @param debtorUniqueIdentifier who was fined
     * @param fineCents              what the jailing levied
     * @param takenCents             what was taken from their balance straight away
     * @param owedCents              everything they still owe afterwards, across every fine
     * @param reason                 what the fine is for
     */
    public FineLeviedEvent(
            @NotNull UUID debtorUniqueIdentifier,
            long fineCents,
            long takenCents,
            long owedCents,
            @NotNull String reason) {
        this.debtorUniqueIdentifier = Objects.requireNonNull(debtorUniqueIdentifier, "debtorUniqueIdentifier");
        this.fineCents = fineCents;
        this.takenCents = takenCents;
        this.owedCents = owedCents;
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    /** A fine with no reason given. */
    public FineLeviedEvent(
            @NotNull UUID debtorUniqueIdentifier,
            long fineCents,
            long takenCents,
            long owedCents) {
        this.debtorUniqueIdentifier = Objects.requireNonNull(debtorUniqueIdentifier, "debtorUniqueIdentifier");
        this.fineCents = fineCents;
        this.takenCents = takenCents;
        this.owedCents = owedCents;
        this.reason = null;
    }

    public @NotNull UUID debtorUniqueIdentifier() {
        return debtorUniqueIdentifier;
    }

    public long fineCents() {
        return fineCents;
    }

    public long takenCents() {
        return takenCents;
    }

    public long owedCents() {
        return owedCents;
    }

    /** What the fine is for, or empty when no reason was given. */
    public @NotNull Optional<String> reason() {
        return Optional.ofNullable(reason);
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
