package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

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
    static final AttributionRule FALLBACK = AttributionRule.DEFAULT;

    private AttributionRules() {
    }

    /**
     * How far back a hit counts toward a death, and how much of a share makes somebody a party to it.
     *
     * @param config where the numbers come from; a config that has not loaded yet throws, and reads
     *               as the shipped defaults
     */
    public static @NotNull AttributionRule from(@NotNull Supplier<InvestigationLifecycleConfig> config) {
        try {
            return from(config.get());
        } catch (IllegalStateException | NullPointerException notLoadedYet) {
            return FALLBACK;
        }
    }

    /** The same mapping with the config already in hand, so it can be exercised without a plugin. */
    public static @NotNull AttributionRule from(@Nullable InvestigationLifecycleConfig config) {
        if (config == null) {
            return FALLBACK;
        }
        return new AttributionRule(
                TimeUnit.SECONDS.toMillis(config.deathAttributionWindowSeconds()),
                config.blameFairShareFraction(),
                config.allowDefendingOthers());
    }
}
