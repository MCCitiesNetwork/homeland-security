package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/record-investigation-entry-menu.yml}, as
 * Configurate reads them. {@link RecordInvestigationEntryMenuConfig} is built from this and is what
 * the plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record RecordInvestigationEntryMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("entry-detail-minimessage") String entryDetailMiniMessage,
        @Setting("entry-detail-width") int entryDetailWidth,
        @Setting("open-investigation-button-minimessage") String openInvestigationButtonMiniMessage,
        @Setting("open-investigation-button-width") int openInvestigationButtonWidth,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth
) {
}
