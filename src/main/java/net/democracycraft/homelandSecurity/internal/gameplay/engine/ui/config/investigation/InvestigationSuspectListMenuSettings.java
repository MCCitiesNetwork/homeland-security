package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in
 * {@code game-config/menu-config/investigation/investigation-suspect-list-menu.yml}, as Configurate
 * reads them. {@link InvestigationSuspectListMenuConfig} is built from this and is what the plugin
 * uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record InvestigationSuspectListMenuSettings(
        @Setting("investigation-title-width") int investigationTitleWidth,
        @Setting("investigation-menu-title-minimessage") String investigationMenuTitleMiniMessage,
        @Setting("investigation-name-minimessage") String investigationNameMiniMessage,
        @Setting("investigation-status-minimessage") String investigationStatusMiniMessage,
        @Setting("suspect-item-button-minimessage") String suspectItemButtonMiniMessage,
        @Setting("suspect-item-button-width") int suspectItemButtonWidth,
        @Setting("suspect-role-label-minimessage") String suspectRoleLabelMiniMessage,
        @Setting("suspect-role-label-width") int suspectRoleLabelWidth,
        @Setting("next-page-button-minimessage") String nextPageButtonMiniMessage,
        @Setting("next-page-button-width") int nextPageButtonWidth,
        @Setting("previous-page-button-minimessage") String previousPageButtonMiniMessage,
        @Setting("previous-page-button-width") int previousPageButtonWidth,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth,
        @Setting("no-suspects-minimessage") String noSuspectsMiniMessage,
        @Setting("suspect-head-display-width") int suspectHeadDisplayWidth,
        @Setting("suspect-head-display-height") int suspectHeadDisplayHeight
) {
}
