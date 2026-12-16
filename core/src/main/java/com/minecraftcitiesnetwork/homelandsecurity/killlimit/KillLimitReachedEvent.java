package com.minecraftcitiesnetwork.homelandsecurity.killlimit;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A killer has just hit a kill limit and their next hit is blocked: either the cap on killing one
 * particular player, or the cap on killing anyone. Fired at the kill that reaches the cap, not on
 * every hit blocked afterwards.
 */
public class KillLimitReachedEvent extends Event {

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull Player killer;
    private final @Nullable UUID victimUniqueIdentifier;
    private final int limit;
    private final long remainingMs;

    /**
     * @param killer                 who reached the cap
     * @param victimUniqueIdentifier the player the per-victim cap was reached on
     * @param limit                  the cap that was reached
     * @param remainingMs            how long until the count decays below it again
     */
    public KillLimitReachedEvent(@NotNull Player killer, @NotNull UUID victimUniqueIdentifier, int limit, long remainingMs) {
        this.killer = Objects.requireNonNull(killer, "killer");
        this.victimUniqueIdentifier = Objects.requireNonNull(victimUniqueIdentifier, "victimUniqueIdentifier");
        this.limit = limit;
        this.remainingMs = remainingMs;
    }

    /**
     * The total cap, which is not about one victim.
     *
     * @param killer      who reached the cap
     * @param limit       the cap that was reached
     * @param remainingMs how long until the count decays below it again
     */
    public KillLimitReachedEvent(@NotNull Player killer, int limit, long remainingMs) {
        this.killer = Objects.requireNonNull(killer, "killer");
        this.victimUniqueIdentifier = null;
        this.limit = limit;
        this.remainingMs = remainingMs;
    }

    public @NotNull Player killer() {
        return killer;
    }

    /** The victim the per-victim cap was reached on, or empty for the total cap. */
    public @NotNull Optional<UUID> victimUniqueIdentifier() {
        return Optional.ofNullable(victimUniqueIdentifier);
    }

    public int limit() {
        return limit;
    }

    public long remainingMs() {
        return remainingMs;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
