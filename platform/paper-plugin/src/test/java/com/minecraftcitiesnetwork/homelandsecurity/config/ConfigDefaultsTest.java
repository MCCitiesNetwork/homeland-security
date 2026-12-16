package com.minecraftcitiesnetwork.homelandsecurity.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.PlayerTrackingSettings;
import com.minecraftcitiesnetwork.homelandsecurity.guide.ProcessingGuideSettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplaySettings;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayActorPhysicsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.CommentedConfigurationNode;

/**
 * A config record's component holds the value the plugin uses, so a default or a floor is applied
 * as the record is built. These are the ones where one setting bounds another, and the order they
 * are applied in is the rule.
 */
class ConfigDefaultsTest {

    /** The shipped file read into {@code type}, with the given keys overwritten. */
    private static <T> T shipped(String resource, Class<T> type, Map<String, Object> overrides) throws IOException {
        String text;
        try (InputStream stream = ConfigDefaultsTest.class.getResourceAsStream("/" + resource)) {
            Assertions.assertThat(stream).as(resource + " ships in the jar").isNotNull();
            text = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        CommentedConfigurationNode node = ConfigYaml.parse(text);
        for (Map.Entry<String, Object> override : overrides.entrySet()) {
            node.node(override.getKey()).set(override.getValue());
        }
        return node.get(type);
    }

    private static ReplaySettings replay(Map<String, Object> overrides) throws IOException {
        return shipped("game-config/replay/replay-config.yml", ReplaySettings.class, overrides);
    }

    @Test
    @DisplayName("the fastest replay speed is never below the slowest")
    void theMaximumSpeedIsNeverBelowTheMinimum() throws IOException {
        ReplaySettings config = replay(Map.of("min-speed-multiplier", 2.0D, "max-speed-multiplier", 1.0D));

        Assertions.assertThat(config.maxSpeedMultiplier()).isEqualTo(2.0D);
    }

    @Test
    @DisplayName("the speed a replay starts at is held inside the configured bounds")
    void theDefaultSpeedIsClampedIntoTheBounds() throws IOException {
        Map<String, Object> bounds = Map.of("min-speed-multiplier", 0.5D, "max-speed-multiplier", 4.0D);

        Assertions.assertThat(replay(with(bounds, "default-speed-multiplier", 9.0D)).defaultSpeedMultiplier()).isEqualTo(4.0D);
        Assertions.assertThat(replay(with(bounds, "default-speed-multiplier", 0.1D)).defaultSpeedMultiplier()).isEqualTo(0.5D);
        Assertions.assertThat(replay(with(bounds, "default-speed-multiplier", 2.0D)).defaultSpeedMultiplier()).isEqualTo(2.0D);
    }

    @Test
    @DisplayName("a start speed left at zero is normal speed")
    void aMissingDefaultSpeedIsNormalSpeed() throws IOException {
        Map<String, Object> bounds = Map.of("min-speed-multiplier", 0.5D, "max-speed-multiplier", 4.0D);

        Assertions.assertThat(replay(with(bounds, "default-speed-multiplier", 0.0D)).defaultSpeedMultiplier()).isEqualTo(1.0D);
    }

    @Test
    @DisplayName("a teleport threshold under the walk pace is raised to it")
    void theTeleportThresholdIsNeverBelowTheWalkPace() throws IOException {
        ReplaySettings config = replay(Map.of(
                "walk-pace-blocks-per-second", 6.0D, "teleport-fallback-speed-blocks-per-second", 2.0D));

        Assertions.assertThat(config.teleportFallbackSpeedBlocksPerSecond()).isEqualTo(6.0D);
    }

    @Test
    @DisplayName("a tracked target is never looked up more often than the compass is redrawn")
    void theTargetRefreshIsNeverFasterThanTheCompass() throws IOException {
        PlayerTrackingSettings config = shipped("game-config/player-tracking-config.yml", PlayerTrackingSettings.class,
                Map.of("interval-ticks", 10, "target-refresh-ticks", 4));

        Assertions.assertThat(config.targetRefreshTicks()).isEqualTo(10);
    }

    @Test
    @DisplayName("a compass interval under two ticks falls back to the default before it bounds the refresh")
    void aTooShortIntervalIsReplacedBeforeItBoundsTheRefresh() throws IOException {
        PlayerTrackingSettings config = shipped("game-config/player-tracking-config.yml", PlayerTrackingSettings.class,
                Map.of("interval-ticks", 1, "target-refresh-ticks", 1));

        Assertions.assertThat(config.intervalTicks()).isGreaterThanOrEqualTo(2);
        Assertions.assertThat(config.targetRefreshTicks()).isEqualTo(config.intervalTicks());
    }

    @Test
    @DisplayName("a fall's top speed is never below the speed it starts at")
    void theTerminalFallSpeedIsNeverBelowTheInitial() throws IOException {
        ReplayActorPhysicsSettings config = shipped("game-config/replay/actor-physics.yml", ReplayActorPhysicsSettings.class,
                Map.of("fall-initial-blocks-per-tick", 2.0D, "fall-terminal-blocks-per-tick", 1.0D));

        Assertions.assertThat(config.fallTerminalBlocksPerTick()).isEqualTo(2.0D);
    }

    @Test
    @DisplayName("a compass list that is not eight names, and an empty frame list, read as the built-in ones")
    void theCompassAndArrowListsHoldTheirDefaults() throws IOException {
        PlayerTrackingSettings tracking = shipped("game-config/player-tracking-config.yml", PlayerTrackingSettings.class,
                Map.of("compass-names", List.of("A", "B"), "up-arrow-frames", List.of(), "vertical-threshold", 0.0D));

        Assertions.assertThat(tracking.compassNames()).containsExactly("N", "NE", "E", "SE", "S", "SW", "W", "NW");
        Assertions.assertThat(tracking.getUpArrowFrame(1L)).isEqualTo("^^");
        Assertions.assertThat(tracking.verticalThreshold()).isEqualTo(3.0D);
        Assertions.assertThat(tracking.getCompassName(9)).isEqualTo("NE");

        ProcessingGuideSettings guide = shipped("game-config/processing-guide-config.yml", ProcessingGuideSettings.class,
                Map.of("down-arrow-frames", List.of(), "interval-ticks", 1));
        Assertions.assertThat(guide.getDownArrowFrame(0L)).isEqualTo("v");
        Assertions.assertThat(guide.intervalTicks()).isEqualTo(5);

        ProcessingGuideSettings kept = shipped("game-config/processing-guide-config.yml", ProcessingGuideSettings.class, Map.of());
        Assertions.assertThat(kept.getUpArrowFrame(1L)).isEqualTo("\u25b3");
    }

    @Test
    @DisplayName("a blank wanted-award reason reads as the bare case reference, and a real one names the case")
    void theWantedAwardReasonHoldsItsDefault() throws IOException {
        String resource = "game-config/investigation-lifecycle.yml";

        Assertions.assertThat(shipped(resource, InvestigationLifecycleSettings.class, Map.of("wanted-award-reason", "  "))
                .getWantedAwardReason("F524")).isEqualTo("F524");
        Assertions.assertThat(shipped(resource, InvestigationLifecycleSettings.class, Map.of("wanted-award-reason", "Murder of %case%"))
                .getWantedAwardReason("F524")).isEqualTo("Murder of F524");
    }

    private static Map<String, Object> with(Map<String, Object> base, String key, Object value) {
        Map<String, Object> all = new HashMap<>(base);
        all.put(key, value);
        return all;
    }
}
