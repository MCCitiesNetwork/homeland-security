package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.assertj.core.api.Assertions;


/**
 * The sight rule a frame is only authored under: the segment from camera to focus crosses nothing
 * a sight line stops at. Stone stops it, glass does not, and the camera's own cell being glass is
 * explicitly fine - the design allows the camera to sit in the middle of glass.
 */
class CameraSightLineTest {

    private static final double EYE_Y = 65.5D;

    @Test
    @DisplayName("an open room offers a clear line of sight")
    void openRoomIsClear() {
        CameraCellGrid room = new CameraCellGrid(
                "..........",
                "..........",
                "..........");

        Assertions.assertThat(CameraSightLine.clear(room,
                new CameraPoint(0.5D, EYE_Y, 1.5D),
                new CameraPoint(9.5D, EYE_Y, 1.5D))).isTrue();
    }

    @Test
    @DisplayName("a stone wall between camera and focus blocks the shot")
    void stoneWallBlocks() {
        CameraCellGrid walled = new CameraCellGrid(
                "..........",
                "....#.....",
                "..........");

        Assertions.assertThat(CameraSightLine.clear(walled,
                new CameraPoint(0.5D, EYE_Y, 1.5D),
                new CameraPoint(9.5D, EYE_Y, 1.5D))).isFalse();
    }

    @Test
    @DisplayName("a glass wall between camera and focus does not block the shot")
    void glassWallDoesNotBlock() {
        CameraCellGrid glazed = new CameraCellGrid(
                "..........",
                "....g.....",
                "..........");

        Assertions.assertThat(CameraSightLine.clear(glazed,
                new CameraPoint(0.5D, EYE_Y, 1.5D),
                new CameraPoint(9.5D, EYE_Y, 1.5D))).isTrue();
    }

    @Test
    @DisplayName("a camera standing inside glass still sees out")
    void cameraInsideGlassSeesOut() {
        CameraCellGrid glassBooth = new CameraCellGrid(
                "..........",
                "g.........",
                "..........");

        Assertions.assertThat(CameraSightLine.clear(glassBooth,
                new CameraPoint(0.5D, EYE_Y, 1.5D),
                new CameraPoint(9.5D, EYE_Y, 1.5D))).isTrue();
    }

    @Test
    @DisplayName("a diagonal shot is stopped by a wall it merely crosses")
    void diagonalShotIsStoppedMidCrossing() {
        // The segment runs corner to corner; the wall sits on neither endpoint's row, so only an
        // exact traversal of the crossed cells catches it - a sampler stepping endpoint rows
        // would miss the wall entirely.
        CameraCellGrid walled = new CameraCellGrid(
                "..........",
                "..........",
                "#########.",
                "..........",
                "..........");

        Assertions.assertThat(CameraSightLine.clear(walled,
                new CameraPoint(0.5D, EYE_Y, 0.5D),
                new CameraPoint(0.5D, EYE_Y, 4.5D))).isFalse();
        Assertions.assertThat(CameraSightLine.clear(walled,
                new CameraPoint(9.5D, EYE_Y, 0.5D),
                new CameraPoint(9.5D, EYE_Y, 4.5D))).isTrue();
    }
}
