package com.minecraftcitiesnetwork.homelandsecurity.config;

import org.jetbrains.annotations.NotNull;

public enum ConfigFolder {

    /** The data folder itself: {@code config.yml}, which is read with every other file on a reload. */
    ROOT(""),
    GAME_CONFIGS("game-config"),
    DRIVEN_CLUES("game-config/driven-clues"),
    CLUE_COLLECTOR("game-config/clue-collector"),
    MENU_CONFIGS("game-config/menu-config"),
    INVESTIGATION_MENUS("game-config/menu-config/investigation"),
    RECORD_MENUS("game-config/menu-config/record"),
    JAIL_MENUS("game-config/menu-config/jail"),
    REPLAY_MENUS("game-config/menu-config/replay"),
    TOOL_CONFIGS("game-config/tool-configs"),
    NOTIFICATION_CONFIGS("game-config/notification-config"),

    /** Everything the fight replay tunes: playback, the actors' physics, the pause cutter. */
    REPLAY_CONFIGS("game-config/replay"),

    /** Navigation budgets, kept apart because pathfinding serves whoever needs a route. */
    PATHFINDING_CONFIGS("game-config/pathfinding");

    private final @NotNull String folderName;

    ConfigFolder(@NotNull String folderName) {
        this.folderName = folderName;
    }

    /**
     * The folder's path relative to the plugin's data folder and inside the jar, as written above.
     * <p>
     * Exposed so nothing has to keep a second copy of this mapping: a hand-maintained duplicate goes
     * stale the moment a folder is added here, which is the precise failure this enum exists to
     * prevent.
     */
    public @NotNull String folderName() {
        return folderName;
    }

    /**
     * Where a file in this folder is shipped inside the jar, and where it lives under the data
     * folder - the same relative path in both places.
     */
    public @NotNull String resourcePath(@NotNull String fileName) {
        return folderName.isEmpty() ? fileName : folderName + "/" + fileName;
    }
}
