package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/remove-detective-confirm-menu.yml}, as
 * Configurate reads them. {@link RemoveDetectiveConfirmMenuConfig} is the screen's text, read from this; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record RemoveDetectiveConfirmMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-text-minimessage") String infoTextMiniMessage,
        @Setting("last-detective-text-minimessage") String lastDetectiveTextMiniMessage,
        @Setting("confirm-label") String confirmLabel,
        @Setting("removed-status-minimessage") String removedStatusMiniMessage,
        @Setting("removed-none-left-status-minimessage") String removedNoneLeftStatusMiniMessage,
        @Setting("not-on-case-minimessage") String notOnCaseMiniMessage
) implements ScreenSettings {
}
