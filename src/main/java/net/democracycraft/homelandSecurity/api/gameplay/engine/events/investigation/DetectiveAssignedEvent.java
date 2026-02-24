package net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityPlayerEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Event fired when a detective is assigned to an investigation.
 */
public class DetectiveAssignedEvent extends HomelandSecurityPlayerEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Investigation<?, ?> investigation;
    private final Player assignedBy;

    /**
     * Creates a new DetectiveAssignedEvent.
     *
     * @param detective     the player assigned as detective
     * @param investigation the investigation they were assigned to
     * @param assignedBy    the player who made the assignment (can be same as detective for self-assignment)
     */
    public DetectiveAssignedEvent(
            @NotNull Player detective,
            @NotNull Investigation<?, ?> investigation,
            @NotNull Player assignedBy
    ) {
        super(detective);
        this.investigation = investigation;
        this.assignedBy = assignedBy;
    }

    /**
     * Gets the detective who was assigned.
     *
     * @return the detective player
     */
    public @NotNull Player getDetective() {
        return player;
    }

    /**
     * Gets the investigation the detective was assigned to.
     *
     * @return the investigation
     */
    public @NotNull Investigation<?, ?> getInvestigation() {
        return investigation;
    }

    /**
     * Gets the player who made the assignment.
     *
     * @return the player who assigned the detective
     */
    public @NotNull Player getAssignedBy() {
        return assignedBy;
    }

    /**
     * Checks if this was a self-assignment.
     *
     * @return true if the detective assigned themselves
     */
    public boolean isSelfAssignment() {
        return player.equals(assignedBy);
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

