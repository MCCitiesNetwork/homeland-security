package com.minecraftcitiesnetwork.homelandsecurity.replay;

import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.PlaybackDirection;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayComponentManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayState;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.function.Supplier;

/**
 * The playhead arithmetic of {@link ReplayImp}, without a server: advancing scales by speed and
 * signs by direction, both ends clamp, and the two boundaries behave differently on purpose -
 * the end freezes ({@link ReplayState#FINISHED}) while the start merely pauses.
 */
class ReplayPlayheadTest {

    private static final long DURATION_MS = 10_000L;

    private static final double MIN_SPEED = 0.25D;
    private static final double MAX_SPEED = 8.0D;

    /** Built through the public positional constructor, with distinct in-bounds values. */
    private static final Supplier<ReplaySettings> CONFIG = () -> new ReplaySettings(
            2,      // tick-period-ticks
            1.0D,   // default-speed-multiplier
            MIN_SPEED,
            MAX_SPEED,
            1.5D,   // melee-attacker-offset-blocks
            4.3D,   // walk-pace-blocks-per-second
            20.0D,  // teleport-fallback-speed-blocks-per-second
            0.0D,   // lead-in-seconds: zero keeps the playhead arithmetic below undisplaced
            0.75D,  // pause-trim-margin-seconds
            true,   // play-fight-pauses: real-time pauses keep the playhead arithmetic below linear
            "<red>Victim", "<gold>Suspect", "<white>%name%", "<yellow>Next to attack",
            "<gray>No more actions",
            1.0D,   // marker-scale
            0.4D,   // marker-vertical-offset-blocks
            45.0D,  // projectile-speed-blocks-per-second
            200.0D, "end_rod", 0.5D, "smoke", // firearm speed, tracer particle, spacing, muzzle flash
            "current",
            5.0D    // viewer-teleport-offset-blocks
    );

    /** The minimal concrete replay: real playhead mechanics, no-op rendering. */
    private static final class PlayheadOnlyReplay extends ReplayImp {

        private int frozenAtEndCount;

        /** Empty on purpose: this replay has nothing on stage, and the playhead needs nothing there. */
        private final ReplayComponentManager components = new ReplayComponentManagerImp();

        private PlayheadOnlyReplay() {
            super(CONFIG);
        }

        @Override
        public @NotNull ReplayComponentManager components() {
            return components;
        }

        @Override
        public long durationMs() {
            return DURATION_MS;
        }

        @Override
        protected void renderTick(long previousPlayheadMs, long playheadMs) {
        }

        @Override
        protected void onFrozenAtEnd() {
            frozenAtEndCount++;
        }

        /**
         * The component identity a real replay builds from its plugin and its case. Spelled out
         * literally here: this replay has neither, and the point of the fixture is that the
         * playhead mechanics need neither either.
         */
        @Override
        public @NotNull NamespacedKey namespaceKey() {
            return new NamespacedKey("homelandsecurity", "replay_playhead_test");
        }

        @Override
        public @NotNull Component name() {
            return Component.text("Playhead test replay");
        }

        @Override
        public @NotNull Component description() {
            return Component.text("A replay with real playhead mechanics and nothing on stage.");
        }

        @Override
        public void destroy() {
            markStopped();
        }
    }

    private static PlayheadOnlyReplay playingReplay() {
        PlayheadOnlyReplay replay = new PlayheadOnlyReplay();
        replay.start();
        return replay;
    }

    @Test
    @DisplayName("a speed that is not a number is normal speed, and one out of bounds is held to them")
    void clampsWhatAClientSends() {
        ReplaySettings settings = CONFIG.get();

        Assertions.assertThat(settings.clampSpeed(Double.NaN)).isEqualTo(1.0D);
        Assertions.assertThat(settings.clampSpeed(Double.POSITIVE_INFINITY)).isEqualTo(1.0D);
        Assertions.assertThat(settings.clampSpeed(100.0D)).isEqualTo(MAX_SPEED);
        Assertions.assertThat(settings.clampSpeed(0.0D)).isEqualTo(MIN_SPEED);
    }

    @Test
    void advanceScalesBySpeedAndSignsByDirection() {
        PlayheadOnlyReplay replay = playingReplay();

        replay.tick(1_000L);
        Assertions.assertThat(replay.playheadMs()).isEqualTo(1_000L);

        replay.setSpeedMultiplier(2.0D);
        replay.tick(500L);
        Assertions.assertThat(replay.playheadMs()).isEqualTo(2_000L);

        replay.reverse();
        Assertions.assertThat(replay.direction()).isEqualTo(PlaybackDirection.REVERSE);
        replay.tick(250L);
        Assertions.assertThat(replay.playheadMs()).isEqualTo(1_500L);
        Assertions.assertThat(replay.state()).isEqualTo(ReplayState.PLAYING);
    }

