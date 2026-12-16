package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import de.bsommerfeld.pathetic.api.wrapper.PathPosition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.assertj.core.api.Assertions;


/**
 * The step rule of a detouring camera: fly anywhere open - glass included, height unrestricted, no
 * ground to stand on - but never into a forbidden cell and never through a corner between two. The
 * corner clause is the one worth spelling out: a point slips diagonally between two blocks that
 * touch at an edge, and a picture visibly cannot.
 */
class CameraFlightRuleTest {

    private static final int FLY_Y = 65;

    private static PathPosition at(int x, int z) {
        return PathPosition.of(x, FLY_Y, z);
    }

    @Test
    @DisplayName("a straight step into an open or glass cell is allowed")
    void straightStepsIntoOpenCellsAreAllowed() {
        CameraCellGrid grid = new CameraCellGrid(
                "..g.",
                "....");

        Assertions.assertThat(CameraFlightRule.permits(at(1, 0), at(2, 0), grid)).isTrue();
        Assertions.assertThat(CameraFlightRule.permits(at(1, 0), at(1, 1), grid)).isTrue();
        // Purely vertical too: the camera flies, so up needs no ground anywhere.
        Assertions.assertThat(CameraFlightRule.permits(at(1, 0), PathPosition.of(1, FLY_Y + 1, 0), grid)).isTrue();
    }

    @Test
    @DisplayName("a step into a blocked cell is refused")
    void stepsIntoBlockedCellsAreRefused() {
        CameraCellGrid grid = new CameraCellGrid(
                ".#..",
                "....");

        Assertions.assertThat(CameraFlightRule.permits(at(0, 0), at(1, 0), grid)).isFalse();
    }

    @Test
    @DisplayName("a diagonal between two touching blocks is refused - the camera would clip both")
    void diagonalCornerCutsAreRefused() {
        // Both cells of the corner are blocked; the diagonal between the open cells threads the
        // pinch a point can pass and a picture cannot.
        CameraCellGrid pinch = new CameraCellGrid(
                ".#",
                "#.");

        Assertions.assertThat(CameraFlightRule.permits(at(0, 0), at(1, 1), pinch)).isFalse();
    }

    @Test
    @DisplayName("a diagonal grazing even one blocked flank is refused")
    void diagonalsGrazingOneBlockedFlankAreRefused() {
        CameraCellGrid oneFlank = new CameraCellGrid(
                "..",
                "#.");

        Assertions.assertThat(CameraFlightRule.permits(at(0, 0), at(1, 1), oneFlank)).isFalse();
        // With both flanks open the same diagonal is fine.
        CameraCellGrid open = new CameraCellGrid(
                "..",
                "..");
        Assertions.assertThat(CameraFlightRule.permits(at(0, 0), at(1, 1), open)).isTrue();
    }

    @Test
    @DisplayName("the start node judges only its own cell")
    void startNodeJudgesOnlyItsOwnCell() {
        CameraCellGrid grid = new CameraCellGrid(
                ".#");

        Assertions.assertThat(CameraFlightRule.permitsStart(at(0, 0), grid)).isTrue();
        Assertions.assertThat(CameraFlightRule.permitsStart(at(1, 0), grid)).isFalse();
    }
}
