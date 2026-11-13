package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.PlayerRecordManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.data.record.WantedLevelHistoryEntryDtoImp;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.InvestigationManagerImp;
import net.democracycraft.homelandSecurity.internal.gameplay.event.CaseVoidedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.ChargeVoidedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseTeardown;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordErasure;
import net.democracycraft.homelandSecurity.internal.util.database.repo.MurderInvestigationPersistenceService;
import net.democracycraft.homelandSecurity.internal.util.database.repo.RecordVoidStore;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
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

    private final RecordVoidStore store = mock(RecordVoidStore.class);
    private final RecordVoids voids = new RecordVoids();
    private final InvestigationManagerImp investigations = mock(InvestigationManagerImp.class);
    private final CaseTeardown teardown = mock(CaseTeardown.class);
    private final PlayerRecordManager records = mock(PlayerRecordManager.class);
    private final CaseRecordEraser eraser = mock(CaseRecordEraser.class);
    private final List<Event> published = new ArrayList<>();
    private final Player dhs = mock(Player.class);
    private final MurderInvestigation investigation = mock(MurderInvestigation.class);
    private final CriminalRecord record = mock(CriminalRecord.class);

    private final WantedLevelHistoryEntryDto murder = new WantedLevelHistoryEntryDtoImp(id("murder"), ALICE,
            T0 + 1_000, 1, 3, "officer", "Murder of Steve", CASE, null, 15, null, OptionalLong.of(840_00L));
    private final CaseRecordEraser.Preview preview = new CaseRecordEraser.Preview(List.of(
            new CaseRecordErasure.Plan(ALICE, Set.of(murder.changeUuid()), List.of(murder), Set.of(), List.of(),
                    2, 0, 0L)), 0);
    private final CaseRecordEraser.Outcome outcome = new CaseRecordEraser.Outcome(1, 0, 0, List.of());

    private final RecordVoider voider = new RecordVoider(store, voids, investigations,
            mock(MurderInvestigationPersistenceService.class), records, teardown,
            eraser, published::add, Runnable::run, () -> T0 + 50_000L,
            ComponentLogger.logger("RecordVoiderOrderTest"));

    RecordVoiderOrderTest() {
        when(dhs.getUniqueId()).thenReturn(DHS);
        when(investigation.getUniqueIdentifier()).thenReturn(CASE);
        when(investigation.getPerpetrators()).thenReturn(List.of());
        when(investigations.isLive(investigation)).thenReturn(true);
        when(eraser.preview(investigation)).thenReturn(CompletableFuture.completedFuture(preview));
        when(eraser.previewCharge(record, murder.changeUuid())).thenReturn(preview);
    }

    @Test
    @DisplayName("a case void writes, unloads, tears down, erases, marks and announces")
    void aCaseVoidRunsInOrder() {
        when(store.write(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(eraser.erase(investigation)).thenReturn(CompletableFuture.completedFuture(outcome));
        when(store.markRecordsErased(any())).thenReturn(CompletableFuture.completedFuture(1));

        RecordVoider.Result result = voider.voidCase(dhs, investigation, "  Bystanders  ").join();

        assertThat(result.eraseFailure()).isNull();
        assertThat(result.outcome()).isEqualTo(outcome);
        assertThat(result.recordVoid().recordsErased()).isTrue();
        assertThat(result.recordVoid().reason()).isEqualTo("Bystanders");
        assertThat(voids.find(result.recordVoid().voidUuid())).contains(result.recordVoid());
        verify(investigations).unloadInvestigation(investigation);
        verify(teardown).tearDown(investigation);
        assertThat(published).singleElement().isInstanceOfSatisfying(CaseVoidedEvent.class, event -> {
            assertThat(event.getCaseId()).isEqualTo(CASE);
            assertThat(event.getChargesErased()).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("a case void whose write fails changes nothing else")
    void aFailedWriteStops() {
        when(store.write(any())).thenReturn(CompletableFuture.failedFuture(new IllegalStateException("db down")));

        assertThatThrownBy(() -> voider.voidCase(dhs, investigation, "Bystanders").join())
                .isInstanceOf(CompletionException.class);

        verify(investigations, never()).unloadInvestigation(any());
        verifyNoInteractions(teardown);
        verify(eraser, never()).erase(any(MurderInvestigation.class));
        assertThat(voids.all()).isEmpty();
        assertThat(published).isEmpty();
    }

    @Test
    @DisplayName("a case void whose erase fails stands, with its records not cleared")
    void aFailedEraseLeavesTheVoidUncleared() {
        when(store.write(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(eraser.erase(investigation))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("records down")));

        RecordVoider.Result result = voider.voidCase(dhs, investigation, "Bystanders").join();

        assertThat(result.eraseFailure()).hasMessage("records down");
        assertThat(result.outcome()).isNull();
        assertThat(result.recordVoid().recordsErased()).isFalse();
        assertThat(voids.isCaseVoided(CASE)).isTrue();
        verify(store, never()).markRecordsErased(any());
        assertThat(published).hasSize(1);
    }

    @Test
    @DisplayName("a case already voided is refused before anything is written")
    void anAlreadyVoidedCaseIsRefused() {
        voids.put(new RecordVoid(id("earlier"), VoidKind.CASE, CASE, T0, DHS, "Earlier", true, 0, Set.of(), 0, 0, 0L));

        assertThatThrownBy(() -> voider.voidCase(dhs, investigation, "Bystanders").join())
                .hasCauseInstanceOf(VoidRefusedException.class);
        verify(store, never()).write(any());
    }

    @Test
    @DisplayName("a charge void writes, erases the one charge, marks and announces it")
    void aChargeVoidRunsInOrder() {
        when(store.write(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(eraser.eraseCharge(record, murder.changeUuid())).thenReturn(outcome);
        when(store.markRecordsErased(any())).thenReturn(CompletableFuture.completedFuture(1));

        RecordVoider.Result result = voider.voidCharge(dhs, record, murder.changeUuid(), "Wrong suspect").join();

        assertThat(result.recordVoid().kind()).isEqualTo(VoidKind.CHARGE);
        assertThat(result.recordVoid().caseId()).isEqualTo(CASE);
        assertThat(result.recordVoid().recordsErased()).isTrue();
        verifyNoInteractions(teardown);
        assertThat(published).singleElement().isInstanceOfSatisfying(ChargeVoidedEvent.class, event -> {
            assertThat(event.getCriminal()).isEqualTo(ALICE);
            assertThat(event.getWantedPoints()).isEqualTo(2);
            assertThat(event.getCaseId()).contains(CASE);
        });
    }

    @Test
    @DisplayName("a charge with nothing to take off is refused before anything is written")
    void aChargeWithNothingIsRefused() {
        UUID other = id("other");
        when(eraser.previewCharge(record, other)).thenReturn(new CaseRecordEraser.Preview(List.of(), 0));

        assertThatThrownBy(() -> voider.voidCharge(dhs, record, other, "Wrong suspect").join())
                .hasCauseInstanceOf(VoidRefusedException.class);
        verify(store, never()).write(any());
    }

    @Test
    @DisplayName("a case no longer in play is refused before anything is written")
    void aCaseNotInPlayIsRefused() {
        when(investigations.isLive(investigation)).thenReturn(false);

        assertThat(voider.caseRefusal(investigation)).contains(VoidRefusal.CASE_NOT_LOADED);
        assertThatThrownBy(() -> voider.voidCase(dhs, investigation, "Bystanders").join())
                .hasCauseInstanceOf(VoidRefusedException.class);
        verify(store, never()).write(any());
    }

    @Test
    @DisplayName("while one action runs, any other is refused, whatever it is on")
    void oneActionRunsAtATime() {
        CompletableFuture<Void> writing = new CompletableFuture<>();
        when(store.write(any())).thenReturn(writing);

        CompletableFuture<RecordVoider.Result> first = voider.voidCase(dhs, investigation, "Bystanders");

        assertThatThrownBy(() -> voider.voidCharge(dhs, record, murder.changeUuid(), "Wrong suspect").join())
                .hasCauseInstanceOf(VoidRefusedException.class)
                .cause().satisfies(cause -> assertThat(((VoidRefusedException) cause).refusal())
                        .isEqualTo(VoidRefusal.IN_PROGRESS));

        when(eraser.erase(investigation)).thenReturn(CompletableFuture.completedFuture(outcome));
        when(store.markRecordsErased(any())).thenReturn(CompletableFuture.completedFuture(1));
        writing.complete(null);
        assertThat(first.join().eraseFailure()).isNull();

        when(store.write(any())).thenReturn(CompletableFuture.completedFuture(null));
        when(eraser.eraseCharge(record, murder.changeUuid())).thenReturn(outcome);
        assertThat(voider.voidCharge(dhs, record, murder.changeUuid(), "Wrong suspect").join().eraseFailure())
                .isNull();
    }

    @Test
    @DisplayName("clearing a charge void's records again erases its one charge")
    void clearingAChargeVoidErasesItsCharge() {
        UUID voidUuid = id("charge-void");
        voids.put(new RecordVoid(voidUuid, VoidKind.CHARGE, CASE, T0, DHS, "Wrong suspect", false, 1, Set.of(ALICE),
                0, 0, 0L));
        when(store.charges(voidUuid)).thenReturn(CompletableFuture.completedFuture(List.of(VoidedCharge.of(murder))));
        when(records.getOrCreateCriminalRecord(ALICE)).thenReturn(CompletableFuture.completedFuture(record));
        when(eraser.eraseCharge(record, murder.changeUuid())).thenReturn(outcome);
        when(store.markRecordsErased(voidUuid)).thenReturn(CompletableFuture.completedFuture(1));

        RecordVoider.Result result = voider.clearRecords(voidUuid).join();

        assertThat(result.outcome()).isEqualTo(outcome);
        assertThat(voids.find(voidUuid)).hasValueSatisfying(recordVoid -> assertThat(recordVoid.recordsErased()).isTrue());
        assertThat(published).isEmpty();
    }

    @Test
    @DisplayName("upholding a void stores who upheld it and when, and the registry holds the same")
    void upholdingMarksTheVoid() {
        UUID voidUuid = id("cleared-void");
        voids.put(new RecordVoid(voidUuid, VoidKind.CASE, CASE, T0, DHS, "Bystanders", true, 1, Set.of(ALICE),
                0, 0, 0L));
        when(store.markUpheld(voidUuid, T0 + 50_000L, DHS)).thenReturn(CompletableFuture.completedFuture(1));

        RecordVoid upheld = voider.uphold(dhs, voidUuid).join();

        assertThat(upheld.reviewedAtEpochMs()).isEqualTo(T0 + 50_000L);
        assertThat(upheld.reviewedBy()).isEqualTo(DHS);
        assertThat(voids.find(voidUuid)).contains(upheld);
        assertThat(voids.all().stream().filter(VoidShowing.TO_REVIEW::shows)).isEmpty();
    }

    @Test
    @DisplayName("a void whose records are not cleared is not upheld, and nothing is stored")
    void upholdingWaitsForTheRecords() {
        UUID voidUuid = id("uncleared-void");
        voids.put(new RecordVoid(voidUuid, VoidKind.CASE, CASE, T0, DHS, "Bystanders", false, 1, Set.of(ALICE),
                0, 0, 0L));

        assertThatThrownBy(() -> voider.uphold(dhs, voidUuid).join())
                .cause().isInstanceOfSatisfying(VoidRefusedException.class,
                        refused -> assertThat(refused.refusal()).isEqualTo(VoidRefusal.RECORDS_NOT_CLEARED));
        verify(store, never()).markUpheld(any(), anyLong(), any());
    }

    @Test
    @DisplayName("a void another reviewer upheld first is refused, and the registry is left alone")
    void upholdingTwiceIsRefused() {
        UUID voidUuid = id("raced-void");
        RecordVoid held = new RecordVoid(voidUuid, VoidKind.CASE, CASE, T0, DHS, "Bystanders", true, 1,
                Set.of(ALICE), 0, 0, 0L);
        voids.put(held);
        when(store.markUpheld(voidUuid, T0 + 50_000L, DHS)).thenReturn(CompletableFuture.completedFuture(0));

        assertThatThrownBy(() -> voider.uphold(dhs, voidUuid).join())
                .cause().isInstanceOfSatisfying(VoidRefusedException.class,
                        refused -> assertThat(refused.refusal()).isEqualTo(VoidRefusal.ALREADY_UPHELD));
        assertThat(voids.find(voidUuid)).contains(held);
    }

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }
}
