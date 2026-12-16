package com.minecraftcitiesnetwork.homelandsecurity.minigame.clue;

import org.assertj.core.api.Assertions;

import org.bukkit.Location;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * The decision behind the clue-search safety net: which clues the search has to hand over because
 * nothing can walk to them.
 * <p>
 * Every case here is one a detective has actually met - a clean scene, a scene with one clue walled
 * off, a scene sealed off entirely - plus the one that matters most and is invisible in game: a
 * verification that did not answer must grant nothing at all, or the net becomes a new way for the
 * search to break.
 * <p>
 * Locations carry no world, which the equality and hash of {@link Location} both allow. A server is
 * not needed to decide any of this, and that is the point of the seam.
 */
class UnreachableCluesTest {

    private static final UUID FIRST_CLUE = UUID.fromString("1f0b5c2a-0001-4000-8000-000000000001");
    private static final UUID SECOND_CLUE = UUID.fromString("1f0b5c2a-0002-4000-8000-000000000002");
    private static final UUID THIRD_CLUE = UUID.fromString("1f0b5c2a-0003-4000-8000-000000000003");

    /** Three distinct blocks, far apart, so a transposed coordinate cannot read as a match. */
    private static final Location FIRST_SPOT = new Location(null, 118.0D, 71.0D, -240.0D);
    private static final Location SECOND_SPOT = new Location(null, 131.0D, 64.0D, -213.0D);
    private static final Location THIRD_SPOT = new Location(null, 97.0D, 82.0D, -259.0D);

    private static Map<UUID, Location> scene() {
        Map<UUID, Location> placements = new LinkedHashMap<>();
        placements.put(FIRST_CLUE, FIRST_SPOT);
        placements.put(SECOND_CLUE, SECOND_SPOT);
        placements.put(THIRD_CLUE, THIRD_SPOT);
        return placements;
    }

    @Test
    void grantsNothingWhenEveryClueCanBeWalkedTo() {
        Set<UUID> granted = UnreachableClues.unreachable(
                scene(), List.of(FIRST_SPOT, SECOND_SPOT, THIRD_SPOT));

        Assertions.assertThat(granted).isEmpty();
    }

    @Test
    void grantsExactlyTheCluesMissingFromTheAnswer() {
        Set<UUID> granted = UnreachableClues.unreachable(
                scene(), List.of(FIRST_SPOT, THIRD_SPOT));

        Assertions.assertThat(granted).containsExactly(SECOND_CLUE);
        Assertions.assertThat(granted).hasSize(1);
    }

    @Test
    void grantsEveryClueWhenNothingCanBeWalkedTo() {
        Set<UUID> granted = UnreachableClues.unreachable(scene(), List.of());

        Assertions.assertThat(granted).containsExactly(FIRST_CLUE, SECOND_CLUE, THIRD_CLUE);
    }

    @Test
    void grantsNothingWhenTheVerificationDidNotAnswer() {
        // A throw, a timeout or a refused pathfinder. Reading that as 'nothing is reachable' would
        // strip the whole scene and leave the detective holding every clue for a search they never
        // ran - the failure this net exists to prevent, caused by the net.
        Set<UUID> granted = UnreachableClues.unreachableWithoutAnswer();

        Assertions.assertThat(granted).isEmpty();
    }

