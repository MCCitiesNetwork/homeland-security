package com.minecraftcitiesnetwork.homelandsecurity.api.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.HomelandSecurityEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Event fired when an investigation is created.
 */
public class InvestigationCreateEvent extends HomelandSecurityEvent {

    private static final @NotNull HandlerList HANDLERS = new HandlerList();

    private final @NotNull Investigation<?, ?> investigation;
    private final @Nullable Player creator;

    /**
     * Creates a new InvestigationCreateEvent.
     *
     * @param investigation the investigation that was created
     * @param creator       the player who created the investigation
     */
    public InvestigationCreateEvent(
            @NotNull Investigation<?, ?> investigation,
            @NotNull Player creator
    ) {
        this.investigation = investigation;
        this.creator = creator;
    }

    /**
     * Creates the event for an investigation that was created automatically, such as on a player's
     * death.
     *
     * @param investigation the investigation that was created
     */
    public InvestigationCreateEvent(@NotNull Investigation<?, ?> investigation) {
        this.investigation = investigation;
        this.creator = null;
    }

    /**
     * Gets the investigation that was created.
     *
     * @return the investigation
     */
    public @NotNull Investigation<?, ?> investigation() {
        return investigation;
    }

    /**
     * Gets the player who created the investigation, if any.
     * Empty if the investigation was created automatically (e.g., on player death).
     *
     * @return the creator player, or empty if created automatically
     */
    public @NotNull Optional<Player> creator() {
        return Optional.ofNullable(creator);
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

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}

