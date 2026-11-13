package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/jail-sentence-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record JailSentenceMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("status-serving-minimessage") String statusServingMiniMessage,
        @Setting("status-paused-minimessage") String statusPausedMiniMessage,
        @Setting("status-fugitive-minimessage") String statusFugitiveMiniMessage,
        @Setting("remaining-line-minimessage") String remainingLineMiniMessage,
        @Setting("info-line-minimessage") String infoLineMiniMessage,
        @Setting("not-serving-minimessage") String notServingMiniMessage
) implements ScreenSettings {
}
