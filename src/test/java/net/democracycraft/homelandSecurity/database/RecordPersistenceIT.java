package net.democracycraft.homelandSecurity.database;

import static net.democracycraft.homelandSecurity.fixtures.Players.ALICE;
import static net.democracycraft.homelandSecurity.fixtures.Players.BOB;
import static net.democracycraft.homelandSecurity.fixtures.Players.CARL;
import static net.democracycraft.homelandSecurity.fixtures.Players.DANA;
import static net.democracycraft.homelandSecurity.fixtures.Players.named;
import static net.democracycraft.homelandSecurity.fixtures.Times.T0;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.service.dto.ClueDiscoveryType;
import net.democracycraft.homelandSecurity.api.service.dto.InvestigationProgressSessionDto;
import net.democracycraft.homelandSecurity.internal.data.record.WantedLevelHistoryEntryDtoImp;
import net.democracycraft.homelandSecurity.internal.data.repository.MySqlInvestigationProgressRepository;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CriminalRecordImp;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.management.PlayerRecordManagerImp;
import net.democracycraft.homelandSecurity.internal.util.database.HomelandDatabase;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaptureHistoryRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationScannerLocationRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationSessionAwardRow;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.CaptureHistoryMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationScannerLocationMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationSessionAwardMapper;
import net.democracycraft.homelandSecurity.internal.util.database.mapper.InvestigationSessionClueMapper;
import net.democracycraft.homelandSecurity.fixtures.TestDatabases;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Player records, wanted history, captures, scanners and detective progress in a real MySQL.
 * <p>
 * The tables are created the way the boot creates them, and every row is written through the
 * production mappers. What is written must read back exactly - nulls stay null, a fine of cents
 * stays that many cents, and a time stays the time it was.
 */
@Testcontainers(disabledWithoutDocker = true)
class RecordPersistenceIT {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4");

    private static HomelandDatabase database;

    @BeforeAll
    static void createTables() {
        database = TestDatabases.withTables(MYSQL);
    }

    @AfterAll
    static void close() {
        database.close();
    }

    /** A manager with empty caches, so every read goes to the table. Nobody is in jail. */
    private static PlayerRecordManagerImp records() {
        HomelandSecurity plugin = mock(HomelandSecurity.class);
        when(plugin.getJailingManager()).thenReturn(mock(JailingManager.class));
        return new PlayerRecordManagerImp(mock(InvestigationManager.class), database, plugin);
    }

    @Test
    @DisplayName("a wanted entry reads back exactly, fine, sentence and all")
    void aWantedEntryRoundTrips() {
        UUID criminal = named("wanted-round-trip");
        WantedLevelHistoryEntryDto charge = new WantedLevelHistoryEntryDtoImp(named("charge"), criminal,
                T0 + 1_001, 2, 5, "officer:" + ALICE, "Murder of Steve", named("case"), "{\"points\":3}",
                47, named("removed-charge"), OptionalLong.of(126_011L));
        WantedLevelHistoryEntryDto bare = new WantedLevelHistoryEntryDtoImp(named("bare"), criminal,
                T0 + 2_002, 5, 4, null, null, null, null, null, null, OptionalLong.empty());

        PlayerRecordManagerImp writer = records();
        writer.saveWantedLevelHistoryEntry(charge).join();
        writer.saveWantedLevelHistoryEntry(bare).join();

        Collection<WantedLevelHistoryEntryDto> loaded = records().getWantedLevelHistory(criminal).join();

        assertThat(loaded).containsExactlyInAnyOrder(charge, bare);
    }

    @Test
    @DisplayName("saving a wanted entry again replaces it, and erasing deletes only the named ones")
    void aWantedEntryUpdatesInPlaceAndErases() {
        UUID criminal = named("wanted-update");
        WantedLevelHistoryEntryDto first = new WantedLevelHistoryEntryDtoImp(named("update-charge"), criminal,
                T0 + 3_003, 0, 1, "officer", "Trespass", null, null, 5, null, OptionalLong.of(6_007L));
        WantedLevelHistoryEntryDto kept = new WantedLevelHistoryEntryDtoImp(named("kept-charge"), criminal,
                T0 + 4_004, 1, 2, "officer", "Theft", null, null, 8, null, OptionalLong.of(9_009L));
        WantedLevelHistoryEntryDto revised = new WantedLevelHistoryEntryDtoImp(first.changeUuid(), criminal,
                T0 + 3_333, 0, 3, "admin", "Armed trespass", named("revised-case"), "{}", 11, null,
                OptionalLong.of(12_013L));

        PlayerRecordManagerImp writer = records();
        writer.saveWantedLevelHistoryEntry(first).join();
        writer.saveWantedLevelHistoryEntry(kept).join();
        writer.saveWantedLevelHistoryEntry(revised).join();
        assertThat(records().getWantedLevelHistory(criminal).join()).containsExactlyInAnyOrder(revised, kept);

        writer.eraseWantedHistoryEntries(criminal, Set.of(first.changeUuid())).join();
        assertThat(records().getWantedLevelHistory(criminal).join()).containsExactly(kept);
    }

