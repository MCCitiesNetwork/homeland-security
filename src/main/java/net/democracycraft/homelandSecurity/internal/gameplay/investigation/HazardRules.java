package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * The configured rule for charging a hazard to a player.
 * <p>
 * Taken as a {@link Supplier} and read through on every call, never held, for the reason
 * {@link AttributionRules} gives: {@code /hs reload} swaps the config instance.
 */
public final class HazardRules {

    private HazardRules() {
    }

    /**
     * @param config where the numbers come from; a config that has not loaded yet throws, and reads
     *               as the shipped defaults
     */
    public static @NotNull HazardRule from(@NotNull Supplier<InvestigationLifecycleConfig> config) {
        try {
            return from(config.get());
        } catch (IllegalStateException | NullPointerException notLoadedYet) {
            return HazardRule.DEFAULT;
        }
    }

    /** The same mapping with the config already in hand, so it can be exercised without a plugin. */
    public static @NotNull HazardRule from(@Nullable InvestigationLifecycleConfig config) {
        if (config == null) {
            return HazardRule.DEFAULT;
        }
        if (config.hazardKillWindowSeconds() <= 0) {
            return HazardRule.OFF;
        }
        return HazardRule.ofSeconds(
                config.hazardKillWindowSeconds(),
                config.hazardKillStartSeconds(),
                config.hazardKillMaxFlightSeconds());
    }
}
