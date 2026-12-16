package com.minecraftcitiesnetwork.homelandsecurity.api.minigame;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages all active minigames in the plugin.
 * <p>
 * Provides methods to register, unregister, and query minigames.
 */
public interface MinigameManager {

    /**
     * Registers a minigame instance.
     *
     * @param minigame the minigame to register
     */
    void registerMinigame(@NotNull Minigame minigame);

    /**
     * Unregisters a minigame instance.
     *
     * @param minigame the minigame to unregister
     */
    void unregisterMinigame(@NotNull Minigame minigame);

    /**
     * Gets a minigame by its unique identifier.
     *
     * @param uniqueIdentifier the minigame UUID
     * @return the minigame, or empty when there is none
     */
    @NotNull Optional<Minigame> getMinigame(@NotNull UUID uniqueIdentifier);

    /**
     * Gets the active minigame for a player.
     *
     * @param player the player
     * @return the player's active minigame, or empty when not in a minigame
     */
    @NotNull Optional<Minigame> getMinigameByPlayer(@NotNull Player player);

    /**
     * Gets the active minigame for a player by UUID.
     *
     * @param playerUniqueIdentifier the player's UUID
     * @return the player's active minigame, or empty when not in a minigame
     */
    @NotNull Optional<Minigame> getMinigameByPlayer(@NotNull UUID playerUniqueIdentifier);

    /**
     * Gets all active minigames.
     *
     * @return collection of all active minigames
     */
    @NotNull Collection<Minigame> allMinigames();

    /**
     * Gets all minigames with a specific state.
     *
     * @param state the state to filter by
     * @return collection of minigames with the specified state
     */
    @NotNull Collection<Minigame> getMinigamesByState(@NotNull MinigameState state);

    /**
     * Checks if a player is currently in a minigame.
     *
     * @param player the player
     * @return true if the player is in a minigame
     */
    boolean isInMinigame(@NotNull Player player);

    /**
     * Checks if a player is currently in a minigame by UUID.
     *
     * @param playerUniqueIdentifier the player's UUID
     * @return true if the player is in a minigame
     */
    boolean isInMinigame(@NotNull UUID playerUniqueIdentifier);

    /**
     * Pauses all active minigames.
     */
    void pauseAll();

    /**
     * Resumes all paused minigames.
     */
    void resumeAll();

    /**
     * Cancels all active minigames.
     */
    void cancelAll();
}
