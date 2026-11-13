package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/wanted-level-history-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record WantedLevelHistoryMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("past-title-subject") String pastTitleSubject,
        @Setting("no-history-message-minimessage") String noHistoryMessageMiniMessage,
        @Setting("history-entry-minimessage") String historyEntryMiniMessage,
        @Setting("no-past-message-minimessage") String noPastMessageMiniMessage,
        @Setting("past-entry-minimessage") String pastEntryMiniMessage,
        @Setting("past-label") String pastLabel,
        @Setting("outstanding-label") String outstandingLabel,
        @Setting("track-label") String trackLabel,
        @Setting("stop-track-label") String stopTrackLabel
) implements ScreenSettings {
}
