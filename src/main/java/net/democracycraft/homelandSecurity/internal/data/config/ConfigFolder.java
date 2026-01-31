package net.democracycraft.homelandSecurity.internal.data.config;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.jspecify.annotations.NonNull;

import java.io.File;

public enum ConfigFolder {

    DRIVEN_CLUES("driven-clues"),
    CLUE_COLLECTOR("clue-collector"),
    GAME_CONFIGS("game-config"),
    MENU_CONFIGS("menu-config"),
    INVESTIGATION_MENUS("menu-config/investigation"),;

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
