package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/delete-case-confirm-menu.yml}, as
 * Configurate reads them. {@link DeleteCaseConfirmMenuConfig} is the screen's text, read from this; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record DeleteCaseConfirmMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-text-minimessage") String infoTextMiniMessage,
        @Setting("records-text-minimessage") String recordsTextMiniMessage,
        @Setting("kept-jailing-line-minimessage") String keptJailingLineMiniMessage,
        @Setting("fines-text-minimessage") String finesTextMiniMessage,
        @Setting("confirm-label") String confirmLabel,
        @Setting("deleted-status-minimessage") String deletedStatusMiniMessage,
        @Setting("records-failed-status-minimessage") String recordsFailedStatusMiniMessage,
        @Setting("rows-failed-status-minimessage") String rowsFailedStatusMiniMessage
) implements ScreenSettings {
}
