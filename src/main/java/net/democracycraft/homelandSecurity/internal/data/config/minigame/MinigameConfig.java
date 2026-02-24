package net.democracycraft.homelandSecurity.internal.data.config.minigame;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;

/**
 * Base configuration class for all minigames.
 * <p>
 * ActionBar placeholders:
 * <ul>
 *   <li>{@code %time%} - Formatted remaining time (MM:SS)</li>
 *   <li>{@code %time_seconds%} - Remaining time in seconds</li>
 *   <li>{@code %total_time%} - Total duration (MM:SS)</li>
 *   <li>{@code %progress%} - Progress percentage (0-100)</li>
 * </ul>
 */
@Configurable(name = "GeneratedMinigameConfig")
public class MinigameConfig {

    @ConfigValue(fieldName = "duration-seconds", comment = "Duration of the minigame in seconds")
    protected int durationSeconds;

    @ConfigValue(fieldName = "actionbar-format", comment = "ActionBar format with placeholders: %time%, %time_seconds%, %total_time%, %progress%")
    protected String actionbarFormat;

    @ConfigValue(fieldName = "actionbar-paused-format", comment = "ActionBar format when paused")
    protected String actionbarPausedFormat;

    @ConfigValue(fieldName = "message-start", comment = "Message shown when the minigame starts (MiniMessage format)")
    protected String messageStart;

    @ConfigValue(fieldName = "message-complete", comment = "Message shown on successful completion (MiniMessage format)")
    protected String messageComplete;

    @ConfigValue(fieldName = "message-timeout", comment = "Message shown when time runs out (MiniMessage format)")
    protected String messageTimeout;

    @ConfigValue(fieldName = "message-cancelled", comment = "Message shown when minigame is cancelled (MiniMessage format)")
    protected String messageCancelled;

    @ConfigValue(fieldName = "message-paused", comment = "Message shown when minigame is paused (MiniMessage format)")
    protected String messagePaused;

    @ConfigValue(fieldName = "message-resumed", comment = "Message shown when minigame is resumed (MiniMessage format)")
    protected String messageResume;

    @ConfigValue(fieldName = "show-actionbar", comment = "Whether to show the ActionBar timer display")
    protected boolean showActionbar;

    @ConfigValue(fieldName = "sound-start", comment = "Sound played when minigame starts (empty to disable)")
    protected String soundStart;

    @ConfigValue(fieldName = "sound-complete", comment = "Sound played on successful completion (empty to disable)")
    protected String soundComplete;

    @ConfigValue(fieldName = "sound-timeout", comment = "Sound played when time runs out (empty to disable)")
    protected String soundTimeout;

    public int getDurationSeconds() { return durationSeconds; }
    public String getActionbarFormat() { return actionbarFormat; }
    public String getActionbarPausedFormat() { return actionbarPausedFormat; }
    public String getMessageStart() { return messageStart; }
    public String getMessageComplete() { return messageComplete; }
    public String getMessageTimeout() { return messageTimeout; }
    public String getMessageCancelled() { return messageCancelled; }
    public String getMessagePaused() { return messagePaused; }
    public String getMessageResume() { return messageResume; }
    public boolean isShowActionbar() { return showActionbar; }
    public String getSoundStart() { return soundStart; }
    public String getSoundComplete() { return soundComplete; }
    public String getSoundTimeout() { return soundTimeout; }
}
