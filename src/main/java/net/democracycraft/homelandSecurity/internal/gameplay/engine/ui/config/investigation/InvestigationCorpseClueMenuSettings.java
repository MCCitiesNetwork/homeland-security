package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/investigation-corpse-clue-menu.yml},
 * as Configurate reads them. {@link InvestigationCorpseClueMenuConfig} is built from this and is
 * what the plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record InvestigationCorpseClueMenuSettings(
        @Setting("clue-title-width") int clueTitleWidth,
        @Setting("clue-description-width") int clueDescriptionWidth,
        @Setting("clue-menu-title-minimessage") String clueMenuTitleMiniMessage,
        @Setting("clue-name-minimessage") String clueNameMiniMessage,
        @Setting("clue-description-minimessage") String clueDescriptionMiniMessage,
        @Setting("owner-info-mini-message") String ownerInfoMiniMessage,
        @Setting("corpse-head-display-height") int corpseHeadDisplayHeight,
        @Setting("corpse-head-display-width") int corpseHeadDisplayWidth,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth
) {
}
