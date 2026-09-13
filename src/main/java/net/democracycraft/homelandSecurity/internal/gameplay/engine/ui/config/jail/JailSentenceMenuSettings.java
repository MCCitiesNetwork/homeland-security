package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/jail-sentence-menu.yml}, as Configurate reads
 * them. {@link JailSentenceMenuConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record JailSentenceMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("status-serving-minimessage") String statusServingMiniMessage,
        @Setting("status-paused-minimessage") String statusPausedMiniMessage,
        @Setting("status-fugitive-minimessage") String statusFugitiveMiniMessage,
        @Setting("remaining-line-minimessage") String remainingLineMiniMessage,
        @Setting("info-line-minimessage") String infoLineMiniMessage,
        @Setting("body-width") int bodyWidth,
        @Setting("close-button-minimessage") String closeButtonMiniMessage,
        @Setting("close-button-width") int closeButtonWidth,
        @Setting("not-serving-minimessage") String notServingMiniMessage
) {
}
