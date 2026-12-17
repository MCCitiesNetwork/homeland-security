package com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelRegistry;
import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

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
    @DisplayName("a hit says why it is no crime, and a duel wins over consent")
    void judgeNamesTheReason() {
        Location inAWorld = new Location(Mockito.mock(World.class), 0, 64, 0);
        CrimeScope consent = new CrimeScope(_ -> true, Players.BOB::equals, (_, _) -> false, _ -> true);
        CrimeScope duelAndConsent = new CrimeScope(_ -> true, Players.BOB::equals, (_, _) -> true, _ -> true);
        CrimeScope otherWorld = new CrimeScope(_ -> false, _ -> false, (_, _) -> false, _ -> true);
        CrimeScope region = new CrimeScope(_ -> true, _ -> false, (_, _) -> false, _ -> false);
        CrimeScope crime = new CrimeScope(_ -> true, _ -> false, (_, _) -> false, _ -> true);

        Assertions.assertThat(consent.judge(Players.BOB, Players.BOB, Players.ALICE, inAWorld)).isEqualTo(Lawfulness.CONSENT);
        Assertions.assertThat(duelAndConsent.judge(Players.BOB, Players.BOB, Players.ALICE, inAWorld)).isEqualTo(Lawfulness.DUEL);
        Assertions.assertThat(otherWorld.judge(Players.BOB, Players.BOB, Players.ALICE, inAWorld)).isEqualTo(Lawfulness.PLACE);
        Assertions.assertThat(region.judge(Players.BOB, Players.BOB, Players.ALICE, inAWorld)).isEqualTo(Lawfulness.PLACE);
        Assertions.assertThat(crime.judge(Players.BOB, Players.BOB, Players.ALICE, inAWorld)).isEqualTo(Lawfulness.CRIME);
        Assertions.assertThat(crime.isCrime(Players.BOB, Players.BOB, Players.ALICE, inAWorld)).isTrue();
        Assertions.assertThat(consent.isCrime(Players.BOB, Players.BOB, Players.ALICE, inAWorld)).isFalse();
    }

    @Test
    @DisplayName("a hit on somebody who consented, where the region makes no case, is the place's")
    void aPlaceThatMakesNoCaseWinsOverConsent() {
        Location inAWorld = new Location(Mockito.mock(World.class), 0, 64, 0);
        CrimeScope consentInANoCaseRegion = new CrimeScope(_ -> true, Players.BOB::equals, (_, _) -> false, _ -> false);

        Assertions.assertThat(consentInANoCaseRegion.judge(Players.BOB, Players.BOB, Players.ALICE, inAWorld))
                .as("the fight notices are silent only for the place, and nothing there is a crime to promise about")
                .isEqualTo(Lawfulness.PLACE);
    }

    @Test
    @DisplayName("once a duel ends, killing is judged by the place and consent alone")
    void onceTheDuelEnds() {
        Location inAWorld = new Location(Mockito.mock(World.class), 0, 64, 0);
        CrimeScope duelAndConsent = new CrimeScope(_ -> true, Players.BOB::equals, (_, _) -> true, _ -> true);
        CrimeScope duelInANoCaseRegion = new CrimeScope(_ -> true, _ -> false, (_, _) -> true, _ -> false);
        CrimeScope duelOnly = new CrimeScope(_ -> true, _ -> false, (_, _) -> true, _ -> true);

        Assertions.assertThat(duelAndConsent.judgeOnceTheDuelEnds(Players.BOB, inAWorld)).isEqualTo(Lawfulness.CONSENT);
        Assertions.assertThat(duelInANoCaseRegion.judgeOnceTheDuelEnds(Players.BOB, inAWorld)).isEqualTo(Lawfulness.PLACE);
        Assertions.assertThat(duelOnly.judgeOnceTheDuelEnds(Players.BOB, inAWorld)).isEqualTo(Lawfulness.CRIME);
    }

    @Test
    void anOrdinaryKillingIsACrime() {
        Assertions.assertThat(scope(Set.of(), new DuelRegistry(), true).isCrime(Players.ALICE, Players.BOB, SOMEWHERE)).isTrue();
    }

    @Test
    void killingSomebodyWhoConsentedIsNot() {
        Assertions.assertThat(scope(Set.of(Players.ALICE), new DuelRegistry(), true).isCrime(Players.ALICE, Players.BOB, SOMEWHERE)).isFalse();
    }

    @Test
    @DisplayName("a duel covers its two players and nobody else")
    void aDuelCoversOnlyItsTwoPlayers() {
        CrimeScope scope = scope(Set.of(), duelBetween(Players.ALICE, Players.BOB), true);

        Assertions.assertThat(scope.isCrime(Players.ALICE, Players.BOB, SOMEWHERE)).isFalse();
        Assertions.assertThat(scope.isCrime(Players.BOB, Players.ALICE, SOMEWHERE)).isFalse();
        Assertions.assertThat(scope.isCrime(Players.ALICE, Players.CARL, SOMEWHERE)).isTrue();
    }

    @Test
    void aDeathWithNoPlayerKillerIsNeverCoveredByADuel() {
        Assertions.assertThat(scope(Set.of(), duelBetween(Players.ALICE, Players.BOB), true).isCrimeWithNoKiller(Players.ALICE, SOMEWHERE)).isTrue();
    }

    @Test
    @DisplayName("a death no player answers for is still no crime where the victim consented, or where a region switches cases off")
    void aDeathWithNoPlayerKillerKeepsTheOtherExemptions() {
        Assertions.assertThat(scope(Set.of(Players.ALICE), new DuelRegistry(), true).isCrimeWithNoKiller(Players.ALICE, SOMEWHERE)).isFalse();
        Assertions.assertThat(scope(Set.of(), new DuelRegistry(), false).isCrimeWithNoKiller(Players.ALICE, SOMEWHERE)).isFalse();

        AtomicInteger regionQueries = new AtomicInteger();
        CrimeScope consented = new CrimeScope(_ -> true, Players.ALICE::equals, (_, _) -> false, _ -> {
            regionQueries.incrementAndGet();
            return true;
        });
        consented.isCrimeWithNoKiller(Players.ALICE, SOMEWHERE);
        Assertions.assertThat(regionQueries).as("the region is still asked last").hasValue(0);
    }

    @Test
    void aRegionWithCasesSwitchedOffIsNot() {
        Assertions.assertThat(scope(Set.of(), new DuelRegistry(), false).isCrime(Players.ALICE, Players.BOB, SOMEWHERE)).isFalse();
    }

    @Test
    @DisplayName("a duel covers the wolf a duellist brought: killing it is part of the duel, and its owner's consent is not asked")
    void aDuelCoversADuellistsPet() {
        UUID wolf = UUID.fromString("0d09f00d-0000-4000-8000-00000000d09f");
        DuelRegistry duels = duelBetween(Players.ALICE, Players.BOB);

        Assertions.assertThat(scope(Set.of(), duels, true).isCrime(wolf, Players.BOB, Players.ALICE, SOMEWHERE))
                .as("ALICE kills the wolf of the player she is duelling")
                .isFalse();
        Assertions.assertThat(scope(Set.of(), new DuelRegistry(), true).isCrime(wolf, Players.BOB, Players.ALICE, SOMEWHERE))
                .as("no duel, and a pet's killing is a crime")
                .isTrue();
        Assertions.assertThat(scope(Set.of(Players.BOB), new DuelRegistry(), true).isCrime(wolf, Players.BOB, Players.ALICE, SOMEWHERE))
                .as("BOB consented to being killed himself, not to his wolf being killed")
                .isTrue();
    }

    @Test
    @DisplayName("the region is not queried when an earlier exemption already answers")
    void theRegionIsAskedLast() {
        AtomicInteger regionQueries = new AtomicInteger();
        CrimeScope scope = new CrimeScope(
                _ -> true,
                Players.ALICE::equals,
                (_, _) -> false,
                _ -> {
                    regionQueries.incrementAndGet();
                    return true;
                });

        scope.isCrime(Players.ALICE, Players.BOB, SOMEWHERE);

        Assertions.assertThat(regionQueries).hasValue(0);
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
