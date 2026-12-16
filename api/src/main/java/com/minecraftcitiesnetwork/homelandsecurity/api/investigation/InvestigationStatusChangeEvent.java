package com.minecraftcitiesnetwork.homelandsecurity.api.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.HomelandSecurityEvent;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when an investigation's status changes.
 */
public class InvestigationStatusChangeEvent extends HomelandSecurityEvent {

    private static final @NotNull HandlerList HANDLERS = new HandlerList();

    private final @NotNull Investigation<?, ?> investigation;
    private final @NotNull InvestigationStatus oldStatus;
    private final @NotNull InvestigationStatus newStatus;

    /**
     * Creates a new InvestigationStatusChangeEvent.
     *
     * @param investigation the investigation whose status changed
     * @param oldStatus     the previous status
     * @param newStatus     the new status
     */
    public InvestigationStatusChangeEvent(
            @NotNull Investigation<?, ?> investigation,
            @NotNull InvestigationStatus oldStatus,
            @NotNull InvestigationStatus newStatus
    ) {
        this.investigation = investigation;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
    }

    /**
     * Gets the investigation whose status changed.
     *
     * @return the investigation
     */
    public @NotNull Investigation<?, ?> investigation() {
        return investigation;
    }

    /**
     * Gets the previous status of the investigation.
     *
     * @return the old status
     */
    public @NotNull InvestigationStatus oldStatus() {
        return oldStatus;
    }

    /**
     * Gets the new status of the investigation.
     *
     * @return the new status
     */
    public @NotNull InvestigationStatus newStatus() {
        return newStatus;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}