    @Test
    @DisplayName("the players with entries filed under a case are found from the table")
    void playersWithEntriesForACase() {
        UUID caseId = named("erasure-case");
        PlayerRecordManagerImp writer = records();
        writer.saveWantedLevelHistoryEntry(new WantedLevelHistoryEntryDtoImp(named("case-carl"), CARL,
                T0 + 5_005, 0, 1, null, null, caseId, null, null, null, OptionalLong.empty())).join();
        writer.saveWantedLevelHistoryEntry(new WantedLevelHistoryEntryDtoImp(named("case-dana"), DANA,
                T0 + 6_006, 0, 1, null, null, caseId, null, null, null, OptionalLong.empty())).join();
        writer.saveWantedLevelHistoryEntry(new WantedLevelHistoryEntryDtoImp(named("other-case-bob"), BOB,
                T0 + 7_007, 0, 1, null, null, named("other-case"), null, null, null, OptionalLong.empty())).join();

        assertThat(records().findPlayersWithEntriesFor(caseId).join()).containsExactlyInAnyOrder(CARL, DANA);
    }

    @Test
    @DisplayName("a capture reads back exactly, and saving it again replaces the row")
    void aCaptureRoundTrips() {
        UUID criminal = named("captured");
        CaptureHistoryRow capture = new CaptureHistoryRow(named("capture"), criminal, T0 + 8_008, 4, ALICE,
                "{\"jail\":\"north\"}");
        CaptureHistoryRow bare = new CaptureHistoryRow(named("bare-capture"), criminal, T0 + 9_009, 2, BOB, null);
        CaptureHistoryRow recaptured = new CaptureHistoryRow(capture.captureUuid(), criminal, T0 + 8_888, 6, CARL,
                "{\"jail\":\"south\"}");

        database.update(CaptureHistoryMapper.class, mapper -> {
            mapper.upsert(capture);
            mapper.upsert(bare);
        }).join();
        assertThat(database.query(CaptureHistoryMapper.class, mapper -> mapper.selectByCriminal(criminal)).join())
                .containsExactlyInAnyOrder(capture, bare);

        database.update(CaptureHistoryMapper.class, mapper -> mapper.upsert(recaptured)).join();
        assertThat(database.query(CaptureHistoryMapper.class, mapper -> mapper.selectByCriminal(criminal)).join())
                .containsExactlyInAnyOrder(recaptured, bare);
    }

    @Test
    @DisplayName("police and criminal records read back, and only wanted ones are listed as wanted")
    void playerRecordsRoundTrip() {
        PlayerRecordManagerImp writer = records();
        UUID officer = named("officer-record");
        writer.savePoliceRecord(writer.getOrCreatePoliceRecord(officer).join()).join();

        UUID clean = named("clean-criminal");
        UUID wanted = named("wanted-criminal");
        writer.getOrCreateCriminalRecord(clean).join();
        writer.saveCriminalRecord(new CriminalRecordImp(wanted, T0 + 21_021, 3, mock(InvestigationManager.class))).join();
        writer.saveWantedLevelHistoryEntry(new WantedLevelHistoryEntryDtoImp(named("wanted-charge"), wanted,
                T0 + 22_022, 0, 3, "officer", "Arson", null, null, 9, null, OptionalLong.of(1_260L))).join();

        PlayerRecordManagerImp reader = records();
        assertThat(reader.findPoliceRecord(officer).join())
                .hasValueSatisfying(record -> assertThat(record.getOwnerUniqueIdentifier()).isEqualTo(officer));
        assertThat(reader.findPoliceRecord(named("never-an-officer")).join()).isEmpty();

        List<CriminalRecord> listed = reader.findWantedCriminalRecords().join();
        assertThat(listed).extracting(CriminalRecord::getOwnerUniqueIdentifier).containsExactly(wanted);
        CriminalRecord record = listed.getFirst();
        assertThat(record.getWantedLevel()).isEqualTo(3);
        assertThat(record.getCreatedAtEpochMs()).isEqualTo(T0 + 21_021);
        assertThat(record.getWantedLevelHistory()).extracting(WantedLevelHistoryEntryDto::changeUuid)
                .containsExactly(named("wanted-charge"));

        assertThat(records().findCriminalRecord(clean).join())
                .hasValueSatisfying(found -> assertThat(found.getWantedLevel()).isZero());

        // Once loaded, the reader's cache answers: a row written behind its back is not read again.
        writer.saveCriminalRecord(new CriminalRecordImp(named("wanted-later"), T0 + 23_023, 2,
                mock(InvestigationManager.class))).join();
        assertThat(reader.findWantedCriminalRecords().join())
                .extracting(CriminalRecord::getOwnerUniqueIdentifier).containsExactly(wanted);
    }

