package com.minecraftcitiesnetwork.homelandsecurity.record.audit;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.MurderVictim;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightDtoImp;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Fights;
import java.util.concurrent.atomic.AtomicReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


/** What the audit reads off the wanted table before it judges anything. */
class CaseAuditorTest {

    private static final UUID CASE = id("case");
    private static final long T0 = 1_735_689_600_000L;
    private static final AttributionRule CURRENT = new AttributionRule(30_000L, 0.8D, true);

    @Test
    @DisplayName("a point somebody took back is not on record, and neither is the entry that took it")
    void aPointTakenBackIsNotCharged() {
        WantedLevelHistoryEntity kept = point(id("kept"), Players.ALICE, 0, 1, null, null);
        WantedLevelHistoryEntity removed = point(id("removed"), Players.BOB, 0, 1, null, null);
        WantedLevelHistoryEntity removal = point(id("removal"), Players.BOB, 1, 0, id("removed"), null);

        Assertions.assertThat(CaseAuditor.pointsByCase(List.of(kept, removed, removal)).get(CASE)).containsExactly(kept);
    }

    @Test
    @DisplayName("a point carries the rule it was filed under; one that carries none is judged by the rule as it stands")
    void aPointIsJudgedByItsOwnRuleWhenItHasOne() {
        WantedLevelHistoryEntity recorded = point(id("recorded"), Players.ALICE, 0, 1, null, new AttributionRule(31_000L, 0.75D, false));
        WantedLevelHistoryEntity unrecorded = point(id("unrecorded"), Players.BOB, 0, 1, null, null);

        Assertions.assertThat(CaseAuditor.filedUnder(recorded, CURRENT)).isEqualTo(new AttributionRule(31_000L, 0.75D, false));
        Assertions.assertThat(CaseAuditor.filedUnder(unrecorded, CURRENT)).isEqualTo(CURRENT);
    }

    @Test
    @DisplayName("only the award's own points are judged again: one a person filed under the case is their decision")
    void onlyTheAwardsPointsAreJudgedAgain() {
        WantedLevelHistoryEntity awarded = point(id("awarded"), Players.ALICE, 0, 1, null, null);
        WantedLevelHistoryEntity reinstated = new WantedLevelHistoryEntity(id("reinstated"), Players.BOB, T0 + 5, 0, 1, "player:Reviewer",
                "Murder of Steve", CASE, null, 15, null, 840_00L, null, null, null, null, null);

        Assertions.assertThat(CaseAuditor.isTheAwards(awarded)).isTrue();
        Assertions.assertThat(CaseAuditor.isTheAwards(reinstated)).isFalse();
    }

    @Test
    @DisplayName("a point already off the record is left out and counted as settled; a case voided whole is kept as it is")
    void aPointAlreadyOffTheRecordIsSettled() {
        CriminalRecord alices = Mockito.mock(CriminalRecord.class);
        UUID onRecord = id("on record");
        UUID cleared = id("cleared");
        CaseAuditor.Found charges = new CaseAuditor.Found(Mockito.mock(MurderInvestigation.class),
                new CaseAudit.Finding(CaseAudit.Action.VOID_CHARGES, Set.of(Players.ALICE)),
                Map.of(onRecord, Players.ALICE, cleared, Players.ALICE));
        CaseAuditor.Found wholeCase = new CaseAuditor.Found(Mockito.mock(MurderInvestigation.class),
                new CaseAudit.Finding(CaseAudit.Action.VOID_CASE, Set.of(Players.BOB)), Map.of(id("bob's"), Players.BOB));

        CaseAuditor.Report report = CaseAuditor.standing(2, List.of(charges, wholeCase), Map.of(Players.ALICE, alices),
                (record, point) -> point.equals(onRecord), Path.of("report.tsv"));

        Assertions.assertThat(report.settled()).isEqualTo(1);
        Assertions.assertThat(report.found()).hasSize(2);
        Assertions.assertThat(report.found().getFirst().points()).containsExactly(Map.entry(onRecord, Players.ALICE));
        Assertions.assertThat(report.found().get(1)).isSameAs(wholeCase);
    }

