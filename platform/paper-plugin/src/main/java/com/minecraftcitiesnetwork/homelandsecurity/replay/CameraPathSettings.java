package com.minecraftcitiesnetwork.homelandsecurity.replay;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.Locale;

/**
 * How the camera ride is authored: the shot the planner composes, the sight lines it accepts, and
 * the smoothness it owes the viewer.
 * <p>
 * Kept apart from {@link ReplayCameraSettings} because these dials shape the precalculated path -
 * change one and every ride authored afterwards is framed differently - while that one governs what
 * happens to the player sitting behind the camera.
 */
@ConfigSerializable
public record CameraPathSettings(
        @Setting("follow-distance-blocks") double followDistanceBlocks,
        @Setting("minimum-follow-distance-blocks") double minimumFollowDistanceBlocks,
        @Setting("camera-height-offset-blocks") double cameraHeightOffsetBlocks,
        @Setting("focus-height-offset-blocks") double focusHeightOffsetBlocks,
        @Setting("frame-interval-millis") int frameIntervalMillis,
        @Setting("transition-seconds") double transitionSeconds,
        @Setting("max-turn-rate-degrees-per-second") double maxTurnRateDegreesPerSecond,
        @Setting("spline-tension") double splineTension,
        @Setting("see-through-leaves") boolean seeThroughLeaves,
        @Setting("orbit-search-step-degrees") double orbitSearchStepDegrees,
        @Setting("orbit-search-max-degrees") double orbitSearchMaxDegrees,
        @Setting("orbit-search-pull-in-steps") int orbitSearchPullInSteps,
        @Setting("capture-padding-blocks") int capturePaddingBlocks,
        @Setting("capture-max-chunks") int captureMaxChunks,
        @Setting("detour-max-iterations") int detourMaxIterations,
        @Setting("detour-max-length") int detourMaxLength,
        @Setting("post-death-behavior") @Required @NotNull String postDeathBehavior,
        @Setting("post-death-pull-back-blocks") double postDeathPullBackBlocks,
        @Setting("victim-attack-pairing-window-millis") long victimAttackPairingWindowMillis
) {

    public CameraPathSettings {
        followDistanceBlocks = followDistanceBlocks > 0.0D ? followDistanceBlocks : 6.0D;
        minimumFollowDistanceBlocks = minimumFollowDistanceBlocks > 0.0D ? minimumFollowDistanceBlocks : 2.0D;
        cameraHeightOffsetBlocks = cameraHeightOffsetBlocks > 0.0D ? cameraHeightOffsetBlocks : 1.8D;
        focusHeightOffsetBlocks = focusHeightOffsetBlocks > 0.0D ? focusHeightOffsetBlocks : 1.62D;
        frameIntervalMillis = frameIntervalMillis > 0 ? frameIntervalMillis : 500;
        transitionSeconds = transitionSeconds > 0.0D ? transitionSeconds : 1.5D;
        maxTurnRateDegreesPerSecond = maxTurnRateDegreesPerSecond > 0.0D ? maxTurnRateDegreesPerSecond : 120.0D;
        splineTension = splineTension > 0.0D && splineTension <= 1.0D ? splineTension : 0.25D;
        orbitSearchStepDegrees = orbitSearchStepDegrees > 0.0D ? orbitSearchStepDegrees : 20.0D;
        orbitSearchMaxDegrees = orbitSearchMaxDegrees > 0.0D ? orbitSearchMaxDegrees : 160.0D;
        orbitSearchPullInSteps = orbitSearchPullInSteps >= 0 ? orbitSearchPullInSteps : 3;
        capturePaddingBlocks = capturePaddingBlocks >= 0 ? capturePaddingBlocks : 8;
        captureMaxChunks = captureMaxChunks > 0 ? captureMaxChunks : 192;
        detourMaxIterations = detourMaxIterations > 0 ? detourMaxIterations : 2500;
        detourMaxLength = detourMaxLength > 0 ? detourMaxLength : 96;
        postDeathPullBackBlocks = postDeathPullBackBlocks > 0.0D ? postDeathPullBackBlocks : 4.0D;
        victimAttackPairingWindowMillis = victimAttackPairingWindowMillis > 0L ? victimAttackPairingWindowMillis : 50L;
        // Blank reads as the behaviour the ride is designed around.
        postDeathBehavior = postDeathBehavior.isBlank() ? "hold" : postDeathBehavior.strip();
    }

    /** What the camera does with itself once the victim is down. */
    public enum PostDeathBehavior {
        /** The last shot stays trained on the fallen victim. */
        HOLD,
        /** The camera drifts slowly away from the death site for a closing wide shot. */
        PULL_BACK
    }

    /**
     * Refuses a malformed value by answering {@link PostDeathBehavior#HOLD}, the behaviour the ride
     * is designed around; the accepted spellings are the two named in the comment.
     */
    public @NotNull PostDeathBehavior postDeathBehaviorMode() {
        return switch (postDeathBehavior.toLowerCase(Locale.ROOT)) {
            case "pull-back", "pull_back" -> PostDeathBehavior.PULL_BACK;
            default -> PostDeathBehavior.HOLD;
        };
    }
}
