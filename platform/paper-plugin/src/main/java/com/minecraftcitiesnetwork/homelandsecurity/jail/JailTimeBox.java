package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.TypedAmounts;
import org.jetbrains.annotations.NotNull;

/**
 * What the jail time box on the jailing form starts with.
 */
public final class JailTimeBox {

    private static final long MINUTES_PER_HOUR = 60L;
    private static final long MINUTES_PER_DAY = 24L * MINUTES_PER_HOUR;

    private JailTimeBox() {
    }

    /**
     * {@code minutes} held to the longest the jail time box can read, so a limit or a prefilled
     * value is one that can be typed.
     *
     * @param minutes a length of time in minutes
     */
    public static long readable(long minutes) {
        return Math.min(minutes, TypedAmounts.LONGEST_READABLE_MINUTES);
    }

    /**
     * The sentence the charges add up to, written the way the box reads it back: days, hours and
     * minutes, leaving out any that are zero, such as {@code 1d2h30m} or {@code 45m}.
     *
     * A total longer than {@link TypedAmounts#LONGEST_READABLE_MINUTES} is written as that, the
     * longest the box can read back.
     *
     * @param chargedMinutes the minutes the outstanding charges add up to
     * @return the text, or empty when there is nothing to serve, so the officer types the time
     */
    public static @NotNull String prefill(long chargedMinutes) {
        if (chargedMinutes <= 0) {
            return "";
        }
        long minutes = readable(chargedMinutes);
        long days = minutes / MINUTES_PER_DAY;
        long hours = (minutes % MINUTES_PER_DAY) / MINUTES_PER_HOUR;
        long rest = minutes % MINUTES_PER_HOUR;

        StringBuilder text = new StringBuilder();
        if (days > 0) {
            text.append(days).append('d');
        }
        if (hours > 0) {
            text.append(hours).append('h');
        }
        if (rest > 0) {
            text.append(rest).append('m');
        }
        return text.toString();
    }
}
