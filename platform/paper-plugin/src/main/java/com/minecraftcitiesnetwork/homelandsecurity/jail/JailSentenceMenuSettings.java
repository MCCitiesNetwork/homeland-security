package com.minecraftcitiesnetwork.homelandsecurity.jail;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/jail-sentence-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record JailSentenceMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("status-serving-minimessage") @Required @NotNull String statusServingMiniMessage,
        @Setting("status-paused-minimessage") @Required @NotNull String statusPausedMiniMessage,
        @Setting("status-fugitive-minimessage") @Required @NotNull String statusFugitiveMiniMessage,
        @Setting("remaining-line-minimessage") @Required @NotNull String remainingLineMiniMessage,
        @Setting("info-line-minimessage") @Required @NotNull String infoLineMiniMessage
) implements ScreenSettings {
}
