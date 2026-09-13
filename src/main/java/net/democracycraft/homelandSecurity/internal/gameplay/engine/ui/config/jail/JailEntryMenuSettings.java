package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/jail/jail-entry-menu.yml}, as Configurate reads
 * them. {@link JailEntryMenuConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record JailEntryMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("entry-detail-minimessage") String entryDetailMiniMessage,
        @Setting("entry-detail-width") int entryDetailWidth,
        @Setting("audit-button-minimessage") String auditButtonMiniMessage,
        @Setting("audit-button-width") int auditButtonWidth,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth
) {
}
