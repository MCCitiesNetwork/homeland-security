package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.emergency;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/emergency-calls-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record EmergencyCallsMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("count-minimessage") String countMiniMessage,
        @Setting("none-minimessage") String noneMiniMessage,
        @Setting("row-minimessage") String rowMiniMessage,
        @Setting("unknown-world-text") String unknownWorldText
) implements ScreenSettings {
}
