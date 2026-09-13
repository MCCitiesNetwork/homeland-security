package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/wanted-list-menu.yml}, as Configurate reads
 * them. {@link WantedListMenuConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record WantedListMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("page-info-minimessage") String pageInfoMiniMessage,
        @Setting("page-info-width") int pageInfoWidth,
        @Setting("wanted-entry-minimessage") String wantedEntryMiniMessage,
        @Setting("wanted-entry-width") int wantedEntryWidth,
        @Setting("no-wanted-minimessage") String noWantedMiniMessage,
        @Setting("previous-page-button-minimessage") String previousPageButtonMiniMessage,
        @Setting("previous-page-button-width") int previousPageButtonWidth,
        @Setting("next-page-button-minimessage") String nextPageButtonMiniMessage,
        @Setting("next-page-button-width") int nextPageButtonWidth,
        @Setting("charges-header-minimessage") String chargesHeaderMiniMessage,
        @Setting("charges-line-minimessage") String chargesLineMiniMessage,
        @Setting("charges-empty-minimessage") String chargesEmptyMiniMessage,
        @Setting("charges-more-minimessage") String chargesMoreMiniMessage,
        @Setting("track-hint-minimessage") String trackHintMiniMessage,
        @Setting("cancel-track-hint-minimessage") String cancelTrackHintMiniMessage,
        @Setting("offline-hint-minimessage") String offlineHintMiniMessage,
        @Setting("charges-max-lines") int chargesMaxLines,
        @Setting("online-button-minimessage") String onlineButtonMiniMessage,
        @Setting("offline-button-minimessage") String offlineButtonMiniMessage,
        @Setting("all-button-minimessage") String allButtonMiniMessage,
        @Setting("online-title-minimessage") String onlineTitleMiniMessage,
        @Setting("offline-title-minimessage") String offlineTitleMiniMessage,
        @Setting("all-title-minimessage") String allTitleMiniMessage,
        @Setting("nothing-minimessage") String nothingMiniMessage,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("close-button-minimessage") String closeButtonMiniMessage,
        @Setting("group-button-width") int groupButtonWidth,
        @Setting("close-button-width") int closeButtonWidth
) {
}
