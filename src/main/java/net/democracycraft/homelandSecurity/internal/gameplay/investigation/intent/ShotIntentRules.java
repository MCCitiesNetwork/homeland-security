package net.democracycraft.homelandSecurity.internal.gameplay.investigation.intent;

import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * The configured rule for judging who a missed shot was aimed at, and how much judging the server
 * will do per tick.
 * <p>
 * Taken as a {@link Supplier} and read through on every call, never held: {@code /hs reload} swaps
 * the config instance, and a rule captured once would keep deciding by the numbers that were in
 * the file at boot.
 */
public final class ShotIntentRules {

    private ShotIntentRules() {
    }

    public static @NotNull ShotIntentRule from(@NotNull Supplier<InvestigationLifecycleConfig> config) {
        try {
            return from(config.get());
        } catch (IllegalStateException | NullPointerException notLoadedYet) {
            return ShotIntentRule.DEFAULT;
        }
    }

    /**
     * The same mapping with the config already in hand. A number written as zero or less reads as
     * the shipped default: each of them being positive is what keeps the judging bounded.
     */
    public static @NotNull ShotIntentRule from(@Nullable InvestigationLifecycleConfig config) {
        ShotIntentRule shipped = ShotIntentRule.DEFAULT;
        if (config == null) {
            return shipped;
        }
        return new ShotIntentRule(
                positive(config.nearMissRadiusBlocks(), shipped.nearMissRadius()),
                positive(config.nearMissMuzzleExclusionBlocks(), shipped.muzzleExclusion()),
                positive(config.nearMissShooterCooldownTicks(), shipped.shooterCooldownTicks()),
                positive(config.nearMissMaxEvaluationsPerTick(), shipped.maxEvaluationsPerTick()),
                positive(config.nearMissQueueSize(), shipped.maxQueuedShots()));
    }

    private static double positive(double configured, double shipped) {
        return configured > 0.0D ? configured : shipped;
    }

    private static int positive(int configured, int shipped) {
        return configured > 0 ? configured : shipped;
    }
}
