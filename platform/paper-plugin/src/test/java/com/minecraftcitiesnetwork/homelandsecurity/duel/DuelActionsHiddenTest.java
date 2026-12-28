package com.minecraftcitiesnetwork.homelandsecurity.duel;

import com.minecraftcitiesnetwork.homelandsecurity.presence.PresenceServer;
import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import org.assertj.core.api.Assertions;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Optional;

/** Duels with a player another plugin hides: to somebody who cannot see them, nobody has that name. */
class DuelActionsHiddenTest {

    private final PresenceServer here = new PresenceServer();
    private final DuelManager duels = Mockito.mock(DuelManager.class);
    private final Player player = here.join("Player");
    private final Player seeing = here.join("Seeing");
    private final Player hidden = here.join("Morgan");
    private final DuelActions actions = new DuelActions(Visibility.of(here.server), () -> duels, _ -> false);

    @BeforeEach
    void hide() {
        Mockito.when(duels.duelOf(Mockito.any())).thenReturn(Optional.empty());
        here.filter.hide(hidden.getUniqueId());
        here.filter.letSee(seeing.getUniqueId());
    }

    @Test
    @DisplayName("challenging, accepting and declining all answer that they are not online, named as typed")
    void answersOffline() {
        DuelActions.Refused offline = new DuelActions.Refused(DuelRefusal.OFFLINE, "Morgan");

        Assertions.assertThat(actions.challenge(player, "Morgan")).contains(offline);
        Assertions.assertThat(actions.accept(player, "Morgan")).contains(offline);
        Assertions.assertThat(actions.decline(player, "Morgan")).contains(offline);
        Mockito.verify(duels, Mockito.never()).challenge(Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("somebody who can see them challenges them as usual")
    void seenIsChallenged() {
        Assertions.assertThat(actions.challenge(seeing, "Morgan")).isEmpty();
        Mockito.verify(duels).challenge(seeing, hidden);
    }
}
