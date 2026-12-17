package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import org.jetbrains.annotations.NotNull;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;

/**
 * The configured rule for attributing a killing.
 * <p>
 * Taken as a {@link Supplier} and read through on every call, never held: {@code /hs reload} swaps
 * the config instance, and a rule captured once would go on deciding who gets arrested by the
 * numbers that were in the file at boot.
 */
public final class AttributionRules {

    /**
     * What the rule is before the config has loaded: the shipped defaults, not
     * {@link AttributionRule#EVERY_HIT}. A config that is late must not quietly reinstate charging
     * everybody who landed a hit.
     */
    static final @NotNull AttributionRule FALLBACK = AttributionRule.DEFAULT;

    private AttributionRules() {
    }

    /**
     * How far back a hit counts toward a death, and how much of a share makes somebody a party to it.
     *
     * @param config where the numbers come from; a config that has not loaded yet throws or answers
     *               null, and reads as the shipped defaults
     */
    public static @NotNull AttributionRule from(@NotNull Supplier<InvestigationLifecycleSettings> config) {
        try {
            InvestigationLifecycleSettings loaded = config.get();
            return loaded == null ? FALLBACK : from(loaded);
        } catch (IllegalStateException | NullPointerException notLoadedYet) {
            return FALLBACK;
        }
    }

    /** The same mapping with the config already in hand, so it can be exercised without a plugin. */
    public static @NotNull AttributionRule from(@NotNull InvestigationLifecycleSettings config) {
        return new AttributionRule(
                TimeUnit.SECONDS.toMillis(config.deathAttributionWindowSeconds()),
                config.blameFairShareFraction(),
                config.allowDefendingOthers(),
                TimeUnit.SECONDS.toMillis(config.stepInGraceSeconds()));
    }
}
