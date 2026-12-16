package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.timeline.ReplayActorTrack;
import com.minecraftcitiesnetwork.homelandsecurity.replay.CameraPathSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayActorTrackImp;
import com.minecraftcitiesnetwork.homelandsecurity.replay.timeline.ReplayKeyframeImp;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.api.Assertions;


/**
 * The world's veto over the composed shot: a camera spot that cannot see its focus is moved, not
 * kept - orbiting around the victim at the shot's own distance, pulling in only when it must - and
 * a moment where nothing can see holds a sighted neighbour's shot rather than filming a wall.
 */
class CameraSightAdjusterTest {

    private static final UUID VICTIM = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID ATTACKER = UUID.fromString("66666666-7777-8888-9999-aaaaaaaaaaaa");

    /** The victim standing still where the scenario puts them, as a production track. */
    private static ReplayActorTrack victimAt(double x, double y, double z) {
        return new ReplayActorTrackImp(VICTIM, List.of(
                new ReplayKeyframeImp(0L, x, y, z, 0.0f, 0.0f, new byte[0], false, Set.of())));
    }

    private static CameraSample attackerShot(long timeMs, CameraPoint position, CameraPoint focus) {
        return new CameraSample(timeMs, position, focus, Optional.of(ATTACKER), CameraSample.Kind.ATTACKER, false);
    }

    @Test
    @DisplayName("a shot that can already see is kept exactly as composed")
    void sightedShotsAreUntouched() {
        CameraCellGrid open = new CameraCellGrid(
                "..........",
                "..........",
                "..........",
                "..........");
        CameraSample composed = attackerShot(1_000L,
                new CameraPoint(1.5D, 65.8D, 1.5D),
                new CameraPoint(8.5D, 65.62D, 1.5D));

        List<CameraSample> adjusted = CameraSightAdjuster.adjust(
                List.of(composed), victimAt(4.5D, 64.0D, 1.5D), open, new CameraDials().build());

        Assertions.assertThat(adjusted).containsExactly(composed);
        Assertions.assertThat(adjusted.getFirst().angled()).isFalse();
    }

    @Test
    @DisplayName("a camera spot inside glass is a legitimate place to film from")
    void glassCameraSpotIsAccepted() {
        CameraCellGrid glassBooth = new CameraCellGrid(
                "..........",
                "g.........",
                "..........");
        CameraSample composed = attackerShot(1_000L,
                new CameraPoint(0.5D, 65.5D, 1.5D),
                new CameraPoint(8.5D, 65.5D, 1.5D));

        List<CameraSample> adjusted = CameraSightAdjuster.adjust(
                List.of(composed), victimAt(4.5D, 64.0D, 1.5D), glassBooth, new CameraDials().build());

        Assertions.assertThat(adjusted).containsExactly(composed);
    }

    @Test
    @DisplayName("a blocked shot orbits to a clear angle at roughly the same distance")
    void blockedShotOrbitsToAClearAngle() {
        // A wall column right on the composed line between camera and victim: the straight-behind
        // spot cannot see the attacker, but plenty of angles around the victim can.
        CameraCellGrid walled = new CameraCellGrid(
                "............",
                "............",
                "............",
                "....#.......",
                "............",
                "............",
                "............");
        ReplayActorTrack victim = victimAt(6.5D, 64.0D, 3.5D);
        // Composed three blocks west of the victim, watching the attacker three blocks east.
        CameraSample composed = attackerShot(1_000L,
                new CameraPoint(3.5D, 65.8D, 3.5D),
                new CameraPoint(9.5D, 65.62D, 3.5D));
        CameraPathSettings config = new CameraDials()
                .followDistanceBlocks(3.0D)
                .minimumFollowDistanceBlocks(1.0D)
                .orbitSearchStepDegrees(20.0D)
                .orbitSearchPullInSteps(2)
                .build();

        List<CameraSample> adjusted = CameraSightAdjuster.adjust(List.of(composed), victim, walled, config);

        CameraSample moved = adjusted.getFirst();
        Assertions.assertThat(moved.angled()).isTrue();
        Assertions.assertThat(moved.position()).isNotEqualTo(composed.position());
        Assertions.assertThat(moved.focus()).isEqualTo(composed.focus());
        // The found spot really works: its cell is open and the attacker is visible from it.
        Assertions.assertThat(walled.isPassable(moved.position().blockX(), moved.position().blockY(), moved.position().blockZ()))
                .isTrue();
        Assertions.assertThat(CameraSightLine.clear(walled, moved.position(), moved.focus())).isTrue();
        // And the framing survived: still orbiting the victim between the pull-in floor and the
        // composed radius.
        double radius = moved.position().horizontalDistanceTo(new CameraPoint(6.5D, 64.0D, 3.5D));
        Assertions.assertThat(radius).isBetween(1.0D, 3.0D + 1.0E-6D);
    }

    @Test
    @DisplayName("a moment where nothing can see holds the nearest sighted shot")
    void blindMomentHoldsTheNearestSightedShot() {
        // The middle moment's focus sits inside solid stone - no spot anywhere can see it, not
        // even one pulled right up against it - while the moments either side see fine. The
        // middle must keep its own time and narrate its own kind, but film from the earlier
        // neighbour's spot.
        CameraCellGrid buriedFocus = new CameraCellGrid(
                "..........",
                "..........",
                "....#.....",
                "..........");
        ReplayActorTrack victim = victimAt(5.5D, 64.0D, 0.5D);
        CameraSample first = attackerShot(1_000L,
                new CameraPoint(1.5D, 65.8D, 0.5D),
                new CameraPoint(8.5D, 65.62D, 0.5D));
        CameraSample blind = attackerShot(2_000L,
                new CameraPoint(1.5D, 65.8D, 0.5D),
                new CameraPoint(4.5D, 65.62D, 2.5D));
        CameraSample last = attackerShot(3_000L,
                new CameraPoint(1.5D, 65.8D, 0.5D),
                new CameraPoint(8.5D, 65.62D, 0.5D));

        List<CameraSample> adjusted = CameraSightAdjuster.adjust(
                List.of(first, blind, last), victim, buriedFocus, new CameraDials().build());

        CameraSample held = adjusted.get(1);
        Assertions.assertThat(held.timeMs()).isEqualTo(2_000L);
        Assertions.assertThat(held.angled()).isTrue();
        Assertions.assertThat(held.position()).isEqualTo(first.position());
        Assertions.assertThat(held.focus()).isEqualTo(first.focus());
    }

    @Test
    @DisplayName("a plan where no moment can see anything is refused outright")
    void allBlindRefusesThePlan() {
        CameraCellGrid solidRock = new CameraCellGrid(
                "#####",
                "#####",
                "#####");
        CameraSample entombed = attackerShot(1_000L,
                new CameraPoint(1.5D, 65.8D, 1.5D),
                new CameraPoint(3.5D, 65.62D, 1.5D));

        List<CameraSample> adjusted = CameraSightAdjuster.adjust(
                List.of(entombed), victimAt(2.5D, 64.0D, 1.5D), solidRock, new CameraDials().build());

        Assertions.assertThat(adjusted).isEmpty();
    }
}
