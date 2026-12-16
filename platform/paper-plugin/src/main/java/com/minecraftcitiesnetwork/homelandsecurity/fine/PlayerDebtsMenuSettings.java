package com.minecraftcitiesnetwork.homelandsecurity.fine;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/player-debts-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record PlayerDebtsMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("owed-line") @Required @NotNull String owedLine,
        @Setting("row-minimessage") @Required @NotNull String rowMiniMessage,
        @Setting("none-minimessage") @Required @NotNull String noneMiniMessage,
        @Setting("unnamed-government-text") @Required @NotNull String unnamedGovernmentText,
        @Setting("gone-status") @Required @NotNull String goneStatus
) implements ScreenSettings {
}
