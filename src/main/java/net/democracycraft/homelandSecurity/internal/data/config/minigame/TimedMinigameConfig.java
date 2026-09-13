package net.democracycraft.homelandSecurity.internal.data.config.minigame;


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
public interface TimedMinigameConfig {

    int getDurationSeconds();

    String getActionbarFormat();

    String getActionbarPausedFormat();

    boolean isShowActionbar();

    String getMessageTimeout();

    String getMessagePaused();

    String getMessageResume();

    String getSoundTimeout();
}
