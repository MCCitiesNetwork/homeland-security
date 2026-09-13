package net.democracycraft.homelandSecurity.internal.data.config.game;


import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.concurrent.TimeUnit;

/**
 * Configuration of the kill limit system: how many times one player may kill another, how many
 * kills they may carry in total, and how fast both counters decay. Applies only in the worlds
 * where investigations may be created.
 */
@ConfigSerializable
public record KillLimitConfig(
        @Setting("per-victim-kill-limit") int perVictimKillLimit,
        @Setting("total-kill-limit") int totalKillLimit,
        @Setting("per-victim-decay-minutes") int perVictimDecayMinutes,
        @Setting("total-decay-minutes") int totalDecayMinutes,
        @Setting("sweep-interval-seconds") int sweepIntervalSeconds
) {

    private static final int MINIMUM_DECAY_MINUTES = 1;
    private static final int DEFAULT_DECAY_MINUTES = 60;
    private static final int MINIMUM_SWEEP_INTERVAL_SECONDS = 5;
    private static final int DEFAULT_SWEEP_INTERVAL_SECONDS = 30;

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
