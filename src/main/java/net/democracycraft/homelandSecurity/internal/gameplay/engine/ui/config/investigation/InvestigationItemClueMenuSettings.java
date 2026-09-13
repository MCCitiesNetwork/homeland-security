package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/investigation-item-clue-menu.yml},
 * as Configurate reads them. {@link InvestigationItemClueMenuConfig} is built from this and is what
 * the plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record InvestigationItemClueMenuSettings(
        @Setting("clue-title-width") int clueTitleWidth,
        @Setting("clue-description-width") int clueDescriptionWidth,
        @Setting("clue-menu-title-minimessage") String clueMenuTitleMiniMessage,
        @Setting("clue-name-minimessage") String clueNameMiniMessage,
        @Setting("clue-description-minimessage") String clueDescriptionMiniMessage,
        @Setting("owner-info-mini-message") String ownerInfoMiniMessage,
        @Setting("item-clue-display-width") int itemClueDisplayWidth,
        @Setting("item-clue-display-height") int itemClueDisplayHeight,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth
) {
}
