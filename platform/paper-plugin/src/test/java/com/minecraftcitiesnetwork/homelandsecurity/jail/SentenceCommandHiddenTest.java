package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.presence.PresenceServer;
import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import org.assertj.core.api.Assertions;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** What {@code /hs sentence} says of a prisoner another plugin hides. */
class SentenceCommandHiddenTest {

    private final PresenceServer here = new PresenceServer();
    private final Player detective = here.join("Detective");
    private final Player seeing = here.join("Seeing");
    private final Player prisoner = here.join("Morgan");

    private JailSentenceMenu.SentenceState state(Player viewer, boolean escaped) {
        return SentenceCommand.resolveState(Visibility.of(here.server), viewer, prisoner.getUniqueId(), _ -> escaped, !escaped);
    }

    @Test
    @DisplayName("a hidden prisoner's sentence reads as paused, as an offline one's does, and as it is to whoever can see them")
    void hiddenReadsAsPaused() {
        here.filter.hide(prisoner.getUniqueId());
        here.filter.letSee(seeing.getUniqueId());

        Assertions.assertThat(state(detective, false)).isEqualTo(JailSentenceMenu.SentenceState.PAUSED);
        Assertions.assertThat(state(detective, true)).isEqualTo(JailSentenceMenu.SentenceState.PAUSED);
        Assertions.assertThat(state(seeing, false)).isEqualTo(JailSentenceMenu.SentenceState.SERVING);
        Assertions.assertThat(state(seeing, true)).isEqualTo(JailSentenceMenu.SentenceState.FUGITIVE);
    }
}
