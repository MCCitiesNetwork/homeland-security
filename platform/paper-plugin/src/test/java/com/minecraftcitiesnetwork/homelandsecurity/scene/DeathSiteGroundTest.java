package com.minecraftcitiesnetwork.homelandsecurity.scene;

import org.assertj.core.api.Assertions;

import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeSet;

/**
 * The death-site resolver, driven by a scripted column and no world.
 * <p>
 * The one policy under test everywhere: a body is on the floor it died over, and never in the air or
 * in water. The three shapes players reported - a death mid-air, a body floating in an ocean, a body
 * hanging over a cave floor - are each a case below, and each of them used to leave the crime scene
 * centred where no clue could be buried, so the murder opened with nothing to search.
 * <p>
 * Coordinates are deliberately distinct and away from zero, so a transposed argument cannot hide.
 */
class DeathSiteGroundTest {

    private static final int X = 118;
    private static final int Z = -2043;

    /** Deepest and highest block coordinates of an ordinary overworld. */
    private static final int LOWEST_Y = -64;
    private static final int HIGHEST_Y = 319;

    /**
     * A column of scripted ground. Only blocks explicitly declared solid are ground, so water, lava
     * and air are all simply absent - which is exactly the "water is air" rule the probe contract
     * requires of a real world.
     */
    private static final class ScriptedColumns implements DeathSiteGround.GroundProbe {

        private final Map<String, NavigableSet<Integer>> groundByColumn = new HashMap<>();

        /** Declares every block in {@code [fromY, toY]} of this column solid. */
        private @NotNull ScriptedColumns solid(int x, int z, int fromY, int toY) {
            NavigableSet<Integer> column = groundByColumn.computeIfAbsent(key(x, z), _ -> new TreeSet<>());
            for (int y = fromY; y <= toY; y++) {
                column.add(y);
            }
            return this;
        }

        @Override
        public boolean isGroundAt(int x, int y, int z) {
            NavigableSet<Integer> column = groundByColumn.get(key(x, z));
            return column != null && column.contains(y);
        }

        @Override
        public @NotNull OptionalInt highestGroundY(int x, int z) {
            NavigableSet<Integer> column = groundByColumn.get(key(x, z));
            if (column == null || column.isEmpty()) {
                return OptionalInt.empty();
            }
            return OptionalInt.of(column.last());
        }

        @Override
        public int lowestY() {
            return LOWEST_Y;
        }

        private static @NotNull String key(int x, int z) {
            return x + ":" + z;
        }
    }

    @Test
    void aVictimWhoDiedStandingOnTheGroundIsLeftWhereTheyFell() {
        ScriptedColumns world = new ScriptedColumns().solid(X, Z, LOWEST_Y, 63);

        // Feet at 64, floor block at 63: already grounded, and the resolver must not shuffle it.
        Assertions.assertThat(DeathSiteGround.resolveStandingY(X, 64, Z, world)).hasValue(64);
    }

    @Test
    void aVictimKilledThirtyBlocksUpIsDroppedOntoTheGroundBelow() {
        ScriptedColumns world = new ScriptedColumns().solid(X, Z, LOWEST_Y, 63);

        // Mid-jump, mid-fall, shot off a tower: the scene belongs on the ground they were over, not
        // thirty blocks above it where the clue placement finds no cell to stand a detective in.
        Assertions.assertThat(DeathSiteGround.resolveStandingY(X, 94, Z, world)).hasValue(64);
    }

    @Test
    void aVictimInACaveIsDroppedToTheCaveFloorAndNotToTheSurfaceFarAbove() {
        ScriptedColumns world = new ScriptedColumns()
                .solid(X, Z, LOWEST_Y, 29)  // cave floor
                .solid(X, Z, 40, 78);       // the rock and surface above the cave

        // The highest ground in the column is 78, well over the body's head - so it is a ceiling,
        // not the floor, and answering with it would move the case to a hillside nobody died on.
        OptionalInt standing = DeathSiteGround.resolveStandingY(X, 35, Z, world);
        Assertions.assertThat(standing).hasValue(30);
        Assertions.assertThat(standing.getAsInt()).isLessThan(78);
    }

    @Test
    void aVictimFloatingAtTheTopOfAnOceanIsDroppedToTheSeabed() {
        // Water is not declared: to every scan here it is air, which is the whole point. The seabed
        // tops out at 41 and the surface is up at 95.
        ScriptedColumns world = new ScriptedColumns().solid(X, Z, LOWEST_Y, 41);

        Assertions.assertThat(DeathSiteGround.resolveStandingY(X, 93, Z, world)).hasValue(42);
    }

