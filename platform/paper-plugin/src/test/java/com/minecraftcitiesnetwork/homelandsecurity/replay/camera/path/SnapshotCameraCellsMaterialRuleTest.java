package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.assertj.core.api.Assertions;


/**
 * The material families the design names by name: glass is open to the camera, slabs, stairs and
 * trapdoors never are, leaves follow the config toggle. Exactly these are tested because exactly
 * these are decided before the rule's registry-backed {@code isCollidable()} branch - which is why
 * they can be tested at all without a running server, and why the rule checks them first.
 */
class SnapshotCameraCellsMaterialRuleTest {

    @Test
    @DisplayName("glass blocks and panes are open to the camera")
    void glassIsPassable() {
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.GLASS, true)).isTrue();
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.TINTED_GLASS, true)).isTrue();
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.GLASS_PANE, true)).isTrue();
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.LIME_STAINED_GLASS, true)).isTrue();
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.RED_STAINED_GLASS_PANE, false)).isTrue();
    }

    @Test
    @DisplayName("slabs, stairs and trapdoors are walls to the camera")
    void partialBlocksAreWalls() {
        // Named explicitly by the user: partially transparent on screen, and a camera clipping
        // through the solid half reads as broken - so they block sight and flight both.
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.OAK_SLAB, true)).isFalse();
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.SMOOTH_STONE_SLAB, true)).isFalse();
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.STONE_STAIRS, true)).isFalse();
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.OAK_STAIRS, true)).isFalse();
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.OAK_TRAPDOOR, true)).isFalse();
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.IRON_TRAPDOOR, true)).isFalse();
    }

    @Test
    @DisplayName("leaves follow the see-through-leaves toggle")
    void leavesFollowTheToggle() {
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.OAK_LEAVES, true)).isTrue();
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.AZALEA_LEAVES, true)).isTrue();
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.OAK_LEAVES, false)).isFalse();
        Assertions.assertThat(SnapshotCameraCells.isPassableMaterial(Material.SPRUCE_LEAVES, false)).isFalse();
    }
}
