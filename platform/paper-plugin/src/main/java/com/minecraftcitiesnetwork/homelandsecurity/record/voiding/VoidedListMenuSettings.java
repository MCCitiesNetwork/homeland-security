package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/voided-list-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record VoidedListMenuSettings(
        @Setting("admin-search-button-label") @Required @NotNull String adminSearchButtonLabel,
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("empty-text-minimessage") @Required @NotNull String emptyTextMiniMessage,
        @Setting("row-label-minimessage") @Required @NotNull String rowLabelMiniMessage,
        @Setting("row-tooltip-minimessage") @Required @NotNull String rowTooltipMiniMessage,
        @Setting("not-cleared-marker") @Required @NotNull String notClearedMarker,
        @Setting("no-players-text") @Required @NotNull String noPlayersText,
        @Setting("find-input-label") @Required @NotNull String findInputLabel,
        @Setting("showing-input-label") @Required @NotNull String showingInputLabel,
        @Setting("showing-to-review-label") @Required @NotNull String showingToReviewLabel,
        @Setting("showing-upheld-label") @Required @NotNull String showingUpheldLabel,
        @Setting("showing-records-not-cleared-label") @Required @NotNull String showingRecordsNotClearedLabel,
        @Setting("showing-all-label") @Required @NotNull String showingAllLabel,
        @Setting("matches-line") @Required @NotNull String matchesLine,
        @Setting("no-matches-text-minimessage") @Required @NotNull String noMatchesTextMiniMessage,
        @Setting("upheld-marker") @Required @NotNull String upheldMarker
) implements ScreenSettings {
}
