package com.minecraftcitiesnetwork.homelandsecurity.admin;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/remove-scanner-confirm-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record RemoveScannerConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("info-minimessage") @Required @NotNull String infoMiniMessage,
        @Setting("confirm-label") @Required @NotNull String confirmLabel,
        @Setting("removed-status") @Required @NotNull String removedStatus,
        @Setting("none-there-status") @Required @NotNull String noneThereStatus
) implements ScreenSettings {
}
