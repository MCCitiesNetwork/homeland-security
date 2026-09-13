package net.democracycraft.homelandSecurity.internal.gameplay.investigation;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static org.assertj.core.api.Assertions.assertThat;

import net.democracycraft.homelandSecurity.internal.gameplay.duel.DuelRegistry;
import org.bukkit.Location;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Whether a killing is a crime decides whether a death opens a case, whether the kill limit blocks a
 * hit and whether bystanders are told they may step in, so every exemption has to answer the same
 * way for all three.
 */
class CrimeScopeTest {

    /** No world: a Location needs no server without one, and the world rule is skipped for it. */
    private static final Location SOMEWHERE = new Location(null, 12.5, 64, -30.25);

    @Test
    void anOrdinaryKillingIsACrime() {
        assertThat(scope(Set.of(), new DuelRegistry(), true).isCrime(ALICE, BOB, SOMEWHERE)).isTrue();
    }

    @Test
    void killingSomebodyWhoConsentedIsNot() {
        assertThat(scope(Set.of(ALICE), new DuelRegistry(), true).isCrime(ALICE, BOB, SOMEWHERE)).isFalse();
    }

    @Test
    @DisplayName("a duel covers its two players and nobody else")
    void aDuelCoversOnlyItsTwoPlayers() {
        CrimeScope scope = scope(Set.of(), duelBetween(ALICE, BOB), true);

        assertThat(scope.isCrime(ALICE, BOB, SOMEWHERE)).isFalse();
        assertThat(scope.isCrime(BOB, ALICE, SOMEWHERE)).isFalse();
        assertThat(scope.isCrime(ALICE, CARL, SOMEWHERE)).isTrue();
    }

    @Test
    void aDeathWithNoPlayerKillerIsNeverCoveredByADuel() {
        assertThat(scope(Set.of(), duelBetween(ALICE, BOB), true).isCrime(ALICE, null, SOMEWHERE)).isTrue();
    }

    @Test
    void aRegionWithCasesSwitchedOffIsNot() {
        assertThat(scope(Set.of(), new DuelRegistry(), false).isCrime(ALICE, BOB, SOMEWHERE)).isFalse();
    }

    @Test
    @DisplayName("the region is not queried when an earlier exemption already answers")
    void theRegionIsAskedLast() {
        AtomicInteger regionQueries = new AtomicInteger();
        CrimeScope scope = new CrimeScope(
                _ -> true,
                ALICE::equals,
                (_, _) -> false,
                _ -> {
                    regionQueries.incrementAndGet();
                    return true;
                });

        scope.isCrime(ALICE, BOB, SOMEWHERE);

        assertThat(regionQueries).hasValue(0);
    }

    private static CrimeScope scope(Set<UUID> consented, DuelRegistry duels, boolean regionOpensCases) {
        return new CrimeScope(_ -> true, consented::contains, duels::areDuelling, _ -> regionOpensCases);
    }

    /** A real duel, accepted and far from over, so the scope is asked the rule production uses. */
    private static DuelRegistry duelBetween(UUID challenger, UUID challenged) {
        DuelRegistry duels = new DuelRegistry();
        duels.challenge(challenger, challenged, Long.MAX_VALUE);
        duels.accept(challenged, challenger, 0L, Long.MAX_VALUE);
        return duels;
    }
}
