package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;

import java.util.concurrent.TimeUnit;

/**
 * Configuration of the kill limit system: how many times one player may kill another, how many
 * kills they may carry in total, and how fast both counters decay. Applies only in the worlds
 * where investigations may be created.
 */
@Configurable(name = "GeneratedKillLimitConfig")
public class KillLimitConfig {

    private static final int MINIMUM_DECAY_MINUTES = 1;
    private static final int DEFAULT_DECAY_MINUTES = 60;
    private static final int MINIMUM_SWEEP_INTERVAL_SECONDS = 5;
    private static final int DEFAULT_SWEEP_INTERVAL_SECONDS = 30;

    @ConfigValue(fieldName = "per-victim-kill-limit", comment = "Times one player may kill the same victim before every further damage to that victim is cancelled. Zero or less disables the per-victim rule.")
    private final int perVictimKillLimit;

    @ConfigValue(fieldName = "total-kill-limit", comment = "Kills one player may carry across all victims before they cannot damage anyone. Zero or less disables the total rule.")
    private final int totalKillLimit;

    @ConfigValue(fieldName = "per-victim-decay-minutes", comment = "Minutes after which a per-victim counter loses one kill. Each pair has its own clock. Floored to 1; default 60.")
    private final int perVictimDecayMinutes;

    @ConfigValue(fieldName = "total-decay-minutes", comment = "Minutes after which the total counter loses one kill, independently of the per-victim clocks. Floored to 1; default 60.")
    private final int totalDecayMinutes;

    @ConfigValue(fieldName = "sweep-interval-seconds", comment = "Seconds between sweeps that persist decayed counters and delete the ones at zero. Reads are exact regardless; this only bounds how stale the database may be. Floored to 5; default 30.")
    private final int sweepIntervalSeconds;

    public KillLimitConfig(
            int perVictimKillLimit,
            int totalKillLimit,
            int perVictimDecayMinutes,
            int totalDecayMinutes,
            int sweepIntervalSeconds
    ) {
        this.perVictimKillLimit = perVictimKillLimit;
        this.totalKillLimit = totalKillLimit;
        this.perVictimDecayMinutes = perVictimDecayMinutes;
        this.totalDecayMinutes = totalDecayMinutes;
        this.sweepIntervalSeconds = sweepIntervalSeconds;
    }

    public KillLimitConfig(GeneratedKillLimitConfig generated) {
        this(
                generated.getPerVictimKillLimit(),
                generated.getTotalKillLimit(),
                generated.getPerVictimDecayMinutes(),
                generated.getTotalDecayMinutes(),
                generated.getSweepIntervalSeconds()
        );
    }

    /** The per-victim cap, or 0 when the pair rule is disabled. */
    public int getPerVictimKillLimit() {
        return Math.max(0, perVictimKillLimit);
    }

    /** The total cap, or 0 when the total rule is disabled. */
    public int getTotalKillLimit() {
        return Math.max(0, totalKillLimit);
    }

    public long getPerVictimDecayMillis() {
        return TimeUnit.MINUTES.toMillis(Math.max(MINIMUM_DECAY_MINUTES,
                perVictimDecayMinutes > 0 ? perVictimDecayMinutes : DEFAULT_DECAY_MINUTES));
    }

    public long getTotalDecayMillis() {
        return TimeUnit.MINUTES.toMillis(Math.max(MINIMUM_DECAY_MINUTES,
                totalDecayMinutes > 0 ? totalDecayMinutes : DEFAULT_DECAY_MINUTES));
    }

    public long getSweepIntervalTicks() {
        int seconds = sweepIntervalSeconds >= MINIMUM_SWEEP_INTERVAL_SECONDS
                ? sweepIntervalSeconds
                : DEFAULT_SWEEP_INTERVAL_SECONDS;
        return seconds * 20L;
    }
}
