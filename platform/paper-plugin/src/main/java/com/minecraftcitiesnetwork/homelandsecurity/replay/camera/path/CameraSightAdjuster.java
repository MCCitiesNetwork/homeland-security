package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayPose;
import com.minecraftcitiesnetwork.homelandsecurity.replay.CameraPathSettings;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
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
            @NotNull CameraPathSettings config
    ) {
        List<Optional<CameraSample>> adjusted = new ArrayList<>(samples.size());
        double lastAcceptedOffsetDegrees = 0.0D;
        for (CameraSample sample : samples) {
            Optional<CameraSample> sighted = firstSighted(sample, victimTrack, cells, config, lastAcceptedOffsetDegrees);
            if (sighted.isPresent() && sighted.orElseThrow().angled()) {
                lastAcceptedOffsetDegrees = acceptedOffsetDegrees(sample, sighted.orElseThrow(), victimTrack);
            } else if (sighted.isPresent()) {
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
     * Empty when every candidate is blind.
     */
    private static @NotNull Optional<CameraSample> firstSighted(
            @NotNull CameraSample sample,
            @NotNull ReplayActorTrack victimTrack,
            @NotNull CameraCells cells,
            @NotNull CameraPathSettings config,
            double lastAcceptedOffsetDegrees
    ) {
        ReplayPose victim = victimTrack.poseAt(sample.timeMs());
        CameraPoint anchor = new CameraPoint(victim.x(), victim.y(), victim.z());
        double radius = anchor.horizontalDistanceTo(sample.position());
        double bearing = CameraShotComposer.bearingRadians(victim, sample.position());
        if (radius < 1.0E-3D) {
            radius = config.followDistanceBlocks();
        }

        for (double offsetDegrees : offsetsToTry(lastAcceptedOffsetDegrees, config)) {
            Optional<CameraSample> sighted = sightedAtOffset(sample, victim, cells, config, offsetDegrees, radius, bearing);
            if (sighted.isPresent()) {
                return sighted;
            }
        }
        return Optional.empty();
    }

    /** The first radius, at one angle, that can occupy its cell and see the focus, the shot's own radius first. */
    private static @NotNull Optional<CameraSample> sightedAtOffset(
            @NotNull CameraSample sample,
            @NotNull ReplayPose victim,
            @NotNull CameraCells cells,
            @NotNull CameraPathSettings config,
            double offsetDegrees,
            double radius,
            double bearing
    ) {
        for (double candidateRadius : radiiToTry(radius, config)) {
            boolean composedSpot = offsetDegrees == 0.0D && candidateRadius == radius;
            // The composed spot is kept bit-for-bit rather than rebuilt from its own bearing,
            // so an untouched shot is exactly the shot the composer authored.
            CameraPoint candidate = composedSpot
                    ? sample.position()
                    : orbitCandidate(victim, sample.position().y(), bearing, offsetDegrees, candidateRadius);
            if (cells.isPassable(candidate.blockX(), candidate.blockY(), candidate.blockZ())
                    && CameraSightLine.clear(cells, candidate, sample.focus())) {
                return Optional.of(composedSpot ? sample : sample.movedTo(candidate, true));
            }
        }
        return Optional.empty();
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
                victim.x() + Math.cos(swung) * radius,
                cameraY,
                victim.z() + Math.sin(swung) * radius);
    }

    /**
     * The angles in the order they deserve: the ideal shot first, the angle that worked last time
     * second, then the fan - alternating sides, stepping outward, bounded by the configured sweep.
     */
    private static @NotNull List<Double> offsetsToTry(double lastAcceptedOffsetDegrees, @NotNull CameraPathSettings config) {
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
    private static @NotNull List<Double> radiiToTry(double radius, @NotNull CameraPathSettings config) {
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
            @NotNull List<Optional<CameraSample>> adjusted
    ) {
        List<CameraSample> filled = new ArrayList<>(adjusted.size());
        for (int index = 0; index < adjusted.size(); index++) {
            Optional<CameraSample> sighted = adjusted.get(index);
            if (sighted.isPresent()) {
                filled.add(sighted.orElseThrow());
                continue;
            }
            int nearest = nearestSightedIndex(adjusted, index);
            if (nearest < 0) {
                return List.of();
            }
            filled.add(samples.get(index).holdingShotOf(adjusted.get(nearest).orElseThrow()));
        }
        return filled;
    }

    private static int nearestSightedIndex(@NotNull List<Optional<CameraSample>> adjusted, int from) {
        for (int distance = 1; distance < adjusted.size(); distance++) {
            int earlier = from - distance;
            if (earlier >= 0 && adjusted.get(earlier).isPresent()) {
                return earlier;
            }
            int later = from + distance;
            if (later < adjusted.size() && adjusted.get(later).isPresent()) {
                return later;
            }
        }
        return -1;
    }
}
