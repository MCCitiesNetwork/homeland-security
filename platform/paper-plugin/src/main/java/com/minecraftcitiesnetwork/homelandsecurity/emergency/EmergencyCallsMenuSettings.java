package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/emergency-calls-menu.yml}, as
 * Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record EmergencyCallsMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("count-minimessage") @Required @NotNull String countMiniMessage,
        @Setting("none-minimessage") @Required @NotNull String noneMiniMessage,
        @Setting("call-row-minimessage") @Required @NotNull String callRowMiniMessage,
        @Setting("unknown-world-text") @Required @NotNull String unknownWorldText
) implements ScreenSettings {
}
