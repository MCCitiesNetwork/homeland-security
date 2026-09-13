package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/investigation-clue-list-menu.yml},
 * as Configurate reads them. {@link InvestigationClueListMenuConfig} is built from this and is what
 * the plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record InvestigationClueListMenuSettings(
        @Setting("investigation-title-width") int investigationTitleWidth,
        @Setting("investigation-menu-title-minimessage") String investigationMenuTitleMiniMessage,
        @Setting("investigation-name-minimessage") String investigationNameMiniMessage,
        @Setting("investigation-status-minimessage") String investigationStatusMiniMessage,
        @Setting("clue-item-button-minimessage") String clueItemButtonMiniMessage,
        @Setting("clue-item-button-width") int clueItemButtonWidth,
        @Setting("clue-reveal-item-minimessage") String clueRevealItemMiniMessage,
        @Setting("clue-reveal-corpse-minimessage") String clueRevealCorpseMiniMessage,
        @Setting("clue-reveal-unknown-minimessage") String clueRevealUnknownMiniMessage,
        @Setting("clue-type-label-minimessage") String clueTypeLabelMiniMessage,
        @Setting("clue-type-label-width") int clueTypeLabelWidth,
        @Setting("next-page-button-minimessage") String nextPageButtonMiniMessage,
        @Setting("next-page-button-width") int nextPageButtonWidth,
        @Setting("previous-page-button-minimessage") String previousPageButtonMiniMessage,
        @Setting("previous-page-button-width") int previousPageButtonWidth,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth,
        @Setting("no-clues-minimessage") String noCluesMiniMessage
) {
}
