package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/player-action-confirm-menu.yml}, as
 * Configurate reads them: the area, one section of text for each action, and the refusals the
 * actions share. What each setting does is written above it in the file.
 */
@ConfigSerializable
public record PlayerActionConfirmMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("track") @Required @NotNull ActionTextSettings track,
        @Setting("stop-track") @Required @NotNull ActionTextSettings stopTrack,
        @Setting("clear-wanted") @Required @NotNull ActionTextSettings clearWanted,
        @Setting("forgive") @Required @NotNull ActionTextSettings forgive,
        @Setting("release") @Required @NotNull ActionTextSettings release,
        @Setting("track-offline-status") @Required @NotNull String trackOfflineStatus,
        @Setting("track-off-result") @Required @NotNull String trackOffResult,
        @Setting("track-self-result") @Required @NotNull String trackSelfResult,
        @Setting("stop-track-none-result") @Required @NotNull String stopTrackNoneResult,
        @Setting("forgive-none-status") @Required @NotNull String forgiveNoneStatus,
        @Setting("release-not-serving-status") @Required @NotNull String releaseNotServingStatus,
        @Setting("failed-status") @Required @NotNull String failedStatus
) {

    /**
     * What one action's confirmation says.
     *
     * @param titleSubject the subject part of the title
     * @param bodyLine     what will happen
     * @param confirmLabel the one action button
     * @param doneStatus   the line the file shows once it is done
     */
    @ConfigSerializable
    public record ActionTextSettings(
            @Setting("title-subject") @Required @NotNull String titleSubject,
            @Setting("body-line") @Required @NotNull String bodyLine,
            @Setting("confirm-label") @Required @NotNull String confirmLabel,
            @Setting("done-status") @Required @NotNull String doneStatus
    ) {
    }
}
