package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/clue-search-init-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it
 * in the file.
 */
@ConfigSerializable
public record ClueSearchInitMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("clue-name-minimessage") @Required @NotNull String clueNameMiniMessage,
        @Setting("clue-description-minimessage") @Required @NotNull String clueDescriptionMiniMessage,
        @Setting("owner-info-mini-message") @Required @NotNull String ownerInfoMiniMessage,
        @Setting("corpse-head-display-height") int corpseHeadDisplayHeight,
        @Setting("corpse-head-display-width") int corpseHeadDisplayWidth,
        @Setting("start-search-label") @Required @NotNull String startSearchLabel,
        @Setting("start-search-button-tooltip") @Required @NotNull String startSearchButtonTooltip,
        @Setting("already-searched-status") @Required @NotNull String alreadySearchedStatus,
        @Setting("in-minigame-status") @Required @NotNull String inMinigameStatus,
        @Setting("search-running-status") @Required @NotNull String searchRunningStatus,
        @Setting("own-search-running-status") @Required @NotNull String ownSearchRunningStatus,
        @Setting("clues-not-carried-status") @Required @NotNull String cluesNotCarriedStatus
) implements ScreenSettings {
}
