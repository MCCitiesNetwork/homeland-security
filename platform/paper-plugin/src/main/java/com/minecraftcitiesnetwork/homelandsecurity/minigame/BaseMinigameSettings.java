package com.minecraftcitiesnetwork.homelandsecurity.minigame;

import org.jetbrains.annotations.NotNull;


/**
 * Configuration interface for minigames with basic lifecycle messages and sounds.
 */
public interface BaseMinigameSettings {

    @NotNull String messageStart();

    @NotNull String messageComplete();

    @NotNull String messageCancelled();

    @NotNull String soundStart();

    @NotNull String soundComplete();
}
