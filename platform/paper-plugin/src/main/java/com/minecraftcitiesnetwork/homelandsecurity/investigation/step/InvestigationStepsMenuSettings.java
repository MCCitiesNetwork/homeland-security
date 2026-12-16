package com.minecraftcitiesnetwork.homelandsecurity.investigation.step;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/investigation/investigation-steps-menu.yml}, as
 * Configurate reads them. {@link InvestigationStepsMenuConfig} is built from this and is what the
 * plugin uses; what each setting does is written above it in the file.
 */
@ConfigSerializable
public record InvestigationStepsMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("step-entry-minimessage") @Required @NotNull String stepEntryMiniMessage,
        @Setting("status-completed-minimessage") @Required @NotNull String statusCompletedMiniMessage,
        @Setting("status-current-minimessage") @Required @NotNull String statusCurrentMiniMessage,
        @Setting("status-pending-minimessage") @Required @NotNull String statusPendingMiniMessage,
        @Setting("track-label") @Required @NotNull String trackLabel,
        @Setting("tracked-status-minimessage") @Required @NotNull String trackedStatusMiniMessage
) implements ScreenSettings {
}
