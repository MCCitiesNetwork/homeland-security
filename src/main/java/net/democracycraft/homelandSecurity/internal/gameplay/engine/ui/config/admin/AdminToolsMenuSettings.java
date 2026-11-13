package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.admin;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/admin-tools-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record AdminToolsMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("scanners-label") String scannersLabel,
        @Setting("minigames-label") String minigamesLabel,
        @Setting("shots-label") String shotsLabel,
        @Setting("reload-label") String reloadLabel,
        @Setting("reloaded-status") String reloadedStatus,
        @Setting("reloaded-without-tools-status") String reloadedWithoutToolsStatus
) implements ScreenSettings {
}
