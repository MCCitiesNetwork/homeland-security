package com.minecraftcitiesnetwork.homelandsecurity.admin;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/shots-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record ShotsMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("firearms-minimessage") @Required @NotNull String firearmsMiniMessage,
        @Setting("judged-minimessage") @Required @NotNull String judgedMiniMessage,
        @Setting("dropped-minimessage") @Required @NotNull String droppedMiniMessage,
        @Setting("in-flight-minimessage") @Required @NotNull String inFlightMiniMessage,
        @Setting("refresh-label") @Required @NotNull String refreshLabel
) implements ScreenSettings {
}
