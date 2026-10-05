package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/wanted-level-history-menu.yml}, as
 * Configurate reads them. {@link WantedLevelHistoryMenuConfig} is built from this and is what the
 * plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record WantedLevelHistoryMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("menu-title-width") int menuTitleWidth,
        @Setting("no-history-message-minimessage") String noHistoryMessageMiniMessage,
        @Setting("history-entry-minimessage") String historyEntryMiniMessage,
        @Setting("history-entry-width") int historyEntryWidth,
        @Setting("past-menu-title-minimessage") String pastMenuTitleMiniMessage,
        @Setting("no-past-message-minimessage") String noPastMessageMiniMessage,
        @Setting("past-entry-minimessage") String pastEntryMiniMessage,
        @Setting("past-button-minimessage") String pastButtonMiniMessage,
        @Setting("outstanding-button-minimessage") String outstandingButtonMiniMessage,
        @Setting("switch-button-width") int switchButtonWidth,
        @Setting("page-info-minimessage") String pageInfoMiniMessage,
        @Setting("page-info-width") int pageInfoWidth,
        @Setting("previous-page-button-minimessage") String previousPageButtonMiniMessage,
        @Setting("previous-page-button-width") int previousPageButtonWidth,
        @Setting("next-page-button-minimessage") String nextPageButtonMiniMessage,
        @Setting("next-page-button-width") int nextPageButtonWidth,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth,
        @Setting("track-button-minimessage") String trackButtonMiniMessage,
        @Setting("cancel-track-button-minimessage") String cancelTrackButtonMiniMessage,
        @Setting("track-button-width") int trackButtonWidth
) {
}
