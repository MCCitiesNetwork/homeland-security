package net.democracycraft.homelandSecurity.internal.data.config.game;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.concurrent.TimeUnit;

/**
 * How duels run: how long a challenge waits, how long a duel lasts, and when it ends. What each
 * setting does is written above it in {@code duel-config.yml}.
 */
@ConfigSerializable
public record DuelConfig(
        @Setting("request-expiry-seconds") int requestExpirySeconds,
        @Setting("duration-seconds") int durationSeconds,
        @Setting("ending-warning-seconds") int endingWarningSeconds,
        @Setting("end-on-death") boolean endOnDeath
) {

    public DuelConfig {
        requestExpirySeconds = requestExpirySeconds > 0 ? requestExpirySeconds : DEFAULT_REQUEST_EXPIRY_SECONDS;
        durationSeconds = durationSeconds > 0 ? durationSeconds : DEFAULT_DURATION_SECONDS;
        endingWarningSeconds = Math.max(0, endingWarningSeconds);
    }

    private static final int DEFAULT_REQUEST_EXPIRY_SECONDS = 60;
    private static final int DEFAULT_DURATION_SECONDS = 300;

    public long requestExpiryMillis() {
        return TimeUnit.SECONDS.toMillis(requestExpirySeconds);
    }

    public long durationMillis() {
        return TimeUnit.SECONDS.toMillis(durationSeconds);
    }

    public long endingWarningMillis() {
        return TimeUnit.SECONDS.toMillis(endingWarningSeconds);
    }
}
