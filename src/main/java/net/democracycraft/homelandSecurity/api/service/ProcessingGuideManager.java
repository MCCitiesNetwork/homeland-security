package net.democracycraft.homelandSecurity.api.service;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Guides officers to processing rooms: a compass action bar pointing at the chosen room, updated on
 * a tick, until they arrive or switch it off with {@code /hs processing gps off}.
 */
public interface ProcessingGuideManager {

    /**
     * Starts (or retargets) a player's guide towards a processing room.
     *
     * @param player the officer being guided
     * @param room   the processing room to walk to
     */
    void startGuide(@NotNull Player player, @NotNull Region room);

    /**
     * Stops a player's guide and clears their bar.
     *
     * @param playerUniqueIdentifier the guided player
     * @return whether a guide was actually running
     */
    boolean stopGuide(@NotNull UUID playerUniqueIdentifier);

    /**
     * Whether a guide is running for this player.
     *
     * @param playerUniqueIdentifier the player
     * @return true while they are being guided
     */
    boolean isGuiding(@NotNull UUID playerUniqueIdentifier);
}
