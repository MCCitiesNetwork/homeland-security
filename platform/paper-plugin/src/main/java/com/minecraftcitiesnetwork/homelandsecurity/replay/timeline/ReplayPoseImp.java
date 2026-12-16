package com.minecraftcitiesnetwork.homelandsecurity.replay.timeline;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayPose;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Immutable implementation of {@link ReplayPose}.
 * <p>
 * The item bytes are cloned on the way in and on the way out, same as the attack DTOs: a pose is
 * handed to playback code every render pass, and a caller scribbling on the array must not be able
 * to rewrite what an interpolation already answered.
 */
public final class ReplayPoseImp implements ReplayPose {

    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private final float pitch;
    private final byte @NotNull [] heldItemBytes;

    public ReplayPoseImp(double x, double y, double z, float yaw, float pitch, byte @NotNull [] heldItemBytes) {
        Objects.requireNonNull(heldItemBytes, "heldItemBytes");
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
        this.heldItemBytes = heldItemBytes.clone();
    }

    @Override
    public double x() {
        return x;
    }

    @Override
    public double y() {
        return y;
    }

    @Override
    public double z() {
        return z;
    }

    @Override
    public float yaw() {
        return yaw;
    }

    @Override
    public float pitch() {
        return pitch;
    }

    @Override
    public byte @NotNull [] heldItemBytes() {
        return heldItemBytes.clone();
    }
}
