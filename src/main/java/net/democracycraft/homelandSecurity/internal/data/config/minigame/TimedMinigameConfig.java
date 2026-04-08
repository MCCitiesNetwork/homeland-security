package net.democracycraft.homelandSecurity.internal.data.config.minigame;

import net.democracycraft.democracyLib.api.config.ConfigValue;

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

    @ConfigValue(fieldName = "duration-seconds", comment = "Duration of the minigame in seconds")
    int getDurationSeconds();

    @ConfigValue(fieldName = "actionbar-format", comment = "ActionBar format with placeholders: %time%, %time_seconds%, %total_time%, %progress%")
    String getActionbarFormat();

    @ConfigValue(fieldName = "actionbar-paused-format", comment = "ActionBar format when paused")
    String getActionbarPausedFormat();

    @ConfigValue(fieldName = "show-actionbar", comment = "Whether to show the ActionBar timer display")
    boolean isShowActionbar();

    @ConfigValue(fieldName = "message-timeout", comment = "Message shown when time runs out (MiniMessage format)")
    String getMessageTimeout();

    @ConfigValue(fieldName = "message-paused", comment = "Message shown when minigame is paused (MiniMessage format)")
    String getMessagePaused();

    @ConfigValue(fieldName = "message-resumed", comment = "Message shown when minigame is resumed (MiniMessage format)")
    String getMessageResume();

    @ConfigValue(fieldName = "sound-timeout", comment = "Sound played when time runs out (empty to disable)")
    String getSoundTimeout();
}
