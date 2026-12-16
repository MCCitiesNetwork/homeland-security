package com.minecraftcitiesnetwork.homelandsecurity.fine;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/pay-all-confirm-menu.yml}, as Configurate
 * reads them. A screen reads them through {@code ScreenText}; what each setting does is written above it in
 * the file.
 */
@ConfigSerializable
public record PayAllConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("covers-all-minimessage") @Required @NotNull String coversAllMiniMessage,
        @Setting("covers-part-minimessage") @Required @NotNull String coversPartMiniMessage,
        @Setting("covers-none-minimessage") @Required @NotNull String coversNoneMiniMessage,
        @Setting("confirm-label") @Required @NotNull String confirmLabel,
        @Setting("paid-status-minimessage") @Required @NotNull String paidStatusMiniMessage,
        @Setting("paid-in-full-status-minimessage") @Required @NotNull String paidInFullStatusMiniMessage,
        @Setting("nothing-taken-status-minimessage") @Required @NotNull String nothingTakenStatusMiniMessage,
        @Setting("unavailable-status-minimessage") @Required @NotNull String unavailableStatusMiniMessage,
        @Setting("nothing-owed-status-minimessage") @Required @NotNull String nothingOwedStatusMiniMessage
) implements ScreenSettings {
}
