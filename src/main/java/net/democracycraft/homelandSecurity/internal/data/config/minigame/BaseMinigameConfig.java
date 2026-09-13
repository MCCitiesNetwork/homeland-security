package net.democracycraft.homelandSecurity.internal.data.config.minigame;


/**
 * Configuration interface for minigames with basic lifecycle messages and sounds.
 */
public interface BaseMinigameConfig {

    String getMessageStart();

    String getMessageComplete();

    String getMessageCancelled();

    String getSoundStart();

    String getSoundComplete();
}
