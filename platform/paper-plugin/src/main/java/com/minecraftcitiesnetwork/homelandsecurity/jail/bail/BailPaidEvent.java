package com.minecraftcitiesnetwork.homelandsecurity.jail.bail;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.jail.PlayerReleasedEvent;

/**
 * Somebody has paid a prisoner's bail: the money has been taken and the release is under way. The
 * {@link PlayerReleasedEvent} follows from the release itself; this one carries who paid and how
 * much, which the release row does not.
 */
public class BailPaidEvent extends Event {

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull UUID prisonerUniqueIdentifier;
    private final @NotNull Player payer;
    private final double amount;
    private final @NotNull String formattedAmount;
    private final @NotNull String jailRegionIdentifier;

    /**
     * @param prisonerUniqueIdentifier who is being freed; they may be offline
     * @param payer                    who paid
     * @param amount                   what was taken
     * @param formattedAmount          the amount as the server's economy writes money
     * @param jailRegionIdentifier     the jail they are being freed from
     */
    public BailPaidEvent(
            @NotNull UUID prisonerUniqueIdentifier,
            @NotNull Player payer,
            double amount,
            @NotNull String formattedAmount,
            @NotNull String jailRegionIdentifier) {
        this.prisonerUniqueIdentifier = Objects.requireNonNull(prisonerUniqueIdentifier, "prisonerUniqueIdentifier");
        this.payer = Objects.requireNonNull(payer, "payer");
        this.amount = amount;
        this.formattedAmount = Objects.requireNonNull(formattedAmount, "formattedAmount");
        this.jailRegionIdentifier = Objects.requireNonNull(jailRegionIdentifier, "jailRegionIdentifier");
    }

    public @NotNull UUID prisonerUniqueIdentifier() {
        return prisonerUniqueIdentifier;
    }

    public @NotNull Player payer() {
        return payer;
    }

    public double amount() {
        return amount;
    }

    public @NotNull String formattedAmount() {
        return formattedAmount;
    }

    public @NotNull String jailRegionIdentifier() {
        return jailRegionIdentifier;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
