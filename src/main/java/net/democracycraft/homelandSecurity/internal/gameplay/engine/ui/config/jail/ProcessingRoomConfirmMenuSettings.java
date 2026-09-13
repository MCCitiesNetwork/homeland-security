package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/processing-confirm-menu.yml}, as Configurate
 * reads them. {@link ProcessingRoomConfirmMenuConfig} is built from this and is what the plugin
 * uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record ProcessingRoomConfirmMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("confirm-button-minimessage") String confirmButtonMiniMessage,
        @Setting("confirm-button-width") int confirmButtonWidth,
        @Setting("cancel-button-minimessage") String cancelButtonMiniMessage,
        @Setting("cancel-button-width") int cancelButtonWidth,
        @Setting("info-text-minimessage") String infoTextMiniMessage,
        @Setting("info-text-width") int infoTextWidth
) {
}
