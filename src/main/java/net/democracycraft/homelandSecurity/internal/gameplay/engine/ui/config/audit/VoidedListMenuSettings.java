package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/voided-list-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record VoidedListMenuSettings(
        @Setting("admin-search-button-label") String adminSearchButtonLabel,
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("empty-text-minimessage") String emptyTextMiniMessage,
        @Setting("row-label-minimessage") String rowLabelMiniMessage,
        @Setting("row-tooltip-minimessage") String rowTooltipMiniMessage,
        @Setting("not-cleared-marker") String notClearedMarker,
        @Setting("no-players-text") String noPlayersText,
        @Setting("find-input-label") String findInputLabel,
        @Setting("showing-input-label") String showingInputLabel,
        @Setting("showing-to-review-label") String showingToReviewLabel,
        @Setting("showing-upheld-label") String showingUpheldLabel,
        @Setting("showing-records-not-cleared-label") String showingRecordsNotClearedLabel,
        @Setting("showing-all-label") String showingAllLabel,
        @Setting("matches-text-minimessage") String matchesTextMiniMessage,
        @Setting("no-matches-text-minimessage") String noMatchesTextMiniMessage,
        @Setting("upheld-marker") String upheldMarker
) implements ScreenSettings {
}
