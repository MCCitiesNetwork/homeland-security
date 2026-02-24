package net.democracycraft.homelandSecurity.api.gameplay.minigame;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A minigame that takes place within a specific region.
 * <p>
 * Region minigames have additional constraints and features related to the region,
 * such as checking if the player leaves the region.
 */
public interface RegionMinigame extends Minigame {

    /**
     * Gets the region where this minigame takes place.
     *
     * @return the region, or null if not region-specific
     */
    @Nullable Region getRegion();

    /**
     * Called when the player enters the minigame region.
     */
    void onPlayerEnterRegion();

    /**
     * Called when the player exits the minigame region.
     * <p>
     * By default, this may pause or cancel the minigame depending on configuration.
     */
    void onPlayerExitRegion();

    /**
     * Checks if the player is currently within the minigame region.
     *
     * @return true if the player is in the region
     */
    boolean isPlayerInRegion();
}
