package net.democracycraft.homelandSecurity.internal.gameplay.record;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.internal.gameplay.event.WantedLevelChangedEvent;
import org.bukkit.event.Event;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A wanted level is a number, a list and a clamp. The only thing that used to need a running server
 * was the single {@code callEvent()} announcing a change, which now goes through an
 * {@code EventPublisher} - so all of this is assertable with nothing running.
 * <p>
 * Wanted level decides arrests, jail sentences and payouts, and this class is the sole mutation path
 * to it.
 */
class WantedLevelManagerTest {

    private final List<Event> announced = new ArrayList<>();
    private WantedLevelManager manager;

    @BeforeEach
    void setUp() {
        manager = new WantedLevelManager(ALICE, 0);
        manager.setEventPublisher(announced::add);
    }

    @Test
    void anIncreaseRaisesTheLevel() {
        manager.recordWantedLevelChange("system:case-solved", "murder", UUID.randomUUID(), 2);

        assertThat(manager.getWantedLevel()).isEqualTo(2);
    }

    @Test
    @DisplayName("the level never goes below zero")
    void theLevelClampsAtZero() {
        manager.recordWantedLevelChange("admin:console", "pardon", null, -5);

        assertThat(manager.getWantedLevel()).isZero();
    }

    @Test
    @DisplayName("a change that changes nothing records nothing")
    void aNoOpChangeRecordsNothing() {
        // Removing from zero is the ordinary case: a pardon for somebody already clean. It must not
        // append history and must not announce, or every listener downstream - the LuckPerms group,
        // the officer alert, the blacklist - reacts to a change that did not happen.
        manager.recordWantedLevelChange("admin:console", "pardon", null, -1);

        assertThat(manager.getWantedLevel()).isZero();
        assertThat(manager.getWantedLevelHistory()).isEmpty();
        assertThat(announced).isEmpty();
    }

    @Test
    void everyRealChangeIsAnnouncedExactlyOnce() {
        manager.recordWantedLevelChange("system:case-solved", "murder", null, 3);
        manager.recordWantedLevelChange("admin:console", "pardon", null, -1);

        assertThat(announced).hasSize(2).allMatch(WantedLevelChangedEvent.class::isInstance);
    }

    @Test
    @DisplayName("history records where it came from and where it went")
    void historyRecordsBothEnds() {
        manager.recordWantedLevelChange("system:case-solved", "murder", null, 3);
        manager.recordWantedLevelChange("admin:console", "pardon", null, -2);

        List<WantedLevelHistoryEntryDto> history = List.copyOf(manager.getWantedLevelHistory());

        assertThat(history).hasSize(2);
        assertThat(history.get(0).previousWantedLevel()).isZero();
        assertThat(history.get(0).newWantedLevel()).isEqualTo(3);
        assertThat(history.get(1).previousWantedLevel()).isEqualTo(3);
        assertThat(history.get(1).newWantedLevel()).isEqualTo(1);
    }

    @Test
    @DisplayName("a removal larger than the level records the clamped value, not the arithmetic one")
    void aClampedRemovalRecordsTheClampedValue() {
        manager.recordWantedLevelChange("system:case-solved", "murder", null, 2);
        manager.recordWantedLevelChange("admin:console", "pardon", null, -10);

        List<WantedLevelHistoryEntryDto> history = List.copyOf(manager.getWantedLevelHistory());

        assertThat(history.get(1).newWantedLevel())
                .as("a history entry saying -8 would be read by a player as a debt they still owe")
                .isZero();
    }

    @Test
    void anInitialLevelBelowZeroIsClamped() {
        assertThat(new WantedLevelManager(ALICE, -3).getWantedLevel()).isZero();
    }

    @Test
    @DisplayName("a charge keeps the minutes it was filed with")
    void aChargeKeepsItsMinutes() {
        manager.recordWantedLevelChange("system:case-solved", "Murder of Steve", null, 2, null, 15);

        WantedLevelHistoryEntryDto charge = List.copyOf(manager.getWantedLevelHistory()).getFirst();
        assertThat(charge.sentenceMinutes()).isEqualTo(15);
        assertThat(charge.removesChangeUuid()).isNull();
    }