    @Test
    @DisplayName("a point whose record would not load stays on the list; a finding with nothing left on record goes")
    void aRecordThatWouldNotLoadKeepsItsPoint() {
        Map<UUID, CriminalRecord> notLoaded = new HashMap<>();
        notLoaded.put(Players.ALICE, null);
        CaseAuditor.Found unloaded = new CaseAuditor.Found(Mockito.mock(MurderInvestigation.class),
                new CaseAudit.Finding(CaseAudit.Action.VOID_CHARGES, Set.of(Players.ALICE)), Map.of(id("alice's"), Players.ALICE));
        CaseAuditor.Found allCleared = new CaseAuditor.Found(Mockito.mock(MurderInvestigation.class),
                new CaseAudit.Finding(CaseAudit.Action.VOID_CHARGES, Set.of(Players.BOB)), Map.of(id("bob's"), Players.BOB));
        notLoaded.put(Players.BOB, Mockito.mock(CriminalRecord.class));

        Assertions.assertThat(CaseAuditor.stillOnRecord(unloaded, notLoaded, (record, point) -> false)).contains(unloaded);
        Assertions.assertThat(CaseAuditor.stillOnRecord(allCleared, notLoaded, (record, point) -> false)).isEmpty();
    }

    @Test
    @DisplayName("each void starts only once the one before it has finished")
    void voidsRunOneAfterAnother() {
        List<String> started = new ArrayList<>();
        CompletableFuture<Void> first = new CompletableFuture<>();
        List<Supplier<CompletableFuture<Void>>> steps = List.of(
                () -> { started.add("first"); return first; },
                () -> { started.add("second"); return CompletableFuture.completedFuture(null); });

        CompletableFuture<Void> all = CaseAuditor.oneAfterAnother(steps);
        Assertions.assertThat(started).containsExactly("first");

        first.complete(null);
        Assertions.assertThat(started).containsExactly("first", "second");
        Assertions.assertThat(all).isCompleted();
    }

    @Test
    @DisplayName("the audit copies a case on the main thread and judges the copy on a thread of its own")
    void judgingReadsACopyAndRunsOffTheDatabaseThread() {
        FightDtoImp live = Fights.fight().melee(Players.ALICE, Players.BOB).build();
        MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);
        UUID caseId = id("copied case");
        Mockito.when(investigation.fight()).thenReturn(live);
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(caseId);
        MurderVictim victim = Mockito.mock(MurderVictim.class);
        Mockito.when(victim.uniqueIdentifier()).thenReturn(Players.BOB);
        Mockito.when(investigation.victim()).thenReturn(victim);
        Mockito.when(investigation.status()).thenReturn(InvestigationStatus.OPEN);

        CaseAuditor.Snapshot snapshot = CaseAuditor.snapshot(investigation);
        int before = snapshot.fight().attacks().size();
        live.addAttack(Fights.fight().melee(Players.BOB, Players.ALICE).build().attacks().iterator().next());

        Assertions.assertThat(snapshot.fight().attacks()).hasSize(before);
        Assertions.assertThat(snapshot.status()).isEqualTo("OPEN");

