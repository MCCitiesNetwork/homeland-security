package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/delete-voided-case-confirm-menu.yml},
 * as Configurate reads them. A screen reads them through {@code ScreenText}; what each setting does is
 * written above it in the file.
 */
@ConfigSerializable
public record DeleteVoidedCaseConfirmMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("info-text-minimessage") String infoTextMiniMessage,
        @Setting("confirm-label") String confirmLabel,
        @Setting("deleted-status") String deletedStatus
) implements ScreenSettings {
}