    @Test
    @DisplayName("two reads of one record that overlap hand back the same object, the one cached")
    void overlappingReadsOfARecordLeaveOneObject() {
        UUID criminal = named("read-twice");
        records().saveCriminalRecord(new CriminalRecordImp(criminal, T0 + 24_024, 0,
                mock(InvestigationManager.class))).join();

        PlayerRecordManagerImp reader = records();
        // Both start before either has cached anything, so each builds a record of its own.
        CompletableFuture<Optional<CriminalRecord>> first = reader.findCriminalRecord(criminal);
        CompletableFuture<Optional<CriminalRecord>> second = reader.findCriminalRecord(criminal);
        CriminalRecord kept = reader.getOrCreateCriminalRecord(named("read-twice-new")).join();

        assertThat(first.join()).containsSame(second.join().orElseThrow());
        assertThat(reader.getCachedCriminalRecord(criminal)).containsSame(first.join().orElseThrow());
        assertThat(reader.getCachedCriminalRecord(kept.getOwnerUniqueIdentifier())).containsSame(kept);
    }

    @Test
    @DisplayName("a scanner is found where it was registered and removed from exactly that block")
    void scannerLocationsRoundTrip() {
        UUID world = named("scanner-world");
        InvestigationScannerLocationRow here = new InvestigationScannerLocationRow(named("scanner-a"), 101, 64, -203, world);
        InvestigationScannerLocationRow there = new InvestigationScannerLocationRow(named("scanner-b"), -55, 70, 9, world);
        database.update(InvestigationScannerLocationMapper.class, mapper -> {
            mapper.insert(here);
            mapper.insert(there);
        }).join();

        assertThat(database.query(InvestigationScannerLocationMapper.class, InvestigationScannerLocationMapper::selectAll).join())
                .contains(here, there);

        int deleted = database.query(InvestigationScannerLocationMapper.class, mapper -> mapper.deleteAt(world, 101, 64, -203)).join();
        int missed = database.query(InvestigationScannerLocationMapper.class, mapper -> mapper.deleteAt(world, 101, 64, -204)).join();

        assertThat(deleted).isEqualTo(1);
        assertThat(missed).isZero();
        assertThat(database.query(InvestigationScannerLocationMapper.class, InvestigationScannerLocationMapper::selectAll).join())
                .contains(there).doesNotContain(here);
    }

    @Test
    @DisplayName("a progress session reads back with its brushed and scanned clues, singly and in bulk")
    void aProgressSessionRoundTrips() {
        MySqlInvestigationProgressRepository progress = new MySqlInvestigationProgressRepository(database);
        UUID caseA = named("progress-case-a");
        UUID caseB = named("progress-case-b");
        UUID brushed = named("clue-brushed");
        UUID both = named("clue-both");
        InvestigationProgressSessionDto open = new InvestigationProgressSessionDto(named("session-open"), caseA, ALICE,
                37, 4, Set.of(brushed, both), Set.of(both), "ACTIVE", T0 + 10_010, T0 + 11_011, null);
        InvestigationProgressSessionDto closed = new InvestigationProgressSessionDto(named("session-closed"), caseB, BOB,
                12, 1, Set.of(), Set.of(named("clue-scanned")), "COMPLETED", T0 + 12_012, T0 + 13_013, T0 + 14_014);

        progress.saveSession(open).join();
        progress.saveSession(open).join();
        progress.saveSession(closed).join();
        progress.saveClueDiscovery(open.sessionId(), brushed, ClueDiscoveryType.BRUSHED, T0).join();

        assertThat(progress.loadSession(open.sessionId()).join()).contains(open);
        assertThat(progress.loadSession(named("no-session")).join()).isEqualTo(Optional.empty());
        assertThat(progress.listByInvestigations(List.of(caseA, caseB, named("no-case"))).join())
                .containsExactlyInAnyOrder(open, closed);
        assertThat(database.query(InvestigationSessionClueMapper.class,
                mapper -> mapper.selectBySession(open.sessionId())).join())
                .as("saving twice adds no clue twice")
                .hasSize(3);
    }

