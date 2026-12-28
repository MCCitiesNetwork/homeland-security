package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailProcessingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailResult;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingEntry;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.DialogStyles;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.presence.PresenceServer;
import io.papermc.paper.dialog.DialogResponseView;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * The jailing form sends a suspect to jail whether or not they are still online: a suspect who
 * disconnects in custody is sentenced in absentia, and their next login takes them to the jail.
 */
class JailConfirmMenuTest {

    private final JailHost host = Mockito.mock(JailHost.class);
    private final JailingManager jailingManager = Mockito.mock(JailingManager.class);
    private final PresenceServer here = new PresenceServer();
    private final Server server = here.server;
    private final Region jail = Mockito.mock(Region.class);
    private final Player officer = Mockito.mock(Player.class);
    private final Player suspect = Mockito.mock(Player.class);
    private final DialogResponseView response = Mockito.mock(DialogResponseView.class);

    JailConfirmMenuTest() {
        JailConfirmMenuSettings settings = new JailConfirmMenuSettings("JAIL", "Jail", "summary", "Send", "fugitive",
                100, 4, 50, "Reason", "Time", "Time up to %max%", "bad time",
                "%player_name% is sentenced in absentia.", "failed", "auto", ", ", "none", 15);
        JailMenuConfigProvider provider = Mockito.mock(JailMenuConfigProvider.class);
        Mockito.when(provider.jailConfirmMenuConfig()).thenReturn(settings);
        Mockito.when(host.jailMenuConfigProvider()).thenReturn(provider);
        Mockito.when(host.jailingConfig()).thenReturn(Mockito.mock(JailingSettings.class));
        PlayerRecordManager records = Mockito.mock(PlayerRecordManager.class);
        Mockito.when(records.getCachedCriminalRecord(Mockito.any())).thenReturn(Optional.empty());
        Mockito.when(host.playerRecordManager()).thenReturn(records);
        Mockito.when(host.jailingManager()).thenReturn(jailingManager);
        Mockito.when(host.jailProcessingManager()).thenReturn(Mockito.mock(JailProcessingManager.class));
        Mockito.when(host.dialogStyle()).thenReturn(DialogStyles.style());
        Plugin plugin = Mockito.mock(Plugin.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(host.plugin()).thenReturn(plugin);

        Mockito.when(jail.identifier()).thenReturn("central");
        Mockito.when(suspect.getUniqueId()).thenReturn(Players.BOB);
        Mockito.when(suspect.getName()).thenReturn("Bob");
        Mockito.when(officer.getUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(response.getText("jailing_reason")).thenReturn("theft");
        Mockito.when(response.getText("jail_time")).thenReturn("2h");
        Mockito.when(jailingManager.jailPlayer(Mockito.any(), Mockito.anyString(), Mockito.anyLong()))
                .thenReturn(JailResult.success(jail));
    }

    private JailConfirmMenu form() {
        return JailConfirmMenu.of(host, suspect, jail, 2, OptionalLong.of(120L), List.of("theft"));
    }

    @Test
    @DisplayName("a suspect who disconnected is jailed in absentia, and the officer is told so on screen")
    void anOfflineSuspectIsSentencedInAbsentia() {
        Mockito.when(suspect.isOnline()).thenReturn(false);

        ConfirmScreen.Outcome outcome = form().act(officer, response).join();

        ArgumentCaptor<JailingEntry> entry = ArgumentCaptor.forClass(JailingEntry.class);
        Mockito.verify(jailingManager).jailPlayer(entry.capture(), Mockito.eq("theft"), Mockito.eq(7_200_000L));
        Assertions.assertThat(entry.getValue().processed()).isSameAs(suspect);
        Assertions.assertThat(outcome.landing()).isEqualTo(ConfirmScreen.Outcome.Landing.TRAIL);
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(outcome.status().text()))
                .isEqualTo("Bob is sentenced in absentia.");
    }

    @Test
    @DisplayName("a suspect who logged back in while the form was open is jailed as they are now, and taken there")
    void aSuspectWhoCameBackIsJailedAsTheyAreNow() {
        Mockito.when(suspect.isOnline()).thenReturn(false);
        Player back = Mockito.mock(Player.class);
        Mockito.when(back.getUniqueId()).thenReturn(Players.BOB);
        Mockito.when(back.getName()).thenReturn("Bob");
        Mockito.when(back.isOnline()).thenReturn(true);
        Mockito.when(server.getPlayer(Players.BOB)).thenReturn(back);

        ConfirmScreen.Outcome outcome = form().act(officer, response).join();

        ArgumentCaptor<JailingEntry> entry = ArgumentCaptor.forClass(JailingEntry.class);
        Mockito.verify(jailingManager).jailPlayer(entry.capture(), Mockito.anyString(), Mockito.anyLong());
        Assertions.assertThat(entry.getValue().processed()).isSameAs(back);
        Assertions.assertThat(outcome.landing()).isEqualTo(ConfirmScreen.Outcome.Landing.IN_WORLD);
    }

    @Test
    @DisplayName("a suspect hidden from the officer since the form opened is not jailed, and the form stays")
    void aHiddenSuspectIsNotJailed() {
        Mockito.when(suspect.isOnline()).thenReturn(true);
        Mockito.when(server.getPlayer(Players.BOB)).thenReturn(suspect);
        here.filter.hide(Players.BOB);

        form().act(officer, response).join();
        Mockito.verify(jailingManager, Mockito.never()).jailPlayer(Mockito.any(), Mockito.anyString(), Mockito.anyLong());

        here.filter.letSee(Players.ALICE);
        form().act(officer, response).join();
        Mockito.verify(jailingManager).jailPlayer(Mockito.any(), Mockito.anyString(), Mockito.anyLong());
    }

    @Test
    @DisplayName("an online suspect is jailed and the dialog closes, as before")
    void anOnlineSuspectIsJailed() {
        Mockito.when(suspect.isOnline()).thenReturn(true);
        Mockito.when(server.getPlayer(Players.BOB)).thenReturn(suspect);

        ConfirmScreen.Outcome outcome = form().act(officer, response).join();

        Mockito.verify(jailingManager).jailPlayer(Mockito.any(), Mockito.anyString(), Mockito.anyLong());
        Assertions.assertThat(outcome.landing()).isEqualTo(ConfirmScreen.Outcome.Landing.IN_WORLD);
    }
}
