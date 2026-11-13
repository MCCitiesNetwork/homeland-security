package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/investigation-item-clue-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the
 * file.
 */
@ConfigSerializable
public record InvestigationItemClueMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("clue-name-minimessage") String clueNameMiniMessage,
        @Setting("clue-description-minimessage") String clueDescriptionMiniMessage,
        @Setting("owner-info-mini-message") String ownerInfoMiniMessage,
        @Setting("item-clue-display-width") int itemClueDisplayWidth,
        @Setting("item-clue-display-height") int itemClueDisplayHeight
) implements ScreenSettings {
}
