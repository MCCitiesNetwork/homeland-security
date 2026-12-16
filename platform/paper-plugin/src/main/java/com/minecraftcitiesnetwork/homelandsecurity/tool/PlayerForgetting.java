package com.minecraftcitiesnetwork.homelandsecurity.tool;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * A tool that keeps a little state per player on the main thread, and lets go of it when they quit.
 */
public interface PlayerForgetting {

    /**
     * @param playerUniqueIdentifier a player who left the server
     */
    void forget(@NotNull UUID playerUniqueIdentifier);
}
