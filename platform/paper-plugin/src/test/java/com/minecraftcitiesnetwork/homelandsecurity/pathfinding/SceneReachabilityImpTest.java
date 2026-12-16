package com.minecraftcitiesnetwork.homelandsecurity.pathfinding;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import org.bukkit.Location;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


/** The guards in front of the search: what is answered before any of the world is read. */
class SceneReachabilityImpTest {

    @Test
    @DisplayName("no candidates answers empty without touching the world or the plugin")
    void noCandidatesAnswersEmptyWithoutTouchingTheWorld() throws Exception {
        HomelandSecurity plugin = Plugins.mock();
        // A location with no world at all: anything that read one would fail here rather than
        // quietly answer, which is the point - a scene with nothing left to verify costs no tick.
        Location origin = new Location(null, 100, 64, 100);

        CompletableFuture<Set<Location>> answer =
                new SceneReachabilityImp(plugin, plugin::pathfindingConfig).filterReachable(origin, List.of());

        Assertions.assertThat(answer).isDone();
        Assertions.assertThat(answer.get(1, TimeUnit.SECONDS)).isEmpty();
        Mockito.verifyNoInteractions(plugin);
    }

    @Test
    @DisplayName("a check that could not be made fails rather than answering none")
    void aCheckThatCouldNotBeMadeFails() {
        HomelandSecurity plugin = Plugins.mock();
        Location worldless = new Location(null, 100, 64, 100);

        CompletableFuture<Set<Location>> answer = new SceneReachabilityImp(plugin, plugin::pathfindingConfig)
                .filterReachable(worldless, List.of(new Location(null, 101, 64, 101)));

        // Not an empty set. The caller hands over every clue the check could not reach, so 'we did
        // not find out' answered as 'none of them' would empty the scene into somebody's pocket.
        Assertions.assertThat(answer).isCompletedExceptionally();
        Assertions.assertThat(answer)
                .failsWithin(1, TimeUnit.SECONDS)
                .withThrowableThat()
                .withMessageContaining("was not checked");
    }
}
