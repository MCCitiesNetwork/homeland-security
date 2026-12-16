package com.minecraftcitiesnetwork.homelandsecurity.investigation.search;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/admin-search-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record AdminSearchMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("results-title-area") @Required @NotNull String resultsTitleArea,
        @Setting("results-title-subject") @Required @NotNull String resultsTitleSubject,
        @Setting("results-summary-minimessage") @Required @NotNull String resultsSummaryMiniMessage,
        @Setting("player-input-label-minimessage") @Required @NotNull String playerInputLabelMiniMessage,
        @Setting("player-input-max-length") int playerInputMaxLength,
        @Setting("type-input-label-minimessage") @Required @NotNull String typeInputLabelMiniMessage,
        @Setting("type-suspect-label-minimessage") @Required @NotNull String typeSuspectLabelMiniMessage,
        @Setting("type-victim-label-minimessage") @Required @NotNull String typeVictimLabelMiniMessage,
        @Setting("type-detective-label-minimessage") @Required @NotNull String typeDetectiveLabelMiniMessage,
        @Setting("resolution-input-label-minimessage") @Required @NotNull String resolutionInputLabelMiniMessage,
        @Setting("resolution-default-label-minimessage") @Required @NotNull String resolutionDefaultLabelMiniMessage,
        @Setting("resolution-self-defence-label-minimessage") @Required @NotNull String resolutionSelfDefenceLabelMiniMessage,
        @Setting("search-label") @Required @NotNull String searchLabel,
        @Setting("result-row-minimessage") @Required @NotNull String resultRowMiniMessage,
        @Setting("no-results-minimessage") @Required @NotNull String noResultsMiniMessage,
        @Setting("new-search-label") @Required @NotNull String newSearchLabel,
        @Setting("no-query-status") @Required @NotNull String noQueryStatus,
        @Setting("player-not-found-status") @Required @NotNull String playerNotFoundStatus
) implements ScreenSettings {

    public AdminSearchMenuSettings {
        playerInputMaxLength = Math.max(1, playerInputMaxLength);
    }
}
