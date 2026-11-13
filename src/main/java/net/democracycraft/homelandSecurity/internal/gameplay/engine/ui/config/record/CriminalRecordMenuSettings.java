package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/criminal-record-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record CriminalRecordMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("player-name-minimessage") String playerNameMiniMessage,
        @Setting("created-at-minimessage") String createdAtMiniMessage,
        @Setting("wanted-level-label-minimessage") String wantedLevelLabelMiniMessage,
        @Setting("involved-investigations-label-minimessage") String involvedInvestigationsLabelMiniMessage,
        @Setting("outstanding-debt-label-minimessage") String outstandingDebtLabelMiniMessage,
        @Setting("case-history-label") String caseHistoryLabel,
        @Setting("wanted-points-label") String wantedPointsLabel,
        @Setting("jail-history-label") String jailHistoryLabel
) implements ScreenSettings {
}
