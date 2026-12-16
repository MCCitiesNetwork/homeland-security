package com.minecraftcitiesnetwork.homelandsecurity.replay.camera;

import org.assertj.core.api.Assertions;
import org.mockito.Mockito;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

/**
 * The camera object's whole contract: two locations answering the latest write, aliased to
 * nobody, and viewer bookkeeping with no world behind it. Small on purpose - everything a camera
 * <em>does</em> is the controller's, and tested there.
 */
class CameraImpTest {

    private static final UUID VIEWER = Players.named("camera-object-viewer");

    @Test
    @DisplayName("reads answer the latest write, for position and focus independently")
    void readsAnswerTheLatestWrite() {
        CameraImp camera = new CameraImp(at(1.5D, 70.25D, -2.75D), at(8.5D, 71.0D, -9.25D));

        camera.setLocation(at(101.5D, 80.5D, -50.25D));

        Assertions.assertThat(camera.location().getX()).isEqualTo(101.5D);
        Assertions.assertThat(camera.focusLocation().getX())
                .as("moving the camera says nothing about what it watches")
                .isEqualTo(8.5D);
    }

    @Test
    @DisplayName("neither writes nor reads share a Location instance with the caller")
    void locationsAreNeverAliased() {
        Location written = at(1.5D, 70.25D, -2.75D);
        CameraImp camera = new CameraImp(written, at(8.5D, 71.0D, -9.25D));

        written.setX(999.0D);
        Assertions.assertThat(camera.location().getX())
                .as("the caller mutating its own copy must not rewrite the camera's state")
                .isEqualTo(1.5D);

        camera.location().setX(555.0D);
        Assertions.assertThat(camera.location().getX())
                .as("a read hands out a copy, or every reader could move the camera")
                .isEqualTo(1.5D);
    }

    @Test
    @DisplayName("an owned camera answers its owner, and viewers are pure bookkeeping")
    void ownershipAndViewerBookkeeping() {
        OwnedCameraImp<UUID> camera =
                new OwnedCameraImp<>(VIEWER, at(1.5D, 70.25D, -2.75D), at(8.5D, 71.0D, -9.25D));
        Player viewer = Mockito.mock(Player.class);
        Mockito.when(viewer.getUniqueId()).thenReturn(VIEWER);

        Assertions.assertThat(camera.owner()).isEqualTo(VIEWER);

        camera.showTo(viewer);
        Assertions.assertThat(camera.viewers()).containsExactly(VIEWER);

        camera.hideFrom(viewer);
        Assertions.assertThat(camera.viewers()).isEmpty();

        camera.showTo(viewer);
        camera.destroy();
        Assertions.assertThat(camera.viewers()).isEmpty();
    }

    private static Location at(double x, double y, double z) {
        return new Location(null, x, y, z);
    }
}
