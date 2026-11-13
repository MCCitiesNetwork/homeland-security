package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.replay;

import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Which of a pair of replay controls the settings screen shows. Each pair is one button whose
 * label says what it will do.
 */
final class ReplayControls {

    private ReplayControls() {
    }

    /** What the Pause/Resume button does. */
    enum Playback {
        /** {@code pause()}, as {@code /hs replay pause} calls it. */
        PAUSE,
        /** {@code play()}, as {@code /hs replay resume} calls it. */
        RESUME
    }

    /** What the Camera button does. */
    enum Camera {
        /** {@code freecam()}, as {@code /hs replay freecam} calls it. */
        FREECAM,
        /** {@code lockToPath()}, as {@code /hs replay lockcam} calls it. */
        LOCK
    }

    /**
     * Pause while the replay plays and Resume while it is paused. Null in any other state:
     * {@code pause()} only stops a playing replay and {@code play()} only starts a paused one.
     */
    static @Nullable Playback playback(@Nullable ReplayState state) {
        if (state == ReplayState.PLAYING) {
            return Playback.PAUSE;
        }
        if (state == ReplayState.PAUSED) {
            return Playback.RESUME;
        }
        return null;
    }

    /** Lock while flying free or watching through a participant, and Freecam while on the ride. */
    static @NotNull Camera camera(boolean freecam, boolean spectating) {
        return freecam || spectating ? Camera.LOCK : Camera.FREECAM;
    }
}
