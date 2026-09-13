package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/jail-list-menu.yml}, as Configurate reads
 * them. {@link JailListMenuConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record JailListMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("jail-item-button-minimessage") String jailItemButtonMiniMessage,
        @Setting("jail-item-button-width") int jailItemButtonWidth,
        @Setting("previous-page-button-minimessage") String previousPageButtonMiniMessage,
        @Setting("previous-page-button-width") int previousPageButtonWidth,
        @Setting("next-page-button-minimessage") String nextPageButtonMiniMessage,
        @Setting("next-page-button-width") int nextPageButtonWidth,
        @Setting("page-info-minimessage") String pageInfoMiniMessage,
        @Setting("page-info-width") int pageInfoWidth,
        @Setting("no-jails-minimessage") String noJailsMiniMessage,
        @Setting("close-button-minimessage") String closeButtonMiniMessage,
        @Setting("close-button-width") int closeButtonWidth
) {
}
