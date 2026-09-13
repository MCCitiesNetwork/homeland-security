package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/clue-search-init-menu.yml}, as Configurate reads
 * them. {@link ClueSearchInitMenuConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record ClueSearchInitMenuSettings(
        @Setting("clue-title-width") int clueTitleWidth,
        @Setting("clue-description-width") int clueDescriptionWidth,
        @Setting("clue-menu-title-minimessage") String clueMenuTitleMiniMessage,
        @Setting("clue-name-minimessage") String clueNameMiniMessage,
        @Setting("clue-description-minimessage") String clueDescriptionMiniMessage,
        @Setting("owner-info-mini-message") String ownerInfoMiniMessage,
        @Setting("corpse-head-display-height") int corpseHeadDisplayHeight,
        @Setting("corpse-head-display-width") int corpseHeadDisplayWidth,
        @Setting("start-search-button-label") String startSearchButtonLabel,
        @Setting("start-search-button-tooltip") String startSearchButtonTooltip,
        @Setting("start-search-button-width") int startSearchButtonWidth,
        @Setting("close-button-minimessage") String closeButtonMiniMessage,
        @Setting("close-button-width") int closeButtonWidth
) {
}
