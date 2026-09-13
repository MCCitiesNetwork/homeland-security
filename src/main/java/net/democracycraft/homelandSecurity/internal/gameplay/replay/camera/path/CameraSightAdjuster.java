package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.path;

import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayActorTrack;
import net.democracycraft.homelandSecurity.api.gameplay.replay.timeline.ReplayPose;
import net.democracycraft.homelandSecurity.internal.data.config.game.replay.CameraPathConfig;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The second phase of a plan: the world gets its say. Every ideal sample is checked against the
 * captured cells - the camera's own cell must be one a camera may occupy (glass included, per the
 * design: the camera may sit in the middle of glass), and the focus must be visible from it - and
 * every sample that fails is moved to the nearest spot that works.
 * <p>
 * The hunt keeps the shot's grammar while it moves: it orbits around the victim at the shot's own
 * radius, stepping outward from the ideal angle a configured number of degrees at a time, and at
 * each angle optionally pulls the camera in toward the victim, down to the minimum follow
 * distance. The previously accepted angle is tried right after the ideal one, so consecutive
 * blocked shots settle on the same side of whatever is in the way instead of flickering across it.
 * <p>
 * A moment where nothing can see at all holds its nearest sighted neighbour's shot - the camera
 * parks rather than films blind. A plan where no moment can see anything answers an empty list,
 * which the planner turns into the honest failure the contract promises.
 */
final class CameraSightAdjuster {

    private CameraSightAdjuster() {
    }

    static @NotNull List<CameraSample> adjust(
            @NotNull List<CameraSample> samples,
            @NotNull ReplayActorTrack victimTrack,
            @NotNull CameraCells cells,
            @NotNull CameraPathConfig config
    ) {
        List<CameraSample> adjusted = new ArrayList<>(samples.size());
        double lastAcceptedOffsetDegrees = 0.0D;
        for (CameraSample sample : samples) {
            CameraSample sighted = firstSighted(sample, victimTrack, cells, config, lastAcceptedOffsetDegrees);
            if (sighted != null && sighted.angled()) {
                lastAcceptedOffsetDegrees = acceptedOffsetDegrees(sample, sighted, victimTrack);
            } else if (sighted != null) {
                lastAcceptedOffsetDegrees = 0.0D;
            }
            adjusted.add(sighted);
        }
        return fillBlindMoments(samples, adjusted);
    }

    /**
     * The first candidate that can occupy its cell and see the focus, in preference order: the
     * composed spot itself, the previously accepted angle, then angles fanning outward to either
     * side - each angle tried at the shot's own radius first and then pulled in step by step.
     * Null when every candidate is blind.
     */
    private static @Nullable CameraSample firstSighted(
            @NotNull CameraSample sample,
            @NotNull ReplayActorTrack victimTrack,
            @NotNull CameraCells cells,
            @NotNull CameraPathConfig config,
            double lastAcceptedOffsetDegrees
    ) {
        ReplayPose victim = victimTrack.poseAt(sample.timeMs());
        CameraPoint anchor = new CameraPoint(victim.getX(), victim.getY(), victim.getZ());
        double radius = anchor.horizontalDistanceTo(sample.position());
        double bearing = CameraShotComposer.bearingRadians(victim, sample.position());
        if (radius < 1.0E-3D) {
            radius = config.followDistanceBlocks();
        }

        for (double offsetDegrees : offsetsToTry(lastAcceptedOffsetDegrees, config)) {
            for (double candidateRadius : radiiToTry(radius, config)) {
                boolean composedSpot = offsetDegrees == 0.0D && candidateRadius == radius;
                // The composed spot is kept bit-for-bit rather than rebuilt from its own bearing,
                // so an untouched shot is exactly the shot the composer authored.
                CameraPoint candidate = composedSpot
                        ? sample.position()
                        : orbitCandidate(victim, sample.position().y(), bearing, offsetDegrees, candidateRadius);
                if (cells.isPassable(candidate.blockX(), candidate.blockY(), candidate.blockZ())
                        && CameraSightLine.clear(cells, candidate, sample.focus())) {
                    return composedSpot ? sample : sample.movedTo(candidate, true);
                }
            }
        }
        return null;
    }

