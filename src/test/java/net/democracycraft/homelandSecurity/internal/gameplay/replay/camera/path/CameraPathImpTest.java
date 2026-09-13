package net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.path;

import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraFrame;
import net.democracycraft.homelandSecurity.api.gameplay.replay.camera.CameraPose;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

/**
 * The pose contract of the built path: clamped at the edges, smooth in the middle, pure
 * everywhere. These run against hand-authored frames rather than a planned ride, because each
 * promise here belongs to the path itself - a planner bug should fail a planner test, not this
 * one.
 */
class CameraPathImpTest {

    private static CameraFrame frame(long timeMs, double x, double y, double z,
                                     double focusX, double focusY, double focusZ) {
        return new CameraFrameImp(
                new Location(null, x, y, z),
                timeMs,
                new Location(null, focusX, focusY, focusZ),
                Component.text("frame"),
                Component.text("a hand-authored test frame"));
    }

    @Test
    @DisplayName("outside the authored range the pose clamps to the first and last frame")
    void clampsOutsideTheRange() {
        CameraPathImp path = new CameraPathImp(List.of(
                frame(1_000L, 5.0D, 65.0D, 5.0D, 10.0D, 65.0D, 5.0D),
                frame(2_000L, 8.0D, 65.0D, 5.0D, 10.0D, 65.0D, 5.0D)),
                0.25D, 120.0D);

        assertThat(path.poseAt(-9_000L)).isEqualTo(path.poseAt(1_000L));
        assertThat(path.poseAt(0L)).isEqualTo(path.poseAt(1_000L));
        assertThat(path.poseAt(2_000L)).isEqualTo(path.poseAt(50_000L));
        assertThat(path.getDurationMs()).isEqualTo(2_000L);
    }

    @Test
    @DisplayName("a single-frame path answers that frame's pose at every instant")
    void singleFrameIsConstant() {
        CameraPathImp path = new CameraPathImp(List.of(
                frame(0L, 3.5D, 70.25D, -2.5D, 3.5D, 70.25D, 6.5D)),
                0.25D, 120.0D);

        CameraPose pose = path.poseAt(0L);
        assertThat(path.poseAt(-500L)).isEqualTo(pose);
        assertThat(path.poseAt(4_321L)).isEqualTo(pose);
        assertThat(pose.getX()).isEqualTo(3.5D);
        assertThat(pose.getYaw()).isCloseTo(0.0f, within(1.0E-4f));
    }

    @Test
    @DisplayName("frames out of strict time order are refused at construction")
    void refusesUnorderedFrames() {
        List<CameraFrame> outOfOrder = List.of(
                frame(1_000L, 5.0D, 65.0D, 5.0D, 10.0D, 65.0D, 5.0D),
                frame(1_000L, 8.0D, 65.0D, 5.0D, 10.0D, 65.0D, 5.0D));

        assertThatThrownBy(() -> new CameraPathImp(outOfOrder, 0.25D, 120.0D))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("strictly ascending");
        assertThatThrownBy(() -> new CameraPathImp(List.of(), 0.25D, 120.0D))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a focus flip pans at the configured rate instead of snapping")
    void focusFlipIsRateCapped() {
        // Same spot, focus due east then due west: a 180-degree about-face authored over one
        // second, under a 90-degrees-per-second cap. The second frame may only have turned 90
        // degrees - from -90 to 0 - and the midpoint half of that.
        CameraPathImp path = new CameraPathImp(List.of(
                frame(0L, 0.0D, 65.0D, 0.0D, 10.0D, 65.0D, 0.0D),
                frame(1_000L, 0.0D, 65.0D, 0.0D, -10.0D, 65.0D, 0.0D)),
                0.25D, 90.0D);

        assertThat(path.poseAt(0L).getYaw()).isCloseTo(-90.0f, within(1.0E-4f));
        assertThat(path.poseAt(500L).getYaw()).isCloseTo(-45.0f, within(1.0E-3f));
        assertThat(path.poseAt(1_000L).getYaw()).isCloseTo(0.0f, within(1.0E-4f));
    }

    @Test
    @DisplayName("positions between frames move smoothly, never in a teleport step")
    void positionsBetweenFramesAreSmooth() {
        // A right-angle turn in the ride: exactly where straight-line playback would show a
        // velocity kink and a lazy implementation would teleport between frames. Dense sampling
        // must see only small steps - the average speed is 8 blocks per second, so 10 ms may move
        // about 0.08 blocks and the Hermite curve at most half as much again.
        CameraPathImp path = new CameraPathImp(List.of(
                frame(0L, 0.0D, 65.0D, 0.0D, 10.0D, 65.0D, 0.0D),
                frame(500L, 4.0D, 65.0D, 0.0D, 10.0D, 65.0D, 0.0D),
                frame(1_000L, 4.0D, 65.0D, 4.0D, 10.0D, 65.0D, 4.0D),
                frame(1_500L, 8.0D, 65.0D, 4.0D, 10.0D, 65.0D, 4.0D)),
                0.25D, 120.0D);

        CameraPose previous = path.poseAt(0L);
        double largestStep = 0.0D;
        for (long timeMs = 10L; timeMs <= 1_500L; timeMs += 10L) {
            CameraPose current = path.poseAt(timeMs);
            double dx = current.getX() - previous.getX();
            double dy = current.getY() - previous.getY();
            double dz = current.getZ() - previous.getZ();
            largestStep = Math.max(largestStep, Math.sqrt(dx * dx + dy * dy + dz * dz));
            previous = current;
        }

        assertThat(largestStep).isLessThan(0.15D);
        // And the ride actually arrives: the frame points themselves are on the curve.
        assertThat(path.poseAt(500L).getX()).isCloseTo(4.0D, within(1.0E-9D));
        assertThat(path.poseAt(1_000L).getZ()).isCloseTo(4.0D, within(1.0E-9D));
    }

    @Test
    @DisplayName("the same instant answers the same pose whichever order it is asked in")
    void queriesArePureOverOrder() {
        CameraPathImp path = new CameraPathImp(List.of(
                frame(0L, 0.0D, 65.0D, 0.0D, 10.0D, 65.0D, 0.0D),
                frame(700L, 4.0D, 66.0D, 2.0D, 10.0D, 65.0D, 4.0D),
                frame(1_600L, 8.0D, 65.0D, 4.0D, 2.0D, 65.0D, 4.0D)),
                0.25D, 120.0D);

        // Reference answers taken in ascending order first, then the same instants asked
        // scrambled - backward, repeated, interleaved with out-of-range times. A cursor or any
        // other memory of the previous query would answer at least one of them differently.
        long[] ascending = {-50L, 0L, 100L, 900L, 1_200L, 1_600L, 2_000L};
        CameraPose[] reference = new CameraPose[ascending.length];
        for (int index = 0; index < ascending.length; index++) {
            reference[index] = path.poseAt(ascending[index]);
        }

        int[] scrambledIndices = {3, 1, 5, 2, 0, 4, 3, 6, 2};
        for (int index : scrambledIndices) {
            assertThat(path.poseAt(ascending[index]))
                    .as("pose at %d ms must not depend on query history", ascending[index])
                    .isEqualTo(reference[index]);
        }
    }
}
