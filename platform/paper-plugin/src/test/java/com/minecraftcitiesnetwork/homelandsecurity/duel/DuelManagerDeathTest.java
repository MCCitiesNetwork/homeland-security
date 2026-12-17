package com.minecraftcitiesnetwork.homelandsecurity.duel;

import com.minecraftcitiesnetwork.homelandsecurity.text.ActionBarAlert;
import com.destroystokyo.paper.profile.PlayerProfile;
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
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;


/**
 * A duel ends when one of the two dies. Whoever or whatever killed them: a duel that outlives a
 * death lets the survivor kill them again after the respawn, and no case opens.
 */
class DuelManagerDeathTest {

    /** Names are looked up through the server, and a test has none: every name reads as unknown. */
    private final MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class);

    private final List<Event> published = new ArrayList<>();

    @BeforeEach
    void nobodyHasAName() {
        bukkit.when(() -> Bukkit.createProfile(ArgumentMatchers.any(UUID.class))).thenReturn(Mockito.mock(PlayerProfile.class));
        bukkit.when(() -> Bukkit.getOfflinePlayer(ArgumentMatchers.any(UUID.class))).thenReturn(Mockito.mock(OfflinePlayer.class));
    }
    private boolean endOnDeath = true;
    private final DuelManager duels = new DuelManager(
            Mockito.mock(Server.class), () -> new DuelSettings(60, 300, 10, endOnDeath, true, 2.0D, 1, true), () -> 1_000_000L, published::add,
            ActionBarAlert.NONE);

    @AfterEach
    void releaseTheServer() {
        bukkit.close();
    }

    @Test
    @DisplayName("killed by the other duellist: the duel ends")
    void killedByTheOther() {
        duelBetween(Players.ALICE, Players.BOB);

        duels.playerDied(Players.BOB, Players.ALICE);

        Assertions.assertThat(duels.areDuelling(Players.ALICE, Players.BOB)).isFalse();
        Assertions.assertThat(endings()).singleElement().satisfies(ended -> {
            Assertions.assertThat(ended.cause()).isEqualTo(DuelEndedEvent.Cause.DEATH);
            Assertions.assertThat(ended.endedBy()).contains(Players.BOB);
        });
    }

    @Test
    @DisplayName("died to nobody - the tail of a burn, lava, a fall: the duel still ends")
    void diedToNobody() {
        duelBetween(Players.ALICE, Players.BOB);

        duels.playerDied(Players.BOB);

        Assertions.assertThat(duels.areDuelling(Players.ALICE, Players.BOB)).isFalse();
        Assertions.assertThat(endings()).hasSize(1);
    }

    @Test
    @DisplayName("killed by a third player: the duel still ends")
    void killedByAThirdPlayer() {
        duelBetween(Players.ALICE, Players.BOB);

        duels.playerDied(Players.ALICE, Players.CARL);

        Assertions.assertThat(duels.areDuelling(Players.ALICE, Players.BOB)).isFalse();
    }

    @Test
    @DisplayName("somebody outside the duel dies: the duel goes on")
    void somebodyElseDied() {
        duelBetween(Players.ALICE, Players.BOB);

        duels.playerDied(Players.CARL, Players.ALICE);

        Assertions.assertThat(duels.areDuelling(Players.ALICE, Players.BOB)).isTrue();
        Assertions.assertThat(endings()).isEmpty();
    }

    @Test
    @DisplayName("with end-on-death off, a death ends nothing")
    void switchedOff() {
        endOnDeath = false;
        duelBetween(Players.ALICE, Players.BOB);

        duels.playerDied(Players.BOB, Players.ALICE);

        Assertions.assertThat(duels.areDuelling(Players.ALICE, Players.BOB)).isTrue();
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
