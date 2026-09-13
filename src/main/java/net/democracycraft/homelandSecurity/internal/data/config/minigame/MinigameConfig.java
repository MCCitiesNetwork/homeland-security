package net.democracycraft.homelandSecurity.internal.data.config.minigame;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;


/**
 * Base configuration class for all minigames.
 * <p>
 * Implements {@link TimedMinigameConfig}, {@link TitledMinigameConfig}, and {@link BaseMinigameConfig}
 * to provide full minigame configuration through interface composition.
 */
@ConfigSerializable
public class MinigameConfig implements TimedMinigameConfig, TitledMinigameConfig, BaseMinigameConfig {

    // TitledMinigameConfig fields
    @Setting("title-minimessage")
    protected String titleMiniMessage;

    @Setting("subtitle-minimessage")
    protected String subtitleMiniMessage;

    @Setting("title-fade-in-ticks")
    protected int titleFadeInTicks;

    @Setting("title-stay-ticks")
    protected int titleStayTicks;

    @Setting("title-fade-out-ticks")
    protected int titleFadeOutTicks;

    // TimedMinigameConfig fields
    @Setting("duration-seconds")
    protected int durationSeconds;

    @Setting("actionbar-format")
    protected String actionbarFormat;

    @Setting("actionbar-paused-format")
    protected String actionbarPausedFormat;

    @Setting("show-actionbar")
    protected boolean showActionbar;

    @Setting("message-timeout")
    protected String messageTimeout;

    @Setting("message-paused")
    protected String messagePaused;

    @Setting("message-resumed")
    protected String messageResume;

    @Setting("sound-timeout")
    protected String soundTimeout;

    // BaseMinigameConfig fields
    @Setting("message-start")
    protected String messageStart;

    @Setting("message-complete")
    protected String messageComplete;

    @Setting("message-cancelled")
    protected String messageCancelled;

    @Setting("sound-start")
    protected String soundStart;

    @Setting("sound-complete")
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
