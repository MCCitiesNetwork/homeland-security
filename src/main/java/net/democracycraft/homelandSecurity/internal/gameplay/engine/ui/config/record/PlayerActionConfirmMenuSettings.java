package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/record/player-action-confirm-menu.yml}, as
 * Configurate reads them: the area, one section of text for each action, and the refusals the
 * actions share. What each setting does is written above it in the file.
 */
@ConfigSerializable
public record PlayerActionConfirmMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("track") ActionText track,
        @Setting("stop-track") ActionText stopTrack,
        @Setting("clear-wanted") ActionText clearWanted,
        @Setting("forgive") ActionText forgive,
        @Setting("release") ActionText release,
        @Setting("track-offline-status") String trackOfflineStatus,
        @Setting("forgive-none-status") String forgiveNoneStatus,
        @Setting("release-not-serving-status") String releaseNotServingStatus,
        @Setting("failed-status") String failedStatus
) {

    /**
     * What one action's confirmation says.
     *
     * @param titleSubject the subject part of the title
     * @param body         what will happen
     * @param confirmLabel the one action button
     * @param doneStatus   the line the file shows once it is done
     */
    @ConfigSerializable
    public record ActionText(
            @Setting("title-subject") String titleSubject,
            @Setting("body-minimessage") String body,
            @Setting("confirm-label") String confirmLabel,
            @Setting("done-status") String doneStatus
    ) {
    }
}
