package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/admin-search-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record AdminSearchMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("results-title-area") String resultsTitleArea,
        @Setting("results-title-subject") String resultsTitleSubject,
        @Setting("results-summary-minimessage") String resultsSummaryMiniMessage,
        @Setting("player-input-label-minimessage") String playerInputLabelMiniMessage,
        @Setting("player-input-max-length") int playerInputMaxLength,
        @Setting("type-input-label-minimessage") String typeInputLabelMiniMessage,
        @Setting("type-suspect-label-minimessage") String typeSuspectLabelMiniMessage,
        @Setting("type-victim-label-minimessage") String typeVictimLabelMiniMessage,
        @Setting("type-detective-label-minimessage") String typeDetectiveLabelMiniMessage,
        @Setting("resolution-input-label-minimessage") String resolutionInputLabelMiniMessage,
        @Setting("resolution-default-label-minimessage") String resolutionDefaultLabelMiniMessage,
        @Setting("resolution-self-defence-label-minimessage") String resolutionSelfDefenceLabelMiniMessage,
        @Setting("search-label") String searchLabel,
        @Setting("result-row-minimessage") String resultRowMiniMessage,
        @Setting("no-results-minimessage") String noResultsMiniMessage,
        @Setting("new-search-label") String newSearchLabel,
        @Setting("no-query-status") String noQueryStatus,
        @Setting("player-not-found-status") String playerNotFoundStatus
) implements ScreenSettings {

    public AdminSearchMenuSettings {
        playerInputMaxLength = Math.max(1, playerInputMaxLength);
    }
}
