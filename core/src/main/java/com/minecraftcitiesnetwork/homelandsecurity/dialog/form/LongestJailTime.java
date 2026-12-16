package com.minecraftcitiesnetwork.homelandsecurity.dialog.form;

import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Objects;

/**
 * The longest jail time a form takes for one thing - a wanted point, a jailing - or none at all.
 * <p>
 * "None" is its own shape and not a length. It was a length of zero, which a form also reads as
 * "no jail time", so the two could be taken for each other.
 */
public sealed interface LongestJailTime permits LongestJailTime.None, LongestJailTime.UpTo {

    /** No longest jail time: what staff with the admin tools are held to. */
    @NotNull LongestJailTime NONE = new None();

    /** A longest jail time, which must be more than nothing. */
    static @NotNull LongestJailTime upTo(@NotNull Duration longest) {
        return new UpTo(longest);
    }

    /**
     * Reads a jail time as {@link TypedAmounts#duration} reads a length, refusing one longer than
     * this allows.
     *
     * @param typed what the player typed
     * @return the jail time, or a refusal holding what was typed
     */
    @NotNull Parsed<Duration> read(@NotNull String typed);

    /** Any length is taken. */
    record None() implements LongestJailTime {

        @Override
        public @NotNull Parsed<Duration> read(@NotNull String typed) {
            return TypedAmounts.duration(typed);
        }
    }

    /** @param longest the longest length taken, more than nothing */
    record UpTo(@NotNull Duration longest) implements LongestJailTime {

        public UpTo {
            Objects.requireNonNull(longest, "longest");
            if (!longest.isPositive()) {
                throw new IllegalArgumentException("A longest jail time is more than nothing; for none, use LongestJailTime.NONE.");
            }
        }

        @Override
        public @NotNull Parsed<Duration> read(@NotNull String typed) {
            return TypedAmounts.jailTime(typed, longest);
        }
    }
}
