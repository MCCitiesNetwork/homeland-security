package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRules;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import org.jetbrains.annotations.NotNull;

/**
 * How long a fight stays open with nobody swinging, and how far from its last hit a new hit may
 * land and still belong to it.
 *
 * @param inactivityWindowMillis  milliseconds without a hit after which a fight is over
 * @param maxJoinDistanceBlocks   blocks from a fight's last hit within which a hit joins it; zero
 *                                or less means any distance
 * @param exchangeLullMillis      the longest lull an exchange between two people goes on through,
 *                                the window self-defence walks by ({@link AttributionRule#windowMs});
 *                                zero or less means any lull. Routing reads it to tell a blow that
 *                                carries on a pet's fight from a first blow
 */
public record FightLimits(long inactivityWindowMillis, double maxJoinDistanceBlocks, long exchangeLullMillis) {

    /** Used while the config is not loaded yet; the numbers are the config's own defaults. */
    public static final @NotNull FightLimits DEFAULT = new FightLimits(
            TimeUnit.SECONDS.toMillis(InvestigationLifecycleSettings.DEFAULT_FIGHT_INACTIVITY_SECONDS),
            InvestigationLifecycleSettings.DEFAULT_FIGHT_MAX_DISTANCE_BLOCKS);

    /** Limits with the exchange's lull as the rule ships it. */
    public FightLimits(long inactivityWindowMillis, double maxJoinDistanceBlocks) {
        this(inactivityWindowMillis, maxJoinDistanceBlocks, AttributionRule.DEFAULT.windowMs());
    }

    /**
     * The limits, read through on every {@code get()}, never held: {@code /hs reload} swaps the config
     * instance, and limits captured once would route fights by the numbers that were in the file at boot.
     */
    public static @NotNull Supplier<FightLimits> supplier(@NotNull Supplier<InvestigationLifecycleSettings> config) {
        return () -> from(config);
    }

    /**
     * The limits as the lifecycle config has them now. Routing must never depend on startup order,
     * so a config that has not loaded yet gives {@link #DEFAULT}.
     */
    public static @NotNull FightLimits from(@NotNull Supplier<InvestigationLifecycleSettings> config) {
        try {
            InvestigationLifecycleSettings loaded = config.get();
            return new FightLimits(
                    TimeUnit.SECONDS.toMillis(loaded.fightInactivityTimeoutSeconds()),
                    loaded.fightMaxDistanceBlocks(),
                    AttributionRules.from(loaded).windowMs());
        } catch (IllegalStateException notLoadedYet) {
            return DEFAULT;
        }
    }
}
