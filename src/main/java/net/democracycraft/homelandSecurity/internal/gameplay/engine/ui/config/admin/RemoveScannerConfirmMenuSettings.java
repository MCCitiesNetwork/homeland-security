package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.admin;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/remove-scanner-confirm-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record RemoveScannerConfirmMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-minimessage") String infoMiniMessage,
        @Setting("confirm-label") String confirmLabel,
        @Setting("removed-status") String removedStatus,
        @Setting("none-there-status") String noneThereStatus
) implements ScreenSettings {
}
