package net.democracycraft.homelandSecurity.api.gameplay.jail;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceRegionType;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Manager responsible for jailing players in police regions.
 * <p>
 * Provides methods to teleport players to jail regions, find available
 * jail regions, and check if players are currently in jail.
 */
public interface JailingManager {

    /**
     * Jails a player in any available region of the specified type.
     * <p>
     * Searches all loaded worlds for an available jail region with a
     * configured teleport location.
     *
     * @param player the player to jail
     * @param type   the type of jail region (JAIL, SOLITARY_CONFINEMENT, etc.)
     * @return the result of the jailing operation
     */
    @NotNull JailResult jailPlayer(@NotNull Player player, @NotNull PoliceRegionType type);

    /**
     * Jails a player in a specific region.
     * <p>
     * The region must have a teleport location configured.
     *
     * @param player the player to jail
     * @param region the specific jail region to use
     * @return the result of the jailing operation
     */
    @NotNull JailResult jailPlayer(@NotNull Player player, @NotNull Region region);

    /**
     * Jails a player in a region of the specified type within a specific world.
     *
     * @param player the player to jail
     * @param type   the type of jail region
     * @param world  the world to search for jail regions
     * @return the result of the jailing operation
     */
    @NotNull JailResult jailPlayerInWorld(@NotNull Player player, @NotNull PoliceRegionType type, @NotNull World world);

    /**
     * Finds an available jail region of the specified type across all worlds.
     * <p>
     * A region is considered available if it has a teleport location configured.
     *
     * @param type the type of jail region to find
     * @return an optional containing the region if found, empty otherwise
     */
    @NotNull Optional<Region> findAvailableJailRegion(@NotNull PoliceRegionType type);

    /**
     * Finds an available jail region of the specified type in a specific world.
     *
     * @param type  the type of jail region to find
     * @param world the world to search in
     * @return an optional containing the region if found, empty otherwise
     */
    @NotNull Optional<Region> findAvailableJailRegion(@NotNull PoliceRegionType type, @NotNull World world);

    /**
     * Checks if a player is currently located within any jail region.
     *
     * @param player the player to check
     * @return true if the player is in a jail region
     */
    boolean isInJailRegion(@NotNull Player player);

    /**
     * Gets the type of jail region the player is currently in, if any.
     *
     * @param player the player to check
     * @return an optional containing the jail type if in a jail region, empty otherwise
     */
    @NotNull Optional<PoliceRegionType> getCurrentJailType(@NotNull Player player);
}
