package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.admin;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/shots-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record ShotsMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("firearms-minimessage") String firearmsMiniMessage,
        @Setting("judged-minimessage") String judgedMiniMessage,
        @Setting("dropped-minimessage") String droppedMiniMessage,
        @Setting("in-flight-minimessage") String inFlightMiniMessage,
        @Setting("refresh-label") String refreshLabel
) implements ScreenSettings {
}
