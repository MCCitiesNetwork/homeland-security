package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/police-record-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record PoliceRecordMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("player-name-minimessage") String playerNameMiniMessage,
        @Setting("created-at-minimessage") String createdAtMiniMessage,
        @Setting("completed-investigations-label-minimessage") String completedInvestigationsLabelMiniMessage,
        @Setting("case-archive-label") String caseArchiveLabel
) implements ScreenSettings {
}
