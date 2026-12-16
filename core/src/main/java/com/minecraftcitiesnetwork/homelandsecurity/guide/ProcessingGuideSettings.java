package com.minecraftcitiesnetwork.homelandsecurity.guide;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;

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
public record ProcessingGuideSettings(
        @Setting("actionbar-minimessage") @Required @NotNull String actionBarMiniMessage,
        @Setting("interval-ticks") int intervalTicks,
        @Setting("vertical-threshold") double verticalThreshold,
        @Setting("compass-names") @Required @NotNull List<String> compassNames,
        @Setting("up-arrow-frames") @Required @NotNull List<String> upArrowFrames,
        @Setting("down-arrow-frames") @Required @NotNull List<String> downArrowFrames
) implements CompassDisplaySettings {

    private static final int MINIMUM_INTERVAL_TICKS = 2;
    private static final int DEFAULT_INTERVAL_TICKS = 5;
    private static final double DEFAULT_VERTICAL_THRESHOLD = 3.0;

    /** N, NE, E, SE, S, SW, W, NW - the order the compass math indexes into. */
    private static final @NotNull List<String> DEFAULT_COMPASS_NAMES =
            List.of("N", "NE", "E", "SE", "S", "SW", "W", "NW");

    private static final @NotNull List<String> DEFAULT_UP_FRAMES = List.of("^", "^^");
    private static final @NotNull List<String> DEFAULT_DOWN_FRAMES = List.of("v", "vv");

    public ProcessingGuideSettings {
        intervalTicks = intervalTicks >= MINIMUM_INTERVAL_TICKS ? intervalTicks : DEFAULT_INTERVAL_TICKS;
        verticalThreshold = verticalThreshold > 0 ? verticalThreshold : DEFAULT_VERTICAL_THRESHOLD;
        // A list that is not the eight points, or has no frames, reads as the built-in one.
        compassNames = compassNames.size() == 8 ? List.copyOf(compassNames) : DEFAULT_COMPASS_NAMES;
        upArrowFrames = !upArrowFrames.isEmpty() ? List.copyOf(upArrowFrames) : DEFAULT_UP_FRAMES;
        downArrowFrames = !downArrowFrames.isEmpty() ? List.copyOf(downArrowFrames) : DEFAULT_DOWN_FRAMES;
    }

    /**
     * The rendered guide line, empty when the template is blank (guide disabled).
     */
    public @NotNull Optional<Component> getActionBar(@NotNull Map<String, String> placeholders) {
        if (actionBarMiniMessage.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(MiniMessageUtil.parseOrPlain(actionBarMiniMessage, placeholders));
    }

    /**
     * The compass point for an index 0..7 (N..NW clockwise). The list is the built-in one when the
     * configured list is missing or not exactly eight entries - a seven-point compass lies.
     */
    public @NotNull String getCompassName(int index) {
        return compassNames.get(Math.floorMod(index, 8));
    }

    public @NotNull String getUpArrowFrame(long frameCounter) {
        return frameOf(upArrowFrames, frameCounter);
    }

    public @NotNull String getDownArrowFrame(long frameCounter) {
        return frameOf(downArrowFrames, frameCounter);
    }

    private static @NotNull String frameOf(@NotNull List<String> frames, long frameCounter) {
        return frames.get(Math.floorMod(frameCounter, frames.size()));
    }
}
