package net.democracycraft.homelandSecurity.internal.gameplay.guide;

import org.jetbrains.annotations.NotNull;

/**
 * The display knobs every compass action bar shares: update cadence, the eight compass point
 * names, the vertical arrow animation and its threshold. Each guide feature keeps its own config
 * file and templates; implementing this is what lets {@link AbstractCompassGuideManager} compute
 * the shared placeholders without knowing which feature it is ticking for.
 */
public interface CompassDisplayConfig {

    /** Ticks between bar updates, already floored by the implementation. */
    int getIntervalTicks();

    /** Blocks of height difference from which the target counts as above or below. */
    double getVerticalThreshold();

    /** The compass point for an index 0..7 (N..NW clockwise). */
    @NotNull String getCompassName(int index);

    /** The up-arrow animation frame for a frame counter. */
    @NotNull String getUpArrowFrame(long frameCounter);

    /** The down-arrow animation frame for a frame counter. */
    @NotNull String getDownArrowFrame(long frameCounter);
}
