package com.minecraftcitiesnetwork.homelandsecurity.fine;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/outstanding-debts-menu.yml}, as Configurate
 * reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record OutstandingDebtsMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("count-minimessage") @Required @NotNull String countMiniMessage,
        @Setting("none-minimessage") @Required @NotNull String noneMiniMessage,
        @Setting("no-matches-minimessage") @Required @NotNull String noMatchesMiniMessage,
        @Setting("row-minimessage") @Required @NotNull String rowMiniMessage,
        @Setting("in-progress-marker") @Required @NotNull String inProgressMarker,
        @Setting("unnamed-government-text") @Required @NotNull String unnamedGovernmentText,
        @Setting("find-input-label") @Required @NotNull String findInputLabel,
        @Setting("government-input-label") @Required @NotNull String governmentInputLabel,
        @Setting("all-governments-label") @Required @NotNull String allGovernmentsLabel,
        @Setting("sort-input-label") @Required @NotNull String sortInputLabel,
        @Setting("sort-largest-label") @Required @NotNull String sortLargestLabel,
        @Setting("sort-oldest-label") @Required @NotNull String sortOldestLabel,
        @Setting("sort-in-progress-label") @Required @NotNull String sortInProgressLabel,
        @Setting("gone-status-minimessage") @Required @NotNull String goneStatusMiniMessage
) implements ScreenSettings {
}
