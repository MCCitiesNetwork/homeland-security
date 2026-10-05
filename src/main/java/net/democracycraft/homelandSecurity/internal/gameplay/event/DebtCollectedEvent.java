package net.democracycraft.homelandSecurity.internal.gameplay.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Money was taken from a player's balance toward fines they owed, after the jailing that levied them.
 * Fired on the main thread.
 */
public class DebtCollectedEvent extends Event {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull UUID debtorUniqueIdentifier;
    private final long takenCents;
    private final long owedCents;

    /**
     * @param debtorUniqueIdentifier whose balance it came from
     * @param takenCents             what was taken
     * @param owedCents              everything they still owe afterwards
     */
    public DebtCollectedEvent(@NotNull UUID debtorUniqueIdentifier, long takenCents, long owedCents) {
        this.debtorUniqueIdentifier = Objects.requireNonNull(debtorUniqueIdentifier, "debtorUniqueIdentifier");
        this.takenCents = takenCents;
        this.owedCents = owedCents;
    }

    public @NotNull UUID getDebtorUniqueIdentifier() {
        return debtorUniqueIdentifier;
    }

    public long getTakenCents() {
        return takenCents;
    }

    public long getOwedCents() {
        return owedCents;
    }

    /** Whether nothing is owed any more. */
    public boolean isCleared() {
        return owedCents <= 0L;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
