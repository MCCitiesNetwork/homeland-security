package com.minecraftcitiesnetwork.homelandsecurity.minigame;

import com.minecraftcitiesnetwork.homelandsecurity.config.SoundSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.LinkedHashMap;
import java.util.Map;


/**
 * Base configuration class for all minigames.
 * <p>
 * Implements {@link TimedMinigameSettings}, {@link TitledMinigameSettings}, and {@link BaseMinigameSettings}
 * to provide full minigame configuration through interface composition.
 */
@ConfigSerializable
public class MinigameSettings implements TimedMinigameSettings, TitledMinigameSettings, BaseMinigameSettings, SoundSettings {

    // TitledMinigameSettings fields
    // Configurate sets each field after the object is made, and every key is required; the blank
    // start only keeps a field from ever being null.
    @Setting("title-minimessage")
    @Required
    protected @NotNull String titleMiniMessage = "";

    @Setting("subtitle-minimessage")
    @Required
    protected @NotNull String subtitleMiniMessage = "";

    @Setting("title-fade-in-ticks")
    protected int titleFadeInTicks;

    @Setting("title-stay-ticks")
    protected int titleStayTicks;

    @Setting("title-fade-out-ticks")
    protected int titleFadeOutTicks;

    // TimedMinigameSettings fields
    @Setting("duration-seconds")
    protected int durationSeconds;

    @Setting("actionbar-format")
    @Required
    protected @NotNull String actionbarFormat = "";

    @Setting("actionbar-paused-format")
    @Required
    protected @NotNull String actionbarPausedFormat = "";

    @Setting("show-actionbar")
    protected boolean showActionbar;

    @Setting("message-timeout")
    @Required
    protected @NotNull String messageTimeout = "";

    @Setting("message-paused-by-staff")
    @Required
    protected @NotNull String messagePausedByStaff = "";

    @Setting("message-resumed")
    @Required
    protected @NotNull String messageResumed = "";

    @Setting("sound-timeout")
    @Required
    protected @NotNull String soundTimeout = "";

    // BaseMinigameSettings fields
    @Setting("message-start")
    @Required
    protected @NotNull String messageStart = "";

    @Setting("message-complete")
    @Required
    protected @NotNull String messageComplete = "";

    @Setting("message-cancelled")
    @Required
    protected @NotNull String messageCancelled = "";

    @Setting("sound-start")
    @Required
    protected @NotNull String soundStart = "";

    @Setting("sound-complete")
    @Required
    protected @NotNull String soundComplete = "";

    // TitledMinigameSettings implementation
    @Override
    public @NotNull String titleMiniMessage() { return titleMiniMessage; }

    @Override
    public @NotNull String subtitleMiniMessage() { return subtitleMiniMessage; }

    @Override
    public int titleFadeInTicks() { return titleFadeInTicks; }

    @Override
    public int titleStayTicks() { return titleStayTicks; }

    @Override
    public int titleFadeOutTicks() { return titleFadeOutTicks; }

    // TimedMinigameSettings implementation
    @Override
    public int durationSeconds() { return durationSeconds; }

    @Override
    public @NotNull String actionbarFormat() { return actionbarFormat; }

    @Override
    public @NotNull String actionbarPausedFormat() { return actionbarPausedFormat; }

    @Override
    public boolean isShowActionbar() { return showActionbar; }

    @Override
    public @NotNull String messageTimeout() { return messageTimeout; }

    @Override
    public @NotNull String messagePausedByStaff() { return messagePausedByStaff; }

    @Override
    public @NotNull String messageResumed() { return messageResumed; }

    @Override
    public @NotNull String soundTimeout() { return soundTimeout; }

    // BaseMinigameSettings implementation
    @Override
    public @NotNull String messageStart() { return messageStart; }

    @Override
    public @NotNull String messageComplete() { return messageComplete; }

    @Override
    public @NotNull String messageCancelled() { return messageCancelled; }

    @Override
    public @NotNull String soundStart() { return soundStart; }

    @Override
    public @NotNull String soundComplete() { return soundComplete; }

    @Override
    public @NotNull Map<String, String> soundKeys() {
        Map<String, String> sounds = new LinkedHashMap<>();
        sounds.put("sound-timeout", soundTimeout);
        sounds.put("sound-start", soundStart);
        sounds.put("sound-complete", soundComplete);
        return sounds;
    }
}
