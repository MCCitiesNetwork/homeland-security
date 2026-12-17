package com.minecraftcitiesnetwork.homelandsecurity.database;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Plugins;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.VictimNoteConversion;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.ChargeJudgement;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelChange;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.History;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelManager;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryMapper;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryEntity;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Times;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import com.minecraftcitiesnetwork.homelandsecurity.paper.HomelandSecurity;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.ClueDiscoveryType;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressSessionDto;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.MySqlInvestigationProgressRepository;
import com.minecraftcitiesnetwork.homelandsecurity.record.CriminalRecordImp;
import com.minecraftcitiesnetwork.homelandsecurity.record.PlayerRecordManagerImp;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaptureHistoryEntity;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocationEntity;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationSessionAwardEntity;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaptureHistoryMapper;
import com.minecraftcitiesnetwork.homelandsecurity.tool.scanner.InvestigationScannerLocationMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationSessionAwardMapper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationSessionClueMapper;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.TestDatabases;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MariaDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Player records, wanted history, captures, scanners and detective progress in a real MySQL.
 * <p>
 * The tables are created the way the boot creates them, and every row is written through the
 * production mappers. What is written must read back exactly - nulls stay null, a fine of cents
 * stays that many cents, and a time stays the time it was.
 */
@Testcontainers
class RecordPersistenceIT {

    @Container
    private static final MariaDBContainer<?> MARIADB = new MariaDBContainer<>("mariadb:10.11");

    private static HomelandDatabase database;

    @BeforeAll
    static void createTables() {
        database = TestDatabases.withTables(MARIADB);
    }

    @AfterAll
    static void close() {
        database.close();
    }

    /** A manager with empty caches, so every read goes to the table. Nobody is in jail. */
    private static PlayerRecordManagerImp records() {
        HomelandSecurity plugin = Plugins.mock();
        Mockito.when(plugin.jailingManager()).thenReturn(Mockito.mock(JailingManager.class));
        return new PlayerRecordManagerImp(Mockito.mock(InvestigationManager.class), database, plugin::jailingManager);
    }

    @Test
    @DisplayName("a wanted entry reads back exactly: fine, sentence, victim and the rule it was judged by")
    void aWantedEntryRoundTrips() {
        UUID criminal = Players.named("wanted-round-trip");
        WantedLevelHistoryEntryDto charge = History.entry(Players.named("charge"), criminal,
                Times.T0 + 1_001, 2, 5, "officer:" + Players.ALICE, "Murder of Steve", Players.named("case"), "{\"points\":3}",
                47, Players.named("removed-charge"), OptionalLong.of(126_011L),
                Players.named("the-victim"), new ChargeJudgement(31_000L, 0.75D, true, 7_000L));
        WantedLevelHistoryEntryDto bare = History.entry(Players.named("bare"), criminal,
                Times.T0 + 2_002, 5, 4, null, null, null, null, null, null, OptionalLong.empty());

        PlayerRecordManagerImp writer = records();
        writer.saveWantedLevelHistoryEntry(charge).join();
        writer.saveWantedLevelHistoryEntry(bare).join();

        Collection<WantedLevelHistoryEntryDto> loaded = records().getWantedLevelHistory(criminal).join();

        Assertions.assertThat(loaded).containsExactlyInAnyOrder(charge, bare);
    }

