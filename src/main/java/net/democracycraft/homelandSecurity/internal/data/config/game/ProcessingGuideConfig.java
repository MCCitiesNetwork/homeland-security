package net.democracycraft.homelandSecurity.internal.data.config.game;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import net.democracycraft.homelandSecurity.internal.gameplay.guide.CompassDisplayConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Configuration of the processing-room guide: the compass action bar an officer follows while
 * walking a suspect to a processing room.
 * <p>
 * Template placeholders: {@code %processing_room%} (the chosen room), {@code %cardinal_direction%}
 * (where the room lies, as a compass point), {@code %current_direction%} (where the officer is
 * facing), {@code %distance%} (horizontal blocks to the room's center) and
 * {@code %vertical_indicator%} (an animated arrow when the room is clearly above or below, empty
 * when level).
 */
@ConfigSerializable
public record ProcessingGuideConfig(
        @Setting("actionbar-minimessage") String actionBarMiniMessage,
        @Setting("interval-ticks") int intervalTicks,
        @Setting("vertical-threshold") double verticalThreshold,
        @Setting("compass-names") List<String> compassNames,
        @Setting("up-arrow-frames") List<String> upArrowFrames,
        @Setting("down-arrow-frames") List<String> downArrowFrames
) implements CompassDisplayConfig {

    private static final int MINIMUM_INTERVAL_TICKS = 2;
    private static final int DEFAULT_INTERVAL_TICKS = 5;
    private static final double DEFAULT_VERTICAL_THRESHOLD = 3.0;

    /** N, NE, E, SE, S, SW, W, NW - the order the compass math indexes into. */
    private static final List<String> DEFAULT_COMPASS_NAMES =
            List.of("N", "NE", "E", "SE", "S", "SW", "W", "NW");

    private static final List<String> DEFAULT_UP_FRAMES = List.of("^", "^^");
    private static final List<String> DEFAULT_DOWN_FRAMES = List.of("v", "vv");

    /**
     * The rendered guide line, or null when the template is blank (guide disabled).
     */
    public @Nullable Component getActionBar(@NotNull Map<String, String> placeholders) {
        if (actionBarMiniMessage == null || actionBarMiniMessage.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(actionBarMiniMessage, placeholders);
    }

    public int getIntervalTicks() {
        return intervalTicks >= MINIMUM_INTERVAL_TICKS ? intervalTicks : DEFAULT_INTERVAL_TICKS;
    }

    public double getVerticalThreshold() {
        return verticalThreshold > 0 ? verticalThreshold : DEFAULT_VERTICAL_THRESHOLD;
    }

    /**
     * The compass point for an index 0..7 (N..NW clockwise). Falls back to the defaults when the
     * configured list is missing or not exactly eight entries - a seven-point compass lies.
     */
    public @NotNull String getCompassName(int index) {
        List<String> names = compassNames != null && compassNames.size() == 8 ? compassNames : DEFAULT_COMPASS_NAMES;
        return names.get(Math.floorMod(index, 8));
    }

    public @NotNull String getUpArrowFrame(long frameCounter) {
        return frameOf(upArrowFrames, DEFAULT_UP_FRAMES, frameCounter);
    }

    public @NotNull String getDownArrowFrame(long frameCounter) {
        return frameOf(downArrowFrames, DEFAULT_DOWN_FRAMES, frameCounter);
    }

    private static @NotNull String frameOf(@Nullable List<String> frames, @NotNull List<String> fallback, long frameCounter) {
        List<String> source = frames != null && !frames.isEmpty() ? frames : fallback;
        return source.get(Math.floorMod(frameCounter, source.size()));
    }
}
