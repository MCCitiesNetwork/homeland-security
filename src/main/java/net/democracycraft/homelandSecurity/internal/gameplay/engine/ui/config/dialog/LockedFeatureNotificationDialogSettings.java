package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in
 * {@code game-config/menu-config/investigation/locked-feature-notification-dialog.yml}, as
 * Configurate reads them. {@link LockedFeatureNotificationDialogConfig} is built from this and is
 * what the plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record LockedFeatureNotificationDialogSettings(
        @Setting("title") String title,
        @Setting("body-text") String bodyText,
        @Setting("ok-button") String okButton,
        @Setting("ok-button-width") int okButtonWidth
) {
}
