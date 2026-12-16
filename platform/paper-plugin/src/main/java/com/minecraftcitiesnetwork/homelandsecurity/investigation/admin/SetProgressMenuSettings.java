package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/set-progress-menu.yml}, as Configurate reads them.
 * A screen reads them through {@code ScreenText}; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record SetProgressMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("info-line") @Required @NotNull String infoLine,
        @Setting("progress-input-label") @Required @NotNull String progressInputLabel,
        @Setting("confirm-label") @Required @NotNull String confirmLabel,
        @Setting("refused-status") @Required @NotNull String refusedStatus,
        @Setting("updated-status") @Required @NotNull String updatedStatus,
        @Setting("not-on-case-status") @Required @NotNull String notOnCaseStatus
) implements ScreenSettings {
}
