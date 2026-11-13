package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/record-investigation-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record RecordInvestigationListMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("player-name-minimessage") String playerNameMiniMessage,
        @Setting("no-investigations-message-minimessage") String noInvestigationsMessageMiniMessage,
        @Setting("investigation-entry-minimessage") String investigationEntryMiniMessage
) implements ScreenSettings {
}
