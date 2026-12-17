package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/case-admin-clues-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record CaseAdminCluesMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("info-minimessage") @Required @NotNull String infoMiniMessage,
        @Setting("count-minimessage") @Required @NotNull String countMiniMessage,
        @Setting("row-entry") @Required @NotNull String rowEntry,
        @Setting("empty-line") @Required @NotNull String emptyLine,
        @Setting("give-label") @Required @NotNull String giveLabel,
        @Setting("given-result") @Required @NotNull String givenResult,
        @Setting("none-status") @Required @NotNull String noneStatus
) implements ScreenSettings {
}
