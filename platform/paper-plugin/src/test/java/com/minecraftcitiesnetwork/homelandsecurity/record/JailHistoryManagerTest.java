package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.JailHistoryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHistoryEntity;
import org.assertj.core.api.Assertions;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

/**
 * A jailing, a recapture and a release each come with a note or without one, and the row each is
 * stored as holds NULL in the note's column exactly when no note was given.
 */
class JailHistoryManagerTest {

    private final List<Event> announced = new ArrayList<>();
    private final JailHistoryManager history = new JailHistoryManager(Players.ALICE);
    private final Player player = Mockito.mock(Player.class);
    private final Region region = Mockito.mock(Region.class);
    private final OfflinePlayer offline = Mockito.mock(OfflinePlayer.class);

    JailHistoryManagerTest() {
        history.setEventPublisher(announced::add);
    }

    @Test
    @DisplayName("a jailing with a note keeps it, and one without stores NULL; both are announced")
    void aJailingWithAndWithoutANote() {
        JailHistoryDto noted = history.recordJail("player:Officer", "Trespass", "cell-a", 600_000L, "Victim: Steve", player, region);
        JailHistoryDto bare = history.recordJail("player:Officer", "Trespass", "cell-a", 600_000L, player, region);

        Assertions.assertThat(noted.metadata()).contains("Victim: Steve");
        Assertions.assertThat(bare.metadata()).isEmpty();
        Assertions.assertThat(JailingManagerImp.historyRowOf(noted).metadata()).isEqualTo("Victim: Steve");
        Assertions.assertThat(JailingManagerImp.historyRowOf(bare).metadata()).isNull();
        Assertions.assertThat(announced).hasSize(2);
        Assertions.assertThat(history.jailHistory()).containsExactly(noted, bare);
    }

    @Test
    @DisplayName("a recapture with a note keeps it, and one without stores NULL; neither is announced here")
    void aRecaptureWithAndWithoutANote() {
        JailHistoryDto noted = history.recordRecapture("player:Officer", "Escape", "cell-a", "Caught at the gate");
        JailHistoryDto bare = history.recordRecapture("player:Officer", "Escape", "cell-a");

        Assertions.assertThat(JailingManagerImp.historyRowOf(noted).metadata()).isEqualTo("Caught at the gate");
        JailHistoryEntity bareRow = JailingManagerImp.historyRowOf(bare);
        Assertions.assertThat(bareRow.metadata()).isNull();
        Assertions.assertThat(bareRow.serving()).isNull();
        Assertions.assertThat(announced).isEmpty();
    }

    @Test
    @DisplayName("a release with a note keeps it, and one without stores NULL; both are announced")
    void aReleaseWithAndWithoutANote() {
        JailHistoryDto noted = history.recordRelease("player:Officer", "Served", "cell-a", 600_000L, "Good conduct", offline);
        JailHistoryDto bare = history.recordRelease("player:Officer", "Served", "cell-a", 600_000L, offline);

        Assertions.assertThat(JailingManagerImp.historyRowOf(noted).metadata()).isEqualTo("Good conduct");
        Assertions.assertThat(JailingManagerImp.historyRowOf(bare).metadata()).isNull();
        Assertions.assertThat(announced).hasSize(2);
    }
}
