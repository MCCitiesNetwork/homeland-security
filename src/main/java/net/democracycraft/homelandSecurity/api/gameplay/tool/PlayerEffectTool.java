package net.democracycraft.homelandSecurity.api.gameplay.tool;

import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public interface PlayerEffectTool<EventType extends Event> extends Tool<EventType> {

    long getEffectDurationMillis();

    /**
     * Called by the {@code ToolRegistry} when this tool's effect is explicitly removed from a
     * player, so the tool can stop its physical side (follow tasks, potion effects). Without this
     * hook the registry entry and the physical behavior drift apart — e.g. a jailed player would
     * keep being dragged by handcuffs whose effect was already removed.
     * <p>
     * Not called on natural expiry: tools own their own expiry. May be invoked from any thread —
     * implementations must schedule Bukkit API work onto the main thread themselves.
     *
     * @param playerUniqueIdentifier the player whose effect was removed
     */
    default void onEffectRemoved(@NotNull UUID playerUniqueIdentifier) {
    }

}
