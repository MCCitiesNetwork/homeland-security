package net.democracycraft.homelandSecurity.internal.gameplay.scene;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * Puts a death spot back on the ground under it.
 * <p>
 * A death location is wherever the victim happened to be standing - or falling, or swimming - when
 * they died, and that is not always somewhere a body can lie. The same location anchors the corpse
 * <em>and</em> centres the crime scene, and the scene lays its clues by flood-filling out from a
 * standable cell in a narrow Y band around that centre. A centre hanging in the air has no standable
 * cell to start from, so the fill starts nowhere and the case gets no clues at all: a murder
 * mid-jump, a fall, a body floating at the top of an ocean, a corpse metres above a cave floor.
 * Grounding the spot once, here, is what makes the corpse, the scene centre and every Y band
 * downstream agree on the same floor.
 * <p>
 * The rule, in the order it is asked:
 * <ol>
 *     <li>Find the highest ground in the column, <em>treating water as air</em>, so an ocean answers
 *     with its seabed rather than with its surface.</li>
 *     <li>Is that ground at or below the body? Then the body died over open sky, and that surface is
 *     what it was falling towards: set it down there.</li>
 *     <li>Is it above the body? Then the body died under something - a roof, a cave, a cellar - and
 *     the surface is not its floor at all. Scan downwards from the body for the local floor
 *     instead.</li>
 * </ol>
 * Neither scan is bounded to a few blocks. A body can legitimately be dozens of blocks above the
 * floor it belongs on - a long fall, a tall room, deep water - so both run the world's full height
 * range and stop only at the bottom of it. Nothing resolvable at all (the void, an unreadable
 * column) leaves the death location exactly as it was: an ungrounded case is worse than a grounded
 * one and far better than no case.
 * <p>
 * Ground here means precisely what {@link MurderCrimeSceneImp} counts as a floor - a solid block -
 * because the two must not disagree. A body settled onto something the scene then refuses to stand a
 * detective on would be this same bug in a new place. Water is solid by neither measure, which is
 * exactly what makes it air for every scan below; lava is not solid either, so a body over a lava
 * lake settles on the rock beneath it rather than on a surface no clue could be buried in.
 * <p>
 * The world is reached only through the injected {@link GroundProbe}, so the rule is unit-tested
 * against a scripted column with no server - the same seam {@code ActorVerticalMotion} takes for the
 * same reason.
 */
public final class DeathSiteGround {

    private DeathSiteGround() {
    }

    /**
     * The whole of the world this resolver is allowed to know: whether a given block is ground, the
     * highest ground in a column, and how far down the world goes.
     * <p>
     * Both ground questions must answer with water treated as air, and with the same notion of
     * ground the crime scene uses for its floors.
     */
    public interface GroundProbe {

        /** Whether the block at these coordinates is ground - solid, and never water. */
        boolean isGroundAt(int x, int y, int z);

        /**
         * The highest ground in this column, water treated as air, or empty when the column holds
         * none at all.
         */
        @NotNull OptionalInt highestGroundY(int x, int z);

        /** The lowest block coordinate this world has, which is where a downward scan gives up. */
        int lowestY();
    }

    /**
     * The Y a body's feet belong at in this column - the block coordinate of the cell resting on the
     * floor, so it is one above the floor block itself.
     *
     * @param deathY the block Y the victim died at
     * @return the grounded feet Y, or empty when the column has no readable ground at all
     */
    public static @NotNull OptionalInt resolveStandingY(int x, int deathY, int z, @NotNull GroundProbe probe) {
        OptionalInt surface = probe.highestGroundY(x, z);

        // At or below the body: nothing solid stands between the two, so this is the ground the body
        // was over. Equal counts - a body whose own block is solid was buried in it, and belongs on
        // top rather than inside.
        if (surface.isPresent() && surface.getAsInt() <= deathY) {
            return OptionalInt.of(surface.getAsInt() + 1);
        }

        // Either nothing above ground anywhere in the column, or the highest ground is over the
        // body's head - a roof, a cave ceiling, the floor of the room above. Either way the surface
        // says nothing about where this body lies, so the local floor is the only honest answer.
        return floorAtOrBelow(x, deathY, z, probe);
    }

    /**
     * The death location moved onto the floor under it, unchanged when it was already there, or
     * empty when the column has no readable ground at all.
     * <p>
     * Only the Y moves: X, Z, yaw and pitch are the victim's own, and the world reference comes
     * along with the clone.
     */
    public static @NotNull Optional<Location> settle(@NotNull Location deathLocation, @NotNull GroundProbe probe) {
        OptionalInt standingY = resolveStandingY(
                deathLocation.getBlockX(), deathLocation.getBlockY(), deathLocation.getBlockZ(), probe);
        if (standingY.isEmpty()) {
            return Optional.empty();
        }

        Location grounded = deathLocation.clone();
        grounded.setY(standingY.getAsInt());
        return Optional.of(grounded);
    }

    /** A probe reading the live world. */
    public static @NotNull GroundProbe probeOf(@NotNull World world) {
        return new WorldGroundProbe(world);
    }

    /** First ground at or below {@code fromY}, answered as the feet cell above it. */
    private static @NotNull OptionalInt floorAtOrBelow(int x, int fromY, int z, @NotNull GroundProbe probe) {
        for (int y = fromY; y >= probe.lowestY(); y--) {
            if (probe.isGroundAt(x, y, z)) {
                return OptionalInt.of(y + 1);
            }
        }
        return OptionalInt.empty();
    }

    private record WorldGroundProbe(@NotNull World world) implements GroundProbe {

        @Override
        public boolean isGroundAt(int x, int y, int z) {
            // The crime scene's own test for a floor, deliberately: see the class comment. Water and
            // lava are both non-solid, so both are air to this scan.
            return world.getBlockAt(x, y, z).getType().isSolid();
        }

        @Override
        public @NotNull OptionalInt highestGroundY(int x, int z) {
            // OCEAN_FLOOR is the only heightmap whose contract is what is needed here - 'the highest
            // non-air block, solid block', fluids excluded - so it answers the seabed where the
            // default heightmap (MOTION_BLOCKING) answers the water surface and MOTION_BLOCKING_NO_
            // LEAVES answers it too. Taken as an upper bound rather than as the answer, because it
            // is a per-chunk cache of a slightly different question; the scan below settles it
            // against the blocks themselves.
            int highestPossible = world.getMaxHeight() - 1;
            int hint = Math.min(world.getHighestBlockYAt(x, z, HeightMap.OCEAN_FLOOR), highestPossible);
            for (int y = hint; y >= world.getMinHeight(); y--) {
                if (isGroundAt(x, y, z)) {
                    return OptionalInt.of(y);
                }
            }
            return OptionalInt.empty();
        }

        @Override
        public int lowestY() {
            return world.getMinHeight();
        }
    }
}
