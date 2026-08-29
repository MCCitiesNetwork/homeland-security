package net.democracycraft.homelandSecurity.api.gameplay.region;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import org.bukkit.World;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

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
    @NotNull Collection<Region> getPoliceRegions(@NotNull PoliceFlagType type);

    /**
     * Gets all regions of a specific police type in a specific world.
     *
     * @param type the police region type to query
     * @param world the world to filter by
     * @return non-null collection of regions matching the type in the specified world
     */
    @NotNull Collection<Region> getPoliceRegions(@NotNull PoliceFlagType type, @NotNull World world);

    /**
     * Checks if a region is a police region of the specified type.
     *
     * @param region the region to check
     * @param type the police region type
     * @return true if the region is indexed as the specified type
     */
    boolean isPoliceRegionOfType(@NotNull Region region, @NotNull PoliceFlagType type);

    /**
     * Checks if a region is a police region.
     * This calls {@link #getTypeForRegion(Region)} and returns true if a type is present.
     *
     * @param region the region to check
     * @return true if the region is a police region
     */
    boolean isPoliceRegion(@NotNull Region region);
    @NotNull Optional<PoliceFlagType> getTypeForRegion(@NotNull Region region);


    @NotNull Map<PoliceFlagType, Collection<Region>> getAllPoliceRegions();

    boolean isInsideRegion(@NotNull Vector position, @NotNull Region region);

    boolean isInsideRegionOfType(@NotNull Vector position, @NotNull PoliceFlagType type);

    /**
     * Clears all cached regions.
     */
    void clear();
}
