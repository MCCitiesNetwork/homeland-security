package com.minecraftcitiesnetwork.homelandsecurity.util;

import org.jetbrains.annotations.NotNull;

import java.util.concurrent.TimeUnit;

/**
 * Player-facing duration formatting, shared by every surface that shows a time span
 * (jail sentences, tool cooldowns, dialogs).
 */
public final class DurationUtil {

    private DurationUtil() {
    }

    // parseMillis lived here and was deleted. Nothing called it: admin commands parse a duration
    // through CommandArguments.durationOrTell, the jail dialog reads its time box through TypedAmounts,
    // and jail-mine-config goes through plugin-infrastructure's DurationParserUtil - which is the
    // network's shared grammar and the right place for any new duration parsing. What is left here
    // is format, which nothing else provides.

    /**
     * Formats seconds as minutes and seconds, as {@code 05:07}: how a minigame shows its time left,
     * in its action bar, on the Minigames screen and in {@code /hs admin minigame list}.
     *
     * @param seconds the time in seconds; negative values read as zero
     */
    public static @NotNull String clock(int seconds) {
        int total = Math.max(0, seconds);
        return String.format("%02d:%02d", total / 60, total % 60);
    }

    /**
     * Formats a duration as e.g. {@code 1h 23m 45s}, dropping leading zero units.
     *
     * @param millis the duration in milliseconds; negative values read as zero
     * @return the formatted duration
     */
    public static @NotNull String format(long millis) {
        long totalSeconds = Math.max(0, millis) / 1000;
        long hours = TimeUnit.SECONDS.toHours(totalSeconds);
        long minutes = TimeUnit.SECONDS.toMinutes(totalSeconds) % 60;
        long seconds = totalSeconds % 60;

        StringBuilder formatted = new StringBuilder();
        if (hours > 0) {
            formatted.append(hours).append("h ");
        }
        if (hours > 0 || minutes > 0) {
            formatted.append(minutes).append("m ");
        }
        formatted.append(seconds).append("s");
        return formatted.toString();
    }
}
