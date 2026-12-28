package com.minecraftcitiesnetwork.homelandsecurity.jail.processing;

import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import com.minecraftcitiesnetwork.homelandsecurity.presence.PresenceServer;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import org.assertj.core.api.Assertions;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/** Who books in a suspect whose cuffing officer is gone. */
class ProcessingRoomOfficerTest {

    private final PresenceServer here = new PresenceServer();

    private Player inTheRoom(String name) {
        Player player = here.join(name);
        Mockito.when(player.getLocation()).thenReturn(new Location(null, 0, 64, 0));
        return player;
    }

    @Test
    @DisplayName("a hidden player in the room is passed over, because the suspect is told the officer's name")
    void aHiddenPlayerIsPassedOver() {
        Player hidden = inTheRoom("Morgan");
        Player officer = inTheRoom("Officer");
        Player suspect = inTheRoom("Suspect");
        JailHost host = Mockito.mock(JailHost.class);
        Mockito.when(host.plugin()).thenReturn(here.plugin);
        ProtectedRegion area = Mockito.mock(ProtectedRegion.class);
        Mockito.when(area.contains(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyInt())).thenReturn(true);
        Region room = Mockito.mock(Region.class);
        Mockito.when(room.worldGuardRegion()).thenReturn(area);
        ProcessingRoomListener listener = new ProcessingRoomListener(host, Mockito.mock(EventPublisher.class));
        Assertions.assertThat(listener.bookingOfficer(room, suspect)).contains(hidden);

        here.filter.hide(hidden.getUniqueId());

        Assertions.assertThat(listener.bookingOfficer(room, suspect)).contains(officer);
    }
}
