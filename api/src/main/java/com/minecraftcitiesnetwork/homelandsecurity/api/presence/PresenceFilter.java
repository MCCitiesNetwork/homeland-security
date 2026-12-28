package com.minecraftcitiesnetwork.homelandsecurity.api.presence;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Hides online players from some viewers, for a plugin such as a vanish plugin.
 * <p>
 * Register an implementation with Bukkit's {@code ServicesManager}, under this interface. Do it in
 * your own {@code onEnable}: HomelandSecurity asks from the first join on, before
 * {@code HomelandSecurityApi} is registered. The server drops it when your plugin is disabled.
 * <p>
 * A hidden player is offline to every viewer who cannot see them: they are not announced, listed as
 * online, tracked or found by name. With several filters, any one of them hides a player.
 * <p>
 * Both methods must be safe to call from any thread, and must not block.
 */
public interface PresenceFilter {

    /** Whether the player is hidden from anyone at all. Asked where there is no viewer, as for a Discord channel. */
    boolean isHidden(@NotNull UUID player);

    /** Whether the viewer may know that the target is online. True for a target who is not hidden. */
    boolean canSee(@NotNull UUID viewer, @NotNull UUID target);
}
