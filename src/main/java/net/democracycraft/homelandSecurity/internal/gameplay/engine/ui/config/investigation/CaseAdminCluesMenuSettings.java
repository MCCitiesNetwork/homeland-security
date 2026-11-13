package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/case-admin-clues-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record CaseAdminCluesMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-minimessage") String infoMiniMessage,
        @Setting("count-minimessage") String countMiniMessage,
        @Setting("row-minimessage") String rowMiniMessage,
        @Setting("empty-minimessage") String emptyMiniMessage,
        @Setting("give-label") String giveLabel,
        @Setting("given-status") String givenStatus,
        @Setting("none-status") String noneStatus
) implements ScreenSettings {
}
