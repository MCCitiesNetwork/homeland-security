package com.minecraftcitiesnetwork.homelandsecurity.util;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Teleports issued by this plugin's own systems, carrying a pass through this plugin's own
 * teleport blocks.
 * <p>
 * The custody guards cancel every blocked-cause teleport of a cuffed, processed or serving player -
 * and a teleport this plugin performs (delivering a prisoner to their jail, snapping a dragged
 * player back to the officer) arrives at those guards as an ordinary PLUGIN-cause event,
 * indistinguishable from another plugin's {@code /home}. This helper is the distinction: the pass
 * is raised only around the {@code teleport()} call itself, which fires its event synchronously on
 * the main thread, so nothing else can ride it - an ender pearl, a command or a foreign plugin's
 * teleport never sees the pass raised.
 */
public final class PluginTeleport {

    /** Players currently mid internal teleport; entries live only for the synchronous call. */
    private static final @NotNull Set<UUID> teleporting = ConcurrentHashMap.newKeySet();

    private PluginTeleport() {
    }

    /**
     * Teleports a player as this plugin, authorized through every custody guard.
     *
     * @param player      the player to move
     * @param destination where to
     * @return what {@code Player#teleport} returned
     */
    public static boolean perform(@NotNull Player player, @NotNull Location destination) {
        UUID playerId = player.getUniqueId();
        teleporting.add(playerId);
        try {
            return player.teleport(destination);
        } finally {
            teleporting.remove(playerId);
        }
    }

    /**
     * Whether a teleport event firing right now for this player is one of ours.
     *
     * @param playerUniqueIdentifier the teleporting player
     * @return true when the guards should let it through
     */
    public static boolean isPerforming(@NotNull UUID playerUniqueIdentifier) {
        return teleporting.contains(playerUniqueIdentifier);
    }
}
