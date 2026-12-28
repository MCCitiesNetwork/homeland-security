package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.presence.PresenceServer;
import org.assertj.core.api.Assertions;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

/** Which running minigames an admin is shown. */
class SeenMinigamesTest {

    @Test
    @DisplayName("a hidden player's minigame is left out for an admin who cannot see them")
    void hiddenIsLeftOut() {
        PresenceServer here = new PresenceServer();
        Player admin = here.join("Admin");
        Player seeing = here.join("Seeing");
        Player hidden = here.join("Morgan");
        here.filter.hide(hidden.getUniqueId());
        here.filter.letSee(seeing.getUniqueId());
        Minigame minigame = Mockito.mock(Minigame.class);
        Mockito.when(minigame.player()).thenReturn(hidden);
        MinigameManager minigames = Mockito.mock(MinigameManager.class);
        Mockito.doReturn(List.of(minigame)).when(minigames).allMinigames();
        AdminHost host = Mockito.mock(AdminHost.class);
        Mockito.when(host.plugin()).thenReturn(here.plugin);
        Mockito.when(host.minigameManager()).thenReturn(minigames);

        Assertions.assertThat(SeenMinigames.by(admin, host)).isEmpty();
        Assertions.assertThat(SeenMinigames.by(seeing, host)).containsExactly(minigame);
    }
}
