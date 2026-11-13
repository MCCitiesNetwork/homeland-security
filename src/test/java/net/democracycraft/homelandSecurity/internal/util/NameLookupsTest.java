package net.democracycraft.homelandSecurity.internal.util;

import net.democracycraft.homelandSecurity.api.service.ProfileService;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
                return CompletableFuture.completedFuture("Steve");
            }
            if (id.equals(ALEX)) {
                return CompletableFuture.supplyAsync(() -> "Alex");
            }
            if (id.equals(GONE)) {
                return CompletableFuture.completedFuture(null);
            }
            return CompletableFuture.failedFuture(new IllegalStateException("profile service down"));
        }, DELAYS).join();

        assertThat(names).containsExactlyInAnyOrderEntriesOf(Map.of(STEVE, "Steve", ALEX, "Alex"));
    }

    @Test
    void onlyNobodyByThatIdIsAMissAndAFailureOrALateAnswerIsNeither() {
        NameLookups.Found<UUID> found = NameLookups.<UUID>lookUp(List.of(STEVE, GONE, BROKEN, ALEX), id -> {
            if (id.equals(STEVE)) {
                return CompletableFuture.completedFuture("Steve");
            }
            if (id.equals(GONE)) {
                return CompletableFuture.completedFuture(null);
            }
            if (id.equals(BROKEN)) {
                return CompletableFuture.failedFuture(new IllegalStateException("name service unreachable"));
            }
            return new CompletableFuture<>(); // never answers
        }, Duration.ofMillis(50), DELAYS).join();

        assertThat(found.names()).containsExactlyEntriesOf(Map.of(STEVE, "Steve"));
        assertThat(found.missing()).containsExactly(GONE);
        assertThat(found.keptAs("Unknown")).containsExactlyInAnyOrderEntriesOf(Map.of(STEVE, "Steve", GONE, "Unknown"));
    }

    @Test
    void aLookupThatThrowsIsLeftOutAndTheRestStillResolve() {
        Map<UUID, String> names = NameLookups.<UUID>all(List.of(STEVE, BROKEN), id -> {
            if (id.equals(BROKEN)) {
                throw new IllegalStateException("bug");
            }
            return CompletableFuture.completedFuture("Steve");
        }, DELAYS).join();

        assertThat(names).containsExactlyEntriesOf(Map.of(STEVE, "Steve"));
    }

    @Test
    void noKeysIsAnEmptyMapAtOnce() {
        CompletableFuture<Map<String, String>> names = NameLookups.all(List.<String>of(),
                _ -> CompletableFuture.completedFuture("never"), DELAYS);

        assertThat(names).isCompletedWithValue(Map.of());
    }

    @Test
    void theLookupNeverRunsOnTheCallersThread() {
        Thread caller = Thread.currentThread();
        List<Thread> ranOn = new CopyOnWriteArrayList<>();

        Map<UUID, String> names = NameLookups.<UUID>all(List.of(STEVE, ALEX), id -> {
            ranOn.add(Thread.currentThread());
            return CompletableFuture.completedFuture(id.equals(STEVE) ? "Steve" : "Alex");
        }, DELAYS).join();

        assertThat(names).containsExactlyInAnyOrderEntriesOf(Map.of(STEVE, "Steve", ALEX, "Alex"));
        assertThat(ranOn).hasSize(2).doesNotContain(caller);
    }

    @Test
    void actorsNamesTheUuidIdentifiersByTheIdentifierAndLeavesTextAsItIs() {
        ProfileService profiles = mock(ProfileService.class);
        when(profiles.getName(STEVE)).thenReturn(CompletableFuture.completedFuture("Steve"));
        when(profiles.getName(GONE)).thenReturn(CompletableFuture.completedFuture(null));

        Map<String, String> names = NameLookups.actors(profiles, DELAYS,
                Arrays.asList(STEVE.toString(), "CONSOLE", GONE.toString(), null, STEVE.toString())).join();

        assertThat(names).containsExactlyEntriesOf(Map.of(STEVE.toString(), "Steve"));
        verify(profiles).getName(STEVE);
    }

    @Test
    void uuidReadsOnlyAUuid() {
        assertThat(NameLookups.uuid(STEVE.toString())).contains(STEVE);
        assertThat(NameLookups.uuid("CONSOLE")).isEmpty();
        assertThat(NameLookups.uuid("")).isEmpty();
        assertThat(NameLookups.uuid(null)).isEmpty();
    }
}
