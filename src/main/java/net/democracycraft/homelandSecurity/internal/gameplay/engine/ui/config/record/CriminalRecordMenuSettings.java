package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/criminal-record-menu.yml}, as Configurate
 * reads them. {@link CriminalRecordMenuConfig} is built from this and is what the plugin uses; what
 * each setting does is written above it in the file.
 */
@ConfigSerializable
public record CriminalRecordMenuSettings(
        @Setting("menu-title-minimessage") String menuTitleMiniMessage,
        @Setting("menu-title-width") int menuTitleWidth,
        @Setting("player-name-minimessage") String playerNameMiniMessage,
        @Setting("player-name-width") int playerNameWidth,
        @Setting("created-at-minimessage") String createdAtMiniMessage,
        @Setting("created-at-width") int createdAtWidth,
        @Setting("close-button-minimessage") String closeButtonMiniMessage,
        @Setting("close-button-width") int closeButtonWidth,
        @Setting("wanted-level-label-minimessage") String wantedLevelLabelMiniMessage,
        @Setting("wanted-level-label-width") int wantedLevelLabelWidth,
        @Setting("involved-investigations-label-minimessage") String involvedInvestigationsLabelMiniMessage,
        @Setting("involved-investigations-label-width") int involvedInvestigationsLabelWidth,
        @Setting("outstanding-debt-label-minimessage") String outstandingDebtLabelMiniMessage,
        @Setting("outstanding-debt-label-width") int outstandingDebtLabelWidth,
        @Setting("view-investigations-button-minimessage") String viewInvestigationsButtonMiniMessage,
        @Setting("view-investigations-button-width") int viewInvestigationsButtonWidth
) {
}
