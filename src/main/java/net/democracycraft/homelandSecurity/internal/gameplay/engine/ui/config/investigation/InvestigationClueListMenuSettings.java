package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/investigation-clue-list-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the
 * file.
 */
@ConfigSerializable
public record InvestigationClueListMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("investigation-name-minimessage") String investigationNameMiniMessage,
        @Setting("investigation-status-minimessage") String investigationStatusMiniMessage,
        @Setting("clue-item-button-minimessage") String clueItemButtonMiniMessage,
        @Setting("clue-reveal-item-minimessage") String clueRevealItemMiniMessage,
        @Setting("clue-reveal-corpse-minimessage") String clueRevealCorpseMiniMessage,
        @Setting("clue-reveal-unknown-minimessage") String clueRevealUnknownMiniMessage,
        @Setting("count-minimessage") String countMiniMessage,
        @Setting("no-clues-minimessage") String noCluesMiniMessage
) implements ScreenSettings {
}
