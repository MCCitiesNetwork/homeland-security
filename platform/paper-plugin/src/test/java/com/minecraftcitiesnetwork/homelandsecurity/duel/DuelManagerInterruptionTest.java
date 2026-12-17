package com.minecraftcitiesnetwork.homelandsecurity.duel;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.minecraftcitiesnetwork.homelandsecurity.text.ActionBarAlert;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;


/**
 * A duel ends when somebody outside it gets involved. Two players could otherwise agree to kill a
 * third, have one of them duel the victim, and leave that one covered while the other helped.
 */
class DuelManagerInterruptionTest {

    /** Names are looked up through the server, and a test has none: every name reads as unknown. */
    private final MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class);

    private final List<Event> published = new ArrayList<>();
    private final AtomicLong clock = new AtomicLong(1_000_000L);

    private boolean endWhenInterrupted = true;
    private double graceSeconds = 2.0D;
    private int graceHits = 1;

    private final DuelManager duels = new DuelManager(
            Mockito.mock(Server.class),
            () -> new DuelSettings(60, 300, 10, true, endWhenInterrupted, graceSeconds, graceHits, true),
            clock::get, published::add, ActionBarAlert.NONE);

    @BeforeEach
    void nobodyHasAName() {
        bukkit.when(() -> Bukkit.createProfile(ArgumentMatchers.any(UUID.class))).thenReturn(Mockito.mock(PlayerProfile.class));
        bukkit.when(() -> Bukkit.getOfflinePlayer(ArgumentMatchers.any(UUID.class))).thenReturn(Mockito.mock(OfflinePlayer.class));
    }

    @AfterEach
    void releaseTheServer() {
        bukkit.close();
    }

    @Test
    @DisplayName("a third player hits a duellist: the duel ends, and the event names the third player")
    void anOutsiderHitsADuellist() {
        duelBetween(Players.ALICE, Players.BOB);

        duels.judged(Players.CARL, Players.BOB, false);

        Assertions.assertThat(duels.areDuelling(Players.ALICE, Players.BOB)).isFalse();
        Assertions.assertThat(endings()).singleElement().satisfies(ended -> {
            Assertions.assertThat(ended.cause()).isEqualTo(DuelEndedEvent.Cause.INTERRUPTED);
            Assertions.assertThat(ended.endedBy()).contains(Players.CARL);
        });
    }

    @Test
    @DisplayName("a duellist hits a third player: the duel ends, and the event names the duellist")
    void aDuellistHitsAnOutsider() {
        duelBetween(Players.ALICE, Players.BOB);

        duels.judged(Players.ALICE, Players.CARL, false);

        Assertions.assertThat(duels.areDuelling(Players.ALICE, Players.BOB)).isFalse();
        Assertions.assertThat(endings()).singleElement()
                .satisfies(ended -> Assertions.assertThat(ended.endedBy()).contains(Players.ALICE));
    }

    @Test
    @DisplayName("a hit between the two duellists ends nothing")
    void theDuelItself() {
        duelBetween(Players.ALICE, Players.BOB);

        duels.judged(Players.ALICE, Players.BOB, true);

        Assertions.assertThat(duels.areDuelling(Players.ALICE, Players.BOB)).isTrue();
        Assertions.assertThat(endings()).isEmpty();
    }

    @Test
    @DisplayName("a lawful hit from outside - on a duellist who consented - ends nothing")
    void aLawfulHitFromOutside() {
        duelBetween(Players.ALICE, Players.BOB);

        duels.judged(Players.CARL, Players.BOB, true);

        Assertions.assertThat(duels.areDuelling(Players.ALICE, Players.BOB)).isTrue();
    }

    @Test
    @DisplayName("a fight between two other players ends nobody's duel")
    void somebodyElsesFight() {
        duelBetween(Players.ALICE, Players.BOB);

        duels.judged(Players.CARL, Players.DANA, false);

        Assertions.assertThat(duels.areDuelling(Players.ALICE, Players.BOB)).isTrue();
    }

    @Test
    @DisplayName("a duellist of one duel hits a duellist of another: both duels end")
    void twoDuelsCollide() {
        duelBetween(Players.ALICE, Players.BOB);
        duelBetween(Players.CARL, Players.DANA);

        duels.judged(Players.ALICE, Players.CARL, false);

        Assertions.assertThat(duels.areDuelling(Players.ALICE, Players.BOB)).isFalse();
        Assertions.assertThat(duels.areDuelling(Players.CARL, Players.DANA)).isFalse();
        Assertions.assertThat(endings()).hasSize(2);
    }

    @Test
    @DisplayName("switched off, an outsider's hit ends nothing")
    void switchedOff() {
        endWhenInterrupted = false;
        duelBetween(Players.ALICE, Players.BOB);

        duels.judged(Players.CARL, Players.BOB, false);

        Assertions.assertThat(duels.areDuelling(Players.ALICE, Players.BOB)).isTrue();
    }

    @Test
    @DisplayName("just after an interruption each duellist has one pardoned hit on the other, and only one")
    void theGraceCoversOneHitEach() {
        duelBetween(Players.ALICE, Players.BOB);
        duels.judged(Players.CARL, Players.BOB, false);

        Assertions.assertThat(duels.coveredByDuel(Players.BOB, Players.ALICE)).as("Alice's swing already on its way").isTrue();
        Assertions.assertThat(duels.coveredByDuel(Players.BOB, Players.ALICE)).as("asking uses nothing up").isTrue();

        duels.judged(Players.ALICE, Players.BOB, true);

        Assertions.assertThat(duels.coveredByDuel(Players.BOB, Players.ALICE)).as("Alice's second hit").isFalse();
        Assertions.assertThat(duels.coveredByDuel(Players.ALICE, Players.BOB)).as("Bob has his own").isTrue();
    }

    @Test
    @DisplayName("the grace covers nobody else: the outsider's hits stay crimes")
    void theGraceIsBetweenTheTwo() {
        duelBetween(Players.ALICE, Players.BOB);
        duels.judged(Players.CARL, Players.BOB, false);

        Assertions.assertThat(duels.coveredByDuel(Players.BOB, Players.CARL)).isFalse();
        Assertions.assertThat(duels.coveredByDuel(Players.CARL, Players.ALICE)).isFalse();
    }

    @Test
    @DisplayName("the grace runs out with its time, hits left or not")
    void theGraceRunsOut() {
        duelBetween(Players.ALICE, Players.BOB);
        duels.judged(Players.CARL, Players.BOB, false);

        clock.addAndGet(2_001L);

        Assertions.assertThat(duels.coveredByDuel(Players.BOB, Players.ALICE)).isFalse();
    }

    @Test
    @DisplayName("with the grace set to nothing, the first hit after an interruption is a crime")
    void noGrace() {
        graceHits = 0;
        duelBetween(Players.ALICE, Players.BOB);
        duels.judged(Players.CARL, Players.BOB, false);

        Assertions.assertThat(duels.coveredByDuel(Players.BOB, Players.ALICE)).isFalse();
    }

    @Test
    @DisplayName("a duellist who dies takes the grace with them")
    void deathEndsTheGrace() {
        duelBetween(Players.ALICE, Players.BOB);
        duels.judged(Players.CARL, Players.BOB, false);

        duels.playerDied(Players.BOB, Players.CARL);

        Assertions.assertThat(duels.coveredByDuel(Players.BOB, Players.ALICE)).isFalse();
        Assertions.assertThat(duels.coveredByDuel(Players.ALICE, Players.BOB)).isFalse();
    }

    private void duelBetween(UUID challenger, UUID challenged) {
        duels.challenge(player(challenger), player(challenged));
        duels.accept(player(challenged), player(challenger));
        Assertions.assertThat(duels.areDuelling(challenger, challenged)).as("the duel this test is about").isTrue();
        published.clear();
    }

    private List<DuelEndedEvent> endings() {
        return published.stream().filter(DuelEndedEvent.class::isInstance).map(DuelEndedEvent.class::cast).toList();
    }

    private static Player player(UUID id) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        return player;
    }
}
