package com.minecraftcitiesnetwork.homelandsecurity.minigame;

import org.jetbrains.annotations.NotNull;


/**
 * Configuration interface for minigames with a title display.
 * <p>
 * Title placeholders:
 * <ul>
 *   <li>{@code %player_name%} - Name of the player</li>
 *   <li>{@code %minigame_type%} - Type/name of the minigame</li>
 * </ul>
 */
public interface TitledMinigameSettings {

    @NotNull String titleMiniMessage();

    @NotNull String subtitleMiniMessage();

    int titleFadeInTicks();

    int titleStayTicks();

    int titleFadeOutTicks();
}
