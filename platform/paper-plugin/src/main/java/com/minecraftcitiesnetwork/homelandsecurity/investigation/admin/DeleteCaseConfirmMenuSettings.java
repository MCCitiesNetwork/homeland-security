package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/delete-case-confirm-menu.yml}, as
 * Configurate reads them. {@link DeleteCaseConfirmMenuConfig} is the screen's text, read from this; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record DeleteCaseConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("info-line") @Required @NotNull String infoLine,
        @Setting("records-line") @Required @NotNull String recordsLine,
        @Setting("kept-jailing-entry") @Required @NotNull String keptJailingEntry,
        @Setting("fines-text-minimessage") @Required @NotNull String finesTextMiniMessage,
        @Setting("confirm-label") @Required @NotNull String confirmLabel,
        @Setting("deleted-result") @Required @NotNull String deletedResult,
        @Setting("records-failed-status-minimessage") @Required @NotNull String recordsFailedStatusMiniMessage,
        @Setting("rows-failed-status-minimessage") @Required @NotNull String rowsFailedStatusMiniMessage
) implements ScreenSettings {
}
