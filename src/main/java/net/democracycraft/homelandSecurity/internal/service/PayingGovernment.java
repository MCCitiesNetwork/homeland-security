package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import org.bukkit.Location;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.Objects;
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

    private final @NotNull HomelandSecurity plugin;

    public PayingGovernment(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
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
    public @NotNull Optional<String> at(@Nullable Location location) {
        if (location == null || location.getWorld() == null) {
            return Optional.empty();
        }

        return plugin.getRegionService().getRegionsAt(location.getBlock()).stream()
                .sorted(Comparator.comparingInt(
                        (Region region) -> region.getWorldGuardRegion().getPriority()).reversed())
                .map(this::governmentOf)
                .filter(Objects::nonNull)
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
    public @NotNull Optional<String> of(@Nullable Region region) {
        return region == null ? Optional.empty() : Optional.ofNullable(governmentOf(region));
    }

    /**
     * The government named by one region's flag, or null when it carries none.
     */
    private @Nullable String governmentOf(@NotNull Region region) {
        String raw = region.getWorldGuardRegion()
                .getFlag(plugin.getPoliceRegionFlagRegister().getGovernmentAccountFlag());

        // Passed through as written. What a government is called depends on the economy behind it -
        // a Treasury account id, or the UUID owning a government account - so it is the payout
        // service, not this, that knows whether a given value means anything.
        return raw == null || raw.isBlank() ? null : raw.trim();
    }
}
