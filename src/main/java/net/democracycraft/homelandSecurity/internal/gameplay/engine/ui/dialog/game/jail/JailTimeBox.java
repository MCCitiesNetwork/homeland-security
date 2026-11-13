package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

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
     * The sentence the charges add up to, written the way the box reads it back: days, hours and
     * minutes, leaving out any that are zero, such as {@code 1d2h30m} or {@code 45m}.
     *
     * @param minutes the minutes the outstanding charges add up to
     * @return the text, or empty when there is nothing to serve, so the officer types the time
     */
    public static @NotNull String prefill(long minutes) {
        if (minutes <= 0) {
            return "";
        }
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
