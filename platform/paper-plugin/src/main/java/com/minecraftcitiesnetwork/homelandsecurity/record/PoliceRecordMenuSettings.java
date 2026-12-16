package com.minecraftcitiesnetwork.homelandsecurity.record;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/police-record-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record PoliceRecordMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("player-name-minimessage") @Required @NotNull String playerNameMiniMessage,
        @Setting("created-at-minimessage") @Required @NotNull String createdAtMiniMessage,
        @Setting("completed-investigations-label-minimessage") @Required @NotNull String completedInvestigationsLabelMiniMessage,
        @Setting("case-archive-label") @Required @NotNull String caseArchiveLabel
) implements ScreenSettings {
}