    @Test
    void anIceCappedOceanStillPutsTheBodyOnTheSeabedRatherThanUnderTheCap() {
        ScriptedColumns world = new ScriptedColumns()
                .solid(X, Z, LOWEST_Y, 41)  // seabed
                .solid(X, Z, 95, 95);       // an ice sheet over the water, above the drowned body

        // The cap is above the body, so the scan runs downwards - straight through fifty blocks of
        // water, because water is not ground on the way down either.
        Assertions.assertThat(DeathSiteGround.resolveStandingY(X, 93, Z, world)).hasValue(42);
    }

    @Test
    void aVictimInAOneBlockCrawlspaceStaysInIt() {
        ScriptedColumns world = new ScriptedColumns()
                .solid(X, Z, LOWEST_Y, 49)  // the crawlspace floor
                .solid(X, Z, 51, 80);       // one block of headroom, then solid rock to the surface

        Assertions.assertThat(DeathSiteGround.resolveStandingY(X, 50, Z, world)).hasValue(50);
    }

    @Test
    void aLongFallInsideATallRoomStillFindsTheFloorAtTheBottomOfIt() {
        ScriptedColumns world = new ScriptedColumns()
                .solid(X, Z, LOWEST_Y, 12)   // the floor of a very tall shaft
                .solid(X, Z, 200, 260);      // its roof, and the mountain over that

        // Ninety blocks between body and floor. A scan bounded to a handful of blocks - which is
        // what the clue placement does, and why it found nothing - would give up long before here.
        Assertions.assertThat(DeathSiteGround.resolveStandingY(X, 103, Z, world)).hasValue(13);
    }

    @Test
    void aBodyInsideASolidBlockIsPutOnTopOfItRatherThanLeftInside() {
        ScriptedColumns world = new ScriptedColumns().solid(X, Z, LOWEST_Y, 71);

        // The victim's own block is solid - suffocation, a piston, a build closing over them. On
        // top is the only place a corpse can lie and a clue can be buried next to it.
        Assertions.assertThat(DeathSiteGround.resolveStandingY(X, 71, Z, world)).hasValue(72);
    }

    @Test
    void aColumnWithNoGroundAtAllResolvesToNothing() {
        ScriptedColumns world = new ScriptedColumns().solid(X + 1, Z, LOWEST_Y, 63);

        // The void, or an unreadable column. Nearby ground is not an answer: it is a different
        // column, and dropping the case sideways onto it would move the crime scene.
        Assertions.assertThat(DeathSiteGround.resolveStandingY(X, HIGHEST_Y, Z, world)).isEmpty();
    }

    @Test
    void settlingMovesOnlyTheHeightAndKeepsEverythingElseTheVictimsOwn() {
        ScriptedColumns world = new ScriptedColumns().solid(X, Z, LOWEST_Y, 63);

        // Distinct values throughout, including the fractional part of x and z: those are the
        // victim's own stance and the corpse is posed with them.
        Location death = new Location(null, X + 0.3D, 94.62D, Z + 0.7D, 137.5F, -21.25F);
        Optional<Location> settled = DeathSiteGround.settle(death, world);

        Assertions.assertThat(settled).isPresent();
        Location grounded = settled.orElseThrow();
        Assertions.assertThat(grounded.getY()).isCloseTo(64.0D, Assertions.within(1.0E-9D));
        Assertions.assertThat(grounded.getX()).isCloseTo(X + 0.3D, Assertions.within(1.0E-9D));
        Assertions.assertThat(grounded.getZ()).isCloseTo(Z + 0.7D, Assertions.within(1.0E-9D));
        Assertions.assertThat(grounded.getYaw()).isEqualTo(137.5F);
        Assertions.assertThat(grounded.getPitch()).isEqualTo(-21.25F);

        // The caller's own location is never written through: the fight and the case still record
        // where the victim actually was when they died.
        Assertions.assertThat(death.getY()).isCloseTo(94.62D, Assertions.within(1.0E-9D));
    }

    @Test
    void settlingAnUnresolvableSpotAnswersNothingSoTheCallerCanKeepTheDeathLocation() {
        ScriptedColumns world = new ScriptedColumns();

        Location death = new Location(null, X + 0.3D, 94.62D, Z + 0.7D, 137.5F, -21.25F);
        Assertions.assertThat(DeathSiteGround.settle(death, world)).isEmpty();
    }
}
