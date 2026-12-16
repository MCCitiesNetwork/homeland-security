package com.minecraftcitiesnetwork.homelandsecurity.replay;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenSettings;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/replay/replay-settings-menu.yml}, as Configurate
 * reads them. {@link ReplaySettingsMenuConfig} is the screen's text, read from this; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record ReplaySettingsMenuSettings(
        @Setting("title-area") @Required @NotNull String titleArea,
        @Setting("title-subject") @Required @NotNull String titleSubject,
        @Setting("status-text-minimessage") @Required @NotNull String statusTextMiniMessage,
        @Setting("state-preparing-label") @Required @NotNull String statePreparingLabel,
        @Setting("state-playing-label") @Required @NotNull String statePlayingLabel,
        @Setting("state-paused-label") @Required @NotNull String statePausedLabel,
        @Setting("state-finished-label") @Required @NotNull String stateFinishedLabel,
        @Setting("direction-forward-label") @Required @NotNull String directionForwardLabel,
        @Setting("direction-reverse-label") @Required @NotNull String directionReverseLabel,
        @Setting("resume-label") @Required @NotNull String resumeLabel,
        @Setting("pause-label") @Required @NotNull String pauseLabel,
        @Setting("direction-button-label") @Required @NotNull String directionButtonLabel,
        @Setting("freecam-label") @Required @NotNull String freecamLabel,
        @Setting("lockcam-label") @Required @NotNull String lockcamLabel,
        @Setting("speed-input-label-minimessage") @Required @NotNull String speedInputLabelMiniMessage,
        @Setting("speed-input-step") double speedInputStep,
        @Setting("apply-speed-label") @Required @NotNull String applySpeedLabel,
        @Setting("reversed-status") @Required @NotNull String reversedStatus,
        @Setting("speed-set-status") @Required @NotNull String speedSetStatus,
        @Setting("finished-status") @Required @NotNull String finishedStatus,
        @Setting("not-seated-status") @Required @NotNull String notSeatedStatus,
        @Setting("paused-status") @Required @NotNull String pausedStatus,
        @Setting("watch-player-label") @Required @NotNull String watchPlayerLabel,
        @Setting("stop-label") @Required @NotNull String stopLabel,
        @Setting("watch-subject-minimessage") @Required @NotNull String watchSubjectMiniMessage,
        @Setting("watch-row-label") @Required @NotNull String watchRowLabel,
        @Setting("watch-none-text") @Required @NotNull String watchNoneText,
        @Setting("watch-ride-label") @Required @NotNull String watchRideLabel,
        @Setting("actor-off-stage-status") @Required @NotNull String actorOffStageStatus
) implements ScreenSettings {

    private static final double FALLBACK_SPEED_STEP = 0.25;

    /** A slider that cannot move is not a slider, so a step of zero or less is the fallback. */
    public ReplaySettingsMenuSettings {
        if (speedInputStep <= 0) {
            speedInputStep = FALLBACK_SPEED_STEP;
        }
    }
}
