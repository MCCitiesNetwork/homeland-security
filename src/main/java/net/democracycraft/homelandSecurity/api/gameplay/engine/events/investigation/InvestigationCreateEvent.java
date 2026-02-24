package net.democracycraft.homelandSecurity.api.gameplay.engine.events.investigation;

import net.democracycraft.homelandSecurity.api.gameplay.engine.events.HomelandSecurityEvent;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Event fired when an investigation is created.
 */
public class InvestigationCreateEvent extends HomelandSecurityEvent {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Investigation<?, ?> investigation;
    private final Player creator;

    /**
     * Creates a new InvestigationCreateEvent.
     *
     * @param investigation the investigation that was created
     * @param creator       the player who created the investigation (nullable if automatic)
     */
    public InvestigationCreateEvent(
            @NotNull Investigation<?, ?> investigation,
            @Nullable Player creator
    ) {
        this.investigation = investigation;
        this.creator = creator;
    }

    /**
     * Gets the investigation that was created.
     *
     * @return the investigation
     */
    public @NotNull Investigation<?, ?> getInvestigation() {
        return investigation;
    }

    /**
     * Gets the player who created the investigation, if any.
     * May be null if the investigation was created automatically (e.g., on player death).
     *
     * @return the creator player, or null if created automatically
     */
    public @Nullable Player getCreator() {
        return creator;
    }

    /**
     * Checks if the investigation was created automatically.
     *
     * @return true if created automatically, false if created by a player
     */
    public boolean isAutomatic() {
        return creator == null;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

