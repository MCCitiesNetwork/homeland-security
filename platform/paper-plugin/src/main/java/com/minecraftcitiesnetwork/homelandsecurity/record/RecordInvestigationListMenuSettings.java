package com.minecraftcitiesnetwork.homelandsecurity.record;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/record-investigation-menu.yml}, as Configurate reads them. A screen
 * reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record RecordInvestigationListMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("player-name-minimessage") @Required @NotNull String playerNameMiniMessage,
        @Setting("no-investigations-message-minimessage") @Required @NotNull String noInvestigationsMessageMiniMessage,
        @Setting("investigation-entry-minimessage") @Required @NotNull String investigationEntryMiniMessage
) implements ScreenSettings {
}
