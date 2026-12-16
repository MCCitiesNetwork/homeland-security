package com.minecraftcitiesnetwork.homelandsecurity.text;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Shows a player a line above their hotbar that is hard to miss, for something they must stop
 * doing at once. Behind this so what raises one can be built in a test with no scheduler.
 */
@FunctionalInterface
public interface ActionBarAlert {

    /** Shows nothing: for where there is nobody to show it to. */
    @NotNull ActionBarAlert NONE = (_, _, _) -> { };

    /**
     * @param line  the alert
     * @param flash the same alert drawn another way; the two alternate
     */
    void flash(@NotNull Player player, @NotNull Component line, @NotNull Component flash);
}
