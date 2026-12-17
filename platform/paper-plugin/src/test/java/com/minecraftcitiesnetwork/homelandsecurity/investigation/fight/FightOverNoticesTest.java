package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.config.yaml.ConfigYaml;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.Lawfulness;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;

/** The two lines a death tells: to each survivor at once, and to the dead player once they are back. */
class FightOverNoticesTest {

    private final MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class);
    private final Server server = Mockito.mock(Server.class);
    private final Player alice = player(Players.ALICE, "Alice");
    private final Player bob = player(Players.BOB, "Bob");
    private final Player carl = player(Players.CARL, "Carl");
    private final FightOverNotices notices = new FightOverNotices(server);

    @BeforeAll
    static void loadMessages() throws IOException {
        try (InputStream stream = FightOverNoticesTest.class.getResourceAsStream("/messages.yml")) {
            Assertions.assertThat(stream).isNotNull();
            Messages.apply(ConfigYaml.parse(new String(stream.readAllBytes(), StandardCharsets.UTF_8)));
        }
    }

    /** Names are read as the rest of the plugin reads them, through Bukkit, which answers as the server does. */
    @BeforeEach
    void namesComeFromTheServer() {
        bukkit.when(() -> Bukkit.createProfile(ArgumentMatchers.any(UUID.class))).thenReturn(Mockito.mock(PlayerProfile.class));
        bukkit.when(() -> Bukkit.getPlayer(ArgumentMatchers.any(UUID.class))).thenAnswer(ask -> server.getPlayer(ask.<UUID>getArgument(0)));
        bukkit.when(() -> Bukkit.getOfflinePlayer(ArgumentMatchers.any(UUID.class)))
                .thenAnswer(ask -> server.getOfflinePlayer(ask.<UUID>getArgument(0)));
    }

    @AfterEach
    void releaseTheStatics() {
        bukkit.close();
    }

    private Player player(UUID id, String name) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        Mockito.when(player.getName()).thenReturn(name);
        Mockito.when(server.getPlayer(id)).thenReturn(player);
        OfflinePlayer offline = Mockito.mock(OfflinePlayer.class);
        Mockito.when(offline.getName()).thenReturn(name);
        Mockito.when(server.getOfflinePlayer(id)).thenReturn(offline);
        return player;
    }

    private static String lineSentTo(Player player) {
        ArgumentCaptor<Component> sent = ArgumentCaptor.forClass(Component.class);
        Mockito.verify(player).sendMessage(sent.capture());
        return PlainTextComponentSerializer.plainText().serialize(sent.getValue());
    }

    @Test
    @DisplayName("a survivor is told at once that the fight with the dead player is over")
    void aSurvivorIsToldAtOnce() {
        notices.died(Players.BOB, Set.of(Players.ALICE), _ -> true);

        Assertions.assertThat(lineSentTo(alice))
                .contains("Bob died. Your fight with them is over.")
                .contains("killing them before they attack you is a crime");
        Mockito.verify(bob, Mockito.never()).sendMessage(Mockito.any(Component.class));
    }

    @Test
    @DisplayName("a survivor for whom killing them would be no crime is not warned, and the dead player still hears on respawn")
    void noWarningWhereItIsNoCrime() {
        notices.died(Players.BOB, Set.of(Players.ALICE), _ -> false);
        notices.respawned(bob);

        Mockito.verify(alice, Mockito.never()).sendMessage(Mockito.any(Component.class));
        Assertions.assertThat(lineSentTo(bob)).contains("Your fight with Alice is over.");
    }

    @Test
    @DisplayName("warned where killing them would be a crime, and after a duel the death ends")
    void warnedWhereItIsACrime() {
        Assertions.assertThat(FightOverNotices.warns(Lawfulness.CRIME, true, () -> Lawfulness.CRIME)).isTrue();
        Assertions.assertThat(FightOverNotices.warns(Lawfulness.DUEL, true, () -> Lawfulness.CRIME)).as("the death ends the duel").isTrue();
        Assertions.assertThat(FightOverNotices.warns(Lawfulness.DUEL, false, () -> Lawfulness.CRIME)).as("the duel goes on").isFalse();
        Assertions.assertThat(FightOverNotices.warns(Lawfulness.CONSENT, true, () -> Lawfulness.CONSENT)).isFalse();
        Assertions.assertThat(FightOverNotices.warns(Lawfulness.PLACE, true, () -> Lawfulness.PLACE)).isFalse();
    }

    @Test
    @DisplayName("not warned after a duel where killing them would still be no crime once it ends")
    void notWarnedWhereTheDuelHidAnotherReason() {
        Assertions.assertThat(FightOverNotices.warns(Lawfulness.DUEL, true, () -> Lawfulness.CONSENT))
                .as("the dead duellist had consented").isFalse();
        Assertions.assertThat(FightOverNotices.warns(Lawfulness.DUEL, true, () -> Lawfulness.PLACE))
                .as("the duel was fought where the region makes no case").isFalse();
    }

    @Test
    @DisplayName("the dead player is told who they were fighting when they respawn, once")
    void theDeadPlayerIsToldOnRespawn() {
        notices.died(Players.BOB, Set.of(Players.ALICE), _ -> true);

        notices.respawned(bob);
        notices.respawned(bob);

        Assertions.assertThat(lineSentTo(bob)).contains("Your fight with Alice is over.");
    }

    @Test
    @DisplayName("several survivors are named together on the respawn line")
    void severalAreNamed() {
        notices.died(Players.BOB, Set.of(Players.ALICE, Players.CARL), _ -> true);

        notices.respawned(bob);

        Assertions.assertThat(lineSentTo(bob)).containsAnyOf("Alice, Carl", "Carl, Alice");
    }

    @Test
    @DisplayName("somebody who left before they respawned is told nothing, and a death with nobody to tell says nothing")
    void leavingForgets() {
        notices.died(Players.BOB, Set.of(Players.ALICE), _ -> true);
        notices.left(Players.BOB);
        notices.respawned(bob);
        notices.died(Players.ALICE, Set.of(), _ -> true);
        notices.respawned(alice);

        Mockito.verify(bob, Mockito.never()).sendMessage(Mockito.any(Component.class));
        Mockito.verify(carl, Mockito.never()).sendMessage(Mockito.any(Component.class));
        Mockito.verify(alice, Mockito.times(1)).sendMessage(Mockito.any(Component.class));
    }
}
