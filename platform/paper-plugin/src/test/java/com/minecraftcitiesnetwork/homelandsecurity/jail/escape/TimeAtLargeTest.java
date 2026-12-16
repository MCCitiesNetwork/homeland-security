package com.minecraftcitiesnetwork.homelandsecurity.jail.escape;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.assertj.core.api.Assertions;


/**
 * What an escape costs: a minute in jail for each minute spent outside custody, counted while the
 * fugitive is online.
 */
class TimeAtLargeTest {

    private static final long MINUTE = 60_000L;

    private final AtomicLong now = new AtomicLong(1_700_000_000_000L);
    private final TimeAtLarge timeAtLarge = new TimeAtLarge(now::get);
    private final UUID fugitive = UUID.fromString("6b1c3f0e-2a4d-4e8b-9c7a-1f2e3d4c5b6a");

    @Test
    void countsTheTimeSinceTheEscape() {
        timeAtLarge.start(fugitive, 0L);
        now.addAndGet(7 * MINUTE);

        Assertions.assertThat(timeAtLarge.current(fugitive)).hasValue(7 * MINUTE);
    }

    @Test
    void theStretchSinceTheLastCheckpointIsNotLost() {
        timeAtLarge.start(fugitive, 0L);
        now.addAndGet(3 * MINUTE);
        timeAtLarge.checkpoint(fugitive);
        now.addAndGet(4 * MINUTE);

        // Caught four minutes after the last save: those four minutes still count.
        Assertions.assertThat(timeAtLarge.stop(fugitive)).hasValue(7 * MINUTE);
    }

    @Test
    void timeLoggedOffDoesNotCount() {
        timeAtLarge.start(fugitive, 0L);
        now.addAndGet(5 * MINUTE);
        long savedAtLogout = timeAtLarge.stop(fugitive).orElseThrow();

        now.addAndGet(3 * 24 * 60 * MINUTE); // three days away

        timeAtLarge.start(fugitive, savedAtLogout);
        now.addAndGet(2 * MINUTE);

        Assertions.assertThat(timeAtLarge.current(fugitive)).hasValue(7 * MINUTE);
    }

    @Test
    void aSecondStartDoesNotResetTheCount() {
        timeAtLarge.start(fugitive, 0L);
        now.addAndGet(6 * MINUTE);

        timeAtLarge.start(fugitive, 0L);

        Assertions.assertThat(timeAtLarge.current(fugitive)).hasValue(6 * MINUTE);
    }

    @Test
    void nobodyIsCountedWhoWasNeverStarted() {
        Assertions.assertThat(timeAtLarge.current(fugitive)).isEmpty();
        Assertions.assertThat(timeAtLarge.checkpoint(fugitive)).isEmpty();
        Assertions.assertThat(timeAtLarge.stop(fugitive)).isEmpty();
    }

    @Test
    void aStoppedCountIsGone() {
        timeAtLarge.start(fugitive, 0L);
        now.addAndGet(MINUTE);
        timeAtLarge.stop(fugitive);

        Assertions.assertThat(timeAtLarge.current(fugitive)).isEmpty();
    }
}
