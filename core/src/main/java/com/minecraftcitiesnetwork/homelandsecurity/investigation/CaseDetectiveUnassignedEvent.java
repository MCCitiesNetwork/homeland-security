package com.minecraftcitiesnetwork.homelandsecurity.investigation;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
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

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull Investigation<?, ?> investigation;
    private final @NotNull UUID detectiveUniqueIdentifier;

    public CaseDetectiveUnassignedEvent(@NotNull Investigation<?, ?> investigation, @NotNull UUID detectiveUniqueIdentifier) {
        this.investigation = Objects.requireNonNull(investigation, "investigation");
        this.detectiveUniqueIdentifier = Objects.requireNonNull(detectiveUniqueIdentifier, "detectiveUniqueIdentifier");
    }

    public @NotNull Investigation<?, ?> investigation() {
        return investigation;
    }

    public @NotNull UUID detectiveUniqueIdentifier() {
        return detectiveUniqueIdentifier;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
