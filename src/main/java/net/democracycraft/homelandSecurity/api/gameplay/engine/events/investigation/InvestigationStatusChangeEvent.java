package net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when an investigation's status changes.
 */
public class InvestigationStatusChangeEvent extends HomelandSecurityEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Investigation<?, ?> investigation;
    private final InvestigationStatus oldStatus;
    private final InvestigationStatus newStatus;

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
    public @NotNull Investigation<?, ?> getInvestigation() {
        return investigation;
    }

    /**
     * Gets the previous status of the investigation.
     *
     * @return the old status
     */
    public @NotNull InvestigationStatus getOldStatus() {
        return oldStatus;
    }

    /**
     * Gets the new status of the investigation.
     *
     * @return the new status
     */
    public @NotNull InvestigationStatus getNewStatus() {
        return newStatus;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

