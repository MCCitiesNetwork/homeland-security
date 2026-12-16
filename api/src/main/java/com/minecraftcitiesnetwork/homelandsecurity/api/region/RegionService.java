package com.minecraftcitiesnetwork.homelandsecurity.api.region;

import com.sk89q.worldguard.protection.flags.Flag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Service for accessing WorldGuard regions.
 *<p>
 * This API performs live lookups against WorldGuard's RegionManager on every call
 * and does not maintain any internal cache.
 */
public interface RegionService {
    /**
     * Returns regions overlapping the bounding box in the given world.
     * The result is fetched live from WorldGuard.
     */
    @NotNull List<Region> getRegionsAt(@NotNull Block block);

    /**
     * Returns all regions in the given world.
     * The result is fetched live from WorldGuard.
     */
    @NotNull List<Region> getRegionsIn(@NotNull World world);

    /** The region with this identifier in the world, empty when the world has none. */
    @NotNull Optional<Region> getRegionById(@NotNull String id, @NotNull World world);

    @NotNull Map<Flag<?>, Object> getFlags(@NotNull String id, @NotNull World world);

}