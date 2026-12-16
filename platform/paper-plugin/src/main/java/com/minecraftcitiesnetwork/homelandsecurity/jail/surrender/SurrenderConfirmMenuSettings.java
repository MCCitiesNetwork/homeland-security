package com.minecraftcitiesnetwork.homelandsecurity.jail.surrender;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/surrender-confirm-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record SurrenderConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("info-line-minimessage") @Required @NotNull String infoLineMiniMessage,
        @Setting("charges-line-minimessage") @Required @NotNull String chargesLineMiniMessage,
        @Setting("sentence-line-minimessage") @Required @NotNull String sentenceLineMiniMessage,
        @Setting("comparison-line-minimessage") @Required @NotNull String comparisonLineMiniMessage,
        @Setting("destination-line-minimessage") @Required @NotNull String destinationLineMiniMessage,
        @Setting("confirm-button-label") @Required @NotNull String confirmButtonLabel,
        @Setting("cancel-button-label") @Required @NotNull String cancelButtonLabel,
        @Setting("left-room-text") @Required @NotNull String leftRoomText,
        @Setting("not-available-text") @Required @NotNull String notAvailableText,
        @Setting("surrender-failed-text") @Required @NotNull String surrenderFailedText,
        @Setting("no-jail-text") @Required @NotNull String noJailText,
        @Setting("surrendered-minimessage") @Required @NotNull String surrenderedMiniMessage
) implements ScreenSettings {
}
