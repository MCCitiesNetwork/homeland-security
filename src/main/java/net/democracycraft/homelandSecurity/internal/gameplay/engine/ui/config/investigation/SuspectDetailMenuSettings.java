package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/suspect-detail-menu.yml}, as
 * Configurate reads them. {@link SuspectDetailMenuConfig} is built from this and is what the plugin
 * uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record SuspectDetailMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("suspect-detail-minimessage") String suspectDetailMiniMessage,
        @Setting("suspect-detail-width") int suspectDetailWidth,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth
) {
}
