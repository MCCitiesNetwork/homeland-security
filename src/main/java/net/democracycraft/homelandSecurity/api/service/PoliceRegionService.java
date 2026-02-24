package net.democracycraft.homelandSecurity.api.service;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceRegionType;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Service for identifying and querying police regions based on WorldGuard flags.
 * <p>
 * Police regions are identified by specific WorldGuard flags set to expected values.
 * This service provides methods to check if regions match police region types and
 * to query regions by type.
 */
public interface PoliceRegionService {

    /**
     * Checks if a region matches a specific police region type.
     *
     * @param region the region to check
     * @param world the world the region is in
     * @param type the police region type to check for
     * @return true if the region matches the specified type
     */
    boolean isPoliceRegion(@NotNull Region region, @NotNull World world, @NotNull PoliceRegionType type);

    /**
     * Gets the police region type for a region, if any.
     * <p>
     * Returns the first matching type based on enum order.
     *
     * @param region the region to check
     * @param world the world the region is in
     * @return the police region type, or null if not a police region
     */
    @Nullable PoliceRegionType getPoliceRegionType(@NotNull Region region, @NotNull World world);

    /**
     * Gets all regions of a specific police type in a world.
     *
     * @param world the world to search
     * @param type the police region type to find
     * @return list of regions matching the type (never null)
     */
    @NotNull List<Region> getRegionsOfType(@NotNull World world, @NotNull PoliceRegionType type);

    /**
     * Checks if a block is inside a police region of the specified type.
     *
     * @param block the block to check
     * @param type the police region type to check for
     * @return true if the block is inside a matching police region
     */
    boolean isInPoliceRegion(@NotNull Block block, @NotNull PoliceRegionType type);

    /**
     * Gets all police region types that apply at a specific block.
     * <p>
     * A block can be in multiple overlapping regions of different types.
     *
     * @param block the block to check
     * @return list of police region types at this location (never null)
     */
    @NotNull List<PoliceRegionType> getPoliceRegionTypesAt(@NotNull Block block);
}
