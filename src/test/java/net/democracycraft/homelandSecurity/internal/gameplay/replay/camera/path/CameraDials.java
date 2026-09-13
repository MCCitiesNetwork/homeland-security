package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.path;

import net.democracycraft.homelandSecurity.internal.data.config.game.replay.CameraPathConfig;
import org.jetbrains.annotations.NotNull;

/**
 * The camera config as the tests dial it. One builder per test run rather than one shared
 * constant, because most tests want one dial moved and the constructor takes eighteen - and a
 * fixture full of repeated values would hide a transposed argument, which is exactly what the
 * distinct defaults here exist to catch.
 */
final class CameraDials {

    private double followDistanceBlocks = 6.0D;
    private double minimumFollowDistanceBlocks = 2.0D;
    private double cameraHeightOffsetBlocks = 1.8D;
    private double focusHeightOffsetBlocks = 1.62D;
    private int frameIntervalMillis = 500;
    private double transitionSeconds = 1.5D;
    private double maxTurnRateDegreesPerSecond = 120.0D;
    private double splineTension = 0.25D;
    private boolean seeThroughLeaves = true;
    private double orbitSearchStepDegrees = 20.0D;
    private double orbitSearchMaxDegrees = 160.0D;
    private int orbitSearchPullInSteps = 3;
    private int capturePaddingBlocks = 8;
    private int captureMaxChunks = 192;
    private int detourMaxIterations = 2500;
    private int detourMaxLength = 96;
    private String postDeathBehavior = "hold";
    private double postDeathPullBackBlocks = 4.0D;
    /** Wide on purpose: fixture timelines author strike and flinch at the same instant anyway. */
    private long victimAttackPairingWindowMillis = 50L;

    @NotNull CameraDials followDistanceBlocks(double value) {
        this.followDistanceBlocks = value;
        return this;
    }

    @NotNull CameraDials minimumFollowDistanceBlocks(double value) {
        this.minimumFollowDistanceBlocks = value;
        return this;
    }

    @NotNull CameraDials frameIntervalMillis(int value) {
        this.frameIntervalMillis = value;
        return this;
    }

    @NotNull CameraDials transitionSeconds(double value) {
        this.transitionSeconds = value;
        return this;
    }

    @NotNull CameraDials maxTurnRateDegreesPerSecond(double value) {
        this.maxTurnRateDegreesPerSecond = value;
        return this;
    }

    @NotNull CameraDials orbitSearchStepDegrees(double value) {
        this.orbitSearchStepDegrees = value;
        return this;
    }

    @NotNull CameraDials orbitSearchPullInSteps(int value) {
        this.orbitSearchPullInSteps = value;
        return this;
    }

    @NotNull CameraDials postDeathBehavior(@NotNull String value) {
        this.postDeathBehavior = value;
        return this;
    }

    @NotNull CameraPathConfig build() {
        return new CameraPathConfig(
                followDistanceBlocks,
                minimumFollowDistanceBlocks,
                cameraHeightOffsetBlocks,
                focusHeightOffsetBlocks,
                frameIntervalMillis,
                transitionSeconds,
                maxTurnRateDegreesPerSecond,
                splineTension,
                seeThroughLeaves,
                orbitSearchStepDegrees,
                orbitSearchMaxDegrees,
                orbitSearchPullInSteps,
                capturePaddingBlocks,
                captureMaxChunks,
                detourMaxIterations,
                detourMaxLength,
                postDeathBehavior,
                postDeathPullBackBlocks,
                victimAttackPairingWindowMillis);
    }
}
