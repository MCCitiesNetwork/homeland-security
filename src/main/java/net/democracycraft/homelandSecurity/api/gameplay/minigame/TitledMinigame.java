package net.democracycraft.homelandSecurity.api.gameplay.minigame;

import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

/**
 * A minigame that has a configurable title displayed to the player.
 * <p>
 * The title is parsed from MiniMessage format and supports placeholders
 * such as {@code %player_name%}, {@code %time%}, etc.
 */
public interface TitledMinigame extends Minigame {

    /**
     * Gets the formatted title component for this minigame.
     * <p>
     * The title is parsed from the configured MiniMessage string
     * with all placeholders replaced.
     *
     * @return the formatted title component
     */
    @NotNull Component getTitle();
}