        Thread caller = Thread.currentThread();
        AtomicReference<Thread> ran = new AtomicReference<>();
        CaseAuditor.judgeOn(task -> Thread.ofVirtual().start(() -> {
            ran.set(Thread.currentThread());
            task.run();
        }), List.of(snapshot), List.of(), CURRENT).join();
        Assertions.assertThat(ran.get()).isNotNull().isNotSameAs(caller);
    }

    @Test
    @DisplayName("a case from before 2.0.0 is read with the death just before it: a told bystander who came just too late is cleared")
    void aSplitCaseIsReadWithTheOneBefore() {
        FightDtoImp alices = Fights.fight().livesNotRecorded().melee(Players.BOB, Players.ALICE)
                .told(Players.BOB, Players.ALICE, Players.CARL).melee(Players.BOB, Players.ALICE).kill(Players.BOB, Players.ALICE).build();
        FightDtoImp bobs = Fights.fight().livesNotRecorded().pause(10)
                .melee(Players.CARL, Players.BOB).kill(Players.CARL, Players.BOB).build();
        List<CaseAuditor.Snapshot> cases = List.of(
                new CaseAuditor.Snapshot(Mockito.mock(MurderInvestigation.class), id("alice's case"), Players.ALICE, alices, "SOLVED"),
                new CaseAuditor.Snapshot(Mockito.mock(MurderInvestigation.class), CASE, Players.BOB, bobs, "SOLVED"));
        List<WantedLevelHistoryEntity> carls = List.of(point(id("carl's point"), Players.CARL, 0, 1, null, null));

        Assertions.assertThat(CaseAuditor.judgeOn(Runnable::run, cases, carls, AttributionRule.DEFAULT).join())
                .singleElement()
                .satisfies(found -> Assertions.assertThat(found.finding().cleared()).containsExactly(Players.CARL));
        Assertions.assertThat(CaseAuditor.judgeOn(Runnable::run, cases.subList(1, 2), carls, AttributionRule.DEFAULT).join()).isEmpty();
    }

    @Test
    @DisplayName("the case before is looked for as far back as the rule each point was filed under reaches, its grace included")
    void theCaseBeforeIsFoundByThePointsOwnRule() {
        FightDtoImp alices = Fights.fight().livesNotRecorded().melee(Players.BOB, Players.ALICE)
                .told(Players.BOB, Players.ALICE, Players.CARL).melee(Players.BOB, Players.ALICE).kill(Players.BOB, Players.ALICE).build();
        FightDtoImp bobs = Fights.fight().livesNotRecorded().pause(10)
                .melee(Players.CARL, Players.BOB).kill(Players.CARL, Players.BOB).build();
        List<CaseAuditor.Snapshot> cases = List.of(
                new CaseAuditor.Snapshot(Mockito.mock(MurderInvestigation.class), id("alice's case"), Players.ALICE, alices, "SOLVED"),
                new CaseAuditor.Snapshot(Mockito.mock(MurderInvestigation.class), CASE, Players.BOB, bobs, "SOLVED"));
        AttributionRule shortWindow = new AttributionRule(5_000L, 0.8D, true, 10_000L);
        AttributionRule noGrace = new AttributionRule(5_000L, 0.8D, true, 0L);

        Assertions.assertThat(CaseAuditor.judgeOn(Runnable::run, cases,
                        List.of(point(id("carl's point"), Players.CARL, 0, 1, null, null)), shortWindow).join())
                .as("a grace longer than the window").singleElement()
                .satisfies(found -> Assertions.assertThat(found.finding().cleared()).containsExactly(Players.CARL));
        Assertions.assertThat(CaseAuditor.judgeOn(Runnable::run, cases,
                        List.of(point(id("carl's point"), Players.CARL, 0, 1, null, shortWindow)), noGrace).join())
                .as("filed under a grace the server has since switched off").singleElement()
                .satisfies(found -> Assertions.assertThat(found.finding().cleared()).containsExactly(Players.CARL));
    }

    private static WantedLevelHistoryEntity point(UUID change, UUID criminal, int from, int to, UUID removes, AttributionRule judged) {
        return new WantedLevelHistoryEntity(change, criminal, T0 + change.hashCode() % 1_000, from, to, "system:case-solved",
                "Murder of Steve", CASE, null, 15, removes, 840_00L,
                judged == null ? null : judged.windowMs(),
                judged == null ? null : judged.fairShareFraction(),
                judged == null ? null : judged.defendOthers(),
                judged == null ? null : judged.stepInGraceMs(),
                null);
    }

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }
}
