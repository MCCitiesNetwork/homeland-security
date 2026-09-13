package net.democracycraft.homelandSecurity.internal.data.config.minigame;


/**
 * Configuration interface for minigames with a title display.
 * <p>
 * Title placeholders:
 * <ul>
 *   <li>{@code %player_name%} - Name of the player</li>
 *   <li>{@code %minigame_type%} - Type/name of the minigame</li>
 * </ul>
 */
public interface TitledMinigameConfig {

    String getTitleMiniMessage();

    String getSubtitleMiniMessage();

    int getTitleFadeInTicks();

    int getTitleStayTicks();

    int getTitleFadeOutTicks();
}
