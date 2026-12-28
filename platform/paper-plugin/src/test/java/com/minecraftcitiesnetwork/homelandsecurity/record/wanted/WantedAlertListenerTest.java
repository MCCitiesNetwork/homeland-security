package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.notification.OfficerNotificationServiceImp;
import com.minecraftcitiesnetwork.homelandsecurity.notification.OfficerNotificationSettings;
import com.minecraftcitiesnetwork.homelandsecurity.presence.PresenceServer;
import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import net.kyori.adventure.text.Component;
import org.assertj.core.api.Assertions;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

/** Who is told that a wanted player came online, when another plugin hides that player. */
class WantedAlertListenerTest {

    private final PresenceServer here = new PresenceServer();
    private final List<Event> published = new ArrayList<>();
    private final Player officer = here.join("Officer");
    private final Player seeing = here.join("Seeing");
    private final Player wanted = here.join("Morgan");

    private void join() {
        BukkitScheduler scheduler = Mockito.mock(BukkitScheduler.class);
        Mockito.when(here.server.getScheduler()).thenReturn(scheduler);
        Mockito.when(scheduler.runTask(Mockito.eq(here.plugin), Mockito.any(Runnable.class))).thenAnswer(call -> {
            call.<Runnable>getArgument(1).run();
            return null;
        });
        CriminalRecord record = Mockito.mock(CriminalRecord.class);
        Mockito.when(record.wantedLevel()).thenReturn(2);
        PlayerRecordManager records = Mockito.mock(PlayerRecordManager.class);
        Mockito.when(records.getOrCreateCriminalRecord(wanted.getUniqueId())).thenReturn(CompletableFuture.completedFuture(record));
        OfficerNotificationServiceImp officers = new OfficerNotificationServiceImp(here.plugin, () -> {
            throw new AssertionError("a broadcast is never mailed");
        });
        PlayerJoinEvent event = Mockito.mock(PlayerJoinEvent.class);
        Mockito.when(event.getPlayer()).thenReturn(wanted);

        try (MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class)) {
            // The line names the player through the static server.
            bukkit.when(() -> Bukkit.getPlayer(wanted.getUniqueId())).thenReturn(wanted);
            new WantedAlertListener(here.plugin, Logger.getAnonymousLogger(), () -> records, () -> officers,
                    () -> new OfficerNotificationSettings("", "%player% is here", ""), published::add, Visibility.of(here.server))
                    .onJoin(event);
        }
    }

    @Test
    @DisplayName("a wanted player who joins in the open is announced to every officer, and the event goes out")
    void joinsInTheOpen() {
        join();

        Mockito.verify(officer).sendMessage(Mockito.any(Component.class));
        Mockito.verify(seeing).sendMessage(Mockito.any(Component.class));
        Assertions.assertThat(published).hasOnlyElementsOfType(WantedPlayerJoinedEvent.class).hasSize(1);
    }

    @Test
    @DisplayName("a hidden one is announced only to officers who can see them, and the event Discord listens to does not go out")
    void joinsHidden() {
        here.filter.hide(wanted.getUniqueId());
        here.filter.letSee(seeing.getUniqueId());

        join();

        Mockito.verify(officer, Mockito.never()).sendMessage(Mockito.any(Component.class));
        Mockito.verify(seeing).sendMessage(Mockito.any(Component.class));
        Assertions.assertThat(published).isEmpty();
    }
}
