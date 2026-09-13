package net.democracycraft.homelandSecurity.api.gameplay.replay.camera;

/**
 * Where a camera sits and where it looks at one instant - the interpolated answer a
 * {@link CameraPath} gives for any playhead time, not only at its frames.
 * <p>
 * Deliberately not {@link net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayPose}:
 * that is an actor's pose and carries a held item, which a camera does not have. Sharing the type
 * would hand every camera an empty hand to answer for.
 */
public interface CameraPose {

    double getX();

    double getY();

    double getZ();

    /** Facing the focus of the moment; smoothed, never a snap between two targets. */
    float getYaw();

    float getPitch();
}
