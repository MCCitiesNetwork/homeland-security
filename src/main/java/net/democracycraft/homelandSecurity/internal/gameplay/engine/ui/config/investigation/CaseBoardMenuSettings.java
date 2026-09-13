package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/case-board-menu.yml}, as Configurate
 * reads them. {@link CaseBoardMenuConfig} is built from this and is what the plugin uses; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record CaseBoardMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("nothing-minimessage") String nothingMiniMessage,
        @Setting("unclaimed-button-minimessage") String unclaimedButtonMiniMessage,
        @Setting("yours-button-minimessage") String yoursButtonMiniMessage,
        @Setting("others-button-minimessage") String othersButtonMiniMessage,
        @Setting("closed-button-minimessage") String closedButtonMiniMessage,
        @Setting("unclaimed-title-minimessage") String unclaimedTitleMiniMessage,
        @Setting("yours-title-minimessage") String yoursTitleMiniMessage,
        @Setting("others-title-minimessage") String othersTitleMiniMessage,
        @Setting("closed-title-minimessage") String closedTitleMiniMessage,
        @Setting("unclaimed-entry-minimessage") String unclaimedEntryMiniMessage,
        @Setting("yours-entry-minimessage") String yoursEntryMiniMessage,
        @Setting("others-entry-minimessage") String othersEntryMiniMessage,
        @Setting("closed-entry-minimessage") String closedEntryMiniMessage,
        @Setting("previous-page-button-minimessage") String previousPageButtonMiniMessage,
        @Setting("next-page-button-minimessage") String nextPageButtonMiniMessage,
        @Setting("page-info-minimessage") String pageInfoMiniMessage,
        @Setting("back-button-minimessage") String backButtonMiniMessage,
        @Setting("close-button-minimessage") String closeButtonMiniMessage,
        @Setting("section-button-width") int sectionButtonWidth,
        @Setting("entry-width") int entryWidth,
        @Setting("entries-per-page") int entriesPerPage,
        @Setting("page-button-width") int pageButtonWidth,
        @Setting("close-button-width") int closeButtonWidth
) {
}
