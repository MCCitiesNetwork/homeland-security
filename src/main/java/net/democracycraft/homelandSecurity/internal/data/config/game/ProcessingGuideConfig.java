package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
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
@Configurable(name = "GeneratedProcessingGuideConfig")
public class ProcessingGuideConfig implements CompassDisplayConfig {

    private static final int MINIMUM_INTERVAL_TICKS = 2;
    private static final int DEFAULT_INTERVAL_TICKS = 5;
    private static final double DEFAULT_VERTICAL_THRESHOLD = 3.0;

    /** N, NE, E, SE, S, SW, W, NW - the order the compass math indexes into. */
    private static final List<String> DEFAULT_COMPASS_NAMES =
            List.of("N", "NE", "E", "SE", "S", "SW", "W", "NW");

    private static final List<String> DEFAULT_UP_FRAMES = List.of("^", "^^");
    private static final List<String> DEFAULT_DOWN_FRAMES = List.of("v", "vv");

    @ConfigValue(fieldName = "actionbar-minimessage", comment = "The guide action bar (MiniMessage). Placeholders: %processing_room%, %cardinal_direction%, %current_direction%, %distance%, %vertical_indicator%. Leave empty to disable the guide entirely.")
    private final String actionBarMiniMessage;

    @ConfigValue(fieldName = "interval-ticks", comment = "Ticks between guide updates. A compass has to feel live, so this floors at 2; default 5.")
    private final int intervalTicks;

    @ConfigValue(fieldName = "vertical-threshold", comment = "Blocks of height difference from which the room counts as above or below and the arrow shows.")
    private final double verticalThreshold;

    @ConfigValue(fieldName = "compass-names", comment = "The eight compass point names, in order N, NE, E, SE, S, SW, W, NW. Missing or wrong-sized lists fall back to the English defaults.")
    private final List<String> compassNames;

    @ConfigValue(fieldName = "up-arrow-frames", comment = "Animation frames cycled while the room is above the officer. Plain text.")
    private final List<String> upArrowFrames;

    @ConfigValue(fieldName = "down-arrow-frames", comment = "Animation frames cycled while the room is below the officer. Plain text.")
    private final List<String> downArrowFrames;

    public ProcessingGuideConfig(
            @Nullable String actionBarMiniMessage,
            int intervalTicks,
            double verticalThreshold,
            @Nullable List<String> compassNames,
            @Nullable List<String> upArrowFrames,
            @Nullable List<String> downArrowFrames
    ) {
        this.actionBarMiniMessage = actionBarMiniMessage;
        this.intervalTicks = intervalTicks;
        this.verticalThreshold = verticalThreshold;
        this.compassNames = compassNames;
        this.upArrowFrames = upArrowFrames;
        this.downArrowFrames = downArrowFrames;
    }

    public ProcessingGuideConfig(@NotNull GeneratedProcessingGuideConfig generated) {
        this(
                generated.getActionBarMiniMessage(),
                generated.getIntervalTicks(),
                generated.getVerticalThreshold(),
                generated.getCompassNames(),
                generated.getUpArrowFrames(),
                generated.getDownArrowFrames()
        );
    }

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
