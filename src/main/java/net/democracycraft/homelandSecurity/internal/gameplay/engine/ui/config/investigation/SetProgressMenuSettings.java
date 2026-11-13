package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/set-progress-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record SetProgressMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-minimessage") String infoMiniMessage,
        @Setting("progress-input-label") String progressInputLabel,
        @Setting("confirm-label") String confirmLabel,
        @Setting("refused-status") String refusedStatus,
        @Setting("updated-status") String updatedStatus,
        @Setting("not-on-case-status") String notOnCaseStatus
) implements ScreenSettings {
}
