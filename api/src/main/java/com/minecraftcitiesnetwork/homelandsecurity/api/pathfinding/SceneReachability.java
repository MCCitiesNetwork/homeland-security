package com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding;

import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Whether somebody could actually walk to a spot, judged the way a player's body moves rather than
 * the way a point moves through a grid.
 * <p>
 * Written for crime scenes: a clue is only a clue if a detective can get to it, and a coarse check
 * has buried them behind unbreakable walls, across gaps and on the far side of terrain that shares a
 * coordinate band with the scene but has no path to it.
 * <p>
 * Two answers this cannot conflate, and the caller must not either:
 * <ul>
 *     <li>An <b>empty set</b> means the check ran and reached none of the candidates.</li>
 *     <li>A <b>failed future</b> means the check did not run - no world, budgets not loaded, a region
 *     too large to copy. Nothing was learnt, and treating that as 'nothing is reachable' would act on
 *     an answer nobody gave.</li>
 * </ul>
 */
public interface SceneReachability {
    /**
     * Which of the candidates a player could walk to from the origin. Completes off the main
     * thread; a candidate that cannot be reached is simply absent from the answer.
     * <p>
     * The returned locations are the very objects that were passed in, so a caller can match them
     * against its own records without normalising anything.
     *
     * @param origin     where the walk starts; snapped onto standable ground first, because a death
     *                   spot may sit in the air or half inside a block
     * @param candidates the spots being asked about. Empty answers empty without reading the world;
     *                   a candidate in another world is never reachable from this origin
     * @return the reachable candidates, or a future completed exceptionally when the check could not
     *         be made at all
     */
    @NotNull CompletableFuture<Set<Location>> filterReachable(
            @NotNull Location origin, @NotNull Collection<Location> candidates);
}
