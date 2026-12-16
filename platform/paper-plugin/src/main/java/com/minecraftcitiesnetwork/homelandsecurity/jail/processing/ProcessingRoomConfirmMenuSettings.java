package com.minecraftcitiesnetwork.homelandsecurity.jail.processing;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/processing-confirm-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record ProcessingRoomConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("title-area-alone") @Required @NotNull String titleAreaAlone,
        @Setting("confirm-button-label") @Required @NotNull String confirmButtonLabel,
        @Setting("info-text-minimessage") @Required @NotNull String infoTextMiniMessage,
        @Setting("alone-text") @Required @NotNull String aloneText
) implements ScreenSettings {
}
