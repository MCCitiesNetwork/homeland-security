package com.minecraftcitiesnetwork.homelandsecurity.investigation.hazard;

import org.jetbrains.annotations.NotNull;

/**
 * When a hazard is the doing of the player who put somebody in it.
 * <p>
 * Counted in server ticks, not in the timestamps attacks carry: those resolve to a whole second,
 * and the rule turns on whether something began within one.
 *
 * @param windowTicks    how long a hazard goes on being charged once it has started, counted from
 *                       the hit or from the landing; zero or less switches the rule off
 * @param startTicks     how soon after the hit they must leave the ground for it to be a fall they
 *                       were sent on, and how soon after the hit or the landing a hazard must start
 * @param maxFlightTicks the longest a fall is followed, for one that never lands
 */
public record HazardRule(long windowTicks, long startTicks, long maxFlightTicks) {

    private static final long TICKS_PER_SECOND = 20L;

    /** What the shipped config says. */
    public static final @NotNull HazardRule DEFAULT = ofSeconds(5, 1.0D, 10);

    /** No hazard is anybody's doing. What {@code hazard-kill-window-seconds: 0} asks for. */
    public static final @NotNull HazardRule OFF = new HazardRule(0L, 0L, 0L);

    public static @NotNull HazardRule ofSeconds(int windowSeconds, double startSeconds, int maxFlightSeconds) {
        return new HazardRule(
                windowSeconds * TICKS_PER_SECOND,
                Math.round(startSeconds * TICKS_PER_SECOND),
                maxFlightSeconds * TICKS_PER_SECOND);
    }

    public boolean enabled() {
        return windowTicks > 0L;
    }
}
