package net.democracycraft.homelandSecurity.internal.gameplay.event;

import net.democracycraft.homelandSecurity.api.service.PayoutService.PayoutResult;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * A police payout was attempted: an officer's arrest money or a detective's solved-case money
 * either moved or was refused. Fired for every outcome that is news - a treasury that has run dry
 * is - and not for the two that are configuration: no Treasury at all, and amounts adding to
 * nothing.
 */
public class PayoutEvent extends Event {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull PayoutResult result;
    private final @NotNull UUID recipientUniqueIdentifier;
    private final double amount;
    private final @NotNull String formattedAmount;
    private final @NotNull String work;
    private final boolean arrest;

    /**
     * @param result                    what happened
     * @param recipientUniqueIdentifier who was to be paid
     * @param amount                    how much
     * @param formattedAmount           the amount as the server's economy writes money
     * @param work                      what it was for, as a gerund phrase - "arresting Steve"
     * @param arrest                    an arrest payout, as opposed to a solved case
     */
    public PayoutEvent(
            @NotNull PayoutResult result,
            @NotNull UUID recipientUniqueIdentifier,
            double amount,
            @NotNull String formattedAmount,
            @NotNull String work,
            boolean arrest) {
        this.result = Objects.requireNonNull(result, "result");
        this.recipientUniqueIdentifier = Objects.requireNonNull(recipientUniqueIdentifier, "recipientUniqueIdentifier");
        this.amount = amount;
        this.formattedAmount = Objects.requireNonNull(formattedAmount, "formattedAmount");
        this.work = Objects.requireNonNull(work, "work");
        this.arrest = arrest;
    }

    public @NotNull PayoutResult getResult() {
        return result;
    }

    /** Whether the money moved. */
    public boolean isPaid() {
        return result == PayoutResult.SUCCESS;
    }

    public @NotNull UUID getRecipientUniqueIdentifier() {
        return recipientUniqueIdentifier;
    }

    public double getAmount() {
        return amount;
    }

    public @NotNull String getFormattedAmount() {
        return formattedAmount;
    }

    public @NotNull String getWork() {
        return work;
    }

    public boolean isArrest() {
        return arrest;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
