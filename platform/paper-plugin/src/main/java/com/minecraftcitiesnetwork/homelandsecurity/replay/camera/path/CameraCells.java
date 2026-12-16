package com.minecraftcitiesnetwork.homelandsecurity.replay.camera.path;

import de.bsommerfeld.pathetic.api.pathing.context.EnvironmentContext;
import de.bsommerfeld.pathetic.api.provider.NavigationPoint;
import de.bsommerfeld.pathetic.api.provider.NavigationPointProvider;
import de.bsommerfeld.pathetic.api.wrapper.PathPosition;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Which cells a replay camera may occupy, look through, and fly through - the one question every
 * phase of the plan asks of the world.
 * <p>
 * One answer on purpose: the camera has no body, so a cell it can see through is a cell it can fly
 * through. That is a different rule from the walkers' - no standing, no ground - which is why this
 * seam exists in the camera package instead of reusing the walkable provider: air, water and glass
 * all say yes here, and slabs, stairs and trapdoors all say no, because a camera clipping through a
 * half-block reads as broken however open the other half looks.
 * <p>
 * Extends the engine's {@link NavigationPointProvider} so the same object that answers the sight
 * raytrace and the orbit search can be handed straight to the detour pathfinder, and so a scripted
 * grid in a test is the same thing a captured region is in production.
 */
interface CameraCells extends NavigationPointProvider {

    /*
     * NavigationPoint carries one boolean and the engine asks for one per neighbor per iteration,
     * so the two possible answers are shared constants rather than a fresh allocation each time.
     */
    @NotNull NavigationPoint PASSABLE = () -> true;
    @NotNull NavigationPoint BLOCKED = () -> false;

    /** Whether a camera may occupy, see through and fly through this cell. */
    boolean isPassable(int blockX, int blockY, int blockZ);

    @Override
    default @NotNull NavigationPoint getNavigationPoint(@NotNull PathPosition position, @Nullable EnvironmentContext environmentContext) {
        return isPassable(position.getFlooredX(), position.getFlooredY(), position.getFlooredZ())
                ? PASSABLE
                : BLOCKED;
    }
}
