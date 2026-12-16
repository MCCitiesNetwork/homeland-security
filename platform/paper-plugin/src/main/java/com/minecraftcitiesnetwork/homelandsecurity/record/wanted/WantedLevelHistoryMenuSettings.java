package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/wanted-level-history-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record WantedLevelHistoryMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("past-title-subject") @Required @NotNull String pastTitleSubject,
        @Setting("no-history-message-minimessage") @Required @NotNull String noHistoryMessageMiniMessage,
        @Setting("history-entry-minimessage") @Required @NotNull String historyEntryMiniMessage,
        @Setting("no-past-message-minimessage") @Required @NotNull String noPastMessageMiniMessage,
        @Setting("past-entry-minimessage") @Required @NotNull String pastEntryMiniMessage,
        @Setting("past-label") @Required @NotNull String pastLabel,
        @Setting("outstanding-label") @Required @NotNull String outstandingLabel,
        @Setting("track-label") @Required @NotNull String trackLabel,
        @Setting("stop-track-label") @Required @NotNull String stopTrackLabel
) implements ScreenSettings {
}
