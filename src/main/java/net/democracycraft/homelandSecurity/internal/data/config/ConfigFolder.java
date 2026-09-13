package net.democracycraft.homelandSecurity.internal.data.config;

import org.jspecify.annotations.NonNull;

public enum ConfigFolder {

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

    private final String folderName;

    ConfigFolder(String folderName) {
        this.folderName = folderName;
    }

    /**
     * The folder's path relative to the plugin's data folder and inside the jar, as written above.
     * <p>
     * Exposed so nothing has to keep a second copy of this mapping: a hand-maintained duplicate goes
     * stale the moment a folder is added here, which is the precise failure this enum exists to
     * prevent.
     */
    public @NonNull String getFolderName() {
        return folderName;
    }

    /**
     * Where a file in this folder is shipped inside the jar, and where it lives under the data
     * folder - the same relative path in both places.
     */
    public @NonNull String resourcePath(@NonNull String fileName) {
        return folderName + "/" + fileName;
    }
}
