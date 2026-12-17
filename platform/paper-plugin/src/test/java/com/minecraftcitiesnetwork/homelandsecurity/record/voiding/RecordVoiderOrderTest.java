package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import org.assertj.core.api.Assertions;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InOrder;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.History;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.ChargeJudgement;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelChange;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseTeardown;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordErasure;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.storage.MurderInvestigationPersistenceService;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The order a void runs in, and where it stops when a step fails. The void row is the only record
 * of what the eraser takes, so nothing may be taken before it is written.
 */
class RecordVoiderOrderTest {

    private static final long T0 = 1_712_345_678_000L;
    private static final UUID CASE = id("case");
    private static final UUID ALICE = id("alice");
    private static final UUID DHS = id("dhs");

    private final RecordVoidStore store = Mockito.mock(RecordVoidStore.class);
    private final RecordVoids voids = new RecordVoids();
    private final InvestigationManagerImp investigations = Mockito.mock(InvestigationManagerImp.class);
    private final CaseTeardown teardown = Mockito.mock(CaseTeardown.class);
    private final PlayerRecordManager records = Mockito.mock(PlayerRecordManager.class);
    private final CaseRecordEraser eraser = Mockito.mock(CaseRecordEraser.class);
    private final List<Event> published = new ArrayList<>();
    private final Player dhs = Mockito.mock(Player.class);
    private final MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);
    private final CriminalRecord record = Mockito.mock(CriminalRecord.class);

    private final WantedLevelHistoryEntryDto murder = History.entry(id("murder"), ALICE,
            T0 + 1_000, 1, 3, "officer", "Murder of Steve", CASE, null, 15, null, OptionalLong.of(840_00L));
    private final CaseRecordEraser.Preview preview = new CaseRecordEraser.Preview(List.of(
            new CaseRecordErasure.Plan(ALICE, Set.of(murder.changeUuid()), List.of(murder), Set.of(), List.of(),
                    2, 0, 0L)), 0);
    private final CaseRecordEraser.Outcome outcome = new CaseRecordEraser.Outcome(1, 0, 0, List.of());

    private final RecordVoider voider = new RecordVoider(store, voids, investigations,
            Mockito.mock(MurderInvestigationPersistenceService.class), records, teardown,
            eraser, published::add, Runnable::run, () -> T0 + 50_000L,
            Loggers.quiet("RecordVoiderOrderTest"));

    RecordVoiderOrderTest() {
        Mockito.when(dhs.getUniqueId()).thenReturn(DHS);
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(CASE);
        Mockito.when(investigation.perpetrators()).thenReturn(List.of());
        Mockito.when(investigations.isLive(investigation)).thenReturn(true);
        Mockito.when(eraser.preview(investigation)).thenReturn(CompletableFuture.completedFuture(preview));
        Mockito.when(eraser.previewCharge(record, murder.changeUuid())).thenReturn(preview);
    }

    @Test
    @DisplayName("a case void writes, unloads, tears down, erases, marks and announces")
    void aCaseVoidRunsInOrder() {
        Mockito.when(store.write(ArgumentMatchers.any())).thenReturn(CompletableFuture.completedFuture(null));
        Mockito.when(eraser.erase(investigation)).thenReturn(CompletableFuture.completedFuture(outcome));
        Mockito.when(store.markRecordsErased(ArgumentMatchers.any())).thenReturn(CompletableFuture.completedFuture(1));

        RecordVoider.Result result = voider.voidCase(dhs, investigation, "  Bystanders  ").join();

        Assertions.assertThat(result).isInstanceOfSatisfying(RecordVoider.Result.Cleared.class,
                cleared -> Assertions.assertThat(cleared.outcome()).isEqualTo(outcome));
        Assertions.assertThat(result.recordVoid().recordsErased()).isTrue();
        Assertions.assertThat(result.recordVoid().reason()).isEqualTo("Bystanders");
        Assertions.assertThat(voids.find(result.recordVoid().voidUuid())).contains(result.recordVoid());
        Mockito.verify(investigations).unloadInvestigation(investigation);
        Mockito.verify(teardown).tearDown(investigation);
        Assertions.assertThat(published).singleElement().isInstanceOfSatisfying(CaseVoidedEvent.class, event -> {
            Assertions.assertThat(event.caseId()).isEqualTo(CASE);
            Assertions.assertThat(event.chargesErased()).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("a case void whose write fails changes nothing else")
    void aFailedWriteStops() {
        Mockito.when(store.write(ArgumentMatchers.any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("db down")));

        Assertions.assertThatThrownBy(() -> voider.voidCase(dhs, investigation, "Bystanders").join())
                .isInstanceOf(CompletionException.class);

        Mockito.verify(investigations, Mockito.never()).unloadInvestigation(ArgumentMatchers.any());
        Mockito.verifyNoInteractions(teardown);
        Mockito.verify(eraser, Mockito.never()).erase(ArgumentMatchers.any(MurderInvestigation.class));
        Assertions.assertThat(voids.all()).isEmpty();
        Assertions.assertThat(published).isEmpty();
    }

    @Test
    @DisplayName("a case void whose records were erased but could not be marked says so, and keeps what the eraser took off")
    void anUnmarkedEraseIsReportedWithItsOutcome() {
        Mockito.when(store.write(ArgumentMatchers.any())).thenReturn(CompletableFuture.completedFuture(null));
        Mockito.when(eraser.erase(investigation)).thenReturn(CompletableFuture.completedFuture(outcome));
        Mockito.when(store.markRecordsErased(ArgumentMatchers.any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("mark down")));

        RecordVoider.Result result = voider.voidCase(dhs, investigation, "Bystanders").join();

        Assertions.assertThat(result).isInstanceOfSatisfying(RecordVoider.Result.NotMarked.class, notMarked -> {
            Assertions.assertThat(notMarked.outcome()).isEqualTo(outcome);
            Assertions.assertThat(notMarked.eraseFailure()).hasMessage("mark down");
        });
        Assertions.assertThat(result.recordVoid().recordsErased()).isFalse();
        Assertions.assertThat(voids.find(result.recordVoid().voidUuid())).contains(result.recordVoid());
        Assertions.assertThat(published).hasSize(1);
    }

    @Test
    @DisplayName("a case void whose erase fails stands, with its records not cleared")
    void aFailedEraseLeavesTheVoidUncleared() {
        Mockito.when(store.write(ArgumentMatchers.any())).thenReturn(CompletableFuture.completedFuture(null));
        Mockito.when(eraser.erase(investigation))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("records down")));

        RecordVoider.Result result = voider.voidCase(dhs, investigation, "Bystanders").join();

        Assertions.assertThat(result).isInstanceOfSatisfying(RecordVoider.Result.NotCleared.class,
                notCleared -> Assertions.assertThat(notCleared.eraseFailure()).hasMessage("records down"));
        Assertions.assertThat(result.recordVoid().recordsErased()).isFalse();
        Assertions.assertThat(voids.isCaseVoided(CASE)).isTrue();
        Mockito.verify(store, Mockito.never()).markRecordsErased(ArgumentMatchers.any());
        Assertions.assertThat(published).hasSize(1);
    }

    @Test
    @DisplayName("a case already voided is refused before anything is written")
    void anAlreadyVoidedCaseIsRefused() {
        voids.put(new RecordVoid(id("earlier"), VoidKind.CASE, CASE, T0, DHS, "Earlier", true, 0, Set.of(), 0, 0, 0L));

        Assertions.assertThatThrownBy(() -> voider.voidCase(dhs, investigation, "Bystanders").join())
                .hasCauseInstanceOf(VoidRefusedException.class);
        Mockito.verify(store, Mockito.never()).write(ArgumentMatchers.any());
    }

    @Test
    @DisplayName("a charge void writes, erases the one charge, marks and announces it")
    void aChargeVoidRunsInOrder() {
        Mockito.when(store.write(ArgumentMatchers.any())).thenReturn(CompletableFuture.completedFuture(null));
        Mockito.when(eraser.eraseCharge(record, murder.changeUuid())).thenReturn(outcome);
        Mockito.when(store.markRecordsErased(ArgumentMatchers.any())).thenReturn(CompletableFuture.completedFuture(1));

        RecordVoider.Result result = voider.voidCharge(dhs, record, murder.changeUuid(), "Wrong suspect").join();

        Assertions.assertThat(result.recordVoid().kind()).isEqualTo(VoidKind.CHARGE);
        Assertions.assertThat(result.recordVoid().caseId()).contains(CASE);
        Assertions.assertThat(result.recordVoid().recordsErased()).isTrue();
        Mockito.verifyNoInteractions(teardown);
        Assertions.assertThat(published).singleElement().isInstanceOfSatisfying(ChargeVoidedEvent.class, event -> {
            Assertions.assertThat(event.criminal()).isEqualTo(ALICE);
            Assertions.assertThat(event.wantedPoints()).isEqualTo(2);
            Assertions.assertThat(event.caseId()).contains(CASE);
        });
    }

    @Test
    @DisplayName("a charge with nothing to take off is refused before anything is written")
    void aChargeWithNothingIsRefused() {
        UUID other = id("other");
        Mockito.when(eraser.previewCharge(record, other)).thenReturn(new CaseRecordEraser.Preview(List.of(), 0));

        Assertions.assertThatThrownBy(() -> voider.voidCharge(dhs, record, other, "Wrong suspect").join())
                .hasCauseInstanceOf(VoidRefusedException.class);
        Mockito.verify(store, Mockito.never()).write(ArgumentMatchers.any());
    }

    @Test
    @DisplayName("a case no longer in play is refused before anything is written")
    void aCaseNotInPlayIsRefused() {
        Mockito.when(investigations.isLive(investigation)).thenReturn(false);

        Assertions.assertThat(voider.caseRefusal(investigation)).contains(VoidRefusal.CASE_NOT_LOADED);
        Assertions.assertThatThrownBy(() -> voider.voidCase(dhs, investigation, "Bystanders").join())
                .hasCauseInstanceOf(VoidRefusedException.class);
        Mockito.verify(store, Mockito.never()).write(ArgumentMatchers.any());
    }

    @Test
    @DisplayName("while one action runs, any other is refused, whatever it is on")
    void oneActionRunsAtATime() {
        CompletableFuture<Void> writing = new CompletableFuture<>();
        Mockito.when(store.write(ArgumentMatchers.any())).thenReturn(writing);

        CompletableFuture<RecordVoider.Result> first = voider.voidCase(dhs, investigation, "Bystanders");

        Assertions.assertThatThrownBy(() -> voider.voidCharge(dhs, record, murder.changeUuid(), "Wrong suspect").join())
                .hasCauseInstanceOf(VoidRefusedException.class)
                .cause().satisfies(cause -> Assertions.assertThat(((VoidRefusedException) cause).refusal())
                        .isEqualTo(VoidRefusal.IN_PROGRESS));

        Mockito.when(eraser.erase(investigation)).thenReturn(CompletableFuture.completedFuture(outcome));
        Mockito.when(store.markRecordsErased(ArgumentMatchers.any())).thenReturn(CompletableFuture.completedFuture(1));
        writing.complete(null);
        Assertions.assertThat(first.join()).isInstanceOf(RecordVoider.Result.Cleared.class);

        Mockito.when(store.write(ArgumentMatchers.any())).thenReturn(CompletableFuture.completedFuture(null));
        Mockito.when(eraser.eraseCharge(record, murder.changeUuid())).thenReturn(outcome);
        Assertions.assertThat(voider.voidCharge(dhs, record, murder.changeUuid(), "Wrong suspect").join())
                .isInstanceOf(RecordVoider.Result.Cleared.class);
    }

    @Test
    @DisplayName("clearing a charge void's records again erases its one charge")
    void clearingAChargeVoidErasesItsCharge() {
        UUID voidUuid = id("charge-void");
        voids.put(new RecordVoid(voidUuid, VoidKind.CHARGE, CASE, T0, DHS, "Wrong suspect", false, 1, Set.of(ALICE),
                0, 0, 0L));
        Mockito.when(store.charges(voidUuid)).thenReturn(CompletableFuture.completedFuture(List.of(VoidedCharge.of(murder))));
        Mockito.when(records.getOrCreateCriminalRecord(ALICE)).thenReturn(CompletableFuture.completedFuture(record));
        Mockito.when(eraser.eraseCharge(record, murder.changeUuid())).thenReturn(outcome);
        Mockito.when(store.markRecordsErased(voidUuid)).thenReturn(CompletableFuture.completedFuture(1));

        RecordVoider.Result result = voider.clearRecords(voidUuid).join();

        Assertions.assertThat(result).isInstanceOfSatisfying(RecordVoider.Result.Cleared.class,
                cleared -> Assertions.assertThat(cleared.outcome()).isEqualTo(outcome));
        Assertions.assertThat(voids.find(voidUuid)).hasValueSatisfying(recordVoid -> Assertions.assertThat(recordVoid.recordsErased()).isTrue());
        Assertions.assertThat(published).isEmpty();
    }

    @Test
    @DisplayName("reinstating deletes the void first and files each charge again with everything it carried")
    void reinstatingFilesTheChargesAfterTheDelete() {
        UUID voidUuid = id("reinstated-void");
        UUID victim = id("victim");
        ChargeJudgement judgement = new ChargeJudgement(31_000L, 0.75D, true, 7_000L);
        voids.put(new RecordVoid(voidUuid, VoidKind.CHARGE, CASE, T0, DHS, "Wrong suspect", true, 2, Set.of(ALICE), 0, 0, 0L));
        VoidedCharge full = new VoidedCharge(id("full"), ALICE, Optional.of(CASE), T0 + 1_000, 2, OptionalInt.of(15), 840_00L,
                Optional.of("Murder of Steve"), Optional.of(victim), Optional.of(judgement));
        VoidedCharge bare = new VoidedCharge(id("bare"), ALICE, Optional.empty(), T0 + 2_000, 1, OptionalInt.empty(), 0L,
                Optional.empty(), Optional.empty(), Optional.empty());
        Mockito.when(store.charges(voidUuid)).thenReturn(CompletableFuture.completedFuture(List.of(full, bare)));
        Mockito.when(records.getOrCreateCriminalRecord(ALICE)).thenReturn(CompletableFuture.completedFuture(record));
        Mockito.when(record.ownerUniqueIdentifier()).thenReturn(ALICE);
        Mockito.when(store.delete(voidUuid)).thenReturn(CompletableFuture.completedFuture(1));

        voider.reinstate(dhs, voidUuid).join();

        InOrder order = Mockito.inOrder(store, record);
        order.verify(store).delete(voidUuid);
        ArgumentCaptor<WantedLevelChange> filed = ArgumentCaptor.forClass(WantedLevelChange.class);
        order.verify(record, Mockito.times(2)).recordWantedLevelChange(filed.capture());
        WantedLevelChange first = filed.getAllValues().get(0);
        Assertions.assertThat(first.actorIdentifier()).isEqualTo(DHS.toString());
        Assertions.assertThat(first.amount()).isEqualTo(2);
        Assertions.assertThat(first.reason()).contains("Murder of Steve");
        Assertions.assertThat(first.investigation()).contains(CASE);
        Assertions.assertThat(first.metadata()).isEmpty();
        Assertions.assertThat(first.sentenceMinutes()).hasValue(15);
        Assertions.assertThat(first.fineCents()).isEqualTo(840_00L);
        Assertions.assertThat(first.victim()).contains(victim);
        Assertions.assertThat(first.judgedBy()).contains(judgement);
        WantedLevelChange second = filed.getAllValues().get(1);
        Assertions.assertThat(second.amount()).isEqualTo(1);
        Assertions.assertThat(second.reason()).isEmpty();
        Assertions.assertThat(second.investigation()).isEmpty();
        Assertions.assertThat(second.sentenceMinutes()).isEmpty();
        Assertions.assertThat(second.fineCents()).isZero();
        Assertions.assertThat(second.victim()).isEmpty();
        Assertions.assertThat(second.judgedBy()).isEmpty();
        Assertions.assertThat(voids.find(voidUuid)).isEmpty();
    }

    @Test
    @DisplayName("a reinstate that finds the void already deleted files nothing")
    void reinstatingADeletedVoidFilesNothing() {
        UUID voidUuid = id("raced-reinstate");
        voids.put(new RecordVoid(voidUuid, VoidKind.CHARGE, CASE, T0, DHS, "Wrong suspect", true, 1, Set.of(ALICE), 0, 0, 0L));
        Mockito.when(store.charges(voidUuid)).thenReturn(CompletableFuture.completedFuture(List.of(VoidedCharge.of(murder))));
        Mockito.when(records.getOrCreateCriminalRecord(ALICE)).thenReturn(CompletableFuture.completedFuture(record));
        Mockito.when(record.ownerUniqueIdentifier()).thenReturn(ALICE);
        Mockito.when(store.delete(voidUuid)).thenReturn(CompletableFuture.completedFuture(0));

        Assertions.assertThatThrownBy(() -> voider.reinstate(dhs, voidUuid).join())
                .cause().isInstanceOfSatisfying(VoidRefusedException.class,
                        refused -> Assertions.assertThat(refused.refusal()).isEqualTo(VoidRefusal.NOT_VOIDED));
        Mockito.verify(record, Mockito.never()).recordWantedLevelChange(ArgumentMatchers.any());
    }

    @Test
    @DisplayName("upholding a void stores who upheld it and when, and the registry holds the same")
    void upholdingMarksTheVoid() {
        UUID voidUuid = id("cleared-void");
        voids.put(new RecordVoid(voidUuid, VoidKind.CASE, CASE, T0, DHS, "Bystanders", true, 1, Set.of(ALICE),
                0, 0, 0L));
        Mockito.when(store.markUpheld(voidUuid, T0 + 50_000L, DHS)).thenReturn(CompletableFuture.completedFuture(1));

        RecordVoid upheld = voider.uphold(dhs, voidUuid).join();

        Assertions.assertThat(upheld.reviewedAtEpochMs()).hasValue(T0 + 50_000L);
        Assertions.assertThat(upheld.reviewedBy()).contains(DHS);
        Assertions.assertThat(voids.find(voidUuid)).contains(upheld);
        Assertions.assertThat(voids.all().stream().filter(VoidShowing.TO_REVIEW::shows)).isEmpty();
    }

    @Test
    @DisplayName("a void whose records are not cleared is not upheld, and nothing is stored")
    void upholdingWaitsForTheRecords() {
        UUID voidUuid = id("uncleared-void");
        voids.put(new RecordVoid(voidUuid, VoidKind.CASE, CASE, T0, DHS, "Bystanders", false, 1, Set.of(ALICE),
                0, 0, 0L));

        Assertions.assertThatThrownBy(() -> voider.uphold(dhs, voidUuid).join())
                .cause().isInstanceOfSatisfying(VoidRefusedException.class,
                        refused -> Assertions.assertThat(refused.refusal()).isEqualTo(VoidRefusal.RECORDS_NOT_CLEARED));
        Mockito.verify(store, Mockito.never()).markUpheld(ArgumentMatchers.any(), ArgumentMatchers.anyLong(), ArgumentMatchers.any());
    }

    @Test
    @DisplayName("a void another reviewer upheld first is refused, and the registry is left alone")
    void upholdingTwiceIsRefused() {
        UUID voidUuid = id("raced-void");
        RecordVoid held = new RecordVoid(voidUuid, VoidKind.CASE, CASE, T0, DHS, "Bystanders", true, 1,
                Set.of(ALICE), 0, 0, 0L);
        voids.put(held);
        Mockito.when(store.markUpheld(voidUuid, T0 + 50_000L, DHS)).thenReturn(CompletableFuture.completedFuture(0));

        Assertions.assertThatThrownBy(() -> voider.uphold(dhs, voidUuid).join())
                .cause().isInstanceOfSatisfying(VoidRefusedException.class,
                        refused -> Assertions.assertThat(refused.refusal()).isEqualTo(VoidRefusal.ALREADY_UPHELD));
        Assertions.assertThat(voids.find(voidUuid)).contains(held);
    }

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }
}
