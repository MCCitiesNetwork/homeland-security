package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/processing-list-menu.yml}, as Configurate
 * reads them. {@link ProcessingRoomListMenuConfig} is built from this and is what the plugin uses;
 * what each setting does is written above it in the file.
 */
@ConfigSerializable
public record ProcessingRoomListMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("room-item-button-minimessage") String roomItemButtonMiniMessage,
        @Setting("room-item-button-width") int roomItemButtonWidth,
        @Setting("previous-page-button-minimessage") String previousPageButtonMiniMessage,
        @Setting("previous-page-button-width") int previousPageButtonWidth,
        @Setting("next-page-button-minimessage") String nextPageButtonMiniMessage,
        @Setting("next-page-button-width") int nextPageButtonWidth,
        @Setting("page-info-minimessage") String pageInfoMiniMessage,
        @Setting("page-info-width") int pageInfoWidth,
        @Setting("no-rooms-minimessage") String noRoomsMiniMessage,
        @Setting("close-button-minimessage") String closeButtonMiniMessage,
        @Setting("close-button-width") int closeButtonWidth
) {
}
