package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.game;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/clue-search-init-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it
 * in the file.
 */
@ConfigSerializable
public record ClueSearchInitMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("clue-name-minimessage") String clueNameMiniMessage,
        @Setting("clue-description-minimessage") String clueDescriptionMiniMessage,
        @Setting("owner-info-mini-message") String ownerInfoMiniMessage,
        @Setting("corpse-head-display-height") int corpseHeadDisplayHeight,
        @Setting("corpse-head-display-width") int corpseHeadDisplayWidth,
        @Setting("start-search-label") String startSearchLabel,
        @Setting("start-search-button-tooltip") String startSearchButtonTooltip,
        @Setting("already-searched-status") String alreadySearchedStatus,
        @Setting("in-minigame-status") String inMinigameStatus
) implements ScreenSettings {
}
