package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.minecraftcitiesnetwork.homelandsecurity.presence.PresenceServer;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import org.assertj.core.api.Assertions;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/** Naming a player another plugin hides. */
class CommandPlayersHiddenTest {

    @Test
    @DisplayName("a hidden player's name finds nobody for a sender who cannot see them, and finds them for one who can")
    void aHiddenNameFindsNobody() {
        PresenceServer here = new PresenceServer();
        Player sender = here.join("Sender");
        Player seeing = here.join("Seeing");
        Player hidden = here.join("Morgan");
        here.filter.hide(hidden.getUniqueId());
        here.filter.letSee(seeing.getUniqueId());

        try (MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getServer).thenReturn(here.server);
            bukkit.when(() -> Bukkit.getPlayerExact("Morgan")).thenReturn(hidden);

            Assertions.assertThat(CommandPlayers.onlineOrTell(sender, "Morgan", MessageKeys.CONSENT_TARGET_OFFLINE)).isEmpty();
            Assertions.assertThat(CommandPlayers.onlineOrTell(seeing, "Morgan", MessageKeys.CONSENT_TARGET_OFFLINE)).contains(hidden);
        }
    }
}
