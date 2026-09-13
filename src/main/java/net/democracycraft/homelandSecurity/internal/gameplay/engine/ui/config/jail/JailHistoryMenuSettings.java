package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/jail-history-menu.yml}, as Configurate reads
 * them. {@link JailHistoryMenuConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record JailHistoryMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("menu-title-width") int menuTitleWidth,
        @Setting("player-name-minimessage") String playerNameMiniMessage,
        @Setting("player-name-width") int playerNameWidth,
        @Setting("no-jail-history-message-minimessage") String noJailHistoryMessageMiniMessage,
        @Setting("jail-event-minimessage") String jailEventMiniMessage,
        @Setting("jail-event-width") int jailEventWidth,
        @Setting("page-info-minimessage") String pageInfoMiniMessage,
        @Setting("page-info-width") int pageInfoWidth,
        @Setting("previous-page-button-minimessage") String previousPageButtonMiniMessage,
        @Setting("previous-page-button-width") int previousPageButtonWidth,
        @Setting("next-page-button-minimessage") String nextPageButtonMiniMessage,
        @Setting("next-page-button-width") int nextPageButtonWidth,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth
) {
}
