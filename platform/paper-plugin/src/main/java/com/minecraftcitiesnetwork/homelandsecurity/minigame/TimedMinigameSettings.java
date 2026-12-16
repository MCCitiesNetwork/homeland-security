package com.minecraftcitiesnetwork.homelandsecurity.minigame;

import org.jetbrains.annotations.NotNull;


/**
 * Configuration interface for timed minigames.
 * <p>
 * ActionBar placeholders:
 * <ul>
 *   <li>{@code %time%} - Formatted remaining time (MM:SS)</li>
 *   <li>{@code %time_seconds%} - Remaining time in seconds</li>
 *   <li>{@code %total_time%} - Total duration (MM:SS)</li>
 *   <li>{@code %progress%} - Progress percentage (0-100)</li>
 * </ul>
 */
public interface TimedMinigameSettings {

    int durationSeconds();

    @NotNull String actionbarFormat();

    @NotNull String actionbarPausedFormat();

    boolean isShowActionbar();

    @NotNull String messageTimeout();

    @NotNull String messagePausedByStaff();

    @NotNull String messageResumed();

    @NotNull String soundTimeout();
}
