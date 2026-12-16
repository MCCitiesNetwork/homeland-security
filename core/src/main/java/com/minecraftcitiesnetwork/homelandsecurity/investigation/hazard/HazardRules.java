package com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard;

import org.jetbrains.annotations.NotNull;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRules;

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
     * @param config where the numbers come from; a config that has not loaded yet throws or answers
     *               null, and reads as the shipped defaults
     */
    public static @NotNull HazardRule from(@NotNull Supplier<InvestigationLifecycleSettings> config) {
        try {
            InvestigationLifecycleSettings loaded = config.get();
            return loaded == null ? HazardRule.DEFAULT : from(loaded);
        } catch (IllegalStateException | NullPointerException notLoadedYet) {
            return HazardRule.DEFAULT;
        }
    }

    /** The same mapping with the config already in hand, so it can be exercised without a plugin. */
    public static @NotNull HazardRule from(@NotNull InvestigationLifecycleSettings config) {
        if (config.hazardKillWindowSeconds() <= 0) {
            return HazardRule.OFF;
        }
        return HazardRule.ofSeconds(
                config.hazardKillWindowSeconds(),
                config.hazardKillStartSeconds(),
                config.hazardKillMaxFlightSeconds());
    }
}