    /** Waits until the store holds {@code count} changes for the criminal, since a filed change is saved on its own. */
    private static void awaitStoredChanges(UUID criminal, int count) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (records().getWantedLevelHistory(criminal).join().size() < count) {
            Assertions.assertThat(System.nanoTime()).as("%d changes stored within 10 seconds", count).isLessThan(deadline);
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(20));
        }
    }

    @Test
    @DisplayName("a change filed through the wanted manager stores NULL for what it was not given, and drops a charge's extras from a reduction")
    void aFiledChangeStoresNullForWhatItWasNotGiven() {
        UUID criminal = Players.named("filed-change");
        UUID caseId = Players.named("filed-case");
        UUID victim = Players.named("filed-victim");
        PlayerRecordManagerImp writer = records();
        WantedLevelManager wanted = new WantedLevelManager(criminal, 0);
        wanted.setPlayerRecordManager(writer);
        wanted.setEventPublisher(event -> { });

        wanted.recordWantedLevelChange(WantedLevelChange.of("player:Officer", 1).reason("Bare").build());
        wanted.recordWantedLevelChange(WantedLevelChange.of("system:case-solved", 3).reason("Full").investigation(caseId)
                .metadata("Victim: Steve").sentenceMinutes(45).fineCents(126_011L).victim(victim)
                .judgedBy(new ChargeJudgement(31_000L, 0.75D, true, 7_000L)).build());
        wanted.recordWantedLevelChange(WantedLevelChange.of("admin:console", -2).reason("Reduced").sentenceMinutes(30)
                .fineCents(500L).victim(victim).judgedBy(new ChargeJudgement(1L, 0.5D, false, 9_000L)).build());
        writer.saveCriminalRecord(new CriminalRecordImp(criminal, Times.T0, 2, Mockito.mock(InvestigationManager.class))).join();
        awaitStoredChanges(criminal, 3);

        Map<String, WantedLevelHistoryEntity> byReason = new HashMap<>();
        database.query(WantedLevelHistoryMapper.class, mapper -> mapper.selectByCriminal(criminal)).join()
                .forEach(row -> byReason.put(row.reason(), row));

        WantedLevelHistoryEntity bare = byReason.get("Bare");
        Assertions.assertThat(bare.actorIdentifier()).isEqualTo("player:Officer");
        Assertions.assertThat(bare.investigationUniqueIdentifier()).isNull();
        Assertions.assertThat(bare.metadata()).isNull();
        Assertions.assertThat(bare.sentenceMinutes()).isNull();
        Assertions.assertThat(bare.removesChangeUuid()).isNull();
        Assertions.assertThat(bare.fineCents()).isNull();
        Assertions.assertThat(bare.judgedWindowMs()).isNull();
        Assertions.assertThat(bare.judgedShare()).isNull();
        Assertions.assertThat(bare.judgedDefendOthers()).isNull();
        Assertions.assertThat(bare.judgedStepInGraceMs()).isNull();
        Assertions.assertThat(bare.victimUniqueIdentifier()).isNull();

        WantedLevelHistoryEntity full = byReason.get("Full");
        Assertions.assertThat(full.investigationUniqueIdentifier()).isEqualTo(caseId);
        Assertions.assertThat(full.metadata()).isEqualTo("Victim: Steve");
        Assertions.assertThat(full.sentenceMinutes()).isEqualTo(45);
        Assertions.assertThat(full.fineCents()).isEqualTo(126_011L);
        Assertions.assertThat(full.victimUniqueIdentifier()).isEqualTo(victim);
        Assertions.assertThat(full.judgedWindowMs()).isEqualTo(31_000L);
        Assertions.assertThat(full.judgedShare()).isEqualTo(0.75D);
        Assertions.assertThat(full.judgedDefendOthers()).isTrue();
        Assertions.assertThat(full.judgedStepInGraceMs()).isEqualTo(7_000L);
        Assertions.assertThat(full.judgement()).contains(new ChargeJudgement(31_000L, 0.75D, true, 7_000L));

        WantedLevelHistoryEntity reduced = byReason.get("Reduced");
        Assertions.assertThat(reduced.sentenceMinutes()).as("a reduction is not a charge").isNull();
        Assertions.assertThat(reduced.fineCents()).isNull();
        Assertions.assertThat(reduced.victimUniqueIdentifier()).isNull();
        Assertions.assertThat(reduced.judgedWindowMs()).isNull();
        Assertions.assertThat(reduced.judgedShare()).isNull();
        Assertions.assertThat(reduced.judgedDefendOthers()).isNull();
        Assertions.assertThat(reduced.judgedStepInGraceMs()).isNull();
    }

    @Test
    @DisplayName("a victim stored as a name becomes an account once, and a name nobody owns keeps its note")
    void aVictimStoredAsANameIsConvertedOnce() {
        UUID criminal = Players.named("victim-conversion");
        UUID steve = Players.named("steve-the-victim");
        PlayerRecordManagerImp writer = records();
        writer.saveWantedLevelHistoryEntry(History.entry(Players.named("robbery-1"), criminal,
                Times.T0 + 31_001, 0, 1, "player:Officer", "Bank robbery", null, "Victim: Steve", 5, null, OptionalLong.empty())).join();
        writer.saveWantedLevelHistoryEntry(History.entry(Players.named("robbery-2"), criminal,
                Times.T0 + 32_002, 1, 2, "player:Officer", "ATM robbery", null, "Victim: Steve", 6, null, OptionalLong.empty())).join();
        writer.saveWantedLevelHistoryEntry(History.entry(Players.named("assault"), criminal,
                Times.T0 + 33_003, 2, 3, "player:Officer", "Assault", null, "Victim: Nobody_Now", 7, null, OptionalLong.empty())).join();
        writer.saveWantedLevelHistoryEntry(History.entry(Players.named("noted"), criminal,
                Times.T0 + 34_004, 3, 4, "player:Officer", "Trespass", null, "Seen on camera", 8, null, OptionalLong.empty())).join();

        List<String> asked = new ArrayList<>();
        Map<String, UUID> told = new HashMap<>();
        VictimNoteConversion conversion = new VictimNoteConversion(database, name -> {
            asked.add(name);
            return CompletableFuture.completedFuture("Steve".equals(name) ? Optional.of(steve) : Optional.empty());
        }, converted -> told.put(converted.note(), converted.victim()), TestDatabases.logger());

        VictimNoteConversion.Result first = conversion.run().join();
        Assertions.assertThat(first.converted()).containsExactly("Steve");
        Assertions.assertThat(first.unowned()).containsExactly("Nobody_Now");
        Assertions.assertThat(told).as("the records in memory are told what the table now holds").containsExactly(Map.entry("Victim: Steve", steve));
        Assertions.assertThat(asked).as("one lookup a name, not one a point").containsExactlyInAnyOrder("Steve", "Nobody_Now");

        Map<UUID, WantedLevelHistoryEntryDto> stored = new HashMap<>();
        records().getWantedLevelHistory(criminal).join().forEach(entry -> stored.put(entry.changeUuid(), entry));
        Assertions.assertThat(stored.get(Players.named("robbery-1")).victimUniqueIdentifier()).contains(steve);
        Assertions.assertThat(stored.get(Players.named("robbery-1")).metadata())
                .as("the name as it was filed stays, without its label, for when the account's name cannot be found")
                .contains("Steve");
        Assertions.assertThat(stored.get(Players.named("robbery-2")).victimUniqueIdentifier()).contains(steve);
        Assertions.assertThat(stored.get(Players.named("assault")).victimUniqueIdentifier()).isEmpty();
        Assertions.assertThat(stored.get(Players.named("assault")).metadata()).contains("Victim: Nobody_Now");
        Assertions.assertThat(stored.get(Players.named("noted")).metadata()).as("a note that names no victim is left alone")
                .contains("Seen on camera");

        asked.clear();
        VictimNoteConversion.Result second = conversion.run().join();
        Assertions.assertThat(second.converted()).isEmpty();
        Assertions.assertThat(asked).as("only what is still a name is asked about again").containsExactly("Nobody_Now");
    }

    @Test
    @DisplayName("saving a wanted entry again replaces it, and erasing deletes only the named ones")
    void aWantedEntryUpdatesInPlaceAndErases() {
        UUID criminal = Players.named("wanted-update");
        WantedLevelHistoryEntryDto first = History.entry(Players.named("update-charge"), criminal,
                Times.T0 + 3_003, 0, 1, "officer", "Trespass", null, null, 5, null, OptionalLong.of(6_007L));
        WantedLevelHistoryEntryDto kept = History.entry(Players.named("kept-charge"), criminal,
                Times.T0 + 4_004, 1, 2, "officer", "Theft", null, null, 8, null, OptionalLong.of(9_009L));
        WantedLevelHistoryEntryDto revised = History.entry(first.changeUuid(), criminal,
                Times.T0 + 3_333, 0, 3, "admin", "Armed trespass", Players.named("revised-case"), "{}", 11, null,
                OptionalLong.of(12_013L));

        PlayerRecordManagerImp writer = records();
        writer.saveWantedLevelHistoryEntry(first).join();
        writer.saveWantedLevelHistoryEntry(kept).join();
        writer.saveWantedLevelHistoryEntry(revised).join();
        Assertions.assertThat(records().getWantedLevelHistory(criminal).join()).containsExactlyInAnyOrder(revised, kept);

        writer.eraseWantedHistoryEntries(criminal, Set.of(first.changeUuid())).join();
        Assertions.assertThat(records().getWantedLevelHistory(criminal).join()).containsExactly(kept);
    }

    @Test
    @DisplayName("the players with entries filed under a case are found from the table")
    void playersWithEntriesForACase() {
        UUID caseId = Players.named("erasure-case");
        PlayerRecordManagerImp writer = records();
        writer.saveWantedLevelHistoryEntry(History.entry(Players.named("case-carl"), Players.CARL,
                Times.T0 + 5_005, 0, 1, null, null, caseId, null, null, null, OptionalLong.empty())).join();
        writer.saveWantedLevelHistoryEntry(History.entry(Players.named("case-dana"), Players.DANA,
                Times.T0 + 6_006, 0, 1, null, null, caseId, null, null, null, OptionalLong.empty())).join();
        writer.saveWantedLevelHistoryEntry(History.entry(Players.named("other-case-bob"), Players.BOB,
                Times.T0 + 7_007, 0, 1, null, null, Players.named("other-case"), null, null, null, OptionalLong.empty())).join();

        Assertions.assertThat(records().findPlayersWithEntriesFor(caseId).join()).containsExactlyInAnyOrder(Players.CARL, Players.DANA);
    }

    @Test
    @DisplayName("a capture reads back exactly, and saving it again replaces the row")
    void aCaptureRoundTrips() {
        UUID criminal = Players.named("captured");
        CaptureHistoryEntity capture = new CaptureHistoryEntity(Players.named("capture"), criminal, Times.T0 + 8_008, 4, Players.ALICE,
                "{\"jail\":\"north\"}");
        CaptureHistoryEntity bare = new CaptureHistoryEntity(Players.named("bare-capture"), criminal, Times.T0 + 9_009, 2, Players.BOB, null);
        CaptureHistoryEntity recaptured = new CaptureHistoryEntity(capture.captureUuid(), criminal, Times.T0 + 8_888, 6, Players.CARL,
                "{\"jail\":\"south\"}");

        database.update(CaptureHistoryMapper.class, mapper -> {
            mapper.upsert(capture);
            mapper.upsert(bare);
        }).join();
        Assertions.assertThat(database.query(CaptureHistoryMapper.class, mapper -> mapper.selectByCriminal(criminal)).join())
                .containsExactlyInAnyOrder(capture, bare);

        database.update(CaptureHistoryMapper.class, mapper -> mapper.upsert(recaptured)).join();
        Assertions.assertThat(database.query(CaptureHistoryMapper.class, mapper -> mapper.selectByCriminal(criminal)).join())
                .containsExactlyInAnyOrder(recaptured, bare);
    }

    @Test
    @DisplayName("police and criminal records read back, and only wanted ones are listed as wanted")
    void playerRecordsRoundTrip() {
        PlayerRecordManagerImp writer = records();
        UUID officer = Players.named("officer-record");
        writer.savePoliceRecord(writer.getOrCreatePoliceRecord(officer).join()).join();

        UUID clean = Players.named("clean-criminal");
        UUID wanted = Players.named("wanted-criminal");
        writer.getOrCreateCriminalRecord(clean).join();
        writer.saveCriminalRecord(new CriminalRecordImp(wanted, Times.T0 + 21_021, 3, Mockito.mock(InvestigationManager.class))).join();
        writer.saveWantedLevelHistoryEntry(History.entry(Players.named("wanted-charge"), wanted,
                Times.T0 + 22_022, 0, 3, "officer", "Arson", null, null, 9, null, OptionalLong.of(1_260L))).join();

        PlayerRecordManagerImp reader = records();
        Assertions.assertThat(reader.findPoliceRecord(officer).join())
                .hasValueSatisfying(record -> Assertions.assertThat(record.ownerUniqueIdentifier()).isEqualTo(officer));
        Assertions.assertThat(reader.findPoliceRecord(Players.named("never-an-officer")).join()).isEmpty();

        List<CriminalRecord> listed = reader.findWantedCriminalRecords().join();
        Assertions.assertThat(listed).extracting(CriminalRecord::ownerUniqueIdentifier).containsExactly(wanted);
        CriminalRecord record = listed.getFirst();
        Assertions.assertThat(record.wantedLevel()).isEqualTo(3);
        Assertions.assertThat(record.createdAtEpochMs()).isEqualTo(Times.T0 + 21_021);
        Assertions.assertThat(record.wantedLevelHistory()).extracting(WantedLevelHistoryEntryDto::changeUuid)
                .containsExactly(Players.named("wanted-charge"));

        Assertions.assertThat(records().findCriminalRecord(clean).join())
                .hasValueSatisfying(found -> Assertions.assertThat(found.wantedLevel()).isZero());

        // Once loaded, the reader's cache answers: a row written behind its back is not read again.
        writer.saveCriminalRecord(new CriminalRecordImp(Players.named("wanted-later"), Times.T0 + 23_023, 2,
                Mockito.mock(InvestigationManager.class))).join();
        Assertions.assertThat(reader.findWantedCriminalRecords().join())
                .extracting(CriminalRecord::ownerUniqueIdentifier).containsExactly(wanted);
    }

    @Test
    @DisplayName("two reads of one record that overlap hand back the same object, the one cached")
    void overlappingReadsOfARecordLeaveOneObject() {
        UUID criminal = Players.named("read-twice");
        records().saveCriminalRecord(new CriminalRecordImp(criminal, Times.T0 + 24_024, 0,
                Mockito.mock(InvestigationManager.class))).join();

        PlayerRecordManagerImp reader = records();
        // Both start before either has cached anything, so each builds a record of its own.
        CompletableFuture<Optional<CriminalRecord>> first = reader.findCriminalRecord(criminal);
        CompletableFuture<Optional<CriminalRecord>> second = reader.findCriminalRecord(criminal);
        CriminalRecord kept = reader.getOrCreateCriminalRecord(Players.named("read-twice-new")).join();

        Assertions.assertThat(first.join()).containsSame(second.join().orElseThrow());
        Assertions.assertThat(reader.getCachedCriminalRecord(criminal)).containsSame(first.join().orElseThrow());
        Assertions.assertThat(reader.getCachedCriminalRecord(kept.ownerUniqueIdentifier())).containsSame(kept);
    }

    @Test
    @DisplayName("a scanner is found where it was registered and removed from exactly that block")
    void scannerLocationsRoundTrip() {
        UUID world = Players.named("scanner-world");
        InvestigationScannerLocationEntity here = new InvestigationScannerLocationEntity(Players.named("scanner-a"), 101, 64, -203, world);
        InvestigationScannerLocationEntity there = new InvestigationScannerLocationEntity(Players.named("scanner-b"), -55, 70, 9, world);
        database.update(InvestigationScannerLocationMapper.class, mapper -> {
            mapper.insert(here);
            mapper.insert(there);
        }).join();

        Assertions.assertThat(database.query(InvestigationScannerLocationMapper.class, InvestigationScannerLocationMapper::selectAll).join())
                .contains(here, there);

        int deleted = database.query(InvestigationScannerLocationMapper.class, mapper -> mapper.deleteAt(world, 101, 64, -203)).join();
        int missed = database.query(InvestigationScannerLocationMapper.class, mapper -> mapper.deleteAt(world, 101, 64, -204)).join();

        Assertions.assertThat(deleted).isEqualTo(1);
        Assertions.assertThat(missed).isZero();
        Assertions.assertThat(database.query(InvestigationScannerLocationMapper.class, InvestigationScannerLocationMapper::selectAll).join())
                .contains(there).doesNotContain(here);
    }

    @Test
    @DisplayName("a scanner row with a NULL coordinate or world is refused, so no row can fail a read")
    void aScannerRowWithANullIsRefused() throws Exception {
        UUID world = Players.named("null-scanner-world");
        UUID whole = Players.named("null-scanner-whole");
        database.update(InvestigationScannerLocationMapper.class,
                mapper -> mapper.insert(new InvestigationScannerLocationEntity(whole, 7, 8, 9, world))).join();
        List<String> values = List.of("NULL, 2, 3, '" + world + "'", "1, NULL, 3, '" + world + "'",
                "1, 2, NULL, '" + world + "'", "1, 2, 3, NULL");
        try (Connection connection = database.dataSource().getConnection(); Statement statement = connection.createStatement()) {
            for (String row : values) {
                Assertions.assertThatThrownBy(() -> statement.execute("INSERT INTO `InvestigationScannerLocation`"
                        + " (`uniqueIdentifier`, `xCoordinate`, `yCoordinate`, `zCoordinate`, `worldUniqueIdentifier`)"
                        + " VALUES ('" + Players.named("null-scanner-" + row) + "', " + row + ")"))
                        .as(row).isInstanceOfSatisfying(SQLException.class, failure -> Assertions.assertThat(failure.getErrorCode())
                                .as("MariaDB's \"Column cannot be null\"").isEqualTo(SchemaRequiredColumnsIT.NULL_REFUSED));
            }
        }

        Assertions.assertThat(database.query(InvestigationScannerLocationMapper.class, InvestigationScannerLocationMapper::selectAll).join())
                .contains(new InvestigationScannerLocationEntity(whole, 7, 8, 9, world));
    }

    @Test
    @DisplayName("a progress session reads back with its brushed and scanned clues, singly and in bulk")
    void aProgressSessionRoundTrips() {
        MySqlInvestigationProgressRepository progress = new MySqlInvestigationProgressRepository(database);
        UUID caseA = Players.named("progress-case-a");
        UUID caseB = Players.named("progress-case-b");
        UUID brushed = Players.named("clue-brushed");
        UUID both = Players.named("clue-both");
        InvestigationProgressSessionDto open = new InvestigationProgressSessionDto(Players.named("session-open"), caseA, Players.ALICE,
                37, 4, Set.of(brushed, both), Set.of(both), "ACTIVE", Times.T0 + 10_010, Times.T0 + 11_011, OptionalLong.empty());
        InvestigationProgressSessionDto closed = new InvestigationProgressSessionDto(Players.named("session-closed"), caseB, Players.BOB,
                12, 1, Set.of(), Set.of(Players.named("clue-scanned")), "COMPLETED", Times.T0 + 12_012, Times.T0 + 13_013, OptionalLong.of(Times.T0 + 14_014));

        progress.saveSession(open).join();
        progress.saveSession(open).join();
        progress.saveSession(closed).join();
        progress.saveClueDiscovery(open.sessionId(), brushed, ClueDiscoveryType.BRUSHED, Times.T0).join();

        Assertions.assertThat(progress.loadSession(open.sessionId()).join()).contains(open);
        Assertions.assertThat(progress.loadSession(Players.named("no-session")).join()).isEqualTo(Optional.empty());
        Assertions.assertThat(progress.listByInvestigations(List.of(caseA, caseB, Players.named("no-case"))).join())
                .containsExactlyInAnyOrder(open, closed);
        Assertions.assertThat(database.query(InvestigationSessionClueMapper.class,
                mapper -> mapper.selectBySession(open.sessionId())).join())
                .as("saving twice adds no clue twice")
                .hasSize(3);
    }

    @Test
    @DisplayName("a clue discovery is added once per type, and the boot reads only sessions that have not ended")
    void clueDiscoveriesAndActiveSessions() {
        MySqlInvestigationProgressRepository progress = new MySqlInvestigationProgressRepository(database);
        UUID caseId = Players.named("active-case");
        UUID clue = Players.named("discovered-clue");
        InvestigationProgressSessionDto running = new InvestigationProgressSessionDto(Players.named("running-session"), caseId,
                Players.ALICE, 21, 2, Set.of(), Set.of(), "RUNNING", Times.T0 + 21_021, Times.T0 + 22_022, OptionalLong.empty());
        InvestigationProgressSessionDto paused = new InvestigationProgressSessionDto(Players.named("paused-session"), caseId,
                Players.BOB, 22, 3, Set.of(), Set.of(), "PAUSED", Times.T0 + 23_023, Times.T0 + 24_024, OptionalLong.empty());
        // Not one of the ended names, so the manager restores it as running: the query must keep it.
        InvestigationProgressSessionDto oddlyCased = new InvestigationProgressSessionDto(Players.named("odd-session"), caseId,
                Players.CARL, 23, 4, Set.of(), Set.of(), "completed", Times.T0 + 25_025, Times.T0 + 26_026, OptionalLong.empty());
        progress.saveSession(running).join();
        progress.saveSession(paused).join();
        progress.saveSession(oddlyCased).join();
        for (String ended : List.of("COMPLETED", "CANCELLED", "TIMED_OUT")) {
            progress.saveSession(new InvestigationProgressSessionDto(Players.named("ended-" + ended), caseId, Players.DANA,
                    1, 0, Set.of(), Set.of(), ended, Times.T0 + 27_027, Times.T0 + 28_028, OptionalLong.of(Times.T0 + 29_029))).join();
        }

        progress.saveClueDiscovery(running.sessionId(), clue, ClueDiscoveryType.BRUSHED, Times.T0 + 30_030).join();
        progress.saveClueDiscovery(running.sessionId(), clue, ClueDiscoveryType.BRUSHED, Times.T0 + 31_031).join();
        progress.saveClueDiscovery(running.sessionId(), clue, ClueDiscoveryType.SCANNED, Times.T0 + 32_032).join();
        progress.saveClueDiscovery(paused.sessionId(), clue, ClueDiscoveryType.SCANNED, Times.T0 + 33_033).join();

        Assertions.assertThat(database.query(InvestigationSessionClueMapper.class,
                mapper -> mapper.selectBySession(running.sessionId())).join())
                .as("one row per type, the first discovery's time kept")
                .extracting(row -> row.discoveryType(), row -> row.discoveredAtEpochMs())
                .containsExactlyInAnyOrder(Assertions.tuple("BRUSHED", Times.T0 + 30_030), Assertions.tuple("SCANNED", Times.T0 + 32_032));
        Assertions.assertThat(progress.listActiveByInvestigations(List.of(caseId)).join())
                .extracting(InvestigationProgressSessionDto::sessionId)
                .containsExactlyInAnyOrder(running.sessionId(), paused.sessionId(), oddlyCased.sessionId());
        Assertions.assertThat(progress.listByInvestigations(List.of(caseId)).join()).hasSize(6);
    }

    @Test
    @DisplayName("deleting a case's progress takes its sessions, clues and awards, and nothing else")
    void deletingACasesProgress() {
        MySqlInvestigationProgressRepository progress = new MySqlInvestigationProgressRepository(database);
        UUID doomed = Players.named("doomed-case");
        UUID spared = Players.named("spared-case");
        InvestigationProgressSessionDto gone = new InvestigationProgressSessionDto(Players.named("doomed-session"), doomed, Players.CARL,
                5, 1, Set.of(Players.named("doomed-clue")), Set.of(), "ACTIVE", Times.T0 + 15_015, Times.T0 + 16_016, OptionalLong.empty());
        InvestigationProgressSessionDto kept = new InvestigationProgressSessionDto(Players.named("spared-session"), spared, Players.DANA,
                6, 1, Set.of(Players.named("spared-clue")), Set.of(), "ACTIVE", Times.T0 + 17_017, Times.T0 + 18_018, OptionalLong.empty());
        progress.saveSession(gone).join();
        progress.saveSession(kept).join();
        progress.logAward(gone.sessionId(), 3, "Found the weapon", Times.T0 + 19_019).join();
        progress.logAward(kept.sessionId(), 4, null, Times.T0 + 20_020).join();

        progress.deleteByInvestigation(doomed).join();

        Assertions.assertThat(progress.listByInvestigation(doomed).join()).isEmpty();
        Assertions.assertThat(progress.listByInvestigation(spared).join()).containsExactly(kept);
        Assertions.assertThat(awardsOf(gone.sessionId())).isEmpty();
        Assertions.assertThat(awardsOf(kept.sessionId()))
                .extracting(InvestigationSessionAwardEntity::amount, InvestigationSessionAwardEntity::reason,
                        InvestigationSessionAwardEntity::awardedAtEpochMs)
                .containsExactly(Assertions.tuple(4, null, Times.T0 + 20_020));

        Assertions.assertThat(progress.deleteSession(kept.sessionId()).join()).isTrue();
        Assertions.assertThat(progress.deleteSession(kept.sessionId()).join()).isFalse();
        Assertions.assertThat(awardsOf(kept.sessionId())).isEmpty();
    }

    @Test
    @DisplayName("a clue a session no longer counts as brushed is gone from the database too, and a scan of it stays")
    void aClueTakenBackIsNoLongerStoredAsBrushed() {
        MySqlInvestigationProgressRepository progress = new MySqlInvestigationProgressRepository(database);
        UUID caseId = Players.named("taken-back-case");
        UUID takenBack = Players.named("taken-back-clue");
        UUID kept = Players.named("kept-clue");
        InvestigationProgressSessionDto brushedBoth = new InvestigationProgressSessionDto(Players.named("taken-back-session"), caseId,
                Players.ALICE, 41, 2, Set.of(takenBack, kept), Set.of(takenBack), "ACTIVE", Times.T0 + 41_041, Times.T0 + 42_042,
                OptionalLong.empty());
        InvestigationProgressSessionDto afterCancel = new InvestigationProgressSessionDto(brushedBoth.sessionId(), caseId,
                Players.ALICE, 41, 1, Set.of(kept), Set.of(takenBack), "CANCELLED", Times.T0 + 41_041, Times.T0 + 43_043,
                OptionalLong.of(Times.T0 + 43_043));

        progress.saveSession(brushedBoth).join();
        progress.saveSession(afterCancel).join();

        Assertions.assertThat(progress.loadSession(brushedBoth.sessionId()).join()).contains(afterCancel);
        Assertions.assertThat(database.query(InvestigationSessionClueMapper.class,
                mapper -> mapper.selectBySession(brushedBoth.sessionId())).join())
                .extracting(row -> row.clueId(), row -> row.discoveryType())
                .containsExactlyInAnyOrder(Assertions.tuple(kept, "BRUSHED"), Assertions.tuple(takenBack, "SCANNED"));
    }

    @Test
    @DisplayName("clues taken back are written with an award row each while the session is stored, and write nothing once the case's progress is deleted")
    void aTakeBackWritesOnlyAStoredSession() {
        MySqlInvestigationProgressRepository progress = new MySqlInvestigationProgressRepository(database);
        UUID caseId = Players.named("cold-case");
        UUID takenBack = Players.named("cold-clue");
        UUID alsoTakenBack = Players.named("cold-clue-two");
        InvestigationProgressSessionDto brushed = new InvestigationProgressSessionDto(Players.named("cold-session"), caseId,
                Players.BOB, 24, 2, Set.of(takenBack, alsoTakenBack), Set.of(), "RUNNING", Times.T0 + 51_051, Times.T0 + 52_052,
                OptionalLong.empty());
        InvestigationProgressSessionDto afterTakeBack = new InvestigationProgressSessionDto(brushed.sessionId(), caseId,
                Players.BOB, 8, 0, Set.of(), Set.of(), "RUNNING", Times.T0 + 51_051, Times.T0 + 53_053, OptionalLong.empty());
        progress.saveSession(brushed).join();

        Assertions.assertThat(progress.saveSessionIfStored(afterTakeBack, List.of(-8, -8), "clue_taken_back").join()).isTrue();
        Assertions.assertThat(progress.loadSession(brushed.sessionId()).join()).contains(afterTakeBack);
        Assertions.assertThat(awardsOf(brushed.sessionId()))
                .extracting(InvestigationSessionAwardEntity::amount, InvestigationSessionAwardEntity::reason,
                        InvestigationSessionAwardEntity::awardedAtEpochMs)
                .containsExactly(Assertions.tuple(-8, "clue_taken_back", Times.T0 + 53_053),
                        Assertions.tuple(-8, "clue_taken_back", Times.T0 + 53_053));

        progress.deleteByInvestigation(caseId).join();

        Assertions.assertThat(progress.saveSessionIfStored(afterTakeBack, List.of(-8), "clue_taken_back").join()).isFalse();
        Assertions.assertThat(progress.loadSession(brushed.sessionId()).join()).isEmpty();
        Assertions.assertThat(progress.listByInvestigation(caseId).join()).isEmpty();
        Assertions.assertThat(awardsOf(brushed.sessionId())).isEmpty();
    }

    private static List<InvestigationSessionAwardEntity> awardsOf(UUID session) {
        return new ArrayList<>(database.query(InvestigationSessionAwardMapper.class,
                mapper -> mapper.selectBySession(session)).join());
    }
}