    @Test
    @DisplayName("a clue discovery is added once per type, and the boot reads only sessions that have not ended")
    void clueDiscoveriesAndActiveSessions() {
        MySqlInvestigationProgressRepository progress = new MySqlInvestigationProgressRepository(database);
        UUID caseId = named("active-case");
        UUID clue = named("discovered-clue");
        InvestigationProgressSessionDto running = new InvestigationProgressSessionDto(named("running-session"), caseId,
                ALICE, 21, 2, Set.of(), Set.of(), "RUNNING", T0 + 21_021, T0 + 22_022, null);
        InvestigationProgressSessionDto paused = new InvestigationProgressSessionDto(named("paused-session"), caseId,
                BOB, 22, 3, Set.of(), Set.of(), "PAUSED", T0 + 23_023, T0 + 24_024, null);
        // Not one of the ended names, so the manager restores it as running: the query must keep it.
        InvestigationProgressSessionDto oddlyCased = new InvestigationProgressSessionDto(named("odd-session"), caseId,
                CARL, 23, 4, Set.of(), Set.of(), "completed", T0 + 25_025, T0 + 26_026, null);
        progress.saveSession(running).join();
        progress.saveSession(paused).join();
        progress.saveSession(oddlyCased).join();
        for (String ended : List.of("COMPLETED", "CANCELLED", "TIMED_OUT")) {
            progress.saveSession(new InvestigationProgressSessionDto(named("ended-" + ended), caseId, DANA,
                    1, 0, Set.of(), Set.of(), ended, T0 + 27_027, T0 + 28_028, T0 + 29_029)).join();
        }

        progress.saveClueDiscovery(running.sessionId(), clue, ClueDiscoveryType.BRUSHED, T0 + 30_030).join();
        progress.saveClueDiscovery(running.sessionId(), clue, ClueDiscoveryType.BRUSHED, T0 + 31_031).join();
        progress.saveClueDiscovery(running.sessionId(), clue, ClueDiscoveryType.SCANNED, T0 + 32_032).join();
        progress.saveClueDiscovery(paused.sessionId(), clue, ClueDiscoveryType.SCANNED, T0 + 33_033).join();

        assertThat(database.query(InvestigationSessionClueMapper.class,
                mapper -> mapper.selectBySession(running.sessionId())).join())
                .as("one row per type, the first discovery's time kept")
                .extracting(row -> row.discoveryType(), row -> row.discoveredAtEpochMs())
                .containsExactlyInAnyOrder(tuple("BRUSHED", T0 + 30_030), tuple("SCANNED", T0 + 32_032));
        assertThat(progress.listActiveByInvestigations(List.of(caseId)).join())
                .extracting(InvestigationProgressSessionDto::sessionId)
                .containsExactlyInAnyOrder(running.sessionId(), paused.sessionId(), oddlyCased.sessionId());
        assertThat(progress.listByInvestigations(List.of(caseId)).join()).hasSize(6);
    }

    @Test
    @DisplayName("deleting a case's progress takes its sessions, clues and awards, and nothing else")
    void deletingACasesProgress() {
        MySqlInvestigationProgressRepository progress = new MySqlInvestigationProgressRepository(database);
        UUID doomed = named("doomed-case");
        UUID spared = named("spared-case");
        InvestigationProgressSessionDto gone = new InvestigationProgressSessionDto(named("doomed-session"), doomed, CARL,
                5, 1, Set.of(named("doomed-clue")), Set.of(), "ACTIVE", T0 + 15_015, T0 + 16_016, null);
        InvestigationProgressSessionDto kept = new InvestigationProgressSessionDto(named("spared-session"), spared, DANA,
                6, 1, Set.of(named("spared-clue")), Set.of(), "ACTIVE", T0 + 17_017, T0 + 18_018, null);
        progress.saveSession(gone).join();
        progress.saveSession(kept).join();
        progress.logAward(gone.sessionId(), 3, "Found the weapon", T0 + 19_019).join();
        progress.logAward(kept.sessionId(), 4, null, T0 + 20_020).join();

        progress.deleteByInvestigation(doomed).join();

        assertThat(progress.listByInvestigation(doomed).join()).isEmpty();
        assertThat(progress.listByInvestigation(spared).join()).containsExactly(kept);
        assertThat(awardsOf(gone.sessionId())).isEmpty();
        assertThat(awardsOf(kept.sessionId()))
                .extracting(InvestigationSessionAwardRow::amount, InvestigationSessionAwardRow::reason,
                        InvestigationSessionAwardRow::awardedAtEpochMs)
                .containsExactly(tuple(4, null, T0 + 20_020));

        assertThat(progress.deleteSession(kept.sessionId()).join()).isTrue();
        assertThat(progress.deleteSession(kept.sessionId()).join()).isFalse();
        assertThat(awardsOf(kept.sessionId())).isEmpty();
    }

    private static List<InvestigationSessionAwardRow> awardsOf(UUID session) {
        return new ArrayList<>(database.query(InvestigationSessionAwardMapper.class,
                mapper -> mapper.selectBySession(session)).join());
    }
}
