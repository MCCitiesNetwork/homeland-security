package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/claim-case-confirm-menu.yml}, as
 * Configurate reads them. {@link ClaimCaseConfirmMenuConfig} is built from this and is what the
 * plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record ClaimCaseConfirmMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("info-text-minimessage") String infoTextMiniMessage,
        @Setting("info-text-width") int infoTextWidth,
        @Setting("confirm-button-minimessage") String confirmButtonMiniMessage,
        @Setting("confirm-button-width") int confirmButtonWidth,
        @Setting("cancel-button-minimessage") String cancelButtonMiniMessage,
        @Setting("cancel-button-width") int cancelButtonWidth
) {
}
