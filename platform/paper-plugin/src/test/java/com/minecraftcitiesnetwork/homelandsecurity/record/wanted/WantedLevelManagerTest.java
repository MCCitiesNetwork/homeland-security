package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.ChargeJudgement;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelChange;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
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
        manager = new WantedLevelManager(Players.ALICE, 0);
        manager.setEventPublisher(announced::add);
    }

    @Test
    void anIncreaseRaisesTheLevel() {
        manager.recordWantedLevelChange(WantedLevelChange.of("system:case-solved", 2).reason("murder").investigation(UUID.randomUUID()).build());

        Assertions.assertThat(manager.wantedLevel()).isEqualTo(2);
    }

    @Test
    @DisplayName("the level never goes below zero")
    void theLevelClampsAtZero() {
        manager.recordWantedLevelChange(WantedLevelChange.of("admin:console", -5).reason("pardon").build());

        Assertions.assertThat(manager.wantedLevel()).isZero();
    }

    @Test
    @DisplayName("a change that changes nothing records nothing")
    void aNoOpChangeRecordsNothing() {
        // Removing from zero is the ordinary case: a pardon for somebody already clean. It must not
        // append history and must not announce, or every listener downstream - the LuckPerms group,
        // the officer alert, the blacklist - reacts to a change that did not happen.
        manager.recordWantedLevelChange(WantedLevelChange.of("admin:console", -1).reason("pardon").build());

        Assertions.assertThat(manager.wantedLevel()).isZero();
        Assertions.assertThat(manager.wantedLevelHistory()).isEmpty();
        Assertions.assertThat(announced).isEmpty();
    }

    @Test
    void everyRealChangeIsAnnouncedExactlyOnce() {
        manager.recordWantedLevelChange(WantedLevelChange.of("system:case-solved", 3).reason("murder").build());
        manager.recordWantedLevelChange(WantedLevelChange.of("admin:console", -1).reason("pardon").build());

        Assertions.assertThat(announced).hasSize(2).allMatch(WantedLevelChangedEvent.class::isInstance);
    }

    @Test
    @DisplayName("history records where it came from and where it went")
    void historyRecordsBothEnds() {
        manager.recordWantedLevelChange(WantedLevelChange.of("system:case-solved", 3).reason("murder").build());
        manager.recordWantedLevelChange(WantedLevelChange.of("admin:console", -2).reason("pardon").build());

        List<WantedLevelHistoryEntryDto> history = List.copyOf(manager.wantedLevelHistory());

        Assertions.assertThat(history).hasSize(2);
        Assertions.assertThat(history.get(0).previousWantedLevel()).isZero();
        Assertions.assertThat(history.get(0).newWantedLevel()).isEqualTo(3);
        Assertions.assertThat(history.get(1).previousWantedLevel()).isEqualTo(3);
        Assertions.assertThat(history.get(1).newWantedLevel()).isEqualTo(1);
    }

    @Test
    @DisplayName("a removal larger than the level records the clamped value, not the arithmetic one")
    void aClampedRemovalRecordsTheClampedValue() {
        manager.recordWantedLevelChange(WantedLevelChange.of("system:case-solved", 2).reason("murder").build());
        manager.recordWantedLevelChange(WantedLevelChange.of("admin:console", -10).reason("pardon").build());

        List<WantedLevelHistoryEntryDto> history = List.copyOf(manager.wantedLevelHistory());

        Assertions.assertThat(history.get(1).newWantedLevel())
                .as("a history entry saying -8 would be read by a player as a debt they still owe")
                .isZero();
    }

    @Test
    void anInitialLevelBelowZeroIsClamped() {
        Assertions.assertThat(new WantedLevelManager(Players.ALICE, -3).wantedLevel()).isZero();
    }

    @Test
    @DisplayName("a charge keeps the minutes it was filed with")
    void aChargeKeepsItsMinutes() {
        manager.recordWantedLevelChange(WantedLevelChange.of("system:case-solved", 2).reason("Murder of Steve").sentenceMinutes(15).build());

        WantedLevelHistoryEntryDto charge = List.copyOf(manager.wantedLevelHistory()).getFirst();
        Assertions.assertThat(charge.sentenceMinutes()).hasValue(15);
        Assertions.assertThat(charge.removesChangeUuid()).isEmpty();
    }

    @Test
    @DisplayName("a reduction carries no minutes, since nobody is sentenced for one")
    void aReductionCarriesNoMinutes() {
        manager.recordWantedLevelChange(WantedLevelChange.of("system:case-solved", 3).reason("Murder of Steve").build());
        manager.recordWantedLevelChange(WantedLevelChange.of("admin:console", -1).reason("pardon").sentenceMinutes(40).build());

        WantedLevelHistoryEntryDto reduction = List.copyOf(manager.wantedLevelHistory()).get(1);
        Assertions.assertThat(reduction.sentenceMinutes()).isEmpty();
    }

    @Test
    @DisplayName("removing a charge takes its points off and names the charge it removed")
    void removingAChargeTakesItsPointsAndNamesIt() {
        manager.recordWantedLevelChange(WantedLevelChange.of("system:case-solved", 2).reason("Murder of Steve").sentenceMinutes(15).build());
        manager.recordWantedLevelChange(WantedLevelChange.of("player:Officer", 1).reason("Trespass").sentenceMinutes(4).build());
        UUID murder = List.copyOf(manager.wantedLevelHistory()).getFirst().changeUuid();

        boolean removed = manager.removeCharge("player:Sergeant", "wrong suspect", murder);

        Assertions.assertThat(removed).isTrue();
        Assertions.assertThat(manager.wantedLevel()).as("the trespass point is all that is left").isEqualTo(1);
        WantedLevelHistoryEntryDto removal = List.copyOf(manager.wantedLevelHistory()).getLast();
        Assertions.assertThat(removal.removesChangeUuid()).contains(murder);
        Assertions.assertThat(removal.reason()).contains("wrong suspect");
        Assertions.assertThat(announced).hasSize(3);
    }

    @Test
    @DisplayName("a charge cannot be removed twice")
    void aChargeCannotBeRemovedTwice() {
        manager.recordWantedLevelChange(WantedLevelChange.of("system:case-solved", 2).reason("Murder of Steve").sentenceMinutes(15).build());
        manager.recordWantedLevelChange(WantedLevelChange.of("player:Officer", 1).reason("Trespass").sentenceMinutes(4).build());
        UUID murder = List.copyOf(manager.wantedLevelHistory()).getFirst().changeUuid();
        manager.removeCharge("player:Sergeant", "wrong suspect", murder);

        boolean again = manager.removeCharge("player:Sergeant", "wrong suspect", murder);

        Assertions.assertThat(again).isFalse();
        Assertions.assertThat(manager.wantedLevel())
                .as("a second removal would take the trespass point for a murder already gone")
                .isEqualTo(1);
    }

    @Test
    @DisplayName("erasing a deleted case's entries forgets them and takes the points off, announcing nothing")
    void erasingForgetsEntriesSilently() {
        manager.recordWantedLevelChange(WantedLevelChange.of("system:case-solved", 2).reason("Murder of Steve").sentenceMinutes(15).build());
        manager.recordWantedLevelChange(WantedLevelChange.of("player:Officer", 1).reason("Trespass").sentenceMinutes(4).build());
        UUID murder = List.copyOf(manager.wantedLevelHistory()).getFirst().changeUuid();
        announced.clear();

        manager.erase(Set.of(murder), 2);

        Assertions.assertThat(manager.wantedLevel()).isEqualTo(1);
        Assertions.assertThat(manager.wantedLevelHistory())
                .extracting(entry -> entry.reason().orElseThrow())
                .containsExactly("Trespass");
        Assertions.assertThat(announced)
                .as("an event would post the deleted crime to Discord on its way out")
                .isEmpty();
    }

    @Test
    @DisplayName("removing something that is not a charge records nothing")
    void removingANonChargeRecordsNothing() {
        manager.recordWantedLevelChange(WantedLevelChange.of("system:case-solved", 3).reason("Murder of Steve").build());
        manager.recordWantedLevelChange(WantedLevelChange.of("admin:console", -1).reason("pardon").build());
        UUID pardon = List.copyOf(manager.wantedLevelHistory()).getLast().changeUuid();

        Assertions.assertThat(manager.removeCharge("player:Sergeant", "undo", pardon)).isFalse();
        Assertions.assertThat(manager.removeCharge("player:Sergeant", "undo", UUID.nameUUIDFromBytes(new byte[] {7})))
                .isFalse();
        Assertions.assertThat(manager.wantedLevel()).isEqualTo(2);
        Assertions.assertThat(manager.wantedLevelHistory()).hasSize(2);
    }

    @Test
    @DisplayName("a charge keeps everything it was filed with, and a change that is given nothing keeps nothing")
    void aChargeKeepsWhatItWasGiven() {
        UUID caseId = UUID.nameUUIDFromBytes(new byte[] {1});
        UUID victim = UUID.nameUUIDFromBytes(new byte[] {2});
        ChargeJudgement judgement = new ChargeJudgement(31_000L, 0.75D, true, 7_000L);

        manager.recordWantedLevelChange(WantedLevelChange.of("system:case-solved", 2).reason("Murder of Steve")
                .investigation(caseId).metadata("Victim: Steve").sentenceMinutes(15).fineCents(840_00L).victim(victim)
                .judgedBy(judgement).build());
        manager.recordWantedLevelChange(WantedLevelChange.of("player:Officer", 1).build());

        List<WantedLevelHistoryEntryDto> history = List.copyOf(manager.wantedLevelHistory());
        WantedLevelHistoryEntryDto full = history.get(0);
        Assertions.assertThat(full.actorIdentifier()).contains("system:case-solved");
        Assertions.assertThat(full.reason()).contains("Murder of Steve");
        Assertions.assertThat(full.investigationUniqueIdentifier()).contains(caseId);
        Assertions.assertThat(full.metadata()).contains("Victim: Steve");
        Assertions.assertThat(full.sentenceMinutes()).hasValue(15);
        Assertions.assertThat(full.fineCents()).hasValue(840_00L);
        Assertions.assertThat(full.victimUniqueIdentifier()).contains(victim);
        Assertions.assertThat(full.judgedBy()).contains(judgement);
        WantedLevelHistoryEntryDto bare = history.get(1);
        Assertions.assertThat(bare.reason()).isEmpty();
        Assertions.assertThat(bare.investigationUniqueIdentifier()).isEmpty();
        Assertions.assertThat(bare.metadata()).isEmpty();
        Assertions.assertThat(bare.sentenceMinutes()).isEmpty();
        Assertions.assertThat(bare.fineCents()).isEmpty();
        Assertions.assertThat(bare.victimUniqueIdentifier()).isEmpty();
        Assertions.assertThat(bare.judgedBy()).isEmpty();
    }

    @Test
    @DisplayName("a reduction carries no fine, victim or judgement either, and a charge with a zero fine carries none")
    void aReductionCarriesNoChargeExtras() {
        manager.recordWantedLevelChange(WantedLevelChange.of("system:case-solved", 3).reason("Murder of Steve").fineCents(0L).build());
        manager.recordWantedLevelChange(WantedLevelChange.of("admin:console", -1).reason("pardon").fineCents(500L)
                .victim(UUID.nameUUIDFromBytes(new byte[] {3})).judgedBy(new ChargeJudgement(1L, 0.5D, false, 9_000L)).build());

        List<WantedLevelHistoryEntryDto> history = List.copyOf(manager.wantedLevelHistory());
        Assertions.assertThat(history.get(0).fineCents()).isEmpty();
        Assertions.assertThat(history.get(1).fineCents()).isEmpty();
        Assertions.assertThat(history.get(1).victimUniqueIdentifier()).isEmpty();
        Assertions.assertThat(history.get(1).judgedBy()).isEmpty();
    }
}