    @Test
    void playheadClampsToTheTimelineOnBothEnds() {
        PlayheadOnlyReplay replay = playingReplay();

        replay.tick(DURATION_MS * 3);
        Assertions.assertThat(replay.playheadMs()).isEqualTo(DURATION_MS);

        replay.reverse();
        replay.tick(DURATION_MS * 3);
        Assertions.assertThat(replay.playheadMs()).isZero();
    }

    @Test
    void reachingTheEndForwardFreezesTheReplay() {
        PlayheadOnlyReplay replay = playingReplay();

        replay.tick(DURATION_MS + 1_234L);

        Assertions.assertThat(replay.state()).isEqualTo(ReplayState.FINISHED);
        Assertions.assertThat(replay.playheadMs()).isEqualTo(DURATION_MS);
        Assertions.assertThat(replay.frozenAtEndCount).isEqualTo(1);

        // Frozen means frozen: further ticks move nothing and fire nothing.
        replay.tick(5_000L);
        Assertions.assertThat(replay.playheadMs()).isEqualTo(DURATION_MS);
        Assertions.assertThat(replay.state()).isEqualTo(ReplayState.FINISHED);
        Assertions.assertThat(replay.frozenAtEndCount).isEqualTo(1);

        // play() cannot thaw a frozen replay; only reverse() can.
        replay.play();
        Assertions.assertThat(replay.state()).isEqualTo(ReplayState.FINISHED);
    }

    @Test
    void reversingAFrozenReplaySetsItPlayingBackwards() {
        PlayheadOnlyReplay replay = playingReplay();
        replay.tick(DURATION_MS);
        Assertions.assertThat(replay.state()).isEqualTo(ReplayState.FINISHED);

        replay.reverse();

        Assertions.assertThat(replay.state()).isEqualTo(ReplayState.PLAYING);
        Assertions.assertThat(replay.direction()).isEqualTo(PlaybackDirection.REVERSE);

        replay.tick(1_000L);
        Assertions.assertThat(replay.playheadMs()).isEqualTo(DURATION_MS - 1_000L);
    }

    @Test
    void reachingZeroBackwardsPausesAtTheStart() {
        PlayheadOnlyReplay replay = playingReplay();
        replay.tick(2_000L);

        replay.reverse();
        replay.tick(5_000L);

        Assertions.assertThat(replay.playheadMs()).isZero();
        Assertions.assertThat(replay.state()).isEqualTo(ReplayState.PAUSED);

        // Paused at the start, not finished: play() resumes it - still backwards, still at zero.
        replay.play();
        Assertions.assertThat(replay.state()).isEqualTo(ReplayState.PLAYING);
        replay.tick(1_000L);
        Assertions.assertThat(replay.playheadMs()).isZero();
    }

    @Test
    void pauseHaltsThePlayheadWhereItIs() {
        PlayheadOnlyReplay replay = playingReplay();
        replay.tick(3_000L);

        replay.pause();
        Assertions.assertThat(replay.state()).isEqualTo(ReplayState.PAUSED);

        replay.tick(4_000L);
        Assertions.assertThat(replay.playheadMs()).isEqualTo(3_000L);

        replay.play();
        replay.tick(1_000L);
        Assertions.assertThat(replay.playheadMs()).isEqualTo(4_000L);
    }

    @Test
    void speedMultiplierClampsToTheConfiguredBounds() {
        PlayheadOnlyReplay replay = playingReplay();

        replay.setSpeedMultiplier(100.0D);
        Assertions.assertThat(replay.speedMultiplier()).isEqualTo(MAX_SPEED);

        replay.setSpeedMultiplier(0.01D);
        Assertions.assertThat(replay.speedMultiplier()).isEqualTo(MIN_SPEED);

        replay.setSpeedMultiplier(1.5D);
        Assertions.assertThat(replay.speedMultiplier()).isEqualTo(1.5D);

        // The clamped magnitude drives the advance.
        replay.setSpeedMultiplier(0.01D);
        replay.tick(1_000L);
        Assertions.assertThat(replay.playheadMs()).isEqualTo(250L);
    }
}
