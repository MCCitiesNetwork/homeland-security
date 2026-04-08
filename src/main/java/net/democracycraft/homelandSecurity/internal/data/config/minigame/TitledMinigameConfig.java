package net.democracycraft.homelandSecurity.internal.data.config.minigame;

import net.democracycraft.democracyLib.api.config.ConfigValue;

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

    @ConfigValue(fieldName = "title-minimessage", comment = "Title displayed to the player (MiniMessage format). Placeholders: %player_name%, %minigame_type%")
    String getTitleMiniMessage();

    @ConfigValue(fieldName = "subtitle-minimessage", comment = "Subtitle displayed below the title (MiniMessage format). Placeholders: %player_name%, %minigame_type%")
    String getSubtitleMiniMessage();

    @ConfigValue(fieldName = "title-fade-in-ticks", comment = "Title fade in duration in ticks")
    int getTitleFadeInTicks();

    @ConfigValue(fieldName = "title-stay-ticks", comment = "Title stay duration in ticks")
    int getTitleStayTicks();

    @ConfigValue(fieldName = "title-fade-out-ticks", comment = "Title fade out duration in ticks")
    int getTitleFadeOutTicks();
}
