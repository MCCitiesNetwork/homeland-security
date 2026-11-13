package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.dialog;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/locked-feature-notification-dialog.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in the
 * file.
 */
@ConfigSerializable
public record LockedFeatureNotificationDialogSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("body-text") String bodyText
) implements ScreenSettings {
}