    /** A spot on the orbit: the shot's bearing swung by the offset, at the given radius. */
    private static @NotNull CameraPoint orbitCandidate(
            @NotNull ReplayPose victim,
            double cameraY,
            double bearingRadians,
            double offsetDegrees,
            double radius
    ) {
        double swung = bearingRadians + Math.toRadians(offsetDegrees);
        return new CameraPoint(
                victim.getX() + Math.cos(swung) * radius,
                cameraY,
                victim.getZ() + Math.sin(swung) * radius);
    }

    /**
     * The angles in the order they deserve: the ideal shot first, the angle that worked last time
     * second, then the fan - alternating sides, stepping outward, bounded by the configured sweep.
     */
    private static @NotNull List<Double> offsetsToTry(double lastAcceptedOffsetDegrees, @NotNull CameraPathConfig config) {
        Set<Double> offsets = new LinkedHashSet<>();
        offsets.add(0.0D);
        offsets.add(lastAcceptedOffsetDegrees);
        double step = config.orbitSearchStepDegrees();
        double max = config.orbitSearchMaxDegrees();
        for (double offset = step; offset <= max; offset += step) {
            offsets.add(offset);
            offsets.add(-offset);
        }
        return List.copyOf(offsets);
    }

    /** The shot's own radius, then the configured pull-in steps down to the minimum distance. */
    private static @NotNull List<Double> radiiToTry(double radius, @NotNull CameraPathConfig config) {
        List<Double> radii = new ArrayList<>();
        radii.add(radius);
        double minimum = Math.min(config.minimumFollowDistanceBlocks(), radius);
        int steps = config.orbitSearchPullInSteps();
        for (int step = 1; step <= steps; step++) {
            radii.add(radius - (radius - minimum) * step / steps);
        }
        return radii;
    }

    /** The angle the accepted spot ended up at, relative to the composed shot's bearing. */
    private static double acceptedOffsetDegrees(
            @NotNull CameraSample composed,
            @NotNull CameraSample accepted,
            @NotNull ReplayActorTrack victimTrack
    ) {
        ReplayPose victim = victimTrack.poseAt(composed.timeMs());
        double composedBearing = CameraShotComposer.bearingRadians(victim, composed.position());
        double acceptedBearing = CameraShotComposer.bearingRadians(victim, accepted.position());
        double degrees = Math.toDegrees(acceptedBearing - composedBearing) % 360.0D;
        if (degrees > 180.0D) {
            degrees -= 360.0D;
        }
        if (degrees < -180.0D) {
            degrees += 360.0D;
        }
        return degrees;
    }

    /**
     * Every blind moment holds its nearest sighted neighbour's shot - earlier on a tie, so a gap
     * keeps showing the shot the viewer was already watching. All blind means no plan: the empty
     * list is the phase's way of saying so.
     */
    private static @NotNull List<CameraSample> fillBlindMoments(
            @NotNull List<CameraSample> samples,
            @NotNull List<CameraSample> adjusted
    ) {
        List<CameraSample> filled = new ArrayList<>(adjusted.size());
        for (int index = 0; index < adjusted.size(); index++) {
            CameraSample sighted = adjusted.get(index);
            if (sighted != null) {
                filled.add(sighted);
                continue;
            }
            int nearest = nearestSightedIndex(adjusted, index);
            if (nearest < 0) {
                return List.of();
            }
            filled.add(samples.get(index).holdingShotOf(adjusted.get(nearest)));
        }
        return filled;
    }

    private static int nearestSightedIndex(@NotNull List<CameraSample> adjusted, int from) {
        for (int distance = 1; distance < adjusted.size(); distance++) {
            int earlier = from - distance;
            if (earlier >= 0 && adjusted.get(earlier) != null) {
                return earlier;
            }
            int later = from + distance;
            if (later < adjusted.size() && adjusted.get(later) != null) {
                return later;
            }
        }
        return -1;
    }
}
