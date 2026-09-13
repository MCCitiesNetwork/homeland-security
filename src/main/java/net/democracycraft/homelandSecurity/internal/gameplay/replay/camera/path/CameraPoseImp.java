package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.path;

import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraPose;

/**
 * Immutable implementation of {@link CameraPose}: the interpolated answer {@link CameraPathImp}
 * gives for one playhead time. A record because that is all it is - five numbers with names.
 */
record CameraPoseImp(double x, double y, double z, float yaw, float pitch) implements CameraPose {

    @Override
    public double getX() {
        return x;
    }

    @Override
    public double getY() {
        return y;
    }

    @Override
    public double getZ() {
        return z;
    }

    @Override
    public float getYaw() {
        return yaw;
    }

    @Override
    public float getPitch() {
        return pitch;
    }
}
