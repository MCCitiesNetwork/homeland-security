package com.minecraftcitiesnetwork.homelandsecurity.fine;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/my-debts-menu.yml}, as Configurate reads
 * them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record MyDebtsMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("owed-minimessage") @Required @NotNull String owedMiniMessage,
        @Setting("row-minimessage") @Required @NotNull String rowMiniMessage,
        @Setting("none-minimessage") @Required @NotNull String noneMiniMessage,
        @Setting("unavailable-minimessage") @Required @NotNull String unavailableMiniMessage,
        @Setting("pay-all-label") @Required @NotNull String payAllLabel
) implements ScreenSettings {
}
