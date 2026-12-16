package com.minecraftcitiesnetwork.homelandsecurity.jail.bail;

import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.jetbrains.annotations.NotNull;

import java.util.logging.Logger;

/**
 * Configuration for jail bails: what a prisoner has to pay to buy the rest of their sentence.
 * <p>
 * The price is a fixed rate per minute of sentence still to serve, so it always tracks the current
 * punishment; a sentence with less than a minute left pays the proportional fraction of the rate.
 * Nothing is stored per prisoner: amounts are computed on demand from this config and the live
 * remaining time, so editing the rate and reloading changes every outstanding bail at once.
 */
public class BailConfig {

    private final boolean enabled;

    private final double ratePerMinute;

    private final double minimumBail;

    public BailConfig(
            boolean enabled,
            double ratePerMinute,
            double minimumBail
    ) {
        this.enabled = enabled;
        this.ratePerMinute = ratePerMinute;
        this.minimumBail = minimumBail;
    }

    /**
     * Adapter constructor. Warns when bails are switched on with a rate that would give sentences
     * away, because that combination reads as working while silently releasing for free.
     */
    public BailConfig(@NotNull BailSettings settings, @NotNull Logger logger) {
        this(
                settings.enabled(),
                settings.ratePerMinute(),
                settings.minimumBail()
        );

        if (enabled && ratePerMinute <= 0) {
            StyledLog.warn(logger, "Bail",
                    "bail-config.yml has bails enabled with rate-per-minute=" + ratePerMinute
                            + ", which would release prisoners for free. Bails stay disabled until a positive rate is set.");
        }
    }

    /**
     * Whether bails can actually be paid: switched on and priced.
     */
    public boolean isOperational() {
        return enabled && ratePerMinute > 0;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public double ratePerMinute() {
        return ratePerMinute;
    }

    public double minimumBail() {
        return Math.max(0.0, minimumBail);
    }
}
