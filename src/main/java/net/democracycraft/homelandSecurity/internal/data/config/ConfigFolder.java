package net.democracycraft.homelandSecurity.internal.data.config;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.jspecify.annotations.NonNull;

import java.io.File;

public enum ConfigFolder {

    GAME_CONFIGS("game-config"),
    DRIVEN_CLUES("game-config/driven-clues"),
    CLUE_COLLECTOR("game-config/clue-collector"),
    MENU_CONFIGS("game-config/menu-config"),
    INVESTIGATION_MENUS("game-config/menu-config/investigation"),
    RECORD_MENUS("game-config/menu-config/record"),
    JAIL_MENUS("game-config/menu-config/jail"),
    TOOL_CONFIGS("game-config/tool-configs"),
    NOTIFICATION_CONFIGS("game-config/notification-config");

    private final String folderName;

    ConfigFolder(String folderName) {
        this.folderName = folderName;
    }

    public @NonNull File getFolder(@NonNull HomelandSecurity plugin) {
        File baseDir = plugin.getDataFolder();
        File folder = new File(baseDir, folderName);
        if (!folder.exists()) {
            folder.mkdirs();
        }
        return folder;
    }
}
