package com.minecraftcitiesnetwork.homelandsecurity.replay;

import com.minecraftcitiesnetwork.homelandsecurity.api.replay.ReplayState;
import org.junit.jupiter.api.Test;
import org.assertj.core.api.Assertions;


class ReplayControlsTest {

    @Test
    void aPlayingReplayOffersPause() {
        Assertions.assertThat(ReplayControls.playback(ReplayState.PLAYING)).contains(ReplayControls.Playback.PAUSE);
    }

    @Test
    void aPausedReplayOffersResume() {
        Assertions.assertThat(ReplayControls.playback(ReplayState.PAUSED)).contains(ReplayControls.Playback.RESUME);
    }

    @Test
    void noOtherStateOffersEither() {
        Assertions.assertThat(ReplayControls.playback(ReplayState.PREPARING)).isEmpty();
        Assertions.assertThat(ReplayControls.playback(ReplayState.FINISHED)).isEmpty();
        Assertions.assertThat(ReplayControls.playback(ReplayState.STOPPED)).isEmpty();
    }

    @Test
    void onTheRideTheCameraOffersFreecam() {
        Assertions.assertThat(ReplayControls.camera(false, false)).isEqualTo(ReplayControls.Camera.FREECAM);
    }

    @Test
    void flyingFreeTheCameraOffersLock() {
        Assertions.assertThat(ReplayControls.camera(true, false)).isEqualTo(ReplayControls.Camera.LOCK);
    }

    @Test
    void watchingThroughAParticipantTheCameraOffersLock() {
        Assertions.assertThat(ReplayControls.camera(false, true)).isEqualTo(ReplayControls.Camera.LOCK);
    }
}
