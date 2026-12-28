package com.minecraftcitiesnetwork.homelandsecurity.record.board;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.presence.PresenceServer;
import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import org.assertj.core.api.Assertions;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.UUID;

/** Which list of the wanted board a player hidden by another plugin is in. */
class WantedGroupTest {

    @Test
    @DisplayName("a hidden player is listed as offline to a viewer who cannot see them, and as online to one who can")
    void hiddenIsOffline() {
        PresenceServer here = new PresenceServer();
        Player viewer = here.join("Officer");
        Player seeing = here.join("Seeing");
        Player wanted = here.join("Morgan");
        UUID wantedId = wanted.getUniqueId();
        CriminalRecord record = Mockito.mock(CriminalRecord.class);
        Mockito.when(record.ownerUniqueIdentifier()).thenReturn(wantedId);
        Visibility visibility = Visibility.of(here.server);
        Assertions.assertThat(WantedGroup.ONLINE.contains(visibility, viewer, record)).isTrue();

        here.filter.hide(wanted.getUniqueId());
        here.filter.letSee(seeing.getUniqueId());

        Assertions.assertThat(WantedGroup.ONLINE.contains(visibility, viewer, record)).isFalse();
        Assertions.assertThat(WantedGroup.OFFLINE.contains(visibility, viewer, record)).isTrue();
        Assertions.assertThat(WantedGroup.ALL.contains(visibility, viewer, record)).isTrue();
        Assertions.assertThat(WantedGroup.ONLINE.contains(visibility, seeing, record)).isTrue();
        Assertions.assertThat(WantedGroup.OFFLINE.contains(visibility, seeing, record)).isFalse();
    }
}
