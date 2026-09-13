package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.path;

import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayPose;
import org.jetbrains.annotations.NotNull;

/**
 * The pure geometry of one shot: where the camera stands and what it aims at, given who it is
 * framing. No world, no time, no state - the shot list owns when; this owns where.
 * <p>
 * The composition rule, verbatim from the design: camera, victim and attacker sit on one line in
 * the horizontal plane, with the victim between the other two - the camera stands behind the
 * victim, looking over them at whoever is about to strike. Height comes from the victim's feet
 * plus a configured offset, and the aim point from the watched actor's feet plus another, so the
 * camera reads faces rather than ankles.
 */
final class CameraShotComposer {

    /** Under this many blocks of horizontal separation, a direction between two points is noise. */
    private static final double DEGENERATE_DISTANCE = 1.0E-6;

    /** One composed shot: where the camera sits, and the point it watches. */
    record Shot(@NotNull CameraPoint cameraPosition, @NotNull CameraPoint focus) {

        static @NotNull Shot lerp(@NotNull Shot from, @NotNull Shot to, double fraction) {
            return new Shot(
                    CameraPoint.lerp(from.cameraPosition, to.cameraPosition, fraction),
                    CameraPoint.lerp(from.focus, to.focus, fraction));
        }
    }

    private CameraShotComposer() {
    }

    /**
     * The line-composed shot: the camera on the far side of the victim from the attacker, at the
     * given distance, watching the attacker through the victim. When the two stand on the same
     * spot horizontally there is no line to extend, so the camera falls back to standing behind
     * the victim's own facing - still watching the attacker.
     */
    static @NotNull Shot behindVictim(
            @NotNull ReplayPose victim,
            @NotNull ReplayPose attacker,
            double distanceBlocks,
            double cameraHeightOffsetBlocks,
            double focusHeightOffsetBlocks
    ) {
        CameraPoint focus = new CameraPoint(attacker.getX(), attacker.getY() + focusHeightOffsetBlocks, attacker.getZ());
        double awayX = victim.getX() - attacker.getX();
        double awayZ = victim.getZ() - attacker.getZ();
        double length = Math.sqrt(awayX * awayX + awayZ * awayZ);
        double bearing = length < DEGENERATE_DISTANCE
                ? behindFacingBearing(victim)
                : Math.atan2(awayZ, awayX);
        return new Shot(cameraAt(victim, bearing, distanceBlocks, cameraHeightOffsetBlocks), focus);
    }

    /**
     * The held-bearing shot: the camera at a fixed compass angle from the victim, watching the
     * victim themself. What the ride does when nobody is about to attack - the bearing is whatever
     * angle the previous shot left the camera at, so running out of attackers turns nothing.
     */
    static @NotNull Shot atBearing(
            @NotNull ReplayPose victim,
            double bearingRadians,
            double distanceBlocks,
            double cameraHeightOffsetBlocks,
            double focusHeightOffsetBlocks
    ) {
        CameraPoint focus = new CameraPoint(victim.getX(), victim.getY() + focusHeightOffsetBlocks, victim.getZ());
        return new Shot(cameraAt(victim, bearingRadians, distanceBlocks, cameraHeightOffsetBlocks), focus);
    }

    /** The camera position at a bearing and distance from the victim, at the configured height. */
    static @NotNull CameraPoint cameraAt(
            @NotNull ReplayPose victim,
            double bearingRadians,
            double distanceBlocks,
            double cameraHeightOffsetBlocks
    ) {
        return new CameraPoint(
                victim.getX() + Math.cos(bearingRadians) * distanceBlocks,
                victim.getY() + cameraHeightOffsetBlocks,
                victim.getZ() + Math.sin(bearingRadians) * distanceBlocks);
    }

    /**
     * The compass angle from the victim out to the camera, in radians - the thing a held shot
     * holds. Falls back to behind the victim's facing when the camera sits on top of them, where
     * no angle can be read.
     */
    static double bearingRadians(@NotNull ReplayPose victim, @NotNull CameraPoint cameraPosition) {
        double dx = cameraPosition.x() - victim.getX();
        double dz = cameraPosition.z() - victim.getZ();
        if (Math.sqrt(dx * dx + dz * dz) < DEGENERATE_DISTANCE) {
            return behindFacingBearing(victim);
        }
        return Math.atan2(dz, dx);
    }

    /**
     * The bearing pointing from the victim to a spot behind their back, from their recorded yaw.
     * Minecraft's yaw convention: 0 faces south (+Z), so the facing vector is (-sin, cos) and
     * behind is its negation.
     */
    static double behindFacingBearing(@NotNull ReplayPose victim) {
        double yawRadians = Math.toRadians(victim.getYaw());
        double facingX = -Math.sin(yawRadians);
        double facingZ = Math.cos(yawRadians);
        return Math.atan2(-facingZ, -facingX);
    }
}
