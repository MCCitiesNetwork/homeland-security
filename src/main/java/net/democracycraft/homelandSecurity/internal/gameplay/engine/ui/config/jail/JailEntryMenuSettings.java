package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/jail-entry-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record JailEntryMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("entry-detail-minimessage") String entryDetailMiniMessage,
        @Setting("audit-button-label") String auditButtonLabel
) implements ScreenSettings {
}
