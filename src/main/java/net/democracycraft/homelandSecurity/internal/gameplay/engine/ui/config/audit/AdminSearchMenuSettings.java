package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/admin-search-menu.yml}, as
 * Configurate reads them. {@link AdminSearchMenuConfig} is built from this and is what the plugin
 * uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record AdminSearchMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("player-input-label-minimessage") String playerInputLabelMiniMessage,
        @Setting("player-input-width") int playerInputWidth,
        @Setting("player-input-max-length") int playerInputMaxLength,
        @Setting("type-input-label-minimessage") String typeInputLabelMiniMessage,
        @Setting("type-input-width") int typeInputWidth,
        @Setting("type-suspect-label-minimessage") String typeSuspectLabelMiniMessage,
        @Setting("type-victim-label-minimessage") String typeVictimLabelMiniMessage,
        @Setting("type-detective-label-minimessage") String typeDetectiveLabelMiniMessage,
        @Setting("resolution-input-label-minimessage") String resolutionInputLabelMiniMessage,
        @Setting("resolution-input-width") int resolutionInputWidth,
        @Setting("resolution-default-label-minimessage") String resolutionDefaultLabelMiniMessage,
        @Setting("resolution-self-defence-label-minimessage") String resolutionSelfDefenceLabelMiniMessage,
        @Setting("search-button-minimessage") String searchButtonMiniMessage,
        @Setting("search-button-width") int searchButtonWidth,
        @Setting("result-row-minimessage") String resultRowMiniMessage,
        @Setting("result-row-width") int resultRowWidth,
        @Setting("no-results-minimessage") String noResultsMiniMessage,
        @Setting("page-info-minimessage") String pageInfoMiniMessage,
        @Setting("page-info-width") int pageInfoWidth,
        @Setting("previous-page-button-minimessage") String previousPageButtonMiniMessage,
        @Setting("next-page-button-minimessage") String nextPageButtonMiniMessage,
        @Setting("page-button-width") int pageButtonWidth,
        @Setting("new-search-button-minimessage") String newSearchButtonMiniMessage,
        @Setting("new-search-button-width") int newSearchButtonWidth,
        @Setting("items-per-page") int itemsPerPage
) {
}
