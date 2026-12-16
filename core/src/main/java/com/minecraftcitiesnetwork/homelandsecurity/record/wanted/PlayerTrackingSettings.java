package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.guide.CompassDisplaySettings;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Configuration of the wanted-player tracking compass: the action bar an officer follows while
 * hunting a tracked player.
 * <p>
 * Template placeholders: {@code %target_name%}, {@code %cardinal_direction%} (where the last
 * known position lies), {@code %current_direction%} (where the officer is facing),
 * {@code %distance%} (horizontal blocks to the last known position) and
 * {@code %vertical_indicator%}. The broken template renders instead while the target sneaks or
 * is invisible. The code, not the template, hides the target's heading, distance and height: they
 * go out as the fixed {@code hidden-value}, and the template's markup only styles it.
 */
@ConfigSerializable
public record PlayerTrackingSettings(
        @Setting("actionbar-minimessage") @Required @NotNull String actionBarMiniMessage,
        @Setting("actionbar-broken-line") @Required @NotNull String actionBarBrokenLine,
        @Setting("interval-ticks") int intervalTicks,
        @Setting("target-refresh-ticks") int targetRefreshTicks,
        @Setting("vertical-threshold") double verticalThreshold,
        @Setting("compass-names") @Required @NotNull List<String> compassNames,
        @Setting("up-arrow-frames") @Required @NotNull List<String> upArrowFrames,
        @Setting("down-arrow-frames") @Required @NotNull List<String> downArrowFrames,
        @Setting("hidden-value") @Required @NotNull String hiddenValue
) implements CompassDisplaySettings {

    private static final int MINIMUM_INTERVAL_TICKS = 2;
    private static final int DEFAULT_INTERVAL_TICKS = 5;
    private static final int DEFAULT_TARGET_REFRESH_TICKS = 40;
    private static final double DEFAULT_VERTICAL_THRESHOLD = 3.0;
    private static final @NotNull String DEFAULT_HIDDEN_VALUE = "???";

    /** A placeholder a broken compass still shows as it is: the target's name is no secret. */
    private static final @NotNull String TARGET_NAME = "%target_name%";

    /** A placeholder a broken compass still shows as it is: the officer's own facing, which their own compass shows. */
    private static final @NotNull String CURRENT_DIRECTION = "%current_direction%";

    /** N, NE, E, SE, S, SW, W, NW - the order the compass math indexes into. */
    private static final @NotNull List<String> DEFAULT_COMPASS_NAMES =
            List.of("N", "NE", "E", "SE", "S", "SW", "W", "NW");

    private static final @NotNull List<String> DEFAULT_UP_FRAMES = List.of("^", "^^");
    private static final @NotNull List<String> DEFAULT_DOWN_FRAMES = List.of("v", "vv");

    public PlayerTrackingSettings {
        intervalTicks = intervalTicks >= MINIMUM_INTERVAL_TICKS ? intervalTicks : DEFAULT_INTERVAL_TICKS;
        verticalThreshold = verticalThreshold > 0 ? verticalThreshold : DEFAULT_VERTICAL_THRESHOLD;
        // A list that is not the eight points, or has no frames, reads as the built-in one.
        compassNames = compassNames.size() == 8 ? List.copyOf(compassNames) : DEFAULT_COMPASS_NAMES;
        upArrowFrames = !upArrowFrames.isEmpty() ? List.copyOf(upArrowFrames) : DEFAULT_UP_FRAMES;
        downArrowFrames = !downArrowFrames.isEmpty() ? List.copyOf(downArrowFrames) : DEFAULT_DOWN_FRAMES;
        hiddenValue = hiddenValue.isBlank() ? DEFAULT_HIDDEN_VALUE : hiddenValue.strip();
        // Never faster than the compass itself is redrawn.
        targetRefreshTicks = Math.max(intervalTicks, targetRefreshTicks > 0 ? targetRefreshTicks : DEFAULT_TARGET_REFRESH_TICKS);
    }

    /**
     * Whether tracking is switched on: a blank tracking line switches it off, as its comment in the
     * file says. Then nobody is offered Track, no track starts, and no bar is drawn. It used to
     * switch off only the whole bar, so a track still started, the detective's own bar was hidden
     * for it, and a sneaking target still drew the broken one.
     */
    public boolean enabled() {
        return !actionBarMiniMessage.isBlank();
    }

    /**
     * The rendered tracking line, empty when the template is blank (tracking disabled).
     */
    public @NotNull Optional<Component> getActionBar(@NotNull Map<String, String> placeholders) {
        if (!enabled()) {
            return Optional.empty();
        }
        return Optional.of(MiniMessageUtil.parseOrPlain(actionBarMiniMessage, placeholders));
    }

    /**
     * The broken-compass line, falling back to the normal one when the broken template is blank -
     * a server without one simply has no evasion mechanic.
     */
    public @NotNull Optional<Component> getBrokenActionBar(@NotNull Map<String, String> placeholders) {
        if (!enabled()) {
            return Optional.empty();
        }
        if (actionBarBrokenLine.isBlank()) {
            return getActionBar(placeholders);
        }
        // The compass is broken because the target is hiding, so the line must not carry where
        // they are. Scrambling is drawn by the client: sent the real heading and distance, a
        // modified client reads them straight off the line. Each hidden value goes out as the same
        // fixed text whatever it was, since its length would still give the distance's size, a
        // cardinal from a diagonal heading and level from not level. The target's name is no
        // secret, and the officer's own facing is theirs to see.
        Map<String, String> hidden = new HashMap<>(placeholders.size());
        placeholders.forEach((key, value) ->
                hidden.put(key, TARGET_NAME.equals(key) || CURRENT_DIRECTION.equals(key) ? value : hiddenValue));
        return Optional.of(MiniMessageUtil.parseOrPlain(actionBarBrokenLine, hidden));
    }

    /**
     * The compass point for an index 0..7 (N..NW clockwise). The list is the built-in one when the
     * configured list is missing or not exactly eight entries - a seven-point compass lies.
     */
    @Override
    public @NotNull String getCompassName(int index) {
        return compassNames.get(Math.floorMod(index, 8));
    }

    @Override
    public @NotNull String getUpArrowFrame(long frameCounter) {
        return frameOf(upArrowFrames, frameCounter);
    }

    @Override
    public @NotNull String getDownArrowFrame(long frameCounter) {
        return frameOf(downArrowFrames, frameCounter);
    }

    private static @NotNull String frameOf(@NotNull List<String> frames, long frameCounter) {
        return frames.get(Math.floorMod(frameCounter, frames.size()));
    }
}
