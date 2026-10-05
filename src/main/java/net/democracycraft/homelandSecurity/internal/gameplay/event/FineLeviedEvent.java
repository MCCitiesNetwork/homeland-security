package net.democracycraft.homelandSecurity.internal.gameplay.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

/**
 * A jailing levied the fines of the charges it answered for, and the first collection toward them
 * has finished. Fired on the main thread.
 */
public class FineLeviedEvent extends Event {

    private static final HandlerList HANDLER_LIST = new HandlerList();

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
     * @param reason                 what the jailing was for, or null
     */
    public FineLeviedEvent(
            @NotNull UUID debtorUniqueIdentifier,
            long fineCents,
            long takenCents,
            long owedCents,
            @Nullable String reason) {
        this.debtorUniqueIdentifier = Objects.requireNonNull(debtorUniqueIdentifier, "debtorUniqueIdentifier");
        this.fineCents = fineCents;
        this.takenCents = takenCents;
        this.owedCents = owedCents;
        this.reason = reason;
    }

    public @NotNull UUID getDebtorUniqueIdentifier() {
        return debtorUniqueIdentifier;
    }

    public long getFineCents() {
        return fineCents;
    }

    public long getTakenCents() {
        return takenCents;
    }

    public long getOwedCents() {
        return owedCents;
    }

    public @Nullable String getReason() {
        return reason;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
