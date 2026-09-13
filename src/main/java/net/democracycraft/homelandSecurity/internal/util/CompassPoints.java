package net.democracycraft.homelandSecurity.internal.util;

/**
 * Which of the eight compass points a Minecraft yaw faces, in the order every compass list in the
 * configs is written: north first, then clockwise - N, NE, E, SE, S, SW, W, NW.
 * <p>
 * Minecraft's yaw runs clockwise from south: 0 faces south, 90 west, 180 north, 270 east. Each
 * point owns the 45 degrees centred on it.
 */
public final class CompassPoints {

    /** How many points a compass list must have. */
    public static final int COUNT = 8;

    private CompassPoints() {
    }

    public static int indexOfYaw(double yaw) {
        double normalised = ((yaw % 360.0D) + 360.0D) % 360.0D;
        int southFirst = (int) Math.floor((normalised + 22.5D) / 45.0D) % COUNT;
        return (southFirst + COUNT / 2) % COUNT;
    }
}
