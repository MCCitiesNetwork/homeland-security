package com.minecraftcitiesnetwork.homelandsecurity.economy;

import com.minecraftcitiesnetwork.homelandsecurity.region.PoliceRegionFlagRegistry;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.RegionService;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;

import java.util.Comparator;
import java.util.Optional;

/**
 * Who pays for police work done at a place.
 * <p>
 * Read off the WorldGuard region the work happened in, through the government-account flag: an
 * arrest is funded by the jurisdiction whose jail the prisoner was taken to, and a solved case by
 * the jurisdiction the body was found in. A town that wants its own police force funds them by
 * wearing the flag; one that does not, pays nothing and blocks nobody.
 * <p>
 * This class answers from regions and nothing else. Where no region claims the work, the fallback
 * is the default government in payouts-config.yml, applied by {@link PolicePayouts} because only
 * the caller knows whether the work was an arrest or a case - the two are separately fundable. It
 * stays a named choice in a file rather than a guess made here: a payout drawn from an account
 * nobody nominated is a payout nobody budgeted for.
 */
public final class PayingGovernment {

    private final @NotNull Supplier<RegionService> regionService;
    private final @NotNull Supplier<PoliceRegionFlagRegistry> policeRegionFlagRegister;

    public PayingGovernment(@NotNull Supplier<RegionService> regionService, @NotNull Supplier<PoliceRegionFlagRegistry> policeRegionFlagRegister) {
        this.regionService = regionService;
        this.policeRegionFlagRegister = policeRegionFlagRegister;
    }

    /**
     * The government funding police work at this location.
     * <p>
     * Highest WorldGuard priority first, which is how a nested region is meant to override the one
     * around it: a prison region sitting inside a town names its own payer by outranking it. The
     * regions come back in the region manager's own order, which carries no such meaning, so the
     * ordering is applied here rather than assumed. Among regions of equal priority the first with
     * the flag is taken - a location claimed by two governments at the same rank is a mapping
     * mistake, not a case to arbitrate.
     *
     * @param location where the work happened
     * @return what the region calls its paying government, or empty when none names one
     */
    public @NotNull Optional<String> at(@NotNull Location location) {
        if (location.getWorld() == null) {
            return Optional.empty();
        }

        return regionService.get().getRegionsAt(location.getBlock()).stream()
                .sorted(Comparator.comparingInt(
                        (Region region) -> region.worldGuardRegion().getPriority()).reversed())
                .flatMap(region -> governmentOf(region).stream())
                .findFirst();
    }

    /**
     * The government funding police work in one known region.
     * <p>
     * For work whose jurisdiction is the facility itself rather than a place on the map - an arrest
     * is funded by the jail that booked the prisoner, whichever cell they ended up in.
     *
     * @param region the region responsible for the work
     * @return what the region calls its paying government, or empty when it names none
     */
    public @NotNull Optional<String> of(@NotNull Region region) {
        return governmentOf(region);
    }

    /**
     * The government named by one region's flag, or empty when it carries none.
     */
    private @NotNull Optional<String> governmentOf(@NotNull Region region) {
        String raw = region.worldGuardRegion()
                .getFlag(policeRegionFlagRegister.get().governmentAccountFlag());

        // Passed through as written. What a government is called depends on the economy behind it -
        // a Treasury account id, or the UUID owning a government account - so it is the payout
        // service, not this, that knows whether a given value means anything.
        return raw == null || raw.isBlank() ? Optional.empty() : Optional.of(raw.trim());
    }
}
