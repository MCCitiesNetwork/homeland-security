package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * DHS has voided one charge on one player's record. Names the player charged, so it is its own
 * event: a channel gets it only by listing it.
 */
public class ChargeVoidedEvent extends Event {

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull UUID criminal;
    private final @Nullable UUID caseId;
    private final int wantedPoints;
    private final @NotNull UUID voidedBy;
    private final @NotNull String reason;

    /**
     * @param criminal     whose record the charge was on
     * @param caseId       the case it came from
     * @param wantedPoints the wanted points it carried
     * @param voidedBy     who voided it
     * @param reason       why, as they typed it
     */
    public ChargeVoidedEvent(@NotNull UUID criminal, @NotNull UUID caseId, int wantedPoints,
            @NotNull UUID voidedBy, @NotNull String reason) {
        this.criminal = Objects.requireNonNull(criminal, "criminal");
        this.caseId = Objects.requireNonNull(caseId, "caseId");
        this.wantedPoints = wantedPoints;
        this.voidedBy = Objects.requireNonNull(voidedBy, "voidedBy");
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    /**
     * A charge filed by hand, which came from no case.
     *
     * @param criminal     whose record the charge was on
     * @param wantedPoints the wanted points it carried
     * @param voidedBy     who voided it
     * @param reason       why, as they typed it
     */
    public ChargeVoidedEvent(@NotNull UUID criminal, int wantedPoints, @NotNull UUID voidedBy, @NotNull String reason) {
        this.criminal = Objects.requireNonNull(criminal, "criminal");
        this.caseId = null;
        this.wantedPoints = wantedPoints;
        this.voidedBy = Objects.requireNonNull(voidedBy, "voidedBy");
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public @NotNull UUID criminal() {
        return criminal;
    }

    /** The case the charge came from, or empty for a charge filed by hand. */
    public @NotNull Optional<UUID> caseId() {
        return Optional.ofNullable(caseId);
    }

    public int wantedPoints() {
        return wantedPoints;
    }

    public @NotNull UUID voidedBy() {
        return voidedBy;
    }

    public @NotNull String reason() {
        return reason;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
