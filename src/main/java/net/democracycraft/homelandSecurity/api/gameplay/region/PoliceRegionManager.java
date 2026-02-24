package net.democracycraft.homelandSecurity.api.gameplay.region;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

/**
 * Manager that loads and caches police regions indexed by their type.
 * <p>
 * Provides O(1) lookup for regions by type after initial loading.
 */
public interface PoliceRegionManager {

    /**
     * Loads/reloads all police regions from WorldGuard for the specified world.
     * <p>
     * This scans all regions in the world, checks their flags against the
     * configured police region matchers, and indexes them by type.
     *
     * @param world the world to load regions from
     */
    void loadRegions(@NotNull World world);

    /**
     * Loads/reloads police regions for all loaded worlds.
     */
    void loadAllWorlds();

    /**
     * Gets all regions of a specific police type.
     * <p>
     * Returns an empty collection if no regions match or if the world hasn't been loaded.
     *
     * @param type the police region type to query
     * @return non-null collection of regions matching the type (O(1) lookup)
     */
    @NotNull Collection<Region> getPoliceRegions(@NotNull PoliceRegionType type);

    /**
     * Gets all regions of a specific police type in a specific world.
     *
     * @param type the police region type to query
     * @param world the world to filter by
     * @return non-null collection of regions matching the type in the specified world
     */
    @NotNull Collection<Region> getPoliceRegions(@NotNull PoliceRegionType type, @NotNull World world);

    /**
     * Checks if a region is a police region of the specified type.
     *
     * @param region the region to check
     * @param type the police region type
     * @return true if the region is indexed as the specified type
     */
    boolean isPoliceRegion(@NotNull Region region, @NotNull PoliceRegionType type);

    /**
     * Clears all cached regions.
     */
    void clear();
}
