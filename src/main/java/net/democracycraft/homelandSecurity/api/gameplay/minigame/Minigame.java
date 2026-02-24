package net.democracycraft.homelandSecurity.api.gameplay.minigame;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Base interface for all minigames in the HomelandSecurity plugin.
 * <p>
 * Minigames are timed activities that players can participate in,
 * with support for real-time administration (pause, resume, cancel, etc.).
 */
public interface Minigame {

    /**
     * Gets the unique identifier of this minigame instance.
     *
     * @return the minigame UUID
     */
    @NotNull UUID getUniqueIdentifier();

    /**
     * Gets the player participating in this minigame.
     *
     * @return the player
     */
    @NotNull Player getPlayer();

    /**
     * Gets the current state of this minigame.
     *
     * @return the minigame state
     */
    @NotNull MinigameState getState();

    /**
     * Starts the minigame.
     * <p>
     * This should initialize the minigame, start timers, and display relevant UI.
     */
    void start();

    /**
     * Pauses the minigame.
     * <p>
     * Timers should be stopped and the player should be notified.
     */
    void pause();

    /**
     * Resumes a paused minigame.
     */
    void resume();

    /**
     * Cancels the minigame without a win or loss.
     * <p>
     * This should clean up resources and notify the player.
     */
    void cancel();

    /**
     * Forces a win for the player.
     */
    void forceWin();

    /**
     * Forces a loss for the player.
     */
    void forceLoss();

    /**
     * Gets the remaining time in seconds.
     *
     * @return remaining time, or -1 if no time limit
     */
    int getRemainingTimeSeconds();

    /**
     * Gets the total duration of this minigame in seconds.
     *
     * @return total duration in seconds
     */
    int getTotalDurationSeconds();

    /**
     * Called when the minigame completes successfully (player wins).
     */
    void onComplete();

    /**
     * Called when the minigame times out (player loses).
     */
    void onTimeout();

    /**
     * Updates the minigame display (ActionBar, etc.).
     */
    void updateDisplay();
}
