package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.replay;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenSettings;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

/**
 * The settings in {@code game-config/menu-config/replay/replay-settings-menu.yml}, as Configurate
 * reads them. {@link ReplaySettingsMenuConfig} is the screen's text, read from this; what each
 * setting does is written above it in the file.
 */
@ConfigSerializable
public record ReplaySettingsMenuSettings(
        @Setting("title-area") String titleArea,
        @Setting("title-subject") String titleSubject,
        @Setting("status-text-minimessage") String statusTextMiniMessage,
        @Setting("state-preparing-label") String statePreparingLabel,
        @Setting("state-playing-label") String statePlayingLabel,
        @Setting("state-paused-label") String statePausedLabel,
        @Setting("state-finished-label") String stateFinishedLabel,
        @Setting("direction-forward-label") String directionForwardLabel,
        @Setting("direction-reverse-label") String directionReverseLabel,
        @Setting("resume-label") String resumeLabel,
        @Setting("pause-label") String pauseLabel,
        @Setting("direction-button-label") String directionButtonLabel,
        @Setting("freecam-label") String freecamLabel,
        @Setting("lockcam-label") String lockcamLabel,
        @Setting("speed-input-label-minimessage") String speedInputLabelMiniMessage,
        @Setting("speed-input-step") double speedInputStep,
        @Setting("apply-speed-label") String applySpeedLabel,
        @Setting("reversed-status") String reversedStatus,
        @Setting("speed-set-status") String speedSetStatus,
        @Setting("finished-status") String finishedStatus,
        @Setting("not-seated-status") String notSeatedStatus,
        @Setting("paused-status") String pausedStatus,
        @Setting("watch-player-label") String watchPlayerLabel,
        @Setting("stop-label") String stopLabel,
        @Setting("watch-subject-minimessage") String watchSubjectMiniMessage,
        @Setting("watch-row-label") String watchRowLabel,
        @Setting("watch-none-text") String watchNoneText,
        @Setting("watch-ride-label") String watchRideLabel,
        @Setting("actor-off-stage-status") String actorOffStageStatus
) implements ScreenSettings {

    private static final double FALLBACK_SPEED_STEP = 0.25;

    /** A slider that cannot move is not a slider, so a step of zero or less is the fallback. */
    public ReplaySettingsMenuSettings {
        if (speedInputStep <= 0) {
            speedInputStep = FALLBACK_SPEED_STEP;
        }
    }
}
