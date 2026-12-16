package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/remove-detective-confirm-menu.yml}, as
 * Configurate reads them. {@link RemoveDetectiveConfirmMenuConfig} is the screen's text, read from this; what each setting does is written above it
 * in the file.
 */
@ConfigSerializable
public record RemoveDetectiveConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("info-line") @Required @NotNull String infoLine,
        @Setting("last-detective-text-minimessage") @Required @NotNull String lastDetectiveTextMiniMessage,
        @Setting("confirm-label") @Required @NotNull String confirmLabel,
        @Setting("removed-status-minimessage") @Required @NotNull String removedStatusMiniMessage,
        @Setting("removed-none-left-status-minimessage") @Required @NotNull String removedNoneLeftStatusMiniMessage,
        @Setting("not-on-case-minimessage") @Required @NotNull String notOnCaseMiniMessage
) implements ScreenSettings {
}
