package net.democracycraft.homelandSecurity.internal.data.config.minigame;

import net.democracycraft.democracyLib.api.config.ConfigValue;

/**
 * Configuration interface for minigames with basic lifecycle messages and sounds.
 */
public interface BaseMinigameConfig {

    @ConfigValue(fieldName = "message-start", comment = "Message shown when the minigame starts (MiniMessage format)")
    String getMessageStart();

    @ConfigValue(fieldName = "message-complete", comment = "Message shown on successful completion (MiniMessage format)")
    String getMessageComplete();

    @ConfigValue(fieldName = "message-cancelled", comment = "Message shown when minigame is cancelled (MiniMessage format)")
    String getMessageCancelled();

    @ConfigValue(fieldName = "sound-start", comment = "Sound played when minigame starts (empty to disable)")
    String getSoundStart();

    @ConfigValue(fieldName = "sound-complete", comment = "Sound played on successful completion (empty to disable)")
    String getSoundComplete();
}
