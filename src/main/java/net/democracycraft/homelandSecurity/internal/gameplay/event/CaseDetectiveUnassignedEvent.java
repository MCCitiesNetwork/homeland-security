package net.democracycraft.homelandSecurity.internal.gameplay.event;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * A detective has been taken off a case, by whichever path - dropped for inactivity, or removed by
 * an admin. Fired from the investigation itself, the one place every path goes through.
 */
public class CaseDetectiveUnassignedEvent extends Event {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull Investigation<?, ?> investigation;
    private final @NotNull UUID detectiveUniqueIdentifier;

    public CaseDetectiveUnassignedEvent(@NotNull Investigation<?, ?> investigation, @NotNull UUID detectiveUniqueIdentifier) {
        this.investigation = Objects.requireNonNull(investigation, "investigation");
        this.detectiveUniqueIdentifier = Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
    }

    public @NotNull Investigation<?, ?> getInvestigation() {
        return investigation;
    }

    public @NotNull UUID getDetectiveUniqueIdentifier() {
        return detectiveUniqueIdentifier;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
