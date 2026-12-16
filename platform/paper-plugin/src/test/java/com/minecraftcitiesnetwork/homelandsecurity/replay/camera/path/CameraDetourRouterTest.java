package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import com.minecraftcitiesnetwork.homelandsecurity.replay.CameraPathSettings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.Assertions;


/**
 * The ride between shots, engine and all, over a scripted scene: a straight glide that would cut
 * through a wall is replaced by a flown detour whose every hop is itself clean, and a wall with no
 * way around fails the plan rather than being clipped through or teleported past - the two
 * outcomes this router exists to never produce.
 */
class CameraDetourRouterTest {

    private static final UUID ATTACKER = UUID.fromString("66666666-7777-8888-9999-aaaaaaaaaaaa");

    private static CameraSample shot(long timeMs, double x, double z) {
        return new CameraSample(timeMs,
                new CameraPoint(x, 64.5D, z),
                new CameraPoint(x, 64.5D, z + 20.0D),
                Optional.of(ATTACKER), CameraSample.Kind.ATTACKER, false);
    }

    private static CameraPathSettings config() {
        return new CameraDials().build();
    }

    @Test
    @DisplayName("a clean straight glide between shots inserts nothing")
    void cleanSegmentsAreLeftAlone() {
        CameraCellGrid open = new CameraCellGrid(
                ".........",
                ".........",
                ".........");
        CameraSample from = shot(1_000L, 1.5D, 1.5D);
        CameraSample to = shot(1_500L, 7.5D, 1.5D);

        List<CameraSample> routed = CameraDetourRouter.withDetours(List.of(from, to), open, config());

        Assertions.assertThat(routed).containsExactly(from, to);
    }

    @Test
    @DisplayName("a straight glide through a wall becomes a detour of clean hops around it")
    void blockedSegmentsAreRoutedAround() {
        // A full-height wall across the direct line, open at the south end: the only honest ride
        // goes around, and every hop of it must itself cross nothing forbidden.
        CameraCellGrid walledYard = new CameraCellGrid(
                "#########",
                "#...#...#",
                "#...#...#",
                "#.......#",
                "#########");
        CameraSample from = shot(1_000L, 2.5D, 1.5D);
        CameraSample to = shot(1_500L, 6.5D, 1.5D);

        List<CameraSample> routed = CameraDetourRouter.withDetours(List.of(from, to), walledYard, config());

        Assertions.assertThat(routed.getFirst()).isEqualTo(from);
        Assertions.assertThat(routed.getLast()).isEqualTo(to);
        Assertions.assertThat(routed.size()).as("the detour must insert travel moments").isGreaterThan(2);
        for (int index = 1; index < routed.size() - 1; index++) {
            Assertions.assertThat(routed.get(index).kind()).isEqualTo(CameraSample.Kind.TRAVEL);
        }
        for (int index = 1; index < routed.size(); index++) {
            Assertions.assertThat(routed.get(index).timeMs())
                    .as("travel moments keep the clock strictly ascending")
                    .isGreaterThan(routed.get(index - 1).timeMs());
            Assertions.assertThat(CameraSightLine.clear(walledYard,
                    routed.get(index - 1).position(), routed.get(index).position()))
                    .as("hop %d of the detour must itself be clean", index)
                    .isTrue();
        }
    }

    @Test
    @DisplayName("a wall with no way around fails the plan instead of being clipped through")
    void unroutableSegmentsFailThePlan() {
        // The wall spans the whole yard, and every drawn column spans the whole build height, so
        // no route exists at any altitude either.
        CameraCellGrid sealedYard = new CameraCellGrid(
                "#########",
                "#...#...#",
                "#...#...#",
                "#...#...#",
                "#########");
        List<CameraSample> shots = List.of(shot(1_000L, 2.5D, 1.5D), shot(1_500L, 6.5D, 1.5D));

        Assertions.assertThatThrownBy(() -> CameraDetourRouter.withDetours(shots, sealedYard, config()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no camera ride exists");
    }
}
