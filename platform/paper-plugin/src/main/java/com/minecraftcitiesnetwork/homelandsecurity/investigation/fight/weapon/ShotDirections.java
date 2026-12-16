package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon;

import com.minecraftcitiesnetwork.homelandsecurity.guide.CompassPoints;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The compass point a shot was fired toward, from the shooter's yaw.
 * <p>
 * The labels come from config so a server can spell them its own way, north first like every
 * compass list in the configs - see {@link CompassPoints}. The built-in eight are the fallback when
 * the list is missing or the wrong length, refused rather than guessed at.
 */
public final class ShotDirections {

    /** North first, then clockwise. */
    public static final @NotNull List<String> DEFAULT_POINTS = List.of("N", "NE", "E", "SE", "S", "SW", "W", "NW");

    private ShotDirections() {
    }

    public static @NotNull String label(double yaw, @NotNull List<String> points) {
        List<String> labels = points.size() == CompassPoints.COUNT ? points : DEFAULT_POINTS;
        return labels.get(CompassPoints.indexOfYaw(yaw));
    }
}
