package net.democracycraft.homelandSecurity.internal.data.config.minigame;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;

/**
 * Base configuration class for all minigames.
 * <p>
 * Implements {@link TimedMinigameConfig}, {@link TitledMinigameConfig}, and {@link BaseMinigameConfig}
 * to provide full minigame configuration through interface composition.
 */
@Configurable(name = "GeneratedMinigameConfig")
public class MinigameConfig implements TimedMinigameConfig, TitledMinigameConfig, BaseMinigameConfig {

    // TitledMinigameConfig fields
    @ConfigValue(fieldName = "title-minimessage", comment = "Title displayed to the player (MiniMessage format). Placeholders: %player_name%, %minigame_type%")
    protected String titleMiniMessage;

    @ConfigValue(fieldName = "subtitle-minimessage", comment = "Subtitle displayed below the title (MiniMessage format). Placeholders: %player_name%, %minigame_type%")
    protected String subtitleMiniMessage;

    @ConfigValue(fieldName = "title-fade-in-ticks", comment = "Title fade in duration in ticks")
    protected int titleFadeInTicks;

    @ConfigValue(fieldName = "title-stay-ticks", comment = "Title stay duration in ticks")
    protected int titleStayTicks;

    @ConfigValue(fieldName = "title-fade-out-ticks", comment = "Title fade out duration in ticks")
    protected int titleFadeOutTicks;

    // TimedMinigameConfig fields
    @ConfigValue(fieldName = "duration-seconds", comment = "Duration of the minigame in seconds")
    protected int durationSeconds;

    @ConfigValue(fieldName = "actionbar-format", comment = "ActionBar format with placeholders: %time%, %time_seconds%, %total_time%, %progress%")
    protected String actionbarFormat;

    @ConfigValue(fieldName = "actionbar-paused-format", comment = "ActionBar format when paused")
    protected String actionbarPausedFormat;

    @ConfigValue(fieldName = "show-actionbar", comment = "Whether to show the ActionBar timer display")
    protected boolean showActionbar;

    @ConfigValue(fieldName = "message-timeout", comment = "Message shown when time runs out (MiniMessage format)")
    protected String messageTimeout;

    @ConfigValue(fieldName = "message-paused", comment = "Message shown when minigame is paused (MiniMessage format)")
    protected String messagePaused;

    @ConfigValue(fieldName = "message-resumed", comment = "Message shown when minigame is resumed (MiniMessage format)")
    protected String messageResume;

    @ConfigValue(fieldName = "sound-timeout", comment = "Sound played when time runs out (empty to disable)")
    protected String soundTimeout;

    // BaseMinigameConfig fields
    @ConfigValue(fieldName = "message-start", comment = "Message shown when the minigame starts (MiniMessage format)")
    protected String messageStart;

    @ConfigValue(fieldName = "message-complete", comment = "Message shown on successful completion (MiniMessage format)")
    protected String messageComplete;

    @ConfigValue(fieldName = "message-cancelled", comment = "Message shown when minigame is cancelled (MiniMessage format)")
    protected String messageCancelled;

    @ConfigValue(fieldName = "sound-start", comment = "Sound played when minigame starts (empty to disable)")
    protected String soundStart;

    @ConfigValue(fieldName = "sound-complete", comment = "Sound played on successful completion (empty to disable)")
    protected String soundComplete;

    // TitledMinigameConfig implementation
    @Override
    public String getTitleMiniMessage() { return titleMiniMessage; }

    @Override
    public String getSubtitleMiniMessage() { return subtitleMiniMessage; }

    @Override
    public int getTitleFadeInTicks() { return titleFadeInTicks; }

    @Override
    public int getTitleStayTicks() { return titleStayTicks; }

    @Override
    public int getTitleFadeOutTicks() { return titleFadeOutTicks; }

    // TimedMinigameConfig implementation
    @Override
    public int getDurationSeconds() { return durationSeconds; }

    @Override
    public String getActionbarFormat() { return actionbarFormat; }

    @Override
    public String getActionbarPausedFormat() { return actionbarPausedFormat; }

    @Override
    public boolean isShowActionbar() { return showActionbar; }

    @Override
    public String getMessageTimeout() { return messageTimeout; }

    @Override
    public String getMessagePaused() { return messagePaused; }

    @Override
    public String getMessageResume() { return messageResume; }

    @Override
    public String getSoundTimeout() { return soundTimeout; }

    // BaseMinigameConfig implementation
    @Override
    public String getMessageStart() { return messageStart; }

    @Override
    public String getMessageComplete() { return messageComplete; }

    @Override
    public String getMessageCancelled() { return messageCancelled; }

    @Override
    public String getSoundStart() { return soundStart; }

    @Override
    public String getSoundComplete() { return soundComplete; }
}
