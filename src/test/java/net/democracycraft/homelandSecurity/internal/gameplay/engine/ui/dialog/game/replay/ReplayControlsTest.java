package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.replay;

import net.democracycraft.homelandSecurity.api.gameplay.replay.ReplayState;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReplayControlsTest {

    @Test
    void aPlayingReplayOffersPause() {
        assertThat(ReplayControls.playback(ReplayState.PLAYING)).isEqualTo(ReplayControls.Playback.PAUSE);
    }

    @Test
    void aPausedReplayOffersResume() {
        assertThat(ReplayControls.playback(ReplayState.PAUSED)).isEqualTo(ReplayControls.Playback.RESUME);
    }

    @Test
    void noOtherStateOffersEither() {
        assertThat(ReplayControls.playback(ReplayState.PREPARING)).isNull();
        assertThat(ReplayControls.playback(ReplayState.FINISHED)).isNull();
        assertThat(ReplayControls.playback(ReplayState.STOPPED)).isNull();
        assertThat(ReplayControls.playback(null)).isNull();
    }

    @Test
    void onTheRideTheCameraOffersFreecam() {
        assertThat(ReplayControls.camera(false, false)).isEqualTo(ReplayControls.Camera.FREECAM);
    }

    @Test
    void flyingFreeTheCameraOffersLock() {
        assertThat(ReplayControls.camera(true, false)).isEqualTo(ReplayControls.Camera.LOCK);
    }

    @Test
    void watchingThroughAParticipantTheCameraOffersLock() {
        assertThat(ReplayControls.camera(false, true)).isEqualTo(ReplayControls.Camera.LOCK);
    }
}
