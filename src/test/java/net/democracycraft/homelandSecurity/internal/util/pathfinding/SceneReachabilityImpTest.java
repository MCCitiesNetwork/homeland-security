package net.democracycraft.homelandSecurity.internal.util.pathfinding;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import org.bukkit.Location;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/** The guards in front of the search: what is answered before any of the world is read. */
class SceneReachabilityImpTest {

    @Test
    @DisplayName("no candidates answers empty without touching the world or the plugin")
    void noCandidatesAnswersEmptyWithoutTouchingTheWorld() throws Exception {
        HomelandSecurity plugin = mock(HomelandSecurity.class);
        // A location with no world at all: anything that read one would fail here rather than
        // quietly answer, which is the point - a scene with nothing left to verify costs no tick.
        Location origin = new Location(null, 100, 64, 100);

        CompletableFuture<Set<Location>> answer =
                new SceneReachabilityImp(plugin).filterReachable(origin, List.of());

        assertThat(answer).isDone();
        assertThat(answer.get(1, TimeUnit.SECONDS)).isEmpty();
        verifyNoInteractions(plugin);
    }

    @Test
    @DisplayName("a check that could not be made fails rather than answering none")
    void aCheckThatCouldNotBeMadeFails() {
        HomelandSecurity plugin = mock(HomelandSecurity.class);
        Location worldless = new Location(null, 100, 64, 100);

        CompletableFuture<Set<Location>> answer = new SceneReachabilityImp(plugin)
                .filterReachable(worldless, List.of(new Location(null, 101, 64, 101)));

        // Not an empty set. The caller hands over every clue the check could not reach, so 'we did
        // not find out' answered as 'none of them' would empty the scene into somebody's pocket.
        assertThat(answer).isCompletedExceptionally();
        assertThat(answer)
                .failsWithin(1, TimeUnit.SECONDS)
                .withThrowableThat()
                .withMessageContaining("was not checked");
    }
}
