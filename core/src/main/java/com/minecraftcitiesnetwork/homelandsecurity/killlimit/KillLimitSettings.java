package com.minecraftcitiesnetwork.homelandsecurity.killlimit;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import java.util.concurrent.TimeUnit;

/**
 * Configuration of the kill limit system: how many times one player may kill another, how many
 * kills they may carry in total, and how fast both counters decay. Applies only in the worlds
 * where investigations may be created.
 */
@ConfigSerializable
public record KillLimitSettings(
        @Setting("per-victim-kill-limit") int perVictimKillLimit,
        @Setting("total-kill-limit") int totalKillLimit,
        @Setting("per-victim-decay-minutes") int perVictimDecayMinutes,
        @Setting("total-decay-minutes") int totalDecayMinutes,
        @Setting("sweep-interval-seconds") int sweepIntervalSeconds
) {

    private static final int DEFAULT_DECAY_MINUTES = 60;
    private static final int MINIMUM_SWEEP_INTERVAL_SECONDS = 5;
    private static final int DEFAULT_SWEEP_INTERVAL_SECONDS = 30;

    public KillLimitSettings {
        perVictimKillLimit = Math.max(0, perVictimKillLimit);
        totalKillLimit = Math.max(0, totalKillLimit);
        // Zero or less is no decay time at all, which would never clear a counter, so it reads as the default.
        perVictimDecayMinutes = perVictimDecayMinutes > 0 ? perVictimDecayMinutes : DEFAULT_DECAY_MINUTES;
        totalDecayMinutes = totalDecayMinutes > 0 ? totalDecayMinutes : DEFAULT_DECAY_MINUTES;
        // A sweep under the minimum would run the sweep task nearly every tick, so it reads as the default.
        sweepIntervalSeconds = sweepIntervalSeconds >= MINIMUM_SWEEP_INTERVAL_SECONDS
                ? sweepIntervalSeconds
                : DEFAULT_SWEEP_INTERVAL_SECONDS;
    }

    /** How long a kill against one victim counts, in milliseconds. */
    public long perVictimDecayMillis() {
        return TimeUnit.MINUTES.toMillis(perVictimDecayMinutes);
    }

    /** How long a kill counts towards the total, in milliseconds. */
    public long totalDecayMillis() {
        return TimeUnit.MINUTES.toMillis(totalDecayMinutes);
    }

    /** The period of the decay sweep, in ticks. */
    public long sweepIntervalTicks() {
        return sweepIntervalSeconds * 20L;
    }
}