    @Test
    @DisplayName("a reduction carries no minutes, since nobody is sentenced for one")
    void aReductionCarriesNoMinutes() {
        manager.recordWantedLevelChange("system:case-solved", "Murder of Steve", null, 3);
        manager.recordWantedLevelChange("admin:console", "pardon", null, -1, null, 40);

        WantedLevelHistoryEntryDto reduction = List.copyOf(manager.getWantedLevelHistory()).get(1);
        assertThat(reduction.sentenceMinutes()).isNull();
    }

    @Test
    @DisplayName("removing a charge takes its points off and names the charge it removed")
    void removingAChargeTakesItsPointsAndNamesIt() {
        manager.recordWantedLevelChange("system:case-solved", "Murder of Steve", null, 2, null, 15);
        manager.recordWantedLevelChange("player:Officer", "Trespass", null, 1, null, 4);
        UUID murder = List.copyOf(manager.getWantedLevelHistory()).getFirst().changeUuid();

        boolean removed = manager.removeCharge("player:Sergeant", "wrong suspect", murder);

        assertThat(removed).isTrue();
        assertThat(manager.getWantedLevel()).as("the trespass point is all that is left").isEqualTo(1);
        WantedLevelHistoryEntryDto removal = List.copyOf(manager.getWantedLevelHistory()).getLast();
        assertThat(removal.removesChangeUuid()).isEqualTo(murder);
        assertThat(removal.reason()).isEqualTo("wrong suspect");
        assertThat(announced).hasSize(3);
    }

    @Test
    @DisplayName("a charge cannot be removed twice")
    void aChargeCannotBeRemovedTwice() {
        manager.recordWantedLevelChange("system:case-solved", "Murder of Steve", null, 2, null, 15);
        manager.recordWantedLevelChange("player:Officer", "Trespass", null, 1, null, 4);
        UUID murder = List.copyOf(manager.getWantedLevelHistory()).getFirst().changeUuid();
        manager.removeCharge("player:Sergeant", "wrong suspect", murder);

        boolean again = manager.removeCharge("player:Sergeant", "wrong suspect", murder);

        assertThat(again).isFalse();
        assertThat(manager.getWantedLevel())
                .as("a second removal would take the trespass point for a murder already gone")
                .isEqualTo(1);
    }

    @Test
    @DisplayName("erasing a deleted case's entries forgets them and takes the points off, announcing nothing")
    void erasingForgetsEntriesSilently() {
        manager.recordWantedLevelChange("system:case-solved", "Murder of Steve", null, 2, null, 15);
        manager.recordWantedLevelChange("player:Officer", "Trespass", null, 1, null, 4);
        UUID murder = List.copyOf(manager.getWantedLevelHistory()).getFirst().changeUuid();
        announced.clear();

        manager.erase(Set.of(murder), 2);

        assertThat(manager.getWantedLevel()).isEqualTo(1);
        assertThat(manager.getWantedLevelHistory())
                .extracting(WantedLevelHistoryEntryDto::reason)
                .containsExactly("Trespass");
        assertThat(announced)
                .as("an event would post the deleted crime to Discord on its way out")
                .isEmpty();
    }

    @Test
    @DisplayName("removing something that is not a charge records nothing")
    void removingANonChargeRecordsNothing() {
        manager.recordWantedLevelChange("system:case-solved", "Murder of Steve", null, 3);
        manager.recordWantedLevelChange("admin:console", "pardon", null, -1);
        UUID pardon = List.copyOf(manager.getWantedLevelHistory()).getLast().changeUuid();

        assertThat(manager.removeCharge("player:Sergeant", "undo", pardon)).isFalse();
        assertThat(manager.removeCharge("player:Sergeant", "undo", UUID.nameUUIDFromBytes(new byte[] {7})))
                .isFalse();
        assertThat(manager.getWantedLevel()).isEqualTo(2);
        assertThat(manager.getWantedLevelHistory()).hasSize(2);
    }
}
