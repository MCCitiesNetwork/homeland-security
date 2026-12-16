package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/drop-case-confirm-menu.yml}, as
 * Configurate reads them. What each setting does is written above it in the file.
 */
@ConfigSerializable
public record DropCaseConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("info-text-minimessage") @Required @NotNull String infoTextMiniMessage,
        @Setting("confirm-label") @Required @NotNull String confirmLabel,
        @Setting("dropped-status-minimessage") @Required @NotNull String droppedStatusMiniMessage,
        @Setting("unavailable-status-minimessage") @Required @NotNull String unavailableStatusMiniMessage) implements ScreenSettings {
}
