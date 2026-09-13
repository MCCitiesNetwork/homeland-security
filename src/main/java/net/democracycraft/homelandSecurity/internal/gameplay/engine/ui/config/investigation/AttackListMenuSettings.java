package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/attack-list-menu.yml}, as
 * Configurate reads them. {@link AttackListMenuConfig} is built from this and is what the plugin
 * uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record AttackListMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("menu-title-width") int menuTitleWidth,
        @Setting("page-info-minimessage") String pageInfoMiniMessage,
        @Setting("page-info-width") int pageInfoWidth,
        @Setting("attack-entry-minimessage") String attackEntryMiniMessage,
        @Setting("attack-entry-width") int attackEntryWidth,
        @Setting("attack-item-height") int attackItemHeight,
        @Setting("attack-item-width") int attackItemWidth,
        @Setting("no-attacks-minimessage") String noAttacksMiniMessage,
        @Setting("previous-page-button-minimessage") String previousPageButtonMiniMessage,
        @Setting("previous-page-button-width") int previousPageButtonWidth,
        @Setting("next-page-button-minimessage") String nextPageButtonMiniMessage,
        @Setting("next-page-button-width") int nextPageButtonWidth,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("back-button-width") int backButtonWidth,
        @Setting("items-per-page") int itemsPerPage
) {
}
