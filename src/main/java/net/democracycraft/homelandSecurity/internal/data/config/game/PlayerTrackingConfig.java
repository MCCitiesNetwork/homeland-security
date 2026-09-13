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
 * Configuration of the wanted-player tracking compass: the action bar an officer follows while
 * hunting a tracked player.
 * <p>
 * Template placeholders: {@code %target_name%}, {@code %cardinal_direction%} (where the last
 * known position lies), {@code %current_direction%} (where the officer is facing),
 * {@code %distance%} (horizontal blocks to the last known position) and
 * {@code %vertical_indicator%}. The broken template renders instead while the target sneaks or
 * is invisible - its markup decides which details the officer loses.
 */
@ConfigSerializable
public record PlayerTrackingConfig(
        @Setting("actionbar-minimessage") String actionBarMiniMessage,
        @Setting("actionbar-broken-minimessage") String brokenActionBarMiniMessage,
        @Setting("interval-ticks") int intervalTicks,
        @Setting("target-refresh-ticks") int targetRefreshTicks,
        @Setting("vertical-threshold") double verticalThreshold,
        @Setting("compass-names") List<String> compassNames,
        @Setting("up-arrow-frames") List<String> upArrowFrames,
        @Setting("down-arrow-frames") List<String> downArrowFrames
) implements CompassDisplayConfig {

    private static final int MINIMUM_INTERVAL_TICKS = 2;
    private static final int DEFAULT_INTERVAL_TICKS = 5;
    private static final int DEFAULT_TARGET_REFRESH_TICKS = 40;
    private static final double DEFAULT_VERTICAL_THRESHOLD = 3.0;

    /** N, NE, E, SE, S, SW, W, NW - the order the compass math indexes into. */
    private static final List<String> DEFAULT_COMPASS_NAMES =
            List.of("N", "NE", "E", "SE", "S", "SW", "W", "NW");

    private static final List<String> DEFAULT_UP_FRAMES = List.of("^", "^^");
    private static final List<String> DEFAULT_DOWN_FRAMES = List.of("v", "vv");

    /**
     * The rendered tracking line, or null when the template is blank (tracking disabled).
     */
    public @Nullable Component getActionBar(@NotNull Map<String, String> placeholders) {
        if (actionBarMiniMessage == null || actionBarMiniMessage.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(actionBarMiniMessage, placeholders);
    }

    /**
     * The broken-compass line, falling back to the normal one when the broken template is blank -
     * a server without one simply has no evasion mechanic.
     */
    public @Nullable Component getBrokenActionBar(@NotNull Map<String, String> placeholders) {
        if (brokenActionBarMiniMessage == null || brokenActionBarMiniMessage.isBlank()) {
            return getActionBar(placeholders);
        }
        return MiniMessageUtil.parseOrPlain(brokenActionBarMiniMessage, placeholders);
    }

    @Override
    public int getIntervalTicks() {
        return intervalTicks >= MINIMUM_INTERVAL_TICKS ? intervalTicks : DEFAULT_INTERVAL_TICKS;
    }

    /**
     * Ticks between target position snapshots, never faster than the bar itself updates.
     */
    public int getTargetRefreshTicks() {
        int configured = targetRefreshTicks > 0 ? targetRefreshTicks : DEFAULT_TARGET_REFRESH_TICKS;
        return Math.max(getIntervalTicks(), configured);
    }

    @Override
    public double getVerticalThreshold() {
        return verticalThreshold > 0 ? verticalThreshold : DEFAULT_VERTICAL_THRESHOLD;
    }

    /**
     * The compass point for an index 0..7 (N..NW clockwise). Falls back to the defaults when the
     * configured list is missing or not exactly eight entries - a seven-point compass lies.
     */
    @Override
    public @NotNull String getCompassName(int index) {
        List<String> names = compassNames != null && compassNames.size() == 8 ? compassNames : DEFAULT_COMPASS_NAMES;
        return names.get(Math.floorMod(index, 8));
    }

    @Override
    public @NotNull String getUpArrowFrame(long frameCounter) {
        return frameOf(upArrowFrames, DEFAULT_UP_FRAMES, frameCounter);
    }

    @Override
    public @NotNull String getDownArrowFrame(long frameCounter) {
        return frameOf(downArrowFrames, DEFAULT_DOWN_FRAMES, frameCounter);
    }

    private static @NotNull String frameOf(@Nullable List<String> frames, @NotNull List<String> fallback, long frameCounter) {
        List<String> source = frames != null && !frames.isEmpty() ? frames : fallback;
        return source.get(Math.floorMod(frameCounter, source.size()));
    }
}
