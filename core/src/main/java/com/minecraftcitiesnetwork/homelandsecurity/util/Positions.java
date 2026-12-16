package com.minecraftcitiesnetwork.homelandsecurity.util;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** Where a player stands. */
public final class Positions {

    private Positions() {
    }

    /**
     * A player's location. {@code OfflinePlayer.getLocation} may answer nothing, and a {@code Player}
     * inherits that declaration, but one that is online always stands somewhere.
     */
    @SuppressWarnings("NullAway") // An online Player's getLocation never answers null.
    public static @NotNull Location of(@NotNull Player player) {
        return player.getLocation();
    }
}
