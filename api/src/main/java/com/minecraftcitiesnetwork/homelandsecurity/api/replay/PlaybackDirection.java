package com.minecraftcitiesnetwork.homelandsecurity.api.replay;

import org.jetbrains.annotations.NotNull;

/**
 * Which way the playhead moves. Speed is a separate magnitude - the same multiplier applies
 * forwards and backwards.
 */
public enum PlaybackDirection {

    FORWARD(1),
    REVERSE(-1);

    private final int signum;

    PlaybackDirection(int signum) {
        this.signum = signum;
    }

    /** {@code +1} forwards, {@code -1} backwards; multiply the elapsed time by it. */
    public int signum() {
        return signum;
    }

    public @NotNull PlaybackDirection opposite() {
        return this == FORWARD ? REVERSE : FORWARD;
    }
}
