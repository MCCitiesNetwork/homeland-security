package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/audit-entry-menu.yml}, as
 * Configurate reads them. {@link AuditEntryMenuConfig} is built from this and is what the plugin
 * uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record AuditEntryMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("mode-investigation-label-minimessage") String modeInvestigationLabelMiniMessage,
        @Setting("mode-attack-label-minimessage") String modeAttackLabelMiniMessage,
        @Setting("mode-custom-label-minimessage") String modeCustomLabelMiniMessage,
        @Setting("investigation-row-minimessage") String investigationRowMiniMessage,
        @Setting("attack-row-minimessage") String attackRowMiniMessage,
        @Setting("custom-row-minimessage") String customRowMiniMessage,
        @Setting("row-width") int rowWidth,
        @Setting("no-results-minimessage") String noResultsMiniMessage,
        @Setting("empty-notice-minimessage") String emptyNoticeMiniMessage,
        @Setting("page-info-minimessage") String pageInfoMiniMessage,
        @Setting("page-info-width") int pageInfoWidth,
        @Setting("previous-page-button-minimessage") String previousPageButtonMiniMessage,
        @Setting("next-page-button-minimessage") String nextPageButtonMiniMessage,
        @Setting("mode-button-width") int modeButtonWidth,
        @Setting("page-button-width") int pageButtonWidth,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth,
        @Setting("items-per-page") int itemsPerPage
) {
}
