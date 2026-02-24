package net.democracycraft.homelandSecurity.api.gameplay.minigame;

import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * A minigame with a time limit and configurable ActionBar display.
 * <p>
 * TimedMinigame extends the base Minigame interface with additional methods
 * for managing time display formatting and countdown.
 */
public interface TimedMinigame extends Minigame {

    /**
     * Gets the formatted ActionBar component for display.
     * <p>
     * This uses the configured format with placeholders replaced.
     *
     * @return the formatted ActionBar text
     */
    @NotNull String getFormattedActionBar();

    /**
     * Gets the remaining time formatted as a string (e.g., "02:30").
     *
     * @return formatted time string
     */
    @NotNull String getFormattedTime();

    /**
     * Gets the progress percentage (0-100).
     *
     * @return progress percentage
     */
    int getProgressPercentage();

    /**
     * Adds time to the remaining time.
     *
     * @param seconds seconds to add (can be negative to subtract)
     */
    void addTime(int seconds);

    /**
     * Sets the remaining time directly.
     *
     * @param seconds new remaining time in seconds
     */
    void setRemainingTime(int seconds);
}
