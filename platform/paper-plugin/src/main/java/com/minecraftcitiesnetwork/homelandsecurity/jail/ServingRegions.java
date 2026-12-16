package com.minecraftcitiesnetwork.homelandsecurity.jail;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceRegionManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.RegionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Where a sentence is served: the cell, the solitary block and the mine.
 * <p>
 * One answer for every rule that has to know whether a place is inside the prison — what a prisoner
 * may be teleported out of, and where jail property is allowed to be. Two copies of this list would
 * drift, and a jail mine missing from one of them is a hole in whichever rule forgot it.
 */
public final class ServingRegions {

    private static final @NotNull Set<PoliceFlagType> TYPES = EnumSet.of(
            PoliceFlagType.JAIL,
            PoliceFlagType.SOLITARY_CONFINEMENT,
            PoliceFlagType.JAIL_MINE
    );

    private ServingRegions() {
    }

    /**
     * The region types a sentence is served in, for callers that have to walk them rather than
     * test a point.
     */
    public static @NotNull Set<PoliceFlagType> types() {
        return Collections.unmodifiableSet(TYPES);
    }

    /**
     * Whether a place is inside the prison.
     * <p>
     * A region engine that is not ready yet answers {@code false}: callers treat "not in jail" as
     * the cautious answer, so a lookup that cannot be made never opens a rule up.
     *
     * @param regionService       the region engine, for the region flags
     * @param policeRegionManager the police region index
     * @param location            the place to test
     * @return true when the location is inside a jail, solitary or jail mine region
     */
    public static boolean contains(@NotNull Supplier<RegionService> regionService, @NotNull Supplier<PoliceRegionManager> policeRegionManager,
            @NotNull Location location) {
        try {
            for (Region region : regionService.get().getRegionsAt(location.getBlock())) {
                PoliceRegionManager regions = policeRegionManager.get();
                if (TYPES.stream().anyMatch(type -> regions.isPoliceRegionOfType(region, type))) {
                    return true;
                }
            }
        } catch (IllegalStateException notReadyYet) {
            return false;
        }
        return false;
    }
}
