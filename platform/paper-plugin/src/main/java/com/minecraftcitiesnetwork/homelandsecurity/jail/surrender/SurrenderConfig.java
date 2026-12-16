package com.minecraftcitiesnetwork.homelandsecurity.jail.surrender;

import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Configuration for turning yourself in: a wanted player walking into a processing room and
 * booking themselves in, with no officer involved.
 * <p>
 * The sentence is derived, never typed. There is nobody at the other end of the dialog to move a
 * slider, so it is the arrest length - the wanted level times the minutes-per-wanted-point of
 * {@code jail-confirm-menu.yml} - scaled by {@link #sentenceMultiplier()}.
 * <p>
 * The multiplier ships at {@code 1.0} - the mechanism exists, the discount does not,
 * until somebody decides what cooperation is worth here.
 */
public class SurrenderConfig {

    /** What the multiplier falls back to when unset or nonsensical: the full arrest sentence. */
    private static final double DEFAULT_SENTENCE_MULTIPLIER = 1.0D;

    private final boolean enabled;

    private final double sentenceMultiplier;

    private final int minimumSentenceMinutes;

    private final boolean allowFugitives;

    private final @NotNull String reason;

    public SurrenderConfig(
            boolean enabled,
            double sentenceMultiplier,
            int minimumSentenceMinutes,
            boolean allowFugitives,
            @NotNull String reason
    ) {
        this.enabled = enabled;
        this.sentenceMultiplier = sentenceMultiplier;
        this.minimumSentenceMinutes = minimumSentenceMinutes;
        this.allowFugitives = allowFugitives;
        this.reason = reason;
    }

    /**
     * Adapter constructor. Warns about a multiplier that would give sentences away, because the
     * feature would still read as working while handing out instant pardons.
     */
    public SurrenderConfig(@NotNull SurrenderSettings settings, @NotNull Logger logger) {
        this(
                settings.enabled(),
                settings.sentenceMultiplier(),
                settings.minimumSentenceMinutes(),
                settings.allowFugitives(),
                settings.reason()
        );

        if (enabled && sentenceMultiplier <= 0) {
            StyledLog.warn(logger, "Surrender",
                    "surrender-config.yml has surrenders enabled with sentence-multiplier=" + sentenceMultiplier
                            + ", which would jail nobody for any time at all. Using "
                            + DEFAULT_SENTENCE_MULTIPLIER + " until a positive multiplier is set.");
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * The multiplier applied to the arrest sentence, never zero or negative: a surrender that
     * files no time is a pardon, and {@code jailPlayer} refuses those anyway.
     */
    public double sentenceMultiplier() {
        return sentenceMultiplier > 0 ? sentenceMultiplier : DEFAULT_SENTENCE_MULTIPLIER;
    }

    public boolean isAllowFugitives() {
        return allowFugitives;
    }

    public @NotNull String reason() {
        return reason;
    }

    /**
     * The floor on a surrender sentence, in milliseconds. At least one minute: the sentence has to
     * survive the next serving tick to be a sentence at all.
     */
    public long minimumSentenceMs() {
        return TimeUnit.MINUTES.toMillis(Math.max(1, minimumSentenceMinutes));
    }
}
