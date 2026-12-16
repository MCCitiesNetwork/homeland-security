package com.minecraftcitiesnetwork.homelandsecurity.profile;

import com.minecraftcitiesnetwork.homelandsecurity.api.profile.ProfileService;
import com.minecraftcitiesnetwork.homelandsecurity.util.Delays;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


class NameLookupsTest {

    private static final UUID STEVE = UUID.fromString("0f3a1c2e-0000-4000-8000-000000000001");
    private static final UUID ALEX = UUID.fromString("0f3a1c2e-0000-4000-8000-000000000002");
    private static final UUID GONE = UUID.fromString("0f3a1c2e-0000-4000-8000-000000000003");
    private static final UUID BROKEN = UUID.fromString("0f3a1c2e-0000-4000-8000-000000000004");

    /** The database's wait, standing in: a delay that runs out after it has passed. */
    static final Delays DELAYS = delay -> CompletableFuture.runAsync(() -> { },
            CompletableFuture.delayedExecutor(delay.toMillis(), TimeUnit.MILLISECONDS));

    @Test
    void namesEveryKeyThatResolvesAndLeavesOutTheRest() {
        Map<UUID, String> names = NameLookups.<UUID>all(List.of(STEVE, ALEX, GONE, BROKEN, STEVE), id -> {
            if (id.equals(STEVE)) {
                return CompletableFuture.completedFuture(Optional.of("Steve"));
            }
            if (id.equals(ALEX)) {
                return CompletableFuture.supplyAsync(() -> Optional.of("Alex"));
            }
            if (id.equals(GONE)) {
                return CompletableFuture.completedFuture(Optional.empty());
            }
            return CompletableFuture.failedFuture(new IllegalStateException("profile service down"));
        }, DELAYS).join();

        Assertions.assertThat(names).containsExactlyInAnyOrderEntriesOf(Map.of(STEVE, "Steve", ALEX, "Alex"));
    }

    @Test
    void onlyNobodyByThatIdIsAMissAndAFailureOrALateAnswerIsNeither() {
        NameLookups.Found<UUID> found = NameLookups.<UUID>lookUp(List.of(STEVE, GONE, BROKEN, ALEX), id -> {
            if (id.equals(STEVE)) {
                return CompletableFuture.completedFuture(Optional.of("Steve"));
            }
            if (id.equals(GONE)) {
                return CompletableFuture.completedFuture(Optional.empty());
            }
            if (id.equals(BROKEN)) {
                return CompletableFuture.failedFuture(new IllegalStateException("name service unreachable"));
            }
            return new CompletableFuture<>(); // never answers
        }, Duration.ofMillis(50), DELAYS).join();

        Assertions.assertThat(found.names()).containsExactlyEntriesOf(Map.of(STEVE, "Steve"));
        Assertions.assertThat(found.missing()).containsExactly(GONE);
        Assertions.assertThat(found.keptAs("Unknown")).containsExactlyInAnyOrderEntriesOf(Map.of(STEVE, "Steve", GONE, "Unknown"));
    }

    @Test
    void aLookupThatThrowsIsLeftOutAndTheRestStillResolve() {
        Map<UUID, String> names = NameLookups.<UUID>all(List.of(STEVE, BROKEN), id -> {
            if (id.equals(BROKEN)) {
                throw new IllegalStateException("bug");
            }
            return CompletableFuture.completedFuture(Optional.of("Steve"));
        }, DELAYS).join();

        Assertions.assertThat(names).containsExactlyEntriesOf(Map.of(STEVE, "Steve"));
    }

    @Test
    void noKeysIsAnEmptyMapAtOnce() {
        CompletableFuture<Map<String, String>> names = NameLookups.all(List.<String>of(),
                _ -> CompletableFuture.completedFuture(Optional.of("never")), DELAYS);

        Assertions.assertThat(names).isCompletedWithValue(Map.of());
    }

    @Test
    void theLookupNeverRunsOnTheCallersThread() {
        Thread caller = Thread.currentThread();
        List<Thread> ranOn = new CopyOnWriteArrayList<>();

        Map<UUID, String> names = NameLookups.<UUID>all(List.of(STEVE, ALEX), id -> {
            ranOn.add(Thread.currentThread());
            return CompletableFuture.completedFuture(Optional.of(id.equals(STEVE) ? "Steve" : "Alex"));
        }, DELAYS).join();

        Assertions.assertThat(names).containsExactlyInAnyOrderEntriesOf(Map.of(STEVE, "Steve", ALEX, "Alex"));
        Assertions.assertThat(ranOn).hasSize(2).doesNotContain(caller);
    }

    @Test
    void actorsNamesTheUuidIdentifiersByTheIdentifierAndLeavesTextAsItIs() {
        ProfileService profiles = Mockito.mock(ProfileService.class);
        Mockito.when(profiles.getName(STEVE)).thenReturn(CompletableFuture.completedFuture(Optional.of("Steve")));
        Mockito.when(profiles.getName(GONE)).thenReturn(CompletableFuture.completedFuture(Optional.empty()));

        Map<String, String> names = NameLookups.actors(profiles, DELAYS,
                Arrays.asList(STEVE.toString(), "CONSOLE", GONE.toString(), STEVE.toString())).join();

        Assertions.assertThat(names).containsExactlyEntriesOf(Map.of(STEVE.toString(), "Steve"));
        Mockito.verify(profiles).getName(STEVE);
    }

    @Test
    void uuidReadsOnlyAUuid() {
        Assertions.assertThat(NameLookups.uuid(STEVE.toString())).contains(STEVE);
        Assertions.assertThat(NameLookups.uuid("CONSOLE")).isEmpty();
        Assertions.assertThat(NameLookups.uuid("")).isEmpty();
    }
}