    @Test
    void grantsNothingWhenTheCheckFailedAndSaysSo() {
        List<Throwable> reported = new ArrayList<>();
        CompletableFuture<Set<Location>> failed = CompletableFuture.failedFuture(new IllegalStateException("pathfinder down"));

        Supplier<Set<UUID>> grants = UnreachableClues.grantsFrom(scene(), failed, reported::add).join();

        Assertions.assertThat(grants.get()).isEmpty();
        Assertions.assertThat(reported).hasSize(1);
        Assertions.assertThat(reported.get(0)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void grantsNothingWhenTheCheckTimedOutAndSaysSo() {
        List<Throwable> reported = new ArrayList<>();
        CompletableFuture<Set<Location>> timedOut = new CompletableFuture<>();
        timedOut.completeExceptionally(new TimeoutException());

        Supplier<Set<UUID>> grants = UnreachableClues.grantsFrom(scene(), timedOut, reported::add).join();

        Assertions.assertThat(grants.get()).isEmpty();
        Assertions.assertThat(reported).hasSize(1);
        Assertions.assertThat(reported.get(0)).isInstanceOf(TimeoutException.class);
    }

    @Test
    void grantsNothingWhenTheCheckWasCancelledAndSaysNothing() {
        List<Throwable> reported = new ArrayList<>();
        CompletableFuture<Set<Location>> cancelled = new CompletableFuture<>();
        cancelled.cancel(false);

        Supplier<Set<UUID>> grants = UnreachableClues.grantsFrom(scene(), cancelled, reported::add).join();

        Assertions.assertThat(grants.get()).isEmpty();
        Assertions.assertThat(reported).isEmpty();
    }

    @Test
    void grantsWhatTheRealAnswerLeavesOut() {
        List<Throwable> reported = new ArrayList<>();
        CompletableFuture<Set<Location>> answered = CompletableFuture.completedFuture(Set.of(FIRST_SPOT, THIRD_SPOT));

        Supplier<Set<UUID>> grants = UnreachableClues.grantsFrom(scene(), answered, reported::add).join();

        Assertions.assertThat(grants.get()).containsExactly(SECOND_CLUE);
        Assertions.assertThat(reported).isEmpty();
    }

    @Test
    void readsTheSpotsOnlyWhenTheGrantsAreAskedFor() {
        // The spots' worlds are read on the main thread, after the run is known to be active.
        Map<UUID, Location> placements = new LinkedHashMap<>();
        CompletableFuture<Set<Location>> answered = CompletableFuture.completedFuture(Set.of());

        Supplier<Set<UUID>> grants = UnreachableClues.grantsFrom(placements, answered, failure -> { }).join();
        placements.put(FIRST_CLUE, FIRST_SPOT);

        Assertions.assertThat(grants.get()).containsExactly(FIRST_CLUE);
    }

    @Test
    void matchesOnTheBlockAloneSoARenormalisedAnswerStillCounts() {
        // The scene stamps the crime location's yaw and pitch onto every burial spot, and a verifier
        // is free to hand back block-aligned copies. Location equality compares both, so matching on
        // it would call a fully reachable scene unreachable and empty it into the detective's pocket.
        Location answered = new Location(null, 131.0D, 64.0D, -213.0D, 47.5f, -12.0f);
        Location offsetWithinTheSameBlock = new Location(null, 118.6D, 71.4D, -239.2D);

        Set<UUID> granted = UnreachableClues.unreachable(
                scene(), List.of(offsetWithinTheSameBlock, answered, THIRD_SPOT));

        Assertions.assertThat(granted).isEmpty();
    }

    @Test
    void grantsNothingWhenTheSceneBuriedEveryClue() {
        Set<UUID> owed = UnreachableClues.unplaced(
                List.of(FIRST_CLUE, SECOND_CLUE, THIRD_CLUE),
                List.of(),
                List.of(FIRST_CLUE, SECOND_CLUE, THIRD_CLUE));

        Assertions.assertThat(owed).isEmpty();
    }

    @Test
    void grantsEveryClueWhenTheSceneBuriedNone() {
        // The reported bug: a body in the air or sealed underwater leaves the flood fill with no
        // standable cell, so no clue is buried at all. The run still counts all three towards the
        // total, so without this the search can never be finished and the scene is simply empty.
        Set<UUID> owed = UnreachableClues.unplaced(
                List.of(FIRST_CLUE, SECOND_CLUE, THIRD_CLUE),
                List.of(),
                List.of());

        Assertions.assertThat(owed).containsExactly(FIRST_CLUE, SECOND_CLUE, THIRD_CLUE);
    }

    @Test
    void grantsOnlyTheCluesTheSceneRanOutOfGroundFor() {
        // The partial case, which is the common one: the terrain took two of them and nothing else.
        Set<UUID> owed = UnreachableClues.unplaced(
                List.of(FIRST_CLUE, SECOND_CLUE, THIRD_CLUE),
                List.of(),
                List.of(FIRST_CLUE, THIRD_CLUE));

        Assertions.assertThat(owed).containsExactly(SECOND_CLUE);
    }

    @Test
    void neverGrantsAClueTheDetectiveAlreadyHas() {
        // An unplaced clue can still be collected: the corpse examination and admin tools both award
        // clues without a burial spot. Handing it over again would put a second copy in the inventory
        // and count the same find twice.
        Set<UUID> owed = UnreachableClues.unplaced(
                List.of(FIRST_CLUE, SECOND_CLUE, THIRD_CLUE),
                List.of(SECOND_CLUE),
                List.of(FIRST_CLUE));

        Assertions.assertThat(owed).containsExactly(THIRD_CLUE);
    }

    @Test
    void keepsTrackingOrderSoTheHandoverReadsInTheOrderTheSearchAsksForThem() {
        Set<UUID> owed = UnreachableClues.unplaced(
                List.of(THIRD_CLUE, FIRST_CLUE, SECOND_CLUE),
                List.of(),
                List.of());

        Assertions.assertThat(owed).containsExactly(THIRD_CLUE, FIRST_CLUE, SECOND_CLUE);
    }

    @Test
    void grantsNothingWhenTheCaseHasNoCluesAtAll() {
        Assertions.assertThat(UnreachableClues.unplaced(List.of(), List.of(), List.of())).isEmpty();
    }
}
