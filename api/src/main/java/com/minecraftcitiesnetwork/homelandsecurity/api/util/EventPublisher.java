package com.minecraftcitiesnetwork.homelandsecurity.api.util;

import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

/**
 * Where a domain object announces something happened.
 * <p>
 * Exists so that classes which are otherwise plain - a wanted level, a jail history - do not have to
 * call {@link Event#callEvent()} inline. That one call was the only thing tying them to a running
 * server: everything else about them is a number, a list and a clamp.
 * <p>
 * The default is the real thing, so production behaviour is unchanged and callers that do not care
 * need say nothing. A test passes a lambda that collects what was fired, and can then assert that a
 * no-op change announced nothing - which is a rule the wanted level has and nothing checked.
 */
@FunctionalInterface
public interface EventPublisher {

    /** Fires the event. Synchronous, like the Bukkit call it stands in for. */
    void publish(@NotNull Event event);

    /** The real one: Bukkit's own synchronous dispatch. */
    static @NotNull EventPublisher bukkit() {
        return Event::callEvent;
    }
}
