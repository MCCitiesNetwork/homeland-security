package com.minecraftcitiesnetwork.homelandsecurity.api.pathfinding;

import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Finds a walkable route between two points, so a packet NPC does not stroll through walls.
 * <p>
 * Best-effort by contract: an empty list is a legitimate answer - no path within budget, points
 * in different worlds, region too large to scan - and the caller falls back to a straight line or
 * a teleport. The future completes off the main thread.
 */
public interface PathfindingService {

    /**
     * @return the waypoints from {@code from} to {@code to}, both ends exclusive of the inputs;
     *         empty when no walkable path was found. Never null, never a partial guarantee.
     */
    @NotNull CompletableFuture<List<Location>> findPath(@NotNull Location from, @NotNull Location to);
}
