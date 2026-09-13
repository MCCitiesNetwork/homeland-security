package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/step-detail-menu.yml}, as
 * Configurate reads them. {@link StepDetailMenuConfig} is built from this and is what the plugin
 * uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record StepDetailMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("description-width") int descriptionWidth,
        @Setting("info-width") int infoWidth,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth
) {
}
