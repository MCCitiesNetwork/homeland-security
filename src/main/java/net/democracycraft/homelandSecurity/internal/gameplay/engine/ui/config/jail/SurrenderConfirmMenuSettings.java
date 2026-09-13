package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/surrender-confirm-menu.yml}, as Configurate
 * reads them. {@link SurrenderConfirmMenuConfig} is built from this and is what the plugin uses;
 * what each setting does is written above it in the file.
 */
@ConfigSerializable
public record SurrenderConfirmMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("info-line-minimessage") String infoLineMiniMessage,
        @Setting("charges-line-minimessage") String chargesLineMiniMessage,
        @Setting("sentence-line-minimessage") String sentenceLineMiniMessage,
        @Setting("comparison-line-minimessage") String comparisonLineMiniMessage,
        @Setting("destination-line-minimessage") String destinationLineMiniMessage,
        @Setting("body-width") int bodyWidth,
        @Setting("confirm-button-minimessage") String confirmButtonMiniMessage,
        @Setting("confirm-button-width") int confirmButtonWidth,
        @Setting("cancel-button-minimessage") String cancelButtonMiniMessage,
        @Setting("cancel-button-width") int cancelButtonWidth,
        @Setting("surrendered-minimessage") String surrenderedMiniMessage
) {
}
