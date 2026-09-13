package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/wanted-charge-remove-menu.yml}, as
 * Configurate reads them. {@link WantedChargeRemoveMenuConfig} is built from this and is what the
 * plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record WantedChargeRemoveMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("info-text-minimessage") String infoTextMiniMessage,
        @Setting("info-text-width") int infoTextWidth,
        @Setting("reason-input-label-minimessage") String reasonInputLabelMiniMessage,
        @Setting("reason-input-width") int reasonInputWidth,
        @Setting("reason-input-max-length") int reasonInputMaxLength,
        @Setting("confirm-button-minimessage") String confirmButtonMiniMessage,
        @Setting("confirm-button-width") int confirmButtonWidth,
        @Setting("cancel-button-minimessage") String cancelButtonMiniMessage,
        @Setting("cancel-button-width") int cancelButtonWidth,
        @Setting("removed-minimessage") String removedMiniMessage,
        @Setting("not-outstanding-minimessage") String notOutstandingMiniMessage,
        @Setting("missing-reason-minimessage") String missingReasonMiniMessage
) {
}
